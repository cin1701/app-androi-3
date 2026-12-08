package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.TransactionSource
import com.example.data.local.entity.TransactionStatus
import com.example.data.local.entity.TransactionType
import com.example.data.local.entity.TransactionWithDetails
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TransferBlue
import com.example.ui.theme.WarningAmber
import com.example.util.Formatters

fun iconForName(iconName: String?): ImageVector {
    return when (iconName) {
        "restaurant" -> Icons.Rounded.Restaurant
        "directions_car" -> Icons.Rounded.DirectionsCar
        "shopping_bag" -> Icons.Rounded.ShoppingBag
        "receipt_long" -> Icons.Rounded.ReceiptLong
        "sports_esports" -> Icons.Rounded.SportsEsports
        "medical_services" -> Icons.Rounded.MedicalServices
        "school" -> Icons.Rounded.School
        "account_balance_wallet" -> Icons.Rounded.AccountBalanceWallet
        "card_giftcard" -> Icons.Rounded.CardGiftcard
        "savings" -> Icons.Rounded.Savings
        "attach_money" -> Icons.Rounded.AttachMoney
        "payments" -> Icons.Rounded.Payments
        "account_balance" -> Icons.Rounded.AccountBalance
        "smartphone" -> Icons.Rounded.Smartphone
        "credit_card" -> Icons.Rounded.CreditCard
        "swap_horiz" -> Icons.Rounded.SwapHoriz
        else -> Icons.Rounded.Category
    }
}

fun parseHexColor(hex: String?, fallback: Color = Color(0xFF0F6B5E)): Color {
    if (hex.isNullOrBlank()) return fallback
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }
}

@Composable
fun TransactionItemRow(
    item: TransactionWithDetails,
    hideBalances: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tx = item.transaction
    val isTransfer = tx.type == TransactionType.TRANSFER.name
    val isExpense = tx.type == TransactionType.EXPENSE.name
    val isPending = tx.status == TransactionStatus.PENDING_CATEGORY.name

    val catColor = when {
        isTransfer -> TransferBlue
        item.category != null -> parseHexColor(item.category.colorHex)
        else -> WarningAmber
    }
    val icon = when {
        isTransfer -> Icons.Rounded.SwapHoriz
        else -> iconForName(item.category?.iconName)
    }

    val titleText = when {
        isTransfer -> "${item.wallet?.name ?: "Ví nguồn"} → ${item.toWallet?.name ?: "Ví đích"}"
        isPending -> "Chờ phân loại"
        else -> item.category?.name ?: "Khác"
    }

    val amountColor = when {
        isTransfer -> TransferBlue
        isExpense -> ExpenseCoral
        else -> IncomeGreen
    }

    val amountText = if (hideBalances) {
        "•••••• đ"
    } else {
        when {
            isTransfer -> Formatters.formatVnd(tx.amount)
            isExpense -> Formatters.formatVnd(tx.amount, showSign = true, isExpense = true)
            else -> Formatters.formatVnd(tx.amount, showSign = true, isExpense = false)
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("transaction_item_${tx.id}")
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(catColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = titleText,
                    tint = catColor,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isPending) WarningAmber else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (tx.source == TransactionSource.NOTIFICATION.name) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = "Tự động từ thông báo",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    } else if (tx.source == TransactionSource.AI_TEXT.name || tx.source == TransactionSource.AI_RECEIPT.name) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Tạo bởi AI",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                val subtitleParts = buildList {
                    if (tx.note.isNotBlank()) add(tx.note)
                    item.wallet?.name?.let { if (!isTransfer) add(it) }
                    add(Formatters.formatTime(tx.transactionDate))
                }
                Text(
                    text = subtitleParts.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = amountText,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                fontWeight = FontWeight.Bold,
                color = amountColor
            )
        }
    }
}
