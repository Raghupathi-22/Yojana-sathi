package com.yojanasathi.app.data

import android.os.SystemClock
import android.util.Log
import com.google.gson.Gson
import com.yojanasathi.app.BuildConfig
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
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
        val builder = OkHttpClient.Builder()
            .connectTimeout(BuildConfig.CONNECT_TIMEOUT_SECONDS.toLong(), TimeUnit.SECONDS)
            .readTimeout(BuildConfig.READ_TIMEOUT_SECONDS.toLong(), TimeUnit.SECONDS)
            .callTimeout(BuildConfig.CALL_TIMEOUT_SECONDS.toLong(), TimeUnit.SECONDS)
            // Never silently re-send a request (a POST could be applied twice); GET retries are explicit in the ViewModel.
            .retryOnConnectionFailure(false)
        if (BuildConfig.DEBUG) {
            builder.addInterceptor(DebugHttpLogger)
            Log.i(TAG, "API base URL = $baseUrl")
        }
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(builder.build())
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(ApiService::class.java)
    }

    private const val TAG = "YojanaHttp"

    /** Debug only. Logs method, host+path, status, duration and exception type. No headers, query strings or bodies. */
    private object DebugHttpLogger : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request()
            val target = "${request.method()} ${request.url().scheme()}://${request.url().host()}${request.url().encodedPath()}"
            val start = SystemClock.elapsedRealtime()
            try {
                val response = chain.proceed(request)
                Log.d(TAG, "$target -> ${response.code()} in ${SystemClock.elapsedRealtime() - start}ms")
                return response
            } catch (e: IOException) {
                Log.w(TAG, "$target FAILED ${e.javaClass.simpleName} after ${SystemClock.elapsedRealtime() - start}ms")
                throw e
            }
        }
    }
}
