#!/usr/bin/env python3
"""Baut alle Plugin-Pakete und schreibt Katalog, Archive und Website in ein Checkout von scto/codeforge-store.

Aufruf: python3 store-site/publish.py <pfad/zum/codeforge-store-checkout>

* Archive: packages/<id>.zip (Spiegel auf GitHub Pages). Heruntergeladen wird aus dem Release `packages` des Store-Repos
  (`<id>-<version>.zip`, hochgeladen von .github/workflows/packages.yml) – nur dort zählt GitHub Downloads.
* store.json (schema 1, nur ergänzt): Kategorienbaum `tree`, je Paket `categories` (Pfade), `tags`, `kind`, `size`,
  `published`, `updated`, `permissions`, `apiVersion`, `mirrorUrl`, `icon`, `repository`, `website`, `license`,
  `licenseUrl`, `changelogUrl`, `builtAt`, `versions`, `readme`. Ältere App-Versionen lesen weiter `category`.
* icons/<id>.svg (bzw. das Icon aus dem Paket) und docs/<id>/CHANGELOG.md, docs/<id>/LICENSE.txt.
* Sprach-Suiten (plugins/tools/suites/build/zips, vorher `python3 plugins/tools/suites/build_suites.py`) stehen in der
  Kategorie `tool` (installierbar auch in älteren App-Versionen) unter „Werkzeuge › Sprach-Suiten“.
* Code-Plugins (plugins/code/out, vorher `./gradlew :plugins:code:packageAll`) erscheinen in der Kategorie `plugin`
  (nur Sideload: Download von der Website, Installation über Einstellungen → Plugins).
* Website, Statistik-Skript, Workflows und Bewertungsformular kommen aus store-site/site/.
* Bewertungen und Downloads schreibt der tägliche Workflow nach stats.json (scripts/stats.py).
"""
import datetime, hashlib, io, json, shutil, subprocess, sys, tempfile, zipfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import taxonomy  # noqa: E402
sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "scripts"))
import pluginkit  # noqa: E402

REPO = Path(__file__).resolve().parent.parent
SITE = Path(__file__).resolve().parent / "site"
STORE_REPO = "scto/codeforge-store"
BASE = "https://scto.github.io/codeforge-store"
RELEASE = f"https://github.com/{STORE_REPO}/releases/download/packages"
HOME = "https://github.com/scto/CodeForgeMobile"
GENERATORS = ["plugins/themes", "plugins/styles", "plugins/terminal", "plugins/textmate", "plugins/tools", "plugins/icons", "plugins/content", "plugins/project-templates"]
CATEGORY_ORDER = ["theme", "icons", "language", "grammar", "snippets", "lsp", "template", "formatter", "bundle", "tool", "plugin"]


def category(manifest):
    pid, c = manifest["id"], manifest.get("contributes", {})
    if manifest.get("entryPointClass"):
        return "plugin"
    if pid.endswith(".bundle"):
        return "bundle"
    if pid.endswith("-suite"):
        return "tool"  # Sprach-Suite: eigener Unterbereich unter „Werkzeuge“ (siehe taxonomy.derive)
    if "tools" in c or "features" in c:
        return "tool"
    if "lspServers" in c:
        return "lsp"
    if "projectTemplates" in c:
        return "template"
    if "formatters" in c:
        return "formatter"
    if "colorThemes" in c or "terminalThemes" in c:
        return "theme"
    if "iconThemes" in c:
        return "icons"
    if "languagePacks" in c:
        return "language"
    if "grammars" in c:
        return "grammar"
    if "snippets" in c:
        return "snippets"
    raise SystemExit(f"Keine Kategorie für {pid}")


def asset_name(pid, version):
    return f"{pid}-{version}.zip"


def collect(tmp):
    """Alle Pakete: (Manifest, Datei) aus den Generatoren und den gebauten Code-Plugins."""
    found = []
    for g in GENERATORS:
        out = Path(tmp) / g
        run = subprocess.run([sys.executable, str(REPO / g / "generate.py"), str(out)], capture_output=True, text=True)
        if run.returncode != 0:
            detail = (run.stderr or run.stdout).strip().splitlines()[-15:]
            raise SystemExit(f"{g}/generate.py fehlgeschlagen (Exit {run.returncode}):\n" + "\n".join(detail))
        found += [z for z in sorted(out.glob("*.zip")) if not z.name.startswith("codeforge-")]
    # Sprach-Suiten: vorgebaut mit plugins/tools/suites/build_suites.py (braucht NDK, Cargo und Netz – daher nicht hier)
    zips = REPO / "plugins/tools" / "suites" / "build" / "zips"
    # Dazu Plugins mit eingebautem Programm (build_spell.py: typos, Harper; build_bintools.py: actionlint).
    suites = sorted(zips.glob("*-suite.zip")) + sorted(zips.glob("*.lsp.zip")) + sorted(zips.glob("*.tool.zip"))
    if not suites:
        print("Hinweis: keine Sprach-Suiten gefunden (vorher python3 plugins/tools/suites/build_suites.py) – sie fehlen im Katalog.")
    found += suites
    code = sorted((REPO / "plugins/code" / "out").glob("*/*.zip"))
    if not code:
        print("Hinweis: keine Code-Plugins gefunden (vorher ./gradlew :plugins:code:packageAll) – sie fehlen im Katalog.")
    found += code
    result = []
    for z in found:
        with zipfile.ZipFile(z) as zf:
            result.append((json.loads(zf.read("plugin.json")), z))
    return result


README_MAX_CHARS = 64 * 1024


def readme_for(data):
    """Langbeschreibung je Sprache aus dem Paket: README.<lang>.md, sonst README.md; leer, wenn keine vorliegt."""
    out = {}
    with zipfile.ZipFile(io.BytesIO(data)) as zf:
        names = set(zf.namelist())
        for lang in ("de", "en"):
            name = f"README.{lang}.md" if f"README.{lang}.md" in names else "README.md"
            if name in names:
                out[lang] = zf.read(name).decode("utf-8", "replace")[:README_MAX_CHARS]
    return out


LICENSE_NAMES = ["LICENSE", "LICENSE.md", "LICENSE.txt", "COPYING", "licenses/NOTICE.md"]
CHANGELOG_NAMES = ["CHANGELOG.md", "CHANGELOG.txt", "CHANGELOG"]
ICON_TYPES = {"png": "png", "webp": "webp", "jpg": "jpg", "jpeg": "jpg", "svg": "svg"}
FIRST_PARTY_LICENSE = "GPL-3.0"
# Symbole je oberster Kategorie (24×24, weiße Linien) – dieselben Plugin-Arten wie in der App.
GLYPHS = {
    "theme": '<path d="M12 3a9 9 0 1 0 0 18c1.5 0 2-1 2-2s-1-1.5-1-2.5 1-1.5 2.5-1.5H18a3 3 0 0 0 3-3c0-5-4-9-9-9z"/>'
             '<circle cx="7.5" cy="11" r="1.2" fill="#fff"/><circle cx="10" cy="7" r="1.2" fill="#fff"/>'
             '<circle cx="14.5" cy="7" r="1.2" fill="#fff"/><circle cx="17" cy="10.5" r="1.2" fill="#fff"/>',
    "icons": '<rect x="4" y="4" width="7" height="7" rx="2"/><rect x="13" y="4" width="7" height="7" rx="2"/>'
             '<rect x="4" y="13" width="7" height="7" rx="2"/><rect x="13" y="13" width="7" height="7" rx="2"/>',
    "language": '<circle cx="12" cy="12" r="9"/><path d="M3 12h18M12 3c3.5 3.5 3.5 14.5 0 18M12 3c-3.5 3.5-3.5 14.5 0 18"/>',
    "grammar": '<path d="M9 4c-2 0-3 1-3 3v2c0 1.5-1 2.5-2.5 3 1.5.5 2.5 1.5 2.5 3v2c0 2 1 3 3 3'
               'M15 4c2 0 3 1 3 3v2c0 1.5 1 2.5 2.5 3-1.5.5-2.5 1.5-2.5 3v2c0 2-1 3-3 3"/>',
    "snippets": '<path d="M4 7h16M4 12h10M4 17h13"/>',
    "lsp": '<path d="M8 7l-5 5 5 5M16 7l5 5-5 5M13.5 5l-3 14"/>',
    "template": '<rect x="4" y="4" width="16" height="16" rx="2"/><path d="M4 10h16M10 10v10"/>',
    "formatter": '<path d="M4 6h16M4 10h10M4 14h16M4 18h10"/>',
    "bundle": '<path d="M12 3l8 4.5v9L12 21l-8-4.5v-9zM4 7.5l8 4.5 8-4.5M12 12v9"/>',
    "tool": '<path d="M14.5 5.5a4 4 0 0 0-5 5L4 16l4 4 5.5-5.5a4 4 0 0 0 5-5l-2.5 2.5-2.5-.5-.5-2.5z"/>',
    "plugin": '<path d="M5 5h5a2 2 0 1 1 4 0h5v5a2 2 0 1 1 0 4v5h-5a2 2 0 1 0-4 0H5v-5a2 2 0 1 0 0-4z"/>',
}


def hue(pid):
    """Farbton aus der Plugin-ID – dieselbe Formel wie die App (pluginHue) und der Web-Store."""
    h = 0
    for ch in pid:
        h = (h * 31 + ord(ch)) % 360
    return h


def icon_svg(pid, cat):
    """Icon als SVG: Farbverlauf aus der ID, darauf das Symbol der Plugin-Art (wie in der App)."""
    h = hue(pid)
    glyph = GLYPHS.get(cat, GLYPHS["plugin"])
    return (
        '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 48 48">'
        f'<defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1">'
        f'<stop offset="0" stop-color="hsl({h},58%,52%)"/><stop offset="1" stop-color="hsl({(h + 40) % 360},58%,38%)"/>'
        '</linearGradient></defs><rect width="48" height="48" rx="12" fill="url(#g)"/>'
        '<g transform="translate(10.5 10.5) scale(1.125)" fill="none" stroke="#fff" stroke-width="1.8" '
        f'stroke-linecap="round" stroke-linejoin="round">{glyph}</g></svg>\n'
    )


def package_meta(data, m):
    """Dateien und Angaben aus dem Paket: Build-Datum, Änderungsprotokoll, Lizenztext, eigenes Icon."""
    out = {"builtAt": "", "changelog": None, "license": None, "icon": None}
    with zipfile.ZipFile(io.BytesIO(data)) as zf:
        names = set(zf.namelist())
        if "build-info.json" in names:
            try:
                built = str(json.loads(zf.read("build-info.json")).get("builtAt") or "")[:10]
                if len(built) == 10 and built[4] == "-" and built[7] == "-":
                    out["builtAt"] = built
            except ValueError:
                pass
        for key, candidates in (("changelog", CHANGELOG_NAMES), ("license", LICENSE_NAMES)):
            name = next((n for n in candidates if n in names), None)
            if name:
                out[key] = zf.read(name).decode("utf-8", "replace")[:README_MAX_CHARS]
        icon = str(m.get("icon") or "")
        ext = icon.rsplit(".", 1)[-1].lower() if "." in icon else ""
        if icon in names and ext in ICON_TYPES and ".." not in icon.split("/") and zf.getinfo(icon).file_size <= 512 * 1024:
            out["icon"] = (ICON_TYPES[ext], zf.read(icon))
    return out


def web_url(u):
    u = str(u or "")
    return u if u.startswith("https://") and " " not in u else ""


def write_assets(store, item, meta):
    """Icon, Änderungsprotokoll und Lizenztext ins Store-Repo schreiben und als Adressen eintragen."""
    pid = item["id"]
    icons = store / "icons"
    icons.mkdir(parents=True, exist_ok=True)
    for f in icons.glob(pid + ".*"):
        f.unlink()
    if meta["icon"]:
        ext, raw = meta["icon"]
        (icons / f"{pid}.{ext}").write_bytes(raw)
    else:
        ext = "svg"
        (icons / f"{pid}.svg").write_text(icon_svg(pid, item["category"]), encoding="utf-8")
    item["icon"] = f"{BASE}/icons/{pid}.{ext}"
    docs = store / "docs" / pid
    shutil.rmtree(docs, ignore_errors=True)
    if meta["changelog"]:
        docs.mkdir(parents=True, exist_ok=True)
        (docs / "CHANGELOG.md").write_text(meta["changelog"], encoding="utf-8")
        item["changelogUrl"] = f"{BASE}/docs/{pid}/CHANGELOG.md"
    if meta["license"]:
        docs.mkdir(parents=True, exist_ok=True)
        (docs / "LICENSE.txt").write_text(meta["license"], encoding="utf-8")
        item["licenseUrl"] = f"{BASE}/docs/{pid}/LICENSE.txt"
    elif item.get("repository", "").startswith("https://github.com/"):
        item["licenseUrl"] = item["repository"].rstrip("/") + "/blob/HEAD/LICENSE"


def git_history(store):
    """Versionsverlauf je Paket aus der Git-Historie von store.json im Store-Repo (älteste zuerst): {id: [{version, date}]}.
    Wird nur gebraucht, solange der Katalog noch keinen Verlauf (`versions`) führt."""
    try:
        log = subprocess.run(["git", "log", "--reverse", "--format=%H %cs", "--", "store.json"], cwd=store,
                             capture_output=True, text=True, check=True).stdout.split("\n")
    except (OSError, subprocess.CalledProcessError):
        return {}
    out = {}
    for line in filter(None, log):
        sha, date = line.split(" ", 1)
        try:
            data = json.loads(subprocess.run(["git", "show", f"{sha}:store.json"], cwd=store, capture_output=True,
                                             text=True, check=True).stdout)
        except (OSError, subprocess.CalledProcessError, ValueError):
            continue
        for it in data.get("items", []):
            seen = out.setdefault(it["id"], [])
            if it.get("version") and (not seen or seen[-1]["version"] != it["version"]):
                seen.append({"version": it["version"], "date": it.get("updated") or date})
    return out


def history(prev, version, today):
    """Versionsverlauf (neueste zuerst): bisheriger Verlauf, ergänzt um die aktuelle Version."""
    versions = list(prev.get("versions") or [])
    if not versions and prev.get("version"):
        versions = [{"version": prev["version"], "date": prev.get("updated") or prev.get("published") or today}]
    if not versions or versions[0]["version"] != version:
        versions.insert(0, {"version": version, "date": today})
    return versions[:50]


def item_for(m, data, cat, old, today):
    pid, version = m["id"], m["version"]
    cats, tags = taxonomy.derive(m, cat)
    prev = old.get(pid, {})
    published = prev.get("published") or today
    updated = prev.get("updated") or today
    if prev and prev.get("version") != version:
        updated = today
    desc = m.get("description", "")
    extra = {}
    choices = m.get("contributes", {}).get("extensionPackChoices") or []
    if choices:
        extra["packChoices"] = [{
            "id": c["id"], "label": {"de": c.get("label", c["id"]), "en": c.get("l10n", {}).get("en") or c.get("label", c["id"])},
            "options": c["options"], "default": c.get("default"), "optional": bool(c.get("optional")),
        } for c in choices]
    readme = readme_for(data)
    if readme:
        extra["readme"] = readme
    first_party = m.get("publisher", "codeforge") == "codeforge"
    repository = web_url(m.get("repository")) or (HOME if first_party else "")
    website = web_url(m.get("homepage"))
    if website.rstrip("/") == repository.rstrip("/"):
        website = ""
    if repository:
        extra["repository"] = repository
    if website:
        extra["website"] = website
    license_id = str(m.get("license") or "").strip()[:64] or (FIRST_PARTY_LICENSE if first_party else "")
    if license_id:
        extra["license"] = license_id
    extra["versions"] = history(prev, version, today)
    return {
        "id": pid, "category": cat, "categories": cats, "tags": tags,
        "kind": ("sandbox" if m.get("sandbox") else "code") if cat == "plugin" else "declarative",
        "name": {"de": m["name"], "en": m["name"]},
        "summary": {"de": desc, "en": desc},
        "version": version, "author": m.get("publisher", "codeforge"),
        "apiVersion": m.get("apiVersion", 1), "permissions": m.get("permissions", []),
        "homepage": website or repository or HOME, "downloadUrl": f"{RELEASE}/{asset_name(pid, version)}", "mirrorUrl": f"{BASE}/packages/{pid}.zip",
        "sha256": hashlib.sha256(data).hexdigest(), "size": len(data),
        "published": published, "updated": updated, **extra,
    }


def main(store):
    store = Path(store)
    pk = store / "packages"
    pk.mkdir(parents=True, exist_ok=True)
    cat_file = store / "store.json"
    catalog = json.loads(cat_file.read_text(encoding="utf-8")) if cat_file.is_file() else {"schema": 1, "categories": [], "items": []}
    old = {i["id"]: i for i in catalog.get("items", [])}
    if any("versions" not in i for i in old.values()):
        seeded = git_history(store)
        for pid, prev in old.items():
            if "versions" not in prev and seeded.get(pid):
                prev["versions"] = list(reversed(seeded[pid]))
    today = datetime.date.today().isoformat()
    for f in pk.glob("*.zip"):
        f.unlink()
    # Icons und Dokumente entstehen bei jedem Lauf neu (entfernte Plugins verschwinden mit).
    for d in ("icons", "docs"):
        shutil.rmtree(store / d, ignore_errors=True)
    items, seen = [], set()
    with tempfile.TemporaryDirectory() as tmp:
        for m, z in collect(tmp):
            if m["id"] in seen:
                raise SystemExit(f"Doppelte Plugin-ID: {m['id']}")
            seen.add(m["id"])
            data = z.read_bytes()
            (pk / f"{m['id']}.zip").write_bytes(data)
            item = item_for(m, data, category(m), old, today)
            meta = package_meta(data, m)
            if meta["builtAt"]:
                item["builtAt"] = meta["builtAt"]
            write_assets(store, item, meta)
            items.append(item)
    # Sammel-Bundle „Alle Themes“ (erst hier bekannt)
    theme_ids = sorted(i["id"] for i in items if i["category"] == "theme")
    bid = "com.codeforge.plugin.all-themes.bundle"
    bm = {"id": bid, "name": "Alle Themes (Bundle)", "version": "1.0.0", "apiVersion": 2, "publisher": "codeforge",
          "description": f"Alle Farbschemata von CodeForge als Bundle ({len(theme_ids)} Pakete).", "permissions": [],
          "contributes": {"extensionPack": theme_ids}}
    bzip = pk / f"{bid}.zip"
    pluginkit.pack_manifest_only(bm, bzip, "store-site/publish.py", source=Path(__file__).resolve().parent)
    seen.add(bid)
    bitem = item_for(bm, bzip.read_bytes(), "bundle", old, today)
    bmeta = package_meta(bzip.read_bytes(), bm)
    if bmeta["builtAt"]:
        bitem["builtAt"] = bmeta["builtAt"]
    write_assets(store, bitem, bmeta)
    items.append(bitem)
    # Bundles: Mitglieder müssen im Katalog stehen
    for it in items:
        if it["category"] == "bundle":
            m = json.loads(zipfile.ZipFile(pk / f"{it['id']}.zip").read("plugin.json"))
            missing = [x for x in m["contributes"]["extensionPack"] if x not in seen]
            if missing:
                raise SystemExit(f"{it['id']}: Mitglieder fehlen im Katalog: {missing}")
    order = {c: i for i, c in enumerate(CATEGORY_ORDER)}
    items.sort(key=lambda i: (order[i["category"]], i["id"]))

    ids = [c["id"] for c in catalog.get("categories", [])]
    defaults = [("tool", "Code-Tools", "Code tools"), ("template", "Projektvorlagen", "Project templates"),
                ("plugin", "Plugins (Sideload)", "Plugins (sideload)")]
    for cid, de, en in defaults:
        if cid not in ids:
            catalog.setdefault("categories", []).append({"id": cid, "title": {"de": de, "en": en}})
    catalog["schema"] = 1
    catalog["tree"] = taxonomy.tree(p for i in items for p in i["categories"])
    # Oberste Kategorien tragen Kurz-/Langtext je Sprache und Vorschlags-Tags (App und Web zeigen sie als Info-Block).
    for node in catalog["tree"]:
        if "/" not in node["id"]:
            info = taxonomy.description(node["id"])
            if info:
                node["description"] = {k: v for k, v in info.items() if k != "tags"}
                node["tags"] = info["tags"]
    catalog["statsUrl"] = f"{BASE}/stats.json"
    catalog["ratingUrl"] = f"https://github.com/{STORE_REPO}/issues/new?template=rating.yml"
    catalog["items"] = items
    catalog["updated"] = today
    cat_file.write_text(json.dumps(catalog, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    # Website, Skripte, Workflows, Bewertungsformular
    for src in SITE.rglob("*"):
        if src.is_file() and "__pycache__" not in src.parts:
            dst = store / src.relative_to(SITE)
            dst.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(src, dst)
    if not (store / "stats.json").is_file():
        (store / "stats.json").write_text(json.dumps({"schema": 1, "updated": None, "items": {}}, indent=2) + "\n", encoding="utf-8")

    missing = [i["id"] for i in items if not i.get("readme")]
    if missing:
        print(f"Hinweis: {len(missing)} Pakete ohne README.md (Langbeschreibung), z. B. {', '.join(missing[:3])}.")
    counts = {}
    for i in items:
        counts[i["category"]] = counts.get(i["category"], 0) + 1
    print(f"{len(items)} Pakete, {len(catalog['tree'])} Kategorien: {counts}")


if __name__ == "__main__":
    main(sys.argv[1])
