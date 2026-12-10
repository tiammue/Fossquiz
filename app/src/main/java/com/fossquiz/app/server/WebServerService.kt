package com.fossquiz.app.server

import android.app.Notification
import android.app.NotificationChannel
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
import com.fossquiz.app.FossquizApp
import com.fossquiz.app.MainActivity
import com.fossquiz.app.R
import fi.iki.elonen.NanoHTTPD

class WebServerService : Service() {

    private var server: FossquizHttpServer? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_START
        if (action == ACTION_STOP) {
            stopServer()
            stopSelf()
            return START_NOT_STICKY
        }

        val port = intent?.getIntExtra(EXTRA_PORT, NetworkUtils.DEFAULT_PORT) ?: NetworkUtils.DEFAULT_PORT
        startServer(port)
        return START_STICKY
    }

    private fun startServer(port: Int) {
        if (server?.isAlive == true) return

        try {
            val app = application as FossquizApp
            val httpServer = FossquizHttpServer(port, app.repository, assets)
            httpServer.start(NanoHTTPD.SOCKET_READ_TIMEOUT, false)
            server = httpServer

            acquireLocks()

            val ips = NetworkUtils.getLocalIpAddresses()
            val urls = NetworkUtils.formatServerUrls(port, ips)
            val primaryUrl = urls.firstOrNull() ?: "http://localhost:$port"

            val notification = createNotification(primaryUrl)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                } else {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                }
                startForeground(NOTIFICATION_ID, notification, serviceType)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }

            WebServerManager.onServerStarted(port, ips, urls)
        } catch (e: Exception) {
            val message = e.message ?: "Failed to bind web server to port $port"
            WebServerManager.onServerError(message)
            stopSelf()
        }
    }

    private fun stopServer() {
        try {
            server?.stop()
        } catch (_: Exception) {}
        server = null

        releaseLocks()
        WebServerManager.onServerStopped()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    private fun acquireLocks() {
        try {
            val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
            wakeLock = powerManager?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Fossquiz:WebServerWakeLock")?.apply {
                acquire(12 * 60 * 60 * 1000L) // 12 hours max
            }
        } catch (_: Exception) {}

        try {
            val wifiManager = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val lockType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                @Suppress("DEPRECATION")
                WifiManager.WIFI_MODE_FULL_HIGH_PERF
            }
            wifiLock = wifiManager?.createWifiLock(lockType, "Fossquiz:WebServerWifiLock")?.apply {
                acquire()
            }
        } catch (_: Exception) {}
    }

    private fun releaseLocks() {
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (_: Exception) {}
        wakeLock = null

        try {
            if (wifiLock?.isHeld == true) wifiLock?.release()
        } catch (_: Exception) {}
        wifiLock = null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Fossquiz Web Server",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Notification shown while the local web server is running on this device."
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun createNotification(url: String): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_WEB_SERVER, true)
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = Intent(this, WebServerService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_fossquiz)
            .setContentTitle("Fossquiz Web Server is active")
            .setContentText("Open $url on your computer")
            .setContentIntent(openPendingIntent)
            .addAction(0, "Stop Server", stopPendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    override fun onDestroy() {
        stopServer()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.fossquiz.app.server.START"
        const val ACTION_STOP = "com.fossquiz.app.server.STOP"
        const val EXTRA_PORT = "com.fossquiz.app.server.PORT"
        const val EXTRA_OPEN_WEB_SERVER = "extra_open_web_server"
        private const val CHANNEL_ID = "fossquiz_web_server"
        private const val NOTIFICATION_ID = 4040
    }
}
