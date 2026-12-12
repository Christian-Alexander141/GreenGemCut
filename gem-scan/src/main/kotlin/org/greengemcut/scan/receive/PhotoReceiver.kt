package org.greengemcut.scan.receive

import boofcv.alg.fiducial.qrcode.QrCodeEncoder
import boofcv.alg.fiducial.qrcode.QrCodeGeneratorImage
import boofcv.struct.image.GrayU8
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import org.greengemcut.scan.PhotoCheck
import org.greengemcut.scan.PhotoCheckResult
import org.greengemcut.scan.PhotoMetadata
import org.greengemcut.scan.RoughFiles
import org.greengemcut.scan.ScanTexts
import org.greengemcut.texts.Texts
import java.awt.Color
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.awt.image.DataBufferByte
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.logging.Level
import java.util.logging.Logger

/** A photo that arrived from the phone and was saved in the folder. */
data class ReceivedPhoto(
    val file: Path,
    val check: PhotoCheckResult,
)

/**
 * Receives photos from a phone in the home network while the photo page of the cut wizard is open (ADR 0016).
 * The page lives under a random token; nothing is sent to the internet. Close it as soon as the page is left.
 *
 * Plain JDK HTTP server ([HttpServer]), no IntelliJ, no third-party web library (ADR 0001).
 */
class PhotoReceiver private constructor(
    val folder: Path,
    internal val token: String,
    private val server: HttpServer,
    private val executor: ExecutorService,
    private val listener: (ReceivedPhoto) -> Unit,
) : AutoCloseable {
    /** The port the server listens on. */
    val port: Int get() = server.address.port

    /** One address per usable network address of this computer, best first, e.g. `http://<address>:<port>/<token>/`. */
    val addresses: List<URI> = localAddresses().map { URI("http://${it.hostAddress}:$port/$token/") }

    /** Loopback address of the page, for tests. */
    internal val testAddress: URI get() = URI("http://127.0.0.1:$port/$token/")

    private val page: ByteArray =
        renderPage(
            PhotoReceiver::class.java.getResourceAsStream("/org/greengemcut/scan/receive/index.html")?.readBytes()
                ?: error("Ressource receive/index.html fehlt im Klassenpfad"),
        )

    /** The QR code for [address] as an image of [size] × [size] px with a white border. */
    fun qrCode(
        address: URI,
        size: Int = 360,
    ): BufferedImage {
        val qr = QrCodeEncoder().addAutomatic(address.toString()).fixate()
        val generator = QrCodeGeneratorImage(1)
        generator.borderModule = 4
        generator.render(qr)
        val gray = generator.getGray()
        val image = BufferedImage(size, size, BufferedImage.TYPE_BYTE_GRAY)
        val g = image.createGraphics()
        try {
            g.color = Color.WHITE
            g.fillRect(0, 0, size, size)
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR)
            g.drawImage(toImage(gray), 0, 0, size, size, null)
        } finally {
            g.dispose()
        }
        return image
    }

    override fun close() {
        server.stop(0)
        executor.shutdownNow()
    }

    /** Photos saved in this session; at most [MAX_PHOTOS]. */
    private var photoCount = 0

    private fun handle(exchange: HttpExchange) {
        try {
            exchange.responseHeaders.add("X-Content-Type-Options", "nosniff")
            exchange.responseHeaders.add("Referrer-Policy", "no-referrer")
            if (!isAllowedSender(exchange.remoteAddress.address)) {
                exchange.sendResponseHeaders(403, -1)
                exchange.close()
                return
            }
            // The token is the first path segment, compared time-constant; anything else is 404.
            val path = exchange.requestURI.path.removePrefix("/")
            val first = path.substringBefore('/')
            if (!MessageDigest.isEqual(first.toByteArray(Charsets.UTF_8), token.toByteArray(Charsets.UTF_8))) {
                notFound(exchange)
                return
            }
            val suffix = path.removePrefix(first).removePrefix("/")
            when {
                suffix.isEmpty() && exchange.requestMethod == "GET" -> sendPage(exchange)
                suffix == "foto" && exchange.requestMethod == "POST" -> handleUpload(exchange)
                else -> notFound(exchange)
            }
        } catch (e: Exception) {
            LOG.log(Level.WARNING, "Photo receiver: request failed", e)
            exchange.close()
        }
    }

    private fun sendPage(exchange: HttpExchange) {
        exchange.responseHeaders.add("Content-Type", "text/html; charset=utf-8")
        exchange.responseHeaders.add("Cache-Control", "no-store")
        exchange.responseHeaders.add("Content-Security-Policy", PAGE_CSP)
        exchange.sendResponseHeaders(200, page.size.toLong())
        exchange.responseBody.use { it.write(page) }
    }

    private fun handleUpload(exchange: HttpExchange) {
        if (synchronized(this) { photoCount >= MAX_PHOTOS }) {
            sendJson(exchange, 409, """{"meldung":"${jsonEscape(ScanTexts.get("receive.tooMany", MAX_PHOTOS))}"}""")
            return
        }
        val declared = exchange.requestHeaders.getFirst("Content-Length")?.toLongOrNull()
        if (declared != null && declared > MAX_UPLOAD_BYTES) {
            exchange.responseHeaders.add("Connection", "close")
            exchange.sendResponseHeaders(413, -1)
            exchange.close()
            return
        }
        val body =
            exchange.requestBody.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    total += n
                    if (total > MAX_UPLOAD_BYTES) return@use null
                    out.write(buffer, 0, n)
                }
                out.toByteArray()
            }
        if (body == null) {
            exchange.responseHeaders.add("Connection", "close")
            exchange.sendResponseHeaders(413, -1)
            exchange.close()
            return
        }
        val kind =
            when {
                body.size >= 3 && body[0] == 0xFF.toByte() && body[1] == 0xD8.toByte() && body[2] == 0xFF.toByte() -> "jpg"
                body.size >= 8 &&
                    body[0] == 0x89.toByte() &&
                    body[1] == 0x50.toByte() &&
                    body[2] == 0x4E.toByte() &&
                    body[3] == 0x47.toByte() &&
                    body[4] == 0x0D.toByte() &&
                    body[5] == 0x0A.toByte() &&
                    body[6] == 0x1A.toByte() &&
                    body[7] == 0x0A.toByte() -> "png"
                else -> null
            }
        if (kind == null) {
            exchange.sendResponseHeaders(415, -1)
            exchange.close()
            return
        }
        // Strip EXIF/XMP/IPTC before saving: the photos must not carry the recording location into git (Aufgabe 24).
        val clean =
            try {
                PhotoMetadata.strip(body)
            } catch (_: IllegalArgumentException) {
                sendJson(exchange, 415, """{"meldung":"${jsonEscape(ScanTexts.get("image.unreadable"))}"}""")
                return
            }
        val file =
            synchronized(this) {
                if (photoCount >= MAX_PHOTOS) return@synchronized null
                var index = 1
                while (Files.exists(folder.resolve("foto-%03d.$kind".format(index)))) index++
                val name = "foto-%03d.$kind".format(index)
                // No image extension: a file left over after a crash must not be read as a photo by PhotoSource.folder.
                val temp = Files.createTempFile(folder, ".upload-", ".part")
                try {
                    Files.write(temp, clean)
                    Files.move(temp, folder.resolve(name), StandardCopyOption.ATOMIC_MOVE)
                } finally {
                    Files.deleteIfExists(temp)
                }
                photoCount++
                folder.resolve(name)
            }
        if (file == null) {
            sendJson(exchange, 409, """{"meldung":"${jsonEscape(ScanTexts.get("receive.tooMany", MAX_PHOTOS))}"}""")
            return
        }
        val check = PhotoCheck.check(file)
        try {
            listener(ReceivedPhoto(file, check))
        } catch (e: Exception) {
            LOG.log(Level.WARNING, "Photo receiver: listener failed for $file", e)
        }
        sendJson(
            exchange,
            200,
            """{"datei":"${jsonEscape(
                file.fileName.toString(),
            )}","brauchbar":${check.usable},"meldung":"${jsonEscape(check.message)}"}""",
        )
    }

    private fun sendJson(
        exchange: HttpExchange,
        status: Int,
        json: String,
    ) {
        val bytes = json.toByteArray(Charsets.UTF_8)
        exchange.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
        exchange.sendResponseHeaders(status, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }

    private fun notFound(exchange: HttpExchange) {
        exchange.sendResponseHeaders(404, -1)
        exchange.close()
    }

    companion object {
        private val LOG: Logger = Logger.getLogger(PhotoReceiver::class.java.name)

        /** The {{placeholders}} of receive/index.html that are filled from the language file when the page is built. */
        private val PAGE_KEYS =
            listOf(
                "page.title",
                "page.intro",
                "page.counter",
                "page.takePhoto",
                "page.chooseGallery",
                "err.tooBig",
                "err.notImage",
                "err.closed",
                "err.upload",
                "err.connection",
            )

        /**
         * The receive page in the current UI language: `{{lang}}` becomes the language tag and every
         * `{{key}}` the HTML-escaped text from the language file (placeholders like {0} stay for the page's script).
         */
        private fun renderPage(raw: ByteArray): ByteArray {
            var html = raw.toString(Charsets.UTF_8)
            html = html.replace("{{lang}}", Texts.language.tag)
            for (key in PAGE_KEYS) {
                html = html.replace("{{$key}}", escapeHtml(ScanTexts.get(key)))
            }
            return html.toByteArray(Charsets.UTF_8)
        }

        private fun escapeHtml(text: String): String =
            buildString {
                for (c in text) {
                    when (c) {
                        '&' -> append("&amp;")
                        '<' -> append("&lt;")
                        '>' -> append("&gt;")
                        '"' -> append("&quot;")
                        '\'' -> append("&#39;")
                        else -> append(c)
                    }
                }
            }

        /** At most this many bytes per uploaded photo (30 MB). */
        const val MAX_UPLOAD_BYTES = 30L * 1024 * 1024

        /** At most this many photos per session; afterwards the receiver answers 409. */
        const val MAX_PHOTOS = 100

        /** Content Security Policy of the receive page, as HTTP header and as meta tag in index.html. */
        const val PAGE_CSP =
            "default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; img-src data: blob:; connect-src 'self'"

        /**
         * Whether a request from [address] is accepted: loopback or a private IPv4 address
         * (10/8, 172.16/12, 192.168/16 – the same ranges [localAddresses] shows), nothing else.
         */
        internal fun isAllowedSender(address: InetAddress): Boolean {
            if (address.isLoopbackAddress) return true
            if (address !is Inet4Address) return false
            val b = address.address
            return b[0] == 10.toByte() ||
                (b[0] == 172.toByte() && b[1] in 16..31) ||
                (b[0] == 192.toByte() && b[1] == 168.toByte())
        }

        /**
         * Starts the receiver for photos into [folder] on all network addresses (port 0 = a free port).
         * [listener] is called for every saved photo, on a server thread.
         */
        fun start(
            folder: Path,
            port: Int = 0,
            listener: (ReceivedPhoto) -> Unit,
        ): PhotoReceiver {
            Files.createDirectories(folder)
            // Photos and control images stay local by default (size, privacy); the model is checked in.
            RoughFiles.ensureIgnoreFile(folder)
            val token = newToken()
            val server = HttpServer.create(InetSocketAddress(port), 0)
            val executor = Executors.newFixedThreadPool(2)
            val receiver = PhotoReceiver(folder, token, server, executor, listener)
            server.executor = executor
            // The token is checked in handle(), time-constant, against the first path segment.
            server.createContext("/", receiver::handle)
            server.start()
            return receiver
        }

        /** 16 random bytes as 26 lowercase Base32 characters without padding. */
        private fun newToken(): String {
            val bytes = ByteArray(16)
            SecureRandom().nextBytes(bytes)
            val alphabet = "abcdefghijklmnopqrstuvwxyz234567"
            val sb = StringBuilder(26)
            var buffer = 0
            var bits = 0
            for (b in bytes) {
                buffer = (buffer shl 8) or (b.toInt() and 0xff)
                bits += 8
                while (bits >= 5) {
                    bits -= 5
                    sb.append(alphabet[(buffer shr bits) and 31])
                }
            }
            if (bits > 0) sb.append(alphabet[(buffer shl (5 - bits)) and 31])
            return sb.toString()
        }

        /** Private IPv4 addresses of all up, non-loopback, non-virtual interfaces, 192.168/16 first, then 10/8, then 172.16/12. */
        private fun localAddresses(): List<java.net.InetAddress> {
            val found = mutableListOf<Pair<Int, java.net.InetAddress>>()
            for (ni in java.util.Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp || ni.isLoopback || ni.isVirtual) continue
                val name = ni.name.lowercase()
                if (name.startsWith("docker") ||
                    name.startsWith("veth") ||
                    name.startsWith("virbr") ||
                    name.startsWith("br-") ||
                    name.startsWith("vmnet") ||
                    name.startsWith("vboxnet")
                ) {
                    continue
                }
                for (address in java.util.Collections.list(ni.inetAddresses)) {
                    if (address !is Inet4Address) continue
                    val b = address.address
                    val priority =
                        when {
                            b[0] == 192.toByte() && b[1] == 168.toByte() -> 0
                            b[0] == 10.toByte() -> 1
                            b[0] == 172.toByte() && b[1] in 16..31 -> 2
                            else -> continue
                        }
                    found += priority to address
                }
            }
            return found.sortedBy { it.first }.map { it.second }
        }

        private fun toImage(gray: GrayU8): BufferedImage {
            val image = BufferedImage(gray.width, gray.height, BufferedImage.TYPE_BYTE_GRAY)
            System.arraycopy(gray.data, 0, (image.raster.dataBuffer as DataBufferByte).data, 0, gray.data.size)
            return image
        }

        private fun jsonEscape(text: String): String =
            buildString {
                for (c in text) {
                    when (c) {
                        '"' -> append("\\\"")
                        '\\' -> append("\\\\")
                        '\n' -> append("\\n")
                        '\r' -> append("\\r")
                        '\t' -> append("\\t")
                        else -> if (c < ' ') append("\\u%04x".format(c.code)) else append(c)
                    }
                }
            }
    }
}
