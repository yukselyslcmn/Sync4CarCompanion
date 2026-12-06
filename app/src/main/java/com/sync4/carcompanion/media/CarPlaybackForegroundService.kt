package com.sync4.carcompanion.media

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.sync4.carcompanion.MainActivity
import com.sync4.carcompanion.R
import com.sync4.carcompanion.mirror.CarSurfaceRenderer
import com.sync4.carcompanion.state.CompanionStateRepository

/**
 * Uzun yolculuklarda telefon tuş kilidi kapandığında dahi WebView içindeki YouTube / HTML5
 * medya oynatmasının işletim sistemi tarafından uyutulmasını önleyen [ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK]
 * ön plan servisi. [MediaSession] ve [PowerManager.PARTIAL_WAKE_LOCK] ile sesi korur.
 */
class CarPlaybackForegroundService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null
    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        CompanionStateRepository.init(applicationContext)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopPlaybackProtection()
                return START_NOT_STICKY
            }

            ACTION_TOGGLE_PLAY_PAUSE -> {
                CarSurfaceRenderer.togglePlayPauseOnPhone()
                return START_STICKY
            }

            ACTION_START, null -> {
                ensureNotificationChannel()
                try {
                    ServiceCompat.startForeground(
                        this,
                        NOTIFICATION_ID,
                        buildForegroundNotification(),
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                    )
                } catch (secEx: SecurityException) {
                    Log.e(TAG, "Arka plan medya servisi başlatılamadı", secEx)
                    CompanionStateRepository.setBackgroundPlaybackActive(false)
                    stopSelf()
                    return START_NOT_STICKY
                }

                acquireWakeLock()
                ensureMediaSession()
                CompanionStateRepository.setBackgroundPlaybackActive(true)
                Log.i(TAG, "Arka plan medya oynatma koruması aktif.")
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        releaseResources()
        super.onDestroy()
    }

    private fun stopPlaybackProtection() {
        releaseResources()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun acquireWakeLock() {
        try {
            val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
            val currentLock = wakeLock ?: powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                WAKE_LOCK_TAG
            ).apply {
                setReferenceCounted(false)
                wakeLock = this
            }
            if (!currentLock.isHeld) {
                currentLock.acquire(WAKE_LOCK_TIMEOUT_MS)
            }
        } catch (ex: Exception) {
            Log.w(TAG, "WakeLock alınırken uyarı: ${ex.message}")
        }
    }

    private fun ensureMediaSession() {
        if (mediaSession != null) return
        try {
            val session = MediaSession(this, MEDIA_SESSION_TAG).apply {
                setCallback(object : MediaSession.Callback() {
                    override fun onPlay() {
                        CarSurfaceRenderer.togglePlayPauseOnPhone()
                    }

                    override fun onPause() {
                        CarSurfaceRenderer.togglePlayPauseOnPhone()
                    }
                })
                setPlaybackState(
                    PlaybackState.Builder()
                        .setActions(
                            PlaybackState.ACTION_PLAY or
                                PlaybackState.ACTION_PAUSE or
                                PlaybackState.ACTION_PLAY_PAUSE
                        )
                        .setState(PlaybackState.STATE_PLAYING, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f)
                        .build()
                )
                isActive = true
            }
            mediaSession = session
        } catch (ex: Exception) {
            Log.w(TAG, "MediaSession başlatılırken uyarı: ${ex.message}")
        }
    }

    private fun releaseResources() {
        try {
            wakeLock?.let { lock ->
                if (lock.isHeld) lock.release()
            }
        } catch (ex: Exception) {
            Log.w(TAG, "WakeLock bırakılırken uyarı: ${ex.message}")
        } finally {
            wakeLock = null
        }

        try {
            mediaSession?.isActive = false
            mediaSession?.release()
        } catch (ex: Exception) {
            Log.w(TAG, "MediaSession kapatılırken uyarı: ${ex.message}")
        } finally {
            mediaSession = null
        }

        CompanionStateRepository.setBackgroundPlaybackActive(false)
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.playback_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.playback_channel_desc)
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildForegroundNotification(): Notification {
        val vehicle = CompanionStateRepository.selectedVehicle.value
        val openAppPendingIntent = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val playPausePendingIntent = PendingIntent.getService(
            this,
            11,
            Intent(this, CarPlaybackForegroundService::class.java).apply {
                action = ACTION_TOGGLE_PLAY_PAUSE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopPendingIntent = PendingIntent.getService(
            this,
            12,
            Intent(this, CarPlaybackForegroundService::class.java).apply {
                action = ACTION_STOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_car_notification)
            .setContentTitle(getString(R.string.playback_notif_title, vehicle.shortTitle))
            .setContentText(getString(R.string.playback_notif_text))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openAppPendingIntent)
            .addAction(
                R.drawable.ic_car_notification,
                getString(R.string.playback_notif_play_pause),
                playPausePendingIntent
            )
            .addAction(
                R.drawable.ic_car_notification,
                getString(R.string.mirror_notif_stop),
                stopPendingIntent
            )
            .build()
    }

    companion object {
        private const val TAG = "CarPlaybackService"
        private const val CHANNEL_ID = "car_media_playback_channel"
        private const val NOTIFICATION_ID = 4005
        private const val WAKE_LOCK_TAG = "CarCompanion:PlaybackWakeLock"
        private const val MEDIA_SESSION_TAG = "CarCompanionMediaSession"
        private const val WAKE_LOCK_TIMEOUT_MS = 4 * 60 * 60 * 1000L // 4 saat güvenli yolculuk limiti

        private const val ACTION_START = "com.sync4.carcompanion.media.ACTION_START"
        private const val ACTION_TOGGLE_PLAY_PAUSE = "com.sync4.carcompanion.media.ACTION_TOGGLE_PLAY_PAUSE"
        private const val ACTION_STOP = "com.sync4.carcompanion.media.ACTION_STOP"

        fun start(context: Context) {
            val intent = Intent(context, CarPlaybackForegroundService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, CarPlaybackForegroundService::class.java)
            val wasRunning = context.stopService(intent)
            if (!wasRunning) {
                CompanionStateRepository.setBackgroundPlaybackActive(false)
            }
        }
    }
}
