package com.oakhollow.rpg.graphics

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect

/**
 * Single 256x256 texture atlas (~262 KB RAM total) packing 256 16x16 sprites:
 * - Overworld & Interior Terrain (Grass, Forest, Desert, Swamp, Snow, Beach, Water/Deep Water, Wood/Stone Floors)
 * - 3D-ready World Props, Doors, Gathering Veins, Boats, Crafting Stations & Interior Furniture
 * - Player Walk & Weapon Attack frames
 * - 12+ Enemy Archetypes + Bosses + Wildlife + Mounts
 * - 40+ Weapon, Armor, Material, Fish, Tool, and Consumable Icons
 * - Projectiles (Arrow, Fireball, Ice Bolt, Lightning)
 */
class SpriteAtlas {

    companion object {
        // Row 0: Terrain (0..15)
        const val TILE_GRASS_A = 0
        const val TILE_GRASS_B = 1
        const val TILE_DIRT = 2
        const val TILE_COBBLE = 3
        const val TILE_FOREST_FLOOR = 4
        const val TILE_WATER = 5
        const val TILE_WOOD = 6
        const val TILE_STONE_CLIFF = 7
        const val TILE_WHEAT = 8
        const val TILE_FARM_SOIL = 9
        const val TILE_CAVE_FLOOR = 10
        const val TILE_RUIN_FLOOR = 11
        const val TILE_WATER_ALT = 12
        const val TILE_DEEP_WATER = 13
        const val TILE_SAND_BEACH = 14
        const val TILE_SNOW = 15

        // Row 1: World Props & Structures (16..31)
        const val PROP_OAK_TREE = 16
        const val PROP_PINE_TREE = 17
        const val PROP_BUSH = 18
        const val PROP_ROCK = 19
        const val PROP_FENCE = 20
        const val PROP_HOUSE_WALL = 21
        const val PROP_HOUSE_ROOF = 22
        const val PROP_HOUSE_DOOR = 23
        const val PROP_LANTERN = 24
        const val PROP_WELL = 25
        const val PROP_SIGN = 26
        const val PROP_CHEST_CLOSED = 27
        const val PROP_CHEST_OPEN = 28
        const val PROP_SHRINE = 29
        const val PROP_RUIN_PILLAR = 30
        const val PROP_CAMPFIRE_0 = 31

        // Row 2: Player Walk + Attack frames (32..47)
        const val PLAYER_DOWN_0 = 32
        const val PLAYER_DOWN_1 = 33
        const val PLAYER_DOWN_2 = 34
        const val PLAYER_UP_0 = 35
        const val PLAYER_UP_1 = 36
        const val PLAYER_UP_2 = 37
        const val PLAYER_RIGHT_0 = 38
        const val PLAYER_RIGHT_1 = 39
        const val PLAYER_RIGHT_2 = 40
        const val PLAYER_LEFT_0 = 41
        const val PLAYER_LEFT_1 = 42
        const val PLAYER_LEFT_2 = 43
        const val PLAYER_ATK_DOWN = 44
        const val PLAYER_ATK_UP = 45
        const val PLAYER_ATK_RIGHT = 46
        const val PLAYER_ATK_LEFT = 47

        // Row 3: Classic Enemies & Loot (48..63)
        const val ENEMY_SLIME_0 = 48
        const val ENEMY_SLIME_1 = 49
        const val ENEMY_SLIME_HIT = 50
        const val ENEMY_WOLF_0 = 51
        const val ENEMY_WOLF_1 = 52
        const val ENEMY_WOLF_HIT = 53
        const val ENEMY_GOBLIN_0 = 54
        const val ENEMY_GOBLIN_1 = 55
        const val ENEMY_GOBLIN_HIT = 56
        const val ENEMY_SKELETON_0 = 57
        const val ENEMY_SKELETON_1 = 58
        const val ENEMY_SKELETON_HIT = 59
        const val ENEMY_BANDIT_0 = 60
        const val ENEMY_BANDIT_1 = 61
        const val ENEMY_BANDIT_HIT = 62
        const val LOOT_POUCH = 63

        // Row 4: Original Item Icons (64..79)
        const val ICON_IRON_SWORD = 64
        const val ICON_WOOD_STICK = 65
        const val ICON_POTION = 66
        const val ICON_SLIME_GEL = 67
        const val ICON_BREAD = 68
        const val ICON_LEATHER_ARMOR = 69
        const val ICON_IRON_HELM = 70
        const val ICON_CHARM_RING = 71
        const val ICON_CLEAVER = 72
        const val ICON_RUNED_BLADE = 73
        const val ICON_CHAINMAIL = 74
        const val ICON_ELIXIR = 75
        const val ICON_VENISON = 76
        const val ICON_WOLF_PELT = 77
        const val ICON_RELIC = 78
        const val ICON_AMULET = 79

        // Row 5: NPCs & Town Props (80..95)
        const val NPC_GUARD_0 = 80
        const val NPC_GUARD_1 = 81
        const val NPC_MERCHANT_0 = 82
        const val NPC_MERCHANT_1 = 83
        const val NPC_BLACKSMITH_0 = 84
        const val NPC_BLACKSMITH_1 = 85
        const val NPC_HEALER_0 = 86
        const val NPC_HEALER_1 = 87
        const val NPC_FARMER_0 = 88
        const val NPC_FARMER_1 = 89
        const val NPC_ELDER_0 = 90
        const val NPC_ELDER_1 = 91
        const val PROP_TENT = 92
        const val PROP_ANVIL = 93
        const val PROP_SCARECROW = 94
        const val PROP_CAVE_ARCH = 95

        // Row 6: Wildlife & Extra Props (96..111)
        const val ANIMAL_DEER_0 = 96
        const val ANIMAL_DEER_1 = 97
        const val ANIMAL_RABBIT_0 = 98
        const val ANIMAL_RABBIT_1 = 99
        const val ANIMAL_BOAR_0 = 100
        const val ANIMAL_BOAR_1 = 101
        const val ANIMAL_BIRD_0 = 102
        const val ANIMAL_BIRD_1 = 103
        const val PROP_ORE_CRYSTAL = 104
        const val PROP_BARREL = 105
        const val PROP_CAMPFIRE_1 = 106
        const val PROP_STALL = 107
        const val TILE_SWAMP = 108
        const val TILE_WOOD_FLOOR = 109
        const val TILE_STONE_FLOOR = 110
        const val TILE_FISHING_SPOT = 111

        // Row 7: Gathering, Boats, Interiors & Crafting Stations (112..127)
        const val PROP_BOAT = 112
        const val PROP_IRON_VEIN = 113
        const val PROP_COPPER_VEIN = 114
        const val PROP_HERB_PLANT = 115
        const val PROP_MUSHROOM = 116
        const val PROP_BED = 117
        const val PROP_TABLE = 118
        const val PROP_BOOKSHELF = 119
        const val PROP_CAULDRON = 120
        const val PROP_DOOR_EXIT = 121
        const val PROP_STATUE = 122
        const val PROP_CASTLE_WALL = 123
        const val PROP_BOSS_ALTAR = 124
        const val PROP_WEAPON_RACK = 125
        const val PROP_WATERFALL = 126
        const val PROP_CACTUS = 127

        // Row 8: Expanded Enemies & Bosses (128..143)
        const val ENEMY_ORC_0 = 128
        const val ENEMY_ORC_1 = 129
        const val ENEMY_ORC_HIT = 130
        const val ENEMY_SPIDER_0 = 131
        const val ENEMY_SPIDER_1 = 132
        const val ENEMY_SPIDER_HIT = 133
        const val ENEMY_DARK_KNIGHT_0 = 134
        const val ENEMY_DARK_KNIGHT_1 = 135
        const val ENEMY_DARK_KNIGHT_HIT = 136
        const val ENEMY_WITCH_0 = 137
        const val ENEMY_WITCH_1 = 138
        const val ENEMY_WITCH_HIT = 139
        const val BOSS_GUARDIAN_0 = 140
        const val BOSS_GUARDIAN_1 = 141
        const val BOSS_GUARDIAN_HIT = 142
        const val BOSS_TROLL_0 = 143

        // Row 9: Boss Alt + More Wildlife, Mounts & NPCs (144..159)
        const val BOSS_TROLL_1 = 144
        const val BOSS_TROLL_HIT = 145
        const val ANIMAL_FOX_0 = 146
        const val ANIMAL_FOX_1 = 147
        const val ANIMAL_HORSE_0 = 148
        const val ANIMAL_HORSE_1 = 149
        const val ANIMAL_BEAR_0 = 150
        const val ANIMAL_BEAR_1 = 151
        const val ANIMAL_FISH_0 = 152
        const val ANIMAL_FISH_1 = 153
        const val NPC_INNKEEPER_0 = 154
        const val NPC_INNKEEPER_1 = 155
        const val NPC_FISHERMAN_0 = 156
        const val NPC_FISHERMAN_1 = 157
        const val NPC_MAGE_0 = 158
        const val NPC_MAGE_1 = 159

        // Row 10: Expanded Equipment, Materials, Tools & Fish Icons (160..175)
        const val ICON_DAGGER = 160
        const val ICON_BATTLE_AXE = 161
        const val ICON_WAR_HAMMER = 162
        const val ICON_SPEAR = 163
        const val ICON_BOW = 164
        const val ICON_FIRE_STAFF = 165
        const val ICON_ICE_STAFF = 166
        const val ICON_SHIELD = 167
        const val ICON_BOOTS = 168
        const val ICON_FISHING_ROD = 169
        const val ICON_FISH = 170
        const val ICON_WOOD_LOG = 171
        const val ICON_ORE = 172
        const val ICON_HERB = 173
        const val ICON_MUSHROOM = 174
        const val ICON_ARROWS = 175

        // Row 11: Projectiles & Mount Player Frames (176..183)
        const val PROJ_ARROW = 176
        const val PROJ_FIREBALL = 177
        const val PROJ_ICEBOLT = 178
        const val PROJ_LIGHTNING = 179
        const val PLAYER_MOUNT_RIGHT = 180
        const val PLAYER_MOUNT_LEFT = 181
        const val PLAYER_BOAT_RIGHT = 182
        const val PLAYER_BOAT_LEFT = 183
    }

    val bitmap: Bitmap = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
    private val srcRects: Array<Rect> = Array(256) { index ->
        val col = index % 16
        val row = index / 16
        Rect(col * 16, row * 16, col * 16 + 16, row * 16 + 16)
    }

    init {
        bakeAtlas()
    }

    fun getSourceRect(spriteId: Int): Rect {
        val safe = if (spriteId in srcRects.indices) spriteId else 0
        return srcRects[safe]
    }

    fun release() {
        if (!bitmap.isRecycled) {
            bitmap.recycle()
        }
    }

    private fun bakeAtlas() {
        val canvas = Canvas(bitmap)
        val p = Paint().apply { isAntiAlias = false }

        fun cellX(id: Int) = (id % 16) * 16
        fun cellY(id: Int) = (id / 16) * 16

        fun px(id: Int, x: Int, y: Int, w: Int, h: Int, color: Int) {
            p.color = color
            val bx = cellX(id) + x
            val by = cellY(id) + y
            canvas.drawRect(bx.toFloat(), by.toFloat(), (bx + w).toFloat(), (by + h).toFloat(), p)
        }

        fun fillTile(id: Int, color: Int) = px(id, 0, 0, 16, 16, color)

        // --- Row 0: Terrain ---
        fillTile(TILE_GRASS_A, Color.rgb(66, 100, 56))
        px(TILE_GRASS_A, 2, 3, 2, 1, Color.rgb(55, 84, 46))
        px(TILE_GRASS_A, 10, 6, 2, 1, Color.rgb(82, 118, 69))
        px(TILE_GRASS_A, 5, 12, 2, 1, Color.rgb(55, 84, 46))
        px(TILE_GRASS_A, 12, 13, 1, 2, Color.rgb(82, 118, 69))

        fillTile(TILE_GRASS_B, Color.rgb(63, 95, 53))
        px(TILE_GRASS_B, 4, 4, 2, 2, Color.rgb(82, 118, 68))
        px(TILE_GRASS_B, 11, 9, 2, 1, Color.rgb(220, 198, 114))
        px(TILE_GRASS_B, 3, 11, 1, 2, Color.rgb(208, 186, 108))
        px(TILE_GRASS_B, 9, 3, 2, 1, Color.rgb(52, 80, 44))

        fillTile(TILE_DIRT, Color.rgb(122, 95, 66))
        px(TILE_DIRT, 2, 2, 3, 2, Color.rgb(108, 82, 56))
        px(TILE_DIRT, 10, 5, 2, 2, Color.rgb(138, 109, 78))
        px(TILE_DIRT, 5, 11, 3, 1, Color.rgb(104, 78, 52))
        px(TILE_DIRT, 12, 12, 2, 2, Color.rgb(138, 109, 78))

        fillTile(TILE_COBBLE, Color.rgb(98, 96, 92))
        px(TILE_COBBLE, 1, 1, 6, 6, Color.rgb(118, 116, 110))
        px(TILE_COBBLE, 9, 1, 6, 5, Color.rgb(112, 110, 104))
        px(TILE_COBBLE, 1, 9, 7, 6, Color.rgb(112, 110, 104))
        px(TILE_COBBLE, 10, 8, 5, 7, Color.rgb(120, 118, 112))
        px(TILE_COBBLE, 0, 7, 16, 1, Color.rgb(74, 72, 68))
        px(TILE_COBBLE, 7, 0, 1, 16, Color.rgb(74, 72, 68))

        fillTile(TILE_FOREST_FLOOR, Color.rgb(44, 70, 43))
        px(TILE_FOREST_FLOOR, 3, 2, 2, 1, Color.rgb(34, 54, 34))
        px(TILE_FOREST_FLOOR, 9, 8, 3, 1, Color.rgb(58, 84, 52))
        px(TILE_FOREST_FLOOR, 5, 13, 2, 1, Color.rgb(86, 68, 48))

        fillTile(TILE_WATER, Color.rgb(42, 88, 120))
        px(TILE_WATER, 2, 4, 4, 1, Color.rgb(78, 134, 164))
        px(TILE_WATER, 9, 10, 5, 1, Color.rgb(78, 134, 164))
        px(TILE_WATER, 4, 13, 3, 1, Color.rgb(32, 68, 96))

        fillTile(TILE_WOOD, Color.rgb(114, 78, 48))
        px(TILE_WOOD, 0, 3, 16, 1, Color.rgb(82, 54, 32))
        px(TILE_WOOD, 0, 7, 16, 1, Color.rgb(82, 54, 32))
        px(TILE_WOOD, 0, 11, 16, 1, Color.rgb(82, 54, 32))
        px(TILE_WOOD, 0, 15, 16, 1, Color.rgb(82, 54, 32))

        fillTile(TILE_STONE_CLIFF, Color.rgb(74, 78, 84))
        px(TILE_STONE_CLIFF, 0, 0, 16, 4, Color.rgb(104, 108, 114))
        px(TILE_STONE_CLIFF, 2, 6, 5, 4, Color.rgb(56, 60, 66))
        px(TILE_STONE_CLIFF, 9, 8, 6, 5, Color.rgb(56, 60, 66))

        fillTile(TILE_WHEAT, Color.rgb(164, 134, 58))
        px(TILE_WHEAT, 2, 2, 2, 11, Color.rgb(208, 176, 82))
        px(TILE_WHEAT, 7, 1, 2, 12, Color.rgb(218, 188, 92))
        px(TILE_WHEAT, 12, 3, 2, 10, Color.rgb(194, 160, 72))
        px(TILE_WHEAT, 0, 13, 16, 3, Color.rgb(102, 76, 46))

        fillTile(TILE_FARM_SOIL, Color.rgb(92, 68, 44))
        px(TILE_FARM_SOIL, 0, 3, 16, 2, Color.rgb(74, 54, 34))
        px(TILE_FARM_SOIL, 0, 9, 16, 2, Color.rgb(74, 54, 34))
        px(TILE_FARM_SOIL, 4, 6, 2, 1, Color.rgb(112, 84, 54))

        fillTile(TILE_CAVE_FLOOR, Color.rgb(48, 50, 56))
        px(TILE_CAVE_FLOOR, 3, 3, 4, 3, Color.rgb(38, 40, 46))
        px(TILE_CAVE_FLOOR, 10, 9, 4, 3, Color.rgb(62, 64, 72))
        px(TILE_CAVE_FLOOR, 6, 13, 2, 1, Color.rgb(34, 36, 42))

        fillTile(TILE_RUIN_FLOOR, Color.rgb(76, 84, 78))
        px(TILE_RUIN_FLOOR, 1, 1, 6, 6, Color.rgb(94, 102, 94))
        px(TILE_RUIN_FLOOR, 9, 9, 6, 6, Color.rgb(94, 102, 94))
        px(TILE_RUIN_FLOOR, 8, 2, 5, 5, Color.rgb(64, 78, 66))
        px(TILE_RUIN_FLOOR, 0, 7, 16, 1, Color.rgb(50, 56, 52))

        fillTile(TILE_WATER_ALT, Color.rgb(42, 90, 122))
        px(TILE_WATER_ALT, 6, 3, 5, 1, Color.rgb(92, 148, 178))
        px(TILE_WATER_ALT, 2, 11, 4, 1, Color.rgb(78, 134, 164))
        px(TILE_WATER_ALT, 10, 14, 3, 1, Color.rgb(32, 68, 96))

        fillTile(TILE_DEEP_WATER, Color.rgb(24, 56, 88))
        px(TILE_DEEP_WATER, 3, 5, 5, 1, Color.rgb(46, 92, 128))
        px(TILE_DEEP_WATER, 9, 12, 4, 1, Color.rgb(46, 92, 128))

        fillTile(TILE_SAND_BEACH, Color.rgb(208, 184, 122))
        px(TILE_SAND_BEACH, 2, 4, 3, 1, Color.rgb(186, 160, 102))
        px(TILE_SAND_BEACH, 10, 10, 3, 2, Color.rgb(224, 204, 144))

        fillTile(TILE_SNOW, Color.rgb(218, 228, 236))
        px(TILE_SNOW, 3, 4, 4, 2, Color.rgb(186, 204, 218))
        px(TILE_SNOW, 10, 11, 3, 2, Color.rgb(238, 244, 250))

        // Extra Terrain in Row 6
        fillTile(TILE_SWAMP, Color.rgb(48, 64, 46))
        px(TILE_SWAMP, 2, 3, 5, 3, Color.rgb(38, 56, 48))
        px(TILE_SWAMP, 9, 10, 4, 3, Color.rgb(66, 82, 54))

        fillTile(TILE_WOOD_FLOOR, Color.rgb(104, 70, 42))
        px(TILE_WOOD_FLOOR, 0, 4, 16, 1, Color.rgb(78, 50, 28))
        px(TILE_WOOD_FLOOR, 0, 9, 16, 1, Color.rgb(78, 50, 28))
        px(TILE_WOOD_FLOOR, 0, 14, 16, 1, Color.rgb(78, 50, 28))

        fillTile(TILE_STONE_FLOOR, Color.rgb(64, 68, 74))
        px(TILE_STONE_FLOOR, 1, 1, 6, 6, Color.rgb(78, 82, 90))
        px(TILE_STONE_FLOOR, 9, 9, 6, 6, Color.rgb(78, 82, 90))

        fillTile(TILE_FISHING_SPOT, Color.rgb(42, 94, 126))
        px(TILE_FISHING_SPOT, 4, 5, 8, 6, Color.rgb(92, 166, 198))
        px(TILE_FISHING_SPOT, 6, 7, 4, 2, Color.rgb(210, 236, 248))

        // --- Row 1: Props ---
        px(PROP_OAK_TREE, 6, 11, 4, 5, Color.rgb(84, 54, 32))
        px(PROP_OAK_TREE, 2, 2, 12, 10, Color.rgb(35, 62, 34))
        px(PROP_OAK_TREE, 3, 1, 10, 9, Color.rgb(48, 84, 44))
        px(PROP_OAK_TREE, 4, 2, 6, 5, Color.rgb(66, 108, 56))

        px(PROP_PINE_TREE, 6, 12, 4, 4, Color.rgb(72, 48, 30))
        px(PROP_PINE_TREE, 2, 9, 12, 4, Color.rgb(28, 52, 36))
        px(PROP_PINE_TREE, 3, 5, 10, 5, Color.rgb(36, 68, 44))
        px(PROP_PINE_TREE, 5, 1, 6, 5, Color.rgb(48, 84, 56))

        px(PROP_BUSH, 2, 5, 12, 9, Color.rgb(36, 68, 35))
        px(PROP_BUSH, 3, 4, 10, 8, Color.rgb(54, 92, 48))
        px(PROP_BUSH, 5, 6, 2, 2, Color.rgb(154, 64, 64))

        px(PROP_ROCK, 2, 6, 12, 8, Color.rgb(86, 88, 92))
        px(PROP_ROCK, 4, 4, 8, 4, Color.rgb(108, 112, 116))

        px(PROP_FENCE, 2, 3, 3, 12, Color.rgb(102, 70, 44))
        px(PROP_FENCE, 11, 3, 3, 12, Color.rgb(102, 70, 44))
        px(PROP_FENCE, 0, 6, 16, 2, Color.rgb(122, 86, 54))
        px(PROP_FENCE, 0, 10, 16, 2, Color.rgb(122, 86, 54))

        fillTile(PROP_HOUSE_WALL, Color.rgb(186, 174, 152))
        px(PROP_HOUSE_WALL, 0, 0, 16, 2, Color.rgb(94, 66, 44))
        px(PROP_HOUSE_WALL, 5, 5, 6, 5, Color.rgb(58, 76, 94))

        fillTile(PROP_HOUSE_ROOF, Color.rgb(128, 66, 48))
        px(PROP_HOUSE_ROOF, 0, 4, 16, 2, Color.rgb(104, 52, 36))
        px(PROP_HOUSE_ROOF, 0, 10, 16, 3, Color.rgb(88, 42, 30))

        fillTile(PROP_HOUSE_DOOR, Color.rgb(186, 174, 152))
        px(PROP_HOUSE_DOOR, 3, 2, 10, 14, Color.rgb(82, 52, 32))
        px(PROP_HOUSE_DOOR, 4, 3, 8, 13, Color.rgb(106, 70, 42))
        px(PROP_HOUSE_DOOR, 10, 9, 2, 2, Color.rgb(206, 174, 86))

        px(PROP_LANTERN, 7, 5, 2, 11, Color.rgb(54, 52, 50))
        px(PROP_LANTERN, 5, 2, 6, 4, Color.rgb(72, 68, 64))
        px(PROP_LANTERN, 6, 3, 4, 2, Color.rgb(245, 198, 92))

        px(PROP_WELL, 2, 6, 12, 9, Color.rgb(110, 110, 108))
        px(PROP_WELL, 4, 7, 8, 4, Color.rgb(46, 94, 124))
        px(PROP_WELL, 1, 0, 14, 3, Color.rgb(124, 68, 46))

        px(PROP_SIGN, 7, 8, 2, 8, Color.rgb(88, 60, 36))
        px(PROP_SIGN, 2, 3, 12, 6, Color.rgb(138, 98, 58))

        px(PROP_CHEST_CLOSED, 2, 5, 12, 9, Color.rgb(112, 72, 38))
        px(PROP_CHEST_CLOSED, 7, 7, 2, 3, Color.rgb(212, 180, 74))

        px(PROP_CHEST_OPEN, 2, 3, 12, 11, Color.rgb(92, 58, 30))
        px(PROP_CHEST_OPEN, 3, 6, 10, 4, Color.rgb(40, 28, 18))

        px(PROP_SHRINE, 3, 4, 10, 11, Color.rgb(118, 124, 120))
        px(PROP_SHRINE, 6, 6, 4, 4, Color.rgb(74, 198, 168))

        px(PROP_RUIN_PILLAR, 4, 2, 8, 13, Color.rgb(106, 112, 106))
        px(PROP_RUIN_PILLAR, 3, 1, 10, 3, Color.rgb(128, 134, 126))

        px(PROP_CAMPFIRE_0, 3, 11, 10, 3, Color.rgb(94, 62, 36))
        px(PROP_CAMPFIRE_0, 5, 5, 6, 6, Color.rgb(232, 116, 38))
        px(PROP_CAMPFIRE_0, 6, 3, 4, 5, Color.rgb(248, 204, 78))

        px(PROP_CAMPFIRE_1, 3, 11, 10, 3, Color.rgb(94, 62, 36))
        px(PROP_CAMPFIRE_1, 4, 6, 7, 5, Color.rgb(228, 104, 34))
        px(PROP_CAMPFIRE_1, 7, 2, 3, 6, Color.rgb(254, 218, 92))

        // --- Row 2: Player Walk + Attack ---
        fun drawHero(id: Int, dir: Int, step: Int, attacking: Boolean) {
            val cloak = Color.rgb(46, 98, 72)
            val tunic = Color.rgb(154, 118, 74)
            val skin = Color.rgb(220, 180, 144)
            val hair = Color.rgb(66, 46, 34)
            val boots = Color.rgb(54, 38, 28)

            px(id, 4, 14, 8, 2, Color.argb(90, 0, 0, 0))
            px(id, 5, if (step == 1) 12 else 13, 2, 2, boots)
            px(id, 9, if (step == 2) 12 else 13, 2, 2, boots)

            val leanX = if (attacking && dir == 2) 1 else if (attacking && dir == 3) -1 else 0
            px(id, 4 + leanX, 6, 8, 7, cloak)
            px(id, 5 + leanX, 7, 6, 5, tunic)
            px(id, 5 + leanX, 2, 6, 5, skin)
            px(id, 4 + leanX, 1, 8, 2, hair)
            if (dir == 0) {
                px(id, 6 + leanX, 4, 1, 1, Color.rgb(34, 34, 42))
                px(id, 9 + leanX, 4, 1, 1, Color.rgb(34, 34, 42))
            } else if (dir == 1) {
                px(id, 5 + leanX, 2, 6, 4, hair)
            } else if (dir == 2) {
                px(id, 5 + leanX, 2, 3, 4, hair)
                px(id, 9 + leanX, 4, 1, 1, Color.rgb(34, 34, 42))
            } else {
                px(id, 8 + leanX, 2, 3, 4, hair)
                px(id, 6 + leanX, 4, 1, 1, Color.rgb(34, 34, 42))
            }

            if (attacking) {
                val blade = Color.rgb(220, 232, 244)
                val hilt = Color.rgb(206, 168, 74)
                when (dir) {
                    0 -> { px(id, 7, 11, 2, 2, hilt); px(id, 7, 13, 2, 3, blade) }
                    1 -> { px(id, 7, 2, 2, 2, hilt); px(id, 7, 0, 2, 2, blade) }
                    2 -> { px(id, 11, 8, 2, 2, hilt); px(id, 13, 8, 3, 2, blade) }
                    else -> { px(id, 3, 8, 2, 2, hilt); px(id, 0, 8, 3, 2, blade) }
                }
            }
        }
        drawHero(PLAYER_DOWN_0, 0, 0, false); drawHero(PLAYER_DOWN_1, 0, 1, false); drawHero(PLAYER_DOWN_2, 0, 2, false)
        drawHero(PLAYER_UP_0, 1, 0, false); drawHero(PLAYER_UP_1, 1, 1, false); drawHero(PLAYER_UP_2, 1, 2, false)
        drawHero(PLAYER_RIGHT_0, 2, 0, false); drawHero(PLAYER_RIGHT_1, 2, 1, false); drawHero(PLAYER_RIGHT_2, 2, 2, false)
        drawHero(PLAYER_LEFT_0, 3, 0, false); drawHero(PLAYER_LEFT_1, 3, 1, false); drawHero(PLAYER_LEFT_2, 3, 2, false)
        drawHero(PLAYER_ATK_DOWN, 0, 1, true); drawHero(PLAYER_ATK_UP, 1, 1, true)
        drawHero(PLAYER_ATK_RIGHT, 2, 1, true); drawHero(PLAYER_ATK_LEFT, 3, 1, true)

        // --- Row 3 & Row 8/9: Enemies + Bosses ---
        fun drawHumanoidEnemy(id: Int, step: Boolean, hit: Boolean, bodyCol: Int, skinCol: Int, helmCol: Int, wpnCol: Int) {
            val b = if (hit) Color.rgb(242, 110, 96) else bodyCol
            val s = if (hit) Color.rgb(252, 178, 166) else skinCol
            px(id, 4, 14, 8, 2, Color.argb(80, 0, 0, 0))
            px(id, 5, if (step) 12 else 13, 2, 2, Color.rgb(44, 38, 38))
            px(id, 9, if (step) 13 else 12, 2, 2, Color.rgb(44, 38, 38))
            px(id, 4, 6, 8, 7, b)
            px(id, 5, 2, 6, 4, s)
            px(id, 4, 1, 8, 2, helmCol)
            px(id, 6, 4, 1, 1, Color.rgb(236, 74, 54))
            px(id, 9, 4, 1, 1, Color.rgb(236, 74, 54))
            px(id, 12, 5, 3, 5, wpnCol)
        }

        fun drawSlime(id: Int, squish: Boolean, hit: Boolean) {
            val base = if (hit) Color.rgb(235, 110, 95) else Color.rgb(74, 146, 84)
            val hi = if (hit) Color.rgb(255, 180, 170) else Color.rgb(118, 188, 112)
            px(id, 3, 13, 10, 2, Color.argb(80, 0, 0, 0))
            if (squish) {
                px(id, 2, 8, 12, 6, base); px(id, 4, 8, 4, 2, hi)
                px(id, 5, 10, 2, 2, Color.rgb(24, 34, 24)); px(id, 9, 10, 2, 2, Color.rgb(24, 34, 24))
            } else {
                px(id, 3, 6, 10, 8, base); px(id, 5, 6, 3, 2, hi)
                px(id, 5, 9, 2, 2, Color.rgb(24, 34, 24)); px(id, 9, 9, 2, 2, Color.rgb(24, 34, 24))
            }
        }
        drawSlime(ENEMY_SLIME_0, false, false); drawSlime(ENEMY_SLIME_1, true, false); drawSlime(ENEMY_SLIME_HIT, false, true)

        fun drawQuadruped(id: Int, stride: Boolean, hit: Boolean, furCol: Int, eyeCol: Int) {
            val fur = if (hit) Color.rgb(238, 118, 102) else furCol
            px(id, 3, 13, 10, 2, Color.argb(80, 0, 0, 0))
            val lo = if (stride) 1 else 0
            px(id, 4 + lo, 11, 2, 3, fur); px(id, 10 - lo, 11, 2, 3, fur)
            px(id, 3, 7, 9, 5, fur); px(id, 9, 4, 5, 5, fur)
            px(id, 12, 6, 2, 2, eyeCol)
        }
        drawQuadruped(ENEMY_WOLF_0, false, false, Color.rgb(104, 108, 118), Color.rgb(220, 198, 92))
        drawQuadruped(ENEMY_WOLF_1, true, false, Color.rgb(104, 108, 118), Color.rgb(220, 198, 92))
        drawQuadruped(ENEMY_WOLF_HIT, false, true, Color.rgb(104, 108, 118), Color.rgb(220, 198, 92))

        drawHumanoidEnemy(ENEMY_GOBLIN_0, false, false, Color.rgb(108, 72, 42), Color.rgb(92, 142, 66), Color.rgb(74, 118, 52), Color.rgb(192, 200, 208))
        drawHumanoidEnemy(ENEMY_GOBLIN_1, true, false, Color.rgb(108, 72, 42), Color.rgb(92, 142, 66), Color.rgb(74, 118, 52), Color.rgb(192, 200, 208))
        drawHumanoidEnemy(ENEMY_GOBLIN_HIT, false, true, Color.rgb(108, 72, 42), Color.rgb(92, 142, 66), Color.rgb(74, 118, 52), Color.rgb(192, 200, 208))

        drawHumanoidEnemy(ENEMY_SKELETON_0, false, false, Color.rgb(52, 54, 60), Color.rgb(220, 218, 204), Color.rgb(200, 198, 184), Color.rgb(186, 196, 206))
        drawHumanoidEnemy(ENEMY_SKELETON_1, true, false, Color.rgb(52, 54, 60), Color.rgb(220, 218, 204), Color.rgb(200, 198, 184), Color.rgb(186, 196, 206))
        drawHumanoidEnemy(ENEMY_SKELETON_HIT, false, true, Color.rgb(52, 54, 60), Color.rgb(220, 218, 204), Color.rgb(200, 198, 184), Color.rgb(186, 196, 206))

        drawHumanoidEnemy(ENEMY_BANDIT_0, false, false, Color.rgb(132, 46, 48), Color.rgb(210, 170, 136), Color.rgb(52, 44, 46), Color.rgb(198, 206, 214))
        drawHumanoidEnemy(ENEMY_BANDIT_1, true, false, Color.rgb(132, 46, 48), Color.rgb(210, 170, 136), Color.rgb(52, 44, 46), Color.rgb(198, 206, 214))
        drawHumanoidEnemy(ENEMY_BANDIT_HIT, false, true, Color.rgb(132, 46, 48), Color.rgb(210, 170, 136), Color.rgb(52, 44, 46), Color.rgb(198, 206, 214))

        drawHumanoidEnemy(ENEMY_ORC_0, false, false, Color.rgb(78, 62, 48), Color.rgb(72, 116, 56), Color.rgb(88, 92, 98), Color.rgb(168, 176, 184))
        drawHumanoidEnemy(ENEMY_ORC_1, true, false, Color.rgb(78, 62, 48), Color.rgb(72, 116, 56), Color.rgb(88, 92, 98), Color.rgb(168, 176, 184))
        drawHumanoidEnemy(ENEMY_ORC_HIT, false, true, Color.rgb(78, 62, 48), Color.rgb(72, 116, 56), Color.rgb(88, 92, 98), Color.rgb(168, 176, 184))

        fun drawSpider(id: Int, step: Boolean, hit: Boolean) {
            val c = if (hit) Color.rgb(238, 110, 96) else Color.rgb(44, 38, 52)
            px(id, 4, 7, 8, 6, c)
            val s = if (step) 1 else 0
            px(id, 1, 6 + s, 3, 2, c); px(id, 12, 6 + s, 3, 2, c)
            px(id, 1, 10 - s, 3, 2, c); px(id, 12, 10 - s, 3, 2, c)
            px(id, 6, 8, 1, 1, Color.rgb(232, 54, 54)); px(id, 9, 8, 1, 1, Color.rgb(232, 54, 54))
        }
        drawSpider(ENEMY_SPIDER_0, false, false); drawSpider(ENEMY_SPIDER_1, true, false); drawSpider(ENEMY_SPIDER_HIT, false, true)

        drawHumanoidEnemy(ENEMY_DARK_KNIGHT_0, false, false, Color.rgb(38, 38, 48), Color.rgb(86, 86, 98), Color.rgb(58, 42, 76), Color.rgb(176, 82, 214))
        drawHumanoidEnemy(ENEMY_DARK_KNIGHT_1, true, false, Color.rgb(38, 38, 48), Color.rgb(86, 86, 98), Color.rgb(58, 42, 76), Color.rgb(176, 82, 214))
        drawHumanoidEnemy(ENEMY_DARK_KNIGHT_HIT, false, true, Color.rgb(38, 38, 48), Color.rgb(86, 86, 98), Color.rgb(58, 42, 76), Color.rgb(176, 82, 214))

        drawHumanoidEnemy(ENEMY_WITCH_0, false, false, Color.rgb(74, 42, 92), Color.rgb(168, 186, 152), Color.rgb(48, 28, 66), Color.rgb(112, 224, 146))
        drawHumanoidEnemy(ENEMY_WITCH_1, true, false, Color.rgb(74, 42, 92), Color.rgb(168, 186, 152), Color.rgb(48, 28, 66), Color.rgb(112, 224, 146))
        drawHumanoidEnemy(ENEMY_WITCH_HIT, false, true, Color.rgb(74, 42, 92), Color.rgb(168, 186, 152), Color.rgb(48, 28, 66), Color.rgb(112, 224, 146))

        // Bosses (Forest Root-Guardian & Cave Troll Warlord)
        fun drawBossGuardian(id: Int, step: Boolean, hit: Boolean) {
            val bark = if (hit) Color.rgb(242, 118, 96) else Color.rgb(82, 54, 34)
            val leaf = if (hit) Color.rgb(252, 188, 140) else Color.rgb(58, 118, 62)
            px(id, 2, 13, 12, 3, Color.argb(95, 0, 0, 0))
            px(id, 3, if (step) 9 else 10, 4, 5, bark)
            px(id, 9, if (step) 10 else 9, 4, 5, bark)
            px(id, 2, 4, 12, 7, bark)
            px(id, 1, 1, 14, 5, leaf)
            px(id, 5, 5, 2, 2, Color.rgb(108, 246, 186))
            px(id, 9, 5, 2, 2, Color.rgb(108, 246, 186))
        }
        drawBossGuardian(BOSS_GUARDIAN_0, false, false); drawBossGuardian(BOSS_GUARDIAN_1, true, false); drawBossGuardian(BOSS_GUARDIAN_HIT, false, true)

        fun drawBossTroll(id: Int, step: Boolean, hit: Boolean) {
            val hide = if (hit) Color.rgb(242, 118, 96) else Color.rgb(94, 108, 98)
            val armor = if (hit) Color.rgb(198, 72, 62) else Color.rgb(74, 58, 48)
            px(id, 2, 13, 12, 3, Color.argb(95, 0, 0, 0))
            px(id, 3, if (step) 10 else 11, 4, 4, hide)
            px(id, 9, if (step) 11 else 10, 4, 4, hide)
            px(id, 2, 4, 12, 8, armor)
            px(id, 4, 1, 8, 5, hide)
            px(id, 5, 3, 2, 1, Color.rgb(248, 86, 54))
            px(id, 9, 3, 2, 1, Color.rgb(248, 86, 54))
            px(id, 13, 3, 3, 8, Color.rgb(138, 146, 154))
        }
        drawBossTroll(BOSS_TROLL_0, false, false); drawBossTroll(BOSS_TROLL_1, true, false); drawBossTroll(BOSS_TROLL_HIT, false, true)

        px(LOOT_POUCH, 4, 6, 8, 8, Color.rgb(132, 92, 52))
        px(LOOT_POUCH, 6, 4, 4, 3, Color.rgb(156, 112, 66))
        px(LOOT_POUCH, 5, 6, 6, 1, Color.rgb(210, 176, 82))

        // --- Row 4 & Row 10: Item Icons ---
        px(ICON_IRON_SWORD, 10, 2, 3, 3, Color.rgb(206, 214, 222))
        px(ICON_IRON_SWORD, 7, 5, 4, 4, Color.rgb(186, 196, 206))
        px(ICON_IRON_SWORD, 4, 8, 5, 2, Color.rgb(194, 152, 68))
        px(ICON_IRON_SWORD, 3, 10, 3, 3, Color.rgb(104, 68, 40))

        px(ICON_WOOD_STICK, 4, 10, 3, 3, Color.rgb(112, 76, 44))
        px(ICON_WOOD_STICK, 7, 7, 3, 3, Color.rgb(126, 86, 52))
        px(ICON_WOOD_STICK, 10, 4, 3, 3, Color.rgb(96, 64, 38))

        px(ICON_POTION, 6, 2, 4, 3, Color.rgb(164, 122, 78))
        px(ICON_POTION, 4, 6, 8, 8, Color.rgb(184, 52, 62))
        px(ICON_POTION, 5, 7, 3, 4, Color.rgb(228, 106, 114))

        px(ICON_SLIME_GEL, 4, 6, 8, 7, Color.rgb(74, 152, 86))
        px(ICON_SLIME_GEL, 5, 7, 3, 3, Color.rgb(138, 208, 134))

        px(ICON_BREAD, 3, 6, 10, 6, Color.rgb(182, 132, 74))
        px(ICON_BREAD, 4, 5, 8, 4, Color.rgb(208, 158, 92))

        px(ICON_LEATHER_ARMOR, 3, 3, 10, 10, Color.rgb(128, 82, 48))
        px(ICON_LEATHER_ARMOR, 4, 8, 8, 2, Color.rgb(168, 132, 72))

        px(ICON_IRON_HELM, 4, 3, 8, 9, Color.rgb(146, 154, 164))
        px(ICON_IRON_HELM, 6, 7, 4, 5, Color.rgb(42, 46, 52))

        px(ICON_CHARM_RING, 4, 5, 8, 8, Color.rgb(208, 174, 72))
        px(ICON_CHARM_RING, 6, 7, 4, 4, Color.rgb(34, 34, 42))
        px(ICON_CHARM_RING, 7, 3, 2, 3, Color.rgb(86, 176, 148))

        px(ICON_CLEAVER, 7, 2, 6, 6, Color.rgb(186, 194, 202))
        px(ICON_CLEAVER, 4, 8, 4, 5, Color.rgb(102, 68, 38))

        px(ICON_RUNED_BLADE, 10, 2, 3, 3, Color.rgb(122, 224, 232))
        px(ICON_RUNED_BLADE, 6, 5, 5, 4, Color.rgb(166, 238, 244))
        px(ICON_RUNED_BLADE, 4, 8, 5, 2, Color.rgb(220, 184, 84))

        px(ICON_CHAINMAIL, 3, 3, 10, 10, Color.rgb(138, 146, 158))
        px(ICON_CHAINMAIL, 5, 6, 6, 6, Color.rgb(174, 182, 194))

        px(ICON_ELIXIR, 6, 2, 4, 3, Color.rgb(204, 168, 72))
        px(ICON_ELIXIR, 4, 5, 8, 9, Color.rgb(74, 176, 212))

        px(ICON_VENISON, 3, 5, 9, 7, Color.rgb(158, 68, 54))
        px(ICON_VENISON, 11, 7, 3, 3, Color.rgb(232, 224, 208))

        px(ICON_WOLF_PELT, 3, 4, 10, 8, Color.rgb(112, 116, 126))
        px(ICON_WOLF_PELT, 5, 6, 6, 4, Color.rgb(148, 152, 162))

        px(ICON_RELIC, 6, 2, 4, 12, Color.rgb(86, 206, 168))
        px(ICON_RELIC, 4, 5, 8, 6, Color.rgb(142, 238, 204))

        px(ICON_AMULET, 7, 2, 2, 4, Color.rgb(218, 184, 78))
        px(ICON_AMULET, 5, 6, 6, 7, Color.rgb(228, 124, 56))

        // Row 10 Extended Icons
        px(ICON_DAGGER, 8, 4, 4, 4, Color.rgb(198, 208, 218))
        px(ICON_DAGGER, 4, 8, 4, 4, Color.rgb(118, 86, 54))

        px(ICON_BATTLE_AXE, 7, 2, 6, 7, Color.rgb(186, 194, 202))
        px(ICON_BATTLE_AXE, 4, 6, 2, 8, Color.rgb(112, 74, 40))

        px(ICON_WAR_HAMMER, 4, 2, 9, 5, Color.rgb(144, 152, 162))
        px(ICON_WAR_HAMMER, 7, 7, 2, 7, Color.rgb(112, 74, 40))

        px(ICON_SPEAR, 10, 2, 3, 3, Color.rgb(206, 214, 222))
        px(ICON_SPEAR, 3, 4, 8, 9, Color.rgb(118, 82, 46))

        px(ICON_BOW, 4, 2, 5, 12, Color.rgb(148, 98, 52))
        px(ICON_BOW, 9, 3, 1, 10, Color.rgb(220, 214, 198))

        px(ICON_FIRE_STAFF, 6, 4, 2, 10, Color.rgb(116, 76, 42))
        px(ICON_FIRE_STAFF, 5, 1, 5, 4, Color.rgb(246, 114, 48))

        px(ICON_ICE_STAFF, 6, 4, 2, 10, Color.rgb(116, 76, 42))
        px(ICON_ICE_STAFF, 5, 1, 5, 4, Color.rgb(108, 216, 246))

        px(ICON_SHIELD, 3, 3, 10, 10, Color.rgb(146, 154, 164))
        px(ICON_SHIELD, 6, 5, 4, 6, Color.rgb(204, 168, 68))

        px(ICON_BOOTS, 4, 5, 4, 8, Color.rgb(118, 76, 44))
        px(ICON_BOOTS, 8, 5, 4, 8, Color.rgb(118, 76, 44))

        px(ICON_FISHING_ROD, 3, 10, 8, 2, Color.rgb(126, 84, 48))
        px(ICON_FISHING_ROD, 10, 3, 2, 8, Color.rgb(198, 212, 224))

        px(ICON_FISH, 3, 6, 9, 5, Color.rgb(104, 174, 212))
        px(ICON_FISH, 11, 5, 3, 7, Color.rgb(78, 136, 174))

        px(ICON_WOOD_LOG, 3, 6, 10, 5, Color.rgb(122, 82, 46))
        px(ICON_WOOD_LOG, 11, 7, 2, 3, Color.rgb(186, 146, 98))

        px(ICON_ORE, 4, 5, 8, 7, Color.rgb(92, 98, 108))
        px(ICON_ORE, 6, 6, 3, 3, Color.rgb(206, 174, 72))

        px(ICON_HERB, 7, 6, 2, 7, Color.rgb(54, 112, 48))
        px(ICON_HERB, 4, 4, 8, 4, Color.rgb(92, 182, 78))

        px(ICON_MUSHROOM, 6, 8, 4, 5, Color.rgb(220, 212, 196))
        px(ICON_MUSHROOM, 3, 4, 10, 5, Color.rgb(186, 68, 74))

        px(ICON_ARROWS, 4, 4, 2, 9, Color.rgb(164, 124, 78))
        px(ICON_ARROWS, 8, 4, 2, 9, Color.rgb(164, 124, 78))
        px(ICON_ARROWS, 12, 4, 2, 9, Color.rgb(164, 124, 78))

        // --- Row 5 & Row 9: NPCs & Camp/Town/Interior Props ---
        fun drawNpcPerson(id: Int, step: Int, robe: Int, trim: Int, hat: Int, toolColor: Int?) {
            px(id, 4, 14, 8, 2, Color.argb(90, 0, 0, 0))
            px(id, 5, if (step == 1) 12 else 13, 2, 2, Color.rgb(48, 42, 38))
            px(id, 9, 13, 2, 2, Color.rgb(48, 42, 38))
            px(id, 4, 6, 8, 7, robe)
            px(id, 5, 7, 6, 4, trim)
            px(id, 5, 3, 6, 4, Color.rgb(214, 174, 138))
            px(id, 4, 1, 8, 3, hat)
            px(id, 6, 4, 1, 1, Color.rgb(34, 34, 42))
            px(id, 9, 4, 1, 1, Color.rgb(34, 34, 42))
            if (toolColor != null) {
                px(id, 13, if (step == 1) 3 else 5, 1, 9, Color.rgb(112, 78, 48))
                px(id, 12, if (step == 1) 2 else 4, 3, 2, toolColor)
            }
        }
        drawNpcPerson(NPC_GUARD_0, 0, Color.rgb(122, 130, 138), Color.rgb(146, 52, 46), Color.rgb(138, 146, 156), Color.rgb(188, 198, 210))
        drawNpcPerson(NPC_GUARD_1, 1, Color.rgb(122, 130, 138), Color.rgb(146, 52, 46), Color.rgb(138, 146, 156), Color.rgb(188, 198, 210))
        drawNpcPerson(NPC_MERCHANT_0, 0, Color.rgb(74, 102, 134), Color.rgb(198, 162, 74), Color.rgb(98, 66, 42), null)
        drawNpcPerson(NPC_MERCHANT_1, 1, Color.rgb(74, 102, 134), Color.rgb(198, 162, 74), Color.rgb(98, 66, 42), null)
        drawNpcPerson(NPC_BLACKSMITH_0, 0, Color.rgb(92, 64, 48), Color.rgb(58, 56, 62), Color.rgb(52, 40, 34), Color.rgb(162, 170, 178))
        drawNpcPerson(NPC_BLACKSMITH_1, 1, Color.rgb(92, 64, 48), Color.rgb(58, 56, 62), Color.rgb(52, 40, 34), Color.rgb(162, 170, 178))
        drawNpcPerson(NPC_HEALER_0, 0, Color.rgb(204, 212, 206), Color.rgb(78, 156, 118), Color.rgb(94, 146, 114), null)
        drawNpcPerson(NPC_HEALER_1, 1, Color.rgb(204, 212, 206), Color.rgb(78, 156, 118), Color.rgb(94, 146, 114), null)
        drawNpcPerson(NPC_FARMER_0, 0, Color.rgb(118, 92, 56), Color.rgb(86, 122, 64), Color.rgb(206, 176, 92), null)
        drawNpcPerson(NPC_FARMER_1, 1, Color.rgb(118, 92, 56), Color.rgb(86, 122, 64), Color.rgb(206, 176, 92), null)
        drawNpcPerson(NPC_ELDER_0, 0, Color.rgb(92, 74, 116), Color.rgb(196, 172, 104), Color.rgb(204, 204, 210), Color.rgb(142, 212, 186))
        drawNpcPerson(NPC_ELDER_1, 1, Color.rgb(92, 74, 116), Color.rgb(196, 172, 104), Color.rgb(204, 204, 210), Color.rgb(142, 212, 186))
        drawNpcPerson(NPC_INNKEEPER_0, 0, Color.rgb(146, 72, 54), Color.rgb(214, 198, 168), Color.rgb(88, 56, 38), null)
        drawNpcPerson(NPC_INNKEEPER_1, 1, Color.rgb(146, 72, 54), Color.rgb(214, 198, 168), Color.rgb(88, 56, 38), null)
        drawNpcPerson(NPC_FISHERMAN_0, 0, Color.rgb(66, 98, 118), Color.rgb(148, 118, 72), Color.rgb(186, 158, 92), Color.rgb(186, 208, 224))
        drawNpcPerson(NPC_FISHERMAN_1, 1, Color.rgb(66, 98, 118), Color.rgb(148, 118, 72), Color.rgb(186, 158, 92), Color.rgb(186, 208, 224))
        drawNpcPerson(NPC_MAGE_0, 0, Color.rgb(54, 62, 134), Color.rgb(196, 168, 72), Color.rgb(66, 76, 158), Color.rgb(112, 218, 248))
        drawNpcPerson(NPC_MAGE_1, 1, Color.rgb(54, 62, 134), Color.rgb(196, 168, 72), Color.rgb(66, 76, 158), Color.rgb(112, 218, 248))

        px(PROP_TENT, 2, 5, 12, 10, Color.rgb(134, 52, 46))
        px(PROP_TENT, 4, 2, 8, 4, Color.rgb(162, 68, 58))
        px(PROP_TENT, 6, 9, 4, 6, Color.rgb(38, 28, 28))

        px(PROP_ANVIL, 3, 7, 10, 4, Color.rgb(74, 78, 84))
        px(PROP_ANVIL, 5, 11, 6, 4, Color.rgb(54, 58, 64))

        px(PROP_SCARECROW, 7, 5, 2, 11, Color.rgb(112, 78, 48))
        px(PROP_SCARECROW, 2, 6, 12, 2, Color.rgb(112, 78, 48))
        px(PROP_SCARECROW, 5, 2, 6, 4, Color.rgb(198, 166, 86))

        px(PROP_CAVE_ARCH, 1, 2, 14, 14, Color.rgb(68, 72, 78))
        px(PROP_CAVE_ARCH, 3, 5, 10, 11, Color.rgb(16, 18, 24))

        // --- Row 6 & Row 7: Wildlife + Boats + Gathering + Interiors ---
        fun drawDeer(id: Int, stride: Boolean) {
            val hide = Color.rgb(164, 108, 58); val dark = Color.rgb(108, 68, 36)
            val off = if (stride) 1 else 0
            px(id, 4 + off, 10, 2, 4, dark); px(id, 10 - off, 10, 2, 4, dark)
            px(id, 3, 6, 9, 5, hide); px(id, 10, 3, 4, 4, hide)
            px(id, 10, 1, 1, 2, Color.rgb(218, 206, 178))
        }
        drawDeer(ANIMAL_DEER_0, false); drawDeer(ANIMAL_DEER_1, true)

        fun drawRabbit(id: Int, hop: Boolean) {
            val fur = Color.rgb(216, 208, 196); val yOff = if (hop) -2 else 0
            px(id, 5, 9 + yOff, 6, 4, fur); px(id, 9, 7 + yOff, 3, 3, fur)
            px(id, 9, 4 + yOff, 1, 3, Color.rgb(230, 188, 188))
        }
        drawRabbit(ANIMAL_RABBIT_0, false); drawRabbit(ANIMAL_RABBIT_1, true)

        drawQuadruped(ANIMAL_BOAR_0, false, false, Color.rgb(92, 66, 52), Color.rgb(232, 224, 202))
        drawQuadruped(ANIMAL_BOAR_1, true, false, Color.rgb(92, 66, 52), Color.rgb(232, 224, 202))

        fun drawBird(id: Int, wingUp: Boolean) {
            px(id, 6, 8, 5, 4, Color.rgb(74, 146, 198))
            px(id, 5, if (wingUp) 5 else 9, 4, 2, Color.rgb(108, 182, 224))
            px(id, 11, 9, 2, 1, Color.rgb(228, 178, 66))
        }
        drawBird(ANIMAL_BIRD_0, false); drawBird(ANIMAL_BIRD_1, true)

        drawQuadruped(ANIMAL_FOX_0, false, false, Color.rgb(202, 102, 42), Color.rgb(236, 232, 220))
        drawQuadruped(ANIMAL_FOX_1, true, false, Color.rgb(202, 102, 42), Color.rgb(236, 232, 220))
        drawQuadruped(ANIMAL_HORSE_0, false, false, Color.rgb(138, 86, 48), Color.rgb(42, 34, 28))
        drawQuadruped(ANIMAL_HORSE_1, true, false, Color.rgb(138, 86, 48), Color.rgb(42, 34, 28))
        drawQuadruped(ANIMAL_BEAR_0, false, false, Color.rgb(86, 56, 38), Color.rgb(232, 92, 82))
        drawQuadruped(ANIMAL_BEAR_1, true, false, Color.rgb(86, 56, 38), Color.rgb(232, 92, 82))

        px(ANIMAL_FISH_0, 4, 7, 8, 4, Color.rgb(92, 174, 218)); px(ANIMAL_FISH_1, 5, 6, 8, 4, Color.rgb(122, 198, 238))

        px(PROP_ORE_CRYSTAL, 4, 5, 8, 9, Color.rgb(66, 72, 82))
        px(PROP_ORE_CRYSTAL, 5, 3, 3, 6, Color.rgb(88, 208, 226))

        px(PROP_BARREL, 4, 4, 8, 11, Color.rgb(126, 84, 46))
        px(PROP_BARREL, 4, 6, 8, 1, Color.rgb(72, 76, 82))

        px(PROP_STALL, 1, 2, 14, 4, Color.rgb(168, 64, 54))
        px(PROP_STALL, 2, 9, 12, 6, Color.rgb(112, 76, 44))

        // Row 7 Gathering & Interior Props
        px(PROP_BOAT, 2, 5, 12, 7, Color.rgb(128, 82, 44))
        px(PROP_BOAT, 4, 6, 8, 5, Color.rgb(92, 58, 32))
        px(PROP_BOAT, 7, 2, 2, 10, Color.rgb(184, 152, 98))

        px(PROP_IRON_VEIN, 3, 5, 10, 9, Color.rgb(84, 88, 94))
        px(PROP_IRON_VEIN, 5, 7, 3, 3, Color.rgb(164, 174, 186))
        px(PROP_IRON_VEIN, 9, 6, 2, 3, Color.rgb(186, 198, 212))

        px(PROP_COPPER_VEIN, 3, 5, 10, 9, Color.rgb(84, 88, 94))
        px(PROP_COPPER_VEIN, 5, 7, 3, 3, Color.rgb(198, 124, 62))
        px(PROP_COPPER_VEIN, 9, 9, 3, 2, Color.rgb(218, 146, 78))

        px(PROP_HERB_PLANT, 4, 6, 8, 8, Color.rgb(54, 122, 56))
        px(PROP_HERB_PLANT, 5, 4, 3, 4, Color.rgb(108, 206, 98))
        px(PROP_HERB_PLANT, 9, 5, 2, 3, Color.rgb(238, 204, 88))

        px(PROP_MUSHROOM, 6, 8, 4, 5, Color.rgb(218, 210, 192))
        px(PROP_MUSHROOM, 3, 4, 10, 5, Color.rgb(174, 58, 86))
        px(PROP_MUSHROOM, 5, 5, 2, 2, Color.rgb(242, 232, 218))

        px(PROP_BED, 2, 3, 12, 11, Color.rgb(104, 68, 40))
        px(PROP_BED, 3, 4, 10, 4, Color.rgb(228, 224, 212))
        px(PROP_BED, 3, 8, 10, 5, Color.rgb(162, 54, 52))

        px(PROP_TABLE, 2, 5, 12, 7, Color.rgb(132, 88, 48))
        px(PROP_TABLE, 4, 12, 2, 3, Color.rgb(92, 60, 32))
        px(PROP_TABLE, 10, 12, 2, 3, Color.rgb(92, 60, 32))

        px(PROP_BOOKSHELF, 1, 1, 14, 14, Color.rgb(102, 66, 36))
        px(PROP_BOOKSHELF, 3, 3, 3, 4, Color.rgb(176, 58, 58))
        px(PROP_BOOKSHELF, 7, 3, 3, 4, Color.rgb(58, 118, 168))
        px(PROP_BOOKSHELF, 11, 3, 2, 4, Color.rgb(198, 166, 66))
        px(PROP_BOOKSHELF, 3, 9, 4, 4, Color.rgb(74, 146, 82))

        px(PROP_CAULDRON, 3, 5, 10, 9, Color.rgb(42, 44, 50))
        px(PROP_CAULDRON, 5, 6, 6, 3, Color.rgb(86, 214, 134))

        fillTile(PROP_DOOR_EXIT, Color.rgb(92, 58, 32))
        px(PROP_DOOR_EXIT, 3, 2, 10, 13, Color.rgb(218, 184, 88))
        px(PROP_DOOR_EXIT, 5, 4, 6, 9, Color.rgb(46, 34, 24))

        px(PROP_STATUE, 4, 2, 8, 13, Color.rgb(138, 144, 148))
        px(PROP_STATUE, 5, 4, 6, 5, Color.rgb(174, 180, 186))

        fillTile(PROP_CASTLE_WALL, Color.rgb(86, 90, 98))
        px(PROP_CASTLE_WALL, 0, 0, 5, 4, Color.rgb(114, 118, 126))
        px(PROP_CASTLE_WALL, 10, 0, 6, 4, Color.rgb(114, 118, 126))

        px(PROP_BOSS_ALTAR, 2, 4, 12, 10, Color.rgb(52, 46, 64))
        px(PROP_BOSS_ALTAR, 5, 5, 6, 5, Color.rgb(192, 62, 92))

        px(PROP_WEAPON_RACK, 2, 4, 12, 10, Color.rgb(98, 66, 38))
        px(PROP_WEAPON_RACK, 4, 2, 2, 9, Color.rgb(194, 204, 214))
        px(PROP_WEAPON_RACK, 10, 2, 2, 9, Color.rgb(214, 178, 74))

        fillTile(PROP_WATERFALL, Color.rgb(64, 136, 176))
        px(PROP_WATERFALL, 3, 0, 3, 16, Color.rgb(168, 224, 246))
        px(PROP_WATERFALL, 10, 0, 3, 16, Color.rgb(168, 224, 246))

        px(PROP_CACTUS, 6, 3, 4, 12, Color.rgb(58, 126, 62))
        px(PROP_CACTUS, 3, 6, 3, 4, Color.rgb(58, 126, 62))
        px(PROP_CACTUS, 10, 5, 3, 4, Color.rgb(58, 126, 62))

        // Row 11 Projectiles & Mounted/Boat Player
        px(PROJ_ARROW, 2, 7, 11, 2, Color.rgb(184, 146, 92))
        px(PROJ_ARROW, 11, 6, 3, 4, Color.rgb(218, 224, 232))
        px(PROJ_FIREBALL, 4, 4, 8, 8, Color.rgb(246, 108, 42))
        px(PROJ_FIREBALL, 6, 6, 4, 4, Color.rgb(254, 218, 92))
        px(PROJ_ICEBOLT, 4, 5, 9, 6, Color.rgb(98, 206, 246))
        px(PROJ_LIGHTNING, 5, 2, 6, 12, Color.rgb(248, 236, 112))

        drawQuadruped(PLAYER_MOUNT_RIGHT, true, false, Color.rgb(142, 86, 46), Color.rgb(42, 34, 28))
        px(PLAYER_MOUNT_RIGHT, 5, 2, 6, 6, Color.rgb(46, 98, 72))
        drawQuadruped(PLAYER_MOUNT_LEFT, false, false, Color.rgb(142, 86, 46), Color.rgb(42, 34, 28))
        px(PLAYER_MOUNT_LEFT, 5, 2, 6, 6, Color.rgb(46, 98, 72))

        px(PLAYER_BOAT_RIGHT, 2, 7, 12, 6, Color.rgb(128, 82, 44))
        px(PLAYER_BOAT_RIGHT, 5, 3, 6, 5, Color.rgb(46, 98, 72))
        px(PLAYER_BOAT_LEFT, 2, 7, 12, 6, Color.rgb(128, 82, 44))
        px(PLAYER_BOAT_LEFT, 5, 3, 6, 5, Color.rgb(46, 98, 72))
    }
}
