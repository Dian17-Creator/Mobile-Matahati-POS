package id.my.matahati.pos.ui.screen.shift

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import id.my.matahati.pos.model.ShiftResponse
import id.my.matahati.pos.ui.screen.home.components.LoadFailedContent
import id.my.matahati.pos.model.getCashCancellationAmount
import id.my.matahati.pos.model.getExpectedCashAmount
import id.my.matahati.pos.model.getTotalCancellationAmount
import id.my.matahati.pos.model.getShippingAmount
import id.my.matahati.pos.ui.screen.home.components.OlseraDateFilterDialog
import id.my.matahati.pos.ui.screen.shift.components.ShiftCloseSalesReceiptDialog
import id.my.matahati.pos.ui.theme.AppPrimaryColor
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

private val OlseraBlueHeader = AppPrimaryColor
private val OlseraGreenButton = Color(0xFF4CAF50)

data class ShiftDayItem(
    val displayLabel: String,
    val apiDate: String
)

@Composable
fun ShiftScreen(
    shiftViewModel: ShiftViewModel,
    nidOutlet: String?,
    userName: String? = null,
    activeServedBy: id.my.matahati.pos.model.PosUser? = null,
    savedOutletName: String? = null,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var showCashMovementDialog by remember { mutableStateOf(false) }
    var showCloseShiftDialog by remember { mutableStateOf(false) }
    var showDateFilterDialog by remember { mutableStateOf(false) }
    var showCloseSalesReceiptDialog by remember { mutableStateOf(false) }

    var pendingPrintAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions.entries.all { it.value }
        if (granted) {
            pendingPrintAction?.invoke()
        } else {
            shiftViewModel.printMessage = "Izin Bluetooth diperlukan untuk mencetak laporan shift."
        }
        pendingPrintAction = null
    }

    val runWithBluetoothPermission: (() -> Unit) -> Unit = { onPermissionGranted ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val permissions = arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            )
            val allGranted = permissions.all {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
            if (allGranted) {
                onPermissionGranted()
            } else {
                pendingPrintAction = onPermissionGranted
                permissionLauncher.launch(permissions)
            }
        } else {
            onPermissionGranted()
        }
    }

    val today = remember { Calendar.getInstance().time }
    val apiSdf = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val displayDaySdf = remember { SimpleDateFormat("dd MMM yyyy", Locale("id", "ID")) }

    var selectedDayItems by remember {
        mutableStateOf(
            listOf(ShiftDayItem(displayLabel = displayDaySdf.format(today), apiDate = apiSdf.format(today)))
        )
    }

    var activeSelectedDayDisplay by remember { mutableStateOf(displayDaySdf.format(today)) }
    var activeSelectedDayApi by remember { mutableStateOf(apiSdf.format(today)) }
    var selectedShiftForDetail by remember { mutableStateOf<ShiftResponse?>(null) }

    val activeUserId = activeServedBy?.nidUser ?: activeServedBy?.id

    val currentShift = shiftViewModel.currentShift
    val shiftHistory = shiftViewModel.shiftHistory
    val selectedDetail = shiftViewModel.selectedShiftDetail

    LaunchedEffect(nidOutlet, activeUserId) {
        shiftViewModel.checkCurrentShift(nidOutlet, context = context, userId = activeUserId)
    }

    LaunchedEffect(selectedTabIndex, activeSelectedDayApi, nidOutlet) {
        if (selectedTabIndex == 1) {
            shiftViewModel.fetchShiftHistory(nidOutlet, date = activeSelectedDayApi, context = context, userId = null)
        }
    }

    LaunchedEffect(shiftHistory.toList()) {
        if (selectedTabIndex == 1) {
            selectedShiftForDetail = shiftHistory.firstOrNull()
        }
    }

    // Muat ulang tab yang sedang dibuka.
    val reload: () -> Unit = {
        if (selectedTabIndex == 1) {
            shiftViewModel.fetchShiftHistory(nidOutlet, date = activeSelectedDayApi, context = context)
        } else {
            shiftViewModel.checkCurrentShift(nidOutlet, context = context, userId = activeUserId)
        }
    }
    val isReloading = if (selectedTabIndex == 1) shiftViewModel.isHistoryLoading else shiftViewModel.isCurrentShiftLoading

    Scaffold(
        topBar = {
            Column(modifier = Modifier.fillMaxWidth().background(OlseraBlueHeader)) {
                // Top App Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .height(56.dp)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onMenuClick) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = "Menu Drawer",
                            tint = Color.White
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Text(
                        text = "Manajemen Shift",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )

                    Spacer(modifier = Modifier.weight(1f))

                    IconButton(onClick = reload, enabled = !isReloading) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Muat Ulang",
                            tint = if (isReloading) Color.White.copy(alpha = 0.4f) else Color.White
                        )
                    }
                }

                // Tabs: "Saat Ini" & "Riwayat"
                TabRow(
                    selectedTabIndex = selectedTabIndex,
                    containerColor = OlseraBlueHeader,
                    contentColor = Color.White,
                    indicator = { tabPositions ->
                        if (selectedTabIndex < tabPositions.size) {
                            TabRowDefaults.SecondaryIndicator(
                                Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                                height = 3.dp,
                                color = Color.White
                            )
                        }
                    }
                ) {
                    Tab(
                        selected = selectedTabIndex == 0,
                        onClick = { selectedTabIndex = 0 },
                        text = {
                            Text(
                                "Saat Ini",
                                fontWeight = if (selectedTabIndex == 0) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 15.sp
                            )
                        }
                    )
                    Tab(
                        selected = selectedTabIndex == 1,
                        onClick = {
                            selectedTabIndex = 1
                            shiftViewModel.fetchShiftHistory(nidOutlet, date = activeSelectedDayApi, context = context)
                        },
                        text = {
                            Text(
                                "Riwayat",
                                fontWeight = if (selectedTabIndex == 1) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 15.sp
                            )
                        }
                    )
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

            when (selectedTabIndex) {
                0 -> {
                    // TAB 0: SAAT INI
                    if (shiftViewModel.isCurrentShiftLoading) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = OlseraBlueHeader)
                        }
                    } else if (currentShift == null && shiftViewModel.shiftCheckFailed) {
                        // Status tidak diketahui: jangan tawarkan "Mulai Shift"
                        Column(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text("Gagal mengecek status shift. Periksa WiFi lalu coba lagi.")
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = {
                                    shiftViewModel.checkCurrentShift(nidOutlet, context = context, userId = activeUserId)
                                }
                            ) { Text("Coba Lagi") }
                        }
                    } else if (currentShift == null) {
                        // NO ACTIVE SHIFT: Show "Mulai Shift" UI
                        StartShiftContent(
                            isSubmitting = shiftViewModel.isSubmitting,
                            onStartShift = { amount ->
                                shiftViewModel.openShift(nidOutlet, amount, userId = activeUserId)
                            }
                        )
                    } else {
                        Column(modifier = Modifier.fillMaxSize()) {
                        // Data lama tetap tampil, tapi kasir diberi tahu bahwa pembaruan gagal.
                        if (shiftViewModel.shiftCheckFailed) {
                            Text(
                                text = "Gagal memperbarui data shift. Periksa koneksi internet lalu muat ulang.",
                                color = Color(0xFFC62828),
                                fontSize = 13.sp,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                        if (isTablet) {
                            // ACTIVE SHIFT: Show Split 2-Column Dashboard (POS Tablet View)
                            ActiveShiftContent(
                                shift = currentShift,
                                userName = userName,
                                onCashMovementClick = { showCashMovementDialog = true },
                                onCloseShiftClick = { showCloseShiftDialog = true }
                            )
                        } else {
                            // ACTIVE SHIFT: Mobile Phone 1-Column View
                            MobileActiveShiftContent(
                                shift = currentShift,
                                userName = userName,
                                onCashMovementClick = { showCashMovementDialog = true },
                                onCloseShiftClick = { showCloseShiftDialog = true }
                            )
                        }
                        }
                    }
                }
                1 -> {
                    // TAB 1: RIWAYAT
                    if (!isTablet) {
                        // Mobile Phone 1-Column History View
                        MobileShiftHistoryContent(
                            activeSelectedDayDisplay = activeSelectedDayDisplay,
                            shiftHistory = shiftHistory,
                            selectedShiftForDetail = selectedShiftForDetail,
                            isHistoryLoading = shiftViewModel.isHistoryLoading,
                            loadFailed = shiftViewModel.historyLoadFailed,
                            onRetry = reload,
                            userName = userName,
                            onDateFilterClick = { showDateFilterDialog = true },
                            onSelectShiftDetail = { s -> selectedShiftForDetail = s },
                            onPrintClick = {
                                runWithBluetoothPermission {
                                    val shiftToShow = if (selectedTabIndex == 1) {
                                        selectedShiftForDetail ?: shiftHistory.firstOrNull()
                                    } else {
                                        currentShift ?: selectedShiftForDetail ?: shiftHistory.firstOrNull()
                                    }
                                    if (shiftViewModel.isShowPrintPreviewEnabled(context)) {
                                        showCloseSalesReceiptDialog = true
                                    } else if (shiftToShow != null) {
                                        shiftViewModel.printShift(
                                            context = context,
                                            shift = shiftToShow,
                                            savedOutletName = savedOutletName,
                                            userName = userName
                                        )
                                    }
                                }
                            }
                        )
                    } else {
                        // TAB 1: RIWAYAT (2-PANEL SPLIT VIEW TABLET)
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.White)
                        ) {
                            // PANEL KIRI: DAFTAR TANGGAL (40% Width)
                            Column(
                                modifier = Modifier
                                    .weight(0.5f)
                                    .fillMaxHeight()
                                    .background(Color.White)
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Surface(
                                        color = Color.White,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { showDateFilterDialog = true }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 13.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CalendarToday,
                                                contentDescription = "Filter Tanggal",
                                                tint = OlseraBlueHeader,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = "Tanggal",
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = OlseraBlueHeader
                                            )
                                        }
                                    }
                                    HorizontalDivider(color = OlseraBlueHeader, thickness = 1.dp)
                                }

                                LazyColumn(modifier = Modifier.fillMaxSize()) {
                                    items(selectedDayItems) { dayItem ->
                                        val isSelected = (dayItem.apiDate == activeSelectedDayApi)
                                        val rowBgColor = if (isSelected) Color(0xFFE3F2FD) else Color.White
                                        val textColor = if (isSelected) OlseraBlueHeader else Color(0xFF424242)
                                        val textWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal

                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(rowBgColor)
                                                .clickable {
                                                    activeSelectedDayDisplay = dayItem.displayLabel
                                                    activeSelectedDayApi = dayItem.apiDate
                                                    shiftViewModel.fetchShiftHistory(
                                                        outletId = nidOutlet,
                                                        date = dayItem.apiDate,
                                                        context = context
                                                    )
                                                }
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                                            ) {
                                                Text(
                                                    text = dayItem.displayLabel,
                                                    fontSize = 15.sp,
                                                    fontWeight = textWeight,
                                                    color = textColor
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

                            // Vertical Divider
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .background(Color.LightGray.copy(alpha = 0.5f))
                            )

                            // PANEL KANAN: DETAIL SHIFT (60% Width)
                            Column(
                                modifier = Modifier
                                    .weight(0.5f)
                                    .fillMaxHeight()
                                    .background(Color.White)
                            ) {
                                Surface(
                                    color = OlseraBlueHeader,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = activeSelectedDayDisplay.ifBlank { "Detail Shift" },
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                ) {
                                    if (shiftViewModel.isHistoryLoading) {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator(color = OlseraBlueHeader)
                                        }
                                    } else if (shiftViewModel.historyLoadFailed) {
                                        LoadFailedContent(onRetry = reload)
                                    } else if (shiftHistory.isEmpty()) {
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
                                                Text(
                                                    text = "Tidak ada transaksi ditemukan",
                                                    fontSize = 18.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF424242),
                                                    textAlign = TextAlign.Center
                                                )
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Text(
                                                    text = "Tidak ada transaksi untuk tanggal yang dipilih",
                                                    fontSize = 14.sp,
                                                    color = Color(0xFF757575),
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    } else {
                                        val shiftToShow = selectedShiftForDetail ?: shiftHistory.first()
                                        val openingCashVal = shiftToShow.openingCash
                                        val totalSalesVal = shiftToShow.totalSales
                                        val cashSalesVal = shiftToShow.cashSales ?: 0.0
                                        val cashInVal = shiftToShow.cashIn
                                        val cashOutVal = shiftToShow.cashOut
                                        val cashRefundVal = kotlin.math.abs(shiftToShow.refundCash)
                                        val cancellationCashVal = kotlin.math.abs(shiftToShow.getCashCancellationAmount())
                                        val totalCanceledVal = kotlin.math.abs(shiftToShow.getTotalCancellationAmount())
                                        val netCashMovement = cashInVal - cashOutVal

                                        val expectedCashVal = shiftToShow.getExpectedCashAmount()
                                        val cashierName = shiftToShow.cashierName.ifBlank { userName?.ifBlank { null } } ?: "-"
                                        val formattedOpenedAt = formatShiftDate(shiftToShow.openedAt)

                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .verticalScroll(rememberScrollState())
                                        ) {
                                            if (shiftHistory.size > 1) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .horizontalScroll(rememberScrollState())
                                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    shiftHistory.forEach { s ->
                                                        FilterChip(
                                                            selected = (s.nid == shiftToShow.nid),
                                                            onClick = { selectedShiftForDetail = s },
                                                            label = { Text("Shift #${s.shiftNo}") }
                                                        )
                                                    }
                                                }
                                                HorizontalDivider(color = Color(0xFFE0E0E0))
                                            }

                                            ShiftInfoRow(label = "Kasir", value = cashierName, isBold = true, verticalPadding = 16.dp)
                                            HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

                                            ShiftInfoRow(label = "Mulai Shift", value = formattedOpenedAt, isBold = true, verticalPadding = 16.dp)
                                            HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

                                            if (!shiftToShow.closedAt.isNullOrBlank()) {
                                                ShiftInfoRow(label = "Shift Berakhir", value = formatShiftDate(shiftToShow.closedAt), isBold = true, verticalPadding = 16.dp)
                                                HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)
                                            }

                                            ShiftInfoRow(label = "Kas", value = formatNumberDisplay(expectedCashVal), isBold = true, verticalPadding = 16.dp)
                                            HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

                                            ShiftInfoRow(label = "Awal di Laci", value = formatNumberDisplay(openingCashVal), startPadding = 32.dp, verticalPadding = 16.dp)
                                            HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

                                            val nonCashSalesVal = (totalSalesVal - cashSalesVal).coerceAtLeast(0.0)
                                            val nonCashCancellationVal = (totalCanceledVal - cancellationCashVal).coerceAtLeast(0.0)

                                            var isSalesExpanded by remember { mutableStateOf(false) }
                                            var isCancellationExpanded by remember { mutableStateOf(false) }

                                            ExpandableShiftInfoRow(
                                                label = "Total Penjualan",
                                                value = formatNumberDisplay(totalSalesVal),
                                                isExpanded = isSalesExpanded,
                                                onToggleExpand = { isSalesExpanded = !isSalesExpanded },
                                                startPadding = 32.dp,
                                                verticalPadding = 16.dp
                                            )
                                            HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

                                            if (isSalesExpanded) {
                                                DynamicPaymentBreakdownRows(
                                                    paymentBreakdown = shiftToShow.paymentBreakdown,
                                                    isCancellation = false,
                                                    fallbackTunaiAmount = cashSalesVal,
                                                    fallbackNonTunaiAmount = nonCashSalesVal,
                                                    startPadding = 48.dp,
                                                    verticalPadding = 12.dp
                                                )
                                            }

                                            ShiftInfoRow(label = "Kas Pengembalian", value = formatNumberDisplay(cashRefundVal), startPadding = 32.dp, verticalPadding = 16.dp)
                                            HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

                                            ExpandableShiftInfoRow(
                                                label = "Total Pembatalan",
                                                value = formatNumberDisplay(totalCanceledVal),
                                                isExpanded = isCancellationExpanded,
                                                onToggleExpand = { isCancellationExpanded = !isCancellationExpanded },
                                                startPadding = 32.dp,
                                                verticalPadding = 16.dp
                                            )
                                            HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

                                            if (isCancellationExpanded) {
                                                DynamicPaymentBreakdownRows(
                                                    paymentBreakdown = shiftToShow.paymentBreakdown,
                                                    isCancellation = true,
                                                    fallbackTunaiAmount = cancellationCashVal,
                                                    fallbackNonTunaiAmount = nonCashCancellationVal,
                                                    startPadding = 48.dp,
                                                    verticalPadding = 12.dp
                                                )
                                            }

                                            val totalShippingVal = shiftToShow.getShippingAmount()
                                            val netSalesVal = maxOf(0.0, totalSalesVal - totalCanceledVal)
                                            if (totalShippingVal > 0) {
                                                ShiftInfoRow(label = "Ongkos Kirim", value = formatNumberDisplay(totalShippingVal), isItalic = true, startPadding = 32.dp, verticalPadding = 16.dp)
                                                HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)
                                            }
                                            ShiftInfoRow(label = "Penjualan nett", value = formatNumberDisplay(netSalesVal), isItalic = true, startPadding = 32.dp, verticalPadding = 16.dp)
                                            HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

                                            ShiftInfoRow(label = "Kas Masuk-Keluar", value = formatNumberDisplay(netCashMovement), startPadding = 32.dp, verticalPadding = 16.dp)
                                            HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

                                            ShiftInfoRow(label = "Total Kas Diharapkan (Laci)", value = formatNumberDisplay(expectedCashVal), isBold = true, verticalPadding = 16.dp)
                                            HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

                                            // Button Cetak Struk Shift
                                            Button(
                                                onClick = {
                                                    runWithBluetoothPermission {
                                                        val shiftToShow = if (selectedTabIndex == 1) {
                                                            selectedShiftForDetail ?: shiftHistory.firstOrNull()
                                                        } else {
                                                            currentShift ?: selectedShiftForDetail ?: shiftHistory.firstOrNull()
                                                        }
                                                        if (shiftViewModel.isShowPrintPreviewEnabled(context)) {
                                                            showCloseSalesReceiptDialog = true
                                                        } else if (shiftToShow != null) {
                                                            shiftViewModel.printShift(
                                                                context = context,
                                                                shift = shiftToShow,
                                                                savedOutletName = savedOutletName,
                                                                userName = userName
                                                            )
                                                        }
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = OlseraGreenButton),
                                                shape = RoundedCornerShape(0.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(60.dp)
                                            ) {
                                                Icon(imageVector = Icons.Default.Print, contentDescription = "Cetak", tint = Color.White)
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(text = "Cetak", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialog Cash Movement
    if (showCashMovementDialog && currentShift != null) {
        CashMovementDialog(
            isSubmitting = shiftViewModel.isSubmitting,
            onDismiss = { showCashMovementDialog = false },
            onSubmit = { type, amount ->
                if (type == "CASH_IN") {
                    shiftViewModel.cashIn(
                        amount = amount,
                        outletId = nidOutlet,
                        userId = activeUserId,
                        onSuccess = { showCashMovementDialog = false }
                    )
                } else {
                    shiftViewModel.cashOut(
                        amount = amount,
                        outletId = nidOutlet,
                        userId = activeUserId,
                        onSuccess = { showCashMovementDialog = false }
                    )
                }
            }
        )
    }

    // Dialog Tutup Shift
    if (showCloseShiftDialog && currentShift != null) {
        val expectedCashVal = currentShift.getExpectedCashAmount()
        CloseShiftDialog(
            expectedCash = expectedCashVal,
            isSubmitting = shiftViewModel.isSubmitting,
            onDismiss = { showCloseShiftDialog = false },
            onSubmit = { actualCash ->
                shiftViewModel.closeShift(
                    actualCashAmount = actualCash,
                    outletId = nidOutlet,
                    userId = activeUserId,
                    onSuccess = { showCloseShiftDialog = false }
                )
            }
        )
    }

    // Dialog Date Filter
    if (showDateFilterDialog) {
        OlseraDateFilterDialog(
            onDismiss = { showDateFilterDialog = false },
            onDateSelected = { result ->
                val dayList = mutableListOf<ShiftDayItem>()
                try {
                    val start = apiSdf.parse(result.startDate)
                    val end = apiSdf.parse(result.endDate)
                    if (start != null && end != null) {
                        val cal = Calendar.getInstance().apply { time = start }
                        while (!cal.time.after(end)) {
                            dayList.add(
                                ShiftDayItem(
                                    displayLabel = displayDaySdf.format(cal.time),
                                    apiDate = apiSdf.format(cal.time)
                                )
                            )
                            cal.add(Calendar.DATE, 1)
                        }
                    }
                } catch (e: Exception) {
                    dayList.add(ShiftDayItem(displayLabel = result.displayLabel, apiDate = result.startDate))
                }

                if (dayList.isEmpty()) {
                    dayList.add(ShiftDayItem(displayLabel = result.displayLabel, apiDate = result.startDate))
                }

                selectedDayItems = dayList
                if (dayList.isNotEmpty()) {
                    activeSelectedDayDisplay = dayList.first().displayLabel
                    activeSelectedDayApi = dayList.first().apiDate
                }
                showDateFilterDialog = false
            }
        )
    }

    // Dialog Shift Detail
    if (selectedDetail != null) {
        ShiftDetailDialog(
            shift = selectedDetail,
            onDismiss = { shiftViewModel.clearShiftDetail() }
        )
    }

    // Dialog Pratinjau Penutupan Penjualan (Pop-up Struk)
    if (showCloseSalesReceiptDialog) {
        val shiftToShow = if (selectedTabIndex == 1) {
            selectedShiftForDetail ?: shiftHistory.firstOrNull()
        } else {
            currentShift ?: selectedShiftForDetail ?: shiftHistory.firstOrNull()
        }
        if (shiftToShow != null) {
            ShiftCloseSalesReceiptDialog(
                shift = shiftToShow,
                savedOutletName = savedOutletName ?: "Matahati POS",
                userName = userName ?: "Kasir",
                isPrinting = shiftViewModel.isPrinting,
                onPrintToPhysicalPrinter = {
                    runWithBluetoothPermission {
                        shiftViewModel.printShift(
                            context = context,
                            shift = shiftToShow,
                            savedOutletName = savedOutletName,
                            userName = userName
                        )
                    }
                },
                onDismiss = { showCloseSalesReceiptDialog = false }
            )
        }
    }

    if (shiftViewModel.printMessage != null) {
        AlertDialog(
            onDismissRequest = { shiftViewModel.clearPrintMessage() },
            title = { Text("Informasi Cetak", fontWeight = FontWeight.Bold) },
            text = { Text(shiftViewModel.printMessage ?: "") },
            confirmButton = {
                TextButton(onClick = { shiftViewModel.clearPrintMessage() }) {
                    Text("OK", color = OlseraBlueHeader, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // Alerts
    if (shiftViewModel.errorMessage != null) {
        AlertDialog(
            onDismissRequest = { shiftViewModel.clearError() },
            title = { Text("Informasi", fontWeight = FontWeight.Bold) },
            text = { Text(shiftViewModel.errorMessage ?: "") },
            confirmButton = {
                TextButton(onClick = { shiftViewModel.clearError() }) {
                    Text("OK", color = OlseraBlueHeader, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (shiftViewModel.successMessage != null) {
        AlertDialog(
            onDismissRequest = { shiftViewModel.clearSuccess() },
            title = { Text("Berhasil", fontWeight = FontWeight.Bold) },
            text = { Text(shiftViewModel.successMessage ?: "") },
            confirmButton = {
                TextButton(onClick = { shiftViewModel.clearSuccess() }) {
                    Text("OK", color = OlseraBlueHeader, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun MobileActiveShiftContent(
    shift: ShiftResponse,
    userName: String? = null,
    onCashMovementClick: () -> Unit,
    onCloseShiftClick: () -> Unit
) {
    val openingCashVal = shift.openingCash
    val totalSalesVal = shift.totalSales
    val cashSalesVal = shift.cashSales ?: 0.0
    val cashInVal = shift.cashIn
    val cashOutVal = shift.cashOut
    val cashRefundVal = kotlin.math.abs(shift.refundCash)
    val cancellationCashVal = kotlin.math.abs(shift.getCashCancellationAmount())
    val totalCanceledVal = kotlin.math.abs(shift.getTotalCancellationAmount())
    val netCashMovement = cashInVal - cashOutVal

    val expectedCashVal = shift.getExpectedCashAmount()
    val cashierName = shift.user?.name ?: userName ?: "-"
    val formattedOpenedAt = formatShiftDate(shift.openedAt)
    val formattedClosedAt = if (!shift.closedAt.isNullOrBlank()) formatShiftDate(shift.closedAt) else "-"
    val isOpen = shift.status.uppercase() == "OPEN"
    val totalShippingVal = shift.getShippingAmount()
    val netSalesVal = maxOf(0.0, totalSalesVal - totalCanceledVal)

    val hasMovements = cashInVal > 0 || cashOutVal > 0
    val totalMovementsCount = (if (cashInVal > 0) 1 else 0) + (if (cashOutVal > 0) 1 else 0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp)
        ) {
            ShiftInfoRow(label = "Kasir", value = cashierName, isBold = true, verticalPadding = 14.dp)
            HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

            ShiftInfoRow(label = "Mulai Shift", value = formattedOpenedAt, isBold = true, verticalPadding = 14.dp)
            HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

            ShiftInfoRow(label = "Shift Berakhir", value = formattedClosedAt, isBold = true, verticalPadding = 14.dp)
            HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

            ShiftInfoRow(label = "Kas", value = formatNumberDisplay(expectedCashVal), isBold = true, verticalPadding = 14.dp)
            HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

            ShiftInfoRow(label = "Awal di Laci", value = formatNumberDisplay(openingCashVal), startPadding = 16.dp, verticalPadding = 14.dp)
            HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

            val nonCashSalesVal = (totalSalesVal - cashSalesVal).coerceAtLeast(0.0)
            val nonCashCancellationVal = (totalCanceledVal - cancellationCashVal).coerceAtLeast(0.0)

            var isSalesExpanded by remember { mutableStateOf(false) }
            var isCancellationExpanded by remember { mutableStateOf(false) }

            ExpandableShiftInfoRow(
                label = "Total Penjualan",
                value = formatNumberDisplay(totalSalesVal),
                isExpanded = isSalesExpanded,
                onToggleExpand = { isSalesExpanded = !isSalesExpanded },
                startPadding = 16.dp,
                verticalPadding = 14.dp
            )
            HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

            if (isSalesExpanded) {
                DynamicPaymentBreakdownRows(
                    paymentBreakdown = shift.paymentBreakdown,
                    isCancellation = false,
                    fallbackTunaiAmount = cashSalesVal,
                    fallbackNonTunaiAmount = nonCashSalesVal,
                    startPadding = 28.dp,
                    verticalPadding = 10.dp
                )
            }

            ShiftInfoRow(label = "Kas Pengembalian", value = formatNumberDisplay(cashRefundVal), startPadding = 16.dp, verticalPadding = 14.dp)
            HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

            ExpandableShiftInfoRow(
                label = "Total Pembatalan",
                value = formatNumberDisplay(totalCanceledVal),
                isExpanded = isCancellationExpanded,
                onToggleExpand = { isCancellationExpanded = !isCancellationExpanded },
                startPadding = 16.dp,
                verticalPadding = 14.dp
            )
            HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

            if (isCancellationExpanded) {
                DynamicPaymentBreakdownRows(
                    paymentBreakdown = shift.paymentBreakdown,
                    isCancellation = true,
                    fallbackTunaiAmount = cancellationCashVal,
                    fallbackNonTunaiAmount = nonCashCancellationVal,
                    startPadding = 28.dp,
                    verticalPadding = 10.dp
                )
            }

            if (totalShippingVal > 0) {
                ShiftInfoRow(label = "Ongkos Kirim", value = formatNumberDisplay(totalShippingVal), isItalic = true, startPadding = 16.dp, verticalPadding = 14.dp)
                HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)
            }
            ShiftInfoRow(label = "Penjualan nett", value = formatNumberDisplay(netSalesVal), isItalic = true, startPadding = 16.dp, verticalPadding = 14.dp)
            HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

            ShiftInfoRow(label = "Kas Masuk-Keluar", value = formatNumberDisplay(netCashMovement), startPadding = 16.dp, verticalPadding = 14.dp)
            HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

            ShiftInfoRow(label = "Total Kas Diharapkan (Laci)", value = formatNumberDisplay(expectedCashVal), isBold = true, verticalPadding = 14.dp)
            HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

            Spacer(modifier = Modifier.height(16.dp))

            Surface(
                color = Color(0xFFF9FAFB),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0xFFE0E0E0), RoundedCornerShape(12.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Kas Masuk-Keluar",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF333333)
                        )

                        FloatingActionButton(
                            onClick = onCashMovementClick,
                            containerColor = AppPrimaryColor,
                            contentColor = Color.White,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = "Tambah Kas Movement")
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = if (!hasMovements) "Tidak ada Kas Masuk/Keluar" else "$totalMovementsCount transaksi kas movement recorded",
                        fontSize = 13.sp,
                        color = Color.Gray
                    )
                }
            }
        }

        Button(
            onClick = onCloseShiftClick,
            enabled = isOpen,
            colors = ButtonDefaults.buttonColors(containerColor = OlseraGreenButton),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .height(48.dp)
        ) {
            Text(
                text = "Shift Berakhir",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }
}

@Composable
private fun MobileShiftHistoryContent(
    activeSelectedDayDisplay: String,
    shiftHistory: List<ShiftResponse>,
    selectedShiftForDetail: ShiftResponse?,
    isHistoryLoading: Boolean,
    loadFailed: Boolean,
    onRetry: () -> Unit,
    userName: String? = null,
    onDateFilterClick: () -> Unit,
    onSelectShiftDetail: (ShiftResponse) -> Unit,
    onPrintClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        // Date Selector Header Bar
        Surface(
            color = OlseraBlueHeader,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onDateFilterClick() }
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
                        text = activeSelectedDayDisplay.ifBlank { "Pilih Tanggal" },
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

        if (shiftHistory.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                shiftHistory.forEach { s ->
                    val isSelected = (selectedShiftForDetail?.nid == s.nid || (selectedShiftForDetail == null && s == shiftHistory.first()))
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectShiftDetail(s) },
                        label = { Text("Shift #${s.shiftNo}") }
                    )
                }
            }
            HorizontalDivider(color = Color(0xFFE0E0E0))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (isHistoryLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = OlseraBlueHeader)
                }
            } else if (loadFailed) {
                LoadFailedContent(onRetry = onRetry)
            } else if (shiftHistory.isEmpty()) {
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
                        Text(
                            text = "Tidak ada transaksi ditemukan",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF424242),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Tidak ada transaksi untuk tanggal yang dipilih",
                            fontSize = 14.sp,
                            color = Color(0xFF757575),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                val shiftToShow = selectedShiftForDetail ?: shiftHistory.first()
                val openingCashVal = shiftToShow.openingCash
                val totalSalesVal = shiftToShow.totalSales
                val cashSalesVal = shiftToShow.cashSales ?: 0.0
                val cashInVal = shiftToShow.cashIn
                val cashOutVal = shiftToShow.cashOut
                val cashRefundVal = kotlin.math.abs(shiftToShow.refundCash)
                val cancellationCashVal = kotlin.math.abs(shiftToShow.getCashCancellationAmount())
                val totalCanceledVal = kotlin.math.abs(shiftToShow.getTotalCancellationAmount())
                val netCashMovement = cashInVal - cashOutVal

                val expectedCashVal = shiftToShow.getExpectedCashAmount()
                val cashierName = shiftToShow.user?.name ?: userName ?: "-"
                val formattedOpenedAt = formatShiftDate(shiftToShow.openedAt)
                val totalShippingVal = shiftToShow.getShippingAmount()
                val netSalesVal = maxOf(0.0, totalSalesVal - totalCanceledVal)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 16.dp)
                ) {
                    ShiftInfoRow(label = "Kasir", value = cashierName, isBold = true, verticalPadding = 14.dp)
                    HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

                    ShiftInfoRow(label = "Mulai Shift", value = formattedOpenedAt, isBold = true, verticalPadding = 14.dp)
                    HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

                    if (!shiftToShow.closedAt.isNullOrBlank()) {
                        ShiftInfoRow(label = "Shift Berakhir", value = formatShiftDate(shiftToShow.closedAt), isBold = true, verticalPadding = 14.dp)
                        HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)
                    }

                    ShiftInfoRow(label = "Kas", value = formatNumberDisplay(expectedCashVal), isBold = true, verticalPadding = 14.dp)
                    HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

                    ShiftInfoRow(label = "Awal di Laci", value = formatNumberDisplay(openingCashVal), startPadding = 16.dp, verticalPadding = 14.dp)
                    HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

                    val nonCashSalesVal = (totalSalesVal - cashSalesVal).coerceAtLeast(0.0)
                    val nonCashCancellationVal = (totalCanceledVal - cancellationCashVal).coerceAtLeast(0.0)

                    var isSalesExpanded by remember { mutableStateOf(false) }
                    var isCancellationExpanded by remember { mutableStateOf(false) }

                    ExpandableShiftInfoRow(
                        label = "Total Penjualan",
                        value = formatNumberDisplay(totalSalesVal),
                        isExpanded = isSalesExpanded,
                        onToggleExpand = { isSalesExpanded = !isSalesExpanded },
                        startPadding = 16.dp,
                        verticalPadding = 14.dp
                    )
                    HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

                    if (isSalesExpanded) {
                        DynamicPaymentBreakdownRows(
                            paymentBreakdown = shiftToShow.paymentBreakdown,
                            isCancellation = false,
                            fallbackTunaiAmount = cashSalesVal,
                            fallbackNonTunaiAmount = nonCashSalesVal,
                            startPadding = 28.dp,
                            verticalPadding = 10.dp
                        )
                    }

                    ShiftInfoRow(label = "Kas Pengembalian", value = formatNumberDisplay(cashRefundVal), startPadding = 16.dp, verticalPadding = 14.dp)
                    HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

                    ExpandableShiftInfoRow(
                        label = "Total Pembatalan",
                        value = formatNumberDisplay(totalCanceledVal),
                        isExpanded = isCancellationExpanded,
                        onToggleExpand = { isCancellationExpanded = !isCancellationExpanded },
                        startPadding = 16.dp,
                        verticalPadding = 14.dp
                    )
                    HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

                    if (isCancellationExpanded) {
                        DynamicPaymentBreakdownRows(
                            paymentBreakdown = shiftToShow.paymentBreakdown,
                            isCancellation = true,
                            fallbackTunaiAmount = cancellationCashVal,
                            fallbackNonTunaiAmount = nonCashCancellationVal,
                            startPadding = 28.dp,
                            verticalPadding = 10.dp
                        )
                    }

                    if (totalShippingVal > 0) {
                        ShiftInfoRow(label = "Ongkos Kirim", value = formatNumberDisplay(totalShippingVal), isItalic = true, startPadding = 16.dp, verticalPadding = 14.dp)
                        HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)
                    }
                    ShiftInfoRow(label = "Penjualan nett", value = formatNumberDisplay(netSalesVal), isItalic = true, startPadding = 16.dp, verticalPadding = 14.dp)
                    HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

                    ShiftInfoRow(label = "Kas Masuk-Keluar", value = formatNumberDisplay(netCashMovement), startPadding = 16.dp, verticalPadding = 14.dp)
                    HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

                    ShiftInfoRow(label = "Total Kas Diharapkan (Laci)", value = formatNumberDisplay(expectedCashVal), isBold = true, verticalPadding = 14.dp)
                    HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

                    Spacer(modifier = Modifier.height(16.dp))

                    // Button Cetak Struk Shift (Mobile Version)
                    Button(
                        onClick = onPrintClick,
                        colors = ButtonDefaults.buttonColors(containerColor = OlseraGreenButton),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(48.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Print, contentDescription = "Cetak", tint = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "Cetak Struk Shift", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }
}

private fun netCashOut(cashIn: Double, cashOut: Double): Double = cashIn - cashOut

@Composable
private fun StartShiftContent(
    isSubmitting: Boolean,
    onStartShift: (Double) -> Unit
) {
    var rawInput by remember { mutableStateOf("0") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFFF5F5F5),
                modifier = Modifier.size(120.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.PointOfSale,
                        contentDescription = "Kas Register",
                        tint = OlseraBlueHeader,
                        modifier = Modifier.size(72.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = "Kas Awal di Laci",
                fontSize = 13.sp,
                color = Color.LightGray,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Start
            )

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = rawInput,
                onValueChange = { input ->
                    val filtered = input.filter { it.isDigit() }
                    rawInput = if (filtered.isBlank()) "0" else filtered.trimStart('0').ifEmpty { "0" }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                textStyle = LocalTextStyle.current.copy(
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = OlseraBlueHeader
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(28.dp))

            Button(
                onClick = {
                    val amount = rawInput.toDoubleOrNull() ?: 0.0
                    onStartShift(amount)
                },
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(containerColor = OlseraGreenButton),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Mulai Shift",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveShiftContent(
    shift: ShiftResponse,
    userName: String? = null,
    onCashMovementClick: () -> Unit,
    onCloseShiftClick: () -> Unit
) {
    val openingCashVal = shift.openingCash
    val totalSalesVal = shift.totalSales
    val cashSalesVal = shift.cashSales ?: 0.0
    val cashInVal = shift.cashIn
    val cashOutVal = shift.cashOut
    val cashRefundVal = kotlin.math.abs(shift.refundCash)
    val cancellationCashVal = kotlin.math.abs(shift.getCashCancellationAmount())
    val totalCanceledVal = kotlin.math.abs(shift.getTotalCancellationAmount())
    val netCashMovement = cashInVal - cashOutVal

    val expectedCashVal = shift.getExpectedCashAmount()

    val cashierName = shift.user?.name ?: userName ?: "-"
    val formattedOpenedAt = formatShiftDate(shift.openedAt)
    val formattedClosedAt = if (!shift.closedAt.isNullOrBlank()) formatShiftDate(shift.closedAt) else "-"
    val isOpen = shift.status.uppercase() == "OPEN"
    val totalShippingVal = shift.getShippingAmount()
    val netSalesVal = maxOf(0.0, totalSalesVal - totalCanceledVal)

    Row(modifier = Modifier.fillMaxSize()) {
        // Left Column: Rincian Shift & Tombol Shift Berakhir
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(Color.White)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                ShiftInfoRow(
                    label = "Kasir",
                    value = cashierName,
                    isBold = true,
                    verticalPadding = 16.dp
                )
                HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

                ShiftInfoRow(
                    label = "Mulai Shift",
                    value = formattedOpenedAt,
                    isBold = true,
                    verticalPadding = 16.dp
                )
                HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

                ShiftInfoRow(
                    label = "Shift Berakhir",
                    value = formattedClosedAt,
                    isBold = true,
                    verticalPadding = 16.dp
                )
                HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

                ShiftInfoRow(
                    label = "Kas",
                    value = formatNumberDisplay(expectedCashVal),
                    isBold = true,
                    verticalPadding = 16.dp
                )
                HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

                ShiftInfoRow(
                    label = "Awal di Laci",
                    value = formatNumberDisplay(openingCashVal),
                    startPadding = 32.dp,
                    verticalPadding = 16.dp
                )
                HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

                val nonCashSalesVal = (totalSalesVal - cashSalesVal).coerceAtLeast(0.0)
                val nonCashCancellationVal = (totalCanceledVal - cancellationCashVal).coerceAtLeast(0.0)

                var isSalesExpanded by remember { mutableStateOf(false) }
                var isCancellationExpanded by remember { mutableStateOf(false) }

                ExpandableShiftInfoRow(
                    label = "Total Penjualan",
                    value = formatNumberDisplay(totalSalesVal),
                    isExpanded = isSalesExpanded,
                    onToggleExpand = { isSalesExpanded = !isSalesExpanded },
                    startPadding = 32.dp,
                    verticalPadding = 16.dp
                )
                HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

                if (isSalesExpanded) {
                    DynamicPaymentBreakdownRows(
                        paymentBreakdown = shift.paymentBreakdown,
                        isCancellation = false,
                        fallbackTunaiAmount = cashSalesVal,
                        fallbackNonTunaiAmount = nonCashSalesVal,
                        startPadding = 48.dp,
                        verticalPadding = 12.dp
                    )
                }

                ShiftInfoRow(
                    label = "Kas Pengembalian",
                    value = formatNumberDisplay(cashRefundVal),
                    startPadding = 32.dp,
                    verticalPadding = 16.dp
                )
                HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

                ExpandableShiftInfoRow(
                    label = "Total Pembatalan",
                    value = formatNumberDisplay(totalCanceledVal),
                    isExpanded = isCancellationExpanded,
                    onToggleExpand = { isCancellationExpanded = !isCancellationExpanded },
                    startPadding = 32.dp,
                    verticalPadding = 16.dp
                )
                HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

                if (isCancellationExpanded) {
                    DynamicPaymentBreakdownRows(
                        paymentBreakdown = shift.paymentBreakdown,
                        isCancellation = true,
                        fallbackTunaiAmount = cancellationCashVal,
                        fallbackNonTunaiAmount = nonCashCancellationVal,
                        startPadding = 48.dp,
                        verticalPadding = 12.dp
                    )
                }

                if (totalShippingVal > 0) {
                    ShiftInfoRow(label = "Ongkos Kirim", value = formatNumberDisplay(totalShippingVal), isItalic = true, startPadding = 32.dp, verticalPadding = 16.dp)
                    HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)
                }

                ShiftInfoRow(
                    label = "Penjualan nett",
                    value = formatNumberDisplay(netSalesVal),
                    isItalic = true,
                    startPadding = 32.dp,
                    verticalPadding = 16.dp
                )
                HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

                ShiftInfoRow(
                    label = "Kas Masuk-Keluar",
                    value = formatNumberDisplay(netCashMovement),
                    startPadding = 32.dp,
                    verticalPadding = 16.dp
                )
                HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

                ShiftInfoRow(
                    label = "Total Kas Diharapkan (Laci)",
                    value = formatNumberDisplay(expectedCashVal),
                    isBold = true,
                    verticalPadding = 16.dp
                )
                HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)
            }

            // Button "Shift Berakhir" at the bottom of the left column
            Button(
                onClick = onCloseShiftClick,
                enabled = isOpen,
                colors = ButtonDefaults.buttonColors(containerColor = OlseraGreenButton),
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
                    .height(52.dp)
            ) {
                Text(
                    text = "Shift Berakhir",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }

        // Vertical divider
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(1.dp)
                .background(Color(0xFFE0E0E0))
        )

        // Right Column: Kas Masuk-Keluar
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(Color(0xFFF9FAFB))
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                val hasMovements = cashInVal > 0 || cashOutVal > 0
                val totalMovementsCount = (if (cashInVal > 0) 1 else 0) + (if (cashOutVal > 0) 1 else 0)

                // Header row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Kas Masuk-Keluar",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF333333)
                    )
                    Text(
                        text = "$totalMovementsCount",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF333333)
                    )
                }

                HorizontalDivider(color = Color(0xFFE0E0E0))

                if (!hasMovements) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "Tidak ada Kas Masuk/Keluar",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF424242)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Tekan tombol + untuk menambah",
                                fontSize = 13.sp,
                                color = Color(0xFF757575)
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (cashInVal > 0) {
                            SummaryCashMovementCard(type = "Kas Masuk", amount = cashInVal, isCashIn = true)
                        }
                        if (cashOutVal > 0) {
                            SummaryCashMovementCard(type = "Kas Keluar", amount = cashOutVal, isCashIn = false)
                        }
                    }
                }
            }

            // Floating Action Button (+)
            FloatingActionButton(
                onClick = onCashMovementClick,
                containerColor = if (isOpen) Color(0xFF1976D2) else Color.Gray,
                contentColor = Color.White,
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Tambah Kas Masuk/Keluar"
                )
            }
        }
    }
}

@Composable
private fun SummaryCashMovementCard(
    type: String,
    amount: Double,
    isCashIn: Boolean
) {
    Card(
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = type,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = if (isCashIn) Color(0xFF2E7D32) else Color(0xFFC62828)
            )
            Text(
                text = "${if (isCashIn) "+" else "-"} ${formatNumberDisplay(amount)}",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = if (isCashIn) Color(0xFF2E7D32) else Color(0xFFC62828)
            )
        }
    }
}

@Composable
private fun ExpandableShiftInfoRow(
    label: String,
    value: String,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    startPadding: Dp = 16.dp,
    verticalPadding: Dp = 12.dp
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggleExpand() }
            .padding(start = startPadding, end = 16.dp, top = verticalPadding, bottom = verticalPadding),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = if (isExpanded) "Sembunyikan detail" else "Tampilkan detail",
                tint = AppPrimaryColor,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )
        }
        Text(
            text = value,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = Color.Black,
            textAlign = TextAlign.End
        )
    }
}

@Composable
private fun ShiftInfoRow(
    label: String,
    value: String,
    isBold: Boolean = false,
    isItalic: Boolean = false,
    startPadding: Dp = 16.dp,
    verticalPadding: Dp = 12.dp,
    valueColor: Color = Color.Black
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = startPadding, end = 16.dp, top = verticalPadding, bottom = verticalPadding),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = if (isBold) 15.sp else 14.sp,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
            fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
            color = if (isBold) Color.Black else Color(0xFF555555)
        )
        Text(
            text = value,
            fontSize = if (isBold) 16.sp else 14.sp,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Medium,
            fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
            color = valueColor,
            textAlign = TextAlign.End
        )
    }
}

@Composable
private fun ShiftDetailRow(
    label: String,
    value: String,
    isBold: Boolean = false,
    valueColor: Color = Color(0xFF333333)
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = if (isBold) 15.sp else 14.sp,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
            color = if (isBold) Color.Black else Color(0xFF666666)
        )
        Text(
            text = value,
            fontSize = if (isBold) 16.sp else 14.sp,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.SemiBold,
            color = valueColor
        )
    }
}

@Composable
private fun ShiftHistoryCard(
    shift: ShiftResponse,
    onClick: () -> Unit
) {
    val openingCash = shift.openingCash

    Card(
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Shift #${shift.shiftNo}",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = OlseraBlueHeader
                )

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFECEFF1)
                ) {
                    Text(
                        text = shift.status,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF455A64),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            val cashierName = shift.cashierName.ifBlank { "Kasir" }
            Text(
                text = "Kasir: $cashierName",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = OlseraBlueHeader
            )

            Text(
                text = "Buka: ${formatShiftDate(shift.openedAt)}",
                fontSize = 12.sp,
                color = Color.Gray
            )

            if (!shift.closedAt.isNullOrBlank()) {
                Text(
                    text = "Tutup: ${formatShiftDate(shift.closedAt)}",
                    fontSize = 12.sp,
                    color = Color.Gray
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = Color(0xFFF0F0F0))
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Kas Awal", fontSize = 11.sp, color = Color.Gray)
                    Text(formatCurrency(openingCash), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun CashMovementDialog(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (type: String, amount: Double) -> Unit
) {
    var selectedType by remember { mutableStateOf("CASH_IN") }
    var amountInput by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(0.92f)
                .padding(16.dp),
            shadowElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = "Catat Kas Masuk / Kas Keluar",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = OlseraBlueHeader,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MovementChoiceCard(
                        title = "Kas Masuk (+)",
                        icon = Icons.Default.AddCircleOutline,
                        isSelected = selectedType == "CASH_IN",
                        selectedColor = Color(0xFF2E7D32),
                        selectedBg = Color(0xFFE8F5E9),
                        onClick = { selectedType = "CASH_IN" },
                        modifier = Modifier.weight(1f)
                    )

                    MovementChoiceCard(
                        title = "Kas Keluar (-)",
                        icon = Icons.Default.RemoveCircleOutline,
                        isSelected = selectedType == "CASH_OUT",
                        selectedColor = Color(0xFFC62828),
                        selectedBg = Color(0xFFFFEBEE),
                        onClick = { selectedType = "CASH_OUT" },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { input -> amountInput = input.filter { it.isDigit() } },
                    label = { Text("Nominal (Rp)") },
                    placeholder = { Text("0") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = OlseraBlueHeader,
                        unfocusedBorderColor = Color(0xFFCBD5E1)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(28.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.DarkGray)
                    ) {
                        Text("Batal", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    }

                    Button(
                        onClick = {
                            val amount = amountInput.toDoubleOrNull() ?: 0.0
                            onSubmit(selectedType, amount)
                        },
                        enabled = !isSubmitting && amountInput.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = OlseraBlueHeader),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Simpan", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun MovementChoiceCard(
    title: String,
    icon: ImageVector,
    isSelected: Boolean,
    selectedColor: Color,
    selectedBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (isSelected) selectedColor else Color.LightGray.copy(alpha = 0.5f)
    val bgColor = if (isSelected) selectedBg else Color.White
    val contentColor = if (isSelected) selectedColor else Color.Gray

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 6.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) selectedColor else Color.DarkGray
            )
        }
    }
}

@Composable
private fun CloseShiftDialog(
    expectedCash: Double,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (actualCash: Double) -> Unit
) {
    var actualCashInput by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            modifier = Modifier
                .width(480.dp)
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = "Tutup Shift",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFD32F2F)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Surface(
                    color = Color(0xFFF8FAFC),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Ekspektasi Kas di Laci:",
                            fontSize = 12.sp,
                            color = Color(0xFF64748B)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = formatCurrency(expectedCash),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = OlseraBlueHeader
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                OutlinedTextField(
                    value = actualCashInput,
                    onValueChange = { input -> actualCashInput = input.filter { it.isDigit() } },
                    label = { Text("Nominal Kas Fisik Aktual (Rp)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = OlseraBlueHeader,
                        unfocusedBorderColor = Color(0xFFCBD5E1)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(28.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.DarkGray)
                    ) {
                        Text("BATAL", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }

                    Button(
                        onClick = {
                            val actual = actualCashInput.toDoubleOrNull() ?: 0.0
                            onSubmit(actual)
                        },
                        enabled = !isSubmitting && actualCashInput.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("TUTUP", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ShiftDetailDialog(
    shift: ShiftResponse,
    onDismiss: () -> Unit
) {
    val openingCash = shift.openingCash
    val totalSales = shift.totalSales
    val cashSales = shift.cashSales ?: 0.0
    val cashIn = shift.cashIn
    val cashOut = shift.cashOut
    val expectedCash = shift.expectedCash ?: (openingCash + cashSales + cashIn - cashOut)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Detail Shift #${shift.shiftNo}", fontWeight = FontWeight.Bold, color = OlseraBlueHeader)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ShiftDetailRow(label = "Kas Awal", value = formatCurrency(openingCash))
                ShiftDetailRow(label = "Total Penjualan", value = formatCurrency(totalSales))
                ShiftDetailRow(label = "Penjualan Tunai", value = formatCurrency(cashSales))
                ShiftDetailRow(label = "Kas Masuk", value = formatCurrency(cashIn))
                ShiftDetailRow(label = "Kas Keluar", value = formatCurrency(cashOut))
                ShiftDetailRow(label = "Ekspektasi Kas", value = formatCurrency(expectedCash))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup", color = OlseraBlueHeader, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun DynamicPaymentBreakdownRows(
    paymentBreakdown: List<id.my.matahati.pos.model.PaymentBreakdownItem>?,
    isCancellation: Boolean,
    fallbackTunaiAmount: Double,
    fallbackNonTunaiAmount: Double,
    startPadding: Dp,
    verticalPadding: Dp = 10.dp
) {
    if (!paymentBreakdown.isNullOrEmpty()) {
        paymentBreakdown.forEach { item ->
            val valToDisplay = if (isCancellation) kotlin.math.abs(item.voidAmount) else item.sales
            val typeLabel = if (isCancellation) "Pembatalan" else "Penjualan"
            val pmName = item.name.ifBlank { "Metode" }

            ShiftInfoRow(
                label = "  • $typeLabel $pmName",
                value = formatNumberDisplay(valToDisplay),
                startPadding = startPadding,
                verticalPadding = verticalPadding
            )
            HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)
        }
    } else {
        val typeLabel = if (isCancellation) "Pembatalan" else "Penjualan"
        ShiftInfoRow(
            label = "  • $typeLabel Tunai",
            value = formatNumberDisplay(fallbackTunaiAmount),
            startPadding = startPadding,
            verticalPadding = verticalPadding
        )
        HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)

        ShiftInfoRow(
            label = "  • $typeLabel Non-Tunai",
            value = formatNumberDisplay(fallbackNonTunaiAmount),
            startPadding = startPadding,
            verticalPadding = verticalPadding
        )
        HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 0.8.dp)
    }
}

private fun formatShiftDate(dateStr: String?): String {
    if (dateStr.isNullOrBlank()) return "-"
    return try {
        val inputFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        val date = inputFormat.parse(dateStr)
        if (date != null) {
            val outputFormat = SimpleDateFormat("EEE, dd MMM yyyy HH:mm", Locale("id", "ID"))
            outputFormat.format(date)
        } else {
            dateStr
        }
    } catch (e: Exception) {
        dateStr
    }
}

private fun formatNumberDisplay(amount: Double): String {
    val formatter = NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID"))
    formatter.maximumFractionDigits = 0
    return formatter.format(amount)
}

private fun formatCurrency(amount: Double): String {
    val formatter = NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID"))
    formatter.maximumFractionDigits = 0
    return "Rp ${formatter.format(amount)}"
}
