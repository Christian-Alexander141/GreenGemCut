# 0003 – AGPL-3.0 für Software, CC BY 4.0 für die Sprachspezifikation

Status: für die Software ersetzt durch [0011](0011-apache-lizenz.md); für die Sprachspezifikation weiter gültig
Datum: 2026-12-10

## Kontext

GreenGemCut ist ein Open-Source-Projekt. Greencode soll darüber hinaus ein offener Standard werden, den auch andere Programme und Hersteller von Schleifmaschinen umsetzen können. Eine Copyleft-Lizenz auf der Spezifikation könnte genau diese Übernahme verhindern.

## Entscheidung

- Die Software (alle Module) steht unter der **GNU Affero General Public License v3.0**.
- Die Sprachspezifikation in `docs/spec/` steht unter **Creative Commons Namensnennung 4.0 (CC BY 4.0)**.

## Folgen

- Weiterentwicklungen der Software bleiben offen, auch wenn sie als Dienst betrieben werden.
- Jeder darf Greencode in eigener Software oder Maschinensteuerung umsetzen, auch kommerziell, solange die Spezifikation als Quelle genannt wird.
- Abhängigkeiten müssen AGPL-kompatibel sein. Die IntelliJ-Plattform (Apache 2.0) und three.js (MIT) sind es.
