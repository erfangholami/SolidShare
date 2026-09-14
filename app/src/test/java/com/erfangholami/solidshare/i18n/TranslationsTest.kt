package com.erfangholami.solidshare.i18n

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test
import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Every shipped language carries every translatable string, with the same format placeholders,
 * so a release cannot fall back to English mid-screen or crash on a missing `%1$s`.
 */
class TranslationsTest {

    @Test
    fun `every language translates every translatable string`() {
        val expected = translatableNames(DEFAULT)
        LANGUAGES.forEach { language ->
            assertEquals(
                "values-$language must translate exactly the translatable strings of values/",
                expected,
                names(File(RES_ROOT, "values-$language/strings.xml")),
            )
        }
    }

    @Test
    fun `placeholders match between english and every translation`() {
        val english = placeholders(DEFAULT)
        LANGUAGES.forEach { language ->
            val translated = placeholders(File(RES_ROOT, "values-$language/strings.xml"))
            english.forEach { (name, expected) ->
                translated[name]?.let { actual ->
                    assertEquals("values-$language: placeholders of '$name'", expected, actual)
                }
            }
        }
    }

    private fun translatableNames(file: File): Set<String> =
        entries(file)
            .filter { it.getAttribute("translatable") != "false" }
            .map { it.getAttribute("name") }
            .toSet()

    private fun names(file: File): Set<String> = entries(file).map { it.getAttribute("name") }.toSet()

    private fun placeholders(file: File): Map<String, List<String>> =
        entries(file).associate { element ->
            val text = if (element.tagName == "plurals") {
                element.getElementsByTagName("item").item(0).textContent
            } else {
                element.textContent
            }
            element.getAttribute("name") to PLACEHOLDER.findAll(text).map { it.value }.sorted().toList()
        }

    private fun entries(file: File): List<Element> {
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val root = document.documentElement
        val children = root.childNodes
        return (0 until children.length)
            .mapNotNull { children.item(it) as? Element }
            .filter { it.tagName == "string" || it.tagName == "plurals" }
    }

    private companion object {
        val RES_ROOT: File = listOf(File("src/main/res"), File("app/src/main/res")).first { it.isDirectory }
        val DEFAULT: File = File(RES_ROOT, "values/strings.xml")
        val LANGUAGES = listOf("de", "es", "fr", "it")
        val PLACEHOLDER = Regex("""%(\d+\$)?[sd]""")
    }
}
