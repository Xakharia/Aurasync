package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.model.DriftCheckConfig
import com.example.model.EngineMode
import com.example.model.SyncMode
import com.example.model.ToneFrequencyMode

class SyncPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("aurasync_prefs", Context.MODE_PRIVATE)

    var engineMode: EngineMode
        get() = runCatching {
            EngineMode.valueOf(prefs.getString(KEY_ENGINE_MODE, EngineMode.WIFI_MESH.name)!!)
        }.getOrDefault(EngineMode.WIFI_MESH)
        set(value) { prefs.edit().putString(KEY_ENGINE_MODE, value.name).apply() }

    var syncMode: SyncMode
        get() = runCatching {
            SyncMode.valueOf(prefs.getString(KEY_SYNC_MODE, SyncMode.AUTO.name)!!)
        }.getOrDefault(SyncMode.AUTO)
        set(value) { prefs.edit().putString(KEY_SYNC_MODE, value.name).apply() }

    var groupVolume: Int
        get() = prefs.getInt(KEY_GROUP_VOLUME, 80).coerceIn(0, 100)
        set(value) { prefs.edit().putInt(KEY_GROUP_VOLUME, value.coerceIn(0, 100)).apply() }

    var driftConfig: DriftCheckConfig
        get() = DriftCheckConfig(
            enabled = prefs.getBoolean(KEY_DRIFT_ENABLED, true),
            intervalMinutes = prefs.getInt(KEY_DRIFT_INTERVAL_MIN, 10).coerceIn(1, 60),
            frequencyMode = runCatching {
                ToneFrequencyMode.valueOf(
                    prefs.getString(KEY_TONE_MODE, ToneFrequencyMode.NEAR_ULTRASONIC.name)!!
                )
            }.getOrDefault(ToneFrequencyMode.NEAR_ULTRASONIC),
            autoDuckEnabled = prefs.getBoolean(KEY_AUTO_DUCK, true),
            duckVolumePercent = prefs.getInt(KEY_DUCK_PERCENT, 35).coerceIn(10, 80)
        )
        set(value) {
            prefs.edit()
                .putBoolean(KEY_DRIFT_ENABLED, value.enabled)
                .putInt(KEY_DRIFT_INTERVAL_MIN, value.intervalMinutes)
                .putString(KEY_TONE_MODE, value.frequencyMode.name)
                .putBoolean(KEY_AUTO_DUCK, value.autoDuckEnabled)
                .putInt(KEY_DUCK_PERCENT, value.duckVolumePercent)
                .apply()
        }

    fun getSpeakerOffsetMs(speakerId: String): Int =
        prefs.getInt(KEY_OFFSET_PREFIX + speakerId, 0).coerceIn(0, 1500)

    fun saveSpeakerOffsetMs(speakerId: String, offsetMs: Int) {
        prefs.edit().putInt(KEY_OFFSET_PREFIX + speakerId, offsetMs.coerceIn(0, 1500)).apply()
    }

    fun getSpeakerVolume(speakerId: String, defaultVolume: Int = 80): Int =
        prefs.getInt(KEY_VOL_PREFIX + speakerId, defaultVolume).coerceIn(0, 100)

    fun saveSpeakerVolume(speakerId: String, volume: Int) {
        prefs.edit().putInt(KEY_VOL_PREFIX + speakerId, volume.coerceIn(0, 100)).apply()
    }

    fun resetAllProfiles() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val KEY_ENGINE_MODE = "engine_mode"
        private const val KEY_SYNC_MODE = "sync_mode"
        private const val KEY_GROUP_VOLUME = "group_volume"
        private const val KEY_DRIFT_ENABLED = "drift_enabled"
        private const val KEY_DRIFT_INTERVAL_MIN = "drift_interval_min"
        private const val KEY_TONE_MODE = "tone_mode"
        private const val KEY_AUTO_DUCK = "auto_duck"
        private const val KEY_DUCK_PERCENT = "duck_percent"
        private const val KEY_OFFSET_PREFIX = "offset_"
        private const val KEY_VOL_PREFIX = "vol_"
    }
}
