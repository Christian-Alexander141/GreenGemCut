# Benutzeranleitung GreenGemCut

> *English:* [User guide](en/user-guide.md)

Diese Anleitung ist für Edelsteinschleifer, die GreenGemCut benutzen wollen. Du brauchst dafür kein Programmierwissen. Alle Fachbegriffe erklären wir an Ort und Stelle; die genaue Sprachbeschreibung steht in der [Spezifikation Greencode](spec/greencode-0.1.md).

## 1. Was GreenGemCut kann

- Du schreibst einen Schliff als kurze Textdatei (**Greencode**, Endung `.grcode`) – oder der **Schliff-Assistent** legt das Grundgerüst für dich an.
- GreenGemCut **prüft** das Skript: Syntax, Winkel, Indizes, Treffpunkte, Material, kritische Winkel – mit Klartext-Meldungen und Zeilennummer.
- Du siehst den fertigen Stein in einem **Werkzeugfenster** – als Facettenzeichnung oder **realistisch** mit Lichtbrechung, Reflexion, Farbe und Feuer.
- Du bekommst eine **Schleifanleitung** als Tabelle: Facette für Facette in Schleifreihenfolge, mit Winkel, Index und Schnittvorgabe – zum Ausdrucken und Mitnehmen an die Maschine.
- Aus **Handyfotos eines Rohsteins** berechnet GreenGemCut das 3D-Modell des Steins und schlägt passende Schliffe vor.
- Alles läuft lokal auf deinem Rechner; die HTML-Ausgabe öffnet sich im Browser und ruft **nichts aus dem Internet** ab.

Hinweis: Die Rohstein-Funktion wurde noch nicht mit echten Steinen geprüft. Miss Maße und Lage am Dop immer selbst nach, bevor du schleifst.

## 2. Installieren und starten

- **Linux (z. B. Linux Mint):** `.deb`-Paket installieren (Doppelklick oder `sudo dpkg -i …`), dann GreenGemCut aus dem Startmenü starten. `.grcode`-Dateien öffnen sich direkt in der GreenGemCut-IDE.
- **Windows:** `.exe`-Installer ausführen und den Anweisungen folgen.
- **Aus dem Quellcode** (für Mutige, solange es keine fertigen Pakete gibt): `./gradlew :intellij-plugin:runIde` startet IntelliJ IDEA mit dem Plugin. Der Bau der eigenen IDE steht in [`ide/README.md`](../ide/README.md).

## 3. Erster Stein in 10 Minuten

1. Neues Projekt anlegen (*File › New Project …*).
2. *File › Schliff-Assistent …* starten. Der Assistent begrüßt dich in neuen Projekten auch von allein (Werkzeugfenster **Schliff-Assistent** links).
3. Dem Assistenten folgen: Name des Steins, Material, Varietät, Farbe (freiwillig), Reinheit, gewünschter Schliff. Beim Rohstein kannst du wählen: **Mit Fotos auf dem Scanbogen** (genauer, empfohlen) oder **Nur mit Maßen**. Beim Fotoweg druckst du zuerst den Scanbogen (Originalgröße, 100 %), fotografierst Stein und Dop darauf (20–40 Fotos, der Assistent prüft jedes Foto sofort, ob der Bogen erkannt wird), lädst die Fotos im Assistenten – oder empfängst sie direkt vom Handy über QR-Code im selben WLAN – und klickst dann **Berechnen**: Der Assistent rechnet das 3D-Modell des Rohsteins und übernimmt Maße und Modell. Mit **Weiter** geht es einen Schritt weiter, mit **Greencode anlegen** schreibt der Assistent das Grundgerüst in eine neue `.grcode`-Datei. Details: [Anleitung: Rohstein fotografieren](anleitung-rohstein-fotografieren.md).
4. Die Datei im Editor öffnen: Rechts erscheint das Werkzeugfenster **Edelstein** mit dem 3D-Modell.
5. Ändere im Editor einen Winkel, z. B. `P1 angle 43.0` auf `P1 angle 45.0`. Das Werkzeugfenster rechnet sofort neu – der Stein ändert seine Form.

## 4. Greencode in Kürze

So sieht ein kompletter Stein aus – der Referenzschliff 1 (einfacher Rundschliff, [`referenzschliffe/01-einfacher-rundschliff.grcode`](spec/referenzschliffe/01-einfacher-rundschliff.grcode)):

```text
greencode 0.1

stone "Einfacher Rundschliff" {
    material  quartz
    gear      96
    symmetry  8 mirror
    outline   round 10 mm
    girdle    0.2 mm

    pavilion {
        G1  angle 90.0  index 96  girdle      // Rondiste
        P1  angle 43.0  index 96  center      // Pavillon bis zur Spitze
    }

    crown {
        C1  angle 37.0  index 96  girdle      // Krone bis zur Rondiste
        T   table ratio 55 %                  // Tafel: 55 % der Breite
    }
}
```

Die Angaben im Überblick:

| Angabe | Bedeutung | Beispiel |
|---|---|---|
| `material` | Material des Steins (oder Varietät wie `amethyst`) | `material quartz` |
| `color` | Farbe, freiwillig: Farbton mit Ton oder Farbcode | `color violet dark`, `color "#7C42B8"` |
| `gear` | Teilscheibe: Anzahl der Teilungen | `gear 96` |
| `symmetry` | Symmetrie, optional mit `mirror` | `symmetry 8 mirror` |
| `outline` | Umriss und Maß in mm: `round`, `oval`, `rectangle`, `square`, `marquise` (Navette), `pear` (Tropfen, Spitze zeigt zu Index 0) | `outline round 10 mm`, `outline marquise 14 x 7 mm`, `outline pear 12 x 8 mm` |
| `girdle` | Rondistendicke in mm oder % der Breite (Standard 2 %) | `girdle 0.2 mm` |
| `designer` | Wer den Schliff entworfen hat (höchstens einmal) | `designer "Alex Schmitt"` |
| `date` | Datum des Entwurfs als `JJJJ`, `JJJJ-MM` oder `JJJJ-MM-TT` | `date "2026-12-12"` |
| `notes` | Hinweis zum Entwurf, darf mehrfach vorkommen (jede Zeile ein Absatz in der Schleifanleitung) | `notes "Für kleine Steine unter 6 mm."` |
| Facettenzeile | `<Name> angle <Winkel> index <i1>[, <i2>…] <Schnittvorgabe>` bzw. `<Name> table ratio <p> %` | `P1 angle 43.0 index 96 center` |
| Schnittvorgabe | `center` (bis zur Mitte), `girdle` (bis zur Rondiste), `level <h> mm` (Höhe ab Rondiste), `depth <s> mm` (Abstand zur Steinmitte), `meet A, B` (Treffpunkt), `table ratio <p> %` (Tafel) | `meet P1, G1` |
| `frosted` | optional am Zeilenende: Facette bleibt matt (nicht poliert) | `G1 angle 90.0 index 96 girdle frosted` |
| `preform` | optional am Zeilenende (mit `frosted` in beliebiger Reihenfolge): Vorform – liefert nur Treffpunkte für spätere Facetten und wird ganz weggeschliffen; in der Anleitung eigene Abschnitt-Spalte „Vorform“, Facettenzahl 0, Hinweis unter der Tabelle | `V1 angle 45.0 index 96 center preform` |

Die Zeilen in `pavilion { … }` und `crown { … }` sind die **Schleifreihenfolge**. Details und alle Regeln stehen in der [Spezifikation](spec/greencode-0.1.md).

## 5. Der Editor

- **Farben** zeigen Schlüsselwörter, Zahlen, Namen und Kommentare – umstellbar unter *Settings › Editor › Color Scheme › Greencode*.
- **Vervollständigung:** *Strg+Leertaste* schlägt passende Schlüsselwörter und Namen vor.
- **Schnelldokumentation:** *Strg+Q* zeigt zu einem Schlüsselwort Bedeutung und Beispiel.
- **Sprung zur Facette:** *Strg+Klick* auf einen Namen in `meet` springt zur Facettenzeile.
- **Strukturansicht:** zeigt die Facetten des Steins als Baum.
- **Kommentare:** *Strg+/* fügt `//` ein oder entfernt es.
- **Fehler und Warnungen** erscheinen rot bzw. gelb direkt im Text und in der Statuszeile; der Code `GC-…` steht dabei – siehe Abschnitt 12 für die häufigsten Meldungen. Mit Klick auf die Meldung springst du zur Stelle im Skript.

## 6. Das Werkzeugfenster „Edelstein“

- **Ziehen** dreht den Stein, das **Mausrad** zoomt, **Doppelklick** stellt die Perspektive wieder her.
- **Ansichten:** Krone, Seite, Pavillon, Perspektive (oben in der Werkzeugfenster-Leiste).
- **Realistisch:** zeigt den Stein so, wie er geschliffen etwa aussieht – Lichtbrechung, Reflexion, Farbe und Feuer im Licht einer Fotoleuchte. Beim Drehen erscheinen laufend Vorschaubilder, danach das scharfe Bild. Was die realistische Ansicht zeigt und was nicht, steht in [ADR 0015](adr/0015-realistische-ansicht-und-steinfarbe.md).
- **Farbe:** „Wie im Skript“ oder eine der Farben zum Ausprobieren.
- **Durchsicht** und **Kanten** gelten für die Facettenzeichnung.
- **Klick auf eine Facette:** zeigt ihre Werte (Etage, Winkel, Oberfläche, Fläche, Ecken, Gruppe) und man kann zur Zeile im Skript springen. Eine mattierte Facette (`frosted`) zeigt zusätzlich „Oberfläche: mattiert“.
- Darunter stehen die **Maße des Steins**: Facettenzahl, L × B × H, Kronenhöhe, Pavillontiefe, Rondiste, Tafel, Volumen, Gewicht (mit Material), kritischer Winkel und Farbe.

## 7. Rohstein aus Fotos und Schliffvorschlag

Aus 20–40 Handyfotos des Rohsteins auf dem Scanbogen macht GreenGemCut ein 3D-Modell und sucht den besten passenden Schliff. Die genaue Anleitung zum Fotografieren steht in [anleitung-rohstein-fotografieren.md](anleitung-rohstein-fotografieren.md). In der IDE:

- *Tools › Rohstein › Scanbogen drucken …* – Bogen in Originalgröße (100 %) drucken und die 150-mm-Linie nachmessen.
- *Tools › Rohstein › Rohstein aus Fotos …* – Fotoordner wählen, Name und gemessene Linie angeben, **Berechnen**.
- *Tools › Rohstein › Schliff für Rohstein vorschlagen …* – Rohstein wählen, Material und Schliffe auswählen, **Suchen**; den empfohlenen Schliff speichern und öffnen.
- **Direkt vom Handy:** Im Schliff-Assistenten auf der Seite **Fotos** auf **Handy verbinden** klicken – QR-Code mit dem Handy scannen oder die angezeigte Adresse im Handy-Browser eingeben (gleiches WLAN). Die Fotos landen sofort im Stein-Ordner und werden geprüft, ohne USB-Kabel oder Cloud.

**Noch nicht mit echten Steinen geprüft:** Miss Maße und Lage am Dop vor dem Schleifen immer selbst nach.

## 8. GemCad-Entwürfe übernehmen

Liegt ein Schliffentwurf aus der Software **GemCad** als `.asc`-Datei vor, wandelt GreenGemCut ihn in Greencode um:

- **In der IDE:** *Datei › GemCad-Entwurf (.asc) übernehmen …* oder Rechtsklick auf die `.asc`-Datei in der Projektansicht. Nach der Datei fragt ein kleiner Dialog die **Zielbreite** (Voreinstellung 10 mm). GreenGemCut schreibt `name.grcode` neben die `.asc`-Datei – existiert sie schon, fragt es vor dem Überschreiben – und öffnet die neue Datei im Editor. Der Bericht der Umwandlung erscheint als Benachrichtigung, Fehler als Fehlermeldung.
- **Auf der Kommandozeile:** `greencode import entwurf.asc [--out <verzeichnis>] [--width <mm>] [--force]`. Ohne `--force` wird eine vorhandene `.grcode`-Datei nicht überschrieben.

**Übernommen werden:** die Facettenebenen mit Winkel und Indexpositionen (bei Symmetrie eine Indexposition je Umlauf), die Symmetrie (`y`), wenn jede Ebene aus ganzen Umläufen besteht, die Zähnezahl (`g`), der Steinname (erste `H`-Zeile; weitere `H`- und `F`-Zeilen als `notes`), das Material aus der Brechzahl (`I`), wenn genau ein Material passt (sonst ein Kommentar mit den Kandidaten), `G`-Anweisungen als Kommentar an der Facette und Vorformen: Ebenen, die später ganz weggeschliffen werden, bekommen `preform`.

**Warum die Facetten als `depth` stehen:** GemCad beschreibt jede Ebene durch ihren Abstand vom Mittelpunkt, nicht durch einen Treffpunkt. Die Umwandlung rechnet diese Abstände auf die Zielbreite um, bezieht sie auf die Unterkante der Rondiste (dort liegt in Greencode die Höhe 0) und schreibt sie als `depth`. Der Stein wird so genauso geschnitten wie in GemCad; die Treffpunkte ergeben sich daraus. Zur Kontrolle übersetzt GreenGemCut das Ergebnis und vergleicht Volumen und Facettenzahlen mit dem GemCad-Entwurf; weicht etwas ab, steht es im Bericht.

**Was entfällt:** die Kalette (0° im Pavillon) – Greencode 0.1 kennt außer der Tafel keine 0°-Facetten. Der Bezugswinkel der Teilscheibe in der `g`-Zeile wird nicht übernommen; in Greencode liegt Index 0 immer in Längsrichtung (x). Ebenen mit einer Bruchzahl als Index entfallen ebenfalls. Zu allem steht ein Hinweis im Bericht.

**Formatquelle:** Das `.asc`-Format ist öffentlich dokumentiert (GemCad-Handbuch 2002, S. 21). GreenGemCut importiert nur über offen dokumentierte Formate – siehe [Projektplan Abschnitt 1.2](projektplan.md). GemCad ist ein eigenständiges Programm eines anderen Herstellers; GreenGemCut ist mit ihm nicht verbunden und nennt den Namen nur, um das Dateiformat zu bezeichnen.

**Rechte an fremden Entwürfen:** GreenGemCut liest nur das Dateiformat und liefert selbst keine fremden Entwürfe mit. Schliffentwürfe anderer Designer können urheberrechtlich geschützt sein, als Design eingetragen oder patentiert. Beim Schleifen zu privaten, nicht gewerblichen Zwecken greifen diese Rechte in der Regel nicht. Wer nach einem fremden Entwurf gewerblich schleift oder die umgewandelte Datei weitergibt, hält sich an die Bedingungen des Designers. Kopf- und Fußzeilen der `.asc`-Datei, in denen oft Designer und Copyright stehen, bleiben deshalb als `notes` erhalten und erscheinen auf der Schleifanleitung. Den Designer kannst du zusätzlich mit `designer` angeben.

**Fremde Dateien:** Die Umwandlung nimmt nur Teilscheiben mit 2 bis 1000 Zähnen und höchstens 2000 Facetten an. Echte Entwürfe liegen weit darunter; die Grenze schützt die IDE vor präparierten Dateien, die sonst den Speicher füllen würden.

## 9. Schleifanleitung drucken

**In der IDE:** Rechtsklick auf die `.grcode`-Datei (im Editor oder in der Projektansicht) bzw. Menü *Tools › Schleifanleitung drucken …*. GreenGemCut speichert das Skript, schreibt `mein-stein.anleitung.html` neben die Datei und öffnet sie im Browser. Dort mit **Strg+P** auf A4 drucken und ausgedruckt an die Maschine mitnehmen.

Oben auf der Seite stehen – falls im Skript angegeben – `designer` und `date` als Zeile „Entwurf: …“ unter dem Steinnamen sowie die `notes` als eigene Absätze unter „Hinweise“ vor der Tabelle.

**Auf der Kommandozeile:**

```bash
greencode build mein-stein.grcode --export anleitung      # druckbare HTML-Seite
greencode build mein-stein.grcode --export anleitung-md   # als Markdown
```

Es entsteht `mein-stein.anleitung.html` – eine eigenständige Seite, die nichts aus dem Internet lädt: oben das Bild der vier Ansichten (Krone, Seite, Pavillon, Perspektive), darunter eine Tabelle, die du direkt als PDF drucken kannst. Jede Zeile ist eine Facettenzeile des Skripts in **Schleifreihenfolge**: Nr., Etage, Facette, Winkel, alle Indexpositionen, Schnittvorgabe und Anzahl der Facetten. Eine mattierte Facette steht als „mattiert – nicht polieren“, und unter der Tabelle steht der Hinweis, welche Facetten du nach dem Vorpolieren nicht polieren darfst. Darunter stehen die Maße des Steins. Mit `anleitung-md` entsteht statt der HTML-Seite `mein-stein.anleitung.md` – dieselbe Tabelle als Markdown.

So liest du die Tabelle an der Maschine: Winkel und Index stellst du an der Maschine ein, die Schnittvorgabe sagt, wie tief du schleifst (`bis zur Mitte`, `bis zur Rondiste`, `Abstand … mm zur Steinmitte`, `… mm unter/über der Rondiste`, `Treffpunkt …`, `Tafel … % der Breite`).

## 10. Schliffe mit Git/GitHub teilen

Steht das Projekt unter Git-Versionsverwaltung, legt GreenGemCut neben jeder gespeicherten `.grcode`-Datei automatisch ein Bild des fertigen Steins: `mein-stein.png` – realistische Perspektive, 800 × 800, weißer Hintergrund. Im PNG-Metadatenfeld `GreenGemCut-Skript-SHA256` steht der Hash des Skripts; daran erkennt GreenGemCut, ob das Bild erneuert werden muss. Eine neue PNG-Datei wird automatisch in die Versionsverwaltung aufgenommen (ohne Rückfrage).

Beim Commit gibt es im Dialog das Häkchen **„Bilder der Schliffe aktualisieren“** (Standard: an, pro Projekt gespeichert). Ist es gesetzt, wird das Bild jeder committeten `.grcode`-Datei vor dem Commit neu gerendert; liegt das geänderte Bild nicht im Commit, erscheint der Hinweis, es mit auszuwählen – du kannst aber trotzdem committen.

**Ablauf mit Git:** Projekt unter Versionsverwaltung stellen (*VCS › Enable Version Control Integration …* oder `git init` im Terminal), `.grcode`-Datei speichern – nach zwei Sekunden Ruhepause entsteht das Bild – Commit ausführen und das PNG mit auswählen, dann Push.

**Ablauf mit GitHub:** GreenGemCut bringt das GitHub-Plugin der Plattform mit. Die Anmeldung läuft **nur mit Token** – nicht über den Browser und einen Server von JetBrains (`account.jetbrains.com`).

1. **Token auf github.com anlegen:** *Settings › Developer settings › Personal access tokens › Fine-grained tokens › Generate new token*. Nur das eine Repository auswählen, Rechte **Contents: Read and write** und **Metadata: Read** – nichts weiter.
2. **In GreenGemCut eintragen:** *Settings › Version Control › GitHub › + › Log In with Token…* – Token eingeben, fertig.
3. **Projekt teilen:** *Git › GitHub › Share Project on GitHub* (Menü *VCS* bzw. *Git*), Repository-Namen wählen, Create – danach ganz normal Push.

Den Token wie ein Passwort behandeln: nie in Dateien des Projekts speichern, nicht weitergeben, bei Verdacht neu erzeugen und das alte löschen. Pull Requests lassen sich danach im Werkzeugfenster *Pull Requests* der IDE ansehen und bearbeiten.

**Fotos von Rohsteinen bleiben standardmäßig lokal:** Im Steinordner (`rohsteine/<name>/`) legt GreenGemCut eine `.gitignore` an, die Fotos und Kontrollbilder vom Commit ausschließt – geteilt wird nur das Rohsteinmodell (`*.rough.json`). Beim Empfang vom Handy und beim Kopieren im Assistenten werden die Fotos außerdem ohne EXIF/XMP gespeichert, also ohne Aufnahmeort. Wer die Fotos doch teilen will, löscht die `.gitignore` im Steinordner.

## 11. Kommandozeile

Aus dem Terminal (Ausgabe von `greencode --help`):

```text
Aufruf: greencode <befehl> [optionen]

Befehle:
  check <datei>                 Greencode-Skript prüfen
  build <datei> [optionen]      Skript prüfen, Stein berechnen und exportieren
    --export, -e <formate>      html, json, obj, stl, png, anleitung, anleitung-md (kommagetrennt; Standard: html)
    --out, -o <verzeichnis>     Zielverzeichnis (Standard: neben der Datei)
  import <datei.asc> [optionen] GemCad-.asc-Datei in Greencode umwandeln
    --out, -o <verzeichnis>     Zielverzeichnis (Standard: neben der Datei)
    --width <mm>                Zielbreite des Steins in mm (Standard: 10)
    --force                     Vorhandene .grcode-Datei überschreiben

Vom Rohstein zum Schliff:
  scanbogen [--out <datei.pdf>] Scanbogen zum Ausdrucken schreiben (Standard: scanbogen.pdf)
  scan <fotoordner> [optionen]  Rohstein aus Handyfotos auf dem Scanbogen berechnen
    --out, -o <datei>           Zieldatei (Standard: <ordner>.rough.json neben dem Ordner)
    --name <text>               Name des Rohsteins (Standard: Name des Ordners)
    --linie <mm>                gemessene Länge der 150-mm-Linie, falls der Drucker skaliert hat
    --dop <mm>                  Durchmesser des Dops (hilft beim Finden und dient als Kontrolle)
    --kitt <mm>                 Kittgrenze über dem Ende des Dop-Schafts (Standard: 3)
    --kontrolle <verzeichnis>   Kontrollbilder mit erkannten Umrissen schreiben
  optimize <rohstein> --material <material> [optionen]
                                besten Schliff suchen und als Greencode speichern;
                                Rohstein als .rough.json (aus scan) oder .stl
    --out, -o <verzeichnis>     Zielverzeichnis (Standard: neben dem Rohstein)
    --familien <liste>          rund, brillant, oval, kissen, treppe (Standard: alle)
    --toleranz <prozent>        so viel weniger Licht als der beste Schliff ist erlaubt,
                                wenn der Stein dafür schwerer wird (Standard: 5)
    --abstand <mm>              Sicherheitsabstand zur Oberfläche des Rohsteins (Standard: 0,25)
    --dop-seite krone|pavillon  welche Seite am Dop sitzt (Standard: krone)
    --alle                      alle Vorschläge speichern, nicht nur den empfohlenen

Optionen:
  --help, -h                    Diese Hilfe anzeigen
  --version                     Version anzeigen
  --lang de|en                  Sprache wählen (Standard: Systemsprache)

Greencode-Dateien haben die Endung .grcode.
Die HTML-Datei zeigt den Stein in 3D und lässt sich in jedem Browser öffnen;
das PNG-Bild zeigt Krone, Seite, Pavillon und Perspektive.
Schleifanleitung: „anleitung“ schreibt eine druckbare HTML-Seite (A4, im Browser mit Strg+P)
mit Bild der vier Ansichten, „anleitung-md“ dieselbe Tabelle als Markdown.
```

Die Formate von `build`: `html` (3D-Ansicht im Browser, eigenständig, ohne Internet), `json` (Maschinendaten), `obj`/`stl` (3D-Modelle für CAD und 3D-Druck), `png` (Bild mit Krone, Seite, Pavillon und Perspektive), `anleitung` (druckbare HTML-Seite mit Bild, siehe Abschnitt 9), `anleitung-md` (Schleifanleitung als Markdown).

**Sprache:** Mit `--lang de|en` (an beliebiger Stelle im Aufruf) stellt die Kommandozeile die Sprache um, z. B. `greencode --lang en --help`. Ohne `--lang` gilt die Systemsprache. Alle Befehle und Optionen gibt es auch auf Englisch – die deutschen Namen bleiben gültig: `scanbogen` = `scan-sheet`, `--linie` = `--line`, `--kitt` = `--wax`, `--kontrolle` = `--check-images`, `--familien` = `--families`, `--toleranz` = `--tolerance`, `--abstand` = `--margin`, `--dop-seite` = `--dop-side` (`krone`/`pavillon` = `crown`/`pavilion`), `--alle` = `--all`, `--export anleitung`/`anleitung-md` = `guide`/`guide-md`. Die Schliff-Familien heißen auf Englisch `round`, `brilliant`, `oval`, `cushion`, `step`. Dateinamen folgen dem Namen, mit dem das Format gewählt wurde (`guide` → `.guide.html`, voreingestellte Scanbogen-Datei auf Englisch `scan-sheet.pdf`); die HTML-Ansicht bekommt `<html lang="en">` und englische Texte.

## 12. Häufige Meldungen und was zu tun ist

Die Meldungen haben einen Code `GC-…`; die vollständigen Listen stehen in der [Spezifikation, Abschnitt 12](spec/greencode-0.1.md#12-meldungen).

| Code | Meldung (Kurzform) | Was tun |
|---|---|---|
| GC-E032 | `gear` fehlt | Zeile `gear 96` ergänzen (Teilscheibe der Maschine) |
| GC-E036 | `outline` fehlt | Umriss ergänzen, z. B. `outline round 10 mm` |
| GC-E040 | Unbekanntes Material (mit Vorschlag) | Schreibfehler korrigieren oder Material aus der Liste wählen |
| GC-E011 | Unbekannte Angabe im Stein | Schlüsselwort prüfen (z. B. `material`, `gear`, `symmetry`, `outline`, `girdle`, `designer`, `date`, `notes`) |
| GC-E029 | Zeichenkette fehlt nach `designer`, `date` oder `notes` | Text in Anführungszeichen ergänzen, z. B. `designer "Name"` |
| GC-E031 | Steinangabe doppelt (außer `notes`) | Nur die erste Angabe gilt; die doppelte Zeile entfernen |
| GC-E056 | Datum nicht als `JJJJ`, `JJJJ-MM` oder `JJJJ-MM-TT` bzw. unmöglicher Tag | Datum korrigieren, z. B. `date "2026-12-12"` |
| GC-E058 | Bei `pear`/`marquise` Länge nicht größer als Breite | Maße tauschen, z. B. `outline pear 12 x 8 mm` |
| GC-E057 | `preform` in einer Tafelzeile | `preform` aus der Tafelzeile entfernen |
| GC-W005 | `preform` und `frosted` zusammen | `frosted` von der Vorform-Zeile entfernen (wirkungslos) |
| GC-W013 | Vorform im fertigen Stein noch sichtbar | Spätere Facette so anpassen, dass die Vorform ganz weggeschliffen wird |
| GC-W011 | Facette wird später vollständig abgetragen | Meist gewollt → Zeile als `preform` kennzeichnen, sonst Facette anpassen |
| GC-E043 | Winkel nicht zwischen 0° und 90° | Winkel korrigieren |
| GC-E045 | Index außerhalb der Teilscheibe | Index zwischen 1 und `gear` wählen |
| GC-E041 | Facettenname doppelt | Jede Facette nur einmal vergeben |
| GC-E050 | `meet` nennt unbekannte oder spätere Facette | Namen korrigieren; die Facette muss davor definiert sein |
| GC-E060 / GC-E061 | Treffpunkt nicht bestimmbar | Andere Schnittvorgabe wählen (`center`, `girdle`, `level`) oder Winkel anpassen |
| GC-W020 | Pavillonwinkel unter dem kritischen Winkel | Winkel erhöhen, sonst wird der Stein an der Stelle dunkel (Fenster) |
| GC-W001 | Kein Material angegeben | `material` ergänzen, sonst fehlen Gewicht und Materialprüfungen |

## 13. Grenzen und Haftung

GreenGemCut berechnet Schliffvorschläge aus einem Modell des Rohsteins bzw. des Skripts. Es ersetzt nicht das fachliche Urteil: **Miss Maße und Lage am Dop vor dem Schleifen am Stein nach.** Die Rohstein-Funktion aus Fotos wurde noch nicht mit echten Steinen geprüft. Für Schäden an Steinen übernimmt das Projekt keine Haftung (Abschnitte 7 und 8 der [Lizenz](../LICENSE)). Details zu Lizenzen, Datenschutz und Marken stehen im [README](../README.md).

## 14. Sprache umstellen

GreenGemCut gibt es auf Deutsch und auf Englisch. Die Sprache stellst du wie bei IntelliJ IDEA um: *Settings › Appearance & Behavior › System Settings › Language and Region* – dort steht neben Englisch **Deutsch** zur Wahl. Nach einem Neustart der IDE sind alle Texte von GreenGemCut deutsch; die Menüs der Plattform selbst (*File*, *Edit*, …) bleiben englisch, solange dort Englisch eingestellt ist. In *Settings › Plugins › Installed* steht dafür das eigene Plugin **„GreenGemCut Deutsch“**; schaltest du es ab, läuft GreenGemCut auf Englisch.

Läuft die IDE auf einem Rechner mit deutscher Systemsprache zum ersten Mal auf Englisch, zeigt GreenGemCut einmalig eine Benachrichtigung: „GreenGemCut gibt es auch auf Deutsch.“ mit den Knöpfen **Auf Deutsch umstellen …** (öffnet die Seite *Language and Region*; dort „Deutsch“ wählen, die IDE bietet dann den Neustart an) und **Englisch behalten**.

Die Kommandozeile hat eine eigene Spracheinstellung (`--lang de` bzw. `--lang en`), siehe Abschnitt 11.
