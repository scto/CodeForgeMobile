package com.codeforge.plugin.githubprs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubTest {
    @Test
    fun `parses remotes`() {
        assertEquals(RepoRef("scto", "CodeForgeMobile"), GitHub.parseRemote("git@github.com:scto/CodeForgeMobile.git"))
        assertEquals(RepoRef("a", "b.c"), GitHub.parseRemote("https://github.com/a/b.c"))
        assertEquals(RepoRef("o", "n"), GitHub.parseSlug(" o/n "))
    }

    @Test
    fun `issues endpoint drops pull requests`() {
        val json = """[{"number":1,"title":"Bug","state":"open","user":{"login":"x"},"labels":[{"name":"bug"}],"comments":2,"body":null},
            {"number":2,"title":"PR","state":"open","pull_request":{}}]"""
        val items = GitHub.parseItems(json, pulls = false)
        assertEquals(1, items.size)
        assertEquals(listOf("bug"), items[0].labels)
        assertEquals("", items[0].body)
    }

    @Test
    fun `merged pull request state`() {
        val pr = GitHub.parseItem("""{"number":5,"state":"closed","merged_at":"2026-01-01T00:00:00Z","head":{"ref":"feat","sha":"abc"}}""", pull = true)
        assertEquals("merged", pr.state)
        assertEquals("feat", pr.headRef)
    }

    @Test
    fun `summarises checks`() {
        val c = GitHub.parseChecks("""{"check_runs":[{"status":"completed","conclusion":"success"},{"status":"completed","conclusion":"failure"},{"status":"in_progress"}]}""")
        assertEquals(Checks(1, 1, 1), c)
        assertFalse(c.empty)
        assertTrue(Checks().empty)
    }

    @Test
    fun `relative time`() {
        val now = java.time.Instant.parse("2026-12-17T10:00:00Z").toEpochMilli()
        assertEquals("vor 2 h", GitHub.ago("2026-12-17T08:00:00Z", now))
        assertEquals("2026-01-01", GitHub.ago("2026-01-01T08:00:00Z", now))
    }
}
