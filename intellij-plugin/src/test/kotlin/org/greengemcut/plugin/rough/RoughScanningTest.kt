package org.greengemcut.plugin.rough

import com.intellij.openapi.progress.EmptyProgressIndicator
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.greengemcut.plugin.PluginTestLocale
import org.greengemcut.scan.ScanSettings
import org.greengemcut.scan.SyntheticScene
import java.awt.image.BufferedImage
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.io.path.name

/** The shared scan core of the rough-stone action and the cut wizard, with a small synthetic photo set. */
class RoughScanningTest : BasePlatformTestCase() {
    override fun setUp() {
        super.setUp()
        PluginTestLocale.useGerman()
    }

    fun testSyntheticPhotosGiveTheRoughModelAndControlImages() {
        val folder = Files.createTempDirectory("fotos")
        try {
            val scene = SyntheticScene()
            val camera = SyntheticScene.phoneCamera(1200, 900)
            val poses = SyntheticScene.poses(scene, listOf(Triple(12.0, 6, 210.0), Triple(55.0, 6, 210.0)))
            poses.forEachIndexed { n, pose ->
                val image: BufferedImage = scene.render(camera, pose, n.toLong())
                ImageIO.write(image, "png", folder.resolve("foto-%02d.png".format(n + 1)).toFile())
            }

            val outcome = RoughScanning.scan(folder, ScanSettings(name = "Probe"), EmptyProgressIndicator())

            assertEquals("probe.rough.json", outcome.roughFile.name)
            assertTrue("model file written", Files.isRegularFile(outcome.roughFile))
            assertTrue("control folder written", Files.isDirectory(outcome.controlFolder))
            assertTrue("one control image per photo", Files.list(outcome.controlFolder).count() >= 5)
            // gem-scan's MIN_PHOTOS is internal; the scan needs at least 5 usable photos.
            assertTrue("usable photos: ${outcome.result.photos.count { it.used }}", outcome.result.photos.count { it.used } >= 5)
            assertNotNull(outcome.result.dopDiameter)
            // The block of the scene: semi axes 6 x 4.5 x 4 mm, turned 20 degrees.
            assertEquals(2 * scene.dopRadius, outcome.result.dopDiameter!!, 0.5)
        } finally {
            folder.toFile().deleteRecursively()
        }
    }
}
