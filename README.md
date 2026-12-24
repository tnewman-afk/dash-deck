# DashDeck

Android Auto for phones Google's app won't run on: Xiaomi China ROMs first of all. DashDeck speaks
the phone side of the Android Auto protocol itself, so it needs no system app, no root and no
unlocked bootloader. Shizuku gives it the few extra rights it uses.

It is a modified version of [AARE](https://github.com/prototux/AARE) by prototux and contributors,
who did the hard part. See [What's different](#whats-different-from-aare).

## Aurora

DashDeck's own car screen since 0.5: real glass over a living backdrop that takes its colours from the
album art. It is what a new install starts with; any other look is under *Car screen > Style*.

| | |
|---|---|
| ![Home](docs/screenshots/aurora/home.png) | ![Now playing](docs/screenshots/aurora/player.png) |
| ![Cruise view](docs/screenshots/aurora/cruise.png) | ![Control deck](docs/screenshots/aurora/deck.png) |

These show made-up apps, music and covers at 800 x 480. What it does and how: [docs/aurora.md](docs/aurora.md).

## Set up

1. Install and start [Shizuku](https://shizuku.rikka.app/) (or a fork of it).
2. Install and open DashDeck. Shizuku asks whether to allow it: choose **Always allow**. Missed it?
   Tap **Allow DashDeck in Shizuku** on the home screen.
3. Tap **Set up everything**. Through Shizuku it allows permissions, notification access, Xiaomi's
   background switches and battery limit, location all the time, Do Not Disturb, touch from the car
   (an accessibility service), videos and screen capture. Whatever couldn't be allowed is listed with
   its steps and a button to the right settings page. The button stays under *Advanced*.
4. Tap **Turn on** under *Maps & Waze in the car*.
5. Most factory head units only accept a certificate issued by Google:
   **Advanced > Phone certificates > Download certificate**.
6. Pair the car over Bluetooth for wireless, or plug in USB. A new USB car has to be trusted once:
   tap **Trust** on the phone, then reconnect.

Try it **parked** first. Shizuku has to be started again after a reboot: DashDeck's home screen says
when it isn't running.

Remove or disable AARE and Google's Android Auto: only one app can answer a car.

## What's different from AARE

- **HyperOS and MIUI:** Xiaomi's own background switches are detected, listed in the setup, and
  turned on through Shizuku. With them off, the app isn't started by the car and its USB and trust
  screens never appear, with no error anywhere.
- **Apps HyperOS kept from starting:** nearly every media and car app "did not accept the connection",
  because HyperOS lets no app start another without *Autostart*. DashDeck wakes the one app you open,
  when you open it, through Shizuku. No app's Autostart is changed, and nothing starts by itself.
- **Apps that only accept Google's Android Auto** (Spotify, YouTube, Telegram...) can be opened
  themselves on the car screen while parked; driving, their sound goes on with DashDeck's controls.
- **Google Maps and Waze:** set up in one tap, running on a car-sized display of their own. They stay
  up while driving and don't need the phone unlocked.
- **Waze no longer comes up as "Could not start Waze":** the version that refuses every host but
  Google's gives way to the one that works.
- **"USB device not supported":** some cars (a 2020 Nissan Leaf) only ask a phone for Android Auto while
  its USB is on file transfer. When a car ignores the phone, DashDeck turns that on for that one
  connection. It never touches *Default USB configuration*: anything but *No data transfer* there
  restarts adb at every lock, and Shizuku stops with it.
- **Cars that speak only once (Nissan):** they start talking within a moment of the link coming up, and
  not again. A link the car stays silent on for 8 seconds, stops halfway on, or was refused on before you
  tapped **Trust** is restarted for you, as if the cable had been replugged.
- **Apps that only accept Google's Android Auto** (YouTube, Spotify, Telegram, Stremio and others) open as the
  phone apps they are, on the car screen, through Shizuku.
- **"I'm parked":** some cars say "driving" while they stand. The button on every screen that is off while
  driving turns on Passenger mode, which stays on until you turn it off in Settings. The gear and the
  handbrake are believed over the driving signal, where the car sends them. The driver must not use the
  screen while driving.
- **Halo and other assistants with a voice screen** open from the car's voice button: on the car screen, or on
  the phone, by voice, while driving.
- **Not ended by a swipe:** HyperOS ends an app swiped out of the recent ones. DashDeck isn't listed there
  while a car is connected. *Clear all* still ends it.
- **Cars that ask first (Nissan and others over USB):** a car just plugged in gets a minute to start
  talking instead of 15 seconds, and tapping **Trust** connects at once instead of at the next replug.
- **Car audio can't be set to a method the phone doesn't have.** *Root* could be picked without root,
  and then nothing played, with a message to set up car audio.
- **Two fingers on hosted apps:** pinch to zoom the map from the car screen. Only one finger was sent on.
- **Shizuku is asked for on the first start**, and again from the home screen, which also says when it
  isn't running. It was a setting three taps deep.
- **One button sets up everything** Shizuku can, checks with Android that it worked, and guides you
  through the rest.
- A new look on the phone and in the car (the original is still there, as the *AARE* style).
- AARE's update check is off, since its releases can't update this app.

## Build

JDK 17 to 21 and the Android SDK (platform 37).

```sh
./gradlew :app:assembleFullDebug      # the app
./gradlew :app:assembleBesideDebug    # to install next to AARE, which defines the same permission
./gradlew :aap:test :app:testFullDebugUnitTest
```

On Windows, clone into a short path: the source tree is deep and the build tools stop at 260
characters.

To bring in AARE's changes: `git remote add upstream https://github.com/prototux/AARE.git`, then
`git fetch upstream` and `git merge upstream/main`. The Kotlin package is still
`net.prototux.aare`, and most of DashDeck's text is in `strings_dashdeck.xml`, to keep that easy.

## Documentation

Works in: [2020 Nissan Leaf](docs/nissan-leaf-2020.md), over USB.

AARE's documentation applies: [its README](docs/AARE-README.md), its
[wiki](https://github.com/prototux/AARE/wiki/Home) (tested cars, car audio, troubleshooting), and
the rest of [docs](docs).

## Licence

GPL-3.0-or-later, like AARE: see [LICENSE](LICENSE). Not affiliated with Google. Android Auto is a
trademark of Google LLC.
