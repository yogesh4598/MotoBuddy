import { ENV_CONFIG } from './env';
import { sessionStorageUtil } from './storage';

const ALLOWED_IMAGE_TYPES = ['image/jpeg', 'image/png', 'image/webp', 'image/jpg'];
const MAX_IMAGE_BYTES = 10 * 1024 * 1024;

export function getActiveApiBaseUrl(): string {
  return sessionStorageUtil.getCustomApiBaseUrl() ?? ENV_CONFIG.apiBaseUrl;
}

/**
 * Resolves stored document or bike image paths (absolute URL, data URI, or relative backend path).
 */
export function resolveMediaUrl(rawPath?: string | null): string | null {
  const cleaned = rawPath?.trim() ?? '';
  if (!cleaned) return null;
  if (
    cleaned.startsWith('http://') ||
    cleaned.startsWith('https://') ||
    cleaned.startsWith('data:') ||
    cleaned.startsWith('blob:')
  ) {
    return cleaned;
  }
  if (cleaned.startsWith('file://') || cleaned.startsWith('content://')) {
    // Android device local URIs cannot be read directly from a browser
    return null;
  }
  const base = getActiveApiBaseUrl();
  const rel = cleaned.startsWith('/') ? cleaned.slice(1) : cleaned;
  return `${base}/${rel}`;
}

export function validateImageFile(file: File): string | null {
  if (!ALLOWED_IMAGE_TYPES.includes(file.type.toLowerCase())) {
    return 'Unsupported image format. Please choose a JPEG, PNG, or WebP photo.';
  }
  if (file.size > MAX_IMAGE_BYTES) {
    return 'Image file is too large (max 10 MB).';
  }
  return null;
}

export function fileToDataUrl(file: File): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(String(reader.result ?? ''));
    reader.onerror = () => reject(new Error('Failed to read selected file'));
    reader.readAsDataURL(file);
  });
}

function loadHtmlImage(src: string): Promise<HTMLImageElement> {
  return new Promise((resolve, reject) => {
    const img = new Image();
    img.onload = () => resolve(img);
    img.onerror = () => reject(new Error('Failed to decode image'));
    img.src = src;
  });
}

/**
 * Resizes a browser image file to maxDim (default 960px, 0.88 JPEG) and returns raw base64 + data URL.
 */
export async function fileToResizedJpegBase64(
  file: File,
  maxDim = 960,
  quality = 0.88
): Promise<{ base64: string; dataUrl: string; width: number; height: number }> {
  const err = validateImageFile(file);
  if (err) throw new Error(err);

  const objectUrl = URL.createObjectURL(file);
  try {
    const img = await loadHtmlImage(objectUrl);
    const scale = Math.min(maxDim / Math.max(img.width, 1), maxDim / Math.max(img.height, 1), 1);
    const width = Math.max(1, Math.round(img.width * scale));
    const height = Math.max(1, Math.round(img.height * scale));

    const canvas = document.createElement('canvas');
    canvas.width = width;
    canvas.height = height;
    const ctx = canvas.getContext('2d');
    if (!ctx) throw new Error('Canvas 2D context unavailable');
    ctx.drawImage(img, 0, 0, width, height);

    const dataUrl = canvas.toDataURL('image/jpeg', quality);
    const base64 = dataUrl.split(',')[1] ?? '';
    return { base64, dataUrl, width, height };
  } finally {
    URL.revokeObjectURL(objectUrl);
  }
}

export interface CanvasWearMetrics {
  edgeDensity: number;
  darkRatio: number;
  rustRatio: number;
  centerEdgeDensity: number;
  shoulderEdgeDensity: number;
  imageBase64: string;
}

function rgbToHsv(r: number, g: number, b: number): [number, number, number] {
  const rn = r / 255;
  const gn = g / 255;
  const bn = b / 255;
  const max = Math.max(rn, gn, bn);
  const min = Math.min(rn, gn, bn);
  const delta = max - min;
  let hue = 0;
  if (delta !== 0) {
    if (max === rn) hue = 60 * (((gn - bn) / delta) % 6);
    else if (max === gn) hue = 60 * ((bn - rn) / delta + 2);
    else hue = 60 * ((rn - gn) / delta + 4);
  }
  if (hue < 0) hue += 360;
  const sat = max === 0 ? 0 : delta / max;
  return [hue, sat, max];
}

/**
 * Extracts Sobel edge contrast + HSV rust/dark ratios on an HTML5 Canvas
 * matching Android WearInspectionEngine.extractCvSignals().
 */
export async function extractWearMetricsFromFile(file: File): Promise<CanvasWearMetrics> {
  const { base64 } = await fileToResizedJpegBase64(file, 220, 0.82);
  const img = await loadHtmlImage(`data:image/jpeg;base64,${base64}`);

  const w = Math.max(3, img.width);
  const h = Math.max(3, img.height);
  const canvas = document.createElement('canvas');
  canvas.width = w;
  canvas.height = h;
  const ctx = canvas.getContext('2d');
  if (!ctx) throw new Error('Canvas 2D context unavailable');
  ctx.drawImage(img, 0, 0, w, h);

  const pixels = ctx.getImageData(0, 0, w, h).data;
  const total = w * h;
  const lum = new Float32Array(total);
  let darkCount = 0;
  let rustCount = 0;

  for (let i = 0; i < total; i++) {
    const p = i * 4;
    const r = pixels[p];
    const g = pixels[p + 1];
    const b = pixels[p + 2];
    const y = 0.299 * r + 0.587 * g + 0.114 * b;
    lum[i] = y;
    if (y < 78) darkCount++;

    const [hue, sat, val] = rgbToHsv(r, g, b);
    if (hue >= 8 && hue <= 42 && sat >= 0.28 && sat <= 0.92 && val >= 0.18 && val <= 0.78) {
      rustCount++;
    }
  }

  let edgeSum = 0;
  let centerEdgeSum = 0;
  let centerCount = 0;
  let shoulderEdgeSum = 0;
  let shoulderCount = 0;

  for (let y = 1; y < h - 1; y++) {
    for (let x = 1; x < w - 1; x++) {
      const gx =
        -lum[(y - 1) * w + (x - 1)] +
        lum[(y - 1) * w + (x + 1)] -
        2 * lum[y * w + (x - 1)] +
        2 * lum[y * w + (x + 1)] -
        lum[(y + 1) * w + (x - 1)] +
        lum[(y + 1) * w + (x + 1)];
      const gy =
        -lum[(y - 1) * w + (x - 1)] -
        2 * lum[(y - 1) * w + x] -
        lum[(y - 1) * w + (x + 1)] +
        lum[(y + 1) * w + (x - 1)] +
        2 * lum[(y + 1) * w + x] +
        lum[(y + 1) * w + (x + 1)];
      const mag = Math.sqrt(gx * gx + gy * gy) / 4;
      edgeSum += mag;

      const normX = x / w;
      if (normX >= 0.34 && normX <= 0.66) {
        centerEdgeSum += mag;
        centerCount++;
      } else {
        shoulderEdgeSum += mag;
        shoulderCount++;
      }
    }
  }

  const edgeCount = Math.max(1, (w - 2) * (h - 2));
  return {
    edgeDensity: edgeSum / edgeCount,
    darkRatio: darkCount / Math.max(1, total),
    rustRatio: rustCount / Math.max(1, total),
    centerEdgeDensity: centerEdgeSum / Math.max(1, centerCount),
    shoulderEdgeDensity: shoulderEdgeSum / Math.max(1, shoulderCount),
    imageBase64: base64,
  };
}

/**
 * Extracts edge-gated fairing color & chrome silhouette ratios for motorcycle identification.
 */
export async function extractBikeVisualFeaturesFromFile(
  file: File
): Promise<{ base64: string; dataUrl: string; visualFeatures: Record<string, number> }> {
  const { base64, dataUrl } = await fileToResizedJpegBase64(file, 900, 0.85);
  const img = await loadHtmlImage(dataUrl);
  const w = Math.max(4, Math.min(240, img.width));
  const h = Math.max(4, Math.min(240, Math.round((img.height / Math.max(1, img.width)) * w)));

  const canvas = document.createElement('canvas');
  canvas.width = w;
  canvas.height = h;
  const ctx = canvas.getContext('2d');
  if (!ctx) {
    return { base64, dataUrl, visualFeatures: {} };
  }
  ctx.drawImage(img, 0, 0, w, h);
  const pixels = ctx.getImageData(0, 0, w, h).data;

  let edgeOrange = 0;
  let edgeGreen = 0;
  let edgeBlue = 0;
  let edgeRed = 0;
  let edgeWhite = 0;
  let chrome = 0;
  let matteDark = 0;
  let upperEdgeSum = 0;
  let upperCount = 0;
  let lowerEdgeSum = 0;
  let lowerCount = 0;
  let sampled = 0;

  for (let y = 1; y < h - 1; y++) {
    for (let x = 1; x < w - 1; x++) {
      const i = (y * w + x) * 4;
      const r = pixels[i];
      const g = pixels[i + 1];
      const b = pixels[i + 2];
      const lCenter = 0.299 * r + 0.587 * g + 0.114 * b;
      const lRight =
        0.299 * pixels[i + 4] + 0.587 * pixels[i + 5] + 0.114 * pixels[i + 6];
      const lDown =
        0.299 * pixels[i + w * 4] + 0.587 * pixels[i + w * 4 + 1] + 0.114 * pixels[i + w * 4 + 2];
      const edgeMag = Math.abs(lRight - lCenter) + Math.abs(lDown - lCenter);

      if (y < h * 0.55) {
        upperEdgeSum += edgeMag;
        upperCount++;
      } else {
        lowerEdgeSum += edgeMag;
        lowerCount++;
      }

      if (edgeMag < 12) continue;
      sampled++;
      const [hue, sat, val] = rgbToHsv(r, g, b);
      if (sat < 0.18 && val > 0.72) {
        edgeWhite++;
        chrome++;
      } else if (val < 0.24) {
        matteDark++;
      } else if (hue >= 14 && hue <= 38 && sat >= 0.45) {
        edgeOrange++;
      } else if (hue >= 85 && hue <= 155 && sat >= 0.32) {
        edgeGreen++;
      } else if (hue >= 195 && hue <= 250 && sat >= 0.35) {
        edgeBlue++;
      } else if ((hue <= 13 || hue >= 340) && sat >= 0.45) {
        edgeRed++;
      }
    }
  }

  const denom = Math.max(1, sampled);
  return {
    base64,
    dataUrl,
    visualFeatures: {
      edgeOrange: edgeOrange / denom,
      edgeGreen: edgeGreen / denom,
      edgeBlue: edgeBlue / denom,
      edgeRed: edgeRed / denom,
      edgeWhite: edgeWhite / denom,
      chromeRatio: chrome / denom,
      matteDarkRatio: matteDark / denom,
      upperEdgeDensity: upperEdgeSum / Math.max(1, upperCount),
      lowerEdgeDensity: lowerEdgeSum / Math.max(1, lowerCount),
    },
  };
}

export function buildMultipartFormData(
  fields: Record<string, string | number | boolean | File | Blob | null | undefined>
): FormData {
  const formData = new FormData();
  for (const [key, value] of Object.entries(fields)) {
    if (value === undefined || value === null) continue;
    if (value instanceof Blob) {
      formData.append(key, value);
    } else {
      formData.append(key, String(value));
    }
  }
  return formData;
}
