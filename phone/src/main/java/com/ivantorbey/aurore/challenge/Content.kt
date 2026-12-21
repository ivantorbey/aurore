package com.ivantorbey.aurore.challenge

import android.content.Context

/** Contenus hors ligne (assets), chargés une seule fois. */
class Content private constructor(
    val easy: List<RawQuestion>,
    val hard: List<RawQuestion>,
    val reflective: List<String>,
    val phrases: Phrases,
) {
    companion object {
        @Volatile
        private var instance: Content? = null

        fun get(context: Context): Content = instance ?: synchronized(this) {
            instance ?: load(context).also { instance = it }
        }

        private fun load(context: Context): Content {
            fun read(name: String) = context.assets.open(name).bufferedReader().use { it.readText() }
            return Content(
                easy = parseQuestions(read("questions_faciles.json")),
                hard = parseQuestions(read("questions_exigeantes.json")),
                reflective = parseStrings(read("reflexives.json")),
                phrases = parsePhrases(read("phrases.json")),
            )
        }
    }
}
