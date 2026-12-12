# Konzept: Vom Rohstein zum Schliff

Stand: 12.12.2026 – umgesetzt bis R5; die Prüfung mit echten Steinen wird übersprungen (siehe [Stand der Umsetzung](#stand-der-umsetzung))

GreenGemCut soll für einen gegebenen Rohstein selbst den besten Schliff finden und als Greencode-Skript speichern. Ausgangspunkt sind Fotos mit dem Handy. Dieses Dokument beschreibt, wie das gehen kann, wo die Grenzen liegen und in welcher Reihenfolge wir es bauen.

---

## Stand der Umsetzung

Der ganze Ablauf vom Foto bis zum Greencode-Skript ist eingebaut, in der IDE und auf der Kommandozeile. Wie man ihn benutzt, steht in der [Anleitung „Rohstein fotografieren“](anleitung-rohstein-fotografieren.md). Die Entscheidungen stehen in [ADR 0009](adr/0009-rohstein-aus-fotos.md) (Fotos) und [ADR 0010](adr/0010-automatische-schliffsuche.md) (Schliffsuche).

- **Kein eigener Machbarkeitstest (R0):** Auf Wunsch wurde die Fotoerfassung gleich eingebaut.
- **Stattdessen künstliche Fotos:** Automatische Tests rendern einen bekannten Stein auf Dop und Scanbogen aus 26 Richtungen.
  - Maße und Lage der Dop-Achse stimmen auf etwa 0,05 mm, das Volumen auf etwa 1 %.
  - 30 Fotos mit 12 Megapixeln brauchen auf einem Rechner mit 8 Kernen rund 20 Sekunden. Mit wenig Arbeitsspeicher (400 MB) läuft es auch, dauert aber etwa 50 Sekunden.
- **Übersprungen (Entscheidung 12.12.2026):** die Prüfung mit echten Steinen, nachgemessen mit der Schieblehre (Frage R-6 im [Fragenkatalog](fachfragen.md)). Oberfläche und Doku weisen deshalb darauf hin, Maße und Lage am Dop vor dem Schleifen nachzumessen.
- **Aufteilung der Module:** Anders als in Abschnitt 4 geplant, liegt die Bildauswertung in einem eigenen Modul `gem-scan`. So hängt `gem-rough` nicht von BoofCV ab.
- **Noch nicht gebaut:**
  - der Sprachbaustein für Rohstein und Lage im Compiler; die Lage steht vorerst als Kommentar im Skript;
  - die Anzeige des Rohsteins im Emulator;
  - eine Korrektur der Umrisse von Hand;
  - Stufe R6.

---

## 1. Ziel

1. Der Schleifer fotografiert den Rohstein mit dem Handy und überträgt die Bilder auf den Rechner.
2. GreenGemCut berechnet daraus ein 3D-Modell des Rohsteins.
3. GreenGemCut sucht Schliffe, die in den Rohstein passen, und bewertet sie.
4. Der Schleifer bekommt eine kurze Vorschlagsliste mit Vorschau. Den gewählten Vorschlag speichert GreenGemCut als `.grcode`-Datei. Danach ist er ein normaler, bearbeitbarer Schliff.

**Was „bester Schliff“ heißt:** Die **Lichtleistung geht vor dem Gewicht**. Von den Schliffen, die optisch nahe am besten Ergebnis liegen, wird der schwerste vorgeschlagen. Ein schwerer, aber optisch schwacher Stein wird nicht vorgeschlagen. Ein Beispiel dafür ist ein zu flacher Pavillon mit „Fenster“, also durchsichtigen Stellen.

---

## 2. Rohstein erfassen mit dem Handy

### 2.1 Warum ein einzelnes Foto nicht reicht

Ein Foto zeigt den Umriss nur aus einer Richtung. Wie dick der Stein ist und wie er auf der Rückseite aussieht, sieht man darauf nicht. Für ein 3D-Modell braucht es Bilder aus mehreren Richtungen. Mit dem Handy ist das trotzdem einfach: etwa 20–40 Fotos rund um den Stein. Später kann ein kurzes Video die Fotos ersetzen.

### 2.2 Verfahren: Umrisse aus vielen Richtungen

Für Edelsteine ist das robusteste Verfahren, nur die **Umrisse** (Silhouetten) auszuwerten. Verfahren, die Oberflächenmerkmale wiedererkennen, eignen sich schlecht: Rohsteine sind oft durchscheinend, spiegeln und haben wenig Struktur.

1. **Scanbogen:** GreenGemCut druckt einen A4-Bogen mit Markierungen, ähnlich QR-Codes.
   - Auf jedem Foto erkennt das Programm daran, von wo und wie schräg fotografiert wurde.
   - Die Markierungen liefern auch den Maßstab in Millimetern.
2. **Aufbau:**
   - Der Stein sitzt erhöht in der Mitte des Bogens, am besten schon **aufgekittet auf dem Dop** (siehe 2.4).
   - Dahinter liegt ein gleichmäßiger, heller Hintergrund, zum Beispiel ein Tablet mit weißem Bild oder eine Leuchtplatte.
   - Das Gegenlicht lässt auch durchsichtige Steine mit klarem Umriss erscheinen.
3. **Fotografieren:**
   - Den Bogen schrittweise drehen oder mit dem Handy um den Stein herumgehen.
   - Am besten in zwei Höhen: leicht von oben und etwa auf Steinhöhe.
4. **Auswerten:**
   - Je Foto wird der Umriss des Steins bestimmt.
   - Ein Raster aus kleinen Würfeln wird so lange beschnitten, bis nur das übrig bleibt, was in allen Fotos innerhalb des Umrisses liegt (Visual Hull, „Space Carving“).
   - Das Ergebnis ist ein 3D-Modell des Rohsteins in Millimetern.
5. **Kontrolle:**
   - GreenGemCut legt das Modell über die Fotos. Der Schleifer sieht sofort, ob es passt.
   - Falsch erkannte Umrisse lassen sich von Hand korrigieren.

Kosten: ein Ausdruck und das Handy. Ein Stativ oder ein Bücherstapel für das Handy erleichtert die Aufnahme.

**Schnellabschätzung als Einstieg:** ein Foto von oben auf dem Scanbogen plus die Dicke mit der Schieblehre. Daraus entsteht ein grobes Modell. Es reicht für die Frage „lohnt sich der Stein, was kommt ungefähr heraus?“, nicht aber für die genaue Planung.

### 2.3 Grenzen, die wir offen benennen

- **Das Modell ist eher zu groß als zu klein:**
  - Mulden und Einbuchtungen sieht man in keinem Umriss, das Modell füllt sie auf.
  - GreenGemCut rechnet deshalb mit einem einstellbaren Sicherheitsabstand. Vorschlag: 0,2–0,3 mm.
  - Der Schleifer kann bekannte Mulden markieren.
- **Genauigkeit:**
  - Als Ziel streben wir etwa 0,1–0,2 mm an.
  - Ob das erreichbar ist, prüfen wir mit Körpern bekannter Größe, zum Beispiel einer Stahlkugel aus einem Kugellager oder einem Spielwürfel, und mit echten Rohsteinen, die wir mit der Schieblehre nachmessen.
- **Einschlüsse** sind im Umriss nicht zu sehen. Eine spätere Stufe:
  - Der Schleifer markiert einen Einschluss auf zwei oder mehr Fotos mit Gegenlicht.
  - GreenGemCut berechnet daraus die ungefähre Lage im Stein.
  - Der Schliff muss diesen Bereich dann aussparen.
- **Kristallachse und Farbzonen** (wichtig zum Beispiel bei Turmalin und Saphir) erkennt man auf Fotos nicht zuverlässig. Der Schleifer kann die Richtung angeben, wenn er sie kennt.

### 2.4 Die Lage am echten Stein wiederfinden

Der Rechner weiß, wo der Stein im Rohstein liegen soll. Der Schleifer muss diese Lage am echten Stein treffen. Mit dem Dop entlang der Steinachse geht das so:

- Wird der Rohstein **erst aufgekittet und dann fotografiert**, ist die Dop-Achse im Modell bekannt. Der Dop ist auf den Fotos zu sehen, Durchmesser und Richtung lassen sich bestimmen.
- Die Suche hält diese Achse fest. Sie sucht nur noch die Drehung um die Achse, die Höhe und die Größe.
- So lässt sich das Ergebnis direkt an der Maschine umsetzen.
- Wäre eine andere Achse deutlich besser, meldet GreenGemCut das, zum Beispiel mit „mit anderer Achse ca. 20 % schwerer“. Der Schleifer entscheidet dann, ob er neu aufkittet.

Wie Schleifer heute die Lage im Rohstein festlegen, klären wir mit Alex Schmitt (Fragen R-1 bis R-3 im [Fragenkatalog](fachfragen.md)).

---

## 3. Schliff suchen

### 3.1 Schliff-Familien statt freier Formen

Gesucht wird in **Schliff-Familien**: Rundschliff, Brillant, Oval, Kissen, Treppenschliff und weitere. Jede Familie ist eine Vorlage mit Stellschrauben:

- Winkel von Pavillon und Krone,
- Tafelgröße,
- Verhältnis von Länge zu Breite,
- Facettenzahl.

Die Referenzschliffe der Spezifikation sind die ersten Familien. Völlig freie Schliffe zu erfinden, wäre Forschung. Familien mit Parametern entsprechen dem, wie Schleifer arbeiten. Außerdem bleiben die Ergebnisse dann gut lesbar.

### 3.2 Lichtleistung bewerten: Lichtsimulation

Für „Lichtleistung vor Gewicht“ braucht die Suche eine **Lichtsimulation**. Sie ist im Plan schon als Ausbaustufe A4 vorgesehen und wird hier zur Kernfunktion.

- **Raytracing:** Lichtstrahlen werden durch den Stein verfolgt, mit Brechung, Totalreflexion, Teilreflexion an jeder Fläche und Dispersion. Brechungsindex und Dispersion stehen bereits in der Materialdatenbank.
- **Aufwand:** Bei konvexen Steinen ist das überschaubar. Ein Strahl verlässt den Stein immer an genau einer Facette.
- **Kennzahlen** (Entwurf, genaue Definition mit Alex und aus der Fachliteratur):
  - Lichtrückgabe: Anteil des Lichts, das von oben einfällt und zum Betrachter zurückkommt, über einen Bereich von Kippwinkeln gemittelt.
  - Fenster und dunkle Zonen: Bereiche, durch die man hindurchsieht oder die schwarz bleiben.
  - Feuer: Aufspaltung in Spektralfarben.
- **Darstellung:** Das Werkzeugfenster „Edelstein“ bekommt eine Ansicht, die zeigt, wo der Stein hell, dunkel oder durchsichtig ist.

**Wichtige Eigenschaft:** Die Lichtleistung hängt von Winkeln und Proportionen ab, nicht von der Größe. Ein Stein mit denselben Proportionen leuchtet groß wie klein gleich. Das trennt die Suche in zwei Teile.

### 3.3 Zweistufige Suche

1. **Gute Proportionen je Material und Familie:**
   - Die Lichtsimulation bewertet viele Parametersätze einer Familie.
   - Das Ergebnis ist eine Karte: Welche Winkel und Proportionen leuchten in Quarz, Beryll und so weiter gut?
   - Das hängt nicht vom Rohstein ab. Es wird einmal berechnet und gespeichert.
2. **Einpassen in den Rohstein:**
   - Für jeden Parametersatz aus dem guten Bereich wird die größte Version berechnet, die in den Rohstein passt (Abschnitt 3.4).
3. **Auswahl:**
   - Von allen Kandidaten, deren Lichtleistung höchstens wenige Prozent unter der besten liegt (einstellbar, Vorschlag 5 %), werden die schwersten vorgeschlagen.

### 3.4 Einpassen: ein lineares Programm

Stein und Rohstein werden als konvexe Körper behandelt. Für eine Mulde im Rohstein siehe 2.3.

**Bei fester Ausrichtung ist die Aufgabe ein lineares Programm.** Der Stein liegt genau dann im Rohstein, wenn alle seine Ecken innerhalb aller Begrenzungsebenen des Rohsteins liegen. Diese Bedingungen sind linear in der Größe des Steins und seiner Verschiebung. Das sind 4 Unbekannte. Gesucht ist die größte Größe, die alle Bedingungen erfüllt.

- Ein solches Problem löst ein Rechner exakt und in Millisekunden.
- Die Ausrichtung wird außen herum gesucht. Bei festgehaltener Dop-Achse ist das nur die Drehung um die Achse, sonst einige Tausend Richtungen mit anschließender Verfeinerung.
- Der Sicherheitsabstand aus 2.3 wird berücksichtigt, indem der Rohstein vorher entsprechend verkleinert wird.

### 3.5 Ergebnis

- **Vorschlagsliste:** 3–5 Vorschläge mit Familie, Lichtleistung, Gewicht in Karat, Ausbeute und Maßen. Die Vorschau zeigt den Stein im durchsichtigen Rohstein.
- **Übernehmen:** GreenGemCut schreibt ein `.grcode`-Skript und öffnet es.
  - In Kommentaren stehen Rohstein, Bewertung, Ausbeute und das Datum der Berechnung.
  - Ein neuer Sprachbaustein verweist auf den Rohstein und legt die Lage des Steins darin fest (Greencode 0.2, Abschnitt 4).
- **Weiterarbeiten:** Das Skript lässt sich danach von Hand ändern. Der Compiler prüft bei jeder Änderung, ob der Stein noch in den Rohstein passt, und zeigt Ausbeute und Lichtleistung an.

---

## 4. Einbau in GreenGemCut

| Teil | Inhalt | Hängt ab von |
|---|---|---|
| `gem-rough` (neu) | Datenmodell Rohstein; Import aus STL; Sicherheitsabstand | gem-geometry |
| `gem-scan` (neu) | Import aus Fotos: Scanbogen, Kalibrierung, Umrisse, Visual Hull, Dop-Achse | gem-rough, BoofCV |
| `gem-optics` (neu) | Lichtsimulation und Kennzahlen | gem-geometry, gem-materials |
| `gem-optimizer` (neu) | Schliff-Familien mit Parametern, Einpassen, zweistufige Suche, Erzeugen des Skripts | compiler, gem-rough, gem-optics |
| `greencode-compiler` | Neuer Sprachbaustein für Rohstein und Lage, Prüfung „passt hinein“, Ausbeute | gem-rough |
| `gem-viewer` | Rohstein durchsichtig um den Stein, Ansicht der Lichtleistung | – |
| `greencode-cli` | `greencode scanbogen`, `greencode scan fotos/`, `greencode optimize rohstein.rough.json --material quartz` | alle Kernmodule |
| `intellij-plugin` | Assistenten „Neuer Rohstein aus Fotos …“ und „Schliff für Rohstein vorschlagen …“; die Rechnung läuft im Hintergrund mit Fortschrittsanzeige | alle Kernmodule |

- Alle Kernmodule bleiben ohne IntelliJ-Abhängigkeit ([ADR 0001](adr/0001-kern-ohne-intellij-abhaengigkeit.md)).
- **Bildauswertung:**
  - Kandidat ist [BoofCV](https://github.com/lessthanoptimal/BoofCV): reines Java, Apache-2.0-Lizenz, erkennt Markierungen nach Art von ArUco.
  - Damit braucht die IDE keine nativen Bibliotheken je Betriebssystem.
  - Umgesetzt mit BoofCV 1.6.0, siehe [ADR 0009](adr/0009-rohstein-aus-fotos.md).
- **Fotos statt Video:** Videos brauchen einen Video-Decoder, also eine native Bibliothek. Deshalb kommen zuerst Fotos.
- **Übertragung vom Handy:** Die Fotos kommen auf dem üblichen Weg auf den Rechner, etwa per USB-Kabel oder Cloud-Ordner. Eine eigene Handy-App ist nicht nötig. Sie passt auch nicht zum Ziel einer lokalen Anwendung ohne Webdienst.
- **Rohsteine im Schliffprojekt:** Jeder Rohstein bekommt einen eigenen Ordner, zum Beispiel `rohsteine/turmalin-01/`, mit Fotos, Modell und Angaben (Material, Gewicht, Notizen).

---

## 5. Stufen

Jede Stufe ist für sich nützlich. Die Reihenfolge folgt dem Grundsatz „größtes Risiko zuerst“: Die Erfassung per Foto ist der unsicherste Teil und wird zuerst mit echten Steinen erprobt.

| Stufe | Inhalt | Nutzen allein | Aufwand | Stand |
|---|---|---|---|---|
| R0 – Machbarkeitstest Fotos | Prototyp: Scanbogen, 20–40 Fotos von 3–5 echten Rohsteinen und von Testkörpern, Umrisse, Space Carving, Vergleich mit der Schieblehre | Klärt, ob die Erfassung per Handy genau genug ist | 1–2 Wochen | übersprungen; künstliche Fotos statt echter, echte Steine ausstehend |
| R1 – Rohstein im Projekt | Datenmodell, Import STL/OBJ, Anzeige im Emulator, Prüfung „passt hinein“, Ausbeute | Eigene Entwürfe gegen den Rohstein prüfen | 1–2 Wochen | teilweise: Datenmodell, STL, Prüfung im Optimierer; Emulator und Compiler fehlen |
| R2 – Einpassen | Lineares Programm, Suche der Ausrichtung, Dop-Achse festhalten | „Wie groß wird dieser Schliff aus diesem Stein?“ | 1–2 Wochen | erledigt |
| R3 – Lichtsimulation | Raytracer, Kennzahlen, Ansicht im Werkzeugfenster (bisher A4) | Lichtleistung eigener Entwürfe sehen | 3–4 Wochen | Raytracer erledigt; Ansicht im Werkzeugfenster fehlt |
| R4 – Automatische Schliffsuche | Familien, zweistufige Suche, Vorschlagsliste, Skript speichern | Das eigentliche Ziel | 2–3 Wochen | erledigt |
| R5 – Rohstein aus Fotos im Produkt | Assistent im Plugin, Kontrolle und Korrektur der Umrisse, Sicherheitsabstand | Ganzer Ablauf ohne Zusatzgeräte | 2–3 Wochen | erledigt, außer der Korrektur der Umrisse von Hand |
| R6 – Einschlüsse, Kristallachse, Video | Einschlüsse markieren und aussparen, Achse vorgeben, Video statt Fotos | Für schwierige Steine | offen | offen |

R1 bis R4 lassen sich mit künstlichen Rohsteinen (STL) entwickeln und testen, unabhängig davon, wie die Fotoerfassung ausgeht.

---

## 6. Offene Punkte

- **Reihenfolge zum MVP:** entschieden am 12.12.2026 – die Rohstein-Optimierung kommt mit Release 0.1, ohne vorherige Prüfung mit echten Steinen, und wird um Paket 5 des [Projektplans](projektplan.md) erweitert.
- **Kennzahlen der Lichtleistung:** genaue Definition und Gewichtung, abgestimmt mit Alex Schmitt und der Fachliteratur.
- **Farbe:** Bei dunklen Steinen hängt die Farbe von der Weglänge des Lichts ab, also auch von Größe und Tiefe. Das bildet das erste Modell nicht ab.
- **Testmaterial:** Für die Prüfung mit echten Steinen brauchen wir 3–5 Rohsteine verschiedener Art (klar, durchscheinend, dunkel) mit von Hand gemessenen Maßen.
