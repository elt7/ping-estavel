package com.elt7.pingestavel.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.SystemClock
import com.elt7.pingestavel.engine.HostPresets
import com.elt7.pingestavel.engine.HostValidator
import com.elt7.pingestavel.engine.LatencyWindow
import com.elt7.pingestavel.engine.NetworkKind
import com.elt7.pingestavel.engine.NetworkScopeGate
import com.elt7.pingestavel.engine.PingRuntime
import com.elt7.pingestavel.engine.PingUiState
import com.elt7.pingestavel.engine.ServicePhase
import com.elt7.pingestavel.engine.SpikeTrigger
import com.elt7.pingestavel.engine.TcpProbe
import com.elt7.pingestavel.net.NetworkMonitor
import com.elt7.pingestavel.net.NetworkStatus
import com.elt7.pingestavel.notify.PingNotifier
import com.elt7.pingestavel.prefs.AppPreferences
import com.elt7.pingestavel.tile.PingTileService

class PingKeepAliveService : Service(), SharedPreferences.OnSharedPreferenceChangeListener {

    private lateinit var prefs: AppPreferences
    private lateinit var notifier: PingNotifier
    private lateinit var monitor: NetworkMonitor
    private val window = LatencyWindow()

    private var workerThread: HandlerThread? = null
    private var worker: Handler? = null

    @Volatile
    private var networkStatus = NetworkStatus(NetworkKind.NONE, "none")

    @Volatile
    private var looping = false

    private val probeRunnable = object : Runnable {
        override fun run() {
            if (!looping) return
            runProbeCycle()
            if (looping) {
                worker?.postDelayed(this, prefs.intervalMs)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = AppPreferences(this)
        notifier = PingNotifier(this)
        notifier.ensureChannel()
        monitor = NetworkMonitor(this) { status ->
            networkStatus = status
            worker?.post { publishAndNotify() }
        }
        prefs.register(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopKeepAlive()
                return START_NOT_STICKY
            }
            else -> startKeepAlive()
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        looping = false
        worker?.removeCallbacksAndMessages(null)
        workerThread?.quitSafely()
        monitor.stop()
        prefs.unregister(this)
        prefs.keepAliveEnabled = false
        PingRuntime.publish(PingUiState())
        PingTileService.requestUpdate(this)
        super.onDestroy()
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
        if (key == AppPreferences.KEY_RUNNING) return
        worker?.post {
            window.reset()
            publishAndNotify()
        }
    }

    private fun startKeepAlive() {
        prefs.keepAliveEnabled = true
        startInForeground()
        if (looping) {
            publishAndNotify()
            return
        }
        looping = true
        window.reset()
        val thread = HandlerThread("ping-keepalive").also { it.start() }
        workerThread = thread
        worker = Handler(thread.looper)
        monitor.start()
        networkStatus = monitor.current()
        worker?.post(probeRunnable)
        PingTileService.requestUpdate(this)
    }

    private fun stopKeepAlive() {
        looping = false
        prefs.keepAliveEnabled = false
        worker?.removeCallbacksAndMessages(null)
        monitor.stop()
        PingRuntime.publish(
            PingUiState(
                phase = ServicePhase.STOPPED,
                networkKind = networkStatus.kind,
                networkLabelKey = networkStatus.labelKey,
                host = prefs.host,
                snapshot = window.snapshot(),
            ),
        )
        PingTileService.requestUpdate(this)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startInForeground() {
        val notification = notifier.build(currentPhase(), prefs.host, window.snapshot())
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                PingNotifier.NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(PingNotifier.NOTIFICATION_ID, notification)
        }
    }

    private fun runProbeCycle() {
        val status = monitor.current()
        networkStatus = status
        val phase = currentPhase()
        if (phase != ServicePhase.RUNNING) {
            publishAndNotify()
            return
        }
        val host = resolvedHost()
        val started = SystemClock.elapsedRealtime()
        val rtt = TcpProbe.measureRttMs(host)
        if (rtt != null) {
            window.addSuccess(rtt)
            if (SpikeTrigger.shouldFollowUp(rtt, prefs.spikeThresholdMs)) {
                TcpProbe.measureRttMs(host)
            }
        } else {
            window.addFailure()
        }
        // Keep the cycle from overlapping if a probe ran long.
        val elapsed = SystemClock.elapsedRealtime() - started
        if (elapsed > prefs.intervalMs) {
            worker?.removeCallbacks(probeRunnable)
        }
        publishAndNotify()
    }

    private fun currentPhase(): ServicePhase {
        val kind = networkStatus.kind
        return when {
            kind == NetworkKind.NONE -> ServicePhase.NO_NETWORK
            NetworkScopeGate.isPausedOnWifi(prefs.scope, kind) -> ServicePhase.PAUSED_WIFI
            NetworkScopeGate.shouldProbe(prefs.scope, kind) -> ServicePhase.RUNNING
            else -> ServicePhase.NO_NETWORK
        }
    }

    private fun resolvedHost(): String {
        val host = prefs.host
        return if (HostValidator.isValid(host)) host else HostPresets.DEFAULT
    }

    private fun publishAndNotify() {
        val phase = if (looping) currentPhase() else ServicePhase.STOPPED
        val snapshot = window.snapshot()
        PingRuntime.publish(
            PingUiState(
                phase = phase,
                networkKind = networkStatus.kind,
                networkLabelKey = networkStatus.labelKey,
                host = resolvedHost(),
                snapshot = snapshot,
            ),
        )
        if (looping) {
            notifier.update(phase, resolvedHost(), snapshot)
        }
        PingTileService.requestUpdate(this)
    }

    companion object {
        const val ACTION_START = "com.elt7.pingestavel.START"
        const val ACTION_STOP = "com.elt7.pingestavel.STOP"

        fun start(context: Context) {
            val intent = Intent(context, PingKeepAliveService::class.java).setAction(ACTION_START)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, PingKeepAliveService::class.java).setAction(ACTION_STOP)
            context.startService(intent)
        }
    }
}
