package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.TuitionCalculator
import com.example.domain.lbl
import com.example.model.AppLanguage
import com.example.model.FeePayment
import com.example.model.PaymentMethod
import com.example.model.Student
import com.example.model.UserRole
import com.example.ui.components.ConfirmationDeleteDialog
import com.example.ui.components.DatePickerField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonthYearSelectorBar
import com.example.ui.components.StatusPill
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SoftBlueTint

@Composable
fun FeesScreen(
    students: List<Student>,
    payments: List<FeePayment>,
    preselectedStudentId: String?,
    role: UserRole,
    isBusy: Boolean,
    lang: AppLanguage,
    onClearPreselection: () -> Unit,
    onRecordPayment: (
        student: Student?,
        month: Int,
        year: Int,
        amountText: String,
        method: PaymentMethod,
        paymentDate: Long,
        note: String,
        onSuccess: () -> Unit
    ) -> Unit,
    onDeletePayment: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeStudents = remember(students) { students.filter { it.active } }
    val now = remember { TuitionCalculator.currentMonthYear() }

    var selectedStudentId by remember { mutableStateOf(preselectedStudentId) }
    var selectedMonth by remember { mutableIntStateOf(now.month) }
    var selectedYear by remember { mutableIntStateOf(now.year) }
    var amountText by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var paymentDate by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var note by remember { mutableStateOf("") }
    var showStudentPicker by remember { mutableStateOf(false) }
    var historyQuery by remember { mutableStateOf("") }
    var paymentToDelete by remember { mutableStateOf<FeePayment?>(null) }

    LaunchedEffect(preselectedStudentId) {
        if (!preselectedStudentId.isNullOrBlank()) {
            selectedStudentId = preselectedStudentId
            onClearPreselection()
        }
    }

    val selectedStudent = remember(selectedStudentId, activeStudents) {
        activeStudents.firstOrNull { it.id == selectedStudentId }
    }

    val monthStatus = remember(selectedStudent, payments, selectedMonth, selectedYear) {
        selectedStudent?.let {
            TuitionCalculator.calculateMonthlyStatusForStudent(it, payments, selectedMonth, selectedYear)
        }
    }

    // Auto-fill pending fee whenever student or billing month changes
    LaunchedEffect(selectedStudent?.id, selectedMonth, selectedYear, monthStatus?.pendingAmount) {
        val pending = monthStatus?.pendingAmount
        amountText = if (pending != null && pending > 0L) pending.toString() else ""
    }

    val filteredHistory = remember(payments, historyQuery) {
        val q = historyQuery.trim().lowercase()
        if (q.isEmpty()) payments else payments.filter { p ->
            p.studentName.lowercase().contains(q) ||
                p.studentMobile.contains(q) ||
                p.studentClass.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = lbl("Record Fee Payment", "फीस भुगतान दर्ज करें", lang),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = RoyalBlue
                    )

                    OutlinedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showStudentPicker = true }
                            .testTag("select_student_picker"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.Default.PersonSearch,
                                    contentDescription = null,
                                    tint = RoyalBlue
                                )
                                Column {
                                    Text(
                                        text = lbl("Select Student *", "छात्र चुनें *", lang),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = selectedStudent?.let {
                                            "${it.name} (${it.className} • Roll ${it.rollNumber})"
                                        } ?: lbl("Tap to choose student...", "छात्र चुनने के लिए टैप करें...", lang),
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                        }
                    }

                    MonthYearSelectorBar(
                        month = selectedMonth,
                        year = selectedYear,
                        lang = lang,
                        onMonthYearChange = { m, y ->
                            selectedMonth = m
                            selectedYear = y
                        }
                    )

                    if (monthStatus != null) {
                        val isFullyPaid = monthStatus.pendingAmount <= 0L
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = if (isFullyPaid) EmeraldContainer else SoftBlueTint
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "${lbl("Monthly Fee", "मासिक फीस", lang)}: ${TuitionCalculator.formatInr(monthStatus.expectedFee)}",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    Text(
                                        text = "${lbl("Already Paid", "जमा हो चुका", lang)}: ${TuitionCalculator.formatInr(monthStatus.paidAmount)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EmeraldSuccess
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = lbl("Pending", "बकाया", lang),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                    Text(
                                        text = TuitionCalculator.formatInr(monthStatus.pendingAmount),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (isFullyPaid) EmeraldSuccess else CrimsonError
                                    )
                                }
                            }
                        }

                        if (isFullyPaid) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = EmeraldSuccess,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = lbl(
                                        "Fee already fully paid for this month (duplicate blocked).",
                                        "इस माह की पूरी फीस पहले ही जमा हो चुकी है।",
                                        lang
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EmeraldSuccess
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filter { c -> c.isDigit() } },
                        label = { Text(lbl("Amount Paid (₹) • जमा राशि (₹)", "जमा राशि (₹)", lang)) },
                        supportingText = {
                            Text(lbl("Partial payments supported", "आंशिक भुगतान भी दर्ज कर सकते हैं", lang))
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("payment_amount_input")
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = lbl("Payment Method", "भुगतान का माध्यम", lang),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = paymentMethod == PaymentMethod.CASH,
                                onClick = { paymentMethod = PaymentMethod.CASH },
                                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                icon = { Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                modifier = Modifier.testTag("method_cash_button")
                            ) {
                                Text(lbl("Cash", "नकद", lang), maxLines = 1)
                            }
                            SegmentedButton(
                                selected = paymentMethod == PaymentMethod.ONLINE_UPI,
                                onClick = { paymentMethod = PaymentMethod.ONLINE_UPI },
                                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                icon = { Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                modifier = Modifier.testTag("method_upi_button")
                            ) {
                                Text(lbl("Online (UPI)", "ऑनलाइन UPI", lang), maxLines = 1)
                            }
                        }
                    }

                    DatePickerField(
                        label = lbl("Payment Date", "भुगतान तिथि", lang),
                        selectedMillis = paymentDate,
                        onDateSelected = { paymentDate = it }
                    )

                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text(lbl("Note / UPI Ref (Optional)", "नोट / UPI रेफरेंस (वैकल्पिक)", lang)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            onRecordPayment(
                                selectedStudent,
                                selectedMonth,
                                selectedYear,
                                amountText,
                                paymentMethod,
                                paymentDate,
                                note
                            ) {
                                note = ""
                            }
                        },
                        enabled = !isBusy && (monthStatus == null || monthStatus.pendingAmount > 0L),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("submit_payment_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(lbl("Save Fee Payment", "फीस भुगतान सहेजें", lang))
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = lbl("Payment History (${filteredHistory.size})", "भुगतान इतिहास (${filteredHistory.size})", lang),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                OutlinedTextField(
                    value = historyQuery,
                    onValueChange = { historyQuery = it },
                    placeholder = { Text(lbl("Filter history by student...", "छात्र के नाम से खोजें...", lang)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (filteredHistory.isEmpty()) {
            item {
                EmptyStateCard(
                    title = lbl("No Payment Records", "कोई भुगतान रिकॉर्ड नहीं", lang),
                    subtitle = lbl("Recorded cash and UPI payments will appear here.", "दर्ज किए गए नकद और UPI भुगतान यहाँ दिखेंगे।", lang),
                    icon = Icons.Default.ReceiptLong
                )
            }
        } else {
            items(filteredHistory, key = { it.id }) { payment ->
                PaymentHistoryItemCard(
                    payment = payment,
                    canDelete = role == UserRole.ADMIN,
                    lang = lang,
                    onDeleteClick = { paymentToDelete = payment }
                )
            }
        }
    }

    if (showStudentPicker) {
        StudentPickerDialog(
            students = activeStudents,
            payments = payments,
            lang = lang,
            onSelect = { student ->
                selectedStudentId = student.id
                showStudentPicker = false
            },
            onDismiss = { showStudentPicker = false }
        )
    }

    if (paymentToDelete != null) {
        val target = paymentToDelete!!
        ConfirmationDeleteDialog(
            title = lbl("Delete Payment Receipt?", "भुगतान रसीद हटाएँ?", lang),
            message = lbl(
                "Delete ${TuitionCalculator.formatInr(target.amount)} payment for ${target.studentName} (${TuitionCalculator.shortMonthLabel(target.month)} ${target.year})?",
                "क्या आप ${target.studentName} का ${TuitionCalculator.formatInr(target.amount)} भुगतान हटाना चाहते हैं?",
                lang
            ),
            lang = lang,
            onConfirm = {
                onDeletePayment(target.id)
                paymentToDelete = null
            },
            onDismiss = { paymentToDelete = null }
        )
    }
}

@Composable
private fun PaymentHistoryItemCard(
    payment: FeePayment,
    canDelete: Boolean,
    lang: AppLanguage,
    onDeleteClick: () -> Unit
) {
    val isUpi = payment.parsedMethod == PaymentMethod.ONLINE_UPI
    Card(
        modifier = Modifier.fillMaxWidth(),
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
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = payment.studentName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "${payment.studentClass} • ${TuitionCalculator.monthNameEn(payment.month)} ${payment.year}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${TuitionCalculator.formatDate(payment.paymentDate)} • ${payment.recordedByName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (payment.note.isNotBlank()) {
                    Text(
                        text = payment.note,
                        style = MaterialTheme.typography.labelSmall,
                        color = RoyalBlue
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                if (canDelete) {
                    IconButton(onClick = onDeleteClick) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = lbl("Delete Payment", "भुगतान हटाएँ", lang),
                            tint = CrimsonError
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentPickerDialog(
    students: List<Student>,
    payments: List<FeePayment>,
    lang: AppLanguage,
    onSelect: (Student) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val now = remember { TuitionCalculator.currentMonthYear() }
    val filtered = remember(students, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) students else students.filter {
            it.name.lowercase().contains(q) || it.mobile.contains(q) || it.rollNumber.lowercase().contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(lbl("Choose Student", "छात्र चुनें", lang)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(lbl("Search name or mobile...", "नाम या मोबाइल खोजें...", lang)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (filtered.isEmpty()) {
                    Text(
                        text = lbl("No active students found.", "कोई सक्रिय छात्र नहीं मिला।", lang),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(filtered, key = { it.id }) { student ->
                            val pending = remember(student, payments) {
                                TuitionCalculator.calculateStudentBreakdown(student, payments, now.month, now.year).totalPending
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelect(student) }
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = student.name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    Text(
                                        text = "${student.className} • Roll ${student.rollNumber} • ${student.mobile}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(
                                    text = if (pending > 0) TuitionCalculator.formatInr(pending) else "₹0",
                                    backgroundColor = if (pending > 0) CrimsonContainer else EmeraldContainer,
                                    contentColor = if (pending > 0) CrimsonError else EmeraldSuccess
                                )
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(lbl("Close", "बंद करें", lang))
            }
        }
    )
}
