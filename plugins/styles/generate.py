#!/usr/bin/env python3
"""Erzeugt die Werkbank-Stil-Plugins (Plugin-Basis-Plan, Phase 3b): ein Paket stellt die ganze App auf einmal um
(Farbschema mit allen Flächen, TextMate-Farben des Editors, Editor-Einstellungen und Rail).

Aufruf: python3 plugins/styles/generate.py [ausgabeordner]   (Standard: plugins/styles/build)
Schreibt Quellordner nach plugins/styles/src/<id>/ und ZIPs nach <ausgabeordner>/<id>.zip.

Farben sind eigene Annäherungen an die bekannten Oberflächen (keine kopierten Theme-Dateien).
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "scripts"))
import pluginkit  # noqa: E402

ROOT = Path(__file__).resolve().parent
JETBRAINS_MONO = "fonts/jetbrainsmono_regular.ttf"


def surfaces(dark, canvas, panel, elevated, hover, text, text2, border, accent, on_accent, secondary, tertiary, error):
    """Material-3-Rollen so, dass die UI3-Flächen (canvas/panel/elevated/hover) genau die Werte treffen."""
    lowest, container = (canvas, panel) if dark else (panel, canvas)
    return {
        "primary": accent, "onPrimary": on_accent, "primaryContainer": elevated, "onPrimaryContainer": text,
        "inversePrimary": accent, "surfaceTint": accent,
        "secondary": secondary, "onSecondary": on_accent, "secondaryContainer": elevated, "onSecondaryContainer": text,
        "tertiary": tertiary, "onTertiary": on_accent, "tertiaryContainer": elevated, "onTertiaryContainer": text,
        "error": error, "onError": "#FFFFFF",
        "background": canvas, "onBackground": text, "surface": canvas, "onSurface": text,
        "surfaceVariant": elevated, "onSurfaceVariant": text2, "outline": text2, "outlineVariant": border,
        "surfaceBright": hover, "surfaceDim": canvas,
        "surfaceContainerLowest": lowest, "surfaceContainerLow": panel, "surfaceContainer": container,
        "surfaceContainerHigh": elevated, "surfaceContainerHighest": hover,
    }


def textmate(name, dark, editor, tokens):
    """VS-Code-kompatibles TextMate-Theme (Sora liest dasselbe Format)."""
    rules = [{"scope": scope, "settings": {"foreground": color, **({"fontStyle": style} if style else {})}}
             for scope, color, style in tokens]
    return {"name": name, "type": "dark" if dark else "light", "colors": editor, "tokenColors": rules}


def tokens(t):
    """Gemeinsame Zuordnung TextMate-Scope → Farbschlüssel."""
    return [
        (["comment", "punctuation.definition.comment"], t["comment"], "italic"),
        (["string", "string.quoted"], t["string"], ""),
        (["constant.character.escape"], t["escape"], ""),
        (["constant.numeric"], t["number"], ""),
        (["constant.language", "variable.language"], t["keyword"], ""),
        (["keyword", "storage", "storage.type", "storage.modifier"], t["keyword"], ""),
        (["keyword.control"], t["control"], ""),
        (["keyword.operator"], t["text"], ""),
        (["entity.name.function", "support.function", "meta.function-call"], t["function"], ""),
        (["entity.name.type", "entity.name.class", "support.class", "support.type"], t["type"], ""),
        (["meta.annotation", "storage.type.annotation", "punctuation.definition.annotation"], t["annotation"], ""),
        (["variable.other.constant", "constant.other", "variable.other.enummember"], t["constant"], ""),
        (["variable", "variable.parameter"], t["variable"], ""),
        (["entity.name.tag"], t["tag"], ""),
        (["entity.other.attribute-name"], t["attribute"], ""),
        (["support.type.property-name.json"], t["property"], ""),
        (["markup.heading"], t["keyword"], "bold"),
        (["invalid"], t["error"], ""),
    ]


def editor_colors(t, line, selection, line_no, guide):
    return {
        "editor.background": t["bg"], "editor.foreground": t["text"], "editorCursor.foreground": t["cursor"],
        "editor.lineHighlightBackground": line, "editor.selectionBackground": selection,
        "editorLineNumber.foreground": line_no, "editorLineNumber.activeForeground": t["text"],
        "editorIndentGuide.background": guide, "editorGutter.background": t["bg"],
    }


STYLES = [
    {
        "slug": "android-studio",
        "name": "Android Studio",
        "description": "Android Studio (neue Oberfläche) mit Darcula- bzw. IntelliJ-Light-Farben im Editor, JetBrains Mono 13 sp und der Projektansicht vorne.",
        "settings": {
            "editor.fontFamily": JETBRAINS_MONO, "editor.fontSize": "13", "editor.lineSpacingPercent": "120",
            "editor.tabSize": "4", "editor.lineNumbers": "true", "editor.indentGuides": "true",
            "editor.currentLineHighlight": "true", "editor.ligatures": "false", "editor.cursorAnimation": "false",
            "editor.stickyScroll": "true", "editor.minimap": "false", "editor.rainbowBrackets": "false",
            "editor.inlayHints": "true", "theme.density": "compact",
        },
        "rail": ["files", "modules", "git", "search", "layouts", "assets", "agent", "plugins"],
        "dark": {
            "ui": surfaces(True, "#1E1F22", "#2B2D30", "#393B40", "#43454A", "#DFE1E5", "#868A91", "#393B40",
                           "#3574F0", "#FFFFFF", "#548AF7", "#C77DBB", "#F75464"),
            "code": {"bg": "#1E1F22", "text": "#BCBEC4", "cursor": "#CED0D6", "comment": "#7A7E85", "string": "#6AAB73",
                     "escape": "#CF8E6D", "number": "#2AACB8", "keyword": "#CF8E6D", "control": "#CF8E6D",
                     "function": "#56A8F5", "type": "#BCBEC4", "annotation": "#B3AE60", "constant": "#C77DBB",
                     "variable": "#BCBEC4", "tag": "#D5B778", "attribute": "#BABABA", "property": "#C77DBB",
                     "error": "#F75464"},
            "editor": ("#26282E", "#214283", "#4B5059", "#313438"),
        },
        "light": {
            "ui": surfaces(False, "#FFFFFF", "#F7F8FA", "#EBECF0", "#DFE1E5", "#000000", "#6C707E", "#EBECF0",
                           "#3574F0", "#FFFFFF", "#315FBD", "#871094", "#DB3B4B"),
            "code": {"bg": "#FFFFFF", "text": "#080808", "cursor": "#000000", "comment": "#8C8C8C", "string": "#067D17",
                     "escape": "#0037A6", "number": "#1750EB", "keyword": "#0033B3", "control": "#0033B3",
                     "function": "#00627A", "type": "#000000", "annotation": "#9E880D", "constant": "#871094",
                     "variable": "#080808", "tag": "#0033B3", "attribute": "#174AD4", "property": "#871094",
                     "error": "#F50000"},
            "editor": ("#F5F8FE", "#A6D2FF", "#AEB3C2", "#EBECF0"),
        },
    },
    {
        "slug": "vscode",
        "name": "VS Code",
        "description": "VS Code (Dark Modern / Light Modern) mit Dark+- bzw. Light+-Farben im Editor, 14 sp, Minimap und Suche direkt nach den Dateien.",
        "settings": {
            "editor.fontFamily": "", "editor.fontSize": "14", "editor.lineSpacingPercent": "135",
            "editor.tabSize": "4", "editor.lineNumbers": "true", "editor.indentGuides": "true",
            "editor.currentLineHighlight": "true", "editor.ligatures": "false", "editor.cursorAnimation": "true",
            "editor.stickyScroll": "true", "editor.minimap": "true", "editor.rainbowBrackets": "true",
            "editor.inlayHints": "true", "theme.density": "compact",
        },
        "rail": ["files", "search", "git", "agent", "plugins"],
        "dark": {
            "ui": surfaces(True, "#181818", "#1F1F1F", "#2B2B2B", "#313131", "#CCCCCC", "#9D9D9D", "#2B2B2B",
                           "#0078D4", "#FFFFFF", "#4EC9B0", "#CE9178", "#F85149"),
            "code": {"bg": "#1F1F1F", "text": "#D4D4D4", "cursor": "#AEAFAD", "comment": "#6A9955", "string": "#CE9178",
                     "escape": "#D7BA7D", "number": "#B5CEA8", "keyword": "#569CD6", "control": "#C586C0",
                     "function": "#DCDCAA", "type": "#4EC9B0", "annotation": "#DCDCAA", "constant": "#4FC1FF",
                     "variable": "#9CDCFE", "tag": "#569CD6", "attribute": "#9CDCFE", "property": "#9CDCFE",
                     "error": "#F44747"},
            "editor": ("#282828", "#264F78", "#6E7681", "#404040"),
        },
        "light": {
            "ui": surfaces(False, "#FFFFFF", "#F8F8F8", "#E5E5E5", "#DADADA", "#3B3B3B", "#616161", "#E5E5E5",
                           "#005FB8", "#FFFFFF", "#267F99", "#A31515", "#CD3131"),
            "code": {"bg": "#FFFFFF", "text": "#3B3B3B", "cursor": "#000000", "comment": "#008000", "string": "#A31515",
                     "escape": "#EE0000", "number": "#098658", "keyword": "#0000FF", "control": "#AF00DB",
                     "function": "#795E26", "type": "#267F99", "annotation": "#795E26", "constant": "#0070C1",
                     "variable": "#001080", "tag": "#800000", "attribute": "#E50000", "property": "#0451A5",
                     "error": "#CD3131"},
            "editor": ("#F5F5F5", "#ADD6FF", "#6E7681", "#D3D3D3"),
        },
    },
]


def write_style(spec, out):
    slug, name = spec["slug"], spec["name"]
    plugin_id = f"com.codeforge.plugin.{slug}.style"
    folder = ROOT / "src" / plugin_id
    themes, styles = [], []
    for variant, dark in (("dark", True), ("light", False)):
        v = spec[variant]
        line, selection, line_no, guide = v["editor"]
        pluginkit.dump_json(folder / "syntax" / f"{variant}.json",
                            textmate(f"{name} {variant}", dark, editor_colors(v["code"], line, selection, line_no, guide), tokens(v["code"])))
        pluginkit.dump_json(folder / "themes" / f"{variant}.json", {"colors": v["ui"], "textmateTheme": f"syntax/{variant}.json"})
        label = f"{name} {'Dunkel' if dark else 'Hell'}"
        themes.append({"id": f"{slug}-{variant}", "label": label, "uiTheme": variant, "path": f"themes/{variant}.json"})
        styles.append({
            "id": f"{slug}-{variant}", "label": label, "description": spec["description"],
            "settings": {"theme.colorScheme": f"{slug}-{variant}", "theme.mode": variant, "theme.dynamicColor": "false", **spec["settings"]},
            "workbench": {"rail": spec["rail"]},
        })
    pluginkit.dump_json(folder / "plugin.json", {
        "id": plugin_id,
        "name": f"{name} (Werkbank-Stil)",
        "version": "1.0.0",
        "apiVersion": 8,
        "publisher": "codeforge",
        "description": f"Stellt CodeForgeMobile auf einen Schlag auf {name} um: Flächen, Editor-Farben, Schrift und Seitenleiste.",
        "license": "Apache-2.0",
        "permissions": [],
        "contributes": {"colorThemes": themes, "workbenchStyles": styles},
    })
    pluginkit.pack(folder, out / f"{plugin_id}.zip", "plugins/styles/generate.py")


def main(out):
    out.mkdir(parents=True, exist_ok=True)
    for spec in STYLES:
        write_style(spec, out)


if __name__ == "__main__":
    main(Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "build")
