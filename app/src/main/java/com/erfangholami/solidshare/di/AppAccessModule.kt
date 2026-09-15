package com.erfangholami.solidshare.di

import com.erfangholami.solidshare.data.repo.apps.AppGrantRepository
import com.erfangholami.solidshare.data.repo.apps.AppGrantRepositoryImplementation
import com.erfangholami.solidshare.data.repo.datamodule.DataModuleLifecycle
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
interface AppAccessModule {

    @Binds
    @Singleton
    fun bindAppGrantRepository(
        implementation: AppGrantRepositoryImplementation,
    ): AppGrantRepository

    @Binds
    @IntoSet
    fun bindAppGrantsLifecycle(
        implementation: AppGrantRepositoryImplementation,
    ): DataModuleLifecycle
}
