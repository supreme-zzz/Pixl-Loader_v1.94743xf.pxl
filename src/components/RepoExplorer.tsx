import React, { useMemo, useState } from "react";
import {
  Check,
  Copy,
  Download,
  ExternalLink,
  FileCode2,
  FolderGit2,
  RefreshCw,
  ShieldCheck,
} from "lucide-react";
import {
  ANDROID_REPO_FILES,
  AndroidSourceFile,
  BUILD_STAGES,
  COMPILER_AUDIT_NOTES,
} from "../data/androidRepoFiles";

interface RepoExplorerProps {
  initialStageFilter?: number | "ALL";
  onDownloadZip: () => void;
}

export const RepoExplorer: React.FC<RepoExplorerProps> = ({
  initialStageFilter = "ALL",
  onDownloadZip,
}) => {
  const [stageFilter, setStageFilter] = useState<number | "ALL">(initialStageFilter);
  const [selectedPath, setSelectedPath] = useState<string>("app/build.gradle.kts");
  const [copiedPath, setCopiedPath] = useState<string | null>(null);

  const filteredFiles = useMemo(() => {
    if (stageFilter === "ALL") return ANDROID_REPO_FILES;
    return ANDROID_REPO_FILES.filter((f) => f.stage === stageFilter);
  }, [stageFilter]);

  const activeFile: AndroidSourceFile = useMemo(() => {
    return (
      filteredFiles.find((f) => f.path === selectedPath) ||
      filteredFiles[0] ||
      ANDROID_REPO_FILES[0]
    );
  }, [filteredFiles, selectedPath]);

  const handleCopyFile = async (file: AndroidSourceFile) => {
    try {
      await navigator.clipboard.writeText(file.content);
      setCopiedPath(file.path);
      window.setTimeout(() => setCopiedPath(null), 1800);
    } catch {
      // Clipboard fallback ignored
    }
  };

  return (
    <div className="space-y-8">
      {/* Header & Stage Segmented Filter */}
      <div className="flex flex-col lg:flex-row lg:items-end justify-between gap-4 border-b border-zinc-800 pb-6">
        <div className="space-y-2 max-w-2xl">
          <h2 className="font-display text-2xl sm:text-3xl font-bold text-white tracking-tight text-balance">
            Complete Android Repository ({ANDROID_REPO_FILES.length} Files)
          </h2>
          <p className="text-sm text-zinc-400 leading-relaxed">
            Upload every file below preserving its exact relative path into a fresh GitHub
            repository, or download the pre-structured ZIP archive and push to{" "}
            <code className="text-zinc-200 font-mono">main</code> to trigger the rolling{" "}
            <code className="text-zinc-200 font-mono">latest</code> APK build.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-1.5 p-1 rounded-xl bg-zinc-900 border border-zinc-800">
          {(
            [
              ["ALL", `All (${ANDROID_REPO_FILES.length})`],
              [1, "Stage 1"],
              [2, "Stage 2"],
              [3, "Stage 3"],
              [4, "Stage 4"],
            ] as const
          ).map(([val, label]) => {
            const active = stageFilter === val;
            return (
              <button
                key={String(val)}
                type="button"
                onClick={() => setStageFilter(val)}
                className={`min-h-[40px] px-3.5 rounded-lg text-xs font-semibold transition-colors cursor-pointer whitespace-nowrap shrink-0 ${
                  active
                    ? "bg-zinc-100 text-zinc-950"
                    : "text-zinc-400 hover:text-zinc-100"
                }`}
              >
                {label}
              </button>
            );
          })}
        </div>
      </div>

      {/* Master-Detail Code Explorer */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
        {/* Left File Manifest List */}
        <div className="lg:col-span-4 rounded-2xl border border-zinc-800 bg-zinc-900/50 overflow-hidden">
          <div className="px-4 py-3 border-b border-zinc-800 flex items-center justify-between">
            <span className="text-xs font-semibold text-zinc-200 flex items-center gap-2">
              <FolderGit2 className="w-4 h-4 text-[#4cf0e8]" />
              <span>GitHub Upload Paths</span>
            </span>
            <span className="text-xs font-mono text-zinc-400 tabular-nums">
              {filteredFiles.length} files
            </span>
          </div>

          <div className="max-h-[600px] overflow-y-auto divide-y divide-zinc-800/70">
            {filteredFiles.map((file) => {
              const selected = activeFile.path === file.path;
              const lineCount = file.content.split("\n").length;
              return (
                <button
                  key={file.path}
                  type="button"
                  onClick={() => setSelectedPath(file.path)}
                  className={`w-full text-left px-4 py-3 transition-colors cursor-pointer flex flex-col gap-1 ${
                    selected
                      ? "bg-zinc-800/90 text-white"
                      : "text-zinc-300 hover:bg-zinc-900"
                  }`}
                >
                  <span className="font-mono text-xs font-medium break-all leading-snug">
                    {file.path}
                  </span>
                  <span className="text-[11px] text-zinc-400 font-mono tabular-nums">
                    Stage {file.stage} · {lineCount} lines · {file.language}
                  </span>
                </button>
              );
            })}
          </div>
        </div>

        {/* Right Full File Viewer */}
        <div className="lg:col-span-8 rounded-2xl border border-zinc-800 bg-zinc-950 overflow-hidden">
          <div className="px-5 py-3.5 border-b border-zinc-800 bg-zinc-900/60 flex flex-wrap items-center justify-between gap-3">
            <div className="min-w-0">
              <div className="font-mono text-xs sm:text-sm font-semibold text-white flex items-center gap-2 break-all">
                <FileCode2 className="w-4 h-4 text-[#4cf0e8] shrink-0" />
                <span>{activeFile.path}</span>
              </div>
              <p className="text-xs text-zinc-400 mt-1">{activeFile.summary}</p>
            </div>

            <div className="flex items-center gap-2 shrink-0">
              <button
                type="button"
                onClick={() => void handleCopyFile(activeFile)}
                className="min-h-[40px] px-3.5 rounded-xl border border-zinc-700 text-xs font-semibold text-zinc-100 hover:border-zinc-500 flex items-center gap-1.5 cursor-pointer whitespace-nowrap"
              >
                {copiedPath === activeFile.path ? (
                  <>
                    <Check className="w-3.5 h-3.5 text-[#4cf0e8]" />
                    <span>Copied Full File</span>
                  </>
                ) : (
                  <>
                    <Copy className="w-3.5 h-3.5" />
                    <span>Copy Full File</span>
                  </>
                )}
              </button>
              <button
                type="button"
                onClick={onDownloadZip}
                className="min-h-[40px] px-3.5 rounded-xl bg-[#4cf0e8] text-black text-xs font-semibold flex items-center gap-1.5 cursor-pointer whitespace-nowrap"
              >
                <Download className="w-3.5 h-3.5" />
                <span>ZIP All</span>
              </button>
            </div>
          </div>

          <pre className="p-5 text-xs font-mono text-zinc-200 overflow-x-auto max-h-[560px] overflow-y-auto leading-relaxed">
            <code>{activeFile.content}</code>
          </pre>
        </div>
      </div>

      {/* Compiler & Build Verification Notes */}
      <div className="pt-4 border-t border-zinc-800 space-y-4">
        <div className="flex items-center gap-2">
          <ShieldCheck className="w-5 h-5 text-[#4cf0e8]" />
          <h3 className="font-display text-xl font-bold text-white">
            Compile &amp; CI Signing Audit Notes
          </h3>
        </div>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {COMPILER_AUDIT_NOTES.map((note) => (
            <div
              key={note.title}
              className="rounded-2xl border border-zinc-800 bg-zinc-900/40 p-5 space-y-2"
            >
              <h4 className="font-display text-sm font-bold text-white">
                {note.title}
              </h4>
              <p className="text-xs text-zinc-400 leading-relaxed">{note.detail}</p>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
};

interface WorkflowRunItem {
  id: number;
  name: string;
  status: string;
  conclusion: string | null;
  head_sha: string;
  run_number: number;
  html_url: string;
  updated_at: string;
}

interface WorkflowArtifactItem {
  id: number;
  name: string;
  size_in_bytes: number;
  expired: boolean;
  created_at: string;
}

interface ReleaseAssetItem {
  name: string;
  size: number;
  browser_download_url: string;
}

export const GitHubReleaseGuide: React.FC<{
  githubRepo: string;
  onChangeGithubRepo: (repo: string) => void;
  onDownloadZip: () => void;
}> = ({ githubRepo, onChangeGithubRepo, onDownloadZip }) => {
  const workflowFile = useMemo(
    () => ANDROID_REPO_FILES.find((f) => f.path === ".github/workflows/release.yml"),
    []
  );

  const [copiedWorkflow, setCopiedWorkflow] = useState(false);
  const [inspecting, setInspecting] = useState(false);
  const [inspectError, setInspectError] = useState<string | null>(null);
  const [runs, setRuns] = useState<WorkflowRunItem[]>([]);
  const [artifacts, setArtifacts] = useState<WorkflowArtifactItem[]>([]);
  const [releaseAssets, setReleaseAssets] = useState<ReleaseAssetItem[]>([]);
  const [releaseUrl, setReleaseUrl] = useState<string | null>(null);

  const handleInspectPublicRepo = async () => {
    const cleanRepo = githubRepo.trim();
    if (!cleanRepo || !cleanRepo.includes("/")) {
      setInspectError("Enter a valid public GitHub repository slug (e.g. owner/pixl).");
      return;
    }

    setInspecting(true);
    setInspectError(null);
    setRuns([]);
    setArtifacts([]);
    setReleaseAssets([]);
    setReleaseUrl(null);

    try {
      const [runsRes, artifactsRes, releaseRes] = await Promise.all([
        fetch(`https://api.github.com/repos/${cleanRepo}/actions/runs?per_page=3`, {
          headers: { Accept: "application/vnd.github+json" },
        }),
        fetch(`https://api.github.com/repos/${cleanRepo}/actions/artifacts?per_page=4`, {
          headers: { Accept: "application/vnd.github+json" },
        }),
        fetch(`https://api.github.com/repos/${cleanRepo}/releases/tags/latest`, {
          headers: { Accept: "application/vnd.github+json" },
        }),
      ]);

      if (!runsRes.ok && !releaseRes.ok) {
        setInspectError(
          `Could not find public Actions runs or a 'latest' release at github.com/${cleanRepo} (HTTP ${runsRes.status}).`
        );
        return;
      }

      if (runsRes.ok) {
        const data = await runsRes.json();
        setRuns(Array.isArray(data.workflow_runs) ? data.workflow_runs : []);
      }

      if (artifactsRes.ok) {
        const data = await artifactsRes.json();
        setArtifacts(Array.isArray(data.artifacts) ? data.artifacts : []);
      }

      if (releaseRes.ok) {
        const data = await releaseRes.json();
        setReleaseUrl(typeof data.html_url === "string" ? data.html_url : null);
        setReleaseAssets(Array.isArray(data.assets) ? data.assets : []);
      }
    } catch {
      setInspectError("Network error while contacting GitHub API.");
    } finally {
      setInspecting(false);
    }
  };

  return (
    <div className="space-y-8">
      <div className="border-b border-zinc-800 pb-6 flex flex-col sm:flex-row sm:items-end justify-between gap-4">
        <div className="space-y-2 max-w-2xl">
          <h2 className="font-display text-2xl sm:text-3xl font-bold text-white tracking-tight text-balance">
            GitHub Actions Auto Workflow, Build Artifacts &amp; Rolling Release
          </h2>
          <p className="text-sm text-zinc-400 leading-relaxed">
            Yes—every push to <code className="text-zinc-200 font-mono">main</code> (or
            manual <code className="text-zinc-200 font-mono">workflow_dispatch</code>) runs{" "}
            <code className="text-zinc-200 font-mono">.github/workflows/release.yml</code>{" "}
            on Ubuntu with JDK 17 and Gradle 8.9, uploads a 30-day{" "}
            <code className="text-zinc-200 font-mono">actions/upload-artifact@v4</code>{" "}
            build artifact (<code className="text-zinc-200 font-mono">Pixl.apk</code> +{" "}
            <code className="text-zinc-200 font-mono">version.json</code>), and replaces
            the rolling <code className="text-zinc-200 font-mono">latest</code> release.
          </p>
        </div>

        <button
          type="button"
          onClick={onDownloadZip}
          className="min-h-[44px] px-5 rounded-xl bg-[#4cf0e8] text-black font-semibold text-sm flex items-center gap-2 cursor-pointer whitespace-nowrap shrink-0"
        >
          <Download className="w-4 h-4" />
          <span>Download Ready-to-Push Repo (.zip)</span>
        </button>
      </div>

      {/* Live Public Workflow & Artifact Inspector */}
      <div className="rounded-2xl border border-zinc-800 bg-zinc-900/40 p-6 space-y-4">
        <div className="flex flex-col md:flex-row md:items-end justify-between gap-4">
          <div className="space-y-1">
            <h3 className="font-display text-lg font-bold text-white">
              Live GitHub Workflow &amp; Artifact Checker
            </h3>
            <p className="text-xs text-zinc-400">
              Query any public repository&apos;s recent workflow runs, uploaded build
              artifacts, and rolling <code className="font-mono text-zinc-300">latest</code>{" "}
              release assets.
            </p>
          </div>

          <div className="flex items-center gap-2 w-full md:w-auto">
            <input
              type="text"
              value={githubRepo}
              onChange={(e) => onChangeGithubRepo(e.target.value)}
              placeholder="owner/pixl"
              aria-label="GitHub repository slug"
              className="flex-1 md:w-64 min-h-[44px] px-3.5 rounded-xl bg-zinc-950 border border-zinc-800 text-xs font-mono text-zinc-100"
            />
            <button
              type="button"
              onClick={() => void handleInspectPublicRepo()}
              className="min-h-[44px] px-4 rounded-xl bg-zinc-100 text-zinc-950 text-xs font-semibold flex items-center gap-2 cursor-pointer whitespace-nowrap shrink-0"
            >
              <RefreshCw className={`w-3.5 h-3.5 ${inspecting ? "animate-spin" : ""}`} />
              <span>{inspecting ? "Checking…" : "Check Repo"}</span>
            </button>
          </div>
        </div>

        {inspectError && (
          <p className="text-xs text-pink-300 bg-[#2b121c] border border-[#ff5fa2]/60 rounded-xl px-4 py-3">
            {inspectError}
          </p>
        )}

        {(runs.length > 0 || artifacts.length > 0 || releaseAssets.length > 0) && (
          <div className="grid grid-cols-1 lg:grid-cols-3 gap-4 pt-2">
            <div className="rounded-xl border border-zinc-800 bg-zinc-950 p-4 space-y-2.5">
              <div className="text-xs font-semibold text-zinc-200">
                Recent Workflow Runs
              </div>
              {runs.length === 0 ? (
                <p className="text-xs text-zinc-500">No workflow runs returned.</p>
              ) : (
                <ul className="space-y-2 text-xs">
                  {runs.map((r) => (
                    <li
                      key={r.id}
                      className="flex items-center justify-between gap-2 border-b border-zinc-900 pb-1.5"
                    >
                      <div className="min-w-0">
                        <div className="font-mono text-zinc-200 truncate">
                          #{r.run_number} · {r.head_sha.slice(0, 7)}
                        </div>
                        <div className="text-[11px] text-zinc-400">
                          {r.status} · {r.conclusion ?? "running"}
                        </div>
                      </div>
                      <a
                        href={r.html_url}
                        target="_blank"
                        rel="noopener noreferrer"
                        className="text-[#4cf0e8] hover:underline shrink-0 flex items-center gap-1"
                      >
                        <span>Run</span>
                        <ExternalLink className="w-3 h-3" />
                      </a>
                    </li>
                  ))}
                </ul>
              )}
            </div>

            <div className="rounded-xl border border-zinc-800 bg-zinc-950 p-4 space-y-2.5">
              <div className="text-xs font-semibold text-zinc-200">
                Actions Build Artifacts
              </div>
              {artifacts.length === 0 ? (
                <p className="text-xs text-zinc-500">No build artifacts returned.</p>
              ) : (
                <ul className="space-y-2 text-xs">
                  {artifacts.map((a) => (
                    <li
                      key={a.id}
                      className="flex items-center justify-between gap-2 border-b border-zinc-900 pb-1.5"
                    >
                      <div className="min-w-0">
                        <div className="font-mono text-zinc-200 truncate">{a.name}</div>
                        <div className="text-[11px] text-zinc-400 font-mono tabular-nums">
                          {(a.size_in_bytes / (1024 * 1024)).toFixed(2)} MB ·{" "}
                          {a.expired ? "expired" : "available"}
                        </div>
                      </div>
                    </li>
                  ))}
                </ul>
              )}
            </div>

            <div className="rounded-xl border border-zinc-800 bg-zinc-950 p-4 space-y-2.5">
              <div className="flex items-center justify-between">
                <span className="text-xs font-semibold text-zinc-200">
                  Rolling &quot;latest&quot; Release Assets
                </span>
                {releaseUrl && (
                  <a
                    href={releaseUrl}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="text-xs text-[#4cf0e8] hover:underline flex items-center gap-1"
                  >
                    <span>Release</span>
                    <ExternalLink className="w-3 h-3" />
                  </a>
                )}
              </div>
              {releaseAssets.length === 0 ? (
                <p className="text-xs text-zinc-500">No &quot;latest&quot; release found.</p>
              ) : (
                <ul className="space-y-2 text-xs">
                  {releaseAssets.map((asset) => (
                    <li
                      key={asset.name}
                      className="flex items-center justify-between gap-2 border-b border-zinc-900 pb-1.5"
                    >
                      <span className="font-mono text-zinc-200 truncate">{asset.name}</span>
                      <a
                        href={asset.browser_download_url}
                        target="_blank"
                        rel="noopener noreferrer"
                        className="text-[#4cf0e8] hover:underline shrink-0 font-mono"
                      >
                        {(asset.size / 1024).toFixed(0)} KB
                      </a>
                    </li>
                  ))}
                </ul>
              )}
            </div>
          </div>
        )}
      </div>

      {/* 3-Step Setup Cards */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <div className="rounded-2xl border border-zinc-800 bg-zinc-900/40 p-6 space-y-3">
          <h3 className="font-display text-lg font-bold text-white">
            01. Upload Exact File Tree
          </h3>
          <p className="text-sm text-zinc-400 leading-relaxed">
            Extract <code className="text-zinc-200 font-mono">pixl-android-repo.zip</code>{" "}
            into your GitHub repository root so{" "}
            <code className="text-zinc-200 font-mono">settings.gradle.kts</code>,{" "}
            <code className="text-zinc-200 font-mono">build.gradle.kts</code>,{" "}
            <code className="text-zinc-200 font-mono">app/</code>, and{" "}
            <code className="text-zinc-200 font-mono">.github/workflows/release.yml</code>{" "}
            sit at the top level on branch <code className="text-zinc-200 font-mono">main</code>.
          </p>
        </div>

        <div className="rounded-2xl border border-zinc-800 bg-zinc-900/40 p-6 space-y-3">
          <h3 className="font-display text-lg font-bold text-white">
            02. Configure Release Signing Secrets
          </h3>
          <p className="text-sm text-zinc-400 leading-relaxed">
            In GitHub Settings → Secrets and variables → Actions, add{" "}
            <code className="text-zinc-200 font-mono">KEYSTORE_BASE64</code>,{" "}
            <code className="text-zinc-200 font-mono">KS_PASS</code>,{" "}
            <code className="text-zinc-200 font-mono">KEY_ALIAS</code>, and{" "}
            <code className="text-zinc-200 font-mono">KEY_PASS</code>. Without them, CI
            still builds a working debug-signed APK, uploads the build artifact, and warns
            about key consistency.
          </p>
        </div>

        <div className="rounded-2xl border border-zinc-800 bg-zinc-900/40 p-6 space-y-3">
          <h3 className="font-display text-lg font-bold text-white">
            03. Artifact &amp; Auto-Update
          </h3>
          <p className="text-sm text-zinc-400 leading-relaxed">
            Each run attaches <code className="text-zinc-200 font-mono">pixl-apk-build-#</code>{" "}
            as a GitHub Actions artifact and publishes{" "}
            <code className="text-zinc-200 font-mono">Pixl.apk</code> +{" "}
            <code className="text-zinc-200 font-mono">version.json</code> under{" "}
            <code className="text-zinc-200 font-mono">releases/tag/latest</code> for the
            in-app updater in <strong>Others</strong>.
          </p>
        </div>
      </div>

      {/* Inline Workflow YAML Inspector */}
      {workflowFile && (
        <div className="rounded-2xl border border-zinc-800 bg-zinc-950 overflow-hidden">
          <div className="px-5 py-3.5 border-b border-zinc-800 bg-zinc-900/60 flex items-center justify-between gap-3">
            <div>
              <div className="font-mono text-xs sm:text-sm font-semibold text-white">
                .github/workflows/release.yml
              </div>
              <p className="text-xs text-zinc-400 mt-0.5">{workflowFile.summary}</p>
            </div>
            <button
              type="button"
              onClick={async () => {
                try {
                  await navigator.clipboard.writeText(workflowFile.content);
                  setCopiedWorkflow(true);
                  window.setTimeout(() => setCopiedWorkflow(false), 1800);
                } catch {
                  // Ignore clipboard errors
                }
              }}
              className="min-h-[40px] px-3.5 rounded-xl border border-zinc-700 text-xs font-semibold text-zinc-100 hover:border-zinc-500 flex items-center gap-1.5 cursor-pointer whitespace-nowrap"
            >
              {copiedWorkflow ? (
                <>
                  <Check className="w-3.5 h-3.5 text-[#4cf0e8]" />
                  <span>Copied Workflow</span>
                </>
              ) : (
                <>
                  <Copy className="w-3.5 h-3.5" />
                  <span>Copy Workflow YAML</span>
                </>
              )}
            </button>
          </div>
          <pre className="p-5 text-xs font-mono text-zinc-200 overflow-x-auto max-h-[420px] overflow-y-auto leading-relaxed">
            <code>{workflowFile.content}</code>
          </pre>
        </div>
      )}

      <div className="rounded-2xl border border-zinc-800 bg-zinc-950 p-6 space-y-3">
        <h3 className="font-display text-base font-bold text-white">
          One-Line Keystore Generation Command (Local Terminal)
        </h3>
        <pre className="p-4 rounded-xl bg-zinc-900 text-xs font-mono text-zinc-200 overflow-x-auto leading-relaxed">
          <code>{`keytool -genkeypair -v -keystore pixl-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias pixl
base64 -w 0 pixl-release.jks > keystore_base64.txt`}</code>
        </pre>
      </div>

      {/* Summary of the 4 Stages */}
      <div className="space-y-4">
        <h3 className="font-display text-xl font-bold text-white">
          4-Stage Milestone Breakdown
        </h3>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {BUILD_STAGES.map((st) => (
            <div
              key={st.stage}
              className="rounded-2xl border border-zinc-800 bg-zinc-900/40 p-5 space-y-2"
            >
              <div className="font-display text-base font-bold text-white">
                {st.title}
              </div>
              <p className="text-xs text-zinc-400 leading-relaxed">{st.subtitle}</p>
              <p className="text-xs font-mono text-zinc-300 pt-1">{st.deliverables}</p>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
};
