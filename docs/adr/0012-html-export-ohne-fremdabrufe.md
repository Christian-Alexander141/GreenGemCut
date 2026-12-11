# 0012 – HTML-Export ohne Fremdbibliothek und ohne Abrufe aus dem Internet

Status: angenommen
Datum: 2026-12-11
Ersetzt: [ADR 0006](0006-viewer-im-browser.md), soweit es um three.js und das CDN geht

## Kontext

- **Bisher:** Der Viewer im HTML-Export lud three.js beim Öffnen vom CDN jsDelivr ([ADR 0006](0006-viewer-im-browser.md)).
- **Problem Datenschutz:** Wer eine exportierte Datei öffnet, schickt seine IP-Adresse an den Betreiber des CDN. Stellt ein Schleifer die Datei auf seine Website, betrifft das alle Besucher. Das Landgericht München I hat für eingebundene Google Fonts entschieden, dass eine solche Übermittlung ohne Einwilligung gegen die DSGVO verstößt (Urteil vom 20.01.2022, 3 O 17493/20).
- **Problem Offline:** Ohne Internetverbindung blieb die Seite leer, etwa in der Werkstatt.
- **Ausgangslage:** Ein geschliffener Stein ist konvex, denn er ist der Schnitt von Facettenebenen ([ADR 0005](0005-geometriemodell-und-schnittvorgaben.md)). Für einen konvexen Körper genügt es, die Facetten zu zeichnen, die zur Kamera zeigen. Eine 3D-Bibliothek ist dafür nicht nötig. Die IDE zeichnet den Stein schon so ([ADR 0008](0008-3d-ansicht-mit-eigenem-renderer.md)).

## Entscheidung

- **Eigener Viewer:** `emulator-web/viewer.js` zeichnet den Stein mit der 2D-Canvas-Schnittstelle des Browsers. Er enthält keinen fremden Code.
  - Er hat dieselbe Bedienung wie bisher: Drehen, Verschieben, Zoomen, Ansichten, Facette anklicken.
- **Keine Abrufe:** Die exportierte Seite enthält eine Content Security Policy mit `default-src 'none'`. Der Browser lädt dann nichts nach, auch wenn später versehentlich eine Adresse in den Viewer gerät. Ein Test prüft das.
- **Steindaten:** Sie werden so eingebettet, dass ein Steinname wie `</script>` das Skript nicht beenden kann (`<` als `<`).
- **Klassisches Skript:** `emulator-web/index.html` lädt `viewer.js` als klassisches Skript statt als Modul. Damit funktioniert die Seite auch direkt aus dem Dateisystem, ohne lokalen Webserver.

## Folgen

- **Datenschutz und Offline:** Exportierte Dateien lassen sich ohne Internet öffnen und weitergeben, ohne dass Dritte davon erfahren.
- **Lizenzen:** three.js (MIT) muss nicht mehr genannt werden.
- **Darstellung:** Sie ist etwas einfacher als mit WebGL: flache Facetten mit Licht und Glanz, keine Kantenglättung zwischen Facetten. Für die Beurteilung des Schliffs reicht das.
- **Format:** Das JSON-Format `greengemcut-gem` bleibt unverändert.
