#!/usr/bin/env python3
"""Erzeugt bzw. aktualisiert libs/terminal-engine/src/main/assets/tool-catalog.json.

Der Werkzeug-Katalog beschreibt alle Komponenten, die Onboarding und SDK-Manager anbieten: Versionen
(Installations-ID von `codeforge-env install`), Bezeichnung, Kanal, Empfehlung, Umgebung (Termux/Ubuntu),
Download- und Installationsgröße je Architektur, Hinweise und Abhängigkeiten.

Quellen (alle öffentlich):
  * sdk-manager.json        scto/codeforge-tools   – welche SDK-/NDK-/CMake-Versionen der Mirror hat
  * catalog.json            scto/codeforge-tools   – Release-Assets mit Größen
  * packages.json           terminal-packages-codeforge – Termux-Pakete (JDK, Gradle, Kotlin, git) mit Größe
  * store.json              scto/codeforge-store   – Sprach-Suiten (Version, Größe)
  * services.gradle.org     – aktuelle Gradle-Version (Ubuntu)

Empfehlungen folgen `codeforge-env setup` (PINS unten). Neue Versionen der Quellen landen automatisch im
Katalog; der Workflow „Update tool catalog“ ruft dieses Skript wöchentlich auf und committet Änderungen.

Aufruf: python3 scripts/update_tool_catalog.py [--check] [--offline]
  --check    nur prüfen, ob die Datei aktuell ist (Exit 1, wenn nicht)
  --offline  ohne Netz: vorhandene Datei nur neu formatieren
"""
from __future__ import annotations

import datetime
import json
import re
import sys
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "libs/terminal-engine/src/main/assets/tool-catalog.json"

SDK_MANAGER = "https://raw.githubusercontent.com/scto/codeforge-tools/main/sdk-manager.json"
TOOLS_RELEASES = "https://raw.githubusercontent.com/scto/codeforge-tools/main/catalog.json"
PACKAGES = "https://scto.github.io/terminal-packages-codeforge/packages.json"
STORE = "https://scto.github.io/codeforge-store/store.json"
GRADLE_CURRENT = "https://services.gradle.org/versions/current"

ARCHES = ("aarch64", "arm")
ABI = {"aarch64": "arm64-v8a", "arm": "armeabi-v7a"}
BOTH = ["termux", "ubuntu"]

# Empfohlene Versionen = Standard von `codeforge-env setup`.
PINS = {
    "jdk": "jdk;21",
    "cmdline-tools": "cmdline-tools;latest",
    "platforms": "platforms;android-37.0",
    "build-tools": "build-tools;37.0.0",
    "platform-tools": "platform-tools;37.0.0",
    "ndk": "ndk;r29",
    "cmake": "cmake;3.22.1",
}

# Faktor Entpackt/Download (Archive sind xz/zip-komprimiert).
INSTALL_FACTOR = {"ndk": 3.2, "cmake": 2.6, "platforms": 1.9, "build-tools": 2.0, "platform-tools": 2.0, "cmdline-tools": 2.3}

TITLES = {
    "jdk": "JDK", "cmdline-tools": "Android SDK Command-line Tools", "platforms": "Android SDK Platform",
    "build-tools": "Android SDK Build-Tools", "platform-tools": "Android SDK Platform-Tools", "ndk": "Android NDK",
    "cmake": "CMake", "gradle": "Gradle", "kotlin": "Kotlin-Compiler", "git": "Git", "suites": "Sprach-Suiten",
}

NOTES = {
    "jdk;17": "Mindestens für Android Gradle Plugin 8.x.",
    "jdk;21": "Empfohlen: AGP 8.x und 9.x, Gradle 9, Sprachserver.",
    "jdk;25": "Neueste LTS. Ältere Gradle-Versionen (< 9.1) starten damit nicht.",
    "cmdline-tools;latest": "sdkmanager, avdmanager, apkanalyzer – nativ aus dem Mirror (scto/codeforge-tools).",
    "cmake;termux": "CMake aus dem Paketmanager der Umgebung (immer aktuell); die anderen Versionen sind native ARM-Builds im SDK-Layout.",
    "ndk": "Natives ARM-NDK (aarch64/armv7a, HomuHomu833/android-ndk-custom) – kompiliert direkt auf dem Gerät, ohne x86_64-Emulation.",
    "build-tools": "aapt2, d8, zipalign, apksigner als native ARM-Builds; die App setzt android.aapt2FromMavenOverride.",
    "platform-tools": "adb, fastboot – native ARM-Builds.",
}


def fetch(url: str) -> bytes:
    req = urllib.request.Request(url, headers={"User-Agent": "codeforge-tool-catalog"})
    with urllib.request.urlopen(req, timeout=60) as r:
        return r.read()


def fetch_json(url: str):
    return json.loads(fetch(url))


def vkey(v: str):
    parts = re.findall(r"\d+|[a-z]+", v.lower().removeprefix("android-").removeprefix("r"))
    return [(0, int(p)) if p.isdigit() else (1, p) for p in parts]


def release_sizes(releases) -> dict[str, list[tuple[str, int]]]:
    """Tag → Liste (Asset-Name, Größe) ohne Prüfsummen-Dateien."""
    return {
        r["tag_name"]: [(a["name"], a["size"]) for a in r.get("assets", []) if not a["name"].endswith(".sha256")]
        for r in releases
    }


def asset_sizes(assets: list[tuple[str, int]], prefix: str = "") -> dict[str, int]:
    """Architektur → Größe der passenden Assets (Name beginnt mit [prefix])."""
    sizes: dict[str, int] = {}
    generic = None
    for name, size in assets:
        if prefix and not name.startswith(prefix):
            continue
        if "aarch64" in name or "arm64-v8a" in name:
            sizes["aarch64"] = size
        elif "armv7a" in name or "armeabi-v7a" in name:
            sizes["arm"] = size
        elif generic is None:
            generic = size
    if not sizes and generic is not None:
        sizes = {"aarch64": generic, "arm": generic}
    return sizes


def tag_for(item_id: str) -> tuple[str, str] | None:
    """Release-Tag und Asset-Präfix im Mirror."""
    cat, _, ver = item_id.partition(";")
    return {
        "ndk": (f"android-ndk-{ver}", ""),
        "cmake": (f"cmake-{ver}", ""),
        "platforms": (f"android-platform-{ver.removeprefix('android-')}", ""),
        "build-tools": (f"msmt-platform-tools-{ver}", "build-tools-"),
        "platform-tools": (f"msmt-platform-tools-{ver}", "platform-tools-"),
    }.get(cat)


def label_for(cat: str, ver: str) -> str:
    if cat == "jdk":
        return f"{ver} LTS" if ver in ("17", "21", "25") else ver
    if cat == "platforms":
        return f"API {ver.removeprefix('android-')}"
    if cat == "cmake" and ver == "termux":
        return "Paketmanager (aktuell)"
    if cat == "cmdline-tools":
        return "aktuell"
    return ver


def channel_for(cat: str, ver: str) -> str:
    if cat == "jdk":
        return "lts"
    if ver in ("termux", "latest"):
        return "stable"
    v = vkey(ver)
    major = v[0][1] if v and v[0][0] == 0 else 0
    legacy_below = {"platforms": 33, "build-tools": 33, "platform-tools": 33, "ndk": 26, "cmake": 3}
    if cat in legacy_below and isinstance(major, int) and major < legacy_below[cat]:
        return "legacy"
    if cat == "cmake" and ver.startswith("3.") and vkey(ver) < vkey("3.22.0"):
        return "legacy"
    return "stable"


def sdk_tools(sdk, sizes, pkgs) -> list[dict]:
    by_cat: dict[str, dict[str, dict]] = {}
    for arch in ARCHES:
        for it in sdk["items"].get(arch, []):
            cat, _, ver = it["id"].partition(";")
            entry = by_cat.setdefault(cat, {}).setdefault(it["id"], {"version": it["version"], "arches": set()})
            entry["arches"].add(arch)
    tools = []
    for cat in ("jdk", "cmdline-tools", "platforms", "build-tools", "platform-tools", "ndk", "cmake"):
        releases = []
        for item_id, e in by_cat.get(cat, {}).items():
            ver = item_id.partition(";")[2]
            rel = {
                "id": item_id,
                "version": e["version"],
                "label": label_for(cat, ver),
                "channel": channel_for(cat, ver),
                "distros": ["termux"] if item_id == "cmake;termux" else BOTH,
                "abis": sorted(ABI[a] for a in e["arches"]),
            }
            down: dict[str, int] = {}
            if cat == "jdk":
                kb = pkgs.get(f"openjdk-{ver}")
                if kb:
                    down = {a: kb * 1024 // 2 for a in e["arches"]}  # Paket ≈ halbe Installationsgröße
                    rel["installedBytes"] = {a: kb * 1024 for a in e["arches"]}
            elif item_id == "cmake;termux":
                kb = pkgs.get("cmake")
                if kb:
                    down = {a: kb * 1024 // 3 for a in e["arches"]}
                    rel["installedBytes"] = {a: kb * 1024 for a in e["arches"]}
            else:
                tag, prefix = tag_for(item_id) or ("", "")
                if cat == "cmdline-tools":
                    tag = next((t for t in sizes if t.startswith("cmdline-tools-")), "")
                down = {a: s for a, s in asset_sizes(sizes.get(tag, []), prefix).items() if a in e["arches"]}
                if down:
                    f = INSTALL_FACTOR.get(cat, 2.0)
                    rel["installedBytes"] = {a: int(s * f) for a, s in down.items()}
            if down:
                rel["downloadBytes"] = down
            note = NOTES.get(item_id) or NOTES.get(cat)
            if note:
                rel["notes"] = note
            if PINS.get(cat) == item_id:
                rel["recommended"] = True
            if cat in ("platforms", "build-tools", "cmdline-tools"):
                rel["requires"] = [{"tool": "jdk", "min": "17"}]
            releases.append(rel)
        releases.sort(key=lambda r: vkey(r["id"].partition(";")[2]) if r["version"] != "termux" else [(2, "")], reverse=True)
        if not any(r.get("recommended") for r in releases) and releases:
            stable = [r for r in releases if r["channel"] != "legacy" and r["version"] != "termux"]
            (stable or releases)[0]["recommended"] = True
        tools.append({"id": cat, "title": TITLES[cat], "releases": releases})
    return tools


def package_tools(pkgs_ver, pkgs, gradle_current) -> list[dict]:
    def pkg_rel(pid, name, extra=None):
        kb = pkgs.get(name, 0)
        rel = {
            "id": pid,
            "version": pkgs_ver.get(name, "pkg"),
            "label": pkgs_ver.get(name, "pkg"),
            "channel": "stable",
            "recommended": True,
            "distros": BOTH,
            "abis": ["arm64-v8a", "armeabi-v7a"],
        }
        if kb:
            rel["downloadBytes"] = {a: kb * 1024 // 2 for a in ARCHES}
            rel["installedBytes"] = {a: kb * 1024 for a in ARCHES}
        rel.update(extra or {})
        return rel

    gradle = pkg_rel("gradle", "gradle", {
        "notes": f"Termux: Paket gradle; Ubuntu: offizielle Distribution {gradle_current} (services.gradle.org, SHA-256 geprüft).",
        "requires": [{"tool": "jdk", "min": "17"}],
    })
    gradle["version"] = gradle["version"].split(":")[-1]
    gradle["label"] = gradle["version"]
    if gradle_current:
        gradle["ubuntuVersion"] = gradle_current
    kotlin = pkg_rel("kotlin", "kotlin", {
        "notes": "Kotlin-Compiler (kotlinc) für Skripte und die Compose-Vorschau. Ubuntu: neueste JetBrains-Distribution.",
        "requires": [{"tool": "jdk", "min": "17"}],
    })
    git = pkg_rel("git", "git", {"notes": "Versionsverwaltung; Grundlage für Git-Panel und Projekt-Klonen."})
    return [
        {"id": "gradle", "title": TITLES["gradle"], "releases": [gradle]},
        {"id": "kotlin", "title": TITLES["kotlin"], "releases": [kotlin]},
        {"id": "git", "title": TITLES["git"], "releases": [git]},
    ]


SUITES = [
    ("com.codeforge.plugin.kotlin-suite", "Kotlin-Suite",
     "Kotlin LSP (JetBrains), kotlin-language-server oder kmp-lsp – Vervollständigung, Diagnosen, Navigation.", 160),
    ("com.codeforge.plugin.java-suite", "Java-Suite",
     "Java Language Server (java-language-server) oder Eclipse JDT LS.", 60),
    ("com.codeforge.plugin.xml-suite", "XML-Suite",
     "LemMinX – Tag-/Attribut-Vervollständigung und Validierung für Layouts und Manifeste.", 25),
]


def suite_tools(store) -> list[dict]:
    items = {it["id"]: it for it in (store.get("items", store) if isinstance(store, dict) else store)}
    releases = []
    for pid, label, note, lsp_mb in SUITES:
        it = items.get(pid, {})
        size = int(it.get("size", 0) or 0)
        releases.append({
            "id": pid,
            "version": it.get("version", "1.0.0"),
            "label": label,
            "kind": "plugin",
            "channel": "stable",
            "recommended": True,
            "distros": BOTH,
            "abis": ["arm64-v8a", "armeabi-v7a"],
            "downloadBytes": {a: size + lsp_mb * 1024 * 1024 for a in ARCHES},
            "installedBytes": {a: 2 * (size + lsp_mb * 1024 * 1024) for a in ARCHES},
            "notes": note,
            "requires": [{"tool": "jdk", "min": "17"}],
        })
    return [{"id": "suites", "title": TITLES["suites"], "releases": releases}]


def build() -> dict:
    sdk = fetch_json(SDK_MANAGER)
    sizes = release_sizes(fetch_json(TOOLS_RELEASES))
    packages = fetch_json(PACKAGES)["items"]["aarch64"]
    pkgs = {p[0]: int(p[2]) for p in packages}
    pkgs_ver = {p[0]: str(p[1]) for p in packages}
    try:
        gradle_current = fetch_json(GRADLE_CURRENT).get("version", "")
    except Exception:  # noqa: BLE001 – optional
        gradle_current = ""
    store = fetch_json(STORE)
    return {
        "formatVersion": 1,
        "updated": datetime.date.today().isoformat(),
        "note": (
            "CodeForgeMobile-Werkzeugkatalog. Eingebaute Fassung; zur Laufzeit ersetzt durch die Fassung auf GitHub "
            "(main), damit neue Versionen ohne App-Update erscheinen. release.id = Installations-ID von "
            "`codeforge-env install` (bei kind=plugin die Store-ID). distros = Umgebungen, in denen die Version "
            "installierbar ist (termux, ubuntu). downloadBytes/installedBytes je Architektur (aarch64, arm). "
            "Erzeugt von scripts/update_tool_catalog.py."
        ),
        "tools": sdk_tools(sdk, sizes, pkgs) + package_tools(pkgs_ver, pkgs, gradle_current) + suite_tools(store),
    }


def render(data: dict) -> str:
    return json.dumps(data, ensure_ascii=False, indent=2) + "\n"


def main() -> int:
    check = "--check" in sys.argv
    if "--offline" in sys.argv:
        data = json.loads(OUT.read_text())
    else:
        data = build()
    old = OUT.read_text() if OUT.exists() else ""
    if old:
        # Nur Datum geändert = nichts zu tun.
        prev = json.loads(old)
        if {**prev, "updated": ""} == {**data, "updated": ""}:
            print("Werkzeugkatalog aktuell")
            return 0
    if check:
        print("Werkzeugkatalog veraltet")
        return 1
    OUT.write_text(render(data))
    n = sum(len(t["releases"]) for t in data["tools"])
    print(f"Werkzeugkatalog geschrieben: {len(data['tools'])} Werkzeuge, {n} Versionen")
    return 0


if __name__ == "__main__":
    sys.exit(main())
