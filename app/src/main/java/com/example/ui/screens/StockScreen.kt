package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.data.STOCK_UNITS
import com.example.data.StockDispatch
import com.example.data.StockItem
import com.example.ui.components.DatePickerField
import com.example.ui.components.DropdownSelector
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.SearchInputBar
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.TypedConfirmDialog
import com.example.ui.theme.AmberBright
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.AmberWarning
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
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TealBright
import com.example.ui.theme.TealContainer
import com.example.ui.theme.TealOnContainer
import com.example.ui.theme.VioletAccent
import com.example.ui.theme.VioletContainer
import com.example.ui.theme.VioletOnContainer
import com.example.util.Formatters
import com.example.util.PrintHelper
import com.example.viewmodel.BusinessUiData
import com.example.viewmodel.BusinessViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StockScreen(
    data: BusinessUiData,
    viewModel: BusinessViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val knownLocations = remember(data.stockItems, data.dispatches) { data.allKnownStockLocations() }
    val locationSummaries = remember(data.stockItems, data.dispatches) { data.locationInventorySummaries() }
    val itemLocationsMap = remember(data.stockItems, data.dispatches) {
        data.stockItems.associate { it.id to data.stockLocationsForItem(it) }
    }

    var stkName by remember { mutableStateOf("") }
    var stkUnit by remember { mutableStateOf("pcs") }
    var stkQtyText by remember { mutableStateOf("0") }
    var stkMainLoc by remember { mutableStateOf("Main Store") }

    var dspDate by remember { mutableStateOf(Formatters.todayIso()) }
    var selectedItemId by remember { mutableStateOf("") }
    var dspFromLoc by remember { mutableStateOf("Main Store") }
    var dspQtyText by remember { mutableStateOf("") }
    var dspToLoc by remember { mutableStateOf("") }
    var dspProject by remember { mutableStateOf("") }
    var dspNote by remember { mutableStateOf("") }

    var locFilterMode by remember { mutableStateOf("all") } // "all", "main", "other"
    var locSearch by remember { mutableStateOf("") }

    var pendingDeleteItem by remember { mutableStateOf<StockItem?>(null) }
    var pendingDeleteDispatch by remember { mutableStateOf<StockDispatch?>(null) }

    val activeItem = data.stockItems.find { it.id == selectedItemId } ?: data.stockItems.firstOrNull()
    val activeItemLocations = activeItem?.let { itemLocationsMap[it.id].orEmpty() }.orEmpty()

    LaunchedEffect(activeItem?.id) {
        if (activeItem != null) {
            val stillExists = activeItemLocations.any { it.location.equals(dspFromLoc, ignoreCase = true) }
            if (!stillExists || dspFromLoc.isBlank()) {
                dspFromLoc = activeItem.mainLoc.ifBlank { "Main Store" }
            }
        }
    }

    val fromEntry = activeItemLocations.find { it.location.equals(dspFromLoc, ignoreCase = true) }
    val availableAtFrom = fromEntry?.qty ?: 0.0
    val parsedQty = dspQtyText.toDoubleOrNull() ?: 0.0
    val isSameLocation = dspFromLoc.trim().equals(dspToLoc.trim(), ignoreCase = true) && dspToLoc.isNotBlank()
    val exceedsAvailable = activeItem != null && parsedQty > availableAtFrom + 0.0001

    val mainLocationCount = locationSummaries.count { it.isMainLocation }
    val otherLocationCount = locationSummaries.count { !it.isMainLocation }
    val filteredLocations = remember(locationSummaries, locFilterMode, locSearch) {
        val q = locSearch.trim().lowercase()
        locationSummaries.filter { summary ->
            val modeMatch = when (locFilterMode) {
                "main" -> summary.isMainLocation
                "other" -> !summary.isMainLocation
                else -> true
            }
            val searchMatch = q.isEmpty() ||
                summary.location.lowercase().contains(q) ||
                summary.items.any { it.itemName.lowercase().contains(q) }
            modeMatch && searchMatch
        }
    }

    pendingDeleteItem?.let { item ->
        TypedConfirmDialog(
            keyword = "DELETE",
            title = "Delete Stock Item",
            message = "Permanently delete stock item ${item.name} and its transfer history?",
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
            title = "Delete Transfer Record",
            message = "Permanently delete transfer of ${Formatters.qty(d.qty)} ${d.itemName} (${d.fromLoc} → ${d.toLoc}, ${d.date})?",
            confirmLabel = "Delete Transfer",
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
        // Overview strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StockMiniStat("Items", data.stockItems.size.toString(), IndigoContainer, IndigoOnContainer, Modifier.weight(1f))
                StockMiniStat("Main Loc", mainLocationCount.toString(), EmeraldContainer, EmeraldOnContainer, Modifier.weight(1f))
                StockMiniStat("Other Sites", otherLocationCount.toString(), AmberContainer, AmberOnContainer, Modifier.weight(1f))
            }
        }

        // Add stock item
        item {
            SectionCard(
                title = "Add Stock Item (Main Location)",
                icon = Icons.Default.Inventory2,
                badgeColors = listOf(EmeraldSuccess, TealBright),
                trailing = {
                    OutlinedButton(
                        onClick = { PrintHelper.printStockReport(context, data.profile, data.stockItems, data.dispatches) },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("print_stock_button")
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

        // Transfer / Dispatch: Main <-> Other Site <-> Other Location
        item {
            SectionCard(
                title = "Transfer Stock (Main ↔ Other Site)",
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
                            onSelect = { item ->
                                selectedItemId = item.id
                                dspFromLoc = item.mainLoc.ifBlank { "Main Store" }
                            }
                        )
                        if (activeItemLocations.isNotEmpty()) {
                            DropdownSelector(
                                label = "From Location (Main / Site) *",
                                selectedText = "$dspFromLoc (${Formatters.qty(availableAtFrom)} ${activeItem?.unit.orEmpty()})",
                                options = activeItemLocations,
                                optionLabel = { loc ->
                                    val tag = if (loc.isMain) "MAIN" else "SITE"
                                    "${loc.location} [$tag] — ${Formatters.qty(loc.qty)} ${activeItem?.unit.orEmpty()}"
                                },
                                onSelect = { dspFromLoc = it.location },
                                modifier = Modifier.testTag("dispatch_from_loc_selector")
                            )
                        }
                    } else {
                        Text("Add a stock item above first.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = dspQtyText,
                            onValueChange = { dspQtyText = it },
                            label = { Text("Transfer Qty *") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("dispatch_qty_input")
                        )
                        OutlinedTextField(
                            value = dspToLoc,
                            onValueChange = { dspToLoc = it },
                            label = { Text("To Site / Location *") },
                            placeholder = { Text("Barasat Site") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("dispatch_to_loc_input")
                        )
                    }
                    val targetSuggestions = knownLocations.filterNot { it.equals(dspFromLoc.trim(), ignoreCase = true) }
                    if (targetSuggestions.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            targetSuggestions.forEach { loc ->
                                SuggestionChip(
                                    onClick = { dspToLoc = loc },
                                    label = { Text(loc, maxLines = 1) }
                                )
                            }
                        }
                    }
                    if (isSameLocation) {
                        Text(
                            "From and To location cannot be the same.",
                            style = MaterialTheme.typography.labelSmall,
                            color = RoseError
                        )
                    } else if (exceedsAvailable && activeItem != null) {
                        Text(
                            "Note: Only ${Formatters.qty(availableAtFrom)} ${activeItem.unit} available at $dspFromLoc.",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberOnContainer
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
                            if (parsedQty <= 0.0 || dspToLoc.isBlank() || isSameLocation) return@Button
                            viewModel.addDispatch(dspDate, item, parsedQty, dspFromLoc, dspToLoc, dspProject, dspNote)
                            dspQtyText = ""; dspToLoc = ""; dspNote = ""
                        },
                        enabled = activeItem != null && parsedQty > 0.0 && dspToLoc.isNotBlank() && !isSameLocation,
                        colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_dispatch_button")
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Transfer")
                    }
                }
            }
        }

        // Location-Wise Stock Summary (Main Store & Every Other Site)
        item {
            SectionCard(
                title = "Location-Wise Stock (${locationSummaries.size})",
                icon = Icons.Default.LocationOn,
                badgeColors = listOf(IndigoPrimary, VioletAccent)
            ) {
                if (locationSummaries.isEmpty()) {
                    EmptyLedgerState(
                        title = "No location stock yet",
                        subtitle = "Add stock items and transfer them to sites to see exact counts per location."
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SearchInputBar(
                            query = locSearch,
                            onQueryChange = { locSearch = it },
                            placeholder = "Filter site, location, or item...",
                            testTag = "stock_location_search"
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = locFilterMode == "all",
                                onClick = { locFilterMode = "all" },
                                label = { Text("All (${locationSummaries.size})") }
                            )
                            FilterChip(
                                selected = locFilterMode == "main",
                                onClick = { locFilterMode = "main" },
                                label = { Text("Main ($mainLocationCount)") }
                            )
                            FilterChip(
                                selected = locFilterMode == "other",
                                onClick = { locFilterMode = "other" },
                                label = { Text("Other Sites ($otherLocationCount)") }
                            )
                        }
                        if (filteredLocations.isEmpty()) {
                            Text(
                                "No locations match your filter.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            filteredLocations.forEach { summary ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (summary.isMainLocation) IndigoContainer.copy(alpha = 0.45f) else TealContainer.copy(alpha = 0.45f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (summary.isMainLocation) IndigoPrimary.copy(alpha = 0.25f) else TealAccent.copy(alpha = 0.3f)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(
                                                    if (summary.isMainLocation) Icons.Default.Warehouse else Icons.Default.LocationOn,
                                                    contentDescription = null,
                                                    tint = if (summary.isMainLocation) IndigoPrimary else TealOnContainer,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    summary.location,
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                                )
                                            }
                                            StatusPill(
                                                text = if (summary.isMainLocation) "MAIN • ${summary.items.size} items" else "SITE • ${summary.items.size} items",
                                                backgroundColor = if (summary.isMainLocation) IndigoContainer else AmberContainer,
                                                contentColor = if (summary.isMainLocation) IndigoOnContainer else AmberOnContainer
                                            )
                                        }
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        summary.items.forEach { li ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(li.itemName, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                                Text(
                                                    "${Formatters.qty(li.qty)} ${li.unit}",
                                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                                                    color = when {
                                                        li.qty < -0.0001 -> RoseOnContainer
                                                        li.qty <= 0.0001 -> MaterialTheme.colorScheme.onSurfaceVariant
                                                        li.isMainForItem -> IndigoOnContainer
                                                        else -> TealOnContainer
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Item-wise live breakdown showing Main + every Other Site
        item {
            SectionCard(title = "Item-Wise Stock Breakdown (${data.stockItems.size})") {
                if (data.stockItems.isEmpty()) {
                    EmptyLedgerState("No stock items added", "Add inventory items to track main store vs site transfers.")
                }
            }
        }

        items(data.stockItems, key = { it.id }) { item ->
            val locs = itemLocationsMap[item.id].orEmpty()
            val mainQty = locs.find { it.isMain }?.qty ?: 0.0
            val otherQty = locs.filterNot { it.isMain }.sumOf { it.qty }
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Text(
                                "Total ${Formatters.qty(item.qty)} ${item.unit} • Main: ${Formatters.qty(mainQty)} • Other Sites: ${Formatters.qty(otherQty)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    selectedItemId = item.id
                                    dspFromLoc = item.mainLoc.ifBlank { "Main Store" }
                                }
                            ) {
                                Icon(Icons.Default.SwapHoriz, contentDescription = "Select for transfer", tint = TealAccent, modifier = Modifier.size(20.dp))
                            }
                            IconButton(onClick = { pendingDeleteItem = item }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete stock item", tint = RoseError, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        locs.forEach { loc ->
                            val (bg, fg) = when {
                                loc.qty < -0.0001 -> RoseContainer to RoseOnContainer
                                loc.isMain -> EmeraldContainer to EmeraldOnContainer
                                loc.qty <= 0.0001 -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                                else -> VioletContainer to VioletOnContainer
                            }
                            StatusPill(
                                text = "${loc.location}: ${Formatters.qty(loc.qty)} ${item.unit}",
                                backgroundColor = bg,
                                contentColor = fg
                            )
                        }
                    }
                }
            }
        }

        if (data.dispatches.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    "Transfer History (${data.dispatches.size})",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            items(data.dispatches, key = { it.id }) { d ->
                val srcItem = data.stockItems.find { it.id == d.itemId }
                val mainName = srcItem?.mainLoc?.trim().orEmpty()
                val moveType = when {
                    mainName.isNotBlank() && d.fromLoc.equals(mainName, ignoreCase = true) -> "MAIN → SITE"
                    mainName.isNotBlank() && d.toLoc.equals(mainName, ignoreCase = true) -> "SITE → MAIN"
                    else -> "SITE → SITE"
                }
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
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(d.itemName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                StatusPill(
                                    text = moveType,
                                    backgroundColor = if (moveType == "SITE → SITE") VioletContainer else if (moveType == "SITE → MAIN") EmeraldContainer else AmberContainer,
                                    contentColor = if (moveType == "SITE → SITE") VioletOnContainer else if (moveType == "SITE → MAIN") EmeraldOnContainer else AmberOnContainer
                                )
                            }
                            Text(
                                "${d.fromLoc} → ${d.toLoc}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = TealOnContainer
                            )
                            Text(
                                listOfNotNull(d.date, d.project.takeIf { it.isNotBlank() }, d.note.takeIf { it.isNotBlank() }).joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${Formatters.qty(d.qty)} ${srcItem?.unit.orEmpty()}",
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold)
                            )
                            IconButton(onClick = { pendingDeleteDispatch = d }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete transfer", tint = RoseError, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StockMiniStat(
    label: String,
    value: String,
    bg: androidx.compose.ui.graphics.Color,
    fg: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.ExtraBold), color = fg)
        Text(label, style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.85f))
    }
}
