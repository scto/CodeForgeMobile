# Werkzeuge

| Ordner | Inhalt |
|---|---|
| `apt/` | Bau des APT-Repos `scto/terminal-packages-codeforge`: `build_codeforge_repo.sh` (Termux-Docker-Builder, Präfix `com.codeforge.app`), Etappen `apt-stages.conf`, Gruppen `apt-groups.json`, Grenzen `apt-limits.conf`, Ausnahmen `prefix-exceptions.conf`, Paketliste `packages.sh` (`bash packages.sh --check`). Anleitung: `apt/build_codeforge_repo.md`, [Pipeline](../docs/infra/pipeline-anleitung.md). |
| `apt/` (Hilfsskripte) | `check-apt-consistency.py` + `bootstrap-forbidden.txt` (Konsistenz von Repo und Bootstrap), `apt_packages_json.py` (`packages.json` für den Paketmanager), `check-group-order.py`, `rehome-large-packages.sh` (Umzug großer Pakete ins Release `large-packages`), `setup-gpg-secrets.sh`, `fix-fork.sh`, `sync-codeforge-env-package.sh`; Tests `test_*.py`/`test_*.sh`. |
| `spikes/` | Abgeschlossene Machbarkeitsversuche (Compose-Vorschau mit kotlinc, XML→Compose, JDI/DAP-Debugger, Init-Reihenfolge). Nicht Teil des Builds, nur zum Nachlesen. |

Die APT-Skripte laufen in der CI (`.github/workflows/build-bootstrap-repo.yml`, `build-all-stages.yml`,
`rehome-large-packages.yml`); lokal brauchen sie Docker und die Signaturschlüssel. Allgemeine Projekt-Skripte
(Release, Plugin-SDK, Prüfungen, Kataloge) liegen in `scripts/`.
