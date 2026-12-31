package com.yojanasathi.app.data

// Mirrors the backend JSON. Fields are nullable because Gson does not apply Kotlin defaults.

data class StateDto(val code: String, val name: String)

data class Meta(
    val states: List<StateDto>?,
    val genders: List<String>?,
    val occupations: List<String>?,
    val socialCategories: List<String>?,
    val areaTypes: List<String>?,
    val categories: List<String>? = null,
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
    val lastVerifiedOn: String? = null,
    val updatedAt: String? = null,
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

data class SchemeMatch(val scheme: Scheme, val reasons: List<String>?, val toVerify: List<String>?, val status: String? = null)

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

data class JobPosting(
    val id: Long, val title: String?, val organization: String?, val stateCode: String?,
    val notificationNumber: String?, val vacancies: Int?, val qualification: String?,
    val ageRequirements: String?, val payScale: String?, val applicationFee: String?,
    val startDate: String?, val deadline: String?, val selectionProcess: String?,
    val details: String?, val officialUrl: String?, val applyUrl: String?, val verifiedOn: String?, val status: String?,
    val district: String? = null, val jobCategory: String? = null, val employmentType: String? = null,
    val sourceName: String? = null, val lastSyncedAt: String? = null, val publicationStatus: String? = null,
    val employerType: String? = null, val postingStates: List<String> = emptyList(),
    val postingDistricts: List<String> = emptyList()
)
data class OfficialSource(val name: String?, val stateCode: String?, val kind: String?, val url: String?, val feedType: String?)
