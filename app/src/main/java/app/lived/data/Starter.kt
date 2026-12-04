package app.lived.data

import java.time.LocalDate

/**
 * What a new install starts with: one empty list for the current season, and nothing else.
 * Also clears out the sample memories that versions before 0.4.0 shipped with.
 */
object Starter {
    private val sampleNotebookIds = setOf("winter", "summer", "places", "life")
    private val sampleItemId = Regex("""^s[0-9]+$""")

    fun seasonTitle(on: LocalDate = LocalDate.now()): String = when (on.monthValue) {
        12, 1, 2 -> "This winter"
        in 3..5 -> "This spring"
        in 6..8 -> "This summer"
        else -> "This autumn"
    }

    fun firstNotebook(on: LocalDate = LocalDate.now()) =
        Notebook("first", seasonTitle(on), 0, Dates.endOfSeason(on).toEpochDay(), System.currentTimeMillis())

    fun build(on: LocalDate = LocalDate.now()): LivedData {
        val nb = firstNotebook(on)
        return LivedData(notebooks = listOf(nb), items = emptyList(), activeNotebookId = nb.id, samplesCleared = true)
    }

    /** A sample item: one of the built-in ids, created at a tiny counter rather than a real time. */
    fun isSample(item: Item) = sampleItemId.matches(item.id) && item.createdAt < 10_000

    /**
     * Removes the old sample memories, and the sample lists if nothing of the user's is left in
     * them. Anything the user wrote themselves is kept, even inside a sample list.
     */
    fun clearSamples(data: LivedData, on: LocalDate = LocalDate.now()): LivedData {
        if (data.samplesCleared) return data
        val items = data.items.filterNot(::isSample)
        val used = items.map { it.notebookId }.toSet()
        var notebooks = data.notebooks.filter { it.id !in sampleNotebookIds || it.id in used }
        if (notebooks.isEmpty()) notebooks = listOf(firstNotebook(on))
        val active = data.activeNotebookId.takeIf { id -> notebooks.any { it.id == id } } ?: notebooks.first().id
        return data.copy(notebooks = notebooks, items = items, activeNotebookId = active, samplesCleared = true)
    }
}
