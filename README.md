<img src="docs/app-icon.png" width="96" height="96" alt="Opensung Sketch">

# Opensung Sketch

An S Pen drawing studio for Galaxy tablets, built as the creative companion to
[Opensung S Pen Manager](https://github.com/Brick098TheFirst/PalmRejectionFix). It is
Samsung-inspired and pen-first: pressure changes the line, tilt steers the calligraphy
nib, the side button becomes a temporary eraser, and fingers are ignored while the pen
is drawing.

## Features

- **11 tools** — Ink pen, Fountain, Pencil, Marker, Highlighter, Calligraphy, Airbrush,
  Neon, Watercolour, Crayon and Eraser.
- **Real S Pen input** — pressure-sensitive stroke width, tilt-aware calligraphy,
  button-hold quick erase and palm rejection (finger drawing is opt-in).
- **Three 32-bit layers** — Bottom, Middle and Top with per-layer visibility, clearing,
  and stroke-vector undo/redo that survives rotation.
- **Eight paper styles** — White, Cream, Dot grid, Lined, Comic, Kraft, Charcoal and a
  generated Galaxy starfield.
- **Expressive studio UI** — wide tablet layout with a tool rail and options panel,
  compact layout for smaller screens, large 28–36 dp shapes, dynamic Material You colour
  on Android 12+, and the new Opensung pen-sparkle icon from `USETHISICON.png`.
- **Save, share and hand-off** — PNG exports go to `Pictures/Opensung Sketch`, the share
  sheet sends a PNG anywhere, and a finished sketch can be sent straight into
  **Opensung Notes** as the first page of a new `.xnote`.
- **S Pen Manager integration** — the S Pen Manager's Sketch action launches a fresh
  canvas with `com.opensung.sketch.action.NEW_SKETCH`.

## Install

Download the latest signed APK from
[Releases](https://github.com/Brick098TheFirst/OpensungSketch/releases) and install it.
Android 10 (API 29) or newer is required. Root is not required.

## Build

```sh
./gradlew testDebugUnitTest
./gradlew assembleDebug
# release signing reads keystore.properties (storeFile, storePassword, keyAlias, keyPassword)
./gradlew assembleRelease
```

The release workflow signs with the shared Opensung keystore from the
`ANDROID_KEYSTORE_B64` and `ANDROID_KEYSTORE_PASS` repository secrets, so updates install
in place over earlier builds and alongside the rest of the Opensung suite.

## License

MIT. Icons: Material Symbols (Apache 2.0). Built with AI assistance; designed for
S Pen tablets such as the Galaxy Tab S7 FE running LineageOS.
