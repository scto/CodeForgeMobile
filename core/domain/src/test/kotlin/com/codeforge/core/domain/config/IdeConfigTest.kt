package com.codeforge.core.domain.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IdeConfigTest {
    private val settings = """
        {
          // Kommentar
          "plugins": { "p.fmt": { "style": "aosp", "maxLineLength": 120, } },
          /* Block */
          "tools": { "paths": { "java": "/opt/jdk/bin/java" }, "env": { "A": "1" }, "path": ["/x/bin"] },
          "editor": { "fontSize": 15 },
          "lsp": { "rust-analyzer": { "settings": { "rust-analyzer": { "cargo": { "features": ["a"] } } } } },
        }
    """.trimIndent()

    @Test
    fun parsesJsonc() {
        val c = IdeConfigParser.parseSettings(settings, "settings.json")
        assertEquals("aosp", c.plugins["p.fmt"]?.get("style"))
        assertEquals("120", c.plugins["p.fmt"]?.get("maxLineLength"))
        assertEquals("/opt/jdk/bin/java", c.toolPaths["java"])
        assertEquals(listOf("/x/bin"), c.extraPath)
        assertEquals("15", c.editor["fontSize"])
        assertTrue(c.errors.isEmpty())
    }

    @Test
    fun urlInStringIsKept() {
        val o = IdeConfigParser.parseObject("""{ "u": "https://a.b/c" } // x""")
        assertEquals("https://a.b/c", o?.get("u")?.toString()?.trim('"'))
    }

    @Test
    fun workspaceOverrides() {
        val global = IdeConfigParser.parseSettings(settings, "g")
        val ws = IdeConfigParser.parseSettings(
            """{"plugins":{"p.fmt":{"style":"google"}},"lsp":{"rust-analyzer":{"enabled":false,"settings":{"rust-analyzer":{"check":{"command":"clippy"}}}}}}""",
            "w",
        )
        val m = global.mergedWith(ws)
        assertEquals("google", m.plugins["p.fmt"]?.get("style"))
        assertEquals("120", m.plugins["p.fmt"]?.get("maxLineLength"))
        val ra = m.lspFor("rust-analyzer", null)
        assertEquals(false, ra?.enabled)
        assertTrue(ra!!.settings!!.contains("clippy") && ra.settings!!.contains("features"))
    }

    @Test
    fun configurationSection() {
        val s = """{"rust-analyzer":{"cargo":{"features":["a"]}},"java.format.enabled":false}"""
        assertEquals("""["a"]""", lspSettingsSection(s, "rust-analyzer.cargo.features").toString())
        assertEquals("false", lspSettingsSection(s, "java.format.enabled").toString())
        assertNull(lspSettingsSection(s, "fehlt"))
    }

    @Test
    fun migratesVsCode() {
        val vs = """
            {
              "editor.fontSize": 16,
              "editor.wordWrap": "on",
              "rust-analyzer.cargo.features": ["full"],
              "rust-analyzer.server.path": "/data/bin/rust-analyzer",
              "java.jdt.ls.java.home": "/jdk21",
              "dart.flutterSdkPath": "/opt/flutter",
              "workbench.colorTheme": "Dark+",
            }
        """.trimIndent()
        val r = VsCodeMigration.migrate(vs, currentSettings = """{"plugins":{"a":{"b":"c"}}}""")
        val s = IdeConfigParser.parseSettings(r.settingsJson, "s")
        assertEquals("16", s.editor["fontSize"])
        assertEquals("true", s.editor["wordWrap"])
        assertEquals("/jdk21", s.toolEnv["JAVA_HOME"])
        assertEquals("/opt/flutter", s.toolEnv["FLUTTER_ROOT"])
        assertEquals(listOf("/opt/flutter/bin"), s.extraPath)
        assertEquals("c", s.plugins["a"]?.get("b"))
        val l = IdeConfigParser.parseLsp(r.lspJson, "l").lsp["rust-analyzer"]
        assertEquals(listOf("/data/bin/rust-analyzer"), l?.command)
        assertTrue(l!!.settings!!.contains("full"))
        assertEquals(listOf("workbench.colorTheme"), r.unmapped)
        assertFalse("workbench.colorTheme" in r.mapped)
        assertTrue(r.settingsJson.contains("\"vscode\""))
    }

    @Test
    fun readsZedSettingsAsLspJson() {
        val zed = """
            {
              "languages": { "Kotlin": { "language_servers": ["kmp-lsp"], "format_on_save": "off" } },
              "lsp": {
                "kmp-lsp": {
                  "binary": { "path": "kmp-lsp", "arguments": ["--stdio"], "env": { "A": "1" } },
                  "initialization_options": { "indexingOptions": { "jarPaths": [] } }
                }
              }
            }
        """.trimIndent()
        val kmp = IdeConfigParser.parseLsp(zed, "lsp.json").lsp.getValue("kmp-lsp")
        assertEquals(listOf("kmp-lsp"), kmp.command)
        assertEquals(listOf("--stdio"), kmp.args)
        assertEquals(mapOf("A" to "1"), kmp.env)
        assertTrue(kmp.initializationOptions!!.contains("indexingOptions"))
    }

    @Test
    fun codeForgeKeysWinOverZedBinary() {
        val text = """{ "kmp-lsp": { "command": ["/x/kmp-lsp"], "binary": { "path": "kmp-lsp" } }, "lsp": { "binary": {} } }"""
        val lsp = IdeConfigParser.parseLsp(text, "lsp.json").lsp
        assertEquals(listOf("/x/kmp-lsp"), lsp.getValue("kmp-lsp").command)
        // Ein Server mit der ID „lsp“ bleibt ein Server, wenn die Datei kein Zed-Format ist.
        assertTrue("lsp" in lsp)
    }
}
