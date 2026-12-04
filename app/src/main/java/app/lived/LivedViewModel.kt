package app.lived

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import app.lived.data.Dates
import app.lived.data.Item
import app.lived.data.LivedData
import app.lived.data.Notebook
import app.lived.data.Place
import app.lived.data.Sections
import kotlinx.coroutines.flow.StateFlow
import java.util.UUID

class LivedViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as LivedApplication).repository
    val data: StateFlow<LivedData> = repo.state

    /** The board's "pins dropping in" intro plays once per launch, not on every return. */
    var boardIntroPlayed = false

    /** A notification or widget tap waiting to be handled by the navigation host. */
    val pendingLink = kotlinx.coroutines.flow.MutableStateFlow<app.lived.system.DeepLink?>(null)

    fun setActive(notebookId: String) = repo.update { it.copy(activeNotebookId = notebookId) }

    fun setLived(itemId: String, lived: Boolean) = repo.update { Sections.setLived(it, itemId, lived, Dates.today()) }

    fun reorder(orderedIds: List<String>) = repo.update { Sections.reorder(it, orderedIds) }


    fun toggleFavourite(itemId: String) = repo.update { d ->
        d.copy(items = d.items.map { if (it.id == itemId) it.copy(favourite = !it.favourite) else it })
    }

    fun saveItem(item: Item) = repo.update { d ->
        val exists = d.items.any { it.id == item.id }
        d.copy(items = if (exists) d.items.map { if (it.id == item.id) item else it } else d.items + item)
    }

    fun deleteItem(itemId: String) = repo.update { d -> d.copy(items = d.items.filterNot { it.id == itemId }) }

    fun newItem(notebookId: String, title: String = ""): Item =
        Item(id = UUID.randomUUID().toString(), notebookId = notebookId, title = title, createdAt = System.currentTimeMillis())

    fun quickAdd(title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        saveItem(newItem(data.value.activeNotebookId, clean))
    }

    fun addNotebook(title: String, endsOn: Long?): String {
        val id = UUID.randomUUID().toString()
        repo.update { d ->
            val nb = Notebook(id, title.trim().ifEmpty { "New list" }, d.notebooks.size, endsOn, System.currentTimeMillis())
            d.copy(notebooks = listOf(nb) + d.notebooks, activeNotebookId = id)
        }
        return id
    }

    /** The how-it-works tour opened again from Settings. */
    val replayTour = kotlinx.coroutines.flow.MutableStateFlow(false)

    /**
     * Ends the tour. On a first run it can also name the first list and put the idea the user
     * wrote during the tour on it, so they start with something real.
     */
    fun finishTour(listTitle: String? = null, endsOn: Long? = null, firstIdea: String? = null) {
        replayTour.value = false
        repo.update { d ->
            var next = d.copy(tourSeen = true)
            if (listTitle != null) {
                val title = listTitle.trim().ifEmpty { "My list" }
                val only = d.notebooks.singleOrNull()?.takeIf { nb -> d.items.none { it.notebookId == nb.id } }
                next = if (only != null) {
                    next.copy(notebooks = listOf(only.copy(title = title, endsOn = endsOn)), activeNotebookId = only.id)
                } else {
                    val nb = Notebook(UUID.randomUUID().toString(), title, d.notebooks.size, endsOn, System.currentTimeMillis())
                    next.copy(notebooks = listOf(nb) + d.notebooks, activeNotebookId = nb.id)
                }
                firstIdea?.trim()?.takeIf { it.isNotEmpty() }?.let { idea ->
                    next = next.copy(items = next.items + newItem(next.activeNotebookId, idea))
                }
            }
            next
        }
    }

    fun setHaptics(on: Boolean) = repo.update { it.copy(hapticsEnabled = on) }
    fun setThemeMode(mode: String) = repo.update { it.copy(themeMode = mode) }
    fun setReminders(on: Boolean) = repo.update { it.copy(remindersEnabled = on) }
    fun setHapticStrength(value: Float) = repo.update { it.copy(hapticStrength = value.coerceIn(0.5f, 1.5f)) }

    suspend fun importPhoto(uri: Uri): String? = repo.importPhoto(uri)
    suspend fun geocode(query: String): Place? = repo.geocode(query)
    suspend fun placeAt(lat: Double, lng: Double): Place? = repo.placeAt(lat, lng)
    fun newPhotoFile() = repo.newPhotoFile()
    suspend fun exportTo(uri: Uri) = repo.exportTo(uri)
    suspend fun importFrom(uri: Uri) = repo.importFrom(uri)
}
