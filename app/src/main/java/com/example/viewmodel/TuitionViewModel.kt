package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.TuitionRepository
import com.example.data.unwrapFirestoreMessage
import com.example.domain.BackupExporter
import com.example.domain.TuitionCalculator
import com.example.model.AppLanguage
import com.example.model.CenterSettings
import com.example.model.DashboardMetrics
import com.example.model.FeePayment
import com.example.model.MonthlyReportSummary
import com.example.model.PaymentMethod
import com.example.model.StaffMember
import com.example.model.Student
import com.example.model.StudentFeeBreakdown
import com.example.model.UiState
import com.example.model.UserRole
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface SessionAccessState {
    data object Loading : SessionAccessState
    data object NeedsCenterSetup : SessionAccessState
    data class Unauthorized(val email: String, val isDeactivated: Boolean) : SessionAccessState
    data class Authorized(val role: UserRole, val displayName: String, val email: String) : SessionAccessState
    data class Error(val message: String) : SessionAccessState
}

@OptIn(ExperimentalCoroutinesApi::class)
class TuitionViewModel(
    private val repository: TuitionRepository,
    val currentUserId: String,
    val currentUserEmail: String,
    val currentUserDisplayName: String
) : ViewModel() {

    private val _language = MutableStateFlow(AppLanguage.BILINGUAL)
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private val _reportMonthYear = MutableStateFlow(TuitionCalculator.currentMonthYear())
    val reportMonthYear = _reportMonthYear.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _refreshTrigger = MutableStateFlow(0)

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private val isBootstrapAdmin = repository.isBootstrapAdminEmail(currentUserEmail)

    private val myStaffState: StateFlow<UiState<StaffMember?>> = repository.observeMyStaffProfile(currentUserEmail)
        .map<StaffMember?, UiState<StaffMember?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing staff profile", rootError)
            emit(UiState.Error(unwrapFirestoreMessage(rootError, "Failed to verify staff access")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val centerExistsState: StateFlow<Boolean?> = combine(myStaffState, _refreshTrigger) { staffState, _ ->
        staffState
    }.flatMapLatest { staffState ->
        when (staffState) {
            is UiState.Success -> {
                if (isBootstrapAdmin || (staffState.data != null && staffState.data.active)) {
                    flowOf(true)
                } else {
                    flowOf(repository.checkCenterExists().getOrNull())
                }
            }
            else -> flowOf(null)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null
    )

    val accessState: StateFlow<SessionAccessState> = combine(
        myStaffState,
        centerExistsState
    ) { staffState, centerExists ->
        when (staffState) {
            is UiState.Loading -> SessionAccessState.Loading
            is UiState.Error -> SessionAccessState.Error(staffState.message)
            is UiState.Success -> {
                val staff = staffState.data
                when {
                    isBootstrapAdmin -> {
                        val name = staff?.name?.takeIf { it.isNotBlank() }
                            ?: currentUserDisplayName.ifBlank { "Admin" }
                        SessionAccessState.Authorized(UserRole.ADMIN, name, currentUserEmail)
                    }
                    staff != null && staff.active -> {
                        SessionAccessState.Authorized(staff.parsedRole, staff.name, staff.email)
                    }
                    staff != null && !staff.active -> {
                        SessionAccessState.Unauthorized(currentUserEmail, isDeactivated = true)
                    }
                    centerExists == null -> SessionAccessState.Loading
                    !centerExists -> SessionAccessState.NeedsCenterSetup
                    else -> SessionAccessState.Unauthorized(currentUserEmail, isDeactivated = false)
                }
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = SessionAccessState.Loading
    )

    init {
        if (isBootstrapAdmin) {
            viewModelScope.launch {
                repository.ensureBootstrapAdminProfile(currentUserDisplayName)
            }
        }
        viewModelScope.launch {
            myStaffState.collect { state ->
                val staff = (state as? UiState.Success)?.data
                if (staff != null && staff.active && staff.uid != currentUserId) {
                    repository.linkStaffUidIfNeeded(staff)
                }
            }
        }
    }

    private val isAuthorizedFlow: Flow<Boolean> = accessState
        .map { it is SessionAccessState.Authorized }
        .distinctUntilChanged()

    val centerSettingsState: StateFlow<UiState<CenterSettings?>> = isAuthorizedFlow
        .flatMapLatest { authorized ->
            if (!authorized) flowOf(UiState.Loading)
            else repository.observeCenterSettings()
                .map<CenterSettings?, UiState<CenterSettings?>> { UiState.Success(it) }
                .catchFirestore("Failed to load center settings")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val studentsState: StateFlow<UiState<List<Student>>> = isAuthorizedFlow
        .flatMapLatest { authorized ->
            if (!authorized) flowOf(UiState.Loading)
            else repository.observeStudents()
                .map<List<Student>, UiState<List<Student>>> { UiState.Success(it) }
                .catchFirestore("Failed to load students")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val paymentsState: StateFlow<UiState<List<FeePayment>>> = isAuthorizedFlow
        .flatMapLatest { authorized ->
            if (!authorized) flowOf(UiState.Loading)
            else repository.observePayments()
                .map<List<FeePayment>, UiState<List<FeePayment>>> { UiState.Success(it) }
                .catchFirestore("Failed to load payments")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val staffListState: StateFlow<UiState<List<StaffMember>>> = isAuthorizedFlow
        .flatMapLatest { authorized ->
            if (!authorized) flowOf(UiState.Loading)
            else repository.observeStaff()
                .map<List<StaffMember>, UiState<List<StaffMember>>> { UiState.Success(it) }
                .catchFirestore("Failed to load teachers")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(
        studentsState,
        staffListState,
        paymentsState
    ) { studentsUi, staffUi, paymentsUi ->
        val students = (studentsUi as? UiState.Success)?.data ?: emptyList()
        val staff = (staffUi as? UiState.Success)?.data ?: emptyList()
        val payments = (paymentsUi as? UiState.Success)?.data ?: emptyList()
        val now = TuitionCalculator.currentMonthYear()
        TuitionCalculator.buildDashboardMetrics(students, staff, payments, now.month, now.year)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        DashboardMetrics()
    )

    val monthlyReport: StateFlow<MonthlyReportSummary> = combine(
        studentsState,
        paymentsState,
        _reportMonthYear
    ) { studentsUi, paymentsUi, monthYear ->
        val students = (studentsUi as? UiState.Success)?.data ?: emptyList()
        val payments = (paymentsUi as? UiState.Success)?.data ?: emptyList()
        TuitionCalculator.buildMonthlyReport(students, payments, monthYear.month, monthYear.year)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        TuitionCalculator.buildMonthlyReport(
            emptyList(),
            emptyList(),
            TuitionCalculator.currentMonthYear().month,
            TuitionCalculator.currentMonthYear().year
        )
    )

    fun getStudentBreakdown(student: Student): StudentFeeBreakdown {
        val payments = (paymentsState.value as? UiState.Success)?.data ?: emptyList()
        val now = TuitionCalculator.currentMonthYear()
        return TuitionCalculator.calculateStudentBreakdown(student, payments, now.month, now.year)
    }

    fun setLanguage(lang: AppLanguage) {
        _language.value = lang
    }

    fun cycleLanguage() {
        val all = AppLanguage.entries
        val next = (all.indexOf(_language.value) + 1) % all.size
        _language.value = all[next]
    }

    fun setReportMonthYear(month: Int, year: Int) {
        _reportMonthYear.value = com.example.model.MonthYear(month, year)
    }

    fun retryAccessCheck() {
        _refreshTrigger.value += 1
    }

    fun initializeCenter(
        centerName: String,
        upiId: String,
        defaultFeeText: String,
        onSuccess: () -> Unit = {}
    ) {
        val fee = defaultFeeText.trim().toLongOrNull() ?: 1000L
        if (centerName.trim().length !in 2..80) {
            emitEvent("Enter a valid Tuition Center name (2–80 chars)")
            return
        }
        runAction {
            repository.initializeCenterAsAdmin(centerName, upiId, fee, currentUserDisplayName)
                .onSuccess {
                    emitEvent("Tuition center initialized! Welcome Admin.")
                    onSuccess()
                }
                .onFailure { emitEvent(unwrapFirestoreMessage(it, "Failed to initialize center")) }
        }
    }

    fun updateCenterSettings(centerName: String, upiId: String, defaultFeeText: String) {
        val fee = defaultFeeText.trim().toLongOrNull()
        if (centerName.trim().length !in 2..80) {
            emitEvent("Center name must be 2–80 characters")
            return
        }
        if (fee == null || fee < 0L || fee > 500_000L) {
            emitEvent("Default fee must be ₹0–₹5,00,000")
            return
        }
        runAction {
            repository.updateCenterSettings(centerName, upiId, fee)
                .onSuccess { emitEvent("Settings updated / सेटिंग्स अपडेट हो गईं") }
                .onFailure { emitEvent(unwrapFirestoreMessage(it, "Failed to update settings")) }
        }
    }

    fun saveStudent(
        studentId: String?,
        name: String,
        mobile: String,
        className: String,
        rollNumber: String,
        monthlyFeeText: String,
        admissionDate: Long,
        active: Boolean = true,
        onSuccess: () -> Unit
    ) {
        val error = TuitionCalculator.validateStudentForm(
            name, mobile, className, rollNumber, monthlyFeeText, admissionDate
        )
        if (error != null) {
            emitEvent(error)
            return
        }
        val fee = monthlyFeeText.trim().toLong()
        runAction {
            repository.upsertStudent(
                studentId = studentId,
                name = name,
                mobile = mobile,
                className = className,
                rollNumber = rollNumber,
                monthlyFee = fee,
                admissionDate = admissionDate,
                active = active
            ).onSuccess {
                emitEvent(if (studentId == null) "Student added / छात्र जोड़ा गया" else "Student updated / छात्र अपडेट हुआ")
                onSuccess()
            }.onFailure {
                emitEvent(unwrapFirestoreMessage(it, "Failed to save student"))
            }
        }
    }

    fun deleteStudent(studentId: String, onSuccess: () -> Unit = {}) {
        runAction {
            repository.deleteStudent(studentId)
                .onSuccess {
                    emitEvent("Student deleted / छात्र हटाया गया")
                    onSuccess()
                }
                .onFailure { emitEvent(unwrapFirestoreMessage(it, "Failed to delete student")) }
        }
    }

    fun recordPayment(
        student: Student?,
        month: Int,
        year: Int,
        amountText: String,
        method: PaymentMethod,
        paymentDate: Long,
        note: String,
        onSuccess: () -> Unit
    ) {
        val existingPayments = (paymentsState.value as? UiState.Success)?.data ?: emptyList()
        val error = TuitionCalculator.validatePaymentForm(
            student = student,
            month = month,
            year = year,
            amountText = amountText,
            method = method,
            paymentDateMillis = paymentDate,
            existingPayments = existingPayments,
            note = note
        )
        if (error != null) {
            emitEvent(error)
            return
        }
        val recorderName = (accessState.value as? SessionAccessState.Authorized)?.displayName
            ?: currentUserDisplayName.ifBlank { currentUserEmail.substringBefore("@") }

        runAction {
            repository.recordPayment(
                student = student!!,
                month = month,
                year = year,
                amount = amountText.trim().toLong(),
                method = method,
                paymentDate = paymentDate,
                note = note,
                recorderName = recorderName
            ).onSuccess {
                emitEvent("Fee payment saved / फीस भुगतान दर्ज हो गया")
                onSuccess()
            }.onFailure {
                emitEvent(unwrapFirestoreMessage(it, "Failed to save payment"))
            }
        }
    }

    fun deletePayment(paymentId: String) {
        runAction {
            repository.deletePayment(paymentId)
                .onSuccess { emitEvent("Payment deleted / भुगतान हटाया गया") }
                .onFailure { emitEvent(unwrapFirestoreMessage(it, "Failed to delete payment")) }
        }
    }

    fun saveStaffMember(
        email: String,
        name: String,
        phone: String,
        subject: String,
        role: UserRole,
        active: Boolean,
        isEdit: Boolean,
        onSuccess: () -> Unit
    ) {
        val error = TuitionCalculator.validateStaffForm(email, name, phone, subject)
        if (error != null) {
            emitEvent(error)
            return
        }
        runAction {
            repository.saveStaffMember(email, name, phone, subject, role, active, isEdit)
                .onSuccess {
                    emitEvent(if (isEdit) "Teacher updated / शिक्षक अपडेट हुए" else "Teacher added / शिक्षक जोड़े गए")
                    onSuccess()
                }
                .onFailure { emitEvent(unwrapFirestoreMessage(it, "Failed to save teacher")) }
        }
    }

    fun deleteStaffMember(email: String) {
        runAction {
            repository.deleteStaffMember(email)
                .onSuccess { emitEvent("Teacher removed / शिक्षक हटाए गए") }
                .onFailure { emitEvent(unwrapFirestoreMessage(it, "Failed to remove teacher")) }
        }
    }

    fun buildJsonBackupString(): String {
        val center = (centerSettingsState.value as? UiState.Success)?.data
        val students = (studentsState.value as? UiState.Success)?.data ?: emptyList()
        val payments = (paymentsState.value as? UiState.Success)?.data ?: emptyList()
        val staff = (staffListState.value as? UiState.Success)?.data ?: emptyList()
        return BackupExporter.buildJsonBackup(center, students, payments, staff)
    }

    fun buildCsvExportString(): String {
        val students = (studentsState.value as? UiState.Success)?.data ?: emptyList()
        val payments = (paymentsState.value as? UiState.Success)?.data ?: emptyList()
        return BackupExporter.buildPaymentsCsv(students, payments)
    }

    fun notifyMessage(message: String) {
        emitEvent(message)
    }

    private fun runAction(block: suspend () -> Unit) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                block()
            } finally {
                _isBusy.value = false
            }
        }
    }

    private fun emitEvent(msg: String) {
        _events.tryEmit(msg)
    }

    private fun <T> Flow<UiState<T>>.catchFirestore(fallbackMsg: String): Flow<UiState<T>> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, fallbackMsg, rootError)
            emit(UiState.Error(unwrapFirestoreMessage(rootError, fallbackMsg)))
        }

    private companion object {
        const val TAG = "TuitionVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
