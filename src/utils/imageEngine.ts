import { PHOTO_FILTERS } from '../data/filters';
import { Adjustments, SmartSuggestionItem } from '../types/studio';
import { clamp } from './id';

export function mergeFilterAdjustments(adj: Adjustments): Adjustments {
  const preset = PHOTO_FILTERS.find((f) => f.id === adj.filterId);
  if (!preset || preset.id === 'none' || adj.filterIntensity <= 0) return adj;
  const k = adj.filterIntensity / 100;
  const out = { ...adj };
  for (const key of Object.keys(preset.adjust) as (keyof Adjustments)[]) {
    if (key === 'filterId' || key === 'filterIntensity') continue;
    const baseVal = Number(out[key] ?? 0);
    const delta = Number(preset.adjust[key] ?? 0) * k;
    (out as Record<string, unknown>)[key] = baseVal + delta;
  }
  return out;
}

export function isAdjustmentsNeutral(adj: Adjustments): boolean {
  const eff = mergeFilterAdjustments(adj);
  return (
    eff.brightness === 0 &&
    eff.contrast === 0 &&
    eff.saturation === 0 &&
    eff.hue === 0 &&
    eff.exposure === 0 &&
    eff.highlights === 0 &&
    eff.shadows === 0 &&
    eff.temperature === 0 &&
    eff.tint === 0 &&
    eff.vibrance === 0 &&
    eff.blur === 0 &&
    eff.sharpen === 0 &&
    eff.fade === 0 &&
    eff.vignette === 0 &&
    eff.grain === 0
  );
}

function rgbToHsl(r: number, g: number, b: number): [number, number, number] {
  const rn = r / 255;
  const gn = g / 255;
  const bn = b / 255;
  const max = Math.max(rn, gn, bn);
  const min = Math.min(rn, gn, bn);
  let h = 0;
  let s = 0;
  const l = (max + min) / 2;
  if (max !== min) {
    const d = max - min;
    s = l > 0.5 ? d / (2 - max - min) : d / (max + min);
    switch (max) {
      case rn:
        h = (gn - bn) / d + (gn < bn ? 6 : 0);
        break;
      case gn:
        h = (bn - rn) / d + 2;
        break;
      case bn:
        h = (rn - gn) / d + 4;
        break;
    }
    h /= 6;
  }
  return [h, s, l];
}

function hueRotateMatrix(deg: number): number[] {
  const rad = (deg * Math.PI) / 180;
  const c = Math.cos(rad);
  const s = Math.sin(rad);
  return [
    0.213 + c * 0.787 - s * 0.213,
    0.715 - c * 0.715 - s * 0.715,
    0.072 - c * 0.072 + s * 0.928,
    0.213 - c * 0.213 + s * 0.143,
    0.715 + c * 0.285 + s * 0.14,
    0.072 - c * 0.072 - s * 0.283,
    0.213 - c * 0.213 - s * 0.787,
    0.715 - c * 0.715 + s * 0.715,
    0.072 + c * 0.928 + s * 0.072,
  ];
}

export function applyAdjustmentsToCanvas(
  ctx: CanvasRenderingContext2D,
  width: number,
  height: number,
  rawAdj: Adjustments
): void {
  const adj = mergeFilterAdjustments(rawAdj);
  if (isAdjustmentsNeutral(rawAdj)) return;

  // Blur pass first via offscreen copy if requested
  if (adj.blur > 0.2) {
    const tmp = document.createElement('canvas');
    tmp.width = width;
    tmp.height = height;
    const tctx = tmp.getContext('2d');
    if (tctx) {
      tctx.drawImage(ctx.canvas, 0, 0);
      ctx.clearRect(0, 0, width, height);
      ctx.save();
      ctx.filter = `blur(${adj.blur.toFixed(1)}px)`;
      ctx.drawImage(tmp, 0, 0);
      ctx.restore();
    }
  }

  const needsPixelPass =
    adj.brightness !== 0 ||
    adj.contrast !== 0 ||
    adj.saturation !== 0 ||
    adj.hue !== 0 ||
    adj.exposure !== 0 ||
    adj.highlights !== 0 ||
    adj.shadows !== 0 ||
    adj.temperature !== 0 ||
    adj.tint !== 0 ||
    adj.vibrance !== 0 ||
    adj.fade !== 0 ||
    adj.grain !== 0 ||
    adj.sharpen > 0;

  if (needsPixelPass) {
    const imgData = ctx.getImageData(0, 0, width, height);
    const data = imgData.data;

    const bright = adj.brightness * 1.4;
    const expMul = Math.pow(2, adj.exposure / 55);
    const cVal = clamp(adj.contrast, -100, 100);
    const contrastFactor = (259 * (cVal * 1.2 + 255)) / (255 * (259 - cVal * 1.2));
    const satMul = clamp(1 + adj.saturation / 100, 0, 3);
    const vib = adj.vibrance / 100;
    const hi = adj.highlights / 100;
    const sh = adj.shadows / 100;
    const tempR = adj.temperature * 0.65;
    const tempB = -adj.temperature * 0.65;
    const tintG = -adj.tint * 0.55;
    const tintRB = adj.tint * 0.3;
    const fadeAmt = clamp(adj.fade / 100, 0, 1);
    const grainAmt = clamp(adj.grain / 100, 0, 1) * 34;
    const useHue = Math.abs(adj.hue) > 0.5;
    const hm = useHue ? hueRotateMatrix(adj.hue) : null;

    for (let i = 0; i < data.length; i += 4) {
      if (data[i + 3] === 0) continue;

      let r = data[i] * expMul + bright + tempR + tintRB;
      let g = data[i + 1] * expMul + bright + tintG;
      let b = data[i + 2] * expMul + bright + tempB + tintRB;

      // Highlights & Shadows weighted by luminance
      if (hi !== 0 || sh !== 0) {
        const lum = clamp((0.299 * r + 0.587 * g + 0.114 * b) / 255, 0, 1);
        const hiW = Math.pow(lum, 2.2);
        const shW = Math.pow(1 - lum, 2.2);
        const delta = hi * 70 * hiW + sh * 70 * shW;
        r += delta;
        g += delta;
        b += delta;
      }

      // Contrast
      if (cVal !== 0) {
        r = contrastFactor * (r - 128) + 128;
        g = contrastFactor * (g - 128) + 128;
        b = contrastFactor * (b - 128) + 128;
      }

      // Hue rotation
      if (hm) {
        const nr = r * hm[0] + g * hm[1] + b * hm[2];
        const ng = r * hm[3] + g * hm[4] + b * hm[5];
        const nb = r * hm[6] + g * hm[7] + b * hm[8];
        r = nr;
        g = ng;
        b = nb;
      }

      // Saturation & Vibrance
      if (satMul !== 1 || vib !== 0) {
        const gray = 0.299 * r + 0.587 * g + 0.114 * b;
        const maxC = Math.max(r, g, b);
        const minC = Math.min(r, g, b);
        const curSat = maxC > 0 ? (maxC - minC) / 255 : 0;
        const vibBoost = vib * (1 - curSat);
        const totalSat = Math.max(0, satMul + vibBoost);
        r = gray + (r - gray) * totalSat;
        g = gray + (g - gray) * totalSat;
        b = gray + (b - gray) * totalSat;
      }

      // Matte fade (lift blacks slightly)
      if (fadeAmt > 0) {
        const floor = 44 * fadeAmt;
        const ceil = 255 - 18 * fadeAmt;
        r = floor + (r / 255) * (ceil - floor);
        g = floor + (g / 255) * (ceil - floor);
        b = floor + (b / 255) * (ceil - floor);
      }

      // Film grain
      if (grainAmt > 0) {
        const n = (Math.random() - 0.5) * grainAmt;
        r += n;
        g += n;
        b += n;
      }

      data[i] = clamp(r, 0, 255);
      data[i + 1] = clamp(g, 0, 255);
      data[i + 2] = clamp(b, 0, 255);
    }

    // Fast unsharp-mask sharpen convolution
    if (adj.sharpen > 1) {
      const amount = (adj.sharpen / 100) * 0.75;
      const src = new Uint8ClampedArray(data);
      const stride = width * 4;
      for (let y = 1; y < height - 1; y++) {
        for (let x = 1; x < width - 1; x++) {
          const idx = (y * width + x) * 4;
          if (src[idx + 3] === 0) continue;
          for (let ch = 0; ch < 3; ch++) {
            const center = src[idx + ch];
            const blur =
              (src[idx + ch - 4] +
                src[idx + ch + 4] +
                src[idx + ch - stride] +
                src[idx + ch + stride]) *
              0.25;
            data[idx + ch] = clamp(center + (center - blur) * amount * 3, 0, 255);
          }
        }
      }
    }

    ctx.putImageData(imgData, 0, 0);
  }

  // Vignette overlay
  if (adj.vignette > 0) {
    const k = clamp(adj.vignette / 100, 0, 1);
    const cx = width / 2;
    const cy = height / 2;
    const outerR = Math.hypot(cx, cy);
    const grad = ctx.createRadialGradient(cx, cy, outerR * 0.32, cx, cy, outerR);
    grad.addColorStop(0, 'rgba(0,0,0,0)');
    grad.addColorStop(1, `rgba(0,0,0,${(k * 0.78).toFixed(3)})`);
    ctx.save();
    ctx.fillStyle = grad;
    ctx.fillRect(0, 0, width, height);
    ctx.restore();
  }
}

export interface HistogramData {
  r: number[];
  g: number[];
  b: number[];
  l: number[];
  avgLum: number;
  contrastSpread: number;
  avgSat: number;
  warmth: number;
}

export function computeHistogram(canvas: HTMLCanvasElement): HistogramData {
  const bins = 64;
  const r = new Array<number>(bins).fill(0);
  const g = new Array<number>(bins).fill(0);
  const b = new Array<number>(bins).fill(0);
  const l = new Array<number>(bins).fill(0);

  const sampleW = 160;
  const sampleH = Math.max(1, Math.round((canvas.height / Math.max(1, canvas.width)) * sampleW));
  const tmp = document.createElement('canvas');
  tmp.width = sampleW;
  tmp.height = sampleH;
  const ctx = tmp.getContext('2d');
  if (!ctx) return { r, g, b, l, avgLum: 128, contrastSpread: 50, avgSat: 0.3, warmth: 0 };

  ctx.drawImage(canvas, 0, 0, sampleW, sampleH);
  const data = ctx.getImageData(0, 0, sampleW, sampleH).data;

  let count = 0;
  let lumSum = 0;
  let lumSqSum = 0;
  let satSum = 0;
  let rSum = 0;
  let bSum = 0;

  for (let i = 0; i < data.length; i += 4) {
    if (data[i + 3] < 20) continue;
    const rv = data[i];
    const gv = data[i + 1];
    const bv = data[i + 2];
    const lv = Math.round(0.299 * rv + 0.587 * gv + 0.114 * bv);

    r[Math.min(bins - 1, Math.floor((rv / 256) * bins))]++;
    g[Math.min(bins - 1, Math.floor((gv / 256) * bins))]++;
    b[Math.min(bins - 1, Math.floor((bv / 256) * bins))]++;
    l[Math.min(bins - 1, Math.floor((lv / 256) * bins))]++;

    lumSum += lv;
    lumSqSum += lv * lv;
    rSum += rv;
    bSum += bv;
    const [, s] = rgbToHsl(rv, gv, bv);
    satSum += s;
    count++;
  }

  if (count === 0) {
    return { r, g, b, l, avgLum: 128, contrastSpread: 50, avgSat: 0.3, warmth: 0 };
  }

  const avgLum = lumSum / count;
  const variance = Math.max(0, lumSqSum / count - avgLum * avgLum);
  const contrastSpread = Math.sqrt(variance);
  const avgSat = satSum / count;
  const warmth = (rSum - bSum) / count;

  return { r, g, b, l, avgLum, contrastSpread, avgSat, warmth };
}

export function extractColorPalette(canvas: HTMLCanvasElement, maxColors = 6): string[] {
  const sampleW = 80;
  const sampleH = Math.max(1, Math.round((canvas.height / Math.max(1, canvas.width)) * sampleW));
  const tmp = document.createElement('canvas');
  tmp.width = sampleW;
  tmp.height = sampleH;
  const ctx = tmp.getContext('2d');
  if (!ctx) return [];
  ctx.drawImage(canvas, 0, 0, sampleW, sampleH);
  const data = ctx.getImageData(0, 0, sampleW, sampleH).data;

  const buckets = new Map<string, { count: number; r: number; g: number; b: number }>();
  for (let i = 0; i < data.length; i += 4) {
    if (data[i + 3] < 120) continue;
    const rq = Math.round(data[i] / 32) * 32;
    const gq = Math.round(data[i + 1] / 32) * 32;
    const bq = Math.round(data[i + 2] / 32) * 32;
    const key = `${rq},${gq},${bq}`;
    const prev = buckets.get(key);
    if (prev) {
      prev.count++;
      prev.r += data[i];
      prev.g += data[i + 1];
      prev.b += data[i + 2];
    } else {
      buckets.set(key, { count: 1, r: data[i], g: data[i + 1], b: data[i + 2] });
    }
  }

  const sorted = [...buckets.values()]
    .sort((a, b) => b.count - a.count)
    .map((b) => ({
      r: Math.round(b.r / b.count),
      g: Math.round(b.g / b.count),
      b: Math.round(b.b / b.count),
    }));

  const picked: { r: number; g: number; b: number }[] = [];
  for (const c of sorted) {
    const tooClose = picked.some(
      (p) => Math.hypot(p.r - c.r, p.g - c.g, p.b - c.b) < 55
    );
    if (!tooClose) picked.push(c);
    if (picked.length >= maxColors) break;
  }

  return picked.map(
    (c) =>
      `#${c.r.toString(16).padStart(2, '0')}${c.g.toString(16).padStart(2, '0')}${c.b
        .toString(16)
        .padStart(2, '0')}`
  );
}

export function generateSmartSuggestions(
  canvas: HTMLCanvasElement,
  currentWidth: number,
  currentHeight: number
): SmartSuggestionItem[] {
  const hist = computeHistogram(canvas);
  const suggestions: SmartSuggestionItem[] = [];

  if (hist.avgLum < 92) {
    suggestions.push({
      id: 'sug-bright',
      title: 'Lift Underexposed Shadows',
      reason: `Average luminance is low (${Math.round(hist.avgLum)}/255). Lifting exposure and shadows reveals hidden detail.`,
      severity: 'enhance',
      patch: { exposure: 18, shadows: 28, brightness: 6 },
    });
  } else if (hist.avgLum > 182) {
    suggestions.push({
      id: 'sug-hi',
      title: 'Recover Bright Highlights',
      reason: `Average luminance is high (${Math.round(hist.avgLum)}/255). Pulling highlights restores crisp texture.`,
      severity: 'enhance',
      patch: { highlights: -32, exposure: -12, contrast: 10 },
    });
  }

  if (hist.contrastSpread < 44) {
    suggestions.push({
      id: 'sug-contrast',
      title: 'Boost Flat Contrast',
      reason: `Tonal spread is narrow (σ=${Math.round(hist.contrastSpread)}). Adding contrast & sharpen gives punch.`,
      severity: 'tip',
      patch: { contrast: 24, sharpen: 25, shadows: -8, highlights: 8 },
    });
  }

  if (hist.avgSat < 0.24) {
    suggestions.push({
      id: 'sug-sat',
      title: 'Add Natural Vibrance',
      reason: `Colours look muted (${Math.round(hist.avgSat * 100)}% avg saturation). Vibrance revives tones gently.`,
      severity: 'tip',
      patch: { vibrance: 32, saturation: 12 },
    });
  } else if (hist.avgSat > 0.65) {
    suggestions.push({
      id: 'sug-desat',
      title: 'Balance Over-Saturated Colours',
      reason: `Saturation is very high (${Math.round(hist.avgSat * 100)}%). Slightly easing saturation prevents clipping.`,
      severity: 'info',
      patch: { saturation: -18, fade: 8 },
    });
  }

  if (hist.warmth > 26) {
    suggestions.push({
      id: 'sug-cool',
      title: 'Neutralize Warm Color Cast',
      reason: `Red dominates blue by +${Math.round(hist.warmth)}. Cooling temperature restores neutral whites.`,
      severity: 'tip',
      patch: { temperature: -20 },
    });
  } else if (hist.warmth < -26) {
    suggestions.push({
      id: 'sug-warm',
      title: 'Warm Up Cool Cast',
      reason: `Blue dominates red by ${Math.round(hist.warmth)}. Adding warmth creates a more inviting tone.`,
      severity: 'tip',
      patch: { temperature: 22, tint: 4 },
    });
  }

  if (currentHeight > currentWidth) {
    suggestions.push({
      id: 'sug-portrait',
      title: 'Portrait Framing Finish',
      reason: 'Vertical aspect detected — a subtle vignette keeps focus centered on the subject.',
      severity: 'info',
      patch: { vignette: 24, sharpen: 18 },
    });
  } else {
    suggestions.push({
      id: 'sug-cine',
      title: 'Cinematic Polish',
      reason: 'Apply subtle Cine Teal grading with gentle matte fade and edge vignette.',
      severity: 'info',
      patch: { filterId: 'teal-orange', filterIntensity: 60, vignette: 20 },
    });
  }

  suggestions.push({
    id: 'sug-noir',
    title: 'Editorial Monochrome',
    reason: 'Classic high-contrast Noir B&W with light film grain for timeless storytelling.',
    severity: 'info',
    patch: { filterId: 'noir', filterIntensity: 85 },
  });

  return suggestions;
}
