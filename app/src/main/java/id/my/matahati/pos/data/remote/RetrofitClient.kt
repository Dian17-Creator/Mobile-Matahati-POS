package id.my.matahati.pos.data.remote

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {

    // Using localhost with adb reverse
    //const val BASE_URL = "http://localhost:8000/" // untuk akses local dengan localhost
    //const val BASE_URL = "http://192.168.100.14:8000/" // Suntuk akses local dengan ip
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

    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(loggingInterceptor)
        .addInterceptor(authInterceptor)
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        // Jangan kirim ulang POST diam-diam saat koneksi putus; percobaan ulang dikendalikan aplikasi
        // dengan client_request_id agar tidak membuat transaksi ganda.
        .retryOnConnectionFailure(false)
        .build()

    val apiService: ApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }
}
