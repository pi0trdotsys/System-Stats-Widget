package dev.pi0trdotsys.systemhud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The widget speaks Polish and English, with the same words as the app. */
class LanguageTest {
    private val res = File("src/main/res")
    private val english = strings("values")
    private val polish = strings("values-pl")

    @Test fun polishPhoneGetsPolishAndEveryOtherOneEnglish() {
        assertTrue(AppLanguage.isPolish(AppLanguage.SYSTEM, "pl"))
        assertFalse(AppLanguage.isPolish(AppLanguage.SYSTEM, "en"))
        assertFalse(AppLanguage.isPolish(AppLanguage.SYSTEM, "de"))
        assertFalse(AppLanguage.isPolish("en", "pl"))
        assertTrue(AppLanguage.isPolish("pl", "en"))
    }

    @Test fun bothLanguagesHaveTheSameTexts() {
        assertTrue(english.size > 20)
        assertEquals(english.keys, polish.keys)
        assertEquals(emptyList<String>(), (english + polish).filterValues { it.isBlank() }.keys.toList())
    }

    @Test fun captionsFitInATile() {
        for (texts in listOf(english, polish)) {
            for ((name, text) in texts) {
                if (name.startsWith("widget_sub_")) assertTrue("$name: $text", text.length <= 12)
                if (name.startsWith("widget_label_")) assertTrue("$name: $text", text.length <= 8)
            }
        }
    }

    @Test fun widgetAndAppUseTheSameWords() {
        val page = File("../../src/lib/i18n.ts").readText()
        val halves = listOf(page.substringAfter("const en = {").substringBefore("\n};"), page.substringAfter("const pl: ").substringBefore("\n};"))
        for ((texts, dictionary) in listOf(english, polish).zip(halves)) {
            val missing = texts.filterKeys { it.startsWith("widget_label_") || it.startsWith("widget_sub_") || it.startsWith("widget_badge_") }
                .filterValues { "\"$it\"" !in dictionary }
            assertEquals(emptyMap<String, String>(), missing)
        }
    }

    /** A word written straight into a layout or into the provider would be seen in one language only. */
    @Test fun wordsComeFromResources() {
        val samples = setOf("device_info.sh", "os", "dev", "soc", "GB", "MB", "Android 16 Baklava · API 36", "POCO F8 Ultra", "Snapdragon 8 Elite Gen 5", "2d 04h", "412 mA", "4850 mAh", "10.8 / 16GB", "190 / 256GB")
        val inLayouts = File(res, "layout").listFiles()!!.filter { it.name.startsWith("widget_") }.flatMap { file ->
            Regex("android:(?:text|contentDescription)=\"([^@\"][^\"]*)\"").findAll(file.readText()).map { it.groupValues[1] }
        }.filter { text -> text !in samples && Regex("\\p{L}{2}").containsMatchIn(text) }
        assertEquals(emptyList<String>(), inLayouts)

        val provider = File("src/main/java/dev/pi0trdotsys/systemhud/widget/SystemStatsWidgetProvider.kt").readText()
        val binding = provider.substringAfter("// ---- binding").substringBefore("private fun bindIntents")
            .replace(Regex("/\\*.*?\\*/", RegexOption.DOT_MATCHES_ALL), "").replace(Regex("(?m)//.*$"), "")
        val words = Regex("\"([^\"]*)\"").findAll(binding).map { it.groupValues[1] }
            .filter { Regex("(^|[ >?:])[a-zA-Z]{3,}( |$)").containsMatchIn(it) && !it.contains('%') }
            .filter { it !in setOf("ram", "disk", "batt", "temp", "down", "volt", "upt", "setBackgroundResource") }.toList()
        assertEquals(emptyList<String>(), words)
    }

    private fun strings(dir: String): Map<String, String> = File(res, dir).listFiles()!!.filter { it.extension == "xml" }.flatMap { file ->
        Regex("<string name=\"(\\w+)\">(.*?)</string>").findAll(file.readText()).map { it.groupValues[1] to it.groupValues[2] }
    }.toMap()
}
