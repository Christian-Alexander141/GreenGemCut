# 0013 – Editor-Unterstützung auf Basis des Kern-Parsers statt eigener PSI-Grammatik

Status: angenommen
Datum: 2026-12-11

## Kontext

**Ziel:** M4 verlangt Syntaxfarben, Fehler beim Tippen, Vervollständigung, Strukturansicht und Schnelldokumentation für `.grcode`-Dateien.

**Der übliche Weg:** Plugins für die IntelliJ Platform beschreiben ihre Sprache meist ein zweites Mal als Grammatik (Grammar-Kit) und erzeugen daraus einen PSI-Baum.

**Die Ausgangslage bei GreenGemCut:**

- **Vorhandener Parser:** Der Kern hat schon einen Lexer und einen fehlertoleranten Parser mit genauen Positionen (`greencode-lang`).
- **Compiler:** Er prüft das Skript mit rund 60 Meldungen.
- **Zweite Grammatik:** Sie müsste bei jeder Sprachänderung mitgepflegt werden und könnte unbemerkt vom Compiler abweichen.

## Entscheidung

- **Editor-Lexer im Kern:** `HighlightingLexer` in `greencode-lang` ordnet jedes Zeichen einem Token zu, auch Kommentaren und Leerraum. Er lässt sich mitten im Text neu starten.
  - Ein Test prüft, dass seine Tokens für die Referenzschliffe und für 500 Zufallstexte dieselben sind wie die des Parser-Lexers.
- **Flacher PSI-Baum:** Das Plugin baut nur eine Liste von Tokens unter der Datei. Das reicht für Kommentare, Klammern, Faltung und Schnelldokumentation.
- **Struktur aus dem Kern-Parser:** Alles, was die Struktur braucht, holt sich das Plugin aus dem Syntaxbaum des Kern-Parsers. Der Baum wird zwischengespeichert, bis sich die Datei ändert. Das betrifft:
  - Facettennamen färben,
  - Sprung zur Facette bei `meet`,
  - Strukturansicht,
  - Faltung.
- **Fehler im Editor:** Sie kommen direkt vom Compiler, als externe Prüfung im Hintergrund, mit Meldungscode.
- **Vervollständigung:** Was an der Schreibmarke passt, entscheidet `CompletionAnalyzer` im Kern. Das ist ohne IDE testbar und später auch für andere Editoren nutzbar.
- **Schnelldokumentation:** Sie kommt aus `KeywordDocs` (Kern, nach der Spezifikation) und der Materialdatenbank. Ein Test prüft, dass jedes Schlüsselwort beschrieben ist.

## Folgen

- **Eine Quelle für die Sprache:** Was der Compiler versteht, versteht auch der Editor; Meldungen erscheinen an derselben Stelle wie in `greencode check`.
- **Keine Umbenennung über PSI-Referenzen:** Funktionen, die echte PSI-Referenzen voraussetzen, gibt es vorerst nicht: Umbenennen (Rename) und „Find Usages“. Der Sprung zur Deklaration läuft über einen eigenen Handler. Werden diese Funktionen gebraucht, lassen sich Referenzen später auf den flachen Baum setzen.
- **Rechenaufwand:** Der Compiler läuft nach jeder Tipp-Pause im Hintergrund; bei Schliffen mit 100 Facetten dauert das Millisekunden.
