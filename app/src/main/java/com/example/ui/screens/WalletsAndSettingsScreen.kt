package com.example.ui.screens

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.CategoryType
import com.example.data.local.entity.WalletEntity
import com.example.data.local.entity.WalletType
import com.example.service.parser.BankParserRegistry
import com.example.ui.components.iconForName
import com.example.ui.components.parseHexColor
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.CloudSyncState
import com.example.ui.viewmodel.MainUiState
import com.example.util.Formatters

@Composable
fun WalletsAndSettingsScreen(
    uiState: MainUiState,
    userEmail: String?,
    isNotificationAccessEnabled: Boolean,
    showBudgetDialogExternal: Boolean,
    onDismissBudgetDialogExternal: () -> Unit,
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
    modifier: Modifier = Modifier
) {
    var editingWallet by remember { mutableStateOf<WalletEntity?>(null) }
    var showWalletDialog by remember { mutableStateOf(false) }
    var showBudgetDialog by remember(showBudgetDialogExternal) { mutableStateOf(showBudgetDialogExternal) }
    var showRuleDialog by remember { mutableStateOf(false) }
    var showGuideDialog by remember { mutableStateOf(false) }

    val categoryMap = remember(uiState.categories) { uiState.categories.associateBy { it.id } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 0. Google Account & Cloud Sync Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tài khoản & Đồng bộ đám mây",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = userEmail?.takeIf { it.isNotBlank() } ?: "Đã đăng nhập bằng Google",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        when (uiState.cloudSyncState) {
                            is CloudSyncState.Syncing -> CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                            is CloudSyncState.Error -> Icon(
                                imageVector = Icons.Rounded.Warning,
                                contentDescription = "Lỗi đồng bộ",
                                tint = ExpenseCoral,
                                modifier = Modifier.size(20.dp)
                            )
                            is CloudSyncState.Synced -> Icon(
                                imageVector = Icons.Rounded.CloudDone,
                                contentDescription = "Đã đồng bộ",
                                tint = IncomeGreen,
                                modifier = Modifier.size(20.dp)
                            )
                            CloudSyncState.Idle -> Icon(
                                imageVector = Icons.Rounded.CloudSync,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    val syncStatusText = when (val s = uiState.cloudSyncState) {
                        CloudSyncState.Idle -> "Sẵn sàng đồng bộ với Firestore"
                        CloudSyncState.Syncing -> "Đang đồng bộ dữ liệu lên đám mây..."
                        is CloudSyncState.Synced -> "Đã đồng bộ an toàn (${Formatters.formatDateTime(s.timestampMillis)})"
                        is CloudSyncState.Error -> "Lỗi đồng bộ: ${s.message}"
                    }
                    Text(
                        text = syncStatusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (uiState.cloudSyncState is CloudSyncState.Error) ExpenseCoral else MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onSyncNow,
                            enabled = uiState.cloudSyncState !is CloudSyncState.Syncing,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sync_now_button")
                        ) {
                            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Đồng bộ ngay")
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Đăng xuất")
                        }
                    }
                }
            }
        }

        // 1. Wallets Section
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Quản lý Ví & Ngân hàng", style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(
                            onClick = {
                                editingWallet = null
                                showWalletDialog = true
                            },
                            modifier = Modifier.testTag("add_wallet_button"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Thêm ví")
                        }
                    }

                    uiState.activeWallets.forEach { wallet ->
                        val color = parseHexColor(wallet.colorHex)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    editingWallet = wallet
                                    showWalletDialog = true
                                }
                                .testTag("wallet_row_${wallet.id}"),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(color.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = iconForName(wallet.iconName),
                                        contentDescription = wallet.name,
                                        tint = color,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(wallet.name, style = MaterialTheme.typography.titleSmall)
                                    val sub = buildList {
                                        add(runCatching { WalletType.valueOf(wallet.type).labelVi }.getOrDefault(wallet.type))
                                        wallet.linkedPackageName?.let { pkg ->
                                            BankParserRegistry.findBankInfo(pkg)?.let { add("Liên kết ${it.displayName}") }
                                        }
                                        wallet.accountSuffix?.takeIf { it.isNotBlank() }?.let { add("*$it") }
                                    }.joinToString(" • ")
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = if (uiState.hideBalances) "••••" else Formatters.formatVnd(wallet.balance),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Notification Listener & Android Setup Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Tự động đọc biến động số dư", style = MaterialTheme.typography.titleMedium)
                        }
                        IconButton(
                            onClick = { showGuideDialog = true },
                            modifier = Modifier.testTag("notification_guide_button")
                        ) {
                            Icon(Icons.Rounded.HelpOutline, contentDescription = "Hướng dẫn Android 13+/15+")
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isNotificationAccessEnabled) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = if (isNotificationAccessEnabled) IncomeGreen else WarningAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isNotificationAccessEnabled) {
                                "Đã bật quyền đọc thông báo ngân hàng"
                            } else {
                                "Chưa bật quyền truy cập thông báo"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isNotificationAccessEnabled) IncomeGreen else WarningAmber
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onOpenNotificationSettings,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_notification_settings_button")
                        ) {
                            Text(if (isNotificationAccessEnabled) "Cài đặt quyền" else "Bật quyền ngay")
                        }
                        OutlinedButton(
                            onClick = onOpenBatterySettings,
                            modifier = Modifier.testTag("open_battery_settings_button")
                        ) {
                            Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Pin nền")
                        }
                    }

                    OutlinedButton(
                        onClick = onOpenNotificationDebugger,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_notification_debugger_button")
                    ) {
                        Icon(Icons.Rounded.BugReport, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Nhật ký thông báo (${uiState.notificationLogs.size})")
                    }
                }
            }
        }

        // 3. Auto-Categorize Rules
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AutoFixHigh,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Quy tắc phân loại tự động", style = MaterialTheme.typography.titleMedium)
                        }
                        OutlinedButton(
                            onClick = { showRuleDialog = true },
                            modifier = Modifier.testTag("add_rule_button"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Thêm")
                        }
                    }

                    if (uiState.autoRules.isEmpty()) {
                        Text(
                            text = "Chưa có quy tắc từ khóa nào.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        uiState.autoRules.forEach { rule ->
                            val cat = categoryMap[rule.categoryId]
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "\"${rule.keyword}\" → ${cat?.name ?: "Khác"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { onDeleteAutoRule(rule.id) },
                                    modifier = Modifier.testTag("delete_rule_${rule.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "Xóa quy tắc",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Monthly Budgets Manager
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Savings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Ngân sách ${Formatters.formatMonthLabel(uiState.selectedMonthYear)}",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        OutlinedButton(
                            onClick = { showBudgetDialog = true },
                            modifier = Modifier.testTag("add_budget_button"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Đặt hạn mức")
                        }
                    }

                    if (uiState.budgets.isEmpty()) {
                        Text(
                            text = "Đặt ngân sách tổng tháng để tính Hạn mức an toàn mỗi ngày.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        uiState.budgets.forEach { budget ->
                            val label = budget.categoryId?.let { categoryMap[it]?.name } ?: "Tổng chi tiêu tháng"
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(label, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = Formatters.formatVnd(budget.amountLimit),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(onClick = { onDeleteBudget(budget.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Xóa ngân sách")
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Offline Backup & Restore (SAF)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Sao lưu & Khôi phục (Offline JSON)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Lưu file .json trực tiếp vào bộ nhớ máy hoặc Google Drive cá nhân thông qua trình chọn tệp Android, không cần máy chủ.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onExportJsonBackup,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_json_button")
                        ) {
                            Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Xuất JSON")
                        }
                        OutlinedButton(
                            onClick = onImportJsonBackup,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("import_json_button")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Khôi phục")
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WalletEditDialog(
    initial: WalletEntity?,
    onDismiss: () -> Unit,
    onSave: (WalletEntity) -> Unit,
    onArchive: (WalletEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var balanceText by remember { mutableStateOf(initial?.balance?.toString() ?: "0") }
    var walletType by remember {
        mutableStateOf(runCatching { WalletType.valueOf(initial?.type ?: WalletType.BANK.name) }.getOrDefault(WalletType.BANK))
    }
    var selectedPackage by remember { mutableStateOf(initial?.linkedPackageName) }
    var accountSuffix by remember { mutableStateOf(initial?.accountSuffix ?: "") }
    var bankDropdownExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Thêm ví mới" else "Sửa ví") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Tên ví (VD: Vietcombank, MoMo)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = balanceText,
                    onValueChange = { balanceText = it.filter { ch -> ch.isDigit() || ch == '-' } },
                    label = { Text("Số dư hiện tại (VNĐ)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(WalletType.entries) { wt ->
                        FilterChip(
                            selected = walletType == wt,
                            onClick = { walletType = wt },
                            label = { Text(wt.labelVi) }
                        )
                    }
                }
                ExposedDropdownMenuBox(
                    expanded = bankDropdownExpanded,
                    onExpandedChange = { bankDropdownExpanded = !bankDropdownExpanded }
                ) {
                    val selectedBankName = BankParserRegistry.supportedBanks
                        .firstOrNull { it.packageName == selectedPackage }?.displayName ?: "Không liên kết app"
                    OutlinedTextField(
                        value = selectedBankName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Liên kết thông báo ngân hàng") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = bankDropdownExpanded) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = bankDropdownExpanded,
                        onDismissRequest = { bankDropdownExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Không liên kết app") },
                            onClick = {
                                selectedPackage = null
                                bankDropdownExpanded = false
                            }
                        )
                        BankParserRegistry.supportedBanks.forEach { bank ->
                            DropdownMenuItem(
                                text = { Text("${bank.displayName} (${bank.packageName})") },
                                onClick = {
                                    selectedPackage = bank.packageName
                                    if (name.isBlank()) name = bank.displayName
                                    walletType = bank.walletType
                                    bankDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
                if (selectedPackage != null) {
                    OutlinedTextField(
                        value = accountSuffix,
                        onValueChange = { accountSuffix = it.filter(Char::isDigit).take(4) },
                        label = { Text("4 số cuối TK (tùy chọn)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val balance = balanceText.toLongOrNull() ?: 0L
                    val bankInfo = selectedPackage?.let { BankParserRegistry.findBankInfo(it) }
                    val iconName = when (walletType) {
                        WalletType.CASH -> "payments"
                        WalletType.BANK -> "account_balance"
                        WalletType.E_WALLET -> "smartphone"
                        WalletType.CREDIT -> "credit_card"
                    }
                    onSave(
                        WalletEntity(
                            id = initial?.id ?: 0L,
                            name = name.trim(),
                            type = walletType.name,
                            balance = balance,
                            initialBalance = initial?.initialBalance ?: balance,
                            linkedPackageName = selectedPackage,
                            accountSuffix = accountSuffix.takeIf { it.isNotBlank() },
                            iconName = initial?.iconName ?: iconName,
                            colorHex = bankInfo?.defaultColorHex ?: initial?.colorHex ?: "#0F6B5E",
                            isArchived = false
                        )
                    )
                },
                enabled = name.isNotBlank()
            ) {
                Text("Lưu")
            }
        },
        dismissButton = {
            Row {
                if (initial != null && initial.id != 1L) {
                    TextButton(onClick = { onArchive(initial) }) {
                        Text("Ẩn ví", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Hủy") }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BudgetEditDialog(
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (Long?, Long) -> Unit
) {
    var selectedCategoryId by remember { mutableStateOf<Long?>(null) }
    var amountText by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Đặt ngân sách tháng") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                    val label = selectedCategoryId?.let { id -> categories.firstOrNull { it.id == id }?.name }
                        ?: "Tổng chi tiêu cả tháng"
                    OutlinedTextField(
                        value = label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Phạm vi ngân sách") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Tổng chi tiêu cả tháng") },
                            onClick = {
                                selectedCategoryId = null
                                expanded = false
                            }
                        )
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.name) },
                                onClick = {
                                    selectedCategoryId = cat.id
                                    expanded = false
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit) },
                    label = { Text("Hạn mức tối đa (VNĐ)") },
                    placeholder = { Text("VD: 8000000") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val amount = amountText.toLongOrNull() ?: 0L
            Button(
                onClick = { onSave(selectedCategoryId, amount) },
                enabled = amount > 0L
            ) {
                Text("Lưu")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AutoRuleEditDialog(
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (String, Long) -> Unit
) {
    var keyword by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(categories.firstOrNull()) }
    var expanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Thêm quy tắc phân loại") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = keyword,
                    onValueChange = { keyword = it },
                    label = { Text("Từ khóa trong nội dung CK") },
                    placeholder = { Text("VD: HIGHLANDS, GRAB, EVN") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                    OutlinedTextField(
                        value = selectedCategory?.name ?: "Chọn danh mục",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Gán vào danh mục") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.name) },
                                onClick = {
                                    selectedCategory = cat
                                    expanded = false
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    selectedCategory?.let { onSave(keyword, it.id) }
                },
                enabled = keyword.isNotBlank() && selectedCategory != null
            ) {
                Text("Lưu")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy") }
        }
    )
}
