package com.psych.spotifywatchdog

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.view.KeyEvent

class SpotifyNotificationListener : NotificationListenerService() {

    companion object {
        private val SPOTIFY_PACKAGES = setOf("com.spotify.music", "com.spotify.lite")

        fun isNotificationAccessGranted(context: Context): Boolean {
            val enabledListeners = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val componentName = ComponentName(context, SpotifyNotificationListener::class.java)
            return enabledListeners.contains(componentName.flattenToString())
        }

        fun getSpotifyController(context: Context): MediaController? {
            if (!isNotificationAccessGranted(context)) return null
            val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val component = ComponentName(context, SpotifyNotificationListener::class.java)
            return try {
                manager.getActiveSessions(component)
                    .firstOrNull { it.packageName in SPOTIFY_PACKAGES }
            } catch (_: SecurityException) {
                null
            }
        }

        fun isSpotifyPlaying(context: Context): Boolean {
            val controller = getSpotifyController(context)
            val state = controller?.playbackState?.state
            if (state == PlaybackState.STATE_PLAYING ||
                state == PlaybackState.STATE_BUFFERING ||
                state == PlaybackState.STATE_CONNECTING
            ) {
                return true
            }
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            return controller != null && audioManager.isMusicActive && state == null
        }

        fun resumeSpotify(context: Context): Boolean {
            val controller = getSpotifyController(context) ?: return false
            controller.transportControls.play()
            return true
        }

        fun dispatchMediaPlayKey(context: Context) {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val now = SystemClock.uptimeMillis()
            val down = KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY, 0)
            val up = KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY, 0)
            audioManager.dispatchMediaKeyEvent(down)
            audioManager.dispatchMediaKeyEvent(up)
        }

        fun launchSpotifyPlaylist(context: Context, uriString: String): Boolean {
            val targetPackage = findInstalledSpotifyPackage(context)
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uriString)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (targetPackage != null) {
                    setPackage(targetPackage)
                }
            }
            return try {
                context.startActivity(intent)
                true
            } catch (_: Exception) {
                false
            }
        }

        private fun findInstalledSpotifyPackage(context: Context): String? {
            val pm = context.packageManager
            for (pkg in SPOTIFY_PACKAGES) {
                try {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                    return pkg
                } catch (_: Exception) {
                    // Try legacy API or next package
                    try {
                        @Suppress("DEPRECATION")
                        pm.getPackageInfo(pkg, 0)
                        return pkg
                    } catch (_: Exception) {
                    }
                }
            }
            return null
        }
    }
}
