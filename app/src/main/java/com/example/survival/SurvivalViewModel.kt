package com.example.survival

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.SoundEngine
import com.example.model.BiomeType
import com.example.model.Direction
import com.example.model.FloatingParticle
import com.example.model.GridPos
import com.example.model.packPos
import com.example.survival.data.SurvivalRepository
import com.example.survival.data.SurvivalSaveData
import com.example.survival.engine.SurvivalInventoryHelper
import com.example.survival.engine.SurvivalMovementEngine
import com.example.survival.engine.SurvivalWorldManager
import com.example.survival.model.CraftRecipe
import com.example.survival.model.DayPhase
import com.example.survival.model.FoodEffectType
import com.example.survival.model.InventorySlot
import com.example.survival.model.MerchantNpc
import com.example.survival.model.MerchantOffer
import com.example.survival.model.PlacedStructure
import com.example.survival.model.ResourceNode
import com.example.survival.model.ResourceNodeType
import com.example.survival.model.SkillBranch
import com.example.survival.model.SurvivalBuffState
import com.example.survival.model.SurvivalHudNotice
import com.example.survival.model.SurvivalItemType
import com.example.survival.model.SurvivalMinimapPoint
import com.example.survival.model.SurvivalPanel
import com.example.survival.model.SurvivalQuest
import com.example.survival.model.SurvivalRenderState
import com.example.survival.model.WeatherType
import com.example.world.WorldNoise
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

class SurvivalViewModel(
    private val survivalRepo: SurvivalRepository
) : ViewModel() {

    private val soundEngine = SoundEngine()
    private val world = SurvivalWorldManager()
    private val random = Random(System.currentTimeMillis())

    private val _renderState = MutableStateFlow(SurvivalRenderState())
    val renderState: StateFlow<SurvivalRenderState> = _renderState.asStateFlow()

    private val _particles = MutableStateFlow<List<FloatingParticle>>(emptyList())
    val particles: StateFlow<List<FloatingParticle>> = _particles.asStateFlow()

    private val _hasSave = MutableStateFlow(false)
    val hasSave: StateFlow<Boolean> = _hasSave.asStateFlow()

    private val _savedLevel = MutableStateFlow(1)
    val savedLevel: StateFlow<Int> = _savedLevel.asStateFlow()

    private var loopJob: Job? = null
    private val activeParticles = ArrayList<FloatingParticle>(96)

    // Core mutable simulation state
    private var segments = mutableListOf(GridPos(0, 0), GridPos(-1, 0), GridPos(-2, 0), GridPos(-3, 0))
    private var prevSegments = segments.toMutableList()
    private var currentDir = Direction.RIGHT
    private var pendingDir: Direction? = null
    private var moveProgress = 1f
    private var isStopped = false
    private var isReversing = false
    private var isCreepSlow = false
    private var cameraX = 0f
    private var cameraY = 0f
    private var elapsedTime = 0f
    private var isUnderground = false

    private var hunger = 100f
    private var energy = 100f
    private var coins = 15
    private var level = 1
    private var xp = 0
    private var skillPoints = 0
    private val skillLevels = mutableMapOf<SkillBranch, Int>()
    private var buffs = SurvivalBuffState()
    private var timeOfDaySec = 25f // 0..180 cycle -> starts Morning
    private var weather = WeatherType.CLEAR
    private var weatherTimer = 45f
    private var eventTimer = 38f
    private var trapTimer = 0f
    private var autoSaveTimer = 0f

    private val inventory = MutableList(20) { InventorySlot() }
    private val baseStorage = MutableList(24) { InventorySlot() }
    private val unlockedRecipes = mutableSetOf<String>()
    private val unlockedBiomes = mutableSetOf(BiomeType.GREEN_PLAINS.id)
    private val questProgress = mutableMapOf<String, Int>()
    private val completedQuests = mutableSetOf<String>()

    private var buildModeItem: SurvivalItemType? = null
    private var buildRotation = 0
    private var openPanel = SurvivalPanel.NONE
    private var hideHud = false
    private var isPaused = false
    private var activeNotice: SurvivalHudNotice? = null
    private var noticeTimer = 0f

    init {
        viewModelScope.launch {
            val (saved, lvl) = survivalRepo.getSavedSummary()
            _hasSave.value = saved
            _savedLevel.value = lvl
        }
    }

    fun getTileArgb(gx: Int, gy: Int): Int =
        if (isUnderground) world.undergroundTileArgb(gx, gy) else world.surfaceTileArgb(gx, gy)

    fun startOrContinueSurvival(forceNewWorld: Boolean = false) {
        viewModelScope.launch {
            val save = if (forceNewWorld) null else survivalRepo.load()
            if (save != null) {
                applySaveData(save)
            } else {
                initFreshSurvivalWorld()
            }
            isPaused = false
            openPanel = SurvivalPanel.NONE
            buildModeItem = null
            publishRenderState()
            startLoop()
        }
    }

    fun pauseAndExit() {
        loopJob?.cancel()
        loopJob = null
        persistNow()
        _renderState.update { it.copy(isActive = false, isPaused = false) }
    }

    fun setPaused(paused: Boolean) {
        isPaused = paused
        if (paused) persistNow()
        publishRenderState()
    }

    fun toggleHideHud() {
        hideHud = !hideHud
        publishRenderState()
    }

    fun openPanel(panel: SurvivalPanel) {
        soundEngine.playUiClick()
        openPanel = if (openPanel == panel) SurvivalPanel.NONE else panel
        publishRenderState()
    }

    fun toggleStop() {
        isStopped = !isStopped
        if (isStopped) isReversing = false
        publishRenderState()
    }

    fun toggleReverse() {
        isReversing = !isReversing
        if (isReversing) isStopped = false
        publishRenderState()
    }

    fun toggleCreepSlow() {
        isCreepSlow = !isCreepSlow
        publishRenderState()
    }

    fun onDirectionInput(dir: Direction) {
        if (isPaused) return
        if (isStopped) {
            isStopped = false
        }
        if (isReversing) {
            // In reverse gear, directional swipe steers tail orientation or clears reverse
            pendingDir = dir
            return
        }
        if (!dir.isOpposite(currentDir)) {
            pendingDir = dir
        } else if (segments.size > 1 && segments[0].move(dir) != segments[1]) {
            pendingDir = dir
        }
    }

    private fun initFreshSurvivalWorld() {
        val newSeed = random.nextLong() xor System.nanoTime()
        world.reset(newSeed)
        segments = mutableListOf(GridPos(0, 0), GridPos(-1, 0), GridPos(-2, 0), GridPos(-3, 0))
        prevSegments = segments.toMutableList()
        currentDir = Direction.RIGHT
        pendingDir = null
        moveProgress = 1f
        isStopped = false
        isReversing = false
        isCreepSlow = false
        cameraX = 0f
        cameraY = 0f
        isUnderground = false
        hunger = 100f
        energy = 100f
        coins = 20
        level = 1
        xp = 0
        skillPoints = 1
        skillLevels.clear()
        buffs = SurvivalBuffState()
        timeOfDaySec = 25f
        weather = WeatherType.CLEAR
        inventory.clear()
        repeat(20) { inventory.add(InventorySlot()) }
        baseStorage.clear()
        repeat(24) { baseStorage.add(InventorySlot()) }
        // Starter survival supplies
        SurvivalInventoryHelper.addItem(inventory, 20, SurvivalItemType.RED_APPLE, 3)
        SurvivalInventoryHelper.addItem(inventory, 20, SurvivalItemType.BERRY, 4)
        SurvivalInventoryHelper.addItem(inventory, 20, SurvivalItemType.TORCH, 2)
        unlockedRecipes.clear()
        unlockedBiomes.clear()
        unlockedBiomes.add(BiomeType.GREEN_PLAINS.id)
        questProgress.clear()
        completedQuests.clear()

        world.markExploredAround(0, 0, discoveryRadius(), false)
        world.ensureCreaturesAround(segments.first(), false, random)
        world.ensureMerchantNearby(segments.first(), false, random)
        showNotice("Добро пожаловать в Выживание!", "Окружайте деревья и камни телом, стройте базу", Color(0xFF4F9D7A))
        persistNow()
    }

    private fun applySaveData(save: SurvivalSaveData) {
        world.reset(save.seed)
        segments = save.segments.toMutableList()
        prevSegments = save.segments.toMutableList()
        currentDir = save.direction
        pendingDir = null
        isUnderground = save.isUnderground
        hunger = save.hunger
        energy = save.energy
        coins = save.coins
        level = save.level
        xp = save.xp
        skillPoints = save.skillPoints
        skillLevels.clear()
        skillLevels.putAll(save.skillLevels)
        timeOfDaySec = save.timeOfDaySec

        val gatherer = skillLevels[SkillBranch.GATHERER] ?: 0
        val cap = SurvivalInventoryHelper.effectiveCapacity(save.inventory, gatherer, 20)
        inventory.clear()
        inventory.addAll(save.inventory)
        SurvivalInventoryHelper.normalizeSlots(inventory, cap)

        baseStorage.clear()
        baseStorage.addAll(save.baseStorage)
        SurvivalInventoryHelper.normalizeSlots(baseStorage, storageCapacity())

        save.structures.forEach { st ->
            world.structures[world.keyAt(st.isUnderground, st.gx, st.gy)] = st
        }
        save.modifiedNodes.forEach { n -> world.nodeOverrides[n.id] = n }
        save.dynamicNodes.forEach { n -> world.dynamicNodes[n.id] = n }
        save.tamedCreatures.forEach { cr -> world.creatures.add(SurvivalWorldManager.WorldCreatureWrapper(cr)) }

        unlockedBiomes.clear()
        unlockedBiomes.addAll(save.unlockedBiomes)
        unlockedRecipes.clear()
        unlockedRecipes.addAll(save.unlockedRecipes)
        questProgress.clear()
        questProgress.putAll(save.questProgress)
        completedQuests.clear()
        completedQuests.addAll(save.completedQuests)

        val head = segments.first()
        cameraX = head.x.toFloat()
        cameraY = head.y.toFloat()
        world.markExploredAround(head.x, head.y, discoveryRadius(), isUnderground)
        world.ensureCreaturesAround(head, isUnderground, random)
        world.ensureMerchantNearby(head, isUnderground, random)
    }

    private fun startLoop() {
        loopJob?.cancel()
        loopJob = viewModelScope.launch {
            var lastNs = System.nanoTime()
            while (isActive && _renderState.value.isActive) {
                val now = System.nanoTime()
                val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNs = now
                if (!isPaused && openPanel == SurvivalPanel.NONE) {
                    tickSimulation(dt)
                }
                delay(16L)
            }
        }
    }

    private fun tickSimulation(dt: Float) {
        elapsedTime += dt
        if (activeNotice != null) {
            noticeTimer -= dt
            if (noticeTimer <= 0f) activeNotice = null
        }

        // Day-Night Cycle (180s full cycle)
        timeOfDaySec = (timeOfDaySec + dt) % 180f

        // Gentle hunger & energy simulation
        val hungerDrain = if (isStopped) 0.12f else 0.30f
        hunger = (hunger - hungerDrain * dt).coerceIn(0f, 100f)
        if (isStopped) {
            energy = (energy + 6.5f * dt).coerceIn(0f, 100f)
        } else {
            energy = (energy + 1.2f * dt).coerceIn(0f, 100f)
        }

        // Buff countdowns
        buffs = SurvivalBuffState(
            hasteRemainingSec = (buffs.hasteRemainingSec - dt).coerceAtLeast(0f),
            speedRemainingSec = (buffs.speedRemainingSec - dt).coerceAtLeast(0f),
            coldShieldRemainingSec = (buffs.coldShieldRemainingSec - dt).coerceAtLeast(0f)
        )

        // Weather & Random Events
        weatherTimer -= dt
        if (weatherTimer <= 0f) {
            advanceWeatherForCurrentBiome()
            weatherTimer = 38f + random.nextFloat() * 25f
        }
        eventTimer -= dt
        if (eventTimer <= 0f) {
            triggerRandomWorldEvent()
            eventTimer = 45f + random.nextFloat() * 35f
        }

        // Resource Traps periodic harvest
        trapTimer += dt
        if (trapTimer >= 12f) {
            trapTimer = 0f
            tickResourceTraps()
        }

        // Regrowth for depleted stumps/crops & creature AI
        tickRegrowthAndCreatures(dt)

        // Movement stepping
        if (!isStopped) {
            val baseSpeed = when {
                isCreepSlow -> 2.75f
                isReversing -> 3.6f
                else -> 5.0f
            }
            val buffMult = if (buffs.speedRemainingSec > 0f) 1.38f else 1.0f
            val weatherMult = if (weather == WeatherType.SNOW && !hasColdProtection() && !isUnderground) 0.84f else 1.0f
            moveProgress += baseSpeed * buffMult * weatherMult * dt
            while (moveProgress >= 1f) {
                moveProgress -= 1f
                stepSnake()
            }
        } else {
            moveProgress = 1f
        }

        // Smooth camera follow
        val head = segments.first()
        val prevHead = prevSegments.first()
        val t = moveProgress.coerceIn(0f, 1f)
        val hx = prevHead.x + (head.x - prevHead.x) * t
        val hy = prevHead.y + (head.y - prevHead.y) * t
        val lerpAlpha = 1f - kotlin.math.exp(-9f * dt)
        cameraX += (hx - cameraX) * lerpAlpha
        cameraY += (hy - cameraY) * lerpAlpha

        // Enclosure Mining Check around snake body
        tickEnclosureHarvest(dt)

        // Ambient particles & particle physics
        updateParticles(dt)

        autoSaveTimer += dt
        if (autoSaveTimer >= 25f) {
            autoSaveTimer = 0f
            persistNow()
        }

        publishRenderState()
    }

    private fun stepSnake() {
        val nextDir = pendingDir
        pendingDir = null

        if (isReversing) {
            val rev = SurvivalMovementEngine.computeReverseStep(segments, currentDir) { gx, gy ->
                world.isMovementBlocked(gx, gy, isUnderground)
            }
            if (rev != null) {
                prevSegments = segments.toMutableList()
                segments = rev.toMutableList()
            }
            return
        }

        if (nextDir != null && !nextDir.isOpposite(currentDir)) {
            currentDir = nextDir
        }

        val head = segments.first()
        val nextHead = head.move(currentDir)
        if (world.isMovementBlocked(nextHead.x, nextHead.y, isUnderground)) {
            // Gentle stop against obstacles instead of instant death in Survival!
            isStopped = true
            return
        }
        // Prevent slithering directly into own neck
        if (segments.size > 1 && segments[1] == nextHead) {
            return
        }

        prevSegments = segments.toMutableList()
        segments.add(0, nextHead)
        segments.removeAt(segments.lastIndex)

        world.markExploredAround(nextHead.x, nextHead.y, discoveryRadius(), isUnderground)
        world.ensureCreaturesAround(nextHead, isUnderground, random)
        world.ensureMerchantNearby(nextHead, isUnderground, random)

        // Discover new surface biome
        if (!isUnderground) {
            val biome = world.surfaceBiomeAt(nextHead.x, nextHead.y)
            if (biome.id !in unlockedBiomes) {
                unlockedBiomes.add(biome.id)
                addXp(30)
                advanceQuest("explore_biomes", 1, absolute = unlockedBiomes.size)
                showNotice("Новый биом: ${biome.titleRu}", biome.subtitleRu, biome.accentColor)
                soundEngine.playNewBiome()
            }
        }

        // Auto-collect touch-gatherable nodes
        val touchNode = world.getNodeAt(nextHead.x, nextHead.y, isUnderground)
        if (touchNode != null && !touchNode.type.requiresLoop && !touchNode.looted &&
            touchNode.regrowthRemainingSec <= 0f &&
            touchNode.type != ResourceNodeType.UNDERGROUND_ENTRANCE &&
            touchNode.type != ResourceNodeType.UNDERGROUND_EXIT &&
            touchNode.type != ResourceNodeType.CHEST_LOOT &&
            touchNode.type != ResourceNodeType.STUMP
        ) {
            collectTouchNode(touchNode)
        }
    }

    private fun tickEnclosureHarvest(dt: Float) {
        val head = segments.first()
        val nearbyNodes = world.getNodesInArea(head.x - 10, head.x + 10, head.y - 10, head.y + 10, isUnderground)
        val surroundedIds = SurvivalMovementEngine.findSurroundedNodeIds(segments, nearbyNodes)
        if (surroundedIds.isEmpty()) return

        val hasPick = SurvivalInventoryHelper.countItem(inventory, SurvivalItemType.WOOD_PICK) > 0
        val gathererLvl = skillLevels[SkillBranch.GATHERER] ?: 0
        val hungerFactor = if (hunger < 20f) 0.65f else 1f
        val energyFactor = if (energy < 15f) 0.72f else 1f
        val hasteFactor = if (buffs.hasteRemainingSec > 0f) 1.5f else 1f
        val pickFactor = if (hasPick) 1.35f else 1f
        val speedMult = (1f + gathererLvl * 0.22f) * hungerFactor * energyFactor * hasteFactor * pickFactor

        for (node in nearbyNodes) {
            if (node.id in surroundedIds) {
                energy = (energy - 3.2f * dt).coerceAtLeast(0f)
                val nextProg = node.harvestProgress + (dt / node.type.harvestDurationSec) * speedMult
                if (nextProg >= 1f) {
                    completeNodeHarvest(node)
                } else {
                    world.nodeOverrides[node.id] = node.copy(harvestProgress = nextProg)
                    if (random.nextFloat() < 0.35f) {
                        spawnBurst(node.gx.toFloat(), node.gy.toFloat(), node.type.primaryColor, 2)
                    }
                }
            }
        }
    }

    private fun completeNodeHarvest(node: ResourceNode) {
        val gatherer = skillLevels[SkillBranch.GATHERER] ?: 0
        val bonus = if (gatherer > 0 && random.nextFloat() < gatherer * 0.25f) 1 else 0
        val baseCount = when (node.type) {
            ResourceNodeType.TREE, ResourceNodeType.CACTUS_TREE, ResourceNodeType.MAGIC_TREE, ResourceNodeType.MUSHROOM_TREE -> 3
            ResourceNodeType.METEORITE -> 4
            else -> 2
        } + bonus

        val rewardItem = node.subtypeItem ?: SurvivalItemType.WOOD
        giveItemWithFeedback(rewardItem, baseCount)

        // Chance for extra drops (coal with stone, seeds with trees, fibers with mushrooms)
        if (node.type == ResourceNodeType.TREE || node.type == ResourceNodeType.MUSHROOM_TREE) {
            val talisman = SurvivalInventoryHelper.countItem(inventory, SurvivalItemType.FOREST_TALISMAN) > 0
            if (random.nextFloat() < (if (talisman) 0.65f else 0.30f)) {
                giveItemWithFeedback(SurvivalItemType.BERRY_SEEDS, 1)
            }
            if (node.type == ResourceNodeType.MUSHROOM_TREE) {
                giveItemWithFeedback(SurvivalItemType.MUSHROOM_FIBER, 1)
            }
        } else if (node.type == ResourceNodeType.ROCK && random.nextFloat() < 0.35f) {
            giveItemWithFeedback(SurvivalItemType.COAL, 1)
        } else if (node.type == ResourceNodeType.METEORITE) {
            giveItemWithFeedback(SurvivalItemType.ENERGY_SHARD, 2)
            coins += 15
        }

        // Convert tree to stump or mark depleted with gentle regrowth
        val updated = if (node.type == ResourceNodeType.TREE || node.type == ResourceNodeType.MAGIC_TREE || node.type == ResourceNodeType.MUSHROOM_TREE) {
            node.copy(type = ResourceNodeType.STUMP, harvestProgress = 0f, regrowthRemainingSec = 75f)
        } else {
            node.copy(looted = true, harvestProgress = 0f, regrowthRemainingSec = 85f)
        }
        world.nodeOverrides[node.id] = updated
        spawnBurst(node.gx.toFloat(), node.gy.toFloat(), rewardItem.primaryColor, 12)
        soundEngine.playDiscovery()
        addXp(14)

        if (rewardItem == SurvivalItemType.WOOD) {
            advanceQuest("gather_wood", baseCount)
        }
    }

    private fun collectTouchNode(node: ResourceNode) {
        val item = node.subtypeItem ?: when (node.type) {
            ResourceNodeType.PLANTED_CROP -> SurvivalItemType.BERRY
            ResourceNodeType.CARROT_PATCH -> SurvivalItemType.CARROT
            ResourceNodeType.SAND_MOUND -> SurvivalItemType.SAND
            ResourceNodeType.ICE_SHARD -> SurvivalItemType.ICE
            ResourceNodeType.FLOWER_PATCH -> SurvivalItemType.FLOWER_DYE
            ResourceNodeType.MUSHROOM_PICK -> SurvivalItemType.MUSHROOM
            ResourceNodeType.GLOW_MUSHROOM_PICK -> SurvivalItemType.GLOW_MUSHROOM
            else -> SurvivalItemType.BERRY
        }
        val extra = if ((skillLevels[SkillBranch.MAGE] ?: 0) > 0 && item == SurvivalItemType.MAGIC_ESSENCE) 1 else 0
        giveItemWithFeedback(item, 1 + extra)
        if (node.type == ResourceNodeType.FLOWER_PATCH && random.nextFloat() < 0.35f) {
            giveItemWithFeedback(SurvivalItemType.FLOWER_SEEDS, 1)
        }
        world.nodeOverrides[node.id] = node.copy(looted = true, regrowthRemainingSec = 65f)
        spawnBurst(node.gx.toFloat(), node.gy.toFloat(), item.primaryColor, 8)
        soundEngine.playAppleCollect(com.example.model.AppleType.RED)
        addXp(6)
        if (item == SurvivalItemType.GLOW_MUSHROOM || item == SurvivalItemType.MUSHROOM) {
            advanceQuest("gather_mushrooms", 1)
        }
    }

    fun performContextAction() {
        val head = segments.first()
        val front = head.move(currentDir)

        // 1. Check nearby tame/feed creature or collect pet produce
        val nearCreature = world.creatures.firstOrNull {
            it.data.isUnderground == isUnderground &&
                hypot(it.data.x - head.x, it.data.y - head.y) <= 2.3f
        }
        if (nearCreature != null) {
            if (nearCreature.data.tamed && nearCreature.data.hasProduce) {
                nearCreature.data = nearCreature.data.copy(hasProduce = false, produceTimer = 25f)
                giveItemWithFeedback(nearCreature.data.kind.produceItem, 1)
                addXp(10)
                publishRenderState()
                return
            }
            if (!nearCreature.data.tamed) {
                val food = listOf(
                    nearCreature.data.kind.tameFood,
                    SurvivalItemType.BERRY,
                    SurvivalItemType.CARROT,
                    SurvivalItemType.RED_APPLE,
                    SurvivalItemType.MUSHROOM
                ).firstOrNull { SurvivalInventoryHelper.countItem(inventory, it) > 0 }
                if (food != null) {
                    SurvivalInventoryHelper.removeItem(inventory, food, 1)
                    nearCreature.data = nearCreature.data.copy(tamed = true, hasProduce = true)
                    showNotice("Питомец приручён!", "${nearCreature.data.kind.titleRu} теперь ваш друг", Color(0xFFFF85B3))
                    soundEngine.playDiscovery()
                    addXp(25)
                    advanceQuest("tame_pet", 1)
                    persistNow()
                    publishRenderState()
                    return
                }
            }
        }

        // 2. Check nearby Merchant
        val npc = findNearestMerchant(head)
        if (npc != null) {
            openPanel = SurvivalPanel.MERCHANT
            publishRenderState()
            return
        }

        // 3. Check Cave Entrance / Exit or Treasure Chest on head or front
        val candidates = listOf(head, front)
        for (p in candidates) {
            val node = world.getNodeAt(p.x, p.y, isUnderground) ?: continue
            when (node.type) {
                ResourceNodeType.UNDERGROUND_ENTRANCE -> {
                    isUnderground = true
                    world.markExploredAround(p.x, p.y, discoveryRadius(), true)
                    world.ensureCreaturesAround(p, true, random)
                    advanceQuest("visit_cave", 1)
                    showNotice("Спуск в подземелье", "Используйте факелы и ищите руду!", Color(0xFF42E2D8))
                    persistNow()
                    publishRenderState()
                    return
                }
                ResourceNodeType.UNDERGROUND_EXIT -> {
                    isUnderground = false
                    world.markExploredAround(p.x, p.y, discoveryRadius(), false)
                    showNotice("Возвращение на поверхность", "Свежий воздух!", Color(0xFF4F9D7A))
                    persistNow()
                    publishRenderState()
                    return
                }
                ResourceNodeType.CHEST_LOOT -> if (!node.looted) {
                    world.nodeOverrides[node.id] = node.copy(looted = true)
                    val bonusCoins = 18 + random.nextInt(15)
                    coins += bonusCoins
                    giveItemWithFeedback(SurvivalItemType.CRYSTAL, 1)
                    giveItemWithFeedback(SurvivalItemType.GOLDEN_APPLE, 1)
                    showNotice("Сокровище найдено!", "+$bonusCoins монет и редкие находки", Color(0xFFFFD54F))
                    soundEngine.playDiscovery()
                    addXp(30)
                    advanceQuest("find_ruins", 1)
                    persistNow()
                    publishRenderState()
                    return
                }
                else -> Unit
            }
        }

        // 4. Nearby Base Structures (Bed -> sleep until morning, Workbench/Campfire -> craft, Chest -> inventory)
        if (isNearStructureType(head, SurvivalItemType.BED)) {
            timeOfDaySec = 15f // Morning!
            energy = 100f
            hunger = (hunger - 5f).coerceAtLeast(15f)
            showNotice("Доброе утро!", "Энергия полностью восстановлена", Color(0xFFFFD580))
            soundEngine.playNewBiome()
            persistNow()
            publishRenderState()
            return
        }
        if (isNearStructureType(head, SurvivalItemType.WORKBENCH) || isNearStructureType(head, SurvivalItemType.CAMPFIRE)) {
            openPanel = SurvivalPanel.CRAFTING
            publishRenderState()
            return
        }
        if (isNearStructureType(head, SurvivalItemType.CHEST) || isNearStructureType(head, SurvivalItemType.IMPROVED_CHEST)) {
            openPanel = SurvivalPanel.INVENTORY
            publishRenderState()
        }
    }

    fun useOrEquipSlot(slotIndex: Int) {
        if (slotIndex !in inventory.indices) return
        val slot = inventory[slotIndex]
        val item = slot.item ?: return

        if (item.isPlaceable) {
            buildModeItem = item
            openPanel = SurvivalPanel.NONE
            publishRenderState()
            return
        }

        if (item.category == com.example.survival.model.ItemCategory.SEEDS) {
            val target = segments.first().move(currentDir)
            if (!world.isMovementBlocked(target.x, target.y, isUnderground) && world.getNodeAt(target.x, target.y, isUnderground) == null) {
                val yieldItem = when (item) {
                    SurvivalItemType.BERRY_SEEDS -> SurvivalItemType.BERRY
                    SurvivalItemType.FLOWER_SEEDS -> SurvivalItemType.FLOWER_DYE
                    else -> SurvivalItemType.GLOW_MUSHROOM
                }
                val id = world.keyAt(isUnderground, target.x, target.y)
                world.dynamicNodes[id] = ResourceNode(id, target.x, target.y, isUnderground, ResourceNodeType.PLANTED_CROP, yieldItem, regrowthRemainingSec = 20f)
                consumeAtSlot(slotIndex, 1)
                showNotice("Посажено!", "Скоро вырастет урожай", Color(0xFF66BA7E))
                openPanel = SurvivalPanel.NONE
                publishRenderState()
            }
            return
        }

        if (item.hungerRestore > 0f || item.energyRestore > 0f || item.foodEffect != FoodEffectType.NONE) {
            hunger = (hunger + item.hungerRestore).coerceIn(0f, 100f)
            energy = (energy + item.energyRestore).coerceIn(0f, 100f)
            val mageBonus = 1f + (skillLevels[SkillBranch.MAGE] ?: 0) * 0.25f
            when (item.foodEffect) {
                FoodEffectType.HASTE_MINING -> buffs = buffs.copy(hasteRemainingSec = item.effectDurationSec * mageBonus)
                FoodEffectType.SPEED_BOOST -> buffs = buffs.copy(speedRemainingSec = item.effectDurationSec * mageBonus)
                FoodEffectType.COLD_SHIELD -> buffs = buffs.copy(coldShieldRemainingSec = item.effectDurationSec * mageBonus)
                FoodEffectType.NONE -> Unit
            }
            consumeAtSlot(slotIndex, 1)
            soundEngine.playAppleCollect(com.example.model.AppleType.GOLDEN)
            showNotice("Вкусно!", item.titleRu, item.primaryColor)
            publishRenderState()
        }
    }

    private fun consumeAtSlot(idx: Int, amount: Int) {
        val cur = inventory[idx]
        val rem = cur.count - amount
        inventory[idx] = if (rem > 0) cur.copy(count = rem) else InventorySlot()
    }

    fun dropSlot(slotIndex: Int) {
        if (slotIndex in inventory.indices && !inventory[slotIndex].isEmpty) {
            inventory[slotIndex] = InventorySlot()
            publishRenderState()
        }
    }

    fun swapSlots(fromIdx: Int, toIdx: Int) {
        SurvivalInventoryHelper.swapOrMergeSlots(inventory, fromIdx, toIdx)
        publishRenderState()
    }

    fun sortInventory() {
        SurvivalInventoryHelper.sortSlots(inventory, currentInventoryCapacity())
        publishRenderState()
    }

    fun transferToStorage(slotIndex: Int) {
        if (slotIndex !in inventory.indices) return
        val sl = inventory[slotIndex]
        val item = sl.item ?: return
        val added = SurvivalInventoryHelper.addItem(baseStorage, storageCapacity(), item, sl.count)
        if (added > 0) {
            consumeAtSlot(slotIndex, added)
            publishRenderState()
        }
    }

    fun withdrawFromStorage(storageIndex: Int) {
        if (storageIndex !in baseStorage.indices) return
        val sl = baseStorage[storageIndex]
        val item = sl.item ?: return
        val added = SurvivalInventoryHelper.addItem(inventory, currentInventoryCapacity(), item, sl.count)
        if (added > 0) {
            val rem = sl.count - added
            baseStorage[storageIndex] = if (rem > 0) sl.copy(count = rem) else InventorySlot()
            publishRenderState()
        }
    }

    fun craftRecipe(recipe: CraftRecipe) {
        val head = segments.first()
        val nearWb = isNearStructureType(head, SurvivalItemType.WORKBENCH)
        val nearFire = isNearStructureType(head, SurvivalItemType.CAMPFIRE)
        if (!SurvivalInventoryHelper.canCraft(recipe, inventory, nearWb, nearFire, level, unlockedRecipes, skillLevels)) {
            return
        }
        val builderLvl = skillLevels[SkillBranch.BUILDER] ?: 0
        for ((item, qty) in recipe.ingredients) {
            val eff = SurvivalInventoryHelper.effectiveIngredientCount(recipe, qty, builderLvl)
            SurvivalInventoryHelper.removeItem(inventory, item, eff)
        }
        giveItemWithFeedback(recipe.output, recipe.outputCount)
        soundEngine.playDiscovery()
        addXp(16)
        if (recipe.output == SurvivalItemType.WORKBENCH) {
            advanceQuest("craft_workbench", 1)
        }
        persistNow()
        publishRenderState()
    }

    fun rotateBuild() {
        buildRotation = (buildRotation + 1) % 4
        publishRenderState()
    }

    fun exitBuildMode() {
        buildModeItem = null
        publishRenderState()
    }

    fun placeBuilding() {
        val item = buildModeItem ?: return
        val target = segments.first().move(currentDir)
        if (!canPlaceAt(target)) return
        if (!SurvivalInventoryHelper.removeItem(inventory, item, 1)) {
            buildModeItem = null
            publishRenderState()
            return
        }
        val key = world.keyAt(isUnderground, target.x, target.y)
        world.structures[key] = PlacedStructure(key, target.x, target.y, isUnderground, item, buildRotation)
        spawnBurst(target.x.toFloat(), target.y.toFloat(), item.primaryColor, 10)
        soundEngine.playUiClick()
        val builderXp = 12 + (skillLevels[SkillBranch.BUILDER] ?: 0) * 4
        addXp(builderXp)
        advanceQuest("build_walls", 1)

        if (SurvivalInventoryHelper.countItem(inventory, item) <= 0) {
            buildModeItem = null
        }
        persistNow()
        publishRenderState()
    }

    fun dismantleStructureInFront() {
        val target = segments.first().move(currentDir)
        val key = world.keyAt(isUnderground, target.x, target.y)
        val existing = world.structures.remove(key) ?: return
        giveItemWithFeedback(existing.type, 1)
        soundEngine.playUiClick()
        persistNow()
        publishRenderState()
    }

    fun upgradeSkill(branch: SkillBranch) {
        if (skillPoints <= 0) return
        val cur = skillLevels[branch] ?: 0
        if (cur >= 5) return
        skillPoints--
        skillLevels[branch] = cur + 1
        val cap = currentInventoryCapacity()
        SurvivalInventoryHelper.normalizeSlots(inventory, cap)
        soundEngine.playDiscovery()
        persistNow()
        publishRenderState()
    }

    fun executeTrade(offer: MerchantOffer) {
        if (offer.sellSourceItem != null) {
            if (SurvivalInventoryHelper.removeItem(inventory, offer.sellSourceItem, offer.sellSourceCount)) {
                coins += offer.sellCoinsReward
                soundEngine.playDiscovery()
                showNotice("Продано!", "+${offer.sellCoinsReward} монет", Color(0xFFFFD54F))
            }
        } else {
            if (coins >= offer.costCoins) {
                coins -= offer.costCoins
                giveItemWithFeedback(offer.rewardItem, offer.rewardCount)
                soundEngine.playDiscovery()
                showNotice("Куплено!", offer.rewardItem.titleRu, offer.rewardItem.primaryColor)
            }
        }
        persistNow()
        publishRenderState()
    }

    private fun canPlaceAt(pos: GridPos): Boolean {
        if (segments.any { it == pos }) return false
        if (world.getStructureAt(pos.x, pos.y, isUnderground) != null) return false
        val node = world.getNodeAt(pos.x, pos.y, isUnderground)
        return node == null || !node.type.blocksMovement || node.looted
    }

    private fun giveItemWithFeedback(item: SurvivalItemType, count: Int) {
        val added = SurvivalInventoryHelper.addItem(inventory, currentInventoryCapacity(), item, count)
        if (added > 0 && openPanel == SurvivalPanel.NONE) {
            showNotice("+${added} ${item.titleRu}", item.category.titleRu, item.primaryColor)
        }
    }

    private fun addXp(amount: Int) {
        xp += amount
        var req = xpNeeded(level)
        while (xp >= req) {
            xp -= req
            level++
            skillPoints++
            coins += 10
            showNotice("Уровень $level!", "+1 очко навыков и +10 монет", Color(0xFF4F9D7A))
            soundEngine.playDiscovery()
            req = xpNeeded(level)
        }
    }

    private fun xpNeeded(lvl: Int): Int = 80 + (lvl - 1) * 45

    private fun advanceQuest(id: String, delta: Int, absolute: Int? = null) {
        if (id in completedQuests) return
        val next = absolute ?: ((questProgress[id] ?: 0) + delta)
        questProgress[id] = next
        val def = buildQuests().firstOrNull { it.id == id } ?: return
        if (next >= def.target) {
            completedQuests.add(id)
            coins += def.rewardCoins
            addXp(def.rewardXp)
            showNotice("Задание выполнено!", "${def.titleRu} (+${def.rewardCoins} монет)", Color(0xFFFFD54F))
        }
    }

    private fun buildQuests(): List<SurvivalQuest> = listOf(
        questItem("gather_wood", "Лесоруб", "Собрать 20 древесины", 20, 15, 40),
        questItem("gather_mushrooms", "Грибник", "Найти 3 гриба", 3, 12, 30),
        questItem("explore_biomes", "Первооткрыватель", "Открыть 3 биома", 3, 20, 50),
        questItem("build_walls", "Первая база", "Построить 4 элемента базы", 4, 20, 45),
        questItem("craft_workbench", "Мастерская", "Создать верстак", 1, 25, 50),
        questItem("visit_cave", "Спелеолог", "Спуститься в пещеру", 1, 25, 50),
        questItem("tame_pet", "Друг зверей", "Приручить животное", 1, 30, 60),
        questItem("find_ruins", "Искатель кладов", "Открыть древний сундук", 1, 35, 70)
    )

    private fun questItem(id: String, t: String, d: String, target: Int, coins: Int, xp: Int): SurvivalQuest {
        val prog = (questProgress[id] ?: 0).coerceAtMost(target)
        return SurvivalQuest(id, t, d, target, prog, coins, xp, id in completedQuests)
    }

    private fun tickRegrowthAndCreatures(dt: Float) {
        // Regrowth timers on dynamic & overridden nodes
        val iter = world.nodeOverrides.entries.iterator()
        while (iter.hasNext()) {
            val e = iter.next()
            val n = e.value
            if (n.regrowthRemainingSec > 0f) {
                val rem = n.regrowthRemainingSec - dt
                if (rem <= 0f) {
                    if (n.type == ResourceNodeType.STUMP) {
                        iter.remove() // Restores original tree!
                    } else if (n.type == ResourceNodeType.PLANTED_CROP) {
                        e.setValue(n.copy(regrowthRemainingSec = 0f, looted = false))
                    } else {
                        iter.remove()
                    }
                } else {
                    e.setValue(n.copy(regrowthRemainingSec = rem))
                }
            }
        }

        // Autonomous peaceful creatures
        val head = segments.first()
        for (wrapper in world.creatures) {
            val cr = wrapper.data
            if (cr.isUnderground != isUnderground) continue
            var prod = cr.produceTimer
            var hasProd = cr.hasProduce
            if (cr.tamed && !hasProd) {
                prod -= dt
                if (prod <= 0f) {
                    hasProd = true
                }
            }
            val dist = hypot(cr.x - head.x, cr.y - head.y)
            var vx = cr.vx
            var vy = cr.vy
            var rest = cr.restTimer
            if (rest > 0f) {
                rest -= dt
                vx = 0f
                vy = 0f
            } else {
                if (!cr.tamed && dist < 3.2f && !isStopped) {
                    // Gently hop away from moving snake
                    val awayX = (cr.x - head.x) / dist.coerceAtLeast(0.5f)
                    val awayY = (cr.y - head.y) / dist.coerceAtLeast(0.5f)
                    vx = awayX * 1.45f
                    vy = awayY * 1.45f
                } else if (cr.tamed && dist > 6f) {
                    // Tamed pet gently stays near player
                    vx = ((head.x - cr.x) / dist) * 1.3f
                    vy = ((head.y - cr.y) / dist) * 1.3f
                } else if (random.nextFloat() < 0.02f) {
                    if (random.nextFloat() < 0.35f) {
                        rest = 1.5f + random.nextFloat() * 2f
                    } else {
                        vx = (random.nextFloat() - 0.5f) * 1.1f
                        vy = (random.nextFloat() - 0.5f) * 1.1f
                    }
                }
            }
            val nx = cr.x + vx * dt
            val ny = cr.y + vy * dt
            val blocked = world.isMovementBlocked(nx.roundToInt(), ny.roundToInt(), isUnderground)
            wrapper.data = cr.copy(
                x = if (blocked) cr.x else nx,
                y = if (blocked) cr.y else ny,
                vx = if (blocked) -vx else vx,
                vy = if (blocked) -vy else vy,
                restTimer = rest,
                hasProduce = hasProd,
                produceTimer = prod
            )
        }
    }

    private fun tickResourceTraps() {
        val traps = world.structures.values.filter { it.type == SurvivalItemType.RESOURCE_TRAP }
        for (trap in traps) {
            val roll = random.nextFloat()
            val item = when {
                roll < 0.45f -> SurvivalItemType.WOOD
                roll < 0.75f -> SurvivalItemType.STONE
                else -> SurvivalItemType.BERRY
            }
            SurvivalInventoryHelper.addItem(inventory, currentInventoryCapacity(), item, 1)
        }
    }

    private fun advanceWeatherForCurrentBiome() {
        val biome = currentBiomeAtHead()
        val prevWeather = weather
        weather = when {
            isUnderground -> WeatherType.CLEAR
            biome == BiomeType.DESERT -> if (random.nextFloat() < 0.38f) WeatherType.SANDSTORM else WeatherType.CLEAR
            biome == BiomeType.ICE_LANDS -> if (random.nextFloat() < 0.50f) WeatherType.SNOW else WeatherType.LIGHT_WIND
            biome == BiomeType.ENCHANTED_FOREST || biome == BiomeType.MUSHROOM_WASTES ->
                if (random.nextFloat() < 0.42f) WeatherType.MAGIC_RAIN else WeatherType.FOG
            else -> when (random.nextInt(5)) {
                0 -> WeatherType.RAIN
                1 -> WeatherType.LIGHT_WIND
                2 -> WeatherType.FOG
                else -> WeatherType.CLEAR
            }
        }

        // Weather aftermath spawns bonus resources nearby!
        val head = segments.first()
        if ((prevWeather == WeatherType.RAIN || prevWeather == WeatherType.STORM) && weather == WeatherType.CLEAR) {
            spawnBonusNodeNear(head, ResourceNodeType.MUSHROOM_PICK, SurvivalItemType.MUSHROOM)
            showNotice("После дождя", "Поблизости выросли свежие грибы", Color(0xFF66BA7E))
        } else if (prevWeather == WeatherType.SNOW && weather != WeatherType.SNOW) {
            spawnBonusNodeNear(head, ResourceNodeType.ICE_SHARD, SurvivalItemType.FROST_CRYSTAL)
            showNotice("После снегопада", "Появились снежные кристаллы", Color(0xFF7FD5FA))
        } else if (prevWeather == WeatherType.MAGIC_RAIN) {
            spawnBonusNodeNear(head, ResourceNodeType.RARE_HERB, SurvivalItemType.MAGIC_ESSENCE)
        }
    }

    private fun triggerRandomWorldEvent() {
        if (isUnderground) return
        val head = segments.first()
        when (random.nextInt(4)) {
            0 -> {
                spawnBonusNodeNear(head, ResourceNodeType.METEORITE, SurvivalItemType.FIRE_CRYSTAL)
                showNotice("Упал метеорит!", "Найдите его неподалёку и окружите телом", Color(0xFFFF8C42))
            }
            1 -> {
                spawnBonusNodeNear(head, ResourceNodeType.CHEST_LOOT, null)
                showNotice("Странный сундук", "Поблизости появился тайник", Color(0xFFFFD54F))
            }
            2 -> {
                spawnBonusNodeNear(head, ResourceNodeType.RARE_HERB, SurvivalItemType.MAGIC_FRUIT)
                showNotice("Волшебное цветение", "Расцвёл редкий плод", Color(0xFFD08CFF))
            }
            else -> {
                val mx = head.x + random.nextInt(-8, 9)
                val my = head.y + random.nextInt(-8, 9)
                if (!world.isMovementBlocked(mx, my, false)) {
                    val mId = "m_${System.nanoTime()}"
                    world.merchants[mId] = world.createMerchant(mId, mx, my, currentBiomeAtHead(), random)
                    showNotice("Прибыл торговец!", "Рядом замечен странствующий купец", Color(0xFFF5BE3B))
                }
            }
        }
    }

    private fun spawnBonusNodeNear(head: GridPos, type: ResourceNodeType, item: SurvivalItemType?) {
        for (attempt in 0..12) {
            val nx = head.x + random.nextInt(-9, 10)
            val ny = head.y + random.nextInt(-9, 10)
            if (!world.isMovementBlocked(nx, ny, isUnderground) && world.getNodeAt(nx, ny, isUnderground) == null) {
                val id = world.keyAt(isUnderground, nx, ny)
                world.dynamicNodes[id] = ResourceNode(id, nx, ny, isUnderground, type, item)
                return
            }
        }
    }

    private fun updateParticles(dt: Float) {
        for (i in activeParticles.lastIndex downTo 0) {
            val p = activeParticles[i]
            val nl = p.life + dt
            if (nl >= p.maxLife) activeParticles.removeAt(i)
            else activeParticles[i] = p.copy(worldX = p.worldX + p.vx * dt, worldY = p.worldY + p.vy * dt, life = nl)
        }
        if (activeParticles.size < 45 && random.nextFloat() < 0.35f) {
            val (vx, vy, color) = when (weather) {
                WeatherType.RAIN, WeatherType.STORM -> Triple(-0.8f, 3.8f, Color(0xFF7FD5FA))
                WeatherType.SNOW -> Triple(0.4f, 1.4f, Color.White)
                WeatherType.SANDSTORM -> Triple(2.8f, 0.2f, Color(0xFFF2C26B))
                WeatherType.MAGIC_RAIN -> Triple(0.1f, 2.2f, Color(0xFFD8A8FF))
                else -> if (currentDayPhase() == DayPhase.NIGHT) {
                    Triple((random.nextFloat() - 0.5f) * 0.4f, -0.35f, Color(0xFFFFEE88))
                } else {
                    Triple((random.nextFloat() - 0.5f) * 0.4f, -0.2f, currentBiomeAtHead().particleColor)
                }
            }
            activeParticles.add(
                FloatingParticle(
                    worldX = cameraX + (random.nextFloat() - 0.5f) * 18f,
                    worldY = cameraY + (random.nextFloat() - 0.5f) * 20f,
                    vx = vx,
                    vy = vy,
                    radius = 0.06f + random.nextFloat() * 0.07f,
                    color = color,
                    alpha = 0.65f,
                    life = 0f,
                    maxLife = 1.6f + random.nextFloat()
                )
            )
        }
        _particles.value = activeParticles.toList()
    }

    private fun spawnBurst(wx: Float, wy: Float, color: Color, count: Int) {
        if (activeParticles.size > 85) return
        repeat(count) {
            val a = random.nextFloat() * 6.28318f
            val sp = 1.5f + random.nextFloat() * 2.5f
            activeParticles.add(
                FloatingParticle(wx, wy, cos(a) * sp, sin(a) * sp, 0.09f, color, 0.9f, 0f, 0.55f)
            )
        }
    }

    private fun currentBiomeAtHead(): BiomeType {
        val h = segments.first()
        return if (isUnderground) BiomeType.CRYSTAL_CAVES else world.surfaceBiomeAt(h.x, h.y)
    }

    private fun currentDayPhase(): DayPhase = when {
        timeOfDaySec < 40f -> DayPhase.MORNING
        timeOfDaySec < 105f -> DayPhase.DAY
        timeOfDaySec < 135f -> DayPhase.EVENING
        else -> DayPhase.NIGHT
    }

    private fun discoveryRadius(): Int {
        val exp = skillLevels[SkillBranch.EXPLORER] ?: 0
        val amulet = if (SurvivalInventoryHelper.countItem(inventory, SurvivalItemType.EXPLORER_AMULET) > 0) 4 else 0
        return 9 + exp * 2 + amulet
    }

    private fun currentInventoryCapacity(): Int =
        SurvivalInventoryHelper.effectiveCapacity(inventory, skillLevels[SkillBranch.GATHERER] ?: 0, 20)

    private fun storageCapacity(): Int {
        val extraChests = world.structures.values.count { it.type == SurvivalItemType.IMPROVED_CHEST } * 8 +
            world.structures.values.count { it.type == SurvivalItemType.CHEST } * 4
        return (24 + extraChests).coerceAtMost(64)
    }

    private fun hasColdProtection(): Boolean =
        buffs.coldShieldRemainingSec > 0f || SurvivalInventoryHelper.countItem(inventory, SurvivalItemType.ICE_STONE) > 0

    private fun isNearStructureType(head: GridPos, type: SurvivalItemType): Boolean {
        for (dy in -2..2) {
            for (dx in -2..2) {
                if (world.getStructureAt(head.x + dx, head.y + dy, isUnderground)?.type == type) return true
            }
        }
        return false
    }

    private fun findNearestMerchant(head: GridPos): MerchantNpc? =
        world.merchants.values.firstOrNull { !isUnderground && hypot((it.gx - head.x).toFloat(), (it.gy - head.y).toFloat()) <= 2.2f }

    private fun computeContextActionLabel(head: GridPos): String? {
        if (world.creatures.any { it.data.isUnderground == isUnderground && hypot(it.data.x - head.x, it.data.y - head.y) <= 2.3f }) {
            val cr = world.creatures.first { it.data.isUnderground == isUnderground && hypot(it.data.x - head.x, it.data.y - head.y) <= 2.3f }
            if (cr.data.tamed && cr.data.hasProduce) return "Собрать у питомца"
            if (!cr.data.tamed) return "Приручить"
        }
        if (findNearestMerchant(head) != null) return "Торговать"
        val front = head.move(currentDir)
        for (p in listOf(head, front)) {
            val n = world.getNodeAt(p.x, p.y, isUnderground) ?: continue
            if (n.type == ResourceNodeType.UNDERGROUND_ENTRANCE) return "В пещеру"
            if (n.type == ResourceNodeType.UNDERGROUND_EXIT) return "Наверх"
            if (n.type == ResourceNodeType.CHEST_LOOT && !n.looted) return "Открыть сундук"
        }
        if (isNearStructureType(head, SurvivalItemType.BED)) return "Спать до утра"
        if (isNearStructureType(head, SurvivalItemType.WORKBENCH)) return "Верстак"
        if (isNearStructureType(head, SurvivalItemType.CAMPFIRE)) return "Костёр"
        if (isNearStructureType(head, SurvivalItemType.CHEST) || isNearStructureType(head, SurvivalItemType.IMPROVED_CHEST)) return "Склад базы"
        return null
    }

    private fun publishRenderState() {
        val head = segments.first()
        val front = head.move(currentDir)
        val visibleNodes = world.getNodesInArea(head.x - 12, head.x + 12, head.y - 14, head.y + 14, isUnderground)
        val visibleStructs = world.structures.values.filter {
            it.isUnderground == isUnderground && abs(it.gx - head.x) <= 14 && abs(it.gy - head.y) <= 16
        }

        // Compass bearing if Magic Compass in inventory
        val hasCompass = SurvivalInventoryHelper.countItem(inventory, SurvivalItemType.MAGIC_COMPASS) > 0
        val compass = if (hasCompass && !isUnderground) {
            val nearest = visibleNodes.firstOrNull { it.type == ResourceNodeType.UNDERGROUND_ENTRANCE || (it.type == ResourceNodeType.CHEST_LOOT && !it.looted) }
            if (nearest != null) (nearest.gx - head.x).toFloat() to (nearest.gy - head.y).toFloat() else (8f - head.x) to (-6f - head.y)
        } else null

        val minimapPts = buildMinimap(head)

        _renderState.value = SurvivalRenderState(
            isActive = true,
            isPaused = isPaused,
            hideHud = hideHud,
            snakeSegments = segments.toList(),
            prevSnakeSegments = prevSegments.toList(),
            direction = currentDir,
            moveProgress = moveProgress,
            isStopped = isStopped,
            isReversing = isReversing,
            isCreepSlow = isCreepSlow,
            cameraX = cameraX,
            cameraY = cameraY,
            elapsedTime = elapsedTime,
            isUnderground = isUnderground,
            currentBiome = currentBiomeAtHead(),
            dayPhase = if (isUnderground) DayPhase.NIGHT else currentDayPhase(),
            weather = weather,
            hunger = hunger,
            energy = energy,
            coins = coins,
            level = level,
            xp = xp,
            xpForNextLevel = xpNeeded(level),
            skillPoints = skillPoints,
            skillLevels = skillLevels.toMap(),
            buffs = buffs,
            inventory = inventory.toList(),
            inventoryCapacity = currentInventoryCapacity(),
            baseStorage = baseStorage.toList(),
            baseStorageCapacity = storageCapacity(),
            structures = visibleStructs,
            visibleNodes = visibleNodes,
            creatures = world.creatures.map { it.data }.filter { it.isUnderground == isUnderground },
            merchants = world.merchants.values.filter { !isUnderground },
            unlockedRecipes = unlockedRecipes.toSet(),
            unlockedBiomes = unlockedBiomes.toSet(),
            quests = buildQuests(),
            buildModeItem = buildModeItem,
            buildRotation = buildRotation,
            buildPreviewPos = front,
            buildPreviewValid = buildModeItem != null && canPlaceAt(front),
            openPanel = openPanel,
            nearWorkbench = isNearStructureType(head, SurvivalItemType.WORKBENCH),
            nearCampfire = isNearStructureType(head, SurvivalItemType.CAMPFIRE),
            nearChest = isNearStructureType(head, SurvivalItemType.CHEST) || isNearStructureType(head, SurvivalItemType.IMPROVED_CHEST),
            nearBed = isNearStructureType(head, SurvivalItemType.BED),
            nearMerchant = findNearestMerchant(head),
            contextActionLabel = computeContextActionLabel(head),
            activeNotice = activeNotice,
            compassBearing = compass,
            minimapPoints = minimapPts
        )
    }

    private fun buildMinimap(head: GridPos): List<SurvivalMinimapPoint> {
        val radius = 30
        val pts = ArrayList<SurvivalMinimapPoint>(600)
        for (dy in -radius..radius step 2) {
            for (dx in -radius..radius step 2) {
                val gx = head.x + dx
                val gy = head.y + dy
                if (world.isExplored(gx, gy, isUnderground)) {
                    val col = if (isUnderground) {
                        world.undergroundTileArgb(gx, gy)
                    } else {
                        world.surfaceBiomeAt(gx, gy).accentColor.toArgb()
                    }
                    pts.add(SurvivalMinimapPoint(dx, dy, col, 0))
                }
            }
        }
        world.structures.values.forEach { st ->
            if (st.isUnderground == isUnderground) {
                val dx = st.gx - head.x
                val dy = st.gy - head.y
                if (abs(dx) <= radius && abs(dy) <= radius) {
                    pts.add(SurvivalMinimapPoint(dx, dy, Color(0xFFFFD54F).toArgb(), 1))
                }
            }
        }
        return pts
    }

    private fun showNotice(title: String, subtitle: String, color: Color) {
        activeNotice = SurvivalHudNotice(System.nanoTime(), title, subtitle, color.toArgb().toLong() and 0xFFFFFFFFL)
        noticeTimer = 3.2f
    }

    private fun persistNow() {
        val save = SurvivalSaveData(
            seed = world.seed,
            segments = segments.toList(),
            direction = currentDir,
            isUnderground = isUnderground,
            hunger = hunger,
            energy = energy,
            coins = coins,
            level = level,
            xp = xp,
            skillPoints = skillPoints,
            skillLevels = skillLevels.toMap(),
            timeOfDaySec = timeOfDaySec,
            inventory = inventory.toList(),
            baseStorage = baseStorage.toList(),
            structures = world.structures.values.toList(),
            modifiedNodes = world.nodeOverrides.values.toList(),
            dynamicNodes = world.dynamicNodes.values.toList(),
            tamedCreatures = world.creatures.map { it.data }.filter { it.tamed },
            unlockedBiomes = unlockedBiomes.toSet(),
            unlockedRecipes = unlockedRecipes.toSet(),
            questProgress = questProgress.toMap(),
            completedQuests = completedQuests.toSet()
        )
        viewModelScope.launch {
            survivalRepo.save(save)
            _hasSave.value = true
            _savedLevel.value = level
        }
    }

    override fun onCleared() {
        soundEngine.release()
        super.onCleared()
    }
}
