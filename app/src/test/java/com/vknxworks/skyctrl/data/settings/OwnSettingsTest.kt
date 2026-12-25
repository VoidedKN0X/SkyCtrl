package com.vknxworks.skyctrl.data.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OwnSettingsTest {
    /** A StateFlow drops a value that equals the one it has: settings that happen to be the cautious ones must still arrive. */
    @Test fun theUsersOwnSettingsAreNeverTheCautiousOnes() {
        val own = AppSettings(hideScreenshots = true, notifyAlerts = false)
        val cautious = own.copy(own = false)
        assertTrue(own.own)
        assertNotEquals(own, cautious)
        assertFalse(cautious.checked().own)
    }
}
