// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.host

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ParkedClaimTest {
    @Test fun theCarsOwnWord() {
        assertTrue(ParkedClaim.held(park = true, brake = false, speed = null))
        assertTrue(ParkedClaim.held(park = false, brake = true, speed = 0f))
        assertFalse(ParkedClaim.held(park = false, brake = true, speed = null))
        assertFalse(ParkedClaim.held(park = true, brake = true, speed = 14f))
        assertFalse(ParkedClaim.held(park = false, brake = false, speed = 0f))
    }
}
