package com.yojanasathi.app.data

import com.google.gson.Gson
import com.yojanasathi.app.BuildConfig
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {
    private val gson = Gson()

    /** Retrofit requires a trailing slash on the base URL. */
    internal fun normalizedBaseUrl(raw: String): String = if (raw.endsWith("/")) raw else "$raw/"

    /** Release builds must use public HTTPS; fail loudly instead of silently talking to a local address. */
    internal fun requireSecureInRelease(url: String, debug: Boolean) {
        check(debug || url.startsWith("https://")) { "Release builds require an https:// API_BASE_URL, got '$url'" }
    }

    val service: ApiService by lazy {
        val baseUrl = normalizedBaseUrl(BuildConfig.API_BASE_URL)
        requireSecureInRelease(baseUrl, BuildConfig.DEBUG)
        val http = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .callTimeout(45, TimeUnit.SECONDS)
            // Never silently re-send a request (a POST could be applied twice); GET retries are explicit in the ViewModel.
            .retryOnConnectionFailure(false)
            .build()
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(http)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(ApiService::class.java)
    }
}
