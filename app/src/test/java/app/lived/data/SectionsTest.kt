package app.lived.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SectionsTest {
    private val today = LocalDate.of(2026, 12, 4).toEpochDay()

    private fun item(id: String, created: Long, livedOn: Long? = null, position: Double? = null) =
        Item(id = id, notebookId = "nb", title = id, livedOn = livedOn, createdAt = created, position = position)

    private fun data(vararg items: Item) = LivedData(listOf(Notebook("nb", "List")), items.toList(), "nb")

    @Test fun doubleTickStaysLived() {
        var d = data(item("a", 1), item("b", 2))
        d = Sections.setLived(d, "a", true, today)
        d = Sections.setLived(d, "a", true, today + 1) // second tap must not flip it back or change the date
        assertEquals(today, d.items.first { it.id == "a" }.livedOn)
        assertNull(d.items.first { it.id == "b" }.livedOn)
    }

    @Test fun rapidTicksOfDifferentItemsAllLand() {
        var d = data(item("a", 1), item("b", 2), item("c", 3))
        listOf("a", "b", "c").forEach { d = Sections.setLived(d, it, true, today) }
        assertTrue(d.items.all { it.lived })
    }

    @Test fun untickClearsDate() {
        var d = data(item("a", 1, livedOn = today))
        d = Sections.setLived(d, "a", false, today)
        assertNull(d.items.single().livedOn)
        d = Sections.setLived(d, "a", false, today)
        assertNull(d.items.single().livedOn)
    }

    @Test fun settlingItemStaysInUpNextUntilReleased() {
        val d = Sections.setLived(data(item("a", 1), item("b", 2)), "a", true, today)
        assertEquals(listOf("a", "b"), Sections.upNext(d.items, setOf("a")).map { it.id })
        assertTrue(Sections.lived(d.items, setOf("a")).isEmpty())
        assertEquals(listOf("b"), Sections.upNext(d.items).map { it.id })
        assertEquals(listOf("a"), Sections.lived(d.items).map { it.id })
    }

    @Test fun reorderSticksAndNewItemsGoLast() {
        var d = data(item("a", 1), item("b", 2), item("c", 3))
        d = Sections.reorder(d, listOf("c", "a", "b"))
        d = d.copy(items = d.items + item("new", System.currentTimeMillis()))
        assertEquals(listOf("c", "a", "b", "new"), Sections.upNext(d.items).map { it.id })
    }

    @Test fun livedNewestFirst() {
        val d = data(item("old", 1, livedOn = today - 10), item("new", 2, livedOn = today))
        assertEquals(listOf("new", "old"), Sections.lived(d.items).map { it.id })
    }

    @Test fun anniversariesOnlyEarlierYearsSameDay() {
        val now = LocalDate.of(2026, 4, 25)
        val items = listOf(
            item("lastYear", 1, livedOn = LocalDate.of(2025, 4, 25).toEpochDay()),
            item("today", 2, livedOn = now.toEpochDay()),
            item("otherDay", 3, livedOn = LocalDate.of(2025, 4, 24).toEpochDay()),
            item("todo", 4),
        )
        assertEquals(listOf("lastYear"), Sections.anniversaries(items, now).map { it.id })
    }

    @Test fun searchMatchesTitleNoteAndPlace() {
        val d = data(
            item("Swim", 1).copy(note = "cold sea"),
            item("Lighthouse", 2).copy(place = Place("Sintra", "Portugal", 0.0, 0.0)),
        )
        assertEquals(listOf("Swim"), Sections.search(d, "SEA").map { it.id })
        assertEquals(listOf("Lighthouse"), Sections.search(d, "portugal").map { it.id })
        assertTrue(Sections.search(d, "  ").isEmpty())
    }
}
