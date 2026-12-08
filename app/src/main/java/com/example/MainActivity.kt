package com.example

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.configureAppCheck
import com.example.data.local.AppDatabase
import com.example.data.local.entity.TransactionWithDetails
import com.example.data.preferences.AppPreferences
import com.example.data.remote.FirestoreSyncRepository
import com.example.service.BankNotificationService
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.auth.signOut
import com.example.ui.components.AddTransactionBottomSheet
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NotificationDebuggerScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.screens.WalletsAndSettingsScreen
import com.example.ui.theme.SoThuChiTheme
import com.example.ui.viewmodel.MainViewModel
import com.example.widget.DailyLimitWidgetProvider
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private enum class MainTab(val label: String, val icon: ImageVector, val testTag: String) {
    HOME("Tổng quan", Icons.Rounded.Home, "tab_home"),
    TRANSACTIONS("Sổ giao dịch", Icons.Rounded.ReceiptLong, "tab_transactions"),
    STATS("Thống kê", Icons.Rounded.BarChart, "tab_stats"),
    WALLETS("Ví & Cài đặt", Icons.Rounded.AccountBalanceWallet, "tab_wallets")
}

class MainActivity : ComponentActivity() {
    private val launchActionState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must configure App Check with launch intent before setContent, ViewModels, or Firebase ops
        configureAppCheck(this, intent)
        launchActionState.value = intent?.action

        enableEdgeToEdge()
        setContent {
            SoThuChiTheme {
                val context = LocalContext.current
                val app = context.applicationContext as Application
                val appPrefs = remember(app) { AppPreferences(app) }
                var skippedSignIn by remember { mutableStateOf(appPrefs.isSignInSkipped()) }

                val authUser by Firebase.auth.authStateFlow()
                    .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
                val currentUser = authUser

                if (currentUser == null && !skippedSignIn) {
                    AuthScreen(
                        onAuthSuccess = {
                            appPrefs.setSignInSkipped(false)
                            skippedSignIn = false
                        },
                        onSkipSignIn = {
                            appPrefs.setSignInSkipped(true)
                            skippedSignIn = true
                        }
                    )
                } else {
                    val sessionKey = currentUser?.uid ?: "local_guest"
                    key(sessionKey) {
                        val viewModel: MainViewModel = viewModel(
                            key = sessionKey,
                            factory = viewModelFactory {
                                initializer {
                                    val db = AppDatabase.getInstance(app)
                                    val firestoreRepo = if (currentUser != null) {
                                        val databaseId = app.getString(R.string.firestore_database_id)
                                        FirestoreSyncRepository(
                                            FirebaseFirestore.getInstance(databaseId)
                                        )
                                    } else null
                                    MainViewModel(
                                        db = db,
                                        prefs = appPrefs,
                                        widgetUpdater = { DailyLimitWidgetProvider.updateAllWidgets(app) },
                                        firestoreRepo = firestoreRepo,
                                        currentUserId = currentUser?.uid
                                    )
                                }
                            }
                        )
                        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                        val snackbarMessage by viewModel.messageFlow.collectAsStateWithLifecycle()
                        val launchAction by launchActionState

                        SoThuChiApp(
                            viewModel = viewModel,
                            uiState = uiState,
                            isSignedIn = currentUser != null,
                            userEmail = currentUser?.email,
                            snackbarMessage = snackbarMessage,
                            launchAction = launchAction,
                            onConsumeLaunchAction = { launchActionState.value = null },
                            onSignedInFromSettings = {
                                appPrefs.setSignInSkipped(false)
                                skippedSignIn = false
                            },
                            onSignedOut = {
                                appPrefs.setSignInSkipped(false)
                                skippedSignIn = false
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        launchActionState.value = intent.action
    }
}

@Composable
private fun SoThuChiApp(
    viewModel: MainViewModel,
    uiState: com.example.ui.viewmodel.MainUiState,
    isSignedIn: Boolean,
    userEmail: String?,
    snackbarMessage: String?,
    launchAction: String?,
    onConsumeLaunchAction: () -> Unit,
    onSignedInFromSettings: () -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    var isSigningInInSettings by remember { mutableStateOf(false) }
    var settingsSignInError by remember { mutableStateOf<String?>(null) }

    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var showAddSheet by remember { mutableStateOf(false) }
    var editingTx by remember { mutableStateOf<TransactionWithDetails?>(null) }
    var showDebuggerScreen by rememberSaveable { mutableStateOf(false) }
    var showBudgetDialogInSettings by remember { mutableStateOf(false) }

    var notifAccessEnabled by remember {
        mutableStateOf(BankNotificationService.isNotificationAccessEnabled(context))
    }

    // Refresh notification listener status on resume
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notifAccessEnabled = BankNotificationService.isNotificationAccessEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Zero-permission Photo Picker for Receipt Scanning
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val bitmap = decodeBitmapFromUri(context, uri)
            if (bitmap != null) {
                viewModel.scanReceiptImage(bitmap) {
                    editingTx = null
                    showAddSheet = true
                }
            }
        }
    }

    // SAF JSON Backup Export
    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val json = viewModel.exportBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                snackbarHostState.showSnackbar("Đã xuất file sao lưu JSON thành công!")
            }
        }
    }

    // SAF JSON Backup Import
    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (!json.isNullOrBlank()) {
                    viewModel.importBackupJson(json)
                }
            }
        }
    }

    // Handle Widget / App Shortcut actions
    LaunchedEffect(launchAction) {
        when (launchAction) {
            DailyLimitWidgetProvider.ACTION_QUICK_ADD -> {
                editingTx = null
                showAddSheet = true
                onConsumeLaunchAction()
            }
            DailyLimitWidgetProvider.ACTION_SCAN_RECEIPT -> {
                photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                onConsumeLaunchAction()
            }
        }
    }

    // Snackbar messages (including Undo for deleted transaction)
    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        viewModel.consumeMessage()
        if (msg == "Đã xóa giao dịch") {
            val res = snackbarHostState.showSnackbar(
                message = msg,
                actionLabel = "Hoàn tác",
                duration = SnackbarDuration.Short
            )
            if (res == SnackbarResult.ActionPerformed) {
                viewModel.undoDeleteTransaction()
            }
        } else {
            snackbarHostState.showSnackbar(message = msg, duration = SnackbarDuration.Short)
        }
    }

    if (showDebuggerScreen) {
        BackHandler { showDebuggerScreen = false }
        NotificationDebuggerScreen(
            logs = uiState.notificationLogs,
            onBack = { showDebuggerScreen = false },
            onClearLogs = { viewModel.clearNotificationLogs() },
            onRetryWithAi = { viewModel.retryNotificationWithAi(it) }
        )
        return
    }

    val openNotifSettings = {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
    }

    val openBatterySettings = {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 640.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = {
                        editingTx = null
                        viewModel.clearReceiptPrefill()
                        showAddSheet = true
                    },
                    shape = CircleShape,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("fab_add_transaction")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Thêm giao dịch")
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        MainTab.entries.forEachIndexed { index, tab ->
                            NavigationBarItem(
                                selected = selectedTabIndex == index,
                                onClick = { selectedTabIndex = index },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        MainTab.entries.forEachIndexed { index, tab ->
                            NavigationRailItem(
                                selected = selectedTabIndex == index,
                                onClick = { selectedTabIndex = index },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                val contentModifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .align(Alignment.Top)

                when (MainTab.entries[selectedTabIndex]) {
                    MainTab.HOME -> HomeScreen(
                        uiState = uiState,
                        isNotificationAccessEnabled = notifAccessEnabled,
                        onToggleHideBalances = { viewModel.toggleHideBalances() },
                        onOpenSetBudget = {
                            selectedTabIndex = MainTab.WALLETS.ordinal
                            showBudgetDialogInSettings = true
                        },
                        onAssignPendingCategory = { txId, catId ->
                            viewModel.assignPendingCategory(txId, catId)
                        },
                        onSubmitAiQuickAdd = { viewModel.parseAndAddNaturalLanguage(it) },
                        onClearAiState = { viewModel.clearAiQuickAddState() },
                        onScanReceipt = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onOpenNotificationSettings = { openNotifSettings() },
                        onOpenTransactionDetail = { item ->
                            editingTx = item
                            viewModel.clearReceiptPrefill()
                            showAddSheet = true
                        },
                        onOpenAllTransactions = { selectedTabIndex = MainTab.TRANSACTIONS.ordinal },
                        modifier = contentModifier
                    )

                    MainTab.TRANSACTIONS -> TransactionsScreen(
                        uiState = uiState,
                        onShiftMonth = { viewModel.shiftMonth(it) },
                        onEditTransaction = { item ->
                            editingTx = item
                            viewModel.clearReceiptPrefill()
                            showAddSheet = true
                        },
                        onDeleteTransaction = { viewModel.deleteTransaction(it) },
                        modifier = contentModifier
                    )

                    MainTab.STATS -> StatsScreen(
                        uiState = uiState,
                        onShiftMonth = { viewModel.shiftMonth(it) },
                        onGenerateAiInsight = { viewModel.generateMonthlyAiInsight() },
                        onOpenBudgetSetup = {
                            selectedTabIndex = MainTab.WALLETS.ordinal
                            showBudgetDialogInSettings = true
                        },
                        modifier = contentModifier
                    )

                    MainTab.WALLETS -> WalletsAndSettingsScreen(
                        uiState = uiState,
                        isSignedIn = isSignedIn,
                        userEmail = userEmail,
                        isSigningIn = isSigningInInSettings,
                        signInError = settingsSignInError,
                        isNotificationAccessEnabled = notifAccessEnabled,
                        showBudgetDialogExternal = showBudgetDialogInSettings,
                        onDismissBudgetDialogExternal = { showBudgetDialogInSettings = false },
                        onSignInWithGoogle = {
                            settingsSignInError = null
                            isSigningInInSettings = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isSigningInInSettings = false
                                    onSignedInFromSettings()
                                },
                                onAuthError = { msg ->
                                    isSigningInInSettings = false
                                    settingsSignInError = msg
                                },
                                scope = lifecycleOwner.lifecycleScope,
                                onAuthCancelled = {
                                    isSigningInInSettings = false
                                }
                            )
                        },
                        onSyncNow = { viewModel.syncNow(showSuccessToast = true) },
                        onSignOut = {
                            signOut(credentialManager, lifecycleOwner.lifecycleScope) {
                                onSignedOut()
                            }
                        },
                        onSaveWallet = { viewModel.saveWallet(it) },
                        onArchiveWallet = { viewModel.archiveWallet(it) },
                        onSaveBudget = { catId, amount -> viewModel.saveBudget(catId, amount) },
                        onDeleteBudget = { viewModel.deleteBudget(it) },
                        onSaveAutoRule = { kw, catId -> viewModel.saveAutoRule(kw, catId) },
                        onDeleteAutoRule = { viewModel.deleteAutoRule(it) },
                        onOpenNotificationSettings = { openNotifSettings() },
                        onOpenBatterySettings = { openBatterySettings() },
                        onOpenNotificationDebugger = { showDebuggerScreen = true },
                        onExportJsonBackup = {
                            val dateSuffix = java.text.SimpleDateFormat("yyyyMMdd_HHmm", java.util.Locale.US)
                                .format(java.util.Date())
                            exportBackupLauncher.launch("sothuchi_backup_$dateSuffix.json")
                        },
                        onImportJsonBackup = {
                            importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        modifier = contentModifier
                    )
                }
            }
        }
    }

    if (showAddSheet) {
        AddTransactionBottomSheet(
            wallets = uiState.activeWallets,
            categories = uiState.categories,
            editingTx = editingTx,
            receiptPrefill = uiState.receiptPrefill,
            onRequestReceiptScan = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onDismiss = {
                showAddSheet = false
                editingTx = null
                viewModel.clearReceiptPrefill()
            },
            onSave = { id, amount, type, walletId, toWalletId, catId, note, dateMillis, source ->
                viewModel.saveTransaction(
                    existingId = id,
                    amount = amount,
                    type = type,
                    walletId = walletId,
                    toWalletId = toWalletId,
                    categoryId = catId,
                    note = note,
                    transactionDate = dateMillis,
                    source = source
                )
                showAddSheet = false
                editingTx = null
            }
        )
    }
}

@Suppress("DEPRECATION")
private fun decodeBitmapFromUri(context: android.content.Context, uri: Uri): Bitmap? {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.isMutableRequired = true
            }
        } else {
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }
    } catch (_: Exception) {
        null
    }
}
