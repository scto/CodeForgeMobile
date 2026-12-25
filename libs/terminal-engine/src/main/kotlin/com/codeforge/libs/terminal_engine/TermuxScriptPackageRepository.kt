/**
 * Modul: :libs:terminal-engine
 * @author Thomas Schmid
 *
 * [PackageRepository] als dünner Aufsatz auf `codeforge-env --machine` (pkglist, pkg, remove, update, upgrade).
 */
package com.codeforge.libs.terminal_engine

import android.content.Context
import com.codeforge.core.common.io.CatalogInterval
import com.codeforge.core.common.io.CatalogStore
import com.codeforge.core.common.io.CatalogSync
import com.codeforge.core.datastore.SettingsRepository
import com.codeforge.core.domain.model.AptPackage
import com.codeforge.core.domain.model.PackageEvent
import com.codeforge.core.domain.repository.LinuxDistro
import com.codeforge.core.domain.repository.PackageRepository
import com.codeforge.core.domain.runtime.IdeActivityRegistry.trackedAs
import com.codeforge.core.domain.runtime.IdeProgressKind
import com.codeforge.core.domain.runtime.IdeProgressRegistry
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Paketverwaltung über das Skript `codeforge-env` (APT-Repo samt `large-packages.txt`). */
@Singleton
class TermuxScriptPackageRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val catalogs: CatalogStore,
    private val catalogSync: CatalogSync,
    private val settings: SettingsRepository,
) : PackageRepository {

    /** dpkg/apt sperren ihre Datenbank: Aktionen laufen nacheinander. */
    private val lock = Mutex()

    // Ist Ubuntu eingerichtet, verwaltet der Paketmanager die Pakete des Ubuntu-Rootfs (apt mit dem Ubuntu-Archiv),
    // auch wenn das Terminal gerade Termux nutzt; Termux-Katalog und Termux-apt bleiben dann außen vor.
    private val ubuntu: Boolean get() = UbuntuEnvironment.isInstalled()

    override val distro: LinuxDistro get() = if (ubuntu) LinuxDistro.UBUNTU else LinuxDistro.TERMUX

    // Je Umgebung eine eigene Liste: Termux- und Ubuntu-Pakete heißen verschieden (openjdk-21 ↔ openjdk-21-jdk-headless).
    private val listCache get() =
        java.io.File(context.filesDir, if (ubuntu) "pkg-list-ubuntu.cache" else "pkg-list.cache")

    private fun prepare(): Result<Unit> = runCatching {
        if (ubuntu) {
            ScriptInstaller(context).installInto(UbuntuEnvironment.rootfs, guest = true)
        } else {
            check(TermuxEnvironment.isBootstrapInstalled()) { Res.string(R.string.common_termux_umgebung_ist_noch_nicht) }
            ScriptInstaller(context).install().getOrThrow()
        }
    }

    private fun start(args: String): Process {
        val script = "codeforge-env --machine $args"
        // Ubuntu: Login-Shell im Rootfs (PRoot), damit codeforge-env das Ubuntu-apt nutzt (CF_DISTRO=ubuntu).
        val spec = if (ubuntu) {
            UbuntuEnvironment.launchSpec(listOf(UBUNTU_BASH, "-lc", script), UbuntuEnvironment.GUEST_HOME)
        } else {
            TermuxEnvironment.shellScriptSpec(script)
        }
        return ProcessBuilder(spec.command)
            .directory(java.io.File(spec.workingDirectory))
            .redirectErrorStream(true)
            .apply { environment().putAll(spec.processEnv) }
            .start()
    }

    override suspend fun cachedPackages(): List<AptPackage>? = withContext(Dispatchers.IO) {
        val last = runCatching { PackagesCatalog.decode(listCache.readText()) }.getOrNull().orEmpty()
        // Ubuntu: nur der letzte Stand aus dem Rootfs; der Katalog des CodeForge-Repos gilt für Termux.
        if (ubuntu) return@withContext last.sortedBy { it.name }.takeIf { it.isNotEmpty() }
        catalogs.seed(CatalogStore.PACKAGES) { PackagesCatalog.bundled(context) }
        val listed = runCatching { PackagesCatalog.parse(catalogs.file(CatalogStore.PACKAGES).readText(), SdkManagerCatalog.arch()) }
            .getOrNull()
            .orEmpty()
        val known = last.mapTo(HashSet()) { it.name }
        (last + listed.filter { it.name !in known }).sortedBy { it.name }.takeIf { it.isNotEmpty() }
    }

    override suspend fun listPackages(): Result<List<AptPackage>> = withContext(Dispatchers.IO) {
        // Paketliste auf GitHub abgleichen (Intervall aus den Einstellungen) – für die nächste Sofortansicht.
        if (!ubuntu) {
            val code = runCatching { settings.appSettings.first().updates.packagesInterval }.getOrDefault(0)
            catalogSync.sync(CatalogStore.PACKAGES, PackagesCatalog.URL, CatalogInterval.fromCode(code), validate = PackagesCatalog::isValid)
        }
        runCatching {
            prepare().getOrThrow()
            val process = start("pkglist")
            val items = mutableListOf<AptPackage>()
            var failure: String? = null
            process.inputStream.bufferedReader().useLines { lines ->
                lines.forEach { raw ->
                    when (val l = SdkScriptProtocol.parse(raw)) {
                        is SdkScriptLine.Pkg -> items += AptPackage(
                            name = l.name, installedVersion = l.installed, availableVersion = l.available, sizeKib = l.sizeKib,
                            isLarge = 'L' in l.flags, hasUpdate = 'U' in l.flags, isProtected = 'P' in l.flags,
                            description = l.description,
                        )
                        is SdkScriptLine.Error -> failure = l.message
                        else -> Unit
                    }
                }
            }
            val exit = process.waitFor()
            if (exit != 0 && items.isEmpty()) error(failure ?: Res.string(R.string.terminal_engine_codeforge_env_list_endete_mit, exit))
            runCatching { listCache.writeText(PackagesCatalog.encode(items)) }
            items
        }
    }

    override fun install(name: String): Flow<PackageEvent> =
        action(name, "pkg '$name'", Res.string(R.string.common_installation_wartet), "apt install $name")

    override fun remove(name: String): Flow<PackageEvent> =
        action(name, "remove '$name'", Res.string(R.string.pkgmgr_entfernen_wartet), "apt remove $name")

    override fun refreshIndex(): Flow<PackageEvent> =
        action("update", "update", Res.string(R.string.pkgmgr_listen_wartet), "apt update", validate = false)

    override fun upgradeAll(): Flow<PackageEvent> =
        action("upgrade", "upgrade", Res.string(R.string.pkgmgr_upgrade_wartet), "apt upgrade", validate = false)

    // Jede Zeile von codeforge-env (auch die rohe apt-Ausgabe) geht ins Ausgabefenster.
    private fun action(name: String, args: String, waiting: String, title: String, validate: Boolean = true): Flow<PackageEvent> = flow {
        if (validate && !SdkScriptProtocol.isSafePackageName(name)) {
            emit(PackageEvent.Error(IllegalArgumentException(Res.string(R.string.terminal_engine_ungueltige_paket_id, name))))
            return@flow
        }
        val progressId = IdeProgressRegistry.begin(IdeProgressKind.INSTALL, title)
        var ok = false
        try {
            prepare().onFailure {
                ScriptOutputLog.error(progressId, it.message.orEmpty())
                emit(PackageEvent.Error(it))
                return@flow
            }
            emit(PackageEvent.Progress(0, waiting))
            lock.withLock { ok = run(name, args, progressId) }
        } finally {
            IdeProgressRegistry.end(progressId, failed = !ok)
        }
    }.flowOn(Dispatchers.IO).trackedAs("apt $name")

    private suspend fun FlowCollector<PackageEvent>.run(name: String, args: String, progressId: Long): Boolean {
        var failure: String? = null
        var succeeded = false
        try {
            val process = start(args)
            process.inputStream.bufferedReader().useLines { lines ->
                for (raw in lines) {
                    when (val l = ScriptOutputLog.line(progressId, raw)) {
                        is SdkScriptLine.Progress -> emit(PackageEvent.Progress(l.percent, l.message))
                        is SdkScriptLine.Ok -> succeeded = true
                        is SdkScriptLine.Error -> failure = l.message
                        else -> Unit
                    }
                }
            }
            val exit = process.waitFor()
            if (exit == 0 && succeeded) {
                emit(PackageEvent.Success(name))
                return true
            }
            val message = failure ?: Res.string(R.string.terminal_engine_codeforge_env_endete_mit_code, exit)
            if (failure == null) ScriptOutputLog.error(progressId, message)
            emit(PackageEvent.Error(RuntimeException(message)))
        } catch (e: Exception) {
            ScriptOutputLog.error(progressId, e.message ?: e.toString())
            emit(PackageEvent.Error(e))
        }
        return false
    }

    private companion object {
        const val UBUNTU_BASH = "/bin/bash"
    }
}
