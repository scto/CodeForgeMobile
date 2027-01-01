package com.codeforge.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AptSourcesTest {

    @Test
    fun `parses bootstrap list`() {
        val text = "# The main termux repository:\ndeb https://scto.github.io/terminal-packages-codeforge/ stable main\n"
        val s = AptSources.parse(AptSources.MAIN_ID, text)!!
        assertEquals("Main", s.name)
        assertEquals(AptSources.MAIN_URL, s.url)
        assertEquals("stable", s.suite)
        assertEquals(listOf("main"), s.components)
        assertTrue(s.enabled)
        assertTrue(s.isMain)
        assertFalse(s.isFlat)
    }

    @Test
    fun `parses flat source`() {
        val text = "# CodeForge-Name: Meine Extras\n# deb [trusted=yes] https://example.org/repo ./\n"
        val s = AptSources.parse("meine-extras", text)!!
        assertEquals("Meine Extras", s.name)
        assertEquals("trusted=yes", s.options)
        assertEquals("./", s.suite)
        assertTrue(s.components.isEmpty())
        assertFalse(s.enabled)
        assertTrue(s.isFlat)
    }

    @Test
    fun `no deb line yields null`() {
        assertNull(AptSources.parse("x", "# nur ein Kommentar\n"))
    }

    @Test
    fun `render and parse round trip`() {
        val sources = AptSources.presets + AptSources.main +
            AptSource("own", "Eigene", "https://example.org/apt", "bookworm", listOf("main", "contrib"), false, "signed-by=/k.gpg")
        sources.forEach { s -> assertEquals(s, AptSources.parse(s.id, AptSources.render(s))) }
    }

    @Test
    fun `deb lines`() {
        assertEquals("deb ${AptSources.MAIN_URL} stable main", AptSources.debLine(AptSources.main))
        assertEquals(
            "deb https://github.com/scto/terminal-packages-codeforge/releases/download/apt-extras ./",
            AptSources.debLine(AptSources.presets.first()),
        )
        assertEquals(
            "deb [trusted=yes] https://e.org/x ./",
            AptSources.debLine(AptSource("x", "X", "https://e.org/x/", options = "trusted=yes", components = listOf("ignored"))),
        )
    }

    @Test
    fun validation() {
        val ok = AptSource("a", "A", "https://e.org/a")
        assertNull(AptSources.validate(ok))
        assertEquals(AptSourceError.NAME_EMPTY, AptSources.validate(ok.copy(name = " ")))
        assertEquals(AptSourceError.URL_INVALID, AptSources.validate(ok.copy(url = "e.org/a")))
        assertEquals(AptSourceError.URL_INVALID, AptSources.validate(ok.copy(url = "https://e.org/a b")))
        assertEquals(AptSourceError.SUITE_EMPTY, AptSources.validate(ok.copy(suite = "")))
        assertEquals(AptSourceError.COMPONENTS_REQUIRED, AptSources.validate(ok.copy(suite = "stable")))
        assertEquals(AptSourceError.OPTIONS_INVALID, AptSources.validate(ok.copy(options = "trusted=yes] deb x")))
        assertEquals(AptSourceError.ID_TAKEN, AptSources.validate(ok, setOf("a")))
    }

    @Test
    fun `ids from names`() {
        assertEquals("meine-tools", AptSources.idFor("Meine Tools!"))
        assertEquals("meine-tools-2", AptSources.idFor("Meine Tools", setOf("meine-tools")))
        assertEquals("main-2", AptSources.idFor("Main"))
        assertEquals("repo", AptSources.idFor("äöü"))
        assertTrue(AptSources.isValidId("codeforge-extras2"))
        assertFalse(AptSources.isValidId("../x"))
        assertEquals(listOf("main", "extras"), AptSources.splitComponents(" main,  extras "))
    }
}
