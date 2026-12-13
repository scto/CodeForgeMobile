package com.codeforge.feature.assetstudio.logic

/** Liest und setzt `android:icon` / `android:roundIcon` im `<application>`-Tag einer `AndroidManifest.xml`. Reine Logik. */
object ManifestIconPatcher {

    /** Aktuelle Werte; `null`, wenn kein `<application>`-Tag vorhanden ist. */
    data class Current(val icon: String?, val roundIcon: String?)

    private val APPLICATION = Regex("""<application\b(?:[^>"']|"[^"]*"|'[^']*')*?/?>""", RegexOption.DOT_MATCHES_ALL)

    /** Liest die aktuellen Werte. */
    fun current(manifest: String): Current? {
        val tag = APPLICATION.find(manifest)?.value ?: return null
        return Current(attr(tag, "icon"), attr(tag, "roundIcon"))
    }

    /** Ob das Manifest bereits auf `@mipmap/[name]` und `@mipmap/[name]_round` zeigt. */
    fun isUpToDate(manifest: String, name: String): Boolean =
        current(manifest)?.let { it.icon == "@mipmap/$name" && it.roundIcon == "@mipmap/${name}_round" } ?: true

    /** Setzt beide Attribute auf das Symbol [name]; `null`, wenn kein `<application>`-Tag vorhanden ist. */
    fun patch(manifest: String, name: String): String? {
        val match = APPLICATION.find(manifest) ?: return null
        var tag = match.value
        tag = setAttr(tag, "icon", "@mipmap/$name")
        tag = setAttr(tag, "roundIcon", "@mipmap/${name}_round")
        return manifest.replaceRange(match.range, tag)
    }

    private fun attr(tag: String, name: String): String? =
        Regex("""android:$name\s*=\s*"([^"]*)"""").find(tag)?.groupValues?.get(1)

    private fun setAttr(tag: String, name: String, value: String): String {
        val existing = Regex("""android:$name\s*=\s*"[^"]*"""")
        if (existing.containsMatchIn(tag)) return tag.replace(existing, """android:$name="$value"""")
        // Einrückung der folgenden Attributzeile übernehmen, sonst in derselben Zeile einfügen.
        val indent = Regex("""<application\s*\n([ \t]+)""").find(tag)?.groupValues?.get(1)
        val attr = """android:$name="$value""""
        val insert = if (indent != null) "\n$indent$attr" else " $attr"
        return tag.replaceFirst("<application", "<application$insert")
    }
}
