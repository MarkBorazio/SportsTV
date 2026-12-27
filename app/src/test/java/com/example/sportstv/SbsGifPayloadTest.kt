package com.example.sportstv

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.IOException
import java.util.zip.GZIPOutputStream
import org.junit.Assert.*
import org.junit.Test

class SbsGifPayloadTest {
    private fun envelope(media: ByteArray): ByteArray {
        val compressed = ByteArrayOutputStream().also { bytes ->
            GZIPOutputStream(bytes).use { it.write(media) }
        }.toByteArray()
        val result = ByteArrayOutputStream()
        DataOutputStream(result).apply {
            writeBytes("TIKTIKGF")
            writeInt(compressed.size)
            for (byte in compressed) when (byte.toInt() and 255) {
                255 -> { writeByte(255); writeByte(1) }
                49 -> { writeByte(255); writeByte(2) }
                else -> writeByte(byte.toInt())
            }
        }
        return result.toByteArray()
    }

    @Test fun decodesEscapedGzipPayload() {
        val media = ByteArray(188 * 32) { (it * 37).toByte() }
        val encoded = envelope(media)
        assertArrayEquals(media, SbsGifPayload.decode(encoded.inputStream(), encoded.size).use { it.readBytes() })
    }

    @Test fun rejectsInvalidHeadersLengthsAndEscapes() {
        val encoded = envelope(byteArrayOf(71, 0, 1))
        assertThrows(IOException::class.java) { SbsGifPayload.decode(encoded.inputStream(), 12) }
        val bad = encoded.copyOf().apply { this[0] = 0 }
        assertThrows(IOException::class.java) { SbsGifPayload.decode(bad.inputStream(), bad.size) }
        val escape = byteArrayOf(84, 73, 75, 84, 73, 75, 71, 70, 0, 0, 0, 1, -1, 3)
        assertThrows(IOException::class.java) { SbsGifPayload.decode(escape.inputStream(), escape.size) }
    }
}
