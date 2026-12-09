package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.TuitionCalculator
import com.example.domain.lbl
import com.example.model.AppLanguage
import com.example.model.FeeStatus
import com.example.model.MonthlyCollectionPoint
import com.example.model.MonthlyReportSummary
import com.example.model.StudentMonthlyFeeStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.MonthYearSelectorBar
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SoftBlueTint

private enum class ReportFilter { ALL, PAID, PARTIAL, UNPAID }

@Composable
fun ReportsScreen(
    report: MonthlyReportSummary,
    lang: AppLanguage,
    onMonthYearChange: (Int, Int) -> Unit,
    onExportCsvClick: () -> Unit,
    onShareSummaryClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var statusFilter by remember { mutableStateOf(ReportFilter.ALL) }

    val filteredStatuses = remember(report.studentStatuses, statusFilter) {
        when (statusFilter) {
            ReportFilter.ALL -> report.studentStatuses
            ReportFilter.PAID -> report.studentStatuses.filter { it.status == FeeStatus.PAID }
            ReportFilter.PARTIAL -> report.studentStatuses.filter { it.status == FeeStatus.PARTIAL }
            ReportFilter.UNPAID -> report.studentStatuses.filter { it.status == FeeStatus.UNPAID }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            MonthYearSelectorBar(
                month = report.month,
                year = report.year,
                lang = lang,
                onMonthYearChange = onMonthYearChange
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KpiMetricCard(
                        title = lbl("Total Collection", "कुल वसूली", lang),
                        value = TuitionCalculator.formatInr(report.totalCollected),
                        subtitle = "${TuitionCalculator.shortMonthLabel(report.month)} ${report.year}",
                        icon = Icons.Default.AccountBalanceWallet,
                        accentColor = RoyalBlue,
                        containerColor = SoftBlueTint,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        title = lbl("Pending Fees", "बकाया फीस", lang),
                        value = TuitionCalculator.formatInr(report.totalPending),
                        subtitle = "${report.unpaidCount + report.partialCount} ${lbl("students", "छात्र", lang)}",
                        icon = Icons.Default.HourglassBottom,
                        accentColor = if (report.totalPending > 0) CrimsonError else EmeraldSuccess,
                        containerColor = if (report.totalPending > 0) CrimsonContainer else EmeraldContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KpiMetricCard(
                        title = lbl("Cash Collection", "नकद वसूली", lang),
                        value = TuitionCalculator.formatInr(report.cashCollected),
                        subtitle = lbl("Cash mode", "नकद माध्यम", lang),
                        icon = Icons.Default.Payments,
                        accentColor = EmeraldSuccess,
                        containerColor = EmeraldContainer,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        title = lbl("Online (UPI)", "ऑनलाइन (UPI)", lang),
                        value = TuitionCalculator.formatInr(report.onlineCollected),
                        subtitle = lbl("Digital UPI", "डिजिटल UPI", lang),
                        icon = Icons.Default.QrCode2,
                        accentColor = Color(0xFF0284C7),
                        containerColor = Color(0xFFE0F2FE),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            val progress = if (report.totalExpected > 0L) {
                (report.totalCollected.toFloat() / report.totalExpected.toFloat()).coerceIn(0f, 1f)
            } else 0f
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = lbl("Collection Progress", "वसूली प्रगति", lang),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "${(progress * 100).toInt()}% (${TuitionCalculator.formatInr(report.totalCollected)} / ${TuitionCalculator.formatInr(report.totalExpected)})",
                            style = MaterialTheme.typography.labelMedium,
                            color = RoyalBlue
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(50)),
                        color = RoyalBlue,
                        trackColor = SoftBlueTint
                    )
                }
            }
        }

        item {
            MonthlyTrendCard(trend = report.monthlyTrend, lang = lang)
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onExportCsvClick,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("reports_export_csv_button")
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(lbl("Export CSV", "CSV सेव करें", lang), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onShareSummaryClick,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("reports_share_button")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(lbl("Share Report", "रिपोर्ट शेयर", lang), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = lbl("Student-wise Fee Status", "छात्र-वार फीस स्थिति", lang),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = statusFilter == ReportFilter.ALL,
                        onClick = { statusFilter = ReportFilter.ALL },
                        label = { Text("${lbl("All", "सभी", lang)} (${report.studentStatuses.size})") }
                    )
                    FilterChip(
                        selected = statusFilter == ReportFilter.PAID,
                        onClick = { statusFilter = ReportFilter.PAID },
                        label = { Text("${lbl("Paid", "पूर्ण", lang)} (${report.paidCount})") }
                    )
                    FilterChip(
                        selected = statusFilter == ReportFilter.PARTIAL,
                        onClick = { statusFilter = ReportFilter.PARTIAL },
                        label = { Text("${lbl("Partial", "आंशिक", lang)} (${report.partialCount})") }
                    )
                    FilterChip(
                        selected = statusFilter == ReportFilter.UNPAID,
                        onClick = { statusFilter = ReportFilter.UNPAID },
                        label = { Text("${lbl("Unpaid", "बकाया", lang)} (${report.unpaidCount})") }
                    )
                }
            }
        }

        if (filteredStatuses.isEmpty()) {
            item {
                EmptyStateCard(
                    title = lbl("No Records for This Filter", "इस फ़िल्टर में कोई डेटा नहीं", lang),
                    subtitle = lbl("Try selecting another month or status filter.", "कोई अन्य महीना या फ़िल्टर चुनें।", lang)
                )
            }
        } else {
            items(filteredStatuses, key = { it.student.id }) { status ->
                StudentMonthlyReportRow(status = status, lang = lang)
            }
        }
    }
}

@Composable
private fun MonthlyTrendCard(
    trend: List<MonthlyCollectionPoint>,
    lang: AppLanguage
) {
    val maxVal = (trend.maxOfOrNull { it.totalCollected } ?: 0L).coerceAtLeast(1L)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = lbl("6-Month Collection Trend", "6-माह वसूली ट्रेंड", lang),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LegendDot(color = RoyalBlue, label = lbl("Cash", "नकद", lang))
                    LegendDot(color = EmeraldSuccess, label = "UPI")
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
            ) {
                if (trend.isEmpty()) return@Canvas
                val slotWidth = size.width / trend.size
                val barWidth = (slotWidth * 0.48f).coerceAtMost(36.dp.toPx())
                val chartHeight = size.height - 8.dp.toPx()

                trend.forEachIndexed { idx, pt ->
                    val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                    // Track background bar
                    drawRoundRect(
                        color = Color(0xFFEAF1FA),
                        topLeft = Offset(x, 0f),
                        size = Size(barWidth, chartHeight),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                    val cashH = (pt.cashCollected.toFloat() / maxVal.toFloat()) * chartHeight
                    val upiH = (pt.onlineCollected.toFloat() / maxVal.toFloat()) * chartHeight

                    if (cashH > 0f) {
                        drawRoundRect(
                            color = RoyalBlue,
                            topLeft = Offset(x, chartHeight - cashH - upiH),
                            size = Size(barWidth, cashH + upiH),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                    }
                    if (upiH > 0f) {
                        drawRoundRect(
                            color = EmeraldSuccess,
                            topLeft = Offset(x, chartHeight - upiH),
                            size = Size(barWidth, upiH),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                trend.forEach { pt ->
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = pt.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = if (pt.totalCollected > 0) "₹${pt.totalCollected / 1000}k" else "₹0",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(50))
                .background(color)
        )
        Text(text = label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun StudentMonthlyReportRow(
    status: StudentMonthlyFeeStatus,
    lang: AppLanguage
) {
    val (bg, fg) = when (status.status) {
        FeeStatus.PAID -> EmeraldContainer to EmeraldSuccess
        FeeStatus.PARTIAL -> AmberContainer to AmberWarning
        FeeStatus.UNPAID -> CrimsonContainer to CrimsonError
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = status.student.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "${status.student.className} • Roll ${status.student.rollNumber}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(
                    text = lbl(status.status.displayEn, status.status.displayHi, lang),
                    backgroundColor = bg,
                    contentColor = fg
                )
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${lbl("Fee", "फीस", lang)}: ${TuitionCalculator.formatInr(status.expectedFee)}",
                    style = MaterialTheme.typography.labelMedium
                )
                Text(
                    text = "${lbl("Paid", "जमा", lang)}: ${TuitionCalculator.formatInr(status.paidAmount)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = EmeraldSuccess
                )
                Text(
                    text = "${lbl("Due", "बकाया", lang)}: ${TuitionCalculator.formatInr(status.pendingAmount)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (status.pendingAmount > 0) CrimsonError else EmeraldSuccess
                )
            }

            if (status.payments.isNotEmpty()) {
                val receiptSummary = status.payments.joinToString(" | ") { p ->
                    "${TuitionCalculator.formatInr(p.amount)} (${p.parsedMethod.displayEn}, ${TuitionCalculator.formatDate(p.paymentDate)})"
                }
                Text(
                    text = receiptSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = RoyalBlue
                )
            }
        }
    }
}
