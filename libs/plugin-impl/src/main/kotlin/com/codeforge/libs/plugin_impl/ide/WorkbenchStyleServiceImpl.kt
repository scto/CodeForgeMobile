/**
 * Modul: :libs:plugin-impl
 * @author Thomas Schmid
 */
package com.codeforge.libs.plugin_impl.ide

import com.codeforge.core.domain.config.IdeConfigRepository
import com.codeforge.core.domain.extension.ContributionRepository
import com.codeforge.core.domain.extension.ExtensionWorkbenchStyle
import com.codeforge.core.domain.extension.WorkbenchStyleService
import com.codeforge.core.domain.extension.WorkbenchStyles
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext

/**
 * Plugin-Basis-Plan, Phase 3b: wendet Werkbank-Stile an. Die Einstellungen gehen über dieselbe Tabelle wie
 * `cfm.settings` ([IdeSettingsAccessImpl]), Rail und aktiver Stil landen in `settings.json → workbench`.
 */
@Singleton
class WorkbenchStyleServiceImpl @Inject constructor(
    contributions: ContributionRepository,
    private val settings: IdeSettingsAccessImpl,
    private val config: IdeConfigRepository,
) : WorkbenchStyleService {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val styles: StateFlow<List<ExtensionWorkbenchStyle>> = contributions.contributions
        .map { active -> active.workbenchStyles.map { WorkbenchStyles.resolve(it.pluginId, it.item) } }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    override val activeKey: StateFlow<String> = config.config
        .map { it.workbench.style.orEmpty() }
        .stateIn(scope, SharingStarted.Eagerly, "")

    override suspend fun apply(key: String): Result<Int> = runCatching {
        val style = requireNotNull(styles.value.firstOrNull { it.key == key }) { "Stil nicht gefunden: $key" }
        val applied = style.settings.count { (k, v) -> settings.set(k, v) }
        withContext(Dispatchers.IO) {
            val file = File(config.ensureFile(config.settingsFile))
            val updated = requireNotNull(WorkbenchStyles.settingsText(file.readText(), style)) { "settings.json ist kein gültiges JSON" }
            file.writeText(updated)
        }
        config.reload()
        applied
    }
}

/** API 9: bindet [WorkbenchStyleServiceImpl]. */
@Module
@InstallIn(SingletonComponent::class)
abstract class WorkbenchStyleModule {
    /** Werkbank-Stile (`contributes.workbenchStyles`). */
    @Binds
    abstract fun bindWorkbenchStyles(impl: WorkbenchStyleServiceImpl): WorkbenchStyleService
}
