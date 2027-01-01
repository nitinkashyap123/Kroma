import React from 'react';
import { HistogramData } from '../utils/imageEngine';

interface HistogramProps {
  data: HistogramData | null;
}

export const Histogram: React.FC<HistogramProps> = ({ data }) => {
  if (!data) return null;
  const bins = data.l.length;
  const maxVal = Math.max(1, ...data.r, ...data.g, ...data.b, ...data.l);

  const toPath = (arr: number[]) => {
    const w = 240;
    const h = 64;
    const pts = arr.map((v, i) => {
      const x = (i / (bins - 1)) * w;
      const y = h - (v / maxVal) * (h - 4);
      return `${x.toFixed(1)},${y.toFixed(1)}`;
    });
    return `M0,${h} L${pts.join(' L')} L${w},${h} Z`;
  };

  return (
    <div className="bg-studio-bg/60 rounded-xl p-2.5 border border-studio-border">
      <div className="flex items-center justify-between mb-1.5">
        <span className="text-[10px] font-bold uppercase tracking-wider text-studio-muted">
          Live RGB Histogram
        </span>
        <span className="text-[10px] font-mono text-studio-muted">
          Lum {Math.round(data.avgLum)}
        </span>
      </div>
      <svg viewBox="0 0 240 64" className="w-full h-14 overflow-visible">
        <path d={toPath(data.r)} fill="rgba(255,93,58,0.28)" stroke="rgba(255,93,58,0.8)" strokeWidth="0.9" />
        <path d={toPath(data.g)} fill="rgba(25,211,176,0.22)" stroke="rgba(25,211,176,0.75)" strokeWidth="0.9" />
        <path d={toPath(data.b)} fill="rgba(59,130,246,0.24)" stroke="rgba(59,130,246,0.8)" strokeWidth="0.9" />
        <path d={toPath(data.l)} fill="rgba(255,255,255,0.12)" stroke="rgba(255,255,255,0.45)" strokeWidth="0.8" />
      </svg>
      <div className="grid grid-cols-3 gap-1 mt-1.5 text-[10px] font-mono text-studio-muted">
        <div>Sat: {Math.round(data.avgSat * 100)}%</div>
        <div className="text-center">σ: {Math.round(data.contrastSpread)}</div>
        <div className="text-right">
          {data.warmth > 8 ? 'Warm' : data.warmth < -8 ? 'Cool' : 'Neutral'}
        </div>
      </div>
    </div>
  );
};
