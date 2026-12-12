# Datenschutzhinweise

Stand: 12.12.2026 · gilt für die GreenGemCut-IDE und das Kommandozeilenwerkzeug `greencode`

## Kurz gesagt

GreenGemCut arbeitet auf deinem Rechner. Deine Schliffskripte, Fotos, Rohsteinmodelle und Exporte bleiben dort. GreenGemCut selbst schickt nichts ins Internet und sammelt keine Nutzungsdaten.

Die IDE beruht auf der IntelliJ Platform von JetBrains. Die Plattform fragt von sich aus nur eines im Internet ab: ob es Updates für Plugins gibt. Das lässt sich abschalten (Abschnitt 3).

## 1. Was GreenGemCut verarbeitet

| Daten | Wo sie bleiben |
|---|---|
| Greencode-Skripte (`.grcode`) | Nur in den Dateien, die du anlegst |
| Fotos von Rohsteinen | Werden nur gelesen. In das Rohsteinmodell (`.rough.json`) kommen keine Bilddaten, keine EXIF-Angaben (auch kein Ort), keine Dateipfade. Gespeichert werden nur Messwerte, Name, Anzahl der Fotos und Datum. Vom Handy empfangene und im Assistenten kopierte Fotos werden **ohne EXIF/XMP/IPTC gespeichert** (also ohne Aufnahmeort); die Originale auf Handy und Platte bleiben unberührt. Fotos in einem selbst gewählten Ordner („Rohstein scannen“) werden nur gelesen und behalten ihre Angaben. Fotos und Kontrollbilder liegen standardmäßig in einer `.gitignore` im Steinordner und werden nicht mit eingecheckt. |
| Kontrollbilder zum Scan | Neben den Fotos, ohne EXIF-Angaben |
| Angaben zum Entwurf (`designer`, `date`, `notes`) | In der `.grcode`-Datei. Sie erscheinen auch auf der Schleifanleitung und im JSON-Export. Beim GemCad-Import kommen die Kopf- und Fußzeilen der `.asc`-Datei als `notes` dazu. Wer Datei, Anleitung oder Export weitergibt, gibt diese Angaben mit. |
| Antworten im Schliff-Assistenten (Name des Steins, Material, Maße, Gewicht, Reinheit, Wunschschliff) | Im Projektordner unter `.idea/greengemcut.xml`, damit der Assistent sie beim nächsten Start wieder anbietet |
| Exporte (HTML, JSON, OBJ, STL, PNG, PDF) | Wo du sie speicherst |

**Die HTML-Exporte laden nichts aus dem Internet.** Der 3D-Viewer steckt vollständig in der Datei. Eine Sicherheitsregel in der Datei verbietet dem Browser, etwas nachzuladen ([ADR 0012](adr/0012-html-export-ohne-fremdabrufe.md)). Du kannst sie also weitergeben oder auf eine Website stellen, ohne dass Dritte von den Besuchern erfahren.

**Empfang von Fotos im Heimnetz (Schliff-Assistent):** Klickst du auf der Seite „Fotos“ im Assistenten auf **Handy verbinden**, öffnet die IDE kurzzeitig einen lokalen Server in deinem WLAN ([ADR 0016](adr/0016-fotos-vom-handy-ueber-das-heimnetz.md)). Darüber werden nur die Fotos vom Handy auf deinen Rechner übertragen – **nichts wird ins Internet gesendet**. Die Seite ist durch eine zufällige Adresse geschützt (ohne sie gibt es nur eine Fehlerseite), es werden nur Bilder (JPEG/PNG, max. 30 MB, höchstens 100 pro Stein) angenommen, nur Anfragen von Loopback- oder privaten Adressen (10/8, 172.16/12, 192.168/16) werden bedient, und der Empfang endet, sobald du die Seite verlässt oder den Assistenten schließt. Empfangene Fotos werden **ohne EXIF/XMP/IPTC** gespeichert, also ohne Aufnahmeort. Übertragen werden sie noch mit diesen Angaben; der Rechner entfernt sie erst beim Speichern. Die Übertragung im WLAN ist nicht verschlüsselt (HTTP). Im eigenen Heimnetz ist das unbedenklich. In einem fremden WLAN (Hotel, Messe) könnten andere Teilnehmer mitlesen; dort die Fotos besser per USB-Kabel kopieren und im Assistenten auswählen.

## 2. Fehler melden

- **Fehler in GreenGemCut:** Der Fehlerdialog der IDE bietet „Auf GitHub melden“ an.
  - Damit öffnet sich im Browser ein vorausgefüllter Fehlerbericht für GitHub. Er enthält die Fehlermeldung, deine Beschreibung und die Versionen von GreenGemCut, IDE, Betriebssystem und Java.
  - Pfade in deinem Benutzerordner sind zu `~` gekürzt.
  - Du siehst den Text, bevor er abgeschickt wird. Abschicken musst du ihn selbst. Dafür gelten die Datenschutzbestimmungen von GitHub.
- **Fehler in der IntelliJ Platform selbst:** Bei diesen Fehlern bietet der Dialog „Report to JetBrains“ an. Der Bericht geht nur auf deinen Klick an JetBrains. Automatisch wird nichts gesendet.

## 3. Verbindungen der IDE-Plattform

**GitHub-Plugin (in der IDE enthalten):** Ohne Anmeldung baut es **keine** Verbindung auf. Nach der Anmeldung mit Token (es gibt keine Anmeldung über JetBrains/`account.jetbrains.com`) spricht es nur mit `api.github.com` (Repository-Daten, Pull Requests, Issues) und lädt Avatare von `avatars.githubusercontent.com` (bzw. `avatars.<Host>` bei GitHub Enterprise). Der Token selbst verlässt den Rechner nur an `api.github.com` – GreenGemCut speichert ihn im IDE-eigenen Passwort-Safe. Siehe [ADR 0017](adr/0017-github-nur-mit-token.md).

**Prüfung auf Plugin-Updates.** Die Plattform fragt beim Start und danach regelmäßig beim JetBrains Marketplace (`plugins.jetbrains.com`, JetBrains s.r.o., Prag) nach neuen Versionen der installierten Plugins.

- **Was dabei übertragen wird:** deine IP-Adresse, die Build-Nummer der IDE, Betriebssystem und Prozessorart sowie die Kennungen der installierten Plugins.
- **Was GreenGemCut abschaltet:** die Maschinen-ID, die die Plattform sonst mitschicken würde.
- **So schaltest du die Prüfung ganz ab:** *Settings › Appearance & Behavior › System Settings › Updates*, Haken bei **Check for plugin updates** entfernen.

**Plugins installieren.** Die Seite *Settings › Plugins › Marketplace* lädt die Plugin-Liste von JetBrains, aber nur, wenn du sie öffnest.

**Was nicht stattfindet:**

- **Keine Nutzungsstatistik:** GreenGemCut hat keine Statistik eingerichtet, und die Plattform-Statistik hat weder eine Einwilligung noch einen Zielserver.
- **Kein Update der IDE selbst:** Neue Versionen gibt es auf der [Release-Seite](https://github.com/Christian-Alexander141/GreenGemCut/releases).

**Was du selbst auslöst:** Links in den Menüs öffnen Seiten im Browser, etwa *Help › Submit a Bug Report* das GitHub-Repository. Verbindungen, die du selbst einrichtest (Git, Terminal), laufen wie in jeder IDE.

Für die Verarbeitung durch JetBrains gelten deren [Datenschutzbestimmungen](https://www.jetbrains.com/company/privacy.html).

## 4. Kontakt

Fragen zum Datenschutz bitte als [Issue](https://github.com/Christian-Alexander141/GreenGemCut/issues) stellen.
