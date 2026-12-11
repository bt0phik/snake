package com.example.survival.engine

import com.example.survival.model.DungeonEnemy
import com.example.survival.model.DungeonInstance
import com.example.survival.model.DungeonTileKind
import com.example.survival.model.DungeonType
import com.example.survival.model.EnemyKind
import com.example.survival.model.ResourceNode
import com.example.survival.model.ResourceNodeType
import com.example.survival.model.SurvivalItemType
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

object DungeonGenerator {

    private data class Room(val x: Int, val y: Int, val w: Int, val h: Int) {
        val cx: Int get() = x + w / 2
        val cy: Int get() = y + h / 2
        fun intersects(other: Room, pad: Int = 2): Boolean {
            return x - pad < other.x + other.w &&
                x + w + pad > other.x &&
                y - pad < other.y + other.h &&
                y + h + pad > other.y
        }
    }

    fun generate(
        id: String,
        seed: Long,
        type: DungeonType,
        returnSurfaceGx: Int,
        returnSurfaceGy: Int,
        openedNodeIds: Set<String> = emptySet(),
        defeatedEnemyIds: Set<String> = emptySet(),
        openedSecrets: Set<Int> = emptySet(),
        bossDefeated: Boolean = false
    ): DungeonInstance {
        val width = 45
        val height = 45
        val rng = Random(seed)
        val tiles = Array(width * height) { DungeonTileKind.WALL }
        val rooms = ArrayList<Room>(8)

        // Carve 6..8 non-overlapping rooms (minimum 7x7 so snake can maneuver and coil)
        val targetRooms = 6 + rng.nextInt(3)
        for (attempt in 0 until 90) {
            if (rooms.size >= targetRooms) break
            val rw = 7 + rng.nextInt(5) // 7..11
            val rh = 7 + rng.nextInt(5)
            val rx = 2 + rng.nextInt(width - rw - 4)
            val ry = 2 + rng.nextInt(height - rh - 4)
            val candidate = Room(rx, ry, rw, rh)
            if (rooms.none { it.intersects(candidate, pad = 2) }) {
                rooms.add(candidate)
                carveRoom(tiles, width, candidate, type, rng)
            }
        }

        // Guarantee at least 2 rooms if random placement got unlucky
        if (rooms.size < 2) {
            rooms.clear()
            val r1 = Room(4, 4, 9, 9)
            val r2 = Room(28, 28, 11, 11)
            val r3 = Room(26, 6, 9, 9)
            listOf(r1, r2, r3).forEach {
                rooms.add(it)
                carveRoom(tiles, width, it, type, rng)
            }
        }

        // Connect rooms sequentially + 1 extra loop branch with 3-tile-wide corridors
        for (i in 0 until rooms.lastIndex) {
            carveCorridor(tiles, width, height, rooms[i].cx, rooms[i].cy, rooms[i + 1].cx, rooms[i + 1].cy)
        }
        if (rooms.size >= 4) {
            carveCorridor(tiles, width, height, rooms[0].cx, rooms[0].cy, rooms[rooms.size / 2].cx, rooms[rooms.size / 2].cy)
        }

        // Carve a hidden secret treasure alcove connected by SECRET_WALL
        val secretBaseRoom = rooms[min(1, rooms.lastIndex)]
        val sx = (secretBaseRoom.cx).coerceIn(4, width - 5)
        val sy = if (secretBaseRoom.y > 7) secretBaseRoom.y - 4 else (secretBaseRoom.y + secretBaseRoom.h + 2).coerceAtMost(height - 5)
        val secretRoom = Room(sx - 2, sy - 1, 5, 4)
        carveRoom(tiles, width, secretRoom, type, rng)
        val doorY = if (sy < secretBaseRoom.y) secretBaseRoom.y - 1 else secretBaseRoom.y + secretBaseRoom.h
        val doorIdx = doorY * width + sx
        if (doorIdx in tiles.indices) {
            tiles[doorIdx] = if (doorIdx in openedSecrets) DungeonTileKind.FLOOR else DungeonTileKind.SECRET_WALL
            if (doorIdx + 1 in tiles.indices) {
                tiles[doorIdx + 1] = if (doorIdx + 1 in openedSecrets) DungeonTileKind.FLOOR else DungeonTileKind.SECRET_WALL
            }
        }

        val spawnRoom = rooms.first()
        // Choose farthest room from spawn as Boss Chamber
        val bossRoom = rooms.drop(1).maxByOrNull {
            abs(it.cx - spawnRoom.cx) + abs(it.cy - spawnRoom.cy)
        } ?: rooms.last()

        val nodes = LinkedHashMap<String, ResourceNode>()
        val enemies = ArrayList<DungeonEnemy>()

        // 1. Spawn Room Exit Ladder
        val exitId = "dn_${id}_exit"
        nodes[exitId] = ResourceNode(
            id = exitId,
            gx = spawnRoom.cx,
            gy = spawnRoom.cy,
            isUnderground = true,
            type = ResourceNodeType.UNDERGROUND_EXIT
        )

        // 2. Secret Room High-Tier Chest!
        val secretChestId = "dn_${id}_secret_chest"
        val secretChestType = if (type == DungeonType.ANCIENT_RUINS) ResourceNodeType.CHEST_ANCIENT else ResourceNodeType.CHEST_MAGIC
        nodes[secretChestId] = ResourceNode(
            id = secretChestId,
            gx = secretRoom.cx,
            gy = secretRoom.cy,
            isUnderground = true,
            type = secretChestType,
            looted = secretChestId in openedNodeIds
        )

        // 3. Populate Intermediate Rooms with Veins, Props, Chests, Enemies
        for ((rIdx, room) in rooms.withIndex()) {
            if (room == spawnRoom) continue

            if (room == bossRoom) {
                if (!bossDefeated) {
                    val bossKind = when (type) {
                        DungeonType.ABANDONED_MINE -> EnemyKind.BOSS_STONE_GOLEM
                        DungeonType.MUSHROOM_DUNGEON -> EnemyKind.BOSS_MUSHROOM_WARDEN
                        DungeonType.CRYSTAL_LABYRINTH -> EnemyKind.BOSS_CRYSTAL_DRAGON
                        DungeonType.ANCIENT_RUINS -> EnemyKind.BOSS_ANCIENT_KEEPER
                        DungeonType.FIRE_CATACOMBS -> if (rng.nextBoolean()) EnemyKind.BOSS_STONE_GOLEM else EnemyKind.BOSS_ANCIENT_KEEPER
                    }
                    val bossId = "boss_${id}"
                    if (bossId !in defeatedEnemyIds) {
                        enemies.add(
                            DungeonEnemy(
                                id = bossId,
                                kind = bossKind,
                                x = room.cx.toFloat(),
                                y = room.cy.toFloat()
                            )
                        )
                    }
                }
                // Reward chest at far end of boss room
                val bChestId = "dn_${id}_boss_chest"
                val bChestType = when (type) {
                    DungeonType.ABANDONED_MINE -> ResourceNodeType.CHEST_GOLDEN
                    DungeonType.MUSHROOM_DUNGEON -> ResourceNodeType.CHEST_MAGIC
                    DungeonType.CRYSTAL_LABYRINTH -> ResourceNodeType.CHEST_MAGIC
                    DungeonType.ANCIENT_RUINS -> ResourceNodeType.CHEST_ANCIENT
                    DungeonType.FIRE_CATACOMBS -> ResourceNodeType.CHEST_GOLDEN
                }
                nodes[bChestId] = ResourceNode(
                    id = bChestId,
                    gx = room.x + 1,
                    gy = room.y + 1,
                    isUnderground = true,
                    type = bChestType,
                    looted = bChestId in openedNodeIds
                )
                continue
            }

            // Spawn 1..2 resource veins or dungeon features
            val nodeCount = 2 + rng.nextInt(2)
            for (k in 0 until nodeCount) {
                val nx = room.x + 1 + rng.nextInt(max(1, room.w - 2))
                val ny = room.y + 1 + rng.nextInt(max(1, room.h - 2))
                val nid = "dn_${id}_n_${rIdx}_$k"
                if (nodes.values.any { it.gx == nx && it.gy == ny }) continue
                val (nType, nItem) = pickDungeonNodeType(type, rng)
                nodes[nid] = ResourceNode(
                    id = nid,
                    gx = nx,
                    gy = ny,
                    isUnderground = true,
                    type = nType,
                    subtypeItem = nItem,
                    looted = nid in openedNodeIds
                )
            }

            // Room Chest (65% chance per room)
            if (rng.nextFloat() < 0.7f) {
                val cx = room.x + room.w - 2
                val cy = room.y + room.h - 2
                if (nodes.values.none { it.gx == cx && it.gy == cy }) {
                    val cid = "dn_${id}_chest_$rIdx"
                    val chestType = pickRoomChestTier(type, rng)
                    nodes[cid] = ResourceNode(
                        id = cid,
                        gx = cx,
                        gy = cy,
                        isUnderground = true,
                        type = chestType,
                        looted = cid in openedNodeIds
                    )
                }
            }

            // 1..2 Enemies in room
            val eCount = 1 + if (rng.nextFloat() < 0.45f) 1 else 0
            for (e in 0 until eCount) {
                val eid = "en_${id}_${rIdx}_$e"
                if (eid in defeatedEnemyIds) continue
                val ex = (room.cx + rng.nextInt(-2, 3)).coerceIn(room.x + 1, room.x + room.w - 2).toFloat()
                val ey = (room.cy + rng.nextInt(-2, 3)).coerceIn(room.y + 1, room.y + room.h - 2).toFloat()
                enemies.add(
                    DungeonEnemy(
                        id = eid,
                        kind = pickEnemyKind(type, rng),
                        x = ex,
                        y = ey
                    )
                )
            }
        }

        return DungeonInstance(
            id = id,
            seed = seed,
            type = type,
            width = width,
            height = height,
            spawnGx = spawnRoom.cx,
            spawnGy = spawnRoom.cy,
            returnSurfaceGx = returnSurfaceGx,
            returnSurfaceGy = returnSurfaceGy,
            tiles = tiles,
            nodes = nodes,
            enemies = enemies,
            openedSecretTiles = openedSecrets.toMutableSet(),
            bossDefeated = bossDefeated
        )
    }

    private fun carveRoom(
        tiles: Array<DungeonTileKind>,
        width: Int,
        room: Room,
        type: DungeonType,
        rng: Random
    ) {
        for (y in room.y until room.y + room.h) {
            for (x in room.x until room.x + room.w) {
                val idx = y * width + x
                if (idx in tiles.indices) {
                    tiles[idx] = when {
                        type == DungeonType.FIRE_CATACOMBS &&
                            x in (room.x + 2)..(room.x + room.w - 3) &&
                            y in (room.y + 2)..(room.y + room.h - 3) &&
                            rng.nextFloat() < 0.16f -> DungeonTileKind.HEATED_FLOOR
                        type == DungeonType.ANCIENT_RUINS &&
                            (x == room.cx || y == room.cy) &&
                            rng.nextFloat() < 0.28f -> DungeonTileKind.RUNE_FLOOR
                        else -> DungeonTileKind.FLOOR
                    }
                }
            }
        }
    }

    private fun carveCorridor(
        tiles: Array<DungeonTileKind>,
        width: Int,
        height: Int,
        x1: Int,
        y1: Int,
        x2: Int,
        y2: Int
    ) {
        var cx = x1
        var cy = y1
        while (cx != x2) {
            carveBrush3x3(tiles, width, height, cx, cy)
            cx += if (x2 > cx) 1 else -1
        }
        while (cy != y2) {
            carveBrush3x3(tiles, width, height, cx, cy)
            cy += if (y2 > cy) 1 else -1
        }
        carveBrush3x3(tiles, width, height, x2, y2)
    }

    private fun carveBrush3x3(tiles: Array<DungeonTileKind>, width: Int, height: Int, cx: Int, cy: Int) {
        for (dy in -1..1) {
            for (dx in -1..1) {
                val nx = cx + dx
                val ny = cy + dy
                if (nx in 1 until width - 1 && ny in 1 until height - 1) {
                    val idx = ny * width + nx
                    if (tiles[idx] == DungeonTileKind.WALL) {
                        tiles[idx] = DungeonTileKind.FLOOR
                    }
                }
            }
        }
    }

    private fun pickDungeonNodeType(type: DungeonType, rng: Random): Pair<ResourceNodeType, SurvivalItemType?> =
        when (type) {
            DungeonType.ABANDONED_MINE -> when {
                rng.nextFloat() < 0.35f -> ResourceNodeType.IRON_VEIN to SurvivalItemType.IRON_ORE
                rng.nextFloat() < 0.65f -> ResourceNodeType.COAL_VEIN to SurvivalItemType.COAL
                rng.nextFloat() < 0.85f -> ResourceNodeType.MINECART_PROP to null
                else -> ResourceNodeType.CRYSTAL_CLUSTER to SurvivalItemType.CRYSTAL
            }
            DungeonType.MUSHROOM_DUNGEON -> when {
                rng.nextFloat() < 0.40f -> ResourceNodeType.MUSHROOM_TREE to SurvivalItemType.MUSHROOM_WOOD
                rng.nextFloat() < 0.78f -> ResourceNodeType.GLOW_MUSHROOM_PICK to SurvivalItemType.GLOW_MUSHROOM
                else -> ResourceNodeType.RARE_HERB to SurvivalItemType.MAGIC_ESSENCE
            }
            DungeonType.CRYSTAL_LABYRINTH -> when {
                rng.nextFloat() < 0.55f -> ResourceNodeType.CRYSTAL_CLUSTER to SurvivalItemType.CRYSTAL
                rng.nextFloat() < 0.82f -> ResourceNodeType.RARE_HERB to SurvivalItemType.ENERGY_SHARD
                else -> ResourceNodeType.IRON_VEIN to SurvivalItemType.IRON_ORE
            }
            DungeonType.ANCIENT_RUINS -> when {
                rng.nextFloat() < 0.45f -> ResourceNodeType.ROCK to SurvivalItemType.STONE
                rng.nextFloat() < 0.75f -> ResourceNodeType.CRYSTAL_CLUSTER to SurvivalItemType.SOLAR_CRYSTAL
                else -> ResourceNodeType.RARE_HERB to SurvivalItemType.MAGIC_ESSENCE
            }
            DungeonType.FIRE_CATACOMBS -> when {
                rng.nextFloat() < 0.45f -> ResourceNodeType.OBSIDIAN_NODE to SurvivalItemType.OBSIDIAN
                rng.nextFloat() < 0.78f -> ResourceNodeType.RARE_HERB to SurvivalItemType.FIRE_CRYSTAL
                else -> ResourceNodeType.COAL_VEIN to SurvivalItemType.COAL
            }
        }

    private fun pickRoomChestTier(type: DungeonType, rng: Random): ResourceNodeType {
        val roll = rng.nextFloat()
        return when (type) {
            DungeonType.ABANDONED_MINE -> when {
                roll < 0.45f -> ResourceNodeType.CHEST_WOODEN
                roll < 0.82f -> ResourceNodeType.CHEST_IRON
                else -> ResourceNodeType.CHEST_GOLDEN
            }
            DungeonType.MUSHROOM_DUNGEON -> when {
                roll < 0.40f -> ResourceNodeType.CHEST_WOODEN
                roll < 0.85f -> ResourceNodeType.CHEST_MAGIC
                else -> ResourceNodeType.CHEST_GOLDEN
            }
            DungeonType.CRYSTAL_LABYRINTH -> when {
                roll < 0.40f -> ResourceNodeType.CHEST_IRON
                roll < 0.82f -> ResourceNodeType.CHEST_MAGIC
                else -> ResourceNodeType.CHEST_ANCIENT
            }
            DungeonType.ANCIENT_RUINS -> when {
                roll < 0.35f -> ResourceNodeType.CHEST_GOLDEN
                roll < 0.70f -> ResourceNodeType.CHEST_IRON
                else -> ResourceNodeType.CHEST_ANCIENT
            }
            DungeonType.FIRE_CATACOMBS -> when {
                roll < 0.45f -> ResourceNodeType.CHEST_IRON
                roll < 0.85f -> ResourceNodeType.CHEST_GOLDEN
                else -> ResourceNodeType.CHEST_MAGIC
            }
        }
    }

    private fun pickEnemyKind(type: DungeonType, rng: Random): EnemyKind = when (type) {
        DungeonType.ABANDONED_MINE -> if (rng.nextBoolean()) EnemyKind.STONE_BEETLE else EnemyKind.UNDERGROUND_SLIME
        DungeonType.MUSHROOM_DUNGEON -> if (rng.nextFloat() < 0.65f) EnemyKind.GLOW_SHROOM_FIEND else EnemyKind.UNDERGROUND_SLIME
        DungeonType.CRYSTAL_LABYRINTH -> if (rng.nextFloat() < 0.65f) EnemyKind.CRYSTAL_GUARD else EnemyKind.UNDERGROUND_SLIME
        DungeonType.ANCIENT_RUINS -> if (rng.nextFloat() < 0.65f) EnemyKind.ANCIENT_GUARDIAN else EnemyKind.STONE_BEETLE
        DungeonType.FIRE_CATACOMBS -> if (rng.nextBoolean()) EnemyKind.STONE_BEETLE else EnemyKind.ANCIENT_GUARDIAN
    }
}
