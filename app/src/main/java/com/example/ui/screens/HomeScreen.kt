package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entity.CategoryType
import com.example.data.local.entity.LoanDirection
import com.example.data.local.entity.TransactionType
import com.example.data.local.entity.TransactionWithDetails
import com.example.data.local.entity.monthlyInstallmentAmount
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassSurface
import com.example.ui.components.TransactionItemRow
import com.example.ui.components.VoiceWaveformChart
import com.example.ui.components.glassSpecularBorder
import com.example.ui.components.iconForName
import com.example.ui.components.rememberVoiceInputController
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
    onOpenLoans: () -> Unit,
    modifier: Modifier = Modifier
) {
    var quickInput by remember { mutableStateOf("") }
    var lastSubmittedFromVoice by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.aiQuickAddState) {
        when (uiState.aiQuickAddState) {
            is AiTaskState.Success -> {
                quickInput = ""
                lastSubmittedFromVoice = false
            }
            is AiTaskState.Idle,
            is AiTaskState.Error -> {
                lastSubmittedFromVoice = false
            }
            is AiTaskState.Loading,
            is AiTaskState.Streaming -> Unit
        }
    }

    val voiceController = rememberVoiceInputController(
        onPartialTranscript = { partial ->
            quickInput = partial
        },
        onFinalTranscript = { finalText ->
            quickInput = finalText
            if (finalText.isNotBlank() && uiState.aiQuickAddState !is AiTaskState.Loading) {
                lastSubmittedFromVoice = true
                onSubmitAiQuickAdd(finalText)
            }
        }
    )

    val micPulseScale by animateFloatAsState(
        targetValue = if (voiceController.isListening) 1f + (voiceController.rmsLevel * 0.14f) else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "mic_pulse"
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Hero Balance Card (Frosted Jewel Glass)
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xE60F766E),
                                Color(0xEB0A4F48),
                                Color(0xF0073330)
                            )
                        )
                    )
                    .glassSpecularBorder(cornerRadius = 26.dp)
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
            GlassCard(cornerRadius = 22.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("home_set_budget_button")
                    ) {
                        Text(if (uiState.monthlyBudgetLimit > 0L) "Sửa" else "Đặt ngay")
                    }
                }
            }
        }

        // 2b. Loans & Installment Reminders Card
        item {
            val dueLoans = uiState.dueSoonLoans
            val hasAlert = dueLoans.isNotEmpty()
            val topDue = dueLoans.firstOrNull()
            GlassCard(
                cornerRadius = 22.dp,
                accentBorderColor = if (hasAlert) WarningAmber else null,
                modifier = Modifier
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(onClick = onOpenLoans)
                    .testTag("home_loans_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (hasAlert) "Nhắc hạn vay & trả góp (${dueLoans.size})" else "Vay, Cho vay & Trả góp",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (hasAlert) WarningAmber else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (topDue != null) {
                            val daysLeft = Formatters.daysUntilDue(topDue.nextDueDateMillis)
                            val dueTag = when {
                                daysLeft < 0 -> "Quá hạn ${-daysLeft} ngày"
                                daysLeft == 0 -> "Đến hạn hôm nay"
                                else -> "Còn $daysLeft ngày"
                            }
                            val actionWord = if (topDue.direction == LoanDirection.BORROW.name) "Trả" else "Thu"
                            Text(
                                text = "$dueTag: $actionWord ${if (uiState.hideBalances) "••••" else Formatters.formatCompactVnd(topDue.monthlyInstallmentAmount())} (${topDue.title} - ${topDue.counterpartyName})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else if (uiState.totalBorrowedRemaining > 0L || uiState.totalLentRemaining > 0L) {
                            Text(
                                text = if (uiState.hideBalances) {
                                    "Đang theo dõi các khoản vay & cho vay"
                                } else {
                                    "Đang vay ${Formatters.formatCompactVnd(uiState.totalBorrowedRemaining)} • Cho vay ${Formatters.formatCompactVnd(uiState.totalLentRemaining)}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = "Theo dõi vay người quen, ngân hàng, ví vay nhanh & phí hàng tháng",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = onOpenLoans,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("home_open_loans_button")
                    ) {
                        Text("Quản lý")
                    }
                }
            }
        }

        // 3. Notification Listener Prompt Banner (if disabled)
        if (!isNotificationAccessEnabled) {
            item {
                GlassSurface(
                    cornerRadius = 20.dp,
                    tintColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = onOpenNotificationSettings)
                        .testTag("enable_notification_banner")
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
            GlassCard(cornerRadius = 22.dp) {
                Column(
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
                                voiceController.clearError()
                                if (uiState.aiQuickAddState !is AiTaskState.Idle) onClearAiState()
                            },
                            placeholder = { Text("VD: Nói hoặc gõ \"Phở sáng 45 nghìn\"") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = {
                                if (quickInput.isNotBlank() &&
                                    uiState.aiQuickAddState !is AiTaskState.Loading &&
                                    !voiceController.isListening
                                ) {
                                    lastSubmittedFromVoice = false
                                    onSubmitAiQuickAdd(quickInput)
                                }
                            }),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_quick_input")
                        )
                        FilledTonalIconButton(
                            onClick = {
                                onClearAiState()
                                voiceController.toggleListening()
                            },
                            enabled = uiState.aiQuickAddState !is AiTaskState.Loading,
                            shape = CircleShape,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = if (voiceController.isListening) {
                                    ExpenseCoral.copy(alpha = 0.18f)
                                } else {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                },
                                contentColor = if (voiceController.isListening) {
                                    ExpenseCoral
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            ),
                            modifier = Modifier
                                .size(50.dp)
                                .scale(micPulseScale)
                                .testTag("ai_voice_input_button")
                        ) {
                            Icon(
                                imageVector = if (voiceController.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                contentDescription = stringResource(
                                    if (voiceController.isListening) R.string.voice_input_stop_cd else R.string.voice_input_start_cd
                                )
                            )
                        }
                        Button(
                            onClick = {
                                voiceController.clearError()
                                lastSubmittedFromVoice = false
                                onSubmitAiQuickAdd(quickInput)
                            },
                            enabled = quickInput.isNotBlank() &&
                                uiState.aiQuickAddState !is AiTaskState.Loading &&
                                !voiceController.isListening,
                            modifier = Modifier
                                .height(50.dp)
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

                    val isAnalyzingAi = uiState.aiQuickAddState is AiTaskState.Loading
                    AnimatedVisibility(visible = voiceController.isListening || isAnalyzingAi) {
                        VoiceWaveformChart(
                            samples = voiceController.waveformSamples,
                            isRecording = voiceController.isListening,
                            isAnalyzing = isAnalyzingAi,
                            isFromVoice = lastSubmittedFromVoice,
                            onCancelRecording = { voiceController.stopListening() }
                        )
                    }

                    AnimatedVisibility(visible = !voiceController.isListening && voiceController.errorMessage != null) {
                        Text(
                            text = voiceController.errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = ExpenseCoral
                        )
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
                GlassCard(cornerRadius = 22.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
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
