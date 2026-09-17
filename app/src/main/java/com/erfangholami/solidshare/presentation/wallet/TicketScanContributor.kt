package com.erfangholami.solidshare.presentation.wallet

import com.erfangholami.solidshare.data.passimport.TicketFileSniffer
import com.erfangholami.solidshare.data.passimport.TicketFileType
import com.erfangholami.solidshare.data.repo.tickets.TicketsRepository
import com.erfangholami.solidshare.presentation.navigation.TicketEditRoute
import com.erfangholami.solidshare.presentation.navigation.TicketImportRoute
import com.erfangholami.solidshare.presentation.sharing.ScanContributor
import javax.inject.Inject

class TicketScanContributor @Inject constructor(
    private val ticketsRepository: TicketsRepository,
    private val importHolder: TicketImportHolder,
) : ScanContributor {

    override fun classify(raw: String): Any? =
        ticketsRepository.parseTicketQr(raw)?.let { TicketEditRoute(draft = it) }

    /**
     * Claims only a pass archive. A shared PDF or image can hold a ticket barcode, but it is far
     * more often a file the user wants on their pod, so claiming those would take every single
     * shared file away from the save-to-pod sheet. Import a pass out of a PDF or an image through
     * **Add ticket**, where the user asks for it.
     */
    override fun classifyContent(bytes: ByteArray, fileName: String?): Any? {
        val type = TicketFileSniffer.detect(bytes)
        if (type != TicketFileType.PKPASS && type != TicketFileType.PKPASSES) return null
        importHolder.stashImport(bytes, fileName)
        return TicketImportRoute
    }
}
