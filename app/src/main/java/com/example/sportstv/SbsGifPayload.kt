package com.example.sportstv

import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.GZIPInputStream

/** Extract the length-prefixed payload from the grayscale pixels of an SBS GIF. */
internal object SbsGifPayload {
    fun decode(pixels: InputStream, pixelCount: Int): InputStream {
        val input = DataInputStream(pixels)
        val marker = ByteArray(8).also(input::readFully)
        if (!marker.contentEquals("TIKTIKGF".toByteArray(Charsets.US_ASCII)))
            throw IOException("Unrecognized SBS GIF payload")
        val length = input.readInt()
        if (length <= 0 || length > pixelCount - 12) throw IOException("Invalid SBS GIF payload length")
        val bytes = ByteArray(length)
        for (i in bytes.indices) {
            val value = input.readUnsignedByte()
            bytes[i] = if (value != 255) value.toByte() else when (input.readUnsignedByte()) {
                1 -> 255.toByte()
                2 -> 0x31
                else -> throw IOException("Invalid SBS GIF escape")
            }
        }
        val payload = ByteArrayInputStream(bytes)
        return if (bytes.size >= 3 && bytes[0] == 0x1f.toByte() && bytes[1] == 0x8b.toByte() &&
            bytes[2] == 8.toByte()) GZIPInputStream(payload)
        else if (bytes[0] == 0x47.toByte()) payload
        else throw IOException("Unrecognized SBS GIF media")
    }
}
