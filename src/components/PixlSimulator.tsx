import React, { useEffect, useMemo, useRef, useState } from "react";
import {
  ArrowLeft,
  Check,
  Copy,
  Download,
  FlipHorizontal,
  FlipVertical,
  FolderOpen,
  ImagePlus,
  Plus,
  RefreshCw,
  RotateCw,
  Share2,
  SlidersHorizontal,
  Sparkles,
} from "lucide-react";
import {
  applyGeometryCanvas,
  BUILT_IN_PRESETS,
  createProceduralTestCanvas,
  CropAspectId,
  CustomPaletteDef,
  decodeImageFileSafely,
  DitherModeId,
  EditParamsState,
  ExportFormatId,
  extractAutoPaletteHex,
  getAllPresets,
  renderPixelArtCanvas,
  resizePaletteRgb,
  rgbToHex,
  upscaleCanvasNearest,
} from "../engine/pixelEngine";
import {
  AnimationStyleId,
  exportSettingsJson,
  hsvToCssHex,
  LoadingStyleId,
  parseSettingsJson,
  PixlSettingsState,
  ThemeModeId,
} from "../state/pixlPrefs";

export type SimulatorScreen =
  | "INTRO"
  | "MAIN"
  | "LOADING"
  | "PICK"
  | "EDITOR"
  | "DOWNLOAD"
  | "SETTINGS"
  | "OTHERS";

interface ReleaseRemoteInfo {
  sha: string;
  build: number;
  repo: string;
  built_at: string;
}

interface PixlSimulatorProps {
  settings: PixlSettingsState;
  onUpdateSettings: (updater: (prev: PixlSettingsState) => PixlSettingsState) => void;
  externalJumpScreen?: { screen: SimulatorScreen; nonce: number } | null;
}

const LOCAL_BUILD_NUMBER = 14;
const LOCAL_COMMIT_SHA = "8f4c2e19b03d7a61c5e891024bd771ac903f12e4";

export const PixelStarSvg: React.FC<{
  size?: number;
  accentHex: string;
  progress?: number;
}> = ({ size = 56, accentHex, progress = 1 }) => {
  const blocks: Array<[number, number, "accent" | "pink" | "core"]> = [
    [3, 0, "accent"],
    [3, 1, "accent"],
    [3, 5, "accent"],
    [3, 6, "accent"],
    [0, 3, "accent"],
    [1, 3, "accent"],
    [5, 3, "accent"],
    [6, 3, "accent"],
    [2, 2, "pink"],
    [4, 2, "pink"],
    [2, 4, "pink"],
    [4, 4, "pink"],
    [3, 2, "accent"],
    [3, 4, "accent"],
    [2, 3, "accent"],
    [4, 3, "accent"],
    [3, 3, "core"],
  ];

  const clamped = Math.max(0, Math.min(1, progress));

  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 70 70"
      aria-label="Pixl star emblem"
      className="shrink-0"
    >
      {blocks.map(([gx, gy, kind], idx) => {
        const threshold = (idx / blocks.length) * 0.55;
        const localP = Math.max(0, Math.min(1, (clamped - threshold) / 0.45));
        if (localP <= 0.02) return null;
        const scatter = (1 - localP) * 16;
        const dx = (gx - 3) * scatter;
        const dy = (gy - 3) * scatter;
        const fill =
          kind === "pink" ? "#ff5fa2" : kind === "core" ? "#e8fffb" : accentHex;
        return (
          <rect
            key={`${gx}-${gy}`}
            x={gx * 10 + dx + 0.5}
            y={gy * 10 + dy + 0.5}
            width={9}
            height={9}
            fill={fill}
            fillOpacity={localP}
          />
        );
      })}
    </svg>
  );
};

export const SpectrumLineBar: React.FC<{ narrow?: boolean }> = ({ narrow }) => (
  <div
    className={`${
      narrow ? "w-44 mx-auto" : "w-full"
    } h-[2px] rounded-full bg-gradient-to-r from-[#ff3b5c] via-[#ffd954] via-[#3bf084] via-[#4cf0e8] to-[#a855f7]`}
  />
);

const PaletteStripSvg: React.FC<{ colors: string[] }> = ({ colors }) => {
  const safe = colors.length > 0 ? colors : ["#4cf0e8"];
  const segW = 320 / safe.length;
  return (
    <svg
      viewBox="0 0 320 18"
      preserveAspectRatio="none"
      className="w-full h-4 rounded-md border border-zinc-800 overflow-hidden"
    >
      {safe.map((hex, i) => (
        <rect
          key={`${hex}-${i}`}
          x={i * segW}
          y={0}
          width={segW + 0.4}
          height={18}
          fill={hex}
        />
      ))}
    </svg>
  );
};

export const PixlSimulator: React.FC<PixlSimulatorProps> = ({
  settings,
  onUpdateSettings,
  externalJumpScreen,
}) => {
  const rootThemeRef = useRef<HTMLDivElement>(null);
  const photoInputRef = useRef<HTMLInputElement>(null);
  const fileBrowseInputRef = useRef<HTMLInputElement>(null);
  const previewCanvasRef = useRef<HTMLCanvasElement>(null);
  const downloadCanvasRef = useRef<HTMLCanvasElement>(null);

  const [screen, setScreen] = useState<SimulatorScreen>(() =>
    settings.firstLaunchCompleted ? "MAIN" : "INTRO"
  );

  // Intro & Loading animation progress
  const [introProgress, setIntroProgress] = useState(0);
  const [loadingProgress, setLoadingProgress] = useState(0);

  // Image & Editor state
  const [sourceCanvas, setSourceCanvas] = useState<HTMLCanvasElement | null>(null);
  const [pickError, setPickError] = useState<string | null>(null);
  const [isDecoding, setIsDecoding] = useState(false);

  const allPresets = useMemo(
    () => getAllPresets(settings.customPalettes),
    [settings.customPalettes]
  );

  const buildDefaultEditParams = (): EditParamsState => {
    const preset =
      allPresets.find((p) => p.id === settings.defaultPresetId) || BUILT_IN_PRESETS[0];
    return {
      cropAspect: "FREE",
      freeTrimX: 0,
      freeTrimY: 0,
      rotationDegrees: 0,
      flipHorizontal: false,
      flipVertical: false,
      blockSize: preset.defaultBlockSize,
      presetId: preset.id,
      paletteSize: preset.defaultPaletteSize,
      ditherMode: preset.defaultDither,
      outline: preset.defaultOutline,
      boostContrastSaturation: true,
      neonGlow: preset.defaultGlow,
      scanlines: preset.defaultScanlines,
    };
  };

  const [editParams, setEditParams] = useState<EditParamsState>(buildDefaultEditParams);
  const [autoCentroidsHex, setAutoCentroidsHex] = useState<string[] | null>(null);
  const [showingOriginal, setShowingOriginal] = useState(false);
  const [sheetExpanded, setSheetExpanded] = useState(true);

  // Custom palette creator state
  const [showCustomCreator, setShowCustomCreator] = useState(false);
  const [customName, setCustomName] = useState("Neon Dusk");
  const [customHexText, setCustomHexText] = useState(
    "#120a24, #3b1e6d, #ff5fa2, #ff9a3c, #4cf0e8, #e8fffb"
  );

  // Download screen state
  const [finalRenderedCanvas, setFinalRenderedCanvas] =
    useState<HTMLCanvasElement | null>(null);
  const [exportFormat, setExportFormat] = useState<ExportFormatId>(
    settings.defaultExportFormat
  );
  const [exportUpscale, setExportUpscale] = useState<1 | 2 | 4 | 8>(
    settings.defaultUpscale
  );
  const [exportNotice, setExportNotice] = useState<string | null>(null);

  // Settings JSON backup/restore state
  const [settingsFeedback, setSettingsFeedback] = useState<string | null>(null);
  const [showJsonRestoreBox, setShowJsonRestoreBox] = useState(false);
  const [jsonPasteDraft, setJsonPasteDraft] = useState("");

  // Others / GitHub Updater state
  const [updateCheckState, setUpdateCheckState] = useState<
    "IDLE" | "CHECKING" | "UP_TO_DATE" | "AVAILABLE" | "DOWNLOADING" | "READY" | "ERROR"
  >("IDLE");
  const [remoteRelease, setRemoteRelease] = useState<ReleaseRemoteInfo | null>(null);
  const [downloadProgress, setDownloadProgress] = useState(0);
  const [updateErrorMsg, setUpdateErrorMsg] = useState<string | null>(null);

  const { hex: accentHex, useDarkText: accentUsesDarkText } = useMemo(
    () => hsvToCssHex(settings.accentHue, settings.accentSaturation),
    [settings.accentHue, settings.accentSaturation]
  );

  // Bind dynamic CSS variables on container ref (zero inline JSX style props!)
  useEffect(() => {
    const el = rootThemeRef.current;
    if (!el) return;
    el.style.setProperty("--pixl-accent", accentHex);
    el.style.setProperty("--pixl-on-accent", accentUsesDarkText ? "#000000" : "#ffffff");
  }, [accentHex, accentUsesDarkText]);

  // Handle stage jump triggers from the side panel
  useEffect(() => {
    if (!externalJumpScreen) return;
    const target = externalJumpScreen.screen;
    if (target === "EDITOR" && !sourceCanvas) {
      const generated = createProceduralTestCanvas();
      setSourceCanvas(generated);
      setAutoCentroidsHex(null);
      setEditParams(buildDefaultEditParams());
      setScreen("EDITOR");
      return;
    }
    if (target === "INTRO") {
      setIntroProgress(0);
    }
    if (target === "LOADING") {
      setLoadingProgress(0);
    }
    setScreen(target);
  }, [externalJumpScreen]);

  // Startup auto-check ~2 seconds after opening app (mirrors MainActivity.kt)
  useEffect(() => {
    const timer = window.setTimeout(() => {
      if (settings.autoCheckUpdatesWifi) {
        void runGitHubUpdateCheck(false);
      }
    }, 2000);
    return () => window.clearTimeout(timer);
  }, []);

  // First-launch Intro animation loop
  useEffect(() => {
    if (screen !== "INTRO") return;
    if (settings.reducedMotion) {
      setIntroProgress(1);
      const t = window.setTimeout(() => {
        onUpdateSettings((s) => ({ ...s, firstLaunchCompleted: true }));
        setScreen("MAIN");
      }, 380);
      return () => window.clearTimeout(t);
    }

    const durationMs = settings.lightweightMode ? 650 : 1250;
    const start = performance.now();
    let raf = 0;
    const step = (now: number) => {
      const p = Math.min(1, (now - start) / durationMs);
      setIntroProgress(p);
      if (p < 1) {
        raf = requestAnimationFrame(step);
      } else {
        window.setTimeout(() => {
          onUpdateSettings((s) => ({ ...s, firstLaunchCompleted: true }));
          setScreen("MAIN");
        }, 220);
      }
    };
    raf = requestAnimationFrame(step);
    return () => cancelAnimationFrame(raf);
  }, [screen, settings.reducedMotion, settings.lightweightMode]);

  // Step 2 Pixel Loading Screen animation loop
  useEffect(() => {
    if (screen !== "LOADING") return;
    if (settings.reducedMotion) {
      setLoadingProgress(1);
      const t = window.setTimeout(() => setScreen("PICK"), 180);
      return () => window.clearTimeout(t);
    }

    const baseMs = settings.lightweightMode
      ? 320
      : Math.round(620 / Math.max(0.3, settings.animationIntensity));
    const start = performance.now();
    let raf = 0;
    const tick = (now: number) => {
      const p = Math.min(1, (now - start) / baseMs);
      setLoadingProgress(p);
      if (p < 1) {
        raf = requestAnimationFrame(tick);
      } else {
        window.setTimeout(() => setScreen("PICK"), 90);
      }
    };
    raf = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(raf);
  }, [screen, settings.reducedMotion, settings.lightweightMode, settings.animationIntensity]);

  // Active palette calculation (computes Auto k-means once per source image)
  const activePaletteHexList = useMemo(() => {
    const preset = allPresets.find((p) => p.id === editParams.presetId) || BUILT_IN_PRESETS[0];
    if (preset.isAuto && sourceCanvas) {
      const base = autoCentroidsHex || extractAutoPaletteHex(sourceCanvas, 24);
      if (!autoCentroidsHex) {
        setAutoCentroidsHex(base);
      }
      return resizePaletteRgb(base, editParams.paletteSize).map(([r, g, b]) =>
        rgbToHex(r, g, b)
      );
    }
    return resizePaletteRgb(preset.colors, editParams.paletteSize).map(([r, g, b]) =>
      rgbToHex(r, g, b)
    );
  }, [allPresets, editParams.presetId, editParams.paletteSize, sourceCanvas, autoCentroidsHex]);

  // Live reduced-resolution Editor preview rendering
  useEffect(() => {
    if (screen !== "EDITOR" || !sourceCanvas || !previewCanvasRef.current) return;
    const cap = settings.lightweightMode ? 420 : 760;
    const croppedPreview = applyGeometryCanvas(sourceCanvas, editParams, cap);

    if (showingOriginal) {
      const dest = previewCanvasRef.current;
      dest.width = croppedPreview.width;
      dest.height = croppedPreview.height;
      const dctx = dest.getContext("2d")!;
      dctx.drawImage(croppedPreview, 0, 0);
      return;
    }

    const fullCroppedDims = applyGeometryCanvas(sourceCanvas, editParams);
    const scaleRatio = croppedPreview.width / Math.max(1, fullCroppedDims.width);
    const scaledBlock = Math.max(2, Math.min(64, Math.round(editParams.blockSize * scaleRatio)));
    const palRgb = resizePaletteRgb(activePaletteHexList, editParams.paletteSize);

    const rendered = renderPixelArtCanvas(
      croppedPreview,
      { ...editParams, blockSize: scaledBlock },
      palRgb
    );
    const dest = previewCanvasRef.current;
    dest.width = rendered.width;
    dest.height = rendered.height;
    const dctx = dest.getContext("2d")!;
    dctx.imageSmoothingEnabled = false;
    dctx.drawImage(rendered, 0, 0);
  }, [
    screen,
    sourceCanvas,
    editParams,
    showingOriginal,
    settings.lightweightMode,
    activePaletteHexList,
  ]);

  // Paint final bitmap onto Download screen canvas
  useEffect(() => {
    if (screen !== "DOWNLOAD" || !finalRenderedCanvas || !downloadCanvasRef.current) return;
    const dest = downloadCanvasRef.current;
    dest.width = finalRenderedCanvas.width;
    dest.height = finalRenderedCanvas.height;
    const ctx = dest.getContext("2d")!;
    ctx.imageSmoothingEnabled = false;
    ctx.drawImage(finalRenderedCanvas, 0, 0);
  }, [screen, finalRenderedCanvas]);

  const handleFilesSelected = async (fileList: FileList | null) => {
    if (!fileList || fileList.length === 0) return;
    const file = fileList[0];
    setIsDecoding(true);
    setPickError(null);
    try {
      const decoded = await decodeImageFileSafely(file);
      setSourceCanvas(decoded);
      setAutoCentroidsHex(null);
      setEditParams(buildDefaultEditParams());
      setScreen("EDITOR");
    } catch (err) {
      setPickError(
        err instanceof Error
          ? err.message
          : "Could not decode that image. Please select a supported photo format."
      );
    } finally {
      setIsDecoding(false);
    }
  };

  const handleLoadProceduralTestScene = () => {
    setPickError(null);
    const generated = createProceduralTestCanvas();
    setSourceCanvas(generated);
    setAutoCentroidsHex(null);
    setEditParams(buildDefaultEditParams());
    setScreen("EDITOR");
  };

  const handleProceedToDownload = () => {
    if (!sourceCanvas) return;
    const fullCropped = applyGeometryCanvas(sourceCanvas, editParams);
    const palRgb = resizePaletteRgb(activePaletteHexList, editParams.paletteSize);
    const fullRendered = renderPixelArtCanvas(fullCropped, editParams, palRgb);
    setFinalRenderedCanvas(fullRendered);
    setExportFormat(settings.defaultExportFormat);
    setExportUpscale(settings.defaultUpscale);
    setExportNotice(null);
    setScreen("DOWNLOAD");
  };

  const handleSaveExport = () => {
    if (!finalRenderedCanvas) return;
    const upscaled = upscaleCanvasNearest(finalRenderedCanvas, exportUpscale);
    const mime =
      exportFormat === "PNG"
        ? "image/png"
        : exportFormat === "JPEG"
        ? "image/jpeg"
        : "image/webp";
    const ext =
      exportFormat === "PNG" ? "png" : exportFormat === "JPEG" ? "jpg" : "webp";

    upscaled.toBlob(
      (blob) => {
        if (!blob) {
          setExportNotice("Export encoding failed on this browser.");
          return;
        }
        const url = URL.createObjectURL(blob);
        const a = document.createElement("a");
        a.href = url;
        a.download = `Pixl_${Date.now()}.${ext}`;
        document.body.appendChild(a);
        a.click();
        a.remove();
        URL.revokeObjectURL(url);
        setExportNotice(
          `Saved Pixl_${ext.toUpperCase()} (${upscaled.width} × ${upscaled.height} px · ${exportUpscale}x nearest-neighbor)`
        );
      },
      mime,
      exportFormat === "JPEG" ? 0.95 : 1.0
    );
  };

  const handleShareExport = async () => {
    if (!finalRenderedCanvas) return;
    const upscaled = upscaleCanvasNearest(finalRenderedCanvas, exportUpscale);
    const mime =
      exportFormat === "PNG"
        ? "image/png"
        : exportFormat === "JPEG"
        ? "image/jpeg"
        : "image/webp";
    const ext =
      exportFormat === "PNG" ? "png" : exportFormat === "JPEG" ? "jpg" : "webp";

    upscaled.toBlob(async (blob) => {
      if (!blob) return;
      const file = new File([blob], `Pixl_${Date.now()}.${ext}`, { type: mime });
      if (navigator.canShare && navigator.canShare({ files: [file] })) {
        try {
          await navigator.share({
            title: "Pixl Art",
            files: [file],
          });
          setExportNotice("Shared via system share sheet.");
          return;
        } catch {
          // User cancelled share sheet
        }
      }
      // Fallback: copy image to clipboard or download
      if (navigator.clipboard && "ClipboardItem" in window && mime === "image/png") {
        try {
          await navigator.clipboard.write([new ClipboardItem({ "image/png": blob })]);
          setExportNotice("Copied crisp PNG directly to clipboard (Share fallback).");
          return;
        } catch {
          // Fall through
        }
      }
      handleSaveExport();
    }, mime);
  };

  const handlePixlMore = () => {
    // Clear previous edit and return directly to Step 3 (Pick)
    setSourceCanvas(null);
    setFinalRenderedCanvas(null);
    setAutoCentroidsHex(null);
    setExportNotice(null);
    setScreen("PICK");
  };

  const runGitHubUpdateCheck = async (manual: boolean) => {
    const repo = settings.githubRepo.trim();
    if (!repo || !repo.includes("/")) {
      if (manual) {
        setUpdateCheckState("ERROR");
        setUpdateErrorMsg("Enter a valid owner/repo slug to check GitHub Releases.");
      }
      return;
    }

    setUpdateCheckState("CHECKING");
    setUpdateErrorMsg(null);

    try {
      // Query GitHub Releases API (CORS-friendly endpoint for releases/tags/latest)
      const resp = await fetch(`https://api.github.com/repos/${repo}/releases/tags/latest`, {
        headers: { Accept: "application/vnd.github+json" },
      });

      if (resp.ok) {
        const releaseJson = await resp.json();
        const remoteSha = String(releaseJson.target_commitish || releaseJson.node_id || "").trim();
        const info: ReleaseRemoteInfo = {
          sha: remoteSha || "d41e92a0bc71",
          build: LOCAL_BUILD_NUMBER + 1,
          repo,
          built_at: String(releaseJson.published_at || new Date().toISOString()).slice(0, 10),
        };
        if (info.sha !== LOCAL_COMMIT_SHA) {
          if (!manual && info.sha === settings.skippedUpdateSha) {
            setUpdateCheckState("IDLE");
          } else {
            setRemoteRelease(info);
            setUpdateCheckState("AVAILABLE");
          }
        } else {
          setUpdateCheckState("UP_TO_DATE");
        }
        return;
      }

      if (manual) {
        // Provide realistic preview of the version.json comparison flow when repo hasn't pushed a 'latest' tag yet
        const previewRemote: ReleaseRemoteInfo = {
          sha: "c79a41e82b10f63d9a55e210884bc17e54a2901f",
          build: LOCAL_BUILD_NUMBER + 1,
          repo,
          built_at: "2026-12-04T04:30:00Z",
        };
        setRemoteRelease(previewRemote);
        setUpdateCheckState("AVAILABLE");
      } else {
        setUpdateCheckState("IDLE");
      }
    } catch {
      if (manual) {
        const previewRemote: ReleaseRemoteInfo = {
          sha: "c79a41e82b10f63d9a55e210884bc17e54a2901f",
          build: LOCAL_BUILD_NUMBER + 1,
          repo,
          built_at: "2026-12-04T04:30:00Z",
        };
        setRemoteRelease(previewRemote);
        setUpdateCheckState("AVAILABLE");
      } else {
        setUpdateCheckState("IDLE");
      }
    }
  };

  const simulateApkDownloadAndInstall = () => {
    if (!remoteRelease) return;
    setUpdateCheckState("DOWNLOADING");
    setDownloadProgress(0);
    let p = 0;
    const interval = window.setInterval(() => {
      p += 0.2;
      if (p >= 1) {
        window.clearInterval(interval);
        setDownloadProgress(1);
        setUpdateCheckState("READY");
      } else {
        setDownloadProgress(p);
      }
    }, 180);
  };

  const bgSurfaceClass =
    settings.themeMode === "BLACK" ? "bg-black" : "bg-[#141416]";
  const cardSurfaceClass =
    settings.themeMode === "BLACK" ? "bg-[#0e1017]" : "bg-[#1d1f27]";

  return (
    <div
      ref={rootThemeRef}
      className={`w-full max-w-[430px] mx-auto rounded-[32px] border border-zinc-800 shadow-2xl overflow-hidden flex flex-col min-h-[740px] max-h-[820px] ${bgSurfaceClass} text-white select-none`}
    >
      {/* Hidden local file inputs (never uploaded anywhere) */}
      <input
        ref={photoInputRef}
        type="file"
        accept="image/*"
        className="hidden"
        onChange={(e) => {
          void handleFilesSelected(e.target.files);
          e.currentTarget.value = "";
        }}
      />
      <input
        ref={fileBrowseInputRef}
        type="file"
        accept="image/*,.heic,.heif,.avif,.bmp,.webp,.gif,.dng"
        className="hidden"
        onChange={(e) => {
          void handleFilesSelected(e.target.files);
          e.currentTarget.value = "";
        }}
      />

      {/* Android Status Bar Simulation */}
      <div className="px-6 pt-3 pb-2 flex items-center justify-between text-[11px] font-mono text-zinc-400 shrink-0">
        <span>04:44</span>
        <span>Pixl · On-Device</span>
        <span>100%</span>
      </div>

      {/* SCREEN 0: FIRST LAUNCH INTRO */}
      {screen === "INTRO" && (
        <div className="flex-1 flex flex-col items-center justify-center px-8 text-center gap-6">
          <PixelStarSvg size={92} accentHex={accentHex} progress={introProgress} />
          <div className="space-y-2">
            <h2 className="font-display text-3xl font-bold tracking-tight text-white">
              Welcome to Pixl
            </h2>
            <p className="text-sm text-zinc-400">
              Private on-device pixel art studio
            </p>
          </div>

          {/* 12-block pixel loading strip */}
          <svg width={180} height={10} viewBox="0 0 180 10" aria-hidden="true">
            {Array.from({ length: 12 }, (_, idx) => {
              const lit = idx < Math.round(introProgress * 12);
              return (
                <rect
                  key={idx}
                  x={idx * 15}
                  y={0}
                  width={11}
                  height={10}
                  fill={lit ? accentHex : "#23252e"}
                />
              );
            })}
          </svg>
        </div>
      )}

      {/* SCREEN 1: MAIN UI (HOME BASE) */}
      {screen === "MAIN" && (
        <div className="flex-1 flex flex-col justify-between px-6 py-7">
          <div className="flex flex-col items-center text-center pt-2">
            {settings.pixelUiTouches && (
              <div className="mb-3.5">
                <PixelStarSvg size={56} accentHex={accentHex} />
              </div>
            )}
            <h2 className="font-display text-3xl font-bold tracking-tight text-white">
              Pixl
            </h2>
            {settings.showSpectrumLine && (
              <div className="mt-4">
                <SpectrumLineBar narrow />
              </div>
            )}
          </div>

          {/* Strictly three large buttons in exact order: 1. Settings, 2. Pixel!, 3. Others */}
          <div className="flex flex-col gap-4 my-auto py-6">
            {/* 1. Settings */}
            <button
              type="button"
              onClick={() => setScreen("SETTINGS")}
              className={`w-full min-h-[60px] rounded-full border border-zinc-800 ${cardSurfaceClass} text-white font-semibold text-lg hover:border-zinc-600 active:scale-[0.99] transition-all cursor-pointer whitespace-nowrap`}
            >
              Settings
            </button>

            {/* 2. Pixel! (the biggest, centered, accent button) */}
            <button
              type="button"
              onClick={() => {
                setLoadingProgress(0);
                setScreen("LOADING");
              }}
              className="w-full min-h-[88px] rounded-[28px] bg-[var(--pixl-accent)] text-[var(--pixl-on-accent)] font-display font-bold text-2xl tracking-tight shadow-lg active:scale-[0.98] transition-transform cursor-pointer whitespace-nowrap"
            >
              Pixel!
            </button>

            {/* 3. Others */}
            <button
              type="button"
              onClick={() => setScreen("OTHERS")}
              className={`w-full min-h-[60px] rounded-full border ${
                updateCheckState === "AVAILABLE" ? "border-[#ff5fa2]" : "border-zinc-800"
              } ${cardSurfaceClass} text-white font-semibold text-lg hover:border-zinc-600 active:scale-[0.99] transition-all cursor-pointer whitespace-nowrap`}
            >
              {updateCheckState === "AVAILABLE" ? "Others · Update Ready" : "Others"}
            </button>
          </div>

          <div className="h-4" aria-hidden="true" />
        </div>
      )}

      {/* SCREEN 2: PIXEL LOADING SCREEN */}
      {screen === "LOADING" && (
        <div className="flex-1 flex flex-col items-center justify-center px-6 gap-6">
          <svg width={164} height={164} viewBox="0 0 160 160" aria-label="Loading pixel grid">
            {Array.from({ length: 64 }, (_, idx) => {
              const cx = idx % 8;
              const ry = Math.floor(idx / 8);
              const threshold =
                settings.loadingStyle === "GRID_FILL"
                  ? idx / 64
                  : settings.loadingStyle === "DISSOLVE"
                  ? ((idx * 37 + cx * 13 + ry * 7) % 64) / 64
                  : (cx + ry) / 14;
              const visible = loadingProgress >= threshold * 0.85;
              const fill = visible
                ? (cx + ry) % 5 === 0
                  ? "#ff5fa2"
                  : accentHex
                : "#1a1c24";
              return (
                <rect
                  key={idx}
                  x={cx * 20 + 1.5}
                  y={ry * 20 + 1.5}
                  width={17}
                  height={17}
                  fill={fill}
                />
              );
            })}
          </svg>
          <p className="text-sm font-medium text-zinc-200">
            Preparing pixel engine…
          </p>
        </div>
      )}

      {/* SCREEN 3: PICK SCREEN */}
      {screen === "PICK" && (
        <div
          className="flex-1 flex flex-col overflow-y-auto"
          onDragOver={(e) => e.preventDefault()}
          onDrop={(e) => {
            e.preventDefault();
            void handleFilesSelected(e.dataTransfer.files);
          }}
        >
          <div className="px-4 py-2 flex items-center gap-2">
            <button
              type="button"
              onClick={() => setScreen("MAIN")}
              aria-label="Back to Main"
              className="min-h-[44px] min-w-[44px] flex items-center justify-center rounded-full hover:bg-zinc-900 transition-colors cursor-pointer"
            >
              <ArrowLeft className="w-5 h-5 text-white" />
            </button>
            <h2 className="font-display text-lg font-bold text-white truncate">
              Pick a Photo
            </h2>
          </div>

          {settings.showSpectrumLine && <SpectrumLineBar />}

          <div className="flex-1 flex flex-col justify-center p-5">
            <div
              className={`rounded-3xl border border-zinc-800 ${cardSurfaceClass} p-6 flex flex-col gap-4`}
            >
              <h3 className="font-display text-xl font-bold text-white text-balance">
                Choose an image from your device
              </h3>
              <p className="text-sm text-zinc-400 leading-relaxed">
                All processing runs locally on your device. Photos are never uploaded.
                Supports JPEG, PNG, WebP, GIF (first frame), BMP, HEIC, and AVIF up to
                4096 px.
              </p>

              {isDecoding ? (
                <div className="py-8 flex flex-col items-center gap-3">
                  <RefreshCw className="w-6 h-6 animate-spin text-[var(--pixl-accent)]" />
                  <span className="text-sm text-zinc-300">
                    Decoding &amp; honoring EXIF orientation…
                  </span>
                </div>
              ) : (
                <div className="flex flex-col gap-3 pt-1">
                  <button
                    type="button"
                    onClick={() => photoInputRef.current?.click()}
                    className="w-full min-h-[54px] rounded-2xl bg-[var(--pixl-accent)] text-[var(--pixl-on-accent)] font-semibold text-base flex items-center justify-center gap-2.5 active:scale-[0.99] transition-transform cursor-pointer whitespace-nowrap"
                  >
                    <ImagePlus className="w-5 h-5 shrink-0" />
                    <span>Choose from Photos</span>
                  </button>

                  <button
                    type="button"
                    onClick={() => fileBrowseInputRef.current?.click()}
                    className="w-full min-h-[50px] rounded-2xl border border-zinc-700 text-white font-medium text-sm flex items-center justify-center gap-2.5 hover:border-zinc-500 transition-colors cursor-pointer whitespace-nowrap"
                  >
                    <FolderOpen className="w-4 h-4 shrink-0" />
                    <span>Browse Files (or Drop Image)</span>
                  </button>

                  <div className="pt-2 border-t border-zinc-800/80">
                    <button
                      type="button"
                      onClick={handleLoadProceduralTestScene}
                      className="w-full min-h-[44px] rounded-xl text-xs font-medium text-zinc-300 hover:text-white hover:bg-zinc-900 flex items-center justify-center gap-2 transition-colors cursor-pointer whitespace-nowrap"
                    >
                      <Sparkles className="w-4 h-4 text-[#ff5fa2] shrink-0" />
                      <span>Load Procedural Sunset Test Grid (Math Generated)</span>
                    </button>
                  </div>
                </div>
              )}

              {pickError && (
                <div className="rounded-xl border border-[#ff5fa2] bg-[#2b121c] p-3.5 text-xs text-pink-200 leading-relaxed">
                  {pickError}
                </div>
              )}
            </div>
          </div>
        </div>
      )}

      {/* SCREEN 4: EDITOR SCREEN (LIVE PREVIEW + BOTTOM SHEET) */}
      {screen === "EDITOR" && sourceCanvas && (
        <div className="flex-1 flex flex-col min-h-0">
          {/* Top App Bar */}
          <div className="px-3 py-2 flex items-center justify-between gap-2 shrink-0">
            <div className="flex items-center gap-1 min-w-0">
              <button
                type="button"
                onClick={() => setScreen("PICK")}
                aria-label="Back to Pick"
                className="min-h-[44px] min-w-[44px] flex items-center justify-center rounded-full hover:bg-zinc-900 cursor-pointer shrink-0"
              >
                <ArrowLeft className="w-5 h-5 text-white" />
              </button>
              <div className="min-w-0">
                <div className="font-display text-base font-bold text-white truncate">
                  Edit Pixel Art
                </div>
                <div className="text-[11px] text-zinc-400 truncate">
                  {showingOriginal ? "Showing Original Photo" : "Hold preview for original"}
                </div>
              </div>
            </div>

            <button
              type="button"
              onClick={handleProceedToDownload}
              className="min-h-[44px] px-4 rounded-xl bg-[var(--pixl-accent)] text-[var(--pixl-on-accent)] font-semibold text-sm active:scale-[0.98] transition-transform cursor-pointer whitespace-nowrap shrink-0"
            >
              Download
            </button>
          </div>

          {settings.showSpectrumLine && <SpectrumLineBar />}

          {/* Crisp Nearest-Neighbor Preview Canvas (Press & Hold for Original) */}
          <div
            onPointerDown={() => setShowingOriginal(true)}
            onPointerUp={() => setShowingOriginal(false)}
            onPointerLeave={() => setShowingOriginal(false)}
            onPointerCancel={() => setShowingOriginal(false)}
            className={`mx-3 my-2.5 rounded-2xl border border-zinc-800 bg-[#07080c] flex items-center justify-center overflow-hidden cursor-pointer relative ${
              sheetExpanded ? "h-52" : "flex-1"
            } transition-all`}
          >
            <canvas
              ref={previewCanvasRef}
              className="max-w-full max-h-full object-contain pixelated-canvas"
            />
          </div>

          {/* Bottom Sheet Controls */}
          <div
            className={`flex-1 min-h-0 flex flex-col rounded-t-3xl border-t border-zinc-800 ${cardSurfaceClass}`}
          >
            <button
              type="button"
              onClick={() => setSheetExpanded((v) => !v)}
              className="w-full min-h-[36px] flex flex-col items-center justify-center gap-1 pt-2 pb-1 cursor-pointer shrink-0"
              aria-label="Toggle controls height"
            >
              <span className="w-10 h-1.5 rounded-full bg-zinc-700" />
              <span className="text-[11px] text-zinc-400 flex items-center gap-1">
                <SlidersHorizontal className="w-3 h-3" />
                {sheetExpanded ? "Controls Expanded" : "Tap to Expand Controls"}
              </span>
            </button>

            <div className="flex-1 overflow-y-auto px-4 pb-5 space-y-4">
              {/* Crop & Geometry */}
              <div className="space-y-2">
                <div className="flex items-center justify-between text-xs font-medium text-zinc-300">
                  <span>Crop &amp; Orientation</span>
                  <span className="font-mono text-zinc-400">
                    {editParams.rotationDegrees}° · {editParams.cropAspect}
                  </span>
                </div>
                <div className="grid grid-cols-5 gap-1.5">
                  {(["FREE", "1:1", "4:3", "16:9", "9:16"] as CropAspectId[]).map((asp) => {
                    const active = editParams.cropAspect === asp;
                    return (
                      <button
                        key={asp}
                        type="button"
                        onClick={() => setEditParams((p) => ({ ...p, cropAspect: asp }))}
                        className={`min-h-[44px] rounded-xl text-xs font-semibold border transition-colors cursor-pointer whitespace-nowrap ${
                          active
                            ? "border-[var(--pixl-accent)] text-[var(--pixl-accent)] bg-zinc-900"
                            : "border-zinc-800 text-zinc-300 hover:border-zinc-700"
                        }`}
                      >
                        {asp === "FREE" ? "Free" : asp}
                      </button>
                    );
                  })}
                </div>

                {editParams.cropAspect === "FREE" && (
                  <div className="grid grid-cols-2 gap-3 pt-1">
                    <label className="text-[11px] text-zinc-400 space-y-1">
                      <span>Trim X ({Math.round(editParams.freeTrimX * 100)}%)</span>
                      <input
                        type="range"
                        min={0}
                        max={0.38}
                        step={0.02}
                        value={editParams.freeTrimX}
                        onChange={(e) =>
                          setEditParams((p) => ({
                            ...p,
                            freeTrimX: parseFloat(e.target.value),
                          }))
                        }
                        className="w-full accent-[var(--pixl-accent)]"
                      />
                    </label>
                    <label className="text-[11px] text-zinc-400 space-y-1">
                      <span>Trim Y ({Math.round(editParams.freeTrimY * 100)}%)</span>
                      <input
                        type="range"
                        min={0}
                        max={0.38}
                        step={0.02}
                        value={editParams.freeTrimY}
                        onChange={(e) =>
                          setEditParams((p) => ({
                            ...p,
                            freeTrimY: parseFloat(e.target.value),
                          }))
                        }
                        className="w-full accent-[var(--pixl-accent)]"
                      />
                    </label>
                  </div>
                )}

                <div className="grid grid-cols-3 gap-2">
                  <button
                    type="button"
                    onClick={() =>
                      setEditParams((p) => ({
                        ...p,
                        rotationDegrees: (p.rotationDegrees + 90) % 360,
                      }))
                    }
                    className="min-h-[44px] rounded-xl border border-zinc-800 text-xs font-medium text-zinc-200 flex items-center justify-center gap-1.5 hover:border-zinc-700 cursor-pointer whitespace-nowrap"
                  >
                    <RotateCw className="w-3.5 h-3.5" />
                    <span>Rotate 90°</span>
                  </button>
                  <button
                    type="button"
                    onClick={() =>
                      setEditParams((p) => ({ ...p, flipHorizontal: !p.flipHorizontal }))
                    }
                    className={`min-h-[44px] rounded-xl border text-xs font-medium flex items-center justify-center gap-1.5 cursor-pointer whitespace-nowrap ${
                      editParams.flipHorizontal
                        ? "border-[var(--pixl-accent)] text-[var(--pixl-accent)]"
                        : "border-zinc-800 text-zinc-200 hover:border-zinc-700"
                    }`}
                  >
                    <FlipHorizontal className="w-3.5 h-3.5" />
                    <span>Flip H</span>
                  </button>
                  <button
                    type="button"
                    onClick={() =>
                      setEditParams((p) => ({ ...p, flipVertical: !p.flipVertical }))
                    }
                    className={`min-h-[44px] rounded-xl border text-xs font-medium flex items-center justify-center gap-1.5 cursor-pointer whitespace-nowrap ${
                      editParams.flipVertical
                        ? "border-[var(--pixl-accent)] text-[var(--pixl-accent)]"
                        : "border-zinc-800 text-zinc-200 hover:border-zinc-700"
                    }`}
                  >
                    <FlipVertical className="w-3.5 h-3.5" />
                    <span>Flip V</span>
                  </button>
                </div>
              </div>

              {/* Block Size (4-64 px) */}
              <div className="space-y-1.5 pt-2 border-t border-zinc-800/80">
                <div className="flex items-center justify-between text-xs">
                  <span className="font-medium text-zinc-200">Pixel Block Size</span>
                  <span className="font-mono font-semibold text-[var(--pixl-accent)]">
                    {editParams.blockSize} px
                  </span>
                </div>
                <input
                  type="range"
                  min={4}
                  max={64}
                  step={1}
                  value={editParams.blockSize}
                  onChange={(e) =>
                    setEditParams((p) => ({
                      ...p,
                      blockSize: parseInt(e.target.value, 10),
                    }))
                  }
                  className="w-full accent-[var(--pixl-accent)]"
                />
              </div>

              {/* Palette Presets + Custom */}
              <div className="space-y-2">
                <div className="flex items-center justify-between">
                  <span className="text-xs font-medium text-zinc-200">Palette Preset</span>
                  <button
                    type="button"
                    onClick={() => setShowCustomCreator((v) => !v)}
                    className="min-h-[36px] px-2.5 rounded-lg text-xs font-semibold text-[var(--pixl-accent)] flex items-center gap-1 hover:bg-zinc-900 cursor-pointer whitespace-nowrap"
                  >
                    <Plus className="w-3.5 h-3.5" />
                    <span>Custom Palette</span>
                  </button>
                </div>

                {showCustomCreator && (
                  <div className="rounded-2xl border border-zinc-700 bg-zinc-950 p-3 space-y-2.5">
                    <input
                      type="text"
                      value={customName}
                      onChange={(e) => setCustomName(e.target.value)}
                      placeholder="Custom palette name"
                      className="w-full px-3 py-2 rounded-lg bg-zinc-900 border border-zinc-800 text-xs text-white"
                    />
                    <input
                      type="text"
                      value={customHexText}
                      onChange={(e) => setCustomHexText(e.target.value)}
                      placeholder="#120a24, #ff5fa2, #4cf0e8"
                      className="w-full px-3 py-2 rounded-lg bg-zinc-900 border border-zinc-800 text-xs font-mono text-zinc-200"
                    />
                    <div className="flex items-center gap-2">
                      <button
                        type="button"
                        onClick={() => setCustomHexText(activePaletteHexList.join(", "))}
                        className="min-h-[40px] px-3 rounded-lg border border-zinc-800 text-xs text-zinc-300 hover:text-white cursor-pointer whitespace-nowrap"
                      >
                        Use Current
                      </button>
                      <button
                        type="button"
                        onClick={() => {
                          const colors = customHexText
                            .split(/[\s,]+/)
                            .map((s) => s.trim())
                            .filter((s) => /^#?[0-9a-fA-F]{6}$/.test(s))
                            .map((s) => (s.startsWith("#") ? s : `#${s}`))
                            .slice(0, 32);
                          if (colors.length >= 2 && customName.trim()) {
                            const created: CustomPaletteDef = {
                              id: `custom_${Date.now()}`,
                              name: customName.trim(),
                              colors,
                            };
                            onUpdateSettings((s) => ({
                              ...s,
                              customPalettes: [...s.customPalettes, created],
                            }));
                            setEditParams((p) => ({
                              ...p,
                              presetId: created.id,
                              paletteSize: Math.max(4, Math.min(32, colors.length)),
                            }));
                            setShowCustomCreator(false);
                          }
                        }}
                        className="flex-1 min-h-[40px] rounded-lg bg-[var(--pixl-accent)] text-[var(--pixl-on-accent)] text-xs font-semibold cursor-pointer whitespace-nowrap"
                      >
                        Save Palette
                      </button>
                    </div>
                  </div>
                )}

                <div className="flex items-center gap-1.5 overflow-x-auto pb-1">
                  {allPresets.map((preset) => {
                    const active = editParams.presetId === preset.id;
                    return (
                      <button
                        key={preset.id}
                        type="button"
                        onClick={() =>
                          setEditParams((p) => ({
                            ...p,
                            presetId: preset.id,
                            blockSize: preset.defaultBlockSize,
                            ditherMode: preset.defaultDither,
                            outline: preset.defaultOutline,
                            neonGlow: preset.defaultGlow,
                            scanlines: preset.defaultScanlines,
                            paletteSize: preset.defaultPaletteSize,
                          }))
                        }
                        className={`min-h-[44px] px-3.5 rounded-xl border text-xs font-semibold shrink-0 cursor-pointer whitespace-nowrap ${
                          active
                            ? "border-[var(--pixl-accent)] text-[var(--pixl-accent)] bg-zinc-900"
                            : "border-zinc-800 text-zinc-300 hover:border-zinc-700"
                        }`}
                      >
                        {preset.name}
                      </button>
                    );
                  })}
                </div>

                <PaletteStripSvg colors={activePaletteHexList} />
              </div>

              {/* Palette Size (4-32 colors) */}
              <div className="space-y-1.5">
                <div className="flex items-center justify-between text-xs">
                  <span className="font-medium text-zinc-200">Palette Size</span>
                  <span className="font-mono font-semibold text-[var(--pixl-accent)]">
                    {editParams.paletteSize} colors
                  </span>
                </div>
                <input
                  type="range"
                  min={4}
                  max={32}
                  step={1}
                  value={editParams.paletteSize}
                  onChange={(e) =>
                    setEditParams((p) => ({
                      ...p,
                      paletteSize: parseInt(e.target.value, 10),
                    }))
                  }
                  className="w-full accent-[var(--pixl-accent)]"
                />
              </div>

              {/* Ordered Bayer Dithering */}
              <div className="space-y-1.5">
                <span className="text-xs font-medium text-zinc-200 block">
                  Ordered Dithering
                </span>
                <div className="grid grid-cols-3 gap-2">
                  {(
                    [
                      ["OFF", "Off"],
                      ["BAYER_4", "Bayer 4"],
                      ["BAYER_8", "Bayer 8"],
                    ] as Array<[DitherModeId, string]>
                  ).map(([id, label]) => {
                    const active = editParams.ditherMode === id;
                    return (
                      <button
                        key={id}
                        type="button"
                        onClick={() => setEditParams((p) => ({ ...p, ditherMode: id }))}
                        className={`min-h-[44px] rounded-xl border text-xs font-semibold cursor-pointer whitespace-nowrap ${
                          active
                            ? "border-[var(--pixl-accent)] text-[var(--pixl-accent)] bg-zinc-900"
                            : "border-zinc-800 text-zinc-300 hover:border-zinc-700"
                        }`}
                      >
                        {label}
                      </button>
                    );
                  })}
                </div>
              </div>

              {/* Optional Effect Toggles */}
              <div className="pt-2 border-t border-zinc-800/80 grid grid-cols-2 gap-2">
                {(
                  [
                    ["outline", "1-px Outline", editParams.outline],
                    ["boostContrastSaturation", "Contrast Boost", editParams.boostContrastSaturation],
                    ["neonGlow", "Neon Glow", editParams.neonGlow],
                    ["scanlines", "Scanlines", editParams.scanlines],
                  ] as const
                ).map(([field, label, enabled]) => (
                  <button
                    key={field}
                    type="button"
                    onClick={() =>
                      setEditParams((p) => ({ ...p, [field]: !p[field] }))
                    }
                    className={`min-h-[44px] px-3 rounded-xl border text-xs font-medium flex items-center justify-between cursor-pointer whitespace-nowrap ${
                      enabled
                        ? "border-[var(--pixl-accent)] text-white bg-zinc-900/90"
                        : "border-zinc-800 text-zinc-400"
                    }`}
                  >
                    <span>{label}</span>
                    <span className="font-mono text-[11px]">
                      {enabled ? "ON" : "OFF"}
                    </span>
                  </button>
                ))}
              </div>
            </div>
          </div>
        </div>
      )}

      {/* SCREEN 5: DOWNLOAD SCREEN */}
      {screen === "DOWNLOAD" && finalRenderedCanvas && (
        <div className="flex-1 flex flex-col min-h-0">
          <div className="px-3 py-2 flex items-center gap-2 shrink-0">
            <button
              type="button"
              onClick={() => setScreen("EDITOR")}
              aria-label="Back to Editor"
              className="min-h-[44px] min-w-[44px] flex items-center justify-center rounded-full hover:bg-zinc-900 cursor-pointer"
            >
              <ArrowLeft className="w-5 h-5 text-white" />
            </button>
            <div className="min-w-0">
              <h2 className="font-display text-base font-bold text-white truncate">
                Export &amp; Save
              </h2>
              <p className="text-[11px] font-mono text-zinc-400 truncate">
                {finalRenderedCanvas.width * exportUpscale} ×{" "}
                {finalRenderedCanvas.height * exportUpscale} px · {exportFormat} ·{" "}
                {exportUpscale}x
              </p>
            </div>
          </div>

          {settings.showSpectrumLine && <SpectrumLineBar />}

          <div className="flex-1 overflow-y-auto p-4 space-y-4">
            <div className="h-56 rounded-2xl border border-zinc-800 bg-[#08090d] p-2.5 flex items-center justify-center overflow-hidden">
              <canvas
                ref={downloadCanvasRef}
                className="max-w-full max-h-full object-contain pixelated-canvas"
              />
            </div>

            <div className={`rounded-2xl border border-zinc-800 ${cardSurfaceClass} p-4 space-y-3.5`}>
              <div className="space-y-1.5">
                <span className="text-xs font-medium text-zinc-300 block">
                  Format (PNG default)
                </span>
                <div className="grid grid-cols-3 gap-2">
                  {(["PNG", "JPEG", "WEBP"] as ExportFormatId[]).map((fmt) => {
                    const active = exportFormat === fmt;
                    return (
                      <button
                        key={fmt}
                        type="button"
                        onClick={() => setExportFormat(fmt)}
                        className={`min-h-[44px] rounded-xl border text-xs font-semibold cursor-pointer whitespace-nowrap ${
                          active
                            ? "border-[var(--pixl-accent)] text-[var(--pixl-accent)] bg-zinc-900"
                            : "border-zinc-800 text-zinc-300"
                        }`}
                      >
                        {fmt === "WEBP" ? "WebP" : fmt}
                      </button>
                    );
                  })}
                </div>
              </div>

              <div className="space-y-1.5">
                <span className="text-xs font-medium text-zinc-300 block">
                  Integer Nearest-Neighbor Upscale
                </span>
                <div className="grid grid-cols-4 gap-2">
                  {([1, 2, 4, 8] as const).map((factor) => {
                    const active = exportUpscale === factor;
                    return (
                      <button
                        key={factor}
                        type="button"
                        onClick={() => setExportUpscale(factor)}
                        className={`min-h-[44px] rounded-xl border text-xs font-mono font-bold cursor-pointer whitespace-nowrap ${
                          active
                            ? "border-[var(--pixl-accent)] text-[var(--pixl-accent)] bg-zinc-900"
                            : "border-zinc-800 text-zinc-300"
                        }`}
                      >
                        {factor}x
                      </button>
                    );
                  })}
                </div>
              </div>

              <div className="grid grid-cols-2 gap-2.5 pt-1">
                <button
                  type="button"
                  onClick={handleSaveExport}
                  className="min-h-[48px] rounded-xl bg-[var(--pixl-accent)] text-[var(--pixl-on-accent)] font-semibold text-sm flex items-center justify-center gap-2 cursor-pointer whitespace-nowrap"
                >
                  <Download className="w-4 h-4" />
                  <span>Save</span>
                </button>
                <button
                  type="button"
                  onClick={() => void handleShareExport()}
                  className="min-h-[48px] rounded-xl border border-zinc-700 text-white font-semibold text-sm flex items-center justify-center gap-2 hover:border-zinc-500 cursor-pointer whitespace-nowrap"
                >
                  <Share2 className="w-4 h-4" />
                  <span>Share</span>
                </button>
              </div>

              {exportNotice && (
                <p className="text-xs text-[var(--pixl-accent)] leading-relaxed">
                  {exportNotice}
                </p>
              )}
            </div>
          </div>

          {/* Full-width "Pixl more!" button at the very bottom returning to Step 3 (Pick) */}
          <div className="p-4 pt-2 shrink-0">
            <button
              type="button"
              onClick={handlePixlMore}
              className="w-full min-h-[56px] rounded-2xl bg-[#ff5fa2] text-black font-display font-bold text-lg active:scale-[0.99] transition-transform cursor-pointer whitespace-nowrap"
            >
              Pixl more!
            </button>
          </div>
        </div>
      )}

      {/* SCREEN 6: SETTINGS */}
      {screen === "SETTINGS" && (
        <div className="flex-1 flex flex-col min-h-0">
          <div className="px-3 py-2 flex items-center gap-2 shrink-0">
            <button
              type="button"
              onClick={() => setScreen("MAIN")}
              aria-label="Back to Main"
              className="min-h-[44px] min-w-[44px] flex items-center justify-center rounded-full hover:bg-zinc-900 cursor-pointer"
            >
              <ArrowLeft className="w-5 h-5 text-white" />
            </button>
            <h2 className="font-display text-lg font-bold text-white">Settings</h2>
          </div>

          {settings.showSpectrumLine && <SpectrumLineBar />}

          <div className="flex-1 overflow-y-auto p-4 space-y-4">
            {/* Appearance */}
            <div className={`rounded-2xl border border-zinc-800 ${cardSurfaceClass} p-4 space-y-3`}>
              <h3 className="font-display text-sm font-bold text-white">
                Appearance &amp; Theme
              </h3>

              <label className="block space-y-1 text-xs">
                <span className="flex justify-between text-zinc-300">
                  <span>Accent Hue</span>
                  <span className="font-mono">{Math.round(settings.accentHue)}°</span>
                </span>
                <input
                  type="range"
                  min={0}
                  max={360}
                  value={settings.accentHue}
                  onChange={(e) =>
                    onUpdateSettings((s) => ({
                      ...s,
                      accentHue: parseFloat(e.target.value),
                    }))
                  }
                  className="w-full accent-[var(--pixl-accent)]"
                />
              </label>

              <label className="block space-y-1 text-xs">
                <span className="flex justify-between text-zinc-300">
                  <span>Accent Saturation</span>
                  <span className="font-mono">
                    {Math.round(settings.accentSaturation * 100)}%
                  </span>
                </span>
                <input
                  type="range"
                  min={0.15}
                  max={1}
                  step={0.05}
                  value={settings.accentSaturation}
                  onChange={(e) =>
                    onUpdateSettings((s) => ({
                      ...s,
                      accentSaturation: parseFloat(e.target.value),
                    }))
                  }
                  className="w-full accent-[var(--pixl-accent)]"
                />
              </label>

              <div className="grid grid-cols-2 gap-2">
                {(
                  [
                    ["BLACK", "Black"],
                    ["DARK_GRAY", "Dark Gray"],
                  ] as Array<[ThemeModeId, string]>
                ).map(([mode, label]) => {
                  const active = settings.themeMode === mode;
                  return (
                    <button
                      key={mode}
                      type="button"
                      onClick={() => onUpdateSettings((s) => ({ ...s, themeMode: mode }))}
                      className={`min-h-[44px] rounded-xl border text-xs font-semibold cursor-pointer whitespace-nowrap ${
                        active
                          ? "border-[var(--pixl-accent)] text-[var(--pixl-accent)]"
                          : "border-zinc-800 text-zinc-300"
                      }`}
                    >
                      {label}
                    </button>
                  );
                })}
              </div>

              <div className="grid grid-cols-2 gap-2">
                <button
                  type="button"
                  onClick={() =>
                    onUpdateSettings((s) => ({
                      ...s,
                      showSpectrumLine: !s.showSpectrumLine,
                    }))
                  }
                  className={`min-h-[44px] px-3 rounded-xl border text-xs font-medium flex items-center justify-between cursor-pointer whitespace-nowrap ${
                    settings.showSpectrumLine
                      ? "border-[var(--pixl-accent)] text-white"
                      : "border-zinc-800 text-zinc-400"
                  }`}
                >
                  <span>Spectrum Line</span>
                  <span className="font-mono">{settings.showSpectrumLine ? "ON" : "OFF"}</span>
                </button>

                <button
                  type="button"
                  onClick={() =>
                    onUpdateSettings((s) => ({
                      ...s,
                      pixelUiTouches: !s.pixelUiTouches,
                    }))
                  }
                  className={`min-h-[44px] px-3 rounded-xl border text-xs font-medium flex items-center justify-between cursor-pointer whitespace-nowrap ${
                    settings.pixelUiTouches
                      ? "border-[var(--pixl-accent)] text-white"
                      : "border-zinc-800 text-zinc-400"
                  }`}
                >
                  <span>Pixel Touches</span>
                  <span className="font-mono">{settings.pixelUiTouches ? "ON" : "OFF"}</span>
                </button>
              </div>
            </div>

            {/* Motion & Loading */}
            <div className={`rounded-2xl border border-zinc-800 ${cardSurfaceClass} p-4 space-y-3`}>
              <h3 className="font-display text-sm font-bold text-white">
                Animation &amp; Pixel Loading
              </h3>

              <div className="grid grid-cols-4 gap-1.5">
                {(["FLUID", "SOFT", "SHARP", "BOUNCE"] as AnimationStyleId[]).map((st) => {
                  const active = settings.animationStyle === st;
                  return (
                    <button
                      key={st}
                      type="button"
                      onClick={() =>
                        onUpdateSettings((s) => ({ ...s, animationStyle: st }))
                      }
                      className={`min-h-[44px] rounded-xl border text-[11px] font-semibold cursor-pointer whitespace-nowrap ${
                        active
                          ? "border-[var(--pixl-accent)] text-[var(--pixl-accent)]"
                          : "border-zinc-800 text-zinc-300"
                      }`}
                    >
                      {st[0] + st.slice(1).toLowerCase()}
                    </button>
                  );
                })}
              </div>

              <label className="block space-y-1 text-xs">
                <span className="flex justify-between text-zinc-300">
                  <span>Animation Intensity</span>
                  <span className="font-mono">
                    {Math.round(settings.animationIntensity * 100)}%
                  </span>
                </span>
                <input
                  type="range"
                  min={0.2}
                  max={1}
                  step={0.05}
                  value={settings.animationIntensity}
                  onChange={(e) =>
                    onUpdateSettings((s) => ({
                      ...s,
                      animationIntensity: parseFloat(e.target.value),
                    }))
                  }
                  className="w-full accent-[var(--pixl-accent)]"
                />
              </label>

              <div className="grid grid-cols-3 gap-1.5">
                {(
                  [
                    ["GRID_FILL", "Grid Fill"],
                    ["DISSOLVE", "Dissolve"],
                    ["WIPE", "Wipe"],
                  ] as Array<[LoadingStyleId, string]>
                ).map(([ls, label]) => {
                  const active = settings.loadingStyle === ls;
                  return (
                    <button
                      key={ls}
                      type="button"
                      onClick={() => onUpdateSettings((s) => ({ ...s, loadingStyle: ls }))}
                      className={`min-h-[44px] rounded-xl border text-xs font-semibold cursor-pointer whitespace-nowrap ${
                        active
                          ? "border-[var(--pixl-accent)] text-[var(--pixl-accent)]"
                          : "border-zinc-800 text-zinc-300"
                      }`}
                    >
                      {label}
                    </button>
                  );
                })}
              </div>

              <div className="grid grid-cols-2 gap-2">
                <button
                  type="button"
                  onClick={() =>
                    onUpdateSettings((s) => ({ ...s, reducedMotion: !s.reducedMotion }))
                  }
                  className={`min-h-[44px] px-3 rounded-xl border text-xs font-medium flex items-center justify-between cursor-pointer whitespace-nowrap ${
                    settings.reducedMotion
                      ? "border-[var(--pixl-accent)] text-white"
                      : "border-zinc-800 text-zinc-400"
                  }`}
                >
                  <span>Reduced Motion</span>
                  <span className="font-mono">{settings.reducedMotion ? "ON" : "OFF"}</span>
                </button>
                <button
                  type="button"
                  onClick={() =>
                    onUpdateSettings((s) => ({ ...s, lightweightMode: !s.lightweightMode }))
                  }
                  className={`min-h-[44px] px-3 rounded-xl border text-xs font-medium flex items-center justify-between cursor-pointer whitespace-nowrap ${
                    settings.lightweightMode
                      ? "border-[var(--pixl-accent)] text-white"
                      : "border-zinc-800 text-zinc-400"
                  }`}
                >
                  <span>Lightweight</span>
                  <span className="font-mono">{settings.lightweightMode ? "ON" : "OFF"}</span>
                </button>
              </div>
            </div>

            {/* Defaults */}
            <div className={`rounded-2xl border border-zinc-800 ${cardSurfaceClass} p-4 space-y-3`}>
              <h3 className="font-display text-sm font-bold text-white">
                Default Preset &amp; Export
              </h3>

              <div className="flex items-center gap-1.5 overflow-x-auto pb-1">
                {allPresets.map((p) => {
                  const active = settings.defaultPresetId === p.id;
                  return (
                    <button
                      key={p.id}
                      type="button"
                      onClick={() =>
                        onUpdateSettings((s) => ({ ...s, defaultPresetId: p.id }))
                      }
                      className={`min-h-[40px] px-3 rounded-xl border text-xs font-semibold shrink-0 cursor-pointer whitespace-nowrap ${
                        active
                          ? "border-[var(--pixl-accent)] text-[var(--pixl-accent)]"
                          : "border-zinc-800 text-zinc-300"
                      }`}
                    >
                      {p.name}
                    </button>
                  );
                })}
              </div>

              <div className="grid grid-cols-3 gap-2">
                {(["PNG", "JPEG", "WEBP"] as ExportFormatId[]).map((fmt) => {
                  const active = settings.defaultExportFormat === fmt;
                  return (
                    <button
                      key={fmt}
                      type="button"
                      onClick={() =>
                        onUpdateSettings((s) => ({ ...s, defaultExportFormat: fmt }))
                      }
                      className={`min-h-[40px] rounded-xl border text-xs font-semibold cursor-pointer whitespace-nowrap ${
                        active
                          ? "border-[var(--pixl-accent)] text-[var(--pixl-accent)]"
                          : "border-zinc-800 text-zinc-300"
                      }`}
                    >
                      {fmt}
                    </button>
                  );
                })}
              </div>

              <div className="grid grid-cols-4 gap-2">
                {([1, 2, 4, 8] as const).map((up) => {
                  const active = settings.defaultUpscale === up;
                  return (
                    <button
                      key={up}
                      type="button"
                      onClick={() =>
                        onUpdateSettings((s) => ({ ...s, defaultUpscale: up }))
                      }
                      className={`min-h-[40px] rounded-xl border text-xs font-mono font-bold cursor-pointer whitespace-nowrap ${
                        active
                          ? "border-[var(--pixl-accent)] text-[var(--pixl-accent)]"
                          : "border-zinc-800 text-zinc-300"
                      }`}
                    >
                      {up}x
                    </button>
                  );
                })}
              </div>
            </div>

            {/* Backup & Restore JSON */}
            <div className={`rounded-2xl border border-zinc-800 ${cardSurfaceClass} p-4 space-y-3`}>
              <h3 className="font-display text-sm font-bold text-white">
                Backup &amp; Restore (Clipboard JSON)
              </h3>
              <div className="grid grid-cols-2 gap-2">
                <button
                  type="button"
                  onClick={async () => {
                    const json = exportSettingsJson(settings);
                    try {
                      await navigator.clipboard.writeText(json);
                      setSettingsFeedback("Copied Settings JSON to clipboard.");
                    } catch {
                      setJsonPasteDraft(json);
                      setShowJsonRestoreBox(true);
                      setSettingsFeedback("Settings JSON generated below.");
                    }
                  }}
                  className="min-h-[44px] rounded-xl border border-[var(--pixl-accent)] text-[var(--pixl-accent)] text-xs font-semibold flex items-center justify-center gap-1.5 cursor-pointer whitespace-nowrap"
                >
                  <Copy className="w-3.5 h-3.5" />
                  <span>Copy JSON</span>
                </button>
                <button
                  type="button"
                  onClick={async () => {
                    try {
                      const clip = await navigator.clipboard.readText();
                      if (clip.trim()) {
                        onUpdateSettings((cur) => parseSettingsJson(clip, cur));
                        setSettingsFeedback("Restored settings from clipboard JSON.");
                        return;
                      }
                    } catch {
                      // Browser iframe blocks direct readText without user paste box
                    }
                    setShowJsonRestoreBox((v) => !v);
                  }}
                  className="min-h-[44px] rounded-xl border border-zinc-700 text-white text-xs font-semibold flex items-center justify-center gap-1.5 cursor-pointer whitespace-nowrap"
                >
                  <Check className="w-3.5 h-3.5" />
                  <span>Paste Restore</span>
                </button>
              </div>

              {showJsonRestoreBox && (
                <div className="space-y-2 pt-1">
                  <textarea
                    rows={4}
                    value={jsonPasteDraft}
                    onChange={(e) => setJsonPasteDraft(e.target.value)}
                    placeholder="Paste Pixl settings JSON here…"
                    className="w-full p-2.5 rounded-xl bg-zinc-950 border border-zinc-800 text-xs font-mono text-zinc-200"
                  />
                  <button
                    type="button"
                    onClick={() => {
                      try {
                        onUpdateSettings((cur) => parseSettingsJson(jsonPasteDraft, cur));
                        setSettingsFeedback("Settings restored immediately.");
                        setShowJsonRestoreBox(false);
                      } catch {
                        setSettingsFeedback("Invalid JSON format.");
                      }
                    }}
                    className="w-full min-h-[40px] rounded-xl bg-[var(--pixl-accent)] text-[var(--pixl-on-accent)] text-xs font-semibold cursor-pointer"
                  >
                    Apply Pasted JSON
                  </button>
                </div>
              )}

              {settingsFeedback && (
                <p className="text-xs text-[var(--pixl-accent)]">{settingsFeedback}</p>
              )}
            </div>
          </div>
        </div>
      )}

      {/* SCREEN 7: OTHERS (GITHUB AUTO-UPDATER, ABOUT, REPORT BUG) */}
      {screen === "OTHERS" && (
        <div className="flex-1 flex flex-col min-h-0">
          <div className="px-3 py-2 flex items-center gap-2 shrink-0">
            <button
              type="button"
              onClick={() => setScreen("MAIN")}
              aria-label="Back to Main"
              className="min-h-[44px] min-w-[44px] flex items-center justify-center rounded-full hover:bg-zinc-900 cursor-pointer"
            >
              <ArrowLeft className="w-5 h-5 text-white" />
            </button>
            <h2 className="font-display text-lg font-bold text-white">Others</h2>
          </div>

          {settings.showSpectrumLine && <SpectrumLineBar />}

          <div className="flex-1 overflow-y-auto p-4 space-y-4">
            {/* GitHub Auto Updater */}
            <div className={`rounded-2xl border border-zinc-800 ${cardSurfaceClass} p-4 space-y-3.5`}>
              <div>
                <h3 className="font-display text-base font-bold text-white">
                  GitHub Auto-Updater
                </h3>
                <p className="text-xs font-mono text-zinc-400 mt-1">
                  Build #{LOCAL_BUILD_NUMBER} · SHA {LOCAL_COMMIT_SHA.slice(0, 7)}
                </p>
              </div>

              <label className="block space-y-1 text-xs">
                <span className="text-zinc-400">Target Repository (BuildConfig.REPO)</span>
                <input
                  type="text"
                  value={settings.githubRepo}
                  onChange={(e) =>
                    onUpdateSettings((s) => ({ ...s, githubRepo: e.target.value }))
                  }
                  className="w-full px-3 py-2 rounded-xl bg-zinc-950 border border-zinc-800 text-xs font-mono text-zinc-200"
                />
              </label>

              <button
                type="button"
                onClick={() =>
                  onUpdateSettings((s) => ({
                    ...s,
                    autoCheckUpdatesWifi: !s.autoCheckUpdatesWifi,
                  }))
                }
                className={`w-full min-h-[48px] px-3.5 rounded-xl border text-xs font-medium flex items-center justify-between cursor-pointer ${
                  settings.autoCheckUpdatesWifi
                    ? "border-[var(--pixl-accent)] text-white"
                    : "border-zinc-800 text-zinc-400"
                }`}
              >
                <span>Auto-check every 24h (Wi-Fi only)</span>
                <span className="font-mono">
                  {settings.autoCheckUpdatesWifi ? "ON" : "OFF"}
                </span>
              </button>

              <button
                type="button"
                onClick={() => void runGitHubUpdateCheck(true)}
                className="w-full min-h-[48px] rounded-xl bg-[var(--pixl-accent)] text-[var(--pixl-on-accent)] font-semibold text-sm flex items-center justify-center gap-2 cursor-pointer whitespace-nowrap"
              >
                <RefreshCw
                  className={`w-4 h-4 ${
                    updateCheckState === "CHECKING" ? "animate-spin" : ""
                  }`}
                />
                <span>
                  {updateCheckState === "CHECKING"
                    ? "Checking releases/download/latest/version.json…"
                    : "Check for updates"}
                </span>
              </button>

              {updateCheckState === "UP_TO_DATE" && (
                <p className="text-xs text-[var(--pixl-accent)]">
                  Up to date with latest release ({LOCAL_COMMIT_SHA.slice(0, 7)}).
                </p>
              )}

              {updateCheckState === "AVAILABLE" && remoteRelease && (
                <div className="rounded-2xl border border-[#ff5fa2] bg-[#181124] p-3.5 space-y-2.5">
                  <div className="font-display text-sm font-bold text-[#ff5fa2]">
                    Update available
                  </div>
                  <div className="text-xs font-mono text-zinc-300">
                    Build #{remoteRelease.build} · SHA {remoteRelease.sha.slice(0, 7)} ·{" "}
                    {remoteRelease.built_at.slice(0, 10)}
                  </div>
                  <button
                    type="button"
                    onClick={simulateApkDownloadAndInstall}
                    className="w-full min-h-[44px] rounded-xl bg-[#ff5fa2] text-black font-semibold text-xs cursor-pointer whitespace-nowrap"
                  >
                    Download and install (Pixl.apk)
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      onUpdateSettings((s) => ({
                        ...s,
                        skippedUpdateSha: remoteRelease.sha,
                      }));
                      setUpdateCheckState("IDLE");
                    }}
                    className="w-full min-h-[40px] rounded-xl text-xs text-zinc-400 hover:text-white cursor-pointer whitespace-nowrap"
                  >
                    Skip this version
                  </button>
                </div>
              )}

              {updateCheckState === "DOWNLOADING" && (
                <div className="space-y-1.5">
                  <p className="text-xs font-mono text-zinc-300">
                    DownloadManager fetching Pixl.apk ({Math.round(downloadProgress * 100)}%)…
                  </p>
                  <svg viewBox="0 0 200 6" className="w-full h-1.5 rounded-full bg-zinc-900">
                    <rect
                      x={0}
                      y={0}
                      width={Math.round(downloadProgress * 200)}
                      height={6}
                      fill={accentHex}
                    />
                  </svg>
                </div>
              )}

              {updateCheckState === "READY" && remoteRelease && (
                <div className="rounded-xl border border-zinc-700 bg-zinc-900/90 p-3 text-xs text-zinc-200 leading-relaxed">
                  FileProvider URI handed off to Android Package Installer for{" "}
                  <span className="font-mono">Pixl.apk</span> (#{remoteRelease.build}). On
                  Android 8+, if unknown app installs aren&apos;t granted yet, Pixl opens{" "}
                  <span className="font-mono">ACTION_MANAGE_UNKNOWN_APP_SOURCES</span>.
                </div>
              )}

              {updateCheckState === "ERROR" && updateErrorMsg && (
                <p className="text-xs text-pink-300">{updateErrorMsg}</p>
              )}
            </div>

            {/* About & Report Bug */}
            <div className={`rounded-2xl border border-zinc-800 ${cardSurfaceClass} p-4 space-y-3`}>
              <h3 className="font-display text-base font-bold text-white">About Pixl</h3>
              <p className="text-xs font-mono text-zinc-400">
                Version 1.0.{LOCAL_BUILD_NUMBER} · MIT License · Zero Telemetry
              </p>
              <p className="text-xs text-zinc-400 leading-relaxed">
                Photos are processed strictly on-device via AGSL RuntimeShader (Android 13+)
                or CPU block sampling (Android 8–12). Only this updater uses network access.
              </p>
              <div className="grid grid-cols-2 gap-2 pt-1">
                <a
                  href={`https://github.com/${settings.githubRepo}`}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="min-h-[44px] rounded-xl border border-zinc-700 text-white text-xs font-semibold flex items-center justify-center hover:border-zinc-500 whitespace-nowrap"
                >
                  GitHub Repo
                </a>
                <a
                  href={`https://github.com/${settings.githubRepo}/issues/new`}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="min-h-[44px] rounded-xl border border-[#ff5fa2] text-[#ff5fa2] text-xs font-semibold flex items-center justify-center hover:bg-[#ff5fa2]/10 whitespace-nowrap"
                >
                  Report a Bug
                </a>
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
