package com.example.survival.data

import com.example.data.SurvivalDao
import com.example.data.SurvivalSlotEntity
import com.example.data.SurvivalStateEntity
import com.example.model.BiomeType
import com.example.model.Direction
import com.example.model.GridPos
import com.example.survival.engine.PersistedDungeonSummary
import com.example.survival.model.CreatureKind
import com.example.survival.model.DungeonType
import com.example.survival.model.EquipmentSlot
import com.example.survival.model.EvolutionTreeCatalog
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
    val mapPins: List<MapPin> = emptyList()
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

    val slotsFlow: Flow<List<SurvivalSlotSummary>> = dao.observeSlots().map { list ->
        list.map { it.toSummary() }
    }

    private fun SurvivalSlotEntity.toSummary(): SurvivalSlotSummary {
        val parsed = runCatching { JSONObject(stateJson) }.getOrNull()
        val resolvedSeed = if (seed != 0L) seed else parsed?.optLong("seed", 0L) ?: 0L
        val charName = parsed?.optString("charName", "Путник")?.ifBlank { "Путник" } ?: "Путник"
        val diff = WorldDifficulty.fromId(parsed?.optString("diff", "normal") ?: "normal")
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

    suspend fun listSlots(): List<SurvivalSlotSummary> {
        var existing = dao.getSlotsOnce()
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
                existing = dao.getSlotsOnce()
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

    suspend fun clear() {
        dao.clearSurvival()
    }

    internal fun encodeJson(data: SurvivalSaveData): String {
        val root = JSONObject()
        root.put("seed", data.seed)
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
        root.put("mpName", data.mpName)
        root.put("mpCol", data.mpColorArgb)
        root.put("charName", data.characterName)
        root.put("diff", data.difficulty.id)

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

        val expSfArr = JSONArray()
        data.exploredSurfaceKeys.take(40_000).forEach { expSfArr.put(it) }
        root.put("expSf", expSfArr)
        val expUgArr = JSONArray()
        data.exploredUndergroundKeys.take(25_000).forEach { expUgArr.put(it) }
        root.put("expUg", expUgArr)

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
            })
        }
        return arr
    }

    internal fun decodeJson(raw: String): SurvivalSaveData {
        val root = JSONObject(raw)
        val seed = root.getLong("seed")
        val dir = runCatching { Direction.valueOf(root.getString("dir")) }.getOrDefault(Direction.RIGHT)
        val ang = root.optDouble("ang", 0.0).toFloat()
        val isUg = root.optBoolean("ug", false)
        val actDun = if (root.has("actDun")) root.optString("actDun", "").ifEmpty { null } else null
        val hp = root.optDouble("hp", 100.0).toFloat()
        val hunger = root.optDouble("hunger", 100.0).toFloat()
        val energy = root.optDouble("energy", 100.0).toFloat()
        val coins = root.optInt("coins", 15)
        val level = root.optInt("level", 1)
        val xp = root.optInt("xp", 0)
        val sp = root.optInt("sp", 0)
        val tod = root.optDouble("tod", 15.0).toFloat()

        val segArr = root.optJSONArray("segs")
        val segs = ArrayList<GridPos>(segArr?.length() ?: 14)
        if (segArr != null) {
            for (i in 0 until segArr.length()) {
                val o = segArr.getJSONObject(i)
                segs.add(GridPos(o.getInt("x"), o.getInt("y")))
            }
        }

        val ptsArr = root.optJSONArray("pts")
        val pts = ArrayList<SnakePoint>(ptsArr?.length() ?: 0)
        if (ptsArr != null) {
            for (i in 0 until ptsArr.length()) {
                val o = ptsArr.getJSONObject(i)
                pts.add(SnakePoint(o.getDouble("x").toFloat(), o.getDouble("y").toFloat()))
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
                val o = sArr.getJSONObject(i)
                val item = SurvivalItemType.fromId(o.getString("type")) ?: continue
                structs.add(
                    PlacedStructure(
                        id = o.getString("id"),
                        gx = o.getInt("gx"),
                        gy = o.getInt("gy"),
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
                val o = pArr.getJSONObject(i)
                val kind = runCatching { CreatureKind.valueOf(o.getString("kind")) }.getOrNull() ?: continue
                pets.add(
                    WorldCreature(
                        id = o.getString("id"),
                        kind = kind,
                        x = o.getDouble("x").toFloat(),
                        y = o.getDouble("y").toFloat(),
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
            for (i in 0 until bArr.length()) biomes.add(bArr.getString(i))
        }

        val recipes = mutableSetOf<String>()
        val rArr = root.optJSONArray("recipes")
        if (rArr != null) {
            for (i in 0 until rArr.length()) recipes.add(rArr.getString(i))
        }

        val compQuests = mutableSetOf<String>()
        val qArr = root.optJSONArray("compQuests")
        if (qArr != null) {
            for (i in 0 until qArr.length()) compQuests.add(qArr.getString(i))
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
                val o = dunArr.getJSONObject(i)
                val opened = mutableSetOf<String>()
                o.optJSONArray("opened")?.let { arr -> for (j in 0 until arr.length()) opened.add(arr.getString(j)) }
                val defeated = mutableSetOf<String>()
                o.optJSONArray("defeated")?.let { arr -> for (j in 0 until arr.length()) defeated.add(arr.getString(j)) }
                val secrets = mutableSetOf<Int>()
                o.optJSONArray("secrets")?.let { arr -> for (j in 0 until arr.length()) secrets.add(arr.getInt(j)) }
                dungeons.add(
                    PersistedDungeonSummary(
                        id = o.getString("id"),
                        seed = o.getLong("seed"),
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
            // Migrate legacy skill levels seamlessly into tier-1/2 evolution nodes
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
            for (i in 0 until arr.length()) trialShrines.add(arr.getString(i))
        }
        val wId = root.optString("weatherId", "CLEAR").ifBlank { "CLEAR" }
        val wInt = root.optDouble("weatherInt", 0.0).toFloat().coerceIn(0f, 1f)

        val expSf = ArrayList<Long>()
        root.optJSONArray("expSf")?.let { arr ->
            for (i in 0 until arr.length()) expSf.add(arr.getLong(i))
        }
        val expUg = ArrayList<Long>()
        root.optJSONArray("expUg")?.let { arr ->
            for (i in 0 until arr.length()) expUg.add(arr.getLong(i))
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
            mapPins = pins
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
            val o = arr.getJSONObject(i)
            val type = runCatching { ResourceNodeType.valueOf(o.getString("t")) }.getOrNull() ?: continue
            val sub = o.optString("sub", "").let { if (it.isNotEmpty()) SurvivalItemType.fromId(it) else null }
            list.add(
                ResourceNode(
                    id = o.getString("id"),
                    gx = o.getInt("gx"),
                    gy = o.getInt("gy"),
                    isUnderground = o.optBoolean("ug", false),
                    type = type,
                    subtypeItem = sub,
                    regrowthRemainingSec = o.optDouble("reg", 0.0).toFloat(),
                    looted = o.optBoolean("loot", false)
                )
            )
        }
        return list
    }
}
