// Plugin: ADB über WLAN – Logcat-Filter (App, Tag, Stufe, Suchtext) als gespeicherte Vorlagen (reine Logik – LogcatTest).
package com.codeforge.plugin.adbwireless

/** Ein gespeicherter Filter; leere Felder filtern nicht. */
data class LogcatFilter(
    val name: String,
    val packageName: String = "",
    val tag: String = "",
    val level: Char = 'V',
    val grep: String = "",
)

object Logcat {
    val LEVELS = listOf('V' to "Verbose", 'D' to "Debug", 'I' to "Info", 'W' to "Warnung", 'E' to "Fehler", 'F' to "Fatal")
    private val PACKAGE = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$")
    private val TAG = Regex("^[A-Za-z0-9_.$-]+$")
    private const val FIELDS = 5

    /**
     * Befehl fürs Terminal: `adb -s S logcat -v color` mit `--pid` der laufenden App (bzw. Hinweis, wenn sie nicht
     * läuft), `TAG:STUFE *:S` oder `*:STUFE` und optional `--regex`.
     */
    fun command(serial: String, f: LogcatFilter): String {
        val adb = "adb -s ${quote(serial)}"
        val spec = if (f.tag.isNotBlank()) "${f.tag.trim()}:${f.level} *:S" else "*:${f.level}"
        val grep = f.grep.trim().takeIf { it.isNotEmpty() }?.let { " --regex=${quote(it)}" }.orEmpty()
        val base = "$adb logcat -v color$grep $spec"
        if (f.packageName.isBlank()) return base
        val pkg = f.packageName.trim()
        return "PID=\$($adb shell pidof -s ${quote(pkg)}); " +
            "if [ -z \"\$PID\" ]; then echo '$pkg läuft nicht – App starten und erneut versuchen'; " +
            "else $adb logcat -v color --pid=\$PID$grep $spec; fi"
    }

    /** Probleme des Filters (leer = gültig). */
    fun problems(f: LogcatFilter): List<String> = buildList {
        if (f.name.isBlank()) add("Name fehlt")
        if (f.packageName.isNotBlank() && !PACKAGE.matches(f.packageName.trim())) add("Paketname ungültig")
        if (f.tag.isNotBlank() && !TAG.matches(f.tag.trim())) add("Tag ungültig")
        if (f.grep.isNotBlank() && runCatching { Regex(f.grep) }.isFailure) add("Suchtext ist kein gültiger regulärer Ausdruck")
    }

    /** Speicherformat: eine Zeile je Filter, Tab-getrennt. */
    fun encode(list: List<LogcatFilter>): String =
        list.joinToString("\n") { listOf(it.name, it.packageName, it.tag, it.level.toString(), it.grep).joinToString("\t") { s -> s.replace('\t', ' ').replace('\n', ' ') } }

    fun decode(text: String): List<LogcatFilter> = text.lines().mapNotNull { line ->
        val p = line.split('\t')
        if (p.size < FIELDS || p[0].isBlank()) null else LogcatFilter(p[0], p[1], p[2], p[3].firstOrNull() ?: 'V', p[4])
    }

    private fun quote(s: String) = "'" + s.replace("'", "'\\''") + "'"
}
