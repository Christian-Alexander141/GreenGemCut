# GreenGemCut – Projektplan

Stand: 12.12.2026 · Grundlage: [Projektantrag](projektantrag.md) · Status: M0 und M2 abgeschlossen, M1 bis auf die Termine F1/F2 mit Alex Schmitt umgesetzt, Umfang von Release 0.1 festgelegt (Abschnitt 2)

---

## 1. Kurzfassung und Positionierung

### 1.1 Kurzfassung

Ziel des ersten Entwicklungsabschnitts (MVP) ist eine eigenständige IntelliJ-basierte Entwicklungsumgebung, in der ein Greencode-Skript geschrieben, geprüft und als 3D-Stein betrachtet werden kann. Sie wird unter Linux Mint als `.deb` und unter Windows als `.exe` installiert, ab Release 0.1 auch unter macOS. Den genauen Umfang von Release 0.1 legt Abschnitt 2 fest; die Maschinenanbindung folgt danach.

Gegenüber der Phasenfolge im Antrag schlägt dieser Plan drei Weichenstellungen vor:

1. **Kern zuerst, IDE danach.** Parser, Compiler, Geometrie-Engine und Materialdatenbank entstehen als reine Kotlin-Bibliotheken ohne IntelliJ-Abhängigkeit. Sie sind damit ohne IDE testbar und lassen sich später direkt für Kommandozeile, Export und Maschinenschnittstelle wiederverwenden.
2. **Durchstich vor Breite.** Ein einfacher Stein läuft früh einmal komplett durch Skript → Compiler → Geometrie → 3D. Erst danach wird jede Stufe ausgebaut. Die größten Risiken liegen im Sprachdesign und in der Geometrie, nicht im Editor – die sollen zuerst auf den Tisch.
3. **Eigene IDE von Anfang an (geändert am 10.12.2026).** Ursprünglich sollte GreenGemCut bis Release 0.1 als Plugin in IntelliJ IDEA laufen und erst zu Release 1.0 eigenständig werden. Nach dem Durchstich wurde entschieden: GreenGemCut wird schon ab Release 0.1 als eigene IDE auf Basis der IntelliJ Platform ausgeliefert, nach dem Vorbild von Android Studio. Es gibt ein `.deb` für Linux Mint und eine `.exe` für Windows, aber keine Webanwendung ([ADR 0007](adr/0007-eigene-ide-auf-intellij-platform.md)). Die Editor-Funktionen entstehen weiter als Plugin mit Gradle, und der IDE-Bau bündelt dieses Plugin. Der Mehraufwand für Bau, Branding und Installer fällt damit früher an.

**Team:** Die Entwicklung leistet zunächst eine Person zusammen mit Claude Code als KI-Assistent; perspektivisch wächst das Team auf 2–3 Personen. Die fachliche Prüfung übernimmt der Edelsteinschleifer Alex Schmitt, der nur sehr wenig Zeit hat. Fachwissen erarbeiten wir daher weitgehend selbst, seine Einbindung beschränkt sich auf wenige, gut vorbereitete Termine (Abschnitt 3).

Geschätzter Aufwand bis MVP: **ca. 21–27 Wochen für eine Person in Vollzeit** (Details und Neubewertung in Abschnitt 7).

### 1.2 Positionierung: Open Source und Alternative zu Gem Cut Studio

GreenGemCut ist ein **Open-Source-Projekt** und soll eine freie Alternative zu kommerzieller Schliffdesign-Software wie **Gem Cut Studio** werden. Mit solchen Programmen werden Schliffe entworfen und per Lichtsimulation beurteilt. Aussagen über Funktionen oder Preise anderer Programme veröffentlichen wir nur, wenn sie aus den aktuellen Herstellerangaben belegt sind.

Ein Schleifer wechselt nur, wenn GreenGemCut das Wesentliche ebenfalls kann und darüber hinaus echte Vorteile bietet.

**Was GreenGemCut mindestens können muss:**

- Schliffe entwerfen und in 3D ansehen
- Druckbares Schliffdiagramm
- Lichtsimulation zur Beurteilung der Brillanz
- Einfache Installation ohne Vorkenntnisse
- Übernahme vorhandener Entwürfe

**Womit GreenGemCut sich abhebt:**

- Frei und quelloffen, keine Lizenzkosten
- Läuft unter Windows, macOS und Linux
- Greencode als offener, textbasierter Standard: versionierbar (z. B. mit Git), vergleichbar, einfach weiterzugeben
- Prüfungen schon beim Schreiben: Syntax, Geometrie, Materialdaten, kritischer Winkel
- Grundlage für die spätere Ansteuerung von Schleifmaschinen

**Folgerungen für den Plan:**

- Release 0.1 (MVP) beweist das Konzept und bringt schon Teile davon mit: GemCad-Import, Verhältniszahlen auf der Schleifanleitung, Kippdiagramm, Englisch und macOS (Abschnitt 2). Eine echte Alternative ist **Release 1.0** mit vollständigem Schliffdiagramm, Lichtsimulation, Import und eigenständiger Anwendung (Abschnitt 8).
- Eigenständige Entwicklung: keine Übernahme von Code, Grafiken oder Bedienoberfläche anderer Programme; Import nur über offen dokumentierte Formate.
- Das Projekt wird von Beginn an öffentlich entwickelt (README, Beitragsanleitung, öffentliche Roadmap), damit Mitentwickler und Schleifer aus der Community einsteigen können.

---

## 2. Umfang von Release 0.1

Festgelegt am 12.12.2026. Release 0.1 ist das MVP. Ursprünglich sollte es nur das Konzept beweisen. Jetzt nimmt es zusätzlich auf, was ein Schleifer für den Umstieg von Gem Cut Studio am dringendsten braucht, dazu Englisch, macOS und den Ausbau der Rohstein-Funktionen. Was hier nicht steht, kommt erst nach Release 0.1.

Greencode bleibt bis zum Release bei Version 0.1 und wird bis dahin erweitert. Erst mit dem Release gilt die Version als fest.

### 2.1 Schon gebaut

- Sprachspezifikation Greencode 0.1 mit fünf Referenzschliffen
- Editor: Färbung, Prüfungen beim Tippen, Vervollständigung, Schnelldokumentation, Strukturansicht, Vorlagen, Schliff-Assistent
- Compiler mit Prüfungen zu Syntax, Geometrie, Symmetrie und Material (kritischer Winkel); Materialdatenbank mit Varietäten und Farben
- Werkzeugfenster „Edelstein“: 3D-Ansicht, Facetten-Info, Maße, realistische Ansicht mit Lichtbrechung, Farbe und Feuer, mattierte Facetten
- Schleifanleitung zum Drucken (HTML) und als Markdown
- Kommandozeile: prüfen und exportieren (HTML, JSON, OBJ, STL, PNG, Schleifanleitung)
- Vom Rohstein zum Schliff (A6): Rohstein aus Handyfotos, Fotos vom Handy über das Heimnetz, automatische Schliffsuche
- Bild zum Schliff beim Speichern und Committen, Anmeldung bei GitHub mit Token
- Eigene IDE als `.deb` und `.exe`

### 2.2 Neu für Release 0.1

Die Pakete werden in dieser Reihenfolge umgesetzt. Größe: S = eine Aufgabe, M = zwei bis drei Aufgaben, L = mehrere Aufgaben und Fachfragen.

**Paket 1 – Deutsch und Englisch** ([ADR 0018](adr/0018-deutsch-und-englisch.md)). Es kommt zuerst, damit jede spätere Funktion gleich in beiden Sprachen entsteht.

| Funktion | Größe | Bemerkung |
|---|---|---|
| Oberfläche, Meldungen, Kommandozeile, Schleifanleitung, Scanbogen und Empfangsseite fürs Handy auf Deutsch und Englisch | L | Neues Modul `gem-texts`. Die Sprache ist wählbar, beim ersten Start gilt die Systemsprache. |
| README, Benutzeranleitung und Anleitung zum Fotografieren auf Englisch | M | Die Spezifikation bleibt bis nach F2 deutsch, weil sie sich bis dahin noch ändert. |

**Paket 2 – Greencode und Austausch**

| Funktion | Größe | Bemerkung |
|---|---|---|
| Angaben zum Entwurf: Designer, Datum, Notizen; sie stehen auch auf der Schleifanleitung | S | |
| Umrisse Tropfen und Navette | M | Dreieck und Sechseck gehen schon über `round` mit 3 bzw. 6 Rondistenfacetten. Das Herz geht nicht, weil die Kerbe den Stein konkav macht (Abschnitt 4). |
| Vorformen (`preform`): Facetten, die nur Treffpunkte liefern und später ganz weggeschliffen werden dürfen | S | GemCad-Entwürfe nutzen sie oft. |
| GemCad-Dateien (`.asc`) öffnen und in Greencode umwandeln | M | Format belegt: GemCad-Handbuch 2002, S. 21 (Abschnitt 1.2); Import gebaut in Paket 2 (Aufgaben 35/36) |

**Paket 3 – Ausgabe und Licht**

| Funktion | Größe | Bemerkung |
|---|---|---|
| Verhältniszahlen (L/W, T/W, P/W, C/W, H/W) auf der Schleifanleitung und unter dem Stein | S | |
| Schleif- und Polierfolge je Material auf der Schleifanleitung | M | Richtwerte aus der Fachliteratur, Prüfung durch Alex Schmitt |
| Animation als GIF (Drehen, Kippen) | S | |
| Kippdiagramm: Helligkeit über dem Kippwinkel mit ISO- und Kosinus-Beleuchtung, dazu Fenster und Kopfschatten | M | Teil von A4 |
| Schleifassistent: die Schleifreihenfolge Schritt für Schritt durchspielen, vor und zurück | M | Hilfe an der Maschine und Vorstufe für A5 |

**Paket 4 – Umrechnen und Bedienen**

| Funktion | Größe | Bemerkung |
|---|---|---|
| Entwurf auf ein anderes Material umrechnen, die Treffpunkte bleiben erhalten | M | |
| Auf eine andere Teilscheibe umrechnen, mit Bericht über Indizes, die nicht aufgehen | M | |
| Zählrichtung der Indizes als Einstellung der Schleifanleitung | S | Voreinstellung nach Frage F1-3 |
| Zahl im Editor mit dem Mausrad verstellen, Facettengruppe in der Ansicht ausblenden, Facette umbenennen | S | |

**Paket 5 – Rohstein.** Es baut auf der Rohstein-Erfassung auf, die nur mit künstlichen Fotos geprüft ist. Die Prüfung mit echten Steinen wird übersprungen (Entscheidung 12.12.2026).

| Funktion | Größe | Bemerkung |
|---|---|---|
| Bereiche im 3D-Modell des Rohsteins markieren: Einschluss (soll weggeschliffen werden) oder Farbzone (soll zur Kalette) | M–L | Von Hand markiert, nicht aus den Fotos erkannt; bei durchsichtigen Steinen wäre das zu unzuverlässig. |
| Farbachse angeben; die Schliffsuche legt die Tafel passend dazu | M | Fachfrage an Alex Schmitt |
| Zwei Steine aus einem Rohstein, mit einem geraden Sägeschnitt | L | |

**Paket 6 – macOS**

| Funktion | Größe | Bemerkung |
|---|---|---|
| Version für Intel und Apple Silicon, unsigniert | M | Solange kein Mac zum Testen da ist, wird sie als „ungetestet“ gekennzeichnet. |

### 2.3 Abnahme

Die Kriterien stehen in Abschnitt 9.

### 2.4 Nicht in Release 0.1

- Länge zu Breite ändern, Schnellkorrektur „Treffpunkt suchen“
- Variantenvergleich (bisher in M5) und Variantenraster
- Lichtweg-Ansicht, weitere Beleuchtungsmodelle, Trübung und Farbdichte in der realistischen Ansicht
- Einzelne Facette einer Gruppe mattieren, Export als DXF
- GemCad-Format `.gem`, Datavue, Export ins GemCad-Format
- Herz und andere konkave Schliffe, Cabochons
- Optimierung nach Wert statt nach Licht und Gewicht
- Live-Vorlagen für Standardschliffe
- Sprachspezifikation auf Englisch
- Code-Signatur, Update-Kanal
- Maschinenschnittstelle (A5)

---

## 3. Team und fachliche Einbindung

### 3.1 Rollen

| Rolle | Wer | Aufgaben |
|---|---|---|
| Projektverantwortung & Entwicklung | Projektinhaber | Entscheidungen, Prioritäten, Entwicklung, Review aller Ergebnisse, Kontakt zum Fachexperten |
| KI-Assistent | Claude Code | Code und Tests, Entwürfe für Spezifikation und Dokumentation, Fachrecherche, Vorbereitung der Unterlagen für Fachtermine |
| Fachexperte Edelsteinschliff | Alex Schmitt | Prüfung von Sprache, Referenzschliffen und Prüfregeln; Praxistest am Schleifgerät |
| Weitere Entwickler (perspektivisch 1–2) | offen | siehe 3.3 |

Ergebnisse des KI-Assistenten werden vom Projektverantwortlichen geprüft, bevor sie übernommen werden; Tests sind dafür Pflicht.

### 3.2 Fachliche Einbindung bei wenig Zeit

Grundsatz: **Wir erarbeiten das Fachwissen selbst, Alex Schmitt prüft und korrigiert.** Quellen sind Fachliteratur zum Facettenschliff, veröffentlichte Schliffdiagramme und Materialtabellen. Fragen an ihn sammeln wir laufend in `docs/fachfragen.md` und stellen sie gebündelt, statt ihn einzeln anzusprechen. Zu jedem Termin gibt es vorbereitete Unterlagen und konkrete Fragen; wo möglich läuft die Prüfung asynchron (Unterlagen schicken, Rückmeldung wenn er Zeit hat).

| Termin | Zeitpunkt | Dauer | Inhalt | Vorbereitung durch uns |
|---|---|---|---|---|
| F1 – Arbeitsweise | M1, erste Woche | ca. 1–2 h | Wie er arbeitet, welche Maschine und Teilscheibe, wie er Schliffe dokumentiert, typische Fehler | Fragenkatalog |
| F2 – Sprachentwurf | Ende M1 | ca. 1 h | Liest Syntaxentwurf und 2–3 Referenzschliffe: verständlich, eindeutig, vollständig? | Spezifikationsentwurf, Referenzskripte, Ansichten der Steine |
| F3 – Prüfregeln | Ende M3 | ca. 1 h, gern asynchron | Sind die Warnungen sinnvoll, fehlen Prüfungen, stimmen die Grenzwerte? | Liste aller Meldungen mit Beispielen |
| F4 – Praxistest | M6 | ein Schliff, nach seinem Zeitplan | Schleift einen Stein nach Greencode-Schleifanleitung und meldet Abweichungen | Gedruckte Schleifanleitung, Material abgestimmt |

Gesamtbedarf: ca. 4–5 Stunden plus ein Praxisschliff. Den Termin für F4 vereinbaren wir frühzeitig, spätestens zu Beginn von M5.

### 3.3 Wachstum auf 2–3 Personen

Die Modulgrenzen erlauben eine saubere Aufteilung. Ein sinnvoller Einstiegszeitpunkt ist ab M3, wenn die Kern-Schnittstellen stehen:

- **Person 2:** Schliff-Emulator (`gem-viewer` und Toolfenster) parallel zur IDE-Integration
- **Person 3:** Geometrie und Prüfregeln oder Referenzschliffe, Tests und Dokumentation

Als Open-Source-Projekt können Mitentwickler auch aus der Community kommen – ebenso Schleifer, die ab Release 0.1 testen und damit Alex Schmitt entlasten. Damit der Einstieg leichtfällt, werden Architekturentscheidungen (ADRs), Spezifikation, CI und eine Beitragsanleitung von Anfang an gepflegt.

---

## 4. Fachliches Grundmodell

Greencode sollte die Begriffe abbilden, mit denen Facettenschleifer heute schon arbeiten (Schliffdiagramme), statt neue zu erfinden. Das senkt die Einstiegshürde und erleichtert die spätere Maschinenanbindung, weil Facettiermaschinen mit denselben Größen arbeiten.

| Begriff | Bedeutung im Modell |
|---|---|
| Teilscheibe (Index Gear) | Rasterung der Drehposition, üblich sind 96, 120, 80, 72 oder 64 Teilungen |
| Index | Drehposition einer Facette auf der Teilscheibe |
| Winkel | Neigung der Facette gegen die Rondistebene (0° = Tafel, 90° = Rondiste) |
| Etage | Gruppe zusammengehöriger Facetten: Pavillon, Rondiste, Krone, Tafel |
| Schnittvorgabe | Wie tief geschliffen wird: bis zum Mittelpunkt, bis zum Treffpunkt mit bereits geschliffenen Facetten, oder auf feste Tiefe/Größe |
| Symmetrie | n-zählige Drehsymmetrie, optional gespiegelt; erzeugt aus einem Index alle symmetrischen Positionen |
| Reihenfolge | Schleifreihenfolge – Treffpunkte beziehen sich immer auf bereits geschliffene Facetten |

**Geometrie:** Jede Facette ist eine Ebene, die alles auf ihrer Außenseite vom Stein abträgt. Der fertige Stein ist damit der Schnitt aller Halbräume, also ein konvexes Polyeder. Das hält die Geometrie-Engine überschaubar: Rohkörper anlegen, nacheinander mit Ebenen beschneiden; bei Treffpunkt-Vorgaben wird die Ebenentiefe so bestimmt, dass die Ebene durch den gemeinsamen Punkt der referenzierten Facetten läuft.

**Materialparameter (Startumfang):**

| Parameter | Verwendung |
|---|---|
| Brechungsindex n | Kritischer Winkel = arcsin(1/n), Grundlage der Winkelprüfung |
| Dispersion | Später: Feuer/Lichtsimulation |
| Doppelbrechung | Hinweis zur Orientierung des Rohsteins |
| Härte (Mohs) | Hinweise zu Schleif- und Poliermitteln |
| Spaltbarkeit | Warnung, wenn eine Facette nahezu parallel zu einer Spaltebene liegt |
| Dichte | Gewicht in Karat aus dem berechneten Volumen |
| Empfohlene Winkelbereiche | Erfahrungswerte für Pavillon und Krone, Grundlage für Warnungen |

Beispiel: Quarz hat n ≈ 1,544 und damit einen kritischen Winkel von ≈ 40,4°. Liegt der Pavillonwinkel darunter, tritt Licht durch den Pavillon aus und der Stein wirkt in der Mitte „leer“ (Fenster) – der Compiler meldet eine Warnung.

Startdatensatz: ca. 10–12 gängige Schleifmaterialien (u. a. Quarz, Beryll, Korund, Topas, Turmalin, Granat, Spinell, Peridot, Zirkon, Diamant, Zirkonia). Die Werte stammen aus Fachliteratur und werden bei F3 stichprobenartig geprüft.

---

## 5. Greencode – Syntax

Die Sprache ist in der [Spezifikation Greencode 0.1](spec/greencode-0.1.md) festgelegt (Entwurf, fachliche Prüfung in F2). Der einfachste Referenzschliff:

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

Mit `gear 96` und `symmetry 8 mirror` wird `index 96` automatisch zu 96, 12, 24 … 84 erweitert; `index 3` würde gespiegelt zu 3, 9, 15 … 93. Der Schleifer schreibt also nur die Grundposition, der Compiler erzeugt alle Facetten und prüft, ob die Angaben zur Symmetrie passen.

**Schnittvorgaben:** `center` (bis zur Kalette bzw. Kronenspitze), `girdle` (bis zur Rondiste), `level h mm` (Stufe auf fester Höhe, für Treppenschliffe), `depth s mm` (fester Abstand), `meet A, B` (bis zum Treffpunkt der genannten Facetten), `table ratio p %`.

**Änderungen gegenüber dem ersten Entwurf** (Stand Projektstart):

- `outline round 10 mm` statt `size 10.0 mm`, damit auch Oval, Rechteck und Quadrat beschrieben werden können; dazu `girdle` für die Rondistendicke.
- Die Rondiste steht vor dem Pavillon, weil `girdle` und `center` sich auf sie beziehen.
- `center` statt `cut center`; die Tafel heißt `T table ratio 55 %`.
- Neu: `level` für Stufen und `depth` für feste Abstände (z. B. abgeschrägte Ecken).
- Treffpunkte (`meet`) haben eine feste Regel ([ADR 0005](adr/0005-geometriemodell-und-schnittvorgaben.md)); offene Fälle bei zweizähligen Steinen klären wir in F2.

Grundsätze für das Sprachdesign:

- Eine Facettengruppe pro Zeile, die Reihenfolge im Skript ist die Schleifreihenfolge.
- Alle Größen tragen Einheiten (`°`, `mm`, `%`); wo Standardwerte gelten, legt die Spezifikation sie fest (z. B. Rondiste 2 % der Breite).
- Schlüsselwörter auf Englisch, damit Greencode international als Austauschformat taugt (entschieden, siehe Abschnitt 12).
- Die Sprache ist versioniert (`greencode 0.1`), damit ältere Skripte eindeutig interpretierbar bleiben.

---

## 6. Architektur

### 6.1 Datenfluss

```text
 Greencode-Datei (.grcode)
       │
       ▼
 Lexer / Parser ──► AST (mit Quellpositionen)
                         │
                         ▼
             Semantik: Namensauflösung, Symmetrie-Expansion, Reihenfolge
                         │
 Materialdatenbank ──►   ▼
             Schliffmodell + Plausibilitätsprüfungen
                         │
                         ▼
             Geometrie-Engine (konvexes Polyeder, Maße, Winkel)
                         │
      ┌──────────────────┼──────────────────┬──────────────────┬───────────────────┐
      ▼                  ▼                  ▼                  ▼                   ▼
 Diagnosen im      3D-Emulator         Export             Schleifanleitung    (später)
 Editor            (eigener Renderer)  OBJ / STL / JSON   (Facettentabelle)   Maschinenschnittstelle
```

### 6.2 Module

Gradle-Multimodulprojekt. Grundregel: **Nur das Plugin-Modul hängt von der IntelliJ-Plattform ab.**

| Modul | Inhalt | Hängt ab von |
|---|---|---|
| `greencode-lang` | Lexer, Parser, AST mit Quellpositionen, Diagnose-Modell | – |
| `gem-geometry` | Vektoren, Ebenen, konvexes Polyeder, Ebenenschnitt, Treffpunkt-Berechnung, Messungen (Winkel, Maße, Volumen) | – |
| `gem-materials` | Materialschema, mitgelieferte Daten (JSON), Laden projekteigener Materialien | – |
| `greencode-compiler` | Namensauflösung, Symmetrie-Expansion, Schliffmodell, alle Plausibilitätsprüfungen, Schleifanleitung | lang, geometry, materials |
| `greencode-cli` | `greencode check <datei>`, `greencode build <datei> --export html\|json\|obj\|stl\|png\|anleitung`; für Rohsteine `scanbogen`, `scan`, `optimize` | compiler, gem-viewer, gem-scan, gem-optimizer |
| `gem-viewer` | 3D-Ansicht mit Java2D: Kamera, Projektion, Schattierung, Swing-Komponente, Bilder für Exporte ([ADR 0008](adr/0008-3d-ansicht-mit-eigenem-renderer.md)) | compiler |
| `gem-optics` | Lichtsimulation: Raytracer für konvexe Steine, Kennzahlen der Lichtleistung ([ADR 0010](adr/0010-automatische-schliffsuche.md)) | geometry |
| `gem-rough` | Rohstein als Zellmodell mit konvexer Hülle, STL-Import, Dateiformat `.rough.json` | geometry, materials |
| `gem-scan` | Rohstein aus Handyfotos: Scanbogen, Kalibrierung mit BoofCV, Umrisse, Visual Hull, Dop-Achse und Kittgrenze ([ADR 0009](adr/0009-rohstein-aus-fotos.md)) | gem-rough, BoofCV |
| `gem-optimizer` | Automatische Schliffsuche: Schliff-Familien, Einpassen per linearem Programm, Auswahl „Licht vor Gewicht“, Greencode erzeugen ([ADR 0010](adr/0010-automatische-schliffsuche.md)) | compiler, gem-rough, gem-optics |
| `intellij-plugin` | Dateityp, Highlighting, PSI, Fehleranzeige, Vervollständigung, Doku, Vorlagen, Projekt-Assistent, Emulator-Toolfenster, Menü „Rohstein“ (Scanbogen, Rohstein aus Fotos, Schliff vorschlagen) | compiler, gem-viewer, gem-scan, gem-optimizer |
| `emulator-web` | Viewer für den HTML-Export, eigener Canvas-Renderer ([ADR 0006](adr/0006-viewer-im-browser.md), [ADR 0012](adr/0012-html-export-ohne-fremdabrufe.md)) | – |
| `ide/` (kein Gradle-Modul) | Produktdefinition der GreenGemCut-IDE, Bau-Skripte für `.deb` und `.exe` ([ADR 0007](adr/0007-eigene-ide-auf-intellij-platform.md)) | intellij-plugin, Quellen der IntelliJ Platform |

### 6.3 Technische Entscheidungen (Empfehlung)

| Thema | Empfehlung | Begründung |
|---|---|---|
| Sprache & Build | Kotlin, Gradle (Kotlin DSL), IntelliJ Platform Gradle Plugin 2.x | Standardweg für IntelliJ-Plugins; Kotlin passt zum Ökosystem |
| Zielplattform | IntelliJ IDEA 2026.3.1 (Build 263), Kotlin 2.4.21, Java-21-Bytecode ([ADR 0004](adr/0004-zielplattform-und-toolchain.md)) | Stabile Basis; Version fixieren schützt vor API-Brüchen |
| Parser | Handgeschriebener Parser in `greencode-lang` als Referenz; im Plugin PSI über Grammar-Kit, tiefere Prüfungen über den Compiler (`ExternalAnnotator`) | IntelliJ braucht eigene PSI-Bäume für Editorfunktionen, der Compiler muss ohne IntelliJ laufen. Greencode ist klein und zeilenorientiert, die doppelte Grammatik ist daher günstig; ein gemeinsamer Testkorpus stellt sicher, dass beide dieselbe Sprache akzeptieren. Alternative: eine ANTLR-Grammatik für beides (eine Quelle, aber schwächere Fehlertoleranz im Editor). |
| 3D-Darstellung | In der IDE eigener Renderer mit Java2D ([ADR 0008](adr/0008-3d-ansicht-mit-eigenem-renderer.md)); für den HTML-Export ein eigener Canvas-Renderer ohne Fremdbibliothek ([ADR 0012](adr/0012-html-export-ohne-fremdabrufe.md)) | Ein Stein ist ein konvexes Polyeder, die Facetten von hinten nach vorn zu zeichnen ist exakt. Das Werkzeugfenster verhält sich wie der Rest der IDE und braucht weder Browser-Baustein noch Grafikkarte. Die Lichtsimulation nach dem MVP braucht eine eigene Lösung (z. B. Raytracer im Hintergrund). |
| Numerik | `double` mit zentralem Toleranzkonzept | Exakte Arithmetik ist für Facettengeometrie unnötig; entscheidend ist, dass Grenzfälle (Treffpunkt knapp verfehlt) als Diagnose gemeldet statt still falsch berechnet werden |
| Materialdaten | JSON-Dateien mit Schema, im Plugin mitgeliefert, pro Projekt ergänzbar | Einfach zu pflegen und zu versionieren, keine Datenbank-Infrastruktur nötig |
| Texte und Meldungen | Über Message-Bundles von Anfang an übersetzbar | Ermöglicht Deutsch und Englisch ohne Umbau (Sprachwahl siehe Abschnitt 12) |

### 6.4 Aufbau eines Schliffprojekts (Entwurf)

```text
MeinSchliffprojekt/
├── greengemcut.toml        # Projekteinstellungen: Standard-Teilscheibe, Einheiten, Toleranzen
├── cuts/
│   ├── rundschliff.grcode
│   └── oval-variante.grcode
├── materials/              # optionale eigene Materialien
│   └── turmalin-rot.json
└── out/                    # Exporte (OBJ/STL/JSON, Schleifanleitungen, später Maschinendaten)
```

---

## 7. Meilensteine

Die Meilensteine ordnen die Phasen 1–5 des Antrags risikoorientiert neu: Spezifikation und Geometrie kommen vor dem Editor-Komfort.

**Zur Schätzung:** Der Aufwand gilt für eine Person in Vollzeit. Wie stark die Unterstützung durch den KI-Assistenten und die tatsächlich verfügbare Zeit den Zeitplan verändern, bewerten wir nach M2 anhand des echten Fortschritts neu. Kommt eine zweite Person ab M3 dazu, können M4 und M5 parallel laufen (MVP dann ca. 15–19 Wochen).

| # | Meilenstein | Antrag | Fachtermin | Aufwand |
|---|---|---|---|---|
| M0 | Projektgrundlage | – | – | 1 Woche |
| M1 | Konzeption & Spezifikation | Phase 1 | F1, F2 | 2–3 Wochen |
| M2 | Durchstich (Skript bis 3D) | Teile von 3 + 4 | – | 3–4 Wochen |
| M3 | Compiler & Validierung | Phase 3 | F3 | 4–5 Wochen |
| M4 | IDE-Integration | Phase 2 | – | 4–5 Wochen |
| M5 | Schliff-Emulator | Phase 4 | F4 terminieren | 4–5 Wochen |
| M6 | Erprobung & Release 0.1 | Phase 5 | F4 | 3–4 Wochen |
| | **Summe MVP** | | | **21–27 Wochen** |

### M0 – Projektgrundlage (1 Woche)

- Gradle-Multimodulprojekt mit den Modulen aus 6.2 (zunächst leer)
- CI mit GitHub Actions: Build und Tests bei jedem Push
- Codestil (ktlint oder detekt), Branch- und Review-Regeln, Issue-Board mit den Meilensteinen
- Open-Source-Grundlagen: README mit Projektziel, Beitragsanleitung (`CONTRIBUTING.md`), Verhaltenskodex, Issue-Vorlagen, öffentliche Roadmap als GitHub-Milestones
- **Abnahme:** `./gradlew build` läuft in CI grün; ein leeres Plugin startet in der Sandbox-IDE (`./gradlew runIde`).
- **Stand 10.12.2026:** abgeschlossen. Offen: GitHub-Milestones im Repository anlegen.

### M1 – Konzeption & Spezifikation (2–3 Wochen)

- Fachrecherche: Schliffdiagramm-Konventionen, Facettiermaschinen und Teilscheiben, Materialdaten
- F1 mit Alex Schmitt: Arbeitsweise, Maschine, Dokumentation, typische Fehler
- Sprachspezifikation Greencode 0.1 in `docs/spec/`: Syntax, Semantik der Schnittvorgaben, Symmetrie, Reihenfolge, Einheiten
- Fünf Referenzschliffe von Hand in Greencode, aus klassischen bzw. frei verfügbaren Schliffen: z. B. einfacher Rundschliff, Rundbrillant, Treppenschliff (Smaragdschliff), Oval, Kissen
- Materialschema und Startdatensatz
- Architekturentscheidungen als kurze Entscheidungsprotokolle (ADRs) in `docs/adr/`
- F2 mit Alex Schmitt: Prüfung von Spezifikationsentwurf und Referenzskripten
- **Abnahme:** Alex Schmitt bestätigt nach F2, dass die Referenzskripte verständlich sind und den Schliff eindeutig beschreiben.
- **Stand 10.12.2026:** umgesetzt bis auf F1 und F2. Es gibt die [Spezifikation](spec/greencode-0.1.md), fünf [Referenzschliffe](spec/referenzschliffe/), den Materialstartdatensatz (14 Materialien), [ADR 0005](adr/0005-geometriemodell-und-schnittvorgaben.md) und [ADR 0006](adr/0006-viewer-im-browser.md) sowie den [Fragenkatalog](fachfragen.md) für F1/F2. Die Winkel der Referenzschliffe sind plausibel gewählt, aber noch nicht von Alex geprüft.

### M2 – Durchstich (3–4 Wochen)

- Parser für eine Teilmenge: `stone`, `material`, `gear`, `symmetry`, Facetten mit `angle`, `index`, `cut center` / `meet` / fester Tiefe
- Geometrie-Engine: Rohkörper, Ebenenschnitt, Treffpunkt-Berechnung, Grundmaße
- CLI: `greencode build rundschliff.grcode --export obj`
- Minimaler three.js-Viewer, zunächst eigenständig im Browser
- **Abnahme:** Der einfache Rundschliff läuft vom Skript bis zur 3D-Ansicht; Facettenzahl und Hauptmaße stimmen mit einer Handrechnung überein.
- **Danach:** Zeitplan anhand des tatsächlichen Fortschritts neu schätzen.
- **Stand 10.12.2026:** abgeschlossen und über den geplanten Umfang hinaus. Parser mit Fehlererholung, Geometrie-Engine mit allen Schnittvorgaben (`center`, `girdle`, `level`, `depth`, `meet`, `table ratio`), Compiler mit rund 60 Meldungen, CLI (`check`, `build` mit HTML, JSON, OBJ, STL) und eigenständiger 3D-Viewer. Alle fünf Referenzschliffe kompilieren ohne Meldungen; der einfache Rundschliff stimmt bis auf Rundungsfehler mit der Handrechnung überein (Spezifikation, Abschnitt 11). 90 automatische Tests.

### M3 – Compiler & Validierung (4–5 Wochen)

- Vollständiger Parser für Greencode 0.1 mit Fehlertoleranz und genauen Positionsangaben
- Semantik: Auflösung der Treffpunkt-Referenzen, Symmetrie-Expansion, Prüfung der Reihenfolge
- Plausibilitätsprüfungen:
  - Wertebereiche: Winkel 0–90°, Index innerhalb der Teilscheibe, Symmetrie teilt die Teilscheibe
  - Symmetriefehler: Indexangaben passen nicht zur gewählten Symmetrie
  - Treffpunkt nicht erreichbar oder nicht eindeutig
  - Facette wird durch spätere Facetten vollständig abgetragen
  - Facette ohne Wirkung (trägt nichts ab)
  - Pavillonwinkel unter dem kritischen Winkel des Materials
  - Facette nahezu parallel zu einer Spaltebene
  - Proportionen außerhalb üblicher Bereiche (z. B. Tafelgröße, Kronenhöhe, Pavillontiefe)
- Materialdatenbank angebunden, projekteigene Materialien ladbar
- Jede Meldung hat einen Code (z. B. `GC-E012`), einen verständlichen Text, die Position im Skript und wenn möglich einen Behebungshinweis
- F3 mit Alex Schmitt: Prüfregeln und Grenzwerte
- **Abnahme:** Alle Referenzschliffe kompilieren ohne Fehler; für jede Meldung existiert mindestens ein Testfall, der sie auslöst, und einer, der sie nicht auslöst.
- **Stand 11.12.2026:**
  - **Umgesetzt:** Die erste Materialprüfung ist da: GC-W020, Pavillonwinkel unter dem kritischen Winkel. Ein Stein ohne Facettenzeilen führt nicht mehr zum Absturz, sondern meldet GC-W012.

### M4 – IDE-Integration (4–5 Wochen)

- Dateityp `.grcode` mit Symbol, Lexer, Syntaxhervorhebung, einstellbares Farbschema
- PSI-Parser, Strukturansicht (Etagen und Facetten), Klammer- und Kommentarunterstützung
- Fehler und Warnungen des Compilers direkt im Editor
- Autovervollständigung: Befehle, Facettennamen bei `meet`, Materialien
- Schnelldokumentation (Strg+Q) für Befehle und Materialien
- Datei- und Live-Vorlagen für Standardschliffe
- Projekt-Assistent „Neues Schliffprojekt“
- **Abnahme:** Ein Referenzschliff lässt sich im Editor neu schreiben; Fehler erscheinen beim Tippen an der richtigen Stelle.
- **Stand 11.12.2026:** zum größten Teil umgesetzt ([ADR 0013](adr/0013-editor-mit-kern-parser.md)).
  - **Editor:** Syntaxfarben mit eigener Seite im Farbschema; Facettennamen, ihre Verwendung bei `meet` und das Material sind eigens gefärbt.
  - **Prüfungen:** Fehler und Warnungen des Compilers erscheinen beim Tippen mit Meldungscode.
  - **Vervollständigung:** passende Schlüsselwörter, Materialien nach `material`, Facettennamen nach `meet`.
  - **Navigation:** Strukturansicht (Stein, Angaben, Ebenen, Facetten); Strg+Klick auf einen Facettennamen bei `meet` springt zu seiner Zeile.
  - **Hilfe:** Schnelldokumentation (Strg+Q) für Schlüsselwörter, Materialien und Facetten.
  - **Bearbeiten:** Zeilenkommentare (Strg+/), Klammerpaare und Faltung der Blöcke.
  - **Vorlagen:** *Datei › Neu › Greencode-Schliff* mit den Vorlagen „Rundschliff“ und „Leerer Stein“.
  - **Schliff-Assistent:** Er startet in einem neuen Projekt von selbst und lässt sich über *Datei › Schliff-Assistent …* und das Werkzeugfenster links neu starten. Er fragt Rohstein (Maße, Gewicht oder Modell aus Fotos), Material, Einschlüsse und Wunschschliff ab, prüft den Rohstein und legt das Grundgerüst an ([ADR 0014](adr/0014-schliff-assistent.md)).
  - **Offen:** Umbenennen von Facetten (Paket 4 in Abschnitt 2.2). Live-Vorlagen für Standardschliffe kommen erst nach Release 0.1.

### M5 – Schliff-Emulator (4–5 Wochen)

- Toolfenster „Edelstein“ mit eigenem Java2D-Renderer ([ADR 0008](adr/0008-3d-ansicht-mit-eigenem-renderer.md))
- Drehen, Zoomen, Standardansichten (Krone, Pavillon, Seite)
- Facette anklicken → Name, Winkel, Index, Fläche; Sprung zur Zeile im Skript und umgekehrt
- Bemaßung: Länge, Breite, Höhe, Kronenhöhe, Pavillontiefe, Tafelgröße, Verhältnisse, Volumen und Gewicht in Karat
- Live-Aktualisierung nach Änderungen am Skript
- Variantenvergleich: zwei Skripte oder Parametersätze nebeneinander
- Termin für den Praxistest F4 mit Alex Schmitt vereinbaren
- **Abnahme:** Eine Winkeländerung im Editor ist in weniger als einer Sekunde im 3D-Modell sichtbar.
- **Stand 10.12.2026:** vorgezogen und zum größten Teil umgesetzt. Offen ist der Termin für F4. Der Variantenvergleich kommt erst nach Release 0.1 (Abschnitt 2.4).
  - Das Werkzeugfenster „Edelstein“ folgt der gewählten `.grcode`-Datei und aktualisiert den Stein 250 ms nach dem letzten Tastendruck.
  - Es bietet Drehen, Zoomen, die vier Standardansichten, Farben, Durchsicht und Kanten.
  - Ein Klick auf eine Facette zeigt ihre Werte und springt zur Zeile im Skript. Umgekehrt hebt der Cursor auf einer Facettenzeile die Gruppe hervor.
  - Maße und Gewicht stehen unter dem Stein.
  - Solange das Skript Fehler enthält, bleibt der letzte fehlerfreie Stein blass sichtbar.
  - Derselbe Renderer erzeugt mit `greencode build --export png` ein Übersichtsbild.
  - **Stand 11.12.2026, realistische Ansicht:** Der Schalter „Realistisch“ neben den Ansichten zeigt den Stein mit Lichtbrechung, Reflexion, Farbe und Feuer, wie er geschliffen etwa aussieht ([ADR 0015](adr/0015-realistische-ansicht-und-steinfarbe.md)). Varietät (`material amethyst`) und Farbe (`color violet dark`) lassen sich im Skript und im Schliff-Assistenten angeben.

### M6 – Erprobung & Release 0.1 (3–4 Wochen)

- Vorher: die Pakete 1–6 aus Abschnitt 2.2 umsetzen
- Schleifanleitung exportieren: Facettentabelle mit Reihenfolge, Index-Positionen, Winkeln und Schnittvorgaben, druckbar (HTML/PDF). **Stand 11.12.2026:** Schleifanleitung als druckbare Seite (HTML mit Bild der vier Ansichten, A4) und Markdown, aus der IDE (Rechtsklick › *Schleifanleitung drucken …*) und der Kommandozeile (`--export anleitung` bzw. `anleitung-md`).
- Referenzschliffe gegen bekannte Werte prüfen (Maße, Winkel, Facettenzahl)
- F4 Praxistest: Alex Schmitt schleift einen Stein nach Greencode-Schleifanleitung
- Meldungstexte und Bedienung anhand der Rückmeldungen überarbeiten
- Benutzerhandbuch und Sprachreferenz
- Release 0.1 als eigenständige IDE: `.deb` (Linux Mint), `.exe` (Windows) und macOS über GitHub-Releases; Installation auf je einem frischen Linux-Mint- und Windows-System getestet, macOS ebenso, sobald ein Mac zum Testen da ist
- **Abnahme:** Kriterien aus Abschnitt 9.

---

## 8. Nach dem MVP – Ausbaustufen

| Stufe | Inhalt |
|---|---|
| A1 – Vollständiges Schliffdiagramm | Ausbau der Schleifanleitung zum Schliffdiagramm mit Ansichten von Krone, Pavillon und Seite, wie Schleifer es von Papierdiagrammen kennen. Kandidat für Release 0.2. **Release 0.1:** die Verhältniszahlen (L/W, T/W …) auf der Schleifanleitung. |
| A2 – Import bestehender Formate | Import gängiger Schliffdiagramm-Formate (z. B. GemCAD-ASC), um vorhandene Entwürfe zu übernehmen und als zusätzliche Testdaten zu nutzen. **Release 0.1:** Import von `.asc`. |
| A3 – Eigenständige IDE | Grundgerüst vorgezogen ([ADR 0007](adr/0007-eigene-ide-auf-intellij-platform.md)): eigener Bau, Branding, Installer für Linux und Windows. Hier bleibt: Update-Kanal, Code-Signatur, Version für macOS, Oberfläche auf Schleifer zuschneiden (Menüs, Startassistent). **Release 0.1:** Version für macOS, unsigniert. |
| A4 – Licht- und Materialsimulation | Raytracing mit Brechung, Totalreflexion und Dispersion; Kennzahlen wie Lichtrückgabe; Darstellung im Werkzeugfenster „Edelstein“. Wird als Stufe R3 Teil von A6. **Stand 10.12.2026:** Raytracer und Lichtrückgabe gebaut (`gem-optics`); Dispersion und Darstellung im Werkzeugfenster fehlen. **Stand 11.12.2026:** realistische Ansicht mit Feuer im Werkzeugfenster ([ADR 0015](adr/0015-realistische-ansicht-und-steinfarbe.md)). **Release 0.1:** Kippdiagramm. |
| A5 – Maschinenschnittstelle (Antrag Phase 6) | Zuerst ein maschinenneutrales Format für die Schleifsequenz (Facette, Index, Winkel, Zieltiefe bzw. Treffpunkt, Reihenfolge); danach Treiber je Steuerung, Statusrückmeldung und Fortschritt. Startet mit einer Marktübersicht verfügbarer Maschinen und Protokolle. **Ziel seit 11.12.2026:** eine eigene, vollautonome Schleifmaschine, die das in der IDE festgelegte Schleifprogramm für einen Rohstein übernimmt und den Stein ohne Eingriff schleift. Rechtliche Vorgaben ([Rechtsprüfung 5.5](rechtspruefung.md#55-autonome-schleifmaschine--anforderungen-übernommen)): <br>• Die Sicherheitsfunktionen liegen in der Maschinensteuerung, unabhängig von IDE und Programm. <br>• Die Maschine prüft jedes Programm gegen ihre festen Grenzen. <br>• Die Übertragung ist gegen Verfälschung geschützt (Prüfsumme oder Signatur, nur berechtigte Rechner). <br>• Die Maschine protokolliert Eingriffe und Software-Änderungen. <br>• Kein maschinelles Lernen in Sicherheitsfunktionen. <br>• Vor dem Bau eine Patentrecherche. <br>• Vor der ersten Inbetriebnahme CE-Konformität nach der Maschinenverordnung (EU) 2023/1230, auch bei Nutzung nur im eigenen Betrieb. |
| A6 – Vom Rohstein zum Schliff | Rohstein mit Handyfotos erfassen, Schliff mit der besten Lichtleistung automatisch suchen, in den Rohstein einpassen und als Greencode speichern. Stufen R0–R6, siehe [Konzept](konzept-rohstein-zu-schliff.md). **Stand 10.12.2026:** ganzer Ablauf in IDE und Kommandozeile gebaut, mit künstlichen Fotos geprüft ([ADR 0009](adr/0009-rohstein-aus-fotos.md), [ADR 0010](adr/0010-automatische-schliffsuche.md), [Anleitung](anleitung-rohstein-fotografieren.md)); Die Prüfung mit echten Steinen wird übersprungen (Entscheidung 12.12.2026). **Release 0.1:** wird mit ausgeliefert, erweitert um Paket 5 (Abschnitt 2.2). |

**Release 1.0 – „echte Alternative“:** Release 1.0 ist erreicht, wenn ein Schleifer GreenGemCut im Alltag statt Gem Cut Studio nutzen kann. Dafür sind nach dem MVP A1 bis A4 nötig, empfohlen in der Reihenfolge A1 → A3 → A4 → A2: Das Schliffdiagramm ist klein und sofort nützlich, die eigenständige Anwendung senkt die Einstiegshürde, die Lichtsimulation ist der größte Brocken. A5 folgt nach Release 1.0. A6 kommt schon mit Release 0.1, ebenso Teile von A1, A2, A3 und A4 (Abschnitt 2). Den Aufwand für A1–A4 schätzen wir nach Release 0.1 auf Basis der dann bekannten Geschwindigkeit.

---

## 9. Abnahmekriterien Release 0.1

Kriterien 1–6 sind aus Abschnitt 9 des Antrags abgeleitet, 7–11 kamen mit dem Umfang von Release 0.1 dazu (Abschnitt 2):

1. Ein Schliffprojekt lässt sich anlegen; `.grcode`-Dateien werden mit Hervorhebung, Vervollständigung und Dokumentation bearbeitet.
2. Syntax- und Plausibilitätsfehler erscheinen an der richtigen Stelle im Skript.
3. Die fünf Referenzschliffe kompilieren und werden korrekt in 3D dargestellt (Maßabweichung zu den Referenzwerten unterhalb einer in M1 festgelegten Toleranz).
4. Die Prüfung auf den kritischen Winkel funktioniert für alle Materialien der Datenbank.
5. Facetten, Maße und Winkel lassen sich im Emulator abfragen.
6. Alex Schmitt hat mindestens einen Stein nach Greencode-Schleifanleitung real geschliffen und bestätigt, dass die Anleitung den Schliff eindeutig und reproduzierbar beschreibt.
7. Alle Funktionen der Pakete 1–6 aus Abschnitt 2.2 sind umgesetzt, haben Tests und stehen in der Benutzeranleitung.
8. Oberfläche, Meldungen, Kommandozeile und Schleifanleitung gibt es vollständig auf Deutsch und Englisch; die Tests prüfen, dass beide Sprachdateien dieselben Texte enthalten.
9. Oberfläche und Doku weisen darauf hin, dass die Rohstein-Funktionen nicht mit echten Steinen geprüft sind und Maße und Lage am Dop vor dem Schleifen nachgemessen werden müssen.
10. Die Installer sind auf frischen Systemen getestet: Linux Mint und Windows; macOS, sobald ein Mac zum Testen da ist, sonst steht die macOS-Version als „ungetestet“ im Release.
11. Die Rechts- und Sicherheitsprüfung ist für die neuen Teile wiederholt, vor allem für den GemCad-Import.

---

## 10. Qualitätssicherung

| Bereich | Vorgehen |
|---|---|
| Parser | Golden-File-Tests: Skript → erwarteter AST bzw. erwartete Meldungen; gemeinsamer Korpus für Kern- und PSI-Parser |
| Geometrie | Invarianten bei jedem Test: Eulersche Polyederformel (E − K + F = 2), Volumen > 0, alle Ecken liegen in allen Halbräumen, Ergebnis ist symmetrisch wie angegeben; dazu Referenzwerte bekannter Schliffe |
| Compiler | Je Meldung ein auslösender und ein nicht auslösender Testfall |
| Plugin | IntelliJ-Testframework für Parsing, Hervorhebung und Vervollständigung; Plugin Verifier gegen die Ziel-IDE-Versionen in CI |
| KI-erstellter Code | Review durch den Projektverantwortlichen vor Übernahme; keine Änderung ohne Tests |
| Fachlich | Prüfung durch Alex Schmitt in F2–F4 |

---

## 11. Risiken

| Risiko | Folge | Gegenmaßnahme |
|---|---|---|
| Fachexperte hat kaum Zeit | Fachliche Prüfung verzögert sich oder fällt aus | Fachwissen selbst erarbeiten; Termine bündeln und vorbereiten; asynchrone Prüfung; Praxistest früh terminieren (Abschnitt 3.2) |
| Sprache spiegelt nur die Arbeitsweise eines Schleifers | Geringe Akzeptanz bei anderen Schleifern | An veröffentlichten Schliffdiagramm-Konventionen orientieren; nach Release 0.1 Rückmeldung aus der Schleifer-Community einholen |
| Ein-Personen-Team | Engpass, Wissen an einer Stelle | ADRs, Spezifikation und CI von Anfang an; Einstieg weiterer Personen ab M3 vorbereitet; Beiträge aus der Community durch öffentliche Entwicklung (Abschnitt 3.3) |
| Funktionsumfang reicht nicht für einen Umstieg von Gem Cut Studio | Geringe Nutzung | Klares Release-1.0-Ziel (Abschnitt 8); Funktionsvergleich pflegen; früh Rückmeldung von Umsteigern einholen |
| Rechtliche Konflikte mit kommerziellen Anbietern | Unterlassungsforderungen, Imageschaden | Eigenständige Entwicklung ohne Übernahme von Code, Grafiken oder Oberflächen; kein Reverse Engineering; fremde Produktnamen nur zur sachlichen Beschreibung |
| Geometrische Sonderfälle (Treffpunkt nicht eindeutig, numerische Grenzfälle) | Falsche Modelle | Toleranzkonzept, Invarianten-Tests, klare Meldung statt stiller Fehlberechnung |
| Komplexität und API-Änderungen der IntelliJ-Plattform | Mehraufwand | Kern unabhängig von IntelliJ, Plattformversion fixieren, Plugin Verifier in CI |
| Einfache Schattierung reicht für die Lichtsimulation nicht | Mehraufwand nach dem MVP | Lichtsimulation als eigener Baustein planen (z. B. Raytracer in Kotlin, der im Hintergrund ein Bild berechnet); siehe [ADR 0008](adr/0008-3d-ansicht-mit-eigenem-renderer.md) |
| Aufwand der eigenen IDE unterschätzt (Bau dauert Stunden und braucht ca. 60 GB, jede Plattform-Version muss nachgezogen werden) | Verzögerung des MVP | Bau vollständig über Skripte (`ide/scripts`), Plattformversion fixiert, Plugin-Entwicklung weiter ohne IDE-Bau (`runIde`), Update je Plattform-Release fest einplanen |
| Unsignierte Installer | Warnungen unter Windows (SmartScreen), Misstrauen bei Nutzern | Hinweis in der Installationsanleitung; Code-Signing-Zertifikat vor Release 1.0 klären |
| Rohstein-Erfassung per Handyfoto zu ungenau (durchsichtige Steine, Mulden im Rohstein, überstehender Kitt) | Vorgeschlagener Schliff passt nicht in den echten Stein | Mit künstlichen Fotos auf 0,05 mm geprüft; die Prüfung mit echten Steinen wird übersprungen (12.12.2026), deshalb Hinweis in Oberfläche und Doku, am Stein nachzumessen; Sicherheitsabstand; Kontrollbilder mit dem Modell über den Fotos; Dop-Durchmesser als Maßstabsprobe; Ausweg: STL eines 3D-Scanners importieren |
| Lizenzkonflikte mit Bibliotheken der IntelliJ Platform oder neuen Abhängigkeiten | Weitergabe der IDE rechtlich angreifbar | Software unter Apache 2.0 wie die Plattform ([ADR 0011](adr/0011-apache-lizenz.md)); NOTICE pflegen; neue Abhängigkeiten vor der Aufnahme auf ihre Lizenz prüfen |

---

## 12. Entscheidungen

### Getroffen (seit 10.12.2026)

| Thema | Entscheidung |
|---|---|
| Projektname | GreenGemCut |
| Projektform | Open Source |
| Lizenzen | Software unter Apache 2.0 ([ADR 0011](adr/0011-apache-lizenz.md)); Sprachspezifikation Greencode getrennt unter CC BY 4.0 |
| Positionierung | Freie Alternative zu kommerzieller Schliffdesign-Software wie Gem Cut Studio |
| Dateiendung der Greencode-Skripte | `.grcode` |
| Schlüsselwörter | Englisch |
| Team | Eine Person mit KI-Assistent, perspektivisch 2–3 Personen |
| Fachexperte | Alex Schmitt (Edelsteinschleifer), zeitlich stark begrenzt; Nennung im öffentlichen Plan ist abgestimmt |
| Zielplattform | IntelliJ IDEA 2026.3.1 (Build 263), Kotlin 2.4.21 – siehe [ADR 0004](adr/0004-zielplattform-und-toolchain.md) |
| Sprache im Code | Englisch (Bezeichner, Kommentare) |
| Sprache für Anwender (12.12.2026) | Deutsch und Englisch ab Release 0.1; Englisch steht in der Grunddatei, Deutsch in der Zusatzdatei – siehe [ADR 0018](adr/0018-deutsch-und-englisch.md) |
| Umfang von Release 0.1 (12.12.2026) | Pakete 1–6 aus Abschnitt 2.2; alles Weitere nach Release 0.1 (Abschnitt 2.4) |
| Greencode-Version (12.12.2026) | Bleibt bis zum Release bei 0.1 und wird bis dahin erweitert; mit dem Release gilt sie als fest |
| Rohstein-Optimierung (A6) in Release 0.1 (12.12.2026) | Ja, erweitert um Paket 5, ohne vorherige Prüfung mit echten Steinen; der Hinweis, am Stein nachzumessen, bleibt |
| Geometriemodell und Schnittvorgaben | Konvexes Polyeder, feste Regeln für `center`, `girdle`, `level`, `depth`, `meet`, `table ratio` – siehe [ADR 0005](adr/0005-geometriemodell-und-schnittvorgaben.md); fachliche Bestätigung in F2 |
| 3D-Viewer für den Export | Eigenständige HTML-Datei, die nichts aus dem Internet lädt – siehe [ADR 0006](adr/0006-viewer-im-browser.md) und [ADR 0012](adr/0012-html-export-ohne-fremdabrufe.md) |
| 3D-Ansicht in der IDE | Eigener Java2D-Renderer im Werkzeugfenster „Edelstein“, kein Browser-Baustein – siehe [ADR 0008](adr/0008-3d-ansicht-mit-eigenem-renderer.md) |
| Ziel der automatischen Schliffsuche | Lichtleistung vor Gewicht: Von den optisch besten Schliffen wird der schwerste vorgeschlagen – siehe [Konzept](konzept-rohstein-zu-schliff.md) |
| Erfassung des Rohsteins | Fotos mit dem Handy auf einem gedruckten Scanbogen; 3D-Modell aus den Umrissen – siehe [Konzept](konzept-rohstein-zu-schliff.md) |
| Bildauswertung für den Rohstein | BoofCV (reines Java, Apache 2.0), Markierungen ArUco 36h12, Visual Hull; ohne Machbarkeitstest gleich eingebaut – siehe [ADR 0009](adr/0009-rohstein-aus-fotos.md) |
| Schliffsuche | Eigener Raytracer, fünf Schliff-Familien, Einpassen per linearem Programm, Auswahl innerhalb einer Licht-Toleranz nach Gewicht – siehe [ADR 0010](adr/0010-automatische-schliffsuche.md) |
| Auslieferung | Eigene IDE auf Basis der IntelliJ Platform, keine Webanwendung; `.deb` für Linux Mint, `.exe` für Windows, ab Release 0.1 auch macOS – siehe [ADR 0007](adr/0007-eigene-ide-auf-intellij-platform.md) |

### Noch offen

| Frage | Vorschlag | Bis |
|---|---|---|
| Zeitplan in Kalenderwochen | Nach Paket 1 und F2 schätzen: Die Technik ist schneller fertig als geplant, der Engpass sind die Termine mit Alex Schmitt | nach Paket 1 und F2 |
| Treffpunkte bei zweizähligen Steinen (Oval, Rechteck) | Treffpunkte an einzelnen Facetten (z. B. „P1 bei Index 12“) ermöglichen, falls F2 das bestätigt | F2 |
| GemCad-Format `.asc` | erledigt 2026-12-12: öffentlich beschrieben im GemCad-Handbuch 2002, S. 21 (Abschnitt 1.2); Import gebaut in Paket 2 (Aufgaben 35/36) | – |
| macOS testen | Einen Mac zum Testen finden; bis dahin erscheint die macOS-Version als „ungetestet“ | vor Release 0.1 |

---

## 13. Nächste Schritte

1. Termin F1 mit Alex Schmitt vereinbaren und den [Fragenkatalog](fachfragen.md) durchgehen.
2. F2: Spezifikation und Referenzschliffe (mit 3D-Ansichten) mit Alex prüfen; Antworten in die Spezifikation einarbeiten.
3. Ersten vollständigen Bau der GreenGemCut-IDE abschließen und `.deb` und `.exe` auf Linux Mint und Windows testen ([`ide/README.md`](../ide/README.md)).
4. Paket 1 aus Abschnitt 2.2 umsetzen (Deutsch und Englisch), danach die Pakete 2–6 in ihrer Reihenfolge.
5. Nach Paket 1 den Zeitplan in Kalenderwochen schätzen.
6. GitHub-Milestones M0–M6 im Repository anlegen.
7. Funktionsvergleich mit Gem Cut Studio in `docs/funktionsvergleich.md` anlegen – aus Herstellerangaben (Benutzerhandbuch v1.1.0) und, falls verfügbar, einer Testversion – als Grundlage für das Release-1.0-Ziel.
