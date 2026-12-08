package id.my.matahati.pos.model

import com.google.gson.annotations.SerializedName
import id.my.matahati.pos.data.remote.RetrofitClient
import java.text.NumberFormat
import java.util.Locale

data class ProductResponse(
    @SerializedName("success")
    val success: Boolean,
    @SerializedName("data")
    val data: List<ProductDto>
)

data class ComboItemDto(
    @SerializedName("nid_product") val nidProduct: Int? = null,
    @SerializedName("cname") val cname: String? = null,
    @SerializedName("nqty") val nqty: Double? = null,
    @SerializedName("product") val product: ComboChildProductDto? = null
)

data class ComboChildProductDto(
    @SerializedName("nid") val nid: Int? = null,
    @SerializedName("cname") val cname: String? = null
)

data class ComboItem(
    val productId: String,
    val name: String,
    val qty: Int
)

data class ProductDto(
    @SerializedName("nid")
    val nid: Int,
    @SerializedName("nid_category")
    val nidCategory: Int?,
    @SerializedName("cname")
    val cname: String,
    @SerializedName("nprice")
    val nprice: Double,
    @SerializedName("nprice_online")
    val npriceOnline: Double? = null,
    @SerializedName("nqty")
    val nqty: Int? = null,
    @SerializedName("cphotos")
    val cphotos: String?,
    @SerializedName("cstatus")
    val cstatus: String?,
    @SerializedName("ftrack_stock")
    val ftrackStock: Boolean? = true,
    @SerializedName("delivery_prices")
    val deliveryPrices: Map<String, Double>? = null,
    @SerializedName("fcombo")
    val fcombo: Boolean? = false,
    @SerializedName("combo_items")
    val comboItems: List<ComboItemDto>? = null
) {
    fun toProduct(categories: List<Category> = emptyList()): Product {
        val matchedCategory = categories.find { it.id == nidCategory?.toString() }
        val effectiveTrackStock = ftrackStock ?: matchedCategory?.ftrackStock ?: true
        val station = Product.getStationForCategoryId(
            categoryId = nidCategory ?: matchedCategory?.id,
            categoryName = matchedCategory?.name,
            productName = cname
        )

        return Product(
            id = nid.toString(),
            name = cname,
            price = nprice,
            onlinePrice = npriceOnline ?: 0.0,
            deliveryPrices = deliveryPrices ?: emptyMap(),
            categoryId = nidCategory?.toString() ?: "1",
            stock = nqty ?: 0,
            iconEmoji = "📦",
            imageUrl = cphotos,
            isAvailable = cstatus?.lowercase() != "inactive",
            ftrackStock = effectiveTrackStock,
            category = matchedCategory,
            stationName = station,
            isCombo = fcombo ?: false,
            comboItems = comboItems?.mapNotNull { itemDto ->
                val name = itemDto.cname ?: itemDto.product?.cname
                val prodId = (itemDto.nidProduct ?: itemDto.product?.nid)?.toString()
                if (!name.isNullOrBlank() && !prodId.isNullOrBlank()) {
                    ComboItem(
                        productId = prodId,
                        name = name,
                        qty = (itemDto.nqty ?: 1.0).toInt().coerceAtLeast(1)
                    )
                } else {
                    null
                }
            } ?: emptyList()
        )
    }
}

data class Product(
    val id: String,
    val name: String,
    val price: Double,
    val onlinePrice: Double = 0.0,
    val deliveryPrices: Map<String, Double> = emptyMap(),
    val categoryId: String,
    val stock: Int,
    val iconEmoji: String = "📦",
    val imageUrl: String? = null,
    val isAvailable: Boolean = true,
    val ftrackStock: Boolean = true,
    val category: Category? = null,
    val stationName: String = "DAPUR", // Default station
    val isCombo: Boolean = false,
    val comboItems: List<ComboItem> = emptyList()
) {
    companion object {
        fun isDrinkCategory(
            categoryId: Any?,
            categoryName: String? = null,
            productName: String? = null
        ): Boolean {
            // 1. Smart Check Product Name
            if (!productName.isNullOrBlank()) {
                val pName = productName.trim().uppercase()
                val drinkKeywords = listOf(
                    "CHOCOLATE", "CHOCO", "COKLAT", "MINUM", "DRINK", "TEA", "TEH",
                    "COFFEE", "KOPI", "LATTE", "CAPPUCCINO", "EXPRESSO", "ESPRESSO",
                    "MOCHA", "MATCHA", "MACCHIATO", "ES ", "ICE ", "ICED ", "MILK",
                    "SUSU", "BOBA", "JUICE", "JUS", "SQUASH", "SODA", "SYRUP", "SIROP",
                    "BEVERAGE", "WATER", "MOCKTAIL", "MOJITO", "SMOOTHIE", "MILKSHAKE",
                    "THAI TEA", "GREEN TEA", "THIRST", "FRAPPUCCINO"
                )
                if (drinkKeywords.any { pName.contains(it) }) return true
            }

            // 2. Smart Check Category Name from backend
            if (!categoryName.isNullOrBlank()) {
                val cName = categoryName.trim().uppercase()
                if (cName.contains("MINUM") || cName.contains("DRINK") || cName.contains("BAR") || cName.contains("BEVERAGE") || cName.contains("KOPI") || cName.contains("TEA")) {
                    return true
                }
            }

            // 3. Fallback Check Category ID
            if (categoryId != null) {
                val idStr = categoryId.toString().trim().lowercase()
                val idInt = idStr.toIntOrNull()
                if (idInt != null && (idInt == 2 || idInt == 10 || idInt == 11 || idInt == 12 || idInt == 13)) return true
                if (idStr == "drink" || idStr == "bar" || idStr.contains("drink") || idStr.contains("bar") || idStr.contains("minum")) return true
            }

            return false
        }

        fun getStationForCategoryId(
            categoryId: Any?,
            categoryName: String? = null,
            productName: String? = null
        ): String {
            return if (isDrinkCategory(categoryId, categoryName, productName)) "BAR" else "DAPUR"
        }
    }
    val isTrackStock: Boolean
        get() = ftrackStock && (category?.ftrackStock ?: true)

    val nqty: Int
        get() = stock
    val formattedPrice: String
        get() {
            val formatter = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("id-ID"))
            formatter.maximumFractionDigits = 0
            return formatter.format(price)
        }

    val formattedOnlinePrice: String
        get() {
            val formatter = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("id-ID"))
            formatter.maximumFractionDigits = 0
            return formatter.format(onlinePrice)
        }

    fun isFoodDeliveryOrderType(orderType: String): Boolean {
        val typeUpper = orderType.trim().uppercase()
        return typeUpper == "GOFOOD" || typeUpper == "GRABFOOD" || typeUpper == "SHOPEEFOOD" || typeUpper == "TRAVELOKAEATS"
    }

    fun isAvailableForOrderType(orderType: String): Boolean {
        return if (isFoodDeliveryOrderType(orderType)) {
            deliveryPrices.containsKey(orderType.trim().uppercase())
        } else {
            true
        }
    }

    fun getPriceForOrderType(orderType: String): Double {
        val typeUpper = orderType.trim().uppercase()
        return if (isFoodDeliveryOrderType(typeUpper)) {
            deliveryPrices[typeUpper] ?: if (onlinePrice > 0.0) onlinePrice else price
        } else if (typeUpper == "ONLINE" && onlinePrice > 0.0) {
            onlinePrice
        } else {
            price
        }
    }

    fun getEffectivePrice(isOnline: Boolean): Double {
        return if (isOnline && onlinePrice > 0.0) onlinePrice else price
    }

    val fullImageUrl: String?
        get() {
            val url = imageUrl?.trim() ?: return null
            if (url.isBlank()) return null
            return when {
                url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true) -> url
                else -> {
                    val baseUrl = RetrofitClient.BASE_URL.removeSuffix("/")
                    val path = url.removePrefix("/")
                    "$baseUrl/$path"
                }
            }
        }
}
