package com.codeforge.feature.composepreview

import androidx.compose.runtime.Composer
import com.codeforge.core.domain.model.PreviewOptions
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class NamesProvider {
    val values: Sequence<String> = sequenceOf("Anna", "Ben", "Cleo", "Dan")
}

@Suppress("UNUSED_PARAMETER", "FunctionParameterNaming")
object FakeCompiled {
    // So sieht `@Composable fun Row(@PreviewParameter(...) name: String, count: Int = 1)` nach dem Compose-Compiler aus.
    @JvmStatic
    fun Row(name: String, count: Int, composer: Composer?, changed: Int, default: Int) = Unit
}

class PreviewParametersTest {
    @Test
    fun argumentsUseDefaults() {
        val method = FakeCompiled::class.java.getMethod(
            "Row", String::class.java, Integer.TYPE, Composer::class.java, Integer.TYPE, Integer.TYPE
        )
        val composer = Any()
        assertArrayEquals(arrayOf("Anna", 0, composer, 0, 0b10), PreviewParameters.arguments(method, "Anna", composer))
    }

    @Test
    fun providerValuesAreLimited() {
        val call = PreviewParameters.prepare(
            FakeCompiled::class.java, "Row", PreviewOptions(parameterProvider = "NamesProvider", parameterLimit = 2)
        )
        assertEquals(listOf("Anna", "Ben"), call.values)
        assertEquals("Row", call.method.name)
    }
}
