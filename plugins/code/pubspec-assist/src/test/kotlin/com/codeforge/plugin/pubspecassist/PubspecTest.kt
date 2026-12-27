package com.codeforge.plugin.pubspecassist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PubspecTest {
    private val yaml = """
        name: app
        environment:
          sdk: ^3.5.0

        dependencies:
          flutter:
            sdk: flutter
          http: ^1.1.0

        dev_dependencies:
          flutter_test:
            sdk: flutter

        flutter:
          uses-material-design: true
    """.trimIndent()

    @Test
    fun addsIntoSectionKeepsRest() {
        val out = Pubspec.add(yaml, "dio", "5.7.0")
        assertTrue(out, out.contains("  http: ^1.1.0\n  dio: ^5.7.0\n\ndev_dependencies:"))
        val dev = Pubspec.add(yaml, "mocktail", "1.0.4", "dev_dependencies")
        assertTrue(dev, dev.contains("    sdk: flutter\n  mocktail: ^1.0.4\n\nflutter:"))
        assertTrue(Pubspec.isFlutter(yaml))
    }

    @Test
    fun updatesExistingAndCreatesSection() {
        assertTrue(Pubspec.add(yaml, "http", "1.2.2").contains("  http: ^1.2.2\n"))
        val noFlutterChange = Pubspec.add(yaml, "flutter", "9.9.9")
        assertEquals(yaml, noFlutterChange)
        val fresh = Pubspec.add("name: cli\n", "args", "2.6.0")
        assertEquals("name: cli\n\ndependencies:\n  args: ^2.6.0\n", fresh)
    }

    @Test
    fun parsesApi() {
        assertEquals(listOf("http", "dio"), Pubspec.parseSearch("""{"packages":[{"package":"http"},{"package":"dio"},{"package":"Bad-Name"}]}"""))
        val p = Pubspec.parsePackage("""{"name":"http","latest":{"version":"1.2.2","pubspec":{"description":"A composable,\n multi-platform API."}}}""")
        assertEquals(PubPackage("http", "1.2.2", "A composable, multi-platform API."), p)
        assertEquals(8000, Pubspec.withScore(p, """{"likeCount":8000,"grantedPoints":160,"downloadCount30Days":5}""").likes)
    }
}
