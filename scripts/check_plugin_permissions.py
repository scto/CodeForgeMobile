#!/usr/bin/env python3
"""Prüft, ob mitgelieferte Code-Plugins die Berechtigungen deklarieren, die ihre IDE-API-Aufrufe brauchen.

HostIdeApi prüft jede Berechtigung erst zur Laufzeit (SecurityException); fehlt sie in plugin.json → permissions,
schlägt der Aufruf beim Nutzer fehl (oft still in runCatching). Diese statische Prüfung sucht Aufrufe der Form
`ide.<bereich>.<methode>(` in plugins/code/*/src/main und vergleicht sie mit plugin.json.

Aufruf: python3 scripts/check_plugin_permissions.py   (Exit 1 bei fehlender Berechtigung)
"""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PLUGINS = ROOT / "plugins" / "code"

# (Bereich, Methode oder None für alle) → Berechtigung; entspricht den require()-Aufrufen in HostIdeApi/HostAiApi.
RULES = {
    ("commands", "execute"): "commands.execute",
    ("commands", "list"): "commands.execute",
    ("commands", "register"): "commands",
    ("events", None): "events",
    ("settings", "set"): "settings.write",
    ("settings", None): "settings.read",
    ("ai", None): "ai",
    ("editor", None): "editor",
    ("files", "projectRoot"): None,
    ("files", "list"): "files.read",
    ("files", "exists"): "files.read",
    ("files", "read"): "files.read",
    ("files", None): "files.write",
    ("git", "accessToken"): "git.credentials",
    ("git", "status"): "git.read",
    ("git", "diff"): "git.read",
    ("git", "branches"): "git.read",
    ("git", None): "git.write",
    ("navigation", None): "ui",
    ("statusBar", "set"): "ui",
}
CALL = re.compile(r"\bide\.(commands|events|settings|ai|editor|files|git|navigation|statusBar)\.([A-Za-z]+)\(")


def needed(area, method):
    if (area, method) in RULES:
        return RULES[(area, method)]
    return RULES.get((area, None))


def main():
    problems = []
    for manifest in sorted(PLUGINS.glob("*/plugin.json")):
        plugin = manifest.parent
        declared = set(json.loads(manifest.read_text(encoding="utf-8")).get("permissions", []))
        missing = {}
        for src in sorted((plugin / "src" / "main").rglob("*.kt")):
            for no, line in enumerate(src.read_text(encoding="utf-8").splitlines(), 1):
                for area, method in CALL.findall(line):
                    perm = needed(area, method)
                    if perm and perm not in declared:
                        missing.setdefault(perm, f"{src.relative_to(ROOT)}:{no} (ide.{area}.{method})")
        for perm, where in sorted(missing.items()):
            problems.append(f"{plugin.name}: Berechtigung '{perm}' fehlt in plugin.json – benutzt in {where}")
    for p in problems:
        print(p)
    if problems:
        sys.exit(1)
    print(f"Berechtigungen der Code-Plugins vollständig ({len(list(PLUGINS.glob('*/plugin.json')))} Plugins).")


if __name__ == "__main__":
    main()
