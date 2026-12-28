package com.elt7.pingestavel

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.elt7.pingestavel.prefs.AppPreferences

class PingEstavelApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val theme = AppPreferences(this).theme
        AppCompatDelegate.setDefaultNightMode(theme.nightMode)
    }
}
