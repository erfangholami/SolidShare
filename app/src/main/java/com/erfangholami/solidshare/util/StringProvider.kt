package com.erfangholami.solidshare.util

import android.content.Context
import androidx.annotation.StringRes
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StringProvider @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val appLocales: AppLocales,
) {
    fun getString(@StringRes id: Int, vararg formatArgs: Any): String {
        val localized = appLocales.localize(context)
        return if (formatArgs.isEmpty()) localized.getString(id)
        else localized.getString(id, *formatArgs)
    }
}
