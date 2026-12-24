package id.my.matahati.pos.ui.screen.home

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.gson.JsonParser
import id.my.matahati.pos.data.remote.RetrofitClient
import id.my.matahati.pos.model.KitchenItemCheckRequest
import id.my.matahati.pos.model.KitchenOrder
import id.my.matahati.pos.model.KitchenOrderItem
import id.my.matahati.pos.model.parseServerDateTimeMillis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import retrofit2.Response

/**
 * State & logika halaman Pesanan Real-Time (layar dapur).
 * Sumber data: api/pos/kitchen-orders. Status centang per item disimpan di server,
 * jadi semua device (kasir & dapur) melihat status yang sama.
 */
class PesananRealtimeState(private val scope: CoroutineScope) {

    /** Pesanan yang belum selesai, terlama di atas. */
    val activeOrders = mutableStateListOf<KitchenOrder>()

    /** Pesanan selesai hari ini, terbaru di atas. */
    val completedOrders = mutableStateListOf<KitchenOrder>()

    var isLoading by mutableStateOf(false)
        private set

    /** True bila server membalas 503: kolom DB fitur dapur belum ditambahkan. */
    var isFeatureUnavailable by mutableStateOf(false)
        private set

    /** Selisih jam server dikurangi jam device (ms), agar timer sama di semua device. */
    var serverClockOffsetMs by mutableLongStateOf(0L)
        private set

    /** Item yang request centangnya sedang diproses: key = "orderId:itemId", value = status centang yang dituju. */
    private val pendingItems = mutableStateMapOf<String, Boolean>()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)

    /** Pesan singkat untuk ditampilkan sebagai Toast (error / pesanan selesai). */
    val messages: SharedFlow<String> = _messages

    private val fetchMutex = Mutex()
    private var currentOutletId: String? = null

    /** Naik setiap ada perubahan centang, agar hasil polling yang dimulai sebelumnya tidak menimpa perubahan itu. */
    private var mutationVersion = 0

    fun isItemPending(orderId: Long, itemId: Long): Boolean = pendingItems.containsKey(itemKey(orderId, itemId))

    /** Ambil data satu kali (tanpa polling), untuk titik merah di tombol Pesanan. */
    fun syncOnce(outletId: String?) {
        scope.launch { refresh(outletId) }
    }

    /** Ambil ulang daftar pesanan. Dilewati bila pengambilan lain masih berjalan. */
    suspend fun refresh(outletId: String?) {
        if (outletId.isNullOrBlank()) return
        if (!fetchMutex.tryLock()) return

        try {
            if (currentOutletId != outletId) {
                currentOutletId = outletId
                activeOrders.clear()
                completedOrders.clear()
            }
            val versionAtStart = mutationVersion

            val response = RetrofitClient.apiService.getKitchenOrders(outletId)
            if (response.code() == HTTP_SERVICE_UNAVAILABLE) {
                isFeatureUnavailable = true
                return
            }

            val body = response.body()
            val data = body?.data
            if (!response.isSuccessful || body?.success != true || data == null) {
                Log.e(TAG, "Gagal mengambil pesanan dapur: HTTP ${response.code()}")
                return
            }

            isFeatureUnavailable = false
            if (outletId != currentOutletId || versionAtStart != mutationVersion || pendingItems.isNotEmpty()) {
                // Ada perubahan centang selama request berjalan; tunggu polling berikutnya.
                return
            }

            parseServerDateTimeMillis(data.serverTime)?.let { serverMillis ->
                serverClockOffsetMs = serverMillis - System.currentTimeMillis()
            }
            activeOrders.clear()
            activeOrders.addAll(data.active)
            completedOrders.clear()
            completedOrders.addAll(data.completed)
        } catch (e: Exception) {
            Log.e(TAG, "Gagal mengambil pesanan dapur: ${e.message}")
        } finally {
            fetchMutex.unlock()
        }
    }

    fun refreshManually(outletId: String?) {
        scope.launch {
            isLoading = true
            refresh(outletId)
            isLoading = false
        }
    }

    /**
     * Centang / batalkan centang item. Langsung berubah di layar, dikembalikan bila server menolak.
     * Item dengan lebih dari satu porsi disajikan satu per satu: tiap centang di tab Pesanan menyajikan satu porsi
     * (angka sisa berkurang), tiap centang di Riwayat membatalkan satu porsi.
     */
    fun toggleItem(order: KitchenOrder, item: KitchenOrderItem) {
        if (item.sentQuantity > 1) {
            changeServedQuantity(order, item, if (item.isServed) -1 else 1)
            return
        }
        val targetServed = !item.isServed
        submitServed(order, item, optimisticServed = targetServed, requestServed = targetServed, servedQuantity = null)
    }

    /**
     * Sajikan / batalkan sebagian porsi item yang punya lebih dari satu porsi.
     * [delta] = +1 menyajikan satu porsi lagi, -1 membatalkan satu porsi. Tampilan menunggu respons server
     * karena item bisa berpindah antara tab Pesanan dan Riwayat.
     */
    private fun changeServedQuantity(order: KitchenOrder, item: KitchenOrderItem, delta: Int) {
        val sent = item.sentQuantity
        if (sent <= 1) return

        val target = (item.servedQuantity + delta).coerceIn(0, sent)
        if (target == item.servedQuantity) return

        submitServed(
            order,
            item,
            optimisticServed = item.isServed,
            requestServed = target >= sent,
            servedQuantity = target
        )
    }

    private fun submitServed(
        order: KitchenOrder,
        item: KitchenOrderItem,
        optimisticServed: Boolean,
        requestServed: Boolean,
        servedQuantity: Int?
    ) {
        val key = itemKey(order.id, item.id)
        if (pendingItems.containsKey(key)) return

        if (!requestServed && order.status == STATUS_COMPLETED && !order.canReopen) {
            _messages.tryEmit("Pesanan ini sudah ditutup dan tidak bisa dibuka kembali.")
            return
        }

        mutationVersion++
        pendingItems[key] = optimisticServed
        replaceOrder(applyPendingItems(order), item.id)

        scope.launch {
            var resultMessage: String? = null
            var activePart: KitchenOrder? = null
            var historyPart: KitchenOrder? = null
            var synced = false
            try {
                val response = RetrofitClient.apiService.setKitchenItemServed(
                    transactionId = order.id,
                    detailId = item.id,
                    request = KitchenItemCheckRequest(
                        isServed = requestServed,
                        transactionCategory = order.transactionCategory,
                        servedQuantity = servedQuantity
                    )
                )
                val data = response.body()?.data
                if (response.isSuccessful && response.body()?.success == true && data != null) {
                    // Satu pesanan bisa terbelah: item belum tersaji di aktif, item sudah tersaji di riwayat.
                    activePart = data.activeOrder
                    historyPart = data.historyOrder
                    synced = true
                    if (data.isCompleted && order.status != STATUS_COMPLETED) {
                        resultMessage = "Pesanan ${order.transactionNo} selesai disajikan."
                    }
                } else {
                    resultMessage = errorMessageOf(response) ?: "Gagal memperbarui item (HTTP ${response.code()})."
                }
            } catch (e: Exception) {
                Log.e(TAG, "Gagal memperbarui item dapur: ${e.message}")
                resultMessage = "Gagal terhubung ke server. Coba lagi."
            } finally {
                pendingItems.remove(key)
                mutationVersion++
            }

            if (synced) {
                removeOrder(order.id)
                activePart?.let { placeActive(applyPendingItems(it)) }
                historyPart?.let { completedOrders.add(0, applyPendingItems(it)) }
            } else {
                // Gagal: kembalikan item ke status sebelum dicentang.
                findOrderWithItem(order.id, item.id)?.let { current ->
                    replaceOrder(applyPendingItems(current.withItemServed(item.id, item.isServed)), item.id)
                }
            }
            resultMessage?.let { _messages.tryEmit(it) }
        }
    }

    /** Terapkan status centang yang masih menunggu respons server, agar checkbox tidak berkedip. */
    private fun applyPendingItems(order: KitchenOrder): KitchenOrder {
        var result = order
        order.items.forEach { item ->
            pendingItems[itemKey(order.id, item.id)]?.let { served ->
                result = result.withItemServed(item.id, served)
            }
        }
        return result
    }

    /**
     * Ganti pesanan di daftar tempat [itemId] berada sekarang (tanpa memindahkan daftar).
     * Pesanan yang terbelah bisa ada di kedua daftar, jadi daftar dipilih lewat item yang diubah.
     */
    private fun replaceOrder(order: KitchenOrder, itemId: Long) {
        val activeIndex = activeOrders.indexOfFirst { it.id == order.id && it.items.any { i -> i.id == itemId } }
        if (activeIndex >= 0) {
            activeOrders[activeIndex] = order
            return
        }
        val completedIndex = completedOrders.indexOfFirst { it.id == order.id && it.items.any { i -> i.id == itemId } }
        if (completedIndex >= 0) {
            completedOrders[completedIndex] = order
        }
    }

    /** Taruh bagian pesanan yang belum tersaji di daftar aktif, urut dari yang terlama. */
    private fun placeActive(order: KitchenOrder) {
        val insertAt = activeOrders.indexOfFirst { (it.startedAt ?: "") > (order.startedAt ?: "") }
        if (insertAt >= 0) activeOrders.add(insertAt, order) else activeOrders.add(order)
    }

    private fun removeOrder(orderId: Long) {
        activeOrders.removeAll { it.id == orderId }
        completedOrders.removeAll { it.id == orderId }
    }

    private fun findOrderWithItem(orderId: Long, itemId: Long): KitchenOrder? =
        activeOrders.firstOrNull { it.id == orderId && it.items.any { i -> i.id == itemId } }
            ?: completedOrders.firstOrNull { it.id == orderId && it.items.any { i -> i.id == itemId } }

    private fun KitchenOrder.withItemServed(itemId: Long, served: Boolean): KitchenOrder {
        val updatedItems = items.map { if (it.id == itemId) it.copy(isServed = served) else it }
        return copy(
            items = updatedItems,
            servedCount = updatedItems.filter { it.isServed }.sumOf { it.quantity }
        )
    }

    private fun errorMessageOf(response: Response<*>): String? = try {
        response.errorBody()?.string()?.let { raw ->
            JsonParser.parseString(raw).asJsonObject.get("message")?.asString
        }
    } catch (_: Exception) {
        null
    }

    private fun itemKey(orderId: Long, itemId: Long) = "$orderId:$itemId"

    companion object {
        private const val TAG = "PesananRealtime"
        private const val STATUS_COMPLETED = "COMPLETED"
        private const val HTTP_SERVICE_UNAVAILABLE = 503
        /** Interval polling saat halaman Pesanan Real-Time terbuka. */
        const val SCREEN_POLL_INTERVAL_MS = 5_000L
    }
}
