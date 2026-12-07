package com.example.motobuddy.data.remote

import android.content.Context
import com.example.motobuddy.data.local.AuthManager
import com.example.motobuddy.data.remote.api.MotoBuddyApiService
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit

object RetrofitClient {
    private var apiService: MotoBuddyApiService? = null
    private var currentBaseUrl: String? = null

    private val hostFallbackInterceptor = Interceptor { chain ->
        val request = chain.request()
        try {
            chain.proceed(request)
        } catch (primaryErr: IOException) {
            val activeBase = currentBaseUrl ?: ApiConstants.BASE_URL
            val fallbacks = ApiConstants.fallbackBaseUrls(activeBase)
            var lastError: IOException = primaryErr
            for (fb in fallbacks) {
                val parsed = fb.toHttpUrlOrNull() ?: continue
                try {
                    val rewritten = request.url.newBuilder()
                        .scheme(parsed.scheme)
                        .host(parsed.host)
                        .port(parsed.port)
                        .build()
                    return@Interceptor chain.proceed(request.newBuilder().url(rewritten).build())
                } catch (fbErr: IOException) {
                    lastError = fbErr
                }
            }
            throw lastError
        }
    }

    fun getApiService(context: Context): MotoBuddyApiService {
        ApiConstants.init(context)
        val activeUrl = ApiConstants.BASE_URL
        if (apiService == null || currentBaseUrl != activeUrl) {
            currentBaseUrl = activeUrl
            val authManager = AuthManager(context)
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BODY
            }

            val okHttpClient = OkHttpClient.Builder()
                .addInterceptor(hostFallbackInterceptor)
                .addInterceptor(AuthInterceptor(authManager))
                .addInterceptor(logging)
                .connectTimeout(4, TimeUnit.SECONDS)
                .readTimeout(8, TimeUnit.SECONDS)
                .build()

            val retrofit = Retrofit.Builder()
                .baseUrl(activeUrl)
                .client(okHttpClient)
                .addConverterFactory(GsonConverterFactory.create())
                .build()

            apiService = retrofit.create(MotoBuddyApiService::class.java)
        }
        return apiService!!
    }
}
