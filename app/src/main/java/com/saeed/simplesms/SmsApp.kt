package com.saeed.simplesms

import android.app.Application
import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import com.saeed.simplesms.security.NativeGuard
import com.saeed.simplesms.util.NotificationHelper

class SmsApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NativeGuard.enforce(this)
        applySavedTheme(this)
        NotificationHelper.createChannel(this)
    }

    companion object {
        const val ACTION_SMS_UPDATED = "com.saeed.simplesms.ACTION_SMS_UPDATED"
        private const val PREFS_NAME = "simple_sms_prefs"
        private const val KEY_DARK_MODE = "dark_mode"

        fun isDarkMode(context: Context): Boolean {
            return context.getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .getBoolean(KEY_DARK_MODE, true)
        }

        fun toggleDarkMode(context: Context) {
            val next = !isDarkMode(context)
            context.getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .edit().putBoolean(KEY_DARK_MODE, next).apply()
            applySavedTheme(context)
        }

        fun applySavedTheme(context: Context) {
            val mode = if (isDarkMode(context)) {
                AppCompatDelegate.MODE_NIGHT_YES
            } else {
                AppCompatDelegate.MODE_NIGHT_NO
            }
            AppCompatDelegate.setDefaultNightMode(mode)
        }
    }
}
