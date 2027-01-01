# Snappy Edit
**Repository:** https://github.com/jnetai-clawbot/SnappyEdit

Made by [jnetai.com](https://jnetai.com)

Snappy Edit is a dark-themed, professional Android image, GIF and video editor that combines deep photo editing (Snapseed-style filters, selective recolour, text styling) with Samsung-style stickers/emoji and adds timed video sticker overlays with a full timeline.

## Features

- **Photo editor** — edit the uploaded image itself: crop (large corner + edge handles, drag-anywhere move, aspect-ratio lock and fine-adjust sliders), rotate left/right, flip horizontal/vertical, straighten (-45°..45°), export resize (720/1080/1440/2048/4096 px), pinch-zoom/pan preview with double-tap reset, selective recolour, **Heal / blemish remover** (filled-circle finger-painted selection like Snapseed, adjustable brush, 2-finger pinch zoom/pan for fine detail with auto zoom-out before export, undo last spot/clear, texture-cloning feather heal), **unlimited Undo / Redo**, **Live preview toggle** (off by default, shows the clean final result before export), **Beautify** glamour-glow / skin-softening, **Cartoonify** (smoothing + posterised colours + dark outlines), and advanced tuning: exposure, brightness, contrast, highlights, shadows, saturation, vibrance, warmth, tint, hue, sharpness, structure (local contrast), blur/soften, film grain and vignette. 16 filter looks/presets (Vivid, Pop, B&W, Noir, Dramatic, Vintage, Sepia, Retro, Glow, HDR, Film, Mono, etc.).
- **Text, emoji, stickers & image layers** — unlimited overlays with drag-to-move (no need to open options first), one-finger corner-handle resize, two-finger pinch resize/rotate, size/opacity/rotation/position sliders, animations, full HSV/alpha/hex/preset colour picker, an **OK** button to close options and return to free editing, built-in sticker pack + custom PNG/JPG/WEBP upload, emoji picker, the reference-style Telegram circle badge (default text “Text Here!”), and **add-image overlays** so extra photos can be layered over the main image/video/slideshow.
- **Video editor** — preview player with timeline, overlays (text, emoji, stickers, image layers) with start/end times, drag/resize/rotate on video preview, timeline bars you can select, move and trim-time, trim start/end, speed change (0.25x–4x with audio), filters, selective recolour shader and overlay animations.
- **Video snapshot** — a **Snapshot** button in the video editor top bar saves the exact frame at the current playhead as a JPEG in `Download/SnappyEdit/` (video content only, no UI or margins), with the current video filters, recolour and active overlays rendered at that timestamp.
- **Video audio** — separate volume controls for the uploaded video's own audio (with fade in/out and mute), uploaded music/audio tracks (MP3/M4A/AAC/WAV/OGG/FLAC, looped/trimmed to video length, volume + fade in/out, in-app audition Play), and recorded voiceovers (record from the current playhead with the microphone, audition Play, reposition start to playhead, delete, global voiceover volume). Music, voiceovers and original video audio are mixed together in the exported MP4.
- **Photos → GIF / MP4** — animated live Preview button in the top bar and Export tab, plus GIF/MP4 creation with transitions, filters, recolour and overlays. GIF export uses a corrected LZW code-size step so exported GIFs load correctly in gallery apps.
- **Stickers & emoji** — built-in vector sticker pack, custom PNG/JPG/WEBP sticker upload (stored in-app), full emoji picker with custom symbols.
- **Text** — multiple editable text objects, styles (Circle Badge, Classic, Outline, Neon, Highlight, Block), fonts, uppercase, bold, underline, shadow, colour, opacity, size, rotation, animations.
- **Frames** — 13 frame styles (Solid, Polaroid, Polaroid black, Rounded, Double line, Thin line, Film strip, Dotted, Stripes, Neon, Vintage, Inner shadow, Dashed) with colour + accent colour pickers, width, corner radius, opacity, and **Inner** (keeps output size, photo scaled inside so frame never overlaps) or **Outer** (grows the canvas by frame width so photo stays full size) placement.
- **Watermark** — text watermark with multi-line support, 6 positions, size, colour, opacity and margin; applied to photo content before the frame. "Save to profile" at the bottom of the Frame/Watermark/Filters/Recolour panels.
- **Profiles & persistence** — export/import all profiles and current settings as a JSON file (Downloads/SnappyEdit) so profiles can be preserved/transferred; all settings/options are automatically remembered as "last used" and can be saved/applied as named profiles.
- **About** — Made by jnetai.com, full version number matching the GitHub release tag, Check for update (GitHub API with automatic fallback to the releases page), Share App.
- **Diagnostics** — permanent error handling: every failure has a stable diagnostic code, timestamp, detailed debug output and stack trace written to logcat and a rotating log file, plus an in-app Diagnostics screen.
- **Compatibility** — Android 8.0+ (API 26+), Samsung Galaxy S8 and newer, Google Pixel 6 and newer.
- Exports are saved to `Download/SnappyEdit/` (alias Downloads).
- The screen stays awake while the app is open (no screensaver/lock during editing).

## Build & release

GitHub Actions builds debug and signed release APKs on every push to `main` and publishes a GitHub Release for every `v*` tag using the shared JNet release keystore so updates install without uninstalling. Release APK is named `SnappyEdit.apk`.

## Downloads

Latest release: https://github.com/jnetai-clawbot/SnappyEdit/releases/latest
