# Architekturentscheidungen (ADRs)

Hier halten wir wichtige Entscheidungen kurz fest: was entschieden wurde, warum, und was daraus folgt. So bleibt nachvollziehbar, warum GreenGemCut so gebaut ist, wie es ist – auch für alle, die später dazukommen.

| Nr. | Entscheidung | Status |
|---|---|---|
| [0001](0001-kern-ohne-intellij-abhaengigkeit.md) | Kernmodule ohne IntelliJ-Abhängigkeit | angenommen |
| [0002](0002-plugin-zuerst.md) | Plugin zuerst, eigenständige Anwendung zu Release 1.0 | ersetzt durch 0007 |
| [0003](0003-lizenzen.md) | AGPL-3.0 für Software, CC BY 4.0 für die Sprachspezifikation | für die Software ersetzt durch 0011 |
| [0004](0004-zielplattform-und-toolchain.md) | Zielplattform IntelliJ IDEA 2026.3, Kotlin 2.4, Java-21-Bytecode | angenommen |
| [0005](0005-geometriemodell-und-schnittvorgaben.md) | Geometriemodell (konvexes Polyeder) und Semantik der Schnittvorgaben | angenommen, F2 ausstehend |
| [0006](0006-viewer-im-browser.md) | 3D-Viewer als eigenständige Webseite mit three.js | für three.js ersetzt durch 0012 |
| [0007](0007-eigene-ide-auf-intellij-platform.md) | Eigene IDE auf Basis der IntelliJ Platform, Installer `.deb` und `.exe` | angenommen |
| [0008](0008-3d-ansicht-mit-eigenem-renderer.md) | 3D-Ansicht in der IDE mit eigenem Java2D-Renderer | angenommen |
| [0009](0009-rohstein-aus-fotos.md) | Rohstein aus Handyfotos: Scanbogen, BoofCV, Umrisse und Visual Hull | angenommen, Prüfung mit echten Steinen ausstehend |
| [0010](0010-automatische-schliffsuche.md) | Automatische Schliffsuche: Lichtsimulation, Familien, Auswahl nach Licht vor Gewicht | angenommen |
| [0011](0011-apache-lizenz.md) | Software unter Apache 2.0 statt AGPL-3.0 | angenommen |
| [0012](0012-html-export-ohne-fremdabrufe.md) | HTML-Export ohne Fremdbibliothek und ohne Abrufe aus dem Internet | angenommen |
| [0013](0013-editor-mit-kern-parser.md) | Editor-Unterstützung auf Basis des Kern-Parsers statt eigener PSI-Grammatik | angenommen |
| [0014](0014-schliff-assistent.md) | Schliff-Assistent: Rohstein aus Maßen, Wunschschliff mit Rückfrage | angenommen |
| [0015](0015-realistische-ansicht-und-steinfarbe.md) | Realistische Ansicht (Raytracing), Varietäten und Steinfarbe | angenommen |
| [0016](0016-fotos-vom-handy-ueber-das-heimnetz.md) | Fotos vom Handy über eine WLAN-Empfangsseite auf dem Rechner empfangen (Token-geschützt, nur lokal) | angenommen |
| [0017](0017-github-nur-mit-token.md) | GitHub-Plugin der Plattform ins Produkt aufnehmen, Anmeldung nur mit Token (kein account.jetbrains.com), Ultimate-Module ausgeschlossen | angenommen |
| [0018](0018-deutsch-und-englisch.md) | Deutsch und Englisch: Sprachdateien je Modul, Englisch als Grunddatei, Modul `gem-texts` | angenommen |

## Vorlage für neue ADRs

Dateiname: `NNNN-kurzer-titel.md`, fortlaufend nummeriert.

```markdown
# NNNN – Titel

Status: vorgeschlagen | angenommen | ersetzt durch NNNN
Datum: JJJJ-MM-TT

## Kontext
Welche Frage stellt sich, welche Rahmenbedingungen gibt es?

## Entscheidung
Was wurde entschieden?

## Folgen
Was wird dadurch leichter, was schwerer? Was muss beachtet werden?
```
