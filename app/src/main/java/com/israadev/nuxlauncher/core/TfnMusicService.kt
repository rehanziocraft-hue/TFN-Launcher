package com.israadev.nuxlauncher.core

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.IBinder
import com.israadev.nuxlauncher.MainActivity
import java.util.Locale

/**
 * Pemutar musik lokal TFN Launcher.
 *
 * Letakkan file .mp3/.m4a di app/src/main/assets/music/.
 * Perintah dapat dikirim melalui intent action yang tersedia di companion object.
 */
class TfnMusicService : Service() {

    companion object {
        const val ACTION_PLAY = "com.israadev.nuxlauncher.music.PLAY"
        const val ACTION_PAUSE = "com.israadev.nuxlauncher.music.PAUSE"
        const val ACTION_TOGGLE = "com.israadev.nuxlauncher.music.TOGGLE"
        const val ACTION_NEXT = "com.israadev.nuxlauncher.music.NEXT"
        const val ACTION_PREVIOUS = "com.israadev.nuxlauncher.music.PREVIOUS"
        const val ACTION_STOP = "com.israadev.nuxlauncher.music.STOP"
        const val EXTRA_TRACK_INDEX = "track_index"

        private const val CHANNEL_ID = "tfn_music"
        private const val NOTIFICATION_ID = 4201
        private const val ASSET_FOLDER = "music"
        private val SUPPORTED_EXTENSIONS = setOf("mp3", "m4a", "ogg", "wav", "flac")
    }

    private var player: MediaPlayer? = null
    private var tracks: List<String> = emptyList()
    private var currentIndex = -1
    private var isPrepared = false

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        tracks = loadTracks()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action ?: ACTION_PLAY) {
            ACTION_PLAY -> {
                val requested = intent?.getIntExtra(EXTRA_TRACK_INDEX, currentIndex.takeIf { it >= 0 } ?: 0) ?: 0
                if (tracks.isEmpty()) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                playTrack(requested.coerceIn(0, tracks.lastIndex))
            }
            ACTION_PAUSE -> pausePlayback()
            ACTION_TOGGLE -> if (player?.isPlaying == true) pausePlayback() else {
                if (currentIndex >= 0) resumePlayback() else if (tracks.isNotEmpty()) playTrack(0)
            }
            ACTION_NEXT -> if (tracks.isNotEmpty()) playTrack((currentIndex + 1).mod(tracks.size))
            ACTION_PREVIOUS -> if (tracks.isNotEmpty()) playTrack(if (currentIndex <= 0) tracks.lastIndex else currentIndex - 1)
            ACTION_STOP -> {
                releasePlayer()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun loadTracks(): List<String> = try {
        assets.list(ASSET_FOLDER)
            .orEmpty()
            .filter { name ->
                val extension = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                extension in SUPPORTED_EXTENSIONS
            }
            .sortedBy { it.lowercase(Locale.ROOT) }
    } catch (_: Exception) {
        emptyList()
    }

    private fun playTrack(index: Int) {
        if (tracks.isEmpty()) return
        val safeIndex = index.coerceIn(0, tracks.lastIndex)
        releasePlayer()
        currentIndex = safeIndex
        try {
            val descriptor = assets.openFd("$ASSET_FOLDER/${tracks[currentIndex]}")
            val next = MediaPlayer()
            next.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            next.setDataSource(descriptor.fileDescriptor, descriptor.startOffset, descriptor.length)
            descriptor.close()
            next.setOnCompletionListener {
                if (tracks.isNotEmpty()) playTrack((currentIndex + 1).mod(tracks.size))
            }
            next.setOnErrorListener { _, _, _ ->
                releasePlayer()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                true
            }
            next.prepare()
            next.start()
            player = next
            isPrepared = true
            startAsForeground()
            updateNotification()
        } catch (_: Exception) {
            releasePlayer()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun pausePlayback() {
        val active = player ?: return
        if (isPrepared && active.isPlaying) active.pause()
        updateNotification()
    }

    private fun resumePlayback() {
        val active = player
        if (active != null && isPrepared) {
            if (!active.isPlaying) active.start()
            startAsForeground()
            updateNotification()
        } else if (tracks.isNotEmpty()) {
            playTrack(currentIndex.coerceAtLeast(0))
        }
    }

    private fun releasePlayer() {
        isPrepared = false
        player?.setOnCompletionListener(null)
        player?.setOnErrorListener(null)
        try { player?.stop() } catch (_: Exception) {}
        player?.release()
        player = null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "TFN Music",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Kontrol pemutar musik TFN Launcher"
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun startAsForeground() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification() {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val title = tracks.getOrNull(currentIndex) ?: "TFN Music"
        val playing = player?.isPlaying == true
        val openIntent = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val previous = servicePendingIntent(ACTION_PREVIOUS, 2)
        val toggle = servicePendingIntent(ACTION_TOGGLE, 3)
        val next = servicePendingIntent(ACTION_NEXT, 4)
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("TFN Music")
            .setContentText(title)
            .setContentIntent(openIntent)
            .setOnlyAlertOnce(true)
            .setOngoing(playing)
            .addAction(Notification.Action.Builder(android.R.drawable.ic_media_previous, "Sebelumnya", previous).build())
            .addAction(
                Notification.Action.Builder(
                    if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                    if (playing) "Jeda" else "Putar",
                    toggle
                ).build()
            )
            .addAction(Notification.Action.Builder(android.R.drawable.ic_media_next, "Berikutnya", next).build())
            .build()
    }

    private fun servicePendingIntent(action: String, requestCode: Int): PendingIntent {
        val command = Intent(this, TfnMusicService::class.java).setAction(action)
        return PendingIntent.getService(
            this,
            requestCode,
            command,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    override fun onDestroy() {
        releasePlayer()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
