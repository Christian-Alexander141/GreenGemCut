# Rechtsprüfung GreenGemCut

Stand: 12.12.2026 · zweite Prüfung: Pakete 1 und 2 von Release 0.1 bis Commit `ee025ed`, vor allem der GemCad-Import (Abschnitt 10) · erste Prüfung: 11.12.2026, Branch `lizenz-apache-2.0` (Commit 77de08b), das daraus gebaute `.deb` und die Quellen der IntelliJ Platform 2026.3.1, am selben Tag ergänzt um das Geschäftsmodell und die geplante Schleifmaschine (Abschnitte 5.4 und 5.5)

> **Hinweis:** Diese Prüfung ist keine Rechtsberatung. Sie zeigt, wo das Projekt Pflichten aus Lizenzen und Gesetzen hat und wie es sie erfüllt. Vor bezahltem Support, vor dem Bau der Schleifmaschine und vor einer Markenanmeldung sollte eine Anwältin oder ein Anwalt draufschauen (Abschnitt 8).

## Ergebnis in Kürze

**Gesamtbild:** Ernste Verstöße gibt es keine. Bisher ist außer dem ersten Commit nichts veröffentlicht, und es gibt kein Release. Die Lücken unten hätten sich erst mit dem ersten Release ausgewirkt. Behoben sind sie jetzt; offen sind nur Entscheidungen, die beim Projektinhaber liegen.

**Zweite Prüfung (12.12.2026, Abschnitt 10):** Seit dem 11.12.2026 ist der Stand bis `8d92dbe` auf GitHub öffentlich; ein Release gibt es weiter nicht. Auch die Pakete 1 und 2 bringen keine ernsten Befunde. Im GemCad-Import waren zwei Sicherheitsfehler; sie sind behoben. Dazu kommen Hinweise zu fremden Entwürfen und zur Marke GemCad sowie ein berichtigter Datenschutztext (Zeilen 16 bis 19).

| # | Bereich | Befund | Gewicht | Stand |
|---|---|---|---|---|
| 1 | Lizenz LGPL (trove4j) | Quellcode von trove4j wurde nicht mitgeliefert; CERN-Hinweis fehlte | hoch | behoben |
| 2 | Lizenzen allgemein | Kommandozeilen-Archiv und Plugin-ZIP enthielten weder `LICENSE` noch `NOTICE` noch LGPL-Text | hoch | behoben |
| 3 | Datenschutz | HTML-Export lud three.js vom CDN: IP-Adresse jedes Betrachters ging an Dritte | hoch | behoben |
| 4 | Lizenz GPL (JetBrains Runtime) | Kein Hinweis, wo der Quellcode der mitgelieferten Java-Laufzeit zu bekommen ist | mittel | behoben, **Angebot bestätigen** (Abschnitt 1.4) |
| 5 | Datenschutz | Plugin-Update-Prüfung schickt eine Maschinen-ID an JetBrains | mittel | Maschinen-ID abgeschaltet, Rest dokumentiert |
| 6 | Datenschutz | Fehlerdialog bot für GreenGemCut-Fehler nur „Report to JetBrains“ an | mittel | eigener Melder über GitHub |
| 7 | Lizenz Apache 2.0 | Geänderte Plattform-Datei ohne Änderungsvermerk | niedrig | behoben |
| 8 | Haftung | Schliffvorschläge ohne Hinweis, dass der Schleifer sie prüfen muss | mittel | Hinweis in jeder erzeugten Datei |
| 9 | Persönlichkeitsrecht | Der Fachexperte wird in öffentlichen Dokumenten mit Namen genannt und beschrieben | mittel | erledigt: Einwilligung liegt vor |
| 10 | Marken | Namen „GreenGemCut“ und „Greencode“ nicht recherchiert | mittel | **offen:** Vorrecherche im Web ohne Konflikt (Abschnitt 10.3), Registerrecherche vor Release 0.1 |
| 11 | Plugin-Marktplatz | Nutzung des JetBrains Marketplace durch eine fremde IDE nicht ausdrücklich geregelt | niedrig | **offen: entscheiden** |
| 12 | Verhaltenskodex | Bearbeitung des Contributor Covenant ohne Lizenzangabe (CC BY 4.0) | niedrig | behoben |
| 13 | Geschäftsmodell | Bezahlter Support kann GreenGemCut zum Produkt im Sinne von Cyber Resilience Act und Produkthaftung machen | hoch, sobald Support verkauft wird | **offen: vor dem ersten Supportvertrag entscheiden** (Abschnitt 5.4) |
| 14 | Schleifmaschine | Auch eine selbst gebaute, nur intern genutzte Maschine muss vor der ersten Inbetriebnahme die Maschinenverordnung erfüllen (CE-Kennzeichnung) | hoch | Anforderungen an die Software in Plan A5 übernommen (Abschnitt 5.5) |
| 15 | Patente | Nutzung im eigenen Betrieb ist nicht privat; die Ausnahme für private Nutzung hilft dann nicht | mittel | **offen: Patentrecherche vor dem Bau der Maschine** (Abschnitt 4) |
| 16 | Sicherheit (GemCad-Import) | Präparierte `.asc`-Datei: Absturz bei `g 0`, Speicher voll bei sehr vielen Facetten | mittel | behoben (Abschnitt 10.1) |
| 17 | Urheber- und Designrecht (GemCad-Import) | Fremde Schliffentwürfe können geschützt sein; ein Hinweis fehlte | mittel | Hinweis in der Benutzeranleitung; Designer- und Copyright-Zeilen bleiben erhalten |
| 18 | Marken (GemCad) | Name einer fremden Software in Menü und Doku | niedrig | zulässig; Hinweis „nicht verbunden“ ergänzt |
| 19 | Datenschutz | Text sagte, der Aufnahmeort verlasse das Handy nicht; tatsächlich entfernt ihn erst der Rechner, und das WLAN ist unverschlüsselt | niedrig | Text berichtigt (Abschnitt 10.2) |

**In Ordnung, ohne Änderung:**

- eigene Lizenz,
- Lizenzen von BoofCV, EJML, DDogleg und GeoRegression,
- Materialdaten und Referenzschliffe,
- Schriften im PDF,
- Markenhinweis zu JetBrains,
- Nennung von Gem Cut Studio,
- Fotos und Rohsteindaten,
- neue Produkthaftung und Cyber Resilience Act, solange GreenGemCut kostenlos verteilt und kein Support mit Gewinn verkauft wird (Abschnitt 5.4).

---

## 1. Lizenzen und Urheberrecht

### 1.1 Eigene Lizenz

- **Lizenzwechsel:** Die Umstellung von AGPL-3.0 auf Apache 2.0 ([ADR 0011](adr/0011-apache-lizenz.md)) war zulässig, weil es nur einen Urheber gibt.
- **GitHub zeigt noch die AGPL:** Öffentlich ist bisher nur der erste Commit, und der enthält die AGPL. Das ändert sich mit dem ersten Push von `main`.
- **Beiträge:**
  - Neue Beiträge stehen nach Abschnitt 5 der Apache-Lizenz automatisch unter Apache 2.0.
  - `CONTRIBUTING.md` sagt das ausdrücklich.
  - Eine Beitragsvereinbarung (CLA) ist nicht nötig.
- **KI-unterstützter Code:**
  - Teile des Codes sind mit KI-Unterstützung entstanden. Ob daran in jedem Fall ein Urheberrecht entsteht, ist rechtlich ungeklärt.
  - Für die Nutzung durch andere ändert das nichts: Sie dürfen den Code in jedem Fall verwenden.
  - Schwächer wird höchstens die Möglichkeit, die Lizenz gegen Dritte durchzusetzen.

### 1.2 trove4j (LGPL 2.1) – behoben

**Befund:**

- BoofCV braucht trove4j 3.0.3 zur Laufzeit. Ein Versuch ohne die Bibliothek schlug fehl: Die Kamerakalibrierung bricht mit `NoClassDefFoundError: gnu/trove/map/TIntObjectMap` ab.
- Wer die Bibliothek als Binärdatei weitergibt, muss ihren vollständigen Quellcode beilegen oder vom selben Ort anbieten (LGPL 2.1, Abschnitt 4). Das geschah bisher nicht.
- Zwei Klassen (`HashFunctions`, `PrimeFinder`) stammen vom CERN. Ihre Lizenz verlangt den Copyright-Hinweis in der Begleitdokumentation; er fehlte in `NOTICE`.

**Behebung:**

- **Neue Bau-Regel:** `build-logic/src/main/kotlin/greengemcut.legal-files.gradle.kts` lädt das Quell-Archiv `trove4j-3.0.3-sources.jar` von Maven Central. Es legt das Archiv mit `LICENSE`, `NOTICE` und dem LGPL-Text in jede Auslieferung.
- **Versionsprüfung:** Der Bau bricht ab, wenn BoofCV einmal eine andere trove4j-Version mitbringt als die, deren Quellen beiliegen.
- **NOTICE:** Sie enthält jetzt den CERN-Hinweis und den Ort der Quellen.
- **Austauschbarkeit:** trove4j liegt weiter unverändert als eigene JAR-Datei bei und ist vom Nutzer austauschbar (LGPL 2.1, Abschnitt 6).

### 1.3 Lizenztexte in allen Auslieferungen – behoben

**Befund:** Nach Abschnitt 4 der Apache-Lizenz muss jede Weitergabe eine Kopie der Lizenz und die `NOTICE`-Datei enthalten. Das `.deb` und die IDE hatten sie bereits, zwei Auslieferungen nicht:

- **Kommandozeilenwerkzeug:** `installDist` und `distZip` enthielten keine Lizenzdateien.
- **Plugin-ZIP:** Es wird bei jedem CI-Lauf als Artefakt veröffentlicht und enthielt ebenfalls keine.

**Behebung:**

- **Kommandozeile und Plugin:** Beide enthalten jetzt `LICENSE`, `NOTICE` und `licenses/` (LGPL-Text, trove4j-Quellen).
- **IDE:** Sie übernimmt die Dateien aus dem Plugin in ihren Ordner `license/`; `GreenGemCutProperties.copyAdditionalFiles` prüft, dass sie vorhanden sind.
- **NOTICE:** Sie nennt zusätzlich die JetBrains-Annotations (Apache 2.0), die im Kommandozeilenwerkzeug liegen.

### 1.4 JetBrains Runtime und andere Copyleft-Teile der IDE – behoben, Angebot bestätigen

**Befund:**

- **JetBrains Runtime:** Die IDE enthält die Java-Laufzeit von JetBrains (`jbr/`) unter GPL 2 mit Classpath Exception. Wer sie weitergibt, muss den Quellcode beilegen oder schriftlich anbieten (GPL 2, Abschnitt 3).
- **Weitere Bibliotheken der Plattform:**
  - LGPL 2.1, z. B. JetBrains' trove4j-Fork und java-atk-wrapper,
  - MPL 2.0 (Rhino),
  - EPL 1.0/2.0 (pty4j, mvstore, lsp4j),
  - CDDL 1.1 (JAXB).
- **Pflichten dieser Lizenzen:** Sie verlangen bei der Weitergabe, dass man mitteilt, wo der Quellcode erhältlich ist. `third-party-libraries.html` der Plattform nennt für jede Bibliothek die Quelle; das deckt den Hinweis ab.

**Behebung:**

- **NOTICE:** Sie nennt jetzt die JetBrains Runtime mit Lizenz, die Stelle der Versionsangabe (`jbr/release`) und das Quell-Repository.
- **Schriftliches Angebot:** Sie enthält außerdem ein **schriftliches Angebot**: Auf Anfrage liefert das Projekt den Quellcode dieser Teile noch drei Jahre nach der letzten Weitergabe einer Version, kostenlos als Download.

**Bitte bestätigen:** Das Angebot ist eine Zusage des Projekts. Sie wird mit dem ersten Release wirksam.

- **Wenn du sie nicht geben willst:** Lege jedem Release das Quellarchiv der enthaltenen JBR-Version bei. Das Archiv gibt es als Download des passenden Tags im Repository [JetBrains/JetBrainsRuntime](https://github.com/JetBrains/JetBrainsRuntime). Danach den Absatz in `NOTICE` streichen.
- **Wenn du sie gibst:** Die Anfragen lassen sich aus denselben Quellen bedienen.

### 1.5 Geänderte Plattform-Datei – behoben

**Befund:** Geänderte Dateien müssen einen deutlichen Änderungsvermerk tragen (Apache 2.0, Abschnitt 4b). Der Patch `ide/patches/0001-…` änderte `AppUIUtil.kt` ohne einen solchen Vermerk.

**Behebung:**

- **Vermerk:** Die geänderte Zeile trägt jetzt den Kommentar „Changed for GreenGemCut“.
- **setup.sh:** Das Skript meldet verständlich, wenn eine ältere Fassung eines Patches schon angewendet ist.

`ide/product/installers.cmd` hatte den Vermerk bereits.

### 1.6 Verhaltenskodex – behoben

**Befund:** `CODE_OF_CONDUCT.md` ist eine Bearbeitung des Contributor Covenant. Dessen Lizenz CC BY 4.0 verlangt Namensnennung, Lizenzangabe und einen Hinweis auf die Bearbeitung.

**Behebung:** Der Kodex nennt das jetzt.

### 1.7 In Ordnung

- **BoofCV, EJML, DDogleg, GeoRegression:** Apache 2.0. Ihre JAR-Dateien enthalten keine `NOTICE`-Dateien, die weiterzugeben wären.
- **Materialdaten** (`materials.json`): Brechungsindex, Härte und Dichte sind Fakten und nicht urheberrechtlich geschützt. 14 Einträge sind keine „wesentliche“ Entnahme aus einer fremden Datenbank (§ 87b UrhG).
- **Referenzschliffe:** Sie sind eigene Beschreibungen klassischer Schliffe (Rundbrillant, Treppenschliff usw.), die seit langem gemeinfrei sind. Fremde Schliffdiagramme wurden nicht übernommen; `CONTRIBUTING.md` verbietet das.
- **Scanbogen (PDF):**
  - Er nutzt die Standardschrift Helvetica, ohne sie einzubetten; dafür ist keine Schriftlizenz nötig.
  - Die Markierungen erzeugt BoofCV.
- **Schriften und Symbole der IDE:**
  - Logos und Symbole sind eigene.
  - Die Schriften der Plattform (JetBrains Mono, Inter) stehen unter der OFL. Ihre Lizenz steht in `third-party-libraries.html`.

## 2. Datenschutz

### 2.1 HTML-Export – behoben

**Befund:**

- **Was geschah:** Jede exportierte HTML-Datei lud beim Öffnen three.js von `cdn.jsdelivr.net`. Damit ging die IP-Adresse jedes Betrachters an den CDN-Betreiber.
- **Rechtsprechung:** Das LG München I hat das für eingebundene Google Fonts als Verstoß gegen die DSGVO gewertet und Schadensersatz zugesprochen (Urteil vom 20.01.2022, 3 O 17493/20).
- **Wer betroffen gewesen wäre:** Schleifer, die einen Export auf ihre Website stellen.

**Behebung** ([ADR 0012](adr/0012-html-export-ohne-fremdabrufe.md)):

- **Eigener Viewer:** Er zeichnet mit der Canvas-Schnittstelle, ohne Fremdbibliothek.
- **Sicherheitsregel:** Die exportierte Datei enthält eine Content Security Policy `default-src 'none'`. Der Browser lädt dann nichts nach.
- **Tests:** Sie prüfen, dass der Export keine externen Adressen enthält.
- **Steinnamen:** Ein Name wie `</script>` kann aus dem eingebetteten Skript nicht mehr ausbrechen.

### 2.2 Fotos und Rohsteindaten – in Ordnung

Fotos werden nur lokal gelesen. `.rough.json` und Kontrollbilder enthalten:

- keine Bilddaten,
- keine EXIF-Angaben (auch keinen Aufnahmeort),
- keine Dateipfade und keinen Benutzernamen.

Der Programmcode von GreenGemCut baut keine einzige Netzwerkverbindung auf; einzige Adresse im Code ist der Link zum GitHub-Repository.

### 2.3 Verbindungen der IDE-Plattform – entschärft, dokumentiert

**Plugin-Update-Prüfung:**

- **Was die Plattform tut:** Sie prüft beim Start und dann regelmäßig auf Plugin-Updates beim JetBrains Marketplace (voreingestellt).
- **Was dabei übertragen wird:** IP-Adresse, Build-Nummer, Betriebssystem, Plugin-Kennungen und eine anonymisierte Maschinen-ID. Die Maschinen-ID ist ein Hash aus Rechnerkennung und Benutzername, also ein pseudonymes Datum.
- **Behebung:** Die GreenGemCut-IDE schaltet die Maschinen-ID beim Start ab (`ide/product/customization/…/GreenGemCutPrivacyDefaults.kt`).
- **Was bleibt:** Die Update-Prüfung selbst bleibt eingeschaltet, damit Sicherheitsupdates von Plugins ankommen.
- **Dokumentation:** [`docs/datenschutz.md`](datenschutz.md) beschreibt, wie man die Prüfung abschaltet.

**Fehlerberichte:**

- **Befund:** Der Fehlerdialog bot bei GreenGemCut-Fehlern „Report to JetBrains“ an. Solche Berichte gehören nicht zu JetBrains.
- **Behebung:** GreenGemCut hat jetzt einen eigenen Fehlermelder. Er öffnet einen vorausgefüllten GitHub-Bericht im Browser; Pfade im Benutzerordner sind gekürzt. Abgeschickt wird erst, wenn der Nutzer es selbst tut.
- **Plattform-Fehler:** Bei Fehlern in der Plattform bleibt „Report to JetBrains“. Das sendet nur auf Klick.

**Nutzungsstatistik:**

- **Was die Plattform braucht:** Einen Zielserver in der Produktdefinition und eine Einwilligung.
- **Stand bei GreenGemCut:** Weder das eine noch das andere ist eingerichtet. Es werden also keine Statistikdaten gesendet.

**IDE-Updates:** Es gibt keinen Update-Server. Damit entfallen auch die Installations-ID und die Maschinen-ID, die die Plattform an Update-Server von JetBrains-Produkten schickt.

**Noch zu prüfen:** Ob ein Netzwerkmitschnitt beim ersten Start der IDE genau diese Verbindungen zeigt, ist noch nicht geprüft. Das gehört zum Installationstest vor Release 0.1.

### 2.4 Namen in öffentlichen Dokumenten – erledigt

**Stand 11.12.2026:** Der Projektinhaber hat bestätigt, dass der Fachexperte mit der Namensnennung einverstanden ist. Die Dokumente bleiben, wie sie sind. Der folgende Befund bleibt als Begründung stehen.

**Befund:**

- **Wo der Name steht:** `README.md`, `docs/projektplan.md` und `docs/fachfragen.md` nennen den Fachexperten mit vollem Namen.
- **Was sie über ihn sagen:** Sie beschreiben ihn, etwa „hat nur sehr wenig Zeit“, und planen Termine mit ihm.
- **Warum das zählt:** Mit dem ersten Push von `main` wird das öffentlich. Die Veröffentlichung personenbezogener Daten im Internet ist keine private Tätigkeit mehr und braucht eine Rechtsgrundlage, in der Regel seine Einwilligung.

**Falls er die Einwilligung später widerruft:** Den Namen durch die Rolle ersetzen („der Fachexperte“, „ein Edelsteinschleifer“). Nach dem Push steckt der Name in der öffentlichen Git-Historie; sie lässt sich dann nur noch mit Aufwand für alle bereinigen.

## 3. Marken und Namen

### 3.1 JetBrains – in Ordnung

**Vorhanden:**

- **Hinweis:** README und NOTICE sagen, dass GreenGemCut auf der IntelliJ Platform beruht, dass „IntelliJ“ und „JetBrains“ Marken der JetBrains s.r.o. sind und dass GreenGemCut kein JetBrains-Produkt ist.
- **Eigene Gestaltung:** Die IDE hat eigenen Namen, eigene Logos und eigenen Startbildschirm. JetBrains-Logos werden nicht verwendet.

**Regel:** Bei Produktname, Logo und Werbung nicht den Eindruck einer Zusammenarbeit mit JetBrains erwecken („offiziell“, „von JetBrains“). Ein Plugin-Name auf dem JetBrains Marketplace darf weder „IntelliJ“ noch „JetBrains“ enthalten ([Approval Guidelines](https://www.jetbrains.com/legal/docs/plugins_site/approval-guidelines/)).

### 3.2 Eigene Namen – offen

**Befund:** Ob „GreenGemCut“, „Greencode“ oder die Endung „.grcode“ mit älteren Marken kollidieren, wurde nicht recherchiert.

**Vor Release 0.1:**

- **Recherche:** Im [DPMAregister](https://register.dpma.de) und in [TMview](https://www.tmdn.org/tmview/) (deckt EUIPO und nationale Ämter ab) nach gleichen und ähnlichen Namen suchen.
- **Relevante Klassen:** 9 (Software) und 42 (Softwareentwicklung, Bereitstellung von Software).
- **Bei ähnlichen Treffern:** Fachlichen Rat einholen.
- **Eigene Anmeldung:** Sie ist für ein Open-Source-Projekt nicht nötig, schützt aber den Namen vor Nachahmern. Kosten beim DPMA: ab 290 € für drei Klassen.

### 3.3 Nennung anderer Programme – in Ordnung

- **Gem Cut Studio:** Der Projektplan nennt es als Vergleichsmaßstab. Die Nennung eines fremden Produktnamens, um das eigene einzuordnen, ist zulässig.
- **Grenze:** Vergleichende Aussagen müssen nachprüfbar und zutreffend sein (§ 6 UWG). Das Projekt hat dazu schon die Regel, nur belegte Herstellerangaben zu nennen.

### 3.4 JetBrains Marketplace – offen

**Befund:**

- **Was die IDE nutzt:** den JetBrains Marketplace für Plugins.
- **Was die Bedingungen sagen:** Die Nutzungsbedingungen regeln das Verhältnis zu den Nutzern von JetBrains-Produkten. Ob eine fremde IDE den Dienst nutzen darf, sagen sie nicht ausdrücklich. Android Studio tut es seit Jahren.

**Zwei Wege:**

- **Weiter nutzen:** Ein Risiko ist derzeit nicht erkennbar. Bei Bedarf JetBrains fragen.
- **Abschalten:** Die Plattform lässt die Adresse des Plugin-Verzeichnisses in der Produktdefinition ändern. Plugins ließen sich dann nur noch als Datei installieren.

**Empfehlung:** Vorerst weiter nutzen und die Frage vor Release 1.0 klären.

## 4. Patente

**Nicht prüfbar:**

- Eine Recherche, ob GreenGemCut fremde Patente berührt (Freedom to Operate), war im Rahmen dieser Prüfung nicht möglich.
- Hersteller von Planungssystemen für Diamanten melden Verfahren zur Rohsteinplanung und Schliffoptimierung zum Patent an.

**Einschätzung:**

- **Bekannte Verfahren:** GreenGemCut nutzt seit Jahrzehnten veröffentlichte Verfahren:
  - Umriss-Rekonstruktion (Visual Hull, Laurentini 1994),
  - Kamerakalibrierung nach Zhang (2000),
  - Lichtverfolgung durch Facetten,
  - allgemeine Optimierung.
  Sie sind als solche nicht mehr schutzfähig.
- **Was trotzdem möglich ist:** Patente auf konkrete Kombinationen.
- **Private Nutzung:** Handlungen im privaten Bereich zu nichtgewerblichen Zwecken sind nach § 11 Nr. 1 PatG vom Patentschutz ausgenommen.
- **Interne Nutzung im Betrieb:** Sie ist gewerblich, auch wenn nichts verkauft wird. Wer ein geschütztes Verfahren im eigenen Betrieb anwendet oder eine geschützte Maschine dort baut und betreibt, kann ein Patent verletzen. Die Ausnahme für private Nutzung hilft dann nicht.
- **Weitergabe:** Die Verbreitung von Software ist davon nicht erfasst.
- **Patentlizenz der Apache-Lizenz:** Sie deckt nur Patente der Beitragenden, nicht die Dritter.
- **Schleifmaschine (Abschnitt 5.5):** Für automatische Facettier- und Schleifmaschinen, das Vermessen von Rohsteinen und das automatische Ausrichten am Dop gibt es eigene Schutzrechte, vor allem aus der Diamantindustrie. Für Hardware ist das Risiko höher als für die Software, weil eine Maschine konkrete Mechanik und Abläufe verkörpert.

**Empfehlung:** Vor dem Bau der Schleifmaschine und vor einer kommerziellen Nutzung, besonders der Rohstein-Optimierung, eine Patentrecherche durch eine Patentanwältin oder einen Patentanwalt.

## 5. Haftung und Produktrecht

### 5.1 Haftung für Schliffvorschläge – Hinweis ergänzt

**Befund:** Ein falscher Schliffvorschlag kann einen wertvollen Stein kosten. Ursachen können ein ungenaues Rohsteinmodell oder eine falsche Lage am Dop sein.

**Was ohnehin gilt:**

- **Lizenz:** Apache 2.0 schließt Gewährleistung und Haftung aus, soweit das Gesetz es erlaubt (Abschnitte 7 und 8).
- **Deutsches Recht:** Bei kostenlos überlassener Software haftet der Urheber ohnehin nur für Vorsatz und grobe Fahrlässigkeit (§§ 521, 599 BGB). Verschweigt er einen Fehler arglistig, haftet er dafür (§§ 524, 600 BGB).

**Behebung:**

- **In jeder erzeugten Schliffdatei:** Sie endet im Kopf mit „Vorschlag ohne Gewähr: Maße des Rohsteins, Lage am Dop und Sicherheitsabstand vor dem Schleifen am Stein prüfen.“
- **In der README:** Sie enthält denselben Hinweis.

### 5.2 Neue Produkthaftung und Cyber Resilience Act – derzeit nicht anwendbar

**Neue Produkthaftung (Richtlinie (EU) 2024/2853):**

- **Inhalt:** Sie macht Software zum Produkt. Sie gilt für Produkte, die ab dem 9.12.2026 in Verkehr gebracht werden, und erfasst auch Sachschäden, also auch einen beschädigten Stein.
- **Ausnahme:** Freie und quelloffene Software, die außerhalb einer Geschäftstätigkeit entwickelt oder bereitgestellt wird.
- **Deutsches Gesetz:** Der Bundestag hat das Gesetz zur Modernisierung des Produkthaftungsrechts am 8.10.2026 beschlossen. Verkündet wurde es laut IHK Nordwestfalen am 27.10.2026, laut der Datenbank des NWB-Verlags in BGBl. 2026 I Nr. 321; es gilt seit dem 9.12.2026. Das Bundesgesetzblatt selbst ist nicht eingesehen. Die Zitate unten stammen aus dem Regierungsentwurf (Drucksache 21/4297).
  - **Open-Source-Ausnahme:** Produkte sind „Software mit Ausnahme von freier und Open-Source-Software, die außerhalb einer Geschäftstätigkeit entwickelt oder bereitgestellt wird“ (§ 2 Abs. 1 Nr. 3 ProdHaftG-E).
  - **Geschäftstätigkeit laut Begründung:** Sie liegt vor, wenn Software „gegen einen Preis oder gegen personenbezogene Daten bereitgestellt“ wird. Non-Profit-Organisationen stellen „grundsätzlich nicht im Rahmen einer Geschäftstätigkeit“ bereit.
  - **Welche Schäden:** Personenschäden immer. Sachschäden nur an Sachen, die nicht „ausschließlich für berufliche Zwecke verwendet“ werden (§ 1 Abs. 1 Nr. 2 ProdHaftG-E). Der Stein eines Hobbyschleifers ist also erfasst, der Stein im Bestand einer gewerblichen Schleiferei nicht.
  - **Schleifprogramme:** Auch „digitale Konstruktionsunterlagen“ sind Produkte, wenn sie „die automatische Steuerung von Maschinen oder Werkzeugen ermöglichen“ (§ 2 Abs. 1 Nr. 4 ProdHaftG-E). Das trifft auf ein Greencode-Programm zu, das eine Schleifmaschine steuert. Die Open-Source-Ausnahme gilt nach dem Wortlaut nur für Software, nicht für solche Unterlagen.

**Cyber Resilience Act (Verordnung (EU) 2024/2847):**

- **Geltung:** Er gilt im Wesentlichen ab dem 11.12.2027. Die Pflicht, aktiv ausgenutzte Schwachstellen und schwere Sicherheitsvorfälle zu melden (Art. 14), gilt schon seit dem 11.9.2026 (Art. 71 Abs. 2).
- **Ausnahme:** Er nimmt Open-Source-Software aus, die ihre Hersteller „nicht zu Geld“ machen (Erwägungsgrund 18). Das bloße Bereitstellen auf GitHub oder in Paketarchiven ist keine Bereitstellung auf dem Markt (Erwägungsgrund 20).

**Folge für GreenGemCut:** Solange GreenGemCut ohne Geschäftstätigkeit entwickelt und verteilt wird, greift beides nicht.

**Was eine Geschäftstätigkeit wäre:**

- Verkauf,
- bezahlter Support, der mehr als die Kosten deckt,
- Software gegen Daten,
- Einbindung in ein kommerzielles Angebot,
- Spenden, die die Kosten übersteigen.

**Was dann zu tun ist:** Abschnitt 5.4.

### 5.3 Impressum

Ein GitHub-Repository eines privaten, nicht kommerziellen Projekts braucht kein Impressum. Für eine eigene Projekt-Website kann das anders sein, zum Beispiel bei Werbung oder Spendenaufrufen mit geschäftsmäßigem Charakter (§ 5 DDG). Wird Support gegen Entgelt angeboten, braucht jede Website, die dafür wirbt, ein Impressum.

### 5.4 Geschäftsmodell: Open Source, interne Nutzung, Support – offen

**Plan (Stand 11.12.2026):**

- GreenGemCut wird als Open Source entwickelt.
- Es ist vor allem für die interne Nutzung bestimmt.
- Verkauft wird, wenn überhaupt, Support.

**Interne Nutzung und kostenlose Veröffentlichung sind unkritisch:**

- **Cyber Resilience Act:** Er gilt nur für Produkte, die „im Rahmen einer Geschäftstätigkeit zum Vertrieb oder zur Verwendung auf dem Unionsmarkt geliefert werden“ (Erwägungsgrund 15). Wer GreenGemCut nur selbst nutzt, liefert nichts. Die Veröffentlichung auf GitHub ist für sich keine Bereitstellung auf dem Markt (Erwägungsgrund 20). Regelmäßige Releases machen sie auch nicht dazu (Erwägungsgrund 18).
- **Produkthaftung:** Kostenlos verteilte Open-Source-Software ist ausgenommen (Abschnitt 5.2).
- **Kunden der eigenen Schleiferei:** Wer intern Steine für Kunden schleift, haftet ihnen nach dem Vertrag, gleich mit welcher Software. Daran ändert GreenGemCut nichts.

**Bezahlter Support ist der kritische Punkt:**

- **Cyber Resilience Act:** Eine Geschäftstätigkeit kann auch vorliegen, wenn „für technische Unterstützungsleistungen ein Entgelt verlangt wird, das nicht nur der Deckung der tatsächlichen Kosten dient“ (Erwägungsgrund 15).
- **Folge:** GreenGemCut wäre dann ein Produkt mit digitalen Elementen und der Anbieter des Supports sein Hersteller.
  - **Seit dem 11.9.2026:** Meldepflicht für aktiv ausgenutzte Schwachstellen und schwere Sicherheitsvorfälle (Art. 14).
  - **Ab dem 11.12.2027:** alle Herstellerpflichten, zum Beispiel Risikobewertung, Umgang mit Schwachstellen, Software-Stückliste, Sicherheitsupdates über den Supportzeitraum, technische Unterlagen, Konformitätserklärung und CE-Kennzeichnung (Art. 13, Anhang I).
  - **Konformitätsbewertung:** GreenGemCut steht in keiner der Listen wichtiger oder kritischer Produkte (Anhänge III und IV). Die eigene Bewertung ohne Prüfstelle genügt.
- **Produkthaftung:** Die Begründung des deutschen Gesetzes nennt Preis und Daten, Support nennt sie nicht. Sicherer ist, bezahlten Support wie beim Cyber Resilience Act als Geschäftstätigkeit zu behandeln. Dann haftet der Anbieter ohne Verschulden für Personenschäden und für Schäden an privat genutzten Sachen.
- **Schleifprogramme als Dienstleistung:** Wer im Rahmen des Supports fertige Schleifprogramme für Kunden erstellt, ist für sie Hersteller einer digitalen Konstruktionsunterlage (Abschnitt 5.2). Die Open-Source-Ausnahme hilft hier nicht.

**Wege, das Risiko klein zu halten (Entscheidung des Projektinhabers, mit anwaltlicher Prüfung):**

1. **Support zum Selbstkostenpreis:** Nach Erwägungsgrund 15 ist das keine Geschäftstätigkeit. Die Kosten müssen nachweisbar sein.
2. **Support über eine gemeinnützige Organisation:** Wenn alle Einnahmen nach Abzug der Kosten gemeinnützigen Zwecken dienen, ist das nach Erwägungsgrund 18 keine kommerzielle Tätigkeit. Die Begründung zum deutschen Produkthaftungsgesetz sieht Non-Profit-Organisationen ebenso.
3. **Support mit Gewinn:** Die Herstellerpflichten nach dem Cyber Resilience Act einplanen und eine Betriebshaftpflicht mit Produkthaftpflicht abschließen. Die Arbeitspakete dafür (Schwachstellenprozess, Software-Stückliste, Update-Kanal) gehören dann in den Projektplan.

### 5.5 Autonome Schleifmaschine – Anforderungen übernommen

**Plan (Stand 11.12.2026):** Eine eigene, vollautonome Schleifmaschine übernimmt Schleifprogramme, die in der IDE für einen Rohstein festgelegt wurden, und schleift den Stein ohne Eingriff.

**Maschinenverordnung (EU) 2023/1230:**

- **Geltung:** ab dem 20.1.2027 (Termin laut Berichtigung vom 4.7.2023). Bis dahin gilt die Maschinenrichtlinie 2006/42/EG.
- **Auch der Eigenbau ist erfasst:** Hersteller ist auch, wer Maschinen „herstellt und diese Produkte für den Eigengebrauch in Betrieb nimmt“ (Art. 3 Nr. 18 Buchst. b). Erwägungsgrund 35 sagt dazu: Die Maschine wird zwar nicht in Verkehr gebracht, sie „muss dieser Verordnung entsprechen, bevor sie in Betrieb genommen wird“.
- **Die Ausnahme passt nicht:** Sie gilt nur für einen nichtprofessionellen Nutzer, der seine vorhandene Maschine wesentlich verändert (Art. 18 Unterabs. 3), nicht für den Bau einer neuen.
- **Pflichten vor der ersten Inbetriebnahme:**
  - Risikobeurteilung,
  - technische Unterlagen,
  - Betriebsanleitung,
  - EU-Konformitätserklärung,
  - CE-Kennzeichnung.

  Maßstab sind die Sicherheitsanforderungen in Anhang III.
- **Selbstbewertung genügt, solange kein maschinelles Lernen Sicherheitsfunktionen übernimmt:**
  - Schleifmaschinen für Edelsteine stehen nicht in Anhang I.
  - Eine notifizierte Stelle ist nur nötig für Sicherheitsbauteile und eingebettete Systeme „mit vollständig oder teilweise selbstentwickelndem Verhalten unter Verwendung von Ansätzen des maschinellen Lernens, die Sicherheitsfunktionen gewährleisten“ (Anhang I Teil A Nr. 5 und 6).
  - Software, die „weder lern- noch weiterentwicklungsfähig ist“, ist ausdrücklich nicht gemeint (Erwägungsgrund 55).

**Was das für die Software heißt (in Plan A5 übernommen):**

1. **Sicherheit gehört in die Maschinensteuerung, nicht in die IDE.**
   - Not-Halt, Endlagen, Schutzabdeckungen sowie Drehzahl- und Wasserüberwachung arbeiten in der Maschine, unabhängig vom Schleifprogramm.
   - Ein Fehler in Programm, IDE oder Übertragung darf zu keiner Gefährdung führen (Anhang III 1.2.1 Buchst. b, c und e).
   - Dann ist die IDE kein Sicherheitsbauteil, und das Schleifprogramm enthält nur Auftragsdaten.
2. **Die Maschine prüft jedes Programm selbst.** Sie prüft es gegen ihre festen Grenzen (Winkel, Index, Schleiftiefe, Bewegungsbereich) und lehnt unzulässige Programme ab. Die Prüfungen des Greencode-Compilers sind eine Hilfe für den Schleifer, keine Sicherheitsfunktion.
3. **Die Übertragung muss vor Verfälschung geschützt sein.**
   - Der Anschluss einer anderen Einrichtung darf „nicht zu einer gefährlichen Situation führen“ (Anhang III 1.1.9).
   - Steuerungen müssen auch „vernünftigerweise vorhersehbare böswillige Versuche Dritter“ aushalten (1.2.1 Buchst. a).
   - Konkret heißt das: Programme mit Prüfsumme oder Signatur übertragen, nur von berechtigten Rechnern annehmen und keine offene Netzwerkschnittstelle anbieten.
4. **Die Maschine sammelt Nachweise.**
   - Sie zeigt die installierte sicherheitsrelevante Software an.
   - Sie protokolliert Eingriffe in Software und Konfiguration (1.1.9).
   - Protokolle über hochgeladene Sicherheitssoftware hält sie fünf Jahre bereit (1.2.1 Buchst. f).
5. **Kein maschinelles Lernen in Sicherheitsfunktionen.**
   - Schliffsuche und Fotoauswertung sind keine Sicherheitsfunktionen. Sie dürfen sich weiterentwickeln, solange die Maschine ihre Grenzen selbst durchsetzt.
   - Ein lernendes Sicherheitssystem bräuchte eine notifizierte Stelle und wäre außerdem ein Hochrisiko-KI-System nach der KI-Verordnung.

**Mit der Hardwareplanung zu prüfen (in dieser Prüfung nicht im Einzelnen nachgesehen):**

- **Elektrik und elektromagnetische Verträglichkeit:** Niederspannungs- und EMV-Richtlinie. Die elektrischen Gefährdungen deckt Anhang III der Maschinenverordnung teilweise ab.
- **Funkverbindung:** Bei WLAN oder Bluetooth kommt die Funkanlagenrichtlinie samt ihren Cybersicherheitsanforderungen hinzu. Eine Kabelverbindung oder ein Datenträger hält die Pflichten kleiner.
- **Beschäftigte an der Maschine:** Gefährdungsbeurteilung nach der Betriebssicherheitsverordnung.
- **Verkauf oder Weitergabe der Maschine:**
  - Zusätzlich gelten der Cyber Resilience Act für Maschine und Firmware und die Produkthaftung.
  - Die Open-Source-Ausnahmen helfen dann nicht, weil die Maschine selbst verkauft wird.
- **Veröffentlichung der Konstruktion:** Für Hardware-Pläne passt eine eigene offene Hardware-Lizenz (zum Beispiel CERN-OHL) besser als Apache 2.0.

## 6. Was geändert wurde

| Datei | Änderung |
|---|---|
| `build-logic/src/main/kotlin/greengemcut.legal-files.gradle.kts` | neu: Lizenzdateien und trove4j-Quellen für alle Auslieferungen, Versionsprüfung |
| `greencode-cli/build.gradle.kts`, `intellij-plugin/build.gradle.kts` | Lizenzdateien in Kommandozeilen-Archiv und Plugin |
| `ide/product/build/src/org/greengemcut/build/GreenGemCutProperties.kt` | IDE übernimmt die Lizenzdateien aus dem Plugin |
| `ide/scripts/setup.sh` | kopiert keine Lizenzdateien mehr selbst; klarere Meldung bei veraltetem Patch |
| `ide/patches/0001-consents-for-editing-mutable.patch` | Änderungsvermerk in der geänderten Zeile |
| `ide/product/customization/…/GreenGemCutPrivacyDefaults.kt` | neu: keine Maschinen-ID bei der Plugin-Update-Prüfung |
| `intellij-plugin/…/GreenGemCutErrorReporter.kt` | neu: Fehler über GitHub melden statt an JetBrains |
| `emulator-web/viewer.js`, `emulator-web/index.html`, `greencode-cli/…/HtmlExport.kt` | eigener Viewer, Content Security Policy, sicheres Einbetten |
| `gem-optimizer/…/CutOptimizer.kt` | Haftungshinweis in jeder erzeugten Schliffdatei |
| `NOTICE` | trove4j-Quellen und CERN-Hinweis, JetBrains Runtime mit Quellen-Angebot, JetBrains-Annotations, HTML-Export |
| `CODE_OF_CONDUCT.md` | Herkunft und Lizenz (CC BY 4.0) |
| `docs/datenschutz.md`, `docs/adr/0012-…` | neu |
| `docs/projektplan.md` | Plan A5: Ziel autonome Schleifmaschine und die rechtlichen Vorgaben aus Abschnitt 5.5 |

## 7. Prüfliste für jedes Release

- [ ] Neue Abhängigkeiten? Lizenz prüfen und in `NOTICE` eintragen. Apache, MIT und BSD sind unbedenklich. Bei LGPL die Quellen über `greengemcut.legal-files` mitliefern. GPL ist nicht erlaubt ([ADR 0011](adr/0011-apache-lizenz.md)).
- [ ] `LICENSE`, `NOTICE` und `licenses/` liegen im Kommandozeilen-Archiv, im Plugin-ZIP, in `license/` der IDE und in `/usr/share/doc/greengemcut/` des `.deb`.
- [ ] Die JBR-Version steht in `jbr/release`. Ihr Quell-Tag ist erreichbar (oder das Quellarchiv liegt dem Release bei).
- [ ] Der HTML-Export enthält keine externen Adressen (Test `html export loads nothing from the internet`).
- [ ] Netzwerkmitschnitt beim ersten Start der IDE zeigt nur die in [`docs/datenschutz.md`](datenschutz.md) beschriebenen Verbindungen.
- [ ] Keine personenbezogenen Daten Dritter ohne Einwilligung in Dokumenten und Commits.
- [ ] Wird Support gegen Entgelt angeboten oder werden Spenden über die Kosten hinaus angenommen? Dann vor dem Release Abschnitt 5.4 abarbeiten.
- [ ] Importe fremder Dateien: Grenzen für Größe und Anzahl (beim GemCad-Import Zähne und Facetten) und Tests mit präparierten Dateien (Abschnitt 10.1).
- [ ] Designer- und Copyright-Angaben aus importierten Dateien bleiben erhalten (beim GemCad-Import als Steinname und `notes`).
- [ ] Keine fremden Schliffentwürfe im Repository; Testdateien sind selbst geschrieben oder aus eigenen Schliffen erzeugt.

## 8. Offene Entscheidungen für den Projektinhaber

1. ~~**Fachexperte (2.4):** Einwilligung zur Namensnennung einholen oder Namen durch die Rolle ersetzen.~~ Erledigt am 11.12.2026: Die Einwilligung liegt vor.
2. **Quellcode-Angebot (1.4):** Das Angebot in `NOTICE` bestätigen oder stattdessen die JBR-Quellen jedem Release beilegen.
3. **Markenrecherche (3.2):** Vor Release 0.1 durchführen.
4. **Plugin-Marktplatz (3.4):** Weiter nutzen (Empfehlung) oder abschalten.
5. **Support (5.4):** Vor dem ersten Supportvertrag einen der drei Wege wählen (Selbstkosten, gemeinnützige Organisation, Gewinn mit Herstellerpflichten) und anwaltlich prüfen lassen.
6. **Schleifmaschine (4, 5.5):** Vor dem Bau eine Patentrecherche. Vor der ersten Inbetriebnahme das Konformitätsverfahren nach der Maschinenverordnung, am besten mit einer Fachkraft für Maschinensicherheit.
7. **Hinweis in importierten Dateien (10.1):** Eine Zeile „ohne Gewähr, vor dem Schleifen mit dem Original vergleichen“ im Kopf jeder umgewandelten GemCad-Datei, wie bei den Schliffvorschlägen (Empfehlung: ja, als Aufgabe für Vibe).
8. **Ortsdaten schon auf dem Handy entfernen (10.2):** Die Empfangsseite könnte die Angaben im Browser entfernen, bevor das Foto gesendet wird (Empfehlung: nach Release 0.1).

## 9. Nachtrag: Prüfung vor dem ersten Push (11.12.2026)

**Geprüft:** Branch `lizenz-apache-2.0` bis Commit `5ea5555`, die gesamte Historie ab dem ersten Commit. Anlass: Bis auf den ersten Commit wird alles mit dem Push erstmals öffentlich. Öffentlich war bisher nur dieser erste Commit mit `LICENSE` (AGPL-Text) und `README.md`, kein Code; der Wechsel zu Apache 2.0 berührt also keine schon veröffentlichte Fassung.

**Neu gefunden und behoben:**

- **Apache 2.0, Abschnitt 4(c):** `ide/product/build/src/org/greengemcut/build/GreenGemCutProperties.kt` und `ide/product/build/src/GreenGemCutInstallersBuildTarget.kt` sind nach Vorlagen aus intellij-community geschrieben. Übernommen sind je 12–16 Zeilen, im Wesentlichen Aufrufe der Build-API. Der Copyright-Hinweis der Vorlagen fehlte; er steht jetzt im Kopf beider Dateien. `ide/product/installers.cmd`: Die Vorlage hat keinen Copyright-Hinweis, der Änderungsvermerk ist vorhanden.

**Geprüft und in Ordnung:**

- **Zugangsdaten:** In keinem Commit stehen Tokens, Passwörter oder Schlüssel (Suche nach den üblichen Mustern über die ganze Historie).
- **Autoren und E-Mail-Adressen:**
  - Alle Commits tragen die anonyme GitHub-Adresse (`…@users.noreply.github.com`) desselben Kontos.
  - In Commits und Dateien steht keine private E-Mail-Adresse.
  - Der Lizenzwechsel von AGPL auf Apache 2.0 (Abschnitt 1.1) bleibt gültig, denn fremde Beiträge gibt es nicht.
- **Neue Dateien seit `77de08b`:** Schleifanleitung, mattierte Facetten, Dokumentation, Symbole des Schliff-Assistenten, Dateivorlagen und das Bild im README sind eigene Werke. Das README-Bild zeigt die eigene IDE mit einem eigenen Schliff.
- **Marken:** IntelliJ IDEA, GemCAD und Gem Cut Studio werden nur beschreibend genannt. Der Markenhinweis zu JetBrains steht in `NOTICE`.
- **IntelliJ IDEA als Build-Abhängigkeit:**
  - Das Plugin-Modul lädt IntelliJ IDEA nur zum Entwickeln herunter, über das IntelliJ Platform Gradle Plugin.
  - Nichts davon liegt im Repository oder in der eigenen IDE.
  - Die eigene IDE wird aus intellij-community (Apache 2.0) gebaut.
- **Interne Notizen:** Die Aufgabenliste der Zusammenarbeit liegt nicht in der Versionsverwaltung und wird nicht veröffentlicht.

**Ergebnis:** Gegen das Veröffentlichen des Quellcodes spricht nach dieser Prüfung nichts. Eine zweite, unabhängige Prüfung kam zum selben Ergebnis; sie hat zusätzlich die Versionen in `NOTICE` mit den aufgelösten Abhängigkeiten abgeglichen. Offen bleiben die Punkte aus Abschnitt 8. Sie betreffen Release, Support und Schleifmaschine, nicht den Push.

**Empfehlung:** Die Markenrecherche (Abschnitt 3.2) schon vor dem Push machen. Sie dauert etwa eine Viertelstunde, und vor der Veröffentlichung ist ein Namenswechsel am einfachsten.

## 10. Zweite Prüfung: Pakete 1 und 2 (12.12.2026)

**Anlass:** Abnahmekriterium 11 des Projektplans: Die Rechts- und Sicherheitsprüfung wird für die neuen Teile wiederholt, vor allem für den GemCad-Import.

**Geprüft:** Branch `lizenz-apache-2.0` von `5ea5555` bis `ee025ed`, 20 Commits mit rund 185 geänderten Dateien:

- Deutsch und Englisch (Paket 1),
- Angaben zum Entwurf, Vorformen, Umrisse Tropfen und Navette, GemCad-Import (Paket 2),
- Anmeldung bei GitHub mit Token, Härtung des Foto-Empfängers.

Öffentlich ist davon nur der Stand bis `8d92dbe` (`origin/main`); alles danach ist noch nicht veröffentlicht.

### 10.1 GemCad-Import

**Dateiformat – in Ordnung:**

- **Format ist frei:** Ein Dateiformat ist als solches nicht urheberrechtlich geschützt. Der EuGH hat das für Datenformate und Funktionen von Programmen entschieden (Urteil vom 2.5.2012, C-406/10, SAS Institute). Auch nach § 69a Abs. 2 Satz 2 UrhG sind die Ideen und Grundsätze hinter einer Schnittstelle frei.
- **Quelle:** GreenGemCut nutzt nur die Beschreibung des Formats im GemCad-Handbuch (2002, S. 21). Es übernimmt weder Text noch Beispieldatei daraus. GemCad selbst wurde weder untersucht noch dekompiliert.
- **Testdateien:** Sie sind eigene. `handwritten.asc` und die kurzen Beispiele im Test sind von Hand geschrieben. Für die Rundreise-Tests erzeugt der Test `.asc`-Dateien aus den eigenen Referenzschliffen.

**Name „GemCad“ – zulässig, Hinweis ergänzt:**

- **Beschreibende Nennung:** Menü, README und Anleitung nennen GemCad, um zu sagen, welche Dateien GreenGemCut liest. Das ist als Angabe der Bestimmung erlaubt, solange es den anständigen Gepflogenheiten entspricht (§ 23 Abs. 1 Nr. 3 MarkenG, Art. 14 Abs. 1 Buchst. c Unionsmarkenverordnung). Logos von GemCad werden nicht verwendet.
- **Eintragung:** Eine eingetragene Marke „GemCad“ hat eine Websuche nicht gefunden. Für die beschreibende Nennung kommt es darauf nicht an.
- **Ergänzt:** README und Benutzeranleitung (beide Sprachen) sagen jetzt, dass GemCad und Gem Cut Studio Programme anderer Hersteller sind und GreenGemCut mit ihnen nicht verbunden ist.

**Rechte an fremden Entwürfen – Hinweis ergänzt:**

- **Befund:** Mit dem Import lassen sich Entwürfe anderer Designer übernehmen. Solche Entwürfe können geschützt sein:
  - das Schliffdiagramm als Darstellung technischer Art (§ 2 Abs. 1 Nr. 7 UrhG),
  - der geschliffene Stein als Werk der angewandten Kunst, wenn seine Form nicht nur durch Technik und Optik bestimmt ist (§ 2 Abs. 1 Nr. 4 UrhG; EuGH, Urteil vom 11.6.2020, C-833/18, Brompton),
  - die Form als eingetragenes Design,
  - vor allem bei Diamantschliffen auch durch Patente.
- **Private Nutzung:** Schleifen zu privaten, nicht gewerblichen Zwecken ist vom Design- und Patentschutz ausgenommen (§ 40 Nr. 1 DesignG, § 11 Nr. 1 PatG). Vervielfältigungen zum privaten Gebrauch erlaubt § 53 Abs. 1 UrhG.
- **Nutzung im eigenen Betrieb:** Wer nach fremden Entwürfen schleift und die Steine verkauft, braucht die Erlaubnis des Rechteinhabers, soweit ein solches Recht besteht. Viele Designer erlauben das Schleifen ihrer veröffentlichten Entwürfe, nicht aber die Weitergabe der Diagramme. Maßgeblich sind die Bedingungen des einzelnen Entwurfs.
- **GreenGemCut selbst:** Es ist ein neutrales Werkzeug und liefert keine fremden Entwürfe mit. `CONTRIBUTING.md` verbietet, solche ins Repository zu übernehmen.
- **Angaben zu Designer und Copyright bleiben erhalten:**
  - Die Kopf- und Fußzeilen der `.asc`-Datei (`H`, `F`) werden zum Steinnamen und zu `notes` und stehen damit auf der Schleifanleitung. Dort nennen Designer oft sich selbst und das Copyright.
  - Wer solche Angaben wissentlich entfernt und damit eine Rechtsverletzung erleichtert, handelt verboten (§ 95c UrhG). Künftige Änderungen am Import dürfen diese Zeilen deshalb nicht verwerfen (Prüfliste, Abschnitt 7).
- **Ergänzt:** Die Benutzeranleitung (Abschnitt 8, beide Sprachen) erklärt das in einem Absatz „Rechte an fremden Entwürfen“.

**Sicherheit – zwei Fehler behoben:**

- **Geprüft und in Ordnung:**
  - **HTML-Schleifanleitung:** Texte aus der fremden Datei (Steinname, `notes`) werden maskiert. Die Seite trägt dieselbe Content Security Policy wie die anderen Exporte.
  - **Benachrichtigungen der IDE:** Auch hier werden die Meldungen maskiert. Ein präparierter Name kann also kein HTML einschleusen.
  - **Erzeugtes Greencode:** Namen sind auf zulässige Bezeichner beschränkt, Texte stehen maskiert in Anführungszeichen. Greencode kann ohnehin keinen Code ausführen.
  - **Dateityp:** Für `.asc` wird keiner angemeldet; die Endung nutzen auch andere Programme.
  - **Überschreiben:** Eine vorhandene `.grcode`-Datei wird nur nach Rückfrage (IDE) oder mit `--force` (Kommandozeile) überschrieben.
- **Gefunden und behoben** (mit Tests aus präparierten Dateien):
  - **Teilscheibe ohne Zähne:** `g 0` ließ die Umwandlung mit einer Division durch null abstürzen; in der IDE wäre das als interner Fehler erschienen. Jetzt nimmt der Parser nur 2 bis 1000 Zähne an, wie Greencode selbst (GC-E033). Das fängt auch `-2147483648` ab, dessen Betrag in Java negativ bleibt.
  - **Zu viele Facetten:** Eine präparierte Datei von 0,9 MB mit 288 000 Facetten brauchte 14 Sekunden und 1 GB Speicher. Eine etwas größere hätte den Speicher der IDE gefüllt. Jetzt bricht die Umwandlung bei mehr als 2000 Facetten ab, bevor sie den Körper baut. Echte Entwürfe haben einige hundert.
- **Bleibt (niedrig):** Die Datei wird vor diesen Prüfungen ganz eingelesen. Das Einlesen selbst ist billig, teuer war erst der Körperbau. Eine Größengrenze für die Datei fehlt noch.

**Haftung – Empfehlung:**

- **Selbstprüfung:** Die Umwandlung vergleicht Volumen und Facettenzahlen mit dem Entwurf und meldet Abweichungen.
- **Was fehlt:** Anders als bei Schliffvorschlägen (Abschnitt 5.1) steht im Kopf der erzeugten Datei kein Hinweis, das Ergebnis vor dem Schleifen mit dem Original zu vergleichen.
- **Empfehlung:** eine Kommentarzeile wie „Umgewandelt ohne Gewähr: Winkel und Maße vor dem Schleifen mit dem GemCad-Entwurf vergleichen.“ Rechtlich nötig ist sie nicht, denn bei kostenloser Software wird nur für Vorsatz und grobe Fahrlässigkeit gehaftet (Abschnitt 5.1). Sie macht die Dateien aber einheitlich (Abschnitt 8, Punkt 7).

### 10.2 Weitere neue Teile

- **Abhängigkeiten – in Ordnung:** Es gibt keine neue Fremdbibliothek. Das neue Modul `gem-texts` ist eigener Code, `NOTICE` bleibt richtig.
- **Sprachpaket „GreenGemCut Deutsch“ – in Ordnung:** Es meldet nur die deutsche Sprache an. Die Übersetzungen der GreenGemCut-Texte sind eigene. Texte der Plattform und Sprachpakete von JetBrains sind nicht übernommen; die Plattform selbst bleibt englisch.
- **Englische Dokumente – in Ordnung:** Es sind Übersetzungen eigener Texte. Sie nennen den Fachexperten wie die deutschen. Die Einwilligung vom 11.12.2026 (Abschnitt 2.4) gilt für die öffentlichen Dokumente. Falls sie nur für die deutschen erteilt wurde, bitte kurz nachfragen.
- **Anmeldung bei GitHub mit Token – in Ordnung:**
  - **Änderungsvermerke:** Die Patches `0002` und `0003` ändern Dateien des GitHub-Plugins aus intellij-community (Apache 2.0). Jede geänderte Stelle trägt den Vermerk „Changed for GreenGemCut“ (Abschnitt 4b der Lizenz).
  - **Verbindungen:** Es gibt erst nach der Anmeldung welche, und nur zu GitHub. Der Token liegt im Passwort-Speicher der IDE. `datenschutz.md` beschreibt das.
- **Fotos vom Handy – in Ordnung, ein Text berichtigt:**
  - **Metadaten:** Empfangene und kopierte Fotos werden ohne EXIF, XMP und IPTC gespeichert, also ohne Aufnahmeort.
  - **Commits:** Eine `.gitignore` im Steinordner hält die Fotos heraus, damit sie nicht versehentlich veröffentlicht werden.
  - **Empfänger:** Er nimmt nur Anfragen aus privaten Netzen an, vergleicht den zufälligen Token zeitkonstant und begrenzt Größe und Zahl der Fotos.
  - **Berichtigt:** `datenschutz.md` und die Anleitung zum Fotografieren (beide Sprachen) sagten, der Aufnahmeort verlasse das Handy nicht bzw. bleibe dort. Tatsächlich entfernt erst der Rechner die Angaben beim Speichern, und die Übertragung im WLAN läuft unverschlüsselt (HTTP). Im eigenen Heimnetz ist das unbedenklich, in einem fremden WLAN könnten andere mitlesen. Die Texte sagen das jetzt und raten dort zum USB-Kabel. Besser wäre, die Angaben schon auf dem Handy zu entfernen (Abschnitt 8, Punkt 8).
- **Angaben zum Entwurf – dokumentiert:**
  - `designer` enthält meist einen Namen, also ein personenbezogenes Datum. GreenGemCut füllt das Feld nie selbst aus; die Dateivorlage setzt nur das Datum.
  - Die Angaben erscheinen auf der Schleifanleitung und im JSON-Export. `datenschutz.md` sagt das jetzt.
- **Fehlermelder – unverändert:** Nur die Texte sind jetzt zweisprachig. Gesendet wird weiter erst, wenn der Nutzer es selbst tut.
- **Neue Referenzschliffe – in Ordnung:** Navette und Tropfen sind eigene Entwürfe.

### 10.3 Recherchen

- **Produkthaftungsgesetz:** Laut IHK Nordwestfalen wurde es am 27.10.2026 verkündet, laut NWB in BGBl. 2026 I Nr. 321; es gilt seit dem 9.12.2026. Beide Angaben stammen aus zweiter Hand. Abschnitt 5.2 ist angepasst.
- **Namen (Abschnitt 3.2), Vorrecherche im Web:**
  - **„GreenGemCut“:** keine Treffer.
  - **„Greencode“:** In den USA gibt es keine aktive Marke für Software; frühere Anmeldungen „GREEN CODE“ sind gelöscht oder aufgegeben. In Europa nutzt ein Forschungsprojekt (ITEA 4) den Namen „GreenCode“ für Energieoptimierung von Software; eine Markenanmeldung dazu wurde nicht gefunden.
  - **Grenze:** Die Vorrecherche ersetzt nicht die Suche in DPMAregister und TMview. Sie bleibt vor Release 0.1 offen.

### 10.4 Was geändert wurde

| Datei | Änderung |
|---|---|
| `greencode-compiler/…/gemcad/GemCadModel.kt` | Zähnezahl nur 2 bis 1000 |
| `greencode-compiler/…/gemcad/GemCadImport.kt` | höchstens 2000 Facetten, Prüfung vor dem Körperbau |
| `greencode-compiler/…/gemcad/texts.properties`, `texts_de.properties` | Meldungen dazu |
| `greencode-compiler/…/gemcad/GemCadImportTest.kt` | Tests mit präparierten Dateien |
| `README.md`, `README.en.md` | GemCad und Gem Cut Studio: Programme anderer Hersteller, nicht verbunden |
| `docs/benutzeranleitung.md`, `docs/en/user-guide.md` | Abschnitt 8: Hinweis zur Marke, Rechte an fremden Entwürfen, Grenzen für fremde Dateien |
| `docs/datenschutz.md` | Angaben zum Entwurf; Ortsdaten und unverschlüsseltes WLAN richtig beschrieben |
| `docs/anleitung-rohstein-fotografieren.md`, `docs/en/photographing-rough-stones.md` | Ortsdaten und unverschlüsseltes WLAN richtig beschrieben |
| `docs/softwaredoku.md` | Grenzen des Imports; `depth` richtig beschrieben |

### 10.5 Ergebnis

Gegen die Pakete 1 und 2 spricht rechtlich nichts. Die Befunde sind behoben oder als Empfehlung in Abschnitt 8 aufgenommen (Punkte 7 und 8). Die übrigen offenen Punkte aus Abschnitt 8 bleiben, wie sie waren.

### 10.6 Noch zu prüfen vor Release 0.1

Kriterium 11 gilt für alle neuen Teile. Für die Pakete 3 bis 6 ist die Prüfung zu wiederholen, wenn sie umgesetzt sind. Schon jetzt absehbar:

- **Schleif- und Polierfolge (Paket 3):** Richtwerte aus der Fachliteratur sind Fakten und frei. Tabellen und Texte aus Büchern dürfen aber nicht abgeschrieben werden. Die Werte in eigener Form darstellen und die Quellen nennen.
- **Kippdiagramm (Paket 3):** Die Verfahren (ISO- und Kosinus-Beleuchtung) sind frei. Texte und Abbildungen aus der Dokumentation anderer Programme nicht übernehmen.
- **GIF-Animation (Paket 3):** Die alten LZW-Patente sind abgelaufen. Java bringt einen GIF-Schreiber mit; braucht es doch eine Bibliothek, deren Lizenz prüfen (Abschnitt 7).
- **macOS (Paket 6):** Die JetBrains Runtime für macOS steht unter derselben Lizenz; `NOTICE` deckt sie ab. „macOS“ und „Apple Silicon“ nur beschreibend nennen.
- **Installationstest:** Der Netzwerkmitschnitt beim ersten Start (Abschnitt 2.3) steht noch aus.

## Quellen

- LGPL 2.1, Abschnitte 4 und 6: [`licenses/LGPL-2.1.txt`](../licenses/LGPL-2.1.txt)
- Apache License 2.0, Abschnitte 4, 5, 7, 8: [`LICENSE`](../LICENSE)
- LG München I, Urteil vom 20.01.2022, Az. 3 O 17493/20 (Google Fonts)
- Richtlinie (EU) 2024/2853 über die Haftung für fehlerhafte Produkte, Erwägungsgrund 14 und Art. 2 Abs. 2
- Gesetzentwurf der Bundesregierung zur Modernisierung des Produkthaftungsrechts, [Drucksache 21/4297](https://dserver.bundestag.de/btd/21/042/2104297.pdf), §§ 1, 2 und Begründung zu § 2; [Beschluss des Bundestages vom 8.10.2026](https://www.bundestag.de/dokumente/textarchiv/2026/kw41-de-produkthaftungsrecht-1222456)
- Verordnung (EU) 2024/2847 (Cyber Resilience Act), Erwägungsgründe 15, 18–20, Art. 13, 14, 24, 71, Anhänge III und IV (deutsche Fassung über das [Amt für Veröffentlichungen](https://publications.europa.eu/resource/celex/32024R2847))
- Verordnung (EU) 2023/1230 über Maschinen, Erwägungsgründe 35, 54, 55, Art. 3 Nr. 18, Art. 18, Anhang I Teil A, Anhang III Abschnitte 1.1.9 und 1.2.1 (deutsche Fassung über das [Amt für Veröffentlichungen](https://publications.europa.eu/resource/celex/32023R1230.DEU)); Geltungsbeginn laut [BAuA](https://www.baua.de/DE/Themen/Arbeitsgestaltung/Maschinen-und-Betriebssicherheit/Maschinen/Ueberarbeitung-Maschinenrichtlinie)
- Verkündung des Produkthaftungsgesetzes: [IHK Nordwestfalen, „Neue Regelungen zur Produkthaftung 2026“](https://www.ihk.de/nordwestfalen/recht/aktuelles/neue-regelungen-zur-produkthaftung-2026-7236026)
- EuGH, Urteil vom 2.5.2012, C-406/10 (SAS Institute): Datenformate und Funktionen von Programmen sind nicht urheberrechtlich geschützt
- EuGH, Urteil vom 11.6.2020, C-833/18 (Brompton): Schutz von Formen, die technisch bedingt sind
- UrhG §§ 2, 53, 69a, 95c; MarkenG § 23; Verordnung (EU) 2017/1001 (Unionsmarke), Art. 14; DesignG § 40; PatG § 11
- JetBrains Marketplace: [Nutzungsbedingungen](https://www.jetbrains.com/legal/docs/plugins_site/terms-of-use/), [Approval Guidelines](https://www.jetbrains.com/legal/docs/plugins_site/approval-guidelines/)
- Quellen der IntelliJ Platform 2026.3.1: `ApplicationInfoImpl.java` (Plugin-Verzeichnis), `MarketplaceRequests.kt` und `DefaultUpdateRequestParametersProvider.java` (übertragene Daten), `ITNReporter.kt` und `ExceptionAutoReportUtil.kt` (Fehlerberichte)
