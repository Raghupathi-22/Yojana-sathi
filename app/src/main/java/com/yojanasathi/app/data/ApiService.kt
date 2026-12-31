package com.yojanasathi.app.data

import com.google.gson.Gson
import com.yojanasathi.app.BuildConfig
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface ApiService {
    @GET("api/jobs")
    suspend fun jobs(
        @Query("scope") scope: String, @Query("state") state: String?, @Query("q") q: String?,
        @Query("page") page: Int, @Query("employmentType") employmentType: String?,
        @Query("jobCategory") jobCategory: String?, @Query("district") district: String?,
        @Query("qualification") qualification: String?, @Query("status") status: String?
    ): List<JobPosting>

    @GET("api/jobs/sources")
    suspend fun jobSources(@Query("scope") scope: String, @Query("state") state: String?): List<OfficialSource>

    @GET("api/meta")
    suspend fun meta(): Meta

    @GET("api/schemes")
    suspend fun schemes(
        @Query("q") q: String?, @Query("state") state: String?, @Query("page") page: Int,
        @Query("size") size: Int, @Query("category") category: String?
    ): List<Scheme>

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

