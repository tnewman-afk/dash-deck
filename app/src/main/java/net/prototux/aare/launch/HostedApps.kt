// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.launch

import androidx.compose.runtime.RememberObserver

/**
 * The launched navigation apps, which outlive their screens. Closing a launched app's screen ends
 * its display, and opening it again starts the app afresh: a route set in Waze was gone after one
 * look at the home screen. A navigation app is parked instead: it stays on its display, which has
 * nothing to draw into, and the next screen of it hands that display a new surface.
 *
 * Two screens of one app are live at once while one gives way to the other, so they share it, and
 * the last to leave parks it. Main thread.
 */
internal class HostedApps {
    /** An app with its state and its helper, for as many screens as show it. */
    class App(val model: LaunchModel, val session: LaunchSession) {
        internal var screens = 0
    }

    private val apps = HashMap<String, App>()
    private var closed = false

    /** The app under the helper key [key], kept or made by [open]; [release] it once for each call. */
    fun acquire(key: String, open: () -> App): App {
        val app = if (closed) open() else apps.getOrPut(key, open)
        app.screens++
        return app
    }

    /** A screen of [app] has closed: with no other left it is parked, or let go when it isn't running. */
    fun release(key: String, app: App) {
        if (--app.screens > 0) return
        if (!closed && apps[key] === app && app.model.started) app.session.park() else letGo(key, app)
    }

    /** The helper of [app] died. A parked one is forgotten, so the next screen starts it as new; else its screen says so. */
    fun died(key: String, app: App) {
        if (app.screens == 0) letGo(key, app) else app.model.send(LaunchEvent.HelperDied)
    }

    /** The car has gone: every app is let go, and none is kept from now on. */
    fun close() {
        closed = true
        apps.entries.toList().forEach { (key, app) -> letGo(key, app) }
    }

    private fun letGo(key: String, app: App) {
        if (apps[key] === app) apps.remove(key)
        app.model.send(LaunchEvent.Disposed)
        app.session.release()
    }

    /**
     * One screen's hold on an app, for `remember`: taken as the screen is composed, so before the
     * screen it replaces has gone, and given back when it is forgotten or never shown.
     */
    class Lease(private val hosted: HostedApps, private val key: String, open: () -> App) : RememberObserver {
        val app = hosted.acquire(key, open)
        override fun onRemembered() = Unit
        override fun onForgotten() = hosted.release(key, app)
        override fun onAbandoned() = hosted.release(key, app)
    }
}
