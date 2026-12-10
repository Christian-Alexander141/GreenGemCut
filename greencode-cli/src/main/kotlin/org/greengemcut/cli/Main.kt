package org.greengemcut.cli

import org.greengemcut.lang.GreencodeLanguage
import java.io.PrintStream
import java.util.Properties
import kotlin.system.exitProcess

fun main(args: Array<String>) {
    exitProcess(GreencodeCli(out = System.out, err = System.err).run(args))
}

/** Command line entry point. Kept free of [System] access so it can be tested directly. */
class GreencodeCli(
    private val out: PrintStream,
    private val err: PrintStream,
) {
    fun run(args: Array<String>): Int {
        if (args.isEmpty()) {
            err.println(usage())
            return EXIT_USAGE
        }
        return when (val option = args.single()) {
            "--help", "-h" -> {
                out.println(usage())
                EXIT_OK
            }

            "--version" -> {
                out.println(versionLine())
                EXIT_OK
            }

            else -> {
                err.println("Unbekannte Option: $option")
                err.println("Hilfe: greencode --help")
                EXIT_USAGE
            }
        }
    }

    internal fun versionLine(): String = "greencode ${BuildInfo.version} (${GreencodeLanguage.NAME} ${GreencodeLanguage.VERSION})"

    private fun usage(): String =
        """
        Aufruf: greencode <option>

        Optionen:
          --help, -h   Diese Hilfe anzeigen
          --version    Version anzeigen

        Die Befehle 'check' und 'build' für .${GreencodeLanguage.FILE_EXTENSION}-Dateien folgen in Meilenstein M2.
        """.trimIndent()

    companion object {
        const val EXIT_OK = 0
        const val EXIT_USAGE = 2
    }
}

internal object BuildInfo {
    val version: String by lazy {
        val properties = Properties()
        BuildInfo::class.java.getResourceAsStream("/greencode-cli.properties")?.use(properties::load)
        properties.getProperty("version") ?: "dev"
    }
}
