package com.erfangholami.solidshare.presentation.wallet

import com.erfangholami.solidshare.data.repo.tickets.TicketsRepository
import com.erfangholami.solidshare.presentation.navigation.TicketImportRoute
import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class TicketScanContributorTest {

    private val importHolder = mockk<TicketImportHolder>(relaxed = true)
    private val contributor = TicketScanContributor(mockk<TicketsRepository>(relaxed = true), importHolder)

    @Test
    fun `a pkpass archive is claimed as a ticket`() {
        val route = contributor.classifyContent(zipOf("pass.json"), "ticket.pkpass")

        assertEquals(TicketImportRoute, route)
        verify { importHolder.stashImport(any(), "ticket.pkpass") }
    }

    @Test
    fun `a pkpasses bundle is claimed as a ticket`() {
        assertEquals(
            TicketImportRoute,
            contributor.classifyContent(zipOf("one.pkpass"), "bundle.pkpasses"),
        )
    }

    @Test
    fun `a pdf is left for the save-to-pod sheet`() {
        assertNull(contributor.classifyContent("%PDF-1.7 body".toByteArray(), "notes.pdf"))
    }

    @Test
    fun `an image is left for the save-to-pod sheet`() {
        val png = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 0, 1, 2)

        assertNull(contributor.classifyContent(png, "photo.png"))
    }

    @Test
    fun `a plain zip is left for the save-to-pod sheet`() {
        assertNull(contributor.classifyContent(zipOf("readme.txt"), "archive.zip"))
    }

    @Test
    fun `an unknown file is left for the save-to-pod sheet`() {
        assertNull(contributor.classifyContent("hello solid".toByteArray(), "note.txt"))
    }

    @Test
    fun `nothing is stashed when the file is not a pass`() {
        contributor.classifyContent("%PDF-1.7 body".toByteArray(), "notes.pdf")

        verify(exactly = 0) { importHolder.stashImport(any(), any()) }
    }

    private fun zipOf(entryName: String): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry(entryName))
            zip.write("body".toByteArray())
            zip.closeEntry()
        }
        return out.toByteArray()
    }
}
