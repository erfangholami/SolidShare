package com.erfangholami.solidshare.util

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.erfangholami.solidshare.domain.model.AppLanguage
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppLocales @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {

    private val prefs by lazy { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }

    @Volatile
    private var localized: Pair<String, Context>? = null

    fun selected(): AppLanguage = AppLanguage.fromTag(selectedTag())

    fun effective(): AppLanguage =
        selected().takeIf { it != AppLanguage.SYSTEM }
            ?: AppLanguage.matching(systemLocales())
            ?: AppLanguage.ENGLISH

    fun apply(language: AppLanguage) {
        prefs.edit().putString(KEY_TAG, language.tag.orEmpty()).apply()
        localized = null
        AppCompatDelegate.setApplicationLocales(
            language.tag?.let(LocaleListCompat::forLanguageTags)
                ?: LocaleListCompat.getEmptyLocaleList(),
        )
    }

    fun localize(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return base
        val tag = selectedTag() ?: return base
        localized?.takeIf { it.first == tag }?.let { return it.second }
        return withLocales(base, tag).also { localized = tag to it }
    }

    private fun selectedTag(): String? = selectedTag(prefs)

    private fun systemLocales(): List<Locale> {
        val list = Resources.getSystem().configuration.locales
        return (0 until list.size()).map { list[it] }
    }

    companion object {
        private const val PREFS_NAME = "app_locale"
        private const val KEY_TAG = "language_tag"

        /**
         * [context] with the app's chosen language applied, for code that has no injected
         * [AppLocales] — notification builders running in a worker, for instance. On Android 13+
         * the platform already applies the per-app language to every context, so the context
         * comes back unchanged.
         */
        fun localized(context: Context): Context {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return context
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val tag = selectedTag(prefs) ?: return context
            return withLocales(context, tag)
        }

        private fun selectedTag(prefs: android.content.SharedPreferences): String? {
            val requested = AppCompatDelegate.getApplicationLocales()
            if (!requested.isEmpty) return requested.toLanguageTags()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return null
            return prefs.getString(KEY_TAG, null)?.takeIf { it.isNotEmpty() }
        }

        private fun withLocales(base: Context, tag: String): Context {
            val configuration = Configuration(base.resources.configuration).apply {
                setLocales(LocaleList.forLanguageTags(tag))
            }
            return base.createConfigurationContext(configuration)
        }
    }
}
