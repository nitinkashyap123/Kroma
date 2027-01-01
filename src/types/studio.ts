export type WorkspaceMode = 'home' | 'photo' | 'video' | 'hub' | 'batch';
export type StudioTheme = 'coral' | 'cyan' | 'emerald' | 'light';

export type BlendMode =
  | 'source-over'
  | 'multiply'
  | 'screen'
  | 'overlay'
  | 'darken'
  | 'lighten'
  | 'soft-light'
  | 'color-dodge'
  | 'difference';

export interface Adjustments {
  brightness: number; // -100 to 100
  contrast: number; // -100 to 100
  saturation: number; // -100 to 100
  hue: number; // -180 to 180
  exposure: number; // -100 to 100
  highlights: number; // -100 to 100
  shadows: number; // -100 to 100
  temperature: number; // -100 to 100
  tint: number; // -100 to 100
  vibrance: number; // -100 to 100
  blur: number; // 0 to 25
  sharpen: number; // 0 to 100
  fade: number; // 0 to 100
  vignette: number; // 0 to 100
  grain: number; // 0 to 100
  filterId: string;
  filterIntensity: number; // 0 to 100
}

export const DEFAULT_ADJUSTMENTS: Adjustments = {
  brightness: 0,
  contrast: 0,
  saturation: 0,
  hue: 0,
  exposure: 0,
  highlights: 0,
  shadows: 0,
  temperature: 0,
  tint: 0,
  vibrance: 0,
  blur: 0,
  sharpen: 0,
  fade: 0,
  vignette: 0,
  grain: 0,
  filterId: 'none',
  filterIntensity: 100,
};

export type ShapeMaskType = 'none' | 'circle' | 'rounded' | 'star' | 'heart' | 'diamond' | 'fade-bottom';

export type VectorShapeType =
  | 'rect'
  | 'rounded-rect'
  | 'circle'
  | 'triangle'
  | 'star'
  | 'polygon'
  | 'heart'
  | 'arrow'
  | 'speech'
  | 'badge'
  | 'line'
  | 'custom-path';

export interface TextStyle {
  text: string;
  fontFamily: string;
  fontSize: number;
  fontWeight: 'normal' | 'bold' | '900';
  italic: boolean;
  underline: boolean;
  color: string;
  useGradient: boolean;
  gradientColor2: string;
  align: 'left' | 'center' | 'right';
  letterSpacing: number;
  lineHeight: number;
  strokeColor: string;
  strokeWidth: number;
  shadowColor: string;
  shadowBlur: number;
  shadowOffsetX: number;
  shadowOffsetY: number;
  bgEnabled: boolean;
  bgColor: string;
  bgPadding: number;
  bgRadius: number;
}

export interface VectorStyle {
  shape: VectorShapeType;
  fill: string;
  fill2?: string;
  useGradient: boolean;
  stroke: string;
  strokeWidth: number;
  dashed: boolean;
  cornerRadius: number;
  points: number;
  customPath?: string;
}

export interface DrawStroke {
  id: string;
  points: { x: number; y: number }[];
  color: string;
  size: number;
  opacity: number;
  mode: 'brush' | 'highlighter' | 'eraser';
}

export interface SelectionMaskArea {
  enabled: boolean;
  mode: 'rect' | 'ellipse' | 'lasso';
  x: number;
  y: number;
  w: number;
  h: number;
  points?: { x: number; y: number }[];
  invert: boolean;
  adjustments: {
    brightness: number;
    contrast: number;
    saturation: number;
    hue: number;
    exposure: number;
    blur: number;
    grayscale: number;
  };
}

export const DEFAULT_SELECTION_MASK: SelectionMaskArea = {
  enabled: false,
  mode: 'rect',
  x: 150,
  y: 120,
  w: 320,
  h: 240,
  invert: false,
  adjustments: {
    brightness: 25,
    contrast: 15,
    saturation: 20,
    hue: 0,
    exposure: 10,
    blur: 0,
    grayscale: 0,
  },
};

export type LayerType = 'image' | 'text' | 'vector' | 'drawing' | 'group';

export interface Layer {
  id: string;
  name: string;
  type: LayerType;
  visible: boolean;
  locked: boolean;
  opacity: number; // 0 to 1
  blendMode: BlendMode;
  x: number; // center X in canvas coords
  y: number; // center Y in canvas coords
  width: number;
  height: number;
  rotation: number; // degrees
  flipX: boolean;
  flipY: boolean;
  groupId?: string | null;
  collapsed?: boolean;
  // Masking
  shapeMask: ShapeMaskType;
  maskDataUrl?: string | null; // grayscale/alpha brush mask canvas PNG
  maskInverted?: boolean;
  // Content
  src?: string; // data URL or blob URL for image layer
  text?: TextStyle;
  vector?: VectorStyle;
  strokes?: DrawStroke[];
}

export interface WatermarkConfig {
  enabled: boolean;
  text: string;
  color: string;
  opacity: number;
  size: number;
  angle: number;
  tiled: boolean;
  position: 'bottom-right' | 'bottom-left' | 'top-right' | 'top-left' | 'center';
}

export const DEFAULT_WATERMARK: WatermarkConfig = {
  enabled: false,
  text: '© Kroma Studio',
  color: '#ffffff',
  opacity: 0.35,
  size: 28,
  angle: -20,
  tiled: false,
  position: 'bottom-right',
};

export interface StudioProject {
  id: string;
  name: string;
  updatedAt: number;
  createdAt: number;
  width: number;
  height: number;
  backgroundColor: string;
  transparentBg: boolean;
  canvasRotation: number;
  canvasFlipX: boolean;
  canvasFlipY: boolean;
  layers: Layer[];
  adjustments: Adjustments;
  selectionMask: SelectionMaskArea;
  watermark: WatermarkConfig;
  thumbnail?: string;
}

export interface CustomPreset {
  id: string;
  name: string;
  createdAt: number;
  adjustments: Adjustments;
}

export interface PersonalAsset {
  id: string;
  name: string;
  category: 'image' | 'sticker' | 'logo' | 'vector';
  src: string;
  width: number;
  height: number;
  createdAt: number;
}

export interface VirtualFileEntry {
  id: string;
  name: string;
  folder: string;
  mimeType: string;
  size: number;
  dataUrl: string;
  createdAt: number;
}

export interface AutoSaveSettings {
  enabled: boolean;
  intervalSec: number; // 0 (off) | 30 | 60 | 120
  folderName: string;
  autoDownloadOnExport: boolean;
  lastSavedAt: number | null;
}

export interface VideoClip {
  id: string;
  name: string;
  url: string;
  blob?: Blob;
  duration: number;
  trimStart: number;
  trimEnd: number;
  speed: number;
  volume: number;
  muted: boolean;
  size: number;
  width: number;
  height: number;
  thumbnail?: string;
}

export interface VideoTextOverlay {
  id: string;
  text: string;
  color: string;
  bgColor: string;
  useBg: boolean;
  fontSize: number;
  x: number; // 0..100 %
  y: number; // 0..100 %
  startSec: number;
  endSec: number;
}

export type VideoCollageLayout = 'sequence' | 'side-by-side' | 'stacked' | 'triple' | 'grid-4';

export type PhotoToolTab =
  | 'import'
  | 'crop'
  | 'adjust'
  | 'filters'
  | 'text'
  | 'vectors'
  | 'stickers'
  | 'draw'
  | 'mask'
  | 'select-mask'
  | 'presets'
  | 'assets'
  | 'watermark';

export interface SmartSuggestionItem {
  id: string;
  title: string;
  reason: string;
  severity: 'info' | 'tip' | 'enhance';
  patch: Partial<Adjustments>;
}

export interface FeatureItem {
  name: string;
  category: 'A' | 'B' | 'C' | 'D';
  description: string;
  offline: boolean;
  action?: { mode: WorkspaceMode; tool?: PhotoToolTab; subTab?: string };
}
