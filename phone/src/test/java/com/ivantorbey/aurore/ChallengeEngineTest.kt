package com.ivantorbey.aurore

import com.ivantorbey.aurore.challenge.CalcGenerator
import com.ivantorbey.aurore.challenge.ChallengeEngine
import com.ivantorbey.aurore.challenge.ChallengeConfig
import com.ivantorbey.aurore.challenge.ChallengeStep
import com.ivantorbey.aurore.challenge.Level
import com.ivantorbey.aurore.challenge.QuestionBank
import com.ivantorbey.aurore.challenge.Stage
import com.ivantorbey.aurore.challenge.parsePhrases
import com.ivantorbey.aurore.challenge.parseQuestions
import com.ivantorbey.aurore.challenge.parseStrings
import com.ivantorbey.aurore.data.Reflection
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChallengeEngineTest {

    private fun asset(name: String) = File("src/main/assets/$name").readText()
    private val easy = parseQuestions(asset("questions_faciles.json"))
    private val hard = parseQuestions(asset("questions_exigeantes.json"))
    private val reflective = parseStrings(asset("reflexives.json"))

    private fun engine(seed: Int = 1) = ChallengeEngine(QuestionBank(easy, hard, Random(seed)), reflective, Random(seed))

    private fun ChallengeEngine.ask() = step as ChallengeStep.Ask

    @Test
    fun assetsAreComplete() {
        assertTrue(easy.size >= 50)
        assertTrue(hard.size >= 40)
        assertTrue(reflective.size >= 25)
        val phrases = parsePhrases(asset("phrases.json"))
        assertTrue(phrases.matin.size >= 25 && phrases.soir.size >= 25)
        (easy + hard).forEach { q -> assertEquals(q.q, 3, q.w.toSet().size); assertFalse(q.q, q.a in q.w) }
    }

    private fun config(vararg stages: Stage) = ChallengeConfig(stages.toSet())

    @Test
    fun allStages_runInFixedOrder() {
        val e = engine()
        e.start(config(Stage.REFLECT, Stage.HARD, Stage.WALK, Stage.EASY))
        assertEquals(listOf(Stage.WALK, Stage.EASY, Stage.HARD, Stage.REFLECT), e.stages)
        assertEquals(ChallengeStep.Walk(30), e.step)
        e.walkCompleted()
        assertEquals(Level.EASY, e.ask().level)
        assertEquals(1 to 2, e.ask().number to e.ask().total)
        assertTrue(e.answer(e.ask().question.answer))
        assertEquals(Level.HARD, e.ask().level)
        assertEquals(2 to 2, e.ask().number to e.ask().total)
        assertTrue(e.answer(e.ask().question.answer))
        assertTrue(e.step is ChallengeStep.Reflect)
        assertEquals(ChallengeStep.Done(Reflection.RATHER_YES), e.reflect(Reflection.RATHER_YES))
        assertEquals(4, e.index)
    }

    @Test
    fun withoutReflect_endsRightAfterLastQuestion() {
        val e = engine()
        e.start(config(Stage.HARD))
        assertEquals(Level.HARD, e.ask().level)
        assertEquals(1, e.ask().total)
        e.answer(e.ask().question.answer)
        assertEquals(ChallengeStep.Done(null), e.step)
    }

    @Test
    fun walkOnly_endsAfterWalk() {
        val e = engine()
        e.start(config(Stage.WALK))
        assertEquals(ChallengeStep.Done(null), e.walkCompleted())
    }

    @Test
    fun reflectOnly_startsWithReflect() {
        val e = engine()
        assertTrue(e.start(config(Stage.REFLECT)) is ChallengeStep.Reflect)
    }

    @Test
    fun emptyConfigFallsBackToEasyQuestion() {
        val e = engine()
        e.start(config())
        assertEquals(listOf(Stage.EASY), e.stages)
    }

    @Test
    fun wrongAnswerGivesNewQuestionOfSameLevel() {
        val e = engine(7)
        e.start(config(Stage.EASY, Stage.HARD))
        repeat(20) {
            val before = e.ask()
            val wrong = (before.question.answer + 1) % before.question.choices.size
            assertFalse(e.answer(wrong))
            val after = e.ask()
            assertEquals(before.level, after.level)
            assertEquals(before.number, after.number)
            assertNotEquals(before.question.text, after.question.text)
        }
        assertEquals(20, e.mistakes)
    }

    @Test
    fun skipWalk_replacesWalkWithEasyQuestion() {
        val e = engine()
        e.start(config(Stage.WALK, Stage.HARD, Stage.REFLECT))
        e.skipWalk()
        assertEquals(listOf(Stage.EASY, Stage.HARD, Stage.REFLECT), e.stages)
        assertEquals(Level.EASY, e.ask().level)
    }

    @Test
    fun skipWalk_whenEasyAlreadyPlanned_justDropsWalk() {
        val e = engine()
        e.start(config(Stage.WALK, Stage.EASY))
        e.skipWalk()
        assertEquals(listOf(Stage.EASY), e.stages)
    }

    @Test
    fun generatedCalculationsAreCorrectAndWellFormed() {
        val gen = CalcGenerator(Random(3))
        repeat(500) {
            val q = gen.generate(if (it % 2 == 0) Level.EASY else Level.HARD)
            assertEquals(4, q.choices.toSet().size)
            assertTrue(q.answer in q.choices.indices)
            // Vérifie la bonne réponse des calculs simples écrits « a op b = ? ».
            Regex("""^(\d+) ([+−×]) (\d+) = \?$""").find(q.text)?.let { m ->
                val (a, op, b) = m.destructured
                val expected = when (op) { "+" -> a.toInt() + b.toInt(); "−" -> a.toInt() - b.toInt(); else -> a.toInt() * b.toInt() }
                assertEquals(q.text, expected.toString(), q.choices[q.answer])
            }
        }
    }
}
