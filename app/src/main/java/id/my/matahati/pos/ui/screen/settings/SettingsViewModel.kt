package id.my.matahati.pos.ui.screen.settings

import android.annotation.SuppressLint
import android.app.Application
import android.bluetooth.BluetoothDevice
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.compose.runtime.mutableStateMapOf
import id.my.matahati.pos.data.printer.EscPosFormatter
import id.my.matahati.pos.data.printer.PrinterConnectionManager
import id.my.matahati.pos.data.repository.PrinterRepository
import id.my.matahati.pos.data.remote.RetrofitClient
import id.my.matahati.pos.model.CartMenuItem
import id.my.matahati.pos.model.LocalPrinter
import id.my.matahati.pos.model.PosUser
import id.my.matahati.pos.model.PrinterRole
import id.my.matahati.pos.model.PrinterType
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = PrinterRepository(application)
    private val connectionManager = PrinterConnectionManager(application)
    private val formatter = EscPosFormatter()
    private val prefs = application.getSharedPreferences("pos_prefs", android.content.Context.MODE_PRIVATE)

    var printers = mutableStateListOf<LocalPrinter>()

    var showAddDialog by mutableStateOf(false)
    var editingPrinter by mutableStateOf<LocalPrinter?>(null)
    var printerToDelete by mutableStateOf<LocalPrinter?>(null)
    var isTestingConnection by mutableStateOf(false)
    var testResultMessage by mutableStateOf<String?>(null)

    // Operator States
    val servedByUsers = mutableStateListOf<PosUser>()
    var selectedServedBy by mutableStateOf<PosUser?>(null)
    var showServedByDialog by mutableStateOf(false)

    var isConfirmOrderEnabled by mutableStateOf(false)
        private set

    var isShowPrintPreviewEnabled by mutableStateOf(false)
        private set

    var isShowPdfDialogEnabled by mutableStateOf(false)
        private set

    var isKeepScreenOnEnabled by mutableStateOf(true)
        private set

    var defaultTransactionMode by mutableStateOf("OFFLINE")
        private set

    var cartMenuStates = mutableStateMapOf<CartMenuItem, Boolean>()

    init {
        loadPrinters()
        loadPaymentSettings()
        loadCartMenuSettings()
    }

    fun loadCartMenuSettings() {
        cartMenuStates.clear()
        CartMenuItem.entries.forEach { item ->
            cartMenuStates[item] = prefs.getBoolean(item.key, item.defaultEnabled)
        }
    }

    fun updateCartMenuItemEnabled(item: CartMenuItem, enabled: Boolean) {
        cartMenuStates[item] = enabled
        prefs.edit().putBoolean(item.key, enabled).apply()
    }

    fun loadPaymentSettings() {
        isConfirmOrderEnabled = prefs.getBoolean("confirm_order_before_payment", false)
        isShowPrintPreviewEnabled = prefs.getBoolean("show_print_preview", false)
        isShowPdfDialogEnabled = prefs.getBoolean("show_pdf_dialog", false)
        isKeepScreenOnEnabled = prefs.getBoolean("keep_screen_on", true)
        defaultTransactionMode = prefs.getString("default_transaction_mode", "OFFLINE") ?: "OFFLINE"
    }

    fun updateConfirmOrderEnabled(enabled: Boolean) {
        isConfirmOrderEnabled = enabled
        prefs.edit().putBoolean("confirm_order_before_payment", enabled).apply()
    }

    fun updateShowPrintPreviewEnabled(enabled: Boolean) {
        isShowPrintPreviewEnabled = enabled
        prefs.edit().putBoolean("show_print_preview", enabled).apply()
    }

    fun updateShowPdfDialogEnabled(enabled: Boolean) {
        isShowPdfDialogEnabled = enabled
        prefs.edit().putBoolean("show_pdf_dialog", enabled).apply()
    }

    fun updateKeepScreenOnEnabled(enabled: Boolean) {
        isKeepScreenOnEnabled = enabled
        prefs.edit().putBoolean("keep_screen_on", enabled).apply()
    }

    fun updateDefaultTransactionMode(mode: String) {
        defaultTransactionMode = mode.uppercase()
        prefs.edit().putString("default_transaction_mode", mode.uppercase()).apply()
    }

    fun loadServedByUsers(outletId: Int?, currentUserId: String? = null, currentUserName: String? = null) {
        viewModelScope.launch {
            try {
                val validOutlet = if (outletId != null && outletId > 0) outletId else 1
                val response = RetrofitClient.apiService.getPosUsers(validOutlet)
                if (response.isSuccessful && response.body()?.success == true) {
                    val list = response.body()?.data ?: emptyList()
                    servedByUsers.clear()
                    servedByUsers.addAll(list)
                    
                    val matchedUser = servedByUsers.find { posUser ->
                        (currentUserId != null && posUser.nidUser.toString() == currentUserId) ||
                        (currentUserName != null && posUser.name.equals(currentUserName, ignoreCase = true))
                    }
                    if (selectedServedBy == null) {
                        selectedServedBy = matchedUser ?: servedByUsers.firstOrNull()
                    }
                }
            } catch (e: Exception) {
                // Ignore error
            }
        }
    }

    fun loadPrinters() {
        printers.clear()
        printers.addAll(repository.getPrinters())
    }

    fun addOrUpdatePrinter(printer: LocalPrinter) {
        repository.addOrUpdatePrinter(printer)
        loadPrinters()
        showAddDialog = false
        editingPrinter = null
    }

    fun deletePrinter(printerId: String) {
        repository.deletePrinter(printerId)
        loadPrinters()
    }

    fun getPairedBluetoothDevices(): List<BluetoothDevice> {
        return connectionManager.getPairedBluetoothDevices()
    }

    fun testConnection(printer: LocalPrinter) {
        isTestingConnection = true
        testResultMessage = null
        viewModelScope.launch {
            val result = connectionManager.testConnection(printer)
            isTestingConnection = false
            testResultMessage = result.getOrNull() ?: result.exceptionOrNull()?.message ?: "Gagal tes koneksi."
        }
    }

    fun testPrint(printer: LocalPrinter) {
        isTestingConnection = true
        testResultMessage = null
        viewModelScope.launch {
            val data = formatter.formatTestPrint()
            val result = connectionManager.printData(printer, data)
            isTestingConnection = false
            if (result.isSuccess) {
                testResultMessage = "Test print berhasil dikirim ke printer."
            } else {
                testResultMessage = result.exceptionOrNull()?.message ?: "Gagal test print."
            }
        }
    }

    fun clearTestMessage() {
        testResultMessage = null
    }
}