package com.example.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.BackupExporter
import com.example.domain.TuitionCalculator
import com.example.domain.lbl
import com.example.model.UiState
import com.example.model.UserRole
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SoftBlueTint
import com.example.viewmodel.SessionAccessState
import com.example.viewmodel.TuitionViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class AppTab(
    val route: String,
    val labelEn: String,
    val labelHi: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD("dashboard", "Home", "होम", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    STUDENTS("students", "Students", "छात्र", Icons.Filled.Groups, Icons.Outlined.Groups),
    FEES("fees", "Fees", "फीस", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    REPORTS("reports", "Reports", "रिपोर्ट", Icons.Filled.BarChart, Icons.Outlined.BarChart),
    ADMIN("admin", "Admin", "एडमिन", Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TuitionAppShell(
    viewModel: TuitionViewModel,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val accessState by viewModel.accessState.collectAsStateWithLifecycle()
    val lang by viewModel.language.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    when (val access = accessState) {
        is SessionAccessState.Loading -> LoadingSessionScreen()
        is SessionAccessState.NeedsCenterSetup -> CenterSetupScreen(
            userEmail = viewModel.currentUserEmail,
            isBusy = isBusy,
            onInitializeCenter = { name, upi, fee ->
                viewModel.initializeCenter(name, upi, fee)
            },
            onSignOut = onSignOut
        )
        is SessionAccessState.Unauthorized -> UnauthorizedScreen(
            email = access.email,
            isDeactivated = access.isDeactivated,
            onRetry = { viewModel.retryAccessCheck() },
            onSignOut = onSignOut
        )
        is SessionAccessState.Error -> ErrorSessionScreen(
            message = access.message,
            onRetry = { viewModel.retryAccessCheck() },
            onSignOut = onSignOut
        )
        is SessionAccessState.Authorized -> {
            val centerState by viewModel.centerSettingsState.collectAsStateWithLifecycle()
            val studentsState by viewModel.studentsState.collectAsStateWithLifecycle()
            val paymentsState by viewModel.paymentsState.collectAsStateWithLifecycle()
            val staffState by viewModel.staffListState.collectAsStateWithLifecycle()
            val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
            val report by viewModel.monthlyReport.collectAsStateWithLifecycle()

            val centerSettings = (centerState as? UiState.Success)?.data
            val students = (studentsState as? UiState.Success)?.data ?: emptyList()
            val payments = (paymentsState as? UiState.Success)?.data ?: emptyList()
            val staffList = (staffState as? UiState.Success)?.data ?: emptyList()

            var currentTab by remember { mutableStateOf(AppTab.DASHBOARD) }
            var preselectedStudentId by remember { mutableStateOf<String?>(null) }

            val visibleTabs = remember(access.role) {
                if (access.role == UserRole.ADMIN) AppTab.entries
                else AppTab.entries.filter { it != AppTab.ADMIN }
            }
            if (currentTab !in visibleTabs) {
                currentTab = AppTab.DASHBOARD
            }

            // Storage Access Framework launchers (Zero broad permissions needed!)
            val jsonExportLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/json")
            ) { uri ->
                if (uri != null) {
                    val content = viewModel.buildJsonBackupString()
                    BackupExporter.writeToUri(context, uri, content)
                        .onSuccess { viewModel.notifyMessage("JSON Backup saved / बैकअप सहेजा गया") }
                        .onFailure { viewModel.notifyMessage("Export failed: ${it.localizedMessage}") }
                }
            }

            val csvExportLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("text/csv")
            ) { uri ->
                if (uri != null) {
                    val content = viewModel.buildCsvExportString()
                    BackupExporter.writeToUri(context, uri, content)
                        .onSuccess { viewModel.notifyMessage("CSV Report saved / CSV रिपोर्ट सहेजी गई") }
                        .onFailure { viewModel.notifyMessage("Export failed: ${it.localizedMessage}") }
                }
            }

            val shareSummary: () -> Unit = {
                val summaryText = buildString {
                    appendLine("${centerSettings?.centerName ?: "My Tuition"} - Fee Summary")
                    appendLine("Students: ${metrics.totalStudents} | Teachers: ${metrics.totalTeachers}")
                    appendLine("Total Collected: ${TuitionCalculator.formatInr(metrics.totalFeesCollected)}")
                    appendLine("This Month: ${TuitionCalculator.formatInr(metrics.feesCollectedThisMonth)} (Cash: ${TuitionCalculator.formatInr(metrics.cashThisMonth)}, UPI: ${TuitionCalculator.formatInr(metrics.onlineThisMonth)})")
                    appendLine("Total Pending: ${TuitionCalculator.formatInr(metrics.totalPendingFees)}")
                }
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "My Tuition Fee Report")
                    putExtra(Intent.EXTRA_TEXT, summaryText)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Share Report"))
            }

            val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 680.dp

                Scaffold(
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        CenterAlignedTopAppBar(
                            title = {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = centerSettings?.centerName?.takeIf { it.isNotBlank() } ?: "My Tuition",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = lbl(currentTab.labelEn, currentTab.labelHi, lang),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = RoyalBlue
                                    )
                                }
                            },
                            actions = {
                                Surface(
                                    onClick = { viewModel.cycleLanguage() },
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                                    color = SoftBlueTint,
                                    modifier = Modifier
                                        .padding(end = 4.dp)
                                        .testTag("language_toggle_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.Translate,
                                            contentDescription = "Switch Language",
                                            tint = RoyalBlue,
                                            modifier = Modifier.padding(end = 4.dp)
                                        )
                                        Text(
                                            text = lang.label,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = RoyalBlue
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = onSignOut,
                                    modifier = Modifier.testTag("sign_out_button")
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = lbl("Sign Out", "लॉगआउट", lang)
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        )
                    },
                    bottomBar = {
                        if (!useRail) {
                            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                                visibleTabs.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.labelEn
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = if (lang == com.example.model.AppLanguage.HINDI) tab.labelHi else tab.labelEn,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = RoyalBlue,
                                            selectedTextColor = RoyalBlue,
                                            indicatorColor = SoftBlueTint
                                        ),
                                        modifier = Modifier.testTag("nav_${tab.route}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useRail) {
                            NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                                visibleTabs.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.labelEn
                                            )
                                        },
                                        label = {
                                            Text(if (lang == com.example.model.AppLanguage.HINDI) tab.labelHi else tab.labelEn)
                                        }
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .widthIn(max = 920.dp)
                                    .fillMaxSize()
                            ) {
                                when (currentTab) {
                                    AppTab.DASHBOARD -> DashboardScreen(
                                        centerName = centerSettings?.centerName ?: "My Tuition",
                                        userName = access.displayName,
                                        role = access.role,
                                        metrics = metrics,
                                        lang = lang,
                                        onCollectFeeClick = { currentTab = AppTab.FEES },
                                        onStudentsClick = { currentTab = AppTab.STUDENTS },
                                        onReportsClick = { currentTab = AppTab.REPORTS }
                                    )
                                    AppTab.STUDENTS -> StudentsScreen(
                                        students = students,
                                        payments = payments,
                                        defaultMonthlyFee = centerSettings?.defaultMonthlyFee ?: 1000L,
                                        role = access.role,
                                        isBusy = isBusy,
                                        lang = lang,
                                        onSaveStudent = viewModel::saveStudent,
                                        onDeleteStudent = viewModel::deleteStudent,
                                        onCollectFeeForStudent = { student ->
                                            preselectedStudentId = student.id
                                            currentTab = AppTab.FEES
                                        }
                                    )
                                    AppTab.FEES -> FeesScreen(
                                        students = students,
                                        payments = payments,
                                        preselectedStudentId = preselectedStudentId,
                                        role = access.role,
                                        isBusy = isBusy,
                                        lang = lang,
                                        onClearPreselection = { preselectedStudentId = null },
                                        onRecordPayment = viewModel::recordPayment,
                                        onDeletePayment = viewModel::deletePayment
                                    )
                                    AppTab.REPORTS -> ReportsScreen(
                                        report = report,
                                        lang = lang,
                                        onMonthYearChange = viewModel::setReportMonthYear,
                                        onExportCsvClick = { csvExportLauncher.launch("my_tuition_report_$stamp.csv") },
                                        onShareSummaryClick = shareSummary
                                    )
                                    AppTab.ADMIN -> AdminSettingsScreen(
                                        currentEmail = access.email,
                                        centerSettings = centerSettings,
                                        staffList = staffList,
                                        isBusy = isBusy,
                                        lang = lang,
                                        onSaveStaff = viewModel::saveStaffMember,
                                        onDeleteStaff = viewModel::deleteStaffMember,
                                        onUpdateCenterSettings = viewModel::updateCenterSettings,
                                        onExportJsonBackup = { jsonExportLauncher.launch("my_tuition_backup_$stamp.json") },
                                        onExportCsvReport = { csvExportLauncher.launch("my_tuition_report_$stamp.csv") },
                                        onShareSummary = shareSummary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
