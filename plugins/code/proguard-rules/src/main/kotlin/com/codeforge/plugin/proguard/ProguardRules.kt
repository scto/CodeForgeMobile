/**
 * Plugin: ProGuard/R8-Regeln – Parser, Einordnung, Prüfungen und Vorlagen (ohne Android, testbar).
 */
package com.codeforge.plugin.proguard

import java.util.Locale

/** Gruppen, nach denen die Seitenleiste ordnet. */
enum class RuleCategory(val title: String) {
    KEEP("Behalten"),
    MEMBERS("Mitglieder behalten"),
    NAMES("Nur Namen behalten"),
    CONDITIONAL("Bedingt (-if)"),
    WARNINGS("Warnungen"),
    ASSUME("Annahmen (Optimierung)"),
    ATTRIBUTES("Attribute"),
    OPTIONS("Optionen"),
}

/** Schwere eines Hinweises zu einer Regel. */
enum class FindingLevel { WARNING, INFO }

/** Hinweis zu einer Regel (zu breit, doppelt, schaltet R8 ab …). */
data class RuleFinding(val level: FindingLevel, val message: String)

/**
 * Eine Regel aus einer `.pro`-Datei. [startLine]/[endLine] sind 0-basiert und schließen einen `{ … }`-Block ein;
 * [enabled] = `false`, wenn alle Zeilen auskommentiert sind (`# -keep …`).
 */
data class ProguardRule(
    val directive: String,
    val modifiers: List<String>,
    val spec: String,
    val body: List<String>,
    val startLine: Int,
    val endLine: Int,
    val enabled: Boolean,
    val comment: String?,
) {
    /** Gruppe der Regel. */
    val category: RuleCategory get() = ProguardRules.categoryOf(directive)

    /** Kurztitel: Direktive mit Modifikatoren, z. B. `-keep,allowobfuscation`. */
    val title: String get() = (listOf(directive) + modifiers).joinToString(",")
}

/** Eingelesene Regeldatei. */
data class RuleFile(val path: String, val relativePath: String, val rules: List<ProguardRule>)

/** Parser und Beschreibungen. */
object ProguardRules {
    private val KEEP = setOf("-keep")
    private val MEMBERS = setOf("-keepclassmembers", "-keepclasseswithmembers")
    private val NAMES = setOf("-keepnames", "-keepclassmembernames", "-keepclasseswithmembernames")
    private val WARN = setOf("-dontwarn", "-dontnote", "-ignorewarnings")
    private val ASSUME = setOf("-assumenosideeffects", "-assumevalues", "-assumenoexternalsideeffects", "-assumenoescapingparameters", "-assumenoexternalreturnvalues")
    private val ATTRS = setOf("-keepattributes", "-renamesourcefileattribute", "-keeppackagenames", "-keepparameternames")

    /** Direktiven, die einen Klassenrumpf `{ … }` haben dürfen. */
    private val WITH_BODY = KEEP + MEMBERS + NAMES + ASSUME + "-if" + "-whyareyoukeeping" + "-checkdiscard"

    /** Gruppe von [directive]. */
    fun categoryOf(directive: String): RuleCategory = when (directive.lowercase(Locale.ROOT)) {
        in KEEP -> RuleCategory.KEEP
        in MEMBERS -> RuleCategory.MEMBERS
        in NAMES -> RuleCategory.NAMES
        "-if" -> RuleCategory.CONDITIONAL
        in WARN -> RuleCategory.WARNINGS
        in ASSUME -> RuleCategory.ASSUME
        in ATTRS -> RuleCategory.ATTRIBUTES
        else -> RuleCategory.OPTIONS
    }

    /** Liest alle Regeln aus [text]; auskommentierte Regeln (`# -keep …`) zählen als ausgeschaltet. */
    fun parse(text: String): List<ProguardRule> {
        val lines = text.replace("\r\n", "\n").split('\n')
        val out = ArrayList<ProguardRule>()
        var comment = StringBuilder()
        var i = 0
        while (i < lines.size) {
            val raw = lines[i]
            val disabled = isDisabledRule(raw)
            val line = if (disabled) uncomment(raw) else raw.trim()
            when {
                line.startsWith("-") -> {
                    val (rule, next) = readRule(lines, i, disabled, comment.toString().trim().ifEmpty { null })
                    out += rule
                    comment = StringBuilder()
                    i = next
                    continue
                }
                raw.trim().startsWith("#") -> comment.appendLine(raw.trim().removePrefix("#").trim())
                raw.isBlank() -> comment = StringBuilder()
            }
            i++
        }
        return out
    }

    // Eine Regel ab Zeile [start]: Kopf (auch über Zeilenenden, solange `{` folgt) und optional Rumpf bis `}`.
    private fun readRule(lines: List<String>, start: Int, disabled: Boolean, comment: String?): Pair<ProguardRule, Int> {
        fun text(index: Int) = if (disabled) uncomment(lines[index]) else stripComment(lines[index]).trim()
        val head = text(start)
        val directive = head.substringBefore(' ').substringBefore(',').substringBefore('{').trim()
        val afterDirective = head.removePrefix(directive)
        val modifiers = if (afterDirective.startsWith(",")) {
            afterDirective.removePrefix(",").substringBefore(' ').split(',').map { it.trim() }.filter { it.isNotEmpty() }
        } else {
            emptyList()
        }
        var spec = afterDirective.substringAfter(modifiers.joinToString(","), afterDirective).trim().removePrefix(",").trim()
        var end = start
        val body = ArrayList<String>()
        val hasBody = directive.lowercase(Locale.ROOT) in WITH_BODY
        if (hasBody) {
            // Rumpf kann auf der Kopfzeile beginnen oder auf einer der nächsten Zeilen.
            var next = start + 1
            while (!spec.contains('{') && next < lines.size && text(next).startsWith("{")) {
                spec += " " + text(next)
                end = next
                next++
            }
            if (spec.contains('{')) {
                val inline = spec.substringAfter('{')
                spec = spec.substringBefore('{').trim()
                if (inline.contains('}')) {
                    inline.substringBefore('}').split(';').map { it.trim() }.filter { it.isNotEmpty() }.forEach { body += "$it;" }
                } else {
                    inline.split(';').map { it.trim() }.filter { it.isNotEmpty() }.forEach { body += "$it;" }
                    var j = end + 1
                    while (j < lines.size) {
                        val t = text(j)
                        end = j
                        if (t.contains('}')) {
                            t.substringBefore('}').trim().takeIf { it.isNotEmpty() }?.let { body += it }
                            break
                        }
                        if (t.isNotEmpty()) body += t
                        j++
                    }
                }
            }
        }
        val rule = ProguardRule(directive, modifiers, spec, body, start, end, !disabled, comment)
        return rule to end + 1
    }

    private fun isDisabledRule(raw: String): Boolean {
        return DISABLED_RULE.containsMatchIn(raw)
    }

    private val DISABLED_RULE = Regex("^\\s*#+\\s*-[a-zA-Z]")

    private fun uncomment(raw: String): String = stripComment(raw.trim().trimStart('#').trim()).trim()

    private fun stripComment(line: String): String {
        val idx = line.indexOf('#')
        return if (idx >= 0) line.substring(0, idx) else line
    }

    /** Was die Regel bewirkt, in einem Satz. */
    fun describe(rule: ProguardRule): String {
        val target = rule.spec.ifBlank { "–" }
        val members = if (rule.body.isEmpty()) "" else " mit ${rule.body.size} Mitglied(ern)"
        val allowObf = "allowobfuscation" in rule.modifiers
        val allowShrink = "allowshrinking" in rule.modifiers
        val base = when (rule.directive.lowercase(Locale.ROOT)) {
            "-keep" -> "Klassen $target$members bleiben erhalten" + keepSuffix(allowShrink, allowObf)
            "-keepclassmembers" -> "Mitglieder$members von $target bleiben erhalten, wenn die Klasse bleibt" + keepSuffix(allowShrink, allowObf)
            "-keepclasseswithmembers" -> "Klassen $target bleiben samt Mitgliedern, wenn alle genannten Mitglieder vorhanden sind"
            "-keepnames" -> "Namen von $target bleiben, falls die Klassen nicht entfernt werden"
            "-keepclassmembernames" -> "Namen der Mitglieder von $target bleiben, falls sie nicht entfernt werden"
            "-keepclasseswithmembernames" -> "Namen von $target und Mitgliedern bleiben, wenn alle Mitglieder vorhanden sind"
            "-if" -> "Bedingung: gilt die folgende Regel nur, wenn $target erhalten bleibt"
            "-dontwarn" -> "Keine Warnungen zu fehlenden Klassen in $target"
            "-dontnote" -> "Keine Hinweise zu $target"
            "-ignorewarnings" -> "Alle Warnungen werden ignoriert (Build bricht nicht ab)"
            "-assumenosideeffects" -> "Aufrufe$members in $target gelten als wirkungslos und werden entfernt (z. B. Log)"
            "-assumevalues" -> "Feste Werte für $target (Optimierung)"
            "-keepattributes" -> "Attribute bleiben erhalten: $target"
            "-renamesourcefileattribute" -> "Quelldateiname in Stacktraces wird zu „$target“"
            "-dontobfuscate" -> "Keine Umbenennung – der Code bleibt lesbar, APK größer"
            "-dontshrink" -> "Kein Entfernen ungenutzten Codes – APK deutlich größer"
            "-dontoptimize" -> "Keine Optimierung"
            "-repackageclasses" -> "Umbenannte Klassen wandern in das Paket „$target“"
            "-allowaccessmodification" -> "Sichtbarkeiten dürfen für Optimierungen erweitert werden"
            "-printmapping" -> "Zuordnung alt → neu nach $target"
            "-printconfiguration" -> "Vollständige Konfiguration nach $target"
            "-printusage" -> "Entfernter Code wird nach $target geschrieben"
            "-printseeds" -> "Erhaltene Klassen werden nach $target geschrieben"
            "-include" -> "Bindet $target ein"
            "-applymapping" -> "Nutzt die Zuordnung aus $target"
            "-whyareyoukeeping" -> "Erklärt im Build-Log, warum $target erhalten bleibt"
            "-checkdiscard" -> "Build schlägt fehl, wenn $target nicht entfernt wird"
            else -> "${rule.directive} $target".trim()
        }
        return if (rule.enabled) base else "Ausgeschaltet: $base"
    }

    private fun keepSuffix(allowShrink: Boolean, allowObf: Boolean): String = when {
        allowShrink && allowObf -> " (dürfen entfernt und umbenannt werden)"
        allowShrink -> " (dürfen entfernt werden, falls ungenutzt)"
        allowObf -> " (dürfen umbenannt werden)"
        else -> " und behalten ihre Namen"
    }

    /** Hinweise zu allen Regeln einer Datei (Schlüssel = Index in [rules]). */
    fun check(rules: List<ProguardRule>): Map<Int, List<RuleFinding>> {
        val out = HashMap<Int, MutableList<RuleFinding>>()
        val seen = HashMap<String, Int>()
        rules.forEachIndexed { index, rule ->
            if (!rule.enabled) return@forEachIndexed
            val list = out.getOrPut(index) { ArrayList() }
            val d = rule.directive.lowercase(Locale.ROOT)
            val spec = rule.spec.replace(Regex("\\s+"), " ")
            when {
                d == "-dontobfuscate" || d == "-dontshrink" -> list += RuleFinding(FindingLevel.WARNING, "Schaltet einen Hauptteil von R8 für die ganze App ab")
                d == "-ignorewarnings" -> list += RuleFinding(FindingLevel.WARNING, "Verdeckt echte Fehler – besser gezielt -dontwarn")
                d in KEEP && isBroad(spec) -> list += RuleFinding(FindingLevel.WARNING, "Sehr breit: behält (fast) alles – R8 kann kaum verkleinern")
                d in KEEP && BROAD_LIBS.any { spec.contains(it) } && rule.body.any { it.startsWith("*") } ->
                    list += RuleFinding(FindingLevel.INFO, "Behält eine ganze Bibliothek – meist bringt sie eigene Consumer-Regeln mit")
            }
            val key = "$d|${rule.modifiers.sorted()}|$spec|${rule.body.joinToString(";")}"
            seen[key]?.let { list += RuleFinding(FindingLevel.INFO, "Doppelt (gleiche Regel wie Zeile ${rules[it].startLine + 1})") }
                ?: seen.put(key, index)
        }
        return out.filterValues { it.isNotEmpty() }
    }

    private val BROAD_LIBS = listOf("androidx.**", "kotlin.**", "kotlinx.**", "com.google.**", "okhttp3.**", "retrofit2.**")

    private fun isBroad(spec: String): Boolean {
        val name = spec.substringAfter("class ", spec).substringAfter("interface ").trim().substringBefore(' ')
        return name == "**" || name == "*" || name == "*.**" || Regex("^[a-z]+\\.\\*\\*$").matches(name)
    }

    /** Neuer Text von [text], in dem die Zeilen der Regel [rule] aus- bzw. eingeschaltet sind. */
    fun toggle(text: String, rule: ProguardRule): String {
        val lines = text.replace("\r\n", "\n").split('\n').toMutableList()
        for (i in rule.startLine..rule.endLine.coerceAtMost(lines.lastIndex)) {
            val l = lines[i]
            lines[i] = if (rule.enabled) {
                if (l.isBlank()) l else "# $l"
            } else {
                l.replaceFirst(Regex("^(\\s*)#+ ?"), "$1")
            }
        }
        return lines.joinToString("\n")
    }

    /** Vorlagen aus [templates], deren Regeln schon in [text] stehen (Marker oder alle Kopfzeilen). */
    fun presentTemplates(text: String, templates: List<RuleTemplate> = RuleTemplates.ALL): Set<String> {
        val compact = text.lines().map { it.trim() }.toSet()
        return templates.filter { t ->
            text.contains(RuleTemplates.marker(t)) || t.lines.filter { it.startsWith("-") }.all { it.trim() in compact }
        }.map { it.id }.toSet()
    }

    /** Hängt die Vorlagen [selected] an [text] an (jede mit Marker-Kommentar), schon vorhandene bleiben weg. */
    fun appendTemplates(text: String, selected: List<RuleTemplate>): String {
        val present = presentTemplates(text, selected)
        val add = selected.filter { it.id !in present }
        if (add.isEmpty()) return text
        val sb = StringBuilder(text.trimEnd())
        add.forEach { t ->
            if (sb.isNotEmpty()) sb.append("\n\n")
            sb.append(RuleTemplates.marker(t)).append('\n')
            sb.append(t.lines.joinToString("\n"))
        }
        return sb.append('\n').toString()
    }
}

/** Vorlage für häufige Bibliotheken und Fälle. */
data class RuleTemplate(val id: String, val title: String, val description: String, val lines: List<String>)

/** Auswahl fertiger Regeln. */
object RuleTemplates {
    /** Kommentarzeile, an der eine eingefügte Vorlage erkannt wird. */
    fun marker(t: RuleTemplate) = "# CodeForge: ${t.title}"

    val ALL: List<RuleTemplate> = listOf(
        RuleTemplate(
            "stacktraces", "Lesbare Stacktraces",
            "Zeilennummern bleiben erhalten, Quelldatei heißt „SourceFile“ (für Crash-Berichte mit mapping.txt).",
            listOf("-keepattributes SourceFile,LineNumberTable", "-renamesourcefileattribute SourceFile"),
        ),
        RuleTemplate(
            "gson", "Gson-Modelle",
            "Felder von Modellklassen mit @SerializedName behalten; Generics für TypeToken.",
            listOf(
                "-keepattributes Signature, *Annotation*",
                "-keepclassmembers,allowobfuscation class * {",
                "    @com.google.gson.annotations.SerializedName <fields>;",
                "}",
                "-keep,allowobfuscation,allowshrinking class com.google.gson.reflect.TypeToken",
                "-keep,allowobfuscation,allowshrinking class * extends com.google.gson.reflect.TypeToken",
            ),
        ),
        RuleTemplate(
            "retrofit", "Retrofit-Schnittstellen",
            "Service-Interfaces und ihre Annotationen für Proxies und suspend-Funktionen.",
            listOf(
                "-keepattributes Signature, InnerClasses, EnclosingMethod, RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations, AnnotationDefault",
                "-keepclassmembers,allowshrinking,allowobfuscation interface * {",
                "    @retrofit2.http.* <methods>;",
                "}",
                "-keep,allowobfuscation,allowshrinking interface retrofit2.Call",
                "-keep,allowobfuscation,allowshrinking class retrofit2.Response",
                "-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation",
                "-dontwarn retrofit2.**",
            ),
        ),
        RuleTemplate(
            "okhttp", "OkHttp / Okio",
            "Warnungen zu optionalen Plattform-Klassen (Conscrypt, BouncyCastle, OpenJSSE) unterdrücken.",
            listOf("-dontwarn okhttp3.internal.platform.**", "-dontwarn org.conscrypt.**", "-dontwarn org.bouncycastle.**", "-dontwarn org.openjsse.**"),
        ),
        RuleTemplate(
            "serialization", "kotlinx.serialization",
            "Serializer der @Serializable-Klassen und ihre Companion-Objekte behalten.",
            listOf(
                "-keepattributes *Annotation*, InnerClasses",
                "-dontnote kotlinx.serialization.AnnotationsKt",
                "-keepclassmembers @kotlinx.serialization.Serializable class ** {",
                "    static ** Companion;",
                "    kotlinx.serialization.KSerializer serializer(...);",
                "}",
                "-if @kotlinx.serialization.Serializable class **",
                "-keepclassmembers class <1>\$Companion {",
                "    kotlinx.serialization.KSerializer serializer(...);",
                "}",
            ),
        ),
        RuleTemplate(
            "parcelable", "Parcelable",
            "CREATOR-Felder aller Parcelables (für Intents, Bundles, SavedState).",
            listOf(
                "-keepclassmembers class * implements android.os.Parcelable {",
                "    public static final ** CREATOR;",
                "}",
            ),
        ),
        RuleTemplate(
            "serializable", "java.io.Serializable",
            "Felder und Hilfsmethoden serialisierbarer Klassen.",
            listOf(
                "-keepclassmembers class * implements java.io.Serializable {",
                "    static final long serialVersionUID;",
                "    private static final java.io.ObjectStreamField[] serialPersistentFields;",
                "    private void writeObject(java.io.ObjectOutputStream);",
                "    private void readObject(java.io.ObjectInputStream);",
                "    java.lang.Object writeReplace();",
                "    java.lang.Object readResolve();",
                "}",
            ),
        ),
        RuleTemplate(
            "enums", "Enums (valueOf/values)",
            "Für Enums, die per Name gelesen werden (z. B. aus JSON oder Einstellungen).",
            listOf(
                "-keepclassmembers enum * {",
                "    public static **[] values();",
                "    public static ** valueOf(java.lang.String);",
                "}",
            ),
        ),
        RuleTemplate(
            "jni", "JNI (native Methoden)",
            "Klassen mit native-Methoden behalten Namen, damit die C/C++-Bibliothek sie findet.",
            listOf("-keepclasseswithmembernames,includedescriptorclasses class * {", "    native <methods>;", "}"),
        ),
        RuleTemplate(
            "webview", "WebView-JavaScript-Schnittstelle",
            "Methoden mit @JavascriptInterface für addJavascriptInterface.",
            listOf("-keepclassmembers class * {", "    @android.webkit.JavascriptInterface <methods>;", "}"),
        ),
        RuleTemplate(
            "views", "Eigene Views aus XML",
            "Konstruktoren eigener Views, die Layouts per Reflection erzeugen.",
            listOf(
                "-keepclasseswithmembers class * extends android.view.View {",
                "    public <init>(android.content.Context, android.util.AttributeSet);",
                "}",
            ),
        ),
        RuleTemplate(
            "log", "Log-Aufrufe entfernen",
            "android.util.Log.d/v/i im Release entfernen (nur mit Optimierung wirksam).",
            listOf(
                "-assumenosideeffects class android.util.Log {",
                "    public static int d(...);",
                "    public static int v(...);",
                "    public static int i(...);",
                "}",
            ),
        ),
        RuleTemplate(
            "room", "Room",
            "Datenbank-Unterklassen (meist schon durch Room selbst abgedeckt).",
            listOf("-keep class * extends androidx.room.RoomDatabase", "-dontwarn androidx.room.paging.**"),
        ),
    )
}
