package com.erfangholami.solidshare.domain.model

import java.util.Locale

enum class AppLanguage(val tag: String?) {
    SYSTEM(null),
    ENGLISH("en"),
    GERMAN("de"),
    SPANISH("es"),
    FRENCH("fr"),
    ITALIAN("it");

    companion object {
        val supported: List<AppLanguage> = entries.filter { it.tag != null }

        fun fromTag(tag: String?): AppLanguage {
            val language = tag
                ?.substringBefore(',')
                ?.substringBefore('-')
                ?.substringBefore('_')
                ?.lowercase()
                ?.takeIf { it.isNotEmpty() }
                ?: return SYSTEM
            return supported.firstOrNull { it.tag == language } ?: SYSTEM
        }

        fun matching(locales: List<Locale>): AppLanguage? = locales.firstNotNullOfOrNull { locale ->
            supported.firstOrNull { it.tag == locale.language.lowercase() }
        }
    }
}

enum class ThemeMode {
    SYSTEM, LIGHT, DARK;

    companion object {
        fun fromName(name: String?): ThemeMode =
            entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

data class Settings(
    val hasCompletedOnboarding: Boolean,
    val themeMode: ThemeMode,
) {
    companion object {
        val Default = Settings(
            hasCompletedOnboarding = false,
            themeMode = ThemeMode.SYSTEM,
        )
    }
}
