package id.my.matahati.pos.ui.screen.report

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import id.my.matahati.pos.model.DailyRecapData
import id.my.matahati.pos.ui.screen.home.components.OlseraDateFilterDialog
import id.my.matahati.pos.ui.theme.AppPrimaryColor
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val OlseraBlueHeader = AppPrimaryColor
private val OlseraGreenButton = Color(0xFF4CAF50)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyRecapScreen(
    nidOutlet: String? = null,
    savedOutletName: String? = null,
    onBack: () -> Unit,
    recapViewModel: DailyRecapViewModel = viewModel(),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isTabletScreen = configuration.screenWidthDp >= 600
    var showDateFilterDialog by remember { mutableStateOf(false) }

    val apiSdf = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val displayHeaderSdf = remember { SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("id-ID")) }

    val displayDaySdf = remember { SimpleDateFormat("EEE, dd MMM yyyy", Locale.forLanguageTag("id-ID")) }
    var selectedDayItems by remember {
        mutableStateOf(listOf(DayItem(displayLabel = displayDaySdf.format(Date()), apiDate = apiSdf.format(Date()))))
    }
    var selectedApiDate by remember { mutableStateOf(apiSdf.format(Date())) }
    val selectedHeaderDateText = remember(selectedApiDate) {
        runCatching { displayHeaderSdf.format(apiSdf.parse(selectedApiDate)!!) }.getOrDefault(selectedApiDate)
    }

    LaunchedEffect(selectedApiDate, nidOutlet) {
        recapViewModel.fetchRecap(apiDate = selectedApiDate, nidOutlet = nidOutlet)
    }

    val recap = recapViewModel.recap
    val recapText = recap?.text.orEmpty()

    Scaffold(
        topBar = {
            Surface(
                color = OlseraBlueHeader,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .height(56.dp)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali",
                            tint = Color.White
                        )
                    }

                    Text(
                        text = "Rekap Penjualan",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )

                    if (isTabletScreen) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color.Black.copy(alpha = 0.20f),
                            modifier = Modifier.clickable { showDateFilterDialog = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = selectedHeaderDateText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Default.CalendarToday,
                                    contentDescription = "Filter Tanggal",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.width(48.dp))
                    }
                }
            }
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color.White)
        ) {
            val isTablet = maxWidth >= 600.dp

            val bodyContent: @Composable (Boolean) -> Unit = { wide ->
                RecapBody(
                    isLoading = recapViewModel.isLoading,
                    errorMessage = recapViewModel.errorMessage,
                    recap = recap,
                    outletFallbackName = savedOutletName,
                    isTablet = wide,
                    onRetry = { recapViewModel.fetchRecap(apiDate = selectedApiDate, nidOutlet = nidOutlet) }
                )
            }
            val actionButtons: @Composable () -> Unit = {
                RecapActionButtons(
                    enabled = recapText.isNotBlank() && !recapViewModel.isLoading,
                    onCopy = { copyRecapText(context, recapText) },
                    onShare = { shareRecapText(context, recapText) }
                )
            }

            if (!isTablet) {
                // Phone: satu kolom (tidak berubah)
                Column(modifier = Modifier.fillMaxSize()) {
                    Surface(color = OlseraBlueHeader, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showDateFilterDialog = true }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.CalendarToday,
                                    contentDescription = "Pilih Tanggal",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = selectedHeaderDateText,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                            Text(
                                text = "Ganti",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }

                    Box(modifier = Modifier.fillMaxWidth().weight(1f)) { bodyContent(false) }
                    actionButtons()
                }
            } else {
                // Tablet: 2 panel (kiri daftar tanggal, kanan detail rekap)
                Row(modifier = Modifier.fillMaxSize().background(Color.White)) {
                    Column(
                        modifier = Modifier
                            .weight(0.5f)
                            .fillMaxHeight()
                            .background(Color.White)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(OlseraGreenButton)
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = "Tanggal",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }

                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(selectedDayItems) { dayItem ->
                                val isSelected = dayItem.apiDate == selectedApiDate
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (isSelected) Color(0xFFE3F2FD) else Color.White)
                                        .clickable { selectedApiDate = dayItem.apiDate }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp)
                                    ) {
                                        Text(
                                            text = dayItem.displayLabel,
                                            fontSize = 15.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) OlseraBlueHeader else Color(0xFF424242)
                                        )
                                    }
                                    HorizontalDivider(
                                        color = Color.LightGray.copy(alpha = 0.4f),
                                        thickness = 0.8.dp
                                    )
                                }
                            }
                        }
                    }

                    VerticalDivider(color = Color.LightGray.copy(alpha = 0.5f), thickness = 1.dp)

                    Column(
                        modifier = Modifier
                            .weight(0.5f)
                            .fillMaxHeight()
                            .background(Color.White)
                    ) {
                        Surface(color = OlseraBlueHeader, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = selectedDayItems.firstOrNull { it.apiDate == selectedApiDate }?.displayLabel
                                    ?: "Detail Laporan",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                            )
                        }

                        Box(modifier = Modifier.fillMaxWidth().weight(1f)) { bodyContent(false) }
                        actionButtons()
                    }
                }
            }
        }
    }

    if (showDateFilterDialog) {
        OlseraDateFilterDialog(
            onDismiss = { showDateFilterDialog = false },
            onDateSelected = { result ->
                // Tablet: daftar hari dari rentang pilihan. Phone: memakai hari pertama.
                val days = generateRecapDays(result.startDate, result.endDate)
                selectedDayItems = days
                selectedApiDate = days.first().apiDate
            }
        )
    }
}

private fun copyRecapText(context: Context, text: String) {
    if (text.isBlank()) return
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("Rekap Penjualan", text))
    Toast.makeText(context, "Rekap penjualan disalin", Toast.LENGTH_SHORT).show()
}

private fun shareRecapText(context: Context, text: String) {
    if (text.isBlank()) return
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    val chooser = Intent.createChooser(sendIntent, "Bagikan Rekap Penjualan")
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(chooser)
}

@Composable
private fun RecapStateView(
    title: String,
    message: String,
    isError: Boolean,
    onRetry: (() -> Unit)? = null
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = RoundedCornerShape(32.dp),
                color = Color(0xFFF5F5F5),
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Receipt,
                        contentDescription = null,
                        tint = Color(0xFFBDBDBD),
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = title,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = if (isError) Color.Red else Color(0xFF424242),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = message,
                fontSize = 14.sp,
                color = Color(0xFF757575),
                textAlign = TextAlign.Center
            )

            if (isError && onRetry != null) {
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedButton(onClick = onRetry) {
                    Text("COBA LAGI", fontWeight = FontWeight.Bold, color = OlseraBlueHeader)
                }
            }
        }
    }
}

@Composable
private fun RecapContent(
    recap: DailyRecapData,
    outletName: String,
    isTablet: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Header: outlet + tanggal
        Surface(color = Color(0xFFE3F2FD), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    text = outletName,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = OlseraBlueHeader
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = listOf(recap.dateLabel, recap.timeLabel.takeIf { it.isNotBlank() }?.let { "Jam $it" })
                        .filterNotNull()
                        .filter { it.isNotBlank() }
                        .joinToString(" • "),
                    fontSize = 13.sp,
                    color = Color(0xFF616161)
                )
            }
        }

        if (isTablet) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TotalPenjualanSection(recap)
                    DetailItemSection(recap)
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CustomerCategorySection(recap)
                    TotalTransaksiSection(recap)
                    TotalOmsetSection(recap)
                }
            }
        } else {
            TotalPenjualanSection(recap)
            DetailItemSection(recap)
            CustomerCategorySection(recap)
            TotalTransaksiSection(recap)
            TotalOmsetSection(recap)
        }
    }
}

@Composable
private fun RecapSectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color.White,
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.LightGray.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Surface(color = OlseraBlueHeader, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                content = content
            )
        }
    }
}

@Composable
private fun RecapRow(
    label: String,
    value: String,
    isBold: Boolean = false,
    labelColor: Color = Color(0xFF212121),
    valueColor: Color = Color(0xFF212121),
    fontSize: Int = 14
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = fontSize.sp,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
            color = labelColor,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            fontSize = fontSize.sp,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.SemiBold,
            color = valueColor
        )
    }
}

@Composable
private fun TotalPenjualanSection(recap: DailyRecapData) {
    RecapSectionCard("Total Penjualan") {
        recap.categories.forEach { category ->
            RecapRow(label = category.name, value = "${category.qty}")
        }
        HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))
        RecapRow(
            label = "Total Item Terjual",
            value = "${recap.totalItemsSold}",
            isBold = true,
            valueColor = OlseraBlueHeader
        )
    }
}

@Composable
private fun DetailItemSection(recap: DailyRecapData) {
    RecapSectionCard("Detail Item") {
        recap.categories.forEachIndexed { index, category ->
            if (index > 0) HorizontalDivider(color = Color.LightGray.copy(alpha = 0.4f))
            Text(
                text = category.name,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = OlseraBlueHeader,
                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
            )
            category.items.forEach { item ->
                RecapRow(label = item.name, value = "${item.qty}", fontSize = 13)
            }
        }
    }
}

@Composable
private fun CustomerCategorySection(recap: DailyRecapData) {
    RecapSectionCard("Kategori Customer") {
        if (recap.customerCategories.isEmpty()) {
            Text(
                text = "Tidak ada data customer",
                fontSize = 13.sp,
                color = Color.Gray,
                modifier = Modifier.padding(vertical = 6.dp)
            )
        } else {
            recap.customerCategories.forEach { category ->
                RecapRow(label = category.name, value = "${category.customers} User")
            }
        }
    }
}

@Composable
private fun TotalTransaksiSection(recap: DailyRecapData) {
    RecapSectionCard("Total Transaksi") {
        RecapRow(
            label = "Jumlah Transaksi",
            value = "${recap.totalTransactions} Transaksi",
            isBold = true
        )
    }
}

@Composable
private fun TotalOmsetSection(recap: DailyRecapData) {
    RecapSectionCard("Total Omset") {
        val omset = recap.omset
        // Hanya metode pembayaran yang punya nilai yang ditampilkan (sesuai data backend).
        listOf(
            "QR" to (omset?.qr ?: 0.0),
            "EDC" to (omset?.edc ?: 0.0),
            "CASH" to (omset?.cash ?: 0.0),
            "Lainnya" to (omset?.other ?: 0.0)
        ).filter { it.second > 0.0 }.forEach { (label, amount) ->
            RecapRow(label = label, value = ReportViewModel.formatRupiah(amount))
        }
        Spacer(modifier = Modifier.height(4.dp))
        Surface(color = Color(0xFFE3F2FD), shape = RoundedCornerShape(6.dp), modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Grand Total",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = OlseraBlueHeader
                )
                Text(
                    text = ReportViewModel.formatRupiah(recap.grandTotal),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = OlseraBlueHeader
                )
            }
        }
        if (recap.totalShipping > 0.0) {
            RecapRow(label = "Termasuk Ongkos Kirim", value = ReportViewModel.formatRupiah(recap.totalShipping))
        }
        Spacer(modifier = Modifier.height(4.dp))
    }
}

@Composable
private fun RecapBody(
    isLoading: Boolean,
    errorMessage: String?,
    recap: DailyRecapData?,
    outletFallbackName: String?,
    isTablet: Boolean,
    onRetry: () -> Unit
) {
    when {
        isLoading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = OlseraBlueHeader)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(text = "Memuat rekap penjualan...", fontSize = 14.sp, color = Color.Gray)
                }
            }
        }

        errorMessage != null -> {
            RecapStateView(
                title = "Gagal Memuat Laporan",
                message = errorMessage,
                isError = true,
                onRetry = onRetry
            )
        }

        recap == null -> {
            RecapStateView(
                title = "Belum ada data",
                message = "Pilih tanggal untuk melihat rekap penjualan",
                isError = false
            )
        }

        recap.categories.isEmpty() -> {
            RecapStateView(
                title = "Belum ada penjualan",
                message = "Tidak ada penjualan untuk tanggal yang dipilih",
                isError = false
            )
        }

        else -> {
            RecapContent(
                recap = recap,
                outletName = recap.outlet?.name?.ifBlank { null } ?: outletFallbackName ?: "-",
                isTablet = isTablet
            )
        }
    }
}

// Tombol Salin & Bagikan (selalu terlihat)
@Composable
private fun RecapActionButtons(
    enabled: Boolean,
    onCopy: () -> Unit,
    onShare: () -> Unit
) {
    Surface(shadowElevation = 8.dp, color = Color.White, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onCopy,
                enabled = enabled,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("SALIN", fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = onShare,
                enabled = enabled,
                colors = ButtonDefaults.buttonColors(containerColor = OlseraGreenButton),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("BAGIKAN", fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

private fun generateRecapDays(startDateStr: String, endDateStr: String): List<DayItem> {
    val apiFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val displayFormat = SimpleDateFormat("EEE, dd MMM yyyy", Locale.forLanguageTag("id-ID"))
    val days = mutableListOf<DayItem>()
    val start = runCatching { apiFormat.parse(startDateStr) }.getOrNull()
    val end = runCatching { apiFormat.parse(endDateStr) }.getOrNull()
    if (start != null && end != null) {
        val cal = Calendar.getInstance().apply { time = start }
        while (!cal.time.after(end)) {
            days.add(DayItem(displayLabel = displayFormat.format(cal.time), apiDate = apiFormat.format(cal.time)))
            cal.add(Calendar.DATE, 1)
        }
    }
    if (days.isEmpty()) {
        val today = Date()
        days.add(DayItem(displayLabel = displayFormat.format(today), apiDate = apiFormat.format(today)))
    }
    return days
}
