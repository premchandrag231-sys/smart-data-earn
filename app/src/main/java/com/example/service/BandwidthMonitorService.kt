package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.data.LiveMonitorState
import com.example.data.NetworkTransportType
import com.example.ui.formatBytes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Policy-compliant foreground service (foregroundServiceType="dataSync")
 * reading strictly real aggregate Android TrafficStats counters and
 * ConnectivityManager network transport type. Zero fake bandwidth or earnings.
 */
class BandwidthMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var monitorJob: Job? = null

    private var startRxBytes: Long = 0L
    private var startTxBytes: Long = 0L
    private var prevTotalBytes: Long = 0L
    private var startTimeMs: Long = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopMonitoring()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val sessionId = intent.getStringExtra(EXTRA_SESSION_ID)
                ensureNotificationChannel()
                val notification = buildNotification(0L, detectNetworkType())
                val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                } else {
                    0
                }
                ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
                startMonitoring(sessionId)
            }
        }
        return START_STICKY
    }

    private fun startMonitoring(sessionId: String?) {
        if (monitorJob?.isActive == true) return
        val rx = TrafficStats.getTotalRxBytes().let { if (it == TrafficStats.UNSUPPORTED.toLong()) 0L else it }
        val tx = TrafficStats.getTotalTxBytes().let { if (it == TrafficStats.UNSUPPORTED.toLong()) 0L else it }
        startRxBytes = rx
        startTxBytes = tx
        prevTotalBytes = rx + tx
        startTimeMs = System.currentTimeMillis()

        val initialNetwork = detectNetworkType()
        _state.value = LiveMonitorState(
            running = true,
            activeSessionId = sessionId,
            networkType = initialNetwork
        )

        monitorJob = serviceScope.launch {
            while (isActive) {
                delay(1500L)
                val currRx = TrafficStats.getTotalRxBytes().let {
                    if (it == TrafficStats.UNSUPPORTED.toLong()) startRxBytes else it
                }
                val currTx = TrafficStats.getTotalTxBytes().let {
                    if (it == TrafficStats.UNSUPPORTED.toLong()) startTxBytes else it
                }
                val deltaRx = (currRx - startRxBytes).coerceAtLeast(0L)
                val deltaTx = (currTx - startTxBytes).coerceAtLeast(0L)
                val totalCurr = currRx + currTx
                val stepDelta = (totalCurr - prevTotalBytes).coerceAtLeast(0L)
                prevTotalBytes = totalCurr

                val speedBps = (stepDelta / 1.5).toLong().coerceAtLeast(0L)
                val durationSec = ((System.currentTimeMillis() - startTimeMs) / 1000L).coerceAtLeast(0L)
                val netType = detectNetworkType()

                _state.value = LiveMonitorState(
                    running = true,
                    activeSessionId = sessionId,
                    sessionBytes = deltaRx + deltaTx,
                    sessionRxBytes = deltaRx,
                    sessionTxBytes = deltaTx,
                    speedBytesPerSec = speedBps,
                    durationSeconds = durationSec,
                    networkType = netType
                )

                val manager = getSystemService(NotificationManager::class.java)
                manager?.notify(NOTIFICATION_ID, buildNotification(deltaRx + deltaTx, netType))
            }
        }
    }

    private fun stopMonitoring() {
        monitorJob?.cancel()
        monitorJob = null
        _state.value = _state.value.copy(
            running = false,
            speedBytesPerSec = 0L
        )
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }

    private fun detectNetworkType(): NetworkTransportType {
        val cm = getSystemService(ConnectivityManager::class.java) ?: return NetworkTransportType.UNKNOWN
        val activeNetwork = cm.activeNetwork ?: return NetworkTransportType.UNKNOWN
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return NetworkTransportType.UNKNOWN
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkTransportType.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkTransportType.CELLULAR
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkTransportType.ETHERNET
            else -> NetworkTransportType.UNKNOWN
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Bandwidth Monitoring",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Displays real device bandwidth monitoring status with quick stop control."
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(sessionBytes: Long, networkType: NetworkTransportType): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = Intent(this, BandwidthMonitorService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_network)
            .setContentTitle("Smart Data Earn • Monitoring Active")
            .setContentText("Measured: ${formatBytes(sessionBytes)} (${networkType.raw}) • Provider Pending")
            .setOngoing(true)
            .setContentIntent(openPending)
            .addAction(android.R.drawable.ic_media_pause, "Stop Sharing", stopPending)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    override fun onDestroy() {
        stopMonitoring()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "smart_data_earn_monitor"
        const val NOTIFICATION_ID = 1001
        const val ACTION_START = "com.example.action.START_MONITOR"
        const val ACTION_STOP = "com.example.action.STOP_MONITOR"
        const val EXTRA_SESSION_ID = "extra_session_id"

        private val _state = MutableStateFlow(LiveMonitorState())
        val state: StateFlow<LiveMonitorState> = _state.asStateFlow()

        fun start(context: Context, sessionId: String?) {
            val intent = Intent(context, BandwidthMonitorService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_SESSION_ID, sessionId)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, BandwidthMonitorService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun resetSessionState() {
            _state.value = LiveMonitorState()
        }
    }
}
