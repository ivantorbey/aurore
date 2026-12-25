package com.ivantorbey.aurore.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ivantorbey.aurore.AuroreApp
import com.ivantorbey.aurore.alarm.AlarmScheduler
import com.ivantorbey.aurore.alarm.DayAlarm
import com.ivantorbey.aurore.alarm.nextOccurrence
import com.ivantorbey.aurore.data.FallbackMode
import com.ivantorbey.aurore.data.History
import com.ivantorbey.aurore.data.HistoryEntry
import com.ivantorbey.aurore.data.Prefs
import com.ivantorbey.aurore.shared.AuroreProtocol
import java.time.ZonedDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.ivantorbey.aurore.challenge.ChallengeConfig
import com.ivantorbey.aurore.challenge.Stage

data class SettingsUi(
    val schedule: List<DayAlarm>,
    val nextAlarm: ZonedDateTime?,
    val timerMinutes: Int,
    val timerEndAt: Long,
    val fallbackMode: FallbackMode,
    val simulatedSteps: Boolean,
    val stages: Set<Stage>,
    val onboarded: Boolean,
)

sealed interface WatchTest {
    data object Idle : WatchTest
    data object Running : WatchTest
    data class Ok(val millis: Long) : WatchTest
    data object Failed : WatchTest
}

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = Prefs(app)
    private val history = History(app)
    private val link = AuroreApp.link(app)

    val settings: StateFlow<SettingsUi> = Prefs.changes
        .map { snapshot() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, snapshot())

    val watchReachable: StateFlow<Boolean?> = link.reachable

    private val _watchTest = MutableStateFlow<WatchTest>(WatchTest.Idle)
    val watchTest: StateFlow<WatchTest> = _watchTest.asStateFlow()

    private val _history = MutableStateFlow<List<HistoryEntry>>(emptyList())
    val historyEntries: StateFlow<List<HistoryEntry>> = _history.asStateFlow()

    private fun snapshot() = SettingsUi(
        schedule = prefs.schedule(),
        nextAlarm = nextOccurrence(prefs.schedule(), ZonedDateTime.now()),
        timerMinutes = prefs.timerMinutes,
        timerEndAt = prefs.timerEndAt.takeIf { it > System.currentTimeMillis() } ?: 0L,
        fallbackMode = prefs.fallbackMode,
        simulatedSteps = prefs.simulatedSteps,
        stages = prefs.challengeConfig.ordered.toSet(),
        onboarded = prefs.onboarded,
    )

    fun refresh() {
        viewModelScope.launch { link.refreshReachable() }
        viewModelScope.launch { _history.value = withContext(Dispatchers.IO) { history.all().asReversed() } }
    }

    fun setDay(alarm: DayAlarm) {
        prefs.setDayAlarm(alarm)
        AlarmScheduler.scheduleNextAlarm(getApplication())
    }

    fun startTimer() = AlarmScheduler.startTimer(getApplication())
    fun cancelTimer() = AlarmScheduler.cancelTimer(getApplication())

    fun setTimerMinutes(minutes: Int) {
        prefs.timerMinutes = minutes
    }

    fun setFallback(mode: FallbackMode) {
        prefs.fallbackMode = mode
    }

    /** Coche ou décoche une étape du défi ; il en reste toujours au moins une. */
    fun setStage(stage: Stage, on: Boolean) {
        val current = prefs.challengeConfig.ordered.toSet()
        val next = if (on) current + stage else current - stage
        if (next.isNotEmpty()) prefs.challengeConfig = ChallengeConfig(next)
    }

    fun setSimulatedSteps(on: Boolean) {
        prefs.simulatedSteps = on
    }

    fun finishOnboarding() {
        prefs.onboarded = true
        AlarmScheduler.scheduleNextAlarm(getApplication())
    }

    fun testAlarmInOneMinute() = AlarmScheduler.scheduleTest(getApplication(), 60_000L)

    fun testWatch() {
        if (_watchTest.value == WatchTest.Running) return
        _watchTest.value = WatchTest.Running
        viewModelScope.launch {
            val t0 = System.currentTimeMillis()
            val ok = link.send(AuroreProtocol.PATH_TEST, "test", attempts = 1)
            _watchTest.value = if (ok) WatchTest.Ok(System.currentTimeMillis() - t0) else WatchTest.Failed
        }
    }
}
