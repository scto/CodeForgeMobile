package com.codeforge.core.domain.extension

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Die generierten Formatierer-/LSP-Plugins unter `plugins/tools/src` müssen mit den echten Parsern gültig sein. */
class ToolPluginsValidTest {
    private val src: File = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { File(it, "plugins/tools/src") }.first { it.isDirectory }

    private val manifests: Map<String, PluginManifest> = src.listFiles { f -> f.isDirectory }.orEmpty().associate { dir ->
        dir.name to PluginManifestParser.parse(File(dir, "plugin.json").readText()).getOrThrow()
    }

    @Test
    fun `alle Tool-Plugins sind gueltig, deklarativ und haben Publisher codeforge`() {
        assertEquals(61, manifests.size) // 44 + 8 Sprachpakete + Flutter SDK, Rust-Toolchain, Flutter Full, java-language-server, light-json-lsp, zls, Tailwind, Angular, marksman, graphql-lsp
        manifests.forEach { (dirName, m) ->
            assertEquals(dirName, m.id)
            assertEquals("codeforge", m.publisher)
            assertTrue(Regex("""com\.codeforge\.plugin\.[a-z0-9-]+\.(formatter|lsp|bundle|tool|feature)""").matches(m.id))
            val files = File(src, dirName).walkTopDown().filter { it.isFile }.map { it.relativeTo(File(src, dirName)).path }.toList()
            if (m.id.endsWith(".tool")) {
                // Werkzeuge führen Programme aus → im Store nicht erlaubt, nur Sideload
                assertTrue(dirName, DeclarativeOnly.violation(files, m)!!.contains("tools"))
                // Store-Kategorie „tool“: erlaubt, solange kein Plugin-Code/Native-Datei enthalten ist
                assertNull(dirName, DeclarativeOnly.violation(files, m, allowTools = true))
            } else {
                assertNull(dirName, DeclarativeOnly.violation(files, m))
            }
        }
    }

    @Test
    fun `Formatierer und Language Server verwenden keine Skripte oder Fremdpfade`() {
        val lsp = manifests.values.flatMap { it.contributes.lspServers }
        val fmt = manifests.values.flatMap { it.contributes.formatters }
        assertEquals(8, fmt.size)
        assertEquals(25, lsp.size)
        (lsp.map { it.command } + fmt.map { it.command }).forEach { c ->
            assertTrue(c.toString(), !c.first().startsWith("/") && !c.first().contains("sh -c"))
        }
        assertTrue(fmt.all { it.extensions.isNotEmpty() && it.timeoutSeconds in 1..120 })
        assertTrue(lsp.all { it.languages.isNotEmpty() })
    }

    @Test
    fun `Werkzeug-Plugins haben shell-Berechtigung, Skript und python als Voraussetzung`() {
        // Werkzeugketten aus TOOLCHAIN_PLUGINS (generate.py): Befehle direkt, Programm als Paket-Voraussetzung.
        val toolchains = setOf("flutter-sdk", "rust-toolchain", "shellcheck", "markdownlint", "yamllint", "ktlint", "cspell-de")
            .mapTo(HashSet()) { "com.codeforge.plugin.$it.tool" }
        val tools = manifests.values.filter { it.id.endsWith(".tool") && it.id !in toolchains }
        assertEquals(11, tools.size)
        tools.forEach { m ->
            assertTrue(m.id, PluginPermissions.SHELL in m.permissions)
            val dir = File(src, m.id)
            assertTrue(m.id, File(dir, "tool.py").isFile && File(dir, "common.py").isFile)
            m.contributes.tools.forEach { t ->
                assertTrue(t.command.first() == "python3" && t.command.any { it.endsWith("/tool.py") })
                assertTrue(t.timeoutSeconds in 1..900)
            }
            assertTrue(m.contributes.requires.any { it.name == "python" && it.check == "python3" })
        }
    }

    @Test
    fun `Formatierer und Language Server deklarieren erlaubte Voraussetzungen`() {
        val withRequires = manifests.values.filter { it.id.endsWith(".formatter") || it.id.endsWith(".lsp") }
        assertEquals(31, withRequires.size)
        withRequires.forEach { m ->
            assertTrue(m.id, m.contributes.requires.isNotEmpty())
            m.contributes.requires.forEach { assertTrue("${m.id}: ${it.name}", RequirementPolicy.isStoreAllowed(it)) }
        }
        // JVM-Server laden ihre Dateien als geprüften Download und nehmen JVM-Optionen an.
        val downloads = withRequires.filter { m -> m.contributes.requires.any { it.manager == RequirementManager.DOWNLOAD } }
        val servers = downloads.flatMap { it.contributes.lspServers }
        assertEquals(
            setOf("kotlin-language-server", "jdtls", "java-language-server", "lemminx", "kmp-lsp", "light-json-lsp", "zls"),
            servers.map { it.id }.toSet(),
        )
        assertEquals(setOf("kotlin-language-server", "jdtls", "java-language-server", "lemminx", "kmp-lsp"), servers.filter { it.acceptsJvmOptions }.map { it.id }.toSet())
        // Architektur-abhängige Downloads decken aarch64 und x86_64 ab.
        val kmp = downloads.single { m -> m.id.endsWith("kmp-lsp.lsp") }.contributes.requires
        assertEquals(setOf("aarch64", "x86_64"), kmp.mapNotNull { it.arch }.toSet())
        // Zig/ZLS als tar.xz von ziglang.org bzw. GitHub, je Architektur.
        val zls = downloads.single { m -> m.id.endsWith("zls.lsp") }.contributes.requires
        assertTrue(zls.all { it.archive == DownloadArchive.TAR_XZ })
        assertEquals(setOf("aarch64", "arm", "x86_64"), zls.mapNotNull { it.arch }.toSet())
    }

    @Test
    fun debuggerFeaturePlugin() {
        val m = manifests.getValue("com.codeforge.plugin.debugger.feature")
        assertEquals(listOf(AppFeature.DEBUGGER), m.contributes.features)
        assertTrue(m.permissions.isEmpty())
        assertEquals(listOf("features"), m.contributes.kinds())
        val active = ActiveContributions.of(listOf(m to "/plugins/debugger"))
        assertTrue(active.hasFeature(AppFeature.DEBUGGER))
        assertTrue(!ActiveContributions.EMPTY.hasFeature(AppFeature.DEBUGGER))
    }

    @Test
    fun unknownFeaturesIgnored() {
        val m = PluginManifestParser.parse(
            """
                {"id":"a.b.c","name":"x","version":"1.0.0","apiVersion":2,"publisher":"p",
                "contributes":{"features":["debugger","root-access","debugger"]}}
            """.trimIndent()
        ).getOrThrow()
        assertEquals(listOf(AppFeature.DEBUGGER), m.contributes.features)
    }

    @Test
    fun toolchainPlugins() {
        listOf("flutter-sdk" to "flutter", "rust-toolchain" to "rust").forEach { (name, pkg) ->
            val m = manifests.getValue("com.codeforge.plugin.$name.tool")
            assertTrue(PluginPermissions.SHELL in m.permissions)
            assertTrue(m.contributes.requires.any { it.name == pkg && RequirementPolicy.isStoreAllowed(it) })
            assertTrue(m.contributes.tools.size >= 5)
            m.contributes.tools.forEach { assertTrue(it.timeoutSeconds in 1..900) }
        }
    }

    @Test
    fun `Bundles verweisen nur auf vorhandene Plugins`() {
        val bundles = manifests.values.filter { it.id.endsWith(".bundle") }
        assertEquals(11, bundles.size) // 2 Sammel-Bundles + 8 Sprachpakete + Flutter Full
        val templates = File(src, "../../project-templates/src").listFiles().orEmpty().map { it.name }.toSet()
        bundles.forEach { b ->
            assertTrue(b.contributes.extensionPack.isNotEmpty())
            b.contributes.extensionPack.forEach {
                // Grammatiken/Snippets erzeugt plugins/content, Projektvorlagen plugins/project-templates
                assertTrue(it, it in manifests || it in templates || it.endsWith(".grammar") || it.endsWith(".snippets"))
            }
            b.contributes.extensionPackChoices.flatMap { it.options }.forEach { assertTrue(it, it in manifests) }
        }
    }

    @Test
    fun jvmPackChoices() {
        val c = manifests.getValue("com.codeforge.plugin.jvm-pack.bundle").contributes.extensionPackChoices
        assertEquals(listOf("java", "kotlin", "xml"), c.map { it.id })
        assertTrue("com.codeforge.plugin.java-language-server.lsp" in c[0].options)
        assertTrue("com.codeforge.plugin.kmp-lsp.lsp" in c[1].options)
        val jls = manifests.getValue("com.codeforge.plugin.java-language-server.lsp")
        assertTrue(jls.contributes.requires.all { RequirementPolicy.isStoreAllowed(it) })
    }
}
