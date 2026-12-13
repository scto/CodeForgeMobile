// Modul: :feature:agent
package com.codeforge.feature.agent

import android.content.Context
import android.content.res.AssetManager
import android.net.Uri
import com.codeforge.libs.agent.AgentSkill
import com.codeforge.libs.agent.ProjectContext
import com.codeforge.libs.agent.SkillInstallResult
import com.codeforge.libs.agent.SkillInstaller
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Skills der App für den KI-Agenten:
 * - mitgeliefert (Assets unter `agent-skills/`, z. B. Googles `agp-9-upgrade`), beim ersten Gebrauch nach
 *   `filesDir/agent-skills` entpackt (nach einem App-Update erneut), damit `use_skill` ihre Referenzdateien lesen kann;
 * - vom Nutzer installiert (`filesDir/agent-skills-user`, aus ZIP, `.skill`-Paket, `SKILL.md` oder URL).
 * Beide brauchen keine Projektfreigabe, weil der Nutzer sie selbst in die App geholt hat. Installierte Skills haben
 * Vorrang vor mitgelieferten gleichen Namens, Projekt-Skills wiederum vor beiden.
 */
@Singleton
class BuiltInAgentSkills @Inject constructor(@ApplicationContext private val context: Context) {

    @Volatile private var cached: List<AgentSkill>? = null

    private val installer = SkillInstaller(File(context.filesDir, USER_DIR))

    /** Mitgelieferte und installierte Skills (blockierend, daher auf einem IO-Thread aufrufen). */
    fun skills(): List<AgentSkill> {
        val user = userSkills()
        val names = user.mapTo(HashSet()) { it.name }
        return user + builtIn().filter { it.name !in names }
    }

    /** Nur die mitgelieferten Skills. */
    fun builtIn(): List<AgentSkill> = cached ?: synchronized(this) {
        cached ?: runCatching { load() }.getOrDefault(emptyList()).also { cached = it }
    }

    /** Nur die vom Nutzer installierten Skills. */
    fun userSkills(): List<AgentSkill> = runCatching { installer.installed() }.getOrDefault(emptyList())

    /** Installiert aus einer gewählten Datei (ZIP, `.skill` oder `SKILL.md`). */
    fun installFromUri(uri: Uri): SkillInstallResult = runCatching {
        val bytes = context.contentResolver.openInputStream(uri)?.use { readLimited(it) }
            ?: return SkillInstallResult.Failed("Datei konnte nicht geöffnet werden.")
        installer.installBytes(bytes)
    }.getOrElse { SkillInstallResult.Failed(it.message ?: it.javaClass.simpleName) }

    /**
     * Installiert von einer Adresse (ZIP oder `SKILL.md`). GitHub-Ansichten (`…/blob/…`) werden auf die Rohdatei
     * umgestellt. Nur HTTPS.
     */
    fun installFromUrl(address: String): SkillInstallResult = runCatching {
        val url = rawUrl(address.trim())
        if (!url.startsWith("https://")) return SkillInstallResult.Failed("Nur HTTPS-Adressen werden unterstützt.")
        val conn = (URI.create(url).toURL().openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            instanceFollowRedirects = true
        }
        try {
            if (conn.responseCode !in 200..299) return SkillInstallResult.Failed("Download fehlgeschlagen (HTTP ${conn.responseCode}).")
            installer.installBytes(conn.inputStream.use { readLimited(it) })
        } finally {
            conn.disconnect()
        }
    }.getOrElse { SkillInstallResult.Failed(it.message ?: it.javaClass.simpleName) }

    /** Entfernt einen installierten Skill. */
    fun remove(name: String): Boolean = installer.remove(name)

    private fun load(): List<AgentSkill> {
        val target = File(context.filesDir, ASSET_DIR)
        val stamp = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime.toString()
        }.getOrDefault("0")
        val marker = File(target, ".stamp")
        if (marker.takeIf { it.isFile }?.readText() != stamp) {
            target.deleteRecursively()
            copyAssets(context.assets, ASSET_DIR, target)
            marker.writeText(stamp)
        }
        return ProjectContext.loadSkills(target)
    }

    private companion object {
        const val ASSET_DIR = "agent-skills"
        const val USER_DIR = "agent-skills-user"
        const val TIMEOUT_MS = 20_000
        const val MAX_DOWNLOAD = 8 * 1024 * 1024

        fun readLimited(input: InputStream): ByteArray {
            val out = ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
                require(out.size() <= MAX_DOWNLOAD) { "Datei ist zu groß (max. 8 MB)." }
            }
            return out.toByteArray()
        }

        // github.com/<o>/<r>/blob/<ref>/<pfad> → raw.githubusercontent.com/<o>/<r>/<ref>/<pfad>
        fun rawUrl(url: String): String {
            val m = Regex("^https://github\\.com/([^/]+)/([^/]+)/blob/(.+)$").find(url) ?: return url
            val (owner, repo, rest) = m.destructured
            return "https://raw.githubusercontent.com/$owner/$repo/$rest"
        }

        // Kopiert einen Asset-Ordner rekursiv (list() liefert für Dateien ein leeres Array).
        fun copyAssets(assets: AssetManager, path: String, dest: File) {
            val children = assets.list(path).orEmpty()
            if (children.isEmpty()) {
                dest.parentFile?.mkdirs()
                assets.open(path).use { input -> dest.outputStream().use { input.copyTo(it) } }
                return
            }
            dest.mkdirs()
            children.forEach { copyAssets(assets, "$path/$it", File(dest, it)) }
        }
    }
}
