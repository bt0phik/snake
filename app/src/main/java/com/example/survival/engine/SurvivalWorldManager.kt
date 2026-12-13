package com.example.survival.engine

import androidx.compose.ui.graphics.toArgb
import com.example.model.BiomeType
import com.example.model.GridPos
import com.example.model.packPos
import com.example.survival.model.CabinFurnitureKind
import com.example.survival.model.CreatureKind
import com.example.survival.model.DungeonEntranceStyle
import com.example.survival.model.DungeonInstance
import com.example.survival.model.DungeonTileKind
import com.example.survival.model.DungeonType
import com.example.survival.model.EvolutionBranch
import com.example.survival.model.InventorySlot
import com.example.survival.model.MapPin
import com.example.survival.model.MapSnapshotTile
import com.example.survival.model.MerchantNpc
import com.example.survival.model.MerchantOffer
import com.example.survival.model.PlacedStructure
import com.example.survival.model.RemotePlayerState
import com.example.survival.model.ResourceNode
import com.example.survival.model.ResourceNodeType
import com.example.survival.model.SurfaceCabinLayout
import com.example.survival.model.SurfaceStructureType
import com.example.survival.model.SurvivalItemType
import com.example.survival.model.SurvivalMinimapPoint
import com.example.world.CHUNK_SIZE
import com.example.world.WorldGenerator
import com.example.world.WorldNoise
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.random.Random

data class PersistedDungeonSummary(
    val id: String,
    val seed: Long,
    val type: DungeonType,
    val returnSurfaceGx: Int,
    val returnSurfaceGy: Int,
    val openedNodeIds: Set<String>,
    val defeatedEnemyIds: Set<String>,
    val openedSecrets: Set<Int>,
    val bossDefeated: Boolean,
    val puzzleSolved: Boolean = false
)

data class SurfaceStructureInfo(
    val type: SurfaceStructureType,
    val anchorGx: Int,
    val anchorGy: Int
)

class SurvivalWorldManager(
    var seed: Long = 20261215L
) {
    private var surfaceGen = WorldGenerator(seed)

    // Key: "sf:gx:gy" -> modified/persisted surface node state
    val nodeOverrides = HashMap<String, ResourceNode>(512)
    // Dynamically spawned surface nodes (meteorites, weather mushrooms, planted crops, etc.)
    val dynamicNodes = HashMap<String, ResourceNode>(128)
    // Placed floor tiles keyed by "sf/dungeonId:gx:gy"
    val floorStructures = HashMap<String, PlacedStructure>(256)
    // Placed upper player structures (walls, doors, chests, furniture, workbenches, torches)
    val structures = HashMap<String, PlacedStructure>(256)
    // Animated door openness (0f closed .. 1f open) keyed identically to structures
    val doorOpenStates = HashMap<String, Float>(64)
    // Persistent remaining chest contents keyed by ResourceNode.id so zero items are lost
    val chestInventories = HashMap<String, MutableList<InventorySlot>>(64)
    // Explored 2x2 buckets on surface and underground
    val exploredSurface = HashSet<Long>(8192)
    val exploredUnderground = HashSet<Long>(4096)
    // Persistent player map pins
    val mapPins = ArrayList<MapPin>(32)

    val creatures = ArrayList<WorldCreatureWrapper>(48)
    val merchants = HashMap<String, MerchantNpc>(8)

    // Procedural Dungeons keyed by entrance node ID
    val dungeons = HashMap<String, DungeonInstance>(16)
    val savedDungeonSummaries = HashMap<String, PersistedDungeonSummary>(16)

    class WorldCreatureWrapper(
        var data: com.example.survival.model.WorldCreature
    )

    private val chunkNodeCache = object : LinkedHashMap<String, List<ResourceNode>>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<ResourceNode>>?): Boolean {
            return size > 120
        }
    }

    private val cabinSectorCache = object : LinkedHashMap<Long, SurfaceCabinLayout?>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, SurfaceCabinLayout?>?): Boolean {
            return size > 180
        }
    }

    fun reset(newSeed: Long) {
        seed = newSeed
        surfaceGen = WorldGenerator(newSeed)
        nodeOverrides.clear()
        dynamicNodes.clear()
        floorStructures.clear()
        structures.clear()
        doorOpenStates.clear()
        chestInventories.clear()
        exploredSurface.clear()
        exploredUnderground.clear()
        mapPins.clear()
        creatures.clear()
        merchants.clear()
        dungeons.clear()
        savedDungeonSummaries.clear()
        chunkNodeCache.clear()
        cabinSectorCache.clear()
    }

    fun layerPrefix(isUnderground: Boolean): String = if (isUnderground) "ug" else "sf"

    fun keyAt(isUnderground: Boolean, gx: Int, gy: Int, dungeonId: String? = null): String {
        return if (isUnderground && dungeonId != null) "$dungeonId:$gx:$gy" else "${layerPrefix(isUnderground)}:$gx:$gy"
    }

    fun surfaceBiomeAt(gx: Int, gy: Int): BiomeType = surfaceGen.evaluateBiomeAndColors(gx, gy).dominantBiome

    fun surfaceTileArgb(gx: Int, gy: Int): Int {
        val eval = surfaceGen.evaluateBiomeAndColors(gx, gy)
        return if (((gx + gy) and 1) == 0) eval.lightArgb else eval.darkArgb
    }

    fun putStructure(st: PlacedStructure) {
        if (st.type.isFloorTile) {
            floorStructures[st.id] = st
        } else {
            structures[st.id] = st
            if (st.type.isDoorTile && st.id !in doorOpenStates) {
                doorOpenStates[st.id] = 0f
            }
        }
    }

    fun exportAllPlacedStructures(): List<PlacedStructure> {
        val all = ArrayList<PlacedStructure>(floorStructures.size + structures.size)
        all.addAll(floorStructures.values)
        all.addAll(structures.values)
        return all
    }

    fun getFloorAt(gx: Int, gy: Int, isUnderground: Boolean, dungeonId: String? = null): PlacedStructure? {
        if (isUnderground && dungeonId != null) {
            floorStructures["$dungeonId:$gx:$gy"]?.let { return it }
        }
        return floorStructures["${layerPrefix(isUnderground)}:$gx:$gy"]
    }

    fun getStructureAt(gx: Int, gy: Int, isUnderground: Boolean, dungeonId: String? = null): PlacedStructure? {
        if (isUnderground && dungeonId != null) {
            structures["$dungeonId:$gx:$gy"]?.let { return it }
        }
        return structures["${layerPrefix(isUnderground)}:$gx:$gy"]
    }

    fun wallConnectMask(gx: Int, gy: Int, isUnderground: Boolean, dungeonId: String? = null): Int {
        var mask = 0
        fun isConnectable(nx: Int, ny: Int): Boolean {
            val st = getStructureAt(nx, ny, isUnderground, dungeonId) ?: return false
            return st.type.isWallTile || st.type.isDoorTile
        }
        if (isConnectable(gx, gy - 1)) mask = mask or 1
        if (isConnectable(gx + 1, gy)) mask = mask or 2
        if (isConnectable(gx, gy + 1)) mask = mask or 4
        if (isConnectable(gx - 1, gy)) mask = mask or 8
        return mask
    }

    fun updateDoorsAnimation(
        snakeHeadX: Float,
        snakeHeadY: Float,
        snakePoints: List<com.example.survival.model.SnakePoint>,
        isUnderground: Boolean,
        dungeonId: String?,
        dt: Float
    ): Boolean {
        var toggledAny = false
        for ((key, st) in structures) {
            if (!st.type.isDoorTile) continue
            val belongsToLayer = if (isUnderground) {
                dungeonId != null && key.startsWith("$dungeonId:")
            } else {
                key.startsWith("sf:")
            }
            if (!belongsToLayer) continue

            val dHead = hypot(st.gx - snakeHeadX, st.gy - snakeHeadY)
            val anyBodyNear = snakePoints.any { hypot(st.gx - it.x, st.gy - it.y) <= 1.4f }
            val shouldOpen = dHead <= 2.15f || anyBodyNear
            val cur = doorOpenStates[key] ?: 0f
            val target = if (shouldOpen) 1f else 0f
            if (cur != target) {
                val step = dt * 4.8f
                val next = if (target > cur) (cur + step).coerceAtMost(1f) else (cur - step).coerceAtLeast(0f)
                if ((cur < 0.45f && next >= 0.45f) || (cur >= 0.45f && next < 0.45f)) {
                    toggledAny = true
                }
                doorOpenStates[key] = next
            }
        }
        return toggledAny
    }

    fun getOrCreateDungeon(entranceNode: ResourceNode): DungeonInstance {
        val dId = entranceNode.id
        dungeons[dId]?.let { return it }

        val summary = savedDungeonSummaries[dId]
        val dSeed = summary?.seed ?: (seed xor (entranceNode.gx.toLong() * 73856093L) xor (entranceNode.gy.toLong() * 19349663L))
        val dType = summary?.type ?: entranceNode.dungeonType ?: DungeonType.ABANDONED_MINE
        val instance = DungeonGenerator.generate(
            id = dId,
            seed = dSeed,
            type = dType,
            returnSurfaceGx = summary?.returnSurfaceGx ?: entranceNode.gx,
            returnSurfaceGy = summary?.returnSurfaceGy ?: entranceNode.gy,
            openedNodeIds = summary?.openedNodeIds ?: emptySet(),
            defeatedEnemyIds = summary?.defeatedEnemyIds ?: emptySet(),
            openedSecrets = summary?.openedSecrets ?: emptySet(),
            bossDefeated = summary?.bossDefeated ?: false,
            puzzleSolved = summary?.puzzleSolved ?: false
        )
        dungeons[dId] = instance
        return instance
    }

    fun exportDungeonSummaries(): List<PersistedDungeonSummary> {
        val out = HashMap<String, PersistedDungeonSummary>(savedDungeonSummaries)
        for ((id, d) in dungeons) {
            val openedNodes = d.nodes.values.filter { it.looted }.map { it.id }.toSet()
            val prevDefeated = out[id]?.defeatedEnemyIds ?: emptySet()
            val activeIds = d.enemies.map { it.id }.toSet()
            out[id] = PersistedDungeonSummary(
                id = id,
                seed = d.seed,
                type = d.type,
                returnSurfaceGx = d.returnSurfaceGx,
                returnSurfaceGy = d.returnSurfaceGy,
                openedNodeIds = openedNodes,
                defeatedEnemyIds = prevDefeated.filter { it !in activeIds }.toSet(),
                openedSecrets = d.openedSecretTiles.toSet(),
                bossDefeated = d.bossDefeated,
                puzzleSolved = d.puzzleSolved
            )
        }
        return out.values.toList()
    }

    fun markExploredAround(gx: Int, gy: Int, radiusTiles: Int, isUnderground: Boolean) {
        val targetSet = if (isUnderground) exploredUnderground else exploredSurface
        if (targetSet.size > 75_000) return
        val rSq = radiusTiles * radiusTiles
        for (dy in -radiusTiles..radiusTiles) {
            for (dx in -radiusTiles..radiusTiles) {
                if (dx * dx + dy * dy <= rSq) {
                    targetSet.add(packPos(Math.floorDiv(gx + dx, 2), Math.floorDiv(gy + dy, 2)))
                }
            }
        }
    }

    fun isExplored(gx: Int, gy: Int, isUnderground: Boolean): Boolean {
        val set = if (isUnderground) exploredUnderground else exploredSurface
        return packPos(Math.floorDiv(gx, 2), Math.floorDiv(gy, 2)) in set
    }

    /**
     * Unified map colors and marker kinds shared between HUD minimap and full-screen Interactive Map:
     * kind: 0 = terrain, 1 = cabin/player structure, 2 = dungeon entrance/exit, 3 = chest/loot,
     *       4 = merchant/pet, 5 = evolution shrine, 6 = custom player pin
     */
    fun buildMinimapSnapshot(
        centerGx: Int,
        centerGy: Int,
        isUnderground: Boolean,
        activeDungeon: DungeonInstance?,
        radiusTiles: Int,
        remotePlayers: List<RemotePlayerState>,
        enemies: List<com.example.survival.model.DungeonEnemy>,
        activePins: List<MapPin> = mapPins
    ): List<SurvivalMinimapPoint> {
        val pts = ArrayList<SurvivalMinimapPoint>(320)
        for (dy in -radiusTiles..radiusTiles) {
            for (dx in -radiusTiles..radiusTiles) {
                val gx = centerGx + dx
                val gy = centerGy + dy
                if (!isExplored(gx, gy, isUnderground)) continue
                if (isUnderground && activeDungeon != null) {
                    if (gx !in 0 until activeDungeon.width || gy !in 0 until activeDungeon.height) continue
                    val tile = activeDungeon.tiles[gy * activeDungeon.width + gx]
                    if (tile == DungeonTileKind.VOID) continue
                    pts.add(SurvivalMinimapPoint(dx, dy, dungeonTileMapArgb(tile, activeDungeon.type), 0))
                } else if (((gx + gy) and 1) == 0) {
                    val cabin = getSurfaceCabinForTile(gx, gy)
                    if (cabin != null) {
                        val c = if (gx in cabin.wallPositions.map { it.x } && cabin.wallPositions.any { it.x == gx && it.y == gy }) {
                            cabin.wallColorArgb
                        } else {
                            cabin.floorColorArgb
                        }
                        pts.add(SurvivalMinimapPoint(dx, dy, c, 1))
                    } else {
                        pts.add(SurvivalMinimapPoint(dx, dy, surfaceTileArgb(gx, gy), 0))
                    }
                }
            }
        }

        if (isUnderground && activeDungeon != null) {
            activeDungeon.nodes.values.forEach { n ->
                val dx = n.gx - centerGx
                val dy = n.gy - centerGy
                if (abs(dx) <= radiusTiles && abs(dy) <= radiusTiles && isExplored(n.gx, n.gy, true)) {
                    when {
                        n.type == ResourceNodeType.UNDERGROUND_EXIT ->
                            pts.add(SurvivalMinimapPoint(dx, dy, MAP_COLOR_DUNGEON_EXIT, 2))
                        n.type.chestTier != null && !n.looted ->
                            pts.add(SurvivalMinimapPoint(dx, dy, MAP_COLOR_CHEST, 3))
                    }
                }
            }
            enemies.forEach { en ->
                val dx = en.x.roundToInt() - centerGx
                val dy = en.y.roundToInt() - centerGy
                if (abs(dx) <= radiusTiles && abs(dy) <= radiusTiles) {
                    pts.add(SurvivalMinimapPoint(dx, dy, MAP_COLOR_ENEMY, 3))
                }
            }
        } else {
            structures.values.forEach { st ->
                if (!st.isUnderground) {
                    val dx = st.gx - centerGx
                    val dy = st.gy - centerGy
                    if (abs(dx) <= radiusTiles && abs(dy) <= radiusTiles) {
                        pts.add(SurvivalMinimapPoint(dx, dy, MAP_COLOR_PLAYER_STRUCT, 1))
                    }
                }
            }
            getNodesInArea(
                centerGx - radiusTiles,
                centerGx + radiusTiles,
                centerGy - radiusTiles,
                centerGy + radiusTiles,
                false,
                null
            ).forEach { n ->
                if (!isExplored(n.gx, n.gy, false)) return@forEach
                val dx = n.gx - centerGx
                val dy = n.gy - centerGy
                when {
                    n.type == ResourceNodeType.UNDERGROUND_ENTRANCE ->
                        pts.add(SurvivalMinimapPoint(dx, dy, MAP_COLOR_DUNGEON_ENTRANCE, 2))
                    n.type == ResourceNodeType.EVOLUTION_SHRINE ->
                        pts.add(SurvivalMinimapPoint(dx, dy, (n.evolutionBranch?.color?.toArgb() ?: MAP_COLOR_SHRINE), 5))
                    n.type.chestTier != null && !n.looted ->
                        pts.add(SurvivalMinimapPoint(dx, dy, MAP_COLOR_CHEST, 3))
                }
            }
            merchants.values.forEach { m ->
                val dx = m.gx - centerGx
                val dy = m.gy - centerGy
                if (abs(dx) <= radiusTiles && abs(dy) <= radiusTiles && isExplored(m.gx, m.gy, false)) {
                    pts.add(SurvivalMinimapPoint(dx, dy, MAP_COLOR_MERCHANT, 4))
                }
            }
            creatures.forEach { w ->
                if (w.data.tamed) {
                    val dx = w.data.x.roundToInt() - centerGx
                    val dy = w.data.y.roundToInt() - centerGy
                    if (abs(dx) <= radiusTiles && abs(dy) <= radiusTiles) {
                        pts.add(SurvivalMinimapPoint(dx, dy, MAP_COLOR_PET, 3))
                    }
                }
            }
        }

        remotePlayers.forEach { rp ->
            if (rp.isUnderground == isUnderground && rp.snakePoints.isNotEmpty()) {
                val dx = rp.snakePoints.first().x.roundToInt() - centerGx
                val dy = rp.snakePoints.first().y.roundToInt() - centerGy
                if (abs(dx) <= radiusTiles && abs(dy) <= radiusTiles) {
                    pts.add(SurvivalMinimapPoint(dx, dy, rp.colorArgb, 4))
                }
            }
        }

        activePins.forEach { pin ->
            if (pin.isUnderground == isUnderground) {
                val dx = pin.gx - centerGx
                val dy = pin.gy - centerGy
                if (abs(dx) <= radiusTiles && abs(dy) <= radiusTiles) {
                    pts.add(SurvivalMinimapPoint(dx, dy, pin.colorArgb, 6))
                }
            }
        }
        return pts
    }

    /**
     * Generates a unified snapshot of explored terrain, cabins, structures, dungeons, shrines,
     * chests, merchants, and user pins for the Interactive Map overlay.
     */
    fun buildInteractiveMapSnapshot(
        centerGx: Int,
        centerGy: Int,
        isUnderground: Boolean,
        activeDungeon: DungeonInstance?,
        activePins: List<MapPin> = mapPins
    ): List<MapSnapshotTile> {
        val result = ArrayList<MapSnapshotTile>(2400)
        if (isUnderground && activeDungeon != null) {
            for (gy in 0 until activeDungeon.height) {
                for (gx in 0 until activeDungeon.width) {
                    if (!isExplored(gx, gy, true)) continue
                    val tile = activeDungeon.tiles[gy * activeDungeon.width + gx]
                    if (tile == DungeonTileKind.VOID) continue
                    result.add(MapSnapshotTile(gx, gy, dungeonTileMapArgb(tile, activeDungeon.type), 0))
                }
            }
            activeDungeon.nodes.values.forEach { n ->
                if (isExplored(n.gx, n.gy, true) && (!n.looted || n.type == ResourceNodeType.UNDERGROUND_EXIT)) {
                    val kind = when {
                        n.type == ResourceNodeType.UNDERGROUND_EXIT -> 2
                        n.type.chestTier != null -> 3
                        else -> -1
                    }
                    if (kind >= 0) {
                        val c = if (kind == 2) MAP_COLOR_DUNGEON_EXIT else MAP_COLOR_CHEST
                        result.add(MapSnapshotTile(n.gx, n.gy, c, kind))
                    }
                }
            }
            activePins.filter { it.isUnderground }.forEach { pin ->
                result.add(MapSnapshotTile(pin.gx, pin.gy, pin.colorArgb, 6))
            }
            return result
        }

        val maxSpan = 96
        for (by in ((centerGy - maxSpan)..(centerGy + maxSpan)) step 2) {
            for (bx in ((centerGx - maxSpan)..(centerGx + maxSpan)) step 2) {
                if (!isExplored(bx, by, false)) continue
                result.add(MapSnapshotTile(bx, by, surfaceTileArgb(bx, by), 0))
            }
        }

        val cabins = getVisibleCabinsInArea(centerGx - maxSpan, centerGx + maxSpan, centerGy - maxSpan, centerGy + maxSpan)
        for (cabin in cabins) {
            cabin.floorPositions.forEach { p ->
                if (isExplored(p.x, p.y, false)) {
                    result.add(MapSnapshotTile(p.x, p.y, cabin.floorColorArgb, 1))
                }
            }
            cabin.wallPositions.forEach { p ->
                if (isExplored(p.x, p.y, false)) {
                    result.add(MapSnapshotTile(p.x, p.y, cabin.wallColorArgb, 1))
                }
            }
        }

        for ((_, st) in floorStructures) {
            if (!st.isUnderground && abs(st.gx - centerGx) <= maxSpan && abs(st.gy - centerGy) <= maxSpan && isExplored(st.gx, st.gy, false)) {
                result.add(MapSnapshotTile(st.gx, st.gy, 0xFFC29263.toInt(), 1))
            }
        }
        for ((_, st) in structures) {
            if (!st.isUnderground && abs(st.gx - centerGx) <= maxSpan && abs(st.gy - centerGy) <= maxSpan && isExplored(st.gx, st.gy, false)) {
                val c = if (st.type == SurvivalItemType.CHEST || st.type == SurvivalItemType.IMPROVED_CHEST) MAP_COLOR_CHEST else MAP_COLOR_PLAYER_STRUCT
                result.add(MapSnapshotTile(st.gx, st.gy, c, 1))
            }
        }

        val nodes = getNodesInArea(centerGx - maxSpan, centerGx + maxSpan, centerGy - maxSpan, centerGy + maxSpan, false, null)
        for (n in nodes) {
            if (!isExplored(n.gx, n.gy, false)) continue
            when {
                n.type == ResourceNodeType.UNDERGROUND_ENTRANCE ->
                    result.add(MapSnapshotTile(n.gx, n.gy, MAP_COLOR_DUNGEON_ENTRANCE, 2))
                n.type == ResourceNodeType.EVOLUTION_SHRINE ->
                    result.add(MapSnapshotTile(n.gx, n.gy, (n.evolutionBranch?.color?.toArgb() ?: MAP_COLOR_SHRINE), 5))
                n.type.chestTier != null && !n.looted ->
                    result.add(MapSnapshotTile(n.gx, n.gy, MAP_COLOR_CHEST, 3))
            }
        }
        merchants.values.forEach { m ->
            if (isExplored(m.gx, m.gy, false) && abs(m.gx - centerGx) <= maxSpan && abs(m.gy - centerGy) <= maxSpan) {
                result.add(MapSnapshotTile(m.gx, m.gy, MAP_COLOR_MERCHANT, 4))
            }
        }
        activePins.filter { !it.isUnderground }.forEach { pin ->
            result.add(MapSnapshotTile(pin.gx, pin.gy, pin.colorArgb, 6))
        }
        return result
    }

    private fun dungeonTileMapArgb(tile: DungeonTileKind, type: DungeonType): Int = when (tile) {
        DungeonTileKind.WALL -> 0xFF1A1E26.toInt()
        DungeonTileKind.SECRET_WALL -> 0xFF4F3E63.toInt()
        DungeonTileKind.PUZZLE_GATE -> 0xFFBA6D28.toInt()
        DungeonTileKind.HEATED_FLOOR -> 0xFFFF6D3B.toInt()
        DungeonTileKind.TEMP_BRIDGE -> 0xFF6B9982.toInt()
        DungeonTileKind.RAIL_FLOOR -> 0xFF695E50.toInt()
        DungeonTileKind.RUNE_FLOOR -> 0xFF49546E.toInt()
        else -> type.floorLight.toArgb()
    }

    // ---- Macro-Sector Dungeon Placement (No Axis Mirroring, No Overlap, Weighted by Biome) ----

    private fun dungeonCandidatePosInSector(sx: Int, sy: Int): GridPos? {
        if (sx == 0 && sy == 0) return null
        val h = abs((sx * 83492791L xor sy * 2971215073L xor seed * 17L).toInt())
        val cx = sx * DUNGEON_SECTOR_SIZE + 14 + (h % 44)
        val cy = sy * DUNGEON_SECTOR_SIZE + 14 + ((h / 47) % 44)
        if (hypot(cx.toFloat(), cy.toFloat()) < 44f) return null
        // Check against starter dungeons
        if (hypot((cx - 8).toFloat(), (cy + 6).toFloat()) < 42f) return null
        if (hypot((cx + 12).toFloat(), (cy - 10).toFloat()) < 42f) return null

        val biome = surfaceGen.evaluateBiomeAndColors(cx, cy).tileBiome
        val chancePercent = when (biome) {
            BiomeType.DARK_WASTES, BiomeType.FIRE_LANDS, BiomeType.CRYSTAL_CAVES -> 78
            BiomeType.MUSHROOM_WASTES, BiomeType.DESERT, BiomeType.ICE_LANDS -> 66
            BiomeType.ENCHANTED_FOREST, BiomeType.TOXIC_SWAMPS, BiomeType.AUTUMN_FOREST -> 58
            else -> 48
        }
        if ((h / 13) % 100 >= chancePercent) return null
        return GridPos(cx, cy)
    }

    fun getDungeonEntranceAt(gx: Int, gy: Int): ResourceNode? {
        if (gx == 8 && gy == -6) {
            return ResourceNode(
                keyAt(false, gx, gy), gx, gy, false,
                ResourceNodeType.UNDERGROUND_ENTRANCE,
                dungeonType = DungeonType.ABANDONED_MINE,
                entranceStyle = DungeonEntranceStyle.ABANDONED_MINE_SHAFT
            )
        }
        if (gx == -12 && gy == 10) {
            return ResourceNode(
                keyAt(false, gx, gy), gx, gy, false,
                ResourceNodeType.UNDERGROUND_ENTRANCE,
                dungeonType = DungeonType.MUSHROOM_DUNGEON,
                entranceStyle = DungeonEntranceStyle.MAGIC_PORTAL
            )
        }
        val sx = Math.floorDiv(gx, DUNGEON_SECTOR_SIZE)
        val sy = Math.floorDiv(gy, DUNGEON_SECTOR_SIZE)
        val cand = dungeonCandidatePosInSector(sx, sy) ?: return null
        if (cand.x != gx || cand.y != gy) return null

        // Enforce strict minimum spacing of 48 tiles between neighboring sector dungeons
        val myPriority = WorldNoise.hashFloat01(sx, sy, seed + 5511L)
        for (ny in (sy - 1)..(sy + 1)) {
            for (nx in (sx - 1)..(sx + 1)) {
                if (nx == sx && ny == sy) continue
                val other = dungeonCandidatePosInSector(nx, ny) ?: continue
                if (hypot((other.x - cand.x).toFloat(), (other.y - cand.y).toFloat()) < 48f) {
                    val otherPriority = WorldNoise.hashFloat01(nx, ny, seed + 5511L)
                    if (otherPriority < myPriority) return null
                }
            }
        }

        val biome = surfaceGen.evaluateBiomeAndColors(gx, gy).tileBiome
        val dHash = abs((gx * 31 + gy * 17) xor seed.toInt())
        val dType = biomeMatchedDungeon(biome, dHash)
        val eStyle = styleForDungeon(dType, dHash)
        return ResourceNode(
            keyAt(false, gx, gy), gx, gy, false,
            ResourceNodeType.UNDERGROUND_ENTRANCE,
            dungeonType = dType,
            entranceStyle = eStyle
        )
    }

    // ---- Evolution Shrines (Special World Locations for Snake Evolution) ----

    private fun shrineCandidateInSector(sx: Int, sy: Int): Pair<GridPos, EvolutionBranch>? {
        if (sx == 0 && sy == 0) return null
        val h = abs((sx * 49979687L xor sy * 67867967L xor seed * 29L).toInt())
        if (h % 100 >= 62) return null
        val gx = sx * SHRINE_SECTOR_SIZE + 12 + (h % 32)
        val gy = sy * SHRINE_SECTOR_SIZE + 12 + ((h / 37) % 32)
        if (hypot(gx.toFloat(), gy.toFloat()) < 16f) return null

        // Keep safe distance from any dungeon entrance
        val dsx = Math.floorDiv(gx, DUNGEON_SECTOR_SIZE)
        val dsy = Math.floorDiv(gy, DUNGEON_SECTOR_SIZE)
        for (ny in (dsy - 1)..(dsy + 1)) {
            for (nx in (dsx - 1)..(dsx + 1)) {
                val dun = dungeonCandidatePosInSector(nx, ny) ?: continue
                if (hypot((dun.x - gx).toFloat(), (dun.y - gy).toFloat()) < 13f) return null
            }
        }
        if (hypot((gx - 8).toFloat(), (gy + 6).toFloat()) < 12f) return null
        if (hypot((gx + 12).toFloat(), (gy - 10).toFloat()) < 12f) return null

        val biome = surfaceGen.evaluateBiomeAndColors(gx, gy).tileBiome
        val branch = branchForBiome(biome, h)
        return GridPos(gx, gy) to branch
    }

    private fun getEvolutionShrineAt(gx: Int, gy: Int): ResourceNode? {
        // Two accessible early evolution shrines so players discover all mechanics naturally
        if (gx == 18 && gy == 14) {
            return ResourceNode(
                keyAt(false, gx, gy), gx, gy, false,
                ResourceNodeType.EVOLUTION_SHRINE,
                evolutionBranch = EvolutionBranch.PHYSICAL
            )
        }
        if (gx == -18 && gy == -14) {
            return ResourceNode(
                keyAt(false, gx, gy), gx, gy, false,
                ResourceNodeType.EVOLUTION_SHRINE,
                evolutionBranch = EvolutionBranch.EXPLORATION
            )
        }
        val sx = Math.floorDiv(gx + 28, SHRINE_SECTOR_SIZE)
        val sy = Math.floorDiv(gy + 28, SHRINE_SECTOR_SIZE)
        val (pos, branch) = shrineCandidateInSector(sx, sy) ?: return null
        if (pos.x != gx || pos.y != gy) return null
        return ResourceNode(
            keyAt(false, gx, gy), gx, gy, false,
            ResourceNodeType.EVOLUTION_SHRINE,
            evolutionBranch = branch
        )
    }

    private fun branchForBiome(biome: BiomeType, hash: Int): EvolutionBranch = when (biome) {
        BiomeType.DESERT, BiomeType.FIRE_LANDS, BiomeType.DARK_WASTES -> EvolutionBranch.PHYSICAL
        BiomeType.GREEN_PLAINS -> if (hash % 2 == 0) EvolutionBranch.PHYSICAL else EvolutionBranch.BODY
        BiomeType.AUTUMN_FOREST, BiomeType.TOXIC_SWAMPS, BiomeType.MUSHROOM_WASTES, BiomeType.HONEY_HIVE -> EvolutionBranch.BODY
        BiomeType.ENCHANTED_FOREST, BiomeType.CRYSTAL_CAVES, BiomeType.LAVENDER_FIELDS, BiomeType.CHERRY_BLOSSOM -> EvolutionBranch.MAGIC
        BiomeType.ICE_LANDS, BiomeType.SKY_ISLANDS, BiomeType.CORAL_REEF -> EvolutionBranch.EXPLORATION
    }

    // ---- Terraria-Style Enclosed Surface Cabins ----

    private fun cabinSectorKey(ax: Int, ay: Int): Long = packPos(ax, ay)

    fun getSurfaceCabinByAnchor(anchorGx: Int, anchorGy: Int): SurfaceCabinLayout? {
        val key = cabinSectorKey(anchorGx, anchorGy)
        if (cabinSectorCache.containsKey(key)) return cabinSectorCache[key]

        if (abs(anchorGx) < 16 && abs(anchorGy) < 16) {
            cabinSectorCache[key] = null
            return null
        }

        // Never overlap starter dungeons, macro-dungeons, or evolution shrines
        if (hypot((anchorGx - 8).toFloat(), (anchorGy + 6).toFloat()) < 10f ||
            hypot((anchorGx + 12).toFloat(), (anchorGy - 10).toFloat()) < 10f ||
            hypot((anchorGx - 18).toFloat(), (anchorGy - 14).toFloat()) < 9f ||
            hypot((anchorGx + 18).toFloat(), (anchorGy + 14).toFloat()) < 9f
        ) {
            cabinSectorCache[key] = null
            return null
        }

        val dsx = Math.floorDiv(anchorGx, DUNGEON_SECTOR_SIZE)
        val dsy = Math.floorDiv(anchorGy, DUNGEON_SECTOR_SIZE)
        for (ny in (dsy - 1)..(dsy + 1)) {
            for (nx in (dsx - 1)..(dsx + 1)) {
                val dun = dungeonCandidatePosInSector(nx, ny) ?: continue
                if (hypot((dun.x - anchorGx).toFloat(), (dun.y - anchorGy).toFloat()) < 10.5f) {
                    cabinSectorCache[key] = null
                    return null
                }
            }
        }
        val ssx = Math.floorDiv(anchorGx + 28, SHRINE_SECTOR_SIZE)
        val ssy = Math.floorDiv(anchorGy + 28, SHRINE_SECTOR_SIZE)
        for (ny in (ssy - 1)..(ssy + 1)) {
            for (nx in (ssx - 1)..(ssx + 1)) {
                val sh = shrineCandidateInSector(nx, ny)?.first ?: continue
                if (hypot((sh.x - anchorGx).toFloat(), (sh.y - anchorGy).toFloat()) < 8.5f) {
                    cabinSectorCache[key] = null
                    return null
                }
            }
        }

        val h = abs((anchorGx * 73856093L xor anchorGy * 19349663L xor seed).toInt())
        if (h % 100 >= 46) {
            cabinSectorCache[key] = null
            return null
        }

        val biome = surfaceBiomeAt(anchorGx, anchorGy)
        val type = pickSurfaceStructureType(biome, h)
        val width = 7
        val height = 6
        val minX = anchorGx - 3
        val maxX = anchorGx + 3
        val minY = anchorGy - 3
        val maxY = anchorGy + 2
        val doorway = GridPos(anchorGx, maxY)

        val walls = LinkedHashSet<GridPos>()
        val floor = LinkedHashSet<GridPos>()
        for (y in minY..maxY) {
            for (x in minX..maxX) {
                val p = GridPos(x, y)
                if (x == minX || x == maxX || y == minY || y == maxY) {
                    if (p != doorway) walls.add(p) else floor.add(p)
                } else {
                    floor.add(p)
                }
            }
        }

        val chestPos = GridPos(anchorGx, minY + 1)
        val furniture = listOf(
            GridPos(minX + 1, minY + 1) to when (type) {
                SurfaceStructureType.SHRINE -> CabinFurnitureKind.LANTERN_STAND
                SurfaceStructureType.MINER_POST -> CabinFurnitureKind.ANVIL
                SurfaceStructureType.RUINED_HOUSE -> CabinFurnitureKind.BOOKSHELF
                else -> CabinFurnitureKind.BEDROLL
            },
            GridPos(maxX - 1, minY + 1) to when (type) {
                SurfaceStructureType.CAMP -> CabinFurnitureKind.BARREL
                SurfaceStructureType.WATCHTOWER -> CabinFurnitureKind.TABLE
                else -> CabinFurnitureKind.BARREL
            },
            GridPos(minX + 1, maxY - 1) to CabinFurnitureKind.LANTERN_STAND
        )

        val (wallCol, roofCol, floorCol) = cabinPaletteFor(biome, type)
        val layout = SurfaceCabinLayout(
            id = "cab_${anchorGx}_$anchorGy",
            anchorGx = anchorGx,
            anchorGy = anchorGy,
            styleType = type,
            width = width,
            height = height,
            wallPositions = walls,
            doorwayPos = doorway,
            floorPositions = floor,
            chestPos = chestPos,
            furniture = furniture,
            wallColorArgb = wallCol,
            roofColorArgb = roofCol,
            floorColorArgb = floorCol
        )
        cabinSectorCache[key] = layout
        return layout
    }

    fun getSurfaceCabinForTile(gx: Int, gy: Int): SurfaceCabinLayout? {
        val anchorGx = Math.floorDiv(gx + 13, CABIN_SECTOR_SIZE) * CABIN_SECTOR_SIZE
        val anchorGy = Math.floorDiv(gy + 13, CABIN_SECTOR_SIZE) * CABIN_SECTOR_SIZE
        val cabin = getSurfaceCabinByAnchor(anchorGx, anchorGy) ?: return null
        val p = GridPos(gx, gy)
        return if (p in cabin.wallPositions || p in cabin.floorPositions) cabin else null
    }

    fun isInsideCabinClearing(gx: Int, gy: Int): Boolean {
        val anchorGx = Math.floorDiv(gx + 13, CABIN_SECTOR_SIZE) * CABIN_SECTOR_SIZE
        val anchorGy = Math.floorDiv(gy + 13, CABIN_SECTOR_SIZE) * CABIN_SECTOR_SIZE
        val cabin = getSurfaceCabinByAnchor(anchorGx, anchorGy) ?: return false
        return gx in (cabin.anchorGx - 4)..(cabin.anchorGx + 4) &&
            gy in (cabin.anchorGy - 4)..(cabin.anchorGy + 4)
    }

    fun getVisibleCabinsInArea(minGx: Int, maxGx: Int, minGy: Int, maxGy: Int): List<SurfaceCabinLayout> {
        val startAx = Math.floorDiv(minGx + 13 - 4, CABIN_SECTOR_SIZE) * CABIN_SECTOR_SIZE
        val endAx = Math.floorDiv(maxGx + 13 + 4, CABIN_SECTOR_SIZE) * CABIN_SECTOR_SIZE
        val startAy = Math.floorDiv(minGy + 13 - 4, CABIN_SECTOR_SIZE) * CABIN_SECTOR_SIZE
        val endAy = Math.floorDiv(maxGy + 13 + 4, CABIN_SECTOR_SIZE) * CABIN_SECTOR_SIZE
        val list = ArrayList<SurfaceCabinLayout>(8)
        var ay = startAy
        while (ay <= endAy) {
            var ax = startAx
            while (ax <= endAx) {
                getSurfaceCabinByAnchor(ax, ay)?.let { list.add(it) }
                ax += CABIN_SECTOR_SIZE
            }
            ay += CABIN_SECTOR_SIZE
        }
        return list
    }

    fun getSurfaceStructureInfoAt(gx: Int, gy: Int): SurfaceStructureInfo? {
        val cabin = getSurfaceCabinForTile(gx, gy) ?: return null
        return SurfaceStructureInfo(cabin.styleType, cabin.anchorGx, cabin.anchorGy)
    }

    private fun cabinPaletteFor(biome: BiomeType, type: SurfaceStructureType): Triple<Int, Int, Int> = when (biome) {
        BiomeType.DESERT -> Triple(0xFFC29C6B.toInt(), 0xFFD4AD7A.toInt(), 0xFF9C7B50.toInt())
        BiomeType.ICE_LANDS -> Triple(0xFF6B8DA8.toInt(), 0xFF8AB5D4.toInt(), 0xFF47637A.toInt())
        BiomeType.FIRE_LANDS, BiomeType.DARK_WASTES -> Triple(0xFF4E4047.toInt(), 0xFF663834.toInt(), 0xFF362E32.toInt())
        BiomeType.ENCHANTED_FOREST, BiomeType.CRYSTAL_CAVES -> Triple(0xFF5D537D.toInt(), 0xFF7B63B3.toInt(), 0xFF433D5E.toInt())
        BiomeType.MUSHROOM_WASTES, BiomeType.TOXIC_SWAMPS -> Triple(0xFF634F5B.toInt(), 0xFF8C4E78.toInt(), 0xFF4B3D45.toInt())
        BiomeType.LAVENDER_FIELDS, BiomeType.CHERRY_BLOSSOM -> Triple(0xFF85685A.toInt(), 0xFFA66B8A.toInt(), 0xFF6E574B.toInt())
        else -> when (type) {
            SurfaceStructureType.WATCHTOWER, SurfaceStructureType.MINER_POST ->
                Triple(0xFF67707D.toInt(), 0xFF4B5566.toInt(), 0xFF535963.toInt())
            else -> Triple(0xFF7E5739.toInt(), 0xFF9E5138.toInt(), 0xFF6E4B32.toInt())
        }
    }

    private fun pickSurfaceStructureType(biome: BiomeType, hash: Int): SurfaceStructureType = when (biome) {
        BiomeType.GREEN_PLAINS, BiomeType.AUTUMN_FOREST -> if (hash % 2 == 0) SurfaceStructureType.CAMP else SurfaceStructureType.RUINED_HOUSE
        BiomeType.DESERT, BiomeType.DARK_WASTES -> if (hash % 2 == 0) SurfaceStructureType.RUINED_HOUSE else SurfaceStructureType.SHRINE
        BiomeType.ENCHANTED_FOREST, BiomeType.LAVENDER_FIELDS, BiomeType.CHERRY_BLOSSOM -> SurfaceStructureType.SHRINE
        BiomeType.ICE_LANDS, BiomeType.SKY_ISLANDS -> SurfaceStructureType.WATCHTOWER
        BiomeType.CRYSTAL_CAVES, BiomeType.FIRE_LANDS -> SurfaceStructureType.MINER_POST
        BiomeType.MUSHROOM_WASTES, BiomeType.TOXIC_SWAMPS, BiomeType.CORAL_REEF, BiomeType.HONEY_HIVE -> SurfaceStructureType.HIDEOUT
    }

    fun getNodeAt(gx: Int, gy: Int, isUnderground: Boolean, activeDungeon: DungeonInstance? = null): ResourceNode? {
        if (isUnderground && activeDungeon != null) {
            return activeDungeon.nodes.values.firstOrNull { it.gx == gx && it.gy == gy }
        }
        val k = keyAt(false, gx, gy)
        nodeOverrides[k]?.let { return it }
        dynamicNodes[k]?.let { return it }
        val cx = Math.floorDiv(gx, CHUNK_SIZE)
        val cy = Math.floorDiv(gy, CHUNK_SIZE)
        return getBaseSurfaceChunkNodes(cx, cy).firstOrNull { it.gx == gx && it.gy == gy }
    }

    fun obstacleHalfExtentAt(gx: Int, gy: Int, isUnderground: Boolean, activeDungeon: DungeonInstance? = null): Float {
        if (isUnderground && activeDungeon != null) {
            if (gx !in 0 until activeDungeon.width || gy !in 0 until activeDungeon.height) return 0.49f
            val tile = activeDungeon.tiles[gy * activeDungeon.width + gx]
            if (tile == DungeonTileKind.WALL || tile == DungeonTileKind.VOID ||
                tile == DungeonTileKind.SECRET_WALL || tile == DungeonTileKind.PUZZLE_GATE
            ) {
                return 0.48f
            }
        } else {
            val cabin = getSurfaceCabinForTile(gx, gy)
            if (cabin != null) {
                val p = GridPos(gx, gy)
                if (p in cabin.wallPositions) return 0.44f
                val furn = cabin.furniture.firstOrNull { it.first == p }?.second
                if (furn != null && furn != CabinFurnitureKind.BEDROLL && furn != CabinFurnitureKind.LANTERN_STAND) {
                    return 0.25f
                }
            }
        }
        val struct = getStructureAt(gx, gy, isUnderground, activeDungeon?.id)
        if (struct != null && struct.type.blocksMovement) {
            if (struct.type.isDoorTile) {
                val openRatio = doorOpenStates[struct.id] ?: 0f
                if (openRatio >= 0.45f) return 0f
            }
            return 0.43f
        }
        val node = getNodeAt(gx, gy, isUnderground, activeDungeon) ?: return 0f
        if (!node.type.blocksMovement || node.looted || node.regrowthRemainingSec > 0f) return 0f
        return when (node.type) {
            ResourceNodeType.LARGE_TREE -> 0.40f
            else -> 0.34f
        }
    }

    fun isMovementBlocked(gx: Int, gy: Int, isUnderground: Boolean, activeDungeon: DungeonInstance? = null): Boolean {
        return obstacleHalfExtentAt(gx, gy, isUnderground, activeDungeon) > 0f
    }

    fun resolveCircleCollision(
        fx: Float,
        fy: Float,
        radius: Float,
        isUnderground: Boolean,
        activeDungeon: DungeonInstance?
    ): Pair<Float, Float> {
        var cx = fx
        var cy = fy

        repeat(3) {
            val baseGx = cx.roundToInt()
            val baseGy = cy.roundToInt()
            for (gy in (baseGy - 1)..(baseGy + 1)) {
                for (gx in (baseGx - 1)..(baseGx + 1)) {
                    val half = obstacleHalfExtentAt(gx, gy, isUnderground, activeDungeon)
                    if (half <= 0f) continue

                    val minX = gx - half
                    val maxX = gx + half
                    val minY = gy - half
                    val maxY = gy + half

                    val closestX = cx.coerceIn(minX, maxX)
                    val closestY = cy.coerceIn(minY, maxY)
                    val dx = cx - closestX
                    val dy = cy - closestY
                    val distSq = dx * dx + dy * dy

                    if (distSq < radius * radius) {
                        if (distSq > 1e-6f) {
                            val dist = kotlin.math.sqrt(distSq)
                            val push = radius - dist + 0.002f
                            cx += (dx / dist) * push
                            cy += (dy / dist) * push
                        } else {
                            val leftBlocked = obstacleHalfExtentAt(gx - 1, gy, isUnderground, activeDungeon) > 0f
                            val rightBlocked = obstacleHalfExtentAt(gx + 1, gy, isUnderground, activeDungeon) > 0f
                            val topBlocked = obstacleHalfExtentAt(gx, gy - 1, isUnderground, activeDungeon) > 0f
                            val bottomBlocked = obstacleHalfExtentAt(gx, gy + 1, isUnderground, activeDungeon) > 0f
                            val leftDist = abs(cx - minX) + if (leftBlocked) 10f else 0f
                            val rightDist = abs(maxX - cx) + if (rightBlocked) 10f else 0f
                            val topDist = abs(cy - minY) + if (topBlocked) 10f else 0f
                            val bottomDist = abs(maxY - cy) + if (bottomBlocked) 10f else 0f
                            val minEdge = minOf(leftDist, rightDist, topDist, bottomDist)
                            when (minEdge) {
                                leftDist -> cx = minX - radius - 0.005f
                                rightDist -> cx = maxX + radius + 0.005f
                                topDist -> cy = minY - radius - 0.005f
                                else -> cy = maxY + radius + 0.005f
                            }
                        }
                    }
                }
            }
        }
        return cx to cy
    }

    fun isContinuousPositionBlocked(
        fx: Float,
        fy: Float,
        isUnderground: Boolean,
        activeDungeon: DungeonInstance?,
        radius: Float = 0.27f
    ): Boolean {
        val baseGx = fx.roundToInt()
        val baseGy = fy.roundToInt()
        for (gy in (baseGy - 1)..(baseGy + 1)) {
            for (gx in (baseGx - 1)..(baseGx + 1)) {
                val half = obstacleHalfExtentAt(gx, gy, isUnderground, activeDungeon)
                if (half <= 0f) continue
                val closestX = fx.coerceIn(gx - half, gx + half)
                val closestY = fy.coerceIn(gy - half, gy + half)
                val dx = fx - closestX
                val dy = fy - closestY
                if (dx * dx + dy * dy < radius * radius) {
                    return true
                }
            }
        }
        return false
    }

    fun getNodesInArea(
        minGx: Int,
        maxGx: Int,
        minGy: Int,
        maxGy: Int,
        isUnderground: Boolean,
        activeDungeon: DungeonInstance? = null
    ): List<ResourceNode> {
        if (isUnderground && activeDungeon != null) {
            return activeDungeon.nodes.values.filter {
                it.gx in minGx..maxGx && it.gy in minGy..maxGy
            }
        }
        val minCx = Math.floorDiv(minGx, CHUNK_SIZE)
        val maxCx = Math.floorDiv(maxGx, CHUNK_SIZE)
        val minCy = Math.floorDiv(minGy, CHUNK_SIZE)
        val maxCy = Math.floorDiv(maxGy, CHUNK_SIZE)

        val seen = HashMap<String, ResourceNode>(64)
        for (cy in minCy..maxCy) {
            for (cx in minCx..maxCx) {
                for (n in getBaseSurfaceChunkNodes(cx, cy)) {
                    if (n.gx in minGx..maxGx && n.gy in minGy..maxGy) {
                        seen[n.id] = nodeOverrides[n.id] ?: n
                    }
                }
            }
        }
        for ((k, dn) in dynamicNodes) {
            if (!dn.isUnderground && dn.gx in minGx..maxGx && dn.gy in minGy..maxGy) {
                seen[k] = nodeOverrides[k] ?: dn
            }
        }
        return seen.values.toList()
    }

    private fun getBaseSurfaceChunkNodes(cx: Int, cy: Int): List<ResourceNode> {
        val cacheKey = "sf:$cx:$cy"
        chunkNodeCache[cacheKey]?.let { return it }

        val list = ArrayList<ResourceNode>(18)
        val baseX = cx * CHUNK_SIZE
        val baseY = cy * CHUNK_SIZE

        val starterYoungTrees = setOf(packPos(3, -3), packPos(-4, 2))
        val starterTrees = setOf(packPos(6, -1), packPos(-6, -3), packPos(4, 5))
        val starterLargeTrees = setOf(packPos(-8, 6))
        val starterRocks = setOf(packPos(3, 3), packPos(-3, -4))
        val starterApples = setOf(packPos(2, 1), packPos(-2, -1), packPos(5, 2))

        for (ly in 0 until CHUNK_SIZE) {
            for (lx in 0 until CHUNK_SIZE) {
                val gx = baseX + lx
                val gy = baseY + ly
                val dist0 = hypot(gx.toFloat(), gy.toFloat())
                val id = keyAt(false, gx, gy)
                val pKey = packPos(gx, gy)

                getDungeonEntranceAt(gx, gy)?.let { dunNode ->
                    list.add(dunNode)
                    continue
                }

                getEvolutionShrineAt(gx, gy)?.let { shrineNode ->
                    list.add(shrineNode)
                    continue
                }

                if (pKey in starterYoungTrees) {
                    list.add(ResourceNode(id, gx, gy, false, ResourceNodeType.YOUNG_TREE, SurvivalItemType.WOOD))
                    continue
                }
                if (pKey in starterTrees) {
                    list.add(ResourceNode(id, gx, gy, false, ResourceNodeType.TREE, SurvivalItemType.WOOD))
                    continue
                }
                if (pKey in starterLargeTrees) {
                    list.add(ResourceNode(id, gx, gy, false, ResourceNodeType.LARGE_TREE, SurvivalItemType.WOOD))
                    continue
                }
                if (pKey in starterRocks) {
                    list.add(ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.STONE))
                    continue
                }
                if (pKey in starterApples) {
                    list.add(ResourceNode(id, gx, gy, false, ResourceNodeType.APPLE_DROP, SurvivalItemType.RED_APPLE))
                    continue
                }
                if (dist0 < 4.5f) continue

                // Enclosed Surface Cabins (Terraria-style rooms with chest inside & clear footprint)
                if (isInsideCabinClearing(gx, gy)) {
                    val cabin = getSurfaceCabinForTile(gx, gy)
                    if (cabin != null && gx == cabin.chestPos.x && gy == cabin.chestPos.y) {
                        val chestTier = when (cabin.styleType) {
                            SurfaceStructureType.SHRINE -> ResourceNodeType.CHEST_MAGIC
                            SurfaceStructureType.WATCHTOWER, SurfaceStructureType.MINER_POST -> ResourceNodeType.CHEST_IRON
                            SurfaceStructureType.RUINED_HOUSE -> ResourceNodeType.CHEST_GOLDEN
                            else -> ResourceNodeType.CHEST_WOODEN
                        }
                        list.add(ResourceNode(id, gx, gy, false, chestTier))
                    }
                    continue
                }

                val biome = surfaceGen.evaluateBiomeAndColors(gx, gy).tileBiome
                val r1 = WorldNoise.hashFloat01(gx, gy, seed + 1201L)
                val r2 = WorldNoise.hashFloat01(gx, gy, seed + 2203L)
                val node = pickSurfaceNode(id, gx, gy, biome, r1, r2)
                if (node != null) list.add(node)
            }
        }
        chunkNodeCache[cacheKey] = list
        return list
    }

    private fun biomeMatchedDungeon(biome: BiomeType, hash: Int): DungeonType = when (biome) {
        BiomeType.DESERT, BiomeType.DARK_WASTES -> if (hash % 4 == 0) DungeonType.FIRE_CATACOMBS else DungeonType.ANCIENT_RUINS
        BiomeType.MUSHROOM_WASTES, BiomeType.TOXIC_SWAMPS -> DungeonType.MUSHROOM_DUNGEON
        BiomeType.CRYSTAL_CAVES, BiomeType.ICE_LANDS, BiomeType.CORAL_REEF -> DungeonType.CRYSTAL_LABYRINTH
        BiomeType.FIRE_LANDS -> DungeonType.FIRE_CATACOMBS
        BiomeType.ENCHANTED_FOREST, BiomeType.LAVENDER_FIELDS, BiomeType.CHERRY_BLOSSOM ->
            if (hash % 2 == 0) DungeonType.MUSHROOM_DUNGEON else DungeonType.ANCIENT_RUINS
        else -> DungeonType.entries[hash % DungeonType.entries.size]
    }

    private fun styleForDungeon(type: DungeonType, hash: Int): DungeonEntranceStyle = when (type) {
        DungeonType.ABANDONED_MINE -> if (hash % 2 == 0) DungeonEntranceStyle.ABANDONED_MINE_SHAFT else DungeonEntranceStyle.CAVE_PASSAGE
        DungeonType.MUSHROOM_DUNGEON -> if (hash % 2 == 0) DungeonEntranceStyle.HOLLOW_TREE else DungeonEntranceStyle.MAGIC_PORTAL
        DungeonType.CRYSTAL_LABYRINTH -> if (hash % 2 == 0) DungeonEntranceStyle.CAVE_PASSAGE else DungeonEntranceStyle.MAGIC_PORTAL
        DungeonType.ANCIENT_RUINS -> if (hash % 3 == 0) DungeonEntranceStyle.ANCIENT_DOOR else DungeonEntranceStyle.STONE_RUINS
        DungeonType.FIRE_CATACOMBS -> if (hash % 3 == 0) DungeonEntranceStyle.ANCIENT_DOOR else DungeonEntranceStyle.STONE_RUINS
    }

    private fun pickSurfaceNode(
        id: String,
        gx: Int,
        gy: Int,
        biome: BiomeType,
        r1: Float,
        r2: Float
    ): ResourceNode? {
        val onSparseLattice = Math.floorMod(gx, 3) == 1 && Math.floorMod(gy, 3) == 1
        if (onSparseLattice && r1 < 0.25f) {
            return when (biome) {
                BiomeType.GREEN_PLAINS -> when {
                    r2 < 0.35f -> ResourceNode(id, gx, gy, false, ResourceNodeType.YOUNG_TREE, SurvivalItemType.WOOD)
                    r2 < 0.65f -> ResourceNode(id, gx, gy, false, ResourceNodeType.TREE, SurvivalItemType.WOOD)
                    r2 < 0.85f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.STONE)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.COAL_VEIN, SurvivalItemType.COAL)
                }
                BiomeType.DESERT -> when {
                    r2 < 0.50f -> ResourceNode(id, gx, gy, false, ResourceNodeType.CACTUS_TREE, SurvivalItemType.CACTUS_WOOD)
                    r2 < 0.82f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.STONE)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.IRON_VEIN, SurvivalItemType.IRON_ORE)
                }
                BiomeType.ENCHANTED_FOREST -> when {
                    r2 < 0.68f -> ResourceNode(id, gx, gy, false, ResourceNodeType.MAGIC_TREE, SurvivalItemType.MAGIC_WOOD)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.CRYSTAL_CLUSTER, SurvivalItemType.CRYSTAL)
                }
                BiomeType.ICE_LANDS -> when {
                    r2 < 0.52f -> ResourceNode(id, gx, gy, false, ResourceNodeType.CRYSTAL_CLUSTER, SurvivalItemType.FROST_CRYSTAL)
                    r2 < 0.85f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.ICE)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.IRON_VEIN, SurvivalItemType.IRON_ORE)
                }
                BiomeType.FIRE_LANDS -> when {
                    r2 < 0.52f -> ResourceNode(id, gx, gy, false, ResourceNodeType.OBSIDIAN_NODE, SurvivalItemType.OBSIDIAN)
                    r2 < 0.82f -> ResourceNode(id, gx, gy, false, ResourceNodeType.COAL_VEIN, SurvivalItemType.COAL)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.HEAT_MATERIAL)
                }
                BiomeType.SKY_ISLANDS -> when {
                    r2 < 0.50f -> ResourceNode(id, gx, gy, false, ResourceNodeType.CRYSTAL_CLUSTER, SurvivalItemType.SOLAR_CRYSTAL)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.YOUNG_TREE, SurvivalItemType.WOOD)
                }
                BiomeType.MUSHROOM_WASTES -> when {
                    r2 < 0.78f -> ResourceNode(id, gx, gy, false, ResourceNodeType.MUSHROOM_TREE, SurvivalItemType.MUSHROOM_WOOD)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.STONE)
                }
                BiomeType.CRYSTAL_CAVES -> when {
                    r2 < 0.62f -> ResourceNode(id, gx, gy, false, ResourceNodeType.CRYSTAL_CLUSTER, SurvivalItemType.CRYSTAL)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.IRON_VEIN, SurvivalItemType.IRON_ORE)
                }
                BiomeType.AUTUMN_FOREST -> when {
                    r2 < 0.45f -> ResourceNode(id, gx, gy, false, ResourceNodeType.TREE, SurvivalItemType.WOOD)
                    r2 < 0.75f -> ResourceNode(id, gx, gy, false, ResourceNodeType.LARGE_TREE, SurvivalItemType.WOOD)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.STONE)
                }
                BiomeType.TOXIC_SWAMPS -> when {
                    r2 < 0.58f -> ResourceNode(id, gx, gy, false, ResourceNodeType.LARGE_TREE, SurvivalItemType.WOOD)
                    r2 < 0.80f -> ResourceNode(id, gx, gy, false, ResourceNodeType.MUSHROOM_TREE, SurvivalItemType.MUSHROOM_WOOD)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.COAL_VEIN, SurvivalItemType.COAL)
                }
                BiomeType.LAVENDER_FIELDS -> when {
                    r2 < 0.65f -> ResourceNode(id, gx, gy, false, ResourceNodeType.MAGIC_TREE, SurvivalItemType.MAGIC_WOOD)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.CRYSTAL_CLUSTER, SurvivalItemType.CRYSTAL)
                }
                BiomeType.DARK_WASTES -> when {
                    r2 < 0.50f -> ResourceNode(id, gx, gy, false, ResourceNodeType.OBSIDIAN_NODE, SurvivalItemType.OBSIDIAN)
                    r2 < 0.85f -> ResourceNode(id, gx, gy, false, ResourceNodeType.COAL_VEIN, SurvivalItemType.COAL)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.IRON_VEIN, SurvivalItemType.IRON_ORE)
                }
                BiomeType.CHERRY_BLOSSOM -> when {
                    r2 < 0.72f -> ResourceNode(id, gx, gy, false, ResourceNodeType.YOUNG_TREE, SurvivalItemType.WOOD)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.STONE)
                }
                BiomeType.CORAL_REEF -> when {
                    r2 < 0.60f -> ResourceNode(id, gx, gy, false, ResourceNodeType.CRYSTAL_CLUSTER, SurvivalItemType.ENERGY_SHARD)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.SAND)
                }
                BiomeType.HONEY_HIVE -> when {
                    r2 < 0.65f -> ResourceNode(id, gx, gy, false, ResourceNodeType.TREE, SurvivalItemType.SOLAR_CRYSTAL)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.LARGE_TREE, SurvivalItemType.WOOD)
                }
            }
        }

        if (!onSparseLattice && r1 < 0.056f) {
            if (r2 < 0.22f) {
                val appleItem = when {
                    biome == BiomeType.SKY_ISLANDS && r1 < 0.015f -> SurvivalItemType.RAINBOW_APPLE
                    r1 < 0.004f -> SurvivalItemType.RAINBOW_APPLE
                    biome == BiomeType.ENCHANTED_FOREST && r1 < 0.024f -> SurvivalItemType.MAGIC_APPLE
                    r1 < 0.014f -> SurvivalItemType.MAGIC_APPLE
                    biome in setOf(BiomeType.DESERT, BiomeType.HONEY_HIVE) && r1 < 0.03f -> SurvivalItemType.GOLDEN_APPLE
                    r1 < 0.028f -> SurvivalItemType.GOLDEN_APPLE
                    else -> SurvivalItemType.RED_APPLE
                }
                return ResourceNode(id, gx, gy, false, ResourceNodeType.APPLE_DROP, appleItem)
            }
            return when (biome) {
                BiomeType.DESERT -> when {
                    r2 < 0.68f -> ResourceNode(id, gx, gy, false, ResourceNodeType.SAND_MOUND, SurvivalItemType.SAND)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.SOLAR_CRYSTAL)
                }
                BiomeType.ENCHANTED_FOREST -> when {
                    r2 < 0.58f -> ResourceNode(id, gx, gy, false, ResourceNodeType.GLOW_MUSHROOM_PICK, SurvivalItemType.GLOW_MUSHROOM)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.MAGIC_ESSENCE)
                }
                BiomeType.ICE_LANDS -> when {
                    r2 < 0.66f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ICE_SHARD, SurvivalItemType.ICE)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.FROST_CRYSTAL)
                }
                BiomeType.FIRE_LANDS -> when {
                    r2 < 0.72f -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.FIRE_CRYSTAL)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.SAND_MOUND, SurvivalItemType.HEAT_MATERIAL)
                }
                BiomeType.SKY_ISLANDS -> when {
                    r2 < 0.60f -> ResourceNode(id, gx, gy, false, ResourceNodeType.FLOWER_PATCH, SurvivalItemType.SOLAR_CRYSTAL)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.BERRY_BUSH, SurvivalItemType.FOREST_FRUIT)
                }
                BiomeType.MUSHROOM_WASTES -> when {
                    r2 < 0.50f -> ResourceNode(id, gx, gy, false, ResourceNodeType.MUSHROOM_PICK, SurvivalItemType.MUSHROOM)
                    r2 < 0.85f -> ResourceNode(id, gx, gy, false, ResourceNodeType.GLOW_MUSHROOM_PICK, SurvivalItemType.GLOW_SPORE)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.MUSHROOM_FIBER)
                }
                BiomeType.CRYSTAL_CAVES -> when {
                    r2 < 0.65f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ICE_SHARD, SurvivalItemType.CRYSTAL)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.ENERGY_SHARD)
                }
                BiomeType.AUTUMN_FOREST -> when {
                    r2 < 0.45f -> ResourceNode(id, gx, gy, false, ResourceNodeType.MUSHROOM_PICK, SurvivalItemType.MUSHROOM)
                    r2 < 0.75f -> ResourceNode(id, gx, gy, false, ResourceNodeType.CARROT_PATCH, SurvivalItemType.CARROT)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.BERRY_BUSH, SurvivalItemType.FOREST_FRUIT)
                }
                BiomeType.TOXIC_SWAMPS -> when {
                    r2 < 0.60f -> ResourceNode(id, gx, gy, false, ResourceNodeType.GLOW_MUSHROOM_PICK, SurvivalItemType.GLOW_SPORE)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.MUSHROOM_PICK, SurvivalItemType.MUSHROOM_FIBER)
                }
                BiomeType.LAVENDER_FIELDS -> when {
                    r2 < 0.65f -> ResourceNode(id, gx, gy, false, ResourceNodeType.FLOWER_PATCH, SurvivalItemType.FLOWER_DYE)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.BERRY_BUSH, SurvivalItemType.BLUEBERRY)
                }
                BiomeType.DARK_WASTES -> when {
                    r2 < 0.65f -> ResourceNode(id, gx, gy, false, ResourceNodeType.GLOW_MUSHROOM_PICK, SurvivalItemType.GLOW_MUSHROOM)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.MAGIC_ESSENCE)
                }
                BiomeType.CHERRY_BLOSSOM -> when {
                    r2 < 0.62f -> ResourceNode(id, gx, gy, false, ResourceNodeType.FLOWER_PATCH, SurvivalItemType.FLOWER_DYE)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.BERRY_BUSH, SurvivalItemType.FOREST_FRUIT)
                }
                BiomeType.CORAL_REEF -> when {
                    r2 < 0.60f -> ResourceNode(id, gx, gy, false, ResourceNodeType.SAND_MOUND, SurvivalItemType.SAND)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.ICE_SHARD, SurvivalItemType.CRYSTAL)
                }
                BiomeType.HONEY_HIVE -> when {
                    r2 < 0.55f -> ResourceNode(id, gx, gy, false, ResourceNodeType.FLOWER_PATCH, SurvivalItemType.SOLAR_CRYSTAL)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.BERRY_BUSH, SurvivalItemType.FOREST_FRUIT)
                }
                BiomeType.GREEN_PLAINS -> when {
                    r2 < 0.48f -> ResourceNode(id, gx, gy, false, ResourceNodeType.BERRY_BUSH, SurvivalItemType.BERRY)
                    r2 < 0.70f -> ResourceNode(id, gx, gy, false, ResourceNodeType.FLOWER_PATCH, SurvivalItemType.FLOWER_DYE)
                    r2 < 0.88f -> ResourceNode(id, gx, gy, false, ResourceNodeType.CARROT_PATCH, SurvivalItemType.CARROT)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.MUSHROOM_PICK, SurvivalItemType.MUSHROOM)
                }
            }
        }
        return null
    }

    fun ensureCreaturesAround(head: GridPos, isUnderground: Boolean, random: Random) {
        if (isUnderground) return
        creatures.removeAll { !it.data.tamed && hypot(it.data.x - head.x, it.data.y - head.y) > 36f }
        val nearbyCount = creatures.count { !it.data.isUnderground && hypot(it.data.x - head.x, it.data.y - head.y) <= 28f }
        if (nearbyCount >= 7) return

        for (i in 0 until (7 - nearbyCount)) {
            val angle = random.nextFloat() * 6.28318f
            val dist = 6f + random.nextFloat() * 14f
            val cx = head.x + kotlin.math.cos(angle) * dist
            val cy = head.y + kotlin.math.sin(angle) * dist
            val gx = cx.roundToInt()
            val gy = cy.roundToInt()
            if (isMovementBlocked(gx, gy, false)) continue

            val kind = creatureForBiome(surfaceBiomeAt(gx, gy), random)
            creatures.add(
                WorldCreatureWrapper(
                    com.example.survival.model.WorldCreature(
                        id = "cr_${System.nanoTime()}_$i",
                        kind = kind,
                        x = cx,
                        y = cy,
                        vx = (random.nextFloat() - 0.5f) * 1.1f,
                        vy = (random.nextFloat() - 0.5f) * 1.1f,
                        isUnderground = false
                    )
                )
            )
        }
    }

    fun creatureForBiome(biome: BiomeType, random: Random): CreatureKind = when (biome) {
        BiomeType.GREEN_PLAINS -> if (random.nextBoolean()) CreatureKind.RABBIT else CreatureKind.BIRD
        BiomeType.CHERRY_BLOSSOM, BiomeType.LAVENDER_FIELDS -> if (random.nextBoolean()) CreatureKind.BUTTERFLY else CreatureKind.RABBIT
        BiomeType.DESERT, BiomeType.FIRE_LANDS -> CreatureKind.LIZARD
        BiomeType.HONEY_HIVE -> CreatureKind.BUTTERFLY
        BiomeType.ENCHANTED_FOREST, BiomeType.DARK_WASTES -> CreatureKind.FIREFLY
        BiomeType.ICE_LANDS -> if (random.nextBoolean()) CreatureKind.PENGUIN else CreatureKind.SNOW_FOX
        BiomeType.MUSHROOM_WASTES -> CreatureKind.SHROOM_SPRITE
        BiomeType.AUTUMN_FOREST -> CreatureKind.SQUIRREL
        BiomeType.TOXIC_SWAMPS, BiomeType.CORAL_REEF -> CreatureKind.FROG
        BiomeType.CRYSTAL_CAVES -> CreatureKind.CRYSTAL_CRITTER
        BiomeType.SKY_ISLANDS -> CreatureKind.BIRD
    }

    fun ensureMerchantNearby(head: GridPos, isUnderground: Boolean, random: Random): MerchantNpc? {
        if (isUnderground) return null
        val existing = merchants.values.firstOrNull { hypot((it.gx - head.x).toFloat(), (it.gy - head.y).toFloat()) <= 26f }
        if (existing != null) return existing

        val spot = if (hypot(head.x.toFloat(), head.y.toFloat()) < 22f && "m_starter" !in merchants) {
            GridPos(11, 5)
        } else {
            null
        } ?: return null

        val biome = surfaceBiomeAt(spot.x, spot.y)
        val npc = createMerchant("m_starter", spot.x, spot.y, biome, random)
        merchants[npc.id] = npc
        return npc
    }

    fun createMerchant(id: String, gx: Int, gy: Int, biome: BiomeType, random: Random): MerchantNpc {
        val names = listOf("Путник Тихон", "Торговец Лис", "Странник Орион", "Купец Янтарь")
        val offers = listOf(
            MerchantOffer("buy_ancient_key", costCoins = 22, rewardItem = SurvivalItemType.ANCIENT_KEY, rewardCount = 1),
            MerchantOffer("buy_healing_potion", costCoins = 16, rewardItem = SurvivalItemType.HEALING_POTION, rewardCount = 1),
            MerchantOffer("buy_teleport_crystal", costCoins = 26, rewardItem = SurvivalItemType.TELEPORT_CRYSTAL, rewardCount = 1),
            MerchantOffer("buy_swiftness_boots", costCoins = 38, rewardItem = SurvivalItemType.SWIFTNESS_BOOTS, rewardCount = 1),
            MerchantOffer("buy_berry_seeds", costCoins = 6, rewardItem = SurvivalItemType.BERRY_SEEDS, rewardCount = 3),
            MerchantOffer("buy_glow_seeds", costCoins = 12, rewardItem = SurvivalItemType.GLOW_SEEDS, rewardCount = 2),
            MerchantOffer("buy_golden_apple", costCoins = 18, rewardItem = SurvivalItemType.GOLDEN_APPLE, rewardCount = 1),
            MerchantOffer("buy_explorer_amulet", costCoins = 42, rewardItem = SurvivalItemType.EXPLORER_AMULET, rewardCount = 1),
            MerchantOffer("buy_protective_amulet", costCoins = 45, rewardItem = SurvivalItemType.PROTECTIVE_AMULET, rewardCount = 1),
            MerchantOffer("sell_wood", costCoins = 0, rewardItem = SurvivalItemType.WOOD, rewardCount = 5, sellSourceItem = SurvivalItemType.WOOD, sellSourceCount = 5, sellCoinsReward = 14),
            MerchantOffer("sell_crystal", costCoins = 0, rewardItem = SurvivalItemType.CRYSTAL, rewardCount = 2, sellSourceItem = SurvivalItemType.CRYSTAL, sellSourceCount = 2, sellCoinsReward = 24)
        )
        return MerchantNpc(
            id = id,
            gx = gx,
            gy = gy,
            nameRu = names[random.nextInt(names.size)],
            biome = biome,
            offers = offers
        )
    }

    companion object {
        const val DUNGEON_SECTOR_SIZE = 72
        const val SHRINE_SECTOR_SIZE = 56
        const val CABIN_SECTOR_SIZE = 26

        const val MAP_COLOR_DUNGEON_ENTRANCE = 0xFFB37FFF.toInt()
        const val MAP_COLOR_DUNGEON_EXIT = 0xFFFFB74D.toInt()
        const val MAP_COLOR_CHEST = 0xFFFFD54F.toInt()
        const val MAP_COLOR_MERCHANT = 0xFF66D98A.toInt()
        const val MAP_COLOR_SHRINE = 0xFFA66BFF.toInt()
        const val MAP_COLOR_ENEMY = 0xFFFF5252.toInt()
        const val MAP_COLOR_PET = 0xFF64E38E.toInt()
        const val MAP_COLOR_PLAYER_STRUCT = 0xFFE6A24C.toInt()
    }
}
