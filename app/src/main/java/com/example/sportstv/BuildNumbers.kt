package com.example.sportstv

/** Keep Android's existing version code range so installed signed builds can update. */
internal object BuildNumbers {
    const val VERSION_CODE_OFFSET = 10000L

    fun display(versionCode: Long): Long =
        if (versionCode > VERSION_CODE_OFFSET) versionCode - VERSION_CODE_OFFSET else versionCode

    fun release(tag: String): Long? {
        val number = Regex("^signed-build-(\\d+)$").matchEntire(tag)?.groupValues?.get(1)?.toLongOrNull()
            ?: return null
        return if (number == 10001L) 1L else number
    }
}
