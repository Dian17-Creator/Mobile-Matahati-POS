package id.my.matahati.pos.ui.screen.home

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.NewInstanceFactory.Companion.instance
import androidx.lifecycle.viewModelScope
import id.my.matahati.pos.data.remote.RetrofitClient
import id.my.matahati.pos.data.remote.RegionRetrofitClient
import id.my.matahati.pos.data.remote.Province
import id.my.matahati.pos.data.remote.Regency
import id.my.matahati.pos.data.remote.District
import id.my.matahati.pos.model.Category
import id.my.matahati.pos.model.Customer
import id.my.matahati.pos.model.OrderTypeItem
import id.my.matahati.pos.model.PaymentMethod
import id.my.matahati.pos.model.Product
import id.my.matahati.pos.model.Voucher
import id.my.matahati.pos.model.TransactionRequest
import id.my.matahati.pos.model.TransactionDetailRequest
import id.my.matahati.pos.model.TransactionData
import id.my.matahati.pos.model.TransactionModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val LOAD_FAILED_MESSAGE = "Data belum termuat lengkap. Periksa WiFi lalu tekan Muat Ulang."

class HomeViewModel : ViewModel() {
    val categories = mutableStateListOf<Category>()
    val products = mutableStateListOf<Product>()
    val customers = mutableStateListOf<Customer>()
    val customerTypes = mutableStateListOf<id.my.matahati.pos.model.CustomerTypeDto>()
    val vouchers = mutableStateListOf<Voucher>()
    val paymentMethods = mutableStateListOf<PaymentMethod>()
    private val _orderTypes = MutableStateFlow<List<OrderTypeItem>>(emptyList())

    val orderTypes: StateFlow<List<OrderTypeItem>> = _orderTypes

    // Region / Dependent Dropdown States
    val provinces = mutableStateListOf<Province>()
    val regencies = mutableStateListOf<Regency>()
    val districts = mutableStateListOf<District>()

    var isProvincesLoading by mutableStateOf(false)
        private set
    var isRegenciesLoading by mutableStateOf(false)
        private set
    var isDistrictsLoading by mutableStateOf(false)
        private set

    var regionError by mutableStateOf<String?>(null)
        private set

    private var provincesJob: kotlinx.coroutines.Job? = null
    private var regenciesJob: kotlinx.coroutines.Job? = null
    private var districtsJob: kotlinx.coroutines.Job? = null

    // Transaction States
    var selectedTable by mutableStateOf("")
    var visitorCount by mutableIntStateOf(1)
    var restoTables by mutableStateOf<List<id.my.matahati.pos.model.RestoTableItem>>(emptyList())
    var isRestoTablesLoading by mutableStateOf(false)
    var isSubmitting by mutableStateOf(false)
    var transactionError by mutableStateOf<String?>(null)
    var transactionSuccessMessage by mutableStateOf<String?>(null)
    var lastTransaction by mutableStateOf<TransactionData?>(null)
    var showReceiptDialog by mutableStateOf(false)
    var showShiftNotStartedDialog by mutableStateOf(false)
    var isOrderTypeSelectedByUser by mutableStateOf(true)

    // Kitchen & Check Print States
    var showKitchenPrintDialog by mutableStateOf(false)
    var showCheckPrintDialog by mutableStateOf(false)
    var showSimulatedReceipt by mutableStateOf(false)
    var printChangesCount by mutableStateOf(0)
    var availableStations = mutableStateListOf<String>()
    var selectedStations = mutableStateListOf<String>()
    var receiptTickets = mutableMapOf<String, List<id.my.matahati.pos.model.CartItem>>()
    var currentPrintType by mutableStateOf("")
    var isPrintingFromHistory by mutableStateOf(false)
    var currentPrintTransactionNo by mutableStateOf<String?>(null)
    // Remark yang sudah ditentukan saat konfirmasi cetak (agar tidak bergantung state UI yang bisa berubah/di-reset)
    var currentPrintRemark by mutableStateOf<String?>(null)
    // Keterangan tiket dapur, diisi saat konfirmasi cetak dari sumber yang sama dengan itemnya
    var currentPrintInfo by mutableStateOf(KitchenPrintInfo())
    private var itemsToPrint: List<id.my.matahati.pos.model.CartItem> = emptyList()

    // History States
    val transactionHistory = mutableStateListOf<TransactionModel>()
    var isHistoryLoading by mutableStateOf(false)
        private set

    // Printer States
    var isPrinting by mutableStateOf(false)
    var printerError by mutableStateOf<String?>(null)
    var showPrinterSelection by mutableStateOf(false)
    val pairedDevices = mutableStateListOf<android.bluetooth.BluetoothDevice>()
    var selectedPrinterAddress by mutableStateOf<String?>(null)
        private set

    // Tebus Poin (Loyalty) States
    var loyaltyBalance by mutableStateOf<Double?>(null)
        private set
    var loyaltyRewards by mutableStateOf<List<id.my.matahati.pos.model.LoyaltyRewardDto>>(emptyList())
        private set
    var loyaltyHasPhone by mutableStateOf(true)
        private set
    var loyaltyRedemptionEnabled by mutableStateOf(true)
        private set
    var isLoadingLoyalty by mutableStateOf(false)
        private set
    var loyaltyError by mutableStateOf<String?>(null)
        private set
    /** Naik setiap kali checkout normal berhasil; layar memakainya untuk membersihkan tebusan di keranjang. */
    var checkoutSuccessCount by mutableIntStateOf(0)
        private set
    private var loyaltyFetchJob: kotlinx.coroutines.Job? = null
    private var pendingLoyaltyClientRef: String? = null

    /**
     * Kunci idempotensi percobaan kirim transaksi. Dipertahankan saat gagal/timeout agar kasir yang menekan
     * tombol lagi mengirim kunci yang sama (backend mengembalikan transaksi yang sudah tercatat), dan diganti
     * bila isi request berubah atau setelah sukses.
     */
    private var pendingClientRequestId: String? = null
    private var pendingClientRequestFingerprint: Int? = null

    private fun clientRequestIdFor(request: TransactionRequest): String {
        val fingerprint = request.copy(clientRequestId = null).hashCode()
        val existing = pendingClientRequestId
        if (existing != null && pendingClientRequestFingerprint == fingerprint) return existing
        return java.util.UUID.randomUUID().toString().also {
            pendingClientRequestId = it
            pendingClientRequestFingerprint = fingerprint
        }
    }

    fun clearClientRequestId() {
        pendingClientRequestId = null
        pendingClientRequestFingerprint = null
    }

    /** Gantung pesanan yang belum jelas berhasil atau tidak; berlaku untuk keranjang yang sedang aktif saja. */
    private var pendingHold: PendingHold? = null
    /** Semua draft yang pernah diterima dari server, pembanding untuk mengenali draft yang benar-benar baru. */
    private val seenDraftIds = mutableSetOf<String>()

    /** Dipanggil saat keranjang dikosongkan atau diganti pesanan lain. */
    fun clearPendingHold() {
        pendingHold = null
    }

    fun clearLoyaltyState() {
        loyaltyFetchJob?.cancel()
        loyaltyBalance = null
        loyaltyRewards = emptyList()
        loyaltyHasPhone = true
        loyaltyError = null
        isLoadingLoyalty = false
        pendingLoyaltyClientRef = null
    }

    /** Dipanggil saat daftar tebusan di keranjang berubah, agar percobaan checkout berikutnya memakai referensi baru. */
    fun resetLoyaltyClientRef() {
        pendingLoyaltyClientRef = null
    }

    fun fetchLoyaltyRewards(nidOutlet: String?, customerId: String?) {
        loyaltyFetchJob?.cancel()
        val outletId = nidOutlet?.toIntOrNull()
        val customerIdInt = customerId?.toIntOrNull()
        if (outletId == null || customerIdInt == null) {
            clearLoyaltyState()
            return
        }

        loyaltyFetchJob = viewModelScope.launch {
            isLoadingLoyalty = true
            loyaltyError = null
            try {
                val response = RetrofitClient.apiService.getLoyaltyRewards(outletId, customerIdInt)
                val data = response.body()?.data
                if (response.isSuccessful && response.body()?.success == true && data != null) {
                    loyaltyBalance = data.balance
                    loyaltyRewards = data.rewards
                    loyaltyHasPhone = data.customer?.hasPhone ?: true
                    loyaltyRedemptionEnabled = data.redemptionEnabled
                } else {
                    loyaltyBalance = null
                    loyaltyRewards = emptyList()
                    loyaltyError = response.body()?.message ?: "Gagal memuat poin pelanggan."
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("HomeViewModel", "Gagal memuat reward loyalty: ${e.message}")
                loyaltyBalance = null
                loyaltyRewards = emptyList()
                loyaltyError = "Koneksi gagal saat memuat poin pelanggan."
            } finally {
                isLoadingLoyalty = false
            }
        }
    }

    // Held Orders States (Backend DRAFT Status)
    val heldOrders = mutableStateListOf<TransactionModel>()
    var showHeldOrdersDialog by mutableStateOf(false)
    var currentDraftId by mutableStateOf<String?>(null)
    var savedDraftDpAmount by mutableStateOf<Double?>(null)
    var savedDraftPaymentDualId by mutableStateOf<String?>(null)
    var savedDraftPaymentId by mutableStateOf<String?>(null)
    var showCashierConfirmDialog by mutableStateOf(false)
    var showPaymentScreen by mutableStateOf(false)
    var pendingShowReceipt by mutableStateOf(false)

    // Served By States
    val servedByUsers = mutableStateListOf<id.my.matahati.pos.model.PosUser>()
    var selectedServedBy by mutableStateOf<id.my.matahati.pos.model.PosUser?>(null)
    var showServedByDialog by mutableStateOf(false)

    fun loadServedByUsers(
        outletId: Int?,
        currentUserId: String? = null,
        currentUserName: String? = null
    ) {
        viewModelScope.launch {
            try {
                val validOutlet = if (outletId != null && outletId > 0) outletId else 1
                val response = RetrofitClient.apiService.getPosUsers(validOutlet)
                if (response.isSuccessful && response.body()?.success == true) {
                    val list = response.body()?.data ?: emptyList()
                    servedByUsers.clear()
                    servedByUsers.addAll(list)
                    
                    // Prioritize matching current logged-in user
                    val matchedUser = servedByUsers.find { posUser ->
                        (currentUserId != null && posUser.nidUser.toString() == currentUserId) ||
                        (currentUserName != null && posUser.name.equals(currentUserName, ignoreCase = true))
                    }
                    
                    selectedServedBy = matchedUser ?: servedByUsers.firstOrNull()
                }
            } catch (e: Exception) {
                Log.e("ServedBy", "Gagal mengambil daftar dilayani oleh", e)
            }
        }
    }

    // ===== Ongkos Kirim =====
    var shippingCost by mutableStateOf(0.0)
    var shippingCourier by mutableStateOf("")
    var isShippingLoading by mutableStateOf(false)
    var shippingError by mutableStateOf<String?>(null)
    /** Data pelanggan dari GET /customers/{id}; dipakai sebagai dasar PUT agar field lain tidak terhapus. */
    var shippingCustomerDto by mutableStateOf<id.my.matahati.pos.model.CustomerDto?>(null)

    fun resetShipping() {
        shippingCost = 0.0
        shippingCourier = ""
        shippingError = null
        shippingCustomerDto = null
    }

    fun clearShippingError() {
        shippingError = null
    }

    fun loadCustomerForShipping(customerId: String) {
        isShippingLoading = true
        shippingError = null
        shippingCustomerDto = null
        viewModelScope.launch {
            try {
                val response = RetrofitClient.apiService.getCustomer(customerId)
                val dto = response.body()?.data
                if (response.isSuccessful && dto != null) {
                    shippingCustomerDto = dto
                } else {
                    shippingError = extractErrorMessage(response, "Gagal memuat data pelanggan (${response.code()}).")
                }
            } catch (e: Exception) {
                shippingError = "Koneksi gagal: ${e.localizedMessage}"
            } finally {
                isShippingLoading = false
            }
        }
    }

    /**
     * Simpan perubahan data pelanggan lewat PUT /customers/{id}. Field yang tidak ada di form
     * dikirim ulang dari hasil GET. Form tidak ditutup saat gagal (onSuccess tidak dipanggil).
     */
    fun saveCustomerShipping(
        customerId: String,
        name: String,
        phone: String,
        address: String,
        postalCode: String,
        country: String,
        province: String,
        city: String,
        district: String,
        nidOutlet: String?,
        onSuccess: (id.my.matahati.pos.model.Customer) -> Unit
    ) {
        val base = shippingCustomerDto
        if (base == null) {
            shippingError = "Data pelanggan belum dimuat. Coba lagi."
            return
        }
        isShippingLoading = true
        shippingError = null
        val payload = id.my.matahati.pos.model.CreateCustomerRequest(
            nidType = base.nidType ?: base.type?.nid,
            nidOutlet = base.nidOutlet ?: nidOutlet?.toIntOrNull(),
            name = name.trim(),
            phone = phone.trim().ifEmpty { null },
            email = base.cemail,
            address = address.trim().ifEmpty { null },
            customerType = base.type?.cname ?: base.customerType,
            gender = base.gender,
            membershipNo = base.membershipNo,
            birthDate = base.birthDate,
            notes = base.notes,
            postalCode = postalCode.trim().ifEmpty { null },
            country = country.trim().ifEmpty { null },
            province = province.trim().ifEmpty { null },
            city = city.trim().ifEmpty { null },
            district = district.trim().ifEmpty { null }
        )
        viewModelScope.launch {
            try {
                val response = RetrofitClient.apiService.updateCustomer(customerId, payload)
                if (response.isSuccessful) {
                    val updated = response.body()?.data?.toCustomer() ?: id.my.matahati.pos.model.Customer(
                        id = customerId,
                        nidType = payload.nidType,
                        name = payload.name,
                        phone = payload.phone ?: "",
                        email = payload.email ?: "",
                        address = payload.address ?: "",
                        customerType = payload.customerType ?: "Guest",
                        gender = payload.gender ?: "",
                        membershipNo = payload.membershipNo ?: "",
                        birthDate = payload.birthDate ?: "",
                        notes = payload.notes ?: "",
                        postalCode = payload.postalCode ?: "",
                        country = payload.country ?: "Indonesia",
                        province = payload.province ?: "",
                        city = payload.city ?: "",
                        district = payload.district ?: ""
                    )
                    val index = customers.indexOfFirst { it.id == customerId }
                    if (index >= 0) customers[index] = updated
                    isShippingLoading = false
                    onSuccess(updated)
                } else {
                    shippingError = extractErrorMessage(response, "Gagal menyimpan pelanggan (${response.code()}).")
                    isShippingLoading = false
                }
            } catch (e: Exception) {
                shippingError = "Koneksi gagal: ${e.localizedMessage}"
                isShippingLoading = false
            }
        }
    }

    /**
     * Terapkan ongkir ke keranjang. Jika keranjang berasal dari draft yang sudah tersimpan
     * (currentDraftId), ongkir juga disimpan ke server lewat PUT /pos/transactions/{id}/shipping.
     * Jika gagal, state lokal tidak diubah dan dialog tetap terbuka.
     */
    fun applyShipping(cost: Double, courier: String, onSuccess: () -> Unit) {
        val cleanCourier = courier.trim().take(50)
        val draftId = currentDraftId
        if (draftId == null) {
            shippingCost = cost
            shippingCourier = cleanCourier
            onSuccess()
            return
        }
        isShippingLoading = true
        shippingError = null
        viewModelScope.launch {
            try {
                val response = RetrofitClient.apiService.updateTransactionShipping(
                    draftId,
                    id.my.matahati.pos.model.UpdateShippingRequest(cost, cleanCourier.ifEmpty { null })
                )
                if (response.isSuccessful && response.body()?.success != false) {
                    shippingCost = cost
                    shippingCourier = cleanCourier
                    onSuccess()
                } else {
                    shippingError = extractErrorMessage(response, "Gagal menyimpan ongkos kirim (${response.code()}).")
                }
            } catch (e: Exception) {
                shippingError = "Koneksi gagal: ${e.localizedMessage}"
            } finally {
                isShippingLoading = false
            }
        }
    }

    // Tax Settings & Transaction Category States
    var offlineTaxSetting by mutableStateOf<id.my.matahati.pos.model.TaxSettingItem?>(null)
    var onlineTaxSetting by mutableStateOf<id.my.matahati.pos.model.TaxSettingItem?>(null)
    var isManualTaxExempt by mutableStateOf(false)
    var activeTransactionCategory by mutableStateOf("OFFLINE")

    val activeTaxSetting: id.my.matahati.pos.model.TaxSettingItem?
        get() = if (activeTransactionCategory.equals("ONLINE", ignoreCase = true)) onlineTaxSetting else offlineTaxSetting

    fun loadTransactionCategoryFromPrefs(context: android.content.Context, userOutlets: List<id.my.matahati.pos.model.OutletItem> = emptyList()) {
        if (userOutlets.isNotEmpty()) {
            resolveAndSwitchOutletByMode(context, userOutlets)
        }
    }

    fun resolveAndSwitchOutletByMode(context: android.content.Context, userOutlets: List<id.my.matahati.pos.model.OutletItem>) {
        if (userOutlets.isEmpty()) return
        val prefs = context.getSharedPreferences("pos_prefs", android.content.Context.MODE_PRIVATE)
        val tabletMode = prefs.getString("default_transaction_mode", "OFFLINE") ?: "OFFLINE"

        val matchingOutlet = userOutlets.find { outlet ->
            val tType = outlet.transactionType?.uppercase() ?: ""
            if (tType.isNotBlank()) {
                tType == tabletMode.uppercase()
            } else {
                if (tabletMode.equals("ONLINE", ignoreCase = true)) {
                    outlet.name.contains("BLTR", ignoreCase = true) || outlet.name.contains("ONLINE", ignoreCase = true)
                } else {
                    !outlet.name.contains("BLTR", ignoreCase = true) && !outlet.name.contains("ONLINE", ignoreCase = true)
                }
            }
        } ?: userOutlets.firstOrNull()

        if (matchingOutlet != null && matchingOutlet.id != activeOutletId) {
            val newOutletIdStr = matchingOutlet.id.toString()
            val newOutletName = matchingOutlet.name
            activeOutletId = matchingOutlet.id
            prefs.edit()
                .putString("nid_outlet", newOutletIdStr)
                .putString("outlet_name", newOutletName)
                .apply()
            loadTaxSettings(matchingOutlet.id)
            fetchProducts(newOutletIdStr)
            loadOrderTypes(matchingOutlet.id)
            fetchVouchers(matchingOutlet.id)
            fetchPaymentMethods(matchingOutlet.id)
        }
    }

    fun loadTaxSettings(outletId: Int?) {
        viewModelScope.launch {
            try {
                val response = RetrofitClient.apiService.getTaxSettings(outletId)
                if (response.isSuccessful && response.body()?.success == true) {
                    val data = response.body()?.data
                    offlineTaxSetting = data?.offline
                    onlineTaxSetting = data?.online
                    if (!data?.outletTransactionType.isNullOrBlank()) {
                        activeTransactionCategory = data!!.outletTransactionType!!.uppercase()
                    }
                }
            } catch (e: Exception) {
                Log.e("HomeViewModel", "Gagal memuat tax settings", e)
            }
        }
    }

    var passKeySetting by mutableStateOf<id.my.matahati.pos.model.PassKeySettingItem?>(null)
        private set

    fun loadPassKeySettings(outletId: Int?) {
        val targetOutlet = outletId ?: activeOutletId ?: 1
        viewModelScope.launch {
            try {
                val response = RetrofitClient.apiService.getPassKeySettings(targetOutlet)
                if (response.isSuccessful && response.body()?.success == true) {
                    passKeySetting = response.body()?.data
                    Log.d("PassKeySettings", "PassKey Settings Loaded: unpaid=${passKeySetting?.isUnpaidActive}, paid=${passKeySetting?.isPaidActive}")
                } else {
                    Log.e("PassKeySettings", "Failed loading settings: ${response.code()} ${response.message()}")
                }
            } catch (e: Exception) {
                Log.e("PassKeySettings", "Gagal memuat passkey settings", e)
            }
        }
    }

    fun isPassKeyRequired(
        isPaid: Boolean,
        roleCashier: Boolean,
        roleOwner: Boolean,
        roleSpv: Boolean
    ): Boolean {
        val isPureCashier = roleCashier && !roleOwner && !roleSpv
        if (!isPureCashier) return false

        val setting = passKeySetting ?: return true
        return if (isPaid) {
            setting.isPaidActive
        } else {
            setting.isUnpaidActive
        }
    }

    fun clearPassKeyError() {
        transactionError = null
        voidRefundError = null
    }

    private fun extractErrorMessage(response: retrofit2.Response<*>, fallback: String): String {
        val errorBodyStr = try {
            response.errorBody()?.string()
        } catch (e: Exception) {
            null
        }

        if (!errorBodyStr.isNullOrBlank()) {
            try {
                val json = org.json.JSONObject(errorBodyStr)
                var parsedError = json.optString("message", "")

                if (json.has("errors")) {
                    val errorsObj = json.getJSONObject("errors")
                    val errorList = mutableListOf<String>()
                    val keys = errorsObj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val errorArray = errorsObj.getJSONArray(key)
                        for (i in 0 until errorArray.length()) {
                            errorList.add(errorArray.getString(i))
                        }
                    }
                    if (errorList.isNotEmpty()) {
                        parsedError = errorList.joinToString("\n")
                    }
                }
                if (parsedError.isNotBlank()) {
                    return parsedError
                }
            } catch (e: Exception) {
                return "Error Code: ${response.code()}\n${errorBodyStr}"
            }
        }
        return fallback
    }

    private var heldOrdersJob: kotlinx.coroutines.Job? = null

    fun fetchHeldOrders(nidOutlet: String?) {
        // Batalkan fetch sebelumnya agar respons lama tidak menimpa hasil terbaru.
        heldOrdersJob?.cancel()
        heldOrdersJob = viewModelScope.launch {
            try {
                // Minta hanya status DRAFT dari server. Sebelumnya seluruh riwayat outlet (lengkap dengan
                // detail/produk/combo) ditarik lalu disaring di aplikasi, sehingga lambat dan rawan timeout.
                // Backend menentukan kategori ONLINE/OFFLINE dari outlet, jadi cukup satu request.
                val response = RetrofitClient.apiService.getTransactions(
                    outletId = nidOutlet,
                    status = "DRAFT"
                )
                // Jika request gagal, pertahankan daftar yang ada (jangan dikosongkan).
                if (response.isSuccessful && response.body()?.success == true) {
                    val drafts = response.body()?.data.orEmpty()
                        .filter { it.status.trim().uppercase() == "DRAFT" }
                        .distinctBy { it.id }
                        // Draft yang sedang dibuka di keranjang jangan muncul lagi oleh refresh yang terlambat.
                        .filter { it.id != currentDraftId }
                        .sortedByDescending { it.transactionDate }
                    heldOrders.clear()
                    heldOrders.addAll(drafts)
                    seenDraftIds.addAll(drafts.map { it.id })
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("HeldOrders", "Error fetching DRAFT orders: ${e.message}", e)
            }
        }
    }

    fun removeHeldOrderLocal(id: String) {
        heldOrders.removeAll { it.id == id }
    }


    fun deleteHeldOrder(context: android.content.Context? = null, id: String, nidOutlet: String?) {
        removeHeldOrderLocal(id)
        viewModelScope.launch {
            try {
                val response = RetrofitClient.apiService.deleteTransaction(id)
                if (response.isSuccessful) {
                    Log.d("HeldOrders", "Draft order $id successfully deleted.")
                } else {
                    Log.e("HeldOrders", "Failed to delete draft order $id: code=${response.code()} error=${response.errorBody()?.string()}")
                }
                fetchHeldOrders(nidOutlet)
            } catch (e: Exception) {
                Log.e("HeldOrders", "Error deleting draft: ${e.message}", e)
            }
        }
    }

    var isLoading by mutableStateOf(false)
        private set
    var imageReloadKey by mutableStateOf(0)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    private var fetchDataJob: kotlinx.coroutines.Job? = null
    private var loadedOutletId: String? = null

    fun clearErrorMessage() {
        errorMessage = null
    }

    init {
        // Data loading is handled by LaunchedEffect(nidOutlet) in HomeScreen with proper outletId
    }

    fun loadPrinterSettings(context: android.content.Context) {
        val prefs = context.getSharedPreferences("printer_prefs", android.content.Context.MODE_PRIVATE)
        selectedPrinterAddress = prefs.getString("selected_printer_address", null)
    }

    fun savePrinterSettings(context: android.content.Context, address: String) {
        val prefs = context.getSharedPreferences("printer_prefs", android.content.Context.MODE_PRIVATE)
        prefs.edit().putString("selected_printer_address", address).apply()
        selectedPrinterAddress = address
    }

    fun openPrinterSelection(printerManager: id.my.matahati.pos.data.printer.BluetoothPrinterManager) {
        pairedDevices.clear()
        pairedDevices.addAll(printerManager.getPairedDevices())
        showPrinterSelection = true
    }

    fun selectPrinter(context: android.content.Context, deviceAddress: String) {
        savePrinterSettings(context, deviceAddress)
        showPrinterSelection = false
    }

    val savedPrinters = mutableStateListOf<id.my.matahati.pos.model.LocalPrinter>()

    fun loadSavedPrinters(context: android.content.Context) {
        savedPrinters.clear()
        savedPrinters.addAll(id.my.matahati.pos.data.repository.PrinterRepository(context).getPrinters())
    }

    fun printReceipt(
        context: android.content.Context,
        data: TransactionData,
        cashierName: String,
        savedOutletName: String? = null
    ) {
        val repo = id.my.matahati.pos.data.repository.PrinterRepository(context)
        val printers = repo.getPrinters()
        val receiptPrinter = printers.find { it.role == id.my.matahati.pos.model.PrinterRole.RECEIPT }

        if (receiptPrinter == null) {
            printerError = "Printer Struk Kasir (RECEIPT) belum dikonfigurasi di Pengaturan."
            return
        }

        isPrinting = true
        printerError = null

        val categoryStr = data.transaction?.transactionCategory ?: activeTransactionCategory
        val taxSetting = if (categoryStr.equals("ONLINE", ignoreCase = true)) onlineTaxSetting else offlineTaxSetting

        viewModelScope.launch {
            val connectionManager = id.my.matahati.pos.data.printer.PrinterConnectionManager(context)
            val formatter = id.my.matahati.pos.data.printer.EscPosFormatter()
            val receiptBytes = formatter.formatReceipt(
                data = data,
                cashierName = cashierName,
                savedOutletName = savedOutletName,
                isOrderTypeSelected = isOrderTypeSelectedByUser,
                paymentMethods = paymentMethods,
                taxSetting = taxSetting,
                autoCut = receiptPrinter?.autoCut ?: true,
                products = products
            )

            val result = connectionManager.printData(receiptPrinter, receiptBytes)
            if (result.isFailure) {
                printerError = "Gagal mencetak struk:${result.exceptionOrNull()?.message ?: "Cek koneksi printer"}"
            }
            isPrinting = false
        }
    }

    fun printCheckReceipt(
        context: android.content.Context,
        cartItems: List<id.my.matahati.pos.model.CartItem>,
        orderType: String,
        cashierName: String,
        customerName: String? = null,
        tableName: String? = null,
        discountAmount: Double = 0.0,
        taxAmount: Double = 0.0,
        paxCount: Int = 1
    ) {
        val repo = id.my.matahati.pos.data.repository.PrinterRepository(context)
        val printers = repo.getPrinters()
        val receiptPrinter = printers.find { it.role == id.my.matahati.pos.model.PrinterRole.RECEIPT }

        if (receiptPrinter == null) {
            printerError = "Printer Struk Kasir (RECEIPT) belum dikonfigurasi di Pengaturan."
            return
        }

        isPrinting = true
        printerError = null

        val taxSetting = if (activeTransactionCategory.equals("ONLINE", ignoreCase = true)) onlineTaxSetting else offlineTaxSetting

        viewModelScope.launch {
            val connectionManager = id.my.matahati.pos.data.printer.PrinterConnectionManager(context)
            val formatter = id.my.matahati.pos.data.printer.EscPosFormatter()
            val checkBytes = formatter.formatCheckPrint(
                cartItems = cartItems,
                orderType = orderType,
                cashierName = cashierName,
                customerName = customerName,
                tableName = tableName,
                discountAmount = discountAmount,
                taxAmount = taxAmount,
                shippingCost = shippingCost,
                paxCount = paxCount,
                taxSetting = taxSetting,
                autoCut = receiptPrinter?.autoCut ?: true
            )

            val result = connectionManager.printData(receiptPrinter, checkBytes)
            if (result.isFailure) {
                printerError = "Gagal mencetak periksa: ${result.exceptionOrNull()?.message ?: "Cek koneksi printer"}"
            } else {
                closeCheckPrintDialog()
            }
            isPrinting = false
        }
    }

    fun openCheckPrintDialog() {
        showCheckPrintDialog = true
    }

    fun closeCheckPrintDialog() {
        showCheckPrintDialog = false
    }

    fun testPrint(context: android.content.Context) {
        val address = selectedPrinterAddress
        if (address == null) {
            printerError = "Printer belum dipilih."
            return
        }

        isPrinting = true
        printerError = null

        viewModelScope.launch {
            val printerManager = id.my.matahati.pos.data.printer.BluetoothPrinterManager(context)
            val formatter = id.my.matahati.pos.data.printer.EscPosFormatter()
            val testBytes = formatter.formatTestPrint()
            
            val result = printerManager.printData(address, testBytes)
            if (result.isFailure) {
                printerError = "Test print gagal: ${result.exceptionOrNull()?.message}"
            }
            isPrinting = false
        }
    }

    /** Notif kecil di bawah layar sebagai penanda hasil cetak dapur/bar; [error] null berarti berhasil. */
    private fun showKitchenPrintToast(context: android.content.Context, error: String?) {
        android.widget.Toast.makeText(
            context.applicationContext,
            error ?: "Cetak dapur/bar berhasil",
            if (error == null) android.widget.Toast.LENGTH_SHORT else android.widget.Toast.LENGTH_LONG
        ).show()
    }

    fun printKitchenTickets(
        context: android.content.Context,
        tickets: Map<String, List<id.my.matahati.pos.model.CartItem>>
    ) {
        val repo = id.my.matahati.pos.data.repository.PrinterRepository(context)
        val printers = repo.getPrinters()
        
        val kitchenPrinter = printers.find { it.role == id.my.matahati.pos.model.PrinterRole.KITCHEN }
        val barPrinter = printers.find { it.role == id.my.matahati.pos.model.PrinterRole.BAR }

        val hasDapurItems = tickets["DAPUR"]?.isNotEmpty() == true
        val hasBarItems = tickets["BAR"]?.isNotEmpty() == true

        if (hasDapurItems && kitchenPrinter == null) {
            printerError = "Printer Dapur (KITCHEN) belum dikonfigurasi di Pengaturan."
            showKitchenPrintToast(context, printerError)
            return
        }
        if (hasBarItems && barPrinter == null) {
            printerError = "Printer Bar (BAR) belum dikonfigurasi di Pengaturan."
            showKitchenPrintToast(context, printerError)
            return
        }

        if (tickets.isEmpty()) {
            printerError = "Tidak ada tiket untuk dicetak."
            showKitchenPrintToast(context, printerError)
            return
        }

        isPrinting = true
        printerError = null

        viewModelScope.launch {
            try {
                val connectionManager = id.my.matahati.pos.data.printer.PrinterConnectionManager(context)
                val formatter = id.my.matahati.pos.data.printer.EscPosFormatter()

                var anyFailure = false
                val errors = mutableListOf<String>()
                val actualTrxNo = currentPrintTransactionNo?.ifBlank { null }
                val trxNo = actualTrxNo ?: "001"
                val info = currentPrintInfo
                var isFirstStation = true

                tickets.forEach { (station, items) ->
                    if (items.isNotEmpty()) {
                        val targetPrinter = if (station.uppercase() == "BAR") barPrinter else kitchenPrinter
                        if (targetPrinter != null) {
                            if (!isFirstStation) {
                                kotlinx.coroutines.delay(2000) // Delay cetak antar printer
                            }
                            isFirstStation = false

                            if (station.uppercase() == "BAR") {
                                val combinedBarBytes = mutableListOf<Byte>()
                                items.forEach { item ->
                                    val repeatCount = item.quantity.coerceAtLeast(1)
                                    repeat(repeatCount) {
                                        val labelBytes = formatter.formatBarItemLabel(
                                            item = item,
                                            // Tanpa nomor transaksi asli, jangan cetak "001" palsu: baris "No:" dibiarkan kosong.
                                            transactionNo = actualTrxNo.orEmpty(),
                                            remark = currentPrintRemark,
                                            printType = currentPrintType,
                                            autoCut = targetPrinter.autoCut
                                        )
                                        combinedBarBytes.addAll(labelBytes.toList())
                                    }
                                }
                                if (combinedBarBytes.isNotEmpty()) {
                                    val result = connectionManager.printData(targetPrinter, combinedBarBytes.toByteArray())
                                    if (result.isFailure) {
                                        anyFailure = true
                                        errors.add("BAR: ${result.exceptionOrNull()?.message}")
                                    }
                                }
                            } else {
                                val singleStationTicket = mapOf(station to items)
                                val bytes = formatter.formatKitchenTicket(
                                    tickets = singleStationTicket,
                                    transactionNo = trxNo,
                                    customerName = info.customerName,
                                    tableName = info.tableName,
                                    orderType = info.orderType,
                                    paxCount = 1,
                                    orderNote = info.orderNote,
                                    remark = currentPrintRemark,
                                    printType = currentPrintType,
                                    autoCut = targetPrinter.autoCut
                                )
                                val result = connectionManager.printData(targetPrinter, bytes)
                                if (result.isFailure) {
                                    anyFailure = true
                                    errors.add("Station $station: ${result.exceptionOrNull()?.message}")
                                }
                            }
                        } else {
                            anyFailure = true
                            errors.add("Printer untuk station $station belum diatur.")
                        }
                    }
                }

                if (anyFailure) {
                    printerError = "Gagal mencetak pesanan: ${errors.joinToString(", ")}"
                    showKitchenPrintToast(context, printerError)
                } else {
                    showKitchenPrintToast(context, null)
                }
            } catch (e: Throwable) {
                Log.e("HomeViewModel", "Gagal mencetak tiket dapur/bar: ${e.message}", e)
                printerError = "Terjadi kesalahan saat mencetak: ${e.message}"
                showKitchenPrintToast(context, printerError)
            } finally {
                isPrinting = false
            }
        }
    }

    fun fetchProducts(nidOutlet: String?, customerId: String? = null) {
        viewModelScope.launch {
            try {
                val prodResponse = RetrofitClient.apiService.getProducts(
                    outletId = nidOutlet,
                    customerId = customerId
                )
                if (prodResponse.isSuccessful && prodResponse.body()?.success == true) {
                    val dtos = prodResponse.body()?.data ?: emptyList()
                    val fetchedProducts = dtos.map { it.toProduct(categories) }
                    products.clear()
                    products.addAll(fetchedProducts)
                    remapProductsWithCategories()
                }
            } catch (e: Exception) {
                Log.e("HomeViewModel", "Gagal memuat produk: ${e.message}", e)
            }
        }
    }

    private fun remapProductsWithCategories() {
        if (products.isNotEmpty() && categories.isNotEmpty()) {
            for (i in products.indices) {
                val prod = products[i]
                val matchedCategory = categories.find { it.id == prod.categoryId }
                val newStation = Product.getStationForCategoryId(
                    categoryId = prod.categoryId,
                    categoryName = matchedCategory?.name,
                    productName = prod.name
                )

                if (matchedCategory != null && (prod.category != matchedCategory || prod.stationName != newStation)) {
                    products[i] = prod.copy(
                        category = matchedCategory,
                        stationName = newStation
                    )
                } else if (prod.stationName != newStation) {
                    products[i] = prod.copy(
                        stationName = newStation
                    )
                }
            }
        }
    }

    fun fetchData(nidOutlet: String? = null, customerId: String? = null) {
        fetchDataJob?.cancel()
        // Data outlet lain tidak boleh tersisa. Untuk outlet yang sama, data terakhir dipertahankan bila gagal.
        if (loadedOutletId != nidOutlet) {
            loadedOutletId = nidOutlet
            categories.clear()
            products.clear()
            customers.clear()
        }
        // Gambar produk yang gagal dimuat dicoba lagi setiap muat ulang.
        imageReloadKey++
        fetchDataJob = viewModelScope.launch {
            isLoading = true
            errorMessage = null
            try {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    RetrofitClient.dropIdleConnections()
                }
                val outletIdInt = nidOutlet?.toIntOrNull()
                loadTaxSettings(outletIdInt)
                loadPassKeySettings(outletIdInt)
                fetchRestoTables(nidOutlet)
                fetchVouchers(outletIdInt)
                fetchPaymentMethods(outletIdInt)

                // Fetch Categories
                val catResponse = RetrofitClient.apiService.getCategories(outletId = outletIdInt)
                if (!catResponse.isSuccessful || catResponse.body()?.success != true) {
                    errorMessage = LOAD_FAILED_MESSAGE
                }
                if (catResponse.isSuccessful && catResponse.body()?.success == true) {
                    val dtos = catResponse.body()?.data ?: emptyList()
                    val fetchedCategories = mutableListOf<Category>(
                        Category(id = "all", name = "Semua Kategori")
                    )
                    fetchedCategories.addAll(dtos.map { it.toCategory() })
                    categories.clear()
                    categories.addAll(fetchedCategories)
                    remapProductsWithCategories()
                }

                // Fetch Products per Outlet
                val prodResponse = RetrofitClient.apiService.getProducts(outletId = nidOutlet, customerId = customerId)
                if (!prodResponse.isSuccessful || prodResponse.body()?.success != true) {
                    errorMessage = LOAD_FAILED_MESSAGE
                }
                if (prodResponse.isSuccessful && prodResponse.body()?.success == true) {
                    val dtos = prodResponse.body()?.data ?: emptyList()
                    val fetchedProducts = dtos.map { it.toProduct(categories) }
                    products.clear()
                    products.addAll(fetchedProducts)
                    remapProductsWithCategories()
                }

                // Fetch Customers
                val custResponse = RetrofitClient.apiService.getCustomers(outletId = outletIdInt)
                if (!custResponse.isSuccessful || custResponse.body()?.success != true) {
                    errorMessage = LOAD_FAILED_MESSAGE
                }
                if (custResponse.isSuccessful && custResponse.body()?.success == true) {
                    val dtos = custResponse.body()?.data ?: emptyList()
                    val fetchedCustomers = dtos.map { it.toCustomer() }
                    customers.clear()
                    customers.addAll(fetchedCustomers)
                }

                // Fetch Customer Types
                try {
                    val custTypeResponse = RetrofitClient.apiService.getCustomerTypes(outletId = outletIdInt)
                    if (custTypeResponse.isSuccessful && custTypeResponse.body()?.success == true) {
                        val types = custTypeResponse.body()?.data ?: emptyList()
                        customerTypes.clear()
                        customerTypes.addAll(types)
                    }
                } catch (e: Exception) {
                    Log.e("HomeViewModel", "Gagal memuat customer types: ${e.message}")
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("HomeViewModel", "Gagal memuat data: ${e.message}", e)
                errorMessage = LOAD_FAILED_MESSAGE
            } finally {
                // Job yang dibatalkan tidak boleh mematikan loading milik job penggantinya.
                if (isActive) isLoading = false
            }
        }
    }

    private val defaultProvinces = listOf(
        Province("35", "JAWA TIMUR"),
        Province("32", "JAWA BARAT"),
        Province("33", "JAWA TENGAH"),
        Province("31", "DKI JAKARTA"),
        Province("36", "BANTEN"),
        Province("34", "DI YOGYAKARTA"),
        Province("51", "BALI"),
        Province("12", "SUMATERA UTARA"),
        Province("16", "SUMATERA SELATAN"),
        Province("14", "RIAU"),
        Province("18", "LAMPUNG"),
        Province("64", "KALIMANTAN TIMUR"),
        Province("61", "KALIMANTAN BARAT"),
        Province("63", "KALIMANTAN SELATAN"),
        Province("73", "SULAWESI SELATAN"),
        Province("71", "SULAWESI UTARA"),
        Province("11", "ACEH"),
        Province("13", "SUMATERA BARAT"),
        Province("15", "JAMBI"),
        Province("17", "BENGKULU"),
        Province("19", "KEPULAUAN BANGKA BELITUNG"),
        Province("21", "KEPULAUAN RIAU"),
        Province("52", "NUSA TENGGARA BARAT"),
        Province("53", "NUSA TENGGARA TIMUR"),
        Province("62", "KALIMANTAN TENGAH"),
        Province("65", "KALIMANTAN UTARA"),
        Province("72", "SULAWESI TENGAH"),
        Province("74", "SULAWESI TENGGARA"),
        Province("75", "GORONTALO"),
        Province("76", "SULAWESI BARAT"),
        Province("81", "MALUKU"),
        Province("82", "MALUKU UTARA"),
        Province("91", "PAPUA BARAT"),
        Province("94", "PAPUA")
    )

    private val jawaTimurRegencies = listOf(
        Regency("3501", "35", "KABUPATEN PACITAN"),
        Regency("3502", "35", "KABUPATEN PONOROGO"),
        Regency("3503", "35", "KABUPATEN TRENGGALEK"),
        Regency("3504", "35", "KABUPATEN TULUNGAGUNG"),
        Regency("3505", "35", "KABUPATEN BLITAR"),
        Regency("3506", "35", "KABUPATEN KEDIRI"),
        Regency("3507", "35", "KABUPATEN MALANG"),
        Regency("3508", "35", "KABUPATEN LUMAJANG"),
        Regency("3509", "35", "KABUPATEN JEMBER"),
        Regency("3510", "35", "KABUPATEN BANYUWANGI"),
        Regency("3511", "35", "KABUPATEN BONDOWOSO"),
        Regency("3512", "35", "KABUPATEN SITUBONDO"),
        Regency("3513", "35", "KABUPATEN PROBOLINGGO"),
        Regency("3514", "35", "KABUPATEN PASURUAN"),
        Regency("3515", "35", "KABUPATEN SIDOARJO"),
        Regency("3516", "35", "KABUPATEN MOJOKERTO"),
        Regency("3517", "35", "KABUPATEN JOMBANG"),
        Regency("3518", "35", "KABUPATEN NGANJUK"),
        Regency("3519", "35", "KABUPATEN MADIUN"),
        Regency("3520", "35", "KABUPATEN MAGETAN"),
        Regency("3521", "35", "KABUPATEN NGAWI"),
        Regency("3522", "35", "KABUPATEN BOJONEGORO"),
        Regency("3523", "35", "KABUPATEN TUBAN"),
        Regency("3524", "35", "KABUPATEN LAMONGAN"),
        Regency("3525", "35", "KABUPATEN GRESIK"),
        Regency("3526", "35", "KABUPATEN BANGKALAN"),
        Regency("3527", "35", "KABUPATEN SAMPANG"),
        Regency("3528", "35", "KABUPATEN PAMEKASAN"),
        Regency("3529", "35", "KABUPATEN SUMENEP"),
        Regency("3571", "35", "KOTA KEDIRI"),
        Regency("3572", "35", "KOTA BLITAR"),
        Regency("3573", "35", "KOTA MALANG"),
        Regency("3574", "35", "KOTA PROBOLINGGO"),
        Regency("3575", "35", "KOTA PASURUAN"),
        Regency("3576", "35", "KOTA MOJOKERTO"),
        Regency("3577", "35", "KOTA MADIUN"),
        Regency("3578", "35", "KOTA SURABAYA"),
        Regency("3579", "35", "KOTA BATU")
    )

    fun fetchProvinces() {
        if (provinces.isNotEmpty()) return
        provincesJob?.cancel()
        provincesJob = viewModelScope.launch {
            isProvincesLoading = true
            regionError = null
            try {
                Log.d("RegionFetch", "Fetching provinces from Primary Emsifa API...")
                val list = try {
                    RegionRetrofitClient.regionApiService.getProvinces()
                } catch (e1: Exception) {
                    if (e1 is kotlinx.coroutines.CancellationException) throw e1
                    Log.w("RegionFetch", "Primary Emsifa provinces failed: ${e1.message}, trying Secondary Ibnux API")
                    RegionRetrofitClient.secondaryRegionApiService.getProvinces()
                }
                provinces.clear()
                if (list.isNotEmpty()) {
                    provinces.addAll(list)
                } else {
                    provinces.addAll(defaultProvinces)
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Log.e("RegionFetch", "Gagal load provinsi dari kedua API: ${e.message}", e)
                regionError = "Gagal memuat daftar provinsi: ${e.localizedMessage}"
                provinces.clear()
                provinces.addAll(defaultProvinces)
            } finally {
                isProvincesLoading = false
            }
        }
    }

    private val jawaTengahRegencies = listOf(
        Regency("3374", "33", "KOTA SEMARANG"),
        Regency("3322", "33", "KABUPATEN SEMARANG"),
        Regency("3371", "33", "KOTA MAGELANG"),
        Regency("3308", "33", "KABUPATEN MAGELANG"),
        Regency("3372", "33", "KOTA SURAKARTA"),
        Regency("3309", "33", "KABUPATEN BOYOLALI"),
        Regency("3310", "33", "KABUPATEN KLATEN"),
        Regency("3311", "33", "KABUPATEN SUKOHARJO"),
        Regency("3312", "33", "KABUPATEN WONOGIRI"),
        Regency("3313", "33", "KABUPATEN KARANGANYAR"),
        Regency("3314", "33", "KABUPATEN SRAGEN"),
        Regency("3315", "33", "KABUPATEN GROBOGAN"),
        Regency("3316", "33", "KABUPATEN BLORA"),
        Regency("3317", "33", "KABUPATEN REMBANG"),
        Regency("3318", "33", "KABUPATEN PATI"),
        Regency("3319", "33", "KABUPATEN KUDUS"),
        Regency("3320", "33", "KABUPATEN JEPARA"),
        Regency("3321", "33", "KABUPATEN DEMAK"),
        Regency("3323", "33", "KABUPATEN TEMANGGUNG"),
        Regency("3324", "33", "KABUPATEN KENDAL"),
        Regency("3325", "33", "KABUPATEN BATANG"),
        Regency("3326", "33", "KABUPATEN PEKALONGAN"),
        Regency("3375", "33", "KOTA PEKALONGAN"),
        Regency("3327", "33", "KABUPATEN PEMALANG"),
        Regency("3328", "33", "KABUPATEN TEGAL"),
        Regency("3376", "33", "KOTA TEGAL"),
        Regency("3329", "33", "KABUPATEN BREBES"),
        Regency("3302", "33", "KABUPATEN BANYUMAS"),
        Regency("3303", "33", "KABUPATEN PURBALINGGA"),
        Regency("3304", "33", "KABUPATEN BANJARNEGARA"),
        Regency("3305", "33", "KABUPATEN KEBUMEN"),
        Regency("3306", "33", "KABUPATEN PURWOREJO"),
        Regency("3373", "33", "KOTA SALATIGA")
    )

    private val jawaBaratRegencies = listOf(
        Regency("3273", "32", "KOTA BANDUNG"),
        Regency("3204", "32", "KABUPATEN BANDUNG"),
        Regency("3217", "32", "KABUPATEN BANDUNG BARAT"),
        Regency("3277", "32", "KOTA CIMAHI"),
        Regency("3271", "32", "KOTA BOGOR"),
        Regency("3201", "32", "KABUPATEN BOGOR"),
        Regency("3276", "32", "KOTA DEPOK"),
        Regency("3275", "32", "KOTA BEKASI"),
        Regency("3216", "32", "KABUPATEN BEKASI"),
        Regency("3215", "32", "KABUPATEN KARAWANG"),
        Regency("3214", "32", "KABUPATEN PURWAKARTA"),
        Regency("3213", "32", "KABUPATEN SUBANG"),
        Regency("3202", "32", "KABUPATEN SUKABUMI"),
        Regency("3272", "32", "KOTA SUKABUMI"),
        Regency("3203", "32", "KABUPATEN CIANJUR"),
        Regency("3205", "32", "KABUPATEN GARUT"),
        Regency("3206", "32", "KABUPATEN TASIKMALAYA"),
        Regency("3278", "32", "KOTA TASIKMALAYA"),
        Regency("3207", "32", "KABUPATEN CIAMIS"),
        Regency("3279", "32", "KOTA BANJAR"),
        Regency("3218", "32", "KABUPATEN PANGANDARAN"),
        Regency("3208", "32", "KABUPATEN KUNINGAN"),
        Regency("3209", "32", "KABUPATEN CIREBON"),
        Regency("3274", "32", "KOTA CIREBON"),
        Regency("3210", "32", "KABUPATEN MAJALENGKA"),
        Regency("3212", "32", "KABUPATEN INDRAMAYU"),
        Regency("3211", "32", "KABUPATEN SUMEDANG")
    )

    private val dkiJakartaRegencies = listOf(
        Regency("3174", "31", "KOTA JAKARTA SELATAN"),
        Regency("3172", "31", "KOTA JAKARTA TIMUR"),
        Regency("3173", "31", "KOTA JAKARTA PUSAT"),
        Regency("3175", "31", "KOTA JAKARTA BARAT"),
        Regency("3171", "31", "KOTA JAKARTA UTARA"),
        Regency("3101", "31", "KABUPATEN KEPULAUAN SERIBU")
    )

    private val jogjaRegencies = listOf(
        Regency("3471", "34", "KOTA YOGYAKARTA"),
        Regency("3404", "34", "KABUPATEN SLEMAN"),
        Regency("3402", "34", "KABUPATEN BANTUL"),
        Regency("3403", "34", "KABUPATEN GUNUNGKIDUL"),
        Regency("3401", "34", "KABUPATEN KULON PROGO")
    )

    private fun getFallbackRegencies(provinceId: String): List<Regency> {
        val cleanId = provinceId.replace(".", "")
        return when (cleanId) {
            "35" -> jawaTimurRegencies
            "33" -> jawaTengahRegencies
            "32" -> jawaBaratRegencies
            "31" -> dkiJakartaRegencies
            "34" -> jogjaRegencies
            else -> listOf(
                Regency("${cleanId}01", cleanId, "KOTA UTAMA"),
                Regency("${cleanId}02", cleanId, "KABUPATEN PUSAT")
            )
        }
    }

    fun fetchRegencies(provinceId: String) {
        regenciesJob?.cancel()
        districtsJob?.cancel()
        regencies.clear()
        districts.clear()
        if (provinceId.isBlank()) return

        regenciesJob = viewModelScope.launch {
            isRegenciesLoading = true
            regionError = null
            val cleanId = provinceId.replace(".", "")
            val dottedId = cleanId

            try {
                Log.d("RegionFetch", "Fetching regencies for provinceId=$provinceId (clean=$cleanId)...")
                val list = try {
                    RegionRetrofitClient.regionApiService.getRegencies(cleanId)
                } catch (e1: Exception) {
                    if (e1 is kotlinx.coroutines.CancellationException) throw e1
                    Log.w("RegionFetch", "Primary API regencies failed for $cleanId: ${e1.message}, trying secondary API")
                    RegionRetrofitClient.secondaryRegionApiService.getRegencies(dottedId)
                }

                regencies.clear()
                if (list.isNotEmpty()) {
                    regencies.addAll(list)
                } else {
                    regencies.addAll(getFallbackRegencies(cleanId))
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Log.e("RegionFetch", "Gagal load regencies for provinceId=$provinceId: ${e.message}", e)
                val fallback = getFallbackRegencies(cleanId)
                regencies.clear()
                regencies.addAll(fallback)
                if (fallback.isEmpty()) {
                    regionError = "Gagal memuat kota/kabupaten. Silakan periksa koneksi internet."
                }
            } finally {
                isRegenciesLoading = false
            }
        }
    }

    private val tulungagungDistricts = listOf(
        District("3504010", "3504", "Tulungagung"),
        District("3504020", "3504", "Boyolangu"),
        District("3504030", "3504", "Kedungwaru"),
        District("3504040", "3504", "Ngantru"),
        District("3504050", "3504", "Kauman"),
        District("3504060", "3504", "Pagerwojo"),
        District("3504070", "3504", "Sendang"),
        District("3504080", "3504", "Karangrejo"),
        District("3504090", "3504", "Gondang"),
        District("3504100", "3504", "Sumbergempol"),
        District("3504110", "3504", "Ngunut"),
        District("3504120", "3504", "Pucanglaban"),
        District("3504130", "3504", "Rejotangan"),
        District("3504140", "3504", "Kalidawir"),
        District("3504150", "3504", "Besuki"),
        District("3504160", "3504", "Campurdarat"),
        District("3504170", "3504", "Bandung"),
        District("3504180", "3504", "Pakel"),
        District("3504190", "3504", "Tanggunggunung")
    )

    private val surabayaDistricts = listOf(
        District("3578010", "3578", "Tegalsari"),
        District("3578020", "3578", "Simokerto"),
        District("3578030", "3578", "Genteng"),
        District("3578040", "3578", "Bubutan"),
        District("3578050", "3578", "Gubeng"),
        District("3578060", "3578", "Wonokromo"),
        District("3578070", "3578", "Joyoboyo"),
        District("3578080", "3578", "Sukolilo"),
        District("3578090", "3578", "Rungkut"),
        District("3578100", "3578", "Jambangan"),
        District("3578110", "3578", "Gayungan"),
        District("3578120", "3578", "Wonocolo"),
        District("3578130", "3578", "Tenggilis Mejoyo"),
        District("3578140", "3578", "Gunung Anyar"),
        District("3578150", "3578", "Mulyorejo"),
        District("3578160", "3578", "Sukomanunggal"),
        District("3578170", "3578", "Tandes"),
        District("3578180", "3578", "Sambikerep"),
        District("3578190", "3578", "Lakarsantri"),
        District("3578200", "3578", "Benowo"),
        District("3578210", "3578", "Pakal"),
        District("3578220", "3578", "Asemrowo"),
        District("3578230", "3578", "Krembangan"),
        District("3578240", "3578", "Semampir"),
        District("3578250", "3578", "Pabean Cantikan"),
        District("3578260", "3578", "Bulak"),
        District("3578270", "3578", "Kenjeran"),
        District("3578280", "3578", "Tambaksari"),
        District("3578290", "3578", "Sawahan"),
        District("3578300", "3578", "Wiyung"),
        District("3578310", "3578", "Karangpilang")
    )

    private val malangDistricts = listOf(
        District("3573010", "3573", "Blimbing"),
        District("3573020", "3573", "Lowokwaru"),
        District("3573030", "3573", "Klojen"),
        District("3573040", "3573", "Sukun"),
        District("3573050", "3573", "Kedungkandang")
    )

    private val kediriKabDistricts = listOf(
        District("3506010", "3506", "Pare"),
        District("3506020", "3506", "Gurah"),
        District("3506030", "3506", "Ngasem"),
        District("3506040", "3506", "Badas"),
        District("3506050", "3506", "Kandangan"),
        District("3506060", "3506", "Kepung"),
        District("3506070", "3506", "Plosoklaten"),
        District("3506080", "3506", "Wates"),
        District("3506090", "3506", "Ngancar"),
        District("3506100", "3506", "Ngadiluwih"),
        District("3506110", "3506", "Kras"),
        District("3506120", "3506", "Kandat"),
        District("3506130", "3506", "Semen"),
        District("3506140", "3506", "Mojo"),
        District("3506150", "3506", "Banyakan"),
        District("3506160", "3506", "Grogol"),
        District("3506170", "3506", "Tarokan"),
        District("3506180", "3506", "Papar"),
        District("3506190", "3506", "Purwoasri")
    )

    private val sidoarjoDistricts = listOf(
        District("3515010", "3515", "Sidoarjo"),
        District("3515020", "3515", "Candi"),
        District("3515030", "3515", "Porong"),
        District("3515040", "3515", "Jabon"),
        District("3515050", "3515", "Tanggulangin"),
        District("3515060", "3515", "Tulangan"),
        District("3515070", "3515", "Krembung"),
        District("3515080", "3515", "Prambon"),
        District("3515090", "3515", "Wonoayu"),
        District("3515100", "3515", "Sukodono"),
        District("3515110", "3515", "Krian"),
        District("3515120", "3515", "Balongbendo"),
        District("3515130", "3515", "Tarik"),
        District("3515140", "3515", "Taman"),
        District("3515150", "3515", "Waru"),
        District("3515160", "3515", "Gedangan"),
        District("3515170", "3515", "Sedati"),
        District("3515180", "3515", "Buduran")
    )

    private val gresikDistricts = listOf(
        District("3525010", "3525", "Gresik"),
        District("3525020", "3525", "Kebomas"),
        District("3525030", "3525", "Manyar"),
        District("3525040", "3525", "Cerme"),
        District("3525050", "3525", "Benjeng"),
        District("3525060", "3525", "Balongpanggang"),
        District("3525070", "3525", "Duduksampeyan"),
        District("3525080", "3525", "Kedamean"),
        District("3525090", "3525", "Menganti"),
        District("3525100", "3525", "Driyorejo"),
        District("3525110", "3525", "Sidayu"),
        District("3525120", "3525", "Ujungpangkah"),
        District("3525130", "3525", "Panceng"),
        District("3525140", "3525", "Dukun"),
        District("3525150", "3525", "Bungah")
    )

    private val trenggalekDistricts = listOf(
        District("3503010", "3503", "Trenggalek"),
        District("3503020", "3503", "Pogalan"),
        District("3503030", "3503", "Durenan"),
        District("3503040", "3503", "Gondang"),
        District("3503050", "3503", "Tugu"),
        District("3503060", "3503", "Karangan"),
        District("3503070", "3503", "Pule"),
        District("3503080", "3503", "Suruh"),
        District("3503090", "3503", "Kampak"),
        District("3503100", "3503", "Dongko"),
        District("3503110", "3503", "Watulimo"),
        District("3503120", "3503", "Munjungan"),
        District("3503130", "3503", "Panggul"),
        District("3503140", "3503", "Bendungan")
    )

    private val blitarDistricts = listOf(
        District("3505010", "3505", "Kanigoro"),
        District("3505020", "3505", "Garum"),
        District("3505030", "3505", "Talun"),
        District("3505040", "3505", "Gandusari"),
        District("3505050", "3505", "Wlingi"),
        District("3505060", "3505", "Doko"),
        District("3505070", "3505", "Selorejo"),
        District("3505080", "3505", "Kesamben"),
        District("3505090", "3505", "Sutojayan"),
        District("3505100", "3505", "Kademangan"),
        District("3505110", "3505", "Nglegok"),
        District("3505120", "3505", "Sanankulon"),
        District("3505130", "3505", "Srengat"),
        District("3505140", "3505", "Ponggok")
    )

    private val ponorogoDistricts = listOf(
        District("3502010", "3502", "Ponorogo"),
        District("3502020", "3502", "Babadan"),
        District("3502030", "3502", "Jenangan"),
        District("3502040", "3502", "Siman"),
        District("3502050", "3502", "Kauman"),
        District("3502060", "3502", "Sukorejo"),
        District("3502070", "3502", "Mlarak"),
        District("3502080", "3502", "Jetis"),
        District("3502090", "3502", "Sambit"),
        District("3502100", "3502", "Sawoo"),
        District("3502110", "3502", "Slahung"),
        District("3502120", "3502", "Balong"),
        District("3502130", "3502", "Badegan"),
        District("3502140", "3502", "Sampung"),
        District("3502150", "3502", "Bungkal"),
        District("3502160", "3502", "Jambon"),
        District("3502170", "3502", "Pulung"),
        District("3502180", "3502", "Ngebel")
    )

    private val pacitanDistricts = listOf(
        District("3501010", "3501", "Pacitan"),
        District("3501020", "3501", "Kebonagung"),
        District("3501030", "3501", "Arjosari"),
        District("3501040", "3501", "Nawangan"),
        District("3501050", "3501", "Bandar"),
        District("3501060", "3501", "Tegalombo"),
        District("3501070", "3501", "Tulakan"),
        District("3501080", "3501", "Ngadirojo"),
        District("3501090", "3501", "Sudimoro"),
        District("3501100", "3501", "Donorojo"),
        District("3501110", "3501", "Punung"),
        District("3501120", "3501", "Pringkuku")
    )

    private fun getFallbackDistricts(regencyId: String, regencyName: String = ""): List<District> {
        val cleanId = regencyId.replace(".", "")
        val nameUpper = regencyName.uppercase()

        return when {
            cleanId == "3504" || nameUpper.contains("TULUNGAGUNG") -> tulungagungDistricts
            cleanId == "3503" || nameUpper.contains("TRENGGALEK") -> trenggalekDistricts
            cleanId == "3502" || nameUpper.contains("PONOROGO") -> ponorogoDistricts
            cleanId == "3501" || nameUpper.contains("PACITAN") -> pacitanDistricts
            cleanId == "3505" || cleanId == "3572" || nameUpper.contains("BLITAR") -> blitarDistricts
            cleanId == "3578" || nameUpper.contains("SURABAYA") -> surabayaDistricts
            cleanId == "3573" || nameUpper.contains("MALANG") -> malangDistricts
            cleanId == "3506" || cleanId == "3571" || nameUpper.contains("KEDIRI") -> kediriKabDistricts
            cleanId == "3515" || nameUpper.contains("SIDOARJO") -> sidoarjoDistricts
            cleanId == "3525" || nameUpper.contains("GRESIK") -> gresikDistricts
            else -> listOf(
                District("${cleanId}01", regencyId, "Kecamatan Pusat / Kota"),
                District("${cleanId}02", regencyId, "Kecamatan Wilayah Utara"),
                District("${cleanId}03", regencyId, "Kecamatan Wilayah Selatan"),
                District("${cleanId}04", regencyId, "Kecamatan Wilayah Barat"),
                District("${cleanId}05", regencyId, "Kecamatan Wilayah Timur")
            )
        }
    }

    fun fetchDistricts(regencyId: String, regencyName: String = "") {
        districtsJob?.cancel()
        districts.clear()
        if (regencyId.isBlank()) return

        districtsJob = viewModelScope.launch {
            isDistrictsLoading = true
            regionError = null
            val cleanId = regencyId.replace(".", "")
            val dottedId = if (cleanId.length == 4) "${cleanId.substring(0, 2)}.${cleanId.substring(2)}" else regencyId

            try {
                Log.d("RegionFetch", "Fetching districts for regencyId=$regencyId ($regencyName, clean=$cleanId, dotted=$dottedId)...")
                val list = try {
                    // 1. Try Primary Ibnux API with clean ID (e.g. 3503.json)
                    RegionRetrofitClient.regionApiService.getDistricts(cleanId)
                } catch (e1: Exception) {
                    if (e1 is kotlinx.coroutines.CancellationException) throw e1
                    Log.w("RegionFetch", "Primary Ibnux API districts failed for $cleanId: ${e1.message}, trying Secondary Emsifa V2 API")
                    try {
                        // 2. Try Secondary Emsifa V2 API with dotted ID (e.g. 35.03.json)
                        RegionRetrofitClient.secondaryRegionApiService.getDistricts(dottedId)
                    } catch (e2: Exception) {
                        if (e2 is kotlinx.coroutines.CancellationException) throw e2
                        RegionRetrofitClient.secondaryRegionApiService.getDistricts(cleanId)
                    }
                }

                districts.clear()
                if (list.isNotEmpty()) {
                    districts.addAll(list)
                } else {
                    val fallback = getFallbackDistricts(cleanId, regencyName)
                    districts.addAll(fallback)
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Log.e("RegionFetch", "Gagal load districts for regencyId=$regencyId ($regencyName): ${e.message}", e)
                val fallback = getFallbackDistricts(cleanId, regencyName)
                districts.clear()
                districts.addAll(fallback)
                if (fallback.isEmpty()) {
                    regionError = "Gagal memuat kecamatan: Koneksi jaringan terputus."
                }
            } finally {
                isDistrictsLoading = false
            }
        }
    }

    fun resetRegions() {
        provincesJob?.cancel()
        regenciesJob?.cancel()
        districtsJob?.cancel()
        regencies.clear()
        districts.clear()
        regionError = null
    }

    fun fetchCustomers(nidOutlet: String? = null, search: String? = null) {
        viewModelScope.launch {
            try {
                val outletIdInt = nidOutlet?.toIntOrNull()
                val response = RetrofitClient.apiService.getCustomers(outletId = outletIdInt, search = search)
                if (response.isSuccessful && response.body()?.success == true) {
                    val dtos = response.body()?.data ?: emptyList()
                    val fetchedCustomers = dtos.map { it.toCustomer() }
                    customers.clear()
                    customers.addAll(fetchedCustomers)
                }
            } catch (e: Exception) {
                Log.e("HomeViewModel", "Gagal memuat customers: ${e.message}")
            }
        }
    }

    fun createNewCustomer(
        request: id.my.matahati.pos.model.CreateCustomerRequest,
        nidOutlet: String? = null,
        onError: (String) -> Unit,
        onSuccess: (id.my.matahati.pos.model.Customer) -> Unit
    ) {
        viewModelScope.launch {
            isSubmitting = true
            try {
                val payload = if (request.nidOutlet == null && nidOutlet != null) {
                    request.copy(nidOutlet = nidOutlet.toIntOrNull())
                } else {
                    request
                }
                val response = RetrofitClient.apiService.createCustomer(payload)
                val dto = response.body()?.takeIf { response.isSuccessful && it.success }?.data
                if (dto != null) {
                    val newCustomer = dto.toCustomer()
                    // Server memakai ulang pelanggan bila nomor HP sudah terdaftar: jangan tampil dobel di daftar.
                    customers.removeAll { it.id == newCustomer.id }
                    customers.add(0, newCustomer)
                    onSuccess(newCustomer)
                } else {
                    onError(customerSaveErrorMessage(response))
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Log.e("HomeViewModel", "Error createNewCustomer: ${e.message}", e)
                onError("Pelanggan belum tersimpan. Periksa koneksi internet lalu coba lagi.")
            } finally {
                isSubmitting = false
            }
        }
    }

    fun updateCustomer(
        id: String,
        request: id.my.matahati.pos.model.CreateCustomerRequest,
        nidOutlet: String? = null,
        onError: (String) -> Unit,
        onSuccess: (id.my.matahati.pos.model.Customer) -> Unit
    ) {
        viewModelScope.launch {
            isSubmitting = true
            try {
                val payload = if (request.nidOutlet == null && nidOutlet != null) {
                    request.copy(nidOutlet = nidOutlet.toIntOrNull())
                } else {
                    request
                }
                val response = RetrofitClient.apiService.updateCustomer(id, payload)
                val dto = response.body()?.takeIf { response.isSuccessful && it.success }?.data
                if (dto != null) {
                    val updatedCustomer = dto.toCustomer()
                    val index = customers.indexOfFirst { it.id == id }
                    if (index >= 0) {
                        customers[index] = updatedCustomer
                    } else {
                        customers.add(0, updatedCustomer)
                    }
                    onSuccess(updatedCustomer)
                } else {
                    onError(customerSaveErrorMessage(response))
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Log.e("HomeViewModel", "Error updateCustomer: ${e.message}", e)
                onError("Perubahan belum tersimpan. Periksa koneksi internet lalu coba lagi.")
            } finally {
                isSubmitting = false
            }
        }
    }

    /** Ambil pesan validasi pertama dari respons gagal server, atau kode HTTP bila tidak ada. */
    private fun customerSaveErrorMessage(response: retrofit2.Response<*>): String {
        val detail = try {
            val json = org.json.JSONObject(response.errorBody()?.string().orEmpty())
            val errors = json.optJSONObject("errors")
            val firstField = errors?.keys()?.asSequence()?.firstOrNull()
            firstField?.let { errors.optJSONArray(it)?.optString(0) } ?: json.optString("message")
        } catch (_: Exception) {
            ""
        }
        return "Pelanggan gagal disimpan: ${detail.ifBlank { "kode ${response.code()}" }}"
    }

    fun isOnlineOrDeliveryOrderType(orderType: String): Boolean {
        val typeUpper = orderType.trim().uppercase()
        return typeUpper == "ONLINE" || typeUpper == "GOFOOD" || typeUpper == "GRABFOOD" || typeUpper == "SHOPEEFOOD" || typeUpper == "TRAVELOKAEATS"
    }

    fun loadOrderTypes(outletId: Int? = activeOutletId) {
        if (outletId != null) {
            activeOutletId = outletId
        }
        val targetOutletId = outletId ?: activeOutletId
        viewModelScope.launch {
            try {
                val response = RetrofitClient.apiService.getOrderTypes(targetOutletId)

                if (response.isSuccessful) {
                    val body = response.body()

                    if (body != null && body.success) {
                        _orderTypes.value = body.data
                    }
                }

            } catch (e: Exception) {
                Log.e("OrderType", "Gagal mengambil order type", e)
            }
        }
    }

    var activeOutletId: Int? = null
        private set

    fun fetchVouchers(outletId: Int? = activeOutletId) {
        if (outletId != null) {
            activeOutletId = outletId
        }
        val targetOutletId = outletId ?: activeOutletId
        viewModelScope.launch {
            try {
                val vouchResponse = RetrofitClient.apiService.getVouchers(targetOutletId)
                if (vouchResponse.isSuccessful && vouchResponse.body()?.success == true) {
                    val dtos = vouchResponse.body()?.data ?: emptyList()
                    val fetchedVouchers = dtos.map { it.toVoucher() }
                    vouchers.clear()
                    vouchers.addAll(fetchedVouchers)
                }
            } catch (e: Exception) {
                Log.e("Vouchers", "Gagal memuat voucher", e)
            }
        }
    }

    private val restoTablesCache = mutableMapOf<String, List<id.my.matahati.pos.model.RestoTableItem>>()

    fun fetchRestoTables(nidOutlet: String? = null) {
        val cacheKey = nidOutlet ?: activeOutletId?.toString() ?: "default"
        viewModelScope.launch {
            isRestoTablesLoading = true
            try {
                val outletIdInt = nidOutlet?.toIntOrNull() ?: activeOutletId
                val response = RetrofitClient.apiService.getRestoTables(outletId = outletIdInt)
                if (response.isSuccessful && response.body() != null && response.body()!!.success) {
                    val list = response.body()!!.data ?: emptyList()
                    restoTables = list
                    restoTablesCache[cacheKey] = list
                } else {
                    restoTables = emptyList()
                    restoTablesCache[cacheKey] = emptyList()
                }
            } catch (_: Exception) {
                restoTables = restoTablesCache[cacheKey] ?: emptyList()
            } finally {
                isRestoTablesLoading = false
            }
        }
    }

    var isPaymentMethodsRefreshing by mutableStateOf(false)
        private set

    fun fetchPaymentMethods(outletId: Int? = activeOutletId) {
        if (outletId != null) {
            activeOutletId = outletId
        }
        val targetOutletId = outletId ?: activeOutletId
        viewModelScope.launch {
            isPaymentMethodsRefreshing = true
            try {
                val payResponse = RetrofitClient.apiService.getPaymentMethods(targetOutletId)
                if (payResponse.isSuccessful && payResponse.body()?.success == true) {
                    val dtos = payResponse.body()?.data ?: emptyList()
                    val mappedList = dtos.map { it.toPaymentMethod() }
                        .sortedWith(compareBy({ id.my.matahati.pos.ui.screen.home.components.getPaymentMethodPriorityRank(it.name) }, { it.name }))

                    val fetchedPayments = mutableListOf<PaymentMethod>(
                        PaymentMethod(id = "all", name = "Semua Tipe Pembayaran")
                    )
                    fetchedPayments.addAll(mappedList)
                    paymentMethods.clear()
                    paymentMethods.addAll(fetchedPayments)
                }
            } catch (e: Exception) {
                Log.e("PaymentMethods", "Gagal memuat metode pembayaran", e)
            } finally {
                isPaymentMethodsRefreshing = false
            }
        }
    }

    fun submitTransaction(
        context: android.content.Context,
        cartItems: List<id.my.matahati.pos.model.CartItem>,
        orderType: String,
        selectedCustomer: Customer?,
        selectedPayment: PaymentMethod,
        discount: Double,
        tax: Double,
        paidAmount: Double,
        selectedPaymentDual: PaymentMethod? = null,
        dpAmount: Double? = null,
        nidVoucher: Int? = null,
        nidOutlet: String?,
        orderNote: String? = null,
        orderRemark: String? = null,
        userName: String = "",
        outletName: String = "",
        isTaxExempt: Boolean = false,
        redeemedRewards: List<id.my.matahati.pos.model.RedeemedReward> = emptyList(),
        onSuccess: (() -> Unit)? = null
    ) {
        executeTransaction(
            context = context,
            cartItems = cartItems,
            orderType = orderType,
            selectedCustomer = selectedCustomer,
            selectedPayment = selectedPayment,
            selectedPaymentDual = selectedPaymentDual,
            dpAmount = dpAmount,
            discount = discount,
            tax = tax,
            paidAmount = paidAmount,
            nidVoucher = nidVoucher,
            nidOutlet = nidOutlet,
            status = null,
            cancelNote = null,
            orderNote = orderNote,
            orderRemark = orderRemark,
            userName = userName,
            outletName = outletName,
            isTaxExempt = isTaxExempt,
            redeemedRewards = redeemedRewards,
            onSuccess = onSuccess
        )
    }

    fun submitCancelTransaction(
        context: android.content.Context,
        cartItems: List<id.my.matahati.pos.model.CartItem>,
        orderType: String,
        selectedCustomer: Customer?,
        cancelNote: String,
        nidOutlet: String?,
        orderNote: String? = null,
        isTaxExempt: Boolean = false,
        passKey: String? = null,
        onSuccess: (() -> Unit)? = null
    ) {
        executeTransaction(
            context = context,
            cartItems = cartItems,
            orderType = orderType,
            selectedCustomer = selectedCustomer,
            selectedPayment = null,
            discount = 0.0,
            tax = 0.0,
            paidAmount = 0.0,
            nidOutlet = nidOutlet,
            status = "CANCELLED",
            cancelNote = cancelNote,
            orderNote = orderNote,
            isTaxExempt = isTaxExempt,
            passKey = passKey,
            onSuccess = onSuccess
        )
    }

    fun holdCurrentCart(
        cartItems: List<id.my.matahati.pos.model.CartItem>,
        orderType: String,
        selectedCustomer: Customer?,
        discount: Double,
        tax: Double,
        nidOutlet: String?,
        selectedPayment: PaymentMethod? = null,
        selectedPaymentDual: PaymentMethod? = null,
        dpAmount: Double? = null,
        orderNote: String? = null,
        orderRemark: String? = null,
        isTaxExempt: Boolean = false,
        silent: Boolean = false,
        onSuccess: () -> Unit = {}
    ) {
        // Metode bayar hanya disimpan ke draft bila memang ada DP / split payment.
        // Jika tidak, pilihan sementara di layar bayar (mis. GO-FOOD) akan membuat draft
        // tampak seperti transaksi yang sudah dibayar.
        val hasDownPayment = (dpAmount ?: 0.0) > 0.0 || selectedPaymentDual != null
        executeTransaction(
            context = null,
            cartItems = cartItems,
            orderType = orderType,
            selectedCustomer = selectedCustomer,
            selectedPayment = if (hasDownPayment) selectedPayment else null,
            selectedPaymentDual = if (hasDownPayment) selectedPaymentDual else null,
            dpAmount = if (hasDownPayment) dpAmount else null,
            discount = discount,
            tax = tax,
            paidAmount = dpAmount ?: 0.0,
            nidOutlet = nidOutlet,
            status = "DRAFT",
            cancelNote = null,
            orderNote = orderNote,
            orderRemark = orderRemark,
            isTaxExempt = isTaxExempt,
            silent = silent,
            onSuccess = onSuccess
        )
    }

    private fun executeTransaction(
        context: android.content.Context? = null,
        cartItems: List<id.my.matahati.pos.model.CartItem>,
        orderType: String,
        selectedCustomer: Customer?,
        selectedPayment: PaymentMethod?,
        selectedPaymentDual: PaymentMethod? = null,
        dpAmount: Double? = null,
        discount: Double,
        tax: Double,
        paidAmount: Double,
        nidVoucher: Int? = null,
        nidOutlet: String?,
        status: String?,
        cancelNote: String?,
        orderNote: String? = null,
        orderRemark: String? = null,
        userName: String = "",
        outletName: String = "",
        isTaxExempt: Boolean = false,
        passKey: String? = null,
        redeemedRewards: List<id.my.matahati.pos.model.RedeemedReward> = emptyList(),
        // Simpan draft diam-diam (tanpa pesan "digantung"): dipakai "Kirim ke Dapur" agar server tahu item terkirim.
        silent: Boolean = false,
        onSuccess: (() -> Unit)? = null
    ) {
        if (isSubmitting) return

        val isReservation = orderType.uppercase() == "RESERVATION" || orderType.uppercase() == "RESERVASI"

        if (status != "CANCELLED" && cartItems.isEmpty() && !isReservation) {
            transactionError = "Cart kosong."
            return
        }
        if (status != "CANCELLED" && status != "DRAFT") {
            if (selectedPayment == null) {
                transactionError = "Silakan pilih metode pembayaran."
                return
            }
        }

        isSubmitting = true
        transactionError = null

        val details = cartItems
            .filter { it.product.id.toIntOrNull() != null }
            .map {
                TransactionDetailRequest(
                    productId = it.product.id,
                    quantity = it.quantity,
                    note = it.encodeNoteWithSentQty(),
                    sentQuantity = it.sentQuantity.coerceIn(0, it.quantity),
                    takeAway = if (it.isTakeAway) 1 else 0
                )
            }

        val parsedOutlet = nidOutlet?.toIntOrNull() ?: activeOutletId ?: 1
        isOrderTypeSelectedByUser = orderType.isNotBlank()
        val defaultOrderType = "DINE_IN"
        val currentCategory = activeTransactionCategory.ifBlank { "OFFLINE" }

        // Tebusan hanya dikirim untuk checkout (bukan draft/pembatalan); referensi tetap sama saat kasir mengulang
        // percobaan yang sama agar backend tidak memotong poin dua kali.
        val sendRedemptions = redeemedRewards.isNotEmpty() && status != "CANCELLED" && status != "DRAFT"
        val loyaltyClientRef = if (sendRedemptions) {
            pendingLoyaltyClientRef ?: java.util.UUID.randomUUID().toString().also { pendingLoyaltyClientRef = it }
        } else {
            null
        }

        val baseRequest = TransactionRequest(
            loyaltyRedemptions = if (sendRedemptions) id.my.matahati.pos.model.LoyaltyCalculator.toRequests(redeemedRewards) else null,
            loyaltyClientRef = loyaltyClientRef,
            nid = currentDraftId?.toIntOrNull(),
            nidCustomer = selectedCustomer?.id?.toIntOrNull(),
            nidOutlet = parsedOutlet,
            nidUser = selectedServedBy?.id ?: selectedServedBy?.nidUser,
            nidPayment = selectedPayment?.id,
            nidPaymentDual = selectedPaymentDual?.id,
            dpAmount = dpAmount,
            nidVoucher = nidVoucher,
            customerName = selectedCustomer?.name,
            orderType = orderType.ifBlank { defaultOrderType },
            visitorCount = visitorCount,
            tableName = selectedTable.ifBlank { null },
            discount = discount,
            tax = tax,
            paidAmount = paidAmount,
            status = status,
            cancelNote = cancelNote,
            orderNote = orderNote?.ifBlank { null },
            orderRemark = orderRemark?.trim()?.ifBlank { null },
            transactionCategory = currentCategory,
            isTaxExempt = isTaxExempt,
            shippingCost = if (status == "CANCELLED") null else shippingCost,
            courier = if (status == "CANCELLED") null else shippingCourier.trim().take(50).ifEmpty { null },
            passKey = passKey,
            details = details
        )
        val request = baseRequest.copy(clientRequestId = clientRequestIdFor(baseRequest))

        val draftIdsBeforeSend = seenDraftIds.toSet()

        viewModelScope.launch {
            var outgoing = request
            // Dipanggil bila hasil kiriman tidak diketahui: catat agar percobaan berikutnya mengecek server dulu.
            fun rememberUncertainHold() {
                if (status != "DRAFT" || outgoing.nid != null || outgoing.details.isEmpty()) return
                val previous = pendingHold ?: PendingHold(draftIdsBeforeSend, emptyList())
                pendingHold = previous.copy(attempts = previous.attempts + outgoing)
            }
            try {
                val pending = pendingHold
                if (status == "DRAFT" && request.nid == null && pending != null) {
                    val check = RetrofitClient.apiService.getTransactions(
                        outletId = parsedOutlet.toString(),
                        status = "DRAFT"
                    )
                    if (!check.isSuccessful || check.body()?.success != true) {
                        transactionError = "Belum bisa mengecek pesanan yang tadi gagal disimpan. Coba lagi sebentar."
                        return@launch
                    }
                    val matches = pending.findMatches(check.body()?.data.orEmpty())
                    if (matches.size > 1) {
                        pendingHold = null
                        fetchHeldOrders(nidOutlet)
                        showHeldOrdersDialog = true
                        transactionError = "Ada ${matches.size} draft yang sama dengan pesanan ini. " +
                            "Periksa daftar Pesanan Menggantung sebelum menggantung lagi."
                        return@launch
                    }
                    matches.firstOrNull()?.let { saved ->
                        // Kiriman tadi ternyata sudah tersimpan: perbarui draft itu, jangan buat baru.
                        currentDraftId = saved.id
                        pendingHold = null
                        val update = baseRequest.copy(nid = saved.id.toIntOrNull())
                        outgoing = update.copy(clientRequestId = clientRequestIdFor(update))
                    }
                }

                val response = RetrofitClient.apiService.submitTransaction(outgoing)
                if (response.isSuccessful) {
                    val body = response.body()
                    if (body?.success == true && body.data != null) {
                        clearClientRequestId()
                        pendingHold = null
                        val previousDraftId = currentDraftId
                        if (previousDraftId != null) {
                            currentDraftId = null
                            removeHeldOrderLocal(previousDraftId)
                        }
                        if (status == "CANCELLED") {
                            closeReceiptDialog()
                            transactionSuccessMessage = "Pesanan berhasil dibatalkan dan dicatat."
                            onSuccess?.invoke()
                        } else if (status == "DRAFT" && silent) {
                            // Keranjang tetap aktif; simpan id draft agar kirim berikutnya memperbarui draft yang sama.
                            currentDraftId = body.data.transaction?.id?.takeIf { it.isNotBlank() }
                            fetchHeldOrders(nidOutlet)
                            onSuccess?.invoke()
                        } else if (status == "DRAFT") {
                            transactionSuccessMessage = "Pesanan berhasil digantung (Draft)."
                            fetchHeldOrders(nidOutlet)
                            onSuccess?.invoke()
                        } else if (body.data.transaction?.status?.trim()?.uppercase() == "DRAFT") {
                            // Bayar kurang dari total (DP): backend menyimpannya sebagai DRAFT dengan sisa tagihan,
                            // jadi alurnya sama dengan digantung, bukan transaksi selesai.
                            savedDraftDpAmount = null
                            savedDraftPaymentDualId = null
                            savedDraftPaymentId = null
                            transactionSuccessMessage = "DP berhasil disimpan. Pesanan masuk ke gantungan."
                            fetchHeldOrders(nidOutlet)
                            onSuccess?.invoke()
                        } else {
                            val returnedTrx = body.data.transaction
                            val finalTrx = if (returnedTrx != null && returnedTrx.payment == null && selectedPayment != null) {
                                returnedTrx.copy(
                                    payment = id.my.matahati.pos.model.PaymentMethodDto(
                                        nid = selectedPayment.id.toIntOrNull() ?: 1,
                                        cname = selectedPayment.name
                                    )
                                )
                            } else {
                                returnedTrx
                            }
                            lastTransaction = body.data.copy(transaction = finalTrx)
                            showSuccessDialog = true
                            fetchVouchers(parsedOutlet) // Refresh voucher quota after success
                            if (sendRedemptions) {
                                pendingLoyaltyClientRef = null
                                checkoutSuccessCount++
                            }
                            fetchLoyaltyRewards(parsedOutlet.toString(), selectedCustomer?.id)
                        }
                    } else {
                        transactionError = body?.message ?: "Gagal memproses transaksi."
                    }
                } else {
                    val fallback = "Error Code: ${response.code()}"
                    val parsedError = extractErrorMessage(response, fallback)
                    if (parsedError.contains("belum memulai shift", ignoreCase = true) || (response.code() == 422 && parsedError.contains("shift", ignoreCase = true))) {
                        showShiftNotStartedDialog = true
                    }
                    if (response.code() == 422 || parsedError.contains("stok", ignoreCase = true)) {
                        fetchProducts(nidOutlet, selectedCustomer?.id)
                    }
                    if (sendRedemptions && response.code() == 422) {
                        // Saldo atau reward bisa berubah di server; muat ulang agar pilihan kasir tetap valid.
                        fetchLoyaltyRewards(parsedOutlet.toString(), selectedCustomer?.id)
                    }
                    if (response.code() >= 500) rememberUncertainHold()
                    transactionError = parsedError
                }
            } catch (e: Exception) {
                rememberUncertainHold()
                transactionError = "Koneksi gagal: ${e.localizedMessage}. " + if (status == "DRAFT") {
                    "Pesanan mungkin sudah tersimpan. Coba gantung lagi; aplikasi akan mengecek dulu agar tidak ganda."
                } else {
                    "Transaksi mungkin sudah tercatat. Cek Riwayat Transaksi dulu sebelum mengulang."
                }
            } finally {
                isSubmitting = false
            }
        }
    }

    fun clearTransactionError() {
        transactionError = null
    }

    fun clearTransactionSuccess() {
        transactionSuccessMessage = null
    }

    fun closeReceiptDialog() {
        showReceiptDialog = false
        lastTransaction = null
        selectedTable = ""
        visitorCount = 1
        savedDraftDpAmount = null
        savedDraftPaymentDualId = null
        savedDraftPaymentId = null
    }

    fun isShowPrintPreviewEnabled(context: android.content.Context): Boolean {
        val prefs = context.getSharedPreferences("pos_prefs", android.content.Context.MODE_PRIVATE)
        return prefs.getBoolean("show_print_preview", false)
    }

    var showSuccessDialog by mutableStateOf(false)

    fun isShowPdfDialogEnabled(context: android.content.Context): Boolean {
        val prefs = context.getSharedPreferences("pos_prefs", android.content.Context.MODE_PRIVATE)
        return prefs.getBoolean("show_pdf_dialog", false)
    }

    fun handlePendingReceipt(
        context: android.content.Context,
        userName: String = "",
        outletName: String = "",
        onAutoFinishCheckout: (() -> Unit)? = null
    ) {
        if (pendingShowReceipt) {
            pendingShowReceipt = false
            if (!isShowPrintPreviewEnabled(context)) {
                lastTransaction?.let { trx ->
                    printReceipt(context, trx, userName, outletName)
                }
            }
            showSuccessDialog = true
        }
    }

    private fun getSubItemStation(comboItem: id.my.matahati.pos.model.ComboItem): String {
        val originalProd = products.find { it.id == comboItem.productId }
        return originalProd?.stationName ?: Product.getStationForCategoryId(
            categoryId = comboItem.productId,
            productName = comboItem.name
        )
    }

    // Kitchen Printing logic
    fun openKitchenPrintDialog(
        context: android.content.Context,
        items: List<id.my.matahati.pos.model.CartItem>,
        isHistory: Boolean = false,
        userName: String = "",
        outletName: String = "",
        onAutoFinishCheckout: (() -> Unit)? = null
    ) {
        if (items.isEmpty()) {
            android.widget.Toast.makeText(context, "Keranjang belanja kosong", android.widget.Toast.LENGTH_SHORT).show()
            return
        }

        loadSavedPrinters(context)

        val hasKitchenOrBarPrinter = savedPrinters.any {
            it.role == id.my.matahati.pos.model.PrinterRole.KITCHEN || it.role == id.my.matahati.pos.model.PrinterRole.BAR
        }

        if (!hasKitchenOrBarPrinter && !isHistory) {
            if (pendingShowReceipt) {
                // Alur pasca-checkout: lanjutkan ke struk tanpa cetak dapur
                handlePendingReceipt(context, userName, outletName, onAutoFinishCheckout)
            } else {
                // Dipicu manual dari keranjang: beri tahu kasir kenapa dialog tidak muncul
                android.widget.Toast.makeText(
                    context,
                    "Printer Dapur/Bar belum dikonfigurasi di Pengaturan Printer.",
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
            return
        }

        itemsToPrint = items
        isPrintingFromHistory = isHistory
        if (!isHistory) {
            // Nomor hanya milik keranjang ini (bila sudah jadi draft), bukan transaksi sebelumnya
            historyKitchenTransaction = null
            currentPrintTransactionNo = heldOrders.find { it.id == currentDraftId }?.transactionNo
        }
        
        var totalChanges = 0
        val stations = mutableSetOf<String>()
        
        items.forEach { item ->
            val delta = if (isHistory) item.quantity else (item.quantity - item.sentQuantity).coerceAtLeast(0)
            totalChanges += delta
            stations.add(item.product.stationName)

            if (item.product.isCombo && item.product.comboItems.isNotEmpty()) {
                item.product.comboItems.forEach { comboItem ->
                    stations.add(getSubItemStation(comboItem))
                }
            }
        }
        
        printChangesCount = totalChanges
        availableStations.clear()
        availableStations.addAll(stations)
        selectedStations.clear()
        selectedStations.addAll(stations)
        
        showKitchenPrintDialog = true
    }

    /** Transaksi tersimpan/dibayar yang sedang dicetak ke dapur lewat riwayat atau dialog sukses. */
    private var historyKitchenTransaction: TransactionModel? = null

    /**
     * Setelah tiket dapur dari transaksi tersimpan/dibayar dicetak, tandai item-itemnya terkirim di server
     * supaya muncul di tab Pesanan. Gagal tidak menghalangi cetak; hanya dicatat di log.
     */
    fun sendHistoryTransactionToKitchen() {
        val transaction = historyKitchenTransaction ?: return
        val transactionId = transaction.id.takeIf { it.isNotBlank() } ?: return
        val category = (transaction.transactionCategory ?: activeTransactionCategory)
            .ifBlank { "OFFLINE" }
            .uppercase()

        viewModelScope.launch {
            try {
                val response = RetrofitClient.apiService.sendOrderToKitchen(
                    transactionId,
                    id.my.matahati.pos.model.KitchenSendRequest(category)
                )
                if (!response.isSuccessful || response.body()?.success != true) {
                    Log.e("KitchenSend", "Gagal menandai terkirim ke dapur: HTTP ${response.code()}")
                }
            } catch (e: Exception) {
                Log.e("KitchenSend", "Gagal menandai terkirim ke dapur: ${e.message}")
            }
            pesananRealtime.refresh(activeOutletId?.toString())
        }
    }

    fun openKitchenPrintDialogFromHistory(context: android.content.Context, transaction: TransactionModel) {
        historyKitchenTransaction = transaction
        currentPrintTransactionNo = transaction.transactionNo
        lastTransaction = TransactionData(transaction = transaction, details = transaction.details)
        val items = transaction.details?.map { detail ->
            // Try to find the original product to get the correct station name
            val originalProduct = products.find { it.id == detail.productId }
            val station = originalProduct?.stationName ?: Product.getStationForCategoryId(
                categoryId = detail.productId,
                productName = detail.productName
            )
            val isCombo = originalProduct?.isCombo ?: false
            val comboItems = originalProduct?.comboItems ?: emptyList()

            val (cleanNote, sentQty) = id.my.matahati.pos.model.CartItem.parseNoteAndSentQty(detail.note)

            id.my.matahati.pos.model.CartItem(
                product = Product(
                    id = detail.productId,
                    name = detail.productName,
                    price = detail.price.toDoubleOrNull() ?: 0.0,
                    categoryId = originalProduct?.categoryId ?: "1",
                    stock = originalProduct?.stock ?: 0,
                    stationName = station,
                    isCombo = isCombo,
                    comboItems = comboItems
                ),
                quantity = detail.quantity,
                note = cleanNote,
                sentQuantity = sentQty,
                isTakeAway = detail.isTakeAway
            )
        } ?: emptyList()
        
        openKitchenPrintDialog(context, items, isHistory = true)
    }

    fun openReceiptDialogFromHistory(
        context: android.content.Context,
        transaction: TransactionModel,
        cashierName: String = "",
        outletName: String? = null
    ) {
        val data = TransactionData(
            transaction = transaction,
            details = transaction.details ?: emptyList()
        )
        lastTransaction = data
        if (!isShowPrintPreviewEnabled(context)) {
            printReceipt(context, data, cashierName, outletName)
        }
        showReceiptDialog = true
    }

    fun onConfirmKitchenPrint(
        type: String,
        context: android.content.Context? = null,
        userName: String = "",
        outletName: String = "",
        orderRemark: String? = null,
        cartInfo: KitchenPrintInfo = KitchenPrintInfo(),
        onAutoFinishCheckout: (() -> Unit)? = null,
        onUpdateActiveCart: (List<id.my.matahati.pos.model.CartItem>) -> Unit
    ) {
        val tickets = mutableMapOf<String, MutableList<id.my.matahati.pos.model.CartItem>>()
        val itemsToProcess = itemsToPrint.toMutableList()
        
        itemsToProcess.forEachIndexed { index, item ->
            val delta = if (isPrintingFromHistory || type == "ULANG") item.quantity else (item.quantity - item.sentQuantity).coerceAtLeast(0)
            if (delta > 0) {
                if (item.product.isCombo && item.product.comboItems.isNotEmpty()) {
                    var addedToAnyTicket = false

                    // 1. Process BAR station (extract drink sub-items from combo)
                    if (selectedStations.contains("BAR")) {
                        val drinkComboItems = item.product.comboItems.filter { getSubItemStation(it) == "BAR" }
                        drinkComboItems.forEach { comboItem ->
                            val drinkQty = comboItem.qty * delta
                            val originalProd = products.find { it.id == comboItem.productId }
                            val barDrinkProduct = Product(
                                id = comboItem.productId,
                                name = comboItem.name,
                                price = 0.0,
                                categoryId = originalProd?.categoryId ?: "1",
                                stock = 99,
                                stationName = "BAR"
                            )
                            val barCartItem = id.my.matahati.pos.model.CartItem(
                                product = barDrinkProduct,
                                quantity = drinkQty,
                                note = item.note.trim(),
                                sentQuantity = 0
                            )
                            if (!tickets.containsKey("BAR")) tickets["BAR"] = mutableListOf()
                            tickets["BAR"]?.add(barCartItem)
                            addedToAnyTicket = true
                        }
                    }

                    // 2. Process DAPUR station (food combo sub-items)
                    val parentStation = item.product.stationName.uppercase()
                    val targetStation = if (parentStation == "BAR") "BAR" else "DAPUR"
                    if (selectedStations.contains(targetStation)) {
                        val foodComboItems = item.product.comboItems.filter { getSubItemStation(it) != "BAR" }
                        if (foodComboItems.isNotEmpty() || parentStation == "DAPUR") {
                            val dapurProduct = item.product.copy(comboItems = foodComboItems)
                            val dapurCartItem = item.copy(product = dapurProduct, quantity = delta)
                            if (!tickets.containsKey(targetStation)) tickets[targetStation] = mutableListOf()
                            tickets[targetStation]?.add(dapurCartItem)
                            addedToAnyTicket = true
                        }
                    }

                    if (addedToAnyTicket && !isPrintingFromHistory) {
                        itemsToProcess[index] = item.copy(sentQuantity = item.quantity)
                    }
                } else {
                    // Regular non-combo item
                    val station = item.product.stationName
                    if (selectedStations.contains(station)) {
                        if (!tickets.containsKey(station)) tickets[station] = mutableListOf()
                        tickets[station]?.add(item.copy(quantity = delta))

                        if (!isPrintingFromHistory) {
                            itemsToProcess[index] = item.copy(sentQuantity = item.quantity)
                        }
                    }
                }
            }
        }

        if (!isPrintingFromHistory) {
            onUpdateActiveCart(itemsToProcess)
        }
        
        if (tickets.isNotEmpty()) {
            // Cetak dari riwayat/popup sukses memakai remark milik transaksi itu sendiri,
            // bukan remark keranjang yang sedang aktif (bisa kosong atau milik pesanan lain).
            currentPrintRemark = if (isPrintingFromHistory) {
                lastTransaction?.transaction?.orderRemark?.trim()?.ifBlank { null }
            } else {
                orderRemark?.trim()?.ifBlank { null }
            }
            currentPrintInfo = if (isPrintingFromHistory) {
                val trx = lastTransaction?.transaction
                KitchenPrintInfo(trx?.orderNote, trx?.customerName, trx?.orderType, trx?.tableName)
            } else {
                cartInfo
            }
            if (isPrintingFromHistory) {
                // Transaksi tersimpan/dibayar: beri tahu server agar itemnya muncul di tab Pesanan.
                sendHistoryTransactionToKitchen()
            }
            val snapshotTickets = tickets.mapValues { it.value.toList() }
            receiptTickets = snapshotTickets.toMutableMap()
            currentPrintType = if (type == "PERUBAHAN") "PERUBAHAN PESANAN" else "CETAK ULANG PESANAN"
            showKitchenPrintDialog = false
            if (context != null && !isShowPrintPreviewEnabled(context)) {
                printKitchenTickets(context, snapshotTickets)
                closeSimulatedReceipt(context, userName, outletName, onAutoFinishCheckout)
            } else {
                showSimulatedReceipt = true
            }
        } else {
            showKitchenPrintDialog = false
            if (context != null) {
                handlePendingReceipt(context, userName, outletName, onAutoFinishCheckout)
            }
        }
    }

    fun toggleStationSelection(station: String) {
        if (selectedStations.contains(station)) {
            selectedStations.remove(station)
        } else {
            selectedStations.add(station)
        }
    }

    fun closeSimulatedReceipt(
        context: android.content.Context? = null,
        userName: String = "",
        outletName: String = "",
        onAutoFinishCheckout: (() -> Unit)? = null
    ) {
        showSimulatedReceipt = false
        receiptTickets.clear()
    }

    fun closeKitchenPrintDialog(
        context: android.content.Context? = null,
        userName: String = "",
        outletName: String = "",
        onAutoFinishCheckout: (() -> Unit)? = null
    ) {
        showKitchenPrintDialog = false
    }

    /** True bila riwayat gagal dimuat; beda dengan "memang belum ada transaksi". */
    var historyLoadFailed by mutableStateOf(false)
        private set

    private var historyJob: kotlinx.coroutines.Job? = null

    fun fetchTransactionHistory(
        startDate: String? = null,
        endDate: String? = null,
        search: String? = null,
        nidOutlet: String? = null,
        nidPayment: String? = null,
        category: String? = activeTransactionCategory
    ) {
        // Batalkan request lama agar hasilnya tidak menimpa yang baru.
        historyJob?.cancel()
        transactionHistory.clear()
        historyLoadFailed = false
        isHistoryLoading = true
        historyJob = viewModelScope.launch {
            try {
                val response = RetrofitClient.apiService.getTransactions(
                    startDate = startDate,
                    endDate = endDate,
                    search = search,
                    outletId = nidOutlet,
                    paymentId = nidPayment,
                    category = category ?: activeTransactionCategory
                )
                if (response.isSuccessful && response.body()?.success == true) {
                    val data = response.body()?.data ?: emptyList()
                    val uniqueData = data.distinctBy { it.transactionNo.ifBlank { it.id } }
                        .sortedWith(
                            // Tanggal + jam terbaru dulu ("T" disamakan dengan spasi), baru nomor transaksi.
                            compareByDescending<TransactionModel> { it.transactionDate.replace('T', ' ') }
                                .thenByDescending { it.transactionNo.ifBlank { it.id } }
                        )
                    transactionHistory.clear()
                    transactionHistory.addAll(uniqueData)
                } else {
                    Log.e("TransactionHistory", "Gagal: ${response.message()}")
                    historyLoadFailed = true
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("TransactionHistory", "Error: ${e.message}", e)
                historyLoadFailed = true
            } finally {
                if (isActive) isHistoryLoading = false
            }
        }
    }

    var isVoidRefundLoading by mutableStateOf(false)
        private set
    var voidRefundError by mutableStateOf<String?>(null)

    fun voidTransaction(
        transactionId: String,
        note: String,
        nidOutlet: String? = null,
        passKey: String? = null,
        onSuccess: (id.my.matahati.pos.model.TransactionData?) -> Unit
    ) {
        viewModelScope.launch {
            isVoidRefundLoading = true
            voidRefundError = null
            try {
                val request = id.my.matahati.pos.model.VoidTransactionRequest(voidNote = note, passKey = passKey)
                val response = RetrofitClient.apiService.voidTransaction(transactionId, request)
                if (response.isSuccessful && response.body()?.success == true) {
                    val updatedData = response.body()?.data
                    fetchTransactionHistory(nidOutlet = nidOutlet)
                    onSuccess(updatedData)
                } else {
                    val fallback = response.body()?.message ?: "Gagal membatalkan transaksi: ${response.message()}"
                    voidRefundError = extractErrorMessage(response, fallback)
                }
            } catch (e: Exception) {
                Log.e("VoidTransaction", "Error: ${e.message}", e)
                voidRefundError = "Gagal membatalkan transaksi: ${e.message}"
            } finally {
                isVoidRefundLoading = false
            }
        }
    }

    fun refundTransaction(
        transactionId: String,
        note: String,
        nidOutlet: String? = null,
        passKey: String? = null,
        onSuccess: (id.my.matahati.pos.model.TransactionData?) -> Unit
    ) {
        viewModelScope.launch {
            isVoidRefundLoading = true
            voidRefundError = null
            try {
                val request = id.my.matahati.pos.model.RefundTransactionRequest(refundNote = note, passKey = passKey)
                val response = RetrofitClient.apiService.refundTransaction(transactionId, request)
                if (response.isSuccessful && response.body()?.success == true) {
                    val updatedData = response.body()?.data
                    fetchTransactionHistory(nidOutlet = nidOutlet)
                    onSuccess(updatedData)
                } else {
                    val fallback = response.body()?.message ?: "Gagal merefund transaksi: ${response.message()}"
                    voidRefundError = extractErrorMessage(response, fallback)
                }
            } catch (e: Exception) {
                Log.e("RefundTransaction", "Error: ${e.message}", e)
                voidRefundError = "Gagal merefund transaksi: ${e.message}"
            } finally {
                isVoidRefundLoading = false
            }
        }
    }

    fun voidItemTransaction(
        transactionId: String,
        items: List<id.my.matahati.pos.model.ItemVoidRefundRequestItem>,
        reason: String,
        nidOutlet: String? = null,
        passKey: String? = null,
        onSuccess: (id.my.matahati.pos.model.TransactionData?) -> Unit
    ) {
        viewModelScope.launch {
            isVoidRefundLoading = true
            voidRefundError = null
            try {
                val request = id.my.matahati.pos.model.ItemVoidRefundRequest(items = items, reason = reason, passKey = passKey)
                val response = RetrofitClient.apiService.voidItemTransaction(transactionId, request)
                if (response.isSuccessful && response.body()?.success == true) {
                    val updatedData = response.body()?.data
                    fetchTransactionHistory(nidOutlet = nidOutlet)
                    onSuccess(updatedData)
                } else {
                    val fallback = response.body()?.message ?: "Gagal membatalkan item: ${response.message()}"
                    voidRefundError = extractErrorMessage(response, fallback)
                }
            } catch (e: Exception) {
                Log.e("VoidItemTransaction", "Error: ${e.message}", e)
                voidRefundError = "Gagal membatalkan item: ${e.message}"
            } finally {
                isVoidRefundLoading = false
            }
        }
    }

    fun refundItemTransaction(
        transactionId: String,
        items: List<id.my.matahati.pos.model.ItemVoidRefundRequestItem>,
        reason: String,
        nidOutlet: String? = null,
        passKey: String? = null,
        onSuccess: (id.my.matahati.pos.model.TransactionData?) -> Unit
    ) {
        viewModelScope.launch {
            isVoidRefundLoading = true
            voidRefundError = null
            try {
                val request = id.my.matahati.pos.model.ItemVoidRefundRequest(items = items, reason = reason, passKey = passKey)
                val response = RetrofitClient.apiService.refundItemTransaction(transactionId, request)
                if (response.isSuccessful && response.body()?.success == true) {
                    val updatedData = response.body()?.data
                    fetchTransactionHistory(nidOutlet = nidOutlet)
                    onSuccess(updatedData)
                } else {
                    val fallback = response.body()?.message ?: "Gagal merefund item: ${response.message()}"
                    voidRefundError = extractErrorMessage(response, fallback)
                }
            } catch (e: Exception) {
                Log.e("RefundItemTransaction", "Error: ${e.message}", e)
                voidRefundError = "Gagal merefund item: ${e.message}"
            } finally {
                isVoidRefundLoading = false
            }
        }
    }

    // Settle Payment / Pelunasan DP
    var isSettlePaymentLoading by mutableStateOf(false)
        private set
    var settlePaymentError by mutableStateOf<String?>(null)

    fun settlePayment(
        transactionId: String,
        request: id.my.matahati.pos.model.SettlePaymentRequest,
        nidOutlet: String? = null,
        onSuccess: (id.my.matahati.pos.model.TransactionData?) -> Unit
    ) {
        viewModelScope.launch {
            isSettlePaymentLoading = true
            settlePaymentError = null
            try {
                val response = RetrofitClient.apiService.settlePayment(transactionId, request)
                if (response.isSuccessful && response.body()?.success == true) {
                    val updatedData = response.body()?.data
                    fetchTransactionHistory(nidOutlet = nidOutlet)
                    onSuccess(updatedData)
                } else {
                    val msg = response.body()?.message ?: "Gagal memproses pelunasan: ${response.message()}"
                    settlePaymentError = msg
                }
            } catch (e: Exception) {
                Log.e("SettlePayment", "Error: ${e.message}", e)
                settlePaymentError = "Gagal memproses pelunasan: ${e.message}"
            } finally {
                isSettlePaymentLoading = false
            }
        }
    }

    // Pesanan Real-Time (layar dapur): data & status centang per item dari api/pos/kitchen-orders
    val pesananRealtime = PesananRealtimeState(viewModelScope)
}

/** Keterangan yang dicetak di tiket dapur selain daftar item. */
data class KitchenPrintInfo(
    val orderNote: String? = null,
    val customerName: String? = null,
    val orderType: String? = null,
    val tableName: String? = null
)
