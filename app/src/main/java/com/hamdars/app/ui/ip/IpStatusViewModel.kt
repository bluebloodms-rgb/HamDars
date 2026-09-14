package com.hamdars.app.ui.ip

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject

/** What the bottom IP pill shows: the public IP + the country its flag. */
data class IpStatus(
    val loading: Boolean = true,
    val ip: String? = null,
    val country: String? = null,
    val countryCode: String? = null,
    val flagEmoji: String? = null,
    /** True when a VPN (e.g. NekoBox / NekoRay) is tunnelling traffic. */
    val viaProxy: Boolean = false,
    /** True after a failed fetch with nothing cached yet. */
    val offline: Boolean = false,
)

/** Shape of the https://ipwho.is/ response — only the fields we read. */
internal data class IpWhoResponse(
    @SerializedName("ip") val ip: String?,
    @SerializedName("success") val success: Boolean?,
    @SerializedName("country") val country: String?,
    @SerializedName("country_code") val countryCode: String?,
    @SerializedName("flag") val flag: Flag?,
) {
    data class Flag(@SerializedName("emoji") val emoji: String?)
}

/**
 * Resolves the device's public IP + country/flag for the bottom bar.
 *
 * The IP is fetched over the device's default network. On Android a proxy like
 * NekoBox/NekoRay connects through [android.net.VpnService], which routes ALL
 * app traffic through the tunnel — so this request automatically returns the
 * proxy's exit IP (and its country/flag) while the proxy is connected, and the
 * direct IP ("no proxy") when it is not. The VPN state is also read directly so
 * the UI can show a small badge. We re-resolve on every VPN on/off transition,
 * periodically, and when the user taps the pill.
 */
@HiltViewModel
class IpStatusViewModel @Inject constructor(
    @ApplicationContext appContext: Context,
) : ViewModel() {

    private val _state = MutableStateFlow(IpStatus())
    val state: StateFlow<IpStatus> = _state.asStateFlow()

    private val gson = Gson()
    private val connectivity: ConnectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private var fetchJob: Job? = null

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = refreshNow()
        override fun onLost(network: Network) = refreshNow()
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) =
            refreshNow()
    }

    init {
        // Fires when the default network changes — most importantly when the
        // VPN comes up/tears down, so the IP badge flips immediately.
        connectivity.registerDefaultNetworkCallback(networkCallback)
        viewModelScope.launch {
            while (isActive) {
                refreshNow()
                delay(REFRESH_INTERVAL_MS)
            }
        }
    }

    /** Re-resolve the IP now (cancels an in-flight request). Also used by the pill's tap handler. */
    fun refreshNow() {
        fetchJob?.cancel()
        fetchJob = viewModelScope.launch {
            val viaVpn = withContext(Dispatchers.IO) { isVpnActive() }
            val info = withContext(Dispatchers.IO) { fetch() }
            _state.value = when {
                info?.ip != null -> IpStatus(
                    loading = false,
                    ip = info.ip,
                    country = info.country,
                    countryCode = info.countryCode,
                    flagEmoji = info.flag?.emoji,
                    viaProxy = viaVpn,
                    offline = false,
                )
                // Failed and never succeeded: report offline rather than a stale empty pill.
                _state.value.ip == null ->
                    IpStatus(loading = false, offline = true, viaProxy = viaVpn)
                // Failed but we have a last-known IP: keep showing it, refresh only the badge.
                else -> _state.value.copy(loading = false, viaProxy = viaVpn)
            }
        }
    }

    private fun isVpnActive(): Boolean =
        connectivity.allNetworks.any { net ->
            connectivity.getNetworkCapabilities(net)
                ?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        }

    private fun fetch(): IpWhoResponse? = try {
        val conn = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
        }
        try {
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            gson.fromJson(body, IpWhoResponse::class.java)
        } finally {
            conn.disconnect()
        }
    } catch (e: Exception) {
        null
    }

    override fun onCleared() {
        connectivity.unregisterNetworkCallback(networkCallback)
        super.onCleared()
    }

    private companion object {
        const val ENDPOINT = "https://ipwho.is/"
        const val TIMEOUT_MS = 8_000
        // Re-resolve even when the network did not change (IP drift, proxy switch).
        const val REFRESH_INTERVAL_MS = 120_000L
    }
}