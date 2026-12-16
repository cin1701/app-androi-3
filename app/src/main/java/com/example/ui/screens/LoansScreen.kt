package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.LoanDirection
import com.example.data.local.entity.LoanEntity
import com.example.data.local.entity.LoanSourceType
import com.example.data.local.entity.LoanStatus
import com.example.data.local.entity.WalletEntity
import com.example.data.local.entity.monthlyInstallmentAmount
import com.example.data.local.entity.remainingAmount
import com.example.data.local.entity.totalMonthlyFeeAmount
import com.example.data.local.entity.totalPayableAmount
import com.example.service.LoanReminderScheduler
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassSurface
import com.example.ui.components.glassContainerColor
import com.example.ui.components.glassInnerContainerColor
import com.example.ui.components.glassSpecularBorder
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TransferBlue
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.MainUiState
import com.example.util.Formatters

enum class LoanFilter(val label: String) {
    ALL("Tất cả"),
    BORROW("Đi vay / Trả góp"),
    LEND("Cho vay"),
    DUE_SOON("Sắp đến hạn"),
    COMPLETED("Đã tất toán")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoansScreen(
    uiState: MainUiState,
    onSaveLoan: (LoanEntity, Boolean) -> Unit,
    onRecordPayment: (Long, Long, Boolean, Long?, Boolean) -> Unit,
    onToggleReminder: (Long, Boolean) -> Unit,
    onDeleteLoan: (Long) -> Unit,
    showAddSheetExternal: Boolean,
    onDismissAddSheetExternal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedFilter by remember { mutableStateOf(LoanFilter.ALL) }
    var editingLoan by remember { mutableStateOf<LoanEntity?>(null) }
    var showFormSheet by remember { mutableStateOf(false) }
    var paymentTargetLoan by remember { mutableStateOf<LoanEntity?>(null) }
    var deleteTargetLoan by remember { mutableStateOf<LoanEntity?>(null) }

    var hasNotifPermission by remember {
        mutableStateOf(LoanReminderScheduler.hasNotificationPermission(context))
    }
    var pendingReminderLoanId by remember { mutableStateOf<Long?>(null) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted || LoanReminderScheduler.hasNotificationPermission(context)
        val targetId = pendingReminderLoanId
        pendingReminderLoanId = null
        if (granted && targetId != null) {
            onToggleReminder(targetId, true)
        }
    }

    val isFormOpen = showFormSheet || showAddSheetExternal

    val filteredLoans = remember(uiState.loans, uiState.dueSoonLoans, selectedFilter) {
        val dueSoonIds = uiState.dueSoonLoans.map { it.id }.toSet()
        when (selectedFilter) {
            LoanFilter.ALL -> uiState.loans
            LoanFilter.BORROW -> uiState.loans.filter { it.direction == LoanDirection.BORROW.name }
            LoanFilter.LEND -> uiState.loans.filter { it.direction == LoanDirection.LEND.name }
            LoanFilter.DUE_SOON -> uiState.loans.filter { it.id in dueSoonIds }
            LoanFilter.COMPLETED -> uiState.loans.filter { it.status == LoanStatus.COMPLETED.name }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Summary Glass Hero Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xE81E3A5F),
                                Color(0xEB0F4C5C),
                                Color(0xF00A2E36)
                            )
                        )
                    )
                    .glassSpecularBorder(cornerRadius = 24.dp)
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Vay, Cho vay & Trả góp",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "${uiState.loans.count { it.status == LoanStatus.ACTIVE.name }} khoản đang theo dõi • ${uiState.dueSoonLoans.size} nhắc hạn",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFBAE6FD)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    editingLoan = null
                                    showFormSheet = true
                                }
                                .testTag("loans_header_add_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Thêm khoản vay",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Thêm mới",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LoanSummaryMiniTile(
                            label = "Đang vay / Nợ",
                            value = if (uiState.hideBalances) "••••" else Formatters.formatCompactVnd(uiState.totalBorrowedRemaining),
                            valueColor = Color(0xFFFCA5A5),
                            modifier = Modifier.weight(1f)
                        )
                        LoanSummaryMiniTile(
                            label = "Đang cho vay",
                            value = if (uiState.hideBalances) "••••" else Formatters.formatCompactVnd(uiState.totalLentRemaining),
                            valueColor = Color(0xFF6EE7B7),
                            modifier = Modifier.weight(1f)
                        )
                        LoanSummaryMiniTile(
                            label = "Góp mỗi tháng",
                            value = if (uiState.hideBalances) "••••" else Formatters.formatCompactVnd(uiState.totalMonthlyInstallmentDue),
                            valueColor = Color(0xFFFDE68A),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 2. Notification Permission Prompt (Android 13+ when active reminders exist)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !hasNotifPermission &&
            uiState.loans.any { it.status == LoanStatus.ACTIVE.name && it.reminderEnabled }
        ) {
            item {
                GlassSurface(
                    cornerRadius = 18.dp,
                    tintColor = WarningAmber.copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = WarningAmber
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Cho phép thông báo nhắc hạn",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Bật quyền thông báo để máy tự nhắc khi gần ngày đóng trả góp hoặc thu nợ.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("grant_loan_notif_button")
                        ) {
                            Text("Bật ngay")
                        }
                    }
                }
            }
        }

        // 3. Filter Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(LoanFilter.entries, key = { it.name }) { filter ->
                    val countSuffix = when (filter) {
                        LoanFilter.DUE_SOON -> if (uiState.dueSoonLoans.isNotEmpty()) " (${uiState.dueSoonLoans.size})" else ""
                        else -> ""
                    }
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text("${filter.label}$countSuffix") },
                        modifier = Modifier.testTag("loan_filter_${filter.name.lowercase()}")
                    )
                }
            }
        }

        // 4. Empty State or List
        if (filteredLoans.isEmpty()) {
            item {
                GlassCard(cornerRadius = 22.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Payments,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Text(
                            text = if (uiState.loans.isEmpty()) {
                                "Chưa có khoản vay hoặc cho vay"
                            } else {
                                "Không có khoản nào trong mục này"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Theo dõi tiền vay người quen, ngân hàng, ví vay nhanh (MoMo Ví Trả Sau, SPayLater...), phí trả góp hàng tháng và tự động nhắc hạn.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                editingLoan = null
                                showFormSheet = true
                            },
                            modifier = Modifier.testTag("empty_add_loan_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Thêm khoản vay / trả góp")
                        }
                    }
                }
            }
        } else {
            items(filteredLoans, key = { it.id }) { loan ->
                LoanItemCard(
                    loan = loan,
                    hideBalances = uiState.hideBalances,
                    onPayClick = { paymentTargetLoan = loan },
                    onEditClick = {
                        editingLoan = loan
                        showFormSheet = true
                    },
                    onDeleteClick = { deleteTargetLoan = loan },
                    onToggleReminder = { enabled ->
                        if (enabled &&
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !LoanReminderScheduler.hasNotificationPermission(context)
                        ) {
                            pendingReminderLoanId = loan.id
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onToggleReminder(loan.id, enabled)
                        }
                    }
                )
            }
        }
    }

    if (isFormOpen) {
        LoanFormBottomSheet(
            wallets = uiState.activeWallets,
            editingLoan = editingLoan,
            onDismiss = {
                showFormSheet = false
                editingLoan = null
                onDismissAddSheetExternal()
            },
            onSave = { loan, createInitialTx ->
                onSaveLoan(loan, createInitialTx)
                showFormSheet = false
                editingLoan = null
                onDismissAddSheetExternal()
                if (loan.reminderEnabled &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !LoanReminderScheduler.hasNotificationPermission(context)
                ) {
                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        )
    }

    paymentTargetLoan?.let { loan ->
        LoanPaymentDialog(
            loan = loan,
            wallets = uiState.activeWallets,
            onDismiss = { paymentTargetLoan = null },
            onConfirm = { amount, markPeriod, walletId, createTx ->
                onRecordPayment(loan.id, amount, markPeriod, walletId, createTx)
                paymentTargetLoan = null
            }
        )
    }

    deleteTargetLoan?.let { loan ->
        AlertDialog(
            onDismissRequest = { deleteTargetLoan = null },
            title = { Text("Xóa khoản vay?") },
            text = {
                Text("Bạn chắc chắn muốn xóa \"${loan.title}\" (${loan.counterpartyName})? Các giao dịch ví đã ghi trước đó vẫn được giữ nguyên.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteLoan(loan.id)
                        deleteTargetLoan = null
                    }
                ) {
                    Text("Xóa", color = ExpenseCoral)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTargetLoan = null }) {
                    Text("Hủy")
                }
            }
        )
    }
}

@Composable
private fun LoanSummaryMiniTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = Color.White.copy(alpha = 0.12f),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFD9ECE7),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LoanItemCard(
    loan: LoanEntity,
    hideBalances: Boolean,
    onPayClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onToggleReminder: (Boolean) -> Unit
) {
    val isBorrow = loan.direction == LoanDirection.BORROW.name
    val isCompleted = loan.status == LoanStatus.COMPLETED.name
    val sourceEnum = remember(loan.sourceType) {
        LoanSourceType.entries.firstOrNull { it.name == loan.sourceType } ?: LoanSourceType.PERSON
    }
    val sourceIcon: ImageVector = when (sourceEnum) {
        LoanSourceType.PERSON -> Icons.Rounded.Person
        LoanSourceType.BANK -> Icons.Rounded.AccountBalance
        LoanSourceType.QUICK_LOAN_WALLET -> Icons.Rounded.AccountBalanceWallet
    }
    val directionColor = if (isBorrow) ExpenseCoral else IncomeGreen
    val totalPayable = loan.totalPayableAmount()
    val remaining = loan.remainingAmount()
    val monthlyPayment = loan.monthlyInstallmentAmount()
    val progress = if (totalPayable > 0L) (loan.paidAmount.toFloat() / totalPayable.toFloat()).coerceIn(0f, 1f) else 1f
    val daysLeft = Formatters.daysUntilDue(loan.nextDueDateMillis)

    val dueColor = when {
        isCompleted -> IncomeGreen
        daysLeft < 0 -> ExpenseCoral
        daysLeft <= loan.reminderDaysBefore -> WarningAmber
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val dueLabel = when {
        isCompleted -> "Đã tất toán hoàn tất"
        daysLeft < 0 -> "Quá hạn ${-daysLeft} ngày (${Formatters.formatDateShort(loan.nextDueDateMillis)})"
        daysLeft == 0 -> "Đến hạn hôm nay (${Formatters.formatDateShort(loan.nextDueDateMillis)})"
        else -> "Hạn tiếp: ${Formatters.formatDateShort(loan.nextDueDateMillis)} (còn $daysLeft ngày)"
    }

    GlassCard(
        cornerRadius = 22.dp,
        accentBorderColor = if (!isCompleted && daysLeft <= loan.reminderDaysBefore && loan.reminderEnabled) {
            WarningAmber
        } else null,
        modifier = Modifier.testTag("loan_card_${loan.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Top badges + reminder bell
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = directionColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = if (isBorrow) "Đi vay" else "Cho vay",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = directionColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = TransferBlue.copy(alpha = 0.12f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = sourceIcon,
                                contentDescription = null,
                                tint = TransferBlue,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = sourceEnum.labelVi,
                                style = MaterialTheme.typography.labelSmall,
                                color = TransferBlue,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                if (!isCompleted) {
                    IconButton(
                        onClick = { onToggleReminder(!loan.reminderEnabled) },
                        modifier = Modifier.testTag("loan_reminder_toggle_${loan.id}")
                    ) {
                        Icon(
                            imageVector = if (loan.reminderEnabled) {
                                Icons.Rounded.NotificationsActive
                            } else {
                                Icons.Rounded.NotificationsOff
                            },
                            contentDescription = if (loan.reminderEnabled) "Tắt nhắc nhở" else "Bật nhắc nhở",
                            tint = if (loan.reminderEnabled) WarningAmber else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Đã tất toán",
                        tint = IncomeGreen
                    )
                }
            }

            // Title + counterparty + remaining amount
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = loan.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = loan.counterpartyName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (isCompleted) "Đã xong" else "Còn lại",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (hideBalances) "•••••• đ" else Formatters.formatVnd(remaining),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        fontWeight = FontWeight.Bold,
                        color = if (isCompleted) IncomeGreen else directionColor
                    )
                }
            }

            // Progress Bar
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (isCompleted) IncomeGreen else directionColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (hideBalances) {
                            "Đã trả: •••• / ••••"
                        } else {
                            "Đã trả: ${Formatters.formatCompactVnd(loan.paidAmount)} / ${Formatters.formatCompactVnd(totalPayable)}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (loan.totalInstallments > 1) {
                        Text(
                            text = "Kỳ ${loan.paidInstallments}/${loan.totalInstallments}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Monthly fee + Monthly installment details
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = glassInnerContainerColor()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Gốc ban đầu",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (hideBalances) "••••" else Formatters.formatCompactVnd(loan.principalAmount),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Phí/lãi tháng",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (hideBalances) "••••" else if (loan.monthlyFee > 0L) {
                                "${Formatters.formatCompactVnd(loan.monthlyFee)}/th"
                            } else "0 đ",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            fontWeight = FontWeight.SemiBold,
                            color = if (loan.monthlyFee > 0L) WarningAmber else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = if (loan.totalInstallments > 1) "Đóng mỗi kỳ" else "Cần thanh toán",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (hideBalances) "••••" else Formatters.formatCompactVnd(monthlyPayment),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Due Date + Reminder text
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = dueColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (!isCompleted && loan.reminderEnabled) {
                        "$dueLabel • Nhắc trước ${loan.reminderDaysBefore} ngày"
                    } else {
                        dueLabel
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = dueColor,
                    fontWeight = if (!isCompleted && daysLeft <= loan.reminderDaysBefore) FontWeight.SemiBold else FontWeight.Normal
                )
            }

            if (loan.note.isNotBlank()) {
                Text(
                    text = loan.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isCompleted) {
                    Button(
                        onClick = onPayClick,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isBorrow) MaterialTheme.colorScheme.primary else IncomeGreen
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("loan_pay_button_${loan.id}")
                    ) {
                        Text(
                            text = when {
                                isBorrow && loan.totalInstallments > 1 -> "Trả 1 kỳ"
                                isBorrow -> "Trả nợ"
                                else -> "Thu nợ"
                            }
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = onEditClick,
                        modifier = Modifier.testTag("loan_edit_button_${loan.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Sửa khoản vay"
                        )
                    }
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier.testTag("loan_delete_button_${loan.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Xóa khoản vay",
                            tint = ExpenseCoral
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun LoanFormBottomSheet(
    wallets: List<WalletEntity>,
    editingLoan: LoanEntity?,
    onDismiss: () -> Unit,
    onSave: (LoanEntity, Boolean) -> Unit
) {
    val isEditing = editingLoan != null
    var direction by remember(editingLoan) {
        mutableStateOf(
            LoanDirection.entries.firstOrNull { it.name == editingLoan?.direction } ?: LoanDirection.BORROW
        )
    }
    var sourceType by remember(editingLoan) {
        mutableStateOf(
            LoanSourceType.entries.firstOrNull { it.name == editingLoan?.sourceType } ?: LoanSourceType.PERSON
        )
    }
    var title by remember(editingLoan) { mutableStateOf(editingLoan?.title.orEmpty()) }
    var counterpartyName by remember(editingLoan) { mutableStateOf(editingLoan?.counterpartyName.orEmpty()) }
    var principalText by remember(editingLoan) {
        mutableStateOf(editingLoan?.principalAmount?.takeIf { it > 0L }?.toString().orEmpty())
    }
    var installmentsText by remember(editingLoan) {
        mutableStateOf((editingLoan?.totalInstallments ?: 1).toString())
    }
    var monthlyFeeText by remember(editingLoan) {
        mutableStateOf(editingLoan?.monthlyFee?.takeIf { it > 0L }?.toString().orEmpty())
    }
    var dueDayText by remember(editingLoan) {
        mutableStateOf((editingLoan?.monthlyDueDay ?: 10).toString())
    }
    var reminderEnabled by remember(editingLoan) {
        mutableStateOf(editingLoan?.reminderEnabled ?: true)
    }
    var reminderDaysBefore by remember(editingLoan) {
        mutableIntStateOf(editingLoan?.reminderDaysBefore ?: 3)
    }
    var note by remember(editingLoan) { mutableStateOf(editingLoan?.note.orEmpty()) }
    var createInitialWalletTx by remember(editingLoan) { mutableStateOf(false) }
    var selectedWalletId by remember(editingLoan, wallets) {
        mutableStateOf(editingLoan?.walletId ?: wallets.firstOrNull()?.id)
    }

    val principal = principalText.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val installments = (installmentsText.filter { it.isDigit() }.toIntOrNull() ?: 1).coerceIn(1, 600)
    val monthlyFee = monthlyFeeText.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val dueDay = (dueDayText.filter { it.isDigit() }.toIntOrNull() ?: 10).coerceIn(1, 31)

    val totalFee = monthlyFee * installments
    val totalPayable = principal + totalFee
    val monthlyEst = if (principal > 0L) (principal / installments) + monthlyFee else monthlyFee
    val previewNextDue = remember(dueDay) { Formatters.computeNextDueDateMillis(dueDay) }

    val quickCounterparties = remember(sourceType) {
        when (sourceType) {
            LoanSourceType.QUICK_LOAN_WALLET -> listOf(
                "MoMo Ví Trả Sau",
                "SPayLater",
                "Muadee by HDBank",
                "Cake by VPBank",
                "Home Credit",
                "FE Credit",
                "HD SAISON",
                "Mcredit (MB)",
                "Mirae Asset",
                "iShinhan",
                "Kredivo"
            )
            LoanSourceType.BANK -> listOf(
                "Vietcombank",
                "BIDV",
                "VietinBank",
                "Agribank",
                "Techcombank",
                "MB Bank",
                "ACB",
                "VPBank",
                "TPBank",
                "Sacombank",
                "VIB",
                "HDBank",
                "SHB",
                "MSB",
                "OCB",
                "SeABank",
                "Shinhan Bank",
                "Timo"
            )
            LoanSourceType.PERSON -> listOf("Bạn bè", "Người thân", "Đồng nghiệp")
        }
    }

    val isValid = title.isNotBlank() && counterpartyName.isNotBlank() && principal > 0L

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = glassContainerColor(alphaOverride = 0.94f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (isEditing) "Cập nhật khoản vay / trả góp" else "Thêm khoản vay / cho vay",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            // Direction Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LoanDirection.entries.forEach { dir ->
                    val selected = direction == dir
                    FilterChip(
                        selected = selected,
                        onClick = { direction = dir },
                        label = { Text(dir.labelVi) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("loan_dir_${dir.name.lowercase()}")
                    )
                }
            }

            // Source Type Chips
            Text(
                text = if (direction == LoanDirection.BORROW) "Nguồn vay / Hình thức" else "Đối tượng cho vay",
                style = MaterialTheme.typography.labelLarge
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(LoanSourceType.entries, key = { it.name }) { src ->
                    FilterChip(
                        selected = sourceType == src,
                        onClick = { sourceType = src },
                        label = { Text(src.labelVi) },
                        modifier = Modifier.testTag("loan_source_${src.name.lowercase()}")
                    )
                }
            }

            // Quick suggestions
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(quickCounterparties, key = { it }) { preset ->
                    FilterChip(
                        selected = counterpartyName.equals(preset, ignoreCase = true),
                        onClick = { counterpartyName = preset },
                        label = { Text(preset) }
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Tên khoản vay / mục đích") },
                placeholder = { Text("VD: Trả góp iPhone, Vay sửa xe...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("loan_title_input")
            )

            OutlinedTextField(
                value = counterpartyName,
                onValueChange = { counterpartyName = it },
                label = {
                    Text(
                        when (sourceType) {
                            LoanSourceType.PERSON -> "Tên người quen"
                            LoanSourceType.BANK -> "Tên ngân hàng"
                            LoanSourceType.QUICK_LOAN_WALLET -> "Tên ví vay nhanh / tổ chức"
                        }
                    )
                },
                placeholder = { Text("VD: MoMo Ví Trả Sau, Techcombank, Anh Nam...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("loan_counterparty_input")
            )

            OutlinedTextField(
                value = principalText,
                onValueChange = { input -> principalText = input.filter { it.isDigit() } },
                label = { Text("Số tiền gốc (VNĐ)") },
                placeholder = { Text("VD: 12000000") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                suffix = { Text("đ") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("loan_principal_input")
            )

            // Installments & Monthly Fee
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = installmentsText,
                    onValueChange = { input -> installmentsText = input.filter { it.isDigit() } },
                    label = { Text("Số kỳ (tháng)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("loan_installments_input")
                )
                OutlinedTextField(
                    value = monthlyFeeText,
                    onValueChange = { input -> monthlyFeeText = input.filter { it.isDigit() } },
                    label = { Text("Phí trả góp / tháng") },
                    placeholder = { Text("0") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    suffix = { Text("đ") },
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("loan_monthly_fee_input")
                )
            }

            // Quick installment presets
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(1, 3, 6, 9, 12, 24), key = { it }) { presetMonths ->
                    FilterChip(
                        selected = installments == presetMonths,
                        onClick = { installmentsText = presetMonths.toString() },
                        label = { Text(if (presetMonths == 1) "1 lần" else "$presetMonths tháng") }
                    )
                }
            }

            // Live Breakdown Summary
            if (principal > 0L) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Ước tính lịch trả góp",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "• Mỗi tháng đóng: ${Formatters.formatVnd(monthlyEst)} (gồm phí ${Formatters.formatVnd(monthlyFee)}/tháng)",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "• Tổng phí ($installments kỳ): ${Formatters.formatVnd(totalFee)} • Tổng gốc + phí: ${Formatters.formatVnd(totalPayable)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            // Monthly Due Day & Reminder
            OutlinedTextField(
                value = dueDayText,
                onValueChange = { input -> dueDayText = input.filter { it.isDigit() }.take(2) },
                label = { Text("Ngày đến hạn hàng tháng (1 - 31)") },
                supportingText = {
                    Text("Kỳ tiếp theo dự kiến: ${Formatters.formatDateShort(previewNextDue)}")
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("loan_due_day_input")
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = glassInnerContainerColor()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Nhắc nhở đến hạn",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Thông báo tự động trước ngày đóng tiền / thu nợ",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = reminderEnabled,
                            onCheckedChange = { reminderEnabled = it },
                            modifier = Modifier.testTag("loan_form_reminder_switch")
                        )
                    }

                    if (reminderEnabled) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf(0, 1, 3, 5, 7), key = { it }) { days ->
                                FilterChip(
                                    selected = reminderDaysBefore == days,
                                    onClick = { reminderDaysBefore = days },
                                    label = {
                                        Text(if (days == 0) "Đúng ngày" else "Trước $days ngày")
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Optional link to wallet balance on create
            if (!isEditing && wallets.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = glassInnerContainerColor()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { createInitialWalletTx = !createInitialWalletTx }
                        ) {
                            Checkbox(
                                checked = createInitialWalletTx,
                                onCheckedChange = { createInitialWalletTx = it }
                            )
                            Text(
                                text = if (direction == LoanDirection.BORROW) {
                                    "Cộng tiền vay vừa nhận vào số dư ví"
                                } else {
                                    "Trừ tiền cho vay khỏi số dư ví"
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        if (createInitialWalletTx) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(wallets, key = { it.id }) { wallet ->
                                    FilterChip(
                                        selected = selectedWalletId == wallet.id,
                                        onClick = { selectedWalletId = wallet.id },
                                        label = { Text(wallet.name) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Ghi chú (tuỳ chọn)") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Hủy")
                }
                Button(
                    onClick = {
                        val now = System.currentTimeMillis()
                        val entity = LoanEntity(
                            id = editingLoan?.id ?: 0L,
                            direction = direction.name,
                            sourceType = sourceType.name,
                            counterpartyName = counterpartyName.trim(),
                            title = title.trim(),
                            principalAmount = principal,
                            monthlyFee = monthlyFee,
                            totalInstallments = installments,
                            paidInstallments = (editingLoan?.paidInstallments ?: 0).coerceAtMost(installments),
                            paidAmount = editingLoan?.paidAmount ?: 0L,
                            monthlyDueDay = dueDay,
                            startDateMillis = editingLoan?.startDateMillis ?: now,
                            nextDueDateMillis = if (editingLoan == null || editingLoan.monthlyDueDay != dueDay) {
                                previewNextDue
                            } else {
                                editingLoan.nextDueDateMillis
                            },
                            walletId = selectedWalletId,
                            reminderEnabled = reminderEnabled,
                            reminderDaysBefore = reminderDaysBefore,
                            status = editingLoan?.status ?: LoanStatus.ACTIVE.name,
                            note = note.trim(),
                            createdAt = editingLoan?.createdAt ?: now
                        )
                        onSave(entity, !isEditing && createInitialWalletTx)
                    },
                    enabled = isValid,
                    modifier = Modifier
                        .weight(1.4f)
                        .heightIn(min = 48.dp)
                        .testTag("loan_save_button")
                ) {
                    Text(if (isEditing) "Lưu thay đổi" else "Lưu khoản vay")
                }
            }
        }
    }
}

@Composable
private fun LoanPaymentDialog(
    loan: LoanEntity,
    wallets: List<WalletEntity>,
    onDismiss: () -> Unit,
    onConfirm: (Long, Boolean, Long?, Boolean) -> Unit
) {
    val isBorrow = loan.direction == LoanDirection.BORROW.name
    val remaining = loan.remainingAmount()
    val defaultPay = loan.monthlyInstallmentAmount().takeIf { it > 0L } ?: remaining
    var amountText by remember(loan) { mutableStateOf(defaultPay.toString()) }
    var markInstallmentPaid by remember(loan) { mutableStateOf(true) }
    var createWalletTx by remember(wallets) { mutableStateOf(wallets.isNotEmpty()) }
    var selectedWalletId by remember(loan, wallets) {
        mutableStateOf(loan.walletId ?: wallets.firstOrNull()?.id)
    }

    val amount = amountText.filter { it.isDigit() }.toLongOrNull() ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isBorrow) "Thanh toán / Trả góp" else "Ghi nhận thu nợ",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${loan.title} • ${loan.counterpartyName}\nCòn lại: ${Formatters.formatVnd(remaining)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { input -> amountText = input.filter { it.isDigit() } },
                    label = { Text("Số tiền thanh toán (VNĐ)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    suffix = { Text("đ") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("loan_payment_amount_input")
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = amount == defaultPay,
                        onClick = { amountText = defaultPay.toString() },
                        label = { Text("1 kỳ (${Formatters.formatCompactVnd(defaultPay)})") }
                    )
                    if (remaining != defaultPay) {
                        FilterChip(
                            selected = amount == remaining,
                            onClick = { amountText = remaining.toString() },
                            label = { Text("Tất toán (${Formatters.formatCompactVnd(remaining)})") }
                        )
                    }
                }

                if (loan.totalInstallments > 1) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { markInstallmentPaid = !markInstallmentPaid }
                    ) {
                        Checkbox(
                            checked = markInstallmentPaid,
                            onCheckedChange = { markInstallmentPaid = it }
                        )
                        Text(
                            text = "Tính là xong kỳ ${loan.paidInstallments + 1}/${loan.totalInstallments} & chuyển lịch sang tháng sau",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                if (wallets.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { createWalletTx = !createWalletTx }
                    ) {
                        Checkbox(
                            checked = createWalletTx,
                            onCheckedChange = { createWalletTx = it }
                        )
                        Text(
                            text = if (isBorrow) {
                                "Ghi khoản chi & trừ vào ví"
                            } else {
                                "Ghi khoản thu & cộng vào ví"
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    if (createWalletTx) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(wallets, key = { it.id }) { wallet ->
                                FilterChip(
                                    selected = selectedWalletId == wallet.id,
                                    onClick = { selectedWalletId = wallet.id },
                                    label = { Text(wallet.name) }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(amount, markInstallmentPaid, selectedWalletId, createWalletTx)
                },
                enabled = amount > 0L,
                modifier = Modifier.testTag("loan_payment_confirm_button")
            ) {
                Text("Xác nhận")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy")
            }
        }
    )
}
