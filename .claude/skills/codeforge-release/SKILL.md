---
name: codeforge-release
description: Versions-Bump, Release-Build, App-Update (update.json) und Veröffentlichung von CodeForgeMobile. Nur laden und ausführen, wenn der Nutzer ausdrücklich einen Release oder Bump verlangt.
---

# Release

1. Arbeitsstand sauber, letzter „Build Debug APK“ grün.
2. Dispatch `bump-version.yml` (Eingaben `bump=<x.y.z>`, `build=release`, `prerelease=false`) per
   `gh api -X POST repos/scto/CodeForgeMobile/actions/workflows/bump-version.yml/dispatches`.
3. Workflow committet `chore(release): Version x.y.z`, startet `release-release-apk.yml`; dieser erstellt den
   Release (APK, SHA256SUMS.txt, SIGNER.txt) und schreibt `update.json` (`scripts/write_update_json.py`, nur stabil).
4. Prüfen: Run grün, `releases/latest` = neue Version, `update.json` versionCode.
5. Store-Publish nur bei Plugin-Versionssprüngen (Skill `codeforge-plugins-store`).
- Selbst keine Releases anlegen/ändern/löschen; abgelehnte Dispatches nicht umgehen, sondern melden.
