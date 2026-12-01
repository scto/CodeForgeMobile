package com.codeforge.core.common.io

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CatalogStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun dueAndEtag() {
        var now = 1_000L
        val store = CatalogStore(tmp.root, { now })
        assertTrue(store.isDue("a.json", CatalogInterval.DAILY))
        store.markChecked("a.json", """W/"x"""")
        assertFalse(store.isDue("a.json", CatalogInterval.DAILY))
        assertTrue(store.isDue("a.json", CatalogInterval.ON_START))
        assertFalse(store.isDue("a.json", CatalogInterval.MANUAL))
        now += 25L * 60 * 60 * 1000
        assertTrue(store.isDue("a.json", CatalogInterval.DAILY))
        assertEquals("""W/"x"""", CatalogStore(tmp.root, { now }).etag("a.json"))
    }

    @Test
    fun seedKeepsFile() {
        val store = CatalogStore(tmp.root, { 0L })
        store.seed("s.json") { "eins" }
        store.seed("s.json") { "zwei" }
        assertEquals("eins", store.file("s.json").readText())
        assertEquals(CatalogInterval.DAILY, CatalogInterval.fromCode(0))
    }
}
