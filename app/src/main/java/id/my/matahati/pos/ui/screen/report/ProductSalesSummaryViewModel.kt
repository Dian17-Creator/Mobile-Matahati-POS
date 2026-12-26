package id.my.matahati.pos.ui.screen.report

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.my.matahati.pos.data.printer.BluetoothPrinterManager
import id.my.matahati.pos.data.printer.EscPosFormatter
import id.my.matahati.pos.data.printer.PrinterConnectionManager
import id.my.matahati.pos.data.remote.RetrofitClient
import id.my.matahati.pos.data.remote.toUserMessage
import id.my.matahati.pos.data.repository.PrinterRepository
import id.my.matahati.pos.model.LocalPrinter
import id.my.matahati.pos.model.PrinterRole
import id.my.matahati.pos.model.PrinterType
import id.my.matahati.pos.model.ProductSalesSummaryHeader
import id.my.matahati.pos.model.ProductSalesSummaryItem
import kotlinx.coroutines.launch

class ProductSalesSummaryViewModel : ViewModel() {

    var isLoading by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    var summaryHeader by mutableStateOf<ProductSalesSummaryHeader?>(null)
        private set

    var itemsList by mutableStateOf<List<ProductSalesSummaryItem>>(emptyList())
        private set

    var showBottomSheet by mutableStateOf(false)
    var selectedDayDisplay by mutableStateOf("")
    var selectedDayApi by mutableStateOf("")

    var showReceiptPreview by mutableStateOf(false)
    var isPrinting by mutableStateOf(false)
    var printMessage by mutableStateOf<String?>(null)

    fun openDaySummary(displayLabel: String, apiDate: String, nidOutlet: String? = null) {
        selectedDayDisplay = displayLabel
        selectedDayApi = apiDate
        showBottomSheet = true
        fetchSummary(apiDate = apiDate, nidOutlet = nidOutlet)
    }

    fun closeBottomSheet() {
        showBottomSheet = false
    }

    fun openReceiptPreview() {
        showReceiptPreview = true
    }

    fun closeReceiptPreview() {
        showReceiptPreview = false
    }

    fun fetchSummary(apiDate: String, nidOutlet: String? = null, context: Context? = null) {
        viewModelScope.launch {
            isLoading = true
            errorMessage = null
            try {
                val outletIdInt = nidOutlet?.toIntOrNull()
                val category = context?.getSharedPreferences("pos_prefs", Context.MODE_PRIVATE)
                    ?.getString("default_transaction_category", "ONLINE") ?: "ONLINE"

                var loadedFromEndpoint = false

                // 1. Coba panggil endpoint resmi ringkasan produk
                try {
                    val response = RetrofitClient.apiService.getProductSalesSummary(
                        dateFrom = apiDate,
                        dateTo = apiDate,
                        outletId = outletIdInt,
                        category = category
                    )

                    if (response.isSuccessful && response.body() != null) {
                        val body = response.body()!!
                        if (body.success && body.data != null && body.data.items.isNotEmpty()) {
                            summaryHeader = body.data.summary
                            itemsList = body.data.items
                            loadedFromEndpoint = true
                        }
                    }
                } catch (_: Exception) {
                    // Abaikan exception untuk mengaktifkan fallback kalkulasi realtime di bawah
                }

                // 2. Jika endpoint backend menolak / error / data kosong (karena shift belum close),
                // Lakukan kalkulasi REAL-TIME kumulatif dari seluruh transaksi hari tersebut!
                if (!loadedFromEndpoint) {
                    fetchRealtimeProductSummaryFromTransactions(
                        apiDate = apiDate,
                        outletId = nidOutlet,
                        category = category
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.toUserMessage()
            } finally {
                isLoading = false
            }
        }
    }

    private suspend fun fetchRealtimeProductSummaryFromTransactions(
        apiDate: String,
        outletId: String?,
        category: String
    ) {
        val txResponse = RetrofitClient.apiService.getTransactions(
            startDate = apiDate,
            endDate = apiDate,
            outletId = outletId,
            category = category
        )

        if (txResponse.isSuccessful && txResponse.body() != null && txResponse.body()!!.success) {
            val transactions = txResponse.body()!!.data ?: emptyList()

            // Filter transaksi valid (bukan VOID / CANCELLED / REFUND)
            val validTransactions = transactions.filter { t ->
                !t.isFullyReversed &&
                        !t.status.equals("CANCELLED", ignoreCase = true) &&
                        !t.status.equals("VOID", ignoreCase = true) &&
                        !t.status.equals("REFUND", ignoreCase = true)
            }

            data class TempItem(
                val productId: Long,
                val productName: String,
                val categoryName: String,
                val price: Double,
                var soldQty: Int,
                var totalSales: Double
            )

            val productMap = mutableMapOf<String, TempItem>()

            validTransactions.forEach { tx ->
                val txSubtotal = tx.subtotal.toDoubleOrNull() ?: 0.0
                val txDiscount = tx.discount.toDoubleOrNull() ?: 0.0

                tx.details?.forEach { detail ->
                    val netQty = detail.qtyAvailable
                    if (netQty > 0) {
                        val price = detail.price.toDoubleOrNull() ?: 0.0
                        val itemGross = price * netQty
                        val itemDiscount = if (txSubtotal > 0 && txDiscount > 0) {
                            (itemGross / txSubtotal) * txDiscount
                        } else {
                            0.0
                        }
                        val itemNetTotal = maxOf(0.0, itemGross - itemDiscount)

                        val pId = detail.productId.toLongOrNull() ?: 0L
                        val pName = detail.productName.ifBlank { "Produk Tanpa Nama" }
                        val key = if (pId > 0) "ID_$pId" else "NAME_$pName"

                        val existing = productMap[key]
                        if (existing != null) {
                            existing.soldQty += netQty
                            existing.totalSales += itemNetTotal
                        } else {
                            productMap[key] = TempItem(
                                productId = pId,
                                productName = pName,
                                categoryName = "",
                                price = price,
                                soldQty = netQty,
                                totalSales = itemNetTotal
                            )
                        }
                    }
                }
            }

            val items = productMap.values.map {
                ProductSalesSummaryItem(
                    productId = it.productId,
                    productName = it.productName,
                    categoryName = it.categoryName,
                    price = it.price,
                    soldQty = it.soldQty,
                    totalSales = it.totalSales
                )
            }.sortedByDescending { it.soldQty }

            val grandTotalQty = items.sumOf { it.soldQty }
            val grandTotalSales = items.sumOf { it.totalSales }

            summaryHeader = ProductSalesSummaryHeader(
                grandTotalQty = grandTotalQty,
                grandTotalSales = grandTotalSales
            )
            itemsList = items
            errorMessage = null
        } else {
            val errText = txResponse.errorBody()?.string()
            errorMessage = parseErrorMessage(errText, txResponse.code())
        }
    }

    private fun parseErrorMessage(errorBody: String?, statusCode: Int): String {
        if (errorBody.isNullOrBlank()) return "Gagal mengambil data ($statusCode)"
        return try {
            val json = org.json.JSONObject(errorBody)
            json.optString("message", "Gagal mengambil data ($statusCode)")
        } catch (_: Exception) {
            "Gagal mengambil data ($statusCode)"
        }
    }

    fun printToPhysicalPrinter(context: Context, savedOutletName: String? = null) {
        viewModelScope.launch {
            isPrinting = true
            printMessage = null
            try {
                val repo = PrinterRepository(context)
                val printers = repo.getPrinters()
                val receiptPrinter = printers.find { it.role == PrinterRole.RECEIPT }

                val connectionManager = PrinterConnectionManager(context)
                val formatter = EscPosFormatter(cols = 32)
                val printBytes = formatter.formatProductSalesSummaryReceipt(
                    dateDisplay = selectedDayDisplay,
                    items = itemsList,
                    header = summaryHeader,
                    savedOutletName = savedOutletName,
                    apiDate = selectedDayApi,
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

                if (result.isSuccess) {
                    printMessage = "Berhasil mencetak ke printer fisik"
                } else {
                    printMessage = "Gagal mencetak: ${result.exceptionOrNull()?.localizedMessage ?: "Cek koneksi printer"}"
                }
            } catch (e: Exception) {
                printMessage = "Terjadi kesalahan saat mencetak: ${e.localizedMessage}"
            } finally {
                isPrinting = false
            }
        }
    }

    fun isShowPrintPreviewEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences("pos_prefs", Context.MODE_PRIVATE)
        return prefs.getBoolean("show_print_preview", false)
    }

    fun clearPrintMessage() {
        printMessage = null
    }
}
