package com.homie.app.feature.identity.ui.common

fun formatVndMillions(amountVnd: Long): String {
    val millions = amountVnd / 1_000_000.0
    return if (amountVnd % 1_000_000L == 0L) {
        "${millions.toInt()}tr"
    } else {
        String.format("%.1ftr", millions)
    }
}
