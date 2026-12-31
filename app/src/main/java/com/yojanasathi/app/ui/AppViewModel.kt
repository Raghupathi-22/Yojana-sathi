package com.yojanasathi.app.ui

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import com.yojanasathi.app.data.ApiClient
import com.yojanasathi.app.data.ApplyRequest
import com.yojanasathi.app.data.ChatRequest
import com.yojanasathi.app.data.CitizenProfile
import com.yojanasathi.app.data.EligibilityResponse
import com.yojanasathi.app.data.ErrorClassifier
import com.yojanasathi.app.data.Meta
import com.yojanasathi.app.data.Scheme
import com.yojanasathi.app.data.StateDto
import com.yojanasathi.app.data.JobPosting
import com.yojanasathi.app.data.SchemeMatch
import com.yojanasathi.app.data.TrackingResponse
import com.yojanasathi.app.data.UiError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.IOException
import java.io.InterruptedIOException
import java.net.UnknownHostException
import java.util.Locale
import javax.net.ssl.SSLException

data class ChatMessage(val text: String, val fromUser: Boolean)

/** Form values as the user types them (strings, so empty fields are easy to detect). */
data class ProfileForm(
    val age: String = "",
    val gender: String = "",
    val stateCode: String = "",
    val income: String = "",
    val occupation: String = "",
    val socialCategory: String = "",
    val areaType: String = "",
    val hasDisability: Boolean = false,
) {
    fun toProfile(): CitizenProfile? {
        val ageValue = age.toIntOrNull() ?: return null
        val incomeValue = income.toLongOrNull() ?: return null
        if (ageValue !in 0..120 || incomeValue < 0) return null
        if (listOf(gender, stateCode, occupation, socialCategory, areaType).any { it.isBlank() }) return null
        return CitizenProfile(ageValue, gender, stateCode, incomeValue, occupation, socialCategory, areaType, hasDisability)
    }
}

/** Loading/error state of one operation. Each screen owns its own, so one failure never shows up on another screen. */
data class OpState(val loading: Boolean = false, val error: UiError? = null)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val api = ApiClient.service
    private val gson = Gson()
    private val prefs = app.getSharedPreferences("yojana_cache", Context.MODE_PRIVATE)

    /** Chat replies follow the phone language when we support it. */
    val language: String = Locale.getDefault().language.let { if (it in setOf("hi", "te")) it else "en" }

    var meta by mutableStateOf<Meta?>(loadCachedMeta()); private set
    var metaStale by mutableStateOf(false); private set
    var metaState by mutableStateOf(OpState()); private set

    var homeState by mutableStateOf(prefs.getString("home_state", "TS") ?: "TS"); private set
    fun availableStates(): List<StateDto> = meta?.states?.takeIf { it.isNotEmpty() } ?: listOf(
        StateDto("AN", "Andaman and Nicobar Islands"),
        StateDto("AP", "Andhra Pradesh"),
        StateDto("AR", "Arunachal Pradesh"),
        StateDto("AS", "Assam"),
        StateDto("BR", "Bihar"),
        StateDto("CH", "Chandigarh"),
        StateDto("CG", "Chhattisgarh"),
        StateDto("DN", "Dadra and Nagar Haveli and Daman and Diu"),
        StateDto("DL", "Delhi"),
        StateDto("GA", "Goa"),
        StateDto("GJ", "Gujarat"),
        StateDto("HR", "Haryana"),
        StateDto("HP", "Himachal Pradesh"),
        StateDto("JK", "Jammu and Kashmir"),
        StateDto("JH", "Jharkhand"),
        StateDto("KA", "Karnataka"),
        StateDto("KL", "Kerala"),
        StateDto("LA", "Ladakh"),
        StateDto("LD", "Lakshadweep"),
        StateDto("MP", "Madhya Pradesh"),
        StateDto("MH", "Maharashtra"),
        StateDto("MN", "Manipur"),
        StateDto("ML", "Meghalaya"),
        StateDto("MZ", "Mizoram"),
        StateDto("NL", "Nagaland"),
        StateDto("OD", "Odisha"),
        StateDto("PY", "Puducherry"),
        StateDto("PB", "Punjab"),
        StateDto("RJ", "Rajasthan"),
        StateDto("SK", "Sikkim"),
        StateDto("TN", "Tamil Nadu"),
        StateDto("TS", "Telangana"),
        StateDto("TR", "Tripura"),
        StateDto("UP", "Uttar Pradesh"),
        StateDto("UK", "Uttarakhand"),
        StateDto("WB", "West Bengal")
    )
    fun stateLabel(): String = availableStates().firstOrNull { it.code == homeState }?.name ?: homeState
    fun selectHomeState(value: String) { homeState = value; prefs.edit().putString("home_state",value).apply(); form = form.copy(stateCode=value) }
    var selectedJob by mutableStateOf<JobPosting?>(null)
    var savedJobIds by mutableStateOf(prefs.getStringSet("saved_job_ids", emptySet()).orEmpty().toSet()); private set
    fun toggleSavedJob(id: Long) { val key=id.toString(); savedJobIds = if (key in savedJobIds) savedJobIds-key else savedJobIds+key; prefs.edit().putStringSet("saved_job_ids",savedJobIds).apply() }
    var form by mutableStateOf(ProfileForm(stateCode = homeState))
    var eligibility by mutableStateOf<EligibilityResponse?>(null); private set
    var eligibilityState by mutableStateOf(OpState()); private set
    var selected by mutableStateOf<SchemeMatch?>(null)

    val chatMessages = mutableStateListOf<ChatMessage>()
    private var chatProfile: CitizenProfile? = null
    private var lastChatText: String? = null
    private var chatJob: Job? = null
    var chatEligibility by mutableStateOf<EligibilityResponse?>(null); private set
    var chatState by mutableStateOf(OpState()); private set
    var chatAiUnavailable by mutableStateOf(false); private set

    var browseQuery by mutableStateOf("")
    var browseCategory by mutableStateOf("")
        private set
    var browsePage by mutableStateOf(0)
        private set
    var browseResults by mutableStateOf<List<Scheme>>(emptyList()); private set
    var browseLoaded by mutableStateOf(false); private set
    var browseStale by mutableStateOf(false); private set
    var browseState by mutableStateOf(OpState()); private set
    private var browseJob: Job? = null

    var tracking by mutableStateOf<TrackingResponse?>(null); private set
    var trackState by mutableStateOf(OpState()); private set
    private var lastTrackCode: String? = null

    var applied by mutableStateOf<TrackingResponse?>(null); private set
    var applyState by mutableStateOf(OpState()); private set

    init {
        loadMeta()
    }

    // ---- Metadata (cached; refreshed in the background) ----

    fun loadMeta() {
        viewModelScope.launch {
            metaState = OpState(loading = true)
            try {
                val fresh = withGetRetry { api.meta() }
                meta = fresh
                metaStale = false
                prefs.edit().putString(META_KEY, gson.toJson(fresh)).apply()
                metaState = OpState()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                // Keep showing cached metadata; only surface an error when there is nothing to show.
                metaStale = meta != null
                metaState = OpState(error = if (meta == null) classify(e) else null)
            }
        }
    }

    private fun loadCachedMeta(): Meta? =
        prefs.getString(META_KEY, null)?.let { runCatching { gson.fromJson(it, Meta::class.java) }.getOrNull() }

    // ---- Eligibility (POST: never retried automatically) ----

    fun checkEligibility(onDone: () -> Unit) {
        val profile = form.toProfile() ?: return
        viewModelScope.launch {
            eligibilityState = OpState(loading = true)
            try {
                eligibility = api.check(profile)
                eligibilityState = OpState()
                onDone()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                eligibilityState = OpState(error = classify(e))
            }
        }
    }

    // ---- Chat (POST: the user retries explicitly) ----

    fun resetChat(welcome: String) {
        chatJob?.cancel()
        chatMessages.clear()
        chatProfile = null
        chatEligibility = null
        lastChatText = null
        chatAiUnavailable = false
        chatState = OpState()
        chatMessages.add(ChatMessage(welcome, fromUser = false))
    }

    fun sendChat(text: String) {
        if (text.isBlank() || chatState.loading) return
        chatMessages.add(ChatMessage(text.trim(), fromUser = true))
        submitChat(text.trim())
    }

    fun retryChat() {
        lastChatText?.let { submitChat(it) }
    }

    private fun submitChat(text: String) {
        if (chatState.loading) return
        lastChatText = text
        chatJob = viewModelScope.launch {
            chatState = OpState(loading = true)
            try {
                val response = api.chat(ChatRequest(text, language, chatProfile))
                chatProfile = response.profile ?: chatProfile
                chatMessages.add(ChatMessage(response.reply.orEmpty(), fromUser = false))
                chatEligibility = response.eligibility
                chatAiUnavailable = !response.aiAvailable
                lastChatText = null
                chatState = OpState()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                chatState = OpState(error = classify(e, forChat = true))
            }
        }
    }

    // ---- Browse ----

    fun searchSchemes(query: String) {
        browseQuery = query
        browsePage = 0
        loadBrowsePage()
    }

    fun filterSchemes(category: String) {
        browseCategory = category
        browsePage = 0
        loadBrowsePage()
    }

    fun pageSchemes(page: Int) {
        browsePage = page.coerceIn(0, 1000)
        loadBrowsePage()
    }

    private fun loadBrowsePage() {
        browseJob?.cancel()
        browseJob = viewModelScope.launch {
            if (browseQuery.isNotBlank()) delay(300)
            browseState = OpState(loading = true)
            try {
                val list = withGetRetry {
                    api.schemes(browseQuery.ifBlank { null }, homeState, browsePage, 50, browseCategory.ifBlank { null })
                }
                browseResults = list.filter { it.lastVerifiedOn != null }
                browseLoaded = true
                browseStale = false
                if (browsePage == 0 && browseQuery.isBlank() && browseCategory.isBlank()) {
                    prefs.edit().putString(SCHEMES_KEY, gson.toJson(browseResults)).apply()
                }
                browseState = OpState()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                // Fall back to the last full list so the screen stays useful offline.
                val cached = if (browsePage == 0 && browseQuery.isBlank() && browseCategory.isBlank()) loadCachedSchemes() else emptyList()
                if (cached.isNotEmpty()) {
                    browseResults = cached
                    browseLoaded = true
                    browseStale = true
                    browseState = OpState()
                } else {
                    browseResults = emptyList()
                    browseState = OpState(error = classify(e))
                }
            }
        }
    }

    private fun loadCachedSchemes(): List<Scheme> =
        prefs.getString(SCHEMES_KEY, null)?.let {
            runCatching { gson.fromJson(it, Array<Scheme>::class.java).toList() }.getOrNull()
        }.orEmpty()

    // ---- Track ----

    fun track(code: String) {
        lastTrackCode = code.trim()
        viewModelScope.launch {
            trackState = OpState(loading = true)
            tracking = null
            try {
                tracking = withGetRetry { api.track(code.trim()) }
                trackState = OpState()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                trackState = OpState(error = classify(e))
            }
        }
    }

    fun retryTrack() {
        lastTrackCode?.let { track(it) }
    }

    // ---- Apply (POST: never retried automatically) ----

    fun apply(schemeId: Long, name: String, phone: String, state: String, district: String) {
        viewModelScope.launch {
            applyState = OpState(loading = true)
            try {
                applied = api.apply(ApplyRequest(schemeId, name.trim(), phone.trim(), state, district.trim(), language, true))
                applyState = OpState()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                applyState = OpState(error = classify(e))
            }
        }
    }

    fun resetApply() {
        applied = null
        applyState = OpState()
    }

    /** The state to prefill in the apply form: from the eligibility form or the chat. */
    fun knownState(): String = form.stateCode.ifBlank { chatProfile?.stateCode.orEmpty() }

    // ---- Helpers ----

    private fun classify(e: Throwable, forChat: Boolean = false): UiError =
        ErrorClassifier.classify(e, ::isOnline, forChat)

    private fun isOnline(): Boolean {
        val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /** Retries idempotent GET requests on transient connection errors. Never use this for POST. */
    private suspend fun <T> withGetRetry(block: suspend () -> T): T {
        var attempt = 0
        while (true) {
            try {
                return block()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                // Timeouts are not retried: repeating a 45s wait would leave the screen loading for minutes.
                val transient = e is IOException && e !is InterruptedIOException &&
                    e !is UnknownHostException && e !is SSLException
                if (!transient || attempt >= MAX_GET_RETRIES) throw e
                attempt++
                delay(RETRY_BASE_DELAY_MS * attempt)
            }
        }
    }

    private companion object {
        const val META_KEY = "meta_json"
        const val SCHEMES_KEY = "schemes_verified_v2"
        const val MAX_GET_RETRIES = 1
        const val RETRY_BASE_DELAY_MS = 600L
    }
}
