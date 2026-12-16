package com.codeforge.feature.agent

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfSpace

/** Antwort des Agenten als Markdown: Überschriften, Listen, Codeblöcke (mit Kopieren), Inline-Code, fett/kursiv, Links. */
@Composable
internal fun AgentMarkdownText(text: String, modifier: Modifier = Modifier) {
    val blocks = remember(text) { AgentMarkdown.parse(text) }
    SelectionContainer(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            blocks.forEach { block -> MdBlockView(block) }
        }
    }
}

@Composable
private fun MdBlockView(block: MdBlock) {
    val body = MaterialTheme.typography.bodyMedium
    when (block) {
        is MdBlock.Heading -> Text(
            inline(block.text),
            style = when (block.level) {
                1 -> MaterialTheme.typography.titleLarge
                2 -> MaterialTheme.typography.titleMedium
                else -> MaterialTheme.typography.titleSmall
            },
            color = CfColors.text,
        )
        is MdBlock.Paragraph -> Text(inline(block.text), style = body, color = CfColors.text)
        is MdBlock.ListItem -> Row(Modifier.padding(start = CfSpace.M * block.indent)) {
            Text(block.marker, style = body, color = CfColors.textSecondary, modifier = Modifier.width(CfSpace.L + CfSpace.S))
            Text(inline(block.text), style = body, color = CfColors.text)
        }
        is MdBlock.Quote -> Text(
            inline(block.text),
            style = body.copy(fontStyle = FontStyle.Italic),
            color = CfColors.textSecondary,
            modifier = Modifier.padding(start = CfSpace.M),
        )
        MdBlock.Rule -> HorizontalDivider(color = CfColors.border)
        is MdBlock.Code -> CodeBlock(block)
    }
}

@Composable
private fun CodeBlock(block: MdBlock.Code) {
    val clipboard = LocalClipboardManager.current
    Column(
        Modifier
            .fillMaxWidth()
            .background(CfColors.canvas, MaterialTheme.shapes.small),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = CfSpace.M), verticalAlignment = Alignment.CenterVertically) {
            Text(block.language.ifBlank { "code" }, style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary, modifier = Modifier.weight(1f))
            CfIconButton(Icons.Filled.ContentCopy, "Kopieren", { clipboard.setText(AnnotatedString(block.code)) })
        }
        Text(
            block.code,
            style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = MaterialTheme.typography.bodySmall.fontSize),
            color = CfColors.text,
            softWrap = false,
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(start = CfSpace.M, end = CfSpace.M, bottom = CfSpace.M),
        )
    }
}

@Composable
private fun inline(text: String): AnnotatedString {
    val codeBg = CfColors.canvas
    val link = CfColors.brand
    return remember(text, codeBg, link) { annotate(text, codeBg, link) }
}

private fun annotate(text: String, codeBg: Color, link: Color): AnnotatedString = buildAnnotatedString {
    AgentMarkdown.spans(text).forEach { s ->
        val url = s.link
        when {
            s.code -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg)) { append(s.text) }
            url != null -> withLink(LinkAnnotation.Url(url, TextLinkStyles(SpanStyle(color = link, textDecoration = TextDecoration.Underline)))) {
                append(s.text)
            }
            else -> withStyle(spanStyle(s)) { append(s.text) }
        }
    }
}

private fun spanStyle(s: MdSpan) = SpanStyle(
    fontWeight = if (s.bold) FontWeight.SemiBold else null,
    fontStyle = if (s.italic) FontStyle.Italic else null,
)
