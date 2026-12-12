# Softwaredokumentation GreenGemCut

Diese Dokumentation richtet sich an Entwickler, die neu ins Projekt kommen. Sie erklärt, wie GreenGemCut gebaut ist, wie die Teile zusammenspielen und wo etwas geändert werden muss.

Verwandte Dokumente: [Projektplan](projektplan.md) (Warum und Wohin), [Spezifikation Greencode](spec/greencode-0.1.md) (Sprache), [ADRs](adr/README.md) (architektonische Entscheidungen), [Benutzeranleitung](benutzeranleitung.md) (für Anwender).

## 1. Überblick

GreenGemCut ist ein Open-Source-Werkzeug für das Entwerfen von Edelstein-Schliffen. Schliffe werden in der Textsprache **Greencode** beschrieben (`.grcode`-Dateien): Steinangaben wie `material`, `gear`, `symmetry`, `outline` und Facettenzeilen wie `P1 angle 43.0 index 96 center`. Ein Compiler prüft das Skript (Syntax, Semantik, Geometrie, Material) und baut daraus ein 3D-Modell des fertigen Steins (`GemModel`). Das Modell wird in der IDE in einem Werkzeugfenster als 3D-Ansicht gezeigt – wahlweise als Facettenzeichnung oder realistisch geraytraced – und kann aus der Kommandozeile in mehrere Formate exportiert werden (HTML, JSON, OBJ, STL, PNG, Schleifanleitung als Markdown). Außerdem kann GreenGemCut aus Handyfotos eines Rohsteins dessen Umriss rekonstruieren und automatisch einen passenden Schliff vorschlagen.

Das Projekt ist in kleine Kotlin-Module aufgeteilt; der Kern hat **keine** Abhängigkeit von der IntelliJ Platform (ADR 0001), sodass er ohne IDE baubar und testbar ist. Darauf setzt ein IntelliJ-Plugin mit Editor-Unterstützung und Werkzeugfenstern, und daraus wird eine eigene IDE gebaut.

## 2. Module

Alle Module stehen in [`settings.gradle.kts`](../settings.gradle.kts). `intellij-plugin` wird nur eingebunden, wenn `-Pgreengemcut.withoutIde=true` **nicht** gesetzt ist.

| Modul | Aufgabe | Wichtigste Klassen (Pfad unter `<modul>/src/main/kotlin/`) | Hängt ab von |
|---|---|---|---|
| `gem-texts` | Sprachwahl und Sprachdateien (Deutsch/Englisch, ADR 0018): `UiLanguage`, `Texts` (aktuelle Sprache, Zahlenformat), `TextBundle` (Platzhalter `{0}` … ohne MessageFormat), `TextBundleCheck` (prüft Paare in Tests) | `org/greengemcut/texts/UiLanguage.kt`, `Texts.kt` | – (nur JDK) |
| `greencode-lang` | Lexer, Parser, AST, Diagnose-Meldungen, Editor-Hilfen (Vervollständigung, Doku, Hervorhebung) | `org/greengemcut/lang/Parser.kt`, `Ast.kt`, `Lexer.kt`, `Diagnostic.kt`, `CompletionAnalyzer.kt`, `KeywordDocs.kt`, `HighlightingLexer.kt`, `LangTexts.kt` (+ `texts.properties`/`texts_de.properties`) | `gem-texts` |
| `gem-geometry` | Vektoren, konvexe Polyeder, Facettier-Maschine (Ebenenschnitte) | `org/greengemcut/geometry/Vec3.kt`, `ConvexPolyhedron.kt`, `faceting/FacetingEngine.kt`, `faceting/Faceting.kt` | – |
| `gem-materials` | Materialdatenbank (Brechungsindex, Dichte, kritische Winkel, Farben, Varietäten) aus `materials.json` | `org/greengemcut/materials/MaterialDatabase.kt`, `Material.kt`, `BodyColor.kt`, `Json.kt`, `MaterialsTexts.kt` (+ `texts.properties`/`texts_de.properties`) | `gem-texts` |
| `greencode-compiler` | Semantik-Prüfungen (GC-…-Meldungen), Symmetrie, Aufbau des `GemModel`, Exporte, GemCad-Import (`.asc`) | `org/greengemcut/compiler/GreencodeCompiler.kt`, `GemModel.kt`, `Symmetry.kt`, `CompilerTexts.kt` (+ `texts.properties`/`texts_de.properties`), `gemcad/GemCadModel.kt` (Parser), `gemcad/GemCadImport.kt` (Umwandlung), `gemcad/GemCadTexts.kt` (+ eigene `texts.properties`/`texts_de.properties`), `export/Exports.kt`, `export/CuttingGuide.kt`, `export/CuttingGuideHtml.kt` | `gem-texts`, `greencode-lang`, `gem-geometry`, `gem-materials` |
| `gem-optics` | Raytracer für die realistische Ansicht und Strahlverfolger der Schliffsuche | `org/greengemcut/optics/GemRenderer.kt`, `LightTracer.kt`, `OpticsTexts.kt` (+ `texts.properties`/`texts_de.properties`) | `gem-geometry`, `gem-texts` |
| `gem-viewer` | Java2D-Zeichnung des Steins (auch PNG-Export), realistische Ansicht im Swing-Fenster | `org/greengemcut/viewer/GemView.kt`, `GemPainter.kt`, `GemProjection.kt` (enthält auch `ViewFrame`), `GemStyle.kt`, `Camera.kt`, `GemImages.kt`, `RealisticRendering.kt`, `RealisticPictureScheduler.kt`, `GemPicture.kt` (PNG mit Skript-Hash für den Commit), `ViewerTexts.kt` (+ `texts.properties`/`texts_de.properties`) | `greencode-compiler`, `gem-optics`, `gem-texts` |
| `gem-rough` | Modell des Rohsteins (Voxelgitter, Mesh-Import, `.rough.json`) | `org/greengemcut/rough/RoughStone.kt`, `VoxelGrid.kt`, `MeshImport.kt`, `RoughFile.kt`, `RoughTexts.kt` (+ `texts.properties`/`texts_de.properties`) | `gem-geometry`, `gem-materials`, `gem-texts` |
| `gem-scan` | Rohstein aus Fotos: Scanbogen (PDF), Kalibrierung, Silhouetten, Visual Hull (BoofCV); Fotoprüfung, Metadaten-Entfernung, Handy-Empfang | `org/greengemcut/scan/ScanSheet.kt`, `PhotoScan.kt`, `Silhouette.kt`, `VisualHull.kt`, `Calibration.kt`, `DopFinder.kt`, `Pdf.kt`, `PhotoCheck.kt`, `PhotoMetadata.kt`, `RoughFiles.kt`, `ScanTexts.kt` (+ `texts.properties`/`texts_de.properties`), `receive/PhotoReceiver.kt` (füllt die `{{…}}`-Platzhalter von `receive/index.html` beim Start) | `gem-rough`, `gem-texts` (+ BoofCV) |
| `gem-optimizer` | Automatische Schliffsuche: Familien, Platzierung im Rohstein, lineares Programm, Lichtsimulation | `org/greengemcut/optimizer/CutPlanner.kt`, `CutOptimizer.kt`, `CutFamily.kt`, `Placement.kt`, `LinearProgram.kt`, `RoughEstimate.kt`, `Clarity.kt`, `OptimizerTexts.kt` (+ `texts.properties`/`texts_de.properties`; die Kommentare im erzeugten Greencode folgen der Sprache, die Zahlen bleiben `Locale.ROOT`) | `greencode-compiler`, `gem-rough`, `gem-optics`, `gem-texts` |
| `greencode-cli` | Kommandozeile `greencode`: `check`, `build --export …`, `scanbogen`, `scan`, `optimize` | `org/greengemcut/cli/Main.kt`, `HtmlExport.kt`, `RoughCommands.kt` | `greencode-compiler`, `gem-viewer`, `gem-scan`, `gem-optimizer` |
| `intellij-plugin` | IDE-Plugin: Dateityp, Editor, Werkzeugfenster, Assistent, Aktionen; hängt zusätzlich vom gebündelten VCS-Plugin ab (`<depends>com.intellij.platform.vcs</depends>`) für das Commit-Häkchen und die Commit-Prüfung der Schliffbilder | `intellij-plugin/src/main/resources/META-INF/plugin.xml`, `org/greengemcut/plugin/lang/`, `emulator/`, `wizard/`, `rough/`, `picture/` | `greencode-compiler`, `gem-viewer`, `gem-scan`, `gem-optimizer` (ohne eigenes Kotlin-Runtime) |
| `ide/` | Eigene IDE auf Basis der IntelliJ Platform (`.deb`, `.exe`) | `ide/README.md`, `ide/scripts/setup.sh`, `ide/product/` | IntelliJ Platform |
| `emulator-web/` | Browser-Viewer (wird in den HTML-Export eingebettet, ohne Fremdabrufe) | `emulator-web/index.html`, `emulator-web/viewer.js` | – |
| `build-logic/` | Convention-Plugins für alle Module (Kotlin/JVM, ktlint, JUnit, Lizenzdateien) | `build-logic/src/main/kotlin/greengemcut.kotlin-base.gradle.kts`, `greengemcut.kotlin-library.gradle.kts`, `greengemcut.legal-files.gradle.kts` | – |

## 3. Abhängigkeiten

Genau die `project(":…")`-Abhängigkeiten aus den `build.gradle.kts`-Dateien (`gem-optics` hängt nur für Tests vom Compiler ab – gestrichelte Kante):

```mermaid
graph TD
    texts[gem-texts]
    lang[greencode-lang]
    geometry[gem-geometry]
    materials[gem-materials]
    compiler[greencode-compiler]
    optics[gem-optics]
    viewer[gem-viewer]
    rough[gem-rough]
    scan[gem-scan]
    optimizer[gem-optimizer]
    cli[greencode-cli]
    plugin[intellij-plugin]

    lang --> texts
    compiler --> texts
    compiler --> lang
    compiler --> geometry
    compiler --> materials
    materials --> texts
    optics --> geometry
    optics --> texts
    viewer --> compiler
    viewer --> optics
    viewer --> texts
    rough --> geometry
    rough --> materials
    rough --> texts
    scan --> rough
    scan --> texts
    optimizer --> compiler
    optimizer --> rough
    optimizer --> optics
    optimizer --> texts
    cli --> compiler
    cli --> viewer
    cli --> scan
    cli --> optimizer
    plugin --> compiler
    plugin --> viewer
    plugin --> scan
    plugin --> optimizer
    optics -. nur Tests .-> compiler
```

Regel aus [ADR 0001](adr/0001-kern-ohne-intellij-abhaengigkeit.md): Kein Kernmodul darf die IntelliJ Platform importieren. Das Plugin tut es und wird deshalb bei `-Pgreengemcut.withoutIde=true` ganz aus dem Build genommen (`settings.gradle.kts`).

## 4. Datenfluss: vom Skript zum Stein

```mermaid
flowchart LR
    A[Quelltext .grcode] --> B[SourceFile]
    B --> C[GreencodeParser: Lexer + Parser]
    C --> D[AST: StoneDecl, TierBlock, FacetDecl]
    D --> E[GreencodeCompiler / Analyzer]
    E --> F[Prüfungen: GC-E…/GC-W…-Meldungen, Symmetrie, kritische Winkel]
    F --> G[FacetingEngine: Ebenenschnitte im ConvexPolyhedron]
    G --> H[GemModel: Facetten, Maße, Material, Farbe]
    H --> I[Exporte: JsonExport, ObjExport, StlExport, HtmlExport, Summary, CuttingGuideMarkdown, CuttingGuideHtml]
    H --> J[GemView: GemPainter oder RealisticRendering + GemRenderer]
```

Schritt für Schritt:

1. `SourceFile` hält Name und Text.
2. `GreencodeParser` (`greencode-lang`) lexet und parst in den AST (`Ast.kt`).
3. `GreencodeCompiler.compile` (`greencode-compiler`) führt die semantischen Prüfungen aus (`Analyzer`: doppelte Angaben, Winkel, Indizes, Treffpunkte, Material, kritischer Winkel, Vorformen `preform`: kein GC-W011, dafür GC-W013/GC-W005) und meldet `GC-E…`/`GC-W…`.
4. `FacetingEngine` (`gem-geometry`) schneidet die Facettenebenen in den konvexen Rohkörper und meldet Probleme (z. B. „Facette trägt nichts ab“).
5. Daraus baut der Compiler das `GemModel` (`GemModel.kt`): Facetten mit Ecken, Flächen, Winkeln, Etagen (`FacetKind`), Maße (`Measurements`), Material/Varietät/Farbe und die Entwurfsangaben (`DesignInfo`: `designer`, `date` wie geschrieben, `notes`-Liste; leer ohne die Angaben).
6. Verbraucher des `GemModel`: Exporte in `greencode-compiler/.../export/` und `greencode-cli` (`Main.kt`, `HtmlExport.kt`), die Swing-Ansicht `GemView` mit `RealisticRendering` (`gem-viewer`) und der Raytracer `GemRenderer` (`gem-optics`).

## 5. Datenfluss: vom Rohstein zum Schliff

Fotos des Rohsteins auf dem Scanbogen → `.rough.json` → bester Schliff als Greencode-Skript. Die Hauptklassen je Schritt:

1. **Scanbogen und Fotos einlesen** (`gem-scan`): `ScanSheet` (der druckbare Bogen mit Markierungen), `Calibration` (Maßstab aus der 150-mm-Linie), `Silhouette` (Umriss im Foto), `VisualHull` (3D-Modell aus allen Silhouetten), `DopFinder` (Dop im Foto finden), `PhotoScan` (Fotos eines Ordners verarbeiten). Beim Speichern ins Projekt bereinigt `PhotoMetadata` die Fotos um EXIF/XMP/IPTC (ohne Neukodierung), `PhotoCheck` prüft jedes Einzelfoto, `PhotoReceiver` empfängt Fotos vom Handy über eine token-geschützte lokale Webseite, und `RoughFiles.ensureIgnoreFile` hält Fotos und Kontrollbilder per `.gitignore` aus dem Commit.
2. **Rohstein speichern** (`gem-rough`): `RoughStone` (Form des Steins als Zellraster mit Hohlräumen und als konvexe Hülle), `RoughFile` (Dateiformat `.rough.json`); `VoxelGrid` und `MeshImport` (STL) liegen daneben.
3. **Schliff suchen** (`gem-optimizer` mit `gem-optics`): `CutFamily` (Schliff-Familien), `Pose` und `Fitter` in `Placement.kt` (Einpassen in den Rohstein), `LinearProgram` (größtmöglicher Stein für eine Lage), `CutOptimizer` (Gesamtablauf), `LightTracer` (`gem-optics`, Lichtleistung eines Schliffs).

Siehe [ADR 0009](adr/0009-rohstein-aus-fotos.md), [ADR 0010](adr/0010-automatische-schliffsuche.md) und [konzept-rohstein-zu-schliff.md](konzept-rohstein-zu-schliff.md). CLI: `greencode scanbogen`, `greencode scan <fotoordner>`, `greencode optimize <rohstein> --material <material>`.

## 6. IDE-Plugin

Registriert in [`intellij-plugin/src/main/resources/META-INF/plugin.xml`](../intellij-plugin/src/main/resources/META-INF/plugin.xml):

| Erweiterung | Klasse |
|---|---|
| Dateityp `.grcode` | `GreencodeFileType` |
| Parser-Definition, Syntax-Highlighting, Farbseite | `lang/GreencodeParserDefinition`, `lang/GreencodeSyntaxHighlighterFactory`, `lang/GreencodeColorSettingsPage` |
| Kommentare, Klammern, Faltung | `lang/GreencodeCommenter`, `lang/GreencodeBraceMatcher`, `lang/GreencodeFoldingBuilder` |
| Fehler/Warnungen im Editor, externe Prüfung | `lang/GreencodeExternalAnnotator`, `lang/GreencodeSemanticAnnotator` |
| Vervollständigung (Strg+Leertaste) | `lang/GreencodeCompletionContributor` (nutzt `CompletionAnalyzer` des Kerns) |
| Schnelldokumentation (Strg+Q) | `lang/GreencodeDocumentationProvider` (nutzt `KeywordDocs`) |
| Strukturansicht, Sprung zur Deklaration | `lang/GreencodeStructureViewFactory`, `lang/GreencodeGotoDeclarationHandler` |
| Dateivorlagen | `internalFileTemplate` „Greencode-Rundschliff“, „Greencode-Leer" |
| Werkzeugfenster „Edelstein“ (3D-Ansicht) | `emulator/GemToolWindowFactory`, `emulator/GemEmulatorPanel` |
| Schliff-Assistent (Werkzeugfenster links, startet in neuem Projekt) | `wizard/CutWizardToolWindowFactory`, `wizard/CutWizardStartup`, Aktion `GreenGemCut.CutWizard` |
| Neue Greencode-Datei | Aktion `GreenGemCut.NewGreencodeFileAction` |
| Rohstein-Aktionen (Menü *Tools › Rohstein* bzw. Popup) | `rough/PrintScanSheetAction`, `rough/ScanPhotosAction`, `rough/SuggestCutAction` |
| Schleifanleitung drucken (Editor-/Projekt-Popup, *Tools*-Menü) | Aktion `GreenGemCut.PrintCuttingGuide` (`guide/PrintCuttingGuideAction`); die Seite baut `PrintableGuide` in `gem-viewer`, dieselbe Funktion wie CLI `--export anleitung` |
| GemCad-Entwurf übernehmen (Datei-Menü + Kontextmenü der Projektansicht auf `.asc`) | Aktion `GreenGemCut.ImportGemCad` (`gemcad/ImportGemCadAction`); Umwandlung durch `GemCadImport` in `greencode-compiler`, dieselbe wie CLI `greencode import` |
| Fehlerbericht | `GreenGemCutErrorReporter` |

Der Editor basiert auf dem Kern-Parser, nicht auf einer eigenen PSI-Grammatik (ADR 0013): `lang/` baut eine leichte PSI um `GreencodeParser` auf. Texte für Menüs und Dialoge stehen in `intellij-plugin/src/main/resources/messages/GreenGemCutBundle.properties` (Englisch) und `GreenGemCutBundle_de.properties` (Deutsch).

**Sprache (ADR 0018):** Das Sprachpaket ist ein eigenes Plugin **„GreenGemCut Deutsch“** (ID `org.greengemcut.l10n.de`, gebaut durch die Gradle-Aufgabe `:intellij-plugin:languagePack`, in `src/languagePack/`); nur sein `<languageBundle locale="de" displayName="Deutsch"/>` meldet der Plattform die deutsche Sprache an – ein solcher Eintrag im Haupt-`plugin.xml` würde die Plattform veranlassen, dessen Dateivorlagen bei anderer Sprache zu überspringen. Die `_de`-Dateien bleiben im Haupt-Plugin. Unter *Settings › Appearance & Behavior › System Settings › Language and Region* steht „Deutsch“ dann zur Wahl. Der `AppLifecycleListener` `GreenGemCutLanguageListener` (in `<applicationListeners>`) setzt in `appFrameCreated` `Texts.source = { UiLanguage.fromLocale(DynamicBundle.getLocale()) }`, sodass die Kerntexte (gem-texts) derselben Sprache folgen wie die Plugin-Texte. Läuft die IDE auf einem deutschen System zum ersten Mal auf Englisch, zeigt derselbe Listener einmalig die Benachrichtigung „GreenGemCut gibt es auch auf Deutsch.“ (`PropertiesComponent`-Schlüssel `greengemcut.language.suggested`); der Knopf öffnet die Einstellungsseite `preferences.language.and.region` über `ShowSettingsUtil`, weil `LocalizationStateService` interne API ist. Nur in den Plugin-Tests stellt `PluginTestLocale` die Plattformsprache über `LocalizationStateService` ein. Beim ersten Start auf einem deutschen System (`de_DE`, `de_AT`, …) bei englischer IDE zeigt der Listener einmalig den Hinweis; bei Systemsprache genau `de` (ohne Land) entfällt er, weil die Plattform selbst „Deutsch is available“ zeigt (`LanguagePluginDetectionStartupActivity`).

### GemCad-Import (`.asc`)

Ablauf der Umwandlung (Paket `org.greengemcut.compiler.gemcad` in `greencode-compiler`):

1. `AscParser` (`gemcad/GemCadModel.kt`) liest die Datei (UTF-8, sonst Windows-1252; BOM wird übersprungen; CRLF/LF/CR) und baut das Modell: Kopf (`GemCad <version>`), `g` (Zähnezahl, optionaler Bezugswinkel), `y` (Symmetrie), `I` (Brechzahl), `H`/`F` (Kopf-/Fußzeilen) und die `a`-Zeilen (Winkel, Abstand, Index, optionale Namen und `G`-Notiz; Fortsetzungszeilen hängen an die letzte `a`-Zeile).
2. `GemCadImport.convert` (`gemcad/GemCadImport.kt`) baut den Steinkörper: Jede `a`-Ebene wird zu einer Schnittebene (Normal über `FacetOrientation.normal`; negativer Winkel = Pavillon, +90° = Rondiste, 0° = Tafel bzw. Kalette), der Rohkörper (`ConvexPolyhedron`) wird daran geschnitten (behält `n·p ≤ s`). Danach werden `z0`/`z1` (Höhe der Rondiste) bestimmt und der Körper auf die Zielbreite skaliert; jede Ebene wird als `depth s' mm` ausgegeben: der Abstand aus dem `.asc`, auf die Zielbreite umgerechnet und auf die Unterkante der Rondiste bezogen. Vorher prüft `convert` die Größe: höchstens `MAX_FACETS` = 2000 Facetten (Ebene × Index), sonst Fehler `error.tooManyFacets`, damit eine präparierte Datei nicht den Speicher füllt. Die Zähnezahl muss schon im Parser zwischen 2 und 1000 liegen (Vorzeichen = Zählrichtung).
3. Symmetrie (`y n m`) wird nur übernommen, wenn jede Nicht-Tafel-Ebene eine ganze Anzahl von Symmetrie-Orbits bildet; dann steht eine Indexposition pro Orbit im Greencode.
4. Namen: erste `n`-Angabe der `a`-Zeile (geprüft auf Zulässigkeit und Eindeutigkeit), sonst `P1…`/`G1…`/`C1…` nach Etage; `H`-Zeilen werden `stone`-Name und `notes`, `G`-Notizen Kommentar, Brechzahl `material` + Kommentar, Vorformen (GC-W011 beim Kompilieren) `preform`.
5. Selbstcheck: Der erzeugte Greencode wird erneut kompiliert; Volumen (≤ 0,1 %) und Facettenzahl je Art müssen stimmen, sonst Hinweis im Bericht. Fehler (z. B. Körper nicht geschlossen, keine Rondistenflächen, mehr als eine Tafel) stoppen den Import mit Fehlermeldung.

**Aufruf:** CLI `greencode import <file.asc> [--out <dir>] [--width <mm>] [--force]` (`greencode-cli`, `ImportCommand.kt`) und IDE-Aktion `GreenGemCut.ImportGemCad` (`gemcad/ImportGemCadAction`: Datei-Menü und Kontextmenü der Projektansicht auf `.asc`-Dateien, Dialog für die Zielbreite, Schreiben über VFS in einer Schreibaktion, Öffnen im Editor, Bericht als Benachrichtigung der Gruppe `GreenGemCut`). Es wird **kein** Dateityp für `.asc` angemeldet – die Endung nutzen auch andere Programme (z. B. PGP).

**Quelle des Formats:** öffentlich dokumentiert im GemCad-Handbuch (2002), S. 21. Dazu der Grundsatz aus dem [Projektplan Abschnitt 1.2](../projektplan.md): „Import nur über offen dokumentierte Formate.“ Weder Text noch Beispieldatei aus dem Handbuch werden übernommen; die Testdateien sind eigene.

## 7. Zusammenspiel in der laufenden IDE

So arbeiten Editor und Werkzeugfenster zur Laufzeit zusammen:

- **Tippen im Editor:** `GreencodeExternalAnnotator` und `GreencodeSemanticAnnotator` (`lang/GreencodeAnnotators.kt`) rufen den Kern-Compiler auf und zeigen die Meldungen mit Code (`GC-…`) direkt an der Stelle im Editor an.
- **Werkzeugfenster „Edelstein":** `GemEmulatorPanel` (`emulator/GemEmulatorPanel.kt`) folgt der gewählten `.grcode`-Datei. Nach dem Tippen wartet es `DELAY_AFTER_TYPING_MS` (250 ms) und rechnet dann über einen `Alarm` im Hintergrund neu; das `GemModel` geht an `GemView`. Bei Fehlern bleibt der letzte fehlerfreie Stein blass sichtbar (`outdated`).
- **Realistische Ansicht:** `GemView` → `RealisticPictureScheduler` (Vorschau – scharf – glatt, neueste Anfrage gewinnt) → `RealisticRendering` → `GemRenderer`.
- **Facette anklicken / Cursor in Facettenzeile:** `FacetDeclarations` (`emulator/FacetDeclarations.kt`) findet die Deklaration zu einem Namen; Klick in der Ansicht und Cursor im Editor heben dieselbe Facettengruppe hervor und springen zur Zeile.
- **Schliff-Assistent:** Einstieg über `CutWizardStartup` (neue Projekte), die Aktion *Schliff-Assistent …* und das Werkzeugfenster → `CutWizardDialog`/`CutWizardState` → `CutPlanner`/`RoughEstimate` → geschriebene `.grcode`-Datei.
- **Rohstein-Aktionen:** `RoughActions.kt` (`rough/`) startet die Hintergrundaufgaben → `gem-scan` bzw. `gem-optimizer` → `.rough.json` bzw. `.grcode`.

```mermaid
sequenceDiagram
    participant E as Editor
    participant A as Annotatoren (lang/)
    participant P as GemEmulatorPanel
    participant V as GemView
    participant S as RealisticPictureScheduler
    participant R as GemRenderer (gem-optics)
    E->>A: Tastendruck
    A->>E: Meldung mit GC-Code an der Stelle
    E->>P: Dokument geändert
    P->>P: 250 ms warten (Alarm), neu kompilieren
    P->>V: neues GemModel
    V->>S: request(Ticket)
    S->>R: Vorschau, dann scharf, dann glatt
    R-->>V: Bilder (deliver)
    V-->>E: Stein im Werkzeugfenster aktualisiert
```

## 8. Die eigene IDE

`ide/` baut aus der IntelliJ Platform eine eigenständige IDE (ADR 0007): `ide/scripts/setup.sh` holt die IntelliJ-Quellen (Tag in `ide/ide-version`), wendet `ide/patches/` an und kopiert das Produkt aus `ide/product/` hinein; `ide/scripts/build.sh` baut Plugin (Gradle) und IDE (Bazel) und erzeugt das `.deb` (Linux) bzw. den `.exe`-Installer (Windows). Voraussetzung ca. 60 GB freier Platz, siehe `ide/README.md`. Für die tägliche Arbeit am Plugin genügt `./gradlew :intellij-plugin:runIde`.

## 9. Bauen und Testen

```bash
./gradlew build -Pgreengemcut.withoutIde=true   # Kern ohne IDE-Plugin
./gradlew build                                 # alles inkl. intellij-plugin (lädt die IntelliJ-Plattform)
./gradlew :intellij-plugin:runIde              # IDE mit dem Plugin starten
./gradlew ktlintCheck                            # Code-Stil prüfen
./gradlew ktlintFormat                          # Code-Stil automatisch richten
./gradlew test                                  # alle Tests
```

Konventionen kommen aus `build-logic/` (Kotlin/JVM mit Java-21-Bytecode, ktlint, JUnit 5 via `junit-bom` in `gradle/libs.versions.toml`). Tests liegen neben dem Code unter `src/test/kotlin/`. Die Referenzschliffe in `docs/spec/referenzschliffe/` sind Testdaten: Die `tasks.test`-Blöcke der Module übergeben das Verzeichnis als System-Property `greengemcut.referenceCuts` (siehe z. B. `greencode-compiler/build.gradle.kts`). CI: `.github/workflows/ci.yml` führt `./gradlew build :intellij-plugin:buildPlugin` und `./gradlew :intellij-plugin:verifyPlugin` aus.

## 10. Erweitern – Rezepte

### a) Neues Schlüsselwort in Greencode (am Beispiel `frosted`)

1. `greencode-lang/.../Parser.kt`: Wort in `GREENCODE_KEYWORDS` aufnehmen und an der richtigen Stelle im Parser lesen (bei `frosted`: optional nach der Schnittvorgabe in `parseFacet`).
2. `Ast.kt`: Feld am AST-Knoten mit Standardwert ergänzen, damit bestehende Aufrufe kompilieren.
3. `CompletionAnalyzer.kt`: Vervollständigung an der passenden Stelle; `KeywordDocs.kt`: Doku-Eintrag (sonst schlägt der Test „every keyword is documented“ in `HighlightingLexerTest` fehl). `HighlightingLexer` färbt automatisch, weil er `GREENCODE_KEYWORDS` nutzt.
4. Semantik im Compiler (`greencode-compiler`), z. B. Übergabe ins `GemModel`.
5. Spezifikation `docs/spec/greencode-0.1.md` aktualisieren (Syntax, EBNF Abschnitt 10, ggf. Meldungsliste Abschnitt 12).
6. Tests: `ParserTest`, `CompletionAnalyzerTest`, `HighlightingLexerTest`, Compiler-Test, Referenzschliffe müssen weiter grün bleiben (`ReferenceCutsTest`).

### b) Neue Compiler-Meldung `GC-…`

1. Freien Code finden: `grep -rn "GC-E0" greencode-lang/src greencode-compiler/src` – die nächste freie Nummer verwenden.
2. Im `Analyzer` in `GreencodeCompiler.kt` `error("GC-E…", "…", span)` bzw. `warning(...)` melden.
3. Meldung in `docs/spec/greencode-0.1.md` Abschnitt 12 eintragen.
4. Testpaar in `greencode-compiler/src/test/kotlin/org/greengemcut/compiler/DiagnosticsTest.kt`: Meldung erscheint mit Code und Position; das nächste gültige Skript meldet nichts.

### c) Neues Exportformat in der CLI (am Beispiel `anleitung`)

1. Export-Funktion im Compiler, z. B. `greencode-compiler/.../export/CuttingGuide.kt` mit `write(...)`, plus Test in `ExportsTest` bzw. eigener Testdatei.
2. `greencode-cli/.../Main.kt`: `ExportFormat` um einen Eintrag erweitern (mit `fileSuffix`, falls die Dateiendung abweicht), `when`-Zweig in `build` ergänzen, Hilfetext/Usage aktualisieren.
3. CLI-Test in `greencode-cli/src/test/kotlin/org/greengemcut/cli/GreencodeCliTest.kt`: Datei wird geschrieben, Exit-Code 0, Inhalt stimmt.

### d) Neues Material oder neue Varietät

1. Eintrag in `gem-materials/src/main/resources/org/greengemcut/materials/materials.json`. Felder pro Material (am Beispiel Quarz geprüft): `id`, `name` (`de`, `en`), `aliases`, `refractiveIndex` (`min`, `max`), `birefringence`, `dispersion`, `density`, `hardnessMohs`, `cleavage`, `opticCharacter`, optional `color` und `varieties`. Der kritische Winkel wird daraus berechnet (`Material.criticalAngleDegrees` aus `refractiveIndex.min`).
2. `MaterialDatabase` liest die Datei; ggf. Alias unter `aliases` ergänzen.
3. Test in `gem-materials/src/test/...` (z. B. `MaterialDatabaseTest`): Material wird aufgelöst, Werte stimmen mit der JSON-Datei überein.

### e) Einen Text für Anwender hinzufügen (ADR 0018)

1. Beide Sprachdateien des Moduls ergänzen: `src/main/resources/org/greengemcut/<paket>/texts.properties` (Englisch, Grunddatei) und `texts_de.properties` (Deutsch), UTF-8, Umlaute direkt. Gleiche Schlüssel, gleiche Platzhalter `{0}`, `{1}` …; englische Datei ohne Umlaute (amerikanisch, Glossar in ADR 0018). Ein Leerzeichen am Anfang eines Werts als `\ ` schreiben (sonst fällt es beim Laden weg), am Ende als `\u0020` (sonst entfernt es der Editor); Anführungszeichen ohne Backslash.
2. Schlüssel: Meldungen unter ihrem Code (`GC-E012`), sonst sprechende Namen. Aufruf über das interne `…Texts`-Objekt des Moduls, z. B. `CompilerTexts.get("GC-E012", arg)`.
3. Zahlen in Texten nur über `Texts.number(wert, stellen)` – nie `String.format(Locale.GERMANY, …)` in Anwendertexten; `TextBundle.get` lehnt Double/Float-Argumente ab. Ein Datum über `Texts.date(datum)` (Deutsch `12.12.2026`, Englisch `2026-12-12`).
4. Test: `TextsTest` des Moduls ruft `TextBundleCheck.problems(...)` auf (fängt fehlende Schlüssel/Platzhalter, verlorene Leerzeichen und `\"`), plus ein englischer Stichprobe-Test mit `Texts.use(UiLanguage.ENGLISH)` und `Texts.reset()` im `@AfterTest`.

## 11. Entscheidungen

Alle architektonischen Entscheidungen liegen als ADR in [`docs/adr/`](adr/README.md):

- [ADR 0001](adr/0001-kern-ohne-intellij-abhaengigkeit.md) – Kernmodule ohne IntelliJ-Abhängigkeit
- [ADR 0002](adr/0002-plugin-zuerst.md) – Plugin zuerst, eigenständige Anwendung zu Release 1.0
- [ADR 0003](adr/0003-lizenzen.md) – Lizenzmodell (durch ADR 0011 überholt)
- [ADR 0004](adr/0004-zielplattform-und-toolchain.md) – Zielplattform IntelliJ IDEA 2026.3, Kotlin 2.4, Java-21-Bytecode
- [ADR 0005](adr/0005-geometriemodell-und-schnittvorgaben.md) – Geometriemodell und Semantik der Schnittvorgaben
- [ADR 0006](adr/0006-viewer-im-browser.md) – 3D-Viewer als eigenständige Webseite
- [ADR 0007](adr/0007-eigene-ide-auf-intellij-platform.md) – Eigene IDE auf Basis der IntelliJ Platform
- [ADR 0008](adr/0008-3d-ansicht-mit-eigenem-renderer.md) – 3D-Ansicht in der IDE mit eigenem Java2D-Renderer
- [ADR 0009](adr/0009-rohstein-aus-fotos.md) – Rohstein aus Handyfotos: Scanbogen, Umrisse, Visual Hull
- [ADR 0010](adr/0010-automatische-schliffsuche.md) – Automatische Schliffsuche: Lichtsimulation, Familien, lineares Programm
- [ADR 0011](adr/0011-apache-lizenz.md) – Software unter Apache 2.0
- [ADR 0012](adr/0012-html-export-ohne-fremdabrufe.md) – HTML-Export ohne Fremdbibliothek und ohne Abrufe aus dem Internet
- [ADR 0013](adr/0013-editor-mit-kern-parser.md) – Editor-Unterstützung auf Basis des Kern-Parsers
- [ADR 0014](adr/0014-schliff-assistent.md) – Schliff-Assistent: Rohstein aus Maßen, Wunschschliff mit Rückfrage
- [ADR 0015](adr/0015-realistische-ansicht-und-steinfarbe.md) – Realistische Ansicht, Varietäten und Steinfarbe

## 12. Glossar

- **Facette:** eine ebene Schnittfläche des geschliffenen Steins; im Skript eine Zeile im `pavilion`- oder `crown`-Block.
- **Etage/Ebene:** zusammengehörige Facettengruppe: Pavillon (unten), Krone (oben), Rondiste (der 90°-Übergang dazwischen), Tafel (oben mittig).
- **Teilscheibe/Index:** die Indexscheibe der Schleifmaschine mit `gear` Teilungen; jede Facette sitzt auf Indexpositionen (z. B. `index 96`).
- **Umlauf:** alle Indexpositionen, die die Symmetrie aus einem Index erzeugt (`symmetry 8 mirror` auf `gear 96` aus Index 96: 96, 12, 24, …, 84).
- **Treffpunkt (`meet`):** Schnittvorgabe, bei der eine Facette so tief geschliffen wird, bis sie die genannten älteren Facetten gerade noch in einem Punkt trifft.
- **Rondiste:** die umlaufende Kante zwischen Krone und Pavillon (bei 90°-Facetten).
- **Tafel:** die große waagerechte Facette oben in der Krone (`table ratio <p> %`).
- **Kalette:** die Spitze unten am Pavillon (bei `center`).
- **Kritischer Winkel:** Grenzwinkel der Totalreflexion, gemessen zum Lot der Facette. Trifft Licht im Stein flacher auf eine Facette, wird es vollständig zurückgespiegelt; trifft es steiler auf, tritt es aus. Ist der Pavillonwinkel kleiner als der kritische Winkel, fällt Licht unten aus dem Stein (Fenster). Er folgt aus dem Brechungsindex (`Material.criticalAngleDegrees`); Warnung `GC-W020`.
- **Feuer/Dispersion:** Aufspaltung von weißem Licht in Spektralfarben durch die wellenlängenabhängige Brechung (modelliert per Cauchy-Formel in `RenderOptics`).
- **Mattiert (`frosted`):** Facette wird geschliffen, aber nicht poliert; matt-seidige Oberfläche, keine geometrische Änderung.
