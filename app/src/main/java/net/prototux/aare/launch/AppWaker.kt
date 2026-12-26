// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.launch

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import net.prototux.aare.privileged.Privileged
import net.prototux.aare.setup.HyperOs

/**
 * Opening an app in the car on HyperOS. Xiaomi lets no app start another one that isn't allowed to
 * "Autostart", and drops the attempt without a word: every media or car app not already running
 * said that it "did not accept the connection". Allowing Autostart would cure it, and would also
 * let each of those apps start whenever it likes, which is what the user turned off.
 *
 * So the shell wakes the one app the driver opened, then, through Shizuku or root
 * ([net.prototux.aare.privileged.PrivilegedCommand.WakeApp]); once it runs, Xiaomi lets it be
 * connected to. No setting of the app's changes, and nothing is ever woken but by opening it.
 */
object AppWaker {
    private const val TAG = "AareAppWaker"
    /** From the process being there to its services being ready to answer. */
    const val SETTLE_MS = 400L

    /** Whether a failed connection may be Xiaomi's doing, and there is a helper to do something about it. */
    fun applies(context: Context): Boolean = HyperOs.onThisPhone(context) && Privileged.now(context).appLauncher

    /** Wakes [pkg]; false if it couldn't, or needn't here. Blocks for the helper: off the main thread. */
    fun wakeBlocking(context: Context, pkg: String): Boolean {
        if (!applies(context)) return false
        val woken = AppLauncher.wakeApp(context, pkg)
        Log.i(TAG, if (woken) "woke $pkg, opened in the car" else "$pkg could not be woken")
        return woken
    }

    /** [wakeBlocking], then the time the app needs to answer. */
    suspend fun wake(context: Context, pkg: String): Boolean {
        val woken = withContext(Dispatchers.IO) { wakeBlocking(context, pkg) }
        if (woken) delay(SETTLE_MS)
        return woken
    }
}
