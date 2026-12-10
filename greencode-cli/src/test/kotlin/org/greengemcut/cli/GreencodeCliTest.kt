package org.greengemcut.cli

import org.greengemcut.lang.GreencodeLanguage
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GreencodeCliTest {
    private val out = ByteArrayOutputStream()
    private val err = ByteArrayOutputStream()
    private val cli = GreencodeCli(PrintStream(out, true), PrintStream(err, true))

    @Test
    fun `version prints app and language version`() {
        val exitCode = cli.run(arrayOf("--version"))

        assertEquals(GreencodeCli.EXIT_OK, exitCode)
        val printed = out.toString().trim()
        assertTrue(printed.startsWith("greencode "), printed)
        assertTrue(printed.endsWith("(${GreencodeLanguage.NAME} ${GreencodeLanguage.VERSION})"), printed)
        // The build injects the project version; the fallback "dev" would mean resource filtering is broken.
        assertTrue(!printed.contains("\${version}") && !printed.contains(" dev "), printed)
    }

    @Test
    fun `help is printed to stdout`() {
        val exitCode = cli.run(arrayOf("--help"))

        assertEquals(GreencodeCli.EXIT_OK, exitCode)
        assertTrue(out.toString().contains("--version"))
    }

    @Test
    fun `no arguments prints usage to stderr`() {
        val exitCode = cli.run(emptyArray())

        assertEquals(GreencodeCli.EXIT_USAGE, exitCode)
        assertTrue(err.toString().contains("Aufruf: greencode"))
    }

    @Test
    fun `unknown option is rejected`() {
        val exitCode = cli.run(arrayOf("--gibtsnicht"))

        assertEquals(GreencodeCli.EXIT_USAGE, exitCode)
        assertTrue(err.toString().contains("--gibtsnicht"))
    }
}
