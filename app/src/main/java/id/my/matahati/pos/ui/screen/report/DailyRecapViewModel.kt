package id.my.matahati.pos.ui.screen.report

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.my.matahati.pos.data.remote.RetrofitClient
import id.my.matahati.pos.data.remote.toUserMessage
import id.my.matahati.pos.model.DailyRecapData
import kotlinx.coroutines.launch

class DailyRecapViewModel : ViewModel() {

    var isLoading by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    var recap by mutableStateOf<DailyRecapData?>(null)
        private set

    fun fetchRecap(apiDate: String, nidOutlet: String?) {
        val outletIdInt = nidOutlet?.toIntOrNull()
        if (outletIdInt == null) {
            recap = null
            errorMessage = "Outlet belum dipilih."
            return
        }

        viewModelScope.launch {
            isLoading = true
            errorMessage = null
            try {
                val response = RetrofitClient.apiService.getDailyRecap(
                    outletId = outletIdInt,
                    date = apiDate
                )
                val body = response.body()
                if (response.isSuccessful && body?.success == true && body.data != null) {
                    recap = body.data
                } else {
                    recap = null
                    errorMessage = if (response.isSuccessful) {
                        body?.message ?: "Gagal memuat rekap penjualan."
                    } else {
                        extractErrorMessage(response)
                    }
                }
            } catch (e: Exception) {
                recap = null
                errorMessage = "Terjadi kesalahan jaringan: ${e.localizedMessage}"
            } finally {
                isLoading = false
            }
        }
    }

    // 422 membawa "errors", 500 membawa "message".
    private fun extractErrorMessage(response: retrofit2.Response<*>): String {
        val fallback = "Gagal memuat rekap penjualan (kode ${response.code()})."
        val raw = try {
            response.errorBody()?.string()
        } catch (_: Exception) {
            null
        }
        if (raw.isNullOrBlank()) return fallback

        return try {
            val json = org.json.JSONObject(raw)
            val messages = mutableListOf<String>()
            json.optJSONObject("errors")?.let { errors ->
                val keys = errors.keys()
                while (keys.hasNext()) {
                    val array = errors.optJSONArray(keys.next()) ?: continue
                    for (i in 0 until array.length()) messages.add(array.optString(i))
                }
            }
            when {
                messages.isNotEmpty() -> messages.joinToString("\n")
                json.optString("message").isNotBlank() -> json.optString("message")
                else -> fallback
            }
        } catch (_: Exception) {
            fallback
        }
    }
}
