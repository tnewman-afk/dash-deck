// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.setup

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.os.Process
import net.prototux.aare.privileged.HiddenApi

/**
 * Xiaomi's HyperOS (and MIUI) adds switches of its own on top of Android's permissions, off for a
 * sideloaded app and shown nowhere near them. With them off, Android drops what a drive needs
 * without a word: AARE isn't started when the car connects, and the USB and trust screens it opens
 * from the background never appear. They are app-ops with Xiaomi's own numbers, which the shell
 * may set: the Shizuku setup does ([ShizukuSetup.allowHyperOsOp]).
 */
object HyperOs {
    /** Only these, by Xiaomi's number: what a drive needs, and nothing the user would miss turning on. */
    enum class Op(val code: Int) {
        /** "Autostart": started by the car's Bluetooth or USB while not running. */
        AUTOSTART(10008),
        /** "Show on Lock screen": the USB and trust screens with the phone locked. */
        SHOW_WHEN_LOCKED(10020),
        /** "Open new windows while running in the background": the same screens from the pocket. */
        BACKGROUND_START(10021),
    }

    /** Xiaomi's security app, which owns these switches; on every HyperOS and MIUI build, China or global. */
    const val SECURITY_CENTER = "com.miui.securitycenter"

    /** Whether the phone has these switches: a Xiaomi, Redmi or POCO running Xiaomi's own Android. */
    fun isHyperOs(manufacturer: String?, hasSecurityCenter: Boolean): Boolean =
        manufacturer.equals("Xiaomi", ignoreCase = true) && hasSecurityCenter

    fun onThisPhone(context: Context): Boolean = isHyperOs(
        Build.MANUFACTURER,
        runCatching { context.packageManager.getApplicationInfo(SECURITY_CENTER, 0) }.isSuccess,
    )

    /**
     * The switches still off, from each one's app-op mode (null: this build doesn't answer for it).
     * An unknown one isn't reported: nothing could ever tick it, and setup would never finish.
     */
    fun off(mode: (Op) -> Int?): List<Op> = Op.entries.filter { op -> mode(op)?.let { it != AppOpsManager.MODE_ALLOWED } ?: false }

    fun off(context: Context): List<Op> = off { mode(context, it) }

    /** Whether nothing is left to allow here: always so on another phone. */
    fun ready(context: Context): Boolean = !onThisPhone(context) || (off(context).isEmpty() && batteryExempt(context))

    /** Whether Android's battery optimisation leaves AARE alone ("No restrictions" in Xiaomi's settings). */
    fun batteryExempt(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

    /** Xiaomi's "Other permissions" page for AARE, where the user finds the same switches. */
    fun settingsPage(context: Context): Intent =
        Intent("miui.intent.action.APP_PERM_EDITOR").setPackage(SECURITY_CENTER).putExtra("extra_pkgname", context.packageName)

    /** The numbered check is hidden: Android's public one takes only the names of its own app-ops. */
    private fun mode(context: Context, op: Op): Int? = runCatching {
        HiddenApi.exempt("Landroid/app/AppOpsManager;")
        val int = Int::class.javaPrimitiveType
        AppOpsManager::class.java.getMethod("checkOpNoThrow", int, int, String::class.java)
            .invoke(context.getSystemService(AppOpsManager::class.java), op.code, Process.myUid(), context.packageName) as Int
    }.getOrNull()
}
