package com.erfangholami.solidshare.ipc

import com.erfangholami.androidsolidservices.api.datamodule.contacts.SolidContactsDataModule
import com.erfangholami.androidsolidservices.api.datamodule.tickets.SolidTicketsDataModule
import com.erfangholami.androidsolidservices.host.access.CachingModuleRootResolver
import com.erfangholami.androidsolidservices.host.access.DataModuleRootResolver
import com.erfangholami.androidsolidservices.host.access.ModuleRootResolver
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HostModuleRoots @Inject constructor(
    contacts: SolidContactsDataModule,
    tickets: SolidTicketsDataModule,
) : ModuleRootResolver {

    private val delegate = CachingModuleRootResolver(DataModuleRootResolver(contacts, tickets))

    override suspend fun rootContainers(moduleId: String, webId: String): List<String> =
        delegate.rootContainers(moduleId, webId)

    override fun invalidate(webId: String) {
        delegate.invalidate(webId)
    }
}
