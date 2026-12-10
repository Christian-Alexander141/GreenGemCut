package org.greengemcut.lang

/** Basic facts about the Greencode language, shared by the compiler, the CLI and the IDE plugin. */
object GreencodeLanguage {
    /** Display name of the language. */
    const val NAME = "Greencode"

    /** Language version understood by this implementation (see docs/spec/). */
    const val VERSION = "0.1"

    /** File extension of Greencode scripts, without the leading dot. */
    const val FILE_EXTENSION = "grcode"
}
