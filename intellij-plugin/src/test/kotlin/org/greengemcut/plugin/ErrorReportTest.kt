package org.greengemcut.plugin

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * The report texts come from the plugin bundle; the tests run with the platform language German
 * (see [PluginTestLocale]), so the German texts are asserted.
 */
class ErrorReportTest : BasePlatformTestCase() {
    override fun setUp() {
        super.setUp()
        PluginTestLocale.useGerman()
    }

    private fun report(
        trace: String = "java.lang.IllegalStateException: kaputt\n\tat org.greengemcut.X.y(X.kt:1)",
        description: String? = "Beim Öffnen der Datei",
    ) = ErrorReport("kaputt", listOf(trace), description, listOf("GreenGemCut 0.1.0", "Linux 6.0"))

    private fun parameter(
        url: String,
        name: String,
    ): String =
        URLDecoder.decode(
            url.substringAfter("$name=").substringBefore('&'),
            StandardCharsets.UTF_8,
        )

    fun testOpensANewIssueInTheGreenGemCutRepository() {
        val url = report().issueUrl("/home/anna")

        assertTrue(url, url.startsWith(ErrorReport.NEW_ISSUE + "?"))
        assertEquals("Fehler: kaputt", parameter(url, "title"))
        val body = parameter(url, "body")
        assertTrue(body, body.contains("Beim Öffnen der Datei"))
        assertTrue(body, body.contains("- GreenGemCut 0.1.0"))
        assertTrue(body, body.contains("at org.greengemcut.X.y(X.kt:1)"))
    }

    fun testPathsInTheHomeFolderAreShortened() {
        val url = report(trace = "java.io.IOException: /home/anna/steine/a.grcode").issueUrl("/home/anna")

        val body = parameter(url, "body")
        assertFalse(body, body.contains("/home/anna"))
        assertTrue(body, body.contains("~/steine/a.grcode"))
    }

    fun testLongStackTracesAreCutToFitIntoTheAddress() {
        val trace = "java.lang.Error: tief\n" + (1..2000).joinToString("\n") { "\tat org.greengemcut.Deep.f$it(Deep.kt:$it)" }

        val url = report(trace = trace, description = "x".repeat(10_000)).issueUrl(null)

        assertTrue(url.length.toString(), url.length <= ErrorReport.MAX_ENCODED_LENGTH + ErrorReport.NEW_ISSUE.length + 20)
        assertTrue(parameter(url, "body").contains("…(gekürzt)"))
    }

    fun testWithoutADescriptionTheUserIsAskedForOne() {
        assertTrue(parameter(report(description = null).issueUrl(null), "body").contains("(bitte kurz beschreiben)"))
    }
}
