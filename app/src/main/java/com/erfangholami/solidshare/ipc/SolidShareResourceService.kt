package com.erfangholami.solidshare.ipc

import android.os.IBinder
import com.erfangholami.androidsolidservices.api.resource.SolidResourceManager
import com.erfangholami.androidsolidservices.host.HostService
import com.erfangholami.androidsolidservices.host.HostSession
import com.erfangholami.androidsolidservices.host.access.AccessGuard
import com.erfangholami.androidsolidservices.host.binder.ResourceBinder
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class SolidShareResourceService : HostService() {

    @Inject
    lateinit var resourceManager: SolidResourceManager

    @Inject
    lateinit var session: HostSession

    @Inject
    lateinit var guard: AccessGuard

    override fun createBinder(): IBinder =
        ResourceBinder(
            resourceManager = resourceManager,
            session = session,
            guard = guard,
            scope = serviceScope,
            spoolDirectory = cacheDir,
        )
}
