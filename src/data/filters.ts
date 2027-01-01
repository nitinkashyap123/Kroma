import { Adjustments, VectorShapeType } from '../types/studio';

export interface FilterPreset {
  id: string;
  name: string;
  tag: string;
  css: string; // Quick CSS preview filter
  adjust: Partial<Adjustments>;
}

export const PHOTO_FILTERS: FilterPreset[] = [
  { id: 'none', name: 'Original', tag: 'Natural', css: 'none', adjust: {} },
  {
    id: 'vivid',
    name: 'Vivid',
    tag: 'Pop',
    css: 'contrast(1.14) saturate(1.38)',
    adjust: { contrast: 14, saturation: 35, vibrance: 22 },
  },
  {
    id: 'sunset',
    name: 'Warm Sunset',
    tag: 'Warm',
    css: 'sepia(0.22) saturate(1.3) hue-rotate(-10deg) brightness(1.04)',
    adjust: { temperature: 36, tint: 10, saturation: 24, highlights: 12, brightness: 4 },
  },
  {
    id: 'teal-orange',
    name: 'Cine Teal',
    tag: 'Film',
    css: 'contrast(1.18) saturate(1.22) hue-rotate(-8deg)',
    adjust: { contrast: 20, temperature: 16, shadows: -12, highlights: 10, saturation: 18, tint: -8 },
  },
  {
    id: 'noir',
    name: 'Noir B&W',
    tag: 'Mono',
    css: 'grayscale(1) contrast(1.35) brightness(0.95)',
    adjust: { saturation: -100, contrast: 38, brightness: -4, grain: 22 },
  },
  {
    id: 'silver',
    name: 'Silver Film',
    tag: 'Mono',
    css: 'grayscale(1) contrast(1.08) brightness(1.06)',
    adjust: { saturation: -100, contrast: 10, fade: 22, brightness: 5, grain: 14 },
  },
  {
    id: 'vintage',
    name: 'Vintage 90s',
    tag: 'Retro',
    css: 'sepia(0.32) contrast(0.92) brightness(1.04) saturate(0.88)',
    adjust: { temperature: 22, fade: 28, contrast: -6, saturation: -14, grain: 20, vignette: 25 },
  },
  {
    id: 'polaroid',
    name: 'Polaroid',
    tag: 'Retro',
    css: 'brightness(1.08) contrast(0.94) saturate(1.12) sepia(0.14)',
    adjust: { brightness: 8, fade: 18, temperature: 14, saturation: 10, shadows: 14 },
  },
  {
    id: 'matte',
    name: 'Matte Soft',
    tag: 'Moody',
    css: 'contrast(0.88) brightness(1.03) saturate(0.84)',
    adjust: { fade: 34, contrast: -10, saturation: -18, shadows: 18 },
  },
  {
    id: 'cyber',
    name: 'Cyberpunk',
    tag: 'Neon',
    css: 'contrast(1.25) saturate(1.55) hue-rotate(18deg)',
    adjust: { contrast: 26, saturation: 48, tint: 30, temperature: -24, highlights: 15 },
  },
  {
    id: 'glow',
    name: 'Soft Glow',
    tag: 'Dream',
    css: 'brightness(1.1) contrast(0.94) saturate(1.12)',
    adjust: { brightness: 12, highlights: 20, shadows: 16, fade: 14, saturation: 12 },
  },
  {
    id: 'emerald',
    name: 'Emerald',
    tag: 'Cool',
    css: 'contrast(1.1) hue-rotate(12deg) saturate(1.2)',
    adjust: { temperature: -22, tint: -20, contrast: 12, saturation: 16, vignette: 18 },
  },
  {
    id: 'hdr',
    name: 'Crisp HDR',
    tag: 'Pro',
    css: 'contrast(1.28) saturate(1.16)',
    adjust: { contrast: 28, shadows: 24, highlights: -18, sharpen: 45, vibrance: 20 },
  },
  {
    id: 'pastel',
    name: 'Pastel Air',
    tag: 'Light',
    css: 'brightness(1.12) contrast(0.86) saturate(0.92)',
    adjust: { brightness: 14, fade: 26, contrast: -14, highlights: 10, tint: 12 },
  },
  {
    id: 'sepia',
    name: 'Warm Sepia',
    tag: 'Classic',
    css: 'sepia(0.82) contrast(1.06)',
    adjust: { saturation: -65, temperature: 55, tint: 8, contrast: 10, vignette: 30 },
  },
  {
    id: 'midnight',
    name: 'Midnight',
    tag: 'Dark',
    css: 'brightness(0.84) contrast(1.22) saturate(0.9) hue-rotate(-14deg)',
    adjust: { exposure: -16, temperature: -34, contrast: 22, shadows: -18, vignette: 42 },
  },
];

export const VIDEO_FILTERS = [
  { id: 'none', name: 'Original', css: 'none' },
  { id: 'vivid', name: 'Vivid', css: 'contrast(1.16) saturate(1.38)' },
  { id: 'warm', name: 'Golden', css: 'sepia(0.24) saturate(1.28) brightness(1.05)' },
  { id: 'cool', name: 'Arctic', css: 'hue-rotate(15deg) saturate(1.08) brightness(1.04) contrast(1.06)' },
  { id: 'noir', name: 'Noir B&W', css: 'grayscale(1) contrast(1.32)' },
  { id: 'vintage', name: 'Vintage', css: 'sepia(0.38) contrast(0.94) brightness(1.02)' },
  { id: 'fade', name: 'Matte Fade', css: 'contrast(0.86) brightness(1.06) saturate(0.82)' },
  { id: 'cyber', name: 'Neon', css: 'contrast(1.24) saturate(1.52) hue-rotate(22deg)' },
  { id: 'sepia', name: 'Sepia', css: 'sepia(0.82) contrast(1.08)' },
];

export const ASPECT_RATIOS = [
  { id: 'free', label: 'Freeform', ratio: null },
  { id: '1:1', label: '1:1 Square', ratio: 1 },
  { id: '4:5', label: '4:5 Portrait', ratio: 4 / 5 },
  { id: '16:9', label: '16:9 Wide', ratio: 16 / 9 },
  { id: '9:16', label: '9:16 Story', ratio: 9 / 16 },
  { id: '4:3', label: '4:3 Classic', ratio: 4 / 3 },
  { id: '3:2', label: '3:2 Photo', ratio: 3 / 2 },
  { id: '21:9', label: '21:9 Cinema', ratio: 21 / 9 },
];

export const CANVAS_SIZE_PRESETS = [
  { label: 'Instagram Post', w: 1080, h: 1080 },
  { label: 'Instagram Portrait', w: 1080, h: 1350 },
  { label: 'Story / Reel', w: 1080, h: 1920 },
  { label: 'YouTube Thumbnail', w: 1280, h: 720 },
  { label: 'Full HD 1080p', w: 1920, h: 1080 },
  { label: 'Classic 4:3', w: 1200, h: 900 },
  { label: 'Poster Print', w: 1200, h: 1600 },
];

export const FONT_OPTIONS = [
  'Plus Jakarta Sans',
  'Inter',
  'Arial',
  'Georgia',
  'Impact',
  'Trebuchet MS',
  'Verdana',
  'Courier New',
  'Times New Roman',
  'Comic Sans MS',
  'Palatino Linotype',
];

export const VECTOR_SHAPES: { id: VectorShapeType; label: string }[] = [
  { id: 'rect', label: 'Rectangle' },
  { id: 'rounded-rect', label: 'Rounded' },
  { id: 'circle', label: 'Circle' },
  { id: 'triangle', label: 'Triangle' },
  { id: 'star', label: 'Star' },
  { id: 'polygon', label: 'Hexagon' },
  { id: 'heart', label: 'Heart' },
  { id: 'arrow', label: 'Arrow' },
  { id: 'speech', label: 'Bubble' },
  { id: 'badge', label: 'Burst' },
  { id: 'line', label: 'Line' },
  { id: 'custom-path', label: 'SVG Path' },
];

function svgDataUrl(svg: string): string {
  return `data:image/svg+xml;charset=utf-8,${encodeURIComponent(svg)}`;
}

export interface OfflineSticker {
  id: string;
  name: string;
  group: string;
  src: string;
}

export const OFFLINE_STICKERS: OfflineSticker[] = [
  {
    id: 'stk-spark',
    name: 'Sparkle',
    group: 'Badges',
    src: svgDataUrl(`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 160 160"><defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#FF5D3A"/><stop offset="1" stop-color="#FFD166"/></linearGradient></defs><path d="M80 6 L96 64 L154 80 L96 96 L80 154 L64 96 L6 80 L64 64 Z" fill="url(#g)"/><circle cx="128" cy="34" r="10" fill="#19D3B0"/></svg>`),
  },
  {
    id: 'stk-flame',
    name: 'Studio Fire',
    group: 'Badges',
    src: svgDataUrl(`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 160 160"><path d="M84 12 C110 42 132 68 132 102 C132 132 108 150 80 150 C52 150 28 132 28 102 C28 80 42 62 56 50 C52 68 62 76 68 74 C60 48 72 28 84 12 Z" fill="#FF5D3A"/><path d="M82 64 C96 84 106 96 106 114 C106 130 94 140 80 140 C66 140 54 130 54 114 C54 100 66 88 82 64 Z" fill="#FFD166"/></svg>`),
  },
  {
    id: 'stk-new',
    name: 'NEW Pill',
    group: 'Labels',
    src: svgDataUrl(`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 220 90"><rect x="6" y="8" width="208" height="74" rx="37" fill="#FF5D3A" stroke="#fff" stroke-width="6"/><text x="110" y="57" font-family="Arial,sans-serif" font-weight="900" font-size="38" fill="#fff" text-anchor="middle" letter-spacing="4">NEW</text></svg>`),
  },
  {
    id: 'stk-offline',
    name: 'LOCAL Stamp',
    group: 'Labels',
    src: svgDataUrl(`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 260 90"><rect x="6" y="8" width="248" height="74" rx="18" fill="#0D0F14" stroke="#19D3B0" stroke-width="6"/><circle cx="42" cy="45" r="10" fill="#19D3B0"/><text x="144" y="56" font-family="Arial,sans-serif" font-weight="800" font-size="30" fill="#19D3B0" text-anchor="middle" letter-spacing="2">100% LOCAL</text></svg>`),
  },
  {
    id: 'stk-camera',
    name: 'Retro Cam',
    group: 'Icons',
    src: svgDataUrl(`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 180 140"><rect x="14" y="34" width="152" height="92" rx="18" fill="#1B1F2B" stroke="#fff" stroke-width="6"/><path d="M58 34 L70 16 H110 L122 34 Z" fill="#FF9B26" stroke="#fff" stroke-width="5"/><circle cx="90" cy="80" r="28" fill="#0D0F14" stroke="#19D3B0" stroke-width="6"/><circle cx="90" cy="80" r="12" fill="#FF5D3A"/><circle cx="140" cy="54" r="6" fill="#FFD166"/></svg>`),
  },
  {
    id: 'stk-crown',
    name: 'Crown',
    group: 'Badges',
    src: svgDataUrl(`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 180 120"><path d="M16 96 L28 32 L64 62 L90 20 L116 62 L152 32 L164 96 Z" fill="#FFD166" stroke="#fff" stroke-width="6" stroke-linejoin="round"/><rect x="20" y="96" width="140" height="16" rx="6" fill="#FF9B26"/></svg>`),
  },
  {
    id: 'stk-rec',
    name: 'REC Frame',
    group: 'Frames',
    src: svgDataUrl(`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 320 180"><path d="M10 40 V10 H40 M280 10 H310 V40 M310 140 V170 H280 M40 170 H10 V140" stroke="#fff" stroke-width="6" fill="none" stroke-linecap="round"/><circle cx="52" cy="36" r="8" fill="#FF3B30"/><text x="70" y="42" font-family="Arial,monospace" font-weight="800" font-size="20" fill="#fff">REC</text></svg>`),
  },
  {
    id: 'stk-tape',
    name: 'Tape Strip',
    group: 'Frames',
    src: svgDataUrl(`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 220 60"><rect x="6" y="10" width="208" height="40" rx="4" transform="rotate(-3 110 30)" fill="#FFF5D6" opacity="0.88" stroke="#E6D2A2" stroke-width="2"/></svg>`),
  },
  {
    id: 'stk-rainbow',
    name: 'Sunset Arc',
    group: 'Abstract',
    src: svgDataUrl(`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 200 120"><path d="M18 108 A82 82 0 0 1 182 108" fill="none" stroke="#FF5D3A" stroke-width="16"/><path d="M40 108 A60 60 0 0 1 160 108" fill="none" stroke="#FF9B26" stroke-width="16"/><path d="M62 108 A38 38 0 0 1 138 108" fill="none" stroke="#19D3B0" stroke-width="16"/></svg>`),
  },
  {
    id: 'stk-burst',
    name: 'POP! Burst',
    group: 'Labels',
    src: svgDataUrl(`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 200 160"><polygon points="100,8 122,42 162,22 152,64 192,76 158,100 176,138 132,126 112,154 88,124 44,142 54,102 12,86 46,60 28,24 70,40" fill="#FFD166" stroke="#FF5D3A" stroke-width="5"/><text x="100" y="92" font-family="Impact,Arial,sans-serif" font-size="38" fill="#10131A" text-anchor="middle">POP!</text></svg>`),
  },
  {
    id: 'stk-heart',
    name: 'Neon Heart',
    group: 'Icons',
    src: svgDataUrl(`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 160 150"><path d="M80 132 C30 96 14 68 14 46 C14 24 32 10 52 10 C66 10 75 18 80 28 C85 18 94 10 108 10 C128 10 146 24 146 46 C146 68 130 96 80 132 Z" fill="#FF3D71" stroke="#fff" stroke-width="6"/></svg>`),
  },
  {
    id: 'stk-grid',
    name: 'Wave Lines',
    group: 'Abstract',
    src: svgDataUrl(`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 240 100"><path d="M10 30 Q40 5 70 30 T130 30 T190 30 T230 30" fill="none" stroke="#19D3B0" stroke-width="7" stroke-linecap="round"/><path d="M10 55 Q40 30 70 55 T130 55 T190 55 T230 55" fill="none" stroke="#FF9B26" stroke-width="7" stroke-linecap="round"/><path d="M10 80 Q40 55 70 80 T130 80 T190 80 T230 80" fill="none" stroke="#FF5D3A" stroke-width="7" stroke-linecap="round"/></svg>`),
  },
];
