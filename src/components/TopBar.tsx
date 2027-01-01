import React from 'react';
import {
  Command,
  Download,
  Film,
  Home,
  Image as ImageIcon,
  Layers,
  Palette,
  Redo2,
  Save,
  Sparkles,
  Undo2,
  Wifi,
  WifiOff,
  Wrench,
} from 'lucide-react';
import { StudioTheme, WorkspaceMode } from '../types/studio';

interface TopBarProps {
  mode: WorkspaceMode;
  setMode: (m: WorkspaceMode) => void;
  projectName: string;
  onRenameProject: (name: string) => void;
  canUndo: boolean;
  canRedo: boolean;
  onUndo: () => void;
  onRedo: () => void;
  onSaveProject: () => void;
  onOpenExport: () => void;
  onOpenPalette: () => void;
  isOnline: boolean;
  offlineSim: boolean;
  onToggleOfflineSim: () => void;
  theme: StudioTheme;
  onCycleTheme: () => void;
  lastSavedText: string | null;
}

const NAV_ITEMS: { id: WorkspaceMode; label: string; icon: React.ComponentType<{ className?: string }> }[] = [
  { id: 'home', label: 'Home', icon: Home },
  { id: 'photo', label: 'Photo Studio', icon: ImageIcon },
  { id: 'video', label: 'Video Lab', icon: Film },
  { id: 'hub', label: 'Desktop Hub', icon: Wrench },
  { id: 'batch', label: 'Batch & Tools', icon: Layers },
];

export const TopBar: React.FC<TopBarProps> = ({
  mode,
  setMode,
  projectName,
  onRenameProject,
  canUndo,
  canRedo,
  onUndo,
  onRedo,
  onSaveProject,
  onOpenExport,
  onOpenPalette,
  isOnline,
  offlineSim,
  onToggleOfflineSim,
  theme,
  onCycleTheme,
  lastSavedText,
}) => {
  const effectiveOffline = offlineSim || !isOnline;

  return (
    <header className="h-14 shrink-0 px-3 flex items-center justify-between gap-2 bg-studio-panel border-b border-studio-border select-none z-30">
      {/* Left: Brand & Project Title */}
      <div className="flex items-center gap-3 min-w-0">
        <button
          onClick={() => setMode('home')}
          className="flex items-center gap-2 group focus:outline-none shrink-0"
          title="Kroma Home"
        >
          <div className="w-8 h-8 rounded-xl accent-gradient flex items-center justify-center shadow-glow text-white font-black text-base tracking-tighter">
            K
          </div>
          <div className="leading-none hidden sm:block text-left">
            <div className="font-extrabold text-sm tracking-tight flex items-center gap-1">
              <span>Kroma</span>
              <span className="text-[10px] font-mono font-semibold px-1 py-0.5 rounded bg-studio-offline/15 text-studio-offline">
                LOCAL
              </span>
            </div>
            <div className="text-[10px] text-studio-muted mt-0.5">Offline Studio</div>
          </div>
        </button>

        {mode === 'photo' && (
          <div className="hidden lg:flex items-center gap-1.5 pl-3 border-l border-studio-border min-w-0">
            <input
              value={projectName}
              onChange={(e) => onRenameProject(e.target.value)}
              className="bg-transparent hover:bg-studio-card focus:bg-studio-card px-2 py-1 rounded-lg text-xs font-semibold outline-none w-40 truncate border border-transparent focus:border-studio-border transition"
              title="Rename project"
            />
            {lastSavedText && (
              <span className="text-[10px] text-studio-muted whitespace-nowrap">
                {lastSavedText}
              </span>
            )}
          </div>
        )}
      </div>

      {/* Center: Workspace Mode Switcher */}
      <nav className="flex items-center gap-1 bg-studio-bg/70 p-1 rounded-xl border border-studio-border overflow-x-auto max-w-full">
        {NAV_ITEMS.map(({ id, label, icon: Icon }) => {
          const active = mode === id;
          return (
            <button
              key={id}
              onClick={() => setMode(id)}
              className={`flex items-center gap-1.5 px-2.5 sm:px-3 py-1.5 rounded-lg text-xs font-semibold transition whitespace-nowrap ${
                active
                  ? 'bg-studio-card text-studio-text shadow-sm border border-studio-border'
                  : 'text-studio-muted hover:text-studio-text hover:bg-studio-hover/60 border border-transparent'
              }`}
            >
              <Icon className={`w-3.5 h-3.5 ${active ? 'text-studio-accent' : ''}`} />
              <span className="hidden md:inline">{label}</span>
            </button>
          );
        })}
      </nav>

      {/* Right: Studio Controls */}
      <div className="flex items-center gap-1.5 shrink-0">
        {mode === 'photo' && (
          <div className="hidden sm:flex items-center gap-0.5 mr-1">
            <button
              onClick={onUndo}
              disabled={!canUndo}
              className="p-2 rounded-lg hover:bg-studio-hover disabled:opacity-30 transition text-studio-text"
              title="Undo (Ctrl+Z)"
            >
              <Undo2 className="w-4 h-4" />
            </button>
            <button
              onClick={onRedo}
              disabled={!canRedo}
              className="p-2 rounded-lg hover:bg-studio-hover disabled:opacity-30 transition text-studio-text"
              title="Redo (Ctrl+Shift+Z)"
            >
              <Redo2 className="w-4 h-4" />
            </button>
          </div>
        )}

        <button
          onClick={onOpenPalette}
          className="hidden xl:flex items-center gap-2 px-2.5 py-1.5 rounded-lg bg-studio-card hover:bg-studio-hover border border-studio-border text-xs text-studio-muted transition"
          title="Command Palette (Ctrl+K)"
        >
          <Command className="w-3.5 h-3.5" />
          <span>Search</span>
          <kbd className="text-[10px] font-mono bg-studio-bg px-1 py-0.5 rounded border border-studio-border">
            Ctrl K
          </kbd>
        </button>

        <button
          onClick={onCycleTheme}
          className="p-2 rounded-lg hover:bg-studio-hover border border-transparent hover:border-studio-border transition text-studio-muted hover:text-studio-text"
          title={`Switch accent theme (current: ${theme})`}
        >
          <Palette className="w-4 h-4" />
        </button>

        <button
          onClick={onToggleOfflineSim}
          className={`flex items-center gap-1.5 px-2 py-1.5 rounded-lg text-[11px] font-semibold border transition ${
            effectiveOffline
              ? 'bg-studio-offline/15 text-studio-offline border-studio-offline/30'
              : 'bg-studio-card text-studio-muted border-studio-border hover:text-studio-text'
          }`}
          title={
            effectiveOffline
              ? 'Offline Mode active (click to toggle simulation)'
              : 'Online — Click to simulate 100% Offline Mode'
          }
        >
          {effectiveOffline ? <WifiOff className="w-3.5 h-3.5" /> : <Wifi className="w-3.5 h-3.5" />}
          <span className="hidden lg:inline">{effectiveOffline ? 'Offline' : 'Sim Offline'}</span>
        </button>

        {mode === 'photo' && (
          <>
            <button
              onClick={onSaveProject}
              className="p-2 rounded-lg bg-studio-card hover:bg-studio-hover border border-studio-border transition text-studio-text"
              title="Save project locally (Ctrl+S)"
            >
              <Save className="w-4 h-4" />
            </button>
            <button
              onClick={onOpenExport}
              className="studio-btn-primary flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs"
            >
              <Download className="w-3.5 h-3.5" />
              <span>Export</span>
            </button>
          </>
        )}

        {mode !== 'photo' && (
          <button
            onClick={() => setMode('photo')}
            className="studio-btn-primary hidden sm:flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs"
          >
            <Sparkles className="w-3.5 h-3.5" />
            <span>New Edit</span>
          </button>
        )}
      </div>
    </header>
  );
};
