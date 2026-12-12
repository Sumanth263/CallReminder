package com.callreminder.app.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.net.HttpURLConnection
import java.net.URL

@Serializable
data class BackendSchedulePayload(
    val activityName: String,
    val startDateTime: String,
    val endDateTime: String,
    val messageText: String,
    val simCarrier: String,
    val vobizNumber: String,
    val audioFilename: String? = null,
    val isActivated: Boolean? = null
)

@Serializable
data class BackendHealthResponse(
    val status: String = "unknown",
    val port: Int = 3000,
    val publicBaseUrl: String = "",
    val isActivated: Boolean = false,
    val scheduleActiveNow: Boolean = false,
    val hasAudio: Boolean = false,
    val audioFilename: String? = null,
    val vobizConfigured: Boolean = false
)

@Serializable
data class BackendUploadResponse(
    val ok: Boolean = false,
    val filename: String = "",
    val size: Long = 0,
    val url: String = ""
)

@Serializable
data class BackendActionResponse(
    val ok: Boolean = false,
    val isActivated: Boolean = false,
    val scheduleActiveNow: Boolean = false,
    val reminder: String? = null
)

@Serializable
data class BackendCallRecord(
    val callUuid: String = "",
    val callerNumber: String = "Unknown",
    val toNumber: String = "",
    val timestamp: String = "",
    val duration: Int = 0,
    val status: String = "",
    val hangupCause: String? = null,
    val activityName: String? = null,
    val mock: Boolean = false
)

@Serializable
data class BackendCallsResponse(
    val count: Int = 0,
    val calls: List<BackendCallRecord> = emptyList()
)

object BackendApiClient {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun normalizeUrl(baseUrl: String, path: String): String {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val cleanPath = if (path.startsWith("/")) path else "/$path"
        return "$cleanBase$cleanPath"
    }

    suspend fun checkHealth(baseUrl: String): Result<BackendHealthResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = requestJson("GET", normalizeUrl(baseUrl, "/health"), null)
            json.decodeFromString<BackendHealthResponse>(raw)
        }
    }

    suspend fun saveSchedule(baseUrl: String, payload: BackendSchedulePayload): Result<BackendActionResponse> =
        withContext(Dispatchers.IO) {
            runCatching {
                val body = json.encodeToString(payload)
                val raw = requestJson("POST", normalizeUrl(baseUrl, "/schedule"), body)
                json.decodeFromString<BackendActionResponse>(raw)
            }
        }

    suspend fun activate(baseUrl: String, payload: BackendSchedulePayload? = null): Result<BackendActionResponse> =
        withContext(Dispatchers.IO) {
            runCatching {
                val body = if (payload != null) json.encodeToString(payload) else "{}"
                val raw = requestJson("POST", normalizeUrl(baseUrl, "/activate"), body)
                json.decodeFromString<BackendActionResponse>(raw)
            }
        }

    suspend fun deactivate(baseUrl: String): Result<BackendActionResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = requestJson("POST", normalizeUrl(baseUrl, "/deactivate"), "{}")
            json.decodeFromString<BackendActionResponse>(raw)
        }
    }

    suspend fun getCalls(baseUrl: String): Result<List<BackendCallRecord>> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = requestJson("GET", normalizeUrl(baseUrl, "/calls"), null)
            json.decodeFromString<BackendCallsResponse>(raw).calls
        }
    }

    suspend fun uploadAudio(baseUrl: String, file: File): Result<BackendUploadResponse> =
        withContext(Dispatchers.IO) {
            runCatching {
                val boundary = "----CallReminderBoundary${System.currentTimeMillis()}"
                val url = URL(normalizeUrl(baseUrl, "/audio/upload"))
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 8000
                    readTimeout = 15000
                    doInput = true
                    doOutput = true
                    useCaches = false
                    setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
                }

                DataOutputStream(conn.outputStream).use { out ->
                    out.writeBytes("--$boundary\r\n")
                    out.writeBytes("Content-Disposition: form-data; name=\"audio\"; filename=\"${file.name}\"\r\n")
                    out.writeBytes("Content-Type: audio/wav\r\n\r\n")
                    BufferedInputStream(FileInputStream(file)).use { input ->
                        input.copyTo(out)
                    }
                    out.writeBytes("\r\n--$boundary--\r\n")
                    out.flush()
                }

                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val responseText = stream?.bufferedReader()?.use { it.readText() } ?: ""
                if (code !in 200..299) {
                    throw IllegalStateException("Upload failed (HTTP $code): $responseText")
                }
                json.decodeFromString<BackendUploadResponse>(responseText)
            }
        }

    private fun requestJson(method: String, urlString: String, jsonBody: String?): String {
        val url = URL(urlString)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 6000
            readTimeout = 10000
            setRequestProperty("Accept", "application/json")
            if (jsonBody != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
        }

        if (jsonBody != null) {
            conn.outputStream.use { it.write(jsonBody.toByteArray(Charsets.UTF_8)) }
        }

        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val responseText = stream?.bufferedReader()?.use { it.readText() } ?: ""
        if (code !in 200..299) {
            throw IllegalStateException("HTTP $code from $urlString: $responseText")
        }
        return responseText
    }
}
