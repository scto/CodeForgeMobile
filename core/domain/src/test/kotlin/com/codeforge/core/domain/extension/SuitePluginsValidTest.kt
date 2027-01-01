package com.codeforge.core.domain.extension

import com.codeforge.core.domain.extension.ide.CommandRun
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Die Sprach-Suiten (`plugins/tools/suites/manifests`, erzeugt von build_suites.py) müssen mit dem Parser gültig sein. */
class SuitePluginsValidTest {
    private val dir: File = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { File(it, "plugins/tools/suites/manifests") }
        .first { it.isDirectory }

    private val suites: List<PluginManifest> = dir.listFiles { f -> f.extension == "json" }.orEmpty().sortedBy { it.name }
        .map { PluginManifestParser.parse(it.readText()).getOrThrow() }

    @Test
    fun allSuitesComplete() {
        assertEquals(
            listOf(
                "aidl", "astro", "bash", "cpp", "css", "dart", "dockerfile", "flutter", "go", "gradle", "groovy", "html", "java", "json",
                "kotlin", "log", "lua", "markdown", "php", "properties", "protobuf", "python", "rust", "smali", "sql", "svelte", "toml",
                "typescript", "vue", "xml", "yaml", "zig",
            ),
            suites.map { it.id.removePrefix("com.codeforge.plugin.").removeSuffix("-suite") }
        )
        suites.forEach { m ->
            val c = m.contributes
            if (m.id in OWN_SERVER_SUITES) {
                ownServerSuiteComplete(m)
                return@forEach
            }
            assertEquals(m.id, 6, m.apiVersion)
            assertTrue(m.id, PluginPermissions.NATIVE in m.permissions)
            // Ein Sprachserver oder mehrere zur Wahl (whenSetting auf eine askOnInstall-Einstellung).
            assertTrue(m.id, c.lspServers.size == 1 || c.lspServers.all { it.whenSetting != null })
            // Suiten ohne gleichnamige Einzel-Plugins im Store (Smali) ersetzen nichts.
            assertTrue(m.id, c.provides.isNotEmpty() || m.id in NO_STORE_PARTS_SUITES)
            assertTrue(m.id, c.treeSitterGrammars.isNotEmpty())
            c.treeSitterGrammars.forEach { assertEquals(m.id, TreeSitterRules.ABIS, it.libraries.keys) }
            // Je Sprache: Tree-sitter, TextMate (eigener Scope) und Snippets (TSX nutzt die TypeScript-Snippets).
            val languages = c.treeSitterGrammars.map { it.languageId }
            assertEquals(m.id, languages, c.grammars.map { it.languageId })
            assertTrue(m.id, c.grammars.all { it.scopeName.endsWith(".suite") })
            assertEquals(m.id, languages - "typescriptreact", c.snippets.map { it.languageId })
            assertEquals(m.id, if (m.id in NO_FORMATTER_SUITES) 0 else 1, c.formatters.size)
            assertTrue(m.id, c.commands.size >= 3 && c.commands.all { it.run != null && it.keywords.isNotEmpty() })
            assertEquals(m.id, PluginSettingsGroup.LANGUAGES, c.settings?.group)
            // Lua bringt Sprachserver, Formatierer und Interpreter selbst mit – nichts nachzuladen.
            assertTrue(m.id, c.requires.isNotEmpty() || m.id == "com.codeforge.plugin.lua-suite")
            val layout = m.hasSettings
            assertEquals(m.id, SettingsLayoutType.LANGUAGE_SUITE, layout?.type)
            assertTrue(m.id, c.lspServers.any { it.id == layout?.lsp?.server })
            assertEquals(m.id, c.formatters.singleOrNull()?.id, layout?.formatter?.id)
            assertEquals(m.id, c.settings?.items.orEmpty().map { it.key }.toSet(), layout?.assignedSettings)
        }
    }

    // Suiten mit eigenem Sprachserver aus plugins/lsp/ (im Plugin): Tree-sitter + TextMate, Formatierung über den
    // Sprachserver (kein eigener Formatierer), nichts nachzuladen.
    private fun ownServerSuiteComplete(m: PluginManifest) {
        val c = m.contributes
        assertEquals(m.id, 6, m.apiVersion)
        assertTrue(m.id, PluginPermissions.NATIVE in m.permissions)
        val server = c.lspServers.single()
        assertTrue(m.id, "\${pluginDir}/bin/run.sh" in server.command)
        assertEquals(m.id, server.id, server.command.last())
        assertTrue(m.id, c.formatters.isEmpty() && c.requires.isEmpty())
        assertEquals(m.id, 1, c.grammars.size)
        assertEquals(m.id, c.grammars.map { it.languageId }, c.treeSitterGrammars.map { it.languageId })
        c.treeSitterGrammars.forEach { assertEquals(m.id, TreeSitterRules.ABIS, it.libraries.keys) }
        assertTrue(m.id, c.grammars.all { it.scopeName.endsWith(".suite") && it.languageId in server.languages })
        assertTrue(m.id, c.commands.size >= 3 && c.commands.all { it.run != null && it.keywords.isNotEmpty() })
        assertEquals(m.id, PluginSettingsGroup.LANGUAGES, c.settings?.group)
        val layout = m.hasSettings
        assertEquals(m.id, SettingsLayoutType.LANGUAGE_SUITE, layout?.type)
        assertEquals(m.id, server.id, layout?.lsp?.server)
        assertEquals(m.id, null, layout?.formatter)
        assertEquals(m.id, c.settings?.items.orEmpty().map { it.key }.toSet(), layout?.assignedSettings)
    }

    @Test
    fun cppSuiteCoversBothLanguages() {
        val cpp = suites.single { it.id.endsWith(".cpp-suite") }.contributes
        assertEquals(listOf("c", "cpp"), cpp.treeSitterGrammars.map { it.name })
        assertTrue(cpp.lspServers.single().languages.containsAll(listOf("c", "cpp")))
    }

    @Test
    fun jvmSuitesAskForServer() {
        listOf("kotlin" to setOf("kmp-lsp", "kotlin-language-server", "kotlin-lsp"), "java" to setOf("jdtls", "java-language-server")).forEach { (lang, ids) ->
            val c = suites.single { it.id.endsWith(".$lang-suite") }.contributes
            assertEquals(ids, c.lspServers.map { it.id }.toSet())
            val choice = c.settings!!.items.single { it.askOnInstall }
            assertEquals(ids, choice.options.map { it.value }.toSet())
            // Server-eigene Downloads hängen an der Wahl, gemeinsame (JDK) nicht.
            assertTrue(c.requires.filter { it.name in ids }.all { it.whenSetting?.startsWith("${choice.key}=") == true })
            assertTrue(c.requires.filter { it.name in ids }.isNotEmpty())
            assertTrue(c.lspServers.all { SettingCondition.parse(it.whenSetting!!)!!.value in ids })
        }
        // JetBrains Kotlin LSP: Download nur bei dieser Wahl und nur für arm64 (glibc-Laufzeit gibt es nur dort).
        val jb = suites.single { it.id.endsWith(".kotlin-suite") }.contributes.requires.single { it.name == "kotlin-lsp-jb" }
        assertEquals("lspServer=kotlin-lsp", jb.whenSetting)
        assertEquals("aarch64", jb.arch)
    }

    @Test
    fun flutterHasTemplatesAndSdk() {
        val flutter = suites.single { it.id.endsWith(".flutter-suite") }.contributes
        assertEquals(7, flutter.projectTemplates.size)
        assertTrue(flutter.projectTemplates.all { it.path.startsWith("templates/") })
        assertTrue(flutter.requires.any { it.name == "flutter" })
        assertTrue("com.codeforge.plugin.flutter-sdk.tool" in flutter.provides)
    }

    @Test
    fun terminalCommandsNeedShell() {
        suites.forEach { m ->
            val usesTerminal = m.contributes.commands.any { it.run?.command == CommandRun.TERMINAL }
            if (usesTerminal) assertTrue(m.id, PluginPermissions.SHELL in m.permissions)
        }
        assertNotNull(suites.firstOrNull { it.id.contains("dart") }?.contributes?.commands?.firstOrNull { it.run?.command == CommandRun.TERMINAL })
    }
}

// Ohne eigenen Formatierer: Dockerfile, PHP, Svelte und Astro formatieren über den Sprachserver
// (textDocument/formatting); für Groovy und Gradle gibt es keinen Formatierer, der über stdin/stdout arbeitet.
private val NO_FORMATTER_SUITES = listOf("astro", "dockerfile", "gradle", "groovy", "php", "smali", "svelte").map { "com.codeforge.plugin.$it-suite" }.toSet()

private val OWN_SERVER_SUITES = listOf("aidl", "log", "properties").map { "com.codeforge.plugin.$it-suite" }.toSet()

// Smali nutzt seit 1.8.0 den offiziellen smali-lsp (JAR, nachgeladen); im Store gibt es keine Smali-Einzel-Plugins.
private val NO_STORE_PARTS_SUITES = setOf("com.codeforge.plugin.smali-suite")
