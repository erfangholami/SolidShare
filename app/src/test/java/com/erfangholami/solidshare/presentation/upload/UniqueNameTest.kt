package com.erfangholami.solidshare.presentation.upload

import org.junit.Assert.assertEquals
import org.junit.Test

class UniqueNameTest {

    @Test
    fun `a free name is used as it is`() {
        assertEquals("trip.jpg", uniqueName("trip.jpg", setOf("other.jpg")))
    }

    @Test
    fun `a taken name is numbered before the extension`() {
        assertEquals("trip (1).jpg", uniqueName("trip.jpg", setOf("trip.jpg")))
        assertEquals(
            "trip (2).jpg",
            uniqueName("trip.jpg", setOf("trip.jpg", "trip (1).jpg")),
        )
    }

    @Test
    fun `a name without an extension is numbered at the end`() {
        assertEquals("notes (1)", uniqueName("notes", setOf("notes")))
    }

    @Test
    fun `a dotfile keeps its leading dot`() {
        assertEquals(".gitignore (1)", uniqueName(".gitignore", setOf(".gitignore")))
    }
}
