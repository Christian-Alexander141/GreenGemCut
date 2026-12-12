package org.greengemcut.optimizer

import org.greengemcut.texts.UiLanguage

/**
 * How many inclusions a rough stone has, as the cutter estimates it with a loupe. The grades follow the clarity
 * scale for diamonds (IF to P3); for coloured stones they serve as a rough estimate.
 */
enum class Clarity(
    val code: String,
    val labelDe: String,
    val hintDe: String,
) {
    IF("IF", "Lupenrein (IF)", "Bei zehnfacher Vergrößerung keine Einschlüsse"),
    VVS("VVS", "VVS – sehr, sehr kleine Einschlüsse", "Mit der Lupe nur sehr schwer zu finden"),
    VS("VS", "VS – sehr kleine Einschlüsse", "Mit der Lupe schwer zu finden"),
    SI("SI", "SI – kleine Einschlüsse", "Mit der Lupe leicht, mit bloßem Auge kaum zu sehen"),
    P1("P1", "P1 – deutliche Einschlüsse", "Mit bloßem Auge gerade zu sehen"),
    P2("P2", "P2 – größere Einschlüsse", "Mit bloßem Auge leicht zu sehen, mindern die Brillanz"),
    P3("P3", "P3 – große oder viele Einschlüsse", "Sofort zu sehen, mindern Brillanz und Haltbarkeit"),
    ;

    /**
     * Step cuts show inclusions clearly through their large, parallel facets; brilliant-type cuts break the view
     * up and hide them better. From SI on, a step cut is no longer the best choice.
     */
    val showsInStepCut: Boolean get() = this >= SI

    /** So many inclusions that a faceted cut has only limited light performance. */
    val limitsLight: Boolean get() = this >= P2

    fun label(language: UiLanguage): String = if (language == UiLanguage.GERMAN) labelDe else OptimizerTexts.get("clarity.$code.label")

    fun hint(language: UiLanguage): String = if (language == UiLanguage.GERMAN) hintDe else OptimizerTexts.get("clarity.$code.hint")
}
