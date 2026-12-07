package dev.apex.strings

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/**
 * Validates the English Android string dictionary (`values/`). Runs on the JVM without Android.
 */
class StringResourceParityTest {
    private val res = File("src/main/res")

    private data class Entry(val name: String, val signatures: Map<String, List<String>>, val translatable: Boolean)

    private fun parse(dir: String): Map<String, Entry> {
        val files = File(res, dir).listFiles { f -> f.name.startsWith("strings") && f.extension == "xml" }.orEmpty()
        assertTrue("$dir has string files", files.isNotEmpty())
        val out = linkedMapOf<String, Entry>()
        val factory = DocumentBuilderFactory.newInstance()
        for (file in files.sortedBy { it.name }) {
            val root = factory.newDocumentBuilder().parse(file).documentElement
            val children = root.childNodes
            for (i in 0 until children.length) {
                val node = children.item(i) as? Element ?: continue
                val name = node.getAttribute("name")
                val translatable = node.getAttribute("translatable") != "false"
                val signatures = when (node.tagName) {
                    "string" -> mapOf("" to placeholders(node.textContent))

                    "plurals" -> {
                        val items = node.getElementsByTagName("item")
                        (0 until items.length).associate { idx ->
                            val item = items.item(idx) as Element
                            item.getAttribute("quantity") to placeholders(item.textContent)
                        }
                    }

                    "string-array" -> {
                        val items = node.getElementsByTagName("item")
                        (0 until items.length).associate { idx -> idx.toString() to placeholders(items.item(idx).textContent) }
                    }

                    else -> error("Unexpected <${node.tagName}> in ${file.name}")
                }
                val key = "${node.tagName}:$name"
                assertTrue("Duplicate $key in $dir", out.put(key, Entry(name, signatures, translatable)) == null)
            }
        }
        return out
    }

    private fun placeholders(text: String): List<String> =
        Regex("%(\\d+\\$)?[-#+ 0,(]*\\d*(\\.\\d+)?[sdfxXc%]").findAll(text).map { it.value }.filter { it != "%%" }.sorted().toList()

    private val en by lazy { parse("values") }

    @Test
    fun placeholderSignaturesMatchAcrossQuantities() {
        for ((key, english) in en) {
            val signatures = english.signatures.values.toSet()
            assertEquals("$key: every quantity uses the same placeholders", 1, signatures.size)
        }
    }

    @Test
    fun pluralsCoverTheRequiredQuantities() {
        for ((key, entry) in en.filterKeys { it.startsWith("plurals:") }) {
            assertTrue("$key needs one/other", entry.signatures.keys.containsAll(listOf("one", "other")))
        }
    }

    @Test
    fun copyFollowsTheVoiceRules() {
        val texts = File(res, "values").listFiles().orEmpty().filter { it.name.startsWith("strings") }.map { it.readText() }
        for (text in texts) {
            assertTrue("Use the typographic ellipsis (…)", !text.contains("..."))
            assertTrue("Never \"OK\" on a button", !Regex(">\\s*OK\\s*<").containsMatchIn(text))
            assertTrue("Use ’ instead of an escaped straight apostrophe", !text.contains("\\'"))
            assertTrue("Use “…” instead of escaped straight quotes in English", !text.contains("\\\""))
        }
    }
}
