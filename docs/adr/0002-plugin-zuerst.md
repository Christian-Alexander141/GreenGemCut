# 0002 – Plugin zuerst, eigenständige Anwendung zu Release 1.0

Status: ersetzt durch 0007
Datum: 2026-12-10

## Kontext

Der Projektantrag sieht eine eigene Entwicklungsumgebung nach dem Vorbild von Android Studio vor. Eine eigene IDE-Distribution erfordert aber erheblichen Zusatzaufwand: eigener Build der Plattform, Branding, Installer, Update-Kanal. Gleichzeitig sollen Schleifer keine Programmierumgebung installieren müssen, wenn GreenGemCut eine Alternative zu kommerzieller Schliffdesign-Software sein soll.

## Entscheidung

Bis Release 0.1 wird GreenGemCut als Plugin für IntelliJ IDEA entwickelt und ausgeliefert. Für Release 1.0 entsteht auf derselben Codebasis eine eigenständige Anwendung (Ausbaustufe A3 im Projektplan).

## Folgen

- Schneller Start: Editor, Fehleranzeige und Tests stehen über die Plattform sofort zur Verfügung.
- Die Plugin-Funktionen müssen so gebaut werden, dass sie in der eigenständigen Anwendung unverändert funktionieren (nur `com.intellij.modules.platform`, keine Abhängigkeit von Java- oder IDEA-spezifischen Plugins).
- Bis Release 1.0 ist die Zielgruppe auf Nutzer beschränkt, die IntelliJ IDEA installieren.
