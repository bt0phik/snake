package com.example.survival.engine

import androidx.compose.ui.graphics.toArgb
import com.example.model.BiomeType
import com.example.model.GridPos
import com.example.model.packPos
import com.example.model.unpackX
import com.example.model.unpackY
import com.example.survival.model.CabinFurnitureKind
import com.example.survival.model.CreatureKind
import com.example.survival.model.DungeonEntranceStyle
import com.example.survival.model.DungeonInstance
import com.example.survival.model.DungeonTileKind
import com.example.survival.model.DungeonType
import com.example.survival.model.EvolutionBranch
import com.example.survival.model.InventorySlot
import com.example.survival.model.MapExploredBounds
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
import com.example.survival.model.WalkInDungeonLayout
import com.example.world.CHUNK_SIZE
import com.example.world.ClassicStructureGenerator
import com.example.world.ClassicStructureShape
import com.example.world.WorldGenerator
import com.example.world.WorldNoise
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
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

private data class StarterDungeonSpec(
    val pos: GridPos,
    val type: DungeonType,
    val style: DungeonEntranceStyle
)

private data class StarterShrineSpec(
    val pos: GridPos,
    val branch: EvolutionBranch
)

private data class StarterRingData(
    val youngTrees: Set<Long>,
    val trees: Set<Long>,
    val largeTrees: Set<Long>,
    val rocks: Set<Long>,
    val apples: Set<Long>
)

class SurvivalWorldManager(
    var seed: Long = 20261215L,
    var worldGenVersion: Int = 2
) {
    private var surfaceGen = WorldGenerator(seed, worldGenVersion)

    private var starterDungeon1 = StarterDungeonSpec(
        GridPos(8, -6),
        DungeonType.ABANDONED_MINE,
        DungeonEntranceStyle.ABANDONED_MINE_SHAFT
    )
    private var starterDungeon2 = StarterDungeonSpec(
        GridPos(-12, 10),
        DungeonType.MUSHROOM_DUNGEON,
        DungeonEntranceStyle.MAGIC_PORTAL
    )
    private var starterShrine1 = StarterShrineSpec(GridPos(18, 14), EvolutionBranch.PHYSICAL)
    private var starterShrine2 = StarterShrineSpec(GridPos(-18, -14), EvolutionBranch.EXPLORATION)
    private var starterMerchantSpot = GridPos(11, 5)
    private var starterRing = StarterRingData(
        youngTrees = setOf(packPos(3, -3), packPos(-4, 2)),
        trees = setOf(packPos(6, -1), packPos(-6, -3), packPos(4, 5)),
        largeTrees = setOf(packPos(-8, 6)),
        rocks = setOf(packPos(3, 3), packPos(-3, -4)),
        apples = setOf(packPos(2, 1), packPos(-2, -1), packPos(5, 2))
    )

    init {
        recomputeStarterLandmarks()
    }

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
    val unlockedDungeonIds = HashSet<String>(16)

    class WorldCreatureWrapper(
        var data: com.example.survival.model.WorldCreature
    )

    private class ChunkSurfaceData(
        val dominantBiomes: Array<BiomeType>,
        val tileBiomes: Array<BiomeType>,
        val tileArgbs: IntArray
    )

    private val terrainLock = Any()

    private val chunkSurfaceCache = object : LinkedHashMap<Long, ChunkSurfaceData>(200, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, ChunkSurfaceData>?): Boolean {
            return size > 240
        }
    }

    private val chunkNodeCache = object : LinkedHashMap<String, List<ResourceNode>>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<ResourceNode>>?): Boolean {
            return size > 140
        }
    }

    private val cabinSectorCache = object : LinkedHashMap<Long, SurfaceCabinLayout?>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, SurfaceCabinLayout?>?): Boolean {
            return size > 200
        }
    }

    private val walkInDungeonCache = object : LinkedHashMap<Long, WalkInDungeonLayout?>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, WalkInDungeonLayout?>?): Boolean {
            return size > 96
        }
    }

    val walkInDungeonDoorStates = HashMap<String, Float>(16)
    val enteredWalkInDungeonIds = HashSet<String>(16)
    val defeatedWalkInEnemies = HashMap<String, MutableSet<String>>(16)
    val defeatedWalkInBossIds = HashSet<String>(16)
    val usedWalkInFountainIds = HashSet<String>(16)
    val activatedWalkInMechanismIds = HashSet<String>(32)
    val openedWalkInGateDungeonIds = HashSet<String>(16)
    val quenchedWalkInDungeonIds = HashSet<String>(16)

    var lastInteractiveMapStride: Int = 1
        private set
    private var surfaceMinGx = Int.MAX_VALUE
    private var surfaceMaxGx = Int.MIN_VALUE
    private var surfaceMinGy = Int.MAX_VALUE
    private var surfaceMaxGy = Int.MIN_VALUE
    private var hasSurfaceBounds = false

    fun reset(newSeed: Long, newWorldGenVersion: Int = 2) {
        synchronized(terrainLock) {
            seed = newSeed
            worldGenVersion = newWorldGenVersion
            surfaceGen = WorldGenerator(newSeed, newWorldGenVersion)
            recomputeStarterLandmarks()
            nodeOverrides.clear()
            dynamicNodes.clear()
            floorStructures.clear()
            structures.clear()
            doorOpenStates.clear()
            chestInventories.clear()
            exploredSurface.clear()
            exploredUnderground.clear()
            surfaceMinGx = Int.MAX_VALUE
            surfaceMaxGx = Int.MIN_VALUE
            surfaceMinGy = Int.MAX_VALUE
            surfaceMaxGy = Int.MIN_VALUE
            hasSurfaceBounds = false
            lastInteractiveMapStride = 1
            mapPins.clear()
            creatures.clear()
            merchants.clear()
            dungeons.clear()
            savedDungeonSummaries.clear()
            unlockedDungeonIds.clear()
            chunkSurfaceCache.clear()
            chunkNodeCache.clear()
            cabinSectorCache.clear()
            walkInDungeonCache.clear()
            walkInDungeonDoorStates.clear()
            enteredWalkInDungeonIds.clear()
            defeatedWalkInEnemies.clear()
            defeatedWalkInBossIds.clear()
            usedWalkInFountainIds.clear()
            activatedWalkInMechanismIds.clear()
            openedWalkInGateDungeonIds.clear()
            quenchedWalkInDungeonIds.clear()
        }
    }

    private fun seedMix(salt: Long): Long {
        var z = seed xor salt
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110700685L
        return z xor (z ushr 31)
    }

    private fun posMod(v: Long, m: Int): Int {
        val r = (v % m.toLong()).toInt()
        return if (r < 0) r + m else r
    }

    private fun recomputeStarterLandmarks() {
        if (worldGenVersion < 2) {
            starterDungeon1 = StarterDungeonSpec(
                GridPos(8, -6),
                DungeonType.ABANDONED_MINE,
                DungeonEntranceStyle.ABANDONED_MINE_SHAFT
            )
            starterDungeon2 = StarterDungeonSpec(
                GridPos(-12, 10),
                DungeonType.MUSHROOM_DUNGEON,
                DungeonEntranceStyle.MAGIC_PORTAL
            )
            starterShrine1 = StarterShrineSpec(GridPos(18, 14), EvolutionBranch.PHYSICAL)
            starterShrine2 = StarterShrineSpec(GridPos(-18, -14), EvolutionBranch.EXPLORATION)
            starterMerchantSpot = GridPos(11, 5)
            starterRing = StarterRingData(
                youngTrees = setOf(packPos(3, -3), packPos(-4, 2)),
                trees = setOf(packPos(6, -1), packPos(-6, -3), packPos(4, 5)),
                largeTrees = setOf(packPos(-8, 6)),
                rocks = setOf(packPos(3, 3), packPos(-3, -4)),
                apples = setOf(packPos(2, 1), packPos(-2, -1), packPos(5, 2))
            )
            return
        }

        fun keepSpawnClear(p: GridPos): GridPos =
            if (abs(p.x) <= 21 && p.y in -2..32) GridPos(if (p.x >= 0) 24 else -24, p.y) else p

        val baseAngle = posMod(seedMix(101L), 360) * (PI / 180.0)
        val dist1 = 22.0 + posMod(seedMix(103L), 6)
        val d1Pos = keepSpawnClear(
            GridPos(
                (cos(baseAngle) * dist1).roundToInt(),
                (sin(baseAngle) * dist1).roundToInt()
            )
        )
        val d1Types = DungeonType.entries
        val d1Type = d1Types[posMod(seedMix(107L), d1Types.size)]
        starterDungeon1 = StarterDungeonSpec(d1Pos, d1Type, styleForDungeon(d1Type, posMod(seedMix(109L), 997)))

        val angle2 = baseAngle + (135.0 + posMod(seedMix(113L), 90)) * (PI / 180.0)
        val dist2 = 28.0 + posMod(seedMix(127L), 6)
        val d2Pos = keepSpawnClear(
            GridPos(
                (cos(angle2) * dist2).roundToInt(),
                (sin(angle2) * dist2).roundToInt()
            )
        )
        val remTypes = d1Types.filter { it != d1Type }
        val d2Type = remTypes[posMod(seedMix(131L), remTypes.size)]
        starterDungeon2 = StarterDungeonSpec(d2Pos, d2Type, styleForDungeon(d2Type, posMod(seedMix(137L), 997)))

        val shAngle1 = baseAngle + (70.0 + posMod(seedMix(149L), 35)) * (PI / 180.0)
        val shDist1 = 17.0 + posMod(seedMix(151L), 7)
        val sh1Pos = GridPos(
            (cos(shAngle1) * shDist1).roundToInt(),
            (sin(shAngle1) * shDist1).roundToInt()
        )
        val branches = EvolutionBranch.entries
        val sh1Branch = branches[posMod(seedMix(157L), branches.size)]
        starterShrine1 = StarterShrineSpec(sh1Pos, sh1Branch)

        val shAngle2 = shAngle1 + PI + (posMod(seedMix(163L), 30) - 15) * (PI / 180.0)
        val shDist2 = 18.0 + posMod(seedMix(167L), 7)
        val sh2Pos = GridPos(
            (cos(shAngle2) * shDist2).roundToInt(),
            (sin(shAngle2) * shDist2).roundToInt()
        )
        val remBranches = branches.filter { it != sh1Branch }
        val sh2Branch = remBranches[posMod(seedMix(173L), remBranches.size)]
        starterShrine2 = StarterShrineSpec(sh2Pos, sh2Branch)

        val merchAngle = baseAngle + (35.0 + posMod(seedMix(179L), 30)) * (PI / 180.0)
        val merchDist = 10.0 + posMod(seedMix(181L), 4)
        starterMerchantSpot = GridPos(
            (cos(merchAngle) * merchDist).roundToInt(),
            (sin(merchAngle) * merchDist).roundToInt()
        )

        val used = HashSet<Long>(16)
        fun avoidSpot(p: GridPos): Boolean {
            if (hypot((p.x - d1Pos.x).toFloat(), (p.y - d1Pos.y).toFloat()) <= 2.6f) return true
            if (hypot((p.x - d2Pos.x).toFloat(), (p.y - d2Pos.y).toFloat()) <= 2.6f) return true
            if (hypot((p.x - sh1Pos.x).toFloat(), (p.y - sh1Pos.y).toFloat()) <= 1.6f) return true
            if (hypot((p.x - sh2Pos.x).toFloat(), (p.y - sh2Pos.y).toFloat()) <= 1.6f) return true
            if (p == starterMerchantSpot) return true
            return !used.add(packPos(p.x, p.y))
        }
        fun pickRingSpots(count: Int, minR: Float, maxR: Float, saltBase: Long): Set<Long> {
            val out = LinkedHashSet<Long>(count)
            var attempt = 0
            while (out.size < count && attempt < 64) {
                val m1 = seedMix(saltBase + attempt * 31L)
                val m2 = seedMix(saltBase + attempt * 73L + 7L)
                val ang = (posMod(m1, 3600) / 3600.0) * 2.0 * PI
                val r = minR + (posMod(m2, 1000) / 1000.0f) * (maxR - minR)
                val p = GridPos((cos(ang) * r).roundToInt(), (sin(ang) * r).roundToInt())
                if (hypot(p.x.toFloat(), p.y.toFloat()) >= 2.2f && !avoidSpot(p)) {
                    out.add(packPos(p.x, p.y))
                }
                attempt++
            }
            return out
        }

        starterRing = StarterRingData(
            youngTrees = pickRingSpots(2, 3.3f, 5.8f, 301L),
            trees = pickRingSpots(3, 4.8f, 8.2f, 317L),
            largeTrees = pickRingSpots(1, 7.5f, 10.5f, 337L),
            rocks = pickRingSpots(2, 3.6f, 6.6f, 353L),
            apples = pickRingSpots(3, 2.3f, 5.4f, 373L)
        )
    }

    fun layerPrefix(isUnderground: Boolean): String = if (isUnderground) "ug" else "sf"

    fun keyAt(isUnderground: Boolean, gx: Int, gy: Int, dungeonId: String? = null): String {
        return if (isUnderground && dungeonId != null) "$dungeonId:$gx:$gy" else "${layerPrefix(isUnderground)}:$gx:$gy"
    }

    private fun getChunkSurfaceData(cx: Int, cy: Int): ChunkSurfaceData {
        val key = packPos(cx, cy)
        synchronized(terrainLock) {
            chunkSurfaceCache[key]?.let { return it }
        }
        val gen = surfaceGen
        val baseX = cx * CHUNK_SIZE
        val baseY = cy * CHUNK_SIZE
        val dom = Array(CHUNK_SIZE * CHUNK_SIZE) { BiomeType.GREEN_PLAINS }
        val tiles = Array(CHUNK_SIZE * CHUNK_SIZE) { BiomeType.GREEN_PLAINS }
        val argbs = IntArray(CHUNK_SIZE * CHUNK_SIZE)
        var idx = 0
        for (ly in 0 until CHUNK_SIZE) {
            val gy = baseY + ly
            for (lx in 0 until CHUNK_SIZE) {
                val gx = baseX + lx
                val eval = gen.evaluateBiomeAndColors(gx, gy)
                dom[idx] = eval.dominantBiome
                tiles[idx] = eval.tileBiome
                argbs[idx] = if (((gx + gy) and 1) == 0) eval.lightArgb else eval.darkArgb
                idx++
            }
        }
        val built = ChunkSurfaceData(dom, tiles, argbs)
        synchronized(terrainLock) {
            chunkSurfaceCache[key] = built
        }
        return built
    }

    fun surfaceBiomeAt(gx: Int, gy: Int): BiomeType {
        val cx = Math.floorDiv(gx, CHUNK_SIZE)
        val cy = Math.floorDiv(gy, CHUNK_SIZE)
        val lx = Math.floorMod(gx, CHUNK_SIZE)
        val ly = Math.floorMod(gy, CHUNK_SIZE)
        return getChunkSurfaceData(cx, cy).dominantBiomes[ly * CHUNK_SIZE + lx]
    }

    fun surfaceTileBiomeAt(gx: Int, gy: Int): BiomeType {
        val cx = Math.floorDiv(gx, CHUNK_SIZE)
        val cy = Math.floorDiv(gy, CHUNK_SIZE)
        val lx = Math.floorMod(gx, CHUNK_SIZE)
        val ly = Math.floorMod(gy, CHUNK_SIZE)
        return getChunkSurfaceData(cx, cy).tileBiomes[ly * CHUNK_SIZE + lx]
    }

    fun surfaceTileArgb(gx: Int, gy: Int): Int {
        val cx = Math.floorDiv(gx, CHUNK_SIZE)
        val cy = Math.floorDiv(gy, CHUNK_SIZE)
        val lx = Math.floorMod(gx, CHUNK_SIZE)
        val ly = Math.floorMod(gy, CHUNK_SIZE)
        return getChunkSurfaceData(cx, cy).tileArgbs[ly * CHUNK_SIZE + lx]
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

    fun hasFloorAt(gx: Int, gy: Int, isUnderground: Boolean, dungeonId: String? = null): Boolean {
        return getFloorAt(gx, gy, isUnderground, dungeonId) != null
    }

    fun isFloorCoveredArea(
        gx: Int,
        gy: Int,
        sizeTiles: Int = 1,
        isUnderground: Boolean = false,
        dungeonId: String? = null,
        sizeH: Int = sizeTiles
    ): Boolean {
        for (dy in 0 until sizeH.coerceAtLeast(1)) {
            for (dx in 0 until sizeTiles.coerceAtLeast(1)) {
                if (hasFloorAt(gx + dx, gy + dy, isUnderground, dungeonId)) return true
            }
        }
        return false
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

    fun recomputeSurfaceBoundsFromSet() {
        if (exploredSurface.isEmpty()) {
            surfaceMinGx = Int.MAX_VALUE
            surfaceMaxGx = Int.MIN_VALUE
            surfaceMinGy = Int.MAX_VALUE
            surfaceMaxGy = Int.MIN_VALUE
            hasSurfaceBounds = false
            return
        }
        var minX = Int.MAX_VALUE
        var maxX = Int.MIN_VALUE
        var minY = Int.MAX_VALUE
        var maxY = Int.MIN_VALUE
        for (packed in exploredSurface) {
            val gx = unpackX(packed) * 2
            val gy = unpackY(packed) * 2
            if (gx < minX) minX = gx
            if (gx + 1 > maxX) maxX = gx + 1
            if (gy < minY) minY = gy
            if (gy + 1 > maxY) maxY = gy + 1
        }
        surfaceMinGx = minX
        surfaceMaxGx = maxX
        surfaceMinGy = minY
        surfaceMaxGy = maxY
        hasSurfaceBounds = true
    }

    fun markExploredAround(gx: Int, gy: Int, radiusTiles: Int, isUnderground: Boolean) {
        val targetSet = if (isUnderground) exploredUnderground else exploredSurface
        if (targetSet.size > 1_000_000) return
        val rSq = radiusTiles * radiusTiles
        for (dy in -radiusTiles..radiusTiles) {
            for (dx in -radiusTiles..radiusTiles) {
                if (dx * dx + dy * dy <= rSq) {
                    val bx = Math.floorDiv(gx + dx, 2)
                    val by = Math.floorDiv(gy + dy, 2)
                    if (targetSet.add(packPos(bx, by)) && !isUnderground) {
                        val bGx = bx * 2
                        val bGy = by * 2
                        if (!hasSurfaceBounds) {
                            surfaceMinGx = bGx
                            surfaceMaxGx = bGx + 1
                            surfaceMinGy = bGy
                            surfaceMaxGy = bGy + 1
                            hasSurfaceBounds = true
                        } else {
                            if (bGx < surfaceMinGx) surfaceMinGx = bGx
                            if (bGx + 1 > surfaceMaxGx) surfaceMaxGx = bGx + 1
                            if (bGy < surfaceMinGy) surfaceMinGy = bGy
                            if (bGy + 1 > surfaceMaxGy) surfaceMaxGy = bGy + 1
                        }
                    }
                }
            }
        }
    }

    fun isExplored(gx: Int, gy: Int, isUnderground: Boolean): Boolean {
        val set = if (isUnderground) exploredUnderground else exploredSurface
        return packPos(Math.floorDiv(gx, 2), Math.floorDiv(gy, 2)) in set
    }

    fun computeExploredBounds(
        isUnderground: Boolean,
        activeDungeon: DungeonInstance?,
        fallbackX: Int,
        fallbackY: Int
    ): MapExploredBounds {
        if (isUnderground && activeDungeon != null) {
            return MapExploredBounds(0, activeDungeon.width, 0, activeDungeon.height)
        }
        if (exploredSurface.isEmpty()) {
            return MapExploredBounds(fallbackX - 24, fallbackX + 24, fallbackY - 24, fallbackY + 24)
        }
        if (!hasSurfaceBounds) {
            recomputeSurfaceBoundsFromSet()
        }
        return if (hasSurfaceBounds) {
            MapExploredBounds(surfaceMinGx, surfaceMaxGx, surfaceMinGy, surfaceMaxGy)
        } else {
            MapExploredBounds(fallbackX - 24, fallbackX + 24, fallbackY - 24, fallbackY + 24)
        }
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
                } else {
                    val cabin = getSurfaceCabinForTile(gx, gy)
                    if (cabin != null) {
                        val c = if (GridPos(gx, gy) in cabin.wallPositions) {
                            cabin.wallColorArgb
                        } else {
                            cabin.floorColorArgb
                        }
                        pts.add(SurvivalMinimapPoint(dx, dy, c, 1))
                    } else {
                        val wDun = getWalkInDungeonForTile(gx, gy)
                        if (wDun != null) {
                            val p = GridPos(gx, gy)
                            val c = if (p in wDun.wallPositions || p in wDun.guardianPillars) {
                                0xFF4E3D66.toInt()
                            } else {
                                wDun.dungeonType.floorLight.toArgb()
                            }
                            pts.add(SurvivalMinimapPoint(dx, dy, c, 1))
                        } else {
                            pts.add(SurvivalMinimapPoint(dx, dy, surfaceTileArgb(gx, gy), 0))
                        }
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
            lastInteractiveMapStride = 1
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

        if (exploredSurface.isEmpty()) {
            lastInteractiveMapStride = 1
            activePins.filter { !it.isUnderground }.forEach { pin ->
                result.add(MapSnapshotTile(pin.gx, pin.gy, pin.colorArgb, 6))
            }
            return result
        }

        var minGx = Int.MAX_VALUE
        var maxGx = Int.MIN_VALUE
        var minGy = Int.MAX_VALUE
        var maxGy = Int.MIN_VALUE
        val exploredChunks = HashSet<Long>(512)
        val stride = if (exploredSurface.size > 11_000) {
            ((exploredSurface.size / 8_500) + 1).coerceAtLeast(2)
        } else {
            1
        }
        lastInteractiveMapStride = stride
        val emittedTerrainBuckets = if (stride > 1) HashSet<Long>(exploredSurface.size / stride + 64) else null
        for (packed in exploredSurface) {
            val bx = unpackX(packed)
            val by = unpackY(packed)
            val gx = bx * 2
            val gy = by * 2
            if (gx < minGx) minGx = gx
            if (gx + 1 > maxGx) maxGx = gx + 1
            if (gy < minGy) minGy = gy
            if (gy + 1 > maxGy) maxGy = gy + 1
            exploredChunks.add(packPos(Math.floorDiv(gx, CHUNK_SIZE), Math.floorDiv(gy, CHUNK_SIZE)))
            if (stride == 1) {
                result.add(MapSnapshotTile(gx, gy, surfaceTileArgb(gx, gy), 0))
            } else {
                val coarseX = Math.floorDiv(bx, stride)
                val coarseY = Math.floorDiv(by, stride)
                if (emittedTerrainBuckets!!.add(packPos(coarseX, coarseY))) {
                    val snapGx = coarseX * stride * 2
                    val snapGy = coarseY * stride * 2
                    result.add(MapSnapshotTile(snapGx, snapGy, surfaceTileArgb(snapGx, snapGy), 0))
                }
            }
        }
        surfaceMinGx = minGx
        surfaceMaxGx = maxGx
        surfaceMinGy = minGy
        surfaceMaxGy = maxGy
        hasSurfaceBounds = true

        val cabins = getVisibleCabinsInArea(minGx, maxGx, minGy, maxGy)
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
        val mapDungeons = getVisibleWalkInDungeonsInArea(minGx, maxGx, minGy, maxGy)
        for (dun in mapDungeons) {
            val floorCol = dun.dungeonType.floorLight.toArgb()
            dun.floorPositions.forEach { p ->
                if (isExplored(p.x, p.y, false)) {
                    result.add(MapSnapshotTile(p.x, p.y, floorCol, 1))
                }
            }
            dun.wallPositions.forEach { p ->
                if (isExplored(p.x, p.y, false)) {
                    result.add(MapSnapshotTile(p.x, p.y, 0xFF4E3D66.toInt(), 1))
                }
            }
        }

        for ((_, st) in floorStructures) {
            if (!st.isUnderground && isExplored(st.gx, st.gy, false)) {
                result.add(MapSnapshotTile(st.gx, st.gy, 0xFFC29263.toInt(), 1))
            }
        }
        for ((_, st) in structures) {
            if (!st.isUnderground && isExplored(st.gx, st.gy, false)) {
                val c = if (st.type == SurvivalItemType.CHEST || st.type == SurvivalItemType.IMPROVED_CHEST) MAP_COLOR_CHEST else MAP_COLOR_PLAYER_STRUCT
                result.add(MapSnapshotTile(st.gx, st.gy, c, 1))
            }
        }

        // Scan ALL explored chunks for entrances, shrines, and unlooted surface chests without bounding-box cap
        val emittedNodes = HashSet<String>(128)
        for (chunkKey in exploredChunks) {
            val cx = unpackX(chunkKey)
            val cy = unpackY(chunkKey)
            for (baseNode in getBaseSurfaceChunkNodes(cx, cy)) {
                val n = nodeOverrides[baseNode.id] ?: baseNode
                if (n.type != ResourceNodeType.UNDERGROUND_ENTRANCE &&
                    n.type != ResourceNodeType.EVOLUTION_SHRINE &&
                    !(n.type.chestTier != null && !n.looted)
                ) continue
                if (!isExplored(n.gx, n.gy, false) || !emittedNodes.add(n.id)) continue
                when {
                    n.type == ResourceNodeType.UNDERGROUND_ENTRANCE ->
                        result.add(MapSnapshotTile(n.gx, n.gy, MAP_COLOR_DUNGEON_ENTRANCE, 2))
                    n.type == ResourceNodeType.EVOLUTION_SHRINE ->
                        result.add(MapSnapshotTile(n.gx, n.gy, (n.evolutionBranch?.color?.toArgb() ?: MAP_COLOR_SHRINE), 5))
                    n.type.chestTier != null && !n.looted ->
                        result.add(MapSnapshotTile(n.gx, n.gy, MAP_COLOR_CHEST, 3))
                }
            }
        }
        for ((k, dn) in dynamicNodes) {
            if (dn.isUnderground) continue
            val n = nodeOverrides[k] ?: dn
            if (n.looted || !isExplored(n.gx, n.gy, false) || !emittedNodes.add(n.id)) continue
            when {
                n.type == ResourceNodeType.METEORITE -> {
                    for (dy in 0 until n.sizeTiles) {
                        for (dx in 0 until n.sizeTiles) {
                            result.add(MapSnapshotTile(n.gx + dx, n.gy + dy, 0xFFFF6D3B.toInt(), 1))
                        }
                    }
                }
                n.type.chestTier != null ->
                    result.add(MapSnapshotTile(n.gx, n.gy, MAP_COLOR_CHEST, 3))
            }
        }

        merchants.values.forEach { m ->
            if (isExplored(m.gx, m.gy, false)) {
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
        val sectorMix = if (worldGenVersion >= 2) seedMix(503L) else seed * 17L
        val h = abs((sx * 83492791L xor sy * 2971215073L xor sectorMix).toInt())
        val cx = sx * DUNGEON_SECTOR_SIZE + 14 + (h % 44)
        val cy = sy * DUNGEON_SECTOR_SIZE + 14 + ((h / 47) % 44)
        if (hypot(cx.toFloat(), cy.toFloat()) < 54f) return null
        // Check against starter dungeons
        if (hypot((cx - starterDungeon1.pos.x).toFloat(), (cy - starterDungeon1.pos.y).toFloat()) < 56f) return null
        if (hypot((cx - starterDungeon2.pos.x).toFloat(), (cy - starterDungeon2.pos.y).toFloat()) < 56f) return null

        val biome = surfaceGen.evaluateBiomeAndColors(cx, cy).tileBiome
        val chancePercent = when (biome) {
            BiomeType.DARK_WASTES, BiomeType.FIRE_LANDS, BiomeType.CRYSTAL_CAVES -> 84
            BiomeType.MUSHROOM_WASTES, BiomeType.DESERT, BiomeType.ICE_LANDS, BiomeType.SULFUR_SPRINGS -> 80
            BiomeType.ENCHANTED_FOREST, BiomeType.TOXIC_SWAMPS, BiomeType.AUTUMN_FOREST, BiomeType.BAMBOO_GROVE -> 76
            BiomeType.CHERRY_BLOSSOM, BiomeType.CORAL_REEF, BiomeType.HONEY_HIVE, BiomeType.LAVENDER_FIELDS -> 74
            BiomeType.SKY_ISLANDS, BiomeType.GREEN_PLAINS -> 72
        }
        if ((h / 13) % 100 >= chancePercent) return null
        return GridPos(cx, cy)
    }

    fun getDungeonEntranceAt(gx: Int, gy: Int): ResourceNode? {
        if (gx == starterDungeon1.pos.x && gy == starterDungeon1.pos.y) {
            return ResourceNode(
                keyAt(false, gx, gy), gx, gy, false,
                ResourceNodeType.UNDERGROUND_ENTRANCE,
                dungeonType = starterDungeon1.type,
                entranceStyle = starterDungeon1.style
            )
        }
        if (gx == starterDungeon2.pos.x && gy == starterDungeon2.pos.y) {
            return ResourceNode(
                keyAt(false, gx, gy), gx, gy, false,
                ResourceNodeType.UNDERGROUND_ENTRANCE,
                dungeonType = starterDungeon2.type,
                entranceStyle = starterDungeon2.style
            )
        }
        val sx = Math.floorDiv(gx, DUNGEON_SECTOR_SIZE)
        val sy = Math.floorDiv(gy, DUNGEON_SECTOR_SIZE)
        val cand = dungeonCandidatePosInSector(sx, sy) ?: return null
        if (cand.x != gx || cand.y != gy) return null

        // Enforce strict minimum spacing of 56 tiles between neighboring giant sector dungeons
        val myPriority = WorldNoise.hashFloat01(sx, sy, seed + 5511L)
        for (ny in (sy - 1)..(sy + 1)) {
            for (nx in (sx - 1)..(sx + 1)) {
                if (nx == sx && ny == sy) continue
                val other = dungeonCandidatePosInSector(nx, ny) ?: continue
                if (hypot((other.x - cand.x).toFloat(), (other.y - cand.y).toFloat()) < 56f) {
                    val otherPriority = WorldNoise.hashFloat01(nx, ny, seed + 5511L)
                    if (otherPriority < myPriority) return null
                }
            }
        }

        val biome = surfaceGen.evaluateBiomeAndColors(gx, gy).tileBiome
        val dHash = abs((gx * 31 + gy * 17) xor seedMix(607L).toInt())
        val dType = biomeMatchedDungeon(biome, dHash)
        val eStyle = styleForDungeon(dType, dHash)
        return ResourceNode(
            keyAt(false, gx, gy), gx, gy, false,
            ResourceNodeType.UNDERGROUND_ENTRANCE,
            dungeonType = dType,
            entranceStyle = eStyle
        )
    }

    /**
     * Returns verified dungeon entrance centers whose large multi-room walk-in footprint
     * can intersect the given world tile bounding box.
     */
    fun getNearbyDungeonCenters(minGx: Int, maxGx: Int, minGy: Int, maxGy: Int): List<GridPos> {
        val result = ArrayList<GridPos>(2)
        val qMinX = minGx - 20
        val qMaxX = maxGx + 20
        val qMinY = minGy - 4
        val qMaxY = maxGy + 32
        fun check(gx: Int, gy: Int) {
            if (gx in qMinX..qMaxX && gy in qMinY..qMaxY && getDungeonEntranceAt(gx, gy) != null) {
                if (result.none { it.x == gx && it.y == gy }) {
                    result.add(GridPos(gx, gy))
                }
            }
        }
        check(starterDungeon1.pos.x, starterDungeon1.pos.y)
        check(starterDungeon2.pos.x, starterDungeon2.pos.y)
        val minDsx = Math.floorDiv(qMinX, DUNGEON_SECTOR_SIZE)
        val maxDsx = Math.floorDiv(qMaxX, DUNGEON_SECTOR_SIZE)
        val minDsy = Math.floorDiv(qMinY, DUNGEON_SECTOR_SIZE)
        val maxDsy = Math.floorDiv(qMaxY, DUNGEON_SECTOR_SIZE)
        for (dsy in minDsy..maxDsy) {
            for (dsx in minDsx..maxDsx) {
                val cand = dungeonCandidatePosInSector(dsx, dsy) ?: continue
                check(cand.x, cand.y)
            }
        }
        return result
    }

    fun getWalkInDungeonByAnchor(anchorGx: Int, anchorGy: Int): WalkInDungeonLayout? {
        val key = packPos(anchorGx, anchorGy)
        synchronized(terrainLock) {
            if (walkInDungeonCache.containsKey(key)) return walkInDungeonCache[key]
        }
        val entrance = getDungeonEntranceAt(anchorGx, anchorGy) ?: run {
            synchronized(terrainLock) { walkInDungeonCache[key] = null }
            return null
        }
        val biome = surfaceGen.evaluateBiomeAndColors(anchorGx, anchorGy).tileBiome
        val dType = entrance.dungeonType ?: DungeonType.ABANDONED_MINE
        var hash = abs((anchorGx * 73856093L xor anchorGy * 19349663L xor seedMix(809L)).toInt())
        // If anchor sits very close to world origin (0,0), pick compact-north variant so spawn stays clear
        if (abs(anchorGx) <= 8 && anchorGy in 0..11 && (hash % WalkInDungeonGenerator.VARIANT_COUNT) !in listOf(0, 3)) {
            hash = (hash / WalkInDungeonGenerator.VARIANT_COUNT) * WalkInDungeonGenerator.VARIANT_COUNT
        }
        val layout = WalkInDungeonGenerator.generate(
            id = entrance.id,
            anchorGx = anchorGx,
            anchorGy = anchorGy,
            biome = biome,
            dungeonType = dType,
            seedHash = hash
        )
        synchronized(terrainLock) { walkInDungeonCache[key] = layout }
        return layout
    }

    fun getVisibleWalkInDungeonsInArea(minGx: Int, maxGx: Int, minGy: Int, maxGy: Int): List<WalkInDungeonLayout> {
        val centers = getNearbyDungeonCenters(minGx, maxGx, minGy, maxGy)
        if (centers.isEmpty()) return emptyList()
        val out = ArrayList<WalkInDungeonLayout>(centers.size)
        for (c in centers) {
            val layout = getWalkInDungeonByAnchor(c.x, c.y) ?: continue
            if (layout.maxX >= minGx && layout.minX <= maxGx && (layout.maxY + 2) >= minGy && layout.minY <= maxGy) {
                out.add(layout)
            }
        }
        return out
    }

    fun getWalkInDungeonForTile(gx: Int, gy: Int): WalkInDungeonLayout? {
        val p = GridPos(gx, gy)
        val centers = getNearbyDungeonCenters(gx, gx, gy, gy)
        for (c in centers) {
            val layout = getWalkInDungeonByAnchor(c.x, c.y) ?: continue
            if (p in layout.wallPositions || p in layout.floorPositions || p in layout.guardianPillars || p in layout.gatePositions) {
                return layout
            }
        }
        return null
    }

    fun isWalkInDungeonUnlocked(dungeonId: String): Boolean =
        dungeonId in unlockedDungeonIds ||
            dungeonId in dungeons ||
            dungeonId in savedDungeonSummaries

    fun isDungeonDoorSolid(layout: WalkInDungeonLayout): Boolean {
        if (!isWalkInDungeonUnlocked(layout.id)) return true
        val open = walkInDungeonDoorStates[layout.id] ?: 0f
        return open < 0.55f
    }

    fun isDungeonStructureWallAt(gx: Int, gy: Int): Boolean {
        val p = GridPos(gx, gy)
        val layout = getWalkInDungeonForTile(gx, gy) ?: return false
        if (p in layout.wallPositions) return true
        if (p in layout.guardianPillars) return true
        if (p in layout.gatePositions && layout.id !in openedWalkInGateDungeonIds) return true
        if (p == layout.doorwayPos && isDungeonDoorSolid(layout)) return true
        return false
    }

    // ---- Evolution Shrines (Special World Locations for Snake Evolution) ----

    private fun shrineCandidateInSector(sx: Int, sy: Int): Pair<GridPos, EvolutionBranch>? {
        if (sx == 0 && sy == 0) return null
        val sectorMix = if (worldGenVersion >= 2) seedMix(709L) else seed * 29L
        val h = abs((sx * 49979687L xor sy * 67867967L xor sectorMix).toInt())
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
        if (hypot((gx - starterDungeon1.pos.x).toFloat(), (gy - starterDungeon1.pos.y).toFloat()) < 12f) return null
        if (hypot((gx - starterDungeon2.pos.x).toFloat(), (gy - starterDungeon2.pos.y).toFloat()) < 12f) return null

        val biome = surfaceGen.evaluateBiomeAndColors(gx, gy).tileBiome
        val branch = branchForBiome(biome, h)
        return GridPos(gx, gy) to branch
    }

    private fun getEvolutionShrineAt(gx: Int, gy: Int): ResourceNode? {
        if (gx == starterShrine1.pos.x && gy == starterShrine1.pos.y) {
            return ResourceNode(
                keyAt(false, gx, gy), gx, gy, false,
                ResourceNodeType.EVOLUTION_SHRINE,
                evolutionBranch = starterShrine1.branch
            )
        }
        if (gx == starterShrine2.pos.x && gy == starterShrine2.pos.y) {
            return ResourceNode(
                keyAt(false, gx, gy), gx, gy, false,
                ResourceNodeType.EVOLUTION_SHRINE,
                evolutionBranch = starterShrine2.branch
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
        BiomeType.DESERT, BiomeType.FIRE_LANDS, BiomeType.DARK_WASTES, BiomeType.SULFUR_SPRINGS -> EvolutionBranch.PHYSICAL
        BiomeType.GREEN_PLAINS -> if (hash % 2 == 0) EvolutionBranch.PHYSICAL else EvolutionBranch.BODY
        BiomeType.AUTUMN_FOREST, BiomeType.TOXIC_SWAMPS, BiomeType.MUSHROOM_WASTES, BiomeType.HONEY_HIVE -> EvolutionBranch.BODY
        BiomeType.ENCHANTED_FOREST, BiomeType.CRYSTAL_CAVES, BiomeType.LAVENDER_FIELDS, BiomeType.CHERRY_BLOSSOM -> EvolutionBranch.MAGIC
        BiomeType.ICE_LANDS, BiomeType.SKY_ISLANDS, BiomeType.CORAL_REEF, BiomeType.BAMBOO_GROVE -> EvolutionBranch.EXPLORATION
    }

    // ---- Terraria-Style Multi-Shape Biome Houses ----

    private fun cabinSectorAnchor(sx: Int, sy: Int): GridPos {
        val baseX = sx * CABIN_SECTOR_SIZE
        val baseY = sy * CABIN_SECTOR_SIZE
        if (worldGenVersion < 2) return GridPos(baseX, baseY)
        val h = abs((sx * 92821L xor sy * 68917L xor seedMix(809L)).toInt())
        val ox = (h % 21) - 10
        val oy = ((h / 23) % 21) - 10
        return GridPos(baseX + ox, baseY + oy)
    }

    private fun cabinSectorKey(ax: Int, ay: Int): Long = packPos(ax, ay)

    fun getSurfaceCabinByAnchor(anchorGx: Int, anchorGy: Int): SurfaceCabinLayout? {
        val key = cabinSectorKey(anchorGx, anchorGy)
        synchronized(terrainLock) {
            if (cabinSectorCache.containsKey(key)) return cabinSectorCache[key]
        }

        if (abs(anchorGx) < 18 && abs(anchorGy) < 18) {
            synchronized(terrainLock) { cabinSectorCache[key] = null }
            return null
        }

        // Never overlap starter dungeons or evolution shrines (rectangular clearance matching real north-extending dungeon footprint)
        fun overlapsDungeonFootprint(dunPos: GridPos, pad: Int): Boolean =
            anchorGx in (dunPos.x - 18 - pad)..(dunPos.x + 18 + pad) &&
                anchorGy in (dunPos.y - 29 - pad)..(dunPos.y + 3 + pad)

        if (overlapsDungeonFootprint(starterDungeon1.pos, 6) ||
            overlapsDungeonFootprint(starterDungeon2.pos, 6) ||
            hypot((anchorGx - starterShrine1.pos.x).toFloat(), (anchorGy - starterShrine1.pos.y).toFloat()) < 10.5f ||
            hypot((anchorGx - starterShrine2.pos.x).toFloat(), (anchorGy - starterShrine2.pos.y).toFloat()) < 10.5f
        ) {
            synchronized(terrainLock) { cabinSectorCache[key] = null }
            return null
        }

        val dsx = Math.floorDiv(anchorGx, DUNGEON_SECTOR_SIZE)
        val dsy = Math.floorDiv(anchorGy, DUNGEON_SECTOR_SIZE)
        for (ny in (dsy - 1)..(dsy + 1)) {
            for (nx in (dsx - 1)..(dsx + 1)) {
                val dun = dungeonCandidatePosInSector(nx, ny) ?: continue
                if (overlapsDungeonFootprint(dun, 6)) {
                    synchronized(terrainLock) { cabinSectorCache[key] = null }
                    return null
                }
            }
        }
        val ssx = Math.floorDiv(anchorGx + 28, SHRINE_SECTOR_SIZE)
        val ssy = Math.floorDiv(anchorGy + 28, SHRINE_SECTOR_SIZE)
        for (ny in (ssy - 1)..(ssy + 1)) {
            for (nx in (ssx - 1)..(ssx + 1)) {
                val sh = shrineCandidateInSector(nx, ny)?.first ?: continue
                if (hypot((sh.x - anchorGx).toFloat(), (sh.y - anchorGy).toFloat()) < 10.5f) {
                    synchronized(terrainLock) { cabinSectorCache[key] = null }
                    return null
                }
            }
        }

        val h = abs((anchorGx * 73856093L xor anchorGy * 19349663L xor seedMix(911L)).toInt())
        val spawnThreshold = if (worldGenVersion >= 2) 62 + posMod(seedMix(919L), 11) else 66
        if (h % 100 >= spawnThreshold) {
            synchronized(terrainLock) { cabinSectorCache[key] = null }
            return null
        }

        val biome = surfaceBiomeAt(anchorGx, anchorGy)
        val type = pickSurfaceStructureType(biome, h)
        val theme = ClassicStructureGenerator.themeForBiome(biome, h)
        val shape = ClassicStructureShape.entries[(h / 7) % ClassicStructureShape.entries.size]
        val sizeBoost = (h / 59) % 2
        val styleVariant = (h / 37) % 4
        // Door side on any of the 4 walls: 0=North, 1=East, 2=South, 3=West (biased slightly South for iconic top-down view)
        val doorSide = when (h % 7) {
            0, 1, 2 -> 2
            3 -> 0
            4 -> 1
            else -> 3
        }
        val horizontalDoor = doorSide == 0 || doorSide == 2

        val (width, height) = when (shape) {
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

        val minX = anchorGx - width / 2
        val maxX = minX + width - 1
        val minY = anchorGy - height / 2
        val maxY = minY + height - 1
        val midX = anchorGx
        val midY = anchorGy
        val flipCorner = ((h / 131) and 1) == 1

        val footprint = ClassicStructureGenerator.buildFootprint(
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

        // Compute outer wall perimeter via 8-neighbor check so concave corners have zero diagonal gaps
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

        // Guarantee strictly 1-tile main entrance + 1-tile opposite back exit
        val doorway: GridPos
        val backDoor: GridPos
        val backStep: GridPos
        when (doorSide) {
            0 -> {
                doorway = GridPos(midX, minY)
                backDoor = GridPos(midX, maxY)
                backStep = GridPos(midX, maxY + 1)
            }
            1 -> {
                doorway = GridPos(maxX, midY)
                backDoor = GridPos(minX, midY)
                backStep = GridPos(minX - 1, midY)
            }
            2 -> {
                doorway = GridPos(midX, maxY)
                backDoor = GridPos(midX, minY)
                backStep = GridPos(midX, minY - 1)
            }
            else -> {
                doorway = GridPos(minX, midY)
                backDoor = GridPos(maxX, midY)
                backStep = GridPos(maxX + 1, midY)
            }
        }
        walls.remove(doorway)
        floor.add(doorway)
        walls.remove(backDoor)
        floor.add(backDoor)

        // Protected straight central walkway between entrance and opposite exit + entry turn buffer
        val walkway = LinkedHashSet<GridPos>()
        if (horizontalDoor) {
            for (y in minY..maxY) walkway.add(GridPos(midX, y))
            for (dx in -1..1) {
                walkway.add(GridPos(midX + dx, minY + 1))
                walkway.add(GridPos(midX + dx, maxY - 1))
            }
        } else {
            for (x in minX..maxX) walkway.add(GridPos(x, midY))
            for (dy in -1..1) {
                walkway.add(GridPos(minX + 1, midY + dy))
                walkway.add(GridPos(maxX - 1, midY + dy))
            }
        }

        fun wallNeighborCount(p: GridPos): Int {
            var c = 0
            if (GridPos(p.x + 1, p.y) in walls) c++
            if (GridPos(p.x - 1, p.y) in walls) c++
            if (GridPos(p.x, p.y + 1) in walls) c++
            if (GridPos(p.x, p.y - 1) in walls) c++
            return c
        }

        // Place chest in a safe reachable side/alcove slot off the straight walkway
        val chestCandidates = floor.filter {
            it != doorway && it != backDoor && it !in walkway &&
                abs(it.x - doorway.x) + abs(it.y - doorway.y) >= 2 &&
                abs(it.x - backDoor.x) + abs(it.y - backDoor.y) >= 2
        }.sortedWith(
            compareByDescending<GridPos> { abs(it.x - doorway.x) + abs(it.y - doorway.y) }
                .thenByDescending { wallNeighborCount(it) }
                .thenBy { ((it.x * 31 + it.y * 17 + h) and 0x7FFF) }
        )
        val chestPos = chestCandidates.firstOrNull()
            ?: floor.firstOrNull { it != doorway && it != backDoor }
            ?: GridPos(anchorGx, anchorGy)
        walls.remove(chestPos)
        floor.add(chestPos)

        // Place furniture strictly along side walls/corners (always include LANTERN_STAND for night lighting cutouts)
        val furnSlots = floor.filter {
            it != doorway && it != backDoor && it != chestPos && it !in walkway &&
                wallNeighborCount(it) >= 1 &&
                abs(it.x - doorway.x) + abs(it.y - doorway.y) > 2 &&
                abs(it.x - backDoor.x) + abs(it.y - backDoor.y) > 2 &&
                abs(it.x - chestPos.x) + abs(it.y - chestPos.y) >= 2 &&
                (if (horizontalDoor) abs(it.x - midX) >= 2 else abs(it.y - midY) >= 2)
        }.sortedWith(
            compareByDescending<GridPos> { wallNeighborCount(it) }
                .thenByDescending { if (horizontalDoor) abs(it.x - midX) else abs(it.y - midY) }
                .thenBy { ((it.x * 31 + it.y * 17 + h) and 0x7FFF) }
        )
        val furnKinds = listOf(
            CabinFurnitureKind.LANTERN_STAND,
            when (type) {
                SurfaceStructureType.MINER_POST -> CabinFurnitureKind.ANVIL
                SurfaceStructureType.RUINED_HOUSE -> CabinFurnitureKind.BOOKSHELF
                SurfaceStructureType.SHRINE -> CabinFurnitureKind.LANTERN_STAND
                else -> CabinFurnitureKind.BEDROLL
            },
            when (type) {
                SurfaceStructureType.WATCHTOWER, SurfaceStructureType.RUINED_HOUSE -> CabinFurnitureKind.TABLE
                else -> CabinFurnitureKind.BARREL
            },
            CabinFurnitureKind.BOOKSHELF,
            CabinFurnitureKind.TABLE,
            CabinFurnitureKind.LANTERN_STAND
        )
        val maxFurniture = if (floor.size >= 48) 5 else 4
        val furniture = ArrayList<Pair<GridPos, CabinFurnitureKind>>(maxFurniture)
        val usedFurn = HashSet<GridPos>()
        for (pos in furnSlots) {
            if (furniture.size >= maxFurniture) break
            if (usedFurn.any { abs(it.x - pos.x) + abs(it.y - pos.y) < 2 }) continue
            val kind = if (furniture.isEmpty()) {
                CabinFurnitureKind.LANTERN_STAND
            } else {
                furnKinds[(furniture.size + styleVariant) % furnKinds.size]
            }
            furniture.add(pos to kind)
            usedFurn.add(pos)
        }
        // Fallback so every cabin still keeps at least one warm lantern stand if space is tight
        if (furniture.none { it.second == CabinFurnitureKind.LANTERN_STAND }) {
            val lanternPos = floor.firstOrNull {
                it != doorway && it != backDoor && it != chestPos && it !in walkway && it !in usedFurn
            }
            if (lanternPos != null) furniture.add(lanternPos to CabinFurnitureKind.LANTERN_STAND)
        }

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
            wallColorArgb = theme.wallArgb,
            roofColorArgb = theme.roofArgb,
            floorColorArgb = theme.floorArgb,
            roofShapeKind = shape.ordinal % 6,
            doorSide = doorSide,
            styleVariant = styleVariant,
            titleRu = theme.titleRu,
            accentColorArgb = theme.accentArgb,
            rugColorArgb = theme.rugArgb,
            roofStyle = theme.roofStyle,
            entranceStyle = theme.entranceStyle,
            shape = shape,
            backDoorPos = backDoor,
            backStepPos = backStep
        )
        synchronized(terrainLock) { cabinSectorCache[key] = layout }
        return layout
    }

    fun getSurfaceCabinForTile(gx: Int, gy: Int): SurfaceCabinLayout? {
        val sx = Math.floorDiv(gx + CABIN_HALF_SECTOR, CABIN_SECTOR_SIZE)
        val sy = Math.floorDiv(gy + CABIN_HALF_SECTOR, CABIN_SECTOR_SIZE)
        val anchor = cabinSectorAnchor(sx, sy)
        val cabin = getSurfaceCabinByAnchor(anchor.x, anchor.y) ?: return null
        val p = GridPos(gx, gy)
        return if (p in cabin.wallPositions || p in cabin.floorPositions) cabin else null
    }

    fun isInsideCabinClearing(gx: Int, gy: Int): Boolean {
        val sx = Math.floorDiv(gx + CABIN_HALF_SECTOR, CABIN_SECTOR_SIZE)
        val sy = Math.floorDiv(gy + CABIN_HALF_SECTOR, CABIN_SECTOR_SIZE)
        val anchor = cabinSectorAnchor(sx, sy)
        val cabin = getSurfaceCabinByAnchor(anchor.x, anchor.y) ?: return false
        return gx in (cabin.minX - 2)..(cabin.maxX + 2) &&
            gy in (cabin.minY - 2)..(cabin.maxY + 2)
    }

    fun getVisibleCabinsInArea(minGx: Int, maxGx: Int, minGy: Int, maxGy: Int): List<SurfaceCabinLayout> {
        val startSx = Math.floorDiv(minGx + CABIN_HALF_SECTOR - 10, CABIN_SECTOR_SIZE)
        val endSx = Math.floorDiv(maxGx + CABIN_HALF_SECTOR + 10, CABIN_SECTOR_SIZE)
        val startSy = Math.floorDiv(minGy + CABIN_HALF_SECTOR - 10, CABIN_SECTOR_SIZE)
        val endSy = Math.floorDiv(maxGy + CABIN_HALF_SECTOR + 10, CABIN_SECTOR_SIZE)
        val list = ArrayList<SurfaceCabinLayout>(8)
        for (sy in startSy..endSy) {
            for (sx in startSx..endSx) {
                val anchor = cabinSectorAnchor(sx, sy)
                getSurfaceCabinByAnchor(anchor.x, anchor.y)?.let { list.add(it) }
            }
        }
        return list
    }

    fun getSurfaceStructureInfoAt(gx: Int, gy: Int): SurfaceStructureInfo? {
        val cabin = getSurfaceCabinForTile(gx, gy) ?: return null
        return SurfaceStructureInfo(cabin.styleType, cabin.anchorGx, cabin.anchorGy)
    }

    private fun cabinPaletteFor(biome: BiomeType, type: SurfaceStructureType, styleVariant: Int = 0): Triple<Int, Int, Int> {
        val base = when (biome) {
            BiomeType.DESERT -> Triple(0xFFC29C6B.toInt(), 0xFFD4AD7A.toInt(), 0xFF9C7B50.toInt())
            BiomeType.ICE_LANDS -> Triple(0xFF6B8DA8.toInt(), 0xFF8AB5D4.toInt(), 0xFF47637A.toInt())
            BiomeType.FIRE_LANDS -> Triple(0xFF2B211E.toInt(), 0xFFA13B1E.toInt(), 0xFF211A17.toInt())
            BiomeType.DARK_WASTES -> Triple(0xFF2E333B.toInt(), 0xFF464D59.toInt(), 0xFF23272E.toInt())
            BiomeType.ENCHANTED_FOREST -> Triple(0xFF5D537D.toInt(), 0xFF7B63B3.toInt(), 0xFF433D5E.toInt())
            BiomeType.CRYSTAL_CAVES -> Triple(0xFF25566E.toInt(), 0xFF3E98B8.toInt(), 0xFF1D3E4F.toInt())
            BiomeType.MUSHROOM_WASTES -> Triple(0xFF8A4C72.toInt(), 0xFFC25E96.toInt(), 0xFF5A374C.toInt())
            BiomeType.TOXIC_SWAMPS -> Triple(0xFF495E47.toInt(), 0xFF3C543A.toInt(), 0xFF354534.toInt())
            BiomeType.HONEY_HIVE -> Triple(0xFFBA7A22.toInt(), 0xFFE3A232.toInt(), 0xFF9C661A.toInt())
            BiomeType.AUTUMN_FOREST -> Triple(0xFF825035.toInt(), 0xFFB8542E.toInt(), 0xFF69422B.toInt())
            BiomeType.CORAL_REEF -> Triple(0xFF3B7A8C.toInt(), 0xFFD96B84.toInt(), 0xFF2D5E6E.toInt())
            BiomeType.SKY_ISLANDS -> Triple(0xFF8CA6B8.toInt(), 0xFF5BBCE0.toInt(), 0xFF6E8A9E.toInt())
            BiomeType.LAVENDER_FIELDS, BiomeType.CHERRY_BLOSSOM -> Triple(0xFF85685A.toInt(), 0xFFA66B8A.toInt(), 0xFF6E574B.toInt())
            BiomeType.BAMBOO_GROVE -> Triple(0xFF5D7A52.toInt(), 0xFF3E6E46.toInt(), 0xFF4A6142.toInt())
            BiomeType.SULFUR_SPRINGS -> Triple(0xFFC9B47C.toInt(), 0xFF328C88.toInt(), 0xFF9C8A58.toInt())
            else -> when (styleVariant % 3) {
                1 -> Triple(0xFF67707D.toInt(), 0xFF4B5566.toInt(), 0xFF535963.toInt())
                2 -> Triple(0xFF6E503B.toInt(), 0xFF4F7A54.toInt(), 0xFF5C4330.toInt())
                else -> when (type) {
                    SurfaceStructureType.WATCHTOWER, SurfaceStructureType.MINER_POST ->
                        Triple(0xFF67707D.toInt(), 0xFF4B5566.toInt(), 0xFF535963.toInt())
                    else -> Triple(0xFF7E5739.toInt(), 0xFF9E5138.toInt(), 0xFF6E4B32.toInt())
                }
            }
        }
        return when (styleVariant) {
            1 -> Triple(base.first, 0xFF586578.toInt(), base.third) // slate stone roof trim
            2 -> Triple(base.first, 0xFF9E5A36.toInt(), base.third) // warm terracotta/shingle roof trim
            else -> base
        }
    }

    private fun pickSurfaceStructureType(biome: BiomeType, hash: Int): SurfaceStructureType = when (biome) {
        BiomeType.GREEN_PLAINS, BiomeType.AUTUMN_FOREST -> if (hash % 2 == 0) SurfaceStructureType.CAMP else SurfaceStructureType.RUINED_HOUSE
        BiomeType.DESERT, BiomeType.DARK_WASTES -> if (hash % 2 == 0) SurfaceStructureType.RUINED_HOUSE else SurfaceStructureType.SHRINE
        BiomeType.ENCHANTED_FOREST, BiomeType.LAVENDER_FIELDS, BiomeType.CHERRY_BLOSSOM, BiomeType.BAMBOO_GROVE -> SurfaceStructureType.SHRINE
        BiomeType.ICE_LANDS, BiomeType.SKY_ISLANDS -> SurfaceStructureType.WATCHTOWER
        BiomeType.CRYSTAL_CAVES, BiomeType.FIRE_LANDS, BiomeType.SULFUR_SPRINGS -> SurfaceStructureType.MINER_POST
        BiomeType.MUSHROOM_WASTES, BiomeType.TOXIC_SWAMPS, BiomeType.CORAL_REEF, BiomeType.HONEY_HIVE -> SurfaceStructureType.HIDEOUT
    }

    fun getNodeAt(gx: Int, gy: Int, isUnderground: Boolean, activeDungeon: DungeonInstance? = null): ResourceNode? {
        if (isUnderground && activeDungeon != null) {
            return activeDungeon.nodes.values.firstOrNull { n ->
                gx in n.gx until (n.gx + n.effectiveW) && gy in n.gy until (n.gy + n.effectiveH)
            }
        }
        val k = keyAt(false, gx, gy)
        nodeOverrides[k]?.takeIf { it.type != ResourceNodeType.METEOR_CRATER }?.let { return it }
        dynamicNodes[k]?.takeIf { it.type != ResourceNodeType.METEOR_CRATER }?.let { return it }
        for ((dk, dn) in dynamicNodes) {
            if (!dn.isUnderground && dn.type != ResourceNodeType.METEOR_CRATER &&
                (dn.effectiveW > 1 || dn.effectiveH > 1) && dn.occupies(gx, gy)
            ) {
                return nodeOverrides[dk] ?: dn
            }
        }
        val cx = Math.floorDiv(gx, CHUNK_SIZE)
        val cy = Math.floorDiv(gy, CHUNK_SIZE)
        var base = getBaseSurfaceChunkNodes(cx, cy).firstOrNull { it.occupies(gx, gy) }
        if (base == null) {
            // Check neighboring chunks to the left/top so multi-tile nodes (2x2..3x3) overhanging chunk borders are never missed
            val neighborOffsets = arrayOf(-1 to 0, 0 to -1, -1 to -1)
            for ((ox, oy) in neighborOffsets) {
                val found = getBaseSurfaceChunkNodes(cx + ox, cy + oy).firstOrNull {
                    (it.effectiveW > 1 || it.effectiveH > 1) && it.occupies(gx, gy)
                }
                if (found != null) {
                    base = found
                    break
                }
            }
        }
        if (base != null) {
            val resolved = nodeOverrides[base.id] ?: base
            if (resolved.looted ||
                resolved.type == ResourceNodeType.UNDERGROUND_ENTRANCE ||
                resolved.type == ResourceNodeType.EVOLUTION_SHRINE ||
                !isFloorCoveredArea(resolved.gx, resolved.gy, resolved.effectiveW, false, null, resolved.effectiveH)
            ) {
                return resolved
            }
        }
        for ((dk, dn) in dynamicNodes) {
            if (!dn.isUnderground && dn.type == ResourceNodeType.METEOR_CRATER && dn.occupies(gx, gy)) {
                return nodeOverrides[dk] ?: dn
            }
        }
        return null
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
            val wDun = getWalkInDungeonForTile(gx, gy)
            if (wDun != null) {
                val p = GridPos(gx, gy)
                if (p in wDun.wallPositions) return 0.45f
                if (p in wDun.guardianPillars) return 0.38f
                if (p in wDun.gatePositions && wDun.id !in openedWalkInGateDungeonIds) return 0.45f
                if (p == wDun.doorwayPos && isDungeonDoorSolid(wDun)) return 0.45f
            }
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
        if (node.type == ResourceNodeType.EVOLUTION_SHRINE) return 0.62f
        if (!node.type.blocksMovement || node.looted || node.regrowthRemainingSec > 0f) return 0f
        return when {
            node.effectiveW > 1 || node.effectiveH > 1 -> 0.47f
            node.type == ResourceNodeType.LARGE_TREE -> 0.40f
            else -> 0.34f
        }
    }

    fun isMovementBlocked(gx: Int, gy: Int, isUnderground: Boolean, activeDungeon: DungeonInstance? = null): Boolean {
        return obstacleHalfExtentAt(gx, gy, isUnderground, activeDungeon) > 0f
    }

    fun isWallBlockingSightAt(
        gx: Int,
        gy: Int,
        isUnderground: Boolean,
        activeDungeon: DungeonInstance? = null
    ): Boolean {
        if (isUnderground && activeDungeon != null) {
            if (gx !in 0 until activeDungeon.width || gy !in 0 until activeDungeon.height) return true
            val tile = activeDungeon.tiles[gy * activeDungeon.width + gx]
            if (tile == DungeonTileKind.WALL || tile == DungeonTileKind.VOID ||
                tile == DungeonTileKind.SECRET_WALL || tile == DungeonTileKind.PUZZLE_GATE
            ) {
                return true
            }
        } else {
            if (isDungeonStructureWallAt(gx, gy)) return true
            val cabin = getSurfaceCabinForTile(gx, gy)
            if (cabin != null && GridPos(gx, gy) in cabin.wallPositions) return true
        }
        val st = getStructureAt(gx, gy, isUnderground, activeDungeon?.id)
        if (st != null) {
            if (st.type.isDoorTile) {
                val openRatio = doorOpenStates[st.id] ?: 0f
                return openRatio < 0.45f
            }
            if (st.type.isWallTile) return true
        }
        return false
    }

    fun hasLineOfSight(
        fromX: Float,
        fromY: Float,
        toX: Float,
        toY: Float,
        isUnderground: Boolean,
        activeDungeon: DungeonInstance? = null
    ): Boolean {
        val dx = toX - fromX
        val dy = toY - fromY
        val dist = hypot(dx, dy)
        if (dist <= 0.28f) return true
        val startGx = fromX.roundToInt()
        val startGy = fromY.roundToInt()
        val targetGx = toX.roundToInt()
        val targetGy = toY.roundToInt()
        val steps = (dist * 10f).roundToInt().coerceIn(8, 80)
        var prevGx = startGx
        var prevGy = startGy
        for (s in 1 until steps) {
            val t = s.toFloat() / steps.toFloat()
            val gx = (fromX + dx * t).roundToInt()
            val gy = (fromY + dy * t).roundToInt()
            if (gx != prevGx && gy != prevGy) {
                // Prevent sight/attacks slipping through two walls touching diagonally at a corner
                if (isWallBlockingSightAt(prevGx, gy, isUnderground, activeDungeon) &&
                    isWallBlockingSightAt(gx, prevGy, isUnderground, activeDungeon)
                ) {
                    return false
                }
            }
            prevGx = gx
            prevGy = gy
            if ((gx == startGx && gy == startGy) || (gx == targetGx && gy == targetGy)) continue
            if (isWallBlockingSightAt(gx, gy, isUnderground, activeDungeon)) {
                return false
            }
        }
        if (targetGx != prevGx && targetGy != prevGy) {
            if (isWallBlockingSightAt(prevGx, targetGy, isUnderground, activeDungeon) &&
                isWallBlockingSightAt(targetGx, prevGy, isUnderground, activeDungeon)
            ) {
                return false
            }
        }
        return true
    }

    private fun staticCellObstacleHalfExtentAt(
        gx: Int,
        gy: Int,
        isUnderground: Boolean,
        activeDungeon: DungeonInstance? = null
    ): Float {
        if (isUnderground && activeDungeon != null) {
            if (gx !in 0 until activeDungeon.width || gy !in 0 until activeDungeon.height) return 0.49f
            val tile = activeDungeon.tiles[gy * activeDungeon.width + gx]
            if (tile == DungeonTileKind.WALL || tile == DungeonTileKind.VOID ||
                tile == DungeonTileKind.SECRET_WALL || tile == DungeonTileKind.PUZZLE_GATE
            ) {
                return 0.48f
            }
        } else {
            val wDun = getWalkInDungeonForTile(gx, gy)
            if (wDun != null) {
                val p = GridPos(gx, gy)
                if (p in wDun.wallPositions) return 0.45f
                if (p in wDun.guardianPillars) return 0.38f
                if (p in wDun.gatePositions && wDun.id !in openedWalkInGateDungeonIds) return 0.45f
                if (p == wDun.doorwayPos && isDungeonDoorSolid(wDun)) return 0.45f
            }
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
        if (node.type == ResourceNodeType.EVOLUTION_SHRINE) return 0.62f
        if (!node.type.blocksMovement || node.looted || node.regrowthRemainingSec > 0f) return 0f
        // Multi-tile nodes use unified centered rounded-box collision instead of rigid per-cell squares
        if (node.effectiveW > 1 || node.effectiveH > 1) return 0f
        return if (node.type == ResourceNodeType.LARGE_TREE) 0.40f else 0.34f
    }

    /**
     * Returns (halfW, halfH, cornerRadius) of the centered collision rounded-box for a multi-tile ResourceNode,
     * sized to match its scaled visual silhouette around (node.centerX(), node.centerY()).
     */
    fun multiTileCollisionShape(node: ResourceNode): Triple<Float, Float, Float> {
        val ew = node.effectiveW.toFloat()
        val eh = node.effectiveH.toFloat()
        return when {
            node.type.isTree -> {
                val hw = ew * 0.36f
                val hh = eh * 0.32f
                Triple(hw, hh, minOf(hw, hh) * 0.78f)
            }
            node.type == ResourceNodeType.HONEY_HIVE_NODE -> {
                val hw = ew * 0.38f
                val hh = eh * 0.36f
                Triple(hw, hh, minOf(hw, hh) * 0.70f)
            }
            node.type == ResourceNodeType.FROZEN_POND -> {
                val hw = ew * 0.43f
                val hh = eh * 0.38f
                Triple(hw, hh, minOf(hw, hh) * 0.60f)
            }
            else -> {
                // Rocks, crystal clusters, veins, ice spires, sky boulders, coral clusters
                val hw = ew * 0.41f
                val hh = eh * 0.37f
                Triple(hw, hh, minOf(hw, hh) * 0.46f)
            }
        }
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

        val searchMinGx = fx.roundToInt() - 4
        val searchMaxGx = fx.roundToInt() + 4
        val searchMinGy = fy.roundToInt() - 4
        val searchMaxGy = fy.roundToInt() + 4
        val nearbyMultiNodes = getNodesInArea(
            searchMinGx, searchMaxGx, searchMinGy, searchMaxGy, isUnderground, activeDungeon
        ).filter {
            (it.effectiveW > 1 || it.effectiveH > 1) &&
                it.type.blocksMovement &&
                !it.looted &&
                it.regrowthRemainingSec <= 0f
        }

        repeat(3) {
            val baseGx = cx.roundToInt()
            val baseGy = cy.roundToInt()
            // 1. Standard 1x1 cell obstacles (walls, cabins, structures, shrines, 1x1 nodes)
            for (gy in (baseGy - 1)..(baseGy + 1)) {
                for (gx in (baseGx - 1)..(baseGx + 1)) {
                    val half = staticCellObstacleHalfExtentAt(gx, gy, isUnderground, activeDungeon)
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
                            val leftBlocked = staticCellObstacleHalfExtentAt(gx - 1, gy, isUnderground, activeDungeon) > 0f
                            val rightBlocked = staticCellObstacleHalfExtentAt(gx + 1, gy, isUnderground, activeDungeon) > 0f
                            val topBlocked = staticCellObstacleHalfExtentAt(gx, gy - 1, isUnderground, activeDungeon) > 0f
                            val bottomBlocked = staticCellObstacleHalfExtentAt(gx, gy + 1, isUnderground, activeDungeon) > 0f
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

            // 2. Unified multi-tile ResourceNode rounded-box collision (smooth corner sliding, zero chunk seams)
            for (node in nearbyMultiNodes) {
                val ncx = node.centerX()
                val ncy = node.centerY()
                val (hw, hh, cornerR) = multiTileCollisionShape(node)
                val innerHw = (hw - cornerR).coerceAtLeast(0f)
                val innerHh = (hh - cornerR).coerceAtLeast(0f)
                val closestX = cx.coerceIn(ncx - innerHw, ncx + innerHw)
                val closestY = cy.coerceIn(ncy - innerHh, ncy + innerHh)
                val dx = cx - closestX
                val dy = cy - closestY
                val minDist = cornerR + radius
                val distSq = dx * dx + dy * dy
                if (distSq < minDist * minDist) {
                    if (distSq > 1e-6f) {
                        val dist = kotlin.math.sqrt(distSq)
                        val push = minDist - dist + 0.002f
                        cx += (dx / dist) * push
                        cy += (dy / dist) * push
                    } else {
                        // Deep inside core: push out along nearest cardinal axis
                        val relX = cx - ncx
                        val relY = cy - ncy
                        val penX = (hw + radius) - abs(relX)
                        val penY = (hh + radius) - abs(relY)
                        if (penX < penY) {
                            cx = ncx + (if (relX >= 0f) 1f else -1f) * (hw + radius + 0.005f)
                        } else {
                            cy = ncy + (if (relY >= 0f) 1f else -1f) * (hh + radius + 0.005f)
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
                val half = staticCellObstacleHalfExtentAt(gx, gy, isUnderground, activeDungeon)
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
        val multiNodes = getNodesInArea(
            baseGx - 3, baseGx + 3, baseGy - 3, baseGy + 3, isUnderground, activeDungeon
        )
        for (node in multiNodes) {
            if ((node.effectiveW <= 1 && node.effectiveH <= 1) ||
                !node.type.blocksMovement ||
                node.looted ||
                node.regrowthRemainingSec > 0f
            ) continue
            val ncx = node.centerX()
            val ncy = node.centerY()
            val (hw, hh, cornerR) = multiTileCollisionShape(node)
            val innerHw = (hw - cornerR).coerceAtLeast(0f)
            val innerHh = (hh - cornerR).coerceAtLeast(0f)
            val closestX = fx.coerceIn(ncx - innerHw, ncx + innerHw)
            val closestY = fy.coerceIn(ncy - innerHh, ncy + innerHh)
            val dx = fx - closestX
            val dy = fy - closestY
            val minDist = cornerR + radius
            if (dx * dx + dy * dy < minDist * minDist) {
                return true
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
            return activeDungeon.nodes.values.filter { n ->
                val endX = n.gx + n.effectiveW - 1
                val endY = n.gy + n.effectiveH - 1
                endX >= minGx && n.gx <= maxGx && endY >= minGy && n.gy <= maxGy
            }
        }
        val minCx = Math.floorDiv(minGx - 3, CHUNK_SIZE)
        val maxCx = Math.floorDiv(maxGx, CHUNK_SIZE)
        val minCy = Math.floorDiv(minGy - 3, CHUNK_SIZE)
        val maxCy = Math.floorDiv(maxGy, CHUNK_SIZE)

        val seen = HashMap<String, ResourceNode>(64)
        for (cy in minCy..maxCy) {
            for (cx in minCx..maxCx) {
                for (n in getBaseSurfaceChunkNodes(cx, cy)) {
                    val endX = n.gx + n.effectiveW - 1
                    val endY = n.gy + n.effectiveH - 1
                    if (endX >= minGx && n.gx <= maxGx && endY >= minGy && n.gy <= maxGy) {
                        val resolved = nodeOverrides[n.id] ?: n
                        if (!resolved.looted &&
                            resolved.type != ResourceNodeType.UNDERGROUND_ENTRANCE &&
                            resolved.type != ResourceNodeType.EVOLUTION_SHRINE &&
                            isFloorCoveredArea(resolved.gx, resolved.gy, resolved.effectiveW, false, null, resolved.effectiveH)
                        ) {
                            continue
                        }
                        seen[n.id] = resolved
                    }
                }
            }
        }
        for ((k, dn) in dynamicNodes) {
            val endX = dn.gx + dn.effectiveW - 1
            val endY = dn.gy + dn.effectiveH - 1
            if (!dn.isUnderground && endX >= minGx && dn.gx <= maxGx && endY >= minGy && dn.gy <= maxGy) {
                seen[k] = nodeOverrides[k] ?: dn
            }
        }
        return seen.values.toList()
    }

    private fun getBaseSurfaceChunkNodes(cx: Int, cy: Int): List<ResourceNode> {
        val cacheKey = "sf:$cx:$cy"
        synchronized(terrainLock) {
            chunkNodeCache[cacheKey]?.let { return it }
        }

        val list = ArrayList<ResourceNode>(18)
        val baseX = cx * CHUNK_SIZE
        val baseY = cy * CHUNK_SIZE
        val maxX = baseX + CHUNK_SIZE - 1
        val maxY = baseY + CHUNK_SIZE - 1

        // Precompute sector-based large walk-in dungeons and shrines (3x3) touching this chunk
        val chunkDungeons = HashMap<Long, ResourceNode>(2)
        val nearbyCourtyardDungeons = ArrayList<WalkInDungeonLayout>(2)
        fun considerDungeon(gx: Int, gy: Int) {
            val node = getDungeonEntranceAt(gx, gy) ?: return
            if (gx in baseX..maxX && gy in baseY..maxY) {
                chunkDungeons[packPos(gx, gy)] = node
            }
            if (gx in (baseX - 20)..(maxX + 20) && gy in (baseY - 4)..(maxY + 32)) {
                getWalkInDungeonByAnchor(gx, gy)?.let { nearbyCourtyardDungeons.add(it) }
            }
        }
        considerDungeon(starterDungeon1.pos.x, starterDungeon1.pos.y)
        considerDungeon(starterDungeon2.pos.x, starterDungeon2.pos.y)
        val minDsx = Math.floorDiv(baseX - 20, DUNGEON_SECTOR_SIZE)
        val maxDsx = Math.floorDiv(maxX + 20, DUNGEON_SECTOR_SIZE)
        val minDsy = Math.floorDiv(baseY - 4, DUNGEON_SECTOR_SIZE)
        val maxDsy = Math.floorDiv(maxY + 32, DUNGEON_SECTOR_SIZE)
        for (dsy in minDsy..maxDsy) {
            for (dsx in minDsx..maxDsx) {
                val cand = dungeonCandidatePosInSector(dsx, dsy) ?: continue
                considerDungeon(cand.x, cand.y)
            }
        }

        val chunkShrines = HashMap<Long, ResourceNode>(2)
        val nearbyCourtyardShrines = ArrayList<GridPos>(2)
        fun considerShrine(gx: Int, gy: Int) {
            val node = getEvolutionShrineAt(gx, gy) ?: return
            if (gx in baseX..maxX && gy in baseY..maxY) {
                chunkShrines[packPos(gx, gy)] = node
            }
            if (gx in (baseX - 2)..(maxX + 2) && gy in (baseY - 2)..(maxY + 2)) {
                nearbyCourtyardShrines.add(GridPos(gx, gy))
            }
        }
        considerShrine(starterShrine1.pos.x, starterShrine1.pos.y)
        considerShrine(starterShrine2.pos.x, starterShrine2.pos.y)
        val minSsx = Math.floorDiv(baseX + 28 - 2, SHRINE_SECTOR_SIZE)
        val maxSsx = Math.floorDiv(maxX + 28 + 2, SHRINE_SECTOR_SIZE)
        val minSsy = Math.floorDiv(baseY + 28 - 2, SHRINE_SECTOR_SIZE)
        val maxSsy = Math.floorDiv(maxY + 28 + 2, SHRINE_SECTOR_SIZE)
        for (ssy in minSsy..maxSsy) {
            for (ssx in minSsx..maxSsx) {
                val cand = shrineCandidateInSector(ssx, ssy)?.first ?: continue
                considerShrine(cand.x, cand.y)
            }
        }

        val surfaceData = getChunkSurfaceData(cx, cy)
        val occupiedInChunk = BooleanArray(CHUNK_SIZE * CHUNK_SIZE)

        fun isTileReservedForSpecial(tx: Int, ty: Int): Boolean {
            val tpKey = packPos(tx, ty)
            if (tpKey in chunkDungeons || tpKey in chunkShrines) return true
            if (nearbyCourtyardDungeons.any { tx in (it.minX - 1)..(it.maxX + 1) && ty in (it.minY - 1)..(it.maxY + 2) }) return true
            if (nearbyCourtyardShrines.any { abs(tx - it.x) <= 1 && abs(ty - it.y) <= 1 }) return true
            if (hypot(tx.toFloat(), ty.toFloat()) < 4.5f) return true
            if (isInsideCabinClearing(tx, ty)) return true
            if (tpKey in starterRing.youngTrees || tpKey in starterRing.trees ||
                tpKey in starterRing.largeTrees || tpKey in starterRing.rocks ||
                tpKey in starterRing.apples
            ) return true
            return false
        }

        for (ly in 0 until CHUNK_SIZE) {
            for (lx in 0 until CHUNK_SIZE) {
                val gx = baseX + lx
                val gy = baseY + ly
                val dist0 = hypot(gx.toFloat(), gy.toFloat())
                val id = keyAt(false, gx, gy)
                val pKey = packPos(gx, gy)
                val cellIdx = ly * CHUNK_SIZE + lx

                chunkDungeons[pKey]?.let { dunNode ->
                    list.add(dunNode)
                    occupiedInChunk[cellIdx] = true
                    continue
                }

                chunkShrines[pKey]?.let { shrineNode ->
                    list.add(shrineNode)
                    occupiedInChunk[cellIdx] = true
                    continue
                }

                if (occupiedInChunk[cellIdx]) continue

                // Spawn real chests & rare resource nodes inside every large walk-in dungeon; clear exterior margin
                val enclosingDun = nearbyCourtyardDungeons.firstOrNull {
                    gx in (it.minX - 1)..(it.maxX + 1) && gy in (it.minY - 1)..(it.maxY + 2)
                }
                if (enclosingDun != null) {
                    val gp = GridPos(gx, gy)
                    val chestEntry = enclosingDun.chests.firstOrNull { it.first == gp }
                    if (chestEntry != null) {
                        list.add(ResourceNode(id, gx, gy, false, chestEntry.second))
                        occupiedInChunk[cellIdx] = true
                    } else {
                        val innerNode = enclosingDun.innerNodes.firstOrNull { it.first == gp }
                        if (innerNode != null) {
                            list.add(ResourceNode(id, gx, gy, false, innerNode.second, innerNode.third))
                            occupiedInChunk[cellIdx] = true
                        }
                    }
                    continue
                }
                if (nearbyCourtyardShrines.any { abs(gx - it.x) <= 1 && abs(gy - it.y) <= 1 }) {
                    continue
                }

                if (pKey in starterRing.youngTrees) {
                    list.add(ResourceNode(id, gx, gy, false, ResourceNodeType.YOUNG_TREE, SurvivalItemType.WOOD))
                    continue
                }
                if (pKey in starterRing.trees) {
                    list.add(ResourceNode(id, gx, gy, false, ResourceNodeType.TREE, SurvivalItemType.WOOD))
                    continue
                }
                if (pKey in starterRing.largeTrees) {
                    list.add(ResourceNode(id, gx, gy, false, ResourceNodeType.LARGE_TREE, SurvivalItemType.WOOD))
                    continue
                }
                if (pKey in starterRing.rocks) {
                    list.add(ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.STONE))
                    continue
                }
                if (pKey in starterRing.apples) {
                    val b = surfaceData.tileBiomes[cellIdx]
                    val appleItem = if (worldGenVersion >= 2) {
                        SurvivalEcosystems.pickBiomeAppleItem(b, WorldNoise.hashFloat01(gx, gy, seed + 1907L))
                    } else {
                        SurvivalItemType.RED_APPLE
                    }
                    list.add(ResourceNode(id, gx, gy, false, ResourceNodeType.APPLE_DROP, appleItem))
                    continue
                }
                if (dist0 < 4.5f) continue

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

                val biome = surfaceData.tileBiomes[cellIdx]
                val r1 = WorldNoise.hashFloat01(gx, gy, seed + 1201L)
                val r2 = WorldNoise.hashFloat01(gx, gy, seed + 2203L)
                val node = SurvivalEcosystems.pickSurfaceNode(id, gx, gy, biome, r1, r2) ?: continue

                val reqW = node.effectiveW
                val reqH = node.effectiveH
                if (reqW > 1 || reqH > 1) {
                    fun canFitRect(w: Int, h: Int): Boolean {
                        if (lx + w > CHUNK_SIZE || ly + h > CHUNK_SIZE) return false
                        for (dy in 0 until h) {
                            for (dx in 0 until w) {
                                if (occupiedInChunk[(ly + dy) * CHUNK_SIZE + (lx + dx)] ||
                                    isTileReservedForSpecial(gx + dx, gy + dy)
                                ) {
                                    return false
                                }
                            }
                        }
                        return true
                    }
                    if (canFitRect(reqW, reqH)) {
                        for (dy in 0 until reqH) {
                            for (dx in 0 until reqW) {
                                occupiedInChunk[(ly + dy) * CHUNK_SIZE + (lx + dx)] = true
                            }
                        }
                        list.add(node)
                    } else if (canFitRect(2, 2)) {
                        for (dy in 0 until 2) {
                            for (dx in 0 until 2) {
                                occupiedInChunk[(ly + dy) * CHUNK_SIZE + (lx + dx)] = true
                            }
                        }
                        list.add(node.copy(sizeTiles = 2, sizeW = 2, sizeH = 2))
                    } else if (node.type != ResourceNodeType.FROZEN_POND) {
                        list.add(node.copy(sizeTiles = 1, sizeW = 1, sizeH = 1))
                    }
                } else {
                    list.add(node)
                }
            }
        }
        synchronized(terrainLock) {
            chunkNodeCache[cacheKey] = list
        }
        return list
    }

    private fun biomeMatchedDungeon(biome: BiomeType, hash: Int): DungeonType = when (biome) {
        BiomeType.DESERT, BiomeType.DARK_WASTES -> if (hash % 4 == 0) DungeonType.FIRE_CATACOMBS else DungeonType.ANCIENT_RUINS
        BiomeType.MUSHROOM_WASTES, BiomeType.TOXIC_SWAMPS -> DungeonType.MUSHROOM_DUNGEON
        BiomeType.CRYSTAL_CAVES, BiomeType.ICE_LANDS, BiomeType.CORAL_REEF -> DungeonType.CRYSTAL_LABYRINTH
        BiomeType.FIRE_LANDS -> DungeonType.FIRE_CATACOMBS
        BiomeType.ENCHANTED_FOREST, BiomeType.LAVENDER_FIELDS, BiomeType.CHERRY_BLOSSOM, BiomeType.BAMBOO_GROVE ->
            if (hash % 2 == 0) DungeonType.MUSHROOM_DUNGEON else DungeonType.ANCIENT_RUINS
        BiomeType.SULFUR_SPRINGS ->
            if (hash % 2 == 0) DungeonType.FIRE_CATACOMBS else DungeonType.CRYSTAL_LABYRINTH
        else -> DungeonType.entries[hash % DungeonType.entries.size]
    }

    private fun styleForDungeon(type: DungeonType, hash: Int): DungeonEntranceStyle = when (type) {
        DungeonType.ABANDONED_MINE -> if (hash % 2 == 0) DungeonEntranceStyle.ABANDONED_MINE_SHAFT else DungeonEntranceStyle.CAVE_PASSAGE
        DungeonType.MUSHROOM_DUNGEON -> if (hash % 2 == 0) DungeonEntranceStyle.HOLLOW_TREE else DungeonEntranceStyle.MAGIC_PORTAL
        DungeonType.CRYSTAL_LABYRINTH -> if (hash % 2 == 0) DungeonEntranceStyle.CAVE_PASSAGE else DungeonEntranceStyle.MAGIC_PORTAL
        DungeonType.ANCIENT_RUINS -> if (hash % 3 == 0) DungeonEntranceStyle.ANCIENT_DOOR else DungeonEntranceStyle.STONE_RUINS
        DungeonType.FIRE_CATACOMBS -> if (hash % 3 == 0) DungeonEntranceStyle.ANCIENT_DOOR else DungeonEntranceStyle.STONE_RUINS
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
            if (isMovementBlocked(gx, gy, false) || hasFloorAt(gx, gy, false)) continue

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
        BiomeType.BAMBOO_GROVE -> if (random.nextBoolean()) CreatureKind.BIRD else CreatureKind.BUTTERFLY
        BiomeType.SULFUR_SPRINGS -> if (random.nextBoolean()) CreatureKind.LIZARD else CreatureKind.FROG
    }

    fun ensureMerchantNearby(head: GridPos, isUnderground: Boolean, random: Random): MerchantNpc? {
        if (isUnderground) return null
        val existing = merchants.values.firstOrNull { hypot((it.gx - head.x).toFloat(), (it.gy - head.y).toFloat()) <= 26f }
        if (existing != null) return existing

        val spot = if (hypot(head.x.toFloat(), head.y.toFloat()) < 22f && "m_starter" !in merchants) {
            starterMerchantSpot
        } else {
            null
        } ?: return null

        if (hasFloorAt(spot.x, spot.y, false) || isMovementBlocked(spot.x, spot.y, false)) return null

        val biome = surfaceBiomeAt(spot.x, spot.y)
        val npc = createMerchant("m_starter", spot.x, spot.y, biome, random)
        merchants[npc.id] = npc
        return npc
    }

    fun findNearestAvailableShrine(
        fromGx: Int,
        fromGy: Int,
        completedShrineIds: Set<String>
    ): Pair<GridPos, EvolutionBranch>? {
        var best: Pair<GridPos, EvolutionBranch>? = null
        var bestDist = Float.MAX_VALUE
        fun consider(pos: GridPos, branch: EvolutionBranch) {
            val id = keyAt(false, pos.x, pos.y)
            if (id in completedShrineIds) return
            val d = hypot((pos.x - fromGx).toFloat(), (pos.y - fromGy).toFloat())
            if (d < bestDist) {
                bestDist = d
                best = pos to branch
            }
        }
        consider(starterShrine1.pos, starterShrine1.branch)
        consider(starterShrine2.pos, starterShrine2.branch)
        val baseSx = Math.floorDiv(fromGx + 28, SHRINE_SECTOR_SIZE)
        val baseSy = Math.floorDiv(fromGy + 28, SHRINE_SECTOR_SIZE)
        for (sy in (baseSy - 10)..(baseSy + 10)) {
            for (sx in (baseSx - 10)..(baseSx + 10)) {
                val cand = shrineCandidateInSector(sx, sy) ?: continue
                consider(cand.first, cand.second)
            }
        }
        return best
    }

    fun createMerchant(id: String, gx: Int, gy: Int, biome: BiomeType, random: Random): MerchantNpc {
        val names = listOf("Путник Тихон", "Торговец Лис", "Странник Орион", "Купец Янтарь")
        val offers = listOf(
            MerchantOffer("buy_altar_pointer", costCoins = 30, rewardItem = SurvivalItemType.ALTAR_POINTER, rewardCount = 1),
            MerchantOffer("buy_mine_key", costCoins = 22, rewardItem = SurvivalItemType.MINE_KEY, rewardCount = 1),
            MerchantOffer("buy_mushroom_key", costCoins = 24, rewardItem = SurvivalItemType.MUSHROOM_KEY, rewardCount = 1),
            MerchantOffer("buy_crystal_key", costCoins = 28, rewardItem = SurvivalItemType.CRYSTAL_KEY, rewardCount = 1),
            MerchantOffer("buy_ruins_key", costCoins = 28, rewardItem = SurvivalItemType.RUINS_KEY, rewardCount = 1),
            MerchantOffer("buy_fire_key", costCoins = 32, rewardItem = SurvivalItemType.FIRE_KEY, rewardCount = 1),
            MerchantOffer("buy_healing_potion", costCoins = 16, rewardItem = SurvivalItemType.HEALING_POTION, rewardCount = 1),
            MerchantOffer("buy_player_teleport_potion", costCoins = 34, rewardItem = SurvivalItemType.PLAYER_TELEPORT_POTION, rewardCount = 1),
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
        const val CABIN_SECTOR_SIZE = 30
        const val CABIN_HALF_SECTOR = CABIN_SECTOR_SIZE / 2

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
