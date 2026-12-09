package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.TuitionCalculator
import com.example.domain.lbl
import com.example.model.AppLanguage
import com.example.model.CenterSettings
import com.example.model.StaffMember
import com.example.model.UserRole
import com.example.ui.components.ConfirmationDeleteDialog
import com.example.ui.components.StatusPill
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SoftBlueTint

@Composable
fun AdminSettingsScreen(
    currentEmail: String,
    centerSettings: CenterSettings?,
    staffList: List<StaffMember>,
    isBusy: Boolean,
    lang: AppLanguage,
    onSaveStaff: (
        email: String,
        name: String,
        phone: String,
        subject: String,
        role: UserRole,
        active: Boolean,
        isEdit: Boolean,
        onSuccess: () -> Unit
    ) -> Unit,
    onDeleteStaff: (String) -> Unit,
    onUpdateCenterSettings: (centerName: String, upiId: String, defaultFee: String) -> Unit,
    onExportJsonBackup: () -> Unit,
    onExportCsvReport: () -> Unit,
    onShareSummary: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddStaffDialog by remember { mutableStateOf(false) }
    var staffToEdit by remember { mutableStateOf<StaffMember?>(null) }
    var staffToDelete by remember { mutableStateOf<StaffMember?>(null) }

    var centerName by remember { mutableStateOf(centerSettings?.centerName ?: "My Tuition Center") }
    var upiId by remember { mutableStateOf(centerSettings?.upiId ?: "") }
    var defaultFee by remember { mutableStateOf((centerSettings?.defaultMonthlyFee ?: 1000L).toString()) }

    LaunchedEffect(centerSettings) {
        if (centerSettings != null) {
            centerName = centerSettings.centerName
            upiId = centerSettings.upiId
            defaultFee = centerSettings.defaultMonthlyFee.toString()
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Teachers & Roles Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = lbl("Teachers & Roles", "शिक्षक और भूमिकाएँ", lang),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = lbl(
                            "Add a teacher's Google email so they can log in from their own Android phone.",
                            "शिक्षक का Google ईमेल जोड़ें ताकि वे अपने फोन से लॉगिन कर सकें।",
                            lang
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { showAddStaffDialog = true },
                    modifier = Modifier.testTag("add_teacher_button")
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(lbl("Add", "जोड़ें", lang))
                }
            }
        }

        items(staffList, key = { it.email }) { staff ->
            val isSelf = staff.email.equals(currentEmail, ignoreCase = true)
            StaffCard(
                staff = staff,
                isSelf = isSelf,
                lang = lang,
                onEdit = { staffToEdit = staff },
                onDelete = { staffToDelete = staff }
            )
        }

        // 2. Backup & Export Card
        item {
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
                    Text(
                        text = lbl("Backup & Export Data", "बैकअप और डेटा एक्सपोर्ट", lang),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = RoyalBlue
                    )
                    Text(
                        text = lbl(
                            "Download a complete JSON backup or Excel-compatible CSV fee report to your phone storage or Google Drive.",
                            "अपने फोन या Google Drive में पूरा JSON बैकअप या CSV फीस रिपोर्ट सेव करें।",
                            lang
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onExportJsonBackup,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_json_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("JSON Backup")
                        }
                        OutlinedButton(
                            onClick = onExportCsvReport,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_csv_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("CSV Report")
                        }
                    }
                    OutlinedButton(
                        onClick = onShareSummary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(lbl("Share Backup Summary", "बैकअप सारांश शेयर करें", lang))
                    }
                }
            }
        }

        // 3. Tuition Center Settings
        item {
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
                    Text(
                        text = lbl("Tuition Center Settings", "ट्यूशन सेंटर सेटिंग्स", lang),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = RoyalBlue
                    )
                    OutlinedTextField(
                        value = centerName,
                        onValueChange = { centerName = it },
                        label = { Text(lbl("Center Name", "ट्यूशन का नाम", lang)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = defaultFee,
                        onValueChange = { defaultFee = it.filter { c -> c.isDigit() } },
                        label = { Text(lbl("Default Monthly Fee (₹)", "डिफ़ॉल्ट मासिक फीस (₹)", lang)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = upiId,
                        onValueChange = { upiId = it },
                        label = { Text(lbl("Center UPI ID", "सेंटर UPI आईडी", lang)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onUpdateCenterSettings(centerName, upiId, defaultFee) },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_center_settings_button")
                    ) {
                        Text(lbl("Save Center Settings", "सेटिंग्स सहेजें", lang))
                    }
                }
            }
        }

        // 4. Multi-Phone Deployment & Firebase Info Guide
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = SoftBlueTint.copy(alpha = 0.6f)),
                border = BorderStroke(1.dp, RoyalBlue.copy(alpha = 0.2f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.CloudDone, contentDescription = null, tint = RoyalBlue)
                        Text(
                            text = lbl("Multi-Phone Teacher Onboarding", "अन्य फोन पर शिक्षकों को कैसे जोड़ें", lang),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = RoyalBlue
                        )
                    }
                    Text(
                        text = "1. Tap 'Add' above and enter each teacher's Google email address with Role = Teacher.\n" +
                            "2. Install My Tuition APK on the teacher's Android phone.\n" +
                            "3. Have the teacher tap 'Sign in with Google' using that same email.\n" +
                            "4. All phones sync live with Cloud Firestore while security rules block teachers from editing/deleting students.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }

    if (showAddStaffDialog) {
        AddEditStaffDialog(
            existing = null,
            isBusy = isBusy,
            lang = lang,
            onDismiss = { showAddStaffDialog = false },
            onSave = { email, name, phone, subject, role, active ->
                onSaveStaff(email, name, phone, subject, role, active, false) {
                    showAddStaffDialog = false
                }
            }
        )
    }

    if (staffToEdit != null) {
        val editing = staffToEdit!!
        AddEditStaffDialog(
            existing = editing,
            isBusy = isBusy,
            lang = lang,
            onDismiss = { staffToEdit = null },
            onSave = { email, name, phone, subject, role, active ->
                onSaveStaff(email, name, phone, subject, role, active, true) {
                    staffToEdit = null
                }
            }
        )
    }

    if (staffToDelete != null) {
        val target = staffToDelete!!
        ConfirmationDeleteDialog(
            title = lbl("Remove Staff Member?", "शिक्षक हटाएँ?", lang),
            message = lbl(
                "Remove ${target.name} (${target.email}) from My Tuition access?",
                "क्या आप ${target.name} (${target.email}) की एक्सेस हटाना चाहते हैं?",
                lang
            ),
            lang = lang,
            onConfirm = {
                onDeleteStaff(target.email)
                staffToDelete = null
            },
            onDismiss = { staffToDelete = null }
        )
    }
}

@Composable
private fun StaffCard(
    staff: StaffMember,
    isSelf: Boolean,
    lang: AppLanguage,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isAdminRole = staff.parsedRole == UserRole.ADMIN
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
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(if (isAdminRole) SoftBlueTint else EmeraldContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isAdminRole) Icons.Default.AdminPanelSettings else Icons.Default.Info,
                        contentDescription = null,
                        tint = if (isAdminRole) RoyalBlue else EmeraldSuccess,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (isSelf) "${staff.name} (You)" else staff.name,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        StatusPill(
                            text = if (isAdminRole) lbl("Admin", "एडमिन", lang) else lbl("Teacher", "शिक्षक", lang),
                            backgroundColor = if (isAdminRole) SoftBlueTint else EmeraldContainer,
                            contentColor = if (isAdminRole) RoyalBlue else EmeraldSuccess
                        )
                    }
                    Text(
                        text = staff.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (staff.subject.isNotBlank() || staff.phone.isNotBlank()) {
                        Text(
                            text = listOf(staff.subject, staff.phone).filter { it.isNotBlank() }.joinToString(" • "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit Staff", tint = RoyalBlue)
                }
                if (!isSelf) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Staff", tint = CrimsonError)
                    }
                }
            }
        }
    }
}

@Composable
private fun AddEditStaffDialog(
    existing: StaffMember?,
    isBusy: Boolean,
    lang: AppLanguage,
    onDismiss: () -> Unit,
    onSave: (
        email: String,
        name: String,
        phone: String,
        subject: String,
        role: UserRole,
        active: Boolean
    ) -> Unit
) {
    var email by remember { mutableStateOf(existing?.email ?: "") }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var subject by remember { mutableStateOf(existing?.subject ?: "") }
    var role by remember { mutableStateOf(existing?.parsedRole ?: UserRole.TEACHER) }
    var active by remember { mutableStateOf(existing?.active ?: true) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (existing == null) lbl("Add Teacher / Admin", "शिक्षक / एडमिन जोड़ें", lang)
                else lbl("Edit Staff Member", "स्टाफ संपादित करें", lang)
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
                    value = email,
                    onValueChange = { email = it; validationError = null },
                    enabled = existing == null,
                    label = { Text(lbl("Google Email *", "Google ईमेल *", lang)) },
                    placeholder = { Text("teacher@gmail.com") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_email_input")
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; validationError = null },
                    label = { Text(lbl("Full Name *", "पूरा नाम *", lang)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_name_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.filter { c -> c.isDigit() }.take(13) },
                    label = { Text(lbl("Mobile (Optional)", "मोबाइल (वैकल्पिक)", lang)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text(lbl("Subject / Batch (Optional)", "विषय / बैच (वैकल्पिक)", lang)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = role == UserRole.TEACHER,
                        onClick = { role = UserRole.TEACHER },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) {
                        Text(lbl("Teacher", "शिक्षक", lang))
                    }
                    SegmentedButton(
                        selected = role == UserRole.ADMIN,
                        onClick = { role = UserRole.ADMIN },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) {
                        Text(lbl("Admin", "एडमिन", lang))
                    }
                }
                if (existing != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(lbl("Active Access", "सक्रिय एक्सेस", lang))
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
                    val err = TuitionCalculator.validateStaffForm(email, name, phone, subject)
                    if (err != null) {
                        validationError = err
                    } else {
                        onSave(email, name, phone, subject, role, active)
                    }
                },
                enabled = !isBusy,
                modifier = Modifier.testTag("save_staff_button")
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
