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
    subsystem: 'Offline PCM Audio',
    implementation: 'AudioTrack MODE_STATIC (11,025 Hz mono)',
    ramEstimate: '~48 KB',
    optimizationNote: 'Procedural 16-bit PCM SFX baked once; zero MP3/OGG asset bloat inside APK.',
  },
  {
    subsystem: 'Engine & UI Dependencies',
    implementation: 'Pure android.app.Activity + SurfaceView',
    ramEstimate: '0 KB third-party',
    optimizationNote: 'No AppCompat, Compose, WebView, Room, Firebase, or Google Maps SDK overhead.',
  },
];

export const MILESTONE_ITEMS: MilestoneItem[] = [
  {
    requirement: 'Village & Surrounding Forest',
    modulePath: 'world/WorldManager.kt',
    details: 'Oakhollow Village safe hub (houses, fences, lanterns, well, signpost) connected to Whispering Woods (stream, bridge, healing shrine, chest).',
  },
  {
    requirement: 'Player Movement, Sprint & Camera',
    modulePath: 'entities/Player.kt · core/GameManager.kt',
    details: '8-way movement, stamina-draining run toggle, axis-separated sliding collision, smooth bounded camera.',
  },
  {
    requirement: 'NPC & Quest System',
    modulePath: 'entities/NPC.kt · systems/QuestManager.kt',
    details: 'Guard Alden patrols the north gate by day, stands lantern watch at night, and offers "Trouble in the Forest" (5 slimes -> 100 XP, 50G, Leather Armor).',
  },
  {
    requirement: 'Real-Time Combat & Enemy AI',
    modulePath: 'entities/Enemy.kt · systems/CombatSystem.kt',
    details: 'Pooled Forest Slimes & Timber Wolves with Idle/Patrol/Chase/Windup/Attack/Return/Dead FSM, obstacle wall-slide steering, pairwise separation, and nocturnal aggression.',
  },
  {
    requirement: 'Shader-Free Day/Night Cycle',
    modulePath: 'systems/TimeManager.kt',
    details: 'Computes globalBrightness (0.36..1.0) and a flat ARGB tint overlay across Dawn, Day, Dusk, and Night with zero GPU shader cost.',
  },
  {
    requirement: 'Inventory, Weapon & Potion',
    modulePath: 'systems/ItemManager.kt · systems/InventoryManager.kt',
    details: '16-slot inventory + 4 equipment slots supporting Iron Sword (+5 ATK), Healing Potion (+35 HP), Herbal Bread, Slime Gel, and Leather Armor.',
  },
  {
    requirement: 'Offline Save / Load & Touch Controls',
    modulePath: 'systems/SaveManager.kt · ui/TouchControls.kt',
    details: 'Atomic JSON saves to internal filesDir (New Game, Continue, Save, Load) plus virtual joystick and scalable/translucent thumb buttons.',
  },
];
