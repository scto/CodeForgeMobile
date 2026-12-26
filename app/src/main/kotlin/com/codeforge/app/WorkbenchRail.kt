/**
 * Modul: :app
 * @author Thomas Schmid
 */
package com.codeforge.app

import androidx.compose.runtime.Immutable
import com.codeforge.core.domain.extension.registry.Contribution
import com.codeforge.core.domain.extension.registry.ExtensionRegistry
import com.codeforge.libs.plugin_api.ViewContribution
import com.codeforge.libs.plugin_api.WorkbenchPoints
import com.codeforge.libs.plugin_api.WorkbenchViewLocation
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/** Eintrag der Rail: eingebautes Panel ([id] = `files`, `git` …) oder Plugin-Ansicht ([id] = `pluginId/inhaltsId`). */
@Immutable
data class RailEntry(
    val id: String,
    /** Titel aus dem Ansichtsbeitrag; `null` = Titel der Seitenleisten-Ansicht bzw. des Panels. */
    val title: String? = null,
    /** Symbolname aus dem Ansichtsbeitrag; `null` = Symbol der Seitenleisten-Ansicht bzw. des Panels. */
    val icon: String? = null,
)

/** Reiter des unteren Panels aus einem Plugin-Ansichtsbeitrag ([WorkbenchViewLocation.BOTTOM_PANEL]). */
@Immutable
data class BottomViewEntry(val pluginId: String, val id: String, val title: String, val contentId: String)

/**
 * Plugin-Basis-Plan, Phase 2: Die Rail entsteht aus Ansichtsbeiträgen ([WorkbenchPoints.VIEW]). Eingebaute Panels
 * sind Beiträge des Hosts mit `contentId = builtin:<id>`, Plugin-Ansichten zeigen eine Seitenleisten-Ansicht desselben
 * Plugins (`contentId` = ID der `PluginSidebarView`); Seitenleisten der API 5 ohne Beitrag bleiben erhalten.
 */
object WorkbenchRail {
    /** Präfix der eingebauten Inhalte. */
    const val BUILTIN = "builtin:"

    private const val PLUGIN_ORDER_OFFSET = 1000

    /** Rail-Einträge in Standardreihenfolge: eingebaute Panels, dann Plugin-Ansichten, dann ältere Seitenleisten. */
    fun entries(views: List<Contribution<ViewContribution>>, sidebarKeys: List<String>): List<RailEntry> {
        val rail = views.filter { it.value.location == WorkbenchViewLocation.RAIL }
        val builtin = rail.filter { it.value.contentId.startsWith(BUILTIN) }
            .sortedBy { it.value.order }
            .map { RailEntry(it.value.contentId.removePrefix(BUILTIN)) }
        val available = sidebarKeys.toSet()
        val plugin = rail.filterNot { it.value.contentId.startsWith(BUILTIN) }
            .map { it to "${it.pluginId}/${it.value.contentId}" }
            .filter { (_, key) -> key in available }
            .sortedWith(compareBy({ PLUGIN_ORDER_OFFSET + it.first.value.order }, { it.first.value.title }))
            .map { (c, key) -> RailEntry(key, c.value.title, c.value.icon) }
        val covered = plugin.mapTo(HashSet()) { it.id }
        val legacy = sidebarKeys.filter { it !in covered }.map { RailEntry(it) }
        return (builtin + plugin + legacy).distinctBy { it.id }
    }

    /** Reiter des unteren Panels, deren Inhalt ([toolWindowKeys] = `pluginId/fensterId`) vorhanden ist. */
    fun bottomViews(views: List<Contribution<ViewContribution>>, toolWindowKeys: Set<String>): List<BottomViewEntry> =
        views.filter { it.value.location == WorkbenchViewLocation.BOTTOM_PANEL && "${it.pluginId}/${it.value.contentId}" in toolWindowKeys }
            .sortedWith(compareBy({ it.value.order }, { it.value.title }))
            .map { BottomViewEntry(it.pluginId, it.value.id, it.value.title, it.value.contentId) }
}

/** Meldet die eingebauten Panels einmalig als Ansichtsbeiträge des Hosts an (so sind sie für Layouts und Plugins sichtbar). */
@Singleton
class BuiltinWorkbenchViews @Inject constructor(private val registry: ExtensionRegistry) {
    private val done = AtomicBoolean(false)

    /** Idempotent; wird beim ersten Aufbau der Rail aufgerufen. */
    fun ensureRegistered() {
        if (!done.compareAndSet(false, true)) return
        DrawerSection.entries.filter { it.isPanel && it != DrawerSection.TOOLS }.forEachIndexed { index, section ->
            registry.register(
                WorkbenchPoints.VIEW,
                ViewContribution(
                    id = section.railId,
                    title = section.name,
                    icon = section.railId,
                    location = WorkbenchViewLocation.RAIL,
                    contentId = WorkbenchRail.BUILTIN + section.railId,
                    order = index * 10,
                ),
            )
        }
    }
}
