// All rights reserved. See LICENSE.
// Copyright (c) 2026 Ilya-PS Labs (Ilya) — https://ilya-ps.pages.dev
package com.ilyapslabs.nexoweb

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat

/**
 * Foreground Media Service enabling real background video/audio playback
 * with persistent Android notification controls (Open / Toggle Play-Pause / Mute / Stop).
 */
class NexoMediaService : Service() {

    companion object {
        const val CHANNEL_ID = "nexo_media_playback"
        const val NOTIF_ID = 7401
        const val ACTION_START = "com.ilyapslabs.nexoweb.MEDIA_START"
        const val ACTION_STOP = "com.ilyapslabs.nexoweb.MEDIA_STOP"
        const val ACTION_TOGGLE = "com.ilyapslabs.nexoweb.MEDIA_TOGGLE"
        const val ACTION_MUTE = "com.ilyapslabs.nexoweb.MEDIA_MUTE"
        const val EXTRA_TITLE = "title"
        const val EXTRA_HOST = "host"
        const val EXTRA_PLAYING = "playing"

        @Volatile var onMediaAction: ((String) -> Unit)? = null

        fun startOrUpdate(context: Context, title: String, host: String, isPlaying: Boolean) {
            val intent = Intent(context, NexoMediaService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_TITLE, title.ifBlank { "NexoWeb Media" })
                putExtra(EXTRA_HOST, host.ifBlank { "NexoWeb" })
                putExtra(EXTRA_PLAYING, isPlaying)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching { context.startForegroundService(intent) }
            } else {
                runCatching { context.startService(intent) }
            }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, NexoMediaService::class.java)) }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        super.onDestroy()
    }

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "تشغيل الوسائط بالخلفية",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "يتحكم بتشغيل الصوت والفيديو في خلفية NexoWeb"
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(ch)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                onMediaAction?.invoke("stop")
                runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE -> {
                onMediaAction?.invoke("toggle")
                return START_NOT_STICKY
            }
            ACTION_MUTE -> {
                onMediaAction?.invoke("mute")
                return START_NOT_STICKY
            }
            else -> {
                val title = intent?.getStringExtra(EXTRA_TITLE) ?: "NexoWeb Media"
                val host = intent?.getStringExtra(EXTRA_HOST) ?: "NexoWeb"
                val isPlaying = intent?.getBooleanExtra(EXTRA_PLAYING, true) ?: true
                runCatching { startForeground(NOTIF_ID, buildNotification(title, host, isPlaying)) }
                    .onFailure { stopSelf() }
            }
        }
        // Without the Activity there is no media to control, so never restart.
        return START_NOT_STICKY
    }

    private fun buildNotification(title: String, host: String, isPlaying: Boolean) = run {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val toggleIntent = PendingIntent.getService(
            this, 1,
            Intent(this, NexoMediaService::class.java).apply { action = ACTION_TOGGLE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val muteIntent = PendingIntent.getService(
            this, 2,
            Intent(this, NexoMediaService::class.java).apply { action = ACTION_MUTE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 3,
            Intent(this, NexoMediaService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.nx_tts)
            .setContentTitle(title)
            .setContentText("$host · ${if (isPlaying) "يعمل في الخلفية" else "متوقف مؤقتاً"}")
            .setContentIntent(openIntent)
            .setOngoing(isPlaying)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, if (isPlaying) "إيقاف مؤقت" else "تشغيل", toggleIntent)
            .addAction(0, "كتم", muteIntent)
            .addAction(0, "إغلاق", stopIntent)
            .build()
    }
}
