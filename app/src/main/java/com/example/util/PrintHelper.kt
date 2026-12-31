package com.example.util

import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.data.CompanyProfile
import com.example.data.InvoiceRecord
import com.example.data.PaymentRecord
import com.example.data.StaffLedgerRow
import com.example.data.StaffMember
import com.example.data.StaffMetrics
import com.example.data.StockDispatch
import com.example.data.StockItem
import com.example.data.Supplier

object PrintHelper {

    private fun esc(s: String?): String = (s ?: "")
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun baseCss(landscape: Boolean = false): String = """
        <style>
          @page { size: A4 ${if (landscape) "landscape" else "portrait"}; margin: 8mm; }
          body { font-family: system-ui, -apple-system, Arial, sans-serif; color: #0f172a; font-size: 11px; margin: 0; }
          .p-header { display: flex; justify-content: space-between; align-items: center; border-bottom: 2px solid #1e1b4b; padding-bottom: 8px; margin-bottom: 10px; }
          .p-header h1 { margin: 0; font-size: 18px; color: #1e1b4b; }
          .p-strip { display: flex; gap: 8px; margin-bottom: 10px; }
          .p-box { flex: 1; border: 1.2px solid #334155; border-radius: 6px; padding: 6px 8px; text-align: center; background: #f8fafc; }
          .p-box .lbl { font-size: 9.5px; text-transform: uppercase; font-weight: 700; color: #475569; }
          .p-box .val { font-size: 13.5px; font-weight: 800; margin-top: 2px; }
          table { width: 100%; border-collapse: collapse; margin-bottom: 10px; font-size: 10.5px; }
          th, td { border: 1px solid #94a3b8; padding: 4px 6px; text-align: left; }
          th { background: #e2e8f0; font-weight: 700; }
          .r { text-align: right; }
          .c { text-align: center; }
          .sun { background: #fffbeb; color: #92400e; }
          .p-p { background: #d1fae5; color: #065f46; font-weight: 700; }
          .p-a { background: #ffe4e6; color: #9f1239; font-weight: 700; }
          .p-l { background: #fef3c7; color: #92400e; font-weight: 700; }
          .auto-sal { background: #eef2ff; font-weight: 600; }
          .bal-pos { color: #065f46; font-weight: 700; }
          .bal-neg { color: #be123c; font-weight: 700; }
          .yr-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 6px; }
          .yr-card { border: 1px solid #cbd5e1; border-radius: 6px; padding: 4px; break-inside: avoid; }
          .yr-head { font-weight: 700; font-size: 10px; margin-bottom: 3px; display: flex; justify-content: space-between; }
          .yr-cal { display: grid; grid-template-columns: repeat(7, 1fr); gap: 1px; font-size: 8px; text-align: center; }
        </style>
    """.trimIndent()

    private fun headerHtml(company: CompanyProfile, title: String): String {
        val meta = listOfNotNull(
            company.address.takeIf { it.isNotBlank() },
            company.phone.takeIf { it.isNotBlank() }?.let { "Ph: $it" }
        ).joinToString(" | ")
        val taxMeta = listOfNotNull(
            company.gstNo.takeIf { it.isNotBlank() }?.let { "GSTIN: $it" },
            company.panNo.takeIf { it.isNotBlank() }?.let { "PAN: $it" }
        ).joinToString(" | ")
        val descHtml = company.description.takeIf { it.isNotBlank() }?.let { "<div style='font-size:10px;color:#475569;margin-top:2px;'>${esc(it)}</div>" }.orEmpty()
        return """
            <div class="p-header">
              <div>
                <h1>${esc(company.companyName)}</h1>
                ${if (meta.isNotBlank()) "<div>${esc(meta)}</div>" else ""}
                ${if (taxMeta.isNotBlank()) "<div style='font-weight:700;color:#1e293b;margin-top:2px;'>${esc(taxMeta)}</div>" else ""}
                $descHtml
              </div>
              <div style="text-align:right;"><strong>${esc(title)}</strong><div>Date: ${Formatters.todayIso()}</div></div>
            </div>
        """.trimIndent()
    }

    fun printHtml(context: Context, jobName: String, htmlBody: String, landscape: Boolean = false) {
        val webView = WebView(context)
        webView.settings.javaScriptEnabled = false
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false
            override fun onPageFinished(view: WebView?, url: String?) {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
                val adapter = webView.createPrintDocumentAdapter(jobName)
                val attrs = PrintAttributes.Builder()
                    .setMediaSize(if (landscape) PrintAttributes.MediaSize.ISO_A4.asLandscape() else PrintAttributes.MediaSize.ISO_A4)
                    .build()
                printManager.print(jobName, adapter, attrs)
            }
        }
        val doc = "<!DOCTYPE html><html><head><meta charset='UTF-8'/>${baseCss(landscape)}</head><body>$htmlBody</body></html>"
        webView.loadDataWithBaseURL(null, doc, "text/html", "UTF-8", null)
    }

    fun printDashboard(
        context: Context,
        company: CompanyProfile,
        staffList: List<StaffMember>,
        suppliers: List<Supplier>,
        metricsMap: Map<String, StaffMetrics>,
        ownerName: (String) -> String,
        basicIncome: Double = 0.0,
        totalExpense: Double = 0.0
    ) {
        var totalPay = 0.0
        var totalRec = 0.0
        var totalPaid = 0.0
        var totalEarned = 0.0
        val staffRows = staffList.joinToString("") { s ->
            val m = metricsMap[s.id] ?: StaffMetrics(0.0, rate = s.rate, earned = 0.0, credit = 0.0, paid = 0.0, due = 0.0)
            totalPaid += m.paid; totalEarned += m.earned + m.credit
            if (m.due > 0) totalPay += m.due else if (m.due < 0) totalRec += -m.due
            "<tr><td>${esc(s.name)}</td><td>${esc(ownerName(s.ownerId))}</td><td class='r'>${Formatters.money(m.paid)}</td><td class='r'>${Formatters.money(m.earned + m.credit)}</td><td class='r'>${Formatters.money(m.due)}</td></tr>"
        }
        val supRows = suppliers.joinToString("") { sup ->
            val members = staffList.filter { it.ownerId == sup.id }
            val e = members.sumOf { (metricsMap[it.id]?.earned ?: 0.0) + (metricsMap[it.id]?.credit ?: 0.0) }
            val p = members.sumOf { metricsMap[it.id]?.paid ?: 0.0 }
            "<tr><td>${esc(sup.name)}</td><td class='r'>${members.size}</td><td class='r'>${Formatters.money(e)}</td><td class='r'>${Formatters.money(p)}</td><td class='r'>${Formatters.money(e - p)}</td></tr>"
        }
        val netCash = basicIncome - totalExpense
        val html = headerHtml(company, "DASHBOARD SUMMARY REPORT") +
            "<div class='p-strip'><div class='p-box'><div class='lbl'>Basic Income</div><div class='val'>${Formatters.money(basicIncome)}</div></div>" +
            "<div class='p-box'><div class='lbl'>Expenses (Paid/Adv)</div><div class='val'>-${Formatters.money(totalExpense)}</div></div>" +
            "<div class='p-box'><div class='lbl'>Net Balance</div><div class='val'>${Formatters.money(netCash)}</div></div></div>" +
            "<div class='p-strip'><div class='p-box'><div class='lbl'>Total Staff</div><div class='val'>${staffList.size}</div></div>" +
            "<div class='p-box'><div class='lbl'>Total Payable</div><div class='val'>${Formatters.money(totalPay)}</div></div>" +
            "<div class='p-box'><div class='lbl'>Total Receivable</div><div class='val'>${Formatters.money(totalRec)}</div></div></div>" +
            "<h3>Staff Payable / Receivable</h3><table><thead><tr><th>Name</th><th>Group</th><th class='r'>Debit (Paid)</th><th class='r'>Credit (Earned+Extra)</th><th class='r'>Balance</th></tr></thead><tbody>$staffRows</tbody>" +
            "<tfoot><tr><th colspan='2' class='r'>Total</th><th class='r'>${Formatters.money(totalPaid)}</th><th class='r'>${Formatters.money(totalEarned)}</th><th class='r'>${Formatters.money(totalEarned - totalPaid)}</th></tr></tfoot></table>" +
            "<h3>Supplier Summary</h3><table><thead><tr><th>Supplier</th><th class='r'>Staff</th><th class='r'>Credit</th><th class='r'>Debit</th><th class='r'>Balance</th></tr></thead><tbody>$supRows</tbody></table>"
        printHtml(context, "Dashboard Report", html)
    }

    fun printLabourStatement(
        context: Context,
        company: CompanyProfile,
        staff: StaffMember,
        metrics: StaffMetrics,
        payments: List<PaymentRecord>,
        groupName: String,
        ledgerRows: List<StaffLedgerRow> = emptyList()
    ) {
        val effectiveRows = if (ledgerRows.isNotEmpty()) {
            ledgerRows
        } else {
            var running = 0.0
            payments
                .filter { it.staffId == staff.id }
                .sortedBy { it.date }
                .map { p ->
                    val isCr = p.type.equals("credit", ignoreCase = true)
                    val dr = if (isCr) 0.0 else p.amount
                    val cr = if (isCr) p.amount else 0.0
                    running += (cr - dr)
                    val mgr = p.managerName.trim().takeIf { it.isNotBlank() }?.let { " (By $it)" }.orEmpty()
                    StaffLedgerRow(
                        date = p.date,
                        payMode = p.payMode.ifBlank { "Cash" },
                        particular = p.note.trim().ifBlank { if (isCr) "Credit / Bonus" else "Payment / Advance" } + mgr,
                        debit = dr,
                        credit = cr,
                        balance = running,
                        isAutoSalary = false,
                        paymentRecord = p
                    )
                }
        }
        val rowsHtml = effectiveRows.joinToString("") { r ->
            val rowCls = if (r.isAutoSalary) " class='auto-sal'" else ""
            val balCls = when {
                r.balance > 0.004 -> "bal-pos"
                r.balance < -0.004 -> "bal-neg"
                else -> ""
            }
            val debitStr = if (r.debit > 0.004) Formatters.money(r.debit) else "-"
            val creditStr = if (r.credit > 0.004) Formatters.money(r.credit) else "-"
            "<tr$rowCls><td>${esc(r.date)}</td><td>${esc(r.payMode)}</td><td>${esc(r.particular)}</td><td class='r'>$debitStr</td><td class='r'>$creditStr</td><td class='r $balCls'>${Formatters.money(r.balance)}</td></tr>"
        }.ifEmpty { "<tr><td colspan='6' class='c'>No attendance or debit/credit entries recorded yet.</td></tr>" }
        val totalDebit = effectiveRows.sumOf { it.debit }
        val totalCredit = effectiveRows.sumOf { it.credit }
        val closingBal = if (effectiveRows.isNotEmpty()) effectiveRows.last().balance else metrics.due
        val balBoxColor = when {
            closingBal > 0.004 -> "color:#065f46;"
            closingBal < -0.004 -> "color:#be123c;"
            else -> ""
        }
        val balLabel = when {
            closingBal > 0.004 -> "Balance (Due)"
            closingBal < -0.004 -> "Balance (Over)"
            else -> "Balance"
        }
        val html = headerHtml(company, "STAFF SALARY & LEDGER STATEMENT") +
            "<div class='p-strip'><div class='p-box'><div class='lbl'>Payable Days</div><div class='val'>${Formatters.qty(metrics.days)}</div></div>" +
            "<div class='p-box'><div class='lbl'>Total Credit</div><div class='val'>${Formatters.money(totalCredit)}</div></div>" +
            "<div class='p-box'><div class='lbl'>Total Debit</div><div class='val'>${Formatters.money(totalDebit)}</div></div>" +
            "<div class='p-box'><div class='lbl'>$balLabel</div><div class='val' style='$balBoxColor'>${Formatters.money(closingBal)}</div></div></div>" +
            "<p><strong>Staff:</strong> ${esc(staff.name)} | <strong>Group:</strong> ${esc(groupName)} | <strong>Role:</strong> ${esc(staff.role.ifBlank { "-" })} | <strong>Phone:</strong> ${esc(staff.phone.ifBlank { "-" })}<br/>" +
            "<strong>Rate:</strong> ${Formatters.money(metrics.rate)}/day | <strong>Salary Earned:</strong> ${Formatters.money(metrics.earned)} | <strong>Extra Credit:</strong> ${Formatters.money(metrics.credit)} | <strong>P:</strong> ${metrics.presentDays} | <strong>HD:</strong> ${metrics.halfDays} | <strong>A:</strong> ${metrics.absentDays} | <strong>L:</strong> ${metrics.leaveDays}</p>" +
            "<h3>Ledger Statement (Auto Monthly Salary + Debit/Credit)</h3>" +
            "<p style='font-size:9px;color:#475569;margin-top:-6px;'>Green = Remaining Payable (Less Paid) &nbsp;|&nbsp; Red (-) = Overpaid / Advance</p>" +
            "<table><thead><tr><th>Date</th><th>Pay Mode</th><th>Particular</th><th class='r'>Debit</th><th class='r'>Credit</th><th class='r'>Balance</th></tr></thead><tbody>$rowsHtml</tbody>" +
            "<tfoot><tr><th colspan='3' class='r'>Total</th><th class='r'>${Formatters.money(totalDebit)}</th><th class='r'>${Formatters.money(totalCredit)}</th><th class='r' style='$balBoxColor'>${Formatters.money(closingBal)}</th></tr></tfoot></table>"
        printHtml(context, "Statement-${staff.name}", html)
    }

    fun printInvoice(context: Context, company: CompanyProfile, inv: InvoiceRecord) {
        val rows = inv.items.mapIndexed { idx, it ->
            "<tr><td>${idx + 1}</td><td>${esc(it.desc)}</td><td class='r'>${Formatters.qty(it.qty)}</td><td>${esc(it.unit)}</td><td class='r'>${Formatters.money(it.rate)}</td><td class='r'>${Formatters.money(it.qty * it.rate)}</td></tr>"
        }.joinToString("")
        val status = if (inv.gstStatus == "filed") "GST Filed ${if (inv.gstFiledDate.isNotBlank()) "(${esc(inv.gstFiledDate)})" else ""}" else "GST Pending"
        val descBlock = inv.description.takeIf { it.isNotBlank() }?.let { "<p style='margin:6px 0 10px 0;padding:6px 10px;background:#f8fafc;border:1px solid #cbd5e1;border-radius:6px;'><strong>Description:</strong> ${esc(it)}</p>" }.orEmpty()
        val partyAddrHtml = inv.partyAddress.takeIf { it.isNotBlank() }?.let { "<br/><strong>Party Address:</strong> ${esc(it)}" }.orEmpty()
        val html = headerHtml(company, "TAX INVOICE") +
            "<div style='display:flex;justify-content:space-between;border:1px solid #94a3b8;padding:8px 12px;border-radius:6px;margin-bottom:10px;'>" +
            "<div><strong>Party Name:</strong> ${esc(inv.party)}$partyAddrHtml<br/><strong>Project:</strong> ${esc(inv.project.ifBlank { "-" })}<br/><strong>PO No:</strong> ${esc(inv.poNo.ifBlank { "-" })}</div>" +
            "<div style='text-align:right;'><strong>Invoice No:</strong> ${esc(inv.no)}<br/><strong>Date:</strong> ${esc(inv.date)}<br/><strong>Status:</strong> $status</div></div>" +
            descBlock +
            "<table><thead><tr><th>#</th><th>Description</th><th class='r'>Qty</th><th>Unit</th><th class='r'>Rate</th><th class='r'>Amount</th></tr></thead><tbody>$rows</tbody>" +
            "<tfoot><tr><th colspan='5' class='r'>Basic Amount (Income)</th><th class='r'>${Formatters.money(inv.subtotal)}</th></tr>" +
            "<tr><th colspan='5' class='r'>GST (${Formatters.qty(inv.gstPct)}%)</th><th class='r'>${Formatters.money(inv.gstAmount)}</th></tr>" +
            "<tr><th colspan='5' class='r'>TDS (${Formatters.qty(inv.tdsPct)}%)</th><th class='r'>-${Formatters.money(inv.tdsAmount)}</th></tr>" +
            "<tr><th colspan='5' class='r'>Retention (${Formatters.qty(inv.retPct)}%)</th><th class='r'>-${Formatters.money(inv.retentionAmount)}</th></tr>" +
            "<tr><th colspan='5' class='r'>Net Payable</th><th class='r'>${Formatters.money(inv.netTotal)}</th></tr></tfoot></table>"
        printHtml(context, "Invoice-${inv.no}", html)
    }

    fun printStockReport(
        context: Context,
        company: CompanyProfile,
        stockItems: List<StockItem>,
        dispatches: List<StockDispatch>
    ) {
        val locNames = linkedMapOf<String, String>()
        val locMap = linkedMapOf<String, MutableList<Triple<String, String, Double>>>()
        val mainKeys = stockItems.map { it.mainLoc.trim().ifBlank { "Main Store" }.lowercase() }.toSet()

        val sRows = stockItems.joinToString("") { item ->
            val names = linkedMapOf<String, String>()
            val qMap = linkedMapOf<String, Double>()
            val mainLabel = item.mainLoc.trim().ifBlank { "Main Store" }
            val mainKey = mainLabel.lowercase()
            names[mainKey] = mainLabel
            qMap[mainKey] = item.qty
            dispatches.filter { d -> d.itemId == item.id }.forEach { d ->
                val fLbl = d.fromLoc.trim().ifBlank { mainLabel }
                val fKey = fLbl.lowercase()
                names.putIfAbsent(fKey, fLbl)
                qMap[fKey] = (qMap[fKey] ?: 0.0) - d.qty
                val tLbl = d.toLoc.trim()
                if (tLbl.isNotBlank()) {
                    val tKey = tLbl.lowercase()
                    names.putIfAbsent(tKey, tLbl)
                    qMap[tKey] = (qMap[tKey] ?: 0.0) + d.qty
                }
            }
            qMap.forEach { (k, q) ->
                val label = names[k] ?: k
                locNames.putIfAbsent(k, label)
                if (kotlin.math.abs(q) > 0.0001 || k == mainKey) {
                    locMap.getOrPut(k) { mutableListOf() }.add(Triple(item.name, item.unit, q))
                }
            }
            val mainBal = qMap[mainKey] ?: 0.0
            val otherBreak = qMap.entries
                .filter { it.key != mainKey && kotlin.math.abs(it.value) > 0.0001 }
                .joinToString(", ") { "${esc(names[it.key] ?: it.key)}: ${Formatters.qty(it.value)}" }
                .ifBlank { "-" }
            "<tr><td>${esc(item.name)}</td><td>${esc(item.unit)}</td><td>${esc(mainLabel)}</td><td class='r'>${Formatters.qty(item.qty)}</td><td class='r'><strong>${Formatters.qty(mainBal)}</strong></td><td>$otherBreak</td></tr>"
        }
        val lRows = locMap.entries
            .sortedWith(compareByDescending<Map.Entry<String, MutableList<Triple<String, String, Double>>>> { it.key in mainKeys }.thenBy { it.key })
            .joinToString("") { (k, items) ->
                val badge = if (k in mainKeys) "MAIN" else "OTHER SITE"
                val detail = items.joinToString("<br/>") { (n, u, q) -> "${esc(n)}: <strong>${Formatters.qty(q)} ${esc(u)}</strong>" }
                "<tr><td><strong>${esc(locNames[k] ?: k)}</strong></td><td class='c'>$badge</td><td>$detail</td></tr>"
            }
        val dRows = dispatches.joinToString("") { d ->
            "<tr><td>${esc(d.date)}</td><td>${esc(d.itemName)}</td><td>${esc(d.fromLoc)}</td><td>${esc(d.toLoc)}</td><td>${esc(d.project.ifBlank { "-" })}</td><td class='r'>${Formatters.qty(d.qty)}</td></tr>"
        }
        val html = headerHtml(company, "STOCK & LOCATION-WISE REPORT") +
            "<h3>Item-Wise Balance (Main Store vs Other Sites)</h3><table><thead><tr><th>Item</th><th>Unit</th><th>Main Loc</th><th class='r'>Opening</th><th class='r'>In Main</th><th>At Other Sites</th></tr></thead><tbody>$sRows</tbody></table>" +
            "<h3>Location-Wise Stock Summary</h3><table><thead><tr><th>Location / Site</th><th class='c'>Type</th><th>Items Available</th></tr></thead><tbody>$lRows</tbody></table>" +
            "<h3>Transfer / Dispatch History</h3><table><thead><tr><th>Date</th><th>Item</th><th>From</th><th>To Site</th><th>Project</th><th class='r'>Qty</th></tr></thead><tbody>$dRows</tbody></table>"
        printHtml(context, "Stock Report", html)
    }

    fun printMonthlyAttendance(
        context: Context,
        company: CompanyProfile,
        year: Int,
        month: Int,
        staffList: List<StaffMember>,
        attendance: Map<String, String>
    ) {
        val dim = Formatters.daysInMonth(year, month)
        val dayHdr = (1..dim).joinToString("") { d ->
            val isSun = Formatters.dayOfWeek(year, month, d) == 0
            "<th class='c ${if (isSun) "sun" else ""}'>$d</th>"
        }
        val dowHdr = (1..dim).joinToString("") { d ->
            val dow = Formatters.dayOfWeek(year, month, d)
            "<th class='c ${if (dow == 0) "sun" else ""}' style='font-size:7px;'>${Formatters.dayShortName(dow).take(2)}</th>"
        }
        var gp = 0; var ghd = 0; var ga = 0; var gl = 0
        val rows = staffList.mapIndexed { idx, s ->
            var p = 0; var hd = 0; var a = 0; var l = 0
            val cells = (1..dim).joinToString("") { d ->
                val ds = Formatters.dateIso(year, month, d)
                val st = attendance["${ds}_${s.id}"].orEmpty()
                when (st) { "P" -> p++; "HD" -> hd++; "A" -> a++; "L", "H", "C" -> l++ }
                val cls = when (st) { "P" -> "p-p"; "HD" -> "p-l"; "A" -> "p-a"; "L" -> "p-l"; else -> if (Formatters.dayOfWeek(year, month, d) == 0) "sun" else "" }
                "<td class='c $cls'>$st</td>"
            }
            gp += p; ghd += hd; ga += a; gl += l
            "<tr><td>${idx + 1}</td><td>${esc(s.name)}</td>$cells<td class='c'><b>$p</b></td><td class='c'>$hd</td><td class='c'><b>$a</b></td><td class='c'>$l</td></tr>"
        }.joinToString("")
        val html = headerHtml(company, "MONTHLY ATTENDANCE — ${Formatters.monthShortName(month)} $year") +
            "<table><thead><tr><th rowspan='2'>#</th><th rowspan='2'>Name</th>$dayHdr<th rowspan='2'>P</th><th rowspan='2'>HD</th><th rowspan='2'>A</th><th rowspan='2'>L</th></tr><tr>$dowHdr</tr></thead><tbody>$rows</tbody>" +
            "<tfoot><tr><th colspan='2'>Total</th><th colspan='$dim'></th><th class='c'>$gp</th><th class='c'>$ghd</th><th class='c'>$ga</th><th class='c'>$gl</th></tr></tfoot></table>"
        printHtml(context, "Attendance-${Formatters.monthShortName(month)}-$year", html, landscape = true)
    }

    fun printYearlyAttendance(
        context: Context,
        company: CompanyProfile,
        year: Int,
        staff: StaffMember,
        attendance: Map<String, String>,
        landscape: Boolean
    ) {
        var totalP = 0; var totalHd = 0; var totalA = 0; var totalL = 0
        val dows = listOf("S", "M", "T", "W", "T", "F", "S")
        val cards = (1..12).joinToString("") { m ->
            val dim = Formatters.daysInMonth(year, m)
            val firstDow = Formatters.dayOfWeek(year, m, 1)
            var mp = 0; var mhd = 0; var ma = 0; var ml = 0
            val grid = StringBuilder()
            dows.forEach { grid.append("<div><b>$it</b></div>") }
            repeat(firstDow) { grid.append("<div></div>") }
            for (d in 1..dim) {
                val st = attendance["${Formatters.dateIso(year, m, d)}_${staff.id}"].orEmpty()
                when (st) {
                    "P" -> { mp++; totalP++ }
                    "HD" -> { mhd++; totalHd++ }
                    "A" -> { ma++; totalA++ }
                    "L" -> { ml++; totalL++ }
                }
                val cls = when (st) { "P" -> "p-p"; "HD" -> "p-l"; "A" -> "p-a"; "L" -> "p-l"; else -> "" }
                grid.append("<div class='$cls' style='padding:1px;border:0.5px solid #e2e8f0;'>$d</div>")
            }
            "<div class='yr-card'><div class='yr-head'><span>${Formatters.monthShortName(m)} $year</span><span>P:$mp HD:$mhd A:$ma L:$ml</span></div><div class='yr-cal'>$grid</div></div>"
        }
        val html = headerHtml(company, "YEARLY ATTENDANCE — ${staff.name} ($year)") +
            "<div class='p-strip'><div class='p-box'><div class='lbl'>Present</div><div class='val'>$totalP</div></div>" +
            "<div class='p-box'><div class='lbl'>Half-Day</div><div class='val'>$totalHd</div></div>" +
            "<div class='p-box'><div class='lbl'>Absent</div><div class='val'>$totalA</div></div>" +
            "<div class='p-box'><div class='lbl'>Leave</div><div class='val'>$totalL</div></div></div>" +
            "<div class='yr-grid'>$cards</div>"
        printHtml(context, "Yearly-Attendance-${staff.name}-$year", html, landscape = landscape)
    }
}
