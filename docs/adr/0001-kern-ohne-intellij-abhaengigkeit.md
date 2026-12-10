# 0001 – Kernmodule ohne IntelliJ-Abhängigkeit

Status: angenommen
Datum: 2026-12-10

## Kontext

GreenGemCut nutzt die IntelliJ-Plattform als Editor und Oberfläche. Parser, Compiler, Geometrie-Engine und Materialdatenbank werden aber auch außerhalb der IDE gebraucht: im Kommandozeilenwerkzeug, für Exporte, in Tests und später für die Maschinenschnittstelle und eine eigenständige Anwendung.

## Entscheidung

Das Projekt ist ein Gradle-Multimodulprojekt. Nur das Modul `intellij-plugin` hängt von der IntelliJ-Plattform ab. Die Kernmodule `greencode-lang`, `gem-geometry`, `gem-materials` und `greencode-compiler` sind reine Kotlin/JVM-Bibliotheken; `greencode-cli` baut darauf auf.

Gemeinsame Build-Einstellungen liegen als Konventions-Plugins in `build-logic/`:

- `greengemcut.kotlin-base`: Kotlin, Java-21-Bytecode, ktlint
- `greengemcut.kotlin-library`: zusätzlich Kotlin-Standardbibliothek und JUnit

## Folgen

- Kernlogik ist schnell und ohne IDE testbar.
- Die Kernmodule lassen sich mit `-Pgreengemcut.withoutIde=true` bauen, ohne IntelliJ IDEA herunterzuladen (mehrere GB).
- Das Plugin braucht neben dem Compiler-Parser eine eigene PSI-Grammatik für Editorfunktionen. Ein gemeinsamer Testkorpus stellt sicher, dass beide dieselbe Sprache akzeptieren.
