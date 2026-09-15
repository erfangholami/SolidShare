package com.erfangholami.solidshare.ipc

import android.os.IBinder
import com.erfangholami.androidsolidservices.api.sharing.SharingManager
import com.erfangholami.androidsolidservices.host.HostService
import com.erfangholami.androidsolidservices.host.access.AccessGuard
import com.erfangholami.androidsolidservices.host.binder.SharingBinder
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class SolidShareSharingService : HostService() {

    @Inject
    lateinit var sharingManager: SharingManager

    @Inject
    lateinit var guard: AccessGuard

    override fun createBinder(): IBinder =
        SharingBinder(
            sharingManager = sharingManager,
            guard = guard,
            scope = serviceScope,
        )
}
