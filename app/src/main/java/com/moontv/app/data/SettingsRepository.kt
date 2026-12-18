package com.moontv.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object SettingsRepository {
    private const val PREFS_NAME = "moon_settings"
    private const val KEY_SMART_BUFFER = "smart_buffer"
    private const val KEY_AUTO_NEXT = "auto_next"
    private const val KEY_AUTO_FALLBACK = "auto_fallback"
    private const val KEY_PLAYBACK_SPEED = "playback_speed"
    private const val KEY_SNOOZE_VERSION = "snooze_version"
    private const val KEY_SNOOZE_UNTIL = "snooze_until"

    private var prefs: SharedPreferences? = null

    private val _smartBuffer = MutableStateFlow(true)
    val smartBuffer: StateFlow<Boolean> = _smartBuffer.asStateFlow()

    private val _autoNext = MutableStateFlow(true)
    val autoNext: StateFlow<Boolean> = _autoNext.asStateFlow()

    private val _autoFallback = MutableStateFlow(true)
    val autoFallback: StateFlow<Boolean> = _autoFallback.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _smartBuffer.value = prefs?.getBoolean(KEY_SMART_BUFFER, true) ?: true
        _autoNext.value = prefs?.getBoolean(KEY_AUTO_NEXT, true) ?: true
        _autoFallback.value = prefs?.getBoolean(KEY_AUTO_FALLBACK, true) ?: true
        _playbackSpeed.value = (prefs?.getFloat(KEY_PLAYBACK_SPEED, 1f) ?: 1f)
            .coerceIn(0.5f, 3.0f)
    }

    fun setSmartBuffer(enabled: Boolean) {
        _smartBuffer.value = enabled
        prefs?.edit()?.putBoolean(KEY_SMART_BUFFER, enabled)?.apply()
    }

    fun setAutoNext(enabled: Boolean) {
        _autoNext.value = enabled
        prefs?.edit()?.putBoolean(KEY_AUTO_NEXT, enabled)?.apply()
    }

    fun setAutoFallback(enabled: Boolean) {
        _autoFallback.value = enabled
        prefs?.edit()?.putBoolean(KEY_AUTO_FALLBACK, enabled)?.apply()
    }

    fun setPlaybackSpeed(speed: Float) {
        val value = speed.coerceIn(0.5f, 3.0f)
        _playbackSpeed.value = value
        prefs?.edit()?.putFloat(KEY_PLAYBACK_SPEED, value)?.apply()
    }

    fun snoozeVersion(version: String) {
        prefs?.edit()
            ?.putString(KEY_SNOOZE_VERSION, version)
            ?.putLong(KEY_SNOOZE_UNTIL, System.currentTimeMillis() + 6 * 60 * 60 * 1000L)
            ?.apply()
    }

    fun isSnoozed(version: String): Boolean {
        val snoozedVersion = prefs?.getString(KEY_SNOOZE_VERSION, null) ?: return false
        val until = prefs?.getLong(KEY_SNOOZE_UNTIL, 0L) ?: 0L
        return snoozedVersion == version && System.currentTimeMillis() < until
    }
}
