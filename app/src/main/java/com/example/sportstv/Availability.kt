package com.example.sportstv

import android.os.SystemClock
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

    fun status(channel: Channel) = recent(channel.url)?.status ?: Status.UNKNOWN
    fun sorted(items: List<Channel>): List<Channel> {
        val snapshot = items.associateWith(::status)
        return items.sortedBy { snapshot[it] }
    }

    fun record(url: String, live: Boolean) {
        if (channelFor(url) != null) results[url] = Entry(if (live) Status.LIVE else Status.OFFLINE)
    }

    fun check(items: List<Channel>, active: () -> Boolean, finished: () -> Unit) {
        val pending = items.filter { recent(it.url) == null }
        if (pending.isEmpty()) return
        val remaining = java.util.concurrent.atomic.AtomicInteger(pending.size)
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
                if (remaining.decrementAndGet() == 0 && active()) finished()
            }
        }
    }

    private fun inspect(stream: Stream): Status {
        val connection = URL(stream.url).openConnection() as HttpsURLConnection
        return try {
            connection.connectTimeout = 4000
            connection.readTimeout = 4000
            connection.useCaches = false
            stream.headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }
            when (connection.responseCode) {
                404, 410 -> Status.OFFLINE
                200 -> {
                    val text = connection.inputStream.bufferedReader().use { it.readText() }
                    if (text.trimStart().startsWith("#EXTM3U") && "#EXTINF:" in text &&
                        "#EXT-X-ENDLIST" !in text) Status.LIVE else Status.UNKNOWN
                }
                else -> Status.UNKNOWN
            }
        } finally {
            connection.disconnect()
        }
    }
}
