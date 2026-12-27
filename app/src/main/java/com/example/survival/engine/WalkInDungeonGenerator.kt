package com.example.survival.engine

import com.example.model.BiomeType
import com.example.model.GridPos
import com.example.survival.model.DungeonInteriorPropKind
import com.example.survival.model.DungeonType
import com.example.survival.model.ResourceNodeType
import com.example.survival.model.SurvivalItemType
import com.example.survival.model.WalkInDungeonLayout
import kotlin.math.abs

/**
 * Generates massive, diverse, multi-wing seamless walk-in surface dungeon fortresses across all 17 biomes.
 * Each dungeon sits directly on the surface map like a giant cutaway castle/cathedral (21-23 wide x 17-19 deep):
 * - Grand southern foyer, wide side treasure wings, connecting colonnades & archways
 * - Monumental northern Boss Arena hosting a live biome/dungeon Boss with Phase 2 & AoE telegraphs
 * - Side wing dungeon guards, enchanted Healing Basin spring, statues, sarcophagi, cauldrons & braziers
 * - 4-5 real loot chests (including deep Vault Chests packed with unique relics & treasures)
 * - 5-7 rare harvestable resource nodes matched to biome & dungeon theme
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
        val flipX = variant == 5 && ((h / 7) % 2) == 1

        fun mapDx(dx: Int): Int = if (flipX) -dx else dx

        val interiorMask = LinkedHashSet<GridPos>(420)
        val internalWalls = LinkedHashSet<GridPos>(96)
        val pillars = LinkedHashSet<GridPos>(40)
        val bossArena = LinkedHashSet<GridPos>(80)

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

        fun addPillar(dx: Int, dy: Int) {
            pillars.add(GridPos(anchorGx + mapDx(dx), anchorGy + dy))
        }

        val chestCandidates = ArrayList<Pair<GridPos, Boolean>>(8) // (pos, isVault)
        val nodeCandidates = ArrayList<GridPos>(10)
        val guardCandidates = ArrayList<GridPos>(6)
        val propList = ArrayList<Pair<GridPos, DungeonInteriorPropKind>>(48)
        var bossSpot = GridPos(anchorGx, anchorGy - 12)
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

        fun setBoss(dx: Int, dy: Int) {
            bossSpot = GridPos(anchorGx + mapDx(dx), anchorGy + dy)
        }

        fun setFountain(dx: Int, dy: Int) {
            fountainSpot = GridPos(anchorGx + mapDx(dx), anchorGy + dy)
        }

        when (variant) {
            0 -> {
                // GRAND WINGED CITADEL (23x17) — Monumental wide wings + central hall + grand northern Boss Throne Arena
                addRect(-11, 11, -16, 0)
                // Recessed monumental entrance portico echoing user's sketch
                removeRect(-11, -5, -1, 0)
                removeRect(5, 11, -1, 0)

                // Dividing walls for West/East Grand Wings (wide 3-tile archways at dy = -6..-4)
                for (dy in -15..-2) {
                    if (dy !in -6..-4 && dy !in -13..-11) {
                        addWall(-5, dy)
                        addWall(5, dy)
                    }
                }
                // South wall separating main nave from Boss Throne Arena (wide 5-tile grand gate at dx = -2..2)
                for (dx in -4..4) {
                    if (dx !in -2..2) addWall(dx, -9)
                }

                // Grand colonnade pillars framing the nave & throne arena
                addPillar(-2, -6)
                addPillar(2, -6)
                addPillar(-3, -13)
                addPillar(3, -13)

                setBoss(0, -12)
                addArenaRect(-4, 4, -15, -10)
                addProp(0, -12, DungeonInteriorPropKind.BOSS_THRONE_SIGIL)

                addGuard(-8, -5)
                addGuard(8, -5)
                addGuard(0, -5)

                setFountain(-8, -11)
                addProp(-8, -11, DungeonInteriorPropKind.HEALING_BASIN)

                // Vault chests behind the boss & in deep side vaults
                addChest(0, -15, isVault = true)
                addChest(-9, -14, isVault = true)
                addChest(9, -14, isVault = true)
                addChest(-9, -3, isVault = false)
                addChest(9, -3, isVault = false)

                addNode(-10, -7)
                addNode(10, -7)
                addNode(-7, -7)
                addNode(7, -7)
                addNode(-10, -11)
                addNode(10, -11)

                for (dy in -14..0) addProp(0, dy, DungeonInteriorPropKind.CARPET)
                addProp(0, -5, DungeonInteriorPropKind.RUNE_CIRCLE)
                addProp(-3, -1, DungeonInteriorPropKind.TORCH_PILLAR)
                addProp(3, -1, DungeonInteriorPropKind.TORCH_PILLAR)
                addProp(-4, -10, DungeonInteriorPropKind.BRAZIER)
                addProp(4, -10, DungeonInteriorPropKind.BRAZIER)
                addProp(-4, -15, DungeonInteriorPropKind.STATUE)
                addProp(4, -15, DungeonInteriorPropKind.STATUE)
                addProp(-7, -14, DungeonInteriorPropKind.GOLD_PILE)
                addProp(7, -14, DungeonInteriorPropKind.GOLD_PILE)
                addProp(8, -11, DungeonInteriorPropKind.CAULDRON)
                addProp(-6, -3, DungeonInteriorPropKind.SARCOPHAGUS)
                addProp(6, -3, DungeonInteriorPropKind.CRATE)
            }
            1 -> {
                // PILLARED CATHEDRAL SANCTUM (21x19) — Soaring nave, transept chapels & monumental circular Boss Apse
                addRect(-10, 10, -18, 0)
                removeRect(-10, -4, -1, 0)
                removeRect(4, 10, -1, 0)
                removeRect(-10, -9, -18, -16)
                removeRect(9, 10, -18, -16)

                // Twin cathedral colonnade rows
                for (dy in listOf(-4, -7, -10)) {
                    addPillar(-3, dy)
                    addPillar(3, dy)
                }
                // Chapel divider walls with broad archways
                for (dy in -14..-3) {
                    if (dy !in -9..-7 && dy !in -13..-12) {
                        addWall(-6, dy)
                        addWall(6, dy)
                    }
                }
                // Apse entrance archway pillars
                addWall(-4, -12)
                addWall(4, -12)
                addPillar(-2, -15)
                addPillar(2, -15)

                setBoss(0, -15)
                addArenaRect(-5, 5, -17, -13)
                addProp(0, -15, DungeonInteriorPropKind.BOSS_THRONE_SIGIL)

                addGuard(-8, -8)
                addGuard(8, -8)
                addGuard(0, -6)

                setFountain(8, -13)
                addProp(8, -13, DungeonInteriorPropKind.HEALING_BASIN)

                addChest(0, -17, isVault = true)
                addChest(-8, -14, isVault = true)
                addChest(8, -4, isVault = false)
                addChest(-8, -4, isVault = false)
                addChest(3, -17, isVault = true)

                addNode(-9, -6)
                addNode(9, -6)
                addNode(-9, -11)
                addNode(9, -11)
                addNode(-5, -16)
                addNode(5, -16)

                for (dy in -16..0) addProp(0, dy, DungeonInteriorPropKind.CARPET)
                for (dx in -5..5) if (dx != 0) addProp(dx, -8, DungeonInteriorPropKind.BANNER_RUG)
                addProp(0, -8, DungeonInteriorPropKind.RUNE_CIRCLE)
                addProp(-2, -1, DungeonInteriorPropKind.TORCH_PILLAR)
                addProp(2, -1, DungeonInteriorPropKind.TORCH_PILLAR)
                addProp(-4, -13, DungeonInteriorPropKind.BRAZIER)
                addProp(4, -13, DungeonInteriorPropKind.BRAZIER)
                addProp(-4, -17, DungeonInteriorPropKind.STATUE)
                addProp(4, -17, DungeonInteriorPropKind.STATUE)
                addProp(-8, -12, DungeonInteriorPropKind.SARCOPHAGUS)
                addProp(7, -10, DungeonInteriorPropKind.CAULDRON)
                addProp(-7, -3, DungeonInteriorPropKind.GOLD_PILE)
            }
            2 -> {
                // CRUCIFORM GREAT FORTRESS (23x19) — Massive cross fortress with West/East vault wings & North Boss Keep
                addRect(-6, 6, -18, 0)
                addRect(-11, 11, -11, -4)
                addRect(-10, 10, -18, -12)
                removeRect(-11, -10, -18, -17)
                removeRect(10, 11, -18, -17)

                // Inner wing barricades with wide central gates
                for (dy in -10..-5) {
                    if (dy !in -8..-6) {
                        addWall(-6, dy)
                        addWall(6, dy)
                    }
                }
                for (dx in -5..5) {
                    if (dx !in -2..2) addWall(dx, -11)
                }
                addPillar(-3, -6)
                addPillar(3, -6)
                addPillar(-4, -14)
                addPillar(4, -14)

                setBoss(0, -15)
                addArenaRect(-5, 5, -17, -12)
                addProp(0, -15, DungeonInteriorPropKind.BOSS_THRONE_SIGIL)

                addGuard(-9, -7)
                addGuard(9, -7)
                addGuard(0, -7)

                setFountain(-8, -14)
                addProp(-8, -14, DungeonInteriorPropKind.HEALING_BASIN)

                addChest(0, -17, isVault = true)
                addChest(-10, -9, isVault = true)
                addChest(10, -9, isVault = true)
                addChest(-9, -5, isVault = false)
                addChest(9, -5, isVault = false)

                addNode(-9, -10)
                addNode(9, -10)
                addNode(-8, -6)
                addNode(8, -6)
                addNode(8, -14)
                addNode(8, -16)

                for (dy in -16..0) addProp(0, dy, DungeonInteriorPropKind.CARPET)
                addProp(0, -7, DungeonInteriorPropKind.RUNE_CIRCLE)
                addProp(-3, -1, DungeonInteriorPropKind.TORCH_PILLAR)
                addProp(3, -1, DungeonInteriorPropKind.TORCH_PILLAR)
                addProp(-5, -12, DungeonInteriorPropKind.BRAZIER)
                addProp(5, -12, DungeonInteriorPropKind.BRAZIER)
                addProp(-5, -17, DungeonInteriorPropKind.STATUE)
                addProp(5, -17, DungeonInteriorPropKind.STATUE)
                addProp(7, -15, DungeonInteriorPropKind.GOLD_PILE)
                addProp(-7, -16, DungeonInteriorPropKind.SARCOPHAGUS)
                addProp(10, -7, DungeonInteriorPropKind.CAULDRON)
                addProp(-4, -3, DungeonInteriorPropKind.CRATE)
            }
            3 -> {
                // TWIN-VAULT CATACOMB (23x17) — Dual symmetrical crypt chambers feeding north to Boss Sanctum
                addRect(-11, 11, -16, 0)
                removeRect(-11, -5, -1, 0)
                removeRect(5, 11, -1, 0)

                // Dividing walls shaping twin crypt halls & central corridor
                for (dy in -10..-2) {
                    if (dy !in -6..-4) {
                        addWall(-4, dy)
                        addWall(4, dy)
                    }
                }
                for (dx in -10..10) {
                    if (dx !in -2..2 && dx !in -8..-7 && dx !in 7..8) {
                        addWall(dx, -10)
                    }
                }
                addPillar(-7, -6)
                addPillar(7, -6)
                addPillar(-4, -13)
                addPillar(4, -13)

                setBoss(0, -13)
                addArenaRect(-5, 5, -15, -11)
                addProp(0, -13, DungeonInteriorPropKind.BOSS_THRONE_SIGIL)

                addGuard(-8, -4)
                addGuard(8, -4)
                addGuard(0, -5)

                setFountain(9, -13)
                addProp(9, -13, DungeonInteriorPropKind.HEALING_BASIN)

                addChest(0, -15, isVault = true)
                addChest(-10, -14, isVault = true)
                addChest(10, -3, isVault = false)
                addChest(-10, -3, isVault = false)
                addChest(-10, -8, isVault = true)

                addNode(-9, -6)
                addNode(9, -6)
                addNode(-6, -8)
                addNode(6, -8)
                addNode(-8, -13)
                addNode(8, -15)

                for (dy in -14..0) addProp(0, dy, DungeonInteriorPropKind.CARPET)
                addProp(0, -6, DungeonInteriorPropKind.RUNE_CIRCLE)
                addProp(-3, -1, DungeonInteriorPropKind.TORCH_PILLAR)
                addProp(3, -1, DungeonInteriorPropKind.TORCH_PILLAR)
                addProp(-6, -3, DungeonInteriorPropKind.SARCOPHAGUS)
                addProp(6, -3, DungeonInteriorPropKind.SARCOPHAGUS)
                addProp(-5, -11, DungeonInteriorPropKind.BRAZIER)
                addProp(5, -11, DungeonInteriorPropKind.BRAZIER)
                addProp(-3, -15, DungeonInteriorPropKind.STATUE)
                addProp(3, -15, DungeonInteriorPropKind.STATUE)
                addProp(-9, -13, DungeonInteriorPropKind.GOLD_PILE)
                addProp(7, -12, DungeonInteriorPropKind.CAULDRON)
                addProp(10, -8, DungeonInteriorPropKind.BONES)
            }
            4 -> {
                // OCTAGONAL GRAND TEMPLE (21x19) — Monumental chamfered rotunda with inner ring & Boss Arena heart
                addRect(-10, 10, -18, 0)
                // Chamfer all four outer corners into a dramatic octagonal fortress temple
                removeRect(-10, -8, -18, -16)
                removeRect(8, 10, -18, -16)
                removeRect(-10, -8, -2, 0)
                removeRect(8, 10, -2, 0)
                removeRect(-7, -5, -1, 0)
                removeRect(5, 7, -1, 0)

                // Octagonal inner sanctuary colonnade ring
                for (dx in listOf(-4, 4)) {
                    for (dy in listOf(-5, -9, -13)) addPillar(dx, dy)
                }
                addPillar(-2, -15)
                addPillar(2, -15)
                addPillar(-7, -9)
                addPillar(7, -9)

                setBoss(0, -12)
                addArenaRect(-3, 3, -15, -9)
                addProp(0, -12, DungeonInteriorPropKind.BOSS_THRONE_SIGIL)

                addGuard(-7, -6)
                addGuard(7, -6)
                addGuard(0, -6)

                setFountain(0, -5)
                addProp(0, -5, DungeonInteriorPropKind.HEALING_BASIN)

                addChest(0, -17, isVault = true)
                addChest(-8, -12, isVault = true)
                addChest(8, -12, isVault = true)
                addChest(-8, -4, isVault = false)
                addChest(8, -4, isVault = false)

                addNode(-9, -8)
                addNode(9, -8)
                addNode(-6, -15)
                addNode(6, -15)
                addNode(-9, -11)
                addNode(9, -11)

                for (dy in -16..0) if (dy != -5) addProp(0, dy, DungeonInteriorPropKind.CARPET)
                addProp(-3, -12, DungeonInteriorPropKind.BRAZIER)
                addProp(3, -12, DungeonInteriorPropKind.BRAZIER)
                addProp(-3, -1, DungeonInteriorPropKind.TORCH_PILLAR)
                addProp(3, -1, DungeonInteriorPropKind.TORCH_PILLAR)
                addProp(-5, -16, DungeonInteriorPropKind.STATUE)
                addProp(5, -16, DungeonInteriorPropKind.STATUE)
                addProp(-7, -14, DungeonInteriorPropKind.GOLD_PILE)
                addProp(7, -14, DungeonInteriorPropKind.CAULDRON)
                addProp(-6, -4, DungeonInteriorPropKind.SARCOPHAGUS)
                addProp(6, -4, DungeonInteriorPropKind.CRATE)
            }
            else -> {
                // ASYMMETRIC L-KEEP FORTRESS (23x19) — Sweeping grand wing gallery + dual vault keeps + Boss Throne Hall
                addRect(-6, 11, -18, 0)
                addRect(-11, -6, -12, -4)
                removeRect(5, 11, -1, 0)
                removeRect(-6, -4, -1, 0)

                // Internal keep walls with broad 2-3 tile archways
                for (dy in -17..-2) {
                    if (dy !in -7..-5 && dy !in -14..-12) {
                        addWall(4, dy)
                    }
                }
                for (dx in -5..3) {
                    if (dx !in -2..1) addWall(dx, -10)
                }
                addPillar(-2, -6)
                addPillar(1, -6)
                addPillar(7, -8)
                addPillar(7, -13)

                setBoss(-1, -14)
                addArenaRect(-5, 3, -17, -11)
                addProp(-1, -14, DungeonInteriorPropKind.BOSS_THRONE_SIGIL)

                addGuard(8, -6)
                addGuard(-8, -8)
                addGuard(8, -13)

                setFountain(9, -15)
                addProp(9, -15, DungeonInteriorPropKind.HEALING_BASIN)

                addChest(-1, -17, isVault = true)
                addChest(10, -16, isVault = true)
                addChest(10, -3, isVault = false)
                addChest(-10, -8, isVault = true)
                addChest(-9, -11, isVault = false)

                addNode(9, -9)
                addNode(9, -11)
                addNode(-9, -5)
                addNode(6, -4)
                addNode(6, -16)
                addNode(-4, -8)

                for (dy in -16..0) addProp(0, dy, DungeonInteriorPropKind.CARPET)
                addProp(0, -6, DungeonInteriorPropKind.RUNE_CIRCLE)
                addProp(-2, -1, DungeonInteriorPropKind.TORCH_PILLAR)
                addProp(2, -1, DungeonInteriorPropKind.TORCH_PILLAR)
                addProp(-4, -11, DungeonInteriorPropKind.BRAZIER)
                addProp(2, -11, DungeonInteriorPropKind.BRAZIER)
                addProp(-4, -17, DungeonInteriorPropKind.STATUE)
                addProp(2, -17, DungeonInteriorPropKind.STATUE)
                addProp(8, -16, DungeonInteriorPropKind.GOLD_PILE)
                addProp(6, -10, DungeonInteriorPropKind.SARCOPHAGUS)
                addProp(-8, -6, DungeonInteriorPropKind.CAULDRON)
                addProp(8, -3, DungeonInteriorPropKind.CRATE)
            }
        }

        val doorway = GridPos(anchorGx, anchorGy)
        // Guarantee wide unobstructed entrance foyer right behind the doorway
        for (dy in -3..-1) {
            for (dx in -1..1) {
                interiorMask.add(GridPos(anchorGx + dx, anchorGy + dy))
                internalWalls.remove(GridPos(anchorGx + dx, anchorGy + dy))
                pillars.remove(GridPos(anchorGx + dx, anchorGy + dy))
            }
        }
        interiorMask.add(doorway)
        internalWalls.remove(doorway)
        pillars.remove(doorway)

        // Ensure boss spawn & 3x3 ring around boss remain clear floor
        for (dy in -1..1) {
            for (dx in -1..1) {
                val p = GridPos(bossSpot.x + dx, bossSpot.y + dy)
                interiorMask.add(p)
                internalWalls.remove(p)
                pillars.remove(p)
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

        for ((idx, pair) in chestCandidates.withIndex()) {
            val (pos, isVault) = pair
            if (pos in floor && pos != doorway && pos != bossSpot) {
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
        for ((idx, pos) in nodeCandidates.withIndex()) {
            if (pos in floor && pos !in chestSet && pos != doorway && pos != insideEntry && pos != bossSpot && pos != fountainSpot) {
                val (nType, drop) = nodePalette[(idx + h) % nodePalette.size]
                innerNodes.add(Triple(pos, nType, drop))
            }
        }

        // Biome accent props scattered on remaining empty interior floor tiles
        val biomePropKind = when (biome) {
            BiomeType.MUSHROOM_WASTES, BiomeType.TOXIC_SWAMPS -> DungeonInteriorPropKind.SPORE_PATCH
            BiomeType.CRYSTAL_CAVES, BiomeType.ICE_LANDS -> DungeonInteriorPropKind.CRYSTAL_SHARD
            BiomeType.FIRE_LANDS, BiomeType.DARK_WASTES -> DungeonInteriorPropKind.BONES
            BiomeType.HONEY_HIVE, BiomeType.DESERT -> DungeonInteriorPropKind.GOLD_PILE
            else -> DungeonInteriorPropKind.CRATE
        }
        if (propListMutable.size < 22) {
            for (p in floor) {
                if (propListMutable.size >= 28) break
                if (p in chestSet || p == doorway || p == insideEntry || p == bossSpot || p == fountainSpot) continue
                val ph = abs(p.x * 31 + p.y * 17 + h)
                if (ph % 19 == 0) {
                    propListMutable.add(p to biomePropKind)
                }
            }
        }

        val guards = guardCandidates.filter { it in floor && it != doorway && it != insideEntry && it != bossSpot }
        val resolvedFountain = fountainSpot?.takeIf { it in floor && it !in chestSet && it != bossSpot }
        val resolvedArena = bossArena.filter { it in floor }.toSet()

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
            bossSpawnPos = if (bossSpot in floor) bossSpot else GridPos(anchorGx, anchorGy - 8),
            bossArenaTiles = resolvedArena,
            guardSpawnPositions = guards,
            healingBasinPos = resolvedFountain,
            vaultChestPositions = vaultChests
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
