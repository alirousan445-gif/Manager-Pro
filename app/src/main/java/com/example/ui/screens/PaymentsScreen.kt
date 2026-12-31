package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.PAYMENT_MODES
import com.example.data.PaymentRecord
import com.example.data.StaffMember
import com.example.data.StaffMetrics
import com.example.ui.components.DatePickerField
import com.example.ui.components.DropdownSelector
import com.example.ui.components.EditBanner
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.OwnerBadge
import com.example.ui.components.SearchInputBar
import com.example.ui.components.SectionCard
import com.example.ui.components.StaffAvatarChip
import com.example.ui.components.StaffProfileDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.SummaryMetricBox
import com.example.ui.components.TypedConfirmDialog
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.IndigoOnContainer
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.RoseContainer
import com.example.ui.theme.RoseError
import com.example.ui.theme.RoseOnContainer
import com.example.ui.theme.RoseOrange
import com.example.ui.theme.TealAccent
import com.example.util.Formatters
import com.example.util.MessageHelper
import com.example.util.PrintHelper
import com.example.viewmodel.BusinessUiData
import com.example.viewmodel.BusinessViewModel

@Composable
fun PaymentsScreen(
    data: BusinessUiData,
    viewModel: BusinessViewModel,
    modifier: Modifier = Modifier,
    initialStaffId: String = ""
) {
    val context = LocalContext.current
    val metricsMap = remember(data.staff, data.suppliers, data.payments, data.attendance) { data.staffMetricsMap() }
    var selectedProfileStaff by remember { mutableStateOf<StaffMember?>(null) }

    var editingId by remember { mutableStateOf<String?>(null) }
    var date by remember { mutableStateOf(Formatters.todayIso()) }
    var groupFilter by remember { mutableStateOf("all") }
    var selectedStaffId by remember(initialStaffId) { mutableStateOf(initialStaffId) }
    var entryType by remember { mutableStateOf("debit") }
    var payMode by remember { mutableStateOf("Cash") }
    var managerName by remember { mutableStateOf(viewModel.defaultManagerName()) }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("all") }

    var pendingEdit by remember { mutableStateOf<PaymentRecord?>(null) }
    var pendingDelete by remember { mutableStateOf<PaymentRecord?>(null) }

    val groupOptions = remember(data.suppliers) {
        listOf("all" to "All Groups", "own" to "Own Staff") + data.suppliers.map { it.id to "Supplier: ${it.name}" }
    }
    val staffInGroup = remember(data.staff, groupFilter) {
        if (groupFilter == "all") data.staff
        else data.staff.filter { it.ownerId.ifBlank { "own" } == groupFilter }
    }
    val activeStaff = staffInGroup.find { it.id == selectedStaffId } ?: staffInGroup.firstOrNull()

    // Announce pre-selected staff name when arriving from a staff profile "Pay" action
    LaunchedEffect(initialStaffId) {
        if (initialStaffId.isNotBlank()) {
            data.staff.find { it.id == initialStaffId }?.let { st ->
                viewModel.announceStaffForPayment(st.name)
            }
        }
    }

    fun resetForm() {
        editingId = null
        entryType = "debit"
        payMode = "Cash"
        managerName = viewModel.defaultManagerName()
        amountText = ""
        note = ""
    }

    var totalCredit = 0.0
    var totalPaid = 0.0
    var totalPayable = 0.0
    var totalReceivable = 0.0
    data.staff.forEach { s ->
        val m = metricsMap[s.id] ?: return@forEach
        totalCredit += m.earned + m.credit
        totalPaid += m.paid
        if (m.due > 0) totalPayable += m.due else if (m.due < 0) totalReceivable += -m.due
    }

    val q = search.trim().lowercase()
    val filteredPayments = data.payments.filter { p ->
        val pType = if (p.type.equals("credit", ignoreCase = true)) "credit" else "debit"
        val typeMatch = typeFilter == "all" || pType == typeFilter
        val stName = data.staff.find { it.id == p.staffId }?.name ?: p.staffName
        val searchMatch = q.isEmpty() || "$stName ${p.managerName} ${p.payMode} ${p.note} ${p.date} $pType".lowercase().contains(q)
        typeMatch && searchMatch
    }

    pendingEdit?.let { p ->
        TypedConfirmDialog(
            keyword = "EDIT",
            title = "Edit Payment / Ledger Entry",
            message = "Edit ${if (p.type.equals("credit", true)) "Credit" else "Debit"} of ${Formatters.money(p.amount)} for ${p.staffName} (${p.date})?",
            confirmLabel = "Unlock Edit",
            isDestructive = false,
            onConfirm = {
                editingId = p.id
                date = p.date
                groupFilter = "all"
                selectedStaffId = p.staffId
                entryType = if (p.type.equals("credit", ignoreCase = true)) "credit" else "debit"
                payMode = p.payMode.ifBlank { "Cash" }
                managerName = p.managerName.ifBlank { viewModel.defaultManagerName() }
                amountText = Formatters.qty(p.amount)
                note = p.note
                pendingEdit = null
            },
            onDismiss = { pendingEdit = null }
        )
    }

    pendingDelete?.let { p ->
        TypedConfirmDialog(
            keyword = "DELETE",
            title = "Delete Ledger Entry",
            message = "Permanently delete ${if (p.type.equals("credit", true)) "Credit" else "Debit"} of ${Formatters.money(p.amount)} for ${p.staffName} (${p.date})?",
            confirmLabel = "Delete Entry",
            isDestructive = true,
            onConfirm = {
                if (editingId == p.id) resetForm()
                viewModel.deletePayment(p.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }

    selectedProfileStaff?.let { st ->
        val m = metricsMap[st.id] ?: StaffMetrics(0.0, rate = st.rate, earned = 0.0, credit = 0.0, paid = 0.0, due = 0.0)
        StaffProfileDialog(
            staff = st,
            data = data,
            metrics = m,
            onDismiss = { selectedProfileStaff = null },
            onPayClick = { target ->
                groupFilter = "all"
                selectedStaffId = target.id
                viewModel.announceStaffForPayment(target.name)
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionCard(
                title = if (editingId == null) "Record Debit / Credit" else "Edit Ledger Entry",
                icon = Icons.Default.AccountBalanceWallet,
                badgeColors = listOf(RoseError, RoseOrange),
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Bengali Voice", tint = TealAccent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Switch(
                            checked = data.profile.voiceEnabled,
                            onCheckedChange = { viewModel.toggleVoiceEnabled(it) },
                            modifier = Modifier.testTag("bengali_voice_switch")
                        )
                    }
                }
            ) {
                if (editingId != null) {
                    EditBanner("Editing ledger entry. Update to save.") { resetForm() }
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Debit / Credit type toggle
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = entryType == "debit",
                            onClick = { entryType = "debit" },
                            label = { Text("Debit (Paid / Advance)", fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RoseContainer,
                                selectedLabelColor = RoseOnContainer
                            ),
                            modifier = Modifier.weight(1f).testTag("payment_type_debit")
                        )
                        FilterChip(
                            selected = entryType == "credit",
                            onClick = { entryType = "credit" },
                            label = { Text("Credit (Bonus / Extra)", fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = IndigoContainer,
                                selectedLabelColor = IndigoOnContainer
                            ),
                            modifier = Modifier.weight(1f).testTag("payment_type_credit")
                        )
                    }
                    DatePickerField(
                        label = "Date",
                        dateIso = date,
                        onDateSelected = { date = it },
                        testTag = "payment_date_field"
                    )
                    DropdownSelector(
                        label = "Select Group",
                        selectedText = groupOptions.find { it.first == groupFilter }?.second ?: "All Groups",
                        options = groupOptions,
                        optionLabel = { it.second },
                        onSelect = {
                            groupFilter = it.first
                            selectedStaffId = ""
                        },
                        testTag = "payment_group_dropdown"
                    )
                    if (staffInGroup.isNotEmpty()) {
                        DropdownSelector(
                            label = "Select Staff *",
                            selectedText = activeStaff?.let { "${it.name} (${data.ownerName(it.ownerId)})" } ?: "Select staff",
                            options = staffInGroup,
                            optionLabel = { "${it.name} (${data.ownerName(it.ownerId)})" },
                            onSelect = {
                                selectedStaffId = it.id
                                viewModel.announceStaffForPayment(it.name)
                            },
                            testTag = "payment_staff_dropdown"
                        )
                    } else {
                        Text(
                            "No staff available in this group. Add staff in the Staff tab first.",
                            style = MaterialTheme.typography.bodySmall,
                            color = RoseOnContainer
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = managerName,
                            onValueChange = { managerName = it },
                            label = { Text("Manager / Paid By") },
                            placeholder = { Text("Manager name") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1.2f).testTag("payment_manager_input")
                        )
                        DropdownSelector(
                            label = "Pay Mode",
                            selectedText = payMode,
                            options = PAYMENT_MODES,
                            optionLabel = { it },
                            onSelect = { payMode = it },
                            modifier = Modifier.weight(1f),
                            testTag = "payment_mode_dropdown"
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it },
                            label = { Text("Amount (₹) *") },
                            placeholder = { Text("e.g. 2000") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("payment_amount_input")
                        )
                        OutlinedTextField(
                            value = note,
                            onValueChange = { note = it },
                            label = { Text("Note") },
                            placeholder = { Text(if (entryType == "credit") "Bonus / OT" else "Advance / Wage") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        if (data.profile.voiceEnabled) {
                            val mgr = managerName.trim().ifBlank { viewModel.defaultManagerName() }
                            val st = activeStaff?.name ?: "Staff"
                            "Voice ON: Select korle \"$st er payment add kora hochhe\", save korle \"Manager $mgr, $st ke ... taka dilen\" bolbe."
                        } else {
                            "Bengali voice announcement muted"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            val staff = activeStaff ?: return@Button
                            val amt = amountText.toDoubleOrNull() ?: 0.0
                            if (amt <= 0.0) return@Button
                            viewModel.savePayment(editingId, date, staff, amt, entryType, payMode, managerName, note)
                            resetForm()
                        },
                        enabled = activeStaff != null && (amountText.toDoubleOrNull() ?: 0.0) > 0.0,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (entryType == "credit") IndigoPrimary else TealAccent
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("payment_submit_button")
                    ) {
                        val actionLabel = when {
                            editingId != null -> "Update ${if (entryType == "credit") "Credit" else "Debit"} Entry"
                            entryType == "credit" -> "Save Credit & Announce"
                            else -> "Save Debit (Pay) & Announce"
                        }
                        Text(actionLabel)
                    }
                    if (activeStaff != null) {
                        val m = metricsMap[activeStaff.id] ?: StaffMetrics(0.0, rate = activeStaff.rate, earned = 0.0, credit = 0.0, paid = 0.0, due = 0.0)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    val amt = amountText.toDoubleOrNull() ?: 0.0
                                    val msg = if (amt > 0.0) {
                                        MessageHelper.buildPaymentReceiptMessage(
                                            companyName = data.profile.companyName,
                                            managerName = managerName.ifBlank { viewModel.defaultManagerName() },
                                            staffName = activeStaff.name,
                                            amount = amt,
                                            type = entryType,
                                            date = date,
                                            note = note,
                                            balance = m.due
                                        )
                                    } else {
                                        MessageHelper.buildBalanceMessage(data.profile.companyName, activeStaff.name, m)
                                    }
                                    MessageHelper.sendWhatsApp(context, activeStaff.phone, msg)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("payment_form_whatsapp_button")
                            ) {
                                Icon(Icons.Default.Chat, contentDescription = "Send WhatsApp", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("WhatsApp", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    val amt = amountText.toDoubleOrNull() ?: 0.0
                                    val msg = if (amt > 0.0) {
                                        MessageHelper.buildPaymentReceiptMessage(
                                            companyName = data.profile.companyName,
                                            managerName = managerName.ifBlank { viewModel.defaultManagerName() },
                                            staffName = activeStaff.name,
                                            amount = amt,
                                            type = entryType,
                                            date = date,
                                            note = note,
                                            balance = m.due
                                        )
                                    } else {
                                        MessageHelper.buildBalanceMessage(data.profile.companyName, activeStaff.name, m)
                                    }
                                    MessageHelper.sendSms(context, activeStaff.phone, msg)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("payment_form_sms_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Message, contentDescription = "Send SMS", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("SMS", maxLines = 1)
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                PrintHelper.printLabourStatement(
                                    context, data.profile, activeStaff, m, data.payments, data.ownerName(activeStaff.ownerId),
                                    ledgerRows = data.staffLedgerRows(activeStaff)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Print ${activeStaff.name}'s Statement")
                        }
                    }
                }
            }
        }

        // Summary strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SummaryMetricBox("Total Credit", Formatters.money(totalCredit), IndigoPrimary, Modifier.weight(1f))
                    SummaryMetricBox("Total Debit", Formatters.money(totalPaid), RoseOnContainer, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SummaryMetricBox("Payable Due (Green)", Formatters.money(totalPayable), EmeraldOnContainer, Modifier.weight(1f))
                    SummaryMetricBox("Overpaid (-)", if (totalReceivable > 0.004) "-${Formatters.money(totalReceivable)}" else Formatters.money(0.0), RoseOnContainer, Modifier.weight(1f))
                }
            }
        }

        item {
            SectionCard(title = "Debit / Credit Ledger (${filteredPayments.size})") {
                SearchInputBar(
                    query = search,
                    onQueryChange = { search = it },
                    placeholder = "Search by staff, manager, note, date...",
                    testTag = "payment_search_input"
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("all" to "All", "debit" to "Debit", "credit" to "Credit").forEach { (key, lbl) ->
                        FilterChip(
                            selected = typeFilter == key,
                            onClick = { typeFilter = key },
                            label = { Text(lbl) }
                        )
                    }
                }
            }
        }

        if (filteredPayments.isEmpty()) {
            item {
                EmptyLedgerState(
                    title = "No debit/credit entries yet",
                    subtitle = "Save a Debit (paid/advance) or Credit (bonus/extra) entry above to update staff ledgers."
                )
            }
        } else {
            items(filteredPayments, key = { it.id }) { p ->
                val staffObj = data.staff.find { it.id == p.staffId }
                val ownerId = staffObj?.ownerId ?: p.ownerId
                val displayName = staffObj?.name ?: p.staffName
                val isCredit = p.type.equals("credit", ignoreCase = true)
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().then(
                        if (staffObj != null) Modifier.clickable { selectedProfileStaff = staffObj } else Modifier
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            StaffAvatarChip(displayName, data.isSupplierStaff(ownerId))
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(
                                    text = if (isCredit) "CREDIT" else "DEBIT",
                                    backgroundColor = if (isCredit) IndigoContainer else RoseContainer,
                                    contentColor = if (isCredit) IndigoOnContainer else RoseOnContainer
                                )
                                StatusPill(
                                    text = p.payMode.ifBlank { "Cash" },
                                    backgroundColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OwnerBadge(data.ownerName(ownerId), data.isSupplierStaff(ownerId))
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                buildString {
                                    append(p.date)
                                    if (p.managerName.isNotBlank()) append(" • By: ${p.managerName}")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (p.note.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(p.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                "${if (isCredit) "+" else "-"}${Formatters.money(p.amount)}",
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                                color = if (isCredit) IndigoPrimary else EmeraldOnContainer
                            )
                            val cardReceiptMsg = MessageHelper.buildPaymentReceiptMessage(
                                companyName = data.profile.companyName,
                                managerName = p.managerName.ifBlank { viewModel.defaultManagerName() },
                                staffName = displayName,
                                amount = p.amount,
                                type = p.type,
                                date = p.date,
                                note = p.note,
                                balance = staffObj?.let { metricsMap[it.id]?.due }
                            )
                            val recipientPhone = staffObj?.phone.orEmpty()
                            Row {
                                IconButton(onClick = {
                                    MessageHelper.sendWhatsApp(context, recipientPhone, cardReceiptMsg)
                                }) {
                                    Icon(Icons.Default.Chat, contentDescription = "Send WhatsApp receipt", tint = EmeraldSuccess, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = {
                                    MessageHelper.sendSms(context, recipientPhone, cardReceiptMsg)
                                }) {
                                    Icon(Icons.AutoMirrored.Filled.Message, contentDescription = "Send SMS receipt", tint = TealAccent, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { pendingEdit = p }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit payment", tint = IndigoPrimary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { pendingDelete = p }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete payment", tint = RoseError, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
