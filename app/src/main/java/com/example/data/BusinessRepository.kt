package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class BusinessRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> Flow<T>.logAndRethrow(uid: String, op: OperationType, path: String): Flow<T> =
        this.catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val toLog = fsError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- Real-time Observers ---

    fun observeProfile(): Flow<CompanyProfile> = flow {
        val uid = requireUserId()
        val path = "users/$uid/profile/company"
        emitAll(
            userDoc(uid).collection("profile").document("company")
                .snapshots()
                .map { snap ->
                    snap.toObject(CompanyProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: CompanyProfile(userId = uid)
                }
                .logAndRethrow(uid, OperationType.GET, path)
        )
    }

    fun observeStaff(): Flow<List<StaffMember>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/staff"
        emitAll(
            userDoc(uid).collection("staff")
                .snapshots()
                .map { snap ->
                    snap.toObjects(StaffMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observeSuppliers(): Flow<List<Supplier>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/suppliers"
        emitAll(
            userDoc(uid).collection("suppliers")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Supplier::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observePayments(): Flow<List<PaymentRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/payments"
        emitAll(
            userDoc(uid).collection("payments")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PaymentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareByDescending<PaymentRecord> { it.date }.thenByDescending { it.createdAt?.seconds ?: 0L })
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observeInvoices(): Flow<List<InvoiceRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/invoices"
        emitAll(
            userDoc(uid).collection("invoices")
                .snapshots()
                .map { snap ->
                    snap.toObjects(InvoiceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareByDescending<InvoiceRecord> { it.date }.thenByDescending { it.createdAt?.seconds ?: 0L })
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observeStockItems(): Flow<List<StockItem>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/stockItems"
        emitAll(
            userDoc(uid).collection("stockItems")
                .snapshots()
                .map { snap ->
                    snap.toObjects(StockItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observeDispatches(): Flow<List<StockDispatch>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/dispatches"
        emitAll(
            userDoc(uid).collection("dispatches")
                .snapshots()
                .map { snap ->
                    snap.toObjects(StockDispatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareByDescending<StockDispatch> { it.date }.thenByDescending { it.createdAt?.seconds ?: 0L })
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observeAttendance(): Flow<Map<String, String>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/attendance"
        emitAll(
            userDoc(uid).collection("attendance")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AttendanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .associate { "${it.date}_${it.staffId}" to it.status }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    // --- Company Profile ---

    suspend fun saveProfile(
        companyName: String,
        phone: String,
        address: String,
        gstNo: String = "",
        panNo: String = "",
        description: String = "",
        pcModeEnabled: Boolean,
        voiceEnabled: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/profile/company"
        return try {
            val cleanName = companyName.trim().ifBlank { "My Company" }.take(120)
            val docRef = userDoc(uid).collection("profile").document("company")
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "companyName" to cleanName,
                        "phone" to phone.trim().take(40),
                        "address" to address.trim().take(300),
                        "gstNo" to gstNo.trim().take(40),
                        "panNo" to panNo.trim().take(40),
                        "description" to description.trim().take(500),
                        "pcModeEnabled" to pcModeEnabled,
                        "voiceEnabled" to voiceEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "companyName" to cleanName,
                        "phone" to phone.trim().take(40),
                        "address" to address.trim().take(300),
                        "gstNo" to gstNo.trim().take(40),
                        "panNo" to panNo.trim().take(40),
                        "description" to description.trim().take(500),
                        "pcModeEnabled" to pcModeEnabled,
                        "voiceEnabled" to voiceEnabled,
                        "createdAt" to FieldValue.serverTimestamp(),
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

    // --- Staff CRUD ---

    suspend fun saveStaff(
        existingId: String?,
        ownerId: String,
        name: String,
        role: String,
        phone: String,
        address: String,
        rate: Double
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = existingId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString().replace("-", "").take(20)
        val path = "users/$uid/staff/$docId"
        return try {
            require(name.isNotBlank()) { "Staff name is required." }
            require(rate >= 0.0 && rate <= 10_000_000.0) { "Rate must be non-negative." }
            val docRef = userDoc(uid).collection("staff").document(docId)
            val fields = mapOf(
                "ownerId" to ownerId.ifBlank { "own" }.take(128),
                "name" to name.trim().take(120),
                "role" to role.trim().take(100),
                "phone" to phone.trim().take(40),
                "address" to address.trim().take(300),
                "rate" to rate,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existingId.isNullOrBlank()) {
                docRef.set(fields + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                docRef.update(fields).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStaff(staffId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/staff/$staffId"
        return try {
            userDoc(uid).collection("staff").document(staffId).delete().await()
            // Clean up payments & attendance belonging to deleted staff
            val paySnap = userDoc(uid).collection("payments").whereEqualTo("staffId", staffId).get().await()
            val attSnap = userDoc(uid).collection("attendance").whereEqualTo("staffId", staffId).get().await()
            val refsToDelete = (paySnap.documents + attSnap.documents).map { it.reference }
            refsToDelete.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Suppliers CRUD ---

    suspend fun saveSupplier(
        existingId: String?,
        name: String,
        item: String,
        defaultRate: Double,
        phone: String,
        address: String
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = existingId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString().replace("-", "").take(20)
        val path = "users/$uid/suppliers/$docId"
        return try {
            require(name.isNotBlank()) { "Supplier name is required." }
            require(defaultRate >= 0.0 && defaultRate <= 10_000_000.0) { "Rate must be non-negative." }
            val docRef = userDoc(uid).collection("suppliers").document(docId)
            val fields = mapOf(
                "name" to name.trim().take(120),
                "item" to item.trim().take(150),
                "defaultRate" to defaultRate,
                "phone" to phone.trim().take(40),
                "address" to address.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existingId.isNullOrBlank()) {
                docRef.set(fields + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                docRef.update(fields).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSupplier(supplierId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/suppliers/$supplierId"
        return try {
            // Reassign assigned staff back to "own"
            val members = userDoc(uid).collection("staff").whereEqualTo("ownerId", supplierId).get().await()
            members.documents.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { doc ->
                    batch.update(doc.reference, mapOf("ownerId" to "own", "updatedAt" to FieldValue.serverTimestamp()))
                }
                batch.commit().await()
            }
            userDoc(uid).collection("suppliers").document(supplierId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Payments CRUD ---

    suspend fun savePayment(
        existingId: String?,
        date: String,
        staffId: String,
        staffName: String,
        ownerId: String,
        amount: Double,
        type: String = "debit",
        payMode: String = "Cash",
        managerName: String = "",
        note: String
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = existingId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString().replace("-", "").take(20)
        val path = "users/$uid/payments/$docId"
        return try {
            require(staffId.isNotBlank()) { "Select a staff member." }
            require(amount > 0.0 && amount <= 1_000_000_000.0) { "Amount must be greater than zero." }
            val safeType = if (type.equals("credit", ignoreCase = true)) "credit" else "debit"
            val docRef = userDoc(uid).collection("payments").document(docId)
            val fields = mapOf(
                "date" to date.take(10),
                "staffId" to staffId.take(128),
                "staffName" to staffName.trim().ifBlank { "Staff" }.take(120),
                "ownerId" to ownerId.ifBlank { "own" }.take(128),
                "amount" to amount,
                "type" to safeType,
                "payMode" to payMode.trim().ifBlank { "Cash" }.take(40),
                "managerName" to managerName.trim().take(120),
                "note" to note.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existingId.isNullOrBlank()) {
                docRef.set(fields + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                docRef.update(fields).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePayment(paymentId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/payments/$paymentId"
        return try {
            userDoc(uid).collection("payments").document(paymentId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Invoices CRUD ---

    suspend fun saveInvoice(
        existingId: String?,
        no: String,
        date: String,
        party: String,
        partyAddress: String = "",
        project: String,
        poNo: String = "",
        description: String = "",
        items: List<InvoiceItem>,
        gstPct: Double,
        tdsPct: Double,
        retPct: Double,
        gstStatus: String,
        gstFiledDate: String
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = existingId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString().replace("-", "").take(20)
        val path = "users/$uid/invoices/$docId"
        return try {
            require(party.isNotBlank()) { "Party name is required." }
            require(items.isNotEmpty() && items.size <= 50) { "Invoice must have 1 to 50 line items." }
            val totals = calcInvoiceTotals(items, gstPct, tdsPct, retPct)
            val safeStatus = if (gstStatus == "filed") "filed" else "pending"
            val itemMaps = items.map {
                mapOf(
                    "desc" to it.desc.trim().take(200),
                    "qty" to it.qty,
                    "unit" to it.unit.take(24),
                    "rate" to it.rate
                )
            }
            val fields = mapOf(
                "no" to no.trim().ifBlank { "INV-1" }.take(60),
                "date" to date.take(10),
                "party" to party.trim().take(160),
                "partyAddress" to partyAddress.trim().take(300),
                "project" to project.trim().take(160),
                "poNo" to poNo.trim().take(80),
                "description" to description.trim().take(500),
                "items" to itemMaps,
                "gstPct" to gstPct.coerceIn(0.0, 100.0),
                "tdsPct" to tdsPct.coerceIn(0.0, 100.0),
                "retPct" to retPct.coerceIn(0.0, 100.0),
                "subtotal" to totals.subtotal,
                "gstAmount" to totals.gstAmount,
                "tdsAmount" to totals.tdsAmount,
                "retentionAmount" to totals.retentionAmount,
                "netTotal" to totals.netTotal,
                "gstStatus" to safeStatus,
                "gstFiledDate" to if (safeStatus == "filed") gstFiledDate.take(20) else "",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val docRef = userDoc(uid).collection("invoices").document(docId)
            if (existingId.isNullOrBlank()) {
                docRef.set(fields + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                docRef.update(fields).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleInvoiceGst(invoiceId: String, currentStatus: String, todayDate: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/invoices/$invoiceId"
        return try {
            val nextStatus = if (currentStatus == "filed") "pending" else "filed"
            val nextDate = if (nextStatus == "filed") todayDate else ""
            userDoc(uid).collection("invoices").document(invoiceId).update(
                mapOf(
                    "gstStatus" to nextStatus,
                    "gstFiledDate" to nextDate,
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

    suspend fun deleteInvoice(invoiceId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/invoices/$invoiceId"
        return try {
            userDoc(uid).collection("invoices").document(invoiceId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Stock Items & Dispatches ---

    suspend fun addStockItem(
        name: String,
        unit: String,
        qty: Double,
        mainLoc: String,
        existingId: String? = null
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = existingId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString().replace("-", "").take(20)
        val path = "users/$uid/stockItems/$docId"
        return try {
            require(name.isNotBlank()) { "Item name is required." }
            require(qty >= 0.0) { "Opening quantity must be non-negative." }
            val docRef = userDoc(uid).collection("stockItems").document(docId)
            val fields = mapOf(
                "name" to name.trim().take(120),
                "unit" to unit.ifBlank { "pcs" }.take(24),
                "qty" to qty,
                "mainLoc" to mainLoc.trim().ifBlank { "Main Store" }.take(120),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existingId.isNullOrBlank() || !docRef.get().await().exists()) {
                docRef.set(fields + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                docRef.update(fields).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStockItem(itemId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/stockItems/$itemId"
        return try {
            val dispatches = userDoc(uid).collection("dispatches").whereEqualTo("itemId", itemId).get().await()
            dispatches.documents.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            userDoc(uid).collection("stockItems").document(itemId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addDispatch(
        date: String,
        itemId: String,
        itemName: String,
        qty: Double,
        fromLoc: String,
        toLoc: String,
        project: String,
        note: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = UUID.randomUUID().toString().replace("-", "").take(20)
        val path = "users/$uid/dispatches/$docId"
        return try {
            require(itemId.isNotBlank()) { "Select a stock item." }
            require(qty > 0.0) { "Dispatch quantity must be greater than zero." }
            require(toLoc.isNotBlank()) { "Destination site is required." }
            userDoc(uid).collection("dispatches").document(docId).set(
                mapOf(
                    "userId" to uid,
                    "date" to date.take(10),
                    "itemId" to itemId.take(128),
                    "itemName" to itemName.trim().ifBlank { "Item" }.take(120),
                    "qty" to qty,
                    "fromLoc" to fromLoc.trim().ifBlank { "Main Store" }.take(120),
                    "toLoc" to toLoc.trim().take(120),
                    "project" to project.trim().take(160),
                    "note" to note.trim().take(300),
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

    suspend fun deleteDispatch(dispatchId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/dispatches/$dispatchId"
        return try {
            userDoc(uid).collection("dispatches").document(dispatchId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Attendance ---

    suspend fun setAttendance(date: String, staffId: String, status: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val attKey = "${date}_$staffId"
        val path = "users/$uid/attendance/$attKey"
        return try {
            val docRef = userDoc(uid).collection("attendance").document(attKey)
            if (status.isBlank()) {
                docRef.delete().await()
            } else {
                val allowed = setOf("P", "A", "L", "HD", "H", "C")
                require(status in allowed) { "Invalid attendance status." }
                val snap = docRef.get().await()
                if (snap.exists()) {
                    docRef.update(
                        mapOf(
                            "status" to status,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    docRef.set(
                        mapOf(
                            "userId" to uid,
                            "date" to date.take(10),
                            "staffId" to staffId.take(128),
                            "status" to status,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun batchMarkAttendance(entries: List<Pair<String, String>>): Result<Int> {
        // entries: list of (date, staffId) to mark as "P"
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            if (entries.isEmpty()) return Result.success(0)
            // Firestore write batch limit is 500
            entries.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (date, staffId) ->
                    val attKey = "${date}_$staffId"
                    val docRef = userDoc(uid).collection("attendance").document(attKey)
                    batch.set(
                        docRef,
                        mapOf(
                            "userId" to uid,
                            "date" to date.take(10),
                            "staffId" to staffId.take(128),
                            "status" to "P",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(entries.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/attendance")
            Result.failure(e)
        }
    }

    // --- Backup Clear All ---

    suspend fun clearAllUserData(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val collections = listOf("staff", "suppliers", "payments", "invoices", "stockItems", "dispatches", "attendance")
            for (col in collections) {
                val snap = userDoc(uid).collection(col).get().await()
                snap.documents.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid/*")
            Result.failure(e)
        }
    }

    // --- Manual Server Refresh ---

    suspend fun forceRefreshFromServer(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val collections = listOf("profile", "staff", "suppliers", "payments", "invoices", "stockItems", "dispatches", "attendance")
            for (col in collections) {
                userDoc(uid).collection(col).get(Source.SERVER).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users/$uid/*")
            Result.failure(e)
        }
    }
}
