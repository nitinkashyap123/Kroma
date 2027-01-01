# Kroma — Offline Creative Studio

**Kroma** is an offline-first, desktop-style creative studio built with React, TypeScript, Tailwind CSS, Canvas 2D, Web Audio, MediaRecorder, IndexedDB, and File System Access API. Inspired by modern layer-based photo & video editors, Kroma uses its own distinct Obsidian Studio UI (Coral/Amber + Mint-Teal accents, plus Cyan, Emerald, and Light theme switching).

## Key Highlights

### A. Photo Editing Features (30/30 Offline)
1. **Import Photos** — File picker, drag-and-drop onto canvas, clipboard paste (`Ctrl+V`).
2. **Crop Image** — Freeform handles & preset aspect ratios (`1:1`, `4:5`, `16:9`, `9:16`, `4:3`, `3:2`, `21:9`).
3. **Resize Image** — Width/height controls, aspect-ratio lock, social media canvas presets.
4. **Rotate Image** — Quick `-90°` / `+90°` and continuous angle slider (`-180°` to `+180°`).
5. **Flip Image** — Horizontal and vertical flip for both the canvas and individual layers.
6. **Brightness**, **Contrast**, **Saturation**, **Hue**, **Exposure**, **Highlights**, **Shadows** — Real pixel-level Canvas engine.
7. **Colour Adjustments** — Temperature, Tint, Vibrance, Sharpen, Blur, Fade/Matte, Grain & Vignette.
8. **Photo Filters** — 16 built-in offline presets with intensity slider & live thumbnails.
9. **Text Editor, Formatting & Styling** — Multi-layer text, font family, size, B/I/U, alignment, letter spacing, line height, gradient text, outline stroke, shadow, and background pill.
10. **Image Overlays, Layer Management & Opacity** — Add, delete, duplicate, reorder, rename, hide/show, lock/unlock, opacity, and 9 blend modes.
11. **Layer Masking** — Shape masks (circle, rounded, star, heart, diamond, fade) plus an interactive **Hide/Reveal Brush Mask** with softness & invert.
12. **Selection Masks** — Draw rectangular, elliptical, or freehand lasso areas to apply localized brightness, contrast, saturation, hue, blur, and grayscale adjustments.
13. **Multiple Object Editing, Transformation & Grouping** — Shift+click multi-select, align controls, drag-to-move, corner resize, rotation handle, arrow-key nudge, and collapsible **Groups**.
14. **Vector Manipulation** — 12 built-in shapes + custom SVG path editor with gradient fills, dashed strokes, corner radius, and star/polygon points.
15. **Custom Presets & Personal Asset Library** — Save/apply/export/import `.preset.json` presets and store reusable stickers/logos locally in IndexedDB.
16. **Local Project Editing & Export** — Save full multi-layer projects offline in IndexedDB or `.kroma.json`, and export PNG/JPEG/WebP at `1×`/`2×`/`3×` with estimated file size.

### B. Video Editing Features (10/10 Local Processing)
- Import local MP4/WebM/MOV clips (or click **Demo Clip** to generate a real animated clip offline)
- **Merge Videos** in sequence or reorder clips
- **Trim Videos** with non-destructive Start/End handles
- **Video Speed Control** (`0.5×` – `3×`)
- **Video Cropping** (`16:9`, `9:16`, `1:1`, `4:5`, `4:3`) + zoom/pan framing
- **Video Collage** (2 Side-by-Side, 2 Stacked, 3 Split, 2×2 Grid)
- **Video Filters** (9 presets + brightness/contrast/saturation)
- **Text Overlays** (timed captions with custom color & background pill)
- **Video Compression** (1080p/720p/480p/360p, FPS, bitrate & live size estimate)
- **Local Video Processing** — 100% browser-local `MediaRecorder` export, zero uploads

### C. Additional Offline Desktop Features (6/6)
- **Voice Transcription** — Mic waveform visualizer, SpeechRecognition dictation where supported, editable timestamped transcript, SRT/TXT export, and send straight to Photo Studio as a text layer.
- **Prompt Enhancement** — Fully local rule-based prompt builder with style, lighting, mood, frame ratio, quality score, negative prompt, copy, and saved history.
- **Smart Suggestions** — Real local pixel analysis (luminance, contrast σ, saturation, color cast) offering one-click editing fixes.
- **Local File Management** — Mount real device folders via File System Access API (with IndexedDB offline vault fallback).
- **Automatic Local Saving** — Configurable save interval + selectable local folder handle.
- **Screen Recording** — Built-in `getDisplayMedia` screen/window/tab recorder with optional mic audio and one-click **Send to Video Lab**.

### D. Cloud / Internet-Dependent Feature Matrix
Includes an honest **Offline vs Cloud** reference tab listing all 15 internet-dependent features (AI Image/Video Generator, Background/Object Remover, AI Replace/Expand/Enhance/Avatar/Try-On, cloud filters, marketplace downloads, cloud sync & sharing), plus an **Offline Simulation Mode** toggle.

### Extra Studio Features
- **Freehand Draw / Marker / Eraser** sketch layers
- **Live RGB & Luminance Histogram**
- **Interactive Before / After Split Compare Slider**
- **Dominant Color Palette Extractor & Eyedropper**
- **Watermark Stamp Studio** (corner or tiled diagonal)
- **Batch Photo Processor & Zero-Dependency Local ZIP Exporter**
- **Gradient Studio Backdrop Generator**
- **Command Palette (`Ctrl+K`)**, **Undo/Redo (`Ctrl+Z` / `Ctrl+Shift+Z`)**, and **Installable Offline PWA (`manifest.webmanifest` + `sw.js`)**

## Run Locally

```bash
npm install
npm run dev
```

Build for production:

```bash
npm run build
```
