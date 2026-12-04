package app.lived.system

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import app.lived.BuildConfigInfo
import app.lived.data.Version
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

/**
 * Updates straight from Lived's GitHub releases: a light daily check for a newer version, then,
 * if the user says yes, download the APK, check it against the published SHA-256, and hand it to
 * Android's package installer, which shows its own "update this app?" prompt. Android only
 * accepts it if it's signed with the same key as the installed app.
 */
object Updates {
    private const val REPO = "JyotiPrakash769/lived"
    private const val PREFS = "updates"
    private const val CHECK_EVERY_MS = 12 * 60 * 60 * 1000L
    const val ACTION_INSTALL_STATUS = "app.lived.action.INSTALL_STATUS"

    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class GhAsset(val name: String, @SerialName("browser_download_url") val url: String, val size: Long = 0)

    @Serializable
    private data class GhRelease(
        @SerialName("tag_name") val tag: String,
        val name: String? = null,
        val body: String? = null,
        val draft: Boolean = false,
        val prerelease: Boolean = false,
        val assets: List<GhAsset> = emptyList(),
    )

    data class Release(val version: String, val notes: String, val apkUrl: String, val shaUrl: String?, val size: Long)

    /** Messages from the system installer (it answers asynchronously, through [InstallReceiver]). */
    val installProblem = MutableStateFlow<String?>(null)

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun enabled(context: Context) = prefs(context).getBoolean("enabled", true)
    fun setEnabled(context: Context, on: Boolean) = prefs(context).edit().putBoolean("enabled", on).apply()
    fun skipped(context: Context): String? = prefs(context).getString("skipped", null)
    fun skip(context: Context, version: String) = prefs(context).edit().putString("skipped", version).apply()

    /** True when an automatic check is due (on, and not checked in the last 12 hours). */
    fun due(context: Context): Boolean =
        enabled(context) && System.currentTimeMillis() - prefs(context).getLong("checkedAt", 0) > CHECK_EVERY_MS

    private fun open(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 20_000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", "Lived-Android")
        setRequestProperty("Accept", "application/vnd.github+json")
    }

    /**
     * The newest published release if it's newer than this install, null if this is the latest.
     * Throws when GitHub can't be reached.
     */
    suspend fun latest(context: Context): Release? = withContext(Dispatchers.IO) {
        val conn = open("https://api.github.com/repos/$REPO/releases/latest")
        val release = try {
            if (conn.responseCode != 200) error("GitHub answered ${conn.responseCode}")
            json.decodeFromString(GhRelease.serializer(), conn.inputStream.bufferedReader().use { it.readText() })
        } finally {
            conn.disconnect()
        }
        prefs(context).edit().putLong("checkedAt", System.currentTimeMillis()).apply()
        if (release.draft || release.prerelease) return@withContext null
        val current = BuildConfigInfo.versionName(context)
        if (!Version.isNewer(release.tag, current)) return@withContext null
        val apk = release.assets.firstOrNull { it.name.endsWith(".apk") } ?: return@withContext null
        val sha = release.assets.firstOrNull { it.name == apk.name + ".sha256" }
        Release(Version.clean(release.tag), tidy(release.body.orEmpty()), apk.url, sha?.url, apk.size)
    }

    /** Release notes are markdown; show them as plain lines. */
    private fun tidy(markdown: String): String = markdown.lines()
        .map { it.trim().removePrefix("#").removePrefix("#").removePrefix("#").trim().removePrefix(">").trim() }
        .map { it.replace("**", "").replace("`", "").replace(Regex("^[-*] "), "• ") }
        .filterNot { it.startsWith("Requires Android") || it.contains(".sha256") || it.matches(Regex("""Lived [0-9.]+""")) }
        .joinToString("\n")
        .replace(Regex("\n{3,}"), "\n\n")
        .trim()

    /** Downloads the APK with progress (0..1) and checks it against the published SHA-256. */
    suspend fun download(context: Context, release: Release, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val expected = release.shaUrl?.let { url ->
            val c = open(url)
            try {
                c.inputStream.bufferedReader().use { it.readText() }.trim().split(Regex("\\s+")).first().lowercase()
            } finally {
                c.disconnect()
            }
        }
        val dir = File(context.cacheDir, "updates").apply { deleteRecursively(); mkdirs() }
        val out = File(dir, "lived-${release.version}.apk")
        val digest = MessageDigest.getInstance("SHA-256")
        val conn = open(release.apkUrl).apply { setRequestProperty("Accept", "application/octet-stream") }
        try {
            if (conn.responseCode != 200) error("Download failed (${conn.responseCode})")
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: release.size
            var done = 0L
            conn.inputStream.use { input ->
                out.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        digest.update(buffer, 0, n)
                        done += n
                        if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
        } catch (e: Throwable) {
            out.delete()
            throw e
        } finally {
            conn.disconnect()
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        if (expected != null && expected != actual) {
            out.delete()
            error("The download didn’t match its checksum")
        }
        out
    }

    /** Android asks once whether Lived may install updates ("Install unknown apps"). */
    fun canInstall(context: Context) = context.packageManager.canRequestPackageInstalls()

    fun allowInstallsIntent(context: Context) =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))

    /** Hands the APK to the system installer, which shows its own confirmation. */
    fun install(context: Context, apk: File) {
        installProblem.value = null
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(apk.length())
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("lived.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val status = PendingIntent.getBroadcast(
                context, id,
                Intent(context, InstallReceiver::class.java).setAction(ACTION_INSTALL_STATUS),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
            session.commit(status.intentSender)
        }
    }
}

/** Hears back from the package installer: shows its prompt, or reports why it stopped. */
class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)?.let {
                    context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit // Android restarts Lived on the new version.
            PackageInstaller.STATUS_FAILURE_ABORTED -> Updates.installProblem.value = "Update cancelled."
            else -> Updates.installProblem.value = when (status) {
                PackageInstaller.STATUS_FAILURE_CONFLICT, PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ->
                    "Android couldn’t install this update over your copy of Lived."
                PackageInstaller.STATUS_FAILURE_STORAGE -> "Not enough space to install the update."
                else -> intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "The update didn’t install."
            }
        }
    }
}
