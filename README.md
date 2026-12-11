# GreenGemCut

**Open-Source-Entwicklungsumgebung für den Edelsteinschliff.**

> *English:* GreenGemCut is an open-source development environment for gemstone faceting. Cuts are written in **Greencode**, a text-based language for facets, angles and index positions. GreenGemCut checks a design for geometric and material problems and shows the resulting stone in 3D. The project is in early development; documentation is currently in German.

GreenGemCut macht den Edelsteinschliff digital beschreibbar, prüfbar und reproduzierbar. Ein Schliff wird in **Greencode** geschrieben – einer Beschreibungssprache für Facetten, Winkel und Teilscheiben-Positionen. GreenGemCut prüft das Skript auf geometrische und materialabhängige Probleme, etwa Pavillonwinkel unter dem kritischen Winkel des Materials, und zeigt den entstehenden Stein in 3D.

GreenGemCut ist eine eigenständige Anwendung auf Basis der IntelliJ Platform. Sie wird unter Linux (`.deb`, z. B. für Linux Mint) und Windows (`.exe`) installiert. Das Projekt versteht sich als freie, plattformübergreifende Alternative zu kommerzieller Schliffdesign-Software.

## Status

Frühe Entwicklung. Der **Durchstich (M2)** steht: Ein Greencode-Skript wird geprüft, der Stein berechnet und in 3D angezeigt. In der GreenGemCut-IDE zeigt das Werkzeugfenster **„Edelstein“** den Stein der geöffneten `.grcode`-Datei und aktualisiert ihn beim Tippen. Mit **„Realistisch“** zeigt es den Stein mit Lichtbrechung, Farbe und Feuer, wie er geschliffen etwa aussieht. Der Editor färbt Greencode ein, zeigt Fehler beim Tippen, vervollständigt Schlüsselwörter, Materialien und Facettennamen, erklärt Schlüsselwörter und Materialien mit Strg+Q und zeigt die Struktur des Steins (M4). Ein **Schliff-Assistent** fragt in neuen Projekten Rohstein, Material mit Varietät und Farbe, Einschlüsse und Wunschschliff ab, prüft, welcher Schliff in den Rohstein passt, und legt das Grundgerüst in Greencode an. Als Nächstes prüft Alex Schmitt die Spezifikation und die Referenzschliffe (F1/F2), danach folgen die restlichen Compiler-Prüfungen (M3).

**Vom Rohstein zum Schliff:** GreenGemCut berechnet aus 20–40 Handyfotos ein 3D-Modell des Rohsteins. Dann sucht es den Schliff mit der besten Lichtleistung, der hineinpasst, und speichert ihn als Greencode. Das geht im Menü *Tools › Rohstein* und auf der Kommandozeile. Geprüft ist der Ablauf bisher mit künstlichen Fotos; die Prüfung mit echten Steinen steht aus. Wie man fotografiert, steht in der [Anleitung](docs/anleitung-rohstein-fotografieren.md); das Vorgehen beschreibt das [Konzept „Vom Rohstein zum Schliff“](docs/konzept-rohstein-zu-schliff.md).

Ziele, Meilensteine und Entscheidungen stehen im [Projektplan](docs/projektplan.md).

## So sieht Greencode aus

```text
greencode 0.1

stone "Rundbrillant" {
    material  quartz
    gear      96
    symmetry  8 mirror
    outline   round 10 mm
    girdle    0.15 mm

    pavilion {
        G1  angle 90.0  index 96, 6  girdle         // 16 Rondistenfacetten
        P1  angle 43.0  index 96     center         // 8 Pavillon-Hauptfacetten bis zur Kalette
        P2  angle 44.5  index 3      meet P1, G1    // 16 untere Rondistenfacetten
    }

    crown {
        C1  angle 38.0  index 96     girdle         // 8 Kronen-Hauptfacetten
        T   table ratio 56 %                        // Tafel
        C2  angle 24.0  index 6      meet C1, T     // 8 Sternfacetten
        C3  angle 42.0  index 3      meet C1, G1    // 16 obere Rondistenfacetten
    }
}
```

Jede Zeile in `pavilion` und `crown` ist eine Facettengruppe: Name, Winkel, Index auf der Teilscheibe und wie tief geschliffen wird. Die Symmetrie `8 mirror` erzeugt aus einem Index alle symmetrischen Positionen. Die Sprache ist in der [Spezifikation Greencode 0.1](docs/spec/greencode-0.1.md) beschrieben; fünf [Referenzschliffe](docs/spec/referenzschliffe/) zeigen Rundschliff, Brillant, Treppenschliff, Oval und Kissen.

## Ausprobieren

```bash
./gradlew :greencode-cli:installDist -Pgreengemcut.withoutIde=true
greencode-cli/build/install/greencode/bin/greencode build docs/spec/referenzschliffe/02-rundbrillant.grcode
```

Das gibt die Maße des Steins aus und schreibt `02-rundbrillant.html` neben das Skript. Die Datei zeigt den Stein in 3D und lässt sich in jedem Browser öffnen, auch ohne Internetverbindung; sie lädt nichts nach. Weitere Formate: `--export json,obj,stl,png` (`png` ist ein Bild mit den Ansichten Krone, Seite, Pavillon und Perspektive); nur prüfen: `greencode check <datei>`.

### Vom Rohstein zum Schliff ausprobieren

```bash
greencode scanbogen                                      # Scanbogen als PDF, in 100 % drucken
greencode scan rohsteine/turmalin-01 --dop 6 \
    --kontrolle rohsteine/turmalin-01/kontrolle          # Fotos → turmalin-01.rough.json
greencode optimize rohsteine/turmalin-01/turmalin-01.rough.json \
    --material tourmaline                                # beste Schliffe → .grcode
```

`greencode` steht hier für `greencode-cli/build/install/greencode/bin/greencode`. Statt Fotos nimmt `optimize` auch eine STL-Datei, etwa von einem 3D-Scanner. Alle Optionen zeigt `greencode --help`.

## Projektstruktur

| Modul | Inhalt |
|---|---|
| [`greencode-lang`](greencode-lang) | Lexer, Parser, Syntaxbaum, Meldungen |
| [`gem-geometry`](gem-geometry) | Geometrie-Engine: Facettenebenen, Steinkörper, Maße |
| [`gem-materials`](gem-materials) | Materialdatenbank (Brechungsindex, Härte, Dichte …) mit Varietäten und typischen Farben |
| [`greencode-compiler`](greencode-compiler) | Prüfungen und Übersetzung in das Schliffmodell |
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

Die Kernmodule hängen nicht von IntelliJ ab ([ADR 0001](docs/adr/0001-kern-ohne-intellij-abhaengigkeit.md)).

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

Die installierbare GreenGemCut-IDE (`.deb` und `.exe`) wird aus den Quellen der IntelliJ Platform gebaut. Das dauert beim ersten Mal mehrere Stunden und braucht rund 60 GB Platz. Die Anleitung steht in [`ide/README.md`](ide/README.md).

## Mitmachen

Beiträge sind willkommen – Code genauso wie fachliche Rückmeldungen von Edelsteinschleifern. Details in [CONTRIBUTING.md](CONTRIBUTING.md); es gilt der [Verhaltenskodex](CODE_OF_CONDUCT.md).

## Lizenz

- Software: [Apache License 2.0](LICENSE); Hinweise zu Fremdcode und mitgelieferten Bibliotheken in [NOTICE](NOTICE)
- Sprachspezifikation Greencode ([`docs/spec/`](docs/spec)): [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/deed.de), damit Greencode auch von anderer Software und von Maschinenherstellern frei umgesetzt werden kann

Siehe [ADR 0011](docs/adr/0011-apache-lizenz.md) und [ADR 0003](docs/adr/0003-lizenzen.md). Die rechtliche Prüfung des Projekts (Lizenzen, Datenschutz, Marken, Haftung) steht in [`docs/rechtspruefung.md`](docs/rechtspruefung.md), die Datenschutzhinweise für Anwender in [`docs/datenschutz.md`](docs/datenschutz.md).

GreenGemCut berechnet Schliffvorschläge aus einem Modell des Rohsteins. Prüfe Maße und Lage am Dop vor dem Schleifen am Stein; für Schäden an Steinen übernimmt das Projekt keine Haftung (Abschnitte 7 und 8 der [Lizenz](LICENSE)).

GreenGemCut beruht auf der IntelliJ Platform. „IntelliJ“ und „JetBrains“ sind Marken der JetBrains s.r.o.; GreenGemCut ist kein Produkt von JetBrains.
