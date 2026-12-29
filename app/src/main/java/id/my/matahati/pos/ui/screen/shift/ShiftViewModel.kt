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
                val request = CashMovementRequest(amount = amount, userId = targetUserId)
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
                val request = CashMovementRequest(amount = amount, userId = targetUserId)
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
                val request = CloseShiftRequest(actualCash = actualCashAmount, userId = targetUserId)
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
