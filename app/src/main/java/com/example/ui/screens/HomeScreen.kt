package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entity.CategoryType
import com.example.data.local.entity.TransactionType
import com.example.data.local.entity.TransactionWithDetails
import com.example.ui.components.TransactionItemRow
import com.example.ui.components.iconForName
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.AiTaskState
import com.example.ui.viewmodel.MainUiState
import com.example.util.Formatters

@Composable
fun HomeScreen(
    uiState: MainUiState,
    isNotificationAccessEnabled: Boolean,
    onToggleHideBalances: () -> Unit,
    onOpenSetBudget: () -> Unit,
    onAssignPendingCategory: (Long, Long) -> Unit,
    onSubmitAiQuickAdd: (String) -> Unit,
    onClearAiState: () -> Unit,
    onScanReceipt: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenTransactionDetail: (TransactionWithDetails) -> Unit,
    onOpenAllTransactions: () -> Unit,
    modifier: Modifier = Modifier
) {
    var quickInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Hero Balance Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF0F6B5E),
                                Color(0xFF0A473E),
                                Color(0xFF07322C)
                            )
                        )
                    )
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Tổng số dư khả dụng",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFFB7F1E4)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (uiState.hideBalances) "•••••••• đ"
                                else Formatters.formatVnd(uiState.totalBalance),
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily
                                ),
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.testTag("total_balance_text")
                            )
                        }
                        IconButton(
                            onClick = onToggleHideBalances,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .testTag("hide_balance_button")
                        ) {
                            Icon(
                                imageVector = if (uiState.hideBalances) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (uiState.hideBalances) "Hiện số dư" else "Ẩn số dư",
                                tint = Color.White
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            color = Color.White.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDownward,
                                    contentDescription = null,
                                    tint = Color(0xFF6EE7B7),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column {
                                    Text(
                                        text = "Thu tháng này",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFD9ECE7)
                                    )
                                    Text(
                                        text = if (uiState.hideBalances) "••••" else Formatters.formatCompactVnd(uiState.monthlyIncome),
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier.weight(1f),
                            color = Color.White.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowUpward,
                                    contentDescription = null,
                                    tint = Color(0xFFFCA5A5),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column {
                                    Text(
                                        text = "Chi tháng này",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFD9ECE7)
                                    )
                                    Text(
                                        text = if (uiState.hideBalances) "••••" else Formatters.formatCompactVnd(uiState.monthlyExpense),
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Safe Daily Limit Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hạn mức an toàn hôm nay",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        if (uiState.monthlyBudgetLimit > 0L) {
                            val overBudget = uiState.monthlyExpense > uiState.monthlyBudgetLimit
                            Text(
                                text = if (uiState.hideBalances) "•••••• đ"
                                else if (overBudget) "Đã vượt ngân sách!"
                                else Formatters.formatVnd(uiState.safeDailyLimit),
                                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                fontWeight = FontWeight.Bold,
                                color = if (overBudget) ExpenseCoral else IncomeGreen,
                                modifier = Modifier.testTag("safe_daily_limit_text")
                            )
                            Text(
                                text = "Còn ${uiState.remainingDaysInMonth} ngày trong tháng • Ngân sách ${Formatters.formatCompactVnd(uiState.monthlyBudgetLimit)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = "Chưa đặt ngân sách tháng",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Đặt hạn mức để app tự chia tiền tiêu an toàn mỗi ngày",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = onOpenSetBudget,
                        modifier = Modifier.testTag("home_set_budget_button")
                    ) {
                        Text(if (uiState.monthlyBudgetLimit > 0L) "Sửa" else "Đặt ngay")
                    }
                }
            }
        }

        // 3. Notification Listener Prompt Banner (if disabled)
        if (!isNotificationAccessEnabled) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(onClick = onOpenNotificationSettings)
                        .testTag("enable_notification_banner"),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Bật tự động đọc biến động số dư",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Xử lý 100% cục bộ trên máy, không cần đăng nhập ngân hàng",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }

        // 4. Pending Category Review Queue
        if (uiState.pendingTransactions.isNotEmpty()) {
            item {
                val pending = uiState.pendingTransactions.first()
                val isIncome = pending.transaction.type == TransactionType.INCOME.name
                val catType = if (isIncome) CategoryType.INCOME.name else CategoryType.EXPENSE.name
                val matchingCats = uiState.categories.filter { it.type == catType }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pending_review_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = WarningAmber.copy(alpha = 0.12f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Chờ phân loại (${uiState.pendingTransactions.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = WarningAmber,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = Formatters.formatVnd(pending.transaction.amount, showSign = true, isExpense = !isIncome),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                fontWeight = FontWeight.Bold,
                                color = if (isIncome) IncomeGreen else ExpenseCoral
                            )
                        }
                        Text(
                            text = "${pending.wallet?.name ?: "Ngân hàng"}: ${pending.transaction.note}",
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(matchingCats, key = { it.id }) { cat ->
                                AssistChip(
                                    onClick = { onAssignPendingCategory(pending.transaction.id, cat.id) },
                                    label = { Text(cat.name) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = iconForName(cat.iconName),
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    modifier = Modifier.testTag("pending_assign_${cat.id}")
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. AI Quick Entry + Receipt Scan Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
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
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "AI Nhập nhanh & Quét hóa đơn",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        TextButton(
                            onClick = onScanReceipt,
                            modifier = Modifier.testTag("home_scan_receipt_button"),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Quét bill")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = quickInput,
                            onValueChange = {
                                quickInput = it
                                if (uiState.aiQuickAddState !is AiTaskState.Idle) onClearAiState()
                            },
                            placeholder = { Text("VD: Phở sáng 45k, đổ xăng 1 lít bằng MoMo") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = {
                                if (quickInput.isNotBlank() && uiState.aiQuickAddState !is AiTaskState.Loading) {
                                    onSubmitAiQuickAdd(quickInput)
                                    quickInput = ""
                                }
                            }),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_quick_input")
                        )
                        Button(
                            onClick = {
                                val text = quickInput
                                quickInput = ""
                                onSubmitAiQuickAdd(text)
                            },
                            enabled = quickInput.isNotBlank() && uiState.aiQuickAddState !is AiTaskState.Loading,
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("ai_quick_send_button"),
                            contentPadding = PaddingValues(horizontal = 14.dp)
                        ) {
                            if (uiState.aiQuickAddState is AiTaskState.Loading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Gửi AI")
                            }
                        }
                    }

                    AnimatedVisibility(visible = uiState.aiQuickAddState is AiTaskState.Success || uiState.aiQuickAddState is AiTaskState.Error) {
                        when (val s = uiState.aiQuickAddState) {
                            is AiTaskState.Success -> Text(
                                text = s.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = IncomeGreen
                            )
                            is AiTaskState.Error -> Text(
                                text = s.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = ExpenseCoral
                            )
                            else -> Unit
                        }
                    }
                }
            }
        }

        // 6. Recent 5 Transactions Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Giao dịch gần đây",
                    style = MaterialTheme.typography.titleMedium
                )
                if (uiState.allTransactions.isNotEmpty()) {
                    TextButton(
                        onClick = onOpenAllTransactions,
                        modifier = Modifier.testTag("view_all_transactions_button")
                    ) {
                        Text("Xem tất cả")
                    }
                }
            }
        }

        if (uiState.allTransactions.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_empty_ledger),
                            contentDescription = "Chưa có giao dịch",
                            modifier = Modifier
                                .size(150.dp)
                                .clip(RoundedCornerShape(16.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Text(
                            text = "Sổ thu chi đang trống",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Bấm nút + bên dưới hoặc gõ câu chat AI để ghi khoản chi đầu tiên của bạn.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(uiState.allTransactions.take(5), key = { it.transaction.id }) { item ->
                TransactionItemRow(
                    item = item,
                    hideBalances = uiState.hideBalances,
                    onClick = { onOpenTransactionDetail(item) }
                )
            }
        }
    }
}
