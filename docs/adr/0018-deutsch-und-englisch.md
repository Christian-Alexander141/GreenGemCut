# 0018 – Deutsch und Englisch

Status: angenommen
Datum: 2026-12-12

## Kontext

- **Problem:** Alle Texte für Anwender sind deutsch und stehen in 27 Kotlin-Dateien fest im Code. Die Sprachdatei der IDE (`GreenGemCutBundle.properties`) ist ebenfalls deutsch, obwohl die Plattform in der Grunddatei Englisch erwartet. Ein großer Teil der Schleifer-Gemeinschaft liest und schreibt Englisch (Foren, Gilden, Gem Cut Studio und GemCad sind englisch), und das Projekt ist öffentlich und sucht Mitstreiter.
- **Plattform:** Die IntelliJ Platform wählt ihre Sprache nur unter den angemeldeten Sprachpaketen (Erweiterungspunkt `com.intellij.languageBundle`). Ohne ein solches Paket ist sie immer englisch (`LocalizationUtil.getLocale()`). Ein deutsches Sprachpaket für die Plattform selbst gibt es nicht. Sprachdateien eines Plugins mit der Endung `_de` lädt die Plattform, sobald Deutsch gewählt ist (`DynamicBundle`).
- **Festlegung im Projektplan:** Englisch vor einer öffentlichen Veröffentlichung ([Projektplan](../projektplan.md), Abschnitt 12). Mit dem Umfang von Release 0.1 (12.12.2026) gehört Englisch zu Release 0.1.

## Optionen

- **Sprachdateien, Kern mit eigener kleiner Hilfsklasse, IDE über die Plattform:** Jedes Modul hat seine Sprachdateien; die Kernmodule laden sie ohne IntelliJ, das Plugin wie bisher über die Plattform.
- **Meldungen ohne Text, Text erst bei der Anzeige:** Diagnosen tragen nur Code und Werte, die Oberfläche setzt den Text ein. Sauberer, aber ein Umbau aller Aufrufer – und die Sprache wechselt ohnehin nur mit einem Neustart.
- **Nur die Doku übersetzen:** Englischsprachige Schleifer könnten die IDE dann weiter nicht bedienen.

## Entscheidung

- **Zwei Sprachen:** Deutsch und Englisch. Weitere Sprachen kommen später durch zusätzliche Sprachdateien dazu, ohne Code zu ändern.
- **Neues Modul `gem-texts`** ohne Abhängigkeiten, von allen Kernmodulen genutzt (ADR 0001 bleibt gewahrt):
  - `UiLanguage` (`GERMAN`, `ENGLISH`) mit Kennung `de`/`en`.
  - `Texts.language`: die aktuelle Sprache. Die Quelle ist austauschbar: Die Kommandozeile setzt sie fest, die IDE fragt die Plattform.
  - `TextBundle`: lädt eine Sprachdatei und setzt Platzhalter `{0}`, `{1}` … ein – **ohne** `MessageFormat`, damit Apostrophe und geschweifte Klammern im Text nichts Besonderes bedeuten.
  - Zahlen in Texten je Sprache (`1,5` und `1.5`).
  - `TextBundleCheck`: prüft, dass beide Sprachdateien dieselben Schlüssel und dieselben Platzhalter haben. Es meldet auch Leerzeichen, die beim Laden oder im Editor verloren gehen (am Anfang `\ `, am Ende `\u0020` schreiben), und einen Backslash vor einem Anführungszeichen. Jedes Modul ruft das in einem Test auf.
- **Dateien:** je Modul `src/main/resources/org/greengemcut/<paket>/texts.properties` (Englisch, Grunddatei) und `texts_de.properties` (Deutsch), in UTF-8. Englisch ist die Grunddatei, weil die Plattform das so erwartet und weitere Sprachen dann nur Zusätze sind. Geladen wird ohne Rückfall auf die Systemsprache (`ResourceBundle.Control.getNoFallbackControl`).
- **Welche Sprache gilt:**
  - Kommandozeile: `--lang de|en`, sonst die Systemsprache (Deutsch bei `de`, sonst Englisch).
  - IDE: die Sprache der Plattform (*Settings › Appearance & Behavior › System Settings › Language and Region*; die Plattform zeigt diese Seite englisch). Das Sprachpaket ist ein eigenes kleines Plugin **„GreenGemCut Deutsch“** (ID `org.greengemcut.l10n.de`, nur der Eintrag `<languageBundle locale="de" …/>`, keine Abhängigkeit auf das Haupt-Plugin); es wird mit der IDE ausgeliefert. Grund: Die Plattform überspringt die Dateivorlagen eines Plugins mit `languageBundle`, solange eine andere Sprache eingestellt ist – mit dem Eintrag im Haupt-Plugin gingen *File › New › Greencode cut* und die Vorlagen in einer englischen IDE verloren. Die `_de`-Dateien bleiben im Haupt-Plugin; `DynamicBundle` lädt sie, sobald die Plattform auf Deutsch steht. Damit die Plattform Deutsch zur Wahl stellt, meldet das Sprachpaket die Sprache an. Menüs der Plattform selbst bleiben englisch, weil es für sie keine deutschen Texte gibt – so ist es schon heute.
  - Erster Start der GreenGemCut-IDE: die Systemsprache.
- **Gleich in beiden Sprachen:** Meldungscodes (`GC-E012`), Greencode-Schlüsselwörter und das Dateiformat. Dateinamen von Ausgaben folgen dem Namen, mit dem das Format gewählt wurde (`--export anleitung` → `.anleitung.html`, `--export guide` → `.guide.html`).
- **Meldungen** bleiben fertiger Text in der Sprache, die beim Übersetzen des Skripts gilt.
- **Tests** laufen auf Deutsch: Die Gradle-Konvention setzt für Testläufe `user.language=de`, damit vorhandene Tests unverändert gelten. Englische Texte prüfen eigene Tests.
- **Doku:** Englische Fassungen von README (`README.en.md`), Benutzeranleitung und Anleitung zum Fotografieren (`docs/en/`). Die deutsche Fassung bleibt maßgeblich; wer sie ändert, zieht die englische nach. Die Sprachspezifikation bleibt bis nach dem Fachtermin F2 deutsch, weil sie sich bis dahin noch ändert.
- **Englisch:** amerikanische Schreibweise (*color*, *gray*), wie in der Schleifer-Gemeinschaft üblich. Fachbegriffe nach dem Glossar unten.

### Glossar

| Deutsch | Englisch |
|---|---|
| Schliff (Entwurf) | cut, design |
| Schliffdiagramm | cutting diagram |
| Schleifanleitung | cutting instructions |
| Facette | facet |
| Facettenzeile, Facettengruppe | tier |
| Umlauf (symmetrische Positionen eines Index) | symmetry set |
| Ebene (`pavilion`, `crown`) | section |
| Pavillon / Krone / Rondiste / Tafel / Kalette | pavilion / crown / girdle / table / culet |
| Kronenhöhe / Pavillontiefe / Gesamthöhe | crown height / pavilion depth / total height |
| Rondistendicke | girdle thickness |
| Umriss | outline |
| Tropfen | pear |
| Navette | marquise |
| Teilscheibe / Index | index gear / index |
| Schnittvorgabe | cut rule |
| Treffpunkt | meetpoint |
| Vorform | preform |
| mattiert | frosted |
| gespiegelt, Spiegelsymmetrie | mirrored, mirror symmetry |
| Rohstein | rough, rough stone |
| Dop / Kitt | dop / dop wax |
| Scanbogen / Kontrollbild | scan sheet / check image |
| kritischer Winkel | critical angle |
| Fenster (Durchsicht in der Mitte) | window |
| Lichtrückgabe / Brillanz / Feuer | light return / brilliance / fire |
| Kippen / Kopfschatten | tilt / head shadow |
| Varietät | variety |
| Brechungsindex / Doppelbrechung / Dispersion | refractive index (RI) / birefringence / dispersion |
| Dichte / Härte / Spaltbarkeit | density (SG) / hardness / cleavage |
| Reinheit / Einschluss / Farbzone / Farbachse | clarity / inclusion / color zone / color axis |
| Schleifgerät / Schleifscheibe / Körnung | faceting machine / lap / grit |
| Vorpolieren / Polieren | prepolish / polish |
| Gewicht in Karat | weight (ct) |
| Schliff-Assistent | Cut Wizard |
| Werkzeugfenster „Edelstein“ | tool window “Gem” |
| Meldung / Fehler / Warnung | message / error / warning |

## Folgen

- **Positiv:** Englischsprachige Schleifer können GreenGemCut bedienen, und Mitstreiter aus der internationalen Gemeinschaft können einsteigen.
- **Positiv:** Weitere Sprachen brauchen nur neue Sprachdateien.
- **Aufwand:** Jeder neue Text entsteht zweimal. `TextBundleCheck` sorgt in den Tests dafür, dass keine Sprache vergessen wird.
- **Gemischte Oberfläche:** Auf Deutsch sind die Menüs der Plattform weiter englisch, GreenGemCut selbst ist deutsch – wie bisher.
- **Neues Modul** `gem-texts` im Gradle-Projekt.
