package id.my.matahati.pos.data.remote

import java.io.IOException

/** Pesan error yang bisa dimengerti kasir; detail teknisnya cukup di log. */
fun Throwable.toUserMessage(): String =
    if (this is IOException) {
        "Koneksi terputus. Periksa WiFi lalu coba lagi."
    } else {
        "Terjadi kesalahan saat memuat data."
    }
