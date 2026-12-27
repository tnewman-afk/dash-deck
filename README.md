<div align="center">

<img src="docs/screenshots/banner.svg" width="100%" alt="DashDeck: Android Auto, built for China ROMs. Works on every other Android phone too.">

<br>

[![Release](https://img.shields.io/github/v/release/tnewman-afk/dash-deck?style=flat-square&labelColor=141A2E&color=FF9F43&label=release)](../../releases/latest)
![Built for China ROMs](https://img.shields.io/badge/built%20for-China%20ROMs-FF5D8F?style=flat-square&labelColor=141A2E)
![Android 7+](https://img.shields.io/badge/Android-7%2B-2BE0B5?style=flat-square&labelColor=141A2E)
![No root](https://img.shields.io/badge/root-not%20needed-7A5CFF?style=flat-square&labelColor=141A2E)
[![Based on AARE](https://img.shields.io/badge/based%20on-AARE-FF9F43?style=flat-square&labelColor=141A2E)](https://github.com/prototux/AARE)
[![GPL-3.0](https://img.shields.io/badge/license-GPL--3.0--or--later-8FB4FF?style=flat-square&labelColor=141A2E)](LICENSE)

**[Download](../../releases/latest)** · **[Aurora](#aurora)** · **[Set up](#set-up)** · **[What's different](#whats-different-from-aare)** · **[Cars](#cars)** · **[Build](#build)**

</div>

**Android Auto, built for China ROMs.** Google's app has to be part of the phone's system, and China
ROMs usually ship without it, so installing it yourself isn't enough. DashDeck doesn't need it. It
speaks the phone's side of the Android Auto protocol itself: plug in or connect wirelessly, and your
maps, music and messages are on the car's screen.

- **No root, no unlocked bootloader and no Google Play services.** [Shizuku](https://shizuku.rikka.app/)
  gives it the few extra rights it uses.
- **Made for how China ROMs behave.** They like to stop apps in the background and block them from
  starting each other. DashDeck [works around that](#whats-different-from-aare).
- **Chinese map apps count as navigation.** Amap, Baidu Maps and Tencent Maps stay up on the car screen
  while you drive.

**Not on a China ROM? It works on every other phone too,** from Android 7 up. The China ROM fixes
only switch on where they're needed.

> **中文：** 为国行 ROM 打造的 Android Auto。无需 Root，无需解锁 Bootloader，无需谷歌服务，配合 Shizuku 使用。
> 其他 Android 7 及以上的手机同样可用。

DashDeck is a modified version of **[AARE](https://github.com/prototux/AARE)** by prototux and contributors,
who did the hard part.

## Aurora

DashDeck's own car screen: real glass over a living backdrop that takes its colours from the album art.

<p align="center"><img src="docs/screenshots/aurora/wide.png" width="100%" alt="Aurora on a wide car screen: the map, the music, the time and the next appointment"></p>

| | |
|---|---|
| ![Home](docs/screenshots/aurora/home.png) | ![Now playing](docs/screenshots/aurora/player.png) |
| **Home.** The road ahead, the music, and your next appointment one tap away | **Now playing.** Lit by the cover. While parked, lyrics follow the song |
| ![Directions](docs/screenshots/aurora/directions.png) | ![Cruise view](docs/screenshots/aurora/cruise.png) |
| **Directions.** The next turn comes to the front by itself | **Cruise.** Swipe left for speed, heading, height and the drive so far |
| ![Control deck](docs/screenshots/aurora/deck.png) | ![By day](docs/screenshots/aurora/day.png) |
| **Control deck.** Tap the time for moods, passenger mode and screen off | **By day.** Follows the car between day and night |

<p align="center"><sub>Made-up apps, music and covers. All but the first at 800 x 480.</sub></p>

The text stays readable over any cover: every hue is held to WCAG AA contrast, and a test checks it. While
you drive, the backdrop slows down and the lyrics are off. How it is drawn: [docs/aurora.md](docs/aurora.md).
Prefer another look? AARE's styles are all still there, under *Car screen > Style*.

## Set up

1. Install and start [Shizuku](https://shizuku.rikka.app/) (or a fork of it).
2. Install DashDeck from the [latest release](../../releases/latest) and open it. Shizuku asks whether to allow it: choose **Always allow**. Missed it?
   Tap **Allow DashDeck in Shizuku** on the home screen.
3. Tap **Set up everything**. Through Shizuku it allows permissions, notification access, Xiaomi's
   background switches and battery limit, location all the time, Do Not Disturb, touch from the car
   (an accessibility service), videos and screen capture. Whatever couldn't be allowed is listed with
   its steps and a button to the right settings page. The button stays under *Advanced*.
4. Tap **Turn on** under *Maps & Waze in the car*.
5. Pair the car over Bluetooth for wireless, or plug in USB. A new USB car has to be trusted once:
   tap **Trust** on the phone, then reconnect.

Most factory head units only accept a certificate issued by Google. DashDeck comes with the one from
Google's Android Auto app and downloads the next one before it expires, so there is nothing to set up. The
switch is under **Advanced > Phone certificates**.

Try it **parked** first. Shizuku has to be started again after a reboot: DashDeck's home screen says
when it isn't running.

Remove or disable AARE and Google's Android Auto: only one app can answer a car.

## What's different from AARE

AARE's apps, styles and car support, plus:

<details open>
<summary><b>On China ROMs</b></summary>

- **HyperOS and MIUI:** Xiaomi's own background switches are detected, listed in the setup, and
  turned on through Shizuku. With them off, the app isn't started by the car and its USB and trust
  screens never appear, with no error anywhere.
- **Apps HyperOS kept from starting:** nearly every media and car app "did not accept the connection",
  because HyperOS lets no app start another without *Autostart*. DashDeck wakes the one app you open,
  when you open it, through Shizuku. No app's Autostart is changed, and nothing starts by itself.
- **Not ended by a swipe:** HyperOS ends an app swiped out of the recent ones. DashDeck isn't listed there
  while a car is connected. *Clear all* still ends it.

</details>

<details>
<summary><b>Apps on the car screen</b></summary>

- **Apps that only accept Google's Android Auto** (Spotify, YouTube, Telegram...) can be opened
  themselves on the car screen while parked; driving, their sound goes on with DashDeck's controls.
- **Apps that only accept Google's Android Auto** (YouTube, Spotify, Telegram, Stremio and others) open as the
  phone apps they are, on the car screen, through Shizuku.
- **Google Maps and Waze:** set up in one tap, running on a car-sized display of their own. They stay
  up while driving and don't need the phone unlocked.
- **Your route stays:** going home or to another app and back leaves Waze or Google Maps running as it was.
- **Waze no longer comes up as "Could not start Waze":** the version that refuses every host but
  Google's gives way to the one that works.
- **Two fingers on hosted apps:** pinch to zoom the map from the car screen. Only one finger was sent on.
- **Halo and other assistants with a voice screen** open from the car's voice button: on the car screen, or on
  the phone, by voice, while driving.
- **"I'm parked":** some cars say "driving" while they stand. The button on every screen that is off while
  driving turns on Passenger mode, which stays on until you turn it off in Settings. The gear and the
  handbrake are believed over the driving signal, where the car sends them. The driver must not use the
  screen while driving.

</details>

<details>
<summary><b>Cars that wouldn't connect</b></summary>

- **"USB device not supported":** some cars (a 2020 Nissan Leaf) only ask a phone for Android Auto while
  its USB is on file transfer. When a car ignores the phone, DashDeck turns that on for that one
  connection. It never touches *Default USB configuration*: anything but *No data transfer* there
  restarts adb at every lock, and Shizuku stops with it.
- **Cars that speak only once (Nissan):** they start talking within a moment of the link coming up, and
  not again. A link the car stays silent on for 8 seconds, stops halfway on, or was refused on before you
  tapped **Trust** is restarted for you, as if the cable had been replugged.
- **Cars that ask first (Nissan and others over USB):** a car just plugged in gets a minute to start
  talking instead of 15 seconds, and tapping **Trust** connects at once instead of at the next replug.
- **Cars that only accept Google's certificate** work from the first connection: it is in the app and
  [keeps itself current](docs/certificates.md). AARE has you download it, and again every few months.
- **Car audio can't be set to a method the phone doesn't have.** *Root* could be picked without root,
  and then nothing played, with a message to set up car audio.

</details>

<details>
<summary><b>Setup and the rest</b></summary>

- **Shizuku is asked for on the first start**, and again from the home screen, which also says when it
  isn't running. It was a setting three taps deep.
- **One button sets up everything** Shizuku can, checks with Android that it worked, and guides you
  through the rest.
- A new look on the phone and in the car (the original is still there, as the *AARE* style).
- AARE's update check is off, since its releases can't update this app.

</details>

## Cars

| Car | Connection | |
|---|---|---|
| 2020 Nissan Leaf | USB | Works since 0.3.3. [How it was made to](docs/nissan-leaf-2020.md), message by message |

AARE keeps a longer [list of tested cars](https://github.com/prototux/AARE/wiki/Tested-head-units), a good
place to look yours up. Tried it with DashDeck? [Tell us how it went](../../issues/new/choose).

## Build

JDK 17 to 21 and the Android SDK (platform 37).

```sh
./gradlew :app:assembleFullDebug      # the app
./gradlew :app:assembleBesideDebug    # to install next to AARE, which defines the same permission
./gradlew :aap:test :app:testFullDebugUnitTest
```

Every build downloads the current phone certificate and puts it in the app, and stops if it isn't genuine
or has less than two weeks left. `-Pdashdeck.bundleCert=false` builds without it.

On Windows, clone into a short path: the source tree is deep and the build tools stop at 260
characters.

To bring in AARE's changes: `git remote add upstream https://github.com/prototux/AARE.git`, then
`git fetch upstream` and `git merge upstream/main`. The Kotlin package is still
`net.prototux.aare`, and most of DashDeck's text is in `strings_dashdeck.xml`, to keep that easy.

## Documentation

AARE's documentation applies: [its README](docs/AARE-README.md), its
[wiki](https://github.com/prototux/AARE/wiki/Home) (tested cars, car audio, troubleshooting), and
the rest of [docs](docs).

## Licence

GPL-3.0-or-later, like AARE: see [LICENSE](LICENSE). Not affiliated with Google. Android Auto is a
trademark of Google LLC. The phone certificate and key in the app come from Google's Android Auto: they
aren't part of this source, and the licence doesn't cover them.

AARE is copyright its contributors. DashDeck's changes to it, made since December 2026, are
Copyright (C) 2026 Thomas Newman ([javalsta.com](https://javalsta.com)): the files with that notice at the
top, DashDeck's changes to AARE's own files, and DashDeck's pictures.

**If you use them, credit them.** An additional term under section 7(b) of the GPL-3.0, for those parts
only: anything you share that contains them, changed or not, must keep their copyright notices, and must
keep this credit in its legal notices (the About screen, if it has one):

> Based on DashDeck by Thomas Newman (https://javalsta.com), https://github.com/tnewman-afk/dash-deck
