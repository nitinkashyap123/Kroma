# Kroma — Native Kotlin Android Photo & Video Studio

**Kroma** is a 100% **native Android app written in Kotlin + Jetpack Compose + Material 3** (zero WebView, zero desktop wrapper!). All editing, AI background removal, retouching, collages, and video exporting happen **locally on your phone** — completely offline.

## Highlights

- **Clean Mobile-First Home Screen** — Full-width stacked rounded action cards (*Edit a Photo*, *Edit a Video*, *Make a Collage*, *Backgrounds*, *Apply Effects*, *Retouch*) with a fresh **Coral → Tangerine → Amber → Mint → Sky → Periwinkle** color palette plus saved Recent Projects.
- **Offline AI Background Remover (ML Kit)** — One-tap on-device person cutout powered by bundled **Google ML Kit Selfie Segmentation** (`segmentation-selfie:16.0.0-beta6`), plus **Auto Corner Color Remover**, **Magic Tap Color Eraser** (with tolerance slider), and **Manual Erase / Restore Brush**.
- **Background Replacer** — Transparent PNG, 12 solid colors, 6 gradients, **Bokeh Blur**, or any custom photo from Gallery.
- **Native Photo Editor (`BitmapEditor.kt`)**:
  - Crop (aspect ratio presets + rule-of-thirds overlay), Resize presets, Rotate (`±90°`), Flip (H/V)
  - 15 pixel-level adjustments: Brightness, Contrast, Saturation, Exposure, Highlights, Shadows, Warmth, Tint, Vibrance, Hue, Sharpen, Blur, Fade, Vignette, Grain
  - 16 FX Filters with live thumbnails and intensity slider
  - Retouch Studio (interactive touch Smooth & Brighten brush + one-tap Portrait presets)
  - Multi-layer Text (bold, italic, outline stroke, pill BG, drag/scale/rotate) & 12 Vector Stickers
  - Freehand Draw (Pen, Neon Glow, Marker, Eraser)
  - Layers panel, Before/After Compare toggle, Undo/Redo stack
  - Save straight to Gallery (`Pictures/Kroma`) as **PNG**, **JPEG**, or **WebP**
- **Native Collage Maker** — Pick 2–6 photos, 6 grid layouts, adjustable spacing, corner radius, aspect ratio & background color.
- **Native Local Video Editor (AndroidX Media3)** — Hardware-accelerated **ExoPlayer** preview & **Transformer** local MP4 export to `Movies/Kroma` with Trim, Speed (`0.5×`–`2×`), Rotate, and Filters.

## Tech Stack
- **Kotlin 2.0.21** & **Jetpack Compose (BOM 2024.12.01)**
- **Material 3** + AndroidX Photo Picker
- **Google ML Kit Selfie Segmentation** (offline bundled TFLite model)
- **AndroidX Media3 ExoPlayer & Transformer 1.5.1**
- **Kotlin Coroutines** for smooth off-main-thread pixel processing
