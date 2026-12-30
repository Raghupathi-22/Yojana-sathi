package com.yojanasathi.app.data

import androidx.annotation.StringRes
import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.yojanasathi.app.R
import retrofit2.HttpException
import java.io.IOException
import java.io.InterruptedIOException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/** What went wrong, independent of which screen showed it. */
enum class ErrorKind(@StringRes val messageRes: Int, val retryable: Boolean) {
    NO_NETWORK(R.string.err_no_network, true),
    DNS(R.string.err_dns, true),
    TIMEOUT(R.string.err_timeout, true),
    SECURE_CONNECTION(R.string.err_tls, false),
    BACKEND_UNAVAILABLE(R.string.err_backend_unavailable, true),
    UNAUTHORIZED(R.string.err_unauthorized, false),
    NOT_FOUND(R.string.err_not_found, false),
    RATE_LIMITED(R.string.err_rate_limited, true),
    SERVER_ERROR(R.string.err_server, true),
    BAD_REQUEST(R.string.err_bad_request, false),
    PARSE(R.string.err_parse, false),
    AI_UNAVAILABLE(R.string.err_ai_unavailable, true),
    UNKNOWN(R.string.err_unknown, true),
}

/** [detail] is a validation message from the backend (HTTP 400), when there is one. */
data class UiError(val kind: ErrorKind, val detail: String? = null)

object ErrorClassifier {
    private val gson = Gson()

    fun classify(error: Throwable, isOnline: () -> Boolean = { true }, forChat: Boolean = false): UiError = when (error) {
        is HttpException -> fromHttp(error, forChat)
        // Must precede IOException: a malformed body is not a connectivity problem.
        is JsonParseException -> UiError(ErrorKind.PARSE)
        is UnknownHostException -> UiError(if (isOnline()) ErrorKind.DNS else ErrorKind.NO_NETWORK)
        is SSLException -> UiError(ErrorKind.SECURE_CONNECTION)
        is InterruptedIOException -> UiError(ErrorKind.TIMEOUT)
        is IOException -> UiError(if (isOnline()) ErrorKind.BACKEND_UNAVAILABLE else ErrorKind.NO_NETWORK)
        else -> UiError(ErrorKind.UNKNOWN)
    }

    private fun fromHttp(error: HttpException, forChat: Boolean): UiError = when (error.code()) {
        400, 422 -> UiError(ErrorKind.BAD_REQUEST, validationMessage(error))
        401, 403 -> UiError(ErrorKind.UNAUTHORIZED)
        404 -> UiError(ErrorKind.NOT_FOUND)
        429 -> UiError(ErrorKind.RATE_LIMITED)
        502, 503, 504 -> UiError(if (forChat) ErrorKind.AI_UNAVAILABLE else ErrorKind.BACKEND_UNAVAILABLE)
        in 500..599 -> UiError(ErrorKind.SERVER_ERROR)
        else -> UiError(ErrorKind.UNKNOWN)
    }

    private fun validationMessage(error: HttpException): String? {
        val body = runCatching { error.response()?.errorBody()?.string() }.getOrNull() ?: return null
        val parsed = runCatching { gson.fromJson(body, ApiError::class.java) }.getOrNull() ?: return null
        val fields = parsed.fields?.entries?.joinToString("; ") { "${it.key}: ${it.value}" }
        return listOfNotNull(parsed.error, fields?.takeIf { it.isNotBlank() }).joinToString(" - ").ifBlank { null }
    }
}
