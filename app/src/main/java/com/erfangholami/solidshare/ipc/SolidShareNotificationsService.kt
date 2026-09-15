package com.erfangholami.solidshare.ipc

import android.os.IBinder
import com.erfangholami.androidsolidservices.api.notifications.NotificationsManager
import com.erfangholami.androidsolidservices.host.HostService
import com.erfangholami.androidsolidservices.host.access.AccessGuard
import com.erfangholami.androidsolidservices.host.binder.NotificationsBinder
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class SolidShareNotificationsService : HostService() {

    @Inject
    lateinit var notificationsManager: NotificationsManager

    @Inject
    lateinit var guard: AccessGuard

    override fun createBinder(): IBinder =
        NotificationsBinder(
            notificationsManager = notificationsManager,
            guard = guard,
            scope = serviceScope,
        )
}
