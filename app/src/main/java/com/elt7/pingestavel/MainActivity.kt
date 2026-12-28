package com.elt7.pingestavel

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import com.elt7.pingestavel.databinding.ActivityMainBinding
import com.elt7.pingestavel.engine.HostPresets
import com.elt7.pingestavel.engine.HostValidator
import com.elt7.pingestavel.engine.PingRuntime
import com.elt7.pingestavel.engine.PingUiState
import com.elt7.pingestavel.engine.ProbeIntervals
import com.elt7.pingestavel.engine.ProbeScope
import com.elt7.pingestavel.engine.ServicePhase
import com.elt7.pingestavel.engine.SpikeTrigger
import com.elt7.pingestavel.prefs.AppPreferences
import com.elt7.pingestavel.prefs.ThemeMode
import com.elt7.pingestavel.service.PingKeepAliveService
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: AppPreferences
    private var pendingStart = false

    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted && pendingStart) {
            pendingStart = false
            startKeepAlive()
        } else if (!granted) {
            pendingStart = false
            Toast.makeText(this, R.string.permission_notifications_needed, Toast.LENGTH_LONG).show()
        }
    }

    private val runtimeListener: (PingUiState) -> Unit = { state ->
        runOnUiThread { render(state) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        prefs = AppPreferences(this)
        AppCompatDelegate.setDefaultNightMode(prefs.theme.nightMode)
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        bindSettings()
        binding.toggleButton.setOnClickListener { onToggle() }
    }

    override fun onStart() {
        super.onStart()
        PingRuntime.addListener(runtimeListener)
        if (prefs.keepAliveEnabled && !PingRuntime.isActive()) {
            ensureNotificationPermissionAndStart()
        }
    }

    override fun onStop() {
        PingRuntime.removeListener(runtimeListener)
        super.onStop()
    }

    private fun bindSettings() {
        bindHost()
        bindInterval()
        bindSpike()
        bindScope()
        bindTheme()
    }

    private fun bindHost() {
        val host = prefs.host
        when (host) {
            HostPresets.CLOUDFLARE -> binding.hostCloudflare.isChecked = true
            HostPresets.GOOGLE -> binding.hostGoogle.isChecked = true
            HostPresets.QUAD9 -> binding.hostQuad9.isChecked = true
            else -> {
                binding.hostCustom.isChecked = true
                binding.customHostInput.setText(host)
            }
        }
        updateCustomHostVisibility()
        binding.hostGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            val id = checkedIds.firstOrNull() ?: return@setOnCheckedStateChangeListener
            when (id) {
                R.id.hostCloudflare -> prefs.host = HostPresets.CLOUDFLARE
                R.id.hostGoogle -> prefs.host = HostPresets.GOOGLE
                R.id.hostQuad9 -> prefs.host = HostPresets.QUAD9
                R.id.hostCustom -> {
                    val typed = binding.customHostInput.text?.toString().orEmpty()
                    if (HostValidator.isValid(typed)) {
                        prefs.host = typed
                    }
                }
            }
            updateCustomHostVisibility()
        }
        binding.customHostInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                applyCustomHost()
                true
            } else {
                false
            }
        }
        binding.customHostInput.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus) applyCustomHost()
        }
    }

    private fun applyCustomHost() {
        if (!binding.hostCustom.isChecked) return
        val typed = binding.customHostInput.text?.toString().orEmpty()
        if (HostValidator.isValid(typed)) {
            prefs.host = typed
            binding.customHostLayout.error = null
        } else {
            binding.customHostLayout.error = getString(R.string.host_invalid)
        }
    }

    private fun updateCustomHostVisibility() {
        binding.customHostLayout.visibility =
            if (binding.hostCustom.isChecked) View.VISIBLE else View.GONE
    }

    private fun bindInterval() {
        when (prefs.intervalMs) {
            1_000L -> binding.interval1s.isChecked = true
            2_000L -> binding.interval2s.isChecked = true
            5_000L -> binding.interval5s.isChecked = true
            10_000L -> binding.interval10s.isChecked = true
            15_000L -> binding.interval15s.isChecked = true
            else -> binding.interval3s.isChecked = true
        }
        binding.intervalGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            val id = checkedIds.firstOrNull() ?: return@setOnCheckedStateChangeListener
            prefs.intervalMs = when (id) {
                R.id.interval1s -> 1_000L
                R.id.interval2s -> 2_000L
                R.id.interval5s -> 5_000L
                R.id.interval10s -> 10_000L
                R.id.interval15s -> 15_000L
                else -> ProbeIntervals.DEFAULT_MS
            }
        }
    }

    private fun bindSpike() {
        when (prefs.spikeThresholdMs) {
            null -> binding.spikeOff.isChecked = true
            150 -> binding.spike150.isChecked = true
            500 -> binding.spike500.isChecked = true
            1000 -> binding.spike1000.isChecked = true
            else -> binding.spike300.isChecked = true
        }
        binding.spikeGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            val id = checkedIds.firstOrNull() ?: return@setOnCheckedStateChangeListener
            prefs.spikeThresholdMs = when (id) {
                R.id.spikeOff -> null
                R.id.spike150 -> 150
                R.id.spike500 -> 500
                R.id.spike1000 -> 1000
                else -> SpikeTrigger.DEFAULT_THRESHOLD_MS
            }
        }
    }

    private fun bindScope() {
        if (prefs.scope == ProbeScope.MOBILE_ONLY) {
            binding.scopeMobile.isChecked = true
        } else {
            binding.scopeBoth.isChecked = true
        }
        binding.scopeGroup.setOnCheckedChangeListener { _, checkedId ->
            prefs.scope = if (checkedId == R.id.scopeMobile) {
                ProbeScope.MOBILE_ONLY
            } else {
                ProbeScope.MOBILE_AND_WIFI
            }
        }
    }

    private fun bindTheme() {
        when (prefs.theme) {
            ThemeMode.LIGHT -> binding.themeLight.isChecked = true
            ThemeMode.DARK -> binding.themeDark.isChecked = true
            ThemeMode.SYSTEM -> binding.themeSystem.isChecked = true
        }
        binding.themeGroup.setOnCheckedChangeListener { _, checkedId ->
            val mode = when (checkedId) {
                R.id.themeLight -> ThemeMode.LIGHT
                R.id.themeDark -> ThemeMode.DARK
                else -> ThemeMode.SYSTEM
            }
            if (mode != prefs.theme) {
                prefs.theme = mode
                AppCompatDelegate.setDefaultNightMode(mode.nightMode)
            }
        }
    }

    private fun onToggle() {
        if (PingRuntime.isActive() || prefs.keepAliveEnabled) {
            PingKeepAliveService.stop(this)
            prefs.keepAliveEnabled = false
        } else {
            if (binding.hostCustom.isChecked) {
                applyCustomHost()
                if (!HostValidator.isValid(binding.customHostInput.text?.toString())) {
                    Toast.makeText(this, R.string.host_invalid, Toast.LENGTH_SHORT).show()
                    return
                }
            }
            ensureNotificationPermissionAndStart()
        }
    }

    private fun ensureNotificationPermissionAndStart() {
        if (Build.VERSION.SDK_INT >= 33) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                pendingStart = true
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        startKeepAlive()
    }

    private fun startKeepAlive() {
        prefs.keepAliveEnabled = true
        PingKeepAliveService.start(this)
    }

    private fun render(state: PingUiState) {
        val active = state.phase != ServicePhase.STOPPED
        binding.statusPill.text = getString(
            if (active) R.string.status_active else R.string.status_inactive,
        )
        binding.statusPill.setBackgroundResource(
            if (active) R.drawable.bg_pill_active else R.drawable.bg_pill_inactive,
        )
        binding.statusPill.setTextColor(
            ContextCompat.getColor(
                this,
                if (active) R.color.pill_active_text else R.color.pill_inactive_text,
            ),
        )
        binding.networkBadge.text = networkLabel(state)
        binding.toggleButton.text = getString(if (active) R.string.action_stop else R.string.action_start)

        val snapshot = state.snapshot
        binding.pingValue.text = when (state.phase) {
            ServicePhase.PAUSED_WIFI -> getString(R.string.paused_short)
            ServicePhase.NO_NETWORK -> "—"
            else -> snapshot.currentMs?.toString() ?: "—"
        }
        binding.avgValue.text = formatMs(snapshot.averageMs)
        binding.minMaxValue.text = if (snapshot.minMs != null && snapshot.maxMs != null) {
            getString(R.string.minmax_value, snapshot.minMs, snapshot.maxMs)
        } else {
            "—"
        }
        binding.jitterValue.text = formatMs(snapshot.jitterMs)
        binding.lossValue.text = if (snapshot.sampleCount == 0) {
            "—"
        } else {
            String.format(Locale.getDefault(), "%.0f%%", snapshot.lossPercent)
        }
        binding.sparkline.setHistory(snapshot.history)
        binding.statusHint.text = when (state.phase) {
            ServicePhase.PAUSED_WIFI -> getString(R.string.hint_paused_wifi)
            ServicePhase.NO_NETWORK -> getString(R.string.hint_no_network)
            ServicePhase.RUNNING -> getString(R.string.hint_running, state.host)
            ServicePhase.STOPPED -> getString(R.string.hint_idle)
        }
    }

    private fun networkLabel(state: PingUiState): String {
        return when (state.networkLabelKey) {
            "wifi" -> getString(R.string.network_wifi)
            "5g" -> getString(R.string.network_5g)
            "4g" -> getString(R.string.network_4g)
            "3g" -> getString(R.string.network_3g)
            "cellular" -> getString(R.string.network_cellular)
            "ethernet" -> getString(R.string.network_ethernet)
            "none" -> getString(R.string.network_none)
            else -> getString(R.string.network_other)
        }
    }

    private fun formatMs(value: Double?): String {
        return if (value == null) "—" else String.format(Locale.getDefault(), "%.0f ms", value)
    }
}
