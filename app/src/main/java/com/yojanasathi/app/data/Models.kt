package com.yojanasathi.app.data

// Mirrors the backend JSON. Fields are nullable because Gson does not apply Kotlin defaults.

data class StateDto(val code: String, val name: String)

data class Meta(
    val states: List<StateDto>?,
    val genders: List<String>?,
    val occupations: List<String>?,
    val socialCategories: List<String>?,
    val areaTypes: List<String>?,
)

data class Scheme(
    val id: Long,
    val code: String?,
    val name: String?,
    val shortDescription: String?,
    val category: String?,
    val level: String?,
    val stateCode: String?,
    val benefitType: String?,
    val benefitAmount: Long?,
    val benefitText: String?,
    val documents: List<String>?,
    val howToApply: String?,
    val officialUrl: String?,
)

data class CitizenProfile(
    val age: Int?,
    val gender: String?,
    val stateCode: String?,
    val annualIncome: Long?,
    val occupation: String?,
    val socialCategory: String?,
    val areaType: String?,
    val hasDisability: Boolean?,
)

data class SchemeMatch(val scheme: Scheme, val reasons: List<String>?, val toVerify: List<String>?)

data class Summary(
    val schemeCount: Int,
    val yearlyCash: Long,
    val oneTimeCash: Long,
    val insuranceCover: Long,
    val maxLoan: Long,
    val pensionSchemes: Int,
)

data class EligibilityResponse(val summary: Summary, val matches: List<SchemeMatch>?)

data class ChatRequest(val message: String, val language: String, val profile: CitizenProfile?)

data class ChatResponse(
    val reply: String?,
    val profile: CitizenProfile?,
    val missingFields: List<String>?,
    val eligibility: EligibilityResponse?,
    val aiAvailable: Boolean,
    val pendingField: String? = null,
)

data class ApplyRequest(
    val schemeId: Long,
    val fullName: String,
    val phone: String,
    val stateCode: String,
    val district: String,
    val preferredLanguage: String,
    val consentGiven: Boolean,
)

data class TrackingResponse(
    val trackingCode: String?,
    val schemeName: String?,
    val status: String?,
    val createdAt: String?,
    val updatedAt: String?,
)

data class ApiError(val error: String?, val fields: Map<String, String>?)
