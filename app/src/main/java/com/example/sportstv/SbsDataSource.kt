package com.example.sportstv

import android.graphics.BitmapFactory
import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import java.io.*
import java.nio.ByteBuffer
import java.util.zip.GZIPInputStream

/** Some SBS segments carry gzip-compressed MPEG-TS in the RGB channels of a PNG. */
@androidx.media3.common.util.UnstableApi
internal class SbsDataSource(private val upstream: DataSource) : DataSource by upstream {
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
