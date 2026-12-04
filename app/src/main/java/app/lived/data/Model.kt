package app.lived.data

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Drawn pictures used by the how-it-works tour. */
@Serializable
enum class Scene { Aurora, Sea, Skating, Sauna, Market, Sunset, Kitchen, Snow }

@Immutable
@Serializable
data class Place(val name: String, val region: String = "", val lat: Double, val lng: Double) {
    val label: String get() = if (region.isBlank()) name else "$name, $region"
}

@Immutable
@Serializable
data class Item(
    val id: String,
    val notebookId: String,
    val title: String,
    /** Epoch day the item was lived; null while it's still on the to-do side. */
    val livedOn: Long? = null,
    val plannedFor: Long? = null,
    val place: Place? = null,
    val note: String = "",
    /** Absolute path of a photo copied into app storage. */
    val photo: String? = null,
    val scene: Scene? = null,
    val favourite: Boolean = false,
    val createdAt: Long = 0,
    /** Hand-set order in Up next (drag to reorder); null falls back to when it was added. */
    val position: Double? = null,
) {
    val lived: Boolean get() = livedOn != null
}

@Immutable
@Serializable
data class Notebook(
    val id: String,
    val title: String,
    val colorIndex: Int = 0,
    /** Epoch day the list ends (e.g. end of the season); null = no deadline. */
    val endsOn: Long? = null,
    val createdAt: Long = 0,
)

@Immutable
@Serializable
data class LivedData(
    val notebooks: List<Notebook>,
    val items: List<Item>,
    val activeNotebookId: String,
    val hapticsEnabled: Boolean = true,
    /** "system", "light" or "dark". */
    val themeMode: String = "system",
    /** Anniversary notifications ("A year ago today…"). */
    val remindersEnabled: Boolean = false,
    /** Haptic strength multiplier, 0.5–1.5. */
    val hapticStrength: Float = 1f,
    /** The how-it-works tour has been seen (or skipped). */
    val tourSeen: Boolean = false,
    /** The sample memories older versions shipped with have been removed. */
    val samplesCleared: Boolean = false,
) {
    val activeNotebook: Notebook get() = notebooks.firstOrNull { it.id == activeNotebookId } ?: notebooks.first()
    fun notebook(id: String?): Notebook? = notebooks.firstOrNull { it.id == id }
    fun itemsOf(notebookId: String): List<Item> = items.filter { it.notebookId == notebookId }
}

object Dates {
    fun today(): Long = LocalDate.now().toEpochDay()
    private val stampFormat = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())
    private val shortFormat = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
    private val dayFormat = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())

    fun stamp(day: Long): String = LocalDate.ofEpochDay(day).format(stampFormat)
    fun short(day: Long): String = LocalDate.ofEpochDay(day).format(shortFormat).uppercase(Locale.getDefault())
    fun weekday(day: Long): String = LocalDate.ofEpochDay(day).format(dayFormat)
    fun daysLeft(endsOn: Long): Long = endsOn - today()

    /** Winter ends with February, spring with May, summer with August, autumn with November. */
    fun endOfSeason(from: LocalDate = LocalDate.now()): LocalDate = when (from.monthValue) {
        12 -> LocalDate.of(from.year + 1, 2, 1).let { it.withDayOfMonth(it.lengthOfMonth()) }
        1, 2 -> LocalDate.of(from.year, 2, 1).let { it.withDayOfMonth(it.lengthOfMonth()) }
        in 3..5 -> LocalDate.of(from.year, 5, 31)
        in 6..8 -> LocalDate.of(from.year, 8, 31)
        else -> LocalDate.of(from.year, 11, 30)
    }

    fun endOfYear(from: LocalDate = LocalDate.now()): LocalDate = LocalDate.of(from.year, 12, 31)
}
