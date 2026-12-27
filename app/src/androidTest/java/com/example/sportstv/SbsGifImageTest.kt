package com.example.sportstv

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Test

@androidx.media3.common.util.UnstableApi
class SbsGifImageTest {
    @Test fun decodesGrayscaleGifPixels() {
        val media = ByteArray(188 * 8) { (it * 37).toByte() }
        val payload = ByteArrayOutputStream().also { out ->
            java.util.zip.GZIPOutputStream(out).use { it.write(media) }
        }.toByteArray()
        val pixels = ByteArrayOutputStream().also { out ->
            DataOutputStream(out).apply {
                writeBytes("TIKTIKGF")
                writeInt(payload.size)
                for (byte in payload) when (byte.toInt() and 255) {
                    255 -> { writeByte(255); writeByte(1) }
                    49 -> { writeByte(255); writeByte(2) }
                    else -> writeByte(byte.toInt())
                }
            }
        }.toByteArray()
        val width = 32
        val height = (pixels.size + width - 1) / width
        val gif = ByteArrayOutputStream()
        fun word(n: Int) { gif.write(n and 255); gif.write(n shr 8) }
        gif.write("GIF89a".toByteArray()); word(width); word(height)
        gif.write(0xF7); gif.write(0); gif.write(0)
        for (i in 0..255) repeat(3) { gif.write(i) }
        gif.write(byteArrayOf(0x21, 0xf9.toByte(), 4, 1, 0, 0, 0xff.toByte(), 0))
        gif.write(0x2c); word(0); word(0); word(width); word(height); gif.write(0)
        gif.write(8)
        val codes = ByteArrayOutputStream()
        var bits = 0
        var count = 0
        fun code(value: Int) {
            bits = bits or (value shl count)
            count += 9
            while (count >= 8) {
                codes.write(bits and 255)
                bits = bits ushr 8
                count -= 8
            }
        }
        for (i in 0 until width * height) {
            code(256)
            code(if (i < pixels.size) pixels[i].toInt() and 255 else 0)
        }
        code(257)
        if (count > 0) codes.write(bits and 255)
        codes.toByteArray().asList().chunked(255).forEach { block ->
            gif.write(block.size)
            block.forEach { gif.write(it.toInt() and 255) }
        }
        gif.write(0); gif.write(0x3b)
        assertArrayEquals(media, PngSegmentDataSource.unpack(gif.toByteArray().inputStream()).use { it.readBytes() })
    }
}
