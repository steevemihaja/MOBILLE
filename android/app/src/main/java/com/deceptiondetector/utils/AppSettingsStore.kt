package com.deceptiondetector.utils

import android.content.Context
import android.content.SharedPreferences

class AppSettingsStore(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun saveThreshold(value: Float) {
        prefs.edit().putFloat("detection_threshold", value).apply()
    }

    fun loadThreshold(default: Float): Float {
        return prefs.getFloat("detection_threshold", default)
    }

    fun saveRemoteEndpoint(url: String) {
        prefs.edit().putString("remote_ai_endpoint", url).apply()
    }

    fun loadRemoteEndpoint(): String {
        return prefs.getString("remote_ai_endpoint", "") ?: ""
    }

    fun saveUseRemote(enabled: Boolean) {
        prefs.edit().putBoolean("use_remote_ai", enabled).apply()
    }

    fun loadUseRemote(): Boolean {
        return prefs.getBoolean("use_remote_ai", false)
    }

    fun saveRemoteApiKey(key: String) {
        prefs.edit().putString("remote_ai_api_key", key).apply()
    }

    fun loadRemoteApiKey(): String {
        return prefs.getString("remote_ai_api_key", "") ?: ""
    }
}