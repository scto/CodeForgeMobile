package com.codeforge.libs.lsp_client

import com.codeforge.core.domain.model.DiagnosticSeverity
import com.codeforge.core.domain.model.LspDiagnostic
import com.codeforge.core.domain.model.LspPosition
import com.codeforge.core.domain.model.LspRange
import org.junit.Assert.assertEquals
import org.junit.Test

class DiagnosticsMergerTest {

    private fun diag(line: Int, msg: String, sev: DiagnosticSeverity = DiagnosticSeverity.ERROR) =
        LspDiagnostic(LspRange(LspPosition(line, 0), LspPosition(line, 5)), sev, msg)

    @Test fun dropsUnconfirmedUnresolved() {
        val primary = listOf(diag(3, "Unused variable", DiagnosticSeverity.WARNING))
        val secondary = listOf(diag(1, "Unresolved reference: AppCompatActivity"), diag(7, "Unresolved reference: R"))
        assertEquals(primary, DiagnosticsMerger.merge(listOf(primary, secondary)))
    }

    @Test fun keepsConfirmedUnresolved() {
        val primary = listOf(diag(1, "Unresolved reference 'Foo'"))
        val secondary = listOf(diag(1, "Unresolved reference: Foo"))
        assertEquals(2, DiagnosticsMerger.merge(listOf(primary, secondary)).size)
    }

    @Test fun keepsOthersMergesDuplicates() {
        val primary = listOf(diag(2, "Type mismatch"))
        val secondary = listOf(diag(2, "Type mismatch"), diag(9, "Line too long", DiagnosticSeverity.INFORMATION))
        assertEquals(listOf(diag(2, "Type mismatch"), diag(9, "Line too long", DiagnosticSeverity.INFORMATION)), DiagnosticsMerger.merge(listOf(primary, secondary)))
    }

    @Test fun holdsBackWhilePrimarySilent() {
        val secondary = listOf(diag(1, "MainActivity cannot be resolved to a type"), diag(4, "Syntax error"))
        assertEquals(listOf(diag(4, "Syntax error")), DiagnosticsMerger.merge(listOf(emptyList(), secondary), primaryReported = false))
    }
}
