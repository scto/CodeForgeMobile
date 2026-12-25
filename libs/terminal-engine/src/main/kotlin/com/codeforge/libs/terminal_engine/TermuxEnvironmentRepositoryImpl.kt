/**
 * Modul: :libs:terminal-engine
 * @author Thomas Schmid
 */
package com.codeforge.libs.terminal_engine

import android.content.Context
import com.codeforge.core.domain.model.SdkInstallEvent
import com.codeforge.core.domain.repository.LinuxDistro
import com.codeforge.core.domain.repository.TermuxEnvironmentRepository
import kotlinx.coroutines.flow.Flow
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Prüft und installiert die Termux-Umgebung (Bootstrap, SDK-Skript). */
@Singleton
class TermuxEnvironmentRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : TermuxEnvironmentRepository {

    override fun isBootstrapInstalled(): Boolean = TermuxEnvironment.isBootstrapInstalled()

    override fun isTermuxInstalled(): Boolean = TermuxEnvironment.isTermuxInstalled()

    override suspend fun installSdkScript(): Result<Unit> = withContext(Dispatchers.IO) {
        ScriptInstaller(context).install()
    }

    override fun sdkRootPath(): String =
        if (UbuntuEnvironment.active == LinuxDistro.UBUNTU) UbuntuEnvironment.GUEST_SDK else TermuxEnvironment.sdkRoot

    override fun activeDistro(): LinuxDistro = UbuntuEnvironment.active

    override fun setActiveDistro(distro: LinuxDistro) {
        UbuntuEnvironment.active = distro
    }

    override fun isUbuntuInstalled(): Boolean = UbuntuEnvironment.isInstalled()

    override fun installUbuntu(): Flow<SdkInstallEvent> = UbuntuInstaller(context).install()
}
