# 2020 Nissan Leaf (USB)

Not working yet. Phone: Xiaomi 17 Pro Max, HyperOS 4 / Android 17, China ROM, DashDeck 0.2.0.

## First try, 22 December 2026

| Time | What the phone recorded |
|---|---|
| 18:03:12 | USB connected but never configured for 53 s. The phone offered debugging only. The car: "USB device not supported". |
| 18:04:09 | USB switched to file transfer (MTP). The car asked for Android Auto at once and started accessory mode. |
| 18:04:12 | DashDeck opened the link. The car sent no version request, the first message of a session. |
| 18:04:41 | DashDeck was swiped out of the recent apps, which made HyperOS end it (`SwipeUpClean`). |
| 18:04:45 | Reconnected. Still nothing from the car. |
| 18:05:07 | Disconnected from the phone, after 22 s. |
| 18:05:11 | USB connected but not configured again, twice, as at the start. |

## Known and unknown

- **Not supported message, 0.3.1:** a car that ignores the phone for 3 s gets file transfer turned on for
  that connection. Not tried in the car yet. (0.3.0 made it the phone's USB default instead, which
  stops Shizuku at every screen lock. Undone.)
- **Swipe, 0.3.0:** DashDeck leaves the recent apps during a connection. *Clear all* still ends it.
- **Unexplained:** why the car stayed silent. It may have been asking something on its own screen, or
  have been upset by the USB changes and the restart. Another Nissan does the same:
  [AARE #432](https://github.com/prototux/AARE/issues/432).

## Next try, parked

1. Check Shizuku is running, unlock the phone, open DashDeck, then plug it in. The car may say "not
   supported" for a moment: give it 10 seconds.
2. Look at the car's screen. Accept any question, or tap Android Auto if it is in the menu.
3. If the phone shows **Trust**, tap it.
4. Leave it alone for a full minute.
5. If it fails, unplug, wait 10 seconds and try once more.

Note exactly what the car's screen showed while DashDeck was waiting: the phone can't record that.
The connection log is under *Advanced*, with the detailed protocol log on by default since 0.3.0.
