# Vorlage: Bundle

Fasst mehrere Plugins zusammen; der Store installiert fehlende Mitglieder mit.

* **Dateien:** `extensionPack` listet Plugin-IDs
* **Verwendung:** Plugins-Screen zeigt die Mitglieder
* **Bauen:** `python3 plugins/templates/build.py extension-pack` → `templates/build/extension-pack.zip`
* **Installieren:** Einstellungen → Store → Installiert → „+“ (Sideload) oder als Store-Eintrag (Kategorie siehe `docs/plugins/entwickler-leitfaden.md`).
* **Anpassen:** `id` in `plugin.json` ändern (eindeutig, z. B. `com.deinname.mein-plugin`), Texte und Dateien ersetzen.
