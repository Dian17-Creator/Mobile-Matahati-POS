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

/** Isi paket kombo sebuah produk; kosong bila produk bukan kombo atau tidak ada di katalog. */
fun List<Product>.comboItemsFor(productId: String): List<ComboItem> =
    find { it.id == productId }?.takeIf { it.isCombo }?.comboItems.orEmpty()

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
            val cNameUpper = categoryName?.trim()?.uppercase() ?: ""
            val pNameUpper = productName?.trim()?.uppercase() ?: ""

            // 1. Food Keywords & Food Category Exclusions (Force DAPUR if food/snack/topping keywords present)
            val foodKeywords = listOf(
                "ROTI", "NASI", "MIE", "AYAM", "BURGER", "PIZZA", "SNACK", "PISANG",
                "MARTABAK", "DONUT", "DONAT", "CAKE", "PANCAKE", "WAFFLE", "PASTA",
                "GEPREK", "IKAN", "BOLA", "KENTANG", "CHICKEN", "FRIES", "TOAST",
                "TOPING", "TOPPING", "CEMILAN", "MAKANAN", "FOOD", "DESSERT", "TAHU", "ROPANG"
            )

            val isFoodCategory = cNameUpper.contains("MAKANAN") || cNameUpper.contains("FOOD") ||
                    cNameUpper.contains("SNACK") || cNameUpper.contains("CEMILAN") ||
                    cNameUpper.contains("DESSERT") || cNameUpper.contains("ROTI")

            val isFoodProduct = foodKeywords.any { pNameUpper.contains(it) }

            // If explicitly food product or food category, force DAPUR
            if (isFoodCategory || isFoodProduct) {
                return false
            }

            // 2. Smart Check Category Name from backend for drink keywords
            if (cNameUpper.isNotBlank()) {
                if (cNameUpper.contains("MINUM") || cNameUpper.contains("DRINK") ||
                    cNameUpper.contains("BAR") || cNameUpper.contains("BEVERAGE") ||
                    cNameUpper.contains("KOPI") || cNameUpper.contains("TEA")) {
                    return true
                }
            }

            // 3. Smart Check Product Name for drink keywords
            if (pNameUpper.isNotBlank()) {
                val drinkKeywords = listOf(
                    "CHOCOLATE", "CHOCO", "COKLAT", "MINUM", "DRINK", "TEA", "TEH",
                    "COFFEE", "KOPI", "LATTE", "CAPPUCCINO", "EXPRESSO", "ESPRESSO",
                    "MOCHA", "MATCHA", "MACCHIATO", "ES ", "ICE ", "ICED ", "MILK",
                    "SUSU", "BOBA", "JUICE", "JUS", "SQUASH", "SODA", "SYRUP", "SIROP",
                    "BEVERAGE", "WATER", "MOCKTAIL", "MOJITO", "SMOOTHIE", "MILKSHAKE",
                    "THAI TEA", "GREEN TEA", "THIRST", "FRAPPUCCINO"
                )
                if (drinkKeywords.any { pNameUpper.contains(it) }) return true
            }

            // 4. Fallback Check Category ID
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
