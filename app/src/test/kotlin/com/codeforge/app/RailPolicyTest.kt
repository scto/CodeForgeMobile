package com.codeforge.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RailPolicyTest {
    private val arranged = listOf("files", "search", "agent", "git", "modules", "layouts", "assets", "plugins", "p/todos", "p/graph", "p/map", "p/hist")
        .map { RailEntry(it) }

    @Test
    fun keepsCoreOnRail() {
        val split = RailPolicy.split(arranged, emptySet(), null)
        assertEquals(listOf("files", "search", "agent", "git", "plugins"), split.rail.map { it.id })
        assertEquals(listOf("modules", "layouts", "assets", "p/todos", "p/graph", "p/map", "p/hist"), split.more.map { it.id })
    }

    @Test
    fun addsAtMostThreePins() {
        val split = RailPolicy.split(arranged, setOf("p/hist", "modules", "p/graph", "p/map"), null)
        assertEquals(listOf("files", "search", "agent", "git", "modules", "plugins", "p/graph", "p/map"), split.rail.map { it.id })
    }

    @Test
    fun respectsExplicitRail() {
        val split = RailPolicy.split(arranged, emptySet(), listOf("layouts"))
        assertEquals(true, split.rail.any { it.id == "layouts" })
    }

    @Test
    fun toggleRespectsLimit() {
        assertEquals(setOf("a"), RailPolicy.toggle(emptySet(), "a"))
        assertEquals(emptySet<String>(), RailPolicy.toggle(setOf("a"), "a"))
        assertNull(RailPolicy.toggle(setOf("a", "b", "c"), "d"))
    }
}
