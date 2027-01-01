import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  ArrowLeft,
  ArrowRight,
  Download,
  Film,
  Grid2x2,
  Pause,
  Play,
  Plus,
  Scissors,
  ShieldCheck,
  Sparkles,
  Trash2,
  Type,
  Upload,
} from 'lucide-react';
import { VIDEO_FILTERS } from '../data/filters';
import { VideoClip, VideoCollageLayout, VideoTextOverlay } from '../types/studio';
import { generateDemoVideoBlob } from '../utils/demoMedia';
import { triggerDownload } from '../utils/fileSystem';
import { formatBytes, formatTime, uid } from '../utils/id';

interface VideoLabProps {
  clips: VideoClip[];
  setClips: React.Dispatch<React.SetStateAction<VideoClip[]>>;
  onShowToast: (msg: string) => void;
}

const CROP_RATIOS: { id: string; label: string; w: number; h: number }[] = [
  { id: '16:9', label: '16:9', w: 16, h: 9 },
  { id: '9:16', label: '9:16', w: 9, h: 16 },
  { id: '1:1', label: '1:1', w: 1, h: 1 },
  { id: '4:5', label: '4:5', w: 4, h: 5 },
  { id: '4:3', label: '4:3', w: 4, h: 3 },
];

const LAYOUTS: { id: VideoCollageLayout; label: string }[] = [
  { id: 'sequence', label: 'Merge Seq' },
  { id: 'side-by-side', label: '2 Side' },
  { id: 'stacked', label: '2 Stack' },
  { id: 'triple', label: '3 Split' },
  { id: 'grid-4', label: '2×2 Grid' },
];

function probeVideoFile(file: File | Blob, name: string): Promise<VideoClip> {
  return new Promise((resolve, reject) => {
    const url = URL.createObjectURL(file);
    const v = document.createElement('video');
    v.preload = 'metadata';
    v.muted = true;
    v.playsInline = true;
    v.onloadedmetadata = () => {
      const duration = Number.isFinite(v.duration) && v.duration > 0 ? v.duration : 5;
      v.currentTime = Math.min(0.4, duration / 2);
      const finalize = (thumbnail?: string) => {
        resolve({
          id: uid('vid'),
          name,
          url,
          blob: file,
          duration,
          trimStart: 0,
          trimEnd: duration,
          speed: 1,
          volume: 1,
          muted: false,
          size: file.size,
          width: v.videoWidth || 1280,
          height: v.videoHeight || 720,
          thumbnail,
        });
      };
      v.onseeked = () => {
        try {
          const c = document.createElement('canvas');
          c.width = 160;
          c.height = 90;
          c.getContext('2d')?.drawImage(v, 0, 0, 160, 90);
          finalize(c.toDataURL('image/jpeg', 0.65));
        } catch {
          finalize();
        }
      };
      setTimeout(() => finalize(), 900);
    };
    v.onerror = () => {
      URL.revokeObjectURL(url);
      reject(new Error(`Unable to read video "${name}"`));
    };
    v.src = url;
  });
}

function drawCover(
  ctx: CanvasRenderingContext2D,
  video: HTMLVideoElement,
  dx: number,
  dy: number,
  dw: number,
  dh: number,
  cropZoom: number,
  panX: number,
  panY: number
) {
  const vw = video.videoWidth || 1280;
  const vh = video.videoHeight || 720;
  const vr = vw / vh;
  const dr = dw / dh;
  let sw = vw;
  let sh = vh;
  if (vr > dr) {
    sw = vh * dr;
  } else {
    sh = vw / dr;
  }
  sw /= Math.max(1, cropZoom);
  sh /= Math.max(1, cropZoom);
  const maxOx = Math.max(0, vw - sw);
  const maxOy = Math.max(0, vh - sh);
  const sx = (maxOx * (panX + 100)) / 200;
  const sy = (maxOy * (panY + 100)) / 200;
  ctx.drawImage(video, sx, sy, sw, sh, dx, dy, dw, dh);
}

export const VideoLab: React.FC<VideoLabProps> = ({ clips, setClips, onShowToast }) => {
  const [selectedClipId, setSelectedClipId] = useState<string | null>(clips[0]?.id || null);
  const [layout, setLayout] = useState<VideoCollageLayout>('sequence');
  const [cropRatio, setCropRatio] = useState('16:9');
  const [cropZoom, setCropZoom] = useState(1);
  const [panX, setPanX] = useState(0);
  const [panY, setPanY] = useState(0);
  const [filterId, setFilterId] = useState('none');
  const [brightness, setBrightness] = useState(100);
  const [contrast, setContrast] = useState(100);
  const [saturation, setSaturation] = useState(100);
  const [collageGap, setCollageGap] = useState(8);
  const [collageBg, setCollageBg] = useState('#0D0F14');
  const [overlays, setOverlays] = useState<VideoTextOverlay[]>([]);
  const [newOverlayText, setNewOverlayText] = useState('Made in Kroma');

  // Compression settings
  const [exportRes, setExportRes] = useState<1080 | 720 | 480 | 360>(720);
  const [exportFps, setExportFps] = useState<60 | 30 | 24 | 15>(30);
  const [bitrateKbps, setBitrateKbps] = useState(2500);

  // Playback & Export state
  const [isPlaying, setIsPlaying] = useState(false);
  const [playTime, setPlayTime] = useState(0);
  const [busyDemo, setBusyDemo] = useState(false);
  const [rendering, setRendering] = useState(false);
  const [renderProgress, setRenderProgress] = useState(0);
  const [lastExportInfo, setLastExportInfo] = useState<{ size: number; name: string } | null>(null);

  const previewCanvasRef = useRef<HTMLCanvasElement>(null);
  const videoElsRef = useRef<Map<string, HTMLVideoElement>>(new Map());
  const fileInputRef = useRef<HTMLInputElement>(null);
  const playRafRef = useRef<number | null>(null);

  const selectedClip = clips.find((c) => c.id === selectedClipId) || clips[0] || null;

  useEffect(() => {
    if (!selectedClipId && clips.length > 0) setSelectedClipId(clips[0].id);
  }, [clips, selectedClipId]);

  // Keep hidden video elements synchronized with clip list
  useEffect(() => {
    const map = videoElsRef.current;
    const validIds = new Set(clips.map((c) => c.id));
    for (const [id, v] of map.entries()) {
      if (!validIds.has(id)) {
        v.pause();
        map.delete(id);
      }
    }
    for (const clip of clips) {
      if (!map.has(clip.id)) {
        const v = document.createElement('video');
        v.src = clip.url;
        v.muted = true;
        v.playsInline = true;
        v.preload = 'auto';
        map.set(clip.id, v);
      }
    }
  }, [clips]);

  const totalDuration = useMemo(() => {
    if (clips.length === 0) return 0;
    if (layout === 'sequence') {
      return clips.reduce((s, c) => s + Math.max(0.1, (c.trimEnd - c.trimStart) / c.speed), 0);
    }
    return Math.max(...clips.map((c) => Math.max(0.1, (c.trimEnd - c.trimStart) / c.speed)));
  }, [clips, layout]);

  const originalTotalBytes = useMemo(() => clips.reduce((s, c) => s + c.size, 0), [clips]);
  const estimatedBytes = Math.round(((bitrateKbps + 128) * 1000 * Math.max(1, totalDuration)) / 8);

  const ratioObj = CROP_RATIOS.find((r) => r.id === cropRatio) || CROP_RATIOS[0];
  const filterCss = useMemo(() => {
    const preset = VIDEO_FILTERS.find((f) => f.id === filterId)?.css || 'none';
    const extra = `brightness(${brightness}%) contrast(${contrast}%) saturate(${saturation}%)`;
    return preset === 'none' ? extra : `${preset} ${extra}`;
  }, [filterId, brightness, contrast, saturation]);

  const renderFrame = (ctx: CanvasRenderingContext2D, W: number, H: number, timeSec: number) => {
    ctx.save();
    ctx.fillStyle = collageBg;
    ctx.fillRect(0, 0, W, H);
    ctx.filter = filterCss;

    const gap = collageGap;

    if (clips.length > 0) {
      if (layout === 'sequence') {
        let acc = 0;
        let activeClip = clips[clips.length - 1];
        let localT = 0;
        for (const c of clips) {
          const dur = Math.max(0.1, (c.trimEnd - c.trimStart) / c.speed);
          if (timeSec <= acc + dur || c === clips[clips.length - 1]) {
            activeClip = c;
            localT = Math.min(dur, Math.max(0, timeSec - acc));
            break;
          }
          acc += dur;
        }
        const v = videoElsRef.current.get(activeClip.id);
        if (v && v.readyState >= 2) {
          const target = Math.min(activeClip.trimEnd, activeClip.trimStart + localT * activeClip.speed);
          if (!isPlaying && Math.abs(v.currentTime - target) > 0.15) v.currentTime = target;
          drawCover(ctx, v, 0, 0, W, H, cropZoom, panX, panY);
        }
      } else {
        const slots: { x: number; y: number; w: number; h: number }[] =
          layout === 'side-by-side'
            ? [
                { x: gap, y: gap, w: W / 2 - gap * 1.5, h: H - gap * 2 },
                { x: W / 2 + gap * 0.5, y: gap, w: W / 2 - gap * 1.5, h: H - gap * 2 },
              ]
            : layout === 'stacked'
            ? [
                { x: gap, y: gap, w: W - gap * 2, h: H / 2 - gap * 1.5 },
                { x: gap, y: H / 2 + gap * 0.5, w: W - gap * 2, h: H / 2 - gap * 1.5 },
              ]
            : layout === 'triple'
            ? [
                { x: gap, y: gap, w: W / 2 - gap * 1.5, h: H - gap * 2 },
                { x: W / 2 + gap * 0.5, y: gap, w: W / 2 - gap * 1.5, h: H / 2 - gap * 1.5 },
                { x: W / 2 + gap * 0.5, y: H / 2 + gap * 0.5, w: W / 2 - gap * 1.5, h: H / 2 - gap * 1.5 },
              ]
            : [
                { x: gap, y: gap, w: W / 2 - gap * 1.5, h: H / 2 - gap * 1.5 },
                { x: W / 2 + gap * 0.5, y: gap, w: W / 2 - gap * 1.5, h: H / 2 - gap * 1.5 },
                { x: gap, y: H / 2 + gap * 0.5, w: W / 2 - gap * 1.5, h: H / 2 - gap * 1.5 },
                { x: W / 2 + gap * 0.5, y: H / 2 + gap * 0.5, w: W / 2 - gap * 1.5, h: H / 2 - gap * 1.5 },
              ];

        slots.forEach((slot, idx) => {
          const c = clips[idx % clips.length];
          const v = videoElsRef.current.get(c.id);
          ctx.save();
          ctx.beginPath();
          ctx.roundRect(slot.x, slot.y, slot.w, slot.h, 12);
          ctx.clip();
          if (v && v.readyState >= 2) {
            drawCover(ctx, v, slot.x, slot.y, slot.w, slot.h, cropZoom, panX, panY);
          } else {
            ctx.fillStyle = '#1B1F2B';
            ctx.fillRect(slot.x, slot.y, slot.w, slot.h);
          }
          ctx.restore();
        });
      }
    }

    ctx.filter = 'none';

    // Draw timed Text Overlays
    for (const ov of overlays) {
      if (timeSec < ov.startSec || timeSec > ov.endSec) continue;
      const ox = (ov.x / 100) * W;
      const oy = (ov.y / 100) * H;
      const fSize = Math.round((ov.fontSize / 720) * H);
      ctx.font = `800 ${fSize}px "Plus Jakarta Sans", Arial, sans-serif`;
      ctx.textAlign = 'center';
      ctx.textBaseline = 'middle';
      const tw = ctx.measureText(ov.text).width;
      if (ov.useBg) {
        ctx.fillStyle = ov.bgColor;
        ctx.beginPath();
        ctx.roundRect(ox - tw / 2 - 18, oy - fSize * 0.72, tw + 36, fSize * 1.44, 14);
        ctx.fill();
      }
      ctx.fillStyle = ov.color;
      ctx.shadowColor = 'rgba(0,0,0,0.6)';
      ctx.shadowBlur = 10;
      ctx.fillText(ov.text, ox, oy);
      ctx.shadowBlur = 0;
    }

    ctx.restore();
  };

  // Preview animation loop
  useEffect(() => {
    const drawLoop = () => {
      const c = previewCanvasRef.current;
      if (c) {
        const W = ratioObj.w >= ratioObj.h ? 960 : Math.round((960 * ratioObj.w) / ratioObj.h);
        const H = ratioObj.h > ratioObj.w ? 960 : Math.round((960 * ratioObj.h) / ratioObj.w);
        if (c.width !== W) c.width = W;
        if (c.height !== H) c.height = H;
        const ctx = c.getContext('2d');
        if (ctx) renderFrame(ctx, W, H, playTime);
      }
    };
    drawLoop();
  });

  useEffect(() => {
    if (!isPlaying || clips.length === 0) {
      videoElsRef.current.forEach((v) => v.pause());
      if (playRafRef.current) cancelAnimationFrame(playRafRef.current);
      return;
    }

    const startWall = performance.now();
    const startT = playTime >= totalDuration ? 0 : playTime;

    if (layout !== 'sequence') {
      clips.forEach((c) => {
        const v = videoElsRef.current.get(c.id);
        if (v) {
          v.playbackRate = c.speed;
          v.currentTime = c.trimStart;
          v.play().catch(() => {});
        }
      });
    }

    const tick = () => {
      const elapsed = (performance.now() - startWall) / 1000;
      const cur = startT + elapsed;
      if (cur >= totalDuration) {
        setPlayTime(0);
        setIsPlaying(false);
        return;
      }
      if (layout === 'sequence') {
        let acc = 0;
        for (const c of clips) {
          const dur = Math.max(0.1, (c.trimEnd - c.trimStart) / c.speed);
          const v = videoElsRef.current.get(c.id);
          if (cur >= acc && cur <= acc + dur) {
            if (v) {
              v.playbackRate = c.speed;
              const target = c.trimStart + (cur - acc) * c.speed;
              if (Math.abs(v.currentTime - target) > 0.35) v.currentTime = target;
              if (v.paused) v.play().catch(() => {});
            }
          } else if (v && !v.paused) {
            v.pause();
          }
          acc += dur;
        }
      }
      setPlayTime(cur);
      playRafRef.current = requestAnimationFrame(tick);
    };
    playRafRef.current = requestAnimationFrame(tick);

    return () => {
      if (playRafRef.current) cancelAnimationFrame(playRafRef.current);
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isPlaying, layout, totalDuration]);

  const handleImportFiles = async (files: FileList | File[]) => {
    for (const file of Array.from(files)) {
      if (!file.type.startsWith('video/')) continue;
      try {
        const clip = await probeVideoFile(file, file.name);
        setClips((prev) => [...prev, clip]);
        setSelectedClipId(clip.id);
        onShowToast(`Imported "${file.name}" locally`);
      } catch (err) {
        onShowToast((err as Error).message);
      }
    }
  };

  const handleAddDemoClip = async () => {
    setBusyDemo(true);
    try {
      const idx = clips.length + 1;
      const demo = await generateDemoVideoBlob(`Demo Clip #${idx}`, (idx * 75) % 360, 4200);
      const clip = await probeVideoFile(demo.blob, `kroma-demo-${idx}.webm`);
      clip.thumbnail = demo.thumbnail || clip.thumbnail;
      clip.duration = demo.duration;
      clip.trimEnd = demo.duration;
      setClips((prev) => [...prev, clip]);
      setSelectedClipId(clip.id);
      onShowToast('Generated local demo video clip!');
    } catch (err) {
      onShowToast((err as Error).message || 'Demo clip generation failed');
    }
    setBusyDemo(false);
  };

  const updateClip = (id: string, patch: Partial<VideoClip>) => {
    setClips((prev) => prev.map((c) => (c.id === id ? { ...c, ...patch } : c)));
  };

  const moveClip = (idx: number, dir: -1 | 1) => {
    const target = idx + dir;
    if (target < 0 || target >= clips.length) return;
    setClips((prev) => {
      const copy = [...prev];
      [copy[idx], copy[target]] = [copy[target], copy[idx]];
      return copy;
    });
  };

  const handleExportVideo = async () => {
    if (clips.length === 0) {
      onShowToast('Add at least one video clip first');
      return;
    }
    if (typeof MediaRecorder === 'undefined') {
      onShowToast('MediaRecorder is unavailable in this browser');
      return;
    }
    setIsPlaying(false);
    setRendering(true);
    setRenderProgress(0);

    try {
      const W = ratioObj.w >= ratioObj.h ? Math.round((exportRes * ratioObj.w) / ratioObj.h) : exportRes;
      const H = ratioObj.h > ratioObj.w ? Math.round((exportRes * ratioObj.h) / ratioObj.w) : exportRes;
      const outCanvas = document.createElement('canvas');
      outCanvas.width = W % 2 === 0 ? W : W + 1;
      outCanvas.height = H % 2 === 0 ? H : H + 1;
      const ctx = outCanvas.getContext('2d')!;

      const stream = outCanvas.captureStream(exportFps);
      const mime = MediaRecorder.isTypeSupported('video/webm;codecs=vp9')
        ? 'video/webm;codecs=vp9'
        : MediaRecorder.isTypeSupported('video/webm')
        ? 'video/webm'
        : '';

      const recorder = new MediaRecorder(stream, {
        ...(mime ? { mimeType: mime } : {}),
        videoBitsPerSecond: bitrateKbps * 1000,
      });
      const chunks: BlobPart[] = [];
      recorder.ondataavailable = (e) => {
        if (e.data.size > 0) chunks.push(e.data);
      };

      const donePromise = new Promise<Blob>((resolve) => {
        recorder.onstop = () => resolve(new Blob(chunks, { type: mime || 'video/webm' }));
      });

      // Reset clips to trim starts
      clips.forEach((c) => {
        const v = videoElsRef.current.get(c.id);
        if (v) {
          v.pause();
          v.currentTime = c.trimStart;
          v.playbackRate = c.speed;
        }
      });

      recorder.start(150);
      const startWall = performance.now();
      const dur = Math.max(0.5, totalDuration);

      await new Promise<void>((resolve) => {
        const step = () => {
          const elapsed = (performance.now() - startWall) / 1000;
          if (layout === 'sequence') {
            let acc = 0;
            for (const c of clips) {
              const cd = Math.max(0.1, (c.trimEnd - c.trimStart) / c.speed);
              const v = videoElsRef.current.get(c.id);
              if (elapsed >= acc && elapsed <= acc + cd && v) {
                v.playbackRate = c.speed;
                if (v.paused) v.play().catch(() => {});
              } else if (v && !v.paused) {
                v.pause();
              }
              acc += cd;
            }
          } else {
            clips.forEach((c) => {
              const v = videoElsRef.current.get(c.id);
              if (v && v.paused && elapsed * c.speed < c.trimEnd - c.trimStart) {
                v.playbackRate = c.speed;
                v.play().catch(() => {});
              }
            });
          }
          renderFrame(ctx, outCanvas.width, outCanvas.height, elapsed);
          setRenderProgress(Math.min(100, Math.round((elapsed / dur) * 100)));
          if (elapsed < dur) {
            requestAnimationFrame(step);
          } else {
            resolve();
          }
        };
        requestAnimationFrame(step);
      });

      videoElsRef.current.forEach((v) => v.pause());
      recorder.stop();
      const blob = await donePromise;
      const outName = `kroma-video-${Date.now()}.webm`;
      triggerDownload(blob, outName);
      setLastExportInfo({ size: blob.size, name: outName });
      onShowToast(`Exported ${outName} (${formatBytes(blob.size)}) locally!`);
    } catch (err) {
      onShowToast(`Export failed: ${(err as Error).message}`);
    }
    setRendering(false);
    setRenderProgress(0);
  };

  return (
    <div className="flex-1 flex min-h-0 overflow-hidden bg-studio-bg">
      <input
        ref={fileInputRef}
        type="file"
        accept="video/*"
        multiple
        className="hidden"
        onChange={(e) => {
          if (e.target.files) handleImportFiles(e.target.files);
          e.target.value = '';
        }}
      />

      {/* Left Controls */}
      <aside className="w-[300px] shrink-0 bg-studio-panel border-r border-studio-border overflow-y-auto p-4 space-y-5">
        <div className="flex items-center gap-2 px-3 py-2 rounded-xl bg-studio-offline/10 border border-studio-offline/25 text-studio-offline text-[11px] font-semibold">
          <ShieldCheck className="w-4 h-4 shrink-0" />
          100% Local Processing — Zero Bytes Uploaded
        </div>

        {/* Import / Demo */}
        <div className="grid grid-cols-2 gap-2">
          <button
            onClick={() => fileInputRef.current?.click()}
            className="studio-btn-primary py-2.5 rounded-xl text-xs flex items-center justify-center gap-1.5"
          >
            <Upload className="w-3.5 h-3.5" /> Import Video
          </button>
          <button
            onClick={handleAddDemoClip}
            disabled={busyDemo}
            className="py-2.5 rounded-xl bg-studio-card hover:bg-studio-hover border border-studio-border text-xs font-semibold flex items-center justify-center gap-1.5 disabled:opacity-50"
          >
            <Sparkles className="w-3.5 h-3.5 text-studio-accent" />
            {busyDemo ? 'Generating…' : 'Demo Clip'}
          </button>
        </div>

        {/* Layout / Collage */}
        <div className="space-y-2">
          <div className="text-[11px] font-bold text-studio-muted uppercase flex items-center gap-1.5">
            <Grid2x2 className="w-3.5 h-3.5" /> Merge &amp; Collage Layout
          </div>
          <div className="grid grid-cols-3 gap-1.5">
            {LAYOUTS.map((l) => (
              <button
                key={l.id}
                onClick={() => setLayout(l.id)}
                className={`py-1.5 rounded-lg border text-[10px] font-semibold ${
                  layout === l.id
                    ? 'bg-studio-accent/20 border-studio-accent text-studio-text'
                    : 'bg-studio-bg border-studio-border text-studio-muted'
                }`}
              >
                {l.label}
              </button>
            ))}
          </div>
          {layout !== 'sequence' && (
            <div className="flex items-center gap-2 text-[11px] pt-1">
              <span className="text-studio-muted">Gap</span>
              <input
                type="range"
                min={0}
                max={32}
                value={collageGap}
                onChange={(e) => setCollageGap(Number(e.target.value))}
                className="studio-slider flex-1"
              />
              <input
                type="color"
                value={collageBg}
                onChange={(e) => setCollageBg(e.target.value)}
                className="w-6 h-6 rounded border border-studio-border bg-transparent cursor-pointer"
              />
            </div>
          )}
        </div>

        {/* Video Cropping */}
        <div className="space-y-2 pt-3 border-t border-studio-border">
          <div className="text-[11px] font-bold text-studio-muted uppercase">Video Cropping &amp; Framing</div>
          <div className="grid grid-cols-5 gap-1">
            {CROP_RATIOS.map((r) => (
              <button
                key={r.id}
                onClick={() => setCropRatio(r.id)}
                className={`py-1.5 rounded-lg border text-[10px] font-mono font-semibold ${
                  cropRatio === r.id
                    ? 'bg-studio-accent/20 border-studio-accent'
                    : 'bg-studio-bg border-studio-border text-studio-muted'
                }`}
              >
                {r.label}
              </button>
            ))}
          </div>
          <div className="space-y-1.5 text-[11px]">
            <div className="flex justify-between">
              <span className="text-studio-muted">Crop Zoom</span>
              <span className="font-mono">{cropZoom.toFixed(2)}×</span>
            </div>
            <input
              type="range"
              min={1}
              max={2.5}
              step={0.05}
              value={cropZoom}
              onChange={(e) => setCropZoom(Number(e.target.value))}
              className="studio-slider"
            />
            <div className="flex justify-between">
              <span className="text-studio-muted">Pan X / Y</span>
              <span className="font-mono">
                {panX} / {panY}
              </span>
            </div>
            <div className="grid grid-cols-2 gap-2">
              <input
                type="range"
                min={-100}
                max={100}
                value={panX}
                onChange={(e) => setPanX(Number(e.target.value))}
                className="studio-slider"
              />
              <input
                type="range"
                min={-100}
                max={100}
                value={panY}
                onChange={(e) => setPanY(Number(e.target.value))}
                className="studio-slider"
              />
            </div>
          </div>
        </div>

        {/* Video Filters */}
        <div className="space-y-2 pt-3 border-t border-studio-border">
          <div className="text-[11px] font-bold text-studio-muted uppercase">Video Filters</div>
          <div className="grid grid-cols-3 gap-1">
            {VIDEO_FILTERS.map((f) => (
              <button
                key={f.id}
                onClick={() => setFilterId(f.id)}
                className={`py-1.5 rounded-lg border text-[10px] font-semibold ${
                  filterId === f.id
                    ? 'bg-studio-accent/20 border-studio-accent'
                    : 'bg-studio-bg border-studio-border text-studio-muted'
                }`}
              >
                {f.name}
              </button>
            ))}
          </div>
          <div className="space-y-1.5 text-[10px]">
            <div className="flex justify-between">
              <span className="text-studio-muted">Brightness {brightness}%</span>
              <span className="text-studio-muted">Contrast {contrast}%</span>
            </div>
            <div className="grid grid-cols-2 gap-2">
              <input
                type="range"
                min={40}
                max={170}
                value={brightness}
                onChange={(e) => setBrightness(Number(e.target.value))}
                className="studio-slider"
              />
              <input
                type="range"
                min={40}
                max={180}
                value={contrast}
                onChange={(e) => setContrast(Number(e.target.value))}
                className="studio-slider"
              />
            </div>
            <div className="flex justify-between">
              <span className="text-studio-muted">Saturation</span>
              <span className="font-mono">{saturation}%</span>
            </div>
            <input
              type="range"
              min={0}
              max={200}
              value={saturation}
              onChange={(e) => setSaturation(Number(e.target.value))}
              className="studio-slider"
            />
          </div>
        </div>

        {/* Text Overlays */}
        <div className="space-y-2 pt-3 border-t border-studio-border">
          <div className="text-[11px] font-bold text-studio-muted uppercase flex items-center gap-1.5">
            <Type className="w-3.5 h-3.5" /> Text Overlays
          </div>
          <div className="flex gap-1.5">
            <input
              value={newOverlayText}
              onChange={(e) => setNewOverlayText(e.target.value)}
              className="flex-1 bg-studio-bg border border-studio-border rounded-lg px-2 py-1.5 text-xs outline-none"
            />
            <button
              onClick={() =>
                setOverlays((prev) => [
                  ...prev,
                  {
                    id: uid('vtxt'),
                    text: newOverlayText.trim() || 'Caption',
                    color: '#ffffff',
                    bgColor: 'rgba(13,15,20,0.75)',
                    useBg: true,
                    fontSize: 44,
                    x: 50,
                    y: 80,
                    startSec: 0,
                    endSec: Math.max(4, Math.ceil(totalDuration || 5)),
                  },
                ])
              }
              className="px-2.5 rounded-lg bg-studio-card hover:bg-studio-hover border border-studio-border"
            >
              <Plus className="w-4 h-4" />
            </button>
          </div>
          {overlays.map((ov) => (
            <div key={ov.id} className="p-2 rounded-xl bg-studio-bg border border-studio-border space-y-1.5">
              <div className="flex items-center gap-1">
                <input
                  value={ov.text}
                  onChange={(e) =>
                    setOverlays((p) => p.map((x) => (x.id === ov.id ? { ...x, text: e.target.value } : x)))
                  }
                  className="flex-1 bg-transparent text-xs font-semibold outline-none min-w-0"
                />
                <input
                  type="color"
                  value={ov.color}
                  onChange={(e) =>
                    setOverlays((p) => p.map((x) => (x.id === ov.id ? { ...x, color: e.target.value } : x)))
                  }
                  className="w-5 h-5 rounded cursor-pointer bg-transparent"
                />
                <button
                  onClick={() => setOverlays((p) => p.filter((x) => x.id !== ov.id))}
                  className="text-studio-muted hover:text-red-400"
                >
                  <Trash2 className="w-3 h-3" />
                </button>
              </div>
              <div className="grid grid-cols-2 gap-2 text-[10px] font-mono text-studio-muted">
                <label>
                  Start {ov.startSec.toFixed(1)}s
                  <input
                    type="range"
                    min={0}
                    max={Math.max(5, totalDuration)}
                    step={0.1}
                    value={ov.startSec}
                    onChange={(e) =>
                      setOverlays((p) =>
                        p.map((x) => (x.id === ov.id ? { ...x, startSec: Number(e.target.value) } : x))
                      )
                    }
                    className="studio-slider"
                  />
                </label>
                <label>
                  End {ov.endSec.toFixed(1)}s
                  <input
                    type="range"
                    min={0.5}
                    max={Math.max(5, totalDuration)}
                    step={0.1}
                    value={ov.endSec}
                    onChange={(e) =>
                      setOverlays((p) =>
                        p.map((x) => (x.id === ov.id ? { ...x, endSec: Number(e.target.value) } : x))
                      )
                    }
                    className="studio-slider"
                  />
                </label>
              </div>
            </div>
          ))}
        </div>

        {/* Compression & Export */}
        <div className="space-y-2.5 pt-3 border-t border-studio-border">
          <div className="text-[11px] font-bold text-studio-muted uppercase">Compression &amp; Export</div>
          <div className="grid grid-cols-4 gap-1">
            {([1080, 720, 480, 360] as const).map((r) => (
              <button
                key={r}
                onClick={() => setExportRes(r)}
                className={`py-1 rounded-lg border text-[10px] font-mono ${
                  exportRes === r
                    ? 'bg-studio-accent/20 border-studio-accent'
                    : 'bg-studio-bg border-studio-border text-studio-muted'
                }`}
              >
                {r}p
              </button>
            ))}
          </div>
          <div className="grid grid-cols-4 gap-1">
            {([60, 30, 24, 15] as const).map((f) => (
              <button
                key={f}
                onClick={() => setExportFps(f)}
                className={`py-1 rounded-lg border text-[10px] font-mono ${
                  exportFps === f
                    ? 'bg-studio-accent/20 border-studio-accent'
                    : 'bg-studio-bg border-studio-border text-studio-muted'
                }`}
              >
                {f}fps
              </button>
            ))}
          </div>
          <div>
            <div className="flex justify-between text-[11px] mb-1">
              <span className="text-studio-muted">Video Bitrate</span>
              <span className="font-mono">{(bitrateKbps / 1000).toFixed(1)} Mbps</span>
            </div>
            <input
              type="range"
              min={500}
              max={8000}
              step={250}
              value={bitrateKbps}
              onChange={(e) => setBitrateKbps(Number(e.target.value))}
              className="studio-slider"
            />
          </div>
          <div className="text-[10px] p-2 rounded-lg bg-studio-bg border border-studio-border flex justify-between font-mono">
            <span className="text-studio-muted">Est: {formatBytes(estimatedBytes)}</span>
            <span className="text-studio-offline">In: {formatBytes(originalTotalBytes)}</span>
          </div>

          <button
            onClick={handleExportVideo}
            disabled={rendering || clips.length === 0}
            className="studio-btn-primary w-full py-2.5 rounded-xl text-xs flex items-center justify-center gap-2 disabled:opacity-50"
          >
            <Download className="w-4 h-4" />
            {rendering ? `Rendering Locally… ${renderProgress}%` : 'Process & Export WebM'}
          </button>
          {rendering && (
            <div className="w-full h-2 rounded-full bg-studio-bg overflow-hidden">
              <div
                className="h-full accent-gradient transition-all"
                style={{ width: `${renderProgress}%` }}
              />
            </div>
          )}
          {lastExportInfo && (
            <div className="text-[10px] text-studio-offline text-center font-mono">
              Saved {lastExportInfo.name} ({formatBytes(lastExportInfo.size)})
            </div>
          )}
        </div>
      </aside>

      {/* Main Preview & Timeline */}
      <main className="flex-1 flex flex-col min-w-0">
        {/* Preview Stage */}
        <div
          onDragOver={(e) => e.preventDefault()}
          onDrop={(e) => {
            e.preventDefault();
            if (e.dataTransfer.files?.length) handleImportFiles(e.dataTransfer.files);
          }}
          className="flex-1 flex flex-col items-center justify-center p-6 min-h-0 overflow-hidden relative"
        >
          {clips.length === 0 ? (
            <div className="max-w-md w-full rounded-3xl border-2 border-dashed border-studio-border p-10 text-center space-y-4 bg-studio-panel/50">
              <Film className="w-10 h-10 text-studio-accent mx-auto" />
              <div>
                <h2 className="text-lg font-bold">Local Video Lab</h2>
                <p className="text-xs text-studio-muted mt-1">
                  Drop MP4/WebM clips here to merge, trim, control speed, crop, build collages, add
                  filters &amp; text overlays, and compress — completely offline.
                </p>
              </div>
              <div className="flex justify-center gap-2">
                <button
                  onClick={() => fileInputRef.current?.click()}
                  className="studio-btn-primary px-4 py-2 rounded-xl text-xs"
                >
                  Choose Local Videos
                </button>
                <button
                  onClick={handleAddDemoClip}
                  disabled={busyDemo}
                  className="px-4 py-2 rounded-xl bg-studio-card hover:bg-studio-hover border border-studio-border text-xs font-semibold"
                >
                  Generate Demo Clip
                </button>
              </div>
            </div>
          ) : (
            <canvas
              ref={previewCanvasRef}
              className="max-w-full max-h-full rounded-2xl shadow-2xl border border-studio-border bg-black"
            />
          )}
        </div>

        {/* Transport Bar */}
        <div className="h-12 px-4 bg-studio-panel border-t border-studio-border flex items-center gap-3">
          <button
            onClick={() => setIsPlaying((v) => !v)}
            disabled={clips.length === 0}
            className="w-8 h-8 rounded-full accent-gradient text-white flex items-center justify-center disabled:opacity-40 shrink-0"
          >
            {isPlaying ? <Pause className="w-4 h-4" /> : <Play className="w-4 h-4 ml-0.5" />}
          </button>
          <span className="text-xs font-mono w-14">{formatTime(playTime)}</span>
          <input
            type="range"
            min={0}
            max={Math.max(0.1, totalDuration)}
            step={0.05}
            value={playTime}
            onChange={(e) => {
              setIsPlaying(false);
              setPlayTime(Number(e.target.value));
            }}
            className="studio-slider flex-1"
          />
          <span className="text-xs font-mono w-14 text-right text-studio-muted">
            {formatTime(totalDuration)}
          </span>
        </div>

        {/* Timeline & Trim Drawer */}
        <div className="h-44 shrink-0 bg-studio-panel border-t border-studio-border p-3 flex gap-3 overflow-hidden">
          {/* Clip list */}
          <div className="flex-1 overflow-x-auto flex items-center gap-2 pb-1">
            {clips.map((c, idx) => {
              const active = c.id === selectedClip?.id;
              return (
                <div
                  key={c.id}
                  onClick={() => setSelectedClipId(c.id)}
                  className={`w-48 h-full shrink-0 rounded-xl border p-2 flex flex-col justify-between cursor-pointer transition ${
                    active
                      ? 'bg-studio-accent/15 border-studio-accent'
                      : 'bg-studio-bg border-studio-border hover:border-studio-muted'
                  }`}
                >
                  <div className="flex items-start justify-between gap-1">
                    <div className="text-[11px] font-bold truncate">{c.name}</div>
                    <button
                      onClick={(e) => {
                        e.stopPropagation();
                        setClips((prev) => prev.filter((x) => x.id !== c.id));
                      }}
                      className="text-studio-muted hover:text-red-400"
                    >
                      <Trash2 className="w-3 h-3" />
                    </button>
                  </div>
                  <div className="h-14 rounded-lg overflow-hidden bg-black/50">
                    {c.thumbnail ? (
                      <img src={c.thumbnail} alt="" className="w-full h-full object-cover" />
                    ) : (
                      <div className="w-full h-full flex items-center justify-center text-[10px] text-studio-muted">
                        Clip #{idx + 1}
                      </div>
                    )}
                  </div>
                  <div className="flex items-center justify-between text-[10px] font-mono text-studio-muted">
                    <span>
                      {formatTime(c.trimEnd - c.trimStart)} @ {c.speed}×
                    </span>
                    <div className="flex gap-1" onClick={(e) => e.stopPropagation()}>
                      <button onClick={() => moveClip(idx, -1)} className="hover:text-studio-text">
                        <ArrowLeft className="w-3 h-3" />
                      </button>
                      <button onClick={() => moveClip(idx, 1)} className="hover:text-studio-text">
                        <ArrowRight className="w-3 h-3" />
                      </button>
                    </div>
                  </div>
                </div>
              );
            })}
            <button
              onClick={() => fileInputRef.current?.click()}
              className="w-28 h-full shrink-0 rounded-xl border-2 border-dashed border-studio-border hover:border-studio-accent flex flex-col items-center justify-center gap-1 text-[11px] text-studio-muted hover:text-studio-text"
            >
              <Plus className="w-5 h-5" /> Add Clip
            </button>
          </div>

          {/* Selected Clip Trim & Speed Controls */}
          {selectedClip && (
            <div className="w-64 shrink-0 rounded-xl bg-studio-bg border border-studio-border p-3 space-y-2">
              <div className="text-[11px] font-bold flex items-center gap-1.5 truncate">
                <Scissors className="w-3.5 h-3.5 text-studio-accent" />
                {selectedClip.name}
              </div>
              <div className="space-y-1 text-[10px] font-mono">
                <div className="flex justify-between">
                  <span className="text-studio-muted">Trim Start</span>
                  <span>{formatTime(selectedClip.trimStart)}</span>
                </div>
                <input
                  type="range"
                  min={0}
                  max={Math.max(0.1, selectedClip.trimEnd - 0.2)}
                  step={0.1}
                  value={selectedClip.trimStart}
                  onChange={(e) => updateClip(selectedClip.id, { trimStart: Number(e.target.value) })}
                  className="studio-slider"
                />
                <div className="flex justify-between">
                  <span className="text-studio-muted">Trim End</span>
                  <span>{formatTime(selectedClip.trimEnd)}</span>
                </div>
                <input
                  type="range"
                  min={Math.min(selectedClip.duration, selectedClip.trimStart + 0.2)}
                  max={selectedClip.duration}
                  step={0.1}
                  value={selectedClip.trimEnd}
                  onChange={(e) => updateClip(selectedClip.id, { trimEnd: Number(e.target.value) })}
                  className="studio-slider"
                />
              </div>
              <div>
                <div className="flex justify-between text-[10px] mb-1">
                  <span className="text-studio-muted">Speed Control</span>
                  <span className="font-mono text-studio-accent">{selectedClip.speed}×</span>
                </div>
                <div className="flex gap-1">
                  {[0.5, 1, 1.5, 2, 3].map((spd) => (
                    <button
                      key={spd}
                      onClick={() => updateClip(selectedClip.id, { speed: spd })}
                      className={`flex-1 py-0.5 rounded text-[10px] font-mono border ${
                        selectedClip.speed === spd
                          ? 'bg-studio-accent/20 border-studio-accent'
                          : 'bg-studio-card border-studio-border text-studio-muted'
                      }`}
                    >
                      {spd}×
                    </button>
                  ))}
                </div>
              </div>
            </div>
          )}
        </div>
      </main>
    </div>
  );
};
