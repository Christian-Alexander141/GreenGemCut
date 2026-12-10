# Greencode – Sprachspezifikation

| Dokument | Inhalt |
|---|---|
| [greencode-0.1.md](greencode-0.1.md) | Spezifikation Greencode 0.1 (Entwurf zur fachlichen Prüfung): Koordinaten, Dateiaufbau, Steinangaben, Symmetrie, Schnittvorgaben, Grammatik, Beispielrechnung, Meldungen |
| [referenzschliffe/](referenzschliffe/) | Fünf Referenzschliffe: einfacher Rundschliff, Rundbrillant, Treppenschliff, Oval, Kissen. Jeder wird bei jedem Build automatisch kompiliert und geprüft. |

3D-Ansicht eines Referenzschliffs:

```bash
./gradlew :greencode-cli:installDist -Pgreengemcut.withoutIde=true
greencode-cli/build/install/greencode/bin/greencode build docs/spec/referenzschliffe/03-treppenschliff.grcode --out build/ansichten
```

## Lizenz

Die Inhalte dieses Verzeichnisses stehen unter der Lizenz [Creative Commons Namensnennung 4.0 International (CC BY 4.0)](https://creativecommons.org/licenses/by/4.0/deed.de). Greencode darf damit in jeder Software und Maschinensteuerung umgesetzt werden, auch kommerziell, sofern die Spezifikation als Quelle genannt wird.

Der Code von GreenGemCut steht davon getrennt unter der [Apache License 2.0](../../LICENSE). Siehe [ADR 0003](../adr/0003-lizenzen.md) und [ADR 0011](../adr/0011-apache-lizenz.md).
