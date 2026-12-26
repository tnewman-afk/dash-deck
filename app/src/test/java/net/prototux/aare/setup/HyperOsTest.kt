// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.setup

import android.app.AppOpsManager
import net.prototux.aare.setup.HyperOs.Op
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HyperOsTest {
    /** What Xiaomi's "ask" reads as: neither allowed nor any of Android's own modes. */
    private val xiaomiAsk = 5

    @Test
    fun onlyXiaomisOwnAndroidHasTheSwitches() {
        assertTrue(HyperOs.isHyperOs("Xiaomi", hasSecurityCenter = true))
        assertTrue(HyperOs.isHyperOs("xiaomi", hasSecurityCenter = true))
        // A Xiaomi running LineageOS, and another maker's phone.
        assertFalse(HyperOs.isHyperOs("Xiaomi", hasSecurityCenter = false))
        assertFalse(HyperOs.isHyperOs("Google", hasSecurityCenter = true))
        assertFalse(HyperOs.isHyperOs(null, hasSecurityCenter = true))
    }

    @Test
    fun everyModeButAllowedIsOff() {
        assertEquals(emptyList<Op>(), HyperOs.off { AppOpsManager.MODE_ALLOWED })
        for (mode in listOf(AppOpsManager.MODE_IGNORED, AppOpsManager.MODE_ERRORED, AppOpsManager.MODE_DEFAULT, xiaomiAsk)) {
            assertEquals(Op.entries.toList(), HyperOs.off { mode })
        }
        assertEquals(listOf(Op.BACKGROUND_START), HyperOs.off { if (it == Op.BACKGROUND_START) AppOpsManager.MODE_IGNORED else AppOpsManager.MODE_ALLOWED })
    }

    @Test
    fun aSwitchThisBuildDoesntAnswerForNeverHoldsUpSetup() {
        assertEquals(emptyList<Op>(), HyperOs.off { null })
    }

    @Test
    fun theCommandsAreExactlyThese() {
        assertEquals(listOf("cmd", "appops", "set", "--user", "0", "app.dashdeck", "10021", "allow"),
            ShizukuSetup.allowHyperOsOp("app.dashdeck", Op.BACKGROUND_START, 0))
        assertEquals(listOf("cmd", "deviceidle", "whitelist", "+app.dashdeck"), ShizukuSetup.exemptFromBattery("app.dashdeck"))
        assertEquals(setOf(10008, 10020, 10021), Op.entries.map { it.code }.toSet())
    }
}
