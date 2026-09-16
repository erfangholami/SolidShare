package com.erfangholami.solidshare.presentation.viewer

import com.erfangholami.solidshare.domain.model.ContainerItem
import com.erfangholami.solidshare.domain.model.ResourceType
import com.erfangholami.solidshare.domain.model.getResourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PreviewKindTest {

    private fun item(
        name: String,
        mimeType: String? = null,
        isContainer: Boolean = false,
    ): ContainerItem {
        val extension = name.substringAfterLast('.', "").lowercase().takeIf { it.isNotEmpty() }
        return ContainerItem(
            identifier = "https://alice.pod/files/$name",
            isContainer = isContainer,
            name = name,
            extension = extension,
            mimeType = mimeType,
            resourceType = getResourceType(isContainer, mimeType, extension),
            resourceTypes = emptyList(),
            sizeBytes = 10,
            lastModified = null,
            etag = null,
        )
    }

    @Test
    fun `images pdfs and text open in the app`() {
        assertEquals(PreviewKind.IMAGE, previewKindFor(item("trip.jpg", "image/jpeg")))
        assertEquals(PreviewKind.IMAGE, previewKindFor(item("trip.HEIC")))
        assertEquals(PreviewKind.PDF, previewKindFor(item("contract.pdf", "application/pdf")))
        assertEquals(PreviewKind.PDF, previewKindFor(item("contract.pdf")))
        assertEquals(PreviewKind.TEXT, previewKindFor(item("notes.md", "text/markdown")))
        assertEquals(PreviewKind.TEXT, previewKindFor(item("profile.ttl")))
        assertEquals(PreviewKind.TEXT, previewKindFor(item("data.json", "application/json")))
        assertEquals(PreviewKind.TEXT, previewKindFor(item("feed.xml", "application/atom+xml")))
    }

    @Test
    fun `an image type the platform decoder cannot open stays with the system chooser`() {
        assertNull(previewKindFor(item("logo.svg", "image/svg+xml")))
        assertNull(previewKindFor(item("burst.heifs", "image/heif-sequence")))
    }

    @Test
    fun `binaries containers and office documents stay with the system chooser`() {
        assertNull(previewKindFor(item("Documents", isContainer = true)))
        assertNull(previewKindFor(item("budget.xlsx", "application/vnd.ms-excel")))
        assertNull(previewKindFor(item("report.docx")))
        assertNull(previewKindFor(item("clip.mp4", "video/mp4")))
        assertNull(previewKindFor(item("archive.zip", "application/zip")))
    }

    @Test
    fun `a declared mime type outranks a misleading extension`() {
        assertEquals(PreviewKind.IMAGE, previewKindFor(item("photo.bin", "image/png")))
        assertNull(previewKindFor(item("notes.md", "application/octet-stream")))
    }

    @Test
    fun `a file with neither a type nor a known extension falls back to its resource type`() {
        val code = item("build.gradle").copy(resourceType = ResourceType.CODE, extension = null)
        assertEquals(PreviewKind.TEXT, previewKindFor(code))
        assertNull(previewKindFor(item("payload").copy(extension = null)))
    }
}
