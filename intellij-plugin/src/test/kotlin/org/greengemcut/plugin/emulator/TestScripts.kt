package org.greengemcut.plugin.emulator

/** Small Greencode scripts for the plugin tests (reference cut 1 of the specification). */
internal object TestScripts {
    const val ROUND =
        """greencode 0.1

// Einfacher Rundschliff
stone "Einfacher Rundschliff" {
    material  quartz
    gear      96
    symmetry  8 mirror
    outline   round 10 mm
    girdle    0.2 mm

    pavilion {
        G1  angle 90.0  index 96  girdle
        P1  angle 43.0  index 96  center
    }

    crown {
        C1  angle 37.0  index 96  girdle
        T   table ratio 55 %
    }
}
"""

    /** Offset of the first character of the line that contains [text]. */
    fun lineStart(
        script: String,
        text: String,
    ): Int {
        val at = script.indexOf(text)
        require(at >= 0) { "'$text' not in script" }
        return script.lastIndexOf('\n', at) + 1
    }
}
