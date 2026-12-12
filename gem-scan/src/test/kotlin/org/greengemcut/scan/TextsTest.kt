package org.greengemcut.scan

import org.greengemcut.scan.receive.PhotoReceiver
import org.greengemcut.texts.TextBundleCheck
import org.greengemcut.texts.Texts
import org.greengemcut.texts.UiLanguage
import org.junit.jupiter.api.io.TempDir
import java.awt.image.BufferedImage
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse.BodyHandlers
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The language files of gem-scan (ADR 0018): pair complete, English samples, no umlauts in the base file. */
class TextsTest {
    @TempDir
    lateinit var folder: Path

    @AfterTest
    fun reset() = Texts.reset()

    @Test
    fun `the language file pair is complete and consistent`() {
        val problems = TextBundleCheck.problems("org.greengemcut.scan.texts", javaClass.classLoader)
        assertTrue(problems.isEmpty(), problems.toString())
    }

    @Test
    fun `the english base file has no umlauts`() {
        val text =
            javaClass.classLoader
                .getResourceAsStream("org/greengemcut/scan/texts.properties")!!
                .reader(Charsets.UTF_8)
                .readText()
        assertFalse(text.any { it in "äöüÄÖÜß" }, "umlauts in the English base file")
    }

    @Test
    fun `a scan message is english in english`() {
        Texts.use(UiLanguage.ENGLISH)
        val result = PhotoCheck.check(BufferedImage(800, 600, BufferedImage.TYPE_INT_RGB))
        assertFalse(result.usable)
        assertTrue(result.message.startsWith("Photo too small (800 × 600 px)."), result.message)
        Texts.use(UiLanguage.GERMAN)
        val de = PhotoCheck.check(BufferedImage(800, 600, BufferedImage.TYPE_INT_RGB))
        assertTrue(de.message.startsWith("Foto zu klein (800 × 600 px)."), de.message)
    }

    @Test
    fun `the scan sheet pdf has an english title without umlauts in english`() {
        Texts.use(UiLanguage.ENGLISH)
        val pdf = ScanSheet.pdf()
        val text = String(pdf, Charsets.ISO_8859_1)
        assertTrue(text.contains("scan sheet for rough stones"), "English title in the PDF")
        assertFalse(text.any { it in "äöüÄÖÜß" }, "umlauts in the English PDF")
        Texts.use(UiLanguage.GERMAN)
        val de = String(ScanSheet.pdf(), Charsets.ISO_8859_1)
        assertTrue(de.contains("Scanbogen"), "German title in the PDF")
    }

    @Test
    fun `the receive page is english in english`() {
        val client = HttpClient.newHttpClient()
        Texts.use(UiLanguage.ENGLISH)
        PhotoReceiver.start(folder, 0) { }.use { receiver ->
            val request =
                HttpRequest
                    .newBuilder(URI("http://127.0.0.1:${receiver.port}/${receiver.token}/"))
                    .GET()
                    .build()
            val html = client.send(request, BodyHandlers.ofString()).body()
            assertTrue(html.contains("""<html lang="en">"""), html.take(200))
            assertTrue(html.contains("Take photo"), "English button")
            // The script is left out: it reads the answer fields datei, brauchbar and meldung, which are protocol.
            val visible = html.replace(Regex("<script>.*</script>", RegexOption.DOT_MATCHES_ALL), "")
            assertTrue(visible.contains("data-connection="), "the texts for the script are checked too")
            for (german in listOf("Foto", "Rohstein", "senden", "Senden", "Bogen", "Markierungen", "brauchbar")) {
                assertFalse(visible.contains(german), "German word '$german' in the English page")
            }
        }
        Texts.use(UiLanguage.GERMAN)
        PhotoReceiver.start(folder, 0) { }.use { receiver ->
            val request =
                HttpRequest
                    .newBuilder(URI("http://127.0.0.1:${receiver.port}/${receiver.token}/"))
                    .GET()
                    .build()
            val html = client.send(request, BodyHandlers.ofString()).body()
            assertTrue(html.contains("""<html lang="de">"""), html.take(200))
            assertTrue(html.contains("Fotos vom Rohstein"), "German title")
            assertTrue(html.contains("Foto aufnehmen"), "German button")
        }
    }
}
