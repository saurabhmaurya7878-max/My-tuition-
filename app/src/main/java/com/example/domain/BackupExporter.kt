package com.example.domain

import android.content.Context
import android.net.Uri
import com.example.model.CenterSettings
import com.example.model.FeePayment
import com.example.model.StaffMember
import com.example.model.Student
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BackupExporter {

    fun buildJsonBackup(
        center: CenterSettings?,
        students: List<Student>,
        payments: List<FeePayment>,
        staff: List<StaffMember>
    ): String {
        val exportedAt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date())
        val sb = StringBuilder()
        sb.appendLine("{")
        sb.appendLine("  \"app\": ${jsonStr("My Tuition")},")
        sb.appendLine("  \"exportedAtIso\": ${jsonStr(exportedAt)},")

        if (center != null) {
            sb.appendLine("  \"centerSettings\": {")
            sb.appendLine("    \"centerName\": ${jsonStr(center.centerName)},")
            sb.appendLine("    \"ownerEmail\": ${jsonStr(center.ownerEmail)},")
            sb.appendLine("    \"upiId\": ${jsonStr(center.upiId)},")
            sb.appendLine("    \"defaultMonthlyFee\": ${center.defaultMonthlyFee}")
            sb.appendLine("  },")
        }

        sb.appendLine("  \"students\": [")
        students.forEachIndexed { idx, s ->
            val comma = if (idx < students.lastIndex) "," else ""
            sb.appendLine("    {")
            sb.appendLine("      \"id\": ${jsonStr(s.id)},")
            sb.appendLine("      \"name\": ${jsonStr(s.name)},")
            sb.appendLine("      \"mobile\": ${jsonStr(s.mobile)},")
            sb.appendLine("      \"className\": ${jsonStr(s.className)},")
            sb.appendLine("      \"rollNumber\": ${jsonStr(s.rollNumber)},")
            sb.appendLine("      \"monthlyFee\": ${s.monthlyFee},")
            sb.appendLine("      \"admissionDate\": ${s.admissionDate},")
            sb.appendLine("      \"active\": ${s.active}")
            sb.appendLine("    }$comma")
        }
        sb.appendLine("  ],")

        sb.appendLine("  \"payments\": [")
        payments.forEachIndexed { idx, p ->
            val comma = if (idx < payments.lastIndex) "," else ""
            sb.appendLine("    {")
            sb.appendLine("      \"id\": ${jsonStr(p.id)},")
            sb.appendLine("      \"studentId\": ${jsonStr(p.studentId)},")
            sb.appendLine("      \"studentName\": ${jsonStr(p.studentName)},")
            sb.appendLine("      \"studentClass\": ${jsonStr(p.studentClass)},")
            sb.appendLine("      \"studentMobile\": ${jsonStr(p.studentMobile)},")
            sb.appendLine("      \"month\": ${p.month},")
            sb.appendLine("      \"year\": ${p.year},")
            sb.appendLine("      \"amount\": ${p.amount},")
            sb.appendLine("      \"paymentMethod\": ${jsonStr(p.paymentMethod)},")
            sb.appendLine("      \"paymentDate\": ${p.paymentDate},")
            sb.appendLine("      \"note\": ${jsonStr(p.note)},")
            sb.appendLine("      \"recordedByName\": ${jsonStr(p.recordedByName)},")
            sb.appendLine("      \"recordedByEmail\": ${jsonStr(p.recordedByEmail)}")
            sb.appendLine("    }$comma")
        }
        sb.appendLine("  ],")

        sb.appendLine("  \"staff\": [")
        staff.forEachIndexed { idx, st ->
            val comma = if (idx < staff.lastIndex) "," else ""
            sb.appendLine("    {")
            sb.appendLine("      \"email\": ${jsonStr(st.email)},")
            sb.appendLine("      \"name\": ${jsonStr(st.name)},")
            sb.appendLine("      \"phone\": ${jsonStr(st.phone)},")
            sb.appendLine("      \"subject\": ${jsonStr(st.subject)},")
            sb.appendLine("      \"role\": ${jsonStr(st.role)},")
            sb.appendLine("      \"active\": ${st.active}")
            sb.appendLine("    }$comma")
        }
        sb.appendLine("  ]")
        sb.append("}")
        return sb.toString()
    }

    fun buildPaymentsCsv(
        students: List<Student>,
        payments: List<FeePayment>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("Payment ID,Student Name,Class,Mobile,Billing Month,Billing Year,Amount (INR),Payment Method,Payment Date,Recorded By,Note")
        payments.sortedByDescending { it.paymentDate }.forEach { p ->
            val row = listOf(
                p.id,
                p.studentName,
                p.studentClass,
                p.studentMobile,
                TuitionCalculator.monthNameEn(p.month),
                p.year.toString(),
                p.amount.toString(),
                p.parsedMethod.displayEn,
                TuitionCalculator.formatDate(p.paymentDate),
                p.recordedByName,
                p.note
            ).joinToString(",") { csvEscape(it) }
            sb.appendLine(row)
        }
        sb.appendLine()
        sb.appendLine("Student ID,Name,Class,Roll Number,Mobile,Monthly Fee (INR),Admission Date,Active")
        students.sortedBy { it.name.lowercase() }.forEach { s ->
            val row = listOf(
                s.id,
                s.name,
                s.className,
                s.rollNumber,
                s.mobile,
                s.monthlyFee.toString(),
                TuitionCalculator.formatDate(s.admissionDate),
                if (s.active) "Active" else "Inactive"
            ).joinToString(",") { csvEscape(it) }
            sb.appendLine(row)
        }
        return sb.toString()
    }

    fun writeToUri(context: Context, uri: Uri, content: String): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(content.toByteArray(Charsets.UTF_8))
            stream.flush()
        } ?: error("Unable to open output file")
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    private fun jsonStr(value: String): String {
        val escaped = buildString(value.length) {
            for (ch in value) {
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> append(ch)
                }
            }
        }
        return "\"$escaped\""
    }
}
