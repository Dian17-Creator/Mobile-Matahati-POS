package id.my.matahati.pos.ui.screen.home.components

import id.my.matahati.pos.ui.theme.AppPrimaryColor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import id.my.matahati.pos.model.LocalPrinter
import id.my.matahati.pos.model.PrinterRole

@Composable
fun KitchenPrintSelectionDialog(
    changesCount: Int,
    availableStations: List<String>,
    selectedStations: List<String>,
    savedPrinters: List<LocalPrinter>,
    onToggleStation: (String) -> Unit,
    onConfirmPrint: (String) -> Unit, // "PERUBAHAN" or "ULANG"
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color.White,
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(16.dp)
        ) {
            val scrollState = rememberScrollState()
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .verticalScroll(scrollState)
            ) {
                Text(
                    text = "Cetak ke Dapur/Bar",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.DarkGray
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                Text(
                    text = "$changesCount Tambahan ditemukan. Apakah Anda ingin mencetak perubahan pesanan saja?",
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    color = Color.Gray
                )
                
                Spacer(modifier = Modifier.height(24.dp))
                
                availableStations.forEach { station ->
                    val role = if (station.uppercase() == "BAR") PrinterRole.BAR else PrinterRole.KITCHEN
                    val assignedPrinter = savedPrinters.find { it.role == role }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleStation(station) }
                            .padding(vertical = 8.dp)
                    ) {
                        Checkbox(
                            checked = selectedStations.contains(station),
                            onCheckedChange = { onToggleStation(station) },
                            colors = CheckboxDefaults.colors(checkedColor = AppPrimaryColor)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Printer $station",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.DarkGray
                            )
                            if (assignedPrinter != null) {
                                Text(
                                    text = "${assignedPrinter.name} (${assignedPrinter.type.name}: ${assignedPrinter.address}${if (assignedPrinter.port != null) ":${assignedPrinter.port}" else ""})",
                                    fontSize = 13.sp,
                                    color = Color(0xFF2E7D32)
                                )
                            } else {
                                Text(
                                    text = "Belum dikonfigurasi di Pengaturan",
                                    fontSize = 13.sp,
                                    color = Color(0xFFD32F2F)
                                )
                            }
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(32.dp))
                
                // Action Buttons
                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "CETAK PERUBAHAN SAJA",
                        color = Color(0xFF4CAF50),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        modifier = Modifier.clickable { onConfirmPrint("PERUBAHAN") }
                    )
                    
                    Text(
                        text = "CETAK ULANG PESANAN",
                        color = AppPrimaryColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        modifier = Modifier.clickable { onConfirmPrint("ULANG") }
                    )
                    
                    Text(
                        text = "TANPA CETAK",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        modifier = Modifier.clickable { onDismiss() }
                    )
                }
            }
        }
    }
}