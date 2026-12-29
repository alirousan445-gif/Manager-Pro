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
        return """
            <div class="p-header">
              <div><h1>${esc(company.companyName)}</h1><div>${esc(meta)}</div></div>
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
        ownerName: (String) -> String
    ) {
        var totalPay = 0.0
        var totalRec = 0.0
        var totalPaid = 0.0
        var totalEarned = 0.0
        val staffRows = staffList.joinToString("") { s ->
            val m = metricsMap[s.id] ?: StaffMetrics(0, s.rate, 0.0, 0.0, 0.0)
            totalPaid += m.paid; totalEarned += m.earned
            if (m.due > 0) totalPay += m.due else if (m.due < 0) totalRec += -m.due
            "<tr><td>${esc(s.name)}</td><td>${esc(ownerName(s.ownerId))}</td><td class='r'>${Formatters.money(m.paid)}</td><td class='r'>${Formatters.money(m.earned)}</td><td class='r'>${Formatters.money(m.due)}</td></tr>"
        }
        val supRows = suppliers.joinToString("") { sup ->
            val members = staffList.filter { it.ownerId == sup.id }
            val e = members.sumOf { metricsMap[it.id]?.earned ?: 0.0 }
            val p = members.sumOf { metricsMap[it.id]?.paid ?: 0.0 }
            "<tr><td>${esc(sup.name)}</td><td class='r'>${members.size}</td><td class='r'>${Formatters.money(e)}</td><td class='r'>${Formatters.money(p)}</td><td class='r'>${Formatters.money(e - p)}</td></tr>"
        }
        val html = headerHtml(company, "DASHBOARD SUMMARY REPORT") +
            "<div class='p-strip'><div class='p-box'><div class='lbl'>Total Staff</div><div class='val'>${staffList.size}</div></div>" +
            "<div class='p-box'><div class='lbl'>Total Payable</div><div class='val'>${Formatters.money(totalPay)}</div></div>" +
            "<div class='p-box'><div class='lbl'>Total Receivable</div><div class='val'>${Formatters.money(totalRec)}</div></div></div>" +
            "<h3>Staff Payable / Receivable</h3><table><thead><tr><th>Name</th><th>Group</th><th class='r'>Paid</th><th class='r'>Earned</th><th class='r'>Balance</th></tr></thead><tbody>$staffRows</tbody>" +
            "<tfoot><tr><th colspan='2' class='r'>Total</th><th class='r'>${Formatters.money(totalPaid)}</th><th class='r'>${Formatters.money(totalEarned)}</th><th class='r'>${Formatters.money(totalEarned - totalPaid)}</th></tr></tfoot></table>" +
            "<h3>Supplier Summary</h3><table><thead><tr><th>Supplier</th><th class='r'>Staff</th><th class='r'>Earned</th><th class='r'>Paid</th><th class='r'>Balance</th></tr></thead><tbody>$supRows</tbody></table>"
        printHtml(context, "Dashboard Report", html)
    }

    fun printLabourStatement(
        context: Context,
        company: CompanyProfile,
        staff: StaffMember,
        metrics: StaffMetrics,
        payments: List<PaymentRecord>,
        groupName: String
    ) {
        val payRows = payments.filter { it.staffId == staff.id }.joinToString("") { p ->
            "<tr><td>${esc(p.date)}</td><td>${esc(p.note.ifBlank { "-" })}</td><td class='r'>${Formatters.money(p.amount)}</td></tr>"
        }.ifEmpty { "<tr><td colspan='3'>No payments recorded yet.</td></tr>" }
        val html = headerHtml(company, "LABOUR PAYMENT STATEMENT") +
            "<div class='p-strip'><div class='p-box'><div class='lbl'>Total Paid</div><div class='val'>${Formatters.money(metrics.paid)}</div></div>" +
            "<div class='p-box'><div class='lbl'>Total Earned</div><div class='val'>${Formatters.money(metrics.earned)}</div></div>" +
            "<div class='p-box'><div class='lbl'>Balance</div><div class='val'>${Formatters.money(metrics.due)}</div></div></div>" +
            "<p><strong>Labour:</strong> ${esc(staff.name)} | <strong>Group:</strong> ${esc(groupName)} | <strong>Rate:</strong> ${Formatters.money(metrics.rate)} | <strong>Days:</strong> ${metrics.days}</p>" +
            "<h3>Payment History</h3><table><thead><tr><th>Date</th><th>Note</th><th class='r'>Amount</th></tr></thead><tbody>$payRows</tbody></table>"
        printHtml(context, "Statement-${staff.name}", html)
    }

    fun printInvoice(context: Context, company: CompanyProfile, inv: InvoiceRecord) {
        val rows = inv.items.mapIndexed { idx, it ->
            "<tr><td>${idx + 1}</td><td>${esc(it.desc)}</td><td class='r'>${Formatters.qty(it.qty)}</td><td>${esc(it.unit)}</td><td class='r'>${Formatters.money(it.rate)}</td><td class='r'>${Formatters.money(it.qty * it.rate)}</td></tr>"
        }.joinToString("")
        val status = if (inv.gstStatus == "filed") "GST Filed ${if (inv.gstFiledDate.isNotBlank()) "(${esc(inv.gstFiledDate)})" else ""}" else "GST Pending"
        val html = headerHtml(company, "TAX INVOICE") +
            "<div style='display:flex;justify-content:space-between;border:1px solid #94a3b8;padding:8px 12px;border-radius:6px;margin-bottom:10px;'>" +
            "<div><strong>Party:</strong> ${esc(inv.party)}<br/><strong>Project:</strong> ${esc(inv.project.ifBlank { "-" })}</div>" +
            "<div style='text-align:right;'><strong>No:</strong> ${esc(inv.no)}<br/><strong>Date:</strong> ${esc(inv.date)}<br/><strong>Status:</strong> $status</div></div>" +
            "<table><thead><tr><th>#</th><th>Description</th><th class='r'>Qty</th><th>Unit</th><th class='r'>Rate</th><th class='r'>Amount</th></tr></thead><tbody>$rows</tbody>" +
            "<tfoot><tr><th colspan='5' class='r'>Subtotal</th><th class='r'>${Formatters.money(inv.subtotal)}</th></tr>" +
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
        val sRows = stockItems.joinToString("") { it ->
            val disp = dispatches.filter { d -> d.itemId == it.id }.sumOf { d -> d.qty }
            "<tr><td>${esc(it.name)}</td><td>${esc(it.unit)}</td><td>${esc(it.mainLoc)}</td><td class='r'>${Formatters.qty(it.qty)}</td><td class='r'>${Formatters.qty(disp)}</td><td class='r'><strong>${Formatters.qty(it.qty - disp)}</strong></td></tr>"
        }
        val dRows = dispatches.joinToString("") { d ->
            "<tr><td>${esc(d.date)}</td><td>${esc(d.itemName)}</td><td>${esc(d.fromLoc)}</td><td>${esc(d.toLoc)}</td><td>${esc(d.project.ifBlank { "-" })}</td><td class='r'>${Formatters.qty(d.qty)}</td></tr>"
        }
        val html = headerHtml(company, "STOCK & DISPATCH REPORT") +
            "<h3>Main Location Live Balance</h3><table><thead><tr><th>Item</th><th>Unit</th><th>Location</th><th class='r'>Opening</th><th class='r'>Dispatched</th><th class='r'>Balance</th></tr></thead><tbody>$sRows</tbody></table>" +
            "<h3>Site Dispatch History</h3><table><thead><tr><th>Date</th><th>Item</th><th>From</th><th>To Site</th><th>Project</th><th class='r'>Qty</th></tr></thead><tbody>$dRows</tbody></table>"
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
        var gp = 0; var ga = 0; var gl = 0
        val rows = staffList.mapIndexed { idx, s ->
            var p = 0; var a = 0; var l = 0
            val cells = (1..dim).joinToString("") { d ->
                val ds = Formatters.dateIso(year, month, d)
                val st = attendance["${ds}_${s.id}"].orEmpty()
                when (st) { "P" -> p++; "A" -> a++; "L", "HD", "H", "C" -> l++ }
                val cls = when (st) { "P" -> "p-p"; "A" -> "p-a"; "L" -> "p-l"; else -> if (Formatters.dayOfWeek(year, month, d) == 0) "sun" else "" }
                "<td class='c $cls'>$st</td>"
            }
            gp += p; ga += a; gl += l
            "<tr><td>${idx + 1}</td><td>${esc(s.name)}</td>$cells<td class='c'><b>$p</b></td><td class='c'><b>$a</b></td><td class='c'>$l</td></tr>"
        }.joinToString("")
        val html = headerHtml(company, "MONTHLY ATTENDANCE — ${Formatters.monthShortName(month)} $year") +
            "<table><thead><tr><th rowspan='2'>#</th><th rowspan='2'>Name</th>$dayHdr<th rowspan='2'>P</th><th rowspan='2'>A</th><th rowspan='2'>L</th></tr><tr>$dowHdr</tr></thead><tbody>$rows</tbody>" +
            "<tfoot><tr><th colspan='2'>Total</th><th colspan='$dim'></th><th class='c'>$gp</th><th class='c'>$ga</th><th class='c'>$gl</th></tr></tfoot></table>"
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
        var totalP = 0; var totalA = 0; var totalL = 0
        val dows = listOf("S", "M", "T", "W", "T", "F", "S")
        val cards = (1..12).joinToString("") { m ->
            val dim = Formatters.daysInMonth(year, m)
            val firstDow = Formatters.dayOfWeek(year, m, 1)
            var mp = 0; var ma = 0; var ml = 0
            val grid = StringBuilder()
            dows.forEach { grid.append("<div><b>$it</b></div>") }
            repeat(firstDow) { grid.append("<div></div>") }
            for (d in 1..dim) {
                val st = attendance["${Formatters.dateIso(year, m, d)}_${staff.id}"].orEmpty()
                when (st) { "P" -> { mp++; totalP++ }; "A" -> { ma++; totalA++ }; "L" -> { ml++; totalL++ } }
                val cls = when (st) { "P" -> "p-p"; "A" -> "p-a"; "L" -> "p-l"; else -> "" }
                grid.append("<div class='$cls' style='padding:1px;border:0.5px solid #e2e8f0;'>$d</div>")
            }
            "<div class='yr-card'><div class='yr-head'><span>${Formatters.monthShortName(m)} $year</span><span>P:$mp A:$ma L:$ml</span></div><div class='yr-cal'>$grid</div></div>"
        }
        val html = headerHtml(company, "YEARLY ATTENDANCE — ${staff.name} ($year)") +
            "<div class='p-strip'><div class='p-box'><div class='lbl'>Present</div><div class='val'>$totalP</div></div>" +
            "<div class='p-box'><div class='lbl'>Absent</div><div class='val'>$totalA</div></div>" +
            "<div class='p-box'><div class='lbl'>Leave</div><div class='val'>$totalL</div></div></div>" +
            "<div class='yr-grid'>$cards</div>"
        printHtml(context, "Yearly-Attendance-${staff.name}-$year", html, landscape = landscape)
    }
}
