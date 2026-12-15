package com.alots.liveops.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.Inet4Address
import java.util.concurrent.TimeUnit

/**
 * Busca el panel Live-Ops (server.js) en la red Wi-Fi del teléfono: prueba GET /health en el puerto 3080 de
 * cada dirección de la subred /24 y se queda con las que responden como el panel.
 */
object LanDiscovery {

    /** IPv4 del teléfono en la red Wi-Fi/Ethernet actual, o null si no está en una red local. */
    fun localIpv4(context: Context): Inet4Address? {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return null
        val net = cm.activeNetwork ?: return null
        val caps = cm.getNetworkCapabilities(net) ?: return null
        val local = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        if (!local) return null
        return cm.getLinkProperties(net)?.linkAddresses
            ?.map { it.address }
            ?.filterIsInstance<Inet4Address>()
            ?.firstOrNull { it.isSiteLocalAddress }
    }

    suspend fun find(context: Context, port: Int): List<String> = withContext(Dispatchers.IO) {
        val ip = localIpv4(context) ?: return@withContext emptyList()
        val b = ip.address
        val prefix = "${b[0].toInt() and 0xff}.${b[1].toInt() and 0xff}.${b[2].toInt() and 0xff}."
        val http = OkHttpClient.Builder()
            .connectTimeout(700, TimeUnit.MILLISECONDS)
            .readTimeout(1200, TimeUnit.MILLISECONDS)
            .followRedirects(false)
            .build()
        val gate = Semaphore(48)
        coroutineScope {
            (1..254).map { last ->
                async {
                    gate.withPermit {
                        val base = "http://$prefix$last:$port"
                        runCatching {
                            http.newCall(Request.Builder().url("$base/health").build()).execute().use { r ->
                                val j = JSONObject(r.body?.string().orEmpty())
                                // Firma del /health de server.js
                                if (r.isSuccessful && j.has("hasPassword") && j.has("githubRepo")) base else null
                            }
                        }.getOrNull()
                    }
                }
            }.awaitAll().filterNotNull()
        }
    }
}
