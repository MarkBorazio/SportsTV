package com.example.sportstv

import java.io.*
import java.net.*
import javax.net.ssl.SSLException

internal class ProviderVerification(val status: Int) : IOException("Provider requires browser verification")

internal fun isVerificationPage(body: String) =
    body.contains("challenge-platform", ignoreCase = true) &&
        (body.contains("Just a moment", ignoreCase = true) || body.contains("cf-chl", ignoreCase = true))

internal class HttpFailure(val status: Int, val retryAfter: String? = null, val redirectedHome: Boolean = false) : IOException("HTTP $status")

internal const val UPDATE_HINT = "The provider’s format may have changed. Sports TV probably needs an update."

// Never put raw exception messages, signed URLs or session data on screen.
internal fun Throwable.failureDetail(): String? {
    for (cause in generateSequence(this) { it.cause }) {
        when (cause) {
            is ProviderVerification -> return "HTTP ${cause.status} · Browser verification required"
            is HttpFailure -> return "HTTP ${cause.status}"
            is FileNotFoundException -> return "HTTP 404"
            is UnknownHostException -> return "No internet connection or provider address unavailable"
            is SocketTimeoutException -> return "Connection timed out"
            is SSLException -> return "Secure connection failed"
            is ConnectException -> return "Couldn’t connect to the server"
            is SocketException, is EOFException -> return "Connection interrupted"
        }
    }
    return null
}

internal fun Throwable.formatFailure() = generateSequence(this) { it.cause }.any {
    it is IllegalArgumentException || it is IllegalStateException || it is IndexOutOfBoundsException ||
        it is NoSuchElementException || it is ClassCastException || it is org.json.JSONException
}
