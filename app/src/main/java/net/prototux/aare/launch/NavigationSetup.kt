// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.launch

import net.prototux.aare.host.AppQuirks

/**
 * "Google Maps and Waze in the car", in one tap: the navigation apps that only draw for Google's
 * Android Auto, run as phone apps on the car screen instead (see LaunchHostService). By hand that
 * is three settings on two pages: phone apps on, the app allowed, its driving rule on navigation.
 */
object NavigationSetup {
    /** What the setup changes in the settings, together. */
    data class Choice(val on: Boolean, val packages: Set<String>, val rules: Map<String, StandaloneDrivingRule>)

    /** The installed apps it is for, in a steady order. */
    fun candidates(installed: (String) -> Boolean): List<String> = AppQuirks.GOOGLE_HOST_ONLY.filter(installed)

    /**
     * The [candidates] not set up yet. One the user already allowed in the car with a rule of their
     * own (parked only, sound only) is their choice, and isn't offered again.
     */
    fun missing(candidates: List<String>, now: Choice): List<String> = candidates.filterNot { pkg ->
        now.on && pkg in now.packages && now.rules[pkg] != null
    }

    /** [now] with [apps] set up; every other app and rule stays as it was. */
    fun with(apps: List<String>, now: Choice): Choice =
        Choice(on = true, packages = now.packages + apps, rules = now.rules + apps.associateWith { StandaloneDrivingRule.NAVIGATION })
}
