package com.example.domain

import com.example.model.DashboardMetrics
import com.example.model.FeePayment
import com.example.model.FeeStatus
import com.example.model.MonthYear
import com.example.model.MonthlyCollectionPoint
import com.example.model.MonthlyReportSummary
import com.example.model.PaymentMethod
import com.example.model.StaffMember
import com.example.model.Student
import com.example.model.StudentFeeBreakdown
import com.example.model.StudentMonthlyFeeStatus
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object TuitionCalculator {

    private val indianLocale = Locale("en", "IN")

    fun currentMonthYear(nowMillis: Long = System.currentTimeMillis()): MonthYear {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return MonthYear(
            month = cal.get(Calendar.MONTH) + 1,
            year = cal.get(Calendar.YEAR)
        )
    }

    fun monthYearFromMillis(millis: Long): MonthYear {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return MonthYear(
            month = cal.get(Calendar.MONTH) + 1,
            year = cal.get(Calendar.YEAR)
        )
    }

    fun monthsBetweenInclusive(startMillis: Long, endMonth: Int, endYear: Int): List<MonthYear> {
        if (startMillis <= 0L) return listOf(MonthYear(endMonth, endYear))
        val start = monthYearFromMillis(startMillis)
        val startIndex = start.year * 12 + (start.month - 1)
        val endIndex = endYear * 12 + (endMonth - 1)
        if (startIndex > endIndex) return emptyList()

        val result = ArrayList<MonthYear>(endIndex - startIndex + 1)
        for (idx in startIndex..endIndex) {
            val y = idx / 12
            val m = (idx % 12) + 1
            result.add(MonthYear(m, y))
        }
        return result
    }

    fun isStudentEligibleForMonth(student: Student, month: Int, year: Int): Boolean {
        if (!student.active) return false
        if (student.admissionDate <= 0L) return true
        val adm = monthYearFromMillis(student.admissionDate)
        val admIndex = adm.year * 12 + (adm.month - 1)
        val targetIndex = year * 12 + (month - 1)
        return admIndex <= targetIndex
    }

    fun calculateMonthlyStatusForStudent(
        student: Student,
        payments: List<FeePayment>,
        month: Int,
        year: Int
    ): StudentMonthlyFeeStatus {
        val monthPayments = payments.filter {
            it.studentId == student.id && it.month == month && it.year == year
        }
        val paid = monthPayments.sumOf { it.amount }
        val expected = student.monthlyFee.coerceAtLeast(0L)
        val pending = (expected - paid).coerceAtLeast(0L)
        val status = when {
            expected == 0L || paid >= expected -> FeeStatus.PAID
            paid > 0L -> FeeStatus.PARTIAL
            else -> FeeStatus.UNPAID
        }
        return StudentMonthlyFeeStatus(
            student = student,
            month = month,
            year = year,
            expectedFee = expected,
            paidAmount = paid,
            pendingAmount = pending,
            status = status,
            payments = monthPayments.sortedByDescending { it.paymentDate }
        )
    }

    fun calculateStudentBreakdown(
        student: Student,
        payments: List<FeePayment>,
        upToMonth: Int,
        upToYear: Int
    ): StudentFeeBreakdown {
        val studentPayments = payments.filter { it.studentId == student.id }
        val months = monthsBetweenInclusive(student.admissionDate, upToMonth, upToYear)
        val statuses = months.map { (m, y) ->
            calculateMonthlyStatusForStudent(student, studentPayments, m, y)
        }.reversed()

        val totalExpected = statuses.sumOf { it.expectedFee }
        val totalPaid = studentPayments.sumOf { it.amount }
        val totalPending = statuses.sumOf { it.pendingAmount }

        return StudentFeeBreakdown(
            student = student,
            totalExpected = totalExpected,
            totalPaid = totalPaid,
            totalPending = totalPending,
            monthlyStatuses = statuses
        )
    }

    fun buildDashboardMetrics(
        students: List<Student>,
        staff: List<StaffMember>,
        payments: List<FeePayment>,
        currentMonth: Int,
        currentYear: Int
    ): DashboardMetrics {
        val activeStudents = students.filter { it.active }
        val activeTeachers = staff.count { it.active }
        val totalCollected = payments.sumOf { it.amount }
        val thisMonthPayments = payments.filter { it.month == currentMonth && it.year == currentYear }
        val collectedThisMonth = thisMonthPayments.sumOf { it.amount }
        val cashThisMonth = thisMonthPayments
            .filter { it.parsedMethod == PaymentMethod.CASH }
            .sumOf { it.amount }
        val onlineThisMonth = thisMonthPayments
            .filter { it.parsedMethod == PaymentMethod.ONLINE_UPI }
            .sumOf { it.amount }

        val totalPending = activeStudents.sumOf { student ->
            calculateStudentBreakdown(student, payments, currentMonth, currentYear).totalPending
        }

        val recent = payments.sortedWith(
            compareByDescending<FeePayment> { it.paymentDate }
                .thenByDescending { it.createdAt?.seconds ?: 0L }
        ).take(8)

        return DashboardMetrics(
            totalStudents = activeStudents.size,
            totalTeachers = activeTeachers,
            totalFeesCollected = totalCollected,
            feesCollectedThisMonth = collectedThisMonth,
            totalPendingFees = totalPending,
            cashThisMonth = cashThisMonth,
            onlineThisMonth = onlineThisMonth,
            recentPayments = recent
        )
    }

    fun buildMonthlyReport(
        students: List<Student>,
        payments: List<FeePayment>,
        month: Int,
        year: Int
    ): MonthlyReportSummary {
        val monthPayments = payments.filter { it.month == month && it.year == year }
        val totalCollected = monthPayments.sumOf { it.amount }
        val cashCollected = monthPayments
            .filter { it.parsedMethod == PaymentMethod.CASH }
            .sumOf { it.amount }
        val onlineCollected = monthPayments
            .filter { it.parsedMethod == PaymentMethod.ONLINE_UPI }
            .sumOf { it.amount }

        val eligibleStudents = students.filter { isStudentEligibleForMonth(it, month, year) }
            .sortedBy { it.name.lowercase() }
        val statuses = eligibleStudents.map { student ->
            calculateMonthlyStatusForStudent(student, monthPayments, month, year)
        }

        val totalExpected = statuses.sumOf { it.expectedFee }
        val totalPending = statuses.sumOf { it.pendingAmount }
        val paidCount = statuses.count { it.status == FeeStatus.PAID }
        val partialCount = statuses.count { it.status == FeeStatus.PARTIAL }
        val unpaidCount = statuses.count { it.status == FeeStatus.UNPAID }

        val targetIdx = year * 12 + (month - 1)
        val trend = ((targetIdx - 5)..targetIdx).map { idx ->
            val y = idx / 12
            val m = (idx % 12) + 1
            val pts = payments.filter { it.month == m && it.year == y }
            MonthlyCollectionPoint(
                month = m,
                year = y,
                label = shortMonthLabel(m),
                totalCollected = pts.sumOf { it.amount },
                cashCollected = pts.filter { it.parsedMethod == PaymentMethod.CASH }.sumOf { it.amount },
                onlineCollected = pts.filter { it.parsedMethod == PaymentMethod.ONLINE_UPI }.sumOf { it.amount }
            )
        }

        return MonthlyReportSummary(
            month = month,
            year = year,
            totalCollected = totalCollected,
            cashCollected = cashCollected,
            onlineCollected = onlineCollected,
            totalExpected = totalExpected,
            totalPending = totalPending,
            paidCount = paidCount,
            partialCount = partialCount,
            unpaidCount = unpaidCount,
            studentStatuses = statuses,
            monthlyTrend = trend
        )
    }

    fun validateStudentForm(
        name: String,
        mobile: String,
        className: String,
        rollNumber: String,
        monthlyFeeText: String,
        admissionDateMillis: Long
    ): String? {
        val cleanName = name.trim()
        val cleanMobile = mobile.trim()
        val cleanClass = className.trim()
        val cleanRoll = rollNumber.trim()
        val fee = monthlyFeeText.trim().toLongOrNull()

        return when {
            cleanName.length < 2 || cleanName.length > 80 ->
                "Enter a valid student name (2–80 chars) / कृपया सही नाम दर्ज करें"
            !cleanMobile.matches(Regex("^[0-9]{10,13}$")) ->
                "Enter a valid 10-digit mobile number / कृपया 10 अंकों का मोबाइल नंबर दर्ज करें"
            cleanClass.isEmpty() || cleanClass.length > 40 ->
                "Enter student class or batch / कृपया कक्षा दर्ज करें"
            cleanRoll.isEmpty() || cleanRoll.length > 20 ->
                "Enter roll number / कृपया रोल नंबर दर्ज करें"
            fee == null || fee <= 0L || fee > 500_000L ->
                "Monthly fee must be between ₹1 and ₹5,00,000 / मासिक फीस ₹1 से ₹5,00,000 के बीच होनी चाहिए"
            admissionDateMillis <= 0L ->
                "Select a valid admission date / प्रवेश तिथि चुनें"
            else -> null
        }
    }

    fun validatePaymentForm(
        student: Student?,
        month: Int,
        year: Int,
        amountText: String,
        method: PaymentMethod,
        paymentDateMillis: Long,
        existingPayments: List<FeePayment>,
        note: String
    ): String? {
        if (student == null) {
            return "Select a student / कृपया छात्र चुनें"
        }
        val amount = amountText.trim().toLongOrNull()
        if (amount == null || amount <= 0L || amount > 500_000L) {
            return "Enter a valid amount (₹1–₹5,00,000) / कृपया सही राशि दर्ज करें"
        }
        if (month !in 1..12 || year !in 2020..2050) {
            return "Select valid month & year / सही महीना और वर्ष चुनें"
        }
        if (paymentDateMillis <= 0L) {
            return "Select payment date / भुगतान तिथि चुनें"
        }
        if (note.trim().length > 200) {
            return "Note must be 200 characters or fewer / नोट 200 अक्षरों से कम होना चाहिए"
        }

        val monthStatus = calculateMonthlyStatusForStudent(student, existingPayments, month, year)
        if (monthStatus.pendingAmount <= 0L) {
            return "${monthNameEn(month)} $year fee is already fully paid / इस माह की पूरी फीस पहले ही जमा हो चुकी है"
        }
        if (amount > monthStatus.pendingAmount) {
            return "Amount exceeds pending fee (${formatInr(monthStatus.pendingAmount)}) / राशि बकाया फीस से अधिक है"
        }

        // Prevent accidental duplicate entry on the same calendar day with same amount & method
        val dayKey = dayIdentifier(paymentDateMillis)
        val duplicate = existingPayments.any { p ->
            p.studentId == student.id &&
                p.month == month &&
                p.year == year &&
                p.amount == amount &&
                p.parsedMethod == method &&
                dayIdentifier(p.paymentDate) == dayKey
        }
        if (duplicate) {
            return "Duplicate payment detected for today with the same amount & mode / आज इसी राशि और माध्यम से डुप्लीकेट भुगतान पहले से दर्ज है"
        }

        return null
    }

    fun validateStaffForm(
        email: String,
        name: String,
        phone: String,
        subject: String
    ): String? {
        val cleanEmail = email.trim().lowercase(Locale.ROOT)
        val cleanName = name.trim()
        val cleanPhone = phone.trim()
        val cleanSubject = subject.trim()
        val emailRegex = Regex("^[a-z0-9._%+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}$")

        return when {
            !cleanEmail.matches(emailRegex) || cleanEmail.length > 128 ->
                "Enter a valid Google email address / कृपया सही Google ईमेल दर्ज करें"
            cleanName.length < 2 || cleanName.length > 80 ->
                "Enter teacher name (2–80 chars) / कृपया शिक्षक का नाम दर्ज करें"
            cleanPhone.isNotEmpty() && cleanPhone.length > 20 ->
                "Phone number is too long / फोन नंबर बहुत लंबा है"
            cleanSubject.length > 60 ->
                "Subject must be under 60 characters / विषय 60 अक्षरों से कम होना चाहिए"
            else -> null
        }
    }

    private fun dayIdentifier(millis: Long): String {
        val cal = Calendar.getInstance(TimeZone.getDefault()).apply { timeInMillis = millis }
        return "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.MONTH)}-${cal.get(Calendar.DAY_OF_MONTH)}"
    }

    fun formatInr(amount: Long): String {
        val formatter = NumberFormat.getCurrencyInstance(indianLocale).apply {
            maximumFractionDigits = 0
            minimumFractionDigits = 0
        }
        return formatter.format(amount)
    }

    fun formatDate(millis: Long): String {
        if (millis <= 0L) return "-"
        return SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(millis))
    }

    fun monthNameEn(month: Int): String = when (month) {
        1 -> "January"
        2 -> "February"
        3 -> "March"
        4 -> "April"
        5 -> "May"
        6 -> "June"
        7 -> "July"
        8 -> "August"
        9 -> "September"
        10 -> "October"
        11 -> "November"
        12 -> "December"
        else -> "Month $month"
    }

    fun monthNameHi(month: Int): String = when (month) {
        1 -> "जनवरी"
        2 -> "फरवरी"
        3 -> "मार्च"
        4 -> "अप्रैल"
        5 -> "मई"
        6 -> "जून"
        7 -> "जुलाई"
        8 -> "अगस्त"
        9 -> "सितंबर"
        10 -> "अक्टूबर"
        11 -> "नवंबर"
        12 -> "दिसंबर"
        else -> "माह $month"
    }

    fun shortMonthLabel(month: Int): String = when (month) {
        1 -> "Jan"
        2 -> "Feb"
        3 -> "Mar"
        4 -> "Apr"
        5 -> "May"
        6 -> "Jun"
        7 -> "Jul"
        8 -> "Aug"
        9 -> "Sep"
        10 -> "Oct"
        11 -> "Nov"
        12 -> "Dec"
        else -> "$month"
    }
}
