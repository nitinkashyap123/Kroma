import React, { useRef } from 'react';
import {
  CheckCircle2,
  CloudOff,
  Copy,
  FileJson,
  Film,
  FolderOpen,
  ImagePlus,
  Layers,
  Mic,
  Monitor,
  Plus,
  Sparkles,
  Trash2,
  Wand2,
} from 'lucide-react';
import { CANVAS_SIZE_PRESETS } from '../data/filters';
import { FEATURES_MATRIX } from '../data/featuresMatrix';
import { PhotoToolTab, StudioProject, WorkspaceMode } from '../types/studio';

interface HomeViewProps {
  projects: StudioProject[];
  currentProjectId: string;
  onOpenProject: (p: StudioProject) => void;
  onDeleteProject: (id: string) => void;
  onDuplicateProject: (p: StudioProject) => void;
  onCreateProject: (name: string, w: number, h: number, theme?: 'sunset' | 'neon' | 'coastal' | 'minimal') => void;
  onImportImageToNew: (file: File) => void;
  onImportProjectJson: (file: File) => void;
  onNavigate: (mode: WorkspaceMode, tool?: PhotoToolTab, subTab?: string) => void;
}

export const HomeView: React.FC<HomeViewProps> = ({
  projects,
  currentProjectId,
  onOpenProject,
  onDeleteProject,
  onDuplicateProject,
  onCreateProject,
  onImportImageToNew,
  onImportProjectJson,
  onNavigate,
}) => {
  const imgRef = useRef<HTMLInputElement>(null);
  const jsonRef = useRef<HTMLInputElement>(null);

  const countA = FEATURES_MATRIX.filter((f) => f.category === 'A').length;
  const countB = FEATURES_MATRIX.filter((f) => f.category === 'B').length;
  const countC = FEATURES_MATRIX.filter((f) => f.category === 'C').length;
  const countD = FEATURES_MATRIX.filter((f) => f.category === 'D').length;

  return (
    <div className="h-full overflow-y-auto bg-studio-bg">
      <input
        ref={imgRef}
        type="file"
        accept="image/*"
        className="hidden"
        onChange={(e) => {
          const f = e.target.files?.[0];
          if (f) onImportImageToNew(f);
          e.target.value = '';
        }}
      />
      <input
        ref={jsonRef}
        type="file"
        accept=".json,.kroma.json"
        className="hidden"
        onChange={(e) => {
          const f = e.target.files?.[0];
          if (f) onImportProjectJson(f);
          e.target.value = '';
        }}
      />

      <div className="max-w-7xl mx-auto px-4 sm:px-8 py-8 space-y-8">
        {/* Hero */}
        <section className="relative rounded-3xl overflow-hidden border border-studio-border bg-studio-panel p-6 sm:p-9">
          <div className="absolute -right-24 -top-24 w-96 h-96 rounded-full accent-gradient opacity-15 blur-3xl pointer-events-none" />
          <div className="absolute right-20 bottom-0 w-72 h-72 rounded-full bg-studio-offline opacity-10 blur-3xl pointer-events-none" />

          <div className="relative flex flex-col lg:flex-row lg:items-center justify-between gap-6">
            <div className="max-w-2xl">
              <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-studio-offline/15 border border-studio-offline/30 text-studio-offline text-xs font-semibold mb-4">
                <CheckCircle2 className="w-3.5 h-3.5" />
                Offline-First Desktop Creative Suite • Zero Uploads Required
              </div>
              <h1 className="text-3xl sm:text-5xl font-extrabold tracking-tight leading-[1.08]">
                Create anything in <span className="accent-text">Kroma</span>
              </h1>
              <p className="text-sm sm:text-base text-studio-muted mt-3 max-w-xl">
                Photo layers, masks, curves, vectors, filters, local video collage &amp; compression,
                screen recording, voice transcription, prompt enhancement, smart pixel fixes, and
                batch tools — all processed right on your device.
              </p>

              <div className="flex flex-wrap gap-2.5 mt-6">
                <button
                  onClick={() => imgRef.current?.click()}
                  className="studio-btn-primary px-5 py-2.5 rounded-xl text-sm flex items-center gap-2"
                >
                  <ImagePlus className="w-4 h-4" />
                  Open Local Photo
                </button>
                <button
                  onClick={() => onNavigate('video')}
                  className="px-4 py-2.5 rounded-xl bg-studio-card hover:bg-studio-hover border border-studio-border text-sm font-semibold flex items-center gap-2 transition"
                >
                  <Film className="w-4 h-4 text-studio-accent" />
                  Video Lab
                </button>
                <button
                  onClick={() => onNavigate('hub', undefined, 'recorder')}
                  className="px-4 py-2.5 rounded-xl bg-studio-card hover:bg-studio-hover border border-studio-border text-sm font-semibold flex items-center gap-2 transition"
                >
                  <Monitor className="w-4 h-4 text-studio-offline" />
                  Record Screen
                </button>
                <button
                  onClick={() => jsonRef.current?.click()}
                  className="px-4 py-2.5 rounded-xl bg-studio-card hover:bg-studio-hover border border-studio-border text-sm font-semibold flex items-center gap-2 transition"
                >
                  <FileJson className="w-4 h-4 text-studio-muted" />
                  Import Project
                </button>
              </div>
            </div>

            {/* Compact Offline Capability Summary */}
            <div className="grid grid-cols-2 gap-2.5 shrink-0 w-full lg:w-80">
              <button
                onClick={() => onNavigate('photo')}
                className="p-4 rounded-2xl bg-studio-bg/80 border border-studio-border hover:border-studio-accent/50 text-left transition"
              >
                <div className="text-2xl font-black text-studio-text">{countA}</div>
                <div className="text-xs font-semibold mt-0.5">Photo Features</div>
                <div className="text-[10px] text-studio-offline font-mono mt-1">100% OFFLINE</div>
              </button>
              <button
                onClick={() => onNavigate('video')}
                className="p-4 rounded-2xl bg-studio-bg/80 border border-studio-border hover:border-studio-accent/50 text-left transition"
              >
                <div className="text-2xl font-black text-studio-text">{countB}</div>
                <div className="text-xs font-semibold mt-0.5">Video Features</div>
                <div className="text-[10px] text-studio-offline font-mono mt-1">LOCAL RENDER</div>
              </button>
              <button
                onClick={() => onNavigate('hub')}
                className="p-4 rounded-2xl bg-studio-bg/80 border border-studio-border hover:border-studio-accent/50 text-left transition"
              >
                <div className="text-2xl font-black text-studio-text">{countC}</div>
                <div className="text-xs font-semibold mt-0.5">Desktop Tools</div>
                <div className="text-[10px] text-studio-offline font-mono mt-1">ON-DEVICE</div>
              </button>
              <button
                onClick={() => onNavigate('hub', undefined, 'matrix')}
                className="p-4 rounded-2xl bg-studio-bg/80 border border-studio-border hover:border-amber-400/50 text-left transition"
              >
                <div className="text-2xl font-black text-amber-400">{countD}</div>
                <div className="text-xs font-semibold mt-0.5">Cloud-Only Noted</div>
                <div className="text-[10px] text-amber-400 font-mono mt-1 flex items-center gap-1">
                  <CloudOff className="w-3 h-3" /> CLEARLY LISTED
                </div>
              </button>
            </div>
          </div>
        </section>

        {/* Quick Launch Tools */}
        <section>
          <h2 className="text-sm font-bold uppercase tracking-wider text-studio-muted mb-3">
            Quick Start Studios
          </h2>
          <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-6 gap-3">
            {[
              { label: 'Photo Editor', desc: 'Layers & masks', icon: Sparkles, color: '#FF5D3A', go: () => onNavigate('photo', 'adjust') },
              { label: 'Video Collage', desc: 'Merge & compress', icon: Film, color: '#FF9B26', go: () => onNavigate('video') },
              { label: 'Voice Notes', desc: 'Mic & SRT export', icon: Mic, color: '#19D3B0', go: () => onNavigate('hub', undefined, 'voice') },
              { label: 'Prompt Enhancer', desc: 'Local rules', icon: Wand2, color: '#3B82F6', go: () => onNavigate('hub', undefined, 'prompt') },
              { label: 'Local Files', desc: 'Folder browser', icon: FolderOpen, color: '#A855F7', go: () => onNavigate('hub', undefined, 'files') },
              { label: 'Batch Export', desc: 'Resize & ZIP', icon: Layers, color: '#EC4899', go: () => onNavigate('batch') },
            ].map((card) => (
              <button
                key={card.label}
                onClick={card.go}
                className="group p-4 rounded-2xl bg-studio-panel border border-studio-border hover:border-studio-accent/50 text-left transition hover:-translate-y-0.5"
              >
                <div
                  className="w-9 h-9 rounded-xl flex items-center justify-center mb-3"
                  style={{ backgroundColor: `${card.color}22`, color: card.color }}
                >
                  <card.icon className="w-4.5 h-4.5" />
                </div>
                <div className="text-sm font-bold">{card.label}</div>
                <div className="text-xs text-studio-muted mt-0.5">{card.desc}</div>
              </button>
            ))}
          </div>
        </section>

        {/* Starter Templates */}
        <section>
          <div className="flex items-center justify-between mb-3">
            <h2 className="text-sm font-bold uppercase tracking-wider text-studio-muted">
              Start From Offline Artwork or Canvas Size
            </h2>
          </div>
          <div className="grid grid-cols-2 lg:grid-cols-4 gap-3 mb-3">
            {[
              { title: 'Sunset Ridge', theme: 'sunset' as const, w: 1200, h: 800, grad: 'from-[#5E2B5D] via-[#E05A47] to-[#FFAE42]' },
              { title: 'Cyber Gradient', theme: 'neon' as const, w: 1200, h: 800, grad: 'from-[#070B19] via-[#FF5D3A] to-[#19D3B0]' },
              { title: 'Coastal Breeze', theme: 'coastal' as const, w: 1200, h: 800, grad: 'from-[#4FA8D5] via-[#19B5A8] to-[#F2D2A9]' },
              { title: 'Minimal Poster', theme: 'minimal' as const, w: 1080, h: 1350, grad: 'from-[#ECEEF5] via-[#FF5D3A] to-[#111827]' },
            ].map((tpl) => (
              <button
                key={tpl.title}
                onClick={() => onCreateProject(tpl.title, tpl.w, tpl.h, tpl.theme)}
                className="group relative rounded-2xl overflow-hidden border border-studio-border h-32 text-left transition hover:scale-[1.01]"
              >
                <div className={`absolute inset-0 bg-gradient-to-br ${tpl.grad}`} />
                <div className="absolute inset-0 bg-black/25 group-hover:bg-black/10 transition" />
                <div className="relative h-full p-4 flex flex-col justify-end text-white">
                  <div className="font-bold text-sm drop-shadow">{tpl.title}</div>
                  <div className="text-[11px] opacity-85 font-mono">
                    {tpl.w} × {tpl.h}
                  </div>
                </div>
              </button>
            ))}
          </div>

          <div className="flex flex-wrap gap-2">
            {CANVAS_SIZE_PRESETS.map((preset) => (
              <button
                key={preset.label}
                onClick={() => onCreateProject(preset.label, preset.w, preset.h)}
                className="px-3 py-1.5 rounded-xl bg-studio-panel hover:bg-studio-card border border-studio-border text-xs font-semibold flex items-center gap-1.5 transition"
              >
                <Plus className="w-3.5 h-3.5 text-studio-accent" />
                {preset.label}
                <span className="text-[10px] font-mono text-studio-muted">
                  {preset.w}×{preset.h}
                </span>
              </button>
            ))}
          </div>
        </section>

        {/* Saved Local Projects */}
        <section>
          <div className="flex items-center justify-between mb-3">
            <h2 className="text-sm font-bold uppercase tracking-wider text-studio-muted">
              Local Projects ({projects.length})
            </h2>
            <span className="text-[11px] text-studio-muted">Stored offline in IndexedDB</span>
          </div>

          {projects.length === 0 ? (
            <div className="rounded-2xl border border-dashed border-studio-border p-10 text-center text-sm text-studio-muted">
              No saved local projects yet. Open a photo or pick a starter canvas above.
            </div>
          ) : (
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
              {projects.map((p) => (
                <div
                  key={p.id}
                  className={`group rounded-2xl bg-studio-panel border overflow-hidden transition ${
                    p.id === currentProjectId
                      ? 'border-studio-accent shadow-glow'
                      : 'border-studio-border hover:border-studio-accent/50'
                  }`}
                >
                  <button
                    onClick={() => onOpenProject(p)}
                    className="w-full h-36 canvas-checker relative overflow-hidden block"
                  >
                    {p.thumbnail ? (
                      <img
                        src={p.thumbnail}
                        alt={p.name}
                        className="w-full h-full object-cover group-hover:scale-105 transition duration-300"
                      />
                    ) : (
                      <div className="w-full h-full flex items-center justify-center text-xs text-studio-muted">
                        {p.layers.length} layers
                      </div>
                    )}
                    <span className="absolute top-2 right-2 text-[10px] font-mono px-2 py-0.5 rounded-full bg-black/65 text-white">
                      {p.width}×{p.height}
                    </span>
                  </button>
                  <div className="p-3 flex items-center justify-between gap-2">
                    <div className="min-w-0">
                      <div className="text-sm font-bold truncate">{p.name}</div>
                      <div className="text-[11px] text-studio-muted">
                        {p.layers.length} layer{p.layers.length === 1 ? '' : 's'} •{' '}
                        {new Date(p.updatedAt).toLocaleDateString()}
                      </div>
                    </div>
                    <div className="flex items-center gap-1 shrink-0">
                      <button
                        onClick={() => onDuplicateProject(p)}
                        className="p-1.5 rounded-lg hover:bg-studio-hover text-studio-muted hover:text-studio-text"
                        title="Duplicate"
                      >
                        <Copy className="w-3.5 h-3.5" />
                      </button>
                      <button
                        onClick={() => onDeleteProject(p.id)}
                        className="p-1.5 rounded-lg hover:bg-red-500/15 text-studio-muted hover:text-red-400"
                        title="Delete"
                      >
                        <Trash2 className="w-3.5 h-3.5" />
                      </button>
                    </div>
                  </div>
                </div>
              ))}
            </div>
          )}
        </section>
      </div>
    </div>
  );
};
