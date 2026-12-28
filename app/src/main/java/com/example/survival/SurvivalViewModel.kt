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
import com.example.model.SwallowedFoodPulse
import com.example.survival.data.SurvivalRepository
import com.example.survival.data.SurvivalSaveData
import com.example.survival.data.SurvivalSeedHelper
import com.example.survival.data.SurvivalSlotSummary
import com.example.survival.engine.DungeonPuzzles
import com.example.survival.engine.PersistedDungeonSummary
import com.example.survival.engine.SurvivalCombatHelper
import com.example.survival.engine.SurvivalEcosystems
import com.example.survival.engine.SurvivalInventoryHelper
import com.example.survival.engine.SurvivalLootTables
import com.example.survival.engine.SurvivalMovementEngine
import com.example.survival.engine.SurvivalWorldManager
import com.example.survival.model.BossAttackTelegraph
import com.example.survival.model.ChestLootReveal
import com.example.survival.model.ChestTier
import com.example.survival.model.ComputedEquipmentBonuses
import com.example.survival.model.CraftRecipe
import com.example.survival.model.DayPhase
import com.example.survival.model.DungeonClueNote
import com.example.survival.model.DungeonEnemy
import com.example.survival.model.DungeonInstance
import com.example.survival.model.DungeonTileKind
import com.example.survival.model.EnemyKind
import com.example.survival.model.EquipmentSlot
import com.example.survival.model.EvolutionBranch
import com.example.survival.model.EvolutionTreeCatalog
import com.example.survival.model.EvolutionTrialPrompt
import com.example.survival.model.FallingMeteoriteEvent
import com.example.survival.model.FoodEffectType
import com.example.survival.model.FurnaceSmeltCatalog
import com.example.survival.model.FurnaceState
import com.example.survival.model.IncomingTradeInvite
import com.example.survival.model.InventorySlot
import com.example.survival.model.ItemCategory
import com.example.survival.model.LoopEffectEvent
import com.example.survival.model.MapPin
import com.example.survival.model.MapSnapshotTile
import com.example.survival.model.MerchantNpc
import com.example.survival.model.MerchantOffer
import com.example.survival.model.MeteorImpactEffect
import com.example.survival.model.MultiplayerRole
import com.example.survival.model.PlacedStructure
import com.example.survival.model.RemotePlayerState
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
import com.example.survival.model.TeleportEffectEvent
import com.example.survival.model.TradeOfferEntry
import com.example.survival.model.BossLaserBeamEffect
import com.example.survival.model.DungeonMechanismKind
import com.example.survival.model.TradeSessionState
import com.example.survival.model.WalkInDungeonLayout
import com.example.survival.model.WeatherType
import com.example.survival.model.WorldDifficulty
import com.example.survival.model.WorldDropItem
import com.example.survival.model.WorldLightningBolt
import com.example.survival.multiplayer.DiscoveredLanRoom
import com.example.survival.multiplayer.FirestoreMultiplayerTransport
import com.example.survival.multiplayer.LanMultiplayerTransport
import com.example.survival.multiplayer.LanProtocol
import com.example.survival.multiplayer.LobbyPlayerSummary
import com.example.survival.multiplayer.MultiplayerCodec
import com.example.survival.multiplayer.MultiplayerLobbyState
import com.example.survival.multiplayer.MultiplayerMode
import com.example.survival.multiplayer.OperationType
import com.example.survival.multiplayer.handleFirestoreError
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.EnumMap
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

class SurvivalViewModel(
    private val survivalRepo: SurvivalRepository,
    private val firestoreTransport: FirestoreMultiplayerTransport? = null
) : ViewModel() {

    private val soundEngine = SoundEngine()
    private val world = SurvivalWorldManager()
    private val random = Random(System.currentTimeMillis())
    private val lanTransport = LanMultiplayerTransport()

    private val _renderState = MutableStateFlow(SurvivalRenderState())
    val renderState: StateFlow<SurvivalRenderState> = _renderState.asStateFlow()

    private val _particles = MutableStateFlow<List<FloatingParticle>>(emptyList())
    val particles: StateFlow<List<FloatingParticle>> = _particles.asStateFlow()

    private val _hasSave = MutableStateFlow(false)
    val hasSave: StateFlow<Boolean> = _hasSave.asStateFlow()

    private val _savedLevel = MutableStateFlow(1)
    val savedLevel: StateFlow<Int> = _savedLevel.asStateFlow()

    private val _saveSlots = MutableStateFlow<List<SurvivalSlotSummary>>(emptyList())
    val saveSlots: StateFlow<List<SurvivalSlotSummary>> = _saveSlots.asStateFlow()

    private val _lobbyState = MutableStateFlow(
        MultiplayerLobbyState(playerId = "p_${UUID.randomUUID().toString().take(8)}")
    )
    val lobbyState: StateFlow<MultiplayerLobbyState> = _lobbyState.asStateFlow()

    private var loopJob: Job? = null
    private var mpSyncJob: Job? = null
    private var reconnectJob: Job? = null
    private var onlinePublicServersJob: Job? = null
    private val activeParticles = ArrayList<FloatingParticle>(96)
    var onSpecialSkinUnlocked: ((String) -> Unit)? = null
    var onBiomeUnlocked: ((String) -> Unit)? = null

    // Continuous Snake State & Touch Steering
    private val snakePoints = ArrayList<SnakePoint>(48)
    private var headAngleRad = 0f
    private var touchActive = false
    private var inputDirX = 0f
    private var inputDirY = 0f
    private var lastMoveDirX = 1f
    private var lastMoveDirY = 0f
    private var inputAllowReverse = false
    private var touchSpeedRamp = 0f
    private var isReversing = false
    private var growthAnimTimer = 0f
    private val swallowedPulses = ArrayList<SwallowedFoodPulse>(8)

    private var cameraX = 0f
    private var cameraY = 0f
    private var elapsedTime = 0f

    // Layer / Dungeon State
    private var isUnderground = false
    private var activeDungeon: DungeonInstance? = null
    private val defeatedEnemiesByDungeon = HashMap<String, MutableSet<String>>()
    private val openedDungeonSecrets = HashSet<String>()
    private val bossTelegraphs = ArrayList<BossAttackTelegraph>(8)
    private val activeBossBeams = ArrayList<BossLaserBeamEffect>(8)
    private var hazardDamageCooldownSec = 0f
    private var shieldHintCooldownSec = 0f
    private var activeClueNote: DungeonClueNote? = null

    // World Drops, Loop Harvest, Chests & Map Snapshot
    private val worldDrops = ArrayList<WorldDropItem>(32)
    private val loopEffects = ArrayList<LoopEffectEvent>(12)
    private var loopCooldownSec = 0f
    private var activeChestNodeId: String? = null
    private var activeChestTitle: String = "Содержимое сундука"
    private val furnaceStates = HashMap<String, FurnaceState>(16)
    private var activeFurnaceId: String? = null
    private var cachedMapSnapshotTiles: List<MapSnapshotTile> = emptyList()
    private var mapSnapshotRefreshTimer = 0f
    private var cachedMinimapPoints: List<SurvivalMinimapPoint> = emptyList()
    private var minimapRefreshTimer = 99f
    private var lastMinimapHead: GridPos? = null
    private var lastMinimapUnderground: Boolean? = null
    private var cachedQuests: List<SurvivalQuest>? = null
    private var cachedDungeonTilesId: String? = null
    private var cachedDungeonTilesSecretCount: Int = -1
    private var cachedDungeonTilesPuzzleSolved: Boolean = false
    private var cachedDungeonTilesList: List<DungeonTileKind> = emptyList()
    private val persistMutex = Mutex()

    // Survival Stats & Location-Gated Evolution
    private var hp = 100f
    private var invulnTimer = 0f
    private var hurtFlashAlpha = 0f
    private var heatDamageTimer = 0f
    private var playerAttackCooldownSec = 0f
    private var hunger = 100f
    private var energy = 100f
    private var coins = 20
    private var level = 1
    private var xp = 0
    private var skillPoints = 0
    private val skillLevels = mutableMapOf<SkillBranch, Int>()
    private val evolutionLevels = mutableMapOf<String, Int>()
    private val completedTrialShrineIds = mutableSetOf<String>()
    private var activeTrialPrompt: EvolutionTrialPrompt? = null
    private var activeTrialShrinePos: GridPos? = null
    private var altarPointerTarget: GridPos? = null
    private var lastChestBumpId: String? = null
    private var lastChestBumpElapsed: Float = -10f
    private var buffs = SurvivalBuffState()
    private var timeOfDaySec = 36f
    private var weather = WeatherType.CLEAR
    private var visualWeather = WeatherType.CLEAR
    private var weatherIntensity = 0f
    private var lightningFlashAlpha = 0f
    private var lightningCooldownSec = 5f
    private var lightningSeed = 0
    private val fallingMeteorites = ArrayList<FallingMeteoriteEvent>(4)
    private val meteorImpacts = ArrayList<MeteorImpactEffect>(4)
    private val worldLightningBolts = ArrayList<WorldLightningBolt>(6)
    private val teleportEffects = ArrayList<TeleportEffectEvent>(4)
    private val lightningTileCooldowns = HashMap<Long, Float>(32)
    private var screenShakeMagnitude = 0f
    private var weatherTimer = 42f
    private var eventTimer = 42f
    private var trapTimer = 0f
    private var autoSaveTimer = 0f
    private var shortTreeHintCooldown = 0f
    private val dungeonDoorOpenStates = HashMap<String, Float>()
    private val surfaceDungeonEnemies = HashMap<String, MutableList<DungeonEnemy>>(8)
    private var dungeonTransitionCooldownSec = 0f
    private var lockedDungeonNoticeCooldownSec = 0f
    private var dungeonDoorDustTimer = 0f
    private var mustLeaveExitThreshold = false
    private var lastExitedEntranceId: String? = null

    // Inventory, Equipment & Craft Holding Cell
    private val inventory = MutableList(20) { InventorySlot() }
    private val baseStorage = MutableList(24) { InventorySlot() }
    private val equipment: MutableMap<EquipmentSlot, SurvivalItemType?> = EnumMap(EquipmentSlot::class.java)
    private var craftHoldingSlot: InventorySlot? = null

    private val unlockedRecipes = mutableSetOf<String>()
    private val unlockedBiomes = mutableSetOf(BiomeType.GREEN_PLAINS.id)
    private val questProgress = mutableMapOf<String, Int>()
    private val completedQuests = mutableSetOf<String>()

    private var buildModeItem: SurvivalItemType? = null
    private var buildRotation = 0
    private var openPanel = SurvivalPanel.NONE
    private var isPaused = false
    private var activeNotice: SurvivalHudNotice? = null
    private var noticeTimer = 0f
    private var chestReveal: ChestLootReveal? = null

    // Active Save Slot & Profile Metadata
    private var activeSlotId: Int? = null
    private var activeSlotName: String = "Мой мир"
    private var characterName: String = "Путник"
    private var worldDifficulty: WorldDifficulty = WorldDifficulty.NORMAL

    // Multiplayer Runtime State
    private var multiplayerRole = MultiplayerRole.SOLO
    private var isOnlineSession = false
    private var mpRoomId: String = ""
    private var onlineRoomHostUid: String = ""
    private var mpHostIp: String = "127.0.0.1"
    private var mpHostPort: Int = LanProtocol.DEFAULT_TCP_PORT
    private var mpConnectionWarning: String? = null
    private val peerIdToPlayerId = ConcurrentHashMap<String, String>()
    private val playerIdToPeerId = ConcurrentHashMap<String, String>()
    private val playerIdToUid = ConcurrentHashMap<String, String>()
    private val uidToPlayerId = ConcurrentHashMap<String, String>()
    private val remotePlayersMap = ConcurrentHashMap<String, RemotePlayerState>()
    private val remoteInterpolator = com.example.survival.multiplayer.RemotePlayerInterpolator()
    private var incomingTrade: IncomingTradeInvite? = null
    private var activeTrade: TradeSessionState? = null
    private var lastTouchWorldPoint: SnakePoint? = null

    init {
        viewModelScope.launch {
            val initialSlots = withContext(Dispatchers.IO) { survivalRepo.listSlots() }
            _saveSlots.value = initialSlots
            val top = initialSlots.firstOrNull()
            if (top != null) {
                activeSlotId = top.slotId
                activeSlotName = top.slotName
                _hasSave.value = true
                _savedLevel.value = top.level
                withContext(Dispatchers.IO) { survivalRepo.loadSlot(top.slotId) }?.let { save ->
                    _lobbyState.update {
                        it.copy(
                            playerName = save.mpName,
                            selectedColorArgb = save.mpColorArgb
                        )
                    }
                }
            }
            survivalRepo.slotsFlow.collect { slots ->
                _saveSlots.value = slots
                val first = slots.firstOrNull()
                _hasSave.value = first != null
                _savedLevel.value = first?.level ?: 1
            }
        }
    }

    fun getSurfaceTileArgb(gx: Int, gy: Int): Int = world.surfaceTileArgb(gx, gy)

    fun getSurfaceBiomeAt(gx: Int, gy: Int): BiomeType = world.surfaceTileBiomeAt(gx, gy)

    fun getSurfaceStructureInfoAt(gx: Int, gy: Int): com.example.survival.engine.SurfaceStructureInfo? =
        world.getSurfaceStructureInfoAt(gx, gy)

    fun startOrContinueSurvival(forceNewWorld: Boolean = false) {
        stopMultiplayerSession(disconnectClients = true, keepProfile = true)
        multiplayerRole = MultiplayerRole.SOLO
        isOnlineSession = false
        loopJob?.cancel()
        viewModelScope.launch {
            val slots = withContext(Dispatchers.IO) { survivalRepo.listSlots() }
            if (!forceNewWorld && slots.isNotEmpty()) {
                val target = slots.first()
                val save = withContext(Dispatchers.IO) { survivalRepo.loadSlot(target.slotId) }
                if (save != null) {
                    activeSlotId = target.slotId
                    activeSlotName = target.slotName
                    applySaveData(save)
                } else {
                    activeSlotId = null
                    activeSlotName = target.slotName
                    initFreshSurvivalWorld(slotName = activeSlotName)
                }
            } else {
                activeSlotId = null
                activeSlotName = if (slots.isEmpty()) "Мой мир" else "Мир #${slots.size + 1}"
                initFreshSurvivalWorld(slotName = activeSlotName)
            }
            prepareRuntimeStart()
            publishRenderState()
            startLoop()
        }
    }

    fun startSurvivalSlot(slotId: Int) {
        stopMultiplayerSession(disconnectClients = true, keepProfile = true)
        multiplayerRole = MultiplayerRole.SOLO
        isOnlineSession = false
        loopJob?.cancel()
        viewModelScope.launch {
            val summary = _saveSlots.value.firstOrNull { it.slotId == slotId }
            val loaded = withContext(Dispatchers.IO) { survivalRepo.loadSlot(slotId) }
            activeSlotId = slotId
            activeSlotName = summary?.slotName ?: "Мой мир"
            if (loaded != null) {
                applySaveData(loaded)
            } else {
                initFreshSurvivalWorld(customSeed = summary?.seed?.takeIf { it != 0L }, slotName = activeSlotName)
            }
            prepareRuntimeStart()
            publishRenderState()
            startLoop()
        }
    }

    fun createAndStartSurvivalSlot(
        slotName: String,
        seedInput: String,
        characterNameInput: String = "Путник",
        difficulty: WorldDifficulty = WorldDifficulty.NORMAL
    ) {
        stopMultiplayerSession(disconnectClients = true, keepProfile = true)
        multiplayerRole = MultiplayerRole.SOLO
        isOnlineSession = false
        loopJob?.cancel()
        viewModelScope.launch {
            val existingCount = withContext(Dispatchers.IO) { survivalRepo.listSlots().size }
            val cleanName = slotName.trim().take(24).ifEmpty { "Мир #${existingCount + 1}" }
            val cleanChar = characterNameInput.trim().take(20).ifEmpty { "Путник" }
            val parsedSeed = SurvivalSeedHelper.parseSeedInput(seedInput) ?: SurvivalSeedHelper.generateRandomSeed()
            activeSlotId = null
            activeSlotName = cleanName
            characterName = cleanChar
            worldDifficulty = difficulty
            _lobbyState.update { it.copy(playerName = cleanChar) }
            initFreshSurvivalWorld(customSeed = parsedSeed, slotName = cleanName)
            prepareRuntimeStart()
            publishRenderState()
            startLoop()
        }
    }

    fun renameSurvivalSlot(slotId: Int, newName: String) {
        val clean = newName.trim().take(24)
        if (clean.isEmpty()) return
        viewModelScope.launch {
            survivalRepo.renameSlot(slotId, clean)
            if (activeSlotId == slotId) {
                activeSlotName = clean
                if (_renderState.value.isActive) {
                    publishRenderState()
                }
            }
        }
    }

    fun updateSlotMetadata(
        slotId: Int,
        newSlotName: String,
        newCharacterName: String,
        newDifficulty: WorldDifficulty
    ) {
        viewModelScope.launch {
            survivalRepo.updateSlotMetadata(slotId, newSlotName, newCharacterName, newDifficulty)
            if (activeSlotId == slotId) {
                activeSlotName = newSlotName.trim().take(24).ifEmpty { activeSlotName }
                characterName = newCharacterName.trim().take(20).ifEmpty { characterName }
                worldDifficulty = newDifficulty
                _lobbyState.update { it.copy(playerName = characterName) }
                if (_renderState.value.isActive) {
                    publishRenderState()
                }
            }
        }
    }

    fun deleteSurvivalSlot(slotId: Int) {
        viewModelScope.launch {
            survivalRepo.deleteSlot(slotId)
            if (activeSlotId == slotId) {
                activeSlotId = null
            }
        }
    }

    private fun prepareRuntimeStart() {
        isPaused = false
        openPanel = SurvivalPanel.NONE
        buildModeItem = null
        chestReveal = null
        activeClueNote = null
        activeChestNodeId = null
        activeFurnaceId = null
        incomingTrade = null
        activeTrade = null
        mpConnectionWarning = null
        minimapRefreshTimer = 99f
        lastMinimapHead = null
        lastMinimapUnderground = null
        resetTouchInput()
        refreshInteractiveMapSnapshotNow()
    }

    fun refreshInteractiveMapSnapshotNow() {
        val gHead = gridHeadPos()
        cachedMapSnapshotTiles = world.buildInteractiveMapSnapshot(gHead.x, gHead.y, isUnderground, activeDungeon)
        if (_renderState.value.isActive) publishRenderState()
    }

    fun dismissClueNote() {
        activeClueNote = null
        publishRenderState()
    }

    fun pauseAndExit() {
        loopJob?.cancel()
        loopJob = null
        resetTouchInput()
        if (multiplayerRole == MultiplayerRole.HOST || multiplayerRole == MultiplayerRole.SOLO) {
            persistNow()
        }
        if (multiplayerRole != MultiplayerRole.SOLO) {
            stopMultiplayerSession(disconnectClients = true, keepProfile = true)
        }
        _renderState.update { it.copy(isActive = false, isPaused = false, activeBoss = null) }
    }

    fun setPaused(paused: Boolean) {
        isPaused = paused
        if (paused) {
            resetTouchInput()
            if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
        }
        publishRenderState()
    }

    fun openPanel(panel: SurvivalPanel) {
        soundEngine.playUiClick()
        resetTouchInput()
        if (openPanel == panel) {
            openPanel = SurvivalPanel.NONE
            if (panel == SurvivalPanel.FURNACE) activeFurnaceId = null
        } else {
            openPanel = panel
            if (panel != SurvivalPanel.FURNACE) activeFurnaceId = null
        }
        publishRenderState()
    }

    fun dismissChestReveal() {
        chestReveal = null
        publishRenderState()
    }

    /**
     * Touch-screen directional control relative to snake head:
     * touching moves toward finger; releasing cleanly decelerates to 0.
     */
    fun onTouchMoveInput(
        dirX: Float,
        dirY: Float,
        allowReverse: Boolean,
        isTouching: Boolean,
        touchWorldX: Float? = null,
        touchWorldY: Float? = null
    ) {
        if (isPaused || (openPanel != SurvivalPanel.NONE && openPanel != SurvivalPanel.TRADE) || chestReveal != null) {
            resetTouchInput()
            return
        }
        touchActive = isTouching && hypot(dirX, dirY) >= 0.05f
        if (touchActive) {
            val len = hypot(dirX, dirY).coerceAtLeast(0.001f)
            inputDirX = (dirX / len).coerceIn(-1f, 1f)
            inputDirY = (dirY / len).coerceIn(-1f, 1f)
            lastMoveDirX = inputDirX
            lastMoveDirY = inputDirY
            inputAllowReverse = allowReverse
            lastTouchWorldPoint = if (touchWorldX != null && touchWorldY != null) SnakePoint(touchWorldX, touchWorldY) else null
        } else {
            inputDirX = 0f
            inputDirY = 0f
            inputAllowReverse = false
            lastTouchWorldPoint = null
        }
    }

    // Legacy adapter for hardware keyboard WASD / arrow navigation
    fun onJoystickInput(dx: Float, dy: Float) {
        val len = hypot(dx, dy)
        if (len >= 0.08f) {
            onTouchMoveInput(dx / len, dy / len, allowReverse = true, isTouching = true)
        } else {
            onTouchMoveInput(0f, 0f, allowReverse = false, isTouching = false)
        }
    }

    private fun resetTouchInput() {
        touchActive = false
        inputDirX = 0f
        inputDirY = 0f
        inputAllowReverse = false
        touchSpeedRamp = 0f
        lastTouchWorldPoint = null
    }

    // ==================== INITIALIZATION & SAVE ====================

    private fun initFreshSurvivalWorld(
        customSeed: Long? = null,
        slotName: String = activeSlotName,
        persistSlot: Boolean = true
    ) {
        val newSeed = customSeed?.takeIf { it != 0L } ?: SurvivalSeedHelper.generateRandomSeed()
        activeSlotName = slotName.trim().take(24).ifEmpty { "Мой мир" }
        world.reset(newSeed, newWorldGenVersion = 2)
        defeatedEnemiesByDungeon.clear()
        openedDungeonSecrets.clear()
        worldDrops.clear()
        loopEffects.clear()
        bossTelegraphs.clear()
        fallingMeteorites.clear()
        meteorImpacts.clear()
        worldLightningBolts.clear()
        teleportEffects.clear()
        lightningTileCooldowns.clear()
        screenShakeMagnitude = 0f
        activeClueNote = null
        activeChestNodeId = null
        furnaceStates.clear()
        activeFurnaceId = null
        loopCooldownSec = 0f

        snakePoints.clear()
        for (i in 0 until 14) {
            snakePoints.add(SnakePoint(-i * SurvivalMovementEngine.SEGMENT_SPACING, 0f))
        }
        headAngleRad = 0f
        isReversing = false
        growthAnimTimer = 0f
        swallowedPulses.clear()
        cameraX = 0f
        cameraY = 0f
        isUnderground = false
        activeDungeon = null

        hp = 100f
        playerAttackCooldownSec = 0f
        hunger = 100f
        energy = 100f
        coins = 25
        level = 1
        xp = 0
        skillPoints = 0
        skillLevels.clear()
        evolutionLevels.clear()
        completedTrialShrineIds.clear()
        activeTrialPrompt = null
        activeTrialShrinePos = null
        altarPointerTarget = null
        lastChestBumpId = null
        lastChestBumpElapsed = -10f
        buffs = SurvivalBuffState()
        timeOfDaySec = 36f
        weather = WeatherType.CLEAR
        visualWeather = WeatherType.CLEAR
        weatherIntensity = 0f
        lightningFlashAlpha = 0f
        lightningCooldownSec = 5f
        dungeonDoorOpenStates.clear()
        surfaceDungeonEnemies.clear()
        activeBossBeams.clear()
        hazardDamageCooldownSec = 0f
        shieldHintCooldownSec = 0f
        dungeonTransitionCooldownSec = 0f
        lockedDungeonNoticeCooldownSec = 0f
        mustLeaveExitThreshold = false
        lastExitedEntranceId = null

        inventory.clear()
        repeat(20) { inventory.add(InventorySlot()) }
        baseStorage.clear()
        repeat(24) { baseStorage.add(InventorySlot()) }
        equipment.clear()
        craftHoldingSlot = null

        SurvivalInventoryHelper.addItem(inventory, 20, SurvivalItemType.RED_APPLE, 2)
        SurvivalInventoryHelper.addItem(inventory, 20, SurvivalItemType.BERRY, 4)
        SurvivalInventoryHelper.addItem(inventory, 20, SurvivalItemType.TORCH, 2)
        SurvivalInventoryHelper.addItem(inventory, 20, SurvivalItemType.HEALING_POTION, 1)
        unlockedRecipes.clear()
        unlockedBiomes.clear()
        unlockedBiomes.add(BiomeType.GREEN_PLAINS.id)
        onBiomeUnlocked?.invoke(BiomeType.GREEN_PLAINS.id)
        questProgress.clear()
        completedQuests.clear()
        cachedQuests = null
        cachedDungeonTilesId = null

        world.markExploredAround(0, 0, discoveryRadius(), false)
        world.ensureCreaturesAround(GridPos(0, 0), false, random)
        world.ensureMerchantNearby(GridPos(0, 0), false, random)
        refreshInteractiveMapSnapshotNow()
        showNotice("Добро пожаловать, $characterName!", "Мир «$activeSlotName» • Сид: $newSeed", Color(0xFF4F9D7A))
        if (persistSlot && multiplayerRole != MultiplayerRole.CLIENT) persistNow()
    }

    private fun applySaveData(save: SurvivalSaveData) {
        world.reset(save.seed, save.worldGenVersion)
        defeatedEnemiesByDungeon.clear()
        surfaceDungeonEnemies.clear()
        activeBossBeams.clear()
        hazardDamageCooldownSec = 0f
        shieldHintCooldownSec = 0f
        worldDrops.clear()
        loopEffects.clear()
        bossTelegraphs.clear()
        fallingMeteorites.clear()
        meteorImpacts.clear()
        worldLightningBolts.clear()
        teleportEffects.clear()
        lightningTileCooldowns.clear()
        screenShakeMagnitude = 0f
        activeClueNote = null
        activeChestNodeId = null
        furnaceStates.clear()
        activeFurnaceId = null
        activeTrialPrompt = null
        activeTrialShrinePos = null
        characterName = save.characterName.ifBlank { save.mpName }.ifBlank { "Путник" }
        worldDifficulty = save.difficulty

        save.dungeons.forEach { sum ->
            world.savedDungeonSummaries[sum.id] = sum
            defeatedEnemiesByDungeon[sum.id] = sum.defeatedEnemyIds.toMutableSet()
        }

        snakePoints.clear()
        if (save.snakePoints.isNotEmpty()) {
            snakePoints.addAll(save.snakePoints)
        } else {
            save.segments.forEach { s -> snakePoints.add(SnakePoint(s.x.toFloat(), s.y.toFloat())) }
        }
        if (snakePoints.isEmpty()) {
            for (i in 0 until 14) snakePoints.add(SnakePoint(-i * SurvivalMovementEngine.SEGMENT_SPACING, 0f))
        }
        headAngleRad = save.headAngleRad
        isUnderground = save.isUnderground
        skillLevels.clear()
        skillLevels.putAll(save.skillLevels)
        evolutionLevels.clear()
        evolutionLevels.putAll(save.evolutionLevels)
        completedTrialShrineIds.clear()
        completedTrialShrineIds.addAll(save.completedTrialShrines)
        world.unlockedDungeonIds.clear()
        world.unlockedDungeonIds.addAll(save.unlockedDungeonIds)
        altarPointerTarget = save.altarPointerTarget
        lastChestBumpId = null
        lastChestBumpElapsed = -10f
        syncLegacySkillLevelsFromEvolution()

        equipment.clear()
        equipment.putAll(save.equipment)
        craftHoldingSlot = save.craftHoldingSlot

        hp = save.hp.coerceIn(1f, maxHpValue())
        hunger = save.hunger
        energy = save.energy
        coins = save.coins
        level = save.level
        xp = save.xp
        skillPoints = 0
        timeOfDaySec = save.timeOfDaySec
        weather = runCatching { WeatherType.valueOf(save.weatherId) }.getOrDefault(WeatherType.CLEAR)
        visualWeather = weather
        weatherIntensity = save.weatherIntensity.coerceIn(0f, 1f)
        lightningFlashAlpha = 0f

        val cap = currentInventoryCapacity()
        inventory.clear()
        inventory.addAll(save.inventory)
        SurvivalInventoryHelper.normalizeSlots(inventory, cap)

        save.structures.forEach { st ->
            world.putStructure(st)
        }
        baseStorage.clear()
        baseStorage.addAll(save.baseStorage)
        SurvivalInventoryHelper.normalizeSlots(baseStorage, storageCapacity())

        save.modifiedNodes.forEach { n ->
            if (n.type != ResourceNodeType.EVOLUTION_SHRINE) {
                world.nodeOverrides[n.id] = n
            }
        }
        save.dynamicNodes.forEach { n ->
            if (n.type != ResourceNodeType.EVOLUTION_SHRINE) {
                world.dynamicNodes[n.id] = n
            }
        }
        save.tamedCreatures.forEach { cr -> world.creatures.add(SurvivalWorldManager.WorldCreatureWrapper(cr)) }
        worldDrops.addAll(save.worldDrops)
        save.chestInventories.forEach { (nodeId, slots) ->
            world.chestInventories[nodeId] = slots.map { it.copy() }.toMutableList()
        }
        save.furnaces.forEach { st ->
            furnaceStates[st.id] = st
        }
        if (save.exploredSurfaceKeys.isNotEmpty()) {
            world.exploredSurface.addAll(save.exploredSurfaceKeys)
            world.recomputeSurfaceBoundsFromSet()
        }
        if (save.exploredUndergroundKeys.isNotEmpty()) {
            world.exploredUnderground.addAll(save.exploredUndergroundKeys)
        }
        world.mapPins.clear()
        world.mapPins.addAll(save.mapPins)

        unlockedBiomes.clear()
        unlockedBiomes.addAll(save.unlockedBiomes)
        unlockedBiomes.forEach { bId -> onBiomeUnlocked?.invoke(bId) }
        unlockedRecipes.clear()
        unlockedRecipes.addAll(save.unlockedRecipes)
        questProgress.clear()
        questProgress.putAll(save.questProgress)
        completedQuests.clear()
        completedQuests.addAll(save.completedQuests)
        completedQuests.forEach { qId ->
            questRewardSkinFor(qId)?.let { skinId -> onSpecialSkinUnlocked?.invoke(skinId) }
        }
        cachedQuests = null
        cachedDungeonTilesId = null

        _lobbyState.update {
            it.copy(
                playerName = save.mpName,
                selectedColorArgb = save.mpColorArgb
            )
        }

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
        refreshInteractiveMapSnapshotNow()
    }

    // ==================== MAIN SIMULATION LOOP ====================

    private fun startLoop() {
        loopJob?.cancel()
        loopJob = viewModelScope.launch {
            var lastNs = System.nanoTime()
            while (isActive && _renderState.value.isActive) {
                val now = System.nanoTime()
                val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNs = now
                if (!isPaused && (openPanel == SurvivalPanel.NONE || openPanel == SurvivalPanel.TRADE) && chestReveal == null) {
                    tickSimulation(dt)
                } else if (!isPaused && openPanel == SurvivalPanel.FURNACE) {
                    tickFurnaceModalStep(dt)
                }
                delay(16L)
            }
        }
    }

    private fun tickFurnaceModalStep(dt: Float) {
        elapsedTime += dt
        if (activeNotice != null) {
            noticeTimer -= dt
            if (noticeTimer <= 0f) activeNotice = null
        }
        val activeBefore = activeFurnaceId?.let { furnaceStates[it] }
        tickFurnaces(dt)
        val activeAfter = activeFurnaceId?.let { furnaceStates[it] }
        if (activeAfter != activeBefore || (activeAfter?.isBurning == true)) {
            publishRenderState()
        }
    }

    private fun tickSimulation(dt: Float) {
        elapsedTime += dt
        if (activeNotice != null) {
            noticeTimer -= dt
            if (noticeTimer <= 0f) activeNotice = null
        }
        if (growthAnimTimer > 0f) growthAnimTimer = (growthAnimTimer - dt).coerceAtLeast(0f)
        swallowedPulses.removeAll { (elapsedTime - it.eatenAtTime) > it.durationSec }
        if (invulnTimer > 0f) invulnTimer = (invulnTimer - dt).coerceAtLeast(0f)
        if (hurtFlashAlpha > 0f) hurtFlashAlpha = (hurtFlashAlpha - dt * 1.8f).coerceAtLeast(0f)
        if (shortTreeHintCooldown > 0f) shortTreeHintCooldown = (shortTreeHintCooldown - dt).coerceAtLeast(0f)
        if (playerAttackCooldownSec > 0f) playerAttackCooldownSec = (playerAttackCooldownSec - dt).coerceAtLeast(0f)
        if (loopCooldownSec > 0f) loopCooldownSec = (loopCooldownSec - dt).coerceAtLeast(0f)
        tickFurnaces(dt)

        // Update visual closed-loop trail fade
        for (i in loopEffects.lastIndex downTo 0) {
            val le = loopEffects[i]
            val rem = le.remainingSec - dt
            if (rem <= 0f) loopEffects.removeAt(i) else loopEffects[i] = le.copy(remainingSec = rem)
        }

        // Update boss AoE telegraph countdowns & trigger impact
        val curHead = snakePoints.firstOrNull()
        for (i in bossTelegraphs.lastIndex downTo 0) {
            val tg = bossTelegraphs[i]
            val rem = tg.remainingSec - dt
            if (rem <= 0f) {
                bossTelegraphs.removeAt(i)
                soundEngine.playBossAttack()
                spawnBurst(tg.x, tg.y, Color(tg.colorArgb), 14)
                if (curHead != null &&
                    hypot(curHead.x - tg.x, curHead.y - tg.y) <= tg.radius &&
                    world.hasLineOfSight(tg.x, tg.y, curHead.x, curHead.y, isUnderground, activeDungeon)
                ) {
                    damageSnake(tg.damage * worldDifficulty.enemyDamageMult, isMagicAttack = tg.isMagic, sourceLabel = "Удар босса")
                }
            } else {
                bossTelegraphs[i] = tg.copy(remainingSec = rem)
            }
        }

        // Update active boss laser beams / judgement lightning effects
        if (hazardDamageCooldownSec > 0f) hazardDamageCooldownSec = (hazardDamageCooldownSec - dt).coerceAtLeast(0f)
        if (shieldHintCooldownSec > 0f) shieldHintCooldownSec = (shieldHintCooldownSec - dt).coerceAtLeast(0f)
        for (i in activeBossBeams.lastIndex downTo 0) {
            val bm = activeBossBeams[i]
            val rem = bm.remainingSec - dt
            if (rem <= 0f) activeBossBeams.removeAt(i) else activeBossBeams[i] = bm.copy(remainingSec = rem)
        }

        timeOfDaySec = (timeOfDaySec + dt) % DAY_CYCLE_DURATION_SEC
        val (nextVisualWeather, nextIntensity) = stepSmoothWeather(
            currentVisual = visualWeather,
            currentIntensity = weatherIntensity,
            targetWeather = weather,
            targetIntensity = targetWeatherIntensity(weather),
            dt = dt
        )
        visualWeather = nextVisualWeather
        weatherIntensity = nextIntensity
        if (lightningFlashAlpha > 0f) {
            lightningFlashAlpha = (lightningFlashAlpha - dt * 2.5f).coerceAtLeast(0f)
        }
        if (screenShakeMagnitude > 0f) {
            screenShakeMagnitude = (screenShakeMagnitude - dt * 1.45f).coerceAtLeast(0f)
        }
        tickWorldVisualEvents(dt)
        if (!isUnderground && weather.hasLightning() && multiplayerRole != MultiplayerRole.CLIENT) {
            lightningCooldownSec -= dt
            if (lightningCooldownSec <= 0f) {
                triggerSafeNaturalLightningStrike()
                lightningCooldownSec = 3.8f + random.nextFloat() * 5.8f
            }
        }

        // Smooth ramp on touch press & gradual deceleration on release
        touchSpeedRamp = if (touchActive) {
            (touchSpeedRamp + dt * 11.5f).coerceAtMost(1f)
        } else {
            (touchSpeedRamp - dt * 5.8f).coerceAtLeast(0f)
        }

        val effectiveMoveX = if (touchActive) inputDirX else if (touchSpeedRamp > 0.02f) lastMoveDirX else 0f
        val effectiveMoveY = if (touchActive) inputDirY else if (touchSpeedRamp > 0.02f) lastMoveDirY else 0f
        val isMovingNow = touchSpeedRamp > 0.04f && hypot(effectiveMoveX, effectiveMoveY) > 0.05f

        val equipBonuses = currentEquipBonuses()
        val hungerDrain = if (isMovingNow) 0.28f else 0.08f
        hunger = (hunger - hungerDrain * dt).coerceIn(0f, 100f)
        energy = (energy + (if (isMovingNow) 1.5f else 7.8f) * dt).coerceIn(0f, 100f)
        val regenRate = (if (hunger > 55f && energy > 35f) 1.2f else 0f) + equipBonuses.hpRegenPerSec + evoLvl("phys_resilience") * 0.45f
        if (regenRate > 0f) {
            hp = (hp + regenRate * dt).coerceAtMost(maxHpValue())
        }

        buffs = SurvivalBuffState(
            hasteRemainingSec = (buffs.hasteRemainingSec - dt).coerceAtLeast(0f),
            speedRemainingSec = (buffs.speedRemainingSec - dt).coerceAtLeast(0f),
            coldShieldRemainingSec = (buffs.coldShieldRemainingSec - dt).coerceAtLeast(0f)
        )

        if (multiplayerRole != MultiplayerRole.CLIENT) {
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
        }

        val buffMult = if (buffs.speedRemainingSec > 0f) 1.38f else 1.0f
        val resilienceResist = (evoLvl("phys_resilience") * 0.15f).coerceAtMost(0.45f)
        val weatherMult = if (weather.isSnowy() && !hasColdProtection() && !isUnderground) {
            1f - 0.15f * (1f - resilienceResist)
        } else 1.0f
        val swiftEvoMult = 1f + evoLvl("phys_swiftness") * 0.06f
        val maxSpeed = 5.4f * equipBonuses.speedMultiplier * swiftEvoMult * buffMult * weatherMult * touchSpeedRamp

        val moveRes = SurvivalMovementEngine.stepContinuousMovement(
            points = snakePoints,
            currentHeadAngleRad = headAngleRad,
            inputX = effectiveMoveX,
            inputY = effectiveMoveY,
            allowReverse = inputAllowReverse && touchActive,
            maxSpeedTilesPerSec = maxSpeed,
            dt = dt
        ) { fx, fy, radius ->
            world.resolveCircleCollision(fx, fy, radius, isUnderground, activeDungeon)
        }
        headAngleRad = moveRes.headAngleRad
        isReversing = moveRes.isReversing

        val head = snakePoints.first()
        val gx = head.x.roundToInt()
        val gy = head.y.roundToInt()

        // Animate player-placed swinging doors when snake approaches
        if (world.updateDoorsAnimation(head.x, head.y, snakePoints, isUnderground, activeDungeon?.id, dt)) {
            soundEngine.playDoorToggle()
        }

        // Seamless walk-in / walk-out dungeon doors (like surface cabins, no button press required)
        tickWalkInDungeonDoors(head, dt)

        if (moveRes.moved) {
            onHeadMoved(head, GridPos(gx, gy))
        }

        // Auto-pickup ground drops when gliding nearby (respecting spawn cooldown so manual drops stay dropped briefly)
        tickGroundDropsPickup(head)

        if (isUnderground && activeDungeon != null) {
            tickDungeonHazardsAndEnemies(dt, head, activeDungeon!!)
        } else {
            tickSurfaceWalkInDungeons(dt, head)
            if (multiplayerRole == MultiplayerRole.HOST) {
                tickRemoteDungeonsForHost(dt)
            }
        }

        // Smooth camera follow
        val lerpAlpha = 1f - exp(-10f * dt)
        cameraX += (head.x - cameraX) * lerpAlpha
        cameraY += (head.y - cameraY) * lerpAlpha

        // Enclosure Mining & Closed-Loop Polygon Harvest Check
        tickEnclosureHarvest(dt, equipBonuses)

        // Particles
        updateParticles(dt)

        minimapRefreshTimer += dt
        mapSnapshotRefreshTimer += dt
        if (mapSnapshotRefreshTimer >= 3.2f) {
            mapSnapshotRefreshTimer = 0f
            cachedMapSnapshotTiles = world.buildInteractiveMapSnapshot(gx, gy, isUnderground, activeDungeon)
        }

        if (multiplayerRole != MultiplayerRole.CLIENT) {
            autoSaveTimer += dt
            if (autoSaveTimer >= 22f) {
                autoSaveTimer = 0f
                persistNow()
            }
        }

        publishRenderState()
    }

    private fun tickGroundDropsPickup(head: SnakePoint) {
        val dId = activeDungeon?.id
        val pickupRadius = 0.95f + evoLvl("body_harvest") * 0.45f
        for (i in worldDrops.lastIndex downTo 0) {
            val dr = worldDrops[i]
            if (dr.isUnderground != isUnderground || (isUnderground && dr.dungeonId != dId)) continue
            if (abs(elapsedTime - dr.spawnTime) < 1.15f) continue
            if (hypot(dr.x - head.x, dr.y - head.y) <= pickupRadius &&
                world.hasLineOfSight(head.x, head.y, dr.x, dr.y, isUnderground, activeDungeon)
            ) {
                if (dr.item == SurvivalItemType.ENERGY_SHARD && activeTrialPrompt?.trialType == "collect_shards" && !activeTrialPrompt!!.completed) {
                    worldDrops.removeAt(i)
                    advanceActiveTrial(1)
                    soundEngine.playAppleCollect(AppleType.GOLDEN)
                    spawnBurst(dr.x, dr.y, dr.item.primaryColor, 10)
                    continue
                }
                val added = SurvivalInventoryHelper.addItem(inventory, currentInventoryCapacity(), dr.item, dr.count)
                if (added > 0) {
                    soundEngine.playAppleCollect(AppleType.RED)
                    spawnBurst(dr.x, dr.y, dr.item.primaryColor, 6)
                    if (added >= dr.count) {
                        worldDrops.removeAt(i)
                    } else {
                        worldDrops[i] = dr.copy(count = dr.count - added)
                    }
                    if (multiplayerRole == MultiplayerRole.HOST) {
                        broadcastDropsSync()
                    } else if (multiplayerRole == MultiplayerRole.CLIENT) {
                        sendClientDropPickup(dr.id, added)
                    }
                }
            }
        }
    }

    private fun onHeadMoved(head: SnakePoint, gridHead: GridPos) {
        world.markExploredAround(gridHead.x, gridHead.y, discoveryRadius(), isUnderground)
        if (multiplayerRole != MultiplayerRole.CLIENT) {
            world.ensureCreaturesAround(gridHead, isUnderground, random)
            world.ensureMerchantNearby(gridHead, isUnderground, random)
        }

        if (!isUnderground) {
            val biome = world.surfaceBiomeAt(gridHead.x, gridHead.y)
            if (biome.id !in unlockedBiomes) {
                unlockedBiomes.add(biome.id)
                onBiomeUnlocked?.invoke(biome.id)
                addXp(30)
                advanceQuest("explore_biomes", 1, absolute = unlockedBiomes.size)
                showNotice("Новый биом: ${biome.titleRu}", biome.subtitleRu, biome.accentColor)
                soundEngine.playNewBiome()
            }
        } else {
            activeDungeon?.let { d ->
                for (dy in -1..1) {
                    for (dx in -1..1) {
                        val tx = gridHead.x + dx
                        val ty = gridHead.y + dy
                        if (tx in 0 until d.width && ty in 0 until d.height) {
                            val idx = ty * d.width + tx
                            if (d.tiles[idx] == DungeonTileKind.SECRET_WALL &&
                                world.hasLineOfSight(head.x, head.y, tx.toFloat(), ty.toFloat(), true, d)
                            ) {
                                d.tiles[idx] = DungeonTileKind.FLOOR
                                d.openedSecretTiles.add(idx)
                                showNotice("Тайный проход!", "Скрытая комната подземелья открыта", Color(0xFFFFD54F))
                                soundEngine.playDiscovery()
                                if (multiplayerRole != MultiplayerRole.SOLO) {
                                    broadcastSecretOpened(d.id, idx)
                                }
                            }
                        }
                    }
                }
                // Auto-trigger rune plates when stepped onto in ANCIENT_RUINS puzzles
                val steppedPlate = d.puzzleElements.firstOrNull {
                    it.kind == "rune_plate" && it.gx == gridHead.x && it.gy == gridHead.y && it.state == 0
                }
                if (steppedPlate != null && !d.puzzleSolved) {
                    val res = DungeonPuzzles.interactWithElement(d, steppedPlate.id)
                    handlePuzzleResult(d, res)
                }
            }
        }

        val touchNode = world.getNodeAt(gridHead.x, gridHead.y, isUnderground, activeDungeon)
        if (touchNode != null &&
            !touchNode.type.requiresLoop &&
            !touchNode.looted &&
            touchNode.regrowthRemainingSec <= 0f &&
            touchNode.type != ResourceNodeType.UNDERGROUND_ENTRANCE &&
            touchNode.type != ResourceNodeType.UNDERGROUND_EXIT &&
            touchNode.type.chestTier == null &&
            touchNode.type != ResourceNodeType.STUMP &&
            touchNode.type != ResourceNodeType.MINECART_PROP &&
            touchNode.type != ResourceNodeType.EVOLUTION_SHRINE &&
            touchNode.type != ResourceNodeType.FROZEN_POND &&
            touchNode.type != ResourceNodeType.METEOR_CRATER
        ) {
            val pickRadius = 0.72f + (maxOf(touchNode.effectiveW, touchNode.effectiveH) - 1) * 0.45f
            if (hypot(head.x - touchNode.centerX(), head.y - touchNode.centerY()) <= pickRadius &&
                world.hasLineOfSight(head.x, head.y, touchNode.centerX(), touchNode.centerY(), isUnderground, activeDungeon)
            ) {
                collectTouchNode(touchNode)
            }
        }

        // Open world chests & player base chests on direct proximity bump
        if (!isPaused && openPanel == SurvivalPanel.NONE && chestReveal == null && activeChestNodeId == null) {
            val bumpChestNode = world.getNodesInArea(gridHead.x - 1, gridHead.x + 1, gridHead.y - 1, gridHead.y + 1, isUnderground, activeDungeon)
                .firstOrNull { n ->
                    n.type.chestTier != null &&
                        (!n.looted || world.chestInventories.containsKey(n.id)) &&
                        hypot(head.x - n.centerX(), head.y - n.centerY()) <= 0.96f &&
                        world.hasLineOfSight(head.x, head.y, n.centerX(), n.centerY(), isUnderground, activeDungeon)
                }
            if (bumpChestNode != null && (bumpChestNode.id != lastChestBumpId || (elapsedTime - lastChestBumpElapsed) > 2.8f)) {
                lastChestBumpId = bumpChestNode.id
                lastChestBumpElapsed = elapsedTime
                openChestNode(bumpChestNode)
                return
            }
            val bumpBaseChest = findNearestAccessibleStructure(head) { it.isChestTile }
            if (bumpBaseChest != null &&
                hypot(head.x - bumpBaseChest.gx, head.y - bumpBaseChest.gy) <= 0.96f &&
                (bumpBaseChest.id != lastChestBumpId || (elapsedTime - lastChestBumpElapsed) > 2.8f)
            ) {
                lastChestBumpId = bumpBaseChest.id
                lastChestBumpElapsed = elapsedTime
                resetTouchInput()
                openPanel = SurvivalPanel.INVENTORY
                publishRenderState()
            }
        }
    }

    // ==================== MULTI-HIT COMBAT & DUNGEONS ====================

    private fun tickRemoteDungeonsForHost(dt: Float) {
        val activeDungeonIds = remotePlayersMap.values
            .filter { it.isUnderground && it.dungeonId != null }
            .mapNotNull { it.dungeonId }
            .toSet()
        for (dId in activeDungeonIds) {
            val dun = world.dungeons[dId] ?: continue
            val targetPlayer = remotePlayersMap.values.firstOrNull { it.dungeonId == dId && it.snakePoints.isNotEmpty() } ?: continue
            val pHead = targetPlayer.snakePoints.first()
            stepDungeonEnemiesAuthoritative(dt, pHead, dun, targetPlayerIsHost = false)
            broadcastEnemiesSync(dun)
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
                    heatDamageTimer = 1.05f
                    if (!hasHeatProtection()) {
                        damageSnake(8f * worldDifficulty.enemyDamageMult, isMagicAttack = true, sourceLabel = "Лавовый пол")
                    }
                }
            }
        }

        if (multiplayerRole == MultiplayerRole.CLIENT) {
            for (i in dungeon.enemies.indices) {
                val en = dungeon.enemies[i]
                val flash = (en.hurtFlashSec - dt).coerceAtLeast(0f)
                val pulse = (en.pulseAlpha - dt * 1.6f).coerceAtLeast(0f)
                val dist = hypot(en.x - head.x, en.y - head.y)
                if (dist <= (if (en.kind.isBoss) 0.92f else 0.68f) &&
                    world.hasLineOfSight(en.x, en.y, head.x, head.y, true, dungeon)
                ) {
                    damageSnake(en.kind.damage * worldDifficulty.enemyDamageMult, isMagicAttack = false, sourceLabel = en.kind.titleRu)
                }
                dungeon.enemies[i] = en.copy(hurtFlashSec = flash, pulseAlpha = pulse)
            }
            return
        }

        stepDungeonEnemiesAuthoritative(dt, head, dungeon, targetPlayerIsHost = true)
        if (multiplayerRole == MultiplayerRole.HOST) {
            broadcastEnemiesSync(dungeon)
        }
    }

    private fun stepDungeonEnemiesAuthoritative(
        dt: Float,
        head: SnakePoint,
        dungeon: DungeonInstance,
        targetPlayerIsHost: Boolean
    ) {
        val bonuses = currentEquipBonuses()
        val coilBonuses = bonuses.copy(
            attackDamage = bonuses.attackDamage * 0.72f,
            magicDamage = bonuses.magicDamage * 0.75f
        )

        val defeatedThisTick = ArrayList<DungeonEnemy>()
        val summonedMinions = ArrayList<DungeonEnemy>()

        for (i in dungeon.enemies.indices) {
            var en = dungeon.enemies[i]
            val cooldown = (en.hitCooldownSec - dt).coerceAtLeast(0f)
            val hurtFlash = (en.hurtFlashSec - dt).coerceAtLeast(0f)
            val dist = hypot(en.x - head.x, en.y - head.y)

            if (targetPlayerIsHost &&
                cooldown <= 0f &&
                SurvivalMovementEngine.isPointSurrounded(snakePoints, en.x, en.y)
            ) {
                val hit = SurvivalCombatHelper.calculateEnemyHit(
                    attackerX = head.x,
                    attackerY = head.y,
                    enemyX = en.x,
                    enemyY = en.y,
                    enemyKind = en.kind,
                    bonuses = coilBonuses,
                    random = random
                )
                en = en.copy(
                    hp = en.hp - hit.finalDamage,
                    pulseAlpha = 0.85f,
                    hitCooldownSec = 0.55f,
                    hurtFlashSec = 0.24f,
                    knockbackVx = hit.knockbackVx * 0.45f,
                    knockbackVy = hit.knockbackVy * 0.45f,
                    lastDamageText = hit.damageLabel
                )
                spawnBurst(en.x, en.y, en.kind.accentColor, 5)
            } else {
                en = en.copy(
                    hitCooldownSec = cooldown,
                    hurtFlashSec = hurtFlash,
                    lastDamageText = if (hurtFlash <= 0f) null else en.lastDamageText
                )
            }

            if (en.hp <= 0f) {
                defeatedThisTick.add(en)
                continue
            }

            // Phase 2 transition for Main Bosses at <= 50% HP
            var phase = en.phase
            if (en.kind.isBoss && phase == 1 && en.hp <= en.maxHp * 0.5f) {
                phase = 2
                soundEngine.playBossWarning()
                spawnBurst(en.x, en.y, en.kind.accentColor, 20)
                if (targetPlayerIsHost) {
                    showNotice("ЯРОСТЬ БОССА (Фаза 2)!", "${en.kind.titleRu} усиливает атаки!", Color(0xFFFF5252))
                }
                if (dungeon.enemies.size < 16) {
                    val summonKind = when (en.kind) {
                        EnemyKind.BOSS_STONE_GOLEM -> EnemyKind.STONE_BEETLE
                        EnemyKind.BOSS_MUSHROOM_WARDEN -> EnemyKind.GLOW_SHROOM_FIEND
                        EnemyKind.BOSS_CRYSTAL_DRAGON -> EnemyKind.CRYSTAL_GUARD
                        EnemyKind.BOSS_ANCIENT_KEEPER -> EnemyKind.ANCIENT_GUARDIAN
                        else -> EnemyKind.MAGMA_ELEMENTAL
                    }
                    summonedMinions.add(
                        DungeonEnemy(
                            id = "sum_${en.id}_${System.nanoTime() % 10000}",
                            kind = summonKind,
                            x = en.x + 1.1f,
                            y = en.y + 0.6f,
                            hp = summonKind.maxHp * 0.8f,
                            maxHp = summonKind.maxHp * 0.8f
                        )
                    )
                }
            }

            var kx = en.knockbackVx
            var ky = en.knockbackVy
            var nx = en.x + kx * dt
            var ny = en.y + ky * dt
            val damp = exp(-9.5f * dt)
            kx *= damp
            ky *= damp
            if (hypot(kx, ky) < 0.08f) {
                kx = 0f
                ky = 0f
            }

            var nvx = en.vx
            var nvy = en.vy
            var actTimer = en.actionTimer - dt
            var specCd = en.specialCooldown - dt

            val aggroRange = if (en.kind.isBoss) 10.5f else if (en.isMiniBoss) 8.5f else 7.2f
            val canSeePlayer = dist <= 0.25f || world.hasLineOfSight(en.x, en.y, head.x, head.y, true, dungeon)
            val phaseMult = if (phase >= 2) 1.28f else 1f
            if (canSeePlayer && dist < aggroRange && dist > 0.25f) {
                val lunge = if ((en.kind.isBoss || en.isMiniBoss) && actTimer < 0.7f) 1.48f else 1f
                val spd = en.kind.moveSpeed * phaseMult * lunge
                nvx = ((head.x - en.x) / dist) * spd
                nvy = ((head.y - en.y) / dist) * spd
                nx += nvx * dt
                ny += nvy * dt
            } else if (actTimer <= 0f) {
                nvx = (random.nextFloat() - 0.5f) * en.kind.moveSpeed
                nvy = (random.nextFloat() - 0.5f) * en.kind.moveSpeed
                actTimer = 2.0f + random.nextFloat() * 1.5f
            } else {
                nx += nvx * dt * 0.5f
                ny += nvy * dt * 0.5f
            }

            val enemyRadius = if (en.kind.isBoss) 0.50f else if (en.isMiniBoss) 0.42f else 0.34f
            val (rx, ry) = world.resolveCircleCollision(nx, ny, enemyRadius, true, dungeon)
            if (abs(rx - nx) > 0.02f) nvx = -nvx
            if (abs(ry - ny) > 0.02f) nvy = -nvy
            nx = rx
            ny = ry

            var pulse = (en.pulseAlpha - dt * 1.6f).coerceAtLeast(0f)

            // Boss & Mini-Boss telegraphed AoE special attack (requires line of sight)
            if (canSeePlayer && (en.kind.isBoss || en.isMiniBoss) && targetPlayerIsHost && dist <= aggroRange && specCd <= 0f && bossTelegraphs.size < 4) {
                specCd = if (phase >= 2) 2.9f else 4.4f
                pulse = 1f
                bossTelegraphs.add(
                    BossAttackTelegraph(
                        id = "tg_${en.id}_${System.nanoTime() % 100000}",
                        x = head.x,
                        y = head.y,
                        radius = if (en.kind.isBoss) 2.2f else 1.55f,
                        colorArgb = en.kind.accentColor.toArgb().toLong() and 0xFFFFFFFFL,
                        remainingSec = if (phase >= 2) 0.95f else 1.25f,
                        totalSec = if (phase >= 2) 0.95f else 1.25f,
                        damage = en.kind.damage * (if (phase >= 2) 1.25f else 1.0f),
                        isMagic = en.kind != EnemyKind.BOSS_STONE_GOLEM
                    )
                )
            }

            if (actTimer <= 0f) {
                actTimer = if (en.kind.isBoss) 3.2f else 2.8f
                val isMagicRanged = en.kind == EnemyKind.GLOW_SHROOM_FIEND ||
                    en.kind == EnemyKind.CRYSTAL_GUARD ||
                    en.kind == EnemyKind.MAGMA_ELEMENTAL ||
                    en.kind == EnemyKind.BOSS_CRYSTAL_DRAGON ||
                    en.kind == EnemyKind.BOSS_MUSHROOM_WARDEN ||
                    en.kind == EnemyKind.BOSS_INFERNO_TITAN
                if (canSeePlayer && (en.kind.isBoss || en.isMiniBoss || isMagicRanged) && dist <= 2.9f) {
                    pulse = 1f
                    if (targetPlayerIsHost) {
                        damageSnake(en.kind.damage * 0.85f * worldDifficulty.enemyDamageMult, isMagicAttack = isMagicRanged, sourceLabel = en.kind.titleRu)
                    }
                }
            }

            if (targetPlayerIsHost &&
                hypot(nx - head.x, ny - head.y) <= (if (en.kind.isBoss) 0.92f else 0.68f) &&
                world.hasLineOfSight(nx, ny, head.x, head.y, true, dungeon)
            ) {
                damageSnake(en.kind.damage * worldDifficulty.enemyDamageMult, isMagicAttack = false, sourceLabel = en.kind.titleRu)
            }

            dungeon.enemies[i] = en.copy(
                x = nx,
                y = ny,
                vx = nvx,
                vy = nvy,
                actionTimer = actTimer,
                pulseAlpha = pulse,
                knockbackVx = kx,
                knockbackVy = ky,
                phase = phase,
                specialCooldown = specCd
            )
        }

        if (summonedMinions.isNotEmpty()) {
            dungeon.enemies.addAll(summonedMinions)
        }
        for (dead in defeatedThisTick) {
            onEnemyDefeated(dead, dungeon)
        }
    }

    private fun onEnemyDefeated(enemy: DungeonEnemy, dungeon: DungeonInstance) {
        val head = snakePoints.firstOrNull()
        val dropX = enemy.x
        val dropY = enemy.y
        dungeon.enemies.removeAll { it.id == enemy.id }
        defeatedEnemiesByDungeon.getOrPut(dungeon.id) { mutableSetOf() }.add(enemy.id)
        spawnBurst(dropX, dropY, enemy.kind.accentColor, 18)
        soundEngine.playDiscovery()

        val exclusiveMat = when (dungeon.type) {
            com.example.survival.model.DungeonType.ABANDONED_MINE -> SurvivalItemType.MINERS_BRASS
            com.example.survival.model.DungeonType.MUSHROOM_DUNGEON -> SurvivalItemType.ABYSS_SPORE
            com.example.survival.model.DungeonType.CRYSTAL_LABYRINTH -> SurvivalItemType.PRISM_SHARD
            com.example.survival.model.DungeonType.ANCIENT_RUINS -> SurvivalItemType.RUNE_TABLET
            com.example.survival.model.DungeonType.FIRE_CATACOMBS -> SurvivalItemType.EMBER_CORE
        }

        if (enemy.kind.isBoss) {
            dungeon.bossDefeated = true
            coins += 75
            addXp(110)
            giveItemWithFeedback(SurvivalItemType.RAINBOW_APPLE, 1, dropX, dropY)
            giveItemWithFeedback(SurvivalItemType.TELEPORT_CRYSTAL, 1, dropX, dropY)
            giveItemWithFeedback(exclusiveMat, 2, dropX, dropY)
            when (enemy.kind) {
                EnemyKind.BOSS_STONE_GOLEM -> {
                    giveItemWithFeedback(SurvivalItemType.MINER_HAMMER, 1, dropX, dropY)
                    giveItemWithFeedback(SurvivalItemType.GOLEM_HEART_SHIELD, 1, dropX, dropY)
                    onSpecialSkinUnlocked?.invoke("golem_forge")
                }
                EnemyKind.BOSS_MUSHROOM_WARDEN -> {
                    giveItemWithFeedback(SurvivalItemType.SPORE_STAFF, 1, dropX, dropY)
                    giveItemWithFeedback(SurvivalItemType.MYCELIUM_CROWN, 1, dropX, dropY)
                    onSpecialSkinUnlocked?.invoke("shroom_mycelium")
                }
                EnemyKind.BOSS_CRYSTAL_DRAGON -> {
                    giveItemWithFeedback(SurvivalItemType.CRYSTAL_CORE, 1, dropX, dropY)
                    giveItemWithFeedback(SurvivalItemType.PRISM_SCYTHE, 1, dropX, dropY)
                    onSpecialSkinUnlocked?.invoke("crystal_wyrm")
                }
                EnemyKind.BOSS_ANCIENT_KEEPER -> {
                    giveItemWithFeedback(SurvivalItemType.WARRIOR_EMBLEM, 1, dropX, dropY)
                    giveItemWithFeedback(SurvivalItemType.PHARAOH_SCEPTER, 1, dropX, dropY)
                    onSpecialSkinUnlocked?.invoke("runic_sentinel")
                }
                EnemyKind.BOSS_INFERNO_TITAN -> {
                    giveItemWithFeedback(SurvivalItemType.INFERNO_BLADE, 1, dropX, dropY)
                    giveItemWithFeedback(SurvivalItemType.TITAN_CORE_RING, 1, dropX, dropY)
                    onSpecialSkinUnlocked?.invoke("inferno_wyvern")
                }
                else -> Unit
            }
            val allDungeonKeys = listOf(
                SurvivalItemType.MINE_KEY,
                SurvivalItemType.MUSHROOM_KEY,
                SurvivalItemType.CRYSTAL_KEY,
                SurvivalItemType.RUINS_KEY,
                SurvivalItemType.FIRE_KEY
            )
            val ownIdx = allDungeonKeys.indexOf(dungeon.type.requiredKey()).coerceAtLeast(0)
            val droppedKey = allDungeonKeys[(ownIdx + 1 + random.nextInt(allDungeonKeys.size - 1)) % allDungeonKeys.size]
            if (random.nextFloat() < 0.75f) giveItemWithFeedback(droppedKey, 1, dropX, dropY)
            showNotice("Босс повержен!", "${enemy.kind.titleRu} побеждён! Эксклюзивные трофеи и новый скин!", Color(0xFFFFD54F))
        } else if (enemy.isMiniBoss) {
            coins += 32
            addXp(48)
            giveItemWithFeedback(exclusiveMat, 1, dropX, dropY)
            giveItemWithFeedback(SurvivalItemType.HEALING_POTION, 1, dropX, dropY)
            showNotice("Мини-босс побеждён!", "${enemy.kind.titleRu}: +${exclusiveMat.titleRu}", enemy.kind.accentColor)
        } else {
            val dropCoins = 8 + random.nextInt(10)
            coins += dropCoins
            addXp(24)
            when (random.nextInt(5)) {
                0 -> giveItemWithFeedback(exclusiveMat, 1, dropX, dropY)
                1 -> giveItemWithFeedback(SurvivalItemType.CRYSTAL, 1, dropX, dropY)
                2 -> giveItemWithFeedback(SurvivalItemType.HEALING_POTION, 1, dropX, dropY)
                3 -> giveItemWithFeedback(SurvivalItemType.IRON_ORE, 2, dropX, dropY)
                else -> giveItemWithFeedback(SurvivalItemType.MAGIC_ESSENCE, 1, dropX, dropY)
            }
        }
        if (head != null) cachedMapSnapshotTiles = world.buildInteractiveMapSnapshot(head.x.roundToInt(), head.y.roundToInt(), isUnderground, dungeon)
        if (multiplayerRole == MultiplayerRole.HOST) {
            broadcastEnemiesSync(dungeon)
            persistNow()
        } else if (multiplayerRole == MultiplayerRole.SOLO) {
            persistNow()
        }
    }

    private fun damageSnake(rawAmount: Float, isMagicAttack: Boolean, sourceLabel: String) {
        if (invulnTimer > 0f) return
        val hasBackpackAmulet = SurvivalInventoryHelper.countItem(inventory, SurvivalItemType.PROTECTIVE_AMULET) > 0
        val dmg = SurvivalCombatHelper.calculatePlayerIncomingDamage(
            rawDamage = rawAmount,
            isMagicAttack = isMagicAttack,
            bonuses = currentEquipBonuses(),
            hasBackpackAmulet = hasBackpackAmulet
        )
        hp = (hp - dmg).coerceAtLeast(0f)
        invulnTimer = 0.85f
        hurtFlashAlpha = 0.65f
        soundEngine.playUiClick()

        if (hp <= 0f) {
            isUnderground = false
            activeDungeon = null
            bossTelegraphs.clear()
            activeClueNote = null
            activeChestNodeId = null
            resetSnakePosition(0f, 0f)
            hp = maxHpValue() * 0.5f
            hunger = hunger.coerceAtLeast(35f)
            energy = energy.coerceAtLeast(40f)
            showNotice("Спасение в лагерь", "Вас отбросило из подземелья ($sourceLabel)", Color(0xFFE86F52))
            if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
        }
    }

    // ==================== TREE ENCLOSURE & CLOSED-LOOP HARVEST ====================

    private fun tickEnclosureHarvest(dt: Float, equipBonuses: ComputedEquipmentBonuses) {
        val head = snakePoints.first()
        val gx = head.x.roundToInt()
        val gy = head.y.roundToInt()
        val nearbyNodes = world.getNodesInArea(gx - 12, gx + 12, gy - 12, gy + 12, isUnderground, activeDungeon)

        // Closed-loop polygon detection: harvest all enclosed nodes, drops & strike trapped dungeon enemies!
        if (loopCooldownSec <= 0f) {
            val activeTrial = activeTrialPrompt
            val shrinePos = activeTrialShrinePos
            if (activeTrial != null && !activeTrial.completed && activeTrial.trialType == "coil_altar" && shrinePos != null) {
                val poly = SurvivalMovementEngine.isPointInClosedLoop(snakePoints, shrinePos.x.toFloat(), shrinePos.y.toFloat())
                if (poly != null) {
                    loopCooldownSec = 0.85f
                    loopEffects.add(
                        LoopEffectEvent(
                            id = System.nanoTime(),
                            points = poly,
                            accentHex = activeTrial.branch.color.toArgb().toLong() and 0xFFFFFFFFL
                        )
                    )
                    soundEngine.playLoopCollect()
                    advanceActiveTrial(1)
                }
            }

            val dId = activeDungeon?.id
            val layerDrops = worldDrops.filter { it.isUnderground == isUnderground && (!isUnderground || it.dungeonId == dId) }
            val dunEnemies = activeDungeon?.enemies?.toList() ?: emptyList()
            val loopEval = SurvivalMovementEngine.evaluateClosedLoopEffects(snakePoints, nearbyNodes, layerDrops, dunEnemies)
            if (loopEval != null) {
                loopCooldownSec = 0.85f
                loopEffects.add(
                    LoopEffectEvent(
                        id = System.nanoTime(),
                        points = loopEval.polygonPoints,
                        accentHex = (if (loopEval.enclosedEnemyIds.isNotEmpty()) Color(0xFFFF6D42) else Color(0xFF56E39F)).toArgb().toLong() and 0xFFFFFFFFL
                    )
                )
                soundEngine.playLoopCollect()
                for (n in nearbyNodes) {
                    if (n.id in loopEval.enclosedNodeIds) {
                        if (n.type == ResourceNodeType.EVOLUTION_SHRINE ||
                            n.type == ResourceNodeType.STUMP ||
                            n.type == ResourceNodeType.UNDERGROUND_ENTRANCE ||
                            n.type == ResourceNodeType.UNDERGROUND_EXIT ||
                            n.type.chestTier != null ||
                            n.type == ResourceNodeType.MINECART_PROP ||
                            n.type == ResourceNodeType.FROZEN_POND ||
                            n.type == ResourceNodeType.METEOR_CRATER
                        ) {
                            continue
                        } else if (n.type.requiresLoop) {
                            completeNodeHarvest(n)
                        } else {
                            collectTouchNode(n)
                        }
                    }
                }
                if (loopEval.enclosedDropIds.isNotEmpty()) {
                    var changedDrops = false
                    for (dropId in loopEval.enclosedDropIds) {
                        val idx = worldDrops.indexOfFirst { it.id == dropId }
                        if (idx >= 0) {
                            val dr = worldDrops[idx]
                            val added = SurvivalInventoryHelper.addItem(inventory, currentInventoryCapacity(), dr.item, dr.count)
                            if (added > 0) {
                                changedDrops = true
                                if (added >= dr.count) worldDrops.removeAt(idx) else worldDrops[idx] = dr.copy(count = dr.count - added)
                                if (multiplayerRole == MultiplayerRole.CLIENT) sendClientDropPickup(dr.id, added)
                            }
                        }
                    }
                    if (changedDrops && multiplayerRole == MultiplayerRole.HOST) broadcastDropsSync()
                }
                val dun = activeDungeon
                if (isUnderground && dun != null && loopEval.enclosedEnemyIds.isNotEmpty()) {
                    val bodyLoopDmgMult = 1.15f + evoLvl("body_coil") * 0.24f + evoLvl("body_crush") * 0.16f
                    val defeated = ArrayList<DungeonEnemy>()
                    for (idx in dun.enemies.indices) {
                        val en = dun.enemies[idx]
                        if (en.id in loopEval.enclosedEnemyIds && en.hitCooldownSec <= 0f) {
                            val hit = SurvivalCombatHelper.calculateEnemyHit(head.x, head.y, en.x, en.y, en.kind, equipBonuses, random)
                            val finalLoopDmg = hit.finalDamage * bodyLoopDmgMult
                            val remHp = en.hp - finalLoopDmg
                            spawnBurst(en.x, en.y, en.kind.accentColor, 10)
                            if (remHp <= 0f) {
                                defeated.add(en)
                            } else {
                                dun.enemies[idx] = en.copy(hp = remHp, hitCooldownSec = 0.5f, hurtFlashSec = 0.25f, pulseAlpha = 1f, lastDamageText = "${finalLoopDmg.roundToInt()}!")
                            }
                        }
                    }
                    defeated.forEach { onEnemyDefeated(it, dun) }
                }
            }
        }

        val result = SurvivalMovementEngine.evaluateEnclosure(snakePoints, nearbyNodes)

        for (node in nearbyNodes) {
            if (!node.type.requiresLoop || node.looted || node.type == ResourceNodeType.STUMP) continue
            val ratio = result.wrapRatios[node.id] ?: 0f
            val decayProgress = if (node.id in result.harvestableIds) node.harvestProgress else (node.harvestProgress - dt * 0.6f).coerceAtLeast(0f)
            if (abs(node.wrapPreviewRatio - ratio) > 0.03f || abs(node.harvestProgress - decayProgress) > 0.01f) {
                val updated = node.copy(wrapPreviewRatio = ratio, harvestProgress = decayProgress)
                if (isUnderground && activeDungeon != null) {
                    activeDungeon!!.nodes[node.id] = updated
                } else {
                    world.nodeOverrides[node.id] = updated
                }
            }
        }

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

        val gathererLvl = skillLevels[SkillBranch.GATHERER] ?: 0
        val hungerFactor = if (hunger < 20f) 0.70f else 1f
        val energyFactor = if (energy < 15f) 0.75f else 1f
        val hasteFactor = if (buffs.hasteRemainingSec > 0f) 1.5f else 1f
        val speedMult = (1f + gathererLvl * 0.22f) * hungerFactor * energyFactor * hasteFactor * equipBonuses.miningMultiplier

        for (node in nearbyNodes) {
            if (node.id in result.harvestableIds) {
                energy = (energy - 2.6f * dt).coerceAtLeast(0f)
                val nextProg = node.harvestProgress + (dt / node.type.harvestDurationSec) * speedMult
                if (nextProg >= 1f) {
                    completeNodeHarvest(node)
                } else {
                    val updated = node.copy(harvestProgress = nextProg, wrapPreviewRatio = 1f)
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
        val bonuses = currentEquipBonuses()
        val gatherer = skillLevels[SkillBranch.GATHERER] ?: 0
        val bonus = if (gatherer > 0 && random.nextFloat() < gatherer * 0.25f) 1 else 0
        val sz = node.sizeTiles.coerceAtLeast(1)
        val baseCount = when {
            node.type.isTree && node.isScorched -> 3 + bonus + if (node.type == ResourceNodeType.LARGE_TREE) 2 else 0
            node.type == ResourceNodeType.YOUNG_TREE -> 3
            node.type == ResourceNodeType.LARGE_TREE -> 8
            node.type == ResourceNodeType.MAGIC_TREE -> 5
            node.type == ResourceNodeType.HONEY_TREE || node.type == ResourceNodeType.DARK_TREE || node.type == ResourceNodeType.SAKURA_TREE -> 4
            node.type.isTree -> 4
            node.type == ResourceNodeType.METEORITE -> 3 + sz * 2
            node.type == ResourceNodeType.CRYSTAL_CLUSTER -> 2 + sz
            node.type == ResourceNodeType.IRON_VEIN || node.type == ResourceNodeType.OBSIDIAN_NODE || node.type == ResourceNodeType.BASALT_VEIN || node.type == ResourceNodeType.CORAL_CLUSTER -> 3
            else -> 2
        } + bonus

        val fallbackItem = when (node.type) {
            ResourceNodeType.CACTUS_TREE -> SurvivalItemType.CACTUS_WOOD
            ResourceNodeType.MAGIC_TREE -> SurvivalItemType.MAGIC_WOOD
            ResourceNodeType.MUSHROOM_TREE -> SurvivalItemType.MUSHROOM_WOOD
            ResourceNodeType.HONEY_TREE -> SurvivalItemType.HONEY_WOOD
            ResourceNodeType.SAKURA_TREE -> SurvivalItemType.SAKURA_WOOD
            ResourceNodeType.AUTUMN_TREE -> SurvivalItemType.AUTUMN_WOOD
            ResourceNodeType.FROST_PINE -> SurvivalItemType.FROST_WOOD
            ResourceNodeType.DARK_TREE -> SurvivalItemType.DARK_WOOD
            ResourceNodeType.CORAL_CLUSTER -> SurvivalItemType.CORAL_WOOD
            ResourceNodeType.ASH_ROCK -> SurvivalItemType.ASH_WOOD
            ResourceNodeType.ROCK -> SurvivalItemType.STONE
            ResourceNodeType.IRON_VEIN -> SurvivalItemType.IRON_ORE
            ResourceNodeType.COAL_VEIN -> SurvivalItemType.COAL
            ResourceNodeType.CRYSTAL_CLUSTER -> SurvivalItemType.CRYSTAL
            ResourceNodeType.OBSIDIAN_NODE, ResourceNodeType.BASALT_VEIN -> SurvivalItemType.OBSIDIAN
            ResourceNodeType.ICE_SPIRE -> SurvivalItemType.ICE
            ResourceNodeType.SKY_BOULDER -> SurvivalItemType.SOLAR_CRYSTAL
            ResourceNodeType.METEORITE -> SurvivalItemType.IRON_ORE
            else -> SurvivalItemType.WOOD
        }
        val rewardItem = if (node.type.isTree && node.isScorched) {
            SurvivalItemType.COAL
        } else {
            node.subtypeItem ?: fallbackItem
        }
        giveItemWithFeedback(rewardItem, baseCount)

        val tileBiome = if (isUnderground) BiomeType.DARK_WASTES else world.surfaceBiomeAt(node.gx, node.gy)
        if (node.type.isTree && node.isScorched) {
            if (random.nextFloat() < 0.35f + bonuses.rareDropBonus) {
                giveItemWithFeedback(SurvivalItemType.HEAT_MATERIAL, 1)
            }
        } else if (node.type == ResourceNodeType.LARGE_TREE) {
            giveItemWithFeedback(SurvivalEcosystems.pickBiomeAppleItem(tileBiome, random.nextFloat()), 1)
            giveItemWithFeedback(SurvivalItemType.BERRY_SEEDS, 1)
        } else if (node.type.isTree) {
            val chance = 0.35f + bonuses.rareDropBonus
            if (tileBiome != BiomeType.DARK_WASTES && random.nextFloat() < chance) {
                giveItemWithFeedback(SurvivalItemType.BERRY_SEEDS, 1)
            }
            if (node.type == ResourceNodeType.MUSHROOM_TREE) {
                giveItemWithFeedback(SurvivalItemType.MUSHROOM_FIBER, 1)
            } else if (node.type == ResourceNodeType.HONEY_TREE && random.nextFloat() < 0.45f + bonuses.rareDropBonus) {
                giveItemWithFeedback(SurvivalItemType.HONEYCOMB, 1)
            } else if (node.type == ResourceNodeType.SAKURA_TREE && random.nextFloat() < 0.40f + bonuses.rareDropBonus) {
                giveItemWithFeedback(SurvivalItemType.FLOWER_DYE, 1)
            } else if (node.type == ResourceNodeType.AUTUMN_TREE && random.nextFloat() < 0.35f + bonuses.rareDropBonus) {
                giveItemWithFeedback(SurvivalEcosystems.pickBiomeAppleItem(tileBiome, random.nextFloat()), 1)
            }
        } else if (node.type == ResourceNodeType.ROCK && random.nextFloat() < 0.35f + bonuses.rareDropBonus) {
            giveItemWithFeedback(SurvivalItemType.COAL, 1)
        } else if (node.type == ResourceNodeType.METEORITE) {
            giveItemWithFeedback(SurvivalItemType.ENERGY_SHARD, sz)
            coins += sz * 10
        }

        val isTreeTier = node.type.isTree

        val regrowSec = when (node.type) {
            ResourceNodeType.YOUNG_TREE -> 55f
            ResourceNodeType.LARGE_TREE -> 95f
            else -> 75f
        }
        val updated = if (isTreeTier) {
            node.copy(type = ResourceNodeType.STUMP, isScorched = false, harvestProgress = 0f, wrapPreviewRatio = 0f, regrowthRemainingSec = regrowSec)
        } else {
            node.copy(looted = true, harvestProgress = 0f, wrapPreviewRatio = 0f, regrowthRemainingSec = 85f)
        }

        applyNodeMutation(updated)
        spawnBurst(node.centerX(), node.centerY(), rewardItem.primaryColor, 12 + (sz - 1) * 4)
        soundEngine.playDiscovery()
        addXp(if (node.type == ResourceNodeType.LARGE_TREE) 24 else if (node.type == ResourceNodeType.METEORITE) 20 + sz * 8 else 14)

        if (rewardItem.isWoodMaterial) {
            advanceQuest("gather_wood", baseCount)
        }
    }

    private fun applyNodeMutation(updated: ResourceNode) {
        if (updated.type == ResourceNodeType.EVOLUTION_SHRINE) return
        if (updated.isUnderground && activeDungeon != null && (!isUnderground || activeDungeon != null)) {
            activeDungeon!!.nodes[updated.id] = updated
        } else {
            world.nodeOverrides[updated.id] = updated
        }
        if (multiplayerRole == MultiplayerRole.HOST) {
            broadcastNodeDelta(updated)
        } else if (multiplayerRole == MultiplayerRole.CLIENT) {
            sendClientNodeDelta(updated)
        }
    }

    private fun collectTouchNode(node: ResourceNode) {
        if (node.type == ResourceNodeType.EVOLUTION_SHRINE ||
            node.type == ResourceNodeType.STUMP ||
            node.type == ResourceNodeType.UNDERGROUND_ENTRANCE ||
            node.type == ResourceNodeType.UNDERGROUND_EXIT ||
            node.type.chestTier != null ||
            node.type == ResourceNodeType.MINECART_PROP ||
            node.type == ResourceNodeType.FROZEN_POND ||
            node.type == ResourceNodeType.METEOR_CRATER
        ) {
            return
        }
        val item = node.subtypeItem ?: when (node.type) {
            ResourceNodeType.PLANTED_CROP -> SurvivalItemType.BERRY
            ResourceNodeType.BERRY_BUSH -> SurvivalItemType.BERRY
            ResourceNodeType.CARROT_PATCH -> SurvivalItemType.CARROT
            ResourceNodeType.SAND_MOUND -> SurvivalItemType.SAND
            ResourceNodeType.ICE_SHARD, ResourceNodeType.ICE_SPIRE -> SurvivalItemType.ICE
            ResourceNodeType.FROZEN_POND -> SurvivalItemType.FROST_CRYSTAL
            ResourceNodeType.FLOWER_PATCH -> SurvivalItemType.FLOWER_DYE
            ResourceNodeType.SWAMP_REED -> SurvivalItemType.SWAMP_WOOD
            ResourceNodeType.BLEAK_SHRUB -> SurvivalItemType.DARK_WOOD
            ResourceNodeType.DEAD_BRANCH -> SurvivalItemType.PALE_ROOT
            ResourceNodeType.SKY_CLOUD_NODE, ResourceNodeType.CELESTIAL_FLOWER -> SurvivalItemType.SKY_FRUIT
            ResourceNodeType.NECTAR_FLOWER -> SurvivalItemType.ROYAL_NECTAR
            ResourceNodeType.HONEY_HIVE_NODE -> SurvivalItemType.HONEYCOMB
            ResourceNodeType.MUSHROOM_PICK -> SurvivalItemType.MUSHROOM
            ResourceNodeType.GLOW_MUSHROOM_PICK -> SurvivalItemType.GLOW_MUSHROOM
            ResourceNodeType.RARE_HERB -> SurvivalItemType.MAGIC_ESSENCE
            ResourceNodeType.APPLE_DROP -> SurvivalEcosystems.pickBiomeAppleItem(world.surfaceBiomeAt(node.gx, node.gy), random.nextFloat())
            else -> SurvivalItemType.BERRY
        }

        if (node.type == ResourceNodeType.APPLE_DROP) {
            applyFoodOrAppleConsumption(item)
        } else {
            val extra = if ((skillLevels[SkillBranch.MAGE] ?: 0) > 0 && item == SurvivalItemType.MAGIC_ESSENCE) 1 else 0
            giveItemWithFeedback(item, 1 + extra)
            if ((node.type == ResourceNodeType.FLOWER_PATCH || node.type == ResourceNodeType.NECTAR_FLOWER || node.type == ResourceNodeType.CELESTIAL_FLOWER) && random.nextFloat() < 0.35f) {
                giveItemWithFeedback(SurvivalItemType.FLOWER_SEEDS, 1)
            }
            if (node.type == ResourceNodeType.HONEY_HIVE_NODE && random.nextFloat() < 0.55f) {
                giveItemWithFeedback(SurvivalItemType.BEESWAX, 1)
            }
            soundEngine.playAppleCollect(AppleType.RED)
        }

        val depleted = node.copy(looted = true, regrowthRemainingSec = 65f)
        applyNodeMutation(depleted)
        spawnBurst(node.centerX(), node.centerY(), item.primaryColor, 9)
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
        if (item.growthSegments > 0 || item.hungerRestore > 0f) {
            swallowedPulses.add(
                SwallowedFoodPulse(
                    eatenAtTime = elapsedTime,
                    durationSec = 0.45f,
                    foodColor = item.primaryColor
                )
            )
        }
        if (item.growthSegments > 0) {
            growSnakeBy(item.growthSegments, item.titleRu)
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
        }
    }

    // ==================== CONTEXT ACTION & COMBAT STRIKE ====================

    fun performContextAction() {
        val head = snakePoints.first()

        // 1. Multi-Hit Strike against nearest visible dungeon enemy within 2.55 tiles (gated by hit cooldowns!)
        if (isUnderground && activeDungeon != null) {
            val d = activeDungeon!!
            val targetIdx = d.enemies.indexOfFirst {
                hypot(it.x - head.x, it.y - head.y) <= 2.55f &&
                    world.hasLineOfSight(head.x, head.y, it.x, it.y, true, d)
            }
            if (targetIdx >= 0) {
                strikeDungeonEnemy(d, targetIdx)
                return
            }
        } else if (!isUnderground) {
            val hitSurface = findNearestSurfaceDungeonEnemy(head, 2.75f)
            if (hitSurface != null) {
                strikeSurfaceDungeonEnemy(hitSurface.first, hitSurface.second)
                return
            }
        }

        // 2. Surface Creature tame / collect produce (requires LoS)
        if (!isUnderground) {
            val nearCreature = world.creatures.firstOrNull {
                !it.data.isUnderground &&
                    hypot(it.data.x - head.x, it.data.y - head.y) <= 2.3f &&
                    world.hasLineOfSight(head.x, head.y, it.data.x, it.data.y, false, null)
            }
            if (nearCreature != null) {
                interactWithCreature(nearCreature)
                return
            }
        }

        // 2b. Nearby Dungeon Clue Note or Interactive Puzzle Element (requires LoS)
        if (isUnderground && activeDungeon != null) {
            val d = activeDungeon!!
            val note = d.clueNotes
                .filter { hypot(it.gx - head.x, it.gy - head.y) <= 1.75f && world.hasLineOfSight(head.x, head.y, it.gx.toFloat(), it.gy.toFloat(), true, d) }
                .minByOrNull { hypot(it.gx - head.x, it.gy - head.y) }
            if (note != null) {
                activeClueNote = note
                soundEngine.playUiClick()
                publishRenderState()
                return
            }
            val pEl = d.puzzleElements
                .filter {
                    it.kind in setOf("lever", "rail_switch", "mushroom_node", "mirror", "rune_plate", "valve") &&
                        hypot(it.gx - head.x, it.gy - head.y) <= 1.75f &&
                        world.hasLineOfSight(head.x, head.y, it.gx.toFloat(), it.gy.toFloat(), true, d)
                }
                .minByOrNull { hypot(it.gx - head.x, it.gy - head.y) }
            if (pEl != null) {
                val res = DungeonPuzzles.interactWithElement(d, pEl.id)
                handlePuzzleResult(d, res)
                return
            }
        }

        // 3. Nearby Merchant (requires LoS)
        val npc = findNearestMerchant(head)
        if (npc != null) {
            openPanel = SurvivalPanel.MERCHANT
            publishRenderState()
            return
        }

        // 4. Nearby Chest, Shrine or Dungeon Entrance / Exit (requires LoS)
        val gx = head.x.roundToInt()
        val gy = head.y.roundToInt()
        val nearbyNodes = world.getNodesInArea(gx - 2, gx + 2, gy - 2, gy + 2, isUnderground, activeDungeon)
            .sortedBy { hypot(it.gx - head.x, it.gy - head.y) }

        for (node in nearbyNodes) {
            if (hypot(node.gx - head.x, node.gy - head.y) > 2.15f) continue
            if (!world.hasLineOfSight(head.x, head.y, node.gx.toFloat(), node.gy.toFloat(), isUnderground, activeDungeon)) continue

            if (node.type == ResourceNodeType.EVOLUTION_SHRINE) {
                interactWithEvolutionShrine(node)
                return
            }
        }

        // 5. Base Structures (requires LoS)
        val nearBed = findNearestAccessibleStructure(head) { it.isBedTile }
        if (nearBed != null) {
            sleepInBed()
            return
        }
        val nearFurnace = findNearestAccessibleStructure(head) { it == SurvivalItemType.FURNACE }
        if (nearFurnace != null) {
            openFurnaceById(nearFurnace.id)
            return
        }
        val nearAnvil = findNearestAccessibleStructure(head) { it == SurvivalItemType.ANVIL }
        if (nearAnvil != null) {
            resetTouchInput()
            openPanel = SurvivalPanel.ANVIL
            publishRenderState()
            return
        }
        val nearWbOrFire = findNearestAccessibleStructure(head) { it == SurvivalItemType.WORKBENCH || it == SurvivalItemType.CAMPFIRE }
        if (nearWbOrFire != null) {
            resetTouchInput()
            openPanel = SurvivalPanel.CRAFTING
            publishRenderState()
            return
        }
    }

    private fun strikeDungeonEnemy(d: DungeonInstance, targetIdx: Int) {
        if (playerAttackCooldownSec > 0f) return
        val head = snakePoints.first()
        val en = d.enemies[targetIdx]
        if (en.hitCooldownSec > 0f) return

        val bonuses = currentEquipBonuses()
        val hit = SurvivalCombatHelper.calculateEnemyHit(
            attackerX = head.x,
            attackerY = head.y,
            enemyX = en.x,
            enemyY = en.y,
            enemyKind = en.kind,
            bonuses = bonuses,
            random = random
        )
        playerAttackCooldownSec = 0.42f

        if (multiplayerRole == MultiplayerRole.CLIENT) {
            spawnBurst(en.x, en.y, if (hit.isCrit) Color(0xFFFFD54F) else en.kind.accentColor, 8)
            soundEngine.playUiClick()
            sendFromClientMsg(JSONObject().apply {
                put("type", "HIT_ENEMY")
                put("dunId", d.id)
                put("enemyId", en.id)
                put("dmg", hit.finalDamage.toDouble())
                put("kbX", hit.knockbackVx.toDouble())
                put("kbY", hit.knockbackVy.toDouble())
                put("lbl", hit.damageLabel)
            })
            publishRenderState()
            return
        }

        val remHp = en.hp - hit.finalDamage
        spawnBurst(en.x, en.y, if (hit.isCrit) Color(0xFFFFD54F) else en.kind.accentColor, if (hit.isCrit) 14 else 9)
        soundEngine.playUiClick()
        if (remHp <= 0f) {
            onEnemyDefeated(en, d)
        } else {
            d.enemies[targetIdx] = en.copy(
                hp = remHp,
                pulseAlpha = 0.85f,
                hitCooldownSec = 0.36f,
                hurtFlashSec = 0.28f,
                knockbackVx = hit.knockbackVx,
                knockbackVy = hit.knockbackVy,
                lastDamageText = hit.damageLabel
            )
            if (multiplayerRole == MultiplayerRole.HOST) {
                broadcastEnemiesSync(d)
            }
        }
        publishRenderState()
    }

    private fun interactWithCreature(nearCreature: SurvivalWorldManager.WorldCreatureWrapper): Boolean {
        if (nearCreature.data.tamed && nearCreature.data.hasProduce) {
            nearCreature.data = nearCreature.data.copy(hasProduce = false, produceTimer = 25f)
            giveItemWithFeedback(nearCreature.data.kind.produceItem, 1)
            addXp(10)
            publishRenderState()
            return true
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
                if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
                publishRenderState()
                return true
            }
        }
        return false
    }

    private fun sleepInBed() {
        timeOfDaySec = 15f
        hp = maxHpValue()
        energy = 100f
        hunger = (hunger - 5f).coerceAtLeast(15f)
        showNotice("Доброе утро!", "Здоровье и энергия полностью восстановлены", Color(0xFFFFD580))
        soundEngine.playNewBiome()
        if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
        publishRenderState()
    }

    fun interactAtWorldPos(wx: Float, wy: Float) {
        if (isPaused || openPanel != SurvivalPanel.NONE || chestReveal != null || activeChestNodeId != null) return
        val head = snakePoints.firstOrNull() ?: return
        val tx = wx.roundToInt()
        val ty = wy.roundToInt()

        // 1. Underground enemies
        if (isUnderground && activeDungeon != null) {
            val d = activeDungeon!!
            val enemyIdx = d.enemies.indexOfFirst { hypot(it.x - wx, it.y - wy) <= 1.05f }
            if (enemyIdx >= 0) {
                val en = d.enemies[enemyIdx]
                if (!world.hasLineOfSight(head.x, head.y, en.x, en.y, true, d)) {
                    showNotice("Мешает стена", "Подойдите ближе без преград", Color(0xFFE86F52))
                } else if (hypot(en.x - head.x, en.y - head.y) <= 2.65f) {
                    strikeDungeonEnemy(d, enemyIdx)
                } else {
                    showNotice("Слишком далеко", "Подползите ближе к врагу", Color(0xFFE8A838))
                }
                return
            }

            // Dungeon Clue Notes & Puzzle Elements
            val note = d.clueNotes.firstOrNull { hypot(it.gx - wx, it.gy - wy) <= 1.0f }
            if (note != null) {
                if (!world.hasLineOfSight(head.x, head.y, note.gx.toFloat(), note.gy.toFloat(), true, d)) {
                    showNotice("Мешает стена", "Записка за преградой", Color(0xFFE86F52))
                } else if (hypot(note.gx - head.x, note.gy - head.y) <= 2.3f) {
                    activeClueNote = note
                    soundEngine.playUiClick()
                    resetTouchInput()
                    publishRenderState()
                } else {
                    showNotice("Слишком далеко", "Подойдите к записке", Color(0xFFE8A838))
                }
                return
            }

            val pEl = d.puzzleElements.firstOrNull {
                it.kind in setOf("lever", "rail_switch", "mushroom_node", "mirror", "rune_plate", "valve") &&
                    hypot(it.gx - wx, it.gy - wy) <= 1.0f
            }
            if (pEl != null) {
                if (!world.hasLineOfSight(head.x, head.y, pEl.gx.toFloat(), pEl.gy.toFloat(), true, d)) {
                    showNotice("Мешает стена", "Механизм за стеной", Color(0xFFE86F52))
                } else if (hypot(pEl.gx - head.x, pEl.gy - head.y) <= 2.3f) {
                    val res = DungeonPuzzles.interactWithElement(d, pEl.id)
                    handlePuzzleResult(d, res)
                } else {
                    showNotice("Слишком далеко", "Подойдите к механизму", Color(0xFFE8A838))
                }
                return
            }
        } else {
            // 1.5. Surface walk-in dungeon boss & guard enemies
            val hitDunPair = findTappedSurfaceDungeonEnemy(wx, wy)
            if (hitDunPair != null) {
                val (dunLayout, enemyIdx) = hitDunPair
                val en = surfaceDungeonEnemies[dunLayout.id]?.getOrNull(enemyIdx)
                if (en != null) {
                    if (!world.hasLineOfSight(head.x, head.y, en.x, en.y, false, null)) {
                        showNotice("Мешает стена", "Подойдите ближе без преград", Color(0xFFE86F52))
                    } else if (hypot(en.x - head.x, en.y - head.y) <= 2.75f) {
                        strikeSurfaceDungeonEnemy(dunLayout, enemyIdx)
                    } else {
                        showNotice("Слишком далеко", "Подползите ближе к врагу", Color(0xFFE8A838))
                    }
                    return
                }
            }

            // 2. Surface creatures
            val nearCr = world.creatures.firstOrNull { !it.data.isUnderground && hypot(it.data.x - wx, it.data.y - wy) <= 1.0f }
            if (nearCr != null) {
                if (!world.hasLineOfSight(head.x, head.y, nearCr.data.x, nearCr.data.y, false, null)) {
                    showNotice("Мешает стена", "Подойдите с открытой стороны", Color(0xFFE86F52))
                } else if (hypot(nearCr.data.x - head.x, nearCr.data.y - head.y) <= 2.6f) {
                    if (!interactWithCreature(nearCr)) {
                        showNotice("Нужно угощение", "Возьмите ягоды, морковь или яблоко", Color(0xFFE8A838))
                    }
                } else {
                    showNotice("Слишком далеко", "Подползите к зверьку", Color(0xFFE8A838))
                }
                return
            }

            // 3. Surface Merchant
            val npc = world.merchants.values.firstOrNull { hypot(it.gx - wx, it.gy - wy) <= 1.05f }
            if (npc != null) {
                if (!world.hasLineOfSight(head.x, head.y, npc.gx.toFloat(), npc.gy.toFloat(), false, null)) {
                    showNotice("Мешает стена", "Обойдите преграду", Color(0xFFE86F52))
                } else if (hypot(npc.gx - head.x, npc.gy - head.y) <= 2.6f) {
                    resetTouchInput()
                    openPanel = SurvivalPanel.MERCHANT
                    publishRenderState()
                } else {
                    showNotice("Слишком далеко", "Подойдите ближе к торговцу", Color(0xFFE8A838))
                }
                return
            }
        }

        // 4. Placed Structures (doors, furnace, anvil, workbench, campfire, chest, bed)
        val st = world.getStructureAt(tx, ty, isUnderground, activeDungeon?.id)
        if (st != null && (st.type.isDoorTile || st.type == SurvivalItemType.FURNACE || st.type == SurvivalItemType.ANVIL ||
                st.type == SurvivalItemType.WORKBENCH || st.type == SurvivalItemType.CAMPFIRE || st.type.isChestTile || st.type.isBedTile)
        ) {
            if (!world.hasLineOfSight(head.x, head.y, st.gx.toFloat(), st.gy.toFloat(), isUnderground, activeDungeon)) {
                showNotice("Мешает стена", "Подойдите с другой стороны", Color(0xFFE86F52))
                return
            }
            if (hypot(st.gx - head.x, st.gy - head.y) > 2.65f) {
                showNotice("Слишком далеко", "Подползите ближе к ${st.type.titleRu.lowercase()}", Color(0xFFE8A838))
                return
            }
            when {
                st.type.isDoorTile -> {
                    val cur = world.doorOpenStates[st.id] ?: 0f
                    world.doorOpenStates[st.id] = if (cur >= 0.45f) 0f else 1f
                    soundEngine.playDoorToggle()
                    publishRenderState()
                }
                st.type == SurvivalItemType.FURNACE -> openFurnaceById(st.id)
                st.type == SurvivalItemType.ANVIL -> {
                    resetTouchInput()
                    openPanel = SurvivalPanel.ANVIL
                    publishRenderState()
                }
                st.type == SurvivalItemType.WORKBENCH || st.type == SurvivalItemType.CAMPFIRE -> {
                    resetTouchInput()
                    openPanel = SurvivalPanel.CRAFTING
                    publishRenderState()
                }
                st.type.isChestTile -> {
                    resetTouchInput()
                    openPanel = SurvivalPanel.INVENTORY
                    publishRenderState()
                }
                st.type.isBedTile -> sleepInBed()
            }
            return
        }

        // 5. Resource Nodes (shrines, chests, dungeon entrances/exits, pickable plants)
        val dId = activeDungeon?.id
        val tappedNode = world.getNodesInArea(tx - 2, tx + 2, ty - 2, ty + 2, isUnderground, activeDungeon)
            .filter {
                it.type != ResourceNodeType.METEOR_CRATER &&
                    ((!it.looted && it.regrowthRemainingSec <= 0f) ||
                        it.type == ResourceNodeType.EVOLUTION_SHRINE ||
                        it.type == ResourceNodeType.UNDERGROUND_ENTRANCE ||
                        it.type == ResourceNodeType.UNDERGROUND_EXIT ||
                        (it.type.chestTier != null && world.chestInventories.containsKey(it.id)))
            }
            .firstOrNull { n ->
                val hitR = 0.92f + (maxOf(n.effectiveW, n.effectiveH) - 1) * 0.45f
                hypot(n.centerX() - wx, n.centerY() - wy) <= hitR
            }
        if (tappedNode != null) {
            if (!world.hasLineOfSight(head.x, head.y, tappedNode.centerX(), tappedNode.centerY(), isUnderground, activeDungeon)) {
                showNotice("Мешает стена", "Объект находится за стеной", Color(0xFFE86F52))
                return
            }
            val reachDist = 2.5f + (maxOf(tappedNode.effectiveW, tappedNode.effectiveH) - 1) * 0.55f
            if (hypot(tappedNode.centerX() - head.x, tappedNode.centerY() - head.y) > reachDist) {
                showNotice("Слишком далеко", "Подползите ближе: ${tappedNode.type.titleRu}", Color(0xFFE8A838))
                return
            }
            when {
                tappedNode.type == ResourceNodeType.EVOLUTION_SHRINE -> interactWithEvolutionShrine(tappedNode)
                tappedNode.type.chestTier != null -> openChestNode(tappedNode)
                tappedNode.type == ResourceNodeType.UNDERGROUND_ENTRANCE -> {
                    val dType = tappedNode.dungeonType ?: com.example.survival.model.DungeonType.ABANDONED_MINE
                    showNotice(dType.titleRu, "Подползите к двери, чтобы зайти внутрь", dType.accentColor)
                }
                tappedNode.type == ResourceNodeType.UNDERGROUND_EXIT -> {
                    showNotice("Выход на поверхность", "Заползите в светлый проём, чтобы выйти", Color(0xFFFFE58F))
                }
                tappedNode.type == ResourceNodeType.FROZEN_POND -> {
                    showNotice("Замёрзший пруд", "Поверхность пруда покрыта прочным льдом", tappedNode.type.primaryColor)
                }
                !tappedNode.type.requiresLoop && tappedNode.type != ResourceNodeType.STUMP && tappedNode.type != ResourceNodeType.MINECART_PROP -> {
                    collectTouchNode(tappedNode)
                    publishRenderState()
                }
                tappedNode.type.requiresLoop -> {
                    showNotice("Окружите объект", "Обойдите телом, чтобы добыть: ${tappedNode.type.titleRu.lowercase()}", tappedNode.type.primaryColor)
                }
            }
            return
        }

        // 6. Ground drop items
        val dropIdx = worldDrops.indexOfFirst {
            it.isUnderground == isUnderground && (!isUnderground || dId == null || it.dungeonId == dId) && hypot(it.x - wx, it.y - wy) <= 0.9f
        }
        if (dropIdx >= 0) {
            val dr = worldDrops[dropIdx]
            if (world.hasLineOfSight(head.x, head.y, dr.x, dr.y, isUnderground, activeDungeon) &&
                hypot(dr.x - head.x, dr.y - head.y) <= 2.4f
            ) {
                val added = SurvivalInventoryHelper.addItem(inventory, currentInventoryCapacity(), dr.item, dr.count)
                if (added > 0) {
                    soundEngine.playAppleCollect(AppleType.RED)
                    spawnBurst(dr.x, dr.y, dr.item.primaryColor, 6)
                    if (added >= dr.count) worldDrops.removeAt(dropIdx) else worldDrops[dropIdx] = dr.copy(count = dr.count - added)
                    if (multiplayerRole == MultiplayerRole.HOST) {
                        broadcastDropsSync()
                    } else if (multiplayerRole == MultiplayerRole.CLIENT) {
                        sendClientDropPickup(dr.id, added)
                    }
                    publishRenderState()
                }
            }
        }
    }

    private fun handlePuzzleResult(dungeon: DungeonInstance, res: com.example.survival.engine.PuzzleInteractionResult) {
        if (!res.interacted) return
        if (res.solvedNow) {
            soundEngine.playPuzzleSolved()
            addXp(65)
            coins += 40
            val rewardMat = when (dungeon.type) {
                com.example.survival.model.DungeonType.ABANDONED_MINE -> SurvivalItemType.MINERS_BRASS
                com.example.survival.model.DungeonType.MUSHROOM_DUNGEON -> SurvivalItemType.ABYSS_SPORE
                com.example.survival.model.DungeonType.CRYSTAL_LABYRINTH -> SurvivalItemType.PRISM_SHARD
                com.example.survival.model.DungeonType.ANCIENT_RUINS -> SurvivalItemType.RUNE_TABLET
                com.example.survival.model.DungeonType.FIRE_CATACOMBS -> SurvivalItemType.EMBER_CORE
            }
            val head = snakePoints.firstOrNull()
            giveItemWithFeedback(rewardMat, 2, head?.x ?: 5f, head?.y ?: 5f)
            onSpecialSkinUnlocked?.invoke("puzzle_master")
            showNotice(res.messageTitle, "${res.messageSubtitle} (+${rewardMat.titleRu} x2)", Color(0xFF56E39F))
        } else {
            soundEngine.playPuzzleStep()
            val color = if (res.progressReset) Color(0xFFE86F52) else Color(0xFF4FB3E8)
            showNotice(res.messageTitle, res.messageSubtitle, color)
        }
        if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
        publishRenderState()
    }

    private fun tickWalkInDungeonDoors(head: SnakePoint, dt: Float) {
        if (dungeonTransitionCooldownSec > 0f) {
            dungeonTransitionCooldownSec = (dungeonTransitionCooldownSec - dt).coerceAtLeast(0f)
        }
        if (lockedDungeonNoticeCooldownSec > 0f) {
            lockedDungeonNoticeCooldownSec = (lockedDungeonNoticeCooldownSec - dt).coerceAtLeast(0f)
        }
        if (dungeonDoorDustTimer > 0f) {
            dungeonDoorDustTimer = (dungeonDoorDustTimer - dt).coerceAtLeast(0f)
        }
        if (isPaused || openPanel != SurvivalPanel.NONE || chestReveal != null) return

        val gx = head.x.roundToInt()
        val gy = head.y.roundToInt()

        if (isUnderground) {
            val dun = activeDungeon ?: return
            val exitNode = dun.nodes.values.firstOrNull { it.type == ResourceNodeType.UNDERGROUND_EXIT } ?: return
            val dist = hypot(head.x - exitNode.gx, head.y - exitNode.gy)
            if (mustLeaveExitThreshold && dist >= 1.15f) {
                mustLeaveExitThreshold = false
            }
            if (!mustLeaveExitThreshold && dungeonTransitionCooldownSec <= 0f && dist <= 0.72f) {
                exitDungeonToSurface()
            }
            return
        }

        // Surface: animate nearby dungeon doors and allow seamless walk-in right into the mega fortress interior
        val nearbyDungeons = world.getVisibleWalkInDungeonsInArea(gx - 28, gx + 28, gy - 36, gy + 28)
        val activeIds = HashSet<String>(nearbyDungeons.size)
        val headCell = GridPos(gx, gy)
        for (layout in nearbyDungeons) {
            val dId = layout.id
            activeIds.add(dId)
            val dType = layout.dungeonType
            val doorX = layout.doorwayPos.x.toFloat()
            val doorY = layout.doorwayPos.y.toFloat()
            val dist = hypot(head.x - doorX, head.y - doorY)

            if (lastExitedEntranceId == dId && dist >= 1.65f) {
                lastExitedEntranceId = null
            }

            var unlocked = world.isWalkInDungeonUnlocked(dId)

            // Auto-unlock locked dungeon when approaching with the matching key in inventory
            if (!unlocked && dist <= 2.45f && lastExitedEntranceId != dId) {
                val matchingKey = inventory.mapNotNull { it.item }.firstOrNull { dType.acceptsKey(it) }
                if (matchingKey != null && SurvivalInventoryHelper.removeItem(inventory, matchingKey, 1)) {
                    world.unlockedDungeonIds.add(dId)
                    unlocked = true
                    soundEngine.playDiscovery()
                    spawnBurst(doorX, doorY, dType.accentColor, 14)
                    showNotice(
                        "Дверь отперта!",
                        "Использован «${matchingKey.titleRu}» (${dType.titleRu})",
                        dType.accentColor
                    )
                } else if (dist <= 1.55f && lockedDungeonNoticeCooldownSec <= 0f) {
                    lockedDungeonNoticeCooldownSec = 3.5f
                    showNotice(
                        "Дверь заперта: ${dType.titleRu}",
                        "Нужен «${dType.requiredKey().titleRu}»",
                        Color(0xFFFFD54F)
                    )
                }
            }

            val shouldOpen = unlocked && dist <= 2.95f
            val cur = dungeonDoorOpenStates[dId] ?: world.walkInDungeonDoorStates[dId] ?: 0f
            val target = if (shouldOpen) 1f else 0f
            if (cur != target) {
                // Heavy sliding stone slab in Ancient Ruins moves with deliberate weight
                val speed = when (dType) {
                    com.example.survival.model.DungeonType.ANCIENT_RUINS -> 1.35f
                    com.example.survival.model.DungeonType.FIRE_CATACOMBS -> 1.65f
                    else -> 2.15f
                }
                val step = dt * speed
                val next = if (target > cur) (cur + step).coerceAtMost(1f) else (cur - step).coerceAtLeast(0f)
                if ((cur < 0.15f && next >= 0.15f) || (cur >= 0.85f && next < 0.85f)) {
                    soundEngine.playDoorToggle()
                }
                // Emit themed particles while doorway mechanism slides/opens/closes
                if (next in 0.05f..0.95f && dungeonDoorDustTimer <= 0f) {
                    dungeonDoorDustTimer = 0.11f
                    val dustColor = when (dType) {
                        com.example.survival.model.DungeonType.ANCIENT_RUINS -> Color(0xFFD9CDBA)
                        com.example.survival.model.DungeonType.ABANDONED_MINE -> Color(0xFFC29B6B)
                        com.example.survival.model.DungeonType.MUSHROOM_DUNGEON -> Color(0xFFF279C8)
                        com.example.survival.model.DungeonType.CRYSTAL_LABYRINTH -> Color(0xFF7CE8FF)
                        com.example.survival.model.DungeonType.FIRE_CATACOMBS -> Color(0xFFFF8642)
                    }
                    spawnBurst(doorX, doorY + 0.35f, dustColor, if (dType == com.example.survival.model.DungeonType.ANCIENT_RUINS) 4 else 2)
                }
                dungeonDoorOpenStates[dId] = next
                world.walkInDungeonDoorStates[dId] = next
            } else {
                world.walkInDungeonDoorStates[dId] = cur
            }

            // First-time discovery when the player slithers directly into the dungeon rooms (no underground teleport!)
            val openNow = dungeonDoorOpenStates[dId] ?: 0f
            if (unlocked &&
                openNow >= 0.55f &&
                headCell in layout.floorPositions &&
                dId !in world.enteredWalkInDungeonIds
            ) {
                world.enteredWalkInDungeonIds.add(dId)
                advanceQuest("visit_cave", 1)
                soundEngine.playDiscovery()
                showNotice(
                    dType.titleRu,
                    "Осмотрите залы, сундуки и редкие ресурсы!",
                    dType.accentColor
                )
            }
        }
        // Clean up faraway door animation entries
        if (dungeonDoorOpenStates.size > 24) {
            dungeonDoorOpenStates.keys.retainAll(activeIds)
        }
        if (world.walkInDungeonDoorStates.size > 24) {
            world.walkInDungeonDoorStates.keys.retainAll(activeIds)
        }
    }

    private fun ensureSurfaceDungeonEnemies(layout: WalkInDungeonLayout) {
        if (surfaceDungeonEnemies.containsKey(layout.id)) return
        val defeated = world.defeatedWalkInEnemies[layout.id] ?: emptySet()
        val list = ArrayList<DungeonEnemy>(4)

        val bossKind = when (layout.dungeonType) {
            com.example.survival.model.DungeonType.ABANDONED_MINE -> EnemyKind.BOSS_STONE_GOLEM
            com.example.survival.model.DungeonType.MUSHROOM_DUNGEON -> EnemyKind.BOSS_MUSHROOM_WARDEN
            com.example.survival.model.DungeonType.CRYSTAL_LABYRINTH -> EnemyKind.BOSS_CRYSTAL_DRAGON
            com.example.survival.model.DungeonType.ANCIENT_RUINS -> EnemyKind.BOSS_ANCIENT_KEEPER
            com.example.survival.model.DungeonType.FIRE_CATACOMBS -> EnemyKind.BOSS_INFERNO_TITAN
        }
        val guardKind = when (layout.dungeonType) {
            com.example.survival.model.DungeonType.ABANDONED_MINE -> EnemyKind.STONE_BEETLE
            com.example.survival.model.DungeonType.MUSHROOM_DUNGEON -> EnemyKind.GLOW_SHROOM_FIEND
            com.example.survival.model.DungeonType.CRYSTAL_LABYRINTH -> EnemyKind.CRYSTAL_GUARD
            com.example.survival.model.DungeonType.ANCIENT_RUINS -> EnemyKind.ANCIENT_GUARDIAN
            com.example.survival.model.DungeonType.FIRE_CATACOMBS -> EnemyKind.MAGMA_ELEMENTAL
        }

        val bossId = "${layout.id}_boss"
        if (bossId !in defeated && layout.id !in world.defeatedWalkInBossIds) {
            val bossMaxHp = bossKind.maxHp * 1.35f * worldDifficulty.enemyHpMult
            list.add(
                DungeonEnemy(
                    id = bossId,
                    kind = bossKind,
                    x = layout.bossSpawnPos.x.toFloat(),
                    y = layout.bossSpawnPos.y.toFloat(),
                    hp = bossMaxHp,
                    maxHp = bossMaxHp,
                    shieldActive = true,
                    stunRemainingSec = 0f,
                    shieldCooldownSec = 0f
                )
            )
        }

        layout.guardSpawnPositions.forEachIndexed { idx, gPos ->
            val gId = "${layout.id}_guard_$idx"
            if (gId !in defeated) {
                val gMaxHp = guardKind.maxHp * worldDifficulty.enemyHpMult
                list.add(
                    DungeonEnemy(
                        id = gId,
                        kind = guardKind,
                        x = gPos.x.toFloat(),
                        y = gPos.y.toFloat(),
                        hp = gMaxHp,
                        maxHp = gMaxHp
                    )
                )
            }
        }

        surfaceDungeonEnemies[layout.id] = list
    }

    private fun tickSurfaceWalkInDungeons(dt: Float, head: SnakePoint) {
        if (isUnderground || isPaused || openPanel != SurvivalPanel.NONE || chestReveal != null) return
        val gx = head.x.roundToInt()
        val gy = head.y.roundToInt()
        val headCell = GridPos(gx, gy)
        val nearby = world.getVisibleWalkInDungeonsInArea(gx - 38, gx + 38, gy - 42, gy + 38)
        val targetPlayerIsHost = multiplayerRole != MultiplayerRole.CLIENT
        val coilBonuses = currentEquipBonuses()

        for (layout in nearby) {
            val playerInside = headCell in layout.floorPositions
            val unlocked = world.isWalkInDungeonUnlocked(layout.id)
            if (unlocked || playerInside) {
                ensureSurfaceDungeonEnemies(layout)
            }

            // One-time Healing Basin restoration inside side sanctuary
            val basin = layout.healingBasinPos
            if (basin != null &&
                layout.id !in world.usedWalkInFountainIds &&
                hypot(head.x - basin.x, head.y - basin.y) <= 1.25f
            ) {
                world.usedWalkInFountainIds.add(layout.id)
                hp = (hp + 60f).coerceAtMost(maxHpValue())
                energy = (energy + 60f).coerceAtMost(100f)
                hunger = (hunger + 35f).coerceAtMost(100f)
                spawnBurst(basin.x.toFloat(), basin.y.toFloat(), Color(0xFF6EF5E0), 20)
                soundEngine.playDiscovery()
                showNotice(
                    "Целебный источник",
                    "Восстановлено +60 HP, +60 энергии и +35 сытости!",
                    Color(0xFF6EF5E0)
                )
            }

            // Floor hazards (Lava moat in Fire Catacombs, Toxic Spore vents in Mushroom Dungeon)
            if (playerInside &&
                headCell in layout.hazardPositions &&
                layout.id !in world.quenchedWalkInDungeonIds &&
                hazardDamageCooldownSec <= 0f
            ) {
                hazardDamageCooldownSec = 1.0f
                val isFire = layout.dungeonType == com.example.survival.model.DungeonType.FIRE_CATACOMBS
                val hazCol = if (isFire) Color(0xFFFF6D24) else Color(0xFFB4FF4A)
                spawnBurst(head.x, head.y, hazCol, 8)
                damageSnake(if (isFire) 7f else 5f, isMagicAttack = !isFire, sourceLabel = if (isFire) "Река лавы" else "Споры")
            }

            // Room puzzle mechanisms (unlock sealed northern Boss Gate + quench hazards!)
            val roomMechs = layout.mechanisms.filter { !it.isBossArena }
            if (playerInside && roomMechs.isNotEmpty() && layout.id !in world.openedWalkInGateDungeonIds) {
                for (m in roomMechs) {
                    if (m.id in world.activatedWalkInMechanismIds) continue
                    if (hypot(head.x - m.pos.x, head.y - m.pos.y) <= 1.3f) {
                        if (m.kind == DungeonMechanismKind.RUNE_PLATE) {
                            val activeOrderCount = roomMechs.count { it.id in world.activatedWalkInMechanismIds }
                            if (m.orderIndex != activeOrderCount + 1) {
                                roomMechs.forEach { world.activatedWalkInMechanismIds.remove(it.id) }
                                spawnBurst(m.pos.x.toFloat(), m.pos.y.toFloat(), Color(0xFFFF5252), 14)
                                soundEngine.playUiClick()
                                showNotice(
                                    "Неверный порядок рун!",
                                    "Активируйте плиты по порядку: 1 → 2 → 3",
                                    Color(0xFFFF6E6E)
                                )
                                break
                            }
                        }
                        world.activatedWalkInMechanismIds.add(m.id)
                        val doneCount = roomMechs.count { it.id in world.activatedWalkInMechanismIds }
                        spawnBurst(m.pos.x.toFloat(), m.pos.y.toFloat(), layout.dungeonType.accentColor, 16)
                        if (doneCount >= roomMechs.size) {
                            world.openedWalkInGateDungeonIds.add(layout.id)
                            if (layout.dungeonType == com.example.survival.model.DungeonType.FIRE_CATACOMBS ||
                                layout.dungeonType == com.example.survival.model.DungeonType.MUSHROOM_DUNGEON
                            ) {
                                world.quenchedWalkInDungeonIds.add(layout.id)
                            }
                            soundEngine.playPuzzleSolved()
                            screenShakeMagnitude = 0.35f
                            val bonusText = when (layout.dungeonType) {
                                com.example.survival.model.DungeonType.FIRE_CATACOMBS -> "Лава остыла и врата арены открыты!"
                                com.example.survival.model.DungeonType.MUSHROOM_DUNGEON -> "Споры рассеялись и врата арены открыты!"
                                com.example.survival.model.DungeonType.CRYSTAL_LABYRINTH -> "Кристальные врата арены открыты!"
                                com.example.survival.model.DungeonType.ANCIENT_RUINS -> "Древняя печать снята — путь к боссу открыт!"
                                com.example.survival.model.DungeonType.ABANDONED_MINE -> "Задвижка открыта — путь в карьер свободен!"
                            }
                            showNotice("Путь открыт!", bonusText, Color(0xFF56E39F))
                        } else {
                            soundEngine.playPuzzleStep()
                            showNotice(
                                "${m.kind.titleRu} ($doneCount/${roomMechs.size})",
                                "Активируйте остальные механизмы, чтобы открыть врата!",
                                layout.dungeonType.accentColor
                            )
                        }
                        break
                    }
                }
            }

            val enemies = surfaceDungeonEnemies[layout.id] ?: continue
            if (enemies.isEmpty()) continue
            val distToBoss = hypot(head.x - layout.bossSpawnPos.x, head.y - layout.bossSpawnPos.y)
            if (!playerInside && distToBoss > 30f) continue

            // Boss-Arena Interactive Weakpoints (make every boss fight unique & thrilling!)
            val bossIdx = enemies.indexOfFirst { it.kind.isBoss && it.hp > 0f }
            val bossMechs = layout.mechanisms.filter { it.isBossArena }
            if (bossIdx >= 0 && bossMechs.isNotEmpty() && playerInside) {
                for (bm in bossMechs) {
                    if (bm.id in world.activatedWalkInMechanismIds) continue
                    if (hypot(head.x - bm.pos.x, head.y - bm.pos.y) <= 1.35f) {
                        val b = enemies[bossIdx]
                        if (bm.kind == DungeonMechanismKind.BOSS_RUNE_SEAL) {
                            val activeSealCount = bossMechs.count { it.id in world.activatedWalkInMechanismIds }
                            if (bm.orderIndex != activeSealCount + 1) {
                                bossMechs.forEach { world.activatedWalkInMechanismIds.remove(it.id) }
                                spawnBurst(bm.pos.x.toFloat(), bm.pos.y.toFloat(), Color(0xFFFF5252), 14)
                                soundEngine.playUiClick()
                                showNotice("Печати сброшены!", "Наступите на печати суда по порядку: 1 → 2 → 3", Color(0xFFFF7070))
                                break
                            }
                            world.activatedWalkInMechanismIds.add(bm.id)
                            spawnBurst(bm.pos.x.toFloat(), bm.pos.y.toFloat(), Color(0xFFFFD54F), 16)
                            if (activeSealCount + 1 < bossMechs.size) {
                                soundEngine.playPuzzleStep()
                                showNotice("Печать суда ${activeSealCount + 1}/3", "Активируйте следующую печать!", Color(0xFFFFD54F))
                                break
                            }
                            // All 3 Rune Seals lit -> GOLDEN JUDGEMENT BOLT from the sky!
                            activeBossBeams.add(
                                BossLaserBeamEffect(
                                    id = System.nanoTime(),
                                    points = listOf(b.x to (b.y - 6.5f), b.x to b.y),
                                    colorArgb = 0xFFFFE066L,
                                    remainingSec = 0.85f,
                                    maxSec = 0.85f,
                                    isBolt = true
                                )
                            )
                            val dmg = b.maxHp * 0.34f
                            val remHp = b.hp - dmg
                            soundEngine.playPuzzleSolved()
                            screenShakeMagnitude = 0.55f
                            spawnBurst(b.x, b.y, Color(0xFFFFE066), 30)
                            if (remHp <= 0f) {
                                onSurfaceEnemyDefeated(b, layout)
                            } else {
                                enemies[bossIdx] = b.copy(
                                    hp = remHp,
                                    shieldActive = false,
                                    stunRemainingSec = 4.6f,
                                    shieldCooldownSec = 9.0f,
                                    hurtFlashSec = 0.55f,
                                    lastDamageText = "СУД! -${dmg.toInt()}"
                                )
                                showNotice("МОЛНИЯ СУДА!", "Щит сломан! Босс оглушён на 4.6с — урон ×2.5!", Color(0xFFFFE066))
                            }
                            break
                        }

                        // Instant weakpoint triggers for Golem Pillar, Mushroom Spore Pod, Crystal Mirror & Inferno Frost Orb
                        world.activatedWalkInMechanismIds.add(bm.id)
                        val (beamCol, titleRu, dmgFrac, isBolt) = when (bm.kind) {
                            DungeonMechanismKind.BOSS_PILLAR_CORE -> Quadruple(0xFFFFB74DL, "ОБВАЛ!", 0.22f, false)
                            DungeonMechanismKind.BOSS_SPORE_POD -> Quadruple(0xFF9CFF57L, "ВЗРЫВ СПОР!", 0.20f, false)
                            DungeonMechanismKind.BOSS_PRISM_MIRROR -> Quadruple(0xFF5CF2FFL, "ЛУЧ ПРИЗМЫ!", 0.22f, false)
                            DungeonMechanismKind.BOSS_FROST_ORB -> Quadruple(0xFF6ECBFFL, "ПАРОВОЙ УДАР!", 0.20f, false)
                            else -> Quadruple(0xFFFFE066L, "УДАР!", 0.20f, false)
                        }
                        activeBossBeams.add(
                            BossLaserBeamEffect(
                                id = System.nanoTime(),
                                points = listOf(bm.pos.x.toFloat() to bm.pos.y.toFloat(), b.x to b.y),
                                colorArgb = beamCol,
                                remainingSec = 0.72f,
                                maxSec = 0.72f,
                                isBolt = isBolt
                            )
                        )
                        val dmg = b.maxHp * dmgFrac
                        val remHp = b.hp - dmg
                        soundEngine.playPuzzleSolved()
                        screenShakeMagnitude = 0.45f
                        spawnBurst(bm.pos.x.toFloat(), bm.pos.y.toFloat(), Color(beamCol), 18)
                        spawnBurst(b.x, b.y, Color(beamCol), 26)
                        if (remHp <= 0f) {
                            onSurfaceEnemyDefeated(b, layout)
                        } else {
                            enemies[bossIdx] = b.copy(
                                hp = remHp,
                                shieldActive = false,
                                stunRemainingSec = 3.8f,
                                shieldCooldownSec = 8.5f,
                                hurtFlashSec = 0.48f,
                                lastDamageText = "$titleRu -${dmg.toInt()}"
                            )
                            showNotice(titleRu, "Броня пробита! Оглушение 3.8с — ваш урон ×2.5!", Color(beamCol))
                        }
                        break
                    }
                }
            }

            val defeatedThisTick = ArrayList<DungeonEnemy>()
            val summonedMinions = ArrayList<DungeonEnemy>()

            for (i in enemies.indices) {
                var en = enemies[i]
                val cooldown = (en.hitCooldownSec - dt).coerceAtLeast(0f)
                val hurtFlash = (en.hurtFlashSec - dt).coerceAtLeast(0f)
                val dist = hypot(en.x - head.x, en.y - head.y)

                // Manage Boss stun / shield recovery cycle
                var curStun = (en.stunRemainingSec - dt).coerceAtLeast(0f)
                var curShield = en.shieldActive
                var curShieldCd = en.shieldCooldownSec
                if (en.kind.isBoss && curStun <= 0f && !curShield) {
                    curShieldCd -= dt
                    if (curShieldCd <= 0f) {
                        curShield = true
                        curShieldCd = 0f
                        // Re-arm spent weakpoints inside the boss arena so the mechanic stays replayable!
                        bossMechs.forEach { world.activatedWalkInMechanismIds.remove(it.id) }
                        if (playerInside) {
                            spawnBurst(en.x, en.y, en.kind.accentColor, 16)
                            showNotice("Щит восстановлен!", "Активируйте объекты арены, чтобы снова пробить щит!", en.kind.accentColor)
                        }
                    }
                }
                en = en.copy(stunRemainingSec = curStun, shieldActive = curShield, shieldCooldownSec = curShieldCd)

                if (targetPlayerIsHost &&
                    cooldown <= 0f &&
                    SurvivalMovementEngine.isPointSurrounded(snakePoints, en.x, en.y)
                ) {
                    val hit = SurvivalCombatHelper.calculateEnemyHit(
                        attackerX = head.x,
                        attackerY = head.y,
                        enemyX = en.x,
                        enemyY = en.y,
                        enemyKind = en.kind,
                        bonuses = coilBonuses,
                        random = random
                    )
                    val mult = when {
                        en.stunRemainingSec > 0f -> 2.5f
                        en.shieldActive -> 0.35f
                        else -> 1f
                    }
                    val scaledDmg = hit.finalDamage * mult
                    val lbl = when {
                        en.stunRemainingSec > 0f -> "КРИТ ×2.5 -${scaledDmg.toInt()}"
                        en.shieldActive -> "ЩИТ -${scaledDmg.toInt()}"
                        else -> hit.damageLabel
                    }
                    en = en.copy(
                        hp = en.hp - scaledDmg,
                        pulseAlpha = 0.85f,
                        hitCooldownSec = 0.55f,
                        hurtFlashSec = 0.24f,
                        knockbackVx = hit.knockbackVx * 0.45f,
                        knockbackVy = hit.knockbackVy * 0.45f,
                        lastDamageText = lbl
                    )
                    spawnBurst(en.x, en.y, if (en.stunRemainingSec > 0f) Color(0xFFFFD54F) else en.kind.accentColor, 6)
                } else {
                    en = en.copy(
                        hitCooldownSec = cooldown,
                        hurtFlashSec = hurtFlash,
                        lastDamageText = if (hurtFlash <= 0f) null else en.lastDamageText
                    )
                }

                if (en.hp <= 0f) {
                    defeatedThisTick.add(en)
                    continue
                }

                // Phase 2 enrage at <= 50% HP for dungeon bosses
                var phase = en.phase
                if (en.kind.isBoss && phase == 1 && en.hp <= en.maxHp * 0.5f) {
                    phase = 2
                    soundEngine.playBossWarning()
                    spawnBurst(en.x, en.y, en.kind.accentColor, 22)
                    if (targetPlayerIsHost) {
                        showNotice("ЯРОСТЬ БОССА (Фаза 2)!", "${en.kind.titleRu} вызывает подкрепление!", Color(0xFFFF5252))
                    }
                    if (enemies.size + summonedMinions.size < 10) {
                        val summonKind = when (en.kind) {
                            EnemyKind.BOSS_STONE_GOLEM -> EnemyKind.STONE_BEETLE
                            EnemyKind.BOSS_MUSHROOM_WARDEN -> EnemyKind.GLOW_SHROOM_FIEND
                            EnemyKind.BOSS_CRYSTAL_DRAGON -> EnemyKind.CRYSTAL_GUARD
                            EnemyKind.BOSS_ANCIENT_KEEPER -> EnemyKind.ANCIENT_GUARDIAN
                            else -> EnemyKind.MAGMA_ELEMENTAL
                        }
                        summonedMinions.add(
                            DungeonEnemy(
                                id = "ssum_${en.id}_${System.nanoTime() % 10000}",
                                kind = summonKind,
                                x = en.x + 1.15f,
                                y = en.y + 0.65f,
                                hp = summonKind.maxHp * 0.78f * worldDifficulty.enemyHpMult,
                                maxHp = summonKind.maxHp * 0.78f * worldDifficulty.enemyHpMult
                            )
                        )
                    }
                }

                var kx = en.knockbackVx
                var ky = en.knockbackVy
                var nx = en.x + kx * dt
                var ny = en.y + ky * dt
                val damp = exp(-9.5f * dt)
                kx *= damp
                ky *= damp
                if (hypot(kx, ky) < 0.08f) {
                    kx = 0f
                    ky = 0f
                }

                var nvx = en.vx
                var nvy = en.vy
                var actTimer = en.actionTimer - dt
                var specCd = en.specialCooldown - dt

                val canSeePlayer = playerInside && (dist <= 0.25f || world.hasLineOfSight(en.x, en.y, head.x, head.y, false, null))
                // Stunned bosses freeze in place and don't attack during vulnerability window!
                if (en.stunRemainingSec <= 0f) {
                    val aggroRange = if (en.kind.isBoss) 12.5f else 8.5f
                    val phaseMult = if (phase >= 2) 1.28f else 1f
                    if (canSeePlayer && dist < aggroRange && dist > 0.25f) {
                        val lunge = if (en.kind.isBoss && actTimer < 0.7f) 1.48f else 1f
                        val spd = en.kind.moveSpeed * phaseMult * lunge
                        nvx = ((head.x - en.x) / dist) * spd
                        nvy = ((head.y - en.y) / dist) * spd
                        nx += nvx * dt
                        ny += nvy * dt
                    } else if (actTimer <= 0f) {
                        val dxHome = en.arenaCenterX - en.x
                        val dyHome = en.arenaCenterY - en.y
                        val homeDist = hypot(dxHome, dyHome)
                        if (homeDist > 2.6f) {
                            nvx = (dxHome / homeDist) * en.kind.moveSpeed * 0.55f
                            nvy = (dyHome / homeDist) * en.kind.moveSpeed * 0.55f
                        } else {
                            nvx = (random.nextFloat() - 0.5f) * en.kind.moveSpeed * 0.75f
                            nvy = (random.nextFloat() - 0.5f) * en.kind.moveSpeed * 0.75f
                        }
                        actTimer = 2.0f + random.nextFloat() * 1.4f
                    } else {
                        nx += nvx * dt * 0.45f
                        ny += nvy * dt * 0.45f
                    }
                }

                val enemyRadius = if (en.kind.isBoss) 0.56f else 0.34f
                val (rx, ry) = world.resolveCircleCollision(nx, ny, enemyRadius, false, null)
                if (abs(rx - nx) > 0.02f) nvx = -nvx
                if (abs(ry - ny) > 0.02f) nvy = -nvy
                nx = rx
                ny = ry

                var pulse = (en.pulseAlpha - dt * 1.6f).coerceAtLeast(0f)

                if (en.stunRemainingSec <= 0f && canSeePlayer && en.kind.isBoss && targetPlayerIsHost && dist <= 12.5f && specCd <= 0f && bossTelegraphs.size < 4) {
                    specCd = if (phase >= 2) 2.9f else 4.4f
                    pulse = 1f
                    bossTelegraphs.add(
                        BossAttackTelegraph(
                            id = "stg_${en.id}_${System.nanoTime() % 100000}",
                            x = head.x,
                            y = head.y,
                            radius = 2.25f,
                            colorArgb = en.kind.accentColor.toArgb().toLong() and 0xFFFFFFFFL,
                            remainingSec = if (phase >= 2) 0.95f else 1.25f,
                            totalSec = if (phase >= 2) 0.95f else 1.25f,
                            damage = en.kind.damage * (if (phase >= 2) 1.25f else 1.0f),
                            isMagic = en.kind != EnemyKind.BOSS_STONE_GOLEM
                        )
                    )
                }

                if (en.stunRemainingSec <= 0f && canSeePlayer && actTimer <= 0f) {
                    actTimer = if (en.kind.isBoss) 3.1f else 2.7f
                    val isMagicRanged = en.kind == EnemyKind.GLOW_SHROOM_FIEND ||
                        en.kind == EnemyKind.CRYSTAL_GUARD ||
                        en.kind == EnemyKind.MAGMA_ELEMENTAL ||
                        en.kind == EnemyKind.BOSS_CRYSTAL_DRAGON ||
                        en.kind == EnemyKind.BOSS_MUSHROOM_WARDEN ||
                        en.kind == EnemyKind.BOSS_INFERNO_TITAN
                    if ((en.kind.isBoss || isMagicRanged) && dist <= 3.0f) {
                        pulse = 1f
                        if (targetPlayerIsHost) {
                            damageSnake(en.kind.damage * 0.85f * worldDifficulty.enemyDamageMult, isMagicAttack = isMagicRanged, sourceLabel = en.kind.titleRu)
                        }
                    }
                }

                if (en.stunRemainingSec <= 0f &&
                    targetPlayerIsHost &&
                    hypot(nx - head.x, ny - head.y) <= (if (en.kind.isBoss) 0.96f else 0.68f) &&
                    world.hasLineOfSight(nx, ny, head.x, head.y, false, null)
                ) {
                    damageSnake(en.kind.damage * worldDifficulty.enemyDamageMult, isMagicAttack = false, sourceLabel = en.kind.titleRu)
                }

                enemies[i] = en.copy(
                    x = nx,
                    y = ny,
                    vx = nvx,
                    vy = nvy,
                    actionTimer = actTimer,
                    pulseAlpha = pulse,
                    knockbackVx = kx,
                    knockbackVy = ky,
                    phase = phase,
                    specialCooldown = specCd
                )
            }

            if (summonedMinions.isNotEmpty()) {
                enemies.addAll(summonedMinions)
            }
            for (dead in defeatedThisTick) {
                onSurfaceEnemyDefeated(dead, layout)
            }
        }
    }

    private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    private fun findTappedSurfaceDungeonEnemy(wx: Float, wy: Float): Pair<WalkInDungeonLayout, Int>? {
        val tx = wx.roundToInt()
        val ty = wy.roundToInt()
        val nearby = world.getVisibleWalkInDungeonsInArea(tx - 38, tx + 38, ty - 42, ty + 38)
        for (layout in nearby) {
            val list = surfaceDungeonEnemies[layout.id] ?: continue
            val idx = list.indexOfFirst { hypot(it.x - wx, it.y - wy) <= (if (it.kind.isBoss) 1.55f else 1.0f) }
            if (idx >= 0) return layout to idx
        }
        return null
    }

    private fun findNearestSurfaceDungeonEnemy(head: SnakePoint, maxRange: Float): Pair<WalkInDungeonLayout, Int>? {
        val gx = head.x.roundToInt()
        val gy = head.y.roundToInt()
        val nearby = world.getVisibleWalkInDungeonsInArea(gx - 38, gx + 38, gy - 42, gy + 38)
        var bestPair: Pair<WalkInDungeonLayout, Int>? = null
        var bestDist = maxRange
        for (layout in nearby) {
            val list = surfaceDungeonEnemies[layout.id] ?: continue
            for (i in list.indices) {
                val en = list[i]
                val d = hypot(en.x - head.x, en.y - head.y)
                if (d <= bestDist && world.hasLineOfSight(head.x, head.y, en.x, en.y, false, null)) {
                    bestDist = d
                    bestPair = layout to i
                }
            }
        }
        return bestPair
    }

    private fun strikeSurfaceDungeonEnemy(layout: WalkInDungeonLayout, targetIdx: Int) {
        if (playerAttackCooldownSec > 0f) return
        val head = snakePoints.firstOrNull() ?: return
        val list = surfaceDungeonEnemies[layout.id] ?: return
        if (targetIdx !in list.indices) return
        val en = list[targetIdx]
        if (en.hitCooldownSec > 0f) return

        val hit = SurvivalCombatHelper.calculateEnemyHit(
            attackerX = head.x,
            attackerY = head.y,
            enemyX = en.x,
            enemyY = en.y,
            enemyKind = en.kind,
            bonuses = currentEquipBonuses(),
            random = random
        )
        playerAttackCooldownSec = 0.42f
        val mult = when {
            en.stunRemainingSec > 0f -> 2.5f
            en.shieldActive -> 0.35f
            else -> 1f
        }
        val scaledDmg = hit.finalDamage * mult
        val label = when {
            en.stunRemainingSec > 0f -> "КРИТ ×2.5 -${scaledDmg.toInt()}"
            en.shieldActive -> "ЩИТ -${scaledDmg.toInt()}"
            else -> hit.damageLabel
        }
        if (en.shieldActive && shieldHintCooldownSec <= 0f) {
            shieldHintCooldownSec = 4.0f
            showNotice("У босса щит!", "Наползите на светящиеся объекты арены, чтобы разбить щит!", Color(0xFF7CE8FF))
        }
        val remHp = en.hp - scaledDmg
        spawnBurst(en.x, en.y, if (en.stunRemainingSec > 0f || hit.isCrit) Color(0xFFFFD54F) else en.kind.accentColor, if (en.stunRemainingSec > 0f) 16 else 9)
        soundEngine.playUiClick()
        if (remHp <= 0f) {
            onSurfaceEnemyDefeated(en, layout)
        } else {
            list[targetIdx] = en.copy(
                hp = remHp,
                pulseAlpha = 0.85f,
                hitCooldownSec = 0.36f,
                hurtFlashSec = 0.28f,
                knockbackVx = hit.knockbackVx,
                knockbackVy = hit.knockbackVy,
                lastDamageText = label
            )
        }
        publishRenderState()
    }

    private fun onSurfaceEnemyDefeated(enemy: DungeonEnemy, layout: WalkInDungeonLayout) {
        val dropX = enemy.x
        val dropY = enemy.y
        surfaceDungeonEnemies[layout.id]?.removeAll { it.id == enemy.id }
        world.defeatedWalkInEnemies.getOrPut(layout.id) { mutableSetOf() }.add(enemy.id)
        spawnBurst(dropX, dropY, enemy.kind.accentColor, 20)
        soundEngine.playDiscovery()

        val exclusiveMat = when (layout.dungeonType) {
            com.example.survival.model.DungeonType.ABANDONED_MINE -> SurvivalItemType.MINERS_BRASS
            com.example.survival.model.DungeonType.MUSHROOM_DUNGEON -> SurvivalItemType.ABYSS_SPORE
            com.example.survival.model.DungeonType.CRYSTAL_LABYRINTH -> SurvivalItemType.PRISM_SHARD
            com.example.survival.model.DungeonType.ANCIENT_RUINS -> SurvivalItemType.RUNE_TABLET
            com.example.survival.model.DungeonType.FIRE_CATACOMBS -> SurvivalItemType.EMBER_CORE
        }

        if (enemy.kind.isBoss) {
            world.defeatedWalkInBossIds.add(layout.id)
            coins += 120
            addXp(180)
            giveItemWithFeedback(SurvivalItemType.RAINBOW_APPLE, 1, dropX, dropY)
            giveItemWithFeedback(SurvivalItemType.SOUL_ELIXIR, 1, dropX, dropY)
            giveItemWithFeedback(SurvivalItemType.TREASURE_GOBLET, 1, dropX, dropY)
            giveItemWithFeedback(exclusiveMat, 3, dropX, dropY)
            when (enemy.kind) {
                EnemyKind.BOSS_STONE_GOLEM -> {
                    giveItemWithFeedback(SurvivalItemType.MINER_HAMMER, 1, dropX, dropY)
                    giveItemWithFeedback(SurvivalItemType.GOLEM_HEART_SHIELD, 1, dropX, dropY)
                    onSpecialSkinUnlocked?.invoke("golem_forge")
                }
                EnemyKind.BOSS_MUSHROOM_WARDEN -> {
                    giveItemWithFeedback(SurvivalItemType.SPORE_STAFF, 1, dropX, dropY)
                    giveItemWithFeedback(SurvivalItemType.MYCELIUM_CROWN, 1, dropX, dropY)
                    onSpecialSkinUnlocked?.invoke("shroom_mycelium")
                }
                EnemyKind.BOSS_CRYSTAL_DRAGON -> {
                    giveItemWithFeedback(SurvivalItemType.CRYSTAL_CORE, 1, dropX, dropY)
                    giveItemWithFeedback(SurvivalItemType.PRISM_SCYTHE, 1, dropX, dropY)
                    onSpecialSkinUnlocked?.invoke("crystal_wyrm")
                }
                EnemyKind.BOSS_ANCIENT_KEEPER -> {
                    giveItemWithFeedback(SurvivalItemType.WARRIOR_EMBLEM, 1, dropX, dropY)
                    giveItemWithFeedback(SurvivalItemType.PHARAOH_SCEPTER, 1, dropX, dropY)
                    onSpecialSkinUnlocked?.invoke("runic_sentinel")
                }
                EnemyKind.BOSS_INFERNO_TITAN -> {
                    giveItemWithFeedback(SurvivalItemType.INFERNO_BLADE, 1, dropX, dropY)
                    giveItemWithFeedback(SurvivalItemType.TITAN_CORE_RING, 1, dropX, dropY)
                    onSpecialSkinUnlocked?.invoke("inferno_wyvern")
                }
                else -> Unit
            }
            val allDungeonKeys = listOf(
                SurvivalItemType.MINE_KEY,
                SurvivalItemType.MUSHROOM_KEY,
                SurvivalItemType.CRYSTAL_KEY,
                SurvivalItemType.RUINS_KEY,
                SurvivalItemType.FIRE_KEY
            )
            val ownIdx = allDungeonKeys.indexOf(layout.dungeonType.requiredKey()).coerceAtLeast(0)
            val droppedKey = allDungeonKeys[(ownIdx + 1 + random.nextInt(allDungeonKeys.size - 1)) % allDungeonKeys.size]
            if (random.nextFloat() < 0.85f) giveItemWithFeedback(droppedKey, 1, dropX, dropY)
            showNotice(
                "БОСС ПОВЕРЖЕН!",
                "${enemy.kind.titleRu}: легендарный трофей, +120 монет, +180 XP и скин!",
                Color(0xFFFFD54F)
            )
        } else {
            coins += 12 + random.nextInt(12)
            addXp(30)
            when (random.nextInt(6)) {
                0 -> giveItemWithFeedback(exclusiveMat, 1, dropX, dropY)
                1 -> giveItemWithFeedback(SurvivalItemType.CRYSTAL, 1, dropX, dropY)
                2 -> giveItemWithFeedback(SurvivalItemType.HEALING_POTION, 1, dropX, dropY)
                3 -> giveItemWithFeedback(SurvivalItemType.SOUL_ELIXIR, 1, dropX, dropY)
                4 -> giveItemWithFeedback(SurvivalItemType.IRON_ORE, 2, dropX, dropY)
                else -> giveItemWithFeedback(SurvivalItemType.MAGIC_ESSENCE, 1, dropX, dropY)
            }
        }
        refreshInteractiveMapSnapshotNow()
        if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
    }

    private fun enterDungeonFromNode(node: ResourceNode) {
        val dungeonType = node.dungeonType ?: com.example.survival.model.DungeonType.ABANDONED_MINE
        val requiredKey = dungeonType.requiredKey()
        val alreadyVisited = node.id in world.unlockedDungeonIds ||
            node.id in world.dungeons ||
            node.id in world.savedDungeonSummaries
        if (!alreadyVisited) {
            val matchingKey = inventory.mapNotNull { it.item }.firstOrNull { dungeonType.acceptsKey(it) }
            if (matchingKey == null || !SurvivalInventoryHelper.removeItem(inventory, matchingKey, 1)) {
                showNotice(
                    "Дверь заперта: ${dungeonType.titleRu}",
                    "Нужен «${requiredKey.titleRu}» (в сундуках или у торговца)",
                    Color(0xFFFFD54F)
                )
                publishRenderState()
                return
            }
            world.unlockedDungeonIds.add(node.id)
            showNotice(
                "Дверь отперта!",
                "Использован «${matchingKey.titleRu}» (${dungeonType.titleRu})",
                dungeonType.accentColor
            )
        }

        val dungeon = world.getOrCreateDungeon(node)
        activeDungeon = dungeon
        isUnderground = true
        dungeonTransitionCooldownSec = 1.4f
        mustLeaveExitThreshold = true
        lastExitedEntranceId = null
        bossTelegraphs.clear()
        activeClueNote = null
        activeChestNodeId = null
        resetSnakePosition(dungeon.spawnGx.toFloat(), dungeon.spawnGy.toFloat())
        world.markExploredAround(dungeon.spawnGx, dungeon.spawnGy, discoveryRadius(), true)
        advanceQuest("visit_cave", 1)
        showNotice(dungeon.type.titleRu, "Ищите записки-подсказки, тайники и одолейте босса!", dungeon.type.accentColor)
        soundEngine.playNewBiome()
        refreshInteractiveMapSnapshotNow()
        if (multiplayerRole == MultiplayerRole.HOST) {
            broadcastDungeonOpened(dungeon)
            persistNow()
        } else if (multiplayerRole == MultiplayerRole.CLIENT) {
            sendFromClientMsg(JSONObject().apply {
                put("type", "DUNGEON_ENTER")
                put("node", MultiplayerCodec.encodeNode(node))
            })
        } else {
            persistNow()
        }
        publishRenderState()
    }

    private fun exitDungeonToSurface() {
        val exitedId = activeDungeon?.id
        val retX = activeDungeon?.returnSurfaceGx?.toFloat() ?: 8f
        val retY = (activeDungeon?.returnSurfaceGy ?: -6).toFloat() + 2.1f
        activeDungeon = null
        isUnderground = false
        dungeonTransitionCooldownSec = 1.5f
        mustLeaveExitThreshold = false
        lastExitedEntranceId = exitedId
        bossTelegraphs.clear()
        activeClueNote = null
        activeChestNodeId = null
        resetSnakePosition(retX, retY)
        world.markExploredAround(retX.roundToInt(), retY.roundToInt(), discoveryRadius(), false)
        showNotice("На поверхность!", "Вы вернулись в открытый мир", Color(0xFF4F9D7A))
        refreshInteractiveMapSnapshotNow()
        if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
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
        resetTouchInput()
    }

    private fun openChestNode(node: ResourceNode) {
        val tier = node.type.chestTier ?: ChestTier.WOODEN
        val chestList = world.chestInventories.getOrPut(node.id) {
            val generated = MutableList(12) { InventorySlot() }
            val cabin = if (!isUnderground) world.getSurfaceCabinForTile(node.gx, node.gy) else null
            val walkInDun = if (!isUnderground) world.getWalkInDungeonForTile(node.gx, node.gy) else null
            val isVaultChest = walkInDun != null && GridPos(node.gx, node.gy) in walkInDun.vaultChestPositions
            val chestBiome = if (isUnderground) currentBiomeAtHead() else (walkInDun?.biome ?: world.surfaceBiomeAt(node.gx, node.gy))
            val luckyBonus = currentEquipBonuses().rareDropBonus + (skillLevels[SkillBranch.EXPLORER] ?: 0) * 0.08f
            val lootResult = SurvivalLootTables.generateChestLoot(
                tier = tier,
                isUnderground = isUnderground,
                biome = chestBiome,
                dungeonType = if (isUnderground) activeDungeon?.type else walkInDun?.dungeonType,
                cabinStyle = cabin?.styleType,
                luckyBonus = luckyBonus,
                seed = world.seed xor (node.gx.toLong() * 31337L) xor (node.gy.toLong() * 65537L),
                lootMult = worldDifficulty.lootMult * (1f + evoLvl("exp_treasure") * 0.12f),
                isVaultChest = isVaultChest
            )
            coins += lootResult.coins

            lootResult.slots.forEach { slot ->
                val itType = slot.item ?: return@forEach
                SurvivalInventoryHelper.addItem(generated, 12, itType, slot.count)
            }

            lootResult.recipeUnlockId?.let { recipeId ->
                if (recipeId !in unlockedRecipes) {
                    val rec = SurvivalRecipes.all.firstOrNull { it.id == recipeId }
                    if (rec != null) {
                        unlockedRecipes.add(recipeId)
                        showNotice("Новый чертёж!", rec.output.titleRu, tier.accentColor)
                    }
                }
            }

            spawnBurst(node.gx.toFloat(), node.gy.toFloat(), tier.accentColor, 14)
            soundEngine.playDiscovery()
            addXp(30)
            advanceQuest("find_ruins", 1)
            generated
        }
        SurvivalInventoryHelper.normalizeSlots(chestList, 12)
        activeChestNodeId = node.id
        activeChestTitle = tier.titleRu
        applyNodeMutation(node.copy(looted = false))
        resetTouchInput()
        if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
        publishRenderState()
    }

    fun takeChestItem(chestIndex: Int, count: Int? = null) {
        val cId = activeChestNodeId ?: return
        val list = world.chestInventories[cId] ?: return
        SurvivalInventoryHelper.normalizeSlots(list, 12)
        val moved = SurvivalInventoryHelper.transferBetweenContainers(
            src = list,
            srcIdx = chestIndex,
            dst = inventory,
            dstCapacity = currentInventoryCapacity(),
            requestedCount = count
        )
        if (moved <= 0) {
            showNotice("Рюкзак полон", "Освободите слот или заберите позже", Color(0xFFE86F52))
            return
        }
        soundEngine.playUiClick()
        if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
        publishRenderState()
    }

    fun storeBackpackItemToChest(invIndex: Int, count: Int? = null) {
        val cId = activeChestNodeId ?: return
        val list = world.chestInventories[cId] ?: return
        SurvivalInventoryHelper.normalizeSlots(list, 12)
        val moved = SurvivalInventoryHelper.transferBetweenContainers(
            src = inventory,
            srcIdx = invIndex,
            dst = list,
            dstCapacity = 12,
            requestedCount = count
        )
        if (moved <= 0) {
            showNotice("Сундук полон", "Нет свободного места в сундуке", Color(0xFFE8A838))
            return
        }
        soundEngine.playUiClick()
        if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
        publishRenderState()
    }

    fun swapOrMergeChestSlots(fromIdx: Int, toIdx: Int) {
        val cId = activeChestNodeId ?: return
        val list = world.chestInventories[cId] ?: return
        SurvivalInventoryHelper.normalizeSlots(list, 12)
        SurvivalInventoryHelper.swapOrMergeSlots(list, fromIdx, toIdx)
        soundEngine.playUiClick()
        publishRenderState()
    }

    fun splitChestSlot(chestIndex: Int) {
        val cId = activeChestNodeId ?: return
        val list = world.chestInventories[cId] ?: return
        if (SurvivalInventoryHelper.splitSlot(list, 12, chestIndex)) {
            soundEngine.playUiClick()
            publishRenderState()
        }
    }

    fun splitInventorySlot(slotIndex: Int) {
        if (SurvivalInventoryHelper.splitSlot(inventory, currentInventoryCapacity(), slotIndex)) {
            soundEngine.playUiClick()
            publishRenderState()
        }
    }

    fun takeFromActiveChest(chestIndex: Int) = takeChestItem(chestIndex, null)

    fun takeAllFromActiveChest() {
        val cId = activeChestNodeId ?: return
        val list = world.chestInventories[cId] ?: return
        val cap = currentInventoryCapacity()
        var tookAny = false
        for (i in list.indices) {
            if (!list[i].isEmpty) {
                if (SurvivalInventoryHelper.transferBetweenContainers(list, i, inventory, cap) > 0) {
                    tookAny = true
                }
            }
        }
        if (list.all { it.isEmpty }) {
            closeActiveChest()
        } else if (!tookAny) {
            showNotice("Рюкзак полон", "Часть вещей осталась в сундуке", Color(0xFFE8A838))
            publishRenderState()
        } else {
            if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
            publishRenderState()
        }
    }

    fun closeActiveChest() {
        val cId = activeChestNodeId
        activeChestNodeId = null
        lastChestBumpElapsed = elapsedTime
        if (cId != null) {
            val list = world.chestInventories[cId]
            if (list == null || list.all { it.isEmpty }) {
                world.chestInventories.remove(cId)
                val head = gridHeadPos()
                val matchedNode = activeDungeon?.nodes?.get(cId)
                    ?: world.getNodesInArea(head.x - 5, head.x + 5, head.y - 5, head.y + 5, isUnderground, activeDungeon)
                        .firstOrNull { it.id == cId }
                matchedNode?.let { applyNodeMutation(it.copy(looted = true)) }
            }
        }
        if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
        publishRenderState()
    }

    // ==================== INVENTORY, EQUIPMENT & CRAFTING SAFETY ====================

    fun equipInventorySlot(slotIndex: Int, explicitSlot: EquipmentSlot? = null) {
        if (slotIndex !in inventory.indices) return
        val item = inventory[slotIndex].item ?: return
        val ok = SurvivalInventoryHelper.equipItemFromInventory(
            inventory = inventory,
            capacity = currentInventoryCapacity(),
            equipment = equipment,
            slotIndex = slotIndex,
            explicitSlot = explicitSlot
        )
        if (!ok) {
            showNotice("Нельзя надеть", "Освободите 1 слот рюкзака для замены экипировки", Color(0xFFE86F52))
            return
        }
        hp = hp.coerceAtMost(maxHpValue())
        soundEngine.playUiClick()
        showNotice("Надето!", item.titleRu, item.primaryColor)
        if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
        publishRenderState()
    }

    fun unequipEquipmentSlot(slot: EquipmentSlot) {
        val equipped = equipment[slot] ?: return
        val ok = SurvivalInventoryHelper.unequipSlotToInventory(
            inventory = inventory,
            capacity = currentInventoryCapacity(),
            equipment = equipment,
            slot = slot
        )
        if (!ok) {
            showNotice("Инвентарь полон", "Освободите слот, чтобы снять ${equipped.titleRu}", Color(0xFFE86F52))
            return
        }
        hp = hp.coerceAtMost(maxHpValue())
        soundEngine.playUiClick()
        if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
        publishRenderState()
    }

    fun useQuickEquippedItem() {
        val item = equipment[EquipmentSlot.QUICK_ITEM] ?: return
        if (item == SurvivalItemType.TELEPORT_CRYSTAL) {
            equipment.remove(EquipmentSlot.QUICK_ITEM)
            refillQuickSlotFromInventory(item)
            triggerTeleportCamp()
            return
        }
        applyFoodOrAppleConsumption(item)
        equipment.remove(EquipmentSlot.QUICK_ITEM)
        refillQuickSlotFromInventory(item)
        if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
        publishRenderState()
    }

    private fun refillQuickSlotFromInventory(item: SurvivalItemType) {
        if (SurvivalInventoryHelper.removeItem(inventory, item, 1)) {
            equipment[EquipmentSlot.QUICK_ITEM] = item
        }
    }

    private fun triggerTeleportCamp() {
        isUnderground = false
        activeDungeon = null
        bossTelegraphs.clear()
        activeClueNote = null
        activeChestNodeId = null
        resetSnakePosition(0f, 0f)
        openPanel = SurvivalPanel.NONE
        showNotice("Телепортация!", "Вы вернулись в безопасный лагерь на поверхности", Color(0xFFB36BFF))
        soundEngine.playNewBiome()
        refreshInteractiveMapSnapshotNow()
        if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
        publishRenderState()
    }

    fun teleportToPlayer(targetPlayerId: String) {
        if (multiplayerRole == MultiplayerRole.SOLO) {
            showNotice("Только в мультиплеере", "Зелье телепортации работает в сетевой игре", Color(0xFF39E6DC))
            return
        }
        val target = remotePlayersMap[targetPlayerId] ?: run {
            showNotice("Игрок не найден", "Союзник отключился или вне зоны сети", Color(0xFFE86F52))
            return
        }
        val tHead = target.snakePoints.firstOrNull() ?: return
        val potionCount = SurvivalInventoryHelper.countItem(inventory, SurvivalItemType.PLAYER_TELEPORT_POTION)
        if (potionCount <= 0) {
            showNotice("Нет зелья телепортации", "Создайте на верстаке или купите у торговца", Color(0xFFFFD54F))
            return
        }

        // Resolve destination layer / dungeon BEFORE consuming the potion
        val targetUnderground = target.isUnderground
        var targetDungeon: DungeonInstance? = null
        if (targetUnderground) {
            val dId = target.dungeonId
            if (dId.isNullOrBlank()) {
                showNotice("Игрок в подземелье", "Не удалось определить координаты подземелья", Color(0xFFE86F52))
                return
            }
            targetDungeon = world.dungeons[dId]
            if (targetDungeon == null) {
                val sum = world.savedDungeonSummaries[dId]
                if (sum != null) {
                    val dummyNode = ResourceNode(
                        id = sum.id,
                        gx = sum.returnSurfaceGx,
                        gy = sum.returnSurfaceGy,
                        isUnderground = false,
                        type = ResourceNodeType.UNDERGROUND_ENTRANCE,
                        dungeonType = sum.type
                    )
                    targetDungeon = world.getOrCreateDungeon(dummyNode)
                }
            }
            if (targetDungeon == null) {
                val parts = dId.split(":")
                val ex = parts.getOrNull(1)?.toIntOrNull()
                val ey = parts.getOrNull(2)?.toIntOrNull()
                if (ex != null && ey != null) {
                    val entr = world.getDungeonEntranceAt(ex, ey)
                    if (entr != null) {
                        targetDungeon = world.getOrCreateDungeon(entr)
                    }
                }
            }
            if (targetDungeon == null) {
                showNotice("Подземелье недоступно", "Синхронизация подземелья ещё не завершена", Color(0xFFE86F52))
                return
            }
        }

        if (!SurvivalInventoryHelper.removeItem(inventory, SurvivalItemType.PLAYER_TELEPORT_POTION, 1)) {
            showNotice("Нет зелья телепортации", "Создайте на верстаке или купите у торговца", Color(0xFFFFD54F))
            return
        }

        val myColor = _lobbyState.value.selectedColorArgb
        val oldHead = snakePoints.firstOrNull()
        if (oldHead != null) {
            teleportEffects.add(
                TeleportEffectEvent(
                    id = System.nanoTime(),
                    x = oldHead.x,
                    y = oldHead.y,
                    colorArgb = myColor,
                    isArrival = false
                )
            )
            spawnBurst(oldHead.x, oldHead.y, Color(myColor), 14)
            broadcastWorldEvent(JSONObject().apply {
                put("type", "WORLD_EVENT")
                put("kind", "teleport")
                put("x", oldHead.x.toDouble())
                put("y", oldHead.y.toDouble())
                put("col", myColor)
                put("arr", false)
            })
        }

        isUnderground = targetUnderground
        activeDungeon = targetDungeon
        bossTelegraphs.clear()
        activeClueNote = null
        activeChestNodeId = null
        openPanel = SurvivalPanel.NONE

        val baseGx = tHead.x.roundToInt()
        val baseGy = tHead.y.roundToInt()
        var destX = tHead.x
        var destY = tHead.y
        var foundSafe = false
        for (radius in 1..4) {
            for (dy in -radius..radius) {
                for (dx in -radius..radius) {
                    if (abs(dx) != radius && abs(dy) != radius) continue
                    val tx = baseGx + dx
                    val ty = baseGy + dy
                    if (!world.isMovementBlocked(tx, ty, targetUnderground, targetDungeon)) {
                        destX = tx.toFloat()
                        destY = ty.toFloat()
                        foundSafe = true
                        break
                    }
                }
                if (foundSafe) break
            }
            if (foundSafe) break
        }

        resetSnakePosition(destX, destY)
        world.markExploredAround(destX.roundToInt(), destY.roundToInt(), discoveryRadius(), targetUnderground)
        teleportEffects.add(
            TeleportEffectEvent(
                id = System.nanoTime() + 1L,
                x = destX,
                y = destY,
                colorArgb = 0xFF39E6DC.toInt(),
                isArrival = true
            )
        )
        spawnBurst(destX, destY, Color(0xFF39E6DC), 18)
        broadcastWorldEvent(JSONObject().apply {
            put("type", "WORLD_EVENT")
            put("kind", "teleport")
            put("x", destX.toDouble())
            put("y", destY.toDouble())
            put("col", 0xFF39E6DC.toInt())
            put("arr", true)
        })
        soundEngine.playDiscovery()
        showNotice("Телепортация!", "Вы перенеслись к ${target.name}", Color(0xFF39E6DC))
        refreshInteractiveMapSnapshotNow()
        if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
        publishRenderState()
    }

    fun useOrEquipSlot(slotIndex: Int) {
        if (slotIndex !in inventory.indices) return
        val slot = inventory[slotIndex]
        val item = slot.item ?: return

        if (item == SurvivalItemType.TELEPORT_CRYSTAL) {
            consumeAtSlot(slotIndex, 1)
            triggerTeleportCamp()
            return
        }

        if (item == SurvivalItemType.PLAYER_TELEPORT_POTION) {
            when {
                multiplayerRole == MultiplayerRole.SOLO -> showNotice(
                    "Только в мультиплеере",
                    "Зелье переносит к игрокам команды в сетевой игре",
                    Color(0xFF39E6DC)
                )
                remotePlayersMap.isEmpty() -> showNotice(
                    "Нет игроков в сети",
                    "Дождитесь подключения союзников для телепортации",
                    Color(0xFF39E6DC)
                )
                else -> showNotice(
                    "Выберите игрока на карте",
                    "Откройте карту и нажмите на союзника, чтобы телепортироваться",
                    Color(0xFF39E6DC)
                )
            }
            return
        }

        if (item == SurvivalItemType.ALTAR_POINTER) {
            if (isUnderground) {
                showNotice(
                    "Только на поверхности",
                    "Выйдите из подземелья, чтобы настроиться на алтарь эволюции",
                    Color(0xFFD08CFF)
                )
                return
            }
            val head = snakePoints.firstOrNull()
            val nearest = if (head != null) {
                world.findNearestAvailableShrine(head.x.roundToInt(), head.y.roundToInt(), completedTrialShrineIds)
            } else null
            if (nearest == null || head == null) {
                showNotice(
                    "Алтари не найдены",
                    "Поблизости не осталось непосещённых алтарей эволюции",
                    Color(0xFFFFD54F)
                )
                return
            }
            val (shrinePos, branch) = nearest
            val dist = hypot(shrinePos.x - head.x, shrinePos.y - head.y).roundToInt()
            consumeAtSlot(slotIndex, 1)
            altarPointerTarget = shrinePos
            openPanel = SurvivalPanel.NONE
            soundEngine.playDiscovery()
            showNotice(
                "Указатель алтаря активен!",
                "${branch.titleRu}: следуйте за стрелкой (~${dist} тайлов)",
                Color(0xFFD08CFF)
            )
            if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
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
                val planted = ResourceNode(id, target.x, target.y, isUnderground, ResourceNodeType.PLANTED_CROP, yieldItem, regrowthRemainingSec = 20f)
                world.dynamicNodes[id] = planted
                if (multiplayerRole == MultiplayerRole.HOST) broadcastNodeDelta(planted)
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
            return
        }

        if (item.equipStats != null) {
            equipInventorySlot(slotIndex)
        }
    }

    private fun consumeAtSlot(idx: Int, amount: Int) {
        val cur = inventory[idx]
        val rem = cur.count - amount
        inventory[idx] = if (rem > 0) cur.copy(count = rem) else InventorySlot()
    }

    fun dropSlot(slotIndex: Int) {
        if (slotIndex in inventory.indices && !inventory[slotIndex].isEmpty) {
            val sl = inventory[slotIndex]
            val item = sl.item ?: return
            val dropPos = previewBuildGridPos()
            spawnGroundDrop(item, sl.count, dropPos.x.toFloat(), dropPos.y.toFloat())
            inventory[slotIndex] = InventorySlot()
            showNotice("Выброшено на землю", "${item.titleRu} x${sl.count}", item.primaryColor)
            if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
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
            if (multiplayerRole != MultiplayerRole.SOLO) broadcastSharedStorage()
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
            if (multiplayerRole != MultiplayerRole.SOLO) broadcastSharedStorage()
            publishRenderState()
        }
    }

    fun craftRecipe(recipe: CraftRecipe) {
        if (craftHoldingSlot != null && !craftHoldingSlot!!.isEmpty) {
            showNotice("Ячейка получения занята", "Сначала заберите предмет из ячейки получения", Color(0xFFE8A838))
            return
        }
        val headPt = snakePoints.firstOrNull() ?: SnakePoint(0f, 0f)
        val nearWb = findNearestAccessibleStructure(headPt) { it == SurvivalItemType.WORKBENCH } != null
        val nearFire = findNearestAccessibleStructure(headPt) { it == SurvivalItemType.CAMPFIRE } != null
        val nearFur = findNearestAccessibleStructure(headPt) { it == SurvivalItemType.FURNACE } != null
        val nearAnv = findNearestAccessibleStructure(headPt) { it == SurvivalItemType.ANVIL } != null
        if (!SurvivalInventoryHelper.canCraft(
                recipe = recipe,
                inventory = inventory,
                nearWorkbench = nearWb,
                nearCampfire = nearFire,
                playerLevel = level,
                unlockedRecipes = unlockedRecipes,
                skillLevels = skillLevels,
                nearFurnace = nearFur,
                nearAnvil = nearAnv
            )
        ) {
            return
        }

        val builderLvl = skillLevels[SkillBranch.BUILDER] ?: 0
        val cap = currentInventoryCapacity()

        // Critical Space Guard BEFORE subtracting ingredients!
        val fitCount = SurvivalInventoryHelper.simulateCraftOutputFit(recipe, inventory, cap, builderLvl)
        if (fitCount <= 0) {
            showNotice("Недостаточно места в инвентаре", "Ресурсы не списаны. Освободите место в рюкзаке", Color(0xFFE86F52))
            soundEngine.playUiClick()
            publishRenderState()
            return
        }

        for ((item, qty) in recipe.ingredients) {
            val eff = SurvivalInventoryHelper.effectiveIngredientCount(recipe, qty, builderLvl)
            SurvivalInventoryHelper.removeItem(inventory, item, eff)
        }

        val added = SurvivalInventoryHelper.addItem(inventory, cap, recipe.output, recipe.outputCount)
        val overflow = recipe.outputCount - added
        if (overflow > 0) {
            craftHoldingSlot = InventorySlot(recipe.output, overflow)
            showNotice("Частично в ячейку получения", "Заберите x$overflow ${recipe.output.titleRu} в окне крафта", Color(0xFFFFD54F))
        } else if (added > 0 && openPanel == SurvivalPanel.NONE) {
            showNotice("Создано!", "${recipe.output.titleRu} x$added", recipe.output.primaryColor)
        }

        soundEngine.playDiscovery()
        addXp(16)
        if (recipe.output == SurvivalItemType.WORKBENCH) {
            advanceQuest("craft_workbench", 1)
        }
        if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
        publishRenderState()
    }

    fun claimCraftHoldingSlot() {
        val hold = craftHoldingSlot ?: return
        val item = hold.item ?: run {
            craftHoldingSlot = null
            return
        }
        val added = SurvivalInventoryHelper.addItem(inventory, currentInventoryCapacity(), item, hold.count)
        if (added <= 0) {
            showNotice("Недостаточно места в инвентаре", "Освободите 1 слот, чтобы забрать ${item.titleRu}", Color(0xFFE86F52))
            return
        }
        val rem = hold.count - added
        craftHoldingSlot = if (rem > 0) InventorySlot(item, rem) else null
        soundEngine.playUiClick()
        if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
        publishRenderState()
    }

    // ==================== FURNACE SMELTING ====================

    fun openNearestFurnace() {
        val head = snakePoints.firstOrNull() ?: return
        val nearFur = findNearestAccessibleStructure(head) { it == SurvivalItemType.FURNACE }
        if (nearFur != null) {
            openFurnaceById(nearFur.id)
        } else {
            showNotice("Печь далеко", "Подойдите к установленной печи", Color(0xFFE8A838))
        }
    }

    private fun openFurnaceById(furnaceId: String) {
        resetTouchInput()
        activeFurnaceId = furnaceId
        furnaceStates.getOrPut(furnaceId) { FurnaceState(id = furnaceId) }
        openPanel = SurvivalPanel.FURNACE
        soundEngine.playUiClick()
        publishRenderState()
    }

    fun depositFurnaceInput(slotIndex: Int, count: Int) {
        val fId = activeFurnaceId ?: return
        if (slotIndex !in inventory.indices) return
        val sl = inventory[slotIndex]
        val item = sl.item ?: return
        if (sl.count <= 0 || FurnaceSmeltCatalog.findSmeltRecipe(item) == null) return

        val cur = furnaceStates[fId] ?: FurnaceState(id = fId)
        if (cur.inputItem != null && cur.inputCount > 0 && cur.inputItem != item) {
            showNotice("Занято", "Сначала заберите ${cur.inputItem.titleRu} из печи", Color(0xFFE8A838))
            return
        }
        val room = item.maxStack - (if (cur.inputItem == item) cur.inputCount else 0)
        val move = count.coerceIn(1, minOf(sl.count, room))
        if (move <= 0) return

        consumeAtSlot(slotIndex, move)
        val rec = FurnaceSmeltCatalog.findSmeltRecipe(item)
        furnaceStates[fId] = cur.copy(
            inputItem = item,
            inputCount = (if (cur.inputItem == item) cur.inputCount else 0) + move,
            smeltDurationSec = rec?.smeltDurationSec ?: 3.0f
        )
        soundEngine.playUiClick()
        if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
        publishRenderState()
    }

    fun depositFurnaceFuel(slotIndex: Int, count: Int) {
        val fId = activeFurnaceId ?: return
        if (slotIndex !in inventory.indices) return
        val sl = inventory[slotIndex]
        val item = sl.item ?: return
        if (sl.count <= 0 || FurnaceSmeltCatalog.fuelBurnDurationSec(item) <= 0f) return

        val cur = furnaceStates[fId] ?: FurnaceState(id = fId)
        if (cur.fuelItem != null && cur.fuelCount > 0 && cur.fuelItem != item) {
            showNotice("Занято", "Сначала заберите ${cur.fuelItem.titleRu} из топки", Color(0xFFE8A838))
            return
        }
        val room = item.maxStack - (if (cur.fuelItem == item) cur.fuelCount else 0)
        val move = count.coerceIn(1, minOf(sl.count, room))
        if (move <= 0) return

        consumeAtSlot(slotIndex, move)
        furnaceStates[fId] = cur.copy(
            fuelItem = item,
            fuelCount = (if (cur.fuelItem == item) cur.fuelCount else 0) + move
        )
        soundEngine.playUiClick()
        if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
        publishRenderState()
    }

    fun withdrawFurnaceInput() {
        val fId = activeFurnaceId ?: return
        val cur = furnaceStates[fId] ?: return
        val item = cur.inputItem ?: return
        if (cur.inputCount <= 0) return
        val added = SurvivalInventoryHelper.addItem(inventory, currentInventoryCapacity(), item, cur.inputCount)
        if (added <= 0) {
            showNotice("Рюкзак полон", "Освободите слот для ${item.titleRu}", Color(0xFFE86F52))
            return
        }
        val rem = cur.inputCount - added
        furnaceStates[fId] = cur.copy(
            inputItem = if (rem > 0) item else null,
            inputCount = rem,
            smeltProgress = if (rem <= 0) 0f else cur.smeltProgress
        )
        soundEngine.playUiClick()
        publishRenderState()
    }

    fun withdrawFurnaceFuel() {
        val fId = activeFurnaceId ?: return
        val cur = furnaceStates[fId] ?: return
        val item = cur.fuelItem ?: return
        if (cur.fuelCount <= 0) return
        val added = SurvivalInventoryHelper.addItem(inventory, currentInventoryCapacity(), item, cur.fuelCount)
        if (added <= 0) {
            showNotice("Рюкзак полон", "Освободите слот для ${item.titleRu}", Color(0xFFE86F52))
            return
        }
        val rem = cur.fuelCount - added
        furnaceStates[fId] = cur.copy(
            fuelItem = if (rem > 0) item else null,
            fuelCount = rem
        )
        soundEngine.playUiClick()
        publishRenderState()
    }

    fun takeFurnaceOutput() {
        val fId = activeFurnaceId ?: return
        val cur = furnaceStates[fId] ?: return
        val item = cur.outputItem ?: return
        if (cur.outputCount <= 0) return
        val added = SurvivalInventoryHelper.addItem(inventory, currentInventoryCapacity(), item, cur.outputCount)
        if (added <= 0) {
            showNotice("Рюкзак полон", "Освободите слот для ${item.titleRu}", Color(0xFFE86F52))
            return
        }
        val rem = cur.outputCount - added
        furnaceStates[fId] = cur.copy(
            outputItem = if (rem > 0) item else null,
            outputCount = rem
        )
        addXp(6 * added)
        soundEngine.playDiscovery()
        if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
        publishRenderState()
    }

    private fun tickFurnaces(dt: Float) {
        if (furnaceStates.isEmpty()) return
        for ((id, st) in furnaceStates.entries.toList()) {
            val recipe = FurnaceSmeltCatalog.findSmeltRecipe(st.inputItem)
            val canOutputFit = recipe != null && (
                (st.outputItem == null || st.outputCount <= 0) ||
                    (st.outputItem == recipe.output && st.outputCount + recipe.outputCount <= recipe.output.maxStack)
                )
            val canSmelt = recipe != null && st.inputCount >= recipe.inputCount && canOutputFit

            var burnRem = st.burnRemainingSec
            var burnTotal = st.burnTotalSec
            var fuelItem = st.fuelItem
            var fuelCount = st.fuelCount
            var inputItem = st.inputItem
            var inputCount = st.inputCount
            var outputItem = st.outputItem
            var outputCount = st.outputCount
            var prog = st.smeltProgress
            val dur = recipe?.smeltDurationSec ?: st.smeltDurationSec

            if (canSmelt && burnRem <= 0f && fuelItem != null && fuelCount > 0) {
                val fuelDur = FurnaceSmeltCatalog.fuelBurnDurationSec(fuelItem)
                if (fuelDur > 0f) {
                    fuelCount -= 1
                    if (fuelCount <= 0) fuelItem = null
                    burnRem = fuelDur
                    burnTotal = fuelDur
                }
            }

            if (burnRem > 0f) {
                burnRem = (burnRem - dt).coerceAtLeast(0f)
                if (canSmelt && recipe != null) {
                    prog += dt / dur
                    while (prog >= 1f &&
                        inputCount >= recipe.inputCount &&
                        ((outputItem == null || outputCount <= 0) ||
                            (outputItem == recipe.output && outputCount + recipe.outputCount <= recipe.output.maxStack))
                    ) {
                        prog -= 1f
                        inputCount -= recipe.inputCount
                        if (inputCount <= 0) inputItem = null
                        outputItem = recipe.output
                        outputCount += recipe.outputCount
                    }
                } else {
                    prog = 0f
                }
            } else {
                prog = (prog - dt * 0.5f).coerceAtLeast(0f)
            }

            val updated = st.copy(
                inputItem = inputItem,
                inputCount = inputCount,
                fuelItem = fuelItem,
                fuelCount = fuelCount,
                outputItem = outputItem,
                outputCount = outputCount,
                burnRemainingSec = burnRem,
                burnTotalSec = burnTotal,
                smeltProgress = prog.coerceIn(0f, 1f),
                smeltDurationSec = dur
            )
            furnaceStates[id] = updated
        }
    }

    // ==================== BUILDING & SKILLS & MERCHANT ====================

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
        if (!canPlaceAt(target, item)) return
        if (!SurvivalInventoryHelper.removeItem(inventory, item, 1)) {
            buildModeItem = null
            publishRenderState()
            return
        }
        val dId = activeDungeon?.id
        val key = if (isUnderground && dId != null) "$dId:${target.x}:${target.y}" else world.keyAt(isUnderground, target.x, target.y)
        val struct = PlacedStructure(key, target.x, target.y, isUnderground, item, buildRotation)
        world.putStructure(struct)
        if (item.isFloorTile) {
            val floorDyn = world.dynamicNodes[key]
            if (floorDyn != null && floorDyn.type != ResourceNodeType.METEORITE && floorDyn.type.chestTier == null) {
                world.dynamicNodes.remove(key)
            }
        }
        if (multiplayerRole == MultiplayerRole.HOST) {
            broadcastStructDelta(struct, removedKey = null)
        } else if (multiplayerRole == MultiplayerRole.CLIENT) {
            sendFromClientMsg(JSONObject().apply {
                put("type", "PLACE_STRUCT")
                put("struct", MultiplayerCodec.encodeStructure(struct))
            })
        }

        spawnBurst(target.x.toFloat(), target.y.toFloat(), item.primaryColor, 10)
        soundEngine.playUiClick()
        val builderXp = 12 + (skillLevels[SkillBranch.BUILDER] ?: 0) * 4
        addXp(builderXp)
        advanceQuest("build_walls", 1)

        if ((world.structures.size + world.floorStructures.size) >= 8) {
            onSpecialSkinUnlocked?.invoke("architect_gold")
        }

        if (SurvivalInventoryHelper.countItem(inventory, item) <= 0) {
            buildModeItem = null
        }
        if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
        publishRenderState()
    }

    fun dismantleStructureInFront() {
        val target = previewBuildGridPos()
        val dId = activeDungeon?.id
        val key = if (isUnderground && dId != null) "$dId:${target.x}:${target.y}" else world.keyAt(isUnderground, target.x, target.y)
        val existing = world.structures.remove(key)?.also {
            world.doorOpenStates.remove(key)
        } ?: world.floorStructures.remove(key) ?: return

        furnaceStates.remove(key)?.let { fs ->
            fs.inputItem?.takeIf { fs.inputCount > 0 }?.let { spawnGroundDrop(it, fs.inputCount, target.x.toFloat(), target.y.toFloat()) }
            fs.fuelItem?.takeIf { fs.fuelCount > 0 }?.let { spawnGroundDrop(it, fs.fuelCount, target.x.toFloat(), target.y.toFloat()) }
            fs.outputItem?.takeIf { fs.outputCount > 0 }?.let { spawnGroundDrop(it, fs.outputCount, target.x.toFloat(), target.y.toFloat()) }
            if (activeFurnaceId == key) {
                activeFurnaceId = null
                if (openPanel == SurvivalPanel.FURNACE) openPanel = SurvivalPanel.NONE
            }
        }

        // If dismantling a storage chest shrinks baseStorage capacity, safely eject overflow onto ground
        val newStorageCap = storageCapacity()
        if (baseStorage.size > newStorageCap) {
            for (i in newStorageCap until baseStorage.size) {
                val sl = baseStorage[i]
                if (!sl.isEmpty && sl.item != null) {
                    spawnGroundDrop(sl.item, sl.count, target.x.toFloat(), target.y.toFloat())
                }
            }
            SurvivalInventoryHelper.normalizeSlots(baseStorage, newStorageCap)
        }

        if (multiplayerRole == MultiplayerRole.HOST) {
            broadcastStructDelta(null, removedKey = key)
        } else if (multiplayerRole == MultiplayerRole.CLIENT) {
            sendFromClientMsg(JSONObject().apply {
                put("type", "DISMANTLE_STRUCT")
                put("key", key)
            })
        }
        giveItemWithFeedback(existing.type, 1, target.x.toFloat(), target.y.toFloat())
        soundEngine.playUiClick()
        if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
        publishRenderState()
    }

    fun upgradeSkill(branch: SkillBranch) {
        // Evolution upgrades are strictly location-gated in Survival Update 7.0; UI buttons disabled.
        val hint = com.example.survival.model.EvolutionBranch.entries
            .firstOrNull { it.legacySkillBranch == branch }?.locationHintRu
            ?: "Найдите алтари и места силы в мире!"
        showNotice("Нужно место силы", hint, branch.color)
        publishRenderState()
    }

    private fun interactWithEvolutionShrine(node: ResourceNode) {
        if (altarPointerTarget?.let { hypot((it.x - node.gx).toFloat(), (it.y - node.gy).toFloat()) <= 3f } == true) {
            altarPointerTarget = null
        }
        if (node.id in completedTrialShrineIds) {
            showNotice("Святилище пробуждено", "Вы уже получили дар этого места силы", Color(0xFFA66BFF))
            publishRenderState()
            return
        }
        val branch = node.evolutionBranch ?: EvolutionBranch.PHYSICAL
        val abilities = EvolutionTreeCatalog.byBranch(branch)
        val candidate = abilities.firstOrNull { evoLvl(it.id) < it.maxLevel }
        if (candidate == null) {
            completedTrialShrineIds.add(node.id)
            coins += 45
            addXp(80)
            hp = maxHpValue()
            showNotice("Благословение мастера!", "${branch.titleRu} полностью изучено (+45 монет)", branch.color)
            soundEngine.playPuzzleSolved()
            if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
            publishRenderState()
            return
        }

        // Toggle / begin world trial for this shrine
        val existing = activeTrialPrompt
        if (existing != null && existing.shrineId == node.id) {
            showNotice(existing.shrineTitleRu, "${existing.trialDescriptionRu} (${existing.currentProgress}/${existing.requiredProgress})", branch.color)
            publishRenderState()
            return
        }

        val h = abs(node.gx * 31 + node.gy * 17)
        val useShards = (branch == EvolutionBranch.MAGIC || branch == EvolutionBranch.EXPLORATION) || (h % 2 == 1)
        val shrineTitle = when (branch) {
            EvolutionBranch.PHYSICAL -> "Бастион силы"
            EvolutionBranch.BODY -> "Алтарь змея"
            EvolutionBranch.MAGIC -> "Магический источник"
            EvolutionBranch.EXPLORATION -> "Забытая обсерватория"
        }

        val prompt = if (useShards) {
            // Spawn 3 resonant essence shards strictly on walkable floor tiles around the shrine
            val candidates = listOf(-2 to -2, 2 to -2, 0 to 2, -2 to 0, 2 to 0, 0 to -2, -1 to 2, 1 to 2)
            var spawned = 0
            for ((ox, oy) in candidates) {
                if (spawned >= 3) break
                val sx = node.gx + ox
                val sy = node.gy + oy
                if (!world.isMovementBlocked(sx, sy, isUnderground, activeDungeon) &&
                    world.hasLineOfSight(node.gx.toFloat(), node.gy.toFloat(), sx.toFloat(), sy.toFloat(), isUnderground, activeDungeon)
                ) {
                    spawnGroundDrop(SurvivalItemType.ENERGY_SHARD, 1, sx.toFloat(), sy.toFloat())
                    spawned++
                }
            }
            if (spawned == 0) {
                repeat(3) { spawnGroundDrop(SurvivalItemType.ENERGY_SHARD, 1, node.gx.toFloat(), node.gy.toFloat()) }
            }
            EvolutionTrialPrompt(
                shrineId = node.id,
                branch = branch,
                shrineTitleRu = shrineTitle,
                trialDescriptionRu = "Соберите 3 резонансных осколка вокруг алтаря",
                candidateAbility = candidate,
                currentLevel = evoLvl(candidate.id),
                trialType = "collect_shards",
                requiredProgress = 3,
                currentProgress = 0,
                completed = false
            )
        } else {
            val reqCoils = if (candidate.tier >= 3) 2 else 1
            EvolutionTrialPrompt(
                shrineId = node.id,
                branch = branch,
                shrineTitleRu = shrineTitle,
                trialDescriptionRu = if (reqCoils == 1) {
                    "Окружите ${shrineTitle.lowercase()} замкнутым витком змеи"
                } else {
                    "Дважды окружите ${shrineTitle.lowercase()} замкнутым контуром"
                },
                candidateAbility = candidate,
                currentLevel = evoLvl(candidate.id),
                trialType = "coil_altar",
                requiredProgress = reqCoils,
                currentProgress = 0,
                completed = false
            )
        }

        activeTrialPrompt = prompt
        activeTrialShrinePos = GridPos(node.gx, node.gy)
        soundEngine.playDiscovery()
        showNotice("Испытание: $shrineTitle", prompt.trialDescriptionRu, branch.color)
        publishRenderState()
    }

    private fun advanceActiveTrial(delta: Int) {
        val tr = activeTrialPrompt ?: return
        if (tr.completed) return
        val next = (tr.currentProgress + delta).coerceAtMost(tr.requiredProgress)
        if (next >= tr.requiredProgress) {
            completedTrialShrineIds.add(tr.shrineId)
            val prevLvl = evoLvl(tr.candidateAbility.id)
            val newLvl = (prevLvl + 1).coerceAtMost(tr.candidateAbility.maxLevel)
            evolutionLevels[tr.candidateAbility.id] = newLvl
            syncLegacySkillLevelsFromEvolution()
            SurvivalInventoryHelper.normalizeSlots(inventory, currentInventoryCapacity())
            if (tr.candidateAbility.id == "phys_vitality") {
                hp = (hp + 20f).coerceAtMost(maxHpValue())
            }
            activeTrialPrompt = null
            activeTrialShrinePos = null
            val h = snakePoints.firstOrNull()
            if (h != null) spawnBurst(h.x, h.y, tr.branch.color, 20)
            soundEngine.playPuzzleSolved()
            showNotice(
                "Эволюция: ${tr.candidateAbility.titleRu} ур. $newLvl",
                tr.candidateAbility.descriptionRu,
                tr.branch.color
            )
            if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
            publishRenderState()
        } else {
            activeTrialPrompt = tr.copy(currentProgress = next)
            soundEngine.playPuzzleStep()
            publishRenderState()
        }
    }

    fun dismissTrialPrompt() {
        activeTrialPrompt = null
        activeTrialShrinePos = null
        publishRenderState()
    }

    fun addMapPin(gx: Int, gy: Int, titleRu: String = "Метка", colorArgb: Int = 0xFFFFD54F.toInt()) {
        val clean = titleRu.trim().take(24).ifEmpty { "Метка" }
        val existingIdx = world.mapPins.indexOfFirst { it.gx == gx && it.gy == gy && it.isUnderground == isUnderground }
        if (existingIdx >= 0) {
            world.mapPins.removeAt(existingIdx)
        } else {
            if (world.mapPins.size >= 40) world.mapPins.removeAt(0)
            world.mapPins.add(
                MapPin(
                    id = "pin_${System.nanoTime()}",
                    gx = gx,
                    gy = gy,
                    isUnderground = isUnderground,
                    titleRu = clean,
                    colorArgb = colorArgb
                )
            )
        }
        soundEngine.playUiClick()
        refreshInteractiveMapSnapshotNow()
        if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
        publishRenderState()
    }

    fun removeMapPin(pinId: String) {
        if (world.mapPins.removeAll { it.id == pinId }) {
            soundEngine.playUiClick()
            refreshInteractiveMapSnapshotNow()
            if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
            publishRenderState()
        }
    }

    private fun evoLvl(id: String): Int = evolutionLevels[id] ?: 0

    private fun syncLegacySkillLevelsFromEvolution() {
        skillLevels.clear()
        EvolutionBranch.entries.forEach { b ->
            val sum = EvolutionTreeCatalog.byBranch(b).sumOf { evoLvl(it.id) }
            if (sum > 0) skillLevels[b.legacySkillBranch] = sum
        }
    }

    fun executeTrade(offer: MerchantOffer) {
        if (offer.sellSourceItem != null) {
            if (SurvivalInventoryHelper.removeItem(inventory, offer.sellSourceItem, offer.sellSourceCount)) {
                coins += offer.sellCoinsReward
                soundEngine.playDiscovery()
                showNotice("Продано!", "+${offer.sellCoinsReward} монет", Color(0xFFFFD54F))
            }
        } else {
            val fit = SurvivalInventoryHelper.calculateFitCount(inventory, currentInventoryCapacity(), offer.rewardItem, offer.rewardCount)
            if (fit <= 0) {
                showNotice("Недостаточно места в инвентаре", "Освободите слот перед покупкой", Color(0xFFE86F52))
                return
            }
            if (coins >= offer.costCoins) {
                coins -= offer.costCoins
                giveItemWithFeedback(offer.rewardItem, offer.rewardCount)
                soundEngine.playDiscovery()
                showNotice("Куплено!", offer.rewardItem.titleRu, offer.rewardItem.primaryColor)
            }
        }
        if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
        publishRenderState()
    }

    // ==================== CLOUD ONLINE + LAN WIFI MULTIPLAYER & TRADING ====================

    fun setMultiplayerMode(mode: MultiplayerMode) {
        _lobbyState.update { it.copy(mode = mode, errorText = null) }
    }

    fun syncFirebaseAuthUser(user: FirebaseUser?) {
        val currentName = _lobbyState.value.playerName
        val suggestedName = if (user != null && currentName == "Игрок") {
            user.displayName?.trim()?.take(18)?.ifEmpty { null } ?: currentName
        } else {
            currentName
        }

        _lobbyState.update {
            it.copy(
                isSignedIn = user != null,
                signedInEmail = user?.email ?: user?.displayName,
                signedInUid = user?.uid,
                playerName = suggestedName,
                errorText = null
            )
        }

        onlinePublicServersJob?.cancel()
        onlinePublicServersJob = null

        val transport = firestoreTransport
        if (user == null || transport == null) {
            _lobbyState.update { it.copy(onlineServers = emptyList()) }
            if (isOnlineSession) {
                stopMultiplayerSession(disconnectClients = false, keepProfile = true)
            }
            return
        }

        onlinePublicServersJob = viewModelScope.launch {
            try {
                transport.observePublicRooms().collect { servers ->
                    _lobbyState.update { it.copy(onlineServers = servers) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val fsEx = (e as? FirebaseFirestoreException) ?: (e.cause as? FirebaseFirestoreException)
                handleFirestoreError(fsEx ?: e, OperationType.LIST, "online_rooms")
                _lobbyState.update {
                    it.copy(errorText = (fsEx ?: e).localizedMessage ?: "Не удалось загрузить онлайн-серверы")
                }
            }
        }
    }

    fun startLanDiscovery() {
        _lobbyState.update { it.copy(isScanning = true, errorText = null) }
        lanTransport.startDiscovery { rooms ->
            _lobbyState.update { it.copy(discoveredRooms = rooms) }
        }
    }

    fun stopLanDiscovery() {
        lanTransport.stopDiscovery()
        _lobbyState.update { it.copy(isScanning = false) }
    }

    private fun effectiveMpName(raw: String = _lobbyState.value.playerName): String =
        raw.trim().take(18).ifBlank { "Игрок" }

    fun updateMultiplayerProfile(name: String, colorArgb: Int) {
        val cleanName = name.replace("\n", "").take(18)
        val persistedName = effectiveMpName(cleanName)
        _lobbyState.update {
            it.copy(
                playerName = cleanName,
                selectedColorArgb = colorArgb
            )
        }
        // Keep persistent profile name/color
        if (_hasSave.value && multiplayerRole == MultiplayerRole.SOLO) {
            viewModelScope.launch {
                val slots = survivalRepo.listSlots()
                val targetId = activeSlotId ?: slots.firstOrNull()?.slotId ?: return@launch
                val cur = survivalRepo.loadSlot(targetId) ?: return@launch
                val targetName = slots.firstOrNull { it.slotId == targetId }?.slotName ?: activeSlotName
                survivalRepo.saveToSlot(targetId, targetName, cur.copy(mpName = persistedName, mpColorArgb = colorArgb))
            }
        }
    }

    fun createHostRoom(
        useExistingSave: Boolean,
        slotId: Int? = null,
        customSlotName: String = "",
        customSeedInput: String = ""
    ) {
        stopMultiplayerSession(disconnectClients = true, keepProfile = true)
        viewModelScope.launch {
            val profile = _lobbyState.value
            val slots = survivalRepo.listSlots()
            val targetSlot = when {
                slotId != null -> slots.firstOrNull { it.slotId == slotId }
                useExistingSave -> slots.firstOrNull()
                else -> null
            }
            val loaded = if (targetSlot != null) survivalRepo.loadSlot(targetSlot.slotId) else null
            if (loaded != null && targetSlot != null) {
                activeSlotId = targetSlot.slotId
                activeSlotName = targetSlot.slotName
                applySaveData(loaded)
            } else {
                activeSlotId = null
                val newName = customSlotName.trim().take(24).ifEmpty { "Сетевой мир #${slots.size + 1}" }
                val parsedSeed = SurvivalSeedHelper.parseSeedInput(customSeedInput)
                initFreshSurvivalWorld(customSeed = parsedSeed, slotName = newName)
            }
            _lobbyState.update {
                it.copy(playerName = profile.playerName, selectedColorArgb = profile.selectedColorArgb)
            }

            mpRoomId = "room_${System.nanoTime().toString().takeLast(6)}"
            multiplayerRole = MultiplayerRole.HOST
            isOnlineSession = false
            remotePlayersMap.clear()
            remoteInterpolator.clear()
            peerIdToPlayerId.clear()
            playerIdToPeerId.clear()
            playerIdToUid.clear()
            uidToPlayerId.clear()

            val res = lanTransport.startHost(
                preferredPort = LanProtocol.DEFAULT_TCP_PORT,
                enableBeacon = true,
                listener = hostListener
            )
            val boundPort = res.getOrNull()
            if (boundPort == null) {
                multiplayerRole = MultiplayerRole.SOLO
                _lobbyState.update { it.copy(errorText = "Не удалось открыть порт локальной сети") }
                return@launch
            }
            mpHostPort = boundPort
            val wifiIp = lanTransport.getLocalWifiIpAddress()
            _lobbyState.update {
                it.copy(
                    role = MultiplayerRole.HOST,
                    isRoomOpen = true,
                    isOnlineSession = false,
                    isScanning = false,
                    isConnecting = false,
                    hostIpDisplay = wifiIp,
                    hostPort = boundPort,
                    statusText = "Комната открыта ($wifiIp:$boundPort)",
                    errorText = null
                )
            }
            refreshLobbyRoster()
        }
    }

    fun createOnlineHostServer(
        slotId: Int?,
        newSlotName: String,
        seedInput: String,
        roomName: String,
        publicRoom: Boolean
    ) {
        val transport = firestoreTransport
        val profile = _lobbyState.value
        val myUid = profile.signedInUid
        if (transport == null || myUid.isNullOrBlank()) {
            _lobbyState.update { it.copy(errorText = "Войдите через Google, чтобы создать онлайн-сервер") }
            return
        }

        stopMultiplayerSession(disconnectClients = true, keepProfile = true)
        viewModelScope.launch {
            _lobbyState.update { it.copy(isConnecting = true, errorText = null, statusText = "Запуск онлайн-сервера...") }

            val slots = survivalRepo.listSlots()
            val chosenSlot = slotId?.let { id -> slots.firstOrNull { it.slotId == id } }
            val loaded = if (chosenSlot != null) survivalRepo.loadSlot(chosenSlot.slotId) else null
            if (loaded != null && chosenSlot != null) {
                activeSlotId = chosenSlot.slotId
                activeSlotName = chosenSlot.slotName
                applySaveData(loaded)
            } else {
                activeSlotId = null
                val cleanName = newSlotName.trim().take(24).ifEmpty { "Онлайн мир #${slots.size + 1}" }
                val parsedSeed = SurvivalSeedHelper.parseSeedInput(seedInput)
                initFreshSurvivalWorld(customSeed = parsedSeed, slotName = cleanName)
            }

            _lobbyState.update {
                it.copy(playerName = profile.playerName, selectedColorArgb = profile.selectedColorArgb)
            }

            multiplayerRole = MultiplayerRole.HOST
            isOnlineSession = true
            onlineRoomHostUid = myUid
            remotePlayersMap.clear()
            remoteInterpolator.clear()
            peerIdToPlayerId.clear()
            playerIdToPeerId.clear()
            playerIdToUid.clear()
            uidToPlayerId.clear()

            val generatedCode = transport.generateRoomCode()
            val effName = effectiveMpName(profile.playerName)
            val cleanRoomName = roomName.trim().take(36).ifEmpty { "Сервер $effName" }
            val welcomeSnapshot = buildHostWelcomeJson(
                assignedName = effName,
                assignedColor = profile.selectedColorArgb
            ).toString()
            val rosterJson = buildRosterJsonString()

            val createRes = transport.createOnlineRoom(
                roomCode = generatedCode,
                roomName = cleanRoomName,
                hostName = effName,
                seed = world.seed,
                publicRoom = publicRoom,
                rosterJson = rosterJson,
                worldSnapshotJson = welcomeSnapshot
            )

            createRes.fold(
                onSuccess = { finalCode ->
                    mpRoomId = finalCode
                    transport.upsertLocalPlayerState(finalCode, buildLocalRemotePlayerSnapshot())
                    attachOnlineListeners(finalCode, isHost = true)
                    _lobbyState.update {
                        it.copy(
                            role = MultiplayerRole.HOST,
                            isRoomOpen = true,
                            isOnlineSession = true,
                            isConnecting = false,
                            isScanning = false,
                            onlineRoomCode = finalCode,
                            onlineRoomName = cleanRoomName,
                            onlinePublicRoom = publicRoom,
                            statusText = "Сервер открыт • Код: $finalCode",
                            errorText = null
                        )
                    }
                    refreshLobbyRoster()
                },
                onFailure = { err ->
                    multiplayerRole = MultiplayerRole.SOLO
                    isOnlineSession = false
                    onlineRoomHostUid = ""
                    _lobbyState.update {
                        it.copy(
                            role = MultiplayerRole.SOLO,
                            isRoomOpen = false,
                            isOnlineSession = false,
                            isConnecting = false,
                            errorText = err.localizedMessage ?: "Не удалось создать онлайн-сервер"
                        )
                    }
                }
            )
        }
    }

    fun joinOnlineServerByCode(roomCode: String, onJoinedWorld: () -> Unit) {
        val transport = firestoreTransport
        val myUid = _lobbyState.value.signedInUid
        if (transport == null || myUid.isNullOrBlank()) {
            _lobbyState.update { it.copy(errorText = "Войдите через Google, чтобы подключиться к серверу") }
            return
        }
        val cleanCode = roomCode.trim().uppercase()
        if (cleanCode.length < 4) {
            _lobbyState.update { it.copy(errorText = "Введите код комнаты сервера") }
            return
        }

        stopMultiplayerSession(disconnectClients = true, keepProfile = true)
        multiplayerRole = MultiplayerRole.CLIENT
        isOnlineSession = true
        remotePlayersMap.clear()
        remoteInterpolator.clear()
        peerIdToPlayerId.clear()
        playerIdToPeerId.clear()
        playerIdToUid.clear()
        uidToPlayerId.clear()

        _lobbyState.update {
            it.copy(
                role = MultiplayerRole.CLIENT,
                isConnecting = true,
                isRoomOpen = false,
                isOnlineSession = true,
                onlineRoomCode = cleanCode,
                statusText = "Подключение к серверу $cleanCode...",
                errorText = null
            )
        }

        viewModelScope.launch {
            val joinRes = transport.joinOnlineRoomByCode(cleanCode)
            joinRes.fold(
                onSuccess = { room ->
                    val resolvedCode = room.roomCode.ifBlank { room.docId }
                    mpRoomId = resolvedCode
                    onlineRoomHostUid = room.hostUid

                    val profile = _lobbyState.value
                    val snapshotObj = runCatching { JSONObject(room.worldSnapshotJson) }
                        .getOrElse { JSONObject().put("seed", room.seed) }
                    snapshotObj.put("assignedName", effectiveMpName(profile.playerName))
                    snapshotObj.put("assignedColor", profile.selectedColorArgb)

                    applyHostWelcomeSnapshot(snapshotObj, isOnlineClient = true)
                    transport.upsertLocalPlayerState(resolvedCode, buildLocalRemotePlayerSnapshot())
                    attachOnlineListeners(resolvedCode, isHost = false)

                    _lobbyState.update {
                        it.copy(
                            isConnecting = false,
                            isRoomOpen = true,
                            isOnlineSession = true,
                            onlineRoomCode = resolvedCode,
                            onlineRoomName = room.roomName.ifBlank { "Сервер ${room.hostName}" },
                            statusText = "Подключено: ${room.roomName.ifBlank { resolvedCode }}",
                            errorText = null
                        )
                    }
                    refreshLobbyRoster()
                    onJoinedWorld()
                },
                onFailure = { err ->
                    multiplayerRole = MultiplayerRole.SOLO
                    isOnlineSession = false
                    mpRoomId = ""
                    onlineRoomHostUid = ""
                    _lobbyState.update {
                        it.copy(
                            role = MultiplayerRole.SOLO,
                            isConnecting = false,
                            isRoomOpen = false,
                            isOnlineSession = false,
                            onlineRoomCode = "",
                            errorText = err.localizedMessage ?: "Не удалось подключиться к серверу $cleanCode"
                        )
                    }
                }
            )
        }
    }

    private fun attachOnlineListeners(roomCode: String, isHost: Boolean) {
        val transport = firestoreTransport ?: return
        val myUid = _lobbyState.value.signedInUid ?: return
        transport.attachRoomListeners(
            roomCode = roomCode,
            skipInitialEvents = true,
            onRoomUpdated = { room ->
                viewModelScope.launch {
                    if (!room.active && !isHost && multiplayerRole == MultiplayerRole.CLIENT && isOnlineSession) {
                        mpConnectionWarning = "Хост закрыл онлайн-сервер"
                        showNotice("Сервер закрыт", "Хост завершил игровую сессию", Color(0xFFE86F52))
                        _lobbyState.update {
                            it.copy(isConnecting = false, errorText = "Хост закрыл сервер", statusText = "Сервер закрыт")
                        }
                        if (activeTrade != null) {
                            activeTrade = null
                            if (openPanel == SurvivalPanel.TRADE) openPanel = SurvivalPanel.NONE
                        }
                        publishRenderState()
                    }
                }
            },
            onPlayersUpdated = { playerDocs ->
                viewModelScope.launch {
                    val seenPlayerIds = HashSet<String>()
                    val prevRemoteIds = remotePlayersMap.keys.toSet()
                    for (doc in playerDocs) {
                        val docUid = doc.uid.ifBlank { doc.docId }
                        if (docUid.isBlank() || docUid == myUid) continue
                        val parsed = runCatching {
                            if (doc.payloadJson.isNotBlank() && doc.payloadJson != "{}") {
                                MultiplayerCodec.decodePlayerState(JSONObject(doc.payloadJson))
                            } else null
                        }.getOrNull() ?: RemotePlayerState(
                            playerId = doc.playerId.ifBlank { docUid },
                            name = doc.name.ifBlank { "Игрок" },
                            colorArgb = doc.colorArgb.toInt(),
                            snakePoints = listOf(SnakePoint(1.5f, 1.5f))
                        )
                        if (parsed.playerId.isNotBlank()) {
                            seenPlayerIds.add(parsed.playerId)
                            val wasNew = parsed.playerId !in prevRemoteIds
                            remotePlayersMap[parsed.playerId] = parsed
                            remoteInterpolator.pushSnapshot(parsed)
                            playerIdToUid[parsed.playerId] = docUid
                            uidToPlayerId[docUid] = parsed.playerId
                            if (wasNew && _renderState.value.isActive) {
                                showNotice("Игрок присоединился", "${parsed.name} вошёл в мир", Color(parsed.colorArgb))
                            }
                        }
                    }

                    val departedIds = remotePlayersMap.keys.filter { it !in seenPlayerIds }
                    departedIds.forEach { depId ->
                        val left = remotePlayersMap.remove(depId)
                        remoteInterpolator.markDeparting(depId)
                        val depUid = playerIdToUid.remove(depId)
                        if (depUid != null) uidToPlayerId.remove(depUid)
                        if (activeTrade?.partnerId == depId) {
                            activeTrade = null
                            if (openPanel == SurvivalPanel.TRADE) openPanel = SurvivalPanel.NONE
                            showNotice("Игрок вышел", "${left?.name ?: "Участник"} покинул обмен", Color(0xFFE8A838))
                        } else if (left != null && _renderState.value.isActive) {
                            showNotice("Игрок вышел", "${left.name} покинул сервер", Color(0xFFE8A838))
                        }
                    }

                    refreshLobbyRoster()
                    if (isHost && departedIds.isNotEmpty()) {
                        transport.updateHostRoomSnapshot(roomCode, buildRosterJsonString())
                    }
                    if (_renderState.value.isActive) {
                        publishRenderState()
                    }
                }
            },
            onEventReceived = { ev ->
                viewModelScope.launch {
                    if (ev.senderUid == myUid) return@launch
                    if (ev.targetUid.isNotEmpty() && ev.targetUid != myUid) return@launch
                    val payload = runCatching { JSONObject(ev.payloadJson) }.getOrNull() ?: return@launch
                    val evType = payload.optString("type").ifBlank { ev.eventType }
                    if (!payload.has("type") && evType.isNotBlank()) {
                        payload.put("type", evType)
                    }
                    if (isHost) {
                        when (evType) {
                            "TRADE_INVITE", "TRADE_DECLINE", "TRADE_ACCEPT", "TRADE_UPDATE", "TRADE_CONFIRM", "TRADE_CANCEL", "TRADE_COMPLETE" -> {
                                handleTradeMessage(payload)
                            }
                            else -> handleHostReceivedMessage(ev.senderUid, payload)
                        }
                    } else {
                        val orig = payload.optString("orig", "")
                        if (orig.isNotEmpty() && orig == myUid) return@launch
                        handleClientReceivedMessage(payload)
                    }
                }
            },
            onError = { errMsg ->
                viewModelScope.launch {
                    mpConnectionWarning = errMsg
                    _lobbyState.update { it.copy(errorText = errMsg) }
                    if (_renderState.value.isActive) publishRenderState()
                }
            }
        )
    }

    private fun buildHostWelcomeJson(assignedName: String, assignedColor: Int): JSONObject =
        JSONObject().apply {
            put("type", "WELCOME")
            put("assignedName", assignedName)
            put("assignedColor", assignedColor)
            put("seed", world.seed)
            put("genVer", world.worldGenVersion)
            put("tod", timeOfDaySec.toDouble())
            put("weather", weather.name)

            val structArr = JSONArray()
            world.exportAllPlacedStructures().forEach { structArr.put(MultiplayerCodec.encodeStructure(it)) }
            put("structures", structArr)

            val nodeArr = JSONArray()
            world.nodeOverrides.values.forEach { nodeArr.put(MultiplayerCodec.encodeNode(it)) }
            put("nodes", nodeArr)

            val dynArr = JSONArray()
            world.dynamicNodes.values.forEach { dynArr.put(MultiplayerCodec.encodeNode(it)) }
            put("dynamicNodes", dynArr)

            val dunArr = JSONArray()
            world.exportDungeonSummaries().forEach { dunArr.put(MultiplayerCodec.encodeDungeonSummary(it)) }
            put("dungeons", dunArr)

            val creatureArr = JSONArray()
            world.creatures.forEach { creatureArr.put(MultiplayerCodec.encodeCreature(it.data)) }
            put("creatures", creatureArr)

            val dropsArr = JSONArray()
            worldDrops.forEach { dropsArr.put(MultiplayerCodec.encodeWorldDrop(it)) }
            put("drops", dropsArr)

            put("storage", MultiplayerCodec.encodeSlots(baseStorage))
        }

    private fun buildRosterJsonString(): String {
        val arr = JSONArray()
        val prof = _lobbyState.value
        val effName = effectiveMpName(prof.playerName)
        arr.put(JSONObject().apply {
            put("id", prof.playerId)
            put("name", effName)
            put("col", prof.selectedColorArgb)
            put("host", multiplayerRole == MultiplayerRole.HOST)
        })
        remotePlayersMap.values.forEach { rp ->
            arr.put(JSONObject().apply {
                put("id", rp.playerId)
                put("name", rp.name)
                put("col", rp.colorArgb)
                put("host", false)
            })
        }
        return arr.toString()
    }

    fun enterHostedWorld() {
        if (multiplayerRole != MultiplayerRole.HOST) return
        prepareRuntimeStart()
        publishRenderState()
        startLoop()
        startMpSyncLoop()
    }

    fun joinLanRoom(hostIp: String, port: Int = LanProtocol.DEFAULT_TCP_PORT, onJoinedWorld: () -> Unit) {
        val cleanIp = hostIp.trim().ifEmpty { "127.0.0.1" }
        stopMultiplayerSession(disconnectClients = true, keepProfile = true)
        mpHostIp = cleanIp
        mpHostPort = port
        multiplayerRole = MultiplayerRole.CLIENT
        isOnlineSession = false
        remotePlayersMap.clear()
        remoteInterpolator.clear()
        peerIdToPlayerId.clear()
        playerIdToPeerId.clear()
        playerIdToUid.clear()
        uidToPlayerId.clear()

        _lobbyState.update {
            it.copy(
                role = MultiplayerRole.CLIENT,
                isConnecting = true,
                isRoomOpen = false,
                isOnlineSession = false,
                hostIpDisplay = cleanIp,
                hostPort = port,
                statusText = "Подключение к $cleanIp:$port...",
                errorText = null
            )
        }

        lanTransport.connectToHost(
            hostIp = cleanIp,
            port = port,
            listener = createClientListener(onJoinedWorld)
        )
    }

    fun leaveMultiplayerLobby() {
        stopMultiplayerSession(disconnectClients = true, keepProfile = true)
    }

    private fun stopMultiplayerSession(disconnectClients: Boolean, keepProfile: Boolean) {
        reconnectJob?.cancel()
        reconnectJob = null
        mpSyncJob?.cancel()
        mpSyncJob = null

        val wasOnline = isOnlineSession
        val wasHost = multiplayerRole == MultiplayerRole.HOST
        val leavingRoomCode = mpRoomId

        firestoreTransport?.detachRoomListeners()
        if (wasOnline && leavingRoomCode.isNotBlank() && disconnectClients) {
            CoroutineScope(SupervisorJob() + Dispatchers.IO + NonCancellable).launch {
                if (wasHost) {
                    firestoreTransport?.closeHostRoom(leavingRoomCode)
                } else {
                    firestoreTransport?.leaveOnlineRoom(leavingRoomCode)
                }
            }
        }

        lanTransport.stopAll(sendHostClosing = disconnectClients)
        remotePlayersMap.clear()
        remoteInterpolator.clear()
        peerIdToPlayerId.clear()
        playerIdToPeerId.clear()
        playerIdToUid.clear()
        uidToPlayerId.clear()
        incomingTrade = null
        activeTrade = null
        mpConnectionWarning = null
        multiplayerRole = MultiplayerRole.SOLO
        isOnlineSession = false
        mpRoomId = ""
        onlineRoomHostUid = ""

        _lobbyState.update { cur ->
            MultiplayerLobbyState(
                mode = cur.mode,
                role = MultiplayerRole.SOLO,
                playerId = cur.playerId,
                playerName = if (keepProfile) cur.playerName else "Игрок",
                selectedColorArgb = if (keepProfile) cur.selectedColorArgb else LanProtocol.PRESET_PLAYER_COLORS.first(),
                onlineServers = cur.onlineServers,
                isSignedIn = cur.isSignedIn,
                signedInEmail = cur.signedInEmail,
                signedInUid = cur.signedInUid
            )
        }
    }

    private fun startMpSyncLoop() {
        mpSyncJob?.cancel()
        mpSyncJob = viewModelScope.launch {
            var lastCloudUploadMs = 0L
            var lastCloudHeadX = Float.NaN
            var lastCloudHeadY = Float.NaN
            var lastCloudAngle = Float.NaN
            var lastCloudLen = -1
            var lastCloudUnderground = isUnderground
            var lastHostSnapshotMs = 0L

            var lanTickCount = 0
            var onlineTickCount = 0

            while (isActive && multiplayerRole != MultiplayerRole.SOLO) {
                val snap = buildLocalRemotePlayerSnapshot()
                if (isOnlineSession) {
                    val nowMs = System.currentTimeMillis()
                    val headPt = snap.snakePoints.firstOrNull()
                    val hx = headPt?.x ?: 0f
                    val hy = headPt?.y ?: 0f
                    val movedSignificantly = lastCloudHeadX.isNaN() ||
                        hypot(hx - lastCloudHeadX, hy - lastCloudHeadY) > 0.14f ||
                        abs(snap.headAngleRad - lastCloudAngle) > 0.25f ||
                        snap.snakePoints.size != lastCloudLen ||
                        snap.isUnderground != lastCloudUnderground
                    if (movedSignificantly || (nowMs - lastCloudUploadMs) >= 1200L) {
                        lastCloudUploadMs = nowMs
                        lastCloudHeadX = hx
                        lastCloudHeadY = hy
                        lastCloudAngle = snap.headAngleRad
                        lastCloudLen = snap.snakePoints.size
                        lastCloudUnderground = snap.isUnderground
                        firestoreTransport?.upsertLocalPlayerState(mpRoomId, snap)
                    }
                    if (multiplayerRole == MultiplayerRole.HOST && (nowMs - lastHostSnapshotMs) >= 6500L) {
                        lastHostSnapshotMs = nowMs
                        val prof = _lobbyState.value
                        firestoreTransport?.updateHostRoomSnapshot(
                            roomCode = mpRoomId,
                            rosterJson = buildRosterJsonString(),
                            worldSnapshotJson = buildHostWelcomeJson(effectiveMpName(prof.playerName), prof.selectedColorArgb).toString()
                        )
                    }
                    if (multiplayerRole == MultiplayerRole.HOST) {
                        onlineTickCount++
                        if (onlineTickCount % 4 == 0 && remotePlayersMap.isNotEmpty()) {
                            broadcastCreaturesSync()
                            broadcastDropsSync()
                        }
                    }
                    delay(220L)
                } else {
                    if (multiplayerRole == MultiplayerRole.HOST) {
                        val allStates = ArrayList<RemotePlayerState>(remotePlayersMap.size + 1)
                        allStates.add(snap)
                        allStates.addAll(remotePlayersMap.values)
                        val arr = JSONArray()
                        allStates.forEach { arr.put(MultiplayerCodec.encodePlayerState(it)) }
                        lanTransport.broadcastFromHost(JSONObject().apply {
                            put("type", "PLAYERS_SYNC")
                            put("players", arr)
                            put("tod", timeOfDaySec.toDouble())
                            put("weather", weather.name)
                        })
                        lanTickCount++
                        if (lanTickCount % 3 == 0 && remotePlayersMap.isNotEmpty()) {
                            broadcastCreaturesSync()
                            broadcastDropsSync()
                        }
                    } else {
                        lanTransport.sendFromClient(JSONObject().apply {
                            put("type", "PLAYER_STATE")
                            put("player", MultiplayerCodec.encodePlayerState(snap))
                        })
                    }
                    delay(75L)
                }
            }
        }
    }

    private fun buildLocalRemotePlayerSnapshot(): RemotePlayerState {
        val profile = _lobbyState.value
        val samplePts = if (snakePoints.size <= 22) snakePoints.toList() else snakePoints.filterIndexed { i, _ -> i % 2 == 0 || i == snakePoints.lastIndex }
        return RemotePlayerState(
            playerId = profile.playerId,
            name = effectiveMpName(profile.playerName),
            colorArgb = profile.selectedColorArgb,
            snakePoints = samplePts,
            headAngleRad = headAngleRad,
            hp = hp,
            maxHp = maxHpValue(),
            level = level,
            isUnderground = isUnderground,
            dungeonId = activeDungeon?.id,
            armorTier = currentEquipBonuses().dominantArmorTier,
            timestampMs = System.currentTimeMillis()
        )
    }

    private fun refreshLobbyRoster() {
        val prof = _lobbyState.value
        val effName = effectiveMpName(prof.playerName)
        val hostSummary = LobbyPlayerSummary(
            playerId = prof.playerId,
            name = effName,
            colorArgb = prof.selectedColorArgb,
            isHost = multiplayerRole == MultiplayerRole.HOST
        )
        val list = if (multiplayerRole == MultiplayerRole.HOST) {
            listOf(hostSummary) + remotePlayersMap.values.map {
                LobbyPlayerSummary(it.playerId, it.name, it.colorArgb, isHost = false)
            }
        } else {
            val remoteList = remotePlayersMap.values.map {
                LobbyPlayerSummary(it.playerId, it.name, it.colorArgb, isHost = false)
            }
            listOf(LobbyPlayerSummary(prof.playerId, effName, prof.selectedColorArgb, false)) + remoteList
        }
        _lobbyState.update { it.copy(roster = list) }
    }

    private val hostListener = object : LanMultiplayerTransport.HostListener {
        override fun onClientConnected(clientId: String) {
            // Wait for HELLO
        }

        override fun onHostMessage(clientId: String, msg: JSONObject) {
            viewModelScope.launch {
                handleHostReceivedMessage(clientId, msg)
            }
        }

        override fun onClientDisconnected(clientId: String) {
            viewModelScope.launch {
                val pId = peerIdToPlayerId.remove(clientId)
                if (pId != null) {
                    playerIdToPeerId.remove(pId)
                    val left = remotePlayersMap.remove(pId)
                    remoteInterpolator.markDeparting(pId)
                    if (activeTrade?.partnerId == pId) {
                        activeTrade = null
                        if (openPanel == SurvivalPanel.TRADE) openPanel = SurvivalPanel.NONE
                        showNotice("Игрок отключился", "${left?.name ?: "Участник"} покинул обмен", Color(0xFFE8A838))
                    } else if (left != null) {
                        showNotice("Игрок вышел", "${left.name} покинул комнату", Color(0xFFE8A838))
                    }
                    refreshLobbyRoster()
                    publishRenderState()
                }
            }
        }

        override fun currentRoomBeaconSnapshot(): DiscoveredLanRoom {
            val prof = _lobbyState.value
            return DiscoveredLanRoom(
                roomId = mpRoomId,
                hostName = effectiveMpName(prof.playerName),
                hostIp = lanTransport.getLocalWifiIpAddress(),
                tcpPort = mpHostPort,
                playerCount = 1 + remotePlayersMap.size,
                maxPlayers = LanProtocol.MAX_PLAYERS,
                seed = world.seed,
                lastSeenMs = System.currentTimeMillis()
            )
        }
    }

    private fun createClientListener(onJoinedWorld: () -> Unit) = object : LanMultiplayerTransport.ClientListener {
        private var enteredOnce = false

        override fun onConnected() {
            val prof = _lobbyState.value
            lanTransport.sendFromClient(JSONObject().apply {
                put("type", "HELLO")
                put("id", prof.playerId)
                put("name", effectiveMpName(prof.playerName))
                put("col", prof.selectedColorArgb)
            })
        }

        override fun onClientMessage(msg: JSONObject) {
            viewModelScope.launch {
                val type = msg.optString("type")
                if (type == "WELCOME") {
                    mpConnectionWarning = null
                    applyHostWelcomeSnapshot(msg)
                    if (!enteredOnce) {
                        enteredOnce = true
                        onJoinedWorld()
                    }
                } else {
                    handleClientReceivedMessage(msg)
                }
            }
        }

        override fun onDisconnected(reason: String, hostInitiated: Boolean) {
            viewModelScope.launch {
                if (hostInitiated) {
                    showNotice("Сессия завершена", reason, Color(0xFFE86F52))
                    mpConnectionWarning = reason
                    _lobbyState.update { it.copy(isConnecting = false, errorText = reason, statusText = reason) }
                    if (activeTrade != null) {
                        activeTrade = null
                        if (openPanel == SurvivalPanel.TRADE) openPanel = SurvivalPanel.NONE
                    }
                    publishRenderState()
                } else {
                    attemptAutoReconnect(reason, onJoinedWorld)
                }
            }
        }
    }

    private fun attemptAutoReconnect(reason: String, onJoinedWorld: () -> Unit) {
        if (reconnectJob?.isActive == true || multiplayerRole != MultiplayerRole.CLIENT) return
        mpConnectionWarning = "$reason. Попытка переподключения..."
        publishRenderState()
        reconnectJob = viewModelScope.launch {
            for (attempt in 1..3) {
                delay(1600L)
                if (multiplayerRole != MultiplayerRole.CLIENT) return@launch
                var reconnected = false
                lanTransport.connectToHost(
                    hostIp = mpHostIp,
                    port = mpHostPort,
                    listener = createClientListener {
                        reconnected = true
                        onJoinedWorld()
                    }
                )
                delay(2000L)
                if (reconnected) {
                    mpConnectionWarning = null
                    showNotice("Подключение восстановлено", "Синхронизация с хостом активна", Color(0xFF56E39F))
                    publishRenderState()
                    return@launch
                }
            }
            mpConnectionWarning = "Не удалось переподключиться к хосту ($mpHostIp:$mpHostPort)"
            _lobbyState.update { it.copy(isConnecting = false, errorText = mpConnectionWarning) }
            publishRenderState()
        }
    }

    private fun handleHostReceivedMessage(clientId: String, msg: JSONObject) {
        when (msg.optString("type")) {
            "HELLO" -> {
                val requestedId = msg.optString("id").ifEmpty { "c_${System.nanoTime()}" }
                val rawName = msg.optString("name", "Игрок").trim().take(18).ifEmpty { "Игрок" }
                val rawColor = msg.optInt("col", LanProtocol.PRESET_PLAYER_COLORS[1])

                val existingNames = (listOf(effectiveMpName(_lobbyState.value.playerName)) + remotePlayersMap.values.filter { it.playerId != requestedId }.map { it.name }).toSet()
                var assignedName = rawName
                var suffix = 2
                while (assignedName in existingNames) {
                    assignedName = "$rawName #$suffix"
                    suffix++
                }

                val usedColors = (listOf(_lobbyState.value.selectedColorArgb) + remotePlayersMap.values.filter { it.playerId != requestedId }.map { it.colorArgb }).toSet()
                val assignedColor = if (rawColor !in usedColors) {
                    rawColor
                } else {
                    LanProtocol.PRESET_PLAYER_COLORS.firstOrNull { it !in usedColors } ?: rawColor
                }

                peerIdToPlayerId[clientId] = requestedId
                playerIdToPeerId[requestedId] = clientId
                val initState = RemotePlayerState(
                    playerId = requestedId,
                    name = assignedName,
                    colorArgb = assignedColor,
                    snakePoints = listOf(SnakePoint(1.5f, 1.5f)),
                    timestampMs = System.currentTimeMillis()
                )
                remotePlayersMap[requestedId] = initState
                remoteInterpolator.pushSnapshot(initState)

                val welcome = buildHostWelcomeJson(assignedName, assignedColor)
                sendToClientMsg(clientId, welcome)
                refreshLobbyRoster()
                showNotice("Игрок присоединился", "$assignedName вошёл в мир", Color(assignedColor))
                publishRenderState()
            }

            "PLAYER_STATE" -> {
                val o = msg.optJSONObject("player") ?: return
                val decoded = MultiplayerCodec.decodePlayerState(o)
                if (decoded.playerId.isNotEmpty()) {
                    remotePlayersMap[decoded.playerId] = decoded
                    remoteInterpolator.pushSnapshot(decoded)
                }
            }

            "PLACE_STRUCT" -> {
                val st = msg.optJSONObject("struct")?.let { MultiplayerCodec.decodeStructure(it) } ?: return
                world.putStructure(st)
                broadcastStructDelta(st, removedKey = null, excludeClientId = clientId)
                persistNow()
                publishRenderState()
            }

            "DISMANTLE_STRUCT" -> {
                val key = msg.optString("key")
                val removed = if (key.isNotEmpty()) {
                    world.structures.remove(key) ?: world.floorStructures.remove(key)
                } else null
                if (removed != null) {
                    world.doorOpenStates.remove(key)
                    broadcastStructDelta(null, removedKey = key, excludeClientId = clientId)
                    persistNow()
                    publishRenderState()
                }
            }

            "NODE_DELTA" -> {
                val n = msg.optJSONObject("node")?.let { MultiplayerCodec.decodeNode(it) } ?: return
                if (n.isUnderground && world.dungeons[activeDungeon?.id]?.nodes?.containsKey(n.id) == true) {
                    activeDungeon?.nodes?.set(n.id, n)
                } else {
                    world.nodeOverrides[n.id] = n
                }
                msg.put("orig", clientId)
                broadcastFromHostMsg(msg, excludeClientId = clientId)
                publishRenderState()
            }

            "SHARED_STORAGE" -> {
                val decoded = MultiplayerCodec.decodeSlots(msg.optJSONArray("storage"))
                if (decoded.isNotEmpty()) {
                    baseStorage.clear()
                    baseStorage.addAll(decoded)
                    SurvivalInventoryHelper.normalizeSlots(baseStorage, storageCapacity())
                    msg.put("orig", clientId)
                    broadcastFromHostMsg(msg, excludeClientId = clientId)
                    publishRenderState()
                }
            }

            "DUNGEON_ENTER" -> {
                val node = msg.optJSONObject("node")?.let { MultiplayerCodec.decodeNode(it) } ?: return
                val d = world.getOrCreateDungeon(node)
                broadcastDungeonOpened(d)
            }

            "SECRET_OPEN" -> {
                val dId = msg.optString("dunId")
                val idx = msg.optInt("tileIdx", -1)
                val d = world.dungeons[dId]
                if (d != null && idx in d.tiles.indices) {
                    d.tiles[idx] = DungeonTileKind.FLOOR
                    d.openedSecretTiles.add(idx)
                }
                msg.put("orig", clientId)
                broadcastFromHostMsg(msg, excludeClientId = clientId)
            }

            "HIT_ENEMY" -> {
                val dId = msg.optString("dunId")
                val eId = msg.optString("enemyId")
                val d = world.dungeons[dId] ?: return
                val idx = d.enemies.indexOfFirst { it.id == eId }
                if (idx >= 0) {
                    val en = d.enemies[idx]
                    if (en.hitCooldownSec <= 0f) {
                        val dmg = msg.optDouble("dmg", 15.0).toFloat()
                        val kbX = msg.optDouble("kbX", 0.0).toFloat()
                        val kbY = msg.optDouble("kbY", 0.0).toFloat()
                        val lbl = msg.optString("lbl", "")
                        val rem = en.hp - dmg
                        if (rem <= 0f) {
                            d.enemies.removeAt(idx)
                            defeatedEnemiesByDungeon.getOrPut(d.id) { mutableSetOf() }.add(en.id)
                            if (en.kind.isBoss) d.bossDefeated = true
                            sendToClientMsg(clientId, JSONObject().apply {
                                put("type", "KILL_REWARD")
                                put("boss", en.kind.isBoss)
                                put("name", en.kind.titleRu)
                            })
                        } else {
                            d.enemies[idx] = en.copy(
                                hp = rem,
                                pulseAlpha = 0.85f,
                                hitCooldownSec = 0.36f,
                                hurtFlashSec = 0.28f,
                                knockbackVx = kbX,
                                knockbackVy = kbY,
                                lastDamageText = lbl.ifEmpty { null }
                            )
                        }
                        broadcastEnemiesSync(d)
                    }
                }
            }

            "PICKUP_DROP" -> {
                val dropId = msg.optString("dropId")
                val amt = msg.optInt("count", 1)
                val idx = worldDrops.indexOfFirst { it.id == dropId }
                if (idx >= 0) {
                    val dr = worldDrops[idx]
                    if (amt >= dr.count) worldDrops.removeAt(idx) else worldDrops[idx] = dr.copy(count = dr.count - amt)
                    broadcastDropsSync()
                }
            }

            "WORLD_EVENT" -> {
                applyRemoteWorldEvent(msg)
                msg.put("orig", clientId)
                broadcastFromHostMsg(msg, excludeClientId = clientId)
            }

            "TRADE_RELAY" -> {
                val targetPlayerId = msg.optString("to")
                val hostPid = _lobbyState.value.playerId
                if (targetPlayerId == hostPid) {
                    handleTradeMessage(msg.optJSONObject("payload") ?: return)
                } else {
                    val targetPeer = if (isOnlineSession) playerIdToUid[targetPlayerId] else playerIdToPeerId[targetPlayerId]
                    if (targetPeer != null) {
                        sendToClientMsg(targetPeer, msg.optJSONObject("payload") ?: return)
                    }
                }
            }
        }
    }

    private fun applyHostWelcomeSnapshot(msg: JSONObject, isOnlineClient: Boolean = false) {
        val assignedName = msg.optString("assignedName", effectiveMpName(_lobbyState.value.playerName))
        val assignedColor = msg.optInt("assignedColor", _lobbyState.value.selectedColorArgb)
        val seed = msg.optLong("seed", 1L)
        val genVer = msg.optInt("genVer", 2).coerceIn(1, 2)
        activeSlotName = if (isOnlineClient) "Онлайн-мир" else "Сетевой мир"
        world.reset(seed, genVer)
        initFreshSurvivalWorld(customSeed = seed, slotName = activeSlotName, persistSlot = false)
        world.reset(seed, genVer)
        remoteInterpolator.clear()

        msg.optJSONArray("dungeons")?.let { arr ->
            for (i in 0 until arr.length()) {
                val sum = MultiplayerCodec.decodeDungeonSummary(arr.getJSONObject(i))
                world.savedDungeonSummaries[sum.id] = sum
                defeatedEnemiesByDungeon[sum.id] = sum.defeatedEnemyIds.toMutableSet()
            }
        }
        msg.optJSONArray("structures")?.let { arr ->
            for (i in 0 until arr.length()) {
                val st = MultiplayerCodec.decodeStructure(arr.getJSONObject(i)) ?: continue
                world.putStructure(st)
            }
        }
        msg.optJSONArray("nodes")?.let { arr ->
            for (i in 0 until arr.length()) {
                val n = MultiplayerCodec.decodeNode(arr.getJSONObject(i)) ?: continue
                world.nodeOverrides[n.id] = n
            }
        }
        msg.optJSONArray("dynamicNodes")?.let { arr ->
            for (i in 0 until arr.length()) {
                val n = MultiplayerCodec.decodeNode(arr.getJSONObject(i)) ?: continue
                world.dynamicNodes[n.id] = n
            }
        }
        msg.optJSONArray("creatures")?.let { arr ->
            world.creatures.clear()
            for (i in 0 until arr.length()) {
                val c = MultiplayerCodec.decodeCreature(arr.getJSONObject(i)) ?: continue
                world.creatures.add(SurvivalWorldManager.WorldCreatureWrapper(c))
            }
        }
        msg.optJSONArray("drops")?.let { arr ->
            worldDrops.clear()
            for (i in 0 until arr.length()) {
                val d = MultiplayerCodec.decodeWorldDrop(arr.getJSONObject(i)) ?: continue
                worldDrops.add(d)
            }
        }
        val sharedStorage = MultiplayerCodec.decodeSlots(msg.optJSONArray("storage"))
        if (sharedStorage.isNotEmpty()) {
            baseStorage.clear()
            baseStorage.addAll(sharedStorage)
            SurvivalInventoryHelper.normalizeSlots(baseStorage, storageCapacity())
        }

        timeOfDaySec = msg.optDouble("tod", 25.0).toFloat()
        runCatching { WeatherType.valueOf(msg.optString("weather", "CLEAR")) }.getOrNull()?.let { weather = it }

        // Spawn slightly offset from (0, 0) so players don't stack on arrival
        resetSnakePosition(1.6f, 1.2f)
        world.markExploredAround(1, 1, discoveryRadius(), false)
        if (multiplayerRole != MultiplayerRole.CLIENT) {
            world.ensureCreaturesAround(GridPos(1, 1), false, random)
        }

        _lobbyState.update {
            it.copy(
                playerName = assignedName,
                selectedColorArgb = assignedColor,
                isConnecting = false,
                isRoomOpen = true,
                statusText = "Подключено к комнате",
                errorText = null
            )
        }
        prepareRuntimeStart()
        publishRenderState()
        startLoop()
        startMpSyncLoop()
    }

    private fun handleClientReceivedMessage(msg: JSONObject) {
        val localId = _lobbyState.value.playerId
        when (msg.optString("type")) {
            "PLAYERS_SYNC" -> {
                val arr = msg.optJSONArray("players") ?: return
                val seen = HashSet<String>()
                for (i in 0 until arr.length()) {
                    val p = MultiplayerCodec.decodePlayerState(arr.getJSONObject(i))
                    if (p.playerId.isNotEmpty() && p.playerId != localId) {
                        remotePlayersMap[p.playerId] = p
                        remoteInterpolator.pushSnapshot(p)
                        seen.add(p.playerId)
                    }
                }
                val departed = remotePlayersMap.keys.filter { it !in seen }
                departed.forEach { depId ->
                    remotePlayersMap.remove(depId)
                    remoteInterpolator.markDeparting(depId)
                }
                timeOfDaySec = msg.optDouble("tod", timeOfDaySec.toDouble()).toFloat()
                runCatching { WeatherType.valueOf(msg.optString("weather", weather.name)) }.getOrNull()?.let { weather = it }
                refreshLobbyRoster()
            }

            "CREATURES_SYNC" -> {
                val arr = msg.optJSONArray("creatures") ?: return
                val synced = ArrayList<SurvivalWorldManager.WorldCreatureWrapper>(arr.length())
                for (i in 0 until arr.length()) {
                    val cr = MultiplayerCodec.decodeCreature(arr.getJSONObject(i)) ?: continue
                    synced.add(SurvivalWorldManager.WorldCreatureWrapper(cr))
                }
                world.creatures.clear()
                world.creatures.addAll(synced)
            }

            "DROPS_SYNC" -> {
                val arr = msg.optJSONArray("drops") ?: return
                val synced = ArrayList<WorldDropItem>(arr.length())
                for (i in 0 until arr.length()) {
                    val dr = MultiplayerCodec.decodeWorldDrop(arr.getJSONObject(i)) ?: continue
                    synced.add(dr)
                }
                worldDrops.clear()
                worldDrops.addAll(synced)
            }

            "WORLD_EVENT" -> {
                applyRemoteWorldEvent(msg)
            }

            "STRUCT_DELTA" -> {
                val removedKey = msg.optString("removedKey", "")
                if (removedKey.isNotEmpty()) {
                    world.structures.remove(removedKey)
                    world.floorStructures.remove(removedKey)
                    world.doorOpenStates.remove(removedKey)
                }
                msg.optJSONObject("struct")?.let { o ->
                    val st = MultiplayerCodec.decodeStructure(o) ?: return@let
                    world.putStructure(st)
                }
            }

            "NODE_DELTA" -> {
                val n = msg.optJSONObject("node")?.let { MultiplayerCodec.decodeNode(it) } ?: return
                if (n.isUnderground && activeDungeon != null) {
                    activeDungeon!!.nodes[n.id] = n
                } else {
                    world.nodeOverrides[n.id] = n
                }
            }

            "SHARED_STORAGE" -> {
                val decoded = MultiplayerCodec.decodeSlots(msg.optJSONArray("storage"))
                if (decoded.isNotEmpty()) {
                    baseStorage.clear()
                    baseStorage.addAll(decoded)
                    SurvivalInventoryHelper.normalizeSlots(baseStorage, storageCapacity())
                }
            }

            "DUNGEON_OPEN" -> {
                msg.optJSONObject("summary")?.let { s ->
                    val sum = MultiplayerCodec.decodeDungeonSummary(s)
                    world.savedDungeonSummaries[sum.id] = sum
                }
            }

            "SECRET_OPEN" -> {
                val dId = msg.optString("dunId")
                val idx = msg.optInt("tileIdx", -1)
                val d = world.dungeons[dId]
                if (d != null && idx in d.tiles.indices) {
                    d.tiles[idx] = DungeonTileKind.FLOOR
                    d.openedSecretTiles.add(idx)
                }
            }

            "ENEMIES_SYNC" -> {
                val dId = msg.optString("dunId")
                val d = world.dungeons[dId] ?: return
                val arr = msg.optJSONArray("enemies") ?: return
                val synced = ArrayList<DungeonEnemy>(arr.length())
                for (i in 0 until arr.length()) {
                    val en = MultiplayerCodec.decodeEnemy(arr.getJSONObject(i)) ?: continue
                    synced.add(en)
                }
                d.enemies.clear()
                d.enemies.addAll(synced)
                d.bossDefeated = msg.optBoolean("bossDefeated", d.bossDefeated)
            }

            "KILL_REWARD" -> {
                val isBoss = msg.optBoolean("boss", false)
                val eName = msg.optString("name", "Враг")
                if (isBoss) {
                    coins += 65
                    addXp(90)
                    giveItemWithFeedback(SurvivalItemType.RAINBOW_APPLE, 1)
                    giveItemWithFeedback(SurvivalItemType.TELEPORT_CRYSTAL, 1)
                    showNotice("Босс повержен!", "$eName побеждён! +65 монет", Color(0xFFFFD54F))
                } else {
                    coins += 12
                    addXp(24)
                    giveItemWithFeedback(SurvivalItemType.CRYSTAL, 1)
                }
                soundEngine.playDiscovery()
            }

            "TRADE_INVITE", "TRADE_DECLINE", "TRADE_ACCEPT", "TRADE_UPDATE", "TRADE_CONFIRM", "TRADE_CANCEL", "TRADE_COMPLETE" -> {
                handleTradeMessage(msg)
            }
        }
    }

    private fun sendFromClientMsg(msg: JSONObject) {
        if (isOnlineSession) {
            val roomCode = mpRoomId
            val hostUid = onlineRoomHostUid
            if (roomCode.isNotBlank() && hostUid.isNotBlank()) {
                viewModelScope.launch {
                    firestoreTransport?.sendRoomEvent(
                        roomCode = roomCode,
                        targetUid = hostUid,
                        eventType = msg.optString("type"),
                        payload = msg
                    )
                }
            }
        } else {
            lanTransport.sendFromClient(msg)
        }
    }

    private fun broadcastFromHostMsg(msg: JSONObject, excludeClientId: String? = null) {
        if (isOnlineSession) {
            val roomCode = mpRoomId
            if (roomCode.isNotBlank()) {
                if (excludeClientId != null && !msg.has("orig")) {
                    msg.put("orig", excludeClientId)
                }
                viewModelScope.launch {
                    firestoreTransport?.sendRoomEvent(
                        roomCode = roomCode,
                        targetUid = "",
                        eventType = msg.optString("type"),
                        payload = msg
                    )
                }
            }
        } else {
            lanTransport.broadcastFromHost(msg, excludeClientId)
        }
    }

    private fun sendToClientMsg(clientIdOrUid: String, msg: JSONObject) {
        if (isOnlineSession) {
            val roomCode = mpRoomId
            if (roomCode.isNotBlank()) {
                viewModelScope.launch {
                    firestoreTransport?.sendRoomEvent(
                        roomCode = roomCode,
                        targetUid = clientIdOrUid,
                        eventType = msg.optString("type"),
                        payload = msg
                    )
                }
            }
        } else {
            lanTransport.sendToClient(clientIdOrUid, msg)
        }
    }

    private fun broadcastStructDelta(struct: PlacedStructure?, removedKey: String?, excludeClientId: String? = null) {
        val msg = JSONObject().apply {
            put("type", "STRUCT_DELTA")
            if (struct != null) put("struct", MultiplayerCodec.encodeStructure(struct))
            if (removedKey != null) put("removedKey", removedKey)
        }
        broadcastFromHostMsg(msg, excludeClientId)
    }

    private fun broadcastNodeDelta(node: ResourceNode) {
        broadcastFromHostMsg(JSONObject().apply {
            put("type", "NODE_DELTA")
            put("node", MultiplayerCodec.encodeNode(node))
        })
    }

    private fun sendClientNodeDelta(node: ResourceNode) {
        sendFromClientMsg(JSONObject().apply {
            put("type", "NODE_DELTA")
            put("node", MultiplayerCodec.encodeNode(node))
        })
    }

    private fun broadcastSharedStorage() {
        val msg = JSONObject().apply {
            put("type", "SHARED_STORAGE")
            put("storage", MultiplayerCodec.encodeSlots(baseStorage))
        }
        if (multiplayerRole == MultiplayerRole.HOST) {
            broadcastFromHostMsg(msg)
        } else if (multiplayerRole == MultiplayerRole.CLIENT) {
            sendFromClientMsg(msg)
        }
    }

    private fun broadcastDungeonOpened(dungeon: DungeonInstance) {
        val sum = PersistedDungeonSummary(
            id = dungeon.id,
            seed = dungeon.seed,
            type = dungeon.type,
            returnSurfaceGx = dungeon.returnSurfaceGx,
            returnSurfaceGy = dungeon.returnSurfaceGy,
            openedNodeIds = dungeon.nodes.values.filter { it.looted }.map { it.id }.toSet(),
            defeatedEnemyIds = emptySet(),
            openedSecrets = dungeon.openedSecretTiles.toSet(),
            bossDefeated = dungeon.bossDefeated
        )
        broadcastFromHostMsg(JSONObject().apply {
            put("type", "DUNGEON_OPEN")
            put("summary", MultiplayerCodec.encodeDungeonSummary(sum))
        })
    }

    private fun broadcastSecretOpened(dunId: String, tileIdx: Int) {
        val msg = JSONObject().apply {
            put("type", "SECRET_OPEN")
            put("dunId", dunId)
            put("tileIdx", tileIdx)
        }
        if (multiplayerRole == MultiplayerRole.HOST) {
            broadcastFromHostMsg(msg)
        } else if (multiplayerRole == MultiplayerRole.CLIENT) {
            sendFromClientMsg(msg)
        }
    }

    private fun broadcastEnemiesSync(dungeon: DungeonInstance) {
        val arr = JSONArray()
        dungeon.enemies.forEach { arr.put(MultiplayerCodec.encodeEnemy(it)) }
        broadcastFromHostMsg(JSONObject().apply {
            put("type", "ENEMIES_SYNC")
            put("dunId", dungeon.id)
            put("bossDefeated", dungeon.bossDefeated)
            put("enemies", arr)
        })
    }

    private fun broadcastCreaturesSync() {
        val arr = JSONArray()
        world.creatures.take(40).forEach { arr.put(MultiplayerCodec.encodeCreature(it.data)) }
        broadcastFromHostMsg(JSONObject().apply {
            put("type", "CREATURES_SYNC")
            put("creatures", arr)
        })
    }

    private fun broadcastDropsSync() {
        val arr = JSONArray()
        worldDrops.forEach { arr.put(MultiplayerCodec.encodeWorldDrop(it)) }
        broadcastFromHostMsg(JSONObject().apply {
            put("type", "DROPS_SYNC")
            put("drops", arr)
        })
    }

    private fun sendClientDropPickup(dropId: String, count: Int) {
        sendFromClientMsg(JSONObject().apply {
            put("type", "PICKUP_DROP")
            put("dropId", dropId)
            put("count", count)
        })
    }

    private fun broadcastWorldEvent(payload: JSONObject) {
        if (multiplayerRole == MultiplayerRole.HOST) {
            broadcastFromHostMsg(payload)
        } else if (multiplayerRole == MultiplayerRole.CLIENT) {
            sendFromClientMsg(payload)
        }
    }

    private fun applyRemoteWorldEvent(msg: JSONObject) {
        when (msg.optString("kind")) {
            "meteor_fall" -> {
                val id = msg.optString("id", "mf_rem_${System.nanoTime()}")
                val tx = msg.optInt("gx", 0)
                val ty = msg.optInt("gy", 0)
                val sz = msg.optInt("sz", 2).coerceIn(2, 5)
                if (fallingMeteorites.none { it.id == id }) {
                    fallingMeteorites.add(
                        FallingMeteoriteEvent(
                            id = id,
                            startX = msg.optDouble("sx", (tx - 9).toDouble()).toFloat(),
                            startY = msg.optDouble("sy", (ty - 15).toDouble()).toFloat(),
                            targetGx = tx,
                            targetGy = ty,
                            sizeTiles = sz,
                            elapsedSec = 0f,
                            durationSec = 0.95f
                        )
                    )
                    showNotice("Упал метеорит!", "Где-то неподалёку упал метеорит!", Color(0xFFFF8C42))
                }
            }
            "meteor_impact" -> {
                val cx = msg.optDouble("cx", 0.0).toFloat()
                val cy = msg.optDouble("cy", 0.0).toFloat()
                val sz = msg.optInt("sz", 2).coerceIn(2, 5)
                meteorImpacts.add(
                    MeteorImpactEffect(
                        id = msg.optString("id", "mi_rem_${System.nanoTime()}"),
                        cx = cx,
                        cy = cy,
                        sizeTiles = sz,
                        remainingSec = 1.6f,
                        maxSec = 1.6f
                    )
                )
                screenShakeMagnitude = maxOf(screenShakeMagnitude, 0.25f + sz * 0.14f)
                soundEngine.playBossAttack()
                spawnBurst(cx, cy, Color(0xFFFF7B29), 18 + sz * 4)
            }
            "lightning" -> {
                val gx = msg.optInt("gx", 0)
                val gy = msg.optInt("gy", 0)
                val seed = msg.optInt("seed", 1)
                lightningFlashAlpha = 0.72f
                lightningSeed = seed
                screenShakeMagnitude = maxOf(screenShakeMagnitude, 0.14f)
                worldLightningBolts.add(
                    WorldLightningBolt(
                        id = msg.optString("id", "lb_rem_${System.nanoTime()}"),
                        gx = gx,
                        gy = gy,
                        seed = seed,
                        remainingSec = 0.44f,
                        maxSec = 0.44f
                    )
                )
                soundEngine.playBossAttack()
                spawnBurst(gx.toFloat(), gy.toFloat(), Color(0xFFB5ECFF), 12)
            }
            "teleport" -> {
                val x = msg.optDouble("x", 0.0).toFloat()
                val y = msg.optDouble("y", 0.0).toFloat()
                val col = msg.optInt("col", 0xFF6AE8FF.toInt())
                val isArrival = msg.optBoolean("arr", true)
                teleportEffects.add(
                    TeleportEffectEvent(
                        id = System.nanoTime(),
                        x = x,
                        y = y,
                        colorArgb = col,
                        isArrival = isArrival
                    )
                )
                spawnBurst(x, y, Color(col), 14)
            }
        }
    }

    // ==================== PLAYER-TO-PLAYER TRADE ====================

    fun requestTradeWithPlayer(targetPlayerId: String) {
        if (multiplayerRole == MultiplayerRole.SOLO) return
        val target = remotePlayersMap[targetPlayerId] ?: return
        if (activeTrade != null) return
        val sessionId = "tr_${System.nanoTime()}"
        val prof = _lobbyState.value
        sendTradePayload(targetPlayerId, JSONObject().apply {
            put("type", "TRADE_INVITE")
            put("sid", sessionId)
            put("fromId", prof.playerId)
            put("fromName", effectiveMpName(prof.playerName))
        })
        showNotice("Запрос обмена отправлен", "Ожидаем ответа от ${target.name}", Color(0xFF4FB3E8))
    }

    fun respondTradeInvite(accept: Boolean) {
        val invite = incomingTrade ?: return
        incomingTrade = null
        if (!accept) {
            sendTradePayload(invite.fromPlayerId, JSONObject().apply {
                put("type", "TRADE_DECLINE")
                put("sid", invite.sessionId)
                put("fromName", effectiveMpName(_lobbyState.value.playerName))
            })
            publishRenderState()
            return
        }
        activeTrade = TradeSessionState(
            sessionId = invite.sessionId,
            partnerId = invite.fromPlayerId,
            partnerName = invite.fromPlayerName
        )
        openPanel = SurvivalPanel.TRADE
        sendTradePayload(invite.fromPlayerId, JSONObject().apply {
            put("type", "TRADE_ACCEPT")
            put("sid", invite.sessionId)
            put("fromId", _lobbyState.value.playerId)
            put("fromName", effectiveMpName(_lobbyState.value.playerName))
        })
        publishRenderState()
    }

    fun adjustTradeOfferItem(item: SurvivalItemType, delta: Int) {
        val trade = activeTrade ?: return
        val owned = SurvivalInventoryHelper.countItem(inventory, item)
        val mutable = trade.myOffer.associate { it.item to it.count }.toMutableMap()
        val nextCount = ((mutable[item] ?: 0) + delta).coerceIn(0, owned)
        if (nextCount <= 0) mutable.remove(item) else mutable[item] = nextCount
        val nextList = mutable.entries.map { TradeOfferEntry(it.key, it.value) }
        val updated = trade.copy(
            myOffer = nextList,
            myConfirmed = false,
            partnerConfirmed = false
        )
        activeTrade = updated
        sendTradePayload(updated.partnerId, JSONObject().apply {
            put("type", "TRADE_UPDATE")
            put("sid", updated.sessionId)
            put("offer", MultiplayerCodec.encodeTradeEntries(nextList))
            put("coins", updated.myCoins)
        })
        publishRenderState()
    }

    fun adjustTradeCoins(delta: Int) {
        val trade = activeTrade ?: return
        val nextCoins = (trade.myCoins + delta).coerceIn(0, coins)
        val updated = trade.copy(
            myCoins = nextCoins,
            myConfirmed = false,
            partnerConfirmed = false
        )
        activeTrade = updated
        sendTradePayload(updated.partnerId, JSONObject().apply {
            put("type", "TRADE_UPDATE")
            put("sid", updated.sessionId)
            put("offer", MultiplayerCodec.encodeTradeEntries(updated.myOffer))
            put("coins", nextCoins)
        })
        publishRenderState()
    }

    fun confirmTradeSession() {
        val trade = activeTrade ?: return
        val updated = trade.copy(myConfirmed = true)
        activeTrade = updated
        sendTradePayload(updated.partnerId, JSONObject().apply {
            put("type", "TRADE_CONFIRM")
            put("sid", updated.sessionId)
        })
        if (updated.myConfirmed && updated.partnerConfirmed) {
            finalizeTradeLocallyAndNotifyPartner(updated)
        } else {
            publishRenderState()
        }
    }

    fun cancelTradeSession() {
        val trade = activeTrade ?: return
        activeTrade = null
        if (openPanel == SurvivalPanel.TRADE) openPanel = SurvivalPanel.NONE
        sendTradePayload(trade.partnerId, JSONObject().apply {
            put("type", "TRADE_CANCEL")
            put("sid", trade.sessionId)
        })
        publishRenderState()
    }

    private fun finalizeTradeLocallyAndNotifyPartner(trade: TradeSessionState) {
        if (!canExecuteLocalTradeSide(trade)) {
            cancelTradeSession()
            showNotice("Обмен отменён", "Недостаточно места или предметов", Color(0xFFE86F52))
            return
        }
        applyLocalTradeTransfer(trade)
        sendTradePayload(trade.partnerId, JSONObject().apply {
            put("type", "TRADE_COMPLETE")
            put("sid", trade.sessionId)
        })
        activeTrade = null
        if (openPanel == SurvivalPanel.TRADE) openPanel = SurvivalPanel.NONE
        soundEngine.playDiscovery()
        showNotice("Обмен завершён!", "Сделка с ${trade.partnerName} прошла успешно", Color(0xFF56E39F))
        if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
        publishRenderState()
    }

    private fun canExecuteLocalTradeSide(trade: TradeSessionState): Boolean {
        if (coins < trade.myCoins) return false
        val sim = inventory.map { it.copy() }.toMutableList()
        val cap = currentInventoryCapacity()
        SurvivalInventoryHelper.normalizeSlots(sim, cap)
        for (entry in trade.myOffer) {
            if (!SurvivalInventoryHelper.removeItem(sim, entry.item, entry.count)) return false
        }
        for (inEntry in trade.partnerOffer) {
            if (SurvivalInventoryHelper.addItem(sim, cap, inEntry.item, inEntry.count) < inEntry.count) {
                return false
            }
        }
        return true
    }

    private fun applyLocalTradeTransfer(trade: TradeSessionState) {
        val cap = currentInventoryCapacity()
        for (entry in trade.myOffer) {
            SurvivalInventoryHelper.removeItem(inventory, entry.item, entry.count)
        }
        coins = (coins - trade.myCoins + trade.partnerCoins).coerceAtLeast(0)
        for (inEntry in trade.partnerOffer) {
            SurvivalInventoryHelper.addItem(inventory, cap, inEntry.item, inEntry.count)
        }
    }

    private fun handleTradeMessage(payload: JSONObject) {
        val sid = payload.optString("sid")
        when (payload.optString("type")) {
            "TRADE_INVITE" -> {
                if (activeTrade != null) return
                incomingTrade = IncomingTradeInvite(
                    sessionId = sid,
                    fromPlayerId = payload.optString("fromId"),
                    fromPlayerName = payload.optString("fromName", "Игрок")
                )
                soundEngine.playUiClick()
                publishRenderState()
            }
            "TRADE_DECLINE" -> {
                val who = payload.optString("fromName", "Игрок")
                showNotice("Обмен отклонён", "$who отказался от обмена", Color(0xFFE8A838))
                publishRenderState()
            }
            "TRADE_ACCEPT" -> {
                activeTrade = TradeSessionState(
                    sessionId = sid,
                    partnerId = payload.optString("fromId"),
                    partnerName = payload.optString("fromName", "Игрок")
                )
                openPanel = SurvivalPanel.TRADE
                publishRenderState()
            }
            "TRADE_UPDATE" -> {
                val t = activeTrade ?: return
                if (t.sessionId != sid) return
                val entries = MultiplayerCodec.decodeTradeEntries(payload.optJSONArray("offer"))
                val partnerCoins = payload.optInt("coins", 0)
                activeTrade = t.copy(
                    partnerOffer = entries,
                    partnerCoins = partnerCoins,
                    myConfirmed = false,
                    partnerConfirmed = false
                )
                publishRenderState()
            }
            "TRADE_CONFIRM" -> {
                val t = activeTrade ?: return
                if (t.sessionId != sid) return
                val updated = t.copy(partnerConfirmed = true)
                activeTrade = updated
                if (updated.myConfirmed && updated.partnerConfirmed) {
                    finalizeTradeLocallyAndNotifyPartner(updated)
                } else {
                    publishRenderState()
                }
            }
            "TRADE_COMPLETE" -> {
                val t = activeTrade ?: return
                if (t.sessionId != sid) return
                if (canExecuteLocalTradeSide(t)) {
                    applyLocalTradeTransfer(t)
                    soundEngine.playDiscovery()
                    showNotice("Обмен завершён!", "Сделка с ${t.partnerName} прошла успешно", Color(0xFF56E39F))
                } else {
                    showNotice("Ошибка обмена", "Нехватка места в рюкзаке", Color(0xFFE86F52))
                }
                activeTrade = null
                if (openPanel == SurvivalPanel.TRADE) openPanel = SurvivalPanel.NONE
                if (multiplayerRole != MultiplayerRole.CLIENT) persistNow()
                publishRenderState()
            }
            "TRADE_CANCEL" -> {
                val t = activeTrade ?: return
                if (t.sessionId != sid) return
                activeTrade = null
                if (openPanel == SurvivalPanel.TRADE) openPanel = SurvivalPanel.NONE
                showNotice("Обмен отменён", "${t.partnerName} отменил обмен", Color(0xFFE8A838))
                publishRenderState()
            }
        }
    }

    private fun sendTradePayload(toPlayerId: String, payload: JSONObject) {
        if (isOnlineSession) {
            val targetUid = playerIdToUid[toPlayerId] ?: return
            val roomCode = mpRoomId
            if (roomCode.isNotBlank()) {
                viewModelScope.launch {
                    firestoreTransport?.sendRoomEvent(
                        roomCode = roomCode,
                        targetUid = targetUid,
                        eventType = payload.optString("type"),
                        payload = payload
                    )
                }
            }
        } else if (multiplayerRole == MultiplayerRole.HOST) {
            val targetPeer = playerIdToPeerId[toPlayerId] ?: return
            lanTransport.sendToClient(targetPeer, payload)
        } else if (multiplayerRole == MultiplayerRole.CLIENT) {
            lanTransport.sendFromClient(JSONObject().apply {
                put("type", "TRADE_RELAY")
                put("to", toPlayerId)
                put("payload", payload)
            })
        }
    }

    // ==================== HELPERS & STATS ====================

    private fun previewBuildGridPos(): GridPos {
        val head = snakePoints.firstOrNull() ?: SnakePoint(0f, 0f)
        return GridPos(
            (head.x + cos(headAngleRad) * 1.35f).roundToInt(),
            (head.y + sin(headAngleRad) * 1.35f).roundToInt()
        )
    }

    private fun canPlaceAt(pos: GridPos, item: SurvivalItemType? = buildModeItem): Boolean {
        if (item == null) return false
        if (item.isFloorTile) {
            if (world.getFloorAt(pos.x, pos.y, isUnderground, activeDungeon?.id) != null) return false
            return !world.isMovementBlocked(pos.x, pos.y, isUnderground, activeDungeon)
        }
        if (snakePoints.any { hypot(it.x - pos.x, it.y - pos.y) < 0.7f }) return false
        if (world.getStructureAt(pos.x, pos.y, isUnderground, activeDungeon?.id) != null) return false
        return !world.isMovementBlocked(pos.x, pos.y, isUnderground, activeDungeon)
    }

    private fun spawnGroundDrop(item: SurvivalItemType, count: Int, wx: Float, wy: Float) {
        if (count <= 0) return
        worldDrops.add(
            WorldDropItem(
                id = "dr_${System.nanoTime()}_${worldDrops.size}",
                x = wx,
                y = wy,
                isUnderground = isUnderground,
                dungeonId = if (isUnderground) activeDungeon?.id else null,
                item = item,
                count = count,
                spawnTime = elapsedTime
            )
        )
        if (worldDrops.size > 64) worldDrops.removeAt(0)
        if (multiplayerRole == MultiplayerRole.HOST) {
            broadcastDropsSync()
        }
    }

    private fun giveItemWithFeedback(
        item: SurvivalItemType,
        count: Int,
        dropX: Float = snakePoints.firstOrNull()?.x ?: 0f,
        dropY: Float = snakePoints.firstOrNull()?.y ?: 0f
    ) {
        val added = SurvivalInventoryHelper.addItem(inventory, currentInventoryCapacity(), item, count)
        val overflow = count - added
        if (overflow > 0) {
            spawnGroundDrop(item, overflow, dropX, dropY)
            showNotice("Рюкзак полон!", "${item.titleRu} x$overflow упало на землю", Color(0xFFE8A838))
        }
    }

    private fun addXp(amount: Int) {
        xp += amount
        var req = xpNeeded(level)
        while (xp >= req) {
            xp -= req
            level++
            coins += 10
            hp = maxHpValue()
            showNotice("Уровень $level!", "Макс. длина +4 • Здоровье восстановлено", Color(0xFF4F9D7A))
            soundEngine.playDiscovery()
            req = xpNeeded(level)
        }
    }

    private fun xpNeeded(lvl: Int): Int = 80 + (lvl - 1) * 45

    private fun currentEquipBonuses(): ComputedEquipmentBonuses {
        val base = SurvivalInventoryHelper.computeEquipmentBonuses(
            equipment = equipment,
            inventory = inventory,
            mageLevel = evoLvl("magic_arcane")
        )
        val extraPhysDef = evoLvl("phys_vitality") * 0.05f
        val extraMagDef = evoLvl("magic_affinity") * 0.08f
        val extraMining = evoLvl("body_coil") * 0.18f
        val extraRare = evoLvl("exp_treasure") * 0.12f
        val dungeonDmgBoost = if (isUnderground) 1f + evoLvl("exp_delver") * 0.14f else 1f
        return base.copy(
            physicalDefense = (base.physicalDefense + extraPhysDef).coerceIn(0f, 0.80f),
            magicDefense = (base.magicDefense + extraMagDef).coerceIn(0f, 0.80f),
            miningMultiplier = (base.miningMultiplier + extraMining).coerceIn(1f, 3.2f),
            attackDamage = base.attackDamage * dungeonDmgBoost,
            magicDamage = base.magicDamage * dungeonDmgBoost,
            rareDropBonus = base.rareDropBonus + extraRare
        )
    }

    private fun maxHpValue(): Float =
        100f + evoLvl("phys_vitality") * 20f + currentEquipBonuses().maxHpBonus

    private fun maxSnakeLengthValue(): Int {
        val bodyBonus = evoLvl("body_crush") * 5
        val expBonus = evoLvl("exp_cartography") * 3
        return 24 + (level - 1) * 4 + bodyBonus + expBonus
    }

    private fun questRewardSkinFor(id: String): String? = when (id) {
        "gather_wood" -> "forest_ranger"
        "gather_mushrooms" -> "spore_guard"
        "explore_biomes" -> "horizon_scout"
        "build_walls" -> "architect_gold"
        "craft_workbench" -> "forge_artisan"
        "visit_cave" -> "cave_delver"
        "tame_pet" -> "beast_tamer"
        "find_ruins" -> "treasure_baron"
        else -> null
    }

    private fun questBonusItemFor(id: String): Pair<SurvivalItemType, Int>? = when (id) {
        "gather_wood" -> SurvivalItemType.TORCH to 4
        "gather_mushrooms" -> SurvivalItemType.HEALING_POTION to 2
        "explore_biomes" -> SurvivalItemType.BERRY_PIE to 2
        "build_walls" -> SurvivalItemType.WOOD_WALL to 4
        "craft_workbench" -> SurvivalItemType.IRON_INGOT to 3
        "visit_cave" -> SurvivalItemType.LANTERN to 2
        "tame_pet" -> SurvivalItemType.BERRY to 8
        "find_ruins" -> SurvivalItemType.PRISM_SHARD to 2
        else -> null
    }

    private fun advanceQuest(id: String, delta: Int, absolute: Int? = null) {
        if (id in completedQuests) return
        val next = absolute ?: ((questProgress[id] ?: 0) + delta)
        questProgress[id] = next
        cachedQuests = null
        val def = buildQuests().firstOrNull { it.id == id } ?: return
        if (next >= def.target) {
            completedQuests.add(id)
            cachedQuests = null
            coins += def.rewardCoins
            addXp(def.rewardXp)
            def.rewardSkinId?.let { skinId ->
                onSpecialSkinUnlocked?.invoke(skinId)
            }
            if (def.rewardItem != null && def.rewardItemCount > 0) {
                giveItemWithFeedback(def.rewardItem, def.rewardItemCount)
            }
            val bonusSuffix = if (def.rewardSkinId != null) " • Скин открыт!" else ""
            showNotice("Задание выполнено!", "${def.titleRu} (+${def.rewardCoins} монет$bonusSuffix)", Color(0xFFFFD54F))
        }
    }

    private fun buildQuests(): List<SurvivalQuest> {
        cachedQuests?.let { return it }
        val built = listOf(
            questItem("gather_wood", "Лесоруб", "Собрать 20 древесины", 20, 15, 40),
            questItem("gather_mushrooms", "Грибник", "Найти 3 гриба", 3, 12, 30),
            questItem("explore_biomes", "Первооткрыватель", "Открыть 3 биома", 3, 20, 50),
            questItem("build_walls", "Первая база", "Построить 4 элемента базы", 4, 20, 45),
            questItem("craft_workbench", "Мастерская", "Создать верстак", 1, 25, 50),
            questItem("visit_cave", "Исследователь глубин", "Войти в подземелье", 1, 25, 50),
            questItem("tame_pet", "Друг зверей", "Приручить животное", 1, 30, 60),
            questItem("find_ruins", "Искатель кладов", "Открыть сундук с сокровищами", 1, 35, 70)
        )
        cachedQuests = built
        return built
    }

    private fun questItem(id: String, t: String, d: String, target: Int, coins: Int, xp: Int): SurvivalQuest {
        val prog = (questProgress[id] ?: 0).coerceAtMost(target)
        val bonus = questBonusItemFor(id)
        return SurvivalQuest(
            id = id,
            titleRu = t,
            descriptionRu = d,
            target = target,
            progress = prog,
            rewardCoins = coins,
            rewardXp = xp,
            completed = id in completedQuests,
            rewardSkinId = questRewardSkinFor(id),
            rewardItem = bonus?.first,
            rewardItemCount = bonus?.second ?: 0
        )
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
        val moving = touchSpeedRamp > 0.08f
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

    private fun targetWeatherIntensity(w: WeatherType): Float = when (w) {
        WeatherType.CLEAR -> 0f
        WeatherType.OVERCAST, WeatherType.LIGHT_WIND -> 0.42f
        WeatherType.LIGHT_SNOW -> 0.52f
        WeatherType.RAIN, WeatherType.FOG, WeatherType.SNOW, WeatherType.STRONG_WIND -> 0.78f
        WeatherType.HEAVY_RAIN, WeatherType.THUNDERSTORM, WeatherType.STORM, WeatherType.BLIZZARD, WeatherType.SANDSTORM, WeatherType.MAGIC_RAIN -> 1.0f
    }

    private fun advanceWeatherForCurrentBiome() {
        val biome = currentBiomeAtHead()
        val prevWeather = weather
        val r = random.nextFloat()
        weather = when {
            isUnderground -> WeatherType.CLEAR
            biome == BiomeType.DESERT -> when {
                r < 0.25f -> WeatherType.SANDSTORM
                r < 0.45f -> WeatherType.STRONG_WIND
                r < 0.62f -> WeatherType.LIGHT_WIND
                else -> WeatherType.CLEAR
            }
            biome == BiomeType.ICE_LANDS -> when {
                r < 0.24f -> WeatherType.BLIZZARD
                r < 0.48f -> WeatherType.SNOW
                r < 0.68f -> WeatherType.LIGHT_SNOW
                r < 0.82f -> WeatherType.OVERCAST
                else -> WeatherType.CLEAR
            }
            biome == BiomeType.TOXIC_SWAMPS || biome == BiomeType.CORAL_REEF -> when {
                r < 0.26f -> WeatherType.FOG
                r < 0.50f -> WeatherType.RAIN
                r < 0.68f -> WeatherType.HEAVY_RAIN
                r < 0.80f -> WeatherType.THUNDERSTORM
                else -> WeatherType.OVERCAST
            }
            biome == BiomeType.ENCHANTED_FOREST || biome == BiomeType.MUSHROOM_WASTES || biome == BiomeType.LAVENDER_FIELDS || biome == BiomeType.CHERRY_BLOSSOM || biome == BiomeType.BAMBOO_GROVE -> when {
                r < 0.26f -> WeatherType.MAGIC_RAIN
                r < 0.46f -> WeatherType.FOG
                r < 0.64f -> WeatherType.LIGHT_WIND
                r < 0.78f -> WeatherType.OVERCAST
                else -> WeatherType.CLEAR
            }
            biome == BiomeType.SULFUR_SPRINGS -> when {
                r < 0.40f -> WeatherType.FOG
                r < 0.62f -> WeatherType.OVERCAST
                r < 0.78f -> WeatherType.LIGHT_WIND
                else -> WeatherType.CLEAR
            }
            biome == BiomeType.FIRE_LANDS || biome == BiomeType.DARK_WASTES -> when {
                r < 0.25f -> WeatherType.STRONG_WIND
                r < 0.45f -> WeatherType.THUNDERSTORM
                r < 0.65f -> WeatherType.FOG
                else -> WeatherType.OVERCAST
            }
            else -> when {
                r < 0.16f -> WeatherType.RAIN
                r < 0.28f -> WeatherType.HEAVY_RAIN
                r < 0.38f -> WeatherType.THUNDERSTORM
                r < 0.52f -> WeatherType.LIGHT_WIND
                r < 0.62f -> WeatherType.STRONG_WIND
                r < 0.74f -> WeatherType.OVERCAST
                r < 0.82f -> WeatherType.FOG
                else -> WeatherType.CLEAR
            }
        }

        val head = gridHeadPos()
        val headBiome = currentBiomeAtHead()
        if (prevWeather.isRainy() && !weather.isRainy()) {
            when (headBiome) {
                BiomeType.DARK_WASTES -> spawnBonusNodeNear(head, ResourceNodeType.DEAD_BRANCH, SurvivalItemType.PALE_ROOT)
                BiomeType.ICE_LANDS -> spawnBonusNodeNear(head, ResourceNodeType.ICE_SHARD, SurvivalItemType.ICE)
                BiomeType.CRYSTAL_CAVES -> spawnBonusNodeNear(head, ResourceNodeType.APPLE_DROP, SurvivalItemType.CRYSTAL_APPLE)
                BiomeType.TOXIC_SWAMPS -> spawnBonusNodeNear(head, ResourceNodeType.APPLE_DROP, SurvivalItemType.SWAMP_FRUIT)
                BiomeType.FIRE_LANDS -> spawnBonusNodeNear(head, ResourceNodeType.ASH_ROCK, SurvivalItemType.ASH_WOOD)
                BiomeType.SKY_ISLANDS -> spawnBonusNodeNear(head, ResourceNodeType.CELESTIAL_FLOWER, SurvivalItemType.SKY_FRUIT)
                else -> spawnBonusNodeNear(head, ResourceNodeType.MUSHROOM_PICK, SurvivalItemType.MUSHROOM)
            }
        } else if (prevWeather.isSnowy() && !weather.isSnowy()) {
            spawnBonusNodeNear(head, ResourceNodeType.ICE_SHARD, SurvivalItemType.FROST_CRYSTAL)
        } else if (prevWeather == WeatherType.MAGIC_RAIN && weather != WeatherType.MAGIC_RAIN) {
            if (headBiome == BiomeType.ENCHANTED_FOREST || headBiome == BiomeType.LAVENDER_FIELDS || headBiome == BiomeType.MUSHROOM_WASTES) {
                spawnBonusNodeNear(head, ResourceNodeType.RARE_HERB, SurvivalItemType.MAGIC_ESSENCE)
            } else {
                spawnBonusNodeNear(head, ResourceNodeType.APPLE_DROP, SurvivalEcosystems.pickBiomeAppleItem(headBiome, random.nextFloat()))
            }
        }
    }

    private fun pickWeightedMeteoriteSize(): Int {
        val roll = random.nextFloat()
        return when {
            roll < 0.48f -> 2
            roll < 0.76f -> 3
            roll < 0.92f -> 4
            else -> 5
        }
    }

    private fun triggerMeteoriteFallNear(head: GridPos) {
        val size = pickWeightedMeteoriteSize()
        for (attempt in 0..24) {
            val dx = random.nextInt(-15, 16)
            val dy = random.nextInt(-15, 16)
            val distFromHead = hypot(dx.toFloat(), dy.toFloat())
            if (distFromHead < 6.5f) continue
            val gx = head.x + dx
            val gy = head.y + dy
            if (hypot((gx + size * 0.5f), (gy + size * 0.5f)) < 7.5f) continue

            var areaClear = true
            for (oy in -1..size) {
                for (ox in -1..size) {
                    val tx = gx + ox
                    val ty = gy + oy
                    val nAt = world.getNodeAt(tx, ty, false)
                    val criticalNeighbor = nAt?.type == ResourceNodeType.EVOLUTION_SHRINE ||
                        nAt?.type == ResourceNodeType.UNDERGROUND_ENTRANCE ||
                        world.getSurfaceCabinForTile(tx, ty) != null ||
                        world.isInsideCabinClearing(tx, ty) ||
                        world.hasFloorAt(tx, ty, false) ||
                        world.getSurfaceStructureInfoAt(tx, ty) != null
                    if (criticalNeighbor) {
                        areaClear = false
                        break
                    }
                    if (ox in 0 until size && oy in 0 until size) {
                        if (world.isMovementBlocked(tx, ty, false) ||
                            nAt != null ||
                            snakePoints.any { hypot(it.x - tx, it.y - ty) < 2.5f }
                        ) {
                            areaClear = false
                            break
                        }
                    }
                }
                if (!areaClear) break
            }
            if (areaClear) {
                val ev = FallingMeteoriteEvent(
                    id = "mf_${System.nanoTime()}",
                    startX = gx - 9f,
                    startY = gy - 15f,
                    targetGx = gx,
                    targetGy = gy,
                    sizeTiles = size,
                    elapsedSec = 0f,
                    durationSec = 0.95f
                )
                fallingMeteorites.add(ev)
                showNotice("Упал метеорит!", "Где-то неподалёку упал метеорит!", Color(0xFFFF8C42))
                if (multiplayerRole == MultiplayerRole.HOST) {
                    broadcastWorldEvent(JSONObject().apply {
                        put("type", "WORLD_EVENT")
                        put("kind", "meteor_fall")
                        put("id", ev.id)
                        put("sx", ev.startX.toDouble())
                        put("sy", ev.startY.toDouble())
                        put("gx", gx)
                        put("gy", gy)
                        put("sz", size)
                    })
                }
                return
            }
        }
    }

    private fun triggerSafeNaturalLightningStrike() {
        val head = snakePoints.firstOrNull() ?: return
        val gHead = GridPos(head.x.roundToInt(), head.y.roundToInt())
        val allHeads = buildList {
            add(head)
            remotePlayersMap.values.filter { !it.isUnderground }.mapNotNull { it.snakePoints.firstOrNull() }.forEach { add(it) }
        }
        var targetX: Int? = null
        var targetY: Int? = null
        for (attempt in 0..24) {
            val sx = gHead.x + random.nextInt(-14, 15)
            val sy = gHead.y + random.nextInt(-14, 15)
            val tooClose = allHeads.any { hypot(it.x - sx, it.y - sy) < 6.5f }
            if (tooClose) continue
            if (world.hasFloorAt(sx, sy, false) || world.getStructureAt(sx, sy, false) != null || world.isInsideCabinClearing(sx, sy)) continue
            val packed = (sx.toLong() shl 32) or (sy.toLong() and 0xFFFFFFFFL)
            val lastHit = lightningTileCooldowns[packed] ?: -99f
            if (elapsedTime - lastHit < 12f) continue
            lightningTileCooldowns[packed] = elapsedTime
            targetX = sx
            targetY = sy
            break
        }
        val sx = targetX ?: return
        val sy = targetY ?: return
        if (lightningTileCooldowns.size > 80) {
            lightningTileCooldowns.entries.removeIf { elapsedTime - it.value > 40f }
        }
        val sSeed = random.nextInt()
        lightningFlashAlpha = 0.72f
        lightningSeed = sSeed
        screenShakeMagnitude = maxOf(screenShakeMagnitude, 0.14f)
        val boltId = "lb_${System.nanoTime()}"
        worldLightningBolts.add(
            WorldLightningBolt(
                id = boltId,
                gx = sx,
                gy = sy,
                seed = sSeed,
                remainingSec = 0.44f,
                maxSec = 0.44f
            )
        )
        soundEngine.playBossAttack()
        spawnBurst(sx.toFloat(), sy.toFloat(), Color(0xFFB5ECFF), 12)
        if (multiplayerRole == MultiplayerRole.HOST) {
            broadcastWorldEvent(JSONObject().apply {
                put("type", "WORLD_EVENT")
                put("kind", "lightning")
                put("id", boltId)
                put("gx", sx)
                put("gy", sy)
                put("seed", sSeed)
            })
        }

        val nearbyNodes = world.getNodesInArea(sx - 1, sx + 1, sy - 1, sy + 1, false)
        val hitTree = nearbyNodes.firstOrNull { it.type.isTree && !it.looted && !it.isScorched }
        if (hitTree != null) {
            val scorched = hitTree.copy(isScorched = true)
            applyNodeMutation(scorched)
            spawnBurst(hitTree.centerX(), hitTree.centerY(), Color(0xFFFF7A3B), 10)
        }
    }

    private fun tickWorldVisualEvents(dt: Float) {
        for (i in fallingMeteorites.lastIndex downTo 0) {
            val mf = fallingMeteorites[i]
            val nextT = mf.elapsedSec + dt
            if (nextT >= mf.durationSec) {
                fallingMeteorites.removeAt(i)
                val cx = mf.targetGx + (mf.sizeTiles - 1) * 0.5f
                val cy = mf.targetGy + (mf.sizeTiles - 1) * 0.5f
                val impId = "mi_${mf.id}"
                meteorImpacts.add(
                    MeteorImpactEffect(
                        id = impId,
                        cx = cx,
                        cy = cy,
                        sizeTiles = mf.sizeTiles,
                        remainingSec = 1.6f,
                        maxSec = 1.6f
                    )
                )
                screenShakeMagnitude = maxOf(screenShakeMagnitude, 0.25f + mf.sizeTiles * 0.14f)
                soundEngine.playBossAttack()
                spawnBurst(cx, cy, Color(0xFFFF7B29), 18 + mf.sizeTiles * 4)
                if (multiplayerRole != MultiplayerRole.CLIENT) {
                    if (multiplayerRole == MultiplayerRole.HOST) {
                        broadcastWorldEvent(JSONObject().apply {
                            put("type", "WORLD_EVENT")
                            put("kind", "meteor_impact")
                            put("id", impId)
                            put("cx", cx.toDouble())
                            put("cy", cy.toDouble())
                            put("sz", mf.sizeTiles)
                        })
                    }
                    val craterId = "crater_${mf.targetGx}_${mf.targetGy}_${mf.sizeTiles}_${System.nanoTime()}"
                    val craterNode = ResourceNode(
                        id = craterId,
                        gx = mf.targetGx,
                        gy = mf.targetGy,
                        isUnderground = false,
                        type = ResourceNodeType.METEOR_CRATER,
                        sizeTiles = mf.sizeTiles,
                        sizeW = mf.sizeTiles,
                        sizeH = mf.sizeTiles,
                        spawnTimeSec = elapsedTime
                    )
                    world.dynamicNodes[craterId] = craterNode
                    val metId = "met_${mf.targetGx}_${mf.targetGy}_${mf.sizeTiles}_${System.nanoTime()}"
                    val node = ResourceNode(
                        id = metId,
                        gx = mf.targetGx,
                        gy = mf.targetGy,
                        isUnderground = false,
                        type = ResourceNodeType.METEORITE,
                        subtypeItem = SurvivalItemType.IRON_ORE,
                        sizeTiles = mf.sizeTiles,
                        sizeW = mf.sizeTiles,
                        sizeH = mf.sizeTiles,
                        spawnTimeSec = elapsedTime
                    )
                    world.dynamicNodes[metId] = node
                    if (multiplayerRole == MultiplayerRole.HOST) {
                        broadcastNodeDelta(craterNode)
                        broadcastNodeDelta(node)
                    }
                }
            } else {
                fallingMeteorites[i] = mf.copy(elapsedSec = nextT)
            }
        }
        for (i in meteorImpacts.lastIndex downTo 0) {
            val imp = meteorImpacts[i]
            val rem = imp.remainingSec - dt
            if (rem <= 0f) meteorImpacts.removeAt(i) else meteorImpacts[i] = imp.copy(remainingSec = rem)
        }
        for (i in worldLightningBolts.lastIndex downTo 0) {
            val lb = worldLightningBolts[i]
            val rem = lb.remainingSec - dt
            if (rem <= 0f) worldLightningBolts.removeAt(i) else worldLightningBolts[i] = lb.copy(remainingSec = rem)
        }
        for (i in teleportEffects.lastIndex downTo 0) {
            val te = teleportEffects[i]
            val rem = te.remainingSec - dt
            if (rem <= 0f) teleportEffects.removeAt(i) else teleportEffects[i] = te.copy(remainingSec = rem)
        }
    }

    private fun triggerRandomWorldEvent() {
        if (isUnderground) return
        val head = gridHeadPos()
        val biome = currentBiomeAtHead()
        when (random.nextInt(4)) {
            0 -> {
                triggerMeteoriteFallNear(head)
            }
            1 -> {
                spawnBonusNodeNear(head, ResourceNodeType.CHEST_GOLDEN, null)
                showNotice("Странный сундук", "Поблизости появился тайник", Color(0xFFFFD54F))
            }
            2 -> {
                spawnBonusNodeNear(head, ResourceNodeType.APPLE_DROP, SurvivalEcosystems.pickBiomeAppleItem(biome, random.nextFloat()))
            }
            else -> {
                val mx = head.x + random.nextInt(-8, 9)
                val my = head.y + random.nextInt(-8, 9)
                if (!world.hasFloorAt(mx, my, false) && !world.isMovementBlocked(mx, my, false)) {
                    val mId = "m_${System.nanoTime()}"
                    world.merchants[mId] = world.createMerchant(mId, mx, my, biome, random)
                    showNotice("Прибыл торговец!", "Рядом замечен странствующий купец", Color(0xFFF5BE3B))
                }
            }
        }
    }

    private fun spawnBonusNodeNear(head: GridPos, type: ResourceNodeType, item: SurvivalItemType?) {
        for (attempt in 0..16) {
            val nx = head.x + random.nextInt(-9, 10)
            val ny = head.y + random.nextInt(-9, 10)
            if (!world.hasFloorAt(nx, ny, isUnderground) &&
                !world.isInsideCabinClearing(nx, ny) &&
                !world.isMovementBlocked(nx, ny, isUnderground, activeDungeon) &&
                world.getNodeAt(nx, ny, isUnderground, activeDungeon) == null
            ) {
                val id = world.keyAt(isUnderground, nx, ny)
                val bonusNode = ResourceNode(id, nx, ny, isUnderground, type, item, spawnTimeSec = elapsedTime)
                world.dynamicNodes[id] = bonusNode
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
        val wEff = weatherIntensity.coerceIn(0f, 1f)
        val wType = if (wEff > 0.01f && visualWeather != WeatherType.CLEAR) visualWeather else weather
        val isPrecip = wType != WeatherType.CLEAR && wEff > 0.01f
        val spawnChance = when {
            isPrecip && (wType == WeatherType.HEAVY_RAIN || wType == WeatherType.THUNDERSTORM || wType == WeatherType.BLIZZARD) -> 0.30f + 0.42f * wEff
            isPrecip -> 0.25f + 0.25f * wEff
            else -> 0.30f
        }
        val maxParts = if (isPrecip) (42 + (26 * wEff).toInt()) else 42
        if (activeParticles.size < maxParts && random.nextFloat() < spawnChance) {
            val (vx, vy, color) = when (wType) {
                WeatherType.RAIN -> Triple(-1.0f, 4.2f, Color(0xFF81D4FA))
                WeatherType.HEAVY_RAIN, WeatherType.THUNDERSTORM, WeatherType.STORM -> Triple(-1.8f, 5.8f, Color(0xFF70C8FA))
                WeatherType.LIGHT_SNOW -> Triple(0.35f, 1.1f, Color(0xFFF2FAFF))
                WeatherType.SNOW -> Triple(0.6f, 1.6f, Color.White)
                WeatherType.BLIZZARD -> Triple(2.6f, 2.2f, Color(0xFFE6F6FF))
                WeatherType.LIGHT_WIND -> Triple(1.4f, 0.25f, Color(0xFFD6F0D6))
                WeatherType.STRONG_WIND -> Triple(3.2f, 0.35f, Color(0xFFCDE8E0))
                WeatherType.FOG -> Triple(0.35f, 0.08f, Color(0xFFD8E4EE))
                WeatherType.SANDSTORM -> Triple(3.2f, 0.25f, Color(0xFFF2C26B))
                WeatherType.MAGIC_RAIN -> Triple(0.15f, 2.5f, Color(0xFFD8A8FF))
                else -> if (isUnderground && activeDungeon != null) {
                    Triple((random.nextFloat() - 0.5f) * 0.3f, -0.35f, activeDungeon!!.type.accentColor)
                } else if (currentDayPhase() == DayPhase.NIGHT || currentDayPhase() == DayPhase.EVENING) {
                    Triple((random.nextFloat() - 0.5f) * 0.4f, -0.35f, Color(0xFFFFEE88))
                } else {
                    Triple((random.nextFloat() - 0.5f) * 0.4f, -0.2f, currentBiomeAtHead().particleColor)
                }
            }
            val pAlpha = if (isPrecip) (0.65f * wEff).coerceIn(0.08f, 0.65f) else 0.65f
            activeParticles.add(
                FloatingParticle(
                    worldX = cameraX + (random.nextFloat() - 0.5f) * 18f,
                    worldY = cameraY + (random.nextFloat() - 0.5f) * 20f,
                    vx = vx,
                    vy = vy,
                    radius = 0.06f + random.nextFloat() * 0.07f,
                    color = color,
                    alpha = pAlpha,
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
        timeOfDaySec < 30f -> DayPhase.DAWN
        timeOfDaySec < 65f -> DayPhase.MORNING
        timeOfDaySec < 135f -> DayPhase.DAY
        timeOfDaySec < 165f -> DayPhase.SUNSET
        timeOfDaySec < 195f -> DayPhase.EVENING
        else -> DayPhase.NIGHT
    }

    private fun computeSkyLighting(): Pair<Float, Color> {
        if (isUnderground) return 0.68f to Color(0xFF0A0E1B)
        // Smooth keyframes over 240s cycle: Dawn(0..30), Morning(30..65), Day(65..135), Sunset(135..165), Evening(165..195), Night(195..240)
        val t = timeOfDaySec
        data class Keyframe(val sec: Float, val dark: Float, val tint: Color)
        val keys = listOf(
            Keyframe(0f, 0.42f, Color(0xFF141838)),
            Keyframe(20f, 0.15f, Color(0xFFFFB27A)),
            Keyframe(45f, 0.03f, Color(0xFFFFEBC8)),
            Keyframe(75f, 0.00f, Color(0x00000000)),
            Keyframe(130f, 0.00f, Color(0x00000000)),
            Keyframe(152f, 0.22f, Color(0xFFE8704A)),
            Keyframe(178f, 0.42f, Color(0xFF282052)),
            Keyframe(202f, 0.62f, Color(0xFF0A1024)),
            Keyframe(225f, 0.62f, Color(0xFF0A1024)),
            Keyframe(240f, 0.42f, Color(0xFF141838))
        )
        for (i in 0 until keys.lastIndex) {
            val a = keys[i]
            val b = keys[i + 1]
            if (t <= b.sec) {
                val u = ((t - a.sec) / (b.sec - a.sec).coerceAtLeast(1f)).coerceIn(0f, 1f)
                val smooth = u * u * (3f - 2f * u)
                val dark = a.dark + (b.dark - a.dark) * smooth
                val weatherOvercast = if (visualWeather == WeatherType.OVERCAST || visualWeather.isRainy() || visualWeather == WeatherType.THUNDERSTORM) {
                    0.12f * weatherIntensity
                } else 0f
                val tint = androidx.compose.ui.graphics.lerp(a.tint, b.tint, smooth)
                return (dark + weatherOvercast).coerceIn(0f, 0.72f) to tint
            }
        }
        return 0f to Color.Transparent
    }

    private fun discoveryRadius(): Int {
        val expCart = evoLvl("exp_cartography")
        return 9 + expCart * 2 + currentEquipBonuses().discoveryRadiusBonus
    }

    private fun currentInventoryCapacity(): Int =
        SurvivalInventoryHelper.effectiveCapacity(inventory, evoLvl("exp_delver"), 20)

    private fun storageCapacity(): Int {
        val extraChests = world.structures.values.sumOf {
            when {
                it.type == SurvivalItemType.IMPROVED_CHEST -> 8
                it.type.isChestTile -> 4
                else -> 0
            }
        }
        return (24 + extraChests).coerceAtMost(64)
    }

    private fun hasColdProtection(): Boolean =
        buffs.coldShieldRemainingSec > 0f ||
            currentEquipBonuses().hasColdShield ||
            SurvivalInventoryHelper.countItem(inventory, SurvivalItemType.PROTECTIVE_AMULET) > 0

    private fun hasHeatProtection(): Boolean =
        currentEquipBonuses().hasHeatShield || hasColdProtection()

    private fun findNearestAccessibleStructure(
        head: SnakePoint,
        predicate: (SurvivalItemType) -> Boolean
    ): PlacedStructure? {
        val gx = head.x.roundToInt()
        val gy = head.y.roundToInt()
        var best: PlacedStructure? = null
        var bestDist = Float.MAX_VALUE
        for (dy in -2..2) {
            for (dx in -2..2) {
                val st = world.getStructureAt(gx + dx, gy + dy, isUnderground, activeDungeon?.id) ?: continue
                if (!predicate(st.type)) continue
                val d = hypot(st.gx - head.x, st.gy - head.y)
                if (d <= 2.45f && d < bestDist &&
                    world.hasLineOfSight(head.x, head.y, st.gx.toFloat(), st.gy.toFloat(), isUnderground, activeDungeon)
                ) {
                    best = st
                    bestDist = d
                }
            }
        }
        return best
    }

    private fun isNearStructureType(head: GridPos, type: SurvivalItemType): Boolean =
        findNearestAccessibleStructure(SnakePoint(head.x.toFloat(), head.y.toFloat())) { it == type } != null

    private fun findNearestMerchant(head: SnakePoint): MerchantNpc? {
        if (isUnderground) return null
        return world.merchants.values.firstOrNull {
            hypot(it.gx - head.x, it.gy - head.y) <= 2.3f &&
                world.hasLineOfSight(head.x, head.y, it.gx.toFloat(), it.gy.toFloat(), false, null)
        }
    }

    private fun computeContextActionLabel(head: SnakePoint): String? {
        if (isUnderground && activeDungeon != null) {
            val d = activeDungeon!!
            val nearEnemy = d.enemies.firstOrNull {
                hypot(it.x - head.x, it.y - head.y) <= 2.55f &&
                    world.hasLineOfSight(head.x, head.y, it.x, it.y, true, d)
            }
            if (nearEnemy != null) return "Ударить (${nearEnemy.kind.titleRu})"
            val note = d.clueNotes
                .filter { hypot(it.gx - head.x, it.gy - head.y) <= 1.75f && world.hasLineOfSight(head.x, head.y, it.gx.toFloat(), it.gy.toFloat(), true, d) }
                .minByOrNull { hypot(it.gx - head.x, it.gy - head.y) }
            if (note != null) return "Прочитать: ${note.titleRu}"
            val pEl = d.puzzleElements
                .filter {
                    it.kind in setOf("lever", "rail_switch", "mushroom_node", "mirror", "rune_plate", "valve") &&
                        hypot(it.gx - head.x, it.gy - head.y) <= 1.75f &&
                        world.hasLineOfSight(head.x, head.y, it.gx.toFloat(), it.gy.toFloat(), true, d)
                }
                .minByOrNull { hypot(it.gx - head.x, it.gy - head.y) }
            if (pEl != null) return if (pEl.label.isNotEmpty()) pEl.label else "Механизм"
        }
        if (!isUnderground) {
            val nearDunEnemy = findNearestSurfaceDungeonEnemy(head, 2.75f)
            if (nearDunEnemy != null) {
                val en = nearDunEnemy.first.let { surfaceDungeonEnemies[it.id]?.getOrNull(nearDunEnemy.second) }
                if (en != null) return "Ударить (${en.kind.titleRu})"
            }
            val nearCr = world.creatures.firstOrNull {
                !it.data.isUnderground &&
                    hypot(it.data.x - head.x, it.data.y - head.y) <= 2.3f &&
                    world.hasLineOfSight(head.x, head.y, it.data.x, it.data.y, false, null)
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
            if (hypot(n.gx - head.x, n.gy - head.y) > 2.15f) continue
            if (!world.hasLineOfSight(head.x, head.y, n.gx.toFloat(), n.gy.toFloat(), isUnderground, activeDungeon)) continue
            if (n.type == ResourceNodeType.EVOLUTION_SHRINE) {
                val bTitle = when (n.evolutionBranch) {
                    EvolutionBranch.PHYSICAL -> "Бастион силы"
                    EvolutionBranch.BODY -> "Алтарь змея"
                    EvolutionBranch.MAGIC -> "Магический источник"
                    EvolutionBranch.EXPLORATION -> "Обсерватория"
                    null -> "Место силы"
                }
                return if (n.id in completedTrialShrineIds) "$bTitle (изучено)" else "Испытание: $bTitle"
            }
            // Dungeons are now walk-in like surface cabins — no enter/exit button prompt needed!
        }

        if (findNearestAccessibleStructure(head) { it.isBedTile } != null) return "Спать до утра"
        if (findNearestAccessibleStructure(head) { it == SurvivalItemType.FURNACE } != null) return "Печь"
        if (findNearestAccessibleStructure(head) { it == SurvivalItemType.ANVIL } != null) return "Наковальня"
        if (findNearestAccessibleStructure(head) { it == SurvivalItemType.WORKBENCH } != null) return "Верстак"
        if (findNearestAccessibleStructure(head) { it == SurvivalItemType.CAMPFIRE } != null) return "Костёр"
        return null
    }

    private fun publishRenderState() {
        val head = snakePoints.firstOrNull() ?: SnakePoint(0f, 0f)
        val gHead = GridPos(head.x.roundToInt(), head.y.roundToInt())
        val previewPos = previewBuildGridPos()
        val visibleNodes = world.getNodesInArea(gHead.x - 13, gHead.x + 13, gHead.y - 15, gHead.y + 15, isUnderground, activeDungeon)
        val dId = activeDungeon?.id

        // Combine floor tiles first and upper structures after so Canvas renders cleanly in order
        val visibleFloors = world.floorStructures.values.filter {
            it.isUnderground == isUnderground &&
                (!isUnderground || dId == null || it.id.startsWith("$dId:")) &&
                abs(it.gx - gHead.x) <= 14 &&
                abs(it.gy - gHead.y) <= 16
        }
        val visibleUpperStructs = world.structures.values.filter {
            it.isUnderground == isUnderground &&
                (!isUnderground || dId == null || it.id.startsWith("$dId:")) &&
                abs(it.gx - gHead.x) <= 14 &&
                abs(it.gy - gHead.y) <= 16
        }
        val visibleStructs = visibleFloors + visibleUpperStructs

        val dismantleCandidateKey = if (isUnderground && dId != null) {
            "$dId:${previewPos.x}:${previewPos.y}"
        } else {
            world.keyAt(isUnderground, previewPos.x, previewPos.y)
        }
        val nearbyDismantleId = (world.structures[dismantleCandidateKey] ?: world.floorStructures[dismantleCandidateKey])?.id

        val equipBonuses = currentEquipBonuses()
        val compass = if (equipBonuses.hasCompass) {
            val targetNode = visibleNodes.firstOrNull {
                (it.type.chestTier != null && !it.looted) || it.type == ResourceNodeType.UNDERGROUND_ENTRANCE
            }
            if (targetNode != null) (targetNode.gx - head.x) to (targetNode.gy - head.y)
            else if (!isUnderground) (8f - head.x) to (-6f - head.y)
            else activeDungeon?.enemies?.firstOrNull()?.let { (it.x - head.x) to (it.y - head.y) }
        } else null

        var activeAltarBearing: Pair<Float, Float>? = null
        altarPointerTarget?.let { target ->
            val targetShrine = world.getNodeAt(target.x, target.y, false)
            if (targetShrine?.id in completedTrialShrineIds) {
                altarPointerTarget = null
            } else if (!isUnderground) {
                activeAltarBearing = (target.x - head.x) to (target.y - head.y)
            }
        }

        val dun = activeDungeon
        val visibleDungeons = if (isUnderground) emptyList() else {
            world.getVisibleWalkInDungeonsInArea(gHead.x - 38, gHead.x + 38, gHead.y - 42, gHead.y + 38)
        }
        val enemies = if (isUnderground && dun != null) {
            dun.enemies.toList()
        } else {
            visibleDungeons.flatMap { layout -> surfaceDungeonEnemies[layout.id].orEmpty() }
        }
        // STRICT Location-Gated Boss HP Bar: ONLY shown inside the dungeon boss arena / nearby & alive!
        val activeBoss = if (isUnderground && dun != null) {
            enemies.firstOrNull {
                it.kind.isBoss && it.hp > 0f &&
                    (dun.isInsideBossArena(gHead.x, gHead.y) || hypot(it.x - head.x, it.y - head.y) <= 10.5f)
            }
        } else {
            visibleDungeons.firstNotNullOfOrNull { layout ->
                val list = surfaceDungeonEnemies[layout.id] ?: return@firstNotNullOfOrNull null
                val insideArena = gHead in layout.bossArenaTiles || gHead in layout.floorPositions
                if (!insideArena) return@firstNotNullOfOrNull null
                list.firstOrNull {
                    it.kind.isBoss && it.hp > 0f &&
                        (gHead in layout.bossArenaTiles || hypot(it.x - head.x, it.y - head.y) <= 11.5f)
                }
            }
        }

        val visibleDrops = worldDrops.filter {
            it.isUnderground == isUnderground &&
                (!isUnderground || dId == null || it.dungeonId == dId) &&
                abs(it.x - head.x) <= 14f &&
                abs(it.y - head.y) <= 16f
        }

        val roomLabel = when (multiplayerRole) {
            MultiplayerRole.HOST -> if (isOnlineSession) {
                "Сервер $mpRoomId (${1 + remotePlayersMap.size}/${LanProtocol.MAX_PLAYERS})"
            } else {
                "Хост • ${_lobbyState.value.hostIpDisplay}:$mpHostPort (${1 + remotePlayersMap.size}/${LanProtocol.MAX_PLAYERS})"
            }
            MultiplayerRole.CLIENT -> if (isOnlineSession) {
                "Онлайн $mpRoomId (${1 + remotePlayersMap.size}/${LanProtocol.MAX_PLAYERS})"
            } else {
                "Сеть • ${1 + remotePlayersMap.size}/${LanProtocol.MAX_PLAYERS}"
            }
            MultiplayerRole.SOLO -> null
        }

        val (skyDarkness, skyTint) = computeSkyLighting()
        val visibleCabins = if (isUnderground) emptyList() else {
            world.getVisibleCabinsInArea(gHead.x - 14, gHead.x + 14, gHead.y - 16, gHead.y + 16)
        }

        val interpolatedRemotes = if (multiplayerRole != MultiplayerRole.SOLO) {
            remoteInterpolator.sampleInterpolated()
        } else emptyList()

        val minimapNeedsRefresh = lastMinimapHead != gHead ||
            lastMinimapUnderground != isUnderground ||
            minimapRefreshTimer >= 0.30f ||
            cachedMinimapPoints.isEmpty()
        if (minimapNeedsRefresh) {
            minimapRefreshTimer = 0f
            lastMinimapHead = gHead
            lastMinimapUnderground = isUnderground
            cachedMinimapPoints = world.buildMinimapSnapshot(
                centerGx = gHead.x,
                centerGy = gHead.y,
                isUnderground = isUnderground,
                activeDungeon = dun,
                radiusTiles = 28,
                remotePlayers = interpolatedRemotes.filter { it.dungeonId == dun?.id },
                enemies = enemies
            )
        }

        _renderState.value = SurvivalRenderState(
            isActive = true,
            isPaused = isPaused,
            hideHud = false,
            snakePoints = snakePoints.toList(),
            snakeSegments = snakePoints.map { GridPos(it.x.roundToInt(), it.y.roundToInt()) },
            headAngleRad = headAngleRad,
            direction = SurvivalMovementEngine.angleToNearestCardinal(headAngleRad),
            snakeLength = snakePoints.size,
            maxSnakeLength = maxSnakeLengthValue(),
            growthAnimTimer = growthAnimTimer,
            swallowedPulses = swallowedPulses.toList(),
            isReversing = isReversing,
            isMoving = touchSpeedRamp > 0.04f,
            touchTargetWorld = lastTouchWorldPoint,
            cameraX = cameraX,
            cameraY = cameraY,
            elapsedTime = elapsedTime,
            isUnderground = isUnderground,
            currentDungeonType = dun?.type,
            dungeonWidth = dun?.width ?: 0,
            dungeonHeight = dun?.height ?: 0,
            dungeonTiles = if (isUnderground && dun != null) {
                val secCount = dun.openedSecretTiles.size
                if (cachedDungeonTilesId != dun.id ||
                    cachedDungeonTilesSecretCount != secCount ||
                    cachedDungeonTilesPuzzleSolved != dun.puzzleSolved
                ) {
                    cachedDungeonTilesId = dun.id
                    cachedDungeonTilesSecretCount = secCount
                    cachedDungeonTilesPuzzleSolved = dun.puzzleSolved
                    cachedDungeonTilesList = dun.tiles.toList()
                }
                cachedDungeonTilesList
            } else {
                emptyList()
            },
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
            equipment = equipment.toMap(),
            equipmentBonuses = equipBonuses,
            craftHoldingSlot = craftHoldingSlot,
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
            buildPreviewValid = buildModeItem != null && canPlaceAt(previewPos, buildModeItem),
            openPanel = openPanel,
            nearWorkbench = findNearestAccessibleStructure(head) { it == SurvivalItemType.WORKBENCH } != null,
            nearCampfire = findNearestAccessibleStructure(head) { it == SurvivalItemType.CAMPFIRE } != null,
            nearFurnace = findNearestAccessibleStructure(head) { it == SurvivalItemType.FURNACE } != null,
            nearAnvil = findNearestAccessibleStructure(head) { it == SurvivalItemType.ANVIL } != null,
            nearChest = findNearestAccessibleStructure(head) { it.isChestTile } != null,
            nearBed = findNearestAccessibleStructure(head) { it.isBedTile } != null,
            nearMerchant = findNearestMerchant(head),
            activeFurnaceId = activeFurnaceId,
            activeFurnaceState = activeFurnaceId?.let { furnaceStates[it] },
            burningFurnaceIds = furnaceStates.values.filter { it.isBurning }.map { it.id }.toSet(),
            contextActionLabel = computeContextActionLabel(head),
            attackCooldownRatio = (playerAttackCooldownSec / 0.42f).coerceIn(0f, 1f),
            activeNotice = activeNotice,
            chestReveal = chestReveal,
            compassBearing = compass,
            minimapPoints = cachedMinimapPoints,
            multiplayerRole = multiplayerRole,
            multiplayerRoomLabel = roomLabel,
            connectionWarning = mpConnectionWarning,
            remotePlayers = interpolatedRemotes.sortedBy { it.name },
            incomingTrade = incomingTrade,
            activeTrade = activeTrade,
            activeSlotName = activeSlotName,
            activeWorldSeed = world.seed,
            onlineRoomCode = if (isOnlineSession) mpRoomId.ifBlank { null } else null,
            characterName = characterName,
            difficulty = worldDifficulty,
            worldDrops = visibleDrops,
            loopEffects = loopEffects.toList(),
            bossTelegraphs = bossTelegraphs.toList(),
            dungeonClues = if (isUnderground && dun != null) dun.clueNotes else emptyList(),
            puzzleElements = if (isUnderground && dun != null) dun.puzzleElements.toList() else emptyList(),
            puzzleSolved = if (isUnderground && dun != null) dun.puzzleSolved else false,
            activeClueNote = activeClueNote,
            doorOpenStates = world.doorOpenStates.toMap(),
            activeChestNodeId = activeChestNodeId,
            activeChestSlots = activeChestNodeId?.let { world.chestInventories[it]?.toList() } ?: emptyList(),
            nearbyDismantleId = nearbyDismantleId,
            mapSnapshotTiles = cachedMapSnapshotTiles,
            mapTileStride = world.lastInteractiveMapStride,
            dayTimeNormalized = (timeOfDaySec / DAY_CYCLE_DURATION_SEC).coerceIn(0f, 1f),
            skyDarknessAlpha = skyDarkness,
            skyTintColor = skyTint,
            weatherIntensity = weatherIntensity,
            visualWeather = visualWeather,
            dungeonDoorOpenStates = dungeonDoorOpenStates.toMap(),
            lightningFlashAlpha = lightningFlashAlpha,
            lightningSeed = lightningSeed,
            fallingMeteorites = fallingMeteorites.toList(),
            meteorImpacts = meteorImpacts.toList(),
            lightningBolts = worldLightningBolts.toList(),
            teleportEffects = teleportEffects.toList(),
            screenShakeMagnitude = screenShakeMagnitude,
            mapExploredBounds = world.computeExploredBounds(isUnderground, dun, gHead.x, gHead.y),
            evolutionLevels = evolutionLevels.toMap(),
            completedTrialShrineIds = completedTrialShrineIds.toSet(),
            activeTrialPrompt = activeTrialPrompt,
            mapPins = world.mapPins.toList(),
            visibleCabins = visibleCabins,
            visibleDungeons = visibleDungeons,
            usedWalkInFountainIds = world.usedWalkInFountainIds.toSet(),
            defeatedWalkInBossIds = world.defeatedWalkInBossIds.toSet(),
            activatedWalkInMechanismIds = world.activatedWalkInMechanismIds.toSet(),
            openedWalkInGateDungeonIds = world.openedWalkInGateDungeonIds.toSet(),
            quenchedWalkInDungeonIds = world.quenchedWalkInDungeonIds.toSet(),
            activeBossBeams = activeBossBeams.toList(),
            activeChestTitle = activeChestTitle,
            altarPointerTarget = altarPointerTarget,
            altarPointerBearing = activeAltarBearing
        )
    }

    private fun showNotice(title: String, subtitle: String, color: Color) {
        activeNotice = SurvivalHudNotice(System.nanoTime(), title, subtitle, color.toArgb().toLong() and 0xFFFFFFFFL)
        noticeTimer = 3.2f
    }

    private fun persistNow() {
        val prof = _lobbyState.value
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
                bossDefeated = sum.bossDefeated,
                puzzleSolved = sum.puzzleSolved
            )
        }
        val persistedModifiedNodes = world.nodeOverrides.values.filter {
            (it.looted || it.isScorched || it.type == ResourceNodeType.STUMP || it.regrowthRemainingSec > 0f) &&
                it.type != ResourceNodeType.EVOLUTION_SHRINE
        }
        val save = SurvivalSaveData(
            seed = world.seed,
            worldGenVersion = world.worldGenVersion,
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
            skillPoints = 0,
            skillLevels = skillLevels.toMap(),
            timeOfDaySec = timeOfDaySec,
            inventory = inventory.toList(),
            baseStorage = baseStorage.toList(),
            equipment = equipment.toMap(),
            craftHoldingSlot = craftHoldingSlot,
            mpName = effectiveMpName(prof.playerName),
            mpColorArgb = prof.selectedColorArgb,
            structures = world.exportAllPlacedStructures(),
            modifiedNodes = persistedModifiedNodes,
            dynamicNodes = world.dynamicNodes.values.toList(),
            tamedCreatures = world.creatures.map { it.data }.filter { it.tamed },
            unlockedBiomes = unlockedBiomes.toSet(),
            unlockedRecipes = unlockedRecipes.toSet(),
            questProgress = questProgress.toMap(),
            completedQuests = completedQuests.toSet(),
            dungeons = summaries,
            characterName = characterName,
            difficulty = worldDifficulty,
            worldDrops = worldDrops.toList(),
            chestInventories = world.chestInventories.mapValues { it.value.toList() },
            evolutionLevels = evolutionLevels.toMap(),
            completedTrialShrines = completedTrialShrineIds.toSet(),
            weatherId = weather.name,
            weatherIntensity = weatherIntensity,
            exploredSurfaceKeys = world.exploredSurface.toList(),
            exploredUndergroundKeys = world.exploredUnderground.toList(),
            mapPins = world.mapPins.toList(),
            furnaces = furnaceStates.values.toList(),
            unlockedDungeonIds = world.unlockedDungeonIds.toSet(),
            altarPointerTarget = altarPointerTarget
        )
        val slotIdSnapshot = activeSlotId
        val slotNameSnapshot = activeSlotName
        val levelSnapshot = level
        viewModelScope.launch {
            persistMutex.withLock {
                val savedId = withContext(Dispatchers.IO) {
                    survivalRepo.saveToSlot(slotIdSnapshot, slotNameSnapshot, save)
                }
                activeSlotId = savedId
                _hasSave.value = true
                _savedLevel.value = levelSnapshot
            }
        }
    }

    override fun onCleared() {
        stopMultiplayerSession(disconnectClients = true, keepProfile = true)
        lanTransport.release()
        soundEngine.release()
        super.onCleared()
    }

    companion object {
        const val DAY_CYCLE_DURATION_SEC = 240f

        /**
         * Smoothly fades precipitation intensity in and out over several seconds so rain
         * never snaps on or off instantaneously. When switching between distinct non-clear
         * weather types, fades the old visualWeather down to near zero before switching.
         */
        internal fun stepSmoothWeather(
            currentVisual: WeatherType,
            currentIntensity: Float,
            targetWeather: WeatherType,
            targetIntensity: Float,
            dt: Float
        ): Pair<WeatherType, Float> {
            val clampedDt = dt.coerceIn(0f, 0.25f)
            val safeInt = currentIntensity.coerceIn(0f, 1f)
            if (targetWeather == WeatherType.CLEAR) {
                val faded = (safeInt - clampedDt * 0.24f).coerceAtLeast(0f)
                return if (faded <= 0.008f) {
                    WeatherType.CLEAR to 0f
                } else {
                    currentVisual to faded
                }
            }
            if (currentVisual != WeatherType.CLEAR && currentVisual != targetWeather) {
                val faded = (safeInt - clampedDt * 0.30f).coerceAtLeast(0f)
                return if (faded <= 0.02f) {
                    targetWeather to (faded + clampedDt * 0.24f).coerceAtMost(targetIntensity)
                } else {
                    currentVisual to faded
                }
            }
            val rate = if (targetIntensity > safeInt) 0.22f else 0.20f
            val nextInt = if (targetIntensity > safeInt) {
                (safeInt + clampedDt * rate).coerceAtMost(targetIntensity)
            } else {
                (safeInt - clampedDt * rate).coerceAtLeast(targetIntensity)
            }
            return targetWeather to nextInt
        }
    }
}
