package id.my.matahati.pos.ui.screen.home.components

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import id.my.matahati.pos.model.CartItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SimulatedReceiptDialog(
    tickets: Map<String, List<CartItem>>,
    transactionNo: String = "001",
    customerName: String? = null,
    paxCount: Int = 1,
    orderType: String? = null,
    tableName: String? = null,
    orderNote: String? = null,
    printType: String? = null,
    onPrint: () -> Unit = {},
    isPrinting: Boolean = false,
    onDismiss: () -> Unit
) {
    val nowStr = remember {
        SimpleDateFormat("dd MMM yyyy HH:mm", Locale.forLanguageTag("id-ID")).format(Date())
    }
    val cleanTrxNo = if (transactionNo.isNotBlank()) transactionNo else "001"

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color.White,
            modifier = Modifier
                .width(400.dp)
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header
                Text(
                    text = "PREVIEW PESANAN",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.DarkGray
                )
                
                Spacer(modifier = Modifier.height(16.dp))

                // Scrollable Content Area
                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                ) {
                    val scrollState = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(scrollState)
                    ) {
                        tickets.forEach { (station, items) ->
                            if (items.isNotEmpty()) {
                                if (station.uppercase() == "BAR") {
                                    items.forEach { item ->
                                        val qty = item.quantity.coerceAtLeast(1)
                                        repeat(qty) { idx ->
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = "--------------------------------",
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 12.sp,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            Text(
                                                text = "STIKER BAR (${idx + 1}/$qty)",
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            Text(
                                                text = "--------------------------------",
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 12.sp,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            
                                            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                                Text(
                                                    text = "No: $cleanTrxNo",
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = item.product.name.uppercase(),
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                if (printType?.contains("ULANG", ignoreCase = true) == true || item.sentQuantity > 0) {
                                                    val barStatus = if (item.sentQuantity > 0) "(Sdh dicetak: ${item.sentQuantity}x)" else "(Cetak Ulang)"
                                                    Text(
                                                        text = barStatus,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color(0xFFD32F2F)
                                                    )
                                                }
                                                if (item.product.isCombo && item.product.comboItems.isNotEmpty()) {
                                                    item.product.comboItems.forEach { comboItem ->
                                                        val totalChildQty = comboItem.qty
                                                        Text(
                                                            text = "  $totalChildQty x ${comboItem.name.uppercase()}",
                                                            fontFamily = FontFamily.Monospace,
                                                            fontSize = 11.sp,
                                                            color = Color.DarkGray
                                                        )
                                                    }
                                                }
                                                if (item.note.isNotBlank()) {
                                                    val (cleanNote, _) = CartItem.parseNoteAndSentQty(item.note)
                                                    if (cleanNote.isNotBlank()) {
                                                        Text(
                                                            text = "Note: $cleanNote",
                                                            fontFamily = FontFamily.Monospace,
                                                            fontSize = 11.sp,
                                                            color = Color.DarkGray
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = nowStr,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 11.sp,
                                                    color = Color.Gray
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    val cleanCust = customerName?.ifBlank { null } ?: "-"
                                    val cleanTrx = if (!transactionNo.isNullOrBlank()) {
                                        if (transactionNo.startsWith("#")) transactionNo else "#$transactionNo"
                                    } else {
                                        "#001"
                                    }
                                    val paxStr = "$paxCount Tamu"
                                    val cleanOrderType = when {
                                        orderType.isNullOrBlank() -> "DINE-IN"
                                        orderType.uppercase().contains("TAKE") -> "TAKE-AWAY"
                                        else -> orderType.uppercase()
                                    }
                                    val typeAndTable = if (!tableName.isNullOrBlank()) {
                                        "$cleanOrderType ($tableName)"
                                    } else {
                                        cleanOrderType
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Pelanggan : $cleanCust",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(text = cleanTrx, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                                        Text(text = paxStr, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                                    }
                                    Text(
                                        text = "--------------------------------",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text(
                                        text = typeAndTable,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (!printType.isNullOrBlank()) {
                                        val upperPrintType = printType.uppercase()
                                        val statusText = if (upperPrintType.contains("ULANG")) {
                                            "*** CETAK ULANG (SUDAH DICETAK) ***"
                                        } else if (upperPrintType.contains("PERUBAHAN")) {
                                            "*** PERUBAHAN PESANAN ***"
                                        } else {
                                            "*** $upperPrintType ***"
                                        }
                                        Text(
                                            text = statusText,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFD32F2F),
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    Text(
                                        text = "--------------------------------",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    
                                    items.forEach { item ->
                                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                            Text(
                                                text = "${item.quantity}x ${item.product.name.uppercase()}",
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (item.sentQuantity > 0) {
                                                Text(
                                                    text = "  * Sudah dicetak sebelumnya: ${item.sentQuantity}x",
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = Color(0xFFD32F2F)
                                                )
                                            }
                                            if (item.product.isCombo && item.product.comboItems.isNotEmpty()) {
                                                item.product.comboItems.forEach { comboItem ->
                                                    val totalChildQty = comboItem.qty * item.quantity
                                                    Text(
                                                        text = "  $totalChildQty x ${comboItem.name.uppercase()}",
                                                        fontFamily = FontFamily.Monospace,
                                                        fontSize = 12.sp,
                                                        color = Color.DarkGray
                                                    )
                                                }
                                            }
                                            if (item.note.isNotBlank()) {
                                                val (cleanNote, _) = CartItem.parseNoteAndSentQty(item.note)
                                                if (cleanNote.isNotBlank()) {
                                                    Text(
                                                        text = "Catatan",
                                                        fontFamily = FontFamily.Monospace,
                                                        fontSize = 11.sp,
                                                        color = Color.DarkGray
                                                    )
                                                    cleanNote.lines().forEach { line ->
                                                        if (line.isNotBlank()) {
                                                            Text(
                                                                text = line.trim().uppercase(),
                                                                fontFamily = FontFamily.Monospace,
                                                                fontSize = 11.sp,
                                                                color = Color.DarkGray
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    if (!orderNote.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(12.dp))
                                        orderNote.trim().lines().forEach { line ->
                                            if (line.isNotBlank()) {
                                                Text(
                                                    text = line.trim().uppercase(),
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    textAlign = TextAlign.Left,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "================================",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
                
                // Action Buttons
                Button(
                    onClick = onPrint,
                    enabled = !isPrinting,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50)),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    if (isPrinting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("MENCETAK...", color = Color.White)
                    } else {
                        Text("CETAK KE PRINTER FISIK", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text("TUTUP", color = Color.White)
                }
            }
        }
    }
}
