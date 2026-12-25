package com.ivantorbey.aurore.challenge

import com.ivantorbey.aurore.data.Reflection
import kotlin.random.Random

enum class Level { EASY, HARD }

/** Une étape possible du défi, dans l'ordre où elles s'enchaînent. */
enum class Stage(val label: String) {
    WALK("Marche"),
    EASY("Question facile"),
    HARD("Question moins facile"),
    REFLECT("Question perso"),
}

/** Étapes choisies dans les réglages ; s'il n'y en a aucune, on garde la question facile. */
data class ChallengeConfig(val stages: Set<Stage>) {
    val ordered: List<Stage> = Stage.entries.filter { it in stages }.ifEmpty { listOf(Stage.EASY) }

    companion object {
        val DEFAULT = ChallengeConfig(setOf(Stage.WALK, Stage.EASY, Stage.REFLECT))
    }
}

/** Question à choix multiples ; [answer] est l'index de la bonne réponse dans [choices]. */
data class Question(
    val text: String,
    val choices: List<String>,
    val answer: Int,
    val category: String,
)

interface QuestionSource {
    /** Une question du niveau demandé, différente de [excludeText] si possible. */
    fun next(level: Level, excludeText: String?): Question
}

sealed interface ChallengeStep {
    data class Walk(val target: Int) : ChallengeStep
    data class Ask(val question: Question, val level: Level, val number: Int, val total: Int) : ChallengeStep
    data class Reflect(val prompt: String) : ChallengeStep

    /** [reflection] est null si la question perso n'était pas au programme. */
    data class Done(val reflection: Reflection?) : ChallengeStep
}

/**
 * Déroulé d'un défi, sans dépendance Android (testable). Les étapes choisies s'enchaînent
 * toujours dans l'ordre marche → question facile → question moins facile → question perso.
 * Mauvaise réponse → nouvelle question du même niveau. Depuis la marche, « Je bloque » remplace
 * la marche par une question facile (ou la saute si une question facile suit déjà).
 */
class ChallengeEngine(
    private val source: QuestionSource,
    private val reflectivePrompts: List<String>,
    private val random: Random = Random.Default,
    private val walkTarget: Int = WALK_TARGET,
) {
    /** Étapes du défi en cours (peut changer si on saute la marche). */
    var stages: List<Stage> = emptyList()
        private set

    /** Position dans [stages] ; vaut stages.size quand le défi est terminé. */
    var index: Int = 0
        private set

    var step: ChallengeStep = ChallengeStep.Walk(walkTarget)
        private set

    /** Nombre de mauvaises réponses (affiché discrètement, enregistré nulle part). */
    var mistakes: Int = 0
        private set

    fun start(config: ChallengeConfig = ChallengeConfig.DEFAULT): ChallengeStep {
        stages = config.ordered
        index = 0
        step = enter(null)
        return step
    }

    fun walkCompleted(): ChallengeStep {
        check(step is ChallengeStep.Walk) { "Pas d'étape de marche en cours" }
        return advance()
    }

    /** « Je bloque » ou pas de podomètre : la marche devient une question facile. */
    fun skipWalk(): ChallengeStep {
        check(step is ChallengeStep.Walk) { "On ne saute que la marche" }
        val rest = stages.drop(1)
        stages = if (Stage.EASY in rest) rest else listOf(Stage.EASY) + rest
        index = 0
        step = enter(null)
        return step
    }

    /** Renvoie true si la réponse est juste. Sinon l'étape devient une nouvelle question du même niveau. */
    fun answer(choice: Int): Boolean {
        val current = step as? ChallengeStep.Ask ?: error("Pas de question en cours")
        return if (choice == current.question.answer) {
            advance()
            true
        } else {
            mistakes++
            step = enter(current.question.text)
            false
        }
    }

    fun reflect(reflection: Reflection): ChallengeStep {
        check(step is ChallengeStep.Reflect) { "Pas de question perso en cours" }
        index = stages.size
        step = ChallengeStep.Done(reflection)
        return step
    }

    private fun advance(): ChallengeStep {
        index++
        step = enter(null)
        return step
    }

    private fun enter(exclude: String?): ChallengeStep {
        val stage = stages.getOrNull(index) ?: return ChallengeStep.Done(null)
        return when (stage) {
            Stage.WALK -> ChallengeStep.Walk(walkTarget)
            Stage.EASY, Stage.HARD -> {
                val questions = stages.filter { it == Stage.EASY || it == Stage.HARD }
                val level = if (stage == Stage.EASY) Level.EASY else Level.HARD
                ChallengeStep.Ask(source.next(level, exclude), level, questions.indexOf(stage) + 1, questions.size)
            }
            Stage.REFLECT -> ChallengeStep.Reflect(reflectivePrompts.random(random))
        }
    }

    companion object {
        const val WALK_TARGET = 30
    }
}
