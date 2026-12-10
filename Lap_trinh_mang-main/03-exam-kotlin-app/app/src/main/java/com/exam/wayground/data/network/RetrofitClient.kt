package com.exam.wayground.data.network

import android.content.Context
import com.exam.wayground.data.model.ErrorResponse
import com.exam.wayground.utils.ServerConfigManager
import com.exam.wayground.utils.SessionManager
import com.google.gson.Gson
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {

    @Volatile
    private var currentUrl: String? = null

    @Volatile
    private var apiService: WaygroundApiService? = null

    private val gson = Gson()

    private fun buildOkHttpClient(appContext: Context): OkHttpClient {
        val logger = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        val authInterceptor = Interceptor { chain ->
            val original = chain.request()
            val token = SessionManager.getToken(appContext)
            val request = if (!token.isNullOrBlank()) {
                original.newBuilder()
                    .header("Authorization", "Bearer $token")
                    .build()
            } else {
                original
            }
            chain.proceed(request)
        }
        return OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .addInterceptor(authInterceptor)
            .addInterceptor(logger)
            .build()
    }

    @Synchronized
    fun getApi(context: Context): WaygroundApiService {
        val appContext = context.applicationContext
        val targetUrl = ServerConfigManager.getBaseUrl(appContext)
        if (apiService == null || currentUrl != targetUrl) {
            currentUrl = targetUrl
            apiService = Retrofit.Builder()
                .baseUrl(targetUrl)
                .client(buildOkHttpClient(appContext))
                .addConverterFactory(GsonConverterFactory.create(gson))
                .build()
                .create(WaygroundApiService::class.java)
        }
        return apiService!!
    }

    @Synchronized
    fun updateServerUrl(context: Context, rawUrl: String): String? {
        val saved = ServerConfigManager.saveBaseUrl(context, rawUrl) ?: return null
        currentUrl = null
        apiService = null
        getApi(context)
        return saved
    }

    fun parseError(response: Response<*>): String {
        return try {
            val raw = response.errorBody()?.string()
            val err = gson.fromJson(raw, ErrorResponse::class.java)
            err?.error ?: "Lỗi HTTP ${response.code()}"
        } catch (_: Exception) {
            "Lỗi HTTP ${response.code()}"
        }
    }
}
