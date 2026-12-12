package id.my.matahati.pos.ui.screen.home.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import id.my.matahati.pos.model.CustomerDto
import id.my.matahati.pos.ui.theme.AppPrimaryColor
import java.text.NumberFormat
import java.util.Locale

/** Isi form "Info Pengiriman". */
data class ShippingForm(
    val name: String,
    val phone: String,
    val address: String,
    val postalCode: String,
    val country: String,
    val province: String,
    val city: String,
    val district: String,
    val courier: String,
    val shippingCost: Double
)

/**
 * Layar "Info Pengiriman": data pelanggan (bisa diedit) + kurir.
 * Form tidak menutup sendiri saat gagal; pesan error ditampilkan lewat [errorMessage].
 */
@Composable
fun ShippingInfoPanel(
    customer: CustomerDto?,
    initialCourier: String,
    initialAmount: Double,
    isLoading: Boolean,
    errorMessage: String?,
    onRetryLoad: () -> Unit,
    onClose: () -> Unit,
    onSetShipping: (form: ShippingForm, customerChanged: Boolean) -> Unit
) {
    Dialog(
        onDismissRequest = { if (!isLoading) onClose() },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.95f)
                .padding(12.dp)
                .clip(RoundedCornerShape(12.dp)),
            color = Color.White
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header biru
                Surface(color = AppPrimaryColor, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Info Pengiriman",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        IconButton(onClick = onClose, enabled = !isLoading) {
                            Icon(Icons.Default.Close, contentDescription = "Tutup", tint = Color.White)
                        }
                    }
                }

                if (customer == null) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(color = AppPrimaryColor)
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = errorMessage ?: "Data pelanggan tidak tersedia.",
                                    color = Color(0xFFD32F2F),
                                    fontSize = 14.sp
                                )
                                Spacer(Modifier.height(12.dp))
                                OutlinedButton(onClick = onRetryLoad) { Text("Coba Lagi") }
                            }
                        }
                    }
                } else {
                    ShippingFormContent(
                        customer = customer,
                        initialCourier = initialCourier,
                        initialAmount = initialAmount,
                        isLoading = isLoading,
                        errorMessage = errorMessage,
                        onSetShipping = onSetShipping,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ShippingFormContent(
    customer: CustomerDto,
    initialCourier: String,
    initialAmount: Double,
    isLoading: Boolean,
    errorMessage: String?,
    onSetShipping: (ShippingForm, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var name by remember(customer) { mutableStateOf(customer.cname) }
    var phone by remember(customer) { mutableStateOf(customer.cphone ?: "") }
    var address by remember(customer) { mutableStateOf(customer.caddress ?: "") }
    var postalCode by remember(customer) { mutableStateOf(customer.postalCode ?: "") }
    var country by remember(customer) { mutableStateOf(customer.country ?: "") }
    var province by remember(customer) { mutableStateOf(customer.province ?: "") }
    var city by remember(customer) { mutableStateOf(customer.city ?: "") }
    var district by remember(customer) { mutableStateOf(customer.district ?: "") }
    var courier by remember(customer) { mutableStateOf(initialCourier) }
    var amountInput by remember(customer) {
        mutableStateOf(if (initialAmount > 0) initialAmount.toLong().toString() else "")
    }
    val amount = amountInput.toLongOrNull()
    val amountFormatter = remember {
        NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID")).apply { maximumFractionDigits = 0 }
    }

    val customerChanged = name.trim() != customer.cname.trim() ||
        phone.trim() != (customer.cphone ?: "").trim() ||
        address.trim() != (customer.caddress ?: "").trim() ||
        postalCode.trim() != (customer.postalCode ?: "").trim() ||
        country.trim() != (customer.country ?: "").trim() ||
        province.trim() != (customer.province ?: "").trim() ||
        city.trim() != (customer.city ?: "").trim() ||
        district.trim() != (customer.district ?: "").trim()

    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // ===== Bagian atas: ongkos kirim =====
            SectionLabel("Ongkos Kirim")
            ShippingField("Kurir (opsional)", courier, { courier = it.take(50) }, isLoading)
            OutlinedTextField(
                value = amountInput,
                onValueChange = { new -> amountInput = new.filter { it.isDigit() }.take(12) },
                label = { Text("Nominal Ongkos Kirim (isi 0 untuk menghapus)") },
                prefix = { Text("Rp ") },
                supportingText = {
                    if (amount != null && amount > 0) Text("Rp ${amountFormatter.format(amount)}")
                },
                enabled = !isLoading,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )

            // ===== Bagian bawah: data pelanggan =====
            Spacer(Modifier.height(4.dp))
            SectionLabel("Data Penerima")
            ShippingField("Dikirimkan Kepada", name, { name = it }, isLoading)
            ShippingField("Telepon Penerima", phone, { phone = it.take(20) }, isLoading, KeyboardType.Phone)
            ShippingField("Alamat", address, { address = it.take(500) }, isLoading, singleLine = false, minLines = 3)
            ShippingField("Kode Pos", postalCode, { postalCode = it.take(10) }, isLoading, KeyboardType.Number)
            ShippingField("Negara", country, { country = it.take(100) }, isLoading)
            ShippingField("Negara Bagian/Provinsi", province, { province = it.take(100) }, isLoading)
            ShippingField("Kota", city, { city = it.take(100) }, isLoading)
            ShippingField("Kecamatan", district, { district = it.take(100) }, isLoading)
        }

        if (errorMessage != null) {
            Text(
                text = errorMessage,
                color = Color(0xFFD32F2F),
                fontSize = 13.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }

        Button(
            onClick = {
                amount?.let {
                    onSetShipping(
                        ShippingForm(name, phone, address, postalCode, country, province, city, district, courier, it.toDouble()),
                        customerChanged
                    )
                }
            },
            enabled = name.isNotBlank() && amount != null && !isLoading,
            colors = ButtonDefaults.buttonColors(containerColor = AppPrimaryColor),
            shape = RoundedCornerShape(0.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(22.dp)
                )
            } else {
                Text("Set Ongkos Kirim", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

@Composable
private fun ShippingField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    isLoading: Boolean,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    minLines: Int = 1
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        enabled = !isLoading,
        singleLine = singleLine,
        minLines = minLines,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = Modifier.fillMaxWidth()
    )
}


@Composable
private fun SectionLabel(text: String) {
    // Pemisah section: ─── Judul ───
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f), color = AppPrimaryColor.copy(alpha = 0.4f))
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = AppPrimaryColor,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        HorizontalDivider(modifier = Modifier.weight(1f), color = AppPrimaryColor.copy(alpha = 0.4f))
    }
}
