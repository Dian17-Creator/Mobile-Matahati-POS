package id.my.matahati.pos.ui.screen.shift

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.my.matahati.pos.data.printer.BluetoothPrinterManager
import id.my.matahati.pos.data.printer.EscPosFormatter
import id.my.matahati.pos.data.printer.PrinterConnectionManager
import id.my.matahati.pos.data.remote.RetrofitClient
import id.my.matahati.pos.data.repository.PrinterRepository
import id.my.matahati.pos.model.CashMovementRequest
import id.my.matahati.pos.model.CloseShiftRequest
import id.my.matahati.pos.model.LocalPrinter
import id.my.matahati.pos.model.OpenShiftRequest
import id.my.matahati.pos.model.PrinterRole
import id.my.matahati.pos.model.PrinterType
import id.my.matahati.pos.model.ShiftResponse
import id.my.matahati.pos.model.getExpectedCashAmount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

class ShiftViewModel : ViewModel() {
    var activeUserId: Int? by mutableStateOf(null)

    var currentShift by mutableStateOf<ShiftResponse?>(null)
        private set

    val shiftHistory = mutableStateListOf<ShiftResponse>()

    var selectedShiftDetail by mutableStateOf<ShiftResponse?>(null)
        private set

    var isCurrentShiftLoading by mutableStateOf(false)
        private set

    /** True bila status shift tidak bisa dicek; beda dengan "belum membuka shift". */
    var shiftCheckFailed by mutableStateOf(false)
        private set

    private var shiftCheckJob: kotlinx.coroutines.Job? = null
    private var shiftCheckKey: String? = null

    var isHistoryLoading by mutableStateOf(false)
        private set

    var historyLoadFailed by mutableStateOf(false)
        private set

    private var historyJob: kotlinx.coroutines.Job? = null

    var isSubmitting by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)

    var successMessage by mutableStateOf<String?>(null)

    fun checkCurrentShift(outletId: String?, context: android.content.Context? = null, userId: Int? = null, onResult: ((hasActiveShift: Boolean) -> Unit)? = null) {
        if (userId != null) {
            activeUserId = userId
        }
        val targetUserId = userId ?: activeUserId
        val parsedOutlet = outletId?.toIntOrNull() ?: 1
        shiftCheckJob?.cancel()
        // Shift milik outlet atau operator lain tidak boleh tersisa bila pengecekan gagal.
        val key = "$parsedOutlet:$targetUserId"
        if (shiftCheckKey != key) {
            shiftCheckKey = key
            currentShift = null
            shiftCheckFailed = false
        }
        isCurrentShiftLoading = true
        shiftCheckJob = viewModelScope.launch {
            try {
                val response = RetrofitClient.apiService.getCurrentShift(parsedOutlet, category = null, userId = targetUserId)
                val body = response.body()
                if (response.isSuccessful && body?.success == true) {
                    currentShift = body.data?.takeIf { it.status.uppercase() == "OPEN" }
                    shiftCheckFailed = false
                    onResult?.invoke(currentShift != null)
                } else {
                    Log.e("ShiftViewModel", "Gagal checkCurrentShift: HTTP ${response.code()}")
                    shiftCheckFailed = true
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("ShiftViewModel", "Error checkCurrentShift: ${e.message}", e)
                shiftCheckFailed = true
            } finally {
                if (isActive) isCurrentShiftLoading = false
            }
        }
    }

    fun openShift(outletId: String?, openingCashAmount: Double, userId: Int? = null, onSuccess: (() -> Unit)? = null) {
        if (openingCashAmount < 0) {
            errorMessage = "Kas awal tidak boleh bernilai negatif."
            return
        }

        if (userId != null) activeUserId = userId
        val targetUserId = userId ?: activeUserId
        val parsedOutlet = outletId?.toIntOrNull() ?: 1
        isSubmitting = true
        errorMessage = null

        viewModelScope.launch {
            try {
                val request = OpenShiftRequest(
                    outletId = parsedOutlet,
                    openingCash = openingCashAmount,
                    userId = targetUserId
                )
                val response = RetrofitClient.apiService.openShift(request)
                if (response.isSuccessful && response.body()?.success == true) {
                    currentShift = response.body()?.data
                    shiftCheckFailed = false
                    successMessage = "Shift berhasil dibuka."
                    onSuccess?.invoke()
                } else {
                    val errStr = response.errorBody()?.string()
                    errorMessage = parseError(errStr, response.code())
                }
            } catch (e: Exception) {
                errorMessage = "Gagal membuka shift: ${e.localizedMessage}"
            } finally {
                isSubmitting = false
            }
        }
    }

    fun startShift(outletId: String?, openingCashAmount: Double, userId: Int? = null, onSuccess: (() -> Unit)? = null) {
        openShift(outletId, openingCashAmount, userId, onSuccess)
    }

    fun cashIn(amount: Double, outletId: String? = null, userId: Int? = null, onSuccess: (() -> Unit)? = null) {
        if (amount <= 0) {
            errorMessage = "Nominal harus lebih dari 0."
            return
        }

        if (userId != null) activeUserId = userId
        val targetUserId = userId ?: activeUserId
        isSubmitting = true
        errorMessage = null

        viewModelScope.launch {
            try {
                val request = CashMovementRequest(amount = amount, userId = targetUserId, outletId = outletId?.toIntOrNull())
                val response = RetrofitClient.apiService.cashIn(request)
                if (response.isSuccessful && response.body()?.success == true) {
                    currentShift = response.body()?.data
                    shiftCheckFailed = false
                    successMessage = "Kas Masuk berhasil dicatat."
                    checkCurrentShift(outletId, userId = targetUserId)
                    onSuccess?.invoke()
                } else {
                    val errStr = response.errorBody()?.string()
                    errorMessage = parseError(errStr, response.code())
                }
            } catch (e: Exception) {
                errorMessage = "Gagal mencatat Kas Masuk: ${e.localizedMessage}"
            } finally {
                isSubmitting = false
            }
        }
    }

    fun cashOut(amount: Double, outletId: String? = null, userId: Int? = null, onSuccess: (() -> Unit)? = null) {
        if (amount <= 0) {
            errorMessage = "Nominal harus lebih dari 0."
            return
        }

        if (userId != null) activeUserId = userId
        val targetUserId = userId ?: activeUserId
        isSubmitting = true
        errorMessage = null

        viewModelScope.launch {
            try {
                val request = CashMovementRequest(amount = amount, userId = targetUserId, outletId = outletId?.toIntOrNull())
                val response = RetrofitClient.apiService.cashOut(request)
                if (response.isSuccessful && response.body()?.success == true) {
                    currentShift = response.body()?.data
                    shiftCheckFailed = false
                    successMessage = "Kas Keluar berhasil dicatat."
                    checkCurrentShift(outletId, userId = targetUserId)
                    onSuccess?.invoke()
                } else {
                    val errStr = response.errorBody()?.string()
                    errorMessage = parseError(errStr, response.code())
                }
            } catch (e: Exception) {
                errorMessage = "Gagal mencatat Kas Keluar: ${e.localizedMessage}"
            } finally {
                isSubmitting = false
            }
        }
    }

    fun closeShift(
        actualCashAmount: Double,
        outletId: String? = null,
        userId: Int? = null,
        onSuccess: (() -> Unit)? = null
    ) {
        if (actualCashAmount < 0) {
            errorMessage = "Jumlah uang kas fisik tidak boleh bernilai negatif."
            return
        }

        if (userId != null) activeUserId = userId
        val targetUserId = userId ?: activeUserId
        isSubmitting = true
        errorMessage = null

        viewModelScope.launch {
            try {
                val request = CloseShiftRequest(actualCash = actualCashAmount, userId = targetUserId, outletId = outletId?.toIntOrNull())
                val response = RetrofitClient.apiService.closeShift(request)
                if (response.isSuccessful && response.body()?.success == true) {
                    currentShift = null
                    shiftCheckFailed = false
                    successMessage = "Shift berhasil ditutup."
                    fetchShiftHistory(outletId, userId = targetUserId)
                    onSuccess?.invoke()
                } else {
                    val errStr = response.errorBody()?.string()
                    errorMessage = parseError(errStr, response.code())
                }
            } catch (e: Exception) {
                errorMessage = "Gagal menutup shift: ${e.localizedMessage}"
            } finally {
                isSubmitting = false
            }
        }
    }

    fun fetchShiftHistory(outletId: String?, date: String? = null, context: android.content.Context? = null, userId: Int? = null) {
        val parsedOutlet = outletId?.toIntOrNull()
        historyJob?.cancel()
        isHistoryLoading = true
        historyLoadFailed = false
        shiftHistory.clear()

        historyJob = viewModelScope.launch {
            try {
                val response = RetrofitClient.apiService.getShiftHistory(parsedOutlet, date, category = null, userId = userId)
                if (response.isSuccessful && response.body()?.success == true) {
                    val list = response.body()?.data
                    shiftHistory.clear()
                    if (!list.isNullOrEmpty()) {
                        shiftHistory.addAll(list.sortedWith(compareBy<ShiftResponse> { it.openedAt }.thenBy { it.shiftNo }))
                    }
                } else {
                    Log.e("ShiftViewModel", "Gagal memuat riwayat shift: ${response.message()}")
                    historyLoadFailed = true
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("ShiftViewModel", "Error fetchShiftHistory: ${e.message}", e)
                historyLoadFailed = true
            } finally {
                if (isActive) isHistoryLoading = false
            }
        }
    }

    // ---- Serah terima shift saat ganti operator ----

    private data class Handover(
        val outletId: Int,
        val oldUserId: Int,
        val newUserId: Int,
        val onSwitch: () -> Unit
    )

    private var pendingHandover by mutableStateOf<Handover?>(null)

    val isHandoverPromptVisible: Boolean get() = pendingHandover != null

    private var pendingOpen by mutableStateOf<Handover?>(null)

    /** Tawaran buka shift bila operator lama sudah tidak punya shift yang terbuka. */
    val isOpenShiftPromptVisible: Boolean get() = pendingOpen != null

    var isHandoverBusy by mutableStateOf(false)
        private set

    var handoverMessage by mutableStateOf<String?>(null)

    /**
     * Ganti operator. Bila operator lama masih punya shift OPEN di outlet ini, tampilkan
     * pilihan serah terima dulu. Bila sudah ditutup, tawarkan buka shift untuk operator baru.
     * [onSwitch] selalu dipanggil, apa pun pilihannya.
     */
    fun requestOperatorSwitch(outletId: String?, oldUserId: Int?, newUserId: Int, onSwitch: () -> Unit) {
        val parsedOutlet = outletId?.toIntOrNull()
        if (parsedOutlet == null || oldUserId == null || oldUserId == newUserId) {
            onSwitch()
            return
        }
        isHandoverBusy = true
        viewModelScope.launch {
            try {
                val handover = Handover(parsedOutlet, oldUserId, newUserId, onSwitch)
                if (fetchOpenShift(parsedOutlet, oldUserId) != null) {
                    pendingHandover = handover
                } else if (!offerOpenShift(handover)) {
                    onSwitch()
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("ShiftViewModel", "Error requestOperatorSwitch: ${e.message}", e)
                onSwitch()
                handoverMessage = "Operator sudah diganti, tetapi status shift operator sebelumnya tidak bisa dicek. Periksa di menu Shift."
            } finally {
                isHandoverBusy = false
            }
        }
    }

    /** Pilihan "Tidak": ganti operator tanpa menyentuh data shift. */
    fun skipHandover() {
        val handover = pendingHandover ?: return
        pendingHandover = null
        handover.onSwitch()
    }

    /** Pilihan "Ya": tutup shift lama dengan kas yang diharapkan, lalu buka shift operator baru dengan kas 0. */
    fun confirmHandover() {
        val handover = pendingHandover ?: return
        pendingHandover = null
        isHandoverBusy = true
        viewModelScope.launch {
            var isOldShiftClosed = false
            var isSwitchDeferred = false
            try {
                // Ambil ulang supaya nominal kas memakai transaksi terbaru.
                val oldShift = fetchOpenShift(handover.outletId, handover.oldUserId)
                if (oldShift == null) {
                    // Ditutup selagi pop-up terbuka (mis. dari perangkat lain).
                    isSwitchDeferred = offerOpenShift(handover)
                    if (!isSwitchDeferred) {
                        handoverMessage = "Shift operator sebelumnya sudah ditutup. Buka shift baru di menu Shift."
                    }
                    return@launch
                }
                val cash = (oldShift.expectedCash ?: oldShift.getExpectedCashAmount()).coerceAtLeast(0.0)

                val closeResponse = RetrofitClient.apiService.closeShift(
                    CloseShiftRequest(actualCash = cash, userId = handover.oldUserId, outletId = handover.outletId)
                )
                if (!closeResponse.isSuccessful || closeResponse.body()?.success != true) {
                    handoverMessage = "Shift sebelumnya belum ditutup: " +
                        parseError(closeResponse.errorBody()?.string(), closeResponse.code())
                    return@launch
                }
                isOldShiftClosed = true

                if (fetchOpenShift(handover.outletId, handover.newUserId) != null) {
                    handoverMessage = "Shift sebelumnya ditutup. Operator baru masih punya shift yang terbuka, jadi shift itu yang dipakai."
                    return@launch
                }

                val openError = openShiftFor(handover)
                handoverMessage = if (openError == null) {
                    "Shift sebelumnya ditutup dan shift baru dibuka."
                } else {
                    "Shift sebelumnya ditutup, tetapi shift baru gagal dibuka: $openError Buka shift di menu Shift."
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("ShiftViewModel", "Error confirmHandover: ${e.message}", e)
                handoverMessage = if (isOldShiftClosed) {
                    "Shift sebelumnya ditutup, tetapi shift baru belum terbuka. Periksa koneksi lalu buka di menu Shift."
                } else {
                    "Serah terima shift gagal. Periksa koneksi, lalu cek status shift di menu Shift."
                }
            } finally {
                isHandoverBusy = false
                if (!isSwitchDeferred) handover.onSwitch()
            }
        }
    }

    /** Pilihan "Tidak" pada tawaran buka shift: ganti operator saja. */
    fun declineOpenShift() {
        val handover = pendingOpen ?: return
        pendingOpen = null
        handover.onSwitch()
    }

    /** Pilihan "Ya": buka shift operator baru dengan kas awal 0. */
    fun acceptOpenShift() {
        val handover = pendingOpen ?: return
        pendingOpen = null
        isHandoverBusy = true
        viewModelScope.launch {
            try {
                val openError = openShiftFor(handover)
                handoverMessage = if (openError == null) {
                    "Shift baru dibuka."
                } else {
                    "Shift baru gagal dibuka: $openError Buka shift di menu Shift."
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("ShiftViewModel", "Error acceptOpenShift: ${e.message}", e)
                handoverMessage = "Shift baru belum terbuka. Periksa koneksi lalu buka di menu Shift."
            } finally {
                isHandoverBusy = false
                handover.onSwitch()
            }
        }
    }

    /** Buka shift dengan kas awal 0 langsung dari layar kasir. */
    fun quickOpenShift(outletId: String?, userId: Int?) {
        val parsedOutlet = outletId?.toIntOrNull()
        val targetUserId = userId ?: activeUserId
        if (parsedOutlet == null || targetUserId == null) {
            handoverMessage = "Outlet atau operator belum dikenali. Buka shift di menu Shift."
            return
        }
        pendingOpen = Handover(parsedOutlet, targetUserId, targetUserId) {
            checkCurrentShift(outletId, userId = targetUserId)
        }
        acceptOpenShift()
    }

    /** Null bila berhasil, selain itu pesan gagalnya. */
    private suspend fun openShiftFor(handover: Handover): String? {
        val response = RetrofitClient.apiService.openShift(
            OpenShiftRequest(outletId = handover.outletId, openingCash = 0.0, userId = handover.newUserId)
        )
        if (response.isSuccessful && response.body()?.success == true) return null
        return parseError(response.errorBody()?.string(), response.code())
    }

    /** Tampilkan tawaran buka shift. False bila operator baru sudah punya shift. */
    private suspend fun offerOpenShift(handover: Handover): Boolean {
        if (fetchOpenShift(handover.outletId, handover.newUserId) != null) return false
        pendingOpen = handover
        return true
    }

    /** Shift OPEN milik user di outlet, atau null bila tidak ada. Gagal cek dilempar sebagai exception. */
    private suspend fun fetchOpenShift(outletId: Int, userId: Int): ShiftResponse? {
        val response = RetrofitClient.apiService.getCurrentShift(outletId, category = null, userId = userId)
        val body = response.body()
        if (!response.isSuccessful || body?.success != true) {
            throw IllegalStateException("HTTP ${response.code()}")
        }
        return body.data?.takeIf { it.status.uppercase() == "OPEN" }
    }

    fun isShowPrintPreviewEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences("pos_prefs", Context.MODE_PRIVATE)
        return prefs.getBoolean("show_print_preview", false)
    }

    var isPrinting by mutableStateOf(false)
        private set

    var printMessage by mutableStateOf<String?>(null)

    fun printShift(
        context: Context,
        shift: ShiftResponse?,
        savedOutletName: String? = null,
        userName: String? = null
    ) {
        if (shift == null) {
            printMessage = "Tidak ada data shift untuk dicetak"
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            printMessage = "Izin Bluetooth belum diberikan. Silakan izinkan akses Bluetooth untuk aplikasi ini di Pengaturan HP."
            return
        }

        isPrinting = true
        printMessage = null

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val repository = PrinterRepository(context)
                val printers = repository.getPrinters()
                val receiptPrinter = printers.find { it.role == PrinterRole.RECEIPT }

                val connectionManager = PrinterConnectionManager(context)
                val formatter = EscPosFormatter(cols = 32)
                val printBytes = formatter.formatShiftReceipt(
                    shift = shift,
                    savedOutletName = savedOutletName,
                    userName = userName,
                    autoCut = receiptPrinter?.autoCut ?: true
                )

                val result = if (receiptPrinter != null) {
                    connectionManager.printData(receiptPrinter, printBytes)
                } else {
                    val prefs = context.getSharedPreferences("printer_prefs", Context.MODE_PRIVATE)
                    val address = prefs.getString("selected_printer_address", null)
                    if (!address.isNullOrBlank()) {
                        val fallbackPrinter = LocalPrinter(
                            id = "fallback",
                            name = "Saved Printer",
                            type = PrinterType.BLUETOOTH,
                            address = address,
                            role = PrinterRole.RECEIPT
                        )
                        connectionManager.printData(fallbackPrinter, printBytes)
                    } else {
                        val btManager = BluetoothPrinterManager(context)
                        val paired = btManager.getPairedDevices()
                        if (paired.isNotEmpty()) {
                            btManager.printData(paired.first().address, printBytes)
                        } else {
                            Result.failure(Exception("Printer belum terhubung. Silakan atur printer terlebih dahulu di menu Pengaturan."))
                        }
                    }
                }

                withContext(Dispatchers.Main) {
                    if (result.isSuccess) {
                        printMessage = "Berhasil mencetak laporan shift"
                    } else {
                        printMessage = "Gagal mencetak: ${result.exceptionOrNull()?.localizedMessage ?: "Cek koneksi printer"}"
                    }
                }
            } catch (e: SecurityException) {
                withContext(Dispatchers.Main) {
                    printMessage = "Izin Bluetooth belum diberikan. Silakan izinkan akses Bluetooth untuk aplikasi ini di Pengaturan HP."
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    printMessage = "Terjadi kesalahan saat mencetak: ${e.localizedMessage}"
                }
            } finally {
                withContext(Dispatchers.Main) {
                    isPrinting = false
                }
            }
        }
    }

    fun clearPrintMessage() {
        printMessage = null
    }

    fun selectShiftDetail(shift: ShiftResponse) {
        selectedShiftDetail = shift
    }

    fun clearShiftDetail() {
        selectedShiftDetail = null
    }

    fun clearError() {
        errorMessage = null
    }

    fun clearSuccess() {
        successMessage = null
    }

    private fun parseError(errorBody: String?, statusCode: Int): String {
        if (errorBody.isNullOrBlank()) return "Error ($statusCode)"
        return try {
            val json = JSONObject(errorBody)
            json.optString("message", "Error ($statusCode)")
        } catch (e: Exception) {
            "Error ($statusCode): $errorBody"
        }
    }
}
