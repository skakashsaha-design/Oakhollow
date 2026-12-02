export interface MemoryBudgetRow {
  subsystem: string;
  implementation: string;
  ramEstimate: string;
  optimizationNote: string;
}

export interface MilestoneItem {
  requirement: string;
  modulePath: string;
  details: string;
}

export const MEMORY_BUDGET_ROWS: MemoryBudgetRow[] = [
  {
    subsystem: 'Virtual Framebuffer',
    implementation: '480x270 RGB_565 Bitmap',
    ramEstimate: '259 KB',
    optimizationNote: 'Half the memory of ARGB_8888; nearest-neighbor blit scales to any phone screen.',
  },
  {
    subsystem: 'Sprite Texture Atlas',
    implementation: 'Single 256x256 ARGB_8888 Bitmap',
    ramEstimate: '262 KB',
    optimizationNote: 'Pre-baked pixel tiles, characters, items, and UI icons with pre-allocated source Rects.',
  },
  {
    subsystem: 'Tilemap & Collision',
    implementation: '48x36 ByteArray x 2 + Viewport Culling',
    ramEstimate: '3.5 KB',
    optimizationNote: 'Draws only tiles intersecting camera bounds; solid lookup runs in O(1) array indexing.',
  },
  {
    subsystem: 'Entity & Text Pools',
    implementation: 'EnemyPool(10), LootPool(12), TextPool(16)',
    ramEstimate: '~12 KB',
    optimizationNote: 'Zero per-frame allocations in update() or render(), preventing GC stutters on 1 GB RAM.',
  },
  {
    subsystem: 'Offline 8-Bit Audio & Music',
    implementation: 'MODE_STREAM AudioTrack SFX + 1 KB Music Stream',
    ramEstimate: '~9 KB',
    optimizationNote: 'Procedural 8-bit PCM SFX + on-the-fly chiptune loop with independent Music/SFX volume and mute.',
  },
  {
    subsystem: 'Engine & UI Dependencies',
    implementation: 'Pure android.app.Activity + Landscape SurfaceView',
    ramEstimate: '0 KB third-party',
    optimizationNote: 'Locked sensorLandscape; no AppCompat, Compose, WebView, Room, Firebase, or Google Maps SDK overhead.',
  },
];

export const MILESTONE_ITEMS: MilestoneItem[] = [
  {
    requirement: 'Landscape Mode & Zero Overlapping Screens',
    modulePath: 'MainActivity.kt · ui/UIManager.kt · ui/TouchControls.kt',
    details: 'Strictly locked sensorLandscape orientation, single active ScreenState modal routing, and non-overlapping touch buttons (including left-handed swap).',
  },
  {
    requirement: 'Key Mapper & Hardware Controls',
    modulePath: 'systems/KeyMapper.kt · core/GameManager.kt',
    details: '12 rebindable keyboard/gamepad actions with duplicate swap, D-Pad/controller aliases, and JSON persistence.',
  },
  {
    requirement: 'Graphics Settings & Frame Pacing',
    modulePath: 'core/GameView.kt · systems/SaveManager.kt',
    details: 'Configurable 30/45/60 FPS target, Crisp/Soft pixel filtering, Day/Night tint toggle, and Damage Popup toggle.',
  },
  {
    requirement: '8-Bit Procedural Music & SFX',
    modulePath: 'systems/AudioManager.kt',
    details: 'Synthesizes unsigned 8-bit PCM SFX + ambient chiptune background loop (< 9 KB RAM) with separate Music/SFX sliders.',
  },
  {
    requirement: 'Village, Woods, NPC & Quests',
    modulePath: 'world/WorldManager.kt · entities/NPC.kt · systems/QuestManager.kt',
    details: 'Oakhollow Village hub connected to Whispering Woods with Guard Alden patrolling and offering "Trouble in the Forest".',
  },
  {
    requirement: 'Real-Time Combat, AI & Day/Night',
    modulePath: 'entities/Enemy.kt · systems/CombatSystem.kt · systems/TimeManager.kt',
    details: 'Pooled Slimes & Wolves with obstacle-sliding FSM, pairwise separation, and shader-free globalBrightness cycle.',
  },
  {
    requirement: 'Landscape Inventory Grid XML & Saves',
    modulePath: 'systems/InventoryManager.kt · res/layout/layout_inventory_grid.xml',
    details: 'Compact scroll-safe 4x4 GridLayout + gear panel synced with atomic SaveManager JSON persistence.',
  },
  {
    requirement: 'Signed APK Build Workflow',
    modulePath: '.github/workflows/build-apk.yml · keystore/generate-keystore.sh',
    details: 'Automated Debug + Keystore-signed Release APK workflow skipping unit tests and lint blockers.',
  },
];
