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
            assertEquals(listOf("foto-001.jpg", "foto-002.jpg"), folder.toFile().list()!!.sorted(), "no temporary files left")
            assertEquals(2, received.size)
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
            assertTrue(folder.toFile().list().isEmpty(), "no file written")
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
            assertTrue(folder.toFile().list().isEmpty(), "no file written")
            assertTrue(received.isEmpty())
        } finally {
            receiver.close()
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
