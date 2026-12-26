// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.host

/** Whether the car itself says it is held, for cars whose driving signal says otherwise while they stand. */
object ParkedClaim {
    /**
     * In Park, or on the handbrake while a [speed] (m/s) says it stands. Without a speed the
     * handbrake alone isn't enough, as some cars always send it as on.
     */
    fun held(park: Boolean, brake: Boolean, speed: Float?): Boolean =
        (speed == null || speed < 1f) && (park || (brake && speed != null))
}
