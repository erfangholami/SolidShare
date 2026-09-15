package com.erfangholami.solidshare.ipc

import android.os.IBinder
import com.erfangholami.androidsolidservices.host.HostService
import com.erfangholami.androidsolidservices.host.HostSession
import com.erfangholami.androidsolidservices.host.access.AccessGuard
import com.erfangholami.androidsolidservices.host.binder.AuthenticatorBinder
import com.erfangholami.androidsolidservices.host.grant.AppGrantStore
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class SolidShareAuthenticatorService : HostService() {

    @Inject
    lateinit var session: HostSession

    @Inject
    lateinit var grants: AppGrantStore

    @Inject
    lateinit var guard: AccessGuard

    override fun createBinder(): IBinder =
        AuthenticatorBinder(
            session = session,
            grants = grants,
            guard = guard,
            scope = serviceScope,
        )
}
