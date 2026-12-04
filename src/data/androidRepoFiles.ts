import settingsGradleRaw from "@/settings.gradle.kts?raw";
import rootBuildGradleRaw from "@/build.gradle.kts?raw";
import gradlePropsRaw from "@/gradle.properties?raw";
import wrapperPropsRaw from "@/gradle/wrapper/gradle-wrapper.properties?raw";
import appBuildGradleRaw from "@/app/build.gradle.kts?raw";
import proguardRaw from "@/app/proguard-rules.pro?raw";
import manifestRaw from "@/app/src/main/AndroidManifest.xml?raw";
import filePathsRaw from "@/app/src/main/res/xml/file_paths.xml?raw";
import stringsRaw from "@/app/src/main/res/values/strings.xml?raw";
import themesRaw from "@/app/src/main/res/values/themes.xml?raw";
import icBgRaw from "@/app/src/main/res/drawable/ic_launcher_background.xml?raw";
import icFgRaw from "@/app/src/main/res/drawable/ic_launcher_foreground.xml?raw";
import icLauncherRaw from "@/app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml?raw";
import icLauncherRoundRaw from "@/app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml?raw";

import mainActivityRaw from "@/app/src/main/java/com/pixl/app/MainActivity.kt?raw";
import prefsRaw from "@/app/src/main/java/com/pixl/app/data/Prefs.kt?raw";
import ditherRaw from "@/app/src/main/java/com/pixl/app/effects/Dither.kt?raw";
import palettesRaw from "@/app/src/main/java/com/pixl/app/effects/Palettes.kt?raw";
import autoPaletteRaw from "@/app/src/main/java/com/pixl/app/effects/AutoPalette.kt?raw";
import pixelEffectRaw from "@/app/src/main/java/com/pixl/app/effects/PixelEffect.kt?raw";
import exporterRaw from "@/app/src/main/java/com/pixl/app/export/Exporter.kt?raw";
import updaterRaw from "@/app/src/main/java/com/pixl/app/update/Updater.kt?raw";

import introUiRaw from "@/app/src/main/java/com/pixl/app/ui/Intro.kt?raw";
import mainUiRaw from "@/app/src/main/java/com/pixl/app/ui/Main.kt?raw";
import loadingUiRaw from "@/app/src/main/java/com/pixl/app/ui/Loading.kt?raw";
import pickUiRaw from "@/app/src/main/java/com/pixl/app/ui/Pick.kt?raw";
import editorUiRaw from "@/app/src/main/java/com/pixl/app/ui/Editor.kt?raw";
import downloadUiRaw from "@/app/src/main/java/com/pixl/app/ui/Download.kt?raw";
import settingsUiRaw from "@/app/src/main/java/com/pixl/app/ui/Settings.kt?raw";
import othersUiRaw from "@/app/src/main/java/com/pixl/app/ui/Others.kt?raw";

import releaseWorkflowRaw from "@/.github/workflows/release.yml?raw";

export interface AndroidSourceFile {
  path: string;
  stage: 1 | 2 | 3 | 4;
  language: "kotlin" | "gradle" | "xml" | "yaml" | "properties";
  summary: string;
  content: string;
}

export const ANDROID_REPO_FILES: AndroidSourceFile[] = [
  {
    path: "settings.gradle.kts",
    stage: 1,
    language: "gradle",
    summary: "Root Gradle repository management (Google, MavenCentral, PluginPortal) and :app module registration.",
    content: settingsGradleRaw,
  },
  {
    path: "build.gradle.kts",
    stage: 1,
    language: "gradle",
    summary: "Root plugin versions: AGP 8.5.2, Kotlin 2.0.20, and Kotlin 2.0.20 Compose Compiler plugin.",
    content: rootBuildGradleRaw,
  },
  {
    path: "gradle.properties",
    stage: 1,
    language: "properties",
    summary: "JVM memory flags, AndroidX enablement, and non-transitive R class configuration.",
    content: gradlePropsRaw,
  },
  {
    path: "gradle/wrapper/gradle-wrapper.properties",
    stage: 1,
    language: "properties",
    summary: "Pins Gradle 8.9 distribution for local builds alongside CI setup-gradle@v4.",
    content: wrapperPropsRaw,
  },
  {
    path: "app/build.gradle.kts",
    stage: 1,
    language: "gradle",
    summary: "Configures com.pixl.app, SDK 26–34, BuildConfig injection (-PcommitSha/-PrepoName/-PbuildNumber), and secret/debug signing.",
    content: appBuildGradleRaw,
  },
  {
    path: "app/proguard-rules.pro",
    stage: 1,
    language: "properties",
    summary: "Preserves BuildConfig fields for the GitHub release updater.",
    content: proguardRaw,
  },
  {
    path: "app/src/main/AndroidManifest.xml",
    stage: 1,
    language: "xml",
    summary: "Declares INTERNET & REQUEST_INSTALL_PACKAGES only, ACTION_SEND image/* filter, and FileProvider.",
    content: manifestRaw,
  },
  {
    path: "app/src/main/res/xml/file_paths.xml",
    stage: 2,
    language: "xml",
    summary: "FileProvider paths for shared cache exports and downloaded Pixl.apk updates.",
    content: filePathsRaw,
  },
  {
    path: "app/src/main/res/values/strings.xml",
    stage: 1,
    language: "xml",
    summary: "Application display name resource.",
    content: stringsRaw,
  },
  {
    path: "app/src/main/res/values/themes.xml",
    stage: 1,
    language: "xml",
    summary: "Pure black Material NoActionBar base window theme.",
    content: themesRaw,
  },
  {
    path: "app/src/main/res/drawable/ic_launcher_background.xml",
    stage: 1,
    language: "xml",
    summary: "Adaptive icon pure black vector background (eliminates binary PNG dependency).",
    content: icBgRaw,
  },
  {
    path: "app/src/main/res/drawable/ic_launcher_foreground.xml",
    stage: 1,
    language: "xml",
    summary: "Adaptive icon chunky neon pixel star vector foreground.",
    content: icFgRaw,
  },
  {
    path: "app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml",
    stage: 1,
    language: "xml",
    summary: "API 26+ adaptive launcher icon binding.",
    content: icLauncherRaw,
  },
  {
    path: "app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml",
    stage: 1,
    language: "xml",
    summary: "API 26+ round adaptive launcher icon binding.",
    content: icLauncherRoundRaw,
  },
  {
    path: "app/src/main/java/com/pixl/app/MainActivity.kt",
    stage: 1,
    language: "kotlin",
    summary: "Compose navigation host, BackHandler toward Main UI, ACTION_SEND image intent decoder, and 2s delayed update check.",
    content: mainActivityRaw,
  },
  {
    path: "app/src/main/java/com/pixl/app/data/Prefs.kt",
    stage: 1,
    language: "kotlin",
    summary: "SharedPreferences state flow, custom palettes persistence, and clipboard JSON backup/restore.",
    content: prefsRaw,
  },
  {
    path: "app/src/main/java/com/pixl/app/ui/Intro.kt",
    stage: 1,
    language: "kotlin",
    summary: "First-launch pixel star block assembly, Welcome to Pixl title, and SpectrumLine composable.",
    content: introUiRaw,
  },
  {
    path: "app/src/main/java/com/pixl/app/ui/Main.kt",
    stage: 1,
    language: "kotlin",
    summary: "Home base with strictly three buttons in exact order: 1. Settings, 2. Pixel! (largest accent), 3. Others.",
    content: mainUiRaw,
  },
  {
    path: "app/src/main/java/com/pixl/app/ui/Settings.kt",
    stage: 1,
    language: "kotlin",
    summary: "Instant appearance, theme, animation style/intensity, loading style, defaults, lightweight mode, and JSON clipboard sync.",
    content: settingsUiRaw,
  },
  {
    path: "app/src/main/java/com/pixl/app/ui/Loading.kt",
    stage: 2,
    language: "kotlin",
    summary: "8x8 chunky pixel grid transition supporting Grid Fill, Dissolve, and Wipe animations.",
    content: loadingUiRaw,
  },
  {
    path: "app/src/main/java/com/pixl/app/ui/Pick.kt",
    stage: 2,
    language: "kotlin",
    summary: "Android Photo Picker + OpenDocument file browser with safe EXIF/4096px decode and friendly error handling.",
    content: pickUiRaw,
  },
  {
    path: "app/src/main/java/com/pixl/app/ui/Editor.kt",
    stage: 2,
    language: "kotlin",
    summary: "Nearest-neighbor live preview, hold-for-original gesture, BottomSheet crop/rotate/flip and pixel effect controls.",
    content: editorUiRaw,
  },
  {
    path: "app/src/main/java/com/pixl/app/ui/Download.kt",
    stage: 2,
    language: "kotlin",
    summary: "PNG/JPEG/WebP format selector, 1x/2x/4x/8x integer upscale, MediaStore Pictures/Pixl Save, Share, and Pixl more! CTA.",
    content: downloadUiRaw,
  },
  {
    path: "app/src/main/java/com/pixl/app/export/Exporter.kt",
    stage: 2,
    language: "kotlin",
    summary: "Permissionless MediaStore Pictures/Pixl writer, nearest-neighbor upscaler, and FileProvider Share exporter.",
    content: exporterRaw,
  },
  {
    path: "app/src/main/java/com/pixl/app/effects/PixelEffect.kt",
    stage: 3,
    language: "kotlin",
    summary: "One-pass pixel engine using AGSL RuntimeShader (Android 13+) with identical CPU block-sampling fallback (Android 8–12).",
    content: pixelEffectRaw,
  },
  {
    path: "app/src/main/java/com/pixl/app/effects/Palettes.kt",
    stage: 3,
    language: "kotlin",
    summary: "Neon City (default), Gameboy, CGA, Sunset, Mono, Vaporwave, Auto, custom palettes, and 4–32 color ramp resizer.",
    content: palettesRaw,
  },
  {
    path: "app/src/main/java/com/pixl/app/effects/Dither.kt",
    stage: 3,
    language: "kotlin",
    summary: "Normalized Bayer 4x4 and Bayer 8x8 ordered dithering matrices applied before palette quantization.",
    content: ditherRaw,
  },
  {
    path: "app/src/main/java/com/pixl/app/effects/AutoPalette.kt",
    stage: 3,
    language: "kotlin",
    summary: "Deterministic k-means++ color clustering computed once per source image.",
    content: autoPaletteRaw,
  },
  {
    path: "app/src/main/java/com/pixl/app/update/Updater.kt",
    stage: 4,
    language: "kotlin",
    summary: "GitHub latest/version.json checker, 24h Wi-Fi WorkManager worker, DownloadManager APK fetcher, and FileProvider installer.",
    content: updaterRaw,
  },
  {
    path: "app/src/main/java/com/pixl/app/ui/Others.kt",
    stage: 4,
    language: "kotlin",
    summary: "Build/SHA status, Wi-Fi auto-update toggle, manual check, Download & install, Skip version, About, and Report a Bug.",
    content: othersUiRaw,
  },
  {
    path: ".github/workflows/release.yml",
    stage: 4,
    language: "yaml",
    summary: "GitHub Actions auto workflow (JDK 17, Gradle 8.9) writing dist/version.json, uploading Actions artifact, and replacing rolling 'latest' release.",
    content: releaseWorkflowRaw,
  },
];

export interface BuildStageInfo {
  stage: 1 | 2 | 3 | 4;
  title: string;
  subtitle: string;
  deliverables: string;
  previewJumpLabel: string;
}

export const BUILD_STAGES: BuildStageInfo[] = [
  {
    stage: 1,
    title: "01. Main UI, Intro & Settings",
    subtitle: "Gradle 8.9 / Kotlin 2.0.20 foundation, first-launch block assembly, pure black 3-button home base, and instant SharedPreferences.",
    deliverables: "MainActivity.kt · Intro.kt · Main.kt · Settings.kt · Prefs.kt · Gradle & Manifest",
    previewJumpLabel: "Test Intro & Main UI",
  },
  {
    stage: 2,
    title: "02. Pixel! Flow & MediaStore Export",
    subtitle: "Pixel grid loading transition, Photo Picker + Browse files + ACTION_SEND, live editor bottom sheet, nearest-neighbor upscale, and Pixl more!",
    deliverables: "Loading.kt · Pick.kt · Editor.kt · Download.kt · Exporter.kt · file_paths.xml",
    previewJumpLabel: "Open Pixel! Flow",
  },
  {
    stage: 3,
    title: "03. AGSL Shader, Dithering & Palettes",
    subtitle: "Android 13+ AGSL RuntimeShader + Android 8–12 CPU block engine, Bayer 4/8 dithering, Neon City & 6 presets, Auto k-means, and custom palettes.",
    deliverables: "PixelEffect.kt · Palettes.kt · Dither.kt · AutoPalette.kt",
    previewJumpLabel: "Open Live Editor",
  },
  {
    stage: 4,
    title: "04. GitHub Auto-Updater & Rolling Release",
    subtitle: "Startup + 24h Wi-Fi WorkManager check against latest/version.json, DownloadManager + FileProvider APK installer, and release.yml CI.",
    deliverables: "Updater.kt · Others.kt · .github/workflows/release.yml",
    previewJumpLabel: "Open Others & Updater",
  },
];

export const COMPILER_AUDIT_NOTES = [
  {
    title: "Kotlin 2.0.20 Compose Compiler Plugin",
    detail: "Kotlin 2.0+ moved the Compose compiler into org.jetbrains.kotlin.plugin.compose (version 2.0.20). Both root build.gradle.kts and app/build.gradle.kts apply this plugin instead of deprecated composeOptions.kotlinCompilerExtensionVersion.",
  },
  {
    title: "Zero-Binary Gradle 8.9 CI Execution",
    detail: "Because GitHub web uploads can omit binary gradle-wrapper.jar files, .github/workflows/release.yml uses gradle/actions/setup-gradle@v4 with gradle-version: 8.9 and invokes gradle directly—no gradlew wrapper binary is required.",
  },
  {
    title: "AGSL Constant-Loop & Closed-Form Bayer Math",
    detail: "Android 13+ RuntimeShader enforces constant-bounded loops and restricts dynamic array indexing on Mali/Adreno GPUs. PixelEffect.kt uses a closed-form recursive Bayer 4x4/8x8 function and a constant 0..31 loop, wrapped in runCatching fallback to renderCpu.",
  },
  {
    title: "Vector-Only Adaptive Launcher Icon (minSdk 26)",
    detail: "Since minSdk is 26 (Android 8.0), mipmap-anydpi-v26/ic_launcher.xml + vector drawables cover 100% of target devices without requiring binary PNGs in res/mipmap-*dpi.",
  },
  {
    title: "GitHub Actions Release Write Permission",
    detail: "release.yml explicitly declares permissions: contents: write at the workflow root so gh release create latest succeeds on fresh repositories without manual token settings.",
  },
];
