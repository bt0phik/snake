package com.example.world

import com.example.model.BiomeType
import com.example.model.GridPos
import java.util.ArrayDeque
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

enum class ClassicStructureShape {
    RECTANGLE,
    LONG_HALL,
    L_SHAPE,
    T_SHAPE,
    CROSS_VILLA,
    TWIN_WING,
    STEPPED_PAVILION,
    WIDE_MANOR,
    U_COURTYARD,
    H_ESTATE,
    PLUS_TOWER,
    STAGGERED_TERRACE
}

enum class ClassicInteriorPropKind(val isSolid: Boolean) {
    RUG(isSolid = false),
    TABLE(isSolid = true),
    LANTERN(isSolid = true),
    BED(isSolid = true),
    BOOKSHELF(isSolid = true),
    BRAZIER(isSolid = true),
    TATAMI(isSolid = false),
    FOUNTAIN(isSolid = true),
    POT_PLANT(isSolid = true),
    ANVIL(isSolid = true),
    ALTAR(isSolid = true),
    HONEY_JAR(isSolid = true),
    CUSHION(isSolid = true)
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
    val entranceStyle: ClassicEntranceStyle,
    val shape: ClassicStructureShape = ClassicStructureShape.RECTANGLE,
    val footprintPositions: Set<GridPos> = wallPositions + floorPositions,
    val solidPropPositions: Set<GridPos> = props.asSequence()
        .filter { it.second.isSolid }
        .map { it.first }
        .toSet()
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

internal data class BiomeStructureTheme(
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
    const val SECTOR_SIZE = 30
    private const val HALF_SECTOR = SECTOR_SIZE / 2

    fun sectorAnchor(sx: Int, sy: Int, seed: Long): GridPos {
        val h = WorldNoise.hash2D(sx, sy, seed + 5107L) and Long.MAX_VALUE
        val ox = ((h % 7L).toInt() - 3)
        val oy = (((h / 11L) % 7L).toInt() - 3)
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
        if (hypot(anchor.x.toFloat(), anchor.y.toFloat()) < 16.5f) return null

        val spawnRoll = WorldNoise.hashFloat01(sx, sy, seed + 6211L)
        if (spawnRoll > 0.72f) return null

        val h = (WorldNoise.hash2D(sx, sy, seed + 7331L) and 0x7FFF_FFFFL).toInt()
        val biome = biomeProvider(anchor.x, anchor.y)
        val theme = themeForBiome(biome, h)

        // Pick entrance wall (0=N, 1=E, 2=S, 3=W); bias slightly toward South for iconic top-down view
        val doorSide = when (h % 7) {
            0, 1, 2 -> 2 // South
            3 -> 0       // North
            4 -> 1       // East
            else -> 3    // West
        }

        val shape = ClassicStructureShape.entries[(h / 7) % ClassicStructureShape.entries.size]
        val sizeBoost = (h / 59) % 2 // 0 or 1 for even richer size variety
        val horizontalDoor = doorSide == 0 || doorSide == 2

        // Build odd-sized bounding dimensions so the central 1-tile door axis is always symmetric!
        val (baseW, baseH) = when (shape) {
            ClassicStructureShape.RECTANGLE -> (7 + sizeBoost * 2) to (7 + sizeBoost * 2)
            ClassicStructureShape.LONG_HALL -> if (horizontalDoor) (9 + sizeBoost * 2) to 7 else 7 to (9 + sizeBoost * 2)
            ClassicStructureShape.L_SHAPE -> (9 + sizeBoost * 2) to 9
            ClassicStructureShape.T_SHAPE -> if (horizontalDoor) 11 to 9 else 9 to 11
            ClassicStructureShape.CROSS_VILLA -> 11 to (9 + sizeBoost * 2)
            ClassicStructureShape.TWIN_WING -> if (horizontalDoor) 13 to 9 else 9 to 13
            ClassicStructureShape.STEPPED_PAVILION -> 11 to 9
            ClassicStructureShape.WIDE_MANOR -> if (horizontalDoor) (11 + sizeBoost * 2) to 9 else 9 to (11 + sizeBoost * 2)
            ClassicStructureShape.U_COURTYARD -> if (horizontalDoor) 11 to 9 else 9 to 11
            ClassicStructureShape.H_ESTATE -> if (horizontalDoor) 13 to 9 else 9 to 13
            ClassicStructureShape.PLUS_TOWER -> 9 to 9
            ClassicStructureShape.STAGGERED_TERRACE -> if (horizontalDoor) 11 to 9 else 9 to 11
        }

        val width = baseW
        val height = baseH
        val minX = anchor.x - width / 2
        val maxX = minX + width - 1
        val minY = anchor.y - height / 2
        val maxY = minY + height - 1
        val midX = anchor.x
        val midY = anchor.y

        val flipCorner = ((h / 131) and 1) == 1
        val footprint = buildFootprint(
            shape = shape,
            minX = minX,
            maxX = maxX,
            minY = minY,
            maxY = maxY,
            midX = midX,
            midY = midY,
            doorSide = doorSide,
            flipCorner = flipCorner
        )

        // Compute outer perimeter walls via 8-neighbor adjacency so concave corners stay cleanly sealed
        val walls = LinkedHashSet<GridPos>()
        val floor = LinkedHashSet<GridPos>()
        for (p in footprint) {
            var isBoundary = false
            for (dy in -1..1) {
                for (dx in -1..1) {
                    if (dx == 0 && dy == 0) continue
                    if (GridPos(p.x + dx, p.y + dy) !in footprint) {
                        isBoundary = true
                        break
                    }
                }
                if (isBoundary) break
            }
            if (isBoundary) {
                walls.add(p)
            } else {
                floor.add(p)
            }
        }

        // Guarantee strictly 1-tile main entrance + 1-tile opposite exit on opposite sides
        val mainDoor: GridPos
        val mainStep: GridPos
        val backDoor: GridPos
        val backStep: GridPos
        when (doorSide) {
            0 -> { // North -> exit South
                mainDoor = GridPos(midX, minY)
                mainStep = GridPos(midX, minY - 1)
                backDoor = GridPos(midX, maxY)
                backStep = GridPos(midX, maxY + 1)
            }
            1 -> { // East -> exit West
                mainDoor = GridPos(maxX, midY)
                mainStep = GridPos(maxX + 1, midY)
                backDoor = GridPos(minX, midY)
                backStep = GridPos(minX - 1, midY)
            }
            2 -> { // South -> exit North
                mainDoor = GridPos(midX, maxY)
                mainStep = GridPos(midX, maxY + 1)
                backDoor = GridPos(midX, minY)
                backStep = GridPos(midX, minY - 1)
            }
            else -> { // West -> exit East
                mainDoor = GridPos(minX, midY)
                mainStep = GridPos(minX - 1, midY)
                backDoor = GridPos(maxX, midY)
                backStep = GridPos(maxX + 1, midY)
            }
        }

        val entrance = linkedSetOf(mainDoor)
        val steps = listOf(mainStep)

        walls.remove(mainDoor)
        floor.add(mainDoor)
        walls.remove(backDoor)
        floor.add(backDoor)

        // Carve a guaranteed straight protected central walkway from mainDoor to backDoor
        val walkway = LinkedHashSet<GridPos>()
        if (horizontalDoor) {
            for (y in minY..maxY) {
                walkway.add(GridPos(midX, y))
            }
            // Extra 1-tile turn buffer right inside both doors so the snake can immediately steer left/right
            for (dx in -1..1) {
                walkway.add(GridPos(midX + dx, minY + 1))
                walkway.add(GridPos(midX + dx, maxY - 1))
            }
        } else {
            for (x in minX..maxX) {
                walkway.add(GridPos(x, midY))
            }
            for (dy in -1..1) {
                walkway.add(GridPos(minX + 1, midY + dy))
                walkway.add(GridPos(maxX - 1, midY + dy))
            }
        }

        // Decorate with walkable carpets on the walkway + SOLID props strictly along side walls/corners
        val props = ArrayList<Pair<GridPos, ClassicInteriorPropKind>>(16)
        val occupiedSolidProps = HashSet<GridPos>()

        val carpetKind = if (biome == BiomeType.BAMBOO_GROVE || biome == BiomeType.CHERRY_BLOSSOM) {
            ClassicInteriorPropKind.TATAMI
        } else {
            ClassicInteriorPropKind.RUG
        }

        // Walkable runner/carpet along the center (never blocks movement)
        if (horizontalDoor) {
            for (y in (minY + 2)..(maxY - 2)) {
                val p = GridPos(midX, y)
                if (p in floor) props.add(p to carpetKind)
            }
        } else {
            for (x in (minX + 2)..(maxX - 2)) {
                val p = GridPos(x, midY)
                if (p in floor) props.add(p to carpetKind)
            }
        }

        val glowKind = when (biome) {
            BiomeType.FIRE_LANDS, BiomeType.SULFUR_SPRINGS, BiomeType.DARK_WASTES -> ClassicInteriorPropKind.BRAZIER
            else -> ClassicInteriorPropKind.LANTERN
        }

        fun isWallAdjacent(p: GridPos): Boolean {
            return GridPos(p.x + 1, p.y) in walls ||
                GridPos(p.x - 1, p.y) in walls ||
                GridPos(p.x, p.y + 1) in walls ||
                GridPos(p.x, p.y - 1) in walls
        }

        fun wallNeighborCount(p: GridPos): Int {
            var c = 0
            if (GridPos(p.x + 1, p.y) in walls) c++
            if (GridPos(p.x - 1, p.y) in walls) c++
            if (GridPos(p.x, p.y + 1) in walls) c++
            if (GridPos(p.x, p.y - 1) in walls) c++
            return c
        }

        fun isSafeSideSlot(p: GridPos): Boolean {
            if (p !in floor) return false
            if (p in walkway) return false
            if (p in occupiedSolidProps) return false
            if (p == mainDoor || p == backDoor) return false
            // Never place solid prop directly adjacent to entrance or exit tile
            if (abs(p.x - mainDoor.x) + abs(p.y - mainDoor.y) <= 2) return false
            if (abs(p.x - backDoor.x) + abs(p.y - backDoor.y) <= 2) return false
            // Must hug an interior perimeter wall (side walls / corners / wing bays)
            if (!isWallAdjacent(p)) return false
            // Also keep the immediate 1-tile parallel flank beside the center axis clear in narrow halls
            val lateralDist = if (horizontalDoor) abs(p.x - midX) else abs(p.y - midY)
            if (lateralDist < 2) return false
            return true
        }

        fun keepFloorConnected(candidate: GridPos): Boolean {
            val blocked = occupiedSolidProps + candidate
            val visited = HashSet<GridPos>(floor.size)
            val queue = ArrayDeque<GridPos>()
            queue.add(mainDoor)
            visited.add(mainDoor)
            while (queue.isNotEmpty()) {
                val cur = queue.removeFirst()
                val neighbors = arrayOf(
                    GridPos(cur.x + 1, cur.y),
                    GridPos(cur.x - 1, cur.y),
                    GridPos(cur.x, cur.y + 1),
                    GridPos(cur.x, cur.y - 1)
                )
                for (n in neighbors) {
                    if (n in floor && n !in blocked && visited.add(n)) {
                        queue.add(n)
                    }
                }
            }
            if (backDoor !in visited) return false
            // Ensure no unreachable pockets are created inside the house
            val expectedOpen = floor.size - blocked.size
            return visited.size == expectedOpen
        }

        // Gather corner slots first (warm lanterns/braziers), then side wall slots (thematic furniture)
        val candidateCorners = floor.filter { isSafeSideSlot(it) && wallNeighborCount(it) >= 2 }
            .sortedByDescending { abs(it.x - midX) + abs(it.y - midY) }
        val maxGlows = if (floor.size >= 48) 4 else 2
        var placedGlows = 0
        for (c in candidateCorners) {
            if (placedGlows >= maxGlows) break
            if (occupiedSolidProps.none { abs(it.x - c.x) + abs(it.y - c.y) <= 1 } && keepFloorConnected(c)) {
                props.add(c to glowKind)
                occupiedSolidProps.add(c)
                placedGlows++
            }
        }

        // Place remaining thematic props strictly along side walls, spaced nicely apart
        val candidateSides = floor.filter { isSafeSideSlot(it) }
            .sortedWith(
                compareByDescending<GridPos> { wallNeighborCount(it) }
                    .thenByDescending { if (horizontalDoor) abs(it.x - midX) else abs(it.y - midY) }
                    .thenBy { ((it.x * 31 + it.y * 17 + h) and 0x7FFF) }
            )
        val propTarget = when {
            floor.size >= 60 -> 8
            floor.size >= 42 -> 6
            floor.size >= 28 -> 5
            else -> 4
        }
        var propIdx = 0
        for (slot in candidateSides) {
            if (occupiedSolidProps.size >= placedGlows + propTarget) break
            // Space solid furniture out by at least 2 Manhattan tiles so players can weave around corners easily
            if (occupiedSolidProps.any { abs(it.x - slot.x) + abs(it.y - slot.y) < 2 }) continue
            if (!keepFloorConnected(slot)) continue
            val kind = theme.mainProps[propIdx % theme.mainProps.size]
            propIdx++
            props.add(slot to kind)
            occupiedSolidProps.add(slot)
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
            entranceStyle = theme.entranceStyle,
            shape = shape,
            footprintPositions = footprint,
            solidPropPositions = occupiedSolidProps
        )
    }

    internal fun buildFootprint(
        shape: ClassicStructureShape,
        minX: Int,
        maxX: Int,
        minY: Int,
        maxY: Int,
        midX: Int,
        midY: Int,
        doorSide: Int,
        flipCorner: Boolean
    ): LinkedHashSet<GridPos> {
        val cells = LinkedHashSet<GridPos>()
        for (y in minY..maxY) {
            for (x in minX..maxX) {
                cells.add(GridPos(x, y))
            }
        }
        val horizontalDoor = doorSide == 0 || doorSide == 2

        when (shape) {
            ClassicStructureShape.RECTANGLE,
            ClassicStructureShape.LONG_HALL,
            ClassicStructureShape.WIDE_MANOR -> Unit

            ClassicStructureShape.STEPPED_PAVILION -> {
                // Trim 1x1 outer corners for a refined octagonal pavilion look
                cells.remove(GridPos(minX, minY))
                cells.remove(GridPos(maxX, minY))
                cells.remove(GridPos(minX, maxY))
                cells.remove(GridPos(maxX, maxY))
            }

            ClassicStructureShape.L_SHAPE -> {
                // Carve out one 2x2 corner opposite the doorway wing (never touches the central 3-wide axis!)
                val cutRight = flipCorner
                val cutTop = doorSide == 2 || doorSide == 1
                val cutW = 2
                val cutH = 2
                for (dy in 0 until cutH) {
                    for (dx in 0 until cutW) {
                        val cx = if (cutRight) maxX - dx else minX + dx
                        val cy = if (cutTop) minY + dy else maxY - dy
                        // Double-guard: never carve within 2 tiles of door center axis
                        if (horizontalDoor && abs(cx - midX) <= 1) continue
                        if (!horizontalDoor && abs(cy - midY) <= 1) continue
                        cells.remove(GridPos(cx, cy))
                    }
                }
            }

            ClassicStructureShape.T_SHAPE -> {
                // Narrow the back half on both left & right sides, keeping a wide proud front wing
                if (horizontalDoor) {
                    val cutTop = doorSide == 2
                    for (dy in 0..2) {
                        val cy = if (cutTop) minY + dy else maxY - dy
                        for (dx in 0..1) {
                            cells.remove(GridPos(minX + dx, cy))
                            cells.remove(GridPos(maxX - dx, cy))
                        }
                    }
                } else {
                    val cutLeft = doorSide == 1
                    for (dx in 0..2) {
                        val cx = if (cutLeft) minX + dx else maxX - dx
                        for (dy in 0..1) {
                            cells.remove(GridPos(cx, minY + dy))
                            cells.remove(GridPos(cx, maxY - dy))
                        }
                    }
                }
            }

            ClassicStructureShape.CROSS_VILLA -> {
                // Trim all 4 corners (2x2 each) creating a spacious symmetrical cross/villa
                for (dy in 0..1) {
                    for (dx in 0..1) {
                        val tl = GridPos(minX + dx, minY + dy)
                        val tr = GridPos(maxX - dx, minY + dy)
                        val bl = GridPos(minX + dx, maxY - dy)
                        val br = GridPos(maxX - dx, maxY - dy)
                        for (p in listOf(tl, tr, bl, br)) {
                            if (abs(p.x - midX) <= 1 && horizontalDoor) continue
                            if (abs(p.y - midY) <= 1 && !horizontalDoor) continue
                            cells.remove(p)
                        }
                    }
                }
            }

            ClassicStructureShape.TWIN_WING -> {
                // Slightly recess the central north & south (or east & west) facades around the doors,
                // keeping protruding left & right (or top & bottom) wings
                if (horizontalDoor) {
                    for (x in (midX - 2)..(midX + 2)) {
                        // Keep outer wall line straight at minY & maxY on center 3 tiles so doors sit cleanly!
                        if (abs(x - midX) <= 1) continue
                        cells.remove(GridPos(x, minY))
                        cells.remove(GridPos(x, maxY))
                    }
                    // Also notch the inner side walls by 1 at the far outer sides for a true manor silhouette
                    cells.remove(GridPos(minX, midY))
                    cells.remove(GridPos(maxX, midY))
                } else {
                    for (y in (midY - 2)..(midY + 2)) {
                        if (abs(y - midY) <= 1) continue
                        cells.remove(GridPos(minX, y))
                        cells.remove(GridPos(maxX, y))
                    }
                    cells.remove(GridPos(midX, minY))
                    cells.remove(GridPos(midX, maxY))
                }
            }

            ClassicStructureShape.U_COURTYARD -> {
                // U-shaped courtyard house with recessed garden notches flanking the front doorway
                if (horizontalDoor) {
                    val frontY = if (doorSide == 2) maxY else minY
                    val innerY = if (doorSide == 2) maxY - 1 else minY + 1
                    for (dx in 2..3) {
                        cells.remove(GridPos(midX - dx, frontY))
                        cells.remove(GridPos(midX + dx, frontY))
                        if (dx == 2) {
                            cells.remove(GridPos(midX - dx, innerY))
                            cells.remove(GridPos(midX + dx, innerY))
                        }
                    }
                } else {
                    val frontX = if (doorSide == 1) maxX else minX
                    val innerX = if (doorSide == 1) maxX - 1 else minX + 1
                    for (dy in 2..3) {
                        cells.remove(GridPos(frontX, midY - dy))
                        cells.remove(GridPos(frontX, midY + dy))
                        if (dy == 2) {
                            cells.remove(GridPos(innerX, midY - dy))
                            cells.remove(GridPos(innerX, midY + dy))
                        }
                    }
                }
            }

            ClassicStructureShape.H_ESTATE -> {
                // Grand H-shaped manor with symmetrical side recesses on both long walls
                if (horizontalDoor) {
                    for (dy in -1..1) {
                        cells.remove(GridPos(minX, midY + dy))
                        cells.remove(GridPos(maxX, midY + dy))
                    }
                    for (x in (midX - 3)..(midX + 3)) {
                        if (abs(x - midX) <= 1) continue
                        cells.remove(GridPos(x, minY))
                        cells.remove(GridPos(x, maxY))
                    }
                } else {
                    for (dx in -1..1) {
                        cells.remove(GridPos(midX + dx, minY))
                        cells.remove(GridPos(midX + dx, maxY))
                    }
                    for (y in (midY - 3)..(midY + 3)) {
                        if (abs(y - midY) <= 1) continue
                        cells.remove(GridPos(minX, y))
                        cells.remove(GridPos(maxX, y))
                    }
                }
            }

            ClassicStructureShape.PLUS_TOWER -> {
                // Compact fortified tower with 2x2 stepped corners creating a crisp plus bastion
                for (dy in 0..1) {
                    for (dx in 0..1) {
                        cells.remove(GridPos(minX + dx, minY + dy))
                        cells.remove(GridPos(maxX - dx, minY + dy))
                        cells.remove(GridPos(minX + dx, maxY - dy))
                        cells.remove(GridPos(maxX - dx, maxY - dy))
                    }
                }
            }

            ClassicStructureShape.STAGGERED_TERRACE -> {
                // Charming asymmetrical stepped terrace trimming diagonally opposite outer corners
                if (horizontalDoor) {
                    val leftCut = if (flipCorner) maxX else minX
                    val leftIn = if (flipCorner) maxX - 1 else minX + 1
                    val rightCut = if (flipCorner) minX else maxX
                    val rightIn = if (flipCorner) minX + 1 else maxX - 1
                    for (dy in 0..1) {
                        cells.remove(GridPos(leftCut, minY + dy))
                        cells.remove(GridPos(leftIn, minY))
                        cells.remove(GridPos(rightCut, maxY - dy))
                        cells.remove(GridPos(rightIn, maxY))
                    }
                } else {
                    val topCut = if (flipCorner) maxY else minY
                    val topIn = if (flipCorner) maxY - 1 else minY + 1
                    val botCut = if (flipCorner) minY else maxY
                    val botIn = if (flipCorner) minY + 1 else maxY - 1
                    for (dx in 0..1) {
                        cells.remove(GridPos(minX + dx, topCut))
                        cells.remove(GridPos(minX, topIn))
                        cells.remove(GridPos(maxX - dx, botCut))
                        cells.remove(GridPos(maxX, botIn))
                    }
                }
            }
        }
        return cells
    }

    fun sectorRangeForArea(minGx: Int, maxGx: Int, minGy: Int, maxGy: Int): IntArray {
        val minSx = Math.floorDiv(minGx + HALF_SECTOR - 12, SECTOR_SIZE)
        val maxSx = Math.floorDiv(maxGx + HALF_SECTOR + 12, SECTOR_SIZE)
        val minSy = Math.floorDiv(minGy + HALF_SECTOR - 12, SECTOR_SIZE)
        val maxSy = Math.floorDiv(maxGy + HALF_SECTOR + 12, SECTOR_SIZE)
        return intArrayOf(minSx, maxSx, minSy, maxSy)
    }

    internal fun themeForBiome(biome: BiomeType, variantHash: Int): BiomeStructureTheme {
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
                mainProps = listOf(ClassicInteriorPropKind.TABLE, ClassicInteriorPropKind.CUSHION, ClassicInteriorPropKind.POT_PLANT, ClassicInteriorPropKind.BOOKSHELF)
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
                mainProps = listOf(ClassicInteriorPropKind.TABLE, ClassicInteriorPropKind.CUSHION, ClassicInteriorPropKind.POT_PLANT, ClassicInteriorPropKind.BOOKSHELF)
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
