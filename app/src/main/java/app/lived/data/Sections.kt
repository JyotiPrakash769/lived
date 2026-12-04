package app.lived.data

/**
 * How a notebook page splits into "Up next" and "Lived". Pure, so it's unit-tested.
 *
 * [settling] holds items that were just ticked: they stay in Up next for a moment so the
 * stamp can land before they move down.
 */
object Sections {
    fun upNext(items: List<Item>, settling: Set<String> = emptySet()): List<Item> =
        items.filter { !it.lived || it.id in settling }.sortedWith(upNextOrder)

    fun lived(items: List<Item>, settling: Set<String> = emptySet()): List<Item> =
        items.filter { it.lived && it.id !in settling }.sortedWith(compareByDescending<Item> { it.livedOn }.thenByDescending { it.createdAt })

    val upNextOrder: Comparator<Item> = compareBy<Item> { it.position ?: it.createdAt.toDouble() }.thenBy { it.createdAt }

    /** Sets lived state explicitly, so a double tap can never flip it back. */
    fun setLived(data: LivedData, itemId: String, lived: Boolean, today: Long): LivedData =
        data.copy(
            items = data.items.map {
                when {
                    it.id != itemId -> it
                    lived && it.livedOn == null -> it.copy(livedOn = today)
                    !lived && it.livedOn != null -> it.copy(livedOn = null)
                    else -> it
                }
            },
        )

    /** Writes a new Up next order. Positions are spaced out so later inserts never collide. */
    fun reorder(data: LivedData, orderedIds: List<String>): LivedData {
        val rank = orderedIds.withIndex().associate { (i, id) -> id to (i + 1) * 1024.0 }
        return data.copy(items = data.items.map { item -> rank[item.id]?.let { item.copy(position = it) } ?: item })
    }

    /** Items whose lived date falls on today's month and day in an earlier year. */
    fun anniversaries(items: List<Item>, today: java.time.LocalDate): List<Item> =
        items.filter { item ->
            val d = item.livedOn?.let(java.time.LocalDate::ofEpochDay) ?: return@filter false
            d.year < today.year && d.monthValue == today.monthValue && d.dayOfMonth == today.dayOfMonth
        }

    /** Case-insensitive search across titles, notes and places. */
    fun search(data: LivedData, query: String): List<Item> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        return data.items.filter { item ->
            item.title.contains(q, true) || item.note.contains(q, true) || item.place?.label?.contains(q, true) == true
        }.sortedWith(compareBy<Item> { !it.title.contains(q, true) }.thenByDescending { it.livedOn ?: Long.MIN_VALUE })
    }
}
