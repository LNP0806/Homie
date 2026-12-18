package com.homie.app.feature.matching.autopilot

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

internal enum class AiFailure { QUOTA, TRANSIENT, OTHER }

private val QUOTA_HTTP = Regex("""\b429\b""")
private val TRANSIENT_HTTP = Regex("""\b503\b""")

/** Maps an exception from either backend (HTTP code in the message, or a Firebase AI status name) to a failure kind. */
internal fun classifyAiFailure(e: Throwable): AiFailure {
    val text = "${e::class.simpleName} ${e.message}"
    return when {
        QUOTA_HTTP.containsMatchIn(text) || "RESOURCE_EXHAUSTED" in text || "QuotaExceeded" in text -> AiFailure.QUOTA
        TRANSIENT_HTTP.containsMatchIn(text) || "UNAVAILABLE" in text -> AiFailure.TRANSIENT
        else -> AiFailure.OTHER
    }
}

/**
 * Runs [attempt] (which throws on request failure): quota is reported at once without a retry, a transient
 * overload is retried once after [retryDelayMs], anything else is [PlanResult.Failed].
 */
internal suspend fun planWithRetry(retryDelayMs: Long, attempt: suspend () -> PlanResult): PlanResult {
    for (n in 0..1) {
        try {
            return attempt()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            when (classifyAiFailure(e)) {
                AiFailure.QUOTA -> return PlanResult.Quota
                AiFailure.TRANSIENT -> if (n == 0) delay(retryDelayMs) else return PlanResult.Failed
                AiFailure.OTHER -> return PlanResult.Failed
            }
        }
    }
    return PlanResult.Failed
}

const val AUTOPILOT_RETRY_DELAY_MS = 1_000L
