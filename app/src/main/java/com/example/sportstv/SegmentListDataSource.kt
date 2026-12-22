package com.example.sportstv

import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException

/** Convert each refreshed live segment list to the HLS syntax expected by Media3. */
@androidx.media3.common.util.UnstableApi
internal class SegmentListDataSource(private val upstream: DataSource) : DataSource by upstream {
    private var content = ByteArrayInputStream(byteArrayOf())

    override fun open(dataSpec: DataSpec): Long {
        upstream.open(dataSpec)
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val n = upstream.read(buffer, 0, buffer.size)
            if (n < 0) break
            if (output.size() + n > 512 * 1024) throw IOException("Oversized live playlist")
            output.write(buffer, 0, n)
        }
        val bytes = try {
            FootyPlayer.playlist(output.toString("UTF-8")).toByteArray()
        } catch (e: Exception) {
            throw IOException("Invalid live playlist")
        }
        content = ByteArrayInputStream(bytes)
        return bytes.size.toLong()
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int) = content.read(buffer, offset, length)
}
