package com.codeforge.plugin.plantumlpreview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlantUmlTest {
    @Test
    fun encodeRoundTripAndAlphabet() {
        val text = "@startuml\nBob -> Alice : hallo ä\n@enduml"
        val code = PlantUml.encode(text)
        assertTrue(code.all { it.isLetterOrDigit() || it == '-' || it == '_' })
        assertEquals(text, PlantUml.decode(code))
        assertTrue(PlantUml.svgUrl("https://s/plantuml/", text).startsWith("https://s/plantuml/svg/"))
    }

    @Test
    fun findsDiagrams() {
        val md = "# T\n```plantuml\nA -> B\n```\ntext\n@startuml\nX -> Y\n@enduml\n@startmindmap\n* a\n@endmindmap"
        val d = PlantUml.diagrams(md, markdown = true)
        assertEquals(3, d.size)
        assertEquals("@startuml\nA -> B\n@enduml", d.last())
        assertEquals(listOf("@startuml\nA -> B\n@enduml"), PlantUml.diagrams("A -> B", markdown = false))
        assertTrue(PlantUml.diagrams("nur text", markdown = true).isEmpty())
    }
}
