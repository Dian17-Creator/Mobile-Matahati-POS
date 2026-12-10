package id.my.matahati.pos.model

import com.google.gson.annotations.SerializedName

data class LoyaltyRewardsResponse(
    @SerializedName("success") val success: Boolean = false,
    @SerializedName("message") val message: String? = null,
    @SerializedName("data") val data: LoyaltyRewardsData? = null
)

data class LoyaltyRewardsData(
    @SerializedName("customer") val customer: LoyaltyCustomerDto? = null,
    @SerializedName("redemption_enabled") val redemptionEnabled: Boolean = true,
    @SerializedName("balance") val balance: Double = 0.0,
    @SerializedName("rewards") val rewards: List<LoyaltyRewardDto> = emptyList()
)

data class LoyaltyCustomerDto(
    @SerializedName("nid") val nid: Int? = null,
    @SerializedName("has_phone") val hasPhone: Boolean = false
)

/** Satu reward dari katalog backend. Satu unit tebusan di keranjang direpresentasikan oleh satu instance ini. */
data class LoyaltyRewardDto(
    @SerializedName("nid") val nid: Int,
    @SerializedName("cname") val name: String = "",
    @SerializedName("ctype") val type: String = TYPE_DISCOUNT,
    @SerializedName("npoint_required") val pointRequired: Double = 0.0,
    @SerializedName("cdiscount_type") val discountType: String? = null,
    @SerializedName("ndiscount_value") val discountValue: Double? = null,
    @SerializedName("nid_product") val productId: Int? = null,
    @SerializedName("nproduct_qty") val productQty: Double? = null,
    @SerializedName("product_name") val productName: String? = null,
    @SerializedName("redeemable") val redeemable: Boolean = true,
    @SerializedName("reason") val reason: String? = null
) {
    val isProductReward: Boolean
        get() = type.equals(TYPE_PRODUCT, ignoreCase = true)

    /** Jumlah unit produk gratis (dibulatkan ke atas, sama dengan perhitungan backend). */
    val freeQuantity: Int
        get() = kotlin.math.ceil(productQty ?: 1.0).toInt().coerceAtLeast(1)

    companion object {
        const val TYPE_DISCOUNT = "DISCOUNT"
        const val TYPE_PRODUCT = "PRODUCT"
        const val DISCOUNT_PERCENT = "PERCENT"
    }
}

data class LoyaltyRedemptionRequest(
    @SerializedName("nid_reward") val nidReward: Int,
    @SerializedName("qty") val qty: Int = 1,
    @SerializedName("cnote") val note: String? = null
)

/** Ringkasan tebusan yang dikembalikan server pada transaksi. */
data class LoyaltyRedemptionDto(
    @SerializedName("nid") val nid: Int? = null,
    @SerializedName("nid_reward") val nidReward: Int? = null,
    @SerializedName("cname_reward") val rewardName: String = "",
    @SerializedName("ctype") val type: String = "",
    @SerializedName("npoint_used") val pointUsed: Double = 0.0,
    @SerializedName("ndiscount_amount") val discountAmount: Double = 0.0,
    @SerializedName("nid_product") val productId: Int? = null,
    @SerializedName("nproduct_qty") val productQty: Double? = null
)

object LoyaltyCalculator {
    /**
     * Total diskon reward. Sama dengan backend: persen dihitung dari subtotal setelah voucher dan diskon manual,
     * setiap unit dibatasi sisa dasar diskon sehingga total tidak minus.
     */
    fun discountFor(rewards: List<LoyaltyRewardDto>, discountBase: Double): Double {
        val base = discountBase.coerceAtLeast(0.0)
        var remaining = base
        var total = 0.0
        rewards.filter { !it.isProductReward }.forEach { reward ->
            val value = reward.discountValue ?: 0.0
            val raw = if (reward.discountType.equals(LoyaltyRewardDto.DISCOUNT_PERCENT, ignoreCase = true)) {
                base * (value / 100.0)
            } else {
                value
            }
            val applied = minOf(raw, remaining).coerceAtLeast(0.0)
            remaining -= applied
            total += applied
        }
        return total
    }

    fun pointsFor(rewards: List<LoyaltyRewardDto>): Double = rewards.sumOf { it.pointRequired }

    fun toRequests(rewards: List<RedeemedReward>): List<LoyaltyRedemptionRequest> =
        rewards.map { LoyaltyRedemptionRequest(nidReward = it.reward.nid, qty = it.units, note = it.note.trim().ifBlank { null }) }
}

/** Tebusan satu reward di keranjang: jumlah unit dan catatannya (berlaku untuk semua unit di baris ini). */
data class RedeemedReward(
    val reward: LoyaltyRewardDto,
    val units: Int = 1,
    val note: String = ""
)

/** Setiap unit tebusan sebagai satu elemen reward, untuk menghitung diskon dan total poin. */
fun List<RedeemedReward>.expanded(): List<LoyaltyRewardDto> = flatMap { entry -> List(entry.units.coerceAtLeast(0)) { entry.reward } }
