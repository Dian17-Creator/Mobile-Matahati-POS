package id.my.matahati.pos.model

import com.google.gson.annotations.SerializedName

data class DailyRecapResponse(
    @SerializedName("success")
    val success: Boolean = false,

    @SerializedName("message")
    val message: String? = null,

    @SerializedName("data")
    val data: DailyRecapData? = null
)

data class DailyRecapData(
    @SerializedName("outlet")
    val outlet: DailyRecapOutlet? = null,

    @SerializedName("date")
    val date: String = "",

    @SerializedName("date_label")
    val dateLabel: String = "",

    @SerializedName("time_label")
    val timeLabel: String = "",

    @SerializedName("total_items_sold")
    val totalItemsSold: Int = 0,

    @SerializedName("categories")
    val categories: List<DailyRecapCategory> = emptyList(),

    @SerializedName("customer_categories")
    val customerCategories: List<DailyRecapCustomerCategory> = emptyList(),

    @SerializedName("total_transactions")
    val totalTransactions: Int = 0,

    @SerializedName("omset")
    val omset: DailyRecapOmset? = null,

    @SerializedName("grand_total")
    val grandTotal: Double = 0.0,

    @SerializedName("total_shipping")
    val totalShipping: Double = 0.0,

    @SerializedName("text")
    val text: String = ""
)

data class DailyRecapOutlet(
    @SerializedName("nid")
    val nid: Int = 0,

    @SerializedName("name")
    val name: String = ""
)

data class DailyRecapCategory(
    @SerializedName("name")
    val name: String = "",

    @SerializedName("qty")
    val qty: Int = 0,

    @SerializedName("items")
    val items: List<DailyRecapItem> = emptyList()
)

data class DailyRecapItem(
    @SerializedName("name")
    val name: String = "",

    @SerializedName("qty")
    val qty: Int = 0
)

data class DailyRecapCustomerCategory(
    @SerializedName("name")
    val name: String = "",

    @SerializedName("customers")
    val customers: Int = 0
)

data class DailyRecapOmset(
    @SerializedName("qr")
    val qr: Double = 0.0,

    @SerializedName("edc")
    val edc: Double = 0.0,

    @SerializedName("cash")
    val cash: Double = 0.0,

    @SerializedName("other")
    val other: Double = 0.0
)
