package com.ivantorbey.aurore.alert

import com.ivantorbey.aurore.data.AlertKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AlertPhase {
    /** On contacte la montre. */
    CONNECTING,

    /** La montre vibre, battements de cœur en cours. */
    WATCH,

    /** Connexion perdue : les deux appareils sonnent 30 s. */
    RUPTURE,

    /** La montre ne répond pas : le téléphone prend le relais (mode de secours). */
    FALLBACK,
}

data class AlertUi(val id: String, val kind: AlertKind, val startedAt: Long, val phase: AlertPhase)

/** État de l'alerte en cours, observé par l'interface. null = aucune alerte. */
object AlertState {
    private val _current = MutableStateFlow<AlertUi?>(null)
    val current: StateFlow<AlertUi?> = _current.asStateFlow()

    internal fun set(value: AlertUi?) {
        _current.value = value
    }

    internal fun phase(phase: AlertPhase) {
        _current.value = _current.value?.copy(phase = phase)
    }

    private val _appVisible = MutableStateFlow(false)

    /** L'app est à l'écran : inutile (et gênant) d'afficher la bannière du mode de secours. */
    val appVisible: StateFlow<Boolean> = _appVisible.asStateFlow()

    fun setAppVisible(visible: Boolean) {
        _appVisible.value = visible
    }
}
