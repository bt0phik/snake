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
 * Generates large, diverse, multi-room seamless walk-in surface dungeon structures across all 17 biomes.
 * Every dungeon sits directly on the surface map like a giant cutaway house: solid perimeter/divider walls,
 * wide staircase + flanking guardian pillars, animated locked/unlocked doorway, rich biome interior floors,
 * carpets, glowing runes, braziers, multiple loot chests, and rare harvestable resource nodes.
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
        val flipX = ((h / 7) % 2) == 1

        val interiorMask = LinkedHashSet<GridPos>(160)
        val internalWalls = LinkedHashSet<GridPos>(32)
        val pillars = LinkedHashSet<GridPos>(16)

        fun addRect(dx1: Int, dx2: Int, dy1: Int, dy2: Int) {
            for (dy in dy1..dy2) {
                for (dx in dx1..dx2) {
                    val fx = if (flipX && variant == 5) -dx else dx
                    interiorMask.add(GridPos(anchorGx + fx, anchorGy + dy))
                }
            }
        }

        fun addWall(dx: Int, dy: Int) {
            val fx = if (flipX && variant == 5) -dx else dx
            internalWalls.add(GridPos(anchorGx + fx, anchorGy + dy))
        }

        fun addPillar(dx: Int, dy: Int) {
            val fx = if (flipX && variant == 5) -dx else dx
            pillars.add(GridPos(anchorGx + fx, anchorGy + dy))
        }

        val chestCandidates = ArrayList<GridPos>(6)
        val nodeCandidates = ArrayList<GridPos>(8)
        val propList = ArrayList<Pair<GridPos, DungeonInteriorPropKind>>(24)

        fun addChestSpot(dx: Int, dy: Int) {
            val fx = if (flipX && variant == 5) -dx else dx
            chestCandidates.add(GridPos(anchorGx + fx, anchorGy + dy))
        }

        fun addNodeSpot(dx: Int, dy: Int) {
            val fx = if (flipX && variant == 5) -dx else dx
            nodeCandidates.add(GridPos(anchorGx + fx, anchorGy + dy))
        }

        fun addProp(dx: Int, dy: Int, kind: DungeonInteriorPropKind) {
            val fx = if (flipX && variant == 5) -dx else dx
            propList.add(GridPos(anchorGx + fx, anchorGy + dy) to kind)
        }

        when (variant) {
            0 -> {
                // GRAND WINGED HALL (15x9) — Directly echoes user's sketch: wide central hall + flaring side wings
                addRect(-7, 7, -8, 0)
                // Remove bottom outer corners under wings for authentic monumental portico silhouette
                for (dx in -7..-4) interiorMask.remove(GridPos(anchorGx + dx, anchorGy))
                for (dx in 4..7) interiorMask.remove(GridPos(anchorGx + dx, anchorGy))
                // Dividing walls separating central hall from left/right treasure wings (wide 2-tile archways at dy = -4..-3)
                for (dy in -7..-1) {
                    if (dy != -4 && dy != -3) {
                        addWall(-3, dy)
                        addWall(3, dy)
                    }
                }
                addPillar(-1, -5)
                addPillar(1, -5)

                addChestSpot(0, -6)
                addChestSpot(-5, -6)
                addChestSpot(5, -6)

                addNodeSpot(-5, -2)
                addNodeSpot(5, -2)
                addNodeSpot(-6, -4)
                addNodeSpot(6, -4)

                // Carpet runner straight from doorway up to treasure altar
                for (dy in -5..0) addProp(0, dy, DungeonInteriorPropKind.CARPET)
                addProp(0, -4, DungeonInteriorPropKind.RUNE_CIRCLE)
                addProp(-2, -1, DungeonInteriorPropKind.BRAZIER)
                addProp(2, -1, DungeonInteriorPropKind.BRAZIER)
                addProp(-4, -5, DungeonInteriorPropKind.BRAZIER)
                addProp(4, -5, DungeonInteriorPropKind.BRAZIER)
                addProp(-6, -6, DungeonInteriorPropKind.GOLD_PILE)
                addProp(6, -6, DungeonInteriorPropKind.CRATE)
            }
            1 -> {
                // PILLARED CATHEDRAL SANCTUM (13x11) — Soaring nave, side aisles, glowing northern apse
                addRect(-6, 6, -10, 0)
                // Recessed entry portico corners
                for (dx in -6..-3) interiorMask.remove(GridPos(anchorGx + dx, anchorGy))
                for (dx in 3..6) interiorMask.remove(GridPos(anchorGx + dx, anchorGy))
                // Twin colonnade pillar rows forming grand aisles
                for (dy in listOf(-7, -5, -3)) {
                    addPillar(-3, dy)
                    addPillar(3, dy)
                }
                // Rear sanctum arch wall
                for (dx in -5..-2) addWall(dx, -8)
                for (dx in 2..5) addWall(dx, -8)

                addChestSpot(0, -9)
                addChestSpot(-4, -9)
                addChestSpot(4, -9)

                addNodeSpot(-5, -4)
                addNodeSpot(5, -4)
                addNodeSpot(-5, -6)
                addNodeSpot(5, -6)

                for (dy in -8..0) addProp(0, dy, DungeonInteriorPropKind.CARPET)
                addProp(0, -5, DungeonInteriorPropKind.RUNE_CIRCLE)
                addProp(-2, -1, DungeonInteriorPropKind.BRAZIER)
                addProp(2, -1, DungeonInteriorPropKind.BRAZIER)
                addProp(-2, -7, DungeonInteriorPropKind.BRAZIER)
                addProp(2, -7, DungeonInteriorPropKind.BRAZIER)
                addProp(-4, -2, DungeonInteriorPropKind.BONES)
                addProp(4, -2, DungeonInteriorPropKind.CRATE)
            }
            2 -> {
                // CRUCIFORM CITADEL (15x11) — Wide cross fortress with 3 distinct wing vaults
                addRect(-3, 3, -10, 0)   // Central vertical nave
                addRect(-7, 7, -7, -2)   // Wide east-west armory & alchemy wings

                addPillar(-2, -6)
                addPillar(2, -6)
                addPillar(-2, -3)
                addPillar(2, -3)

                addChestSpot(0, -9)
                addChestSpot(-6, -4)
                addChestSpot(6, -4)

                addNodeSpot(-6, -6)
                addNodeSpot(6, -6)
                addNodeSpot(-5, -3)
                addNodeSpot(5, -3)

                for (dy in -8..0) addProp(0, dy, DungeonInteriorPropKind.CARPET)
                for (dx in -5..5) addProp(dx, -4, DungeonInteriorPropKind.BANNER_RUG)
                addProp(0, -4, DungeonInteriorPropKind.RUNE_CIRCLE)
                addProp(-2, -1, DungeonInteriorPropKind.BRAZIER)
                addProp(2, -1, DungeonInteriorPropKind.BRAZIER)
                addProp(-1, -8, DungeonInteriorPropKind.BRAZIER)
                addProp(1, -8, DungeonInteriorPropKind.BRAZIER)
                addProp(-4, -6, DungeonInteriorPropKind.GOLD_PILE)
                addProp(4, -6, DungeonInteriorPropKind.CRATE)
            }
            3 -> {
                // TWIN-CHAMBER CATACOMB (15x9) — Wide double-hall labyrinth with inner dividing wall & archways
                addRect(-7, 7, -8, 0)
                // Inner horizontal divider creating southern foyer and twin northern vaults
                for (dx in -6..6) {
                    if (dx !in listOf(-4, -3, 3, 4)) addWall(dx, -3)
                }
                // Central vertical divider between West & East vaults (with rear passage at dy = -6)
                for (dy in -7..-4) {
                    if (dy != -6) addWall(0, dy)
                }

                addChestSpot(-5, -7)
                addChestSpot(5, -7)
                addChestSpot(-2, -5)

                addNodeSpot(-6, -5)
                addNodeSpot(6, -5)
                addNodeSpot(2, -5)
                addNodeSpot(-5, -1)

                for (dy in -2..0) addProp(0, dy, DungeonInteriorPropKind.CARPET)
                addProp(-4, -5, DungeonInteriorPropKind.RUNE_CIRCLE)
                addProp(4, -5, DungeonInteriorPropKind.RUNE_CIRCLE)
                addProp(-2, -1, DungeonInteriorPropKind.BRAZIER)
                addProp(2, -1, DungeonInteriorPropKind.BRAZIER)
                addProp(-2, -7, DungeonInteriorPropKind.BRAZIER)
                addProp(2, -7, DungeonInteriorPropKind.BRAZIER)
                addProp(5, -1, DungeonInteriorPropKind.CRATE)
            }
            4 -> {
                // OCTAGONAL GRAND TEMPLE (13x11) — Chamfered monumental rotunda with inner sanctuary ring
                for (dy in -10..0) {
                    for (dx in -6..6) {
                        val cornerCut = (abs(dx) + abs(dy + 5)) > 8
                        if (!cornerCut) interiorMask.add(GridPos(anchorGx + dx, anchorGy + dy))
                    }
                }
                // Keep wide flat entrance facade at southern front
                addRect(-3, 3, -2, 0)
                // Inner sanctuary ring of glowing pillars
                addPillar(-2, -3)
                addPillar(2, -3)
                addPillar(-2, -7)
                addPillar(2, -7)

                addChestSpot(0, -5)
                addChestSpot(0, -9)

                addNodeSpot(-4, -5)
                addNodeSpot(4, -5)
                addNodeSpot(-3, -7)
                addNodeSpot(3, -7)
                addNodeSpot(0, -7)

                for (dy in -8..0) addProp(0, dy, DungeonInteriorPropKind.CARPET)
                addProp(0, -5, DungeonInteriorPropKind.RUNE_CIRCLE)
                addProp(-1, -1, DungeonInteriorPropKind.BRAZIER)
                addProp(1, -1, DungeonInteriorPropKind.BRAZIER)
                addProp(-3, -3, DungeonInteriorPropKind.GOLD_PILE)
                addProp(3, -3, DungeonInteriorPropKind.GOLD_PILE)
            }
            else -> {
                // ASYMMETRIC L-KEEP CRYPT (15x11) — Sweeping side gallery + hidden rear treasure crypt
                addRect(-4, 4, -10, 0)   // Main keep tower
                addRect(4, 7, -8, -1)    // Wide asymmetric gallery wing (mirrored by flipX)
                // Dividing wall with doorway into rear crypt chamber
                for (dx in -3..3) {
                    if (dx != 0 && dx != 1) addWall(dx, -6)
                }
                addPillar(4, -5)
                addPillar(4, -3)

                addChestSpot(-2, -9)
                addChestSpot(2, -9)
                addChestSpot(6, -6)

                addNodeSpot(-2, -4)
                addNodeSpot(6, -3)
                addNodeSpot(6, -7)
                addNodeSpot(-3, -2)

                for (dy in -8..0) addProp(0, dy, DungeonInteriorPropKind.CARPET)
                addProp(0, -8, DungeonInteriorPropKind.RUNE_CIRCLE)
                addProp(5, -4, DungeonInteriorPropKind.BANNER_RUG)
                addProp(-2, -1, DungeonInteriorPropKind.BRAZIER)
                addProp(2, -1, DungeonInteriorPropKind.BRAZIER)
                addProp(5, -2, DungeonInteriorPropKind.BRAZIER)
                addProp(-3, -7, DungeonInteriorPropKind.BONES)
                addProp(3, -7, DungeonInteriorPropKind.CRATE)
            }
        }

        val doorway = GridPos(anchorGx, anchorGy)
        // Guarantee entrance foyer right behind doorway is wide & unobstructed
        for (dy in -2..-1) {
            for (dx in -1..1) {
                interiorMask.add(GridPos(anchorGx + dx, anchorGy + dy))
                internalWalls.remove(GridPos(anchorGx + dx, anchorGy + dy))
                pillars.remove(GridPos(anchorGx + dx, anchorGy + dy))
            }
        }
        interiorMask.add(doorway)
        internalWalls.remove(doorway)
        pillars.remove(doorway)

        // Compute outer wall perimeter enclosing interiorMask
        val walls = LinkedHashSet<GridPos>()
        val floor = LinkedHashSet<GridPos>()
        for (p in interiorMask) {
            val isEdge = GridPos(p.x + 1, p.y) !in interiorMask ||
                GridPos(p.x - 1, p.y) !in interiorMask ||
                GridPos(p.x, p.y + 1) !in interiorMask ||
                GridPos(p.x, p.y - 1) !in interiorMask
            when {
                p == doorway -> floor.add(p)
                isEdge || p in internalWalls -> walls.add(p)
                p in pillars -> walls.add(p)
                else -> floor.add(p)
            }
        }
        // Guarantee doorway & step inside remain walkable floor
        walls.remove(doorway)
        floor.add(doorway)
        val insideEntry = GridPos(anchorGx, anchorGy - 1)
        walls.remove(insideEntry)
        floor.add(insideEntry)

        // Assign chest tiers based on dungeonType & hash
        val chestTiers = when (dungeonType) {
            DungeonType.ANCIENT_RUINS -> listOf(ResourceNodeType.CHEST_ANCIENT, ResourceNodeType.CHEST_GOLDEN, ResourceNodeType.CHEST_IRON)
            DungeonType.FIRE_CATACOMBS -> listOf(ResourceNodeType.CHEST_GOLDEN, ResourceNodeType.CHEST_ANCIENT, ResourceNodeType.CHEST_IRON)
            DungeonType.CRYSTAL_LABYRINTH -> listOf(ResourceNodeType.CHEST_MAGIC, ResourceNodeType.CHEST_ANCIENT, ResourceNodeType.CHEST_IRON)
            DungeonType.MUSHROOM_DUNGEON -> listOf(ResourceNodeType.CHEST_MAGIC, ResourceNodeType.CHEST_GOLDEN, ResourceNodeType.CHEST_WOODEN)
            DungeonType.ABANDONED_MINE -> listOf(ResourceNodeType.CHEST_IRON, ResourceNodeType.CHEST_GOLDEN, ResourceNodeType.CHEST_WOODEN)
        }
        val chests = ArrayList<Pair<GridPos, ResourceNodeType>>(chestCandidates.size)
        for ((idx, pos) in chestCandidates.withIndex()) {
            if (pos in floor && pos != doorway) {
                chests.add(pos to chestTiers[idx % chestTiers.size])
            }
        }
        val chestSet = chests.map { it.first }.toSet()

        // Assign rare harvestable biome/dungeon nodes inside side wings
        val nodePalette = innerNodePaletteFor(biome, dungeonType)
        val innerNodes = ArrayList<Triple<GridPos, ResourceNodeType, SurvivalItemType?>>(nodeCandidates.size)
        for ((idx, pos) in nodeCandidates.withIndex()) {
            if (pos in floor && pos !in chestSet && pos != doorway && pos != insideEntry) {
                val (nType, drop) = nodePalette[(idx + h) % nodePalette.size]
                innerNodes.add(Triple(pos, nType, drop))
            }
        }

        // Biome atmospheric accent props scattered on empty interior floor tiles
        val biomePropKind = when (biome) {
            BiomeType.MUSHROOM_WASTES, BiomeType.TOXIC_SWAMPS -> DungeonInteriorPropKind.SPORE_PATCH
            BiomeType.CRYSTAL_CAVES, BiomeType.ICE_LANDS -> DungeonInteriorPropKind.CRYSTAL_SHARD
            BiomeType.FIRE_LANDS, BiomeType.DARK_WASTES -> DungeonInteriorPropKind.BONES
            BiomeType.HONEY_HIVE, BiomeType.DESERT -> DungeonInteriorPropKind.GOLD_PILE
            else -> DungeonInteriorPropKind.CRATE
        }
        val props = propList.filter { it.first in floor }.toMutableList()
        if (props.size < 10) {
            for (p in floor) {
                if (props.size >= 14) break
                if (p in chestSet || p == doorway || p == insideEntry) continue
                val ph = abs(p.x * 31 + p.y * 17 + h)
                if (ph % 13 == 0) {
                    props.add(p to biomePropKind)
                }
            }
        }

        // Twin flanking guardian pillars right beside the wide staircase outside the front doorway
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
            props = props,
            minX = allPoints.minOf { it.x },
            maxX = allPoints.maxOf { it.x },
            minY = allPoints.minOf { it.y },
            maxY = allPoints.maxOf { it.y }
        )
    }

    private fun innerNodePaletteFor(
        biome: BiomeType,
        dungeonType: DungeonType
    ): List<Pair<ResourceNodeType, SurvivalItemType?>> = when (biome) {
        BiomeType.MUSHROOM_WASTES -> listOf(
            ResourceNodeType.GLOW_MUSHROOM_PICK to null,
            ResourceNodeType.CRYSTAL_CLUSTER to SurvivalItemType.CRYSTAL,
            ResourceNodeType.MUSHROOM_PICK to null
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
                ResourceNodeType.IRON_VEIN to SurvivalItemType.IRON_ORE,
                ResourceNodeType.COAL_VEIN to SurvivalItemType.COAL
            )
        }
    }
}
