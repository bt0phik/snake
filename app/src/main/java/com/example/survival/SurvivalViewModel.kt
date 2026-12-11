package com.example.survival

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.SoundEngine
import com.example.model.AppleType
import com.example.model.BiomeType
import com.example.model.FloatingParticle
import com.example.model.GridPos
import com.example.survival.data.SurvivalRepository
import com.example.survival.data.SurvivalSaveData
import com.example.survival.engine.PersistedDungeonSummary
import com.example.survival.engine.SurvivalInventoryHelper
import com.example.survival.engine.SurvivalMovementEngine
import com.example.survival.engine.SurvivalWorldManager
import com.example.survival.model.ChestLootReveal
import com.example.survival.model.ChestTier
import com.example.survival.model.CraftRecipe
import com.example.survival.model.DayPhase
import com.example.survival.model.DungeonEnemy
import com.example.survival.model.DungeonInstance
import com.example.survival.model.DungeonTileKind
import com.example.survival.model.FoodEffectType
import com.example.survival.model.InventorySlot
import com.example.survival.model.ItemCategory
import com.example.survival.model.MerchantNpc
import com.example.survival.model.MerchantOffer
import com.example.survival.model.PlacedStructure
import com.example.survival.model.ResourceNode
import com.example.survival.model.ResourceNodeType
import com.example.survival.model.SkillBranch
import com.example.survival.model.SnakePoint
import com.example.survival.model.SurvivalBuffState
import com.example.survival.model.SurvivalHudNotice
import com.example.survival.model.SurvivalItemType
import com.example.survival.model.SurvivalMinimapPoint
import com.example.survival.model.SurvivalPanel
import com.example.survival.model.SurvivalQuest
import com.example.survival.model.SurvivalRecipes
import com.example.survival.model.SurvivalRenderState
import com.example.survival.model.WeatherType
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

    // Continuous Snake State
    private val snakePoints = ArrayList<SnakePoint>(48)
    private var headAngleRad = 0f
    private var joyInputX = 0f
    private var joyInputY = 0f
    private var isReversing = false
    private var growthAnimTimer = 0f

    private var cameraX = 0f
    private var cameraY = 0f
    private var elapsedTime = 0f

    // Layer / Dungeon State
    private var isUnderground = false
    private var activeDungeon: DungeonInstance? = null
    private val defeatedEnemiesByDungeon = HashMap<String, MutableSet<String>>()
    private val openedDungeonSecrets = HashSet<String>()

    // Survival Stats
    private var hp = 100f
    private var invulnTimer = 0f
    private var hurtFlashAlpha = 0f
    private var heatDamageTimer = 0f
    private var hunger = 100f
    private var energy = 100f
    private var coins = 20
    private var level = 1
    private var xp = 0
    private var skillPoints = 1
    private val skillLevels = mutableMapOf<SkillBranch, Int>()
    private var buffs = SurvivalBuffState()
    private var timeOfDaySec = 25f
    private var weather = WeatherType.CLEAR
    private var weatherTimer = 45f
    private var eventTimer = 42f
    private var trapTimer = 0f
    private var autoSaveTimer = 0f
    private var shortTreeHintCooldown = 0f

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
    private var chestReveal: ChestLootReveal? = null

    init {
        viewModelScope.launch {
            val (saved, lvl) = survivalRepo.getSavedSummary()
            _hasSave.value = saved
            _savedLevel.value = lvl
        }
    }

    fun getSurfaceTileArgb(gx: Int, gy: Int): Int = world.surfaceTileArgb(gx, gy)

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
            chestReveal = null
            joyInputX = 0f
            joyInputY = 0f
            publishRenderState()
            startLoop()
        }
    }

    fun pauseAndExit() {
        loopJob?.cancel()
        loopJob = null
        joyInputX = 0f
        joyInputY = 0f
        persistNow()
        _renderState.update { it.copy(isActive = false, isPaused = false) }
    }

    fun setPaused(paused: Boolean) {
        isPaused = paused
        if (paused) {
            joyInputX = 0f
            joyInputY = 0f
            persistNow()
        }
        publishRenderState()
    }

    fun toggleHideHud() {
        hideHud = !hideHud
        publishRenderState()
    }

    fun openPanel(panel: SurvivalPanel) {
        soundEngine.playUiClick()
        joyInputX = 0f
        joyInputY = 0f
        openPanel = if (openPanel == panel) SurvivalPanel.NONE else panel
        publishRenderState()
    }

    fun dismissChestReveal() {
        chestReveal = null
        publishRenderState()
    }

    fun onJoystickInput(dx: Float, dy: Float) {
        if (isPaused || openPanel != SurvivalPanel.NONE || chestReveal != null) {
            joyInputX = 0f
            joyInputY = 0f
            return
        }
        joyInputX = dx.coerceIn(-1f, 1f)
        joyInputY = dy.coerceIn(-1f, 1f)
    }

    private fun initFreshSurvivalWorld() {
        val newSeed = random.nextLong() xor System.nanoTime()
        world.reset(newSeed)
        defeatedEnemiesByDungeon.clear()
        openedDungeonSecrets.clear()

        snakePoints.clear()
        for (i in 0 until 14) {
            snakePoints.add(SnakePoint(-i * SurvivalMovementEngine.SEGMENT_SPACING, 0f))
        }
        headAngleRad = 0f
        isReversing = false
        growthAnimTimer = 0f
        cameraX = 0f
        cameraY = 0f
        isUnderground = false
        activeDungeon = null

        hp = 100f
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
        SurvivalInventoryHelper.addItem(inventory, 20, SurvivalItemType.RED_APPLE, 2)
        SurvivalInventoryHelper.addItem(inventory, 20, SurvivalItemType.BERRY, 4)
        SurvivalInventoryHelper.addItem(inventory, 20, SurvivalItemType.TORCH, 2)
        SurvivalInventoryHelper.addItem(inventory, 20, SurvivalItemType.HEALING_POTION, 1)
        unlockedRecipes.clear()
        unlockedBiomes.clear()
        unlockedBiomes.add(BiomeType.GREEN_PLAINS.id)
        questProgress.clear()
        completedQuests.clear()

        world.markExploredAround(0, 0, discoveryRadius(), false)
        world.ensureCreaturesAround(GridPos(0, 0), false, random)
        world.ensureMerchantNearby(GridPos(0, 0), false, random)
        showNotice("Добро пожаловать в Выживание!", "Окружите молодое или обычное дерево телом для добычи брёвен", Color(0xFF4F9D7A))
        persistNow()
    }

    private fun applySaveData(save: SurvivalSaveData) {
        world.reset(save.seed)
        defeatedEnemiesByDungeon.clear()
        save.dungeons.forEach { sum ->
            world.savedDungeonSummaries[sum.id] = sum
            defeatedEnemiesByDungeon[sum.id] = sum.defeatedEnemyIds.toMutableSet()
        }

        snakePoints.clear()
        if (save.snakePoints.isNotEmpty()) {
            snakePoints.addAll(save.snakePoints)
        } else {
            // Migrate legacy grid segments smoothly
            save.segments.forEach { s -> snakePoints.add(SnakePoint(s.x.toFloat(), s.y.toFloat())) }
        }
        if (snakePoints.isEmpty()) {
            for (i in 0 until 14) snakePoints.add(SnakePoint(-i * SurvivalMovementEngine.SEGMENT_SPACING, 0f))
        }
        headAngleRad = save.headAngleRad
        isUnderground = save.isUnderground
        hp = save.hp.coerceIn(1f, maxHpValue())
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
            val key = if (st.isUnderground && save.activeDungeonId != null) "${save.activeDungeonId}:${st.gx}:${st.gy}" else world.keyAt(st.isUnderground, st.gx, st.gy)
            world.structures[key] = st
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

        if (isUnderground && save.activeDungeonId != null) {
            val sum = world.savedDungeonSummaries[save.activeDungeonId]
            if (sum != null) {
                val dummyNode = ResourceNode(
                    id = sum.id,
                    gx = sum.returnSurfaceGx,
                    gy = sum.returnSurfaceGy,
                    isUnderground = false,
                    type = ResourceNodeType.UNDERGROUND_ENTRANCE,
                    dungeonType = sum.type
                )
                activeDungeon = world.getOrCreateDungeon(dummyNode)
            } else {
                isUnderground = false
                activeDungeon = null
            }
        } else {
            isUnderground = false
            activeDungeon = null
        }

        val head = snakePoints.first()
        cameraX = head.x
        cameraY = head.y
        val gHead = GridPos(head.x.roundToInt(), head.y.roundToInt())
        world.markExploredAround(gHead.x, gHead.y, discoveryRadius(), isUnderground)
        world.ensureCreaturesAround(gHead, isUnderground, random)
        world.ensureMerchantNearby(gHead, isUnderground, random)
    }

    private fun startLoop() {
        loopJob?.cancel()
        loopJob = viewModelScope.launch {
            var lastNs = System.nanoTime()
            while (isActive && _renderState.value.isActive) {
                val now = System.nanoTime()
                val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNs = now
                if (!isPaused && openPanel == SurvivalPanel.NONE && chestReveal == null) {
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
        if (growthAnimTimer > 0f) growthAnimTimer = (growthAnimTimer - dt).coerceAtLeast(0f)
        if (invulnTimer > 0f) invulnTimer = (invulnTimer - dt).coerceAtLeast(0f)
        if (hurtFlashAlpha > 0f) hurtFlashAlpha = (hurtFlashAlpha - dt * 1.8f).coerceAtLeast(0f)
        if (shortTreeHintCooldown > 0f) shortTreeHintCooldown = (shortTreeHintCooldown - dt).coerceAtLeast(0f)

        timeOfDaySec = (timeOfDaySec + dt) % 180f

        val isMovingInput = hypot(joyInputX, joyInputY) >= 0.08f
        val hungerDrain = if (isMovingInput) 0.28f else 0.10f
        hunger = (hunger - hungerDrain * dt).coerceIn(0f, 100f)
        energy = (energy + (if (isMovingInput) 1.5f else 7.5f) * dt).coerceIn(0f, 100f)
        if (hunger > 55f && energy > 35f) {
            hp = (hp + 1.2f * dt).coerceAtMost(maxHpValue())
        }

        buffs = SurvivalBuffState(
            hasteRemainingSec = (buffs.hasteRemainingSec - dt).coerceAtLeast(0f),
            speedRemainingSec = (buffs.speedRemainingSec - dt).coerceAtLeast(0f),
            coldShieldRemainingSec = (buffs.coldShieldRemainingSec - dt).coerceAtLeast(0f)
        )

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

        trapTimer += dt
        if (trapTimer >= 12f) {
            trapTimer = 0f
            tickResourceTraps()
        }

        tickRegrowthAndCreatures(dt)

        // Continuous Analog Movement (stops naturally when joystick released)
        val buffMult = if (buffs.speedRemainingSec > 0f) 1.38f else 1.0f
        val weatherMult = if (weather == WeatherType.SNOW && !hasColdProtection() && !isUnderground) 0.85f else 1.0f
        val maxSpeed = 5.4f * buffMult * weatherMult

        val moveRes = SurvivalMovementEngine.stepContinuousMovement(
            points = snakePoints,
            currentHeadAngleRad = headAngleRad,
            inputX = joyInputX,
            inputY = joyInputY,
            maxSpeedTilesPerSec = maxSpeed,
            dt = dt
        ) { fx, fy ->
            world.isContinuousPositionBlocked(fx, fy, isUnderground, activeDungeon)
        }
        headAngleRad = moveRes.headAngleRad
        isReversing = moveRes.isReversing

        val head = snakePoints.first()
        val gx = head.x.roundToInt()
        val gy = head.y.roundToInt()

        if (moveRes.moved) {
            onHeadMoved(head, GridPos(gx, gy))
        }

        // Dungeon Secret Wall & Heated Floor & Enemy/Boss Simulation
        if (isUnderground && activeDungeon != null) {
            tickDungeonHazardsAndEnemies(dt, head, activeDungeon!!)
        }

        // Smooth camera follow
        val lerpAlpha = 1f - kotlin.math.exp(-10f * dt)
        cameraX += (head.x - cameraX) * lerpAlpha
        cameraY += (head.y - cameraY) * lerpAlpha

        // Enclosure Mining Check
        tickEnclosureHarvest(dt)

        // Particles
        updateParticles(dt)

        autoSaveTimer += dt
        if (autoSaveTimer >= 22f) {
            autoSaveTimer = 0f
            persistNow()
        }

        publishRenderState()
    }

    private fun onHeadMoved(head: SnakePoint, gridHead: GridPos) {
        world.markExploredAround(gridHead.x, gridHead.y, discoveryRadius(), isUnderground)
        world.ensureCreaturesAround(gridHead, isUnderground, random)
        world.ensureMerchantNearby(gridHead, isUnderground, random)

        // Discover surface biome
        if (!isUnderground) {
            val biome = world.surfaceBiomeAt(gridHead.x, gridHead.y)
            if (biome.id !in unlockedBiomes) {
                unlockedBiomes.add(biome.id)
                addXp(30)
                advanceQuest("explore_biomes", 1, absolute = unlockedBiomes.size)
                showNotice("Новый биом: ${biome.titleRu}", biome.subtitleRu, biome.accentColor)
                soundEngine.playNewBiome()
            }
        } else {
            // Check secret door discovery near head
            activeDungeon?.let { d ->
                for (dy in -1..1) {
                    for (dx in -1..1) {
                        val tx = gridHead.x + dx
                        val ty = gridHead.y + dy
                        if (tx in 0 until d.width && ty in 0 until d.height) {
                            val idx = ty * d.width + tx
                            if (d.tiles[idx] == DungeonTileKind.SECRET_WALL) {
                                d.tiles[idx] = DungeonTileKind.FLOOR
                                d.openedSecretTiles.add(idx)
                                showNotice("Тайный проход!", "Скрытая комната подземелья открыта", Color(0xFFFFD54F))
                                soundEngine.playDiscovery()
                            }
                        }
                    }
                }
            }
        }

        // Touch-collectible surface & dungeon nodes
        val touchNode = world.getNodeAt(gridHead.x, gridHead.y, isUnderground, activeDungeon)
        if (touchNode != null &&
            !touchNode.type.requiresLoop &&
            !touchNode.looted &&
            touchNode.regrowthRemainingSec <= 0f &&
            touchNode.type != ResourceNodeType.UNDERGROUND_ENTRANCE &&
            touchNode.type != ResourceNodeType.UNDERGROUND_EXIT &&
            touchNode.type.chestTier == null &&
            touchNode.type != ResourceNodeType.STUMP
        ) {
            if (hypot(head.x - touchNode.gx, head.y - touchNode.gy) <= 0.72f) {
                collectTouchNode(touchNode)
            }
        }
    }

    private fun tickDungeonHazardsAndEnemies(dt: Float, head: SnakePoint, dungeon: DungeonInstance) {
        val gx = head.x.roundToInt()
        val gy = head.y.roundToInt()
        if (gx in 0 until dungeon.width && gy in 0 until dungeon.height) {
            val tile = dungeon.tiles[gy * dungeon.width + gx]
            if (tile == DungeonTileKind.HEATED_FLOOR) {
                heatDamageTimer -= dt
                if (heatDamageTimer <= 0f) {
                    heatDamageTimer = 1.1f
                    if (!hasColdProtection()) {
                        damageSnake(6f, "Жар раскалённого пола!")
                    }
                }
            }
        }

        val hasSpear = SurvivalInventoryHelper.countItem(inventory, SurvivalItemType.IRON_SPEAR) > 0
        val mageLvl = skillLevels[SkillBranch.MAGE] ?: 0
        val coilDps = (16f + (if (hasSpear) 14f else 0f) + mageLvl * 4f)

        val defeatedThisTick = ArrayList<DungeonEnemy>()
        for (i in dungeon.enemies.indices) {
            var en = dungeon.enemies[i]
            val dist = hypot(en.x - head.x, en.y - head.y)

            // Coiling around enemy deals crushing damage!
            if (SurvivalMovementEngine.isPointSurrounded(snakePoints, en.x, en.y)) {
                en = en.copy(hp = en.hp - coilDps * dt, pulseAlpha = 0.8f)
                if (random.nextFloat() < 0.35f) spawnBurst(en.x, en.y, en.kind.accentColor, 2)
            }

            if (en.hp <= 0f) {
                defeatedThisTick.add(en)
                continue
            }

            // Enemy Movement AI
            var nx = en.x
            var ny = en.y
            var nvx = en.vx
            var nvy = en.vy
            var actTimer = en.actionTimer - dt

            val aggroRange = if (en.kind.isBoss) 9.5f else 6.8f
            if (dist < aggroRange && dist > 0.2f) {
                val spd = en.kind.moveSpeed * (if (en.kind.isBoss && actTimer < 0.8f) 1.55f else 1f)
                nvx = ((head.x - en.x) / dist) * spd
                nvy = ((head.y - en.y) / dist) * spd
                val candX = nx + nvx * dt
                val candY = ny + nvy * dt
                if (!world.isContinuousPositionBlocked(candX, ny, true, dungeon)) nx = candX
                if (!world.isContinuousPositionBlocked(nx, candY, true, dungeon)) ny = candY
            } else if (actTimer <= 0f) {
                nvx = (random.nextFloat() - 0.5f) * en.kind.moveSpeed
                nvy = (random.nextFloat() - 0.5f) * en.kind.moveSpeed
                actTimer = 2.0f + random.nextFloat() * 1.5f
            } else {
                val candX = nx + nvx * dt * 0.5f
                val candY = ny + nvy * dt * 0.5f
                if (!world.isContinuousPositionBlocked(candX, candY, true, dungeon)) {
                    nx = candX
                    ny = candY
                } else {
                    nvx = -nvx
                    nvy = -nvy
                }
            }

            // Periodic Boss / Ranged Spore/Rune Pulse Attack
            var pulse = (en.pulseAlpha - dt * 1.6f).coerceAtLeast(0f)
            if (actTimer <= 0f) {
                actTimer = if (en.kind.isBoss) 3.4f else 2.8f
                if ((en.kind.isBoss || en.kind == com.example.survival.model.EnemyKind.GLOW_SHROOM_FIEND || en.kind == com.example.survival.model.EnemyKind.ANCIENT_GUARDIAN) && dist <= 3.0f) {
                    pulse = 1f
                    damageSnake(en.kind.damage * 0.85f, en.kind.titleRu)
                }
            }

            // Contact Damage to snake head
            if (hypot(nx - head.x, ny - head.y) <= (if (en.kind.isBoss) 0.92f else 0.68f)) {
                damageSnake(en.kind.damage, en.kind.titleRu)
            }

            dungeon.enemies[i] = en.copy(
                x = nx,
                y = ny,
                vx = nvx,
                vy = nvy,
                actionTimer = actTimer,
                pulseAlpha = pulse
            )
        }

        for (dead in defeatedThisTick) {
            onEnemyDefeated(dead, dungeon)
        }
    }

    private fun onEnemyDefeated(enemy: DungeonEnemy, dungeon: DungeonInstance) {
        dungeon.enemies.removeAll { it.id == enemy.id }
        defeatedEnemiesByDungeon.getOrPut(dungeon.id) { mutableSetOf() }.add(enemy.id)
        spawnBurst(enemy.x, enemy.y, enemy.kind.accentColor, 18)
        soundEngine.playDiscovery()

        if (enemy.kind.isBoss) {
            dungeon.bossDefeated = true
            coins += 65
            addXp(90)
            giveItemWithFeedback(SurvivalItemType.RAINBOW_APPLE, 1)
            giveItemWithFeedback(SurvivalItemType.TELEPORT_CRYSTAL, 1)
            if (random.nextFloat() < 0.7f) giveItemWithFeedback(SurvivalItemType.ANCIENT_KEY, 1)
            showNotice("Босс повержен!", "${enemy.kind.titleRu} побеждён! +65 монет и редкие трофеи", Color(0xFFFFD54F))
        } else {
            val dropCoins = 8 + random.nextInt(10)
            coins += dropCoins
            addXp(24)
            when (random.nextInt(4)) {
                0 -> giveItemWithFeedback(SurvivalItemType.CRYSTAL, 1)
                1 -> giveItemWithFeedback(SurvivalItemType.HEALING_POTION, 1)
                2 -> giveItemWithFeedback(SurvivalItemType.IRON_ORE, 2)
                else -> giveItemWithFeedback(SurvivalItemType.MAGIC_ESSENCE, 1)
            }
        }
        persistNow()
    }

    private fun damageSnake(rawAmount: Float, sourceLabel: String) {
        if (invulnTimer > 0f) return
        val hasShield = SurvivalInventoryHelper.countItem(inventory, SurvivalItemType.PROTECTIVE_AMULET) > 0
        val dmg = if (hasShield) rawAmount * 0.6f else rawAmount
        hp = (hp - dmg).coerceAtLeast(0f)
        invulnTimer = 0.85f
        hurtFlashAlpha = 0.65f
        soundEngine.playUiClick()

        if (hp <= 0f) {
            // Safe emergency rescue to surface camp without losing inventory/base!
            isUnderground = false
            activeDungeon = null
            resetSnakePosition(0f, 0f)
            hp = maxHpValue() * 0.5f
            hunger = hunger.coerceAtLeast(35f)
            energy = energy.coerceAtLeast(40f)
            showNotice("Спасение в лагерь", "Вас отбросило из подземелья ($sourceLabel)", Color(0xFFE86F52))
            persistNow()
        }
    }

    private fun tickEnclosureHarvest(dt: Float) {
        val head = snakePoints.first()
        val gx = head.x.roundToInt()
        val gy = head.y.roundToInt()
        val nearbyNodes = world.getNodesInArea(gx - 12, gx + 12, gy - 12, gy + 12, isUnderground, activeDungeon)
        val result = SurvivalMovementEngine.evaluateEnclosure(snakePoints, nearbyNodes)

        if (result.tooShortNodes.isNotEmpty() && shortTreeHintCooldown <= 0f) {
            val firstNeed = result.tooShortNodes.first()
            shortTreeHintCooldown = 4.5f
            showNotice(
                "Нужна длина ${firstNeed.type.requiredSnakeLength}",
                "Ешьте яблоки, чтобы окружить ${firstNeed.type.titleRu.lowercase()}",
                Color(0xFFE8A838)
            )
        }

        if (result.harvestableIds.isEmpty()) return

        val hasAdvPick = SurvivalInventoryHelper.countItem(inventory, SurvivalItemType.ADVANCED_PICKAXE) > 0
        val hasPick = SurvivalInventoryHelper.countItem(inventory, SurvivalItemType.WOOD_PICK) > 0
        val gathererLvl = skillLevels[SkillBranch.GATHERER] ?: 0
        val hungerFactor = if (hunger < 20f) 0.70f else 1f
        val energyFactor = if (energy < 15f) 0.75f else 1f
        val hasteFactor = if (buffs.hasteRemainingSec > 0f) 1.5f else 1f
        val pickFactor = when {
            hasAdvPick -> 1.90f
            hasPick -> 1.35f
            else -> 1f
        }
        val speedMult = (1f + gathererLvl * 0.22f) * hungerFactor * energyFactor * hasteFactor * pickFactor

        for (node in nearbyNodes) {
            if (node.id in result.harvestableIds) {
                energy = (energy - 2.6f * dt).coerceAtLeast(0f)
                val nextProg = node.harvestProgress + (dt / node.type.harvestDurationSec) * speedMult
                if (nextProg >= 1f) {
                    completeNodeHarvest(node)
                } else {
                    val updated = node.copy(harvestProgress = nextProg)
                    if (isUnderground && activeDungeon != null) {
                        activeDungeon!!.nodes[node.id] = updated
                    } else {
                        world.nodeOverrides[node.id] = updated
                    }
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
            ResourceNodeType.YOUNG_TREE -> 2
            ResourceNodeType.TREE, ResourceNodeType.CACTUS_TREE, ResourceNodeType.MUSHROOM_TREE -> 4
            ResourceNodeType.LARGE_TREE -> 8
            ResourceNodeType.MAGIC_TREE -> 5
            ResourceNodeType.METEORITE -> 4
            else -> 2
        } + bonus

        val rewardItem = node.subtypeItem ?: SurvivalItemType.WOOD
        giveItemWithFeedback(rewardItem, baseCount)

        if (node.type == ResourceNodeType.LARGE_TREE) {
            giveItemWithFeedback(SurvivalItemType.RED_APPLE, 1)
            giveItemWithFeedback(SurvivalItemType.BERRY_SEEDS, 1)
        } else if (node.type == ResourceNodeType.TREE || node.type == ResourceNodeType.MUSHROOM_TREE || node.type == ResourceNodeType.YOUNG_TREE) {
            val talisman = SurvivalInventoryHelper.countItem(inventory, SurvivalItemType.FOREST_TALISMAN) > 0
            if (random.nextFloat() < (if (talisman) 0.65f else 0.35f)) {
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

        val isTreeTier = node.type == ResourceNodeType.YOUNG_TREE ||
            node.type == ResourceNodeType.TREE ||
            node.type == ResourceNodeType.LARGE_TREE ||
            node.type == ResourceNodeType.MAGIC_TREE ||
            node.type == ResourceNodeType.MUSHROOM_TREE

        val regrowSec = when (node.type) {
            ResourceNodeType.YOUNG_TREE -> 55f
            ResourceNodeType.LARGE_TREE -> 95f
            else -> 75f
        }
        val updated = if (isTreeTier) {
            node.copy(type = ResourceNodeType.STUMP, harvestProgress = 0f, regrowthRemainingSec = regrowSec)
        } else {
            node.copy(looted = true, harvestProgress = 0f, regrowthRemainingSec = 85f)
        }

        if (isUnderground && activeDungeon != null) {
            activeDungeon!!.nodes[node.id] = updated
        } else {
            world.nodeOverrides[node.id] = updated
        }
        spawnBurst(node.gx.toFloat(), node.gy.toFloat(), rewardItem.primaryColor, 12)
        soundEngine.playDiscovery()
        addXp(if (node.type == ResourceNodeType.LARGE_TREE) 24 else 14)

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
            ResourceNodeType.APPLE_DROP -> SurvivalItemType.RED_APPLE
            else -> SurvivalItemType.BERRY
        }

        // Wild apples are eaten immediately for snake length growth (+3/+6/+8/+12) + hunger/HP!
        if (node.type == ResourceNodeType.APPLE_DROP) {
            applyFoodOrAppleConsumption(item)
        } else {
            val extra = if ((skillLevels[SkillBranch.MAGE] ?: 0) > 0 && item == SurvivalItemType.MAGIC_ESSENCE) 1 else 0
            giveItemWithFeedback(item, 1 + extra)
            if (node.type == ResourceNodeType.FLOWER_PATCH && random.nextFloat() < 0.35f) {
                giveItemWithFeedback(SurvivalItemType.FLOWER_SEEDS, 1)
            }
            soundEngine.playAppleCollect(AppleType.RED)
        }

        val depleted = node.copy(looted = true, regrowthRemainingSec = 65f)
        if (isUnderground && activeDungeon != null) {
            activeDungeon!!.nodes[node.id] = depleted
        } else {
            world.nodeOverrides[node.id] = depleted
        }
        spawnBurst(node.gx.toFloat(), node.gy.toFloat(), item.primaryColor, 9)
        addXp(8)
        if (item == SurvivalItemType.GLOW_MUSHROOM || item == SurvivalItemType.MUSHROOM) {
            advanceQuest("gather_mushrooms", 1)
        }
    }

    private fun applyFoodOrAppleConsumption(item: SurvivalItemType) {
        hunger = (hunger + item.hungerRestore).coerceIn(0f, 100f)
        energy = (energy + item.energyRestore).coerceIn(0f, 100f)
        if (item.hpRestore > 0f) {
            hp = (hp + item.hpRestore).coerceIn(0f, maxHpValue())
        }
        val mageBonus = 1f + (skillLevels[SkillBranch.MAGE] ?: 0) * 0.25f
        when (item.foodEffect) {
            FoodEffectType.HASTE_MINING -> buffs = buffs.copy(hasteRemainingSec = item.effectDurationSec * mageBonus)
            FoodEffectType.SPEED_BOOST -> buffs = buffs.copy(speedRemainingSec = item.effectDurationSec * mageBonus)
            FoodEffectType.COLD_SHIELD -> buffs = buffs.copy(coldShieldRemainingSec = item.effectDurationSec * mageBonus)
            FoodEffectType.NONE -> Unit
        }
        if (item.growthSegments > 0) {
            growSnakeBy(item.growthSegments, item.titleRu)
        } else {
            showNotice("Использовано!", item.titleRu, item.primaryColor)
        }
        soundEngine.playAppleCollect(AppleType.GOLDEN)
    }

    private fun growSnakeBy(delta: Int, sourceName: String? = null) {
        val maxLen = maxSnakeLengthValue()
        val room = (maxLen - snakePoints.size).coerceAtLeast(0)
        val add = minOf(delta, room)
        if (add > 0 && snakePoints.isNotEmpty()) {
            repeat(add) {
                val tail = snakePoints.last()
                val prev = snakePoints.getOrElse(snakePoints.lastIndex - 1) { tail }
                var dx = tail.x - prev.x
                var dy = tail.y - prev.y
                val d = hypot(dx, dy)
                if (d < 0.01f) {
                    dx = -cos(headAngleRad)
                    dy = -sin(headAngleRad)
                } else {
                    dx /= d
                    dy /= d
                }
                snakePoints.add(SnakePoint(tail.x + dx * SurvivalMovementEngine.SEGMENT_SPACING, tail.y + dy * SurvivalMovementEngine.SEGMENT_SPACING))
            }
            growthAnimTimer = 1.4f
            val h = snakePoints.first()
            spawnBurst(h.x, h.y, Color(0xFF70F5A0), 12)
            showNotice(
                "Рост +$add!",
                "${sourceName ?: "Яблоко"} • Длина ${snakePoints.size}/$maxLen",
                Color(0xFF5CE092)
            )
        } else if (delta > 0) {
            showNotice(
                "Макс. длина ($maxLen)",
                "Повышайте уровень или навыки Исследователя и Собирателя",
                Color(0xFFFFD54F)
            )
        }
    }

    fun performContextAction() {
        val head = snakePoints.first()

        // 1. Strike nearest dungeon enemy within 2.5 tiles
        if (isUnderground && activeDungeon != null) {
            val d = activeDungeon!!
            val targetIdx = d.enemies.indexOfFirst { hypot(it.x - head.x, it.y - head.y) <= 2.5f }
            if (targetIdx >= 0) {
                val en = d.enemies[targetIdx]
                val hasSpear = SurvivalInventoryHelper.countItem(inventory, SurvivalItemType.IRON_SPEAR) > 0
                val dmg = (24f + (skillLevels[SkillBranch.MAGE] ?: 0) * 6f) * (if (hasSpear) 2f else 1f)
                val remHp = en.hp - dmg
                spawnBurst(en.x, en.y, en.kind.accentColor, 10)
                soundEngine.playUiClick()
                if (remHp <= 0f) {
                    onEnemyDefeated(en, d)
                } else {
                    d.enemies[targetIdx] = en.copy(hp = remHp, pulseAlpha = 0.85f)
                }
                publishRenderState()
                return
            }
        }

        // 2. Surface Creature tame / collect produce
        if (!isUnderground) {
            val nearCreature = world.creatures.firstOrNull {
                !it.data.isUnderground && hypot(it.data.x - head.x, it.data.y - head.y) <= 2.3f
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
        }

        // 3. Nearby Merchant
        val npc = findNearestMerchant(head)
        if (npc != null) {
            openPanel = SurvivalPanel.MERCHANT
            publishRenderState()
            return
        }

        // 4. Nearby Chest or Dungeon Entrance / Exit
        val gx = head.x.roundToInt()
        val gy = head.y.roundToInt()
        val nearbyNodes = world.getNodesInArea(gx - 2, gx + 2, gy - 2, gy + 2, isUnderground, activeDungeon)
            .sortedBy { hypot(it.gx - head.x, it.gy - head.y) }

        for (node in nearbyNodes) {
            if (hypot(node.gx - head.x, node.gy - head.y) > 2.1f) continue

            if (node.type.chestTier != null && !node.looted) {
                openChestNode(node)
                return
            }

            if (node.type == ResourceNodeType.UNDERGROUND_ENTRANCE) {
                enterDungeonFromNode(node)
                return
            }

            if (node.type == ResourceNodeType.UNDERGROUND_EXIT) {
                exitDungeonToSurface()
                return
            }
        }

        // 5. Base Structures (Bed, Workbench, Campfire, Chest)
        val gridHead = GridPos(gx, gy)
        if (isNearStructureType(gridHead, SurvivalItemType.BED)) {
            timeOfDaySec = 15f
            hp = maxHpValue()
            energy = 100f
            hunger = (hunger - 5f).coerceAtLeast(15f)
            showNotice("Доброе утро!", "Здоровье и энергия полностью восстановлены", Color(0xFFFFD580))
            soundEngine.playNewBiome()
            persistNow()
            publishRenderState()
            return
        }
        if (isNearStructureType(gridHead, SurvivalItemType.WORKBENCH) || isNearStructureType(gridHead, SurvivalItemType.CAMPFIRE)) {
            openPanel = SurvivalPanel.CRAFTING
            publishRenderState()
            return
        }
        if (isNearStructureType(gridHead, SurvivalItemType.CHEST) || isNearStructureType(gridHead, SurvivalItemType.IMPROVED_CHEST)) {
            openPanel = SurvivalPanel.INVENTORY
            publishRenderState()
        }
    }

    private fun enterDungeonFromNode(node: ResourceNode) {
        val alreadyVisited = node.id in world.dungeons || node.id in world.savedDungeonSummaries
        if (node.entranceStyle?.requiresKey == true && !alreadyVisited) {
            if (!SurvivalInventoryHelper.removeItem(inventory, SurvivalItemType.ANCIENT_KEY, 1)) {
                showNotice("Древняя дверь заперта", "Нужен Древний ключ (у торговца или в сундуках)", Color(0xFFFFD54F))
                return
            }
            showNotice("Дверь отперта!", "Использован Древний ключ", Color(0xFFFFD54F))
        }

        val dungeon = world.getOrCreateDungeon(node)
        activeDungeon = dungeon
        isUnderground = true
        resetSnakePosition(dungeon.spawnGx.toFloat(), dungeon.spawnGy.toFloat())
        world.markExploredAround(dungeon.spawnGx, dungeon.spawnGy, discoveryRadius(), true)
        advanceQuest("visit_cave", 1)
        showNotice(dungeon.type.titleRu, "Исследуйте залы, сундуки и победите босса!", dungeon.type.accentColor)
        soundEngine.playNewBiome()
        persistNow()
        publishRenderState()
    }

    private fun exitDungeonToSurface() {
        val retX = activeDungeon?.returnSurfaceGx?.toFloat() ?: 8f
        val retY = (activeDungeon?.returnSurfaceGy ?: -6).toFloat() + 1.5f
        activeDungeon = null
        isUnderground = false
        resetSnakePosition(retX, retY)
        world.markExploredAround(retX.roundToInt(), retY.roundToInt(), discoveryRadius(), false)
        showNotice("На поверхность!", "Вы вернулись в открытый мир", Color(0xFF4F9D7A))
        persistNow()
        publishRenderState()
    }

    private fun resetSnakePosition(nx: Float, ny: Float) {
        val len = snakePoints.size.coerceAtLeast(14)
        snakePoints.clear()
        for (i in 0 until len) {
            snakePoints.add(SnakePoint(nx, ny + i * SurvivalMovementEngine.SEGMENT_SPACING * 0.2f))
        }
        cameraX = nx
        cameraY = ny
        joyInputX = 0f
        joyInputY = 0f
    }

    private fun openChestNode(node: ResourceNode) {
        val tier = node.type.chestTier ?: ChestTier.WOODEN
        val updated = node.copy(looted = true)
        if (isUnderground && activeDungeon != null) {
            activeDungeon!!.nodes[node.id] = updated
        } else {
            world.nodeOverrides[node.id] = updated
        }

        val loot = ArrayList<Pair<SurvivalItemType, Int>>()
        val coinsDrop = when (tier) {
            ChestTier.WOODEN -> 12 + random.nextInt(10)
            ChestTier.IRON -> 20 + random.nextInt(15)
            ChestTier.GOLDEN -> 35 + random.nextInt(20)
            ChestTier.MAGIC -> 30 + random.nextInt(22)
            ChestTier.ANCIENT -> 45 + random.nextInt(30)
        }
        coins += coinsDrop

        when (tier) {
            ChestTier.WOODEN -> {
                loot.add(SurvivalItemType.WOOD to 4)
                loot.add(SurvivalItemType.RED_APPLE to 1)
                if (random.nextBoolean()) loot.add(SurvivalItemType.TORCH to 2)
            }
            ChestTier.IRON -> {
                loot.add(SurvivalItemType.IRON_ORE to 3)
                loot.add(SurvivalItemType.HEALING_POTION to 1)
                loot.add(SurvivalItemType.GOLDEN_APPLE to 1)
            }
            ChestTier.GOLDEN -> {
                loot.add(SurvivalItemType.IRON_INGOT to 2)
                loot.add(SurvivalItemType.CRYSTAL to 2)
                loot.add(SurvivalItemType.GOLDEN_APPLE to 1)
                if (random.nextFloat() < 0.55f) loot.add(SurvivalItemType.ANCIENT_KEY to 1)
            }
            ChestTier.MAGIC -> {
                loot.add(SurvivalItemType.MAGIC_ESSENCE to 2)
                loot.add(SurvivalItemType.MAGIC_APPLE to 1)
                loot.add(SurvivalItemType.LANTERN to 1)
                if (random.nextFloat() < 0.5f) loot.add(SurvivalItemType.TELEPORT_CRYSTAL to 1)
            }
            ChestTier.ANCIENT -> {
                loot.add(SurvivalItemType.CRYSTAL to 3)
                loot.add(SurvivalItemType.RAINBOW_APPLE to 1)
                loot.add(SurvivalItemType.FURNITURE_TABLE to 1)
                if (SurvivalInventoryHelper.countItem(inventory, SurvivalItemType.PROTECTIVE_AMULET) == 0) {
                    loot.add(SurvivalItemType.PROTECTIVE_AMULET to 1)
                } else {
                    loot.add(SurvivalItemType.ANCIENT_KEY to 1)
                }
            }
        }

        loot.forEach { (item, count) ->
            SurvivalInventoryHelper.addItem(inventory, currentInventoryCapacity(), item, count)
        }

        var unlockedTitle: String? = null
        val lockedRecipe = SurvivalRecipes.all.firstOrNull { it.unlockLevel > level && it.id !in unlockedRecipes }
        if ((tier == ChestTier.MAGIC || tier == ChestTier.ANCIENT || tier == ChestTier.GOLDEN) && lockedRecipe != null && random.nextFloat() < 0.65f) {
            unlockedRecipes.add(lockedRecipe.id)
            unlockedTitle = lockedRecipe.output.titleRu
        }

        chestReveal = ChestLootReveal(
            id = System.nanoTime(),
            tier = tier,
            coinsGained = coinsDrop,
            itemsGained = loot,
            unlockedRecipeTitle = unlockedTitle
        )
        spawnBurst(node.gx.toFloat(), node.gy.toFloat(), tier.accentColor, 16)
        soundEngine.playDiscovery()
        addXp(30)
        advanceQuest("find_ruins", 1)
        persistNow()
        publishRenderState()
    }

    fun useOrEquipSlot(slotIndex: Int) {
        if (slotIndex !in inventory.indices) return
        val slot = inventory[slotIndex]
        val item = slot.item ?: return

        if (item == SurvivalItemType.TELEPORT_CRYSTAL) {
            consumeAtSlot(slotIndex, 1)
            isUnderground = false
            activeDungeon = null
            resetSnakePosition(0f, 0f)
            openPanel = SurvivalPanel.NONE
            showNotice("Телепортация!", "Вы вернулись в безопасный лагерь на поверхности", Color(0xFFB36BFF))
            soundEngine.playNewBiome()
            persistNow()
            publishRenderState()
            return
        }

        if (item.isPlaceable) {
            buildModeItem = item
            openPanel = SurvivalPanel.NONE
            publishRenderState()
            return
        }

        if (item.category == ItemCategory.SEEDS) {
            val target = previewBuildGridPos()
            if (!world.isMovementBlocked(target.x, target.y, isUnderground, activeDungeon) &&
                world.getNodeAt(target.x, target.y, isUnderground, activeDungeon) == null
            ) {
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

        if (item.hungerRestore > 0f || item.energyRestore > 0f || item.hpRestore > 0f || item.foodEffect != FoodEffectType.NONE || item.growthSegments > 0) {
            applyFoodOrAppleConsumption(item)
            consumeAtSlot(slotIndex, 1)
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
        val head = gridHeadPos()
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
        val target = previewBuildGridPos()
        if (!canPlaceAt(target)) return
        if (!SurvivalInventoryHelper.removeItem(inventory, item, 1)) {
            buildModeItem = null
            publishRenderState()
            return
        }
        val dId = activeDungeon?.id
        val key = if (isUnderground && dId != null) "$dId:${target.x}:${target.y}" else world.keyAt(isUnderground, target.x, target.y)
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
        val target = previewBuildGridPos()
        val dId = activeDungeon?.id
        val key = if (isUnderground && dId != null) "$dId:${target.x}:${target.y}" else world.keyAt(isUnderground, target.x, target.y)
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
        if (branch == SkillBranch.BUILDER) hp = (hp + 10f).coerceAtMost(maxHpValue())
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

    private fun previewBuildGridPos(): GridPos {
        val head = snakePoints.firstOrNull() ?: SnakePoint(0f, 0f)
        return GridPos(
            (head.x + cos(headAngleRad) * 1.35f).roundToInt(),
            (head.y + sin(headAngleRad) * 1.35f).roundToInt()
        )
    }

    private fun canPlaceAt(pos: GridPos): Boolean {
        if (snakePoints.any { hypot(it.x - pos.x, it.y - pos.y) < 0.7f }) return false
        if (world.getStructureAt(pos.x, pos.y, isUnderground, activeDungeon?.id) != null) return false
        return !world.isMovementBlocked(pos.x, pos.y, isUnderground, activeDungeon)
    }

    private fun giveItemWithFeedback(item: SurvivalItemType, count: Int) {
        val added = SurvivalInventoryHelper.addItem(inventory, currentInventoryCapacity(), item, count)
        if (added > 0 && openPanel == SurvivalPanel.NONE && chestReveal == null) {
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
            hp = maxHpValue()
            showNotice("Уровень $level!", "+1 очко навыков, макс. длина +4", Color(0xFF4F9D7A))
            soundEngine.playDiscovery()
            req = xpNeeded(level)
        }
    }

    private fun xpNeeded(lvl: Int): Int = 80 + (lvl - 1) * 45

    private fun maxHpValue(): Float = 100f + (skillLevels[SkillBranch.BUILDER] ?: 0) * 10f

    private fun maxSnakeLengthValue(): Int {
        val exp = skillLevels[SkillBranch.EXPLORER] ?: 0
        val gath = skillLevels[SkillBranch.GATHERER] ?: 0
        return 24 + (level - 1) * 4 + (exp + gath) * 4
    }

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
        questItem("visit_cave", "Исследователь глубин", "Войти в подземелье", 1, 25, 50),
        questItem("tame_pet", "Друг зверей", "Приручить животное", 1, 30, 60),
        questItem("find_ruins", "Искатель кладов", "Открыть сундук с сокровищами", 1, 35, 70)
    )

    private fun questItem(id: String, t: String, d: String, target: Int, coins: Int, xp: Int): SurvivalQuest {
        val prog = (questProgress[id] ?: 0).coerceAtMost(target)
        return SurvivalQuest(id, t, d, target, prog, coins, xp, id in completedQuests)
    }

    private fun tickRegrowthAndCreatures(dt: Float) {
        val iter = world.nodeOverrides.entries.iterator()
        while (iter.hasNext()) {
            val e = iter.next()
            val n = e.value
            if (n.regrowthRemainingSec > 0f) {
                val rem = n.regrowthRemainingSec - dt
                if (rem <= 0f) {
                    if (n.type == ResourceNodeType.STUMP) {
                        iter.remove()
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

        if (isUnderground) return
        val head = snakePoints.first()
        val moving = hypot(joyInputX, joyInputY) >= 0.08f
        for (wrapper in world.creatures) {
            val cr = wrapper.data
            if (cr.isUnderground) continue
            var prod = cr.produceTimer
            var hasProd = cr.hasProduce
            if (cr.tamed && !hasProd) {
                prod -= dt
                if (prod <= 0f) hasProd = true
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
                if (!cr.tamed && dist < 3.2f && moving) {
                    val awayX = (cr.x - head.x) / dist.coerceAtLeast(0.5f)
                    val awayY = (cr.y - head.y) / dist.coerceAtLeast(0.5f)
                    vx = awayX * 1.45f
                    vy = awayY * 1.45f
                } else if (cr.tamed && dist > 6f) {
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
            val blocked = world.isMovementBlocked(nx.roundToInt(), ny.roundToInt(), false)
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

        val head = gridHeadPos()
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
        val head = gridHeadPos()
        when (random.nextInt(4)) {
            0 -> {
                spawnBonusNodeNear(head, ResourceNodeType.METEORITE, SurvivalItemType.FIRE_CRYSTAL)
                showNotice("Упал метеорит!", "Найдите его неподалёку и окружите телом", Color(0xFFFF8C42))
            }
            1 -> {
                spawnBonusNodeNear(head, ResourceNodeType.CHEST_GOLDEN, null)
                showNotice("Странный сундук", "Поблизости появился тайник", Color(0xFFFFD54F))
            }
            2 -> {
                spawnBonusNodeNear(head, ResourceNodeType.APPLE_DROP, SurvivalItemType.GOLDEN_APPLE)
                showNotice("Золотое созревание", "Рядом появилось золотое яблоко (+6 длины)", Color(0xFFF5BE3B))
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
            if (!world.isMovementBlocked(nx, ny, isUnderground, activeDungeon) &&
                world.getNodeAt(nx, ny, isUnderground, activeDungeon) == null
            ) {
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
                else -> if (isUnderground && activeDungeon != null) {
                    Triple((random.nextFloat() - 0.5f) * 0.3f, -0.35f, activeDungeon!!.type.accentColor)
                } else if (currentDayPhase() == DayPhase.NIGHT) {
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

    private fun gridHeadPos(): GridPos {
        val h = snakePoints.firstOrNull() ?: return GridPos(0, 0)
        return GridPos(h.x.roundToInt(), h.y.roundToInt())
    }

    private fun currentBiomeAtHead(): BiomeType {
        val h = gridHeadPos()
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
        val lantern = if (SurvivalInventoryHelper.countItem(inventory, SurvivalItemType.LANTERN) > 0) 2 else 0
        return 9 + exp * 2 + amulet + lantern
    }

    private fun currentInventoryCapacity(): Int =
        SurvivalInventoryHelper.effectiveCapacity(inventory, skillLevels[SkillBranch.GATHERER] ?: 0, 20)

    private fun storageCapacity(): Int {
        val extraChests = world.structures.values.count { it.type == SurvivalItemType.IMPROVED_CHEST } * 8 +
            world.structures.values.count { it.type == SurvivalItemType.CHEST } * 4
        return (24 + extraChests).coerceAtMost(64)
    }

    private fun hasColdProtection(): Boolean =
        buffs.coldShieldRemainingSec > 0f ||
            SurvivalInventoryHelper.countItem(inventory, SurvivalItemType.ICE_STONE) > 0 ||
            SurvivalInventoryHelper.countItem(inventory, SurvivalItemType.PROTECTIVE_AMULET) > 0

    private fun isNearStructureType(head: GridPos, type: SurvivalItemType): Boolean {
        for (dy in -2..2) {
            for (dx in -2..2) {
                if (world.getStructureAt(head.x + dx, head.y + dy, isUnderground, activeDungeon?.id)?.type == type) return true
            }
        }
        return false
    }

    private fun findNearestMerchant(head: SnakePoint): MerchantNpc? {
        if (isUnderground) return null
        return world.merchants.values.firstOrNull { hypot(it.gx - head.x, it.gy - head.y) <= 2.3f }
    }

    private fun computeContextActionLabel(head: SnakePoint): String? {
        if (isUnderground && activeDungeon != null) {
            val nearEnemy = activeDungeon!!.enemies.firstOrNull { hypot(it.x - head.x, it.y - head.y) <= 2.5f }
            if (nearEnemy != null) return "Атаковать (${nearEnemy.kind.titleRu})"
        }
        if (!isUnderground) {
            val nearCr = world.creatures.firstOrNull {
                !it.data.isUnderground && hypot(it.data.x - head.x, it.data.y - head.y) <= 2.3f
            }
            if (nearCr != null) {
                if (nearCr.data.tamed && nearCr.data.hasProduce) return "Собрать у питомца"
                if (!nearCr.data.tamed) return "Приручить"
            }
        }
        if (findNearestMerchant(head) != null) return "Торговать"

        val gx = head.x.roundToInt()
        val gy = head.y.roundToInt()
        val nearNodes = world.getNodesInArea(gx - 2, gx + 2, gy - 2, gy + 2, isUnderground, activeDungeon)
            .sortedBy { hypot(it.gx - head.x, it.gy - head.y) }
        for (n in nearNodes) {
            if (hypot(n.gx - head.x, n.gy - head.y) > 2.1f) continue
            if (n.type.chestTier != null && !n.looted) return "Открыть ${n.type.chestTier.titleRu.lowercase()}"
            if (n.type == ResourceNodeType.UNDERGROUND_ENTRANCE) {
                val styleTitle = n.entranceStyle?.titleRu ?: "Подземелье"
                return if (n.entranceStyle?.requiresKey == true && n.id !in world.dungeons && n.id !in world.savedDungeonSummaries) {
                    "Отпереть: $styleTitle"
                } else {
                    "Войти: $styleTitle"
                }
            }
            if (n.type == ResourceNodeType.UNDERGROUND_EXIT) return "Выйти на поверхность"
        }

        val gHead = GridPos(gx, gy)
        if (isNearStructureType(gHead, SurvivalItemType.BED)) return "Спать до утра"
        if (isNearStructureType(gHead, SurvivalItemType.WORKBENCH)) return "Верстак"
        if (isNearStructureType(gHead, SurvivalItemType.CAMPFIRE)) return "Костёр"
        if (isNearStructureType(gHead, SurvivalItemType.CHEST) || isNearStructureType(gHead, SurvivalItemType.IMPROVED_CHEST)) return "Склад базы"
        return null
    }

    private fun publishRenderState() {
        val head = snakePoints.firstOrNull() ?: SnakePoint(0f, 0f)
        val gHead = GridPos(head.x.roundToInt(), head.y.roundToInt())
        val previewPos = previewBuildGridPos()
        val visibleNodes = world.getNodesInArea(gHead.x - 13, gHead.x + 13, gHead.y - 15, gHead.y + 15, isUnderground, activeDungeon)
        val dId = activeDungeon?.id
        val visibleStructs = world.structures.values.filter {
            it.isUnderground == isUnderground &&
                (!isUnderground || dId == null || it.id.startsWith("$dId:")) &&
                abs(it.gx - gHead.x) <= 14 &&
                abs(it.gy - gHead.y) <= 16
        }

        val hasCompass = SurvivalInventoryHelper.countItem(inventory, SurvivalItemType.MAGIC_COMPASS) > 0
        val compass = if (hasCompass) {
            val targetNode = visibleNodes.firstOrNull {
                (it.type.chestTier != null && !it.looted) || it.type == ResourceNodeType.UNDERGROUND_ENTRANCE
            }
            if (targetNode != null) (targetNode.gx - head.x) to (targetNode.gy - head.y)
            else if (!isUnderground) (8f - head.x) to (-6f - head.y)
            else activeDungeon?.enemies?.firstOrNull()?.let { (it.x - head.x) to (it.y - head.y) }
        } else null

        val enemies = activeDungeon?.enemies?.toList() ?: emptyList()
        val activeBoss = enemies.firstOrNull { it.kind.isBoss && hypot(it.x - head.x, it.y - head.y) <= 12f }

        _renderState.value = SurvivalRenderState(
            isActive = true,
            isPaused = isPaused,
            hideHud = hideHud,
            snakePoints = snakePoints.toList(),
            snakeSegments = snakePoints.map { GridPos(it.x.roundToInt(), it.y.roundToInt()) },
            headAngleRad = headAngleRad,
            direction = SurvivalMovementEngine.angleToNearestCardinal(headAngleRad),
            snakeLength = snakePoints.size,
            maxSnakeLength = maxSnakeLengthValue(),
            growthAnimTimer = growthAnimTimer,
            isReversing = isReversing,
            cameraX = cameraX,
            cameraY = cameraY,
            elapsedTime = elapsedTime,
            isUnderground = isUnderground,
            currentDungeonType = activeDungeon?.type,
            dungeonWidth = activeDungeon?.width ?: 0,
            dungeonHeight = activeDungeon?.height ?: 0,
            dungeonTiles = activeDungeon?.tiles?.toList() ?: emptyList(),
            currentBiome = currentBiomeAtHead(),
            dayPhase = if (isUnderground) DayPhase.NIGHT else currentDayPhase(),
            weather = weather,
            hp = hp,
            maxHp = maxHpValue(),
            hurtFlashAlpha = hurtFlashAlpha,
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
            creatures = if (isUnderground) emptyList() else world.creatures.map { it.data },
            enemies = enemies,
            activeBoss = activeBoss,
            merchants = if (isUnderground) emptyList() else world.merchants.values.toList(),
            unlockedRecipes = unlockedRecipes.toSet(),
            unlockedBiomes = unlockedBiomes.toSet(),
            quests = buildQuests(),
            buildModeItem = buildModeItem,
            buildRotation = buildRotation,
            buildPreviewPos = previewPos,
            buildPreviewValid = buildModeItem != null && canPlaceAt(previewPos),
            openPanel = openPanel,
            nearWorkbench = isNearStructureType(gHead, SurvivalItemType.WORKBENCH),
            nearCampfire = isNearStructureType(gHead, SurvivalItemType.CAMPFIRE),
            nearChest = isNearStructureType(gHead, SurvivalItemType.CHEST) || isNearStructureType(gHead, SurvivalItemType.IMPROVED_CHEST),
            nearBed = isNearStructureType(gHead, SurvivalItemType.BED),
            nearMerchant = findNearestMerchant(head),
            contextActionLabel = computeContextActionLabel(head),
            activeNotice = activeNotice,
            chestReveal = chestReveal,
            compassBearing = compass,
            minimapPoints = buildMinimap(gHead)
        )
    }

    private fun buildMinimap(head: GridPos): List<SurvivalMinimapPoint> {
        val radius = 28
        val pts = ArrayList<SurvivalMinimapPoint>(600)
        val dun = activeDungeon
        if (isUnderground && dun != null) {
            for (dy in -radius..radius step 2) {
                for (dx in -radius..radius step 2) {
                    val gx = head.x + dx
                    val gy = head.y + dy
                    if (gx in 0 until dun.width && gy in 0 until dun.height) {
                        val tile = dun.tiles[gy * dun.width + gx]
                        val col = when (tile) {
                            DungeonTileKind.WALL, DungeonTileKind.SECRET_WALL -> dun.type.wallColor.toArgb()
                            DungeonTileKind.FLOOR, DungeonTileKind.HEATED_FLOOR, DungeonTileKind.RUNE_FLOOR -> dun.type.floorLight.toArgb()
                            DungeonTileKind.VOID -> Color.Black.toArgb()
                        }
                        pts.add(SurvivalMinimapPoint(dx, dy, col, 0))
                    }
                }
            }
            dun.nodes.values.forEach { n ->
                if (!n.looted) {
                    val dx = n.gx - head.x
                    val dy = n.gy - head.y
                    if (abs(dx) <= radius && abs(dy) <= radius && (n.type.chestTier != null || n.type == ResourceNodeType.UNDERGROUND_EXIT)) {
                        pts.add(SurvivalMinimapPoint(dx, dy, n.type.accentColor.toArgb(), 2))
                    }
                }
            }
            dun.enemies.forEach { en ->
                val dx = en.x.roundToInt() - head.x
                val dy = en.y.roundToInt() - head.y
                if (abs(dx) <= radius && abs(dy) <= radius) {
                    pts.add(SurvivalMinimapPoint(dx, dy, Color(0xFFFF5E6C).toArgb(), 3))
                }
            }
        } else {
            for (dy in -radius..radius step 2) {
                for (dx in -radius..radius step 2) {
                    val gx = head.x + dx
                    val gy = head.y + dy
                    if (world.isExplored(gx, gy, false)) {
                        pts.add(SurvivalMinimapPoint(dx, dy, world.surfaceBiomeAt(gx, gy).accentColor.toArgb(), 0))
                    }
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
        val summaries = world.exportDungeonSummaries().map { sum ->
            val defeated = defeatedEnemiesByDungeon[sum.id] ?: sum.defeatedEnemyIds
            PersistedDungeonSummary(
                id = sum.id,
                seed = sum.seed,
                type = sum.type,
                returnSurfaceGx = sum.returnSurfaceGx,
                returnSurfaceGy = sum.returnSurfaceGy,
                openedNodeIds = sum.openedNodeIds,
                defeatedEnemyIds = defeated,
                openedSecrets = sum.openedSecrets,
                bossDefeated = sum.bossDefeated
            )
        }
        val save = SurvivalSaveData(
            seed = world.seed,
            segments = snakePoints.map { GridPos(it.x.roundToInt(), it.y.roundToInt()) },
            snakePoints = snakePoints.toList(),
            headAngleRad = headAngleRad,
            direction = SurvivalMovementEngine.angleToNearestCardinal(headAngleRad),
            isUnderground = isUnderground,
            activeDungeonId = activeDungeon?.id,
            hp = hp,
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
            completedQuests = completedQuests.toSet(),
            dungeons = summaries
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
