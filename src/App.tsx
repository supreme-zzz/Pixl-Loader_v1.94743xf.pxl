import React, { useState } from "react";
import { ArrowRight, Code2, Download, Play, RotateCcw } from "lucide-react";
import { PixlSimulator, SimulatorScreen } from "./components/PixlSimulator";
import { GitHubReleaseGuide, RepoExplorer } from "./components/RepoExplorer";
import { ANDROID_REPO_FILES, BUILD_STAGES } from "./data/androidRepoFiles";
import {
  loadPixlSettings,
  PixlSettingsState,
  savePixlSettings,
} from "./state/pixlPrefs";
import { buildZipBlob } from "./utils/zipBuilder";

type WorkspaceTab = "LIVE_APP" | "STAGES" | "ANDROID_SOURCE" | "GITHUB_CI";

export function App() {
  const [activeTab, setActiveTab] = useState<WorkspaceTab>("LIVE_APP");
  const [settings, setSettings] = useState<PixlSettingsState>(() => loadPixlSettings());
  const [jumpTarget, setJumpTarget] = useState<{
    screen: SimulatorScreen;
    nonce: number;
  } | null>(null);
  const [sourceStageFilter, setSourceStageFilter] = useState<number | "ALL">("ALL");

  const handleUpdateSettings = (
    updater: (prev: PixlSettingsState) => PixlSettingsState
  ) => {
    setSettings((prev) => {
      const next = updater(prev);
      savePixlSettings(next);
      return next;
    });
  };

  const handleDownloadAndroidZip = () => {
    const blob = buildZipBlob(
      ANDROID_REPO_FILES.map((f) => ({ path: f.path, content: f.content }))
    );
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = "pixl-android-repo.zip";
    document.body.appendChild(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);
  };

  const triggerSimulatorScreen = (screen: SimulatorScreen) => {
    setActiveTab("LIVE_APP");
    setJumpTarget({ screen, nonce: Date.now() });
  };

  return (
    <div className="min-h-screen flex flex-col bg-zinc-950 text-zinc-100">
      {/* Strict 3-Zone Top Bar Contract */}
      <header className="sticky top-0 z-30 bg-zinc-950/90 backdrop-blur-md border-b border-zinc-800">
        <div className="max-w-7xl mx-auto flex items-center justify-between gap-8 px-6 py-3.5">
          {/* Zone 1: Single text element wordmark */}
          <a
            href="#top"
            onClick={(e) => {
              e.preventDefault();
              setActiveTab("LIVE_APP");
            }}
            className="font-display text-xl font-bold tracking-tight text-white whitespace-nowrap shrink-0"
          >
            Pixl
          </a>

          {/* Zone 2: 4 concise single-line text navigation links */}
          <nav className="hidden md:flex items-center gap-7 text-sm font-medium text-zinc-400">
            {(
              [
                ["LIVE_APP", "Live App"],
                ["STAGES", "Build Stages"],
                ["ANDROID_SOURCE", "Android Source"],
                ["GITHUB_CI", "GitHub Release"],
              ] as Array<[WorkspaceTab, string]>
            ).map(([tab, label]) => {
              const active = activeTab === tab;
              return (
                <button
                  key={tab}
                  type="button"
                  onClick={() => {
                    if (tab === "ANDROID_SOURCE") setSourceStageFilter("ALL");
                    setActiveTab(tab);
                  }}
                  className={`py-1 transition-colors whitespace-nowrap shrink-0 cursor-pointer border-b-2 ${
                    active
                      ? "text-white border-[#4cf0e8]"
                      : "text-zinc-400 border-transparent hover:text-white"
                  }`}
                >
                  {label}
                </button>
              );
            })}
          </nav>

          {/* Zone 3: 1 primary action */}
          <div className="flex items-center shrink-0">
            <button
              type="button"
              onClick={handleDownloadAndroidZip}
              className="min-h-[40px] px-4 py-2 text-xs font-semibold text-black bg-[#4cf0e8] rounded-lg hover:bg-[#7af5ef] transition-colors whitespace-nowrap shrink-0 cursor-pointer flex items-center gap-1.5"
            >
              <Download className="w-3.5 h-3.5" />
              <span>Download Repo (.zip)</span>
            </button>
          </div>
        </div>

        {/* Compact mobile tab switcher */}
        <div className="flex md:hidden items-center gap-4 px-6 pb-2.5 overflow-x-auto text-xs font-medium border-t border-zinc-900 pt-2">
          {(
            [
              ["LIVE_APP", "Live App"],
              ["STAGES", "Build Stages"],
              ["ANDROID_SOURCE", "Android Source"],
              ["GITHUB_CI", "GitHub Release"],
            ] as Array<[WorkspaceTab, string]>
          ).map(([tab, label]) => (
            <button
              key={tab}
              type="button"
              onClick={() => setActiveTab(tab)}
              className={`whitespace-nowrap shrink-0 pb-1 border-b-2 cursor-pointer ${
                activeTab === tab
                  ? "text-white border-[#4cf0e8]"
                  : "text-zinc-400 border-transparent"
              }`}
            >
              {label}
            </button>
          ))}
        </div>
      </header>

      {/* Main Content Container (Full 1440px Desktop Presence) */}
      <main className="flex-1 max-w-7xl w-full mx-auto px-6 py-8">
        {activeTab === "LIVE_APP" && (
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-10 items-start">
            {/* Left/Center Column: Interactive Pixl Android Device Simulator */}
            <div className="lg:col-span-6 xl:col-span-5">
              <PixlSimulator
                settings={settings}
                onUpdateSettings={handleUpdateSettings}
                externalJumpScreen={jumpTarget}
              />
            </div>

            {/* Right Column: Interactive Stage Launcher & Architecture Summary */}
            <div className="lg:col-span-6 xl:col-span-7 space-y-8 pt-1">
              <div className="space-y-3">
                <p className="text-xs font-mono text-zinc-400">
                  com.pixl.app · Kotlin 2.0.20 · Jetpack Compose · AGP 8.5.2 · SDK 26–34
                </p>
                <h1 className="font-display text-3xl sm:text-4xl font-bold text-white tracking-tight text-balance">
                  Turn your photos into crisp pixel art—100% on-device.
                </h1>
                <p className="text-base text-zinc-400 leading-relaxed max-w-2xl">
                  Test the live interactive Pixl app on the left using your own photos
                  (never uploaded anywhere), or jump directly into any of the four Android
                  build stages below and export the complete Kotlin + GitHub Actions
                  repository.
                </p>

                <div className="flex flex-wrap items-center gap-3 pt-2">
                  <button
                    type="button"
                    onClick={() => triggerSimulatorScreen("INTRO")}
                    className="min-h-[44px] px-4 rounded-xl border border-zinc-800 bg-zinc-900/70 text-xs font-semibold text-zinc-200 hover:border-zinc-600 flex items-center gap-2 cursor-pointer whitespace-nowrap"
                  >
                    <RotateCcw className="w-3.5 h-3.5 text-[#4cf0e8]" />
                    <span>Replay First-Launch Intro</span>
                  </button>
                  <button
                    type="button"
                    onClick={() => triggerSimulatorScreen("EDITOR")}
                    className="min-h-[44px] px-4 rounded-xl border border-zinc-800 bg-zinc-900/70 text-xs font-semibold text-zinc-200 hover:border-zinc-600 flex items-center gap-2 cursor-pointer whitespace-nowrap"
                  >
                    <Play className="w-3.5 h-3.5 text-[#ff5fa2]" />
                    <span>Jump to Live Pixel Editor</span>
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      setSourceStageFilter("ALL");
                      setActiveTab("ANDROID_SOURCE");
                    }}
                    className="min-h-[44px] px-4 rounded-xl border border-zinc-800 bg-zinc-900/70 text-xs font-semibold text-zinc-200 hover:border-zinc-600 flex items-center gap-2 cursor-pointer whitespace-nowrap"
                  >
                    <Code2 className="w-3.5 h-3.5 text-[#4cf0e8]" />
                    <span>Inspect All {ANDROID_REPO_FILES.length} Source Files</span>
                  </button>
                </div>
              </div>

              {/* 4-Stage Architecture Cards */}
              <div className="space-y-4">
                <h2 className="font-display text-lg font-bold text-white">
                  4-Stage Buildable Android Delivery
                </h2>

                <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 items-stretch">
                  {BUILD_STAGES.map((item) => {
                    const targetScreen: SimulatorScreen =
                      item.stage === 1
                        ? "MAIN"
                        : item.stage === 2
                        ? "LOADING"
                        : item.stage === 3
                        ? "EDITOR"
                        : "OTHERS";

                    return (
                      <div
                        key={item.stage}
                        className="rounded-2xl border border-zinc-800 bg-zinc-900/40 p-5 flex flex-col justify-between gap-4"
                      >
                        <div className="space-y-2">
                          <h3 className="font-display text-base font-bold text-white">
                            {item.title}
                          </h3>
                          <p className="text-xs text-zinc-400 leading-relaxed">
                            {item.subtitle}
                          </p>
                          <p className="text-[11px] font-mono text-zinc-500 pt-1">
                            {item.deliverables}
                          </p>
                        </div>

                        <div className="flex items-center justify-between gap-2 pt-2 border-t border-zinc-800/80">
                          <button
                            type="button"
                            onClick={() => triggerSimulatorScreen(targetScreen)}
                            className="min-h-[40px] text-xs font-semibold text-[#4cf0e8] hover:underline flex items-center gap-1 cursor-pointer whitespace-nowrap"
                          >
                            <span>{item.previewJumpLabel}</span>
                            <ArrowRight className="w-3.5 h-3.5" />
                          </button>
                          <button
                            type="button"
                            onClick={() => {
                              setSourceStageFilter(item.stage);
                              setActiveTab("ANDROID_SOURCE");
                            }}
                            className="min-h-[40px] px-2.5 rounded-lg text-xs font-medium text-zinc-300 hover:text-white hover:bg-zinc-800 cursor-pointer whitespace-nowrap"
                          >
                            Stage {item.stage} Code
                          </button>
                        </div>
                      </div>
                    );
                  })}
                </div>
              </div>
            </div>
          </div>
        )}

        {activeTab === "STAGES" && (
          <div className="space-y-8">
            <div className="max-w-2xl space-y-2">
              <h2 className="font-display text-2xl sm:text-3xl font-bold text-white tracking-tight">
                Staged APK Architecture &amp; File Manifest
              </h2>
              <p className="text-sm text-zinc-400 leading-relaxed">
                Each stage builds cleanly onto the previous one, culminating in the full
                31-file repository with GitHub Actions rolling releases.
              </p>
            </div>

            <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
              {BUILD_STAGES.map((st) => {
                const stageFiles = ANDROID_REPO_FILES.filter((f) => f.stage === st.stage);
                return (
                  <div
                    key={st.stage}
                    className="rounded-2xl border border-zinc-800 bg-zinc-900/40 p-6 flex flex-col justify-between gap-5"
                  >
                    <div className="space-y-3">
                      <h3 className="font-display text-xl font-bold text-white">
                        {st.title}
                      </h3>
                      <p className="text-sm text-zinc-400 leading-relaxed">
                        {st.subtitle}
                      </p>
                      <div className="pt-2 space-y-1.5">
                        <div className="text-xs font-semibold text-zinc-300">
                          Files introduced in Stage {st.stage} ({stageFiles.length}):
                        </div>
                        <ul className="space-y-1 text-xs font-mono text-zinc-400">
                          {stageFiles.map((f) => (
                            <li key={f.path}>{f.path}</li>
                          ))}
                        </ul>
                      </div>
                    </div>

                    <div className="flex items-center gap-3 pt-3 border-t border-zinc-800">
                      <button
                        type="button"
                        onClick={() => {
                          setSourceStageFilter(st.stage);
                          setActiveTab("ANDROID_SOURCE");
                        }}
                        className="min-h-[44px] px-4 rounded-xl bg-zinc-100 text-zinc-950 text-xs font-semibold cursor-pointer whitespace-nowrap"
                      >
                        Inspect Stage {st.stage} Files
                      </button>
                    </div>
                  </div>
                );
              })}
            </div>
          </div>
        )}

        {activeTab === "ANDROID_SOURCE" && (
          <RepoExplorer
            key={String(sourceStageFilter)}
            initialStageFilter={sourceStageFilter}
            onDownloadZip={handleDownloadAndroidZip}
          />
        )}

        {activeTab === "GITHUB_CI" && (
          <GitHubReleaseGuide
            githubRepo={settings.githubRepo}
            onChangeGithubRepo={(repo) =>
              handleUpdateSettings((s) => ({ ...s, githubRepo: repo }))
            }
            onDownloadZip={handleDownloadAndroidZip}
          />
        )}
      </main>

      <footer className="border-t border-zinc-900 py-6 px-6 text-xs text-zinc-500">
        <div className="max-w-7xl mx-auto flex flex-col sm:flex-row items-center justify-between gap-3">
          <span>Pixl · Package com.pixl.app · Zero photo uploads · MIT License</span>
          <span className="font-mono">
            Permissions: INTERNET (Updater) · REQUEST_INSTALL_PACKAGES (Updater)
          </span>
        </div>
      </footer>
    </div>
  );
}

export default App;
