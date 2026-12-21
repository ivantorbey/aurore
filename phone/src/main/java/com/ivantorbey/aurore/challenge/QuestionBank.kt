package com.ivantorbey.aurore.challenge

import kotlin.random.Random
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Format des fichiers assets/questions_*.json : bonne réponse [a], mauvaises réponses [w]. */
@Serializable
data class RawQuestion(val q: String, val a: String, val w: List<String>, val c: String = "culture")

@Serializable
data class Phrases(val matin: List<String>, val soir: List<String>)

private val json = Json { ignoreUnknownKeys = true }

fun parseQuestions(text: String): List<RawQuestion> = json.decodeFromString(text)
fun parsePhrases(text: String): Phrases = json.decodeFromString(text)
fun parseStrings(text: String): List<String> = json.decodeFromString(text)

/**
 * Mélange questions de la banque (culture, logique) et calculs générés à la volée,
 * pour ne jamais tomber deux fois de suite sur la même question.
 */
class QuestionBank(
    private val easy: List<RawQuestion>,
    private val hard: List<RawQuestion>,
    private val random: Random = Random.Default,
) : QuestionSource {

    private val generator = CalcGenerator(random)

    override fun next(level: Level, excludeText: String?): Question {
        repeat(10) {
            val q = pick(level)
            if (q.text != excludeText) return q
        }
        return generator.generate(level)
    }

    private fun pick(level: Level): Question {
        val pool = if (level == Level.EASY) easy else hard
        val calcShare = if (level == Level.EASY) 0.45 else 0.35
        if (pool.isEmpty() || random.nextDouble() < calcShare) return generator.generate(level)
        val raw = pool.random(random)
        return shuffled(raw.q, raw.a, raw.w.take(3), raw.c, random)
    }
}

internal fun shuffled(text: String, right: String, wrong: List<String>, category: String, random: Random): Question {
    val choices = (wrong + right).shuffled(random)
    return Question(text, choices, choices.indexOf(right), category)
}

/** Calculs générés : simples au niveau facile, en deux temps au niveau exigeant. */
class CalcGenerator(private val random: Random) {

    fun generate(level: Level): Question = if (level == Level.EASY) easy() else hard()

    private fun easy(): Question {
        val r = random
        return when (r.nextInt(3)) {
            0 -> { val a = r.nextInt(12, 60); val b = r.nextInt(11, 40); build("$a + $b = ?", a + b) }
            1 -> { val a = r.nextInt(40, 99); val b = r.nextInt(11, a - 5); build("$a − $b = ?", a - b) }
            else -> { val a = r.nextInt(3, 10); val b = r.nextInt(4, 13); build("$a × $b = ?", a * b) }
        }
    }

    private fun hard(): Question {
        val r = random
        return when (r.nextInt(4)) {
            0 -> { val a = r.nextInt(6, 13); val b = r.nextInt(4, 10); val c = r.nextInt(5, 30); build("$a × $b − $c = ?", a * b - c) }
            1 -> { val a = r.nextInt(8, 25); val b = r.nextInt(6, 20); val c = r.nextInt(2, 5); build("($a + $b) × $c = ?", (a + b) * c) }
            2 -> { val x = r.nextInt(3, 15); val k = r.nextInt(2, 8); val m = r.nextInt(3, 25); build("$k·x + $m = ${k * x + m}\nCombien vaut x ?", x) }
            else -> { val p = listOf(10, 20, 25, 50).random(r); val n = r.nextInt(2, 13) * 20; build("$p % de $n = ?", n * p / 100) }
        }
    }

    private fun build(text: String, answer: Int): Question {
        val wrong = linkedSetOf<Int>()
        val deltas = listOf(-10, -2, -1, 1, 2, 3, 10, 11, -9).shuffled(random)
        for (d in deltas) {
            val v = answer + d
            if (v >= 0 && v != answer) wrong += v
            if (wrong.size == 3) break
        }
        return shuffled(text, answer.toString(), wrong.map { it.toString() }, "calcul", random)
    }
}
