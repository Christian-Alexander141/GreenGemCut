# 0015 – Realistische Ansicht, Varietäten und Steinfarbe

Status: angenommen
Datum: 2026-12-11

## Kontext

Die 3D-Ansicht im Werkzeugfenster „Edelstein“ zeichnet den Stein mit einfacher Schattierung ([ADR 0008](0008-3d-ansicht-mit-eigenem-renderer.md)). Sie zeigt gut, welche Facette wo liegt. Wie der fertige Stein aussieht, zeigt sie nicht: Lichtbrechung, Totalreflexion, Fenster, Feuer und die Farbe fehlen. ADR 0008 hat dafür einen Raytracer in Kotlin vorgemerkt.

Der Schleifer möchte außerdem angeben, was für ein Stein es ist: nicht nur das Material (Quarz), sondern auch die Varietät (Amethyst, Rauchquarz) und, soweit er sie bestimmen kann, die Farbe. Bisher waren Varietäten nur Aliasnamen in der Materialdatenbank. `material amethyst` ergab Quarz, die Varietät ging verloren. Die Farbe war eine reine Einstellung der Ansicht.

## Entscheidung

**Varietäten in der Materialdatenbank**
- Jedes Material kann Varietäten haben, jede mit Kennung, deutschem und englischem Namen und typischer Farbe (z. B. Quarz: Bergkristall, Amethyst, Citrin, Rauchquarz, Morion, Ametrin, Rosenquarz, Prasiolith). Materialien können eine typische Farbe haben (Peridot: olivgrün).
- Die frühere Aliasliste enthält nur noch echte Zweitnamen (`olivine`, `cz`). Die Materialdatei bleibt bei `schemaVersion` 1, `varieties` und `color` sind freiwillige Felder.
- Eine Varietät hat Optik und Dichte ihres Materials. Gewicht und Prüfungen ändern sich durch sie nicht.

**Farbe in Greencode**
- `material` nimmt auch eine Varietät: `material amethyst`. Das Modell kennt dann Material und Varietät.
- Die neue, freiwillige Angabe `color` beschreibt die Farbe, soweit bestimmbar: Farbton mit Ton (`color violet dark`) oder Farbcode (`color "#7C42B8"`). Es gibt 15 Farbtöne und die Töne `light`, `medium` und `dark` ([Spezifikation, Abschnitt 5.1](../spec/greencode-0.1.md#51-farbe)).
- Ohne `color` gilt die typische Farbe der Varietät, sonst die des Materials, sonst ist sie offen.
- Neue Meldungen: GC-E028 (Farbe fehlt), GC-E053 bis GC-E055 (unbekannter Farbton oder Ton, falscher Farbcode), GC-W004 (Ton bei farblos oder schwarz).
- Der Schliff-Assistent fragt Varietät und Farbe ab, die Farbe freiwillig, und schreibt beides ins Grundgerüst.

**Realistische Ansicht**
- `gem-optics` bekommt einen Raytracer für Bilder (`GemRenderer`). Er baut auf dem Strahlverfolger der Schliffsuche auf ([ADR 0010](0010-automatische-schliffsuche.md)):
  - Jeder Strahl vom Betrachter wird in den Stein gebrochen, innen reflektiert (Totalreflexion oder Fresnel) und beim Austritt wieder gebrochen.
  - Rot, Grün und Blau laufen getrennt, mit Brechungsindizes aus der Dispersion des Materials (Cauchy-Formel). So entsteht das Feuer.
  - Die Farbe wirkt als Absorption nach Lambert-Beer. Eingestellt ist sie so, dass Licht nach dem 1,6-Fachen der Steinbreite im Stein die angegebene Farbe hat. So sieht der Stein ungefähr in der Farbe aus, die der Schleifer angegeben hat.
  - Die Umgebung ist ein Fotostudio, das mit dem Betrachter fest verbunden ist: ein Kranz von Leuchtflächen, stärker von links oben, die dunkle Kamera in der Mitte und ein dunkler Hintergrund. Dreht man den Stein, blitzen die Facetten wie unter einer Lampe auf.
  - Zwei Strahlen je Pixelrichtung glätten die Kanten. Die Zeilen werden auf allen Prozessorkernen parallel berechnet.
- `gem-viewer` legt das Bild genau dorthin, wo die Zeichnung den Stein zeigt. Beide nutzen denselben Bildausschnitt (`ViewFrame`). Klicks auf Facetten funktionieren deshalb auch in der realistischen Ansicht, und die gewählte Facette wird umrandet.
- `GemView` rechnet im Hintergrund: zuerst ein grobes Bild (ein Drittel der Auflösung, ein Strahl je Pixel), dann das glatte. Neue Anfragen, etwa beim Drehen, brechen ältere ab.
- Im Werkzeugfenster steht der Schalter **„Realistisch“** neben den Ansichten Krone, Pavillon, Seite und Perspektive. Er gilt für jede Blickrichtung. Durchsicht und Kanten gelten nur für die Zeichnung und sind dann ausgegraut.
- Das Farbmenü zeigt oben „Wie im Skript“ (Standard). Darunter stehen die bisherigen Farben zum Ausprobieren. Ohne Farbangabe zeichnet die Ansicht den Stein in der typischen Farbe seiner Varietät oder seines Materials statt wie bisher immer smaragdgrün.
- Die Ergebnisseite des Schliff-Assistenten zeigt den Stein gleich realistisch.

## Folgen

- **Eindruck vor dem Schleifen:** Der Schleifer sieht, wie hell der Stein wird, wo Fenster entstehen und ob die Farbe zu dunkel wird. Bei Citrin im Kissenschliff sieht man zum Beispiel ein dunkles Fenster in der Mitte.
- **Grenzen:** Die Ansicht ist ein Eindruck und keine Vorhersage. Nicht berechnet werden:
  - Doppelbrechung (verdoppelte Kanten, z. B. bei Zirkon), Pleochroismus (Iolith, Turmalin) und Farbwechsel (Alexandrit),
  - Einschlüsse, Farbzonen und Politurqualität. Mattierte Facetten (`frosted`) werden als Näherung dargestellt: diffuses Studiolicht, keine Brechung.
  - Die Farbwerte der Farbtöne sind Annahmen. Die Liste der Varietäten und ihre typischen Farben soll Alex Schmitt prüfen (F3).
- **Leistung** (8 Kerne, Rundbrillant):
  - Das grobe Bild braucht 40–70 ms, Drehen bleibt damit flüssig.
  - Das glatte Bild bei 800 × 800 Pixeln braucht 1,1 s bei Quarz und 2,0 s bei Diamant, bei 400 × 400 Pixeln 0,3 bis 0,5 s.
  - Diamant braucht länger, weil das Licht öfter reflektiert wird.
  - Für Steine mit sehr vielen Facetten kann später ein Beschleunigungsverfahren nötig werden.
  - Stand 2026-12-11: Die Vorschau passt sich an die Rechengeschwindigkeit an (`RealisticPictureScheduler`, Ziel 30 ms pro Vorschaubild, Skala zwischen 0,25 und 1,0). Beim Drehen wird die laufende Vorschau nicht abgebrochen, daher erscheinen während des Ziehens laufend Bilder; nach dem Loslassen folgen scharfes Bild (volle Auflösung, 1 Strahl) und glattes Bild (2 Strahlen), beide abbrechbar. Auf HiDPI-Bildschirmen wird in Gerätepixeln gerechnet (Faktor bis 2), das fertige Bild ist dadurch scharf. Gemessen mit `RenderTimingTest` (600 × 600, Rundbrillant, Median aus 5): Quarz Vorschau 7 ms (1/3), 14 ms (1/2), 56 ms (voll), glatt 313 ms; Diamant 26 ms, 54 ms, 204 ms, glatt 859 ms. Das glatte Bild rechnet dabei Feuer auch bei Quarz und bis zu 32 Reflexionen (`RenderSettings.FINAL` mit `minFireSpread = 0`, `maxBounces = 32`); Vorschau und scharfes Bild behalten die Abkürzungen (`PREVIEW`).
- **Abhängigkeit:** `gem-viewer` hängt jetzt von `gem-optics` ab. Beide bleiben ohne IntelliJ-Abhängigkeit ([ADR 0001](0001-kern-ohne-intellij-abhaengigkeit.md)).
- **Austausch:** Der JSON-Export enthält zusätzlich `variety` und `color`. Das Format bleibt Version 1, weil die Felder nur hinzukommen. Der Browser-Viewer und der PNG-Export der Kommandozeile zeigen die realistische Ansicht noch nicht.
- **Verhalten geändert:** Skripte ohne Farbangabe erscheinen in der Zeichnung jetzt in der typischen Farbe ihres Materials, Quarz also farblos statt grün. Wer die alte Darstellung möchte, wählt im Farbmenü „Smaragdgrün“.
