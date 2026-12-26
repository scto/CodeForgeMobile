package com.codeforge.libs.agent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SkillSourcesTest {
    @Test
    fun recognizesRepositories() {
        val gh = SkillSources.repoArchive("https://github.com/anthropics/skills")!!
        assertEquals(listOf("https://github.com/anthropics/skills/archive/HEAD.zip"), gh.urls)
        val tree = SkillSources.repoArchive("https://github.com/o/r/tree/dev/skills/pdf")!!
        assertEquals(listOf("https://github.com/o/r/archive/dev.zip"), tree.urls)
        assertEquals(listOf("skills/pdf"), tree.subPaths)
        val gl = SkillSources.repoArchive("https://gitlab.com/group/sub/repo.git")!!
        assertEquals("https://gitlab.com/group/sub/repo/-/archive/HEAD/repo-HEAD.zip", gl.urls.first())
        val cb = SkillSources.repoArchive("https://codeberg.org/o/r")!!
        assertEquals("https://codeberg.org/o/r/archive/main.zip", cb.urls.first())
        assertNull(SkillSources.repoArchive("https://example.com/a/skills.zip"))
        assertNull(SkillSources.repoArchive("https://raw.githubusercontent.com/o/r/main/SKILL.md"))
        assertNull(SkillSources.repoArchive("http://github.com/o/r"))
    }

    @Test
    fun plansMarketplace() {
        val text = """
            { "name": "m", "plugins": [
              { "name": "docs", "source": "./plugins/docs" },
              { "name": "pdf", "source": "./plugins/pdf" },
              { "name": "ext", "source": { "source": "github", "repo": "acme/tools" } },
              { "name": "git", "source": { "source": "url", "url": "https://gitlab.com/a/b.git" } },
              { "name": "odd", "source": { "source": "npm", "package": "x" } }
            ] }
        """.trimIndent()
        assertTrue(SkillSources.isManifest(text))
        val base = SkillSources.manifestBase("https://raw.githubusercontent.com/o/r/main/.claude-plugin/marketplace.json")!!
        assertEquals("", base.dir)
        val plan = SkillSources.plan(text, base)
        assertEquals(3, plan.downloads.size)
        assertEquals(listOf("plugins/docs", "plugins/pdf"), plan.downloads.first().subPaths)
        assertEquals(listOf("https://github.com/acme/tools/archive/HEAD.zip"), plan.downloads[1].urls)
        assertEquals(1, plan.skipped.size)
        // Ohne Bezug: relative Quellen werden übersprungen.
        assertEquals(3, SkillSources.plan(text, null).skipped.size)
    }

    @Test
    fun plansPluginJson() {
        val base = SkillSources.manifestBase("https://raw.githubusercontent.com/o/r/v1/plugins/x/.claude-plugin/plugin.json")!!
        assertEquals("plugins/x", base.dir)
        val plan = SkillSources.plan("""{ "name": "x", "skills": ["./skills/a", "./skills/b"] }""", base)
        assertEquals(listOf("plugins/x/skills/a", "plugins/x/skills/b"), plan.downloads.single().subPaths)
        assertEquals(listOf("https://github.com/o/r/archive/v1.zip"), plan.downloads.single().urls)
    }
}
