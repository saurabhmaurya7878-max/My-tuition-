package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.TuitionCalculator
import com.example.domain.lbl
import com.example.model.AppLanguage
import com.example.model.DashboardMetrics
import com.example.model.FeePayment
import com.example.model.PaymentMethod
import com.example.model.UserRole
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SoftBlueTint

@Composable
fun DashboardScreen(
    centerName: String,
    userName: String,
    role: UserRole,
    metrics: DashboardMetrics,
    lang: AppLanguage,
    onCollectFeeClick: () -> Unit,
    onStudentsClick: () -> Unit,
    onReportsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val now = TuitionCalculator.currentMonthYear()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(RoyalBlue, DeepNavy)
                        )
                    )
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = centerName.ifBlank { "My Tuition" },
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${lbl("Welcome", "स्वागत है", lang)}, $userName",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                        StatusPill(
                            text = if (role == UserRole.ADMIN) lbl("Admin", "एडमिन", lang) else lbl("Teacher", "शिक्षक", lang),
                            backgroundColor = Color.White.copy(alpha = 0.2f),
                            contentColor = Color.White
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onCollectFeeClick,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = RoyalBlue
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("dashboard_collect_fee_button")
                        ) {
                            Icon(Icons.Default.AddCard, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = lbl("Collect Fee", "फीस लें", lang),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        item {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val columns = if (maxWidth >= 600.dp) 3 else 2
                val cards = listOf(
                    KpiCardSpec(
                        title = lbl("Total Students", "कुल छात्र", lang),
                        value = metrics.totalStudents.toString(),
                        subtitle = lbl("Active enrolled", "सक्रिय छात्र", lang),
                        icon = Icons.Default.Groups,
                        accent = RoyalBlue,
                        bg = SoftBlueTint,
                        onClick = onStudentsClick
                    ),
                    KpiCardSpec(
                        title = lbl("Total Teachers", "कुल शिक्षक", lang),
                        value = metrics.totalTeachers.toString(),
                        subtitle = lbl("Active staff", "सक्रिय स्टाफ", lang),
                        icon = Icons.Default.Badge,
                        accent = Color(0xFF0284C7),
                        bg = Color(0xFFE0F2FE),
                        onClick = null
                    ),
                    KpiCardSpec(
                        title = lbl("Total Fees Collected", "कुल जमा फीस", lang),
                        value = TuitionCalculator.formatInr(metrics.totalFeesCollected),
                        subtitle = lbl("All-time total", "अब तक की कुल राशि", lang),
                        icon = Icons.Default.AccountBalanceWallet,
                        accent = EmeraldSuccess,
                        bg = EmeraldContainer,
                        onClick = onReportsClick
                    ),
                    KpiCardSpec(
                        title = lbl("Collected This Month", "इस माह की वसूली", lang),
                        value = TuitionCalculator.formatInr(metrics.feesCollectedThisMonth),
                        subtitle = "${TuitionCalculator.shortMonthLabel(now.month)} ${now.year}",
                        icon = Icons.Default.CalendarToday,
                        accent = Color(0xFF047857),
                        bg = EmeraldContainer,
                        onClick = onReportsClick
                    ),
                    KpiCardSpec(
                        title = lbl("Total Pending Fees", "कुल बकाया फीस", lang),
                        value = TuitionCalculator.formatInr(metrics.totalPendingFees),
                        subtitle = lbl("Due till this month", "अब तक बकाया", lang),
                        icon = Icons.Default.HourglassBottom,
                        accent = if (metrics.totalPendingFees > 0) CrimsonError else EmeraldSuccess,
                        bg = if (metrics.totalPendingFees > 0) CrimsonContainer else EmeraldContainer,
                        onClick = onStudentsClick
                    ),
                    KpiCardSpec(
                        title = lbl("This Month Split", "नकद / ऑनलाइन", lang),
                        value = "${TuitionCalculator.formatInr(metrics.cashThisMonth)} / ${TuitionCalculator.formatInr(metrics.onlineThisMonth)}",
                        subtitle = lbl("Cash / UPI", "नकद / यूपीआई", lang),
                        icon = Icons.Default.QrCode2,
                        accent = AmberWarning,
                        bg = AmberContainer,
                        onClick = onReportsClick
                    )
                )

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    cards.chunked(columns).forEach { rowCards ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowCards.forEach { spec ->
                                KpiMetricCard(
                                    title = spec.title,
                                    value = spec.value,
                                    subtitle = spec.subtitle,
                                    icon = spec.icon,
                                    accentColor = spec.accent,
                                    containerColor = spec.bg,
                                    onClick = spec.onClick,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(columns - rowCards.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = lbl("Recent Fee Payments", "हाल के फीस भुगतान", lang),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "${metrics.recentPayments.size} ${lbl("recent", "हालिया", lang)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        if (metrics.recentPayments.isEmpty()) {
            item {
                EmptyStateCard(
                    title = lbl("No Fee Payments Yet", "अभी कोई फीस भुगतान नहीं", lang),
                    subtitle = lbl(
                        "Tap 'Collect Fee' above to record your first student payment.",
                        "पहला फीस भुगतान दर्ज करने के लिए ऊपर 'फीस लें' पर टैप करें।",
                        lang
                    ),
                    icon = Icons.Default.Payments
                )
            }
        } else {
            items(metrics.recentPayments, key = { it.id }) { payment ->
                RecentPaymentCard(payment = payment, lang = lang)
            }
        }
    }
}

@Composable
fun RecentPaymentCard(
    payment: FeePayment,
    lang: AppLanguage,
    modifier: Modifier = Modifier
) {
    val isUpi = payment.parsedMethod == PaymentMethod.ONLINE_UPI
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(if (isUpi) SoftBlueTint else EmeraldContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isUpi) Icons.Default.QrCode2 else Icons.Default.Payments,
                        contentDescription = payment.parsedMethod.displayEn,
                        tint = if (isUpi) RoyalBlue else EmeraldSuccess,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = payment.studentName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${payment.studentClass} • ${TuitionCalculator.shortMonthLabel(payment.month)} ${payment.year}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${TuitionCalculator.formatDate(payment.paymentDate)} • ${lbl("By", "द्वारा", lang)} ${payment.recordedByName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = TuitionCalculator.formatInr(payment.amount),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = EmeraldSuccess
                )
                StatusPill(
                    text = if (isUpi) "UPI" else lbl("Cash", "नकद", lang),
                    backgroundColor = if (isUpi) SoftBlueTint else EmeraldContainer,
                    contentColor = if (isUpi) RoyalBlue else EmeraldSuccess
                )
            }
        }
    }
}

private data class KpiCardSpec(
    val title: String,
    val value: String,
    val subtitle: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val accent: Color,
    val bg: Color,
    val onClick: (() -> Unit)?
)
