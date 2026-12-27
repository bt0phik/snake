package com.example.game

import android.util.Log
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.SoundEngine
import com.example.data.CloudProgressRepository
import com.example.data.LocalProgressRepository
import com.example.data.LeaderboardEntry
import com.example.data.mergeCloudProgressMonotonic
import com.example.model.ActiveEffects
import com.example.model.AppleItem
import com.example.model.AppleType
import com.example.model.AudioSettings
import com.example.model.BarrierDestroyedShard
import com.example.model.BarrierExplosionEvent
import com.example.model.BiomeType
import com.example.model.Direction
import com.example.model.FloatingParticle
import com.example.model.GameQuests
import com.example.model.GameStatus
import com.example.model.GridPos
import com.example.model.ObstacleType
import com.example.model.PlayerProgress
import com.example.model.RunSummary
import com.example.model.ScreenRoute
import com.example.model.SecretItem
import com.example.model.SnakeRenderStyle
import com.example.model.SnakeSkin
import com.example.model.SpeedEffectType
import com.example.model.SwallowedFoodPulse
import com.example.model.WorldBannerEvent
import com.example.model.packPos
import com.example.survival.data.SurvivalRepository
import com.example.world.TileData
import com.example.world.WorldRepository
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CancellationException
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
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

data class MinimapCell(
    val dx: Int,
    val dy: Int,
    val colorArgb: Int,
    val visited: Boolean = false,
    val isBorder: Boolean = false
)

data class MinimapSnapshot(
    val center: GridPos = GridPos(0, 0),
    val radius: Int = 34,
    val direction: Direction = Direction.RIGHT,
    val exploredCells: List<MinimapCell> = emptyList(),
    val appleOffsets: List<Pair<GridPos, AppleType>> = emptyList(),
    val secretOffsets: List<Pair<GridPos, Boolean>> = emptyList()
)

data class GameRenderState(
    val status: GameStatus = GameStatus.IDLE,
    val snakeSegments: List<GridPos> = listOf(GridPos(0, 0), GridPos(-1, 0), GridPos(-2, 0), GridPos(-3, 0)),
    val prevSnakeSegments: List<GridPos> = listOf(GridPos(0, 0), GridPos(-1, 0), GridPos(-2, 0), GridPos(-3, 0)),
    val direction: Direction = Direction.RIGHT,
    val moveProgress: Float = 1f,
    val cameraX: Float = 0f,
    val cameraY: Float = 0f,
    val elapsedTime: Float = 0f,
    val score: Int = 0,
    val length: Int = 4,
    val applesInRun: Int = 0,
    val currentBiome: BiomeType = BiomeType.GREEN_PLAINS,
    val activeEffects: ActiveEffects = ActiveEffects(),
    val apples: List<AppleItem> = emptyList(),
    val particles: List<FloatingParticle> = emptyList(),
    val minimap: MinimapSnapshot = MinimapSnapshot(),
    val banner: WorldBannerEvent? = null,
    val runSummary: RunSummary = RunSummary(),
    val swallowedPulses: List<SwallowedFoodPulse> = emptyList(),
    val crashElapsedSec: Float = 0f,
    val barrierActiveRemainingSec: Float = 0f,
    val barrierMaxDurationSec: Float = 3.0f,
    val barrierSpawnProgress: Float = 1f,
    val barrierCooldownRemainingSec: Float = 0f,
    val barrierMaxCooldownSec: Float = 30.0f,
    val barrierReduceNoticeId: Long = 0L,
    val barrierReduceNoticeText: String? = null,
    val barrierExplosions: List<BarrierExplosionEvent> = emptyList()
)

data class CloudAccountUiState(
    val isSignedIn: Boolean = false,
    val uid: String = "",
    val displayName: String = "",
    val isSyncing: Boolean = false,
    val lastSyncMessage: String? = null,
    val errorMessage: String? = null
)

sealed interface LeaderboardUiState {
    data object SignedOut : LeaderboardUiState
    data object Loading : LeaderboardUiState
    data class Success(val entries: List<LeaderboardEntry>) : LeaderboardUiState
    data class Error(val message: String) : LeaderboardUiState
}

class SnakeGameViewModel(
    private val progressRepo: LocalProgressRepository,
    private val survivalRepo: SurvivalRepository? = null,
    private val cloudRepo: CloudProgressRepository? = null
) : ViewModel() {

    private val soundEngine = SoundEngine()
    private val worldRepo = WorldRepository()
    private val random = Random(System.currentTimeMillis())

    private val _playerProgress = MutableStateFlow(PlayerProgress())
    val playerProgress: StateFlow<PlayerProgress> = _playerProgress.asStateFlow()

    private val _audioSettings = MutableStateFlow(AudioSettings())
    val audioSettings: StateFlow<AudioSettings> = _audioSettings.asStateFlow()

    private val _currentScreen = MutableStateFlow(ScreenRoute.MAIN_MENU)
    val currentScreen: StateFlow<ScreenRoute> = _currentScreen.asStateFlow()

    private val _renderState = MutableStateFlow(GameRenderState())
    val renderState: StateFlow<GameRenderState> = _renderState.asStateFlow()

    private val _cloudAccountState = MutableStateFlow(CloudAccountUiState())
    val cloudAccountState: StateFlow<CloudAccountUiState> = _cloudAccountState.asStateFlow()

    private val _leaderboardUiState = MutableStateFlow<LeaderboardUiState>(LeaderboardUiState.SignedOut)
    val leaderboardUiState: StateFlow<LeaderboardUiState> = _leaderboardUiState.asStateFlow()

    var onSurvivalSlotsRestored: (() -> Unit)? = null

    private var gameLoopJob: Job? = null
    private var crashJob: Job? = null
    private var leaderboardObserveJob: Job? = null
    private var cloudSyncJob: Job? = null
    private val initDbJob: Job
    private val turnQueue = ArrayDeque<Direction>(2)
    private val snakeBodySet = HashSet<Long>(128)

    private var currentDir = Direction.RIGHT
    private var snakeSegments = mutableListOf(GridPos(0, 0), GridPos(-1, 0), GridPos(-2, 0), GridPos(-3, 0))
    private var prevSegments = snakeSegments.toMutableList()
    private var pendingGrowth = 0
    private var moveProgress = 1f
    private var cameraX = 0f
    private var cameraY = 0f
    private var elapsedTime = 0f
    private var score = 0
    private var applesInRun = 0
    private var secretsInRun = 0
    private var runStartHighScore = 0
    private val visitedBiomesInRun = mutableSetOf(BiomeType.GREEN_PLAINS)
    private var currentBiome = BiomeType.GREEN_PLAINS
    private var activeEffects = ActiveEffects()
    private val particles = ArrayList<FloatingParticle>(96)
    private val swallowedPulses = ArrayList<SwallowedFoodPulse>(10)
    private var bannerTimer = 0f
    private var currentBanner: WorldBannerEvent? = null
    private var ambientSpawnTimer = 0f
    private var cachedMinimap = MinimapSnapshot()
    private val barrierMaxDurationSec = 3.0f
    private val barrierMaxCooldownSec = 30.0f
    private var barrierActiveRemainingSec = 0f
    private var barrierSpawnElapsedSec = 0f
    private var barrierCooldownRemainingSec = 0f
    private var barrierReduceNoticeId = 0L
    private var barrierReduceNoticeText: String? = null
    private var barrierReduceNoticeTimer = 0f
    private val barrierExplosions = ArrayList<BarrierExplosionEvent>(8)
    private data class PendingObstacleRespawn(val gx: Int, val gy: Int, var remainingSec: Float)
    private val pendingObstacleRespawns = ArrayList<PendingObstacleRespawn>(24)
    private var sparseObstacleSpawnTimer = 0f
    private var nextSparseObstacleInterval = 2.6f

    init {
        initDbJob = viewModelScope.launch {
            progressRepo.ensureInitialized()
        }

        viewModelScope.launch {
            progressRepo.observeProgress().collect { snapshot ->
                val questSkins = snapshot.progress.completedQuests.mapNotNull { qId ->
                    GameQuests.all.firstOrNull { it.id == qId }?.rewardSkin?.id
                }.toSet()
                _playerProgress.update { local ->
                    val merged = mergeProgress(local, snapshot.progress)
                    if (questSkins.isEmpty()) merged
                    else merged.copy(unlockedSpecialSkins = merged.unlockedSpecialSkins + questSkins)
                }
                _audioSettings.value = snapshot.audioSettings
                soundEngine.updateSettings(snapshot.audioSettings)
            }
        }

        prepareWorldForPreview()
    }

    private fun mergeProgress(local: PlayerProgress, saved: PlayerProgress): PlayerProgress {
        return saved.copy(
            highScore = maxOf(local.highScore, saved.highScore),
            totalApplesCollected = maxOf(local.totalApplesCollected, saved.totalApplesCollected),
            bestLength = maxOf(local.bestLength, saved.bestLength),
            totalRuns = maxOf(local.totalRuns, saved.totalRuns),
            unlockedBiomes = local.unlockedBiomes + saved.unlockedBiomes,
            discoveredSecrets = local.discoveredSecrets + saved.discoveredSecrets,
            completedQuests = local.completedQuests + saved.completedQuests,
            unlockedSpecialSkins = local.unlockedSpecialSkins + saved.unlockedSpecialSkins
        )
    }

    private fun nextRandomSeed(): Long {
        return random.nextLong() xor System.nanoTime()
    }

    private fun prepareWorldForPreview() {
        worldRepo.resetForNewRun(nextRandomSeed())
        worldRepo.ensureChunksAround(0, 0, 2)
        worldRepo.markExploredAround(0, 0, 9)
        syncSnakeBodySet()
        worldRepo.maintainApplesAround(GridPos(0, 0), snakeBodySet, random)
        cachedMinimap = buildMinimapSnapshot(GridPos(0, 0))
        _renderState.value = GameRenderState(
            status = GameStatus.IDLE,
            apples = worldRepo.getApplesSnapshot(),
            minimap = cachedMinimap
        )
    }

    fun navigateTo(screen: ScreenRoute) {
        soundEngine.playUiClick()
        if (_currentScreen.value == ScreenRoute.GAME && screen != ScreenRoute.GAME) {
            if (_renderState.value.status == GameStatus.PLAYING) {
                pauseGame()
            }
        }
        _currentScreen.value = screen
        if (screen == ScreenRoute.LEADERBOARD && _cloudAccountState.value.isSignedIn) {
            syncCloudProgressNow()
            refreshLeaderboard()
        }
    }

    fun syncCloudForAuthUser(user: FirebaseUser?) {
        val repo = cloudRepo
        if (user == null || repo == null) {
            leaderboardObserveJob?.cancel()
            leaderboardObserveJob = null
            _cloudAccountState.value = CloudAccountUiState(isSignedIn = false)
            _leaderboardUiState.value = LeaderboardUiState.SignedOut
            return
        }

        val name = user.displayName?.trim()?.takeIf { it.isNotEmpty() }
            ?: user.email?.substringBefore('@')?.trim()?.takeIf { it.isNotEmpty() }
            ?: "Игрок"

        val uidChanged = _cloudAccountState.value.uid != user.uid || !_cloudAccountState.value.isSignedIn
        _cloudAccountState.update {
            it.copy(
                isSignedIn = true,
                uid = user.uid,
                displayName = name,
                errorMessage = null
            )
        }

        if (uidChanged || leaderboardObserveJob == null) {
            startObservingLeaderboard()
            syncCloudProgressNow()
        }
    }

    private fun startObservingLeaderboard() {
        val repo = cloudRepo ?: return
        leaderboardObserveJob?.cancel()
        _leaderboardUiState.value = LeaderboardUiState.Loading
        leaderboardObserveJob = viewModelScope.launch {
            repo.observeLeaderboard().collect { result ->
                result.fold(
                    onSuccess = { list ->
                        _leaderboardUiState.value = LeaderboardUiState.Success(list)
                    },
                    onFailure = { err ->
                        _leaderboardUiState.value = LeaderboardUiState.Error(
                            err.localizedMessage ?: "Не удалось загрузить таблицу лидеров"
                        )
                    }
                )
            }
        }
    }

    fun refreshLeaderboard() {
        val repo = cloudRepo ?: return
        if (!_cloudAccountState.value.isSignedIn) {
            _leaderboardUiState.value = LeaderboardUiState.SignedOut
            return
        }
        viewModelScope.launch {
            cloudSyncJob?.join()
            if (_leaderboardUiState.value !is LeaderboardUiState.Success) {
                _leaderboardUiState.value = LeaderboardUiState.Loading
            }
            repo.fetchLeaderboard().fold(
                onSuccess = { list ->
                    _leaderboardUiState.value = LeaderboardUiState.Success(list)
                },
                onFailure = { err ->
                    if (_leaderboardUiState.value !is LeaderboardUiState.Success) {
                        _leaderboardUiState.value = LeaderboardUiState.Error(
                            err.localizedMessage ?: "Ошибка загрузки таблицы лидеров"
                        )
                    }
                }
            )
        }
    }

    fun syncCloudProgressNow() {
        val repo = cloudRepo ?: return
        val surv = survivalRepo ?: return
        if (repo.currentUid().isNullOrBlank()) return
        if (cloudSyncJob?.isActive == true) return
        cloudSyncJob = viewModelScope.launch {
            _cloudAccountState.update { it.copy(isSyncing = true, errorMessage = null) }
            try {
                initDbJob.join()
                val res = repo.syncAllProgress(
                    localProgressRepo = progressRepo,
                    survivalRepo = surv
                )
                res.fold(
                    onSuccess = { summary ->
                        if (summary.restoredSurvivalWorlds > 0) {
                            onSurvivalSlotsRestored?.invoke()
                        }
                        val msg = buildString {
                            append("Синхронизировано")
                            if (summary.restoredSurvivalWorlds > 0) {
                                append(" • восстановлено миров: ${summary.restoredSurvivalWorlds}")
                            } else if (summary.uploadedSurvivalWorlds > 0) {
                                append(" • загружено миров: ${summary.uploadedSurvivalWorlds}")
                            }
                        }
                        _cloudAccountState.update {
                            it.copy(isSyncing = false, lastSyncMessage = msg, errorMessage = null)
                        }
                    },
                    onFailure = { err ->
                        _cloudAccountState.update {
                            it.copy(
                                isSyncing = false,
                                errorMessage = err.localizedMessage ?: "Не удалось синхронизировать с облаком"
                            )
                        }
                    }
                )
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    private fun scheduleCloudPublishQuietly() {
        val repo = cloudRepo ?: return
        if (!_cloudAccountState.value.isSignedIn) return
        syncCloudProgressNow()
    }

    fun startNewGame() {
        soundEngine.playUiClick()
        crashJob?.cancel()
        crashJob = null
        worldRepo.resetForNewRun(
            seed = nextRandomSeed(),
            noObstacles = _audioSettings.value.classicNoWalls
        )
        worldRepo.ensureChunksAround(0, 0, 2)
        worldRepo.markExploredAround(0, 0, 9)

        snakeSegments = mutableListOf(GridPos(0, 0), GridPos(-1, 0), GridPos(-2, 0), GridPos(-3, 0))
        prevSegments = snakeSegments.toMutableList()
        syncSnakeBodySet()
        turnQueue.clear()
        currentDir = Direction.RIGHT
        pendingGrowth = 0
        moveProgress = 0f
        cameraX = 0f
        cameraY = 0f
        elapsedTime = 0f
        score = 0
        applesInRun = 0
        secretsInRun = 0
        runStartHighScore = _playerProgress.value.highScore
        visitedBiomesInRun.clear()
        visitedBiomesInRun.add(BiomeType.GREEN_PLAINS)
        currentBiome = BiomeType.GREEN_PLAINS
        activeEffects = ActiveEffects()
        particles.clear()
        swallowedPulses.clear()
        currentBanner = null
        bannerTimer = 0f
        barrierActiveRemainingSec = 0f
        barrierSpawnElapsedSec = 0f
        barrierCooldownRemainingSec = 0f
        barrierReduceNoticeText = null
        barrierReduceNoticeTimer = 0f
        barrierExplosions.clear()
        pendingObstacleRespawns.clear()
        sparseObstacleSpawnTimer = 0f
        nextSparseObstacleInterval = 2.6f

        worldRepo.maintainApplesAround(snakeSegments.first(), snakeBodySet, random)
        cachedMinimap = buildMinimapSnapshot(snakeSegments.first())

        _currentScreen.value = ScreenRoute.GAME
        emitPlayingRenderState()
        startLoop()
    }

    fun resumeGame() {
        soundEngine.playUiClick()
        if (_renderState.value.status == GameStatus.PAUSED) {
            _renderState.update { it.copy(status = GameStatus.PLAYING) }
            startLoop()
        }
    }

    fun pauseGame() {
        if (_renderState.value.status == GameStatus.PLAYING) {
            soundEngine.playUiClick()
            gameLoopJob?.cancel()
            gameLoopJob = null
            _renderState.update { it.copy(status = GameStatus.PAUSED) }
        }
    }

    fun queueDirection(newDir: Direction) {
        if (_renderState.value.status != GameStatus.PLAYING) return
        val lastPlanned = turnQueue.lastOrNull() ?: currentDir
        if (newDir == lastPlanned || newDir.isOpposite(lastPlanned)) return
        // Extra neck-collision guard against immediate 180-degree reversal
        if (turnQueue.isEmpty() && snakeSegments.size > 1 && snakeSegments[0].move(newDir) == snakeSegments[1]) {
            return
        }
        if (turnQueue.size < 2) {
            turnQueue.addLast(newDir)
        }
    }

    fun activateBarrier() {
        if (_renderState.value.status != GameStatus.PLAYING) return
        if (barrierActiveRemainingSec > 0f || barrierCooldownRemainingSec > 0f) return
        barrierActiveRemainingSec = barrierMaxDurationSec
        barrierSpawnElapsedSec = 0f
        soundEngine.playBarrierActivate()
        val head = snakeSegments.firstOrNull() ?: GridPos(0, 0)
        spawnBurstParticles(
            wx = head.x + currentDir.dx * 0.55f,
            wy = head.y + currentDir.dy * 0.55f,
            color = Color(0xFF42F5FF),
            count = 10
        )
        emitPlayingRenderState()
    }

    fun selectSkin(skin: SnakeSkin) {
        if (!_playerProgress.value.isSkinUnlocked(skin)) return
        soundEngine.playUiClick()
        _playerProgress.update { it.copy(selectedSkinId = skin.id) }
        viewModelScope.launch {
            initDbJob.join()
            progressRepo.selectSkin(skin.id)
        }
    }

    fun selectSkinStyle(style: SnakeRenderStyle) {
        soundEngine.playUiClick()
        _playerProgress.update { it.copy(selectedSkinStyle = style.id) }
        viewModelScope.launch {
            initDbJob.join()
            progressRepo.selectSkinStyle(style.id)
        }
    }

    fun unlockSpecialSkin(skinId: String) {
        val clean = skinId.trim()
        if (clean.isEmpty()) return
        _playerProgress.update { cur ->
            if (clean in cur.unlockedSpecialSkins) cur
            else cur.copy(unlockedSpecialSkins = cur.unlockedSpecialSkins + clean)
        }
        viewModelScope.launch {
            initDbJob.join()
            progressRepo.unlockSpecialSkin(clean)
        }
    }

    fun unlockBiome(biomeId: String) {
        val clean = biomeId.trim()
        if (clean.isEmpty() || BiomeType.entries.none { it.id == clean }) return
        var added = false
        _playerProgress.update { cur ->
            if (clean in cur.unlockedBiomes) {
                cur
            } else {
                added = true
                cur.copy(unlockedBiomes = cur.unlockedBiomes + clean)
            }
        }
        if (added) {
            evaluateProgressAndQuests()
            persistUnlocksLocally()
        }
    }

    fun updateAudioSettings(transform: (AudioSettings) -> AudioSettings) {
        val updated = transform(_audioSettings.value)
        _audioSettings.value = updated
        soundEngine.updateSettings(updated)
        viewModelScope.launch {
            initDbJob.join()
            progressRepo.updateAudioSettings(updated)
        }
    }

    fun onAppForegroundChanged(foreground: Boolean) {
        soundEngine.onForegroundChanged(foreground)
        if (!foreground && _renderState.value.status == GameStatus.PLAYING) {
            pauseGame()
        }
    }

    fun getTileForRender(gx: Int, gy: Int): TileData = worldRepo.getTile(gx, gy)

    fun getVisibleSecretsForRender(minGx: Int, maxGx: Int, minGy: Int, maxGy: Int): List<SecretItem> =
        worldRepo.getVisibleSecrets(minGx, maxGx, minGy, maxGy)

    fun getVisibleStructuresForRender(minGx: Int, maxGx: Int, minGy: Int, maxGy: Int): List<com.example.world.ClassicStructureLayout> =
        worldRepo.getVisibleClassicStructures(minGx, maxGx, minGy, maxGy)

    private fun startLoop() {
        gameLoopJob?.cancel()
        gameLoopJob = viewModelScope.launch {
            var lastTimeNs = System.nanoTime()
            while (isActive && _renderState.value.status == GameStatus.PLAYING) {
                val nowNs = System.nanoTime()
                val rawDt = (nowNs - lastTimeNs) / 1_000_000_000f
                lastTimeNs = nowNs
                val dt = rawDt.coerceIn(0.001f, 0.05f)

                tickSimulation(dt)
                delay(10L)
            }
        }
    }

    private fun tickSimulation(dt: Float) {
        elapsedTime += dt

        var speedEff = activeEffects.speedEffect
        var speedRem = (activeEffects.speedRemainingSec - dt).coerceAtLeast(0f)
        if (speedRem <= 0f) {
            speedEff = SpeedEffectType.NONE
        }
        val rainbowRem = (activeEffects.rainbowRemainingSec - dt).coerceAtLeast(0f)
        activeEffects = ActiveEffects(speedEff, speedRem, rainbowRem)

        if (currentBanner != null) {
            bannerTimer -= dt
            if (bannerTimer <= 0f) {
                currentBanner = null
            }
        }

        if (barrierActiveRemainingSec > 0f) {
            barrierActiveRemainingSec = (barrierActiveRemainingSec - dt).coerceAtLeast(0f)
            barrierSpawnElapsedSec = (barrierSpawnElapsedSec + dt).coerceAtMost(0.28f)
            if (barrierActiveRemainingSec <= 0f) {
                barrierCooldownRemainingSec = barrierMaxCooldownSec
            }
        } else if (barrierCooldownRemainingSec > 0f) {
            barrierCooldownRemainingSec = (barrierCooldownRemainingSec - dt).coerceAtLeast(0f)
        }

        if (barrierReduceNoticeTimer > 0f) {
            barrierReduceNoticeTimer -= dt
            if (barrierReduceNoticeTimer <= 0f) {
                barrierReduceNoticeText = null
            }
        }

        for (i in barrierExplosions.lastIndex downTo 0) {
            val ev = barrierExplosions[i]
            val nextAge = ev.ageSec + dt
            if (nextAge >= ev.maxAgeSec) {
                barrierExplosions.removeAt(i)
            } else {
                barrierExplosions[i] = ev.copy(ageSec = nextAge)
            }
        }

        tickObstacleRespawns(dt)
        tickSparseObstacleSpawns(dt)

        val lengthBonus = ((snakeSegments.size - 4).coerceAtLeast(0) * 0.045f).coerceAtMost(1.5f)
        var cellsPerSec = 5.35f + lengthBonus
        cellsPerSec *= when (activeEffects.speedEffect) {
            SpeedEffectType.SPEED_BOOST -> 1.45f
            SpeedEffectType.SLOW_DOWN -> 0.62f
            SpeedEffectType.NONE -> 1.0f
        }

        moveProgress += cellsPerSec * dt
        while (moveProgress >= 1f) {
            moveProgress -= 1f
            val alive = stepSnakeGrid()
            if (!alive) return
        }

        val head = snakeSegments.first()
        val prevHead = prevSegments.first()
        val interpHeadX = prevHead.x + (head.x - prevHead.x) * moveProgress
        val interpHeadY = prevHead.y + (head.y - prevHead.y) * moveProgress
        val camLerp = 1f - exp(-12.5f * dt)
        cameraX += (interpHeadX - cameraX) * camLerp
        cameraY += (interpHeadY - cameraY) * camLerp

        updateParticles(dt)
        spawnAmbientParticles(dt)
        swallowedPulses.removeAll { (elapsedTime - it.eatenAtTime) > it.durationSec }

        emitPlayingRenderState()
    }

    private fun emitPlayingRenderState() {
        val spawnProgress = if (barrierActiveRemainingSec > 0f) {
            (barrierSpawnElapsedSec / 0.28f).coerceIn(0f, 1f)
        } else {
            1f
        }
        _renderState.value = GameRenderState(
            status = GameStatus.PLAYING,
            snakeSegments = snakeSegments.toList(),
            prevSnakeSegments = prevSegments.toList(),
            direction = currentDir,
            moveProgress = moveProgress,
            cameraX = cameraX,
            cameraY = cameraY,
            elapsedTime = elapsedTime,
            score = score,
            length = snakeSegments.size,
            applesInRun = applesInRun,
            currentBiome = currentBiome,
            activeEffects = activeEffects,
            apples = worldRepo.getApplesSnapshot(),
            particles = particles.toList(),
            minimap = cachedMinimap,
            banner = currentBanner,
            runSummary = _renderState.value.runSummary,
            swallowedPulses = swallowedPulses.toList(),
            crashElapsedSec = 0f,
            barrierActiveRemainingSec = barrierActiveRemainingSec,
            barrierMaxDurationSec = barrierMaxDurationSec,
            barrierSpawnProgress = spawnProgress,
            barrierCooldownRemainingSec = barrierCooldownRemainingSec,
            barrierMaxCooldownSec = barrierMaxCooldownSec,
            barrierReduceNoticeId = barrierReduceNoticeId,
            barrierReduceNoticeText = barrierReduceNoticeText,
            barrierExplosions = barrierExplosions.toList()
        )
    }

    private fun stepSnakeGrid(): Boolean {
        if (turnQueue.isNotEmpty()) {
            val next = turnQueue.removeFirst()
            if (!next.isOpposite(currentDir)) {
                currentDir = next
            }
        }

        val currentHead = snakeSegments.first()
        val nextHead = currentHead.move(currentDir)

        val rainbowImmune = activeEffects.rainbowRemainingSec > 0f
        val noWallsMode = _audioSettings.value.classicNoWalls

        // Rainbow apple grants temporary immortality (passes through own body & smashes obstacles)
        if (!rainbowImmune) {
            val checkLimit = if (pendingGrowth > 0) snakeSegments.size else snakeSegments.size - 1
            for (i in 0 until checkLimit) {
                if (snakeSegments[i] == nextHead) {
                    triggerGameOver("Столкновение со своим телом")
                    return false
                }
            }
        }

        val hitTile = worldRepo.getTile(nextHead.x, nextHead.y)
        if (hitTile.obstacle != ObstacleType.NONE && !noWallsMode) {
            if ((barrierActiveRemainingSec > 0f || rainbowImmune) && worldRepo.isDestructibleObstacle(hitTile.obstacle)) {
                triggerBarrierImpactExplosion(nextHead)
            } else {
                triggerGameOver("Столкновение с препятствием")
                return false
            }
        }
        if (worldRepo.isStructureWallAt(nextHead.x, nextHead.y) && !noWallsMode && !rainbowImmune) {
            triggerGameOver("Столкновение со стеной")
            return false
        }

        prevSegments = snakeSegments.toMutableList()
        snakeSegments.add(0, nextHead)
        if (pendingGrowth > 0) {
            pendingGrowth--
            prevSegments.add(prevSegments.last())
        } else {
            snakeSegments.removeAt(snakeSegments.lastIndex)
        }
        syncSnakeBodySet()

        worldRepo.ensureChunksAround(nextHead.x, nextHead.y, 2, elapsedTime)
        worldRepo.markExploredAround(nextHead.x, nextHead.y, 9)

        val newBiome = worldRepo.getBiomeAt(nextHead.x, nextHead.y)
        if (newBiome != currentBiome) {
            currentBiome = newBiome
            val firstTimeInRun = visitedBiomesInRun.add(newBiome)
            val alreadyUnlocked = newBiome.id in _playerProgress.value.unlockedBiomes
            if (!alreadyUnlocked) {
                soundEngine.playNewBiome()
                showBanner(
                    title = "Новый биом: ${newBiome.titleRu}",
                    subtitle = newBiome.subtitleRu,
                    accent = newBiome.accentColor
                )
                _playerProgress.update {
                    it.copy(unlockedBiomes = it.unlockedBiomes + newBiome.id)
                }
                persistUnlocksLocally()
            } else if (firstTimeInRun) {
                soundEngine.playNewBiome()
                showBanner(
                    title = newBiome.titleRu,
                    subtitle = newBiome.subtitleRu,
                    accent = newBiome.accentColor
                )
            }
        }

        val eatenApple = worldRepo.consumeAppleAt(nextHead)
        if (eatenApple != null) {
            handleAppleCollected(eatenApple)
        }

        val discoveredSecret = worldRepo.checkAndDiscoverSecretNear(nextHead)
        if (discoveredSecret != null) {
            handleSecretDiscovered(discoveredSecret)
        }

        worldRepo.maintainApplesAround(nextHead, snakeBodySet, random, elapsedTimeSec = elapsedTime)
        cachedMinimap = buildMinimapSnapshot(nextHead)
        evaluateProgressAndQuests()

        return true
    }

    private fun handleAppleCollected(apple: AppleItem) {
        applesInRun++
        score += apple.type.points
        pendingGrowth += apple.type.lengthGain
        soundEngine.playAppleCollect(apple.type)
        swallowedPulses.add(
            SwallowedFoodPulse(
                eatenAtTime = elapsedTime,
                durationSec = 0.45f,
                foodColor = apple.type.primaryColor
            )
        )

        when (apple.type) {
            AppleType.GOLDEN -> {
                if (barrierCooldownRemainingSec > 0f) {
                    val prevCooldown = barrierCooldownRemainingSec
                    barrierCooldownRemainingSec = (prevCooldown - 5f).coerceAtLeast(0f)
                    val reducedSec = minOf(5, kotlin.math.ceil(prevCooldown).toInt()).coerceAtLeast(1)
                    val notice = "-$reducedSec с"
                    barrierReduceNoticeId++
                    barrierReduceNoticeText = notice
                    barrierReduceNoticeTimer = 2.4f
                    showBanner(
                        title = "Золотое яблоко!",
                        subtitle = "+${apple.type.points} очков • Барьер $notice",
                        accent = apple.type.primaryColor
                    )
                } else {
                    showBanner(
                        title = "Золотое яблоко!",
                        subtitle = "+${apple.type.points} очков",
                        accent = apple.type.primaryColor
                    )
                }
            }
            AppleType.PURPLE, AppleType.FIRE -> {
                activeEffects = activeEffects.copy(
                    speedEffect = SpeedEffectType.SPEED_BOOST,
                    speedRemainingSec = apple.type.durationSeconds
                )
            }
            AppleType.BLUE, AppleType.SWAMP, AppleType.PEARL -> {
                activeEffects = activeEffects.copy(
                    speedEffect = SpeedEffectType.SLOW_DOWN,
                    speedRemainingSec = apple.type.durationSeconds
                )
            }
            AppleType.RAINBOW -> {
                activeEffects = activeEffects.copy(
                    speedEffect = SpeedEffectType.SPEED_BOOST,
                    speedRemainingSec = apple.type.durationSeconds,
                    rainbowRemainingSec = apple.type.durationSeconds
                )
                showBanner(
                    title = "Радужное яблоко!",
                    subtitle = "+${apple.type.points} очков, ускорение, бессмертие и прорыв стен",
                    accent = apple.type.primaryColor
                )
            }
            else -> Unit
        }

        spawnBurstParticles(
            wx = apple.pos.x.toFloat(),
            wy = apple.pos.y.toFloat(),
            color = apple.type.primaryColor,
            count = if (apple.type == AppleType.RAINBOW) 18 else 10
        )

        val updatedHigh = maxOf(_playerProgress.value.highScore, score)
        val updatedLen = maxOf(_playerProgress.value.bestLength, snakeSegments.size + pendingGrowth)
        _playerProgress.update { prev ->
            val updatedMap = prev.appleCollectionCounts.toMutableMap()
            updatedMap[apple.type.id] = (updatedMap[apple.type.id] ?: 0) + 1
            prev.copy(
                highScore = updatedHigh,
                totalApplesCollected = prev.totalApplesCollected + 1,
                bestLength = updatedLen,
                appleCollectionCounts = updatedMap
            )
        }

        viewModelScope.launch {
            initDbJob.join()
            progressRepo.recordAppleCollected(apple.type, updatedHigh, updatedLen)
        }
    }

    private fun handleSecretDiscovered(secret: SecretItem) {
        secretsInRun++
        score += secret.type.bonusPoints
        soundEngine.playDiscovery()
        showBanner(
            title = "Редкая находка: ${secret.type.titleRu}",
            subtitle = "+${secret.type.bonusPoints} бонусных очков",
            accent = secret.type.color
        )
        spawnBurstParticles(
            wx = secret.pos.x.toFloat(),
            wy = secret.pos.y.toFloat(),
            color = secret.type.color,
            count = 16
        )

        _playerProgress.update { prev ->
            prev.copy(
                highScore = maxOf(prev.highScore, score),
                bestLength = maxOf(prev.bestLength, snakeSegments.size),
                discoveredSecrets = prev.discoveredSecrets + secret.type.id
            )
        }
        persistUnlocksLocally()
    }

    private fun evaluateProgressAndQuests() {
        val progress = _playerProgress.value
        val totalApplesEst = progress.totalApplesCollected
        val unlockedBiomesCount = (progress.unlockedBiomes + visitedBiomesInRun.map { it.id }).size
        val rainbowCount = progress.appleCollectionCounts[AppleType.RAINBOW.id] ?: 0
        val secretsCount = progress.discoveredSecrets.size
        val maxLen = maxOf(progress.bestLength, snakeSegments.size)

        val newlyCompleted = mutableListOf<String>()
        val unlockedRewards = mutableListOf<String>()
        for (quest in GameQuests.all) {
            if (quest.id in progress.completedQuests) continue
            val done = when (quest.id) {
                "apples_10" -> totalApplesEst >= 10
                "apples_50" -> totalApplesEst >= 50
                "apples_100" -> totalApplesEst >= 100
                "biomes_3" -> unlockedBiomesCount >= 3
                "biomes_6" -> unlockedBiomesCount >= 6
                "biomes_12" -> unlockedBiomesCount >= 12
                "biomes_15" -> unlockedBiomesCount >= 15
                "rainbow_1" -> rainbowCount >= 1
                "secrets_3" -> secretsCount >= 3
                "secrets_8" -> secretsCount >= 8
                "secrets_12" -> secretsCount >= 12
                "length_25" -> maxLen >= 25
                else -> false
            }
            if (done) {
                newlyCompleted.add(quest.id)
                val reward = quest.rewardSkin
                if (reward != null) {
                    unlockedRewards.add(reward.id)
                }
                showBanner(
                    title = "Задание выполнено!",
                    subtitle = if (reward != null) "${quest.titleRu} • Облик: ${reward.titleRu}" else quest.titleRu,
                    accent = Color(0xFF4F9D7A)
                )
            }
        }

        if (newlyCompleted.isNotEmpty()) {
            soundEngine.playDiscovery()
            _playerProgress.update { prev ->
                prev.copy(
                    completedQuests = prev.completedQuests + newlyCompleted,
                    unlockedSpecialSkins = prev.unlockedSpecialSkins + unlockedRewards
                )
            }
            for (skinId in unlockedRewards) {
                unlockSpecialSkin(skinId)
            }
            persistUnlocksLocally()
        }
    }

    private fun persistUnlocksLocally() {
        val p = _playerProgress.value
        viewModelScope.launch {
            initDbJob.join()
            progressRepo.recordUnlocks(
                unlockedBiomes = p.unlockedBiomes,
                discoveredSecrets = p.discoveredSecrets,
                completedQuests = p.completedQuests,
                highScore = maxOf(p.highScore, score),
                bestLength = maxOf(p.bestLength, snakeSegments.size)
            )
            scheduleCloudPublishQuietly()
        }
    }

    private fun triggerGameOver(reasonRu: String) {
        gameLoopJob?.cancel()
        gameLoopJob = null
        crashJob?.cancel()
        soundEngine.playGameOver()

        val head = snakeSegments.first()
        spawnBurstParticles(head.x.toFloat(), head.y.toFloat(), Color(0xFFEB5E5E), 18)

        val isNewRecord = score > runStartHighScore && score > 0
        val summary = RunSummary(
            score = score,
            length = snakeSegments.size,
            applesCollected = applesInRun,
            newRecord = isNewRecord,
            crashReasonRu = reasonRu,
            biomesVisitedCount = visitedBiomesInRun.size,
            secretsFoundInRun = secretsInRun
        )

        val updatedHigh = maxOf(_playerProgress.value.highScore, score)
        val updatedLen = maxOf(_playerProgress.value.bestLength, snakeSegments.size)
        _playerProgress.update {
            it.copy(
                highScore = updatedHigh,
                bestLength = updatedLen,
                totalRuns = it.totalRuns + 1
            )
        }

        viewModelScope.launch {
            initDbJob.join()
            progressRepo.recordRunFinished(updatedHigh, updatedLen)
            syncCloudProgressNow()
        }

        _renderState.update {
            it.copy(
                status = GameStatus.CRASHING,
                snakeSegments = snakeSegments.toList(),
                prevSnakeSegments = snakeSegments.toList(),
                direction = currentDir,
                moveProgress = 1f,
                score = score,
                length = snakeSegments.size,
                particles = particles.toList(),
                runSummary = summary,
                swallowedPulses = swallowedPulses.toList(),
                crashElapsedSec = 0f
            )
        }

        crashJob = viewModelScope.launch {
            var crashSec = 0f
            var lastNs = System.nanoTime()
            val crashDuration = 0.85f
            while (isActive && crashSec < crashDuration) {
                delay(12L)
                val nowNs = System.nanoTime()
                val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNs = nowNs
                crashSec += dt
                elapsedTime += dt
                updateParticles(dt)
                _renderState.update {
                    it.copy(
                        elapsedTime = elapsedTime,
                        particles = particles.toList(),
                        crashElapsedSec = crashSec.coerceAtMost(crashDuration)
                    )
                }
            }
            _renderState.update {
                it.copy(
                    status = GameStatus.GAME_OVER,
                    crashElapsedSec = crashDuration
                )
            }
        }
    }

    private fun showBanner(title: String, subtitle: String, accent: Color) {
        currentBanner = WorldBannerEvent(
            id = System.nanoTime(),
            title = title,
            subtitle = subtitle,
            accentHex = accent.toArgb().toLong() and 0xFFFFFFFFL
        )
        bannerTimer = 3.2f
    }

    private fun triggerBarrierImpactExplosion(impact: GridPos) {
        val shards = ArrayList<BarrierDestroyedShard>(9)
        for (dy in -1..1) {
            for (dx in -1..1) {
                if (dx * dx + dy * dy > 2) continue
                val tx = impact.x + dx
                val ty = impact.y + dy
                val removed = worldRepo.destroyObstacleAt(tx, ty)
                if (removed != null) {
                    val colArgb = obstacleShardColorArgb(removed)
                    shards.add(BarrierDestroyedShard(gx = tx, gy = ty, colorArgb = colArgb))
                    if (pendingObstacleRespawns.none { it.gx == tx && it.gy == ty }) {
                        pendingObstacleRespawns.add(PendingObstacleRespawn(tx, ty, 7.5f))
                    }
                    spawnBurstParticles(
                        wx = tx.toFloat(),
                        wy = ty.toFloat(),
                        color = Color(colArgb.toInt()),
                        count = 5
                    )
                }
            }
        }
        barrierExplosions.add(
            BarrierExplosionEvent(
                id = System.nanoTime(),
                centerGx = impact.x,
                centerGy = impact.y,
                ageSec = 0f,
                maxAgeSec = 0.56f,
                destroyedShards = shards
            )
        )
        spawnBurstParticles(
            wx = impact.x.toFloat(),
            wy = impact.y.toFloat(),
            color = Color(0xFF42F5FF),
            count = 16
        )
        soundEngine.playBarrierExplosion()
        if (shards.isNotEmpty()) {
            score += shards.size * 15
            val updatedHigh = maxOf(_playerProgress.value.highScore, score)
            _playerProgress.update { it.copy(highScore = updatedHigh) }
        }
    }

    private fun obstacleShardColorArgb(type: ObstacleType): Long = when (type) {
        ObstacleType.PLAIN_TREE -> 0xFF5FA673L
        ObstacleType.CACTUS -> 0xFF59A86AL
        ObstacleType.DESERT_ROCK -> 0xFFC2905BL
        ObstacleType.ENCHANTED_TREE -> 0xFF8E5CD9L
        ObstacleType.ICE_CRYSTAL -> 0xFF54B5E6L
        ObstacleType.VOLCANIC_ROCK -> 0xFFFF783BL
        ObstacleType.SKY_PILLAR -> 0xFF66CCC6L
        ObstacleType.GIANT_MUSHROOM -> 0xFFD94A94L
        ObstacleType.HUGE_CRYSTAL -> 0xFF4BE6DCL
        ObstacleType.CAVE_FORMATION -> 0xFF516E8AL
        ObstacleType.AUTUMN_TREE -> 0xFFDE7021L
        ObstacleType.SWAMP_WILLOW -> 0xFF5A8A3EL
        ObstacleType.LAVENDER_CYPRESS -> 0xFF7B5EA6L
        ObstacleType.DEAD_TREE -> 0xFF4B4F5CL
        ObstacleType.RUINED_STONE -> 0xFF737E94L
        ObstacleType.SAKURA_TREE -> 0xFFF279ADL
        ObstacleType.TORII_LANTERN -> 0xFFFFD480L
        ObstacleType.CORAL_BRANCH -> 0xFFFF7A6BL
        ObstacleType.PEARL_SHELL -> 0xFF478F9EL
        ObstacleType.HONEYCOMB_PILLAR -> 0xFFD98716L
        ObstacleType.AMBER_TREE -> 0xFFE39E24L
        ObstacleType.BAMBOO_CLUSTER -> 0xFF3E9E63L
        ObstacleType.STONE_LANTERN -> 0xFFFFD873L
        ObstacleType.SULFUR_VENT -> 0xFFD9AE32L
        ObstacleType.GEYSER_POOL -> 0xFF28C9C0L
        ObstacleType.NONE -> 0xFF42F5FFL
    }

    internal fun isWithinFrontSafeZone(
        gx: Int,
        gy: Int,
        head: GridPos = snakeSegments.firstOrNull() ?: GridPos(0, 0),
        dir: Direction = currentDir,
        forwardBlocks: Int = 5
    ): Boolean {
        val relX = gx - head.x
        val relY = gy - head.y
        val forward = relX * dir.dx + relY * dir.dy
        val lateral = abs(relX * dir.dy - relY * dir.dx)
        if (forward in 0..forwardBlocks && lateral <= 1) return true
        if (abs(relX) <= 1 && abs(relY) <= 1) return true
        return false
    }

    private fun isTileOccupiedForObstacle(gx: Int, gy: Int): Boolean {
        val key = packPos(gx, gy)
        if (key in snakeBodySet) return true
        if (prevSegments.any { it.x == gx && it.y == gy }) return true
        if (worldRepo.hasAppleAt(gx, gy)) return true
        if (worldRepo.isInsideStructureClearing(gx, gy)) return true
        val head = snakeSegments.firstOrNull()
        if (head != null && isWithinFrontSafeZone(gx, gy, head, currentDir, forwardBlocks = 5)) return true
        return false
    }

    private fun tickObstacleRespawns(dt: Float) {
        if (pendingObstacleRespawns.isEmpty()) return
        if (_audioSettings.value.classicNoWalls) {
            pendingObstacleRespawns.clear()
            return
        }
        for (i in pendingObstacleRespawns.lastIndex downTo 0) {
            val item = pendingObstacleRespawns[i]
            item.remainingSec -= dt
            if (item.remainingSec <= 0f) {
                val nearbyOffsets = ArrayList<GridPos>(50)
                for (dy in -4..4) {
                    for (dx in -4..4) {
                        val d2 = dx * dx + dy * dy
                        if (d2 in 1..18) {
                            nearbyOffsets.add(GridPos(dx, dy))
                        }
                    }
                }
                nearbyOffsets.shuffle(random)
                nearbyOffsets.add(GridPos(0, 0))

                var placedPos: GridPos? = null
                var placedType: ObstacleType? = null
                for (off in nearbyOffsets) {
                    val tx = item.gx + off.x
                    val ty = item.gy + off.y
                    if (isTileOccupiedForObstacle(tx, ty)) continue
                    val spawned = worldRepo.placeDynamicObstacleAt(
                        gx = tx,
                        gy = ty,
                        rVar = random.nextFloat()
                    )
                    if (spawned != null) {
                        placedPos = GridPos(tx, ty)
                        placedType = spawned
                        break
                    }
                }

                if (placedPos != null && placedType != null) {
                    worldRepo.consumeDestroyedObstacleRecord(item.gx, item.gy)
                    pendingObstacleRespawns.removeAt(i)
                    spawnBurstParticles(
                        wx = placedPos.x.toFloat(),
                        wy = placedPos.y.toFloat(),
                        color = Color(obstacleShardColorArgb(placedType).toInt()),
                        count = 4
                    )
                } else {
                    item.remainingSec = 0.55f
                }
            }
        }
    }

    private fun tickSparseObstacleSpawns(dt: Float) {
        if (_audioSettings.value.classicNoWalls) return
        sparseObstacleSpawnTimer += dt
        if (sparseObstacleSpawnTimer < nextSparseObstacleInterval) return
        sparseObstacleSpawnTimer = 0f
        nextSparseObstacleInterval = 2.2f + random.nextFloat() * 1.6f

        val head = snakeSegments.firstOrNull() ?: return
        for (attempt in 0 until 24) {
            val dx = random.nextInt(-16, 17)
            val dy = random.nextInt(-16, 17)
            if (hypot(dx.toFloat(), dy.toFloat()) < 5f) continue
            val tx = head.x + dx
            val ty = head.y + dy
            if (isTileOccupiedForObstacle(tx, ty)) continue
            if (!worldRepo.canPlaceDynamicObstacleAt(tx, ty)) continue
            if (worldRepo.countObstaclesInRadius(tx, ty, radius = 3) > 1) continue
            if (worldRepo.countObstaclesInRadius(tx, ty, radius = 5) > 4) continue

            val spawned = worldRepo.placeDynamicObstacleAt(
                gx = tx,
                gy = ty,
                rVar = random.nextFloat()
            )
            if (spawned != null) {
                spawnBurstParticles(
                    wx = tx.toFloat(),
                    wy = ty.toFloat(),
                    color = Color(obstacleShardColorArgb(spawned).toInt()),
                    count = 5
                )
                break
            }
        }
    }

    private fun syncSnakeBodySet() {
        snakeBodySet.clear()
        for (pos in snakeSegments) {
            snakeBodySet.add(packPos(pos.x, pos.y))
        }
    }

    internal fun tickSimulationForTest(dt: Float) {
        tickSimulation(dt)
    }

    internal fun getWorldRepositoryForTest(): WorldRepository = worldRepo

    internal fun setSnakeForTest(segments: List<GridPos>, dir: Direction) {
        snakeSegments.clear()
        snakeSegments.addAll(segments)
        prevSegments = snakeSegments.toMutableList()
        currentDir = dir
        moveProgress = 0.99f
        syncSnakeBodySet()
        emitPlayingRenderState()
    }

    private fun spawnBurstParticles(wx: Float, wy: Float, color: Color, count: Int) {
        if (particles.size > 110) return
        for (i in 0 until count) {
            val angle = random.nextFloat() * 6.283185f
            val speed = 1.4f + random.nextFloat() * 3.2f
            particles.add(
                FloatingParticle(
                    worldX = wx,
                    worldY = wy,
                    vx = cos(angle) * speed,
                    vy = sin(angle) * speed,
                    radius = 0.08f + random.nextFloat() * 0.11f,
                    color = color,
                    alpha = 0.95f,
                    life = 0f,
                    maxLife = 0.45f + random.nextFloat() * 0.35f
                )
            )
        }
    }

    private fun spawnAmbientParticles(dt: Float) {
        ambientSpawnTimer += dt
        val interval = when (currentBiome) {
            BiomeType.ENCHANTED_FOREST,
            BiomeType.FIRE_LANDS,
            BiomeType.SKY_ISLANDS,
            BiomeType.MUSHROOM_WASTES,
            BiomeType.CRYSTAL_CAVES,
            BiomeType.TOXIC_SWAMPS,
            BiomeType.LAVENDER_FIELDS,
            BiomeType.CHERRY_BLOSSOM,
            BiomeType.CORAL_REEF,
            BiomeType.HONEY_HIVE,
            BiomeType.BAMBOO_GROVE,
            BiomeType.SULFUR_SPRINGS -> 0.14f
            else -> 0.28f
        }
        if (ambientSpawnTimer < interval || particles.size > 75) return
        ambientSpawnTimer = 0f

        val px = cameraX + (random.nextFloat() - 0.5f) * 18f
        val py = cameraY + (random.nextFloat() - 0.5f) * 24f
        val (vx, vy) = when (currentBiome) {
            BiomeType.FIRE_LANDS -> (random.nextFloat() - 0.5f) * 0.5f to -(0.9f + random.nextFloat() * 1.1f)
            BiomeType.ICE_LANDS, BiomeType.AUTUMN_FOREST -> (random.nextFloat() - 0.3f) * 0.6f to (0.5f + random.nextFloat() * 0.7f)
            BiomeType.CHERRY_BLOSSOM -> (0.45f + random.nextFloat() * 0.55f) to (0.42f + random.nextFloat() * 0.48f)
            BiomeType.BAMBOO_GROVE -> (0.36f + random.nextFloat() * 0.48f) to (0.30f + random.nextFloat() * 0.40f)
            BiomeType.SULFUR_SPRINGS -> (random.nextFloat() - 0.5f) * 0.30f to -(0.65f + random.nextFloat() * 0.75f)
            BiomeType.CORAL_REEF -> (random.nextFloat() - 0.5f) * 0.25f to -(0.55f + random.nextFloat() * 0.65f)
            BiomeType.HONEY_HIVE -> (random.nextFloat() - 0.5f) * 0.35f to -(0.18f + random.nextFloat() * 0.28f)
            BiomeType.SKY_ISLANDS -> (0.5f + random.nextFloat() * 0.7f) to (random.nextFloat() - 0.5f) * 0.3f
            BiomeType.MUSHROOM_WASTES -> (random.nextFloat() - 0.5f) * 0.3f to -(0.22f + random.nextFloat() * 0.35f)
            BiomeType.TOXIC_SWAMPS -> (random.nextFloat() - 0.5f) * 0.45f to -(0.18f + random.nextFloat() * 0.30f)
            BiomeType.CRYSTAL_CAVES, BiomeType.LAVENDER_FIELDS -> (random.nextFloat() - 0.5f) * 0.28f to (random.nextFloat() - 0.5f) * 0.28f
            BiomeType.DARK_WASTES -> (random.nextFloat() - 0.5f) * 0.22f to -(0.12f + random.nextFloat() * 0.22f)
            else -> (random.nextFloat() - 0.5f) * 0.4f to -(0.3f + random.nextFloat() * 0.5f)
        }
        val radius = when (currentBiome) {
            BiomeType.TOXIC_SWAMPS, BiomeType.CORAL_REEF, BiomeType.SULFUR_SPRINGS -> 0.08f + random.nextFloat() * 0.11f
            BiomeType.MUSHROOM_WASTES, BiomeType.HONEY_HIVE, BiomeType.BAMBOO_GROVE -> 0.05f + random.nextFloat() * 0.07f
            else -> 0.06f + random.nextFloat() * 0.09f
        }
        particles.add(
            FloatingParticle(
                worldX = px,
                worldY = py,
                vx = vx,
                vy = vy,
                radius = radius,
                color = currentBiome.particleColor,
                alpha = if (currentBiome == BiomeType.TOXIC_SWAMPS) 0.50f else 0.65f,
                life = 0f,
                maxLife = 1.8f + random.nextFloat() * 1.5f
            )
        )
    }

    private fun updateParticles(dt: Float) {
        for (i in particles.lastIndex downTo 0) {
            val p = particles[i]
            val nextLife = p.life + dt
            if (nextLife >= p.maxLife) {
                particles.removeAt(i)
            } else {
                particles[i] = p.copy(
                    worldX = p.worldX + p.vx * dt,
                    worldY = p.worldY + p.vy * dt,
                    life = nextLife
                )
            }
        }
    }

    private fun buildMinimapSnapshot(head: GridPos): MinimapSnapshot {
        val radius = 34
        val step = 2
        val cells = ArrayList<MinimapCell>(1250)
        for (dy in -radius..radius step step) {
            for (dx in -radius..radius step step) {
                val gx = head.x + dx
                val gy = head.y + dy
                if (worldRepo.isExplored(gx, gy)) {
                    val tile = worldRepo.getTile(gx, gy)
                    val biome = tile.tileBiome
                    val isBorder = worldRepo.isExplored(gx + step, gy) && worldRepo.getTile(gx + step, gy).tileBiome != biome ||
                        worldRepo.isExplored(gx, gy + step) && worldRepo.getTile(gx, gy + step).tileBiome != biome
                    cells.add(
                        MinimapCell(
                            dx = dx,
                            dy = dy,
                            colorArgb = biome.accentColor.toArgb(),
                            visited = worldRepo.isVisitedTrail(gx, gy),
                            isBorder = isBorder
                        )
                    )
                }
            }
        }

        val appleOffsets = worldRepo.getApplesSnapshot()
            .filter { kotlin.math.abs(it.pos.x - head.x) <= radius && kotlin.math.abs(it.pos.y - head.y) <= radius }
            .map { GridPos(it.pos.x - head.x, it.pos.y - head.y) to it.type }

        val secrets = worldRepo.getVisibleSecrets(
            head.x - radius,
            head.x + radius,
            head.y - radius,
            head.y + radius
        )
            .filter { worldRepo.isExplored(it.pos.x, it.pos.y) }
            .map { GridPos(it.pos.x - head.x, it.pos.y - head.y) to it.discovered }

        return MinimapSnapshot(
            center = head,
            radius = radius,
            direction = currentDir,
            exploredCells = cells,
            appleOffsets = appleOffsets,
            secretOffsets = secrets
        )
    }

    override fun onCleared() {
        gameLoopJob?.cancel()
        crashJob?.cancel()
        soundEngine.release()
        super.onCleared()
    }
}
