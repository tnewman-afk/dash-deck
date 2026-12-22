package net.prototux.aare.setup

import android.Manifest
import android.os.Build
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SetupStepTest {
    @Test
    fun onlyWhatAppliesAndIsntAllowedIsMissing() {
        assertEquals(SetupStep.entries.toList(), SetupStep.missing({ true }, { false }))
        assertEquals(emptyList<SetupStep>(), SetupStep.missing({ true }, { true }))
        // Another maker's phone never hears of Xiaomi's switches.
        val pixel = SetupStep.missing({ it != SetupStep.HYPEROS && it != SetupStep.BATTERY }, { false })
        assertFalse(SetupStep.HYPEROS in pixel || SetupStep.BATTERY in pixel)
    }

    @Test
    fun whatOneFeatureNeedsIsOfferedOnce() {
        val extras = listOf(SetupStep.TOUCH, SetupStep.DO_NOT_DISTURB)
        assertTrue(SetupStep.extrasToOffer(extras, offered = false))
        assertFalse(SetupStep.extrasToOffer(extras, offered = true))
        // The card has rows of its own for these.
        assertFalse(SetupStep.extrasToOffer(listOf(SetupStep.PERMISSIONS), offered = false))
    }

    @Test
    fun turningOnTouchKeepsEveryOtherService() {
        val own = "app.dashdeck/net.prototux.aare.mirror.MirrorTouchService"
        assertEquals(own, ShizukuSetup.withService("null\n", own))
        assertEquals(own, ShizukuSetup.withService("", own))
        assertEquals("a.b/.S:c.d/.T:$own", ShizukuSetup.withService("a.b/.S:c.d/.T\n", own))
        assertEquals("a.b/.S:$own", ShizukuSetup.withService("a.b/.S:$own", own))
    }

    @Test
    fun theUsbDefaultIsReadBack() {
        assertTrue(ShizukuSetup.defaultsToFiles("  current_functions=NONE\n      screen_unlocked_functions=MTP\n"))
        assertFalse(ShizukuSetup.defaultsToFiles("  current_functions=MTP\n"))
    }

    @Test
    fun theNewCommandsAreExactlyThese() {
        assertEquals(listOf("cmd", "notification", "allow_dnd", "app.dashdeck", "0"), ShizukuSetup.allowDoNotDisturb("app.dashdeck", 0))
        assertEquals(listOf("cmd", "appops", "set", "--user", "0", "app.dashdeck", "PROJECT_MEDIA", "allow"), ShizukuSetup.allowScreenCapture("app.dashdeck", 0))
        assertEquals(listOf("cmd", "settings", "put", "--user", "0", "secure", "enabled_accessibility_services", "a/b"), ShizukuSetup.writeAccessibility("a/b", 0))
    }

    @Test
    fun theHelperMayGrantTheExtrasButSetupDoesntWaitForThem() {
        val sdk = Build.VERSION_CODES.CINNAMON_BUN
        for (p in listOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION, Manifest.permission.READ_MEDIA_VIDEO)) {
            assertTrue(p, ShizukuSetup.mayGrant(p, sdk))
            assertFalse(p, p in SetupPermissions.forSdk(sdk))
        }
        assertFalse(ShizukuSetup.mayGrant(Manifest.permission.ACCESS_BACKGROUND_LOCATION, Build.VERSION_CODES.P))
    }
}
