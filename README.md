# GreenGemCut

**Open-Source-Entwicklungsumgebung für den Edelsteinschliff.**

> *English:* GreenGemCut is an open-source development environment for gemstone faceting. Cuts are written in **Greencode**, a text-based language for facets, angles and index positions. GreenGemCut checks a design for geometric and material problems and shows the resulting stone in 3D. The project is in early development; documentation is currently in German.

GreenGemCut macht den Edelsteinschliff digital beschreibbar, prüfbar und reproduzierbar. Ein Schliff wird in **Greencode** geschrieben – einer Beschreibungssprache für Facetten, Winkel und Teilscheiben-Positionen. GreenGemCut prüft das Skript auf geometrische und materialabhängige Probleme, etwa Pavillonwinkel unter dem kritischen Winkel des Materials, und zeigt den entstehenden Stein in 3D.

Das Projekt versteht sich als freie, plattformübergreifende Alternative zu kommerzieller Schliffdesign-Software.

## Status

Frühe Entwicklung. Aktueller Meilenstein: **M0 – Projektgrundlage**.
Ziele, Meilensteine und Entscheidungen stehen im [Projektplan](docs/projektplan.md).

## So soll Greencode aussehen

Erster Entwurf, wird in Meilenstein M1 gemeinsam mit Schleifern festgelegt:

```text
greencode 0.1

stone "Beispiel Rundschliff" {
    material  quartz
    gear      96
    symmetry  8 mirror

    pavilion {
        P1  angle 43.00  index 96   cut center
        G1  angle 90.00  index 96   girdle
        P2  angle 42.00  index 3    meet P1, G1
    }

    crown {
        C1  angle 37.00  index 96   meet G1
        C2  angle 25.00  index 6    meet C1
        T   table                   ratio 55 %
    }
}
```

## Projektstruktur

| Modul | Inhalt |
|---|---|
| [`greencode-lang`](greencode-lang) | Lexer, Parser, Syntaxbaum, Meldungen |
| [`gem-geometry`](gem-geometry) | Geometrie-Engine: Facettenebenen, Steinkörper, Maße |
| [`gem-materials`](gem-materials) | Materialdatenbank (Brechungsindex, Härte, Dichte …) |
| [`greencode-compiler`](greencode-compiler) | Prüfungen und Übersetzung in das Schliffmodell |
| [`greencode-cli`](greencode-cli) | Kommandozeilenwerkzeug `greencode` |
| [`intellij-plugin`](intellij-plugin) | Editor, Fehleranzeige und Emulator in IntelliJ IDEA |
| [`emulator-web`](emulator-web) | 3D-Ansicht (three.js), eingebettet ins Plugin |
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

## Mitmachen

Beiträge sind willkommen – Code genauso wie fachliche Rückmeldungen von Edelsteinschleifern. Details in [CONTRIBUTING.md](CONTRIBUTING.md); es gilt der [Verhaltenskodex](CODE_OF_CONDUCT.md).

## Lizenz

- Software: [GNU Affero General Public License v3.0](LICENSE)
- Sprachspezifikation Greencode ([`docs/spec/`](docs/spec)): [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/deed.de), damit Greencode auch von anderer Software und von Maschinenherstellern frei umgesetzt werden kann

Siehe [ADR 0003](docs/adr/0003-lizenzen.md).
