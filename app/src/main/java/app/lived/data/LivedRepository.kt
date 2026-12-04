package app.lived.data

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume

/**
 * Local-first store: everything lives in one JSON file in app storage, exposed as a
 * StateFlow. Writes are debounced and done off the main thread, so the UI never waits on disk.
 */
class LivedRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val file = File(context.filesDir, "lived.json")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(load())
    val state: StateFlow<LivedData> = _state.asStateFlow()

    init {
        scope.launch {
            _state.drop(1).collectLatest { snapshot ->
                delay(250)
                val tmp = File(file.parentFile, "lived.json.tmp")
                tmp.writeText(json.encodeToString(LivedData.serializer(), snapshot))
                if (!tmp.renameTo(file)) {
                    file.delete()
                    tmp.renameTo(file)
                }
            }
        }
    }

    private fun load(): LivedData =
        runCatching { json.decodeFromString(LivedData.serializer(), file.readText()) }
            .getOrNull()
            ?.takeIf { it.notebooks.isNotEmpty() }
            ?: SampleData.build()

    fun update(transform: (LivedData) -> LivedData) = _state.update(transform)

    /** Copies a picked photo into private storage so it survives the gallery changing. */
    suspend fun importPhoto(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "photos").apply { mkdirs() }
            val out = File(dir, "${UUID.randomUUID()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                out.outputStream().use { input.copyTo(it) }
            } ?: return@runCatching null
            out.absolutePath
        }.getOrNull()
    }

    /** On-device place lookup (no API key needed). */
    suspend fun geocode(query: String): Place? {
        if (query.isBlank() || !Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())
        val address: Address = suspendCancellableCoroutine { cont ->
            geocoder.getFromLocationName(query, 1, object : Geocoder.GeocodeListener {
                override fun onGeocode(addresses: MutableList<Address>) {
                    if (cont.isActive) cont.resume(addresses.firstOrNull())
                }

                override fun onError(errorMessage: String?) {
                    if (cont.isActive) cont.resume(null)
                }
            })
        } ?: return null
        val name = address.locality ?: address.featureName ?: query
        return Place(
            name = name,
            region = address.countryName ?: address.adminArea.orEmpty(),
            lat = address.latitude,
            lng = address.longitude,
        )
    }
}
