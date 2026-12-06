package com.codeforge.feature.debug

import android.content.ClipData
import com.codeforge.ui3.CfColors
import androidx.compose.material3.ButtonDefaults
import com.codeforge.ui3.CfSize
import androidx.compose.foundation.BorderStroke
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes

/** Reiter zum Auswerten von Ausdrücken. */
@Composable
fun EvaluateTab(
    state: DebugUiState,
    onIntent: (DebugUiIntent) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = state.evaluationExpression,
                onValueChange = { onIntent(DebugUiIntent.SetEvaluationExpression(it)) },
                modifier = Modifier.weight(1f),
                label = { Text(stringRes(R.string.debug_expression)) },
                placeholder = { Text(stringRes(R.string.debug_eval_placeholder)) },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                enabled = state.canStep && !state.isEvaluating
            )

            Spacer(modifier = Modifier.width(8.dp))

            Button(
                onClick = { onIntent(DebugUiIntent.Evaluate) },
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(containerColor = CfColors.brand, contentColor = CfColors.canvas),
                enabled = state.canStep && !state.isEvaluating && state.evaluationExpression.isNotBlank()
            ) {
                if (state.isEvaluating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = CfColors.canvas
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = stringRes(R.string.debug_eval_button),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringRes(R.string.debug_eval_button))
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (state.evaluationResult != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = CfColors.panel),
                border = BorderStroke(CfSize.Hairline, CfColors.border)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringRes(R.string.debug_eval_result),
                            style = MaterialTheme.typography.labelMedium,
                            color = CfColors.textSecondary
                        )

                        IconButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = ClipData.newPlainText("Evaluation Result", state.evaluationResult)
                                clipboard.setPrimaryClip(clip)
                                Toast.makeText(context, context.getString(R.string.debug_value_copied), Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = stringRes(R.string.debug_copy_value),
                                modifier = Modifier.size(14.dp),
                                tint = CfColors.textSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = state.evaluationResult,
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace,
                        color = CfColors.textSecondary
                    )
                }
            }
        }
    }
}
