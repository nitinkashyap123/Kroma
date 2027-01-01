import React, { useRef, useState } from 'react';
import { Archive, Download, ImagePlus, Palette, Trash2, Upload } from 'lucide-react';
import { PHOTO_FILTERS } from '../data/filters';
import { DEFAULT_ADJUSTMENTS } from '../types/studio';
import { applyAdjustmentsToCanvas } from '../utils/imageEngine';
import { triggerDownload } from '../utils/fileSystem';
import { formatBytes } from '../utils/id';
import { createZipBlob } from '../utils/zip';

interface BatchAndToolsProps {
  onShowToast: (msg: string) => void;
  onCreateGradientProject: (dataUrl: string, name: string, w: number, h: number) => void;
}

interface BatchItem {
  id: string;
  file: File;
  preview: string;
  width: number;
  height: number;
}

export const BatchAndTools: React.FC<BatchAndToolsProps> = ({
  onShowToast,
  onCreateGradientProject,
}) => {
  const [items, setItems] = useState<BatchItem[]>([]);
  const [filterId, setFilterId] = useState('vivid');
  const [maxWidth, setMaxWidth] = useState(1280);
  const [format, setFormat] = useState<'image/webp' | 'image/jpeg' | 'image/png'>('image/webp');
  const [quality, setQuality] = useState(0.88);
  const [watermarkText, setWatermarkText] = useState('');
  const [processing, setProcessing] = useState(false);

  // Gradient Studio state
  const [gColor1, setGColor1] = useState('#FF5D3A');
  const [gColor2, setGColor2] = useState('#FF9B26');
  const [gColor3, setGColor3] = useState('#19D3B0');
  const [gAngle, setGAngle] = useState(135);
  const [gSize, setGSize] = useState<'1080x1080' | '1920x1080' | '1080x1920'>('1080x1080');

  const inputRef = useRef<HTMLInputElement>(null);

  const addFiles = (files: FileList | File[]) => {
    Array.from(files)
      .filter((f) => f.type.startsWith('image/'))
      .forEach((file) => {
        const reader = new FileReader();
        reader.onload = () => {
          const src = String(reader.result);
          const img = new Image();
          img.onload = () => {
            setItems((prev) => [
              ...prev,
              {
                id: `${Date.now()}_${Math.random()}`,
                file,
                preview: src,
                width: img.naturalWidth,
                height: img.naturalHeight,
              },
            ]);
          };
          img.src = src;
        };
        reader.readAsDataURL(file);
      });
  };

  const processBatchZip = async () => {
    if (items.length === 0) return;
    setProcessing(true);
    try {
      const ext = format === 'image/png' ? 'png' : format === 'image/webp' ? 'webp' : 'jpg';
      const zipEntries: { name: string; data: Uint8Array }[] = [];

      for (const item of items) {
        const img = new Image();
        await new Promise<void>((res, rej) => {
          img.onload = () => res();
          img.onerror = () => rej(new Error('Image load error'));
          img.src = item.preview;
        });
        const scale = img.naturalWidth > maxWidth ? maxWidth / img.naturalWidth : 1;
        const c = document.createElement('canvas');
        c.width = Math.max(1, Math.round(img.naturalWidth * scale));
        c.height = Math.max(1, Math.round(img.naturalHeight * scale));
        const ctx = c.getContext('2d')!;
        ctx.drawImage(img, 0, 0, c.width, c.height);

        if (filterId !== 'none') {
          applyAdjustmentsToCanvas(ctx, c.width, c.height, {
            ...DEFAULT_ADJUSTMENTS,
            filterId,
            filterIntensity: 100,
          });
        }

        if (watermarkText.trim()) {
          ctx.save();
          ctx.font = `700 ${Math.max(16, Math.round(c.width * 0.03))}px "Plus Jakarta Sans", Arial, sans-serif`;
          ctx.fillStyle = 'rgba(255,255,255,0.55)';
          ctx.textAlign = 'right';
          ctx.textBaseline = 'bottom';
          ctx.shadowColor = 'rgba(0,0,0,0.45)';
          ctx.shadowBlur = 6;
          ctx.fillText(watermarkText.trim(), c.width - 24, c.height - 20);
          ctx.restore();
        }

        const blob = await new Promise<Blob | null>((res) =>
          c.toBlob((b) => res(b), format, format === 'image/png' ? undefined : quality)
        );
        if (blob) {
          const base = item.file.name.replace(/\.[^.]+$/, '');
          zipEntries.push({
            name: `${base}.${ext}`,
            data: new Uint8Array(await blob.arrayBuffer()),
          });
        }
      }

      const zipBlob = createZipBlob(zipEntries);
      triggerDownload(zipBlob, `kroma-batch-${zipEntries.length}.zip`);
      onShowToast(`Exported ${zipEntries.length} images as local ZIP (${formatBytes(zipBlob.size)})!`);
    } catch (err) {
      onShowToast(`Batch failed: ${(err as Error).message}`);
    }
    setProcessing(false);
  };

  const openGradientInEditor = () => {
    const [wStr, hStr] = gSize.split('x');
    const w = Number(wStr);
    const h = Number(hStr);
    const c = document.createElement('canvas');
    c.width = w;
    c.height = h;
    const ctx = c.getContext('2d')!;
    const rad = ((gAngle - 90) * Math.PI) / 180;
    const len = Math.max(w, h) * 0.7;
    const grad = ctx.createLinearGradient(
      w / 2 - Math.cos(rad) * len,
      h / 2 - Math.sin(rad) * len,
      w / 2 + Math.cos(rad) * len,
      h / 2 + Math.sin(rad) * len
    );
    grad.addColorStop(0, gColor1);
    grad.addColorStop(0.5, gColor2);
    grad.addColorStop(1, gColor3);
    ctx.fillStyle = grad;
    ctx.fillRect(0, 0, w, h);
    onCreateGradientProject(c.toDataURL('image/png'), `Gradient ${gSize}`, w, h);
  };

  const cssGrad = `linear-gradient(${gAngle}deg, ${gColor1}, ${gColor2}, ${gColor3})`;

  return (
    <div className="flex-1 overflow-y-auto bg-studio-bg p-6 sm:p-8">
      <div className="max-w-6xl mx-auto space-y-8">
        {/* Batch Photo Processor */}
        <section className="rounded-3xl bg-studio-panel border border-studio-border p-6 space-y-5">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <h1 className="text-2xl font-extrabold flex items-center gap-2">
                <Archive className="w-6 h-6 text-studio-accent" />
                Batch Photo Processor &amp; ZIP Exporter
              </h1>
              <p className="text-sm text-studio-muted mt-1">
                Convert, resize, filter &amp; watermark multiple photos locally and download a single ZIP file.
              </p>
            </div>
            <button
              onClick={() => inputRef.current?.click()}
              className="studio-btn-primary px-4 py-2.5 rounded-xl text-xs flex items-center gap-2"
            >
              <Upload className="w-4 h-4" /> Add Photos
            </button>
            <input
              ref={inputRef}
              type="file"
              accept="image/*"
              multiple
              className="hidden"
              onChange={(e) => {
                if (e.target.files) addFiles(e.target.files);
                e.target.value = '';
              }}
            />
          </div>

          <div className="grid grid-cols-2 md:grid-cols-5 gap-3 text-xs">
            <div>
              <label className="text-studio-muted font-semibold block mb-1">Filter</label>
              <select
                value={filterId}
                onChange={(e) => setFilterId(e.target.value)}
                className="w-full bg-studio-bg border border-studio-border rounded-xl px-2.5 py-2"
              >
                {PHOTO_FILTERS.map((f) => (
                  <option key={f.id} value={f.id}>
                    {f.name}
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label className="text-studio-muted font-semibold block mb-1">Max Width (px)</label>
              <input
                type="number"
                value={maxWidth}
                onChange={(e) => setMaxWidth(Math.max(100, Number(e.target.value)))}
                className="w-full bg-studio-bg border border-studio-border rounded-xl px-2.5 py-2 font-mono"
              />
            </div>
            <div>
              <label className="text-studio-muted font-semibold block mb-1">Format</label>
              <select
                value={format}
                onChange={(e) => setFormat(e.target.value as typeof format)}
                className="w-full bg-studio-bg border border-studio-border rounded-xl px-2.5 py-2"
              >
                <option value="image/webp">WebP</option>
                <option value="image/jpeg">JPEG</option>
                <option value="image/png">PNG</option>
              </select>
            </div>
            <div>
              <label className="text-studio-muted font-semibold block mb-1">
                Quality ({Math.round(quality * 100)}%)
              </label>
              <input
                type="range"
                min={0.3}
                max={1}
                step={0.05}
                value={quality}
                onChange={(e) => setQuality(Number(e.target.value))}
                className="studio-slider mt-2.5"
              />
            </div>
            <div>
              <label className="text-studio-muted font-semibold block mb-1">Watermark (optional)</label>
              <input
                value={watermarkText}
                onChange={(e) => setWatermarkText(e.target.value)}
                placeholder="© Brand"
                className="w-full bg-studio-bg border border-studio-border rounded-xl px-2.5 py-2"
              />
            </div>
          </div>

          <div
            onDragOver={(e) => e.preventDefault()}
            onDrop={(e) => {
              e.preventDefault();
              if (e.dataTransfer.files?.length) addFiles(e.dataTransfer.files);
            }}
            className="min-h-[150px] rounded-2xl border-2 border-dashed border-studio-border p-4 bg-studio-bg/50"
          >
            {items.length === 0 ? (
              <div className="h-32 flex flex-col items-center justify-center text-studio-muted text-xs gap-2">
                <ImagePlus className="w-7 h-7 opacity-60" />
                Drag &amp; drop multiple images here to batch process offline
              </div>
            ) : (
              <div className="grid grid-cols-2 sm:grid-cols-4 md:grid-cols-6 gap-2.5">
                {items.map((it) => (
                  <div
                    key={it.id}
                    className="relative rounded-xl overflow-hidden border border-studio-border bg-studio-panel group"
                  >
                    <img src={it.preview} alt="" className="w-full h-24 object-cover" />
                    <button
                      onClick={() => setItems((p) => p.filter((x) => x.id !== it.id))}
                      className="absolute top-1 right-1 p-1 rounded-full bg-black/70 text-white opacity-0 group-hover:opacity-100 transition"
                    >
                      <Trash2 className="w-3 h-3" />
                    </button>
                    <div className="p-1.5 text-[10px] truncate">{it.file.name}</div>
                  </div>
                ))}
              </div>
            )}
          </div>

          <div className="flex flex-wrap items-center justify-between gap-2">
            <span className="text-xs text-studio-muted">
              {items.length} photo{items.length === 1 ? '' : 's'} queued • zero server upload
            </span>
            <div className="flex gap-2">
              {items.length > 0 && (
                <button
                  onClick={() => setItems([])}
                  className="px-4 py-2 rounded-xl bg-studio-card border border-studio-border text-xs font-semibold"
                >
                  Clear All
                </button>
              )}
              <button
                onClick={processBatchZip}
                disabled={processing || items.length === 0}
                className="studio-btn-primary px-5 py-2 rounded-xl text-xs flex items-center gap-2 disabled:opacity-40"
              >
                <Download className="w-4 h-4" />
                {processing ? 'Processing Batch…' : 'Process & Download ZIP'}
              </button>
            </div>
          </div>
        </section>

        {/* Custom Gradient Backdrop Generator (Extra Feature!) */}
        <section className="rounded-3xl bg-studio-panel border border-studio-border p-6 grid grid-cols-1 md:grid-cols-2 gap-6 items-center">
          <div className="space-y-4">
            <div>
              <h2 className="text-xl font-extrabold flex items-center gap-2">
                <Palette className="w-5 h-5 text-studio-offline" />
                Gradient Studio Generator
              </h2>
              <p className="text-xs text-studio-muted mt-1">
                Design crisp mesh-style linear gradient backdrops and send directly to Photo Studio or copy CSS.
              </p>
            </div>

            <div className="flex items-center gap-3">
              {[
                { val: gColor1, set: setGColor1 },
                { val: gColor2, set: setGColor2 },
                { val: gColor3, set: setGColor3 },
              ].map((c, i) => (
                <label key={i} className="flex items-center gap-2 text-xs font-mono">
                  <input
                    type="color"
                    value={c.val}
                    onChange={(e) => c.set(e.target.value)}
                    className="w-9 h-9 rounded-xl cursor-pointer border border-studio-border bg-transparent"
                  />
                  {c.val}
                </label>
              ))}
            </div>

            <div>
              <div className="flex justify-between text-xs mb-1">
                <span className="text-studio-muted font-semibold">Angle</span>
                <span className="font-mono">{gAngle}°</span>
              </div>
              <input
                type="range"
                min={0}
                max={360}
                value={gAngle}
                onChange={(e) => setGAngle(Number(e.target.value))}
                className="studio-slider"
              />
            </div>

            <div className="flex gap-2">
              {(['1080x1080', '1920x1080', '1080x1920'] as const).map((sz) => (
                <button
                  key={sz}
                  onClick={() => setGSize(sz)}
                  className={`px-3 py-1.5 rounded-xl border text-xs font-mono ${
                    gSize === sz
                      ? 'bg-studio-accent/20 border-studio-accent'
                      : 'bg-studio-bg border-studio-border text-studio-muted'
                  }`}
                >
                  {sz}
                </button>
              ))}
            </div>

            <div className="flex gap-2">
              <button
                onClick={openGradientInEditor}
                className="studio-btn-primary px-4 py-2 rounded-xl text-xs"
              >
                Open in Photo Studio →
              </button>
              <button
                onClick={() => {
                  navigator.clipboard?.writeText(`background: ${cssGrad};`).catch(() => {});
                  onShowToast('Copied CSS gradient!');
                }}
                className="px-4 py-2 rounded-xl bg-studio-card border border-studio-border text-xs font-semibold"
              >
                Copy CSS
              </button>
            </div>
          </div>

          <div
            className="h-56 rounded-2xl border border-studio-border shadow-xl flex items-end p-4"
            style={{ background: cssGrad }}
          >
            <span className="text-[11px] font-mono bg-black/55 text-white px-2.5 py-1 rounded-full">
              {cssGrad}
            </span>
          </div>
        </section>
      </div>
    </div>
  );
};
