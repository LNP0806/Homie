package com.homie.app.feature.matching.autopilot

import java.text.Normalizer

private val COMBINING_MARKS = Regex("\\p{Mn}+")

/** Lower-cases and strips Vietnamese diacritics ("Quận 5" and "quan 5" fold to the same text). */
internal fun String.foldVi(): String =
    Normalizer.normalize(lowercase(), Normalizer.Form.NFD).replace(COMBINING_MARKS, "").replace('đ', 'd').trim()
