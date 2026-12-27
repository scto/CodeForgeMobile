// Modul: :feature:settings
package com.codeforge.feature.settings.update

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.Immutable
import com.codeforge.core.common.io.CatalogInterval
import com.codeforge.core.common.io.CatalogStore
import com.codeforge.core.common.io.CatalogSync
import com.codeforge.core.common.io.CatalogSyncResult
import com.codeforge.core.datastore.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/** Neue App-Version laut `update.json` im App-Repo. */
@Immutable
data class AppUpdateInfo(
    val versionCode: Long,
    val versionName: String,
    val apkUrl: String,
    val sha256: String,
    val size: Long,
    val changes: String,
    val prerelease: Boolean = false,
)

/** Wahl zwischen stabiler Version und Vorabversion aus `update.json` (Schema 2: `channels.prerelease`). */
object AppUpdateChannels {
    /** Kanal der Vorabversionen in `update.json`. */
    const val PRERELEASE = "prerelease"

    /** Die neuere von [stable] und – nur mit [includePrereleases] – [prerelease]; `null`, wenn keine gültig ist. */
    fun pick(stable: AppUpdateInfo?, prerelease: AppUpdateInfo?, includePrereleases: Boolean): AppUpdateInfo? {
        val pre = prerelease?.takeIf { includePrereleases }
        return when {
            stable == null -> pre
            pre == null -> stable
            pre.versionCode > stable.versionCode -> pre
            else -> stable
        }
    }
}

/** Ergebnis einer Prüfung. */
enum class AppUpdateCheck {
    /** Neue Version gefunden ([AppUpdateRepository.available]). */
    AVAILABLE,

    /** Installierte Version ist aktuell. */
    UP_TO_DATE,

    /** Debug-Build: andere Signatur, Updates nicht möglich. */
    DEBUG_BUILD,

    /** Nicht fällig (Intervall) oder nur manuell. */
    SKIPPED,

    /** Netz- oder Formatfehler. */
    FAILED,
}

/**
 * Prüft `update.json` (scto/CodeForgeMobile, schreibt der Release-Workflow; Vorabversionen unter `channels.prerelease`,
 * nur mit Einstellung „Vorabversionen anbieten“) gegen die installierte Version. Gespeichert in `files/catalogs/update.json`; Intervall und übersprungene Version aus den Einstellungen.
 */
@Singleton
class AppUpdateRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val catalogs: CatalogStore,
    private val sync: CatalogSync,
    private val settings: SettingsRepository,
) {
    private val _available = MutableStateFlow<AppUpdateInfo?>(null)

    /** Gefundene neuere Version (bis sie installiert, verschoben oder übersprungen wird). */
    val available: StateFlow<AppUpdateInfo?> = _available.asStateFlow()

    /** Ob dies ein Debug-Build ist (andere Signatur als die Releases). */
    val isDebugBuild: Boolean get() = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

    /** Installierte versionCode. */
    val installedVersionCode: Long get() = runCatching {
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
        info.longVersionCode
    }.getOrDefault(0L)

    /**
     * Prüft auf eine neue Version. Ohne [force] nur, wenn das Intervall abgelaufen ist; eine übersprungene Version
     * meldet nur die manuelle Prüfung.
     */
    suspend fun check(force: Boolean): AppUpdateCheck = withContext(Dispatchers.IO) {
        if (isDebugBuild) return@withContext AppUpdateCheck.DEBUG_BUILD
        val updates = runCatching { settings.appSettings.first().updates }.getOrNull()
        val interval = CatalogInterval.fromCode(updates?.appInterval ?: 0)
        val includePre = updates?.includePrereleases == true
        val r = sync.sync(CatalogStore.APP_UPDATE, URL, interval, force, validate = { parse(it, includePrereleases = true) != null })
        if (r == CatalogSyncResult.SKIPPED) return@withContext AppUpdateCheck.SKIPPED
        val info = runCatching { parse(catalogs.file(CatalogStore.APP_UPDATE).readText(), includePre) }.getOrNull()
            ?: return@withContext AppUpdateCheck.FAILED.takeIf { r == CatalogSyncResult.FAILED } ?: AppUpdateCheck.UP_TO_DATE
        val skipped = updates?.skippedVersionCode?.toLong() ?: 0L
        val newer = info.versionCode > installedVersionCode && (force || info.versionCode != skipped)
        _available.value = info.takeIf { newer }
        if (newer) AppUpdateCheck.AVAILABLE else AppUpdateCheck.UP_TO_DATE
    }

    /** Blendet den Hinweis bis zur nächsten Prüfung aus. */
    fun dismiss() {
        _available.value = null
    }

    /** „Diese Version überspringen“. */
    suspend fun skip(info: AppUpdateInfo) {
        settings.updateUpdates { it.toBuilder().setSkippedVersionCode(info.versionCode.toInt()).build() }
        dismiss()
    }

    private fun parse(body: String, includePrereleases: Boolean): AppUpdateInfo? = runCatching {
        val o = JSONObject(body)
        val pre = o.optJSONObject("channels")?.optJSONObject(AppUpdateChannels.PRERELEASE)?.let { entry(it, prerelease = true) }
        AppUpdateChannels.pick(entry(o, prerelease = false), pre, includePrereleases)
    }.getOrNull()

    // Ein Eintrag (stabil oben in update.json oder ein Kanal); ungültig → null.
    private fun entry(o: JSONObject, prerelease: Boolean): AppUpdateInfo? = runCatching {
        val url = o.getString("apkUrl").takeIf { it.startsWith("https://") } ?: return null
        val sha = o.getString("sha256").lowercase(Locale.ROOT).takeIf { SHA.matches(it) } ?: return null
        val changes = o.optJSONObject("changes")
        val lang = if (Locale.getDefault().language == "de") "de" else "en"
        AppUpdateInfo(
            versionCode = o.getLong("versionCode"),
            versionName = o.getString("versionName"),
            apkUrl = url,
            sha256 = sha,
            size = o.optLong("size"),
            changes = changes?.optString(lang)?.ifBlank { changes.optString("de") }.orEmpty(),
            prerelease = prerelease,
        )
    }.getOrNull()

    private companion object {
        const val URL = "https://raw.githubusercontent.com/scto/CodeForgeMobile/main/update.json"
        val SHA = Regex("[0-9a-f]{64}")
    }
}
