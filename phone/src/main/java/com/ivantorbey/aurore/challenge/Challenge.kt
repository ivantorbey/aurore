package com.ivantorbey.aurore.challenge

import com.ivantorbey.aurore.data.Reflection
import kotlin.random.Random

enum class Level { EASY, HARD }

enum class ChallengePath(val label: String) { WALK("Marche"), QUESTIONS("Questions") }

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
    data class Done(val reflection: Reflection) : ChallengeStep
}

/**
 * Déroulé d'un défi, sans dépendance Android (testable) :
 * - Marche : 30 pas → 1 question → question réflexive ;
 * - Questions : 1 facile → 1 exigeante → question réflexive.
 * Mauvaise réponse → nouvelle question du même niveau. Depuis la marche, on peut basculer sur
 * le parcours Questions (« Je bloque »).
 */
class ChallengeEngine(
    private val source: QuestionSource,
    private val reflectivePrompts: List<String>,
    private val random: Random = Random.Default,
    private val walkTarget: Int = WALK_TARGET,
) {
    var path: ChallengePath = ChallengePath.QUESTIONS
        private set

    var step: ChallengeStep = ChallengeStep.Walk(walkTarget)
        private set

    /** Nombre de mauvaises réponses (affiché discrètement, enregistré nulle part). */
    var mistakes: Int = 0
        private set

    /** Ordre des niveaux pour le parcours en cours. */
    private var plan: List<Level> = emptyList()

    fun start(forced: ChallengePath? = null): ChallengeStep {
        path = forced ?: if (random.nextBoolean()) ChallengePath.WALK else ChallengePath.QUESTIONS
        when (path) {
            ChallengePath.WALK -> {
                plan = listOf(if (random.nextBoolean()) Level.EASY else Level.HARD)
                step = ChallengeStep.Walk(walkTarget)
            }
            ChallengePath.QUESTIONS -> {
                plan = listOf(Level.EASY, Level.HARD)
                step = ask(0, null)
            }
        }
        return step
    }

    fun walkCompleted(): ChallengeStep {
        check(step is ChallengeStep.Walk) { "Pas d'étape de marche en cours" }
        step = ask(0, null)
        return step
    }

    /** « Je bloque » pendant la marche : on repart sur le parcours Questions. */
    fun switchToQuestions(): ChallengeStep {
        check(step is ChallengeStep.Walk) { "On ne bascule que depuis la marche" }
        return start(ChallengePath.QUESTIONS)
    }

    /** Renvoie true si la réponse est juste. Sinon l'étape devient une nouvelle question du même niveau. */
    fun answer(choice: Int): Boolean {
        val current = step as? ChallengeStep.Ask ?: error("Pas de question en cours")
        val index = current.number - 1
        return if (choice == current.question.answer) {
            step = if (index + 1 < plan.size) ask(index + 1, null) else ChallengeStep.Reflect(reflectivePrompts.random(random))
            true
        } else {
            mistakes++
            step = ask(index, current.question.text)
            false
        }
    }

    fun reflect(reflection: Reflection): ChallengeStep {
        check(step is ChallengeStep.Reflect) { "Pas de question réflexive en cours" }
        step = ChallengeStep.Done(reflection)
        return step
    }

    private fun ask(index: Int, exclude: String?): ChallengeStep.Ask {
        val level = plan[index]
        return ChallengeStep.Ask(source.next(level, exclude), level, index + 1, plan.size)
    }

    companion object {
        const val WALK_TARGET = 30
    }
}
