# Fachfragen an Alex Schmitt

Laufende Liste der fachlichen Fragen für die Termine F1 und F2 (siehe [Projektplan, Abschnitt 3.2](projektplan.md)). Die Nummern (z. B. F1-3) werden in der [Spezifikation](spec/greencode-0.1.md) zitiert.

**So ist die Liste gedacht:** Alex muss nichts vorbereiten. Wir gehen die Fragen im Termin durch und tragen die Antworten direkt hier ein. Fragen, die schon beantwortet sind, bleiben mit Antwort stehen, damit nachvollziehbar ist, woher eine Entscheidung kommt.

---

## Bisher ohne Rücksprache festgelegt

Damit die Arbeit weitergehen kann, haben wir einige Punkte vorläufig festgelegt. Alles davon lässt sich noch ändern.

| Punkt | Vorläufige Festlegung | Frage |
|---|---|---|
| Indexrichtung | Von oben auf die Krone gesehen gegen den Uhrzeigersinn, Index 96 zeigt nach rechts | F1-3 |
| Winkel | Neigung gegen die Rondistenebene, 90° = Rondiste | F1-1 |
| Rondistendicke ohne Angabe | 2 % der Steinbreite | F1-4 |
| Tafelgröße | Tafelbreite quer zu Index 96 geteilt durch die Steinbreite | F1-5 |
| Prozentangaben (Krone, Pavillon) | bezogen auf die Steinbreite | F1-5 |
| Treffpunkt (`meet`) | Facette trifft ihr Spiegelbild auf der Spiegellinie, dort wo sich die genannten Facetten treffen | F2-1 |
| Stufen (`level`) | Höhe der Stufenkante in mm unter bzw. über der Rondiste | F2-5 |

---

## F1 – Arbeitsweise (M1, ca. 1–2 Stunden)

**F1-1 Maschine und Teilscheibe.** Mit welcher Maschine schleifst du, welche Teilscheiben hast du (96, 120, 80, 64 …)? Wie fein lässt sich der Winkel einstellen und ablesen (1°, 0,1°, 0,05°)? Nutzt du einen Cheater (Feinverstellung des Index)?

> Antwort:

**F1-2 Dokumentation.** Wie hältst du einen Schliff heute fest: Schliffdiagramme aus GemCAD oder Gem Cut Studio, eigene Tabellen, Skizzen? Kannst du zwei, drei Beispiele zeigen, gern auch handschriftliche?

> Antwort:

**F1-3 Indexrichtung.** Wenn du von oben auf die Krone schaust: Laufen die Indizes im oder gegen den Uhrzeigersinn? Wo liegt Index 96 in deinen Diagrammen (oben, rechts)? Zeigen deine Diagramme den Pavillon von unten gesehen (also gespiegelt)?

> Antwort:

**F1-4 Rondiste.** Wie dick machst du die Rondiste üblicherweise, und gibst du sie in mm oder in Prozent an? Facettierst du die Rondiste (z. B. 16 oder 32 Facetten) oder lässt du sie gebrutet (rund geschliffen)?

> Antwort:

**F1-5 Tafel und Prozentangaben.** Wie misst du die Tafelgröße: Prozent der Breite, von Kante zu Kante oder von Ecke zu Ecke? Bei Ovalen und Rechtecken: bezogen auf Breite oder Länge? Beziehst du Kronenhöhe und Pavillontiefe auch auf die Breite?

> Antwort:

**F1-6 Schleifreihenfolge.** In welcher Reihenfolge schleifst du: Pavillon zuerst, Rondiste wann? Wie gehst du nach dem Umsetzen (Transfer) für die Krone vor? Weichst du je nach Schliff von deiner üblichen Reihenfolge ab?

> Antwort:

**F1-7 Treffpunkte.** Wie arbeitest du auf einen Treffpunkt hin? Wie beschreibst du, wo sich Facetten treffen sollen, etwa „bis die untere Rondistenfacette die Hauptfacette an der Rondiste trifft“?

> Antwort:

**F1-8 Typische Fehler.** Welche Fehler passieren beim Schleifen nach Diagramm am häufigsten (z. B. Winkel falsch abgelesen, falscher Index, Facette zu tief, Treffpunkte verfehlt)? Welche davon sollte eine Software schon vorher erkennen?

> Antwort:

**F1-9 Materialien und Winkel.** Welche Materialien schleifst du am häufigsten? Mit welchen Pavillon- und Kronenwinkeln arbeitest du je Material? Gibt es Materialien, bei denen du wegen Spaltbarkeit oder Doppelbrechung besonders aufpasst?

> Antwort:

**F1-10 Ausgabe an der Maschine.** Was hilft dir an der Maschine am meisten: Tabelle mit Index, Winkel und Reihenfolge, ein Bild je Schritt, ein Ausdruck auf Papier, ein Tablet neben der Maschine?

> Antwort:

---

## F2 – Sprachentwurf (Ende M1, ca. 1 Stunde)

Unterlagen: [Spezifikation](spec/greencode-0.1.md) (Abschnitte 1–8 reichen), die fünf [Referenzschliffe](spec/referenzschliffe/) und ihre 3D-Ansichten (erzeugt mit `greencode build`).

**F2-1 Treffpunkt-Regel.** Ein Beispiel aus dem Rundbrillanten: `P2 angle 44.5 index 3 meet P1, G1`. Greencode schleift die untere Rondistenfacette bei 3 so tief, dass sie ihr Spiegelbild bei 93 genau dort trifft, wo die Hauptfacette 96 die Rondiste berührt. Ist das das, was du mit „auf Treffpunkt schleifen“ meinst? Fallen dir Fälle ein, in denen das nicht passt?

> Antwort:

**F2-2 Treffpunkte bei Oval und Rechteck.** Bei zweizähligen Steinen liegen zwischen den Spiegelachsen viele Facetten, z. B. bei Index 9 im Oval. Wie gibst du dort an, wo eine Facette enden soll? Würde es helfen, eine einzelne Facette zu nennen, etwa `meet P3 at 12, G1 at 12`?

> Antwort:

**F2-3 Verständlichkeit.** Kannst du die Referenzschliffe ohne Erklärung lesen? Welche Wörter sind unklar oder sollten anders heißen (`center`, `girdle`, `level`, `depth`, `meet`, `table ratio`)?

> Antwort:

**F2-4 Winkel der Referenzschliffe.** Sind die Winkel plausibel, oder würdest du anders schleifen? Zum Beispiel: Brillant mit Pavillon 43° und unteren Rondistenfacetten 44,5°; Treppenschliff mit Stufen 52°, 44° und 40°; Oval mit Pavillonwinkeln von 37° an den Spitzen bis 45,1° an den Flanken.

> Antwort:

**F2-5 Stufen im Treppenschliff.** Greencode gibt eine Stufe über ihre Höhe an: `level 1.2 mm` heißt, die Stufe beginnt 1,2 mm unter der Rondiste. Denkst du in Stufen auch so, oder eher in der Breite einer Stufe oder einem Anteil der Pavillontiefe?

> Antwort:

**F2-6 Fester Abstand.** `depth 5.87 mm` legt eine Facette in festem Abstand zur Steinmitte fest, im Treppenschliff z. B. für die abgeschrägten Ecken. Brauchst du so etwas in der Praxis, und wie würdest du die Ecken angeben?

> Antwort:

**F2-7 Winkel bei Ovalen.** Im Oval müssen die Pavillon-Hauptfacetten je nach Richtung verschiedene Winkel haben, damit alle die Rondiste berühren und sich in der Kalette treffen. Rechnest du diese Winkel heute selbst aus (Tabelle, Software)? Soll Greencode sie ausrechnen können?

> Antwort:

**F2-8 Was fehlt?** Fehlen Angaben, die in einem Schliffdiagramm für dich immer dazugehören, z. B. Vorschleifen und Polieren, Schleifmittel, Hinweise zur Ausrichtung des Rohsteins, Ausbeute?

> Antwort:

**F2-9 Abnahme M1.** Sind die Referenzskripte verständlich und beschreiben sie den Schliff eindeutig?

> Antwort:

---

## Vorgemerkt für F3 (M3)

- Stichprobe der Materialwerte in [materials.json](../gem-materials/src/main/resources/org/greengemcut/materials/materials.json): Brechungsindex, Dichte, Härte, Spaltbarkeit
- Empfohlene Winkelbereiche je Material als Grundlage für Warnungen
- Grenzwerte: ab wann ist eine Rondiste zu dünn, eine Facette zu klein, ein Treffpunkt „verfehlt“?
- Varietäten und typische Farben in der Materialdatei ([ADR 0015](adr/0015-realistische-ansicht-und-steinfarbe.md)): Fehlt eine Varietät, die du oft schleifst? Passen die Farbtöne (15 Stück, je hell, mittel, dunkel), um einen Rohstein zu beschreiben?

---

## Vorgemerkt: Rohstein und Schliffsuche

Hintergrund: [Konzept „Vom Rohstein zum Schliff“](konzept-rohstein-zu-schliff.md). GreenGemCut soll aus Handyfotos eines Rohsteins den Schliff mit der besten Lichtleistung finden und als Greencode speichern.

**R-1 Planung heute.** Wie legst du bei einem Rohstein fest, welcher Schliff es wird und wo er im Stein liegt? Worauf achtest du zuerst – Form, Einschlüsse, Farbe, Gewicht?

> Antwort:

**R-2 Aufkitten vor dem Fotografieren.** Ist es praktikabel, den Rohstein erst aufzukitten und dann zu fotografieren? Dann kennt das Programm die Dop-Achse. Sitzt der Dop beim ersten Aufkitten auf der späteren Kronenseite, weil zuerst der Pavillon geschliffen wird?

> Antwort:

**R-3 Vorformen.** Schleifst du den Rohstein vor dem Aufkitten in eine Grundform (Preform)? Dann wäre der vorgeformte Stein vielleicht das bessere Fotomotiv.

> Antwort:

**R-4 Lichtleistung.** Woran erkennst du einen optisch guten Stein? Welche Fehler sind am schlimmsten – Fenster, dunkle Zonen, zu wenig Feuer? Wie viel Gewicht würdest du für bessere Lichtleistung opfern?

> Antwort:

**R-5 Farbe und Kristallachse.** Bei welchen Steinen achtest du auf Kristallachse oder Farbzonen, und wie erkennst du sie am Rohstein? Schleifst du dunkles Material anders (flacher, kleiner) als helles?

> Antwort:

**R-6 Testmaterial.** Gibt es 3–5 Rohsteine (klar, durchscheinend, dunkel), die wir fotografieren und von Hand nachmessen dürfen? Die Fotoauswertung ist bisher nur mit künstlichen Fotos geprüft ([ADR 0009](adr/0009-rohstein-aus-fotos.md)). Wie man fotografiert, steht in der [Anleitung](anleitung-rohstein-fotografieren.md).

> Antwort:

**R-7 Feuer und Szintillation.** Die Schliffsuche bewertet bisher nur, wie viel Licht durch die Krone zurückkommt ([ADR 0010](adr/0010-automatische-schliffsuche.md)). Wie wichtig sind dir Feuer (Farbaufspaltung) und Szintillation (Glitzern beim Bewegen) im Vergleich zur Helligkeit? Gibt es Steine, bei denen du bewusst einen dunkleren, aber lebhafteren Schliff wählst?

> Antwort:

**R-8 Kitt und Kittgrenze.** Wie viel Abstand hältst du zwischen Kitt und dem Bereich, der geschliffen wird? GreenGemCut nimmt standardmäßig 3 mm über dem Ende des blanken Dops an. Formst du den Kitt als Kegel, oder steht er als Rand über?

> Antwort:
