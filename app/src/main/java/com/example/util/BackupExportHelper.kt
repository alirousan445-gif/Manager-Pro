package com.example.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.util.Patterns
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.viewmodel.BusinessUiData
import java.io.File
import java.io.FileOutputStream

object BackupExportHelper {
    private const val PREFS_NAME = "backup_prefs"
    private const val KEY_BACKUP_EMAIL = "backup_email"
    private const val KEY_DAILY_REMINDER = "daily_reminder_enabled"
    private const val KEY_LAST_BACKUP_DATE = "last_backup_date"
    private const val KEY_LAST_BACKUP_FORMAT = "last_backup_format"
    private const val BACKUP_DIR_NAME = "backups"

    // --- Local Preferences ---

    fun getBackupEmail(context: Context, fallbackEmail: String = ""): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_BACKUP_EMAIL, null)?.trim().orEmpty()
        return saved.ifBlank { fallbackEmail.trim() }
    }

    fun setBackupEmail(context: Context, email: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_BACKUP_EMAIL, email.trim())
            .apply()
    }

    fun isDailyReminderEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_DAILY_REMINDER, true)

    fun setDailyReminderEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DAILY_REMINDER, enabled)
            .apply()
    }

    fun getLastBackupDate(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_BACKUP_DATE, "").orEmpty()

    fun getLastBackupFormat(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_BACKUP_FORMAT, "").orEmpty()

    fun markBackupSentToday(context: Context, formatLabel: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_BACKUP_DATE, Formatters.todayIso())
            .putString(KEY_LAST_BACKUP_FORMAT, formatLabel)
            .apply()
    }

    fun isDailyBackupPending(context: Context): Boolean {
        if (!isDailyReminderEnabled(context)) return false
        return getLastBackupDate(context) != Formatters.todayIso()
    }

    fun isValidEmail(email: String): Boolean {
        val trimmed = email.trim()
        return trimmed.isNotEmpty() && Patterns.EMAIL_ADDRESS.matcher(trimmed).matches()
    }

    // --- Excel-compatible UTF-8 BOM CSV ---

    private fun csvCell(raw: Any?, preventFormula: Boolean = true): String {
        var s = raw?.toString().orEmpty()
        if (preventFormula && s.isNotEmpty()) {
            val first = s[0]
            if (first == '=' || first == '+' || first == '@' || (first == '-' && s.any { it.isLetter() })) {
                s = "'$s"
            }
        }
        val needsQuotes = s.contains(',') || s.contains('"') || s.contains('\n') || s.contains('\r')
        return if (needsQuotes) "\"${s.replace("\"", "\"\"")}\"" else s
    }

    private fun csvNum(value: Double): String =
        String.format(java.util.Locale.US, "%.2f", value)

    private fun StringBuilder.appendRow(vararg cells: String) {
        append(cells.joinToString(","))
        append("\r\n")
    }

    fun buildExcelCsv(data: BusinessUiData): String {
        val today = Formatters.todayIso()
        val metricsMap = data.staffMetricsMap()
        val supSummaries = data.supplierSummaries(metricsMap)
        val locationSummaries = data.locationInventorySummaries()
        var totalPayable = 0.0
        var totalReceivable = 0.0
        data.staff.forEach { s ->
            val due = metricsMap[s.id]?.due ?: 0.0
            if (due > 0) totalPayable += due else if (due < 0) totalReceivable += -due
        }
        val totalBasicIncome = data.invoices.sumOf { it.subtotal }
        val totalExpensePaid = data.payments
            .filter { !it.type.equals("credit", ignoreCase = true) }
            .sumOf { it.amount }
        val netCashAfterExpense = totalBasicIncome - totalExpensePaid
        val totalGst = data.invoices.sumOf { it.gstAmount }
        val totalTds = data.invoices.sumOf { it.tdsAmount }
        val totalRet = data.invoices.sumOf { it.retentionAmount }
        val totalNetInvoice = data.invoices.sumOf { it.netTotal }

        return buildString {
            // UTF-8 BOM so Microsoft Excel opens Unicode / INR / Bengali properly
            append('\uFEFF')

            appendRow(csvCell("BUSINESS MANAGER PRO - DAILY BACKUP REPORT"))
            appendRow(csvCell("Backup Date"), csvCell(today))
            appendRow(csvCell("Company Name"), csvCell(data.profile.companyName))
            appendRow(csvCell("Phone"), csvCell(data.profile.phone))
            appendRow(csvCell("Address"), csvCell(data.profile.address))
            appendRow(csvCell("GST No"), csvCell(data.profile.gstNo))
            appendRow(csvCell("PAN No"), csvCell(data.profile.panNo))
            appendRow(csvCell("Description"), csvCell(data.profile.description))
            appendRow()

            appendRow(csvCell("SUMMARY METRICS"), csvCell("VALUE"))
            appendRow(csvCell("Total Staff"), csvCell(data.staff.size, false))
            appendRow(csvCell("Total Suppliers"), csvCell(data.suppliers.size, false))
            appendRow(csvCell("Total Invoices"), csvCell(data.invoices.size, false))
            appendRow(csvCell("Income (Basic Amount)"), csvNum(totalBasicIncome))
            appendRow(csvCell("Total Expense (Payments / Advance)"), csvNum(totalExpensePaid))
            appendRow(csvCell("Net Balance (Basic Income - Expense)"), csvNum(netCashAfterExpense))
            appendRow(csvCell("Total GST"), csvNum(totalGst))
            appendRow(csvCell("Total TDS"), csvNum(totalTds))
            appendRow(csvCell("Total Retention"), csvNum(totalRet))
            appendRow(csvCell("Total Invoice Net"), csvNum(totalNetInvoice))
            appendRow(csvCell("Total Payable (I Have To Pay)"), csvNum(totalPayable))
            appendRow(csvCell("Total Receivable (Advance)"), csvNum(totalReceivable))
            appendRow()

            appendRow(csvCell("STAFF & ATTENDANCE LEDGER"))
            appendRow(
                csvCell("Name"), csvCell("Owner"), csvCell("Role"), csvCell("Phone"), csvCell("Address"),
                csvCell("Rate/Day"), csvCell("Present"), csvCell("Half-Day"), csvCell("Absent"), csvCell("Leave"),
                csvCell("Payable Days"), csvCell("Earned"), csvCell("Credit/Bonus"), csvCell("Debit/Paid"), csvCell("Balance Due")
            )
            data.staff.forEach { s ->
                val m = metricsMap[s.id]
                appendRow(
                    csvCell(s.name),
                    csvCell(data.ownerName(s.ownerId)),
                    csvCell(s.role),
                    csvCell(s.phone),
                    csvCell(s.address),
                    csvNum(m?.rate ?: s.rate),
                    csvCell(m?.presentDays ?: 0, false),
                    csvCell(m?.halfDays ?: 0, false),
                    csvCell(m?.absentDays ?: 0, false),
                    csvCell(m?.leaveDays ?: 0, false),
                    csvNum(m?.days ?: 0.0),
                    csvNum(m?.earned ?: 0.0),
                    csvNum(m?.credit ?: 0.0),
                    csvNum(m?.paid ?: 0.0),
                    csvNum(m?.due ?: 0.0)
                )
            }
            appendRow()

            appendRow(csvCell("SUPPLIERS"))
            appendRow(
                csvCell("Name"), csvCell("Item / Work"), csvCell("Default Rate"), csvCell("Phone"),
                csvCell("Address"), csvCell("Staff Count"), csvCell("Total Credit"), csvCell("Total Debit/Paid"), csvCell("Balance")
            )
            supSummaries.forEach { ss ->
                val sup = ss.supplier
                appendRow(
                    csvCell(sup.name),
                    csvCell(sup.item),
                    csvNum(sup.defaultRate),
                    csvCell(sup.phone),
                    csvCell(sup.address),
                    csvCell(ss.staffCount, false),
                    csvNum(ss.earned),
                    csvNum(ss.paid),
                    csvNum(ss.balance)
                )
            }
            appendRow()

            appendRow(csvCell("PAYMENTS LEDGER (DEBIT / CREDIT)"))
            appendRow(
                csvCell("Date"), csvCell("Type"), csvCell("Pay Mode"), csvCell("Manager"), csvCell("Recipient"),
                csvCell("Owner"), csvCell("Amount"), csvCell("Note")
            )
            data.payments.sortedByDescending { it.date }.forEach { p ->
                val typeLabel = if (p.type.equals("credit", ignoreCase = true)) "CREDIT" else "DEBIT"
                appendRow(
                    csvCell(p.date),
                    csvCell(typeLabel),
                    csvCell(p.payMode.ifBlank { "Cash" }),
                    csvCell(p.managerName),
                    csvCell(p.staffName),
                    csvCell(data.ownerName(p.ownerId)),
                    csvNum(p.amount),
                    csvCell(p.note)
                )
            }
            appendRow()

            appendRow(csvCell("STAFF RUNNING LEDGER (AUTO MONTHLY SALARY)"))
            appendRow(
                csvCell("Staff Name"), csvCell("Date"), csvCell("Pay Mode"),
                csvCell("Particular"), csvCell("Debit"), csvCell("Credit"), csvCell("Balance")
            )
            data.staff.forEach { s ->
                val rows = data.staffLedgerRows(s)
                if (rows.isNotEmpty()) {
                    rows.forEach { r ->
                        appendRow(
                            csvCell(s.name),
                            csvCell(r.date),
                            csvCell(r.payMode),
                            csvCell(r.particular),
                            if (r.debit > 0.004) csvNum(r.debit) else "",
                            if (r.credit > 0.004) csvNum(r.credit) else "",
                            csvNum(r.balance)
                        )
                    }
                    val tDr = rows.sumOf { it.debit }
                    val tCr = rows.sumOf { it.credit }
                    val tBal = rows.last().balance
                    appendRow(
                        csvCell("${s.name} TOTAL"),
                        csvCell(""),
                        csvCell(""),
                        csvCell("Closing Balance"),
                        csvNum(tDr),
                        csvNum(tCr),
                        csvNum(tBal)
                    )
                }
            }
            appendRow()

            appendRow(csvCell("INVOICES & GST"))
            appendRow(
                csvCell("Invoice No"), csvCell("Date"), csvCell("Party"), csvCell("Party Address"), csvCell("Project"), csvCell("PO No"),
                csvCell("Description"), csvCell("Basic Amount"), csvCell("GST %"), csvCell("GST Amount"),
                csvCell("TDS %"), csvCell("TDS Amount"), csvCell("Retention %"), csvCell("Retention Amount"),
                csvCell("Net Total"), csvCell("GST Status"), csvCell("GST Filed Date"), csvCell("Items")
            )
            data.invoices.sortedByDescending { it.date }.forEach { inv ->
                val itemsText = inv.items.joinToString(" | ") {
                    "${it.desc} (${Formatters.qty(it.qty)} ${it.unit} x ${csvNum(it.rate)})"
                }
                appendRow(
                    csvCell(inv.no),
                    csvCell(inv.date),
                    csvCell(inv.party),
                    csvCell(inv.partyAddress),
                    csvCell(inv.project),
                    csvCell(inv.poNo),
                    csvCell(inv.description),
                    csvNum(inv.subtotal),
                    csvNum(inv.gstPct),
                    csvNum(inv.gstAmount),
                    csvNum(inv.tdsPct),
                    csvNum(inv.tdsAmount),
                    csvNum(inv.retPct),
                    csvNum(inv.retentionAmount),
                    csvNum(inv.netTotal),
                    csvCell(inv.gstStatus.uppercase()),
                    csvCell(inv.gstFiledDate),
                    csvCell(itemsText)
                )
            }
            appendRow()

            appendRow(csvCell("STOCK INVENTORY (MAIN VS OTHER SITES)"))
            appendRow(csvCell("Item Name"), csvCell("Unit"), csvCell("Main Location"), csvCell("Opening Qty"), csvCell("In Main"), csvCell("Other Sites Breakdown"))
            data.stockItems.forEach { item ->
                val locs = data.stockLocationsForItem(item)
                val inMain = locs.find { it.isMain }?.qty ?: 0.0
                val others = locs.filterNot { it.isMain }.joinToString(" | ") { "${it.location}: ${Formatters.qty(it.qty)}" }
                appendRow(
                    csvCell(item.name),
                    csvCell(item.unit),
                    csvCell(item.mainLoc),
                    csvNum(item.qty),
                    csvNum(inMain),
                    csvCell(others)
                )
            }
            appendRow()

            appendRow(csvCell("LOCATION-WISE STOCK SUMMARY"))
            appendRow(csvCell("Location / Site"), csvCell("Type"), csvCell("Item"), csvCell("Qty"), csvCell("Unit"))
            locationSummaries.forEach { summary ->
                val typeTag = if (summary.isMainLocation) "MAIN" else "OTHER SITE"
                summary.items.forEach { li ->
                    appendRow(
                        csvCell(summary.location),
                        csvCell(typeTag),
                        csvCell(li.itemName),
                        csvNum(li.qty),
                        csvCell(li.unit)
                    )
                }
            }
            appendRow()

            appendRow(csvCell("STOCK DISPATCHES"))
            appendRow(csvCell("Date"), csvCell("Item"), csvCell("Qty"), csvCell("From"), csvCell("To"), csvCell("Project"), csvCell("Note"))
            data.dispatches.sortedByDescending { it.date }.forEach { d ->
                appendRow(
                    csvCell(d.date),
                    csvCell(d.itemName),
                    csvNum(d.qty),
                    csvCell(d.fromLoc),
                    csvCell(d.toLoc),
                    csvCell(d.project),
                    csvCell(d.note)
                )
            }
            appendRow()

            appendRow(csvCell("ATTENDANCE RECORDS"))
            appendRow(csvCell("Date"), csvCell("Staff Name"), csvCell("Status"))
            val staffNameMap = data.staff.associateBy({ it.id }, { it.name })
            data.attendance.entries.sortedByDescending { it.key }.forEach { (key, status) ->
                val date = key.substringBefore("_")
                val staffId = key.substringAfter("_", "")
                val name = staffNameMap[staffId] ?: staffId
                appendRow(csvCell(date), csvCell(name), csvCell(status))
            }
        }
    }

    private fun backupDirectory(context: Context): File {
        val dir = File(context.cacheDir, BACKUP_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        // Keep cache tidy by removing backup files older than 3 days
        val cutoff = System.currentTimeMillis() - (3L * 24 * 60 * 60 * 1000)
        dir.listFiles()?.forEach { f ->
            if (f.lastModified() < cutoff) f.delete()
        }
        return dir
    }

    fun generateExcelFile(context: Context, data: BusinessUiData): File {
        val file = File(backupDirectory(context), "BusinessManager-Backup-${Formatters.todayIso()}.csv")
        file.writeText(buildExcelCsv(data), Charsets.UTF_8)
        return file
    }

    // --- Paginated A4 PDF Report ---

    fun generatePdfFile(context: Context, data: BusinessUiData): File {
        val pageWidth = 595
        val pageHeight = 842
        val margin = 32f
        val contentWidth = pageWidth - margin * 2
        val today = Formatters.todayIso()

        val metricsMap = data.staffMetricsMap()
        val supSummaries = data.supplierSummaries(metricsMap)
        val pdfLocationSummaries = data.locationInventorySummaries()
        var totalPayable = 0.0
        var totalReceivable = 0.0
        data.staff.forEach { s ->
            val due = metricsMap[s.id]?.due ?: 0.0
            if (due > 0) totalPayable += due else if (due < 0) totalReceivable += -due
        }
        val totalBasicIncome = data.invoices.sumOf { it.subtotal }
        val totalGst = data.invoices.sumOf { it.gstAmount }
        val totalTds = data.invoices.sumOf { it.tdsAmount }
        val totalRet = data.invoices.sumOf { it.retentionAmount }

        val doc = PdfDocument()
        var pageNum = 0
        var page: PdfDocument.Page? = null
        var canvas: Canvas? = null
        var y = margin

        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E1B4B") }
        val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F1F5F9") }
        val rowStripe = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F8FAFC") }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 0.7f
        }
        val whiteTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E0E7FF")
            textSize = 9f
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#312E81")
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerCellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 7.8f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 7.5f
        }
        val autoSalaryBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EEF2FF") }
        val greenBalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#065F46")
            textSize = 7.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val redBalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#BE123C")
            textSize = 7.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        fun trimText(text: String, maxChars: Int): String =
            if (text.length > maxChars) text.take(maxChars - 1) + "…" else text

        fun startPage() {
            page?.let { current ->
                canvas?.drawText(
                    "Page $pageNum  •  ${data.profile.companyName}  •  Generated $today",
                    margin,
                    pageHeight - 16f,
                    mutedPaint
                )
                doc.finishPage(current)
            }
            pageNum++
            val info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
            page = doc.startPage(info)
            canvas = page!!.canvas
            y = margin
            if (pageNum == 1) {
                canvas!!.drawRoundRect(RectF(margin, y, margin + contentWidth, y + 66f), 10f, 10f, headerBg)
                canvas!!.drawText(trimText(data.profile.companyName.ifBlank { "Business Manager Pro" }, 46), margin + 14f, y + 24f, whiteTitle)
                val contactLine = listOfNotNull(
                    data.profile.phone.takeIf { it.isNotBlank() }?.let { "Ph: $it" },
                    data.profile.gstNo.takeIf { it.isNotBlank() }?.let { "GST: $it" },
                    data.profile.panNo.takeIf { it.isNotBlank() }?.let { "PAN: $it" }
                ).joinToString("   |   ").ifBlank { "Daily Business Backup Report" }
                canvas!!.drawText(trimText(contactLine, 82), margin + 14f, y + 41f, whiteSub)
                canvas!!.drawText("Backup Date: $today   •   Staff: ${data.staff.size}   •   Suppliers: ${data.suppliers.size}   •   Invoices: ${data.invoices.size}", margin + 14f, y + 56f, whiteSub)
                y += 80f
            } else {
                canvas!!.drawText("${data.profile.companyName} — Daily Backup ($today)", margin, y + 10f, mutedPaint)
                y += 20f
                canvas!!.drawLine(margin, y, margin + contentWidth, y, linePaint)
                y += 10f
            }
        }

        fun ensureSpace(heightNeeded: Float) {
            if (page == null || y + heightNeeded > pageHeight - 36f) {
                startPage()
            }
        }

        fun drawSectionTitle(title: String) {
            ensureSpace(32f)
            y += 6f
            canvas!!.drawText(title, margin, y + 10f, sectionPaint)
            y += 15f
            canvas!!.drawLine(margin, y, margin + contentWidth, y, linePaint)
            y += 6f
        }

        fun drawTableRow(cols: List<Pair<String, Float>>, paint: Paint, shade: Boolean = false, rowHeight: Float = 14f) {
            ensureSpace(rowHeight + 2f)
            if (shade) {
                canvas!!.drawRect(margin, y - 9f, margin + contentWidth, y + rowHeight - 9f, rowStripe)
            }
            var x = margin + 4f
            cols.forEach { (text, width) ->
                val maxChars = (width / 4.3f).toInt().coerceAtLeast(4)
                canvas!!.drawText(trimText(text, maxChars), x, y, paint)
                x += width
            }
            y += rowHeight
        }

        startPage()

        // Summary KPI grid (3 rows x 3 cols)
        val totalExpensePaid = data.payments
            .filter { !it.type.equals("credit", ignoreCase = true) }
            .sumOf { it.amount }
        val netCashAfterExpense = totalBasicIncome - totalExpensePaid
        val kpis = listOf(
            "Income (Basic)" to Formatters.money(totalBasicIncome),
            "Expense (Paid/Adv)" to "-${Formatters.money(totalExpensePaid)}",
            "Net (Basic - Exp)" to Formatters.money(netCashAfterExpense),
            "Total Payable" to Formatters.money(totalPayable),
            "Total Receivable" to Formatters.money(totalReceivable),
            "Total GST" to Formatters.money(totalGst),
            "Total TDS" to Formatters.money(totalTds),
            "Total Retention" to Formatters.money(totalRet),
            "Staff / Suppliers" to "${data.staff.size} / ${data.suppliers.size}"
        )
        val boxW = (contentWidth - 16f) / 3f
        kpis.chunked(3).forEach { row ->
            ensureSpace(40f)
            row.forEachIndexed { idx, (label, value) ->
                val bx = margin + idx * (boxW + 8f)
                canvas!!.drawRoundRect(RectF(bx, y, bx + boxW, y + 34f), 6f, 6f, cardBg)
                canvas!!.drawText(label, bx + 8f, y + 13f, mutedPaint)
                canvas!!.drawText(value, bx + 8f, y + 26f, headerCellPaint)
            }
            y += 40f
        }

        // Staff Ledger
        drawSectionTitle("Staff Attendance & Debit/Credit Ledger (${data.staff.size})")
        val staffCols = listOf(125f, 82f, 52f, 68f, 68f, 68f, 68f)
        drawTableRow(
            listOf("Name" to staffCols[0], "Owner" to staffCols[1], "Days" to staffCols[2], "Earned" to staffCols[3], "Credit" to staffCols[4], "Debit/Paid" to staffCols[5], "Balance" to staffCols[6]),
            headerCellPaint,
            shade = true,
            rowHeight = 14f
        )
        data.staff.forEachIndexed { i, s ->
            val m = metricsMap[s.id]
            drawTableRow(
                listOf(
                    s.name to staffCols[0],
                    data.ownerName(s.ownerId) to staffCols[1],
                    "${Formatters.qty(m?.days ?: 0.0)}d" to staffCols[2],
                    Formatters.money(m?.earned ?: 0.0) to staffCols[3],
                    Formatters.money(m?.credit ?: 0.0) to staffCols[4],
                    Formatters.money(m?.paid ?: 0.0) to staffCols[5],
                    Formatters.money(m?.due ?: 0.0) to staffCols[6]
                ),
                bodyPaint,
                shade = i % 2 == 1
            )
        }

        // Suppliers
        if (supSummaries.isNotEmpty()) {
            drawSectionTitle("Suppliers Summary (${supSummaries.size})")
            val sc = listOf(140f, 100f, 55f, 78f, 78f, 80f)
            drawTableRow(
                listOf("Supplier" to sc[0], "Item" to sc[1], "Staff" to sc[2], "Credit" to sc[3], "Debit/Paid" to sc[4], "Balance" to sc[5]),
                headerCellPaint,
                shade = true
            )
            supSummaries.forEachIndexed { i, ss ->
                drawTableRow(
                    listOf(
                        ss.supplier.name to sc[0],
                        ss.supplier.item to sc[1],
                        ss.staffCount.toString() to sc[2],
                        Formatters.money(ss.earned) to sc[3],
                        Formatters.money(ss.paid) to sc[4],
                        Formatters.money(ss.balance) to sc[5]
                    ),
                    bodyPaint,
                    shade = i % 2 == 1
                )
            }
        }

        // Payments
        if (data.payments.isNotEmpty()) {
            drawSectionTitle("Payments Ledger (${data.payments.size})")
            val pc = listOf(60f, 26f, 56f, 78f, 92f, 68f, 151f)
            drawTableRow(
                listOf("Date" to pc[0], "Typ" to pc[1], "Mode" to pc[2], "Manager" to pc[3], "Recipient" to pc[4], "Amount" to pc[5], "Note" to pc[6]),
                headerCellPaint,
                shade = true
            )
            data.payments.sortedByDescending { it.date }.forEachIndexed { i, p ->
                val typeTag = if (p.type.equals("credit", ignoreCase = true)) "CR" else "DR"
                drawTableRow(
                    listOf(
                        p.date to pc[0],
                        typeTag to pc[1],
                        p.payMode.ifBlank { "Cash" } to pc[2],
                        p.managerName.ifBlank { "-" } to pc[3],
                        p.staffName to pc[4],
                        Formatters.money(p.amount) to pc[5],
                        p.note to pc[6]
                    ),
                    bodyPaint,
                    shade = i % 2 == 1
                )
            }
        }

        // Staff Running Ledger (Auto Monthly Salary + Debit/Credit)
        val staffWithLedger = data.staff.map { it to data.staffLedgerRows(it) }.filter { it.second.isNotEmpty() }
        if (staffWithLedger.isNotEmpty()) {
            drawSectionTitle("Staff Running Ledger (Auto Monthly Salary)")
            val lc = listOf(62f, 54f, 201f, 68f, 68f, 78f)
            staffWithLedger.forEach { (s, rows) ->
                ensureSpace(34f)
                canvas!!.drawText("${s.name} (${data.ownerName(s.ownerId)})", margin, y + 6f, headerCellPaint)
                y += 14f
                drawTableRow(
                    listOf("Date" to lc[0], "Pay Mode" to lc[1], "Particular" to lc[2], "Debit" to lc[3], "Credit" to lc[4], "Balance" to lc[5]),
                    headerCellPaint,
                    shade = true,
                    rowHeight = 13f
                )
                rows.forEachIndexed { i, r ->
                    ensureSpace(15f)
                    if (r.isAutoSalary) {
                        canvas!!.drawRect(margin, y - 9f, margin + contentWidth, y + 4f, autoSalaryBg)
                    } else if (i % 2 == 1) {
                        canvas!!.drawRect(margin, y - 9f, margin + contentWidth, y + 4f, rowStripe)
                    }
                    val drTxt = if (r.debit > 0.004) Formatters.money(r.debit) else "-"
                    val crTxt = if (r.credit > 0.004) Formatters.money(r.credit) else "-"
                    val balPaint = when {
                        r.balance > 0.004 -> greenBalPaint
                        r.balance < -0.004 -> redBalPaint
                        else -> bodyPaint
                    }
                    var x = margin + 4f
                    val cells = listOf(r.date to lc[0], r.payMode to lc[1], r.particular to lc[2], drTxt to lc[3], crTxt to lc[4])
                    cells.forEach { (text, width) ->
                        val maxChars = (width / 4.3f).toInt().coerceAtLeast(4)
                        canvas!!.drawText(trimText(text, maxChars), x, y, bodyPaint)
                        x += width
                    }
                    canvas!!.drawText(trimText(Formatters.money(r.balance), 18), x, y, balPaint)
                    y += 13f
                }
                val tDr = rows.sumOf { it.debit }
                val tCr = rows.sumOf { it.credit }
                val tBal = rows.last().balance
                val tBalPaint = when {
                    tBal > 0.004 -> greenBalPaint
                    tBal < -0.004 -> redBalPaint
                    else -> headerCellPaint
                }
                ensureSpace(16f)
                canvas!!.drawRect(margin, y - 9f, margin + contentWidth, y + 5f, cardBg)
                var tx = margin + 4f + lc[0] + lc[1]
                canvas!!.drawText("TOTAL", tx, y, headerCellPaint)
                tx += lc[2]
                canvas!!.drawText(trimText(Formatters.money(tDr), 15), tx, y, headerCellPaint)
                tx += lc[3]
                canvas!!.drawText(trimText(Formatters.money(tCr), 15), tx, y, headerCellPaint)
                tx += lc[4]
                canvas!!.drawText(trimText(Formatters.money(tBal), 18), tx, y, tBalPaint)
                y += 18f
            }
        }

        // Invoices
        if (data.invoices.isNotEmpty()) {
            drawSectionTitle("Invoices & Tax Summary (${data.invoices.size})")
            val ic = listOf(68f, 58f, 96f, 76f, 68f, 60f, 55f, 50f)
            drawTableRow(
                listOf("No" to ic[0], "Date" to ic[1], "Party" to ic[2], "PO / Proj" to ic[3], "Basic" to ic[4], "GST" to ic[5], "TDS/Ret" to ic[6], "Status" to ic[7]),
                headerCellPaint,
                shade = true
            )
            data.invoices.sortedByDescending { it.date }.forEachIndexed { i, inv ->
                val poProj = listOf(inv.poNo, inv.project).filter { it.isNotBlank() }.joinToString("/")
                drawTableRow(
                    listOf(
                        inv.no to ic[0],
                        inv.date to ic[1],
                        inv.party to ic[2],
                        poProj to ic[3],
                        Formatters.money(inv.subtotal) to ic[4],
                        Formatters.money(inv.gstAmount) to ic[5],
                        Formatters.money(inv.tdsAmount + inv.retentionAmount) to ic[6],
                        inv.gstStatus.uppercase() to ic[7]
                    ),
                    bodyPaint,
                    shade = i % 2 == 1
                )
            }
        }

        // Stock Inventory (Location-Wise: Main & Other Sites)
        if (pdfLocationSummaries.isNotEmpty()) {
            drawSectionTitle("Location-Wise Stock Summary (Main & Other Sites)")
            val stc = listOf(145f, 65f, 185f, 70f, 66f)
            drawTableRow(
                listOf("Location / Site" to stc[0], "Type" to stc[1], "Item" to stc[2], "Qty" to stc[3], "Unit" to stc[4]),
                headerCellPaint,
                shade = true
            )
            var rowIdx = 0
            pdfLocationSummaries.forEach { summary ->
                val tag = if (summary.isMainLocation) "MAIN" else "SITE"
                summary.items.forEach { li ->
                    drawTableRow(
                        listOf(
                            summary.location to stc[0],
                            tag to stc[1],
                            li.itemName to stc[2],
                            Formatters.qty(li.qty) to stc[3],
                            li.unit to stc[4]
                        ),
                        bodyPaint,
                        shade = rowIdx++ % 2 == 1
                    )
                }
            }
        }

        page?.let { current ->
            canvas?.drawText(
                "Page $pageNum  •  ${data.profile.companyName}  •  Generated $today",
                margin,
                pageHeight - 16f,
                mutedPaint
            )
            doc.finishPage(current)
        }

        val file = File(backupDirectory(context), "BusinessManager-Backup-$today.pdf")
        FileOutputStream(file).use { out ->
            doc.writeTo(out)
        }
        doc.close()
        return file
    }

    // --- Zero-permission Email Intents via FileProvider ---

    fun buildEmailBody(data: BusinessUiData, formatLabel: String): String {
        val today = Formatters.todayIso()
        val basicIncome = data.invoices.sumOf { it.subtotal }
        val totalExpensePaid = data.payments
            .filter { !it.type.equals("credit", ignoreCase = true) }
            .sumOf { it.amount }
        val netCash = basicIncome - totalExpensePaid
        return buildString {
            appendLine("Daily Business Backup ($formatLabel)")
            appendLine("Company: ${data.profile.companyName}")
            if (data.profile.gstNo.isNotBlank()) appendLine("GST No: ${data.profile.gstNo}")
            if (data.profile.panNo.isNotBlank()) appendLine("PAN No: ${data.profile.panNo}")
            appendLine("Date: $today")
            appendLine("---------------------------")
            appendLine("Staff: ${data.staff.size}")
            appendLine("Suppliers: ${data.suppliers.size}")
            appendLine("Payments: ${data.payments.size}")
            appendLine("Invoices: ${data.invoices.size} (Basic Income: ${Formatters.money(basicIncome)})")
            appendLine("Expense (Paid/Adv): -${Formatters.money(totalExpensePaid)}")
            appendLine("Net Balance (Basic - Expense): ${Formatters.money(netCash)}")
            appendLine("Stock Items: ${data.stockItems.size}")
            appendLine("---------------------------")
            append("Attached: $formatLabel backup file generated by ${data.profile.companyName}.")
        }
    }

    private fun uriForFile(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun emailSingleBackup(
        context: Context,
        file: File,
        mimeType: String,
        emailTo: String,
        subject: String,
        body: String
    ): Boolean {
        return try {
            val uri = uriForFile(context, file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                if (emailTo.isNotBlank()) {
                    putExtra(Intent.EXTRA_EMAIL, arrayOf(emailTo.trim()))
                }
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newUri(context.contentResolver, file.name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Send backup via Email").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (e: Exception) {
            Toast.makeText(context, "Email app khola jachhe na: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            false
        }
    }

    fun emailMultipleBackups(
        context: Context,
        files: List<Pair<File, String>>,
        emailTo: String,
        subject: String,
        body: String
    ): Boolean {
        if (files.isEmpty()) return false
        return try {
            val uris = ArrayList(files.map { uriForFile(context, it.first) })
            val clip = ClipData.newUri(context.contentResolver, files.first().first.name, uris.first())
            uris.drop(1).forEach { u -> clip.addItem(ClipData.Item(u)) }
            val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                if (emailTo.isNotBlank()) {
                    putExtra(Intent.EXTRA_EMAIL, arrayOf(emailTo.trim()))
                }
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                clipData = clip
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Send Excel & PDF backup via Email").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (e: Exception) {
            Toast.makeText(context, "Email app khola jachhe na: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            false
        }
    }
}
