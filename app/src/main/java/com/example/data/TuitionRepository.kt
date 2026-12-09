package com.example.data

import android.content.Context
import com.example.R
import com.example.model.CenterSettings
import com.example.model.FeePayment
import com.example.model.PaymentMethod
import com.example.model.StaffMember
import com.example.model.Student
import com.example.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class TuitionRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val BOOTSTRAP_ADMIN_EMAIL = "saurabhmaurya.7878@gmail.com"
        private const val COL_SETTINGS = "settings"
        private const val DOC_CENTER = "center"
        private const val COL_STAFF = "staff"
        private const val COL_STUDENTS = "students"
        private const val COL_PAYMENTS = "payments"
    }

    fun isBootstrapAdminEmail(email: String?): Boolean =
        email?.trim()?.lowercase(Locale.ROOT) == BOOTSTRAP_ADMIN_EMAIL

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun requireVerifiedEmail(): String {
        val user = auth.currentUser
            ?: throw IllegalStateException("User must be signed in with Google.")
        return user.email?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Authenticated Google account has no email.")
    }

    fun observeMyStaffProfile(email: String): Flow<StaffMember?> {
        val cleanEmail = email.trim().lowercase(Locale.ROOT)
        val path = "$COL_STAFF/$cleanEmail"
        return db.collection(COL_STAFF).document(cleanEmail)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(StaffMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.GET, path)
                throw error
            }
    }

    suspend fun checkCenterExists(): Result<Boolean> {
        val path = "$COL_SETTINGS/$DOC_CENTER"
        return try {
            requireUserId()
            val snap = db.collection(COL_SETTINGS).document(DOC_CENTER).get().await()
            Result.success(snap.exists())
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                // Rule blocks non-staff get ONLY when settings/center already exists
                Result.success(true)
            } else {
                handleFirestoreError(e, OperationType.GET, path)
                Result.failure(e)
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    fun observeCenterSettings(): Flow<CenterSettings?> {
        val path = "$COL_SETTINGS/$DOC_CENTER"
        return db.collection(COL_SETTINGS).document(DOC_CENTER)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(CenterSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.GET, path)
                throw error
            }
    }

    fun observeStaff(): Flow<List<StaffMember>> {
        return db.collection(COL_STAFF)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(StaffMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.name.lowercase(Locale.ROOT) }
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.LIST, COL_STAFF)
                throw error
            }
    }

    fun observeStudents(): Flow<List<Student>> {
        return db.collection(COL_STUDENTS)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Student::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.name.lowercase(Locale.ROOT) }
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.LIST, COL_STUDENTS)
                throw error
            }
    }

    fun observePayments(): Flow<List<FeePayment>> {
        return db.collection(COL_PAYMENTS)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(FeePayment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.paymentDate }
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.LIST, COL_PAYMENTS)
                throw error
            }
    }

    suspend fun initializeCenterAsAdmin(
        centerName: String,
        upiId: String,
        defaultMonthlyFee: Long,
        adminName: String
    ): Result<Unit> {
        val path = "$COL_SETTINGS/$DOC_CENTER"
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            val cleanCenter = centerName.trim()
            val cleanName = adminName.trim().ifBlank { email.substringBefore("@") }.take(80)
            require(cleanCenter.length in 2..80) { "Center name must be 2–80 characters" }
            require(upiId.trim().length <= 80) { "UPI ID must be under 80 characters" }
            require(defaultMonthlyFee in 0L..500_000L) { "Default monthly fee out of range" }

            val batch = db.batch()
            val centerRef = db.collection(COL_SETTINGS).document(DOC_CENTER)
            val staffRef = db.collection(COL_STAFF).document(email)

            batch.set(
                centerRef,
                mapOf(
                    "centerName" to cleanCenter,
                    "ownerUid" to uid,
                    "ownerEmail" to email,
                    "upiId" to upiId.trim(),
                    "defaultMonthlyFee" to defaultMonthlyFee,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                staffRef,
                mapOf(
                    "email" to email,
                    "name" to cleanName,
                    "phone" to "",
                    "subject" to "Administration",
                    "role" to UserRole.ADMIN.name,
                    "active" to true,
                    "uid" to uid,
                    "addedByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun ensureBootstrapAdminProfile(displayName: String): Result<Unit> {
        val email = auth.currentUser?.email?.trim()?.lowercase(Locale.ROOT) ?: return Result.success(Unit)
        if (!isBootstrapAdminEmail(email)) return Result.success(Unit)
        val path = "$COL_STAFF/$email"
        return try {
            val uid = requireUserId()
            val staffRef = db.collection(COL_STAFF).document(email)
            val existing = staffRef.get().await()
            if (!existing.exists()) {
                staffRef.set(
                    mapOf(
                        "email" to email,
                        "name" to displayName.trim().ifBlank { "Admin" }.take(80),
                        "phone" to "",
                        "subject" to "Administration",
                        "role" to UserRole.ADMIN.name,
                        "active" to true,
                        "uid" to uid,
                        "addedByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else if (existing.getString("uid") != uid) {
                staffRef.update(
                    mapOf(
                        "uid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun linkStaffUidIfNeeded(staff: StaffMember): Result<Unit> {
        val path = "$COL_STAFF/${staff.email}"
        return try {
            val uid = requireUserId()
            if (staff.uid == uid || staff.email.isBlank()) return Result.success(Unit)
            db.collection(COL_STAFF).document(staff.email)
                .update(
                    mapOf(
                        "uid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCenterSettings(
        centerName: String,
        upiId: String,
        defaultMonthlyFee: Long
    ): Result<Unit> {
        val path = "$COL_SETTINGS/$DOC_CENTER"
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            val cleanName = centerName.trim()
            require(cleanName.length in 2..80) { "Center name must be 2–80 characters" }
            require(upiId.trim().length <= 80) { "UPI ID must be under 80 characters" }
            require(defaultMonthlyFee in 0L..500_000L) { "Fee must be ₹0–₹5,00,000" }

            val docRef = db.collection(COL_SETTINGS).document(DOC_CENTER)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "centerName" to cleanName,
                        "ownerUid" to uid,
                        "ownerEmail" to email,
                        "upiId" to upiId.trim(),
                        "defaultMonthlyFee" to defaultMonthlyFee,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "centerName" to cleanName,
                        "upiId" to upiId.trim(),
                        "defaultMonthlyFee" to defaultMonthlyFee,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertStudent(
        studentId: String?,
        name: String,
        mobile: String,
        className: String,
        rollNumber: String,
        monthlyFee: Long,
        admissionDate: Long,
        active: Boolean = true
    ): Result<Unit> {
        val isCreate = studentId.isNullOrBlank()
        val path = if (isCreate) COL_STUDENTS else "$COL_STUDENTS/$studentId"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            val cleanMobile = mobile.trim()
            val cleanClass = className.trim()
            val cleanRoll = rollNumber.trim()
            require(cleanName.length in 2..80) { "Invalid student name length" }
            require(cleanMobile.matches(Regex("^[0-9]{10,13}$"))) { "Invalid mobile number" }
            require(cleanClass.length in 1..40) { "Invalid class name" }
            require(cleanRoll.length in 1..20) { "Invalid roll number" }
            require(monthlyFee in 1L..500_000L) { "Invalid monthly fee" }
            require(admissionDate > 0L) { "Invalid admission date" }

            if (isCreate) {
                val docRef = db.collection(COL_STUDENTS).document()
                docRef.set(
                    mapOf(
                        "name" to cleanName,
                        "mobile" to cleanMobile,
                        "className" to cleanClass,
                        "rollNumber" to cleanRoll,
                        "monthlyFee" to monthlyFee,
                        "admissionDate" to admissionDate,
                        "active" to active,
                        "createdByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val docRef = db.collection(COL_STUDENTS).document(studentId!!)
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "mobile" to cleanMobile,
                        "className" to cleanClass,
                        "rollNumber" to cleanRoll,
                        "monthlyFee" to monthlyFee,
                        "admissionDate" to admissionDate,
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStudent(studentId: String): Result<Unit> {
        val path = "$COL_STUDENTS/$studentId"
        return try {
            requireUserId()
            require(studentId.isNotBlank()) { "Student ID cannot be blank" }
            db.collection(COL_STUDENTS).document(studentId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun recordPayment(
        student: Student,
        month: Int,
        year: Int,
        amount: Long,
        method: PaymentMethod,
        paymentDate: Long,
        note: String,
        recorderName: String
    ): Result<Unit> {
        val docRef = db.collection(COL_PAYMENTS).document()
        val path = docRef.path
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            require(student.id.isNotBlank()) { "Student ID cannot be blank" }
            require(month in 1..12) { "Month must be 1–12" }
            require(year in 2020..2050) { "Year must be 2020–2050" }
            require(amount in 1L..500_000L) { "Amount must be ₹1–₹5,00,000" }
            require(paymentDate > 0L) { "Payment date must be valid" }
            val cleanNote = note.trim()
            require(cleanNote.length <= 200) { "Note too long" }
            val cleanRecorder = recorderName.trim().ifBlank { email.substringBefore("@") }.take(80)

            docRef.set(
                mapOf(
                    "studentId" to student.id,
                    "studentName" to student.name.trim(),
                    "studentClass" to student.className.trim(),
                    "studentMobile" to student.mobile.trim(),
                    "month" to month,
                    "year" to year,
                    "amount" to amount,
                    "paymentMethod" to method.name,
                    "paymentDate" to paymentDate,
                    "note" to cleanNote,
                    "recordedByUid" to uid,
                    "recordedByName" to cleanRecorder,
                    "recordedByEmail" to email,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePayment(paymentId: String): Result<Unit> {
        val path = "$COL_PAYMENTS/$paymentId"
        return try {
            requireUserId()
            require(paymentId.isNotBlank()) { "Payment ID cannot be blank" }
            db.collection(COL_PAYMENTS).document(paymentId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveStaffMember(
        email: String,
        name: String,
        phone: String,
        subject: String,
        role: UserRole,
        active: Boolean,
        isEdit: Boolean
    ): Result<Unit> {
        val cleanEmail = email.trim().lowercase(Locale.ROOT)
        val path = "$COL_STAFF/$cleanEmail"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            val cleanPhone = phone.trim()
            val cleanSubject = subject.trim()
            require(cleanEmail.matches(Regex("^[a-z0-9._%+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}$"))) {
                "Invalid Google email address"
            }
            require(cleanName.length in 2..80) { "Name must be 2–80 characters" }
            require(cleanPhone.length <= 20) { "Phone too long" }
            require(cleanSubject.length <= 60) { "Subject too long" }

            val docRef = db.collection(COL_STAFF).document(cleanEmail)
            if (!isEdit) {
                docRef.set(
                    mapOf(
                        "email" to cleanEmail,
                        "name" to cleanName,
                        "phone" to cleanPhone,
                        "subject" to cleanSubject,
                        "role" to role.name,
                        "active" to active,
                        "uid" to "",
                        "addedByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "phone" to cleanPhone,
                        "subject" to cleanSubject,
                        "role" to role.name,
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isEdit) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStaffMember(email: String): Result<Unit> {
        val cleanEmail = email.trim().lowercase(Locale.ROOT)
        val path = "$COL_STAFF/$cleanEmail"
        return try {
            requireUserId()
            val myEmail = requireVerifiedEmail()
            require(cleanEmail != myEmail) { "You cannot remove your own admin account." }
            db.collection(COL_STAFF).document(cleanEmail).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfActive(error: Throwable, operationType: OperationType, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val toLog = firestoreError ?: (error as? Exception) ?: return
        if (auth.currentUser != null) {
            handleFirestoreError(toLog, operationType, path)
        }
    }
}
