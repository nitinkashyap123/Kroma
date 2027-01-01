// Helpers for File System Access API (graceful fallback on browsers without directory handles)

export function supportsFileSystemAccess(): boolean {
  return typeof window !== 'undefined' && 'showDirectoryPicker' in window;
}

export async function pickLocalDirectory(): Promise<FileSystemDirectoryHandle | null> {
  if (!supportsFileSystemAccess()) return null;
  try {
    const picker = (window as unknown as {
      showDirectoryPicker: (opts?: { mode?: string }) => Promise<FileSystemDirectoryHandle>;
    }).showDirectoryPicker;
    return await picker({ mode: 'readwrite' });
  } catch {
    return null;
  }
}

export async function writeBlobToDirectory(
  dir: FileSystemDirectoryHandle,
  fileName: string,
  blob: Blob
): Promise<boolean> {
  try {
    const perm = await (dir as unknown as {
      queryPermission?: (o: { mode: string }) => Promise<string>;
      requestPermission?: (o: { mode: string }) => Promise<string>;
    }).queryPermission?.({ mode: 'readwrite' });
    if (perm && perm !== 'granted') {
      const req = await (dir as unknown as {
        requestPermission?: (o: { mode: string }) => Promise<string>;
      }).requestPermission?.({ mode: 'readwrite' });
      if (req !== 'granted') return false;
    }
    const fileHandle = await dir.getFileHandle(fileName, { create: true });
    const writable = await fileHandle.createWritable();
    await writable.write(blob);
    await writable.close();
    return true;
  } catch {
    return false;
  }
}

export interface DiskFileItem {
  name: string;
  size: number;
  type: string;
  lastModified: number;
  handle: FileSystemFileHandle;
}

export async function listFilesInDirectory(dir: FileSystemDirectoryHandle): Promise<DiskFileItem[]> {
  const items: DiskFileItem[] = [];
  try {
    const iter = (dir as unknown as {
      values: () => AsyncIterable<FileSystemHandle>;
    }).values();
    for await (const entry of iter) {
      if (entry.kind === 'file') {
        const fh = entry as FileSystemFileHandle;
        const file = await fh.getFile();
        items.push({
          name: file.name,
          size: file.size,
          type: file.type,
          lastModified: file.lastModified,
          handle: fh,
        });
      }
    }
  } catch {
    return items;
  }
  return items.sort((a, b) => b.lastModified - a.lastModified);
}

export function triggerDownload(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1500);
}
