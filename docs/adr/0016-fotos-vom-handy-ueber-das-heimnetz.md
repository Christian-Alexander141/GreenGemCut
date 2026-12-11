# 0016 – Fotos vom Handy über das Heimnetz empfangen

Status: angenommen
Datum: 2026-12-11

## Kontext

- **Problem:** Der lästigste Schritt beim Rohstein-Erfassen ist die Übertragung der 20–40 Fotos vom Handy auf den Rechner ([ADR 0009](0009-rohstein-aus-fotos.md)): USB-Kabel, Cloud-Dienst oder Messenger – jeder Weg ist umständlich, und Cloud-Dienste schicken die Fotos ins Internet.
- **Rahmenbedingungen:** Alte Handys sind im Einsatz (z. B. Android 5, Sailfish), deren Browser nur ES5-JavaScript können. Der Rechner läuft in der Werkstatt meist im Heim-WLAN.

## Optionen

- **WLAN-Empfangsseite auf dem Rechner:** Der Rechner betreibt einen kleinen HTTP-Server, das Handy lädt die Fotos direkt hoch (QR-Code oder abgetippte Adresse).
- **USB + adb:** Kabel nötig, `adb` auf dem Rechner, umständlich in der Werkstatt.
- **Eigene App:** zusätzliche Installation auf dem Handy, mehr Pflege, kein Mehrwert gegenüber der Webseite.

## Entscheidung

- **WLAN-Empfangsseite:** `PhotoReceiver` in `gem-scan` (`org.greengemcut.scan.receive`), ein schlichter `com.sun.net.httpserver.HttpServer` auf allen Netzwerkadressen, nur mit Java-Mitteln (ADR 0001).
  - Die Seite liegt unter einem zufälligen Token (16 Byte `SecureRandom`, Base32 klein, 26 Zeichen). Ohne Token gibt es nur 404, kein Verzeichnislisting.
  - Empfang nur, solange die Seite offen ist (`AutoCloseable`); das Plugin schließt den Empfänger, wenn die Assistentenseite verlassen wird.
  - Nur Bilder: JPEG oder PNG (Magic Bytes), höchstens 30 MB pro Foto, sonst 413/415. Speichern als `foto-001.jpg` …, nie überschreiben, atomar verschieben.
  - Jedes Foto wird sofort mit `PhotoCheck` geprüft und das Ergebnis (✓/✗ + Meldung) geht als JSON an die Seite.
  - Die Empfangsseite ist eine einzelne HTML-Ressource mit ES5-JavaScript (kein `fetch`, keine Pfeilfunktionen, kein `let`/`const`/`Promise`), damit auch Android 5 sie rendert; Uploads seriell per `XMLHttpRequest` mit Fortschrittsanzeige.
  - Content Security Policy wie beim HTML-Export (ADR 0012): `default-src 'none'`, `connect-src 'self'` – die Seite lädt nichts von außen und sendet nichts wohin.
  - QR-Code der Adresse wird mit BoofCV erzeugt und in der IDE angezeigt.

## Folgen

- **Kein App-Zwang:** Jedes Handy mit WLAN und Browser geht, auch Android 5 und Sailfish.
- **Firewall:** Beim ersten Mal fragt z. B. die Windows-Firewall nach eingehenden Verbindungen – „Private Netzwerke“ erlauben (steht in der Anleitung).
- **Schutz:** Der zufällige Token macht die Seite praktisch unauffindbar; nur Bilder werden angenommen; nichts verlässt das Heimnetz; der Server läuft nur solange die Seite offen ist.
- **ADR 0012 bleibt gewahrt:** Weder die Seite noch der Server rufen etwas aus dem Internet ab oder senden dorthin.
- **Netzwerk:** Es werden nur private IPv4-Adressen angezeigt (192.168/16 zuerst, dann 10/8, dann 172.16/12), keine Loopback-, Docker- oder virtuellen Schnittstellen. Gibt es keine, zeigt die IDE einen Hinweis.
