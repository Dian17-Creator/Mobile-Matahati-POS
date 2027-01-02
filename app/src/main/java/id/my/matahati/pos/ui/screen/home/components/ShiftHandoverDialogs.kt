package id.my.matahati.pos.ui.screen.home.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.Dialog
import id.my.matahati.pos.ui.screen.shift.ShiftViewModel
import id.my.matahati.pos.ui.theme.AppPrimaryColor

@Composable
fun ShiftHandoverDialogs(shiftViewModel: ShiftViewModel) {
    // Tidak bisa ditutup dari luar: kasir harus memilih Ya atau Tidak.
    if (shiftViewModel.isHandoverPromptVisible) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Buka Shift", fontWeight = FontWeight.Bold) },
            text = { Text("Apakah kamu ingin mengakhiri shift dan membuka shift baru selanjutnya?") },
            confirmButton = {
                Button(
                    onClick = { shiftViewModel.confirmHandover() },
                    colors = ButtonDefaults.buttonColors(containerColor = AppPrimaryColor)
                ) { Text("Ya", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { shiftViewModel.skipHandover() }) { Text("Tidak") }
            }
        )
    }

    if (shiftViewModel.isOpenShiftPromptVisible) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Buka Shift Baru", fontWeight = FontWeight.Bold) },
            text = { Text("Buka shift baru untuk operator ini?") },
            confirmButton = {
                Button(
                    onClick = { shiftViewModel.acceptOpenShift() },
                    colors = ButtonDefaults.buttonColors(containerColor = AppPrimaryColor)
                ) { Text("Ya", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { shiftViewModel.declineOpenShift() }) { Text("Tidak") }
            }
        )
    }

    // Menahan layar selama shift dicek atau diproses.
    if (shiftViewModel.isHandoverBusy) {
        Dialog(onDismissRequest = {}) {
            CircularProgressIndicator(color = AppPrimaryColor)
        }
    }

    shiftViewModel.handoverMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { shiftViewModel.handoverMessage = null },
            title = { Text("Informasi Shift", fontWeight = FontWeight.Bold) },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { shiftViewModel.handoverMessage = null }) { Text("OK") }
            }
        )
    }
}
