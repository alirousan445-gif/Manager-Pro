package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.example.ui.components.DropdownSelector
import com.example.ui.components.DueAmountText
import com.example.ui.components.EditBanner
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.OwnerBadge
import com.example.ui.components.SearchInputBar
import com.example.ui.components.SectionCard
import com.example.ui.components.StaffAvatarChip
import com.example.ui.components.StaffProfileDialog
import com.example.ui.components.TypedConfirmDialog
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.RoseError
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TealBright
import com.example.util.Formatters
import com.example.util.PrintHelper
import com.example.viewmodel.BusinessUiData
import com.example.viewmodel.BusinessViewModel

@Composable
fun StaffScreen(
    data: BusinessUiData,
    viewModel: BusinessViewModel,
    modifier: Modifier = Modifier,
    onPayStaff: ((StaffMember) -> Unit)? = null
) {
    val context = LocalContext.current
    val metricsMap = remember(data.staff, data.suppliers, data.payments, data.attendance) { data.staffMetricsMap() }
    var selectedProfileStaff by remember { mutableStateOf<StaffMember?>(null) }

    var editingId by remember { mutableStateOf<String?>(null) }
    var ownerId by remember { mutableStateOf("own") }
    var name by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var rateText by remember { mutableStateOf("500") }

    var filterOwner by remember { mutableStateOf("all") }
    var search by remember { mutableStateOf("") }
    var pendingEdit by remember { mutableStateOf<StaffMember?>(null) }
    var pendingDelete by remember { mutableStateOf<StaffMember?>(null) }

    fun resetForm() {
        editingId = null
        ownerId = "own"
        name = ""
        role = ""
        phone = ""
        address = ""
        rateText = "500"
    }

    val ownerOptions = remember(data.suppliers) {
        listOf("own" to "Own Staff") + data.suppliers.map { it.id to "Supplier: ${it.name}" }
    }
    val filterOptions = remember(ownerOptions) {
        listOf("all" to "All Groups") + ownerOptions
    }

    val q = search.trim().lowercase()
    val filtered = data.staff.filter { s ->
        val groupMatch = filterOwner == "all" || (s.ownerId.ifBlank { "own" } == filterOwner)
        val searchMatch = q.isEmpty() || "${s.name} ${s.role} ${s.phone} ${s.address} ${data.ownerName(s.ownerId)}".lowercase().contains(q)
        groupMatch && searchMatch
    }

    pendingEdit?.let { s ->
        TypedConfirmDialog(
            keyword = "EDIT",
            title = "Edit Staff Member",
            message = "Edit details for ${s.name}?",
            confirmLabel = "Unlock Edit",
            isDestructive = false,
            onConfirm = {
                editingId = s.id
                ownerId = s.ownerId.ifBlank { "own" }
                name = s.name
                role = s.role
                phone = s.phone
                address = s.address
                rateText = Formatters.qty(s.rate)
                pendingEdit = null
            },
            onDismiss = { pendingEdit = null }
        )
    }

    pendingDelete?.let { s ->
        TypedConfirmDialog(
            keyword = "DELETE",
            title = "Delete Staff Member",
            message = "Permanently delete ${s.name} from your staff list?",
            confirmLabel = "Delete Staff",
            isDestructive = true,
            onConfirm = {
                if (editingId == s.id) resetForm()
                viewModel.deleteStaff(s.id)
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
                title = if (editingId == null) "Add Staff / Labour" else "Edit Staff Member",
                icon = Icons.Default.Groups,
                badgeColors = listOf(IndigoPrimary, TealBright)
            ) {
                if (editingId != null) {
                    EditBanner("Editing staff record. Save to apply changes.") { resetForm() }
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    DropdownSelector(
                        label = "Under (Own / Supplier)",
                        selectedText = ownerOptions.find { it.first == ownerId }?.second ?: "Own Staff",
                        options = ownerOptions,
                        optionLabel = { it.second },
                        onSelect = { ownerId = it.first },
                        testTag = "staff_owner_dropdown"
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Staff / Labour Name *") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("staff_name_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = role,
                            onValueChange = { role = it },
                            label = { Text("Role / Work") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = rateText,
                            onValueChange = { rateText = it },
                            label = { Text("Daily Rate (₹)") },
                            supportingText = { Text("0 = Supplier rate") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("staff_rate_input")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text("Mobile No") },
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
                            val rate = rateText.toDoubleOrNull() ?: 0.0
                            viewModel.saveStaff(editingId, ownerId, name, role, phone, address, rate)
                            resetForm()
                        },
                        enabled = name.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("staff_submit_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (editingId == null) "Add Staff" else "Update Staff")
                    }
                }
            }
        }

        item {
            SectionCard(title = "Staff List (${filtered.size})") {
                SearchInputBar(
                    query = search,
                    onQueryChange = { search = it },
                    placeholder = "Search staff name, role, phone...",
                    testTag = "staff_search_input"
                )
                Spacer(Modifier.height(10.dp))
                DropdownSelector(
                    label = "Filter by Group",
                    selectedText = filterOptions.find { it.first == filterOwner }?.second ?: "All Groups",
                    options = filterOptions,
                    optionLabel = { it.second },
                    onSelect = { filterOwner = it.first },
                    testTag = "staff_filter_dropdown"
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyLedgerState(
                    title = "No staff members found",
                    subtitle = "Add your own staff or assign labour under a supplier above."
                )
            }
        } else {
            items(filtered, key = { it.id }) { s ->
                val m = metricsMap[s.id] ?: StaffMetrics(0.0, rate = s.rate, earned = 0.0, paid = 0.0, due = 0.0)
                StaffCardItem(
                    staff = s,
                    metrics = m,
                    groupName = data.ownerName(s.ownerId),
                    isSupplier = data.isSupplierStaff(s.ownerId),
                    onClick = { selectedProfileStaff = s },
                    onPrint = {
                        PrintHelper.printLabourStatement(
                            context, data.profile, s, m, data.payments, data.ownerName(s.ownerId),
                            ledgerRows = data.staffLedgerRows(s)
                        )
                    },
                    onEdit = { pendingEdit = s },
                    onDelete = { pendingDelete = s }
                )
            }
        }
    }
}

@Composable
private fun StaffCardItem(
    staff: StaffMember,
    metrics: StaffMetrics,
    groupName: String,
    isSupplier: Boolean,
    onClick: () -> Unit,
    onPrint: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    StaffAvatarChip(staff.name, isSupplier)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OwnerBadge(groupName, isSupplier)
                        if (staff.role.isNotBlank()) {
                            Text(staff.role, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Balance", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    DueAmountText(metrics.due)
                }
            }
            if (staff.phone.isNotBlank() || staff.address.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    listOfNotNull(staff.phone.takeIf { it.isNotBlank() }, staff.address.takeIf { it.isNotBlank() }).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Rate ${Formatters.money(metrics.rate)} • P:${metrics.presentDays} HD:${metrics.halfDays} A:${metrics.absentDays} • Cr ${Formatters.money(metrics.earned + metrics.credit)} • Dr ${Formatters.money(metrics.paid)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IconButton(onClick = onPrint) {
                    Icon(Icons.Default.Print, contentDescription = "Print statement", tint = TealAccent, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit staff", tint = IndigoPrimary, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete staff", tint = RoseError, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}
