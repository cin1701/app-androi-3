package com.example

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings as AndroidSettings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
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
import com.example.data.remote.GoogleDriveBackupRepository
import com.example.service.BankNotificationService
import com.example.service.LoanReminderScheduler
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.auth.signOut
import com.example.ui.components.AddTransactionBottomSheet
import com.example.ui.components.AmbientGlassBackground
import com.example.ui.components.GlassSurface
import com.example.ui.components.glassContainerColor
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NotificationDebuggerScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.screens.WalletsAndSettingsScreen
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.LocalAppDarkTheme
import com.example.ui.theme.SoThuChiTheme
import com.example.ui.viewmodel.AiTaskState
import com.example.ui.viewmodel.MainViewModel
import com.example.widget.DailyLimitWidgetProvider
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.io.File

private enum class MainTab(val label: String, val icon: ImageVector, val testTag: String) {
    HOME("Tổng quan", Icons.Rounded.Home, "tab_home"),
    TRANSACTIONS("Giao dịch", Icons.Rounded.ReceiptLong, "tab_transactions"),
    STATS("Thống kê", Icons.Rounded.BarChart, "tab_stats"),
    SETTINGS("Cài đặt", Icons.Rounded.Settings, "tab_settings")
}

private enum class PendingDriveAction {
    BACKUP,
    RESTORE_PREVIEW,
    RESTORE_CONFIRM,
    SYNC,
    ENABLE_AUTO_SYNC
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
            val context = LocalContext.current
            val app = context.applicationContext as Application
            val appPrefs = remember(app) { AppPreferences(app) }
            val themeScope = rememberCoroutineScope()
            val themeMode by appPrefs.themeMode.collectAsStateWithLifecycle(
                initialValue = appPrefs.getCachedThemeMode()
            )
            val systemDark = isSystemInDarkTheme()
            val resolvedDarkTheme = when (themeMode) {
                AppThemeMode.SYSTEM -> systemDark
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }

            LaunchedEffect(resolvedDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (resolvedDarkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    },
                    navigationBarStyle = if (resolvedDarkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    }
                )
            }

            SoThuChiTheme(themeMode = themeMode) {
                var skippedSignIn by remember { mutableStateOf(appPrefs.isSignInSkipped()) }

                val firebaseAuth = remember(app) {
                    if (FirebaseApp.getApps(app).isNotEmpty()) {
                        runCatching { Firebase.auth }.getOrNull()
                    } else null
                }
                val authUserFlow = remember(firebaseAuth) {
                    firebaseAuth?.authStateFlow() ?: flowOf<FirebaseUser?>(null)
                }
                val authUser by authUserFlow
                    .collectAsStateWithLifecycle(initialValue = firebaseAuth?.currentUser)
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
                                        currentUserId = currentUser?.uid,
                                        onRefreshLoanReminders = { forceLoanId ->
                                            LoanReminderScheduler.scheduleDailyReminderCheck(app)
                                            CoroutineScope(Dispatchers.IO).launch {
                                                LoanReminderScheduler.checkAndNotifyDueLoans(app, forceLoanId)
                                            }
                                        }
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
                            themeMode = themeMode,
                            onSelectThemeMode = { mode ->
                                themeScope.launch { appPrefs.setThemeMode(mode) }
                            },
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SoThuChiApp(
    viewModel: MainViewModel,
    uiState: com.example.ui.viewmodel.MainUiState,
    themeMode: AppThemeMode,
    onSelectThemeMode: (AppThemeMode) -> Unit,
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
    var showLoansInTransactions by rememberSaveable { mutableStateOf(false) }
    var showAddSheet by remember { mutableStateOf(false) }
    var showAddLoanSheet by remember { mutableStateOf(false) }
    var showScanBillSheet by remember { mutableStateOf(false) }
    var isScanningReceipt by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var editingTx by remember { mutableStateOf<TransactionWithDetails?>(null) }
    var showDebuggerScreen by rememberSaveable { mutableStateOf(false) }
    var showBudgetDialogInSettings by remember { mutableStateOf(false) }

    var notifAccessEnabled by remember {
        mutableStateOf(BankNotificationService.isNotificationAccessEnabled(context))
    }
    var pendingDriveAction by remember { mutableStateOf<PendingDriveAction?>(null) }

    fun executeDriveAction(action: PendingDriveAction, accessToken: String) {
        when (action) {
            PendingDriveAction.BACKUP -> viewModel.backupToGoogleDrive(accessToken)
            PendingDriveAction.RESTORE_PREVIEW -> viewModel.loadDriveRestorePreview(accessToken)
            PendingDriveAction.RESTORE_CONFIRM -> viewModel.restoreFromGoogleDrive(accessToken)
            PendingDriveAction.SYNC -> viewModel.syncWithGoogleDrive(accessToken)
            PendingDriveAction.ENABLE_AUTO_SYNC -> {
                viewModel.setAutoDriveSync(true)
                viewModel.syncWithGoogleDrive(accessToken, silentIfUpToDate = true)
            }
        }
    }

    val driveAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val action = pendingDriveAction
        pendingDriveAction = null
        if (result.resultCode == Activity.RESULT_OK && result.data != null && action != null) {
            lifecycleOwner.lifecycleScope.launch {
                try {
                    val authResult = Identity.getAuthorizationClient(context)
                        .getAuthorizationResultFromIntent(result.data)
                    val token = authResult.accessToken
                    if (!token.isNullOrBlank()) {
                        executeDriveAction(action, token)
                    } else {
                        viewModel.setDriveError("Không nhận được quyền truy cập Google Drive.")
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    viewModel.setDriveError(e.localizedMessage ?: "Xác thực Google Drive thất bại.")
                }
            }
        } else {
            viewModel.clearDriveWorkingIfNeeded()
        }
    }

    fun requestDriveAuthorization(action: PendingDriveAction, silentOnly: Boolean = false) {
        if (!silentOnly) {
            viewModel.setDriveWorking("Đang kết nối Google Drive...")
        }
        lifecycleOwner.lifecycleScope.launch {
            try {
                val request = AuthorizationRequest.builder()
                    .setRequestedScopes(listOf(Scope(GoogleDriveBackupRepository.DRIVE_APP_DATA_SCOPE)))
                    .build()
                val authResult = Identity.getAuthorizationClient(context).authorize(request).await()
                if (authResult.hasResolution()) {
                    val pendingIntent = authResult.pendingIntent
                    if (silentOnly || pendingIntent == null) {
                        if (!silentOnly) {
                            viewModel.setDriveError("Cần cấp quyền truy cập Google Drive để tiếp tục.")
                        }
                        return@launch
                    }
                    pendingDriveAction = action
                    driveAuthLauncher.launch(
                        IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                    )
                } else {
                    val token = authResult.accessToken
                    if (!token.isNullOrBlank()) {
                        executeDriveAction(action, token)
                    } else if (!silentOnly) {
                        viewModel.setDriveError("Không lấy được mã truy cập Google Drive.")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!silentOnly) {
                    viewModel.setDriveError(e.localizedMessage ?: "Không thể kết nối Google Drive.")
                }
            }
        }
    }

    LaunchedEffect(uiState.autoDriveSyncEnabled, uiState.localLastModifiedAt) {
        if (uiState.autoDriveSyncEnabled && uiState.localLastModifiedAt > uiState.driveLastSyncAt) {
            delay(2500)
            requestDriveAuthorization(PendingDriveAction.SYNC, silentOnly = true)
        }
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

    LaunchedEffect(uiState.aiQuickAddState) {
        if (uiState.aiQuickAddState !is AiTaskState.Loading) {
            isScanningReceipt = false
        }
    }

    fun startReceiptScan(uri: Uri) {
        val bitmap = decodeBitmapFromUri(context, uri)
        if (bitmap != null) {
            isScanningReceipt = true
            viewModel.scanReceiptImage(bitmap) {
                isScanningReceipt = false
                editingTx = null
                showAddSheet = true
            }
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Không thể đọc ảnh đã chọn.")
            }
        }
    }

    // Zero-permission Photo Picker for Receipt / QR Bill Scanning
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            startReceiptScan(uri)
        }
    }

    // Camera capture via FileProvider (no runtime CAMERA permission needed)
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (success && uri != null) {
            startReceiptScan(uri)
        }
    }

    fun launchCameraForReceipt() {
        runCatching {
            val receiptsDir = File(context.cacheDir, "receipts").apply { mkdirs() }
            val imageFile = File(receiptsDir, "bill_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                imageFile
            )
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        }.onFailure {
            scope.launch {
                snackbarHostState.showSnackbar("Không thể mở camera trên thiết bị này.")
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

    // Schedule & check daily loan due-date notifications
    LaunchedEffect(Unit) {
        LoanReminderScheduler.scheduleDailyReminderCheck(context)
        kotlinx.coroutines.withContext(Dispatchers.IO) {
            LoanReminderScheduler.checkAndNotifyDueLoans(context)
        }
    }

    // Handle Widget / App Shortcut / Notification actions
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
            LoanReminderScheduler.ACTION_OPEN_LOANS -> {
                selectedTabIndex = MainTab.TRANSACTIONS.ordinal
                showLoansInTransactions = true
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
            context.startActivity(Intent(AndroidSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
    }

    val openBatterySettings = {
        runCatching {
            context.startActivity(Intent(AndroidSettings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    BackHandler(enabled = selectedTabIndex == MainTab.TRANSACTIONS.ordinal && showLoansInTransactions) {
        showLoansInTransactions = false
    }

    AmbientGlassBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 640.dp
            val darkTheme = LocalAppDarkTheme.current

            Scaffold(
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                floatingActionButton = {
                    if (selectedTabIndex == MainTab.HOME.ordinal || selectedTabIndex == MainTab.TRANSACTIONS.ordinal) {
                        FloatingActionButton(
                            onClick = {
                                if (selectedTabIndex == MainTab.TRANSACTIONS.ordinal && showLoansInTransactions) {
                                    showAddLoanSheet = true
                                } else {
                                    editingTx = null
                                    viewModel.clearReceiptPrefill()
                                    showAddSheet = true
                                }
                            },
                            shape = CircleShape,
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("fab_add_transaction")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = if (selectedTabIndex == MainTab.TRANSACTIONS.ordinal && showLoansInTransactions) {
                                    "Thêm khoản vay hoặc cho vay"
                                } else {
                                    "Thêm giao dịch"
                                }
                            )
                        }
                    }
                },
                bottomBar = {
                    if (!useRail) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            GlassSurface(
                                cornerRadius = 30.dp,
                                tintColor = glassContainerColor(alphaOverride = if (darkTheme) 0.88f else 0.90f),
                                shadowElevation = 0.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 520.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MainTab.entries.forEachIndexed { index, tab ->
                                        if (index == 2) {
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 52.dp)
                                                    .clip(RoundedCornerShape(22.dp))
                                                    .clickable { showScanBillSheet = true }
                                                    .padding(vertical = 4.dp)
                                                    .testTag("tab_scan_bill"),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            Brush.linearGradient(
                                                                colors = listOf(
                                                                    MaterialTheme.colorScheme.primary,
                                                                    MaterialTheme.colorScheme.secondary
                                                                )
                                                            )
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.QrCodeScanner,
                                                        contentDescription = "Quét bill QR",
                                                        tint = MaterialTheme.colorScheme.onPrimary,
                                                        modifier = Modifier.size(19.dp)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = "Quét bill",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        val selected = selectedTabIndex == index
                                        val pillColor = if (selected) {
                                            if (darkTheme) {
                                                Color.White.copy(alpha = 0.14f)
                                            } else {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)
                                            }
                                        } else {
                                            Color.Transparent
                                        }
                                        val contentColor = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }

                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 52.dp)
                                                .clip(RoundedCornerShape(22.dp))
                                                .background(pillColor)
                                                .clickable { selectedTabIndex = index }
                                                .padding(vertical = 5.dp, horizontal = 2.dp)
                                                .testTag(tab.testTag),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = tab.icon,
                                                contentDescription = tab.label,
                                                tint = contentColor,
                                                modifier = Modifier.size(21.dp)
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = tab.label,
                                                fontSize = 10.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = contentColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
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
                        GlassSurface(
                            cornerRadius = 24.dp,
                            modifier = Modifier.padding(start = 10.dp, top = 12.dp, bottom = 12.dp)
                        ) {
                            NavigationRail(containerColor = Color.Transparent) {
                                MainTab.entries.forEachIndexed { index, tab ->
                                    if (index == 2) {
                                        NavigationRailItem(
                                            selected = false,
                                            onClick = { showScanBillSheet = true },
                                            icon = {
                                                Icon(
                                                    imageVector = Icons.Rounded.QrCodeScanner,
                                                    contentDescription = "Quét bill QR"
                                                )
                                            },
                                            label = { Text("Quét bill") },
                                            modifier = Modifier.testTag("tab_scan_bill")
                                        )
                                    }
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
                            selectedTabIndex = MainTab.SETTINGS.ordinal
                            showBudgetDialogInSettings = true
                        },
                        onAssignPendingCategory = { txId, catId ->
                            viewModel.assignPendingCategory(txId, catId)
                        },
                        onSubmitAiQuickAdd = { viewModel.parseAndAddNaturalLanguage(it) },
                        onClearAiState = { viewModel.clearAiQuickAddState() },
                        onScanReceipt = {
                            showScanBillSheet = true
                        },
                        onOpenNotificationSettings = { openNotifSettings() },
                        onOpenTransactionDetail = { item ->
                            editingTx = item
                            viewModel.clearReceiptPrefill()
                            showAddSheet = true
                        },
                        onOpenAllTransactions = {
                            showLoansInTransactions = false
                            selectedTabIndex = MainTab.TRANSACTIONS.ordinal
                        },
                        onOpenLoans = {
                            showLoansInTransactions = true
                            selectedTabIndex = MainTab.TRANSACTIONS.ordinal
                        },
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
                        showLoansSection = showLoansInTransactions,
                        onSelectLoansSection = { showLoansInTransactions = it },
                        onSaveLoan = { loan, createInitialTx -> viewModel.saveLoan(loan, createInitialTx) },
                        onRecordLoanPayment = { loanId, payAmount, markPeriod, walletId, createTx ->
                            viewModel.recordLoanPayment(loanId, payAmount, markPeriod, walletId, createTx)
                        },
                        onToggleLoanReminder = { loanId, enabled -> viewModel.toggleLoanReminder(loanId, enabled) },
                        onDeleteLoan = { loanId -> viewModel.deleteLoan(loanId) },
                        showAddLoanSheetExternal = showAddLoanSheet,
                        onDismissAddLoanSheetExternal = { showAddLoanSheet = false },
                        modifier = contentModifier
                    )

                    MainTab.STATS -> StatsScreen(
                        uiState = uiState,
                        onShiftMonth = { viewModel.shiftMonth(it) },
                        onGenerateAiInsight = { viewModel.generateMonthlyAiInsight() },
                        onOpenBudgetSetup = {
                            selectedTabIndex = MainTab.SETTINGS.ordinal
                            showBudgetDialogInSettings = true
                        },
                        modifier = contentModifier
                    )

                    MainTab.SETTINGS -> WalletsAndSettingsScreen(
                        uiState = uiState,
                        themeMode = themeMode,
                        onSelectThemeMode = onSelectThemeMode,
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
                        onBackupToDrive = {
                            requestDriveAuthorization(PendingDriveAction.BACKUP)
                        },
                        onRequestDriveRestore = {
                            requestDriveAuthorization(PendingDriveAction.RESTORE_PREVIEW)
                        },
                        onConfirmDriveRestore = {
                            requestDriveAuthorization(PendingDriveAction.RESTORE_CONFIRM)
                        },
                        onDismissDriveRestore = {
                            viewModel.dismissDriveRestorePreview()
                        },
                        onSyncWithDrive = {
                            requestDriveAuthorization(PendingDriveAction.SYNC)
                        },
                        onToggleAutoDriveSync = { enabled ->
                            if (enabled) {
                                requestDriveAuthorization(PendingDriveAction.ENABLE_AUTO_SYNC)
                            } else {
                                viewModel.setAutoDriveSync(false)
                            }
                        },
                        modifier = contentModifier
                    )
                }
            }
        }
    }
    }

    if (showScanBillSheet) {
        ModalBottomSheet(
            onDismissRequest = { showScanBillSheet = false },
            containerColor = glassContainerColor(alphaOverride = 0.92f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Quét hóa đơn / Bill QR",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Chụp hóa đơn giấy, mã QR thanh toán hoặc chọn ảnh chụp màn hình chuyển khoản để tự động điền giao dịch.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            showScanBillSheet = false
                            launchCameraForReceipt()
                        }
                        .testTag("scan_bill_camera_option")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoCamera,
                            contentDescription = "Chụp ảnh hóa đơn hoặc QR",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = "Chụp ảnh hóa đơn / QR",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Mở camera để chụp bill hoặc mã QR",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            showScanBillSheet = false
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .testTag("scan_bill_gallery_option")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = "Chọn ảnh từ thư viện",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = "Chọn ảnh từ thư viện",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Chọn ảnh bill hoặc ảnh chuyển khoản QR có sẵn",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }

    if (isScanningReceipt) {
        AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            title = {
                Text(
                    text = "Đang quét bill...",
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                    Text(
                        text = "AI đang đọc số tiền và thông tin từ hóa đơn / mã QR...",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        )
    }

    if (showAddSheet) {
        AddTransactionBottomSheet(
            wallets = uiState.activeWallets,
            categories = uiState.categories,
            editingTx = editingTx,
            receiptPrefill = uiState.receiptPrefill,
            onRequestReceiptScan = {
                showScanBillSheet = true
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
