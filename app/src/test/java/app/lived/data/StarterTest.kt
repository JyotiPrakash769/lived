package app.lived.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StarterTest {
    private val day = LocalDate.of(2026, 12, 4)

    @Test fun freshInstallHasOneEmptyListForTheSeason() {
        val d = Starter.build(day)
        assertEquals(listOf("This winter"), d.notebooks.map { it.title })
        assertTrue(d.items.isEmpty())
        assertFalse(d.tourSeen)
        assertTrue(d.samplesCleared)
    }

    @Test fun clearsSamplesButKeepsWhatTheUserWrote() {
        val old = LivedData(
            notebooks = listOf(Notebook("winter", "This winter"), Notebook("summer", "Summer"), Notebook("mine", "Mine")),
            items = listOf(
                Item("s1", "winter", "Northern lights", createdAt = 1),
                Item("s2", "summer", "Carbonara", createdAt = 2),
                Item("u1", "winter", "My own idea", createdAt = 1_765_000_000_000),
            ),
            activeNotebookId = "summer",
        )
        val d = Starter.clearSamples(old, day)
        assertEquals(listOf("u1"), d.items.map { it.id })
        assertEquals(listOf("winter", "mine"), d.notebooks.map { it.id })
        assertEquals("winter", d.activeNotebookId)
        assertTrue(d.samplesCleared)
        assertEquals(d, Starter.clearSamples(d, day))
    }

    @Test fun onlySamplesLeavesOneFreshList() {
        val old = LivedData(listOf(Notebook("life", "Life list")), listOf(Item("s9", "life", "x", createdAt = 9)), "life")
        val d = Starter.clearSamples(old, day)
        assertEquals(listOf("first"), d.notebooks.map { it.id })
        assertTrue(d.items.isEmpty())
    }
}
