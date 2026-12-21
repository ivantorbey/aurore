package com.ivantorbey.aurore.data

import android.content.Context
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class Reflection(val label: String) { YES("Oui"), RATHER_YES("Plutôt oui"), NO("Non") }

@Serializable
data class HistoryEntry(
    val at: Long,
    val kind: String,
    val path: String,
    val prompt: String,
    val answer: String,
    val durationSec: Long,
)

/** Historique des réponses réflexives : un simple fichier JSON local (quelques Ko par an). */
class History(context: Context) {
    private val file = File(context.filesDir, "history.json")
    private val json = Json { ignoreUnknownKeys = true }

    @Synchronized
    fun all(): List<HistoryEntry> = runCatching {
        if (file.exists()) json.decodeFromString<List<HistoryEntry>>(file.readText()) else emptyList()
    }.getOrDefault(emptyList())

    @Synchronized
    fun add(entry: HistoryEntry) {
        val list = (all() + entry).takeLast(MAX_ENTRIES)
        val tmp = File(file.parentFile, "history.json.tmp")
        tmp.writeText(json.encodeToString(list))
        tmp.renameTo(file)
    }

    private companion object {
        const val MAX_ENTRIES = 1000
    }
}
