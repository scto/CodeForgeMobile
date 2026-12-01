#!/usr/bin/env python3
"""Schreibt update.json für die App-Update-Prüfung von CodeForgeMobile (Release-Workflow, nur stabile Releases).

{"schema":1,"versionCode":30603,"versionName":"3.6.3","apkUrl":"…","sha256":"…","size":…,"published":"YYYY-MM-DD",
 "changes":{"de":"…","en":"…"}}
Änderungen: docs/release-notes/<Version>.md bzw. <Version>.en.md ohne Überschrift, gekürzt.
"""
import argparse
import datetime
import hashlib
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MAX_CHANGES = 1500


def notes(version, suffix):
    p = ROOT / "docs" / "release-notes" / f"{version}{suffix}.md"
    if not p.is_file():
        return ""
    lines = [l for l in p.read_text(encoding="utf-8").splitlines() if not l.startswith("# ")]
    text = "\n".join(lines).split("\n---", 1)[0].strip()
    return text if len(text) <= MAX_CHANGES else text[:MAX_CHANGES].rsplit("\n", 1)[0] + "\n…"


def main():
    a = argparse.ArgumentParser()
    for k in ("version", "code", "tag", "apk", "repo", "out"):
        a.add_argument(f"--{k}", required=True)
    o = a.parse_args()
    apk = Path(o.apk)
    data = {
        "schema": 1,
        "versionCode": int(o.code),
        "versionName": o.version,
        "apkUrl": f"https://github.com/{o.repo}/releases/download/{o.tag}/{apk.name}",
        "sha256": hashlib.sha256(apk.read_bytes()).hexdigest(),
        "size": apk.stat().st_size,
        "published": datetime.date.today().isoformat(),
        "changes": {"de": notes(o.version, ""), "en": notes(o.version, ".en") or notes(o.version, "")},
    }
    Path(o.out).write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"update.json: {o.version} ({o.code})")


if __name__ == "__main__":
    main()
