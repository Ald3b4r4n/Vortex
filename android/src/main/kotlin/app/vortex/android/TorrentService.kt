package app.vortex.android

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.vortex.core.EngineEvent
import app.vortex.core.Format
import app.vortex.core.TorrentState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Mantém o motor rodando em segundo plano com uma notificação de progresso. */
class TorrentService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    private val app get() = application as VortexApplication

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification(),
            if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0,
        )
        scope.launch {
            while (isActive) {
                updateLocks()
                getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification())
                delay(2_000)
            }
        }
        scope.launch {
            app.engine.events.collect { e ->
                if (e is EngineEvent.Finished && app.settings.current.notifyOnFinish) notifyFinished(e.name)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE_ALL -> app.engine.pauseAll()
            ACTION_RESUME_ALL -> app.engine.resumeAll()
            ACTION_QUIT -> {
                scope.launch(Dispatchers.IO) {
                    app.engine.stop()
                    stopSelf()
                    android.os.Process.killProcess(android.os.Process.myPid())
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        releaseLocks()
        super.onDestroy()
    }

    private fun updateLocks() {
        val active = app.engine.torrents.value.any { it.state == TorrentState.DOWNLOADING || it.state == TorrentState.METADATA }
        if (active) {
            if (wakeLock?.isHeld != true) {
                wakeLock = getSystemService(PowerManager::class.java)
                    .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Vortex:download").apply { acquire(60 * 60 * 1000L) }
            }
            if (wifiLock?.isHeld != true) {
                @Suppress("DEPRECATION")
                wifiLock = getSystemService(WifiManager::class.java)
                    .createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "Vortex:download").apply { acquire() }
            }
        } else {
            releaseLocks()
        }
    }

    private fun releaseLocks() {
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        runCatching { if (wifiLock?.isHeld == true) wifiLock?.release() }
        wakeLock = null
        wifiLock = null
    }

    private fun buildNotification(): Notification {
        val torrents = app.engine.torrents.value
        val stats = app.engine.stats.value
        val downloading = torrents.filter { it.state == TorrentState.DOWNLOADING || it.state == TorrentState.METADATA }
        val wanted = downloading.sumOf { it.totalSize }
        val done = downloading.sumOf { it.downloaded }
        val anyRunning = torrents.any { !it.isPaused }

        val title = when {
            torrents.isEmpty() -> "Vortex pronto"
            downloading.isEmpty() -> "${torrents.size} torrent(s) · nenhum download ativo"
            else -> "Baixando ${downloading.size} torrent(s)"
        }
        val text = "↓ ${Format.speed(stats.downloadRate)}   ↑ ${Format.speed(stats.uploadRate)}"

        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val b = NotificationCompat.Builder(this, VortexApplication.CHANNEL_ACTIVE)
            .setSmallIcon(R.drawable.ic_stat_vortex)
            .setColor(0xFF7C3AED.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        if (wanted > 0) {
            b.setProgress(1000, ((done.toDouble() / wanted) * 1000).toInt(), false)
            b.setSubText(Format.percent(done.toFloat() / wanted))
        }
        if (torrents.isNotEmpty()) {
            if (anyRunning) {
                b.addAction(0, "Pausar tudo", action(ACTION_PAUSE_ALL, 1))
            } else {
                b.addAction(0, "Retomar tudo", action(ACTION_RESUME_ALL, 2))
            }
        }
        b.addAction(0, "Sair", action(ACTION_QUIT, 3))
        return b.build()
    }

    private fun action(name: String, code: Int): PendingIntent = PendingIntent.getService(
        this, code, Intent(this, TorrentService::class.java).setAction(name),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun notifyFinished(name: String) {
        val open = PendingIntent.getActivity(
            this, 10, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(this, VortexApplication.CHANNEL_DONE)
            .setSmallIcon(R.drawable.ic_stat_vortex)
            .setColor(0xFF10B981.toInt())
            .setContentTitle("Download concluído")
            .setContentText(name)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { getSystemService(NotificationManager::class.java).notify(name.hashCode(), n) }
    }

    companion object {
        private const val NOTIFICATION_ID = 1
        const val ACTION_PAUSE_ALL = "app.vortex.PAUSE_ALL"
        const val ACTION_RESUME_ALL = "app.vortex.RESUME_ALL"
        const val ACTION_QUIT = "app.vortex.QUIT"

        fun start(context: Context) {
            runCatching { ContextCompat.startForegroundService(context, Intent(context, TorrentService::class.java)) }
        }
    }
}
