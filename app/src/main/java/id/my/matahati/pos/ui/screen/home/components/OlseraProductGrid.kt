package id.my.matahati.pos.ui.screen.home.components

import id.my.matahati.pos.ui.theme.AppPrimaryColor
import id.my.matahati.pos.ui.theme.AppPrimaryMuted

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import id.my.matahati.pos.model.Product
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OlseraProductGrid(
    products: List<Product>,
    onAddToCart: (Product) -> Unit,
    modifier: Modifier = Modifier,
    columnsCount: Int = 4,
    compact: Boolean = false,
    orderType: String = "",
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    imageReloadKey: Int = 0
) {
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize()
    ) {
    if (products.isEmpty()) {
        // Bisa di-scroll agar tarik-untuk-refresh tetap jalan saat daftar kosong.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Produk tidak ditemukan 🔍",
                style = MaterialTheme.typography.bodyLarge,
                color = Color.Gray
            )
        }
    } else {
        LazyVerticalGrid(
            columns = GridCells.Fixed(columnsCount),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(if (compact) 6.dp else 8.dp),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
        ) {
            items(
                items = products,
                key = { it.id }
            ) { product ->
                OlseraProductCard(
                    product = product,
                    orderType = orderType,
                    compact = compact,
                    imageReloadKey = imageReloadKey,
                    onClick = { onAddToCart(product) }
                )
            }
        }
    }
    }
}

fun getProductAbbreviation(name: String): String {
    val cleanName = name.trim()
    if (cleanName.isBlank()) return ""

    val words = cleanName.split(Regex("[\\s\\-_]+")).filter { it.isNotBlank() }

    return when {
        words.size >= 2 -> {
            val char1 = words[0].firstOrNull { it.isLetterOrDigit() } ?: ""
            val char2 = words[1].firstOrNull { it.isLetterOrDigit() } ?: ""
            "$char1$char2".uppercase()
        }
        words.size == 1 -> {
            val single = words[0].filter { it.isLetterOrDigit() }
            if (single.length >= 2) {
                single.substring(0, 2).uppercase()
            } else {
                single.uppercase()
            }
        }
        else -> ""
    }
}

@Composable
fun OlseraProductCard(
    product: Product,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    orderType: String = "",
    compact: Boolean = false,
    imageReloadKey: Int = 0
) {
    val isOnline = orderType.equals("ONLINE", ignoreCase = true)
    val displayPrice = product.getPriceForOrderType(orderType)
    val isTrackStock = product.isTrackStock
    val isOutOfStock = isTrackStock && product.stock <= 0

    Card(
        shape = RoundedCornerShape(4.dp),
        colors = CardDefaults.cardColors(containerColor = AppPrimaryColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (isOutOfStock) 0.5f else 1.0f)
            .clickable(enabled = !isOutOfStock) { onClick() }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            // Product Image Container (Square)
            val fullUrl = product.fullImageUrl
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.25f)
                    .background(if (fullUrl.isNullOrBlank()) AppPrimaryMuted else Color(0xFFFDFDFD)),
                contentAlignment = Alignment.Center
            ) {
                if (!fullUrl.isNullOrBlank()) key(imageReloadKey) {
                    SubcomposeAsyncImage(
                        model = fullUrl,
                        contentDescription = product.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        error = {
                            val abbreviation = getProductAbbreviation(product.name)
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(AppPrimaryMuted),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = abbreviation.ifBlank { product.iconEmoji.ifBlank { "📦" } },
                                    fontSize = if (compact) 32.sp else 44.sp,
                                    fontWeight = FontWeight.Normal,
                                    color = Color.White,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    )
                } else {
                    val abbreviation = getProductAbbreviation(product.name)
                    Text(
                        text = abbreviation.ifBlank { product.iconEmoji.ifBlank { "📦" } },
                        fontSize = if (compact) 32.sp else 44.sp,
                        fontWeight = FontWeight.Normal,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                }

                // Overlay if out of stock
                if (isOutOfStock) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.35f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = Color(0xFFD32F2F),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "STOK HABIS",
                                color = Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // Product Text Container (Name, Stock & Price)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFFFFFFF))
                    .padding(horizontal = if (compact) 5.dp else 8.dp, vertical = if (compact) 4.dp else 6.dp)
            ) {
                Text(
                    text = product.name.uppercase(),
                    fontSize = if (compact) 10.sp else 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF37474F),
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = if (compact) 12.sp else 14.sp
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left: Stock info in bottom-left
                    Text(
                        text = if (!isTrackStock) "Tersedia" else "Stok: ${product.stock}",
                        fontSize = if (compact) 9.sp else 10.sp,
                        fontWeight = if (isOutOfStock) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = when {
                            isOutOfStock -> Color(0xFFD32F2F)
                            !isTrackStock -> Color(0xFF2E7D32)
                            else -> Color(0xFF555555)
                        }
                    )

                    // Right: Price
                    Text(
                        text = formatRawCurrency(displayPrice),
                        fontSize = if (compact) 11.sp else 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AppPrimaryColor,
                        textAlign = TextAlign.End
                    )
                }

                val secondaryText = when {
                    product.isFoodDeliveryOrderType(orderType) -> "Toko: Rp ${formatRawCurrency(product.price)}"
                    isOnline -> "Toko: Rp ${formatRawCurrency(product.price)}"
                    product.onlinePrice > 0.0 -> "Online: Rp ${formatRawCurrency(product.onlinePrice)}"
                    else -> " "
                }

                Text(
                    text = secondaryText,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Normal,
                    color = Color.Gray,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

private fun formatRawCurrency(amount: Double): String {
    val formatter = NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID"))
    formatter.maximumFractionDigits = 0
    return formatter.format(amount)
}
