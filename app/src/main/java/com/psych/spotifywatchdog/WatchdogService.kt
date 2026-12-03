package com.psych.spotifywatchdog

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat

class WatchdogService : Service() {

    companion object {
        private const val CHANNEL_ID = "spotify_watchdog_channel"
        private const val NOTIFICATION_ID = 1001
        private const val LAUNCH_COOLDOWN_MS = 35_000L

        const val ACTION_STATUS_UPDATED = "com.psych.spotifywatchdog.STATUS_UPDATED"

        fun start(context: Context) {
            val intent = Intent(context, WatchdogService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, WatchdogService::class.java))
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var wakeLock: PowerManager.WakeLock? = null
    private var consecutivePausedCount = 0
    private var lastLaunchTimestamp = 0L

    private val checkRunnable = object : Runnable {
        override fun run() {
            performCheck()
            val intervalMs = Prefs.getIntervalSeconds(this@WatchdogService) * 1000L
            handler.postDelayed(this, intervalMs)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        acquireWakeLock()
        startForeground(NOTIFICATION_ID, buildNotification("Monitoring Spotify 24/7..."))
        Prefs.setWatchdogEnabled(this, true)
        updateStatus("Running • Monitoring Spotify")
        handler.post(checkRunnable)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        releaseWakeLock()
        Prefs.setWatchdogEnabled(this, false)
        updateStatus("Stopped")
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun performCheck() {
        if (!SpotifyNotificationListener.isNotificationAccessGranted(this)) {
            updateStatus("Running • Missing Notification Access")
            return
        }

        if (SpotifyNotificationListener.isSpotifyPlaying(this)) {
            consecutivePausedCount = 0
            updateStatus("Running • Spotify is playing")
            return
        }

        consecutivePausedCount++

        // First try resuming existing Spotify session silently
        val resumed = SpotifyNotificationListener.resumeSpotify(this)
        if (resumed && consecutivePausedCount < 2) {
            updateStatus("Running • Resumed Spotify playback")
            return
        }

        // If Spotify has no active session or stayed paused, launch the configured genre playlist
        val now = System.currentTimeMillis()
        if (now - lastLaunchTimestamp >= LAUNCH_COOLDOWN_MS) {
            lastLaunchTimestamp = now
            val playlistUri = Prefs.getPlaylistUri(this)
            val launched = SpotifyNotificationListener.launchSpotifyPlaylist(this, playlistUri)
            handler.postDelayed({
                SpotifyNotificationListener.dispatchMediaPlayKey(this)
            }, 2500L)

            if (launched) {
                updateStatus("Running • Relaunched genre playlist")
            } else {
                updateStatus("Running • Could not open Spotify")
            }
        } else {
            SpotifyNotificationListener.dispatchMediaPlayKey(this)
            updateStatus("Running • Sent media play key")
        }
    }

    private fun updateStatus(status: String) {
        Prefs.setLastStatus(this, status)
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, buildNotification(status))
        sendBroadcast(Intent(ACTION_STATUS_UPDATED).setPackage(packageName))
    }

    private fun buildNotification(contentText: String): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Spotify 24/7 Watchdog")
            .setContentText(contentText)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Spotify Watchdog",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps Spotify playing your chosen genre 24/7"
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun acquireWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SpotifyWatchdog::WakeLock").apply {
            acquire()
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let {
            if (it.isHeld) {
                it.release()
            }
        }
        wakeLock = null
    }
}
