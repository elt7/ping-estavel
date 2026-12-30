package com.elt7.pingestavel.service

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import com.elt7.pingestavel.engine.AdaptiveSchedule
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
import com.elt7.pingestavel.notify.PingNotifier
import com.elt7.pingestavel.prefs.AppPreferences
import com.elt7.pingestavel.tile.PingTileService

class PingKeepAliveService : Service(), SharedPreferences.OnSharedPreferenceChangeListener {

    private lateinit var prefs: AppPreferences
    private lateinit var notifier: PingNotifier
    private lateinit var monitor: NetworkMonitor
    private lateinit var power: PowerManager
    private val main = Handler(Looper.getMainLooper())

    @Volatile
    private var session: Session? = null

    private val powerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            session?.refresh()
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = AppPreferences(this)
        notifier = PingNotifier(this)
        notifier.ensureChannel()
        power = getSystemService(Context.POWER_SERVICE) as PowerManager
        monitor = NetworkMonitor(this) { session?.refresh() }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(powerReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(powerReceiver, filter)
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
        endSession()
        unregisterReceiver(powerReceiver)
        prefs.unregister(this)
        prefs.keepAliveEnabled = false
        PingRuntime.publish(PingUiState())
        PingTileService.requestUpdate(this)
        super.onDestroy()
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
        if (key == AppPreferences.KEY_RUNNING || key == AppPreferences.KEY_THEME) return
        session?.preferencesChanged(key)
    }

    private fun startKeepAlive() {
        if (session != null) return
        prefs.keepAliveEnabled = true
        val initial = monitor.current()
        val state = PingUiState(
            phase = phaseFor(initial.kind),
            networkKind = initial.kind,
            networkLabelKey = initial.labelKey,
            host = resolvedHost(),
        )
        startInForeground(state)
        PingRuntime.publish(state)
        session = Session(state)
        monitor.start()
        session?.refresh()
        PingTileService.requestUpdate(this)
    }

    private fun endSession() {
        val old = session
        session = null
        monitor.stop()
        old?.close()
    }

    private fun stopKeepAlive() {
        endSession()
        prefs.keepAliveEnabled = false
        PingRuntime.publish(PingRuntime.state.copy(phase = ServicePhase.STOPPED))
        PingTileService.requestUpdate(this)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startInForeground(state: PingUiState) {
        val notification = notifier.build(state.phase, state.host, state.snapshot)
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

    /** Serializes probes, network changes and power changes on one queue. */
    private inner class Session(private var lastQueued: PingUiState) {
        private val thread = HandlerThread("ping-keepalive").also { it.start() }
        private val worker = Handler(thread.looper)
        private val schedule = AdaptiveSchedule()
        private val window = LatencyWindow()
        private val timer = Runnable { evaluate(timerElapsed = true) }
        private val changed = Runnable { evaluate() }

        fun refresh() {
            worker.removeCallbacks(changed)
            worker.post(changed)
        }

        fun preferencesChanged(key: String?) {
            worker.post {
                val hostChanged = key == AppPreferences.KEY_HOST || key == null
                if (hostChanged) window.reset()
                evaluate(force = hostChanged)
            }
        }

        fun close() {
            worker.removeCallbacksAndMessages(null)
            thread.quitSafely()
        }

        private fun evaluate(timerElapsed: Boolean = false, force: Boolean = false) {
            if (session !== this) return
            val status = monitor.current()
            val phase = phaseFor(status.kind)
            val plan = schedule.update(
                phase, prefs.intervalMs, power.isInteractive, power.isPowerSaveMode,
                timer = timerElapsed, force = force,
            )
            if (plan != null) worker.removeCallbacks(timer)
            val host = resolvedHost()
            if (plan?.probe == true) {
                val rtt = TcpProbe.measureRttMs(host)
                if (session !== this) return
                if (rtt == null) {
                    window.addFailure()
                } else {
                    window.addSuccess(rtt)
                    if (plan.allowFollowUp && SpikeTrigger.shouldFollowUp(rtt, prefs.spikeThresholdMs) &&
                        power.isInteractive && !power.isPowerSaveMode &&
                        phaseFor(monitor.current().kind) == ServicePhase.RUNNING
                    ) {
                        TcpProbe.measureRttMs(host)
                    }
                }
            }
            if (session !== this) return
            if (plan != null) worker.postDelayed(timer, plan.delayMs)

            // Compare with queued state: the main looper may still be delivering an earlier change.
            if (plan?.probe != true && !force && lastQueued.phase == phase &&
                lastQueued.networkKind == status.kind && lastQueued.networkLabelKey == status.labelKey
            ) return
            val state = PingUiState(phase, status.kind, status.labelKey, host, window.snapshot())
            lastQueued = state
            main.post {
                if (session === this@Session) {
                    PingRuntime.publish(state)
                    notifier.update(phase, host, state.snapshot)
                    PingTileService.requestUpdate(this@PingKeepAliveService)
                }
            }
        }
    }

    private fun phaseFor(kind: NetworkKind): ServicePhase {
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
