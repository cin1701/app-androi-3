package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Search
import androidx.compose.foundation.clickable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.LoanEntity
import com.example.data.local.entity.TransactionSource
import com.example.data.local.entity.TransactionType
import com.example.data.local.entity.TransactionWithDetails
import com.example.ui.components.GlassSurface
import com.example.ui.components.TransactionItemRow
import com.example.ui.components.glassContainerColor
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.MainUiState
import com.example.util.Formatters
import androidx.compose.material3.OutlinedTextFieldDefaults

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    uiState: MainUiState,
    onShiftMonth: (Int) -> Unit,
    onEditTransaction: (TransactionWithDetails) -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    showLoansSection: Boolean,
    onSelectLoansSection: (Boolean) -> Unit,
    onSaveLoan: (LoanEntity, Boolean) -> Unit,
    onRecordLoanPayment: (Long, Long, Boolean, Long?, Boolean) -> Unit,
    onToggleLoanReminder: (Long, Boolean) -> Unit,
    onDeleteLoan: (Long) -> Unit,
    showAddLoanSheetExternal: Boolean,
    onDismissAddLoanSheetExternal: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var filterType by remember { mutableStateOf<TransactionType?>(null) }
    var filterWalletId by remember { mutableStateOf<Long?>(null) }
    var filterSourceAutoOnly by remember { mutableStateOf(false) }

    val (monthStart, monthEnd) = remember(uiState.selectedMonthYear) {
        Formatters.monthDateRange(uiState.selectedMonthYear)
    }

    val filtered = remember(
        uiState.allTransactions,
        searchQuery,
        filterType,
        filterWalletId,
        filterSourceAutoOnly,
        monthStart,
        monthEnd
    ) {
        val q = searchQuery.trim().lowercase()
        uiState.allTransactions.filter { item ->
            val tx = item.transaction
            val inMonth = tx.transactionDate in monthStart..monthEnd
            val matchesType = filterType == null || tx.type == filterType?.name
            val matchesWallet = filterWalletId == null || tx.walletId == filterWalletId || tx.toWalletId == filterWalletId
            val matchesSource = !filterSourceAutoOnly || tx.source == TransactionSource.NOTIFICATION.name
            val matchesQuery = q.isEmpty() ||
                tx.note.lowercase().contains(q) ||
                item.category?.name?.lowercase()?.contains(q) == true ||
                item.wallet?.name?.lowercase()?.contains(q) == true
            inMonth && matchesType && matchesWallet && matchesSource && matchesQuery
        }
    }

    val groupedByDay = remember(filtered) {
        filtered.groupBy { Formatters.dayBucketStart(it.transaction.transactionDate) }
            .toSortedMap(compareByDescending { it })
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Segmented Sub-Tab Switcher: Sổ giao dịch vs Vay & Trả góp
        GlassSurface(
            cornerRadius = 18.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val txSelected = !showLoansSection
                val loansSelected = showLoansSection
                val dueCount = uiState.dueSoonLoans.size
                val loanLabel = if (dueCount > 0) "Vay & Trả góp ($dueCount hạn)" else "Vay & Trả góp"

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (txSelected) MaterialTheme.colorScheme.primary else Color.Transparent
                        )
                        .clickable { onSelectLoansSection(false) }
                        .padding(vertical = 10.dp)
                        .testTag("subtab_transactions"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Sổ giao dịch",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (txSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (txSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (loansSelected) MaterialTheme.colorScheme.primary else Color.Transparent
                        )
                        .clickable { onSelectLoansSection(true) }
                        .padding(vertical = 10.dp)
                        .testTag("subtab_loans"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = loanLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (loansSelected) FontWeight.Bold else FontWeight.Medium,
                        color = when {
                            loansSelected -> MaterialTheme.colorScheme.onPrimary
                            dueCount > 0 -> WarningAmber
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (showLoansSection) {
            LoansScreen(
                uiState = uiState,
                onSaveLoan = onSaveLoan,
                onRecordPayment = onRecordLoanPayment,
                onToggleReminder = onToggleLoanReminder,
                onDeleteLoan = onDeleteLoan,
                showAddSheetExternal = showAddLoanSheetExternal,
                onDismissAddSheetExternal = onDismissAddLoanSheetExternal,
                modifier = Modifier.fillMaxSize()
            )
            return@Column
        }

        // Month switcher & Search
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onShiftMonth(-1) }, modifier = Modifier.testTag("tx_prev_month")) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Tháng trước")
                    }
                    Text(
                        text = Formatters.formatMonthLabel(uiState.selectedMonthYear),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    IconButton(onClick = { onShiftMonth(1) }, modifier = Modifier.testTag("tx_next_month")) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Tháng sau")
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Tìm ghi chú, danh mục, nội dung CK...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Xóa tìm kiếm")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = glassContainerColor(alphaOverride = 0.65f),
                    unfocusedContainerColor = glassContainerColor(alphaOverride = 0.55f),
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("search_transactions_input")
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = filterType == null && filterWalletId == null && !filterSourceAutoOnly,
                        onClick = {
                            filterType = null
                            filterWalletId = null
                            filterSourceAutoOnly = false
                        },
                        label = { Text("Tất cả") },
                        modifier = Modifier.testTag("filter_all")
                    )
                }
                item {
                    FilterChip(
                        selected = filterType == TransactionType.EXPENSE,
                        onClick = {
                            filterType = if (filterType == TransactionType.EXPENSE) null else TransactionType.EXPENSE
                        },
                        label = { Text("Chi tiêu") },
                        modifier = Modifier.testTag("filter_expense")
                    )
                }
                item {
                    FilterChip(
                        selected = filterType == TransactionType.INCOME,
                        onClick = {
                            filterType = if (filterType == TransactionType.INCOME) null else TransactionType.INCOME
                        },
                        label = { Text("Thu nhập") },
                        modifier = Modifier.testTag("filter_income")
                    )
                }
                item {
                    FilterChip(
                        selected = filterSourceAutoOnly,
                        onClick = { filterSourceAutoOnly = !filterSourceAutoOnly },
                        label = { Text("Tự động Bank") },
                        modifier = Modifier.testTag("filter_auto_bank")
                    )
                }
                items(uiState.activeWallets, key = { it.id }) { wallet ->
                    FilterChip(
                        selected = filterWalletId == wallet.id,
                        onClick = {
                            filterWalletId = if (filterWalletId == wallet.id) null else wallet.id
                        },
                        label = { Text(wallet.name) }
                    )
                }
            }
        }

        if (groupedByDay.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Không có giao dịch nào phù hợp trong ${Formatters.formatMonthLabel(uiState.selectedMonthYear)}.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                groupedByDay.forEach { (dayStart, dayItems) ->
                    val dayIncome = dayItems.filter { it.transaction.type == TransactionType.INCOME.name }
                        .sumOf { it.transaction.amount }
                    val dayExpense = dayItems.filter { it.transaction.type == TransactionType.EXPENSE.name }
                        .sumOf { it.transaction.amount }

                    item(key = "header_$dayStart") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp, bottom = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = Formatters.formatDayHeader(dayStart),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (dayIncome > 0L) {
                                    Text(
                                        text = "+${Formatters.formatCompactVnd(dayIncome)}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = IncomeGreen
                                    )
                                }
                                if (dayExpense > 0L) {
                                    Text(
                                        text = "-${Formatters.formatCompactVnd(dayExpense)}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = ExpenseCoral
                                    )
                                }
                            }
                        }
                    }

                    items(dayItems, key = { it.transaction.id }) { item ->
                        val dismissState = rememberSwipeToDismissBoxState()
                        LaunchedEffect(dismissState.currentValue) {
                            if (dismissState.currentValue == SwipeToDismissBoxValue.EndToStart) {
                                onDeleteTransaction(item.transaction.id)
                            }
                        }
                        SwipeToDismissBox(
                            state = dismissState,
                            enableDismissFromStartToEnd = false,
                            backgroundContent = {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(ExpenseCoral)
                                        .padding(horizontal = 20.dp),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "Xóa giao dịch",
                                        tint = MaterialTheme.colorScheme.onError
                                    )
                                }
                            }
                        ) {
                            TransactionItemRow(
                                item = item,
                                hideBalances = uiState.hideBalances,
                                onClick = { onEditTransaction(item) }
                            )
                        }
                    }
                }
            }
        }
    }
}
