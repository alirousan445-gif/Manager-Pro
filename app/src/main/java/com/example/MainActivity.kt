package com.example

import android.os.Bundle
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Laptop
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.compose.AsyncImage
import com.example.data.BusinessRepository
import com.example.ui.components.PaymentCelebrationDialog
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InvoicesScreen
import com.example.ui.screens.PaymentsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StaffScreen
import com.example.ui.screens.StockScreen
import com.example.ui.screens.SuppliersScreen
import com.example.ui.theme.BusinessManagerTheme
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoRich
import com.example.ui.theme.TealBright
import com.example.ui.theme.TealPrimary
import com.example.viewmodel.BusinessViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

enum class AppTab(
    val title: String,
    val shortTitle: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val inBottomBar: Boolean = false
) {
    Dashboard("Dashboard", "Home", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, true),
    Staff("Staff", "Staff", Icons.Filled.Groups, Icons.Outlined.Groups, true),
    Suppliers("Suppliers", "Suppliers", Icons.Filled.LocalShipping, Icons.Outlined.LocalShipping, false),
    Payments("Payments & Due", "Payments", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, true),
    Invoices("Invoice & GST", "Invoices", Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong, true),
    Stock("Stock Report", "Stock", Icons.Filled.Inventory2, Icons.Outlined.Inventory2, false),
    Attendance("Attendance", "Attend", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth, false),
    Settings("Settings & QR", "Settings", Icons.Filled.Settings, Icons.Outlined.Settings, false)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BusinessManagerTheme {
                AppRoot()
            }
        }
    }
}

@Composable
private fun AppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            BusinessManagerShell(
                currentUserId = user.uid,
                currentUserName = user.displayName ?: user.email?.substringBefore("@").orEmpty(),
                currentUserEmail = user.email.orEmpty(),
                onSignedOut = { currentUser = null }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BusinessManagerShell(
    currentUserId: String,
    currentUserName: String,
    currentUserEmail: String,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val viewModel: BusinessViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                BusinessViewModel(BusinessRepository(db), currentUserId, currentUserName)
            }
        }
    )

    val data by viewModel.uiData.collectAsStateWithLifecycle()
    val celebration by viewModel.celebration.collectAsStateWithLifecycle()
    val logoVersion by viewModel.logoPathVersion.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf(AppTab.Dashboard) }
    var payTargetStaffId by remember { mutableStateOf("") }
    var backupStatusVersion by remember { mutableStateOf(0) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }

    // On-device Bengali TextToSpeech engine
    val tts = remember(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val res = instance?.setLanguage(Locale("bn", "IN"))
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    instance?.setLanguage(Locale("en", "IN"))
                }
                instance?.setSpeechRate(0.92f)
            }
        }
        instance
    }
    DisposableEffect(tts) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.toast.collectLatest { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(viewModel, tts) {
        viewModel.speakEvent.collectLatest { phrase ->
            tts.stop()
            tts.speak(phrase, TextToSpeech.QUEUE_FLUSH, null, "pay_announce_${System.currentTimeMillis()}")
        }
    }

    BackHandler(enabled = activeTab != AppTab.Dashboard) {
        activeTab = AppTab.Dashboard
    }

    celebration?.let { c ->
        PaymentCelebrationDialog(
            celebration = c,
            onReplayVoice = { viewModel.replayCelebrationVoice() },
            onDismiss = { viewModel.dismissCelebration() }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        val mainContent: @Composable (Modifier) -> Unit = { mod ->
            Box(
                modifier = mod
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.TopCenter
            ) {
                if (data.isLoading) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = IndigoPrimary)
                            Spacer(Modifier.height(12.dp))
                            Text("Syncing your business ledger...", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                } else {
                    val maxContentWidth = if (data.profile.pcModeEnabled || isExpanded) 1280.dp else 720.dp
                    Box(modifier = Modifier.fillMaxSize().widthIn(max = maxContentWidth)) {
                        when (activeTab) {
                            AppTab.Dashboard -> DashboardScreen(
                                data = data,
                                backupStatusVersion = backupStatusVersion,
                                onOpenBackupSettings = { activeTab = AppTab.Settings },
                                onPayStaff = { st ->
                                    payTargetStaffId = st.id
                                    activeTab = AppTab.Payments
                                }
                            )
                            AppTab.Staff -> StaffScreen(
                                data = data,
                                viewModel = viewModel,
                                onPayStaff = { st ->
                                    payTargetStaffId = st.id
                                    activeTab = AppTab.Payments
                                }
                            )
                            AppTab.Suppliers -> SuppliersScreen(
                                data = data,
                                viewModel = viewModel,
                                onPayStaff = { st ->
                                    payTargetStaffId = st.id
                                    activeTab = AppTab.Payments
                                }
                            )
                            AppTab.Payments -> PaymentsScreen(
                                data = data,
                                viewModel = viewModel,
                                initialStaffId = payTargetStaffId
                            )
                            AppTab.Invoices -> InvoicesScreen(data, viewModel)
                            AppTab.Stock -> StockScreen(data, viewModel)
                            AppTab.Attendance -> AttendanceScreen(
                                data = data,
                                viewModel = viewModel,
                                onPayStaff = { st ->
                                    payTargetStaffId = st.id
                                    activeTab = AppTab.Payments
                                }
                            )
                            AppTab.Settings -> SettingsScreen(
                                data = data,
                                viewModel = viewModel,
                                logoVersion = logoVersion,
                                defaultUserEmail = currentUserEmail,
                                onBackupStatusChanged = { backupStatusVersion += 1 },
                                onSignedOut = onSignedOut
                            )
                        }
                    }
                }
            }
        }

        if (isExpanded) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = IndigoDeep,
                    contentColor = Color.White,
                    modifier = Modifier.fillMaxHeight().statusBarsPadding().windowInsetsPadding(WindowInsets.navigationBars)
                ) {
                    Spacer(Modifier.height(12.dp))
                    DualBrandFrame(
                        companyName = data.profile.companyName,
                        logoVersion = logoVersion,
                        sizeDp = 42
                    )
                    Spacer(Modifier.height(16.dp))
                    Column(
                        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = tab == activeTab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.title
                                    )
                                },
                                label = { Text(tab.shortTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                }
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            title = {
                                Column {
                                    Text(activeTab.title, style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        data.profile.companyName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.8f)
                                    )
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = { viewModel.refreshData() },
                                    enabled = !isRefreshing,
                                    modifier = Modifier.testTag("topbar_refresh_button")
                                ) {
                                    if (isRefreshing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = Color.White,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            Icons.Default.Refresh,
                                            contentDescription = "Refresh data",
                                            tint = Color.White
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { viewModel.togglePcMode() },
                                    modifier = Modifier.testTag("topbar_pc_toggle")
                                ) {
                                    Icon(
                                        Icons.Default.Laptop,
                                        contentDescription = "Toggle compact mode",
                                        tint = if (data.profile.pcModeEnabled) EmeraldBright else Color.White
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = IndigoDeep,
                                titleContentColor = Color.White
                            )
                        )
                    }
                ) { innerPadding ->
                    mainContent(Modifier.padding(innerPadding))
                }
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = Color.Transparent,
                        modifier = Modifier.width(288.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Brush.verticalGradient(listOf(IndigoDeep, IndigoRich, TealPrimary)))
                                .statusBarsPadding()
                                .windowInsetsPadding(WindowInsets.navigationBars)
                                .padding(horizontal = 14.dp, vertical = 16.dp)
                        ) {
                            // Executive dual brand card
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.White.copy(alpha = 0.12f),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    DualBrandFrame(data.profile.companyName, logoVersion, sizeDp = 48)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = data.profile.companyName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = listOfNotNull(
                                                data.profile.address.takeIf { it.isNotBlank() },
                                                data.profile.phone.takeIf { it.isNotBlank() }
                                            ).joinToString(" • ").ifBlank { "Manage in Settings" },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.78f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            Column(
                                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                AppTab.entries.forEach { tab ->
                                    val selected = tab == activeTab
                                    NavigationDrawerItem(
                                        selected = selected,
                                        onClick = {
                                            activeTab = tab
                                            scope.launch { drawerState.close() }
                                        },
                                        icon = {
                                            Icon(
                                                if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = null
                                            )
                                        },
                                        label = {
                                            Text(
                                                tab.title,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = NavigationDrawerItemDefaults.colors(
                                            selectedContainerColor = Color.White,
                                            selectedIconColor = IndigoRich,
                                            selectedTextColor = IndigoRich,
                                            unselectedContainerColor = Color.White.copy(alpha = 0.08f),
                                            unselectedIconColor = Color.White,
                                            unselectedTextColor = Color.White
                                        ),
                                        modifier = Modifier.testTag("drawer_nav_${tab.name.lowercase()}")
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            NavigationDrawerItem(
                                selected = false,
                                onClick = { viewModel.togglePcMode() },
                                icon = { Icon(Icons.Default.Laptop, contentDescription = null) },
                                label = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Compact / PC Mode")
                                        Text(
                                            if (data.profile.pcModeEnabled) "ON" else "OFF",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (data.profile.pcModeEnabled) EmeraldBright else Color.White.copy(alpha = 0.7f)
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = NavigationDrawerItemDefaults.colors(
                                    unselectedContainerColor = Color.Black.copy(alpha = 0.22f),
                                    unselectedIconColor = Color.White,
                                    unselectedTextColor = Color.White
                                )
                            )
                        }
                    }
                }
            ) {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            navigationIcon = {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("open_drawer_button")
                                ) {
                                    Icon(Icons.Default.Menu, contentDescription = "Open menu", tint = Color.White)
                                }
                            },
                            title = {
                                Column {
                                    Text(
                                        activeTab.title,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        data.profile.companyName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.8f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = { viewModel.refreshData() },
                                    enabled = !isRefreshing,
                                    modifier = Modifier.testTag("topbar_refresh_button_mobile")
                                ) {
                                    if (isRefreshing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = Color.White,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            Icons.Default.Refresh,
                                            contentDescription = "Refresh data",
                                            tint = Color.White
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { activeTab = AppTab.Settings },
                                    modifier = Modifier.testTag("topbar_settings_button")
                                ) {
                                    Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.White)
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = IndigoDeep,
                                titleContentColor = Color.White
                            )
                        )
                    },
                    bottomBar = {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 3.dp
                        ) {
                            AppTab.entries.filter { it.inBottomBar }.forEach { tab ->
                                val selected = activeTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { activeTab = tab },
                                    icon = {
                                        Icon(
                                            if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.title
                                        )
                                    },
                                    label = { Text(tab.shortTitle, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = IndigoPrimary,
                                        selectedTextColor = IndigoPrimary,
                                        indicatorColor = IndigoPrimary.copy(alpha = 0.14f)
                                    ),
                                    modifier = Modifier.testTag("bottom_nav_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    mainContent(Modifier.padding(innerPadding))
                }
            }
        }
    }
}

@Composable
private fun DualBrandFrame(companyName: String, logoVersion: Int, sizeDp: Int) {
    val context = LocalContext.current
    val logoFile = remember(logoVersion) { File(context.filesDir, "company_logo.jpg") }
    val ownerFile = remember(logoVersion) { File(context.filesDir, "owner_photo.jpg") }

    Box(modifier = Modifier.size((sizeDp + 4).dp)) {
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFFF472B6))))
                .border(2.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(13.dp)),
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
                    text = companyName.trim().firstOrNull()?.uppercase() ?: "B",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
            }
        }
        Box(
            modifier = Modifier
                .size((sizeDp / 2).dp)
                .align(Alignment.BottomEnd)
                .offset(x = 2.dp, y = 2.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(EmeraldBright, TealBright)))
                .border(2.dp, IndigoDeep, CircleShape),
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
                Icon(Icons.Default.Business, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
            }
        }
    }
}
