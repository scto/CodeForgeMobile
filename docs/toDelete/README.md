# Ablage: veraltete Dokumente (`old/`)

Diese Dateien beschreiben einen früheren Stand und sind durch aktuelle Dokumente ersetzt. Sie gehören nicht zur
Website (`exclude_docs` in `mkdocs.yml`) und können nach Durchsicht gelöscht werden.

| Datei | Grund | Ersetzt durch |
|---|---|---|
| `old/Flutter-aus-Quellen.md` (früher `Flutter.md` im Hauptordner) | Handanleitung Flutter aus Quellen; die App bringt Flutter über die Flutter-Suite und `codeforge-env` mit | Store-Plugin Flutter-Suite |
| `old/assets/*` (früher `assets/` im Hauptordner) | alte Tree-sitter-/JNI-Bauskripte und ein Bericht über eine verworfene Termux-Einbindung | `plugins/tools/suites/build_treesitter.sh`, [termux-integration.md](../dev/termux-integration.md) |
| `old/dev/editor-sora-bonsai.md` | Integrationsstand Oktober 2026 (Bonsai, Sora, Workspace) | [DeveloperGuide](../dev/DeveloperGuide.md), [workspace-konzept.md](../dev/workspace-konzept.md) |
| `old/dev/editor-werkzeuge-git.md` | Zwischenbericht 2026-10-06 („nichts gebaut“) | [status.md](../dev/status.md) |
| `old/dev/kdoc-status.md` | einmalige Auswertung 2026-11-26 | `python3 scripts/kdoc-gap.py` |
| `old/infra/bootstrap-apt-erklaerung.md` | Geschichte des ersten, verworfenen APT-Ansatzes | [pipeline-anleitung.md](../infra/pipeline-anleitung.md) |
| `old/infra/build-skript.md` | Überblick über das Bauskript, Stand 2026-10-11 | [pipeline-anleitung.md](../infra/pipeline-anleitung.md), `tools/apt/build_codeforge_repo.md` |
| `old/scaffold-README.md` (früher `docs/sub/README.md`) | README aus der Scaffold-Phase (25 Module) | [README](../../README.md) |
| `old/agents-agy/*` (früher `.agents/agy/`) | Aufgabenbeschreibungen 01–61 für Agenten aus der Aufbauphase, abgearbeitet; Stand in `TASKS-STATUS.md` | [status.md](../dev/status.md), CHANGELOG |
