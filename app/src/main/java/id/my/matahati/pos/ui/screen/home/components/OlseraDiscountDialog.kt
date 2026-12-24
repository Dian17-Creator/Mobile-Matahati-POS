package id.my.matahati.pos.ui.screen.home.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import id.my.matahati.pos.model.CartItem
import id.my.matahati.pos.model.Customer
import id.my.matahati.pos.model.Voucher
import id.my.matahati.pos.ui.theme.AppPrimaryColor
import java.text.NumberFormat
import java.util.Locale

@Composable
fun OlseraDiscountDialog(
    vouchers: List<Voucher>,
    cartSubtotal: Double,
    cartItems: List<CartItem> = emptyList(),
    selectedCustomer: Customer? = null,
    initialManualDiscount: String = "",
    onDismiss: () -> Unit,
    onVoucherSelected: (Voucher) -> Unit = {},
    onManualDiscountApplied: (String) -> Unit = {}
) {
    // Nilai disimpan sebagai angka saja; tipe (Rp / %) dipilih lewat tombol. Ke luar tetap dikirim "10000" atau "10%".
    var isPercent by remember { mutableStateOf(initialManualDiscount.trim().endsWith("%")) }
    var manualDiscount by remember {
        mutableStateOf(initialManualDiscount.trim().removeSuffix("%").trim())
    }

    val applyManualDiscount = {
        val value = manualDiscount.trim()
        onManualDiscountApplied(if (value.isNotEmpty() && isPercent) "$value%" else value)
        onDismiss()
    }

    val formatter = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("id-ID")).apply {
        maximumFractionDigits = 0
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .width(500.dp)
                .heightIn(max = 520.dp)
                .padding(16.dp)
                .clip(RoundedCornerShape(12.dp)),
            color = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                // Title Area with Close Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Terapkan Diskon",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                    
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Tutup",
                            tint = Color.Gray
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Manual Discount Input + switch tipe (Rp | %) yang menyatu di sisi kanan kolom
                // Tinggi baris mengikuti kolom (tidak dipatok) agar teks tidak terpotong saat font diperbesar.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                ) {
                    OutlinedTextField(
                        value = manualDiscount,
                        onValueChange = { raw ->
                            manualDiscount = if (isPercent) sanitizePercentInput(raw) else raw.filter { it.isDigit() }
                        },
                        label = { Text("Diskon Manual", maxLines = 1) },
                        placeholder = { Text(if (isPercent) "Contoh: 10" else "Contoh: 10000", maxLines = 1) },
                        // Enter di keyboard = selesai (sama seperti tombol SIMPAN), bukan baris baru.
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (isPercent) KeyboardType.Decimal else KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { applyManualDiscount() }),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AppPrimaryColor,
                            unfocusedBorderColor = Color.LightGray
                        )
                    )

                    DiscountTypeToggle(isPercent = isPercent) { selectPercent ->
                        if (selectPercent != isPercent) {
                            isPercent = selectPercent
                            manualDiscount = ""
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Voucher Tersedia",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Gray
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Voucher List (Flexible height, internal scroll)
                if (vouchers.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Tidak ada voucher yang tersedia saat ini",
                            color = Color.Gray,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(vouchers) { voucher ->
                            val eligibleSubtotal = if (!voucher.isAllProductsCategoriesAndCombos()) {
                                cartItems.filter { item ->
                                    voucher.isEligibleForItem(item.product.categoryId, item.product.id)
                                }.sumOf { it.totalPrice }
                            } else {
                                cartSubtotal
                            }

                            val isCustTypeEligible = voucher.isEligibleForCustomer(selectedCustomer)
                            val hasGroupItems = voucher.isAllProductsCategoriesAndCombos() || eligibleSubtotal > 0
                            val isEligible = cartSubtotal >= voucher.minSpend && hasGroupItems && isCustTypeEligible
                            val isOutOfStock = !voucher.isUnlimitedQty && voucher.remainingQuota <= 0

                            val applicableNames = voucher.grpProductNames + voucher.productNames + voucher.comboProductNames
                            val groupBadgeText = when {
                                applicableNames.isNotEmpty() -> "Khusus: ${applicableNames.joinToString(", ")}"
                                !voucher.productGroup.isNullOrBlank() -> "Khusus: ${voucher.productGroup}"
                                else -> "Berlaku untuk semua produk"
                            }

                            val custTypeBadgeText = if (voucher.custTypeNames.isNotEmpty()) {
                                "Khusus Pelanggan: ${voucher.custTypeNames.joinToString(", ")}"
                            } else null

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isEligible && !isOutOfStock) Color(0xFFF8FAFC) else Color(0xFFF1F5F9).copy(alpha = 0.5f),
                                border = BorderStroke(1.dp, if (isEligible && !isOutOfStock) Color(0xFFE2E8F0) else Color.Transparent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = isEligible && !isOutOfStock) { 
                                        onVoucherSelected(voucher)
                                        onDismiss()
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ConfirmationNumber,
                                        contentDescription = null,
                                        tint = if (isEligible) AppPrimaryColor else Color.Gray,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    
                                    Spacer(modifier = Modifier.width(16.dp))
                                    
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = voucher.code,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isEligible) Color.Black else Color.Gray
                                        )

                                        if (custTypeBadgeText != null) {
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = if (isEligible) Color(0xFFE3F2FD) else Color(0xFFF1F5F9),
                                                modifier = Modifier.padding(vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = custTypeBadgeText,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = if (isEligible) Color(0xFF1565C0) else Color.DarkGray,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = if (isEligible && (applicableNames.isNotEmpty() || !voucher.productGroup.isNullOrBlank())) Color(0xFFE8F5E9) else Color(0xFFF1F5F9),
                                            modifier = Modifier.padding(vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = groupBadgeText,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = if (isEligible && (applicableNames.isNotEmpty() || !voucher.productGroup.isNullOrBlank())) Color(0xFF2E7D32) else Color.DarkGray,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }

                                        if (voucher.description.isNotBlank()) {
                                            Text(
                                                text = voucher.description,
                                                fontSize = 12.sp,
                                                color = Color.DarkGray,
                                                maxLines = 1
                                            )
                                        }
                                        
                                        Spacer(modifier = Modifier.height(4.dp))
                                        
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "Potongan: ${voucher.discountDisplay}",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isEligible) Color(0xFF2E7D32) else Color.Gray
                                            )
                                        }
                                        
                                        Text(
                                            text = "Min. Belanja: ${formatter.format(voucher.minSpend)}",
                                            fontSize = 11.sp,
                                            color = if (isEligible) Color.DarkGray else Color(0xFFD32F2F)
                                        )

                                        if (!isCustTypeEligible) {
                                            Text(
                                                text = "Voucher hanya berlaku untuk tipe pelanggan: ${voucher.custTypeNames.joinToString(", ")}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = Color(0xFFD32F2F)
                                            )
                                        }

                                        if (!hasGroupItems) {
                                            val names = applicableNames.ifEmpty { listOf(voucher.productGroup ?: "produk tertentu") }
                                            Text(
                                                text = "Voucher hanya berlaku untuk: ${names.joinToString(", ")}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = Color(0xFFD32F2F)
                                            )
                                        }

                                        Text(
                                            text = "Berlaku s/d: ${if (voucher.isUnlimitedDate) "-" else voucher.endDate}",
                                            fontSize = 11.sp,
                                            color = Color.Gray
                                        )
                                    }

                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "Sisa: ${if (voucher.isUnlimitedQty) "-" else voucher.remainingQuota}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isOutOfStock) Color.Red else Color.DarkGray
                                        )
                                        if (!isEligible) {
                                            Icon(
                                                imageVector = Icons.Default.Info,
                                                contentDescription = "Syarat tidak terpenuhi",
                                                tint = Color(0xFFD32F2F),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Full-width SIMPAN Button
                Button(
                    onClick = applyManualDiscount,
                    colors = ButtonDefaults.buttonColors(containerColor = AppPrimaryColor),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("SIMPAN", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        }
    }
}

/**
 * Switch tipe diskon manual (Rp | %) yang menyatu dengan kolom angka di sebelah kirinya.
 * Sejajar dengan garis tepi kolom dan digeser 1dp ke kiri agar garisnya menyatu.
 * [onSelect] menerima true bila % dipilih.
 */
@Composable
private fun DiscountTypeToggle(isPercent: Boolean, onSelect: (Boolean) -> Unit) {
    val shape = RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp)
    // OutlinedTextField berlabel menyisakan ruang setengah tinggi label (8sp) di atas garis tepinya.
    val labelInset = with(LocalDensity.current) { 8.sp.toDp() }
    Row(
        modifier = Modifier
            .offset(x = (-1).dp)
            .padding(top = labelInset)
            .fillMaxHeight()
            .clip(shape)
            .border(1.dp, Color.LightGray, shape)
    ) {
        DiscountTypeSegment(label = "Rp", selected = !isPercent) { onSelect(false) }
        DiscountTypeSegment(label = "%", selected = isPercent) { onSelect(true) }
    }
}

@Composable
private fun DiscountTypeSegment(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .background(if (selected) AppPrimaryColor else Color(0xFFF1F5F9))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) Color.White else Color.DarkGray
        )
    }
}

/** Persen: hanya angka dan satu pemisah desimal; koma diganti titik agar terbaca parser. */
private fun sanitizePercentInput(raw: String): String {
    val normalized = raw.replace(',', '.').filter { it.isDigit() || it == '.' }
    val firstDot = normalized.indexOf('.')
    return if (firstDot < 0) {
        normalized
    } else {
        normalized.substring(0, firstDot + 1) + normalized.substring(firstDot + 1).replace(".", "")
    }
}
