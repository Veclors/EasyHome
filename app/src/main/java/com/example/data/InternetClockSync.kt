package com.example.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.runtime.Immutable
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import java.util.TimeZone

enum class ClockSyncStatus {
    DISABLED,
    NOT_SYNCED,
    SYNCING,
    SYNCED,
    NEEDS_RESYNC_AFTER_REBOOT,
    OFFLINE,
}

@Immutable
data class InternetClockState(
    val enabled: Boolean = true,
    val status: ClockSyncStatus = ClockSyncStatus.NOT_SYNCED,
    val syncedEpochMs: Long = 0L,
    val syncedElapsedMs: Long = 0L,
    val savedBootCount: Int = -1,
    val lastKnownEpochMs: Long = 0L,
    val lastSyncWallMs: Long = 0L,
    val timeZoneId: String = "",
) {
    val hasValidSyncForCurrentBoot: Boolean
        get() = syncedEpochMs > 0L && status != ClockSyncStatus.NEEDS_RESYNC_AFTER_REBOOT

    fun resolveTimeZone(): TimeZone =
        if (timeZoneId.isBlank()) TimeZone.getDefault() else TimeZone.getTimeZone(timeZoneId)

    /**
     * Computes the best accurate epoch milliseconds to display right now.
     * - When synced on the current boot, uses monotonic elapsedRealtime() so it never drifts
     *   or breaks even if the phone's system clock is wrong.
     * - After a restart while offline, never shows a date older than lastKnownEpochMs (prevents
     *   RTC reset to 1970/2020 from confusing the user).
     */
    fun computeDisplayTimeMillis(
        currentBootCount: Int,
        nowElapsedMs: Long = SystemClock.elapsedRealtime(),
        nowWallMs: Long = System.currentTimeMillis(),
    ): Long {
        if (!enabled) return nowWallMs

        val sameBoot = if (savedBootCount >= 0 && currentBootCount >= 0) {
            savedBootCount == currentBootCount
        } else {
            syncedElapsedMs > 0L && nowElapsedMs >= syncedElapsedMs
        }

        if (syncedEpochMs > 0L && sameBoot && nowElapsedMs >= syncedElapsedMs) {
            return syncedEpochMs + (nowElapsedMs - syncedElapsedMs)
        }

        // Phone restarted before internet time re-synced: protect against RTC resetting backward.
        return if (lastKnownEpochMs > 0L && nowWallMs < lastKnownEpochMs) {
            lastKnownEpochMs
        } else {
            nowWallMs
        }
    }

    fun isSameBoot(currentBootCount: Int, nowElapsedMs: Long = SystemClock.elapsedRealtime()): Boolean =
        when {
            syncedEpochMs <= 0L -> false
            savedBootCount >= 0 && currentBootCount >= 0 -> savedBootCount == currentBootCount
            else -> nowElapsedMs >= syncedElapsedMs
        }
}

/**
 * Ultra-lightweight, zero-dependency internet clock synchronizer.
 * Primary: RFC 4330 SNTP over UDP port 123 (only 96 bytes total round-trip!).
 * Fallback: HTTP HEAD Date header over HTTPS (0-byte body) if a firewall blocks UDP 123.
 */
class InternetClockSync(context: Context) {

    private val appContext: Context = context.applicationContext

    fun getCurrentBootCount(): Int = runCatching {
        Settings.Global.getInt(appContext.contentResolver, Settings.Global.BOOT_COUNT, -1)
    }.getOrDefault(-1)

    fun hasInternetConnection(): Boolean {
        val cm = appContext.getSystemService(ConnectivityManager::class.java) ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    data class SyncResult(
        val epochMs: Long,
        val elapsedMs: Long,
        val bootCount: Int,
    )

    fun fetchAccurateTime(): SyncResult? {
        for (host in NTP_SERVERS) {
            val epoch = querySntp(host)
            if (epoch != null && isReasonableEpoch(epoch)) {
                return SyncResult(
                    epochMs = epoch,
                    elapsedMs = SystemClock.elapsedRealtime(),
                    bootCount = getCurrentBootCount(),
                )
            }
        }
        // Fallback when carrier/Wi-Fi blocks UDP port 123.
        for (url in HTTPS_FALLBACK_URLS) {
            val epoch = queryHttpsDateHeader(url)
            if (epoch != null && isReasonableEpoch(epoch)) {
                return SyncResult(
                    epochMs = epoch,
                    elapsedMs = SystemClock.elapsedRealtime(),
                    bootCount = getCurrentBootCount(),
                )
            }
        }
        return null
    }

    private fun querySntp(host: String): Long? = runCatching {
        val address = InetAddress.getByName(host)
        val buffer = ByteArray(SNTP_PACKET_SIZE)
        // LI = 0 (no warning), VN = 3 (IPv4/IPv6 SNTP), Mode = 3 (Client)
        buffer[0] = 0x1B

        DatagramSocket().use { socket ->
            socket.soTimeout = TIMEOUT_MS
            val startElapsed = SystemClock.elapsedRealtime()
            socket.send(DatagramPacket(buffer, buffer.size, address, SNTP_PORT))
            val response = DatagramPacket(buffer, buffer.size)
            socket.receive(response)
            val rttMs = (SystemClock.elapsedRealtime() - startElapsed).coerceAtLeast(0L)

            val seconds = readUnsignedInt(buffer, TRANSMIT_TIME_OFFSET)
            val fraction = readUnsignedInt(buffer, TRANSMIT_TIME_OFFSET + 4)
            if (seconds == 0L) return null

            val unixSeconds = seconds - NTP_TO_UNIX_EPOCH_SECONDS
            val fractionMs = (fraction * 1000L) ushr 32
            (unixSeconds * 1000L) + fractionMs + (rttMs / 2L)
        }
    }.getOrNull()

    private fun queryHttpsDateHeader(urlString: String): Long? = runCatching {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "HEAD"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            instanceFollowRedirects = false
            useCaches = false
        }
        try {
            val startElapsed = SystemClock.elapsedRealtime()
            conn.connect()
            val rttMs = (SystemClock.elapsedRealtime() - startElapsed).coerceAtLeast(0L)
            val serverDateMs = conn.date
            if (serverDateMs <= 0L) null else serverDateMs + (rttMs / 2L)
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun readUnsignedInt(bytes: ByteArray, offset: Int): Long =
        ((bytes[offset].toLong() and 0xFFL) shl 24) or
            ((bytes[offset + 1].toLong() and 0xFFL) shl 16) or
            ((bytes[offset + 2].toLong() and 0xFFL) shl 8) or
            (bytes[offset + 3].toLong() and 0xFFL)

    private fun isReasonableEpoch(epochMs: Long): Boolean =
        epochMs in MIN_VALID_EPOCH_MS..MAX_VALID_EPOCH_MS

    companion object {
        private const val SNTP_PORT = 123
        private const val SNTP_PACKET_SIZE = 48
        private const val TRANSMIT_TIME_OFFSET = 40
        private const val NTP_TO_UNIX_EPOCH_SECONDS = 2_208_988_800L
        private const val TIMEOUT_MS = 3500
        // 2024-01-01T00:00:00Z .. 2100-01-01T00:00:00Z
        private const val MIN_VALID_EPOCH_MS = 1_704_067_200_000L
        private const val MAX_VALID_EPOCH_MS = 4_102_444_800_000L

        const val RESYNC_INTERVAL_MS = 6L * 60L * 60L * 1000L // 6 hours

        private val NTP_SERVERS = listOf(
            "time.google.com",
            "time.cloudflare.com",
            "pool.ntp.org",
        )
        private val HTTPS_FALLBACK_URLS = listOf(
            "https://www.google.com/generate_204",
            "https://cloudflare.com",
        )
    }
}
