package org.greengemcut.viewer

import org.greengemcut.compiler.CompilationResult
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageTypeSpecifier
import javax.imageio.metadata.IIOMetadata
import javax.imageio.metadata.IIOMetadataNode
import javax.imageio.stream.ImageOutputStream

/**
 * PNG picture of a cut for sharing (e.g. committed next to the Greencode file): the realistic view in
 * perspective, 800 × 800, final quality, on white. The SHA-256 of the script is stored in a `tEXt` chunk,
 * so a picture can be told apart from the current script via [sourceHash].
 */
object GemPicture {
    /** Edge length of the picture in pixels. */
    const val SIZE = 800

    /** Keyword of the `tEXt` chunk that holds the script hash. */
    const val HASH_KEY = "GreenGemCut-Skript-SHA256"

    private const val PNG_METADATA_FORMAT = "javax_imageio_1.0"

    private const val TEXT_NODE = "Text"

    private const val TEXT_ENTRY_NODE = "TextEntry"

    /**
     * Renders [result] to PNG bytes with the script hash in a `tEXt` chunk.
     * Null if the script has errors or the stone cannot be shown realistically.
     */
    fun render(result: CompilationResult): ByteArray? {
        val gem = result.gem ?: return null
        if (!RealisticRendering.canRender(gem)) return null
        val transparent =
            RealisticRendering.render(gem, Camera.of(StandardView.PERSPECTIVE), SIZE, SIZE, GemStyle(), samples = 2) ?: return null
        val image = BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_RGB)
        val graphics = image.createGraphics()
        graphics.color = Color.WHITE
        graphics.fillRect(0, 0, SIZE, SIZE)
        graphics.drawImage(transparent, 0, 0, null)
        graphics.dispose()

        val writer = ImageIO.getImageWritersByFormatName("png").next()
        val metadata = writer.getDefaultImageMetadata(ImageTypeSpecifier.createFromRenderedImage(image), null)
        metadata.setFromTree(PNG_METADATA_FORMAT, textChunk(metadata, sha256(result.source.text)))
        val bytes = ByteArrayOutputStream()
        val stream: ImageOutputStream = ImageIO.createImageOutputStream(bytes)
        try {
            writer.output = stream
            writer.write(null, IIOImage(image, null, metadata), null)
        } finally {
            writer.dispose()
            stream.close()
        }
        return bytes.toByteArray()
    }

    /** The script hash stored in a PNG written by [render], or null if the chunk is missing. */
    fun sourceHash(png: ByteArray): String? {
        val input = ImageIO.createImageInputStream(ByteArrayInputStream(png))
        val reader = ImageIO.getImageReaders(input).next()
        try {
            reader.input = input
            val metadata = reader.getImageMetadata(0) ?: return null
            val root = metadata.getAsTree(PNG_METADATA_FORMAT) as? IIOMetadataNode ?: return null
            val entries = root.getElementsByTagName(TEXT_ENTRY_NODE)
            for (i in 0 until entries.length) {
                val node = entries.item(i) as IIOMetadataNode
                if (node.getAttribute("keyword") == HASH_KEY) return node.getAttribute("value")
            }
            return null
        } finally {
            reader.dispose()
        }
    }

    /** Lowercase hex SHA-256 of [text]. */
    fun sha256(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    /** The metadata tree of [metadata] with a `tEXt` chunk for [hash] added. */
    private fun textChunk(
        metadata: IIOMetadata,
        hash: String,
    ): IIOMetadataNode {
        val root = metadata.getAsTree(PNG_METADATA_FORMAT) as IIOMetadataNode
        var text = root.getElementsByTagName(TEXT_NODE).item(0) as? IIOMetadataNode
        if (text == null) {
            text = IIOMetadataNode(TEXT_NODE)
            root.appendChild(text)
        }
        val entry = IIOMetadataNode(TEXT_ENTRY_NODE)
        entry.setAttribute("keyword", HASH_KEY)
        entry.setAttribute("value", hash)
        text.appendChild(entry)
        return root
    }
}
