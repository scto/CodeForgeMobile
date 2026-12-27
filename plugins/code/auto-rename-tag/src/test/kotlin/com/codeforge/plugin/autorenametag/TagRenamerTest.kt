package com.codeforge.plugin.autorenametag

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TagRenamerTest {
    private fun apply(old: String, new: String, html: Boolean = true): String? =
        TagRenamer.rename(old, new, html)?.let { new.replaceRange(it.start, it.end, it.newText) }

    @Test
    fun renamesClosingWhenOpeningChanges() {
        assertEquals("<divx></divx>", apply("<div></div>", "<divx></div>"))
        assertEquals("<span>a</span>", apply("<div>a</div>", "<span>a</div>"))
    }

    @Test
    fun renamesOpeningWhenClosingChanges() {
        assertEquals("<ab></ab>", apply("<a></a>", "<a></ab>"))
    }

    @Test
    fun handlesNestingAttributesAndAndroidLayouts() {
        val old = """<LinearLayout a="x>y"><TextView/><LinearLayout></LinearLayout></LinearLayout>"""
        val new = old.replaceFirst("<LinearLayout a", "<FrameLayout a")
        assertEquals(
            """<FrameLayout a="x>y"><TextView/><LinearLayout></LinearLayout></FrameLayout>""",
            apply(old, new, html = false),
        )
    }

    @Test
    fun ignoresAttributesVoidCommentsAndEmptyNames() {
        assertNull(TagRenamer.rename("<div></div>", "<div ></div>", true))
        assertNull(TagRenamer.rename("<br><p></p>", "<brx><p></p>", true))
        assertNull(TagRenamer.rename("<!-- <a> --><a></a>", "<!-- <ab> --><a></a>", true))
        assertNull(TagRenamer.rename("<a></a>", "<></a>", true))
        assertNull(TagRenamer.rename("<a>x</a>", "<a>xy</a>", true))
    }

    @Test
    fun pairsSkipUnmatched() {
        val tags = TagRenamer.tags("<a><b></a>", html = true)
        assertEquals(mapOf(0 to 2, 2 to 0), TagRenamer.pairs(tags))
    }
}
