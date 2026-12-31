package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CompanyProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val companyName: String = "My Company",
    val phone: String = "",
    val address: String = "",
    val gstNo: String = "",
    val panNo: String = "",
    val description: String = "",
    val pcModeEnabled: Boolean = false,
    val voiceEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StaffMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val ownerId: String = "own",
    val name: String = "",
    val role: String = "",
    val phone: String = "",
    val address: String = "",
    val rate: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Supplier(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val item: String = "",
    val defaultRate: Double = 0.0,
    val phone: String = "",
    val address: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val date: String = "",
    val staffId: String = "",
    val staffName: String = "",
    val ownerId: String = "own",
    val amount: Double = 0.0,
    val type: String = "debit",
    val payMode: String = "Cash",
    val managerName: String = "",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InvoiceItem(
    val desc: String = "",
    val qty: Double = 1.0,
    val unit: String = "km",
    val rate: Double = 0.0
)

@Keep
@IgnoreExtraProperties
data class InvoiceRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val no: String = "",
    val date: String = "",
    val party: String = "",
    val partyAddress: String = "",
    val project: String = "",
    val poNo: String = "",
    val description: String = "",
    val items: List<InvoiceItem> = emptyList(),
    val gstPct: Double = 18.0,
    val tdsPct: Double = 0.0,
    val retPct: Double = 0.0,
    val subtotal: Double = 0.0,
    val gstAmount: Double = 0.0,
    val tdsAmount: Double = 0.0,
    val retentionAmount: Double = 0.0,
    val netTotal: Double = 0.0,
    val gstStatus: String = "pending",
    val gstFiledDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StockItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val unit: String = "pcs",
    val qty: Double = 0.0,
    val mainLoc: String = "Main Store",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StockDispatch(
    @DocumentId val id: String = "",
    val userId: String = "",
    val date: String = "",
    val itemId: String = "",
    val itemName: String = "",
    val qty: Double = 0.0,
    val fromLoc: String = "Main Store",
    val toLoc: String = "",
    val project: String = "",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val date: String = "",
    val staffId: String = "",
    val status: String = "P",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

// Computed ledger metrics
data class StaffMetrics(
    val days: Double,
    val presentDays: Int = 0,
    val halfDays: Int = 0,
    val absentDays: Int = 0,
    val leaveDays: Int = 0,
    val rate: Double,
    val earned: Double,
    val credit: Double = 0.0,
    val paid: Double,
    val due: Double
)

data class InvoiceTotals(
    val subtotal: Double,
    val gstAmount: Double,
    val tdsAmount: Double,
    val retentionAmount: Double,
    val netTotal: Double
)

data class ProjectTaxSummary(
    val project: String,
    val count: Int,
    val subtotal: Double,
    val gst: Double,
    val tds: Double,
    val retention: Double,
    val net: Double
)

data class SupplierSummary(
    val supplier: Supplier,
    val staffCount: Int,
    val earned: Double,
    val paid: Double,
    val balance: Double
)

data class StockLocationEntry(
    val location: String,
    val qty: Double,
    val isMain: Boolean
)

data class LocationStockItem(
    val itemId: String,
    val itemName: String,
    val unit: String,
    val qty: Double,
    val isMainForItem: Boolean
)

data class LocationInventorySummary(
    val location: String,
    val isMainLocation: Boolean,
    val items: List<LocationStockItem>
)

data class PaymentCelebration(
    val managerName: String = "",
    val recipientName: String,
    val recipientPhone: String = "",
    val isSupplierStaff: Boolean,
    val type: String = "debit",
    val amount: Double,
    val date: String = "",
    val note: String = "",
    val companyName: String = "",
    val updatedBalance: Double? = null,
    val bengaliText: String,
    val romanText: String
)

fun calcInvoiceTotals(
    items: List<InvoiceItem>,
    gstPct: Double,
    tdsPct: Double,
    retPct: Double
): InvoiceTotals {
    val sub = items.sumOf { it.qty * it.rate }
    val gst = sub * (gstPct.coerceAtLeast(0.0) / 100.0)
    val tds = sub * (tdsPct.coerceAtLeast(0.0) / 100.0)
    val ret = sub * (retPct.coerceAtLeast(0.0) / 100.0)
    return InvoiceTotals(sub, gst, tds, ret, sub + gst - tds - ret)
}

data class StaffLedgerRow(
    val date: String,
    val payMode: String,
    val particular: String,
    val debit: Double,
    val credit: Double,
    val balance: Double,
    val isAutoSalary: Boolean = false,
    val paymentRecord: PaymentRecord? = null
)

val INVOICE_UNITS = listOf("km", "ckm", "mtr", "pcs", "kg", "gm", "box", "ltr", "sqft", "set", "nos")
val STOCK_UNITS = listOf("pcs", "mtr", "km", "ckm", "kg", "bag", "box", "set")
val PAYMENT_MODES = listOf("Cash", "UPI", "Bank Transfer", "Cheque", "Other")
val ATTENDANCE_STATUS_ORDER = listOf("P", "HD", "A", "L", "")
