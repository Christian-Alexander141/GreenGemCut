# 0010 – Automatische Schliffsuche: Lichtsimulation, Familien, lineares Programm

Status: angenommen
Datum: 2026-12-10

## Kontext

Für einen Rohstein soll GreenGemCut den besten Schliff finden und als Greencode speichern. Vorgabe: **Lichtleistung geht vor Gewicht.** Ein schwerer, aber optisch schwacher Stein soll nicht vorgeschlagen werden. Der Rohstein liegt als Würfelraster vor, aus Fotos ([ADR 0009](0009-rohstein-aus-fotos.md)) oder als STL-Datei eines 3D-Scanners.

## Entscheidung

1. **Lichtsimulation (`gem-optics`).**
   - Strahlen werden vom Auge rückwärts durch den Stein verfolgt. Dabei zählen Fresnel-Reflexion, Brechung, Totalreflexion und bis zu 24 Reflexionen im Stein.
   - Die Umgebung ist eine hell beleuchtete obere Halbkugel mit dem Kopfschatten des Betrachters (15°); unten ist es dunkel.
   - Gemittelt wird über 9 Kippwinkel bis 20°.
   - Kennzahlen: **Lichtrückgabe** (Hauptmaß), Lichtverlust nach unten (Fenster, dunkle Zonen) und Anteil im Kopfschatten.
   - Weil die Lichtleistung nicht von der Größe abhängt, wird sie nur einmal je Familie, Proportionen und Material berechnet.
2. **Schliff-Familien statt freier Formen.** Fünf Familien sind Greencode-Vorlagen mit Stellschrauben:
   - einfacher Rundschliff, Rundbrillant, Oval, Kissen, Treppenschliff,
   - Stellschrauben: Pavillon- und Kronenwinkel, Tafel, Seitenverhältnis.
   - Die Vorlagen werden vom normalen Compiler übersetzt. Jeder Vorschlag ist damit ein gültiges, bearbeitbares Skript.
3. **Zweistufige Suche.**
   - (a) Lichtkarte: Alle Parametersätze einer Familie werden grob bewertet, die besten genauer.
   - (b) Einpassen: Die besten Entwürfe werden je Seitenverhältnis in den Rohstein eingepasst.
4. **Einpassen als lineares Programm.**
   - Bei fester Drehung ist die größte Kopie des Steins im konvexen Rohstein ein lineares Programm in Größe und Verschiebung. Gelöst wird es mit einem eigenen Simplex-Verfahren.
   - Steht der Rohstein auf dem Dop, bleibt die Steinachse auf der Dop-Achse. Gesucht werden dann nur die Drehung um die Achse, die Höhe und die Größe; sonst auch die Achsrichtung.
   - Danach wird gegen das Würfelraster geprüft, mit Sicherheitsabstand (Standard 0,25 mm). Passt es nicht, wird der Stein verkleinert. So werden Mulden berücksichtigt.
5. **Auswahlregel.**
   - Unter allen Kandidaten, deren Lichtrückgabe höchstens 5 % (einstellbar) unter der besten liegt, wird der **schwerste empfohlen**.
   - Dazu kommt je weitere Familie deren bester Kandidat nach derselben Regel.
6. **Ergebnis.**
   - Jeder Vorschlag ist ein Greencode-Skript.
   - In Kommentaren stehen Rohstein, Bewertung, Gewicht, Ausbeute und die Lage am Dop: Index der Dop-Markierung und Höhen von Tafel, Rondiste und Kalette über der Kittgrenze.

## Folgen

- **Laufzeit.** Eine Suche über alle Familien dauert auf einem üblichen Rechner etwa 5–10 Sekunden, mit freier Ausrichtung etwa 20 Sekunden.
- **Die Lichtkennzahl ist ein erstes Modell.**
  - Sie misst nur die Helligkeit. Feuer (Dispersion) und Szintillation (Wechsel von hell und dunkel beim Bewegen) fehlen noch.
  - Deshalb schneidet der einfache Rundschliff oft besser ab als der Brillant.
  - Kennzahlen und Gewichtung stimmen wir mit Alex Schmitt ab (Fragen R-4 und R-7 im [Fragenkatalog](../fachfragen.md)).
  - Farbe und Weglänge des Lichts bei dunklen Steinen sind nicht abgebildet.
- **Nur konvexe Schliffe aus den Familien.** Freie Formen und Fantasieschliffe sind nicht Teil der Suche.
- **Ein Sprachbaustein fehlt noch.** Greencode kann die Lage im Rohstein noch nicht beschreiben. Sie steht vorerst nur in den Kommentaren; ein eigener Baustein ist für Greencode 0.2 vorgesehen.
- Die Module `gem-optics`, `gem-rough` und `gem-optimizer` bleiben frei von IntelliJ ([ADR 0001](0001-kern-ohne-intellij-abhaengigkeit.md)).
