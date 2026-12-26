package com.colorclock.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.colorclock.app.data.ClockSettings
import com.colorclock.app.data.SettingsRepository
import com.colorclock.app.data.isNightTime
import com.colorclock.app.sound.SoundMachine
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Calendar

private const val SCHEDULED_FADE_SECONDS = 20f
private const val QUICK_FADE_SECONDS = 0.5f

data class ClockState(
    val hour: Int = 0,
    val minute: Int = 0,
    val isNight: Boolean = false,
    val displayTime: String = "",
    val amPm: String = "",
)

class ClockViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = SettingsRepository(application)

    val settings: StateFlow<ClockSettings> = repo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, ClockSettings())

    private val _clockState = MutableStateFlow(ClockState())
    val clockState: StateFlow<ClockState> = _clockState.asStateFlow()

    private val soundMachine = SoundMachine()
    private val isAppVisible = MutableStateFlow(false)

    private val _isSoundPreviewOn = MutableStateFlow(false)
    val isSoundPreviewOn: StateFlow<Boolean> = _isSoundPreviewOn.asStateFlow()

    init {
        // Tick every second to catch minute changes promptly
        viewModelScope.launch {
            while (true) {
                updateTime()
                delay(1000)
            }
        }

        // Re-evaluate when settings change
        viewModelScope.launch {
            settings.collect { updateTime() }
        }

        viewModelScope.launch {
            settings.collect { soundMachine.mix = it.soundMix }
        }
        viewModelScope.launch { controlSound() }
    }

    private suspend fun controlSound() {
        var wasNight: Boolean? = null
        // Read from the repo, because `settings` starts out with the defaults,
        // which could briefly play noise or trigger the wrong fade
        combine(
            repo.settingsFlow, clockState, isAppVisible, isSoundPreviewOn,
        ) { s, clock, visible, preview ->
            // Not clock.isNight: it can lag behind the settings
            val isNight = s.isNightTime(clock.hour, clock.minute)
            // Android may freeze a hidden app, and then noise wouldn't stop
            // in the morning, so only play while the clock is on screen
            val shouldPlay = visible && (preview || s.soundEnabled && isNight)
            isNight to shouldPlay
        }.distinctUntilChanged().collect { (isNight, shouldPlay) ->
            // Slow fade for day/night changes, quick for user actions
            val fade = if (wasNight != null && wasNight != isNight) {
                SCHEDULED_FADE_SECONDS
            } else {
                QUICK_FADE_SECONDS
            }
            wasNight = isNight
            if (shouldPlay) soundMachine.play(fade) else soundMachine.stop(fade)
        }
    }

    fun setAppVisible(visible: Boolean) {
        isAppVisible.value = visible
    }

    fun setSoundPreview(on: Boolean) {
        _isSoundPreviewOn.value = on
    }

    override fun onCleared() {
        soundMachine.stop(QUICK_FADE_SECONDS)
    }

    private fun updateTime() {
        val cal = Calendar.getInstance()
        val hour24 = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val s = settings.value
        val isNight = s.isNightTime(hour24, minute)

        val displayTime: String
        val amPm: String
        if (s.use24HourFormat) {
            displayTime = "%02d:%02d".format(hour24, minute)
            amPm = ""
        } else {
            val hour12 = when {
                hour24 == 0 -> 12
                hour24 > 12 -> hour24 - 12
                else -> hour24
            }
            displayTime = "%d:%02d".format(hour12, minute)
            amPm = if (hour24 < 12) "AM" else "PM"
        }

        _clockState.value = ClockState(
            hour = hour24,
            minute = minute,
            isNight = isNight,
            displayTime = displayTime,
            amPm = amPm,
        )
    }

    fun updateSettings(newSettings: ClockSettings) {
        viewModelScope.launch {
            repo.save(newSettings)
        }
    }
}
