package com.example.sportstv

import androidx.media3.common.C
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo

/** Retry individual media loads before asking the player to reopen the stream. */
@androidx.media3.common.util.UnstableApi
internal class PlaybackLoadPolicy : DefaultLoadErrorHandlingPolicy() {
    override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorInfo): Long {
        if (loadErrorInfo.errorCount > 3) return C.TIME_UNSET
        val response = generateSequence<Throwable>(loadErrorInfo.exception) { it.cause }
            .filterIsInstance<HttpDataSource.InvalidResponseCodeException>().firstOrNull()
        if (response == null) return super.getRetryDelayMsFor(loadErrorInfo)
        val retryAfter = response.headerFields.entries.firstOrNull { it.key.equals("Retry-After", true) }
            ?.value?.firstOrNull()
        return PlaybackRecovery.loadDelay(response.responseCode, retryAfter, loadErrorInfo.errorCount) ?: C.TIME_UNSET
    }
}
