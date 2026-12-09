package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(val displayEn: String, val displayHi: String) {
    ADMIN("Admin", "एडमिन"),
    TEACHER("Teacher", "शिक्षक");

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: TEACHER
    }
}

enum class PaymentMethod(val displayEn: String, val displayHi: String) {
    CASH("Cash", "नकद"),
    ONLINE_UPI("Online (UPI)", "ऑनलाइन (UPI)");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CASH
    }
}

enum class AppLanguage(val label: String) {
    BILINGUAL("EN + हिं"),
    ENGLISH("English"),
    HINDI("हिन्दी")
}

enum class FeeStatus(val displayEn: String, val displayHi: String) {
    PAID("Paid", "पूर्ण भुगतान"),
    PARTIAL("Partial", "आंशिक भुगतान"),
    UNPAID("Unpaid", "बकाया")
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class CenterSettings(
    @DocumentId val id: String = "",
    val centerName: String = "",
    val ownerUid: String = "",
    val ownerEmail: String = "",
    val upiId: String = "",
    val defaultMonthlyFee: Long = 1000L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StaffMember(
    @DocumentId val id: String = "",
    val email: String = "",
    val name: String = "",
    val phone: String = "",
    val subject: String = "",
    val role: String = UserRole.TEACHER.name,
    val active: Boolean = true,
    val uid: String = "",
    val addedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: UserRole get() = UserRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class Student(
    @DocumentId val id: String = "",
    val name: String = "",
    val mobile: String = "",
    val className: String = "",
    val rollNumber: String = "",
    val monthlyFee: Long = 0L,
    val admissionDate: Long = 0L,
    val active: Boolean = true,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FeePayment(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val studentClass: String = "",
    val studentMobile: String = "",
    val month: Int = 1,
    val year: Int = 2026,
    val amount: Long = 0L,
    val paymentMethod: String = PaymentMethod.CASH.name,
    val paymentDate: Long = 0L,
    val note: String = "",
    val recordedByUid: String = "",
    val recordedByName: String = "",
    val recordedByEmail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedMethod: PaymentMethod get() = PaymentMethod.fromRaw(paymentMethod)
}

data class MonthYear(val month: Int, val year: Int)

data class StudentMonthlyFeeStatus(
    val student: Student,
    val month: Int,
    val year: Int,
    val expectedFee: Long,
    val paidAmount: Long,
    val pendingAmount: Long,
    val status: FeeStatus,
    val payments: List<FeePayment>
)

data class StudentFeeBreakdown(
    val student: Student,
    val totalExpected: Long,
    val totalPaid: Long,
    val totalPending: Long,
    val monthlyStatuses: List<StudentMonthlyFeeStatus>
)

data class DashboardMetrics(
    val totalStudents: Int = 0,
    val totalTeachers: Int = 0,
    val totalFeesCollected: Long = 0L,
    val feesCollectedThisMonth: Long = 0L,
    val totalPendingFees: Long = 0L,
    val cashThisMonth: Long = 0L,
    val onlineThisMonth: Long = 0L,
    val recentPayments: List<FeePayment> = emptyList()
)

data class MonthlyCollectionPoint(
    val month: Int,
    val year: Int,
    val label: String,
    val totalCollected: Long,
    val cashCollected: Long,
    val onlineCollected: Long
)

data class MonthlyReportSummary(
    val month: Int,
    val year: Int,
    val totalCollected: Long,
    val cashCollected: Long,
    val onlineCollected: Long,
    val totalExpected: Long,
    val totalPending: Long,
    val paidCount: Int,
    val partialCount: Int,
    val unpaidCount: Int,
    val studentStatuses: List<StudentMonthlyFeeStatus>,
    val monthlyTrend: List<MonthlyCollectionPoint>
)
