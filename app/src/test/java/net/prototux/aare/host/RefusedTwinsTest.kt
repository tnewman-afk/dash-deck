// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.host

import net.prototux.aare.ui.car.CarAppEntry
import net.prototux.aare.ui.car.CarAppKind
import org.junit.Assert.assertEquals
import org.junit.Test

class RefusedTwinsTest {
    private fun hosted(pkg: String) = CarAppEntry("hosted:$pkg", pkg, pkg, null, CarAppKind.NAVIGATION)
    private fun launched(pkg: String, navigation: Boolean = true) =
        CarAppEntry("launched:$pkg", pkg, pkg, null, CarAppKind.STANDALONE, isNavigation = navigation)

    @Test
    fun aHostedAppThatOnlyRefusesGivesWayToItsLaunchedTwin() {
        assertEquals(setOf("hosted:com.waze"), refusedTwins(listOf(hosted("com.waze"), launched("com.waze"))))
    }

    @Test
    fun withoutATwinItStaysAndSaysWhy() {
        assertEquals(emptySet<String>(), refusedTwins(listOf(hosted("com.waze"), launched("com.google.android.apps.maps"))))
    }

    /** Parked only, it can't stand in for the car's navigation app. */
    @Test
    fun aTwinThatIsntTheNavigationAppDoesntCount() {
        assertEquals(emptySet<String>(), refusedTwins(listOf(hosted("com.waze"), launched("com.waze", navigation = false))))
    }

    @Test
    fun anAppThatWorksHostedStaysHosted() {
        assertEquals(emptySet<String>(), refusedTwins(listOf(hosted("app.comaps.fdroid"), launched("app.comaps.fdroid"))))
    }
}
