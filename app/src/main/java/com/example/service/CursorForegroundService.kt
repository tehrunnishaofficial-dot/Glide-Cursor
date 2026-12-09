package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.CursorCommand
import com.example.data.CursorPreferencesRepository
import com.example.data.CursorRuntimeState
import com.example.data.PermissionChecker
import com.example.model.CursorMode
import com.example.model.CursorSettings
import com.example.overlay.CursorOverlayController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Persistent foreground service keeping the floating laptop mouse cursor continuously active
 * until the user explicitly turns it off or powers down the phone.
 */
class CursorForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var settingsJob: Job? = null
    private var fallbackOverlay: CursorOverlayController? = null

    override fun onCreate() {
        super.onCreate()
        activeInstance = this
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                CursorPreferencesRepository.getInstance(this).update {
                    it.copy(isCursorEnabled = false, isTouchPaused = false)
                }
                stopEverything()
                return START_NOT_STICKY
            }

            ACTION_TOGGLE_PAD -> {
                val repo = CursorPreferencesRepository.getInstance(this)
                if (repo.settingsFlow.value.mode == CursorMode.FULL_SCREEN) {
                    CursorRuntimeState.sendCommand(CursorCommand.ToggleTouchPaused)
                } else {
                    CursorRuntimeState.sendCommand(CursorCommand.TogglePadMinimized)
                }
                updateNotification(repo.settingsFlow.value)
                return START_STICKY
            }
        }

        val repo = CursorPreferencesRepository.getInstance(this)
        val settings = repo.settingsFlow.value

        startForegroundSafely(buildNotification(settings))

        if (!settings.isCursorEnabled) {
            repo.update { it.copy(isCursorEnabled = true, isTouchPaused = false) }
        }

        attachPreferredOverlay()

        if (settingsJob == null) {
            settingsJob = serviceScope.launch {
                repo.settingsFlow.collect { updated ->
                    if (!updated.isCursorEnabled) {
                        stopEverything()
                    } else {
                        updateNotification(updated)
                        CursorTileService.requestListeningState(this@CursorForegroundService)
                    }
                }
            }
        }

        CursorTileService.requestListeningState(this)
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        fallbackOverlay?.onConfigurationChanged()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        settingsJob?.cancel()
        settingsJob = null
        fallbackOverlay?.destroy()
        fallbackOverlay = null
        if (activeInstance === this) {
            activeInstance = null
        }
        CursorTileService.requestListeningState(this)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun attachPreferredOverlay() {
        val accService = CursorAccessibilityService.instance
        if (accService != null) {
            fallbackOverlay?.detach()
            accService.ensureOverlayAttached()
        } else if (PermissionChecker.canDrawOverlays(this)) {
            if (fallbackOverlay == null) {
                fallbackOverlay = CursorOverlayController(
                    context = this,
                    useAccessibilityOverlay = false
                )
            }
            fallbackOverlay?.attach()
        }
    }

    private fun stopEverything() {
        CursorAccessibilityService.instance?.detachOverlay()
        fallbackOverlay?.detach()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startForegroundSafely(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(settings: CursorSettings) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(settings))
    }

    private fun buildNotification(settings: CursorSettings): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, CursorForegroundService::class.java).setAction(ACTION_TOGGLE_PAD),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, CursorForegroundService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val isFullScreen = settings.mode == CursorMode.FULL_SCREEN
        val isPausedOrMin = if (isFullScreen) settings.isTouchPaused else settings.isPadMinimized

        val title = getString(
            when {
                isFullScreen && settings.isTouchPaused -> R.string.notif_title_touch_paused
                isFullScreen -> R.string.notif_title_active
                settings.isPadMinimized -> R.string.notif_title_paused
                else -> R.string.notif_title_active
            }
        )
        val text = getString(
            if (isFullScreen && !settings.isTouchPaused) {
                R.string.notif_text_fullscreen
            } else if (isPausedOrMin) {
                R.string.notif_text_paused
            } else {
                R.string.notif_text_active
            }
        )
        val toggleLabel = getString(
            when {
                isFullScreen && settings.isTouchPaused -> R.string.notif_action_resume
                isFullScreen -> R.string.notif_action_pause
                else -> R.string.notif_action_toggle_pad
            }
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_cursor_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, toggleLabel, toggleIntent)
            .addAction(0, getString(R.string.notif_action_turn_off), stopIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_desc)
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val CHANNEL_ID = "glide_cursor_active_channel"
        private const val NOTIFICATION_ID = 4092

        const val ACTION_START = "com.example.action.START_CURSOR"
        const val ACTION_STOP = "com.example.action.STOP_CURSOR"
        const val ACTION_TOGGLE_PAD = "com.example.action.TOGGLE_PAD"

        @Volatile
        private var activeInstance: CursorForegroundService? = null

        fun start(context: Context) {
            val appCtx = context.applicationContext
            CursorPreferencesRepository.getInstance(appCtx).update {
                it.copy(isCursorEnabled = true, isTouchPaused = false)
            }
            val intent = Intent(appCtx, CursorForegroundService::class.java).setAction(ACTION_START)
            runCatching {
                ContextCompat.startForegroundService(appCtx, intent)
            }.onFailure {
                CursorAccessibilityService.instance?.ensureOverlayAttached()
            }
        }

        fun stop(context: Context) {
            val appCtx = context.applicationContext
            CursorPreferencesRepository.getInstance(appCtx).update {
                it.copy(isCursorEnabled = false, isTouchPaused = false)
            }
            CursorAccessibilityService.instance?.detachOverlay()
            val intent = Intent(appCtx, CursorForegroundService::class.java).setAction(ACTION_STOP)
            runCatching { appCtx.stopService(intent) }
        }

        fun releaseFallbackOverlay() {
            activeInstance?.fallbackOverlay?.detach()
        }

        fun syncFallbackOverlayIfNeeded() {
            activeInstance?.attachPreferredOverlay()
        }
    }
}
