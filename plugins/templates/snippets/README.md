# Vorlage: Snippets

Code-Bausteine im VS-Code-Format, schreibgeschützt in der App.

* **Dateien:** `snippets/kotlin.json` (`prefix`, `body`, `description`)
* **Verwendung:** Auto-Vervollständigung im Editor; Snippet-Einstellungen
* **Bauen:** `python3 plugins/templates/build.py snippets` → `templates/build/snippets.zip`
* **Installieren:** Einstellungen → Store → Installiert → „+“ (Sideload) oder als Store-Eintrag (Kategorie siehe `docs/plugins/entwickler-leitfaden.md`).
* **Anpassen:** `id` in `plugin.json` ändern (eindeutig, z. B. `com.deinname.mein-plugin`), Texte und Dateien ersetzen.
