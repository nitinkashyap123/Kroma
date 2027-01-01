import React, { useCallback, useEffect, useRef, useState } from 'react';
import { BatchAndTools } from './components/BatchAndTools';
import { CommandPalette } from './components/CommandPalette';
import { DesktopHub } from './components/DesktopHub';
import { ExportModal } from './components/ExportModal';
import { HomeView } from './components/HomeView';
import { PhotoEditor } from './components/PhotoEditor';
import { TopBar } from './components/TopBar';
import { VideoLab } from './components/VideoLab';
import {
  Adjustments,
  AutoSaveSettings,
  CustomPreset,
  DEFAULT_ADJUSTMENTS,
  DEFAULT_SELECTION_MASK,
  DEFAULT_WATERMARK,
  PersonalAsset,
  PhotoToolTab,
  StudioProject,
  StudioTheme,
  VideoClip,
  VirtualFileEntry,
  WorkspaceMode,
} from './types/studio';
import { generateThumbnail, measureTextLayerBox } from './utils/canvasRenderer';
import { createNewProject } from './utils/demoMedia';
import { writeBlobToDirectory } from './utils/fileSystem';
import { uid } from './utils/id';
import { storage } from './utils/storage';

const THEMES: StudioTheme[] = ['coral', 'cyan', 'emerald', 'light'];

export function App() {
  const [mode, setMode] = useState<WorkspaceMode>('home');
  const [photoTool, setPhotoTool] = useState<PhotoToolTab>('adjust');
  const [hubTab, setHubTab] = useState('recorder');
  const [theme, setTheme] = useState<StudioTheme>(() => {
    return (localStorage.getItem('kroma_theme') as StudioTheme) || 'coral';
  });

  const [projects, setProjects] = useState<StudioProject[]>([]);
  const [project, setProject] = useState<StudioProject>(() =>
    createNewProject('Sunset Edit', 1200, 800, 'sunset')
  );
  const [past, setPast] = useState<StudioProject[]>([]);
  const [future, setFuture] = useState<StudioProject[]>([]);

  const [presets, setPresets] = useState<CustomPreset[]>([]);
  const [assets, setAssets] = useState<PersonalAsset[]>([]);
  const [virtualFiles, setVirtualFiles] = useState<VirtualFileEntry[]>([]);
  const [videoClips, setVideoClips] = useState<VideoClip[]>([]);

  const [autoSave, setAutoSave] = useState<AutoSaveSettings>({
    enabled: true,
    intervalSec: 60,
    folderName: 'IndexedDB Local Vault',
    autoDownloadOnExport: false,
    lastSavedAt: null,
  });
  const [dirHandle, setDirHandle] = useState<FileSystemDirectoryHandle | null>(null);

  const [exportOpen, setExportOpen] = useState(false);
  const [paletteOpen, setPaletteOpen] = useState(false);
  const [isOnline, setIsOnline] = useState(() => navigator.onLine);
  const [offlineSim, setOfflineSim] = useState(false);
  const [toast, setToast] = useState<string | null>(null);

  const canvasRefOut = useRef<HTMLCanvasElement | null>(null);
  const toastTimerRef = useRef<number | null>(null);

  const showToast = useCallback((msg: string) => {
    setToast(msg);
    if (toastTimerRef.current) clearTimeout(toastTimerRef.current);
    toastTimerRef.current = window.setTimeout(() => setToast(null), 2800);
  }, []);

  // Sync theme attribute
  useEffect(() => {
    document.documentElement.setAttribute('data-theme', theme);
    localStorage.setItem('kroma_theme', theme);
  }, [theme]);

  // Network listeners
  useEffect(() => {
    const on = () => setIsOnline(true);
    const off = () => setIsOnline(false);
    window.addEventListener('online', on);
    window.addEventListener('offline', off);
    return () => {
      window.removeEventListener('online', on);
      window.removeEventListener('offline', off);
    };
  }, []);

  // Initial IndexedDB hydration
  useEffect(() => {
    let mounted = true;
    (async () => {
      try {
        const [projs, prsts, asts, vfiles, asSet, dh] = await Promise.all([
          storage.listProjects(),
          storage.listPresets(),
          storage.listAssets(),
          storage.listFiles(),
          storage.getAutoSaveSettings(),
          storage.getDirHandle(),
        ]);
        if (!mounted) return;
        if (projs.length > 0) {
          setProjects(projs);
          setProject(projs[0]);
        } else {
          const starter = createNewProject('Sunset Edit', 1200, 800, 'sunset');
          starter.thumbnail = await generateThumbnail(starter);
          await storage.saveProject(starter);
          setProjects([starter]);
          setProject(starter);
        }
        setPresets(prsts);
        setAssets(asts);
        setVirtualFiles(vfiles);
        setAutoSave(asSet);
        if (dh) setDirHandle(dh);
      } catch {
        // fallback cleanly to in-memory starter
      }
    })();
    return () => {
      mounted = false;
    };
  }, []);

  const persistProject = useCallback(
    async (p: StudioProject, silent = false) => {
      try {
        const thumb = await generateThumbnail(p);
        const saved: StudioProject = { ...p, updatedAt: Date.now(), thumbnail: thumb };
        await storage.saveProject(saved);
        setProjects((prev) => {
          const exists = prev.some((x) => x.id === saved.id);
          const next = exists ? prev.map((x) => (x.id === saved.id ? saved : x)) : [saved, ...prev];
          return next.sort((a, b) => b.updatedAt - a.updatedAt);
        });
        setAutoSave((prev) => {
          const updated = { ...prev, lastSavedAt: Date.now() };
          storage.saveAutoSaveSettings(updated).catch(() => {});
          return updated;
        });
        if (!silent) showToast(`Saved "${saved.name}" locally`);
      } catch {
        if (!silent) showToast('Could not save project locally');
      }
    },
    [showToast]
  );

  // Automatic local save timer
  useEffect(() => {
    if (!autoSave.enabled || autoSave.intervalSec <= 0) return;
    const id = window.setInterval(() => {
      persistProject(project, true);
    }, autoSave.intervalSec * 1000);
    return () => clearInterval(id);
  }, [autoSave.enabled, autoSave.intervalSec, project, persistProject]);

  const updateProject = useCallback(
    (updater: (p: StudioProject) => StudioProject, commit = false) => {
      setProject((prev) => {
        const next = updater(prev);
        if (commit) {
          setPast((h) => [...h.slice(-24), prev]);
          setFuture([]);
        }
        return { ...next, updatedAt: Date.now() };
      });
    },
    []
  );

  const handleUndo = useCallback(() => {
    setPast((prev) => {
      if (prev.length === 0) return prev;
      const last = prev[prev.length - 1];
      setFuture((f) => [project, ...f.slice(0, 24)]);
      setProject(last);
      return prev.slice(0, -1);
    });
  }, [project]);

  const handleRedo = useCallback(() => {
    setFuture((prev) => {
      if (prev.length === 0) return prev;
      const next = prev[0];
      setPast((p) => [...p.slice(-24), project]);
      setProject(next);
      return prev.slice(1);
    });
  }, [project]);

  // Global keyboard shortcuts
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
        e.preventDefault();
        setPaletteOpen((v) => !v);
      } else if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 's') {
        e.preventDefault();
        persistProject(project, false);
      } else if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'z' && !e.shiftKey) {
        const tag = (e.target as HTMLElement)?.tagName;
        if (tag === 'INPUT' || tag === 'TEXTAREA') return;
        e.preventDefault();
        handleUndo();
      } else if (
        (e.ctrlKey || e.metaKey) &&
        ((e.key.toLowerCase() === 'z' && e.shiftKey) || e.key.toLowerCase() === 'y')
      ) {
        const tag = (e.target as HTMLElement)?.tagName;
        if (tag === 'INPUT' || tag === 'TEXTAREA') return;
        e.preventDefault();
        handleRedo();
      } else if (e.key === 'Escape') {
        setPaletteOpen(false);
        setExportOpen(false);
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [handleUndo, handleRedo, persistProject, project]);

  const handleNavigate = (m: WorkspaceMode, tool?: PhotoToolTab, subTab?: string) => {
    setMode(m);
    if (tool) setPhotoTool(tool);
    if (subTab) setHubTab(subTab);
  };

  const openImageAsNewProject = (src: string, name: string, forcedW?: number, forcedH?: number) => {
    const img = new Image();
    img.onload = async () => {
      const w = forcedW || Math.min(2000, img.naturalWidth);
      const h =
        forcedH || Math.round((w * img.naturalHeight) / Math.max(1, img.naturalWidth));
      const p: StudioProject = {
        id: uid('proj'),
        name: name.replace(/\.[^.]+$/, ''),
        createdAt: Date.now(),
        updatedAt: Date.now(),
        width: w,
        height: h,
        backgroundColor: '#141720',
        transparentBg: false,
        canvasRotation: 0,
        canvasFlipX: false,
        canvasFlipY: false,
        adjustments: { ...DEFAULT_ADJUSTMENTS },
        selectionMask: { ...DEFAULT_SELECTION_MASK },
        watermark: { ...DEFAULT_WATERMARK },
        layers: [
          {
            id: uid('lyr'),
            name: name.replace(/\.[^.]+$/, ''),
            type: 'image',
            visible: true,
            locked: false,
            opacity: 1,
            blendMode: 'source-over',
            x: w / 2,
            y: h / 2,
            width: w,
            height: h,
            rotation: 0,
            flipX: false,
            flipY: false,
            shapeMask: 'none',
            src,
          },
        ],
      };
      setPast([]);
      setFuture([]);
      setProject(p);
      setMode('photo');
      setPhotoTool('adjust');
      await persistProject(p, true);
    };
    img.src = src;
  };

  const handleImportImageToNew = (file: File) => {
    const reader = new FileReader();
    reader.onload = () => openImageAsNewProject(String(reader.result), file.name);
    reader.readAsDataURL(file);
  };

  const handleImportProjectJson = async (file: File) => {
    try {
      const parsed = JSON.parse(await file.text()) as StudioProject;
      if (!parsed.layers || !parsed.width) throw new Error('Invalid project file');
      const next: StudioProject = { ...parsed, id: uid('proj'), updatedAt: Date.now() };
      setProject(next);
      setPast([]);
      setFuture([]);
      setMode('photo');
      await persistProject(next, false);
    } catch {
      showToast('Invalid .kroma.json project file');
    }
  };

  const handleSavePreset = async (name: string, adj: Adjustments) => {
    const pr: CustomPreset = { id: uid('prs'), name, createdAt: Date.now(), adjustments: { ...adj } };
    await storage.savePreset(pr);
    setPresets((p) => [pr, ...p]);
    showToast(`Saved custom preset "${name}"`);
  };

  const handleImportPresetFile = async (file: File) => {
    try {
      const data = JSON.parse(await file.text()) as Partial<CustomPreset>;
      if (!data.adjustments) throw new Error('Invalid preset');
      await handleSavePreset(data.name || 'Imported Preset', {
        ...DEFAULT_ADJUSTMENTS,
        ...data.adjustments,
      });
    } catch {
      showToast('Invalid preset JSON file');
    }
  };

  const handleSaveToAutoFolder = async (blob: Blob, filename: string): Promise<boolean> => {
    if (!dirHandle) return false;
    return writeBlobToDirectory(dirHandle, filename, blob);
  };

  const lastSavedText = autoSave.lastSavedAt
    ? `Saved ${new Date(autoSave.lastSavedAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}`
    : null;

  return (
    <div className="h-full flex flex-col bg-studio-bg text-studio-text overflow-hidden">
      <TopBar
        mode={mode}
        setMode={setMode}
        projectName={project.name}
        onRenameProject={(name) => updateProject((p) => ({ ...p, name }), false)}
        canUndo={past.length > 0}
        canRedo={future.length > 0}
        onUndo={handleUndo}
        onRedo={handleRedo}
        onSaveProject={() => persistProject(project, false)}
        onOpenExport={() => setExportOpen(true)}
        onOpenPalette={() => setPaletteOpen(true)}
        isOnline={isOnline}
        offlineSim={offlineSim}
        onToggleOfflineSim={() => {
          setOfflineSim((v) => !v);
          showToast(!offlineSim ? 'Offline simulation ON — all local tools active' : 'Offline simulation OFF');
        }}
        theme={theme}
        onCycleTheme={() => {
          const idx = (THEMES.indexOf(theme) + 1) % THEMES.length;
          setTheme(THEMES[idx]);
          showToast(`Theme switched to ${THEMES[idx]}`);
        }}
        lastSavedText={lastSavedText}
      />

      <div className="flex-1 flex min-h-0 overflow-hidden">
        {mode === 'home' && (
          <HomeView
            projects={projects}
            currentProjectId={project.id}
            onOpenProject={(p) => {
              setProject(p);
              setPast([]);
              setFuture([]);
              setMode('photo');
            }}
            onDeleteProject={async (id) => {
              await storage.deleteProject(id);
              setProjects((prev) => prev.filter((x) => x.id !== id));
              showToast('Deleted project');
            }}
            onDuplicateProject={async (p) => {
              const dup: StudioProject = {
                ...p,
                id: uid('proj'),
                name: `${p.name} (Copy)`,
                updatedAt: Date.now(),
              };
              await storage.saveProject(dup);
              setProjects((prev) => [dup, ...prev]);
              showToast('Duplicated project locally');
            }}
            onCreateProject={async (name, w, h, starter) => {
              const p = createNewProject(name, w, h, starter);
              setProject(p);
              setPast([]);
              setFuture([]);
              setMode('photo');
              setPhotoTool(starter ? 'adjust' : 'import');
              await persistProject(p, true);
            }}
            onImportImageToNew={handleImportImageToNew}
            onImportProjectJson={handleImportProjectJson}
            onNavigate={handleNavigate}
          />
        )}

        {mode === 'photo' && (
          <PhotoEditor
            project={project}
            activeTool={photoTool}
            setActiveTool={setPhotoTool}
            onUpdateProject={updateProject}
            presets={presets}
            onSavePreset={handleSavePreset}
            onDeletePreset={async (id) => {
              await storage.deletePreset(id);
              setPresets((p) => p.filter((x) => x.id !== id));
            }}
            onImportPresetFile={handleImportPresetFile}
            assets={assets}
            onSaveAsset={async (a) => {
              await storage.saveAsset(a);
              setAssets((p) => [a, ...p]);
            }}
            onDeleteAsset={async (id) => {
              await storage.deleteAsset(id);
              setAssets((p) => p.filter((x) => x.id !== id));
            }}
            onShowToast={showToast}
            onSendToSmartHub={() => {
              setHubTab('smart');
              setMode('hub');
            }}
            canvasRefOut={canvasRefOut}
          />
        )}

        {mode === 'video' && (
          <VideoLab clips={videoClips} setClips={setVideoClips} onShowToast={showToast} />
        )}

        {mode === 'hub' && (
          <DesktopHub
            activeTab={hubTab}
            setActiveTab={setHubTab}
            canvasRefOut={canvasRefOut}
            projectWidth={project.width}
            projectHeight={project.height}
            onApplySmartPatch={(patch) => {
              updateProject(
                (p) => ({ ...p, adjustments: { ...p.adjustments, ...patch } }),
                true
              );
              setMode('photo');
              setPhotoTool('adjust');
              showToast('Applied Smart Suggestion fix!');
            }}
            onSendTranscriptToTextLayer={(text) => {
              const id = uid('txt');
              const layer = {
                id,
                name: text.slice(0, 18),
                type: 'text' as const,
                visible: true,
                locked: false,
                opacity: 1,
                blendMode: 'source-over' as const,
                x: project.width / 2,
                y: project.height * 0.8,
                width: 400,
                height: 80,
                rotation: 0,
                flipX: false,
                flipY: false,
                shapeMask: 'none' as const,
                text: {
                  text,
                  fontFamily: 'Plus Jakarta Sans',
                  fontSize: 46,
                  fontWeight: 'bold' as const,
                  italic: false,
                  underline: false,
                  color: '#ffffff',
                  useGradient: false,
                  gradientColor2: '#19D3B0',
                  align: 'center' as const,
                  letterSpacing: 0,
                  lineHeight: 1.2,
                  strokeColor: '#000000',
                  strokeWidth: 0,
                  shadowColor: 'rgba(0,0,0,0.65)',
                  shadowBlur: 10,
                  shadowOffsetX: 0,
                  shadowOffsetY: 3,
                  bgEnabled: true,
                  bgColor: 'rgba(13,15,20,0.8)',
                  bgPadding: 14,
                  bgRadius: 12,
                },
              };
              const box = measureTextLayerBox(layer);
              layer.width = box.w;
              layer.height = box.h;
              updateProject((p) => ({ ...p, layers: [...p.layers, layer] }), true);
              setMode('photo');
              setPhotoTool('text');
              showToast('Added transcript line as Text Layer!');
            }}
            onSendRecordingToVideoLab={(blob, name) => {
              const url = URL.createObjectURL(blob);
              const v = document.createElement('video');
              v.src = url;
              v.onloadedmetadata = () => {
                const dur = Number.isFinite(v.duration) && v.duration > 0 ? v.duration : 5;
                setVideoClips((prev) => [
                  ...prev,
                  {
                    id: uid('vid'),
                    name,
                    url,
                    blob,
                    duration: dur,
                    trimStart: 0,
                    trimEnd: dur,
                    speed: 1,
                    volume: 1,
                    muted: false,
                    size: blob.size,
                    width: v.videoWidth || 1280,
                    height: v.videoHeight || 720,
                  },
                ]);
                setMode('video');
                showToast('Loaded screen recording into Video Lab!');
              };
            }}
            autoSave={autoSave}
            onUpdateAutoSave={(next) => {
              setAutoSave(next);
              storage.saveAutoSaveSettings(next).catch(() => {});
            }}
            dirHandle={dirHandle}
            onSetDirHandle={async (h, name) => {
              setDirHandle(h);
              await storage.saveDirHandle(h);
              const next = { ...autoSave, folderName: name };
              setAutoSave(next);
              await storage.saveAutoSaveSettings(next);
            }}
            virtualFiles={virtualFiles}
            onAddVirtualFile={(file) => {
              const reader = new FileReader();
              reader.onload = async () => {
                const entry: VirtualFileEntry = {
                  id: uid('vf'),
                  name: file.name,
                  folder: 'Vault',
                  mimeType: file.type,
                  size: file.size,
                  dataUrl: String(reader.result),
                  createdAt: Date.now(),
                };
                await storage.saveFile(entry);
                setVirtualFiles((p) => [entry, ...p]);
                showToast(`Stored "${file.name}" in local vault`);
              };
              reader.readAsDataURL(file);
            }}
            onDeleteVirtualFile={async (id) => {
              await storage.deleteFile(id);
              setVirtualFiles((p) => p.filter((x) => x.id !== id));
            }}
            onOpenImageDataUrl={(src, name) => openImageAsNewProject(src, name)}
            onShowToast={showToast}
          />
        )}

        {mode === 'batch' && (
          <BatchAndTools
            onShowToast={showToast}
            onCreateGradientProject={(dataUrl, name, w, h) =>
              openImageAsNewProject(dataUrl, name, w, h)
            }
          />
        )}
      </div>

      <ExportModal
        open={exportOpen}
        onClose={() => setExportOpen(false)}
        project={project}
        onSaveToAutoFolder={dirHandle ? handleSaveToAutoFolder : undefined}
        autoFolderName={dirHandle?.name}
      />

      <CommandPalette
        open={paletteOpen}
        onClose={() => setPaletteOpen(false)}
        onNavigate={handleNavigate}
      />

      {toast && (
        <div className="fixed bottom-5 right-5 z-50 px-4 py-2.5 rounded-xl bg-studio-panel border border-studio-accent/50 shadow-2xl text-xs font-semibold text-studio-text flex items-center gap-2 animate-fade-in">
          <span className="w-2 h-2 rounded-full bg-studio-offline" />
          {toast}
        </div>
      )}
    </div>
  );
}

export default App;
