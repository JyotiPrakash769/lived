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
import androidx.lifecycle.viewModelScope
import app.lived.system.Updates
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.io.File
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

    // ── Updates ──────────────────────────────────────────────────────────────

    sealed interface Update {
        val release: Updates.Release
        data class Available(override val release: Updates.Release) : Update
        data class Downloading(override val release: Updates.Release, val progress: Float) : Update
        /** Downloaded and checked; waiting for the user to let Lived install updates. */
        data class NeedsPermission(override val release: Updates.Release, val apk: File) : Update
        data class Installing(override val release: Updates.Release) : Update
        data class Failed(override val release: Updates.Release, val message: String) : Update
    }

    enum class CheckResult { Found, UpToDate, Offline }

    /** The update on offer, or null when there's nothing to show. */
    val update = MutableStateFlow<Update?>(null)
    private var downloadJob: Job? = null

    init {
        viewModelScope.launch {
            Updates.installProblem.collect { problem ->
                val current = update.value
                if (problem != null && current != null) update.value = Update.Failed(current.release, problem)
            }
        }
    }

    /** The quiet check on launch: at most twice a day, and never for a version the user skipped. */
    fun checkForUpdatesIfDue() {
        val app = getApplication<Application>()
        if (update.value != null || !Updates.due(app)) return
        viewModelScope.launch {
            val found = runCatching { Updates.latest(app) }.getOrNull() ?: return@launch
            if (found.version != Updates.skipped(app)) update.value = Update.Available(found)
        }
    }

    /** "Check now" in Settings. */
    suspend fun checkForUpdatesNow(): CheckResult {
        val found = runCatching { Updates.latest(getApplication()) }.getOrElse { return CheckResult.Offline }
            ?: return CheckResult.UpToDate
        update.value = Update.Available(found)
        return CheckResult.Found
    }

    fun startUpdate() {
        val release = update.value?.release ?: return
        val app = getApplication<Application>()
        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            update.value = Update.Downloading(release, 0f)
            val apk = runCatching {
                Updates.download(app, release) { p -> update.value = Update.Downloading(release, p) }
            }.getOrElse {
                if (it is kotlinx.coroutines.CancellationException) throw it
                update.value = Update.Failed(release, it.message ?: "The download didn't finish.")
                return@launch
            }
            install(release, apk)
        }
    }

    private fun install(release: Updates.Release, apk: File) {
        val app = getApplication<Application>()
        if (!Updates.canInstall(app)) {
            update.value = Update.NeedsPermission(release, apk)
            return
        }
        update.value = Update.Installing(release)
        runCatching { Updates.install(app, apk) }.onFailure {
            update.value = Update.Failed(release, it.message ?: "The update didn't install.")
        }
    }

    /** Back from "Install unknown apps": carry on if the user allowed it. */
    fun resumeUpdate() {
        val waiting = update.value as? Update.NeedsPermission ?: return
        if (Updates.canInstall(getApplication())) install(waiting.release, waiting.apk)
    }

    fun laterUpdate() {
        downloadJob?.cancel()
        update.value = null
    }

    fun skipUpdate() {
        update.value?.let { Updates.skip(getApplication(), it.release.version) }
        laterUpdate()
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
