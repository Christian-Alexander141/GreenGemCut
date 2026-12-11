# 0006 – 3D-Viewer als eigenständige Webseite mit three.js

Status: für three.js und das CDN ersetzt durch [0012](0012-html-export-ohne-fremdabrufe.md); Exportformat und eigenständige HTML-Datei weiter gültig
Datum: 2026-12-10

## Kontext

Der Durchstich (M2) soll einen Schliff vom Skript bis zur 3D-Ansicht zeigen. Die Einbettung in die IDE über JCEF folgt erst in M5. Bis dahin soll man Ergebnisse ohne IDE ansehen und weitergeben können, z. B. an Alex Schmitt für die fachliche Prüfung.

## Entscheidung

- Der Viewer (`emulator-web/`) ist eine einzelne HTML-Seite mit einem JavaScript-Modul und nutzt [three.js](https://threejs.org/) 0.187.0.
- Der Compiler exportiert den Stein als JSON (`greengemcut-gem`, Version 1): Facetten mit Name, Art, Winkel, Index, Normale und Eckpunkten sowie Maße und Material.
- `greencode build` schreibt standardmäßig eine **eigenständige HTML-Datei**: Viewer und Stein-JSON stehen direkt in der Seite (`window.GEM_DATA`). Die Datei lässt sich per Doppelklick öffnen oder verschicken.
- three.js wird vorerst über eine Import-Map vom CDN jsDelivr mit fester Version geladen.
- Ansichten lassen sich per Adresszusatz wählen (`#view=crown`, `pavilion`, `side`, `perspective`), damit auch automatische Bildschirmfotos möglich sind.

## Folgen

- Kein JavaScript-Build und keine npm-Abhängigkeiten im Projekt; der Viewer ist sofort lauffähig.
- Zum Anzeigen ist eine Internetverbindung nötig, und das CDN erfährt, dass die Seite geöffnet wurde. Die IDE bettet den Viewer nicht ein, sondern zeichnet den Stein selbst ([ADR 0008](0008-3d-ansicht-mit-eigenem-renderer.md)).
- Das JSON-Format ist die Schnittstelle zwischen Compiler und Viewer. Änderungen daran erhöhen die Formatversion.
