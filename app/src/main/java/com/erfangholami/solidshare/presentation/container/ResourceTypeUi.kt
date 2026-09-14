package com.erfangholami.solidshare.presentation.container

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.erfangholami.solidshare.R
import com.erfangholami.solidshare.domain.model.ContainerItem
import com.erfangholami.solidshare.domain.model.ResourceType
import com.erfangholami.solidshare.presentation.theme.AppTheme
import com.erfangholami.solidshare.presentation.theme.solidShareColors
import com.erfangholami.solidshare.util.formatRelativeTime
import java.util.Locale

val ResourceType.icon: ImageVector
    @Composable
    @ReadOnlyComposable
    get() = when (this) {
        ResourceType.FOLDER -> Icons.Filled.Folder
        ResourceType.IMAGE -> Icons.Filled.Image
        ResourceType.VIDEO -> Icons.Filled.Videocam
        ResourceType.AUDIO -> Icons.Filled.AudioFile
        ResourceType.PDF -> Icons.Filled.PictureAsPdf
        ResourceType.SPREADSHEET -> Icons.Filled.TableChart
        ResourceType.PRESENTATION -> Icons.Filled.Slideshow
        ResourceType.DOCUMENT -> Icons.Filled.Description
        ResourceType.ZIP -> Icons.Filled.FolderZip
        ResourceType.CODE -> Icons.Filled.Code
        ResourceType.OTHERS -> Icons.AutoMirrored.Filled.InsertDriveFile
    }

val ResourceType.tint: Color
    @Composable
    @ReadOnlyComposable
    get() = when (this) {
        ResourceType.FOLDER -> MaterialTheme.solidShareColors.folder
        ResourceType.IMAGE -> MaterialTheme.solidShareColors.image
        ResourceType.VIDEO -> MaterialTheme.solidShareColors.video
        ResourceType.AUDIO -> MaterialTheme.solidShareColors.audio
        ResourceType.PDF -> MaterialTheme.solidShareColors.pdf
        ResourceType.SPREADSHEET -> MaterialTheme.solidShareColors.spreadsheet
        ResourceType.PRESENTATION -> MaterialTheme.solidShareColors.presentation
        ResourceType.DOCUMENT -> MaterialTheme.solidShareColors.doc
        ResourceType.ZIP -> MaterialTheme.solidShareColors.archive
        ResourceType.CODE -> MaterialTheme.solidShareColors.code
        ResourceType.OTHERS -> MaterialTheme.solidShareColors.file
    }

@Composable
@ReadOnlyComposable
fun itemCountLabel(count: Int): String =
    pluralStringResource(R.plurals.item_count, count, count)

@Composable
@ReadOnlyComposable
fun currentLocale(): Locale = LocalLocale.current.platformLocale

val ResourceType.shortLabel: String
    @Composable
    @ReadOnlyComposable
    get() = stringResource(
        when (this) {
            ResourceType.FOLDER -> R.string.type_folder
            ResourceType.IMAGE -> R.string.type_short_image
            ResourceType.VIDEO -> R.string.type_short_video
            ResourceType.AUDIO -> R.string.type_short_audio
            ResourceType.PDF -> R.string.type_short_pdf
            ResourceType.SPREADSHEET -> R.string.type_short_sheet
            ResourceType.PRESENTATION -> R.string.type_short_slides
            ResourceType.DOCUMENT -> R.string.type_short_doc
            ResourceType.ZIP -> R.string.type_short_archive
            ResourceType.CODE -> R.string.type_short_code
            ResourceType.OTHERS -> R.string.type_file
        },
    )

@Composable
@ReadOnlyComposable
fun ContainerItem.typeLabel(): String = when {
    isContainer -> stringResource(R.string.type_folder)
    mimeType != null -> mimeTypeLabel(mimeType)
    extension != null -> stringResource(R.string.type_file_with_format, extension.uppercase())
    else -> stringResource(R.string.type_file)
}

@Composable
@ReadOnlyComposable
fun ContainerItem.subtitle(itemCountLabel: String? = null): String {
    val locale = currentLocale()
    if (isContainer) {
        return listOfNotNull(
            stringResource(R.string.type_folder),
            itemCountLabel,
            lastModifiedLabel(locale),
        ).joinToString(" · ")
    }
    return listOfNotNull(typeLabel(), sizeLabel(locale), lastModifiedLabel(locale))
        .joinToString(" · ")
}

@Composable
@ReadOnlyComposable
private fun mimeTypeLabel(mime: String): String = when {
    mime.startsWith("image/") ->
        stringResource(R.string.type_image_format, mime.substringAfter("image/").uppercase().take(8))

    mime.startsWith("video/") ->
        stringResource(R.string.type_video_format, mime.substringAfter("video/").uppercase().take(8))

    mime.startsWith("audio/") ->
        stringResource(R.string.type_audio_format, mime.substringAfter("audio/").uppercase().take(8))

    mime == "application/pdf" -> stringResource(R.string.type_pdf_document)
    mime == "text/plain" -> stringResource(R.string.type_text_document)
    mime == "text/html" -> stringResource(R.string.type_html_document)
    mime == "text/css" -> stringResource(R.string.type_css_stylesheet)
    mime == "text/javascript" -> stringResource(R.string.type_javascript_file)
    mime == "text/markdown" -> stringResource(R.string.type_markdown_document)
    mime.startsWith("text/") ->
        stringResource(R.string.type_file_with_format, mime.substringAfter("text/").uppercase())

    mime == "application/json" -> stringResource(R.string.type_json_file)
    mime.contains("zip") -> stringResource(R.string.type_zip_archive)
    mime.contains("tar") -> stringResource(R.string.type_tar_archive)
    mime.contains("gzip") -> stringResource(R.string.type_gzip_archive)
    mime.contains("word") || mime.contains("document") -> stringResource(R.string.type_word_document)
    mime.contains("sheet") || mime.contains("excel") -> stringResource(R.string.type_spreadsheet)
    mime.contains("presentation") || mime.contains("powerpoint") ->
        stringResource(R.string.type_presentation)

    else -> {
        val sub = mime.substringAfter("/").replace(Regex("[+;].*"), "")
        if (sub.length in 1..16) {
            stringResource(R.string.type_file_with_format, sub.uppercase())
        } else {
            stringResource(R.string.type_file)
        }
    }
}

fun ContainerItem.metaSubtitle(itemCountLabel: String? = null): String? {
    val primary = if (isContainer) itemCountLabel else sizeLabel()
    return listOfNotNull(primary, formatRelativeTime(lastModified)).joinToString(" · ").ifEmpty { null }
}

@Composable
fun ResourceTypeIcon(
    type: ResourceType,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .background(type.tint.copy(alpha = 0.15f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = type.icon,
            contentDescription = null,
            tint = type.tint,
            modifier = Modifier.size(size * 0.54f),
        )
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun ResourceTypeIconPreview() {
    AppTheme {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ResourceTypeIcon(type = ResourceType.FOLDER)
            ResourceTypeIcon(type = ResourceType.IMAGE)
            ResourceTypeIcon(type = ResourceType.PDF)
            ResourceTypeIcon(type = ResourceType.AUDIO)
            ResourceTypeIcon(type = ResourceType.CODE)
        }
    }
}
