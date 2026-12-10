# 0005 – Geometriemodell und Semantik der Schnittvorgaben

Status: angenommen (fachliche Prüfung in F2 steht aus)
Datum: 2026-12-10

## Kontext

Der Compiler muss aus einem Greencode-Skript eindeutig einen Stein berechnen. Zwei Fragen bestimmen die Engine:

1. Wie wird der Stein dargestellt und geschnitten?
2. Was bedeuten Schnittvorgaben wie „bis zum Treffpunkt“ genau? Schliffdiagramme beschreiben das oft nur in Worten („cut to meet“), und Programme wie GemCAD lassen den Nutzer den Treffpunkt im Bild anklicken. Eine Textsprache braucht eine feste Regel.

## Entscheidung

**Geometrie.** Jede Facette ist eine Ebene; alles auf ihrer Außenseite wird abgetragen. Der Stein entsteht aus einem großen Rohblock, der nacheinander mit jeder Facettenebene beschnitten wird. Er bleibt dadurch immer ein konvexes Polyeder. Die Engine (`gem-geometry`) kennt nur Ebenen, Umläufe und Schnittregeln, aber keine Greencode-Syntax. Der Compiler übersetzt Facettenzeilen in Schnittschritte.

**Koordinaten.** z ist die Steinachse, z = 0 die Unterkante der Rondiste, Index 0 zeigt nach +x, die Indizes laufen von oben gesehen gegen den Uhrzeigersinn.

**Schnittvorgaben** (vollständig in der [Spezifikation, Abschnitt 8](../spec/greencode-0.1.md)):

- `center`: Die erste `center`-Zeile einer Ebene wird bis zur Rondiste geschliffen und legt den Mittelpunkt auf der Achse fest; alle weiteren laufen durch diesen Punkt.
- `girdle`: Die Facette berührt den Umriss bzw. die schon geschliffene Rondiste auf der Bezugshöhe der Ebene.
- `level h mm`: Die Facette berührt den aktuellen Stein auf der Höhe h unter bzw. über der Rondiste (für Stufen).
- `depth s mm`: fester Abstand vom Ursprung.
- `meet A, B`: Bei Spiegelsymmetrie trifft die Facette ihr nächstes Spiegelbild auf der Spiegellinie, und zwar an der Stelle, an der sich A und B auf dieser Linie treffen. Bei mehreren gleich nahen Spiegelbildern gilt der tiefste Punkt. Ohne Spiegelsymmetrie wird der Umlauf so tief geschliffen, wie sich A und B noch berühren (Bisektion).
- `table ratio p %`: Höhe der Tafel per Bisektion, bis ihre Breite p % der Steinbreite erreicht.

Alle Facetten eines Umlaufs bekommen denselben Abstand, außer bei `girdle` und `level`, die für jede Facette einzeln rechnen.

## Folgen

- Die Engine ist klein, schnell (Rundbrillant unter einer Sekunde) und gut testbar; Volumen, Maße und Facettenzahlen lassen sich von Hand nachrechnen.
- Konkave Facetten, Hohlschliffe und gebogene Flächen sind ausgeschlossen. Sie bräuchten ein anderes Modell (z. B. CSG oder Netze) und sind für das MVP nicht nötig.
- Die Treffpunkt-Regel deckt 8- und 4-zählige Schliffe ab. Bei 2-zähligen Steinen (Oval, Rechteck) gibt es für Facetten zwischen den Spiegelachsen keinen eindeutigen Treffpunkt. Dort bleiben `center`, `girdle`, `level` und `depth`. Ob Treffpunkte an einzelnen Facetten (z. B. „P1 bei Index 12“) nötig sind, klären wir in F2 (Fragen F2-1 und F2-2).
- Die erste Bisektion-Variante („so tief wie die Facetten sich noch berühren“) scheiterte bei Umläufen, die nicht alle Berührstellen der genannten Facetten erreichen, z. B. im Oval. Deshalb gilt sie nur noch ohne Spiegelsymmetrie.
