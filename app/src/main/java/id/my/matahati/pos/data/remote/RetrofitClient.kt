package id.my.matahati.pos.data.remote

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.TimeUnit

object RetrofitClient {

    // Using localhost with adb reverse
    //const val BASE_URL = "http://localhost:8000/" // untuk akses local dengan localhost
    //const val BASE_URL = "http://192.168.1.83:8000/" // Suntuk akses local dengan ip
    //const val BASE_URL = "http://10.146.71.152:8000/" // Suntuk akses local dengan ip

    const val BASE_URL = "https://pos.matahaticafe.com/"

    var authToken: String? = null

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY
    }

    private val authInterceptor = okhttp3.Interceptor { chain ->
        val original = chain.request()
        val requestBuilder = original.newBuilder()
        authToken?.let {
            requestBuilder.header("Authorization", "Bearer $it")
        }
        chain.proceed(requestBuilder.build())
    }

    private const val MAX_GET_RETRY = 2
    private const val RETRY_DELAY_MS = 700L

    // WiFi yang putus sesaat mematikan koneksi lama; GET aman diulang karena hanya membaca data.
    // POST/PUT/DELETE tidak diulang, dan timeout tidak diulang agar kasir tidak menunggu terlalu lama.
    private val retryGetInterceptor = okhttp3.Interceptor { chain ->
        val request = chain.request()
        var attempt = 0
        var response: okhttp3.Response? = null
        while (response == null) {
            try {
                response = chain.proceed(request)
            } catch (e: IOException) {
                val canRetry = request.method == "GET" &&
                    e !is InterruptedIOException &&
                    !chain.call().isCanceled() &&
                    attempt < MAX_GET_RETRY
                if (!canRetry) throw e
                attempt++
                Thread.sleep(attempt * RETRY_DELAY_MS)
            }
        }
        response
    }

    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(retryGetInterceptor)
        .addInterceptor(loggingInterceptor)
        .addInterceptor(authInterceptor)
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        // Jangan kirim ulang POST diam-diam saat koneksi putus; percobaan ulang dikendalikan aplikasi
        // dengan client_request_id agar tidak membuat transaksi ganda.
        .retryOnConnectionFailure(false)
        .build()

    // Setelah jaringan putus, koneksi lama di pool bisa sudah mati tetapi masih dipakai ulang.
    // Dipanggil saat muat ulang agar request berikutnya membuka koneksi baru. Jangan dari main thread.
    fun dropIdleConnections() {
        okHttpClient.connectionPool.evictAll()
    }

    val apiService: ApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }
}
