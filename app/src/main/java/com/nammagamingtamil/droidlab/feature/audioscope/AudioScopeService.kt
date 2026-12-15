package com.nammagamingtamil.droidlab.feature.audioscope

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.app.LabApplication
import com.nammagamingtamil.droidlab.app.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

internal class AudioScopeService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val app get() = application as LabApplication
    private val runtime get() = app.audioScope
    private lateinit var controller: AudioScopeController
    private var foregroundStarted = false
    private var notificationJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        controller = AudioScopeController(app, runtime, scope, ::finishSession)
        runtime.controller = controller
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == DISCONNECT) {
            controller.disconnect()
            return START_NOT_STICKY
        }
        val deviceId = intent?.getStringExtra(DEVICE)
        if (deviceId == null || app.needsAudioBluetoothPermission()) {
            finishSession()
            return START_NOT_STICKY
        }
        if (!foregroundStarted && !enterForeground()) {
            finishSession()
            return START_NOT_STICKY
        }
        runtime.controller = controller
        controller.start()
        controller.connect(deviceId)
        return START_NOT_STICKY
    }

    private fun enterForeground(): Boolean {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.as_service_channel),
            NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
        try {
            startForeground(NOTIFICATION, notification(null, AudioLink.Connecting), ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        } catch (_: SecurityException) {
            return false
        } catch (_: IllegalStateException) {
            return false
        }
        foregroundStarted = true
        notificationJob?.cancel()
        notificationJob = scope.launch {
            runtime.state.map { it.selected?.name to it.status }.distinctUntilChanged().collect { (name, status) ->
                if (foregroundStarted) manager.notify(NOTIFICATION, notification(name, status))
            }
        }
        return true
    }

    private fun notification(name: String?, status: AudioLink): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val disconnect = PendingIntent.getService(this, 1,
            Intent(this, AudioScopeService::class.java).setAction(DISCONNECT), PendingIntent.FLAG_IMMUTABLE)
        val device = name?.takeIf(String::isNotBlank) ?: getString(R.string.audioscope)
        val message = if (status == AudioLink.Ready) R.string.as_service_ready else R.string.as_service_connecting
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.lab_mark)
            .setContentTitle(device)
            .setContentText(getString(message))
            .setContentIntent(open)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .addAction(0, getString(R.string.as_disconnect), disconnect)
            .build()
    }

    private fun finishSession() {
        foregroundStarted = false
        notificationJob?.cancel()
        notificationJob = null
        if (runtime.controller === controller) runtime.controller = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        if (runtime.controller === controller) runtime.controller = null
        controller.stop()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "audioscope_controls"
        private const val NOTIFICATION = 517
        private const val DISCONNECT = "com.nammagamingtamil.droidlab.audioscope.DISCONNECT"
        private const val DEVICE = "control_device"

        fun connect(context: Context, address: String) {
            ContextCompat.startForegroundService(context,
                Intent(context, AudioScopeService::class.java).putExtra(DEVICE, address))
        }
    }
}
