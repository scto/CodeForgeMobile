package com.codeforge.core.domain.files

/** Freie Namen für eingefügte Dateien und Ordner (wie Dateimanager: „a (1).txt“, „a (2).txt“ …). */
object CopyNames {
    private const val MAX_TRIES = 10_000

    /**
     * Gibt [name] zurück, wenn [exists] für ihn `false` liefert, sonst den ersten freien Namen mit Zähler vor der
     * Endung. Versteckte Dateien ohne weitere Endung (`.gitignore`) behalten den Punkt am Anfang.
     */
    fun unique(name: String, exists: (String) -> Boolean): String {
        if (!exists(name)) return name
        val dot = name.lastIndexOf('.')
        val hasExtension = dot > 0
        val base = if (hasExtension) name.substring(0, dot) else name
        val ext = if (hasExtension) name.substring(dot) else ""
        return (1..MAX_TRIES).asSequence()
            .map { "$base ($it)$ext" }
            .firstOrNull { !exists(it) }
            ?: "$base (${System.nanoTime()})$ext"
    }

    /** `true`, wenn [targetDir] gleich [source] ist oder darin liegt (Ordner in sich selbst kopieren). */
    fun isInside(targetDir: String, source: String): Boolean {
        val t = targetDir.trimEnd('/')
        val s = source.trimEnd('/')
        return t == s || t.startsWith("$s/")
    }
}
