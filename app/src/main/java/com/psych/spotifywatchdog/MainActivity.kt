package com.psych.spotifywatchdog

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.psych.spotifywatchdog.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private val statusReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            refreshUi()
        }
    }

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            refreshUi()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.etPlaylistLink.setText(Prefs.getPlaylistUri(this))
        binding.etInterval.setText(Prefs.getIntervalSeconds(this).toString())

        binding.btnSave.setOnClickListener {
            saveInputs()
            Toast.makeText(this, "Saved genre playlist & interval", Toast.LENGTH_SHORT).show()
        }

        binding.btnTestLaunch.setOnClickListener {
            saveInputs()
            val uri = Prefs.getPlaylistUri(this)
            val launched = SpotifyNotificationListener.launchSpotifyPlaylist(this, uri)
            if (!launched) {
                Toast.makeText(this, "Spotify app not found", Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnNotificationAccess.setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }

        binding.btnBatteryOpt.setOnClickListener {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        }

        binding.btnToggleWatchdog.setOnClickListener {
            saveInputs()
            if (Prefs.isWatchdogEnabled(this)) {
                WatchdogService.stop(this)
            } else {
                requestNotificationPermissionIfNeeded()
                WatchdogService.start(this)
            }
            refreshUi()
        }

        refreshUi()
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter(WatchdogService.ACTION_STATUS_UPDATED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(statusReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(statusReceiver, filter)
        }
        refreshUi()
    }

    override fun onStop() {
        unregisterReceiver(statusReceiver)
        super.onStop()
    }

    private fun saveInputs() {
        val rawLink = binding.etPlaylistLink.text?.toString().orEmpty()
        val normalized = Prefs.setPlaylistUri(this, rawLink)
        binding.etPlaylistLink.setText(normalized)

        val interval = binding.etInterval.text?.toString()?.toIntOrNull()
            ?: Prefs.DEFAULT_INTERVAL_SECONDS
        Prefs.setIntervalSeconds(this, interval)
        binding.etInterval.setText(Prefs.getIntervalSeconds(this).toString())
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun isIgnoringBatteryOptimizations(): Boolean {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(packageName)
    }

    private fun refreshUi() {
        val notifGranted = SpotifyNotificationListener.isNotificationAccessGranted(this)
        binding.tvNotificationAccess.text = if (notifGranted) {
            "Notification Access: Granted"
        } else {
            "Notification Access: Required (tap below)"
        }

        val batteryExempt = isIgnoringBatteryOptimizations()
        binding.tvBatteryOpt.text = if (batteryExempt) {
            "Battery Optimization: Unrestricted"
        } else {
            "Battery Optimization: Restricted (tap below)"
        }

        val enabled = Prefs.isWatchdogEnabled(this)
        binding.tvStatus.text = "Status: ${Prefs.getLastStatus(this)}"
        binding.btnToggleWatchdog.text = if (enabled) {
            "Stop Watchdog"
        } else {
            "Start 24/7 Watchdog"
        }
    }
}
