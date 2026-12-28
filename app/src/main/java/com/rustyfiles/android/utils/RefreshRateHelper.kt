package com.rustyfiles.android.utils

import android.app.Activity
import android.os.Build
import android.view.Display
import kotlin.math.abs
import kotlin.math.roundToInt

/** Pure display mode descriptor so refresh rate selection is JVM unit-testable. */
data class DisplayModeCandidate(
    val modeId: Int,
    val refreshRate: Float,
    val width: Int,
    val height: Int
)

object RefreshRateHelper {
    const val PREF_KEY_REFRESH_RATE = "refresh_rate_hz"
    const val RATE_AUTO = 0
    val PRESET_REFRESH_RATES = listOf(60, 90, 120)
    val ALL_OPTIONS = listOf(RATE_AUTO, 60, 90, 120)

    fun normalizePreset(value: Int): Int {
        return if (value in PRESET_REFRESH_RATES) value else RATE_AUTO
    }

    /**
     * Picks the best display mode matching [targetHz] while keeping the active resolution.
     * Preference order:
     * 1. Closest mode within 1.5 Hz of [targetHz]
     * 2. Highest mode at or below [targetHz] + 1.5 Hz
     * 3. Closest available mode overall (e.g. panel minimum exceeds requested Hz)
     */
    fun pickBestMode(
        modes: List<DisplayModeCandidate>,
        activeWidth: Int,
        activeHeight: Int,
        targetHz: Int
    ): DisplayModeCandidate? {
        if (targetHz <= 0 || modes.isEmpty()) return null
        val sameResolution = modes.filter { it.width == activeWidth && it.height == activeHeight }
        val pool = if (sameResolution.isNotEmpty()) sameResolution else modes

        val nearExact = pool
            .filter { abs(it.refreshRate - targetHz) <= 1.5f }
            .minByOrNull { abs(it.refreshRate - targetHz) }
        if (nearExact != null) return nearExact

        val atOrBelow = pool
            .filter { it.refreshRate <= targetHz + 1.5f }
            .maxByOrNull { it.refreshRate }
        if (atOrBelow != null) return atOrBelow

        return pool.minByOrNull { abs(it.refreshRate - targetHz) }
    }

    fun extractSupportedRates(
        modes: List<DisplayModeCandidate>,
        activeWidth: Int,
        activeHeight: Int
    ): List<Int> {
        if (modes.isEmpty()) return emptyList()
        val sameResolution = modes.filter { it.width == activeWidth && it.height == activeHeight }
        val pool = if (sameResolution.isNotEmpty()) sameResolution else modes
        return pool
            .map { it.refreshRate.roundToInt() }
            .filter { it > 0 }
            .distinct()
            .sorted()
    }

    fun formatStatusText(
        targetHz: Int,
        appliedHz: Float,
        supportedRates: List<Int>
    ): String {
        val supportedLabel = if (supportedRates.isNotEmpty()) {
            "Panel supports: ${supportedRates.joinToString(" / ")} Hz"
        } else {
            "Panel modes unavailable"
        }
        if (targetHz <= 0) {
            return "System default · $supportedLabel"
        }
        val roundedApplied = appliedHz.roundToInt()
        return if (roundedApplied > 0 && abs(roundedApplied - targetHz) <= 2) {
            "Target: ${targetHz} Hz active for smooth animations · $supportedLabel"
        } else if (roundedApplied > 0) {
            "Requested ${targetHz} Hz — using closest supported (${roundedApplied} Hz) · $supportedLabel"
        } else {
            "Requested ${targetHz} Hz · $supportedLabel"
        }
    }

    private fun safeGetDisplay(activity: Activity): Display? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                activity.display
            } else {
                @Suppress("DEPRECATION")
                activity.windowManager.defaultDisplay
            }
        } catch (_: Throwable) {
            try {
                @Suppress("DEPRECATION")
                activity.windowManager.defaultDisplay
            } catch (_: Throwable) {
                null
            }
        }
    }

    fun getSupportedRefreshRates(activity: Activity): List<Int> {
        val display = safeGetDisplay(activity) ?: return emptyList()
        return try {
            val active = display.mode ?: return emptyList()
            val candidates = display.supportedModes?.map {
                DisplayModeCandidate(it.modeId, it.refreshRate, it.physicalWidth, it.physicalHeight)
            } ?: emptyList()
            extractSupportedRates(candidates, active.physicalWidth, active.physicalHeight)
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun getActiveRefreshRate(activity: Activity): Float {
        return try {
            safeGetDisplay(activity)?.mode?.refreshRate ?: 0f
        } catch (_: Throwable) {
            0f
        }
    }

    /**
     * Applies the requested per-app display refresh rate to [activity]'s window.
     * Returns the selected mode's refresh rate (or 0f when reset to system default).
     */
    fun applyRefreshRate(activity: Activity, rawTargetHz: Int): Float {
        val window = activity.window ?: return 0f
        val targetHz = normalizePreset(rawTargetHz)
        val lp = window.attributes
        if (targetHz == RATE_AUTO) {
            lp.preferredDisplayModeId = 0
            lp.preferredRefreshRate = 0f
            window.attributes = lp
            return getActiveRefreshRate(activity)
        }

        val display = safeGetDisplay(activity)
        val bestMode = try {
            val active = display?.mode
            val candidates = display?.supportedModes?.map {
                DisplayModeCandidate(it.modeId, it.refreshRate, it.physicalWidth, it.physicalHeight)
            } ?: emptyList()
            if (active != null && candidates.isNotEmpty()) {
                pickBestMode(candidates, active.physicalWidth, active.physicalHeight, targetHz)
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        }

        if (bestMode != null) {
            lp.preferredDisplayModeId = bestMode.modeId
            lp.preferredRefreshRate = bestMode.refreshRate
            window.attributes = lp
            return bestMode.refreshRate
        }

        lp.preferredDisplayModeId = 0
        lp.preferredRefreshRate = targetHz.toFloat()
        window.attributes = lp
        return targetHz.toFloat()
    }
}
