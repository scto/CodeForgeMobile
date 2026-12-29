"""Kategorienbaum und Schlagwörter des Stores (wie die Kategorien und Tags im VS-Code-Marketplace, aber verschachtelt).

Der Baum ist flach gespeichert: jede Kategorie ist ein Pfad (`languages/jvm/kotlin`), die Eltern ergeben sich aus dem
Pfad. Ein Paket kann in mehreren Kategorien stehen. Pakete können eigene Kategorien und Tags im Manifest angeben
(`categories`, `tags`, ab API 4); sonst leitet der Store sie aus den Beiträgen ab.
"""

TITLES = {
    "themes": ("Themes", "Themes"),
    "themes/dark": ("Dunkel", "Dark"),
    "themes/light": ("Hell", "Light"),
    "themes/terminal": ("Terminal", "Terminal"),
    "icons": ("Icon-Pakete", "Icon packs"),
    "languages": ("Sprachen", "Languages"),
    "languages/jvm": ("JVM", "JVM"),
    "languages/jvm/kotlin": ("Kotlin", "Kotlin"),
    "languages/jvm/java": ("Java", "Java"),
    "languages/jvm/groovy": ("Groovy", "Groovy"),
    "languages/web": ("Web", "Web"),
    "languages/web/javascript": ("JavaScript", "JavaScript"),
    "languages/web/typescript": ("TypeScript", "TypeScript"),
    "languages/web/html": ("HTML", "HTML"),
    "languages/web/css": ("CSS", "CSS"),
    "languages/systems": ("Systemnah", "Systems"),
    "languages/systems/c-cpp": ("C/C++", "C/C++"),
    "languages/systems/rust": ("Rust", "Rust"),
    "languages/systems/zig": ("Zig", "Zig"),
    "languages/systems/cmake": ("CMake", "CMake"),
    "languages/python": ("Python", "Python"),
    "languages/go": ("Go", "Go"),
    "languages/dart": ("Dart/Flutter", "Dart/Flutter"),
    "languages/shell": ("Shell", "Shell"),
    "languages/data": ("Daten und Konfiguration", "Data and config"),
    "languages/data/json": ("JSON", "JSON"),
    "languages/data/yaml": ("YAML", "YAML"),
    "languages/data/toml": ("TOML", "TOML"),
    "languages/data/xml": ("XML", "XML"),
    "languages/data/sql": ("SQL", "SQL"),
    "languages/markup": ("Auszeichnung", "Markup"),
    "languages/markup/markdown": ("Markdown", "Markdown"),
    "languages/other": ("Weitere", "Other"),
    "language-servers": ("Sprachserver", "Language servers"),
    "formatters": ("Formatierer", "Formatters"),
    "snippets": ("Snippets", "Snippets"),
    "grammars": ("Grammatiken", "Grammars"),
    "localization": ("App-Sprachen", "App languages"),
    "templates": ("Projektvorlagen", "Project templates"),
    "templates/android": ("Android", "Android"),
    "templates/jvm": ("JVM", "JVM"),
    "templates/flutter": ("Flutter", "Flutter"),
    "tools": ("Werkzeuge", "Tools"),
    "tools/project": ("Projekt", "Project"),
    "tools/language-suites": ("Sprach-Suiten", "Language suites"),
    "tools/android": ("Android-Ressourcen", "Android resources"),
    "tools/refactoring": ("Umbau", "Refactoring"),
    "tools/import": ("Import", "Import"),
    "tools/database": ("Datenbanken", "Databases"),
    "tools/http": ("HTTP/APIs", "HTTP/APIs"),
    "tools/text": ("Text", "Text"),
    "tools/debug": ("Debugger", "Debugger"),
    "tools/productivity": ("Produktivität", "Productivity"),
    "tools/toolchains": ("Toolchains (Flutter, Rust)", "Toolchains (Flutter, Rust)"),
    "tools/previews": ("Vorschauen", "Previews"),
    "tools/previews/markdown": ("Markdown", "Markdown"),
    "tools/previews/data": ("Daten", "Data"),
    "tools/build": ("Build", "Build"),
    "tools/build/gradle": ("Gradle", "Gradle"),
    "tools/build/tasks": ("Aufgaben", "Tasks"),
    "tools/testing": ("Tests", "Testing"),
    "tools/testing/python": ("Python", "Python"),
    "tools/samples": ("Beispiele (Plugin-API)", "Samples (plugin API)"),
    "samples": ("Beispiele", "Samples"),
    "samples/api": ("Plugin-API", "Plugin API"),
    "previews": ("Vorschauen", "Previews"),
    "previews/markdown": ("Markdown", "Markdown"),
    "previews/data": ("Daten", "Data"),
    "build": ("Build", "Build"),
    "build/gradle": ("Gradle", "Gradle"),
    "build/tasks": ("Aufgaben", "Tasks"),
    "testing": ("Tests", "Testing"),
    "testing/python": ("Python", "Python"),
    "bundles": ("Bundles", "Bundles"),
    "bundles/language-packs": ("Programmiersprachen", "Programming languages"),
    "bundles/collections": ("Sammlungen", "Collections"),
}

LANG_PATH = {
    "kotlin": "languages/jvm/kotlin", "java": "languages/jvm/java", "groovy": "languages/jvm/groovy",
    "javascript": "languages/web/javascript", "javascriptreact": "languages/web/javascript",
    "typescript": "languages/web/typescript", "typescriptreact": "languages/web/typescript",
    "html": "languages/web/html", "css": "languages/web/css", "scss": "languages/web/css", "less": "languages/web/css",
    "c": "languages/systems/c-cpp", "cpp": "languages/systems/c-cpp", "objective-c": "languages/systems/c-cpp",
    "rust": "languages/systems/rust", "zig": "languages/systems/zig", "cmake": "languages/systems/cmake",
    "python": "languages/python", "go": "languages/go", "dart": "languages/dart",
    "shellscript": "languages/shell", "bash": "languages/shell", "sh": "languages/shell", "dockerfile": "languages/shell",
    "makefile": "languages/shell",
    "json": "languages/data/json", "jsonc": "languages/data/json", "yaml": "languages/data/yaml", "toml": "languages/data/toml",
    "xml": "languages/data/xml", "sql": "languages/data/sql",
    "markdown": "languages/markup/markdown",
}

# Dateiendung → Sprach-ID (für Formatierer, die nur Endungen nennen).
EXT_LANG = {
    "kt": "kotlin", "kts": "kotlin", "java": "java", "js": "javascript", "mjs": "javascript", "jsx": "javascript",
    "ts": "typescript", "tsx": "typescript", "html": "html", "css": "css", "scss": "css", "py": "python", "go": "go",
    "rs": "rust", "sh": "shellscript", "bash": "shellscript", "json": "json", "yaml": "yaml", "yml": "yaml",
    "toml": "toml", "md": "markdown", "c": "c", "cpp": "cpp", "h": "c", "dart": "dart", "xml": "xml",
}


def lang_path(lang_id):
    lid = (lang_id or "").lower()
    return LANG_PATH.get(lid, f"languages/other/{lid}" if lid else None)


def title(path):
    if path in TITLES:
        return TITLES[path]
    last = path.rsplit("/", 1)[-1]
    nice = last.replace("-", " ").title()
    return nice, nice


def derive(manifest, category):
    """(Kategoriepfade, Tags) für ein Paket; Manifest-Angaben haben Vorrang und werden ergänzt."""
    c = manifest.get("contributes", {}) or {}
    pid = manifest["id"]
    cats, tags = [], []

    def add_lang(lid):
        # Sprachen sind Schlagwörter, keine Kategorie: jedes Paket steht genau in einem Bereich (keine Doppelungen
        # zwischen „Sprachen“ und Grammatiken/Snippets/Sprachservern).
        if lid:
            tags.append(lid.lower())

    if category == "theme":
        cats.append("themes")
        for t in c.get("colorThemes", []):
            cats.append("themes/dark" if t.get("uiTheme") == "dark" else "themes/light")
            tags.append(t.get("uiTheme", "dark"))
        if c.get("terminalThemes"):
            cats.append("themes/terminal")
            tags += ["terminal"] + [t.get("uiTheme", "dark") for t in c["terminalThemes"]]
        tags.append("theme")
    elif category == "icons":
        cats.append("icons"); tags += ["icons", "file-icons"]
    elif category == "language":
        cats.append("localization")
        for lp in c.get("languagePacks", []):
            tags += ["translation", lp.get("locale", "").lower()]
    elif category == "grammar":
        cats.append("grammars")
        for g in c.get("grammars", []):
            add_lang(g.get("languageId"))
        tags.append("syntax")
    elif category == "snippets":
        cats.append("snippets")
        for s in c.get("snippets", []):
            add_lang(s.get("languageId"))
        tags.append("snippets")
    elif category == "lsp":
        cats.append("language-servers")
        for srv in c.get("lspServers", []):
            for lid in srv.get("languages", []):
                add_lang(lid)
        tags.append("lsp")
    elif category == "formatter":
        cats.append("formatters")
        for f in c.get("formatters", []):
            for ext in f.get("extensions", []):
                lid = EXT_LANG.get(ext.lower())
                if lid:
                    add_lang(lid)
        tags.append("formatter")
    elif category == "template":
        for t in c.get("projectTemplates", []):
            if "dart" in t.get("languages", []):
                cats.append("templates/flutter")
                tags.append("flutter")
            else:
                cats.append("templates/jvm" if t.get("android") is False else "templates/android")
            tags += [x.lower() for x in t.get("languages", [])]
        tags += ["template", "compose"] if "compose" in pid else ["template"]
        cats.insert(0, "templates")
    elif category == "tool":
        cats.append("tools")
        name = pid.split(".")[3] if pid.count(".") >= 4 else pid
        if pid.endswith("-suite"):
            cats.append("tools/language-suites"); tags += ["suite", "lsp"]
            for srv in c.get("lspServers", []):
                for lid in srv.get("languages", []):
                    add_lang(lid)
        elif "features" in c and "debugger" in c["features"]:
            cats.append("tools/debug"); tags += ["debugger", "breakpoints", "jvm", "android"]
        elif name in ("vscode-import",):
            cats.append("tools/import"); tags += ["vscode", "import"]
        elif name in ("androidx-migrate", "catalog-migrate", "agp9-migrate", "cmp-migrate", "unused-resources", "format-all"):
            cats.append("tools/refactoring"); tags += ["android", "gradle"] if name != "format-all" else ["format"]
        elif name in ("flutter-sdk", "rust-toolchain"):
            cats.append("tools/toolchains"); tags += ["toolchain", name.split("-")[0]]
        else:
            cats.append("tools/project")
        tags.append("tool")
    elif category == "bundle":
        cats.append("bundles")
        cats.append("bundles/language-packs" if pid.endswith("-pack.bundle") else "bundles/collections")
        tags.append("bundle")
    elif category == "plugin":
        tags += ["code-plugin", "sandbox"] if manifest.get("sandbox") else ["code-plugin", "sideload"]

    # Eigene Kategorien aus dem Manifest: Sprachpfade werden Schlagwörter, kleine Bereiche wandern unter „Werkzeuge“,
    # und es bleibt nur der erste Hauptbereich (ein Paket = ein Bereich).
    for p in manifest.get("categories", []) or []:
        if p.startswith("languages/") or p == "languages":
            tags.append(p.rsplit("/", 1)[-1])
            continue
        top, _, rest = p.partition("/")
        if top in MERGED_INTO_TOOLS:
            p = f"tools/{MERGED_INTO_TOOLS[top]}" + (f"/{rest}" if rest and top != "samples" else "")
        if not cats:
            cats.append(p.split("/")[0])
        if p.split("/")[0] == cats[0].split("/")[0] and p not in cats:
            cats.append(p)
    if not cats:
        cats.append("tools")
    # Genau ein Hauptbereich und höchstens ein Unterbereich (keine Doppelungen in den Unter-Chips)
    top = cats[0].split("/")[0]
    subs = [c for c in cats if c != top and c.split("/")[0] == top]
    cats = [top] + subs[:1]
    tags += [t.lower() for t in manifest.get("tags", []) or []]
    # Eindeutig, Reihenfolge behalten
    seen, out_tags = set(), []
    for t in tags:
        t = t.strip()
        if t and t not in seen and len(out_tags) < 12:
            seen.add(t)
            out_tags.append(t)
    return list(dict.fromkeys(cats)), out_tags


# Kleine Bereiche der Code-Plugins → Unterbereiche von „Werkzeuge“
MERGED_INTO_TOOLS = {"previews": "previews", "build": "build", "testing": "testing", "samples": "samples"}


# Beschreibungen der obersten Kategorien für Store, App und Web (je Sprache kurz und ausführlich). Tags sind Vorschläge
# für Paket-Schlagwörter in dieser Kategorie; angezeigt werden die tatsächlich vorhandenen Tags der Pakete.
CATEGORY_INFO = {
    "themes": {
        "tags": ["theme", "dark", "light"],
        "de": ("Farbschemata für Editor, Oberfläche und Terminal.",
               "Komplette Farbschemata. Ein Theme-Paket enthält ein oder mehrere Schemata für die App-Oberfläche, den Editor "
               "und optional das Terminal. Es wirkt sofort nach der Installation und lässt sich unter Darstellung wählen."),
        "en": ("Colour schemes for the editor, interface and terminal.",
               "Complete colour schemes. A theme package contains one or more schemes for the app interface, the editor and "
               "optionally the terminal. It applies right after installation and can be chosen under Appearance."),
    },
    "icons": {
        "tags": ["icons", "file-icons"],
        "de": ("Symbole für Dateien und Ordner im Projektbaum.",
               "Icon-Pakete ersetzen die Symbole im Dateibaum. Sie ändern nur die Darstellung, keine Funktionen."),
        "en": ("Icons for files and folders in the project tree.",
               "Icon packs replace the symbols in the file tree. They only change the look, not the behaviour."),
    },
    "languages": {
        "tags": ["lsp", "syntax", "snippets", "formatter"],
        "de": ("Unterstützung für Programmiersprachen und Dateiformate.",
               "Sprachen werden über Sprachserver, Grammatiken, Snippets und Formatierer unterstützt. Die Unterkategorien "
               "gruppieren sie nach Sprachfamilie."),
        "en": ("Support for programming languages and file formats.",
               "Languages are supported through language servers, grammars, snippets and formatters. The subcategories group "
               "them by language family."),
    },
    "localization": {
        "tags": ["translation", "locale"],
        "de": ("Übersetzungen der App-Oberfläche.",
               "Sprachpakete übersetzen die Oberfläche von CodeForge Mobile in weitere Sprachen."),
        "en": ("Translations of the app interface.",
               "Language packs translate the CodeForge Mobile interface into more languages."),
    },
    "grammars": {
        "tags": ["syntax", "highlighting"],
        "de": ("Syntax-Hervorhebung für Sprachen.",
               "Grammatiken färben Schlüsselwörter, Zeichenketten und Kommentare im Editor ein."),
        "en": ("Syntax highlighting for languages.",
               "Grammars colour keywords, strings and comments in the editor."),
    },
    "snippets": {
        "tags": ["snippets"],
        "de": ("Vorlagen für häufig gebrauchten Code.",
               "Snippets fügen per Kürzel wiederkehrende Code-Abschnitte ein."),
        "en": ("Templates for frequently used code.",
               "Snippets insert recurring code blocks from a short trigger word."),
    },
    "language-servers": {
        "tags": ["lsp", "completion", "diagnostics"],
        "de": ("Sprachserver für Vervollständigung, Fehler und Navigation.",
               "Sprachserver liefern Code-Hilfe wie Vervollständigung, Diagnosen, Sprung zur Definition und Umbenennen. "
               "Sie werden bei Bedarf installiert."),
        "en": ("Language servers for completion, errors and navigation.",
               "Language servers provide code assistance such as completion, diagnostics, go to definition and rename. "
               "They are installed when needed."),
    },
    "formatters": {
        "tags": ["formatter", "format"],
        "de": ("Formatierer für einheitlichen Code-Stil.",
               "Formatierer ordnen Einrückung und Zeilenumbrüche nach festen Regeln. Sie laufen über den Befehl „Formatieren“."),
        "en": ("Formatters for a consistent code style.",
               "Formatters apply indentation and line breaks by fixed rules. They run through the Format command."),
    },
    "templates": {
        "tags": ["template", "project"],
        "de": ("Vorlagen für neue Projekte.",
               "Projektvorlagen legen eine lauffähige Grundstruktur für einen neuen Workspace an."),
        "en": ("Templates for new projects.",
               "Project templates create a runnable base structure for a new workspace."),
    },
    "tools": {
        "tags": ["tool", "build", "git"],
        "de": ("Werkzeuge, die die Arbeit im Projekt erweitern.",
               "Werkzeuge ergänzen Funktionen wie Build, Tests, Git, Vorschauen oder Datenbanken. Sie stehen in der Befehlspalette "
               "und in den Einstellungen des jeweiligen Werkzeugs."),
        "en": ("Tools that extend the work in a project.",
               "Tools add functions such as build, tests, Git, previews or databases. They appear in the command palette and in "
               "the settings of each tool."),
    },
    "previews": {
        "tags": ["preview", "markdown"],
        "de": ("Vorschauen für Dokumente und Daten.",
               "Vorschauen zeigen zum Beispiel Markdown oder Tabellen direkt neben dem Quelltext."),
        "en": ("Previews for documents and data.",
               "Previews show, for example, Markdown or tables next to the source text."),
    },
    "build": {
        "tags": ["build", "gradle"],
        "de": ("Build-Systeme und Aufgaben.",
               "Build-Werkzeuge wie Gradle führen Aufgaben im Projekt aus und melden Ergebnisse im Build-Panel."),
        "en": ("Build systems and tasks.",
               "Build tools such as Gradle run project tasks and report results in the build panel."),
    },
    "testing": {
        "tags": ["testing"],
        "de": ("Testwerkzeuge.",
               "Testwerkzeuge führen Tests aus und zeigen die Ergebnisse im Test-Panel."),
        "en": ("Testing tools.",
               "Testing tools run tests and show the results in the test panel."),
    },
    "samples": {
        "tags": ["sample", "api"],
        "de": ("Beispiele für die Plugin-API.",
               "Beispiele zeigen, wie ein Plugin Befehle, Ansichten oder Einstellungen einbindet. Sie sind zum Lernen gedacht."),
        "en": ("Examples for the plugin API.",
               "Examples show how a plugin adds commands, views or settings. They are meant for learning."),
    },
    "bundles": {
        "tags": ["bundle"],
        "de": ("Zusammenstellungen mehrerer Pakete.",
               "Ein Bundle installiert mehrere Pakete auf einmal. Die enthaltenen Pakete bleiben einzeln verwaltbar."),
        "en": ("Collections of several packages.",
               "A bundle installs several packages at once. The included packages remain individually manageable."),
    },
}


def description(path):
    """Kurz- und Langtext je Sprache sowie Tags einer obersten Kategorie; leer, wenn unbekannt."""
    info = CATEGORY_INFO.get(path)
    if not info:
        return None
    out = {lang: {"short": info[lang][0], "long": info[lang][1]} for lang in ("de", "en")}
    out["tags"] = list(info["tags"])
    return out


def tree(paths):
    """Alle Knoten (inkl. Eltern) als sortierte Liste [{id, title}] – flache Speicherung des Baums."""
    nodes = set()
    for p in paths:
        parts = p.split("/")
        for i in range(1, len(parts) + 1):
            nodes.add("/".join(parts[:i]))
    order = list(TITLES)
    def key(p):
        return (order.index(p) if p in order else len(order), p)
    return [{"id": p, "title": {"de": title(p)[0], "en": title(p)[1]}} for p in sorted(nodes, key=key)]
