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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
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
import com.example.data.STOCK_UNITS
import com.example.data.StockDispatch
import com.example.data.StockItem
import com.example.ui.components.DatePickerField
import com.example.ui.components.DropdownSelector
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.TypedConfirmDialog
import com.example.ui.theme.AmberBright
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.RoseContainer
import com.example.ui.theme.RoseError
import com.example.ui.theme.RoseOnContainer
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TealBright
import com.example.util.Formatters
import com.example.util.PrintHelper
import com.example.viewmodel.BusinessUiData
import com.example.viewmodel.BusinessViewModel

@Composable
fun StockScreen(
    data: BusinessUiData,
    viewModel: BusinessViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val dispatchedMap = remember(data.dispatches) { data.stockDispatchedMap() }

    var stkName by remember { mutableStateOf("") }
    var stkUnit by remember { mutableStateOf("pcs") }
    var stkQtyText by remember { mutableStateOf("0") }
    var stkMainLoc by remember { mutableStateOf("Main Store") }

    var dspDate by remember { mutableStateOf(Formatters.todayIso()) }
    var selectedItemId by remember { mutableStateOf("") }
    var dspQtyText by remember { mutableStateOf("") }
    var dspToLoc by remember { mutableStateOf("") }
    var dspProject by remember { mutableStateOf("") }
    var dspNote by remember { mutableStateOf("") }
    var pendingDeleteItem by remember { mutableStateOf<StockItem?>(null) }
    var pendingDeleteDispatch by remember { mutableStateOf<StockDispatch?>(null) }

    val activeItem = data.stockItems.find { it.id == selectedItemId } ?: data.stockItems.firstOrNull()

    pendingDeleteItem?.let { item ->
        TypedConfirmDialog(
            keyword = "DELETE",
            title = "Delete Stock Item",
            message = "Permanently delete stock item ${item.name}?",
            confirmLabel = "Delete Item",
            isDestructive = true,
            onConfirm = {
                viewModel.deleteStockItem(item.id)
                pendingDeleteItem = null
            },
            onDismiss = { pendingDeleteItem = null }
        )
    }

    pendingDeleteDispatch?.let { d ->
        TypedConfirmDialog(
            keyword = "DELETE",
            title = "Delete Dispatch Record",
            message = "Permanently delete dispatch of ${Formatters.qty(d.qty)} ${d.itemName} to ${d.toLoc} (${d.date})?",
            confirmLabel = "Delete Dispatch",
            isDestructive = true,
            onConfirm = {
                viewModel.deleteDispatch(d.id)
                pendingDeleteDispatch = null
            },
            onDismiss = { pendingDeleteDispatch = null }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionCard(
                title = "Add Stock Item (Main Location)",
                icon = Icons.Default.Inventory2,
                badgeColors = listOf(EmeraldSuccess, TealBright),
                trailing = {
                    OutlinedButton(
                        onClick = { PrintHelper.printStockReport(context, data.profile, data.stockItems, data.dispatches) },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Print", style = MaterialTheme.typography.labelLarge)
                    }
                }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = stkName,
                        onValueChange = { stkName = it },
                        label = { Text("Item Name *") },
                        placeholder = { Text("e.g. OFC Cable, HDPE Pipe") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("stock_name_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DropdownSelector(
                            label = "Unit",
                            selectedText = stkUnit,
                            options = STOCK_UNITS,
                            optionLabel = { it },
                            onSelect = { stkUnit = it },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = stkQtyText,
                            onValueChange = { stkQtyText = it },
                            label = { Text("Opening Qty") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = stkMainLoc,
                        onValueChange = { stkMainLoc = it },
                        label = { Text("Main Location *") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (stkName.isBlank()) return@Button
                            viewModel.addStockItem(stkName, stkUnit, stkQtyText.toDoubleOrNull() ?: 0.0, stkMainLoc)
                            stkName = ""; stkQtyText = "0"; stkMainLoc = "Main Store"
                        },
                        enabled = stkName.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("add_stock_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Stock Item")
                    }
                }
            }
        }

        item {
            SectionCard(
                title = "Dispatch Stock (Main → Site)",
                icon = Icons.Default.LocalShipping,
                badgeColors = listOf(AmberWarning, AmberBright)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    DatePickerField(label = "Date", dateIso = dspDate, onDateSelected = { dspDate = it })
                    if (data.stockItems.isNotEmpty()) {
                        DropdownSelector(
                            label = "Select Stock Item *",
                            selectedText = activeItem?.let { "${it.name} (${it.unit})" } ?: "Select item",
                            options = data.stockItems,
                            optionLabel = { "${it.name} (${it.unit})" },
                            onSelect = { selectedItemId = it.id }
                        )
                    } else {
                        Text("Add a stock item above first.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = dspQtyText,
                            onValueChange = { dspQtyText = it },
                            label = { Text("Dispatch Qty *") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = dspToLoc,
                            onValueChange = { dspToLoc = it },
                            label = { Text("To Site *") },
                            placeholder = { Text("Barasat Site") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = dspProject,
                            onValueChange = { dspProject = it },
                            label = { Text("Project") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = dspNote,
                            onValueChange = { dspNote = it },
                            label = { Text("Receiver / Vehicle") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Button(
                        onClick = {
                            val item = activeItem ?: return@Button
                            val q = dspQtyText.toDoubleOrNull() ?: 0.0
                            if (q <= 0.0 || dspToLoc.isBlank()) return@Button
                            viewModel.addDispatch(dspDate, item, q, dspToLoc, dspProject, dspNote)
                            dspQtyText = ""; dspToLoc = ""; dspNote = ""
                        },
                        enabled = activeItem != null && (dspQtyText.toDoubleOrNull() ?: 0.0) > 0.0 && dspToLoc.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_dispatch_button")
                    ) {
                        Text("Save Dispatch")
                    }
                }
            }
        }

        item {
            SectionCard(title = "Live Stock Balance (${data.stockItems.size})") {
                if (data.stockItems.isEmpty()) {
                    EmptyLedgerState("No stock items added", "Add inventory items to track main store vs site dispatches.")
                }
            }
        }

        items(data.stockItems, key = { it.id }) { it ->
            val dispatched = dispatchedMap[it.id] ?: 0.0
            val balance = it.qty - dispatched
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(it.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${it.mainLoc} • Opening ${Formatters.qty(it.qty)} • Sent ${Formatters.qty(dispatched)} ${it.unit}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(
                            text = "${Formatters.qty(balance)} ${it.unit}",
                            backgroundColor = if (balance <= 0.0) RoseContainer else EmeraldContainer,
                            contentColor = if (balance <= 0.0) RoseOnContainer else EmeraldOnContainer
                        )
                        IconButton(onClick = { pendingDeleteItem = it }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete stock item", tint = RoseError, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        if (data.dispatches.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    "Dispatch History (${data.dispatches.size})",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            items(data.dispatches, key = { it.id }) { d ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${d.itemName} • ${d.fromLoc} → ${d.toLoc}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                listOfNotNull(d.date, d.project.takeIf { it.isNotBlank() }, d.note.takeIf { it.isNotBlank() }).joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                Formatters.qty(d.qty),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold)
                            )
                            IconButton(onClick = { pendingDeleteDispatch = d }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete dispatch", tint = RoseError, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
