package com.erfangholami.solidshare.presentation.viewer

import com.erfangholami.solidshare.domain.model.ContainerItem
import com.erfangholami.solidshare.domain.model.ResourceType

/**
 * What the in-app viewer can render. Anything else stays with the system chooser, which is why
 * this returns `null` rather than a fallback kind: the caller uses that to decide whether to open
 * the viewer at all, so a file the viewer could only apologise for never reaches it.
 */
enum class PreviewKind { IMAGE, PDF, TEXT }

private val TEXT_EXTENSIONS = setOf(
    "txt", "md", "markdown", "csv", "tsv", "log", "json", "xml", "yaml", "yml", "ttl", "n3",
    "nt", "jsonld", "rq", "ini", "conf", "properties", "kt", "java", "py", "js", "ts", "tsx",
    "html", "htm", "css", "sh", "rb", "go", "rs", "swift", "c", "h", "cpp", "sql", "toml",
)

/**
 * Bitmap decoding, not the extension, decides an image: `image/svg+xml` and `image/heif-sequence`
 * carry image types the platform decoder cannot open, and an apology inside the viewer is worse
 * than handing the file to an app that can.
 */
private val UNDECODABLE_IMAGE_SUBTYPES = setOf("svg+xml", "heif-sequence", "avif-sequence")

fun previewKindFor(item: ContainerItem): PreviewKind? {
    if (item.isContainer) return null
    val mime = item.mimeType?.substringBefore(';')?.trim()?.lowercase()
    val extension = item.extension?.lowercase()
    return when {
        mime == "application/pdf" || extension == "pdf" -> PreviewKind.PDF
        isImage(mime, extension) -> PreviewKind.IMAGE
        isText(mime, extension, item.resourceType) -> PreviewKind.TEXT
        else -> null
    }
}

private fun isImage(mime: String?, extension: String?): Boolean {
    if (mime != null && mime.startsWith("image/")) {
        return mime.substringAfter("image/") !in UNDECODABLE_IMAGE_SUBTYPES
    }
    if (mime != null) return false
    return extension in setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "avif")
}

/**
 * Media types never read as text, even the ones that technically are: an SVG is XML, but showing
 * its source to someone who tapped a picture is worse than handing the file to an app that draws
 * it.
 */
private fun isText(mime: String?, extension: String?, resourceType: ResourceType): Boolean {
    if (mime != null) {
        if (mime.startsWith("image/") || mime.startsWith("video/") || mime.startsWith("audio/")) {
            return false
        }
        if (mime.startsWith("text/")) return true
        if (mime == "application/json" || mime.endsWith("+json") || mime.endsWith("+xml")) return true
        if (mime == "application/xml" || mime == "application/n-triples") return true
        return false
    }
    if (extension != null) return extension in TEXT_EXTENSIONS
    return resourceType == ResourceType.CODE
}
