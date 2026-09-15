package com.erfangholami.solidshare.ipc

import android.os.IBinder
import com.erfangholami.androidsolidservices.api.datamodule.contacts.SolidContactsDataModule
import com.erfangholami.androidsolidservices.api.datamodule.tickets.SolidTicketsDataModule
import com.erfangholami.androidsolidservices.host.HostService
import com.erfangholami.androidsolidservices.host.access.AccessGuard
import com.erfangholami.androidsolidservices.host.access.ModuleRootResolver
import com.erfangholami.androidsolidservices.host.binder.DataModulesBinder
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class SolidShareDataModulesService : HostService() {

    @Inject
    lateinit var contactsDataModule: SolidContactsDataModule

    @Inject
    lateinit var ticketsDataModule: SolidTicketsDataModule

    @Inject
    lateinit var guard: AccessGuard

    @Inject
    lateinit var moduleRoots: ModuleRootResolver

    override fun createBinder(): IBinder =
        DataModulesBinder(
            contactsDataModule = contactsDataModule,
            ticketsDataModule = ticketsDataModule,
            guard = guard,
            moduleRoots = moduleRoots,
            scope = serviceScope,
        )
}
