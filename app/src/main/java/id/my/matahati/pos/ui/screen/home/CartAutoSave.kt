package id.my.matahati.pos.ui.screen.home

import android.content.Context
import com.google.gson.Gson
import id.my.matahati.pos.model.CartItem
import id.my.matahati.pos.model.Customer
import id.my.matahati.pos.model.Voucher

/** Isi halaman keranjang yang disimpan di perangkat agar tidak hilang bila aplikasi force close. */
data class CartSnapshot(
    val outletId: String?,
    val items: List<CartItem>,
    val orderType: String,
    val tableName: String,
    val visitorCount: Int,
    val orderNote: String,
    val orderRemark: String,
    val customer: Customer?,
    val voucher: Voucher?,
    val manualDiscount: String,
    val isTaxExempt: Boolean,
    val shippingCost: Double,
    val shippingCourier: String,
    /** Nomor draft bila keranjang berasal dari gantungan, agar digantung lagi tidak menjadi ganda. */
    val draftId: String?,
    val draftDpAmount: Double?,
    val draftPaymentId: String?,
    val draftPaymentDualId: String?
)

object CartAutoSave {
    private const val PREFS = "cart_autosave"
    private const val KEY = "snapshot"
    private val gson = Gson()

    fun encode(snapshot: CartSnapshot): String = gson.toJson(snapshot)

    /** Null bila data rusak atau kosong. */
    fun decode(json: String?): CartSnapshot? =
        try {
            gson.fromJson(json, CartSnapshot::class.java)?.takeIf { !it.items.isNullOrEmpty() }
        } catch (e: Exception) {
            null
        }

    fun save(context: Context, snapshot: CartSnapshot) {
        prefs(context).edit().putString(KEY, encode(snapshot)).apply()
    }

    fun load(context: Context): CartSnapshot? = decode(prefs(context).getString(KEY, null))

    fun clear(context: Context) {
        prefs(context).edit().remove(KEY).apply()
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
