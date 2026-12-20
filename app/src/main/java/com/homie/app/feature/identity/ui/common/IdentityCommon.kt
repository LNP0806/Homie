package com.homie.app.feature.identity.ui.common

import java.util.Locale

fun formatVndMillions(amountVnd: Long): String {
    val safe = amountVnd.coerceAtLeast(0L)
    val millions = safe / 1_000_000.0
    return if (safe % 1_000_000L == 0L) {
        "${millions.toInt()}tr"
    } else {
        String.format(Locale.US, "%.1ftr", millions)
    }
}
