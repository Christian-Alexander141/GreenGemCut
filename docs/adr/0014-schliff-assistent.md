# 0014 – Schliff-Assistent: Rohstein aus Maßen, Wunschschliff mit Rückfrage

Status: angenommen
Datum: 2026-12-11

## Kontext

**Ziel:** Nach dem Anlegen eines Projekts soll ein Assistent Steingröße, Material, Einschlüsse (Reinheit) und Wunschschliff abfragen und daraus das Grundgerüst in Greencode anlegen. Er soll sich abbrechen und später über *Datei* oder die Leiste links neu starten lassen.

**Vorgabe des Projektinhabers zum Wunschschliff:**

- Ergibt die automatische Prüfung des Rohsteins einen besser passenden Schliff, wird gefragt, ob der Wunschschliff bleiben soll.
- Nur wenn der Wunschschliff nicht machbar ist, wird er ohne Rückfrage ersetzt.

**Ausgangslage:**

- **Schliffsuche:** Die automatische Schliffsuche ([ADR 0010](0010-automatische-schliffsuche.md)) braucht ein Rohsteinmodell.
- **Kein Modell bei neuen Projekten:** In einem neuen Projekt gibt es meist noch keine Fotos, nur die Maße von der Schieblehre.

## Entscheidung

- **Rohstein aus Maßen:** `RoughEstimate` (Kern, `gem-optimizer`) baut aus Länge × Breite × Höhe ein Superellipsoid `|x/a|^p + |y/b|^p + |z/c|^p ≤ 1`.
  - Ohne Gewicht ist es ein Ellipsoid (p = 2), die übliche Form von Flusskieseln.
  - Mit Gewicht wird p so gewählt, dass das Modell so viel wiegt wie der Stein. Dafür gilt: Füllgrad der Box = Γ(1 + 1/p)³ / Γ(1 + 3/p).
  - Ein Gewicht, das die Box nicht fassen kann, wird abgewiesen.
  - Ein Gewicht unter dem der spitzesten Form (Doppelpyramide, p = 1, ein Sechstel der Box) wird ebenfalls abgewiesen. So ein Stein ist sehr unregelmäßig. Das Modell wäre viel zu voll, und der Vorschlag ergäbe mehr Ausbeute, als der Stein hergibt. Hier hilft nur ein Rohsteinmodell aus Fotos.
- **Ein Rohsteinmodell aus Fotos oder STL** im Projekt kann statt der Maße gewählt werden.
- **Prüfung:** `CutPlanner` lässt die Schliffsuche alle Schliffformen einpassen und vergleicht den Wunschschliff mit der Empfehlung.

  | Ergebnis | Wann | Was passiert |
  |---|---|---|
  | passt | Wunschschliff passt, kein anderer ist deutlich besser | Wunschschliff wird angelegt |
  | besser gefunden | Empfehlung mindestens 5 % schwerer, 2 Prozentpunkte mehr Lichtrückgabe, oder Treppenschliff bei Reinheit SI und schlechter | Rückfrage, Vorauswahl „Wunschschliff beibehalten“ |
  | nicht machbar | Wunschschliff passt nicht mit Sicherheitsabstand oder würde schmaler als 1 mm | Empfehlung ersetzt ihn ohne Rückfrage |
  | nichts passt | Auch die Empfehlung passt nicht oder wäre schmaler als 1 mm | Gerüst ohne Einpassung, mit Hinweis |

- **Reinheit:** Die Stufen folgen der Diamantskala (IF, VVS, VS, SI, P1–P3), bei Farbsteinen als grobe Einschätzung.
  - **Treppenschliffe:** Sie zeigen Einschlüsse durch ihre großen, parallelen Facetten deutlich. Ab SI empfiehlt der Assistent deshalb keinen Treppenschliff.
  - **P2 und P3:** Hier weist er darauf hin, dass ein Facettenschliff nur begrenzt Licht zurückgibt.
- **Material:** Bei vollkommener Spaltbarkeit (zum Beispiel Topas) erinnert der Assistent daran, die Tafel gegen die Spaltebene zu neigen.
  - **Varietät und Farbe** (seit 11.12.2026, [ADR 0015](0015-realistische-ansicht-und-steinfarbe.md)): Die erste Seite fragt auch die Varietät (z. B. Amethyst) und freiwillig die Farbe ab. Das Grundgerüst schreibt `material amethyst` und gegebenenfalls `color violet dark`. Die Ergebnisseite zeigt den Stein realistisch.
- **Grundgerüst:** Es ist das vollständige, eingepasste Skript der Schliffsuche. Im Kopf stehen die Angaben aus dem Assistenten, die Entscheidung mit Begründung und die Hinweise.
  - Bei einem geschätzten Rohstein beschreibt das Skript die Lage in Worten, etwa „entlang der Höhe des Rohsteins“.
  - Kleine Neigungen oder Versätze unter der Genauigkeit des Modells lässt es weg.
- **Start:**
  - **Von selbst:** in einem neuen Projekt, dessen Ordner nur versteckte Einstellungsordner enthält, und nach „Greencode-Projekt“ im Dialog *Neues Projekt*.
  - **Wieder starten:** über *Datei › Schliff-Assistent …* und das Werkzeugfenster „Schliff-Assistent“ links.
  - **Abbruch:** Er merkt sich die Antworten pro Projekt (`.idea/greengemcut.xml`), der Assistent startet dann nicht mehr von selbst.

## Folgen

- **Ohne Fotos:** Ein Schleifer bekommt auch ohne Fotos in wenigen Sekunden einen eingepassten Schliff. Er ist so genau wie die Maße und die angenommene Form.
  - Der Kopf jeder Datei sagt das.
  - Die Fotoerfassung bleibt der genauere Weg.
- **Eine Logik:** Die Entscheidungsregeln stehen im Kern und sind ohne IDE getestet. Das Plugin zeigt sie nur an.
- **Laufzeit:** Die Prüfung rechnet die Lichtleistung aller Schliffformen. Beim ersten Mal je Material dauert das einige Sekunden, danach ist sie zwischengespeichert.
- **Offen:**
  - Einschlüsse sind nur als Gesamtstufe erfasst, nicht mit ihrer Lage. Sie gezielt aus dem Stein herauszulegen, braucht ihre Position, etwa aus den Fotos.
  - Cabochons beschreibt Greencode noch nicht.
