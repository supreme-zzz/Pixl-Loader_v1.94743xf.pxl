export type DitherModeId = "OFF" | "BAYER_4" | "BAYER_8";
export type CropAspectId = "FREE" | "1:1" | "4:3" | "16:9" | "9:16";
export type ExportFormatId = "PNG" | "JPEG" | "WEBP";

export interface CustomPaletteDef {
  id: string;
  name: string;
  colors: string[];
}

export interface PresetDef {
  id: string;
  name: string;
  colors: string[];
  defaultBlockSize: number;
  defaultDither: DitherModeId;
  defaultOutline: boolean;
  defaultGlow: boolean;
  defaultScanlines: boolean;
  defaultPaletteSize: number;
  isAuto?: boolean;
}

export interface EditParamsState {
  cropAspect: CropAspectId;
  freeTrimX: number; // 0 .. 0.40
  freeTrimY: number; // 0 .. 0.40
  rotationDegrees: number; // 0, 90, 180, 270
  flipHorizontal: boolean;
  flipVertical: boolean;
  blockSize: number; // 4 .. 64
  presetId: string;
  paletteSize: number; // 4 .. 32
  ditherMode: DitherModeId;
  outline: boolean;
  boostContrastSaturation: boolean;
  neonGlow: boolean;
  scanlines: boolean;
}

export const BUILT_IN_PRESETS: PresetDef[] = [
  {
    id: "neon_city",
    name: "Neon City",
    colors: [
      "#120a24",
      "#2a1650",
      "#4b2a7b",
      "#8a2f8f",
      "#c2307f",
      "#ff5fa2",
      "#ff9a3c",
      "#ffd97a",
      "#ffb3c7",
      "#1f6f8b",
      "#4cf0e8",
      "#e8fffb",
    ],
    defaultBlockSize: 8,
    defaultDither: "BAYER_8",
    defaultOutline: true,
    defaultGlow: true,
    defaultScanlines: false,
    defaultPaletteSize: 12,
  },
  {
    id: "gameboy",
    name: "Gameboy",
    colors: ["#0f380f", "#306230", "#8bac0f", "#9bbc0f"],
    defaultBlockSize: 8,
    defaultDither: "BAYER_4",
    defaultOutline: true,
    defaultGlow: false,
    defaultScanlines: false,
    defaultPaletteSize: 4,
  },
  {
    id: "cga",
    name: "CGA",
    colors: ["#000000", "#55ffff", "#ff55ff", "#ffffff"],
    defaultBlockSize: 8,
    defaultDither: "BAYER_8",
    defaultOutline: true,
    defaultGlow: true,
    defaultScanlines: true,
    defaultPaletteSize: 4,
  },
  {
    id: "sunset",
    name: "Sunset",
    colors: [
      "#140c1c",
      "#301a4b",
      "#5d275d",
      "#8f2d56",
      "#c83e4d",
      "#f26430",
      "#ff9f1c",
      "#ffd166",
      "#fff3b0",
      "#264653",
    ],
    defaultBlockSize: 8,
    defaultDither: "BAYER_8",
    defaultOutline: true,
    defaultGlow: false,
    defaultScanlines: false,
    defaultPaletteSize: 10,
  },
  {
    id: "mono",
    name: "Mono",
    colors: ["#08080a", "#2b2d38", "#5d6275", "#9ba2b8", "#d5dbe8", "#f7faff"],
    defaultBlockSize: 8,
    defaultDither: "BAYER_8",
    defaultOutline: false,
    defaultGlow: false,
    defaultScanlines: false,
    defaultPaletteSize: 6,
  },
  {
    id: "vaporwave",
    name: "Vaporwave",
    colors: [
      "#110726",
      "#2b0f54",
      "#561d8c",
      "#9b36b8",
      "#ff47a3",
      "#ff85c8",
      "#058ed9",
      "#01cdf9",
      "#5cf2d6",
      "#b9fbe7",
      "#ffe699",
      "#fff9f5",
    ],
    defaultBlockSize: 8,
    defaultDither: "BAYER_8",
    defaultOutline: true,
    defaultGlow: true,
    defaultScanlines: true,
    defaultPaletteSize: 12,
  },
  {
    id: "auto",
    name: "Auto",
    colors: [],
    defaultBlockSize: 8,
    defaultDither: "BAYER_8",
    defaultOutline: true,
    defaultGlow: false,
    defaultScanlines: false,
    defaultPaletteSize: 16,
    isAuto: true,
  },
];

const BAYER_4 = [
   0,  8,  2, 10,
  12,  4, 14,  6,
   3, 11,  1,  9,
  15,  7, 13,  5,
].map((v) => (v + 0.5) / 16 - 0.5);

const BAYER_8 = [
   0, 32,  8, 40,  2, 34, 10, 42,
  48, 16, 56, 24, 50, 18, 58, 26,
  12, 44,  4, 36, 14, 46,  6, 38,
  60, 28, 52, 20, 62, 30, 54, 22,
   3, 35, 11, 43,  1, 33,  9, 41,
  51, 19, 59, 27, 49, 17, 57, 25,
  15, 47,  7, 39, 13, 45,  5, 37,
  63, 31, 55, 23, 61, 29, 53, 21,
].map((v) => (v + 0.5) / 64 - 0.5);

export function hexToRgb(hex: string): [number, number, number] {
  const clean = hex.replace(/^#/, "").trim();
  if (clean.length === 3) {
    const r = parseInt(clean[0] + clean[0], 16) || 0;
    const g = parseInt(clean[1] + clean[1], 16) || 0;
    const b = parseInt(clean[2] + clean[2], 16) || 0;
    return [r, g, b];
  }
  const num = parseInt(clean.slice(0, 6), 16);
  if (Number.isNaN(num)) return [0, 0, 0];
  return [(num >> 16) & 255, (num >> 8) & 255, num & 255];
}

export function rgbToHex(r: number, g: number, b: number): string {
  const clamp = (v: number) => Math.max(0, Math.min(255, Math.round(v)));
  return (
    "#" +
    [clamp(r), clamp(g), clamp(b)]
      .map((x) => x.toString(16).padStart(2, "0"))
      .join("")
  );
}

export function getAllPresets(customPalettes: CustomPaletteDef[]): PresetDef[] {
  const mapped: PresetDef[] = customPalettes.map((cp) => ({
    id: cp.id,
    name: cp.name,
    colors: cp.colors,
    defaultBlockSize: 8,
    defaultDither: "BAYER_8",
    defaultOutline: true,
    defaultGlow: false,
    defaultScanlines: false,
    defaultPaletteSize: Math.max(4, Math.min(32, cp.colors.length)),
  }));
  return [...BUILT_IN_PRESETS, ...mapped];
}

export function resizePaletteRgb(
  baseHex: string[],
  targetSize: number
): Array<[number, number, number]> {
  const clamped = Math.max(4, Math.min(32, Math.round(targetSize)));
  if (baseHex.length === 0) return BUILT_IN_PRESETS[0].colors.map(hexToRgb);
  const baseRgb = baseHex.map(hexToRgb);
  if (baseRgb.length === clamped) return baseRgb;

  if (clamped < baseRgb.length) {
    return Array.from({ length: clamped }, (_, i) => {
      const idx = Math.round((i / Math.max(1, clamped - 1)) * (baseRgb.length - 1));
      return baseRgb[Math.max(0, Math.min(baseRgb.length - 1, idx))];
    });
  }

  return Array.from({ length: clamped }, (_, i) => {
    const pos = (i / Math.max(1, clamped - 1)) * (baseRgb.length - 1);
    const low = Math.floor(pos);
    const high = Math.min(baseRgb.length - 1, low + 1);
    const frac = pos - low;
    const c0 = baseRgb[low];
    const c1 = baseRgb[high];
    return [
      Math.round(c0[0] + (c1[0] - c0[0]) * frac),
      Math.round(c0[1] + (c1[1] - c0[1]) * frac),
      Math.round(c0[2] + (c1[2] - c0[2]) * frac),
    ];
  });
}

/**
 * Deterministic k-means++ color extraction matching AutoPalette.kt
 */
export function extractAutoPaletteHex(sourceCanvas: HTMLCanvasElement, k = 24): string[] {
  const sampleMax = 88;
  const scale = Math.min(1, sampleMax / Math.max(1, sourceCanvas.width, sourceCanvas.height));
  const sw = Math.max(1, Math.round(sourceCanvas.width * scale));
  const sh = Math.max(1, Math.round(sourceCanvas.height * scale));

  const tmp = document.createElement("canvas");
  tmp.width = sw;
  tmp.height = sh;
  const ctx = tmp.getContext("2d");
  if (!ctx) return BUILT_IN_PRESETS[0].colors;
  ctx.drawImage(sourceCanvas, 0, 0, sw, sh);
  const data = ctx.getImageData(0, 0, sw, sh).data;
  const total = sw * sh;
  if (total === 0) return BUILT_IN_PRESETS[0].colors;

  const rS = new Float32Array(total);
  const gS = new Float32Array(total);
  const bS = new Float32Array(total);
  for (let i = 0; i < total; i++) {
    rS[i] = data[i * 4];
    gS[i] = data[i * 4 + 1];
    bS[i] = data[i * 4 + 2];
  }

  const cR = new Float32Array(k);
  const cG = new Float32Array(k);
  const cB = new Float32Array(k);
  const mid = Math.floor(total / 2);
  cR[0] = rS[mid];
  cG[0] = gS[mid];
  cB[0] = bS[mid];

  const minDist = new Float32Array(total).fill(1e12);
  for (let c = 1; c < k; c++) {
    let farIdx = 0;
    let farDist = -1;
    const pr = cR[c - 1];
    const pg = cG[c - 1];
    const pb = cB[c - 1];
    for (let i = 0; i < total; i++) {
      const dr = rS[i] - pr;
      const dg = gS[i] - pg;
      const db = bS[i] - pb;
      const d = dr * dr * 0.3 + dg * dg * 0.59 + db * db * 0.11;
      if (d < minDist[i]) minDist[i] = d;
      if (minDist[i] > farDist) {
        farDist = minDist[i];
        farIdx = i;
      }
    }
    cR[c] = rS[farIdx];
    cG[c] = gS[farIdx];
    cB[c] = bS[farIdx];
  }

  const sumR = new Float32Array(k);
  const sumG = new Float32Array(k);
  const sumB = new Float32Array(k);
  const counts = new Int32Array(k);

  for (let iter = 0; iter < 12; iter++) {
    sumR.fill(0);
    sumG.fill(0);
    sumB.fill(0);
    counts.fill(0);
    for (let i = 0; i < total; i++) {
      let best = 0;
      let bestD = 1e12;
      const pr = rS[i];
      const pg = gS[i];
      const pb = bS[i];
      for (let c = 0; c < k; c++) {
        const dr = pr - cR[c];
        const dg = pg - cG[c];
        const db = pb - cB[c];
        const d = dr * dr * 0.3 + dg * dg * 0.59 + db * db * 0.11;
        if (d < bestD) {
          bestD = d;
          best = c;
        }
      }
      sumR[best] += pr;
      sumG[best] += pg;
      sumB[best] += pb;
      counts[best]++;
    }
    for (let c = 0; c < k; c++) {
      if (counts[c] > 0) {
        cR[c] = sumR[c] / counts[c];
        cG[c] = sumG[c] / counts[c];
        cB[c] = sumB[c] / counts[c];
      }
    }
  }

  const tuples: Array<[number, number, number]> = Array.from({ length: k }, (_, i) => [
    cR[i],
    cG[i],
    cB[i],
  ]);
  tuples.sort(
    (a, b) =>
      a[0] * 0.299 + a[1] * 0.587 + a[2] * 0.114 -
      (b[0] * 0.299 + b[1] * 0.587 + b[2] * 0.114)
  );
  return tuples.map(([r, g, b]) => rgbToHex(r, g, b));
}

/**
 * Decodes a user-selected File into a capped (<= 4096px long edge) HTMLCanvasElement.
 * Honors EXIF orientation automatically via browser image decoding. Never crashes.
 */
export async function decodeImageFileSafely(file: File): Promise<HTMLCanvasElement> {
  if (!file.type.startsWith("image/") && !/\.(jpe?g|png|webp|gif|bmp|heic|heif|avif|dng)$/i.test(file.name)) {
    throw new Error("Unsupported file type. Choose a JPEG, PNG, WebP, GIF, BMP, HEIC, or AVIF image.");
  }

  const bitmap = await createImageBitmap(file).catch(() => {
    throw new Error(
      `Could not decode "${file.name}". This format may not be supported by your browser/device decoder.`
    );
  });

  const maxEdge = 4096;
  const longEdge = Math.max(bitmap.width, bitmap.height);
  const scale = longEdge > maxEdge ? maxEdge / longEdge : 1;
  const w = Math.max(1, Math.round(bitmap.width * scale));
  const h = Math.max(1, Math.round(bitmap.height * scale));

  const canvas = document.createElement("canvas");
  canvas.width = w;
  canvas.height = h;
  const ctx = canvas.getContext("2d");
  if (!ctx) {
    bitmap.close();
    throw new Error("Could not initialize 2D canvas context.");
  }
  ctx.drawImage(bitmap, 0, 0, w, h);
  bitmap.close();
  return canvas;
}

/**
 * Procedural mathematical test card (sunset skyline + geometric sun + neon reflections)
 * generated purely via math in memory — zero copyrighted or bundled artwork!
 */
export function createProceduralTestCanvas(): HTMLCanvasElement {
  const w = 960;
  const h = 720;
  const canvas = document.createElement("canvas");
  canvas.width = w;
  canvas.height = h;
  const ctx = canvas.getContext("2d")!;

  // Smooth sunset sky gradient (ideal for testing Bayer 4/8 ordered dithering!)
  const sky = ctx.createLinearGradient(0, 0, 0, h * 0.68);
  sky.addColorStop(0, "#100826");
  sky.addColorStop(0.32, "#3d1c6e");
  sky.addColorStop(0.64, "#c83278");
  sky.addColorStop(0.86, "#ff8742");
  sky.addColorStop(1, "#ffe082");
  ctx.fillStyle = sky;
  ctx.fillRect(0, 0, w, h);

  // Geometric setting sun
  const sunGrad = ctx.createLinearGradient(0, h * 0.22, 0, h * 0.58);
  sunGrad.addColorStop(0, "#fff5b8");
  sunGrad.addColorStop(0.55, "#ff8e47");
  sunGrad.addColorStop(1, "#ff479b");
  ctx.fillStyle = sunGrad;
  ctx.beginPath();
  ctx.arc(w * 0.5, h * 0.43, 138, 0, Math.PI * 2);
  ctx.fill();

  // Procedural tower silhouettes
  const towers = [
    [40, 290, 95],
    [145, 230, 82],
    [240, 320, 74],
    [330, 200, 108],
    [455, 265, 86],
    [555, 185, 114],
    [685, 255, 92],
    [790, 220, 104],
    [900, 305, 70],
  ];

  for (const [x, topY, tw] of towers) {
    ctx.fillStyle = "#150c2b";
    ctx.fillRect(x, topY, tw, h * 0.68 - topY);

    // Lit geometric windows (cyan & pink accents)
    for (let wy = topY + 18; wy < h * 0.66; wy += 22) {
      for (let wx = x + 12; wx < x + tw - 16; wx += 20) {
        const seed = (wx * 17 + wy * 31) % 11;
        if (seed < 3) {
          ctx.fillStyle = seed === 0 ? "#4cf0e8" : "#ff5fa2";
          ctx.fillRect(wx, wy, 10, 10);
        }
      }
    }
  }

  // Harbor reflection below horizon
  const waterTop = h * 0.68;
  const water = ctx.createLinearGradient(0, waterTop, 0, h);
  water.addColorStop(0, "#2b1654");
  water.addColorStop(0.5, "#193a5e");
  water.addColorStop(1, "#0b0918");
  ctx.fillStyle = water;
  ctx.fillRect(0, waterTop, w, h - waterTop);

  for (let ry = waterTop + 8; ry < h; ry += 12) {
    const spread = 160 - (ry - waterTop) * 0.35;
    ctx.fillStyle = (ry / 12) % 2 === 0 ? "rgba(76, 240, 232, 0.55)" : "rgba(255, 95, 162, 0.55)";
    ctx.fillRect(w * 0.5 - spread * 0.5, ry, spread, 5);
  }

  return canvas;
}

export function applyGeometryCanvas(
  source: HTMLCanvasElement,
  params: EditParamsState,
  maxEdgeCap?: number
): HTMLCanvasElement {
  const rot = ((params.rotationDegrees % 360) + 360) % 360;
  const swapAxes = rot === 90 || rot === 270;
  const rw = swapAxes ? source.height : source.width;
  const rh = swapAxes ? source.width : source.height;

  const transformed = document.createElement("canvas");
  transformed.width = rw;
  transformed.height = rh;
  const tctx = transformed.getContext("2d")!;
  tctx.save();
  tctx.translate(rw / 2, rh / 2);
  tctx.rotate((rot * Math.PI) / 180);
  tctx.scale(params.flipHorizontal ? -1 : 1, params.flipVertical ? -1 : 1);
  tctx.drawImage(source, -source.width / 2, -source.height / 2);
  tctx.restore();

  let cx = 0;
  let cy = 0;
  let cw = rw;
  let ch = rh;

  if (params.cropAspect === "FREE") {
    const tx = Math.max(0, Math.min(0.42, params.freeTrimX));
    const ty = Math.max(0, Math.min(0.42, params.freeTrimY));
    cx = Math.round(tx * rw);
    cy = Math.round(ty * rh);
    cw = Math.max(1, Math.round((1 - tx * 2) * rw));
    ch = Math.max(1, Math.round((1 - ty * 2) * rh));
  } else {
    const ratioMap: Record<Exclude<CropAspectId, "FREE">, number> = {
      "1:1": 1,
      "4:3": 4 / 3,
      "16:9": 16 / 9,
      "9:16": 9 / 16,
    };
    const targetRatio = ratioMap[params.cropAspect];
    const currentRatio = rw / rh;
    if (currentRatio > targetRatio) {
      cw = Math.max(1, Math.round(rh * targetRatio));
      cx = Math.floor((rw - cw) / 2);
    } else {
      ch = Math.max(1, Math.round(rw / targetRatio));
      cy = Math.floor((rh - ch) / 2);
    }
  }

  let outW = cw;
  let outH = ch;
  if (maxEdgeCap && Math.max(cw, ch) > maxEdgeCap) {
    const sc = maxEdgeCap / Math.max(cw, ch);
    outW = Math.max(1, Math.round(cw * sc));
    outH = Math.max(1, Math.round(ch * sc));
  }

  const out = document.createElement("canvas");
  out.width = outW;
  out.height = outH;
  const octx = out.getContext("2d")!;
  octx.drawImage(transformed, cx, cy, cw, ch, 0, 0, outW, outH);
  return out;
}

function sampleBayer(mode: DitherModeId, gx: number, gy: number): number {
  if (mode === "OFF") return 0;
  if (mode === "BAYER_4") {
    return BAYER_4[((gy & 3) << 2) + (gx & 3)];
  }
  return BAYER_8[((gy & 7) << 3) + (gx & 7)];
}

/**
 * Core single-pass pixel effect matching PixelEffect.kt:
 * 1. Snap to square block grid & compute exact average color per block.
 * 2. Optional contrast/saturation boost + ordered Bayer 4/8 dithering BEFORE palette matching.
 * 3. Nearest color in active palette (perceptual RGB weights).
 * 4. Optional 1-px dark outline, bright cyan/pink neon glow, and crisp scanlines.
 */
export function renderPixelArtCanvas(
  cropped: HTMLCanvasElement,
  params: EditParamsState,
  paletteRgb: Array<[number, number, number]>
): HTMLCanvasElement {
  const sw = cropped.width;
  const sh = cropped.height;
  const sctx = cropped.getContext("2d")!;
  const srcData = sctx.getImageData(0, 0, sw, sh).data;

  const block = Math.max(2, Math.min(64, Math.round(params.blockSize)));
  const gridW = Math.max(1, Math.floor(sw / block));
  const gridH = Math.max(1, Math.floor(sh / block));
  const totalCells = gridW * gridH;

  const mappedR = new Uint8Array(totalCells);
  const mappedG = new Uint8Array(totalCells);
  const mappedB = new Uint8Array(totalCells);
  const lumGrid = new Float32Array(totalCells);
  const neonMask = new Float32Array(totalCells);

  const palLen = Math.max(1, Math.min(32, paletteRgb.length));
  const ditherStrength = 38;

  for (let gy = 0; gy < gridH; gy++) {
    const y0 = gy * block;
    const y1 = Math.min(sh, y0 + block);
    for (let gx = 0; gx < gridW; gx++) {
      const x0 = gx * block;
      const x1 = Math.min(sw, x0 + block);
      let rSum = 0;
      let gSum = 0;
      let bSum = 0;
      let cnt = 0;

      for (let py = y0; py < y1; py++) {
        let pIdx = (py * sw + x0) * 4;
        for (let px = x0; px < x1; px++) {
          rSum += srcData[pIdx];
          gSum += srcData[pIdx + 1];
          bSum += srcData[pIdx + 2];
          cnt++;
          pIdx += 4;
        }
      }

      const inv = 1 / Math.max(1, cnt);
      let rf = rSum * inv;
      let gf = gSum * inv;
      let bf = bSum * inv;

      if (params.boostContrastSaturation) {
        rf = (rf - 128) * 1.16 + 128;
        gf = (gf - 128) * 1.16 + 128;
        bf = (bf - 128) * 1.16 + 128;
        const gray = rf * 0.299 + gf * 0.587 + bf * 0.114;
        rf = gray + (rf - gray) * 1.24;
        gf = gray + (gf - gray) * 1.24;
        bf = gray + (bf - gray) * 1.24;
      }

      const d = sampleBayer(params.ditherMode, gx, gy) * ditherStrength;
      const dr = Math.max(0, Math.min(255, rf + d));
      const dg = Math.max(0, Math.min(255, gf + d));
      const db = Math.max(0, Math.min(255, bf + d));

      let bestIdx = 0;
      let bestDist = 1e12;
      for (let p = 0; p < palLen; p++) {
        const pc = paletteRgb[p];
        const rr = dr - pc[0];
        const gg = dg - pc[1];
        const bb = db - pc[2];
        const dist = rr * rr * 0.3 + gg * gg * 0.59 + bb * bb * 0.11;
        if (dist < bestDist) {
          bestDist = dist;
          bestIdx = p;
        }
      }

      const cellIdx = gy * gridW + gx;
      const [mr, mg, mb] = paletteRgb[bestIdx];
      mappedR[cellIdx] = mr;
      mappedG[cellIdx] = mg;
      mappedB[cellIdx] = mb;

      const lum = (mr * 0.299 + mg * 0.587 + mb * 0.114) / 255;
      lumGrid[cellIdx] = lum;

      const isCyan = mg > 165 && mb > 180 && mb - mr > 45;
      const isPink = mr > 180 && mb > 110 && mr - mg > 55;
      neonMask[cellIdx] = (isCyan || isPink) && lum > 0.45 ? 1 : 0;
    }
  }

  const finalR = new Uint8Array(totalCells);
  const finalG = new Uint8Array(totalCells);
  const finalB = new Uint8Array(totalCells);

  for (let gy = 0; gy < gridH; gy++) {
    for (let gx = 0; gx < gridW; gx++) {
      const idx = gy * gridW + gx;
      let r = mappedR[idx];
      let g = mappedG[idx];
      let b = mappedB[idx];

      if (params.outline) {
        const lumHere = lumGrid[idx];
        const lumRight = lumGrid[gy * gridW + Math.min(gridW - 1, gx + 1)];
        const lumDown = lumGrid[Math.min(gridH - 1, gy + 1) * gridW + gx];
        if (Math.max(lumRight - lumHere, lumDown - lumHere) > 0.22) {
          r *= 0.32;
          g *= 0.28;
          b *= 0.38;
        }
      }

      if (params.neonGlow) {
        let nWeight = 0;
        let gR = 0;
        let gG = 0;
        let gB = 0;
        for (let ny = Math.max(0, gy - 1); ny <= Math.min(gridH - 1, gy + 1); ny++) {
          for (let nx = Math.max(0, gx - 1); nx <= Math.min(gridW - 1, gx + 1); nx++) {
            const nIdx = ny * gridW + nx;
            if (neonMask[nIdx] > 0) {
              nWeight += 1;
              gR += mappedR[nIdx];
              gG += mappedG[nIdx];
              gB += mappedB[nIdx];
            }
          }
        }
        if (nWeight > 0) {
          const strength = Math.min(0.32, nWeight * 0.065);
          r = Math.min(255, r + (gR / nWeight) * strength);
          g = Math.min(255, g + (gG / nWeight) * strength);
          b = Math.min(255, b + (gB / nWeight) * strength);
        }
      }

      finalR[idx] = Math.round(r);
      finalG[idx] = Math.round(g);
      finalB[idx] = Math.round(b);
    }
  }

  const outW = gridW * block;
  const outH = gridH * block;
  const outCanvas = document.createElement("canvas");
  outCanvas.width = outW;
  outCanvas.height = outH;
  const octx = outCanvas.getContext("2d")!;
  const outImg = octx.createImageData(outW, outH);
  const outBuf = outImg.data;

  for (let py = 0; py < outH; py++) {
    const gy = Math.min(gridH - 1, Math.floor(py / block));
    const scanFactor = params.scanlines && py % 2 === 1 ? 0.8 : 1;
    const gridRow = gy * gridW;
    let outPtr = py * outW * 4;

    for (let px = 0; px < outW; px++) {
      const gx = Math.min(gridW - 1, Math.floor(px / block));
      const cIdx = gridRow + gx;
      outBuf[outPtr] = Math.round(finalR[cIdx] * scanFactor);
      outBuf[outPtr + 1] = Math.round(finalG[cIdx] * scanFactor);
      outBuf[outPtr + 2] = Math.round(finalB[cIdx] * scanFactor);
      outBuf[outPtr + 3] = 255;
      outPtr += 4;
    }
  }

  octx.putImageData(outImg, 0, 0);
  return outCanvas;
}

export function upscaleCanvasNearest(
  source: HTMLCanvasElement,
  upscale: number
): HTMLCanvasElement {
  const factor = Math.max(1, Math.min(8, Math.round(upscale)));
  if (factor === 1) return source;
  const maxSafeEdge = 8192;
  const maxSide = Math.max(source.width, source.height);
  const safeFactor =
    maxSide * factor > maxSafeEdge ? Math.max(1, Math.floor(maxSafeEdge / maxSide)) : factor;

  const out = document.createElement("canvas");
  out.width = source.width * safeFactor;
  out.height = source.height * safeFactor;
  const ctx = out.getContext("2d")!;
  ctx.imageSmoothingEnabled = false;
  ctx.drawImage(source, 0, 0, out.width, out.height);
  return out;
}
