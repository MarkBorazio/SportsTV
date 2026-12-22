package com.example.sportstv

import android.graphics.BitmapFactory
import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import java.io.*
import java.nio.ByteBuffer
import java.util.zip.GZIPInputStream

/** Decode the two PNG video segment formats used by SBS and Streamer. */
@androidx.media3.common.util.UnstableApi
internal class PngSegmentDataSource(private val upstream: DataSource) : DataSource by upstream {
    private var decoded: InputStream? = null

    override fun open(dataSpec: DataSpec): Long {
        val length = upstream.open(dataSpec)
        if (upstream.responseHeaders.entries.none {
                it.key.equals("Content-Type", true) && it.value.any { v -> v.startsWith("image/png") }
            }) return length
        val input = object : InputStream() {
            override fun read(): Int {
                val one = ByteArray(1)
                return if (read(one) < 0) -1 else one[0].toInt() and 255
            }
            override fun read(b: ByteArray, off: Int, len: Int) = upstream.read(b, off, len)
        }
        decoded = unpack(input)
        return C.LENGTH_UNSET.toLong()
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        decoded?.read(buffer, offset, length) ?: upstream.read(buffer, offset, length)

    override fun close() {
        try {
            decoded?.close()
        } finally {
            decoded = null
            upstream.close()
        }
    }

    companion object {
        // Only buffer a packet at a time. The final 12 bytes are a PNG IEND chunk.
        private fun transportPackets(input: InputStream): InputStream = object : InputStream() {
            private val packet = ByteArray(188)
            private var position = packet.size
            private var ended = false
            private var started = false

            private fun ready(): Boolean {
                if (ended) return false
                if (position < packet.size) return true
                var n = 0
                while (n < packet.size) {
                    val count = input.read(packet, n, packet.size - n)
                    if (count < 0) break
                    n += count
                }
                if (started && n == 12 && ByteBuffer.wrap(packet).getLong(0) == 0x49454e44L) {
                    ended = true
                    return false
                }
                if (n != packet.size || packet[0] != 0x47.toByte())
                    throw IOException("Invalid transport packet")
                started = true
                position = 0
                return true
            }

            override fun read(): Int = if (ready()) packet[position++].toInt() and 255 else -1

            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (len == 0) return 0
                if (!ready()) return -1
                val count = minOf(len, packet.size - position)
                packet.copyInto(b, off, position, position + count)
                position += count
                return count
            }
        }

        internal fun unpack(source: InputStream): InputStream {
            val input = source.buffered()
            input.mark(32)
            val header = ByteBuffer.allocate(26)
            DataInputStream(input).readFully(header.array())
            input.reset()
            if (header.long != 0x89504E470D0A1A0AuL.toLong()) return input
            val width = header.getInt(16)
            val height = header.getInt(20)
            if (width !in 1..4096 || height !in 1..16384 || width.toLong() * height > 6_000_000)
                throw IOException("Invalid SBS segment dimensions")
            // Streamer inserts raw transport packets after the IDAT chunk of a 1x1 PNG.
            if (width == 1 && height == 1) {
                val prefix = ByteArray(63)
                DataInputStream(input).readFully(prefix)
                val meta = ByteBuffer.wrap(prefix)
                if (meta.getInt(33) != 18 || meta.getInt(37) != 0x49444154)
                    throw IOException("Unsupported PNG segment header")
                return transportPackets(input)
            }
            val image = BitmapFactory.decodeStream(input) ?: throw IOException("Invalid SBS image")
            val rgb = try {
                val bytes = ByteArray(width * height * 3)
                val row = IntArray(width)
                var i = 0
                for (y in 0 until height) {
                    image.getPixels(row, 0, width, 0, y, width, 1)
                    for (pixel in row) {
                        bytes[i++] = (pixel shr 16).toByte()
                        bytes[i++] = (pixel shr 8).toByte()
                        bytes[i++] = pixel.toByte()
                    }
                }
                bytes
            } finally {
                image.recycle()
            }
            // The provider places a short prefix and preview rows before the gzip member.
            val start = (0 until minOf(rgb.size - 3, 256 * 1024)).firstOrNull {
                rgb[it] == 31.toByte() && rgb[it+1] == 0x8b.toByte() && rgb[it+2] == 8.toByte()
            } ?: throw IOException("Missing SBS media payload")
            return GZIPInputStream(ByteArrayInputStream(rgb, start, rgb.size - start))
        }
    }
}
