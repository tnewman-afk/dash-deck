package net.prototux.aare.permissions

import net.prototux.aare.privileged.PrivilegedState

/**
 * The "Finish setting up" card on AARE's main screen: which rows it shows, in order, and which are
 * done. Pure, so it is tested on the JVM; the screen passes each [Capability]'s answer.
 *
 * Only what a drive needs: the runtime permissions, notification access and a way to send the car
 * audio. The other capabilities are asked for on the screen of the feature that uses them.
 */
object SetupChecklist {
    /** A row, with the capability it checks (none for the Shizuku shortcut and for audio, which is any capture method). */
    enum class Item(val capability: Capability?) {
        /** Shizuku is installed but doesn't run, as after every reboot: car sound and hosted apps are off without a word. */
        SHIZUKU_START(null),
        /** Shizuku runs and hasn't allowed the app: its prompt. First, as the next row and the car sound need it. */
        SHIZUKU_ALLOW(null),
        /** "Grant AARE's permissions with Shizuku": a shortcut, shown while Shizuku can grant a missing row. */
        SHIZUKU_GRANT(null),
        PERMISSIONS(Capability.RUNTIME_PERMISSIONS),
        NOTIFICATION_ACCESS(Capability.NOTIFICATION_LISTENER),
        /** Xiaomi's own switches: only there while one is off, so no other phone ever shows it. */
        HYPEROS(Capability.HYPEROS_BACKGROUND),
        AUDIO(null),
    }

    data class Row(val item: Item, val done: Boolean)

    /**
     * A way to send the car audio: the privileged system app, Shizuku or root with their car audio
     * gate, or a screen-capture consent.
     */
    fun audio(granted: (Capability) -> Boolean, privileged: PrivilegedState): Boolean =
        granted(Capability.PRIVILEGED_AUDIO) || privileged.audioShizuku || privileged.audioRoot || granted(Capability.SCREEN_CAPTURE)

    /**
     * What Shizuku still needs from the user, or null: nothing where root does its work, and nothing
     * on a phone that doesn't have it.
     */
    fun shizukuStep(privileged: PrivilegedState, installed: Boolean): Item? = when {
        privileged.rootUsable -> null
        privileged.shizukuNeedsPermission -> Item.SHIZUKU_ALLOW
        installed && !privileged.shizukuRunning -> Item.SHIZUKU_START
        else -> null
    }

    /**
     * The card's rows; empty when everything is done (no card). Each capability is asked once.
     * [extras]: the Shizuku shortcut also has something to offer that no row is about (SetupStep.extrasToOffer).
     */
    fun rows(privileged: PrivilegedState, shizukuInstalled: Boolean = false, extras: Boolean = false, granted: (Capability) -> Boolean): List<Row> {
        val answers = HashMap<Capability, Boolean>()
        val has = { c: Capability -> answers.getOrPut(c) { granted(c) } }
        val checked = Item.entries.mapNotNull { it.capability }.filter { it.appliesOn(privileged.sdk) }
        val audio = audio(has, privileged)
        val step = shizukuStep(privileged, shizukuInstalled)
        if (checked.all(has) && audio && step == null && !(extras && privileged.setupGrants)) return emptyList()
        val shizuku = privileged.setupGrants && (extras || checked.any { it.shizukuGrant != null && !has(it) })
        return Item.entries.mapNotNull { item ->
            val c = item.capability
            when {
                item == Item.SHIZUKU_START || item == Item.SHIZUKU_ALLOW -> Row(item, false).takeIf { item == step }
                item == Item.SHIZUKU_GRANT -> Row(item, false).takeIf { shizuku }
                item == Item.AUDIO -> Row(item, audio)
                item == Item.HYPEROS && has(Capability.HYPEROS_BACKGROUND) -> null
                c != null && c in checked -> Row(item, has(c))
                else -> null
            }
        }
    }
}
