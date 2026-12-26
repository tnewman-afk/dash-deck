// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.privileged

import android.content.Context
import android.content.Intent
import rikka.shizuku.Shizuku

/** Asking Shizuku for access, from any screen: its own prompt, or its app when it no longer prompts. */
object ShizukuAccess {
    /** Shizuku's package, which its forks keep: apps find the service by it. */
    const val PACKAGE = "moe.shizuku.privileged.api"
    private const val REQUEST = 43

    fun installed(context: Context): Boolean =
        runCatching { context.packageManager.getApplicationInfo(PACKAGE, 0).enabled }.getOrDefault(false)

    /**
     * Shows Shizuku's prompt. After "Deny and don't ask again" Shizuku answers a request with a
     * silent no, so a tap would seem dead: then its app is opened, where access is given by hand.
     * The answer reaches the screens through [Privileged.watch].
     */
    fun ask(context: Context) {
        val silenced = runCatching { Shizuku.shouldShowRequestPermissionRationale() }.getOrDefault(false)
        if (silenced || runCatching { Shizuku.requestPermission(REQUEST) }.isFailure) open(context)
    }

    /** Shizuku's own app, to start the service or to allow this one. False when it has no screen to open. */
    fun open(context: Context): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(PACKAGE)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) ?: return false
        return runCatching { context.startActivity(intent) }.isSuccess
    }
}
