/**
 * Modul: :feature:sdkmanager
 * @author Thomas Schmid
 */
package com.codeforge.feature.sdkmanager

import androidx.compose.runtime.Immutable
import com.codeforge.core.domain.model.ToolItem
import com.codeforge.core.domain.model.ToolType

/** Art eines Schritts der Installationskette. */
enum class SdkStepAction { INSTALL, UNINSTALL }

/** Zustand eines Schritts. */
enum class SdkStepStatus { PENDING, RUNNING, DONE, FAILED }

/** Ein vorgemerkter Schritt: Komponente [id] (Version [version], Reiter [type]) installieren oder entfernen. */
@Immutable
data class SdkQueueStep(
    val id: String,
    val version: String,
    val type: ToolType,
    val action: SdkStepAction,
    val status: SdkStepStatus = SdkStepStatus.PENDING,
    /** Fortschritt einer laufenden Installation in Prozent. */
    val percent: Int? = null,
    /** Fehlermeldung eines gescheiterten Schritts. */
    val message: String? = null,
)

/** Installationskette: Schritte in Reihenfolge des Vormerkens; [running] während „Los geht's“. */
@Immutable
data class SdkQueueState(
    val steps: List<SdkQueueStep> = emptyList(),
    val running: Boolean = false,
) {
    /** Noch auszuführende Schritte (offen oder gescheitert). */
    val open: List<SdkQueueStep> get() = steps.filter { it.status != SdkStepStatus.DONE }

    /** Erledigte Schritte. */
    val done: Int get() = steps.count { it.status == SdkStepStatus.DONE }
}

/** Vorgemerkter Schritt zu [id] oder `null`. */
fun SdkQueueState.stepFor(id: String): SdkQueueStep? = steps.firstOrNull { it.id == id }

/** Vorgemerkte, offene Schritte eines Reiters (Zähler im Tab). */
fun SdkQueueState.countOf(type: ToolType): Int = steps.count { it.type == type && it.status != SdkStepStatus.DONE }

/** Ergebnis eines Durchlaufs der Kette. */
data class SdkQueueResult(val done: Int, val failed: Int)

/** Reine Logik der Installationskette (ohne Android, testbar). */
object SdkQueuePlanner {
    // Komponenten, die beim Wechsel der Android-Version gemeinsam umgestellt werden.
    private val API_TYPES = listOf(ToolType.PLATFORM, ToolType.BUILD_TOOLS, ToolType.PLATFORM_TOOLS)
    private val NUMBER = Regex("""\d+""")

    /** Reiter einer Paket-ID. */
    fun typeOf(id: String): ToolType = when {
        id.startsWith("jdk;") -> ToolType.JDK
        id.startsWith("cmdline-tools;") -> ToolType.CMDLINE_TOOLS
        id.startsWith("platform-tools;") -> ToolType.PLATFORM_TOOLS
        id.startsWith("ndk;") -> ToolType.NDK
        id.startsWith("cmake;") -> ToolType.CMAKE
        id.startsWith("build-tools;") -> ToolType.BUILD_TOOLS
        else -> ToolType.PLATFORM
    }

    /** Hauptversion (`37.0.3` → 37, `android-36` → 36). */
    fun major(version: String): Int? = NUMBER.find(version)?.value?.toIntOrNull()

    /**
     * Merkt [item] mit [action] vor. Ist es mit derselben Aktion schon vorgemerkt, wird die Vormerkung entfernt;
     * eine andere Aktion ersetzt die bisherige. Erledigte Schritte derselben ID fallen weg.
     */
    fun toggle(steps: List<SdkQueueStep>, item: ToolItem, action: SdkStepAction): List<SdkQueueStep> {
        val existing = steps.firstOrNull { it.id == item.id && it.status != SdkStepStatus.DONE }
        val rest = steps.filterNot { it.id == item.id }
        return if (existing?.action == action) rest else rest + SdkQueueStep(item.id, item.version, typeOf(item.id), action)
    }

    /** Ausführungsreihenfolge: erst Entfernen, dann Installieren (jeweils in Reihenfolge des Vormerkens). */
    fun executionOrder(steps: List<SdkQueueStep>): List<SdkQueueStep> =
        steps.filter { it.status != SdkStepStatus.DONE }.sortedBy { if (it.action == SdkStepAction.UNINSTALL) 0 else 1 }

    /** Android-Versionen (Hauptversion der Plattformen), höchste zuerst. */
    fun apiLevels(platforms: List<ToolItem>): List<Int> = platforms.mapNotNull { major(it.version) }.distinct().sortedDescending()

    /**
     * Kette für den Wechsel auf Android [api]: Plattform, Build-Tools und Platform-Tools anderer Hauptversionen
     * entfernen und die neueste Version von [api] installieren (falls noch nicht installiert). Eine Komponente ohne
     * Version für [api] bleibt unangetastet, damit nichts ersatzlos wegfällt.
     */
    fun switchApi(items: (ToolType) -> List<ToolItem>, api: Int): List<SdkQueueStep> {
        val uninstall = mutableListOf<SdkQueueStep>()
        val install = mutableListOf<SdkQueueStep>()
        for (type in API_TYPES) {
            val sorted = items(type).sortedWith(compareByDescending(SdkManagerViewModel.VersionComparator) { it.version })
            val target = sorted.filter { major(it.version) == api }
            if (target.isEmpty()) continue
            sorted.filter { it.isInstalled && major(it.version) != api }
                .forEach { uninstall += SdkQueueStep(it.id, it.version, type, SdkStepAction.UNINSTALL) }
            if (target.none { it.isInstalled }) {
                install += target.first().let { SdkQueueStep(it.id, it.version, type, SdkStepAction.INSTALL) }
            }
        }
        return uninstall + install
    }
}
