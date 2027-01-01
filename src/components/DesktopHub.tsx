import React, { useEffect, useRef, useState } from 'react';
import {
  CheckCircle2,
  Circle,
  CloudOff,
  Copy,
  Download,
  FileImage,
  FolderOpen,
  HardDrive,
  Mic,
  MicOff,
  Monitor,
  Save,
  Search,
  Sparkles,
  Square,
  Trash2,
  Upload,
  Wand2,
} from 'lucide-react';
import { FEATURES_MATRIX } from '../data/featuresMatrix';
import {
  Adjustments,
  AutoSaveSettings,
  SmartSuggestionItem,
  VirtualFileEntry,
} from '../types/studio';
import { generateSmartSuggestions } from '../utils/imageEngine';
import { enhancePromptLocally, PromptStyle } from '../utils/promptEnhancer';
import {
  DiskFileItem,
  listFilesInDirectory,
  pickLocalDirectory,
  supportsFileSystemAccess,
  triggerDownload,
} from '../utils/fileSystem';
import { formatBytes, formatSrtTime, formatTime, uid } from '../utils/id';

interface DesktopHubProps {
  activeTab: string;
  setActiveTab: (t: string) => void;
  canvasRefOut: React.MutableRefObject<HTMLCanvasElement | null>;
  projectWidth: number;
  projectHeight: number;
  onApplySmartPatch: (patch: Partial<Adjustments>) => void;
  onSendTranscriptToTextLayer: (text: string) => void;
  onSendRecordingToVideoLab: (blob: Blob, name: string) => void;
  autoSave: AutoSaveSettings;
  onUpdateAutoSave: (next: AutoSaveSettings) => void;
  onSetDirHandle: (h: FileSystemDirectoryHandle | null, name: string) => void;
  dirHandle: FileSystemDirectoryHandle | null;
  virtualFiles: VirtualFileEntry[];
  onAddVirtualFile: (file: File) => void;
  onDeleteVirtualFile: (id: string) => void;
  onOpenImageDataUrl: (src: string, name: string) => void;
  onShowToast: (msg: string) => void;
}

interface TranscriptLine {
  id: string;
  timeSec: number;
  text: string;
}

const HUB_TABS = [
  { id: 'recorder', label: 'Screen Recorder', icon: Monitor },
  { id: 'voice', label: 'Voice Transcribe', icon: Mic },
  { id: 'prompt', label: 'Prompt Enhancer', icon: Wand2 },
  { id: 'smart', label: 'Smart Suggestions', icon: Sparkles },
  { id: 'files', label: 'Local Files', icon: FolderOpen },
  { id: 'autosave', label: 'Auto-Save', icon: Save },
  { id: 'matrix', label: 'Offline vs Cloud', icon: CloudOff },
];

export const DesktopHub: React.FC<DesktopHubProps> = ({
  activeTab,
  setActiveTab,
  canvasRefOut,
  projectWidth,
  projectHeight,
  onApplySmartPatch,
  onSendTranscriptToTextLayer,
  onSendRecordingToVideoLab,
  autoSave,
  onUpdateAutoSave,
  onSetDirHandle,
  dirHandle,
  virtualFiles,
  onAddVirtualFile,
  onDeleteVirtualFile,
  onOpenImageDataUrl,
  onShowToast,
}) => {
  // === Screen Recorder State ===
  const [recActive, setRecActive] = useState(false);
  const [recMic, setRecMic] = useState(true);
  const [recElapsed, setRecElapsed] = useState(0);
  const [recordedBlob, setRecordedBlob] = useState<Blob | null>(null);
  const [recordedUrl, setRecordedUrl] = useState<string | null>(null);
  const mediaRecRef = useRef<MediaRecorder | null>(null);
  const recTimerRef = useRef<number | null>(null);

  // === Voice Transcription State ===
  const [listening, setListening] = useState(false);
  const [transcriptLines, setTranscriptLines] = useState<TranscriptLine[]>([]);
  const [manualNote, setManualNote] = useState('');
  const [voiceNoteStatus, setVoiceNoteStatus] = useState('Ready — uses browser SpeechRecognition or manual local audio notes.');
  const speechRef = useRef<{ stop: () => void } | null>(null);
  const waveCanvasRef = useRef<HTMLCanvasElement>(null);
  const waveAnimRef = useRef<number | null>(null);
  const micStreamRef = useRef<MediaStream | null>(null);

  // === Prompt Enhancer State ===
  const [basePrompt, setBasePrompt] = useState('minimalist desk setup with warm lamp light');
  const [pStyle, setPStyle] = useState<PromptStyle>('photographic');
  const [pLighting, setPLighting] = useState<'golden' | 'neon' | 'soft' | 'dramatic' | 'studio'>('golden');
  const [pMood, setPMood] = useState<'vivid' | 'moody' | 'warm' | 'cool' | 'retro'>('warm');
  const [pAspect, setPAspect] = useState('16:9');
  const [detailBoost, setDetailBoost] = useState(true);
  const [promptHistory, setPromptHistory] = useState<string[]>(() => {
    try {
      return JSON.parse(localStorage.getItem('kroma_prompt_history') || '[]');
    } catch {
      return [];
    }
  });

  // === Smart Suggestions ===
  const [suggestions, setSuggestions] = useState<SmartSuggestionItem[]>([]);

  // === Local Files ===
  const [diskFiles, setDiskFiles] = useState<DiskFileItem[]>([]);
  const [fileQuery, setFileQuery] = useState('');
  const vFileInputRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    if (activeTab === 'smart' && canvasRefOut.current) {
      setSuggestions(generateSmartSuggestions(canvasRefOut.current, projectWidth, projectHeight));
    }
  }, [activeTab, canvasRefOut, projectWidth, projectHeight]);

  useEffect(() => {
    if (activeTab === 'files' && dirHandle) {
      listFilesInDirectory(dirHandle).then(setDiskFiles);
    }
  }, [activeTab, dirHandle]);

  const startScreenRecording = async () => {
    try {
      const displayStream = await navigator.mediaDevices.getDisplayMedia({
        video: { frameRate: 30 },
        audio: true,
      });
      const tracks = [...displayStream.getTracks()];
      if (recMic) {
        try {
          const micStream = await navigator.mediaDevices.getUserMedia({ audio: true });
          tracks.push(...micStream.getAudioTracks());
        } catch {
          // continue without mic
        }
      }
      const combined = new MediaStream(tracks);
      const mime = MediaRecorder.isTypeSupported('video/webm;codecs=vp9') ? 'video/webm;codecs=vp9' : 'video/webm';
      const mr = new MediaRecorder(combined, { mimeType: mime });
      const chunks: BlobPart[] = [];
      mr.ondataavailable = (e) => {
        if (e.data.size > 0) chunks.push(e.data);
      };
      mr.onstop = () => {
        const blob = new Blob(chunks, { type: mime });
        setRecordedBlob(blob);
        if (recordedUrl) URL.revokeObjectURL(recordedUrl);
        setRecordedUrl(URL.createObjectURL(blob));
        tracks.forEach((t) => t.stop());
        if (recTimerRef.current) clearInterval(recTimerRef.current);
        setRecActive(false);
        onShowToast('Screen recording captured locally!');
      };
      displayStream.getVideoTracks()[0].onended = () => {
        if (mr.state !== 'inactive') mr.stop();
      };
      mr.start(200);
      mediaRecRef.current = mr;
      setRecElapsed(0);
      setRecActive(true);
      recTimerRef.current = window.setInterval(() => setRecElapsed((s) => s + 1), 1000);
    } catch (err) {
      onShowToast(`Screen recording cancelled: ${(err as Error).message}`);
    }
  };

  const stopScreenRecording = () => {
    if (mediaRecRef.current && mediaRecRef.current.state !== 'inactive') {
      mediaRecRef.current.stop();
    }
  };

  const startWaveform = async () => {
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      micStreamRef.current = stream;
      const ac = new AudioContext();
      const src = ac.createMediaStreamSource(stream);
      const analyser = ac.createAnalyser();
      analyser.fftSize = 128;
      src.connect(analyser);
      const buf = new Uint8Array(analyser.frequencyBinCount);
      const draw = () => {
        const c = waveCanvasRef.current;
        if (!c) return;
        const ctx = c.getContext('2d')!;
        analyser.getByteFrequencyData(buf);
        ctx.clearRect(0, 0, c.width, c.height);
        const bw = c.width / buf.length;
        for (let i = 0; i < buf.length; i++) {
          const h = (buf[i] / 255) * c.height;
          ctx.fillStyle = i % 2 === 0 ? '#19D3B0' : '#FF5D3A';
          ctx.fillRect(i * bw, (c.height - h) / 2, Math.max(2, bw - 2), Math.max(3, h));
        }
        waveAnimRef.current = requestAnimationFrame(draw);
      };
      draw();
    } catch {
      // ignore if mic denied
    }
  };

  const stopWaveform = () => {
    if (waveAnimRef.current) cancelAnimationFrame(waveAnimRef.current);
    micStreamRef.current?.getTracks().forEach((t) => t.stop());
    micStreamRef.current = null;
  };

  const startVoice = () => {
    const startSec = Date.now();
    startWaveform();
    const w = window as unknown as {
      SpeechRecognition?: new () => {
        continuous: boolean;
        interimResults: boolean;
        lang: string;
        onresult: (ev: { resultIndex: number; results: ArrayLike<{ isFinal: boolean; 0: { transcript: string } }> }) => void;
        onerror: (e: { error: string }) => void;
        onend: () => void;
        start: () => void;
        stop: () => void;
      };
      webkitSpeechRecognition?: new () => {
        continuous: boolean;
        interimResults: boolean;
        lang: string;
        onresult: (ev: { resultIndex: number; results: ArrayLike<{ isFinal: boolean; 0: { transcript: string } }> }) => void;
        onerror: (e: { error: string }) => void;
        onend: () => void;
        start: () => void;
        stop: () => void;
      };
    };
    const SR = w.SpeechRecognition || w.webkitSpeechRecognition;
    if (!SR) {
      setVoiceNoteStatus('Live waveform active — SpeechRecognition API not available in this browser, add timestamped notes manually below.');
      setListening(true);
      return;
    }
    const rec = new SR();
    rec.continuous = true;
    rec.interimResults = true;
    rec.lang = 'en-US';
    rec.onresult = (ev) => {
      for (let i = ev.resultIndex; i < ev.results.length; i++) {
        const res = ev.results[i];
        if (res.isFinal) {
          const txt = res[0].transcript.trim();
          if (txt) {
            setTranscriptLines((prev) => [
              ...prev,
              { id: uid('tr'), timeSec: (Date.now() - startSec) / 1000, text: txt },
            ]);
          }
        }
      }
    };
    rec.onerror = (e) => {
      setVoiceNoteStatus(`Speech note: ${e.error} (some browsers require internet for built-in ASR; local waveform & SRT editor still work offline).`);
    };
    rec.onend = () => {
      setListening(false);
      stopWaveform();
    };
    try {
      rec.start();
      speechRef.current = rec;
      setListening(true);
      setVoiceNoteStatus('Listening & timestamping…');
    } catch {
      setListening(false);
      stopWaveform();
    }
  };

  const stopVoice = () => {
    speechRef.current?.stop();
    stopWaveform();
    setListening(false);
  };

  const exportTranscript = (fmt: 'txt' | 'srt') => {
    if (transcriptLines.length === 0) return;
    const content =
      fmt === 'txt'
        ? transcriptLines.map((l) => `[${formatTime(l.timeSec)}] ${l.text}`).join('\n')
        : transcriptLines
            .map((l, idx) => {
              const nextT = transcriptLines[idx + 1]?.timeSec ?? l.timeSec + 3;
              return `${idx + 1}\n${formatSrtTime(l.timeSec)} --> ${formatSrtTime(nextT)}\n${l.text}\n`;
            })
            .join('\n');
    triggerDownload(new Blob([content], { type: 'text/plain' }), `kroma-transcript.${fmt}`);
    onShowToast(`Exported kroma-transcript.${fmt}`);
  };

  const enhanced = enhancePromptLocally(basePrompt, {
    style: pStyle,
    lighting: pLighting,
    mood: pMood,
    aspect: pAspect,
    detailBoost,
  });

  const savePromptToHistory = () => {
    const next = [enhanced.enhanced, ...promptHistory.filter((x) => x !== enhanced.enhanced)].slice(0, 10);
    setPromptHistory(next);
    localStorage.setItem('kroma_prompt_history', JSON.stringify(next));
    navigator.clipboard?.writeText(enhanced.enhanced).catch(() => {});
    onShowToast('Enhanced prompt copied & saved locally!');
  };

  const pickFolder = async () => {
    const handle = await pickLocalDirectory();
    if (handle) {
      onSetDirHandle(handle, handle.name);
      onShowToast(`Connected local folder: ${handle.name}`);
      const items = await listFilesInDirectory(handle);
      setDiskFiles(items);
    } else {
      onShowToast('Folder picker cancelled or not supported in this browser.');
    }
  };

  const filteredVirtual = virtualFiles.filter((f) =>
    f.name.toLowerCase().includes(fileQuery.trim().toLowerCase())
  );
  const filteredDisk = diskFiles.filter((f) =>
    f.name.toLowerCase().includes(fileQuery.trim().toLowerCase())
  );

  return (
    <div className="flex-1 flex min-h-0 overflow-hidden bg-studio-bg">
      {/* Sidebar tabs */}
      <aside className="w-56 shrink-0 bg-studio-panel border-r border-studio-border p-3 space-y-1 overflow-y-auto">
        <div className="text-[10px] font-bold uppercase tracking-wider text-studio-muted px-2 mb-2">
          Desktop Hub
        </div>
        {HUB_TABS.map(({ id, label, icon: Icon }) => {
          const active = activeTab === id;
          return (
            <button
              key={id}
              onClick={() => setActiveTab(id)}
              className={`w-full flex items-center gap-2.5 px-3 py-2.5 rounded-xl text-xs font-semibold transition ${
                active
                  ? 'bg-studio-accent/15 text-studio-accent border border-studio-accent/30'
                  : 'text-studio-muted hover:text-studio-text hover:bg-studio-hover border border-transparent'
              }`}
            >
              <Icon className="w-4 h-4 shrink-0" />
              <span className="truncate">{label}</span>
            </button>
          );
        })}
      </aside>

      {/* Main Content */}
      <main className="flex-1 overflow-y-auto p-6 sm:p-8">
        <div className="max-w-4xl mx-auto space-y-6">
          {/* SCREEN RECORDER */}
          {activeTab === 'recorder' && (
            <div className="space-y-5">
              <div>
                <h1 className="text-2xl font-extrabold">Screen Recording</h1>
                <p className="text-sm text-studio-muted mt-1">
                  Record your screen, window, or browser tab directly to local WebM storage — no upload.
                </p>
              </div>
              <div className="rounded-3xl bg-studio-panel border border-studio-border p-6 space-y-4">
                <div className="flex flex-wrap items-center justify-between gap-4">
                  <div className="flex items-center gap-3">
                    <div
                      className={`w-11 h-11 rounded-2xl flex items-center justify-center ${
                        recActive ? 'bg-red-500/20 text-red-400 animate-pulse' : 'bg-studio-offline/15 text-studio-offline'
                      }`}
                    >
                      <Monitor className="w-5 h-5" />
                    </div>
                    <div>
                      <div className="font-bold text-sm">{recActive ? 'Recording Active' : 'Ready to Record'}</div>
                      <div className="font-mono text-xs text-studio-muted">{formatTime(recElapsed)}</div>
                    </div>
                  </div>
                  <div className="flex items-center gap-3">
                    <label className="text-xs flex items-center gap-1.5 cursor-pointer">
                      <input
                        type="checkbox"
                        checked={recMic}
                        onChange={(e) => setRecMic(e.target.checked)}
                        className="accent-[var(--accent)]"
                      />
                      Include Mic Audio
                    </label>
                    {!recActive ? (
                      <button
                        onClick={startScreenRecording}
                        className="studio-btn-primary px-5 py-2.5 rounded-xl text-xs flex items-center gap-2"
                      >
                        <Circle className="w-3.5 h-3.5 fill-current" /> Start Recording
                      </button>
                    ) : (
                      <button
                        onClick={stopScreenRecording}
                        className="px-5 py-2.5 rounded-xl bg-red-500 hover:bg-red-600 text-white text-xs font-bold flex items-center gap-2"
                      >
                        <Square className="w-3.5 h-3.5 fill-current" /> Stop
                      </button>
                    )}
                  </div>
                </div>

                {recordedUrl && recordedBlob && (
                  <div className="space-y-3 pt-4 border-t border-studio-border">
                    <video src={recordedUrl} controls className="w-full rounded-2xl bg-black max-h-[380px]" />
                    <div className="flex flex-wrap gap-2">
                      <button
                        onClick={() => triggerDownload(recordedBlob, `kroma-screen-${Date.now()}.webm`)}
                        className="studio-btn-primary px-4 py-2 rounded-xl text-xs flex items-center gap-1.5"
                      >
                        <Download className="w-3.5 h-3.5" /> Download ({formatBytes(recordedBlob.size)})
                      </button>
                      <button
                        onClick={() => onSendRecordingToVideoLab(recordedBlob, `screen-${Date.now()}.webm`)}
                        className="px-4 py-2 rounded-xl bg-studio-card hover:bg-studio-hover border border-studio-border text-xs font-semibold"
                      >
                        Send to Video Lab →
                      </button>
                    </div>
                  </div>
                )}
              </div>
            </div>
          )}

          {/* VOICE TRANSCRIPTION */}
          {activeTab === 'voice' && (
            <div className="space-y-5">
              <div>
                <h1 className="text-2xl font-extrabold">Voice Transcription</h1>
                <p className="text-sm text-studio-muted mt-1">{voiceNoteStatus}</p>
              </div>
              <div className="rounded-3xl bg-studio-panel border border-studio-border p-6 space-y-4">
                <canvas
                  ref={waveCanvasRef}
                  width={680}
                  height={80}
                  className="w-full h-20 rounded-xl bg-studio-bg border border-studio-border"
                />
                <div className="flex flex-wrap gap-2">
                  {!listening ? (
                    <button
                      onClick={startVoice}
                      className="studio-btn-primary px-4 py-2 rounded-xl text-xs flex items-center gap-2"
                    >
                      <Mic className="w-4 h-4" /> Start Dictation
                    </button>
                  ) : (
                    <button
                      onClick={stopVoice}
                      className="px-4 py-2 rounded-xl bg-red-500 text-white text-xs font-bold flex items-center gap-2"
                    >
                      <MicOff className="w-4 h-4" /> Stop Listening
                    </button>
                  )}
                  <button
                    onClick={() => exportTranscript('srt')}
                    disabled={transcriptLines.length === 0}
                    className="px-3.5 py-2 rounded-xl bg-studio-card border border-studio-border text-xs font-semibold disabled:opacity-40"
                  >
                    Export SRT
                  </button>
                  <button
                    onClick={() => exportTranscript('txt')}
                    disabled={transcriptLines.length === 0}
                    className="px-3.5 py-2 rounded-xl bg-studio-card border border-studio-border text-xs font-semibold disabled:opacity-40"
                  >
                    Export TXT
                  </button>
                </div>

                <div className="flex gap-2">
                  <input
                    value={manualNote}
                    onChange={(e) => setManualNote(e.target.value)}
                    onKeyDown={(e) => {
                      if (e.key === 'Enter' && manualNote.trim()) {
                        setTranscriptLines((p) => [
                          ...p,
                          { id: uid('tr'), timeSec: p.length * 4, text: manualNote.trim() },
                        ]);
                        setManualNote('');
                      }
                    }}
                    placeholder="Type a caption line and press Enter…"
                    className="flex-1 bg-studio-bg border border-studio-border rounded-xl px-3 py-2 text-xs outline-none"
                  />
                  <button
                    onClick={() => {
                      if (!manualNote.trim()) return;
                      setTranscriptLines((p) => [
                        ...p,
                        { id: uid('tr'), timeSec: p.length * 4, text: manualNote.trim() },
                      ]);
                      setManualNote('');
                    }}
                    className="px-3 py-2 rounded-xl bg-studio-card border border-studio-border text-xs font-semibold"
                  >
                    Add Line
                  </button>
                </div>

                <div className="space-y-2 max-h-64 overflow-y-auto">
                  {transcriptLines.map((line) => (
                    <div
                      key={line.id}
                      className="flex items-center gap-2 p-2.5 rounded-xl bg-studio-bg border border-studio-border"
                    >
                      <span className="text-[10px] font-mono text-studio-offline w-14 shrink-0">
                        {formatTime(line.timeSec)}
                      </span>
                      <input
                        value={line.text}
                        onChange={(e) =>
                          setTranscriptLines((p) =>
                            p.map((x) => (x.id === line.id ? { ...x, text: e.target.value } : x))
                          )
                        }
                        className="flex-1 bg-transparent text-xs outline-none"
                      />
                      <button
                        onClick={() => onSendTranscriptToTextLayer(line.text)}
                        className="text-[10px] font-semibold px-2 py-1 rounded bg-studio-card hover:bg-studio-hover border border-studio-border"
                      >
                        Use as Text
                      </button>
                      <button
                        onClick={() => setTranscriptLines((p) => p.filter((x) => x.id !== line.id))}
                        className="text-studio-muted hover:text-red-400"
                      >
                        <Trash2 className="w-3.5 h-3.5" />
                      </button>
                    </div>
                  ))}
                </div>
              </div>
            </div>
          )}

          {/* LOCAL PROMPT ENHANCEMENT */}
          {activeTab === 'prompt' && (
            <div className="space-y-5">
              <div>
                <h1 className="text-2xl font-extrabold">Local Prompt Enhancer</h1>
                <p className="text-sm text-studio-muted mt-1">
                  Enrich creative prompts with style, lighting, lens &amp; negative tokens — 100% rule-based offline.
                </p>
              </div>
              <div className="rounded-3xl bg-studio-panel border border-studio-border p-6 space-y-4">
                <textarea
                  rows={3}
                  value={basePrompt}
                  onChange={(e) => setBasePrompt(e.target.value)}
                  className="w-full bg-studio-bg border border-studio-border rounded-xl p-3 text-sm outline-none focus:border-studio-accent"
                  placeholder="Describe your idea…"
                />
                <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 text-xs">
                  <div>
                    <label className="text-studio-muted font-semibold block mb-1">Style</label>
                    <select
                      value={pStyle}
                      onChange={(e) => setPStyle(e.target.value as PromptStyle)}
                      className="w-full bg-studio-bg border border-studio-border rounded-xl px-2.5 py-2"
                    >
                      <option value="photographic">Photographic</option>
                      <option value="cinematic">Cinematic</option>
                      <option value="anime">Anime</option>
                      <option value="3d-render">3D Render</option>
                      <option value="product">Product</option>
                      <option value="minimal-poster">Minimal Poster</option>
                    </select>
                  </div>
                  <div>
                    <label className="text-studio-muted font-semibold block mb-1">Lighting</label>
                    <select
                      value={pLighting}
                      onChange={(e) => setPLighting(e.target.value as typeof pLighting)}
                      className="w-full bg-studio-bg border border-studio-border rounded-xl px-2.5 py-2"
                    >
                      <option value="golden">Golden Hour</option>
                      <option value="neon">Neon Bicolor</option>
                      <option value="soft">Soft Daylight</option>
                      <option value="dramatic">Dramatic Side</option>
                      <option value="studio">Studio Softbox</option>
                    </select>
                  </div>
                  <div>
                    <label className="text-studio-muted font-semibold block mb-1">Mood</label>
                    <select
                      value={pMood}
                      onChange={(e) => setPMood(e.target.value as typeof pMood)}
                      className="w-full bg-studio-bg border border-studio-border rounded-xl px-2.5 py-2"
                    >
                      <option value="warm">Warm</option>
                      <option value="vivid">Vivid</option>
                      <option value="moody">Moody</option>
                      <option value="cool">Cool</option>
                      <option value="retro">Retro Film</option>
                    </select>
                  </div>
                  <div>
                    <label className="text-studio-muted font-semibold block mb-1">Frame Ratio</label>
                    <select
                      value={pAspect}
                      onChange={(e) => setPAspect(e.target.value)}
                      className="w-full bg-studio-bg border border-studio-border rounded-xl px-2.5 py-2"
                    >
                      <option value="16:9">16:9</option>
                      <option value="4:5">4:5</option>
                      <option value="1:1">1:1</option>
                      <option value="9:16">9:16</option>
                    </select>
                  </div>
                </div>
                <label className="text-xs flex items-center gap-2 cursor-pointer">
                  <input
                    type="checkbox"
                    checked={detailBoost}
                    onChange={(e) => setDetailBoost(e.target.checked)}
                    className="accent-[var(--accent)]"
                  />
                  Include composition &amp; focus boosters
                </label>

                <div className="p-4 rounded-2xl bg-studio-bg border border-studio-offline/30 space-y-2">
                  <div className="flex items-center justify-between">
                    <span className="text-[11px] font-bold uppercase text-studio-offline">
                      Enhanced Prompt
                    </span>
                    <span className="text-[11px] font-mono px-2 py-0.5 rounded-full bg-studio-offline/15 text-studio-offline">
                      Quality Score: {enhanced.score}/100
                    </span>
                  </div>
                  <p className="text-sm leading-relaxed">{enhanced.enhanced}</p>
                  <div className="text-[11px] text-studio-muted pt-2 border-t border-studio-border">
                    <strong>Negative:</strong> {enhanced.negative}
                  </div>
                  <button
                    onClick={savePromptToHistory}
                    className="studio-btn-primary px-4 py-2 rounded-xl text-xs inline-flex items-center gap-1.5 mt-2"
                  >
                    <Copy className="w-3.5 h-3.5" /> Copy &amp; Save Locally
                  </button>
                </div>

                {promptHistory.length > 0 && (
                  <div className="space-y-1.5">
                    <div className="text-[11px] font-bold uppercase text-studio-muted">Recent Prompts</div>
                    {promptHistory.slice(0, 4).map((p, i) => (
                      <div key={i} className="text-xs p-2 rounded-xl bg-studio-bg border border-studio-border truncate">
                        {p}
                      </div>
                    ))}
                  </div>
                )}
              </div>
            </div>
          )}

          {/* SMART SUGGESTIONS */}
          {activeTab === 'smart' && (
            <div className="space-y-5">
              <div className="flex items-center justify-between gap-4">
                <div>
                  <h1 className="text-2xl font-extrabold">Smart Editing Suggestions</h1>
                  <p className="text-sm text-studio-muted mt-1">
                    Analyzes your active Photo Studio canvas pixels locally — zero cloud AI needed.
                  </p>
                </div>
                <button
                  onClick={() => {
                    if (canvasRefOut.current) {
                      setSuggestions(
                        generateSmartSuggestions(canvasRefOut.current, projectWidth, projectHeight)
                      );
                      onShowToast('Re-analyzed active canvas pixels');
                    }
                  }}
                  className="studio-btn-primary px-4 py-2 rounded-xl text-xs shrink-0"
                >
                  Re-Scan Canvas
                </button>
              </div>
              <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
                {suggestions.length === 0 ? (
                  <div className="col-span-2 p-8 rounded-2xl border border-dashed border-studio-border text-center text-sm text-studio-muted">
                    Open a photo inside Photo Studio first, then click Re-Scan Canvas.
                  </div>
                ) : (
                  suggestions.map((s) => (
                    <div
                      key={s.id}
                      className="p-4 rounded-2xl bg-studio-panel border border-studio-border flex flex-col justify-between gap-3"
                    >
                      <div>
                        <span className="text-[10px] font-mono uppercase px-2 py-0.5 rounded bg-studio-offline/15 text-studio-offline">
                          {s.severity}
                        </span>
                        <h3 className="font-bold text-sm mt-2">{s.title}</h3>
                        <p className="text-xs text-studio-muted mt-1">{s.reason}</p>
                      </div>
                      <button
                        onClick={() => onApplySmartPatch(s.patch)}
                        className="w-full py-2 rounded-xl bg-studio-card hover:bg-studio-hover border border-studio-border text-xs font-semibold flex items-center justify-center gap-1.5"
                      >
                        <Sparkles className="w-3.5 h-3.5 text-studio-accent" /> Apply One-Click Fix
                      </button>
                    </div>
                  ))
                )}
              </div>
            </div>
          )}

          {/* LOCAL FILE MANAGEMENT */}
          {activeTab === 'files' && (
            <div className="space-y-5">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div>
                  <h1 className="text-2xl font-extrabold">Local File Manager</h1>
                  <p className="text-sm text-studio-muted mt-1">
                    Access local device folders directly or store files inside your offline IndexedDB vault.
                  </p>
                </div>
                <div className="flex gap-2">
                  <input
                    ref={vFileInputRef}
                    type="file"
                    multiple
                    className="hidden"
                    onChange={(e) => {
                      if (e.target.files) {
                        Array.from(e.target.files).forEach(onAddVirtualFile);
                      }
                      e.target.value = '';
                    }}
                  />
                  {supportsFileSystemAccess() && (
                    <button
                      onClick={pickFolder}
                      className="studio-btn-primary px-4 py-2 rounded-xl text-xs flex items-center gap-1.5"
                    >
                      <FolderOpen className="w-4 h-4" />
                      {dirHandle ? `Folder: ${dirHandle.name}` : 'Mount Local Folder'}
                    </button>
                  )}
                  <button
                    onClick={() => vFileInputRef.current?.click()}
                    className="px-4 py-2 rounded-xl bg-studio-card hover:bg-studio-hover border border-studio-border text-xs font-semibold flex items-center gap-1.5"
                  >
                    <Upload className="w-4 h-4" /> Add to Vault
                  </button>
                </div>
              </div>

              <div className="relative">
                <Search className="w-4 h-4 text-studio-muted absolute left-3 top-1/2 -translate-y-1/2" />
                <input
                  value={fileQuery}
                  onChange={(e) => setFileQuery(e.target.value)}
                  placeholder="Search local files…"
                  className="w-full bg-studio-panel border border-studio-border rounded-xl pl-9 pr-3 py-2 text-xs outline-none"
                />
              </div>

              {dirHandle && (
                <div className="space-y-2">
                  <div className="text-xs font-bold uppercase text-studio-muted flex items-center gap-1.5">
                    <HardDrive className="w-3.5 h-3.5 text-studio-offline" /> Mounted Folder: {dirHandle.name}
                  </div>
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                    {filteredDisk.map((df) => (
                      <div
                        key={df.name}
                        className="p-3 rounded-xl bg-studio-panel border border-studio-border flex items-center justify-between gap-2"
                      >
                        <div className="min-w-0">
                          <div className="text-xs font-semibold truncate">{df.name}</div>
                          <div className="text-[10px] font-mono text-studio-muted">
                            {formatBytes(df.size)}
                          </div>
                        </div>
                        {df.type.startsWith('image/') && (
                          <button
                            onClick={async () => {
                              const file = await df.handle.getFile();
                              const reader = new FileReader();
                              reader.onload = () => onOpenImageDataUrl(String(reader.result), df.name);
                              reader.readAsDataURL(file);
                            }}
                            className="text-[10px] font-semibold px-2 py-1 rounded-lg bg-studio-card border border-studio-border"
                          >
                            Edit
                          </button>
                        )}
                      </div>
                    ))}
                  </div>
                </div>
              )}

              <div className="space-y-2">
                <div className="text-xs font-bold uppercase text-studio-muted">
                  Offline Vault Files ({filteredVirtual.length})
                </div>
                {filteredVirtual.length === 0 ? (
                  <div className="p-8 rounded-2xl border border-dashed border-studio-border text-center text-xs text-studio-muted">
                    No files stored in the vault yet.
                  </div>
                ) : (
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                    {filteredVirtual.map((vf) => (
                      <div
                        key={vf.id}
                        className="p-3 rounded-xl bg-studio-panel border border-studio-border flex items-center gap-3"
                      >
                        <div className="w-10 h-10 rounded-lg bg-studio-bg border border-studio-border flex items-center justify-center overflow-hidden shrink-0">
                          {vf.mimeType.startsWith('image/') ? (
                            <img src={vf.dataUrl} alt="" className="w-full h-full object-cover" />
                          ) : (
                            <FileImage className="w-4 h-4 text-studio-muted" />
                          )}
                        </div>
                        <div className="min-w-0 flex-1">
                          <div className="text-xs font-semibold truncate">{vf.name}</div>
                          <div className="text-[10px] font-mono text-studio-muted">
                            {formatBytes(vf.size)}
                          </div>
                        </div>
                        {vf.mimeType.startsWith('image/') && (
                          <button
                            onClick={() => onOpenImageDataUrl(vf.dataUrl, vf.name)}
                            className="text-[10px] font-semibold px-2 py-1 rounded-lg bg-studio-card border border-studio-border"
                          >
                            Open
                          </button>
                        )}
                        <button
                          onClick={() => onDeleteVirtualFile(vf.id)}
                          className="text-studio-muted hover:text-red-400"
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                        </button>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            </div>
          )}

          {/* AUTOMATIC LOCAL SAVING */}
          {activeTab === 'autosave' && (
            <div className="space-y-5">
              <div>
                <h1 className="text-2xl font-extrabold">Automatic Local Saving</h1>
                <p className="text-sm text-studio-muted mt-1">
                  Automatically persist projects to IndexedDB and optionally write finished exports to a selected folder.
                </p>
              </div>
              <div className="rounded-3xl bg-studio-panel border border-studio-border p-6 space-y-4">
                <label className="flex items-center justify-between cursor-pointer">
                  <div>
                    <div className="text-sm font-bold">Enable Auto-Save</div>
                    <div className="text-xs text-studio-muted">Saves active project snapshot locally</div>
                  </div>
                  <input
                    type="checkbox"
                    checked={autoSave.enabled}
                    onChange={(e) => onUpdateAutoSave({ ...autoSave, enabled: e.target.checked })}
                    className="w-5 h-5 accent-[var(--accent)]"
                  />
                </label>

                <div>
                  <label className="text-xs font-semibold text-studio-muted block mb-1.5">
                    Auto-Save Interval
                  </label>
                  <div className="grid grid-cols-4 gap-2">
                    {[
                      { v: 30, l: '30 sec' },
                      { v: 60, l: '1 min' },
                      { v: 120, l: '2 min' },
                      { v: 300, l: '5 min' },
                    ].map((opt) => (
                      <button
                        key={opt.v}
                        onClick={() => onUpdateAutoSave({ ...autoSave, intervalSec: opt.v })}
                        className={`py-2 rounded-xl border text-xs font-semibold ${
                          autoSave.intervalSec === opt.v
                            ? 'bg-studio-accent/20 border-studio-accent'
                            : 'bg-studio-bg border-studio-border text-studio-muted'
                        }`}
                      >
                        {opt.l}
                      </button>
                    ))}
                  </div>
                </div>

                <div className="pt-3 border-t border-studio-border flex flex-wrap items-center justify-between gap-3">
                  <div>
                    <div className="text-sm font-bold">Local Target Folder</div>
                    <div className="text-xs text-studio-offline font-mono mt-0.5">
                      {dirHandle ? `Connected: ${dirHandle.name}` : autoSave.folderName}
                    </div>
                  </div>
                  {supportsFileSystemAccess() ? (
                    <button
                      onClick={pickFolder}
                      className="studio-btn-primary px-4 py-2 rounded-xl text-xs"
                    >
                      Select Local Folder
                    </button>
                  ) : (
                    <span className="text-xs text-studio-muted">Using IndexedDB fallback</span>
                  )}
                </div>

                {autoSave.lastSavedAt && (
                  <div className="text-xs font-mono text-studio-muted pt-2 border-t border-studio-border">
                    Last local snapshot: {new Date(autoSave.lastSavedAt).toLocaleTimeString()}
                  </div>
                )}
              </div>
            </div>
          )}

          {/* OFFLINE VS CLOUD MATRIX (CATEGORY D) */}
          {activeTab === 'matrix' && (
            <div className="space-y-5">
              <div>
                <h1 className="text-2xl font-extrabold">Offline vs Internet-Required Matrix</h1>
                <p className="text-sm text-studio-muted mt-1">
                  Honest breakdown based on Picsart&apos;s Windows Photo Editor &amp; Mac/Windows AI Playground
                  documentation. Android offline parity is not guaranteed for every item.
                </p>
              </div>
              {(['A', 'B', 'C', 'D'] as const).map((cat) => {
                const items = FEATURES_MATRIX.filter((f) => f.category === cat);
                const title =
                  cat === 'A'
                    ? 'A. Photo Editing Features (30 Offline)'
                    : cat === 'B'
                    ? 'B. Video Editing Features (10 Local)'
                    : cat === 'C'
                    ? 'C. Additional Offline Desktop Features (6)'
                    : 'D. Features That Generally Require Internet (15)';
                return (
                  <div key={cat} className="rounded-2xl bg-studio-panel border border-studio-border p-5">
                    <h2
                      className={`text-sm font-extrabold mb-3 ${
                        cat === 'D' ? 'text-amber-400' : 'text-studio-offline'
                      }`}
                    >
                      {title}
                    </h2>
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                      {items.map((item) => (
                        <div
                          key={item.name}
                          className="p-2.5 rounded-xl bg-studio-bg border border-studio-border flex items-start gap-2"
                        >
                          {item.offline ? (
                            <CheckCircle2 className="w-4 h-4 text-studio-offline shrink-0 mt-0.5" />
                          ) : (
                            <CloudOff className="w-4 h-4 text-amber-400 shrink-0 mt-0.5" />
                          )}
                          <div className="min-w-0">
                            <div className="text-xs font-bold">{item.name}</div>
                            <div className="text-[11px] text-studio-muted">{item.description}</div>
                          </div>
                        </div>
                      ))}
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </div>
      </main>
    </div>
  );
};
