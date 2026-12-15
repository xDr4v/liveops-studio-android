package com.alots.liveops.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class ApiException(val status: Int, message: String, val restart: Boolean = false) : Exception(message)

/**
 * Cliente de la API del LiveOpsDashboard (server.js). El token de sesión vive solo en memoria:
 * se descifra con la huella al desbloquear y se descarta al bloquear.
 */
class ApiClient(baseUrl: String, private val tokenProvider: () -> String?) {

    val baseUrl: String = normalizeBaseUrl(baseUrl)

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS) // Render free tier puede tardar en despertar
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(false)            // nunca reenviar el Bearer a otro host
        .build()

    suspend fun get(path: String, query: Map<String, String> = emptyMap()): JSONObject = call("GET", path, null, query)

    suspend fun post(path: String, body: JSONObject = JSONObject()): JSONObject = call("POST", path, body, emptyMap())

    private suspend fun call(method: String, path: String, body: JSONObject?, query: Map<String, String>): JSONObject =
        withContext(Dispatchers.IO) {
            val url = (baseUrl + path).toHttpUrlOrNull()?.newBuilder()?.apply {
                query.forEach { (k, v) -> addQueryParameter(k, v) }
            }?.build() ?: throw ApiException(0, "Invalid server URL.")

            val builder = Request.Builder().url(url).header("Accept", "application/json")
            tokenProvider()?.let { builder.header("Authorization", "Bearer $it") }
            if (method == "POST") {
                builder.post((body ?: JSONObject()).toString().toRequestBody(JSON))
            } else {
                builder.get()
            }

            try {
                http.newCall(builder.build()).execute().use { resp ->
                    val text = resp.body?.string().orEmpty()
                    val json = runCatching { JSONObject(text) }.getOrNull() ?: JSONObject()
                    if (!resp.isSuccessful) {
                        val msg = json.optString("error").takeIf { it.isNotBlank() } ?: "HTTP ${resp.code}"
                        throw ApiException(resp.code, msg, json.optBoolean("restart"))
                    }
                    json
                }
            } catch (e: IOException) {
                throw ApiException(0, "Can't reach the server: ${e.message ?: "network error"}")
            }
        }

    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()

        /**
         * "192.168.1.20" -> "http://192.168.1.20:3080". El panel corre en un PC de la red local, así que sin
         * esquema se asume http y, sin puerto, el 3080 de server.js.
         */
        fun normalizeBaseUrl(raw: String, defaultPort: Int = 3080): String {
            var u = raw.trim().trimEnd('/')
            if (u.isEmpty()) return u
            if (!u.startsWith("http://") && !u.startsWith("https://")) {
                u = "http://$u"
                val hostPart = u.removePrefix("http://").substringBefore('/')
                if (!hostPart.contains(':')) u = u.replaceFirst(hostPart, "$hostPart:$defaultPort")
            }
            return u
        }
    }
}
