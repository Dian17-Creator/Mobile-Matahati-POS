package id.my.matahati.pos.ui.screen.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import id.my.matahati.pos.R
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import id.my.matahati.pos.data.printer.BluetoothPrinterManager
import id.my.matahati.pos.model.CartItem
import id.my.matahati.pos.model.expanded
import id.my.matahati.pos.model.Category
import id.my.matahati.pos.model.Product
import id.my.matahati.pos.ui.screen.report.ProductSalesSummaryScreen
import id.my.matahati.pos.ui.screen.home.components.*
import id.my.matahati.pos.ui.theme.AppPrimaryColor
import id.my.matahati.pos.ui.theme.MobileMatahati_POSTheme
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    userId: String? = null,
    userName: String = "Kasir",
    nidOutlet: String? = null,
    outletName: String? = null,
    userOutlets: List<id.my.matahati.pos.model.OutletItem> = emptyList(),
    roleOwner: Boolean = false,
    roleSpv: Boolean = false,
    roleCashier: Boolean = true,
    roleCaptain: Boolean = false,
    onLogout: () -> Unit = {},
    viewModel: HomeViewModel = viewModel(),
    shiftViewModel: id.my.matahati.pos.ui.screen.shift.ShiftViewModel = viewModel()
) {
    val context = LocalContext.current
    val printerManager = remember { BluetoothPrinterManager(context) }

    var activeNidOutlet by remember(nidOutlet) { mutableStateOf(nidOutlet) }
    var activeOutletName by remember(outletName) { mutableStateOf(outletName) }
    var pendingOutletToSwitch by remember { mutableStateOf<id.my.matahati.pos.model.OutletItem?>(null) }
    var showSwitchOutletConfirmDialog by remember { mutableStateOf(false) }
    
    // Drawer State
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()

    // Data State from ViewModel
    val categories = viewModel.categories
    val allProducts = viewModel.products

    // Interactive UI State
    var currentScreen by remember { mutableStateOf("pos") }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf("all") }
    var orderType by remember { mutableStateOf("") }
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    // Phone landscape (lebar >= 600 tapi tinggi pendek) tetap dianggap phone
    val isTabletScreen = configuration.screenWidthDp >= 600 && configuration.screenHeightDp >= 480

    var showOrderTypeDialog by remember { mutableStateOf(false) }
    var selectedRightTab by remember { mutableStateOf("Produk") }
    var isPhoneCartView by remember { mutableStateOf(false) }
    var isCategoryDropdownExpanded by remember { mutableStateOf(false) }
    var showNotificationPopup by remember { mutableStateOf(false) }
    
    var selectedCartItem by remember { mutableStateOf<CartItem?>(null) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showDiscountDialog by remember { mutableStateOf(false) }
    var showDateFilterDialog by remember { mutableStateOf(false) }
    var showPaymentTypeDialog by remember { mutableStateOf(false) }
    var showTableInputDialog by remember { mutableStateOf(false) }
    var showCancelDialog by remember { mutableStateOf(false) }
    var orderNote by remember { mutableStateOf("") }
    var showOrderNoteDialog by remember { mutableStateOf(false) }
    var orderRemark by remember { mutableStateOf("") }
    var showOrderRemarkDialog by remember { mutableStateOf(false) }
    var validationWarningMessage by remember { mutableStateOf<String?>(null) }
    
    val today = remember { Calendar.getInstance().time }
    val displaySdf = remember { SimpleDateFormat("dd MMM yyyy", Locale("id", "ID")) }
    val apiSdf = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    
    var selectedDateRange by remember { mutableStateOf(displaySdf.format(today)) }
    var selectedStartDate by remember { mutableStateOf(apiSdf.format(today)) }
    var selectedEndDate by remember { mutableStateOf(apiSdf.format(today)) }
    
    var transaksiSearchQuery by remember { mutableStateOf("") }
    var selectedHistoryTransaction by remember { mutableStateOf<id.my.matahati.pos.model.TransactionModel?>(null) }
    var showVoidRefundDialog by remember { mutableStateOf(false) }
    var showSettlePaymentDialog by remember { mutableStateOf(false) }
    var showItemVoidRefundDialog by remember { mutableStateOf(false) }
    var targetItemForVoidRefund by remember { mutableStateOf<id.my.matahati.pos.model.TransactionDetailModel?>(null) }
    
    // Pass Key Popup States
    var showPassKeyPromptDialog by remember { mutableStateOf(false) }
    var pendingPassKeyAction by remember { mutableStateOf<((String?) -> Unit)?>(null) }
    var selectedPaymentType by remember { mutableStateOf("Semua Tipe Pembayaran") }
    var selectedCustomer by remember { mutableStateOf<id.my.matahati.pos.model.Customer?>(null) }
    var showCustomerPanel by remember { mutableStateOf(false) }
    var showAddCustomerPanel by remember { mutableStateOf(false) }
    var customerToEdit by remember { mutableStateOf<id.my.matahati.pos.model.Customer?>(null) }
    var showEditCustomerPanel by remember { mutableStateOf(false) }
    var selectedVoucher by remember { mutableStateOf<id.my.matahati.pos.model.Voucher?>(null) }
    // Reward loyalty yang ditebus di keranjang (satu elemen = satu unit tebusan). Poin baru terpotong saat transaksi tersimpan.
    val redeemedRewards = remember { mutableStateListOf<id.my.matahati.pos.model.RedeemedReward>() }
    var editingRedeemedIndex by remember { mutableStateOf<Int?>(null) }
    var showTebusPointDialog by remember { mutableStateOf(false) }
    var manualDiscountInput by remember { mutableStateOf("") }
    var showPdfConfirmDialog by remember { mutableStateOf(false) }
    
    val cartItems = remember { mutableStateListOf<CartItem>() }

    // Simpan otomatis keranjang di perangkat, lalu pulihkan saat aplikasi dibuka lagi (mis. setelah force close).
    val currentOutletId by androidx.compose.runtime.rememberUpdatedState(activeNidOutlet)
    LaunchedEffect(Unit) {
        val saved = CartAutoSave.load(context)
        if (saved != null && cartItems.isEmpty() && saved.outletId == currentOutletId) {
            cartItems.addAll(saved.items)
            orderType = saved.orderType
            viewModel.selectedTable = saved.tableName
            viewModel.visitorCount = saved.visitorCount
            orderNote = saved.orderNote
            orderRemark = saved.orderRemark
            selectedCustomer = saved.customer
            selectedVoucher = saved.voucher
            manualDiscountInput = saved.manualDiscount
            viewModel.isManualTaxExempt = saved.isTaxExempt
            viewModel.shippingCost = saved.shippingCost
            viewModel.shippingCourier = saved.shippingCourier
            viewModel.currentDraftId = saved.draftId
            viewModel.savedDraftDpAmount = saved.draftDpAmount
            viewModel.savedDraftPaymentId = saved.draftPaymentId
            viewModel.savedDraftPaymentDualId = saved.draftPaymentDualId
            android.widget.Toast.makeText(context, "Keranjang sebelumnya dipulihkan", android.widget.Toast.LENGTH_SHORT).show()
        }

        // Transaksi yang sudah berhasil tidak boleh dipulihkan, walau keranjangnya belum dikosongkan.
        var isSubmitted = false
        snapshotFlow {
            if (viewModel.showSuccessDialog || viewModel.transactionSuccessMessage != null) isSubmitted = true
            if (cartItems.isEmpty()) isSubmitted = false
            if (cartItems.isEmpty() || isSubmitted) {
                null
            } else {
                CartSnapshot(
                    outletId = currentOutletId,
                    items = cartItems.toList(),
                    orderType = orderType,
                    tableName = viewModel.selectedTable,
                    visitorCount = viewModel.visitorCount,
                    orderNote = orderNote,
                    orderRemark = orderRemark,
                    customer = selectedCustomer,
                    voucher = selectedVoucher,
                    manualDiscount = manualDiscountInput,
                    isTaxExempt = viewModel.isManualTaxExempt,
                    shippingCost = viewModel.shippingCost,
                    shippingCourier = viewModel.shippingCourier,
                    draftId = viewModel.currentDraftId,
                    draftDpAmount = viewModel.savedDraftDpAmount,
                    draftPaymentId = viewModel.savedDraftPaymentId,
                    draftPaymentDualId = viewModel.savedDraftPaymentDualId
                )
            }
        }.collect { snapshot ->
            if (snapshot == null) CartAutoSave.clear(context) else CartAutoSave.save(context, snapshot)
        }
    }

    // Keranjang dikosongkan = percobaan bayar sebelumnya sudah ditinggalkan. Pesanan berikutnya, walau isinya
    // sama persis, harus memakai client_request_id baru agar tidak dianggap pengulangan oleh backend.
    LaunchedEffect(Unit) {
        snapshotFlow { cartItems.isEmpty() }.collect { isEmpty ->
            if (isEmpty) {
                viewModel.clearClientRequestId()
                viewModel.clearPendingHold()
            }
        }
    }

    val switchOutletAction: (id.my.matahati.pos.model.OutletItem) -> Unit = { targetOutlet ->
        cartItems.clear()
        orderType = ""
        viewModel.selectedTable = ""
        viewModel.visitorCount = 1
        selectedCustomer = null
        selectedVoucher = null
        manualDiscountInput = ""
        orderNote = ""
        orderRemark = ""
        viewModel.currentDraftId = null
        viewModel.resetShipping()
        viewModel.showPaymentScreen = false

        val newOutletIdStr = targetOutlet.id.toString()
        activeNidOutlet = newOutletIdStr
        activeOutletName = targetOutlet.name

        val sharedPrefs = context.getSharedPreferences("pos_prefs", android.content.Context.MODE_PRIVATE)
        sharedPrefs.edit()
            .putString("nid_outlet", newOutletIdStr)
            .putString("outlet_name", targetOutlet.name)
            .apply()

        val outletIdInt = targetOutlet.id
        viewModel.fetchData(newOutletIdStr)
        viewModel.fetchProducts(newOutletIdStr)
        shiftViewModel.checkCurrentShift(newOutletIdStr, context = context, userId = viewModel.selectedServedBy?.nidUser)
        viewModel.fetchHeldOrders(newOutletIdStr)
        viewModel.loadServedByUsers(outletIdInt, currentUserId = userId, currentUserName = userName)
        viewModel.pesananRealtime.syncOnce(newOutletIdStr)
    }

    val selectedCategoryName = categories.find { it.id == selectedCategoryId }?.name ?: "Semua Kategori"

    val orderTypes by viewModel.orderTypes.collectAsState()

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions.entries.all { it.value }
        if (granted) {
            viewModel.openPrinterSelection(printerManager)
        } else {
            viewModel.printerError = "Izin Bluetooth diperlukan untuk menghubungkan printer."
        }
    }

    val runWithBluetoothPermission: (() -> Unit) -> Unit = { onPermissionGranted ->
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            val permissions = arrayOf(
                android.Manifest.permission.BLUETOOTH_CONNECT,
                android.Manifest.permission.BLUETOOTH_SCAN
            )
            val allGranted = permissions.all {
                ContextCompat.checkSelfPermission(context, it) == android.content.pm.PackageManager.PERMISSION_GRANTED
            }
            if (allGranted) {
                onPermissionGranted()
            } else {
                permissionLauncher.launch(permissions)
            }
        } else {
            onPermissionGranted()
        }
    }

    LaunchedEffect(userOutlets) {
        if (userOutlets.isNotEmpty()) {
            viewModel.loadTransactionCategoryFromPrefs(context, userOutlets)
        }
    }

    fun checkAndPrint(data: id.my.matahati.pos.model.TransactionData) {
        runWithBluetoothPermission {
            if (viewModel.selectedPrinterAddress == null) {
                viewModel.openPrinterSelection(printerManager)
            } else {
                viewModel.printReceipt(context, data, userName, outletName)
            }
        }
    }

    val autoFinishCheckout: () -> Unit = {
        cartItems.clear()
        orderType = ""
        viewModel.selectedTable = ""
        viewModel.visitorCount = 1
        selectedCustomer = null
        selectedVoucher = null
        manualDiscountInput = ""
        orderNote = ""
        orderRemark = ""
        viewModel.currentDraftId = null
        viewModel.resetShipping()
        viewModel.showPaymentScreen = false
    }

    val triggerCheckout: () -> Unit = {
        val isReservation = orderType.uppercase() == "RESERVATION" || orderType.uppercase() == "RESERVASI"
        if (cartItems.isNotEmpty() || isReservation) {
            if (shiftViewModel.currentShift == null && shiftViewModel.shiftCheckFailed) {
                validationWarningMessage = "Status shift belum bisa dicek. Periksa WiFi, tunggu sebentar, lalu coba lagi."
                shiftViewModel.checkCurrentShift(activeNidOutlet, context = context)
            } else if (shiftViewModel.currentShift == null) {
                validationWarningMessage = "zKasir belum memulai shift. Buka shift sekarang dengan kas awal 0?"
            } else {
                val prefs = context.getSharedPreferences("pos_prefs", android.content.Context.MODE_PRIVATE)
                val isConfirmEnabled = prefs.getBoolean("confirm_order_before_payment", false)
                if (isConfirmEnabled) {
                    viewModel.showCashierConfirmDialog = true
                } else {
                    viewModel.showPaymentScreen = true
                }
            }
        } else {
            validationWarningMessage = "Keranjang belanja masih kosong"
        }
    }

    val switchOperator: (id.my.matahati.pos.model.PosUser) -> Unit = { user ->
        // Operator lama harus dibaca sebelum selectedServedBy diganti.
        shiftViewModel.requestOperatorSwitch(
            outletId = activeNidOutlet,
            oldUserId = viewModel.selectedServedBy?.nidUser,
            newUserId = user.nidUser
        ) {
            viewModel.selectedServedBy = user
            shiftViewModel.activeUserId = user.nidUser
            context.getSharedPreferences("pos_prefs", android.content.Context.MODE_PRIVATE).edit()
                .putString("user_name", user.name)
                .putString("user_id", user.nidUser.toString())
                .apply()
            viewModel.fetchData(activeNidOutlet)
            viewModel.fetchProducts(activeNidOutlet)
            viewModel.fetchHeldOrders(activeNidOutlet)
            shiftViewModel.checkCurrentShift(activeNidOutlet, context, userId = user.nidUser)
            shiftViewModel.fetchShiftHistory(activeNidOutlet, date = selectedStartDate, context = context, userId = user.nidUser)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.loadOrderTypes(activeNidOutlet?.toIntOrNull())
        viewModel.loadPrinterSettings(context)
    }

    LaunchedEffect(activeNidOutlet, userId, userName) {
        val outletId = activeNidOutlet?.toIntOrNull() ?: 1
        viewModel.loadOrderTypes(outletId)
        viewModel.fetchData(activeNidOutlet)
        viewModel.loadServedByUsers(outletId, currentUserId = userId, currentUserName = userName)
        viewModel.fetchHeldOrders(activeNidOutlet)
        viewModel.pesananRealtime.syncOnce(activeNidOutlet)
        shiftViewModel.checkCurrentShift(activeNidOutlet, context = context, userId = viewModel.selectedServedBy?.nidUser)
    }

    LaunchedEffect(selectedCustomer?.id, activeNidOutlet) {
        viewModel.fetchProducts(activeNidOutlet, selectedCustomer?.id)
    }

    // Selalu segarkan daftar gantungan saat dialog dibuka agar tidak tergantung fetch lama.
    LaunchedEffect(viewModel.showHeldOrdersDialog) {
        if (viewModel.showHeldOrdersDialog) viewModel.fetchHeldOrders(activeNidOutlet)
    }

    LaunchedEffect(allProducts.toList(), selectedCustomer?.id, orderType) {
        if (cartItems.isNotEmpty() && allProducts.isNotEmpty()) {
            for (i in cartItems.indices) {
                val currentCartItem = cartItems[i]
                val matchingProduct = allProducts.find { it.id == currentCartItem.product.id }
                if (matchingProduct != null) {
                    val deliveryPrice = if (matchingProduct.isFoodDeliveryOrderType(orderType)) {
                        matchingProduct.getPriceForOrderType(orderType)
                    } else null
                    if (currentCartItem.product != matchingProduct || currentCartItem.customDeliveryPrice != deliveryPrice) {
                        cartItems[i] = currentCartItem.copy(
                            product = matchingProduct,
                            customDeliveryPrice = deliveryPrice
                        )
                    }
                }
            }
        }
    }

    LaunchedEffect(viewModel.paymentMethods.toList(), activeNidOutlet) {
        if (selectedPaymentType != "Semua Tipe Pembayaran" && !selectedPaymentType.equals("all", ignoreCase = true)) {
            val exists = viewModel.paymentMethods.any { it.name.equals(selectedPaymentType, ignoreCase = true) }
            if (!exists) {
                selectedPaymentType = "Semua Tipe Pembayaran"
            }
        }
    }

    // Dinaikkan oleh tombol muat ulang: ambil lagi riwayat dengan filter yang sedang aktif.
    var historyRefreshTick by remember { mutableStateOf(0) }

    LaunchedEffect(currentScreen, transaksiSearchQuery, selectedStartDate, selectedEndDate, selectedPaymentType, activeNidOutlet, viewModel.activeTransactionCategory, historyRefreshTick) {
        if (currentScreen == "transaksi") {
            val selectedPaymentMethod = viewModel.paymentMethods.find { 
                it.name.equals(selectedPaymentType, ignoreCase = true) 
            }
            val paymentId = if (selectedPaymentType == "Semua Tipe Pembayaran" || selectedPaymentType.equals("all", ignoreCase = true)) {
                null
            } else {
                selectedPaymentMethod?.id
            }

            viewModel.fetchTransactionHistory(
                startDate = selectedStartDate,
                endDate = selectedEndDate,
                search = transaksiSearchQuery.ifBlank { null },
                nidOutlet = activeNidOutlet,
                nidPayment = paymentId,
                category = viewModel.activeTransactionCategory
            )
        }
    }

    // Hitung ulang harga semua item keranjang sesuai tipe order, memakai data produk terbaru.
    val applyOrderTypeToCart: (String) -> Unit = { type ->
        val isOnline = viewModel.isOnlineOrDeliveryOrderType(type)
        for (i in cartItems.indices) {
            val item = cartItems[i]
            val product = allProducts.find { it.id == item.product.id } ?: item.product
            val deliveryPrice = if (product.isFoodDeliveryOrderType(type)) product.getPriceForOrderType(type) else null
            cartItems[i] = item.copy(
                product = product,
                isOnlineOrder = isOnline,
                orderType = type,
                customDeliveryPrice = deliveryPrice
            )
        }
    }

    // Untuk tipe order yang diubah di luar dialog (misalnya membuka gantungan).
    LaunchedEffect(orderType) {
        applyOrderTypeToCart(orderType)
    }

    // Cart Helper Functions
    val onAddToCart: (Product) -> Unit = { product ->
        val isTrackStock = product.isTrackStock
        if (isTrackStock && product.stock <= 0) {
            android.widget.Toast.makeText(context, "Stok produk ini sedang kosong!", android.widget.Toast.LENGTH_SHORT).show()
        } else {
            val isOnline = viewModel.isOnlineOrDeliveryOrderType(orderType)
            val deliveryPrice = if (product.isFoodDeliveryOrderType(orderType)) product.getPriceForOrderType(orderType) else null
            // Produk yang sama selalu masuk sebagai baris baru (bukan menambah qty baris lama).
            val totalInCart = cartItems.filter { it.product.id == product.id }.sumOf { it.quantity }
            var targetItem: CartItem? = null
            if (isTrackStock && totalInCart + 1 > product.stock) {
                android.widget.Toast.makeText(context, "Stok tidak mencukupi. Sisa stok: ${product.stock}", android.widget.Toast.LENGTH_SHORT).show()
            } else {
                targetItem = CartItem(
                    product = product,
                    quantity = 1,
                    isOnlineOrder = isOnline,
                    customDeliveryPrice = deliveryPrice,
                    orderType = orderType
                )
                cartItems.add(targetItem)
            }

            // Otomatis buka detail item (tablet dan phone)
            if (targetItem != null) {
                selectedCartItem = targetItem
                showEditDialog = true
            }
        }
    }

    val onIncreaseQuantity: (CartItem) -> Unit = { item ->
        val index = cartItems.indexOfFirst { it.lineId == item.lineId }
        if (index >= 0) {
            val currentItem = cartItems[index]
            val isTrackStock = currentItem.product.isTrackStock
            val totalInCart = cartItems.filter { it.product.id == currentItem.product.id }.sumOf { it.quantity }
            if (isTrackStock && totalInCart + 1 > currentItem.product.stock) {
                android.widget.Toast.makeText(context, "Stok tidak mencukupi. Sisa stok: ${currentItem.product.stock}", android.widget.Toast.LENGTH_SHORT).show()
            } else {
                cartItems[index] = item.copy(quantity = item.quantity + 1)
            }
        }
    }

    val onDecreaseQuantity: (CartItem) -> Unit = { item ->
        val index = cartItems.indexOfFirst { it.lineId == item.lineId }
        if (index >= 0) {
            val currentItem = cartItems[index]
            if (currentItem.quantity > 1) {
                val newQty = currentItem.quantity - 1
                cartItems[index] = currentItem.copy(
                    quantity = newQty,
                    sentQuantity = currentItem.sentQuantity.coerceAtMost(newQty)
                )
            } else {
                cartItems.removeAt(index)
            }
        }
    }

    val onUpdateCartItem: (String, Int, String, Boolean) -> Unit = { lineId, newQty, newNote, newTakeAway ->
        val index = cartItems.indexOfFirst { it.lineId == lineId }
        if (index >= 0) {
            val currentItem = cartItems[index]
            val isTrackStock = currentItem.product.isTrackStock
            val otherQty = cartItems.filter { it.lineId != lineId && it.product.id == currentItem.product.id }.sumOf { it.quantity }
            if (isTrackStock && otherQty + newQty > currentItem.product.stock) {
                android.widget.Toast.makeText(context, "Stok tidak mencukupi. Sisa stok: ${currentItem.product.stock}", android.widget.Toast.LENGTH_SHORT).show()
            } else {
                cartItems[index] = currentItem.copy(
                    quantity = newQty,
                    note = newNote,
                    isTakeAway = newTakeAway,
                    sentQuantity = currentItem.sentQuantity.coerceAtMost(newQty)
                )
            }
        }
    }

    val onRemoveCartItem: (String) -> Unit = { lineId ->
        val index = cartItems.indexOfFirst { it.lineId == lineId }
        if (index >= 0) {
            cartItems.removeAt(index)
        }
    }

    // Filtered Products Calculation
    val filteredProducts by remember {
        derivedStateOf {
            allProducts.filter { product ->
                val matchesCategory = isProductMatchingCategory(product, selectedCategoryId, categories)
                val matchesSearch = product.name.contains(searchQuery, ignoreCase = true)
                val matchesOrderType = product.isAvailableForOrderType(orderType)
                matchesCategory && matchesSearch && matchesOrderType
            }
        }
    }

    // Filtered Transactions Calculation
    val filteredTransactions by remember {
        derivedStateOf {
            if (selectedPaymentType == "Semua Tipe Pembayaran" || selectedPaymentType.equals("all", ignoreCase = true) || selectedPaymentType.isBlank()) {
                viewModel.transactionHistory
            } else {
                val matchingMethod = viewModel.paymentMethods.find { it.name.equals(selectedPaymentType, ignoreCase = true) }
                viewModel.transactionHistory.filter { trx ->
                    val matchesId = matchingMethod != null && trx.nidPayment == matchingMethod.id
                    val matchesName = trx.payment?.cname?.equals(selectedPaymentType, ignoreCase = true) == true
                    matchesId || matchesName
                }
            }
        }
    }

    // Cart Total Calculation
    val cartSubtotal by remember {
        derivedStateOf { cartItems.sumOf { it.totalPrice } }
    }

    // Diskon voucher + manual (dikirim ke server sebagai ndiscount; diskon reward dihitung server).
    val baseDiscountAmount by remember {
        derivedStateOf {
            val voucherDiscount = selectedVoucher?.let { voucher ->
                val isCustTypeEligible = voucher.isEligibleForCustomer(selectedCustomer)

                val eligibleSubtotal = if (!voucher.isAllProductsCategoriesAndCombos()) {
                    cartItems.filter { item ->
                        voucher.isEligibleForItem(item.product.categoryId, item.product.id)
                    }.sumOf { it.totalPrice }
                } else if (!voucher.productGroup.isNullOrBlank()) {
                    val groupFilter = voucher.productGroup.trim().uppercase()
                    cartItems.filter { item ->
                        val catName = (categories.find { it.id == item.product.categoryId }?.name
                            ?: item.product.category?.name
                            ?: "").trim().uppercase()

                        when {
                            groupFilter.contains("MINUMAN") || groupFilter.contains("DRINK") || groupFilter.contains("BEVERAGE") || groupFilter.contains("BAR") -> {
                                id.my.matahati.pos.model.Product.isDrinkCategory(item.product.categoryId) ||
                                        catName.contains("MINUM") || catName.contains("DRINK") || catName.contains("BAR")
                            }
                            else -> {
                                !id.my.matahati.pos.model.Product.isDrinkCategory(item.product.categoryId) &&
                                        !catName.contains("MINUM") && !catName.contains("DRINK") && !catName.contains("BAR")
                            }
                        }
                    }.sumOf { it.totalPrice }
                } else {
                    cartSubtotal
                }

                if (isCustTypeEligible && eligibleSubtotal > 0 && eligibleSubtotal >= voucher.minSpend) {
                    if (voucher.discountPercent > 0.0) {
                        val calcDisc = eligibleSubtotal * (voucher.discountPercent / 100.0)
                        if (voucher.maxDiscountAmount > 0.0) {
                            minOf(calcDisc, voucher.maxDiscountAmount)
                        } else {
                            calcDisc
                        }
                    } else if (voucher.discountAmount > 0.0) {
                        minOf(voucher.discountAmount, eligibleSubtotal)
                    } else {
                        0.0
                    }
                } else {
                    0.0
                }
            } ?: 0.0

            val manualDiscount = parseManualDiscount(manualDiscountInput, cartSubtotal)
            voucherDiscount + manualDiscount
        }
    }

    // Diskon reward dihitung setelah voucher dan diskon manual, sama dengan perhitungan backend.
    val rewardDiscountAmount by remember {
        derivedStateOf {
            id.my.matahati.pos.model.LoyaltyCalculator.discountFor(
                redeemedRewards.expanded(),
                cartSubtotal - baseDiscountAmount
            )
        }
    }

    // Total diskon untuk pratinjau pajak/total dan struk cek.
    val discountAmount by remember {
        derivedStateOf { baseDiscountAmount + rewardDiscountAmount }
    }

    // Saldo poin berubah saat pelanggan atau outlet berganti: bersihkan tebusan lama lalu muat ulang dari server.
    LaunchedEffect(selectedCustomer?.id, activeNidOutlet) {
        redeemedRewards.clear()
        viewModel.resetLoyaltyClientRef()
        viewModel.fetchLoyaltyRewards(activeNidOutlet, selectedCustomer?.id)
    }

    // Nama pelanggan di header keranjang beserta saldo poin, mis. "Deny Susilo (536 pts)".
    val customerHeaderLabel = selectedCustomer?.name?.let { name ->
        val balance = viewModel.loyaltyBalance
        if (balance != null) {
            val formatter = java.text.NumberFormat.getNumberInstance(java.util.Locale.forLanguageTag("id-ID"))
            formatter.maximumFractionDigits = 2
            "$name (${formatter.format(balance)} pts)"
        } else {
            name
        }
    } ?: ""

    // Item tebusan diedit lewat panel edit item yang sama dengan item biasa (qty = jumlah unit tebusan, catatan, hapus).
    val openRedeemedEditor: (Int) -> Unit = { index ->
        redeemedRewards.getOrNull(index)?.let { entry ->
            val reward = entry.reward
            val productId = reward.productId?.toString().orEmpty()
            val product = viewModel.products.find { it.id == productId }
                ?: Product(
                    id = productId,
                    name = reward.productName ?: reward.name,
                    price = 0.0,
                    categoryId = "1",
                    stock = 0,
                    ftrackStock = false
                )
            selectedCartItem = CartItem(
                product = product,
                quantity = entry.units,
                note = entry.note,
                customDeliveryPrice = 0.0
            )
            editingRedeemedIndex = index
            showEditDialog = true
        }
    }

    // Batas jumlah unit untuk tebusan yang sedang diedit: sisa poin menentukan berapa unit lagi yang bisa ditambah.
    val editingRedeemedMaxUnits: Int? = editingRedeemedIndex?.let { index ->
        redeemedRewards.getOrNull(index)?.let { entry ->
            val otherPoints = redeemedRewards.filterIndexed { i, _ -> i != index }.expanded().sumOf { it.pointRequired }
            val available = (viewModel.loyaltyBalance ?: 0.0) - otherPoints
            if (entry.reward.pointRequired <= 0.0) {
                Int.MAX_VALUE
            } else {
                kotlin.math.floor((available + 0.0001) / entry.reward.pointRequired).toInt().coerceAtLeast(entry.units.coerceAtMost(1))
            }
        }
    }

    // Checkout berhasil: tebusan sudah tercatat di server, kosongkan dari keranjang.
    LaunchedEffect(viewModel.checkoutSuccessCount) {
        if (viewModel.checkoutSuccessCount > 0) {
            redeemedRewards.clear()
        }
    }

    LaunchedEffect(selectedCustomer?.id, selectedCustomer?.nidType, cartItems.size, cartSubtotal) {
        selectedVoucher?.let { voucher ->
            val isCustTypeEligible = voucher.isEligibleForCustomer(selectedCustomer)
            val eligibleSubtotal = if (!voucher.isAllProductsCategoriesAndCombos()) {
                cartItems.filter { item ->
                    voucher.isEligibleForItem(item.product.categoryId, item.product.id)
                }.sumOf { it.totalPrice }
            } else {
                cartSubtotal
            }
            if (!isCustTypeEligible || eligibleSubtotal <= 0 || eligibleSubtotal < voucher.minSpend) {
                selectedVoucher = null
            }
        }
    }

    val taxCalculationResult by remember {
        derivedStateOf {
            id.my.matahati.pos.model.TaxCalculator.calculateTax(
                transactionCategory = if (viewModel.isOnlineOrDeliveryOrderType(orderType)) "ONLINE" else viewModel.activeTransactionCategory,
                orderType = orderType,
                subtotal = cartSubtotal,
                discount = discountAmount,
                offlineSetting = viewModel.offlineTaxSetting,
                onlineSetting = viewModel.onlineTaxSetting,
                isManualTaxExempt = viewModel.isManualTaxExempt,
                shippingCost = viewModel.shippingCost
            )
        }
    }

    val cartGrandTotal by remember {
        derivedStateOf { taxCalculationResult.grandTotal }
    }

    // ===== Ongkos Kirim =====
    var showShippingPanel by remember { mutableStateOf(false) }
    // Hanya keranjang yang belum PAID/COMPLETED yang ada di layar ini (draft atau baru),
    // sehingga ongkir selalu masih boleh diubah di sini.
    val openShipping: () -> Unit = {
        val customerId = selectedCustomer?.id
        if (customerId == null) {
            android.widget.Toast.makeText(context, "Pilih pelanggan terlebih dahulu", android.widget.Toast.LENGTH_SHORT).show()
        } else {
            viewModel.clearShippingError()
            viewModel.loadCustomerForShipping(customerId)
            showShippingPanel = true
        }
    }
    // Ongkir hanya berlaku bila ada pelanggan: reset saat pelanggan dilepas.
    var previousCustomerId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(selectedCustomer?.id) {
        if (previousCustomerId != null && selectedCustomer == null) viewModel.resetShipping()
        previousCustomerId = selectedCustomer?.id
    }

    // Tombol back Android di halaman Pesanan Real-Time kembali ke kasir, bukan keluar aplikasi
    androidx.activity.compose.BackHandler(enabled = currentScreen == "pesanan_realtime") {
        currentScreen = "pos"
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // Phone landscape (lebar >= 600 tapi tinggi pendek) tetap dianggap phone
        val isTablet = maxWidth >= 600.dp && maxHeight >= 480.dp

        LaunchedEffect(viewModel.transactionHistory.size, filteredTransactions.size, isTablet, currentScreen) {
            if (isTablet && currentScreen == "transaksi" && filteredTransactions.isNotEmpty()) {
                // Pakai data terbaru untuk transaksi yang sedang dipilih.
                selectedHistoryTransaction = filteredTransactions.firstOrNull { it.id == selectedHistoryTransaction?.id }
                    ?: filteredTransactions.first()
            }
        }

        val switchOutletAction: (id.my.matahati.pos.model.OutletItem) -> Unit = { targetOutlet ->
            cartItems.clear()
            orderType = ""
            viewModel.selectedTable = ""
            viewModel.visitorCount = 1
            selectedCustomer = null
            selectedVoucher = null
            manualDiscountInput = ""
            orderNote = ""
            orderRemark = ""
            viewModel.currentDraftId = null
            viewModel.resetShipping()
            viewModel.showPaymentScreen = false

            val newOutletIdStr = targetOutlet.id.toString()
            activeNidOutlet = newOutletIdStr
            activeOutletName = targetOutlet.name

            val sharedPrefs = context.getSharedPreferences("pos_prefs", android.content.Context.MODE_PRIVATE)
            sharedPrefs.edit()
                .putString("nid_outlet", newOutletIdStr)
                .putString("outlet_name", targetOutlet.name)
                .apply()

            val outletIdInt = targetOutlet.id
            viewModel.fetchData(newOutletIdStr)
            viewModel.fetchProducts(newOutletIdStr)
            shiftViewModel.checkCurrentShift(newOutletIdStr, context = context, userId = viewModel.selectedServedBy?.nidUser)
            viewModel.fetchHeldOrders(newOutletIdStr)
            viewModel.loadServedByUsers(outletIdInt, currentUserId = userId, currentUserName = userName)
            viewModel.pesananRealtime.syncOnce(newOutletIdStr)
        }

        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                SidebarDrawer(
                    userName = viewModel.selectedServedBy?.name ?: userName,
                    roleOwner = roleOwner,
                    roleCashier = roleCashier,
                    roleCaptain = roleCaptain,
                    currentScreen = currentScreen,
                    onNavigateToPos = {
                        currentScreen = "pos"
                        coroutineScope.launch { drawerState.close() }
                    },
                    onNavigateToTransaksi = {
                        currentScreen = "transaksi"
                        coroutineScope.launch { drawerState.close() }
                    },
                    onNavigateToShift = {
                        currentScreen = "shift"
                        coroutineScope.launch { drawerState.close() }
                    },
                    onNavigateToLaporan = {
                        currentScreen = "laporan"
                        coroutineScope.launch { drawerState.close() }
                    },
                    onNavigateToPengaturan = {
                        currentScreen = "pengaturan"
                        coroutineScope.launch { drawerState.close() }
                    },
                    onNavigateToGantiOperator = {
                        viewModel.showServedByDialog = true
                        coroutineScope.launch { drawerState.close() }
                    },
                    onLogout = onLogout,
                    outletName = activeOutletName,
                    activeOutletId = activeNidOutlet,
                    outlets = userOutlets,
                    onSelectOutlet = { targetOutlet ->
                        coroutineScope.launch { drawerState.close() }
                        if (cartItems.isNotEmpty()) {
                            pendingOutletToSwitch = targetOutlet
                            showSwitchOutletConfirmDialog = true
                        } else {
                            switchOutletAction(targetOutlet)
                        }
                    }
                )
            }
        ) {
            Scaffold(
                topBar = {
                    if (currentScreen == "pos") {
                        if (isTablet) {
                            OlseraHeaderBar(
                                selectedOrderType = orderType,
                                onInAwayClick = { showOrderTypeDialog = true },
                                selectedTable = viewModel.selectedTable,
                                onTableClick = {
                                    viewModel.fetchRestoTables(activeNidOutlet)
                                    showTableInputDialog = true
                                },
                                onPesananClick = { currentScreen = "pesanan_realtime" },
                                hasActivePesanan = viewModel.pesananRealtime.activeOrders.isNotEmpty(),
                                remark = orderRemark,
                                onRemarkClick = { showOrderRemarkDialog = true },
                                selectedRightTab = selectedRightTab,
                                onRightTabSelected = { selectedRightTab = it },
                                heldOrdersCount = viewModel.heldOrders.size,
                                onHeldOrdersClick = { viewModel.showHeldOrdersDialog = true },
                                transactionCategory = viewModel.activeTransactionCategory,
                                onMenuClick = {
                                    coroutineScope.launch {
                                        if (drawerState.isClosed) drawerState.open() else drawerState.close()
                                    }
                                }
                            )
                        }
                    } else if (currentScreen == "transaksi") {
                        TransaksiHeaderBar(
                            currentDate = selectedDateRange,
                            onDateClick = { showDateFilterDialog = true },
                            transactionCategory = viewModel.activeTransactionCategory,
                            onMenuClick = {
                                coroutineScope.launch {
                                    if (drawerState.isClosed) drawerState.open() else drawerState.close()
                                }
                            }
                        )
                    } else if (currentScreen == "pengaturan") {
                        PengaturanHeaderBar(
                            onMenuClick = {
                                coroutineScope.launch {
                                    if (drawerState.isClosed) drawerState.open() else drawerState.close()
                                }
                            }
                        )
                    }
                },
                modifier = Modifier.fillMaxSize()
            ) { innerPadding ->
                AnimatedContent(
                    targetState = currentScreen,
                    transitionSpec = {
                        if (targetState == "transaksi_detail" || targetState == "ringkasan_penjualan_produk" || targetState == "rekap_penjualan" || targetState == "pesanan_realtime") {
                            slideInHorizontally(initialOffsetX = { it }) + fadeIn() togetherWith
                            slideOutHorizontally(targetOffsetX = { -it / 2 }) + fadeOut()
                        } else if (initialState == "transaksi_detail" || initialState == "ringkasan_penjualan_produk" || initialState == "rekap_penjualan" || initialState == "pesanan_realtime") {
                            slideInHorizontally(initialOffsetX = { -it / 2 }) + fadeIn() togetherWith
                            slideOutHorizontally(targetOffsetX = { it }) + fadeOut()
                        } else {
                            fadeIn() togetherWith fadeOut()
                        }
                    },
                    label = "screen_transition"
                ) { targetScreen ->
                    Box(modifier = Modifier.fillMaxSize()) {
                        when (targetScreen) {
                            "transaksi" -> {
                                if (isTablet) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(innerPadding)
                                            .background(Color.White)
                                    ) {
                                        // LEFT PANEL
                                        Column(
                                            modifier = Modifier
                                                .weight(0.50f)
                                                .fillMaxHeight()
                                        ) {

                                            // Header Left Panel
                                            TransactionHistoryHeader(
                                                searchQuery = transaksiSearchQuery,
                                                onSearchQueryChange = { transaksiSearchQuery = it },
                                                selectedPaymentType = selectedPaymentType,
                                                onPaymentTypeClick = { showPaymentTypeDialog = true },
                                                onRefreshClick = { historyRefreshTick++ },
                                                isRefreshing = viewModel.isHistoryLoading
                                            )

                                            // Transaction History List
                                            TransactionHistoryList(
                                                transactions = filteredTransactions,
                                                isLoading = viewModel.isHistoryLoading,
                                                loadFailed = viewModel.historyLoadFailed,
                                                onRetry = { historyRefreshTick++ },
                                                selectedTransactionId = selectedHistoryTransaction?.id,
                                                onTransactionClick = {
                                                    selectedHistoryTransaction = it
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .weight(1f)
                                            )
                                        }

                                        VerticalDivider(color = DividerDefaults.color.copy(alpha = 0.5f))

                                        // Right Pane: Selected Transaction Detail (50% Width)
                                        Box(
                                            modifier = Modifier
                                                .weight(0.50f)
                                                .fillMaxHeight()
                                                .background(Color.White)
                                        ) {
                                            if (selectedHistoryTransaction != null) {
                                                TransactionDetailScreen(
                                                    transaction = selectedHistoryTransaction!!,
                                                    showBackButton = false,
                                                    isTablet = true,
                                                    onSendToKitchen = {
                                                        viewModel.openKitchenPrintDialogFromHistory(context, selectedHistoryTransaction!!)
                                                    },
                                                    onPrintReceipt = {
                                                        viewModel.openReceiptDialogFromHistory(context, selectedHistoryTransaction!!, userName, outletName)
                                                    },
                                                    onVoidRefundClick = {
                                                        showVoidRefundDialog = true
                                                    },
                                                    onItemVoidRefundClick = { item ->
                                                        targetItemForVoidRefund = item
                                                        showItemVoidRefundDialog = true
                                                    },
                                                    onSettlePaymentClick = {
                                                        showSettlePaymentDialog = true
                                                    },
                                                    modifier = Modifier.fillMaxSize(),
                                                    products = viewModel.products
                                                )
                                            } else {
                                                Column(modifier = Modifier.fillMaxSize()) {
                                                    Surface(
                                                        color = AppPrimaryColor,
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(56.dp)
                                                                .padding(horizontal = 16.dp),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(
                                                                text = "Detail Transaksi",
                                                                color = Color.White,
                                                                fontSize = 18.sp,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                        }
                                                    }
                                                    Box(
                                                        modifier = Modifier.fillMaxSize(),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text("Pilih transaksi untuk melihat detail", color = Color.Gray)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(innerPadding)
                                            .background(Color.White)
                                    ) {
                                        TransactionHistoryHeader(
                                            searchQuery = transaksiSearchQuery,
                                            onSearchQueryChange = { transaksiSearchQuery = it },
                                            selectedPaymentType = selectedPaymentType,
                                            onPaymentTypeClick = { showPaymentTypeDialog = true },
                                            onRefreshClick = { historyRefreshTick++ },
                                            isRefreshing = viewModel.isHistoryLoading
                                        )

                                        TransactionHistoryList(
                                            transactions = filteredTransactions,
                                            isLoading = viewModel.isHistoryLoading,
                                            loadFailed = viewModel.historyLoadFailed,
                                            onRetry = { historyRefreshTick++ },
                                            selectedTransactionId = selectedHistoryTransaction?.id,
                                            onTransactionClick = { 
                                                selectedHistoryTransaction = it
                                                currentScreen = "transaksi_detail"
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(1f)
                                        )
                                    }
                                }
                            }
                            "transaksi_detail" -> {
                                if (selectedHistoryTransaction != null) {
                                    TransactionDetailScreen(
                                        transaction = selectedHistoryTransaction!!,
                                        onBack = { currentScreen = "transaksi" },
                                        isTablet = false,
                                        onSendToKitchen = {
                                            viewModel.openKitchenPrintDialogFromHistory(context, selectedHistoryTransaction!!)
                                        },
                                        onPrintReceipt = {
                                            viewModel.openReceiptDialogFromHistory(context, selectedHistoryTransaction!!, userName, outletName)
                                        },
                                        onVoidRefundClick = {
                                            showVoidRefundDialog = true
                                        },
                                        onItemVoidRefundClick = { item ->
                                            targetItemForVoidRefund = item
                                            showItemVoidRefundDialog = true
                                        },
                                        onSettlePaymentClick = {
                                            showSettlePaymentDialog = true
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                        products = viewModel.products
                                    )
                                }
                            }
                            "pesanan_realtime" -> {
                                val pesananState = viewModel.pesananRealtime
                                // Polling hanya selama halaman ini terbuka dan aplikasi terlihat di layar.
                                val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
                                LaunchedEffect(activeNidOutlet, lifecycleOwner) {
                                    lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                                        while (true) {
                                            pesananState.refresh(activeNidOutlet)
                                            kotlinx.coroutines.delay(PesananRealtimeState.SCREEN_POLL_INTERVAL_MS)
                                        }
                                    }
                                }
                                LaunchedEffect(Unit) {
                                    pesananState.messages.collect { message ->
                                        android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                }
                                PesananRealtimeScreen(
                                    activeOrders = pesananState.activeOrders,
                                    completedOrders = pesananState.completedOrders,
                                    isLoading = pesananState.isLoading,
                                    isFeatureUnavailable = pesananState.isFeatureUnavailable,
                                    serverClockOffsetMs = pesananState.serverClockOffsetMs,
                                    isItemPending = pesananState::isItemPending,
                                    onBack = { currentScreen = "pos" },
                                    onRefresh = { pesananState.refreshManually(activeNidOutlet) },
                                    onToggleItem = pesananState::toggleItem,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            "shift" -> {
                                id.my.matahati.pos.ui.screen.shift.ShiftScreen(
                                    shiftViewModel = shiftViewModel,
                                    nidOutlet = activeNidOutlet,
                                    userName = viewModel.selectedServedBy?.name ?: userName,
                                    activeServedBy = viewModel.selectedServedBy,
                                    savedOutletName = activeOutletName,
                                    onMenuClick = {
                                        coroutineScope.launch {
                                            if (drawerState.isClosed) drawerState.open() else drawerState.close()
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            "laporan" -> {
                                id.my.matahati.pos.ui.screen.report.ReportScreen(
                                    nidOutlet = activeNidOutlet,
                                    onMenuClick = {
                                        coroutineScope.launch {
                                            if (drawerState.isClosed) drawerState.open() else drawerState.close()
                                        }
                                    },
                                    onNavigateToTransaksi = {
                                        currentScreen = "transaksi"
                                    },
                                    onNavigateToProductSalesSummary = {
                                        currentScreen = "ringkasan_penjualan_produk"
                                    },
                                    onNavigateToDailyRecap = {
                                        currentScreen = "rekap_penjualan"
                                    },
                                    onNavigateToPenutupanPenjualan = {
                                        currentScreen = "penutupan_penjualan"
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            "penutupan_penjualan" -> {
                                id.my.matahati.pos.ui.screen.report.SalesClosureReportScreen(
                                    nidOutlet = activeNidOutlet,
                                    savedOutletName = activeOutletName,
                                    userName = userName,
                                    onBack = {
                                        currentScreen = "laporan"
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            "rekap_penjualan" -> {
                                id.my.matahati.pos.ui.screen.report.DailyRecapScreen(
                                    nidOutlet = activeNidOutlet,
                                    savedOutletName = activeOutletName,
                                    onBack = {
                                        currentScreen = "laporan"
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            "ringkasan_penjualan_produk" -> {
                                id.my.matahati.pos.ui.screen.report.ProductSalesSummaryScreen(
                                    nidOutlet = activeNidOutlet,
                                    savedOutletName = activeOutletName,
                                    onBack = {
                                        currentScreen = "laporan"
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            "pengaturan" -> {
                                id.my.matahati.pos.ui.screen.settings.SettingsScreen(
                                    nidOutlet = activeNidOutlet,
                                    userId = userId,
                                    userName = viewModel.selectedServedBy?.name ?: userName,
                                    activeServedBy = viewModel.selectedServedBy,
                                    onOperatorChanged = switchOperator,
                                    modifier = Modifier.padding(innerPadding)
                                )
                            }
                            else -> {
                                // Default POS Screen
                                viewModel.errorMessage?.let { loadError ->
                                    androidx.compose.material3.AlertDialog(
                                        onDismissRequest = { viewModel.clearErrorMessage() },
                                        title = { androidx.compose.material3.Text("Gagal Memuat Data") },
                                        text = { androidx.compose.material3.Text(loadError) },
                                        confirmButton = {
                                            androidx.compose.material3.TextButton(
                                                onClick = {
                                                    viewModel.clearErrorMessage()
                                                    viewModel.fetchData(activeNidOutlet, selectedCustomer?.id)
                                                    shiftViewModel.checkCurrentShift(activeNidOutlet, context = context)
                                                }
                                            ) { androidx.compose.material3.Text("Muat Ulang") }
                                        },
                                        dismissButton = {
                                            androidx.compose.material3.TextButton(
                                                onClick = { viewModel.clearErrorMessage() }
                                            ) { androidx.compose.material3.Text("Tutup") }
                                        }
                                    )
                                }
                                if (viewModel.isLoading && allProducts.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(innerPadding),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator()
                                    }
                                } else {
                                    if (isTablet) {
                                        // ==========================================
                                        // OLSERA POS TABLET LANDSCAPE SPLIT-PANE
                                        // ==========================================
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(innerPadding)
                                                .background(Color.White)
                                        ) {
                                            // Left Side: Olsera Order & Cart Panel (40% width)
                                            OlseraCartPanel(
                                                cartItems = cartItems,
                                                customers = viewModel.customers,
                                                orderType = orderType,
                                                isSubmitting = viewModel.isSubmitting,
                                                onIncreaseQuantity = onIncreaseQuantity,
                                                onDecreaseQuantity = onDecreaseQuantity,
                                                onItemClick = { item ->
                                                    editingRedeemedIndex = null
                                                    selectedCartItem = item
                                                    showEditDialog = true
                                                },
                                                onDiscountClick = { showDiscountDialog = true },
                                                onRemoveDiscountClick = {
                                                    selectedVoucher = null
                                                    manualDiscountInput = ""
                                                },
                                                onClearCart = { 
                                                    showCancelDialog = true
                                                },
                                                onHoldCart = {
                                                    val isReservation = orderType.uppercase() == "RESERVATION" || orderType.uppercase() == "RESERVASI"
                                                    if (cartItems.isNotEmpty() || isReservation) {
                                                        viewModel.holdCurrentCart(
                                                            cartItems = cartItems,
                                                            orderType = orderType,
                                                            selectedCustomer = selectedCustomer,
                                                            discount = baseDiscountAmount,
                                                            tax = taxCalculationResult.taxAmount,
                                                            nidOutlet = activeNidOutlet,
                                                            selectedPayment = viewModel.paymentMethods.find { it.id == viewModel.savedDraftPaymentId },
                                                            selectedPaymentDual = viewModel.paymentMethods.find { it.id == viewModel.savedDraftPaymentDualId },
                                                            dpAmount = viewModel.savedDraftDpAmount,
                                                            orderNote = orderNote,
                                                            orderRemark = orderRemark,
                                                            isTaxExempt = taxCalculationResult.isTaxExempt,
                                                            onSuccess = {
                                                                cartItems.clear()
                                                                orderType = ""
                                                                viewModel.selectedTable = ""
                                                                viewModel.visitorCount = 1
                                                                selectedCustomer = null
                                                                selectedVoucher = null
                                                                manualDiscountInput = ""
                                                                orderNote = ""
                                                                orderRemark = ""
                                                                viewModel.currentDraftId = null
                                                                viewModel.resetShipping()
                                                                viewModel.savedDraftDpAmount = null
                                                                viewModel.savedDraftPaymentDualId = null
                                                                viewModel.savedDraftPaymentId = null
                                                            }
                                                        )
                                                    }
                                                },
                                                onSendToKitchenClick = {
                                                    viewModel.openKitchenPrintDialog(
                                                        context = context,
                                                        items = cartItems,
                                                        userName = userName,
                                                        outletName = outletName ?: "",
                                                        onAutoFinishCheckout = autoFinishCheckout
                                                    )
                                                },
                                                onCheckPrintClick = {
                                                    if (cartItems.isEmpty()) {
                                                        android.widget.Toast.makeText(context, "Keranjang belanja kosong", android.widget.Toast.LENGTH_SHORT).show()
                                                    } else {
                                                        val activeServedByName = viewModel.selectedServedBy?.name ?: userName
                                                        if (viewModel.isShowPrintPreviewEnabled(context)) {
                                                            viewModel.openCheckPrintDialog()
                                                        } else {
                                                            viewModel.printCheckReceipt(
                                                                context = context,
                                                                cartItems = cartItems,
                                                                orderType = orderType,
                                                                cashierName = activeServedByName,
                                                                customerName = selectedCustomer?.name,
                                                                tableName = viewModel.selectedTable.ifBlank { null },
                                                                discountAmount = discountAmount,
                                                                taxAmount = taxCalculationResult.taxAmount,
                                                                paxCount = 1
                                                            )
                                                        }
                                                    }
                                                },
                                                onCheckoutClick = triggerCheckout,
                                                selectedCustomerName = customerHeaderLabel,
                                                orderRemark = orderRemark,
                                                onCustomerSelected = { customer ->
                                                    selectedCustomer = customer
                                                },
                                                onOpenCustomerPanel = {
                                                    showCustomerPanel = true
                                                },
                                                selectedTable = viewModel.selectedTable,
                                                cashierName = userName,
                                                servedByName = viewModel.selectedServedBy?.name ?: userName,
                                                onServedByClick = { viewModel.showServedByDialog = true },
                                                orderNote = orderNote,
                                                onOrderNoteClick = { showOrderNoteDialog = true },
                                                discountAmount = baseDiscountAmount,
                                                taxAmount = taxCalculationResult.taxAmount,
                                                taxLabel = taxCalculationResult.taxName,
                                                taxPercent = taxCalculationResult.taxPercent,
                                                taxMode = taxCalculationResult.taxMode,
                                                allowManualTaxExempt = viewModel.activeTransactionCategory.equals("OFFLINE", ignoreCase = true) && (viewModel.offlineTaxSetting?.allowManualTaxExempt == true),
                                                isManualTaxExempt = viewModel.isManualTaxExempt,
                                                onManualTaxExemptChange = { viewModel.isManualTaxExempt = it },
                                                grandTotal = cartGrandTotal,
                                                shippingCost = viewModel.shippingCost,
                                                onShippingClick = openShipping,
                                                onRemoveShippingClick = { viewModel.applyShipping(0.0, "") {} },
                                                redeemedRewards = redeemedRewards.toList(),
                                                rewardDiscountAmount = rewardDiscountAmount,
                                                onTebusPointClick = { showTebusPointDialog = true },
                                                onRemoveRedeemedReward = { index ->
                                                    if (index in redeemedRewards.indices) redeemedRewards.removeAt(index)
                                                    viewModel.resetLoyaltyClientRef()
                                                },
                                                onRedeemedRewardClick = openRedeemedEditor,
                                                modifier = Modifier
                                                    .weight(0.40f)
                                                    .fillMaxHeight()
                                            )

                                            VerticalDivider(color = DividerDefaults.color.copy(alpha = 0.5f))

                                            // Right Side: Dynamic Content based on selectedRightTab (Produk, Barcode, Custom)
                                            Column(
                                                modifier = Modifier
                                                    .weight(0.60f)
                                                    .fillMaxHeight()
                                                    .background(AppPrimaryColor),
                                            ) {
                                                when (selectedRightTab) {
                                                    "Produk" -> {
                                                        // Top sub-bar for Search and Category Filter
                                                        Surface(
                                                            color = AppPrimaryColor,
                                                            modifier = Modifier.fillMaxWidth()
                                                        ) {
                                                            Row(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.SpaceBetween
                                                            ) {
                                                                // Search Bar (Left)
                                                                Surface(
                                                                    shape = RoundedCornerShape(20.dp),
                                                                    color = Color.White.copy(alpha = 0.15f),
                                                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                                                                    modifier = Modifier
                                                                        .weight(1f)
                                                                        .height(38.dp)
                                                                ) {
                                                                    Row(
                                                                        modifier = Modifier
                                                                            .fillMaxSize()
                                                                            .padding(horizontal = 12.dp),
                                                                        verticalAlignment = Alignment.CenterVertically
                                                                    ) {
                                                                        Icon(
                                                                            imageVector = Icons.Default.Search,
                                                                            contentDescription = "Cari",
                                                                            tint = Color.White,
                                                                            modifier = Modifier.size(16.dp)
                                                                        )
                                                                        Spacer(modifier = Modifier.width(8.dp))
                                                                        BasicTextField(
                                                                            value = searchQuery,
                                                                            onValueChange = { searchQuery = it },
                                                                            singleLine = true,
                                                                            textStyle = TextStyle(color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                                                                            cursorBrush = SolidColor(Color.White),
                                                                            decorationBox = { innerTextField ->
                                                                                Box(
                                                                                    contentAlignment = Alignment.CenterStart
                                                                                ) {
                                                                                    if (searchQuery.isEmpty()) {
                                                                                        Text(
                                                                                            text = "Cari produk...",
                                                                                            color = Color.White.copy(alpha = 0.6f),
                                                                                            fontSize = 13.sp
                                                                                        )
                                                                                    }
                                                                                    innerTextField()
                                                                                }
                                                                            },
                                                                            modifier = Modifier.weight(1f)
                                                                        )
                                                                        if (searchQuery.isNotEmpty()) {
                                                                            Spacer(modifier = Modifier.width(6.dp))
                                                                            Box(
                                                                                modifier = Modifier
                                                                                    .size(18.dp)
                                                                                    .clip(CircleShape)
                                                                                    .background(Color.White)
                                                                                    .clickable { searchQuery = "" },
                                                                                contentAlignment = Alignment.Center
                                                                            ) {
                                                                                Icon(
                                                                                    imageVector = Icons.Default.Close,
                                                                                    contentDescription = "Hapus Pencarian",
                                                                                    tint = Color(0xFFD32F2F),
                                                                                    modifier = Modifier.size(11.dp)
                                                                                )
                                                                            }
                                                                        }
                                                                    }
                                                                }

                                                                Spacer(modifier = Modifier.width(12.dp))

                                                                // Category Dropdown Filter (Right)
                                                                Box {
                                                                    Surface(
                                                                        shape = RoundedCornerShape(16.dp),
                                                                        color = Color.White.copy(alpha = 0.18f),
                                                                        modifier = Modifier.clickable { isCategoryDropdownExpanded = true }
                                                                    ) {
                                                                        Row(
                                                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                                            verticalAlignment = Alignment.CenterVertically
                                                                        ) {
                                                                            Text(
                                                                                text = selectedCategoryName,
                                                                                color = Color.White,
                                                                                fontSize = 12.sp,
                                                                                fontWeight = FontWeight.SemiBold,
                                                                                maxLines = 1,
                                                                                overflow = TextOverflow.Ellipsis
                                                                            )
                                                                            Spacer(modifier = Modifier.width(4.dp))
                                                                            Icon(
                                                                                imageVector = Icons.Default.ArrowDropDown,
                                                                                contentDescription = "Pilih Kategori",
                                                                                tint = Color.White,
                                                                                modifier = Modifier.size(18.dp)
                                                                            )
                                                                        }
                                                                    }

                                                                    DropdownMenu(
                                                                        expanded = isCategoryDropdownExpanded,
                                                                        onDismissRequest = { isCategoryDropdownExpanded = false }
                                                                    ) {
                                                                        categories.forEach { category ->
                                                                            DropdownMenuItem(
                                                                                text = { Text(category.name) },
                                                                                onClick = {
                                                                                    selectedCategoryId = category.id
                                                                                    isCategoryDropdownExpanded = false
                                                                                }
                                                                            )
                                                                        }
                                                                    }
                                                                }

                                                                // Tombol Muat Ulang
                                                                IconButton(
                                                                    onClick = { viewModel.fetchData(activeNidOutlet, selectedCustomer?.id) },
                                                                    enabled = !viewModel.isLoading,
                                                                    modifier = Modifier.size(36.dp)
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Default.Refresh,
                                                                        contentDescription = "Muat Ulang",
                                                                        tint = if (viewModel.isLoading) Color.White.copy(alpha = 0.4f) else Color.White,
                                                                        modifier = Modifier.size(22.dp)
                                                                    )
                                                                }
                                                            }
                                                        }

                                                        // Product Grid
                                                        OlseraProductGrid(
                                                            products = filteredProducts,
                                                            onAddToCart = onAddToCart,
                                                            columnsCount = 4,
                                                            orderType = orderType,
                                                            isRefreshing = viewModel.isLoading,
                                                            onRefresh = { viewModel.fetchData(activeNidOutlet, selectedCustomer?.id) },
                                                            imageReloadKey = viewModel.imageReloadKey,
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .fillMaxWidth()
                                                        )
                                                    }
                                                    "Barcode" -> {
                                                        BarcodeTabContent(
                                                            products = allProducts,
                                                            onAddToCart = onAddToCart,
                                                            modifier = Modifier.fillMaxSize()
                                                        )
                                                    }
                                                    "Custom" -> {
                                                        CustomDepositTabContent(
                                                            onAddToCart = onAddToCart,
                                                            modifier = Modifier.fillMaxSize()
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                        // ==========================================
                                        // PHONE PORTRAIT LAYOUT (MENU & CART SEPARATED)
                                        // ==========================================
                                        if (!isPhoneCartView) {
                                            // ------------------------------------------
                                            // HALAMAN MENU (PHONE)
                                            // ------------------------------------------
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(Color.White)
                                            ) {
                                                // 1. Header Bar Top: Sidebar Button & Remark + Held Orders (Darker shade)
                                                Surface(
                                                    color = AppPrimaryColor,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .background(Color.Black.copy(alpha = 0.18f))
                                                    ) {
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .statusBarsPadding()
                                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            Row(
                                                                modifier = Modifier.weight(1f),
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                IconButton(
                                                                    onClick = {
                                                                        coroutineScope.launch {
                                                                            if (drawerState.isClosed) drawerState.open() else drawerState.close()
                                                                        }
                                                                    }
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Default.Menu,
                                                                        contentDescription = "Menu",
                                                                        tint = Color.White
                                                                    )
                                                                }

                                                                Spacer(modifier = Modifier.width(4.dp))

                                                                // Remark Button
                                                                Surface(
                                                                    shape = RoundedCornerShape(16.dp),
                                                                    color = Color.White.copy(alpha = 0.2f),
                                                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f)),
                                                                    modifier = Modifier.clickable { showOrderRemarkDialog = true }
                                                                ) {
                                                                    Text(
                                                                        text = if (orderRemark.isNotBlank()) "Remark (${orderRemark.replace('\n', ' ')})" else "Remark",
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis,
                                                                        color = Color.White,
                                                                        fontSize = 12.sp,
                                                                        fontWeight = FontWeight.SemiBold,
                                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                                    )
                                                                }
                                                            }

                                                            // Nama outlet aktif, agar kasir bisa memastikan tidak salah outlet.
                                                            if (!activeOutletName.isNullOrBlank()) {
                                                                Surface(
                                                                    shape = RoundedCornerShape(16.dp),
                                                                    color = Color.White.copy(alpha = 0.2f),
                                                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f)),
                                                                    modifier = Modifier.padding(horizontal = 6.dp)
                                                                ) {
                                                                    Text(
                                                                        text = activeOutletName.orEmpty(),
                                                                        color = Color.White,
                                                                        fontSize = 12.sp,
                                                                        fontWeight = FontWeight.SemiBold,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis,
                                                                        modifier = Modifier
                                                                            .widthIn(max = 180.dp)
                                                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                                                    )
                                                                }
                                                            }

                                                            // Sandwatch / Held Orders Button (Right)
                                                            Box(
                                                                modifier = Modifier
                                                                    .padding(end = 4.dp)
                                                                    .graphicsLayer(clip = false)
                                                            ) {
                                                                IconButton(
                                                                    onClick = { viewModel.showHeldOrdersDialog = true },
                                                                    modifier = Modifier.size(40.dp)
                                                                ) {
                                                                    Box(
                                                                        modifier = Modifier.graphicsLayer(clip = false),
                                                                        contentAlignment = Alignment.TopEnd
                                                                    ) {
                                                                        Icon(
                                                                            painter = painterResource(id = R.drawable.sandwatch2),
                                                                            contentDescription = "Pesanan Menggantung",
                                                                            tint = Color.White,
                                                                            modifier = Modifier.size(20.dp)
                                                                        )
                                                                        if (viewModel.heldOrders.size > 0) {
                                                                            // === BENTUK LINGKARAN MERAH BADGE ===
                                                                            Surface(
                                                                                shape = CircleShape, // Bentuk lingkaran
                                                                                color = Color.Red,   // Warna merah
                                                                                modifier = Modifier
                                                                                    .offset(x = 6.dp, y = (-7).dp) // Posisi offset lingkaran merah
                                                                                    .size(16.dp)                    // Ukuran diameter lingkaran merah
                                                                            ) {
                                                                                Box(
                                                                                    modifier = Modifier
                                                                                        .fillMaxSize(),
                                                                                    contentAlignment = Alignment.Center
                                                                                ) {
                                                                                    // === TEKS ANGKA JUMLAH PESANAN MENGGANTUNG ===
                                                                                    Text(
                                                                                        text = viewModel.heldOrders.size.toString(), // Teks angka
                                                                                        color = Color.White,                         // Warna teks putih
                                                                                        fontSize = 9.sp,                             // Ukuran font angka
                                                                                        fontWeight = FontWeight.Bold,                // Ketebalan font angka
                                                                                        textAlign = TextAlign.Center,
                                                                                        modifier = Modifier
                                                                                                .offset(x = 0.dp, y = (-3).dp)
                                                                                    )
                                                                                }
                                                                            }
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }

                                                // 2. Header Tabs (Produk, Barcode, Custom)
                                                Surface(
                                                    color = AppPrimaryColor,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(44.dp)
                                                            .padding(horizontal = 16.dp),
                                                        verticalAlignment = Alignment.Bottom
                                                    ) {
                                                        RightHeaderTabItem(
                                                            label = "Produk",
                                                            isSelected = selectedRightTab == "Produk",
                                                            onClick = { selectedRightTab = "Produk" },
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        RightHeaderTabItem(
                                                            label = "Barcode",
                                                            isSelected = selectedRightTab == "Barcode",
                                                            onClick = { selectedRightTab = "Barcode" },
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        RightHeaderTabItem(
                                                            label = "Custom",
                                                            isSelected = selectedRightTab == "Custom",
                                                            onClick = { selectedRightTab = "Custom" },
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    }
                                                }

                                                // 3. Sub Bar: Search & Category Dropdown (for Produk tab)
                                                if (selectedRightTab == "Produk") {
                                                    Surface(
                                                        color = AppPrimaryColor,
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            // Search Bar
                                                            Surface(
                                                                shape = RoundedCornerShape(20.dp),
                                                                color = Color.White.copy(alpha = 0.15f),
                                                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                                                                modifier = Modifier
                                                                    .weight(1f)
                                                                    .height(36.dp)
                                                            ) {
                                                                Row(
                                                                    modifier = Modifier
                                                                        .fillMaxSize()
                                                                        .padding(horizontal = 12.dp),
                                                                    verticalAlignment = Alignment.CenterVertically
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Default.Search,
                                                                        contentDescription = "Cari",
                                                                        tint = Color.White,
                                                                        modifier = Modifier.size(16.dp)
                                                                    )
                                                                    Spacer(modifier = Modifier.width(8.dp))
                                                                    BasicTextField(
                                                                        value = searchQuery,
                                                                        onValueChange = { searchQuery = it },
                                                                        singleLine = true,
                                                                        textStyle = TextStyle(color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                                                                        cursorBrush = SolidColor(Color.White),
                                                                        decorationBox = { innerTextField ->
                                                                            Box(contentAlignment = Alignment.CenterStart) {
                                                                                if (searchQuery.isEmpty()) {
                                                                                    Text(
                                                                                        text = "Cari produk...",
                                                                                        color = Color.White.copy(alpha = 0.6f),
                                                                                        fontSize = 13.sp
                                                                                    )
                                                                                }
                                                                                innerTextField()
                                                                            }
                                                                        },
                                                                        modifier = Modifier.weight(1f)
                                                                    )
                                                                    if (searchQuery.isNotEmpty()) {
                                                                        Spacer(modifier = Modifier.width(6.dp))
                                                                        Box(
                                                                            modifier = Modifier
                                                                                .size(18.dp)
                                                                                .clip(CircleShape)
                                                                                .background(Color.White)
                                                                                .clickable { searchQuery = "" },
                                                                            contentAlignment = Alignment.Center
                                                                        ) {
                                                                            Icon(
                                                                                imageVector = Icons.Default.Close,
                                                                                contentDescription = "Hapus Pencarian",
                                                                                tint = Color(0xFFD32F2F),
                                                                                modifier = Modifier.size(11.dp)
                                                                            )
                                                                        }
                                                                    }
                                                                }
                                                            }

                                                            Spacer(modifier = Modifier.width(8.dp))

                                                            // Category Dropdown Filter
                                                            Box {
                                                                Surface(
                                                                    shape = RoundedCornerShape(16.dp),
                                                                    color = Color.White.copy(alpha = 0.18f),
                                                                    modifier = Modifier.clickable { isCategoryDropdownExpanded = true }
                                                                ) {
                                                                    Row(
                                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                                        verticalAlignment = Alignment.CenterVertically
                                                                    ) {
                                                                        Text(
                                                                            text = selectedCategoryName,
                                                                            color = Color.White,
                                                                            fontSize = 12.sp,
                                                                            fontWeight = FontWeight.SemiBold,
                                                                            maxLines = 1,
                                                                            overflow = TextOverflow.Ellipsis
                                                                        )
                                                                        Spacer(modifier = Modifier.width(4.dp))
                                                                        Icon(
                                                                            imageVector = Icons.Default.ArrowDropDown,
                                                                            contentDescription = "Pilih Kategori",
                                                                            tint = Color.White,
                                                                            modifier = Modifier.size(18.dp)
                                                                        )
                                                                    }
                                                                }

                                                                DropdownMenu(
                                                                    expanded = isCategoryDropdownExpanded,
                                                                    onDismissRequest = { isCategoryDropdownExpanded = false }
                                                                ) {
                                                                    categories.forEach { category ->
                                                                        DropdownMenuItem(
                                                                            text = { Text(category.name) },
                                                                            onClick = {
                                                                                selectedCategoryId = category.id
                                                                                isCategoryDropdownExpanded = false
                                                                            }
                                                                        )
                                                                    }
                                                                }
                                                            }

                                                            // Tombol Muat Ulang
                                                            IconButton(
                                                                onClick = { viewModel.fetchData(activeNidOutlet, selectedCustomer?.id) },
                                                                enabled = !viewModel.isLoading,
                                                                modifier = Modifier.size(36.dp)
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Default.Refresh,
                                                                    contentDescription = "Muat Ulang",
                                                                    tint = if (viewModel.isLoading) Color.White.copy(alpha = 0.4f) else Color.White,
                                                                    modifier = Modifier.size(22.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }

                                                // 4. Menu Panel Area
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .fillMaxWidth()
                                                ) {
                                                    when (selectedRightTab) {
                                                        "Produk" -> {
                                                            OlseraProductGrid(
                                                                products = filteredProducts,
                                                                onAddToCart = onAddToCart,
                                                                columnsCount = 3,
                                                                compact = true,
                                                                orderType = orderType,
                                                                isRefreshing = viewModel.isLoading,
                                                                onRefresh = { viewModel.fetchData(activeNidOutlet, selectedCustomer?.id) },
                                                                imageReloadKey = viewModel.imageReloadKey,
                                                                modifier = Modifier.fillMaxSize()
                                                            )
                                                        }
                                                        "Barcode" -> {
                                                            BarcodeTabContent(
                                                                products = allProducts,
                                                                onAddToCart = onAddToCart,
                                                                modifier = Modifier.fillMaxSize()
                                                            )
                                                        }
                                                        "Custom" -> {
                                                            CustomDepositTabContent(
                                                                onAddToCart = onAddToCart,
                                                                modifier = Modifier.fillMaxSize()
                                                            )
                                                        }
                                                    }
                                                }

                                                // 5. Total & Cart Button Bar (Separated boxes with 10.dp bottom spacing)
                                                val totalCartCount = cartItems.sumOf { it.quantity }
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .navigationBarsPadding(),
                                                    horizontalArrangement = Arrangement.spacedBy(0.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    // Left Green Rectangle (Centered Total Text)
                                                    Surface(
                                                        color = OlseraGreenPay,
                                                        shape = RoundedCornerShape(0.dp),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(55.dp)
                                                            .clickable { isPhoneCartView = true }
                                                    ) {
                                                        Box(
                                                            modifier = Modifier.fillMaxSize(),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Text(
                                                                text = "Rp ${formatRawCurrency(cartGrandTotal)}",
                                                                fontSize = 18.sp,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                color = Color.White,
                                                                textAlign = TextAlign.Center
                                                            )
                                                        }
                                                    }

                                                    // Right Maroon Square (Cart Button with Badge)
                                                    Surface(
                                                        shape = RoundedCornerShape(0.dp),
                                                        color = AppPrimaryColor,
                                                        modifier = Modifier
                                                            .size(55.dp)
                                                            .clickable { isPhoneCartView = true }
                                                    ) {
                                                        Box(
                                                            modifier = Modifier.fillMaxSize(),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.ShoppingCart,
                                                                contentDescription = "Buka Keranjang",
                                                                tint = Color.White,
                                                                modifier = Modifier.size(24.dp)
                                                            )
                                                            if (totalCartCount > 0) {
                                                                Surface(
                                                                    shape = CircleShape,
                                                                    color = Color.Red,
                                                                    modifier = Modifier
                                                                        .align(Alignment.TopEnd)
                                                                        .offset(x = 4.dp, y = (-4).dp)
                                                                        .size(18.dp)
                                                                ) {
                                                                    Box(
                                                                        modifier = Modifier.fillMaxSize(),
                                                                        contentAlignment = Alignment.Center
                                                                    ) {
                                                                        Text(
                                                                            text = totalCartCount.toString(),
                                                                            color = Color.White,
                                                                            fontSize = 10.sp,
                                                                            fontWeight = FontWeight.Bold
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        } else {
                                            // ------------------------------------------
                                            // HALAMAN CART (PHONE)
                                            // ------------------------------------------
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(Color.White)
                                                    .navigationBarsPadding()
                                            ) {
                                                // 1. Header Top Bar (Blue with Close X button, darker shade)
                                                Surface(
                                                    color = AppPrimaryColor,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .background(Color.Black.copy(alpha = 0.18f))
                                                    ) {
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .statusBarsPadding()
                                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            Text(
                                                                text = "Keranjang Pesanan",
                                                                color = Color.White,
                                                                fontSize = 16.sp,
                                                                fontWeight = FontWeight.Bold
                                                            )

                                                            IconButton(onClick = { isPhoneCartView = false }) {
                                                                Icon(
                                                                    imageVector = Icons.Default.Close,
                                                                    contentDescription = "Tutup Keranjang",
                                                                    tint = Color.White
                                                                )
                                                            }
                                                        }
                                                    }
                                                }

                                                // 2. Sub Header Options Bar (Meja, In/Aw, Pesanan, Remark aligned left)
                                                Surface(
                                                    color = AppPrimaryColor,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 14.dp, vertical = 6.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(1.dp)
                                                    ) {
                                                        HeaderTabItem(
                                                            label = if (viewModel.selectedTable.isBlank()) "Meja" else viewModel.selectedTable,
                                                            isSelected = viewModel.selectedTable.isNotBlank(),
                                                            onClick = {
                                                                viewModel.fetchRestoTables(activeNidOutlet)
                                                                showTableInputDialog = true
                                                            }
                                                        )
                                                        val orderTypeTabLabel = when {
                                                            orderType.isBlank() -> "In/Aw"
                                                            orderType.uppercase() == "TAKE_AWAY" || orderType.uppercase() == "TAKEAWAY" || orderType.uppercase().contains("TAKE") -> "Take Away"
                                                            orderType.uppercase() == "GOFOOD" -> "GoFood"
                                                            orderType.uppercase() == "GRABFOOD" -> "GrabFood"
                                                            orderType.uppercase() == "SHOPEEFOOD" -> "ShopeeFood"
                                                            orderType.uppercase() == "TRAVELOKAEATS" -> "TravelokaEats"
                                                            else -> orderType
                                                        }
                                                        HeaderTabItem(
                                                            label = orderTypeTabLabel,
                                                            isSelected = orderType.isNotBlank(),
                                                            onClick = { showOrderTypeDialog = true }
                                                        )
                                                        HeaderTabItem(
                                                            label = "Pesanan",
                                                            isSelected = false,
                                                            showRedDot = viewModel.pesananRealtime.activeOrders.isNotEmpty(),
                                                            onClick = { currentScreen = "pesanan_realtime" }
                                                        )
                                                        HeaderTabItem(
                                                            label = if (orderRemark.isNotBlank()) "Remark (${orderRemark.replace('\n', ' ')})" else "Remark",
                                                            isSelected = orderRemark.isNotBlank(),
                                                            onClick = { showOrderRemarkDialog = true }
                                                        )
                                                    }
                                                }

                                                // 3. Cart Panel (Occupying remaining space)
                                                OlseraCartPanel(
                                                    cartItems = cartItems,
                                                    customers = viewModel.customers,
                                                    orderType = orderType,
                                                    isSubmitting = viewModel.isSubmitting,
                                                    onIncreaseQuantity = onIncreaseQuantity,
                                                    onDecreaseQuantity = onDecreaseQuantity,
                                                    onItemClick = { item ->
                                                        editingRedeemedIndex = null
                                                        selectedCartItem = item
                                                        showEditDialog = true
                                                    },
                                                    onDiscountClick = { showDiscountDialog = true },
                                                    onRemoveDiscountClick = {
                                                        selectedVoucher = null
                                                        manualDiscountInput = ""
                                                    },
                                                    onClearCart = { showCancelDialog = true },
                                                    onHoldCart = {
                                                        val isReservation = orderType.uppercase() == "RESERVATION" || orderType.uppercase() == "RESERVASI"
                                                        if (cartItems.isNotEmpty() || isReservation) {
                                                            viewModel.holdCurrentCart(
                                                                cartItems = cartItems,
                                                                orderType = orderType,
                                                                selectedCustomer = selectedCustomer,
                                                                discount = baseDiscountAmount,
                                                                tax = taxCalculationResult.taxAmount,
                                                                nidOutlet = activeNidOutlet,
                                                                selectedPayment = viewModel.paymentMethods.find { it.id == viewModel.savedDraftPaymentId },
                                                                selectedPaymentDual = viewModel.paymentMethods.find { it.id == viewModel.savedDraftPaymentDualId },
                                                                dpAmount = viewModel.savedDraftDpAmount,
                                                                orderNote = orderNote,
                                                                orderRemark = orderRemark,
                                                                isTaxExempt = taxCalculationResult.isTaxExempt,
                                                                onSuccess = {
                                                                    cartItems.clear()
                                                                    orderType = ""
                                                                    viewModel.selectedTable = ""
                                                                    viewModel.visitorCount = 1
                                                                    selectedCustomer = null
                                                                    selectedVoucher = null
                                                                    manualDiscountInput = ""
                                                                    orderNote = ""
                                                                    orderRemark = ""
                                                                    viewModel.currentDraftId = null
                                                                    viewModel.resetShipping()
                                                                    viewModel.savedDraftDpAmount = null
                                                                    viewModel.savedDraftPaymentDualId = null
                                                                    viewModel.savedDraftPaymentId = null
                                                                    isPhoneCartView = false
                                                                }
                                                            )
                                                        }
                                                    },
                                                    onSendToKitchenClick = {
                                                        viewModel.openKitchenPrintDialog(
                                                            context = context,
                                                            items = cartItems,
                                                            userName = userName,
                                                            outletName = outletName ?: "",
                                                            onAutoFinishCheckout = autoFinishCheckout
                                                        )
                                                    },
                                                    onCheckPrintClick = {
                                                        if (cartItems.isEmpty()) {
                                                            android.widget.Toast.makeText(context, "Keranjang belanja kosong", android.widget.Toast.LENGTH_SHORT).show()
                                                        } else {
                                                            val activeServedByName = viewModel.selectedServedBy?.name ?: userName
                                                            if (viewModel.isShowPrintPreviewEnabled(context)) {
                                                                viewModel.openCheckPrintDialog()
                                                            } else {
                                                                viewModel.printCheckReceipt(
                                                                    context = context,
                                                                    cartItems = cartItems,
                                                                    orderType = orderType,
                                                                    cashierName = activeServedByName,
                                                                    customerName = selectedCustomer?.name,
                                                                    tableName = viewModel.selectedTable.ifBlank { null },
                                                                    discountAmount = discountAmount,
                                                                    taxAmount = taxCalculationResult.taxAmount,
                                                                    paxCount = 1
                                                                )
                                                            }
                                                        }
                                                    },
                                                    onCheckoutClick = {
                                                        triggerCheckout()
                                                    },
                                                    selectedCustomerName = customerHeaderLabel,
                                                    orderRemark = orderRemark,
                                                    onCustomerSelected = { customer ->
                                                        selectedCustomer = customer
                                                    },
                                                    onOpenCustomerPanel = {
                                                        showCustomerPanel = true
                                                    },
                                                    selectedTable = viewModel.selectedTable,
                                                    cashierName = userName,
                                                    servedByName = viewModel.selectedServedBy?.name ?: userName,
                                                    onServedByClick = { viewModel.showServedByDialog = true },
                                                    orderNote = orderNote,
                                                    onOrderNoteClick = { showOrderNoteDialog = true },
                                                    discountAmount = baseDiscountAmount,
                                                    taxAmount = taxCalculationResult.taxAmount,
                                                    taxLabel = taxCalculationResult.taxName,
                                                    taxPercent = taxCalculationResult.taxPercent,
                                                    taxMode = taxCalculationResult.taxMode,
                                                    allowManualTaxExempt = viewModel.activeTransactionCategory.equals("OFFLINE", ignoreCase = true) && (viewModel.offlineTaxSetting?.allowManualTaxExempt == true),
                                                    isManualTaxExempt = viewModel.isManualTaxExempt,
                                                    onManualTaxExemptChange = { viewModel.isManualTaxExempt = it },
                                                    grandTotal = cartGrandTotal,
                                                    shippingCost = viewModel.shippingCost,
                                                    onShippingClick = openShipping,
                                                    onRemoveShippingClick = { viewModel.applyShipping(0.0, "") {} },
                                                    redeemedRewards = redeemedRewards.toList(),
                                                    rewardDiscountAmount = rewardDiscountAmount,
                                                    onTebusPointClick = { showTebusPointDialog = true },
                                                    onRemoveRedeemedReward = { index ->
                                                        if (index in redeemedRewards.indices) redeemedRewards.removeAt(index)
                                                        viewModel.resetLoyaltyClientRef()
                                                    },
                                                    onRedeemedRewardClick = openRedeemedEditor,
                                                    modifier = Modifier.fillMaxSize()
                                                )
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

    // =============================================================
    // DATE FILTER DIALOG
    // =============================================================
    if (showDateFilterDialog) {
        OlseraDateFilterDialog(
            onDismiss = { showDateFilterDialog = false },
            onDateSelected = { result ->
                selectedDateRange = result.displayLabel
                selectedStartDate = result.startDate
                selectedEndDate = result.endDate
            }
        )
    }

    // =============================================================
    // PAYMENT TYPE DIALOG
    // =============================================================
    if (showPaymentTypeDialog) {
        OlseraPaymentTypeDialog(
            paymentMethods = viewModel.paymentMethods,
            onDismiss = { showPaymentTypeDialog = false },
            onPaymentSelected = { method ->
                selectedPaymentType = method.name
            }
        )
    }

    // Order Type (In/Away) Selection Dialog
    if (showOrderTypeDialog) {
        OlseraOrderTypeDialog(
            orderTypes = orderTypes,
            onDismiss = { showOrderTypeDialog = false },
            onOrderTypeSelected = { item ->
                orderType = item.value
                applyOrderTypeToCart(item.value)
            }
        )
    }

    // =============================================================
    // CENTER NOTIFICATION POPUP (MODAL OVERLAY)
    // =============================================================
    AnimatedVisibility(
        visible = showNotificationPopup,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.4f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    showNotificationPopup = false
                },
            contentAlignment = Alignment.Center
        ) {
            AnimatedVisibility(
                visible = showNotificationPopup,
                enter = scaleIn(
                    initialScale = 0.1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioHighBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ),
                exit = fadeOut()
            ) {
                Surface(
                    modifier = Modifier
                        .width(600.dp)
                        .padding(16.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    shadowElevation = 8.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Notifikasi",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF333333)
                            )
                            
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { showNotificationPopup = false },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "✕",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Light,
                                    color = Color.Gray
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(Color(0xFFEEEEEE))
                        )

                        Spacer(modifier = Modifier.height(40.dp))

                        // Empty State Icon & Text
                        Surface(
                            shape = RoundedCornerShape(40.dp),
                            color = Color(0xFFF5F5F5),
                            modifier = Modifier.size(80.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Notifications,
                                    contentDescription = null,
                                    tint = Color(0xFFBDBDBD),
                                    modifier = Modifier.size(40.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        Text(
                            text = "Belum Ada Notifikasi",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF424242)
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Pemberitahuan transaksi dan informasi toko\nakan muncul di sini.",
                            fontSize = 14.sp,
                            color = Color(0xFF757575),
                            textAlign = TextAlign.Center,
                            lineHeight = 20.sp
                        )

                        Spacer(modifier = Modifier.height(40.dp))

                        // Close Button
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable { showNotificationPopup = false },
                            shape = RoundedCornerShape(12.dp),
                            color = AppPrimaryColor
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "MENGERTI",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // =============================================================
    // EDIT ITEM PANEL (Right Side Overlay with Slide Animation)
    // =============================================================
    AnimatedVisibility(
        visible = showEditDialog && selectedCartItem != null,
        enter = fadeIn(animationSpec = androidx.compose.animation.core.tween(durationMillis = 300)),
        exit = fadeOut(animationSpec = androidx.compose.animation.core.tween(durationMillis = 300))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.50f))
                .clickable {
                    showEditDialog = false
                    selectedCartItem = null
                }
        ) {
            AnimatedVisibility(
                visible = showEditDialog && selectedCartItem != null,
                enter = slideInHorizontally(
                    initialOffsetX = { fullWidth -> fullWidth },
                    animationSpec = androidx.compose.animation.core.tween(
                        durationMillis = 300,
                        easing = androidx.compose.animation.core.FastOutSlowInEasing
                    )
                ),
                exit = slideOutHorizontally(
                    targetOffsetX = { fullWidth -> fullWidth },
                    animationSpec = androidx.compose.animation.core.tween(
                        durationMillis = 300,
                        easing = androidx.compose.animation.core.FastOutSlowInEasing
                    )
                ),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .clickable(enabled = false) {}
            ) {
                if (selectedCartItem != null) {
                    OlseraEditItemPanel(
                        cartItem = selectedCartItem!!,
                        orderType = orderType,
                        maxQuantity = if (editingRedeemedIndex != null) editingRedeemedMaxUnits else null,
                        onDismiss = {
                            showEditDialog = false
                            selectedCartItem = null
                            editingRedeemedIndex = null
                        },
                        onConfirmUpdate = { newQty, newNote, newTakeAway ->
                            val redeemedIndex = editingRedeemedIndex
                            if (redeemedIndex != null) {
                                redeemedRewards.getOrNull(redeemedIndex)?.let { entry ->
                                    val updated = entry.copy(units = newQty.coerceAtLeast(1), note = newNote.trim())
                                    if (updated != entry) {
                                        redeemedRewards[redeemedIndex] = updated
                                        viewModel.resetLoyaltyClientRef()
                                    }
                                }
                            } else {
                                onUpdateCartItem(selectedCartItem!!.lineId, newQty, newNote, newTakeAway)
                            }
                        },
                        onRemoveItem = {
                            val redeemedIndex = editingRedeemedIndex
                            if (redeemedIndex != null) {
                                if (redeemedIndex in redeemedRewards.indices) redeemedRewards.removeAt(redeemedIndex)
                                viewModel.resetLoyaltyClientRef()
                                editingRedeemedIndex = null
                            } else {
                                onRemoveCartItem(selectedCartItem!!.lineId)
                            }
                        }
                    )
                }
            }
        }
    }

    // =============================================================
    // TEBUS POINT DIALOG
    // =============================================================
    if (showTebusPointDialog) {
        TebusPointDialog(
            hasCustomer = selectedCustomer != null,
            hasPhone = viewModel.loyaltyHasPhone && !selectedCustomer?.phone.isNullOrBlank(),
            isLoading = viewModel.isLoadingLoyalty,
            errorMessage = viewModel.loyaltyError,
            isRedemptionEnabled = viewModel.loyaltyRedemptionEnabled,
            balance = viewModel.loyaltyBalance,
            rewards = viewModel.loyaltyRewards,
            redeemedRewards = redeemedRewards.expanded(),
            onAddReward = { reward ->
                val remainingPoints = (viewModel.loyaltyBalance ?: 0.0) -
                    id.my.matahati.pos.model.LoyaltyCalculator.pointsFor(redeemedRewards.expanded())
                if (reward.redeemable && reward.pointRequired <= remainingPoints + 0.0001) {
                    // Reward yang sama tanpa catatan digabung menjadi satu baris dengan jumlah unit bertambah.
                    val existingIndex = redeemedRewards.indexOfFirst { it.reward.nid == reward.nid && it.note.isBlank() }
                    if (existingIndex >= 0) {
                        val existing = redeemedRewards[existingIndex]
                        redeemedRewards[existingIndex] = existing.copy(units = existing.units + 1)
                    } else {
                        redeemedRewards.add(id.my.matahati.pos.model.RedeemedReward(reward))
                    }
                    viewModel.resetLoyaltyClientRef()
                }
            },
            onClearRedeemed = {
                redeemedRewards.clear()
                viewModel.resetLoyaltyClientRef()
            },
            onRetry = { viewModel.fetchLoyaltyRewards(activeNidOutlet, selectedCustomer?.id) },
            onDismiss = { showTebusPointDialog = false }
        )
    }

    // =============================================================
    // DISCOUNT / VOUCHER DIALOG
    // =============================================================
    if (showShippingPanel) {
        ShippingInfoPanel(
            customer = viewModel.shippingCustomerDto,
            initialCourier = viewModel.shippingCourier,
            initialAmount = viewModel.shippingCost,
            isLoading = viewModel.isShippingLoading,
            errorMessage = viewModel.shippingError,
            onRetryLoad = { selectedCustomer?.id?.let { viewModel.loadCustomerForShipping(it) } },
            onClose = {
                showShippingPanel = false
                viewModel.clearShippingError()
            },
            onSetShipping = { form, customerChanged ->
                // Simpan ongkir (dan kurir) ke keranjang; form baru ditutup jika berhasil.
                val applyCost = {
                    viewModel.applyShipping(form.shippingCost, form.courier) {
                        showShippingPanel = false
                    }
                }
                val customerId = selectedCustomer?.id
                if (customerId != null && customerChanged) {
                    // Simpan data pelanggan dulu; jika gagal, form tetap terbuka.
                    viewModel.saveCustomerShipping(
                        customerId = customerId,
                        name = form.name,
                        phone = form.phone,
                        address = form.address,
                        postalCode = form.postalCode,
                        country = form.country,
                        province = form.province,
                        city = form.city,
                        district = form.district,
                        nidOutlet = activeNidOutlet,
                        onSuccess = { updated ->
                            selectedCustomer = updated
                            applyCost()
                        }
                    )
                } else {
                    applyCost()
                }
            }
        )
    }

    if (showDiscountDialog) {
        OlseraDiscountDialog(
            vouchers = viewModel.vouchers,
            cartSubtotal = cartSubtotal,
            cartItems = cartItems,
            selectedCustomer = selectedCustomer,
            initialManualDiscount = manualDiscountInput,
            onDismiss = { showDiscountDialog = false },
            onVoucherSelected = { voucher ->
                selectedVoucher = voucher
            },
            onManualDiscountApplied = { input ->
                manualDiscountInput = input
            }
        )
    }
    // =============================================================
    // TABLE INPUT DIALOG / RESTO TABLE LAYOUT DIALOG
    // =============================================================
    if (showTableInputDialog) {
        if (viewModel.restoTables.isNotEmpty()) {
            id.my.matahati.pos.ui.screen.home.components.OlseraRestoTableLayoutDialog(
                restoTables = viewModel.restoTables,
                onDismiss = { showTableInputDialog = false },
                onConfirmTable = { tableName, guestCount ->
                    viewModel.selectedTable = tableName
                    viewModel.visitorCount = guestCount
                    showTableInputDialog = false
                }
            )
        } else {
            OlseraTableInputDialog(
                initialTable = viewModel.visitorCount.toString(),
                onDismiss = { showTableInputDialog = false },
                onSave = { newGuestCountStr ->
                    val count = newGuestCountStr.toIntOrNull() ?: 1
                    viewModel.visitorCount = if (count < 1) 1 else count
                    viewModel.selectedTable = "" // Jangan isi angka tamu ke nama meja
                    showTableInputDialog = false
                }
            )
        }
    }

    if (viewModel.showServedByDialog) {
        ServedByDialog(
            users = viewModel.servedByUsers,
            selectedUser = viewModel.selectedServedBy,
            onUserSelected = { user ->
                viewModel.showServedByDialog = false
                switchOperator(user)
            },
            onVerifyPassword = { targetUser, password ->
                try {
                    val loginTarget = targetUser.email?.ifBlank { null } ?: targetUser.username.ifBlank { targetUser.name }
                    if (loginTarget.isBlank()) {
                        Pair(false, "Email atau username operator tidak valid")
                    } else {
                        val response = id.my.matahati.pos.data.remote.RetrofitClient.apiService.login(
                            id.my.matahati.pos.model.LoginRequest(cemail = loginTarget, cpassword = password)
                        )
                        if (response.isSuccessful && response.body()?.success == true) {
                            val newToken = response.body()?.data?.token
                            if (!newToken.isNullOrBlank()) {
                                id.my.matahati.pos.data.remote.RetrofitClient.authToken = newToken
                                val sharedPrefs = context.getSharedPreferences("pos_prefs", android.content.Context.MODE_PRIVATE)
                                sharedPrefs.edit().putString("auth_token", newToken).apply()
                            }
                            Pair(true, null)
                        } else {
                            val errBody = response.errorBody()?.string()
                            var msg = if (!errBody.isNullOrBlank()) {
                                try {
                                    val json = org.json.JSONObject(errBody)
                                    json.optString("message", "Kata sandi salah. Silakan coba lagi.")
                                } catch (_: Exception) {
                                    "Kata sandi salah. Silakan coba lagi."
                                }
                            } else {
                                response.body()?.message ?: "Kata sandi salah. Silakan coba lagi."
                            }
                            if (msg.contains("SQLSTATE", ignoreCase = true) || msg.contains("Column not found", ignoreCase = true) || msg.contains("muser", ignoreCase = true)) {
                                msg = "Kata sandi salah. Silakan coba lagi."
                            }
                            Pair(false, msg)
                        }
                    }
                } catch (e: Exception) {
                    Pair(false, "Koneksi gagal: ${e.localizedMessage}")
                }
            },
            onDismiss = { viewModel.showServedByDialog = false }
        )
    }

    ShiftHandoverDialogs(shiftViewModel)

    // =============================================================
    // CASHIER CONFIRMATION & PAYMENT SCREEN
    // =============================================================
    if (viewModel.showCashierConfirmDialog) {
        CashierConfirmationDialog(
            cashierName = viewModel.selectedServedBy?.name ?: userName,
            onDismiss = { viewModel.showCashierConfirmDialog = false },
            onConfirm = {
                viewModel.showCashierConfirmDialog = false
                viewModel.showPaymentScreen = true
            }
        )
    }

    if (showOrderNoteDialog) {
        OlseraOrderNoteDialog(
            initialNote = orderNote,
            onDismiss = { showOrderNoteDialog = false },
            onSave = { newNote ->
                orderNote = newNote
                showOrderNoteDialog = false
            }
        )
    }

    if (showOrderRemarkDialog) {
        OlseraRemarkDialog(
            initialRemark = orderRemark,
            onDismiss = { showOrderRemarkDialog = false },
            onSave = { newRemark ->
                orderRemark = newRemark
                showOrderRemarkDialog = false
            }
        )
    }

    if (viewModel.showPaymentScreen) {
        PaymentScreen(
            grandTotal = cartGrandTotal,
            taxAmount = taxCalculationResult.taxAmount,
            taxLabel = taxCalculationResult.taxName,
            allowManualTaxExempt = viewModel.activeTransactionCategory.equals("OFFLINE", ignoreCase = true) && (viewModel.offlineTaxSetting?.allowManualTaxExempt == true),
            isManualTaxExempt = viewModel.isManualTaxExempt,
            onManualTaxExemptChange = { viewModel.isManualTaxExempt = it },
            paymentMethods = viewModel.paymentMethods,
            isSubmitting = viewModel.isSubmitting,
            errorMessage = viewModel.transactionError,
            initialDpAmount = viewModel.savedDraftDpAmount,
            initialPaymentId = viewModel.savedDraftPaymentId,
            initialPaymentDualId = viewModel.savedDraftPaymentDualId,
            onBack = { viewModel.showPaymentScreen = false },
            isRefreshing = viewModel.isPaymentMethodsRefreshing,
            onRefresh = { viewModel.fetchPaymentMethods() },
            onStateChange = { isDual, p1, p2, dp ->
                if (isDual && dp != null && dp > 0) {
                    viewModel.savedDraftDpAmount = dp
                    viewModel.savedDraftPaymentDualId = p2?.id
                    viewModel.savedDraftPaymentId = p1?.id
                } else if (!isDual) {
                    viewModel.savedDraftDpAmount = null
                    viewModel.savedDraftPaymentDualId = null
                    viewModel.savedDraftPaymentId = p1?.id
                }
            },
            onPay = { payment1, paidAmount, payment2, dpAmount ->
                viewModel.savedDraftDpAmount = dpAmount
                viewModel.savedDraftPaymentDualId = payment2?.id
                viewModel.savedDraftPaymentId = payment1.id

                viewModel.submitTransaction(
                    context = context,
                    cartItems = cartItems,
                    orderType = orderType,
                    selectedCustomer = selectedCustomer,
                    selectedPayment = payment1,
                    selectedPaymentDual = payment2,
                    dpAmount = dpAmount,
                    discount = baseDiscountAmount,
                    redeemedRewards = redeemedRewards.toList(),
                    tax = taxCalculationResult.taxAmount,
                    paidAmount = paidAmount,
                    nidVoucher = selectedVoucher?.id?.toIntOrNull(),
                    nidOutlet = activeNidOutlet,
                    orderNote = orderNote,
                    orderRemark = orderRemark,
                    userName = userName,
                    outletName = outletName ?: "",
                    isTaxExempt = taxCalculationResult.isTaxExempt,
                    onSuccess = autoFinishCheckout
                )
            }
        )
    }

    // =============================================================
    // CANCEL ORDER DIALOG
    // =============================================================
    if (showCancelDialog) {
        CancelOrderDialog(
            isLoading = viewModel.isSubmitting,
            errorMessage = viewModel.transactionError,
            onDismiss = { showCancelDialog = false },
            onConfirm = { note ->
                val doSubmit: (String?) -> Unit = { passKey ->
                    viewModel.submitCancelTransaction(
                        context = context,
                        cartItems = cartItems,
                        orderType = orderType,
                        selectedCustomer = selectedCustomer,
                        cancelNote = note,
                        nidOutlet = activeNidOutlet,
                        orderNote = orderNote,
                        isTaxExempt = taxCalculationResult.isTaxExempt,
                        passKey = passKey,
                        onSuccess = {
                            showPassKeyPromptDialog = false
                            showCancelDialog = false
                            cartItems.clear()
                            orderType = ""
                            selectedCustomer = null
                            viewModel.selectedTable = ""
                            viewModel.visitorCount = 1
                            selectedVoucher = null
                            manualDiscountInput = ""
                            orderNote = ""
                            orderRemark = ""
                            viewModel.currentDraftId = null
                            viewModel.resetShipping()
                        }
                    )
                }

                val isPassKeyReq = viewModel.isPassKeyRequired(
                    isPaid = false,
                    roleCashier = roleCashier,
                    roleOwner = roleOwner,
                    roleSpv = roleSpv
                )

                if (isPassKeyReq) {
                    viewModel.clearPassKeyError()
                    pendingPassKeyAction = doSubmit
                    showPassKeyPromptDialog = true
                } else {
                    doSubmit(null)
                }
            }
        )
    }

    if (viewModel.transactionSuccessMessage != null) {
        AlertDialog(
            onDismissRequest = { 
                viewModel.clearTransactionSuccess() 
                cartItems.clear()
                orderType = ""
                selectedCustomer = null
                viewModel.selectedTable = ""
                viewModel.visitorCount = 1
                selectedVoucher = null
                manualDiscountInput = ""
                orderNote = ""
                orderRemark = ""
                viewModel.currentDraftId = null
                viewModel.resetShipping()
            },
            containerColor = Color.White,
            modifier = Modifier.width(480.dp).wrapContentHeight(),
            title = { Text("Berhasil", fontWeight = FontWeight.Bold, fontSize = 20.sp) },
            text = { Text(viewModel.transactionSuccessMessage ?: "", fontSize = 16.sp) },
            confirmButton = {
                Button(
                    onClick = { 
                        viewModel.clearTransactionSuccess() 
                        cartItems.clear()
                        orderType = ""
                        selectedCustomer = null
                        viewModel.selectedTable = ""
                        viewModel.visitorCount = 1
                        selectedVoucher = null
                        manualDiscountInput = ""
                        orderNote = ""
                        orderRemark = ""
                        viewModel.currentDraftId = null
                        viewModel.resetShipping()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppPrimaryColor),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Selesai", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        )
    }

    if (viewModel.transactionError != null) {
        AlertDialog(
            onDismissRequest = { viewModel.clearTransactionError() },
            containerColor = Color.White,
            modifier = Modifier.width(480.dp).wrapContentHeight(),
            title = {
                Text(
                    text = "⚠️ Transaksi Gagal",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = Color(0xFFD32F2F)
                )
            },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = viewModel.transactionError ?: "",
                        fontSize = 15.sp,
                        color = Color(0xFF333333),
                        lineHeight = 22.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.clearTransactionError() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().height(44.dp)
                ) {
                    Text("OK, SAYA MENGERTI", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        )
    }

    if (viewModel.showShiftNotStartedDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.showShiftNotStartedDialog = false },
            title = { Text("Shift Belum Dimulai", fontWeight = FontWeight.Bold) },
            text = { Text("Kasir belum memulai shift. Buka shift sekarang dengan kas awal 0?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.showShiftNotStartedDialog = false
                        shiftViewModel.quickOpenShift(activeNidOutlet, viewModel.selectedServedBy?.nidUser)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppPrimaryColor)
                ) {
                    Text("Buka Shift", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.showShiftNotStartedDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    if (validationWarningMessage != null) {
        AlertDialog(
            onDismissRequest = { validationWarningMessage = null },
            title = { Text("Peringatan") },
            text = { Text(validationWarningMessage ?: "") },
            confirmButton = {
                if (validationWarningMessage?.startsWith("Kasir belum memulai shift") == true) {
                    Button(
                        onClick = {
                            validationWarningMessage = null
                            shiftViewModel.quickOpenShift(activeNidOutlet, viewModel.selectedServedBy?.nidUser)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AppPrimaryColor)
                    ) { Text("Buka Shift", color = Color.White, fontWeight = FontWeight.Bold) }
                } else {
                    TextButton(onClick = { validationWarningMessage = null }) {
                        Text("OK")
                    }
                }
            },
            dismissButton = {
                if (validationWarningMessage?.startsWith("Kasir belum memulai shift") == true) {
                    TextButton(onClick = { validationWarningMessage = null }) {
                        Text("Batal")
                    }
                }
            }
        )
    }

    // =============================================================
    // KITCHEN PRINT DIALOGS
    // =============================================================
    // (Handled inside PaymentScreen during checkout flow)

    if (viewModel.showHeldOrdersDialog) {
        HeldOrdersDialog(
            heldOrders = viewModel.heldOrders,
            onOpenOrder = { heldOrder ->
                cartItems.clear()
                heldOrder.details?.forEach { detail ->
                    val product = allProducts.find { it.id == detail.productId } ?: Product(
                        id = detail.productId,
                        name = detail.productName,
                        price = detail.price.toDoubleOrNull() ?: 0.0,
                        categoryId = "1",
                        stock = 99,
                        stationName = Product.getStationForCategoryId(
                            categoryId = null,
                            productName = detail.productName
                        )
                    )
                    val (cleanNote, sentQty) = CartItem.parseNoteAndSentQty(detail.note)
                    cartItems.add(
                        CartItem(
                            product = product,
                            quantity = detail.quantity,
                            note = cleanNote,
                            sentQuantity = sentQty,
                            isTakeAway = detail.isTakeAway
                        )
                    )
                }
                viewModel.selectedTable = heldOrder.tableName ?: ""
                orderType = heldOrder.orderType ?: ""
                orderNote = heldOrder.orderNote ?: ""
                orderRemark = heldOrder.orderRemark ?: ""
                // Cocokkan lewat ID pelanggan (nama bisa kembar); nama hanya cadangan untuk draft lama tanpa ID.
                selectedCustomer = heldOrder.nidCustomer
                    ?.let { customerId -> viewModel.customers.find { it.id == customerId.toString() } }
                    ?: viewModel.customers.find { it.name == heldOrder.customerName }
                val draftDiscount = heldOrder.discount.toDoubleOrNull() ?: 0.0
                if (draftDiscount > 0) {
                    manualDiscountInput = draftDiscount.toLong().toString()
                } else {
                    manualDiscountInput = ""
                }
                selectedVoucher = null
                viewModel.currentDraftId = heldOrder.id
                viewModel.clearPendingHold()
                viewModel.shippingCost = heldOrder.shippingCost?.toDoubleOrNull() ?: 0.0
                viewModel.shippingCourier = heldOrder.courier ?: ""
                viewModel.savedDraftDpAmount = heldOrder.dpAmount.takeIf { it > 0 }
                viewModel.savedDraftPaymentDualId = heldOrder.nidPaymentDual
                viewModel.savedDraftPaymentId = heldOrder.nidPayment
                viewModel.removeHeldOrderLocal(heldOrder.id)
                viewModel.showHeldOrdersDialog = false
            },
            onDismiss = { viewModel.showHeldOrdersDialog = false }
        )
    }

    if (viewModel.showKitchenPrintDialog) {
        KitchenPrintSelectionDialog(
            changesCount = viewModel.printChangesCount,
            availableStations = viewModel.availableStations,
            selectedStations = viewModel.selectedStations,
            savedPrinters = viewModel.savedPrinters,
            onToggleStation = { viewModel.toggleStationSelection(it) },
            onConfirmPrint = { type ->
                viewModel.onConfirmKitchenPrint(
                    type = type,
                    context = context,
                    userName = userName,
                    outletName = outletName ?: "",
                    orderRemark = orderRemark,
                    cartInfo = id.my.matahati.pos.ui.screen.home.KitchenPrintInfo(
                        orderNote = orderNote,
                        customerName = selectedCustomer?.name,
                        orderType = orderType,
                        tableName = viewModel.selectedTable.ifBlank { null }
                    ),
                    onAutoFinishCheckout = null,
                    onUpdateActiveCart = { updatedItems ->
                        // Perbarui status sentQuantity di keranjang lokal
                        var sentChanged = false
                        updatedItems.forEach { updated ->
                            val idx = cartItems.indexOfFirst { it.lineId == updated.lineId }
                            if (idx >= 0) {
                                if (cartItems[idx].sentQuantity != updated.sentQuantity) sentChanged = true
                                cartItems[idx] = updated
                            }
                        }
                        // Kirim ke dapur: simpan keranjang sebagai draft (tanpa mengosongkan keranjang)
                        // supaya server tahu item yang terkirim dan menampilkannya di tab Pesanan.
                        if (sentChanged) {
                            viewModel.holdCurrentCart(
                                cartItems = cartItems.toList(),
                                orderType = orderType,
                                selectedCustomer = selectedCustomer,
                                discount = baseDiscountAmount,
                                tax = taxCalculationResult.taxAmount,
                                nidOutlet = activeNidOutlet,
                                selectedPayment = viewModel.paymentMethods.find { it.id == viewModel.savedDraftPaymentId },
                                selectedPaymentDual = viewModel.paymentMethods.find { it.id == viewModel.savedDraftPaymentDualId },
                                dpAmount = viewModel.savedDraftDpAmount,
                                orderNote = orderNote,
                                orderRemark = orderRemark,
                                isTaxExempt = taxCalculationResult.isTaxExempt,
                                silent = true
                            )
                        }
                    }
                )
            },
            onDismiss = {
                viewModel.showKitchenPrintDialog = false
            }
        )
    }

    if (viewModel.showSimulatedReceipt) {
        SimulatedReceiptDialog(
            tickets = viewModel.receiptTickets,
            transactionNo = viewModel.currentPrintTransactionNo ?: "001",
            customerName = viewModel.currentPrintInfo.customerName,
            orderType = viewModel.currentPrintInfo.orderType.orEmpty(),
            tableName = viewModel.currentPrintInfo.tableName.orEmpty(),
            orderNote = viewModel.currentPrintInfo.orderNote,
            printType = viewModel.currentPrintType,
            isPrinting = viewModel.isPrinting,
            onPrint = {
                viewModel.printKitchenTickets(context, viewModel.receiptTickets)
            },
            onDismiss = {
                viewModel.showSimulatedReceipt = false
            }
        )
    }

    if (viewModel.showCheckPrintDialog) {
        val activeServedByName = viewModel.selectedServedBy?.name ?: userName
        CheckPrintPreviewDialog(
            cartItems = cartItems,
            orderType = orderType,
            cashierName = activeServedByName,
            customerName = selectedCustomer?.name,
            tableName = viewModel.selectedTable.ifBlank { null },
            discountAmount = discountAmount,
            taxAmount = taxCalculationResult.taxAmount,
            shippingCost = viewModel.shippingCost,
            paxCount = 1,
            isPrinting = viewModel.isPrinting,
            taxSetting = viewModel.activeTaxSetting,
            onPrint = {
                viewModel.printCheckReceipt(
                    context = context,
                    cartItems = cartItems,
                    orderType = orderType,
                    cashierName = activeServedByName,
                    customerName = selectedCustomer?.name,
                    tableName = viewModel.selectedTable.ifBlank { null },
                    discountAmount = discountAmount,
                    taxAmount = taxCalculationResult.taxAmount,
                    paxCount = 1
                )
            },
            onDismiss = { viewModel.closeCheckPrintDialog() }
        )
    }

    if (showVoidRefundDialog && selectedHistoryTransaction != null) {
        val targetTrx = selectedHistoryTransaction!!
        VoidRefundDialog(
            isLoading = viewModel.isVoidRefundLoading,
            errorMessage = viewModel.voidRefundError,
            onSubmit = { actionType, reason ->
                val doSubmit: (String?) -> Unit = { passKey ->
                    val onSuccessHandler: (id.my.matahati.pos.model.TransactionData?) -> Unit = { updatedData ->
                        showPassKeyPromptDialog = false
                        showVoidRefundDialog = false
                        val actionStatus = if (actionType == VoidRefundActionType.VOID) "VOID" else "REFUND"
                        val updatedTrx = updatedData?.transaction ?: targetTrx.copy(
                            status = actionStatus,
                            cancelNote = reason
                        )
                        selectedHistoryTransaction = updatedTrx

                        // Refresh Shift Data secara realtime (Kas Pembatalan / Kas Pengembalian ter-update)
                        shiftViewModel.checkCurrentShift(activeNidOutlet)

                        val actionLabel = if (actionType == VoidRefundActionType.VOID) "dibatalkan" else "di-refund"
                        android.widget.Toast.makeText(context, "Transaksi berhasil $actionLabel", android.widget.Toast.LENGTH_SHORT).show()
                    }

                    if (actionType == VoidRefundActionType.VOID) {
                        viewModel.voidTransaction(
                            transactionId = targetTrx.id,
                            note = reason,
                            nidOutlet = activeNidOutlet,
                            passKey = passKey,
                            onSuccess = onSuccessHandler
                        )
                    } else {
                        viewModel.refundTransaction(
                            transactionId = targetTrx.id,
                            note = reason,
                            nidOutlet = activeNidOutlet,
                            passKey = passKey,
                            onSuccess = onSuccessHandler
                        )
                    }
                }

                val statusUpper = targetTrx.status.trim().uppercase()
                val isPaidTrx = statusUpper != "DRAFT" && statusUpper != "UNPAID" && statusUpper != "PENDING"
                val isPassKeyReq = viewModel.isPassKeyRequired(
                    isPaid = isPaidTrx,
                    roleCashier = roleCashier,
                    roleOwner = roleOwner,
                    roleSpv = roleSpv
                )

                if (isPassKeyReq) {
                    viewModel.clearPassKeyError()
                    pendingPassKeyAction = doSubmit
                    showPassKeyPromptDialog = true
                } else {
                    doSubmit(null)
                }
            },
            onDismiss = {
                if (!viewModel.isVoidRefundLoading) {
                    showVoidRefundDialog = false
                }
            }
        )
    }

    if (showItemVoidRefundDialog && selectedHistoryTransaction != null) {
        val details = selectedHistoryTransaction!!.details ?: emptyList()
        id.my.matahati.pos.ui.screen.home.components.ItemVoidRefundDialog(
            items = details,
            isLoading = viewModel.isVoidRefundLoading,
            errorMessage = viewModel.voidRefundError,
            initialTargetItem = targetItemForVoidRefund,
            onSubmit = { actionType, requestItems, reason ->
                val targetTrx = selectedHistoryTransaction!!
                val doSubmit: (String?) -> Unit = { passKey ->
                    val onSuccessHandler: (id.my.matahati.pos.model.TransactionData?) -> Unit = { updatedData ->
                        showPassKeyPromptDialog = false
                        showItemVoidRefundDialog = false
                        targetItemForVoidRefund = null

                        if (updatedData?.transaction != null) {
                            selectedHistoryTransaction = updatedData.transaction
                        }

                        // Refresh Shift Data & History secara realtime
                        shiftViewModel.checkCurrentShift(activeNidOutlet)

                        val actionLabel = if (actionType == id.my.matahati.pos.ui.screen.home.components.VoidRefundActionType.VOID) "dibatalkan" else "di-refund"
                        android.widget.Toast.makeText(context, "Item berhasil $actionLabel", android.widget.Toast.LENGTH_SHORT).show()
                    }

                    if (actionType == id.my.matahati.pos.ui.screen.home.components.VoidRefundActionType.VOID) {
                        viewModel.voidItemTransaction(
                            transactionId = targetTrx.id,
                            items = requestItems,
                            reason = reason,
                            nidOutlet = activeNidOutlet,
                            passKey = passKey,
                            onSuccess = onSuccessHandler
                        )
                    } else {
                        viewModel.refundItemTransaction(
                            transactionId = targetTrx.id,
                            items = requestItems,
                            reason = reason,
                            nidOutlet = activeNidOutlet,
                            passKey = passKey,
                            onSuccess = onSuccessHandler
                        )
                    }
                }

                val isPassKeyReq = viewModel.isPassKeyRequired(
                    isPaid = true,
                    roleCashier = roleCashier,
                    roleOwner = roleOwner,
                    roleSpv = roleSpv
                )

                if (isPassKeyReq) {
                    viewModel.clearPassKeyError()
                    pendingPassKeyAction = doSubmit
                    showPassKeyPromptDialog = true
                } else {
                    doSubmit(null)
                }
            },
            onDismiss = {
                if (!viewModel.isVoidRefundLoading) {
                    showItemVoidRefundDialog = false
                    targetItemForVoidRefund = null
                }
            }
        )
    }

    if (showPassKeyPromptDialog) {
        PassKeyDialog(
            isLoading = viewModel.isSubmitting || viewModel.isVoidRefundLoading,
            errorMessage = viewModel.transactionError ?: viewModel.voidRefundError,
            onSubmit = { enteredPassKey ->
                pendingPassKeyAction?.invoke(enteredPassKey)
            },
            onDismiss = {
                if (!viewModel.isSubmitting && !viewModel.isVoidRefundLoading) {
                    showPassKeyPromptDialog = false
                    pendingPassKeyAction = null
                    viewModel.clearPassKeyError()
                }
            }
        )
    }

    if (showSettlePaymentDialog && selectedHistoryTransaction != null) {
        id.my.matahati.pos.ui.screen.home.components.SettlePaymentDialog(
            transactionNo = selectedHistoryTransaction!!.transactionNo,
            remainingAmount = selectedHistoryTransaction!!.remainingAmount,
            paymentMethods = viewModel.paymentMethods,
            isSubmitting = viewModel.isSettlePaymentLoading,
            errorMessage = viewModel.settlePaymentError,
            onDismiss = {
                if (!viewModel.isSettlePaymentLoading) {
                    showSettlePaymentDialog = false
                }
            },
            onSubmit = { request ->
                viewModel.settlePayment(
                    transactionId = selectedHistoryTransaction!!.id,
                    request = request,
                    nidOutlet = activeNidOutlet,
                    onSuccess = { updatedData ->
                        showSettlePaymentDialog = false
                        if (updatedData?.transaction != null) {
                            selectedHistoryTransaction = updatedData.transaction
                        }
                        shiftViewModel.checkCurrentShift(activeNidOutlet)
                        android.widget.Toast.makeText(context, "Pelunasan berhasil diproses", android.widget.Toast.LENGTH_SHORT).show()
                    }
                )
            }
        )
    }

    // 1. Transaction Success Popup
    if (viewModel.showSuccessDialog && viewModel.lastTransaction != null) {
        TransactionSuccessDialog(
            transactionData = viewModel.lastTransaction!!,
            onSendToKitchen = {
                viewModel.openKitchenPrintDialogFromHistory(context, viewModel.lastTransaction!!.transaction!!)
            },
            onPrintReceipt = {
                if (viewModel.isShowPrintPreviewEnabled(context)) {
                    viewModel.showReceiptDialog = true
                } else {
                    viewModel.printReceipt(context, viewModel.lastTransaction!!, userName, outletName)
                }
            },
            onNewTransaction = {
                viewModel.showSuccessDialog = false
                viewModel.showPaymentScreen = false
                if (viewModel.isShowPdfDialogEnabled(context)) {
                    showPdfConfirmDialog = true
                } else {
                    autoFinishCheckout()
                }
            },
            onDismiss = {
                viewModel.showSuccessDialog = false
                viewModel.showPaymentScreen = false
                if (viewModel.isShowPdfDialogEnabled(context)) {
                    showPdfConfirmDialog = true
                } else {
                    autoFinishCheckout()
                }
            }
        )
    }

    // 2. Receipt Modal Preview
    if (viewModel.showReceiptDialog && viewModel.lastTransaction != null) {
        key(viewModel.lastTransaction?.transaction?.id) {
            ReceiptDialog(
                transactionData = viewModel.lastTransaction!!,
                cashierName = userName,
                savedOutletName = outletName,
                paymentMethods = viewModel.paymentMethods,
                isPrinting = viewModel.isPrinting,
                isOrderTypeSelected = viewModel.isOrderTypeSelectedByUser,
                isPrintPreviewEnabled = viewModel.isShowPrintPreviewEnabled(context),
                isPdfDialogEnabled = viewModel.isShowPdfDialogEnabled(context),
                taxSetting = viewModel.activeTaxSetting,
                products = viewModel.products,
                onPrint = {
                    if (viewModel.selectedPrinterAddress == null) {
                        viewModel.openPrinterSelection(printerManager)
                    } else {
                        viewModel.printReceipt(context, viewModel.lastTransaction!!, userName, outletName)
                    }
                },
                onDismiss = {
                    viewModel.closeReceiptDialog()
                }
            )
        }
    }

    // 3. Optional PDF Confirmation Dialog
    if (showPdfConfirmDialog && viewModel.lastTransaction?.transaction != null) {
        val trx = viewModel.lastTransaction!!.transaction!!
        Dialog(
            onDismissRequest = {
                showPdfConfirmDialog = false
                autoFinishCheckout()
            },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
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
                        text = "Cetak PDF",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF212121)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Apakah anda ingin cetak PDF?",
                        fontSize = 15.sp,
                        color = Color.DarkGray
                    )

                    Spacer(modifier = Modifier.height(28.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                showPdfConfirmDialog = false
                                autoFinishCheckout()
                            },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.DarkGray)
                        ) {
                            Text("TIDAK", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }

                        Button(
                            onClick = {
                                val pdfUrl = trx.pdfUrl
                                if (!pdfUrl.isNullOrBlank()) {
                                    android.widget.Toast.makeText(context, "Invoice PDF tersimpan di server", android.widget.Toast.LENGTH_SHORT).show()
                                }
                                showPdfConfirmDialog = false
                                autoFinishCheckout()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AppPrimaryColor),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("YA", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    }
    }

    if (viewModel.isSubmitting) {
        // Loading Overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.3f)),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = Color.White)
        }
    }

    if (showSwitchOutletConfirmDialog && pendingOutletToSwitch != null) {
        AlertDialog(
            onDismissRequest = {
                showSwitchOutletConfirmDialog = false
                pendingOutletToSwitch = null
            },
            containerColor = Color.White,
            title = { Text("Konfirmasi Ganti Outlet", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
            text = {
                Text(
                    "Keranjang pesanan saat ini akan dikosongkan jika berganti outlet. Lanjutkan berpindah ke ${pendingOutletToSwitch?.name}?",
                    fontSize = 15.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSwitchOutletConfirmDialog = false
                        val target = pendingOutletToSwitch
                        pendingOutletToSwitch = null
                        if (target != null) {
                            switchOutletAction(target)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppPrimaryColor)
                ) {
                    Text("Lanjutkan", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        showSwitchOutletConfirmDialog = false
                        pendingOutletToSwitch = null
                    }
                ) {
                    Text("Batal", color = Color.DarkGray)
                }
            }
        )
    }

    // =============================================================
    // CUSTOMER SELECTION SIDE PANEL (Right Side Overlay with Smooth Animation)
    // =============================================================
    AnimatedVisibility(
        visible = showCustomerPanel,
        enter = fadeIn(animationSpec = androidx.compose.animation.core.tween(durationMillis = 300)),
        exit = fadeOut(animationSpec = androidx.compose.animation.core.tween(durationMillis = 300))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.50f))
                .clickable { showCustomerPanel = false }
        ) {
            AnimatedVisibility(
                visible = showCustomerPanel,
                enter = slideInHorizontally(
                    initialOffsetX = { fullWidth -> fullWidth },
                    animationSpec = androidx.compose.animation.core.tween(
                        durationMillis = 300,
                        easing = androidx.compose.animation.core.FastOutSlowInEasing
                    )
                ),
                exit = slideOutHorizontally(
                    targetOffsetX = { fullWidth -> fullWidth },
                    animationSpec = androidx.compose.animation.core.tween(
                        durationMillis = 300,
                        easing = androidx.compose.animation.core.FastOutSlowInEasing
                    )
                ),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .clickable(enabled = false) {}
            ) {
                CustomerSelectionPanel(
                    customers = viewModel.customers,
                    onCustomerSelected = { customer ->
                        selectedCustomer = customer
                    },
                    onClose = { showCustomerPanel = false },
                    onOpenAddCustomerPanel = {
                        showAddCustomerPanel = true
                    },
                    onEditCustomer = { customer ->
                        customerToEdit = customer
                        showEditCustomerPanel = true
                    }
                )
            }
        }
    }

    // =============================================================
    // ADD CUSTOMER SIDE PANEL (Right Side Overlay with Slide Animation)
    // =============================================================
    AnimatedVisibility(
        visible = showAddCustomerPanel,
        enter = fadeIn(animationSpec = androidx.compose.animation.core.tween(durationMillis = 300)),
        exit = fadeOut(animationSpec = androidx.compose.animation.core.tween(durationMillis = 300))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.50f))
                .clickable { showAddCustomerPanel = false }
        ) {
            AnimatedVisibility(
                visible = showAddCustomerPanel,
                enter = slideInHorizontally(
                    initialOffsetX = { fullWidth -> fullWidth },
                    animationSpec = androidx.compose.animation.core.tween(
                        durationMillis = 300,
                        easing = androidx.compose.animation.core.FastOutSlowInEasing
                    )
                ),
                exit = slideOutHorizontally(
                    targetOffsetX = { fullWidth -> fullWidth },
                    animationSpec = androidx.compose.animation.core.tween(
                        durationMillis = 300,
                        easing = androidx.compose.animation.core.FastOutSlowInEasing
                    )
                ),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .clickable(enabled = false) {}
            ) {
                AddCustomerPanel(
                    existingCustomers = viewModel.customers,
                    customerTypes = viewModel.customerTypes,
                    provinces = viewModel.provinces,
                    regencies = viewModel.regencies,
                    districts = viewModel.districts,
                    isProvincesLoading = viewModel.isProvincesLoading,
                    isRegenciesLoading = viewModel.isRegenciesLoading,
                    isDistrictsLoading = viewModel.isDistrictsLoading,
                    regionError = viewModel.regionError,
                    onLoadProvinces = { viewModel.fetchProvinces() },
                    onSelectProvince = { prov -> viewModel.fetchRegencies(prov.id) },
                    onSelectRegency = { reg -> viewModel.fetchDistricts(reg.id, reg.name) },
                    onClose = {
                        viewModel.resetRegions()
                        showAddCustomerPanel = false
                    },
                    onSubmit = { req ->
                        viewModel.createNewCustomer(
                            request = req,
                            nidOutlet = activeNidOutlet,
                            onError = { message ->
                                android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
                            }
                        ) { newCustomer ->
                            selectedCustomer = newCustomer
                            viewModel.resetRegions()
                            showAddCustomerPanel = false
                            showCustomerPanel = false
                        }
                    }
                )
            }
        }
    }

    // =============================================================
    // EDIT CUSTOMER SIDE PANEL (Right Side Overlay with Slide Animation)
    // =============================================================
    AnimatedVisibility(
        visible = showEditCustomerPanel && customerToEdit != null,
        enter = fadeIn(animationSpec = androidx.compose.animation.core.tween(durationMillis = 300)),
        exit = fadeOut(animationSpec = androidx.compose.animation.core.tween(durationMillis = 300))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.50f))
                .clickable {
                    viewModel.resetRegions()
                    showEditCustomerPanel = false
                    customerToEdit = null
                }
        ) {
            AnimatedVisibility(
                visible = showEditCustomerPanel && customerToEdit != null,
                enter = slideInHorizontally(
                    initialOffsetX = { fullWidth -> fullWidth },
                    animationSpec = androidx.compose.animation.core.tween(
                        durationMillis = 300,
                        easing = androidx.compose.animation.core.FastOutSlowInEasing
                    )
                ),
                exit = slideOutHorizontally(
                    targetOffsetX = { fullWidth -> fullWidth },
                    animationSpec = androidx.compose.animation.core.tween(
                        durationMillis = 300,
                        easing = androidx.compose.animation.core.FastOutSlowInEasing
                    )
                ),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .clickable(enabled = false) {}
            ) {
                AddCustomerPanel(
                    customerToEdit = customerToEdit,
                    existingCustomers = viewModel.customers,
                    customerTypes = viewModel.customerTypes,
                    provinces = viewModel.provinces,
                    regencies = viewModel.regencies,
                    districts = viewModel.districts,
                    isProvincesLoading = viewModel.isProvincesLoading,
                    isRegenciesLoading = viewModel.isRegenciesLoading,
                    isDistrictsLoading = viewModel.isDistrictsLoading,
                    regionError = viewModel.regionError,
                    onLoadProvinces = { viewModel.fetchProvinces() },
                    onSelectProvince = { prov -> viewModel.fetchRegencies(prov.id) },
                    onSelectRegency = { reg -> viewModel.fetchDistricts(reg.id, reg.name) },
                    onClose = {
                        viewModel.resetRegions()
                        showEditCustomerPanel = false
                        customerToEdit = null
                    },
                    onSubmit = { req ->
                        customerToEdit?.let { target ->
                            viewModel.updateCustomer(
                                id = target.id,
                                request = req,
                                nidOutlet = activeNidOutlet,
                                onError = { message ->
                                    android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
                                }
                            ) { updatedCustomer ->
                                if (selectedCustomer?.id == updatedCustomer.id) {
                                    selectedCustomer = updatedCustomer
                                }
                                viewModel.resetRegions()
                                showEditCustomerPanel = false
                                customerToEdit = null
                                showCustomerPanel = false
                            }
                        }
                    }
                )
            }
        }
    }
}

private fun isProductMatchingCategory(
    product: Product,
    selectedCategoryId: String,
    categories: List<Category>
): Boolean {
    if (selectedCategoryId == "all") return true

    val selectedCat = categories.find { it.id == selectedCategoryId }
    val selectedCatName = selectedCat?.name?.trim()?.uppercase() ?: ""

    // 1. Direct ID match
    if (product.categoryId == selectedCategoryId) return true

    // 2. Direct category object ID match
    if (product.category?.id == selectedCategoryId) return true

    // 3. Category Name match
    val productCatName = (categories.find { it.id == product.categoryId }?.name
        ?: product.category?.name)?.trim()?.uppercase() ?: ""

    if (selectedCatName.isNotBlank() && selectedCatName == productCatName) return true

    // 4. Normalized category group matching (handles duplicated IDs across outlets and legacy/dummy IDs)
    fun getNormalizedCategoryGroup(id: String, name: String): String {
        val cleanName = name.trim().uppercase()
        val cleanId = id.trim().lowercase()

        return when {
            cleanName.contains("MAKANAN") || cleanName.contains("FOOD") ||
            cleanId in listOf("food", "1", "6", "7", "8", "9") -> "MAKANAN"

            cleanName.contains("MINUMAN") || cleanName.contains("DRINK") || cleanName.contains("KOPI") || cleanName.contains("COFFEE") ||
            cleanId in listOf("drink", "2", "10", "11", "12", "13") -> "MINUMAN"

            cleanName.contains("SNACK") || cleanName.contains("CAMILAN") || cleanName.contains("CEMILAN") ||
            cleanId in listOf("snack", "camilan", "3", "14", "15", "16", "17") -> "SNACK"

            else -> cleanName.ifBlank { cleanId }
        }
    }

    val selectedGroup = getNormalizedCategoryGroup(selectedCategoryId, selectedCatName)
    val productGroup = getNormalizedCategoryGroup(product.categoryId, productCatName)

    return selectedGroup.isNotBlank() && selectedGroup == productGroup
}

private fun parseManualDiscount(input: String, subtotal: Double): Double {
    if (input.isBlank()) return 0.0
    return try {
        if (input.endsWith("%")) {
            val percent = input.removeSuffix("%").trim().toDoubleOrNull() ?: 0.0
            subtotal * (percent / 100.0)
        } else {
            input.trim().toDoubleOrNull() ?: 0.0
        }
    } catch (e: Exception) {
        0.0
    }
}

private fun formatRawCurrency(amount: Double): String {
    val formatter = NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID"))
    formatter.maximumFractionDigits = 0
    return formatter.format(amount)
}

@Preview(name = "Phone Portrait", showBackground = true, showSystemUi = true)
@Composable
fun HomeScreenPhonePreview() {
    MobileMatahati_POSTheme {
        HomeScreen()
    }
}

@Preview(
    name = "Tablet Landscape Olsera POS",
    device = "spec:width=1280dp,height=800dp,dpi=240",
    showBackground = true,
    showSystemUi = true
)
@Composable
fun HomeScreenTabletPreview() {
    MobileMatahati_POSTheme {
        HomeScreen()
    }
}
