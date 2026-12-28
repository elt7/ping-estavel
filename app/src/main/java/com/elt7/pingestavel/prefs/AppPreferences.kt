package com.elt7.pingestavel.prefs

import android.content.Context
import android.content.SharedPreferences
import androidx.appcompat.app.AppCompatDelegate
import com.elt7.pingestavel.engine.HostPresets
import com.elt7.pingestavel.engine.HostValidator
import com.elt7.pingestavel.engine.NetworkScopeGate
import com.elt7.pingestavel.engine.ProbeIntervals
import com.elt7.pingestavel.engine.ProbeScope
import com.elt7.pingestavel.engine.SpikeTrigger

class AppPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    var host: String
        get() {
            val stored = prefs.getString(KEY_HOST, HostPresets.DEFAULT) ?: HostPresets.DEFAULT
            return if (HostValidator.isValid(stored)) {
                HostValidator.normalize(stored) ?: HostPresets.DEFAULT
            } else {
                HostPresets.DEFAULT
            }
        }
        set(value) {
            val normalized = HostValidator.normalize(value)
            if (normalized != null && HostValidator.isValid(normalized)) {
                prefs.edit().putString(KEY_HOST, normalized).apply()
            }
        }

    var intervalMs: Long
        get() = ProbeIntervals.sanitize(prefs.getLong(KEY_INTERVAL, ProbeIntervals.DEFAULT_MS))
        set(value) {
            prefs.edit().putLong(KEY_INTERVAL, ProbeIntervals.sanitize(value)).apply()
        }

    var spikeThresholdMs: Int?
        get() {
            if (!prefs.contains(KEY_SPIKE)) return SpikeTrigger.DEFAULT_THRESHOLD_MS
            val stored = prefs.getInt(KEY_SPIKE, SpikeTrigger.DEFAULT_THRESHOLD_MS)
            return if (stored <= 0) null else stored
        }
        set(value) {
            prefs.edit().putInt(KEY_SPIKE, value ?: 0).apply()
        }

    var scope: ProbeScope
        get() = NetworkScopeGate.parseScope(prefs.getString(KEY_SCOPE, ProbeScope.MOBILE_AND_WIFI.name))
        set(value) {
            prefs.edit().putString(KEY_SCOPE, value.name).apply()
        }

    var theme: ThemeMode
        get() = ThemeMode.fromStorage(prefs.getString(KEY_THEME, ThemeMode.SYSTEM.storage))
        set(value) {
            prefs.edit().putString(KEY_THEME, value.storage).apply()
        }

    var keepAliveEnabled: Boolean
        get() = prefs.getBoolean(KEY_RUNNING, false)
        set(value) {
            prefs.edit().putBoolean(KEY_RUNNING, value).apply()
        }

    fun register(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregister(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    companion object {
        const val PREFS = "ping_estavel"
        const val KEY_HOST = "host"
        const val KEY_INTERVAL = "interval_ms"
        const val KEY_SPIKE = "spike_ms"
        const val KEY_SCOPE = "scope"
        const val KEY_THEME = "theme"
        const val KEY_RUNNING = "running"
    }
}

enum class ThemeMode(val storage: String, val nightMode: Int) {
    SYSTEM("system", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM),
    LIGHT("light", AppCompatDelegate.MODE_NIGHT_NO),
    DARK("dark", AppCompatDelegate.MODE_NIGHT_YES);

    companion object {
        fun fromStorage(raw: String?): ThemeMode {
            return entries.firstOrNull { it.storage == raw } ?: SYSTEM
        }
    }
}
