package com.erfangholami.solidshare.ipc

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.erfangholami.androidsolidservices.host.grant.AppGrantStore
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class AppRemovedReceiver : BroadcastReceiver() {

    @Inject
    lateinit var grants: AppGrantStore

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_PACKAGE_FULLY_REMOVED) return
        if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return

        val packageName = intent.data?.schemeSpecificPart?.takeIf { it.isNotBlank() } ?: return
        val finish = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                grants.revokePackage(packageName)
            } finally {
                finish.finish()
            }
        }
    }
}
