package org.greengemcut.scan

import java.nio.file.Files
import java.nio.file.Path

/** Files around rough stones in the user's project, e.g. the photo folder `rohsteine/<name>/`. */
object RoughFiles {
    /**
     * Content of the `.gitignore` in a stone folder: photos and control images stay local (size, privacy),
     * the rough stone model (`*.rough.json`) is checked in. Anyone who wants to share the photos deletes this file.
     */
    const val IGNORE_FILE_CONTENT: String =
        "# Von GreenGemCut angelegt: Fotos und Kontrollbilder bleiben lokal (Größe, Datenschutz).\n" +
            "# Das Rohsteinmodell (*.rough.json) wird mit eingecheckt. Wer die Fotos teilen will, löscht diese Datei.\n" +
            "*.jpg\n*.jpeg\n*.JPG\n*.JPEG\n*.png\n*.PNG\nkontrolle/\n.upload-*.part\n"

    /** Creates `.gitignore` in [folder] if there is none yet; an existing file is never overwritten. */
    fun ensureIgnoreFile(folder: Path) {
        val ignore = folder.resolve(".gitignore")
        if (!Files.exists(ignore)) Files.writeString(ignore, IGNORE_FILE_CONTENT)
    }
}
