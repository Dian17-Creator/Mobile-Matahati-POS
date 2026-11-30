package id.my.matahati.pos.model

import com.google.gson.annotations.SerializedName

data class PassKeySettingsResponse(
    @SerializedName("success") val success: Boolean = false,
    @SerializedName("message") val message: String? = null,
    @SerializedName("data") val data: PassKeySettingItem? = null
)

data class PassKeySettingItem(
    @SerializedName("nid_outlet") val nidOutlet: Int? = null,
    @SerializedName("bpasskey_unpaid_active") val unpaidActiveRaw: Any? = null,
    @SerializedName("passkey_unpaid_active") val unpaidActiveAlias: Any? = null,
    @SerializedName("is_unpaid_active") val unpaidActiveAlias2: Any? = null,
    @SerializedName("cpasskey_unpaid") val passkeyUnpaid: String? = null,
    @SerializedName("bpasskey_paid_active") val paidActiveRaw: Any? = null,
    @SerializedName("passkey_paid_active") val paidActiveAlias: Any? = null,
    @SerializedName("is_paid_active") val paidActiveAlias2: Any? = null,
    @SerializedName("cpasskey_paid") val passkeyPaid: String? = null
) {
    val isUnpaidActive: Boolean
        get() = isTruthy(unpaidActiveRaw) || isTruthy(unpaidActiveAlias) || isTruthy(unpaidActiveAlias2)

    val isPaidActive: Boolean
        get() = isTruthy(paidActiveRaw) || isTruthy(paidActiveAlias) || isTruthy(paidActiveAlias2)

    private fun isTruthy(value: Any?): Boolean {
        return when (value) {
            is Boolean -> value
            is Number -> value.toInt() != 0
            is String -> value.equals("1", ignoreCase = true) || value.equals("true", ignoreCase = true) || value.equals("active", ignoreCase = true)
            else -> false
        }
    }
}
