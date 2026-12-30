package com.example.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.model.ProbeResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLException
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

interface NetworkProbe {
    suspend fun probe(
        targetUrl: String,
        timeoutMs: Int,
        allowSelfSignedTls: Boolean = false
    ): ProbeResult

    fun hasAnyVpnTransport(): Boolean
}

class ReachabilityProbe(context: Context) : NetworkProbe {
    private val connectivityManager =
        context.applicationContext.getSystemService(ConnectivityManager::class.java)

    private val baseClient = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .build()

    private val selfSignedClient by lazy {
        val trustAll = arrayOf<TrustManager>(
            object : X509TrustManager {
                override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
                override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
                override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
            }
        )
        val sslContext = SSLContext.getInstance("TLS").apply {
            init(null, trustAll, SecureRandom())
        }
        baseClient.newBuilder()
            .sslSocketFactory(sslContext.socketFactory, trustAll[0] as X509TrustManager)
            .hostnameVerifier { _, _ -> true }
            .build()
    }

    override suspend fun probe(
        targetUrl: String,
        timeoutMs: Int,
        allowSelfSignedTls: Boolean
    ): ProbeResult = withContext(Dispatchers.IO) {
        val safeTimeout = timeoutMs.coerceIn(500, 10000).toLong()
        val client = (if (allowSelfSignedTls) selfSignedClient else baseClient)
            .newBuilder()
            .connectTimeout(safeTimeout, TimeUnit.MILLISECONDS)
            .readTimeout(safeTimeout, TimeUnit.MILLISECONDS)
            .callTimeout(safeTimeout + 400L, TimeUnit.MILLISECONDS)
            .build()

        val startNanos = System.nanoTime()
        try {
            val headRequest = Request.Builder()
                .url(targetUrl)
                .head()
                .header("Connection", "close")
                .build()

            client.newCall(headRequest).execute().use { response ->
                val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos)
                if (response.code == 405 || response.code == 501) {
                    val getRequest = Request.Builder()
                        .url(targetUrl)
                        .get()
                        .header("Connection", "close")
                        .build()
                    client.newCall(getRequest).execute().use { getResponse ->
                        val getElapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos)
                        return@withContext ProbeResult(
                            reachable = true,
                            latencyMs = getElapsed.coerceAtLeast(1L),
                            httpCode = getResponse.code,
                            method = "GET"
                        )
                    }
                }
                return@withContext ProbeResult(
                    reachable = true,
                    latencyMs = elapsedMs.coerceAtLeast(1L),
                    httpCode = response.code,
                    method = "HEAD"
                )
            }
        } catch (sslEx: SSLException) {
            // Host answered TCP/TLS, indicating we reached it, though cert is untrusted.
            val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos)
            return@withContext ProbeResult(
                reachable = true,
                latencyMs = elapsedMs.coerceAtLeast(1L),
                httpCode = null,
                method = "TLS",
                errorMessage = "Certificate not trusted. Enable 'Allow self-signed HTTPS' in app settings if expected."
            )
        } catch (httpEx: IOException) {
            // Fast fallback TCP probe for devices returning unusual HTTP banners (e.g., routers).
            val tcpResult = probeTcp(targetUrl, safeTimeout.toInt().coerceAtMost(1500))
            if (tcpResult.reachable) {
                return@withContext tcpResult
            }
            return@withContext ProbeResult(
                reachable = false,
                errorMessage = httpEx.localizedMessage ?: "Host did not respond within ${safeTimeout}ms."
            )
        } catch (ex: Exception) {
            return@withContext ProbeResult(
                reachable = false,
                errorMessage = ex.localizedMessage ?: "Unable to probe target URL."
            )
        }
    }

    private fun probeTcp(targetUrl: String, timeoutMs: Int): ProbeResult {
        return runCatching {
            val uri = URI(targetUrl)
            val host = uri.host ?: return ProbeResult(reachable = false)
            val port = when {
                uri.port != -1 -> uri.port
                uri.scheme.equals("https", ignoreCase = true) -> 443
                else -> 80
            }
            val start = System.nanoTime()
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMs)
            }
            val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start)
            ProbeResult(reachable = true, latencyMs = elapsedMs.coerceAtLeast(1L), method = "TCP")
        }.getOrElse {
            ProbeResult(reachable = false, errorMessage = it.localizedMessage)
        }
    }

    @Suppress("DEPRECATION")
    override fun hasAnyVpnTransport(): Boolean {
        val cm = connectivityManager ?: return false
        val activeCaps = cm.activeNetwork?.let { cm.getNetworkCapabilities(it) }
        if (activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true) {
            return true
        }
        return runCatching {
            cm.allNetworks.any { network ->
                cm.getNetworkCapabilities(network)
                    ?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
            }
        }.getOrDefault(false)
    }
}
