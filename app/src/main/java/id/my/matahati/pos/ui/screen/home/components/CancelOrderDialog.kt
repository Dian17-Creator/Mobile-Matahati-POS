package id.my.matahati.pos.ui.screen.home.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun CancelOrderDialog(
    isLoading: Boolean = false,
    errorMessage: String? = null,
    onDismiss: () -> Unit,
    onConfirm: (cancelNote: String) -> Unit
) {
    var cancelNote by remember { mutableStateOf("") }
    var noteErrorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        title = {
            Text(text = "Batal Pesanan", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Apakah Anda yakin ingin membatalkan pesanan ini?",
                    fontSize = 14.sp,
                    color = Color.Gray
                )
                Spacer(modifier = Modifier.height(16.dp))
                
                OutlinedTextField(
                    value = cancelNote,
                    onValueChange = { 
                        cancelNote = it
                        if (it.isNotBlank()) noteErrorMsg = null
                    },
                    label = { Text("Alasan Pembatalan") },
                    placeholder = { Text("Contoh: Customer tidak jadi beli") },
                    enabled = !isLoading,
                    modifier = Modifier.fillMaxWidth(),
                    isError = noteErrorMsg != null,
                    minLines = 3
                )
                if (noteErrorMsg != null) {
                    Text(
                        text = noteErrorMsg!!,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                if (!errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 13.sp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (cancelNote.isBlank()) {
                        noteErrorMsg = "Alasan pembatalan wajib diisi"
                    } else {
                        onConfirm(cancelNote.trim())
                    }
                },
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Konfirmasi Batal", color = Color.White)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isLoading
            ) {
                Text("Tutup")
            }
        },
        shape = RoundedCornerShape(12.dp)
    )
}
