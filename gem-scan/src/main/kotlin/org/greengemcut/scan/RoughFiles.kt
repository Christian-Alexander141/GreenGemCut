package org.greengemcut.scan

import java.nio.file.Files
import java.nio.file.Path

/** Files around rough stones in the user's project, e.g. the photo folder `rohsteine/<name>/`. */
object RoughFiles {
    /**
     * Patterns of the `.gitignore` in a stone folder, identical in every language:
     * photos and control images stay local (size, privacy), the rough stone model (`*.rough.json`) is checked in.
     */
    const val IGNORE_PATTERNS: String =
        "*.jpg\n*.jpeg\n*.JPG\n*.JPEG\n*.png\n*.PNG\nkontrolle/\n.upload-*.part\n"

    /**
     * Content of the `.gitignore` in a stone folder: the comment in the current language (ADR 0018),
     * then [IGNORE_PATTERNS]. Anyone who wants to share the photos deletes this file.
     */
    val IGNORE_FILE_CONTENT: String
        get() = ScanTexts.get("ignore.comment.line1") + "\n" + ScanTexts.get("ignore.comment.line2") + "\n" + IGNORE_PATTERNS

    /** Creates `.gitignore` in [folder] if there is none yet; an existing file is never overwritten. */
    fun ensureIgnoreFile(folder: Path) {
        val ignore = folder.resolve(".gitignore")
        if (!Files.exists(ignore)) Files.writeString(ignore, IGNORE_FILE_CONTENT)
    }
}
