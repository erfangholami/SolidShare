package com.erfangholami.solidshare.presentation.upload

import android.net.Uri
import javax.inject.Inject
import javax.inject.Singleton

/** One file another app handed to Solid Share through `ACTION_SEND` or `ACTION_VIEW`. */
data class IncomingFile(
    val uri: Uri,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long?,
)

/**
 * Carries the shared files from the Activity that received the intent to the sheet that asks
 * where to put them.
 *
 * They travel in memory rather than as navigation arguments because a `content://` URI is only
 * readable while the grant that arrived with the intent lives, and the bytes are read at the
 * moment the upload is queued — the same trip [com.erfangholami.solidshare.presentation.wallet.TicketImportHolder]
 * makes for a pass file.
 */
@Singleton
class IncomingFileHolder @Inject constructor() {

    private var pending: List<IncomingFile> = emptyList()

    fun stash(files: List<IncomingFile>) {
        pending = files
    }

    fun peek(): List<IncomingFile> = pending

    fun clear() {
        pending = emptyList()
    }
}
