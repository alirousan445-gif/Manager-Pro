package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.StaffMember
import com.example.data.Supplier
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.GradientKpiCard
import com.example.ui.components.OwnerBadge
import com.example.ui.components.RoseOrEmeraldPill
import com.example.ui.components.SearchInputBar
import com.example.ui.components.SectionCard
import com.example.ui.components.StaffAvatarChip
import com.example.ui.components.StaffDirectoryDialog
import com.example.ui.components.StaffProfileDialog
import com.example.ui.components.SummaryMetricBox
import com.example.ui.components.SupplierDirectoryDialog
import com.example.ui.components.SupplierProfileDialog
import com.example.ui.theme.AmberBright
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.IndigoLight
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoRich
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.PinkAccent
import com.example.ui.theme.RoseError
import com.example.ui.theme.RoseOnContainer
import com.example.ui.theme.RoseOrange
import com.example.ui.theme.SlateMid
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TealBright
import com.example.ui.theme.VioletAccent
import com.example.util.BackupExportHelper
import com.example.util.Formatters
import com.example.util.PrintHelper
import com.example.viewmodel.BusinessUiData

@Composable
fun DashboardScreen(
    data: BusinessUiData,
    modifier: Modifier = Modifier,
    backupStatusVersion: Int = 0,
    onOpenBackupSettings: (() -> Unit)? = null,
    onPayStaff: ((StaffMember) -> Unit)? = null
) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var showStaffDirectory by remember { mutableStateOf(false) }
    var showSupplierDirectory by remember { mutableStateOf(false) }
    var selectedStaff by remember { mutableStateOf<StaffMember?>(null) }
    var selectedSupplier by remember { mutableStateOf<Supplier?>(null) }
    var backupBannerDismissed by remember { mutableStateOf(false) }
    val today = remember { Formatters.todayIso() }
    val isDailyBackupPending = remember(context, backupStatusVersion, today) {
        BackupExportHelper.isDailyBackupPending(context)
    }
    val metricsMap = remember(data.staff, data.suppliers, data.payments, data.attendance) { data.staffMetricsMap() }
    val projSummaries = remember(data.invoices) { data.projectTaxSummaries() }
    val supSummaries = remember(data.suppliers, data.staff, metricsMap) { data.supplierSummaries(metricsMap) }

    val ownStaffCount = data.staff.count { !data.isSupplierStaff(it.ownerId) }
    val supStaffCount = data.staff.size - ownStaffCount
    var totalPayable = 0.0
    var totalReceivable = 0.0
    var ownBalance = 0.0
    var supBalance = 0.0
    data.staff.forEach { s ->
        val m = metricsMap[s.id] ?: return@forEach
        if (data.isSupplierStaff(s.ownerId)) supBalance += m.due else ownBalance += m.due
        if (m.due > 0) totalPayable += m.due else if (m.due < 0) totalReceivable += -m.due
    }
    val todayPresent = data.staff.count { data.attendance["${today}_${it.id}"] == "P" }
    val todayHalfDay = data.staff.count { data.attendance["${today}_${it.id}"] == "HD" }
    val todayAbsent = data.staff.count { data.attendance["${today}_${it.id}"] == "A" }
    val totalIncomeBasic = data.invoices.sumOf { it.subtotal }
    val totalExpensePaid = data.payments
        .filter { !it.type.equals("credit", ignoreCase = true) }
        .sumOf { it.amount }
    val netCashAfterExpense = totalIncomeBasic - totalExpensePaid
    val totalGst = data.invoices.sumOf { it.gstAmount }
    val totalTds = data.invoices.sumOf { it.tdsAmount }
    val totalRet = data.invoices.sumOf { it.retentionAmount }
    val filedCount = data.invoices.count { it.gstStatus == "filed" }
    val pendingCount = data.invoices.size - filedCount

    val q = search.trim().lowercase()
    val payableStaff = data.staff.mapNotNull { s ->
        val m = metricsMap[s.id] ?: return@mapNotNull null
        if (m.due > 0.004 && (q.isEmpty() || "${s.name} ${data.ownerName(s.ownerId)}".lowercase().contains(q))) s to m else null
    }.sortedByDescending { it.second.due }
    val receivableStaff = data.staff.mapNotNull { s ->
        val m = metricsMap[s.id] ?: return@mapNotNull null
        if (m.due < -0.004 && (q.isEmpty() || "${s.name} ${data.ownerName(s.ownerId)}".lowercase().contains(q))) s to m else null
    }.sortedBy { it.second.due }
    val filteredProj = projSummaries.filter { q.isEmpty() || it.project.lowercase().contains(q) }
    val filteredSup = supSummaries.filter { q.isEmpty() || it.supplier.name.lowercase().contains(q) }

    selectedStaff?.let { st ->
        val m = metricsMap[st.id] ?: com.example.data.StaffMetrics(0.0, rate = st.rate, earned = 0.0, paid = 0.0, due = 0.0)
        StaffProfileDialog(
            staff = st,
            data = data,
            metrics = m,
            onDismiss = { selectedStaff = null },
            onPayClick = onPayStaff
        )
    }
    selectedSupplier?.let { sup ->
        SupplierProfileDialog(
            supplier = sup,
            data = data,
            metricsMap = metricsMap,
            onDismiss = { selectedSupplier = null },
            onStaffClick = { member ->
                selectedSupplier = null
                selectedStaff = member
            }
        )
    }
    if (showStaffDirectory) {
        StaffDirectoryDialog(
            data = data,
            metricsMap = metricsMap,
            onDismiss = { showStaffDirectory = false },
            onStaffClick = { st ->
                showStaffDirectory = false
                selectedStaff = st
            }
        )
    }
    if (showSupplierDirectory) {
        SupplierDirectoryDialog(
            data = data,
            metricsMap = metricsMap,
            onDismiss = { showSupplierDirectory = false },
            onSupplierClick = { sup ->
                showSupplierDirectory = false
                selectedSupplier = sup
            }
        )
    }

    val kpis = listOf(
        KpiSpec("Total Staff", data.staff.size.toString(), "Tap for list • Own: $ownStaffCount | Sup: $supStaffCount", Icons.Default.Groups, listOf(IndigoPrimary, CyanAccent)) { showStaffDirectory = true },
        KpiSpec("Total Suppliers", data.suppliers.size.toString(), "Tap for details", Icons.Default.LocalShipping, listOf(IndigoRich, IndigoLight)) { showSupplierDirectory = true },
        KpiSpec("Income (Basic)", Formatters.money(totalIncomeBasic), "Net after exp: ${Formatters.money(netCashAfterExpense)}", Icons.Default.TrendingDown, listOf(EmeraldSuccess, EmeraldBright)),
        KpiSpec("Total Payable", Formatters.money(totalPayable), "I have to pay", Icons.Default.TrendingUp, listOf(RoseError, RoseOrange)),
        KpiSpec("Total Receivable", Formatters.money(totalReceivable), "Advance given", Icons.Default.AccountBalanceWallet, listOf(TealAccent, TealBright)),
        KpiSpec("Today Attend", "P:$todayPresent", "HD:$todayHalfDay | A:$todayAbsent • $today", Icons.Default.CalendarToday, listOf(AmberWarning, AmberBright)),
        KpiSpec("Total GST", Formatters.money(totalGst), "Filed: $filedCount | Pending: $pendingCount", Icons.Default.ReceiptLong, listOf(VioletAccent, PinkAccent)),
        KpiSpec("Total TDS", Formatters.money(totalTds), "Tax deducted", Icons.Default.AccountBalanceWallet, listOf(SlateMid, SlateMuted)),
        KpiSpec("Total Retention", Formatters.money(totalRet), "Held amount", Icons.Default.Savings, listOf(IndigoDeep, IndigoPrimary))
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Daily Excel / PDF Email Backup reminder banner
        if (isDailyBackupPending && !backupBannerDismissed && onOpenBackupSettings != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AmberContainer,
                    border = androidx.compose.foundation.BorderStroke(1.dp, AmberWarning.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().testTag("daily_backup_banner")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Default.MarkEmailUnread,
                            contentDescription = "Daily backup reminder",
                            tint = AmberWarning,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Daily Backup Pending",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = AmberOnContainer
                            )
                            Text(
                                "Send today's Excel / PDF report to your email.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AmberOnContainer.copy(alpha = 0.85f)
                            )
                        }
                        Button(
                            onClick = onOpenBackupSettings,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AmberWarning),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("banner_send_backup_button")
                        ) {
                            Text("Backup", style = MaterialTheme.typography.labelLarge)
                        }
                        IconButton(
                            onClick = { backupBannerDismissed = true },
                            modifier = Modifier.testTag("banner_dismiss_backup_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Dismiss reminder", tint = AmberOnContainer)
                        }
                    }
                }
            }
        }

        // Header toolbar
        item {
            SectionCard(
                title = "Dashboard Overview",
                subtitleOrNull = null,
                trailing = {
                    OutlinedButton(
                        onClick = {
                            PrintHelper.printDashboard(
                                context, data.profile, data.staff, data.suppliers, metricsMap, data::ownerName,
                                basicIncome = totalIncomeBasic,
                                totalExpense = totalExpensePaid
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TealAccent),
                        modifier = Modifier.testTag("print_dashboard_button")
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Print", style = MaterialTheme.typography.labelLarge)
                    }
                }
            ) {
                SearchInputBar(
                    query = search,
                    onQueryChange = { search = it },
                    placeholder = "Search staff, supplier, or project...",
                    testTag = "dashboard_search_input"
                )
            }
        }

        // Responsive KPI grid
        item {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val cols = if (maxWidth >= 680.dp || (data.profile.pcModeEnabled && maxWidth >= 520.dp)) 3 else 2
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    kpis.chunked(cols).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { kpi ->
                                GradientKpiCard(
                                    label = kpi.label,
                                    value = kpi.value,
                                    subLabel = kpi.sub,
                                    icon = kpi.icon,
                                    gradientColors = kpi.colors,
                                    modifier = Modifier.weight(1f),
                                    onClick = kpi.onClick
                                )
                            }
                            repeat(cols - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Basic Income - Expenses (Payment / Advance) = Net Balance
        item {
            SectionCard(
                title = "Cash Flow (Basic Income − Expense)",
                icon = Icons.Default.AccountBalanceWallet,
                badgeColors = if (netCashAfterExpense >= 0) listOf(EmeraldSuccess, TealBright) else listOf(RoseError, RoseOrange)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SummaryMetricBox(
                        label = "Basic Income",
                        value = Formatters.money(totalIncomeBasic),
                        valueColor = EmeraldOnContainer,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricBox(
                        label = "− Exp (Paid/Adv)",
                        value = Formatters.money(totalExpensePaid),
                        valueColor = RoseOnContainer,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricBox(
                        label = "= Net Balance",
                        value = Formatters.money(netCashAfterExpense),
                        valueColor = if (netCashAfterExpense >= 0) EmeraldOnContainer else RoseOnContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "${data.invoices.size} invoices basic amount − debit payments / advances given",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Net balance strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SummaryMetricBox(
                    label = "Own Net",
                    value = Formatters.money(ownBalance),
                    valueColor = if (ownBalance >= 0) RoseOnContainer else EmeraldOnContainer,
                    modifier = Modifier.weight(1f)
                )
                SummaryMetricBox(
                    label = "Supplier Net",
                    value = Formatters.money(supBalance),
                    valueColor = if (supBalance >= 0) RoseOnContainer else EmeraldOnContainer,
                    modifier = Modifier.weight(1f)
                )
                SummaryMetricBox(
                    label = "Grand Net",
                    value = Formatters.money(totalPayable - totalReceivable),
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // I Have to Pay
        item {
            SectionCard(
                title = "I Have to Pay (Balance > 0)",
                trailing = { RoseOrEmeraldPill(isPayable = true, text = "${payableStaff.size} due") }
            ) {
                if (payableStaff.isEmpty()) {
                    EmptyLedgerState(
                        title = "No pending payable balances",
                        subtitle = "Mark staff attendance or add staff to track earned wages."
                    )
                } else {
                    payableStaff.forEachIndexed { idx, (s, m) ->
                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedStaff = s }
                                .padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                StaffAvatarChip(s.name, data.isSupplierStaff(s.ownerId))
                                Spacer(Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OwnerBadge(data.ownerName(s.ownerId), data.isSupplierStaff(s.ownerId))
                                    Text(
                                        text = "${Formatters.qty(m.days)}d • Cr ${Formatters.money(m.earned + m.credit)} • Dr ${Formatters.money(m.paid)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = Formatters.money(m.due),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                                    color = RoseOnContainer
                                )
                                Text("Paid ${Formatters.money(m.paid)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // I Will Receive
        item {
            SectionCard(
                title = "I Will Receive (Advance Paid)",
                trailing = { RoseOrEmeraldPill(isPayable = false, text = "${receivableStaff.size} adv") }
            ) {
                if (receivableStaff.isEmpty()) {
                    Text(
                        "No advance receivable balances right now.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    receivableStaff.forEachIndexed { idx, (s, m) ->
                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedStaff = s }
                                .padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                StaffAvatarChip(s.name, data.isSupplierStaff(s.ownerId))
                                Spacer(Modifier.height(4.dp))
                                OwnerBadge(data.ownerName(s.ownerId), data.isSupplierStaff(s.ownerId))
                            }
                            Text(
                                text = Formatters.money(-m.due),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                                color = EmeraldOnContainer
                            )
                        }
                    }
                }
            }
        }

        // Project-wise GST/TDS/Retention
        item {
            SectionCard(
                title = "Project-Wise GST / TDS / Retention",
                icon = Icons.Default.ReceiptLong,
                badgeColors = listOf(AmberWarning, AmberBright)
            ) {
                if (filteredProj.isEmpty()) {
                    Text(
                        "No saved invoices yet. Create one in the Invoices tab.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    filteredProj.forEachIndexed { idx, p ->
                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Column(modifier = Modifier.padding(vertical = 8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${p.project} (${p.count})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    Formatters.money(p.net),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                                    color = IndigoPrimary
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                "Basic ${Formatters.money(p.subtotal)} • GST ${Formatters.money(p.gst)} • TDS ${Formatters.money(p.tds)} • Ret ${Formatters.money(p.retention)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Supplier summary
        item {
            SectionCard(
                title = "Supplier-Wise Summary",
                icon = Icons.Default.LocalShipping,
                badgeColors = listOf(VioletAccent, PinkAccent)
            ) {
                if (filteredSup.isEmpty()) {
                    Text(
                        "No suppliers added yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    filteredSup.forEachIndexed { idx, s ->
                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedSupplier = s.supplier }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(s.supplier.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${s.staffCount} staff • Cr ${Formatters.money(s.earned)} • Dr ${Formatters.money(s.paid)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                Formatters.money(s.balance),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                                color = when {
                                    s.balance > 0 -> RoseOnContainer
                                    s.balance < 0 -> EmeraldOnContainer
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class KpiSpec(
    val label: String,
    val value: String,
    val sub: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val colors: List<Color>,
    val onClick: (() -> Unit)? = null
)

@Composable
private fun SectionCard(
    title: String,
    subtitleOrNull: String?,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) = com.example.ui.components.SectionCard(title = title, trailing = trailing, content = content)
