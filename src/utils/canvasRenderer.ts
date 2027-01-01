import {
  DEFAULT_ADJUSTMENTS,
  Layer,
  ShapeMaskType,
  StudioProject,
  VectorStyle,
} from '../types/studio';
import { applyAdjustmentsToCanvas, isAdjustmentsNeutral } from './imageEngine';

const imageCache = new Map<string, HTMLImageElement>();

export function loadImageCached(src: string): Promise<HTMLImageElement | null> {
  if (!src) return Promise.resolve(null);
  const existing = imageCache.get(src);
  if (existing && existing.complete && existing.naturalWidth > 0) {
    return Promise.resolve(existing);
  }
  return new Promise((resolve) => {
    const img = new Image();
    img.crossOrigin = 'anonymous';
    img.onload = () => {
      imageCache.set(src, img);
      resolve(img);
    };
    img.onerror = () => resolve(null);
    img.src = src;
  });
}

function buildShapePath(ctx: CanvasRenderingContext2D, shape: ShapeMaskType, w: number, h: number) {
  const hw = w / 2;
  const hh = h / 2;
  ctx.beginPath();
  if (shape === 'circle') {
    ctx.ellipse(0, 0, hw, hh, 0, 0, Math.PI * 2);
  } else if (shape === 'rounded') {
    const r = Math.min(hw, hh) * 0.25;
    ctx.roundRect(-hw, -hh, w, h, r);
  } else if (shape === 'diamond') {
    ctx.moveTo(0, -hh);
    ctx.lineTo(hw, 0);
    ctx.lineTo(0, hh);
    ctx.lineTo(-hw, 0);
    ctx.closePath();
  } else if (shape === 'star') {
    const spikes = 5;
    const outer = Math.min(hw, hh);
    const inner = outer * 0.45;
    for (let i = 0; i < spikes * 2; i++) {
      const r = i % 2 === 0 ? outer : inner;
      const a = (i * Math.PI) / spikes - Math.PI / 2;
      const x = Math.cos(a) * r;
      const y = Math.sin(a) * r;
      if (i === 0) ctx.moveTo(x, y);
      else ctx.lineTo(x, y);
    }
    ctx.closePath();
  } else if (shape === 'heart') {
    const s = Math.min(hw, hh);
    ctx.moveTo(0, s * 0.85);
    ctx.bezierCurveTo(-s * 1.15, s * 0.2, -s * 1.05, -s * 0.85, 0, -s * 0.3);
    ctx.bezierCurveTo(s * 1.05, -s * 0.85, s * 1.15, s * 0.2, 0, s * 0.85);
    ctx.closePath();
  }
}

function drawVector(ctx: CanvasRenderingContext2D, v: VectorStyle, w: number, h: number) {
  const hw = w / 2;
  const hh = h / 2;
  ctx.save();
  if (v.useGradient && v.fill2) {
    const grad = ctx.createLinearGradient(-hw, -hh, hw, hh);
    grad.addColorStop(0, v.fill);
    grad.addColorStop(1, v.fill2);
    ctx.fillStyle = grad;
  } else {
    ctx.fillStyle = v.fill;
  }
  ctx.strokeStyle = v.stroke;
  ctx.lineWidth = v.strokeWidth;
  if (v.dashed) ctx.setLineDash([Math.max(4, v.strokeWidth * 2), Math.max(4, v.strokeWidth * 1.5)]);
  ctx.lineJoin = 'round';
  ctx.lineCap = 'round';

  if (v.shape === 'custom-path' && v.customPath) {
    try {
      const p = new Path2D(v.customPath);
      ctx.save();
      const s = Math.min(w, h) / 100;
      ctx.scale(s, s);
      ctx.translate(-50, -50);
      if (v.fill !== 'transparent') ctx.fill(p);
      if (v.strokeWidth > 0) ctx.stroke(p);
      ctx.restore();
    } catch {
      ctx.fillRect(-hw, -hh, w, h);
    }
    ctx.restore();
    return;
  }

  ctx.beginPath();
  switch (v.shape) {
    case 'rect':
      ctx.rect(-hw, -hh, w, h);
      break;
    case 'rounded-rect':
      ctx.roundRect(-hw, -hh, w, h, Math.min(v.cornerRadius || 24, hw, hh));
      break;
    case 'circle':
      ctx.ellipse(0, 0, hw, hh, 0, 0, Math.PI * 2);
      break;
    case 'triangle':
      ctx.moveTo(0, -hh);
      ctx.lineTo(hw, hh);
      ctx.lineTo(-hw, hh);
      ctx.closePath();
      break;
    case 'star': {
      const spikes = Math.max(3, Math.min(16, v.points || 5));
      const outerX = hw;
      const outerY = hh;
      for (let i = 0; i < spikes * 2; i++) {
        const k = i % 2 === 0 ? 1 : 0.45;
        const a = (i * Math.PI) / spikes - Math.PI / 2;
        const x = Math.cos(a) * outerX * k;
        const y = Math.sin(a) * outerY * k;
        if (i === 0) ctx.moveTo(x, y);
        else ctx.lineTo(x, y);
      }
      ctx.closePath();
      break;
    }
    case 'polygon': {
      const sides = Math.max(3, Math.min(12, v.points || 6));
      for (let i = 0; i < sides; i++) {
        const a = (i * Math.PI * 2) / sides - Math.PI / 2;
        const x = Math.cos(a) * hw;
        const y = Math.sin(a) * hh;
        if (i === 0) ctx.moveTo(x, y);
        else ctx.lineTo(x, y);
      }
      ctx.closePath();
      break;
    }
    case 'badge': {
      const spikes = Math.max(8, v.points || 12);
      for (let i = 0; i < spikes * 2; i++) {
        const k = i % 2 === 0 ? 1 : 0.82;
        const a = (i * Math.PI) / spikes - Math.PI / 2;
        const x = Math.cos(a) * hw * k;
        const y = Math.sin(a) * hh * k;
        if (i === 0) ctx.moveTo(x, y);
        else ctx.lineTo(x, y);
      }
      ctx.closePath();
      break;
    }
    case 'heart': {
      ctx.moveTo(0, hh * 0.9);
      ctx.bezierCurveTo(-hw * 1.15, hh * 0.25, -hw * 1.05, -hh * 0.95, 0, -hh * 0.3);
      ctx.bezierCurveTo(hw * 1.05, -hh * 0.95, hw * 1.15, hh * 0.25, 0, hh * 0.9);
      ctx.closePath();
      break;
    }
    case 'arrow': {
      ctx.moveTo(-hw, -hh * 0.35);
      ctx.lineTo(hw * 0.25, -hh * 0.35);
      ctx.lineTo(hw * 0.25, -hh * 0.85);
      ctx.lineTo(hw, 0);
      ctx.lineTo(hw * 0.25, hh * 0.85);
      ctx.lineTo(hw * 0.25, hh * 0.35);
      ctx.lineTo(-hw, hh * 0.35);
      ctx.closePath();
      break;
    }
    case 'speech': {
      const r = Math.min(20, hw * 0.25, hh * 0.25);
      ctx.roundRect(-hw, -hh, w, h * 0.78, r);
      ctx.moveTo(-hw * 0.35, hh * 0.56);
      ctx.lineTo(-hw * 0.55, hh);
      ctx.lineTo(0, hh * 0.56);
      break;
    }
    case 'line': {
      ctx.moveTo(-hw, 0);
      ctx.lineTo(hw, 0);
      ctx.stroke();
      ctx.restore();
      return;
    }
  }

  if (v.fill !== 'transparent') ctx.fill();
  if (v.strokeWidth > 0 && v.stroke !== 'transparent') ctx.stroke();
  ctx.restore();
}

function drawStyledText(ctx: CanvasRenderingContext2D, layer: Layer) {
  const t = layer.text;
  if (!t) return;
  const lines = (t.text || 'Text').split('\n');
  const styleParts = [
    t.italic ? 'italic' : '',
    t.fontWeight === '900' ? '900' : t.fontWeight === 'bold' ? '700' : '400',
    `${t.fontSize}px`,
    `"${t.fontFamily}", sans-serif`,
  ].filter(Boolean);

  ctx.save();
  ctx.font = styleParts.join(' ');
  ctx.textBaseline = 'middle';
  ctx.textAlign = t.align;
  if ('letterSpacing' in ctx) {
    (ctx as CanvasRenderingContext2D & { letterSpacing: string }).letterSpacing = `${t.letterSpacing}px`;
  }

  const lineH = t.fontSize * (t.lineHeight || 1.2);
  const totalH = lines.length * lineH;
  const widths = lines.map((line) => ctx.measureText(line).width);
  const maxW = Math.max(40, ...widths);

  const anchorX = t.align === 'left' ? -maxW / 2 : t.align === 'right' ? maxW / 2 : 0;

  if (t.bgEnabled) {
    ctx.save();
    ctx.fillStyle = t.bgColor;
    const pad = t.bgPadding || 14;
    ctx.beginPath();
    ctx.roundRect(
      -maxW / 2 - pad,
      -totalH / 2 - pad * 0.65,
      maxW + pad * 2,
      totalH + pad * 1.3,
      t.bgRadius || 12
    );
    ctx.fill();
    ctx.restore();
  }

  if (t.shadowBlur > 0 || t.shadowOffsetX !== 0 || t.shadowOffsetY !== 0) {
    ctx.shadowColor = t.shadowColor || 'rgba(0,0,0,0.65)';
    ctx.shadowBlur = t.shadowBlur;
    ctx.shadowOffsetX = t.shadowOffsetX;
    ctx.shadowOffsetY = t.shadowOffsetY;
  }

  let fillStyle: string | CanvasGradient = t.color;
  if (t.useGradient) {
    const grad = ctx.createLinearGradient(-maxW / 2, -totalH / 2, maxW / 2, totalH / 2);
    grad.addColorStop(0, t.color);
    grad.addColorStop(1, t.gradientColor2 || '#19D3B0');
    fillStyle = grad;
  }

  lines.forEach((line, idx) => {
    const y = -totalH / 2 + lineH * (idx + 0.5);
    if (t.strokeWidth > 0) {
      ctx.lineWidth = t.strokeWidth * 2;
      ctx.strokeStyle = t.strokeColor || '#000000';
      ctx.lineJoin = 'round';
      ctx.strokeText(line, anchorX, y);
    }
    ctx.fillStyle = fillStyle;
    ctx.fillText(line, anchorX, y);

    if (t.underline) {
      const lw = widths[idx];
      const startX =
        t.align === 'left' ? -maxW / 2 : t.align === 'right' ? maxW / 2 - lw : -lw / 2;
      ctx.beginPath();
      ctx.strokeStyle = t.color;
      ctx.lineWidth = Math.max(2, t.fontSize * 0.06);
      ctx.moveTo(startX, y + t.fontSize * 0.48);
      ctx.lineTo(startX + lw, y + t.fontSize * 0.48);
      ctx.stroke();
    }
  });

  ctx.restore();
}

function drawStrokes(ctx: CanvasRenderingContext2D, layer: Layer) {
  const strokes = layer.strokes;
  if (!strokes || strokes.length === 0) return;
  const hw = layer.width / 2;
  const hh = layer.height / 2;

  ctx.save();
  for (const s of strokes) {
    if (s.points.length === 0) continue;
    ctx.save();
    ctx.globalAlpha = s.mode === 'highlighter' ? Math.min(0.45, s.opacity) : s.opacity;
    ctx.globalCompositeOperation = s.mode === 'eraser' ? 'destination-out' : 'source-over';
    ctx.strokeStyle = s.color;
    ctx.lineWidth = s.size;
    ctx.lineCap = 'round';
    ctx.lineJoin = 'round';
    ctx.beginPath();
    ctx.moveTo(s.points[0].x - hw, s.points[0].y - hh);
    for (let i = 1; i < s.points.length; i++) {
      ctx.lineTo(s.points[i].x - hw, s.points[i].y - hh);
    }
    if (s.points.length === 1) {
      ctx.lineTo(s.points[0].x - hw + 0.1, s.points[0].y - hh + 0.1);
    }
    ctx.stroke();
    ctx.restore();
  }
  ctx.restore();
}

async function renderSingleLayerContent(layer: Layer): Promise<HTMLCanvasElement> {
  const lw = Math.max(2, Math.round(layer.width));
  const lh = Math.max(2, Math.round(layer.height));
  const c = document.createElement('canvas');
  c.width = lw;
  c.height = lh;
  const ctx = c.getContext('2d')!;

  ctx.save();
  ctx.translate(lw / 2, lh / 2);

  if (layer.type === 'image' && layer.src) {
    const img = await loadImageCached(layer.src);
    if (img) ctx.drawImage(img, -lw / 2, -lh / 2, lw, lh);
  } else if (layer.type === 'vector' && layer.vector) {
    drawVector(ctx, layer.vector, lw, lh);
  } else if (layer.type === 'text' && layer.text) {
    drawStyledText(ctx, layer);
  } else if (layer.type === 'drawing') {
    drawStrokes(ctx, layer);
  }
  ctx.restore();

  // Apply Shape Mask if selected
  if (layer.shapeMask && layer.shapeMask !== 'none') {
    if (layer.shapeMask === 'fade-bottom') {
      ctx.save();
      ctx.globalCompositeOperation = 'destination-in';
      const grad = ctx.createLinearGradient(0, 0, 0, lh);
      grad.addColorStop(0, 'rgba(255,255,255,1)');
      grad.addColorStop(0.65, 'rgba(255,255,255,0.95)');
      grad.addColorStop(1, 'rgba(255,255,255,0)');
      ctx.fillStyle = grad;
      ctx.fillRect(0, 0, lw, lh);
      ctx.restore();
    } else {
      ctx.save();
      ctx.globalCompositeOperation = layer.maskInverted ? 'destination-out' : 'destination-in';
      ctx.translate(lw / 2, lh / 2);
      buildShapePath(ctx, layer.shapeMask, lw, lh);
      ctx.fillStyle = '#ffffff';
      ctx.fill();
      ctx.restore();
    }
  }

  // Apply painted brush mask if present
  if (layer.maskDataUrl) {
    const maskImg = await loadImageCached(layer.maskDataUrl);
    if (maskImg) {
      ctx.save();
      ctx.globalCompositeOperation = layer.maskInverted ? 'destination-out' : 'destination-in';
      ctx.drawImage(maskImg, 0, 0, lw, lh);
      ctx.restore();
    }
  }

  return c;
}

export async function renderProjectToCanvas(
  project: StudioProject,
  targetCanvas: HTMLCanvasElement,
  options?: { skipAdjustments?: boolean; skipWatermark?: boolean; maxDim?: number }
): Promise<void> {
  const scale =
    options?.maxDim && Math.max(project.width, project.height) > options.maxDim
      ? options.maxDim / Math.max(project.width, project.height)
      : 1;
  const W = Math.max(2, Math.round(project.width * scale));
  const H = Math.max(2, Math.round(project.height * scale));
  if (targetCanvas.width !== W) targetCanvas.width = W;
  if (targetCanvas.height !== H) targetCanvas.height = H;

  const ctx = targetCanvas.getContext('2d');
  if (!ctx) return;

  ctx.clearRect(0, 0, W, H);
  ctx.save();
  ctx.scale(scale, scale);

  if (!project.transparentBg) {
    ctx.fillStyle = project.backgroundColor || '#141720';
    ctx.fillRect(0, 0, project.width, project.height);
  }

  // Apply global canvas rotation/flip transform
  ctx.save();
  ctx.translate(project.width / 2, project.height / 2);
  ctx.rotate((project.canvasRotation * Math.PI) / 180);
  ctx.scale(project.canvasFlipX ? -1 : 1, project.canvasFlipY ? -1 : 1);
  ctx.translate(-project.width / 2, -project.height / 2);

  const hiddenGroups = new Set(
    project.layers.filter((l) => l.type === 'group' && !l.visible).map((l) => l.id)
  );
  const groupOpacity = new Map<string, number>(
    project.layers.filter((l) => l.type === 'group').map((l) => [l.id, l.opacity])
  );

  for (const layer of project.layers) {
    if (layer.type === 'group') continue;
    if (!layer.visible) continue;
    if (layer.groupId && hiddenGroups.has(layer.groupId)) continue;

    const layerCanvas = await renderSingleLayerContent(layer);
    const parentOp = layer.groupId ? (groupOpacity.get(layer.groupId) ?? 1) : 1;

    ctx.save();
    ctx.globalAlpha = layer.opacity * parentOp;
    ctx.globalCompositeOperation = layer.blendMode || 'source-over';
    ctx.translate(layer.x, layer.y);
    ctx.rotate((layer.rotation * Math.PI) / 180);
    ctx.scale(layer.flipX ? -1 : 1, layer.flipY ? -1 : 1);
    ctx.drawImage(layerCanvas, -layer.width / 2, -layer.height / 2, layer.width, layer.height);
    ctx.restore();
  }

  ctx.restore();
  ctx.restore();

  // Global Photo Adjustments & Filters
  if (!options?.skipAdjustments && !isAdjustmentsNeutral(project.adjustments)) {
    applyAdjustmentsToCanvas(ctx, W, H, project.adjustments);
  }

  // Selective Area Mask Adjustments
  const sm = project.selectionMask;
  if (!options?.skipAdjustments && sm?.enabled) {
    const tmp = document.createElement('canvas');
    tmp.width = W;
    tmp.height = H;
    const tctx = tmp.getContext('2d')!;
    tctx.drawImage(targetCanvas, 0, 0);

    const sa = sm.adjustments;
    applyAdjustmentsToCanvas(tctx, W, H, {
      ...DEFAULT_ADJUSTMENTS,
      brightness: sa.brightness,
      contrast: sa.contrast,
      saturation: sa.saturation - sa.grayscale,
      hue: sa.hue,
      exposure: sa.exposure,
      blur: sa.blur,
    });

    ctx.save();
    ctx.beginPath();
    if (sm.invert) {
      ctx.rect(0, 0, W, H);
    }
    const sx = sm.x * scale;
    const sy = sm.y * scale;
    const sw = sm.w * scale;
    const sh = sm.h * scale;
    if (sm.mode === 'ellipse') {
      ctx.ellipse(sx + sw / 2, sy + sh / 2, Math.abs(sw) / 2, Math.abs(sh) / 2, 0, 0, Math.PI * 2);
    } else if (sm.mode === 'lasso' && sm.points && sm.points.length > 2) {
      ctx.moveTo(sm.points[0].x * scale, sm.points[0].y * scale);
      for (let i = 1; i < sm.points.length; i++) {
        ctx.lineTo(sm.points[i].x * scale, sm.points[i].y * scale);
      }
      ctx.closePath();
    } else {
      ctx.rect(sx, sy, sw, sh);
    }
    ctx.clip(sm.invert ? 'evenodd' : 'nonzero');
    ctx.drawImage(tmp, 0, 0);
    ctx.restore();
  }

  // Watermark overlay
  const wm = project.watermark;
  if (!options?.skipWatermark && wm?.enabled && wm.text.trim()) {
    ctx.save();
    ctx.scale(scale, scale);
    ctx.globalAlpha = wm.opacity;
    ctx.fillStyle = wm.color;
    ctx.font = `700 ${wm.size}px "Plus Jakarta Sans", Arial, sans-serif`;
    ctx.textAlign = 'center';
    ctx.textBaseline = 'middle';

    if (wm.tiled) {
      const stepX = Math.max(200, wm.text.length * wm.size * 0.85);
      const stepY = Math.max(140, wm.size * 4.5);
      for (let y = -project.height; y < project.height * 2; y += stepY) {
        for (let x = -project.width; x < project.width * 2; x += stepX) {
          ctx.save();
          ctx.translate(x, y);
          ctx.rotate((wm.angle * Math.PI) / 180);
          ctx.fillText(wm.text, 0, 0);
          ctx.restore();
        }
      }
    } else {
      const pad = 42;
      let wx = project.width / 2;
      let wy = project.height / 2;
      if (wm.position === 'bottom-right') {
        wx = project.width - pad;
        wy = project.height - pad;
        ctx.textAlign = 'right';
      } else if (wm.position === 'bottom-left') {
        wx = pad;
        wy = project.height - pad;
        ctx.textAlign = 'left';
      } else if (wm.position === 'top-right') {
        wx = project.width - pad;
        wy = pad;
        ctx.textAlign = 'right';
      } else if (wm.position === 'top-left') {
        wx = pad;
        wy = pad;
        ctx.textAlign = 'left';
      }
      ctx.save();
      ctx.translate(wx, wy);
      ctx.rotate((wm.angle * Math.PI) / 180);
      ctx.shadowColor = 'rgba(0,0,0,0.5)';
      ctx.shadowBlur = 8;
      ctx.fillText(wm.text, 0, 0);
      ctx.restore();
    }
    ctx.restore();
  }
}

export async function generateThumbnail(project: StudioProject): Promise<string> {
  const c = document.createElement('canvas');
  await renderProjectToCanvas(project, c, { maxDim: 320 });
  return c.toDataURL('image/jpeg', 0.72);
}

export function measureTextLayerBox(layer: Layer): { w: number; h: number } {
  const t = layer.text;
  if (!t) return { w: 200, h: 60 };
  const c = document.createElement('canvas');
  const ctx = c.getContext('2d')!;
  const styleParts = [
    t.italic ? 'italic' : '',
    t.fontWeight === '900' ? '900' : t.fontWeight === 'bold' ? '700' : '400',
    `${t.fontSize}px`,
    `"${t.fontFamily}", sans-serif`,
  ].filter(Boolean);
  ctx.font = styleParts.join(' ');
  const lines = (t.text || 'Text').split('\n');
  const maxW = Math.max(40, ...lines.map((l) => ctx.measureText(l).width));
  const totalH = lines.length * t.fontSize * (t.lineHeight || 1.2);
  const pad = t.bgEnabled ? (t.bgPadding || 14) * 2 : 16;
  return { w: Math.round(maxW + pad + 16), h: Math.round(totalH + pad) };
}
