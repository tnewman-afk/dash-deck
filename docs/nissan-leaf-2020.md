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

Checked with a PC switching the phone into accessory mode over USB and then staying silent. A full
session over USB with a real car is still to be seen.

## Next try, parked

1. Check Shizuku is running, unlock the phone, open DashDeck, then plug it in once.
2. Leave the cable alone for a full minute, even if the car says "not supported": the link restarts itself.
3. If the phone shows **Trust** or asks about USB, tap it.
4. Note what the car's screen showed.
