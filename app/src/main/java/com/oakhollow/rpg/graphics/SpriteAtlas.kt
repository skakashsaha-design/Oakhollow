package com.oakhollow.rpg.graphics

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect

/**
 * Generates a single compact 256x256 pixel-art texture atlas (~262 KB RAM) at startup.
 * Avoids loading dozens of heavy high-res PNGs while giving a cohesive, mature 16-bit RPG look.
 */
class SpriteAtlas {

    companion object {
        const val TILE_GRASS_A = 0
        const val TILE_GRASS_B = 1
        const val TILE_DIRT = 2
        const val TILE_COBBLE = 3
        const val TILE_FOREST_FLOOR = 4
        const val TILE_WATER = 5
        const val TILE_WOOD = 6
        const val TILE_STONE_CLIFF = 7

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

        const val NPC_GUARD_0 = 48
        const val NPC_GUARD_1 = 49
        const val ENEMY_SLIME_0 = 50
        const val ENEMY_SLIME_1 = 51
        const val ENEMY_SLIME_HIT = 52
        const val LOOT_POUCH = 53
        const val ENEMY_WOLF_0 = 54
        const val ENEMY_WOLF_1 = 55
        const val ENEMY_WOLF_HIT = 56

        const val ICON_IRON_SWORD = 64
        const val ICON_WOOD_STICK = 65
        const val ICON_POTION = 66
        const val ICON_SLIME_GEL = 67
        const val ICON_BREAD = 68
        const val ICON_LEATHER_ARMOR = 69
        const val ICON_IRON_HELM = 70
        const val ICON_CHARM_RING = 71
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
        // Grass A
        fillTile(TILE_GRASS_A, Color.rgb(66, 98, 56))
        px(TILE_GRASS_A, 2, 3, 2, 1, Color.rgb(55, 84, 46))
        px(TILE_GRASS_A, 10, 6, 2, 1, Color.rgb(79, 114, 67))
        px(TILE_GRASS_A, 5, 12, 2, 1, Color.rgb(55, 84, 46))
        px(TILE_GRASS_A, 12, 13, 1, 2, Color.rgb(79, 114, 67))

        // Grass B (wildflowers / moss)
        fillTile(TILE_GRASS_B, Color.rgb(63, 94, 53))
        px(TILE_GRASS_B, 4, 4, 2, 2, Color.rgb(80, 116, 68))
        px(TILE_GRASS_B, 11, 9, 1, 1, Color.rgb(212, 194, 118))
        px(TILE_GRASS_B, 3, 11, 1, 1, Color.rgb(204, 186, 110))
        px(TILE_GRASS_B, 9, 3, 2, 1, Color.rgb(52, 80, 44))

        // Dirt path
        fillTile(TILE_DIRT, Color.rgb(122, 95, 66))
        px(TILE_DIRT, 2, 2, 3, 2, Color.rgb(108, 82, 56))
        px(TILE_DIRT, 10, 5, 2, 2, Color.rgb(138, 109, 78))
        px(TILE_DIRT, 5, 11, 3, 1, Color.rgb(104, 78, 52))
        px(TILE_DIRT, 12, 12, 2, 2, Color.rgb(138, 109, 78))

        // Village Cobblestone
        fillTile(TILE_COBBLE, Color.rgb(98, 96, 92))
        px(TILE_COBBLE, 1, 1, 6, 6, Color.rgb(118, 116, 110))
        px(TILE_COBBLE, 9, 1, 6, 5, Color.rgb(112, 110, 104))
        px(TILE_COBBLE, 1, 9, 7, 6, Color.rgb(112, 110, 104))
        px(TILE_COBBLE, 10, 8, 5, 7, Color.rgb(120, 118, 112))
        px(TILE_COBBLE, 0, 7, 16, 1, Color.rgb(74, 72, 68))
        px(TILE_COBBLE, 7, 0, 1, 16, Color.rgb(74, 72, 68))

        // Forest floor
        fillTile(TILE_FOREST_FLOOR, Color.rgb(44, 68, 43))
        px(TILE_FOREST_FLOOR, 3, 2, 2, 1, Color.rgb(34, 54, 34))
        px(TILE_FOREST_FLOOR, 9, 8, 3, 1, Color.rgb(58, 84, 52))
        px(TILE_FOREST_FLOOR, 5, 13, 2, 1, Color.rgb(86, 68, 48))

        // Water
        fillTile(TILE_WATER, Color.rgb(44, 88, 116))
        px(TILE_WATER, 2, 4, 4, 1, Color.rgb(72, 124, 152))
        px(TILE_WATER, 9, 10, 5, 1, Color.rgb(72, 124, 152))
        px(TILE_WATER, 4, 13, 3, 1, Color.rgb(34, 70, 96))

        // Wood plank
        fillTile(TILE_WOOD, Color.rgb(112, 78, 48))
        px(TILE_WOOD, 0, 3, 16, 1, Color.rgb(82, 54, 32))
        px(TILE_WOOD, 0, 7, 16, 1, Color.rgb(82, 54, 32))
        px(TILE_WOOD, 0, 11, 16, 1, Color.rgb(82, 54, 32))
        px(TILE_WOOD, 0, 15, 16, 1, Color.rgb(82, 54, 32))

        // Stone cliff
        fillTile(TILE_STONE_CLIFF, Color.rgb(78, 80, 84))
        px(TILE_STONE_CLIFF, 0, 0, 16, 4, Color.rgb(98, 100, 106))
        px(TILE_STONE_CLIFF, 2, 6, 5, 4, Color.rgb(62, 64, 68))
        px(TILE_STONE_CLIFF, 9, 8, 6, 5, Color.rgb(62, 64, 68))

        // --- Row 1: Props & Structures ---
        // Oak Tree (transparent outside silhouette)
        px(PROP_OAK_TREE, 6, 11, 4, 5, Color.rgb(84, 54, 32))
        px(PROP_OAK_TREE, 7, 12, 1, 3, Color.rgb(104, 70, 42))
        px(PROP_OAK_TREE, 2, 2, 12, 10, Color.rgb(35, 62, 34))
        px(PROP_OAK_TREE, 3, 1, 10, 9, Color.rgb(48, 84, 44))
        px(PROP_OAK_TREE, 4, 2, 6, 5, Color.rgb(66, 108, 56))

        // Pine Tree
        px(PROP_PINE_TREE, 6, 12, 4, 4, Color.rgb(72, 48, 30))
        px(PROP_PINE_TREE, 2, 9, 12, 4, Color.rgb(28, 52, 36))
        px(PROP_PINE_TREE, 3, 5, 10, 5, Color.rgb(36, 68, 44))
        px(PROP_PINE_TREE, 5, 1, 6, 5, Color.rgb(48, 84, 56))

        // Bush
        px(PROP_BUSH, 2, 5, 12, 9, Color.rgb(36, 68, 35))
        px(PROP_BUSH, 3, 4, 10, 8, Color.rgb(54, 92, 48))
        px(PROP_BUSH, 5, 6, 2, 2, Color.rgb(154, 64, 64))
        px(PROP_BUSH, 10, 8, 2, 2, Color.rgb(154, 64, 64))

        // Rock
        px(PROP_ROCK, 2, 6, 12, 8, Color.rgb(86, 88, 92))
        px(PROP_ROCK, 4, 4, 8, 4, Color.rgb(108, 112, 116))
        px(PROP_ROCK, 3, 11, 10, 3, Color.rgb(62, 64, 68))

        // Fence
        px(PROP_FENCE, 2, 3, 3, 12, Color.rgb(102, 70, 44))
        px(PROP_FENCE, 11, 3, 3, 12, Color.rgb(102, 70, 44))
        px(PROP_FENCE, 0, 6, 16, 2, Color.rgb(122, 86, 54))
        px(PROP_FENCE, 0, 10, 16, 2, Color.rgb(122, 86, 54))

        // House Wall
        fillTile(PROP_HOUSE_WALL, Color.rgb(186, 174, 152))
        px(PROP_HOUSE_WALL, 0, 0, 16, 2, Color.rgb(94, 66, 44))
        px(PROP_HOUSE_WALL, 0, 0, 2, 16, Color.rgb(94, 66, 44))
        px(PROP_HOUSE_WALL, 14, 0, 2, 16, Color.rgb(94, 66, 44))
        px(PROP_HOUSE_WALL, 5, 5, 6, 5, Color.rgb(58, 76, 94))
        px(PROP_HOUSE_WALL, 7, 5, 2, 5, Color.rgb(94, 66, 44))

        // House Roof
        fillTile(PROP_HOUSE_ROOF, Color.rgb(128, 66, 48))
        px(PROP_HOUSE_ROOF, 0, 3, 16, 2, Color.rgb(104, 52, 36))
        px(PROP_HOUSE_ROOF, 0, 8, 16, 2, Color.rgb(104, 52, 36))
        px(PROP_HOUSE_ROOF, 0, 13, 16, 3, Color.rgb(88, 42, 30))

        // House Door
        fillTile(PROP_HOUSE_DOOR, Color.rgb(186, 174, 152))
        px(PROP_HOUSE_DOOR, 3, 2, 10, 14, Color.rgb(82, 52, 32))
        px(PROP_HOUSE_DOOR, 4, 3, 8, 13, Color.rgb(106, 70, 42))
        px(PROP_HOUSE_DOOR, 10, 9, 2, 2, Color.rgb(206, 174, 86))

        // Lantern post
        px(PROP_LANTERN, 7, 5, 2, 11, Color.rgb(54, 52, 50))
        px(PROP_LANTERN, 5, 2, 6, 4, Color.rgb(72, 68, 64))
        px(PROP_LANTERN, 6, 3, 4, 2, Color.rgb(245, 198, 92))

        // Village Well
        px(PROP_WELL, 2, 6, 12, 9, Color.rgb(110, 110, 108))
        px(PROP_WELL, 4, 7, 8, 4, Color.rgb(46, 94, 124))
        px(PROP_WELL, 2, 1, 2, 7, Color.rgb(92, 62, 38))
        px(PROP_WELL, 12, 1, 2, 7, Color.rgb(92, 62, 38))
        px(PROP_WELL, 1, 0, 14, 3, Color.rgb(124, 68, 46))

        // Signpost
        px(PROP_SIGN, 7, 8, 2, 8, Color.rgb(88, 60, 36))
        px(PROP_SIGN, 2, 3, 12, 6, Color.rgb(138, 98, 58))
        px(PROP_SIGN, 4, 5, 8, 1, Color.rgb(74, 50, 30))
        px(PROP_SIGN, 4, 7, 6, 1, Color.rgb(74, 50, 30))

        // Chest Closed & Open
        px(PROP_CHEST_CLOSED, 2, 5, 12, 9, Color.rgb(112, 72, 38))
        px(PROP_CHEST_CLOSED, 2, 8, 12, 2, Color.rgb(66, 44, 24))
        px(PROP_CHEST_CLOSED, 7, 7, 2, 3, Color.rgb(212, 180, 74))

        px(PROP_CHEST_OPEN, 2, 3, 12, 11, Color.rgb(92, 58, 30))
        px(PROP_CHEST_OPEN, 3, 6, 10, 4, Color.rgb(40, 28, 18))
        px(PROP_CHEST_OPEN, 2, 9, 12, 5, Color.rgb(112, 72, 38))

        // Healing Shrine
        px(PROP_SHRINE, 3, 4, 10, 11, Color.rgb(118, 124, 120))
        px(PROP_SHRINE, 5, 2, 6, 4, Color.rgb(140, 146, 142))
        px(PROP_SHRINE, 6, 6, 4, 4, Color.rgb(74, 178, 152))

        // --- Row 2: Player Sprites (Cloaked Traveler) ---
        fun drawHero(id: Int, dir: Int, step: Int) {
            val cloak = Color.rgb(46, 98, 72)
            val tunic = Color.rgb(154, 118, 74)
            val skin = Color.rgb(220, 180, 144)
            val hair = Color.rgb(66, 46, 34)
            val boots = Color.rgb(54, 38, 28)

            // Shadow
            px(id, 4, 14, 8, 2, Color.argb(90, 0, 0, 0))
            // Boots
            val lBootY = if (step == 1) 12 else 13
            val rBootY = if (step == 2) 12 else 13
            px(id, 5, lBootY, 2, 2, boots)
            px(id, 9, rBootY, 2, 2, boots)

            // Torso / Cloak
            px(id, 4, 6, 8, 7, cloak)
            px(id, 5, 7, 6, 5, tunic)
            // Belt
            px(id, 5, 10, 6, 1, Color.rgb(74, 48, 28))

            // Head
            px(id, 5, 2, 6, 5, skin)
            px(id, 4, 1, 8, 2, hair)
            if (dir == 0) { // Down
                px(id, 6, 4, 1, 1, Color.rgb(34, 34, 42))
                px(id, 9, 4, 1, 1, Color.rgb(34, 34, 42))
            } else if (dir == 1) { // Up
                px(id, 5, 2, 6, 4, hair)
            } else if (dir == 2) { // Right
                px(id, 5, 2, 3, 4, hair)
                px(id, 9, 4, 1, 1, Color.rgb(34, 34, 42))
            } else { // Left
                px(id, 8, 2, 3, 4, hair)
                px(id, 6, 4, 1, 1, Color.rgb(34, 34, 42))
            }
        }

        drawHero(PLAYER_DOWN_0, 0, 0)
        drawHero(PLAYER_DOWN_1, 0, 1)
        drawHero(PLAYER_DOWN_2, 0, 2)
        drawHero(PLAYER_UP_0, 1, 0)
        drawHero(PLAYER_UP_1, 1, 1)
        drawHero(PLAYER_UP_2, 1, 2)
        drawHero(PLAYER_RIGHT_0, 2, 0)
        drawHero(PLAYER_RIGHT_1, 2, 1)
        drawHero(PLAYER_RIGHT_2, 2, 2)
        drawHero(PLAYER_LEFT_0, 3, 0)
        drawHero(PLAYER_LEFT_1, 3, 1)
        drawHero(PLAYER_LEFT_2, 3, 2)

        // --- Row 3: NPC Guard & Slime Enemy ---
        fun drawGuard(id: Int, step: Int) {
            px(id, 4, 14, 8, 2, Color.argb(90, 0, 0, 0))
            px(id, 5, if (step == 1) 12 else 13, 2, 2, Color.rgb(48, 42, 38))
            px(id, 9, 13, 2, 2, Color.rgb(48, 42, 38))
            // Armor
            px(id, 4, 6, 8, 7, Color.rgb(122, 130, 138))
            px(id, 5, 7, 6, 4, Color.rgb(148, 156, 166))
            // Red tabard stripe
            px(id, 7, 7, 2, 5, Color.rgb(146, 52, 46))
            // Helmet & face
            px(id, 5, 3, 6, 4, Color.rgb(214, 174, 138))
            px(id, 4, 1, 8, 3, Color.rgb(138, 146, 156))
            px(id, 6, 4, 1, 1, Color.rgb(34, 34, 42))
            px(id, 9, 4, 1, 1, Color.rgb(34, 34, 42))
            // Spear
            px(id, 13, 2, 1, 12, Color.rgb(112, 78, 48))
            px(id, 12, 1, 3, 2, Color.rgb(188, 198, 210))
        }
        drawGuard(NPC_GUARD_0, 0)
        drawGuard(NPC_GUARD_1, 1)

        // Forest Slime
        fun drawSlime(id: Int, squish: Boolean, hit: Boolean) {
            val base = if (hit) Color.rgb(235, 110, 95) else Color.rgb(74, 146, 84)
            val hi = if (hit) Color.rgb(255, 180, 170) else Color.rgb(118, 188, 112)
            val dark = if (hit) Color.rgb(180, 62, 54) else Color.rgb(46, 102, 54)
            px(id, 3, 13, 10, 2, Color.argb(80, 0, 0, 0))
            if (squish) {
                px(id, 2, 8, 12, 6, dark)
                px(id, 3, 7, 10, 6, base)
                px(id, 5, 8, 4, 2, hi)
                px(id, 5, 10, 2, 2, Color.rgb(24, 34, 24))
                px(id, 9, 10, 2, 2, Color.rgb(24, 34, 24))
            } else {
                px(id, 3, 6, 10, 8, dark)
                px(id, 4, 5, 8, 8, base)
                px(id, 5, 6, 3, 2, hi)
                px(id, 5, 9, 2, 2, Color.rgb(24, 34, 24))
                px(id, 9, 9, 2, 2, Color.rgb(24, 34, 24))
            }
        }
        drawSlime(ENEMY_SLIME_0, squish = false, hit = false)
        drawSlime(ENEMY_SLIME_1, squish = true, hit = false)
        drawSlime(ENEMY_SLIME_HIT, squish = false, hit = true)

        // Loot Pouch
        px(LOOT_POUCH, 4, 6, 8, 8, Color.rgb(132, 92, 52))
        px(LOOT_POUCH, 6, 4, 4, 3, Color.rgb(156, 112, 66))
        px(LOOT_POUCH, 5, 6, 6, 1, Color.rgb(210, 176, 82))

        // Forest Wolf
        fun drawWolf(id: Int, stride: Boolean, hit: Boolean) {
            val fur = if (hit) Color.rgb(235, 118, 102) else Color.rgb(104, 108, 118)
            val belly = if (hit) Color.rgb(252, 184, 172) else Color.rgb(142, 146, 154)
            val dark = if (hit) Color.rgb(176, 62, 54) else Color.rgb(68, 72, 82)
            px(id, 3, 13, 10, 2, Color.argb(80, 0, 0, 0))
            // Legs
            val legOffset = if (stride) 1 else 0
            px(id, 4 + legOffset, 11, 2, 3, dark)
            px(id, 10 - legOffset, 11, 2, 3, dark)
            // Body & tail
            px(id, 3, 7, 9, 5, fur)
            px(id, 1, 6, 3, 3, dark)
            px(id, 5, 9, 5, 3, belly)
            // Head, ears, eyes
            px(id, 9, 4, 5, 5, fur)
            px(id, 9, 2, 2, 2, dark)
            px(id, 12, 2, 2, 2, dark)
            px(id, 12, 6, 2, 2, Color.rgb(220, 198, 92))
            px(id, 14, 7, 1, 1, Color.rgb(28, 28, 32))
        }
        drawWolf(ENEMY_WOLF_0, stride = false, hit = false)
        drawWolf(ENEMY_WOLF_1, stride = true, hit = false)
        drawWolf(ENEMY_WOLF_HIT, stride = false, hit = true)

        // --- Row 4: Item Icons ---
        // Iron Sword
        px(ICON_IRON_SWORD, 10, 2, 3, 3, Color.rgb(206, 214, 222))
        px(ICON_IRON_SWORD, 8, 4, 3, 3, Color.rgb(186, 196, 206))
        px(ICON_IRON_SWORD, 6, 6, 3, 3, Color.rgb(168, 178, 190))
        px(ICON_IRON_SWORD, 4, 8, 5, 2, Color.rgb(194, 152, 68))
        px(ICON_IRON_SWORD, 3, 10, 3, 3, Color.rgb(104, 68, 40))

        // Wooden Stick
        px(ICON_WOOD_STICK, 4, 10, 3, 3, Color.rgb(112, 76, 44))
        px(ICON_WOOD_STICK, 6, 8, 3, 3, Color.rgb(126, 86, 52))
        px(ICON_WOOD_STICK, 8, 6, 3, 3, Color.rgb(112, 76, 44))
        px(ICON_WOOD_STICK, 10, 4, 3, 3, Color.rgb(96, 64, 38))

        // Healing Potion
        px(ICON_POTION, 6, 2, 4, 2, Color.rgb(164, 122, 78))
        px(ICON_POTION, 6, 4, 4, 2, Color.rgb(188, 210, 218))
        px(ICON_POTION, 4, 6, 8, 8, Color.rgb(184, 52, 62))
        px(ICON_POTION, 5, 7, 3, 4, Color.rgb(228, 106, 114))

        // Slime Gel
        px(ICON_SLIME_GEL, 4, 6, 8, 7, Color.rgb(74, 152, 86))
        px(ICON_SLIME_GEL, 5, 7, 3, 3, Color.rgb(138, 208, 134))

        // Herbal Bread
        px(ICON_BREAD, 3, 6, 10, 6, Color.rgb(182, 132, 74))
        px(ICON_BREAD, 4, 5, 8, 4, Color.rgb(208, 158, 92))
        px(ICON_BREAD, 6, 7, 4, 1, Color.rgb(136, 92, 48))

        // Leather Armor
        px(ICON_LEATHER_ARMOR, 3, 3, 10, 10, Color.rgb(128, 82, 48))
        px(ICON_LEATHER_ARMOR, 6, 3, 4, 3, Color.rgb(74, 46, 26))
        px(ICON_LEATHER_ARMOR, 4, 8, 8, 2, Color.rgb(168, 132, 72))

        // Iron Helm
        px(ICON_IRON_HELM, 4, 3, 8, 9, Color.rgb(146, 154, 164))
        px(ICON_IRON_HELM, 6, 7, 4, 5, Color.rgb(42, 46, 52))

        // Charm Ring
        px(ICON_CHARM_RING, 4, 5, 8, 8, Color.rgb(208, 174, 72))
        px(ICON_CHARM_RING, 6, 7, 4, 4, Color.rgb(34, 34, 42))
        px(ICON_CHARM_RING, 7, 3, 2, 3, Color.rgb(86, 176, 148))
    }
}
