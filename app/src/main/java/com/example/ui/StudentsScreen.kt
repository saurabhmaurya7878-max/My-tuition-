package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.model.FeeStatus
import com.example.model.Student
import com.example.model.StudentFeeBreakdown
import com.example.model.UserRole
import com.example.ui.components.ConfirmationDeleteDialog
import com.example.ui.components.DatePickerField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SoftBlueTint

@Composable
fun StudentsScreen(
    students: List<Student>,
    payments: List<FeePayment>,
    defaultMonthlyFee: Long,
    role: UserRole,
    isBusy: Boolean,
    lang: AppLanguage,
    onSaveStudent: (
        studentId: String?,
        name: String,
        mobile: String,
        className: String,
        rollNumber: String,
        monthlyFeeText: String,
        admissionDate: Long,
        active: Boolean,
        onSuccess: () -> Unit
    ) -> Unit,
    onDeleteStudent: (String, () -> Unit) -> Unit,
    onCollectFeeForStudent: (Student) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedClass by remember { mutableStateOf("ALL") }
    var selectedStudentForProfile by remember { mutableStateOf<Student?>(null) }
    var studentToEdit by remember { mutableStateOf<Student?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var studentToDelete by remember { mutableStateOf<Student?>(null) }

    val now = TuitionCalculator.currentMonthYear()
    val isAdmin = role == UserRole.ADMIN

    // Keep selected profile in sync with live Firestore updates
    val activeProfileStudent = selectedStudentForProfile?.let { sel ->
        students.firstOrNull { it.id == sel.id }
    }

    if (activeProfileStudent != null) {
        BackHandler { selectedStudentForProfile = null }
        val breakdown = remember(activeProfileStudent, payments) {
            TuitionCalculator.calculateStudentBreakdown(activeProfileStudent, payments, now.month, now.year)
        }
        val studentPayments = remember(activeProfileStudent, payments) {
            payments.filter { it.studentId == activeProfileStudent.id }.sortedByDescending { it.paymentDate }
        }
        StudentProfileView(
            breakdown = breakdown,
            payments = studentPayments,
            isAdmin = isAdmin,
            lang = lang,
            onBack = { selectedStudentForProfile = null },
            onEdit = { studentToEdit = activeProfileStudent },
            onDelete = { studentToDelete = activeProfileStudent },
            onCollectFee = { onCollectFeeForStudent(activeProfileStudent) },
            modifier = modifier
        )
    } else {
        val classList = remember(students) {
            listOf("ALL") + students.map { it.className }.filter { it.isNotBlank() }.distinct().sorted()
        }

        val filteredStudents = remember(students, searchQuery, selectedClass) {
            val q = searchQuery.trim().lowercase()
            students.filter { s ->
                val matchesClass = selectedClass == "ALL" || s.className.equals(selectedClass, ignoreCase = true)
                val matchesQuery = q.isEmpty() ||
                    s.name.lowercase().contains(q) ||
                    s.mobile.contains(q) ||
                    s.rollNumber.lowercase().contains(q)
                matchesClass && matchesQuery
            }
        }

        Scaffold(
            modifier = modifier.fillMaxSize(),
            floatingActionButton = {
                if (isAdmin) {
                    FloatingActionButton(
                        onClick = { showAddDialog = true },
                        containerColor = RoyalBlue,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("add_student_fab")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = lbl("Add Student", "छात्र जोड़ें", lang))
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(lbl("Search by name or mobile...", "नाम या मोबाइल से खोजें...", lang))
                    },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("student_search_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    classList.forEach { cls ->
                        FilterChip(
                            selected = selectedClass == cls,
                            onClick = { selectedClass = cls },
                            label = {
                                Text(if (cls == "ALL") lbl("All (${students.size})", "सभी (${students.size})", lang) else cls)
                            }
                        )
                    }
                }

                if (filteredStudents.isEmpty()) {
                    Box(modifier = Modifier.padding(16.dp)) {
                        EmptyStateCard(
                            title = lbl("No Students Found", "कोई छात्र नहीं मिला", lang),
                            subtitle = if (isAdmin) {
                                lbl("Tap + to add your first student.", "नया छात्र जोड़ने के लिए + बटन दबाएँ।", lang)
                            } else {
                                lbl("No matching student records.", "कोई मिलान छात्र रिकॉर्ड नहीं है।", lang)
                            },
                            icon = Icons.Default.Groups
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredStudents, key = { it.id }) { student ->
                            val breakdown = remember(student, payments) {
                                TuitionCalculator.calculateStudentBreakdown(student, payments, now.month, now.year)
                            }
                            StudentRowCard(
                                student = student,
                                pendingAmount = breakdown.totalPending,
                                isAdmin = isAdmin,
                                lang = lang,
                                onClick = { selectedStudentForProfile = student },
                                onEdit = { studentToEdit = student },
                                onDelete = { studentToDelete = student }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddEditStudentDialog(
            existing = null,
            defaultMonthlyFee = defaultMonthlyFee,
            isBusy = isBusy,
            lang = lang,
            onDismiss = { showAddDialog = false },
            onSave = { name, mobile, cls, roll, fee, admDate, active ->
                onSaveStudent(null, name, mobile, cls, roll, fee, admDate, active) {
                    showAddDialog = false
                }
            }
        )
    }

    if (studentToEdit != null) {
        val editing = studentToEdit!!
        AddEditStudentDialog(
            existing = editing,
            defaultMonthlyFee = defaultMonthlyFee,
            isBusy = isBusy,
            lang = lang,
            onDismiss = { studentToEdit = null },
            onSave = { name, mobile, cls, roll, fee, admDate, active ->
                onSaveStudent(editing.id, name, mobile, cls, roll, fee, admDate, active) {
                    studentToEdit = null
                }
            }
        )
    }

    if (studentToDelete != null) {
        val target = studentToDelete!!
        ConfirmationDeleteDialog(
            title = lbl("Delete Student?", "छात्र हटाएँ?", lang),
            message = lbl(
                "Are you sure you want to remove ${target.name} (${target.className})? Past payment receipts remain in payment history.",
                "क्या आप वाकई ${target.name} (${target.className}) को हटाना चाहते हैं? पुराने भुगतान इतिहास में सुरक्षित रहेंगे।",
                lang
            ),
            lang = lang,
            onConfirm = {
                onDeleteStudent(target.id) {
                    studentToDelete = null
                    if (selectedStudentForProfile?.id == target.id) {
                        selectedStudentForProfile = null
                    }
                }
            },
            onDismiss = { studentToDelete = null }
        )
    }
}

@Composable
private fun StudentRowCard(
    student: Student,
    pendingAmount: Long,
    isAdmin: Boolean,
    lang: AppLanguage,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("student_card_${student.id}"),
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
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(SoftBlueTint),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = student.name.take(1).uppercase(),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = RoyalBlue
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = student.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!student.active) {
                            StatusPill(
                                text = lbl("Inactive", "निष्क्रिय", lang),
                                backgroundColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = "${student.className} • ${lbl("Roll", "रोल", lang)} ${student.rollNumber}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${student.mobile} • ${TuitionCalculator.formatInr(student.monthlyFee)}/mo",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(
                    text = if (pendingAmount > 0) {
                        "${lbl("Due", "बकाया", lang)} ${TuitionCalculator.formatInr(pendingAmount)}"
                    } else {
                        lbl("Cleared", "पूर्ण", lang)
                    },
                    backgroundColor = if (pendingAmount > 0) CrimsonContainer else EmeraldContainer,
                    contentColor = if (pendingAmount > 0) CrimsonError else EmeraldSuccess
                )
                if (isAdmin) {
                    Row {
                        IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = lbl("Edit", "संपादित करें", lang),
                                tint = RoyalBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = lbl("Delete", "हटाएँ", lang),
                                tint = CrimsonError,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentProfileView(
    breakdown: StudentFeeBreakdown,
    payments: List<FeePayment>,
    isAdmin: Boolean,
    lang: AppLanguage,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onCollectFee: () -> Unit,
    modifier: Modifier = Modifier
) {
    val student = breakdown.student
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(lbl("All Students", "सभी छात्र", lang))
                }
                if (isAdmin) {
                    Row {
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit Student", tint = RoyalBlue)
                        }
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Student", tint = CrimsonError)
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(SoftBlueTint),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = student.name.take(1).uppercase(),
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = RoyalBlue
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = student.name,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "${student.className} • ${lbl("Roll No", "रोल नं.", lang)}: ${student.rollNumber}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ProfileInfoPair(
                            label = lbl("Mobile", "मोबाइल", lang),
                            value = student.mobile,
                            icon = Icons.Default.Call
                        )
                        ProfileInfoPair(
                            label = lbl("Monthly Fee", "मासिक फीस", lang),
                            value = TuitionCalculator.formatInr(student.monthlyFee)
                        )
                        ProfileInfoPair(
                            label = lbl("Admission", "प्रवेश तिथि", lang),
                            value = TuitionCalculator.formatDate(student.admissionDate)
                        )
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(lbl("Total Expected", "कुल देय", lang), style = MaterialTheme.typography.labelSmall)
                            Text(
                                TuitionCalculator.formatInr(breakdown.totalExpected),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        Column {
                            Text(lbl("Total Paid", "कुल जमा", lang), style = MaterialTheme.typography.labelSmall)
                            Text(
                                TuitionCalculator.formatInr(breakdown.totalPaid),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = EmeraldSuccess
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(lbl("Pending Due", "बकाया फीस", lang), style = MaterialTheme.typography.labelSmall)
                            Text(
                                TuitionCalculator.formatInr(breakdown.totalPending),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (breakdown.totalPending > 0) CrimsonError else EmeraldSuccess
                            )
                        }
                    }

                    Button(
                        onClick = onCollectFee,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("profile_collect_fee_button")
                    ) {
                        Icon(Icons.Default.AddCard, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(lbl("Record Fee Payment", "फीस भुगतान दर्ज करें", lang))
                    }
                }
            }
        }

        item {
            Text(
                text = lbl("Month-by-Month Fee Ledger", "मासिक फीस विवरण", lang),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }

        items(breakdown.monthlyStatuses, key = { "${it.year}_${it.month}" }) { ms ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "${TuitionCalculator.monthNameEn(ms.month)} ${ms.year}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "${lbl("Paid", "जमा", lang)}: ${TuitionCalculator.formatInr(ms.paidAmount)} / ${TuitionCalculator.formatInr(ms.expectedFee)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val (bg, fg) = when (ms.status) {
                        FeeStatus.PAID -> EmeraldContainer to EmeraldSuccess
                        FeeStatus.PARTIAL -> AmberContainer to AmberWarning
                        FeeStatus.UNPAID -> CrimsonContainer to CrimsonError
                    }
                    StatusPill(
                        text = if (ms.pendingAmount > 0) {
                            "${lbl(ms.status.displayEn, ms.status.displayHi, lang)} (${TuitionCalculator.formatInr(ms.pendingAmount)})"
                        } else {
                            lbl(ms.status.displayEn, ms.status.displayHi, lang)
                        },
                        backgroundColor = bg,
                        contentColor = fg
                    )
                }
            }
        }

        item {
            Text(
                text = lbl("Payment History (${payments.size})", "भुगतान इतिहास (${payments.size})", lang),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }

        if (payments.isEmpty()) {
            item {
                EmptyStateCard(
                    title = lbl("No Payments Recorded", "कोई भुगतान दर्ज नहीं", lang),
                    subtitle = lbl("Payments for this student will appear here.", "इस छात्र के भुगतान यहाँ दिखेंगे।", lang)
                )
            }
        } else {
            items(payments, key = { it.id }) { payment ->
                RecentPaymentCard(payment = payment, lang = lang)
            }
        }
    }
}

@Composable
private fun ProfileInfoPair(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = RoyalBlue)
            }
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
            )
        }
    }
}

@Composable
private fun AddEditStudentDialog(
    existing: Student?,
    defaultMonthlyFee: Long,
    isBusy: Boolean,
    lang: AppLanguage,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        mobile: String,
        className: String,
        rollNumber: String,
        monthlyFeeText: String,
        admissionDate: Long,
        active: Boolean
    ) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var mobile by remember { mutableStateOf(existing?.mobile ?: "") }
    var className by remember { mutableStateOf(existing?.className ?: "") }
    var rollNumber by remember { mutableStateOf(existing?.rollNumber ?: "") }
    var monthlyFeeText by remember {
        mutableStateOf(existing?.monthlyFee?.toString() ?: defaultMonthlyFee.coerceAtLeast(500L).toString())
    }
    var admissionDate by remember {
        mutableLongStateOf(existing?.admissionDate?.takeIf { it > 0L } ?: System.currentTimeMillis())
    }
    var active by remember { mutableStateOf(existing?.active ?: true) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existing == null) lbl("Add New Student", "नया छात्र जोड़ें", lang)
                else lbl("Edit Student", "छात्र संपादित करें", lang),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; validationError = null },
                    label = { Text(lbl("Student Name *", "छात्र का नाम *", lang)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_name_input")
                )
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it.filter { c -> c.isDigit() }.take(13); validationError = null },
                    label = { Text(lbl("Mobile Number *", "मोबाइल नंबर *", lang)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_mobile_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = className,
                        onValueChange = { className = it; validationError = null },
                        label = { Text(lbl("Class *", "कक्षा *", lang)) },
                        placeholder = { Text("Class 10") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("student_class_input")
                    )
                    OutlinedTextField(
                        value = rollNumber,
                        onValueChange = { rollNumber = it; validationError = null },
                        label = { Text(lbl("Roll No *", "रोल नं. *", lang)) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("student_roll_input")
                    )
                }
                OutlinedTextField(
                    value = monthlyFeeText,
                    onValueChange = { monthlyFeeText = it.filter { c -> c.isDigit() }; validationError = null },
                    label = { Text(lbl("Monthly Fee (₹) *", "मासिक फीस (₹) *", lang)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_fee_input")
                )
                DatePickerField(
                    label = lbl("Admission Date", "प्रवेश तिथि", lang),
                    selectedMillis = admissionDate,
                    onDateSelected = { admissionDate = it }
                )
                if (existing != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = lbl("Active Student", "सक्रिय छात्र", lang),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Switch(checked = active, onCheckedChange = { active = it })
                    }
                }
                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val err = TuitionCalculator.validateStudentForm(
                        name, mobile, className, rollNumber, monthlyFeeText, admissionDate
                    )
                    if (err != null) {
                        validationError = err
                    } else {
                        onSave(name, mobile, className, rollNumber, monthlyFeeText, admissionDate, active)
                    }
                },
                enabled = !isBusy,
                modifier = Modifier.testTag("save_student_button")
            ) {
                Text(lbl("Save", "सहेजें", lang))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(lbl("Cancel", "रद्द करें", lang))
            }
        }
    )
}
