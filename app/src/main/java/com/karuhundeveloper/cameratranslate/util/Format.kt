package com.karuhundeveloper.cameratranslate.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatHz(hz: Float): String =
    if (hz <= 0.05f) "0.0" else String.format(Locale.US, "%.1f", hz)

fun formatRate(rate: Double): String = when {
    rate >= 100.0 -> String.format(Locale.US, "%.0f", rate)
    rate >= 10.0 -> String.format(Locale.US, "%.2f", rate)
    else -> String.format(Locale.US, "%.4f", rate)
}

fun formatTimeShort(timestampMs: Long): String =
    SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(timestampMs))
