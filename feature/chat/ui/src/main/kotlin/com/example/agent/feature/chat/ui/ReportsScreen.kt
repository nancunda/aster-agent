@file:Suppress("FunctionName", "ktlint:standard:function-naming")

package com.example.agent.feature.chat.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date

/**
 * Second-level screen listing AI responses the user reported.
 *
 * Reports are read from a host-provided snapshot; the UI never touches storage directly.
 */
@Composable
public fun ReportsScreen(
    reports: List<ContentReportUi>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            SecondaryHeader(
                title = stringResource(R.string.chat_ui_reports_title),
                onBack = onBack,
            )
            if (reports.isEmpty()) {
                EmptyReports()
            } else {
                LazyColumn(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .navigationBarsPadding()
                            .testTag(ChatScreenTestTags.REPORTS_LIST),
                    contentPadding = PaddingValues(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "reports-intro") {
                        Text(
                            text = stringResource(R.string.chat_ui_reports_intro),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
                        )
                    }
                    items(
                        items = reports,
                        key = { report -> "${report.reportedAtMillis}-${report.excerpt.hashCode()}" },
                    ) { report ->
                        ReportCard(report = report, modifier = Modifier.animateItem())
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportCard(
    report: ContentReportUi,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val reason =
        stringResource(
            when (report.reason) {
                ContentReportReason.HARMFUL -> R.string.chat_ui_report_reason_harmful
                ContentReportReason.SEXUAL -> R.string.chat_ui_report_reason_sexual
                ContentReportReason.HATE -> R.string.chat_ui_report_reason_hate
                ContentReportReason.VIOLENCE -> R.string.chat_ui_report_reason_violence
                ContentReportReason.OTHER -> R.string.chat_ui_report_reason_other
            },
        )
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.7f)),
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = colors.tertiaryContainer,
                    contentColor = colors.onTertiaryContainer,
                    tonalElevation = 0.dp,
                ) {
                    Text(
                        text = reason,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = formatReportTime(report.reportedAtMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.outline,
                )
            }
            if (report.excerpt.isNotBlank()) {
                Spacer(modifier = Modifier.size(10.dp))
                Text(
                    text = report.excerpt,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun EmptyReports() {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 32.dp)
                .testTag(ChatScreenTestTags.REPORTS_EMPTY),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = CircleShape,
                color = colors.surfaceContainerLow,
                border = BorderStroke(1.dp, colors.outlineVariant),
                tonalElevation = 0.dp,
            ) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = null,
                    modifier = Modifier.padding(20.dp).size(28.dp),
                    tint = colors.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.size(18.dp))
            Text(
                text = stringResource(R.string.chat_ui_reports_empty_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(
                text = stringResource(R.string.chat_ui_reports_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

private fun formatReportTime(timestampMillis: Long): String {
    if (timestampMillis <= 0L) return ""
    return DateFormat
        .getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
        .format(Date(timestampMillis))
}
