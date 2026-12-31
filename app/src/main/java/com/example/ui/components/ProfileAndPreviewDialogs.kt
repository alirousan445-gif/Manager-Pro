package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Print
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.InvoiceRecord
import com.example.data.StaffMember
import com.example.data.StaffMetrics
import com.example.data.Supplier
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.IndigoOnContainer
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.PinkAccent
import com.example.ui.theme.RoseContainer
import com.example.ui.theme.RoseOnContainer
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TealBright
import com.example.ui.theme.VioletAccent
import com.example.ui.theme.VioletContainer
import com.example.ui.theme.VioletOnContainer
import com.example.util.Formatters
import com.example.util.MessageHelper
import com.example.util.PrintHelper
import com.example.viewmodel.BusinessUiData

@Composable
fun StaffProfileDialog(
    staff: StaffMember,
    data: BusinessUiData,
    metrics: StaffMetrics,
    onDismiss: () -> Unit,
    onPayClick: ((StaffMember) -> Unit)? = null
) {
    val context = LocalContext.current
    val isSupplier = data.isSupplierStaff(staff.ownerId)
    val groupName = data.ownerName(staff.ownerId)
    val ledgerRows = remember(data.staff, data.suppliers, data.payments, data.attendance, staff.id) {
        data.staffLedgerRows(staff)
    }
    val totalLedgerDebit = remember(ledgerRows) { ledgerRows.sumOf { it.debit } }
    val totalLedgerCredit = remember(ledgerRows) { ledgerRows.sumOf { it.credit } }
    val closingBalance = if (ledgerRows.isNotEmpty()) ledgerRows.last().balance else metrics.due
    val recentAttendance = remember(data.attendance, staff.id) {
        data.attendance.entries
            .mapNotNull { (k, st) ->
                if (k.endsWith("_${staff.id}")) {
                    val d = k.substringBefore("_")
                    if (d.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) d to st else null
                } else null
            }
            .sortedByDescending { it.first }
            .take(15)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                if (isSupplier) listOf(VioletAccent, PinkAccent)
                                else listOf(IndigoDeep, IndigoPrimary)
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Person, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = staff.name,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = listOfNotNull(
                                    groupName,
                                    staff.role.takeIf { it.isNotBlank() }
                                ).joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_staff_profile_button")) {
                            Icon(Icons.Default.Close, contentDescription = "Close profile", tint = Color.White)
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Contact info
                    if (staff.phone.isNotBlank() || staff.address.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (staff.phone.isNotBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp), tint = IndigoPrimary)
                                        Spacer(Modifier.width(8.dp))
                                        Text(staff.phone, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                if (staff.address.isNotBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp), tint = TealAccent)
                                        Spacer(Modifier.width(8.dp))
                                        Text(staff.address, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }

                    // Financial summary (Credit / Debit / Balance)
                    val balanceColor = when {
                        closingBalance > 0.004 -> EmeraldOnContainer
                        closingBalance < -0.004 -> RoseOnContainer
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    val balanceLabel = when {
                        closingBalance > 0.004 -> "Balance (Due)"
                        closingBalance < -0.004 -> "Balance (Over)"
                        else -> "Balance"
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SummaryMetricBox("Credit", Formatters.money(totalLedgerCredit), IndigoPrimary, Modifier.weight(1f))
                        SummaryMetricBox("Debit", Formatters.money(totalLedgerDebit), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                        SummaryMetricBox(
                            label = balanceLabel,
                            value = Formatters.money(closingBalance),
                            valueColor = balanceColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (metrics.credit > 0.0) {
                        Text(
                            "Attendance Earned: ${Formatters.money(metrics.earned)} + Extra Credit: ${Formatters.money(metrics.credit)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                            color = IndigoPrimary
                        )
                    }

                    // Quick WhatsApp / SMS ledger message
                    val balanceMsg = remember(data.profile.companyName, staff.name, metrics) {
                        MessageHelper.buildBalanceMessage(data.profile.companyName, staff.name, metrics)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { MessageHelper.sendWhatsApp(context, staff.phone, balanceMsg) },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("profile_whatsapp_button")
                        ) {
                            Icon(Icons.Default.Chat, contentDescription = "WhatsApp", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("WhatsApp", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { MessageHelper.sendSms(context, staff.phone, balanceMsg) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("profile_sms_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Message, contentDescription = "SMS", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("SMS", maxLines = 1)
                        }
                    }

                    // Auto rate calculation & attendance summary
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = IndigoContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, IndigoPrimary.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Attendance & Auto Rate Calculation",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = IndigoDeep
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatusPill("P: ${metrics.presentDays}", EmeraldContainer, EmeraldOnContainer)
                                StatusPill("HD: ${metrics.halfDays}", AmberContainer, AmberOnContainer)
                                StatusPill("A: ${metrics.absentDays}", RoseContainer, RoseOnContainer)
                                StatusPill("L: ${metrics.leaveDays}", VioletContainer, VioletOnContainer)
                            }
                            Text(
                                "${Formatters.qty(metrics.days)} payable days × ${Formatters.money(metrics.rate)}/day = ${Formatters.money(metrics.earned)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                                color = IndigoPrimary
                            )
                        }
                    }

                    // Standardized 6-column Ledger Statement (Date | Pay Mode | Particular | Debit | Credit | Balance)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "Ledger Statement (${ledgerRows.size} rows)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            "Auto month-end salary credited with month name • Green = Less paid (Due) • Red (-) = Overpaid",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (ledgerRows.isEmpty()) {
                        Text(
                            "No attendance or debit/credit entries recorded for ${staff.name} yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                // Table Header
                                Row(
                                    modifier = Modifier
                                        .background(IndigoDeep.copy(alpha = 0.09f))
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Date", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold), modifier = Modifier.width(82.dp))
                                    Text("Pay Mode", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold), modifier = Modifier.width(72.dp))
                                    Text("Particular", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold), modifier = Modifier.width(172.dp))
                                    Text("Debit", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold), textAlign = TextAlign.End, modifier = Modifier.width(82.dp))
                                    Text("Credit", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold), textAlign = TextAlign.End, modifier = Modifier.width(82.dp))
                                    Text("Balance", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold), textAlign = TextAlign.End, modifier = Modifier.width(92.dp))
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                ledgerRows.forEachIndexed { idx, row ->
                                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                    val rowBg = when {
                                        row.isAutoSalary -> IndigoContainer.copy(alpha = 0.45f)
                                        idx % 2 == 1 -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
                                        else -> Color.Transparent
                                    }
                                    val rowBalColor = when {
                                        row.balance > 0.004 -> EmeraldOnContainer
                                        row.balance < -0.004 -> RoseOnContainer
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                    Row(
                                        modifier = Modifier
                                            .background(rowBg)
                                            .padding(horizontal = 8.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            row.date,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMono,
                                                fontWeight = if (row.isAutoSalary) FontWeight.Bold else FontWeight.Normal
                                            ),
                                            modifier = Modifier.width(82.dp),
                                            maxLines = 1
                                        )
                                        Box(modifier = Modifier.width(72.dp)) {
                                            StatusPill(
                                                text = row.payMode,
                                                backgroundColor = if (row.isAutoSalary) IndigoContainer else MaterialTheme.colorScheme.surfaceVariant,
                                                contentColor = if (row.isAutoSalary) IndigoOnContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Column(modifier = Modifier.width(172.dp).padding(end = 6.dp)) {
                                            Text(
                                                row.particular,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = if (row.isAutoSalary) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = if (row.isAutoSalary) IndigoDeep else MaterialTheme.colorScheme.onSurface
                                            )
                                            row.paymentRecord?.let { p ->
                                                val entryMsg = MessageHelper.buildPaymentReceiptMessage(
                                                    companyName = data.profile.companyName,
                                                    managerName = p.managerName.ifBlank { "Manager" },
                                                    staffName = staff.name,
                                                    amount = p.amount,
                                                    type = p.type,
                                                    date = p.date,
                                                    note = p.note,
                                                    balance = closingBalance
                                                )
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    IconButton(onClick = { MessageHelper.sendWhatsApp(context, staff.phone, entryMsg) }) {
                                                        Icon(Icons.Default.Chat, contentDescription = "WhatsApp receipt", tint = EmeraldSuccess, modifier = Modifier.size(16.dp))
                                                    }
                                                    IconButton(onClick = { MessageHelper.sendSms(context, staff.phone, entryMsg) }) {
                                                        Icon(Icons.AutoMirrored.Filled.Message, contentDescription = "SMS receipt", tint = TealAccent, modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                            }
                                        }
                                        Text(
                                            if (row.debit > 0.004) Formatters.money(row.debit) else "-",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                            color = if (row.debit > 0.004) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.width(82.dp),
                                            maxLines = 1
                                        )
                                        Text(
                                            if (row.credit > 0.004) Formatters.money(row.credit) else "-",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMono,
                                                fontWeight = if (row.isAutoSalary) FontWeight.Bold else FontWeight.Normal
                                            ),
                                            color = if (row.credit > 0.004) IndigoPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.width(82.dp),
                                            maxLines = 1
                                        )
                                        Text(
                                            Formatters.money(row.balance),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMono,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = rowBalColor,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.width(92.dp),
                                            maxLines = 1
                                        )
                                    }
                                }

                                // Totals Footer Row
                                HorizontalDivider(thickness = 1.2.dp, color = MaterialTheme.colorScheme.outline)
                                Row(
                                    modifier = Modifier
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "TOTAL",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.width(326.dp).padding(end = 6.dp)
                                    )
                                    Text(
                                        Formatters.money(totalLedgerDebit),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.ExtraBold),
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.width(82.dp),
                                        maxLines = 1
                                    )
                                    Text(
                                        Formatters.money(totalLedgerCredit),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.ExtraBold),
                                        color = IndigoPrimary,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.width(82.dp),
                                        maxLines = 1
                                    )
                                    Text(
                                        Formatters.money(closingBalance),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.ExtraBold),
                                        color = balanceColor,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.width(92.dp),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // Recent attendance
                    if (recentAttendance.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text("Recent Attendance", style = MaterialTheme.typography.titleSmall)
                        recentAttendance.chunked(3).forEach { rowItems ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                rowItems.forEach { (d, st) ->
                                    val (bg, fg) = when (st) {
                                        "P" -> EmeraldContainer to EmeraldOnContainer
                                        "HD" -> AmberContainer to AmberOnContainer
                                        "A" -> RoseContainer to RoseOnContainer
                                        "L" -> VioletContainer to VioletOnContainer
                                        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(bg)
                                            .padding(horizontal = 6.dp, vertical = 5.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            "${d.takeLast(5)} • $st",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                                            color = fg,
                                            maxLines = 1
                                        )
                                    }
                                }
                                repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            PrintHelper.printLabourStatement(
                                context = context,
                                company = data.profile,
                                staff = staff,
                                metrics = metrics,
                                payments = data.payments,
                                groupName = groupName,
                                ledgerRows = ledgerRows
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Print")
                    }
                    if (onPayClick != null) {
                        Button(
                            onClick = {
                                onDismiss()
                                onPayClick(staff)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pay")
                        }
                    } else {
                        Button(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Close")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SupplierProfileDialog(
    supplier: Supplier,
    data: BusinessUiData,
    metricsMap: Map<String, StaffMetrics>,
    onDismiss: () -> Unit,
    onStaffClick: (StaffMember) -> Unit
) {
    val context = LocalContext.current
    val members = remember(data.staff, supplier.id) { data.staff.filter { it.ownerId == supplier.id } }
    val totalEarned = members.sumOf { (metricsMap[it.id]?.earned ?: 0.0) + (metricsMap[it.id]?.credit ?: 0.0) }
    val totalPaid = members.sumOf { metricsMap[it.id]?.paid ?: 0.0 }
    val totalDue = totalEarned - totalPaid

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 620.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(VioletAccent, PinkAccent)))
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = supplier.name,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${supplier.item.ifBlank { "Supplier" }} • Rate ${Formatters.money(supplier.defaultRate)}/day",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close supplier profile", tint = Color.White)
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 500.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (supplier.phone.isNotBlank() || supplier.address.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (supplier.phone.isNotBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp), tint = VioletAccent)
                                        Spacer(Modifier.width(8.dp))
                                        Text(supplier.phone, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                if (supplier.address.isNotBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp), tint = TealAccent)
                                        Spacer(Modifier.width(8.dp))
                                        Text(supplier.address, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SummaryMetricBox("Earned", Formatters.money(totalEarned), IndigoPrimary, Modifier.weight(1f))
                        SummaryMetricBox("Paid", Formatters.money(totalPaid), EmeraldOnContainer, Modifier.weight(1f))
                        SummaryMetricBox(
                            label = "Balance",
                            value = Formatters.money(totalDue),
                            valueColor = when {
                                totalDue > 0.004 -> EmeraldOnContainer
                                totalDue < -0.004 -> RoseOnContainer
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text("Assigned Staff (${members.size}) — Tap to open profile", style = MaterialTheme.typography.titleSmall)
                    if (members.isEmpty()) {
                        Text(
                            "No staff assigned under this supplier yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        members.forEachIndexed { idx, s ->
                            val mm = metricsMap[s.id] ?: StaffMetrics(0.0, rate = s.rate, earned = 0.0, paid = 0.0, due = 0.0)
                            if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onStaffClick(s) }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    StaffAvatarChip(s.name, isSupplier = true)
                                    Text(
                                        "P:${mm.presentDays} HD:${mm.halfDays} A:${mm.absentDays} • Earn ${Formatters.money(mm.earned)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                DueAmountText(mm.due)
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val htmlRows = members.joinToString("") { s ->
                                val m = metricsMap[s.id] ?: StaffMetrics(0.0, rate = s.rate, earned = 0.0, paid = 0.0, due = 0.0)
                                "<tr><td>${s.name}</td><td>${s.role}</td><td class='r'>${Formatters.qty(m.days)}</td><td class='r'>${Formatters.money(m.earned)}</td><td class='r'>${Formatters.money(m.paid)}</td><td class='r'>${Formatters.money(m.due)}</td></tr>"
                            }
                            PrintHelper.printHtml(
                                context,
                                "Supplier-${supplier.name}",
                                "<h2>${data.profile.companyName} — Supplier Ledger: ${supplier.name}</h2><p>Balance: ${Formatters.money(totalDue)}</p><table><thead><tr><th>Labour</th><th>Role</th><th class='r'>Days</th><th class='r'>Earned</th><th class='r'>Paid</th><th class='r'>Balance</th></tr></thead><tbody>$htmlRows</tbody></table>"
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Print")
                    }
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }
}

@Composable
fun StaffDirectoryDialog(
    data: BusinessUiData,
    metricsMap: Map<String, StaffMetrics>,
    onDismiss: () -> Unit,
    onStaffClick: (StaffMember) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase()
    val list = data.staff.filter { s ->
        q.isEmpty() || "${s.name} ${s.role} ${s.phone} ${data.ownerName(s.ownerId)}".lowercase().contains(q)
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 28.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("All Staff (${data.staff.size})", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
                }
                SearchInputBar(query = query, onQueryChange = { query = it }, placeholder = "Search staff...", testTag = "dir_staff_search")
                Spacer(Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    if (list.isEmpty()) {
                        item { Text("No matching staff found.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 12.dp)) }
                    } else {
                        items(list, key = { it.id }) { s ->
                            val m = metricsMap[s.id] ?: StaffMetrics(0.0, rate = s.rate, earned = 0.0, paid = 0.0, due = 0.0)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onStaffClick(s) }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    StaffAvatarChip(s.name, data.isSupplierStaff(s.ownerId))
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        "${data.ownerName(s.ownerId)} • P:${m.presentDays} HD:${m.halfDays} A:${m.absentDays}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                DueAmountText(m.due)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SupplierDirectoryDialog(
    data: BusinessUiData,
    metricsMap: Map<String, StaffMetrics>,
    onDismiss: () -> Unit,
    onSupplierClick: (Supplier) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase()
    val list = data.suppliers.filter { sup ->
        q.isEmpty() || "${sup.name} ${sup.item} ${sup.phone}".lowercase().contains(q)
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 28.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("All Suppliers (${data.suppliers.size})", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
                }
                SearchInputBar(query = query, onQueryChange = { query = it }, placeholder = "Search suppliers...", testTag = "dir_sup_search")
                Spacer(Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    if (list.isEmpty()) {
                        item { Text("No matching suppliers found.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 12.dp)) }
                    } else {
                        items(list, key = { it.id }) { sup ->
                            val members = data.staff.filter { it.ownerId == sup.id }
                            val earned = members.sumOf { (metricsMap[it.id]?.earned ?: 0.0) + (metricsMap[it.id]?.credit ?: 0.0) }
                            val paid = members.sumOf { metricsMap[it.id]?.paid ?: 0.0 }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSupplierClick(sup) }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sup.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                    Text(
                                        "${sup.item.ifBlank { "Supplier" }} • ${members.size} staff • Earned ${Formatters.money(earned)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                DueAmountText(earned - paid)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InvoicePreviewDialog(
    invoice: InvoiceRecord,
    data: BusinessUiData,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val company = data.profile

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 14.dp, vertical = 20.dp),
            shape = RoundedCornerShape(18.dp),
            color = Color.White,
            border = BorderStroke(1.5.dp, IndigoPrimary.copy(alpha = 0.45f))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(IndigoDeep)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "TAX INVOICE PREVIEW",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close preview", tint = Color.White)
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Company block
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(company.companyName, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), color = IndigoDeep)
                        if (company.address.isNotBlank()) Text(company.address, style = MaterialTheme.typography.bodySmall, color = Color(0xFF475569))
                        if (company.phone.isNotBlank()) Text("Ph: ${company.phone}", style = MaterialTheme.typography.bodySmall, color = Color(0xFF475569))
                        val taxLine = listOfNotNull(
                            company.gstNo.takeIf { it.isNotBlank() }?.let { "GSTIN: $it" },
                            company.panNo.takeIf { it.isNotBlank() }?.let { "PAN: $it" }
                        ).joinToString("  |  ")
                        if (taxLine.isNotBlank()) {
                            Text(taxLine, style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold), color = IndigoPrimary)
                        }
                        if (company.description.isNotBlank()) {
                            Text(company.description, style = MaterialTheme.typography.labelSmall, color = Color(0xFF64748B))
                        }
                    }

                    HorizontalDivider(thickness = 1.5.dp, color = IndigoDeep)

                    // Invoice metadata box
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFF8FAFC))
                            .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Party: ${invoice.party}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = Color(0xFF0F172A))
                            if (invoice.partyAddress.isNotBlank()) {
                                Text("Address: ${invoice.partyAddress}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF475569))
                            }
                            Text("Project: ${invoice.project.ifBlank { "-" }}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF475569))
                            Text("PO No: ${invoice.poNo.ifBlank { "-" }}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = Color(0xFF0F172A))
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("No: ${invoice.no}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold), color = IndigoPrimary)
                            Text("Date: ${invoice.date}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF475569))
                            GstStatusPill(filed = invoice.gstStatus == "filed")
                        }
                    }

                    if (invoice.description.isNotBlank()) {
                        Text(
                            "Description: ${invoice.description}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF334155),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFFF1F5F9))
                                .padding(10.dp)
                        )
                    }

                    // Line items header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFE2E8F0))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text("Item / Work", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = Color(0xFF0F172A), modifier = Modifier.weight(1.8f))
                        Text("Qty", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = Color(0xFF0F172A), modifier = Modifier.weight(0.7f))
                        Text("Amount", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = Color(0xFF0F172A))
                    }
                    invoice.items.forEachIndexed { idx, it ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1.8f)) {
                                Text("${idx + 1}. ${it.desc}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = Color(0xFF0F172A))
                                Text("@ ${Formatters.money(it.rate)}/${it.unit}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF64748B))
                            }
                            Text("${Formatters.qty(it.qty)} ${it.unit}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono), color = Color(0xFF334155), modifier = Modifier.weight(0.7f))
                            Text(Formatters.money(it.qty * it.rate), style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold), color = Color(0xFF0F172A))
                        }
                        HorizontalDivider(color = Color(0xFFE2E8F0))
                    }

                    // Totals
                    PreviewTotalRow("Basic Amount (Income)", Formatters.money(invoice.subtotal), Color(0xFF0F172A), bold = true)
                    PreviewTotalRow("GST (${Formatters.qty(invoice.gstPct)}%)", Formatters.money(invoice.gstAmount), Color(0xFF334155))
                    PreviewTotalRow("TDS (${Formatters.qty(invoice.tdsPct)}%)", "-${Formatters.money(invoice.tdsAmount)}", RoseOnContainer)
                    PreviewTotalRow("Retention (${Formatters.qty(invoice.retPct)}%)", "-${Formatters.money(invoice.retentionAmount)}", RoseOnContainer)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(IndigoContainer)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Net Payable", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), color = IndigoDeep)
                        Text(Formatters.money(invoice.netTotal), style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.ExtraBold), color = IndigoPrimary)
                    }
                }
                HorizontalDivider(color = Color(0xFFE2E8F0))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { PrintHelper.printInvoice(context, company, invoice) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Print A4 / PDF")
                    }
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewTotalRow(label: String, value: String, color: Color, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal),
            color = if (bold) Color(0xFF0F172A) else Color(0xFF475569)
        )
        Text(
            value,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
            color = color
        )
    }
}
