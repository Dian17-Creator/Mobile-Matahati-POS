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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.isActive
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
    private var backgroundJob: Job? = null
    private var backgroundOutletId: String? = null
    private var currentOutletId: String? = null
    private var lastFetchAtMs = 0L

    /** Naik setiap ada perubahan centang, agar hasil polling yang dimulai sebelumnya tidak menimpa perubahan itu. */
    private var mutationVersion = 0

    fun isItemPending(orderId: Long, itemId: Long): Boolean = pendingItems.containsKey(itemKey(orderId, itemId))

    /**
     * Sinkronisasi latar belakang (titik merah di tombol Pesanan). Aman dipanggil berulang;
     * polling hanya diulang dari awal bila outlet berganti.
     */
    fun startBackgroundSync(outletId: String?) {
        if (outletId.isNullOrBlank()) return
        if (backgroundJob?.isActive == true && backgroundOutletId == outletId) return

        backgroundJob?.cancel()
        backgroundOutletId = outletId
        backgroundJob = scope.launch {
            while (isActive) {
                refresh(outletId)
                delay(BACKGROUND_INTERVAL_MS)
            }
        }
    }

    /** Ambil ulang daftar pesanan. Tanpa [force], permintaan dilewati bila baru saja mengambil data. */
    suspend fun refresh(outletId: String?, force: Boolean = false) {
        if (outletId.isNullOrBlank()) return
        val startedAt = System.currentTimeMillis()
        if (!force && startedAt - lastFetchAtMs < MIN_FETCH_GAP_MS) return
        if (!fetchMutex.tryLock()) return

        try {
            if (currentOutletId != outletId) {
                currentOutletId = outletId
                activeOrders.clear()
                completedOrders.clear()
            }
            lastFetchAtMs = startedAt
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
            refresh(outletId, force = true)
            isLoading = false
        }
    }

    /** Centang / batalkan centang item. Langsung berubah di layar, dikembalikan bila server menolak. */
    fun toggleItem(order: KitchenOrder, item: KitchenOrderItem) {
        val key = itemKey(order.id, item.id)
        if (pendingItems.containsKey(key)) return

        val targetServed = !item.isServed
        if (!targetServed && order.status == STATUS_COMPLETED && !order.canReopen) {
            _messages.tryEmit("Pesanan ini sudah ditutup dan tidak bisa dibuka kembali.")
            return
        }

        mutationVersion++
        pendingItems[key] = targetServed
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
                        isServed = targetServed,
                        transactionCategory = order.transactionCategory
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
        private const val BACKGROUND_INTERVAL_MS = 10_000L
        private const val MIN_FETCH_GAP_MS = 3_000L

        /** Interval polling saat halaman Pesanan Real-Time terbuka. */
        const val SCREEN_POLL_INTERVAL_MS = 5_000L
    }
}
