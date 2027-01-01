import { DEFAULT_ADJUSTMENTS, DEFAULT_SELECTION_MASK, DEFAULT_WATERMARK, StudioProject } from '../types/studio';
import { uid } from './id';

export function createStarterArtworkDataUrl(
  theme: 'sunset' | 'neon' | 'coastal' | 'minimal' = 'sunset',
  width = 1200,
  height = 800
): string {
  const c = document.createElement('canvas');
  c.width = width;
  c.height = height;
  const ctx = c.getContext('2d')!;

  if (theme === 'sunset') {
    const sky = ctx.createLinearGradient(0, 0, 0, height);
    sky.addColorStop(0, '#14132B');
    sky.addColorStop(0.38, '#5E2B5D');
    sky.addColorStop(0.68, '#E05A47');
    sky.addColorStop(0.88, '#FFAE42');
    sky.addColorStop(1, '#1E1A2E');
    ctx.fillStyle = sky;
    ctx.fillRect(0, 0, width, height);

    // Glowing sun
    const sunGrad = ctx.createRadialGradient(
      width * 0.56,
      height * 0.58,
      20,
      width * 0.56,
      height * 0.58,
      210
    );
    sunGrad.addColorStop(0, '#FFF5CC');
    sunGrad.addColorStop(0.35, '#FFB84D');
    sunGrad.addColorStop(1, 'rgba(255,93,58,0)');
    ctx.fillStyle = sunGrad;
    ctx.beginPath();
    ctx.arc(width * 0.56, height * 0.58, 210, 0, Math.PI * 2);
    ctx.fill();

    // Distant mountain layers
    const drawRidge = (yBase: number, color: string, amp: number, seed: number) => {
      ctx.fillStyle = color;
      ctx.beginPath();
      ctx.moveTo(0, height);
      for (let x = 0; x <= width; x += 24) {
        const y =
          yBase -
          Math.abs(Math.sin(x * 0.004 + seed)) * amp -
          Math.sin(x * 0.015 + seed * 2) * (amp * 0.25);
        ctx.lineTo(x, y);
      }
      ctx.lineTo(width, height);
      ctx.closePath();
      ctx.fill();
    };
    drawRidge(height * 0.72, '#3E2046', 120, 1.1);
    drawRidge(height * 0.79, '#251734', 100, 2.7);
    drawRidge(height * 0.87, '#120E1F', 70, 4.2);

    // Subtle stars
    ctx.fillStyle = 'rgba(255,255,255,0.8)';
    for (let i = 0; i < 60; i++) {
      const sx = (i * 197.3) % width;
      const sy = (i * 73.1) % (height * 0.36);
      const r = (i % 3) * 0.7 + 0.6;
      ctx.beginPath();
      ctx.arc(sx, sy, r, 0, Math.PI * 2);
      ctx.fill();
    }
  } else if (theme === 'neon') {
    const bg = ctx.createLinearGradient(0, 0, width, height);
    bg.addColorStop(0, '#070B19');
    bg.addColorStop(0.5, '#131036');
    bg.addColorStop(1, '#07222D');
    ctx.fillStyle = bg;
    ctx.fillRect(0, 0, width, height);

    const g1 = ctx.createRadialGradient(width * 0.3, height * 0.35, 10, width * 0.3, height * 0.35, 360);
    g1.addColorStop(0, 'rgba(255,93,58,0.85)');
    g1.addColorStop(1, 'rgba(255,93,58,0)');
    ctx.fillStyle = g1;
    ctx.fillRect(0, 0, width, height);

    const g2 = ctx.createRadialGradient(width * 0.74, height * 0.62, 10, width * 0.74, height * 0.62, 420);
    g2.addColorStop(0, 'rgba(25,211,176,0.8)');
    g2.addColorStop(1, 'rgba(25,211,176,0)');
    ctx.fillStyle = g2;
    ctx.fillRect(0, 0, width, height);

    ctx.strokeStyle = 'rgba(255,255,255,0.08)';
    ctx.lineWidth = 2;
    for (let x = 0; x < width; x += 60) {
      ctx.beginPath();
      ctx.moveTo(x, 0);
      ctx.lineTo(x, height);
      ctx.stroke();
    }
    for (let y = 0; y < height; y += 60) {
      ctx.beginPath();
      ctx.moveTo(0, y);
      ctx.lineTo(width, y);
      ctx.stroke();
    }
    ctx.fillStyle = 'rgba(255,255,255,0.14)';
    ctx.beginPath();
    ctx.arc(width * 0.5, height * 0.5, 180, 0, Math.PI * 2);
    ctx.fill();
  } else if (theme === 'coastal') {
    const g = ctx.createLinearGradient(0, 0, 0, height);
    g.addColorStop(0, '#4FA8D5');
    g.addColorStop(0.5, '#A4DCF0');
    g.addColorStop(0.52, '#0C6E8F');
    g.addColorStop(0.85, '#19B5A8');
    g.addColorStop(1, '#F2D2A9');
    ctx.fillStyle = g;
    ctx.fillRect(0, 0, width, height);
    ctx.fillStyle = 'rgba(255,255,255,0.45)';
    for (let i = 0; i < 6; i++) {
      ctx.beginPath();
      ctx.ellipse(220 + i * 190, 140 + (i % 2) * 55, 120, 34, 0, 0, Math.PI * 2);
      ctx.fill();
    }
  } else {
    const g = ctx.createLinearGradient(0, 0, width, height);
    g.addColorStop(0, '#ECEEF5');
    g.addColorStop(1, '#D5DBE8');
    ctx.fillStyle = g;
    ctx.fillRect(0, 0, width, height);
    ctx.fillStyle = '#FF5D3A';
    ctx.beginPath();
    ctx.arc(width * 0.35, height * 0.5, 170, 0, Math.PI * 2);
    ctx.fill();
    ctx.fillStyle = '#111827';
    ctx.fillRect(width * 0.5, height * 0.3, 280, 280);
  }

  return c.toDataURL('image/jpeg', 0.9);
}

export function createNewProject(
  name = 'Untitled Canvas',
  width = 1200,
  height = 800,
  starterTheme?: 'sunset' | 'neon' | 'coastal' | 'minimal'
): StudioProject {
  const now = Date.now();
  const layers = starterTheme
    ? [
        {
          id: uid('lyr'),
          name: 'Background Photo',
          type: 'image' as const,
          visible: true,
          locked: false,
          opacity: 1,
          blendMode: 'source-over' as const,
          x: width / 2,
          y: height / 2,
          width,
          height,
          rotation: 0,
          flipX: false,
          flipY: false,
          shapeMask: 'none' as const,
          src: createStarterArtworkDataUrl(starterTheme, width, height),
        },
      ]
    : [];

  return {
    id: uid('proj'),
    name,
    createdAt: now,
    updatedAt: now,
    width,
    height,
    backgroundColor: '#161922',
    transparentBg: false,
    canvasRotation: 0,
    canvasFlipX: false,
    canvasFlipY: false,
    layers,
    adjustments: { ...DEFAULT_ADJUSTMENTS },
    selectionMask: { ...DEFAULT_SELECTION_MASK },
    watermark: { ...DEFAULT_WATERMARK },
  };
}

// Generate a real animated WebM clip completely offline using Canvas + MediaRecorder
export function generateDemoVideoBlob(
  label = 'Kroma Demo Clip',
  hueBase = 16,
  durationMs = 4500
): Promise<{ blob: Blob; duration: number; width: number; height: number; thumbnail: string }> {
  return new Promise((resolve, reject) => {
    const width = 960;
    const height = 540;
    const canvas = document.createElement('canvas');
    canvas.width = width;
    canvas.height = height;
    const ctx = canvas.getContext('2d')!;

    if (typeof MediaRecorder === 'undefined' || !canvas.captureStream) {
      reject(new Error('MediaRecorder is not supported in this browser.'));
      return;
    }

    const stream = canvas.captureStream(30);
    const mime = MediaRecorder.isTypeSupported('video/webm;codecs=vp9')
      ? 'video/webm;codecs=vp9'
      : MediaRecorder.isTypeSupported('video/webm')
      ? 'video/webm'
      : '';
    const recorder = new MediaRecorder(stream, mime ? { mimeType: mime, videoBitsPerSecond: 1800000 } : undefined);
    const chunks: BlobPart[] = [];
    let thumbnail = '';

    recorder.ondataavailable = (e) => {
      if (e.data.size > 0) chunks.push(e.data);
    };
    recorder.onstop = () => {
      const blob = new Blob(chunks, { type: mime || 'video/webm' });
      resolve({ blob, duration: durationMs / 1000, width, height, thumbnail });
    };
    recorder.onerror = (e) => reject(e);

    const start = performance.now();
    recorder.start(100);

    const draw = () => {
      const elapsed = performance.now() - start;
      const t = elapsed / 1000;
      const p = Math.min(1, elapsed / durationMs);

      const grad = ctx.createLinearGradient(0, 0, width, height);
      grad.addColorStop(0, `hsl(${(hueBase + t * 35) % 360}, 72%, 22%)`);
      grad.addColorStop(0.55, `hsl(${(hueBase + 40 + t * 35) % 360}, 82%, 44%)`);
      grad.addColorStop(1, `hsl(${(hueBase + 165 + t * 25) % 360}, 68%, 28%)`);
      ctx.fillStyle = grad;
      ctx.fillRect(0, 0, width, height);

      // Orbiting rings
      for (let i = 0; i < 6; i++) {
        const angle = t * (0.8 + i * 0.25) + i * 1.1;
        const cx = width / 2 + Math.cos(angle) * (150 + i * 28);
        const cy = height / 2 + Math.sin(angle * 1.2) * (90 + i * 14);
        ctx.fillStyle = `hsla(${(hueBase + i * 48) % 360}, 90%, 72%, 0.35)`;
        ctx.beginPath();
        ctx.arc(cx, cy, 42 + Math.sin(t * 2 + i) * 14, 0, Math.PI * 2);
        ctx.fill();
      }

      // Label card
      ctx.fillStyle = 'rgba(13, 15, 20, 0.55)';
      ctx.beginPath();
      ctx.roundRect(width / 2 - 220, height / 2 - 70, 440, 140, 22);
      ctx.fill();
      ctx.fillStyle = '#ffffff';
      ctx.font = '800 40px "Plus Jakarta Sans", Arial, sans-serif';
      ctx.textAlign = 'center';
      ctx.textBaseline = 'middle';
      ctx.fillText(label, width / 2, height / 2 - 14);
      ctx.fillStyle = '#19D3B0';
      ctx.font = '600 20px "JetBrains Mono", monospace';
      ctx.fillText(`LOCAL CLIP • ${t.toFixed(1)}s`, width / 2, height / 2 + 34);

      // Progress bar
      ctx.fillStyle = 'rgba(255,255,255,0.2)';
      ctx.fillRect(48, height - 34, width - 96, 8);
      ctx.fillStyle = '#FF5D3A';
      ctx.fillRect(48, height - 34, (width - 96) * p, 8);

      if (!thumbnail && elapsed > 300) {
        thumbnail = canvas.toDataURL('image/jpeg', 0.7);
      }

      if (elapsed < durationMs) {
        requestAnimationFrame(draw);
      } else {
        recorder.stop();
      }
    };

    requestAnimationFrame(draw);
  });
}
