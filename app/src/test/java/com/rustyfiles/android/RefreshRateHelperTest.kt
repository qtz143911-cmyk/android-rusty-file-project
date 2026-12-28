package com.rustyfiles.android

import com.rustyfiles.android.utils.DisplayModeCandidate
import com.rustyfiles.android.utils.RefreshRateHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RefreshRateHelperTest {

    private val triRateModes = listOf(
        DisplayModeCandidate(modeId = 1, refreshRate = 60.0f, width = 1080, height = 2400),
        DisplayModeCandidate(modeId = 2, refreshRate = 90.0f, width = 1080, height = 2400),
        DisplayModeCandidate(modeId = 3, refreshRate = 119.99f, width = 1080, height = 2400),
        // Different resolution (720p) should be ignored when 1080p modes exist
        DisplayModeCandidate(modeId = 4, refreshRate = 120.0f, width = 720, height = 1600)
    )

    @Test
    fun picksExactOrFractionalPresetAtActiveResolution() {
        assertEquals(1, RefreshRateHelper.pickBestMode(triRateModes, 1080, 2400, 60)?.modeId)
        assertEquals(2, RefreshRateHelper.pickBestMode(triRateModes, 1080, 2400, 90)?.modeId)
        assertEquals(3, RefreshRateHelper.pickBestMode(triRateModes, 1080, 2400, 120)?.modeId)
    }

    @Test
    fun fallsBackToHighestSupportedBelowTargetOn60Or90HzPanels() {
        val sixtyOnly = listOf(
            DisplayModeCandidate(modeId = 10, refreshRate = 60.0f, width = 1080, height = 2400)
        )
        assertEquals(10, RefreshRateHelper.pickBestMode(sixtyOnly, 1080, 2400, 120)?.modeId)

        val ninetyMax = listOf(
            DisplayModeCandidate(modeId = 20, refreshRate = 60.0f, width = 1080, height = 2400),
            DisplayModeCandidate(modeId = 21, refreshRate = 89.9f, width = 1080, height = 2400)
        )
        assertEquals(21, RefreshRateHelper.pickBestMode(ninetyMax, 1080, 2400, 120)?.modeId)
        assertEquals(21, RefreshRateHelper.pickBestMode(ninetyMax, 1080, 2400, 90)?.modeId)
    }

    @Test
    fun fallsBackToClosestWhenPanelMinimumExceedsTarget() {
        val highOnly = listOf(
            DisplayModeCandidate(modeId = 30, refreshRate = 90.0f, width = 1080, height = 2400),
            DisplayModeCandidate(modeId = 31, refreshRate = 120.0f, width = 1080, height = 2400)
        )
        assertEquals(30, RefreshRateHelper.pickBestMode(highOnly, 1080, 2400, 60)?.modeId)
    }

    @Test
    fun returnsNullForAutoOrEmptyModes() {
        assertNull(RefreshRateHelper.pickBestMode(triRateModes, 1080, 2400, 0))
        assertNull(RefreshRateHelper.pickBestMode(emptyList(), 1080, 2400, 120))
    }

    @Test
    fun extractsSortedDistinctRatesAndFormatsStatus() {
        val rates = RefreshRateHelper.extractSupportedRates(triRateModes, 1080, 2400)
        assertEquals(listOf(60, 90, 120), rates)

        val activeText = RefreshRateHelper.formatStatusText(120, 119.99f, rates)
        assertTrue(activeText.contains("120 Hz"))
        assertTrue(activeText.contains("60 / 90 / 120 Hz"))

        val fallbackText = RefreshRateHelper.formatStatusText(120, 60.0f, listOf(60))
        assertTrue(fallbackText.contains("closest supported (60 Hz)"))
    }
}
