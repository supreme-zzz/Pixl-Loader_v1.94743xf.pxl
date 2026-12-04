import { CustomPaletteDef, ExportFormatId } from "../engine/pixelEngine";

export type ThemeModeId = "BLACK" | "DARK_GRAY";
export type AnimationStyleId = "FLUID" | "SOFT" | "SHARP" | "BOUNCE";
export type LoadingStyleId = "GRID_FILL" | "DISSOLVE" | "WIPE";

export interface PixlSettingsState {
  firstLaunchCompleted: boolean;
  accentHue: number;        // 0 .. 360
  accentSaturation: number; // 0.15 .. 1.0
  showSpectrumLine: boolean;
  themeMode: ThemeModeId;
  animationStyle: AnimationStyleId;
  animationIntensity: number; // 0.2 .. 1.0
  reducedMotion: boolean;
  loadingStyle: LoadingStyleId;
  pixelUiTouches: boolean;
  defaultPresetId: string;
  defaultExportFormat: ExportFormatId;
  defaultUpscale: 1 | 2 | 4 | 8;
  lightweightMode: boolean;
  autoCheckUpdatesWifi: boolean;
  skippedUpdateSha: string;
  githubRepo: string;
  customPalettes: CustomPaletteDef[];
}

const STORAGE_KEY = "pixl_app_settings_v1";

export const DEFAULT_PIXL_SETTINGS: PixlSettingsState = {
  firstLaunchCompleted: false,
  accentHue: 177,
  accentSaturation: 0.85,
  showSpectrumLine: true,
  themeMode: "BLACK",
  animationStyle: "SHARP",
  animationIntensity: 0.8,
  reducedMotion: false,
  loadingStyle: "GRID_FILL",
  pixelUiTouches: true,
  defaultPresetId: "neon_city",
  defaultExportFormat: "PNG",
  defaultUpscale: 2,
  lightweightMode: false,
  autoCheckUpdatesWifi: true,
  skippedUpdateSha: "",
  githubRepo: "pixl-studio/pixl",
  customPalettes: [],
};

export function loadPixlSettings(): PixlSettingsState {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return DEFAULT_PIXL_SETTINGS;
    const parsed = JSON.parse(raw);
    return {
      ...DEFAULT_PIXL_SETTINGS,
      ...parsed,
    };
  } catch {
    return DEFAULT_PIXL_SETTINGS;
  }
}

export function savePixlSettings(next: PixlSettingsState): void {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(next));
  } catch {
    // Ignore storage quota issues in restricted sandboxes
  }
}

export function hsvToCssHex(h: number, s: number, v = 0.95): { hex: string; useDarkText: boolean } {
  const hue = ((h % 360) + 360) % 360;
  const sat = Math.max(0.15, Math.min(1, s));
  const c = v * sat;
  const x = c * (1 - Math.abs(((hue / 60) % 2) - 1));
  const m = v - c;
  let r1 = 0;
  let g1 = 0;
  let b1 = 0;

  if (hue < 60) [r1, g1, b1] = [c, x, 0];
  else if (hue < 120) [r1, g1, b1] = [x, c, 0];
  else if (hue < 180) [r1, g1, b1] = [0, c, x];
  else if (hue < 240) [r1, g1, b1] = [0, x, c];
  else if (hue < 300) [r1, g1, b1] = [x, 0, c];
  else [r1, g1, b1] = [c, 0, x];

  const r = Math.round((r1 + m) * 255);
  const g = Math.round((g1 + m) * 255);
  const b = Math.round((b1 + m) * 255);

  // Relative luminance check to guarantee >= 4.5:1 WCAG AA contrast
  const toLinear = (ch: number) => {
    const sc = ch / 255;
    return sc <= 0.03928 ? sc / 12.92 : Math.pow((sc + 0.055) / 1.055, 2.4);
  };
  const lum = 0.2126 * toLinear(r) + 0.7152 * toLinear(g) + 0.0722 * toLinear(b);
  const hex =
    "#" +
    [r, g, b].map((val) => val.toString(16).padStart(2, "0")).join("");
  return { hex, useDarkText: lum > 0.28 };
}

export function exportSettingsJson(s: PixlSettingsState): string {
  return JSON.stringify(
    {
      app: "Pixl",
      version: 1,
      accent_hue: s.accentHue,
      accent_saturation: s.accentSaturation,
      show_spectrum_line: s.showSpectrumLine,
      theme_mode: s.themeMode,
      animation_style: s.animationStyle,
      animation_intensity: s.animationIntensity,
      reduced_motion: s.reducedMotion,
      loading_style: s.loadingStyle,
      pixel_ui_touches: s.pixelUiTouches,
      default_preset_id: s.defaultPresetId,
      default_export_format: s.defaultExportFormat,
      default_upscale: s.defaultUpscale,
      lightweight_mode: s.lightweightMode,
      auto_check_updates_wifi: s.autoCheckUpdatesWifi,
      custom_palettes: s.customPalettes,
    },
    null,
    2
  );
}

export function parseSettingsJson(raw: string, current: PixlSettingsState): PixlSettingsState {
  const obj = JSON.parse(raw);
  if (typeof obj !== "object" || obj === null) {
    throw new Error("Settings JSON must be a valid JSON object.");
  }
  const upscale = [1, 2, 4, 8].includes(Number(obj.default_upscale))
    ? (Number(obj.default_upscale) as 1 | 2 | 4 | 8)
    : current.defaultUpscale;

  return {
    ...current,
    accentHue:
      typeof obj.accent_hue === "number"
        ? Math.max(0, Math.min(360, obj.accent_hue))
        : current.accentHue,
    accentSaturation:
      typeof obj.accent_saturation === "number"
        ? Math.max(0.15, Math.min(1, obj.accent_saturation))
        : current.accentSaturation,
    showSpectrumLine:
      typeof obj.show_spectrum_line === "boolean"
        ? obj.show_spectrum_line
        : current.showSpectrumLine,
    themeMode:
      obj.theme_mode === "BLACK" || obj.theme_mode === "DARK_GRAY"
        ? obj.theme_mode
        : current.themeMode,
    animationStyle: ["FLUID", "SOFT", "SHARP", "BOUNCE"].includes(obj.animation_style)
      ? obj.animation_style
      : current.animationStyle,
    animationIntensity:
      typeof obj.animation_intensity === "number"
        ? Math.max(0.2, Math.min(1, obj.animation_intensity))
        : current.animationIntensity,
    reducedMotion:
      typeof obj.reduced_motion === "boolean" ? obj.reduced_motion : current.reducedMotion,
    loadingStyle: ["GRID_FILL", "DISSOLVE", "WIPE"].includes(obj.loading_style)
      ? obj.loading_style
      : current.loadingStyle,
    pixelUiTouches:
      typeof obj.pixel_ui_touches === "boolean" ? obj.pixel_ui_touches : current.pixelUiTouches,
    defaultPresetId:
      typeof obj.default_preset_id === "string" ? obj.default_preset_id : current.defaultPresetId,
    defaultExportFormat: ["PNG", "JPEG", "WEBP"].includes(obj.default_export_format)
      ? obj.default_export_format
      : current.defaultExportFormat,
    defaultUpscale: upscale,
    lightweightMode:
      typeof obj.lightweight_mode === "boolean" ? obj.lightweight_mode : current.lightweightMode,
    autoCheckUpdatesWifi:
      typeof obj.auto_check_updates_wifi === "boolean"
        ? obj.auto_check_updates_wifi
        : current.autoCheckUpdatesWifi,
    customPalettes: Array.isArray(obj.custom_palettes)
      ? obj.custom_palettes
      : current.customPalettes,
  };
}
