package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BusinessRepository
import com.example.data.CompanyProfile
import com.example.data.InvoiceItem
import com.example.data.InvoiceRecord
import com.example.data.PaymentCelebration
import com.example.data.PaymentRecord
import com.example.data.ProjectTaxSummary
import com.example.data.StaffMember
import com.example.data.StaffMetrics
import com.example.data.StockDispatch
import com.example.data.StockItem
import com.example.data.Supplier
import com.example.data.SupplierSummary
import com.example.util.BengaliWords
import com.example.util.Formatters
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

data class BusinessUiData(
    val profile: CompanyProfile = CompanyProfile(),
    val staff: List<StaffMember> = emptyList(),
    val suppliers: List<Supplier> = emptyList(),
    val payments: List<PaymentRecord> = emptyList(),
    val invoices: List<InvoiceRecord> = emptyList(),
    val stockItems: List<StockItem> = emptyList(),
    val dispatches: List<StockDispatch> = emptyList(),
    val attendance: Map<String, String> = emptyMap(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null
) {
    fun ownerName(ownerId: String): String {
        if (ownerId.isBlank() || ownerId == "own") return "Own Staff"
        return suppliers.find { it.id == ownerId }?.name ?: "Own Staff"
    }

    fun isSupplierStaff(ownerId: String): Boolean =
        ownerId.isNotBlank() && ownerId != "own"

    fun effectiveRate(s: StaffMember): Double {
        if (s.rate > 0.0) return s.rate
        if (isSupplierStaff(s.ownerId)) {
            val supRate = suppliers.find { it.id == s.ownerId }?.defaultRate ?: 0.0
            if (supRate > 0.0) return supRate
        }
        return 0.0
    }

    fun staffMetricsMap(): Map<String, StaffMetrics> {
        val presentCounts = mutableMapOf<String, Int>()
        val halfDayCounts = mutableMapOf<String, Int>()
        val absentCounts = mutableMapOf<String, Int>()
        val leaveCounts = mutableMapOf<String, Int>()
        attendance.forEach { (key, status) ->
            val staffId = key.substringAfter("_", "")
            if (staffId.isNotEmpty()) {
                when (status) {
                    "P" -> presentCounts[staffId] = (presentCounts[staffId] ?: 0) + 1
                    "HD" -> halfDayCounts[staffId] = (halfDayCounts[staffId] ?: 0) + 1
                    "A" -> absentCounts[staffId] = (absentCounts[staffId] ?: 0) + 1
                    "L" -> leaveCounts[staffId] = (leaveCounts[staffId] ?: 0) + 1
                }
            }
        }
        val debitTotals = payments
            .filter { !it.type.equals("credit", ignoreCase = true) }
            .groupBy { it.staffId }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
        val creditTotals = payments
            .filter { it.type.equals("credit", ignoreCase = true) }
            .groupBy { it.staffId }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
        return staff.associate { s ->
            val p = presentCounts[s.id] ?: 0
            val hd = halfDayCounts[s.id] ?: 0
            val a = absentCounts[s.id] ?: 0
            val l = leaveCounts[s.id] ?: 0
            val payableDays = p + (hd * 0.5)
            val rate = effectiveRate(s)
            val earned = payableDays * rate
            val credit = creditTotals[s.id] ?: 0.0
            val paid = debitTotals[s.id] ?: 0.0
            s.id to StaffMetrics(
                days = payableDays,
                presentDays = p,
                halfDays = hd,
                absentDays = a,
                leaveDays = l,
                rate = rate,
                earned = earned,
                credit = credit,
                paid = paid,
                due = earned + credit - paid
            )
        }
    }

    fun projectTaxSummaries(): List<ProjectTaxSummary> {
        val grouped = invoices.groupBy { it.project.trim().ifBlank { "General" } }
        return grouped.entries.map { (project, list) ->
            ProjectTaxSummary(
                project = project,
                count = list.size,
                subtotal = list.sumOf { it.subtotal },
                gst = list.sumOf { it.gstAmount },
                tds = list.sumOf { it.tdsAmount },
                retention = list.sumOf { it.retentionAmount },
                net = list.sumOf { it.netTotal }
            )
        }.sortedByDescending { it.net }
    }

    fun supplierSummaries(metricsMap: Map<String, StaffMetrics>): List<SupplierSummary> {
        return suppliers.map { sup ->
            val members = staff.filter { it.ownerId == sup.id }
            val earned = members.sumOf { (metricsMap[it.id]?.earned ?: 0.0) + (metricsMap[it.id]?.credit ?: 0.0) }
            val paid = members.sumOf { metricsMap[it.id]?.paid ?: 0.0 }
            SupplierSummary(
                supplier = sup,
                staffCount = members.size,
                earned = earned,
                paid = paid,
                balance = earned - paid
            )
        }
    }

    fun stockDispatchedMap(): Map<String, Double> =
        dispatches.groupBy { it.itemId }.mapValues { (_, list) -> list.sumOf { it.qty } }
}

class BusinessViewModel(
    private val repository: BusinessRepository,
    val currentUserId: String,
    val currentUserName: String = ""
) : ViewModel() {

    private val _toast = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toast: SharedFlow<String> = _toast.asSharedFlow()

    private val _celebration = MutableStateFlow<PaymentCelebration?>(null)
    val celebration: StateFlow<PaymentCelebration?> = _celebration.asStateFlow()

    private val _speakEvent = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val speakEvent: SharedFlow<String> = _speakEvent.asSharedFlow()

    private val _logoPathVersion = MutableStateFlow(0)
    val logoPathVersion: StateFlow<Int> = _logoPathVersion.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    fun refreshData() {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                repository.forceRefreshFromServer()
                    .onSuccess { _toast.tryEmit("Data synced & refreshed!") }
                    .onFailure { _toast.tryEmit(it.localizedMessage ?: "Refresh failed. Check internet.") }
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    private fun <T> Flow<T>.safeCatch(label: String, fallback: T): Flow<T> =
        this.catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing $label", fsError ?: error)
            _toast.tryEmit("Sync issue ($label): ${(fsError ?: error).localizedMessage ?: "Retry"}")
            emit(fallback)
        }

    val uiData: StateFlow<BusinessUiData> = combine(
        combine(
            repository.observeProfile().safeCatch("profile", CompanyProfile(userId = currentUserId)),
            repository.observeStaff().safeCatch("staff", emptyList()),
            repository.observeSuppliers().safeCatch("suppliers", emptyList()),
            repository.observePayments().safeCatch("payments", emptyList())
        ) { profile, staff, suppliers, payments ->
            Quadruple(profile, staff, suppliers, payments)
        },
        combine(
            repository.observeInvoices().safeCatch("invoices", emptyList()),
            repository.observeStockItems().safeCatch("stock", emptyList()),
            repository.observeDispatches().safeCatch("dispatches", emptyList()),
            repository.observeAttendance().safeCatch("attendance", emptyMap())
        ) { invoices, stock, dispatches, attendance ->
            Quadruple(invoices, stock, dispatches, attendance)
        }
    ) { left, right ->
        BusinessUiData(
            profile = left.first,
            staff = left.second,
            suppliers = left.third,
            payments = left.fourth,
            invoices = right.first,
            stockItems = right.second,
            dispatches = right.third,
            attendance = right.fourth,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = BusinessUiData(isLoading = true)
    )

    fun notifyMediaChanged() {
        _logoPathVersion.value += 1
    }

    fun dismissCelebration() {
        _celebration.value = null
    }

    fun replayCelebrationVoice() {
        val current = _celebration.value ?: return
        _speakEvent.tryEmit(current.bengaliText)
    }

    // --- Actions ---

    fun saveCompanyProfile(
        name: String,
        phone: String,
        address: String,
        gstNo: String,
        panNo: String,
        description: String,
        pcMode: Boolean,
        voiceEnabled: Boolean
    ) {
        viewModelScope.launch {
            repository.saveProfile(name, phone, address, gstNo, panNo, description, pcMode, voiceEnabled)
                .onSuccess { _toast.tryEmit("Company settings saved!") }
                .onFailure { _toast.tryEmit(it.localizedMessage ?: "Failed to save settings.") }
        }
    }

    fun togglePcMode() {
        val p = uiData.value.profile
        val next = !p.pcModeEnabled
        viewModelScope.launch {
            repository.saveProfile(p.companyName, p.phone, p.address, p.gstNo, p.panNo, p.description, next, p.voiceEnabled)
                .onSuccess { _toast.tryEmit(if (next) "PC / Compact Mode ON" else "Standard View ON") }
                .onFailure { _toast.tryEmit("Could not update display mode.") }
        }
    }

    fun toggleVoiceEnabled(enabled: Boolean) {
        val p = uiData.value.profile
        viewModelScope.launch {
            repository.saveProfile(p.companyName, p.phone, p.address, p.gstNo, p.panNo, p.description, p.pcModeEnabled, enabled)
        }
    }

    fun saveStaff(
        existingId: String?,
        ownerId: String,
        name: String,
        role: String,
        phone: String,
        address: String,
        rate: Double
    ) {
        viewModelScope.launch {
            repository.saveStaff(existingId, ownerId, name, role, phone, address, rate)
                .onSuccess { _toast.tryEmit(if (existingId == null) "Staff added!" else "Staff updated!") }
                .onFailure { _toast.tryEmit(it.localizedMessage ?: "Failed to save staff.") }
        }
    }

    fun deleteStaff(staffId: String) {
        viewModelScope.launch {
            repository.deleteStaff(staffId)
                .onSuccess { _toast.tryEmit("Staff deleted.") }
                .onFailure { _toast.tryEmit(it.localizedMessage ?: "Failed to delete staff.") }
        }
    }

    fun saveSupplier(
        existingId: String?,
        name: String,
        item: String,
        defaultRate: Double,
        phone: String,
        address: String
    ) {
        viewModelScope.launch {
            repository.saveSupplier(existingId, name, item, defaultRate, phone, address)
                .onSuccess { _toast.tryEmit(if (existingId == null) "Supplier added!" else "Supplier updated!") }
                .onFailure { _toast.tryEmit(it.localizedMessage ?: "Failed to save supplier.") }
        }
    }

    fun deleteSupplier(supplierId: String) {
        viewModelScope.launch {
            repository.deleteSupplier(supplierId)
                .onSuccess { _toast.tryEmit("Supplier deleted.") }
                .onFailure { _toast.tryEmit(it.localizedMessage ?: "Failed to delete supplier.") }
        }
    }

    fun defaultManagerName(): String =
        currentUserName.trim()
            .ifBlank { uiData.value.profile.companyName.trim().takeUnless { it == "My Company" }.orEmpty() }
            .ifBlank { "Manager" }

    fun announceStaffForPayment(staffName: String) {
        if (!uiData.value.profile.voiceEnabled || staffName.isBlank()) return
        val phrase = BengaliWords.paymentSelectAnnouncement(staffName)
        _speakEvent.tryEmit(phrase.bengali)
    }

    fun savePayment(
        existingId: String?,
        date: String,
        staff: StaffMember,
        amount: Double,
        type: String = "debit",
        managerName: String = "",
        note: String
    ) {
        val isEdit = !existingId.isNullOrBlank()
        val safeType = if (type.equals("credit", ignoreCase = true)) "credit" else "debit"
        val effectiveManager = managerName.trim().ifBlank { defaultManagerName() }
        viewModelScope.launch {
            repository.savePayment(existingId, date, staff.id, staff.name, staff.ownerId, amount, safeType, effectiveManager, note)
                .onSuccess {
                    if (isEdit) {
                        _toast.tryEmit("Payment updated!")
                    } else {
                        val phrase = BengaliWords.paymentGivenAnnouncement(effectiveManager, staff.name, amount, safeType)
                        val isSup = staff.ownerId.isNotBlank() && staff.ownerId != "own"
                        val currentMetrics = uiData.value.staffMetricsMap()[staff.id]
                        val projectedBalance = currentMetrics?.let {
                            if (safeType == "credit") it.due + amount else it.due - amount
                        }
                        _celebration.value = PaymentCelebration(
                            managerName = effectiveManager,
                            recipientName = staff.name,
                            recipientPhone = staff.phone,
                            isSupplierStaff = isSup,
                            type = safeType,
                            amount = amount,
                            date = date,
                            note = note,
                            companyName = uiData.value.profile.companyName,
                            updatedBalance = projectedBalance,
                            bengaliText = phrase.bengali,
                            romanText = phrase.roman
                        )
                        if (uiData.value.profile.voiceEnabled) {
                            _speakEvent.tryEmit(phrase.bengali)
                        }
                    }
                }
                .onFailure { _toast.tryEmit(it.localizedMessage ?: "Failed to save payment.") }
        }
    }

    fun deletePayment(paymentId: String) {
        viewModelScope.launch {
            repository.deletePayment(paymentId)
                .onSuccess { _toast.tryEmit("Payment deleted.") }
                .onFailure { _toast.tryEmit(it.localizedMessage ?: "Failed to delete payment.") }
        }
    }

    fun saveInvoice(
        existingId: String?,
        no: String,
        date: String,
        party: String,
        project: String,
        poNo: String,
        description: String,
        items: List<InvoiceItem>,
        gstPct: Double,
        tdsPct: Double,
        retPct: Double,
        gstStatus: String,
        gstFiledDate: String
    ) {
        viewModelScope.launch {
            repository.saveInvoice(existingId, no, date, party, project, poNo, description, items, gstPct, tdsPct, retPct, gstStatus, gstFiledDate)
                .onSuccess { _toast.tryEmit(if (existingId == null) "Invoice saved!" else "Invoice updated!") }
                .onFailure { _toast.tryEmit(it.localizedMessage ?: "Failed to save invoice.") }
        }
    }

    fun toggleInvoiceGst(invoice: InvoiceRecord) {
        viewModelScope.launch {
            repository.toggleInvoiceGst(invoice.id, invoice.gstStatus, Formatters.todayIso())
                .onSuccess {
                    val label = if (invoice.gstStatus == "filed") "GST marked Pending" else "GST marked Filed!"
                    _toast.tryEmit(label)
                }
                .onFailure { _toast.tryEmit(it.localizedMessage ?: "Failed to update GST status.") }
        }
    }

    fun deleteInvoice(invoiceId: String) {
        viewModelScope.launch {
            repository.deleteInvoice(invoiceId)
                .onSuccess { _toast.tryEmit("Invoice deleted.") }
                .onFailure { _toast.tryEmit(it.localizedMessage ?: "Failed to delete invoice.") }
        }
    }

    fun addStockItem(name: String, unit: String, qty: Double, mainLoc: String) {
        viewModelScope.launch {
            repository.addStockItem(name, unit, qty, mainLoc)
                .onSuccess { _toast.tryEmit("Stock item added!") }
                .onFailure { _toast.tryEmit(it.localizedMessage ?: "Failed to add stock item.") }
        }
    }

    fun deleteStockItem(itemId: String) {
        viewModelScope.launch {
            repository.deleteStockItem(itemId)
                .onSuccess { _toast.tryEmit("Stock item deleted.") }
                .onFailure { _toast.tryEmit(it.localizedMessage ?: "Failed to delete stock item.") }
        }
    }

    fun addDispatch(
        date: String,
        item: StockItem,
        qty: Double,
        toLoc: String,
        project: String,
        note: String
    ) {
        viewModelScope.launch {
            repository.addDispatch(date, item.id, item.name, qty, item.mainLoc, toLoc, project, note)
                .onSuccess { _toast.tryEmit("Stock dispatched!") }
                .onFailure { _toast.tryEmit(it.localizedMessage ?: "Failed to record dispatch.") }
        }
    }

    fun deleteDispatch(dispatchId: String) {
        viewModelScope.launch {
            repository.deleteDispatch(dispatchId)
                .onSuccess { _toast.tryEmit("Dispatch deleted.") }
                .onFailure { _toast.tryEmit(it.localizedMessage ?: "Failed to delete dispatch.") }
        }
    }

    fun setAttendance(date: String, staffId: String, status: String) {
        viewModelScope.launch {
            repository.setAttendance(date, staffId, status)
                .onFailure { _toast.tryEmit(it.localizedMessage ?: "Failed to save attendance.") }
        }
    }

    fun cycleAttendance(date: String, staffId: String) {
        val current = uiData.value.attendance["${date}_$staffId"].orEmpty()
        val next = when (current) {
            "" -> "P"
            "P" -> "HD"
            "HD" -> "A"
            "A" -> "L"
            else -> ""
        }
        setAttendance(date, staffId, next)
    }

    fun fillMonthPresent(year: Int, month: Int, staffList: List<StaffMember>) {
        val att = uiData.value.attendance
        val dim = Formatters.daysInMonth(year, month)
        val entries = mutableListOf<Pair<String, String>>()
        staffList.forEach { s ->
            for (d in 1..dim) {
                val dow = Formatters.dayOfWeek(year, month, d)
                if (dow != 0) { // Mon-Sat
                    val ds = Formatters.dateIso(year, month, d)
                    if (att["${ds}_${s.id}"].isNullOrEmpty()) {
                        entries.add(ds to s.id)
                    }
                }
            }
        }
        if (entries.isEmpty()) {
            _toast.tryEmit("All Mon-Sat cells are already marked.")
            return
        }
        viewModelScope.launch {
            repository.batchMarkAttendance(entries)
                .onSuccess { count -> _toast.tryEmit("Marked $count cells as Present!") }
                .onFailure { _toast.tryEmit(it.localizedMessage ?: "Batch update failed.") }
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAllUserData()
                .onSuccess { _toast.tryEmit("All business records cleared.") }
                .onFailure { _toast.tryEmit(it.localizedMessage ?: "Failed to clear data.") }
        }
    }

    // --- Backup JSON Export / Import ---

    fun exportBackupJson(): String {
        val d = uiData.value
        val root = JSONObject()
        root.put("company", JSONObject().apply {
            put("name", d.profile.companyName)
            put("phone", d.profile.phone)
            put("address", d.profile.address)
            put("gstNo", d.profile.gstNo)
            put("panNo", d.profile.panNo)
            put("description", d.profile.description)
            put("pcModeEnabled", d.profile.pcModeEnabled)
            put("voiceEnabled", d.profile.voiceEnabled)
        })
        root.put("suppliers", JSONArray().apply {
            d.suppliers.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id); put("name", s.name); put("item", s.item)
                    put("defaultRate", s.defaultRate); put("phone", s.phone); put("address", s.address)
                })
            }
        })
        root.put("staff", JSONArray().apply {
            d.staff.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id); put("ownerId", s.ownerId); put("name", s.name)
                    put("role", s.role); put("phone", s.phone); put("address", s.address); put("rate", s.rate)
                })
            }
        })
        root.put("payments", JSONArray().apply {
            d.payments.forEach { p ->
                put(JSONObject().apply {
                    put("date", p.date); put("staffId", p.staffId); put("staffName", p.staffName)
                    put("ownerId", p.ownerId); put("amount", p.amount)
                    put("type", p.type.ifBlank { "debit" })
                    put("managerName", p.managerName)
                    put("note", p.note)
                })
            }
        })
        root.put("invoices", JSONArray().apply {
            d.invoices.forEach { inv ->
                put(JSONObject().apply {
                    put("no", inv.no); put("date", inv.date); put("party", inv.party); put("project", inv.project)
                    put("poNo", inv.poNo); put("description", inv.description)
                    put("gstPct", inv.gstPct); put("tdsPct", inv.tdsPct); put("retPct", inv.retPct)
                    put("gstStatus", inv.gstStatus); put("gstFiledDate", inv.gstFiledDate)
                    put("items", JSONArray().apply {
                        inv.items.forEach { it ->
                            put(JSONObject().apply {
                                put("desc", it.desc); put("qty", it.qty); put("unit", it.unit); put("rate", it.rate)
                            })
                        }
                    })
                })
            }
        })
        root.put("stockItems", JSONArray().apply {
            d.stockItems.forEach { it ->
                put(JSONObject().apply {
                    put("id", it.id); put("name", it.name); put("unit", it.unit)
                    put("qty", it.qty); put("mainLoc", it.mainLoc)
                })
            }
        })
        root.put("dispatches", JSONArray().apply {
            d.dispatches.forEach { dsp ->
                put(JSONObject().apply {
                    put("date", dsp.date); put("itemId", dsp.itemId); put("itemName", dsp.itemName)
                    put("qty", dsp.qty); put("fromLoc", dsp.fromLoc); put("toLoc", dsp.toLoc)
                    put("project", dsp.project); put("note", dsp.note)
                })
            }
        })
        root.put("attendance", JSONObject().apply {
            d.attendance.forEach { (k, v) -> put(k, v) }
        })
        return root.toString(2)
    }

    fun importBackupJson(rawJson: String) {
        viewModelScope.launch {
            try {
                val idRegex = Regex("^[a-zA-Z0-9_\\-]+$")
                val root = JSONObject(rawJson)
                root.optJSONObject("company")?.let { c ->
                    repository.saveProfile(
                        c.optString("name", "My Company"),
                        c.optString("phone", ""),
                        c.optString("address", ""),
                        c.optString("gstNo", ""),
                        c.optString("panNo", ""),
                        c.optString("description", ""),
                        c.optBoolean("pcModeEnabled", false),
                        c.optBoolean("voiceEnabled", true)
                    )
                }
                root.optJSONArray("suppliers")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val name = o.optString("name").trim()
                        if (name.isBlank()) continue
                        repository.saveSupplier(
                            existingId = o.optString("id").takeIf { it.isNotBlank() && it.matches(idRegex) },
                            name = name,
                            item = o.optString("item"),
                            defaultRate = o.optDouble("defaultRate", 0.0).coerceAtLeast(0.0),
                            phone = o.optString("phone"),
                            address = o.optString("address")
                        )
                    }
                }
                root.optJSONArray("staff")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val name = o.optString("name").trim()
                        if (name.isBlank()) continue
                        repository.saveStaff(
                            existingId = o.optString("id").takeIf { it.isNotBlank() && it.matches(idRegex) },
                            ownerId = o.optString("ownerId", "own").ifBlank { "own" },
                            name = name,
                            role = o.optString("role"),
                            phone = o.optString("phone"),
                            address = o.optString("address"),
                            rate = o.optDouble("rate", 0.0).coerceAtLeast(0.0)
                        )
                    }
                }
                root.optJSONArray("payments")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val staffId = o.optString("staffId").trim()
                        val amount = o.optDouble("amount", 0.0)
                        if (staffId.isBlank() || amount <= 0.0) continue
                        repository.savePayment(
                            existingId = null,
                            date = o.optString("date", Formatters.todayIso()),
                            staffId = staffId,
                            staffName = o.optString("staffName", "Staff"),
                            ownerId = o.optString("ownerId", "own").ifBlank { "own" },
                            amount = amount,
                            type = o.optString("type", "debit"),
                            managerName = o.optString("managerName", ""),
                            note = o.optString("note")
                        )
                    }
                }
                root.optJSONArray("invoices")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val itemsArr = o.optJSONArray("items") ?: JSONArray()
                        val items = (0 until minOf(itemsArr.length(), 50)).mapNotNull { j ->
                            val it = itemsArr.optJSONObject(j) ?: return@mapNotNull null
                            val desc = it.optString("desc").trim()
                            val qty = it.optDouble("qty", 1.0)
                            if (desc.isBlank() || qty <= 0.0) return@mapNotNull null
                            InvoiceItem(
                                desc = desc,
                                qty = qty,
                                unit = it.optString("unit", "pcs").ifBlank { "pcs" },
                                rate = it.optDouble("rate", 0.0).coerceAtLeast(0.0)
                            )
                        }
                        val party = o.optString("party").trim()
                        if (items.isNotEmpty() && party.isNotBlank()) {
                            repository.saveInvoice(
                                existingId = null,
                                no = o.optString("no", "INV-${i + 1}").ifBlank { "INV-${i + 1}" },
                                date = o.optString("date", Formatters.todayIso()),
                                party = party,
                                project = o.optString("project"),
                                poNo = o.optString("poNo"),
                                description = o.optString("description"),
                                items = items,
                                gstPct = o.optDouble("gstPct", 18.0).coerceIn(0.0, 100.0),
                                tdsPct = o.optDouble("tdsPct", 0.0).coerceIn(0.0, 100.0),
                                retPct = o.optDouble("retPct", 0.0).coerceIn(0.0, 100.0),
                                gstStatus = o.optString("gstStatus", "pending"),
                                gstFiledDate = o.optString("gstFiledDate", "")
                            )
                        }
                    }
                }
                val stockIdMap = mutableMapOf<String, String>()
                root.optJSONArray("stockItems")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val name = o.optString("name").trim()
                        if (name.isBlank()) continue
                        val rawId = o.optString("id").takeIf { it.isNotBlank() && it.matches(idRegex) }
                        repository.addStockItem(
                            name = name,
                            unit = o.optString("unit", "pcs").ifBlank { "pcs" },
                            qty = o.optDouble("qty", 0.0).coerceAtLeast(0.0),
                            mainLoc = o.optString("mainLoc", "Main Store").ifBlank { "Main Store" },
                            existingId = rawId
                        ).onSuccess { savedId ->
                            if (rawId != null) stockIdMap[rawId] = savedId
                        }
                    }
                }
                root.optJSONArray("dispatches")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val rawItemId = o.optString("itemId").trim()
                        val qty = o.optDouble("qty", 0.0)
                        val toLoc = o.optString("toLoc").trim()
                        if (rawItemId.isBlank() || qty <= 0.0 || toLoc.isBlank()) continue
                        repository.addDispatch(
                            date = o.optString("date", Formatters.todayIso()),
                            itemId = stockIdMap[rawItemId] ?: rawItemId,
                            itemName = o.optString("itemName", "Item").ifBlank { "Item" },
                            qty = qty,
                            fromLoc = o.optString("fromLoc", "Main Store").ifBlank { "Main Store" },
                            toLoc = toLoc,
                            project = o.optString("project"),
                            note = o.optString("note")
                        )
                    }
                }
                root.optJSONObject("attendance")?.let { attObj ->
                    val keys = attObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val st = attObj.optString(k)
                        val date = k.substringBefore("_")
                        val sid = k.substringAfter("_", "")
                        if (date.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$")) && sid.isNotBlank() && sid.matches(idRegex) && st in setOf("P", "A", "L", "HD", "H", "C")) {
                            repository.setAttendance(date, sid, st)
                        }
                    }
                }
                _toast.tryEmit("Backup imported successfully!")
            } catch (e: Exception) {
                _toast.tryEmit("Invalid backup JSON: ${e.localizedMessage}")
            }
        }
    }

    private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    companion object {
        private const val TAG = "BusinessVM"
    }
}
