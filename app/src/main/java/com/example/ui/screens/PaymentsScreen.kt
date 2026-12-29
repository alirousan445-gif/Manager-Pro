package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.data.StaffMetrics
import com.example.ui.components.DatePickerField
import com.example.ui.components.DropdownSelector
import com.example.ui.components.EditBanner
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.OwnerBadge
import com.example.ui.components.SearchInputBar
import com.example.ui.components.SectionCard
import com.example.ui.components.StaffAvatarChip
import com.example.ui.components.SummaryMetricBox
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.RoseError
import com.example.ui.theme.RoseOnContainer
import com.example.ui.theme.RoseOrange
import com.example.ui.theme.TealAccent
import com.example.util.Formatters
import com.example.util.PrintHelper
import com.example.viewmodel.BusinessUiData
import com.example.viewmodel.BusinessViewModel

@Composable
fun PaymentsScreen(
    data: BusinessUiData,
    viewModel: BusinessViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val metricsMap = remember(data.staff, data.suppliers, data.payments, data.attendance) { data.staffMetricsMap() }

    var editingId by remember { mutableStateOf<String?>(null) }
    var date by remember { mutableStateOf(Formatters.todayIso()) }
    var groupFilter by remember { mutableStateOf("all") }
    var selectedStaffId by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }

    val groupOptions = remember(data.suppliers) {
        listOf("all" to "All Groups", "own" to "Own Staff") + data.suppliers.map { it.id to "Supplier: ${it.name}" }
    }
    val staffInGroup = remember(data.staff, groupFilter) {
        if (groupFilter == "all") data.staff
        else data.staff.filter { it.ownerId.ifBlank { "own" } == groupFilter }
    }
    val activeStaff = staffInGroup.find { it.id == selectedStaffId } ?: staffInGroup.firstOrNull()

    fun resetForm() {
        editingId = null
        amountText = ""
        note = ""
    }

    var totalPaid = 0.0
    var totalPayable = 0.0
    var totalReceivable = 0.0
    data.staff.forEach { s ->
        val m = metricsMap[s.id] ?: return@forEach
        totalPaid += m.paid
        if (m.due > 0) totalPayable += m.due else if (m.due < 0) totalReceivable += -m.due
    }

    val q = search.trim().lowercase()
    val filteredPayments = data.payments.filter { p ->
        val stName = data.staff.find { it.id == p.staffId }?.name ?: p.staffName
        q.isEmpty() || "$stName ${p.note} ${p.date}".lowercase().contains(q)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionCard(
                title = if (editingId == null) "Record Payment / Advance" else "Edit Payment Entry",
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
                    EditBanner("Editing payment entry. Update to save.") { resetForm() }
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    DatePickerField(
                        label = "Payment Date",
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
                            onSelect = { selectedStaffId = it.id },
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
                            placeholder = { Text("Advance / Wage") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        if (data.profile.voiceEnabled) "Bengali voice announcement enabled (e.g., \"দুই হাজার টাকা দিলাম\")"
                        else "Bengali voice announcement muted",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            val staff = activeStaff ?: return@Button
                            val amt = amountText.toDoubleOrNull() ?: 0.0
                            if (amt <= 0.0) return@Button
                            viewModel.savePayment(editingId, date, staff, amt, note)
                            resetForm()
                        },
                        enabled = activeStaff != null && (amountText.toDoubleOrNull() ?: 0.0) > 0.0,
                        colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("payment_submit_button")
                    ) {
                        Text(if (editingId == null) "Save Payment & Announce" else "Update Payment")
                    }
                    if (activeStaff != null) {
                        OutlinedButton(
                            onClick = {
                                val m = metricsMap[activeStaff.id] ?: StaffMetrics(0, activeStaff.rate, 0.0, 0.0, 0.0)
                                PrintHelper.printLabourStatement(
                                    context, data.profile, activeStaff, m, data.payments, data.ownerName(activeStaff.ownerId)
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
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryMetricBox("Total Paid", Formatters.money(totalPaid), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                SummaryMetricBox("Payable", Formatters.money(totalPayable), RoseOnContainer, Modifier.weight(1f))
                SummaryMetricBox("Advance", Formatters.money(totalReceivable), EmeraldOnContainer, Modifier.weight(1f))
            }
        }

        item {
            SectionCard(title = "Payment History (${filteredPayments.size})") {
                SearchInputBar(
                    query = search,
                    onQueryChange = { search = it },
                    placeholder = "Search by staff, note, or date...",
                    testTag = "payment_search_input"
                )
            }
        }

        if (filteredPayments.isEmpty()) {
            item {
                EmptyLedgerState(
                    title = "No payments recorded yet",
                    subtitle = "Save a wage or advance payment above to see history and trigger Bengali voice confirmation."
                )
            }
        } else {
            items(filteredPayments, key = { it.id }) { p ->
                val staffObj = data.staff.find { it.id == p.staffId }
                val ownerId = staffObj?.ownerId ?: p.ownerId
                val displayName = staffObj?.name ?: p.staffName
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                                OwnerBadge(data.ownerName(ownerId), data.isSupplierStaff(ownerId))
                                Text(p.date, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (p.note.isNotBlank()) {
                                Spacer(Modifier.height(3.dp))
                                Text(p.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                Formatters.money(p.amount),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                                color = EmeraldOnContainer
                            )
                            Row {
                                IconButton(onClick = {
                                    editingId = p.id
                                    date = p.date
                                    groupFilter = "all"
                                    selectedStaffId = p.staffId
                                    amountText = Formatters.qty(p.amount)
                                    note = p.note
                                }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit payment", tint = IndigoPrimary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { viewModel.deletePayment(p.id) }) {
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
