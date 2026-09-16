package com.erfangholami.solidshare.presentation.viewer

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.erfangholami.solidshare.data.repo.auth.AuthRepository
import com.erfangholami.solidshare.data.repo.file.FileRepository
import com.erfangholami.solidshare.domain.error.AppError
import com.erfangholami.solidshare.domain.error.AppOperation
import com.erfangholami.solidshare.domain.error.ErrorPresenter
import com.erfangholami.solidshare.domain.error.UiError
import com.erfangholami.solidshare.domain.error.asException
import com.erfangholami.solidshare.domain.error.rethrowIfCancellation
import com.erfangholami.solidshare.domain.model.ContainerItem
import com.erfangholami.solidshare.presentation.navigation.FileViewerRoute
import com.erfangholami.solidshare.presentation.navigation.resourceDetailsTypeMap
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

@HiltViewModel
class FileViewerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val authRepository: AuthRepository,
    private val fileRepository: FileRepository,
    private val errors: ErrorPresenter,
) : ViewModel() {

    @Immutable
    sealed interface Content {
        data object Loading : Content
        data class Image(val bitmap: ImageBitmap) : Content
        data class Pdf(val pageCount: Int) : Content
        data class Text(val body: String, val truncated: Boolean) : Content
        data class Failed(val error: UiError) : Content
    }

    val item: ContainerItem = savedStateHandle
        .toRoute<FileViewerRoute>(resourceDetailsTypeMap)
        .item

    private val _content = MutableStateFlow<Content>(Content.Loading)
    val content: StateFlow<Content> = _content.asStateFlow()

    /** The decrypted copy the viewer rendered, so "open with" hands over the same bytes. */
    private val _localFile = MutableStateFlow<LocalFile?>(null)
    val localFile: StateFlow<LocalFile?> = _localFile.asStateFlow()

    data class LocalFile(val file: File, val mimeType: String)

    private var renderer: PdfRenderer? = null
    private val rendererLock = Mutex()

    init {
        load()
    }

    fun load() {
        _content.value = Content.Loading
        viewModelScope.launch {
            try {
                val webId = authRepository.getActiveWebId()
                    ?: throw AppError.NoActiveAccount.asException()
                val downloaded = fileRepository.downloadFile(webId, item.identifier)
                val file = File(downloaded.path)
                _localFile.value = LocalFile(file, downloaded.mimeType)
                runCatching { fileRepository.recordOpened(webId, item.identifier) }
                _content.value = withContext(Dispatchers.IO) { render(file) }
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                _content.value = Content.Failed(
                    errors.present(e, AppOperation.OPEN_FILE, item.name, item.identifier),
                )
            }
        }
    }

    private fun render(file: File): Content = when (previewKindFor(item)) {
        PreviewKind.IMAGE -> decodeImage(file)
        PreviewKind.PDF -> openPdf(file)
        PreviewKind.TEXT -> readText(file)
        null -> unreadable()
    }

    private fun decodeImage(file: File): Content {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return unreadable()
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight)
        }
        val bitmap = BitmapFactory.decodeFile(file.path, options) ?: return unreadable()
        return Content.Image(bitmap.asImageBitmap())
    }

    private fun openPdf(file: File): Content = runCatching {
        val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        val opened = PdfRenderer(descriptor)
        renderer = opened
        Content.Pdf(opened.pageCount)
    }.getOrElse { unreadable() }

    private fun readText(file: File): Content {
        if (file.length() > MAX_TEXT_BYTES) {
            val head = ByteArray(MAX_TEXT_BYTES.toInt())
            file.inputStream().use { it.read(head) }
            return Content.Text(String(head, Charsets.UTF_8).substringBeforeLast('\n'), true)
        }
        val body = runCatching { file.readText() }.getOrElse { return unreadable() }
        return Content.Text(body, false)
    }

    /**
     * Rendered lazily, one page at a time: [PdfRenderer] allows a single open page per document,
     * so every caller queues behind the same lock.
     */
    suspend fun renderPage(index: Int, widthPx: Int): ImageBitmap? = rendererLock.withLock {
        val document = renderer ?: return null
        withContext(Dispatchers.IO) {
            runCatching {
                document.openPage(index).use { page ->
                    val width = widthPx.coerceIn(1, MAX_PAGE_WIDTH_PX)
                    val height = (width.toLong() * page.height / page.width)
                        .coerceIn(1L, MAX_PAGE_HEIGHT_PX.toLong())
                        .toInt()
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap.asImageBitmap()
                }
            }.getOrNull()
        }
    }

    private fun unreadable(): Content = Content.Failed(
        errors.present(
            AppError.UnreadableData(),
            AppOperation.OPEN_FILE,
            subject = item.name,
            allowRetry = false,
        ),
    )

    override fun onCleared() {
        runCatching { renderer?.close() }
        renderer = null
    }

    private companion object {
        const val MAX_TEXT_BYTES = 512L * 1024
        const val MAX_IMAGE_EDGE_PX = 2048
        const val MAX_PAGE_WIDTH_PX = 1600
        const val MAX_PAGE_HEIGHT_PX = 4096

        fun sampleSizeFor(width: Int, height: Int): Int {
            var sample = 1
            while (width / (sample * 2) >= MAX_IMAGE_EDGE_PX ||
                height / (sample * 2) >= MAX_IMAGE_EDGE_PX
            ) {
                sample *= 2
            }
            return sample
        }
    }
}
