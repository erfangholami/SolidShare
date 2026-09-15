package com.erfangholami.solidshare.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.erfangholami.androidsolidservices.api.auth.Authenticator
import com.erfangholami.androidsolidservices.api.datamodule.contacts.SolidContactsDataModule
import com.erfangholami.androidsolidservices.api.datamodule.tickets.SolidTicketsDataModule
import com.erfangholami.androidsolidservices.api.notifications.NotificationsManager
import com.erfangholami.androidsolidservices.api.resource.SolidResourceManager
import com.erfangholami.androidsolidservices.api.sharing.SharingManager
import com.erfangholami.androidsolidservices.host.AuthenticatorHostSession
import com.erfangholami.androidsolidservices.host.HostSession
import com.erfangholami.androidsolidservices.host.access.AccessGuard
import com.erfangholami.androidsolidservices.host.access.AccessPolicy
import com.erfangholami.androidsolidservices.host.access.ModuleRootResolver
import com.erfangholami.androidsolidservices.host.access.ScopedAccessPolicy
import com.erfangholami.androidsolidservices.host.grant.AppGrantStore
import com.erfangholami.androidsolidservices.host.grant.DataStoreAppGrantStore
import com.erfangholami.solidshare.ipc.HostModuleRoots
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object SolidApiModule {

    @Provides
    @Singleton
    fun provideAuthenticator(
        @ApplicationContext context: Context,
    ): Authenticator = Authenticator.getInstance(context)

    @Provides
    @Singleton
    fun provideSolidResourceManager(
        authenticator: Authenticator,
    ): SolidResourceManager = SolidResourceManager.getInstance(authenticator)

    @Provides
    @Singleton
    fun provideSharingManager(
        authenticator: Authenticator,
    ): SharingManager = SharingManager.getInstance(authenticator)

    @Provides
    @Singleton
    fun provideNotificationsManager(
        authenticator: Authenticator,
    ): NotificationsManager = NotificationsManager.getInstance(authenticator)

    @Provides
    @Singleton
    fun provideSolidContactsDataModule(
        authenticator: Authenticator,
    ): SolidContactsDataModule = SolidContactsDataModule.getInstance(authenticator)

    @Provides
    @Singleton
    fun provideSolidTicketsDataModule(
        authenticator: Authenticator,
    ): SolidTicketsDataModule = SolidTicketsDataModule.getInstance(authenticator)

    @Provides
    @Singleton
    fun provideHostSession(
        authenticator: Authenticator,
    ): HostSession = AuthenticatorHostSession(authenticator)

    @Provides
    @Singleton
    fun provideAppGrantStore(
        dataStore: DataStore<Preferences>,
    ): AppGrantStore = DataStoreAppGrantStore(dataStore)

    @Provides
    @Singleton
    fun provideModuleRootResolver(
        resolver: HostModuleRoots,
    ): ModuleRootResolver = resolver

    @Provides
    @Singleton
    fun provideAccessPolicy(
        grants: AppGrantStore,
        moduleRoots: ModuleRootResolver,
    ): AccessPolicy = ScopedAccessPolicy(grants, moduleRoots)

    @Provides
    @Singleton
    fun provideAccessGuard(
        session: HostSession,
        policy: AccessPolicy,
    ): AccessGuard = AccessGuard(session, policy)
}
