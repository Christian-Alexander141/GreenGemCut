# Mitmachen bei GreenGemCut

Danke für dein Interesse! GreenGemCut lebt von zwei Arten von Beiträgen: **Code** und **Fachwissen aus dem Edelsteinschliff**. Beides ist gleich wichtig.

## Fachliche Beiträge (Schleifer, Juweliere)

Du musst nicht programmieren können, um zu helfen. Besonders wertvoll sind:

- Rückmeldungen zur Sprache Greencode: Ist ein Skript verständlich? Beschreibt es den Schliff eindeutig?
- Hinweise auf falsche Winkel, Materialwerte oder fehlende Prüfungen
- Erfahrungen beim Nachschleifen eines Greencode-Schliffs

Nutze dafür die Issue-Vorlage **„Fachliche Rückmeldung“**.

## Entwicklungsumgebung

- JDK 21 oder neuer
- Empfohlen: IntelliJ IDEA (das Projekt ist ein normales Gradle-Projekt)

```bash
./gradlew build                                  # alles bauen, testen, Codestil prüfen
./gradlew build -Pgreengemcut.withoutIde=true    # nur Kernmodule, ohne IntelliJ-Download
./gradlew :intellij-plugin:runIde                # Plugin in der Entwickler-Sandbox (IntelliJ IDEA Ultimate) ausprobieren
./gradlew ktlintFormat                           # Codestil automatisch korrigieren
```

`runIde` ist nicht die GreenGemCut-IDE, sondern ein IntelliJ IDEA Ultimate mit dem Plugin darin. Die eigene IDE baut und startet man mit `ide/scripts/build.sh` und `ide/scripts/run.sh` ([ide/README.md](ide/README.md)).

Der Aufbau des Projekts ist im [Projektplan](docs/projektplan.md#6-architektur) beschrieben. Grundregel: **Nur `intellij-plugin` darf von der IntelliJ-Plattform abhängen** ([ADR 0001](docs/adr/0001-kern-ohne-intellij-abhaengigkeit.md)).

## Regeln für Code

- **Sprache:** Code, Bezeichner und Kommentare auf Englisch. Texte für Anwender (Meldungen, Exporte, Doku in der IDE) gehören in **beide** Sprachdateien des Moduls (`texts.properties` = Englisch, `texts_de.properties` = Deutsch, [ADR 0018](docs/adr/0018-deutsch-und-englisch.md)); Doku-Dateien auf Deutsch.
- **Codestil:** [ktlint](https://pinterest.github.io/ktlint/) mit dem offiziellen Kotlin-Stil; die CI prüft das.
- **Tests:** Jede Änderung an Verhalten braucht Tests. Für Compiler-Meldungen gilt: ein Testfall, der die Meldung auslöst, und einer, der sie nicht auslöst.
- **Entscheidungen:** Wer eine Architekturentscheidung trifft oder ändert, legt ein kurzes [ADR](docs/adr/) an.
- **KI-Unterstützung** ist willkommen. Solche Beiträge werden wie alle anderen geprüft und brauchen ebenso Tests.

## Ablauf

1. Für größere Änderungen zuerst ein Issue anlegen oder kommentieren.
2. Branch von `main` erstellen, z. B. `m2-geometrie-engine` oder `fix-parser-kommentare`.
3. Kleine, in sich abgeschlossene Commits mit aussagekräftiger Nachricht.
4. Pull Request gegen `main` öffnen; die CI muss grün sein.
5. Mindestens ein Review vor dem Zusammenführen.

## Sicherheitslücken

Sicherheitslücken bitte nicht als Issue melden, sondern privat, wie in [SECURITY.md](SECURITY.md) beschrieben.

## Lizenz deiner Beiträge

Mit einem Beitrag stimmst du zu, dass er unter der Lizenz des jeweiligen Teils veröffentlicht wird:

- Code: [Apache License 2.0](LICENSE)
- Sprachspezifikation in `docs/spec/`: [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/deed.de)

Übernimm keinen Code, keine Grafiken und keine Schliffentwürfe aus fremden Quellen, deren Lizenz das nicht erlaubt – auch nicht aus anderer Schliffdesign-Software.
