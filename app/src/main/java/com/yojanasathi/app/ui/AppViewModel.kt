package com.yojanasathi.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yojanasathi.app.data.ApiClient
import com.yojanasathi.app.data.ApplyRequest
import com.yojanasathi.app.data.ChatRequest
import com.yojanasathi.app.data.CitizenProfile
import com.yojanasathi.app.data.EligibilityResponse
import com.yojanasathi.app.data.Meta
import com.yojanasathi.app.data.Scheme
import com.yojanasathi.app.data.SchemeMatch
import com.yojanasathi.app.data.TrackingResponse
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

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
        if (listOf(gender, stateCode, occupation, socialCategory, areaType).any { it.isBlank() }) return null
        return CitizenProfile(ageValue, gender, stateCode, incomeValue, occupation, socialCategory, areaType, hasDisability)
    }
}

class AppViewModel : ViewModel() {
    private val api = ApiClient.service

    /** Chat replies follow the phone language when we support it. */
    val language: String = Locale.getDefault().language.let { if (it in setOf("hi", "te")) it else "en" }

    var meta by mutableStateOf<Meta?>(null); private set
    var loading by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null)

    var form by mutableStateOf(ProfileForm())
    var eligibility by mutableStateOf<EligibilityResponse?>(null); private set
    var selected by mutableStateOf<SchemeMatch?>(null)

    val chatMessages = mutableStateListOf<ChatMessage>()
    private var chatProfile: CitizenProfile? = null
    var chatEligibility by mutableStateOf<EligibilityResponse?>(null); private set

    var browseQuery by mutableStateOf("")
    var browseResults by mutableStateOf<List<Scheme>>(emptyList()); private set
    private var browseJob: Job? = null

    var tracking by mutableStateOf<TrackingResponse?>(null); private set
    var applied by mutableStateOf<TrackingResponse?>(null)

    init {
        loadMeta()
    }

    fun loadMeta() = launch { meta = api.meta() }

    fun checkEligibility(onDone: () -> Unit) {
        val profile = form.toProfile() ?: return
        launch {
            eligibility = api.check(profile)
            onDone()
        }
    }

    fun resetChat(welcome: String) {
        chatMessages.clear()
        chatProfile = null
        chatEligibility = null
        chatMessages.add(ChatMessage(welcome, fromUser = false))
    }

    fun sendChat(text: String) {
        if (text.isBlank()) return
        chatMessages.add(ChatMessage(text.trim(), fromUser = true))
        launch {
            val response = api.chat(ChatRequest(text.trim(), language, chatProfile))
            chatProfile = response.profile ?: chatProfile
            chatMessages.add(ChatMessage(response.reply.orEmpty(), fromUser = false))
            response.eligibility?.let { chatEligibility = it }
        }
    }

    fun searchSchemes(query: String) {
        browseQuery = query
        browseJob?.cancel()
        browseJob = viewModelScope.launch {
            delay(300)
            runCatching { api.schemes(query.ifBlank { null }, null) }
                .onSuccess { browseResults = it }
                .onFailure { error = ApiClient.messageFor(it) }
        }
    }

    fun track(code: String) = launch { tracking = api.track(code.trim()) }

    fun apply(schemeId: Long, name: String, phone: String, state: String, district: String) = launch {
        applied = api.apply(ApplyRequest(schemeId, name.trim(), phone.trim(), state, district.trim(), language, true))
    }

    /** The state to prefill in the apply form: from the eligibility form or the chat. */
    fun knownState(): String = form.stateCode.ifBlank { chatProfile?.stateCode.orEmpty() }

    private fun launch(block: suspend () -> Unit): Job = viewModelScope.launch {
        loading = true
        error = null
        try {
            block()
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            error = ApiClient.messageFor(e)
        } finally {
            loading = false
        }
    }
}
