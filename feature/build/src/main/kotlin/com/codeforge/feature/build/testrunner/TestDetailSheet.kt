// Modul: :feature:build
package com.codeforge.feature.build.testrunner

import com.codeforge.core.domain.runtime.OutputPane
import com.codeforge.core.ui.paneColor
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import com.codeforge.core.domain.runtime.OutputLevel
import com.codeforge.core.ui.highlightedOutputBlock
import com.codeforge.ui3.CfColors
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codeforge.core.domain.model.StackFrame
import com.codeforge.core.domain.model.TestCaseResult
import com.codeforge.core.domain.model.TestStatus
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import java.util.Locale

/** Sheet mit Details zu einem Testfall. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TestDetailSheet(
    testCase: TestCaseResult,
    onDismiss: () -> Unit,
    onStackFrameClick: (StackFrame) -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var isStdoutExpanded by remember { mutableStateOf(false) }
    var isStderrExpanded by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 32.dp)
        ) {
            // Header: Status, Name, Close button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val (statusIcon, statusColor) = when (testCase.status) {
                    TestStatus.PASSED -> Icons.Default.CheckCircle to paneColor(OutputPane.TESTS, CfColors.success)
                    TestStatus.FAILED -> Icons.Default.Cancel to paneColor(OutputPane.TESTS, CfColors.error)
                    TestStatus.ERROR -> Icons.Default.Error to paneColor(OutputPane.TESTS, CfColors.error)
                    TestStatus.SKIPPED -> Icons.AutoMirrored.Filled.Help to CfColors.textSecondary
                }

                Icon(
                    imageVector = statusIcon,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(28.dp)
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = testCase.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = testCase.className,
                        style = MaterialTheme.typography.bodySmall,
                        color = CfColors.textSecondary
                    )
                }

                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = null
                    )
                }
            }

            // Duration & Status text
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = CfColors.elevated,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    val statusText = when (testCase.status) {
                        TestStatus.PASSED -> stringRes(R.string.test_runner_status_bestanden)
                        TestStatus.FAILED -> stringRes(R.string.test_runner_status_fehlgeschlagen)
                        TestStatus.ERROR -> stringRes(R.string.test_runner_status_fehler)
                        TestStatus.SKIPPED -> stringRes(R.string.test_runner_status_uebersprungen)
                    }
                    Text(
                        text = statusText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Surface(
                    color = CfColors.elevated,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    val durationText = String.format(Locale.US, "%.3fs", testCase.durationSeconds)
                    Text(
                        text = stringRes(R.string.test_runner_dauer, durationText),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            // Failure Details
            val failure = testCase.failureDetail
            if (failure != null) {
                // Failure Message
                val failMsg = failure.message
                if (!failMsg.isNullOrBlank()) {
                    Text(
                        text = stringRes(R.string.test_runner_details_titel),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = paneColor(OutputPane.TESTS, CfColors.error),
                        modifier = Modifier.padding(bottom = 4.dp)
                    )

                    Surface(
                        color = paneColor(OutputPane.TESTS, CfColors.error).copy(alpha = 0.12f).copy(alpha = 0.4f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = failMsg,
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                // Comparison diff (expected vs actual)
                val expectedVal = failure.expected
                val actualVal = failure.actual
                if (failure.isComparisonFailure && expectedVal != null && actualVal != null) {
                    Text(
                        text = stringRes(R.string.test_runner_erwartet),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = paneColor(OutputPane.TESTS, CfColors.success).copy(alpha = 0.12f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Text(
                            text = expectedVal,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = paneColor(OutputPane.TESTS, CfColors.success),
                            modifier = Modifier.padding(8.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = stringRes(R.string.test_runner_tatsaechlich),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = paneColor(OutputPane.TESTS, CfColors.error).copy(alpha = 0.12f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Text(
                            text = actualVal,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = paneColor(OutputPane.TESTS, CfColors.error),
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                // Stacktrace
                Text(
                    text = stringRes(R.string.test_runner_stacktrace),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 4.dp)
                )

                Surface(
                    color = CfColors.elevated.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        if (failure.stackFrames.isNotEmpty()) {
                            for (frame in failure.stackFrames) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(4.dp))
                                        .clickable { onStackFrameClick(frame) }
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = stringRes(R.string.test_runner_ausfuehren_tooltip),
                                        tint = paneColor(OutputPane.TESTS, CfColors.brand),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "${frame.className}.${frame.methodName}(${frame.fileName}:${frame.lineNumber})",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                        fontFamily = FontFamily.Monospace,
                                        color = paneColor(OutputPane.TESTS, CfColors.brand),
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = highlightedOutputBlock(failure.stackTrace),
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(4.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // Collapsible stdout
            val stdoutContent = testCase.stdout
            if (!stdoutContent.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CfColors.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isStdoutExpanded = !isStdoutExpanded }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringRes(R.string.test_runner_standardausgabe),
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = if (isStdoutExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null
                            )
                        }
                        if (isStdoutExpanded) {
                            HorizontalDivider()
                            Text(
                                text = highlightedOutputBlock(stdoutContent),
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }

            // Collapsible stderr
            val stderrContent = testCase.stderr
            if (!stderrContent.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CfColors.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isStderrExpanded = !isStderrExpanded }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringRes(R.string.test_runner_fehlerausgabe),
                                style = MaterialTheme.typography.titleSmall,
                                color = paneColor(OutputPane.TESTS, CfColors.error),
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = if (isStderrExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null
                            )
                        }
                        if (isStderrExpanded) {
                            HorizontalDivider()
                            Text(
                                text = highlightedOutputBlock(stderrContent, OutputLevel.ERROR),
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                fontFamily = FontFamily.Monospace,
                                color = paneColor(OutputPane.TESTS, CfColors.error),
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
