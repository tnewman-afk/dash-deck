package net.prototux.aare.transport

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CarUsbTest {
    /** The Leaf on 22 Dec 2026: connected for 53 s, never configured, "USB device not supported". */
    @Test fun aCarThatIgnoresTheChargingPhone() =
        assertTrue(CarUsb.ignored(connected = true, configured = false, accessory = false, mtp = false))

    @Test fun nothingElseIsTouched() {
        assertFalse("a charger, or nothing", CarUsb.ignored(connected = false, configured = false, accessory = false, mtp = false))
        assertFalse("a computer", CarUsb.ignored(connected = true, configured = true, accessory = false, mtp = false))
        assertFalse("switching to Android Auto", CarUsb.ignored(connected = true, configured = false, accessory = true, mtp = false))
        assertFalse("sharing the internet", CarUsb.ignored(connected = true, configured = false, accessory = false, mtp = false, tethering = true))
        assertFalse("already offered", CarUsb.ignored(connected = true, configured = false, accessory = false, mtp = true))
    }
}
