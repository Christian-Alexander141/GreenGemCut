package org.greengemcut.viewer

import org.greengemcut.compiler.GemModel
import org.greengemcut.texts.Texts
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.image.BufferedImage

/** Pictures of a stone without a screen, e.g. for the PNG export of the command line tool. */
object GemImages {
    /** One view of the stone on a white background. */
    fun view(
        model: GemModel,
        camera: Camera,
        width: Int,
        height: Int,
        style: GemStyle = GemStyle(),
    ): BufferedImage {
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
        val g = image.createGraphics()
        try {
            g.color = Color.WHITE
            g.fillRect(0, 0, width, height)
            GemPainter.paint(g, model, GemProjection.of(model, camera, width, height), style)
        } finally {
            g.dispose()
        }
        return image
    }

    /** The four standard views in a 2 × 2 grid: crown and side on top, pavilion and perspective below. */
    fun overview(
        model: GemModel,
        style: GemStyle = GemStyle(),
        tileSize: Int = 480,
    ): BufferedImage {
        val image = BufferedImage(2 * tileSize, 2 * tileSize, BufferedImage.TYPE_INT_ARGB)
        val g = image.createGraphics()
        try {
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
            val views = listOf(StandardView.CROWN, StandardView.SIDE, StandardView.PAVILION, StandardView.PERSPECTIVE)
            views.forEachIndexed { i, standardView ->
                val x = (i % 2) * tileSize
                val y = (i / 2) * tileSize
                g.drawImage(view(model, Camera.of(standardView), tileSize, tileSize, style), x, y, null)
                drawLabel(g, standardView.label(Texts.language), x, y, tileSize)
            }
            g.color = Color(0xD0D4D8)
            g.drawLine(tileSize, 0, tileSize, 2 * tileSize)
            g.drawLine(0, tileSize, 2 * tileSize, tileSize)
            drawLabel(g, model.name, 0, 2 * tileSize - tileSize / 12, tileSize, bold = true)
        } finally {
            g.dispose()
        }
        return image
    }

    private fun drawLabel(
        g: Graphics2D,
        text: String,
        x: Int,
        y: Int,
        tileSize: Int,
        bold: Boolean = false,
    ) {
        g.font = Font(Font.SANS_SERIF, if (bold) Font.BOLD else Font.PLAIN, (tileSize / 26).coerceAtLeast(11))
        g.color = Color(0x4A5056)
        g.drawString(text, x + tileSize / 30, y + tileSize / 30 + g.fontMetrics.ascent)
    }
}
