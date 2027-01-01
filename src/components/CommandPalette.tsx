import React, { useEffect, useMemo, useRef, useState } from 'react';
import { CloudOff, Search, WifiOff, ArrowRight, X } from 'lucide-react';
import { FEATURES_MATRIX } from '../data/featuresMatrix';
import { PhotoToolTab, WorkspaceMode } from '../types/studio';

interface CommandPaletteProps {
  open: boolean;
  onClose: () => void;
  onNavigate: (mode: WorkspaceMode, tool?: PhotoToolTab, subTab?: string) => void;
}

export const CommandPalette: React.FC<CommandPaletteProps> = ({ open, onClose, onNavigate }) => {
  const [query, setQuery] = useState('');
  const inputRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    if (open) {
      setQuery('');
      setTimeout(() => inputRef.current?.focus(), 20);
    }
  }, [open]);

  const results = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return FEATURES_MATRIX.slice(0, 18);
    return FEATURES_MATRIX.filter(
      (f) => f.name.toLowerCase().includes(q) || f.description.toLowerCase().includes(q)
    );
  }, [query]);

  if (!open) return null;

  return (
    <div
      className="fixed inset-0 z-50 flex items-start justify-center pt-[12vh] bg-black/65 backdrop-blur-sm p-4"
      onClick={onClose}
    >
      <div
        className="w-full max-w-xl bg-studio-panel border border-studio-border rounded-2xl shadow-2xl overflow-hidden"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center gap-3 px-4 py-3 border-b border-studio-border">
          <Search className="w-4 h-4 text-studio-muted" />
          <input
            ref={inputRef}
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Search any tool, filter, video feature, or offline status…"
            className="flex-1 bg-transparent text-sm outline-none placeholder:text-studio-muted"
          />
          <button
            onClick={onClose}
            className="p-1 rounded-lg hover:bg-studio-hover text-studio-muted"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="max-h-[56vh] overflow-y-auto p-2 space-y-1">
          {results.length === 0 && (
            <div className="py-10 text-center text-sm text-studio-muted">
              No matching feature found for "{query}".
            </div>
          )}
          {results.map((item) => (
            <button
              key={`${item.category}-${item.name}`}
              onClick={() => {
                if (item.action) {
                  onNavigate(item.action.mode, item.action.tool, item.action.subTab);
                } else {
                  onNavigate('hub', undefined, 'matrix');
                }
                onClose();
              }}
              className="w-full flex items-center justify-between gap-3 px-3 py-2.5 rounded-xl hover:bg-studio-card text-left transition group"
            >
              <div className="min-w-0">
                <div className="flex items-center gap-2">
                  <span className="text-sm font-semibold truncate">{item.name}</span>
                  <span
                    className={`text-[10px] font-mono px-1.5 py-0.5 rounded-md ${
                      item.offline
                        ? 'bg-studio-offline/15 text-studio-offline'
                        : 'bg-amber-500/15 text-amber-400'
                    }`}
                  >
                    {item.offline ? 'OFFLINE' : 'ONLINE ONLY'}
                  </span>
                </div>
                <p className="text-xs text-studio-muted truncate mt-0.5">{item.description}</p>
              </div>
              {item.offline ? (
                <ArrowRight className="w-4 h-4 text-studio-muted group-hover:text-studio-accent shrink-0" />
              ) : (
                <CloudOff className="w-4 h-4 text-amber-400/70 shrink-0" />
              )}
            </button>
          ))}
        </div>

        <div className="px-4 py-2 border-t border-studio-border flex items-center justify-between text-[11px] text-studio-muted">
          <span className="flex items-center gap-1.5">
            <WifiOff className="w-3.5 h-3.5 text-studio-offline" />
            46 offline capabilities ready locally
          </span>
          <span>ESC to close</span>
        </div>
      </div>
    </div>
  );
};
