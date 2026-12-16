package com.example.survival.data

import com.example.data.SurvivalDao
import com.example.data.SurvivalSlotEntity
import com.example.data.SurvivalSlotHeaderTuple
import com.example.data.SurvivalStateEntity
import com.example.model.BiomeType
import com.example.model.Direction
import com.example.model.GridPos
import com.example.survival.engine.PersistedDungeonSummary
import com.example.survival.model.CreatureKind
import com.example.survival.model.DungeonType
import com.example.survival.model.EquipmentSlot
import com.example.survival.model.EvolutionTreeCatalog
import com.example.survival.model.FurnaceState
import com.example.survival.model.InventorySlot
import com.example.survival.model.MapPin
import com.example.survival.model.PlacedStructure
import com.example.survival.model.ResourceNode
import com.example.survival.model.ResourceNodeType
import com.example.survival.model.SkillBranch
import com.example.survival.model.SnakePoint
import com.example.survival.model.SurvivalItemType
import com.example.survival.model.WorldCreature
import com.example.survival.model.WorldDifficulty
import com.example.survival.model.WorldDropItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.zip.Deflater
import java.util.zip.Inflater

data class SurvivalSaveData(
    val seed: Long,
    val segments: List<GridPos>,
    val snakePoints: List<SnakePoint> = emptyList(),
    val headAngleRad: Float = 0f,
    val direction: Direction,
    val isUnderground: Boolean,
    val activeDungeonId: String? = null,
    val hp: Float = 100f,
    val hunger: Float,
    val energy: Float,
    val coins: Int,
    val level: Int,
    val xp: Int,
    val skillPoints: Int,
    val skillLevels: Map<SkillBranch, Int>,
    val timeOfDaySec: Float,
    val inventory: List<InventorySlot>,
    val baseStorage: List<InventorySlot>,
    val structures: List<PlacedStructure>,
    val modifiedNodes: List<ResourceNode>,
    val dynamicNodes: List<ResourceNode>,
    val tamedCreatures: List<WorldCreature>,
    val unlockedBiomes: Set<String>,
    val unlockedRecipes: Set<String>,
    val questProgress: Map<String, Int>,
    val completedQuests: Set<String>,
    val dungeons: List<PersistedDungeonSummary> = emptyList(),
    val equipment: Map<EquipmentSlot, SurvivalItemType?> = emptyMap(),
    val craftHoldingSlot: InventorySlot? = null,
    val mpName: String = "Игрок",
    val mpColorArgb: Int = 0xFF47B581.toInt(),
    val characterName: String = "Путник",
    val difficulty: WorldDifficulty = WorldDifficulty.NORMAL,
    val worldDrops: List<WorldDropItem> = emptyList(),
    val chestInventories: Map<String, List<InventorySlot>> = emptyMap(),
    val evolutionLevels: Map<String, Int> = emptyMap(),
    val completedTrialShrines: Set<String> = emptySet(),
    val weatherId: String = "CLEAR",
    val weatherIntensity: Float = 0f,
    val exploredSurfaceKeys: List<Long> = emptyList(),
    val exploredUndergroundKeys: List<Long> = emptyList(),
    val mapPins: List<MapPin> = emptyList(),
    val furnaces: List<FurnaceState> = emptyList(),
    val worldGenVersion: Int = 2,
    val unlockedDungeonIds: Set<String> = emptySet(),
    val altarPointerTarget: GridPos? = null
)

data class SurvivalSlotSummary(
    val slotId: Int,
    val slotName: String,
    val seed: Long,
    val level: Int,
    val updatedAtMs: Long,
    val characterName: String = "Путник",
    val difficulty: WorldDifficulty = WorldDifficulty.NORMAL
)

class SurvivalRepository(private val dao: SurvivalDao) {

    val slotsFlow: Flow<List<SurvivalSlotSummary>> = dao.observeSlotHeaders().map { list ->
        list.map { it.toSummary() }
    }

    private fun SurvivalSlotHeaderTuple.toSummary(): SurvivalSlotSummary {
        val extractedSeed = extractLongFromJsonSnippet(headJson, "seed")
        val resolvedSeed = if (seed != 0L) seed else (extractedSeed ?: 0L)
        val charName = extractStringFromJsonSnippet(headJson, "charName")
            ?.ifBlank { null }
            ?: extractStringFromJsonSnippet(headJson, "mpName")?.ifBlank { null }
            ?: "Путник"
        val diffId = extractStringFromJsonSnippet(headJson, "diff") ?: "normal"
        val diff = WorldDifficulty.fromId(diffId)
        return SurvivalSlotSummary(
            slotId = slotId,
            slotName = slotName.ifBlank { "Мир #$slotId" },
            seed = resolvedSeed,
            level = level.coerceAtLeast(1),
            updatedAtMs = updatedAtMs,
            characterName = charName,
            difficulty = diff
        )
    }

    private fun extractStringFromJsonSnippet(snippet: String, key: String): String? {
        if (snippet.isBlank()) return null
        val regex = Regex(""""$key"\s*:\s*"((?:\\.|[^"\\])*)"""")
        val raw = regex.find(snippet)?.groupValues?.getOrNull(1) ?: return null
        return raw.replace("\\\"", "\"").replace("\\\\", "\\")
    }

    private fun extractLongFromJsonSnippet(snippet: String, key: String): Long? {
        if (snippet.isBlank()) return null
        val regex = Regex(""""$key"\s*:\s*(-?\d+)""")
        return regex.find(snippet)?.groupValues?.getOrNull(1)?.toLongOrNull()
    }

    suspend fun listSlots(): List<SurvivalSlotSummary> {
        var existing = dao.getSlotHeadersOnce()
        if (existing.isEmpty()) {
            val legacy = dao.getSurvivalOnce()
            if (legacy != null && legacy.stateJson.isNotBlank()) {
                val parsedSeed = runCatching { JSONObject(legacy.stateJson).optLong("seed", 0L) }.getOrDefault(0L)
                dao.upsertSlot(
                    SurvivalSlotEntity(
                        slotId = 0,
                        slotName = "Мой мир",
                        seed = parsedSeed,
                        level = legacy.level.coerceAtLeast(1),
                        updatedAtMs = System.currentTimeMillis(),
                        stateJson = legacy.stateJson
                    )
                )
                existing = dao.getSlotHeadersOnce()
            }
        }
        return existing.map { it.toSummary() }
    }

    suspend fun getSavedSummary(): Pair<Boolean, Int> {
        val slots = listSlots()
        val top = slots.firstOrNull()
        return if (top != null) {
            true to top.level
        } else {
            false to 1
        }
    }

    suspend fun load(): SurvivalSaveData? {
        val slots = listSlots()
        val first = slots.firstOrNull()
        if (first != null) {
            return loadSlot(first.slotId)
        }
        val entity = dao.getSurvivalOnce() ?: return null
        if (entity.stateJson.isBlank()) return null
        return runCatching { decodeJson(entity.stateJson) }.getOrNull()
    }

    suspend fun loadSlot(slotId: Int): SurvivalSaveData? {
        val entity = dao.getSlotById(slotId) ?: return null
        if (entity.stateJson.isBlank()) return null
        return runCatching { decodeJson(entity.stateJson) }.getOrNull()
    }

    suspend fun saveToSlot(slotId: Int?, slotName: String?, data: SurvivalSaveData): Int {
        val json = encodeJson(data)
        val now = System.currentTimeMillis()
        val existing = if (slotId != null && slotId > 0) dao.getSlotById(slotId) else null
        val cleanName = slotName?.trim()?.take(24)?.ifEmpty { null }
            ?: existing?.slotName
            ?: "Мир"

        val rowId = dao.upsertSlot(
            SurvivalSlotEntity(
                slotId = existing?.slotId ?: 0,
                slotName = cleanName,
                seed = data.seed,
                level = data.level.coerceAtLeast(1),
                updatedAtMs = now,
                stateJson = json
            )
        )
        // Keep legacy id=1 mirror updated cleanly
        dao.upsertSurvival(
            SurvivalStateEntity(
                id = 1,
                level = data.level.coerceAtLeast(1),
                stateJson = json
            )
        )
        return existing?.slotId ?: rowId.toInt()
    }

    suspend fun renameSlot(slotId: Int, newName: String) {
        val clean = newName.trim().take(24)
        if (clean.isNotEmpty()) {
            dao.renameSlot(slotId, clean, System.currentTimeMillis())
        }
    }

    /**
     * Updates world name, character name, and difficulty metadata on an existing save slot
     * WITHOUT touching or resetting the saved world map, inventory, structures, or progress!
     */
    suspend fun updateSlotMetadata(
        slotId: Int,
        newSlotName: String,
        newCharacterName: String,
        newDifficulty: WorldDifficulty
    ) {
        val existing = dao.getSlotById(slotId) ?: return
        val cleanSlotName = newSlotName.trim().take(24).ifEmpty { existing.slotName }
        val cleanCharName = newCharacterName.trim().take(20).ifEmpty { "Путник" }
        val updatedJson = if (existing.stateJson.isNotBlank()) {
            runCatching {
                val obj = JSONObject(existing.stateJson)
                obj.put("charName", cleanCharName)
                obj.put("mpName", cleanCharName)
                obj.put("diff", newDifficulty.id)
                obj.toString()
            }.getOrDefault(existing.stateJson)
        } else {
            existing.stateJson
        }
        dao.upsertSlot(
            existing.copy(
                slotName = cleanSlotName,
                updatedAtMs = System.currentTimeMillis(),
                stateJson = updatedJson
            )
        )
    }

    suspend fun deleteSlot(slotId: Int) {
        dao.deleteSlotById(slotId)
    }

    suspend fun save(data: SurvivalSaveData) {
        val first = listSlots().firstOrNull()
        saveToSlot(first?.slotId, first?.slotName, data)
    }

    suspend fun getAllSlotsRaw(): List<SurvivalSlotEntity> {
        val headers = listSlots()
        return headers.mapNotNull { h -> dao.getSlotById(h.slotId) }
    }

    suspend fun restoreCloudSlotIfNewer(
        slotName: String,
        seed: Long,
        level: Int,
        updatedAtMs: Long,
        statePayload: String
    ): Boolean {
        if (statePayload.isBlank()) return false
        val decoded = runCatching { decodeJson(statePayload) }.getOrNull() ?: return false
        val headers = listSlots()
        val existingHeader = if (seed != 0L) {
            headers.firstOrNull { it.seed == seed }
        } else {
            headers.firstOrNull { it.slotName == slotName }
        }
        if (existingHeader != null) {
            val shouldReplace = level > existingHeader.level ||
                (level == existingHeader.level && updatedAtMs > existingHeader.updatedAtMs + 2_000L)
            if (!shouldReplace) return false
            dao.upsertSlot(
                SurvivalSlotEntity(
                    slotId = existingHeader.slotId,
                    slotName = slotName.trim().take(24).ifBlank { existingHeader.slotName },
                    seed = if (seed != 0L) seed else decoded.seed,
                    level = level.coerceAtLeast(1),
                    updatedAtMs = updatedAtMs.coerceAtLeast(existingHeader.updatedAtMs),
                    stateJson = statePayload
                )
            )
            return true
        } else {
            dao.upsertSlot(
                SurvivalSlotEntity(
                    slotId = 0,
                    slotName = slotName.trim().take(24).ifBlank { "Мир из облака" },
                    seed = if (seed != 0L) seed else decoded.seed,
                    level = level.coerceAtLeast(1),
                    updatedAtMs = updatedAtMs.coerceAtLeast(System.currentTimeMillis()),
                    stateJson = statePayload
                )
            )
            return true
        }
    }

    suspend fun clear() {
        dao.clearSurvival()
    }

    internal fun encodeJson(data: SurvivalSaveData): String {
        val root = JSONObject()
        // Header metadata fields first so substr(stateJson, 1, 512) captures them reliably
        root.put("seed", data.seed)
        root.put("genVer", data.worldGenVersion)
        root.put("charName", data.characterName)
        root.put("mpName", data.mpName)
        root.put("diff", data.difficulty.id)
        root.put("dir", data.direction.name)
        root.put("ang", data.headAngleRad.toDouble())
        root.put("ug", data.isUnderground)
        if (data.activeDungeonId != null) root.put("actDun", data.activeDungeonId)
        root.put("hp", data.hp.toDouble())
        root.put("hunger", data.hunger.toDouble())
        root.put("energy", data.energy.toDouble())
        root.put("coins", data.coins)
        root.put("level", data.level)
        root.put("xp", data.xp)
        root.put("sp", data.skillPoints)
        root.put("tod", data.timeOfDaySec.toDouble())

        val segArr = JSONArray()
        data.segments.forEach { s ->
            segArr.put(JSONObject().apply { put("x", s.x); put("y", s.y) })
        }
        root.put("segs", segArr)

        val ptsArr = JSONArray()
        data.snakePoints.forEach { p ->
            ptsArr.put(JSONObject().apply { put("x", p.x.toDouble()); put("y", p.y.toDouble()) })
        }
        root.put("pts", ptsArr)

        val skillsObj = JSONObject()
        data.skillLevels.forEach { (k, v) -> skillsObj.put(k.id, v) }
        root.put("skills", skillsObj)

        root.put("inv", encodeSlots(data.inventory))
        root.put("store", encodeSlots(data.baseStorage))

        val structArr = JSONArray()
        data.structures.forEach { st ->
            structArr.put(JSONObject().apply {
                put("id", st.id)
                put("gx", st.gx)
                put("gy", st.gy)
                put("ug", st.isUnderground)
                put("type", st.type.id)
                put("rot", st.rotation)
            })
        }
        root.put("structs", structArr)

        root.put("modNodes", encodeNodes(data.modifiedNodes))
        root.put("dynNodes", encodeNodes(data.dynamicNodes))

        val petsArr = JSONArray()
        data.tamedCreatures.forEach { cr ->
            petsArr.put(JSONObject().apply {
                put("id", cr.id)
                put("kind", cr.kind.name)
                put("x", cr.x.toDouble())
                put("y", cr.y.toDouble())
                put("prod", cr.hasProduce)
                put("ug", cr.isUnderground)
            })
        }
        root.put("pets", petsArr)

        root.put("biomes", JSONArray(data.unlockedBiomes.toList()))
        root.put("recipes", JSONArray(data.unlockedRecipes.toList()))
        root.put("compQuests", JSONArray(data.completedQuests.toList()))

        val qpObj = JSONObject()
        data.questProgress.forEach { (k, v) -> qpObj.put(k, v) }
        root.put("qp", qpObj)

        val dunArr = JSONArray()
        data.dungeons.forEach { d ->
            dunArr.put(JSONObject().apply {
                put("id", d.id)
                put("seed", d.seed)
                put("type", d.type.id)
                put("rx", d.returnSurfaceGx)
                put("ry", d.returnSurfaceGy)
                put("opened", JSONArray(d.openedNodeIds.toList()))
                put("defeated", JSONArray(d.defeatedEnemyIds.toList()))
                put("secrets", JSONArray(d.openedSecrets.toList()))
                put("boss", d.bossDefeated)
                put("puzSolved", d.puzzleSolved)
            })
        }
        root.put("dungeons", dunArr)

        val eqObj = JSONObject()
        data.equipment.forEach { (slot, item) ->
            if (item != null) eqObj.put(slot.id, item.id)
        }
        root.put("equip", eqObj)

        data.craftHoldingSlot?.let { hold ->
            if (!hold.isEmpty && hold.item != null) {
                root.put("craftHold", JSONObject().apply {
                    put("id", hold.item.id)
                    put("c", hold.count)
                })
            }
        }
        root.put("mpCol", data.mpColorArgb)

        val dropArr = JSONArray()
        data.worldDrops.forEach { d ->
            dropArr.put(JSONObject().apply {
                put("id", d.id)
                put("x", d.x.toDouble())
                put("y", d.y.toDouble())
                put("ug", d.isUnderground)
                d.dungeonId?.let { put("dId", it) }
                put("item", d.item.id)
                put("c", d.count)
            })
        }
        root.put("drops", dropArr)

        val chestInvObj = JSONObject()
        data.chestInventories.forEach { (nodeId, slots) ->
            chestInvObj.put(nodeId, encodeSlots(slots))
        }
        root.put("chestInvs", chestInvObj)

        val evoObj = JSONObject()
        data.evolutionLevels.forEach { (k, v) -> if (v > 0) evoObj.put(k, v) }
        root.put("evoLevels", evoObj)
        root.put("trialShrines", JSONArray(data.completedTrialShrines.toList()))
        root.put("weatherId", data.weatherId)
        root.put("weatherInt", data.weatherIntensity.toDouble())

        root.put("expSf64", encodeLongsCompact(data.exploredSurfaceKeys))
        root.put("expUg64", encodeLongsCompact(data.exploredUndergroundKeys))

        val pinsArr = JSONArray()
        data.mapPins.forEach { p ->
            pinsArr.put(JSONObject().apply {
                put("id", p.id)
                put("gx", p.gx)
                put("gy", p.gy)
                put("ug", p.isUnderground)
                put("t", p.titleRu)
                put("c", p.colorArgb)
            })
        }
        root.put("mapPins", pinsArr)

        val furnArr = JSONArray()
        data.furnaces.forEach { f ->
            furnArr.put(JSONObject().apply {
                put("id", f.id)
                f.inputItem?.let { put("inId", it.id) }
                put("inC", f.inputCount)
                f.fuelItem?.let { put("fuId", it.id) }
                put("fuC", f.fuelCount)
                f.outputItem?.let { put("outId", it.id) }
                put("outC", f.outputCount)
                put("bRem", f.burnRemainingSec.toDouble())
                put("bTot", f.burnTotalSec.toDouble())
                put("sProg", f.smeltProgress.toDouble())
                put("sDur", f.smeltDurationSec.toDouble())
            })
        }
        root.put("furnaces", furnArr)
        root.put("unlkDuns", JSONArray(data.unlockedDungeonIds.toList()))
        data.altarPointerTarget?.let { ptr ->
            root.put("altarPtrX", ptr.x)
            root.put("altarPtrY", ptr.y)
        }

        return root.toString()
    }

    private fun encodeSlots(slots: List<InventorySlot>): JSONArray {
        val arr = JSONArray()
        slots.forEach { sl ->
            val o = JSONObject()
            if (sl.item != null && sl.count > 0) {
                o.put("id", sl.item.id)
                o.put("c", sl.count)
            }
            arr.put(o)
        }
        return arr
    }

    private fun encodeNodes(nodes: List<ResourceNode>): JSONArray {
        val arr = JSONArray()
        nodes.forEach { n ->
            arr.put(JSONObject().apply {
                put("id", n.id)
                put("gx", n.gx)
                put("gy", n.gy)
                put("ug", n.isUnderground)
                put("t", n.type.name)
                n.subtypeItem?.let { put("sub", it.id) }
                put("reg", n.regrowthRemainingSec.toDouble())
                put("loot", n.looted)
                if (n.sizeTiles > 1) put("sz", n.sizeTiles)
                if (n.sizeW != n.sizeTiles) put("sw", n.sizeW)
                if (n.sizeH != n.sizeTiles) put("sh", n.sizeH)
                if (n.variant != 0) put("var", n.variant)
                if (n.isScorched) put("sc", true)
            })
        }
        return arr
    }

    internal fun decodeJson(raw: String): SurvivalSaveData {
        val root = JSONObject(raw)
        val seed = root.optLong("seed", 20261215L)
        val worldGenVersion = root.optInt("genVer", 1)
        val dir = runCatching { Direction.valueOf(root.optString("dir", "RIGHT")) }.getOrDefault(Direction.RIGHT)
        val ang = root.optDouble("ang", 0.0).toFloat()
        val isUg = root.optBoolean("ug", false)
        val actDun = if (root.has("actDun")) root.optString("actDun", "").ifEmpty { null } else null
        val hp = root.optDouble("hp", 100.0).toFloat()
        val hunger = root.optDouble("hunger", 100.0).toFloat()
        val energy = root.optDouble("energy", 100.0).toFloat()
        val coins = root.optInt("coins", 15)
        val level = root.optInt("level", 1).coerceAtLeast(1)
        val xp = root.optInt("xp", 0).coerceAtLeast(0)
        val sp = root.optInt("sp", 0).coerceAtLeast(0)
        val tod = root.optDouble("tod", 15.0).toFloat()

        val segArr = root.optJSONArray("segs")
        val segs = ArrayList<GridPos>(segArr?.length() ?: 14)
        if (segArr != null) {
            for (i in 0 until segArr.length()) {
                val o = segArr.optJSONObject(i) ?: continue
                if (o.has("x") && o.has("y")) {
                    segs.add(GridPos(o.optInt("x", 0), o.optInt("y", 0)))
                }
            }
        }

        val ptsArr = root.optJSONArray("pts")
        val pts = ArrayList<SnakePoint>(ptsArr?.length() ?: 0)
        if (ptsArr != null) {
            for (i in 0 until ptsArr.length()) {
                val o = ptsArr.optJSONObject(i) ?: continue
                val x = o.optDouble("x", Double.NaN).toFloat()
                val y = o.optDouble("y", Double.NaN).toFloat()
                if (x.isFinite() && y.isFinite()) {
                    pts.add(SnakePoint(x, y))
                }
            }
        }

        val skills = mutableMapOf<SkillBranch, Int>()
        val skillsObj = root.optJSONObject("skills")
        if (skillsObj != null) {
            SkillBranch.entries.forEach { b ->
                val v = skillsObj.optInt(b.id, 0)
                if (v > 0) skills[b] = v
            }
        }

        val inv = decodeSlots(root.optJSONArray("inv"))
        val store = decodeSlots(root.optJSONArray("store"))

        val structs = mutableListOf<PlacedStructure>()
        val sArr = root.optJSONArray("structs")
        if (sArr != null) {
            for (i in 0 until sArr.length()) {
                val o = sArr.optJSONObject(i) ?: continue
                val itemId = o.optString("type", "")
                val item = SurvivalItemType.fromId(itemId) ?: continue
                val stId = o.optString("id", "").ifBlank { continue }
                structs.add(
                    PlacedStructure(
                        id = stId,
                        gx = o.optInt("gx", 0),
                        gy = o.optInt("gy", 0),
                        isUnderground = o.optBoolean("ug", false),
                        type = item,
                        rotation = o.optInt("rot", 0)
                    )
                )
            }
        }

        val modNodes = decodeNodes(root.optJSONArray("modNodes"))
        val dynNodes = decodeNodes(root.optJSONArray("dynNodes"))

        val pets = mutableListOf<WorldCreature>()
        val pArr = root.optJSONArray("pets")
        if (pArr != null) {
            for (i in 0 until pArr.length()) {
                val o = pArr.optJSONObject(i) ?: continue
                val kind = runCatching { CreatureKind.valueOf(o.optString("kind", "")) }.getOrNull() ?: continue
                val crId = o.optString("id", "").ifBlank { "pet_$i" }
                pets.add(
                    WorldCreature(
                        id = crId,
                        kind = kind,
                        x = o.optDouble("x", 0.0).toFloat(),
                        y = o.optDouble("y", 0.0).toFloat(),
                        vx = 0f,
                        vy = 0f,
                        tamed = true,
                        hasProduce = o.optBoolean("prod", false),
                        isUnderground = o.optBoolean("ug", false)
                    )
                )
            }
        }

        val biomes = mutableSetOf(BiomeType.GREEN_PLAINS.id)
        val bArr = root.optJSONArray("biomes")
        if (bArr != null) {
            for (i in 0 until bArr.length()) {
                val bId = bArr.optString(i, "")
                if (bId.isNotEmpty()) biomes.add(bId)
            }
        }

        val recipes = mutableSetOf<String>()
        val rArr = root.optJSONArray("recipes")
        if (rArr != null) {
            for (i in 0 until rArr.length()) {
                val rId = rArr.optString(i, "")
                if (rId.isNotEmpty()) recipes.add(rId)
            }
        }

        val compQuests = mutableSetOf<String>()
        val qArr = root.optJSONArray("compQuests")
        if (qArr != null) {
            for (i in 0 until qArr.length()) {
                val qId = qArr.optString(i, "")
                if (qId.isNotEmpty()) compQuests.add(qId)
            }
        }

        val qp = mutableMapOf<String, Int>()
        val qpObj = root.optJSONObject("qp")
        if (qpObj != null) {
            val keys = qpObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                qp[k] = qpObj.optInt(k, 0)
            }
        }

        val dungeons = mutableListOf<PersistedDungeonSummary>()
        val dunArr = root.optJSONArray("dungeons")
        if (dunArr != null) {
            for (i in 0 until dunArr.length()) {
                val o = dunArr.optJSONObject(i) ?: continue
                val dId = o.optString("id", "").ifBlank { continue }
                val opened = mutableSetOf<String>()
                o.optJSONArray("opened")?.let { arr ->
                    for (j in 0 until arr.length()) arr.optString(j, "").takeIf { it.isNotEmpty() }?.let { opened.add(it) }
                }
                val defeated = mutableSetOf<String>()
                o.optJSONArray("defeated")?.let { arr ->
                    for (j in 0 until arr.length()) arr.optString(j, "").takeIf { it.isNotEmpty() }?.let { defeated.add(it) }
                }
                val secrets = mutableSetOf<Int>()
                o.optJSONArray("secrets")?.let { arr ->
                    for (j in 0 until arr.length()) {
                        val v = arr.optInt(j, -1)
                        if (v >= 0) secrets.add(v)
                    }
                }
                dungeons.add(
                    PersistedDungeonSummary(
                        id = dId,
                        seed = o.optLong("seed", seed),
                        type = DungeonType.fromId(o.optString("type", "")),
                        returnSurfaceGx = o.optInt("rx", 8),
                        returnSurfaceGy = o.optInt("ry", -6),
                        openedNodeIds = opened,
                        defeatedEnemyIds = defeated,
                        openedSecrets = secrets,
                        bossDefeated = o.optBoolean("boss", false),
                        puzzleSolved = o.optBoolean("puzSolved", false)
                    )
                )
            }
        }

        val eqMap = mutableMapOf<EquipmentSlot, SurvivalItemType?>()
        val eqObj = root.optJSONObject("equip")
        if (eqObj != null) {
            EquipmentSlot.entries.forEach { slot ->
                val id = eqObj.optString(slot.id, "")
                if (id.isNotEmpty()) {
                    SurvivalItemType.fromId(id)?.let { item -> eqMap[slot] = item }
                }
            }
        }

        val holdObj = root.optJSONObject("craftHold")
        val craftHold = if (holdObj != null) {
            val id = holdObj.optString("id", "")
            val c = holdObj.optInt("c", 0)
            val item = if (id.isNotEmpty()) SurvivalItemType.fromId(id) else null
            if (item != null && c > 0) InventorySlot(item, c) else null
        } else null

        val mpName = root.optString("mpName", "Игрок").ifBlank { "Игрок" }
        val mpCol = root.optInt("mpCol", 0xFF47B581.toInt())
        val charName = root.optString("charName", mpName).ifBlank { "Путник" }
        val diff = WorldDifficulty.fromId(root.optString("diff", "normal"))

        val worldDrops = mutableListOf<WorldDropItem>()
        val dArr = root.optJSONArray("drops")
        if (dArr != null) {
            for (i in 0 until dArr.length()) {
                val o = dArr.optJSONObject(i) ?: continue
                val it = SurvivalItemType.fromId(o.optString("item", "")) ?: continue
                val c = o.optInt("c", 1).coerceAtLeast(1)
                worldDrops.add(
                    WorldDropItem(
                        id = o.optString("id", "drop_$i"),
                        x = o.optDouble("x", 0.0).toFloat(),
                        y = o.optDouble("y", 0.0).toFloat(),
                        isUnderground = o.optBoolean("ug", false),
                        dungeonId = o.optString("dId", "").ifEmpty { null },
                        item = it,
                        count = c
                    )
                )
            }
        }

        val chestInvs = mutableMapOf<String, List<InventorySlot>>()
        val ciObj = root.optJSONObject("chestInvs")
        if (ciObj != null) {
            val keys = ciObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val sl = decodeSlots(ciObj.optJSONArray(k))
                if (sl.any { !it.isEmpty }) {
                    chestInvs[k] = sl
                }
            }
        }

        val evoMap = mutableMapOf<String, Int>()
        val evoObj = root.optJSONObject("evoLevels")
        if (evoObj != null) {
            val keys = evoObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = evoObj.optInt(k, 0)
                if (v > 0) evoMap[k] = v
            }
        } else if (skills.isNotEmpty()) {
            skills.forEach { (legacyBranch, lvl) ->
                val matchingEvo = com.example.survival.model.EvolutionBranch.entries.firstOrNull {
                    it.legacySkillBranch == legacyBranch
                }
                if (matchingEvo != null && lvl > 0) {
                    val nodes = EvolutionTreeCatalog.byBranch(matchingEvo)
                    if (nodes.isNotEmpty()) {
                        evoMap[nodes[0].id] = lvl.coerceAtMost(nodes[0].maxLevel)
                    }
                    if (lvl > 2 && nodes.size > 1) {
                        evoMap[nodes[1].id] = (lvl - 2).coerceAtMost(nodes[1].maxLevel)
                    }
                }
            }
        }

        val trialShrines = mutableSetOf<String>()
        root.optJSONArray("trialShrines")?.let { arr ->
            for (i in 0 until arr.length()) {
                arr.optString(i, "").takeIf { it.isNotEmpty() }?.let { trialShrines.add(it) }
            }
        }
        val wId = root.optString("weatherId", "CLEAR").ifBlank { "CLEAR" }
        val wInt = root.optDouble("weatherInt", 0.0).toFloat().coerceIn(0f, 1f)

        val expSf = ArrayList<Long>()
        val expSf64 = root.optString("expSf64", "")
        if (expSf64.isNotEmpty()) {
            expSf.addAll(decodeLongsCompact(expSf64))
        } else {
            root.optJSONArray("expSf")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val v = arr.optLong(i, Long.MIN_VALUE)
                    if (v != Long.MIN_VALUE) expSf.add(v)
                }
            }
        }
        val expUg = ArrayList<Long>()
        val expUg64 = root.optString("expUg64", "")
        if (expUg64.isNotEmpty()) {
            expUg.addAll(decodeLongsCompact(expUg64))
        } else {
            root.optJSONArray("expUg")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val v = arr.optLong(i, Long.MIN_VALUE)
                    if (v != Long.MIN_VALUE) expUg.add(v)
                }
            }
        }

        val pins = ArrayList<MapPin>()
        root.optJSONArray("mapPins")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                pins.add(
                    MapPin(
                        id = o.optString("id", "pin_$i"),
                        gx = o.optInt("gx", 0),
                        gy = o.optInt("gy", 0),
                        isUnderground = o.optBoolean("ug", false),
                        titleRu = o.optString("t", "Метка"),
                        colorArgb = o.optInt("c", 0xFFFFD54F.toInt())
                    )
                )
            }
        }

        val furnaces = ArrayList<FurnaceState>()
        root.optJSONArray("furnaces")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val fId = o.optString("id", "").ifBlank { continue }
                val inIt = o.optString("inId", "").let { if (it.isNotEmpty()) SurvivalItemType.fromId(it) else null }
                val fuIt = o.optString("fuId", "").let { if (it.isNotEmpty()) SurvivalItemType.fromId(it) else null }
                val outIt = o.optString("outId", "").let { if (it.isNotEmpty()) SurvivalItemType.fromId(it) else null }
                furnaces.add(
                    FurnaceState(
                        id = fId,
                        inputItem = inIt,
                        inputCount = o.optInt("inC", 0),
                        fuelItem = fuIt,
                        fuelCount = o.optInt("fuC", 0),
                        outputItem = outIt,
                        outputCount = o.optInt("outC", 0),
                        burnRemainingSec = o.optDouble("bRem", 0.0).toFloat(),
                        burnTotalSec = o.optDouble("bTot", 0.0).toFloat(),
                        smeltProgress = o.optDouble("sProg", 0.0).toFloat(),
                        smeltDurationSec = o.optDouble("sDur", 3.0).toFloat().coerceAtLeast(0.5f)
                    )
                )
            }
        }

        val unlockedDungeons = mutableSetOf<String>()
        root.optJSONArray("unlkDuns")?.let { arr ->
            for (i in 0 until arr.length()) {
                arr.optString(i, "").takeIf { it.isNotEmpty() }?.let { unlockedDungeons.add(it) }
            }
        }
        // Backward compatibility: dungeons already visited/persisted in pre-10.0 saves remain unlocked
        dungeons.forEach { unlockedDungeons.add(it.id) }
        val altarPtr = if (root.has("altarPtrX") && root.has("altarPtrY")) {
            GridPos(root.optInt("altarPtrX"), root.optInt("altarPtrY"))
        } else null

        return SurvivalSaveData(
            seed = seed,
            segments = segs.ifEmpty { (0 until 14).map { GridPos(-it, 0) } },
            snakePoints = pts,
            headAngleRad = ang,
            direction = dir,
            isUnderground = isUg,
            activeDungeonId = actDun,
            hp = hp,
            hunger = hunger,
            energy = energy,
            coins = coins,
            level = level,
            xp = xp,
            skillPoints = sp,
            skillLevels = skills,
            timeOfDaySec = tod,
            inventory = inv,
            baseStorage = store,
            structures = structs,
            modifiedNodes = modNodes,
            dynamicNodes = dynNodes,
            tamedCreatures = pets,
            unlockedBiomes = biomes,
            unlockedRecipes = recipes,
            questProgress = qp,
            completedQuests = compQuests,
            dungeons = dungeons,
            equipment = eqMap,
            craftHoldingSlot = craftHold,
            mpName = mpName,
            mpColorArgb = mpCol,
            characterName = charName,
            difficulty = diff,
            worldDrops = worldDrops,
            chestInventories = chestInvs,
            evolutionLevels = evoMap,
            completedTrialShrines = trialShrines,
            weatherId = wId,
            weatherIntensity = wInt,
            exploredSurfaceKeys = expSf,
            exploredUndergroundKeys = expUg,
            mapPins = pins,
            furnaces = furnaces,
            worldGenVersion = worldGenVersion,
            unlockedDungeonIds = unlockedDungeons,
            altarPointerTarget = altarPtr
        )
    }

    private fun decodeSlots(arr: JSONArray?): List<InventorySlot> {
        if (arr == null) return emptyList()
        val list = ArrayList<InventorySlot>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i)
            val id = o?.optString("id", "") ?: ""
            val c = o?.optInt("c", 0) ?: 0
            val item = if (id.isNotEmpty()) SurvivalItemType.fromId(id) else null
            if (item != null && c > 0) {
                list.add(InventorySlot(item, c))
            } else {
                list.add(InventorySlot())
            }
        }
        return list
    }

    private fun decodeNodes(arr: JSONArray?): List<ResourceNode> {
        if (arr == null) return emptyList()
        val list = ArrayList<ResourceNode>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val type = runCatching { ResourceNodeType.valueOf(o.optString("t", "")) }.getOrNull() ?: continue
            val nodeId = o.optString("id", "").ifBlank { continue }
            val sub = o.optString("sub", "").let { if (it.isNotEmpty()) SurvivalItemType.fromId(it) else null }
            val sz = o.optInt("sz", 1).coerceIn(1, 5)
            val sw = o.optInt("sw", sz).coerceIn(1, 5)
            val sh = o.optInt("sh", sz).coerceIn(1, 5)
            list.add(
                ResourceNode(
                    id = nodeId,
                    gx = o.optInt("gx", 0),
                    gy = o.optInt("gy", 0),
                    isUnderground = o.optBoolean("ug", false),
                    type = type,
                    subtypeItem = sub,
                    regrowthRemainingSec = o.optDouble("reg", 0.0).toFloat(),
                    looted = o.optBoolean("loot", false),
                    sizeTiles = sz,
                    isScorched = o.optBoolean("sc", false),
                    sizeW = sw,
                    sizeH = sh,
                    variant = o.optInt("var", 0)
                )
            )
        }
        return list
    }

    private fun encodeLongsCompact(longs: List<Long>): String {
        if (longs.isEmpty()) return ""
        val raw = ByteArray(longs.size * 8)
        val bb = ByteBuffer.wrap(raw)
        for (v in longs) bb.putLong(v)
        val deflater = Deflater(Deflater.BEST_SPEED)
        deflater.setInput(raw)
        deflater.finish()
        val baos = ByteArrayOutputStream(raw.size / 2)
        val buf = ByteArray(4096)
        while (!deflater.finished()) {
            val n = deflater.deflate(buf)
            if (n <= 0) break
            baos.write(buf, 0, n)
        }
        deflater.end()
        return base64Encode(baos.toByteArray())
    }

    private fun decodeLongsCompact(encoded: String): List<Long> {
        if (encoded.isEmpty()) return emptyList()
        return runCatching {
            val compressed = base64Decode(encoded)
            val inflater = Inflater()
            inflater.setInput(compressed)
            val baos = ByteArrayOutputStream(compressed.size * 2)
            val buf = ByteArray(4096)
            while (!inflater.finished()) {
                val n = inflater.inflate(buf)
                if (n <= 0) break
                baos.write(buf, 0, n)
            }
            inflater.end()
            val bytes = baos.toByteArray()
            val count = bytes.size / 8
            val bb = ByteBuffer.wrap(bytes)
            val out = ArrayList<Long>(count)
            repeat(count) { out.add(bb.getLong()) }
            out
        }.getOrDefault(emptyList())
    }

    private fun base64Encode(data: ByteArray): String {
        val alphabet = BASE64_CHARS
        val sb = StringBuilder(((data.size + 2) / 3) * 4)
        var i = 0
        while (i < data.size) {
            val b0 = data[i].toInt() and 0xFF
            val has1 = i + 1 < data.size
            val has2 = i + 2 < data.size
            val b1 = if (has1) data[i + 1].toInt() and 0xFF else 0
            val b2 = if (has2) data[i + 2].toInt() and 0xFF else 0
            val triple = (b0 shl 16) or (b1 shl 8) or b2
            sb.append(alphabet[(triple ushr 18) and 0x3F])
            sb.append(alphabet[(triple ushr 12) and 0x3F])
            sb.append(if (has1) alphabet[(triple ushr 6) and 0x3F] else '=')
            sb.append(if (has2) alphabet[triple and 0x3F] else '=')
            i += 3
        }
        return sb.toString()
    }

    private fun base64Decode(str: String): ByteArray {
        val clean = str.trimEnd('=')
        val out = ByteArray((clean.length * 3) / 4)
        var outIdx = 0
        var i = 0
        while (i < str.length) {
            val c0 = base64Val(str[i])
            val c1 = if (i + 1 < str.length) base64Val(str[i + 1]) else 0
            val c2c = if (i + 2 < str.length) str[i + 2] else '='
            val c3c = if (i + 3 < str.length) str[i + 3] else '='
            val c2 = if (c2c == '=') 0 else base64Val(c2c)
            val c3 = if (c3c == '=') 0 else base64Val(c3c)
            val triple = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3
            if (outIdx < out.size) out[outIdx++] = ((triple ushr 16) and 0xFF).toByte()
            if (c2c != '=' && outIdx < out.size) out[outIdx++] = ((triple ushr 8) and 0xFF).toByte()
            if (c3c != '=' && outIdx < out.size) out[outIdx++] = (triple and 0xFF).toByte()
            i += 4
        }
        return out
    }

    private fun base64Val(ch: Char): Int = when (ch) {
        in 'A'..'Z' -> ch - 'A'
        in 'a'..'z' -> ch - 'a' + 26
        in '0'..'9' -> ch - '0' + 52
        '+' -> 62
        '/' -> 63
        else -> 0
    }

    companion object {
        private const val BASE64_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    }
}
