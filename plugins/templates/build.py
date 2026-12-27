#!/usr/bin/env python3
"""Baut alle deklarativen Vorlagen zu installierbaren ZIPs (plugins/templates/build/<ordner>.zip).

Aufruf:  python3 plugins/templates/build.py [--out ORDNER] [--prefix P] [vorlage-oder-pfad ...]
  --out ORDNER  legt je Plugin ORDNER/<P><name>/<P><name>.zip samt plugin.json ab (z. B. plugins/examples/out)
Prüft vorher, dass alle JSON-Dateien gültig sind und alle in plugin.json referenzierten Dateien existieren,
und gibt je ZIP die SHA-256 aus (für den Store-Katalog). Das Code-Plugin baut Gradle:
  ./gradlew :plugins:templates:code-plugin:packagePlugin
"""
import json, sys
from pathlib import Path
import os as _os
sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), "..", "scripts"))
import pluginkit  # noqa: E402

ROOT = Path(__file__).resolve().parent
OUT = ROOT / "build"


def referenced_paths(manifest):
    c = manifest.get("contributes", {})
    for kind in ("colorThemes", "iconThemes", "terminalThemes", "languagePacks", "grammars", "snippets"):
        for item in c.get(kind, []):
            yield item["path"]
    for tool in c.get("agentTools", []):  # Skripte unter ${pluginDir}
        for part in tool["command"]:
            if part.startswith("${pluginDir}/"):
                yield part[len("${pluginDir}/"):]


def check(folder):
    manifest = json.loads((folder / "plugin.json").read_text(encoding="utf-8"))
    for f in folder.rglob("*.json"):
        json.loads(f.read_text(encoding="utf-8"))
    for rel in referenced_paths(manifest):
        if ".." in rel or rel.startswith("/") or not (folder / rel).is_file():
            raise SystemExit(f"{folder.name}: Datei fehlt/ungültig: {rel}")
    if "entryPointClass" in manifest:
        raise SystemExit(f"{folder.name}: Code-Plugins baut Gradle, nicht dieses Skript")
    return manifest


def build(folder, out=None, prefix=""):
    check(folder)
    if out is None:
        OUT.mkdir(exist_ok=True)
        target = OUT / f"{folder.name}.zip"
    else:
        name = prefix + folder.name
        (out / name).mkdir(parents=True, exist_ok=True)
        target = out / name / f"{name}.zip"
        (out / name / "plugin.json").write_bytes((folder / "plugin.json").read_bytes())
    pluginkit.pack(folder, target, "plugins/templates/build.py")


if __name__ == "__main__":
    args = sys.argv[1:]
    out, prefix = None, ""
    while args and args[0] in ("--out", "--prefix"):
        if len(args) < 2:
            raise SystemExit(f"{args[0]} braucht einen Wert")
        if args[0] == "--out":
            out = Path(args[1]).resolve()
        else:
            prefix = args[1]
        args = args[2:]
    names = args
    # Name = Vorlage unter templates/, sonst Pfad zu einem beliebigen Plugin-Ordner (z. B. plugins/examples/guide/nord-night)
    folders = [(Path(n).resolve() if (Path(n) / "plugin.json").is_file() else ROOT / n) for n in names] if names else [
        p.parent for p in sorted(ROOT.glob("*/plugin.json")) if "entryPointClass" not in p.read_text(encoding="utf-8")
    ]
    for folder in folders:
        build(folder, out, prefix)
