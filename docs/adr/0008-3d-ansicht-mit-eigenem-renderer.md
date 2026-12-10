# 0008 – 3D-Ansicht in der IDE mit eigenem Java2D-Renderer

Status: angenommen
Datum: 2026-12-10

## Kontext

[ADR 0007](0007-eigene-ide-auf-intellij-platform.md) hat offen gelassen, wie der Schliff-Emulator den Stein **in der IDE** zeigt. Zur Wahl standen:

- der Browser-Baustein der Plattform (JCEF) mit dem three.js-Viewer aus M2 ([ADR 0006](0006-viewer-im-browser.md)),
- ein eigener Renderer in Kotlin auf Basis von Java2D.

Die Anforderungen:

- GreenGemCut ist eine lokale Anwendung, keine Webanwendung. Die 3D-Ansicht soll sich wie ein normales Werkzeugfenster verhalten: helles und dunkles Theme, Tastatur, Fokus, keine Ladezeit.
- Sie muss ohne Internet und ohne besondere Grafiktreiber unter Linux Mint und Windows laufen.
- Eine Winkeländerung soll in weniger als einer Sekunde sichtbar sein (Abnahme M5).
- Ein Klick auf eine Facette springt zur Zeile im Skript und umgekehrt.

Ein geschliffener Stein ist ein **konvexes Polyeder** mit 20 bis etwa 150 Facetten ([ADR 0005](0005-geometriemodell-und-schnittvorgaben.md)). Bei einem konvexen Körper ist eine Facette genau dann sichtbar, wenn ihre Normale zum Betrachter zeigt. Facetten überschneiden sich in der Ansicht nicht. Für eine korrekte Darstellung reicht es deshalb, die Facetten von hinten nach vorn zu zeichnen. Einen Tiefenpuffer oder eine Grafikkarte braucht man dafür nicht.

## Entscheidung

- Das neue Modul **`gem-viewer`** zeichnet den Stein mit Java2D. Es hängt nur vom Compiler und von der Java-Standardbibliothek ab, nicht von IntelliJ ([ADR 0001](0001-kern-ohne-intellij-abhaengigkeit.md)). Es enthält:
  - `Camera`: Drehung um die Steinachse und Neigung, Zoom, Standardansichten Krone, Pavillon, Seite, Perspektive.
  - `GemProjection`: parallele Projektion, Sichtbarkeit, Zeichenreihenfolge, Treffertest für Mausklicks.
  - `GemPainter`: Schattierung mit zwei Lichtern und Glanzlicht, wahlweise Durchsicht auf die Rückseite, Hervorhebung der gewählten Facette und ihrer Gruppe, Rohblock-Flächen in Warnfarbe.
  - `GemView`: Swing-Komponente mit Drehen (Ziehen), Zoomen (Mausrad) und Facettenauswahl (Klick).
  - `GemImages`: Bilder für Exporte.
- Das Plugin zeigt den Stein im Werkzeugfenster **„Edelstein“**:
  - Es folgt der gewählten `.grcode`-Datei.
  - Nach jeder Änderung übersetzt es das Skript im Hintergrund, 250 ms nach dem letzten Tastendruck.
  - Neben dem Stein stehen Maße und die Werte der gewählten Facette.
  - Solange das Skript Fehler enthält, bleibt der letzte fehlerfreie Stein blass sichtbar.
- Die Kommandozeile nutzt denselben Renderer: `greencode build --export png` schreibt ein Übersichtsbild mit vier Ansichten.
- JCEF wird in der IDE nicht verwendet. `emulator-web` bleibt der Viewer für den HTML-Export ([ADR 0006](0006-viewer-im-browser.md)).

## Folgen

- **Kein Browser-Baustein:**
  - Kein JavaScript in der IDE und keine lokale Kopie von three.js.
  - Keine Abhängigkeit davon, ob JCEF auf einem Rechner läuft. Das Risiko „JCEF nicht verfügbar“ aus dem Projektplan entfällt.
- **Prüfbarkeit:** Der Renderer ist in Kotlin geschrieben und ohne Bildschirm testbar. Die Tests prüfen Sichtbarkeit, Überschneidungsfreiheit und Treffertest für alle Referenzschliffe.
- **Darstellung:** Die Ansicht ist eine einfache Schattierung, keine Lichtbrechung.
  - Die Lichtsimulation nach dem MVP (Raytracing durch den Stein) braucht eine eigene Lösung.
  - Naheliegend ist ein Raytracer in Kotlin, der im Hintergrund ein Bild berechnet. Das entscheiden wir, wenn die Lichtsimulation geplant wird.
- **Zwei Viewer:** three.js für den HTML-Export und Java2D in der IDE. Beide zeigen dieselben Daten aus dem `GemModel`. Im Aussehen können sie sich leicht unterscheiden. Neue Darstellungsfunktionen kommen zuerst in die IDE. Der HTML-Export bekommt sie nur, wenn sie für das Weitergeben von Schliffen wichtig sind.
- **Leistung:** Gemessen bei 800 × 800 Pixeln mit Kantenglättung braucht ein Bild der Referenzschliffe 6–10 ms. Das sind 25 Facetten beim einfachen Rundschliff und 73 beim Rundbrillanten. Drehen bleibt damit flüssig. Steine mit deutlich mehr Facetten messen wir nach, sobald es sie gibt.
