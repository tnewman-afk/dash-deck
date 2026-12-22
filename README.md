# DashDeck

Android Auto for phones Google's app won't run on: Xiaomi China ROMs first of all. DashDeck speaks
the phone side of the Android Auto protocol itself, so it needs no system app, no root and no
unlocked bootloader. Shizuku gives it the few extra rights it uses.

It is a modified version of [AARE](https://github.com/prototux/AARE) by prototux and contributors,
who did the hard part. See [What's different](#whats-different-from-aare).

## Set up

1. Install and start [Shizuku](https://shizuku.rikka.app/) (or a fork of it).
2. Install DashDeck, open **Audio > Shizuku or root**, and allow it in Shizuku.
3. Back on the home screen, tap **Grant DashDeck's permissions with Shizuku**. On HyperOS this also
   turns on Autostart, Show on Lock screen, Open new windows from the background and No battery
   restrictions.
4. Tap **Turn on** under *Maps & Waze in the car*.
5. Most factory head units only accept a certificate issued by Google:
   **Advanced > Phone certificates > Download certificate**.
6. Pair the car over Bluetooth for wireless, or plug in USB. A new USB car has to be trusted once:
   tap **Trust** on the phone, then reconnect.

Try it **parked** first. Shizuku has to be started again after a reboot.

Remove or disable AARE and Google's Android Auto: only one app can answer a car.

## What's different from AARE

- **HyperOS and MIUI:** Xiaomi's own background switches are detected, listed in the setup, and
  turned on through Shizuku. With them off, the app isn't started by the car and its USB and trust
  screens never appear, with no error anywhere.
- **Google Maps and Waze:** set up in one tap, running on a car-sized display of their own. They stay
  up while driving and don't need the phone unlocked.
- **Waze no longer comes up as "Could not start Waze":** the version that refuses every host but
  Google's gives way to the one that works.
- **Two fingers on hosted apps:** pinch to zoom the map from the car screen. Only one finger was sent on.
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

AARE's documentation applies: [its README](docs/AARE-README.md), its
[wiki](https://github.com/prototux/AARE/wiki/Home) (tested cars, car audio, troubleshooting), and
the rest of [docs](docs).

## Licence

GPL-3.0-or-later, like AARE: see [LICENSE](LICENSE). Not affiliated with Google. Android Auto is a
trademark of Google LLC.
