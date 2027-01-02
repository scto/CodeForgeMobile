package com.codeforge.plugin.proguard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProguardRulesTest {
    private val sample = """
        # Modelle für Gson
        -keep class com.example.model.** { *; }
        -keepclassmembers,allowobfuscation class * {
            @com.google.gson.annotations.SerializedName <fields>;
        }
        # -dontwarn okio.**
        -keep class ** { *; }
        -dontobfuscate
        -keepattributes SourceFile,LineNumberTable
        # - Hinweis ohne Regel
    """.trimIndent()

    @Test
    fun parsesRulesBodiesAndDisabled() {
        val rules = ProguardRules.parse(sample)
        assertEquals(listOf("-keep", "-keepclassmembers", "-dontwarn", "-keep", "-dontobfuscate", "-keepattributes"), rules.map { it.directive })
        val members = rules[1]
        assertEquals(listOf("allowobfuscation"), members.modifiers)
        assertEquals("class *", members.spec)
        assertEquals(listOf("@com.google.gson.annotations.SerializedName <fields>;"), members.body)
        assertEquals(2, members.startLine)
        assertEquals(4, members.endLine)
        assertEquals("Modelle für Gson", rules[0].comment)
        assertEquals(listOf("*;"), rules[0].body)
        assertFalse(rules[2].enabled)
        assertEquals(RuleCategory.WARNINGS, rules[2].category)
    }

    @Test
    fun findsBroadAndGlobalSwitches() {
        val rules = ProguardRules.parse(sample)
        val f = ProguardRules.check(rules)
        assertTrue(f[3].orEmpty().any { it.level == FindingLevel.WARNING })
        assertTrue(f[4].orEmpty().any { it.level == FindingLevel.WARNING })
        assertTrue(f[0] == null)
    }

    @Test
    fun toggleCommentsAndRestores() {
        val rules = ProguardRules.parse(sample)
        val off = ProguardRules.toggle(sample, rules[1])
        val again = ProguardRules.parse(off)
        assertFalse(again[1].enabled)
        assertEquals(rules[1].body, again[1].body)
        val on = ProguardRules.toggle(off, again[1])
        assertEquals(sample, on)
    }

    @Test
    fun templatesAppendOnce() {
        val t = RuleTemplates.ALL.first { it.id == "parcelable" }
        val once = ProguardRules.appendTemplates("-dontwarn a.**\n", listOf(t))
        assertTrue(once.contains(RuleTemplates.marker(t)))
        assertEquals(once, ProguardRules.appendTemplates(once, listOf(t)))
        assertTrue("parcelable" in ProguardRules.presentTemplates(once))
    }

    @Test
    fun ruleFileNames() {
        assertTrue(RuleFiles.isRuleFile("proguard-rules.pro"))
        assertTrue(RuleFiles.isRuleFile("proguard-android.txt"))
        assertFalse(RuleFiles.isRuleFile("notes.txt"))
    }
}
