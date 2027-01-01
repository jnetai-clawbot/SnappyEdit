# Snappy Edit
**Repository:** https://github.com/jnetai-clawbot/SnappyEdit

Made by [jnetai.com](https://jnetai.com)

Snappy Edit is a dark-themed, professional Android image, GIF and video editor that combines deep photo editing (Snapseed-style filters, selective recolour, text styling) with Samsung-style stickers/emoji and adds timed video sticker overlays with a full timeline.

## Features

- **Photo editor** — filters/presets, brightness, contrast, saturation, hue, warmth, vignette, selective recolour with tolerance/strength, unlimited text, emoji and sticker overlays with drag, pinch resize/rotate, opacity, rotation, colour pickers (HSV + hex + presets), animations and a reference-exact Telegram-style circle badge.
- **Video editor** — preview player with timeline, overlays (text, emoji, stickers) with start/end times, drag/resize/rotate on video preview, timeline bars you can select, move and trim-time, trim start/end, speed change (0.25x–4x with audio), mute, filters, selective recolour shader and overlay animations.
- **Photos → GIF / MP4** — turn JPG/PNG photos into animated GIFs (fade, crossfade, slide, zoom, wipe transitions) or MP4 videos with overlays, filters and recolour.
- **Stickers & emoji** — built-in vector sticker pack, custom PNG/JPG/WEBP sticker upload (stored in-app), full emoji picker with custom symbols.
- **Text** — multiple editable text objects, styles (Circle Badge, Classic, Outline, Neon, Highlight, Block), fonts, uppercase, bold, underline, shadow, colour, opacity, size, rotation, animations.
- **Profiles & persistence** — all settings/options are automatically remembered as "last used" and can be saved/applied as named profiles.
- **About** — Made by jnetai.com, full version number matching the GitHub release tag, Check for update (GitHub API with automatic fallback to the releases page), Share App.
- **Diagnostics** — permanent error handling: every failure has a stable diagnostic code, timestamp, detailed debug output and stack trace written to logcat and a rotating log file, plus an in-app Diagnostics screen.
- **Compatibility** — Android 8.0+ (API 26+), Samsung Galaxy S8 and newer, Google Pixel 6 and newer.
- Exports are saved to `Download/SnappyEdit/` (alias Downloads).

## Build & release

GitHub Actions builds debug and signed release APKs on every push to `main` and publishes a GitHub Release for every `v*` tag using the shared JNet release keystore so updates install without uninstalling. Release APK is named `SnappyEdit.apk`.

## Downloads

Latest release: https://github.com/jnetai-clawbot/SnappyEdit/releases/latest
