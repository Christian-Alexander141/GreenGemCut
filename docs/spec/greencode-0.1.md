# Greencode 0.1 – Sprachspezifikation (Entwurf)

Status: **Entwurf zur fachlichen Prüfung (F2)**. Stand: 11.12.2026.
Lizenz: [CC BY 4.0](README.md) – die Spezifikation darf frei verwendet und weitergegeben werden, auch von anderen Programmen.

Greencode beschreibt einen facettierten Edelstein so, wie ein Schleifer ihn schleift: als Folge von Facetten mit Winkel, Index auf der Teilscheibe und einer Vorgabe, wie tief geschliffen wird. Aus einem Greencode-Skript berechnet der Compiler die Form des fertigen Steins, seine Maße und sein Gewicht und meldet Fehler im Schliffplan.

Diese Spezifikation legt fest, **was ein Skript bedeutet**. Sie ist so geschrieben, dass zwei unabhängige Programme aus demselben Skript denselben Stein berechnen.

Offene fachliche Fragen sind mit **[Frage F…]** markiert und in [docs/fachfragen.md](../fachfragen.md) gesammelt.

---

## 1. Ein erstes Beispiel

```text
greencode 0.1

stone "Einfacher Rundschliff" {
    material  quartz
    gear      96
    symmetry  8 mirror
    outline   round 10 mm
    girdle    0.2 mm

    pavilion {
        G1  angle 90.0  index 96  girdle      // Rondiste: Achteck, 10 mm über die Flächen
        P1  angle 43.0  index 96  center      // Pavillon-Hauptfacetten bis zur Kalette
    }

    crown {
        C1  angle 37.0  index 96  girdle      // Kronen-Hauptfacetten bis zur Rondiste
        T   table ratio 55 %                  // Tafel: 55 % der Steinbreite
    }
}
```

Jede Zeile in `pavilion` und `crown` ist eine **Facettenzeile**: Name, Winkel, Index und Schnittvorgabe. Die Symmetrie `8 mirror` macht aus `index 96` acht Facetten (96, 12, 24 … 84). Der Compiler schleift die Zeilen in der angegebenen Reihenfolge aus einem Rohblock heraus. Das Beispiel ergibt 25 Facetten, 6,56 mm Gesamthöhe und 3,07 ct (Rechnung in Abschnitt 11).

Weitere Beispiele: [Referenzschliffe](referenzschliffe/).

---

## 2. Begriffe

| Begriff | Schlüsselwort | Bedeutung |
|---|---|---|
| Stein | `stone` | Ein Schliff; eine Datei beschreibt genau einen Stein. |
| Teilscheibe | `gear` | Anzahl der Teilungen der Indexscheibe, z. B. 96. |
| Index | `index` | Drehposition auf der Teilscheibe, 1 bis `gear`. Index 0 und Index `gear` sind dieselbe Position; geschrieben wird `gear` (wie auf der Maschine). |
| Winkel | `angle` | Neigung der Facette gegen die Rondistenebene: 0° wäre parallel zur Tafel, 90° ist eine senkrechte Rondistenfacette. |
| Ebene | `pavilion`, `crown` | Unterteil (Pavillon) und Oberteil (Krone) des Steins. Rondistenfacetten (90°) stehen üblicherweise im Pavillon-Block. |
| Rondiste | `girdle` | Der umlaufende Rand zwischen Pavillon und Krone. `girdle` ist als Steinangabe die Dicke der Rondiste und als Schnittvorgabe „bis zur Rondiste“. |
| Umriss | `outline` | Sollform der Rondiste von oben gesehen: rund, oval, rechteckig, quadratisch. |
| Tafel | `table` | Die waagerechte Facette oben auf der Krone. |
| Kalette | – | Die Spitze unten am Pavillon. |
| Symmetrie | `symmetry` | n-zählige Drehsymmetrie, optional gespiegelt (`mirror`). |
| Facettenzeile | – | Eine Zeile im Pavillon- oder Kronenblock. Sie erzeugt über die Symmetrie eine oder mehrere Facetten. |
| Umlauf | – | Alle Facetten, die die Symmetrie aus *einem* Index erzeugt. |
| Schnittvorgabe | `center`, `girdle`, `level`, `depth`, `meet`, `table ratio` | Wie tief eine Facette geschliffen wird. |
| Treffpunkt | `meet` | Punkt, an dem sich bereits geschliffene Facetten treffen; eine neue Facette wird genau bis dorthin geschliffen. |

---

## 3. Koordinatensystem

Alle Längen sind in Millimetern, alle Winkel in Grad.

- Die **Steinachse** ist die z-Achse. Die Krone zeigt nach oben (+z), der Pavillon nach unten.
- **z = 0** ist die Unterkante der Rondiste. Das ist die Bezugshöhe des Pavillons.
- **z = d** (d = Rondistendicke) ist die Oberkante der Rondiste. Das ist die Bezugshöhe der Krone.
- Der **Ursprung** liegt auf der Steinachse bei z = 0.
- **Index 0 (= `gear`)** zeigt in Richtung +x. Die Indizes laufen **von oben (auf die Krone) gesehen gegen den Uhrzeigersinn**. Index i hat den Richtungswinkel φ = 360° · i / gear; bei `gear 96` liegt Index 24 bei 90° (Richtung +y). **[Frage F1-3]**
- Die **Länge** des Steins wird entlang x gemessen, die **Breite** entlang y. Bei `outline oval 12 x 9 mm` ist der Stein 12 mm lang (x) und 9 mm breit (y).

Eine Facette mit Winkel α am Index i hat die nach außen zeigende Flächennormale

- Krone: n = (sin α · cos φ, sin α · sin φ, +cos α)
- Pavillon: n = (sin α · cos φ, sin α · sin φ, −cos α)

Bei α = 90° ist die Normale waagerecht (Rondistenfacette), unabhängig von der Ebene. Jede Facette liegt in einer Ebene n · p = s. **s ist der Abstand der Facettenebene vom Ursprung.** Die Schnittvorgabe (Abschnitt 8) bestimmt s, und alles, was außerhalb der Ebene liegt (n · p > s), wird abgetragen.

---

## 4. Dateiaufbau

- Dateiendung `.grcode`, Zeichensatz UTF-8.
- Die Datei beginnt mit der Sprachversion: `greencode 0.1`.
- Danach folgt genau ein Stein: `stone "Name" { … }`.
- Kommentare beginnen mit `//` und reichen bis zum Zeilenende.
- Zeilenumbrüche und Einrückung sind frei; üblich ist eine Angabe bzw. Facettenzeile pro Zeile.
- Dezimalzahlen werden mit Punkt geschrieben (`43.5`, nicht `43,5`). Ganze Zahlen sind auch als Dezimalzahlen erlaubt, wo eine Dezimalzahl erwartet wird (`43`).
- Schlüsselwörter sind englisch und klein geschrieben. Sie können nicht als Facettennamen verwendet werden (Liste in Abschnitt 10).

---

## 5. Steinangaben

Steinangaben stehen direkt im `stone`-Block, vor oder zwischen den Ebenenblöcken. Jede Angabe darf nur einmal vorkommen – außer `notes` (Abschnitt 5.2).

| Angabe | Pflicht | Beispiel | Bedeutung |
|---|---|---|---|
| `material <id>` | nein (Warnung) | `material quartz`, `material amethyst` | Material aus der Materialdatenbank. Statt des Materials darf eine seiner **Varietäten** stehen (`amethyst` → Quarz, Varietät Amethyst); sie hat die Optik und Dichte ihres Materials und bringt eine typische Farbe mit. Ohne Material entfallen Gewicht und Materialprüfungen. |
| `color <farbton> [<ton>]` oder `color "#RRGGBB"` | nein | `color violet dark` | Farbe des Steins, soweit bestimmbar (Abschnitt 5.1). Sie bestimmt nur die Darstellung, nicht die Geometrie. |
| `gear <n>` | ja | `gear 96` | Teilscheibe mit n Teilungen, 2 bis 1000. |
| `symmetry <n> [mirror]` | nein | `symmetry 8 mirror` | n-zählige Symmetrie, n muss `gear` teilen. Ohne Angabe: keine Symmetrie (jede Facette einzeln). |
| `outline …` | ja | siehe unten | Sollumriss der Rondiste. |
| `girdle <d> mm` oder `girdle <p> %` | nein | `girdle 0.2 mm` | Rondistendicke; in Prozent bezogen auf die Steinbreite. Standard: **2 % der Breite**. **[Frage F1-4]** |
| `designer "<name>"` | nein | `designer "Alex Schmitt"` | Wer den Schliff entworfen hat (Abschnitt 5.2). |
| `date "<datum>"` | nein | `date "2026-12-12"` | Datum des Entwurfs als `JJJJ`, `JJJJ-MM` oder `JJJJ-MM-TT` (Abschnitt 5.2). |
| `notes "<text>"` | nein | `notes "Für kleine Steine."` | Hinweis zum Entwurf; darf mehrfach vorkommen, jede Zeile ist ein eigener Absatz (Abschnitt 5.2). |

**Umrissformen:**

| Schreibweise | Form | Zulässige Symmetrie |
|---|---|---|
| `outline round 10 mm` | Kreis, Durchmesser 10 mm | beliebig |
| `outline oval 12 x 9 mm` | Ellipse, 12 mm lang (x), 9 mm breit (y) | höchstens 2-zählig |
| `outline rectangle 11 x 8 mm` | Rechteck, 11 mm lang, 8 mm breit | höchstens 2-zählig |
| `outline square 8 mm` | Quadrat, Kantenlänge 8 mm | 1-, 2- oder 4-zählig |
| `outline marquise 14 x 7 mm` | Navette: zwei Kreisbögen, Spitzen bei ±x (entlang Index 0), 14 mm lang, 7 mm breit | höchstens 2-zählig |
| `outline pear 12 x 8 mm` | Tropfen: rundes Ende bei −x, Spitze bei +x (Richtung Index 0), 12 mm lang, 8 mm breit | nur 1-zählig; mit `mirror` liegt die Spiegellinie auf der Längsachse durch Index 0 |

Bei `marquise` und `pear` muss die Länge (x) größer sein als die Breite (y), sonst GC-E058. Länge läuft entlang Index 0 (x), Breite entlang y; der Ursprung (Steinachse) liegt in der Mitte von Länge und Breite.

Das Malzeichen darf als `x` oder `×` geschrieben werden, mit oder ohne Leerzeichen (`12 x 9`, `12x9`, `12 × 9`).

Der Umriss ist eine **Sollform**: Die Rondistenfacetten werden so geschliffen, dass sie ihn von außen berühren (Abschnitt 8.2). Bei 16 Rondistenfacetten auf einem runden Umriss entsteht also ein 16-Eck, dessen Flächen den Kreis berühren.

### 5.1 Farbe

Die Farbe ist freiwillig. Sie wird als Farbton mit optionalem Ton geschrieben oder als genauer Farbcode:

```text
color violet          // Farbton, mittlerer Ton
color blue dark       // Farbton und Ton: light (hell), medium (mittel), dark (dunkel)
color "#7C42B8"       // genauer Farbcode im sRGB-Format #RRGGBB
```

| Farbton | Bedeutung | Farbton | Bedeutung |
|---|---|---|---|
| `colorless` | farblos | `violet` | violett |
| `yellow` | gelb | `blue` | blau |
| `golden` | goldgelb | `teal` | blaugrün |
| `orange` | orange | `green` | grün |
| `brown` | braun | `olive` | olivgrün |
| `red` | rot | `gray` | grau |
| `pink` | rosa | `black` | schwarz |
| `purple` | purpur | | |

- `colorless` und `black` haben keinen helleren oder dunkleren Ton; ein Ton dahinter wird mit GC-W004 ignoriert.
- **Ohne `color`** gilt die typische Farbe der Varietät (`material amethyst` → violett), sonst die des Materials (Quarz → farblos). Hat auch das Material keine typische Farbe (z. B. Beryll, Korund), ist die Farbe offen.
- Die Farbe ändert weder Geometrie noch Gewicht. Programme verwenden sie für die Darstellung, z. B. für eine realistische Ansicht des fertigen Steins. Die Farbwerte der Farbtöne legt diese Spezifikation nicht fest.

### 5.2 Angaben zum Entwurf

Optionale Metadaten zum Entwurf. `designer` und `date` dürfen höchstens einmal vorkommen (ein zweites Mal → GC-E031); `notes` darf mehrfach vorkommen – das ist die Ausnahme von „jede Angabe nur einmal“ in Abschnitt 5. Jede `notes`-Zeile wird zu einem eigenen Absatz in der Schleifanleitung.

```text
designer "Alex Schmitt"
date "2026-12-12"
notes "Für kleine Steine unter 6 mm."
notes "Dop auf der Tafel kleben."
```

| Angabe | Pflicht | Beispiel | Bedeutung |
|---|---|---|---|
| `designer "…"` | nein | `designer "Alex Schmitt"` | Wer den Schliff entworfen hat. Fehlt die Zeichenkette → GC-E029. |
| `date "…"` | nein | `date "2026-12"` | Datum des Entwurfs als `JJJJ`, `JJJJ-MM` oder `JJJJ-MM-TT`. Ein anderes Format oder ein unmöglicher Tag (z. B. `2026-02-30`, `2026-13`) → GC-E056. Fehlt die Zeichenkette → GC-E029. |
| `notes "…"` | nein | `notes "…"` | Hinweis zum Entwurf, darf mehrfach vorkommen. Fehlt die Zeichenkette → GC-E029. |

Die Angaben ändern weder Geometrie noch Gewicht. Die Schleifanleitung zeigt `designer` und `date` in einer Zeile unter dem Namen des Steins (ein vollständiges Datum in der Sprache der Oberfläche, `JJJJ-MM` und `JJJJ` so wie geschrieben) und die `notes` als eigene Absätze unter der Überschrift „Hinweise“ vor der Tabelle. Der JSON-Export enthält sie als `designer`, `date` und `notes` (Liste), jeweils nur, wenn vorhanden.

---

## 6. Ebenen und Reihenfolge

```text
pavilion { <Facettenzeilen> }
crown    { <Facettenzeilen> }
```

- Die Facettenzeilen werden **in der Reihenfolge der Datei** geschliffen, Block für Block, Zeile für Zeile. Die Reihenfolge im Skript ist die Schleifreihenfolge.
- Ein Ebenenblock darf mehrfach vorkommen, z. B. Pavillon, dann Krone, dann noch einmal Pavillon.
- Die Ebene bestimmt die Richtung der Facette (nach unten oder oben geneigt) und die Bezugshöhe für `girdle`, `level` und `center`.
- Rondistenfacetten (90°) dürfen in beiden Blöcken stehen; ihre Lage hängt nicht von der Ebene ab. Üblich ist der Pavillon-Block, weil die Rondiste dort zuerst geschliffen wird.
- Eine Schnittvorgabe darf sich nur auf Facetten beziehen, die **vorher** in der Datei stehen.

---

## 7. Facettenzeilen und Symmetrie

### 7.1 Aufbau

```text
<Name>  angle <Winkel>[°]  index <i1>[, <i2> …]  <Schnittvorgabe>  [frosted]
<Name>  table ratio <p> %  [frosted]
```

- **Name:** frei wählbar, eindeutig im Stein, z. B. `P1`, `G1`, `Krone-Haupt`. Erlaubt sind Buchstaben, Ziffern, `_` und `-`, beginnend mit einem Buchstaben oder `_`.
- **Winkel:** größer als 0° und höchstens 90°. Das Gradzeichen ist optional.
- **Index:** ein oder mehrere Indizes, durch Komma getrennt.
- **Schnittvorgabe:** siehe Abschnitt 8.
- **Oberfläche:** optional `frosted` am Ende der Zeile – die Facette bleibt matt (nicht poliert), siehe Abschnitt 7.3.

Die Tafel ist eine eigene Zeilenform ohne Winkel und Index.

### 7.2 Symmetrie und Umläufe

Aus jedem Index i einer Zeile erzeugt die Symmetrie einen **Umlauf**. Mit Schrittweite k = gear / n:

- **`symmetry n`**: i, i + k, i + 2k, … (n Positionen)
- **`symmetry n mirror`**: zusätzlich die Spiegelbilder −i, −i + k, −i + 2k, … (gespiegelt an der Linie durch Index 0)

Positionen werden modulo `gear` gerechnet, Doppelte fallen weg. Beispiele mit `gear 96`:

| Symmetrie | Index | Umlauf |
|---|---|---|
| `8 mirror` | 96 | 96, 12, 24, 36, 48, 60, 72, 84 (8 Facetten, liegen auf Spiegellinien) |
| `8 mirror` | 3 | 3, 9, 15, 21 … 93 (16 Facetten) |
| `2 mirror` | 96 | 96, 48 |
| `2 mirror` | 12 | 12, 36, 60, 84 |
| `4 mirror` | 6 | 6, 18, 30 … 90 (8 Facetten) |

**Alle Facetten eines Umlaufs werden gleich tief geschliffen** (gleicher Abstand s), weil sie durch die Symmetrie gleichwertig sind. Ausnahme: `girdle` und `level` bestimmen die Tiefe für jede Facette einzeln (bei symmetrischen Steinen ergibt das dieselbe Tiefe).

Stehen mehrere Indizes in einer Zeile, bildet jeder Index **seinen eigenen Umlauf** und wird für sich berechnet. `G1 angle 90.0 index 96, 6 girdle` erzeugt bei `8 mirror` also zwei Umläufe zu je 8 Facetten. Liegt ein Index schon in einem früheren Umlauf derselben Zeile, wird er mit einer Warnung übersprungen.

### 7.3 Oberfläche: `frosted`

`frosted` am Ende einer Facettenzeile (Winkelzeile und Tafelzeile) bedeutet: Die Facette wird geschliffen, aber **nicht poliert** – sie bleibt matt (seidig-weiß, nicht spiegelnd). Das ist ein Gestaltungseffekt, den Schleifer etwa für eine matte Rondiste oder einen mattierten Pavillon einsetzen.

`frosted` ändert weder die Geometrie noch Maße oder Gewicht des Steins; Programme nutzen es nur für die Darstellung und die Schleifanleitung. Beispiel:

```text
G1  angle 90.0  index 96  girdle  frosted   // matte Rondiste
```

### 7.4 Vorform: `preform`

`preform` am Ende einer Winkelzeile bedeutet: Die Facette ist eine **Vorform** – sie liefert nur Treffpunkte für spätere Facetten und wird danach **ganz weggeschliffen**. Im fertigen Stein ist sie nicht mehr zu sehen. Das ist der Zweck (z. B. eine CAM-Vorform, die den Umriss für die Hauptfacetten vorgibt); ohne `preform` meldet der Compiler eine vollständig abgetragene Facette als Warnung GC-W011.

- `preform` steht wie `frosted` am Ende der Zeile; beide sind in beliebiger Reihenfolge erlaubt (`preform frosted` oder `frosted preform`). In einer Tafelzeile ist `preform` nicht erlaubt (GC-E057).
- `meet` darf Vorform-Zeilen als Ziel nennen – genau dafür sind sie da.
- Ist eine Vorform im fertigen Stein noch sichtbar, gibt es die Warnung GC-W013. `preform` zusammen mit `frosted` ist wirkungslos (GC-W005): Die matte Fläche wird mit der Vorform weggeschliffen.

```text
pavilion {
    G1  angle 90.0  index 96, 6  girdle
    V1  angle 45.0  index 96     center  preform   // Vorform: liefert den Treffpunkt für P2
    P2  angle 44.5  index 3      meet V1, G1       // schleift V1 dabei ganz weg
}
```

---

## 8. Schnittvorgaben

Jede Schnittvorgabe legt den Abstand s der Facettenebene fest (Abschnitt 3). Alle Vorgaben beziehen sich auf den Stein, wie er **nach den vorhergehenden Zeilen** aussieht.

### 8.1 `center` – bis zur Mitte

Die Facette läuft durch den **Mittelpunkt ihrer Ebene** auf der Steinachse: im Pavillon die Kalette, in der Krone die Spitze (bei Kronen ohne Tafel).

- Die **erste** `center`-Zeile einer Ebene wird wie `girdle` geschliffen (8.2). Der Punkt, an dem sie die Steinachse schneidet, wird zum Mittelpunkt der Ebene.
- **Alle weiteren** `center`-Zeilen derselben Ebene laufen durch diesen Mittelpunkt, unabhängig von ihrem Winkel.
- Bei 90° ist `center` nicht möglich.

Damit bestimmt die erste Hauptfacette die Pavillontiefe, und alle weiteren treffen sich garantiert in einer Spitze. Bei länglichen Umrissen muss der Schleifer die Winkel so wählen, dass die weiteren Facetten die Rondiste auch erreichen (siehe [Referenzschliff 4](referenzschliffe/04-ovalschliff.grcode)).

### 8.2 `girdle` – bis zur Rondiste

Die Facette berührt den Umriss auf der **Bezugshöhe ihrer Ebene**: im Pavillon bei z = 0, in der Krone bei z = d.

- **Rondistenfacetten (90°)** berühren den Sollumriss (`outline`).
- **Geneigte Facetten** berühren die bereits geschliffene Rondiste, also deren Querschnitt auf der Bezugshöhe. Gibt es noch keine Rondistenfacetten, berühren sie den Sollumriss.

„Berühren“ heißt: Die Facettenebene schneidet die Bezugshöhe in einer Geraden, die den Umriss bzw. Rondistenquerschnitt von außen gerade noch berührt.

### 8.3 `level h mm` – auf Höhe

Die Facette berührt den **aktuellen Stein auf der Höhe h** über der Bezugshöhe der Ebene: im Pavillon bei z = −h, in der Krone bei z = d + h. Sie beginnt also genau auf dieser Höhe.

`level` ist für **Stufen- und Treppenschliffe** gedacht. Haben alle Facetten einer Stufe dieselbe Höhe, liegt die Kante zur vorigen Stufe rundum waagerecht, auch über Ecken hinweg (siehe [Referenzschliff 3](referenzschliffe/03-treppenschliff.grcode)). Ragt der Stein nicht bis zur Höhe h, ist das ein Fehler. **[Frage F2-5]**

### 8.4 `depth s mm` – fester Abstand

Die Facettenebene liegt im **Abstand s vom Ursprung** (Steinachse bei z = 0). Bei Rondistenfacetten ist das einfach der Abstand von der Steinachse, z. B. für abgeschrägte Ecken eines Rechtecks. `depth` ist die Rückfalloption für alles, was sich mit den anderen Vorgaben nicht ausdrücken lässt.

### 8.5 `meet A, B …` – bis zum Treffpunkt

Die Facette wird so tief geschliffen, dass sie durch einen Punkt läuft, an dem sich die genannten Facettenzeilen A, B … treffen. Gemeint sind alle Facetten dieser Zeilen, nicht eine einzelne. Es müssen mindestens zwei verschiedene, vorher geschliffene Zeilen genannt werden.

**Steine mit Spiegelsymmetrie (Regelfall).** Jede Facette hat ein nächstgelegenes Spiegelbild auf der anderen Seite einer Spiegellinie; bei `8 mirror` ist das zu Index 3 der Index 93 (Spiegellinie durch 96) und der Index 9 (Spiegellinie durch 6). Die Facette trifft ihr Spiegelbild genau auf der Spiegellinie. Der Treffpunkt ist deshalb der Punkt, **an dem die genannten Facetten sich auf dieser Spiegellinie treffen**. Gibt es mehrere gleich nahe Spiegelbilder und damit mehrere solcher Punkte, gilt der **tiefste**, also der, der am wenigsten vom Stein übrig lässt.

Beispiel Rundbrillant: `P2 angle 44.5 index 3 meet P1, G1`. Die untere Rondistenfacette bei 3 trifft ihr Spiegelbild bei 93 genau dort, wo die Pavillon-Hauptfacette 96 die Rondiste berührt. Ebenso treffen sich die Sterne `C2 … index 6 meet C1, T` paarweise dort, wo eine Kronen-Hauptfacette die Tafel berührt; danach berührt jede Kronen-Hauptfacette die Tafel nur noch in einer Ecke.

**Steine ohne Spiegelsymmetrie.** Der Umlauf wird so tief geschliffen wie möglich, solange sich die genannten Facetten noch in mindestens einem Punkt berühren.

**Fehler:** Berühren sich die genannten Facetten gar nicht (oder nicht auf der Spiegellinie), meldet der Compiler `GC-E060`. Berühren sie sich, egal wie tief geschliffen wird, meldet er `GC-E061`.

**Grenzen in 0.1.** Die Spiegellinien-Regel trifft die Absicht des Schleifers, wenn die Facette an eine Spiegellinie grenzt. Das ist bei allen 8- und 4-zähligen Schliffen der Fall. Bei 2-zähligen Steinen (Oval, Rechteck) liegen zwischen zwei Spiegellinien viele Facetten, und der Treffpunkt einer Facette mitten in diesem Bereich lässt sich so nicht festlegen. Für solche Facetten bleiben `center`, `girdle`, `level` und `depth`. Wie der Schleifer solche Treffpunkte selbst bezeichnet und notiert, klären wir mit Alex Schmitt. **[Frage F2-1, F2-2]**

### 8.6 `table ratio p %` – Tafel

Die Tafel ist eine waagerechte Facette in der Krone. Sie wird so hoch angesetzt, dass ihre **Breite p % der Steinbreite** beträgt (beide quer zu Index 0 gemessen, also entlang y). Ein Stein hat höchstens eine Tafel; sie darf nur in der Krone stehen. Ist die Tafelgröße mit der vorhandenen Krone nicht erreichbar, ist das ein Fehler. **[Frage F1-5]**

---

## 9. Abtragsmodell und Ergebnis

### 9.1 Vom Rohblock zum Stein

1. Der Compiler beginnt mit einem Rohblock, der deutlich größer ist als der Umriss.
2. Für jede Facettenzeile in Dateireihenfolge und jeden Umlauf der Zeile: Abstand s nach der Schnittvorgabe bestimmen, dann alles außerhalb der Ebene abtragen.
3. Der fertige Stein ist der Schnitt aller Halbräume, also ein **konvexer Körper**. Hohlschliffe und konkave Facetten gibt es in Greencode 0.1 nicht.

Geometrische Vergleiche verwenden eine Toleranz von 10⁻⁹ der Steingröße. Ein Treffpunkt gilt als erreicht, wenn der Punkt höchstens 10⁻⁸ der Steingröße von allen beteiligten Facetten entfernt ist.

### 9.2 Prüfungen beim Schleifen

| Situation | Meldung |
|---|---|
| Eine Zeile trägt nichts ab. | Warnung `GC-W010` |
| Alle Facetten einer Zeile werden später wieder vollständig abgetragen. | Warnung `GC-W011` |
| Teile des Rohblocks sind übrig, der Stein ist nicht rundum geschliffen. | Warnung `GC-W012` |
| Eine Zeile schleift den ganzen Stein weg. | Fehler `GC-E063` |

### 9.3 Kennzahlen

| Kennzahl | Definition |
|---|---|
| Länge, Breite | Ausdehnung des Steins entlang x bzw. y |
| Gesamthöhe | höchster minus tiefster Punkt |
| Kronenhöhe | höchster Punkt minus Rondistendicke |
| Pavillontiefe | Abstand des tiefsten Punkts unter z = 0 |
| Prozentangaben | bezogen auf die **Breite** |
| Tafelgröße | Breite der Tafel (entlang y) geteilt durch die Steinbreite |
| Volumen | Volumen des fertigen Steins in mm³ |
| Gewicht | Volumen in cm³ × Dichte (g/cm³) / 0,2 g, in Karat |
| Facettenzahl | jede sichtbare Fläche zählt einzeln, aufgeteilt nach Pavillon, Rondiste, Krone, Tafel |

---

## 10. Grammatik

Die Grammatik in EBNF. Leerzeichen, Zeilenumbrüche und Kommentare dürfen zwischen allen Symbolen stehen.

```ebnf
file        = header , stone ;
header      = "greencode" , NUMBER ;
stone       = "stone" , STRING , "{" , { stone-item } , "}" ;
stone-item  = material | color | gear | symmetry | outline | girdle | designer | date | notes | tier ;

material    = "material" , IDENTIFIER ;
color       = "color" , ( STRING | IDENTIFIER , [ IDENTIFIER ] ) ;   (* Farbe und Ton auf derselben Zeile *)
gear        = "gear" , INTEGER ;
symmetry    = "symmetry" , INTEGER , [ "mirror" ] ;
outline     = "outline" , ( ( "round" | "square" ) , NUMBER
                          | ( "oval" | "rectangle" | "pear" | "marquise" ) , NUMBER , TIMES , NUMBER ) , "mm" ;
girdle      = "girdle" , NUMBER , ( "mm" | "%" ) ;
designer    = "designer" , STRING ;
date        = "date" , STRING ;
notes       = "notes" , STRING ;

tier        = ( "pavilion" | "crown" ) , "{" , { facet } , "}" ;
facet       = NAME , ( table | angled ) , { "frosted" | "preform" } ;   (* in beliebiger Reihenfolge, je höchstens einmal; preform nicht in der Tafelzeile *)
table       = "table" , "ratio" , NUMBER , "%" ;
angled      = "angle" , NUMBER , [ "°" ] , "index" , INTEGER , { "," , INTEGER } , cut ;
cut         = "center"
            | "girdle"
            | "level" , NUMBER , "mm"
            | "depth" , NUMBER , "mm"
            | "meet" , NAME , { "," , NAME } ;
```

**Lexikalische Regeln:**

| Symbol | Regel |
|---|---|
| `NUMBER` | Ziffern, optional mit Punkt und weiteren Ziffern: `10`, `43.5` |
| `INTEGER` | `NUMBER` ohne Nachkommastellen |
| `IDENTIFIER` | Buchstabe oder `_`, danach Buchstaben, Ziffern, `_` oder `-` |
| `NAME` | `IDENTIFIER`, das kein Schlüsselwort ist |
| `STRING` | Text in `"…"` auf einer Zeile; `\"` steht für ein Anführungszeichen |
| `TIMES` | `x` direkt nach einer Zahl (gefolgt von Ziffer, Leerzeichen oder Dateiende) oder `×` |
| Kommentar | `//` bis zum Zeilenende |

**Schlüsselwörter:** `greencode`, `stone`, `material`, `color`, `gear`, `symmetry`, `mirror`, `outline`, `round`, `oval`, `rectangle`, `square`, `girdle`, `designer`, `date`, `notes`, `pavilion`, `crown`, `angle`, `index`, `center`, `level`, `depth`, `meet`, `table`, `ratio`, `frosted`, `preform`, `pear`, `marquise`, `mm`.

---

## 11. Beispielrechnung: Referenzschliff 1

Der [einfache Rundschliff](referenzschliffe/01-einfacher-rundschliff.grcode) lässt sich von Hand nachrechnen; der Compiler muss dasselbe Ergebnis liefern (das prüft ein automatischer Test).

**Facetten.** `8 mirror` und `index 96` ergeben je 8 Facetten für G1, P1 und C1, dazu die Tafel: **25 Facetten**.

**Rondiste (G1).** 8 senkrechte Facetten berühren den Kreis mit Radius 5 mm: ein regelmäßiges Achteck mit 5 mm Abstand von der Achse zu jeder Fläche. Die Fläche eines solchen Achtecks mit Inkreisradius r ist A(r) = 8 · tan 22,5° · r² = 3,31371 · r², also A(5) = 82,843 mm².

**Pavillon (P1).** Die erste `center`-Zeile wird bis zur Rondiste geschliffen: Sie läuft durch die Unterkante der Rondistenfläche bei 5 mm Abstand und fällt mit 43° zur Achse. Kalette: 5 · tan 43° = **4,663 mm** unter der Rondiste (46,6 % der Breite).

**Krone (C1, T).** C1 läuft durch die Oberkante der Rondiste (5 mm Abstand, z = 0,2) und steigt mit 37° nach innen. Die Tafel ist 55 % von 10 mm = 5,5 mm breit, ihre Kanten liegen also 2,75 mm von der Achse. Kronenhöhe: (5 − 2,75) · tan 37° = **1,696 mm** (17,0 %).

**Gesamthöhe.** 4,663 + 0,2 + 1,696 = **6,558 mm**.

**Volumen.** Achteckpyramide + Achteckprisma + Achteckpyramidenstumpf:

| Teil | Rechnung | Volumen |
|---|---|---|
| Pavillon | A(5) · 4,663 / 3 | 128,75 mm³ |
| Rondiste | A(5) · 0,2 | 16,57 mm³ |
| Krone | 1,696 / 3 · (A(5) + A(2,75) + √(A(5) · A(2,75))) = 0,5652 · (82,843 + 25,060 + 45,563) | 86,73 mm³ |
| **Summe** | | **232,06 mm³** |

**Gewicht.** Quarz, Dichte 2,65 g/cm³: 0,23206 cm³ · 2,65 / 0,2 = **3,07 ct**.

Ausgabe des Compilers:

```text
$ greencode build docs/spec/referenzschliffe/01-einfacher-rundschliff.grcode
Einfacher Rundschliff – Quarz
  Facetten:        25 (Pavillon 8, Rondiste 8, Krone 8, Tafel 1)
  L × B × H:       10,00 × 10,00 × 6,56 mm
  Krone:           1,70 mm (17,0 %)
  Pavillon:        4,66 mm (46,6 %)
  Rondiste:        0,20 mm
  Tafel:           55,0 %
  Volumen:         232,06 mm³, ca. 3,07 ct
```

---

## 12. Meldungen

Meldungen haben einen festen Code. Fehler (`GC-E…`) verhindern die Berechnung des Steins, Warnungen (`GC-W…`) nicht. Die Texte in diesem Abschnitt stehen auf Deutsch; GreenGemCut gibt die Meldungen auch auf Englisch aus (ADR 0018), die Codes sind in beiden Sprachen gleich. Format auf der Kommandozeile:

```text
datei.grcode:12:35: Fehler GC-E050: Facette 'P3' ist nicht (oder erst später) definiert. Meinten Sie 'P2'?
```

### 12.1 Syntax (GC-E001 bis GC-E029, GC-E057)

| Code | Bedeutung |
|---|---|
| GC-E001 | Unerwartetes Zeichen |
| GC-E002 | Zeichenkette nicht abgeschlossen |
| GC-E003 | Text nach dem Ende des Steins |
| GC-E004 | Datei beginnt nicht mit `greencode <version>` |
| GC-E005 | Sprachversion fehlt |
| GC-E006 | `stone "Name" { … }` erwartet |
| GC-E007 | Name des Steins fehlt |
| GC-E008 | `{` fehlt |
| GC-E009 | Angabe erwartet |
| GC-E010 | Facettenzeile außerhalb von `pavilion` bzw. `crown` |
| GC-E011 | Unbekannte Angabe im Stein |
| GC-E012 | Material fehlt nach `material` |
| GC-E013 | Unbekannte Umrissform |
| GC-E014 | Zweites Maß fehlt (oval, rectangle) |
| GC-E015 | Facettenname erwartet |
| GC-E016 | Schlüsselwort als Facettenname |
| GC-E017 | `ratio` fehlt nach `table` |
| GC-E018 | `%` fehlt |
| GC-E019 | `angle` oder `table` fehlt nach dem Facettennamen |
| GC-E020 | Dezimalkomma statt Dezimalpunkt |
| GC-E021 | `index` fehlt |
| GC-E022 | Facettenname nach `meet` erwartet |
| GC-E023 | Schnittvorgabe fehlt oder unbekannt |
| GC-E024 | `}` fehlt |
| GC-E025 | Zahl erwartet |
| GC-E026 | Ganze Zahl erwartet |
| GC-E027 | Einheit `mm` fehlt |
| GC-E028 | Farbe fehlt nach `color` |
| GC-E029 | Zeichenkette fehlt nach `designer`, `date` oder `notes` |
| GC-E057 | `preform` in einer Tafelzeile |

Nach einem Syntaxfehler liest der Parser ab der nächsten Zeile weiter, damit alle Syntaxfehler auf einmal gemeldet werden.

### 12.2 Bedeutung (GC-E030 bis GC-E056, GC-E058, GC-W001 bis GC-W005)

| Code | Bedeutung |
|---|---|
| GC-E030 | Sprachversion wird nicht unterstützt |
| GC-E031 | Steinangabe doppelt |
| GC-E032 | `gear` fehlt |
| GC-E033 | `gear` außerhalb 2 bis 1000 |
| GC-E034 | Symmetrie kleiner als 1 |
| GC-E035 | Symmetrie teilt die Teilscheibe nicht |
| GC-E036 | `outline` fehlt |
| GC-E037 | Maß nicht größer als 0 |
| GC-E038 | Symmetrie passt nicht zum Umriss |
| GC-E039 | Rondiste dicker als der Stein breit |
| GC-E040 | Unbekanntes Material (mit Vorschlag) |
| GC-E041 | Facettenname doppelt |
| GC-E042 | Zweite Tafel |
| GC-E043 | Winkel nicht im Bereich 0° < α ≤ 90° |
| GC-E044 | `center` bei 90° |
| GC-E045 | Index außerhalb der Teilscheibe |
| GC-E046 | `depth` nicht größer als 0 mm |
| GC-E047 | Tafel außerhalb der Krone |
| GC-E048 | Tafelgröße nicht zwischen 0 % und 100 % |
| GC-E049 | Facette soll sich selbst treffen |
| GC-E050 | Treffpunkt nennt eine unbekannte oder spätere Facette (mit Vorschlag) |
| GC-E051 | Treffpunkt nennt weniger als zwei verschiedene Facetten |
| GC-E052 | `level` nicht größer als 0 mm |
| GC-E053 | Unbekannter Farbton (mit Vorschlag) |
| GC-E054 | Unbekannter Ton (erlaubt: `light`, `medium`, `dark`) |
| GC-E055 | Farbcode nicht im Format `#RRGGBB` |
| GC-E056 | Datum nicht als `JJJJ`, `JJJJ-MM` oder `JJJJ-MM-TT` bzw. unmöglicher Tag |
| GC-E058 | Bei `pear`/`marquise` Länge nicht größer als Breite |
| GC-W001 | Kein Material angegeben |
| GC-W002 | Index durch die Symmetrie schon enthalten |
| GC-W003 | Facette im Treffpunkt doppelt genannt |
| GC-W004 | Ton bei `colorless` oder `black` wird ignoriert |
| GC-W005 | `preform` und `frosted` zusammen: frosted hat keine Wirkung |

### 12.3 Geometrie (GC-E060 bis GC-E064, GC-W010 bis GC-W013)

| Code | Bedeutung |
|---|---|
| GC-E060 | Kein Treffpunkt: Die genannten Facetten berühren sich nicht |
| GC-E061 | Treffpunkt nicht bestimmbar: Die Facetten berühren sich unabhängig von der Tiefe |
| GC-E062 | Tafelgröße nicht erreichbar |
| GC-E063 | Facette schleift den ganzen Stein weg |
| GC-E064 | `level`: Der Stein reicht nicht bis zu dieser Höhe |
| GC-W010 | Facette trägt nichts ab |
| GC-W011 | Facette wird später vollständig abgetragen |
| GC-W012 | Teile des Rohblocks sind übrig |
| GC-W013 | Vorform ist im fertigen Stein noch sichtbar |

### 12.4 Material und Optik (GC-W020)

Diese Prüfungen brauchen ein Material (`material`); ohne Material entfallen sie (GC-W001).

| Code | Bedeutung |
|---|---|
| GC-W020 | Pavillonfacette flacher als der kritische Winkel des Materials: Licht, das durch die Krone eintritt, verlässt den Stein durch den Pavillon |

Zu GC-W020:

- **Kritischer Winkel:** Er folgt aus dem kleinsten Brechungsindex des Materials (θ = arcsin(1/n)).
- **Geprüfte Facetten:** Pavillonfacetten unter 90°, die im fertigen Stein noch vorhanden sind.
- **Nicht geprüft:** Rondisten- und Kronenfacetten.

Weitere Material- und Optikprüfungen folgen in Meilenstein M3. Grenzwerte und Auswahl stimmen wir mit Alex Schmitt ab (F3).

---

## 13. Referenzschliffe

| Datei | Schliff | Zeigt |
|---|---|---|
| [01-einfacher-rundschliff.grcode](referenzschliffe/01-einfacher-rundschliff.grcode) | Einfacher Rundschliff, Quarz | `center`, `girdle`, Tafel; Handrechnung in Abschnitt 11 |
| [02-rundbrillant.grcode](referenzschliffe/02-rundbrillant.grcode) | Rundbrillant, Quarz | Treffpunkte (`meet`), 16-eckige Rondiste |
| [03-treppenschliff.grcode](referenzschliffe/03-treppenschliff.grcode) | Treppenschliff, Beryll | Stufen mit `level`, abgeschrägte Ecken mit `depth` |
| [04-ovalschliff.grcode](referenzschliffe/04-ovalschliff.grcode) | Ovalschliff, Korund | 2-zählige Symmetrie, verschiedene Winkel je Richtung |
| [05-kissenschliff.grcode](referenzschliffe/05-kissenschliff.grcode) | Kissenschliff, Spinell | 4-zählige Symmetrie, Rondiste aus Seiten, Ecken und Zwischenfacetten |
| [06-navette.grcode](referenzschliffe/06-navette.grcode) | Navette, Quarz | Umriss `marquise`, 2-zählige Spiegelsymmetrie, Kiel statt Kalettenpunkt, alle Facetten mit `girdle` |
| [07-tropfen.grcode](referenzschliffe/07-tropfen.grcode) | Tropfen, Quarz | Umriss `pear`, 1-zählige Spiegelsymmetrie (Spiegel auf der Längsachse), Kalette unter dem runden Ende mit Kiel zur Spitze |

Die Winkel sind fachlich plausibel gewählt, aber noch **nicht von einem Schleifer geprüft** (F2).

---

## 14. Nicht in Version 0.1

Bewusst ausgelassen und für spätere Versionen vorgemerkt:

- Mehrere Steine oder Varianten in einer Datei, Parameter und Variablen
- Treffpunkte an einzelnen, benannten Facetten (z. B. „P1 bei Index 12“) statt an ganzen Zeilen
- Konkave Facetten und Hohlschliffe, gebogene Flächen (Cabochon)
- Rondiste aus dem Umriss ohne Rondistenfacetten (gebrutete Rondiste)
- Maschinenspezifische Angaben (Indexrichtung, Winkelversatz, Cheater)
- Schliffreihenfolge, die von der Reihenfolge der Beschreibung abweicht
