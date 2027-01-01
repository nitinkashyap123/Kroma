import {
  AutoSaveSettings,
  CustomPreset,
  PersonalAsset,
  StudioProject,
  VirtualFileEntry,
} from '../types/studio';

const DB_NAME = 'kroma_studio_db_v1';
const DB_VERSION = 1;

const STORES = {
  projects: 'projects',
  presets: 'presets',
  assets: 'assets',
  files: 'files',
  meta: 'meta',
} as const;

let dbPromise: Promise<IDBDatabase> | null = null;

function openDB(): Promise<IDBDatabase> {
  if (dbPromise) return dbPromise;
  dbPromise = new Promise((resolve, reject) => {
    const req = indexedDB.open(DB_NAME, DB_VERSION);
    req.onupgradeneeded = () => {
      const db = req.result;
      if (!db.objectStoreNames.contains(STORES.projects)) {
        db.createObjectStore(STORES.projects, { keyPath: 'id' });
      }
      if (!db.objectStoreNames.contains(STORES.presets)) {
        db.createObjectStore(STORES.presets, { keyPath: 'id' });
      }
      if (!db.objectStoreNames.contains(STORES.assets)) {
        db.createObjectStore(STORES.assets, { keyPath: 'id' });
      }
      if (!db.objectStoreNames.contains(STORES.files)) {
        db.createObjectStore(STORES.files, { keyPath: 'id' });
      }
      if (!db.objectStoreNames.contains(STORES.meta)) {
        db.createObjectStore(STORES.meta);
      }
    };
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error);
  });
  return dbPromise;
}

async function getAll<T>(store: string): Promise<T[]> {
  const db = await openDB();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(store, 'readonly');
    const req = tx.objectStore(store).getAll();
    req.onsuccess = () => resolve((req.result as T[]) || []);
    req.onerror = () => reject(req.error);
  });
}

async function putItem<T>(store: string, value: T, key?: IDBValidKey): Promise<void> {
  const db = await openDB();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(store, 'readwrite');
    if (key !== undefined) {
      tx.objectStore(store).put(value, key);
    } else {
      tx.objectStore(store).put(value);
    }
    tx.oncomplete = () => resolve();
    tx.onerror = () => reject(tx.error);
  });
}

async function deleteItem(store: string, key: IDBValidKey): Promise<void> {
  const db = await openDB();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(store, 'readwrite');
    tx.objectStore(store).delete(key);
    tx.oncomplete = () => resolve();
    tx.onerror = () => reject(tx.error);
  });
}

async function getMeta<T>(key: string): Promise<T | undefined> {
  const db = await openDB();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORES.meta, 'readonly');
    const req = tx.objectStore(STORES.meta).get(key);
    req.onsuccess = () => resolve(req.result as T | undefined);
    req.onerror = () => reject(req.error);
  });
}

export const storage = {
  // Projects
  async listProjects(): Promise<StudioProject[]> {
    const list = await getAll<StudioProject>(STORES.projects);
    return list.sort((a, b) => b.updatedAt - a.updatedAt);
  },
  saveProject: (project: StudioProject) => putItem(STORES.projects, project),
  deleteProject: (id: string) => deleteItem(STORES.projects, id),

  // Custom Presets
  async listPresets(): Promise<CustomPreset[]> {
    const list = await getAll<CustomPreset>(STORES.presets);
    return list.sort((a, b) => b.createdAt - a.createdAt);
  },
  savePreset: (preset: CustomPreset) => putItem(STORES.presets, preset),
  deletePreset: (id: string) => deleteItem(STORES.presets, id),

  // Personal Asset Library
  async listAssets(): Promise<PersonalAsset[]> {
    const list = await getAll<PersonalAsset>(STORES.assets);
    return list.sort((a, b) => b.createdAt - a.createdAt);
  },
  saveAsset: (asset: PersonalAsset) => putItem(STORES.assets, asset),
  deleteAsset: (id: string) => deleteItem(STORES.assets, id),

  // Virtual Local Files
  async listFiles(): Promise<VirtualFileEntry[]> {
    const list = await getAll<VirtualFileEntry>(STORES.files);
    return list.sort((a, b) => b.createdAt - a.createdAt);
  },
  saveFile: (entry: VirtualFileEntry) => putItem(STORES.files, entry),
  deleteFile: (id: string) => deleteItem(STORES.files, id),

  // Auto-save settings & directory handle
  async getAutoSaveSettings(): Promise<AutoSaveSettings> {
    const saved = await getMeta<AutoSaveSettings>('autosave');
    return (
      saved || {
        enabled: true,
        intervalSec: 60,
        folderName: 'IndexedDB Local Vault',
        autoDownloadOnExport: false,
        lastSavedAt: null,
      }
    );
  },
  saveAutoSaveSettings: (s: AutoSaveSettings) => putItem(STORES.meta, s, 'autosave'),

  saveDirHandle: (handle: FileSystemDirectoryHandle | null) =>
    handle ? putItem(STORES.meta, handle, 'dirHandle') : deleteItem(STORES.meta, 'dirHandle'),
  getDirHandle: () => getMeta<FileSystemDirectoryHandle>('dirHandle'),
};
