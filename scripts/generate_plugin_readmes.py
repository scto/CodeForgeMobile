#!/usr/bin/env python3
"""Erzeugt eine README.md für jedes Plugin aus seinem plugin.json (und bei Code-Plugins aus dem Quelltext).

Aufruf:  python3 scripts/generate_plugin_readmes.py [--check]

Erfasst: plugins/code/*, plugins/tools/src/*, plugins/textmate/src/*, plugins/themes/src/*,
plugins/terminal/src/*, plugins/styles/src/*, plugins/project-templates/src/*.

* Eine README ohne die Markierungszeile (unten) gilt als handgeschrieben und bleibt unverändert.
* Eigene Abschnitte: Datei `README.extra.md` neben plugin.json – sie wird nach „Bedienung“ eingefügt.
* `--check` meldet veraltete READMEs (Exit-Code 1) statt sie zu schreiben – für die CI.
"""
from __future__ import annotations

import glob
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MARKER = "<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->"
STORE_URL = "https://scto.github.io/codeforge-store/"

FAMILIES = [
    ("plugins/code/*/plugin.json", "code"),
    ("plugins/tools/src/*/plugin.json", "tool"),
    ("plugins/textmate/src/*/plugin.json", "theme"),
    ("plugins/themes/src/*/plugin.json", "theme"),
    ("plugins/terminal/src/*/plugin.json", "terminal"),
    ("plugins/styles/src/*/plugin.json", "style"),
    ("plugins/project-templates/src/*/plugin.json", "template"),
]

PERMISSIONS = {
    "ui": "eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)",
    "editor": "geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor",
    "commands": "Befehle in Befehlspalette und Menüs",
    "commands.execute": "Befehle der App und anderer Plugins ausführen",
    "files.read": "Dateien des Projekts lesen",
    "files.write": "Dateien des Projekts schreiben",
    "shell": "Programme im Terminal-Umfeld ausführen (Termux/Ubuntu)",
    "run": "Programme mit Ausgabe im Ausführen-Panel starten",
    "build": "Gradle-Builds starten und Ergebnisse lesen",
    "project": "Projektmodell (Module, Abhängigkeiten) lesen",
    "project-events": "auf Öffnen und Schließen von Projekten reagieren",
    "file-events": "auf Öffnen, Speichern und Ändern von Dateien reagieren",
    "events": "allgemeine IDE-Ereignisse empfangen",
    "settings.read": "App- und Editor-Einstellungen lesen",
    "settings.write": "App- und Editor-Einstellungen ändern",
    "network": "Netzwerkzugriff",
    "git.read": "Git-Repository lesen",
    "git.write": "Git-Befehle mit Änderungen ausführen",
    "git.credentials": "gespeicherte Git-Zugangsdaten verwenden",
    "ai": "die in der App eingestellte KI nutzen (zählt aufs Tageslimit)",
    "notifications": "Benachrichtigungen anzeigen",
}

MENU_PLACES = {
    "commandPalette": "Befehlspalette",
    "editor/context": "Editor-Kontextmenü",
    "fileTree/context": "Kontextmenü im Dateibaum",
}

UI_POINTS = {
    "SIDEBAR": "Seitenleiste",
    "TOOL_WINDOW": "Werkzeugfenster (unteres Panel)",
    "SCREEN": "Vollbild-Ansicht",
    "SETTINGS_PAGE": "eigene Einstellungsseite",
    "EDITOR_VIEW": "Editor-Ansicht (Tab)",
    "STATUS_BAR": "Statusleiste",
}

TYPE_LABEL = {
    "code": "Code-Plugin",
    "tool": "Werkzeug-Plugin",
    "theme": "Farbschema",
    "terminal": "Terminal-Farbschema",
    "style": "Oberflächen-Stil",
    "template": "Projektvorlage",
}


def esc(text: object) -> str:
    """Text für Markdown-Tabellenzellen."""
    return str(text).replace("|", "\\|").replace("\n", " ")


def suffix_type(manifest: dict, family: str) -> str:
    """Genauere Art aus der Plugin-ID (…​.lsp, …​.formatter, …​.bundle)."""
    pid = manifest["id"]
    for end, label in ((".lsp", "Sprachserver"), (".formatter", "Formatierer"), (".bundle", "Paket"), (".pack", "Paket")):
        if pid.endswith(end):
            return label
    if family == "code" and manifest.get("sandbox"):
        return "Code-Plugin (Sandbox)"
    return TYPE_LABEL[family]


def source_ui(plugin_dir: str) -> tuple[list[str], list[tuple[str, str]]]:
    """Aus dem Quelltext: registrierte UI-Punkte (mit Titeln) und im Code registrierte Befehle."""
    points: list[str] = []
    commands: list[tuple[str, str]] = []
    titles: dict[str, str] = {}
    texts = []
    for path in glob.glob(os.path.join(plugin_dir, "src/main/**/*.kt"), recursive=True):
        with open(path, encoding="utf-8") as fh:
            texts.append(fh.read())
    for text in texts:
        for m in re.finditer(r'override val title(?:: String)? = "([^"]+)"', text):
            classes = re.findall(r"\bclass (\w+)", text[: m.start()])
            if classes:
                titles.setdefault(classes[-1], m.group(1))
    for text in texts:
        for point, ctor in re.findall(r"register\(\s*PluginUiPoints\.(\w+)\s*,\s*(\w+)", text):
            label = UI_POINTS.get(point, point)
            title = titles.get(ctor)
            entry = f"{label} „{title}“" if title else label
            if entry not in points:
                points.append(entry)
        for cid, title in re.findall(r'commands\.register\(\s*"([^"]+)"\s*,\s*"([^"]+)"', text):
            commands.append((cid, title))
        for cid, title in re.findall(r'registerCommand\(\s*"([^"]+)"\s*,\s*"([^"]+)"', text):
            commands.append((cid, title))
    return points, commands


def settings_table(settings: dict) -> list[str]:
    items = settings.get("items", [])
    if not items:
        return []
    out = ["## Einstellungen", "",
           "Einstellbar unter **Einstellungen → Plugins → " + esc(settings.get("title", "Plugin")) + "**, in "
           "`~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.", "",
           "| Schlüssel | Bedeutung | Typ | Standard |", "|---|---|---|---|"]
    for item in items:
        kind = item.get("type", "text")
        kind_label = {"text": "Text", "boolean": "Ja/Nein", "number": "Zahl"}.get(kind, kind)
        if kind == "choice":
            opts = ", ".join(f"`{o['value']}` ({o.get('label', '')})" for o in item.get("options", []))
            kind = f"Auswahl: {opts}"
        elif kind == "number" and ("min" in item or "max" in item):
            kind = f"Zahl {item.get('min', '')}–{item.get('max', '')}"
        else:
            kind = kind_label
        default = item.get("default", "")
        req = " (Pflicht)" if item.get("required") else ""
        out.append(f"| `{item['key']}` | {esc(item.get('title', ''))}{req} | {esc(kind)} | {esc(default) if default != '' else '–'} |")
    out.append("")
    return out


def requires_lines(requires: list) -> list[str]:
    if not requires:
        return []
    out = ["## Voraussetzungen", "",
           "Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende "
           "Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.", ""]
    for req in requires:
        check = f" (geprüft über `{req['check']}`)" if req.get("check") else ""
        out.append(f"* `{req.get('name', '?')}` über `{req.get('manager', 'pkg')}`{check}")
    out.append("")
    return out


def usage_lines(manifest: dict, family: str, plugin_dir: str) -> list[str]:
    co = manifest.get("contributes", {})
    out: list[str] = []
    if family == "code":
        points, code_commands = source_ui(plugin_dir)
        places = {"files": "als Reiter im Panel „Dateien“", "search": "als Reiter im Panel „Suche“",
                  "git": "als Reiter im Git-Panel", "rail": "mit eigenem Symbol in der Seitenleiste",
                  "tools": "als Kachel im Panel „Werkzeuge“ (lange drücken heftet an die Seitenleiste an)"}
        views = co.get("views", [])
        for p in points:
            if views and p.startswith(UI_POINTS["SIDEBAR"]):
                for v in views:
                    when = f" – nur bei `{v['when']}`" if v.get("when") else ""
                    out.append(f"* **{p.replace(UI_POINTS['SIDEBAR'], 'Ansicht')}** {places.get(v.get('container', 'tools'), '')}{when}.")
            elif p.startswith(UI_POINTS["SIDEBAR"]):
                out.append(f"* **{p.replace(UI_POINTS['SIDEBAR'], 'Ansicht')}** {places['tools']}.")
            else:
                out.append(f"* **{p}** – erscheint nach dem Aktivieren des Plugins.")
        declared = {c["id"]: c for c in co.get("commands", [])}
        titles = {cid: c.get("title", cid) for cid, c in declared.items()}
        for cid, title in code_commands:
            titles.setdefault(cid, title)
        places: dict[str, list[str]] = {}
        for place, entries in co.get("menus", {}).items():
            for e in entries:
                places.setdefault(e["command"], []).append(MENU_PLACES.get(place, place))
        keys = {k["command"]: k["key"] for k in co.get("keybindings", [])}
        if titles:
            out += ["", "| Befehl | Wo | Tastenkürzel |", "|---|---|---|"]
            for cid, title in titles.items():
                where = ", ".join(places.get(cid, ["Befehlspalette"]))
                out.append(f"| {esc(title)} | {esc(where)} | {('`' + keys[cid] + '`') if cid in keys else '–'} |")
        events = manifest.get("activationEvents")
        if events:
            out += ["", "Aktiv bei: " + ", ".join(f"`{e}`" for e in events) + "."]
    elif family == "tool":
        tools = co.get("tools", [])
        if tools:
            out.append("Werkzeuge erscheinen im **PT-Menü** im Kopf des Dateibaums; die Ausgabe läuft live mit.")
            out.append("")
            for t in tools:
                out.append(f"* **{esc(t['label'])}** – {esc(t.get('description', ''))}")
                prompt = t.get("prompt")
                if prompt:
                    for o in prompt.get("options", []):
                        out.append(f"  * `{o['value']}`: {esc(o.get('label', ''))}")
                    if prompt.get("textLabel"):
                        out.append(f"  * Eingabe: {esc(prompt['textLabel'])}")
                if t.get("confirm"):
                    out.append(f"  * Hinweis: {esc(t['confirm'])}")
        for f in co.get("formatters", []):
            exts = ", ".join(f.get("extensions", []))
            out.append(f"* Formatierer **{esc(f['label'])}** für `{exts}` – Editor-Menü → „Formatieren“ "
                       "bzw. beim Speichern, wenn „Beim Speichern formatieren“ an ist.")
        for s in co.get("lspServers", []):
            langs = ", ".join(s.get("languages", []))
            cmd = " ".join(s.get("command", [])) if isinstance(s.get("command"), list) else s.get("command", "")
            out.append(f"* Sprachserver **{esc(s['label'])}** für {esc(langs)} (Start: `{esc(cmd)}`) – startet "
                       "automatisch beim Öffnen einer passenden Datei. Pfad, Argumente und Umgebung lassen sich in "
                       "`~/.codeforge/lsp.json` überschreiben.")
        pack = co.get("extensionPack", [])
        if pack:
            out.append("Installiert diese Plugins zusammen:")
            out.append("")
            out += [f"* `{p}`" for p in pack]
    elif family in ("theme", "terminal"):
        themes = co.get("colorThemes", []) + co.get("terminalThemes", [])
        where = ("**Einstellungen → Darstellung → Farbschema**" if family == "theme"
                 else "**Terminal → Einstellungen → Farbschema**")
        out.append(f"Auswahl unter {where}:")
        out.append("")
        for t in themes:
            mode = {"vs-dark": "dunkel", "vs": "hell", "hc-black": "Kontrast"}.get(t.get("uiTheme", ""), t.get("uiTheme", ""))
            out.append(f"* {esc(t['label'])} ({mode})")
    elif family == "style":
        for s in co.get("workbenchStyles", []):
            out.append(f"* **{esc(s['label'])}** – {esc(s.get('description', ''))}")
        out.append("")
        out.append("Auswahl unter **Einstellungen → Darstellung → Oberflächen-Stil**.")
    elif family == "template":
        for t in co.get("projectTemplates", []):
            langs = ", ".join(t.get("languages", []))
            dsl = t.get("gradleDsl")
            extra = f", Gradle-DSL {'/'.join(dsl) if isinstance(dsl, list) else dsl}" if dsl else ""
            extra += f", minSdk {t['minSdk']}" if t.get("minSdk") else ""
            out.append(f"* **{esc(t['label'])}** – {esc(t.get('description', ''))} (Sprachen: {esc(langs)}{extra})")
        out.append("")
        out.append("Auswahl im Projekt-Assistenten (**Startseite → Neues Projekt**).")
    if not out:
        return []
    return ["## Bedienung", ""] + out + [""]


def permission_lines(perms: list) -> list[str]:
    if not perms:
        return []
    out = ["## Berechtigungen", ""]
    out += [f"* `{p}` – {PERMISSIONS.get(p, 'siehe docs/plugins/api-referenz.md')}" for p in perms]
    return out + [""]


def install_lines(manifest: dict, family: str, rel_dir: str) -> list[str]:
    name = os.path.basename(rel_dir)
    out = ["## Installation", "", f"* **Store:** in der App unter **Plugins → Store** nach „{manifest['name']}“ suchen "
           f"oder im [Web-Store]({STORE_URL})."]
    if family == "code":
        if manifest.get("sandbox"):
            out.append("* Läuft in der Prozess-Sandbox und lässt sich direkt aus dem Store installieren.")
        else:
            out.append("* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ "
                       "installieren (Sideload).")
        out.append(f"* **Selbst bauen:** `./gradlew :plugins:code:{name}:packagePlugin` → `plugins/code/out/{name}/`.")
    else:
        out.append(f"* **Sideload:** Ordner `{rel_dir}` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.")
    return out + [""]


def render(path: str, family: str) -> str:
    plugin_dir = os.path.dirname(path)
    rel_dir = os.path.relpath(plugin_dir, ROOT)
    with open(path, encoding="utf-8") as fh:
        manifest = json.load(fh)
    lines = [f"# {manifest['name']}", "", MARKER, ""]
    meta = [f"**{suffix_type(manifest, family)}**", f"Version {manifest.get('version', '?')}", f"API {manifest.get('apiVersion', '?')}"]
    if manifest.get("minHostVersion"):
        meta.append(f"ab CodeForgeMobile {manifest['minHostVersion']}")
    lines += [" · ".join(meta), "", f"`{manifest['id']}`", "", manifest.get("description", "").strip(), ""]
    tags = manifest.get("tags") or []
    cats = manifest.get("categories") or []
    if cats or tags:
        lines += ["Kategorien: " + ", ".join(f"`{c}`" for c in cats) + ("  " if cats else "")
                  + ("\nSchlagwörter: " + ", ".join(tags) if tags else ""), ""]
    lines += usage_lines(manifest, family, plugin_dir)
    extra = os.path.join(plugin_dir, "README.extra.md")
    if os.path.exists(extra):
        with open(extra, encoding="utf-8") as fh:
            lines += [fh.read().strip(), ""]
    co = manifest.get("contributes", {})
    lines += settings_table(co.get("settings", {}))
    lines += requires_lines(co.get("requires", []))
    lines += permission_lines(manifest.get("permissions", []))
    lines += install_lines(manifest, family, rel_dir)
    if manifest.get("license"):
        lines += ["## Lizenz", "", str(manifest["license"]), ""]
    return "\n".join(lines).rstrip() + "\n"


def main() -> int:
    check = "--check" in sys.argv
    written, skipped, stale = 0, 0, []
    for pattern, family in FAMILIES:
        for path in sorted(glob.glob(os.path.join(ROOT, pattern))):
            target = os.path.join(os.path.dirname(path), "README.md")
            if os.path.exists(target):
                with open(target, encoding="utf-8") as fh:
                    current = fh.read()
                if MARKER not in current:
                    skipped += 1
                    continue
            else:
                current = None
            content = render(path, family)
            if content == current:
                continue
            if check:
                stale.append(os.path.relpath(target, ROOT))
                continue
            with open(target, "w", encoding="utf-8") as fh:
                fh.write(content)
            written += 1
    if check:
        for s in stale:
            print("veraltet:", s)
        return 1 if stale else 0
    print(f"geschrieben: {written}, handgeschrieben (unverändert): {skipped}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
