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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.example.data.StaffMember
import com.example.data.StaffMetrics
import com.example.data.Supplier
import com.example.ui.components.DueAmountText
import com.example.ui.components.EditBanner
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.SearchInputBar
import com.example.ui.components.SectionCard
import com.example.ui.components.StaffAvatarChip
import com.example.ui.components.StaffProfileDialog
import com.example.ui.components.SupplierProfileDialog
import com.example.ui.components.TypedConfirmDialog
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.PinkAccent
import com.example.ui.theme.RoseError
import com.example.ui.theme.TealAccent
import com.example.ui.theme.VioletAccent
import com.example.util.Formatters
import com.example.util.PrintHelper
import com.example.viewmodel.BusinessUiData
import com.example.viewmodel.BusinessViewModel

@Composable
fun SuppliersScreen(
    data: BusinessUiData,
    viewModel: BusinessViewModel,
    modifier: Modifier = Modifier,
    onPayStaff: ((StaffMember) -> Unit)? = null
) {
    val context = LocalContext.current
    val metricsMap = remember(data.staff, data.suppliers, data.payments, data.attendance) { data.staffMetricsMap() }
    var selectedSupplier by remember { mutableStateOf<Supplier?>(null) }
    var selectedStaff by remember { mutableStateOf<StaffMember?>(null) }

    var editingId by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var defaultRateText by remember { mutableStateOf("500") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var pendingEdit by remember { mutableStateOf<Supplier?>(null) }
    var pendingDelete by remember { mutableStateOf<Supplier?>(null) }

    fun resetForm() {
        editingId = null
        name = ""
        category = ""
        defaultRateText = "500"
        phone = ""
        address = ""
    }

    val q = search.trim().lowercase()
    val filtered = data.suppliers.filter { s ->
        q.isEmpty() || "${s.name} ${s.item} ${s.phone} ${s.address}".lowercase().contains(q)
    }

    pendingEdit?.let { sup ->
        TypedConfirmDialog(
            keyword = "EDIT",
            title = "Edit Supplier",
            message = "Edit details for supplier ${sup.name}?",
            confirmLabel = "Unlock Edit",
            isDestructive = false,
            onConfirm = {
                editingId = sup.id
                name = sup.name
                category = sup.item
                defaultRateText = Formatters.qty(sup.defaultRate)
                phone = sup.phone
                address = sup.address
                pendingEdit = null
            },
            onDismiss = { pendingEdit = null }
        )
    }

    pendingDelete?.let { sup ->
        TypedConfirmDialog(
            keyword = "DELETE",
            title = "Delete Supplier",
            message = "Permanently delete supplier ${sup.name}?",
            confirmLabel = "Delete Supplier",
            isDestructive = true,
            onConfirm = {
                if (editingId == sup.id) resetForm()
                viewModel.deleteSupplier(sup.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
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
    selectedStaff?.let { st ->
        val m = metricsMap[st.id] ?: StaffMetrics(0.0, rate = st.rate, earned = 0.0, credit = 0.0, paid = 0.0, due = 0.0)
        StaffProfileDialog(
            staff = st,
            data = data,
            metrics = m,
            onDismiss = { selectedStaff = null },
            onPayClick = onPayStaff
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionCard(
                title = if (editingId == null) "Add Supplier" else "Edit Supplier",
                icon = Icons.Default.LocalShipping,
                badgeColors = listOf(VioletAccent, PinkAccent)
            ) {
                if (editingId != null) {
                    EditBanner("Editing supplier details. Save to update.") { resetForm() }
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Supplier Name *") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("supplier_name_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = category,
                            onValueChange = { category = it },
                            label = { Text("Work / Category") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = defaultRateText,
                            onValueChange = { defaultRateText = it },
                            label = { Text("Default Rate (₹)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("supplier_rate_input")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text("Phone") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = { Text("Address") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Button(
                        onClick = {
                            if (name.isBlank()) return@Button
                            val rate = defaultRateText.toDoubleOrNull() ?: 0.0
                            viewModel.saveSupplier(editingId, name, category, rate, phone, address)
                            resetForm()
                        },
                        enabled = name.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("supplier_submit_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (editingId == null) "Add Supplier" else "Update Supplier")
                    }
                }
            }
        }

        item {
            SectionCard(title = "Suppliers & Assigned Labour (${filtered.size})") {
                SearchInputBar(
                    query = search,
                    onQueryChange = { search = it },
                    placeholder = "Search supplier name, category, phone...",
                    testTag = "supplier_search_input"
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyLedgerState(
                    title = "No suppliers added yet",
                    subtitle = "Add labour contractors or suppliers to group manpower and rates."
                )
            }
        } else {
            items(filtered, key = { it.id }) { sup ->
                val members = data.staff.filter { it.ownerId == sup.id }
                val totalEarned = members.sumOf { (metricsMap[it.id]?.earned ?: 0.0) + (metricsMap[it.id]?.credit ?: 0.0) }
                val totalPaid = members.sumOf { metricsMap[it.id]?.paid ?: 0.0 }
                val totalDue = totalEarned - totalPaid
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, VioletAccent.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth().clickable { selectedSupplier = sup }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(sup.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    listOfNotNull(
                                        sup.item.ifBlank { "Supplier" },
                                        "Rate ${Formatters.money(sup.defaultRate)}/day"
                                    ).joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (sup.phone.isNotBlank() || sup.address.isNotBlank()) {
                                    Text(
                                        listOfNotNull(sup.phone.takeIf { it.isNotBlank() }, sup.address.takeIf { it.isNotBlank() }).joinToString(" | "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Group Balance", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                DueAmountText(totalDue)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Manpower: ${members.size} • Earn ${Formatters.money(totalEarned)} • Paid ${Formatters.money(totalPaid)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Row {
                                IconButton(onClick = {
                                    val htmlRows = members.joinToString("") { s ->
                                        val m = metricsMap[s.id] ?: StaffMetrics(0.0, rate = s.rate, earned = 0.0, paid = 0.0, due = 0.0)
                                        "<tr><td>${s.name}</td><td>${s.role}</td><td class='r'>${Formatters.qty(m.days)}</td><td class='r'>${Formatters.money(m.earned)}</td><td class='r'>${Formatters.money(m.paid)}</td><td class='r'>${Formatters.money(m.due)}</td></tr>"
                                    }
                                    PrintHelper.printHtml(
                                        context,
                                        "Supplier-${sup.name}",
                                        "<h2>${data.profile.companyName} — Supplier Ledger: ${sup.name}</h2><p>Balance: ${Formatters.money(totalDue)}</p><table><thead><tr><th>Labour</th><th>Role</th><th class='r'>Days</th><th class='r'>Earned</th><th class='r'>Paid</th><th class='r'>Balance</th></tr></thead><tbody>$htmlRows</tbody></table>"
                                    )
                                }) {
                                    Icon(Icons.Default.Print, contentDescription = "Print supplier ledger", tint = TealAccent, modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { pendingEdit = sup }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit supplier", tint = IndigoPrimary, modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { pendingDelete = sup }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete supplier", tint = RoseError, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                        if (members.isNotEmpty()) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                            members.forEach { member ->
                                val mm = metricsMap[member.id] ?: StaffMetrics(0.0, rate = member.rate, earned = 0.0, paid = 0.0, due = 0.0)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedStaff = member }
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        StaffAvatarChip(member.name, isSupplier = true)
                                        Text(
                                            "P:${mm.presentDays} HD:${mm.halfDays} A:${mm.absentDays} • Rate ${Formatters.money(mm.rate)} • Paid ${Formatters.money(mm.paid)}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    DueAmountText(mm.due)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
