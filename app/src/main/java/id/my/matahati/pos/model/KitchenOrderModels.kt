package id.my.matahati.pos.model

import com.google.gson.annotations.SerializedName
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Parse tanggal dari backend ("yyyy-MM-dd HH:mm:ss", WIB) ke epoch millis.
 * Jam server & waktu pesanan di-parse dengan zona yang sama, jadi selisihnya tetap benar
 * walaupun zona waktu device berbeda.
 */
fun parseServerDateTimeMillis(value: String?): Long? {
    if (value.isNullOrBlank()) return null
    return try {
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).parse(value)?.time
    } catch (_: Exception) {
        null
    }
}

/** Respons GET api/pos/kitchen-orders (layar Pesanan Real-Time). */
data class KitchenOrdersData(
    @SerializedName("server_time") val serverTime: String? = null,
    @SerializedName("ctransaction_category") val transactionCategory: String? = null,
    @SerializedName("active") val active: List<KitchenOrder> = emptyList(),
    @SerializedName("completed") val completed: List<KitchenOrder> = emptyList()
)

data class KitchenOrder(
    @SerializedName("nid") val id: Long = 0,
    @SerializedName("ctransaction_category") val transactionCategory: String = "ONLINE",
    @SerializedName("cnotransaction") val transactionNo: String = "",
    @SerializedName("cordertype") val orderType: String? = null,
    @SerializedName("ctable") val tableName: String? = null,
    @SerializedName("cname_customer") val customerName: String? = null,
    @SerializedName("nqueue") val queueNo: Int? = null,
    @SerializedName("cnote") val orderNote: String? = null,
    @SerializedName("cstatus") val status: String = "",
    @SerializedName("dtransaction") val transactionDate: String? = null,
    @SerializedName("dpayment_date") val paymentDate: String? = null,
    @SerializedName("dcompleted_at") val completedAt: String? = null,
    @SerializedName("nitem_count") val itemCount: Int = 0,
    @SerializedName("nserved_count") val servedCount: Int = 0,
    @SerializedName("items") val items: List<KitchenOrderItem> = emptyList()
) {
    /** Waktu acuan timer: saat dibayar, atau saat transaksi dibuat bila belum ada waktu bayar. */
    val startedAt: String? get() = paymentDate ?: transactionDate

    /** Hanya pesanan yang diselesaikan lewat dapur / tombol selesai (punya waktu selesai) yang bisa dibuka kembali. */
    val canReopen: Boolean get() = completedAt != null
}

data class KitchenOrderItem(
    @SerializedName("nid") val id: Long = 0,
    @SerializedName("nid_product") val productId: Long = 0,
    @SerializedName("nid_category") val categoryId: Long? = null,
    @SerializedName("ccategory_name") val categoryName: String? = null,
    @SerializedName("cname") val name: String = "",
    @SerializedName("nqty") val quantity: Int = 0,
    @SerializedName("cnote") val note: String? = null,
    /** Total porsi yang sudah dikirim ke dapur untuk item ini (0 bila server belum mengirim field ini). */
    @SerializedName("nqty_sent") val sentQuantity: Int = 0,
    /** Porsi yang sudah disajikan; selisihnya dengan [sentQuantity] masih harus dikerjakan dapur. */
    @SerializedName("nqty_served") val servedQuantity: Int = 0,
    @SerializedName("fserved") val isServed: Boolean = false,
    @SerializedName("dserved_at") val servedAt: String? = null,
    @SerializedName("nid_served_by") val servedBy: Long? = null
) {
    /**
     * Kunci filter kategori. Dikelompokkan per nama (bukan id) karena kategori dengan nama sama
     * bisa punya id berbeda antar outlet.
     */
    val categoryKey: String
        get() = categoryName?.trim()?.uppercase()?.takeIf { it.isNotEmpty() } ?: UNCATEGORIZED_KEY

    val categoryLabel: String
        get() = categoryName?.trim()?.takeIf { it.isNotEmpty() } ?: UNCATEGORIZED_LABEL

    companion object {
        const val UNCATEGORIZED_KEY = "__LAINNYA__"
        const val UNCATEGORIZED_LABEL = "Lainnya"
    }
}

/** Body POST api/pos/kitchen-orders/{id}/items/{detailId}/check */
data class KitchenItemCheckRequest(
    @SerializedName("fserved") val isServed: Boolean,
    @SerializedName("ctransaction_category") val transactionCategory: String,
    /** Jumlah tersaji yang dituju (sajian bertahap). Null = sajikan / batalkan seluruh porsi. */
    @SerializedName("nqty_served") val servedQuantity: Int? = null
)

/** Body POST api/pos/kitchen-orders/{id}/send (kirim ke dapur untuk pesanan yang sudah tersimpan/dibayar). */
data class KitchenSendRequest(
    @SerializedName("ctransaction_category") val transactionCategory: String
)

data class KitchenSendData(
    @SerializedName("order") val order: KitchenOrder? = null
)

data class KitchenItemCheckData(
    @SerializedName("fcompleted") val isCompleted: Boolean = false,
    @SerializedName("order") val order: KitchenOrder? = null,
    /** Bagian pesanan yang belum tersaji (tab Pesanan Sekarang); null bila tidak ada. */
    @SerializedName("active_order") val activeOrder: KitchenOrder? = null,
    /** Bagian pesanan yang sudah tersaji (tab Riwayat); null bila tidak ada. */
    @SerializedName("history_order") val historyOrder: KitchenOrder? = null
)
