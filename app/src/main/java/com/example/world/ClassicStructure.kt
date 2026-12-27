package com.example.world

import com.example.model.BiomeType
import com.example.model.GridPos
import kotlin.math.abs
import kotlin.math.hypot

enum class ClassicRoofStyle {
    PITCHED_SHINGLE,
    DOMED_SAND,
    PAGODA_TIERED,
    MUSHROOM_CAP,
    CRYSTAL_PEAK,
    FLAT_BASTION,
    GOTHIC_SPIRE,
    HEX_HIVE,
    IGLOO_DOME,
    STILT_THATCH
}

enum class ClassicEntranceStyle {
    WOOD_STEPS,
    STONE_STEPS,
    TORII_STEPS,
    SANDSTONE_STEPS,
    ICE_STEPS,
    IRON_GRATE_STEPS,
    MOSSY_BOARDWALK,
    CORAL_SHELL_STEPS,
    HONEY_TILE_STEPS,
    CRYSTAL_SLAB_STEPS,
    CLOUD_MARBLE_STEPS,
    TERRACOTTA_STEPS,
    BAMBOO_STEPPING_STONES,
    MINERAL_BATH_STEPS
}

enum class ClassicInteriorPropKind {
    RUG,
    TABLE,
    LANTERN,
    BED,
    BOOKSHELF,
    BRAZIER,
    TATAMI,
    FOUNTAIN,
    POT_PLANT,
    ANVIL,
    ALTAR,
    HONEY_JAR,
    CUSHION
}

data class ClassicStructureLayout(
    val id: String,
    val titleRu: String,
    val biome: BiomeType,
    val anchorGx: Int,
    val anchorGy: Int,
    val minX: Int,
    val maxX: Int,
    val minY: Int,
    val maxY: Int,
    val width: Int,
    val height: Int,
    val doorSide: Int, // 0=North, 1=East, 2=South, 3=West
    val entrancePositions: Set<GridPos>,
    val stepPositions: List<GridPos>,
    val backDoorPos: GridPos?,
    val backStepPos: GridPos?,
    val wallPositions: Set<GridPos>,
    val floorPositions: Set<GridPos>,
    val props: List<Pair<GridPos, ClassicInteriorPropKind>>,
    val wallColorArgb: Int,
    val floorColorArgb: Int,
    val roofColorArgb: Int,
    val accentColorArgb: Int,
    val rugColorArgb: Int,
    val roofStyle: ClassicRoofStyle,
    val entranceStyle: ClassicEntranceStyle
) {
    fun containsInteriorOrEntrance(gx: Int, gy: Int): Boolean {
        val p = GridPos(gx, gy)
        return p in floorPositions || p in entrancePositions || (backDoorPos != null && p == backDoorPos)
    }

    fun isNearEntrance(x: Float, y: Float, maxDist: Float = 1.15f): Boolean {
        for (ep in entrancePositions) {
            if (hypot(x - ep.x, y - ep.y) <= maxDist) return true
        }
        for (sp in stepPositions) {
            if (hypot(x - sp.x, y - sp.y) <= 0.72f) return true
        }
        if (backDoorPos != null && hypot(x - backDoorPos.x, y - backDoorPos.y) <= maxDist * 0.9f) return true
        return false
    }

    fun isInClearing(gx: Int, gy: Int): Boolean {
        if (gx in (minX - 2)..(maxX + 2) && gy in (minY - 2)..(maxY + 2)) return true
        for (sp in stepPositions) {
            if (abs(gx - sp.x) <= 1 && abs(gy - sp.y) <= 1) return true
        }
        if (backStepPos != null && abs(gx - backStepPos.x) <= 1 && abs(gy - backStepPos.y) <= 1) return true
        return false
    }
}

private data class BiomeStructureTheme(
    val titleRu: String,
    val wallArgb: Int,
    val floorArgb: Int,
    val roofArgb: Int,
    val accentArgb: Int,
    val rugArgb: Int,
    val roofStyle: ClassicRoofStyle,
    val entranceStyle: ClassicEntranceStyle,
    val mainProps: List<ClassicInteriorPropKind>
)

object ClassicStructureGenerator {
    const val SECTOR_SIZE = 28
    private const val HALF_SECTOR = SECTOR_SIZE / 2

    fun sectorAnchor(sx: Int, sy: Int, seed: Long): GridPos {
        val h = WorldNoise.hash2D(sx, sy, seed + 5107L) and Long.MAX_VALUE
        val ox = ((h % 9L).toInt() - 4)
        val oy = (((h / 11L) % 9L).toInt() - 4)
        return GridPos(sx * SECTOR_SIZE + ox, sy * SECTOR_SIZE + oy)
    }

    fun generateInSector(
        sx: Int,
        sy: Int,
        seed: Long,
        biomeProvider: (Int, Int) -> BiomeType
    ): ClassicStructureLayout? {
        val anchor = sectorAnchor(sx, sy, seed)
        // Keep starter spawn area wide open
        if (hypot(anchor.x.toFloat(), anchor.y.toFloat()) < 14.5f) return null

        val spawnRoll = WorldNoise.hashFloat01(sx, sy, seed + 6211L)
        if (spawnRoll > 0.72f) return null

        val h = (WorldNoise.hash2D(sx, sy, seed + 7331L) and Long.MAX_VALUE).toInt()
        val biome = biomeProvider(anchor.x, anchor.y)
        val theme = themeForBiome(biome, h)

        // Ensure varied spacious footprints that are always safe and navigable for grid snakes
        val layoutVariant = h % 3
        val width = when (layoutVariant) {
            0 -> 7
            1 -> 8
            else -> 7
        }
        val height = when (layoutVariant) {
            0 -> 6
            1 -> 6
            else -> 7
        }

        val minX = anchor.x - width / 2
        val maxX = minX + width - 1
        val minY = anchor.y - height / 2
        val maxY = minY + height - 1

        // Pick entrance wall (0=N, 1=E, 2=S, 3=W); bias slightly toward South for iconic top-down view
        val doorSide = when (h % 7) {
            0, 1, 2 -> 2 // South
            3 -> 0       // North
            4 -> 1       // East
            else -> 3    // West
        }

        val walls = LinkedHashSet<GridPos>()
        val floor = LinkedHashSet<GridPos>()

        for (y in minY..maxY) {
            for (x in minX..maxX) {
                val p = GridPos(x, y)
                if (x == minX || x == maxX || y == minY || y == maxY) {
                    walls.add(p)
                } else {
                    floor.add(p)
                }
            }
        }

        // Carve a wide 2-tile main entrance + exterior staircase directly outside
        val entrance = LinkedHashSet<GridPos>()
        val steps = ArrayList<GridPos>(2)
        val midX = (minX + maxX) / 2
        val midY = (minY + maxY) / 2

        when (doorSide) {
            0 -> { // North
                entrance.add(GridPos(midX, minY))
                entrance.add(GridPos(midX + 1, minY))
                steps.add(GridPos(midX, minY - 1))
                steps.add(GridPos(midX + 1, minY - 1))
            }
            1 -> { // East
                entrance.add(GridPos(maxX, midY))
                entrance.add(GridPos(maxX, midY + 1))
                steps.add(GridPos(maxX + 1, midY))
                steps.add(GridPos(maxX + 1, midY + 1))
            }
            2 -> { // South
                entrance.add(GridPos(midX, maxY))
                entrance.add(GridPos(midX + 1, maxY))
                steps.add(GridPos(midX, maxY + 1))
                steps.add(GridPos(midX + 1, maxY + 1))
            }
            else -> { // West
                entrance.add(GridPos(minX, midY))
                entrance.add(GridPos(minX, midY + 1))
                steps.add(GridPos(minX - 1, midY))
                steps.add(GridPos(minX - 1, midY + 1))
            }
        }

        for (ep in entrance) {
            walls.remove(ep)
            floor.add(ep)
        }

        // Add a subtle opposite/side pass-through arch so even very long snakes can always glide through cleanly
        val backDoor: GridPos?
        val backStep: GridPos?
        if (width >= 7 && height >= 6) {
            when (doorSide) {
                0 -> {
                    backDoor = GridPos(midX, maxY)
                    backStep = GridPos(midX, maxY + 1)
                }
                1 -> {
                    backDoor = GridPos(minX, midY)
                    backStep = GridPos(minX - 1, midY)
                }
                2 -> {
                    backDoor = GridPos(midX, minY)
                    backStep = GridPos(midX, minY - 1)
                }
                else -> {
                    backDoor = GridPos(maxX, midY)
                    backStep = GridPos(maxX + 1, midY)
                }
            }
            walls.remove(backDoor)
            floor.add(backDoor)
        } else {
            backDoor = null
            backStep = null
        }

        // Decorate cozy walkable interior props (never block movement in Classic mode!)
        val props = ArrayList<Pair<GridPos, ClassicInteriorPropKind>>(8)
        val innerMinX = minX + 1
        val innerMaxX = maxX - 1
        val innerMinY = minY + 1
        val innerMaxY = maxY - 1

        // Central rug or tatami carpet
        val centerTile = GridPos((innerMinX + innerMaxX) / 2, (innerMinY + innerMaxY) / 2)
        props.add(centerTile to if (biome == BiomeType.BAMBOO_GROVE || biome == BiomeType.CHERRY_BLOSSOM) ClassicInteriorPropKind.TATAMI else ClassicInteriorPropKind.RUG)
        props.add(GridPos(centerTile.x + 1, centerTile.y) to if (biome == BiomeType.BAMBOO_GROVE || biome == BiomeType.CHERRY_BLOSSOM) ClassicInteriorPropKind.TATAMI else ClassicInteriorPropKind.RUG)

        // Corner lanterns / braziers for inviting interior warmth
        val cornerGlowKind = when (biome) {
            BiomeType.FIRE_LANDS, BiomeType.SULFUR_SPRINGS, BiomeType.DARK_WASTES -> ClassicInteriorPropKind.BRAZIER
            else -> ClassicInteriorPropKind.LANTERN
        }
        props.add(GridPos(innerMinX, innerMinY) to cornerGlowKind)
        props.add(GridPos(innerMaxX, innerMinY) to cornerGlowKind)

        // Thematic focal props along opposite interior wall / corners
        val p1 = theme.mainProps.getOrElse(0) { ClassicInteriorPropKind.TABLE }
        val p2 = theme.mainProps.getOrElse(1) { ClassicInteriorPropKind.BOOKSHELF }
        val p3 = theme.mainProps.getOrElse(2) { ClassicInteriorPropKind.POT_PLANT }
        props.add(GridPos(innerMinX, innerMaxY) to p1)
        props.add(GridPos(innerMaxX, innerMaxY) to p2)
        if (innerMaxX - innerMinX >= 4 && innerMaxY - innerMinY >= 3) {
            props.add(GridPos(innerMinX + 2, innerMinY) to p3)
            props.add(GridPos(innerMaxX - 1, innerMinY + 1) to theme.mainProps.getOrElse(3) { ClassicInteriorPropKind.CUSHION })
        }

        return ClassicStructureLayout(
            id = "cstr_${sx}_$sy",
            titleRu = theme.titleRu,
            biome = biome,
            anchorGx = anchor.x,
            anchorGy = anchor.y,
            minX = minX,
            maxX = maxX,
            minY = minY,
            maxY = maxY,
            width = width,
            height = height,
            doorSide = doorSide,
            entrancePositions = entrance,
            stepPositions = steps,
            backDoorPos = backDoor,
            backStepPos = backStep,
            wallPositions = walls,
            floorPositions = floor,
            props = props,
            wallColorArgb = theme.wallArgb,
            floorColorArgb = theme.floorArgb,
            roofColorArgb = theme.roofArgb,
            accentColorArgb = theme.accentArgb,
            rugColorArgb = theme.rugArgb,
            roofStyle = theme.roofStyle,
            entranceStyle = theme.entranceStyle
        )
    }

    fun sectorRangeForArea(minGx: Int, maxGx: Int, minGy: Int, maxGy: Int): IntArray {
        val minSx = Math.floorDiv(minGx + HALF_SECTOR - 8, SECTOR_SIZE)
        val maxSx = Math.floorDiv(maxGx + HALF_SECTOR + 8, SECTOR_SIZE)
        val minSy = Math.floorDiv(minGy + HALF_SECTOR - 8, SECTOR_SIZE)
        val maxSy = Math.floorDiv(maxGy + HALF_SECTOR + 8, SECTOR_SIZE)
        return intArrayOf(minSx, maxSx, minSy, maxSy)
    }

    private fun themeForBiome(biome: BiomeType, variantHash: Int): BiomeStructureTheme {
        val alt = (variantHash / 13) % 2 == 1
        return when (biome) {
            BiomeType.GREEN_PLAINS -> BiomeStructureTheme(
                titleRu = if (alt) "Садовый павильон" else "Уютный коттедж",
                wallArgb = 0xFF8C623D.toInt(),
                floorArgb = 0xFFCBA173.toInt(),
                roofArgb = if (alt) 0xFF4F875B.toInt() else 0xFFB85A3F.toInt(),
                accentArgb = 0xFFFFE599.toInt(),
                rugArgb = 0xFFD96B52.toInt(),
                roofStyle = ClassicRoofStyle.PITCHED_SHINGLE,
                entranceStyle = ClassicEntranceStyle.WOOD_STEPS,
                mainProps = listOf(ClassicInteriorPropKind.TABLE, ClassicInteriorPropKind.BED, ClassicInteriorPropKind.BOOKSHELF, ClassicInteriorPropKind.POT_PLANT)
            )
            BiomeType.DESERT -> BiomeStructureTheme(
                titleRu = if (alt) "Храм солнца" else "Караван-сарай",
                wallArgb = 0xFFD6B27C.toInt(),
                floorArgb = 0xFFE8CE9E.toInt(),
                roofArgb = if (alt) 0xFFE8AD3E.toInt() else 0xFFC48744.toInt(),
                accentArgb = 0xFFFFDF73.toInt(),
                rugArgb = 0xFFC94B3A.toInt(),
                roofStyle = ClassicRoofStyle.DOMED_SAND,
                entranceStyle = ClassicEntranceStyle.SANDSTONE_STEPS,
                mainProps = listOf(ClassicInteriorPropKind.CUSHION, ClassicInteriorPropKind.FOUNTAIN, ClassicInteriorPropKind.ALTAR, ClassicInteriorPropKind.POT_PLANT)
            )
            BiomeType.ENCHANTED_FOREST -> BiomeStructureTheme(
                titleRu = if (alt) "Руническая беседка" else "Дом мага",
                wallArgb = 0xFF5D4D87.toInt(),
                floorArgb = 0xFF453B66.toInt(),
                roofArgb = 0xFF7D5EC7.toInt(),
                accentArgb = 0xFFD9A6FF.toInt(),
                rugArgb = 0xFF9C6BFF.toInt(),
                roofStyle = ClassicRoofStyle.GOTHIC_SPIRE,
                entranceStyle = ClassicEntranceStyle.STONE_STEPS,
                mainProps = listOf(ClassicInteriorPropKind.BOOKSHELF, ClassicInteriorPropKind.ALTAR, ClassicInteriorPropKind.TABLE, ClassicInteriorPropKind.POT_PLANT)
            )
            BiomeType.ICE_LANDS -> BiomeStructureTheme(
                titleRu = if (alt) "Ледяное иглу" else "Полярная сторожка",
                wallArgb = 0xFF7BA9C9.toInt(),
                floorArgb = 0xFFB0D8F0.toInt(),
                roofArgb = 0xFFD8F2FF.toInt(),
                accentArgb = 0xFF66E0FF.toInt(),
                rugArgb = 0xFF4F89B8.toInt(),
                roofStyle = ClassicRoofStyle.IGLOO_DOME,
                entranceStyle = ClassicEntranceStyle.ICE_STEPS,
                mainProps = listOf(ClassicInteriorPropKind.BED, ClassicInteriorPropKind.TABLE, ClassicInteriorPropKind.CUSHION, ClassicInteriorPropKind.BRAZIER)
            )
            BiomeType.FIRE_LANDS -> BiomeStructureTheme(
                titleRu = if (alt) "Обсидиановый бастион" else "Кузница пепла",
                wallArgb = 0xFF332724.toInt(),
                floorArgb = 0xFF4A3832.toInt(),
                roofArgb = 0xFFA8391E.toInt(),
                accentArgb = 0xFFFF9142.toInt(),
                rugArgb = 0xFFCF4E23.toInt(),
                roofStyle = ClassicRoofStyle.FLAT_BASTION,
                entranceStyle = ClassicEntranceStyle.IRON_GRATE_STEPS,
                mainProps = listOf(ClassicInteriorPropKind.ANVIL, ClassicInteriorPropKind.BRAZIER, ClassicInteriorPropKind.ALTAR, ClassicInteriorPropKind.TABLE)
            )
            BiomeType.SKY_ISLANDS -> BiomeStructureTheme(
                titleRu = if (alt) "Обсерватория" else "Небесная часовня",
                wallArgb = 0xFFDCE8F2.toInt(),
                floorArgb = 0xFFC1D8E8.toInt(),
                roofArgb = 0xFF4CB8E0.toInt(),
                accentArgb = 0xFFFFE68F.toInt(),
                rugArgb = 0xFF6BA6D9.toInt(),
                roofStyle = ClassicRoofStyle.DOMED_SAND,
                entranceStyle = ClassicEntranceStyle.CLOUD_MARBLE_STEPS,
                mainProps = listOf(ClassicInteriorPropKind.FOUNTAIN, ClassicInteriorPropKind.ALTAR, ClassicInteriorPropKind.BOOKSHELF, ClassicInteriorPropKind.POT_PLANT)
            )
            BiomeType.MUSHROOM_WASTES -> BiomeStructureTheme(
                titleRu = if (alt) "Споровая хижина" else "Грибной домик",
                wallArgb = 0xFFE3CDB6.toInt(),
                floorArgb = 0xFF7D4B68.toInt(),
                roofArgb = 0xFFC9498A.toInt(),
                accentArgb = 0xFFFFD8EC.toInt(),
                rugArgb = 0xFFE075B4.toInt(),
                roofStyle = ClassicRoofStyle.MUSHROOM_CAP,
                entranceStyle = ClassicEntranceStyle.WOOD_STEPS,
                mainProps = listOf(ClassicInteriorPropKind.TABLE, ClassicInteriorPropKind.POT_PLANT, ClassicInteriorPropKind.BED, ClassicInteriorPropKind.BOOKSHELF)
            )
            BiomeType.CRYSTAL_CAVES -> BiomeStructureTheme(
                titleRu = if (alt) "Зал призмы" else "Кристальный павильон",
                wallArgb = 0xFF285F78.toInt(),
                floorArgb = 0xFF1F475C.toInt(),
                roofArgb = 0xFF44B4D1.toInt(),
                accentArgb = 0xFF9DF7FF.toInt(),
                rugArgb = 0xFF3A8FB0.toInt(),
                roofStyle = ClassicRoofStyle.CRYSTAL_PEAK,
                entranceStyle = ClassicEntranceStyle.CRYSTAL_SLAB_STEPS,
                mainProps = listOf(ClassicInteriorPropKind.ALTAR, ClassicInteriorPropKind.FOUNTAIN, ClassicInteriorPropKind.BOOKSHELF, ClassicInteriorPropKind.TABLE)
            )
            BiomeType.AUTUMN_FOREST -> BiomeStructureTheme(
                titleRu = if (alt) "Лесная сторожка" else "Хижина лесника",
                wallArgb = 0xFF875336.toInt(),
                floorArgb = 0xFFAD744D.toInt(),
                roofArgb = 0xFFC45529.toInt(),
                accentArgb = 0xFFFFC966.toInt(),
                rugArgb = 0xFFCC7833.toInt(),
                roofStyle = ClassicRoofStyle.PITCHED_SHINGLE,
                entranceStyle = ClassicEntranceStyle.WOOD_STEPS,
                mainProps = listOf(ClassicInteriorPropKind.BED, ClassicInteriorPropKind.TABLE, ClassicInteriorPropKind.BOOKSHELF, ClassicInteriorPropKind.POT_PLANT)
            )
            BiomeType.TOXIC_SWAMPS -> BiomeStructureTheme(
                titleRu = if (alt) "Свайная хижина" else "Домик знахаря",
                wallArgb = 0xFF4E5E42.toInt(),
                floorArgb = 0xFF3C4A33.toInt(),
                roofArgb = 0xFF3B6637.toInt(),
                accentArgb = 0xFFA6FF57.toInt(),
                rugArgb = 0xFF638A47.toInt(),
                roofStyle = ClassicRoofStyle.STILT_THATCH,
                entranceStyle = ClassicEntranceStyle.MOSSY_BOARDWALK,
                mainProps = listOf(ClassicInteriorPropKind.TABLE, ClassicInteriorPropKind.POT_PLANT, ClassicInteriorPropKind.ALTAR, ClassicInteriorPropKind.BED)
            )
            BiomeType.LAVENDER_FIELDS -> BiomeStructureTheme(
                titleRu = if (alt) "Лавандовая оранжерея" else "Прованская вилла",
                wallArgb = 0xFFE6DCCE.toInt(),
                floorArgb = 0xFFC7B6A3.toInt(),
                roofArgb = 0xFF8E6EB8.toInt(),
                accentArgb = 0xFFE2CCFF.toInt(),
                rugArgb = 0xFFA480CF.toInt(),
                roofStyle = ClassicRoofStyle.PITCHED_SHINGLE,
                entranceStyle = ClassicEntranceStyle.TERRACOTTA_STEPS,
                mainProps = listOf(ClassicInteriorPropKind.TABLE, ClassicInteriorPropKind.POT_PLANT, ClassicInteriorPropKind.BED, ClassicInteriorPropKind.CUSHION)
            )
            BiomeType.DARK_WASTES -> BiomeStructureTheme(
                titleRu = if (alt) "Древний склеп" else "Сумеречная часовня",
                wallArgb = 0xFF3A414D.toInt(),
                floorArgb = 0xFF282D36.toInt(),
                roofArgb = 0xFF4E5666.toInt(),
                accentArgb = 0xFFC8D6EB.toInt(),
                rugArgb = 0xFF626C80.toInt(),
                roofStyle = ClassicRoofStyle.GOTHIC_SPIRE,
                entranceStyle = ClassicEntranceStyle.STONE_STEPS,
                mainProps = listOf(ClassicInteriorPropKind.ALTAR, ClassicInteriorPropKind.BOOKSHELF, ClassicInteriorPropKind.BRAZIER, ClassicInteriorPropKind.TABLE)
            )
            BiomeType.CHERRY_BLOSSOM -> BiomeStructureTheme(
                titleRu = if (alt) "Пагода сакуры" else "Чайный домик",
                wallArgb = 0xFF7D5346.toInt(),
                floorArgb = 0xFFE6C8A3.toInt(),
                roofArgb = 0xFFD96B93.toInt(),
                accentArgb = 0xFFFFD1E3.toInt(),
                rugArgb = 0xFFED91B5.toInt(),
                roofStyle = ClassicRoofStyle.PAGODA_TIERED,
                entranceStyle = ClassicEntranceStyle.TORII_STEPS,
                mainProps = listOf(ClassicInteriorPropKind.TATAMI, ClassicInteriorPropKind.TABLE, ClassicInteriorPropKind.CUSHION, ClassicInteriorPropKind.POT_PLANT)
            )
            BiomeType.CORAL_REEF -> BiomeStructureTheme(
                titleRu = if (alt) "Коралловый грот" else "Дом ныряльщика",
                wallArgb = 0xFF3B7F8F.toInt(),
                floorArgb = 0xFF64A9B5.toInt(),
                roofArgb = 0xFFE06B82.toInt(),
                accentArgb = 0xFFFFC2D1.toInt(),
                rugArgb = 0xFFEB8FA0.toInt(),
                roofStyle = ClassicRoofStyle.DOMED_SAND,
                entranceStyle = ClassicEntranceStyle.CORAL_SHELL_STEPS,
                mainProps = listOf(ClassicInteriorPropKind.FOUNTAIN, ClassicInteriorPropKind.BED, ClassicInteriorPropKind.TABLE, ClassicInteriorPropKind.POT_PLANT)
            )
            BiomeType.HONEY_HIVE -> BiomeStructureTheme(
                titleRu = if (alt) "Медовый павильон" else "Пасека",
                wallArgb = 0xFFC7841E.toInt(),
                floorArgb = 0xFFE6AE45.toInt(),
                roofArgb = 0xFFF0A824.toInt(),
                accentArgb = 0xFFFFEB8A.toInt(),
                rugArgb = 0xFFD97F14.toInt(),
                roofStyle = ClassicRoofStyle.HEX_HIVE,
                entranceStyle = ClassicEntranceStyle.HONEY_TILE_STEPS,
                mainProps = listOf(ClassicInteriorPropKind.HONEY_JAR, ClassicInteriorPropKind.TABLE, ClassicInteriorPropKind.HONEY_JAR, ClassicInteriorPropKind.CUSHION)
            )
            BiomeType.BAMBOO_GROVE -> BiomeStructureTheme(
                titleRu = if (alt) "Бамбуковое додзё" else "Чайный павильон",
                wallArgb = 0xFF4F7A4A.toInt(),
                floorArgb = 0xFFD9C79E.toInt(),
                roofArgb = 0xFF285C3C.toInt(),
                accentArgb = 0xFFFFDF7E.toInt(),
                rugArgb = 0xFF5FA870.toInt(),
                roofStyle = ClassicRoofStyle.PAGODA_TIERED,
                entranceStyle = ClassicEntranceStyle.BAMBOO_STEPPING_STONES,
                mainProps = listOf(ClassicInteriorPropKind.TATAMI, ClassicInteriorPropKind.TABLE, ClassicInteriorPropKind.CUSHION, ClassicInteriorPropKind.POT_PLANT)
            )
            BiomeType.SULFUR_SPRINGS -> BiomeStructureTheme(
                titleRu = if (alt) "Термальная купальня" else "Павильон источников",
                wallArgb = 0xFFC9B47C.toInt(),
                floorArgb = 0xFFDECBA0.toInt(),
                roofArgb = 0xFF278F89.toInt(),
                accentArgb = 0xFF9EFFF7.toInt(),
                rugArgb = 0xFF44ABA4.toInt(),
                roofStyle = ClassicRoofStyle.DOMED_SAND,
                entranceStyle = ClassicEntranceStyle.MINERAL_BATH_STEPS,
                mainProps = listOf(ClassicInteriorPropKind.FOUNTAIN, ClassicInteriorPropKind.CUSHION, ClassicInteriorPropKind.BRAZIER, ClassicInteriorPropKind.POT_PLANT)
            )
        }
    }
}
