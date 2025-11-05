package com.example.multistoprouter.data

import com.example.multistoprouter.model.RouteSelection
import java.util.concurrent.TimeUnit

fun selectPreferredRoute(current: RouteSelection?, candidate: RouteSelection): RouteSelection {
    val existing = current ?: return candidate
    return if (candidate.summary.totalDurationSeconds < existing.summary.totalDurationSeconds) {
        candidate
    } else if (candidate.summary.totalDurationSeconds == existing.summary.totalDurationSeconds &&
        candidate.summary.totalDistanceMeters < existing.summary.totalDistanceMeters
    ) {
        candidate
    } else {
        existing
    }
}

fun formatDuration(seconds: Long): String {
    val hours = TimeUnit.SECONDS.toHours(seconds)
    val minutes = TimeUnit.SECONDS.toMinutes(seconds) % 60
    return when {
        hours > 0 -> String.format("%d h %02d min", hours, minutes)
        minutes > 0 -> String.format("%d min", minutes)
        else -> String.format("%d s", seconds)
    }
}

fun formatDistance(meters: Long): String {
    return if (meters >= 1000) {
        String.format("%.1f km", meters / 1000.0)
    } else {
        String.format("%d m", meters)
    }
}
