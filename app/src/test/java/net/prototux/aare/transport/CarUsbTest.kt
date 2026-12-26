// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.transport

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CarUsbTest {
    /** The Leaf on 22 Dec 2026: connected for 53 s, never configured, "USB device not supported". */
    @Test fun aCarThatIgnoresTheChargingPhone() =
        assertTrue(CarUsb.ignored(connected = true, configured = false, accessory = false, mtp = false))

    /** 0.3.2 took a computer's USB tethering for a car that had gone silent, twice. */
    @Test fun onlyACarsLinkIsRestarted() {
        assertTrue(CarUsb.Port(connected = true, configured = true, accessory = true, mtp = false, tethering = false).car)
        assertFalse(CarUsb.Port(connected = true, configured = true, accessory = false, mtp = false, tethering = true).car)
        assertFalse(CarUsb.Port(connected = true, configured = true, accessory = true, mtp = false, tethering = true).car)
        assertFalse(CarUsb.Port(connected = true, configured = true, accessory = false, mtp = true, tethering = false).car)
        assertFalse(CarUsb.Port(connected = false, configured = false, accessory = true, mtp = false, tethering = false).car)
    }

    @Test fun nothingElseIsTouched() {
        assertFalse("a charger, or nothing", CarUsb.ignored(connected = false, configured = false, accessory = false, mtp = false))
        assertFalse("a computer", CarUsb.ignored(connected = true, configured = true, accessory = false, mtp = false))
        assertFalse("switching to Android Auto", CarUsb.ignored(connected = true, configured = false, accessory = true, mtp = false))
        assertFalse("sharing the internet", CarUsb.ignored(connected = true, configured = false, accessory = false, mtp = false, tethering = true))
        assertFalse("already offered", CarUsb.ignored(connected = true, configured = false, accessory = false, mtp = true))
    }
}
