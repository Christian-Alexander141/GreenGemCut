package org.greengemcut.compiler.gemcad

import org.greengemcut.compiler.GemModel
import org.greengemcut.lang.GreencodeParser
import org.greengemcut.lang.SourceFile
import org.greengemcut.lang.TierKind

/**
 * Test helper (test code only): writes a GemCad `.asc` file from a compiled Greencode stone —
 * angle, distance from the centre, every index of each orbit, name.
 */
internal object AscWriter {
    fun write(
        source: SourceFile,
        gem: GemModel,
    ): String {
        val stone = GreencodeParser.parse(source.text).file.stone!!
        val sb = StringBuilder()
        sb.append("GemCad 5.0\n")
        sb.append("g ${gem.gear}\n")
        sb.append("y ${gem.symmetry.fold} ${if (gem.symmetry.mirror) "y" else "n"}\n")
        sb.append("I ${gem.material?.refractiveIndex?.min ?: 1.544}\n")
        sb.append("H ${gem.name}\n")
        for (tierBlock in stone.tiers) {
            for (decl in tierBlock.facets) {
                val facet = gem.facets.firstOrNull { it.name == decl.name } ?: continue
                val angle = decl.angle
                val signed =
                    when {
                        angle == null -> 0.0
                        angle == 90.0 -> 90.0
                        tierBlock.kind == TierKind.PAVILION -> -angle
                        else -> angle
                    }
                val s = facet.normal dot facet.vertices.first()
                val idx =
                    if (decl.indexes.isEmpty()) {
                        gem.gear.toString()
                    } else {
                        decl.indexes
                            .flatMap { gem.symmetry.orbit(it.value, gem.gear) }
                            .distinct()
                            .joinToString(" ")
                    }
                sb.append("a $signed $s $idx n ${decl.name}\n")
            }
        }
        return sb.toString()
    }
}
