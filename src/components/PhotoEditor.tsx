import React, { useCallback, useEffect, useRef, useState } from 'react';
import {
  AlignCenter,
  AlignLeft,
  AlignRight,
  ArrowDown,
  ArrowUp,
  Bookmark,
  Brush,
  Columns2,
  Copy,
  Crop,
  Eraser,
  Eye,
  EyeOff,
  FlipHorizontal2,
  FlipVertical2,
  FolderPlus,
  ImagePlus,
  Layers,
  Lock,
  Paintbrush,
  Pipette,
  Plus,
  RotateCcw,
  RotateCw,
  Scissors,
  Shapes,
  Sliders,
  Sparkles,
  Stamp,
  Sticker,
  Trash2,
  Type,
  Ungroup,
  Unlock,
  Upload,
  Wand2,
  ZoomIn,
  ZoomOut,
} from 'lucide-react';
import {
  ASPECT_RATIOS,
  CANVAS_SIZE_PRESETS,
  FONT_OPTIONS,
  OFFLINE_STICKERS,
  PHOTO_FILTERS,
  VECTOR_SHAPES,
} from '../data/filters';
import {
  Adjustments,
  BlendMode,
  CustomPreset,
  DEFAULT_ADJUSTMENTS,
  DEFAULT_SELECTION_MASK,
  DrawStroke,
  Layer,
  PersonalAsset,
  PhotoToolTab,
  SelectionMaskArea,
  ShapeMaskType,
  StudioProject,
  VectorShapeType,
} from '../types/studio';
import { measureTextLayerBox } from '../utils/canvasRenderer';
import { extractColorPalette, HistogramData } from '../utils/imageEngine';
import { triggerDownload } from '../utils/fileSystem';
import { uid } from '../utils/id';
import { Histogram } from './Histogram';
import { CropRect, PhotoCanvas } from './PhotoCanvas';

interface PhotoEditorProps {
  project: StudioProject;
  activeTool: PhotoToolTab;
  setActiveTool: (t: PhotoToolTab) => void;
  onUpdateProject: (updater: (p: StudioProject) => StudioProject, commit?: boolean) => void;
  presets: CustomPreset[];
  onSavePreset: (name: string, adj: Adjustments) => void;
  onDeletePreset: (id: string) => void;
  onImportPresetFile: (file: File) => void;
  assets: PersonalAsset[];
  onSaveAsset: (a: PersonalAsset) => void;
  onDeleteAsset: (id: string) => void;
  onShowToast: (msg: string) => void;
  onSendToSmartHub: () => void;
  canvasRefOut: React.MutableRefObject<HTMLCanvasElement | null>;
}

const TOOL_RAIL: {
  id: PhotoToolTab;
  label: string;
  icon: React.ComponentType<{ className?: string }>;
}[] = [
  { id: 'import', label: 'Import', icon: ImagePlus },
  { id: 'crop', label: 'Crop', icon: Crop },
  { id: 'adjust', label: 'Adjust', icon: Sliders },
  { id: 'filters', label: 'Filters', icon: Sparkles },
  { id: 'text', label: 'Text', icon: Type },
  { id: 'vectors', label: 'Vectors', icon: Shapes },
  { id: 'stickers', label: 'Stickers', icon: Sticker },
  { id: 'draw', label: 'Draw', icon: Paintbrush },
  { id: 'mask', label: 'Mask', icon: Scissors },
  { id: 'select-mask', label: 'Select FX', icon: Wand2 },
  { id: 'presets', label: 'Presets', icon: Bookmark },
  { id: 'assets', label: 'Assets', icon: FolderPlus },
  { id: 'watermark', label: 'Watermark', icon: Stamp },
];

const BLEND_MODES: { value: BlendMode; label: string }[] = [
  { value: 'source-over', label: 'Normal' },
  { value: 'multiply', label: 'Multiply' },
  { value: 'screen', label: 'Screen' },
  { value: 'overlay', label: 'Overlay' },
  { value: 'darken', label: 'Darken' },
  { value: 'lighten', label: 'Lighten' },
  { value: 'soft-light', label: 'Soft Light' },
  { value: 'color-dodge', label: 'Color Dodge' },
  { value: 'difference', label: 'Difference' },
];

const SliderRow: React.FC<{
  label: string;
  value: number;
  min: number;
  max: number;
  step?: number;
  suffix?: string;
  onChange: (v: number) => void;
  onCommit?: () => void;
  onReset?: () => void;
}> = ({ label, value, min, max, step = 1, suffix = '', onChange, onCommit, onReset }) => (
  <div className="space-y-1">
    <div className="flex items-center justify-between text-[11px]">
      <button
        onClick={onReset}
        className="font-semibold text-studio-muted hover:text-studio-text transition"
        title="Click to reset"
      >
        {label}
      </button>
      <span className="font-mono text-studio-text">
        {Math.round(value * 10) / 10}
        {suffix}
      </span>
    </div>
    <input
      type="range"
      min={min}
      max={max}
      step={step}
      value={value}
      onChange={(e) => onChange(Number(e.target.value))}
      onMouseUp={onCommit}
      onTouchEnd={onCommit}
      className="studio-slider"
    />
  </div>
);

function fileToDataUrl(file: File): Promise<{ src: string; width: number; height: number }> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => {
      const src = String(reader.result);
      const img = new Image();
      img.onload = () => resolve({ src, width: img.naturalWidth, height: img.naturalHeight });
      img.onerror = () => reject(new Error('Failed to decode image'));
      img.src = src;
    };
    reader.onerror = () => reject(reader.error);
    reader.readAsDataURL(file);
  });
}

export const PhotoEditor: React.FC<PhotoEditorProps> = ({
  project,
  activeTool,
  setActiveTool,
  onUpdateProject,
  presets,
  onSavePreset,
  onDeletePreset,
  onImportPresetFile,
  assets,
  onSaveAsset,
  onDeleteAsset,
  onShowToast,
  onSendToSmartHub,
  canvasRefOut,
}) => {
  const [selectedLayerIds, setSelectedLayerIds] = useState<string[]>([]);
  const [zoom, setZoom] = useState(0.7);
  const [compareMode, setCompareMode] = useState(false);
  const [histogram, setHistogram] = useState<HistogramData | null>(null);
  const [palette, setPalette] = useState<string[]>([]);
  const [eyedropperActive, setEyedropperActive] = useState(false);
  const [presetName, setPresetName] = useState('');
  const [resizeW, setResizeW] = useState(project.width);
  const [resizeH, setResizeH] = useState(project.height);
  const [lockRatio, setLockRatio] = useState(true);
  const [cropRect, setCropRect] = useState<CropRect>({
    x: 0,
    y: 0,
    w: project.width,
    h: project.height,
  });
  const [drawConfig, setDrawConfig] = useState<{
    color: string;
    size: number;
    opacity: number;
    mode: 'brush' | 'highlighter' | 'eraser';
  }>({ color: '#FF5D3A', size: 12, opacity: 1, mode: 'brush' });
  const [maskBrushConfig, setMaskBrushConfig] = useState({ size: 54, erase: true, softness: 45 });
  const [customSvgPath, setCustomSvgPath] = useState('M50 5 L90 40 L74 95 L26 95 L10 40 Z');

  const fileInputRef = useRef<HTMLInputElement>(null);
  const assetInputRef = useRef<HTMLInputElement>(null);
  const presetFileRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    setResizeW(project.width);
    setResizeH(project.height);
    setCropRect({
      x: Math.round(project.width * 0.08),
      y: Math.round(project.height * 0.08),
      w: Math.round(project.width * 0.84),
      h: Math.round(project.height * 0.84),
    });
  }, [project.width, project.height, project.id]);

  // Arrow-key nudge & Delete shortcut
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      const tag = (e.target as HTMLElement)?.tagName;
      if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT') return;
      if (selectedLayerIds.length === 0) return;

      const step = e.shiftKey ? 10 : 1;
      if (e.key === 'Delete' || e.key === 'Backspace') {
        e.preventDefault();
        onUpdateProject(
          (p) => ({
            ...p,
            layers: p.layers.filter((l) => !selectedLayerIds.includes(l.id)),
          }),
          true
        );
        setSelectedLayerIds([]);
      } else if (['ArrowUp', 'ArrowDown', 'ArrowLeft', 'ArrowRight'].includes(e.key)) {
        e.preventDefault();
        const dx = e.key === 'ArrowLeft' ? -step : e.key === 'ArrowRight' ? step : 0;
        const dy = e.key === 'ArrowUp' ? -step : e.key === 'ArrowDown' ? step : 0;
        onUpdateProject(
          (p) => ({
            ...p,
            layers: p.layers.map((l) =>
              selectedLayerIds.includes(l.id) && !l.locked ? { ...l, x: l.x + dx, y: l.y + dy } : l
            ),
          }),
          true
        );
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [selectedLayerIds, onUpdateProject]);

  // Clipboard image paste support
  useEffect(() => {
    const onPaste = (e: ClipboardEvent) => {
      const items = e.clipboardData?.items;
      if (!items) return;
      for (const item of items) {
        if (item.type.startsWith('image/')) {
          const file = item.getAsFile();
          if (file) addImageFiles([file], project.layers.length === 0);
        }
      }
    };
    window.addEventListener('paste', onPaste);
    return () => window.removeEventListener('paste', onPaste);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [project.layers.length, project.width, project.height]);

  const activeLayer =
    selectedLayerIds.length === 1
      ? project.layers.find((l) => l.id === selectedLayerIds[0]) || null
      : null;

  const updateLayer = useCallback(
    (id: string, patch: Partial<Layer>, commit = true) => {
      onUpdateProject(
        (p) => ({
          ...p,
          layers: p.layers.map((l) => (l.id === id ? { ...l, ...patch } : l)),
        }),
        commit
      );
    },
    [onUpdateProject]
  );

  const updateAdj = (patch: Partial<Adjustments>, commit = false) => {
    onUpdateProject((p) => ({ ...p, adjustments: { ...p.adjustments, ...patch } }), commit);
  };

  const addImageFiles = async (files: FileList | File[], fitCanvasIfFirst = false) => {
    const arr = Array.from(files).filter((f) => f.type.startsWith('image/'));
    if (arr.length === 0) return;

    for (const file of arr) {
      try {
        const { src, width, height } = await fileToDataUrl(file);
        const id = uid('lyr');
        onUpdateProject((p) => {
          const isEmpty = fitCanvasIfFirst && p.layers.length === 0;
          const nextW = isEmpty ? Math.min(2000, width) : p.width;
          const nextH = isEmpty
            ? Math.round((Math.min(2000, width) * height) / Math.max(1, width))
            : p.height;
          const scale = Math.min((nextW * 0.85) / width, (nextH * 0.85) / height, 1);
          const lw = isEmpty ? nextW : Math.max(60, Math.round(width * scale));
          const lh = isEmpty ? nextH : Math.max(60, Math.round(height * scale));
          return {
            ...p,
            width: nextW,
            height: nextH,
            layers: [
              ...p.layers,
              {
                id,
                name: file.name.replace(/\.[^.]+$/, ''),
                type: 'image',
                visible: true,
                locked: false,
                opacity: 1,
                blendMode: 'source-over',
                x: nextW / 2,
                y: nextH / 2,
                width: lw,
                height: lh,
                rotation: 0,
                flipX: false,
                flipY: false,
                shapeMask: 'none',
                src,
              },
            ],
          };
        }, true);
        setSelectedLayerIds([id]);
        onShowToast(`Added "${file.name}" as layer`);
      } catch {
        onShowToast(`Could not load "${file.name}"`);
      }
    }
  };

  const addTextLayer = (preset: 'heading' | 'subtitle' | 'badge' = 'heading') => {
    const id = uid('txt');
    const layer: Layer = {
      id,
      name: preset === 'heading' ? 'Heading Text' : preset === 'badge' ? 'Caption Pill' : 'Subtitle',
      type: 'text',
      visible: true,
      locked: false,
      opacity: 1,
      blendMode: 'source-over',
      x: project.width / 2,
      y: project.height / 2,
      width: 340,
      height: 100,
      rotation: 0,
      flipX: false,
      flipY: false,
      shapeMask: 'none',
      text: {
        text:
          preset === 'heading' ? 'Kroma Studio' : preset === 'badge' ? '100% OFFLINE' : 'Create locally',
        fontFamily: 'Plus Jakarta Sans',
        fontSize: preset === 'heading' ? 76 : preset === 'badge' ? 32 : 42,
        fontWeight: preset === 'subtitle' ? 'bold' : '900',
        italic: false,
        underline: false,
        color: '#ffffff',
        useGradient: preset === 'heading',
        gradientColor2: '#19D3B0',
        align: 'center',
        letterSpacing: preset === 'badge' ? 3 : 0,
        lineHeight: 1.15,
        strokeColor: '#000000',
        strokeWidth: 0,
        shadowColor: 'rgba(0,0,0,0.6)',
        shadowBlur: preset === 'heading' ? 14 : 6,
        shadowOffsetX: 0,
        shadowOffsetY: 4,
        bgEnabled: preset === 'badge',
        bgColor: '#FF5D3A',
        bgPadding: 16,
        bgRadius: 99,
      },
    };
    const box = measureTextLayerBox(layer);
    layer.width = box.w;
    layer.height = box.h;
    onUpdateProject((p) => ({ ...p, layers: [...p.layers, layer] }), true);
    setSelectedLayerIds([id]);
  };

  const addVectorLayer = (shape: VectorShapeType) => {
    const id = uid('vec');
    const isLine = shape === 'line';
    const layer: Layer = {
      id,
      name: `${shape.replace('-', ' ')} vector`,
      type: 'vector',
      visible: true,
      locked: false,
      opacity: 1,
      blendMode: 'source-over',
      x: project.width / 2,
      y: project.height / 2,
      width: isLine ? 320 : 220,
      height: isLine ? 40 : 220,
      rotation: 0,
      flipX: false,
      flipY: false,
      shapeMask: 'none',
      vector: {
        shape,
        fill: isLine ? 'transparent' : '#FF5D3A',
        fill2: '#FF9B26',
        useGradient: !isLine,
        stroke: '#ffffff',
        strokeWidth: isLine ? 8 : 0,
        dashed: false,
        cornerRadius: 28,
        points: shape === 'polygon' ? 6 : shape === 'badge' ? 12 : 5,
        customPath: shape === 'custom-path' ? customSvgPath : undefined,
      },
    };
    onUpdateProject((p) => ({ ...p, layers: [...p.layers, layer] }), true);
    setSelectedLayerIds([id]);
  };

  const addStickerOrAsset = (name: string, src: string) => {
    const img = new Image();
    img.onload = () => {
      const id = uid('stk');
      const maxD = Math.min(project.width, project.height) * 0.32;
      const ratio = img.naturalWidth / Math.max(1, img.naturalHeight);
      const w = ratio >= 1 ? maxD : maxD * ratio;
      const h = ratio >= 1 ? maxD / ratio : maxD;
      onUpdateProject(
        (p) => ({
          ...p,
          layers: [
            ...p.layers,
            {
              id,
              name,
              type: 'image',
              visible: true,
              locked: false,
              opacity: 1,
              blendMode: 'source-over',
              x: p.width / 2,
              y: p.height / 2,
              width: Math.round(w),
              height: Math.round(h),
              rotation: 0,
              flipX: false,
              flipY: false,
              shapeMask: 'none',
              src,
            },
          ],
        }),
        true
      );
      setSelectedLayerIds([id]);
    };
    img.src = src;
  };

  const handleAddStroke = (stroke: DrawStroke) => {
    onUpdateProject((p) => {
      let drawLayer = p.layers.find((l) => l.id === selectedLayerIds[0] && l.type === 'drawing');
      if (!drawLayer) {
        drawLayer = [...p.layers].reverse().find((l) => l.type === 'drawing');
      }
      if (drawLayer) {
        const lid = drawLayer.id;
        return {
          ...p,
          layers: p.layers.map((l) =>
            l.id === lid ? { ...l, strokes: [...(l.strokes || []), stroke] } : l
          ),
        };
      }
      const newLayer: Layer = {
        id: uid('drw'),
        name: 'Sketch Layer',
        type: 'drawing',
        visible: true,
        locked: false,
        opacity: 1,
        blendMode: 'source-over',
        x: p.width / 2,
        y: p.height / 2,
        width: p.width,
        height: p.height,
        rotation: 0,
        flipX: false,
        flipY: false,
        shapeMask: 'none',
        strokes: [stroke],
      };
      setSelectedLayerIds([newLayer.id]);
      return { ...p, layers: [...p.layers, newLayer] };
    }, true);
  };

  const applyCrop = () => {
    const { x, y, w, h } = cropRect;
    if (w < 10 || h < 10) return;
    onUpdateProject(
      (p) => ({
        ...p,
        width: w,
        height: h,
        layers: p.layers.map((l) => ({
          ...l,
          x: l.x - x,
          y: l.y - y,
        })),
      }),
      true
    );
    onShowToast(`Cropped canvas to ${w}×${h}`);
  };

  const applyResize = () => {
    const nw = Math.max(50, Math.min(4096, Math.round(resizeW)));
    const nh = Math.max(50, Math.min(4096, Math.round(resizeH)));
    const sx = nw / Math.max(1, project.width);
    const sy = nh / Math.max(1, project.height);
    onUpdateProject(
      (p) => ({
        ...p,
        width: nw,
        height: nh,
        layers: p.layers.map((l) => ({
          ...l,
          x: Math.round(l.x * sx),
          y: Math.round(l.y * sy),
          width: Math.round(l.width * sx),
          height: Math.round(l.height * sy),
          text: l.text
            ? { ...l.text, fontSize: Math.max(8, Math.round(l.text.fontSize * ((sx + sy) / 2))) }
            : undefined,
        })),
      }),
      true
    );
    onShowToast(`Resized canvas to ${nw}×${nh}`);
  };

  const groupSelected = () => {
    const elig = project.layers.filter((l) => selectedLayerIds.includes(l.id) && l.type !== 'group');
    if (elig.length < 2) {
      onShowToast('Select 2+ layers (Shift+click) to group');
      return;
    }
    const gid = uid('grp');
    const groupLayer: Layer = {
      id: gid,
      name: `Group (${elig.length})`,
      type: 'group',
      visible: true,
      locked: false,
      opacity: 1,
      blendMode: 'source-over',
      x: project.width / 2,
      y: project.height / 2,
      width: 0,
      height: 0,
      rotation: 0,
      flipX: false,
      flipY: false,
      shapeMask: 'none',
      collapsed: false,
    };
    onUpdateProject(
      (p) => ({
        ...p,
        layers: [
          ...p.layers.map((l) => (selectedLayerIds.includes(l.id) ? { ...l, groupId: gid } : l)),
          groupLayer,
        ],
      }),
      true
    );
    setSelectedLayerIds([gid]);
    onShowToast(`Grouped ${elig.length} elements`);
  };

  const ungroupSelected = (groupId: string) => {
    onUpdateProject(
      (p) => ({
        ...p,
        layers: p.layers
          .filter((l) => l.id !== groupId)
          .map((l) => (l.groupId === groupId ? { ...l, groupId: null } : l)),
      }),
      true
    );
    setSelectedLayerIds([]);
  };

  const alignSelected = (align: 'left' | 'center' | 'right' | 'top' | 'middle' | 'bottom') => {
    if (selectedLayerIds.length === 0) return;
    onUpdateProject(
      (p) => ({
        ...p,
        layers: p.layers.map((l) => {
          if (!selectedLayerIds.includes(l.id) || l.locked || l.type === 'group') return l;
          if (align === 'left') return { ...l, x: l.width / 2 };
          if (align === 'center') return { ...l, x: p.width / 2 };
          if (align === 'right') return { ...l, x: p.width - l.width / 2 };
          if (align === 'top') return { ...l, y: l.height / 2 };
          if (align === 'middle') return { ...l, y: p.height / 2 };
          return { ...l, y: p.height - l.height / 2 };
        }),
      }),
      true
    );
  };

  const moveLayerOrder = (id: string, dir: 'up' | 'down') => {
    onUpdateProject((p) => {
      const idx = p.layers.findIndex((l) => l.id === id);
      if (idx === -1) return p;
      const target = dir === 'up' ? idx + 1 : idx - 1;
      if (target < 0 || target >= p.layers.length) return p;
      const copy = [...p.layers];
      [copy[idx], copy[target]] = [copy[target], copy[idx]];
      return { ...p, layers: copy };
    }, true);
  };

  const duplicateLayer = (l: Layer) => {
    const id = uid('lyr');
    const clone: Layer = { ...l, id, name: `${l.name} copy`, x: l.x + 28, y: l.y + 28 };
    onUpdateProject((p) => ({ ...p, layers: [...p.layers, clone] }), true);
    setSelectedLayerIds([id]);
  };

  const extractPaletteNow = () => {
    if (!canvasRefOut.current) return;
    const colors = extractColorPalette(canvasRefOut.current, 6);
    setPalette(colors);
    onShowToast(`Extracted ${colors.length} dominant colors locally`);
  };

  const updateSelectionMask = (patch: Partial<SelectionMaskArea>, commit = false) => {
    onUpdateProject(
      (p) => ({
        ...p,
        selectionMask: {
          ...p.selectionMask,
          ...patch,
          adjustments: patch.adjustments
            ? { ...p.selectionMask.adjustments, ...patch.adjustments }
            : p.selectionMask.adjustments,
        },
      }),
      commit
    );
  };

  const baseImgForFilterPreview = project.layers.find((l) => l.type === 'image' && l.src)?.src;

  return (
    <div className="flex-1 flex min-h-0 overflow-hidden bg-studio-bg">
      <input
        ref={fileInputRef}
        type="file"
        accept="image/*"
        multiple
        className="hidden"
        onChange={(e) => {
          if (e.target.files) addImageFiles(e.target.files, false);
          e.target.value = '';
        }}
      />
      <input
        ref={assetInputRef}
        type="file"
        accept="image/*"
        className="hidden"
        onChange={async (e) => {
          const f = e.target.files?.[0];
          if (f) {
            const { src, width, height } = await fileToDataUrl(f);
            onSaveAsset({
              id: uid('ast'),
              name: f.name.replace(/\.[^.]+$/, ''),
              category: 'image',
              src,
              width,
              height,
              createdAt: Date.now(),
            });
            onShowToast(`Saved "${f.name}" to Personal Asset Library`);
          }
          e.target.value = '';
        }}
      />
      <input
        ref={presetFileRef}
        type="file"
        accept=".json"
        className="hidden"
        onChange={(e) => {
          const f = e.target.files?.[0];
          if (f) onImportPresetFile(f);
          e.target.value = '';
        }}
      />

      {/* Left Vertical Tool Rail (Picsart-inspired, refined Obsidian Studio) */}
      <aside className="w-[68px] shrink-0 bg-studio-panel border-r border-studio-border flex flex-col items-center py-2 gap-1 overflow-y-auto">
        {TOOL_RAIL.map(({ id, label, icon: Icon }) => {
          const active = activeTool === id;
          return (
            <button
              key={id}
              onClick={() => setActiveTool(id)}
              className={`w-[54px] py-2 rounded-xl flex flex-col items-center gap-1 transition relative ${
                active
                  ? 'bg-studio-accent/15 text-studio-accent'
                  : 'text-studio-muted hover:text-studio-text hover:bg-studio-hover/60'
              }`}
              title={label}
            >
              {active && (
                <span className="absolute left-0 top-2.5 bottom-2.5 w-[3px] rounded-r-full bg-studio-accent" />
              )}
              <Icon className="w-4 h-4" />
              <span className="text-[10px] font-semibold leading-none">{label}</span>
            </button>
          );
        })}
      </aside>

      {/* Expandable Tool Properties Drawer */}
      <section className="w-[272px] shrink-0 bg-studio-panel border-r border-studio-border flex flex-col min-h-0">
        <div className="px-4 py-3 border-b border-studio-border flex items-center justify-between">
          <h2 className="text-xs font-extrabold uppercase tracking-wider">
            {TOOL_RAIL.find((t) => t.id === activeTool)?.label}
          </h2>
          {activeTool === 'adjust' && (
            <button
              onClick={() => onUpdateProject((p) => ({ ...p, adjustments: { ...DEFAULT_ADJUSTMENTS } }), true)}
              className="text-[10px] font-semibold text-studio-accent hover:underline"
            >
              Reset All
            </button>
          )}
        </div>

        <div className="flex-1 overflow-y-auto p-3.5 space-y-4">
          {/* IMPORT */}
          {activeTool === 'import' && (
            <div className="space-y-3">
              <button
                onClick={() => fileInputRef.current?.click()}
                className="w-full p-5 rounded-2xl border-2 border-dashed border-studio-border hover:border-studio-accent bg-studio-bg/60 flex flex-col items-center gap-2 transition"
              >
                <Upload className="w-6 h-6 text-studio-accent" />
                <div className="text-xs font-bold">Import Photo / Overlay</div>
                <div className="text-[10px] text-studio-muted">PNG, JPEG, WebP, SVG • Drag or Ctrl+V</div>
              </button>

              <div className="space-y-1.5">
                <div className="text-[11px] font-bold text-studio-muted uppercase">Canvas Background</div>
                <div className="flex items-center gap-2">
                  <input
                    type="color"
                    value={project.backgroundColor}
                    onChange={(e) =>
                      onUpdateProject((p) => ({ ...p, backgroundColor: e.target.value, transparentBg: false }), false)
                    }
                    className="w-8 h-8 rounded-lg border border-studio-border bg-transparent cursor-pointer"
                  />
                  <label className="text-xs flex items-center gap-1.5 cursor-pointer">
                    <input
                      type="checkbox"
                      checked={project.transparentBg}
                      onChange={(e) =>
                        onUpdateProject((p) => ({ ...p, transparentBg: e.target.checked }), true)
                      }
                      className="accent-[var(--accent)]"
                    />
                    Transparent Canvas
                  </label>
                </div>
              </div>

              <div className="space-y-1.5 pt-2 border-t border-studio-border">
                <div className="text-[11px] font-bold text-studio-muted uppercase">Smart Local Fix</div>
                <button
                  onClick={onSendToSmartHub}
                  className="w-full py-2 px-3 rounded-xl bg-studio-offline/15 text-studio-offline border border-studio-offline/30 text-xs font-semibold flex items-center justify-center gap-1.5 hover:bg-studio-offline/20 transition"
                >
                  <Sparkles className="w-3.5 h-3.5" />
                  Analyze Image &amp; Suggest Fixes
                </button>
              </div>
            </div>
          )}

          {/* CROP, RESIZE, ROTATE, FLIP */}
          {activeTool === 'crop' && (
            <div className="space-y-4">
              <div>
                <div className="text-[11px] font-bold text-studio-muted uppercase mb-2">
                  Crop Aspect Ratio
                </div>
                <div className="grid grid-cols-2 gap-1.5">
                  {ASPECT_RATIOS.map((ar) => (
                    <button
                      key={ar.id}
                      onClick={() => {
                        if (!ar.ratio) {
                          setCropRect({ x: 0, y: 0, w: project.width, h: project.height });
                          return;
                        }
                        let w = project.width * 0.9;
                        let h = w / ar.ratio;
                        if (h > project.height * 0.9) {
                          h = project.height * 0.9;
                          w = h * ar.ratio;
                        }
                        setCropRect({
                          x: Math.round((project.width - w) / 2),
                          y: Math.round((project.height - h) / 2),
                          w: Math.round(w),
                          h: Math.round(h),
                        });
                      }}
                      className="px-2.5 py-1.5 rounded-lg bg-studio-bg hover:bg-studio-card border border-studio-border text-[11px] font-semibold text-left"
                    >
                      {ar.label}
                    </button>
                  ))}
                </div>
                <button
                  onClick={applyCrop}
                  className="studio-btn-primary w-full py-2 rounded-xl text-xs mt-2.5"
                >
                  Apply Crop ({cropRect.w}×{cropRect.h})
                </button>
              </div>

              <div className="pt-3 border-t border-studio-border space-y-2.5">
                <div className="flex items-center justify-between">
                  <span className="text-[11px] font-bold text-studio-muted uppercase">Resize Canvas</span>
                  <label className="text-[10px] flex items-center gap-1 cursor-pointer">
                    <input
                      type="checkbox"
                      checked={lockRatio}
                      onChange={(e) => setLockRatio(e.target.checked)}
                      className="accent-[var(--accent)]"
                    />
                    Lock ratio
                  </label>
                </div>
                <div className="grid grid-cols-2 gap-2">
                  <div>
                    <label className="text-[10px] text-studio-muted">Width (px)</label>
                    <input
                      type="number"
                      value={resizeW}
                      onChange={(e) => {
                        const nw = Number(e.target.value);
                        setResizeW(nw);
                        if (lockRatio && project.width > 0) {
                          setResizeH(Math.round((nw * project.height) / project.width));
                        }
                      }}
                      className="w-full bg-studio-bg border border-studio-border rounded-lg px-2 py-1.5 text-xs font-mono outline-none"
                    />
                  </div>
                  <div>
                    <label className="text-[10px] text-studio-muted">Height (px)</label>
                    <input
                      type="number"
                      value={resizeH}
                      onChange={(e) => {
                        const nh = Number(e.target.value);
                        setResizeH(nh);
                        if (lockRatio && project.height > 0) {
                          setResizeW(Math.round((nh * project.width) / project.height));
                        }
                      }}
                      className="w-full bg-studio-bg border border-studio-border rounded-lg px-2 py-1.5 text-xs font-mono outline-none"
                    />
                  </div>
                </div>
                <div className="flex flex-wrap gap-1">
                  {CANVAS_SIZE_PRESETS.slice(0, 4).map((sz) => (
                    <button
                      key={sz.label}
                      onClick={() => {
                        setResizeW(sz.w);
                        setResizeH(sz.h);
                      }}
                      className="text-[10px] px-2 py-1 rounded-md bg-studio-bg border border-studio-border hover:bg-studio-card"
                    >
                      {sz.w}×{sz.h}
                    </button>
                  ))}
                </div>
                <button
                  onClick={applyResize}
                  className="w-full py-1.5 rounded-xl bg-studio-card hover:bg-studio-hover border border-studio-border text-xs font-semibold"
                >
                  Apply Resize
                </button>
              </div>

              <div className="pt-3 border-t border-studio-border space-y-2.5">
                <div className="text-[11px] font-bold text-studio-muted uppercase">Rotate &amp; Flip</div>
                <div className="grid grid-cols-4 gap-1.5">
                  <button
                    onClick={() =>
                      onUpdateProject((p) => ({ ...p, canvasRotation: (p.canvasRotation - 90 + 360) % 360 }), true)
                    }
                    className="p-2 rounded-lg bg-studio-bg hover:bg-studio-card border border-studio-border flex flex-col items-center gap-0.5 text-[10px]"
                  >
                    <RotateCcw className="w-3.5 h-3.5" /> -90°
                  </button>
                  <button
                    onClick={() =>
                      onUpdateProject((p) => ({ ...p, canvasRotation: (p.canvasRotation + 90) % 360 }), true)
                    }
                    className="p-2 rounded-lg bg-studio-bg hover:bg-studio-card border border-studio-border flex flex-col items-center gap-0.5 text-[10px]"
                  >
                    <RotateCw className="w-3.5 h-3.5" /> +90°
                  </button>
                  <button
                    onClick={() => onUpdateProject((p) => ({ ...p, canvasFlipX: !p.canvasFlipX }), true)}
                    className="p-2 rounded-lg bg-studio-bg hover:bg-studio-card border border-studio-border flex flex-col items-center gap-0.5 text-[10px]"
                  >
                    <FlipHorizontal2 className="w-3.5 h-3.5" /> Flip X
                  </button>
                  <button
                    onClick={() => onUpdateProject((p) => ({ ...p, canvasFlipY: !p.canvasFlipY }), true)}
                    className="p-2 rounded-lg bg-studio-bg hover:bg-studio-card border border-studio-border flex flex-col items-center gap-0.5 text-[10px]"
                  >
                    <FlipVertical2 className="w-3.5 h-3.5" /> Flip Y
                  </button>
                </div>
                <SliderRow
                  label="Angle"
                  value={project.canvasRotation}
                  min={-180}
                  max={180}
                  suffix="°"
                  onChange={(v) => onUpdateProject((p) => ({ ...p, canvasRotation: v }), false)}
                  onReset={() => onUpdateProject((p) => ({ ...p, canvasRotation: 0 }), true)}
                />
              </div>
            </div>
          )}

          {/* ADJUSTMENTS */}
          {activeTool === 'adjust' && (
            <div className="space-y-3">
              <div className="text-[10px] font-bold text-studio-muted uppercase">Light</div>
              <SliderRow
                label="Brightness"
                value={project.adjustments.brightness}
                min={-100}
                max={100}
                onChange={(v) => updateAdj({ brightness: v })}
                onReset={() => updateAdj({ brightness: 0 }, true)}
              />
              <SliderRow
                label="Exposure"
                value={project.adjustments.exposure}
                min={-100}
                max={100}
                onChange={(v) => updateAdj({ exposure: v })}
                onReset={() => updateAdj({ exposure: 0 }, true)}
              />
              <SliderRow
                label="Contrast"
                value={project.adjustments.contrast}
                min={-100}
                max={100}
                onChange={(v) => updateAdj({ contrast: v })}
                onReset={() => updateAdj({ contrast: 0 }, true)}
              />
              <SliderRow
                label="Highlights"
                value={project.adjustments.highlights}
                min={-100}
                max={100}
                onChange={(v) => updateAdj({ highlights: v })}
                onReset={() => updateAdj({ highlights: 0 }, true)}
              />
              <SliderRow
                label="Shadows"
                value={project.adjustments.shadows}
                min={-100}
                max={100}
                onChange={(v) => updateAdj({ shadows: v })}
                onReset={() => updateAdj({ shadows: 0 }, true)}
              />

              <div className="text-[10px] font-bold text-studio-muted uppercase pt-2 border-t border-studio-border">
                Colour
              </div>
              <SliderRow
                label="Saturation"
                value={project.adjustments.saturation}
                min={-100}
                max={100}
                onChange={(v) => updateAdj({ saturation: v })}
                onReset={() => updateAdj({ saturation: 0 }, true)}
              />
              <SliderRow
                label="Vibrance"
                value={project.adjustments.vibrance}
                min={-100}
                max={100}
                onChange={(v) => updateAdj({ vibrance: v })}
                onReset={() => updateAdj({ vibrance: 0 }, true)}
              />
              <SliderRow
                label="Hue"
                value={project.adjustments.hue}
                min={-180}
                max={180}
                suffix="°"
                onChange={(v) => updateAdj({ hue: v })}
                onReset={() => updateAdj({ hue: 0 }, true)}
              />
              <SliderRow
                label="Temperature"
                value={project.adjustments.temperature}
                min={-100}
                max={100}
                onChange={(v) => updateAdj({ temperature: v })}
                onReset={() => updateAdj({ temperature: 0 }, true)}
              />
              <SliderRow
                label="Tint"
                value={project.adjustments.tint}
                min={-100}
                max={100}
                onChange={(v) => updateAdj({ tint: v })}
                onReset={() => updateAdj({ tint: 0 }, true)}
              />

              <div className="text-[10px] font-bold text-studio-muted uppercase pt-2 border-t border-studio-border">
                Detail &amp; Style
              </div>
              <SliderRow
                label="Sharpen"
                value={project.adjustments.sharpen}
                min={0}
                max={100}
                onChange={(v) => updateAdj({ sharpen: v })}
                onReset={() => updateAdj({ sharpen: 0 }, true)}
              />
              <SliderRow
                label="Blur"
                value={project.adjustments.blur}
                min={0}
                max={20}
                step={0.5}
                suffix="px"
                onChange={(v) => updateAdj({ blur: v })}
                onReset={() => updateAdj({ blur: 0 }, true)}
              />
              <SliderRow
                label="Fade / Matte"
                value={project.adjustments.fade}
                min={0}
                max={100}
                onChange={(v) => updateAdj({ fade: v })}
                onReset={() => updateAdj({ fade: 0 }, true)}
              />
              <SliderRow
                label="Vignette"
                value={project.adjustments.vignette}
                min={0}
                max={100}
                onChange={(v) => updateAdj({ vignette: v })}
                onReset={() => updateAdj({ vignette: 0 }, true)}
              />
              <SliderRow
                label="Film Grain"
                value={project.adjustments.grain}
                min={0}
                max={100}
                onChange={(v) => updateAdj({ grain: v })}
                onReset={() => updateAdj({ grain: 0 }, true)}
              />
            </div>
          )}

          {/* FILTERS */}
          {activeTool === 'filters' && (
            <div className="space-y-3">
              <SliderRow
                label="Filter Intensity"
                value={project.adjustments.filterIntensity}
                min={0}
                max={100}
                suffix="%"
                onChange={(v) => updateAdj({ filterIntensity: v })}
              />
              <div className="grid grid-cols-2 gap-2">
                {PHOTO_FILTERS.map((f) => {
                  const active = project.adjustments.filterId === f.id;
                  return (
                    <button
                      key={f.id}
                      onClick={() => updateAdj({ filterId: f.id }, true)}
                      className={`rounded-xl overflow-hidden border text-left transition ${
                        active
                          ? 'border-studio-accent ring-1 ring-studio-accent/50'
                          : 'border-studio-border hover:border-studio-muted/60'
                      }`}
                    >
                      <div className="h-16 bg-studio-bg overflow-hidden relative">
                        {baseImgForFilterPreview ? (
                          <img
                            src={baseImgForFilterPreview}
                            alt={f.name}
                            className="w-full h-full object-cover"
                            style={{ filter: f.css }}
                          />
                        ) : (
                          <div
                            className="w-full h-full bg-gradient-to-br from-[#FF5D3A] via-[#FF9B26] to-[#19D3B0]"
                            style={{ filter: f.css }}
                          />
                        )}
                        <span className="absolute bottom-1 right-1 text-[9px] font-mono px-1 rounded bg-black/65 text-white">
                          {f.tag}
                        </span>
                      </div>
                      <div className="px-2 py-1.5 text-[11px] font-semibold bg-studio-card truncate">
                        {f.name}
                      </div>
                    </button>
                  );
                })}
              </div>
            </div>
          )}

          {/* TEXT EDITOR, FORMATTING, STYLING */}
          {activeTool === 'text' && (
            <div className="space-y-3">
              <div className="grid grid-cols-3 gap-1.5">
                <button
                  onClick={() => addTextLayer('heading')}
                  className="studio-btn-primary py-2 rounded-xl text-[11px]"
                >
                  + Heading
                </button>
                <button
                  onClick={() => addTextLayer('subtitle')}
                  className="py-2 rounded-xl bg-studio-card hover:bg-studio-hover border border-studio-border text-[11px] font-semibold"
                >
                  + Subtitle
                </button>
                <button
                  onClick={() => addTextLayer('badge')}
                  className="py-2 rounded-xl bg-studio-card hover:bg-studio-hover border border-studio-border text-[11px] font-semibold"
                >
                  + Pill
                </button>
              </div>

              {activeLayer?.type === 'text' && activeLayer.text ? (
                <div className="space-y-3 pt-2 border-t border-studio-border">
                  <textarea
                    rows={2}
                    value={activeLayer.text.text}
                    onChange={(e) => {
                      const nextText = { ...activeLayer.text!, text: e.target.value };
                      const box = measureTextLayerBox({ ...activeLayer, text: nextText });
                      updateLayer(activeLayer.id, { text: nextText, width: box.w, height: box.h }, false);
                    }}
                    className="w-full bg-studio-bg border border-studio-border rounded-xl p-2 text-xs outline-none focus:border-studio-accent"
                  />
                  <select
                    value={activeLayer.text.fontFamily}
                    onChange={(e) =>
                      updateLayer(activeLayer.id, {
                        text: { ...activeLayer.text!, fontFamily: e.target.value },
                      })
                    }
                    className="w-full bg-studio-bg border border-studio-border rounded-xl px-2.5 py-2 text-xs outline-none"
                  >
                    {FONT_OPTIONS.map((font) => (
                      <option key={font} value={font}>
                        {font}
                      </option>
                    ))}
                  </select>

                  <SliderRow
                    label="Font Size"
                    value={activeLayer.text.fontSize}
                    min={12}
                    max={200}
                    suffix="px"
                    onChange={(v) => {
                      const nextText = { ...activeLayer.text!, fontSize: v };
                      const box = measureTextLayerBox({ ...activeLayer, text: nextText });
                      updateLayer(activeLayer.id, { text: nextText, width: box.w, height: box.h }, false);
                    }}
                  />

                  <div className="grid grid-cols-6 gap-1">
                    <button
                      onClick={() =>
                        updateLayer(activeLayer.id, {
                          text: {
                            ...activeLayer.text!,
                            fontWeight: activeLayer.text!.fontWeight === 'normal' ? 'bold' : 'normal',
                          },
                        })
                      }
                      className={`py-1.5 rounded-lg text-xs font-bold border ${
                        activeLayer.text.fontWeight !== 'normal'
                          ? 'bg-studio-accent/20 border-studio-accent'
                          : 'bg-studio-bg border-studio-border'
                      }`}
                    >
                      B
                    </button>
                    <button
                      onClick={() =>
                        updateLayer(activeLayer.id, {
                          text: { ...activeLayer.text!, italic: !activeLayer.text!.italic },
                        })
                      }
                      className={`py-1.5 rounded-lg text-xs italic border ${
                        activeLayer.text.italic
                          ? 'bg-studio-accent/20 border-studio-accent'
                          : 'bg-studio-bg border-studio-border'
                      }`}
                    >
                      I
                    </button>
                    <button
                      onClick={() =>
                        updateLayer(activeLayer.id, {
                          text: { ...activeLayer.text!, underline: !activeLayer.text!.underline },
                        })
                      }
                      className={`py-1.5 rounded-lg text-xs underline border ${
                        activeLayer.text.underline
                          ? 'bg-studio-accent/20 border-studio-accent'
                          : 'bg-studio-bg border-studio-border'
                      }`}
                    >
                      U
                    </button>
                    {(['left', 'center', 'right'] as const).map((al) => (
                      <button
                        key={al}
                        onClick={() =>
                          updateLayer(activeLayer.id, { text: { ...activeLayer.text!, align: al } })
                        }
                        className={`py-1.5 rounded-lg flex items-center justify-center border ${
                          activeLayer.text!.align === al
                            ? 'bg-studio-accent/20 border-studio-accent'
                            : 'bg-studio-bg border-studio-border'
                        }`}
                      >
                        {al === 'left' ? (
                          <AlignLeft className="w-3.5 h-3.5" />
                        ) : al === 'center' ? (
                          <AlignCenter className="w-3.5 h-3.5" />
                        ) : (
                          <AlignRight className="w-3.5 h-3.5" />
                        )}
                      </button>
                    ))}
                  </div>

                  <SliderRow
                    label="Letter Spacing"
                    value={activeLayer.text.letterSpacing}
                    min={-4}
                    max={24}
                    suffix="px"
                    onChange={(v) =>
                      updateLayer(activeLayer.id, { text: { ...activeLayer.text!, letterSpacing: v } }, false)
                    }
                  />
                  <SliderRow
                    label="Line Height"
                    value={activeLayer.text.lineHeight}
                    min={0.8}
                    max={2.2}
                    step={0.05}
                    onChange={(v) =>
                      updateLayer(activeLayer.id, { text: { ...activeLayer.text!, lineHeight: v } }, false)
                    }
                  />

                  <div className="flex items-center justify-between pt-2 border-t border-studio-border">
                    <span className="text-[11px] font-semibold">Color / Gradient</span>
                    <div className="flex items-center gap-1.5">
                      <input
                        type="color"
                        value={activeLayer.text.color}
                        onChange={(e) =>
                          updateLayer(activeLayer.id, {
                            text: { ...activeLayer.text!, color: e.target.value },
                          })
                        }
                        className="w-7 h-7 rounded cursor-pointer border border-studio-border bg-transparent"
                      />
                      <label className="text-[10px] flex items-center gap-1">
                        <input
                          type="checkbox"
                          checked={activeLayer.text.useGradient}
                          onChange={(e) =>
                            updateLayer(activeLayer.id, {
                              text: { ...activeLayer.text!, useGradient: e.target.checked },
                            })
                          }
                          className="accent-[var(--accent)]"
                        />
                        Grad
                      </label>
                      {activeLayer.text.useGradient && (
                        <input
                          type="color"
                          value={activeLayer.text.gradientColor2}
                          onChange={(e) =>
                            updateLayer(activeLayer.id, {
                              text: { ...activeLayer.text!, gradientColor2: e.target.value },
                            })
                          }
                          className="w-7 h-7 rounded cursor-pointer border border-studio-border bg-transparent"
                        />
                      )}
                    </div>
                  </div>

                  <div className="space-y-2 pt-2 border-t border-studio-border">
                    <div className="flex items-center justify-between text-[11px]">
                      <span className="font-semibold">Outline Stroke</span>
                      <input
                        type="color"
                        value={activeLayer.text.strokeColor}
                        onChange={(e) =>
                          updateLayer(activeLayer.id, {
                            text: { ...activeLayer.text!, strokeColor: e.target.value },
                          })
                        }
                        className="w-6 h-6 rounded border border-studio-border bg-transparent cursor-pointer"
                      />
                    </div>
                    <SliderRow
                      label="Stroke Width"
                      value={activeLayer.text.strokeWidth}
                      min={0}
                      max={14}
                      suffix="px"
                      onChange={(v) =>
                        updateLayer(activeLayer.id, { text: { ...activeLayer.text!, strokeWidth: v } }, false)
                      }
                    />
                    <SliderRow
                      label="Shadow Blur"
                      value={activeLayer.text.shadowBlur}
                      min={0}
                      max={40}
                      suffix="px"
                      onChange={(v) =>
                        updateLayer(activeLayer.id, { text: { ...activeLayer.text!, shadowBlur: v } }, false)
                      }
                    />
                    <div className="flex items-center justify-between">
                      <label className="text-[11px] flex items-center gap-1.5 cursor-pointer">
                        <input
                          type="checkbox"
                          checked={activeLayer.text.bgEnabled}
                          onChange={(e) =>
                            updateLayer(activeLayer.id, {
                              text: { ...activeLayer.text!, bgEnabled: e.target.checked },
                            })
                          }
                          className="accent-[var(--accent)]"
                        />
                        Background Pill
                      </label>
                      {activeLayer.text.bgEnabled && (
                        <input
                          type="color"
                          value={activeLayer.text.bgColor}
                          onChange={(e) =>
                            updateLayer(activeLayer.id, {
                              text: { ...activeLayer.text!, bgColor: e.target.value },
                            })
                          }
                          className="w-6 h-6 rounded border border-studio-border bg-transparent cursor-pointer"
                        />
                      )}
                    </div>
                  </div>
                </div>
              ) : (
                <p className="text-xs text-studio-muted pt-2">
                  Add a text layer above or select an existing text layer on the canvas to format &amp; style it.
                </p>
              )}
            </div>
          )}

          {/* VECTORS */}
          {activeTool === 'vectors' && (
            <div className="space-y-3">
              <div className="grid grid-cols-3 gap-1.5">
                {VECTOR_SHAPES.map((s) => (
                  <button
                    key={s.id}
                    onClick={() => addVectorLayer(s.id)}
                    className="py-2 px-1.5 rounded-xl bg-studio-bg hover:bg-studio-card border border-studio-border text-[10px] font-semibold transition"
                  >
                    {s.label}
                  </button>
                ))}
              </div>

              <div className="space-y-1.5 pt-2 border-t border-studio-border">
                <label className="text-[10px] font-bold text-studio-muted uppercase">
                  Custom SVG Path (0–100 box)
                </label>
                <input
                  value={customSvgPath}
                  onChange={(e) => setCustomSvgPath(e.target.value)}
                  className="w-full bg-studio-bg border border-studio-border rounded-lg px-2 py-1.5 text-[10px] font-mono outline-none"
                />
                <button
                  onClick={() => addVectorLayer('custom-path')}
                  className="w-full py-1.5 rounded-lg bg-studio-card hover:bg-studio-hover border border-studio-border text-[11px] font-semibold"
                >
                  Insert SVG Path Vector
                </button>
              </div>

              {activeLayer?.type === 'vector' && activeLayer.vector && (
                <div className="space-y-2.5 pt-3 border-t border-studio-border">
                  <div className="text-[11px] font-bold text-studio-muted uppercase">Vector Style</div>
                  <div className="flex items-center justify-between text-xs">
                    <span>Fill</span>
                    <div className="flex items-center gap-1.5">
                      <input
                        type="color"
                        value={activeLayer.vector.fill === 'transparent' ? '#000000' : activeLayer.vector.fill}
                        onChange={(e) =>
                          updateLayer(activeLayer.id, {
                            vector: { ...activeLayer.vector!, fill: e.target.value },
                          })
                        }
                        className="w-7 h-7 rounded cursor-pointer border border-studio-border bg-transparent"
                      />
                      <label className="text-[10px] flex items-center gap-1">
                        <input
                          type="checkbox"
                          checked={activeLayer.vector.useGradient}
                          onChange={(e) =>
                            updateLayer(activeLayer.id, {
                              vector: { ...activeLayer.vector!, useGradient: e.target.checked },
                            })
                          }
                        />
                        Grad
                      </label>
                      {activeLayer.vector.useGradient && (
                        <input
                          type="color"
                          value={activeLayer.vector.fill2 || '#19D3B0'}
                          onChange={(e) =>
                            updateLayer(activeLayer.id, {
                              vector: { ...activeLayer.vector!, fill2: e.target.value },
                            })
                          }
                          className="w-7 h-7 rounded cursor-pointer border border-studio-border bg-transparent"
                        />
                      )}
                    </div>
                  </div>
                  <div className="flex items-center justify-between text-xs">
                    <span>Stroke</span>
                    <input
                      type="color"
                      value={activeLayer.vector.stroke}
                      onChange={(e) =>
                        updateLayer(activeLayer.id, {
                          vector: { ...activeLayer.vector!, stroke: e.target.value },
                        })
                      }
                      className="w-7 h-7 rounded cursor-pointer border border-studio-border bg-transparent"
                    />
                  </div>
                  <SliderRow
                    label="Stroke Width"
                    value={activeLayer.vector.strokeWidth}
                    min={0}
                    max={24}
                    suffix="px"
                    onChange={(v) =>
                      updateLayer(activeLayer.id, {
                        vector: { ...activeLayer.vector!, strokeWidth: v },
                      }, false)
                    }
                  />
                  <label className="text-[11px] flex items-center gap-1.5 cursor-pointer">
                    <input
                      type="checkbox"
                      checked={activeLayer.vector.dashed}
                      onChange={(e) =>
                        updateLayer(activeLayer.id, {
                          vector: { ...activeLayer.vector!, dashed: e.target.checked },
                        })
                      }
                    />
                    Dashed Outline
                  </label>
                  {(activeLayer.vector.shape === 'star' ||
                    activeLayer.vector.shape === 'polygon' ||
                    activeLayer.vector.shape === 'badge') && (
                    <SliderRow
                      label="Points / Sides"
                      value={activeLayer.vector.points}
                      min={3}
                      max={16}
                      onChange={(v) =>
                        updateLayer(activeLayer.id, { vector: { ...activeLayer.vector!, points: v } }, false)
                      }
                    />
                  )}
                </div>
              )}
            </div>
          )}

          {/* STICKERS */}
          {activeTool === 'stickers' && (
            <div className="space-y-3">
              <div className="text-[11px] text-studio-muted">
                Bundled offline vector stickers — click any to stamp on canvas.
              </div>
              <div className="grid grid-cols-3 gap-2">
                {OFFLINE_STICKERS.map((s) => (
                  <button
                    key={s.id}
                    onClick={() => addStickerOrAsset(s.name, s.src)}
                    className="p-2 rounded-xl bg-studio-bg hover:bg-studio-card border border-studio-border hover:border-studio-accent/50 flex flex-col items-center gap-1 transition"
                  >
                    <img src={s.src} alt={s.name} className="w-12 h-12 object-contain" />
                    <span className="text-[9px] text-studio-muted truncate w-full text-center">
                      {s.name}
                    </span>
                  </button>
                ))}
              </div>
            </div>
          )}

          {/* FREEHAND DRAW (EXTRA FEATURE!) */}
          {activeTool === 'draw' && (
            <div className="space-y-3">
              <div className="grid grid-cols-3 gap-1.5">
                {([
                  { id: 'brush', label: 'Brush', icon: Brush },
                  { id: 'highlighter', label: 'Marker', icon: Paintbrush },
                  { id: 'eraser', label: 'Eraser', icon: Eraser },
                ] as const).map((m) => (
                  <button
                    key={m.id}
                    onClick={() => setDrawConfig({ ...drawConfig, mode: m.id })}
                    className={`py-2 rounded-xl border text-[11px] font-semibold flex flex-col items-center gap-1 ${
                      drawConfig.mode === m.id
                        ? 'bg-studio-accent/20 border-studio-accent text-studio-text'
                        : 'bg-studio-bg border-studio-border text-studio-muted'
                    }`}
                  >
                    <m.icon className="w-3.5 h-3.5" />
                    {m.label}
                  </button>
                ))}
              </div>

              <div className="flex items-center justify-between text-xs">
                <span>Brush Color</span>
                <input
                  type="color"
                  value={drawConfig.color}
                  onChange={(e) => setDrawConfig({ ...drawConfig, color: e.target.value })}
                  className="w-8 h-8 rounded cursor-pointer border border-studio-border bg-transparent"
                />
              </div>
              <div className="flex flex-wrap gap-1.5">
                {['#FF5D3A', '#FF9B26', '#FFD166', '#19D3B0', '#3B82F6', '#EC4899', '#FFFFFF', '#0D0F14'].map(
                  (hex) => (
                    <button
                      key={hex}
                      onClick={() => setDrawConfig({ ...drawConfig, color: hex })}
                      className="w-6 h-6 rounded-full border border-white/25"
                      style={{ backgroundColor: hex }}
                    />
                  )
                )}
              </div>
              <SliderRow
                label="Brush Size"
                value={drawConfig.size}
                min={2}
                max={90}
                suffix="px"
                onChange={(v) => setDrawConfig({ ...drawConfig, size: v })}
              />
              <SliderRow
                label="Opacity"
                value={Math.round(drawConfig.opacity * 100)}
                min={10}
                max={100}
                suffix="%"
                onChange={(v) => setDrawConfig({ ...drawConfig, opacity: v / 100 })}
              />
              <p className="text-[11px] text-studio-muted">
                Paint directly on the canvas! Strokes save onto a dedicated Sketch Layer.
              </p>
            </div>
          )}

          {/* LAYER MASKING */}
          {activeTool === 'mask' && (
            <div className="space-y-3">
              {!activeLayer || activeLayer.type === 'group' ? (
                <div className="p-3 rounded-xl bg-studio-bg border border-studio-border text-xs text-studio-muted">
                  Select a photo, text, or vector layer in the Layers panel to apply a Shape or Brush Mask.
                </div>
              ) : (
                <>
                  <div className="text-[11px] font-bold text-studio-muted uppercase">
                    Shape Mask ({activeLayer.name})
                  </div>
                  <div className="grid grid-cols-3 gap-1.5">
                    {(['none', 'circle', 'rounded', 'star', 'heart', 'diamond', 'fade-bottom'] as ShapeMaskType[]).map(
                      (m) => (
                        <button
                          key={m}
                          onClick={() => updateLayer(activeLayer.id, { shapeMask: m })}
                          className={`py-1.5 px-1 rounded-lg border text-[10px] font-semibold capitalize ${
                            activeLayer.shapeMask === m
                              ? 'bg-studio-accent/20 border-studio-accent text-studio-text'
                              : 'bg-studio-bg border-studio-border text-studio-muted'
                          }`}
                        >
                          {m.replace('-', ' ')}
                        </button>
                      )
                    )}
                  </div>

                  <div className="pt-3 border-t border-studio-border space-y-2.5">
                    <div className="text-[11px] font-bold text-studio-muted uppercase">
                      Interactive Brush Mask
                    </div>
                    <div className="grid grid-cols-2 gap-1.5">
                      <button
                        onClick={() => setMaskBrushConfig({ ...maskBrushConfig, erase: true })}
                        className={`py-2 rounded-xl border text-xs font-semibold ${
                          maskBrushConfig.erase
                            ? 'bg-studio-accent/20 border-studio-accent'
                            : 'bg-studio-bg border-studio-border text-studio-muted'
                        }`}
                      >
                        Hide (Erase)
                      </button>
                      <button
                        onClick={() => setMaskBrushConfig({ ...maskBrushConfig, erase: false })}
                        className={`py-2 rounded-xl border text-xs font-semibold ${
                          !maskBrushConfig.erase
                            ? 'bg-studio-offline/20 border-studio-offline'
                            : 'bg-studio-bg border-studio-border text-studio-muted'
                        }`}
                      >
                        Reveal
                      </button>
                    </div>
                    <SliderRow
                      label="Brush Size"
                      value={maskBrushConfig.size}
                      min={10}
                      max={180}
                      suffix="px"
                      onChange={(v) => setMaskBrushConfig({ ...maskBrushConfig, size: v })}
                    />
                    <SliderRow
                      label="Softness"
                      value={maskBrushConfig.softness}
                      min={0}
                      max={100}
                      suffix="%"
                      onChange={(v) => setMaskBrushConfig({ ...maskBrushConfig, softness: v })}
                    />
                    <div className="grid grid-cols-2 gap-1.5">
                      <button
                        onClick={() =>
                          updateLayer(activeLayer.id, { maskInverted: !activeLayer.maskInverted })
                        }
                        className="py-1.5 rounded-lg bg-studio-card hover:bg-studio-hover border border-studio-border text-[11px] font-semibold"
                      >
                        Invert Mask
                      </button>
                      <button
                        onClick={() =>
                          updateLayer(activeLayer.id, {
                            maskDataUrl: null,
                            shapeMask: 'none',
                            maskInverted: false,
                          })
                        }
                        className="py-1.5 rounded-lg bg-studio-card hover:bg-red-500/15 border border-studio-border text-[11px] font-semibold text-red-400"
                      >
                        Clear Mask
                      </button>
                    </div>
                    <p className="text-[10px] text-studio-muted">
                      Paint directly over the selected layer on canvas to hide or reveal parts non-destructively.
                    </p>
                  </div>
                </>
              )}
            </div>
          )}

          {/* SELECTION MASKS */}
          {activeTool === 'select-mask' && (
            <div className="space-y-3">
              <div className="flex items-center justify-between">
                <label className="text-xs font-semibold flex items-center gap-2 cursor-pointer">
                  <input
                    type="checkbox"
                    checked={project.selectionMask.enabled}
                    onChange={(e) => updateSelectionMask({ enabled: e.target.checked }, true)}
                    className="accent-[var(--accent)]"
                  />
                  Enable Selection Mask
                </label>
                <button
                  onClick={() =>
                    onUpdateProject((p) => ({ ...p, selectionMask: { ...DEFAULT_SELECTION_MASK } }), true)
                  }
                  className="text-[10px] text-studio-accent hover:underline"
                >
                  Reset
                </button>
              </div>
              <div className="grid grid-cols-3 gap-1.5">
                {(['rect', 'ellipse', 'lasso'] as const).map((mode) => (
                  <button
                    key={mode}
                    onClick={() => updateSelectionMask({ mode, enabled: true }, true)}
                    className={`py-1.5 rounded-lg border text-[11px] font-semibold capitalize ${
                      project.selectionMask.mode === mode
                        ? 'bg-studio-offline/20 border-studio-offline text-studio-offline'
                        : 'bg-studio-bg border-studio-border text-studio-muted'
                    }`}
                  >
                    {mode}
                  </button>
                ))}
              </div>
              <label className="text-[11px] flex items-center gap-2 cursor-pointer">
                <input
                  type="checkbox"
                  checked={project.selectionMask.invert}
                  onChange={(e) => updateSelectionMask({ invert: e.target.checked }, true)}
                />
                Invert area (affect outside selection)
              </label>
              <p className="text-[10px] text-studio-muted">
                Drag across the canvas to draw your selection area, then tune local adjustments:
              </p>
              <div className="space-y-2.5 pt-2 border-t border-studio-border">
                <SliderRow
                  label="Brightness"
                  value={project.selectionMask.adjustments.brightness}
                  min={-100}
                  max={100}
                  onChange={(v) =>
                    updateSelectionMask({ adjustments: { ...project.selectionMask.adjustments, brightness: v } })
                  }
                />
                <SliderRow
                  label="Contrast"
                  value={project.selectionMask.adjustments.contrast}
                  min={-100}
                  max={100}
                  onChange={(v) =>
                    updateSelectionMask({ adjustments: { ...project.selectionMask.adjustments, contrast: v } })
                  }
                />
                <SliderRow
                  label="Saturation"
                  value={project.selectionMask.adjustments.saturation}
                  min={-100}
                  max={100}
                  onChange={(v) =>
                    updateSelectionMask({ adjustments: { ...project.selectionMask.adjustments, saturation: v } })
                  }
                />
                <SliderRow
                  label="Hue Shift"
                  value={project.selectionMask.adjustments.hue}
                  min={-180}
                  max={180}
                  suffix="°"
                  onChange={(v) =>
                    updateSelectionMask({ adjustments: { ...project.selectionMask.adjustments, hue: v } })
                  }
                />
                <SliderRow
                  label="Local Blur"
                  value={project.selectionMask.adjustments.blur}
                  min={0}
                  max={20}
                  suffix="px"
                  onChange={(v) =>
                    updateSelectionMask({ adjustments: { ...project.selectionMask.adjustments, blur: v } })
                  }
                />
                <SliderRow
                  label="Grayscale"
                  value={project.selectionMask.adjustments.grayscale}
                  min={0}
                  max={100}
                  suffix="%"
                  onChange={(v) =>
                    updateSelectionMask({ adjustments: { ...project.selectionMask.adjustments, grayscale: v } })
                  }
                />
              </div>
            </div>
          )}

          {/* CUSTOM PRESETS */}
          {activeTool === 'presets' && (
            <div className="space-y-3">
              <div className="flex gap-1.5">
                <input
                  value={presetName}
                  onChange={(e) => setPresetName(e.target.value)}
                  placeholder="Preset name…"
                  className="flex-1 bg-studio-bg border border-studio-border rounded-xl px-2.5 py-1.5 text-xs outline-none"
                />
                <button
                  onClick={() => {
                    onSavePreset(presetName.trim() || `Preset ${presets.length + 1}`, project.adjustments);
                    setPresetName('');
                  }}
                  className="studio-btn-primary px-3 py-1.5 rounded-xl text-xs"
                >
                  Save
                </button>
              </div>
              <button
                onClick={() => presetFileRef.current?.click()}
                className="w-full py-1.5 rounded-xl bg-studio-card hover:bg-studio-hover border border-studio-border text-xs font-semibold"
              >
                Import Preset JSON
              </button>
              <div className="space-y-1.5 pt-2 border-t border-studio-border">
                {presets.length === 0 ? (
                  <p className="text-xs text-studio-muted">No custom presets saved yet.</p>
                ) : (
                  presets.map((pr) => (
                    <div
                      key={pr.id}
                      className="flex items-center justify-between gap-2 p-2 rounded-xl bg-studio-bg border border-studio-border"
                    >
                      <button
                        onClick={() => {
                          onUpdateProject((p) => ({ ...p, adjustments: { ...pr.adjustments } }), true);
                          onShowToast(`Applied preset "${pr.name}"`);
                        }}
                        className="text-xs font-semibold text-left truncate flex-1 hover:text-studio-accent"
                      >
                        {pr.name}
                      </button>
                      <button
                        onClick={() =>
                          triggerDownload(
                            new Blob([JSON.stringify(pr, null, 2)], { type: 'application/json' }),
                            `${pr.name}.preset.json`
                          )
                        }
                        className="text-[10px] text-studio-muted hover:text-studio-text px-1"
                        title="Export JSON"
                      >
                        JSON
                      </button>
                      <button
                        onClick={() => onDeletePreset(pr.id)}
                        className="text-studio-muted hover:text-red-400"
                      >
                        <Trash2 className="w-3.5 h-3.5" />
                      </button>
                    </div>
                  ))
                )}
              </div>
            </div>
          )}

          {/* PERSONAL ASSET LIBRARY */}
          {activeTool === 'assets' && (
            <div className="space-y-3">
              <button
                onClick={() => assetInputRef.current?.click()}
                className="studio-btn-primary w-full py-2 rounded-xl text-xs flex items-center justify-center gap-1.5"
              >
                <Plus className="w-3.5 h-3.5" /> Add to Local Vault
              </button>
              <div className="grid grid-cols-2 gap-2">
                {assets.length === 0 ? (
                  <p className="col-span-2 text-xs text-studio-muted">
                    Store reusable logos, cutouts &amp; overlays locally in IndexedDB.
                  </p>
                ) : (
                  assets.map((a) => (
                    <div
                      key={a.id}
                      className="rounded-xl bg-studio-bg border border-studio-border overflow-hidden group"
                    >
                      <button
                        onClick={() => addStickerOrAsset(a.name, a.src)}
                        className="w-full h-20 canvas-checker flex items-center justify-center p-1"
                      >
                        <img src={a.src} alt={a.name} className="max-h-full max-w-full object-contain" />
                      </button>
                      <div className="px-2 py-1 flex items-center justify-between gap-1">
                        <span className="text-[10px] truncate">{a.name}</span>
                        <button
                          onClick={() => onDeleteAsset(a.id)}
                          className="text-studio-muted hover:text-red-400"
                        >
                          <Trash2 className="w-3 h-3" />
                        </button>
                      </div>
                    </div>
                  ))
                )}
              </div>
            </div>
          )}

          {/* WATERMARK (EXTRA FEATURE!) */}
          {activeTool === 'watermark' && (
            <div className="space-y-3">
              <label className="text-xs font-semibold flex items-center gap-2 cursor-pointer">
                <input
                  type="checkbox"
                  checked={project.watermark.enabled}
                  onChange={(e) =>
                    onUpdateProject((p) => ({
                      ...p,
                      watermark: { ...p.watermark, enabled: e.target.checked },
                    }), true)
                  }
                  className="accent-[var(--accent)]"
                />
                Enable Watermark Stamp
              </label>
              <input
                value={project.watermark.text}
                onChange={(e) =>
                  onUpdateProject((p) => ({ ...p, watermark: { ...p.watermark, text: e.target.value } }), false)
                }
                placeholder="© Your Brand"
                className="w-full bg-studio-bg border border-studio-border rounded-xl px-3 py-2 text-xs outline-none"
              />
              <div className="flex items-center justify-between text-xs">
                <span>Color</span>
                <input
                  type="color"
                  value={project.watermark.color}
                  onChange={(e) =>
                    onUpdateProject((p) => ({ ...p, watermark: { ...p.watermark, color: e.target.value } }), false)
                  }
                  className="w-7 h-7 rounded border border-studio-border bg-transparent cursor-pointer"
                />
              </div>
              <label className="text-xs flex items-center gap-2 cursor-pointer">
                <input
                  type="checkbox"
                  checked={project.watermark.tiled}
                  onChange={(e) =>
                    onUpdateProject((p) => ({ ...p, watermark: { ...p.watermark, tiled: e.target.checked } }), true)
                  }
                />
                Tile diagonally across image
              </label>
              {!project.watermark.tiled && (
                <div className="grid grid-cols-3 gap-1">
                  {(['top-left', 'top-right', 'center', 'bottom-left', 'bottom-right'] as const).map((pos) => (
                    <button
                      key={pos}
                      onClick={() =>
                        onUpdateProject((p) => ({ ...p, watermark: { ...p.watermark, position: pos } }), true)
                      }
                      className={`py-1.5 rounded-lg text-[10px] font-semibold border capitalize ${
                        project.watermark.position === pos
                          ? 'bg-studio-accent/20 border-studio-accent'
                          : 'bg-studio-bg border-studio-border text-studio-muted'
                      }`}
                    >
                      {pos.replace('-', ' ')}
                    </button>
                  ))}
                </div>
              )}
              <SliderRow
                label="Opacity"
                value={Math.round(project.watermark.opacity * 100)}
                min={5}
                max={100}
                suffix="%"
                onChange={(v) =>
                  onUpdateProject((p) => ({ ...p, watermark: { ...p.watermark, opacity: v / 100 } }), false)
                }
              />
              <SliderRow
                label="Size"
                value={project.watermark.size}
                min={12}
                max={96}
                suffix="px"
                onChange={(v) =>
                  onUpdateProject((p) => ({ ...p, watermark: { ...p.watermark, size: v } }), false)
                }
              />
              <SliderRow
                label="Angle"
                value={project.watermark.angle}
                min={-90}
                max={90}
                suffix="°"
                onChange={(v) =>
                  onUpdateProject((p) => ({ ...p, watermark: { ...p.watermark, angle: v } }), false)
                }
              />
            </div>
          )}
        </div>
      </section>

      {/* Center Canvas Stage */}
      <main className="flex-1 flex flex-col min-w-0 min-h-0 relative">
        <PhotoCanvas
          project={project}
          activeTool={activeTool}
          selectedLayerIds={selectedLayerIds}
          onSelectLayers={setSelectedLayerIds}
          onUpdateLayer={updateLayer}
          onDropFiles={(files) => addImageFiles(files, project.layers.length === 0)}
          zoom={zoom}
          setZoom={setZoom}
          compareMode={compareMode}
          cropRect={cropRect}
          setCropRect={setCropRect}
          onHistogram={setHistogram}
          drawConfig={drawConfig}
          onAddStroke={handleAddStroke}
          maskBrushConfig={maskBrushConfig}
          onUpdateSelectionMask={updateSelectionMask}
          eyedropperActive={eyedropperActive}
          onPickColor={(hex) => {
            navigator.clipboard?.writeText(hex).catch(() => {});
            setDrawConfig((c) => ({ ...c, color: hex }));
            setEyedropperActive(false);
            onShowToast(`Picked ${hex} (copied & set as brush color)`);
          }}
          canvasRefOut={canvasRefOut}
        />

        {/* Floating Bottom Canvas Toolbar */}
        <div className="h-11 shrink-0 px-4 bg-studio-panel border-t border-studio-border flex items-center justify-between gap-2 text-xs">
          <div className="flex items-center gap-2 text-studio-muted font-mono">
            <span>
              {project.width} × {project.height}px
            </span>
            <span>•</span>
            <span>{project.layers.length} layers</span>
          </div>

          <div className="flex items-center gap-1.5">
            <button
              onClick={() => setEyedropperActive((v) => !v)}
              className={`px-2 py-1 rounded-lg border flex items-center gap-1 transition ${
                eyedropperActive
                  ? 'bg-studio-accent/20 border-studio-accent text-studio-accent'
                  : 'bg-studio-bg border-studio-border text-studio-muted hover:text-studio-text'
              }`}
              title="Eyedropper"
            >
              <Pipette className="w-3.5 h-3.5" />
            </button>
            <button
              onClick={() => setCompareMode((v) => !v)}
              className={`px-2.5 py-1 rounded-lg border flex items-center gap-1.5 font-semibold transition ${
                compareMode
                  ? 'bg-studio-offline/20 border-studio-offline text-studio-offline'
                  : 'bg-studio-bg border-studio-border text-studio-muted hover:text-studio-text'
              }`}
              title="Split Before / After Compare"
            >
              <Columns2 className="w-3.5 h-3.5" />
              <span className="hidden sm:inline">Compare</span>
            </button>
            <div className="flex items-center gap-1 pl-2 border-l border-studio-border">
              <button
                onClick={() => setZoom(Math.max(0.15, Math.round((zoom - 0.1) * 100) / 100))}
                className="p-1 rounded hover:bg-studio-hover"
              >
                <ZoomOut className="w-3.5 h-3.5" />
              </button>
              <span className="w-11 text-center font-mono text-[11px]">{Math.round(zoom * 100)}%</span>
              <button
                onClick={() => setZoom(Math.min(3, Math.round((zoom + 0.1) * 100) / 100))}
                className="p-1 rounded hover:bg-studio-hover"
              >
                <ZoomIn className="w-3.5 h-3.5" />
              </button>
            </div>
          </div>
        </div>
      </main>

      {/* Right Panel: Histogram, Palette, Transform & Layers */}
      <aside className="w-[264px] shrink-0 bg-studio-panel border-l border-studio-border flex flex-col min-h-0 overflow-hidden">
        <div className="p-3 space-y-2.5 border-b border-studio-border">
          <Histogram data={histogram} />

          {/* Dominant Palette Extractor */}
          <div className="flex items-center justify-between gap-2">
            <div className="flex items-center gap-1">
              {palette.length > 0 ? (
                palette.map((hex) => (
                  <button
                    key={hex}
                    onClick={() => {
                      navigator.clipboard?.writeText(hex).catch(() => {});
                      setDrawConfig((c) => ({ ...c, color: hex }));
                      onShowToast(`Copied palette color ${hex}`);
                    }}
                    className="w-6 h-6 rounded-md border border-white/20 hover:scale-110 transition"
                    style={{ backgroundColor: hex }}
                    title={hex}
                  />
                ))
              ) : (
                <span className="text-[10px] text-studio-muted">Extract image palette</span>
              )}
            </div>
            <button
              onClick={extractPaletteNow}
              className="text-[10px] font-semibold px-2 py-1 rounded-lg bg-studio-card hover:bg-studio-hover border border-studio-border"
            >
              Extract
            </button>
          </div>
        </div>

        {/* Layers Header */}
        <div className="px-3 py-2.5 border-b border-studio-border flex items-center justify-between">
          <div className="flex items-center gap-1.5 text-xs font-extrabold uppercase tracking-wider">
            <Layers className="w-3.5 h-3.5 text-studio-accent" />
            Layers
          </div>
          <div className="flex items-center gap-1">
            <button
              onClick={groupSelected}
              className="p-1 rounded-lg hover:bg-studio-hover text-studio-muted hover:text-studio-text"
              title="Group selected layers (Shift+click)"
            >
              <FolderPlus className="w-3.5 h-3.5" />
            </button>
            <button
              onClick={() => addTextLayer('heading')}
              className="p-1 rounded-lg hover:bg-studio-hover text-studio-muted hover:text-studio-text"
              title="Add text layer"
            >
              <Type className="w-3.5 h-3.5" />
            </button>
            <button
              onClick={() => fileInputRef.current?.click()}
              className="p-1 rounded-lg hover:bg-studio-hover text-studio-muted hover:text-studio-text"
              title="Add image overlay"
            >
              <ImagePlus className="w-3.5 h-3.5" />
            </button>
          </div>
        </div>

        {/* Alignment Bar when multiple or single selected */}
        {selectedLayerIds.length > 0 && (
          <div className="px-3 py-1.5 border-b border-studio-border flex items-center justify-between text-[10px] text-studio-muted">
            <span>Align</span>
            <div className="flex items-center gap-1">
              {(['left', 'center', 'right', 'top', 'middle', 'bottom'] as const).map((a) => (
                <button
                  key={a}
                  onClick={() => alignSelected(a)}
                  className="px-1.5 py-0.5 rounded bg-studio-bg hover:bg-studio-card border border-studio-border capitalize"
                >
                  {a[0]}
                </button>
              ))}
            </div>
          </div>
        )}

        {/* Layer Stack (top layer shown first) */}
        <div className="flex-1 overflow-y-auto p-2 space-y-1">
          {project.layers.length === 0 && (
            <div className="py-8 text-center text-xs text-studio-muted">No layers yet</div>
          )}
          {[...project.layers].reverse().map((l) => {
            const selected = selectedLayerIds.includes(l.id);
            const isGrouped = Boolean(l.groupId);
            return (
              <div
                key={l.id}
                onClick={(e) => {
                  if (e.shiftKey) {
                    setSelectedLayerIds((prev) =>
                      prev.includes(l.id) ? prev.filter((id) => id !== l.id) : [...prev, l.id]
                    );
                  } else {
                    setSelectedLayerIds([l.id]);
                  }
                }}
                className={`p-2 rounded-xl border flex items-center gap-2 cursor-pointer transition ${
                  isGrouped ? 'ml-3' : ''
                } ${
                  selected
                    ? 'bg-studio-accent/15 border-studio-accent/60'
                    : 'bg-studio-bg/60 border-studio-border hover:bg-studio-card'
                }`}
              >
                <div className="w-8 h-8 rounded-lg canvas-checker border border-studio-border shrink-0 overflow-hidden flex items-center justify-center text-[10px] font-bold">
                  {l.type === 'image' && l.src ? (
                    <img src={l.src} alt="" className="w-full h-full object-cover" />
                  ) : l.type === 'text' ? (
                    <Type className="w-3.5 h-3.5 text-studio-accent" />
                  ) : l.type === 'vector' ? (
                    <Shapes className="w-3.5 h-3.5 text-studio-offline" />
                  ) : l.type === 'group' ? (
                    <Layers className="w-3.5 h-3.5 text-amber-400" />
                  ) : (
                    <Brush className="w-3.5 h-3.5" />
                  )}
                </div>

                <div className="min-w-0 flex-1">
                  <div className="text-[11px] font-semibold truncate">{l.name}</div>
                  <div className="text-[9px] text-studio-muted uppercase font-mono">
                    {l.type} • {Math.round(l.opacity * 100)}%
                    {l.maskDataUrl || l.shapeMask !== 'none' ? ' • MASK' : ''}
                  </div>
                </div>

                <div className="flex items-center gap-0.5 shrink-0" onClick={(e) => e.stopPropagation()}>
                  {l.type === 'group' && (
                    <button
                      onClick={() => ungroupSelected(l.id)}
                      className="p-1 rounded hover:bg-studio-hover text-amber-400"
                      title="Ungroup"
                    >
                      <Ungroup className="w-3 h-3" />
                    </button>
                  )}
                  <button
                    onClick={() => updateLayer(l.id, { visible: !l.visible })}
                    className="p-1 rounded hover:bg-studio-hover text-studio-muted hover:text-studio-text"
                    title="Toggle visibility"
                  >
                    {l.visible ? <Eye className="w-3 h-3" /> : <EyeOff className="w-3 h-3 opacity-40" />}
                  </button>
                  <button
                    onClick={() => updateLayer(l.id, { locked: !l.locked })}
                    className="p-1 rounded hover:bg-studio-hover text-studio-muted hover:text-studio-text"
                    title="Toggle lock"
                  >
                    {l.locked ? <Lock className="w-3 h-3 text-amber-400" /> : <Unlock className="w-3 h-3 opacity-50" />}
                  </button>
                </div>
              </div>
            );
          })}
        </div>

        {/* Active Layer Properties Footer */}
        {activeLayer && (
          <div className="p-3 border-t border-studio-border bg-studio-bg/50 space-y-2.5 max-h-[260px] overflow-y-auto">
            <div className="flex items-center gap-1.5">
              <input
                value={activeLayer.name}
                onChange={(e) => updateLayer(activeLayer.id, { name: e.target.value }, false)}
                className="flex-1 bg-studio-card border border-studio-border rounded-lg px-2 py-1 text-[11px] font-semibold outline-none min-w-0"
              />
              <button
                onClick={() => moveLayerOrder(activeLayer.id, 'up')}
                className="p-1 rounded bg-studio-card hover:bg-studio-hover border border-studio-border"
                title="Bring forward"
              >
                <ArrowUp className="w-3 h-3" />
              </button>
              <button
                onClick={() => moveLayerOrder(activeLayer.id, 'down')}
                className="p-1 rounded bg-studio-card hover:bg-studio-hover border border-studio-border"
                title="Send backward"
              >
                <ArrowDown className="w-3 h-3" />
              </button>
              <button
                onClick={() => duplicateLayer(activeLayer)}
                className="p-1 rounded bg-studio-card hover:bg-studio-hover border border-studio-border"
                title="Duplicate"
              >
                <Copy className="w-3 h-3" />
              </button>
              <button
                onClick={() => {
                  onUpdateProject(
                    (p) => ({ ...p, layers: p.layers.filter((x) => x.id !== activeLayer.id) }),
                    true
                  );
                  setSelectedLayerIds([]);
                }}
                className="p-1 rounded bg-studio-card hover:bg-red-500/20 text-red-400 border border-studio-border"
                title="Delete layer"
              >
                <Trash2 className="w-3 h-3" />
              </button>
            </div>

            <SliderRow
              label="Opacity"
              value={Math.round(activeLayer.opacity * 100)}
              min={0}
              max={100}
              suffix="%"
              onChange={(v) => updateLayer(activeLayer.id, { opacity: v / 100 }, false)}
            />

            {activeLayer.type !== 'group' && (
              <>
                <div className="flex items-center justify-between text-[11px]">
                  <span className="text-studio-muted font-semibold">Blend</span>
                  <select
                    value={activeLayer.blendMode}
                    onChange={(e) =>
                      updateLayer(activeLayer.id, { blendMode: e.target.value as BlendMode })
                    }
                    className="bg-studio-card border border-studio-border rounded-lg px-2 py-1 text-[11px] outline-none"
                  >
                    {BLEND_MODES.map((bm) => (
                      <option key={bm.value} value={bm.value}>
                        {bm.label}
                      </option>
                    ))}
                  </select>
                </div>

                <div className="grid grid-cols-3 gap-1 text-[10px]">
                  <button
                    onClick={() => updateLayer(activeLayer.id, { flipX: !activeLayer.flipX })}
                    className="py-1 rounded bg-studio-card border border-studio-border hover:bg-studio-hover flex items-center justify-center gap-1"
                  >
                    <FlipHorizontal2 className="w-3 h-3" /> Flip X
                  </button>
                  <button
                    onClick={() => updateLayer(activeLayer.id, { flipY: !activeLayer.flipY })}
                    className="py-1 rounded bg-studio-card border border-studio-border hover:bg-studio-hover flex items-center justify-center gap-1"
                  >
                    <FlipVertical2 className="w-3 h-3" /> Flip Y
                  </button>
                  <button
                    onClick={() => updateLayer(activeLayer.id, { rotation: (activeLayer.rotation + 45) % 360 })}
                    className="py-1 rounded bg-studio-card border border-studio-border hover:bg-studio-hover flex items-center justify-center gap-1"
                  >
                    <RotateCw className="w-3 h-3" /> +45°
                  </button>
                </div>

                <div className="grid grid-cols-4 gap-1 text-[10px] font-mono">
                  <div>
                    <span className="text-studio-muted">X</span>
                    <input
                      type="number"
                      value={Math.round(activeLayer.x)}
                      onChange={(e) => updateLayer(activeLayer.id, { x: Number(e.target.value) }, false)}
                      className="w-full bg-studio-card border border-studio-border rounded px-1 py-0.5"
                    />
                  </div>
                  <div>
                    <span className="text-studio-muted">Y</span>
                    <input
                      type="number"
                      value={Math.round(activeLayer.y)}
                      onChange={(e) => updateLayer(activeLayer.id, { y: Number(e.target.value) }, false)}
                      className="w-full bg-studio-card border border-studio-border rounded px-1 py-0.5"
                    />
                  </div>
                  <div>
                    <span className="text-studio-muted">W</span>
                    <input
                      type="number"
                      value={Math.round(activeLayer.width)}
                      onChange={(e) =>
                        updateLayer(activeLayer.id, { width: Math.max(10, Number(e.target.value)) }, false)
                      }
                      className="w-full bg-studio-card border border-studio-border rounded px-1 py-0.5"
                    />
                  </div>
                  <div>
                    <span className="text-studio-muted">H</span>
                    <input
                      type="number"
                      value={Math.round(activeLayer.height)}
                      onChange={(e) =>
                        updateLayer(activeLayer.id, { height: Math.max(10, Number(e.target.value)) }, false)
                      }
                      className="w-full bg-studio-card border border-studio-border rounded px-1 py-0.5"
                    />
                  </div>
                </div>
              </>
            )}
          </div>
        )}
      </aside>
    </div>
  );
};
