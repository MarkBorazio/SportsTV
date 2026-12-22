package com.example.sportstv

/** One synchronous resolution attempt. Background availability probes have no collector. */
internal object Resolution {
    enum class Step { DIRECT, CACHE, INITIAL_HTML, HTML_FALLBACK, HTML_RETRY, EMBED_HTML }
    private val current = ThreadLocal<MutableList<Step>>()

    fun discovery() {
        when (current.get()?.lastOrNull()) {
            Step.HTML_FALLBACK, Step.HTML_RETRY -> return
            else -> record(Step.INITIAL_HTML)
        }
    }

    // A second Watch request is only a fallback if it replaces a faster route.
    fun appendAttempt(history: MutableList<Step>, attempt: List<Step>) {
        val previous = history.lastOrNull { it != Step.EMBED_HTML }
        if (attempt.firstOrNull() == Step.HTML_RETRY && (previous == Step.DIRECT || previous == Step.CACHE)) {
            history.add(Step.HTML_FALLBACK)
            history.addAll(attempt.drop(1))
        } else history.addAll(attempt)
    }

    fun record(step: Step) { current.get()?.add(step) }

    fun <T> trace(steps: MutableList<Step>, block: () -> T): T {
        val previous = current.get()
        current.set(steps)
        return try {
            block()
        } finally {
            if (previous == null) current.remove() else current.set(previous)
        }
    }
}
