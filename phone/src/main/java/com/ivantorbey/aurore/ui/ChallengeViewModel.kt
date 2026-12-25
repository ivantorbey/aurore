package com.ivantorbey.aurore.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ivantorbey.aurore.alert.AlertService
import com.ivantorbey.aurore.alert.AlertUi
import com.ivantorbey.aurore.challenge.ChallengeEngine
import com.ivantorbey.aurore.challenge.ChallengeStep
import com.ivantorbey.aurore.challenge.Content
import com.ivantorbey.aurore.challenge.QuestionBank
import com.ivantorbey.aurore.data.History
import com.ivantorbey.aurore.data.HistoryEntry
import com.ivantorbey.aurore.data.Prefs
import com.ivantorbey.aurore.data.Reflection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ChallengeUi(
    val alertId: String,
    val step: ChallengeStep,
    val steps: Int = 0,
    /** Incrémenté à chaque mauvaise réponse : déclenche l'animation et le message. */
    val wrongCount: Int = 0,
    /** La dernière réponse donnée était fausse (la question affichée est une nouvelle). */
    val lastWrong: Boolean = false,
)

class ChallengeViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = Prefs(app)
    private var engine: ChallengeEngine? = null
    private var alert: AlertUi? = null

    private val _ui = MutableStateFlow<ChallengeUi?>(null)
    val ui: StateFlow<ChallengeUi?> = _ui.asStateFlow()

    val simulatedSteps: Boolean get() = prefs.simulatedSteps

    /** Un nouveau défi par alerte ; le même défi survit aux rotations d'écran. */
    fun bind(alert: AlertUi) {
        if (this.alert?.id == alert.id) return
        this.alert = alert
        val content = Content.get(getApplication())
        val e = ChallengeEngine(QuestionBank(content.easy, content.hard), content.reflective)
        engine = e
        finished = false
        _ui.value = ChallengeUi(alert.id, e.start(prefs.challengeConfig))
        finishIfDone()
    }

    fun onSteps(count: Int) {
        val e = engine ?: return
        val current = _ui.value ?: return
        if (current.step !is ChallengeStep.Walk) return
        if (count >= ChallengeEngine.WALK_TARGET) {
            _ui.value = current.copy(steps = ChallengeEngine.WALK_TARGET, step = e.walkCompleted())
            finishIfDone()
        } else {
            _ui.value = current.copy(steps = count)
        }
    }

    /** Position de l'étape en cours et nombre d'étapes, pour les points de progression. */
    val stageIndex: Int get() = engine?.index ?: 0
    val stageCount: Int get() = engine?.stages?.size ?: 1

    fun skipWalk() {
        val e = engine ?: return
        _ui.value = _ui.value?.copy(step = e.skipWalk(), steps = 0)
    }

    fun answer(choice: Int) {
        val e = engine ?: return
        val correct = e.answer(choice)
        _ui.value = _ui.value?.let {
            if (correct) it.copy(step = e.step, lastWrong = false) else it.copy(step = e.step, wrongCount = it.wrongCount + 1, lastWrong = true)
        }
        finishIfDone()
    }

    fun reflect(reflection: Reflection) {
        val e = engine ?: return
        val prompt = (e.step as? ChallengeStep.Reflect)?.prompt ?: return
        _ui.value = _ui.value?.copy(step = e.reflect(reflection))
        finish(prompt, reflection)
    }

    /** Défi terminé sans question perso (elle n'était pas cochée) : on arrête l'alerte directement. */
    private fun finishIfDone() {
        val e = engine ?: return
        if (e.step is ChallengeStep.Done && !finished) finish(null, null)
    }

    private var finished = false

    private fun finish(prompt: String?, reflection: Reflection?) {
        val e = engine ?: return
        val a = alert ?: return
        if (finished) return
        finished = true
        val app = getApplication<Application>()
        viewModelScope.launch {
            if (prompt != null && reflection != null) {
                withContext(Dispatchers.IO) {
                    History(app).add(
                        HistoryEntry(
                            at = System.currentTimeMillis(),
                            kind = a.kind.name,
                            path = e.stages.joinToString(" · ") { it.label },
                            prompt = prompt,
                            answer = reflection.name,
                            durationSec = (System.currentTimeMillis() - a.startedAt) / 1000,
                        ),
                    )
                }
            }
            delay(1_600) // le temps de savourer l'écran de fin
            AlertService.solved(app)
        }
    }
}
