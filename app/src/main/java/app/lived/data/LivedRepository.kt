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
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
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
            ?.let { Starter.clearSamples(it) }
            ?: Starter.build()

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

    /**
     * Writes a backup zip: lived.json plus every photo. Photo paths inside are stored as
     * bare file names so the backup restores on any phone.
     */
    suspend fun exportTo(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val snapshot = _state.value
            val portable = snapshot.copy(items = snapshot.items.map { it.copy(photo = it.photo?.let { p -> File(p).name }) })
            context.contentResolver.openOutputStream(uri)?.use { out ->
                ZipOutputStream(out.buffered()).use { zip ->
                    zip.putNextEntry(ZipEntry(BACKUP_JSON))
                    zip.write(json.encodeToString(LivedData.serializer(), portable).toByteArray())
                    zip.closeEntry()
                    snapshot.items.mapNotNull { it.photo }.map(::File).filter { it.exists() }.distinctBy { it.name }.forEach { photo ->
                        zip.putNextEntry(ZipEntry("photos/${photo.name}"))
                        photo.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
            } ?: error("no output")
            true
        }.getOrDefault(false)
    }

    /** Restores a backup zip made by [exportTo], replacing everything currently in the app. */
    suspend fun importFrom(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val photosDir = File(context.filesDir, "photos").apply { mkdirs() }
            var restored: LivedData? = null
            context.contentResolver.openInputStream(uri)?.use { input ->
                ZipInputStream(input.buffered()).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        when {
                            entry.name == BACKUP_JSON ->
                                restored = json.decodeFromString(LivedData.serializer(), zip.readBytes().decodeToString())
                            entry.name.startsWith("photos/") && !entry.isDirectory -> {
                                // Only take the bare file name, so a crafted zip can't write outside photos/.
                                val name = File(entry.name).name
                                if (name.isNotBlank()) File(photosDir, name).outputStream().use { zip.copyTo(it) }
                            }
                        }
                    }
                }
            } ?: error("no input")
            val data = restored?.takeIf { it.notebooks.isNotEmpty() }?.let { Starter.clearSamples(it).copy(tourSeen = true) }
                ?: error("not a Lived backup")
            _state.value = data.copy(
                items = data.items.map { item ->
                    item.copy(photo = item.photo?.let { File(photosDir, File(it).name).takeIf(File::exists)?.absolutePath })
                },
            )
            true
        }.getOrDefault(false)
    }

    /** Reverse lookup for a photo's GPS position. */
    suspend fun placeAt(lat: Double, lng: Double): Place? {
        if (!Geocoder.isPresent()) return Place("Pinned spot", "", lat, lng)
        val address: Address? = suspendCancellableCoroutine { cont ->
            Geocoder(context, Locale.getDefault()).getFromLocation(lat, lng, 1, object : Geocoder.GeocodeListener {
                override fun onGeocode(addresses: MutableList<Address>) {
                    if (cont.isActive) cont.resume(addresses.firstOrNull())
                }

                override fun onError(errorMessage: String?) {
                    if (cont.isActive) cont.resume(null)
                }
            })
        }
        return Place(
            name = address?.locality ?: address?.subAdminArea ?: address?.featureName ?: "Pinned spot",
            region = address?.countryName.orEmpty(),
            lat = lat,
            lng = lng,
        )
    }

    /** A fresh file in private storage for the camera to write into. */
    fun newPhotoFile(): File = File(File(context.filesDir, "photos").apply { mkdirs() }, "${UUID.randomUUID()}.jpg")

    private companion object {
        const val BACKUP_JSON = "lived.json"
    }
}
