package id.my.matahati.pos.ui.screen.home.components

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalContext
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.my.matahati.pos.model.KitchenOrder
import id.my.matahati.pos.model.KitchenOrderItem
import id.my.matahati.pos.model.parseServerDateTimeMillis
import id.my.matahati.pos.ui.theme.AppPrimaryColor
import kotlinx.coroutines.delay
import java.util.Locale

/** Batas warna timer: hijau < 10 menit, oranye 10–20 menit, merah >= 20 menit. */
private const val TIMER_WARNING_MS = 10 * 60 * 1000L
private const val TIMER_LATE_MS = 20 * 60 * 1000L

/** SharedPreferences untuk mengingat filter kategori per device. */
private const val PREFS_NAME = "pos_prefs"
private const val PREF_FILTER_CATEGORIES = "kitchen_filter_categories"
private const val PREF_FILTER_KEY_LEGACY = "kitchen_filter_category_key"
private const val PREF_FILTER_LABEL_LEGACY = "kitchen_filter_category_label"

/** Lebar minimum satu kolom kartu; phone = 1 kolom, tablet = 2–4 kolom. */
private val ORDER_CARD_MIN_WIDTH = 300.dp

private val ScreenBackground = Color(0xFFF4F5F7)
private val CardBorder = Color(0xFFE0E0E0)
private val ServedGreen = Color(0xFF2E7D32)

@Composable
fun PesananRealtimeScreen(
    activeOrders: List<KitchenOrder>,
    completedOrders: List<KitchenOrder>,
    isLoading: Boolean,
    isFeatureUnavailable: Boolean,
    serverClockOffsetMs: Long,
    isItemPending: (orderId: Long, itemId: Long) -> Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onToggleItem: (KitchenOrder, KitchenOrderItem) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Pesanan Sekarang, 1 = Riwayat

    // Satu ticker untuk semua timer; hanya teks timer yang membaca nilainya, jadi kartu lain tidak digambar ulang.
    val nowMillis = remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis.longValue = System.currentTimeMillis()
            delay(1_000)
        }
    }
    val clockOffset by rememberUpdatedState(serverClockOffsetMs)
    val serverNow: () -> Long = remember { { nowMillis.longValue + clockOffset } }

    // Filter kategori item; disimpan per device (mis. tablet bar selalu "Minuman").
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    // Kategori terpilih: key -> label. Kosong = semua kategori.
    var selectedCategories by remember { mutableStateOf(loadCategoryFilter(prefs)) }
    val updateCategories: (Map<String, String>) -> Unit = { selection ->
        selectedCategories = selection
        saveCategoryFilter(prefs, selection)
    }

    val categoryOptions by remember(activeOrders, completedOrders) {
        derivedStateOf { categoryOptionsOf(activeOrders + completedOrders) }
    }
    val visibleActive by remember(activeOrders, selectedCategories) {
        derivedStateOf { activeOrders.mapNotNull { it.viewFor(selectedCategories.keys) } }
    }
    val visibleCompleted by remember(completedOrders, selectedCategories) {
        derivedStateOf { completedOrders.mapNotNull { it.viewFor(selectedCategories.keys) } }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ScreenBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top bar
        Surface(color = AppPrimaryColor, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali",
                        tint = Color.White
                    )
                }
                Text(
                    text = "Pesanan Real-Time",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                CategoryFilterButton(
                    options = categoryOptions,
                    selected = selectedCategories,
                    onSelectionChange = updateCategories
                )
                IconButton(onClick = onRefresh, enabled = !isLoading) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh Pesanan",
                            tint = Color.White
                        )
                    }
                }
            }
        }

        // Tab selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .background(Color.White, RoundedCornerShape(8.dp))
                .padding(4.dp)
        ) {
            OrderTab(
                label = "Pesanan Sekarang (${visibleActive.size})",
                isSelected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                modifier = Modifier.weight(1f)
            )
            OrderTab(
                label = "Riwayat (${visibleCompleted.size})",
                isSelected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                modifier = Modifier.weight(1f)
            )
        }

        val isHistory = selectedTab == 1
        val currentOrders = if (isHistory) visibleCompleted else visibleActive
        val isFiltered = selectedCategories.isNotEmpty()
        val selectedLabels = selectedCategories.values.joinToString(", ")

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when {
                isFeatureUnavailable && currentOrders.isEmpty() -> EmptyMessage(
                    "Fitur Pesanan Real-Time belum aktif di server.\nHubungi admin untuk mengaktifkannya."
                )
                currentOrders.isEmpty() -> EmptyMessage(
                    when {
                        isFiltered && isHistory -> "Belum ada pesanan $selectedLabels yang selesai hari ini."
                        isFiltered -> "Tidak ada pesanan aktif untuk kategori $selectedLabels."
                        isHistory -> "Belum ada pesanan yang selesai hari ini."
                        else -> "Belum ada pesanan aktif sekarang."
                    }
                )
                else -> LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Adaptive(ORDER_CARD_MIN_WIDTH),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
                    verticalItemSpacing = 12.dp,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(currentOrders, key = { "${it.order.transactionCategory}-${it.order.id}" }) { view ->
                        KitchenOrderCard(
                            order = view.order,
                            visibleItems = view.items,
                            isFiltered = isFiltered,
                            isHistory = isHistory,
                            serverNow = serverNow,
                            isItemPending = { itemId -> isItemPending(view.order.id, itemId) },
                            // Selalu kirim pesanan utuh (bukan yang terfilter) agar item kategori lain tidak hilang dari state.
                            onToggleItem = { item -> onToggleItem(view.order, item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderTab(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(
                if (isSelected) AppPrimaryColor else Color.Transparent,
                RoundedCornerShape(6.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = if (isSelected) Color.White else Color.DarkGray,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EmptyMessage(text: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, color = Color.Gray, fontSize = 14.sp, lineHeight = 20.sp)
    }
}

/** Pesanan beserta item yang lolos filter kategori. */
private data class OrderView(val order: KitchenOrder, val items: List<KitchenOrderItem>)

private data class CategoryOption(val key: String, val label: String)

/** Null bila pesanan tidak punya item pada kategori terpilih. [categoryKeys] kosong = semua kategori. */
private fun KitchenOrder.viewFor(categoryKeys: Set<String>): OrderView? {
    if (categoryKeys.isEmpty()) return OrderView(this, items)
    val matchingItems = items.filter { it.categoryKey in categoryKeys }
    return if (matchingItems.isEmpty()) null else OrderView(this, matchingItems)
}

/** Pemisah key & label saat filter disimpan ke SharedPreferences. */
private const val FILTER_ENTRY_SEPARATOR = '\t'

private fun loadCategoryFilter(prefs: SharedPreferences): Map<String, String> {
    val saved = prefs.getStringSet(PREF_FILTER_CATEGORIES, null)
    if (saved != null) {
        return saved
            .mapNotNull { entry ->
                val parts = entry.split(FILTER_ENTRY_SEPARATOR, limit = 2)
                if (parts.size == 2 && parts[0].isNotEmpty()) parts[0] to parts[1] else null
            }
            .sortedBy { it.second.lowercase() }
            .toMap()
    }
    // Pindahkan filter lama (satu kategori) ke format baru.
    val legacyKey = prefs.getString(PREF_FILTER_KEY_LEGACY, null) ?: return emptyMap()
    return mapOf(legacyKey to (prefs.getString(PREF_FILTER_LABEL_LEGACY, null) ?: legacyKey))
}

private fun saveCategoryFilter(prefs: SharedPreferences, selection: Map<String, String>) {
    prefs.edit()
        .putStringSet(PREF_FILTER_CATEGORIES, selection.map { (key, label) -> "$key$FILTER_ENTRY_SEPARATOR$label" }.toSet())
        .remove(PREF_FILTER_KEY_LEGACY)
        .remove(PREF_FILTER_LABEL_LEGACY)
        .apply()
}

/** Kategori yang muncul di pesanan, urut abjad; "Lainnya" (tanpa kategori) di paling akhir. */
private fun categoryOptionsOf(orders: List<KitchenOrder>): List<CategoryOption> =
    orders.asSequence()
        .flatMap { it.items.asSequence() }
        .distinctBy { it.categoryKey }
        .map { CategoryOption(it.categoryKey, it.categoryLabel) }
        .sortedWith(
            compareBy<CategoryOption> { it.key == KitchenOrderItem.UNCATEGORIZED_KEY }
                .thenBy { it.label.lowercase() }
        )
        .toList()

/**
 * Tombol filter kategori di top bar. Dropdown berisi checkbox, jadi bisa memilih lebih dari satu kategori;
 * menu tetap terbuka saat kategori dicentang.
 */
@Composable
private fun CategoryFilterButton(
    options: List<CategoryOption>,
    selected: Map<String, String>,
    onSelectionChange: (Map<String, String>) -> Unit
) {
    var isExpanded by remember { mutableStateOf(false) }
    // Kategori terpilih yang sedang tidak ada di pesanan hari ini tetap ditampilkan agar filter tidak hilang.
    val missingSelected = selected
        .filterKeys { key -> options.none { it.key == key } }
        .map { (key, label) -> CategoryOption(key, label) }
    val menuOptions = (options + missingSelected).sortedWith(
        compareBy<CategoryOption> { it.key == KitchenOrderItem.UNCATEGORIZED_KEY }.thenBy { it.label.lowercase() }
    )
    val isFiltered = selected.isNotEmpty()
    val buttonLabel = when {
        selected.isEmpty() -> "Semua Kategori"
        selected.size <= 2 -> selected.values.joinToString(", ")
        else -> "${selected.size} Kategori"
    }
    val toggle: (CategoryOption) -> Unit = { option ->
        val updated = if (option.key in selected) selected - option.key else selected + (option.key to option.label)
        onSelectionChange(updated.entries.sortedBy { it.value.lowercase() }.associate { it.key to it.value })
    }

    Box {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = if (isFiltered) Color.White else Color.White.copy(alpha = 0.15f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.6f)),
            onClick = { isExpanded = true }
        ) {
            Row(
                modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val contentColor = if (isFiltered) AppPrimaryColor else Color.White
                Icon(
                    imageVector = Icons.Default.FilterList,
                    contentDescription = "Filter kategori",
                    tint = contentColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = buttonLabel,
                    color = contentColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 160.dp)
                )
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    tint = contentColor
                )
            }
        }

        DropdownMenu(
            expanded = isExpanded,
            onDismissRequest = { isExpanded = false },
            modifier = Modifier.background(Color.White)
        ) {
            // "Semua Kategori" menghapus semua pilihan lalu menutup menu.
            CategoryMenuItem(
                label = "Semua Kategori",
                isChecked = selected.isEmpty(),
                onClick = {
                    onSelectionChange(emptyMap())
                    isExpanded = false
                }
            )
            if (menuOptions.isNotEmpty()) {
                HorizontalDivider(color = CardBorder)
            }
            menuOptions.forEach { option ->
                CategoryMenuItem(
                    label = option.label,
                    isChecked = option.key in selected,
                    onClick = { toggle(option) }
                )
            }
        }
    }
}

@Composable
private fun CategoryMenuItem(label: String, isChecked: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        leadingIcon = {
            Checkbox(
                checked = isChecked,
                onCheckedChange = { onClick() },
                colors = CheckboxDefaults.colors(checkedColor = AppPrimaryColor)
            )
        },
        text = {
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = if (isChecked) FontWeight.Bold else FontWeight.Normal,
                color = if (isChecked) AppPrimaryColor else Color.DarkGray
            )
        },
        onClick = onClick
    )
}

@Composable
private fun KitchenOrderCard(
    order: KitchenOrder,
    visibleItems: List<KitchenOrderItem>,
    isFiltered: Boolean,
    isHistory: Boolean,
    serverNow: () -> Long,
    isItemPending: (itemId: Long) -> Boolean,
    onToggleItem: (KitchenOrderItem) -> Unit
) {
    val startMillis = remember(order.startedAt) { parseServerDateTimeMillis(order.startedAt) }
    val completedMillis = remember(order.completedAt) { parseServerDateTimeMillis(order.completedAt) }
    val canToggle = !isHistory || order.canReopen

    Card(
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, CardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        // ===== HEADER: waktu, nomor transaksi, jumlah item =====
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFFFAFAFA))
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isHistory) {
                    val duration = if (startMillis != null && completedMillis != null) completedMillis - startMillis else null
                    TimerChip(
                        text = duration?.let { formatElapsed(it) } ?: "--:--:--",
                        contentColor = Color.DarkGray,
                        containerColor = Color(0xFFEEEEEE)
                    )
                } else {
                    ElapsedTimerChip(startMillis = startMillis, serverNow = serverNow)
                }
                Spacer(modifier = Modifier.weight(1f))
                // Saat difilter, jumlah item mengikuti kategori terpilih ("2 item dari 6").
                val shownQty = visibleItems.sumOf { it.quantity }
                val shownServedQty = visibleItems.filter { it.isServed }.sumOf { it.quantity }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (isFiltered && shownQty != order.itemCount) "$shownQty item dari ${order.itemCount}" else "$shownQty item",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                    if (!isHistory && shownServedQty > 0) {
                        Text(
                            text = "$shownServedQty tersaji",
                            fontSize = 11.sp,
                            color = ServedGreen
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "No. ${order.transactionNo}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                val dateTimeText = remember(startMillis) { startMillis?.let { formatOrderDateTime(it) } }
                if (dateTimeText != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = dateTimeText,
                        fontSize = 11.sp,
                        color = Color.Gray,
                        maxLines = 1
                    )
                }
            }
            val metaInfo = listOfNotNull(
                orderTypeLabel(order.orderType),
                order.tableName?.takeIf { it.isNotBlank() }?.let { "Meja $it" },
                order.customerName?.takeIf { it.isNotBlank() && !it.equals("Umum", ignoreCase = true) }
            ).joinToString(" · ")
            if (metaInfo.isNotBlank()) {
                Text(
                    text = metaInfo,
                    fontSize = 12.sp,
                    color = Color.Gray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        HorizontalDivider(color = CardBorder)

        // ===== BODY: item + checker =====
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            visibleItems.forEach { item ->
                KitchenItemRow(
                    item = item,
                    enabled = canToggle && !isItemPending(item.id),
                    onToggle = { onToggleItem(item) }
                )
            }
        }

        // ===== FOOTER: catatan pesanan =====
        val orderNote = order.orderNote?.trim().orEmpty()
        if (orderNote.isNotEmpty()) {
            HorizontalDivider(color = CardBorder)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFFFF8E1))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Default.ChatBubbleOutline,
                    contentDescription = "Catatan Pesanan",
                    tint = Color(0xFF8D6E00),
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = orderNote,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF5D4600)
                )
            }
        }
    }
}

@Composable
private fun KitchenItemRow(
    item: KitchenOrderItem,
    enabled: Boolean,
    onToggle: () -> Unit
) {
    val textColor = if (item.isServed) Color.Gray else Color.Black
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onToggle)
            .padding(start = 4.dp, end = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Checkbox(
            checked = item.isServed,
            onCheckedChange = { onToggle() },
            enabled = enabled,
            colors = CheckboxDefaults.colors(
                checkedColor = ServedGreen,
                disabledCheckedColor = ServedGreen.copy(alpha = 0.5f)
            )
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(top = 13.dp, bottom = 8.dp)
        ) {
            Text(
                text = "${item.quantity}x ${item.name}",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = textColor,
                textDecoration = if (item.isServed) TextDecoration.LineThrough else null
            )
            if (!item.isServed && item.sentQuantity > 1 && item.servedQuantity > 0) {
                Text(
                    text = "Tersaji ${item.servedQuantity} dari ${item.sentQuantity}",
                    fontSize = 12.sp,
                    color = ServedGreen
                )
            }
            item.note?.takeIf { it.isNotBlank() }?.let { note ->
                Text(
                    text = note,
                    fontSize = 12.sp,
                    color = Color(0xFF757575),
                    textDecoration = if (item.isServed) TextDecoration.LineThrough else null
                )
            }
        }
    }
}

/** Timer berjalan sejak pesanan dibayar. Hanya composable ini yang digambar ulang tiap detik. */
@Composable
private fun ElapsedTimerChip(startMillis: Long?, serverNow: () -> Long) {
    if (startMillis == null) {
        TimerChip(text = "--:--:--", contentColor = Color.DarkGray, containerColor = Color(0xFFEEEEEE))
        return
    }
    val elapsed = (serverNow() - startMillis).coerceAtLeast(0L)
    val (contentColor, containerColor) = when {
        elapsed >= TIMER_LATE_MS -> Color(0xFFC62828) to Color(0xFFFFEBEE)
        elapsed >= TIMER_WARNING_MS -> Color(0xFFE65100) to Color(0xFFFFF3E0)
        else -> ServedGreen to Color(0xFFE8F5E9)
    }
    TimerChip(text = formatElapsed(elapsed), contentColor = contentColor, containerColor = containerColor)
}

@Composable
private fun TimerChip(text: String, contentColor: Color, containerColor: Color) {
    Surface(shape = RoundedCornerShape(6.dp), color = containerColor) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Timer,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = text,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
        }
    }
}

/** Jam & tanggal pesanan, mis. "08:49 17/12/2026" (zona waktu sama dengan saat di-parse). */
private fun formatOrderDateTime(millis: Long): String =
    java.text.SimpleDateFormat("HH:mm dd/MM/yyyy", Locale.US).format(java.util.Date(millis))

/** Format durasi jam:menit:detik, misalnya 00:07:23. */
private fun formatElapsed(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000).coerceAtLeast(0L)
    return String.format(
        Locale.US,
        "%02d:%02d:%02d",
        totalSeconds / 3600,
        (totalSeconds % 3600) / 60,
        totalSeconds % 60
    )
}

private fun orderTypeLabel(orderType: String?): String? {
    val normalized = orderType?.trim()?.uppercase().orEmpty()
    return when {
        normalized.isBlank() -> null
        normalized.contains("TAKE") -> "Take Away"
        normalized == "DINE_IN" -> "Dine In"
        normalized == "GOFOOD" -> "GoFood"
        normalized == "GRABFOOD" -> "GrabFood"
        normalized == "SHOPEEFOOD" -> "ShopeeFood"
        normalized == "TRAVELOKAEATS" -> "TravelokaEats"
        normalized == "RESERVATION" -> "Reservasi"
        else -> normalized.replace("_", " ")
    }
}
