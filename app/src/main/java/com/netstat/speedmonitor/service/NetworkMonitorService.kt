package com.netstat.speedmonitor.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.TrafficStats
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.netstat.speedmonitor.R
import com.netstat.speedmonitor.ui.MainActivity

class NetworkMonitorService : Service() {

    companion object {
        const val CHANNEL_ID = "network_speed_channel"
        const val NOTIFICATION_ID = 1
        const val ACTION_SPEED_UPDATE = "com.netstat.speedmonitor.SPEED_UPDATE"
        const val EXTRA_DOWNLOAD_SPEED = "download_speed"
        const val EXTRA_UPLOAD_SPEED = "upload_speed"

        fun start(context: Context) {
            val intent = Intent(context, NetworkMonitorService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, NetworkMonitorService::class.java))
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var lastRxBytes = 0L
    private var lastTxBytes = 0L
    private var lastTime = 0L

    private lateinit var floatingOverlay: FloatingSpeedOverlay

    private val updateRunnable =
            object : Runnable {
                override fun run() {
                    updateSpeeds()
                    val interval = androidx.preference.PreferenceManager.getDefaultSharedPreferences(this@NetworkMonitorService)
                        .getInt("floating_update_interval", 1000).coerceIn(500, 5000)
                    handler.postDelayed(this, interval.toLong())
                }
            }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        floatingOverlay = FloatingSpeedOverlay(this)
        lastRxBytes = TrafficStats.getTotalRxBytes()
        lastTxBytes = TrafficStats.getTotalTxBytes()
        lastTime = SystemClock.elapsedRealtime()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, createNotification())
        // A service may receive repeated start commands; keep only one sampling loop.
        handler.removeCallbacks(updateRunnable)
        handler.post(updateRunnable)
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(updateRunnable)
        if (::floatingOverlay.isInitialized) floatingOverlay.remove()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)

        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_description)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    private fun currentNetworkIsWifi(): Boolean? {
        val connectivity = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivity.activeNetwork ?: return null
        val capabilities = connectivity.getNetworkCapabilities(network) ?: return null
        return when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> true
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> false
            else -> null
        }
    }

    private fun updateSpeeds() {
        val currentRxBytes = TrafficStats.getTotalRxBytes()
        val currentTxBytes = TrafficStats.getTotalTxBytes()
        val currentTime = SystemClock.elapsedRealtime()

        val timeDiff = (currentTime - lastTime) / 1000.0
        if (timeDiff > 0) {
            val prefs = androidx.preference.PreferenceManager.getDefaultSharedPreferences(this)
            val minimumBytesPerSecond = (prefs.getString("speed_min_bytes_per_second", "0") ?: "0")
                .toLongOrNull()?.coerceAtLeast(0L)?.toDouble() ?: 0.0
            val rxDelta = currentRxBytes - lastRxBytes
            val txDelta = currentTxBytes - lastTxBytes
            val rawDownloadSpeed = if (rxDelta >= 0) rxDelta / timeDiff else 0.0
            val rawUploadSpeed = if (txDelta >= 0) txDelta / timeDiff else 0.0
            val downloadVisible = rawDownloadSpeed >= minimumBytesPerSecond
            val uploadVisible = rawUploadSpeed >= minimumBytesPerSecond
            val downloadSpeed = if (downloadVisible) rawDownloadSpeed else 0.0
            val uploadSpeed = if (uploadVisible) rawUploadSpeed else 0.0

            // Keep sampling traffic so the threshold can be detected, but suppress
            // the corresponding overlay label and UI value while it is below the limit.
            val overlayEnabled = prefs.getBoolean("floating_overlay_enabled", false)
            val networkType = if (overlayEnabled) currentNetworkIsWifi() else null
            floatingOverlay.update(rawDownloadSpeed, rawUploadSpeed, minimumBytesPerSecond, networkType)
            // Broadcast speed update to MainActivity
            val updateIntent =
                    Intent(ACTION_SPEED_UPDATE).apply {
                        putExtra(EXTRA_DOWNLOAD_SPEED, downloadSpeed)
                        putExtra(EXTRA_UPLOAD_SPEED, uploadSpeed)
                        putExtra("download_visible", downloadVisible)
                        putExtra("upload_visible", uploadVisible)
                    }
            LocalBroadcastManager.getInstance(this).sendBroadcast(updateIntent)
        }

        lastRxBytes = currentRxBytes
        lastTxBytes = currentTxBytes
        lastTime = currentTime
    }

    private fun createNotification(): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_nmsm)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_channel_description))
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }
}
