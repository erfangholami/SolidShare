package com.erfangholami.solidshare.domain.model

import kotlinx.serialization.Serializable
import java.net.URLDecoder
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow

private const val SAME_YEAR_PATTERN = "MMM d"
private const val WITH_YEAR_PATTERN = "MMM d, yyyy"
private const val FULL_TIMESTAMP_PATTERN = "MMM d, yyyy, HH:mm"

@Serializable
data class ContainerItem(
    val identifier: String,
    val isContainer: Boolean,
    val name: String,
    val extension: String?,
    val mimeType: String?,
    val resourceType: ResourceType,
    val resourceTypes: List<String>,
    val sizeBytes: Long?,
    val lastModified: Long?,
    val etag: String?,
    val access: ResourceAccess = ResourceAccess.FULL,
    val createdTime: Long? = null,
    val itemCount: Int? = null,
) {
    fun sizeLabel(locale: Locale = Locale.getDefault()): String? =
        sizeBytes?.takeIf { it > 0 }?.let { formatFileSize(it, locale) }

    fun lastModifiedLabel(locale: Locale = Locale.getDefault()): String? =
        lastModified?.let { formatLastModified(it, locale) }

    fun modifiedLabel(locale: Locale = Locale.getDefault()): String? =
        lastModified?.let { formatFullTimestamp(it, locale) }

    fun createdLabel(locale: Locale = Locale.getDefault()): String? =
        createdTime?.let { formatFullTimestamp(it, locale) }

    fun parentContainerName(): String? {
        val withoutLast = identifier.trimEnd('/').substringBeforeLast('/', "")
        if (withoutLast.isBlank()) return null
        val tail = withoutLast.substringAfterLast('/')
        val decoded =
            runCatching { URLDecoder.decode(tail, Charsets.UTF_8.name()) }.getOrDefault(tail)
        return decoded.ifBlank { null }
    }
}

enum class ResourceType {
    FOLDER,
    IMAGE,
    VIDEO,
    AUDIO,
    PDF,
    SPREADSHEET,
    PRESENTATION,
    DOCUMENT,
    ZIP,
    CODE,
    OTHERS,
}

fun getResourceType(isContainer: Boolean, mimeType: String?, extension: String?): ResourceType {
    if (isContainer) return ResourceType.FOLDER
    return when {
        mimeType?.startsWith("image/") == true ||
                extension?.let {
                    it == "jpg" || it == "jpeg" || it == "png" || it == "gif" || it == "webp" ||
                            it == "bmp" || it == "heic" || it == "heif" || it == "svg" ||
                            it == "tif" || it == "tiff" || it == "avif" || it == "ico"
                } == true -> ResourceType.IMAGE

        mimeType?.startsWith("video/") == true ||
                extension?.let {
                    it == "mp4" || it == "mov" || it == "avi" || it == "mkv" || it == "webm" ||
                            it == "m4v" || it == "3gp" || it == "mpeg" || it == "mpg" ||
                            it == "wmv" || it == "flv"
                } == true -> ResourceType.VIDEO

        mimeType?.startsWith("audio/") == true ||
                extension?.let {
                    it == "mp3" || it == "wav" || it == "ogg" || it == "m4a" || it == "aac" ||
                            it == "flac" || it == "opus" || it == "wma" || it == "aiff" ||
                            it == "mid" || it == "midi"
                } == true -> ResourceType.AUDIO

        mimeType == "application/pdf" || extension == "pdf" -> ResourceType.PDF
        mimeType?.contains("spreadsheet") == true || mimeType?.contains("excel") == true ||
                extension?.let { it == "xls" || it == "xlsx" || it == "csv" || it == "ods" } == true -> ResourceType.SPREADSHEET

        mimeType?.contains("presentation") == true || mimeType?.contains("powerpoint") == true ||
                extension?.let { it == "ppt" || it == "pptx" || it == "odp" } == true -> ResourceType.PRESENTATION

        mimeType?.startsWith("text/") == true || mimeType?.contains("word") == true ||
                mimeType?.contains("document") == true ||
                extension?.let { it == "doc" || it == "docx" || it == "odt" || it == "txt" || it == "md" } == true -> ResourceType.DOCUMENT

        mimeType?.contains("zip") == true || mimeType?.contains("tar") == true ||
                mimeType?.contains("gzip") == true || mimeType?.contains("7z") == true ||
                extension?.let { it == "zip" || it == "tar" || it == "gz" || it == "7z" || it == "rar" } == true -> ResourceType.ZIP

        extension?.let {
            it == "kt" || it == "java" || it == "py" || it == "js" || it == "ts" ||
                    it == "html" || it == "css" || it == "xml" || it == "json" || it == "sh" ||
                    it == "rb" || it == "go" || it == "rs" || it == "swift" || it == "c" || it == "cpp"
        } == true || mimeType?.contains("json") == true -> ResourceType.CODE

        else -> ResourceType.OTHERS
    }
}

private fun formatFileSize(bytes: Long, locale: Locale): String {
    if (bytes < 1024) return "$bytes B"
    val units = arrayOf("KB", "MB", "GB", "TB")
    val exp = (ln(bytes.toDouble()) / ln(1024.0)).toInt().coerceIn(1, units.size)
    val value = bytes / 1024.0.pow(exp.toDouble())
    return String.format(locale, "%.1f %s", value, units[exp - 1])
}

private fun formatLastModified(epochMillis: Long, locale: Locale): String {
    val date = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    val pattern = if (date.year == LocalDate.now().year) SAME_YEAR_PATTERN else WITH_YEAR_PATTERN
    return date.format(DateTimeFormatter.ofPattern(pattern, locale))
}

private fun formatFullTimestamp(epochMillis: Long, locale: Locale): String =
    Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern(FULL_TIMESTAMP_PATTERN, locale))
