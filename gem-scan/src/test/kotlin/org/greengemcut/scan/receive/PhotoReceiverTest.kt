package org.greengemcut.scan.receive

import boofcv.factory.fiducial.FactoryFiducial
import boofcv.struct.image.GrayU8
import org.greengemcut.scan.MarkerDetector
import org.junit.jupiter.api.io.TempDir
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpRequest.BodyPublishers
import java.net.http.HttpResponse
import java.net.http.HttpResponse.BodyHandlers
import java.nio.file.Path
import java.util.concurrent.CopyOnWriteArrayList
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PhotoReceiverTest {
    @TempDir
    lateinit var folder: Path

    private val client = HttpClient.newHttpClient()

    private fun start(): Pair<PhotoReceiver, MutableList<ReceivedPhoto>> {
        val received = CopyOnWriteArrayList<ReceivedPhoto>()
        return PhotoReceiver.start(folder, 0) { received.add(it) } to received
    }

    private fun get(
        receiver: PhotoReceiver,
        path: String,
    ): HttpResponse<String> {
        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:${receiver.port}$path")).GET().build()
        return client.send(request, BodyHandlers.ofString())
    }

    private fun post(
        receiver: PhotoReceiver,
        path: String,
        body: ByteArray,
    ): HttpResponse<String> {
        val request =
            HttpRequest
                .newBuilder(URI("http://127.0.0.1:${receiver.port}$path"))
                .POST(BodyPublishers.ofByteArray(body))
                .build()
        return client.send(request, BodyHandlers.ofString())
    }

    private fun jpegBytes(): ByteArray {
        val image = BufferedImage(64, 48, BufferedImage.TYPE_3BYTE_BGR)
        return ByteArrayOutputStream().also { ImageIO.write(image, "jpg", it) }.toByteArray()
    }

    /** A JPEG with an APP1 Exif segment that contains GPS text, inserted after SOI. */
    private fun jpegWithExifGps(): ByteArray {
        val jpeg = jpegBytes()
        val payload = "Exif\u0000\u0000".toByteArray(Charsets.ISO_8859_1) + "GPS-Latitude".toByteArray() + ByteArray(32)
        val app1 =
            ByteArrayOutputStream()
                .apply {
                    write(0xFF)
                    write(0xE1)
                    val length = payload.size + 2
                    write(length shr 8)
                    write(length and 0xFF)
                    write(payload)
                }.toByteArray()
        return jpeg.copyOf(2) + app1 + jpeg.copyOfRange(2, jpeg.size)
    }

    /** Names of the photos in [folder], without the `.gitignore` the receiver creates there. */
    private fun photosInFolder(): List<String> =
        folder
            .toFile()
            .listFiles { f -> f.name != ".gitignore" }!!
            .map { it.name }
            .sorted()

    private fun contains(
        haystack: ByteArray,
        needle: ByteArray,
    ): Boolean {
        outer@ for (i in 0..haystack.size - needle.size) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return true
        }
        return false
    }

    @Test
    fun `the page with the token answers html with the buttons and without modern js`() {
        val (receiver, _) = start()
        try {
            val response = get(receiver, "/${receiver.token}/")

            assertEquals(200, response.statusCode())
            assertTrue(
                response
                    .headers()
                    .firstValue("Content-Type")
                    .orElse("")
                    .contains("text/html"),
                response.headers().toString(),
            )
            val html = response.body()
            assertTrue(html.contains("Foto aufnehmen"), "button for the camera")
            assertTrue(html.contains("Fotos aus der Galerie"), "button for the gallery")
            assertFalse(html.contains("fetch("), "ES5 only: no fetch()")
            assertFalse(html.contains("=>"), "ES5 only: no arrow functions")
            assertFalse(html.contains("let "), "ES5 only: no let")
            // Old Android browsers do not open a file field that is display:none, even through its label.
            assertFalse(html.contains("display:none") || html.contains("display: none"), "file fields must not be display:none")
        } finally {
            receiver.close()
        }
    }

    @Test
    fun `without token and with a wrong token there is only 404`() {
        val (receiver, _) = start()
        try {
            assertEquals(404, get(receiver, "/").statusCode())
            assertEquals(404, get(receiver, "/falschertoken/").statusCode())
            assertEquals(404, get(receiver, "/${receiver.token}/egal").statusCode())
        } finally {
            receiver.close()
        }
    }

    @Test
    fun `a jpeg upload is saved with the same bytes and reported`() {
        val (receiver, received) = start()
        try {
            val jpeg = jpegBytes()
            val first = post(receiver, "/${receiver.token}/foto", jpeg)

            assertEquals(200, first.statusCode())
            assertTrue(first.body().contains("\"datei\":\"foto-001.jpg\""), first.body())
            val saved = folder.resolve("foto-001.jpg")
            assertTrue(saved.toFile().exists())
            assertEquals(
                jpeg.toList(),
                java.nio.file.Files
                    .readAllBytes(saved)
                    .toList(),
                "same bytes",
            )
            assertEquals(1, received.size)
            assertEquals(saved, received[0].file)

            val second = post(receiver, "/${receiver.token}/foto", jpeg)
            assertTrue(second.body().contains("\"datei\":\"foto-002.jpg\""), second.body())
            assertEquals(listOf("foto-001.jpg", "foto-002.jpg"), photosInFolder(), "no temporary files left")
            assertEquals(2, received.size)
        } finally {
            receiver.close()
        }
    }

    @Test
    fun `the page script reads only fields that the server sends`() {
        val (receiver, _) = start()
        try {
            val page = get(receiver, "/${receiver.token}/").body()
            val read = Regex("response\\.(\\w+)").findAll(page).map { it.groupValues[1] }.toSet()
            val answer = post(receiver, "/${receiver.token}/foto", jpegBytes()).body()
            val sent = Regex("\"(\\w+)\":").findAll(answer).map { it.groupValues[1] }.toSet()
            assertTrue(read.isNotEmpty(), page)
            assertTrue(sent.containsAll(read), "page reads $read, server sends $sent")
        } finally {
            receiver.close()
        }
    }

    @Test
    fun `a text upload is rejected with 415 and writes nothing`() {
        val (receiver, received) = start()
        try {
            val response = post(receiver, "/${receiver.token}/foto", "hallo welt".toByteArray())

            assertEquals(415, response.statusCode())
            assertTrue(photosInFolder().isEmpty(), "no file written")
            assertTrue(received.isEmpty())
        } finally {
            receiver.close()
        }
    }

    @Test
    fun `an upload over 30 MB is rejected with 413`() {
        val (receiver, received) = start()
        try {
            val big = ByteArray((PhotoReceiver.MAX_UPLOAD_BYTES + 1).toInt())
            big[0] = 0xFF.toByte()
            big[1] = 0xD8.toByte()
            big[2] = 0xFF.toByte()
            val response = post(receiver, "/${receiver.token}/foto", big)

            assertEquals(413, response.statusCode())
            assertTrue(photosInFolder().isEmpty(), "no file written")
            assertTrue(received.isEmpty())
        } finally {
            receiver.close()
        }
    }

    @Test
    fun `an upload with exif is saved without exif and with the same pixels`() {
        val (receiver, received) = start()
        try {
            val jpeg = jpegWithExifGps()
            val response = post(receiver, "/${receiver.token}/foto", jpeg)

            assertEquals(200, response.statusCode())
            val saved = folder.resolve("foto-001.jpg")
            val savedBytes =
                java.nio.file.Files
                    .readAllBytes(saved)
            assertFalse(contains(savedBytes, "Exif\u0000\u0000".toByteArray(Charsets.ISO_8859_1)), "no Exif left")
            assertFalse(contains(savedBytes, "GPS-Latitude".toByteArray()), "no GPS text left")
            val original = ImageIO.read(jpeg.inputStream())
            val stripped = ImageIO.read(saved.toFile())
            assertEquals(original.width, stripped.width)
            assertEquals(original.height, stripped.height)
            assertEquals(original.getRGB(10, 10), stripped.getRGB(10, 10))
            assertEquals(1, received.size)
        } finally {
            receiver.close()
        }
    }

    @Test
    fun `an unreadable image structure is rejected with 415 and the message`() {
        val (receiver, received) = start()
        try {
            // JPEG magic, but the first segment length runs past the end of the file.
            val broken = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0x7F.toByte(), 0x10.toByte(), 1, 2, 3)
            val response = post(receiver, "/${receiver.token}/foto", broken)

            assertEquals(415, response.statusCode())
            assertTrue(response.body().contains("Bild kann nicht gelesen werden."), response.body())
            assertTrue(photosInFolder().isEmpty(), "no file written")
            assertTrue(received.isEmpty())
        } finally {
            receiver.close()
        }
    }

    @Test
    fun `the 101st photo is rejected with 409`() {
        val (receiver, _) = start()
        try {
            val jpeg = jpegBytes()
            for (i in 1..PhotoReceiver.MAX_PHOTOS) {
                assertEquals(200, post(receiver, "/${receiver.token}/foto", jpeg).statusCode(), "photo $i")
            }
            val response = post(receiver, "/${receiver.token}/foto", jpeg)

            assertEquals(409, response.statusCode())
            assertTrue(response.body().contains("Genug Fotos"), response.body())
            assertEquals(PhotoReceiver.MAX_PHOTOS, folder.toFile().listFiles { f -> f.name.startsWith("foto-") }!!.size)
        } finally {
            receiver.close()
        }
    }

    @Test
    fun `responses carry nosniff and no-referrer headers, the page also the csp`() {
        val (receiver, _) = start()
        try {
            val page = get(receiver, "/${receiver.token}/")
            assertEquals("nosniff", page.headers().firstValue("X-Content-Type-Options").orElse(""))
            assertEquals("no-referrer", page.headers().firstValue("Referrer-Policy").orElse(""))
            assertEquals(PhotoReceiver.PAGE_CSP, page.headers().firstValue("Content-Security-Policy").orElse(""))

            val missing = get(receiver, "/falschertoken/")
            assertEquals(404, missing.statusCode())
            assertEquals("nosniff", missing.headers().firstValue("X-Content-Type-Options").orElse(""))
            assertEquals("no-referrer", missing.headers().firstValue("Referrer-Policy").orElse(""))
        } finally {
            receiver.close()
        }
    }

    @Test
    fun `only loopback and private ipv4 senders are allowed`() {
        for (allowed in listOf("127.0.0.1", "::1", "192.168.1.5", "10.0.0.2", "172.16.0.1", "172.31.255.255")) {
            assertTrue(PhotoReceiver.isAllowedSender(java.net.InetAddress.getByName(allowed)), allowed)
        }
        for (denied in listOf("8.8.8.8", "172.32.0.1", "169.254.1.1", "100.64.0.1", "2001:db8::1")) {
            assertFalse(PhotoReceiver.isAllowedSender(java.net.InetAddress.getByName(denied)), denied)
        }
    }

    @Test
    fun `start creates the ignore file and keeps an existing one`() {
        val (receiver, _) = start()
        try {
            val ignore = folder.resolve(".gitignore")
            assertTrue(
                java.nio.file.Files
                    .exists(ignore),
            )
            assertTrue(ignore.toFile().readText().contains("*.jpg"))
        } finally {
            receiver.close()
        }

        java.nio.file.Files
            .writeString(folder.resolve(".gitignore"), "# meine eigene Datei\n")
        val (second, _) = start()
        try {
            assertEquals("# meine eigene Datei\n", folder.resolve(".gitignore").toFile().readText())
        } finally {
            second.close()
        }
    }

    @Test
    fun `after close there is no connection anymore`() {
        val (receiver, _) = start()
        val path = "/${receiver.token}/"
        receiver.close()

        assertFailsWith<java.net.ConnectException> { get(receiver, path) }
    }

    @Test
    fun `the qr code decodes back to the same url`() {
        val (receiver, _) = start()
        try {
            val address = receiver.testAddress
            val image = receiver.qrCode(address, 360)

            val detector = FactoryFiducial.qrcode<GrayU8>(null, GrayU8::class.java)
            detector.process(MarkerDetector.gray(image))
            val detections = detector.detections
            assertEquals(1, detections.size, "one QR code in the image")
            assertEquals(address.toString(), detections[0].message)
        } finally {
            receiver.close()
        }
    }
}
