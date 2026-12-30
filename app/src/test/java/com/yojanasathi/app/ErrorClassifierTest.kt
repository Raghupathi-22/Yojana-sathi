package com.yojanasathi.app

import com.google.gson.JsonParseException
import com.yojanasathi.app.data.ErrorClassifier
import com.yojanasathi.app.data.ErrorKind
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class ErrorClassifierTest {
    private fun http(code: Int) =
        HttpException(Response.error<Any>(code, "{}".toResponseBody("application/json".toMediaType())))

    @Test fun offlineHostFailureIsNoNetwork() =
        assertEquals(ErrorKind.NO_NETWORK, ErrorClassifier.classify(UnknownHostException(), { false }).kind)

    @Test fun onlineHostFailureIsDns() =
        assertEquals(ErrorKind.DNS, ErrorClassifier.classify(UnknownHostException(), { true }).kind)

    @Test fun timeout() =
        assertEquals(ErrorKind.TIMEOUT, ErrorClassifier.classify(SocketTimeoutException()).kind)

    @Test fun genericIoOnlineIsBackendUnavailable() =
        assertEquals(ErrorKind.BACKEND_UNAVAILABLE, ErrorClassifier.classify(IOException()).kind)

    @Test fun parseErrorIsNotConnectivity() =
        assertEquals(ErrorKind.PARSE, ErrorClassifier.classify(JsonParseException("bad")).kind)

    @Test fun httpCodes() {
        assertEquals(ErrorKind.UNAUTHORIZED, ErrorClassifier.classify(http(401)).kind)
        assertEquals(ErrorKind.UNAUTHORIZED, ErrorClassifier.classify(http(403)).kind)
        assertEquals(ErrorKind.NOT_FOUND, ErrorClassifier.classify(http(404)).kind)
        assertEquals(ErrorKind.RATE_LIMITED, ErrorClassifier.classify(http(429)).kind)
        assertEquals(ErrorKind.SERVER_ERROR, ErrorClassifier.classify(http(500)).kind)
        assertEquals(ErrorKind.BACKEND_UNAVAILABLE, ErrorClassifier.classify(http(503)).kind)
    }

    @Test fun chatGatewayErrorsMeanAiUnavailable() =
        assertEquals(ErrorKind.AI_UNAVAILABLE, ErrorClassifier.classify(http(503), forChat = true).kind)
}
