package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.INVOICE_UNITS
import com.example.data.InvoiceItem
import com.example.data.InvoiceRecord
import com.example.data.calcInvoiceTotals
import com.example.ui.components.DatePickerField
import com.example.ui.components.DropdownSelector
import com.example.ui.components.EditBanner
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.GstStatusPill
import com.example.ui.components.InvoicePreviewDialog
import com.example.ui.components.SectionCard
import com.example.ui.components.TypedConfirmDialog
import com.example.ui.theme.AmberBright
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.RoseError
import com.example.ui.theme.RoseOnContainer
import com.example.ui.theme.TealAccent
import com.example.util.Formatters
import com.example.util.PrintHelper
import com.example.viewmodel.BusinessUiData
import com.example.viewmodel.BusinessViewModel

@Composable
fun InvoicesScreen(
    data: BusinessUiData,
    viewModel: BusinessViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    fun nextInvNo(): String {
        val maxNum = data.invoices.mapNotNull { inv ->
            Regex("(\\d+)$").find(inv.no)?.groupValues?.getOrNull(1)?.toIntOrNull()
        }.maxOrNull() ?: 0
        return "INV-${maxNum + 1}"
    }

    var editingId by remember { mutableStateOf<String?>(null) }
    var editingFiledDate by remember { mutableStateOf("") }
    var invNo by remember(data.invoices.size) { mutableStateOf(nextInvNo()) }
    var invDate by remember { mutableStateOf(Formatters.todayIso()) }
    var party by remember { mutableStateOf("") }
    var partyAddress by remember { mutableStateOf("") }
    var project by remember { mutableStateOf("") }
    var poNo by remember { mutableStateOf("") }
    var invDescription by remember { mutableStateOf("") }
    var gstPctText by remember { mutableStateOf("18") }
    var tdsPctText by remember { mutableStateOf("0") }
    var retPctText by remember { mutableStateOf("0") }
    var gstStatus by remember { mutableStateOf("pending") }
    var previewInvoice by remember { mutableStateOf<InvoiceRecord?>(null) }
    var pendingEdit by remember { mutableStateOf<InvoiceRecord?>(null) }
    var pendingDelete by remember { mutableStateOf<InvoiceRecord?>(null) }

    var itemDesc by remember { mutableStateOf("") }
    var itemQtyText by remember { mutableStateOf("1") }
    var itemUnit by remember { mutableStateOf("km") }
    var itemRateText by remember { mutableStateOf("0") }
    val draftItems = remember { mutableStateListOf<InvoiceItem>() }

    val gstPct = gstPctText.toDoubleOrNull() ?: 0.0
    val tdsPct = tdsPctText.toDoubleOrNull() ?: 0.0
    val retPct = retPctText.toDoubleOrNull() ?: 0.0
    val totals = calcInvoiceTotals(draftItems, gstPct, tdsPct, retPct)

    fun buildDraftRecord(): InvoiceRecord = InvoiceRecord(
        no = invNo.ifBlank { "DRAFT" },
        date = invDate,
        party = party.ifBlank { "-" },
        partyAddress = partyAddress,
        project = project,
        poNo = poNo,
        description = invDescription,
        items = draftItems.toList(),
        gstPct = gstPct, tdsPct = tdsPct, retPct = retPct,
        subtotal = totals.subtotal, gstAmount = totals.gstAmount,
        tdsAmount = totals.tdsAmount, retentionAmount = totals.retentionAmount,
        netTotal = totals.netTotal, gstStatus = gstStatus,
        gstFiledDate = if (gstStatus == "filed") editingFiledDate.ifBlank { Formatters.todayIso() } else ""
    )

    fun resetForm() {
        editingId = null
        editingFiledDate = ""
        invNo = nextInvNo()
        invDate = Formatters.todayIso()
        party = ""
        partyAddress = ""
        project = ""
        poNo = ""
        invDescription = ""
        gstPctText = "18"
        tdsPctText = "0"
        retPctText = "0"
        gstStatus = "pending"
        itemDesc = ""
        itemQtyText = "1"
        itemRateText = "0"
        draftItems.clear()
    }

    pendingEdit?.let { inv ->
        TypedConfirmDialog(
            keyword = "EDIT",
            title = "Edit Invoice ${inv.no}",
            message = "Edit saved invoice ${inv.no} for ${inv.party}?",
            confirmLabel = "Unlock Edit",
            isDestructive = false,
            onConfirm = {
                editingId = inv.id
                editingFiledDate = inv.gstFiledDate
                invNo = inv.no
                invDate = inv.date
                party = inv.party
                partyAddress = inv.partyAddress
                project = inv.project
                poNo = inv.poNo
                invDescription = inv.description
                gstPctText = Formatters.qty(inv.gstPct)
                tdsPctText = Formatters.qty(inv.tdsPct)
                retPctText = Formatters.qty(inv.retPct)
                gstStatus = inv.gstStatus
                draftItems.clear()
                draftItems.addAll(inv.items)
                pendingEdit = null
            },
            onDismiss = { pendingEdit = null }
        )
    }

    pendingDelete?.let { inv ->
        TypedConfirmDialog(
            keyword = "DELETE",
            title = "Delete Invoice ${inv.no}",
            message = "Permanently delete invoice ${inv.no} for ${inv.party} (${Formatters.money(inv.netTotal)})?",
            confirmLabel = "Delete Invoice",
            isDestructive = true,
            onConfirm = {
                if (editingId == inv.id) resetForm()
                viewModel.deleteInvoice(inv.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }

    previewInvoice?.let { inv ->
        InvoicePreviewDialog(
            invoice = inv,
            data = data,
            onDismiss = { previewInvoice = null }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionCard(
                title = if (editingId == null) "Create Tax Invoice" else "Edit Invoice: $invNo",
                icon = Icons.Default.ReceiptLong,
                badgeColors = listOf(AmberWarning, AmberBright)
            ) {
                if (editingId != null) {
                    EditBanner("Editing saved invoice. Click Update Invoice to save.") { resetForm() }
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = invNo,
                            onValueChange = { invNo = it },
                            label = { Text("Invoice No") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("invoice_no_input")
                        )
                        DatePickerField(
                            label = "Date",
                            dateIso = invDate,
                            onDateSelected = { invDate = it },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = party,
                        onValueChange = { party = it },
                        label = { Text("Party / Client Name *") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("invoice_party_input")
                    )
                    OutlinedTextField(
                        value = partyAddress,
                        onValueChange = { partyAddress = it },
                        label = { Text("Party / Client Address") },
                        placeholder = { Text("e.g. Salt Lake Sector V, Kolkata - 700091") },
                        maxLines = 2,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("invoice_party_address_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = project,
                            onValueChange = { project = it },
                            label = { Text("Project Name") },
                            placeholder = { Text("e.g. Barasat Fiber Line") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = poNo,
                            onValueChange = { poNo = it },
                            label = { Text("PO No") },
                            placeholder = { Text("e.g. PO-2026-01") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("invoice_po_input")
                        )
                    }
                    OutlinedTextField(
                        value = invDescription,
                        onValueChange = { invDescription = it },
                        label = { Text("Description / Work Summary") },
                        placeholder = { Text("Optional invoice description or notes") },
                        maxLines = 2,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("invoice_description_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = gstPctText,
                            onValueChange = { gstPctText = it },
                            label = { Text("GST %") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = tdsPctText,
                            onValueChange = { tdsPctText = it },
                            label = { Text("TDS %") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = retPctText,
                            onValueChange = { retPctText = it },
                            label = { Text("Ret. %") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    DropdownSelector(
                        label = "GST Filing Status",
                        selectedText = if (gstStatus == "filed") "Filed (Auto-Fill Date)" else "Pending / Not Filed",
                        options = listOf("pending" to "Pending / Not Filed", "filed" to "Filed (Auto-Fill Date)"),
                        optionLabel = { it.second },
                        onSelect = { gstStatus = it.first }
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("Add Line Item (KM / CKM / MTR / etc.)", style = MaterialTheme.typography.titleSmall)

                    OutlinedTextField(
                        value = itemDesc,
                        onValueChange = { itemDesc = it },
                        label = { Text("Item / Work Description") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("invoice_item_desc_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = itemQtyText,
                            onValueChange = { itemQtyText = it },
                            label = { Text("Qty") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        DropdownSelector(
                            label = "Unit",
                            selectedText = itemUnit,
                            options = INVOICE_UNITS,
                            optionLabel = { it },
                            onSelect = { itemUnit = it },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = itemRateText,
                            onValueChange = { itemRateText = it },
                            label = { Text("Rate (₹)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val qty = itemQtyText.toDoubleOrNull() ?: 0.0
                            val rate = itemRateText.toDoubleOrNull() ?: 0.0
                            if (itemDesc.isBlank() || qty <= 0.0) return@OutlinedButton
                            draftItems.add(InvoiceItem(itemDesc.trim(), qty, itemUnit, rate))
                            itemDesc = ""; itemQtyText = "1"; itemRateText = "0"
                        },
                        enabled = itemDesc.isNotBlank() && (itemQtyText.toDoubleOrNull() ?: 0.0) > 0.0,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("add_invoice_item_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Item Line")
                    }
                }
            }
        }

        // Live Tax Invoice Preview
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(2.dp, IndigoPrimary.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(data.profile.companyName, style = MaterialTheme.typography.titleMedium, color = IndigoPrimary)
                            Text("Party: ${party.ifBlank { "-" }} • Project: ${project.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (partyAddress.isNotBlank()) {
                                Text("Address: $partyAddress", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("No: $invNo • $invDate${if (poNo.isNotBlank()) " • PO: $poNo" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (invDescription.isNotBlank()) {
                                Text(invDescription, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        GstStatusPill(filed = gstStatus == "filed")
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = IndigoPrimary.copy(alpha = 0.35f))
                    if (draftItems.isEmpty()) {
                        Text("Add line items above to preview calculations.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        draftItems.forEachIndexed { idx, it ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${idx + 1}. ${it.desc}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                                    Text("${Formatters.qty(it.qty)} ${it.unit} × ${Formatters.money(it.rate)}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(Formatters.money(it.qty * it.rate), style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold))
                                IconButton(onClick = { draftItems.removeAt(idx) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove line", tint = RoseError, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    InvoiceTotalRow("Basic Amount (Income)", Formatters.money(totals.subtotal))
                    InvoiceTotalRow("GST (${Formatters.qty(gstPct)}%)", Formatters.money(totals.gstAmount))
                    InvoiceTotalRow("TDS (${Formatters.qty(tdsPct)}%)", "-${Formatters.money(totals.tdsAmount)}", RoseOnContainer)
                    InvoiceTotalRow("Retention (${Formatters.qty(retPct)}%)", "-${Formatters.money(totals.retentionAmount)}", RoseOnContainer)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(IndigoContainer)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Net Payable", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = IndigoPrimary)
                        Text(Formatters.money(totals.netTotal), style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.ExtraBold), color = IndigoPrimary)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (party.isBlank() || draftItems.isEmpty()) return@Button
                                val filedDate = if (gstStatus == "filed") editingFiledDate.ifBlank { Formatters.todayIso() } else ""
                                viewModel.saveInvoice(
                                    editingId, invNo, invDate, party, partyAddress, project, poNo, invDescription, draftItems.toList(),
                                    gstPct, tdsPct, retPct, gstStatus, filedDate
                                )
                                resetForm()
                            },
                            enabled = party.isNotBlank() && draftItems.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("save_invoice_button")
                        ) {
                            Text(if (editingId == null) "Save Invoice" else "Update Invoice")
                        }
                        OutlinedButton(
                            onClick = { previewInvoice = buildDraftRecord() },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp).testTag("preview_draft_invoice_button")
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = "Preview invoice", modifier = Modifier.size(18.dp))
                        }
                        OutlinedButton(
                            onClick = { PrintHelper.printInvoice(context, data.profile, buildDraftRecord()) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Default.Print, contentDescription = "Print draft invoice", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Saved invoices list
        item {
            SectionCard(title = "Saved Invoices (${data.invoices.size})") {
                if (data.invoices.isEmpty()) {
                    EmptyLedgerState(
                        title = "No saved invoices yet",
                        subtitle = "Create a tax invoice above to track GST filing status, TDS, and retention."
                    )
                }
            }
        }

        items(data.invoices, key = { it.id }) { inv ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().clickable { previewInvoice = inv }
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${inv.no} • ${inv.party}", style = MaterialTheme.typography.titleSmall)
                            if (inv.partyAddress.isNotBlank()) {
                                Text(
                                    inv.partyAddress,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            Text(
                                listOfNotNull(
                                    inv.date,
                                    inv.project.takeIf { it.isNotBlank() },
                                    inv.poNo.takeIf { it.isNotBlank() }?.let { "PO: $it" }
                                ).joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (inv.description.isNotBlank()) {
                                Text(
                                    inv.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                        BoxClickablePill(filed = inv.gstStatus == "filed") {
                            viewModel.toggleInvoiceGst(inv)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Basic ${Formatters.money(inv.subtotal)} • GST ${Formatters.money(inv.gstAmount)} • TDS ${Formatters.money(inv.tdsAmount)} • Ret ${Formatters.money(inv.retentionAmount)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Net ${Formatters.money(inv.netTotal)}",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                            color = EmeraldOnContainer
                        )
                        Row {
                            IconButton(onClick = { previewInvoice = inv }) {
                                Icon(Icons.Default.Visibility, contentDescription = "Preview invoice", tint = IndigoPrimary, modifier = Modifier.size(19.dp))
                            }
                            IconButton(onClick = { PrintHelper.printInvoice(context, data.profile, inv) }) {
                                Icon(Icons.Default.Print, contentDescription = "Print invoice", tint = TealAccent, modifier = Modifier.size(19.dp))
                            }
                            IconButton(onClick = { pendingEdit = inv }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit invoice", tint = IndigoPrimary, modifier = Modifier.size(19.dp))
                            }
                            IconButton(onClick = { pendingDelete = inv }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete invoice", tint = RoseError, modifier = Modifier.size(19.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InvoiceTotalRow(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.SemiBold), color = color)
    }
}

@Composable
private fun BoxClickablePill(filed: Boolean, onClick: () -> Unit) {
    androidx.compose.foundation.layout.Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        GstStatusPill(filed = filed)
    }
}
