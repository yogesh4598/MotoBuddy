package com.example.motobuddy.data.remote

import android.content.Context
import com.example.motobuddy.data.local.AuthManager
import com.example.motobuddy.data.remote.api.MotoBuddyApiService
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

    private val emulatorFallbackInterceptor = Interceptor { chain ->
        val request = chain.request()
        try {
            chain.proceed(request)
        } catch (e: IOException) {
            if (ApiConstants.isRunningOnEmulator() && request.url.host == "10.0.2.2") {
                val fallbackUrl = request.url.newBuilder()
                    .host(ApiConstants.PC_IPV4_ADDRESS)
                    .build()
                chain.proceed(request.newBuilder().url(fallbackUrl).build())
            } else {
                throw e
            }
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
                .addInterceptor(emulatorFallbackInterceptor)
                .addInterceptor(AuthInterceptor(authManager))
                .addInterceptor(logging)
                .connectTimeout(4, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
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
