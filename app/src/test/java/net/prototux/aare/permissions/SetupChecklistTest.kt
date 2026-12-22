package net.prototux.aare.permissions

import android.os.Build
import net.prototux.aare.permissions.SetupChecklist.Item
import net.prototux.aare.permissions.SetupChecklist.Row
import net.prototux.aare.privileged.PrivilegedState
import org.junit.Assert.assertEquals
import org.junit.Test

/** The "Finish setting up" card: the same rows, in the same order, as before the registry. */
class SetupChecklistTest {
    private fun privileged(sdk: Int, shizuku: Boolean = false, root: Boolean = false) =
        PrivilegedState.read(sdk, running = { shizuku }, allows = { shizuku }, rootAllowed = root, rootFound = root)

    /** [hyperOsOff]: a Xiaomi phone with one of its own switches off; every other phone reads as granted. */
    private fun rows(sdk: Int, vararg granted: Capability, shizuku: Boolean = false, root: Boolean = false, hyperOsOff: Boolean = false) =
        SetupChecklist.rows(privileged(sdk, shizuku, root)) { if (it == Capability.HYPEROS_BACKGROUND) !hyperOsOff else it in granted }

    private val all = arrayOf(Capability.RUNTIME_PERMISSIONS, Capability.NOTIFICATION_LISTENER, Capability.SCREEN_CAPTURE)

    @Test
    fun nothingGrantedShowsTheThreeRowsOnEveryVersion() {
        for (sdk in Build.VERSION_CODES.M..Build.VERSION_CODES.CINNAMON_BUN) {
            assertEquals(listOf(Row(Item.PERMISSIONS, false), Row(Item.NOTIFICATION_ACCESS, false), Row(Item.AUDIO, false)), rows(sdk))
        }
    }

    @Test
    fun everythingDoneHidesTheCard() {
        assertEquals(emptyList<Row>(), rows(Build.VERSION_CODES.M, *all))
        assertEquals(emptyList<Row>(), rows(Build.VERSION_CODES.UPSIDE_DOWN_CAKE, Capability.RUNTIME_PERMISSIONS,
            Capability.NOTIFICATION_LISTENER, Capability.PRIVILEGED_AUDIO))
    }

    @Test
    fun audioIsAnyCaptureMethodWithItsGate() {
        val done = arrayOf(Capability.RUNTIME_PERMISSIONS, Capability.NOTIFICATION_LISTENER)
        // Shizuku or root count for the car audio from Android 12 only.
        assertEquals(emptyList<Row>(), rows(Build.VERSION_CODES.S, *done, shizuku = true))
        assertEquals(emptyList<Row>(), rows(Build.VERSION_CODES.S, *done, root = true))
        assertEquals(listOf(Row(Item.PERMISSIONS, true), Row(Item.NOTIFICATION_ACCESS, true), Row(Item.AUDIO, false)),
            rows(Build.VERSION_CODES.R, *done, root = true))
        // Android 11 with Shizuku: audio still missing, nothing Shizuku can grant, so no shortcut.
        assertEquals(listOf(Row(Item.PERMISSIONS, true), Row(Item.NOTIFICATION_ACCESS, true), Row(Item.AUDIO, false)),
            rows(Build.VERSION_CODES.R, *done, shizuku = true))
    }

    @Test
    fun theShizukuShortcutComesFirstWhileItCanGrantARow() {
        val sdk = Build.VERSION_CODES.TIRAMISU
        assertEquals(listOf(Row(Item.SHIZUKU_GRANT, false), Row(Item.PERMISSIONS, false), Row(Item.NOTIFICATION_ACCESS, true), Row(Item.AUDIO, true)),
            rows(sdk, Capability.NOTIFICATION_LISTENER, shizuku = true))
        assertEquals(listOf(Row(Item.SHIZUKU_GRANT, false), Row(Item.PERMISSIONS, true), Row(Item.NOTIFICATION_ACCESS, false), Row(Item.AUDIO, true)),
            rows(sdk, Capability.RUNTIME_PERMISSIONS, shizuku = true))
        // Shizuku that doesn't allow AARE yet: no shortcut, but its prompt.
        val waiting = PrivilegedState.read(sdk, running = { true }, allows = { false }, rootAllowed = false, rootFound = false)
        assertEquals(listOf(Item.SHIZUKU_ALLOW, Item.PERMISSIONS, Item.NOTIFICATION_ACCESS, Item.AUDIO), SetupChecklist.rows(waiting) { it == Capability.HYPEROS_BACKGROUND }.map { it.item })
    }

    @Test
    fun shizukuIsAskedForEvenWithTheRestDone() {
        val sdk = Build.VERSION_CODES.CINNAMON_BUN
        fun items(running: Boolean, allows: Boolean, installed: Boolean, root: Boolean = false) = SetupChecklist.rows(
            PrivilegedState.read(sdk, running = { running }, allows = { allows }, rootAllowed = root, rootFound = root), installed,
        ) { true }.map { it.item }
        // The sound may come from screen capture then: Maps and Waze still need Shizuku.
        assertEquals(Item.SHIZUKU_ALLOW, items(running = true, allows = false, installed = true).first())
        assertEquals(Item.SHIZUKU_START, items(running = false, allows = false, installed = true).first())
        // Allowed; not on this phone; or root does its work.
        assertEquals(emptyList<Item>(), items(running = true, allows = true, installed = true))
        assertEquals(emptyList<Item>(), items(running = false, allows = false, installed = false))
        assertEquals(emptyList<Item>(), items(running = false, allows = false, installed = true, root = true))
    }

    @Test
    fun extrasBringTheOneButtonBackOnlyWithShizuku() {
        val sdk = Build.VERSION_CODES.CINNAMON_BUN
        fun items(shizuku: Boolean) = SetupChecklist.rows(privileged(sdk, shizuku), extras = true) { true }.map { it.item }
        assertEquals(Item.SHIZUKU_GRANT, items(shizuku = true).first())
        assertEquals(emptyList<Item>(), items(shizuku = false))
    }

    @Test
    fun xiaomisSwitchesAreARowOnlyWhileOneIsOff() {
        val sdk = Build.VERSION_CODES.CINNAMON_BUN
        // Everything else done: the card stays for them, with the Shizuku shortcut, which turns them on.
        assertEquals(listOf(Row(Item.PERMISSIONS, true), Row(Item.NOTIFICATION_ACCESS, true), Row(Item.HYPEROS, false), Row(Item.AUDIO, true)),
            rows(sdk, *all, hyperOsOff = true))
        assertEquals(Row(Item.SHIZUKU_GRANT, false), rows(sdk, *all, shizuku = true, hyperOsOff = true).first())
        assertEquals(emptyList<Row>(), rows(sdk, *all, shizuku = true))
    }

    @Test
    fun eachCapabilityIsAskedOnce() {
        val asked = mutableListOf<Capability>()
        SetupChecklist.rows(privileged(Build.VERSION_CODES.TIRAMISU)) { asked += it; false }
        assertEquals(asked.distinct(), asked)
    }
}
