# 0017 – GitHub-Plugin nur mit Token-Anmeldung, ohne Ultimate-Module

Status: angenommen
Datum: 2026-12-11

## Kontext

Alex will Schliffprogramme samt Bild (Aufgabe 19) auf GitHub teilen. Dafür soll die eigene IDE das GitHub-Plugin
der Plattform mitliefern (Erkundung in Aufgabe 20). Zwei Entscheidungen stehen fest:

- **Anmeldung nur mit Token.** Der OAuth-Login der Plattform läuft über `account.jetbrains.com`
  (`GHOAuthService`, `plugins/github/github-core/.../GHOAuthService.kt`): Der Browser meldet sich bei GitHub an,
  und der Token kommt über einen Server von JetBrains zurück. GreenGemCut hat keinen Nutzen davon und will diesen Umweg nicht – der Token genügt für
  *Share Project on GitHub*, Clone und Pull Requests.
- **Keine Ultimate-Werbung.** Es gibt kein „GreenGemCut Ultimate“; das `ultimatePromo`-Modul des Plugins blendet
  sonst Werbebanner („supported in Ultimate“) ein.

## Entscheidung

- Das Plugin `org.jetbrains.plugins.github` wird über `intellij.vcs.github` in
  `ide/product/build/plugin-list.txt` ins Produkt aufgenommen.
- Die vier Ultimate-Content-Module (`intellij.vcs.github.ultimatePromo`, `.ultimate.features`,
  `.ultimate.docker`, `.ultimate.cron`) werden per Patch `ide/patches/0003-github-without-ultimate-modules.patch`
  aus dem Plugin-Deskriptor entfernt (die vier `<module/>`-Zeilen in
  `plugins/github/github-core/resources/META-INF/plugin.xml`). Ohne Patch ginge es nicht: `ultimatePromo` existiert
  als eigenes Modul im intellij-community-Quellbaum (`plugins/github/ultimate-promo`), wird also von
  `skipUnresolvedContentModules` in `GreenGemCutProperties.kt` nicht als ungelöst erkannt (nur `.ultimate.features`,
  `.ultimate.docker` und `.ultimate.cron` fehlen im Community-Baum). `ProductModulesLayout.excludedModuleNames`
  gäbe es zwar, ist in der Plattform aber als veraltet markiert („Modules which aren't included in some product must
  be converted to content modules instead of excluding them in the build scripts“). Nach dem Patch streicht
  `skipUnresolvedContentModules` die dann ungelösten Einträge aus dem gebauten `plugin.xml`; im fertigen Produkt
  liegen keine `ultimate*`-JARs (geprüft, siehe Aufgabe 23).
- Token-only per Patch `ide/patches/0002-github-token-login-only.patch` (Apache 2.0 §4b, jede Stelle mit
  „Changed for GreenGemCut“-Kommentar): `GHAccountsUtil` (Add-Account-Popup ohne Browser-Login,
  `login()` routet OAUTH/UNDEFINED auf den Token-Dialog), Clone-Dialog (nur Token-Link), PR-Account-Auswahl
  (keine OAuth-Knöpfe). Die OAuth-Maschinerie (`GHOAuthService` etc.) bleibt als toter Code im Modul – die
  Adresse `account.jetbrains.com` steht noch in den JARs, ist aber nicht mehr erreichbar.

## Folgen

- **Pflege:** Bei jedem Plattform-Update (neuer Tag in `ide/ide-version`) muss geprüft werden, ob die Patches 0002 und 0003
  noch passen; `ide/scripts/setup.sh` meldet einen Fehler, falls nicht. Die Patch-Datei beißt sich nicht mit
  JetBrains' Upstream, solange die Login-Stellen sich nicht ändern.
- Der Token liegt im Passwort-Safe der IDE; GreenGemCut-Projekte enthalten ihn nicht (`.gitignore`,
  Dokumentation in der Benutzeranleitung).
- Netzwerkverkehr des Plugins: ohne Anmeldung keiner, danach nur `api.github.com` und Avatar-Hosts
  (Bericht Aufgabe 20, Punkt 3; dokumentiert in `docs/datenschutz.md`).
- Pull Requests und *Share Project on GitHub* funktionieren mit Token genau wie mit OAuth. GitHub-Issues gibt es
  nicht: Das Modul `intellij.vcs.github.tracker` braucht das Tasks-Plugin, und das ist nicht im Produkt;
  GitHub Enterprise bleibt über „Log In to GitHub Enterprise…“ mit Token erreichbar.
