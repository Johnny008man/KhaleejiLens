package com.khaleejilens.ui.i18n

import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Guards the translation catalogues: a key added to the default locale must reach every locale. */
class StringCatalogTest {

    @Test
    fun everyLocaleHasTheSameKeysAsTheDefaultCatalogue() {
        val res = listOf(File("src/main/res"), File("app/src/main/res")).first { it.isDirectory }
        val base = keys(File(res, "values/strings.xml"))
        assertTrue("values/strings.xml has no string keys", base.isNotEmpty())

        val locales = res.listFiles()
            .orEmpty()
            .filter { it.isDirectory && LOCALE_FOLDER.matches(it.name) }
            .sortedBy { it.name }
        assertTrue("no translated locale folders found under ${res.path}", locales.isNotEmpty())

        locales.forEach { folder ->
            val file = File(folder, "strings.xml")
            assertTrue("${folder.name} has no strings.xml", file.isFile)
            val missing = base - keys(file)
            assertTrue("${folder.name} is missing: ${missing.sorted()}", missing.isEmpty())
            val extra = keys(file) - base
            assertTrue("${folder.name} has unknown keys: ${extra.sorted()}", extra.isEmpty())
        }
    }

    private fun keys(file: File): Set<String> {
        val nodes = DocumentBuilderFactory.newInstance()
            .newDocumentBuilder()
            .parse(file)
            .getElementsByTagName("string")
        return (0 until nodes.length)
            .map { (nodes.item(it) as Element).getAttribute("name") }
            .toSet()
    }

    private companion object {
        val LOCALE_FOLDER = Regex("values-[a-z]{2}(-r[A-Z]{2})?")
    }
}
