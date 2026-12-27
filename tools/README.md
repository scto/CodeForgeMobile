# Werkzeuge

| Ordner | Inhalt |
|---|---|
| `apt/` | Bau des APT-Repos `scto/terminal-packages-codeforge`: `build_codeforge_repo.sh` (Termux-Docker-Builder, Präfix `com.codeforge.app`), Etappen `apt-stages.conf`, Gruppen `apt-groups.json`, Grenzen `apt-limits.conf`, Ausnahmen `prefix-exceptions.conf`, Paketliste `packages.sh` (`bash packages.sh --check`). Anleitung: `apt/build_codeforge_repo.md`, [Pipeline](../docs/infra/pipeline-anleitung.md). |

Die Skripte laufen in der CI (`.github/workflows/build-bootstrap-repo.yml`, `build-all-stages.yml`); lokal brauchen sie
Docker und die Signaturschlüssel.
