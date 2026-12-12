package com.example.survival.engine

import com.example.survival.model.DungeonClueNote
import com.example.survival.model.DungeonEnemy
import com.example.survival.model.DungeonInstance
import com.example.survival.model.DungeonPuzzleElement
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
        bossDefeated: Boolean = false,
        puzzleSolved: Boolean = false
    ): DungeonInstance {
        val width = 49
        val height = 49
        val rng = Random(seed)
        val variantIndex = (abs(seed) % 3L).toInt()
        val tiles = Array(width * height) { DungeonTileKind.WALL }
        val rooms = ArrayList<Room>(9)

        // Room 0: Structured Spawn Vestibule on upper-left quadrant
        val spawnRoom = Room(3, 3, 9, 9)
        rooms.add(spawnRoom)
        carveRoom(tiles, width, spawnRoom, type, rng)

        // Room 1: Fixed spacious Puzzle Chamber (11x9) so mirrors/rails/runes/valves always align cleanly
        val puzzleRoom = Room(16, 4, 11, 9)
        rooms.add(puzzleRoom)
        carveRoom(tiles, width, puzzleRoom, type, rng)

        // Vault Room right below or right of Puzzle Chamber sealed by PUZZLE_GATE
        val vaultRoom = Room(17, 15, 7, 6)
        carveRoom(tiles, width, vaultRoom, type, rng)

        // Room 2: Mini-Boss Guard Hall
        val miniBossRoom = Room(31, 6, 11, 9)
        rooms.add(miniBossRoom)
        carveRoom(tiles, width, miniBossRoom, type, rng)

        // Extra procedural exploration rooms
        val targetExtraRooms = 3 + (variantIndex % 2)
        for (attempt in 0 until 90) {
            if (rooms.size >= 4 + targetExtraRooms) break
            val rw = 8 + rng.nextInt(4)
            val rh = 7 + rng.nextInt(4)
            val rx = 3 + rng.nextInt(width - rw - 6)
            val ry = 22 + rng.nextInt(max(2, height - rh - 24))
            val candidate = Room(rx, ry, rw, rh)
            val overlapsVault = candidate.intersects(vaultRoom, pad = 1)
            if (!overlapsVault && rooms.none { it.intersects(candidate, pad = 2) }) {
                rooms.add(candidate)
                carveRoom(tiles, width, candidate, type, rng)
            }
        }

        // Boss Arena Chamber in far bottom-right (spacious 13x11)
        val bossRoom = Room(32, 33, 13, 12)
        if (rooms.none { it.intersects(bossRoom, pad = 1) }) {
            rooms.add(bossRoom)
        }
        carveRoom(tiles, width, bossRoom, type, rng)

        // Connect main exploration rooms with 3-tile wide corridors
        val sortedRooms = rooms.sortedBy { abs(it.cx - spawnRoom.cx) + abs(it.cy - spawnRoom.cy) }
        for (i in 0 until sortedRooms.lastIndex) {
            carveCorridor(
                tiles, width, height,
                sortedRooms[i].cx, sortedRooms[i].cy,
                sortedRooms[i + 1].cx, sortedRooms[i + 1].cy
            )
        }
        // Connect miniBossRoom -> bossRoom & spawn -> extra branches
        carveCorridor(tiles, width, height, spawnRoom.cx, spawnRoom.cy, puzzleRoom.cx, puzzleRoom.cy)
        carveCorridor(tiles, width, height, puzzleRoom.cx, puzzleRoom.cy, miniBossRoom.cx, miniBossRoom.cy)
        carveCorridor(tiles, width, height, miniBossRoom.cx, miniBossRoom.cy, bossRoom.cx, bossRoom.cy)
        if (sortedRooms.size > 4) {
            carveCorridor(tiles, width, height, spawnRoom.cx, spawnRoom.cy, sortedRooms[3].cx, sortedRooms[3].cy)
        }

        // Connect Puzzle Room -> Vault Room via PUZZLE_GATE corridor
        val gateX = vaultRoom.cx
        for (gy in (puzzleRoom.y + puzzleRoom.h)..vaultRoom.y) {
            for (dx in -1..1) {
                val idx = gy * width + (gateX + dx)
                if (idx in tiles.indices) {
                    tiles[idx] = if (gy == puzzleRoom.y + puzzleRoom.h) {
                        if (puzzleSolved) DungeonTileKind.TEMP_BRIDGE else DungeonTileKind.PUZZLE_GATE
                    } else {
                        DungeonTileKind.FLOOR
                    }
                }
            }
        }

        // Carve hidden Secret Alcove attached to MiniBoss or mid-room via SECRET_WALL
        val secretBase = sortedRooms[min(3, sortedRooms.lastIndex)]
        val sx = secretBase.cx.coerceIn(5, width - 6)
        val sy = if (secretBase.y > 26) secretBase.y - 5 else (secretBase.y + secretBase.h + 2).coerceAtMost(height - 6)
        val secretRoom = Room(sx - 2, sy - 1, 5, 4)
        carveRoom(tiles, width, secretRoom, type, rng)
        val doorY = if (sy < secretBase.y) secretBase.y - 1 else secretBase.y + secretBase.h
        val doorIdx = doorY * width + sx
        if (doorIdx in tiles.indices) {
            tiles[doorIdx] = if (doorIdx in openedSecrets || puzzleSolved) DungeonTileKind.FLOOR else DungeonTileKind.SECRET_WALL
            if (doorIdx + 1 in tiles.indices) {
                tiles[doorIdx + 1] = if (doorIdx + 1 in openedSecrets || puzzleSolved) DungeonTileKind.FLOOR else DungeonTileKind.SECRET_WALL
            }
        }

        val nodes = LinkedHashMap<String, ResourceNode>()
        val enemies = ArrayList<DungeonEnemy>()
        val puzzleElements = ArrayList<DungeonPuzzleElement>()
        val clueNotes = ArrayList<DungeonClueNote>()

        // Exit ladder at spawn
        val exitId = "dn_${id}_exit"
        nodes[exitId] = ResourceNode(
            id = exitId,
            gx = spawnRoom.cx,
            gy = spawnRoom.cy,
            isUnderground = true,
            type = ResourceNodeType.UNDERGROUND_EXIT
        )

        // Welcome clue note right next to exit
        clueNotes.add(
            DungeonClueNote(
                id = "clue_${id}_intro",
                gx = spawnRoom.cx + 2,
                gy = spawnRoom.cy,
                titleRu = "Журнал экспедиции: ${type.titleRu}",
                textRu = introClueText(type)
            )
        )

        // Setup unique playable puzzle inside puzzleRoom + puzzle clue note
        setupDungeonPuzzle(
            id = id,
            type = type,
            room = puzzleRoom,
            tiles = tiles,
            width = width,
            puzzleSolved = puzzleSolved,
            puzzleElements = puzzleElements,
            clueNotes = clueNotes
        )

        // Vault Room High-Value Treasure Chest (unlocked by solving puzzle!)
        val vaultChestId = "dn_${id}_vault_chest"
        val vaultChestTier = when (type) {
            DungeonType.ABANDONED_MINE -> ResourceNodeType.CHEST_GOLDEN
            DungeonType.MUSHROOM_DUNGEON -> ResourceNodeType.CHEST_MAGIC
            DungeonType.CRYSTAL_LABYRINTH -> ResourceNodeType.CHEST_ANCIENT
            DungeonType.ANCIENT_RUINS -> ResourceNodeType.CHEST_ANCIENT
            DungeonType.FIRE_CATACOMBS -> ResourceNodeType.CHEST_MAGIC
        }
        nodes[vaultChestId] = ResourceNode(
            id = vaultChestId,
            gx = vaultRoom.cx,
            gy = vaultRoom.cy,
            isUnderground = true,
            type = vaultChestTier,
            looted = vaultChestId in openedNodeIds
        )
        // Exclusive resource node in the vault
        val vaultMatId = "dn_${id}_vault_res"
        val vaultMat = exclusiveMaterialFor(type)
        nodes[vaultMatId] = ResourceNode(
            id = vaultMatId,
            gx = vaultRoom.cx - 2,
            gy = vaultRoom.cy,
            isUnderground = true,
            type = ResourceNodeType.RARE_HERB,
            subtypeItem = vaultMat,
            looted = vaultMatId in openedNodeIds
        )

        // Secret Room Chest
        val secretChestId = "dn_${id}_secret_chest"
        nodes[secretChestId] = ResourceNode(
            id = secretChestId,
            gx = secretRoom.cx,
            gy = secretRoom.cy,
            isUnderground = true,
            type = if (type == DungeonType.ANCIENT_RUINS || type == DungeonType.FIRE_CATACOMBS) ResourceNodeType.CHEST_ANCIENT else ResourceNodeType.CHEST_MAGIC,
            looted = secretChestId in openedNodeIds
        )

        // Mini-Boss encounter in miniBossRoom
        val mbId = "miniboss_${id}"
        if (mbId !in defeatedEnemyIds) {
            enemies.add(
                DungeonEnemy(
                    id = mbId,
                    kind = miniBossFor(type),
                    x = miniBossRoom.cx.toFloat(),
                    y = miniBossRoom.cy.toFloat(),
                    arenaCenterX = miniBossRoom.cx.toFloat(),
                    arenaCenterY = miniBossRoom.cy.toFloat(),
                    isMiniBoss = true
                )
            )
        }
        val mbChestId = "dn_${id}_mb_chest"
        nodes[mbChestId] = ResourceNode(
            id = mbChestId,
            gx = miniBossRoom.x + miniBossRoom.w - 2,
            gy = miniBossRoom.y + 1,
            isUnderground = true,
            type = ResourceNodeType.CHEST_IRON,
            looted = mbChestId in openedNodeIds
        )

        // Main Boss Arena & Boss Encounter
        if (!bossDefeated) {
            val bossId = "boss_${id}"
            if (bossId !in defeatedEnemyIds) {
                enemies.add(
                    DungeonEnemy(
                        id = bossId,
                        kind = bossFor(type),
                        x = bossRoom.cx.toFloat(),
                        y = bossRoom.cy.toFloat(),
                        arenaCenterX = bossRoom.cx.toFloat(),
                        arenaCenterY = bossRoom.cy.toFloat(),
                        isMiniBoss = false
                    )
                )
            }
        }
        val bossChestId = "dn_${id}_boss_chest"
        nodes[bossChestId] = ResourceNode(
            id = bossChestId,
            gx = bossRoom.x + bossRoom.w - 2,
            gy = bossRoom.y + bossRoom.h - 2,
            isUnderground = true,
            type = if (type == DungeonType.ABANDONED_MINE) ResourceNodeType.CHEST_GOLDEN else ResourceNodeType.CHEST_ANCIENT,
            looted = bossChestId in openedNodeIds
        )

        // Extra Rooms: Resource veins, chests, regular enemies & environmental clues
        for ((rIdx, room) in rooms.withIndex()) {
            if (room == spawnRoom || room == puzzleRoom || room == miniBossRoom || room == bossRoom) continue

            val nodeCount = 2 + (variantIndex % 2) + rng.nextInt(2)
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

            if (rng.nextFloat() < 0.78f) {
                val cx = room.x + room.w - 2
                val cy = room.y + room.h - 2
                if (nodes.values.none { it.gx == cx && it.gy == cy }) {
                    val cid = "dn_${id}_chest_$rIdx"
                    nodes[cid] = ResourceNode(
                        id = cid,
                        gx = cx,
                        gy = cy,
                        isUnderground = true,
                        type = pickRoomChestTier(type, rng),
                        looted = cid in openedNodeIds
                    )
                }
            }

            val eCount = 1 + if (rng.nextFloat() < 0.55f) 1 else 0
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
                        y = ey,
                        arenaCenterX = ex,
                        arenaCenterY = ey
                    )
                )
            }
        }

        val instance = DungeonInstance(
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
            bossDefeated = bossDefeated,
            puzzleKind = DungeonPuzzles.kindForDungeon(type),
            puzzleElements = puzzleElements,
            clueNotes = clueNotes,
            puzzleSolved = puzzleSolved,
            bossArenaMinGx = bossRoom.x,
            bossArenaMaxGx = bossRoom.x + bossRoom.w - 1,
            bossArenaMinGy = bossRoom.y,
            bossArenaMaxGy = bossRoom.y + bossRoom.h - 1,
            variantIndex = variantIndex
        )
        if (puzzleSolved) {
            DungeonPuzzles.unlockDungeonPuzzleRewards(instance)
        }
        return instance
    }

    private fun setupDungeonPuzzle(
        id: String,
        type: DungeonType,
        room: Room,
        tiles: Array<DungeonTileKind>,
        width: Int,
        puzzleSolved: Boolean,
        puzzleElements: MutableList<DungeonPuzzleElement>,
        clueNotes: MutableList<DungeonClueNote>
    ) {
        val activeState = if (puzzleSolved) 1 else 0
        when (type) {
            DungeonType.ABANDONED_MINE -> {
                // Lay decorative + functional rail track row
                for (rx in (room.x + 1)..(room.x + room.w - 2)) {
                    tiles[room.cy * width + rx] = DungeonTileKind.RAIL_FLOOR
                }
                puzzleElements.add(DungeonPuzzleElement("p_${id}_lev1", room.x + 2, room.cy - 2, "lever", "Рычаг A", state = activeState, maxStates = 2))
                puzzleElements.add(DungeonPuzzleElement("p_${id}_rail", room.cx, room.cy, "rail_switch", "Стрелка рельс", state = activeState, maxStates = 2))
                puzzleElements.add(DungeonPuzzleElement("p_${id}_lev2", room.x + room.w - 3, room.cy - 2, "lever", "Рычаг B", state = activeState, maxStates = 2))
                clueNotes.add(
                    DungeonClueNote(
                        id = "clue_${id}_puz",
                        gx = room.x + 2,
                        gy = room.cy + 2,
                        titleRu = "Записка бригадира шахты",
                        textRu = "Чтобы поднять решётку склада: переведите оба рычага (A и B) и стрелку рельс в положение ВКЛ."
                    )
                )
            }
            DungeonType.MUSHROOM_DUNGEON -> {
                puzzleElements.add(DungeonPuzzleElement("p_${id}_sh1", room.x + 2, room.cy - 1, "mushroom_node", "Росток (I)", state = activeState, maxStates = 2, orderIndex = 0))
                puzzleElements.add(DungeonPuzzleElement("p_${id}_sh2", room.cx, room.cy + 1, "mushroom_node", "Шляпка (II)", state = activeState, maxStates = 2, orderIndex = 1))
                puzzleElements.add(DungeonPuzzleElement("p_${id}_sh3", room.x + room.w - 3, room.cy - 1, "mushroom_node", "Корона (III)", state = activeState, maxStates = 2, orderIndex = 2))
                clueNotes.add(
                    DungeonClueNote(
                        id = "clue_${id}_puz",
                        gx = room.x + 2,
                        gy = room.cy + 2,
                        titleRu = "Дневник травника",
                        textRu = "Светящиеся споры откликаются на песню роста: сначала Росток (I), затем Шляпка (II), в конце Корона (III)."
                    )
                )
            }
            DungeonType.CRYSTAL_LABYRINTH -> {
                // Beam layout: Emitter at (room.x+1, room.cy-2) shoots RIGHT -> Mirror 1 at (room.cx, room.cy-2) turns DOWN ('/') or ('\') -> Mirror 2 at (room.cx, room.cy+2) turns RIGHT -> Receiver at (room.x+room.w-2, room.cy+2)
                // Let's double check our beam reflection math in DungeonPuzzles:
                // Initially dx=+1, dy=0 (shooting RIGHT).
                // Mirror state 2 ('\\'): (dx,dy) -> (dy,dx) = (0, 1) -> goes DOWN!
                // At Mirror 2 moving DOWN (0, 1): state 2 ('\\'): (dx,dy) -> (dy,dx) = (1, 0) -> goes RIGHT into Receiver!
                puzzleElements.add(DungeonPuzzleElement("p_${id}_emit", room.x + 1, room.cy - 2, "emitter", "Кристальный исток", state = 1, maxStates = 1))
                puzzleElements.add(DungeonPuzzleElement("p_${id}_mir1", room.cx, room.cy - 2, "mirror", "Призма №1", state = if (puzzleSolved) 2 else 0, maxStates = 4))
                puzzleElements.add(DungeonPuzzleElement("p_${id}_mir2", room.cx, room.cy + 2, "mirror", "Призма №2", state = if (puzzleSolved) 2 else 1, maxStates = 4))
                puzzleElements.add(DungeonPuzzleElement("p_${id}_rec", room.x + room.w - 2, room.cy + 2, "receiver", "Энергоприёмник", state = activeState, maxStates = 2))
                clueNotes.add(
                    DungeonClueNote(
                        id = "clue_${id}_puz",
                        gx = room.x + 2,
                        gy = room.cy + 2,
                        titleRu = "Схема преломления света",
                        textRu = "Поворачивайте Призмы №1 и №2 (угол \\), чтобы синий луч прошёл вниз и направо в энергоприёмник. Осторожно: угол Возврата сбивает настройку!"
                    )
                )
            }
            DungeonType.ANCIENT_RUINS -> {
                puzzleElements.add(DungeonPuzzleElement("p_${id}_r1", room.x + 2, room.cy - 2, "rune_plate", "Солнце (I)", state = activeState, maxStates = 2, orderIndex = 0))
                puzzleElements.add(DungeonPuzzleElement("p_${id}_r2", room.cx + 2, room.cy, "rune_plate", "Луна (II)", state = activeState, maxStates = 2, orderIndex = 1))
                puzzleElements.add(DungeonPuzzleElement("p_${id}_r3", room.x + 3, room.cy + 2, "rune_plate", "Звезда (III)", state = activeState, maxStates = 2, orderIndex = 2))
                clueNotes.add(
                    DungeonClueNote(
                        id = "clue_${id}_puz",
                        gx = room.cx - 2,
                        gy = room.cy + 2,
                        titleRu = "Каменная стела жреца",
                        textRu = "«Лишь верный цикл небес откроет сокровищницу и тайную стену: пробуди Солнце (I), затем Луну (II), а после Звезду (III).»"
                    )
                )
            }
            DungeonType.FIRE_CATACOMBS -> {
                // Add lava trench across bottom approach of puzzle room that cools into TEMP_BRIDGE on solve
                for (lx in (room.x + 1)..(room.x + room.w - 2)) {
                    val idx = (room.y + room.h - 2) * width + lx
                    if (abs(lx - room.cx) > 1 && idx in tiles.indices) {
                        tiles[idx] = if (puzzleSolved) DungeonTileKind.TEMP_BRIDGE else DungeonTileKind.HEATED_FLOOR
                    }
                }
                puzzleElements.add(DungeonPuzzleElement("p_${id}_v1", room.x + 2, room.cy - 2, "valve", "Заслонка Запада", state = activeState, maxStates = 2))
                puzzleElements.add(DungeonPuzzleElement("p_${id}_v2", room.x + room.w - 3, room.cy - 2, "valve", "Заслонка Востока", state = activeState, maxStates = 2))
                clueNotes.add(
                    DungeonClueNote(
                        id = "clue_${id}_puz",
                        gx = room.cx,
                        gy = room.cy,
                        titleRu = "Таблица кузнеца катакомб",
                        textRu = "Перекройте обе заслонки Запада и Востока, чтобы остудить лавовые потоки и поднять базальтовый мост в сокровищницу."
                    )
                )
            }
        }
    }

    private fun introClueText(type: DungeonType): String = when (type) {
        DungeonType.ABANDONED_MINE -> "Здесь слышен скрип старых вагонеток. В глубине ждут Бригадир шахты и Каменный голем. Решите головоломку с рычагами ради редкой латуни!"
        DungeonType.MUSHROOM_DUNGEON -> "Воздух полон биолюминесцентных спор. Пробудите грибы в нужном порядке и одолейте Грибного стража."
        DungeonType.CRYSTAL_LABYRINTH -> "Зеркальные призмы направляют чистые лучи света. Берегитесь лучевых стражей и Кристального дракона!"
        DungeonType.ANCIENT_RUINS -> "На плитах выбиты знаки Солнца, Луны и Звезды. Активация рун раскроет не только хранилище, но и тайные стены."
        DungeonType.FIRE_CATACOMBS -> "Обжигающий жар! Перекрывайте лавовые заслонки и захватите Амулет обсидиана перед битвой с Титаном Инферно."
    }

    private fun exclusiveMaterialFor(type: DungeonType): SurvivalItemType = when (type) {
        DungeonType.ABANDONED_MINE -> SurvivalItemType.MINERS_BRASS
        DungeonType.MUSHROOM_DUNGEON -> SurvivalItemType.ABYSS_SPORE
        DungeonType.CRYSTAL_LABYRINTH -> SurvivalItemType.PRISM_SHARD
        DungeonType.ANCIENT_RUINS -> SurvivalItemType.RUNE_TABLET
        DungeonType.FIRE_CATACOMBS -> SurvivalItemType.EMBER_CORE
    }

    private fun miniBossFor(type: DungeonType): EnemyKind = when (type) {
        DungeonType.ABANDONED_MINE -> EnemyKind.MINIBOSS_OVERSEER
        DungeonType.MUSHROOM_DUNGEON -> EnemyKind.MINIBOSS_SPORE_MATRIARCH
        DungeonType.CRYSTAL_LABYRINTH -> EnemyKind.MINIBOSS_PRISM_GOLEM
        DungeonType.ANCIENT_RUINS -> EnemyKind.MINIBOSS_RUIN_KNIGHT
        DungeonType.FIRE_CATACOMBS -> EnemyKind.MINIBOSS_MAGMA_DRAKE
    }

    private fun bossFor(type: DungeonType): EnemyKind = when (type) {
        DungeonType.ABANDONED_MINE -> EnemyKind.BOSS_STONE_GOLEM
        DungeonType.MUSHROOM_DUNGEON -> EnemyKind.BOSS_MUSHROOM_WARDEN
        DungeonType.CRYSTAL_LABYRINTH -> EnemyKind.BOSS_CRYSTAL_DRAGON
        DungeonType.ANCIENT_RUINS -> EnemyKind.BOSS_ANCIENT_KEEPER
        DungeonType.FIRE_CATACOMBS -> EnemyKind.BOSS_INFERNO_TITAN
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
                        type == DungeonType.ABANDONED_MINE && y == room.cy && x in (room.x + 1)..(room.x + room.w - 2) && rng.nextFloat() < 0.45f -> DungeonTileKind.RAIL_FLOOR
                        type == DungeonType.FIRE_CATACOMBS &&
                            x in (room.x + 2)..(room.x + room.w - 3) &&
                            y in (room.y + 2)..(room.y + room.h - 3) &&
                            rng.nextFloat() < 0.14f -> DungeonTileKind.HEATED_FLOOR
                        type == DungeonType.ANCIENT_RUINS &&
                            (x == room.cx || y == room.cy) &&
                            rng.nextFloat() < 0.30f -> DungeonTileKind.RUNE_FLOOR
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
                rng.nextFloat() < 0.34f -> ResourceNodeType.IRON_VEIN to SurvivalItemType.IRON_ORE
                rng.nextFloat() < 0.62f -> ResourceNodeType.COAL_VEIN to SurvivalItemType.COAL
                rng.nextFloat() < 0.80f -> ResourceNodeType.MINECART_PROP to null
                else -> ResourceNodeType.RARE_HERB to SurvivalItemType.MINERS_BRASS
            }
            DungeonType.MUSHROOM_DUNGEON -> when {
                rng.nextFloat() < 0.35f -> ResourceNodeType.MUSHROOM_TREE to SurvivalItemType.MUSHROOM_WOOD
                rng.nextFloat() < 0.72f -> ResourceNodeType.GLOW_MUSHROOM_PICK to SurvivalItemType.GLOW_MUSHROOM
                else -> ResourceNodeType.RARE_HERB to SurvivalItemType.ABYSS_SPORE
            }
            DungeonType.CRYSTAL_LABYRINTH -> when {
                rng.nextFloat() < 0.48f -> ResourceNodeType.CRYSTAL_CLUSTER to SurvivalItemType.CRYSTAL
                rng.nextFloat() < 0.78f -> ResourceNodeType.RARE_HERB to SurvivalItemType.PRISM_SHARD
                else -> ResourceNodeType.RARE_HERB to SurvivalItemType.ENERGY_SHARD
            }
            DungeonType.ANCIENT_RUINS -> when {
                rng.nextFloat() < 0.38f -> ResourceNodeType.ROCK to SurvivalItemType.STONE
                rng.nextFloat() < 0.68f -> ResourceNodeType.CRYSTAL_CLUSTER to SurvivalItemType.SOLAR_CRYSTAL
                else -> ResourceNodeType.RARE_HERB to SurvivalItemType.RUNE_TABLET
            }
            DungeonType.FIRE_CATACOMBS -> when {
                rng.nextFloat() < 0.40f -> ResourceNodeType.OBSIDIAN_NODE to SurvivalItemType.OBSIDIAN
                rng.nextFloat() < 0.74f -> ResourceNodeType.RARE_HERB to SurvivalItemType.FIRE_CRYSTAL
                else -> ResourceNodeType.RARE_HERB to SurvivalItemType.EMBER_CORE
            }
        }

    private fun pickRoomChestTier(type: DungeonType, rng: Random): ResourceNodeType {
        val roll = rng.nextFloat()
        return when (type) {
            DungeonType.ABANDONED_MINE -> when {
                roll < 0.42f -> ResourceNodeType.CHEST_WOODEN
                roll < 0.82f -> ResourceNodeType.CHEST_IRON
                else -> ResourceNodeType.CHEST_GOLDEN
            }
            DungeonType.MUSHROOM_DUNGEON -> when {
                roll < 0.35f -> ResourceNodeType.CHEST_WOODEN
                roll < 0.85f -> ResourceNodeType.CHEST_MAGIC
                else -> ResourceNodeType.CHEST_GOLDEN
            }
            DungeonType.CRYSTAL_LABYRINTH -> when {
                roll < 0.38f -> ResourceNodeType.CHEST_IRON
                roll < 0.82f -> ResourceNodeType.CHEST_MAGIC
                else -> ResourceNodeType.CHEST_ANCIENT
            }
            DungeonType.ANCIENT_RUINS -> when {
                roll < 0.34f -> ResourceNodeType.CHEST_GOLDEN
                roll < 0.68f -> ResourceNodeType.CHEST_IRON
                else -> ResourceNodeType.CHEST_ANCIENT
            }
            DungeonType.FIRE_CATACOMBS -> when {
                roll < 0.40f -> ResourceNodeType.CHEST_IRON
                roll < 0.82f -> ResourceNodeType.CHEST_GOLDEN
                else -> ResourceNodeType.CHEST_MAGIC
            }
        }
    }

    private fun pickEnemyKind(type: DungeonType, rng: Random): EnemyKind = when (type) {
        DungeonType.ABANDONED_MINE -> if (rng.nextBoolean()) EnemyKind.STONE_BEETLE else EnemyKind.UNDERGROUND_SLIME
        DungeonType.MUSHROOM_DUNGEON -> if (rng.nextFloat() < 0.68f) EnemyKind.GLOW_SHROOM_FIEND else EnemyKind.UNDERGROUND_SLIME
        DungeonType.CRYSTAL_LABYRINTH -> if (rng.nextFloat() < 0.68f) EnemyKind.CRYSTAL_GUARD else EnemyKind.UNDERGROUND_SLIME
        DungeonType.ANCIENT_RUINS -> if (rng.nextFloat() < 0.68f) EnemyKind.ANCIENT_GUARDIAN else EnemyKind.STONE_BEETLE
        DungeonType.FIRE_CATACOMBS -> if (rng.nextFloat() < 0.65f) EnemyKind.MAGMA_ELEMENTAL else EnemyKind.STONE_BEETLE
    }
}
