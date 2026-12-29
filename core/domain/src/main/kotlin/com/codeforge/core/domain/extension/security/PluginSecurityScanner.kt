// Modul: :core:domain
package com.codeforge.core.domain.extension.security

import java.io.File
import java.util.zip.ZipFile

/** Gewicht eines Fundes: Hinweis (üblich, z. B. Netzwerk), Warnung (genauer ansehen), Gefahr (selten legitim). */
enum class ScanSeverity { INFO, WARNING, DANGER }

/** Art eines Fundes. */
enum class ScanCategory { NETWORK, PROCESS, DYNAMIC_CODE, NATIVE, REFLECTION, FILES, PRIVACY, SYSTEM, SCRIPT }

/** Ein Fund: [message] (was passiert), [location] (`Klasse#Methode` bzw. `datei:zeile`), [detail] (aufgerufene API). */
data class ScanFinding(
    val category: ScanCategory,
    val severity: ScanSeverity,
    val message: String,
    val location: String,
    val detail: String = "",
)

/** Ergebnis eines Scans; [libraryHits] = Funde nur in Bibliotheks-Code (Kotlin, AndroidX, R8 …), nicht einzeln gelistet. */
data class ScanReport(val findings: List<ScanFinding>, val libraryHits: Int = 0, val scannedFiles: Int = 0) {
    /** Höchstes Gewicht der Funde, `null` ohne Funde. */
    val maxSeverity: ScanSeverity? get() = findings.maxOfOrNull { it.severity }

    /** Ob vor der Installation nachgefragt werden soll (mindestens eine Warnung). */
    val needsConfirmation: Boolean get() = findings.any { it.severity >= ScanSeverity.WARNING }
}

/**
 * Statischer Sicherheits-Scan eines Plugin-Archivs vor der Installation: DEX-Code (welche Methode ruft Netzwerk,
 * Prozesse, nachgeladenen Code, native Bibliotheken, Reflection, Dateien außerhalb des Plugins, private Daten auf) und
 * Skripte (Python, Shell, JavaScript: Prozesse, Netzwerk, rekursives Löschen, eval). Funde in mitgelieferten
 * Bibliotheken (Kotlin-Standardbibliothek, kotlinx, AndroidX, R8-Desugaring) werden nur gezählt – sie machen sonst die
 * Liste unlesbar, ohne etwas über das Plugin zu sagen. Der Scan führt nichts aus und ersetzt keine Prüfung des Codes.
 */
object PluginSecurityScanner {

    /** Regel für einen DEX-Aufruf: Ziel beginnt mit einem der [targets] (`paket.Klasse#methode` oder Präfix). */
    private data class DexRule(val targets: List<String>, val category: ScanCategory, val severity: ScanSeverity, val message: String)

    /** Regel für eine Skriptzeile. */
    private data class ScriptRule(val pattern: Regex, val category: ScanCategory, val severity: ScanSeverity, val message: String)

    private val DEX_RULES = listOf(
        DexRule(listOf("okhttp3."), ScanCategory.NETWORK, ScanSeverity.INFO, "Stellt HTTP-Anfragen über OkHttp"),
        DexRule(listOf("io.ktor.client."), ScanCategory.NETWORK, ScanSeverity.INFO, "Stellt HTTP-Anfragen über Ktor"),
        DexRule(
            listOf("java.net.URL#openConnection", "java.net.URL#openStream", "java.net.HttpURLConnection#", "javax.net.ssl.HttpsURLConnection#"),
            ScanCategory.NETWORK, ScanSeverity.INFO, "Öffnet Netzwerkverbindungen (HttpURLConnection)"
        ),
        DexRule(listOf("java.net.Socket#", "java.net.ServerSocket#", "java.net.DatagramSocket#"), ScanCategory.NETWORK, ScanSeverity.WARNING, "Öffnet Sockets direkt"),
        DexRule(listOf("java.lang.Runtime#exec", "java.lang.ProcessBuilder#start"), ScanCategory.PROCESS, ScanSeverity.WARNING, "Startet Programme (Prozesse)"),
        DexRule(
            listOf("dalvik.system.DexClassLoader#", "dalvik.system.InMemoryDexClassLoader#", "dalvik.system.PathClassLoader#", "java.net.URLClassLoader#"),
            ScanCategory.DYNAMIC_CODE, ScanSeverity.DANGER, "Lädt zur Laufzeit weiteren Code nach"
        ),
        DexRule(listOf("java.lang.System#loadLibrary", "java.lang.System#load", "java.lang.Runtime#loadLibrary"), ScanCategory.NATIVE, ScanSeverity.WARNING, "Lädt native Bibliotheken"),
        DexRule(listOf("java.lang.Class#forName", "java.lang.ClassLoader#loadClass"), ScanCategory.REFLECTION, ScanSeverity.WARNING, "Lädt Klassen über ihren Namen (Reflection)"),
        DexRule(listOf("java.lang.reflect.Method#invoke", "java.lang.reflect.Field#set", "java.lang.reflect.AccessibleObject#setAccessible"), ScanCategory.REFLECTION, ScanSeverity.WARNING, "Ruft Methoden/Felder per Reflection auf"),
        DexRule(listOf("java.lang.Class#getDeclaredMethod", "java.lang.Class#getDeclaredField", "java.lang.Class#getDeclaredMethods", "java.lang.Class#getDeclaredFields"), ScanCategory.REFLECTION, ScanSeverity.INFO, "Sucht Methoden/Felder per Reflection"),
        DexRule(listOf("sun.misc.Unsafe#"), ScanCategory.REFLECTION, ScanSeverity.DANGER, "Nutzt sun.misc.Unsafe"),
        DexRule(listOf("android.content.pm.PackageInstaller#", "android.app.admin.DevicePolicyManager#"), ScanCategory.SYSTEM, ScanSeverity.DANGER, "Installiert Apps oder verwaltet das Gerät"),
        DexRule(listOf("android.content.ClipboardManager#getPrimaryClip"), ScanCategory.PRIVACY, ScanSeverity.WARNING, "Liest die Zwischenablage"),
        DexRule(listOf("android.location.", "android.telephony.TelephonyManager#", "android.accounts.AccountManager#"), ScanCategory.PRIVACY, ScanSeverity.WARNING, "Greift auf Standort, Telefon- oder Kontodaten zu"),
        DexRule(listOf("android.content.ContentResolver#query"), ScanCategory.PRIVACY, ScanSeverity.INFO, "Fragt Content-Provider ab (z. B. Kontakte, Medien)"),
        DexRule(listOf("android.os.Environment#getExternalStorageDirectory"), ScanCategory.FILES, ScanSeverity.INFO, "Greift auf den gemeinsamen Speicher zu"),
        DexRule(listOf("java.io.File#delete", "java.nio.file.Files#delete"), ScanCategory.FILES, ScanSeverity.INFO, "Löscht Dateien"),
    )

    private val SCRIPT_RULES = listOf(
        ScriptRule(Regex("""\b(subprocess\.|os\.system\(|os\.popen\(|os\.exec\w*\(|child_process|execSync\()"""), ScanCategory.PROCESS, ScanSeverity.INFO, "Startet Programme"),
        ScriptRule(Regex("""\b(urllib\.request|requests\.(get|post|put)|http\.client|urlopen\(|fetch\(|https?\.request\()"""), ScanCategory.NETWORK, ScanSeverity.INFO, "Stellt Netzwerkanfragen"),
        ScriptRule(Regex("""(^|[\s;|&])(curl|wget)\s"""), ScanCategory.NETWORK, ScanSeverity.INFO, "Lädt Dateien aus dem Netz (curl/wget)"),
        ScriptRule(Regex("""(curl|wget)[^|\n]*\|\s*(ba|z)?sh\b"""), ScanCategory.SCRIPT, ScanSeverity.DANGER, "Führt heruntergeladenen Code direkt aus (curl … | sh)"),
        ScriptRule(Regex("""\brm\s+-[a-zA-Z]*r[a-zA-Z]*f?\s+(/|~|${'$'}HOME|${'$'}\{?PREFIX)"""), ScanCategory.FILES, ScanSeverity.DANGER, "Löscht rekursiv außerhalb des Projekts"),
        ScriptRule(Regex("""\b(shutil\.rmtree|rm\s+-rf?\b|fs\.rmSync)"""), ScanCategory.FILES, ScanSeverity.INFO, "Löscht Ordner rekursiv"),
        ScriptRule(Regex("""(^|[^\w.])(eval|exec)\s*\(|\bbase64\s+(-d|--decode)[^\n]*\|\s*(ba)?sh"""), ScanCategory.DYNAMIC_CODE, ScanSeverity.WARNING, "Führt erzeugten Code aus (eval/exec)"),
        ScriptRule(Regex("""(/data/data/|/sdcard/Android/data/|\.ssh/|id_rsa|\.gnupg)"""), ScanCategory.PRIVACY, ScanSeverity.WARNING, "Greift auf fremde App-Daten oder Schlüssel zu"),
    )

    // Aufrufer aus mitgelieferten Bibliotheken: nur zählen.
    private val LIBRARY_PREFIXES = listOf(
        "kotlin.", "kotlinx.", "androidx.", "com.android.tools.r8.", "j$.", "com.google.", "org.jetbrains.", "okhttp3.", "okio.",
        "io.ktor.", "org.intellij.", "android.support.", "com.squareup.", "org.json.",
    )
    private val SCRIPT_EXTENSIONS = setOf("py", "sh", "bash", "js", "mjs", "cjs", "ts", "rb", "pl", "lua")
    private const val MAX_FINDINGS_PER_RULE = 3
    private const val MAX_SCRIPT_BYTES = 2 * 1024 * 1024

    /** Scannt das Plugin-Archiv [archive] (ZIP). */
    fun scan(archive: File): ScanReport = runCatching {
        ZipFile(archive).use { zip ->
            val entries = zip.entries().toList().filter { !it.isDirectory }
            val dex = entries.filter { it.name.endsWith(".dex") }.map { e -> zip.getInputStream(e).use { it.readBytes() } }
            val scripts = entries.filter { it.name.substringAfterLast('.', "").lowercase() in SCRIPT_EXTENSIONS && it.size in 0..MAX_SCRIPT_BYTES }
                .map { e -> e.name to zip.getInputStream(e).use { it.readBytes().toString(Charsets.UTF_8) } }
            scan(dex, scripts)
        }
    }.getOrDefault(ScanReport(emptyList()))

    /** Scannt DEX-Dateien [dexFiles] und Skripte [scripts] (Name → Inhalt). */
    fun scan(dexFiles: List<ByteArray>, scripts: List<Pair<String, String>>): ScanReport {
        val findings = ArrayList<ScanFinding>()
        var libraryHits = 0
        val calls = dexFiles.flatMap { DexReferences.calls(it) }
        for (rule in DEX_RULES) {
            val hits = calls.filter { c -> rule.targets.any { c.target.startsWith(it) } }
            val (library, own) = hits.partition { c -> LIBRARY_PREFIXES.any { c.caller.startsWith(it) } }
            libraryHits += library.size
            own.distinctBy { it.caller }.take(MAX_FINDINGS_PER_RULE).forEach { c ->
                findings += ScanFinding(rule.category, rule.severity, rule.message, c.caller, c.target)
            }
        }
        for ((name, text) in scripts) {
            val lines = text.lines()
            for (rule in SCRIPT_RULES) {
                lines.withIndex().filter { (_, l) -> !l.trimStart().startsWith("#") && rule.pattern.containsMatchIn(l) }
                    .take(MAX_FINDINGS_PER_RULE)
                    .forEach { (i, l) -> findings += ScanFinding(rule.category, rule.severity, rule.message, "$name:${i + 1}", l.trim().take(120)) }
            }
        }
        val sorted = findings.sortedWith(compareByDescending<ScanFinding> { it.severity }.thenBy { it.category }.thenBy { it.location })
        return ScanReport(sorted, libraryHits, dexFiles.size + scripts.size)
    }
}
