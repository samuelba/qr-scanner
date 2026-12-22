<p align="center">
  <img src="docs/icon.svg" width="128" height="128" alt="QR Scanner app icon">
</p>

# QR Scanner

An Android app for scanning and creating QR codes and barcodes. It is built with Kotlin, Jetpack Compose and Material 3.

## What it does

- **Scan** with the camera. You can turn on the light, zoom and switch cameras. You can also scan a picture from your gallery. If a picture holds several codes, you choose which one to open.
- **Understand** what a code holds: links, Wi-Fi, contacts, email, phone, SMS, places, calendar events, products and plain text. Each type gets fitting quick actions.
- **Create** QR codes from text, links, Wi-Fi, email, phone, SMS or contacts. You can also make 12 barcode types (EAN-13/8, UPC-A/E, Code 128/39/93, Codabar, ITF, Data Matrix, Aztec, PDF417). Your input is checked, including check digits.
- **Style** a code with a colour preset and square or rounded dots.
- **Export** pictures to the gallery (Pictures/QR Scanner) or share them as PNG.
- **History** with search, filters, favourites and swipe-to-delete with undo.
- **Settings**: vibrate, beep, copy automatically, keep history, theme, and wallpaper colours on Android 12 and newer.

## Requirements

- JDK 17 or newer
- Android SDK with platform 37. Set its path in `local.properties` (`sdk.dir=...`).
- A phone or emulator with Android 8.0 (API 26) or newer

## Build and run

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

You can also open this folder in Android Studio and press **Run**.

## Tests

```bash
./gradlew testDebugUnitTest :core:domain:test
```

This runs the domain, encoder and ViewModel tests. It also runs Robolectric screenshot tests, which write PNG renders of every screen to `build/screenshots/`.

## Structure

| Module | Role |
|---|---|
| `:core:model` | Plain Kotlin models (formats, content types, settings) |
| `:core:domain` | Use cases and repository/codec interfaces (pure JVM) |
| `:core:data` | Room history and DataStore settings |
| `:core:barcode` | ZXing encoding, ML Kit reading, PNG rendering and export |
| `:core:designsystem` | Theme, brand, shared Compose components |
| `:core:testing` | Fakes and test rules |
| `:feature:*` | Scanner, Create, Result, History, Settings: each has a screen, a ViewModel and a route |
| `:app` | Activity, navigation and Hilt application |

Each screen follows MVVM with one-way data flow. The ViewModel exposes one `StateFlow` of UI state and takes events through `onEvent`. It sends one-off effects, such as navigation or messages, through a channel.

## License

MIT, see [LICENSE](LICENSE).

The Manrope font is licensed under the SIL Open Font License (see `MANROPE-OFL.txt`).
