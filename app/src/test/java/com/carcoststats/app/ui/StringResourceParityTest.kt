package com.carcoststats.app.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guards the translations: a Hindi string that drops or renumbers a placeholder such as %1$s
 * crashes at runtime (or shows the wrong value), and the compiler cannot catch it.
 */
class StringResourceParityTest {
    private fun resFile(dir: String): File =
        listOf("src/main/res/$dir/strings.xml", "app/src/main/res/$dir/strings.xml")
            .map(::File).first { it.exists() }

    private fun entries(file: File): Map<String, String> {
        val text = file.readText(Charsets.UTF_8)
        val rx = Regex("""<(string|plurals) name="([^"]+)"[^>]*>(.*?)</\1>""", RegexOption.DOT_MATCHES_ALL)
        return rx.findAll(text).associate { it.groupValues[2] to it.groupValues[3] }
    }

    private fun placeholders(s: String): Set<String> =
        Regex("""%(\d+)\$""").findAll(s).map { it.groupValues[1] }.toSet()

    @Test
    fun translatedStringsKeepTheSamePlaceholders() {
        val en = entries(resFile("values"))
        val hi = entries(resFile("values-hi"))
        val mismatched = hi.filter { (key, value) -> en[key] != null && placeholders(en.getValue(key)) != placeholders(value) }.keys
        assertTrue("Placeholder mismatch in values-hi for: $mismatched", mismatched.isEmpty())
    }

    @Test
    fun translationsDoNotDefineKeysMissingFromEnglish() {
        val en = entries(resFile("values"))
        val hi = entries(resFile("values-hi"))
        val orphans = hi.keys - en.keys
        assertTrue("Keys only in values-hi: $orphans", orphans.isEmpty())
    }

    @Test
    fun englishAndHindiHaveSameKeys() {
        val en = entries(resFile("values"))
        val hi = entries(resFile("values-hi"))
        val missing = en.keys - hi.keys
        assertTrue("Keys missing from values-hi: $missing", missing.isEmpty())
    }

    @Test
    fun everyHindiStringWithEnglishWordsIsTranslated() {
        val en = entries(resFile("values"))
        val hi = entries(resFile("values-hi"))
        val devanagari = Regex("""[\u0900-\u097F]""")
        val placeholdersAndEscapes = Regex("""%\d+\$[sd]|\\.|&\w+;""")
        val latinWord = Regex("""[A-Za-z]{3,}""")
        val untranslated = hi.filter { (key, value) ->
            val source = en[key] ?: return@filter false
            latinWord.containsMatchIn(source.replace(placeholdersAndEscapes, "")) && !devanagari.containsMatchIn(value)
        }.keys
        assertTrue("Untranslated keys in values-hi: $untranslated", untranslated.isEmpty())
    }

    @Test
    fun stringsWithEdgeSpacesAreQuoted() {
        // aapt2 trims unquoted leading/trailing spaces, which glued "Next reminder:" onto the date.
        for (dir in listOf("values", "values-hi")) {
            val text = resFile(dir).readText(Charsets.UTF_8)
            val rx = Regex("""<(?:string name="[^"]+"[^>]*|item quantity="[^"]+")>(.*?)</(?:string|item)>""", RegexOption.DOT_MATCHES_ALL)
            val bad = rx.findAll(text).map { it.groupValues[1] }
                .filter { (it.startsWith(" ") || it.endsWith(" ")) && !(it.startsWith("\"") && it.endsWith("\"")) }
                .toList()
            assertTrue("Unquoted edge spaces in $dir: $bad", bad.isEmpty())
        }
    }
}
