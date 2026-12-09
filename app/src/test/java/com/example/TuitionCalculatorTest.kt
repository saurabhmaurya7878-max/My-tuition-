package com.example

import com.example.domain.BackupExporter
import com.example.domain.TuitionCalculator
import com.example.model.CenterSettings
import com.example.model.FeePayment
import com.example.model.FeeStatus
import com.example.model.PaymentMethod
import com.example.model.StaffMember
import com.example.model.Student
import com.example.model.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class TuitionCalculatorTest {

    private fun millisFor(year: Int, month: Int, day: Int = 5): Long {
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 10)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun `pending fees and partial payments compute accurately across months`() {
        val student = Student(
            id = "s1",
            name = "Aarav Kumar",
            mobile = "9876543210",
            className = "Class 10",
            rollNumber = "101",
            monthlyFee = 1500L,
            admissionDate = millisFor(2026, 10, 1),
            active = true
        )
        val payments = listOf(
            FeePayment(
                id = "p1",
                studentId = "s1",
                studentName = "Aarav Kumar",
                month = 10,
                year = 2026,
                amount = 1500L,
                paymentMethod = PaymentMethod.CASH.name,
                paymentDate = millisFor(2026, 10, 10)
            ),
            FeePayment(
                id = "p2",
                studentId = "s1",
                studentName = "Aarav Kumar",
                month = 11,
                year = 2026,
                amount = 500L,
                paymentMethod = PaymentMethod.ONLINE_UPI.name,
                paymentDate = millisFor(2026, 11, 8)
            )
        )

        val breakdown = TuitionCalculator.calculateStudentBreakdown(student, payments, upToMonth = 12, upToYear = 2026)
        // Oct (1500) + Nov (1500) + Dec (1500) = 4500 expected
        assertEquals(4500L, breakdown.totalExpected)
        // 1500 + 500 = 2000 paid
        assertEquals(2000L, breakdown.totalPaid)
        // Pending: Oct=0, Nov=1000, Dec=1500 -> 2500
        assertEquals(2500L, breakdown.totalPending)
        assertEquals(3, breakdown.monthlyStatuses.size)
        assertEquals(FeeStatus.UNPAID, breakdown.monthlyStatuses[0].status) // Dec
        assertEquals(FeeStatus.PARTIAL, breakdown.monthlyStatuses[1].status) // Nov
        assertEquals(FeeStatus.PAID, breakdown.monthlyStatuses[2].status) // Oct
    }

    @Test
    fun `duplicate payment and overpayment validation prevents bad entries`() {
        val student = Student(
            id = "s1",
            name = "Priya Singh",
            mobile = "9811122233",
            className = "Class 9",
            rollNumber = "902",
            monthlyFee = 1200L,
            admissionDate = millisFor(2026, 11, 1),
            active = true
        )
        val payDate = millisFor(2026, 12, 9)
        val existing = listOf(
            FeePayment(
                id = "p1",
                studentId = "s1",
                month = 12,
                year = 2026,
                amount = 600L,
                paymentMethod = PaymentMethod.CASH.name,
                paymentDate = payDate
            )
        )

        // Same day, same amount, same method -> duplicate rejected
        val dupErr = TuitionCalculator.validatePaymentForm(
            student = student,
            month = 12,
            year = 2026,
            amountText = "600",
            method = PaymentMethod.CASH,
            paymentDateMillis = payDate,
            existingPayments = existing,
            note = ""
        )
        assertNotNull(dupErr)

        // Overpayment > remaining 600 -> rejected
        val overErr = TuitionCalculator.validatePaymentForm(
            student = student,
            month = 12,
            year = 2026,
            amountText = "700",
            method = PaymentMethod.ONLINE_UPI,
            paymentDateMillis = payDate,
            existingPayments = existing,
            note = ""
        )
        assertNotNull(overErr)

        // Valid remaining partial payment via UPI -> allowed
        val validErr = TuitionCalculator.validatePaymentForm(
            student = student,
            month = 12,
            year = 2026,
            amountText = "600",
            method = PaymentMethod.ONLINE_UPI,
            paymentDateMillis = payDate,
            existingPayments = existing,
            note = "UPI Ref 123"
        )
        assertNull(validErr)
    }

    @Test
    fun `dashboard metrics and monthly reports calculate cash online and pending accurately`() {
        val students = listOf(
            Student(id = "s1", name = "A", mobile = "9999999991", className = "10", rollNumber = "1", monthlyFee = 1000L, admissionDate = millisFor(2026, 12, 1), active = true),
            Student(id = "s2", name = "B", mobile = "9999999992", className = "10", rollNumber = "2", monthlyFee = 1500L, admissionDate = millisFor(2026, 12, 1), active = true)
        )
        val staff = listOf(
            StaffMember(email = "a@b.com", name = "Admin", role = UserRole.ADMIN.name, active = true),
            StaffMember(email = "t@b.com", name = "Teacher", role = UserRole.TEACHER.name, active = true),
            StaffMember(email = "old@b.com", name = "Inactive", role = UserRole.TEACHER.name, active = false)
        )
        val payments = listOf(
            FeePayment(id = "p1", studentId = "s1", month = 12, year = 2026, amount = 1000L, paymentMethod = PaymentMethod.CASH.name, paymentDate = millisFor(2026, 12, 5)),
            FeePayment(id = "p2", studentId = "s2", month = 12, year = 2026, amount = 500L, paymentMethod = PaymentMethod.ONLINE_UPI.name, paymentDate = millisFor(2026, 12, 6))
        )

        val metrics = TuitionCalculator.buildDashboardMetrics(students, staff, payments, 12, 2026)
        assertEquals(2, metrics.totalStudents)
        assertEquals(2, metrics.totalTeachers)
        assertEquals(1500L, metrics.totalFeesCollected)
        assertEquals(1500L, metrics.feesCollectedThisMonth)
        assertEquals(1000L, metrics.totalPendingFees)
        assertEquals(1000L, metrics.cashThisMonth)
        assertEquals(500L, metrics.onlineThisMonth)

        val report = TuitionCalculator.buildMonthlyReport(students, payments, 12, 2026)
        assertEquals(1500L, report.totalCollected)
        assertEquals(1000L, report.cashCollected)
        assertEquals(500L, report.onlineCollected)
        assertEquals(1000L, report.totalPending)
        assertEquals(1, report.paidCount)
        assertEquals(1, report.partialCount)
        assertEquals(0, report.unpaidCount)
    }

    @Test
    fun `json backup and csv export contain students and payments`() {
        val center = CenterSettings(centerName = "Vidya Tuition", ownerEmail = "admin@test.com", defaultMonthlyFee = 1200L)
        val students = listOf(Student(id = "s1", name = "Rohan", mobile = "9876543210", className = "9", rollNumber = "1", monthlyFee = 1200L, admissionDate = 1700000000000L))
        val payments = listOf(FeePayment(id = "p1", studentId = "s1", studentName = "Rohan", studentClass = "9", month = 12, year = 2026, amount = 1200L, paymentMethod = "CASH", paymentDate = 1700000000000L))
        val staff = listOf(StaffMember(email = "admin@test.com", name = "Admin", role = "ADMIN", active = true))

        val json = BackupExporter.buildJsonBackup(center, students, payments, staff)
        assertTrue(json.contains("Vidya Tuition"))
        assertTrue(json.contains("Rohan"))

        val csv = BackupExporter.buildPaymentsCsv(students, payments)
        assertTrue(csv.contains("Payment ID,Student Name"))
        assertTrue(csv.contains("Rohan"))
    }
}
