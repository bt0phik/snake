package com.example.survival.engine

import com.example.model.BiomeType
import com.example.model.GridPos
import com.example.survival.model.DungeonInteriorPropKind
import com.example.survival.model.DungeonMechanismKind
import com.example.survival.model.DungeonType
import com.example.survival.model.ResourceNodeType
import com.example.survival.model.SurvivalItemType
import com.example.survival.model.WalkInDungeonLayout
import com.example.survival.model.WalkInMechanism
import com.example.survival.model.WalkInRoomLabel
import kotlin.math.abs

/**
 * Generates gigantic, uniquely engineered multi-room walk-in surface dungeon complexes across all 17 biomes.
 * Each of the 5 dungeon types is 33-35 wide x 27-29 deep with distinct named wings, real interactive room mechanics,
 * sealed inner gates, hazards/rails, treasure vaults, Healing Basin sanctuaries, and a grand northern Boss Arena
 * featuring 3 interactive weakpoint objects so every boss fight plays completely differently:
 *
 * - CRYSTAL_LABYRINTH: True navigable procedural Crystal Maze (2-tile corridors!) + 3 Prism Beacons + 3 Boss Mirrors
 * - ABANDONED_MINE: Real iron minecart rail network + excavation shafts + 3 Rail Levers + 3 Boss Pillar Cores
 * - MUSHROOM_DUNGEON: Living organic spore garden + toxic vents + 3 Spore Nodes + 3 Boss Volatile Spore Pods
 * - ANCIENT_RUINS: Pharaoh sarcophagus crypt + ordered Rune Plate ritual + 3 Boss Judgement Seals
 * - FIRE_CATACOMBS: Flowing magma moat & stone bridges + 3 Cooling Valves (quench lava!) + 3 Boss Frost Orbs
 */
object WalkInDungeonGenerator {

    const val VARIANT_COUNT = 6

    fun generate(
        id: String,
        anchorGx: Int,
        anchorGy: Int,
        biome: BiomeType,
        dungeonType: DungeonType,
        seedHash: Int
    ): WalkInDungeonLayout {
        val h = abs(seedHash)
        val variant = h % VARIANT_COUNT
        val flipX = (h / 7) % 2 == 1

        fun mapDx(dx: Int): Int = if (flipX) -dx else dx

        val interiorMask = LinkedHashSet<GridPos>(900)
        val internalWalls = LinkedHashSet<GridPos>(260)
        val pillars = LinkedHashSet<GridPos>(60)
        val bossArena = LinkedHashSet<GridPos>(120)
        val gates = LinkedHashSet<GridPos>(12)
        val hazards = LinkedHashSet<GridPos>(64)
        val rails = LinkedHashSet<GridPos>(80)

        fun addRect(dx1: Int, dx2: Int, dy1: Int, dy2: Int) {
            for (dy in dy1..dy2) {
                for (dx in dx1..dx2) {
                    interiorMask.add(GridPos(anchorGx + mapDx(dx), anchorGy + dy))
                }
            }
        }

        fun removeRect(dx1: Int, dx2: Int, dy1: Int, dy2: Int) {
            for (dy in dy1..dy2) {
                for (dx in dx1..dx2) {
                    interiorMask.remove(GridPos(anchorGx + mapDx(dx), anchorGy + dy))
                }
            }
        }

        fun addArenaRect(dx1: Int, dx2: Int, dy1: Int, dy2: Int) {
            for (dy in dy1..dy2) {
                for (dx in dx1..dx2) {
                    bossArena.add(GridPos(anchorGx + mapDx(dx), anchorGy + dy))
                }
            }
        }

        fun addWall(dx: Int, dy: Int) {
            internalWalls.add(GridPos(anchorGx + mapDx(dx), anchorGy + dy))
        }

        fun removeWall(dx: Int, dy: Int) {
            internalWalls.remove(GridPos(anchorGx + mapDx(dx), anchorGy + dy))
        }

        fun addPillar(dx: Int, dy: Int) {
            pillars.add(GridPos(anchorGx + mapDx(dx), anchorGy + dy))
        }

        fun addGate(dx: Int, dy: Int) {
            gates.add(GridPos(anchorGx + mapDx(dx), anchorGy + dy))
        }

        fun addHazard(dx: Int, dy: Int) {
            hazards.add(GridPos(anchorGx + mapDx(dx), anchorGy + dy))
        }

        fun addRail(dx: Int, dy: Int, horizontal: Boolean) {
            val p = GridPos(anchorGx + mapDx(dx), anchorGy + dy)
            rails.add(p)
        }

        val chestCandidates = ArrayList<Pair<GridPos, Boolean>>(10)
        val nodeCandidates = ArrayList<GridPos>(12)
        val guardCandidates = ArrayList<GridPos>(8)
        val propList = ArrayList<Pair<GridPos, DungeonInteriorPropKind>>(120)
        val mechList = ArrayList<WalkInMechanism>(10)
        val roomLabels = ArrayList<WalkInRoomLabel>(8)
        var bossSpot = GridPos(anchorGx, anchorGy - 22)
        var fountainSpot: GridPos? = null

        fun addChest(dx: Int, dy: Int, isVault: Boolean = false) {
            chestCandidates.add(GridPos(anchorGx + mapDx(dx), anchorGy + dy) to isVault)
        }

        fun addNode(dx: Int, dy: Int) {
            nodeCandidates.add(GridPos(anchorGx + mapDx(dx), anchorGy + dy))
        }

        fun addGuard(dx: Int, dy: Int) {
            guardCandidates.add(GridPos(anchorGx + mapDx(dx), anchorGy + dy))
        }

        fun addProp(dx: Int, dy: Int, kind: DungeonInteriorPropKind) {
            propList.add(GridPos(anchorGx + mapDx(dx), anchorGy + dy) to kind)
        }

        fun addRailTrack(dx: Int, dy: Int, horizontal: Boolean) {
            addRail(dx, dy, horizontal)
            addProp(dx, dy, if (horizontal) DungeonInteriorPropKind.RAIL_TRACK_H else DungeonInteriorPropKind.RAIL_TRACK_V)
        }

        fun addMechanism(suffix: String, dx: Int, dy: Int, kind: DungeonMechanismKind, orderIndex: Int = 0, isBossArena: Boolean = false) {
            mechList.add(WalkInMechanism("${id}_$suffix", GridPos(anchorGx + mapDx(dx), anchorGy + dy), kind, orderIndex, isBossArena))
        }

        fun addLabel(titleRu: String, dx: Int, dy: Int, accentArgb: Long) {
            roomLabels.add(WalkInRoomLabel(titleRu, GridPos(anchorGx + mapDx(dx), anchorGy + dy), accentArgb))
        }

        fun setBoss(dx: Int, dy: Int) {
            bossSpot = GridPos(anchorGx + mapDx(dx), anchorGy + dy)
        }

        fun setFountain(dx: Int, dy: Int) {
            fountainSpot = GridPos(anchorGx + mapDx(dx), anchorGy + dy)
        }

        val featureNameRu: String

        when (dungeonType) {
            DungeonType.CRYSTAL_LABYRINTH -> {
                featureNameRu = "Лабиринт и Зеркала Призмы"
                // 35 x 29 giant crystal citadel with a TRUE playable maze across the entire central section!
                addRect(-17, 17, -28, 0)
                removeRect(-17, -6, -3, 0)
                removeRect(6, 17, -3, 0)
                removeRect(-17, -15, -28, -26)
                removeRect(15, 17, -28, -26)

                // Walls separating Southern Foyer, Central Maze, and Northern Boss Sanctum
                for (dx in -16..16) {
                    if (dx !in -1..1) {
                        addWall(dx, -4)
                        addWall(dx, -18)
                    } else {
                        addGate(dx, -18)
                    }
                }

                // TRUE PROCEDURAL CRYSTAL MAZE (dx: -16..16, dy: -17..-5) with spacious 2-tile-wide corridors!
                // Logical grid: 8 cols x 3 rows, cell stride = 4 (3 tiles corridor + 1 tile thin wall) -> always smooth for a snake!
                val mazeCols = 8
                val mazeRows = 3
                val cellOriginX = -15 // 8 * 4 = 32 -> spans -15..16
                val cellOriginY = -16 // 3 * 4 = 12 -> spans -16..-5

                // Fill interior maze dividers on wall grid lines
                for (dy in -17..-5) {
                    for (dx in -16..16) {
                        val lx = dx - cellOriginX
                        val ly = dy - cellOriginY
                        if (lx < 0 || ly < 0 || lx % 4 == 3 || ly % 4 == 3) {
                            addWall(dx, dy)
                        }
                    }
                }

                // Deterministic recursive backtracker maze generator
                val visited = Array(mazeRows) { BooleanArray(mazeCols) }
                val stack = ArrayDeque<Pair<Int, Int>>()
                var rngState = (h * 1103515245L + 12345L) and 0x7FFFFFFFL
                fun nextRand(bound: Int): Int {
                    rngState = (rngState * 1103515245L + 12345L) and 0x7FFFFFFFL
                    return ((rngState ushr 8) % bound.toLong()).toInt()
                }
                fun carvePassage(c1: Int, r1: Int, c2: Int, r2: Int) {
                    if (c2 == c1 + 1) {
                        val wx = cellOriginX + c1 * 4 + 3
                        val wyBase = cellOriginY + r1 * 4
                        removeWall(wx, wyBase)
                        removeWall(wx, wyBase + 1)
                    } else if (c2 == c1 - 1) {
                        val wx = cellOriginX + c2 * 4 + 3
                        val wyBase = cellOriginY + r1 * 4
                        removeWall(wx, wyBase)
                        removeWall(wx, wyBase + 1)
                    } else if (r2 == r1 + 1) {
                        val wxBase = cellOriginX + c1 * 4
                        val wy = cellOriginY + r1 * 4 + 3
                        removeWall(wxBase, wy)
                        removeWall(wxBase + 1, wy)
                    } else if (r2 == r1 - 1) {
                        val wxBase = cellOriginX + c1 * 4
                        val wy = cellOriginY + r2 * 4 + 3
                        removeWall(wxBase, wy)
                        removeWall(wxBase + 1, wy)
                    }
                }

                visited[2][3] = true
                stack.addLast(3 to 2)
                while (stack.isNotEmpty()) {
                    val (cx, cy) = stack.last()
                    val neighbors = ArrayList<Pair<Int, Int>>(4)
                    if (cx > 0 && !visited[cy][cx - 1]) neighbors.add((cx - 1) to cy)
                    if (cx < mazeCols - 1 && !visited[cy][cx + 1]) neighbors.add((cx + 1) to cy)
                    if (cy > 0 && !visited[cy - 1][cx]) neighbors.add(cx to (cy - 1))
                    if (cy < mazeRows - 1 && !visited[cy + 1][cx]) neighbors.add(cx to (cy + 1))
                    if (neighbors.isEmpty()) {
                        stack.removeLast()
                    } else {
                        val (nx, ny) = neighbors[nextRand(neighbors.size)]
                        carvePassage(cx, cy, nx, ny)
                        visited[ny][nx] = true
                        stack.addLast(nx to ny)
                    }
                }
                // Carve 2 extra loops so exploration flows smoothly
                carvePassage(1, 1, 2, 1)
                carvePassage(5, 1, 6, 1)
                // Guarantee wide openings from southern foyer & up to northern sealed gate
                for (dx in -2..2) removeWall(dx, -5)
                for (dx in -2..2) removeWall(dx, -17)
                removeWall(-1, -4); removeWall(0, -4); removeWall(1, -4)
                removeWall(-2, -16); removeWall(-1, -16); removeWall(0, -16); removeWall(1, -16)

                // Separate East Healing Sanctuary & West Crystal Treasury inside Northern Wing
                for (dy in -27..-19) {
                    if (dy !in -24..-22) {
                        addWall(-9, dy)
                        addWall(9, dy)
                    }
                }

                // 3 Prism Beacons hidden across the actual maze (West, North-East, Mid-East)
                addMechanism("prism_1", -14, -15, DungeonMechanismKind.PRISM_BEACON, 0)
                addMechanism("prism_2", 14, -15, DungeonMechanismKind.PRISM_BEACON, 1)
                addMechanism("prism_3", -14, -7, DungeonMechanismKind.PRISM_BEACON, 2)

                // Northern Boss Sanctum & 3 interactive Prism Mirrors to laser-blast the Crystal Dragon
                setBoss(0, -23)
                addArenaRect(-8, 8, -27, -19)
                addProp(0, -23, DungeonInteriorPropKind.BOSS_THRONE_SIGIL)
                addMechanism("bm_1", -6, -21, DungeonMechanismKind.BOSS_PRISM_MIRROR, 0, isBossArena = true)
                addMechanism("bm_2", 6, -21, DungeonMechanismKind.BOSS_PRISM_MIRROR, 1, isBossArena = true)
                addMechanism("bm_3", 0, -26, DungeonMechanismKind.BOSS_PRISM_MIRROR, 2, isBossArena = true)

                addGuard(-10, -11)
                addGuard(10, -11)
                addGuard(2, -11)
                addGuard(0, -2)

                setFountain(13, -23)
                addProp(13, -23, DungeonInteriorPropKind.HEALING_BASIN)

                addChest(14, -7, isVault = false)
                addChest(-14, -11, isVault = false)
                addChest(-13, -23, isVault = true)
                addChest(-13, -26, isVault = true)
                addChest(0, -27, isVault = true)

                addNode(-10, -7); addNode(10, -7); addNode(-6, -15); addNode(6, -15)
                addNode(-11, -20); addNode(11, -20); addNode(-15, -24); addNode(15, -24)

                // Decorative crystal obelisks & prism pads inside foyer, maze & arena
                for (dy in -3..0) addProp(0, dy, DungeonInteriorPropKind.CARPET)
                addProp(-4, -1, DungeonInteriorPropKind.TORCH_PILLAR)
                addProp(4, -1, DungeonInteriorPropKind.TORCH_PILLAR)
                addProp(-4, -3, DungeonInteriorPropKind.CRYSTAL_OBELISK)
                addProp(4, -3, DungeonInteriorPropKind.CRYSTAL_OBELISK)
                addProp(-7, -20, DungeonInteriorPropKind.CRYSTAL_OBELISK)
                addProp(7, -20, DungeonInteriorPropKind.CRYSTAL_OBELISK)
                addProp(-7, -26, DungeonInteriorPropKind.STATUE)
                addProp(7, -26, DungeonInteriorPropKind.STATUE)
                addProp(-14, -15, DungeonInteriorPropKind.PRISM_PAD)
                addProp(14, -15, DungeonInteriorPropKind.PRISM_PAD)
                addProp(-14, -7, DungeonInteriorPropKind.PRISM_PAD)
                addProp(-6, -21, DungeonInteriorPropKind.PRISM_PAD)
                addProp(6, -21, DungeonInteriorPropKind.PRISM_PAD)
                addProp(0, -26, DungeonInteriorPropKind.PRISM_PAD)

                addLabel("Зеркальный вестибюль", 0, -2, 0xFF7CE8FFL)
                addLabel("Кристальный лабиринт", -6, -11, 0xFF47CBE8L)
                addLabel("Сокровищница", -13, -21, 0xFFFFD54FL)
                addLabel("Источник", 13, -20, 0xFF6EF5E0L)
                addLabel("Арена Дракона", 0, -20, 0xFFBFFBFFL)
            }

            DungeonType.ABANDONED_MINE -> {
                featureNameRu = "Рельсы, Вагонетки и Рычаги"
                // 35 x 27 sprawling mine with iron tracks, excavation wings, ore depot & quarry boss pit
                addRect(-17, 17, -26, 0)
                removeRect(-17, -7, -2, 0)
                removeRect(7, 17, -2, 0)

                // Dividing mine bulkheads creating 5 distinct industrial wings
                for (dy in -15..-2) {
                    if (dy !in -10..-7) {
                        addWall(-6, dy)
                        addWall(6, dy)
                    }
                }
                for (dx in -16..16) {
                    if (dx !in -1..1) {
                        addWall(dx, -16)
                    } else {
                        addGate(dx, -16)
                    }
                }
                for (dy in -25..-17) {
                    if (dy !in -22..-20) {
                        addWall(-9, dy)
                        addWall(9, dy)
                    }
                }

                // Grand Iron Minecart Track Network connecting entrance -> West Shaft -> East Depot -> Gate!
                for (dy in -15..0) addRailTrack(0, dy, horizontal = false)
                for (dx in -14..14) addRailTrack(dx, -8, horizontal = true)
                for (dy in -13..-4) {
                    addRailTrack(-12, dy, horizontal = false)
                    addRailTrack(12, dy, horizontal = false)
                }

                // Minecarts & Ore Heaps
                addProp(-12, -11, DungeonInteriorPropKind.MINECART)
                addProp(12, -11, DungeonInteriorPropKind.MINECART)
                addProp(0, -13, DungeonInteriorPropKind.MINECART)
                addProp(-15, -5, DungeonInteriorPropKind.ORE_HEAP)
                addProp(15, -5, DungeonInteriorPropKind.ORE_HEAP)
                addProp(-15, -13, DungeonInteriorPropKind.ORE_HEAP)
                addProp(15, -13, DungeonInteriorPropKind.ORE_HEAP)

                // 3 Rail Levers to unlock the northern reinforced quarry gate
                addMechanism("lever_1", -14, -8, DungeonMechanismKind.MINE_LEVER, 0)
                addMechanism("lever_2", 14, -8, DungeonMechanismKind.MINE_LEVER, 1)
                addMechanism("lever_3", 0, -14, DungeonMechanismKind.MINE_LEVER, 2)

                // Support Pillars inside the main hall & northern Quarry Arena
                addPillar(-3, -5); addPillar(3, -5)
                addPillar(-3, -12); addPillar(3, -12)

                setBoss(0, -21)
                addArenaRect(-8, 8, -25, -17)
                addProp(0, -21, DungeonInteriorPropKind.BOSS_THRONE_SIGIL)
                // 3 Shatterable Support Pillar Cores in the Stone Golem's quarry
                addMechanism("bp_1", -6, -19, DungeonMechanismKind.BOSS_PILLAR_CORE, 0, isBossArena = true)
                addMechanism("bp_2", 6, -19, DungeonMechanismKind.BOSS_PILLAR_CORE, 1, isBossArena = true)
                addMechanism("bp_3", 0, -24, DungeonMechanismKind.BOSS_PILLAR_CORE, 2, isBossArena = true)

                addGuard(-10, -5); addGuard(10, -5); addGuard(0, -6); addGuard(-12, -21)

                setFountain(13, -21)
                addProp(13, -21, DungeonInteriorPropKind.HEALING_BASIN)

                addChest(-15, -14, isVault = false)
                addChest(15, -14, isVault = false)
                addChest(-13, -24, isVault = true)
                addChest(13, -24, isVault = true)
                addChest(0, -25, isVault = true)

                addNode(-9, -12); addNode(9, -12); addNode(-9, -4); addNode(9, -4)
                addNode(-14, -19); addNode(14, -19); addNode(-4, -14); addNode(4, -14)

                addProp(-3, -1, DungeonInteriorPropKind.TORCH_PILLAR)
                addProp(3, -1, DungeonInteriorPropKind.TORCH_PILLAR)
                addProp(-7, -25, DungeonInteriorPropKind.STATUE)
                addProp(7, -25, DungeonInteriorPropKind.STATUE)
                addProp(-6, -17, DungeonInteriorPropKind.BRAZIER)
                addProp(6, -17, DungeonInteriorPropKind.BRAZIER)
                addProp(-12, -24, DungeonInteriorPropKind.GOLD_PILE)
                addProp(14, -4, DungeonInteriorPropKind.CRATE)
                addProp(-14, -4, DungeonInteriorPropKind.CRATE)

                addLabel("Главный забой", 0, -3, 0xFFFFB74DL)
                addLabel("Западная ветка", -11, -10, 0xFFD9A66CL)
                addLabel("Склад руды", 11, -10, 0xFFD9A66CL)
                addLabel("Хранилище", -13, -19, 0xFFFFD54FL)
                addLabel("Карьер Голема", 0, -18, 0xFFFF9B42L)
            }

            DungeonType.MUSHROOM_DUNGEON -> {
                featureNameRu = "Живой Сад и Взрывные Споры"
                // 33 x 29 organic rounded mushroom cathedral with living spore garden & toxic vents
                addRect(-16, 16, -28, 0)
                removeRect(-16, -13, -28, -25)
                removeRect(13, 16, -28, -25)
                removeRect(-16, -13, -3, 0)
                removeRect(13, 16, -3, 0)
                removeRect(-12, -6, -1, 0)
                removeRect(6, 12, -1, 0)

                // Organic curved dividers for West Alchemy Lab, Central Spore Garden, East Mycelium Thicket
                for (dy in -16..-4) {
                    if (dy !in -11..-8) {
                        addWall(-7, dy)
                        addWall(7, dy)
                    }
                }
                for (dx in -15..15) {
                    if (dx !in -1..1) {
                        addWall(dx, -17)
                    } else {
                        addGate(dx, -17)
                    }
                }
                for (dy in -26..-18) {
                    if (dy !in -23..-21) {
                        addWall(-8, dy)
                        addWall(8, dy)
                    }
                }

                // Living Spore Garden mushroom islands & toxic vents (quelled when all 3 Spore Nodes are activated!)
                addPillar(-3, -8); addPillar(3, -8)
                addPillar(-3, -13); addPillar(3, -13)
                for (p in listOf(-4 to -6, 4 to -6, -1 to -10, 1 to -10, -4 to -14, 4 to -14, -11 to -10, 11 to -10)) {
                    addHazard(p.first, p.second)
                    addProp(p.first, p.second, DungeonInteriorPropKind.SPORE_VENT)
                }
                for (p in listOf(-12 to -6, 12 to -6, -11 to -14, 11 to -14, 0 to -12, -5 to -10, 5 to -10)) {
                    addProp(p.first, p.second, DungeonInteriorPropKind.GLOW_SHROOM_CLUSTER)
                }
                addProp(0, -10, DungeonInteriorPropKind.MYCELIUM_RING)
                addProp(-11, -12, DungeonInteriorPropKind.CAULDRON)
                addProp(-13, -12, DungeonInteriorPropKind.CAULDRON)

                // 3 Glowing Spore Nodes to deactivate vents & open the root gate
                addMechanism("spore_1", -12, -8, DungeonMechanismKind.SPORE_NODE, 0)
                addMechanism("spore_2", 12, -8, DungeonMechanismKind.SPORE_NODE, 1)
                addMechanism("spore_3", 0, -15, DungeonMechanismKind.SPORE_NODE, 2)

                setBoss(0, -22)
                addArenaRect(-7, 7, -26, -18)
                addProp(0, -22, DungeonInteriorPropKind.BOSS_THRONE_SIGIL)
                // 3 Volatile Spore Pods around the Mushroom Warden's apse
                addMechanism("bsp_1", -5, -20, DungeonMechanismKind.BOSS_SPORE_POD, 0, isBossArena = true)
                addMechanism("bsp_2", 5, -20, DungeonMechanismKind.BOSS_SPORE_POD, 1, isBossArena = true)
                addMechanism("bsp_3", 0, -25, DungeonMechanismKind.BOSS_SPORE_POD, 2, isBossArena = true)

                addGuard(-11, -7); addGuard(11, -7); addGuard(0, -7); addGuard(11, -22)

                setFountain(-12, -22)
                addProp(-12, -22, DungeonInteriorPropKind.HEALING_BASIN)

                addChest(-13, -14, isVault = false)
                addChest(13, -14, isVault = false)
                addChest(-11, -24, isVault = true)
                addChest(11, -24, isVault = true)
                addChest(0, -27, isVault = true)

                addNode(-10, -5); addNode(10, -5); addNode(-14, -10); addNode(14, -10)
                addNode(-10, -20); addNode(10, -20); addNode(-5, -15); addNode(5, -15)

                for (dy in -3..0) addProp(0, dy, DungeonInteriorPropKind.CARPET)
                addProp(-3, -1, DungeonInteriorPropKind.TORCH_PILLAR)
                addProp(3, -1, DungeonInteriorPropKind.TORCH_PILLAR)
                addProp(-6, -19, DungeonInteriorPropKind.GLOW_SHROOM_CLUSTER)
                addProp(6, -19, DungeonInteriorPropKind.GLOW_SHROOM_CLUSTER)
                addProp(-6, -26, DungeonInteriorPropKind.STATUE)
                addProp(6, -26, DungeonInteriorPropKind.STATUE)

                addLabel("Споровый грот", 0, -2, 0xFFFF95E0L)
                addLabel("Живой сад мицелия", 0, -9, 0xFFF279C8L)
                addLabel("Лаборатория", -12, -11, 0xFFC58CFFL)
                addLabel("Чаща спор", 12, -11, 0xFF7BFFB0L)
                addLabel("Трон Стража", 0, -19, 0xFFFFE0F4L)
            }

            DungeonType.ANCIENT_RUINS -> {
                featureNameRu = "Рунный Ритуал (1→2→3)"
                // 35 x 29 grand Egyptian/Pharaoh temple complex with Sarcophagus Crypt & Ordered Rune Hall
                addRect(-17, 17, -28, 0)
                removeRect(-17, -6, -3, 0)
                removeRect(6, 17, -3, 0)

                // Dividing walls: West Tomb Crypt, Central Obelisk Hall, East Rune Ritual Sanctum
                for (dy in -16..-4) {
                    if (dy !in -11..-8) {
                        addWall(-6, dy)
                        addWall(6, dy)
                    }
                }
                for (dx in -16..16) {
                    if (dx !in -1..1) {
                        addWall(dx, -17)
                    } else {
                        addGate(dx, -17)
                    }
                }
                for (dy in -27..-18) {
                    if (dy !in -24..-21) {
                        addWall(-9, dy)
                        addWall(9, dy)
                    }
                }

                // Grand Obelisk Hall pillars & Sun-Dial centerpiece
                for (dy in listOf(-6, -10, -14)) {
                    addPillar(-3, dy)
                    addPillar(3, dy)
                }
                addProp(0, -10, DungeonInteriorPropKind.SUN_DIAL)
                addProp(-4, -3, DungeonInteriorPropKind.OBELISK)
                addProp(4, -3, DungeonInteriorPropKind.OBELISK)
                addProp(-12, -7, DungeonInteriorPropKind.SARCOPHAGUS)
                addProp(-12, -11, DungeonInteriorPropKind.SARCOPHAGUS)
                addProp(-12, -14, DungeonInteriorPropKind.SARCOPHAGUS)
                addProp(-14, -7, DungeonInteriorPropKind.SARCOPHAGUS)
                addProp(-14, -14, DungeonInteriorPropKind.SARCOPHAGUS)

                // 3 ORDERED Rune Plates (1 -> 2 -> 3) inside East Ritual Hall to unseal the northern Temple Gate
                addMechanism("rune_1", 10, -6, DungeonMechanismKind.RUNE_PLATE, 1)
                addMechanism("rune_2", 14, -10, DungeonMechanismKind.RUNE_PLATE, 2)
                addMechanism("rune_3", 10, -14, DungeonMechanismKind.RUNE_PLATE, 3)
                addProp(10, -6, DungeonInteriorPropKind.RUNE_SLAB)
                addProp(14, -10, DungeonInteriorPropKind.RUNE_SLAB)
                addProp(10, -14, DungeonInteriorPropKind.RUNE_SLAB)

                setBoss(0, -23)
                addArenaRect(-8, 8, -27, -18)
                addProp(0, -23, DungeonInteriorPropKind.BOSS_THRONE_SIGIL)
                // 3 ORDERED Judgement Seals inside Ancient Keeper's Sanctum (call down Golden Lightning Bolt!)
                addMechanism("brs_1", -6, -20, DungeonMechanismKind.BOSS_RUNE_SEAL, 1, isBossArena = true)
                addMechanism("brs_2", 6, -20, DungeonMechanismKind.BOSS_RUNE_SEAL, 2, isBossArena = true)
                addMechanism("brs_3", 0, -26, DungeonMechanismKind.BOSS_RUNE_SEAL, 3, isBossArena = true)

                addGuard(-10, -9); addGuard(11, -10); addGuard(0, -7); addGuard(-13, -22)

                setFountain(13, -22)
                addProp(13, -22, DungeonInteriorPropKind.HEALING_BASIN)

                addChest(-15, -10, isVault = false)
                addChest(15, -14, isVault = false)
                addChest(-13, -26, isVault = true)
                addChest(13, -26, isVault = true)
                addChest(0, -27, isVault = true)

                addNode(-9, -6); addNode(9, -6); addNode(-9, -15); addNode(9, -15)
                addNode(-15, -20); addNode(15, -20); addNode(-15, -24); addNode(15, -24)

                for (dy in -16..0) if (dy != -10) addProp(0, dy, DungeonInteriorPropKind.CARPET)
                for (dy in -26..-18) if (dy != -23) addProp(0, dy, DungeonInteriorPropKind.CARPET)
                addProp(-3, -1, DungeonInteriorPropKind.TORCH_PILLAR)
                addProp(3, -1, DungeonInteriorPropKind.TORCH_PILLAR)
                addProp(-7, -19, DungeonInteriorPropKind.OBELISK)
                addProp(7, -19, DungeonInteriorPropKind.OBELISK)
                addProp(-7, -26, DungeonInteriorPropKind.STATUE)
                addProp(7, -26, DungeonInteriorPropKind.STATUE)
                addProp(-13, -20, DungeonInteriorPropKind.GOLD_PILE)

                addLabel("Зал Обелисков", 0, -3, 0xFFFFD54FL)
                addLabel("Гробница", -12, -5, 0xFFD9C08CL)
                addLabel("Зал Рун (1→2→3)", 12, -5, 0xFFFFE57FL)
                addLabel("Святилище Оазиса", 13, -19, 0xFF6EF5E0L)
                addLabel("Алтарь Хранителя", 0, -19, 0xFFFFD54FL)
            }

            DungeonType.FIRE_CATACOMBS -> {
                featureNameRu = "Лавовый Ров и Вентили Холода"
                // 35 x 29 obsidian volcanic fortress split by a glowing Lava Moat & Stone Bridges!
                addRect(-17, 17, -28, 0)
                removeRect(-17, -6, -3, 0)
                removeRect(6, 17, -3, 0)

                // Dividing forge walls
                for (dy in -16..-4) {
                    if (dy !in -11..-8) {
                        addWall(-7, dy)
                        addWall(7, dy)
                    }
                }
                for (dx in -16..16) {
                    if (dx !in -1..1) {
                        addWall(dx, -17)
                    } else {
                        addGate(dx, -17)
                    }
                }
                for (dy in -27..-18) {
                    if (dy !in -24..-21) {
                        addWall(-9, dy)
                        addWall(9, dy)
                    }
                }

                // Wide glowing LAVA CHANNEL moat spanning the central hall at dy = -10..-9, crossed by stone bridges!
                for (dx in -6..6) {
                    for (dy in -10..-9) {
                        if (dx !in -1..1 && dx !in -6..-5 && dx !in 5..6) {
                            addHazard(dx, dy)
                            addProp(dx, dy, DungeonInteriorPropKind.LAVA_CHANNEL)
                        } else {
                            addProp(dx, dy, DungeonInteriorPropKind.STONE_BRIDGE)
                        }
                    }
                }
                // Extra corner lava basins inside the Boss Arena corners
                for (p in listOf(-7 to -19, -6 to -19, 6 to -19, 7 to -19, -7 to -26, 7 to -26)) {
                    addHazard(p.first, p.second)
                    addProp(p.first, p.second, DungeonInteriorPropKind.LAVA_CHANNEL)
                }

                // Forge Anvils & Magma Grates
                addProp(-12, -13, DungeonInteriorPropKind.FORGE_ANVIL)
                addProp(12, -13, DungeonInteriorPropKind.FORGE_ANVIL)
                addProp(-11, -6, DungeonInteriorPropKind.MAGMA_GRATE)
                addProp(11, -6, DungeonInteriorPropKind.MAGMA_GRATE)

                // 3 Cooling Valves (quench the lava moat & unseal the obsidian gate!)
                addMechanism("valve_1", -13, -9, DungeonMechanismKind.COOLING_VALVE, 0)
                addMechanism("valve_2", 13, -9, DungeonMechanismKind.COOLING_VALVE, 1)
                addMechanism("valve_3", 0, -14, DungeonMechanismKind.COOLING_VALVE, 2)

                setBoss(0, -23)
                addArenaRect(-8, 8, -27, -18)
                addProp(0, -23, DungeonInteriorPropKind.BOSS_THRONE_SIGIL)
                // 3 Frost Cooling Orbs inside Inferno Titan's crater
                addMechanism("bfo_1", -5, -21, DungeonMechanismKind.BOSS_FROST_ORB, 0, isBossArena = true)
                addMechanism("bfo_2", 5, -21, DungeonMechanismKind.BOSS_FROST_ORB, 1, isBossArena = true)
                addMechanism("bfo_3", 0, -26, DungeonMechanismKind.BOSS_FROST_ORB, 2, isBossArena = true)

                addGuard(-11, -6); addGuard(11, -6); addGuard(0, -6); addGuard(12, -22)

                setFountain(-13, -22)
                addProp(-13, -22, DungeonInteriorPropKind.HEALING_BASIN)

                addChest(-15, -14, isVault = false)
                addChest(15, -14, isVault = false)
                addChest(-14, -26, isVault = true)
                addChest(14, -26, isVault = true)
                addChest(0, -27, isVault = true)

                addNode(-10, -14); addNode(10, -14); addNode(-14, -5); addNode(14, -5)
                addNode(-14, -19); addNode(14, -19); addNode(-5, -14); addNode(5, -14)

                addProp(-3, -1, DungeonInteriorPropKind.TORCH_PILLAR)
                addProp(3, -1, DungeonInteriorPropKind.TORCH_PILLAR)
                addProp(-4, -12, DungeonInteriorPropKind.BRAZIER)
                addProp(4, -12, DungeonInteriorPropKind.BRAZIER)
                addProp(-4, -26, DungeonInteriorPropKind.STATUE)
                addProp(4, -26, DungeonInteriorPropKind.STATUE)
                addProp(-12, -26, DungeonInteriorPropKind.GOLD_PILE)
                addProp(12, -20, DungeonInteriorPropKind.CAULDRON)

                addLabel("Преддверие Кузни", 0, -3, 0xFFFF8642L)
                addLabel("Река Лавы", 0, -11, 0xFFFF5232L)
                addLabel("Плавильня", -12, -15, 0xFFFF9E44L)
                addLabel("Арсенал пепла", 12, -15, 0xFFFF9E44L)
                addLabel("Кратер Титана", 0, -19, 0xFFFFCF54L)
            }
        }

        val doorway = GridPos(anchorGx, anchorGy)
        // Guarantee wide unobstructed entrance foyer right behind the doorway
        for (dy in -3..-1) {
            for (dx in -2..2) {
                interiorMask.add(GridPos(anchorGx + dx, anchorGy + dy))
                internalWalls.remove(GridPos(anchorGx + dx, anchorGy + dy))
                pillars.remove(GridPos(anchorGx + dx, anchorGy + dy))
                gates.remove(GridPos(anchorGx + dx, anchorGy + dy))
            }
        }
        interiorMask.add(doorway)
        internalWalls.remove(doorway)
        pillars.remove(doorway)
        gates.remove(doorway)

        // Ensure boss spawn & 3x3 ring around boss remain completely clear floor
        for (dy in -1..1) {
            for (dx in -1..1) {
                val p = GridPos(bossSpot.x + dx, bossSpot.y + dy)
                interiorMask.add(p)
                internalWalls.remove(p)
                pillars.remove(p)
                gates.remove(p)
                hazards.remove(p)
            }
        }

        // Compute outer perimeter wall enclosing interiorMask
        val walls = LinkedHashSet<GridPos>()
        val floor = LinkedHashSet<GridPos>()
        for (p in interiorMask) {
            val isEdge = GridPos(p.x + 1, p.y) !in interiorMask ||
                GridPos(p.x - 1, p.y) !in interiorMask ||
                GridPos(p.x, p.y + 1) !in interiorMask ||
                GridPos(p.x, p.y - 1) !in interiorMask
            when {
                p == doorway -> floor.add(p)
                p in gates -> floor.add(p)
                isEdge || p in internalWalls || p in pillars -> walls.add(p)
                else -> floor.add(p)
            }
        }
        val insideEntry = GridPos(anchorGx, anchorGy - 1)
        walls.remove(doorway)
        walls.remove(insideEntry)
        floor.add(doorway)
        floor.add(insideEntry)

        // Assign high-tier chest types based on dungeonType & vault status
        val vaultChestTiers = listOf(ResourceNodeType.CHEST_ANCIENT, ResourceNodeType.CHEST_MAGIC, ResourceNodeType.CHEST_GOLDEN)
        val regularChestTiers = when (dungeonType) {
            DungeonType.ANCIENT_RUINS -> listOf(ResourceNodeType.CHEST_GOLDEN, ResourceNodeType.CHEST_IRON)
            DungeonType.FIRE_CATACOMBS -> listOf(ResourceNodeType.CHEST_GOLDEN, ResourceNodeType.CHEST_MAGIC)
            DungeonType.CRYSTAL_LABYRINTH -> listOf(ResourceNodeType.CHEST_MAGIC, ResourceNodeType.CHEST_GOLDEN)
            DungeonType.MUSHROOM_DUNGEON -> listOf(ResourceNodeType.CHEST_MAGIC, ResourceNodeType.CHEST_IRON)
            DungeonType.ABANDONED_MINE -> listOf(ResourceNodeType.CHEST_GOLDEN, ResourceNodeType.CHEST_IRON)
        }
        val chests = ArrayList<Pair<GridPos, ResourceNodeType>>(chestCandidates.size)
        val vaultChests = LinkedHashSet<GridPos>()
        val propListMutable = propList.filter { it.first in floor }.toMutableList()
        val resolvedGates = gates.filter { it in floor }.toSet()

        for ((idx, pair) in chestCandidates.withIndex()) {
            val (pos, isVault) = pair
            if (pos in floor && pos !in resolvedGates && pos != doorway && pos != bossSpot) {
                val cType = if (isVault) vaultChestTiers[idx % vaultChestTiers.size] else regularChestTiers[idx % regularChestTiers.size]
                chests.add(pos to cType)
                if (isVault) {
                    vaultChests.add(pos)
                    propListMutable.add(pos to DungeonInteriorPropKind.TREASURE_PEDESTAL)
                }
            }
        }
        val chestSet = chests.map { it.first }.toSet()

        // Rare harvestable biome/dungeon resource nodes in side halls
        val nodePalette = innerNodePaletteFor(biome, dungeonType)
        val innerNodes = ArrayList<Triple<GridPos, ResourceNodeType, SurvivalItemType?>>(nodeCandidates.size)
        val mechPositions = mechList.map { it.pos }.toSet()
        for ((idx, pos) in nodeCandidates.withIndex()) {
            if (pos in floor && pos !in chestSet && pos !in resolvedGates && pos !in mechPositions &&
                pos != doorway && pos != insideEntry && pos != bossSpot && pos != fountainSpot
            ) {
                val (nType, drop) = nodePalette[(idx + h) % nodePalette.size]
                innerNodes.add(Triple(pos, nType, drop))
            }
        }

        // Biome accent props scattered sparsely on remaining floor tiles
        val biomePropKind = when (biome) {
            BiomeType.MUSHROOM_WASTES, BiomeType.TOXIC_SWAMPS -> DungeonInteriorPropKind.SPORE_PATCH
            BiomeType.CRYSTAL_CAVES, BiomeType.ICE_LANDS -> DungeonInteriorPropKind.CRYSTAL_SHARD
            BiomeType.FIRE_LANDS, BiomeType.DARK_WASTES -> DungeonInteriorPropKind.BONES
            BiomeType.HONEY_HIVE, BiomeType.DESERT -> DungeonInteriorPropKind.GOLD_PILE
            else -> DungeonInteriorPropKind.CRATE
        }
        var extraCount = 0
        for (p in floor) {
            if (extraCount >= 18) break
            if (p in chestSet || p in resolvedGates || p in mechPositions || p in hazards || p in rails ||
                p == doorway || p == insideEntry || p == bossSpot || p == fountainSpot
            ) continue
            val ph = abs(p.x * 31 + p.y * 17 + h)
            if (ph % 29 == 0) {
                propListMutable.add(p to biomePropKind)
                extraCount++
            }
        }

        // Keep mechanisms strictly on walkable floor (clear wall if accidentally overlapped)
        val finalMechanisms = mechList.filter { it.pos in floor && it.pos !in resolvedGates && it.pos !in chestSet }
        val guards = guardCandidates.filter { it in floor && it !in resolvedGates && it != doorway && it != insideEntry && it != bossSpot }
        val resolvedFountain = fountainSpot?.takeIf { it in floor && it !in chestSet && it != bossSpot }
        val resolvedArena = bossArena.filter { it in floor }.toSet()
        val resolvedHazards = hazards.filter { it in floor && it !in resolvedGates && it !in mechPositions }.toSet()
        val resolvedRails = rails.filter { it in floor }.toSet()

        // Twin flanking guardian pillars right beside the wide entrance staircase
        val guardianPillars = listOf(
            GridPos(anchorGx - 2, anchorGy + 1),
            GridPos(anchorGx + 2, anchorGy + 1)
        )

        val allPoints = walls + floor
        return WalkInDungeonLayout(
            id = id,
            anchorGx = anchorGx,
            anchorGy = anchorGy,
            biome = biome,
            dungeonType = dungeonType,
            layoutVariant = variant,
            wallPositions = walls,
            floorPositions = floor,
            doorwayPos = doorway,
            pillarPositions = pillars.filter { it in walls }.toSet(),
            guardianPillars = guardianPillars,
            chests = chests,
            innerNodes = innerNodes,
            props = propListMutable,
            minX = allPoints.minOf { it.x },
            maxX = allPoints.maxOf { it.x },
            minY = allPoints.minOf { it.y },
            maxY = allPoints.maxOf { it.y },
            bossSpawnPos = if (bossSpot in floor) bossSpot else GridPos(anchorGx, anchorGy - 20),
            bossArenaTiles = resolvedArena,
            guardSpawnPositions = guards,
            healingBasinPos = resolvedFountain,
            vaultChestPositions = vaultChests,
            gatePositions = resolvedGates,
            hazardPositions = resolvedHazards,
            railPositions = resolvedRails,
            mechanisms = finalMechanisms,
            roomLabels = roomLabels,
            themeFeatureNameRu = featureNameRu
        )
    }

    private fun innerNodePaletteFor(
        biome: BiomeType,
        dungeonType: DungeonType
    ): List<Pair<ResourceNodeType, SurvivalItemType?>> = when (biome) {
        BiomeType.MUSHROOM_WASTES -> listOf(
            ResourceNodeType.GLOW_MUSHROOM_PICK to null,
            ResourceNodeType.CRYSTAL_CLUSTER to SurvivalItemType.CRYSTAL,
            ResourceNodeType.RARE_HERB to null
        )
        BiomeType.CRYSTAL_CAVES, BiomeType.ICE_LANDS -> listOf(
            ResourceNodeType.CRYSTAL_CLUSTER to SurvivalItemType.CRYSTAL,
            ResourceNodeType.ICE_SHARD to null,
            ResourceNodeType.IRON_VEIN to SurvivalItemType.IRON_ORE
        )
        BiomeType.FIRE_LANDS, BiomeType.SULFUR_SPRINGS -> listOf(
            ResourceNodeType.BASALT_VEIN to SurvivalItemType.OBSIDIAN,
            ResourceNodeType.OBSIDIAN_NODE to SurvivalItemType.OBSIDIAN,
            ResourceNodeType.COAL_VEIN to SurvivalItemType.COAL
        )
        BiomeType.DESERT -> listOf(
            ResourceNodeType.IRON_VEIN to SurvivalItemType.IRON_ORE,
            ResourceNodeType.CRYSTAL_CLUSTER to SurvivalItemType.CRYSTAL,
            ResourceNodeType.ROCK to SurvivalItemType.STONE
        )
        BiomeType.TOXIC_SWAMPS -> listOf(
            ResourceNodeType.RARE_HERB to null,
            ResourceNodeType.GLOW_MUSHROOM_PICK to null,
            ResourceNodeType.COAL_VEIN to SurvivalItemType.COAL
        )
        BiomeType.ENCHANTED_FOREST, BiomeType.LAVENDER_FIELDS, BiomeType.CHERRY_BLOSSOM -> listOf(
            ResourceNodeType.CRYSTAL_CLUSTER to SurvivalItemType.CRYSTAL,
            ResourceNodeType.RARE_HERB to null,
            ResourceNodeType.GLOW_MUSHROOM_PICK to null
        )
        else -> when (dungeonType) {
            DungeonType.ABANDONED_MINE -> listOf(
                ResourceNodeType.IRON_VEIN to SurvivalItemType.IRON_ORE,
                ResourceNodeType.COAL_VEIN to SurvivalItemType.COAL,
                ResourceNodeType.ROCK to SurvivalItemType.STONE
            )
            DungeonType.CRYSTAL_LABYRINTH -> listOf(
                ResourceNodeType.CRYSTAL_CLUSTER to SurvivalItemType.CRYSTAL,
                ResourceNodeType.IRON_VEIN to SurvivalItemType.IRON_ORE
            )
            DungeonType.FIRE_CATACOMBS -> listOf(
                ResourceNodeType.BASALT_VEIN to SurvivalItemType.OBSIDIAN,
                ResourceNodeType.COAL_VEIN to SurvivalItemType.COAL
            )
            DungeonType.MUSHROOM_DUNGEON -> listOf(
                ResourceNodeType.GLOW_MUSHROOM_PICK to null,
                ResourceNodeType.RARE_HERB to null
            )
            DungeonType.ANCIENT_RUINS -> listOf(
                ResourceNodeType.CRYSTAL_CLUSTER to SurvivalItemType.CRYSTAL,
                ResourceNodeType.IRON_VEIN to SurvivalItemType.IRON_ORE
            )
        }
    }
}
