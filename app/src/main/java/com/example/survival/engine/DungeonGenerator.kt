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
import kotlin.random.Random

object DungeonGenerator {

    private const val BULKHEAD_Y = 23

    private data class Room(val x: Int, val y: Int, val w: Int, val h: Int) {
        val cx: Int get() = x + w / 2
        val cy: Int get() = y + h / 2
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
        val width = 57
        val height = 57
        val rng = Random(seed)
        val variantIndex = ((abs(seed) + type.ordinal.toLong()) % 3L).toInt()
        val tiles = Array(width * height) { DungeonTileKind.WALL }

        // ============================================================
        // NORTH EXPLORATION & PUZZLE WING (y in 3..21, strictly above bulkhead)
        // Varied architectural layouts based on variantIndex + DungeonType
        // ============================================================
        val spawnRoom = when (variantIndex) {
            0 -> Room(4, 4, 10, 9)
            1 -> Room(43, 4, 10, 9)
            else -> Room(4, 11, 10, 9)
        }
        carveRoom(tiles, width, spawnRoom, type, rng, addPillars = false)

        val gateCx = when (variantIndex) {
            1 -> 28
            2 -> 30
            else -> 29
        }
        val puzzleRoom = Room(gateCx - 7, 4, 15, 11)
        carveRoom(tiles, width, puzzleRoom, type, rng, addPillars = false)

        val miniBossRoom = when (variantIndex) {
            0 -> Room(40, 5, 13, 12)
            1 -> Room(4, 5, 13, 12)
            else -> Room(41, 9, 12, 11)
        }
        carveRoom(tiles, width, miniBossRoom, type, rng, addPillars = true)

        val northSideRoom = when (variantIndex) {
            0 -> Room(5, 14, 13, 8)
            1 -> Room(40, 14, 13, 8)
            else -> Room(5, 3, 12, 7)
        }
        carveRoom(tiles, width, northSideRoom, type, rng, addPillars = true)

        // Extra biome-specific alcove / chamber on the North wing for non-linear paths
        val northAlcove = when (variantIndex) {
            0 -> Room(40, 17, 11, 5)
            1 -> Room(6, 17, 11, 5)
            else -> Room(40, 3, 12, 5)
        }
        carveRoom(tiles, width, northAlcove, type, rng, addPillars = false)

        // Connect North Wing rooms strictly within y <= 21
        carveCorridorClamped(tiles, width, height, spawnRoom.cx, spawnRoom.cy, puzzleRoom.cx, puzzleRoom.cy, minY = 3, maxY = 21)
        carveCorridorClamped(tiles, width, height, puzzleRoom.cx, puzzleRoom.cy, miniBossRoom.cx, miniBossRoom.cy, minY = 3, maxY = 21)
        carveCorridorClamped(tiles, width, height, spawnRoom.cx, spawnRoom.cy, northSideRoom.cx, northSideRoom.cy, minY = 3, maxY = 21)
        carveCorridorClamped(tiles, width, height, northSideRoom.cx, northSideRoom.cy, puzzleRoom.cx, puzzleRoom.cy - 2, minY = 3, maxY = 21)
        carveCorridorClamped(tiles, width, height, miniBossRoom.cx, miniBossRoom.cy, northAlcove.cx, northAlcove.cy, minY = 3, maxY = 21)

        // Short open landing corridor down to 1-tile-thick architectural Bulkhead Gate (y = BULKHEAD_Y - 1 is open FLOOR)
        for (gy in (puzzleRoom.y + puzzleRoom.h) until BULKHEAD_Y) {
            for (dx in -1..1) {
                tiles[gy * width + (gateCx + dx)] = DungeonTileKind.FLOOR
            }
        }

        // ============================================================
        // SOUTH SEALED WING (y in 24..54, reachable ONLY through 1-tile PUZZLE_GATE at y = 23)
        // ============================================================
        val vaultRoom = Room(gateCx - 7, 25, 15, 9)
        carveRoom(tiles, width, vaultRoom, type, rng, addPillars = false)
        // Open vestibule directly south of PUZZLE_GATE (y = BULKHEAD_Y + 1) leading cleanly into vaultRoom
        for (gy in (BULKHEAD_Y + 1) until vaultRoom.y) {
            for (dx in -1..1) {
                tiles[gy * width + (gateCx + dx)] = DungeonTileKind.FLOOR
            }
        }

        val southWestRoom = when (variantIndex) {
            0 -> Room(5, 28, 12, 9)
            1 -> Room(7, 27, 11, 10)
            else -> Room(4, 31, 12, 9)
        }
        carveRoom(tiles, width, southWestRoom, type, rng, addPillars = true)

        val southEastRoom = when (variantIndex) {
            0 -> Room(40, 28, 12, 10)
            1 -> Room(39, 30, 13, 9)
            else -> Room(40, 27, 13, 10)
        }
        carveRoom(tiles, width, southEastRoom, type, rng, addPillars = true)

        val bossRoom = when (variantIndex) {
            1 -> Room(19, 39, 18, 15)
            2 -> Room(21, 40, 16, 14)
            else -> Room(20, 40, 17, 14)
        }
        carveBossArena(tiles, width, bossRoom, type, variantIndex)

        // Connect South Wing rooms strictly below bulkhead (y >= 26)
        carveCorridorClamped(tiles, width, height, vaultRoom.cx, vaultRoom.cy, southWestRoom.cx, southWestRoom.cy, minY = 26, maxY = height - 3)
        carveCorridorClamped(tiles, width, height, vaultRoom.cx, vaultRoom.cy, southEastRoom.cx, southEastRoom.cy, minY = 26, maxY = height - 3)
        carveCorridorClamped(tiles, width, height, vaultRoom.cx, vaultRoom.cy, bossRoom.cx, bossRoom.cy, minY = 26, maxY = height - 3)
        carveCorridorClamped(tiles, width, height, southWestRoom.cx, southWestRoom.cy, bossRoom.cx - 4, bossRoom.cy, minY = 26, maxY = height - 3)
        carveCorridorClamped(tiles, width, height, southEastRoom.cx, southEastRoom.cy, bossRoom.cx + 4, bossRoom.cy, minY = 26, maxY = height - 3)

        // Secret Room hidden behind SECRET_WALL (alternates West/East per variant)
        val secretOnEast = variantIndex == 1
        val secretAnchorRoom = if (secretOnEast) southEastRoom else southWestRoom
        val secretRoom = if (secretOnEast) Room(41, 42, 8, 7) else Room(7, 42, 8, 7)
        carveRoom(tiles, width, secretRoom, type, rng, addPillars = false)
        val secretPassageX = secretAnchorRoom.cx.coerceIn(secretRoom.x + 1, secretRoom.x + secretRoom.w - 3)
        for (sy in (secretAnchorRoom.y + secretAnchorRoom.h) until secretRoom.y) {
            for (dx in 0..1) {
                val idx = sy * width + (secretPassageX + dx)
                if (idx in tiles.indices) {
                    tiles[idx] = if (sy == secretAnchorRoom.y + secretAnchorRoom.h) {
                        if (idx in openedSecrets || puzzleSolved) DungeonTileKind.FLOOR else DungeonTileKind.SECRET_WALL
                    } else {
                        DungeonTileKind.FLOOR
                    }
                }
            }
        }

        // Enforce unbroken FULL-WIDTH 1-tile-thick solid WALL bulkhead on y = BULKHEAD_Y,
        // with ONLY the 3-tile wide PUZZLE_GATE at gateCx - 1 .. gateCx + 1 joining y=22 and y=24 directly.
        for (bx in 0 until width) {
            val idx = BULKHEAD_Y * width + bx
            tiles[idx] = if (bx in (gateCx - 1)..(gateCx + 1)) {
                if (puzzleSolved) DungeonTileKind.TEMP_BRIDGE else DungeonTileKind.PUZZLE_GATE
            } else {
                DungeonTileKind.WALL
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

        clueNotes.add(
            DungeonClueNote(
                id = "clue_${id}_intro",
                gx = spawnRoom.cx + (if (variantIndex == 1) -2 else 2),
                gy = spawnRoom.cy,
                titleRu = "Журнал экспедиции: ${type.titleRu}",
                textRu = introClueText(type)
            )
        )

        setupDungeonPuzzle(
            id = id,
            type = type,
            room = puzzleRoom,
            gateCx = gateCx,
            tiles = tiles,
            width = width,
            puzzleSolved = puzzleSolved,
            puzzleElements = puzzleElements,
            clueNotes = clueNotes
        )

        // Vault Room High-Value Treasure Chest (strictly behind PUZZLE_GATE)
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
        val vaultMatId = "dn_${id}_vault_res"
        nodes[vaultMatId] = ResourceNode(
            id = vaultMatId,
            gx = vaultRoom.cx - 3,
            gy = vaultRoom.cy,
            isUnderground = true,
            type = ResourceNodeType.RARE_HERB,
            subtypeItem = exclusiveMaterialFor(type),
            looted = vaultMatId in openedNodeIds
        )

        // Side-alcove bonus cache chest in North Wing (reward for non-linear exploration)
        val alcoveChestId = "dn_${id}_alcove_chest"
        nodes[alcoveChestId] = ResourceNode(
            id = alcoveChestId,
            gx = northAlcove.cx,
            gy = northAlcove.cy,
            isUnderground = true,
            type = ResourceNodeType.CHEST_WOODEN,
            looted = alcoveChestId in openedNodeIds
        )

        // Secret Room Chest (hidden behind SECRET_WALL)
        val secretChestId = "dn_${id}_secret_chest"
        nodes[secretChestId] = ResourceNode(
            id = secretChestId,
            gx = secretRoom.cx,
            gy = secretRoom.cy,
            isUnderground = true,
            type = if (type == DungeonType.ANCIENT_RUINS || type == DungeonType.FIRE_CATACOMBS) {
                ResourceNodeType.CHEST_ANCIENT
            } else {
                ResourceNodeType.CHEST_MAGIC
            },
            looted = secretChestId in openedNodeIds
        )

        // Mini-Boss encounter + IRON chest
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
            gy = miniBossRoom.y + 2,
            isUnderground = true,
            type = ResourceNodeType.CHEST_IRON,
            looted = mbChestId in openedNodeIds
        )

        // Main Boss Arena & Boss Encounter + Final Boss Chest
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
            gx = bossRoom.cx,
            gy = bossRoom.y + bossRoom.h - 2,
            isUnderground = true,
            type = if (type == DungeonType.ABANDONED_MINE) ResourceNodeType.CHEST_GOLDEN else ResourceNodeType.CHEST_ANCIENT,
            looted = bossChestId in openedNodeIds
        )

        // Populate guard rooms & side wings with resource veins & regular enemies
        val explorationRooms = listOf(northSideRoom, southWestRoom, southEastRoom)
        for ((rIdx, room) in explorationRooms.withIndex()) {
            val nodeCount = 2 + (variantIndex % 2)
            for (k in 0 until nodeCount) {
                val nx = room.x + 2 + rng.nextInt(max(1, room.w - 4))
                val ny = room.y + 2 + rng.nextInt(max(1, room.h - 4))
                val tIdx = ny * width + nx
                if (tIdx in tiles.indices && tiles[tIdx] == DungeonTileKind.WALL) continue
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

            val eCount = if (rIdx == 2) 2 else 1 + if (rng.nextFloat() < 0.65f) 1 else 0
            for (e in 0 until eCount) {
                val eid = "en_${id}_${rIdx}_$e"
                if (eid in defeatedEnemyIds) continue
                var ex = (room.cx + rng.nextInt(-2, 3)).coerceIn(room.x + 1, room.x + room.w - 2)
                var ey = (room.cy + rng.nextInt(-2, 3)).coerceIn(room.y + 1, room.y + room.h - 2)
                if (tiles[ey * width + ex] == DungeonTileKind.WALL) {
                    ex = room.cx
                    ey = room.cy
                }
                enemies.add(
                    DungeonEnemy(
                        id = eid,
                        kind = pickEnemyKind(type, rng),
                        x = ex.toFloat(),
                        y = ey.toFloat(),
                        arenaCenterX = ex.toFloat(),
                        arenaCenterY = ey.toFloat()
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
        gateCx: Int,
        tiles: Array<DungeonTileKind>,
        width: Int,
        puzzleSolved: Boolean,
        puzzleElements: MutableList<DungeonPuzzleElement>,
        clueNotes: MutableList<DungeonClueNote>
    ) {
        val activeState = if (puzzleSolved) 1 else 0
        when (type) {
            DungeonType.ABANDONED_MINE -> {
                for (rx in (room.x + 2)..(room.x + room.w - 3)) {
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
                        textRu = "Южные врата закрыты до пуска линии: переведите оба рычага (A и B) и стрелку рельс в положение ВКЛ."
                    )
                )
            }
            DungeonType.MUSHROOM_DUNGEON -> {
                puzzleElements.add(DungeonPuzzleElement("p_${id}_sh1", room.x + 3, room.cy - 2, "mushroom_node", "Росток (I)", state = activeState, maxStates = 2, orderIndex = 0))
                puzzleElements.add(DungeonPuzzleElement("p_${id}_sh2", room.cx, room.cy + 1, "mushroom_node", "Шляпка (II)", state = activeState, maxStates = 2, orderIndex = 1))
                puzzleElements.add(DungeonPuzzleElement("p_${id}_sh3", room.x + room.w - 4, room.cy - 2, "mushroom_node", "Корона (III)", state = activeState, maxStates = 2, orderIndex = 2))
                clueNotes.add(
                    DungeonClueNote(
                        id = "clue_${id}_puz",
                        gx = room.x + 2,
                        gy = room.cy + 2,
                        titleRu = "Дневник травника",
                        textRu = "Живые врата пропустят дальше лишь после песни роста: сначала Росток (I), затем Шляпка (II), в конце Корона (III)."
                    )
                )
            }
            DungeonType.CRYSTAL_LABYRINTH -> {
                puzzleElements.add(DungeonPuzzleElement("p_${id}_emit", room.x + 2, room.cy - 2, "emitter", "Кристальный исток", state = 1, maxStates = 1))
                puzzleElements.add(DungeonPuzzleElement("p_${id}_mir1", room.cx, room.cy - 2, "mirror", "Призма №1", state = if (puzzleSolved) 2 else 0, maxStates = 4))
                puzzleElements.add(DungeonPuzzleElement("p_${id}_mir2", room.cx, room.cy + 2, "mirror", "Призма №2", state = if (puzzleSolved) 2 else 1, maxStates = 4))
                puzzleElements.add(DungeonPuzzleElement("p_${id}_rec", room.x + room.w - 3, room.cy + 2, "receiver", "Энергоприёмник", state = activeState, maxStates = 2))
                clueNotes.add(
                    DungeonClueNote(
                        id = "clue_${id}_puz",
                        gx = room.x + 2,
                        gy = room.cy + 2,
                        titleRu = "Схема преломления света",
                        textRu = "Поверните Призмы №1 и №2 (угол \\), чтобы синий луч прошёл вниз и направо в приёмник и снял барьер южного крыла."
                    )
                )
            }
            DungeonType.ANCIENT_RUINS -> {
                puzzleElements.add(DungeonPuzzleElement("p_${id}_r1", room.x + 3, room.cy - 2, "rune_plate", "Солнце (I)", state = activeState, maxStates = 2, orderIndex = 0))
                puzzleElements.add(DungeonPuzzleElement("p_${id}_r2", room.cx + 2, room.cy, "rune_plate", "Луна (II)", state = activeState, maxStates = 2, orderIndex = 1))
                puzzleElements.add(DungeonPuzzleElement("p_${id}_r3", room.x + 4, room.cy + 2, "rune_plate", "Звезда (III)", state = activeState, maxStates = 2, orderIndex = 2))
                clueNotes.add(
                    DungeonClueNote(
                        id = "clue_${id}_puz",
                        gx = room.cx - 3,
                        gy = room.cy + 2,
                        titleRu = "Каменная стела жреца",
                        textRu = "«Небесная печать откроет южный зал и тайник: пробуди Солнце (I), затем Луну (II), а после Звезду (III).»"
                    )
                )
            }
            DungeonType.FIRE_CATACOMBS -> {
                for (dx in -1..1) {
                    val idx = (BULKHEAD_Y - 1) * width + (gateCx + dx)
                    if (idx in tiles.indices) {
                        tiles[idx] = if (puzzleSolved) DungeonTileKind.TEMP_BRIDGE else DungeonTileKind.HEATED_FLOOR
                    }
                }
                puzzleElements.add(DungeonPuzzleElement("p_${id}_v1", room.x + 3, room.cy - 2, "valve", "Заслонка Запада", state = activeState, maxStates = 2))
                puzzleElements.add(DungeonPuzzleElement("p_${id}_v2", room.x + room.w - 4, room.cy - 2, "valve", "Заслонка Востока", state = activeState, maxStates = 2))
                clueNotes.add(
                    DungeonClueNote(
                        id = "clue_${id}_puz",
                        gx = room.cx - 3,
                        gy = room.cy,
                        titleRu = "Таблица кузнеца катакомб",
                        textRu = "Перекройте обе заслонки Запада и Востока, чтобы остудить лаву и поднять ворота в южное крыло."
                    )
                )
            }
        }
    }

    private fun introClueText(type: DungeonType): String = when (type) {
        DungeonType.ABANDONED_MINE -> "Южное крыло намертво заперто. Решите головоломку в центре северного зала, чтобы опустить решётку!"
        DungeonType.MUSHROOM_DUNGEON -> "Заросшие врата преграждают путь к сокровищнице и боссу. Пробудите споры в нужном порядке."
        DungeonType.CRYSTAL_LABYRINTH -> "Энергетический барьер держит южное крыло. Сведите световой луч через призмы в приёмник."
        DungeonType.ANCIENT_RUINS -> "Печать жрецов перекрывает глубину руин. Найдите правильный цикл рун Солнца, Луны и Звезды."
        DungeonType.FIRE_CATACOMBS -> "Лавовый заслон не пропустит к Титану Инферно, пока оба клапана не будут перекрыты."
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
        rng: Random,
        addPillars: Boolean
    ) {
        for (y in room.y until room.y + room.h) {
            for (x in room.x until room.x + room.w) {
                val idx = y * width + x
                if (idx !in tiles.indices) continue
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
        // Symmetrical architectural pillars inside wide exploration/mini-boss halls
        if (addPillars && room.w >= 11 && room.h >= 8) {
            val offsets = listOf(-3 to -2, 3 to -2, -3 to 2, 3 to 2)
            for ((dx, dy) in offsets) {
                val px = room.cx + dx
                val py = room.cy + dy
                if (px in (room.x + 2)..(room.x + room.w - 3) && py in (room.y + 2)..(room.y + room.h - 3)) {
                    tiles[py * width + px] = DungeonTileKind.WALL
                }
            }
        }
    }

    private fun carveBossArena(
        tiles: Array<DungeonTileKind>,
        width: Int,
        room: Room,
        type: DungeonType,
        variantIndex: Int
    ) {
        for (y in room.y until room.y + room.h) {
            for (x in room.x until room.x + room.w) {
                val idx = y * width + x
                if (idx !in tiles.indices) continue
                // Rounded / octagonal corner bevels on variant 1 & 2 for distinct boss arena silhouette
                val cornerDist = minOf(x - room.x, room.x + room.w - 1 - x) + minOf(y - room.y, room.y + room.h - 1 - y)
                if (variantIndex != 0 && cornerDist <= 1) {
                    tiles[idx] = DungeonTileKind.WALL
                    continue
                }
                tiles[idx] = when {
                    type == DungeonType.FIRE_CATACOMBS &&
                        (x == room.x + 2 || x == room.x + room.w - 3) &&
                        abs(y - room.cy) <= 3 -> DungeonTileKind.HEATED_FLOOR
                    type == DungeonType.ANCIENT_RUINS &&
                        (abs(x - room.cx) == 3 && abs(y - room.cy) <= 3 || abs(y - room.cy) == 3 && abs(x - room.cx) <= 3) -> DungeonTileKind.RUNE_FLOOR
                    type == DungeonType.ABANDONED_MINE &&
                        (y == room.cy - 3 || y == room.cy + 3) &&
                        x in (room.x + 2)..(room.x + room.w - 3) -> DungeonTileKind.RAIL_FLOOR
                    else -> DungeonTileKind.FLOOR
                }
            }
        }
        // Arena tactical cover pillars (never blocking boss spawn center or chest)
        val pillarCoords = listOf(
            room.cx - 4 to room.cy - 3,
            room.cx + 4 to room.cy - 3,
            room.cx - 4 to room.cy + 2,
            room.cx + 4 to room.cy + 2
        )
        for ((px, py) in pillarCoords) {
            if (px in (room.x + 2)..(room.x + room.w - 3) && py in (room.y + 2)..(room.y + room.h - 3)) {
                tiles[py * width + px] = DungeonTileKind.WALL
            }
        }
    }

    private fun carveCorridorClamped(
        tiles: Array<DungeonTileKind>,
        width: Int,
        height: Int,
        x1: Int,
        y1: Int,
        x2: Int,
        y2: Int,
        minY: Int,
        maxY: Int
    ) {
        var cx = x1
        var cy = y1.coerceIn(minY, maxY)
        val ty = y2.coerceIn(minY, maxY)
        while (cx != x2) {
            carveBrush3x3Clamped(tiles, width, height, cx, cy, minY, maxY)
            cx += if (x2 > cx) 1 else -1
        }
        while (cy != ty) {
            carveBrush3x3Clamped(tiles, width, height, cx, cy, minY, maxY)
            cy += if (ty > cy) 1 else -1
        }
        carveBrush3x3Clamped(tiles, width, height, x2, ty, minY, maxY)
    }

    private fun carveBrush3x3Clamped(
        tiles: Array<DungeonTileKind>,
        width: Int,
        height: Int,
        cx: Int,
        cy: Int,
        minY: Int,
        maxY: Int
    ) {
        for (dy in -1..1) {
            for (dx in -1..1) {
                val nx = cx + dx
                val ny = cy + dy
                if (nx in 1 until width - 1 && ny in minY..maxY && ny in 1 until height - 1) {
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

    private fun pickEnemyKind(type: DungeonType, rng: Random): EnemyKind = when (type) {
        DungeonType.ABANDONED_MINE -> if (rng.nextBoolean()) EnemyKind.STONE_BEETLE else EnemyKind.UNDERGROUND_SLIME
        DungeonType.MUSHROOM_DUNGEON -> if (rng.nextFloat() < 0.68f) EnemyKind.GLOW_SHROOM_FIEND else EnemyKind.UNDERGROUND_SLIME
        DungeonType.CRYSTAL_LABYRINTH -> if (rng.nextFloat() < 0.68f) EnemyKind.CRYSTAL_GUARD else EnemyKind.UNDERGROUND_SLIME
        DungeonType.ANCIENT_RUINS -> if (rng.nextFloat() < 0.68f) EnemyKind.ANCIENT_GUARDIAN else EnemyKind.STONE_BEETLE
        DungeonType.FIRE_CATACOMBS -> if (rng.nextFloat() < 0.65f) EnemyKind.MAGMA_ELEMENTAL else EnemyKind.STONE_BEETLE
    }
}
