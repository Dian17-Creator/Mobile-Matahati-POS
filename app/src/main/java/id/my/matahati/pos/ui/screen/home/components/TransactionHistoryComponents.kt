package id.my.matahati.pos.ui.screen.home.components

import id.my.matahati.pos.ui.theme.AppPrimaryColor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.my.matahati.pos.R
import id.my.matahati.pos.model.TransactionModel
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun TransactionHistoryList(
    transactions: List<TransactionModel>,
    isLoading: Boolean,
    onTransactionClick: (TransactionModel) -> Unit,
    selectedTransactionId: String? = null,
    loadFailed: Boolean = false,
    onRetry: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (isLoading && transactions.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (loadFailed && transactions.isEmpty()) {
        LoadFailedContent(onRetry = onRetry, modifier = modifier)
        return
    }

    if (transactions.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(text = "Tidak ada transaksi ditemukan", color = Color.Gray)
        }
        return
    }

    // Grouping by date (Safe for API 24)
    val grouped = transactions.groupBy {
        val dateStr = it.transactionDate
        if (dateStr.length >= 10) {
            dateStr.substring(0, 10)
        } else {
            if (dateStr.isBlank()) "Unknown" else dateStr
        }
    }

    fun formatDateHeader(dateStr: String): String {
        return try {
            val inputFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val outputFormat = SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("id-ID"))
            val date = inputFormat.parse(dateStr)
            if (date != null) outputFormat.format(date) else dateStr
        } catch (e: Exception) {
            dateStr
        }
    }

    LazyColumn(modifier = modifier.fillMaxSize()) {
        grouped.forEach { (date, items) ->
            item {
                TransactionDateHeader(formatDateHeader(date))
            }
            items(items, key = { it.id.ifBlank { it.hashCode().toString() } }) { trx ->
                val isSelected = (trx.id == selectedTransactionId)
                TransactionItemCard(
                    transaction = trx,
                    isSelected = isSelected,
                    onClick = { onTransactionClick(trx) }
                )
                HorizontalDivider(thickness = 0.5.dp, color = Color.LightGray.copy(alpha = 0.5f))
            }
        }
    }
}

@Composable
fun TransactionDateHeader(date: String) {
    Surface(
        color = Color(0xFF66BB6A), // Green header
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = date,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        )
    }
}

@Composable
fun TransactionItemCard(
    transaction: TransactionModel,
    onClick: () -> Unit,
    isSelected: Boolean = false
) {
    val statusUpper = transaction.status.uppercase()
    val hasReversals = !transaction.reversals.isNullOrEmpty()
    val isReversalChild = !transaction.nidParentTransaction.isNullOrBlank()
    val isDraft = statusUpper == "DRAFT"
    val isSelfCancelled = statusUpper in listOf("CANCELLED", "CANCEL", "VOID", "VOIDED", "REFUND", "REFUNDED")

    val transactionDateStr = transaction.transactionDate
    val timeStr = try {
        val dateTime = transactionDateStr.replace("T", " ")
        if (dateTime.contains(" ")) {
            dateTime.substringAfter(" ").substring(0, 5)
        } else {
            ""
        }
    } catch (e: Exception) {
        ""
    }

    val formatter = NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID")).apply {
        maximumFractionDigits = 0
    }
    val amountNum = transaction.grandTotal.toDoubleOrNull() ?: 0.0
    val amountStr = formatter.format(amountNum)

    val payment1Name = if (isDraft) "BELUM DIBAYAR" else (transaction.payment?.cname?.uppercase() ?: "CASH")
    val payment2Name = transaction.paymentDual?.cname?.uppercase()
    val isDual = !isDraft && !payment2Name.isNullOrBlank()

    val paymentName = if (isDual) {
        "$payment1Name & $payment2Name (Split Payment)"
    } else {
        payment1Name
    }

    val customerStr = if (!transaction.customerName.isNullOrBlank()) " (${transaction.customerName})" else ""
    val itemsSummary = transaction.details?.joinToString(", ") { "${it.quantity}x ${it.productName}" } ?: ""

    val cardBg = if (isSelected) Color(0xFFEBF3FA) else Color.White

    Surface(
        color = cardBg,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Icon
            val showRedIcon = isSelfCancelled || isReversalChild
            Surface(
                shape = CircleShape,
                color = if (showRedIcon) Color(0xFFFEEBEE) else Color(0xFFFFFFFF),
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isDraft) {
                        Icon(
                            imageVector = Icons.Default.PauseCircleOutline,
                            contentDescription = null,
                            tint = Color(0xFFE65100),
                            modifier = Modifier.size(22.dp)
                        )
                    } else if (showRedIcon) {
                        Icon(
                            imageVector = Icons.Default.Block,
                            contentDescription = null,
                            tint = Color.Red,
                            modifier = Modifier.size(22.dp)
                        )
                    } else {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_matahati_money),
                            contentDescription = null,
                            tint = AppPrimaryColor,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Main Details
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = transaction.transactionNo,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF222222)
                    )
                    Text(text = timeStr, fontSize = 11.sp, color = Color.Gray)
                }

                if (itemsSummary.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = itemsSummary,
                        fontSize = 11.sp,
                        color = Color.Gray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!transaction.orderNote.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Catatan: ${transaction.orderNote}",
                        fontSize = 11.sp,
                        color = Color(0xFFE65100),
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (hasReversals) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "• Ada Transaksi Pembatalan (Reversal)",
                        fontSize = 11.sp,
                        color = Color.Red,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (isReversalChild) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "• Transaksi Reversal Pembatalan",
                        fontSize = 11.sp,
                        color = Color(0xFFD32F2F),
                        fontWeight = FontWeight.Bold
                    )
                }

                if (isDraft) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        color = Color(0xFFFFF3E0),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = "DRAFT / DIGANTUNG",
                            fontSize = 10.sp,
                            color = Color(0xFFE65100),
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                val isPendingDp = statusUpper == "PENDING" && transaction.remainingAmount > 0
                if (isPendingDp) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        color = Color(0xFFFFF3E0),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = "DP / SISA: Rp ${formatter.format(transaction.remainingAmount)}",
                            fontSize = 10.sp,
                            color = Color(0xFFE65100),
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                val displayAmountText = when {
                    isReversalChild -> "$amountStr - $paymentName (REVERSAL)"
                    isSelfCancelled -> "0 (Dibatalkan) - $paymentName"
                    else -> "$amountStr - $paymentName$customerStr"
                }

                Text(
                    text = displayAmountText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (showRedIcon) Color.Red else if (isDraft) Color(0xFFE65100) else AppPrimaryColor
                )
            }
        }
    }
}

/** Ditampilkan bila data gagal dimuat, agar tidak tertukar dengan "data memang kosong". */
@Composable
fun LoadFailedContent(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(text = "Gagal memuat. Periksa koneksi internet.", color = Color.Gray)
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onRetry) { Text("Coba Lagi") }
    }
}
