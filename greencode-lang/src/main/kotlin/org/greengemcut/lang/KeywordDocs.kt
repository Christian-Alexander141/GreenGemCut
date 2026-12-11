package org.greengemcut.lang

/**
 * Short explanation of a keyword for editor help (quick documentation, completion), taken from the language
 * specification docs/spec/greencode-0.1.md. [section] is the section of the specification.
 */
data class KeywordDoc(
    val keyword: String,
    val syntax: String,
    val description: String,
    val example: String,
    val section: String,
)

object KeywordDocs {
    private val docs: Map<String, KeywordDoc> =
        listOf(
            KeywordDoc(
                "greencode",
                "greencode <Version>",
                "Erste Zeile jeder Datei: die Sprachversion, nach der das Skript geschrieben ist.",
                "greencode 0.1",
                "4",
            ),
            KeywordDoc(
                "stone",
                "stone \"Name\" { … }",
                "Der Stein. Jede Datei beschreibt genau einen Stein mit seinen Angaben und Ebenenblöcken.",
                "stone \"Rundbrillant\" { … }",
                "4",
            ),
            KeywordDoc(
                "material",
                "material <id>",
                "Material aus der Materialdatenbank, auch als Varietät (amethyst → Quarz, Varietät Amethyst). " +
                    "Ohne Material entfallen Gewicht und Materialprüfungen wie der kritische Winkel.",
                "material amethyst",
                "5",
            ),
            KeywordDoc(
                "color",
                "color <Farbton> [light | medium | dark]\ncolor \"#RRGGBB\"",
                "Farbe des Steins, soweit bestimmbar; freiwillig. Sie bestimmt die realistische Ansicht und ändert den Schliff " +
                    "nicht. Ohne Angabe gilt die typische Farbe der Varietät oder des Materials.",
                "color violet dark",
                "5",
            ),
            KeywordDoc(
                "gear",
                "gear <Teilungen>",
                "Teilscheibe mit dieser Zahl von Teilungen (2 bis 1000). Pflichtangabe.",
                "gear 96",
                "5",
            ),
            KeywordDoc(
                "symmetry",
                "symmetry <n> [mirror]",
                "n-zählige Symmetrie; n muss die Teilscheibe teilen. Aus jedem Index einer Facettenzeile wird ein Umlauf " +
                    "von n Facetten. Ohne Angabe wird jede Facette einzeln geschliffen.",
                "symmetry 8 mirror",
                "5, 7.2",
            ),
            KeywordDoc(
                "mirror",
                "symmetry <n> mirror",
                "Spiegelsymmetrie: Zu jedem Index wird zusätzlich das Spiegelbild an der Linie durch Index 0 geschliffen.",
                "symmetry 8 mirror",
                "7.2",
            ),
            KeywordDoc(
                "outline",
                "outline round <d> mm | oval <l> x <b> mm | rectangle <l> x <b> mm | square <a> mm",
                "Sollumriss der Rondiste. Die Rondistenfacetten werden so geschliffen, dass sie ihn von außen berühren. " +
                    "Pflichtangabe.",
                "outline oval 12 x 9 mm",
                "5",
            ),
            KeywordDoc(
                "round",
                "outline round <Durchmesser> mm",
                "Runder Umriss mit diesem Durchmesser; jede Symmetrie ist möglich.",
                "outline round 10 mm",
                "5",
            ),
            KeywordDoc(
                "oval",
                "outline oval <Länge> x <Breite> mm",
                "Ovaler Umriss (Ellipse), Länge entlang Index 0; höchstens zweizählige Symmetrie.",
                "outline oval 12 x 9 mm",
                "5",
            ),
            KeywordDoc(
                "rectangle",
                "outline rectangle <Länge> x <Breite> mm",
                "Rechteckiger Umriss, Länge entlang Index 0; höchstens zweizählige Symmetrie.",
                "outline rectangle 11 x 8 mm",
                "5",
            ),
            KeywordDoc(
                "square",
                "outline square <Kante> mm",
                "Quadratischer Umriss mit dieser Kantenlänge; 1-, 2- oder 4-zählige Symmetrie.",
                "outline square 8 mm",
                "5",
            ),
            KeywordDoc(
                "girdle",
                "girdle <d> mm | girdle <p> %   (Steinangabe)\n… girdle   (Schnittvorgabe)",
                "Als Steinangabe: Dicke der Rondiste in mm oder in Prozent der Steinbreite (Standard 2 %). " +
                    "Als Schnittvorgabe: Die Facette berührt den Umriss auf der Bezugshöhe ihrer Ebene, " +
                    "Rondistenfacetten (90°) den Sollumriss.",
                "girdle 0.2 mm\nG1 angle 90 index 96 girdle",
                "5, 8.2",
            ),
            KeywordDoc(
                "pavilion",
                "pavilion { <Facettenzeilen> }",
                "Ebenenblock für den Pavillon, den unteren Teil des Steins. Die Zeilen werden in dieser Reihenfolge geschliffen.",
                "pavilion {\n    P1 angle 43 index 96 center\n}",
                "6",
            ),
            KeywordDoc(
                "crown",
                "crown { <Facettenzeilen> }",
                "Ebenenblock für die Krone, den oberen Teil des Steins. Die Zeilen werden in dieser Reihenfolge geschliffen.",
                "crown {\n    C1 angle 38 index 96 girdle\n}",
                "6",
            ),
            KeywordDoc(
                "angle",
                "<Name> angle <Winkel>[°] index …",
                "Winkel der Facette gegen die Rondistenebene in Grad, größer als 0 und höchstens 90.",
                "P1 angle 43.0 index 96 center",
                "7.1",
            ),
            KeywordDoc(
                "index",
                "… index <i1>[, <i2> …] …",
                "Position(en) auf der Teilscheibe. Jeder Index bildet mit der Symmetrie einen eigenen Umlauf.",
                "G1 angle 90 index 96, 6 girdle",
                "7.1, 7.2",
            ),
            KeywordDoc(
                "center",
                "… center",
                "Die Facette läuft durch den Mittelpunkt ihrer Ebene auf der Steinachse (Kalette oder Spitze). " +
                    "Die erste center-Zeile einer Ebene legt diesen Punkt fest.",
                "P1 angle 43 index 96 center",
                "8.1",
            ),
            KeywordDoc(
                "level",
                "… level <h> mm",
                "Die Facette beginnt auf der Höhe h über (Krone) bzw. unter (Pavillon) der Rondiste. Für Stufen- und Treppenschliffe.",
                "S2 angle 50 index 96 level 1.2 mm",
                "8.3",
            ),
            KeywordDoc(
                "depth",
                "… depth <s> mm",
                "Die Facettenebene liegt im festen Abstand s von der Steinmitte. Rückfalloption für alles, was sich anders nicht ausdrücken lässt.",
                "E1 angle 90 index 12 depth 4.5 mm",
                "8.4",
            ),
            KeywordDoc(
                "meet",
                "… meet <A>, <B> …",
                "Die Facette wird so tief geschliffen, dass sie durch den Punkt läuft, an dem sich die genannten, " +
                    "vorher geschliffenen Facettenzeilen treffen.",
                "P2 angle 44.5 index 3 meet P1, G1",
                "8.5",
            ),
            KeywordDoc(
                "table",
                "<Name> table ratio <p> %",
                "Die Tafel: waagerechte Facette in der Krone. Sie wird so hoch angesetzt, dass ihre Breite p % der Steinbreite beträgt.",
                "T table ratio 56 %",
                "8.6",
            ),
            KeywordDoc(
                "ratio",
                "<Name> table ratio <p> %",
                "Breite der Tafel in Prozent der Steinbreite.",
                "T table ratio 56 %",
                "8.6",
            ),
            KeywordDoc(
                "frosted",
                "… <Schnittvorgabe> frosted",
                "Die Facette wird geschliffen, aber nicht poliert: Sie bleibt matt (seidig-weiß, nicht spiegelnd), " +
                    "zum Beispiel für eine matte Rondiste. Ändert weder Form noch Maße noch Gewicht des Steins.",
                "G1 angle 90.0 index 96 girdle frosted",
                "7.3",
            ),
            KeywordDoc(
                "mm",
                "<Zahl> mm",
                "Längenangabe in Millimetern.",
                "outline round 10 mm",
                "5",
            ),
        ).associateBy { it.keyword }

    /** Documentation of [keyword], or null if it is no keyword. */
    fun of(keyword: String): KeywordDoc? = docs[keyword]

    val all: Collection<KeywordDoc> get() = docs.values
}
