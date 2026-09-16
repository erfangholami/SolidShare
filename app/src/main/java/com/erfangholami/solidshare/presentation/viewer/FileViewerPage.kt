package com.erfangholami.solidshare.presentation.viewer

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.erfangholami.solidshare.R
import com.erfangholami.solidshare.domain.error.AppError
import com.erfangholami.solidshare.domain.error.AppOperation
import com.erfangholami.solidshare.domain.error.ErrorAction
import com.erfangholami.solidshare.domain.error.UiError
import com.erfangholami.solidshare.presentation.components.LoadingState
import com.erfangholami.solidshare.presentation.components.UiErrorState
import com.erfangholami.solidshare.presentation.theme.AppTheme
import com.erfangholami.solidshare.presentation.util.openDownloadedFile
import kotlinx.coroutines.launch

private const val MIN_ZOOM = 1f
private const val MAX_ZOOM = 6f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileViewerPage(
    navController: NavController,
    viewModel: FileViewerViewModel,
) {
    val content by viewModel.content.collectAsStateWithLifecycle()
    val localFile by viewModel.localFile.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val openWithChooser = stringResource(R.string.open_with_chooser)
    val noAppMsg = stringResource(R.string.no_app_to_open)

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
                title = {
                    Text(
                        text = viewModel.item.name,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    val file = localFile
                    if (file != null) {
                        IconButton(
                            onClick = {
                                val opened = context.openDownloadedFile(
                                    file.file,
                                    file.mimeType,
                                    openWithChooser,
                                )
                                if (!opened) {
                                    scope.launch { snackbarHostState.showSnackbar(noAppMsg) }
                                }
                            },
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = stringResource(R.string.open_with),
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets.systemBars,
    ) { padding ->
        FileViewerContent(
            content = content,
            onRetry = viewModel::load,
            renderPage = viewModel::renderPage,
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
        )
    }
}

@Composable
internal fun FileViewerContent(
    content: FileViewerViewModel.Content,
    onRetry: () -> Unit,
    renderPage: suspend (index: Int, widthPx: Int) -> ImageBitmap?,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        when (content) {
            is FileViewerViewModel.Content.Loading ->
                LoadingState(label = stringResource(R.string.opening))

            is FileViewerViewModel.Content.Failed ->
                UiErrorState(error = content.error, onRetry = onRetry)

            is FileViewerViewModel.Content.Image -> ZoomableImage(content.bitmap)

            is FileViewerViewModel.Content.Pdf ->
                PdfPages(pageCount = content.pageCount, renderPage = renderPage)

            is FileViewerViewModel.Content.Text ->
                TextBody(body = content.body, truncated = content.truncated)
        }
    }
}

/**
 * Pinch to zoom, drag to pan, double-tap to toggle. Panning is clamped to the scaled image, so a
 * picture can never be dragged off-screen and left blank.
 */
@Composable
private fun ZoomableImage(bitmap: ImageBitmap) {
    var scale by remember { mutableFloatStateOf(MIN_ZOOM) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var boxWidth by remember { mutableFloatStateOf(0f) }
    var boxHeight by remember { mutableFloatStateOf(0f) }

    fun clamp() {
        val maxX = (boxWidth * (scale - 1f) / 2f).coerceAtLeast(0f)
        val maxY = (boxHeight * (scale - 1f) / 2f).coerceAtLeast(0f)
        offsetX = offsetX.coerceIn(-maxX, maxX)
        offsetY = offsetY.coerceIn(-maxY, maxY)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged {
                boxWidth = it.width.toFloat()
                boxHeight = it.height.toFloat()
            }
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(MIN_ZOOM, MAX_ZOOM)
                    offsetX += pan.x
                    offsetY += pan.y
                    clamp()
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        scale = if (scale > MIN_ZOOM) MIN_ZOOM else 2.5f
                        offsetX = 0f
                        offsetY = 0f
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offsetX,
                    translationY = offsetY,
                ),
        )
    }
}

@Composable
private fun PdfPages(
    pageCount: Int,
    renderPage: suspend (index: Int, widthPx: Int) -> ImageBitmap?,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        val pageWidthPx = with(LocalDensity.current) { (maxWidth - 24.dp).roundToPx() }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 12.dp),
        ) {
            items(List(pageCount) { it }, key = { it }) { index ->
                PdfPage(index = index, widthPx = pageWidthPx, renderPage = renderPage)
            }
        }
    }
}

@Composable
private fun PdfPage(
    index: Int,
    widthPx: Int,
    renderPage: suspend (index: Int, widthPx: Int) -> ImageBitmap?,
) {
    var page by remember(index, widthPx) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(index, widthPx) {
        if (widthPx > 0) page = renderPage(index, widthPx)
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        val rendered = page
        if (rendered != null) {
            Image(
                bitmap = rendered,
                contentDescription = null,
                modifier = Modifier.fillMaxWidth(),
                contentScale = ContentScale.FillWidth,
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            )
        }
    }
}

@Composable
private fun TextBody(body: String, truncated: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        )
        if (truncated) {
            Text(
                text = stringResource(R.string.viewer_text_truncated),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun FileViewerTextPreview() {
    AppTheme {
        FileViewerContent(
            content = FileViewerViewModel.Content.Text(
                body = "@prefix foaf: <http://xmlns.com/foaf/0.1/> .\n\n<#me> a foaf:Person ;\n    foaf:name \"Alice\" .",
                truncated = false,
            ),
            onRetry = {},
            renderPage = { _, _ -> null },
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 640, name = "Viewer · loading")
@Composable
private fun FileViewerLoadingPreview() {
    AppTheme {
        FileViewerContent(
            content = FileViewerViewModel.Content.Loading,
            onRetry = {},
            renderPage = { _, _ -> null },
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 640, name = "Viewer · failed")
@Composable
private fun FileViewerFailedPreview() {
    AppTheme {
        FileViewerContent(
            content = FileViewerViewModel.Content.Failed(
                UiError(
                    title = "Couldn't open this file",
                    message = "You're offline. This will work again as soon as you reconnect.",
                    action = ErrorAction.Retry,
                    error = AppError.Offline,
                    operation = AppOperation.OPEN_FILE,
                ),
            ),
            onRetry = {},
            renderPage = { _, _ -> null },
        )
    }
}
