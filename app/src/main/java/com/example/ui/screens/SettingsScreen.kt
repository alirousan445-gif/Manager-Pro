package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Laptop
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.auth.signOutUser
import com.example.ui.components.SectionCard
import com.example.ui.components.TypedConfirmDialog
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.PinkAccent
import com.example.ui.theme.RoseError
import com.example.ui.theme.TealAccent
import com.example.ui.theme.VioletAccent
import com.example.util.BackupExportHelper
import com.example.util.Formatters
import com.example.viewmodel.BusinessUiData
import com.example.viewmodel.BusinessViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun SettingsScreen(
    data: BusinessUiData,
    viewModel: BusinessViewModel,
    logoVersion: Int,
    defaultUserEmail: String = "",
    onBackupStatusChanged: () -> Unit = {},
    onSignedOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var companyName by remember(data.profile.companyName) { mutableStateOf(data.profile.companyName) }
    var phone by remember(data.profile.phone) { mutableStateOf(data.profile.phone) }
    var address by remember(data.profile.address) { mutableStateOf(data.profile.address) }
    var gstNo by remember(data.profile.gstNo) { mutableStateOf(data.profile.gstNo) }
    var panNo by remember(data.profile.panNo) { mutableStateOf(data.profile.panNo) }
    var description by remember(data.profile.description) { mutableStateOf(data.profile.description) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showEditCompanyConfirm by remember { mutableStateOf(false) }
    var manualJson by remember { mutableStateOf("") }

    var backupEmail by remember(context, defaultUserEmail) {
        mutableStateOf(BackupExportHelper.getBackupEmail(context, defaultUserEmail))
    }
    var dailyReminderOn by remember(context) {
        mutableStateOf(BackupExportHelper.isDailyReminderEnabled(context))
    }
    var lastBackupDate by remember(context) {
        mutableStateOf(BackupExportHelper.getLastBackupDate(context))
    }
    var lastBackupFormat by remember(context) {
        mutableStateOf(BackupExportHelper.getLastBackupFormat(context))
    }
    var isGeneratingBackup by remember { mutableStateOf(false) }
    val today = remember { Formatters.todayIso() }

    LaunchedEffect(data.profile) {
        companyName = data.profile.companyName
        phone = data.profile.phone
        address = data.profile.address
        gstNo = data.profile.gstNo
        panNo = data.profile.panNo
        description = data.profile.description
    }

    val logoFile = remember(logoVersion) { File(context.filesDir, "company_logo.jpg") }
    val ownerFile = remember(logoVersion) { File(context.filesDir, "owner_photo.jpg") }

    // Zero-permission Android Photo Picker (Google Play policy compliant)
    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    logoFile.outputStream().use { output -> input.copyTo(output) }
                }
                viewModel.notifyMediaChanged()
                Toast.makeText(context, "Company logo updated!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val ownerPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    ownerFile.outputStream().use { output -> input.copyTo(output) }
                }
                viewModel.notifyMediaChanged()
                Toast.makeText(context, "Owner photo updated!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // SAF JSON Backup Export
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val json = viewModel.exportBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { out -> out.write(json.toByteArray()) }
                Toast.makeText(context, "Backup exported!", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "Export failed: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // SAF JSON Backup Import
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (!text.isNullOrBlank()) viewModel.importBackupJson(text)
            }.onFailure {
                Toast.makeText(context, "Import failed: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // SAF Excel (.CSV) Save
    val saveExcelLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isGeneratingBackup = true
                runCatching {
                    val csv = withContext(Dispatchers.Default) { BackupExportHelper.buildExcelCsv(data) }
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(csv.toByteArray(Charsets.UTF_8))
                        }
                    }
                    BackupExportHelper.markBackupSentToday(context, "Excel")
                    lastBackupDate = Formatters.todayIso()
                    lastBackupFormat = "Excel"
                    onBackupStatusChanged()
                    Toast.makeText(context, "Excel (.csv) backup saved!", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(context, "Excel save failed: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                }
                isGeneratingBackup = false
            }
        }
    }

    // SAF PDF Save
    val savePdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isGeneratingBackup = true
                runCatching {
                    val pdfFile = withContext(Dispatchers.IO) { BackupExportHelper.generatePdfFile(context, data) }
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            pdfFile.inputStream().use { input -> input.copyTo(out) }
                        }
                    }
                    BackupExportHelper.markBackupSentToday(context, "PDF")
                    lastBackupDate = Formatters.todayIso()
                    lastBackupFormat = "PDF"
                    onBackupStatusChanged()
                    Toast.makeText(context, "PDF backup saved!", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(context, "PDF save failed: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                }
                isGeneratingBackup = false
            }
        }
    }

    fun triggerEmailBackup(includeExcel: Boolean, includePdf: Boolean) {
        val targetEmail = backupEmail.trim()
        if (targetEmail.isNotEmpty() && !BackupExportHelper.isValidEmail(targetEmail)) {
            Toast.makeText(context, "Please enter a valid email address.", Toast.LENGTH_SHORT).show()
            return
        }
        if (targetEmail.isNotEmpty()) {
            BackupExportHelper.setBackupEmail(context, targetEmail)
        }
        scope.launch {
            isGeneratingBackup = true
            try {
                val formatLabel = when {
                    includeExcel && includePdf -> "Excel + PDF"
                    includeExcel -> "Excel"
                    else -> "PDF"
                }
                val subject = "${data.profile.companyName} Daily Backup ($formatLabel) - $today"
                val body = BackupExportHelper.buildEmailBody(data, formatLabel)
                val opened = withContext(Dispatchers.IO) {
                    val files = mutableListOf<Pair<File, String>>()
                    if (includeExcel) {
                        files.add(BackupExportHelper.generateExcelFile(context, data) to "text/csv")
                    }
                    if (includePdf) {
                        files.add(BackupExportHelper.generatePdfFile(context, data) to "application/pdf")
                    }
                    withContext(Dispatchers.Main) {
                        if (files.size == 1) {
                            BackupExportHelper.emailSingleBackup(
                                context, files.first().first, files.first().second, targetEmail, subject, body
                            )
                        } else {
                            BackupExportHelper.emailMultipleBackups(
                                context, files, targetEmail, subject, body
                            )
                        }
                    }
                }
                if (opened) {
                    BackupExportHelper.markBackupSentToday(context, formatLabel)
                    lastBackupDate = today
                    lastBackupFormat = formatLabel
                    onBackupStatusChanged()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Backup failed: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            } finally {
                isGeneratingBackup = false
            }
        }
    }

    if (showEditCompanyConfirm) {
        TypedConfirmDialog(
            keyword = "EDIT",
            title = "Update Company Details?",
            message = "Save edited company name, address, GST No, PAN No, and description?",
            confirmLabel = "Save Changes",
            isDestructive = false,
            onConfirm = {
                viewModel.saveCompanyProfile(
                    companyName, phone, address, gstNo, panNo, description,
                    data.profile.pcModeEnabled, data.profile.voiceEnabled
                )
                showEditCompanyConfirm = false
            },
            onDismiss = { showEditCompanyConfirm = false }
        )
    }

    if (showClearConfirm) {
        TypedConfirmDialog(
            keyword = "DELETE",
            title = "Clear All Data?",
            message = "This permanently deletes all staff, suppliers, payments, invoices, stock items, dispatches, and attendance records from your cloud account.",
            confirmLabel = "Clear Everything",
            isDestructive = true,
            onConfirm = {
                viewModel.clearAllData()
                showClearConfirm = false
            },
            onDismiss = { showClearConfirm = false }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionCard(
                title = "Company Details, Logo & Owner Photo",
                icon = Icons.Default.Business,
                badgeColors = listOf(IndigoDeep, IndigoPrimary)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(1.5.dp, IndigoPrimary.copy(alpha = 0.4f), RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (logoFile.exists()) {
                                AsyncImage(
                                    model = logoFile,
                                    contentDescription = "Company logo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    data.profile.companyName.firstOrNull()?.uppercase() ?: "B",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = IndigoPrimary
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        TextButton(onClick = {
                            logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Logo", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(1.5.dp, TealAccent.copy(alpha = 0.5f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (ownerFile.exists()) {
                                AsyncImage(
                                    model = ownerFile,
                                    contentDescription = "Owner photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(Icons.Default.Business, contentDescription = null, tint = TealAccent)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        TextButton(onClick = {
                            ownerPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Owner", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = companyName,
                        onValueChange = { companyName = it },
                        label = { Text("Company Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("settings_company_name_input")
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Phone") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Address") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = gstNo,
                            onValueChange = { gstNo = it.uppercase() },
                            label = { Text("GST No (GSTIN)") },
                            placeholder = { Text("e.g. 19ABCDE1234F1Z5") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("settings_gst_input")
                        )
                        OutlinedTextField(
                            value = panNo,
                            onValueChange = { panNo = it.uppercase() },
                            label = { Text("PAN No") },
                            placeholder = { Text("e.g. ABCDE1234F") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("settings_pan_input")
                        )
                    }
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Company Description / Services") },
                        placeholder = { Text("e.g. Telecom, OFC & Civil Contracting") },
                        maxLines = 3,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("settings_desc_input")
                    )
                    Button(
                        onClick = { showEditCompanyConfirm = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_company_button")
                    ) {
                        Text("Save Company Details")
                    }
                }
            }
        }

        item {
            val sentToday = lastBackupDate == today
            SectionCard(
                title = "Excel, PDF & Daily Email Backup",
                icon = Icons.Default.Email,
                badgeColors = listOf(EmeraldSuccess, TealAccent),
                trailing = {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (sentToday) EmeraldContainer else AmberContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (sentToday) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = EmeraldOnContainer,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Text(
                                text = if (sentToday) "Sent Today" else "Pending Today",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (sentToday) EmeraldOnContainer else AmberOnContainer
                            )
                        }
                    }
                }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = backupEmail,
                        onValueChange = {
                            backupEmail = it
                            if (BackupExportHelper.isValidEmail(it)) {
                                BackupExportHelper.setBackupEmail(context, it)
                            }
                        },
                        label = { Text("Backup Mail ID") },
                        placeholder = { Text("e.g. yourname@gmail.com") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("backup_email_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Daily Backup Reminder", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (lastBackupDate.isNotBlank())
                                    "Last backup: $lastBackupDate${lastBackupFormat.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()}"
                                else "No Excel/PDF backup sent yet",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = dailyReminderOn,
                            onCheckedChange = { enabled ->
                                dailyReminderOn = enabled
                                BackupExportHelper.setDailyReminderEnabled(context, enabled)
                                onBackupStatusChanged()
                            },
                            modifier = Modifier.testTag("daily_backup_reminder_switch")
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { triggerEmailBackup(includeExcel = true, includePdf = false) },
                            enabled = !isGeneratingBackup,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("email_excel_backup_button")
                        ) {
                            Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Mail Excel", maxLines = 1)
                        }
                        Button(
                            onClick = { triggerEmailBackup(includeExcel = false, includePdf = true) },
                            enabled = !isGeneratingBackup,
                            colors = ButtonDefaults.buttonColors(containerColor = RoseError),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("email_pdf_backup_button")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Mail PDF", maxLines = 1)
                        }
                    }

                    Button(
                        onClick = { triggerEmailBackup(includeExcel = true, includePdf = true) },
                        enabled = !isGeneratingBackup,
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("email_both_backup_button")
                    ) {
                        if (isGeneratingBackup) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Preparing Backup...")
                        } else {
                            Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Email Both (Excel + PDF)", fontWeight = FontWeight.Bold)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { saveExcelLauncher.launch("BusinessManager-Backup-$today.csv") },
                            enabled = !isGeneratingBackup,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("save_excel_backup_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save Excel", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { savePdfLauncher.launch("BusinessManager-Backup-$today.pdf") },
                            enabled = !isGeneratingBackup,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("save_pdf_backup_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save PDF", maxLines = 1)
                        }
                    }

                    Text(
                        "Note: App background-e password chara silent mail pathate pare na. Daily Reminder ON rakhle protidin ek tap-ei Gmail/Email app-e Mail ID ar Excel/PDF file ready hoye open hobe.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            SectionCard(
                title = "Display & Backup",
                icon = Icons.Default.Laptop,
                badgeColors = listOf(VioletAccent, PinkAccent)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("PC / Compact Mode", style = MaterialTheme.typography.titleSmall)
                        Text("Show denser KPI grids on wide screens", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = data.profile.pcModeEnabled,
                        onCheckedChange = { viewModel.togglePcMode() },
                        modifier = Modifier.testTag("pc_mode_switch")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { exportLauncher.launch("business-manager-backup-${Formatters.todayIso()}.json") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("export_json_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export JSON")
                    }
                    Button(
                        onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                        colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("import_json_button")
                    ) {
                        Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import JSON")
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = manualJson,
                    onValueChange = { manualJson = it },
                    label = { Text("Paste JSON Backup") },
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (manualJson.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            viewModel.importBackupJson(manualJson)
                            manualJson = ""
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Restore Pasted JSON") }
                }
            }
        }

        item {
            SectionCard(
                title = "Quick Share Summary & QR",
                icon = Icons.Default.QrCode2,
                badgeColors = listOf(TealAccent, IndigoPrimary)
            ) {
                val summary = "${data.profile.companyName} • Staff: ${data.staff.size} • Suppliers: ${data.suppliers.size} • Invoices: ${data.invoices.size}"
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    QrPatternCanvas(seedText = summary, modifier = Modifier.size(156.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("Business Summary", viewModel.exportBackupJson()))
                            Toast.makeText(context, "JSON backup copied to clipboard!", Toast.LENGTH_SHORT).show()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy Backup JSON")
                    }
                }
            }
        }

        item {
            SectionCard(title = "Account & Danger Zone") {
                OutlinedButton(
                    onClick = {
                        signOutUser(credentialManager, scope, onSignOutComplete = onSignedOut)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out")
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { showClearConfirm = true },
                    colors = ButtonDefaults.buttonColors(containerColor = RoseError),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("clear_all_data_button")
                ) {
                    Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Clear All Business Data", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun QrPatternCanvas(seedText: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
            .padding(10.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val gridSize = 21
            val cellW = size.width / gridSize
            val cellH = size.height / gridSize
            fun finder(ox: Int, oy: Int) {
                drawRect(IndigoDeep, Offset(ox * cellW, oy * cellH), Size(7 * cellW, 7 * cellH))
                drawRect(Color.White, Offset((ox + 1) * cellW, (oy + 1) * cellH), Size(5 * cellW, 5 * cellH))
                drawRect(IndigoDeep, Offset((ox + 2) * cellW, (oy + 2) * cellH), Size(3 * cellW, 3 * cellH))
            }
            finder(0, 0)
            finder(gridSize - 7, 0)
            finder(0, gridSize - 7)
            var h = 2166136261L
            seedText.forEach { ch ->
                h = h xor ch.code.toLong()
                h = (h * 16777619L) and 0xFFFFFFFFL
            }
            for (y in 0 until gridSize) {
                for (x in 0 until gridSize) {
                    if ((x < 8 && y < 8) || (x >= gridSize - 8 && y < 8) || (x < 8 && y >= gridSize - 8)) continue
                    val mix = kotlin.math.abs((h xor (x * 374761393L + y * 668265263L)) % 10L)
                    if (mix < 5L) {
                        drawRect(IndigoDeep, Offset(x * cellW, y * cellH), Size(cellW, cellH))
                    }
                }
            }
        }
    }
}
