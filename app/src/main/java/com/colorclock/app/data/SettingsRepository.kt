package com.colorclock.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences>
    by preferencesDataStore(name = "clock_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val DAY_START_HOUR = intPreferencesKey("day_start_hour")
        val DAY_START_MINUTE = intPreferencesKey("day_start_minute")
        val NIGHT_START_HOUR = intPreferencesKey("night_start_hour")
        val NIGHT_START_MINUTE = intPreferencesKey("night_start_minute")
        val DAY_BG_COLOR = longPreferencesKey("day_bg_color")
        val DAY_DIGIT_COLOR = longPreferencesKey("day_digit_color")
        val DAY_BRIGHTNESS = floatPreferencesKey("day_brightness")
        val NIGHT_BG_COLOR = longPreferencesKey("night_bg_color")
        val NIGHT_DIGIT_COLOR = longPreferencesKey("night_digit_color")
        val NIGHT_BRIGHTNESS = floatPreferencesKey("night_brightness")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val SOUND_VOLUME = floatPreferencesKey("sound_volume")
        val BROWN_LEVEL = floatPreferencesKey("brown_level")
        val WHITE_LEVEL = floatPreferencesKey("white_level")
        val WAVES_LEVEL = floatPreferencesKey("waves_level")
        val SOUND_TONE = floatPreferencesKey("sound_tone")
        val USE_24_HOUR = booleanPreferencesKey("use_24_hour")
        val DAY_BG_PRESETS = stringPreferencesKey("day_bg_presets")
        val DAY_DIGIT_PRESETS = stringPreferencesKey("day_digit_presets")
        val NIGHT_BG_PRESETS = stringPreferencesKey("night_bg_presets")
        val NIGHT_DIGIT_PRESETS = stringPreferencesKey("night_digit_presets")
    }

    val settingsFlow: Flow<ClockSettings> = context.dataStore.data.map { prefs ->
        val defaults = ClockSettings()
        ClockSettings(
            dayStartHour = prefs[Keys.DAY_START_HOUR] ?: defaults.dayStartHour,
            dayStartMinute = prefs[Keys.DAY_START_MINUTE]
                ?: defaults.dayStartMinute,
            nightStartHour = prefs[Keys.NIGHT_START_HOUR]
                ?: defaults.nightStartHour,
            nightStartMinute = prefs[Keys.NIGHT_START_MINUTE]
                ?: defaults.nightStartMinute,
            dayBackgroundColor = prefs[Keys.DAY_BG_COLOR]
                ?: defaults.dayBackgroundColor,
            dayDigitColor = prefs[Keys.DAY_DIGIT_COLOR]
                ?: defaults.dayDigitColor,
            dayBrightness = prefs[Keys.DAY_BRIGHTNESS] ?: defaults.dayBrightness,
            nightBackgroundColor = prefs[Keys.NIGHT_BG_COLOR]
                ?: defaults.nightBackgroundColor,
            nightDigitColor = prefs[Keys.NIGHT_DIGIT_COLOR]
                ?: defaults.nightDigitColor,
            nightBrightness = prefs[Keys.NIGHT_BRIGHTNESS]
                ?: defaults.nightBrightness,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: defaults.soundEnabled,
            soundMix = SoundMix(
                volume = prefs[Keys.SOUND_VOLUME] ?: defaults.soundMix.volume,
                brown = prefs[Keys.BROWN_LEVEL] ?: defaults.soundMix.brown,
                white = prefs[Keys.WHITE_LEVEL] ?: defaults.soundMix.white,
                waves = prefs[Keys.WAVES_LEVEL] ?: defaults.soundMix.waves,
                tone = prefs[Keys.SOUND_TONE] ?: defaults.soundMix.tone,
            ),
            use24HourFormat = prefs[Keys.USE_24_HOUR]
                ?: defaults.use24HourFormat,
            dayBgPresets = prefs[Keys.DAY_BG_PRESETS]?.toPresetList()
                ?: defaults.dayBgPresets,
            dayDigitPresets = prefs[Keys.DAY_DIGIT_PRESETS]?.toPresetList()
                ?: defaults.dayDigitPresets,
            nightBgPresets = prefs[Keys.NIGHT_BG_PRESETS]?.toPresetList()
                ?: defaults.nightBgPresets,
            nightDigitPresets = prefs[Keys.NIGHT_DIGIT_PRESETS]?.toPresetList()
                ?: defaults.nightDigitPresets,
        )
    }

    suspend fun save(settings: ClockSettings) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DAY_START_HOUR] = settings.dayStartHour
            prefs[Keys.DAY_START_MINUTE] = settings.dayStartMinute
            prefs[Keys.NIGHT_START_HOUR] = settings.nightStartHour
            prefs[Keys.NIGHT_START_MINUTE] = settings.nightStartMinute
            prefs[Keys.DAY_BG_COLOR] = settings.dayBackgroundColor
            prefs[Keys.DAY_DIGIT_COLOR] = settings.dayDigitColor
            prefs[Keys.DAY_BRIGHTNESS] = settings.dayBrightness
            prefs[Keys.NIGHT_BG_COLOR] = settings.nightBackgroundColor
            prefs[Keys.NIGHT_DIGIT_COLOR] = settings.nightDigitColor
            prefs[Keys.NIGHT_BRIGHTNESS] = settings.nightBrightness
            prefs[Keys.SOUND_ENABLED] = settings.soundEnabled
            prefs[Keys.SOUND_VOLUME] = settings.soundMix.volume
            prefs[Keys.BROWN_LEVEL] = settings.soundMix.brown
            prefs[Keys.WHITE_LEVEL] = settings.soundMix.white
            prefs[Keys.WAVES_LEVEL] = settings.soundMix.waves
            prefs[Keys.SOUND_TONE] = settings.soundMix.tone
            prefs[Keys.USE_24_HOUR] = settings.use24HourFormat
            prefs[Keys.DAY_BG_PRESETS] = settings.dayBgPresets.toPresetString()
            prefs[Keys.DAY_DIGIT_PRESETS] =
                settings.dayDigitPresets.toPresetString()
            prefs[Keys.NIGHT_BG_PRESETS] =
                settings.nightBgPresets.toPresetString()
            prefs[Keys.NIGHT_DIGIT_PRESETS] =
                settings.nightDigitPresets.toPresetString()
        }
    }
}

private fun List<Long>.toPresetString(): String = joinToString(",")
private fun String.toPresetList(): List<Long> = split(",").map { it.toLong() }
