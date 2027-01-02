package id.my.matahati.pos.ui.screen.home.components

import android.content.Intent
import android.net.Uri
import id.my.matahati.pos.ui.theme.AppPrimaryColor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.my.matahati.pos.model.TransactionDetailModel
import id.my.matahati.pos.model.TransactionModel
import id.my.matahati.pos.model.comboItemsFor
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun TransactionDetailScreen(
    transaction: TransactionModel,
    onBack: () -> Unit = {},
    showBackButton: Boolean = true,
    currentDate: String = "",
    onDateClick: (() -> Unit)? = null,
    onSendToKitchen: () -> Unit = {},
    onPrintReceipt: (() -> Unit)? = null,
    onVoidRefundClick: () -> Unit = {},
    onItemVoidRefundClick: ((TransactionDetailModel?) -> Unit)? = null,
    onSettlePaymentClick: (() -> Unit)? = null,
    isTablet: Boolean = false,
    modifier: Modifier = Modifier,
    products: List<id.my.matahati.pos.model.Product> = emptyList()
) {
    val context = LocalContext.current
    val formatter = NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID")).apply {
        maximumFractionDigits = 0
    }

    fun formatStringNum(str: String?): String {
        return formatter.format(str?.toDoubleOrNull() ?: 0.0)
    }

    val statusUpper = transaction.status.uppercase()
    val isCancelled = statusUpper in listOf("CANCELLED", "CANCEL", "VOID", "VOIDED", "REFUND", "REFUNDED")
    val isDraft = statusUpper == "DRAFT"
    val isReversalChild = !transaction.nidParentTransaction.isNullOrBlank()
    val cashierName = transaction.posUser?.user?.name ?: "Unknown"
    val hasPartialHistory = transaction.details?.any { it.qtyVoid > 0 || it.qtyRefund > 0 } == true

    val displayGrandTotal = (transaction.grandTotal ?: "0").toDoubleOrNull() ?: 0.0
    val isDpPending = statusUpper == "PENDING" && transaction.remainingAmount > 0

    var showPartialActionWarningDialog by remember { mutableStateOf(false) }

    fun formatTransactionDate(rawDate: String): String {
        if (rawDate.isBlank()) return ""
        return try {
            val cleanDate = rawDate
                .replace("T", " ")
                .replace("Z", "")
                .substringBefore(".")
                .trim()

            val localeId = Locale.forLanguageTag("id-ID")
            val inputPatterns = listOf(
                "yyyy-MM-dd HH:mm:ss",
                "yyyy-MM-dd HH:mm",
                "yyyy-MM-dd"
            )

            var parsedDate: java.util.Date? = null
            var matchedPattern = ""

            for (pattern in inputPatterns) {
                try {
                    val sdfInput = SimpleDateFormat(pattern, Locale.US)
                    val d = sdfInput.parse(cleanDate)
                    if (d != null) {
                        parsedDate = d
                        matchedPattern = pattern
                        break
                    }
                } catch (_: Exception) {
                }
            }

            if (parsedDate != null) {
                val hasTime = matchedPattern.contains("HH:mm")
                val outputPattern = if (hasTime) "EEEE, dd-MM-yyyy HH:mm" else "EEEE, dd-MM-yyyy"
                val sdfOutput = SimpleDateFormat(outputPattern, localeId)
                sdfOutput.format(parsedDate)
            } else {
                cleanDate
            }
        } catch (e: Exception) {
            rawDate.replace("T", " ").substringBefore(".")
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        // Header Bar
        Surface(
            color = AppPrimaryColor,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (!isTablet) Modifier.statusBarsPadding() else Modifier)
                    .height(56.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = transaction.transactionNo.ifBlank { "Detail Transaksi" },
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onDateClick != null && currentDate.isNotBlank()) {
                        Surface(
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                            color = Color.White.copy(alpha = 0.18f),
                            modifier = Modifier.clickable { onDateClick() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = currentDate,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Default.CalendarToday,
                                    contentDescription = "Pilih Tanggal",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    if (showBackButton) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.Default.Close, contentDescription = "Tutup", tint = Color.White)
                        }
                    }
                }
            }
        }

        // Content
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            // Info Atas
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                InfoIconRow(
                    icon = Icons.Default.AccessTime,
                    text = formatTransactionDate(transaction.transactionDate)
                )
                InfoIconRow(
                    icon = Icons.Default.Person,
                    text = "($cashierName)"
                )
                if (!transaction.orderType.isNullOrBlank()) {
                    InfoIconRow(
                        icon = Icons.Default.Restaurant,
                        text = "${transaction.orderType} (${transaction.visitorCount} Pax)"
                    )
                }
                if (!transaction.orderNote.isNullOrBlank()) {
                    InfoIconRow(
                        icon = Icons.Default.ChatBubbleOutline,
                        text = "Catatan: ${transaction.orderNote}"
                    )
                }
                val payment1Name = transaction.payment?.cname?.uppercase() ?: "CASH"
                val payment2Name = transaction.paymentDual?.cname?.uppercase()
                val isDual = !payment2Name.isNullOrBlank()

                val paymentInfoText = when {
                    isDraft -> "Rp ${formatStringNum(displayGrandTotal.toString())} - BELUM DIBAYAR (DRAFT)"
                    isCancelled -> "Rp ${formatStringNum(displayGrandTotal.toString())} - $payment1Name (${transaction.status})"
                    isDual -> "Rp ${formatStringNum(displayGrandTotal.toString())} - $payment1Name & $payment2Name (Split Payment)"
                    isDpPending -> "DP Rp ${formatStringNum(transaction.dpAmount.toString())} (Sisa Rp ${formatStringNum(transaction.remainingAmount.toString())}) - $payment1Name"
                    else -> "Rp ${formatStringNum(displayGrandTotal.toString())} - $payment1Name"
                }

                InfoIconRow(
                    icon = Icons.Default.AttachMoney,
                    text = paymentInfoText,
                    textColor = if (isCancelled) Color.Red else Color.Black
                )

                if (isDraft) {
                    Surface(
                        color = Color(0xFFFFF3E0),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "STATUS: DRAFT / DIGANTUNG",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFE65100)
                            )
                            Text(
                                text = "Pesanan belum dibayar. Buka lewat ikon pesanan menggantung di kasir.",
                                fontSize = 12.sp,
                                color = Color(0xFFE65100)
                            )
                        }
                    }
                }

                if (isDpPending) {
                    Surface(
                        color = Color(0xFFFFF3E0),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "STATUS: DP / RESERVASI",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFE65100)
                                )
                                Text(
                                    text = "Sisa Tagihan: Rp ${formatStringNum(transaction.remainingAmount.toString())}",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFFE65100)
                                )
                            }
                            if (onSettlePaymentClick != null) {
                                Button(
                                    onClick = onSettlePaymentClick,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE65100)),
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(6.dp)
                                ) {
                                    Text("PELUNASAN", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }

            // Table Header
            Surface(
                color = Color(0xFFDBDBDB),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = "Item",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.DarkGray,
                        modifier = Modifier.weight(0.45f)
                    )
                    Text(
                        text = "Qty",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.DarkGray,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(0.2f)
                    )
                    Text(
                        text = "Total",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.DarkGray,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(0.35f)
                    )
                }
            }

            // List Items
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                val details = transaction.details ?: emptyList()
                items(details) { item ->
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(0.45f)) {
                                Text(
                                    text = item.productName,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                products.comboItemsFor(item.productId).forEach { comboItem ->
                                    Text(
                                        text = "${comboItem.qty * item.quantity} x ${comboItem.name}",
                                        fontSize = 12.sp,
                                        color = Color(0xFF475569),
                                        modifier = Modifier.padding(start = 8.dp, top = 1.dp)
                                    )
                                }
                                if (item.qtyVoid > 0 || item.qtyRefund > 0) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (item.qtyVoid > 0) {
                                            Surface(
                                                color = Color(0xFFFFEBEE),
                                                shape = androidx.compose.foundation.shape.RoundedCornerShape(4.dp)
                                            ) {
                                                Text(
                                                    text = "${item.qtyVoid}/${item.quantity} Voided",
                                                    fontSize = 10.sp,
                                                    color = Color.Red,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        if (item.qtyRefund > 0) {
                                            Surface(
                                                color = Color(0xFFFFF3E0),
                                                shape = androidx.compose.foundation.shape.RoundedCornerShape(4.dp)
                                            ) {
                                                Text(
                                                    text = "${item.qtyRefund}/${item.quantity} Refunded",
                                                    fontSize = 10.sp,
                                                    color = Color(0xFFE65100),
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Text(
                                text = "${item.quantity}x",
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(0.2f)
                            )

                            Row(
                                modifier = Modifier.weight(0.35f),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val effectiveItemQty = if (isReversalChild) item.quantity else item.qtyAvailable
                                val activeSubtotal = (item.price.toDoubleOrNull() ?: 0.0) * effectiveItemQty
                                Text(
                                    text = formatStringNum(activeSubtotal.toString()),
                                    fontSize = 14.sp,
                                    textAlign = TextAlign.End
                                )

                                if (!isCancelled && onItemVoidRefundClick != null) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    IconButton(
                                        onClick = { onItemVoidRefundClick(item) },
                                        enabled = item.qtyAvailable > 0,
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.RemoveCircleOutline,
                                            contentDescription = "Void/Refund Item",
                                            tint = if (item.qtyAvailable > 0) Color.Red else Color.LightGray,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (!item.note.isNullOrBlank()) {
                            val (cleanNote, _) = id.my.matahati.pos.model.CartItem.parseNoteAndSentQty(item.note)
                            if (cleanNote.isNotBlank()) {
                                Text(
                                    text = "Note: $cleanNote",
                                    fontSize = 12.sp,
                                    color = Color.Gray,
                                    modifier = Modifier.padding(start = 16.dp, bottom = 12.dp)
                                )
                            }
                        }
                        HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))
                    }
                }

                // Summary inside LazyColumn to scroll together
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.Top
                    ) {
                        // Pajak row with background
                        val taxVal = (transaction.tax ?: "0").toDoubleOrNull() ?: 0.0
                        val taxMode = transaction.taxMode
                        val taxPercent = transaction.taxPercent ?: 0.0
                        if (taxVal > 0 || taxMode == "INCLUDE") {
                            Surface(
                                color = Color(0xFFF3F3F3),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val taxLabelText = when {
                                        taxMode == "INCLUDE" && taxPercent > 0 -> "Pajak ${taxPercent.toInt()}% (Include)"
                                        taxMode == "INCLUDE" -> "Pajak (Include)"
                                        taxPercent > 0 -> "Pajak ${taxPercent.toInt()}%"
                                        else -> "Pajak"
                                    }
                                    Text(text = taxLabelText, fontSize = 12.sp, color = Color.Black)
                                    Text(
                                        text = formatStringNum(transaction.tax),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.Black
                                    )
                                }
                            }
                        }

                        val shippingVal = (transaction.shippingCost ?: "0").toDoubleOrNull() ?: 0.0
                        if (shippingVal > 0) {
                            Surface(
                                color = Color(0xFFF3F3F3),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(text = "Ongkos Kirim", fontSize = 12.sp, color = Color.Black)
                                    Text(
                                        text = formatStringNum(transaction.shippingCost ?: "0"),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.Black
                                    )
                                }
                            }
                        }

                        // Catatan Pesanan row
                        if (!transaction.orderNote.isNullOrBlank()) {
                            Surface(
                                color = Color(0xFFF3F3F3),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(text = "Catatan", fontSize = 12.sp, color = Color.Black)
                                    Text(
                                        text = transaction.orderNote,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.Black,
                                        textAlign = TextAlign.End
                                    )
                                }
                            }
                        }

                        // Jumlah Item row
                        Surface(
                            color = Color.White,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Jumlah Item: ${transaction.itemCount}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.DarkGray,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }

                        // Catatan Batal
                        val noteToShow = transaction.voidNote ?: transaction.refundNote ?: transaction.cancelNote
                        if (isCancelled && !noteToShow.isNullOrBlank()) {
                            Surface(
                                color = Color(0xFFFFEBEE),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Alasan Pembatalan: $noteToShow",
                                    fontSize = 12.sp,
                                    color = Color.Red,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                            }
                        }

                        // Dilayani Oleh row
                        Surface(
                            color = Color(0xFFF3F3F3),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Dilayani Oleh: $cashierName",
                                fontSize = 12.sp,
                                color = Color.Black,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }

        // Bottom Bar
        Surface(
            color = Color.White,
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (!isTablet) Modifier.navigationBarsPadding() else Modifier)
            ) {
                HorizontalDivider(color = AppPrimaryColor, thickness = 2.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Total Left
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Total",
                            fontSize = 11.sp,
                            color = AppPrimaryColor,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.align(Alignment.TopStart)
                        )
                        Text(
                            text = "Rp ${formatStringNum(displayGrandTotal.toString())}",
                            fontSize = 24.sp,
                            color = AppPrimaryColor,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }

                    // Option Button Right with Pop-up Menu
                    var showOptionsMenu by remember { mutableStateOf(false) }

                    Box {
                        Surface(
                            color = AppPrimaryColor,
                            modifier = Modifier
                                .width(64.dp)
                                .fillMaxHeight()
                                .clickable { showOptionsMenu = true }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.List,
                                    contentDescription = "Opsi",
                                    tint = Color.White
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showOptionsMenu,
                            onDismissRequest = { showOptionsMenu = false },
                            modifier = Modifier.background(Color.White)
                        ) {
                            if (isDpPending && onSettlePaymentClick != null) {
                                DropdownMenuItem(
                                    text = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.Payments,
                                                contentDescription = null,
                                                tint = Color(0xFFE65100),
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Text("Pelunasan DP", color = Color(0xFFE65100), fontWeight = FontWeight.Bold)
                                        }
                                    },
                                    onClick = {
                                        showOptionsMenu = false
                                        onSettlePaymentClick()
                                    }
                                )
                                HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))
                            }

                            DropdownMenuItem(
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Restaurant,
                                            contentDescription = null,
                                            tint = AppPrimaryColor,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text("Kirim ke Dapur", color = Color.DarkGray)
                                    }
                                },
                                onClick = {
                                    showOptionsMenu = false
                                    onSendToKitchen()
                                }
                            )

                            if (onPrintReceipt != null && !isDraft) {
                                HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))
                                DropdownMenuItem(
                                    text = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.Print,
                                                contentDescription = null,
                                                tint = AppPrimaryColor,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Text("Cetak Struk", color = Color.DarkGray)
                                        }
                                    },
                                    onClick = {
                                        showOptionsMenu = false
                                        onPrintReceipt()
                                    }
                                )
                            }

                            val pdfUrl = transaction.pdfUrl
                            if (!pdfUrl.isNullOrBlank() && !isDraft) {
                                HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))
                                DropdownMenuItem(
                                    text = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.PictureAsPdf,
                                                contentDescription = null,
                                                tint = AppPrimaryColor,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Text("Buka Invoice Digital", color = Color.DarkGray)
                                        }
                                    },
                                    onClick = {
                                        showOptionsMenu = false
                                        try {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(pdfUrl))
                                            context.startActivity(intent)
                                        } catch (_: Exception) {
                                        }
                                    }
                                )

                                HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))
                                DropdownMenuItem(
                                    text = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.Share,
                                                contentDescription = null,
                                                tint = AppPrimaryColor,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Text("Bagikan Invoice Digital", color = Color.DarkGray)
                                        }
                                    },
                                    onClick = {
                                        showOptionsMenu = false
                                        try {
                                            val shareText = "Halo, berikut link invoice digital transaksi ${transaction.transactionNo}:\n$pdfUrl"
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, shareText)
                                            }
                                            val chooser = Intent.createChooser(intent, "Bagikan Invoice Digital")
                                            context.startActivity(chooser)
                                        } catch (_: Exception) {
                                        }
                                    }
                                )
                            }

                            val canVoidRefund = statusUpper !in listOf("VOID", "REFUND", "CANCELLED", "CANCEL", "VOIDED", "REFUNDED") && !transaction.isFullyReversed && !isDraft

                            if (canVoidRefund) {
                                if (onItemVoidRefundClick != null) {
                                    HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))
                                    DropdownMenuItem(
                                        text = {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.RemoveCircleOutline,
                                                    contentDescription = null,
                                                    tint = AppPrimaryColor,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Text("Void / Refund Per Item", color = AppPrimaryColor, fontWeight = FontWeight.SemiBold)
                                            }
                                        },
                                        onClick = {
                                            showOptionsMenu = false
                                            onItemVoidRefundClick(null)
                                        }
                                    )
                                }

                                HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))
                                DropdownMenuItem(
                                    text = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.MoneyOff,
                                                contentDescription = null,
                                                tint = if (hasPartialHistory) Color.Gray else Color.Red,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Text("Pengembalian / Batal (Semua)", color = if (hasPartialHistory) Color.Gray else Color.Red, fontWeight = FontWeight.SemiBold)
                                        }
                                    },
                                    onClick = {
                                        showOptionsMenu = false
                                        if (hasPartialHistory) {
                                            showPartialActionWarningDialog = true
                                        } else {
                                            onVoidRefundClick()
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Warning Dialog for Full Transaction Void/Refund when Partial Actions exist
    if (showPartialActionWarningDialog) {
        AlertDialog(
            onDismissRequest = { showPartialActionWarningDialog = false },
            title = {
                Text(
                    text = "Tidak Dapat Membatalkan Penuh",
                    fontWeight = FontWeight.Bold,
                    color = Color.Red
                )
            },
            text = {
                Text("Transaksi ini sudah memiliki riwayat partial item action, tidak bisa dibatalkan secara penuh sekaligus.")
            },
            confirmButton = {
                Button(
                    onClick = { showPartialActionWarningDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = AppPrimaryColor)
                ) {
                    Text("Mengerti")
                }
            }
        )
    }
}

@Composable
private fun InfoIconRow(
    icon: ImageVector,
    text: String,
    textColor: Color = Color.Black
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            shape = androidx.compose.foundation.shape.CircleShape,
            color = Color.Transparent,
            border = androidx.compose.foundation.BorderStroke(1.dp, Color.Gray.copy(alpha = 0.5f)),
            modifier = Modifier.size(24.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.Gray,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(text = text, fontSize = 14.sp, color = textColor)
    }
}
