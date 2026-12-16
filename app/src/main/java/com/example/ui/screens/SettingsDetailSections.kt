package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.WalletEntity
import com.example.data.local.entity.WalletType
import com.example.service.parser.BankAppGroup
import com.example.service.parser.BankParserRegistry
import com.example.service.parser.SupportedBankApp
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassSurface
import com.example.ui.components.glassContainerColor
import com.example.ui.components.glassInnerContainerColor
import com.example.ui.components.iconForName
import com.example.ui.components.parseHexColor
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.CloudSyncState
import com.example.ui.viewmodel.DriveSyncState
import com.example.ui.viewmodel.MainUiState
import com.example.util.Formatters

internal enum class SettingsSection(val key: String, val title: String) {
    ACCOUNT("account", "Tài khoản"),
    WALLETS("wallets", "Ví"),
    BUDGETS("budgets", "Hạn mức"),
    AUTOMATION("automation", "Tự động hóa"),
    BACKUP("backup", "Sao lưu")
}

internal fun formatByteSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    return if (bytes < 1024L) {
        " ($bytes B)"
    } else {
        val kb = bytes / 1024.0
        String.format(java.util.Locale.US, " (%.1f KB)", kb)
    }
}

@Composable
internal fun AccountSectionContent(
    uiState: MainUiState,
    isSignedIn: Boolean,
    userEmail: String?,
    isSigningIn: Boolean,
    signInError: String?,
    onSignInWithGoogle: () -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit
) {
    GlassCard {
        if (!isSignedIn) {
            Text(
                text = "Đồng bộ tài khoản Google",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(
                text = "Dữ liệu đang lưu cục bộ trên máy. Đăng nhập để đồng bộ ví và giao dịch an toàn giữa các thiết bị.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.size(12.dp))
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
                Spacer(modifier = Modifier.size(10.dp))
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
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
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
                        text = userEmail?.takeIf { it.isNotBlank() } ?: "Đồng bộ đám mây Firestore",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    val syncText = when (val s = uiState.cloudSyncState) {
                        CloudSyncState.Idle -> "Sẵn sàng đồng bộ"
                        CloudSyncState.Syncing -> "Đang đồng bộ dữ liệu..."
                        is CloudSyncState.Synced -> "Đã đồng bộ (${Formatters.formatDateTime(s.timestampMillis)})"
                        is CloudSyncState.Error -> "Lỗi đồng bộ: ${s.message}"
                    }
                    Text(
                        text = syncText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (uiState.cloudSyncState is CloudSyncState.Error) {
                            ExpenseCoral
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                when (uiState.cloudSyncState) {
                    is CloudSyncState.Syncing -> CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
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
                    CloudSyncState.Idle -> Unit
                }
            }

            Spacer(modifier = Modifier.size(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onSyncNow,
                    enabled = uiState.cloudSyncState !is CloudSyncState.Syncing,
                    shape = RoundedCornerShape(14.dp),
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
                    shape = RoundedCornerShape(14.dp),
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

@Composable
internal fun WalletsSectionContent(
    uiState: MainUiState,
    onAddWallet: () -> Unit,
    onEditWallet: (WalletEntity) -> Unit,
    onSaveWallet: (WalletEntity) -> Unit
) {
    var showDirectorySheet by remember { mutableStateOf(false) }

    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Quản lý Ví & Ngân hàng",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            OutlinedButton(
                onClick = onAddWallet,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("add_wallet_button"),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Thêm ví")
            }
        }

        Spacer(modifier = Modifier.size(10.dp))

        GlassSurface(
            cornerRadius = 16.dp,
            tintColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.09f),
            shadowElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { showDirectorySheet = true }
                .testTag("open_bank_directory_button")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccountBalance,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Danh bạ ${BankParserRegistry.supportedBanks.size} app tài chính phổ biến",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Ngân hàng lớn, ngân hàng số, ví điện tử & tài chính tiêu dùng",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Mở danh bạ app tài chính",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        Spacer(modifier = Modifier.size(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            uiState.activeWallets.forEach { wallet ->
                val color = parseHexColor(wallet.colorHex)
                GlassSurface(
                    cornerRadius = 16.dp,
                    tintColor = glassInnerContainerColor(),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onEditWallet(wallet) }
                        .testTag("wallet_row_${wallet.id}")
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
                                .clip(RoundedCornerShape(12.dp))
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
                            Text(
                                text = wallet.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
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

    if (showDirectorySheet) {
        PopularFinancialAppsSheet(
            linkedPackages = uiState.activeWallets.mapNotNull { it.linkedPackageName }.toSet(),
            onAddBankApp = { app ->
                val iconName = when (app.walletType) {
                    WalletType.CASH -> "payments"
                    WalletType.BANK -> "account_balance"
                    WalletType.E_WALLET -> "smartphone"
                    WalletType.CREDIT -> "credit_card"
                }
                onSaveWallet(
                    WalletEntity(
                        id = 0L,
                        name = app.displayName,
                        type = app.walletType.name,
                        balance = 0L,
                        initialBalance = 0L,
                        linkedPackageName = app.packageName,
                        accountSuffix = null,
                        iconName = iconName,
                        colorHex = app.defaultColorHex,
                        isArchived = false
                    )
                )
            },
            onDismiss = { showDirectorySheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PopularFinancialAppsSheet(
    linkedPackages: Set<String>,
    onAddBankApp: (SupportedBankApp) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf<BankAppGroup?>(null) }

    val filteredApps = remember(query, selectedGroup) {
        val q = query.trim().lowercase()
        BankParserRegistry.supportedBanks.filter { app ->
            val groupMatch = selectedGroup == null || app.group == selectedGroup
            val queryMatch = q.isEmpty() ||
                app.displayName.lowercase().contains(q) ||
                app.subtitle.lowercase().contains(q) ||
                app.packageName.lowercase().contains(q)
            groupMatch && queryMatch
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = glassContainerColor(alphaOverride = 0.96f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "App tài chính phổ biến",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Chọn nhanh để thêm ví & tự động đọc thông báo (${BankParserRegistry.supportedBanks.size} app)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("close_bank_directory_button")
                ) {
                    Text("Xong")
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Tìm Vietcombank, BIDV, Cake, MoMo, FE Credit...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Xóa tìm kiếm")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bank_directory_search_input")
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = selectedGroup == null,
                        onClick = { selectedGroup = null },
                        label = { Text("Tất cả (${BankParserRegistry.supportedBanks.size})") },
                        modifier = Modifier.testTag("bank_group_all")
                    )
                }
                items(BankAppGroup.entries, key = { it.name }) { group ->
                    val count = remember(group) { BankParserRegistry.supportedBanks.count { it.group == group } }
                    FilterChip(
                        selected = selectedGroup == group,
                        onClick = { selectedGroup = if (selectedGroup == group) null else group },
                        label = { Text("${group.labelVi} ($count)") },
                        modifier = Modifier.testTag("bank_group_${group.name.lowercase()}")
                    )
                }
            }

            if (filteredApps.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Không tìm thấy ứng dụng phù hợp với \"$query\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 440.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 8.dp)
                ) {
                    items(filteredApps, key = { it.packageName }) { app ->
                        val color = parseHexColor(app.defaultColorHex)
                        val isLinked = app.packageName in linkedPackages
                        val iconName = when (app.walletType) {
                            WalletType.CASH -> "payments"
                            WalletType.BANK -> "account_balance"
                            WalletType.E_WALLET -> "smartphone"
                            WalletType.CREDIT -> "credit_card"
                        }
                        GlassSurface(
                            cornerRadius = 16.dp,
                            tintColor = glassInnerContainerColor(),
                            shadowElevation = 0.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(color.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = iconForName(iconName),
                                        contentDescription = app.displayName,
                                        tint = color,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val desc = if (app.subtitle.isNotBlank()) {
                                        "${app.group.labelVi} • ${app.subtitle}"
                                    } else {
                                        app.group.labelVi
                                    }
                                    Text(
                                        text = desc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isLinked) {
                                    Surface(
                                        color = IncomeGreen.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, IncomeGreen.copy(alpha = 0.35f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "Đã thêm ví",
                                                tint = IncomeGreen,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "Đã thêm",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = IncomeGreen
                                            )
                                        }
                                    }
                                } else {
                                    FilledTonalButton(
                                        onClick = { onAddBankApp(app) },
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("quick_add_bank_${app.packageName}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Thêm")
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

@Composable
internal fun BudgetsSectionContent(
    uiState: MainUiState,
    categoryMap: Map<Long, CategoryEntity>,
    onAddBudget: () -> Unit,
    onDeleteBudget: (Long) -> Unit
) {
    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Ngân sách ${Formatters.formatMonthLabel(uiState.selectedMonthYear)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            OutlinedButton(
                onClick = onAddBudget,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("add_budget_button"),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Đặt hạn mức")
            }
        }

        Spacer(modifier = Modifier.size(10.dp))

        if (uiState.budgets.isEmpty()) {
            Text(
                text = "Đặt ngân sách tổng tháng để tính Hạn mức an toàn mỗi ngày.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                uiState.budgets.forEach { budget ->
                    val label = budget.categoryId?.let { categoryMap[it]?.name } ?: "Tổng chi tiêu tháng"
                    GlassSurface(
                        cornerRadius = 16.dp,
                        tintColor = glassInnerContainerColor(),
                        shadowElevation = 0.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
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
}

@Composable
internal fun AutomationSectionContent(
    uiState: MainUiState,
    isNotificationAccessEnabled: Boolean,
    categoryMap: Map<Long, CategoryEntity>,
    onOpenNotificationSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenNotificationDebugger: () -> Unit,
    onShowGuide: () -> Unit,
    onAddRule: () -> Unit,
    onDeleteAutoRule: (Long) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Đọc biến động số dư",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(
                    onClick = onShowGuide,
                    modifier = Modifier.testTag("notification_guide_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = "Hướng dẫn Android 13+/15+")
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

            Spacer(modifier = Modifier.size(6.dp))
            Text(
                text = "Hỗ trợ tự động đọc ${BankParserRegistry.supportedBanks.size} ứng dụng ngân hàng lớn, ngân hàng số, ví điện tử và tài chính tiêu dùng.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.size(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenNotificationSettings,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_notification_settings_button")
                ) {
                    Text(if (isNotificationAccessEnabled) "Cài đặt quyền" else "Bật quyền ngay")
                }
                OutlinedButton(
                    onClick = onOpenBatterySettings,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("open_battery_settings_button")
                ) {
                    Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Pin nền")
                }
            }

            Spacer(modifier = Modifier.size(8.dp))

            OutlinedButton(
                onClick = onOpenNotificationDebugger,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("open_notification_debugger_button")
            ) {
                Icon(Icons.Rounded.BugReport, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Nhật ký thông báo (${uiState.notificationLogs.size})")
            }
        }

        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.AutoFixHigh,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Quy tắc phân loại tự động",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                OutlinedButton(
                    onClick = onAddRule,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("add_rule_button"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Thêm")
                }
            }

            Spacer(modifier = Modifier.size(10.dp))

            if (uiState.autoRules.isEmpty()) {
                Text(
                    text = "Chưa có quy tắc từ khóa nào.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    uiState.autoRules.forEach { rule ->
                        val cat = categoryMap[rule.categoryId]
                        GlassSurface(
                            cornerRadius = 14.dp,
                            tintColor = glassInnerContainerColor(),
                            shadowElevation = 0.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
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
    }
}

@Composable
internal fun BackupSectionContent(
    uiState: MainUiState,
    onBackupToDrive: () -> Unit,
    onRequestDriveRestore: () -> Unit,
    onSyncWithDrive: () -> Unit,
    onToggleAutoDriveSync: (Boolean) -> Unit,
    onExportJsonBackup: () -> Unit,
    onImportJsonBackup: () -> Unit,
    onShowGuide: () -> Unit
) {
    val isDriveWorking = uiState.driveSyncState is DriveSyncState.Working
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        GlassCard(accentBorderColor = MaterialTheme.colorScheme.primary) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudSync,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sao lưu & Đồng bộ Google Drive",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    val driveStatusText = when (val ds = uiState.driveSyncState) {
                        is DriveSyncState.Working -> ds.actionLabel
                        is DriveSyncState.Error -> ds.message
                        is DriveSyncState.Synced -> "${ds.message} • ${Formatters.formatDateTime(ds.timestampMillis)}${formatByteSize(ds.sizeBytes)}"
                        DriveSyncState.Idle -> if (uiState.driveLastSyncAt > 0L) {
                            "Bản sao lưu gần nhất: ${Formatters.formatDateTime(uiState.driveLastSyncAt)}${formatByteSize(uiState.driveLastBackupSize)}"
                        } else {
                            "Lưu an toàn trong bộ nhớ riêng trên Google Drive cá nhân."
                        }
                    }
                    Text(
                        text = driveStatusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (uiState.driveSyncState is DriveSyncState.Error) {
                            ExpenseCoral
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                if (isDriveWorking) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else if (uiState.driveSyncState is DriveSyncState.Synced || uiState.driveLastSyncAt > 0L) {
                    Icon(
                        imageVector = Icons.Rounded.CloudDone,
                        contentDescription = "Đã sao lưu Google Drive",
                        tint = IncomeGreen,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.size(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onBackupToDrive,
                    enabled = !isDriveWorking,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("drive_backup_now_button")
                ) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sao lưu Drive")
                }
                OutlinedButton(
                    onClick = onRequestDriveRestore,
                    enabled = !isDriveWorking,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("drive_restore_button")
                ) {
                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Khôi phục")
                }
            }

            Spacer(modifier = Modifier.size(8.dp))

            OutlinedButton(
                onClick = onSyncWithDrive,
                enabled = !isDriveWorking,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("drive_sync_now_button")
            ) {
                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Đồng bộ thông minh Google Drive")
            }

            Spacer(modifier = Modifier.size(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = !isDriveWorking) {
                        onToggleAutoDriveSync(!uiState.autoDriveSyncEnabled)
                    }
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tự động đồng bộ Google Drive",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Tự sao lưu khi dữ liệu thu chi có thay đổi",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = uiState.autoDriveSyncEnabled,
                    onCheckedChange = onToggleAutoDriveSync,
                    enabled = !isDriveWorking,
                    modifier = Modifier.testTag("drive_auto_sync_switch")
                )
            }
        }

        GlassCard {
            Text(
                text = "Sao lưu tệp JSON trên thiết bị",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.size(4.dp))
            Text(
                text = "Lưu file .json trực tiếp vào bộ nhớ máy qua trình chọn tệp Android.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.size(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onExportJsonBackup,
                    shape = RoundedCornerShape(14.dp),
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
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("import_json_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Khôi phục")
                }
            }
            Spacer(modifier = Modifier.size(8.dp))
            OutlinedButton(
                onClick = onShowGuide,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("backup_android_guide_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Hướng dẫn cấp quyền Android 13 - 15+")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WalletEditDialog(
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
                                text = { Text("${bank.displayName} • ${bank.group.labelVi}") },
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
internal fun BudgetEditDialog(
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
internal fun AutoRuleEditDialog(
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
