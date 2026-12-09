package com.prince.reelcounter.tracking

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SupportedAppsTest {

    @Test
    fun recognizesSupportedAppPackagesOnly() {
        assertTrue(SupportedApps.isSupported("com.instagram.android"))
        assertTrue(SupportedApps.isSupported("com.google.android.youtube"))
        assertTrue(SupportedApps.isSupported("com.facebook.katana"))

        assertFalse(SupportedApps.isSupported(null))
        assertFalse(SupportedApps.isSupported(""))
        assertFalse(SupportedApps.isSupported("   "))
        assertFalse(SupportedApps.isSupported("com.android.settings"))
        assertFalse(SupportedApps.isSupported("com.prince.reelcounter"))
    }
}
