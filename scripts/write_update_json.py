#!/usr/bin/env python3
"""Schreibt update.json für die App-Update-Prüfung von CodeForgeMobile (Release-Workflow).

Schema 2 – oben die stabile Version (unverändert lesbar für ältere Apps), unter "channels" weitere Kanäle:
{"schema":2,"versionCode":30603,"versionName":"3.6.3","apkUrl":"…","sha256":"…","size":…,"published":"YYYY-MM-DD",
 "changes":{"de":"…","en":"…"},
 "channels":{"prerelease":{"versionCode":…,"versionName":"…","apkUrl":"…","sha256":"…","size":…,"published":"…","changes":{…}}}}
--channel stable ersetzt den oberen Teil (und verwirft eine ältere Vorabversion), --channel prerelease nur
channels.prerelease; der jeweils andere Teil einer vorhandenen Datei (--out) bleibt erhalten.
Änderungen: docs/release-notes/<Version>.md bzw. <Version>.en.md ohne Überschrift, gekürzt.
"""
import argparse
import datetime
import hashlib
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MAX_CHANGES = 1500
SCHEMA = 2
ENTRY_KEYS = ("versionCode", "versionName", "apkUrl", "sha256", "size", "published", "changes")


def notes(version, suffix):
    p = ROOT / "docs" / "release-notes" / f"{version}{suffix}.md"
    if not p.is_file():
        return ""
    lines = [l for l in p.read_text(encoding="utf-8").splitlines() if not l.startswith("# ")]
    text = "\n".join(lines).split("\n---", 1)[0].strip()
    return text if len(text) <= MAX_CHANGES else text[:MAX_CHANGES].rsplit("\n", 1)[0] + "\n…"


def merge(existing, entry, channel):
    """Neue update.json aus [existing] (oder {}) und [entry] für [channel]."""
    channels = dict(existing.get("channels") or {})
    if channel == "stable":
        data = {"schema": SCHEMA, **entry}
        pre = channels.get("prerelease")
        if pre and int(pre.get("versionCode", 0)) <= entry["versionCode"]:
            channels.pop("prerelease")
    else:
        data = {"schema": SCHEMA, **{k: existing[k] for k in ENTRY_KEYS if k in existing}}
        channels[channel] = entry
    if channels:
        data["channels"] = channels
    return data


def main():
    a = argparse.ArgumentParser()
    for k in ("version", "code", "tag", "apk", "repo", "out"):
        a.add_argument(f"--{k}", required=True)
    a.add_argument("--channel", choices=("stable", "prerelease"), default="stable")
    o = a.parse_args()
    apk = Path(o.apk)
    entry = {
        "versionCode": int(o.code),
        "versionName": o.version,
        "apkUrl": f"https://github.com/{o.repo}/releases/download/{o.tag}/{apk.name}",
        "sha256": hashlib.sha256(apk.read_bytes()).hexdigest(),
        "size": apk.stat().st_size,
        "published": datetime.date.today().isoformat(),
        "changes": {"de": notes(o.version, ""), "en": notes(o.version, ".en") or notes(o.version, "")},
    }
    out = Path(o.out)
    existing = json.loads(out.read_text(encoding="utf-8")) if out.is_file() else {}
    data = merge(existing, entry, o.channel)
    out.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"update.json ({o.channel}): {o.version} ({o.code})")


if __name__ == "__main__":
    main()
