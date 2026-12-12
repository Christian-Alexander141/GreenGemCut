# GreenGemCut-IDE

Dieser Ordner enthält alles, was aus der IntelliJ Platform die eigenständige **GreenGemCut-IDE** macht. Gebaut werden:

- ein **`.deb`-Paket** für Linux Mint, Ubuntu und Debian,
- ein **`.exe`-Installer** für Windows.

Warum dieser Weg gewählt wurde, steht in [ADR 0007](../docs/adr/0007-eigene-ide-auf-intellij-platform.md).

Für die tägliche Arbeit am Plugin wird die IDE nicht gebraucht. Dafür genügt:

```bash
./gradlew :intellij-plugin:runIde
```

**Achtung:** `runIde` startet **nicht** die GreenGemCut-IDE. Es ist die Entwickler-Sandbox: ein IntelliJ IDEA Ultimate, in das das Plugin geladen wird. Dort gibt es deshalb das IntelliJ-Logo, Java-Projekte und Hinweise auf Ultimate („Start free trial“). Die GreenGemCut-IDE selbst (eigenes Logo, ohne Java und Ultimate) entsteht nur mit `scripts/build.sh`. Die zuletzt gebaute startet `scripts/run.sh`, ohne sie zu installieren.

## Inhalt

| Pfad | Inhalt |
|---|---|
| `ide-version` | Tag von `intellij-community`, auf dem die IDE beruht |
| `product/` | Das Produkt. Es wird nach `<intellij-community>/greengemcut` kopiert. |
| `product/intellij.greengemcut.iml` | Modul mit Anwendungsinfo, Produktbeschreibung und Logos |
| `product/resources/idea/GreenGemCutApplicationInfo.xml` | Name, Version, Logo und Startbild der IDE |
| `product/resources/META-INF/greengemcut-core.xml` | Erweiterungen und Aktionen der IDE selbst, z. B. Projektansicht und „Projekt umbenennen“ |
| `product/build/src/…/GreenGemCutProperties.kt` | Produktklasse: Plattform-Module, mitgelieferte Plugins, Installer-Einstellungen |
| `product/build/src/GreenGemCutInstallersBuildTarget.kt` | Einstiegspunkt des Baus |
| `product/build/plugin-list.txt` | Mitgelieferte allgemeine Plugins, z. B. Git, Markdown, Terminal |
| `product/build/images/` | Symbole für Linux und Windows sowie Bilder des Windows-Installers |
| `product/installers.cmd` | Startet den Bau im IntelliJ-Quellbaum |
| `patches/` | Kleine Korrekturen an der Plattform, die nur Produkte außerhalb von JetBrains betreffen. `setup.sh` wendet sie an. |
| `scripts/setup.sh` | Holt die IntelliJ-Quellen, wendet die Patches an, kopiert das Produkt hinein und erzeugt die Bazel-Dateien |
| `scripts/build.sh` | Baut das Plugin und das Sprachpaket „GreenGemCut Deutsch“ (Gradle), dann die IDE (Bazel) und schließlich das `.deb` |
| `scripts/run.sh` | Startet die zuletzt gebaute GreenGemCut-IDE, ohne sie zu installieren (entpackt das Linux-Archiv einmal nach `$GREENGEMCUT_IDE_WORK/run/`) |
| `scripts/package-deb.sh` | Macht aus dem Linux-Archiv ein `.deb`-Paket |
| `linux/` | Startmenü-Eintrag und MIME-Typ für `.grcode`-Dateien |
| `tools/make_branding.py` | Erzeugt Logos, Startbild und Installer-Bilder neu (Python mit Pillow) |

## Voraussetzungen

- Linux (x86-64). Unter Linux werden die Linux- und die Windows-Installer gebaut.
- Etwa **60 GB freier Platz** für Quellen, Bazel-Caches und Ergebnisse, außerdem 16 GB Arbeitsspeicher.
- Folgende Programme:
  - `git`, `curl`, `tar`, `unzip`, `python3`
  - `7z` (Paket `p7zip-full`)
  - `dpkg-deb`
  - `libfreetype6`, `fontconfig`

  Bazel selbst laden die Skripte herunter.
- Ein JDK 21 für den Gradle-Bau des Plugins.

## Bauen

```bash
# Arbeitsordner auf einer Platte mit genug Platz (Standard: build/ide-work im Repository)
export GREENGEMCUT_IDE_WORK=/pfad/zur/grossen/platte/greengemcut-ide

ide/scripts/setup.sh    # einmalig und nach Änderungen in ide/product
ide/scripts/build.sh    # Linux + Windows; nur Linux: ide/scripts/build.sh -Dintellij.build.target.os=linux
```

Der erste Bau dauert mehrere Stunden, spätere Baus deutlich weniger. Die Ergebnisse liegen in `$GREENGEMCUT_IDE_WORK/intellij-community/out/greengemcut/artifacts/`:

| Datei | Verwendung |
|---|---|
| `greengemcut-<build>.tar.gz` | Linux-Archiv. Entpacken und `bin/greengemcut` starten. |
| `greengemcut_<version>_amd64.deb` | Installation unter Linux Mint: `sudo apt install ./greengemcut_…_amd64.deb` |
| `greengemcut-<build>.exe` | Windows-Installer |

Das `.deb` installiert:

- die IDE nach `/opt/greengemcut`,
- einen Eintrag im Startmenü,
- den Befehl `greengemcut`,
- die Zuordnung von `.grcode`-Dateien.

Entfernen lässt es sich mit `sudo apt remove greengemcut`.

## Bekannte Einschränkungen

- Die Installer sind **nicht signiert**. Windows warnt deshalb beim ersten Start (SmartScreen, „Weitere Informationen → Trotzdem ausführen“).
- Es gibt noch keinen Update-Kanal. Neue Versionen werden über GitHub-Releases verteilt.
- macOS wird nicht gebaut.
- Die IDE trägt die Versionsnummer der IntelliJ Platform (2026.3.1). Die GreenGemCut-Version steht im Paketnamen.

## Neue Plattform-Version übernehmen

1. Tag in `ide-version` ändern.
2. In `GreenGemCutApplicationInfo.xml` die Werte `version` und `majorReleaseDate` an die neue `IdeaApplicationInfo.xml` angleichen.
3. `GreenGemCutProperties.kt` mit `PyCharmCommunityProperties.kt` der neuen Version vergleichen und Änderungen der Bau-Schnittstellen übernehmen.
4. Prüfen, ob die Patches in `patches/` noch nötig sind und sauber passen. Erledigte Patches löschen.
5. Den alten Checkout löschen oder das Tag auschecken.
6. `setup.sh` und `build.sh` ausführen und die IDE testen.
