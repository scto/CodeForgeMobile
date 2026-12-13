// Modul: :feature:onboarding
package com.codeforge.feature.onboarding

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.codeforge.core.resources.AppLocale
import com.codeforge.core.resources.R as CoreR
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfSize

/**
 * Sprachwahl als Pille („🌐 Deutsch ▾“) mit Liste der App-Sprachen. Ein Wechsel erzeugt die Activity neu; die
 * Einführung bleibt auf derselben Seite (Zustand im ViewModel).
 */
@Composable
fun LanguagePicker(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val current = remember { AppLocale.current(context) }
    val effective = remember { AppLocale.effective(context) }
    var open by remember { mutableStateOf(false) }
    val label = AppLocale.SUPPORTED.firstOrNull { it.tag == effective }?.nativeName ?: effective
    val title = stringRes(CoreR.string.onboarding_app_language)
    Box(modifier) {
        Surface(
            onClick = { open = true },
            shape = CircleShape,
            color = CfColors.elevated,
            border = BorderStroke(CfSize.Hairline, CfColors.brand.copy(alpha = 0.5f)),
            modifier = Modifier.semantics { contentDescription = "$title: $label" },
        ) {
            Row(Modifier.padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 8.dp))
                Icon(Icons.Filled.ArrowDropDown, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            LanguageItem(stringRes(CoreR.string.onboarding_language_system), selected = current.isEmpty()) {
                open = false
                context.findActivity()?.let { AppLocale.set(it, "") }
            }
            AppLocale.SUPPORTED.forEach { lang ->
                LanguageItem(lang.nativeName, selected = current == lang.tag) {
                    open = false
                    context.findActivity()?.let { AppLocale.set(it, lang.tag) }
                }
            }
        }
    }
}

@Composable
private fun LanguageItem(text: String, selected: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text) },
        onClick = onClick,
        trailingIcon = { if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = CfColors.brand) },
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
