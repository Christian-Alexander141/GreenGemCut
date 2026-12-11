package org.greengemcut.plugin.rough

import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.vfs.LocalFileSystem
import org.greengemcut.plugin.GreenGemCutBundle.message
import org.greengemcut.rough.RoughFile
import org.greengemcut.scan.PhotoScan
import org.greengemcut.scan.PhotoSource
import org.greengemcut.scan.ScanException
import org.greengemcut.scan.ScanProgress
import org.greengemcut.scan.ScanResult
import org.greengemcut.scan.ScanSettings
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.name

/** The result of a rough scan: the written model file, the control images folder and the scan itself. */
internal class RoughScanResult(
    val roughFile: Path,
    val controlFolder: Path,
    val result: ScanResult,
)

/**
 * The core of the photo scan: photos in a folder → `.rough.json` plus control images. Shared by the rough-stone
 * action (*Rohstein aus Fotos …*) and the photo page of the cut wizard; both behave the same.
 */
internal object RoughScanning {
    /** The core modules stop with [java.util.concurrent.CancellationException]; IntelliJ expects its own exception. */
    internal inline fun <T> cancellable(block: () -> T): T =
        try {
            block()
        } catch (_: java.util.concurrent.CancellationException) {
            throw ProcessCanceledException()
        }

    /**
     * Scans the photos in [folder] and writes `<name>.rough.json` plus the control images into `kontrolle/`.
     * Throws [org.greengemcut.scan.ScanException] with a German message if the photos are not usable.
     */
    fun scan(
        folder: Path,
        settings: ScanSettings,
        indicator: ProgressIndicator,
    ): RoughScanResult {
        indicator.isIndeterminate = false
        val photos = PhotoSource.folder(folder)
        val scan =
            try {
                cancellable {
                    PhotoScan.scan(
                        photos,
                        settings,
                        ScanProgress { fraction, text ->
                            indicator.fraction = 0.9 * fraction
                            indicator.text2 = text
                        },
                    ) { indicator.isCanceled }
                }
            } catch (_: OutOfMemoryError) {
                // The scan's data is garbage once its stack is unwound; the IDE can go on.
                throw ScanException(message("scan.outOfMemory"))
            }
        val file = folder.resolve("${RoughFiles.fileName(settings.name)}.${RoughFile.EXTENSION}")
        Files.writeString(file, RoughFile.write(scan.stone))
        // Check images: the outlines and the model drawn on the photos
        val control = folder.resolve("kontrolle")
        indicator.text2 = message("scan.task.control")
        photos.forEachIndexed { n, photo ->
            indicator.checkCanceled()
            indicator.fraction = 0.9 + 0.1 * n / photos.size
            scan.controlImage(photo.name, photo.load())?.let { image ->
                PhotoScan.writePng(image, control.resolve(photo.name.substringBeforeLast('.') + "-kontrolle.png"))
            }
        }
        LocalFileSystem.getInstance().refreshAndFindFileByNioFile(folder)?.refresh(false, true)
        return RoughScanResult(file, control, scan)
    }
}
