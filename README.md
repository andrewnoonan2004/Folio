# Folio

A minimalist, distraction-free EPUB reader for Android designed to adapt seamlessly from compact phones to foldables, tablets, and desktop/laptop screens.

## Features

- **Material 3 Expressive & Wallpaper-Dynamic Accents**: Built with `MaterialExpressiveTheme` and Android 12+ dynamic color (`dynamicLightColorScheme` / `dynamicDarkColorScheme`), adapting chrome, active highlights, wavy progress bars, and selection tints to your system wallpaper.
- **8 Calibrated Page Color Modes**: Switch live between **Plain White**, **Warm Paper**, **Classic Sepia**, **Soft Sage**, **Evening Dusk**, **Deep Night**, **AMOLED Black**, and **Wallpaper Dynamic**.
- **Adaptive Layouts Across Form Factors**:
  - **Phones (`< 600dp`)**: Bottom `NavigationBar`, distraction-free single-column reader, and modal bottom sheets for Appearance, Table of Contents, Bookmarks, and Search.
  - **Tablets & Laptops (`>= 600dp` / `>= 840dp`)**: Persistent `NavigationRail`, resizable split TOC/Bookmarks/Search side pane, live-preview Appearance panel, and optional **Two-Page Spread** (`>= 900dp`).
  - **Foldables**: Automatically responds to `HALF_OPENED` vertical book posture (two-page spread) and horizontal tabletop posture.
- **Desktop & Power-User Ergonomics**: Keyboard shortcuts (`F1` shortcuts help, `Ctrl+O`, `Ctrl+F`, `Ctrl+T`, `Ctrl+B`, `Ctrl+,`, `Ctrl++/-/0`, `Ctrl+P` PDF print, `F11` fullscreen, immediate `Esc` dismiss), draggable scrollbars, hover tooltips, `Ctrl+Scroll` / pinch font zoom, triple-click + `Ctrl+C` paragraph copy, drag-and-drop `.epub` import, and multi-window adjacent reading.
- **EPUB 2 & EPUB 3 Support**: Built-in Kotlin parser supporting EPUB 3 `nav.xhtml`, EPUB 2 `toc.ncx`, embedded cover art, inline formatting, SQLite reading progress & bookmarks, and DataStore preferences.

## Building

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

### Signed Release APK

Provide your signing keystore via environment variables:

```bash
export KEYSTORE_FILE=/path/to/release.keystore
export KEYSTORE_PASSWORD=your_store_password
export KEY_ALIAS=folio
export KEY_PASSWORD=your_key_password

./gradlew assembleRelease
```

The release APK is written to `app/build/outputs/apk/release/Folio-release.apk`.
