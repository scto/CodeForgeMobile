// Modul: :core:resources
package com.codeforge.core.resources

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/**
 * App-Sprache unabhängig von der Systemsprache.
 *
 * Ab Android 13 über den [LocaleManager] (das System speichert die Wahl, zeigt sie in den App-Einstellungen und erzeugt
 * die Activities neu); darunter in eigenen Einstellungen, angewendet über [wrap] in `attachBaseContext` und über den
 * [Res]-Resolver. Ein leerer Tag bedeutet „wie das System“.
 */
object AppLocale {

    /** Eine wählbare Sprache; [nativeName] in der Sprache selbst. */
    data class Language(val tag: String, val nativeName: String)

    /** Sprachen, für die die App übersetzte Texte mitbringt (Reihenfolge = Anzeige). */
    val SUPPORTED: List<Language> = listOf(
        Language("en", "English"),
        Language("de", "Deutsch"),
        Language("da", "Dansk"),
        Language("fr", "Français"),
        Language("it", "Italiano"),
        Language("zh", "中文（简体）"),
    )

    private const val PREFS = "codeforge_app_locale"
    private const val KEY = "tag"

    @Volatile
    private var localized: Pair<String, Context>? = null

    /** Gewählter Tag; leer = Systemsprache. */
    fun current(context: Context): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java)
                ?.applicationLocales
                ?.takeIf { !it.isEmpty }
                ?.get(0)
                ?.language
                .orEmpty()
        } else {
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "").orEmpty()
        }

    /** Sprache, in der die App gerade Texte zeigt (gewählt oder vom System). */
    fun effective(context: Context): String =
        current(context).ifEmpty { context.resources.configuration.locales[0].language }

    /** Wählt [tag] (leer = System) und erzeugt die Activity neu, damit alle Texte wechseln. */
    fun set(activity: Activity, tag: String) {
        if (tag == current(activity)) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activity.getSystemService(LocaleManager::class.java)?.applicationLocales =
                if (tag.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
        } else {
            activity.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, tag).apply()
            localized = null
            activity.recreate()
        }
    }

    /** Für `attachBaseContext` unter Android 13: Context mit der gewählten Sprache. */
    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return base
        val tag = current(base).ifEmpty { return base }
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration).apply { setLocales(LocaleList(locale)) }
        return base.createConfigurationContext(config)
    }

    /** Context für [Res] (Anwendungs-Context, unter Android 13 mit der gewählten Sprache). */
    internal fun resourcesContext(appContext: Context): Context {
        val tag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) "" else current(appContext)
        if (tag.isEmpty()) return appContext
        return localized?.takeIf { it.first == tag }?.second ?: wrap(appContext).also { localized = tag to it }
    }
}
