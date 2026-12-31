package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StaffMember
import com.example.data.StaffMetrics
import com.example.ui.components.DatePickerField
import com.example.ui.components.DropdownSelector
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.OwnerBadge
import com.example.ui.components.SectionCard
import com.example.ui.components.StaffAvatarChip
import com.example.ui.components.StaffProfileDialog
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.RoseContainer
import com.example.ui.theme.RoseOnContainer
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TealBright
import com.example.util.Formatters
import com.example.util.PrintHelper
import com.example.viewmodel.BusinessUiData
import com.example.viewmodel.BusinessViewModel

@Composable
fun AttendanceScreen(
    data: BusinessUiData,
    viewModel: BusinessViewModel,
    modifier: Modifier = Modifier,
    onPayStaff: ((StaffMember) -> Unit)? = null
) {
    val context = LocalContext.current
    val metricsMap = remember(data.staff, data.suppliers, data.payments, data.attendance) { data.staffMetricsMap() }
    var selectedProfileStaff by remember { mutableStateOf<StaffMember?>(null) }
    var viewMode by remember { mutableStateOf("daily") } // daily, monthly, yearly
    var dateIso by remember { mutableStateOf(Formatters.todayIso()) }
    var groupFilter by remember { mutableStateOf("all") }
    var selectedStaffId by remember { mutableStateOf("") }
    var yearlyLandscape by remember { mutableStateOf(false) }

    val groupOptions = remember(data.suppliers) {
        listOf("all" to "All Groups", "own" to "Own Staff") + data.suppliers.map { it.id to "Supplier: ${it.name}" }
    }
    val filteredStaff = remember(data.staff, groupFilter) {
        if (groupFilter == "all") data.staff
        else data.staff.filter { it.ownerId.ifBlank { "own" } == groupFilter }
    }
    val activeStaff = filteredStaff.find { it.id == selectedStaffId } ?: filteredStaff.firstOrNull()
    val (year, month) = remember(dateIso) { Formatters.parseYearMonth(dateIso) }

    selectedProfileStaff?.let { st ->
        val m = metricsMap[st.id] ?: StaffMetrics(0.0, rate = st.rate, earned = 0.0, paid = 0.0, due = 0.0)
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
                title = "Attendance Calendar",
                icon = Icons.Default.CalendarMonth,
                badgeColors = listOf(IndigoPrimary, TealBright),
                trailing = {
                    if (viewMode != "daily" && activeStaff != null) {
                        OutlinedButton(
                            onClick = {
                                if (viewMode == "monthly") {
                                    PrintHelper.printMonthlyAttendance(context, data.profile, year, month, filteredStaff, data.attendance)
                                } else {
                                    PrintHelper.printYearlyAttendance(context, data.profile, year, activeStaff, data.attendance, yearlyLandscape)
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("A4", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val modes = listOf("daily" to "Daily", "monthly" to "Monthly", "yearly" to "Yearly")
                    modes.forEachIndexed { idx, (key, label) ->
                        SegmentedButton(
                            selected = viewMode == key,
                            onClick = { viewMode = key },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = modes.size),
                            modifier = Modifier.testTag("att_mode_$key")
                        ) { Text(label, maxLines = 1) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                DatePickerField(label = "Select Date / Month / Year", dateIso = dateIso, onDateSelected = { dateIso = it })
                Spacer(Modifier.height(10.dp))
                DropdownSelector(
                    label = "Staff Group",
                    selectedText = groupOptions.find { it.first == groupFilter }?.second ?: "All Groups",
                    options = groupOptions,
                    optionLabel = { it.second },
                    onSelect = { groupFilter = it.first; selectedStaffId = "" }
                )
                if (viewMode == "yearly" && filteredStaff.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    DropdownSelector(
                        label = "Select Staff (Yearly Grid)",
                        selectedText = activeStaff?.name ?: "",
                        options = filteredStaff,
                        optionLabel = { "${it.name} (${data.ownerName(it.ownerId)})" },
                        onSelect = { selectedStaffId = it.id }
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !yearlyLandscape,
                            onClick = { yearlyLandscape = false },
                            label = { Text("A4 Portrait (4×3)") }
                        )
                        FilterChip(
                            selected = yearlyLandscape,
                            onClick = { yearlyLandscape = true },
                            label = { Text("A4 Landscape") }
                        )
                    }
                }
            }
        }

        if (filteredStaff.isEmpty()) {
            item {
                EmptyLedgerState("No staff in this group", "Add staff members in the Staff tab to begin marking attendance.")
            }
        } else if (viewMode == "daily") {
            items(filteredStaff, key = { it.id }) { s ->
                val status = data.attendance["${dateIso}_${s.id}"].orEmpty()
                val m = metricsMap[s.id] ?: StaffMetrics(0.0, rate = data.effectiveRate(s), earned = 0.0, paid = 0.0, due = 0.0)
                DailyAttendanceCard(
                    staff = s,
                    metrics = m,
                    groupName = data.ownerName(s.ownerId),
                    isSupplier = data.isSupplierStaff(s.ownerId),
                    dateIso = dateIso,
                    status = status,
                    onProfileClick = { selectedProfileStaff = s },
                    onMark = { viewModel.setAttendance(dateIso, s.id, it) }
                )
            }
        } else if (viewMode == "monthly") {
            item {
                MonthlySheetCard(
                    year = year,
                    month = month,
                    staffList = filteredStaff,
                    data = data,
                    attendance = data.attendance,
                    onProfileClick = { selectedProfileStaff = it },
                    onCycle = { ds, staffId -> viewModel.cycleAttendance(ds, staffId) },
                    onFillMonSatP = { viewModel.fillMonthPresent(year, month, filteredStaff) }
                )
            }
        } else if (activeStaff != null) {
            item {
                YearlyCalendarSection(
                    year = year,
                    staff = activeStaff,
                    rate = data.effectiveRate(activeStaff),
                    attendance = data.attendance,
                    onProfileClick = { selectedProfileStaff = activeStaff },
                    onCycle = { ds -> viewModel.cycleAttendance(ds, activeStaff.id) }
                )
            }
        }
    }
}

@Composable
private fun DailyAttendanceCard(
    staff: StaffMember,
    metrics: StaffMetrics,
    groupName: String,
    isSupplier: Boolean,
    dateIso: String,
    status: String,
    onProfileClick: () -> Unit,
    onMark: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onProfileClick),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    StaffAvatarChip(staff.name, isSupplier)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OwnerBadge(groupName, isSupplier)
                        Text(dateIso, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                when (status) {
                    "P" -> StatusPill("Present", EmeraldContainer, EmeraldOnContainer)
                    "HD" -> StatusPill("Half-Day", AmberContainer, AmberOnContainer)
                    "A" -> StatusPill("Absent", RoseContainer, RoseOnContainer)
                    "L" -> StatusPill("Leave", AmberContainer, AmberOnContainer)
                    else -> StatusPill("Unmarked", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "P:${metrics.presentDays} HD:${metrics.halfDays} A:${metrics.absentDays} • Rate ${Formatters.money(metrics.rate)} • Auto Earned ${Formatters.money(metrics.earned)}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MarkChip("P", "Present", status == "P", EmeraldContainer, EmeraldOnContainer) { onMark("P") }
                MarkChip("HD", "Half-Day", status == "HD", AmberContainer, AmberOnContainer) { onMark("HD") }
                MarkChip("A", "Absent", status == "A", RoseContainer, RoseOnContainer) { onMark("A") }
                MarkChip("L", "Leave", status == "L", AmberContainer, AmberOnContainer) { onMark("L") }
                MarkChip("Clear", "Clear", false, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant) { onMark("") }
            }
        }
    }
}

@Composable
private fun MarkChip(label: String, desc: String, selected: Boolean, bg: Color, fg: Color, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)) },
        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = bg, selectedLabelColor = fg)
    )
}

@Composable
private fun MonthlySheetCard(
    year: Int,
    month: Int,
    staffList: List<StaffMember>,
    data: BusinessUiData,
    attendance: Map<String, String>,
    onProfileClick: (StaffMember) -> Unit,
    onCycle: (String, String) -> Unit,
    onFillMonSatP: () -> Unit
) {
    val dim = Formatters.daysInMonth(year, month)
    val hScroll = rememberScrollState()
    SectionCard(
        title = "${Formatters.monthShortName(month)} $year Sheet",
        trailing = {
            OutlinedButton(
                onClick = onFillMonSatP,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.testTag("fill_month_present_button")
            ) {
                Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp), tint = TealAccent)
                Spacer(Modifier.width(4.dp))
                Text("Fill P", style = MaterialTheme.typography.labelLarge)
            }
        }
    ) {
        Text(
            "Tap any cell to cycle P → HD → A → L → Clear. Tap a name to open profile.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        Column(modifier = Modifier.horizontalScroll(hScroll)) {
            // Header row
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Name",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.width(120.dp).padding(horizontal = 4.dp)
                )
                for (d in 1..dim) {
                    val isSun = Formatters.dayOfWeek(year, month, d) == 0
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .background(if (isSun) AmberContainer else MaterialTheme.colorScheme.surfaceVariant)
                            .padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("$d", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = if (isSun) AmberOnContainer else MaterialTheme.colorScheme.onSurface)
                            Text(Formatters.dayShortName(Formatters.dayOfWeek(year, month, d)).take(1), fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Text("P", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.Center, modifier = Modifier.width(34.dp), color = EmeraldOnContainer)
                Text("HD", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.Center, modifier = Modifier.width(34.dp), color = AmberOnContainer)
                Text("A", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.Center, modifier = Modifier.width(34.dp), color = RoseOnContainer)
                Text("Earned", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.End, modifier = Modifier.width(74.dp), color = IndigoPrimary)
            }
            Spacer(Modifier.height(4.dp))
            staffList.forEach { s ->
                var pCount = 0; var hdCount = 0; var aCount = 0
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(vertical = 2.dp)
                ) {
                    Text(
                        s.name,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .width(120.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onProfileClick(s) }
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        color = IndigoPrimary
                    )
                    for (d in 1..dim) {
                        val ds = Formatters.dateIso(year, month, d)
                        val st = attendance["${ds}_${s.id}"].orEmpty()
                        when (st) {
                            "P" -> pCount++
                            "HD" -> hdCount++
                            "A" -> aCount++
                        }
                        val isSun = Formatters.dayOfWeek(year, month, d) == 0
                        val bg = when (st) {
                            "P" -> EmeraldContainer
                            "HD" -> AmberContainer
                            "A" -> RoseContainer
                            "L" -> AmberContainer.copy(alpha = 0.7f)
                            else -> if (isSun) AmberContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surface
                        }
                        val fg = when (st) {
                            "P" -> EmeraldOnContainer
                            "HD" -> AmberOnContainer
                            "A" -> RoseOnContainer
                            "L" -> AmberOnContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .width(40.dp)
                                .height(36.dp)
                                .padding(2.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(bg)
                                .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
                                .clickable { onCycle(ds, s.id) }
                        ) {
                            Text(st.ifEmpty { "·" }, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = fg)
                        }
                    }
                    val monthEarned = (pCount + hdCount * 0.5) * data.effectiveRate(s)
                    Text("$pCount", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold), textAlign = TextAlign.Center, modifier = Modifier.width(34.dp), color = EmeraldOnContainer)
                    Text("$hdCount", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold), textAlign = TextAlign.Center, modifier = Modifier.width(34.dp), color = AmberOnContainer)
                    Text("$aCount", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold), textAlign = TextAlign.Center, modifier = Modifier.width(34.dp), color = RoseOnContainer)
                    Text(Formatters.money(monthEarned), style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold), textAlign = TextAlign.End, modifier = Modifier.width(74.dp), color = IndigoPrimary)
                }
            }
        }
    }
}

@Composable
private fun YearlyCalendarSection(
    year: Int,
    staff: StaffMember,
    rate: Double,
    attendance: Map<String, String>,
    onProfileClick: () -> Unit,
    onCycle: (String) -> Unit
) {
    val dows = listOf("S", "M", "T", "W", "T", "F", "S")
    var totalP = 0; var totalHd = 0; var totalA = 0; var totalL = 0
    for (m in 1..12) {
        val dim = Formatters.daysInMonth(year, m)
        for (d in 1..dim) {
            when (attendance["${Formatters.dateIso(year, m, d)}_${staff.id}"].orEmpty()) {
                "P" -> totalP++; "HD" -> totalHd++; "A" -> totalA++; "L" -> totalL++
            }
        }
    }
    val yearEarned = (totalP + totalHd * 0.5) * rate

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionCard(title = "${staff.name} • $year Totals") {
            Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onProfileClick), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    StatusPill("P: $totalP", EmeraldContainer, EmeraldOnContainer)
                    StatusPill("HD: $totalHd", AmberContainer, AmberOnContainer)
                    StatusPill("A: $totalA", RoseContainer, RoseOnContainer)
                    StatusPill("L: $totalL", AmberContainer, AmberOnContainer)
                }
                Text(
                    "Auto Rate Calc: ${Formatters.qty(totalP + totalHd * 0.5)} days × ${Formatters.money(rate)} = ${Formatters.money(yearEarned)} (Tap for profile)",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                    color = IndigoPrimary
                )
            }
        }
        (1..12).forEach { m ->
            val dim = Formatters.daysInMonth(year, m)
            val firstDow = Formatters.dayOfWeek(year, m, 1)
            var mp = 0; var mhd = 0; var ma = 0; var ml = 0
            for (d in 1..dim) {
                when (attendance["${Formatters.dateIso(year, m, d)}_${staff.id}"].orEmpty()) {
                    "P" -> mp++; "HD" -> mhd++; "A" -> ma++; "L" -> ml++
                }
            }
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${Formatters.monthShortName(m)} $year", style = MaterialTheme.typography.titleSmall, color = IndigoPrimary)
                        Text("P:$mp HD:$mhd A:$ma L:$ml", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        dows.forEach { w ->
                            Text(w, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    val totalCells = firstDow + dim
                    val rows = (totalCells + 6) / 7
                    for (r in 0 until rows) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            for (c in 0 until 7) {
                                val cellIdx = r * 7 + c
                                val day = cellIdx - firstDow + 1
                                if (day in 1..dim) {
                                    val ds = Formatters.dateIso(year, m, day)
                                    val st = attendance["${ds}_${staff.id}"].orEmpty()
                                    val bg = when (st) {
                                        "P" -> EmeraldContainer
                                        "HD" -> AmberContainer
                                        "A" -> RoseContainer
                                        "L" -> AmberContainer.copy(alpha = 0.7f)
                                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                    }
                                    val fg = when (st) {
                                        "P" -> EmeraldOnContainer
                                        "HD" -> AmberOnContainer
                                        "A" -> RoseOnContainer
                                        "L" -> AmberOnContainer
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .padding(vertical = 2.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(bg)
                                            .clickable { onCycle(ds) }
                                            .padding(vertical = 4.dp)
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("$day", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = fg)
                                            Text(st.ifEmpty { "·" }, fontSize = 8.sp, color = fg)
                                        }
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
