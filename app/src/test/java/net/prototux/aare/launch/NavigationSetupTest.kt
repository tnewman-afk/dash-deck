// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.launch

import net.prototux.aare.host.AppQuirks
import net.prototux.aare.launch.NavigationSetup.Choice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationSetupTest {
    private val maps = "com.google.android.apps.maps"
    private val waze = "com.waze"
    private val nothing = Choice(on = false, packages = emptySet(), rules = emptyMap())

    @Test
    fun onlyInstalledAppsThatRefuseOtherHosts() {
        assertEquals(listOf(maps, waze), NavigationSetup.candidates { true })
        assertEquals(listOf(waze), NavigationSetup.candidates { it == waze })
        assertEquals(emptyList<String>(), NavigationSetup.candidates { false })
    }

    /** Else the rule it is given would count as "parked only", and the map would vanish on driving off. */
    @Test
    fun everyCandidateMayBeShownWhileDriving() {
        for (pkg in AppQuirks.GOOGLE_HOST_ONLY) assertTrue(pkg, isNavigationApp(pkg, category = -1))
    }

    @Test
    fun oneTapLeavesNothingMissing() {
        val apps = listOf(maps, waze)
        assertEquals(apps, NavigationSetup.missing(apps, nothing))
        val done = NavigationSetup.with(apps, nothing)
        assertEquals(emptyList<String>(), NavigationSetup.missing(apps, done))
        for (pkg in apps) assertEquals(StandaloneDisplay.SHOWN, standaloneDisplay(done.rules[pkg], drivingRestricted = true, navigation = true))
    }

    @Test
    fun otherAppsAndTheirRulesStay() {
        val before = Choice(on = true, packages = setOf("org.schabi.newpipe"), rules = mapOf("org.schabi.newpipe" to StandaloneDrivingRule.AUDIO_ONLY))
        val after = NavigationSetup.with(listOf(waze), before)
        assertEquals(setOf("org.schabi.newpipe", waze), after.packages)
        assertEquals(StandaloneDrivingRule.AUDIO_ONLY, after.rules["org.schabi.newpipe"])
    }

    @Test
    fun aRuleTheUserChoseIsntAskedAboutAgain() {
        val parked = Choice(on = true, packages = setOf(waze), rules = mapOf(waze to StandaloneDrivingRule.PARKED_ONLY))
        assertEquals(listOf(maps), NavigationSetup.missing(listOf(maps, waze), parked))
        // Phone apps switched off altogether: nothing of it works, so it is offered again.
        assertEquals(listOf(maps, waze), NavigationSetup.missing(listOf(maps, waze), parked.copy(on = false)))
    }
}
