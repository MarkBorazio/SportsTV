package com.example.sportstv

import android.os.SystemClock
import java.net.URI
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import javax.net.ssl.HttpsURLConnection

/** Advisory only. Never prevent a viewer from retrying a failed listing. */
object Availability {
    enum class Status(val label: String) { LIVE("Live"), UNKNOWN(""), OFFLINE("Unavailable") }
    private data class Entry(val status: Status, val checked: Long = SystemClock.elapsedRealtime())
    private val results = ConcurrentHashMap<String, Entry>()
    private val pool = Executors.newFixedThreadPool(3)

    private fun recent(url: String) = results[url]?.takeIf {
        SystemClock.elapsedRealtime() - it.checked < if (it.status == Status.LIVE) 180_000L else 60_000L
    }

    fun invalidate() = results.clear()

    fun pending(channel: Channel) = recent(channel.url) == null
    fun status(channel: Channel) = recent(channel.url)?.status ?: Status.UNKNOWN
    fun sorted(items: List<Channel>): List<Channel> {
        val snapshot = items.associateWith(::status)
        return items.sortedBy { snapshot[it] }
    }

    fun record(url: String, live: Boolean) {
        if (channelFor(url) != null) results[url] = Entry(if (live) Status.LIVE else Status.OFFLINE)
    }

    fun check(items: List<Channel>, active: () -> Boolean, onChecked: (Channel) -> Unit) {
        val pending = items.filter { recent(it.url) == null }
        pending.forEach { channel ->
            pool.execute {
                if (!active()) return@execute
                val url = channel.url
                if (recent(url) == null) {
                    val previous = results[url]
                    val status = runCatching { inspect(Sources.resolve(url)) }.getOrDefault(Status.UNKNOWN)
                    val updated = Entry(status)
                    if (previous == null) results.putIfAbsent(url, updated)
                    else results.replace(url, previous, updated)
                }
                if (active()) onChecked(channel)
            }
        }
    }

    private fun inspect(stream: Stream): Status {
        var address = URI(stream.url)
        val origin = address.rawAuthority
        // A master playlist needs a media playlist before its availability can be assessed.
        repeat(3) {
            if (!validSource(address.toString())) return Status.UNKNOWN
            val connection = URL(address.toString()).openConnection() as HttpsURLConnection
            try {
                connection.connectTimeout = 4000
                connection.readTimeout = 4000
                connection.useCaches = false
                stream.headers.filterKeys { address.rawAuthority == origin || it.equals("User-Agent", true) }
                    .forEach { (name, value) -> connection.setRequestProperty(name, value) }
                when (connection.responseCode) {
                    404, 410 -> return Status.OFFLINE
                    200 -> {
                        val text = connection.inputStream.bufferedReader().use { it.readText() }
                        if (!text.trimStart().startsWith("#EXTM3U")) return Status.UNKNOWN
                        if ("#EXT-X-ENDLIST" in text) return Status.OFFLINE
                        if ("#EXTINF:" in text) return Status.LIVE
                        val lines = text.lineSequence().map(String::trim).toList()
                        val variant = lines.indexOfFirst { it.startsWith("#EXT-X-STREAM-INF:") }
                        if (variant < 0) return Status.UNKNOWN
                        val path = lines.drop(variant + 1).firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
                            ?: return Status.UNKNOWN
                        address = address.resolve(path)
                    }
                    else -> return Status.UNKNOWN
                }
            } finally {
                connection.disconnect()
            }
        }
        return Status.UNKNOWN
    }
}
