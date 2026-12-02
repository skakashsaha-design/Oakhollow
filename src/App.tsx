import { useMemo, useState } from 'react';
import {
  Check,
  Copy,
  Cpu,
  Download,
  FileCode2,
  FolderOpen,
  HardDrive,
  Layers,
  Smartphone,
  Terminal,
} from 'lucide-react';
import { MEMORY_BUDGET_ROWS, MILESTONE_ITEMS } from './data/projectMeta';
import { buildZipBlob } from './utils/zipBuilder';

// Load all native Android project files generated under /android-rpg (including .github workflow)
const rawProjectFiles = import.meta.glob(
  ['/android-rpg/**/*', '/android-rpg/.github/**/*'],
  {
    query: '?raw',
    import: 'default',
    eager: true,
  }
) as Record<string, string>;

interface ProjectFile {
  path: string;
  shortPath: string;
  name: string;
  category: string;
  content: string;
  lineCount: number;
}

type ActiveTab = 'source' | 'architecture' | 'build';

function categorizeFile(shortPath: string): string {
  if (
    shortPath.endsWith('.kts') ||
    shortPath.endsWith('.properties') ||
    shortPath.endsWith('.pro') ||
    shortPath.endsWith('.sh') ||
    shortPath.endsWith('.example') ||
    shortPath.endsWith('.yml') ||
    shortPath === 'README.md'
  ) {
    return 'Gradle & Project';
  }
  if (shortPath.includes('/res/') || shortPath.endsWith('AndroidManifest.xml')) {
    return 'Manifest & Resources';
  }
  if (shortPath.includes('/core/') || shortPath.endsWith('MainActivity.kt')) {
    return 'Core Loop & Activity';
  }
  if (shortPath.includes('/graphics/') || shortPath.includes('/world/')) {
    return 'Graphics & World';
  }
  if (shortPath.includes('/entities/')) {
    return 'Entities & AI';
  }
  if (shortPath.includes('/systems/')) {
    return 'RPG Systems';
  }
  if (shortPath.includes('/ui/')) {
    return 'Touch & HUD';
  }
  return 'Other';
}

const CATEGORY_ORDER = [
  'Core Loop & Activity',
  'Graphics & World',
  'Entities & AI',
  'RPG Systems',
  'Touch & HUD',
  'Manifest & Resources',
  'Gradle & Project',
  'Other',
];

export default function App() {
  const files: ProjectFile[] = useMemo(() => {
    return Object.entries(rawProjectFiles)
      .map(([fullPath, content]) => {
        const shortPath = fullPath.replace(/^\/android-rpg\//, '');
        const parts = shortPath.split('/');
        return {
          path: fullPath,
          shortPath,
          name: parts[parts.length - 1],
          category: categorizeFile(shortPath),
          content,
          lineCount: content.split('\n').length,
        };
      })
      .sort((a, b) => {
        const catDiff =
          CATEGORY_ORDER.indexOf(a.category) - CATEGORY_ORDER.indexOf(b.category);
        return catDiff !== 0 ? catDiff : a.shortPath.localeCompare(b.shortPath);
      });
  }, []);

  const [activeTab, setActiveTab] = useState<ActiveTab>('source');
  const [selectedPath, setSelectedPath] = useState<string>(() => {
    const preferred = files.find((f) => f.name === 'GameManager.kt');
    return preferred ? preferred.shortPath : (files[0]?.shortPath ?? '');
  });
  const [searchQuery, setSearchQuery] = useState('');
  const [copiedPath, setCopiedPath] = useState<string | null>(null);
  const [downloadedNotice, setDownloadedNotice] = useState(false);

  const filteredFiles = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    if (!q) return files;
    return files.filter(
      (f) =>
        f.shortPath.toLowerCase().includes(q) ||
        f.category.toLowerCase().includes(q)
    );
  }, [files, searchQuery]);

  const groupedFiles = useMemo(() => {
    const map = new Map<string, ProjectFile[]>();
    for (const cat of CATEGORY_ORDER) {
      map.set(cat, []);
    }
    for (const f of filteredFiles) {
      const list = map.get(f.category) ?? [];
      list.push(f);
      map.set(f.category, list);
    }
    return Array.from(map.entries()).filter(([, list]) => list.length > 0);
  }, [filteredFiles]);

  const activeFile = useMemo(
    () => files.find((f) => f.shortPath === selectedPath) ?? files[0] ?? null,
    [files, selectedPath]
  );

  const totalLines = useMemo(
    () => files.reduce((acc, f) => acc + f.lineCount, 0),
    [files]
  );

  const handleDownloadZip = () => {
    if (files.length === 0) return;
    const blob = buildZipBlob(
      files.map((f) => ({
        path: `oakhollow-rpg/${f.shortPath}`,
        content: f.content,
      }))
    );
    const url = URL.createObjectURL(blob);
    const anchor = document.createElement('a');
    anchor.href = url;
    anchor.download = 'oakhollow-rpg-android-milestone1.zip';
    document.body.appendChild(anchor);
    anchor.click();
    anchor.remove();
    URL.revokeObjectURL(url);
    setDownloadedNotice(true);
    window.setTimeout(() => setDownloadedNotice(false), 2600);
  };

  const handleCopyFile = async () => {
    if (!activeFile) return;
    try {
      await navigator.clipboard.writeText(activeFile.content);
      setCopiedPath(activeFile.shortPath);
      window.setTimeout(() => setCopiedPath(null), 1800);
    } catch {
      // Clipboard API unavailable in restricted iframe
    }
  };

  return (
    <div className="min-h-screen flex flex-col bg-[#0b0f14] text-slate-100">
      {/* Top Bar: Breadcrumb + Segmented Navigation + Primary Export Action */}
      <header className="h-14 px-5 border-b border-slate-800/90 bg-[#0e141b] flex items-center justify-between gap-6 shrink-0">
        <div className="flex items-center gap-3 min-w-0">
          <span className="text-sm font-semibold tracking-tight text-slate-100 whitespace-nowrap">
            Oakhollow RPG
          </span>
          <span className="text-slate-600 text-xs">/</span>
          <span className="text-xs text-slate-400 truncate">
            Native Android Kotlin · API 27 (Android 8.1) · Milestone 1
          </span>
        </div>

        <div className="flex items-center gap-1 p-1 bg-[#141c24] border border-slate-800 rounded-lg shrink-0">
          <button
            type="button"
            onClick={() => setActiveTab('source')}
            className={`px-3 py-1.5 text-xs font-medium rounded-md transition-colors whitespace-nowrap shrink-0 cursor-pointer ${
              activeTab === 'source'
                ? 'bg-slate-800 text-slate-100'
                : 'text-slate-400 hover:text-slate-200'
            }`}
          >
            Source Browser
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('architecture')}
            className={`px-3 py-1.5 text-xs font-medium rounded-md transition-colors whitespace-nowrap shrink-0 cursor-pointer ${
              activeTab === 'architecture'
                ? 'bg-slate-800 text-slate-100'
                : 'text-slate-400 hover:text-slate-200'
            }`}
          >
            Architecture & RAM
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('build')}
            className={`px-3 py-1.5 text-xs font-medium rounded-md transition-colors whitespace-nowrap shrink-0 cursor-pointer ${
              activeTab === 'build'
                ? 'bg-slate-800 text-slate-100'
                : 'text-slate-400 hover:text-slate-200'
            }`}
          >
            APK Build Guide
          </button>
        </div>

        <button
          type="button"
          onClick={handleDownloadZip}
          className="inline-flex items-center gap-2 px-3.5 py-2 text-xs font-semibold rounded-lg bg-emerald-600 hover:bg-emerald-500 text-white transition-colors whitespace-nowrap shrink-0 cursor-pointer"
        >
          {downloadedNotice ? (
            <>
              <Check className="w-3.5 h-3.5" />
              <span>Downloaded ZIP</span>
            </>
          ) : (
            <>
              <Download className="w-3.5 h-3.5" />
              <span>Download Android Project (.zip)</span>
            </>
          )}
        </button>
      </header>

      {/* Honest Environment Notice Bar */}
      <div className="px-5 py-2.5 border-b border-slate-800/80 bg-[#111820] flex flex-wrap items-center justify-between gap-4 text-xs text-slate-300">
        <div className="flex items-center gap-2.5 min-w-0">
          <Smartphone className="w-4 h-4 text-emerald-400 shrink-0" />
          <span>
            This is a pure native Android Kotlin project (<code className="text-slate-200">SurfaceView</code> +{' '}
            <code className="text-slate-200">Canvas</code>, zero WebView or React engine) stored in{' '}
            <code className="text-emerald-300">/android-rpg</code>. Export the ZIP and open it in Android Studio to build the APK.
          </span>
        </div>
        <div className="flex items-center gap-3 text-slate-400 font-mono tabular-nums shrink-0">
          <span>{files.length} files</span>
          <span aria-hidden="true">·</span>
          <span>{totalLines.toLocaleString()} lines</span>
          <span aria-hidden="true">·</span>
          <span>minSdk 27</span>
        </div>
      </div>

      {/* Main Content Area */}
      {activeTab === 'source' && (
        <div className="flex-1 flex min-h-0 overflow-hidden">
          {/* Left File Tree Sidebar */}
          <aside className="w-72 border-r border-slate-800 bg-[#0d1218] flex flex-col shrink-0">
            <div className="p-3 border-b border-slate-800/80">
              <input
                type="text"
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                placeholder="Filter Kotlin or Gradle files..."
                className="w-full px-3 py-1.5 text-xs bg-[#141b23] border border-slate-700/80 rounded-md text-slate-200 placeholder:text-slate-500 focus:outline-none focus:border-emerald-500"
              />
            </div>

            <div className="flex-1 overflow-y-auto p-2 space-y-4">
              {groupedFiles.map(([category, list]) => (
                <div key={category}>
                  <div className="px-2 py-1 text-[11px] font-semibold text-slate-400 flex items-center gap-1.5">
                    <FolderOpen className="w-3.5 h-3.5 text-slate-500" />
                    <span>{category}</span>
                  </div>
                  <div className="mt-1 space-y-0.5">
                    {list.map((file) => {
                      const isActive = activeFile?.shortPath === file.shortPath;
                      return (
                        <button
                          key={file.shortPath}
                          type="button"
                          onClick={() => setSelectedPath(file.shortPath)}
                          className={`w-full text-left px-2.5 py-1.5 rounded-md text-xs flex items-center justify-between gap-2 transition-colors cursor-pointer ${
                            isActive
                              ? 'bg-slate-800 text-emerald-300 font-medium'
                              : 'text-slate-300 hover:bg-slate-800/50 hover:text-slate-100'
                          }`}
                        >
                          <span className="truncate flex items-center gap-2 min-w-0">
                            <FileCode2 className="w-3.5 h-3.5 shrink-0 text-slate-500" />
                            <span className="truncate">{file.name}</span>
                          </span>
                          <span className="text-[11px] font-mono tabular-nums text-slate-500 shrink-0">
                            {file.lineCount}
                          </span>
                        </button>
                      );
                    })}
                  </div>
                </div>
              ))}

              {groupedFiles.length === 0 && (
                <div className="px-3 py-6 text-center text-xs text-slate-500">
                  No files match "{searchQuery}".
                </div>
              )}
            </div>
          </aside>

          {/* Right Source Inspector */}
          <main className="flex-1 flex flex-col min-w-0 bg-[#0b0f14]">
            {activeFile ? (
              <>
                <div className="px-5 py-2.5 border-b border-slate-800 bg-[#0e141b] flex items-center justify-between gap-4 shrink-0">
                  <div className="min-w-0">
                    <div className="text-xs font-mono text-slate-200 truncate">
                      android-rpg/{activeFile.shortPath}
                    </div>
                    <div className="text-[11px] text-slate-400 mt-0.5 font-mono tabular-nums">
                      {activeFile.category} · {activeFile.lineCount} lines
                    </div>
                  </div>
                  <button
                    type="button"
                    onClick={handleCopyFile}
                    className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium rounded-md border border-slate-700 bg-[#141c24] hover:bg-slate-800 text-slate-200 transition-colors shrink-0 cursor-pointer"
                  >
                    {copiedPath === activeFile.shortPath ? (
                      <>
                        <Check className="w-3.5 h-3.5 text-emerald-400" />
                        <span>Copied</span>
                      </>
                    ) : (
                      <>
                        <Copy className="w-3.5 h-3.5" />
                        <span>Copy File</span>
                      </>
                    )}
                  </button>
                </div>

                <div className="flex-1 overflow-auto p-4">
                  <pre className="text-[12px] leading-relaxed font-mono text-slate-200">
                    <code>
                      {activeFile.content.split('\n').map((line, index) => (
                        <div key={index} className="flex">
                          <span className="w-11 pr-4 text-right text-slate-600 select-none shrink-0 tabular-nums">
                            {index + 1}
                          </span>
                          <span className="whitespace-pre">{line || ' '}</span>
                        </div>
                      ))}
                    </code>
                  </pre>
                </div>
              </>
            ) : (
              <div className="flex-1 flex items-center justify-center text-sm text-slate-500">
                Select a file from the left tree to inspect its source.
              </div>
            )}
          </main>
        </div>
      )}

      {activeTab === 'architecture' && (
        <main className="flex-1 overflow-y-auto p-6">
          <div className="max-w-5xl mx-auto space-y-8">
            <section className="grid grid-cols-1 md:grid-cols-3 gap-4">
              <div className="p-4 rounded-lg border border-slate-800 bg-[#11171f]">
                <div className="flex items-center gap-2 text-xs font-medium text-slate-400">
                  <Cpu className="w-4 h-4 text-emerald-400" />
                  <span>Target Runtime</span>
                </div>
                <div className="mt-2 text-lg font-semibold text-slate-100">
                  Android 8.1+ (API 27)
                </div>
                <p className="mt-1 text-xs text-slate-400 leading-relaxed">
                  Uses pure platform Activity, SurfaceView, Canvas, and AudioTrack with zero AppCompat or external game engines.
                </p>
              </div>

              <div className="p-4 rounded-lg border border-slate-800 bg-[#11171f]">
                <div className="flex items-center gap-2 text-xs font-medium text-slate-400">
                  <HardDrive className="w-4 h-4 text-emerald-400" />
                  <span>Core Asset Footprint</span>
                </div>
                <div className="mt-2 text-lg font-semibold text-slate-100 font-mono tabular-nums">
                  ~545 KB RAM
                </div>
                <p className="mt-1 text-xs text-slate-400 leading-relaxed">
                  RGB_565 virtual framebuffer + single 256x256 pixel atlas + 8-bit procedural SFX keeps total memory lean on 1 GB phones.
                </p>
              </div>

              <div className="p-4 rounded-lg border border-slate-800 bg-[#11171f]">
                <div className="flex items-center gap-2 text-xs font-medium text-slate-400">
                  <Layers className="w-4 h-4 text-emerald-400" />
                  <span>Frame Pacing</span>
                </div>
                <div className="mt-2 text-lg font-semibold text-slate-100 font-mono tabular-nums">
                  30 FPS Fixed Cap
                </div>
                <p className="mt-1 text-xs text-slate-400 leading-relaxed">
                  Clamped delta-time loop with object pools prevents thermal throttling and GC pauses on entry-level chipsets.
                </p>
              </div>
            </section>

            <section className="border border-slate-800 rounded-lg bg-[#11171f] overflow-hidden">
              <div className="px-5 py-3.5 border-b border-slate-800">
                <h2 className="text-sm font-semibold text-slate-100">
                  1 GB RAM & Low-End GPU Memory Budget
                </h2>
              </div>
              <div className="overflow-x-auto">
                <table className="w-full text-left text-xs">
                  <thead className="bg-[#0e141b] text-slate-400 border-b border-slate-800">
                    <tr>
                      <th className="py-2.5 px-4 font-medium">Subsystem</th>
                      <th className="py-2.5 px-4 font-medium">Implementation</th>
                      <th className="py-2.5 px-4 font-medium text-right">Est. RAM</th>
                      <th className="py-2.5 px-4 font-medium">Low-End Optimization</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-800/80">
                    {MEMORY_BUDGET_ROWS.map((row) => (
                      <tr key={row.subsystem} className="hover:bg-slate-800/30">
                        <td className="py-3 px-4 font-medium text-slate-200 whitespace-nowrap">
                          {row.subsystem}
                        </td>
                        <td className="py-3 px-4 font-mono text-slate-300 whitespace-nowrap">
                          {row.implementation}
                        </td>
                        <td className="py-3 px-4 font-mono tabular-nums text-emerald-400 text-right whitespace-nowrap">
                          {row.ramEstimate}
                        </td>
                        <td className="py-3 px-4 text-slate-400">{row.optimizationNote}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </section>

            <section className="border border-slate-800 rounded-lg bg-[#11171f] overflow-hidden">
              <div className="px-5 py-3.5 border-b border-slate-800">
                <h2 className="text-sm font-semibold text-slate-100">
                  Milestone 1 Implemented Systems
                </h2>
              </div>
              <div className="divide-y divide-slate-800/80">
                {MILESTONE_ITEMS.map((item) => (
                  <div
                    key={item.requirement}
                    className="px-5 py-3.5 flex flex-col sm:flex-row sm:items-start justify-between gap-3"
                  >
                    <div>
                      <div className="text-xs font-semibold text-slate-100">
                        {item.requirement}
                      </div>
                      <p className="mt-1 text-xs text-slate-400 leading-relaxed">
                        {item.details}
                      </p>
                    </div>
                    <span className="text-[11px] font-mono text-emerald-300 shrink-0">
                      {item.modulePath}
                    </span>
                  </div>
                ))}
              </div>
            </section>
          </div>
        </main>
      )}

      {activeTab === 'build' && (
        <main className="flex-1 overflow-y-auto p-6">
          <div className="max-w-3xl mx-auto space-y-6">
            <section className="p-5 rounded-lg border border-slate-800 bg-[#11171f] space-y-4">
              <div className="flex items-center gap-2.5">
                <Terminal className="w-4 h-4 text-emerald-400" />
                <h2 className="text-sm font-semibold text-slate-100">
                  Compile Milestone 1 into an Android APK
                </h2>
              </div>
              <p className="text-xs text-slate-300 leading-relaxed">
                This sandbox executes Node.js for previewing files and does not include the Android SDK or Gradle daemon. Export the project archive and compile locally with Android Studio or Gradle.
              </p>
              <ol className="space-y-3 text-xs text-slate-300 list-decimal list-inside">
                <li>
                  Click <strong className="text-slate-100">Download Android Project (.zip)</strong> in the top bar and extract <code className="text-emerald-300">oakhollow-rpg/</code>.
                </li>
                <li>
                  Generate your release keystore (<code className="text-emerald-300">app/oakhollow-release.jks</code>) and <code className="text-emerald-300">keystore.properties</code> using the included script, or push to GitHub to run <code className="text-emerald-300">.github/workflows/build-apk.yml</code> automatically.
                </li>
                <li>
                  Build both Debug and Signed Release APKs locally without running unit tests or lint blockers:
                </li>
              </ol>
              <pre className="p-3.5 rounded-md bg-[#0b0f14] border border-slate-800 text-xs font-mono text-emerald-300 overflow-x-auto">
                {`bash keystore/generate-keystore.sh\ngradle assembleDebug assembleRelease -x test -x lint --no-daemon\nadb install -r app/build/outputs/apk/debug/app-debug.apk`}
              </pre>
            </section>

            <section className="p-5 rounded-lg border border-slate-800 bg-[#11171f] space-y-2.5">
              <h3 className="text-sm font-semibold text-slate-100">
                Playtesting Milestone 1 on Device
              </h3>
              <ul className="space-y-2 text-xs text-slate-300 list-disc list-inside">
                <li>Start in Oakhollow Village and walk north to Guard Alden at the gate to accept <strong className="text-slate-100">Trouble in the Forest</strong>.</li>
                <li>Use the left virtual thumbstick to explore Whispering Woods, toggle <strong className="text-slate-100">RUN</strong> to sprint, and press <strong className="text-slate-100">ATK</strong> to fight Forest Slimes.</li>
                <li>Walk over dropped pouches to collect Gold, Slime Gel, or Healing Potions, and open the chest in the northeast clearing.</li>
                <li>Open <strong className="text-slate-100">MENU &gt; Save Game</strong> to verify offline atomic JSON persistence across app restarts.</li>
              </ul>
            </section>
          </div>
        </main>
      )}
    </div>
  );
}
