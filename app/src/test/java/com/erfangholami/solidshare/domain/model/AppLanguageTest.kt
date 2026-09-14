package com.erfangholami.solidshare.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class AppLanguageTest {

    @Test
    fun `fromTag reads the language out of a region tag, a list, and a legacy underscore form`() {
        assertEquals(AppLanguage.GERMAN, AppLanguage.fromTag("de-DE"))
        assertEquals(AppLanguage.SPANISH, AppLanguage.fromTag("es,en"))
        assertEquals(AppLanguage.FRENCH, AppLanguage.fromTag("fr_CA"))
        assertEquals(AppLanguage.ITALIAN, AppLanguage.fromTag("IT"))
    }

    @Test
    fun `fromTag falls back to system for nothing and for an unsupported language`() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag(null))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag(""))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag("nl-NL"))
    }

    @Test
    fun `matching walks the phone's locale list the way resource resolution does`() {
        assertEquals(
            AppLanguage.GERMAN,
            AppLanguage.matching(listOf(Locale("nl", "NL"), Locale("de", "AT"), Locale.ENGLISH)),
        )
        assertEquals(AppLanguage.ENGLISH, AppLanguage.matching(listOf(Locale.US)))
        assertNull(AppLanguage.matching(listOf(Locale("nl"), Locale("pt", "BR"))))
    }
}
