package com.netstat.speedmonitor.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.TrafficStats
import android.os.Handler
import android.os.IBinder
import android.os.Looper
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
        private const val ZERO_THRESHOLD = 3 // Show 0 after this many consecutive zero readings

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

    // Hold last non-zero values to prevent jumping to 0
    private var lastNonZeroDownload = 0.0
    private var lastNonZeroUpload = 0.0
    private var downloadZeroCount = 0
    private var uploadZeroCount = 0
    private lateinit var floatingOverlay: FloatingSpeedOverlay

    private val updateRunnable =
            object : Runnable {
                override fun run() {
                    updateSpeeds()
                    val interval = androidx.preference.PreferenceManager.getDefaultSharedPreferences(this@NetworkMonitorService)
                        .getInt("floating_update_interval", 1000).coerceIn(100, 5000)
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
        lastTime = System.currentTimeMillis()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, createNotification())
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

    private fun updateSpeeds() {
        val currentRxBytes = TrafficStats.getTotalRxBytes()
        val currentTxBytes = TrafficStats.getTotalTxBytes()
        val currentTime = System.currentTimeMillis()

        val timeDiff = (currentTime - lastTime) / 1000.0
        if (timeDiff > 0) {
            val rawDownloadSpeed = (currentRxBytes - lastRxBytes) / timeDiff
            val rawUploadSpeed = (currentTxBytes - lastTxBytes) / timeDiff

            // Apply hold-last-value logic to prevent jumping to 0
            val downloadSpeed =
                    if (rawDownloadSpeed > 0) {
                        downloadZeroCount = 0
                        lastNonZeroDownload = rawDownloadSpeed
                        rawDownloadSpeed
                    } else {
                        downloadZeroCount++
                        if (downloadZeroCount >= ZERO_THRESHOLD) 0.0 else lastNonZeroDownload
                    }

            val uploadSpeed =
                    if (rawUploadSpeed > 0) {
                        uploadZeroCount = 0
                        lastNonZeroUpload = rawUploadSpeed
                        rawUploadSpeed
                    } else {
                        uploadZeroCount++
                        if (uploadZeroCount >= ZERO_THRESHOLD) 0.0 else lastNonZeroUpload
                    }

            floatingOverlay.update(downloadSpeed, uploadSpeed)
            // Broadcast speed update to MainActivity
            val updateIntent =
                    Intent(ACTION_SPEED_UPDATE).apply {
                        putExtra(EXTRA_DOWNLOAD_SPEED, downloadSpeed)
                        putExtra(EXTRA_UPLOAD_SPEED, uploadSpeed)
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
