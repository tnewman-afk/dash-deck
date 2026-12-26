<!-- Copyright (C) 2026 Thomas Newman (https://javalsta.com)
     Part of DashDeck: https://github.com/tnewman-afk/dash-deck
     SPDX-License-Identifier: GPL-3.0-or-later -->

# Aurora

DashDeck's own car screen (`ui/car/aurora`): a layout and a theme, chosen like any other under *Style*.

## Using it

- **Dock.** The time (a tap opens the control deck), the map (the next turn while one is coming), the
  music (the cover, in a ring that fills as the song goes), the phone, recent apps, home and voice.
- **Home.** The first card of the dashboard's order is the big one, the second sits beside it, and the
  rest share a stack: flick it up or down. Directions, and an event within 45 minutes, come to the front
  by themselves. A saved layout from the layout editor is used instead of all this, with its cards in glass.
- **Cruise view.** Swipe the home to the left: speed, heading, height, and the drive so far. The speed is
  the car's own sensor, else its GPS.
- **Now playing.** Parked, it opens on the lyrics screen: the cover, the song and its controls on one
  side, its words on the other with the line being sung lit, and the sound along the bottom, all in the
  cover's light. A tap on a line goes there; dragged, the words come back to the song after a moment. The
  note button changes to the plain player and back, and it opens the way it was left. Flick the cover for
  the next or previous song.
- **The sound on the home card.** The music card's visualizer is the lyrics screen's row of lights: in the
  cover's colours, standing on the song's title, clear of the words and buttons. A visualizer card without
  colours of its own looks the same. It follows the opacity setting, not the bars' colours, shape and fall.
- **Control deck.** Tap the time, or pull down from the middle of the top edge: day or night, the
  backdrop's mood, less motion, passenger mode, screen off, editing the home, and home actions.

## While driving

The backdrop slows to 10 frames a second, the sound's visual and the lyrics are off, titles scroll once
instead of round and round, and the queue is as short as on the dashboard. Under a full-screen app the
backdrop stands still.

## Lyrics

They come from [lrclib.net](https://lrclib.net), which is sent the song's title and artist (and sees the
phone's internet address, as any site does), only while the lyrics screen is open. A switch in the car's
settings turns them off. They are kept in memory only. Times are only taken from a recording of the same
length (within 4 s), as another cut's would drift; failing that the words are shown without times. The lit
line follows what the car's speakers play, by the visualizer's model of how far they are behind the phone
(`TapRing.leadMs`) and its delay setting.

**SoundCloud** (and YouTube) name the uploader as the artist, and often the real one in the title: "Artist -
Title (prod. Someone) [FREE DL]". `songsOf` reads the song out of that and asks for it first. Failing that, a
title alone will do when the library has one artist's song of that name and length. A sped up, slowed or
remixed upload gets the song's words without their times.

**Spotify** lets only Google's Android Auto connect to its library. Its player runs from Android's media
session instead (song, cover, position, play, skip, seek), and the library button opens Spotify itself on
the car screen, whose note button comes back (`MediaAppScreen`, `playerOnly`). So does any app that refuses.

## How it is drawn

- **Two scenes.** The backdrop is drawn into one graphics layer, backdrop and screens together into
  another. Cards are glass over the first, what floats (dock, banners, calls, the deck) over the second.
- **Glass** (`Glass.kt`). Blur from Android 12. From Android 13 a shader also bends the picture at the edges
  and lights the rim, from a direction that turns with the car's heading. Older phones get tinted panes.
- **Backdrop** (`AuroraBackdrop.kt`). A shader from Android 13, soft circles before. With clear skies at night it
  has stars, and rain or snow when the weather does.
- **Colours** (`AuroraPalette.kt`). Four hues from the cover, held to a brightness that keeps all text at
  WCAG AA on them, whatever the cover: `AuroraPaletteTest` checks every hue, every mood and random covers.
- **Maps** of hosted navigation apps draw into a `TextureView` here, not a `SurfaceView`, so that they can
  have round corners, move with their pane and be seen through glass.
- **The knob.** Every control is a `carClickable` or a `carAdjustable`, as elsewhere.

## Looking at it without a car

Debug builds have a screen with made-up content:

```sh
adb shell am start -n app.dashdeck/net.prototux.aare.showcase.ShowcaseActivity --es screen music --ei song 1 --ez night false
```

`ShowcaseActivity` lists what else it takes. `adb shell wm size 800x480` and `wm density 160` give an emulator a
car's screen (`wm size reset` and `wm density reset` undo it).
