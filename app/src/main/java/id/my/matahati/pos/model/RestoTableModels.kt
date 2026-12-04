package id.my.matahati.pos.model

import com.google.gson.annotations.SerializedName

data class RestoTableResponse(
    @SerializedName("success") val success: Boolean = false,
    @SerializedName("message") val message: String? = null,
    @SerializedName("data") val data: List<RestoTableItem>? = null
)

data class RestoTableItem(
    @SerializedName("nid") val id: Int = 0,
    @SerializedName("nid_outlet") val outletId: Int = 0,
    @SerializedName("carea") val area: String = "",
    @SerializedName("ctable_name") val tableName: String = "",
    @SerializedName("factive") val isActive: Boolean = true
)
