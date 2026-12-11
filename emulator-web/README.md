# emulator-web

3D-Ansicht des Schliff-Emulators für den HTML-Export einzelner Steine. Der Viewer zeichnet den Stein mit der 2D-Canvas-Schnittstelle des Browsers, ohne Fremdbibliothek, und lädt nichts aus dem Internet ([ADR 0012](../docs/adr/0012-html-export-ohne-fremdabrufe.md)). In der IDE zeichnet das Modul [`gem-viewer`](../gem-viewer) den Stein selbst. Hintergründe: [ADR 0006](../docs/adr/0006-viewer-im-browser.md), [ADR 0008](../docs/adr/0008-3d-ansicht-mit-eigenem-renderer.md) und [ADR 0012](../docs/adr/0012-html-export-ohne-fremdabrufe.md).

## Benutzen

Am einfachsten über die Kommandozeile – sie schreibt eine eigenständige HTML-Datei mit Viewer und Stein:

```bash
./gradlew :greencode-cli:installDist -Pgreengemcut.withoutIde=true
greencode-cli/build/install/greencode/bin/greencode build docs/spec/referenzschliffe/02-rundbrillant.grcode
# öffnet man dann im Browser: docs/spec/referenzschliffe/02-rundbrillant.html
```

Alternativ `index.html` direkt im Browser öffnen und eine mit `--export json` erzeugte Datei hineinziehen.

## Bedienung

- Ziehen dreht den Stein, Mausrad zoomt, rechte Maustaste oder Umschalttaste + Ziehen verschiebt.
- Klick auf eine Facette zeigt Name, Art, Winkel, Index und Fläche.
- Knöpfe für die Ansichten Krone, Pavillon, Seite und Perspektive; per Adresse auch direkt, z. B. `…html#view=pavilion`.

## Dateien

| Datei | Inhalt |
|---|---|
| `index.html` | Seite und Bedienelemente |
| `viewer.js` | Kamera, Licht, Zeichnen des Steins aus dem JSON, Auswahl von Facetten |

Die CLI bettet beide Dateien beim Build ein (`greencode-cli/build.gradle.kts`).
