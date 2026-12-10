# 0009 – Rohstein aus Handyfotos: Scanbogen, Umrisse, Visual Hull

Status: angenommen
Datum: 2026-12-10

## Kontext

GreenGemCut soll für einen Rohstein den besten Schliff finden ([Konzept](../konzept-rohstein-zu-schliff.md)). Dafür braucht es ein 3D-Modell des Rohsteins in Millimetern, und zwar mit einfachen Mitteln: Handy, Drucker, Dop. Laut Konzept war erst ein Machbarkeitstest (R0) mit echten Steinen geplant. Auf Wunsch wurde die Erfassung direkt eingebaut. Sie wird mit künstlich berechneten Fotos geprüft, die Erprobung mit echten Steinen folgt.

Die Randbedingungen:

- **Rohsteine sind schwierige Fotomotive.** Sie sind oft durchscheinend, spiegeln und haben kaum Struktur. Verfahren, die Oberflächenpunkte in mehreren Bildern wiederfinden (Photogrammetrie), scheitern daran.
- **Lokale Anwendung ohne native Bibliotheken.** Die IDE läuft unter Linux und Windows ohne zusätzliche Installation ([ADR 0007](0007-eigene-ide-auf-intellij-platform.md)).
- **Das Ergebnis muss an der Maschine umsetzbar sein.** Der Schleifer braucht die Lage des Schliffs relativ zum Dop.

## Entscheidung

1. **Scanbogen mit Markierungen.** GreenGemCut druckt einen A4-Bogen mit 37 quadratischen Markierungen (ArUco MIP 36h12) rund um eine freie Fläche von 136 × 136 mm. In der Mitte steht der Dop auf einem Kreuz, ein Pfeil „0°“ zeigt, wohin die Markierung am Dop zeigen soll. Eine 150-mm-Linie prüft den Druckmaßstab. Die PDF-Datei schreibt GreenGemCut selbst, ohne PDF-Bibliothek.
2. **Bildauswertung mit [BoofCV](https://boofcv.org).** BoofCV ist reines Java und steht unter Apache 2.0. Es findet die Markierungen mit Subpixel-Genauigkeit und bestimmt daraus die Kamera (Brennweite, Bildmitte, radiale Verzeichnung) und die Lage jedes Fotos. Eine vorherige Kamerakalibrierung ist nicht nötig: Die Fotos eines Scans kalibrieren sich gegenseitig. Fotos, die nicht zu den anderen passen, werden aussortiert.
3. **Umrisse statt Oberflächenpunkte.** Je Foto wird der Umriss des Steins bestimmt:
   - Vor einem hellen, gleichmäßigen Hintergrund wird der Stein vom Hintergrund getrennt. Der Hintergrund wird dabei örtlich geschätzt.
   - Die Kante liegt dort, wo der Wert halb zwischen Stein und Hintergrund liegt. Damit wird eine unscharfe Kante unabhängig vom Kontrast des Steins an ihrer Mitte gefunden.
   - Innere Löcher im Umriss werden gefüllt, etwa die hellen Stellen durchsichtiger Steine.
4. **Visual Hull (Space Carving).** Ein Würfelraster behält nur die Zellen, deren Mittelpunkt in allen Fotos innerhalb des Umrisses liegt. Gerechnet wird mit Blöcken: Ein Block wird nur geteilt, wenn er eine Umrisskante schneidet. Damit dauern auch feine Raster (0,05 mm) nur Sekunden.
5. **Dop-Achse und Kittgrenze werden gemessen.**
   - In einem groben Modell ist der Dop das schmalste gerade Stück unter dem Stein. Seine Achse ergibt sich aus den Mittelpunkten der Querschnitte.
   - Ein feines Modell misst seinen Durchmesser und die Stelle, an der der Kitt beginnt.
   - Die **Kittgrenze** liegt einstellbar darüber, standardmäßig 3 mm über dem Ende des blanken Dops (Frage R-8 im [Fragenkatalog](../fachfragen.md)).
   - Der Rohstein wird im Dop-System gespeichert (`RoughFrame.ON_DOP`): z entlang der Dop-Achse, z = 0 an der Kittgrenze, x zur Markierung am Dop.
6. **Kontrolle durch den Schleifer.** Zu jedem Foto entsteht ein Kontrollbild:
   - orange: erkannter Umriss,
   - grün: Umriss des Modells,
   - blau: Dop-Achse und Kittgrenze.
7. **Prüfung mit künstlichen Fotos.** Ein Raytracer im Testcode rendert Szenen mit bekannten Maßen:
   - Inhalt: Scanbogen, Ständer, Dop, Kittkegel und Rohstein,
   - mit Linsenverzeichnung, Rauschen und Kantenglättung.
   - Die Tests prüfen Maße, Lage der Achse, Kittgrenze und Volumen gegen die bekannten Werte, auch bei einem auf 97 % verkleinert gedruckten Bogen.

## Folgen

- **Gemessene Genauigkeit mit künstlichen Fotos.** Grundlage: 26–30 Fotos, 0,06–0,12 mm pro Pixel am Stein.
  - Höhe, Breite und Länge: auf 0,02–0,1 mm genau.
  - Dop-Achse: auf 0,03 mm.
  - Kittgrenze: auf 0,03 mm.
  - Volumen: auf etwa 1 %.
  - Dop-Durchmesser: auf 0,05 mm.
  - Mit echten Fotos wird es ungenauer: Fokus, Bewegung, Reflexe, ungleichmäßiges Licht. Wie stark, zeigt erst die Erprobung mit echten Steinen und der Schieblehre.
- **Grenzen der Umrisse.**
  - Mulden und Einbuchtungen sind in keinem Umriss zu sehen. Das Modell füllt sie auf und ist dort zu groß. Der Sicherheitsabstand der Schliffsuche fängt kleine Mulden ab, große muss der Schleifer erkennen.
  - Unterschnitte sind von oben nicht zu sehen. Ein Beispiel ist ein Kittrand, der flach über den Dop hinausragt. Das Modell füllt den Raum darunter auf; ein Kittkegel macht dieses Problem nicht.
  - Völlig durchsichtige Steine ohne dunklen Rand werden schlecht erkannt. Dafür gibt es die Kontrollbilder.
- **Aufnahmeregeln sind nötig.** Hinter dem Stein muss es hell und gleichmäßig sein. Bei flachen Fotos ist das der Karton hinter dem Bogen, bei steilen die freie Fläche des Bogens. Fotos aus 25–45° Höhe sind ungünstig, weil dann die Markierungen hinter dem Stein liegen. Die [Anleitung](../anleitung-rohstein-fotografieren.md) beschreibt den Aufbau.
- **Bildformate.**
  - JPEG und PNG werden gelesen.
  - HEIC (iPhone) nicht: Die Kamera muss auf „Maximale Kompatibilität“ stehen.
  - Die EXIF-Drehung wird bewusst nicht angewendet, damit alle Fotos dieselbe Kamerageometrie haben.
- **Abhängigkeiten und Lizenzen.** BoofCV 1.6.0 bringt mit:
  - EJML, DDogleg und GeoRegression (Apache 2.0),
  - trove4j 3.0.3 (LGPL 2.1).
  - Alle dürfen mit GreenGemCut unter Apache 2.0 ausgeliefert werden ([ADR 0011](0011-apache-lizenz.md)). trove4j liegt unverändert als eigene JAR-Datei bei, der LGPL-Text in `licenses/`.
  - trove4j überschneidet sich nicht mit dem `trove.jar` der IntelliJ Platform, die Klassennamen sind verschieden.
  - Die IDE wird um etwa 12 MB größer.
- **Video** bleibt eine spätere Stufe. Ein Video-Decoder in reinem Java (z. B. jcodec) ist möglich, die Fotos reichen aber für den Anfang.
- Das Modul `gem-scan` hängt nur von `gem-rough` ab und bleibt frei von IntelliJ ([ADR 0001](0001-kern-ohne-intellij-abhaengigkeit.md)).
