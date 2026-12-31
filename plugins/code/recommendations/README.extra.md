## Woher die Vorschläge kommen

1. **Workspace** – `.codeforge/extensions.json` (`recommendations`, `unwantedRecommendations`), wie `.vscode/extensions.json`.
2. **Aus VS Code** – `.vscode/extensions.json`; bekannte Erweiterungen (Error Lens, GitLens, Draw.io Integration,
   REST Client, Todo Tree, Dart/Flutter, rust-analyzer, Pylance, Red Hat Java/YAML/XML …) werden auf das passende
   CodeForge-Plugin abgebildet.
3. **Passend zum Projekt** – Dateien im Workspace (ohne `build`, `node_modules`, versteckte Ordner): z. B.
   `build.gradle.kts` → Gradle-Aufgaben, kmp-lsp; `androidx.compose` in den Build-Dateien → Composable Map;
   `pubspec.yaml` → Dart-Server, Flutter-Generatoren; `Cargo.toml` → rust-analyzer; `*.drawio` → draw.io-Editor.
   Wird ein Sprachserver empfohlen, kommt Error Lens dazu.

**Holen** öffnet den Store mit dem Plugin (Befehl `cfm.store.open`). **Für Workspace empfehlen** schreibt die ID in
`.codeforge/extensions.json` (für alle, die das Projekt öffnen), **Ausblenden** trägt sie unter
`unwantedRecommendations` ein. Installierte Plugins erkennt die App über `cfm.plugins.installed`.
