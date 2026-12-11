package org.greengemcut.plugin.wizard

import com.intellij.openapi.Disposable
import org.greengemcut.scan.receive.PhotoReceiver
import org.greengemcut.scan.receive.ReceivedPhoto
import java.nio.file.Path

/**
 * The phone connection on the photo page of the cut wizard: starts and stops the [PhotoReceiver] (ADR 0016).
 * Receiving ends when the page is left or the wizard is closed ([Disposable]), or via [stop].
 */
internal class PhoneConnection : Disposable {
    private var receiver: PhotoReceiver? = null

    val isRunning: Boolean get() = receiver != null

    /** The running receiver, or null. */
    val current: PhotoReceiver? get() = receiver

    /** Starts receiving photos into [folder]; every saved photo goes to [listener]. */
    fun start(
        folder: Path,
        listener: (ReceivedPhoto) -> Unit,
    ): PhotoReceiver {
        stop()
        val started = PhotoReceiver.start(folder, 0, listener)
        receiver = started
        return started
    }

    fun stop() {
        receiver?.close()
        receiver = null
    }

    override fun dispose() = stop()
}
