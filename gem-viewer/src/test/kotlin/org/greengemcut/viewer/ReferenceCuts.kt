package org.greengemcut.viewer

import org.greengemcut.compiler.GemModel
import org.greengemcut.compiler.GreencodeCompiler
import org.greengemcut.lang.SourceFile
import java.io.File
import kotlin.test.assertNotNull
import kotlin.test.fail

/** Loads the reference cuts of the specification as test stones. */
internal object ReferenceCuts {
    private val directory =
        File(System.getProperty("greengemcut.referenceCuts") ?: fail("System property greengemcut.referenceCuts is not set"))

    fun all(): List<GemModel> =
        directory
            .listFiles { file -> file.extension == "grcode" }
            .orEmpty()
            .sortedBy { it.name }
            .map { load(it.name) }

    fun load(name: String): GemModel {
        val file = File(directory, name)
        val result = GreencodeCompiler.compile(SourceFile(file.name, file.readText()))
        return assertNotNull(result.gem, "$name does not compile")
    }

    val brilliant: GemModel by lazy { load("02-rundbrillant.grcode") }
}
