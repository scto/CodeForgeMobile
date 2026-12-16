package com.codeforge.plugin.svgtools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SvgTest {
    private val inkscape = """
        <?xml version="1.0"?>
        <!-- Erstellt mit Inkscape -->
        <svg xmlns="http://www.w3.org/2000/svg" xmlns:inkscape="http://www.inkscape.org/namespaces/inkscape"
             width="24.000000" height="24" viewBox="0 0 24 24" inkscape:version="1.3">
          <metadata><rdf:RDF/></metadata>
          <sodipodi:namedview id="nv" pagecolor="#fff"/>
          <path d="M 1.23456,2.5000 L 10.999999,-0.00001 Z" inkscape:label="p" fill="#000"/>
        </svg>
    """.trimIndent()

    @Test
    fun minifyRemovesEditorDataAndRounds() {
        val m = Svg.minify(inkscape)
        assertFalse(m.contains("inkscape") || m.contains("metadata") || m.contains("<!--") || m.contains("namedview"))
        assertTrue(m, m.contains("""d="M 1.235,2.5 L 11,0 Z""""))
        assertTrue(m.contains("""width="24""""))
        assertTrue(m.contains("><path"))
        assertEquals("1.2 -3", Svg.roundNumbers("1.23 -3.0", 1))
    }

    @Test
    fun prettyIndents() {
        val p = Svg.pretty("""<svg><g><title>Logo</title><path d="M0 0"/></g></svg>""")
        assertEquals("<svg>\n  <g>\n    <title>Logo</title>\n    <path d=\"M0 0\"/>\n  </g>\n</svg>\n", p)
    }
}
