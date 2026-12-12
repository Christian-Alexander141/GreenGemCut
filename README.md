# GreenGemCut

**Open-Source-Entwicklungsumgebung für den Edelsteinschliff.**

> *English:* GreenGemCut is an open-source development environment for gemstone faceting. Cuts are written in **Greencode**, a text-based language for facets, angles and index positions. GreenGemCut checks a design for geometric and material problems and shows the resulting stone in 3D. The project is in early development. Read in English: [README.en.md](README.en.md)

GreenGemCut macht den Edelsteinschliff digital beschreibbar, prüfbar und reproduzierbar. Ein Schliff wird in **Greencode** geschrieben – einer Beschreibungssprache für Facetten, Winkel und Teilscheiben-Positionen. GreenGemCut prüft das Skript auf geometrische und materialabhängige Probleme, etwa Pavillonwinkel unter dem kritischen Winkel des Materials, und zeigt den entstehenden Stein in 3D.

GreenGemCut ist eine eigenständige Anwendung auf Basis der IntelliJ Platform. Sie wird unter Linux (`.deb`, z. B. für Linux Mint) und Windows (`.exe`) installiert. Das Projekt versteht sich als freie, plattformübergreifende Alternative zu kommerzieller Schliffdesign-Software.

![GreenGemCut: Greencode-Skript im Editor, daneben der Stein in der realistischen Ansicht](docs/bilder/greengemcut-ide.png)

## Was GreenGemCut kann

- **Greencode:** Schliffe als kurze Textdatei beschreiben – Facetten, Winkel, Teilscheiben-Positionen, Schnittvorgaben, Material, Farbe. [Spezifikation Greencode 0.1](docs/spec/greencode-0.1.md) mit fünf Referenzschliffen.
- **Prüfen:** Syntax, Winkel, Indizes, Treffpunkte, Material und kritischer Winkel – mit Klartext-Meldungen (`GC-…`) und Zeilennummer, direkt im Editor.
- **3D-Ansicht im Werkzeugfenster „Edelstein“:** Facettenzeichnung oder **realistisch** mit Lichtbrechung, Farbe und Feuer; mattierte Facetten (`frosted`) werden nicht poliert und sehen matt aus.
- **Schleifanleitung:** Rechtsklick auf die `.grcode`-Datei › *Schleifanleitung drucken …* (oder `greencode build mein-stein.grcode --export anleitung`) erzeugt eine druckbare Seite (A4, Strg+P) mit Bild der vier Ansichten und der Tabelle in Schleifreihenfolge – Winkel, Index, Schnittvorgabe pro Facette.
- **Vom Rohstein zum Schliff:** aus 20–40 Handyfotos berechnet GreenGemCut ein 3D-Modell des Rohsteins und schlägt passende Schliffe vor (Menü *Tools › Rohstein* oder Kommandozeile). **Noch nicht mit echten Steinen geprüft** – Maße und Lage am Dop immer selbst nachmessen. [Anleitung zum Fotografieren](docs/anleitung-rohstein-fotografieren.md), [Konzept](docs/konzept-rohstein-zu-schliff.md).
- **GemCad-Entwürfe übernehmen:** Schliffe aus der Software GemCad (`.asc`) nach Greencode umwandeln – in der IDE (*Datei › GemCad-Entwurf (.asc) übernehmen …* oder Rechtsklick auf die `.asc`-Datei) oder mit `greencode import entwurf.asc`. [Abschnitt in der Benutzeranleitung](docs/benutzeranleitung.md#8-gemcad-entwürfe-übernehmen)
- **Editor:** Einfärbung, Fehler beim Tippen, Vervollständigung (Strg+Leertaste), Schnelldokumentation (Strg+Q), Sprung zur Facette (Strg+Klick), Strukturansicht, **Schliff-Assistent** für das Grundgerüst.

Ziele, Meilensteine und Entscheidungen stehen im [Projektplan](docs/projektplan.md).

## So sieht Greencode aus

Der [einfache Rundschliff](docs/spec/referenzschliffe/01-einfacher-rundschliff.grcode) (Referenzschliff 1 der Spezifikation):

```text
greencode 0.1

stone "Einfacher Rundschliff" {
    material  quartz
    gear      96
    symmetry  8 mirror
    outline   round 10 mm
    girdle    0.2 mm

    pavilion {
        G1  angle 90.0  index 96  girdle      // Rondiste: Achteck
        P1  angle 43.0  index 96  center      // Pavillon-Hauptfacetten bis zur Spitze (Kalette)
    }

    crown {
        C1  angle 37.0  index 96  girdle      // Kronen-Hauptfacetten bis zur Rondiste
        T   table ratio 55 %                  // Tafel: 55 % der Steinbreite
    }
}
```

Jede Zeile in `pavilion` und `crown` ist eine Facettengruppe in Schleifreihenfolge: Name, Winkel, Index auf der Teilscheibe und wie tief geschliffen wird. Die Symmetrie `8 mirror` erzeugt aus einem Index alle symmetrischen Positionen. Weitere Beispiele: [Rundbrillant, Treppenschliff, Oval, Kissen](docs/spec/referenzschliffe/).

## Stand

Frühe Entwicklung. Als Nächstes prüft Alex Schmitt die Spezifikation und die Referenzschliffe (F1/F2). Der Umfang von Release 0.1 steht im [Projektplan](docs/projektplan.md), Abschnitt 2.

## Dokumentation

- [Benutzeranleitung](docs/benutzeranleitung.md) – GreenGemCut bedienen, ohne zu programmieren
- [Softwaredokumentation](docs/softwaredoku.md) – Aufbau des Projekts für Entwickler
- [Spezifikation Greencode 0.1](docs/spec/greencode-0.1.md) – die Sprache im Detail, Referenzschliffe, alle Meldungen
- [Projektplan](docs/projektplan.md) – Ziele, Meilensteine, Rollen
- [Architekturentscheidungen (ADRs)](docs/adr/README.md)
- [Anleitung: Rohstein fotografieren](docs/anleitung-rohstein-fotografieren.md)

## Ausprobieren

```bash
./gradlew :greencode-cli:installDist -Pgreengemcut.withoutIde=true
greencode-cli/build/install/greencode/bin/greencode build docs/spec/referenzschliffe/02-rundbrillant.grcode
```

Das gibt die Maße des Steins aus und schreibt `02-rundbrillant.html` neben das Skript. Die Datei zeigt den Stein in 3D und lässt sich in jedem Browser öffnen, auch ohne Internetverbindung; sie lädt nichts nach. Weitere Formate: `--export json,obj,stl,png,anleitung` (`png` ist ein Bild mit den Ansichten Krone, Seite, Pavillon und Perspektive; `anleitung` ist die Schleifanleitung als Markdown). Nur prüfen: `greencode check <datei>`. Alle Befehle und Optionen zeigt `greencode --help` – Details in der [Benutzeranleitung](docs/benutzeranleitung.md).

### Vom Rohstein zum Schliff ausprobieren

```bash
greencode scanbogen                                      # Scanbogen als PDF, in 100 % drucken
greencode scan rohsteine/turmalin-01 --dop 6 \
    --kontrolle rohsteine/turmalin-01/kontrolle          # Fotos → turmalin-01.rough.json
greencode optimize rohsteine/turmalin-01/turmalin-01.rough.json \
    --material tourmaline                                # beste Schliffe → .grcode
```

`greencode` steht hier für `greencode-cli/build/install/greencode/bin/greencode`. Statt Fotos nimmt `optimize` auch eine STL-Datei, etwa von einem 3D-Scanner.

## Projektstruktur

| Modul | Inhalt |
|---|---|
| [`greencode-lang`](greencode-lang) | Lexer, Parser, Syntaxbaum, Meldungen |
| [`gem-geometry`](gem-geometry) | Geometrie-Engine: Facettenebenen, Steinkörper, Maße |
| [`gem-materials`](gem-materials) | Materialdatenbank (Brechungsindex, Härte, Dichte …) mit Varietäten und typischen Farben |
| [`greencode-compiler`](greencode-compiler) | Prüfungen und Übersetzung in das Schliffmodell, Exporte (JSON, OBJ, STL, Schleifanleitung) |
| [`greencode-cli`](greencode-cli) | Kommandozeilenwerkzeug `greencode` |
| [`gem-viewer`](gem-viewer) | 3D-Ansicht des Steins (Java2D, gezeichnet oder realistisch) für die IDE und den Bildexport |
| [`gem-optics`](gem-optics) | Lichtsimulation: wie viel Licht ein Schliff zurückgibt, und Raytracer für die realistische Ansicht |
| [`gem-rough`](gem-rough) | Rohstein als 3D-Modell, STL-Import, Dateiformat `.rough.json` |
| [`gem-scan`](gem-scan) | Rohstein aus Handyfotos auf dem Scanbogen |
| [`gem-optimizer`](gem-optimizer) | Automatische Schliffsuche für einen Rohstein |
| [`intellij-plugin`](intellij-plugin) | Editor, Fehleranzeige, Schliff-Assistent, Werkzeugfenster „Edelstein“ und Menü „Rohstein“; Kern der GreenGemCut-IDE |
| [`ide`](ide) | Die eigenständige GreenGemCut-IDE: Produktdefinition und Bau der Installer `.deb` und `.exe` |
| [`emulator-web`](emulator-web) | 3D-Ansicht für den HTML-Export (eigener Canvas-Renderer, ohne Fremdbibliothek) |
| [`docs`](docs) | Projektplan, Sprachspezifikation, Architekturentscheidungen |

Die Kernmodule hängen nicht von IntelliJ ab ([ADR 0001](docs/adr/0001-kern-ohne-intellij-abhaengigkeit.md)); wie die Module zusammenspielen, steht in der [Softwaredokumentation](docs/softwaredoku.md).

## Bauen

Voraussetzung: JDK 21 oder neuer. Gradle wird über den Wrapper automatisch geladen.

```bash
./gradlew build                                  # alles bauen und testen
./gradlew build -Pgreengemcut.withoutIde=true    # nur Kernmodule, ohne IDE-Download
./gradlew :intellij-plugin:runIde                # IntelliJ IDEA mit dem Plugin starten
./gradlew :greencode-cli:installDist             # Kommandozeilenwerkzeug bauen
greencode-cli/build/install/greencode/bin/greencode --version
```

Das Plugin-Modul lädt beim ersten Bauen IntelliJ IDEA herunter (mehrere GB). Wer nur an den Kernmodulen arbeitet, kann das mit `-Pgreengemcut.withoutIde=true` überspringen.

Die installierbare GreenGemCut-IDE (`.deb` und `.exe`) wird aus den Quellen der IntelliJ Platform gebaut. Das dauert beim ersten Mal mehrere Stunden und braucht rund 60 GB Platz. Die Anleitung steht in [`ide/README.md`](ide/README.md); Details zum Bauen allgemein in der [Softwaredokumentation](docs/softwaredoku.md).

## Mitmachen

Beiträge sind willkommen – Code genauso wie fachliche Rückmeldungen von Edelsteinschleifern. Details in [CONTRIBUTING.md](CONTRIBUTING.md); es gilt der [Verhaltenskodex](CODE_OF_CONDUCT.md).

## Lizenz

- Software: [Apache License 2.0](LICENSE); Hinweise zu Fremdcode und mitgelieferten Bibliotheken in [NOTICE](NOTICE)
- Sprachspezifikation Greencode ([`docs/spec/`](docs/spec)): [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/deed.de), damit Greencode auch von anderer Software und von Maschinenherstellern frei umgesetzt werden kann

Siehe [ADR 0011](docs/adr/0011-apache-lizenz.md) und [ADR 0003](docs/adr/0003-lizenzen.md). Die rechtliche Prüfung des Projekts (Lizenzen, Datenschutz, Marken, Haftung) steht in [`docs/rechtspruefung.md`](docs/rechtspruefung.md), die Datenschutzhinweise für Anwender in [`docs/datenschutz.md`](docs/datenschutz.md).

GreenGemCut berechnet Schliffvorschläge aus einem Modell des Rohsteins. Prüfe Maße und Lage am Dop vor dem Schleifen am Stein; für Schäden an Steinen übernimmt das Projekt keine Haftung (Abschnitte 7 und 8 der [Lizenz](LICENSE)).

GreenGemCut beruht auf der IntelliJ Platform. „IntelliJ“ und „JetBrains“ sind Marken der JetBrains s.r.o.; GreenGemCut ist kein Produkt von JetBrains. GemCad und Gem Cut Studio sind Programme anderer Hersteller; GreenGemCut ist mit ihnen nicht verbunden.
