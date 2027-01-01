package com.example.sportstv

import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Toast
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

/** Downloads public GitHub releases and hands verified APKs to Android's installer. */
@Suppress("DEPRECATION")
internal class ReleaseUpdater(private val host: MainActivity) {
    private data class Release(
        val title: String, val date: String, val url: String, val size: Long, val digest: String?
    )

    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var task: Future<*>? = null
    private var cancelled = AtomicBoolean(false)
    private var dialog: AlertDialog? = null
    private var pendingInstall: File? = null
    private var closed = false
    private val directory get() = File(host.cacheDir, "updates")

    fun show() {
        cancelTask()
        val cancel = cancelled
        progress("Checking GitHub releases", cancel)
        task = worker.submit {
            try {
                val releases = fetchReleases()
                main.post {
                    if (!active(cancel)) return@post
                    dialog?.dismiss()
                    if (releases.isEmpty()) {
                        message("No signed APK releases are available yet. The repository owner must configure signing and publish a signed release.")
                    } else {
                        val labels = releases.mapIndexed { index, release ->
                            "${if (index == 0) "Latest · " else ""}${release.title}\n${release.date}"
                        }.toTypedArray()
                        dialog = AlertDialog.Builder(host)
                            .setTitle("GitHub releases")
                            .setItems(labels) { _, index -> download(releases[index]) }
                            .setNegativeButton("Cancel", null)
                            .show()
                    }
                }
            } catch (e: Exception) {
                main.post { if (active(cancel)) message("Could not load releases. Check your connection and try again.") }
            }
        }
    }

    private fun fetchReleases(): List<Release> {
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
            Release(item.optString("name").ifBlank { item.optString("tag_name") },
                item.optString("published_at").take(10), url, size,
                asset.optString("digest").takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:"))
        }
    }

    private fun download(release: Release) {
        cancelTask()
        val cancel = cancelled
        val bar = progress("Downloading ${release.title}", cancel)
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
                            while (true) {
                                if (cancel.get() || Thread.currentThread().isInterrupted) return@submit
                                val count = input.read(buffer)
                                if (count < 0) break
                                total += count
                                require(total <= release.size) { "Unexpected download size" }
                                output.write(buffer, 0, count)
                                digest.update(buffer, 0, count)
                                val percent = (total * 100 / release.size).toInt()
                                main.post { if (active(cancel)) bar.progress = percent }
                            }
                            require(total == release.size) { "Incomplete download" }
                        }
                    }
                } finally { connection.disconnect() }
                val hash = digest.digest().joinToString("") { "%02x".format(it) }
                require(release.digest == null || hash.equals(release.digest, ignoreCase = true)) { "Invalid download" }
                validateApk(part)
                val apk = File(directory, "sports-tv-$hash.apk")
                check(part.renameTo(apk)) { "Could not save APK" }
                main.post {
                    if (!active(cancel)) return@post
                    dialog?.dismiss()
                    dialog = AlertDialog.Builder(host).setTitle("Ready to install")
                        .setMessage("The APK matches this app's signing key. Android will ask you to confirm the update.")
                        .setPositiveButton("Install") { _, _ -> install(apk) }
                        .setNegativeButton("Cancel", null).show()
                }
            } catch (e: Exception) {
                main.post {
                    if (active(cancel)) {
                        val detail = if (e is java.io.IOException) "Download failed. Check your connection and try again."
                            else e.message ?: "Download failed. Please try again."
                        message(detail)
                    }
                }
            } finally { temporary?.delete() }
        }
    }

    private fun validateApk(file: File) {
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES
            else PackageManager.GET_SIGNATURES
        val archive = host.packageManager.getPackageArchiveInfo(file.absolutePath, flags)
            ?: error("The downloaded file is not a valid APK.")
        val installed = host.packageManager.getPackageInfo(host.packageName, flags)
        require(archive.packageName == host.packageName) { "This APK belongs to a different app." }
        require(signers(archive) == signers(installed) && signers(archive).isNotEmpty()) {
            "The signing key differs. Install the first build signed with the new key manually after uninstalling the old app. Uninstalling removes app data."
        }
        require(PackageInfoCompat.getLongVersionCode(archive) > PackageInfoCompat.getLongVersionCode(installed)) {
            "This release is the same build or older than the installed app."
        }
    }

    private fun signers(info: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= 28) info.signingInfo?.apkContentsSigners else info.signatures
        return signatures?.map { it.toCharsString() }?.toSet() ?: emptySet()
    }

    private fun install(apk: File) {
        if (Build.VERSION.SDK_INT >= 26 && !host.packageManager.canRequestPackageInstalls()) {
            pendingInstall = apk
            try {
                host.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${host.packageName}")))
            } catch (e: Exception) {
                pendingInstall = null
                message("Android could not open the installation permission screen.")
            }
            return
        }
        try {
            val uri = FileProvider.getUriForFile(host, "${host.packageName}.updates", apk)
            host.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        } catch (e: Exception) { message("Android could not open the package installer.") }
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
                url = URL(url, location ?: error("Invalid redirect"))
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

    private fun progress(title: String, cancel: AtomicBoolean): ProgressBar {
        dialog?.dismiss()
        val bar = ProgressBar(host, null, android.R.attr.progressBarStyleHorizontal).apply {
            isIndeterminate = title.startsWith("Checking")
            max = 100
        }
        val box = LinearLayout(host).apply {
            setPadding(host.dp(24), host.dp(20), host.dp(24), host.dp(12))
            addView(bar, ViewGroup.LayoutParams(-1, -2))
        }
        dialog = AlertDialog.Builder(host).setTitle(title).setView(box)
            .setNegativeButton("Cancel") { _, _ -> cancel.set(true) }
            .setOnCancelListener { cancel.set(true) }.show()
        return bar
    }

    private fun message(text: String) {
        dialog?.dismiss()
        dialog = AlertDialog.Builder(host).setTitle("App updates").setMessage(text)
            .setPositiveButton("OK", null).show()
    }

    private fun active(cancel: AtomicBoolean) = !closed && !cancel.get() && !host.isFinishing && !host.isDestroyed

    private fun cancelTask() {
        cancelled.set(true)
        task?.cancel(true)
        cancelled = AtomicBoolean(false)
        dialog?.dismiss()
    }

    fun close() {
        closed = true
        cancelTask()
        main.removeCallbacksAndMessages(null)
        worker.shutdownNow()
        pendingInstall = null
    }

    companion object { private const val MAX_APK_BYTES = 250L * 1024 * 1024 }
}
