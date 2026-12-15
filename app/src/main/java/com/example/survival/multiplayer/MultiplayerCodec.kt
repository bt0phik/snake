package com.example.survival.multiplayer

import com.example.survival.engine.PersistedDungeonSummary
import com.example.survival.model.ArmorMaterialTier
import com.example.survival.model.CreatureKind
import com.example.survival.model.DungeonEnemy
import com.example.survival.model.DungeonEntranceStyle
import com.example.survival.model.DungeonType
import com.example.survival.model.EnemyKind
import com.example.survival.model.InventorySlot
import com.example.survival.model.PlacedStructure
import com.example.survival.model.RemotePlayerState
import com.example.survival.model.ResourceNode
import com.example.survival.model.ResourceNodeType
import com.example.survival.model.SnakePoint
import com.example.survival.model.SurvivalItemType
import com.example.survival.model.TradeOfferEntry
import com.example.survival.model.WorldCreature
import com.example.survival.model.WorldDropItem
import org.json.JSONArray
import org.json.JSONObject

object MultiplayerCodec {

    fun encodePlayerState(p: RemotePlayerState): JSONObject = JSONObject().apply {
        put("id", p.playerId)
        put("name", p.name)
        put("col", p.colorArgb)
        put("ang", p.headAngleRad.toDouble())
        put("hp", p.hp.toDouble())
        put("mhp", p.maxHp.toDouble())
        put("lvl", p.level)
        put("ug", p.isUnderground)
        if (p.timestampMs > 0L) put("ts", p.timestampMs)
        if (p.dungeonId != null) put("dun", p.dungeonId)
        if (p.armorTier != null) put("arm", p.armorTier.name)
        val arr = JSONArray()
        p.snakePoints.forEach { pt ->
            arr.put(JSONObject().apply {
                put("x", pt.x.toDouble())
                put("y", pt.y.toDouble())
            })
        }
        put("pts", arr)
    }

    fun decodePlayerState(o: JSONObject): RemotePlayerState {
        val ptsArr = o.optJSONArray("pts")
        val pts = ArrayList<SnakePoint>(ptsArr?.length() ?: 0)
        if (ptsArr != null) {
            for (i in 0 until ptsArr.length()) {
                val p = ptsArr.optJSONObject(i) ?: continue
                pts.add(SnakePoint(p.optDouble("x", 0.0).toFloat(), p.optDouble("y", 0.0).toFloat()))
            }
        }
        val arm = o.optString("arm", "").let { name ->
            if (name.isNotEmpty()) runCatching { ArmorMaterialTier.valueOf(name) }.getOrNull() else null
        }
        return RemotePlayerState(
            playerId = o.optString("id"),
            name = o.optString("name", "Игрок"),
            colorArgb = o.optInt("col", LanProtocol.PRESET_PLAYER_COLORS[1]),
            snakePoints = pts,
            headAngleRad = o.optDouble("ang", 0.0).toFloat(),
            hp = o.optDouble("hp", 100.0).toFloat(),
            maxHp = o.optDouble("mhp", 100.0).toFloat(),
            level = o.optInt("lvl", 1),
            isUnderground = o.optBoolean("ug", false),
            dungeonId = o.optString("dun", "").ifEmpty { null },
            armorTier = arm,
            timestampMs = o.optLong("ts", 0L)
        )
    }

    fun encodeNode(n: ResourceNode): JSONObject = JSONObject().apply {
        put("id", n.id)
        put("gx", n.gx)
        put("gy", n.gy)
        put("ug", n.isUnderground)
        put("t", n.type.name)
        n.subtypeItem?.let { put("sub", it.id) }
        put("reg", n.regrowthRemainingSec.toDouble())
        put("loot", n.looted)
        n.dungeonType?.let { put("dt", it.id) }
        n.entranceStyle?.let { put("es", it.name) }
        if (n.sizeTiles > 1) put("sz", n.sizeTiles)
        if (n.sizeW != n.sizeTiles) put("sw", n.sizeW)
        if (n.sizeH != n.sizeTiles) put("sh", n.sizeH)
        if (n.variant != 0) put("var", n.variant)
        if (n.isScorched) put("sc", true)
    }

    fun decodeNode(o: JSONObject): ResourceNode? {
        val type = runCatching { ResourceNodeType.valueOf(o.getString("t")) }.getOrNull() ?: return null
        val sub = o.optString("sub", "").let { if (it.isNotEmpty()) SurvivalItemType.fromId(it) else null }
        val dt = o.optString("dt", "").let { if (it.isNotEmpty()) DungeonType.fromId(it) else null }
        val es = o.optString("es", "").let { if (it.isNotEmpty()) runCatching { DungeonEntranceStyle.valueOf(it) }.getOrNull() else null }
        val sz = o.optInt("sz", 1).coerceIn(1, 5)
        val sw = o.optInt("sw", sz).coerceIn(1, 5)
        val sh = o.optInt("sh", sz).coerceIn(1, 5)
        return ResourceNode(
            id = o.getString("id"),
            gx = o.getInt("gx"),
            gy = o.getInt("gy"),
            isUnderground = o.optBoolean("ug", false),
            type = type,
            subtypeItem = sub,
            regrowthRemainingSec = o.optDouble("reg", 0.0).toFloat(),
            looted = o.optBoolean("loot", false),
            dungeonType = dt,
            entranceStyle = es,
            sizeTiles = sz,
            isScorched = o.optBoolean("sc", false),
            sizeW = sw,
            sizeH = sh,
            variant = o.optInt("var", 0)
        )
    }

    fun encodeCreature(c: WorldCreature): JSONObject = JSONObject().apply {
        put("id", c.id)
        put("k", c.kind.name)
        put("x", c.x.toDouble())
        put("y", c.y.toDouble())
        put("vx", c.vx.toDouble())
        put("vy", c.vy.toDouble())
        if (c.tamed) put("tm", true)
        if (c.hasProduce) put("pr", true)
        if (c.isUnderground) put("ug", true)
    }

    fun decodeCreature(o: JSONObject): WorldCreature? {
        val kind = runCatching { CreatureKind.valueOf(o.optString("k", "")) }.getOrNull() ?: return null
        val id = o.optString("id", "")
        if (id.isEmpty()) return null
        return WorldCreature(
            id = id,
            kind = kind,
            x = o.optDouble("x", 0.0).toFloat(),
            y = o.optDouble("y", 0.0).toFloat(),
            vx = o.optDouble("vx", 0.0).toFloat(),
            vy = o.optDouble("vy", 0.0).toFloat(),
            tamed = o.optBoolean("tm", false),
            hasProduce = o.optBoolean("pr", false),
            isUnderground = o.optBoolean("ug", false)
        )
    }

    fun encodeWorldDrop(d: WorldDropItem): JSONObject = JSONObject().apply {
        put("id", d.id)
        put("x", d.x.toDouble())
        put("y", d.y.toDouble())
        put("ug", d.isUnderground)
        d.dungeonId?.let { put("dun", it) }
        put("it", d.item.id)
        put("c", d.count)
    }

    fun decodeWorldDrop(o: JSONObject): WorldDropItem? {
        val item = SurvivalItemType.fromId(o.optString("it", "")) ?: return null
        val id = o.optString("id", "")
        val count = o.optInt("c", 0)
        if (id.isEmpty() || count <= 0) return null
        return WorldDropItem(
            id = id,
            x = o.optDouble("x", 0.0).toFloat(),
            y = o.optDouble("y", 0.0).toFloat(),
            isUnderground = o.optBoolean("ug", false),
            dungeonId = o.optString("dun", "").ifEmpty { null },
            item = item,
            count = count,
            spawnTime = -5f
        )
    }

    fun encodeStructure(st: PlacedStructure): JSONObject = JSONObject().apply {
        put("id", st.id)
        put("gx", st.gx)
        put("gy", st.gy)
        put("ug", st.isUnderground)
        put("type", st.type.id)
        put("rot", st.rotation)
    }

    fun decodeStructure(o: JSONObject): PlacedStructure? {
        val item = SurvivalItemType.fromId(o.optString("type", "")) ?: return null
        return PlacedStructure(
            id = o.getString("id"),
            gx = o.getInt("gx"),
            gy = o.getInt("gy"),
            isUnderground = o.optBoolean("ug", false),
            type = item,
            rotation = o.optInt("rot", 0)
        )
    }

    fun encodeSlots(slots: List<InventorySlot>): JSONArray {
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

    fun decodeSlots(arr: JSONArray?): List<InventorySlot> {
        if (arr == null) return emptyList()
        val list = ArrayList<InventorySlot>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i)
            val id = o?.optString("id", "") ?: ""
            val c = o?.optInt("c", 0) ?: 0
            val item = if (id.isNotEmpty()) SurvivalItemType.fromId(id) else null
            if (item != null && c > 0) list.add(InventorySlot(item, c)) else list.add(InventorySlot())
        }
        return list
    }

    fun encodeDungeonSummary(d: PersistedDungeonSummary): JSONObject = JSONObject().apply {
        put("id", d.id)
        put("seed", d.seed)
        put("type", d.type.id)
        put("rx", d.returnSurfaceGx)
        put("ry", d.returnSurfaceGy)
        put("opened", JSONArray(d.openedNodeIds.toList()))
        put("defeated", JSONArray(d.defeatedEnemyIds.toList()))
        put("secrets", JSONArray(d.openedSecrets.toList()))
        put("boss", d.bossDefeated)
        put("ps", d.puzzleSolved)
    }

    fun decodeDungeonSummary(o: JSONObject): PersistedDungeonSummary {
        val opened = mutableSetOf<String>()
        o.optJSONArray("opened")?.let { a -> for (i in 0 until a.length()) opened.add(a.getString(i)) }
        val defeated = mutableSetOf<String>()
        o.optJSONArray("defeated")?.let { a -> for (i in 0 until a.length()) defeated.add(a.getString(i)) }
        val secrets = mutableSetOf<Int>()
        o.optJSONArray("secrets")?.let { a -> for (i in 0 until a.length()) secrets.add(a.getInt(i)) }
        return PersistedDungeonSummary(
            id = o.getString("id"),
            seed = o.getLong("seed"),
            type = DungeonType.fromId(o.optString("type", "")),
            returnSurfaceGx = o.optInt("rx", 8),
            returnSurfaceGy = o.optInt("ry", -6),
            openedNodeIds = opened,
            defeatedEnemyIds = defeated,
            openedSecrets = secrets,
            bossDefeated = o.optBoolean("boss", false),
            puzzleSolved = o.optBoolean("ps", false)
        )
    }

    fun encodeEnemy(e: DungeonEnemy): JSONObject = JSONObject().apply {
        put("id", e.id)
        put("kind", e.kind.name)
        put("x", e.x.toDouble())
        put("y", e.y.toDouble())
        put("hp", e.hp.toDouble())
        put("mhp", e.maxHp.toDouble())
        put("hf", e.hurtFlashSec.toDouble())
        put("ph", e.phase)
        put("mb", e.isMiniBoss)
    }

    fun decodeEnemy(o: JSONObject): DungeonEnemy? {
        val kind = runCatching { EnemyKind.valueOf(o.getString("kind")) }.getOrNull() ?: return null
        return DungeonEnemy(
            id = o.getString("id"),
            kind = kind,
            x = o.getDouble("x").toFloat(),
            y = o.getDouble("y").toFloat(),
            hp = o.optDouble("hp", kind.maxHp.toDouble()).toFloat(),
            maxHp = o.optDouble("mhp", kind.maxHp.toDouble()).toFloat(),
            hurtFlashSec = o.optDouble("hf", 0.0).toFloat(),
            phase = o.optInt("ph", 1),
            isMiniBoss = o.optBoolean("mb", kind.name.startsWith("MINIBOSS_"))
        )
    }

    fun encodeTradeEntries(entries: List<TradeOfferEntry>): JSONArray {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.item.id)
                put("c", e.count)
            })
        }
        return arr
    }

    fun decodeTradeEntries(arr: JSONArray?): List<TradeOfferEntry> {
        if (arr == null) return emptyList()
        val list = ArrayList<TradeOfferEntry>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val item = SurvivalItemType.fromId(o.optString("id", "")) ?: continue
            val c = o.optInt("c", 0)
            if (c > 0) list.add(TradeOfferEntry(item, c))
        }
        return list
    }
}
