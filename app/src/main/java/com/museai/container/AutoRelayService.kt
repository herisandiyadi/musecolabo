package com.museai.container

import com.thewilderness.musecolabo.R

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

/**
 * Layanan latar untuk estafet & Mode Otomatis: menjaga proses tetap hidup
 * selama akun anggota saling membalas, menampilkan notifikasi status dengan
 * tombol "Berhenti".
 *
 * Dipakai dua mode (v1.7.0): estafet manual (satu lari penuh) dan Mode
 * Otomatis (lari berulang). Tanpa layanan ini, aplikasi yang diminimize bisa
 * dibekukan/dimatikan sistem di tengah giliran — log 09:44: jeda 4,5 menit
 * tanpa satu baris log pun, lalu aplikasi mulai ulang 09:53.
 *
 * Loop estafetnya sendiri tetap berjalan di coroutine MainActivity (bukan di
 * service): bila pengguna menggeser aplikasi dari recent-apps, proses mati
 * dan estafet ikut berhenti. Service ini hanya penjaga hidup + penanda
 * status, bukan mesin estafet yang mandiri penuh.
 */
class AutoRelayService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START, ACTION_UPDATE -> {
                val groupName = intent.getStringExtra(EXTRA_GROUP_NAME) ?: "Grup"
                val turns = intent.getIntExtra(EXTRA_TURNS, 0)
                val maxTurns = intent.getIntExtra(EXTRA_MAX_TURNS, 50)
                val mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_AUTO
                val notification = buildNotification(groupName, turns, maxTurns, mode)
                if (intent.action == ACTION_START) {
                    startForeground(NOTIF_ID, notification)
                } else {
                    val manager = getSystemService(NOTIFICATION_SERVICE) as? NotificationManager
                    manager?.notify(NOTIF_ID, notification)
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Mode Otomatis",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Status Mode Otomatis: akun anggota grup saling membalas di latar belakang"
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(groupName: String, turns: Int, maxTurns: Int, mode: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val isRelay = mode == MODE_RELAY
        val stopPending = PendingIntent.getBroadcast(
            this, 0,
            Intent(if (isRelay) ACTION_STOP_RELAY else ACTION_STOP_AUTO),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(if (isRelay) "⚡ Estafet • $groupName" else "🤖 Mode Otomatis • $groupName")
            .setContentText(
                if (isRelay) "Estafet berjalan • $maxTurns putaran • akun anggota saling membalas"
                else "Giliran $turns dari maks $maxTurns • akun anggota saling membalas"
            )
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPending)
            .addAction(0, "Berhenti", stopPending)
            .build()
    }

    companion object {
        /** Broadcast yang dikirim tombol "Berhenti" di notifikasi; ditangkap MainActivity. */
        const val ACTION_STOP_AUTO = "com.museai.container.ACTION_STOP_AUTO"
        const val ACTION_STOP_RELAY = "com.museai.container.ACTION_STOP_RELAY"

        private const val ACTION_START = "com.museai.container.AUTO_START"
        private const val ACTION_UPDATE = "com.museai.container.AUTO_UPDATE"
        private const val CHANNEL_ID = "auto_relay"
        private const val NOTIF_ID = 9101
        private const val EXTRA_GROUP_NAME = "group_name"
        private const val EXTRA_TURNS = "turns"
        private const val EXTRA_MAX_TURNS = "max_turns"
        private const val EXTRA_MODE = "mode"
        private const val MODE_AUTO = "auto"
        private const val MODE_RELAY = "relay"

        fun start(context: Context, groupName: String, turns: Int, maxTurns: Int) {
            val intent = Intent(context, AutoRelayService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_GROUP_NAME, groupName)
                putExtra(EXTRA_TURNS, turns)
                putExtra(EXTRA_MAX_TURNS, maxTurns)
                putExtra(EXTRA_MODE, MODE_AUTO)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        /** Penjaga hidup untuk satu lari estafet manual (v1.7.0). */
        fun startRelay(context: Context, groupName: String, rounds: Int) {
            val intent = Intent(context, AutoRelayService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_GROUP_NAME, groupName)
                putExtra(EXTRA_TURNS, 0)
                putExtra(EXTRA_MAX_TURNS, rounds)
                putExtra(EXTRA_MODE, MODE_RELAY)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun updateProgress(context: Context, groupName: String, turns: Int, maxTurns: Int) {
            val intent = Intent(context, AutoRelayService::class.java).apply {
                action = ACTION_UPDATE
                putExtra(EXTRA_GROUP_NAME, groupName)
                putExtra(EXTRA_TURNS, turns)
                putExtra(EXTRA_MAX_TURNS, maxTurns)
            }
            runCatching { context.startService(intent) }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, AutoRelayService::class.java))
            }
        }
    }
}
