package id.my.matahati.pos.ui.screen.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Redeem
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.painterResource
import id.my.matahati.pos.R
import id.my.matahati.pos.model.CartItem
import id.my.matahati.pos.model.CartMenuItem
import id.my.matahati.pos.model.Customer
import id.my.matahati.pos.model.LoyaltyCalculator
import id.my.matahati.pos.model.LoyaltyRewardDto
import id.my.matahati.pos.model.RedeemedReward
import id.my.matahati.pos.model.expanded
import java.text.NumberFormat
import java.util.Locale

import id.my.matahati.pos.ui.theme.AppPrimaryColor
import id.my.matahati.pos.ui.theme.AppPrimaryLight
import id.my.matahati.pos.ui.theme.OlseraLightBg

val OlseraGreenPay = Color(0xFF4CAF50)
val OlseraHeaderBlue = AppPrimaryColor

// Bobot kolom tabel keranjang (dipakai judul tabel & baris item)
private const val CART_COL_ITEM_WEIGHT = 0.50f
private const val CART_COL_QTY_WEIGHT = 0.15f
private const val CART_COL_TOTAL_WEIGHT = 0.35f

// Lebar minimum satu tombol aksi cepat & jumlah slot per baris
private val QUICK_ACTION_MIN_SLOT_WIDTH = 56.dp
private const val QUICK_ACTION_MIN_SLOTS = 4
private const val QUICK_ACTION_MAX_SLOTS = 7

private data class QuickActionData(
    val menuItem: CartMenuItem,
    val onClick: () -> Unit
)

@Composable
fun OlseraCartPanel(
    cartItems: List<CartItem>,
    customers: List<Customer>,
    orderType: String,
    onIncreaseQuantity: (CartItem) -> Unit,
    onDecreaseQuantity: (CartItem) -> Unit,
    onItemClick: (CartItem) -> Unit,
    onDiscountClick: () -> Unit = {},
    onRemoveDiscountClick: () -> Unit = {},
    onClearCart: () -> Unit,
    onCheckoutClick: () -> Unit,
    onSendToKitchenClick: () -> Unit = {},
    onCheckPrintClick: () -> Unit = {},
    selectedCustomerName: String,
    onCustomerSelected: (Customer) -> Unit,
    onOpenCustomerPanel: () -> Unit = {},
    selectedTable: String = "",
    onHoldCart: () -> Unit = {},
    modifier: Modifier = Modifier,
    cashierName: String = "april",
    servedByName: String = cashierName,
    onServedByClick: () -> Unit = {},
    orderNote: String = "",
    onOrderNoteClick: () -> Unit = {},
    discountAmount: Double = 0.0,
    taxAmount: Double = 0.0,
    taxLabel: String = "Pajak",
    taxPercent: Double = 0.0,
    taxMode: String = "NONE",
    allowManualTaxExempt: Boolean = false,
    isManualTaxExempt: Boolean = false,
    onManualTaxExemptChange: (Boolean) -> Unit = {},
    grandTotal: Double = 0.0,
    isSubmitting: Boolean = false,
    redeemedRewards: List<RedeemedReward> = emptyList(),
    rewardDiscountAmount: Double = 0.0,
    onTebusPointClick: () -> Unit = {},
    onRemoveRedeemedReward: (Int) -> Unit = {},
    onRedeemedRewardClick: (Int) -> Unit = {},
    shippingCost: Double = 0.0,
    onShippingClick: () -> Unit = {},
    onRemoveShippingClick: () -> Unit = {}
) {
    val subtotal = cartItems.sumOf { it.totalPrice }
    val totalAmount = if (grandTotal > 0) grandTotal else (subtotal - discountAmount - rewardDiscountAmount).coerceAtLeast(0.0) + shippingCost
    val redeemedProductRewards = redeemedRewards.withIndex().filter { it.value.reward.isProductReward }
    val redeemedPoints = LoyaltyCalculator.pointsFor(redeemedRewards.expanded())
    val totalItemsCount = cartItems.sumOf { it.quantity } + redeemedProductRewards.sumOf { it.value.units * it.value.reward.freeQuantity }
    var showMore by remember { mutableStateOf(false) }

    Surface(
        color = Color.White,
        shape = RoundedCornerShape(0.dp),
        shadowElevation = 0.dp,
        modifier = modifier.fillMaxHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth()
        ) {
            // Header Status: Left = Customer Icon, Center = Order Type & Customer Text, Right = Plus Button
            Surface(
                color = Color.White,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left: Customer Icon Button
                    IconButton(
                        onClick = onOpenCustomerPanel,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(OlseraHeaderBlue.copy(alpha = 0.1f))
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_pos_profile),
                            contentDescription = "Pilih Pelanggan",
                            tint = OlseraHeaderBlue,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    // Center: Order Type & Customer Name Text
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        if (orderType.isBlank() && selectedCustomerName.isBlank()) {
                            Text(
                                text = "Pesanan Baru",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = OlseraHeaderBlue,
                                textAlign = TextAlign.Center
                            )
                        } else {
                            if (orderType.isNotBlank()) {
                                val orderTypeDisplay = if (orderType.uppercase() == "TAKE_AWAY" || orderType.uppercase() == "TAKEAWAY" || orderType.uppercase().contains("TAKE")) "TAKE-AWAY / OFFLINE" else orderType
                                Text(
                                    text = orderTypeDisplay,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OlseraHeaderBlue,
                                    textAlign = TextAlign.Center
                                )
                            }
                            if (selectedCustomerName.isNotBlank()) {
                                Text(
                                    text = selectedCustomerName,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = OlseraHeaderBlue,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    // Right: Plus Button (Simpan ke Pesanan Menggantung / Draft)
                    val isReservation = orderType.uppercase() == "RESERVATION" || orderType.uppercase() == "RESERVASI"
                    val isHoldEnabled = !isSubmitting && (cartItems.isNotEmpty() || isReservation)
                    IconButton(
                        onClick = onHoldCart,
                        enabled = isHoldEnabled,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(if (isHoldEnabled) OlseraHeaderBlue else Color.Gray)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Simpan ke Pesanan Menggantung",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Table Header: Item | Qty | Total
            Surface(
                color = Color(0xFFDBDBDB),
                modifier = Modifier.fillMaxWidth()
            ) {
                // Bobot kolom sama dengan OlseraCartItemRow agar judul sejajar dengan isi
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Item",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.DarkGray,
                        textAlign = TextAlign.Start,
                        maxLines = 1,
                        modifier = Modifier.weight(CART_COL_ITEM_WEIGHT)
                    )
                    Text(
                        text = "Qty",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.DarkGray,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.weight(CART_COL_QTY_WEIGHT)
                    )
                    Text(
                        text = "Total",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.DarkGray,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        modifier = Modifier.weight(CART_COL_TOTAL_WEIGHT)
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.Top
            ) {

                items(
                    items = cartItems,
                    key = { it.product.id }
                ) { cartItem ->

                    OlseraCartItemRow(
                        cartItem = cartItem,
                        onIncrease = {
                            onIncreaseQuantity(cartItem)
                        },
                        onDecrease = {
                            onDecreaseQuantity(cartItem)
                        },
                        onClick = {
                            onItemClick(cartItem)
                        }
                    )
                }

                // Item hasil tebus poin: baris terpisah dari item yang dibayar, harga 0, diberi label Redeemed.
                items(
                    items = redeemedProductRewards,
                    key = { "reward-${it.index}-${it.value.reward.nid}" }
                ) { indexed ->
                    OlseraRedeemedRewardRow(
                        item = indexed.value,
                        onClick = { onRedeemedRewardClick(indexed.index) },
                        onRemove = { onRemoveRedeemedReward(indexed.index) }
                    )
                }

                if (redeemedRewards.isNotEmpty()) {
                    item {
                        Surface(
                            color = Color(0xFFE8F5E9),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Ditebus",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF2E7D32)
                                    )
                                    Text(
                                        text = "-${formatRawCurrency(redeemedPoints)} pts",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF2E7D32)
                                    )
                                }
                                if (rewardDiscountAmount > 0) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Diskon Tebus Poin",
                                            fontSize = 12.sp,
                                            color = Color.Black
                                        )
                                        Text(
                                            text = "-${formatRawCurrency(rewardDiscountAmount)}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFD32F2F)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (cartItems.isNotEmpty() || redeemedRewards.isNotEmpty()) {
                    if (discountAmount > 0) {
                        item {
                            Surface(
                                color = Color(0xFFFFF9C4), // Light yellow for discount
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Diskon",
                                        fontSize = 12.sp,
                                        color = Color.Black,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "-${formatRawCurrency(discountAmount)}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFD32F2F)
                                        )
                                        IconButton(
                                            onClick = onRemoveDiscountClick,
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Hapus Diskon",
                                                tint = Color(0xFFD32F2F),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Ongkos kirim: tampil tepat setelah baris diskon/pajak, sebelum catatan
                    if (shippingCost > 0) {
                        item {
                            Surface(
                                color = Color(0xFFE3F2FD),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onShippingClick)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Ongkos Kirim",
                                        fontSize = 12.sp,
                                        color = Color.Black,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "Rp ${formatRawCurrency(shippingCost)}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.Black
                                        )
                                        IconButton(
                                            onClick = onRemoveShippingClick,
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Hapus Ongkos Kirim",
                                                tint = Color(0xFFD32F2F),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (orderNote.isNotBlank()) {
                        item {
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
                                    Text(
                                        text = "Catatan",
                                        fontSize = 12.sp,
                                        color = Color.Black
                                    )
                                    Text(
                                        text = orderNote,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.Black,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Surface(
                            color = Color.White,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Jumlah Item: $totalItemsCount",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.DarkGray,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        horizontal = 16.dp,
                                        vertical = 8.dp
                                    )
                            )
                        }
                    }

                    item {
                        Surface(
                            color = Color(0xFFF3F3F3),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Dilayani Oleh: $servedByName",
                                fontSize = 12.sp,
                                color = Color.Black,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        horizontal = 16.dp,
                                        vertical = 8.dp
                                    )
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))

            // Quick Action Buttons Bar (Filtered dynamically by SharedPreferences)
            val context = LocalContext.current
            val prefs = remember(context) { context.getSharedPreferences("pos_prefs", android.content.Context.MODE_PRIVATE) }

            val activeActionItems = CartMenuItem.entries.filter { item ->
                prefs.getBoolean(item.key, item.defaultEnabled)
            }.map { item ->
                val onClickAction: () -> Unit = when (item) {
                    CartMenuItem.DISC_PESANAN -> onDiscountClick
                    CartMenuItem.ONGKOS_KIRIM -> onShippingClick
                    CartMenuItem.CATATAN_PESANAN -> onOrderNoteClick
                    CartMenuItem.DILAYANI_OLEH -> onServedByClick
                    CartMenuItem.KIRIM_KE_DAPUR -> onSendToKitchenClick
                    CartMenuItem.BATAL_PESANAN -> {
                        {
                            if (cartItems.isNotEmpty() || orderType.isNotBlank() || selectedCustomerName.isNotBlank() || selectedTable.isNotBlank()) {
                                onClearCart()
                            }
                        }
                    }
                    CartMenuItem.CETAK_PERIKSA -> onCheckPrintClick
                    CartMenuItem.TEBUS_POINT -> onTebusPointClick
                    CartMenuItem.SHARE_PESANAN -> { {} }
                    CartMenuItem.REFERRAL_PELANGGAN -> { {} }
                }
                QuickActionData(item, onClickAction)
            }

            if (activeActionItems.isNotEmpty()) {
                Surface(
                    color = OlseraLightBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        // Jumlah slot per baris menyesuaikan lebar panel (phone / tablet)
                        val slotsPerRow = (maxWidth / QUICK_ACTION_MIN_SLOT_WIDTH).toInt()
                            .coerceIn(QUICK_ACTION_MIN_SLOTS, QUICK_ACTION_MAX_SLOTS)
                        val hasMoreRows = activeActionItems.size > slotsPerRow
                        // Baris pertama menyisakan 1 slot untuk tombol "Lainnya"
                        val row1Items = if (hasMoreRows) activeActionItems.take(slotsPerRow - 1) else activeActionItems
                        val extraRows = if (hasMoreRows) activeActionItems.drop(slotsPerRow - 1).chunked(slotsPerRow) else emptyList()

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                if (hasMoreRows) {
                                    QuickActionButton(
                                        icon = if (showMore) Icons.Default.ExpandLess else Icons.Default.GridView,
                                        label = if (showMore) "Tutup" else "Lainnya",
                                        onClick = { showMore = !showMore },
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                row1Items.forEach { action ->
                                    QuickActionButton(
                                        icon = action.menuItem.icon,
                                        iconResId = action.menuItem.iconResId,
                                        label = action.menuItem.title,
                                        isDestructive = action.menuItem.isDestructive,
                                        onClick = action.onClick,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                val usedSlots = (if (hasMoreRows) 1 else 0) + row1Items.size
                                repeat((slotsPerRow - usedSlots).coerceAtLeast(0)) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }

                            if (hasMoreRows && showMore) {
                                extraRows.forEach { rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        rowItems.forEach { action ->
                                            QuickActionButton(
                                                icon = action.menuItem.icon,
                                                iconResId = action.menuItem.iconResId,
                                                label = action.menuItem.title,
                                                isDestructive = action.menuItem.isDestructive,
                                                onClick = action.onClick,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }

                                        repeat((slotsPerRow - rowItems.size).coerceAtLeast(0)) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Big Green Pay Bar at the bottom
            Box(
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    color = OlseraGreenPay,
                    shape = RoundedCornerShape(0.dp),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .height(55.dp)
                        .fillMaxWidth(),
                    onClick = {
                        val isReservation = orderType.uppercase() == "RESERVATION" || orderType.uppercase() == "RESERVASI"
                        if (cartItems.isNotEmpty() || isReservation) onCheckoutClick()
                    }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Rp ${formatRawCurrency(totalAmount)}",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OlseraCartItemRow(
    cartItem: CartItem,
    onIncrease: () -> Unit,
    onDecrease: () -> Unit,
    onClick: () -> Unit
) {
    val (cleanNote, _) = CartItem.parseNoteAndSentQty(cartItem.note)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {

        // =========================================================
        // ITEM
        // =========================================================
        Column(
            modifier = Modifier
                .weight(CART_COL_ITEM_WEIGHT)
                .padding(end = 4.dp)
        ) {
            Text(
                text = cartItem.product.name,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = Color.DarkGray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Start
            )

            if (cartItem.product.isCombo && cartItem.product.comboItems.isNotEmpty()) {
                cartItem.product.comboItems.forEach { comboItem ->
                    val totalChildQty = comboItem.qty * cartItem.quantity
                    Text(
                        text = "$totalChildQty x ${comboItem.name}",
                        fontSize = 11.sp,
                        color = Color(0xFF475569),
                        modifier = Modifier.padding(start = 8.dp, top = 1.dp)
                    )
                }
            }

            if (cleanNote.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Catatan: $cleanNote",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Normal,
                    color = Color(0xFF757575),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // =========================================================
        // QTY
        // =========================================================
        Text(
            text = "${cartItem.quantity}x",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = Color.DarkGray,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.weight(CART_COL_QTY_WEIGHT)
        )

        // =========================================================
        // TOTAL
        // =========================================================
        Text(
            text = formatRawCurrency(cartItem.totalPrice),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = Color.Black,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(CART_COL_TOTAL_WEIGHT)
        )
    }

    // Garis pemisah antar item
    HorizontalDivider(
        color = Color.LightGray.copy(alpha = 0.4f),
        thickness = 1.dp
    )
}

@Composable
private fun OlseraRedeemedRewardRow(
    item: RedeemedReward,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    val reward = item.reward
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(CART_COL_ITEM_WEIGHT)
                .padding(end = 4.dp)
        ) {
            Text(
                text = reward.productName ?: reward.name,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = Color.DarkGray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Redeemed (${formatRawCurrency(reward.pointRequired * item.units)} pts)",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF2E7D32),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (item.note.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Catatan: ${item.note}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Normal,
                    color = Color(0xFF757575),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Text(
            text = "${item.units * reward.freeQuantity}x",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = Color.DarkGray,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.weight(CART_COL_QTY_WEIGHT)
        )

        Row(
            modifier = Modifier.weight(CART_COL_TOTAL_WEIGHT),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = formatRawCurrency(0.0),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black,
                textAlign = TextAlign.End
            )
            IconButton(onClick = onRemove, modifier = Modifier.size(24.dp)) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Hapus tebusan",
                    tint = Color(0xFFD32F2F),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }

    HorizontalDivider(
        color = Color.LightGray.copy(alpha = 0.4f),
        thickness = 1.dp
    )
}

@Composable
private fun QuickActionButton(
    icon: ImageVector? = null,
    iconResId: Int? = null,
    label: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clickable { onClick() }
            .padding(horizontal = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(if (isDestructive) Color(0xFFE53935) else AppPrimaryColor),
            contentAlignment = Alignment.Center
        ) {
            if (iconResId != null) {
                Icon(
                    painter = painterResource(id = iconResId),
                    contentDescription = label,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            // Kata pertama di baris atas, sisanya di baris bawah (mis. "Disc.\nPesanan")
            text = label.trim().replaceFirst(" ", "\n"),
            fontSize = 9.sp,
            fontWeight = FontWeight.Medium,
            color = if (isDestructive) Color(0xFFD32F2F) else OlseraHeaderBlue,
            textAlign = TextAlign.Center,
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 11.sp
        )
    }
}

private fun formatRawCurrency(amount: Double): String {
    val formatter = NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID"))
    formatter.maximumFractionDigits = 0
    return formatter.format(amount)
}
