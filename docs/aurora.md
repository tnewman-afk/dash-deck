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
- **Now playing.** Flick the cover for the next or previous song. Lyrics and the queue open beside it.
  While parked, the sound itself moves along the bottom of the screen.
- **Control deck.** Tap the time, or pull down from the middle of the top edge: day or night, the
  backdrop's mood, less motion, passenger mode, screen off, editing the home, and home actions.

## While driving

The backdrop slows to 10 frames a second, the sound's visual and the lyrics are off, titles scroll once
instead of round and round, and the queue is as short as on the dashboard. Under a full-screen app the
backdrop stands still.

## Lyrics

Off until turned on. They come from [lrclib.net](https://lrclib.net), which is sent the song's title and
artist (and sees the phone's internet address, as any site does). They are kept in memory only.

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
