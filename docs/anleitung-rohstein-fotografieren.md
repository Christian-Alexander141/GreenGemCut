# Anleitung: Rohstein fotografieren und Schliff vorschlagen lassen

> *English:* [Photographing the rough stone](en/photographing-rough-stones.md)

Mit dieser Anleitung entsteht aus 20–40 Handyfotos ein 3D-Modell des Rohsteins. GreenGemCut sucht dann den Schliff mit der besten Lichtleistung, der in den Stein passt, und speichert ihn als Greencode-Datei.

**Du brauchst:**

- einen Drucker,
- ein Handy,
- den Rohstein, schon **auf den Dop gekittet**,
- etwas, das den Dop senkrecht hält: einen Dop-Ständer, einen Holzklotz mit Bohrung oder Knete,
- einen hellen Karton als Hintergrund,
- eine Schieblehre (empfohlen).

---

## 1. Scanbogen drucken

- **In der IDE:** Menü *Tools › Rohstein › Scanbogen drucken …*
- **Auf der Kommandozeile:** `greencode scanbogen`

So druckst du:

1. In **Originalgröße** drucken: „100 %“ oder „Tatsächliche Größe“. Nicht „An Seite anpassen“ wählen.
2. Die Linie unten auf dem Bogen mit der Schieblehre nachmessen. Sie muss 150 mm lang sein.
3. Weicht sie ab, notiere den gemessenen Wert. Du gibst ihn beim Einlesen an, dann rechnet GreenGemCut die Maße richtig.

Den Bogen kannst du immer wieder verwenden. Er muss flach liegen und darf nicht geknickt sein.

## 2. Aufbau

```
            heller Karton (Hintergrund)
            ┌───────────────────────┐
            │                       │
            │          ◆  ← Stein   │
            │          │  ← Dop     │
            │         ▐█▌ ← Ständer │
   ─────────┴──────[ Scanbogen ]────┴─────────
```

1. Den Scanbogen flach auf den Tisch legen.
2. Den Dop **senkrecht** auf das Kreuz in der Mitte stellen. Leichte Schräglagen misst GreenGemCut mit, sie schaden nicht.
3. Der Stein soll **4–8 cm über dem Papier** stehen.
4. Die **Markierung am Dop** zum Pfeil „0°“ drehen. Hat dein Dop keine Markierung, mach einen Strich mit einem wasserfesten Stift. Die Vorschläge geben später an, auf welchen Index der Teilscheibe diese Markierung zeigen soll.
5. Hinter dem Bogen einen **hellen, gleichmäßigen Hintergrund** aufstellen, zum Beispiel weißen Karton oder ein Tablet mit weißem Bild.
6. Für **gleichmäßiges Licht** sorgen: Tageslicht oder zwei Lampen von der Seite. Harte Schatten und Spiegelungen vermeiden.
7. Die freie Fläche um das Kreuz frei lassen.

Der Kitt sollte als **Kegel** zum Dop hin auslaufen, nicht als flacher Rand. Unter einem überstehenden Rand kann die Kamera nicht sehen.

## 3. Fotografieren

Mach **20–40 Fotos rund um den Stein**. Am einfachsten drehst du den Bogen samt Dop schrittweise und lässt Handy und Hintergrund stehen. Das Handy kann dabei auf einem Bücherstapel liegen.

| Höhe des Handys | Anzahl | Was hinter dem Stein zu sehen ist |
|---|---|---|
| **flach**: 10–20° über dem Stein, also etwa auf Steinhöhe | 10–14 | der helle Karton |
| **steil**: 50–70° über dem Stein | 10–14 | die freie Fläche des Bogens |
| **von oben**: fast senkrecht | 3–6 | Bogen |

**Höhen zwischen 25° und 45° vermeiden.** Dann liegen die schwarzen Markierungen genau hinter dem Stein und stören den Umriss.

Für jedes Foto gilt:

- **Mindestens 6 Markierungen ganz im Bild**: nicht abgeschnitten, nicht verdeckt.
- **Der Stein ganz im Bild und scharf.** Tippe auf dem Display auf den Stein, damit die Kamera auf ihn scharf stellt.
- Abstand etwa **15–25 cm**.
- **Nicht zoomen**, immer dieselbe Kamera des Handys verwenden. Kein Porträtmodus, keine Filter.
- Hoch- und Querformat nicht mischen.

**Fotos übertragen – am einfachsten direkt vom Handy:** Im Schliff-Assistenten auf der Seite **Fotos** auf **Handy verbinden** klicken. Der Assistent zeigt einen **QR-Code** und darunter die **Adresse** an. Scanne den QR-Code mit dem Handy oder tippe die Adresse im Browser des Handys ein. Handy und Rechner müssen im **gleichen WLAN** sein (Windows fragt beim ersten Mal nach der Firewall: „Private Netzwerke“ erlauben). Jedes Foto landet sofort im Stein-Ordner (`rohsteine/<name>/`) und wird geprüft; der Empfang endet, wenn du die Seite verlässt oder den Assistenten schließt. Nichts wird ins Internet übertragen ([Datenschutz](datenschutz.md), [ADR 0016](adr/0016-fotos-vom-handy-ueber-das-heimnetz.md)). Gespeichert werden die Fotos **ohne EXIF/XMP**, also ohne Aufnahmeort; der Rechner entfernt diese Angaben beim Empfang. Die Übertragung ist nicht verschlüsselt: In einem fremden WLAN die Fotos besser per USB-Kabel kopieren.

**Alternativ wie bisher:** Lege für jeden Stein einen eigenen Ordner an, zum Beispiel `rohsteine/turmalin-01/` im Schliffprojekt. Kopiere die Fotos per USB-Kabel oder Cloud-Ordner dorthin. GreenGemCut liest **JPEG und PNG**. iPhones speichern standardmäßig im Format HEIC. Stelle dort vorher *Einstellungen › Kamera › Formate › Maximale Kompatibilität* ein.

## 4. Rohstein berechnen

- **In der IDE:** Rechtsklick auf den Fotoordner › *Rohstein aus Fotos …*
- **Auf der Kommandozeile:**

  ```bash
  greencode scan rohsteine/turmalin-01 --dop 6 --kontrolle rohsteine/turmalin-01/kontrolle
  ```

Die Angaben:

| Angabe | Bedeutung |
|---|---|
| Gemessene Prüflinie | Die Länge der 150-mm-Linie, falls der Drucker skaliert hat (`--linie 149,5`) |
| Dop-Durchmesser | Freiwillig. Hilft, den Dop zu finden, und prüft den Maßstab (`--dop 6`) |
| Kittgrenze | Ab welcher Höhe über dem Ende des blanken Dops der Stein genutzt werden darf. Standard: 3 mm (`--kitt 3`) |

Die Berechnung dauert je nach Rechner und Anzahl der Fotos etwa eine halbe bis zwei Minuten. Danach liegen im Ordner:

- die Rohstein-Datei `turmalin-01.rough.json`,
- im Unterordner `kontrolle` ein Kontrollbild je Foto.

## 5. Kontrollieren

Schau dir einige Kontrollbilder an, vor allem flache und steile:

- **Grün** ist der Umriss des berechneten Modells. Er muss eng am Stein anliegen.
- **Orange** ist der Umriss, den GreenGemCut im Foto erkannt hat.
- **Blau** sind die Dop-Achse und der Ring der Kittgrenze. Der Ring muss **oberhalb des Kitts** liegen. Liegt er im Kitt, berechne den Stein mit einer größeren Kittgrenze neu.

Die Meldung nach dem Einlesen nennt:

- wie viele Fotos verwendet wurden,
- den mittleren Fehler (gut: unter 1 Pixel),
- die Maße über der Kittgrenze,
- den gemessenen Dop-Durchmesser.

**Vergleiche den Dop-Durchmesser mit der Schieblehre.** Weicht er um mehr als etwa 0,1 mm ab, stimmt der Maßstab nicht. Prüfe dann die Prüflinie und die Fotos.

## 6. Schliff vorschlagen lassen

- **In der IDE:** Rechtsklick auf die `.rough.json`-Datei › *Schliff für Rohstein vorschlagen …*. Nach dem Einlesen geht es auch direkt über die Meldung.
- **Auf der Kommandozeile:**

  ```bash
  greencode optimize rohsteine/turmalin-01/turmalin-01.rough.json --material tourmaline
  ```

Wähle Material und Schliff-Familien. Zwei Einstellungen bestimmen das Ergebnis:

- **Licht-Toleranz** (Standard 5 %): Die Lichtleistung geht vor dem Gewicht. Von allen Schliffen, die höchstens so viel dunkler sind als der hellste, wird der **schwerste** empfohlen.
- **Sicherheitsabstand** (Standard 0,25 mm): So viel Material bleibt mindestens zwischen dem fertigen Stein und der Oberfläche des Rohsteins.

Die Liste zeigt den empfohlenen Schliff (→) und den besten jeder anderen Familie, jeweils mit Lichtleistung, Gewicht und Ausbeute. *Speichern und öffnen* legt den Schliff als `.grcode`-Datei neben den Rohstein. Oben in der Datei steht:

- **Markierung am Dop:** auf welchen Index der Teilscheibe die Markierung zeigen soll,
- **Höhen über der Kittgrenze** von Tafel, Rondiste und Kalette.

Danach ist es ein normales Greencode-Skript: Du kannst es ändern, prüfen und im Werkzeugfenster „Edelstein“ ansehen.

## Grenzen

- **Mulden und Einbuchtungen** sieht man in keinem Umriss. Das Modell füllt sie auf. Kleine Mulden fängt der Sicherheitsabstand ab. Bei großen Mulden ist der Vorschlag zu groß: Prüfe dann selbst, ob der Schliff passt.
- **Völlig klare Steine ohne dunklen Rand** sind schwer vom Hintergrund zu trennen. Ein dunklerer Hintergrund hilft dann nicht, besser ist seitliches Licht, das die Kanten betont. Prüfe die Kontrollbilder besonders genau.
- **Einschlüsse, Risse, Farbzonen und die Kristallachse** erkennt GreenGemCut auf den Fotos nicht. Sie musst du selbst berücksichtigen.
- Die Lichtleistung bewertet bisher nur die **Helligkeit**, nicht Feuer und Szintillation. Die Rangfolge ist ein Vorschlag, keine Garantie.
