# 0007 – Eigene IDE auf Basis der IntelliJ Platform

Status: angenommen (ersetzt 0002)
Datum: 2026-12-10

## Kontext

Nach dem Durchstich (M2) hat das Projektteam festgelegt: GreenGemCut soll keine Webanwendung sein und auch kein Plugin, für das man zuerst IntelliJ IDEA installieren muss. Es soll wie IntelliJ IDEA als lokale Anwendung laufen und installierbar sein:

- unter Linux Mint als `.deb`-Paket,
- unter Windows als `.exe`-Installer.

Drei Wege standen zur Wahl:

1. eine eigene Anwendung im Stil von IntelliJ,
2. eine eigene Anwendung mit Compose,
3. eine eigene IDE, die wie Android Studio aus den Quellen der IntelliJ Platform gebaut wird.

Gewählt wurde der dritte Weg, obwohl er am aufwendigsten ist.

## Entscheidung

- GreenGemCut wird als **eigenes Produkt aus den Quellen von `intellij-community`** gebaut. Grundlage ist das Tag aus `ide/ide-version` (zurzeit `idea/2026.3.1`).
- Das Produkt besteht aus:
  - der Plattform **ohne Java-Unterstützung**,
  - einer kleinen Auswahl allgemeiner Plugins (`ide/product/build/plugin-list.txt`),
  - dem GreenGemCut-Plugin.
- Das GreenGemCut-Plugin wird weiter mit **Gradle** gebaut. Der IntelliJ-Build nimmt es fertig gebaut über `ProductProperties.getAdditionalPluginPaths()` auf. Die Kernmodule (ADR 0001) bleiben damit unverändert und ohne Bazel.
- Die Produktdateien liegen in unserem Repository unter `ide/product/`:
  - Produktklasse
  - Bau-Einstieg
  - Anwendungsinfo
  - Branding
- `ide/scripts/setup.sh` kopiert diese Dateien in einen Checkout von `intellij-community`. Einen eigenen Fork der Plattform pflegen wir nicht.
- Fehler der Plattform, die nur Produkte außerhalb von JetBrains treffen, beheben wir mit kleinen Patches in `ide/patches/`. `setup.sh` wendet sie an. Jeder Patch ist begründet und möglichst ein Kandidat für eine Korrektur bei JetBrains.
- Der Bau läuft mit den Bau-Skripten der Plattform (Bazel) unter Linux. Er erzeugt:
  - ein Linux-Archiv (`tar.gz`), aus dem `ide/scripts/package-deb.sh` das `.deb`-Paket macht,
  - den Windows-Installer (`.exe`, NSIS). Er wird unter Linux mitgebaut.
- macOS wird vorerst nicht gebaut: Wir haben keinen Mac zum Testen, und ohne Signatur und Notarisierung startet die Anwendung dort nicht.
- Die IDE trägt die Versionsnummer der Plattform (2026.3.1). Die Bau-Skripte prüfen, dass sie zur Build-Nummer passt. Die eigene Version (zurzeit 0.1.0) steht im Paketnamen, zum Beispiel `greengemcut_0.1.0~snapshot+ij2026.3.1_amd64.deb`.
- Branding:
  - Name, Logo, Startbild und Symbole sind eigene Gestaltungen (`ide/tools/make_branding.py`).
  - Namen und Logos von JetBrains werden nicht verwendet.

## Folgen

- Schleifer installieren eine einzige Anwendung und brauchen keine Programmierumgebung. Das erfüllt das Ziel aus dem Projektantrag (Android-Studio-Modell).
- **Aufwand und Ressourcen:**
  - Ein vollständiger Bau braucht mehrere Stunden und rund 60 GB Platz für Quellen und Caches. Er läuft deshalb auf der zweiten Festplatte, siehe `GREENGEMCUT_IDE_WORK`.
  - Für die normale Plugin-Entwicklung genügt weiterhin `./gradlew :intellij-plugin:runIde`.
- **Plattform-Updates:** Jede neue Version der IntelliJ Platform muss nachgezogen werden:
  - Tag in `ide/ide-version` erhöhen,
  - Produktklasse an geänderte Schnittstellen der Bau-Skripte anpassen,
  - Version in der Anwendungsinfo anpassen.
  Wir planen dafür einen festen Termin pro Plattform-Release ein.
- **Installer und Signatur:** Die Installer sind zunächst unsigniert.
  - Windows zeigt beim ersten Start eine SmartScreen-Warnung.
  - Ein Code-Signing-Zertifikat ist eine offene Kostenfrage.
- **Updates:** Einen Update-Kanal gibt es noch nicht. Neue Versionen werden über GitHub-Releases verteilt.
- **ADR 0002** ist damit ersetzt: Die eigenständige Anwendung kommt nicht erst zu Release 1.0, sondern ist ab jetzt die Auslieferungsform. Die Regel daraus gilt weiter: Das Plugin hängt nur von `com.intellij.modules.platform` ab.
- **ADR 0006** (Viewer im Browser) gilt weiter für den Export einzelner Steine als HTML-Datei.
  - Die 3D-Ansicht **in der IDE** soll sich wie ein normales Werkzeugfenster verhalten, nicht wie eine Webseite.
  - Offen war, ob dafür der mitgelieferte Browser-Baustein der Plattform (JCEF) mit lokal mitgeliefertem three.js genutzt wird oder ein eigener Java-Renderer. Entschieden in [ADR 0008](0008-3d-ansicht-mit-eigenem-renderer.md): eigener Renderer.
