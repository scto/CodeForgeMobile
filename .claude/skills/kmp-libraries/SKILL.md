---
name: kmp-libraries
description: Auswahl und Prüfung von Kotlin-Multiplatform-Bibliotheken über den klibs.io-MCP-Server (Ziele, Maven-Koordinaten, Versionen, Lizenz, Pflege, Alternativen). Laden, bevor eine KMP-/Kotlin-Abhängigkeit empfohlen, hinzugefügt oder aktualisiert wird.
---

# KMP-Bibliotheken auswählen

Gilt für alle Agenten (siehe `AGENTS.md` im Repo-Wurzelverzeichnis).

1. Katalog über den klibs.io-MCP-Server abfragen: `https://api.klibs.io/mcp`.
2. Vor dem Eintrag in `gradle/libs.versions.toml` prüfen:
   - unterstützte Ziele (für CodeForgeMobile mindestens `android`, bei `:core:domain`/`:libs:*` ohne Android-UI
     bevorzugt auch `jvm`),
   - Maven-Koordinaten,
   - neueste bzw. neueste stabile Version,
   - Lizenz (mit Apache-2.0/MIT/BSD vereinbar; GPL nur nach Rückfrage),
   - Pflege- und Aktivitätssignale (letzte Version, offene Issues, Commits),
   - vergleichbare Alternativen – kurz begründen, warum die gewählte.
3. Abhängigkeit nur über den Version-Catalog (`libs.*`) einbinden, nie Versionen direkt im Modul.
4. Ist der MCP-Server nicht erreichbar: Angaben auf klibs.io bzw. Maven Central von Hand prüfen und das im
   Commit/der Antwort vermerken.
