package com.example.survival.engine

import com.example.survival.model.DungeonClueNote
import com.example.survival.model.DungeonInstance
import com.example.survival.model.DungeonPuzzleElement
import com.example.survival.model.DungeonPuzzleKind
import com.example.survival.model.DungeonTileKind
import com.example.survival.model.DungeonType
import com.example.survival.model.SnakePoint
import kotlin.math.abs

data class PuzzleInteractionResult(
    val interacted: Boolean,
    val solvedNow: Boolean = false,
    val progressReset: Boolean = false,
    val messageTitle: String = "",
    val messageSubtitle: String = ""
)

data class CrystalBeamSegment(
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float
)

object DungeonPuzzles {

    fun kindForDungeon(type: DungeonType): DungeonPuzzleKind = when (type) {
        DungeonType.ABANDONED_MINE -> DungeonPuzzleKind.MINE_RAILS_LEVERS
        DungeonType.MUSHROOM_DUNGEON -> DungeonPuzzleKind.MUSHROOM_SEQUENCE
        DungeonType.CRYSTAL_LABYRINTH -> DungeonPuzzleKind.CRYSTAL_BEAMS
        DungeonType.ANCIENT_RUINS -> DungeonPuzzleKind.RUINS_RUNES
        DungeonType.FIRE_CATACOMBS -> DungeonPuzzleKind.FIRE_VALVES
    }

    /**
     * Computes live crystal light-beam path segments for CRYSTAL_BEAMS puzzles
     * by raycasting from emitters through rotatable mirrors across dungeon tiles.
     */
    fun computeCrystalBeams(dungeon: DungeonInstance): Pair<List<CrystalBeamSegment>, Boolean> {
        if (dungeon.puzzleKind != DungeonPuzzleKind.CRYSTAL_BEAMS) return emptyList<CrystalBeamSegment>() to false
        val emitter = dungeon.puzzleElements.firstOrNull { it.kind == "emitter" }
            ?: return emptyList<CrystalBeamSegment>() to false
        val receivers = dungeon.puzzleElements.filter { it.kind == "receiver" }
        val mirrors = dungeon.puzzleElements.filter { it.kind == "mirror" }.associateBy { it.gx to it.gy }

        val segments = ArrayList<CrystalBeamSegment>(6)
        val hitReceivers = HashSet<String>()
        var cx = emitter.gx
        var cy = emitter.gy
        // Emitter fires Right (1, 0) initially (state holds facing, default 0 = right)
        var dx = 1
        var dy = 0
        var prevX = cx.toFloat()
        var prevY = cy.toFloat()

        var steps = 0
        while (steps < 36) {
            steps++
            cx += dx
            cy += dy
            if (cx !in 0 until dungeon.width || cy !in 0 until dungeon.height) break
            val tile = dungeon.tiles[cy * dungeon.width + cx]
            if (tile == DungeonTileKind.WALL || tile == DungeonTileKind.VOID) {
                segments.add(CrystalBeamSegment(prevX, prevY, cx - dx * 0.45f, cy - dy * 0.45f))
                break
            }

            val rec = receivers.firstOrNull { it.gx == cx && it.gy == cy }
            if (rec != null) {
                hitReceivers.add(rec.id)
                segments.add(CrystalBeamSegment(prevX, prevY, cx.toFloat(), cy.toFloat()))
                break
            }

            val mir = mirrors[cx to cy]
            if (mir != null) {
                segments.add(CrystalBeamSegment(prevX, prevY, cx.toFloat(), cy.toFloat()))
                prevX = cx.toFloat()
                prevY = cy.toFloat()
                // Mirror rotation state 0..3:
                // 0: pass-through horizontal/vertical (unaligned), 1: '/' reflect (dx,dy)->(-dy,-dx),
                // 2: '\' reflect (dx,dy)->(dy,dx), 3: overload / scatter back (-dx,-dy)
                when (mir.state % 4) {
                    1 -> {
                        val ndx = -dy
                        val ndy = -dx
                        dx = ndx
                        dy = ndy
                    }
                    2 -> {
                        val ndx = dy
                        val ndy = dx
                        dx = ndx
                        dy = ndy
                    }
                    3 -> {
                        dx = -dx
                        dy = -dy
                    }
                    else -> {
                        // State 0 lets beam graze straight past without clean focus
                    }
                }
            }
        }
        if (segments.isEmpty() || (segments.last().x2 != cx.toFloat() && segments.last().y2 != cy.toFloat())) {
            val endX = cx.coerceIn(0, dungeon.width - 1).toFloat()
            val endY = cy.coerceIn(0, dungeon.height - 1).toFloat()
            if (abs(endX - prevX) > 0.1f || abs(endY - prevY) > 0.1f) {
                segments.add(CrystalBeamSegment(prevX, prevY, endX, endY))
            }
        }

        val allLit = receivers.isNotEmpty() && hitReceivers.size == receivers.size
        return segments to allLit
    }

    fun nearbyInteractiveElement(
        dungeon: DungeonInstance,
        headX: Float,
        headY: Float,
        maxDist: Float = 1.65f
    ): DungeonPuzzleElement? {
        return dungeon.puzzleElements
            .filter { el ->
                el.kind in setOf("lever", "rail_switch", "mushroom_node", "mirror", "rune_plate", "valve")
            }
            .minByOrNull { el ->
                val dx = el.gx - headX
                val dy = el.gy - headY
                dx * dx + dy * dy
            }
            ?.takeIf { el ->
                val dx = el.gx - headX
                val dy = el.gy - headY
                dx * dx + dy * dy <= maxDist * maxDist
            }
    }

    fun nearbyClueNote(
        dungeon: DungeonInstance,
        headX: Float,
        headY: Float,
        maxDist: Float = 1.65f
    ): DungeonClueNote? {
        return dungeon.clueNotes.minByOrNull { note ->
            val dx = note.gx - headX
            val dy = note.gy - headY
            dx * dx + dy * dy
        }?.takeIf { note ->
            val dx = note.gx - headX
            val dy = note.gy - headY
            dx * dx + dy * dy <= maxDist * maxDist
        }
    }

    fun interactWithElement(
        dungeon: DungeonInstance,
        elementId: String
    ): PuzzleInteractionResult {
        val idx = dungeon.puzzleElements.indexOfFirst { it.id == elementId }
        if (idx < 0) return PuzzleInteractionResult(interacted = false)
        val el = dungeon.puzzleElements[idx]

        return when (dungeon.puzzleKind) {
            DungeonPuzzleKind.MINE_RAILS_LEVERS -> {
                val nextState = (el.state + 1) % el.maxStates.coerceAtLeast(2)
                dungeon.puzzleElements[idx] = el.copy(state = nextState)
                val levers = dungeon.puzzleElements.filter { it.kind == "lever" || it.kind == "rail_switch" }
                val activeCount = levers.count { it.state == 1 }
                val solved = levers.isNotEmpty() && activeCount == levers.size
                if (solved && !dungeon.puzzleSolved) {
                    unlockDungeonPuzzleRewards(dungeon)
                    PuzzleInteractionResult(
                        interacted = true,
                        solvedNow = true,
                        messageTitle = "Путь вагонеток открыт!",
                        messageSubtitle = "Решётка шахты поднята — проход в хранилище и к боссу свободен"
                    )
                } else {
                    PuzzleInteractionResult(
                        interacted = true,
                        messageTitle = "${el.label}: ${if (nextState == 1) "ВКЛ" else "ВЫКЛ"}",
                        messageSubtitle = "Механизм шахты: $activeCount / ${levers.size}"
                    )
                }
            }

            DungeonPuzzleKind.MUSHROOM_SEQUENCE -> {
                if (dungeon.puzzleSolved) {
                    return PuzzleInteractionResult(
                        interacted = true,
                        messageTitle = "Споры уже гармонизированы",
                        messageSubtitle = "Грибной мост открыт"
                    )
                }
                val nodes = dungeon.puzzleElements.filter { it.kind == "mushroom_node" }
                val expectedOrder = nodes.count { it.state == 1 }
                if (el.state == 1) {
                    return PuzzleInteractionResult(
                        interacted = true,
                        messageTitle = "${el.label} уже светится",
                        messageSubtitle = "Порядок: 1 → 2 → 3"
                    )
                }
                if (el.orderIndex == expectedOrder) {
                    dungeon.puzzleElements[idx] = el.copy(state = 1)
                    val nowActive = expectedOrder + 1
                    if (nowActive == nodes.size) {
                        unlockDungeonPuzzleRewards(dungeon)
                        PuzzleInteractionResult(
                            interacted = true,
                            solvedNow = true,
                            messageTitle = "Споры зазвучали в унисон!",
                            messageSubtitle = "Грибные мосты выросли, тайник открыт"
                        )
                    } else {
                        PuzzleInteractionResult(
                            interacted = true,
                            messageTitle = "Активирован гриб #${el.orderIndex + 1}",
                            messageSubtitle = "Последовательность: $nowActive / ${nodes.size}"
                        )
                    }
                } else {
                    for (i in dungeon.puzzleElements.indices) {
                        if (dungeon.puzzleElements[i].kind == "mushroom_node") {
                            dungeon.puzzleElements[i] = dungeon.puzzleElements[i].copy(state = 0)
                        }
                    }
                    PuzzleInteractionResult(
                        interacted = true,
                        progressReset = true,
                        messageTitle = "Неверный порядок спор!",
                        messageSubtitle = "Споры погасли. Ищите подсказку в записке травника (I → II → III)"
                    )
                }
            }

            DungeonPuzzleKind.CRYSTAL_BEAMS -> {
                val nextRot = (el.state + 1) % 4
                dungeon.puzzleElements[idx] = el.copy(state = nextRot)
                val (_, lit) = computeCrystalBeams(dungeon)
                // State 3 bounces back toward emitter -> partial overload resets another mirror if >1 active
                if (nextRot == 3) {
                    var resetOccurred = false
                    for (i in dungeon.puzzleElements.indices) {
                        val other = dungeon.puzzleElements[i]
                        if (other.kind == "mirror" && other.id != el.id && other.state != 0) {
                            dungeon.puzzleElements[i] = other.copy(state = 0)
                            resetOccurred = true
                        }
                    }
                    if (resetOccurred) {
                        return PuzzleInteractionResult(
                            interacted = true,
                            progressReset = true,
                            messageTitle = "Отражение перегрузило соседний кристалл!",
                            messageSubtitle = "Поверните кристаллы снова к приёмнику (углы / и \\)"
                        )
                    }
                }
                if (lit && !dungeon.puzzleSolved) {
                    for (i in dungeon.puzzleElements.indices) {
                        if (dungeon.puzzleElements[i].kind == "receiver") {
                            dungeon.puzzleElements[i] = dungeon.puzzleElements[i].copy(state = 1)
                        }
                    }
                    unlockDungeonPuzzleRewards(dungeon)
                    PuzzleInteractionResult(
                        interacted = true,
                        solvedNow = true,
                        messageTitle = "Луч достиг кристалла энергии!",
                        messageSubtitle = "Световая печать снята"
                    )
                } else {
                    val symbol = when (nextRot) {
                        1 -> "Угол /"
                        2 -> "Угол \\"
                        3 -> "Возврат"
                        else -> "Прямой"
                    }
                    PuzzleInteractionResult(
                        interacted = true,
                        messageTitle = "${el.label}: $symbol",
                        messageSubtitle = "Направьте синий луч света от эмиттера в приёмник"
                    )
                }
            }

            DungeonPuzzleKind.RUINS_RUNES -> {
                if (dungeon.puzzleSolved) {
                    return PuzzleInteractionResult(
                        interacted = true,
                        messageTitle = "Древние руны активны",
                        messageSubtitle = "Святилище и секретный проход открыты"
                    )
                }
                val plates = dungeon.puzzleElements.filter { it.kind == "rune_plate" }
                val expected = plates.count { it.state == 1 }
                if (el.state == 1) {
                    return PuzzleInteractionResult(interacted = true, messageTitle = "${el.label} уже горит")
                }
                if (el.orderIndex == expected) {
                    dungeon.puzzleElements[idx] = el.copy(state = 1)
                    if (expected + 1 == plates.size) {
                        unlockDungeonPuzzleRewards(dungeon)
                        PuzzleInteractionResult(
                            interacted = true,
                            solvedNow = true,
                            messageTitle = "Древние плиты сложились в знак!",
                            messageSubtitle = "Тайная стена рухнула и ворота святилища открыты"
                        )
                    } else {
                        PuzzleInteractionResult(
                            interacted = true,
                            messageTitle = "Руна «${el.label}» пробудилась",
                            messageSubtitle = "Прогресс: ${expected + 1} / ${plates.size}"
                        )
                    }
                } else {
                    for (i in dungeon.puzzleElements.indices) {
                        if (dungeon.puzzleElements[i].kind == "rune_plate") {
                            dungeon.puzzleElements[i] = dungeon.puzzleElements[i].copy(state = 0)
                        }
                    }
                    PuzzleInteractionResult(
                        interacted = true,
                        progressReset = true,
                        messageTitle = "Плиты погасли!",
                        messageSubtitle = "Сверьтесь с каменной стелой: Солнце → Луна → Звезда"
                    )
                }
            }

            DungeonPuzzleKind.FIRE_VALVES -> {
                val nextState = if (el.state == 0) 1 else 0
                dungeon.puzzleElements[idx] = el.copy(state = nextState)
                val valves = dungeon.puzzleElements.filter { it.kind == "valve" }
                val turnedCount = valves.count { it.state == 1 }
                val solved = valves.isNotEmpty() && turnedCount == valves.size
                if (solved && !dungeon.puzzleSolved) {
                    unlockDungeonPuzzleRewards(dungeon)
                    PuzzleInteractionResult(
                        interacted = true,
                        solvedNow = true,
                        messageTitle = "Поток лавы перекрыт!",
                        messageSubtitle = "Остыли базальтовые мосты и открылись врата катакомб"
                    )
                } else {
                    PuzzleInteractionResult(
                        interacted = true,
                        messageTitle = "${el.label}: ${if (nextState == 1) "ЗАКРЫТ" else "ОТКРЫТ"}",
                        messageSubtitle = "Клапаны: $turnedCount / ${valves.size}"
                    )
                }
            }
        }
    }

    /**
     * Converts PUZZLE_GATE and lava/pit obstacles into walkable TEMP_BRIDGE / FLOOR,
     * and opens secret walls where applicable when the dungeon's puzzle is solved.
     */
    fun unlockDungeonPuzzleRewards(dungeon: DungeonInstance) {
        dungeon.puzzleSolved = true
        for (i in dungeon.tiles.indices) {
            when (dungeon.tiles[i]) {
                DungeonTileKind.PUZZLE_GATE -> dungeon.tiles[i] = DungeonTileKind.TEMP_BRIDGE
                DungeonTileKind.HEATED_FLOOR -> {
                    if (dungeon.puzzleKind == DungeonPuzzleKind.FIRE_VALVES) {
                        dungeon.tiles[i] = DungeonTileKind.TEMP_BRIDGE
                    }
                }
                DungeonTileKind.SECRET_WALL -> {
                    if (dungeon.puzzleKind == DungeonPuzzleKind.RUINS_RUNES) {
                        dungeon.tiles[i] = DungeonTileKind.FLOOR
                        dungeon.openedSecretTiles.add(i)
                    }
                }
                else -> Unit
            }
        }
    }
}
