// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.transport

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlin.concurrent.thread
import net.prototux.aare.DiagLog
import net.prototux.aare.launch.AppLauncher
import net.prototux.aare.privileged.Privileged
import net.prototux.aare.service.ProjectionService

/**
 * Getting a car to look at the phone at all. Some (a 2020 Nissan Leaf) only ask a phone for Android
 * Auto while it offers its files (MTP): with the phone's USB on charging, or on debugging alone,
 * they say "USB device not supported" and never select a configuration. File transfer is then turned
 * on for this one connection.
 *
 * Never the phone's default ("Default USB configuration", svc usb setScreenUnlockedFunctions): with
 * one set, Android changes the functions at every lock and unlock and restarts adbd each time, and a
 * Shizuku started over adb dies with it. Changing the current functions leaves adbd running.
 */
object CarUsb {
    /** UsbManager's, hidden: the state of the phone's own port, sent to receivers registered in code. */
    private const val ACTION_USB_STATE = "android.hardware.usb.action.USB_STATE"
    /** A computer selects a configuration within a second. */
    private const val SETTLE_MS = 3_000L
    /** Switching drops the link and raises it again, which comes back here: not in circles. Short enough for a cable pulled and put back. */
    private const val AGAIN_AFTER_MS = 10_000L

    private val main = Handler(Looper.getMainLooper())
    private var switchedAt = 0L

    /**
     * The car has the phone as an accessory, link up. Android lists the accessory for seconds after
     * the link dropped, or even until the next one, and opening it then got in the way of the link
     * coming back (Leaf, 22 Dec 2026). True if Android doesn't say.
     */
    fun accessoryUp(context: Context): Boolean = now(context)?.let { it.connected && it.configured && it.accessory } ?: true

    /** The phone's own USB port, as Android last told everyone. */
    data class Port(val connected: Boolean, val configured: Boolean, val accessory: Boolean, val mtp: Boolean, val tethering: Boolean) {
        constructor(i: Intent) : this(i.getBooleanExtra("connected", false), i.getBooleanExtra("configured", false), i.getBooleanExtra("accessory", false),
            i.getBooleanExtra("mtp", false), i.getBooleanExtra("rndis", false) || i.getBooleanExtra("ncm", false))

        /** The only time the link may be restarted: a car has the phone. Anything else is somebody's computer, files or internet. */
        val car get() = connected && accessory && !tethering
        val ignored get() = ignored(connected, configured, accessory, mtp, tethering)
    }

    /** Read at the moment it matters: the broadcast is sticky, so asking for it answers at once. */
    private fun now(context: Context): Port? = runCatching {
        ContextCompat.registerReceiver(context.applicationContext, null, IntentFilter(ACTION_USB_STATE), ContextCompat.RECEIVER_NOT_EXPORTED)
    }.getOrNull()?.let(::Port)

    private var lastState = ""
    private val restarts = ArrayDeque<Long>()

    /** A host is there (a charger never is) and wants nothing of what the phone offers. Never while the phone shares its internet over USB: that isn't a car, and switching would cut it off. */
    fun ignored(connected: Boolean, configured: Boolean, accessory: Boolean, mtp: Boolean, tethering: Boolean = false): Boolean =
        connected && !configured && !accessory && !mtp && !tethering

    fun watch(context: Context) {
        val app = context.applicationContext
        val switch = Runnable { if (now(app)?.ignored == true) offerFiles(app) }
        val stuck = Runnable { restartLink(app, "the car stopped halfway through connecting") }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                main.removeCallbacks(switch)
                main.removeCallbacks(stuck)
                fun on(key: String) = i.getBooleanExtra(key, false)
                val state = listOf("connected", "configured", "accessory", "mtp").filter(::on).joinToString("+").ifEmpty { "nothing" }
                // Only what concerns a car: a charger or a computer isn't worth a line.
                if (state != lastState && ("accessory" in state || "accessory" in lastState)) DiagLog.add("USB link: $state")
                lastState = state
                if (on("connected") && !on("configured") && on("accessory")) main.postDelayed(stuck, SETTLE_MS)
                if (Port(i).ignored) main.postDelayed(switch, SETTLE_MS)
            }
        }
        // Sticky: a car already plugged in is told of at once.
        runCatching { ContextCompat.registerReceiver(app, receiver, IntentFilter(ACTION_USB_STATE), ContextCompat.RECEIVER_NOT_EXPORTED) }
    }

    internal fun offerFiles(context: Context) {
        val now = SystemClock.elapsedRealtime()
        if (switchedAt != 0L && now - switchedAt < AGAIN_AFTER_MS) return
        if (!Privileged.now(context).appLauncher) {
            byHand(context)
            return
        }
        switchedAt = now
        thread(name = "aare-usb-mode", isDaemon = true) {
            val ok = AppLauncher.command(context) { it.usbFileTransfer() }
            DiagLog.add("USB: the car ignored the phone, file transfer ${if (ok) "turned on for it" else "could not be turned on"}")
            if (!ok) byHand(context)
        }
    }

    /**
     * Has the car start over, through Shizuku or root. A car opens the talk once per link, at once:
     * one that found nobody listening then (Android was still asking for the permission) or was hung
     * up on (its certificate wasn't trusted yet) stays silent until the cable is replugged. At most
     * [MAX_RESTARTS] a minute, so that a car asking its driver something gets to finish.
     */
    fun restartLink(context: Context, why: String): Boolean {
        if (now(context)?.car != true) return false
        val now = SystemClock.elapsedRealtime()
        synchronized(restarts) {
            while (restarts.isNotEmpty() && now - restarts.first() > 60_000L) restarts.removeFirst()
            if (restarts.size >= MAX_RESTARTS || !Privileged.now(context).appLauncher) return false
            restarts.addLast(now)
        }
        thread(name = "aare-usb-restart", isDaemon = true) {
            // Asked again: reaching the helper can take seconds, and the car may be gone by then.
            if (now(context)?.car != true) return@thread
            val ok = AppLauncher.command(context) { it.usbRestart() }
            DiagLog.add("USB: $why; ${if (ok) "restarted the link" else "the link could not be restarted, replug the cable"}")
        }
        return true
    }

    private const val MAX_RESTARTS = 2

    private fun byHand(context: Context) {
        DiagLog.add("USB: the car ignores the phone as it is; asked for File transfer by hand")
        ProjectionService.usbIgnoredNotice(context)
    }
}
