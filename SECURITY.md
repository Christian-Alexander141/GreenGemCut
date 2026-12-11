# Sicherheitslücken melden

Bitte melde Sicherheitslücken **nicht** als öffentliches Issue.

Nutze stattdessen die private Meldung von GitHub: Reiter **Security** → **Report a vulnerability**. Die Meldung sehen nur die Betreuer des Projekts. Wir antworten so bald wie möglich und sprechen mit dir ab, wann die Lücke öffentlich beschrieben wird.

## Was hilft uns

- Welcher Teil betroffen ist (z. B. IDE-Plugin, Handy-Empfang der Fotos, Greencode-Compiler, Kommandozeile)
- Version oder Commit
- Schritte, mit denen sich das Problem nachstellen lässt
- Was ein Angreifer damit erreichen kann

## Welche Versionen

Sicherheitskorrekturen gibt es für den neuesten Stand des Zweigs `main` und für die jeweils neueste Veröffentlichung.

## Besonders interessant

- **Handy-Empfang:** Während der Schliff-Assistent Fotos vom Handy empfängt, läuft ein kleiner HTTP-Server im lokalen Netz. Er ist nur mit dem Zufallsschlüssel aus dem QR-Code erreichbar und endet, sobald der Schritt oder der Assistent verlassen wird.
- **Greencode-Programme:** Ein `.grcode`-Programm soll später eine Schleifmaschine steuern. Alles, womit ein Programm die Prüfungen des Compilers umgehen kann, ist für uns eine Sicherheitslücke.
