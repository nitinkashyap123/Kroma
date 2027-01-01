import React, { useEffect, useState } from 'react';
import { Download, FileJson, FolderDown, X } from 'lucide-react';
import { StudioProject } from '../types/studio';
import { renderProjectToCanvas } from '../utils/canvasRenderer';
import { formatBytes } from '../utils/id';
import { triggerDownload } from '../utils/fileSystem';

interface ExportModalProps {
  open: boolean;
  onClose: () => void;
  project: StudioProject;
  onSaveToAutoFolder?: (blob: Blob, filename: string) => Promise<boolean>;
  autoFolderName?: string;
}

export const ExportModal: React.FC<ExportModalProps> = ({
  open,
  onClose,
  project,
  onSaveToAutoFolder,
  autoFolderName,
}) => {
  const [format, setFormat] = useState<'image/png' | 'image/jpeg' | 'image/webp'>('image/png');
  const [quality, setQuality] = useState(0.92);
  const [scale, setScale] = useState(1);
  const [filename, setFilename] = useState(project.name || 'kroma-export');
  const [transparentBg, setTransparentBg] = useState(project.transparentBg);
  const [estimatedSize, setEstimatedSize] = useState<number>(0);
  const [busy, setBusy] = useState(false);
  const [toast, setToast] = useState<string | null>(null);

  useEffect(() => {
    if (open) {
      setFilename(project.name.replace(/[^\w\- ]+/g, '').trim() || 'kroma-export');
      setTransparentBg(project.transparentBg);
    }
  }, [open, project.name, project.transparentBg]);

  useEffect(() => {
    if (!open) return;
    let cancelled = false;
    const estimate = async () => {
      const c = document.createElement('canvas');
      await renderProjectToCanvas(
        {
          ...project,
          width: Math.round(project.width * scale),
          height: Math.round(project.height * scale),
          transparentBg: format === 'image/jpeg' ? false : transparentBg,
          layers: project.layers.map((l) => ({
            ...l,
            x: l.x * scale,
            y: l.y * scale,
            width: l.width * scale,
            height: l.height * scale,
            text: l.text
              ? { ...l.text, fontSize: l.text.fontSize * scale, strokeWidth: l.text.strokeWidth * scale }
              : undefined,
          })),
        },
        c
      );
      c.toBlob(
        (blob) => {
          if (!cancelled && blob) setEstimatedSize(blob.size);
        },
        format,
        format === 'image/png' ? undefined : quality
      );
    };
    const timer = setTimeout(estimate, 160);
    return () => {
      cancelled = true;
      clearTimeout(timer);
    };
  }, [open, format, quality, scale, transparentBg, project]);

  if (!open) return null;

  const ext = format === 'image/png' ? 'png' : format === 'image/webp' ? 'webp' : 'jpg';
  const outName = `${filename || 'kroma-export'}.${ext}`;

  const renderBlob = async (): Promise<Blob | null> => {
    const c = document.createElement('canvas');
    await renderProjectToCanvas(
      {
        ...project,
        width: Math.round(project.width * scale),
        height: Math.round(project.height * scale),
        transparentBg: format === 'image/jpeg' ? false : transparentBg,
        layers: project.layers.map((l) => ({
          ...l,
          x: l.x * scale,
          y: l.y * scale,
          width: l.width * scale,
          height: l.height * scale,
          text: l.text
            ? {
                ...l.text,
                fontSize: l.text.fontSize * scale,
                strokeWidth: l.text.strokeWidth * scale,
              }
            : undefined,
        })),
      },
      c
    );
    return new Promise((res) =>
      c.toBlob((b) => res(b), format, format === 'image/png' ? undefined : quality)
    );
  };

  const handleDownload = async () => {
    setBusy(true);
    const blob = await renderBlob();
    if (blob) {
      triggerDownload(blob, outName);
      setToast(`Saved ${outName} (${formatBytes(blob.size)})`);
    }
    setBusy(false);
  };

  const handleSaveFolder = async () => {
    if (!onSaveToAutoFolder) return;
    setBusy(true);
    const blob = await renderBlob();
    if (blob) {
      const ok = await onSaveToAutoFolder(blob, outName);
      setToast(ok ? `Saved to local folder: ${outName}` : 'Folder permission unavailable — downloaded instead');
      if (!ok) triggerDownload(blob, outName);
    }
    setBusy(false);
  };

  const handleExportProjectJson = () => {
    const blob = new Blob([JSON.stringify(project, null, 2)], { type: 'application/json' });
    triggerDownload(blob, `${filename || 'kroma-project'}.kroma.json`);
    setToast('Exported editable .kroma.json project');
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/70 backdrop-blur-sm p-4">
      <div className="w-full max-w-md bg-studio-panel border border-studio-border rounded-2xl shadow-2xl overflow-hidden">
        <div className="flex items-center justify-between px-5 py-4 border-b border-studio-border">
          <div>
            <h2 className="text-base font-bold">Export Image Locally</h2>
            <p className="text-xs text-studio-muted">Zero upload — rendered directly on your device</p>
          </div>
          <button
            onClick={onClose}
            className="p-1.5 rounded-lg hover:bg-studio-hover text-studio-muted hover:text-studio-text"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="p-5 space-y-4">
          <div>
            <label className="block text-xs font-semibold text-studio-muted mb-1">File Name</label>
            <div className="flex items-center gap-2">
              <input
                value={filename}
                onChange={(e) => setFilename(e.target.value)}
                className="flex-1 bg-studio-bg border border-studio-border rounded-xl px-3 py-2 text-sm outline-none focus:border-studio-accent"
              />
              <span className="text-xs font-mono text-studio-muted bg-studio-card px-2.5 py-2 rounded-xl border border-studio-border">
                .{ext}
              </span>
            </div>
          </div>

          <div>
            <label className="block text-xs font-semibold text-studio-muted mb-1.5">Format</label>
            <div className="grid grid-cols-3 gap-2">
              {[
                { id: 'image/png', label: 'PNG', desc: 'Lossless' },
                { id: 'image/jpeg', label: 'JPEG', desc: 'Small' },
                { id: 'image/webp', label: 'WebP', desc: 'Modern' },
              ].map((opt) => (
                <button
                  key={opt.id}
                  onClick={() => setFormat(opt.id as typeof format)}
                  className={`p-2.5 rounded-xl border text-left transition ${
                    format === opt.id
                      ? 'border-studio-accent bg-studio-accent/15 text-studio-text'
                      : 'border-studio-border bg-studio-bg text-studio-muted hover:bg-studio-card'
                  }`}
                >
                  <div className="text-sm font-bold">{opt.label}</div>
                  <div className="text-[10px] opacity-75">{opt.desc}</div>
                </button>
              ))}
            </div>
          </div>

          {format !== 'image/png' && (
            <div>
              <div className="flex justify-between text-xs mb-1">
                <span className="font-semibold text-studio-muted">Quality</span>
                <span className="font-mono">{Math.round(quality * 100)}%</span>
              </div>
              <input
                type="range"
                min={0.2}
                max={1}
                step={0.02}
                value={quality}
                onChange={(e) => setQuality(Number(e.target.value))}
                className="studio-slider"
              />
            </div>
          )}

          <div>
            <label className="block text-xs font-semibold text-studio-muted mb-1.5">
              Scale Resolution
            </label>
            <div className="grid grid-cols-3 gap-2">
              {[1, 2, 3].map((s) => (
                <button
                  key={s}
                  onClick={() => setScale(s)}
                  className={`py-2 rounded-xl border text-xs font-semibold transition ${
                    scale === s
                      ? 'border-studio-accent bg-studio-accent/15 text-studio-text'
                      : 'border-studio-border bg-studio-bg text-studio-muted hover:bg-studio-card'
                  }`}
                >
                  {s}× ({Math.round(project.width * s)}×{Math.round(project.height * s)})
                </button>
              ))}
            </div>
          </div>

          {format !== 'image/jpeg' && (
            <label className="flex items-center gap-2 text-xs font-medium cursor-pointer select-none">
              <input
                type="checkbox"
                checked={transparentBg}
                onChange={(e) => setTransparentBg(e.target.checked)}
                className="accent-[var(--accent)]"
              />
              Keep transparent background
            </label>
          )}

          <div className="flex items-center justify-between text-xs px-3 py-2 rounded-xl bg-studio-bg border border-studio-border">
            <span className="text-studio-muted">Estimated Size</span>
            <span className="font-mono font-semibold text-studio-offline">
              {estimatedSize > 0 ? formatBytes(estimatedSize) : 'Calculating…'}
            </span>
          </div>

          {toast && (
            <div className="text-xs px-3 py-2 rounded-xl bg-studio-offline/15 text-studio-offline border border-studio-offline/30">
              {toast}
            </div>
          )}

          <div className="flex flex-col gap-2 pt-1">
            <button
              onClick={handleDownload}
              disabled={busy}
              className="studio-btn-primary w-full py-2.5 rounded-xl text-sm flex items-center justify-center gap-2 disabled:opacity-50"
            >
              <Download className="w-4 h-4" />
              {busy ? 'Rendering…' : `Download ${outName}`}
            </button>
            <div className="grid grid-cols-2 gap-2">
              {onSaveToAutoFolder && (
                <button
                  onClick={handleSaveFolder}
                  disabled={busy}
                  className="py-2 px-3 rounded-xl bg-studio-card hover:bg-studio-hover border border-studio-border text-xs font-semibold flex items-center justify-center gap-1.5"
                >
                  <FolderDown className="w-3.5 h-3.5 text-studio-offline" />
                  <span className="truncate">{autoFolderName || 'Auto Folder'}</span>
                </button>
              )}
              <button
                onClick={handleExportProjectJson}
                className={`py-2 px-3 rounded-xl bg-studio-card hover:bg-studio-hover border border-studio-border text-xs font-semibold flex items-center justify-center gap-1.5 ${
                  !onSaveToAutoFolder ? 'col-span-2' : ''
                }`}
              >
                <FileJson className="w-3.5 h-3.5 text-studio-accent" />
                Save .kroma.json
              </button>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
