package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.CategoryType
import com.example.data.local.entity.WalletEntity
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassSurface
import com.example.ui.components.glassInnerContainerColor
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TransferBlue
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.MainUiState
import com.example.util.Formatters

@Composable
fun WalletsAndSettingsScreen(
    uiState: MainUiState,
    themeMode: AppThemeMode,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    isSignedIn: Boolean,
    userEmail: String?,
    isSigningIn: Boolean,
    signInError: String?,
    isNotificationAccessEnabled: Boolean,
    showBudgetDialogExternal: Boolean,
    onDismissBudgetDialogExternal: () -> Unit,
    onSignInWithGoogle: () -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    onSaveWallet: (WalletEntity) -> Unit,
    onArchiveWallet: (WalletEntity) -> Unit,
    onSaveBudget: (Long?, Long) -> Unit,
    onDeleteBudget: (Long) -> Unit,
    onSaveAutoRule: (String, Long) -> Unit,
    onDeleteAutoRule: (Long) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenNotificationDebugger: () -> Unit,
    onExportJsonBackup: () -> Unit,
    onImportJsonBackup: () -> Unit,
    onBackupToDrive: () -> Unit,
    onRequestDriveRestore: () -> Unit,
    onConfirmDriveRestore: () -> Unit,
    onDismissDriveRestore: () -> Unit,
    onSyncWithDrive: () -> Unit,
    onToggleAutoDriveSync: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSection by rememberSaveable { mutableStateOf<SettingsSection?>(null) }

    var editingWallet by remember { mutableStateOf<WalletEntity?>(null) }
    var showWalletDialog by remember { mutableStateOf(false) }
    var showBudgetDialog by remember(showBudgetDialogExternal) { mutableStateOf(showBudgetDialogExternal) }
    var showRuleDialog by remember { mutableStateOf(false) }
    var showGuideDialog by remember { mutableStateOf(false) }

    LaunchedEffect(showBudgetDialogExternal) {
        if (showBudgetDialogExternal) {
            activeSection = SettingsSection.BUDGETS
        }
    }

    BackHandler(enabled = activeSection != null) {
        activeSection = null
    }

    val categoryMap = remember(uiState.categories) { uiState.categories.associateBy { it.id } }

    val accountSummary = if (isSignedIn) {
        userEmail?.takeIf { it.isNotBlank() } ?: "Đã đăng nhập Google"
    } else {
        "Đăng nhập Google để đồng bộ"
    }
    val walletSummary = "${uiState.activeWallets.size} ví đang hoạt động"
    val budgetSummary = if (uiState.budgets.isEmpty()) "Chưa đặt ngân sách tháng" else "${uiState.budgets.size} ngân sách đang theo dõi"
    val notifStatus = if (isNotificationAccessEnabled) "Đã bật đọc thông báo" else "Chưa bật quyền thông báo"
    val automationSummary = "$notifStatus • ${uiState.autoRules.size} quy tắc"
    val backupSummary = if (uiState.driveLastSyncAt > 0L) {
        "Google Drive: ${Formatters.formatDateTime(uiState.driveLastSyncAt)}"
    } else {
        "Google Drive & Tệp JSON"
    }

    AnimatedContent(
        targetState = activeSection,
        transitionSpec = {
            if (targetState != null) {
                (slideInHorizontally(tween(240)) { it / 3 } + fadeIn(tween(220))) togetherWith
                    (slideOutHorizontally(tween(200)) { -it / 4 } + fadeOut(tween(180)))
            } else {
                (slideInHorizontally(tween(240)) { -it / 3 } + fadeIn(tween(220))) togetherWith
                    (slideOutHorizontally(tween(200)) { it / 4 } + fadeOut(tween(180)))
            }
        },
        label = "settingsNavigation",
        modifier = modifier.fillMaxSize()
    ) { currentSection ->
        if (currentSection == null) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text(
                        text = "Cài đặt",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                }

                if (!isSignedIn) {
                    item {
                        GlassCard(
                            cornerRadius = 24.dp,
                            accentBorderColor = MaterialTheme.colorScheme.primary
                        ) {
                            Button(
                                onClick = onSignInWithGoogle,
                                enabled = !isSigningIn,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("settings_google_sign_in_button")
                            ) {
                                if (isSigningIn) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Đang đăng nhập Google...")
                                } else {
                                    Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Đăng nhập Google để đồng bộ")
                                }
                            }
                            if (!signInError.isNullOrBlank()) {
                                Spacer(modifier = Modifier.size(8.dp))
                                Surface(
                                    color = ExpenseCoral.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = signInError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ExpenseCoral,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    IosSettingsMenuRow(
                        icon = if (isSignedIn) Icons.Rounded.CloudSync else Icons.Rounded.AccountCircle,
                        badgeColors = listOf(TransferBlue, Color(0xFF2563EB)),
                        title = "Tài khoản",
                        subtitle = accountSummary,
                        onClick = { activeSection = SettingsSection.ACCOUNT },
                        testTag = "settings_section_account"
                    )
                }

                item {
                    IosSettingsMenuRow(
                        icon = Icons.Rounded.AccountBalanceWallet,
                        badgeColors = listOf(IncomeGreen, Color(0xFF059669)),
                        title = "Ví",
                        subtitle = walletSummary,
                        onClick = { activeSection = SettingsSection.WALLETS },
                        testTag = "settings_section_wallets"
                    )
                }

                item {
                    IosSettingsMenuRow(
                        icon = Icons.Rounded.Savings,
                        badgeColors = listOf(WarningAmber, Color(0xFFEA580C)),
                        title = "Hạn mức",
                        subtitle = budgetSummary,
                        onClick = { activeSection = SettingsSection.BUDGETS },
                        testTag = "settings_section_budgets"
                    )
                }

                item {
                    IosSettingsMenuRow(
                        icon = Icons.Rounded.NotificationsActive,
                        badgeColors = listOf(Color(0xFF8B5CF6), Color(0xFF6D28D9)),
                        title = "Tự động hóa",
                        subtitle = automationSummary,
                        onClick = { activeSection = SettingsSection.AUTOMATION },
                        testTag = "settings_section_automation"
                    )
                }

                item {
                    IosSettingsMenuRow(
                        icon = Icons.Rounded.Storage,
                        badgeColors = listOf(Color(0xFF06B6D4), Color(0xFF0E7490)),
                        title = "Sao lưu",
                        subtitle = backupSummary,
                        onClick = { activeSection = SettingsSection.BACKUP },
                        testTag = "settings_section_backup"
                    )
                }

                item {
                    ThemeModeSelectorCard(
                        themeMode = themeMode,
                        onSelectThemeMode = onSelectThemeMode
                    )
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    GlassSurface(
                        cornerRadius = 20.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { activeSection = null }
                                    .heightIn(min = 48.dp)
                                    .padding(horizontal = 8.dp)
                                    .testTag("settings_back_button"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = "Quay lại Cài đặt",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Cài đặt",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = currentSection.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 112.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        when (currentSection) {
                            SettingsSection.ACCOUNT -> AccountSectionContent(
                                uiState = uiState,
                                isSignedIn = isSignedIn,
                                userEmail = userEmail,
                                isSigningIn = isSigningIn,
                                signInError = signInError,
                                onSignInWithGoogle = onSignInWithGoogle,
                                onSyncNow = onSyncNow,
                                onSignOut = onSignOut
                            )

                            SettingsSection.WALLETS -> WalletsSectionContent(
                                uiState = uiState,
                                onAddWallet = {
                                    editingWallet = null
                                    showWalletDialog = true
                                },
                                onEditWallet = { wallet ->
                                    editingWallet = wallet
                                    showWalletDialog = true
                                },
                                onSaveWallet = onSaveWallet
                            )

                            SettingsSection.BUDGETS -> BudgetsSectionContent(
                                uiState = uiState,
                                categoryMap = categoryMap,
                                onAddBudget = { showBudgetDialog = true },
                                onDeleteBudget = onDeleteBudget
                            )

                            SettingsSection.AUTOMATION -> AutomationSectionContent(
                                uiState = uiState,
                                isNotificationAccessEnabled = isNotificationAccessEnabled,
                                categoryMap = categoryMap,
                                onOpenNotificationSettings = onOpenNotificationSettings,
                                onOpenBatterySettings = onOpenBatterySettings,
                                onOpenNotificationDebugger = onOpenNotificationDebugger,
                                onShowGuide = { showGuideDialog = true },
                                onAddRule = { showRuleDialog = true },
                                onDeleteAutoRule = onDeleteAutoRule
                            )

                            SettingsSection.BACKUP -> BackupSectionContent(
                                uiState = uiState,
                                onBackupToDrive = onBackupToDrive,
                                onRequestDriveRestore = onRequestDriveRestore,
                                onSyncWithDrive = onSyncWithDrive,
                                onToggleAutoDriveSync = onToggleAutoDriveSync,
                                onExportJsonBackup = onExportJsonBackup,
                                onImportJsonBackup = onImportJsonBackup,
                                onShowGuide = { showGuideDialog = true }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showWalletDialog) {
        WalletEditDialog(
            initial = editingWallet,
            onDismiss = { showWalletDialog = false },
            onSave = { wallet ->
                onSaveWallet(wallet)
                showWalletDialog = false
            },
            onArchive = { wallet ->
                onArchiveWallet(wallet)
                showWalletDialog = false
            }
        )
    }

    if (showBudgetDialog) {
        BudgetEditDialog(
            categories = uiState.categories.filter { it.type == CategoryType.EXPENSE.name },
            onDismiss = {
                showBudgetDialog = false
                onDismissBudgetDialogExternal()
            },
            onSave = { catId, amount ->
                onSaveBudget(catId, amount)
                showBudgetDialog = false
                onDismissBudgetDialogExternal()
            }
        )
    }

    if (showRuleDialog) {
        AutoRuleEditDialog(
            categories = uiState.categories,
            onDismiss = { showRuleDialog = false },
            onSave = { kw, catId ->
                onSaveAutoRule(kw, catId)
                showRuleDialog = false
            }
        )
    }

    if (showGuideDialog) {
        AlertDialog(
            onDismissRequest = { showGuideDialog = false },
            title = { Text("Hướng dẫn cấp quyền Android 13 - 15+") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "1. Lỗi nút quyền bị mờ (Android 13+):",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        "Vào Cài đặt → Ứng dụng → Sổ Thu Chi → Bấm dấu 3 chấm góc trên bên phải → Chọn \"Cho phép cài đặt bị hạn chế\".",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "2. Lỗi \"Sensitive notification content hidden\" (Android 15+):",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        "Nếu cài APK trực tiếp qua cáp USB, chạy lệnh ADB sau để mở khóa nội dung biến động số dư:\nadb shell cmd appops set --user 0 com.aistudio.sothuchi.kvrtxm RECEIVE_SENSITIVE_NOTIFICATIONS allow",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily)
                    )
                    Text(
                        "3. Tránh bị tắt ngầm:",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        "Bấm nút \"Pin nền\" để chuyển Sổ Thu Chi sang chế độ Không hạn chế pin.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showGuideDialog = false }) { Text("Đã hiểu") }
            }
        )
    }

    uiState.driveRestorePreview?.let { preview ->
        AlertDialog(
            onDismissRequest = onDismissDriveRestore,
            title = { Text("Khôi phục từ Google Drive?") },
            text = {
                Text(
                    "Tìm thấy bản sao lưu ngày ${Formatters.formatDateTime(preview.modifiedTimeMillis)}${formatByteSize(preview.sizeBytes)}. Dữ liệu hiện tại trên máy sẽ được thay thế bằng bản sao lưu này."
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmDriveRestore,
                    modifier = Modifier.testTag("confirm_drive_restore_button")
                ) {
                    Text("Khôi phục ngay")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissDriveRestore) {
                    Text("Hủy")
                }
            }
        )
    }
}

@Composable
private fun IosSettingsMenuRow(
    icon: ImageVector,
    badgeColors: List<Color>,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    GlassSurface(
        cornerRadius = 22.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 68.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(badgeColors)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Mở $title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun ThemeModeSelectorCard(
    themeMode: AppThemeMode,
    onSelectThemeMode: (AppThemeMode) -> Unit
) {
    GlassCard(cornerRadius = 22.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF6366F1), Color(0xFF8B5CF6))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Giao diện",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = when (themeMode) {
                            AppThemeMode.SYSTEM -> "Tự động theo hệ thống"
                            AppThemeMode.LIGHT -> "Chế độ nền sáng"
                            AppThemeMode.DARK -> "Chế độ nền tối"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            GlassSurface(
                cornerRadius = 16.dp,
                tintColor = glassInnerContainerColor(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        val selected = themeMode == mode
                        val icon = when (mode) {
                            AppThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                            AppThemeMode.LIGHT -> Icons.Rounded.LightMode
                            AppThemeMode.DARK -> Icons.Rounded.DarkMode
                        }
                        val bgColor = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color.Transparent
                        }
                        val fgColor = if (selected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(bgColor)
                                .clickable { onSelectThemeMode(mode) }
                                .padding(horizontal = 6.dp, vertical = 8.dp)
                                .testTag("theme_mode_${mode.storageKey}"),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = mode.label,
                                tint = fgColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = fgColor,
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
