package com.rustyfiles.android

import com.rustyfiles.android.network.NearbyShareCandidate
import com.rustyfiles.android.network.NearbyShareManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NearbyShareManagerTest {

    @Test
    fun prefersGoogleQuickShareSendActivityOverReceiveOrSettings() {
        val candidates = listOf(
            NearbyShareCandidate("com.whatsapp", "com.whatsapp.ContactPicker", "WhatsApp"),
            NearbyShareCandidate(
                NearbyShareManager.GMS_PACKAGE,
                "com.google.android.gms.nearby.sharing.ReceiveSurfaceActivity",
                "Quick Share"
            ),
            NearbyShareCandidate(
                NearbyShareManager.GMS_PACKAGE,
                "com.google.android.gms.nearby.sharing.SettingsActivity",
                "Quick Share Settings"
            ),
            NearbyShareCandidate(
                NearbyShareManager.GMS_PACKAGE,
                "com.google.android.gms.nearby.sharing.ShareSheetActivity",
                "Quick Share"
            ),
            NearbyShareCandidate(
                NearbyShareManager.SAMSUNG_QUICK_SHARE_PACKAGE,
                "com.samsung.android.app.sharelive.ShareLiveActivity",
                "Quick Share"
            )
        )

        val picked = NearbyShareManager.pickBestNearbyCandidate(candidates)
        assertEquals("com.google.android.gms.nearby.sharing.ShareSheetActivity", picked?.className)
    }

    @Test
    fun fallsBackToSamsungQuickShareWhenGmsMissing() {
        val candidates = listOf(
            NearbyShareCandidate("org.telegram.messenger", "org.telegram.ui.LaunchActivity", "Telegram"),
            NearbyShareCandidate(
                NearbyShareManager.SAMSUNG_QUICK_SHARE_PACKAGE,
                "com.samsung.android.app.sharelive.presentation.send.SendActivity",
                "Quick Share"
            )
        )

        val picked = NearbyShareManager.pickBestNearbyCandidate(candidates)
        assertEquals(NearbyShareManager.SAMSUNG_QUICK_SHARE_PACKAGE, picked?.packageName)
    }

    @Test
    fun returnsNullWhenOnlyThirdPartyAppsExist() {
        val candidates = listOf(
            NearbyShareCandidate("com.whatsapp", "com.whatsapp.ContactPicker", "WhatsApp"),
            NearbyShareCandidate("com.google.android.gm", "com.google.android.gm.ComposeActivity", "Gmail")
        )

        assertNull(NearbyShareManager.pickBestNearbyCandidate(candidates))
    }
}
