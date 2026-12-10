# Projektantrag: GreenGemCut
## Entwicklung einer CAD- und Entwicklungsumgebung zur Standardisierung des Edelsteinschliffs durch die Beschreibungssprache Greencode

### 1. Projektbeschreibung

GreenGemCut ist eine spezialisierte CAD-Software für Edelsteinschleifer und Juweliere. Ziel des Projekts ist es, den Edelsteinschliff zu systematisieren, zu dokumentieren und langfristig zu standardisieren.

Dazu soll mit **Greencode** eine eigene Beschreibungssprache für den Edelsteinschliff entwickelt werden. Ein Schleifvorgang wird dabei in Form eines strukturierten und maschinenlesbaren Skripts beschrieben. Dieses Skript definiert unter anderem die Geometrie des Edelsteins, die einzelnen Facetten sowie die für den Schliff erforderlichen Winkel und Abmessungen.

GreenGemCut soll eine integrierte Entwicklungsumgebung (Integrated Development Environment, IDE) bereitstellen, in der Greencode erstellt, bearbeitet, überprüft und visualisiert werden kann.

Das Konzept orientiert sich hinsichtlich Bedienung und Funktionsumfang an etablierten Entwicklungsumgebungen wie IntelliJ IDEA und Android Studio. Die dort bewährten Funktionen – insbesondere Quelltexteditor, Compiler, Fehleranalyse und Emulator – sollen auf den Anwendungsbereich des Edelsteinschliffs übertragen werden.

### 2. Ausgangslage und Problemstellung

Der Edelsteinschliff ist ein anspruchsvolles Handwerk, bei dem zahlreiche geometrische und materialabhängige Faktoren berücksichtigt werden müssen.

Die Qualität und Reproduzierbarkeit eines Schliffs hängen unter anderem von folgenden Faktoren ab:

- Geometrie und Proportionen des Edelsteins
- Anzahl, Anordnung und Größe der Facetten
- Schleif- und Facettenwinkel
- Materialeigenschaften des verwendeten Edelsteins
- Erfahrung und individuelle Arbeitsweise des Schleifers

Schliffentwürfe und Arbeitsanweisungen sind bislang häufig an individuelle Erfahrungen, Zeichnungen oder nicht einheitliche Dokumentationsformen gebunden.

Dadurch entstehen Herausforderungen bei der Reproduzierbarkeit, Weitergabe, Überprüfung und maschinellen Umsetzung von Schliffentwürfen.

Es fehlt eine spezialisierte digitale Umgebung, in der Schliffe nach einer einheitlichen Sprache beschrieben, geometrisch geprüft und visualisiert werden können.

### 3. Projektziel

Das übergeordnete Ziel von GreenGemCut ist die Einführung eines digitalen Standards zur Beschreibung und Umsetzung von Edelsteinschliffen.

Hierzu soll Greencode als domänenspezifische Programmiersprache (Domain-Specific Language, DSL) entwickelt werden.

Die Software soll folgende Kernziele erfüllen:

1. **Standardisierung:** Einführung einer einheitlichen Beschreibungssprache für Edelsteinschliffe.
2. **Reproduzierbarkeit:** Schliffe sollen anhand eines Greencode-Skripts nachvollziehbar und wiederholbar hergestellt werden können.
3. **Fehlervermeidung:** Geometrische und materialabhängige Probleme sollen bereits bei der Erstellung eines Schliffskripts erkannt werden.
4. **Visualisierung:** Ein geschliffener Edelstein soll bereits vor seiner tatsächlichen Herstellung dreidimensional dargestellt werden können.
5. **Automatisierung:** Langfristig soll Greencode als Schnittstelle zwischen digitalem Schliffentwurf und autonomen Schleifmaschinen dienen.

### 4. Funktionaler Umfang

GreenGemCut soll zunächst aus drei zentralen Funktionsbereichen bestehen.

#### 4.1 Greencode-Editor

Der Greencode-Editor bildet die Arbeitsoberfläche für die Erstellung und Bearbeitung von Schliffskripten.

Er soll Funktionen moderner Entwicklungsumgebungen bereitstellen:

- Syntaxhervorhebung für Greencode
- Autovervollständigung von Befehlen und Parametern
- Fehleranzeige direkt im Skript
- Strukturierte Projekt- und Dateiverwaltung
- Vorlagen für häufig verwendete Schliffarten
- Dokumentation der Greencode-Befehle

Ein Schliffprojekt soll alle notwendigen Informationen enthalten, um einen Edelsteinschliff eindeutig zu beschreiben.

#### 4.2 Greencode-Compiler

Der Greencode-Compiler übersetzt ein Schliffskript in ein internes geometrisches Modell, das anschließend vom Schliff-Emulator dargestellt und weiterverarbeitet werden kann.

Neben der syntaktischen Überprüfung soll der Compiler eine fachliche und geometrische Plausibilitätsprüfung durchführen.

Dabei sollen insbesondere folgende Aspekte untersucht werden:

- Gültigkeit der verwendeten Befehle und Parameter
- Geometrische Konsistenz des Schliffentwurfs
- Einhaltung definierter Winkel- und Maßbereiche
- Überschneidungen oder geometrische Konflikte zwischen Facetten
- Symmetrie und korrekte Anordnung der Facetten
- Materialabhängige Einschränkungen und kritische Winkel
- Vereinbarkeit der gewählten Schliffparameter mit der definierten Schliffform

Fehler und Warnungen sollen verständlich ausgegeben und möglichst direkt der betreffenden Stelle im Greencode-Skript zugeordnet werden.

Für die Materialprüfung soll eine erweiterbare Materialdatenbank vorgesehen werden. Diese enthält die für die jeweiligen Berechnungen relevanten Eigenschaften der Edelsteinmaterialien.

#### 4.3 Schliff-Emulator

Der Schliff-Emulator stellt das Ergebnis eines Greencode-Skripts dreidimensional dar.

Nach erfolgreicher Verarbeitung des Skripts soll der Benutzer den daraus resultierenden Edelstein betrachten und untersuchen können.

Vorgesehene Funktionen:

- Interaktive 3D-Darstellung
- Freies Drehen und Zoomen des Edelsteins
- Darstellung einzelner Facetten
- Anzeige geometrischer Abmessungen und Winkel
- Aktualisierung der Darstellung nach Änderungen am Skript
- Visualisierung unterschiedlicher Schliffvarianten

In einer späteren Ausbaustufe soll die Darstellung um eine physikalisch orientierte Licht- und Materialsimulation erweitert werden, um auch optische Eigenschaften wie Lichtbrechung und interne Reflexion besser beurteilen zu können.

### 5. Technische Umsetzung

Als technische Grundlage ist die IntelliJ-Plattform vorgesehen. Das Projekt soll sich an der Architektur und Bedienphilosophie von IntelliJ IDEA Community Edition orientieren und ausgewählte Funktionen aus Android Studio übernehmen.

Die IntelliJ-Plattform bietet bereits grundlegende Komponenten für die Entwicklung eigener integrierter Entwicklungsumgebungen. Dazu gehören unter anderem ein leistungsfähiger Quelltexteditor sowie Schnittstellen für eigene Programmiersprachen, Code-Analysen und Erweiterungen.

Für GreenGemCut sollen insbesondere folgende technische Komponenten umgesetzt werden:

- Greencode-Sprachmodul zur Erkennung und Verarbeitung der Schleifsprache
- Parser zur Überführung des Quelltextes in eine interne Datenstruktur
- Compiler- und Validierungsmodul zur Prüfung der Schleifparameter
- Geometrie-Engine zur Berechnung des entstehenden Edelsteinkörpers
- 3D-Visualisierungskomponente für den Schliff-Emulator
- Materialdatenbank zur Verwaltung materialabhängiger Eigenschaften
- Projektverwaltung zur Speicherung und Organisation von Schliffprojekten

Als Programmiersprache kommen insbesondere Kotlin und Java infrage, da beide eng mit dem IntelliJ-Ökosystem verbunden sind.

Die technische Architektur soll modular aufgebaut werden, damit die einzelnen Komponenten unabhängig voneinander weiterentwickelt und später ergänzt werden können.

### 6. Perspektivische Erweiterung: Schnittstelle zu autonomen Schleifmaschinen

Ein langfristiges Entwicklungsziel ist die direkte Anbindung autonomer Edelsteinschleifmaschinen.

Hierzu soll GreenGemCut perspektivisch eine standardisierte Maschinenschnittstelle erhalten.

Ein validiertes Greencode-Skript soll dabei als Grundlage für die Übertragung der notwendigen Schleifparameter an eine kompatible Schleifmaschine dienen.

Denkbare Funktionen sind:

- Export maschinenlesbarer Schleifdaten
- Kommunikation mit unterschiedlichen Maschinensteuerungen
- Übertragung von Facettenpositionen und Schleifwinkeln
- Berücksichtigung maschinenspezifischer Parameter
- Rückmeldung des Maschinenstatus und des Bearbeitungsfortschritts

Die konkrete technische Umsetzung hängt von den verfügbaren Maschinen, deren Steuerungssystemen und den jeweiligen Kommunikationsprotokollen ab.

Diese Funktion ist ausdrücklich als perspektivische Erweiterung vorgesehen und nicht Voraussetzung für eine erste funktionsfähige Softwareversion.

### 7. Geplante Entwicklungsphasen

**Phase 1 – Konzeption und Spezifikation**

- Definition der grundlegenden Greencode-Syntax
- Entwicklung eines ersten Datenmodells für Edelsteinschliffe
- Festlegung der relevanten Materialparameter
- Konzeption der Softwarearchitektur

**Phase 2 – Entwicklung der Entwicklungsumgebung**

- Einrichtung der IntelliJ-Plattform
- Implementierung des Greencode-Editors
- Syntaxhervorhebung und grundlegende Codeverarbeitung
- Projekt- und Dateiverwaltung

**Phase 3 – Entwicklung des Compilers**

- Implementierung des Greencode-Parsers
- Aufbau der geometrischen Berechnungslogik
- Implementierung der Winkel- und Plausibilitätsprüfungen
- Integration der Materialdatenbank

**Phase 4 – Entwicklung des Schliff-Emulators**

- Anbindung der Geometrie-Engine
- Dreidimensionale Darstellung der berechneten Schliffe
- Interaktive Betrachtung und Untersuchung
- Verknüpfung von Editor, Compiler und Emulator

**Phase 5 – Erprobung und Weiterentwicklung**

- Entwicklung und Prüfung ausgewählter Referenzschliffe
- Validierung der geometrischen Berechnungen
- Fachliche Tests mit Edelsteinschleifern
- Optimierung der Bedienbarkeit und Fehleranalyse

**Phase 6 – Perspektivische Maschinenintegration**

- Untersuchung geeigneter Schleifmaschinen
- Definition einer Kommunikationsschnittstelle
- Entwicklung eines Maschinenprotokolls
- Erprobung der automatisierten Übertragung von Schleifdaten

### 8. Erwartete Ergebnisse und Nutzen

Mit GreenGemCut soll eine neue digitale Arbeitsgrundlage für den Edelsteinschliff entstehen.

Die Einführung von Greencode ermöglicht es, Schliffe unabhängig von individuellen Zeichnungen und persönlichen Arbeitsweisen strukturiert zu beschreiben.

Daraus ergeben sich folgende Vorteile:

- Einheitliche und nachvollziehbare Dokumentation von Schliffen
- Höhere Reproduzierbarkeit und Vergleichbarkeit
- Frühzeitige Erkennung geometrischer und materialabhängiger Probleme
- Vereinfachte Weitergabe und Archivierung von Schliffentwürfen
- Digitale Planung und Visualisierung vor der tatsächlichen Bearbeitung
- Langfristige Grundlage für die Automatisierung des Edelsteinschliffs

Darüber hinaus kann Greencode die Grundlage für einen übergreifenden digitalen Austauschstandard zwischen Edelsteinschleifern, Juwelieren, Konstrukteuren und Maschinenherstellern bilden.

### 9. Abgrenzung des ersten Entwicklungsziels

Im ersten Entwicklungsabschnitt liegt der Schwerpunkt auf einer funktionsfähigen Entwicklungsumgebung mit Greencode-Editor, Compiler und geometrischem 3D-Emulator.

Eine vollständige physikalische Lichtsimulation sowie die direkte Steuerung autonomer Schleifmaschinen sind nicht Bestandteil des ersten Entwicklungsziels.

Damit wird ein modularer Entwicklungsansatz verfolgt, bei dem zunächst die digitale Beschreibung, Prüfung und Visualisierung des Edelsteinschliffs realisiert wird. Weitere Funktionen können darauf aufbauend integriert werden.

### 10. Zusammenfassung

GreenGemCut verfolgt das Ziel, den Edelsteinschliff von einem überwiegend erfahrungsbasierten handwerklichen Prozess zu einem digital beschreibbaren, überprüfbaren und reproduzierbaren Verfahren weiterzuentwickeln.

Mit Greencode wird eine spezialisierte Schleifsprache geschaffen, die es ermöglicht, Edelsteinschliffe präzise zu definieren und perspektivisch auch automatisiert auszuführen.

Die Kombination aus Entwicklungsumgebung, Compiler, Materialprüfung und 3D-Emulator bildet dafür die technische Grundlage.

Langfristig soll GreenGemCut einen Beitrag zur Digitalisierung und Standardisierung des Edelsteinschliffs leisten.
