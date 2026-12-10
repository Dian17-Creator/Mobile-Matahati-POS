package id.my.matahati.pos.ui.screen.home.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.my.matahati.pos.model.LoyaltyRewardDto
import java.text.NumberFormat
import java.util.Locale

/**
 * Dialog "Points Ditebus": menampilkan saldo dan daftar reward dari backend.
 * Reward hanya bisa ditambahkan bila sisa saldo (saldo dikurangi tebusan di keranjang) mencukupi.
 */
@Composable
fun TebusPointDialog(
    hasCustomer: Boolean,
    hasPhone: Boolean,
    isLoading: Boolean,
    errorMessage: String?,
    isRedemptionEnabled: Boolean,
    balance: Double?,
    rewards: List<LoyaltyRewardDto>,
    redeemedRewards: List<LoyaltyRewardDto>,
    onAddReward: (LoyaltyRewardDto) -> Unit,
    onClearRedeemed: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    val redeemedPoints = redeemedRewards.sumOf { it.pointRequired }
    val remaining = ((balance ?: 0.0) - redeemedPoints).coerceAtLeast(0.0)
    val balanceText = if (balance != null) " (Saldo ${formatPoints(balance)} pts)" else ""

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Points Ditebus$balanceText",
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                when {
                    !hasCustomer -> InfoText("Pilih pelanggan terlebih dahulu untuk menebus poin.")
                    !hasPhone -> InfoText("Pelanggan belum memiliki nomor HP. Lengkapi nomor HP pelanggan untuk menebus poin.")
                    !isRedemptionEnabled -> InfoText("Fitur tebus poin belum aktif di server.")
                    isLoading -> {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    errorMessage != null -> {
                        InfoText(errorMessage)
                        TextButton(onClick = onRetry) { Text("COBA LAGI") }
                    }
                    rewards.isEmpty() -> InfoText("Belum ada reward yang tersedia untuk outlet ini.")
                    else -> {
                        if (redeemedRewards.isNotEmpty()) {
                            Text(
                                text = "Ditebus ${formatPoints(redeemedPoints)} pts, sisa saldo ${formatPoints(remaining)} pts",
                                fontSize = 12.sp,
                                color = Color(0xFF2E7D32),
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }
                        LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                            items(rewards, key = { it.nid }) { reward ->
                                val chosenCount = redeemedRewards.count { it.nid == reward.nid }
                                val canAdd = reward.redeemable && reward.pointRequired <= remaining + 0.0001
                                RewardRow(
                                    reward = reward,
                                    chosenCount = chosenCount,
                                    enabled = canAdd,
                                    onClick = { onAddReward(reward) }
                                )
                                HorizontalDivider(color = Color.LightGray.copy(alpha = 0.4f))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("SELESAI") }
        },
        dismissButton = {
            if (redeemedRewards.isNotEmpty()) {
                TextButton(onClick = onClearRedeemed) { Text("BERSIHKAN TEBUSAN") }
            } else {
                TextButton(onClick = onDismiss) { Text("BATAL") }
            }
        }
    )
}

@Composable
private fun RewardRow(
    reward: LoyaltyRewardDto,
    chosenCount: Int,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val textColor = if (enabled) Color.DarkGray else Color.LightGray
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onClick() }
            .padding(vertical = 10.dp)
    ) {
        Text(text = reward.name, fontSize = 14.sp, color = textColor)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "${formatPoints(reward.pointRequired)} pts",
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = if (enabled) Color.Black else Color.LightGray
            )
            if (chosenCount > 0) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "x$chosenCount ditebus",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF2E7D32)
                )
            }
            if (!enabled) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (reward.reason == "PRODUCT_UNAVAILABLE") "Produk tidak tersedia" else "Poin tidak cukup",
                    fontSize = 11.sp,
                    color = Color(0xFFD32F2F)
                )
            }
        }
    }
}

@Composable
private fun InfoText(text: String) {
    Text(text = text, fontSize = 14.sp, color = Color.DarkGray, modifier = Modifier.padding(vertical = 8.dp))
}

private fun formatPoints(value: Double): String {
    val formatter = NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID"))
    formatter.maximumFractionDigits = 2
    return formatter.format(value)
}

