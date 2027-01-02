package com.example.sportstv

import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.atomic.AtomicBoolean

internal data class UpdateRelease(
    val title: String, val date: String, val build: Long?, val url: String, val size: Long, val digest: String?
)

internal sealed interface UpdateDialogState {
    data class Loading(val title: String, val progress: Int? = null) : UpdateDialogState
    data class Releases(val releases: List<UpdateRelease>) : UpdateDialogState
    data class Actions(val release: UpdateRelease) : UpdateDialogState
    data class Ready(val file: File, val build: Long) : UpdateDialogState
    data class Notice(val title: String, val message: String, val saveFile: File? = null) : UpdateDialogState
}

/** Downloads public releases and hands verified APKs to Android's installer or document picker. */
@Suppress("DEPRECATION")
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal class ReleaseUpdater(private val host: MainActivity) {
    var state: UpdateDialogState? by mutableStateOf(null)
        private set

    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var task: Future<*>? = null
    private var cancelled = AtomicBoolean(false)
    private var releases = emptyList<UpdateRelease>()
    private var pendingInstall: File? = null
    private var pendingExport: File? = null
    private var closed = false
    private val directory get() = File(host.cacheDir, "updates")

    fun show() {
        stopTask()
        val cancel = cancelled
        state = UpdateDialogState.Loading("Checking GitHub releases")
        task = worker.submit {
            try {
                val releases = fetchReleases()
                post(cancel) {
                    this.releases = releases
                    state = if (releases.isEmpty()) UpdateDialogState.Notice("No releases",
                        "No signed APK releases are available yet.") else UpdateDialogState.Releases(releases)
                }
            } catch (e: Exception) {
                post(cancel) { state = UpdateDialogState.Notice("Could not load releases",
                    "Check your connection and try again.") }
            }
        }
    }

    fun installedBuild(): Long = BuildNumbers.display(PackageInfoCompat.getLongVersionCode(installedInfo()))

    fun select(release: UpdateRelease) { state = UpdateDialogState.Actions(release) }

    fun backToReleases() { state = UpdateDialogState.Releases(releases) }

    private fun fetchReleases(): List<UpdateRelease> {
        val connection = connect("https://api.github.com/repos/MarkBorazio/SportsTV/releases?per_page=50")
        val data = try {
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally { connection.disconnect() }
        val json = JSONArray(data)
        return (0 until json.length()).mapNotNull { index ->
            val item = json.getJSONObject(index)
            if (item.optBoolean("draft")) return@mapNotNull null
            val assets = item.optJSONArray("assets") ?: return@mapNotNull null
            val asset = (0 until assets.length()).map { assets.getJSONObject(it) }
                .firstOrNull { it.optString("name") == "sports-tv.apk" } ?: return@mapNotNull null
            val url = asset.optString("browser_download_url")
            val size = asset.optLong("size")
            if (!url.startsWith("https://github.com/MarkBorazio/SportsTV/releases/download/") ||
                size !in 1..MAX_APK_BYTES) return@mapNotNull null
            val build = BuildNumbers.release(item.optString("tag_name"))
            UpdateRelease(build?.let { "Sports TV build $it" } ?: item.optString("name"),
                item.optString("published_at").take(10), build, url, size,
                asset.optString("digest").takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:"))
        }.sortedWith(compareByDescending<UpdateRelease> { it.build ?: Long.MIN_VALUE })
    }

    fun download(release: UpdateRelease, forInstall: Boolean) {
        stopTask()
        val cancel = cancelled
        state = UpdateDialogState.Loading("Downloading ${release.title}", 0)
        task = worker.submit {
            var temporary: File? = null
            try {
                directory.mkdirs()
                val part = File.createTempFile("download-", ".part", directory)
                temporary = part
                val digest = MessageDigest.getInstance("SHA-256")
                val connection = connect(release.url)
                try {
                    connection.inputStream.use { input ->
                        part.outputStream().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var total = 0L
                            var lastPercent = -1
                            while (true) {
                                if (cancel.get() || Thread.currentThread().isInterrupted) return@submit
                                val count = input.read(buffer)
                                if (count < 0) break
                                total += count
                                require(total <= release.size) { "Unexpected download size." }
                                output.write(buffer, 0, count)
                                digest.update(buffer, 0, count)
                                val percent = (total * 100 / release.size).toInt()
                                if (percent != lastPercent) {
                                    lastPercent = percent
                                    post(cancel) { state = UpdateDialogState.Loading("Downloading ${release.title}", percent) }
                                }
                            }
                            require(total == release.size) { "Incomplete download." }
                        }
                    }
                } finally { connection.disconnect() }
                val hash = digest.digest().joinToString("") { "%02x".format(it) }
                require(release.digest == null || hash.equals(release.digest, ignoreCase = true)) {
                    "The downloaded APK failed its integrity check."
                }
                val archive = packageInfo(part)
                require(archive.packageName == host.packageName) { "This APK belongs to a different app." }
                val build = BuildNumbers.display(PackageInfoCompat.getLongVersionCode(archive))
                val apk = File(directory, "sports-tv-$hash.apk")
                check(part.renameTo(apk)) { "Could not save the APK." }
                post(cancel) {
                    if (!forInstall) {
                        export(apk)
                    } else {
                        val installed = installedInfo()
                        val archiveCode = PackageInfoCompat.getLongVersionCode(archive)
                        val installedCode = PackageInfoCompat.getLongVersionCode(installed)
                        state = when {
                            archiveCode < installedCode -> UpdateDialogState.Notice("Older build",
                                "Android normally blocks downgrades. Download this APK, uninstall Sports TV, then install the older APK. Uninstalling removes local app data.", apk)
                            archiveCode == installedCode -> UpdateDialogState.Notice("Already installed",
                                "This build is already installed. You can still save the APK.", apk)
                            signers(archive).isEmpty() || signers(archive) != signers(installed) ->
                                UpdateDialogState.Notice("Different signing key",
                                    "Android cannot install this over the current app. Save the APK, then uninstall and install it manually. Uninstalling removes local app data.", apk)
                            else -> UpdateDialogState.Ready(apk, build)
                        }
                    }
                }
            } catch (e: Exception) {
                post(cancel) {
                    val detail = if (e is java.io.IOException) "Download failed. Check your connection and try again."
                        else e.message ?: "Download failed. Please try again."
                    state = UpdateDialogState.Notice("Download failed", detail)
                }
            } finally { temporary?.delete() }
        }
    }

    private fun flags() = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES
        else PackageManager.GET_SIGNATURES

    private fun packageInfo(file: File): PackageInfo =
        host.packageManager.getPackageArchiveInfo(file.absolutePath, flags())
            ?: error("The downloaded file is not a valid APK.")

    private fun installedInfo() = host.packageManager.getPackageInfo(host.packageName, flags())

    private fun signers(info: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= 28) info.signingInfo?.apkContentsSigners else info.signatures
        return signatures?.map { it.toCharsString() }?.toSet() ?: emptySet()
    }

    fun export(file: File) {
        pendingExport = file
        state = null
        val build = runCatching { BuildNumbers.display(PackageInfoCompat.getLongVersionCode(packageInfo(file))) }.getOrNull()
        try {
            host.chooseApkDestination("sports-tv-build-${build ?: "release"}.apk")
        } catch (e: Exception) {
            pendingExport = null
            state = UpdateDialogState.Notice("Cannot save APK", "Android could not open the file picker.")
        }
    }

    fun pendingExportName() = pendingExport?.name

    fun restoreExport(name: String?) {
        if (name != null && Regex("sports-tv-[a-f0-9]{64}\\.apk").matches(name))
            pendingExport = File(directory, name).takeIf { it.isFile }
    }

    fun saveTo(uri: Uri?) {
        val file = pendingExport
        pendingExport = null
        if (uri == null || file == null) return
        stopTask()
        val cancel = cancelled
        state = UpdateDialogState.Loading("Saving APK")
        task = worker.submit {
            try {
                val output = host.contentResolver.openOutputStream(uri) ?: error("Could not open the destination.")
                output.use { target -> file.inputStream().use { it.copyTo(target) } }
                post(cancel) { state = UpdateDialogState.Notice("APK saved", "The APK was saved to your chosen location.") }
            } catch (e: Exception) {
                post(cancel) { state = UpdateDialogState.Notice("Cannot save APK", "Choose another location and try again.") }
            }
        }
    }

    fun install(apk: File) {
        if (Build.VERSION.SDK_INT >= 26 && !host.packageManager.canRequestPackageInstalls()) {
            pendingInstall = apk
            try {
                host.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${host.packageName}")))
            } catch (e: Exception) {
                pendingInstall = null
                state = UpdateDialogState.Notice("Installation unavailable", "Android could not open the installation permission screen.")
            }
            return
        }
        try {
            val uri = FileProvider.getUriForFile(host, "${host.packageName}.updates", apk)
            host.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        } catch (e: Exception) {
            state = UpdateDialogState.Notice("Installation unavailable", "Android could not open the package installer.", apk)
        }
    }

    fun resume() {
        val apk = pendingInstall ?: return
        pendingInstall = null
        if (Build.VERSION.SDK_INT < 26 || host.packageManager.canRequestPackageInstalls()) install(apk)
        else Toast.makeText(host, "Allow installs from Sports TV to continue.", Toast.LENGTH_LONG).show()
    }

    private fun connect(address: String): HttpURLConnection {
        var url = URL(address)
        repeat(6) {
            require(url.protocol == "https" && url.host in setOf("api.github.com", "github.com",
                "release-assets.githubusercontent.com", "objects.githubusercontent.com", "github-releases.githubusercontent.com")) {
                "Unexpected download address."
            }
            val connection = (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15000
                readTimeout = 30000
                setRequestProperty("User-Agent", "SportsTV-Android")
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            val status = connection.responseCode
            if (status in 300..399) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                url = URL(url, location ?: error("Invalid redirect."))
            } else {
                if (status !in 200..299) {
                    connection.disconnect()
                    error("GitHub returned HTTP $status. Try again later.")
                }
                return connection
            }
        }
        error("Too many redirects.")
    }

    private fun post(cancel: AtomicBoolean, action: () -> Unit) {
        main.post { if (!closed && !cancel.get() && !host.isFinishing && !host.isDestroyed) action() }
    }

    private fun stopTask() {
        cancelled.set(true)
        task?.cancel(true)
        cancelled = AtomicBoolean(false)
    }

    fun dismiss() {
        stopTask()
        state = null
    }

    fun close() {
        closed = true
        dismiss()
        main.removeCallbacksAndMessages(null)
        worker.shutdownNow()
        pendingInstall = null
        pendingExport = null
    }

    companion object { private const val MAX_APK_BYTES = 250L * 1024 * 1024 }
}
