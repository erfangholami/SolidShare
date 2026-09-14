package com.erfangholami.solidshare.presentation.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.erfangholami.solidshare.util.MIME_TYPE_OCTET_STREAM
import java.io.File

fun Context.openDownloadedFile(file: File, mimeType: String, chooserTitle: String): Boolean {
    val uri = FileProvider.getUriForFile(this, "$packageName.provider", file)
    val type = mimeType.takeIf { it.isNotBlank() && it != MIME_TYPE_OCTET_STREAM } ?: "*/*"
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, type)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return try {
        startActivity(Intent.createChooser(intent, chooserTitle))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
