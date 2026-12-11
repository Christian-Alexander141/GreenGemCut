package org.greengemcut.viewer

import org.greengemcut.compiler.GreencodeCompiler
import org.greengemcut.lang.SourceFile
import java.io.ByteArrayInputStream
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.fail

class GemPictureTest {
    private val referenceCuts =
        File(System.getProperty("greengemcut.referenceCuts") ?: fail("System property greengemcut.referenceCuts is not set"))

    private fun compile(name: String) = GreencodeCompiler.compile(SourceFile(name, File(referenceCuts, name).readText()))

    @Test
    fun `picture of the round cut is 800 by 800 and carries the script hash`() {
        val result = compile("01-einfacher-rundschliff.grcode")
        val png = assertNotNull(GemPicture.render(result))

        val image = assertNotNull(ImageIO.read(ByteArrayInputStream(png)))
        assertEquals(GemPicture.SIZE, image.width)
        assertEquals(GemPicture.SIZE, image.height)

        assertEquals(GemPicture.sha256(result.source.text), GemPicture.sourceHash(png))
    }

    @Test
    fun `script with errors gives no picture`() {
        val result = GreencodeCompiler.compile(SourceFile("kaputt.grcode", "kein g\u00fcltiges greencode"))
        assertNull(GemPicture.render(result))
    }

    @Test
    fun `png without the hash chunk gives no hash`() {
        val image = java.awt.image.BufferedImage(4, 4, java.awt.image.BufferedImage.TYPE_INT_RGB)
        val bytes = java.io.ByteArrayOutputStream()
        ImageIO.write(image, "png", bytes)
        assertNull(GemPicture.sourceHash(bytes.toByteArray()))
    }
}
