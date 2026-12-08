package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.AiParsedReceipt
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.CategoryType
import com.example.data.local.entity.TransactionSource
import com.example.data.local.entity.TransactionType
import com.example.data.local.entity.TransactionWithDetails
import com.example.data.local.entity.WalletEntity
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TransferBlue
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionBottomSheet(
    wallets: List<WalletEntity>,
    categories: List<CategoryEntity>,
    editingTx: TransactionWithDetails? = null,
    receiptPrefill: AiParsedReceipt? = null,
    onRequestReceiptScan: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (
        existingId: Long,
        amount: Long,
        type: TransactionType,
        walletId: Long,
        toWalletId: Long?,
        categoryId: Long?,
        note: String,
        dateMillis: Long,
        source: TransactionSource
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val initialType = when {
        editingTx != null -> runCatching { TransactionType.valueOf(editingTx.transaction.type) }.getOrDefault(TransactionType.EXPENSE)
        else -> TransactionType.EXPENSE
    }
    var selectedType by remember(editingTx, receiptPrefill) { mutableStateOf(initialType) }

    var expression by remember(editingTx, receiptPrefill) {
        mutableStateOf(
            when {
                receiptPrefill != null -> receiptPrefill.finalAmount.toString()
                editingTx != null -> editingTx.transaction.amount.toString()
                else -> "0"
            }
        )
    }

    var selectedWalletId by remember(wallets, editingTx) {
        mutableLongStateOf(editingTx?.transaction?.walletId ?: wallets.firstOrNull()?.id ?: 0L)
    }
    var selectedToWalletId by remember(wallets, editingTx) {
        mutableLongStateOf(
            editingTx?.transaction?.toWalletId
                ?: wallets.firstOrNull { it.id != selectedWalletId }?.id
                ?: 0L
        )
    }

    val filteredCategories = remember(categories, selectedType) {
        val catType = if (selectedType == TransactionType.INCOME) CategoryType.INCOME.name else CategoryType.EXPENSE.name
        categories.filter { it.type == catType }
    }

    var selectedCategoryId by remember(filteredCategories, editingTx, receiptPrefill) {
        val prefilledCat = receiptPrefill?.let { rec ->
            filteredCategories.firstOrNull { it.name.equals(rec.suggestedCategory, ignoreCase = true) }?.id
        }
        mutableLongStateOf(
            prefilledCat
                ?: editingTx?.transaction?.categoryId
                ?: filteredCategories.firstOrNull()?.id
                ?: 0L
        )
    }

    var note by remember(editingTx, receiptPrefill) {
        mutableStateOf(
            when {
                receiptPrefill != null -> "${receiptPrefill.merchantName}: ${receiptPrefill.summaryNote}"
                editingTx != null -> editingTx.transaction.note
                else -> ""
            }
        )
    }

    var selectedDate by remember(editingTx) {
        mutableLongStateOf(editingTx?.transaction?.transactionDate ?: System.currentTimeMillis())
    }
    var showDatePicker by remember { mutableStateOf(false) }

    val evaluatedAmount = remember(expression) { evaluateSimpleMath(expression) }

    val accentColor = when (selectedType) {
        TransactionType.EXPENSE -> ExpenseCoral
        TransactionType.INCOME -> IncomeGreen
        TransactionType.TRANSFER -> TransferBlue
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editingTx == null) "Ghi giao dịch mới" else "Sửa giao dịch",
                    style = MaterialTheme.typography.titleLarge
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = onRequestReceiptScan,
                        modifier = Modifier.testTag("sheet_scan_receipt_button"),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DocumentScanner,
                            contentDescription = "Quét hóa đơn",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Quét bill", style = MaterialTheme.typography.labelMedium)
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_add_sheet_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Đóng")
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 3 Mode selector: Expense / Income / Transfer
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val modes = listOf(
                    TransactionType.EXPENSE to "Chi tiêu",
                    TransactionType.INCOME to "Thu nhập",
                    TransactionType.TRANSFER to "Chuyển ví"
                )
                modes.forEachIndexed { index, (type, label) ->
                    SegmentedButton(
                        selected = selectedType == type,
                        onClick = {
                            selectedType = type
                            val nextCatType = if (type == TransactionType.INCOME) CategoryType.INCOME.name else CategoryType.EXPENSE.name
                            val firstMatch = categories.firstOrNull { it.type == nextCatType }
                            if (firstMatch != null) selectedCategoryId = firstMatch.id
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                        modifier = Modifier.testTag("tx_type_${type.name.lowercase()}")
                    ) {
                        Text(label, maxLines = 1)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Amount display card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = accentColor.copy(alpha = 0.08f),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    if (expression.contains("+") || expression.contains("-")) {
                        Text(
                            text = expression,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = Formatters.formatVnd(evaluatedAmount),
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 28.sp
                        ),
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        modifier = Modifier.testTag("amount_display")
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Wallet selector
            Text(
                text = if (selectedType == TransactionType.TRANSFER) "Từ ví" else "Chọn ví",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(wallets, key = { it.id }) { wallet ->
                    FilterChip(
                        selected = selectedWalletId == wallet.id,
                        onClick = {
                            selectedWalletId = wallet.id
                            if (selectedToWalletId == wallet.id) {
                                selectedToWalletId = wallets.firstOrNull { it.id != wallet.id }?.id ?: 0L
                            }
                        },
                        label = { Text(wallet.name) },
                        leadingIcon = {
                            Icon(
                                imageVector = iconForName(wallet.iconName),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("select_wallet_${wallet.id}")
                    )
                }
            }

            if (selectedType == TransactionType.TRANSFER) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Đến ví",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(wallets.filter { it.id != selectedWalletId }, key = { "to_${it.id}" }) { wallet ->
                        FilterChip(
                            selected = selectedToWalletId == wallet.id,
                            onClick = { selectedToWalletId = wallet.id },
                            label = { Text(wallet.name) },
                            modifier = Modifier.testTag("select_to_wallet_${wallet.id}")
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Danh mục",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 160.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredCategories, key = { it.id }) { category ->
                        val isSelected = selectedCategoryId == category.id
                        val catColor = parseHexColor(category.colorHex)
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) catColor.copy(alpha = 0.16f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                )
                                .border(
                                    width = if (isSelected) 1.5.dp else 0.dp,
                                    color = if (isSelected) catColor else MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { selectedCategoryId = category.id }
                                .padding(vertical = 8.dp, horizontal = 4.dp)
                                .testTag("select_category_${category.id}"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(catColor.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = iconForName(category.iconName),
                                    contentDescription = category.name,
                                    tint = catColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = category.name,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Note & Date row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    placeholder = { Text("Ghi chú (VD: Bún bò, Grab...)") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tx_note_input")
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("tx_date_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = "Chọn ngày", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = Formatters.formatDayHeader(selectedDate).substringBefore(","),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Custom Numeric Keypad with +, -, 000
            CustomMathKeypad(
                onKeyPress = { key ->
                    expression = applyKeypadInput(expression, key)
                },
                onBackspace = {
                    expression = if (expression.length <= 1) "0" else expression.dropLast(1)
                },
                onClear = { expression = "0" }
            )

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = {
                    val source = when {
                        receiptPrefill != null -> TransactionSource.AI_RECEIPT
                        editingTx != null -> runCatching { TransactionSource.valueOf(editingTx.transaction.source) }.getOrDefault(TransactionSource.MANUAL)
                        else -> TransactionSource.MANUAL
                    }
                    onSave(
                        editingTx?.transaction?.id ?: 0L,
                        evaluatedAmount,
                        selectedType,
                        selectedWalletId,
                        if (selectedType == TransactionType.TRANSFER) selectedToWalletId else null,
                        if (selectedType == TransactionType.TRANSFER) null else selectedCategoryId,
                        note,
                        selectedDate,
                        source
                    )
                },
                enabled = evaluatedAmount > 0L && selectedWalletId > 0L &&
                    (selectedType != TransactionType.TRANSFER || (selectedToWalletId > 0L && selectedToWalletId != selectedWalletId)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_transaction_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (editingTx == null) "Lưu giao dịch" else "Cập nhật",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = selectedDate)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { selectedDate = it }
                    showDatePicker = false
                }) {
                    Text("Chọn")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Hủy")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun CustomMathKeypad(
    onKeyPress: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit
) {
    val rows = listOf(
        listOf("7", "8", "9", "+"),
        listOf("4", "5", "6", "-"),
        listOf("1", "2", "3", "C"),
        listOf("000", "0", "=", "⌫")
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                row.forEach { key ->
                    val isOperator = key in listOf("+", "-", "=", "C", "⌫")
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                when (key) {
                                    "⌫" -> onBackspace()
                                    "C" -> onClear()
                                    else -> onKeyPress(key)
                                }
                            }
                            .testTag("keypad_$key"),
                        color = if (isOperator) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (key == "⌫") {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                    contentDescription = "Xóa",
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            } else {
                                Text(
                                    text = key,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily
                                    ),
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isOperator) MaterialTheme.colorScheme.onSecondaryContainer
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun applyKeypadInput(current: String, key: String): String {
    if (key == "=") {
        return evaluateSimpleMath(current).toString()
    }
    if (key == "+" || key == "-") {
        if (current == "0") return "0"
        val last = current.last()
        return if (last == '+' || last == '-') {
            current.dropLast(1) + key
        } else {
            "$current$key"
        }
    }
    if (current == "0") {
        return if (key == "0" || key == "000") "0" else key
    }
    if (current.length >= 18) return current
    return "$current$key"
}

internal fun evaluateSimpleMath(expr: String): Long {
    val sanitized = expr.trim().trimEnd('+', '-')
    if (sanitized.isEmpty()) return 0L
    var total = 0L
    var currentNum = 0L
    var sign = 1L
    for (ch in sanitized) {
        when (ch) {
            '+' -> {
                total += sign * currentNum
                currentNum = 0L
                sign = 1L
            }
            '-' -> {
                total += sign * currentNum
                currentNum = 0L
                sign = -1L
            }
            in '0'..'9' -> {
                currentNum = (currentNum * 10L + (ch - '0')).coerceAtMost(999_999_999_999L)
            }
        }
    }
    total += sign * currentNum
    return total.coerceAtLeast(0L)
}
