/**
 * Modul: :feature:editor
 * @author Thomas Schmid
 */
package com.codeforge.feature.editor.xedit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.feature.editor.EditorController
import com.codeforge.feature.editor.EditorTextAction
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfRadius
import com.codeforge.ui3.CfSize
import com.codeforge.ui3.CfSpace

/**
 * Leiste über dem xedit-Editor, solange Text ausgewählt ist – wie das Textaktionsfenster von Sora: Kopieren,
 * Ausschneiden, Einfügen, Alles auswählen und die Aktionen der IDE (Kommentar, Quick-Fix, KI …).
 */
@Composable
internal fun XEditSelectionBar(
    actions: List<EditorTextAction>,
    controller: EditorController,
    onAction: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(CfRadius.Control)
    Row(
        modifier = modifier
            .padding(CfSpace.S)
            .background(CfColors.panel, shape)
            .border(CfSize.Hairline, CfColors.border, shape)
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CfIconButton(Icons.Filled.ContentCopy, stringRes(R.string.xedit_sel_copy), { controller.copy() })
        CfIconButton(Icons.Filled.ContentCut, stringRes(R.string.xedit_sel_cut), { controller.cut() })
        CfIconButton(Icons.Filled.ContentPaste, stringRes(R.string.xedit_sel_paste), { controller.paste() })
        CfIconButton(Icons.Filled.SelectAll, stringRes(R.string.xedit_sel_all), { controller.selectAll() })
        actions.forEach { action ->
            CfIconButton(ImageVector.vectorResource(action.icon), action.label, { onAction(action.id) })
        }
    }
}
