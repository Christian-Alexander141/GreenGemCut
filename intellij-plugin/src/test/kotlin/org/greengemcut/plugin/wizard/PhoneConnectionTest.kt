package org.greengemcut.plugin.wizard

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.greengemcut.plugin.PluginTestLocale
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.file.Files

class PhoneConnectionTest : BasePlatformTestCase() {
    override fun setUp() {
        super.setUp()
        PluginTestLocale.useGerman()
    }

    private fun portReachable(port: Int): Boolean =
        try {
            Socket().use {
                it.connect(InetSocketAddress("127.0.0.1", port), 2000)
                true
            }
        } catch (error: java.io.IOException) {
            false
        }

    fun testDisposeStopsTheReceiver() {
        val folder = Files.createTempDirectory("fotos")
        try {
            val connection = PhoneConnection()
            val receiver = connection.start(folder) {}

            assertTrue(connection.isRunning)
            assertTrue("port reachable while running", portReachable(receiver.port))

            connection.dispose()

            assertFalse(connection.isRunning)
            assertFalse("port closed after dispose", portReachable(receiver.port))
        } finally {
            folder.toFile().deleteRecursively()
        }
    }

    fun testStopAndRestart() {
        val folder = Files.createTempDirectory("fotos")
        try {
            val connection = PhoneConnection()
            val first = connection.start(folder) {}
            connection.stop()
            assertFalse(connection.isRunning)
            assertFalse("port closed after stop", portReachable(first.port))

            val second = connection.start(folder) {}
            assertTrue(portReachable(second.port))
            connection.dispose()
        } finally {
            folder.toFile().deleteRecursively()
        }
    }
}
