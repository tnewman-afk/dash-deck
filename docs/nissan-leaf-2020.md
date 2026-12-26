<!-- Copyright (C) 2026 Thomas Newman (https://javalsta.com)
     Part of DashDeck: https://github.com/tnewman-afk/dash-deck
     SPDX-License-Identifier: GPL-3.0-or-later -->

# 2020 Nissan Leaf (USB)

**Works since DashDeck 0.3.3.** Phone: Xiaomi 17 Pro Max, HyperOS 4 / Android 17, China ROM.

## First try, 22 December 2026, DashDeck 0.2.0

| Time | What the phone recorded |
|---|---|
| 18:03:12 | USB connected but never configured for 53 s. The phone offered debugging only. The car: "USB device not supported". |
| 18:04:09 | USB switched to file transfer (MTP). The car asked for Android Auto at once and started accessory mode. |
| 18:04:12 | DashDeck opened the link. The car sent no version request, the first message of a session. |
| 18:04:41 | DashDeck was swiped out of the recent apps, which made HyperOS end it (`SwipeUpClean`). |
| 18:04:45 | Reconnected. Still nothing from the car. |
| 18:05:07 | Disconnected from the phone, after 22 s. |
| 18:05:11 | USB connected but not configured again, twice, as at the start. |

## Second try, 22 December 2026, DashDeck 0.3.1

| Time | What the phone recorded |
|---|---|
| 20:25:17 | The car asked for Android Auto with USB on debugging only: file transfer isn't always needed. |
| 20:25:21 | Link up. Android asked for permission, so DashDeck opened it 2 s late. The car stayed silent. |
| 20:26:06 | Opened in 0.1 s. The car spoke at once (protocol 1.3) and started TLS. DashDeck refused its certificate. |
| 20:26:08 | **Trust** tapped. DashDeck opened the same link again: silent. |
| 20:26:32 | Link up, version exchanged, link dropped by the car after 0.3 s, as it always does once. |
| 20:26:34 | DashDeck opened the accessory while the link was still down, and the car never finished connecting. |
| 20:26:40 | The leftover of that opening took down the next link too. |

## What the car does

- It brings the link up, drops it after 0.2 to 0.4 s, and brings it up again about 1.5 s later.
- It asks for the protocol version once per link, straight away. Nobody listening then means silence.
- Its certificate isn't one DashDeck knows, so it needs **Trust** once (given, SHA-256 `26190312...`).

## Fixed in 0.3.3

- The accessory is opened only while its link is up, and an old link is let go before the next is opened.
- After **Trust**, after 8 s of silence, or when the car stops halfway, the link is restarted through
  Shizuku, at most twice a minute.
- USB mode is never touched while the phone shares its internet over USB.

## Third try, 22 December 2026, DashDeck 0.3.3

It works. Up in under a second: protocol 1.3, TLS 1.2, 9 of 9 channels, 800x480 at 30 frames, H.264,
music at 48 kHz and guidance at 16 kHz, touch, the car's microphone and its GPS (to 7 m).
The car's certificate is Nissan's own. It sometimes says "driving" while parked.

## A slow picture and late touches, 24 December 2026, DashDeck 0.5.0

Crossy Road ran behind, up to half a minute between a touch and its answer. The log: 75 to 103 frames a
second sent to a screen that takes 30. The car acks a frame when it arrives, not when it shows it, so
its ack window held nothing back and the frames queued up in the car.

- `KEY_FRAME_RATE` is a hint, not a limit: the encoder now gets a real one (`VideoEncoder.maxFps`), and
  the car screen draws no more often than the car shows (`ProjectionDisplay.pace`).
- Measured with the desktop head unit on the same phone, in Crossy Road: 111 frames a second before,
  29.5 after; DashDeck's own processor use 41% of a core before, 21% after. **Not yet tried in the car.**
- `VirtualDisplayConfig.setRequestedRefreshRate` would be the obvious way, but the car's display froze
  as the game opened once it was in use on this phone.
- A game still running is brought over rather than restarted: Unity crashed on the restart.

## Connecting, parked the first time

1. Check Shizuku is running, unlock the phone, open DashDeck, then plug it in once.
2. Leave the cable alone, even if the car says "not supported": a stuck link restarts itself within 20 s.
3. If the phone shows **Trust** or asks about USB, tap it. Both are needed once.
