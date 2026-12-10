# 0011 – Software unter Apache 2.0 statt AGPL-3.0

Status: angenommen
Datum: 2026-12-10
Ersetzt: [ADR 0003](0003-lizenzen.md), soweit es um die Software geht

## Kontext

- **Bisher:** Die Software stand unter AGPL-3.0 ([ADR 0003](0003-lizenzen.md)).
- **Problem:** Die GreenGemCut-IDE liefert das Plugin zusammen mit der IntelliJ Platform aus. Die Plattform bündelt Bibliotheken unter Lizenzen, die mit der GPL-Familie nicht vereinbar sind:
  - EPL 1.0, zum Beispiel mvstore und pty4j,
  - CDDL 1.1, zum Beispiel JAXB.
- **Folge:** Gelten Plugin und Plattform als gemeinsames Werk, darf die IDE unter AGPL nicht weitergegeben werden. Das betrifft alle, die sie weitergeben: Linux-Distributionen, Forks und Mitentwickler.
- **Zeitpunkt:** Bisher gibt es nur einen Autor. Die Lizenz lässt sich also ohne Zustimmung weiterer Personen ändern.

## Entscheidung

- **Software:** Alle Module, die Bau-Skripte und die Produktdefinition der IDE stehen unter der **Apache License 2.0**. Das ist dieselbe Lizenz wie die der IntelliJ Platform.
- **Sprachspezifikation:** Sie bleibt unter **CC BY 4.0** (`docs/spec/`).
- **NOTICE-Datei:** Sie nennt die Herkunft der Dateien, die aus intellij-community abgeleitet sind, sowie die mitgelieferten Bibliotheken.
  - Die IDE liefert sie zusammen mit `LICENSE` und dem LGPL-Text für trove4j im Ordner `license/` aus.
  - Das `.deb` legt sie zusätzlich unter `/usr/share/doc/greengemcut/` ab.

## Folgen

- **Keine Lizenzkonflikte mehr:** Apache 2.0 verträgt sich mit allen Lizenzen der Plattform und mit BoofCV.
- **Geschlossene Weiterentwicklungen sind erlaubt:** Andere dürfen GreenGemCut auch in geschlossene, kommerzielle Produkte übernehmen. Sie müssen dabei die Lizenz und die NOTICE-Datei mitgeben und Änderungen kennzeichnen.
- **Patentlizenz:** Apache 2.0 enthält eine ausdrückliche Patentlizenz der Beitragenden.
- **Haftung und Gewährleistung:** Sie sind ausgeschlossen, soweit das Gesetz es erlaubt (Abschnitte 7 und 8 der Lizenz).
- **Neue Abhängigkeiten:** Sie müssen weiter geprüft werden. Unbedenklich sind Apache 2.0, MIT, BSD und LGPL als eigene JAR-Datei. GPL-Bibliotheken dürfen nicht in die IDE.
