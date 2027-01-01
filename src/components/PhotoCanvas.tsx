import React, { useCallback, useEffect, useRef, useState } from 'react';
import { DrawStroke, Layer, PhotoToolTab, SelectionMaskArea, StudioProject } from '../types/studio';
import { renderProjectToCanvas } from '../utils/canvasRenderer';
import { computeHistogram, HistogramData } from '../utils/imageEngine';
import { uid } from '../utils/id';

export interface CropRect {
  x: number;
  y: number;
  w: number;
  h: number;
}

interface PhotoCanvasProps {
  project: StudioProject;
  activeTool: PhotoToolTab;
  selectedLayerIds: string[];
  onSelectLayers: (ids: string[]) => void;
  onUpdateLayer: (id: string, patch: Partial<Layer>, commit?: boolean) => void;
  onDropFiles: (files: FileList) => void;
  zoom: number;
  setZoom: (z: number) => void;
  compareMode: boolean;
  cropRect: CropRect;
  setCropRect: (r: CropRect) => void;
  onHistogram: (h: HistogramData) => void;
  drawConfig: { color: string; size: number; opacity: number; mode: 'brush' | 'highlighter' | 'eraser' };
  onAddStroke: (stroke: DrawStroke) => void;
  maskBrushConfig: { size: number; erase: boolean; softness: number };
  onUpdateSelectionMask: (patch: Partial<SelectionMaskArea>, commit?: boolean) => void;
  eyedropperActive: boolean;
  onPickColor: (hex: string) => void;
  canvasRefOut: React.MutableRefObject<HTMLCanvasElement | null>;
}

type DragState =
  | { kind: 'none' }
  | { kind: 'move'; layerId: string; startX: number; startY: number; origX: number; origY: number }
  | {
      kind: 'resize';
      layerId: string;
      corner: 'nw' | 'ne' | 'sw' | 'se';
      startX: number;
      startY: number;
      origW: number;
      origH: number;
      origX: number;
      origY: number;
    }
  | { kind: 'rotate'; layerId: string; cx: number; cy: number; startAngle: number; origRot: number }
  | { kind: 'draw'; points: { x: number; y: number }[] }
  | { kind: 'mask-paint'; lastX: number; lastY: number }
  | { kind: 'select-mask'; startX: number; startY: number; mode: 'rect' | 'ellipse' | 'lasso'; points: { x: number; y: number }[] }
  | { kind: 'crop-move'; startX: number; startY: number; orig: CropRect }
  | { kind: 'crop-corner'; corner: 'nw' | 'ne' | 'sw' | 'se'; startX: number; startY: number; orig: CropRect };

export const PhotoCanvas: React.FC<PhotoCanvasProps> = ({
  project,
  activeTool,
  selectedLayerIds,
  onSelectLayers,
  onUpdateLayer,
  onDropFiles,
  zoom,
  setZoom,
  compareMode,
  cropRect,
  setCropRect,
  onHistogram,
  drawConfig,
  onAddStroke,
  maskBrushConfig,
  onUpdateSelectionMask,
  eyedropperActive,
  onPickColor,
  canvasRefOut,
}) => {
  const wrapperRef = useRef<HTMLDivElement>(null);
  const editedCanvasRef = useRef<HTMLCanvasElement>(null);
  const origCanvasRef = useRef<HTMLCanvasElement>(null);
  const maskCanvasRef = useRef<HTMLCanvasElement | null>(null);
  const [splitPos, setSplitPos] = useState(50);
  const [isDraggingSplit, setIsDraggingSplit] = useState(false);
  const [dragOver, setDragOver] = useState(false);
  const [liveStroke, setLiveStroke] = useState<{ x: number; y: number }[] | null>(null);
  const dragRef = useRef<DragState>({ kind: 'none' });

  const activeLayer =
    selectedLayerIds.length === 1
      ? project.layers.find((l) => l.id === selectedLayerIds[0]) || null
      : null;

  // Render composite whenever project changes
  useEffect(() => {
    let cancelled = false;
    const render = async () => {
      if (!editedCanvasRef.current) return;
      canvasRefOut.current = editedCanvasRef.current;
      await renderProjectToCanvas(project, editedCanvasRef.current);
      if (cancelled) return;
      if (compareMode && origCanvasRef.current) {
        await renderProjectToCanvas(project, origCanvasRef.current, {
          skipAdjustments: true,
          skipWatermark: true,
        });
      }
      const hist = computeHistogram(editedCanvasRef.current);
      onHistogram(hist);
    };
    const timer = setTimeout(render, 20);
    return () => {
      cancelled = true;
      clearTimeout(timer);
    };
  }, [project, compareMode, onHistogram, canvasRefOut]);

  // Fit canvas helper on mount or project dimensions change
  useEffect(() => {
    const el = wrapperRef.current;
    if (!el) return;
    const pad = 72;
    const fit = Math.min(
      1,
      (el.clientWidth - pad) / Math.max(1, project.width),
      (el.clientHeight - pad) / Math.max(1, project.height)
    );
    setZoom(Math.max(0.15, Math.round(fit * 100) / 100));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [project.id]);

  const toCanvasCoords = useCallback(
    (clientX: number, clientY: number): { x: number; y: number } => {
      const c = editedCanvasRef.current;
      if (!c) return { x: 0, y: 0 };
      const rect = c.getBoundingClientRect();
      return {
        x: ((clientX - rect.left) / Math.max(1, rect.width)) * project.width,
        y: ((clientY - rect.top) / Math.max(1, rect.height)) * project.height,
      };
    },
    [project.width, project.height]
  );

  const ensureMaskCanvas = useCallback(async (layer: Layer): Promise<HTMLCanvasElement> => {
    const c = document.createElement('canvas');
    c.width = Math.max(2, Math.round(layer.width));
    c.height = Math.max(2, Math.round(layer.height));
    const ctx = c.getContext('2d')!;
    if (layer.maskDataUrl) {
      await new Promise<void>((res) => {
        const img = new Image();
        img.onload = () => {
          ctx.drawImage(img, 0, 0, c.width, c.height);
          res();
        };
        img.onerror = () => res();
        img.src = layer.maskDataUrl!;
      });
    } else {
      ctx.fillStyle = '#ffffff';
      ctx.fillRect(0, 0, c.width, c.height);
    }
    maskCanvasRef.current = c;
    return c;
  }, []);

  const paintMaskAt = useCallback(
    (layer: Layer, canvasPt: { x: number; y: number }, isStart: boolean) => {
      const mc = maskCanvasRef.current;
      if (!mc) return;
      const ctx = mc.getContext('2d')!;
      // Transform canvas coord into layer local space
      const dx = canvasPt.x - layer.x;
      const dy = canvasPt.y - layer.y;
      const rad = (-layer.rotation * Math.PI) / 180;
      let lx = dx * Math.cos(rad) - dy * Math.sin(rad);
      let ly = dx * Math.sin(rad) + dy * Math.cos(rad);
      if (layer.flipX) lx = -lx;
      if (layer.flipY) ly = -ly;
      const mx = lx + layer.width / 2;
      const my = ly + layer.height / 2;

      ctx.save();
      ctx.globalCompositeOperation = maskBrushConfig.erase ? 'destination-out' : 'source-over';
      const r = maskBrushConfig.size / 2;
      const grad = ctx.createRadialGradient(mx, my, r * (1 - maskBrushConfig.softness / 100), mx, my, r);
      grad.addColorStop(0, 'rgba(255,255,255,1)');
      grad.addColorStop(1, 'rgba(255,255,255,0)');
      ctx.fillStyle = maskBrushConfig.softness > 10 ? grad : '#ffffff';
      ctx.beginPath();
      ctx.arc(mx, my, r, 0, Math.PI * 2);
      ctx.fill();
      ctx.restore();

      if (!isStart) {
        onUpdateLayer(layer.id, { maskDataUrl: mc.toDataURL('image/png') }, false);
      }
    },
    [maskBrushConfig, onUpdateLayer]
  );

  const handleCanvasPointerDown = async (e: React.PointerEvent) => {
    if (e.button !== 0) return;
    const pt = toCanvasCoords(e.clientX, e.clientY);

    // Eyedropper mode
    if (eyedropperActive && editedCanvasRef.current) {
      const ctx = editedCanvasRef.current.getContext('2d');
      if (ctx) {
        const px = ctx.getImageData(
          Math.max(0, Math.min(project.width - 1, Math.round(pt.x))),
          Math.max(0, Math.min(project.height - 1, Math.round(pt.y))),
          1,
          1
        ).data;
        const hex = `#${px[0].toString(16).padStart(2, '0')}${px[1]
          .toString(16)
          .padStart(2, '0')}${px[2].toString(16).padStart(2, '0')}`;
        onPickColor(hex);
      }
      return;
    }

    // Freehand draw mode
    if (activeTool === 'draw') {
      (e.currentTarget as HTMLElement).setPointerCapture(e.pointerId);
      dragRef.current = { kind: 'draw', points: [pt] };
      setLiveStroke([pt]);
      return;
    }

    // Layer mask brush mode
    if (activeTool === 'mask' && activeLayer && activeLayer.type !== 'group' && !activeLayer.locked) {
      (e.currentTarget as HTMLElement).setPointerCapture(e.pointerId);
      await ensureMaskCanvas(activeLayer);
      dragRef.current = { kind: 'mask-paint', lastX: pt.x, lastY: pt.y };
      paintMaskAt(activeLayer, pt, true);
      return;
    }

    // Selective area mask drawing mode
    if (activeTool === 'select-mask') {
      (e.currentTarget as HTMLElement).setPointerCapture(e.pointerId);
      const mode = project.selectionMask.mode;
      dragRef.current = { kind: 'select-mask', startX: pt.x, startY: pt.y, mode, points: [pt] };
      if (mode === 'lasso') {
        onUpdateSelectionMask({ enabled: true, points: [pt] }, false);
      } else {
        onUpdateSelectionMask({ enabled: true, x: pt.x, y: pt.y, w: 10, h: 10 }, false);
      }
      return;
    }

    // Hit-test topmost non-locked, non-group layer
    if (activeTool !== 'crop') {
      for (let i = project.layers.length - 1; i >= 0; i--) {
        const l = project.layers[i];
        if (l.type === 'group' || !l.visible || l.locked) continue;
        const dx = pt.x - l.x;
        const dy = pt.y - l.y;
        const rad = (-l.rotation * Math.PI) / 180;
        const lx = dx * Math.cos(rad) - dy * Math.sin(rad);
        const ly = dx * Math.sin(rad) + dy * Math.cos(rad);
        if (Math.abs(lx) <= l.width / 2 && Math.abs(ly) <= l.height / 2) {
          if (e.shiftKey) {
            const exists = selectedLayerIds.includes(l.id);
            onSelectLayers(
              exists ? selectedLayerIds.filter((id) => id !== l.id) : [...selectedLayerIds, l.id]
            );
          } else if (!selectedLayerIds.includes(l.id)) {
            onSelectLayers([l.id]);
          }
          (e.currentTarget as HTMLElement).setPointerCapture(e.pointerId);
          dragRef.current = {
            kind: 'move',
            layerId: l.id,
            startX: pt.x,
            startY: pt.y,
            origX: l.x,
            origY: l.y,
          };
          return;
        }
      }
      onSelectLayers([]);
    }
  };

  const handlePointerMove = (e: React.PointerEvent) => {
    if (isDraggingSplit && editedCanvasRef.current) {
      const rect = editedCanvasRef.current.getBoundingClientRect();
      const pct = ((e.clientX - rect.left) / Math.max(1, rect.width)) * 100;
      setSplitPos(Math.max(2, Math.min(98, pct)));
      return;
    }
    const d = dragRef.current;
    if (d.kind === 'none') return;
    const pt = toCanvasCoords(e.clientX, e.clientY);

    if (d.kind === 'move') {
      onUpdateLayer(
        d.layerId,
        { x: Math.round(d.origX + (pt.x - d.startX)), y: Math.round(d.origY + (pt.y - d.startY)) },
        false
      );
    } else if (d.kind === 'resize') {
      const dx = pt.x - d.startX;
      const dy = pt.y - d.startY;
      const sx = d.corner === 'ne' || d.corner === 'se' ? 1 : -1;
      const sy = d.corner === 'sw' || d.corner === 'se' ? 1 : -1;
      const newW = Math.max(24, d.origW + dx * sx);
      const newH = Math.max(24, d.origH + dy * sy);
      const finalW = e.shiftKey ? newW : newW;
      const finalH = e.shiftKey ? (newW * d.origH) / Math.max(1, d.origW) : newH;
      onUpdateLayer(
        d.layerId,
        {
          width: Math.round(finalW),
          height: Math.round(finalH),
          x: Math.round(d.origX + (dx * (sx > 0 ? 1 : 1)) / 2),
          y: Math.round(d.origY + (dy * (sy > 0 ? 1 : 1)) / 2),
        },
        false
      );
    } else if (d.kind === 'rotate') {
      const ang = (Math.atan2(pt.y - d.cy, pt.x - d.cx) * 180) / Math.PI;
      onUpdateLayer(d.layerId, { rotation: Math.round(d.origRot + (ang - d.startAngle)) }, false);
    } else if (d.kind === 'draw') {
      d.points.push(pt);
      setLiveStroke([...d.points]);
    } else if (d.kind === 'mask-paint' && activeLayer) {
      paintMaskAt(activeLayer, pt, false);
      d.lastX = pt.x;
      d.lastY = pt.y;
    } else if (d.kind === 'select-mask') {
      if (d.mode === 'lasso') {
        d.points.push(pt);
        onUpdateSelectionMask({ points: [...d.points] }, false);
      } else {
        const x = Math.min(d.startX, pt.x);
        const y = Math.min(d.startY, pt.y);
        const w = Math.max(16, Math.abs(pt.x - d.startX));
        const h = Math.max(16, Math.abs(pt.y - d.startY));
        onUpdateSelectionMask({ x: Math.round(x), y: Math.round(y), w: Math.round(w), h: Math.round(h) }, false);
      }
    } else if (d.kind === 'crop-move') {
      const nx = Math.max(0, Math.min(project.width - d.orig.w, d.orig.x + (pt.x - d.startX)));
      const ny = Math.max(0, Math.min(project.height - d.orig.h, d.orig.y + (pt.y - d.startY)));
      setCropRect({ ...d.orig, x: Math.round(nx), y: Math.round(ny) });
    } else if (d.kind === 'crop-corner') {
      const dx = pt.x - d.startX;
      const dy = pt.y - d.startY;
      let { x, y, w, h } = d.orig;
      if (d.corner.includes('w')) {
        x = Math.max(0, Math.min(d.orig.x + d.orig.w - 40, d.orig.x + dx));
        w = d.orig.w - (x - d.orig.x);
      } else {
        w = Math.max(40, Math.min(project.width - x, d.orig.w + dx));
      }
      if (d.corner.includes('n')) {
        y = Math.max(0, Math.min(d.orig.y + d.orig.h - 40, d.orig.y + dy));
        h = d.orig.h - (y - d.orig.y);
      } else {
        h = Math.max(40, Math.min(project.height - y, d.orig.h + dy));
      }
      setCropRect({ x: Math.round(x), y: Math.round(y), w: Math.round(w), h: Math.round(h) });
    }
  };

  const handlePointerUp = () => {
    setIsDraggingSplit(false);
    const d = dragRef.current;
    dragRef.current = { kind: 'none' };

    if (d.kind === 'draw' && d.points.length > 0) {
      onAddStroke({
        id: uid('str'),
        points: d.points,
        color: drawConfig.color,
        size: drawConfig.size,
        opacity: drawConfig.opacity,
        mode: drawConfig.mode,
      });
      setLiveStroke(null);
    } else if (d.kind === 'mask-paint' && activeLayer && maskCanvasRef.current) {
      onUpdateLayer(activeLayer.id, { maskDataUrl: maskCanvasRef.current.toDataURL('image/png') }, true);
    } else if (d.kind === 'move' || d.kind === 'resize' || d.kind === 'rotate') {
      const l = project.layers.find((x) => x.id === d.layerId);
      if (l) onUpdateLayer(l.id, {}, true);
    } else if (d.kind === 'select-mask') {
      onUpdateSelectionMask({}, true);
    }
  };

  const displayW = Math.max(40, Math.round(project.width * zoom));
  const displayH = Math.max(40, Math.round(project.height * zoom));

  return (
    <div
      ref={wrapperRef}
      onDragOver={(e) => {
        e.preventDefault();
        setDragOver(true);
      }}
      onDragLeave={() => setDragOver(false)}
      onDrop={(e) => {
        e.preventDefault();
        setDragOver(false);
        if (e.dataTransfer.files?.length) onDropFiles(e.dataTransfer.files);
      }}
      onWheel={(e) => {
        if (e.ctrlKey || e.metaKey) {
          e.preventDefault();
          setZoom(Math.max(0.15, Math.min(3, Math.round((zoom - e.deltaY * 0.001) * 100) / 100)));
        }
      }}
      onPointerMove={handlePointerMove}
      onPointerUp={handlePointerUp}
      className="relative flex-1 overflow-auto flex items-center justify-center bg-studio-bg select-none p-8"
    >
      {dragOver && (
        <div className="absolute inset-4 z-40 rounded-3xl border-2 border-dashed border-studio-accent bg-studio-accent/10 backdrop-blur-sm flex items-center justify-center pointer-events-none">
          <div className="text-base font-bold text-studio-text bg-studio-panel px-5 py-3 rounded-2xl border border-studio-accent">
            Drop images to import as layers
          </div>
        </div>
      )}

      {/* Stage container */}
      <div
        className="relative shadow-2xl rounded-sm ring-1 ring-white/10 canvas-checker shrink-0"
        style={{
          width: displayW,
          height: displayH,
          cursor: eyedropperActive
            ? 'crosshair'
            : activeTool === 'draw' || activeTool === 'mask' || activeTool === 'select-mask'
            ? 'crosshair'
            : 'default',
        }}
        onPointerDown={handleCanvasPointerDown}
      >
        {/* Main composite canvas */}
        <canvas
          ref={editedCanvasRef}
          className="block w-full h-full pointer-events-none"
          style={{ width: displayW, height: displayH }}
        />

        {/* Before / After Compare Layer */}
        {compareMode && (
          <>
            <div
              className="absolute inset-0 overflow-hidden pointer-events-none"
              style={{ width: `${splitPos}%` }}
            >
              <canvas
                ref={origCanvasRef}
                className="block max-w-none"
                style={{ width: displayW, height: displayH }}
              />
              <span className="absolute top-3 left-3 px-2 py-0.5 rounded-full bg-black/70 text-[10px] font-bold text-white">
                BEFORE
              </span>
            </div>
            <span className="absolute top-3 right-3 px-2 py-0.5 rounded-full bg-studio-accent/90 text-[10px] font-bold text-white pointer-events-none">
              AFTER
            </span>
            <div
              onPointerDown={(e) => {
                e.stopPropagation();
                setIsDraggingSplit(true);
              }}
              className="absolute top-0 bottom-0 w-1 bg-white cursor-ew-resize z-30 shadow-lg"
              style={{ left: `${splitPos}%`, transform: 'translateX(-50%)' }}
            >
              <div className="absolute top-1/2 left-1/2 -translate-x-1/2 -translate-y-1/2 w-8 h-8 rounded-full bg-white text-black font-bold text-xs flex items-center justify-center shadow-xl">
                ⇆
              </div>
            </div>
          </>
        )}

        {/* Empty Canvas Prompt */}
        {project.layers.length === 0 && (
          <div className="absolute inset-0 flex flex-col items-center justify-center text-center p-6 pointer-events-none">
            <div className="text-base font-bold text-studio-text/80">Drop a photo here</div>
            <div className="text-xs text-studio-muted mt-1">
              Or use the Import, Text, Vector, or Draw tools on the left
            </div>
          </div>
        )}

        {/* Live freehand stroke preview */}
        {liveStroke && liveStroke.length > 0 && (
          <svg
            viewBox={`0 0 ${project.width} ${project.height}`}
            className="absolute inset-0 w-full h-full pointer-events-none z-20"
          >
            <polyline
              fill="none"
              stroke={drawConfig.mode === 'eraser' ? '#ffffff' : drawConfig.color}
              strokeWidth={drawConfig.size}
              strokeOpacity={drawConfig.mode === 'highlighter' ? 0.45 : drawConfig.opacity}
              strokeLinecap="round"
              strokeLinejoin="round"
              points={liveStroke.map((p) => `${p.x},${p.y}`).join(' ')}
            />
          </svg>
        )}

        {/* Selection Mask Visual Outline */}
        {project.selectionMask.enabled && activeTool === 'select-mask' && (
          <svg
            viewBox={`0 0 ${project.width} ${project.height}`}
            className="absolute inset-0 w-full h-full pointer-events-none z-20"
          >
            {project.selectionMask.mode === 'ellipse' ? (
              <ellipse
                cx={project.selectionMask.x + project.selectionMask.w / 2}
                cy={project.selectionMask.y + project.selectionMask.h / 2}
                rx={Math.abs(project.selectionMask.w) / 2}
                ry={Math.abs(project.selectionMask.h) / 2}
                fill="rgba(25,211,176,0.08)"
                stroke="#19D3B0"
                strokeWidth={Math.max(2, 2 / zoom)}
                strokeDasharray="10 6"
              />
            ) : project.selectionMask.mode === 'lasso' && project.selectionMask.points?.length ? (
              <polygon
                points={project.selectionMask.points.map((p) => `${p.x},${p.y}`).join(' ')}
                fill="rgba(25,211,176,0.08)"
                stroke="#19D3B0"
                strokeWidth={Math.max(2, 2 / zoom)}
                strokeDasharray="10 6"
              />
            ) : (
              <rect
                x={project.selectionMask.x}
                y={project.selectionMask.y}
                width={project.selectionMask.w}
                height={project.selectionMask.h}
                fill="rgba(25,211,176,0.08)"
                stroke="#19D3B0"
                strokeWidth={Math.max(2, 2 / zoom)}
                strokeDasharray="10 6"
              />
            )}
          </svg>
        )}

        {/* Active Layer Transform Handles */}
        {activeTool !== 'crop' &&
          activeTool !== 'draw' &&
          activeTool !== 'select-mask' &&
          selectedLayerIds.map((id) => {
            const l = project.layers.find((x) => x.id === id);
            if (!l || l.type === 'group' || !l.visible) return null;
            const isPrimary = selectedLayerIds.length === 1;
            return (
              <div
                key={l.id}
                className="absolute pointer-events-none z-20"
                style={{
                  left: l.x * zoom,
                  top: l.y * zoom,
                  width: l.width * zoom,
                  height: l.height * zoom,
                  transform: `translate(-50%, -50%) rotate(${l.rotation}deg)`,
                  border: l.locked
                    ? '1.5px dashed rgba(245,158,11,0.9)'
                    : '1.5px solid var(--accent)',
                }}
              >
                {isPrimary && !l.locked && activeTool !== 'mask' && (
                  <>
                    {(['nw', 'ne', 'sw', 'se'] as const).map((corner) => (
                      <div
                        key={corner}
                        onPointerDown={(e) => {
                          e.stopPropagation();
                          (e.currentTarget as HTMLElement).setPointerCapture(e.pointerId);
                          const pt = toCanvasCoords(e.clientX, e.clientY);
                          dragRef.current = {
                            kind: 'resize',
                            layerId: l.id,
                            corner,
                            startX: pt.x,
                            startY: pt.y,
                            origW: l.width,
                            origH: l.height,
                            origX: l.x,
                            origY: l.y,
                          };
                        }}
                        className="absolute w-3.5 h-3.5 rounded-full bg-white border-2 border-studio-accent shadow pointer-events-auto"
                        style={{
                          top: corner.includes('n') ? -7 : 'auto',
                          bottom: corner.includes('s') ? -7 : 'auto',
                          left: corner.includes('w') ? -7 : 'auto',
                          right: corner.includes('e') ? -7 : 'auto',
                          cursor: `${corner}-resize`,
                        }}
                      />
                    ))}
                    <div
                      onPointerDown={(e) => {
                        e.stopPropagation();
                        (e.currentTarget as HTMLElement).setPointerCapture(e.pointerId);
                        const pt = toCanvasCoords(e.clientX, e.clientY);
                        dragRef.current = {
                          kind: 'rotate',
                          layerId: l.id,
                          cx: l.x,
                          cy: l.y,
                          startAngle: (Math.atan2(pt.y - l.y, pt.x - l.x) * 180) / Math.PI,
                          origRot: l.rotation,
                        };
                      }}
                      title="Drag to rotate"
                      className="absolute -top-8 left-1/2 -translate-x-1/2 w-5 h-5 rounded-full bg-studio-accent border-2 border-white shadow cursor-grab active:cursor-grabbing pointer-events-auto flex items-center justify-center text-[9px] text-white font-bold"
                    >
                      ↻
                    </div>
                  </>
                )}
              </div>
            );
          })}

        {/* Crop Overlay */}
        {activeTool === 'crop' && (
          <div className="absolute inset-0 z-30">
            <div className="absolute inset-0 bg-black/55 pointer-events-none" />
            <div
              onPointerDown={(e) => {
                e.stopPropagation();
                (e.currentTarget as HTMLElement).setPointerCapture(e.pointerId);
                const pt = toCanvasCoords(e.clientX, e.clientY);
                dragRef.current = {
                  kind: 'crop-move',
                  startX: pt.x,
                  startY: pt.y,
                  orig: { ...cropRect },
                };
              }}
              className="absolute border-2 border-white cursor-move shadow-[0_0_0_1px_rgba(0,0,0,0.6)]"
              style={{
                left: cropRect.x * zoom,
                top: cropRect.y * zoom,
                width: cropRect.w * zoom,
                height: cropRect.h * zoom,
                background: 'rgba(255,255,255,0.06)',
              }}
            >
              {/* Rule of thirds grid */}
              <div className="absolute inset-0 grid grid-cols-3 grid-rows-3 pointer-events-none opacity-45">
                {Array.from({ length: 9 }).map((_, idx) => (
                  <div key={idx} className="border border-white/50" />
                ))}
              </div>
              {(['nw', 'ne', 'sw', 'se'] as const).map((corner) => (
                <div
                  key={corner}
                  onPointerDown={(e) => {
                    e.stopPropagation();
                    (e.currentTarget as HTMLElement).setPointerCapture(e.pointerId);
                    const pt = toCanvasCoords(e.clientX, e.clientY);
                    dragRef.current = {
                      kind: 'crop-corner',
                      corner,
                      startX: pt.x,
                      startY: pt.y,
                      orig: { ...cropRect },
                    };
                  }}
                  className="absolute w-4 h-4 bg-studio-accent border-2 border-white rounded-sm"
                  style={{
                    top: corner.includes('n') ? -8 : 'auto',
                    bottom: corner.includes('s') ? -8 : 'auto',
                    left: corner.includes('w') ? -8 : 'auto',
                    right: corner.includes('e') ? -8 : 'auto',
                    cursor: `${corner}-resize`,
                  }}
                />
              ))}
              <div className="absolute -bottom-7 left-1/2 -translate-x-1/2 text-[10px] font-mono bg-black/80 text-white px-2 py-0.5 rounded-full whitespace-nowrap pointer-events-none">
                {cropRect.w} × {cropRect.h}
              </div>
            </div>
          </div>
        )}
      </div>
    </div>
  );
};
