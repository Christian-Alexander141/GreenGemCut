# 0004 – Zielplattform IntelliJ IDEA 2026.3, Kotlin 2.4, Java-21-Bytecode

Status: angenommen
Datum: 2026-12-10

## Kontext

Beim Start von M0 ist IntelliJ IDEA 2026.3.1 (Build 263) die aktuelle Version. Nach Version 2025.3 ist keine separate Community Edition mehr erschienen; Plugins werden gegen die einheitliche IntelliJ IDEA entwickelt. Die IDE bringt ihre eigene Kotlin-Standardbibliothek mit.

## Entscheidung

- Plugin-Ziel: IntelliJ IDEA 2026.3.1, `sinceBuild = 263`, ohne Obergrenze.
- Build mit Gradle 9.9.3 und IntelliJ Platform Gradle Plugin 2.20.1.
- Kotlin 2.4.21 – die Version, die auch die offizielle Plugin-Vorlage von JetBrains verwendet. Neuere Kotlin-Versionen erst übernehmen, wenn die Ziel-IDE eine passende Standardbibliothek mitbringt.
- Alle Module erzeugen Java-21-Bytecode (`--release 21`), auch wenn lokal ein neueres JDK verwendet wird.
- Das Plugin bündelt keine eigene Kotlin-Standardbibliothek; die Kernmodule bringen sie für CLI und Tests selbst mit.

## Folgen

- Versionen stehen zentral in `gradle/libs.versions.toml`; die Version des IntelliJ Platform Gradle Plugin zusätzlich in `settings.gradle.kts`.
- Beim Wechsel der Ziel-IDE müssen Kotlin-Version und Bytecode-Level gemeinsam geprüft werden; der Plugin Verifier in der CI zeigt Inkompatibilitäten.
