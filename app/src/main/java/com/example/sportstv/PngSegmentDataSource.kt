package com.example.sportstv

import android.graphics.BitmapFactory
import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import java.io.*
import java.nio.ByteBuffer
import java.util.zip.GZIPInputStream

/** Decode wrapped SBS and Streamer segments, passing ordinary media through. */
@androidx.media3.common.util.UnstableApi
internal class PngSegmentDataSource(private val upstream: DataSource) : DataSource by upstream {
    private var decoded: InputStream? = null

    override fun open(dataSpec: DataSpec): Long {
        val length = upstream.open(dataSpec)
        val raw = object : InputStream() {
            override fun read(): Int {
                val one = ByteArray(1)
                return if (read(one) < 0) -1 else one[0].toInt() and 255
            }
            override fun read(b: ByteArray, off: Int, len: Int) = upstream.read(b, off, len)
        }
        val input = PushbackInputStream(raw, 8)
        val prefix = ByteArray(8)
        var size = 0
        while (size < prefix.size) {
            val n = input.read(prefix, size, prefix.size - size)
            if (n < 0) break
            size += n
        }
        input.unread(prefix, 0, size)
        decoded = if (isPng(prefix, size) || isGif(prefix, size)) unpack(input) else input
        return if (isPng(prefix, size) || isGif(prefix, size)) C.LENGTH_UNSET.toLong() else length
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
        internal fun isPng(bytes: ByteArray, size: Int = bytes.size) = size >= 8 &&
            ByteBuffer.wrap(bytes).long == 0x89504E470D0A1A0AuL.toLong()

        internal fun isGif(bytes: ByteArray, size: Int = bytes.size) = size >= 6 &&
            bytes[0] == 'G'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() && bytes[3] == '8'.code.toByte() &&
            (bytes[4] == '7'.code.toByte() || bytes[4] == '9'.code.toByte()) && bytes[5] == 'a'.code.toByte()

        private fun gif(input: InputStream, width: Int, height: Int): InputStream {
            if (width !in 1..4096 || height !in 1..16384 || width.toLong() * height > 6_000_000)
                throw IOException("Invalid SBS GIF dimensions")
            val image = BitmapFactory.decodeStream(input) ?: throw IOException("Invalid SBS GIF image")
            val pixels = object : InputStream() {
                private val row = IntArray(width)
                private var x = width
                private var y = 0
                override fun read(): Int {
                    if (x == width) {
                        if (y == height) return -1
                        image.getPixels(row, 0, width, 0, y++, width, 1)
                        x = 0
                    }
                    val pixel = row[x++]
                    // GIF marks palette index 255 transparent. Android may discard its RGB.
                    if ((pixel ushr 24) == 0) return 255
                    val r = (pixel shr 16) and 255
                    if (r != ((pixel shr 8) and 255) || r != (pixel and 255))
                        throw IOException("Invalid SBS GIF palette")
                    return r
                }
            }
            return try {
                SbsGifPayload.decode(pixels, width * height)
            } finally {
                image.recycle()
            }
        }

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
            if (isGif(header.array())) {
                val little = header.order(java.nio.ByteOrder.LITTLE_ENDIAN)
                return gif(input, little.getShort(6).toInt() and 65535, little.getShort(8).toInt() and 65535)
            }
            if (!isPng(header.array())) return input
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
