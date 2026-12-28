package {{packageName}}

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TodoScannerTest {
    private val lines = listOf("fun a() = 1 // TODO aufräumen", "val b = 2", "// FIXME Absturz bei null")

    @Test
    fun findsTodosWithLineNumbers() {
        val found = TodoScanner.find("A.kt", lines)
        assertEquals(listOf(1, 3), found.map { it.line })
        assertEquals("TODO aufräumen", found[0].text)
        assertTrue(found[1].fixme)
    }

    @Test
    fun filtersIgnoringCase() {
        val found = TodoScanner.find("A.kt", lines)
        assertEquals(1, TodoScanner.filter(found, "absturz").size)
        assertEquals(2, TodoScanner.filter(found, " ").size)
    }
}
