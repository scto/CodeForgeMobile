// Plugin: ARB-Editor – Dateien finden, Tabelle bilden, prüfen und ändern (reine Logik – ArbTest).
package com.codeforge.plugin.arbeditor

import java.io.File

/** Eine ARB-Datei: Sprache, Pfad, Inhalt in Originalreihenfolge. */
data class ArbFile(val locale: String, val path: String, val entries: LinkedHashMap<String, Any?>)

/** Zeile der Tabelle: Schlüssel und Werte je Sprache (`null` = fehlt). */
data class ArbRow(val key: String, val values: Map<String, String?>, val description: String?)

object Arb {
    // Platzhalter: `{name}` oder `{name, …}`; Zweige wie `=0{…}` oder `other{…}` (Wort direkt vor `{`) zählen nicht.
    private val PLACEHOLDER = Regex("""(?<![\w=])\{(\w+)[},]""")
    private val LOCALE_FROM_NAME = Regex("""_([a-z]{2,3}(?:_[A-Za-z]{2,4})*)\.arb$""")

    /** Ordner und Vorlagendatei aus `l10n.yaml` (Standard `lib/l10n`, `app_en.arb`). */
    fun config(root: File): Pair<File, String> {
        val yaml = File(root, "l10n.yaml").takeIf { it.isFile }?.readLines().orEmpty()
        fun v(key: String) = yaml.firstOrNull { it.trim().startsWith("$key:") }?.substringAfter(':')?.trim()?.trim('"', '\'')
        return File(root, v("arb-dir") ?: "lib/l10n") to (v("template-arb-file") ?: "app_en.arb")
    }

    /** Liest alle `.arb` in [dir]; die Vorlage kommt zuerst. */
    fun load(dir: File, template: String): List<ArbFile> =
        dir.listFiles { f -> f.isFile && f.name.endsWith(".arb") }.orEmpty()
            .mapNotNull { f ->
                @Suppress("UNCHECKED_CAST")
                val map = runCatching { Json.parse(f.readText()) as? LinkedHashMap<String, Any?> }.getOrNull() ?: return@mapNotNull null
                ArbFile(localeOf(f.name, map), f.path, map)
            }
            .sortedWith(compareBy({ File(it.path).name != template }, { it.locale }))

    /** Sprache aus `@@locale` oder dem Dateinamen (`app_de_CH.arb` → `de_CH`). */
    fun localeOf(name: String, map: Map<String, Any?>): String =
        (map["@@locale"] as? String) ?: LOCALE_FROM_NAME.find(name)?.groupValues?.get(1) ?: name.removeSuffix(".arb")

    /** Tabelle: Schlüssel der Vorlage zuerst, dann übrige; Metadaten (`@…`) ausgenommen. */
    fun rows(files: List<ArbFile>): List<ArbRow> {
        val keys = LinkedHashSet<String>()
        files.forEach { f -> f.entries.keys.filterNot { it.startsWith("@") }.forEach(keys::add) }
        val template = files.firstOrNull()
        return keys.map { k ->
            val meta = template?.entries?.get("@$k") as? Map<*, *>
            ArbRow(k, files.associate { it.locale to (it.entries[k] as? String) }, meta?.get("description") as? String)
        }
    }

    /** Probleme einer Zeile je Sprache: fehlt, leer, Platzhalter weichen von der Vorlage ab. */
    fun problems(row: ArbRow, templateLocale: String): Map<String, String> {
        val expected = row.values[templateLocale]?.let(::placeholders).orEmpty()
        return row.values.mapNotNull { (locale, v) ->
            when {
                v == null -> locale to "fehlt"
                v.isBlank() -> locale to "leer"
                locale != templateLocale && placeholders(v) != expected -> locale to "Platzhalter ${expected.joinToString()} erwartet"
                else -> null
            }
        }.toMap()
    }

    /** Platzhalter `{name}` (auch `{count, plural, …}`). */
    fun placeholders(text: String): Set<String> = PLACEHOLDER.findAll(text).map { it.groupValues[1] }.toSet()

    /** Setzt den Wert; neue Schlüssel kommen ans Ende (in der Vorlage mit leerem `@key`). */
    fun set(file: ArbFile, key: String, value: String, isTemplate: Boolean): ArbFile {
        val m = LinkedHashMap(file.entries)
        m[key] = value
        if (isTemplate && "@$key" !in m) m["@$key"] = LinkedHashMap<String, Any?>()
        return file.copy(entries = m)
    }

    /** Benennt einen Schlüssel um (samt `@key`), Reihenfolge bleibt. */
    fun rename(file: ArbFile, from: String, to: String): ArbFile {
        val m = LinkedHashMap<String, Any?>()
        file.entries.forEach { (k, v) ->
            m[when (k) {
                from -> to
                "@$from" -> "@$to"
                else -> k
            }] = v
        }
        return file.copy(entries = m)
    }

    /** Gültiger Schlüssel (Dart-Bezeichner, kleiner Anfang). */
    fun validKey(key: String): Boolean = Regex("^[a-z][A-Za-z0-9_]*$").matches(key)
}
