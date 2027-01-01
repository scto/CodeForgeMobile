#!/usr/bin/env python3
"""Erzeugt packages.json für das APT-Repo (Paketmanager von CodeForgeMobile: Sofortansicht).

Aufruf: apt_packages_json.py <repo-wurzel> [<large-packages.txt>]
Liest dists/stable/main/binary-<arch>/Packages (aarch64, arm) und large-packages.txt (große Pakete als
Release-Asset) – bei einem flachen Repo (extras …, tools/apt/assemble_flat_repo.sh) stattdessen <repo-wurzel>/Packages,
gefiltert nach Architecture (<arch> oder all) – und schreibt <repo-wurzel>/packages.json:
  {"schema":1,"items":{"aarch64":[[name, version, größe_kib, geschützt(0/1), beschreibung], …], "arm":[…]}}
"""
import json
import sys
from pathlib import Path

ARCHES = ("aarch64", "arm")


def stanzas(text):
    for block in text.split("\n\n"):
        fields = {}
        for line in block.splitlines():
            if line[:1] in (" ", "\t") or ":" not in line:
                continue
            k, v = line.split(":", 1)
            fields[k] = v.strip()
        if "Package" in fields:
            yield fields


def main(root, large=None):
    root = Path(root)
    large_lines = Path(large or root / "large-packages.txt")
    big = large_lines.read_text(encoding="utf-8").splitlines() if large_lines.is_file() else []
    items = {}
    flat = root / "Packages"
    for arch in ARCHES:
        pk = flat if flat.is_file() else root / "dists" / "stable" / "main" / f"binary-{arch}" / "Packages"
        rows = {}
        if pk.is_file():
            for f in stanzas(pk.read_text(encoding="utf-8", errors="replace")):
                if pk == flat and f.get("Architecture") not in (arch, "all"):
                    continue
                prot = 1 if f.get("Essential") == "yes" or f.get("Priority") == "required" else 0
                rows[f["Package"]] = [f["Package"], f.get("Version", ""), int(f.get("Installed-Size", "0") or 0), prot,
                                      f.get("Description", "")]
        for line in big:
            p = line.split("|")
            if len(p) >= 6 and p[0] and p[2] in (arch, "all"):
                row = rows.get(p[0]) or [p[0], p[1], 0, 0, ""]
                row[1] = p[1]
                row[2] = row[2] or int(p[5]) // 1024
                rows[p[0]] = row
        items[arch] = sorted(rows.values(), key=lambda r: r[0])
    out = root / "packages.json"
    out.write_text(json.dumps({"schema": 1, "items": items}, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
    print(f"packages.json: " + ", ".join(f"{a} {len(v)}" for a, v in items.items()))


if __name__ == "__main__":
    main(*sys.argv[1:3])
