package com.yojanasathi.app.data

import com.google.gson.Gson
import com.yojanasathi.app.BuildConfig
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.io.IOException
import java.util.concurrent.TimeUnit

interface ApiService {
    @GET("api/meta")
    suspend fun meta(): Meta

    @GET("api/schemes")
    suspend fun schemes(@Query("q") q: String?, @Query("state") state: String?): List<Scheme>

    @Headers("X-Client: android")
    @POST("api/eligibility/check")
    suspend fun check(@Body profile: CitizenProfile): EligibilityResponse

    @Headers("X-Client: android")
    @POST("api/chat")
    suspend fun chat(@Body request: ChatRequest): ChatResponse

    @POST("api/applications")
    suspend fun apply(@Body request: ApplyRequest): TrackingResponse

    @GET("api/applications/track/{code}")
    suspend fun track(@Path("code") code: String): TrackingResponse
}

object ApiClient {
    private val gson = Gson()

    val service: ApiService by lazy {
        val http = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
        Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(http)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(ApiService::class.java)
    }

    /** Turns any failure into a short message that can be shown to the user. */
    fun messageFor(error: Throwable): String = when (error) {
        is HttpException -> {
            val body = error.response()?.errorBody()?.string()
            val parsed = runCatching { gson.fromJson(body, ApiError::class.java) }.getOrNull()
            val fields = parsed?.fields?.entries?.joinToString("; ") { "${it.key}: ${it.value}" }
            listOfNotNull(parsed?.error ?: "Request failed (${error.code()})", fields?.takeIf { it.isNotBlank() })
                .joinToString(" - ")
        }
        is IOException -> "Cannot reach the server. Check your internet connection and try again."
        else -> error.message ?: "Something went wrong"
    }
}
