/**
 * Modul: :app
 *
 * Aufgeräumte Rail (docs/design/UI-AUFRAEUMEN.md, Schritt C): fest stehen nur die Kern-Panels, dazu höchstens drei
 * angeheftete Einträge. Alles Weitere (Module, Layouts, Asset Studio, Plugin-Ansichten) liegt im Panel „Werkzeuge“.
 */
package com.codeforge.app

import android.content.Context
import androidx.compose.runtime.Immutable
import com.codeforge.core.domain.extension.ViewPlacementLayout
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Aufteilung der Rail-Einträge: [rail] steht in der Leiste, [more] im Panel „Werkzeuge“. */
@Immutable
data class RailSplit(val rail: List<RailEntry> = emptyList(), val more: List<RailEntry> = emptyList())

/** Regeln der Aufteilung (rein, testbar). */
object RailPolicy {
    /** Kern-Panels, die immer in der Leiste stehen. */
    val CORE: List<String> = listOf("files", "search", "git", "agent", "plugins")

    /** Höchstzahl angehefteter Einträge. */
    const val MAX_PINNED = 3

    /**
     * [arranged] = Rail-Einträge nach Layout; in der Leiste stehen Kern-Panels, die vom Nutzer in `workbench.rail`
     * ausdrücklich genannten ([explicit]), Plugin-Ansichten mit `container: rail` und die ersten [MAX_PINNED]
     * angehefteten ([pinned]). Ansichten, die per `when` verborgen oder Reiter eines Panels sind, fallen weg.
     */
    fun split(
        arranged: List<RailEntry>,
        pinned: Set<String>,
        explicit: List<String>?,
        placements: ViewPlacementLayout = ViewPlacementLayout(),
    ): RailSplit {
        val named = explicit.orEmpty().toSet() + placements.rail
        val shown = arranged.filter { it.id !in placements.excluded }
        val pins = shown.map { it.id }.filter { it in pinned && it !in CORE && it !in named }.take(MAX_PINNED).toSet()
        val (rail, more) = shown.partition { it.id in CORE || it.id in named || it.id in pins }
        return RailSplit(rail, more)
    }

    /** Neue Menge nach Umschalten von [id]; `null`, wenn schon [MAX_PINNED] angeheftet sind. */
    fun toggle(pinned: Set<String>, id: String): Set<String>? = when {
        id in pinned -> pinned - id
        pinned.size >= MAX_PINNED -> null
        else -> pinned + id
    }
}

/** Angeheftete Rail-Einträge, gespeichert in den App-Einstellungen (gilt für alle Projekte). */
@Singleton
class RailPinStore @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val _pinned = MutableStateFlow(prefs.getStringSet(KEY, emptySet()).orEmpty().toSet())

    /** Aktuelle Menge. */
    val pinned: StateFlow<Set<String>> = _pinned.asStateFlow()

    /** Heftet [id] an oder löst sie; `false`, wenn die Höchstzahl erreicht ist. */
    fun toggle(id: String): Boolean {
        val next = RailPolicy.toggle(_pinned.value, id) ?: return false
        prefs.edit().putStringSet(KEY, next).apply()
        _pinned.value = next
        return true
    }

    private companion object {
        const val PREFS = "workbench_rail"
        const val KEY = "pinned"
    }
}
