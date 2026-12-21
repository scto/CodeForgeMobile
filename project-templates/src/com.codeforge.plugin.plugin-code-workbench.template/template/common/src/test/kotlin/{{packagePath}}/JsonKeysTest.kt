package {{packageName}}

import org.junit.Assert.assertEquals
import org.junit.Test

class JsonKeysTest {
    @Test
    fun countsKeysNotValues() = assertEquals(3, JsonKeys.count("""{"a": "x:y", "b": {"c": 1}}"""))

    @Test
    fun handlesEscapes() = assertEquals(1, JsonKeys.count("""{"a\"b": "c"}"""))
}
