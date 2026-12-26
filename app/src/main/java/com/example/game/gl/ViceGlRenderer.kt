package com.example.game.gl

import android.app.ActivityManager
import android.content.Context
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Log
import com.example.R
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import com.example.game.state.ArmoryPreviewMode
import com.example.game.state.BoatRuntimeState
import com.example.game.state.ClothStyle
import com.example.game.state.CombatMoveType
import com.example.game.state.DropIntroPhase
import com.example.game.state.DropPhase
import com.example.game.state.GameMapId
import com.example.game.state.GameSimulation
import com.example.game.state.GunSkin
import com.example.game.state.HairCustomization
import com.example.game.state.HeroCharacterModel
import com.example.game.state.LootCategory
import com.example.game.state.NpcReactionState
import com.example.game.state.PantsStyle
import com.example.game.state.PedestrianRuntimeState
import com.example.game.state.TimeOfDayPreset
import com.example.game.state.VehicleCameraMode
import com.example.game.state.VehicleRuntimeState
import com.example.game.state.WeaponType
import com.example.game.state.WorldLootItem
import com.example.game.world.CartoonPresets
import com.example.game.world.CharacterAppearance
import com.example.game.world.MaterialSurface
import com.example.game.world.TerrainHeightfield
import com.example.game.world.TreeKind
import java.util.EnumMap
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class AdaptivePerformanceTier {
  LOW,
  MEDIUM,
  HIGH,
}

class ViceGlRenderer(
  private val sim: GameSimulation,
  private val onHudTick: () -> Unit,
  private val appContext: Context? = null,
) : GLSurfaceView.Renderer {

  private data class TerrainChunkRenderEntry(
    val mesh: Mesh,
    val centerX: Float,
    val centerY: Float,
    val centerZ: Float,
    val boundRadius: Float,
  )

  @Volatile var onDynamicResolutionScaleChanged: ((Float) -> Unit)? = null
  @Volatile var currentAdaptiveTier: AdaptivePerformanceTier = AdaptivePerformanceTier.MEDIUM
    private set
  @Volatile var currentDynamicResScale: Float = 1.0f
    private set
  @Volatile var currentFpsEstimate: Float = 60f
    private set
  @Volatile var isSceneReady: Boolean = false
    private set
  @Volatile var startupSequenceActive: Boolean = true
  @Volatile var startupPhase: StartupPhase = StartupPhase.SPLASH
  @Volatile var startupLoadingProgress: Float = 0f
    private set
  @Volatile var startupLoadingStatus: String = "Initializing engine…"
    private set
  @Volatile var startupLoadingElapsedSec: Float = 0f
  @Volatile var startupBurstProgress: Float = 0f
  @Volatile var startupAssetsReady: Boolean = false
    private set
  @Volatile var audioLoadProgressProvider: (() -> Float)? = null
  private var startupArenaRenderer: StartupArenaRenderer? = null
  private val startupCamPos = FloatArray(3)
  private val startupHeroMat = FloatArray(16)
  private var startupHeroAnimTimeSec = 0f

  private var adaptiveLodScale: Float = 1.0f
  private var shadowUpdateIntervalFrames: Int = 2
  private var shadowRenderedOnce: Boolean = false
  private var emaFrameMs: Float = 16.67f
  private var governorFrameAccum: Int = 0
  private var stableFastFrames: Int = 0
  private var botGlbAnimUpdatesThisFrame: Int = 0

  // Allocation-free 6-plane Gribb-Hartmann view frustum (A, B, C, D * 6 planes)
  private val frustumPlanes = FloatArray(24)

  // Hoisted scratch matrices & palette arrays to eliminate per-frame GC stutter in onDrawFrame
  private val carBaseMat = FloatArray(16)
  private val nacelleBaseMat = FloatArray(16)
  private val lootItemBaseMat = FloatArray(16)
  private val smokeColorBuf = FloatArray(3)

  private val terrainBaseColor = floatArrayOf(0.26f, 0.48f, 0.24f)
  private val whiteTowerColor = floatArrayOf(0.92f, 0.94f, 0.96f)
  private val darkHubColor = floatArrayOf(0.22f, 0.25f, 0.30f)
  private val trunkColor = floatArrayOf(0.35f, 0.30f, 0.25f)
  private val palmBarkA = floatArrayOf(0.39f, 0.35f, 0.30f)
  private val palmBarkB = floatArrayOf(0.32f, 0.28f, 0.24f)
  private val pineTrunk = floatArrayOf(0.28f, 0.23f, 0.19f)
  private val palmGreenOuter = floatArrayOf(0.28f, 0.42f, 0.14f)
  private val palmGreenInner = floatArrayOf(0.36f, 0.50f, 0.18f)
  private val shadeGreen1 = floatArrayOf(0.28f, 0.41f, 0.13f)
  private val shadeGreen2 = floatArrayOf(0.36f, 0.48f, 0.16f)
  private val pineGreen1 = floatArrayOf(0.16f, 0.27f, 0.11f)
  private val pineGreen2 = floatArrayOf(0.22f, 0.34f, 0.15f)
  private val acaciaGreen = floatArrayOf(0.32f, 0.42f, 0.14f)
  private val poleColor = floatArrayOf(0.18f, 0.20f, 0.26f)
  private val beaconGoldColor = floatArrayOf(1.0f, 0.72f, 0.16f)
  private val companionRingColor = floatArrayOf(0.20f, 0.94f, 0.72f)
  private val rivalRingColor = floatArrayOf(1.0f, 0.26f, 0.28f)
  private val sosRedColor = floatArrayOf(1.0f, 0.25f, 0.22f)
  private val enemyOutlineColorA = floatArrayOf(1.0f, 0.22f, 0.10f)
  private val enemyOutlineColorB = floatArrayOf(1.0f, 0.36f, 0.12f)
  private val leaderLobbyRingColor = floatArrayOf(1.0f, 0.40f, 0.74f)
  private val glooHandColorA = floatArrayOf(0.24f, 0.92f, 1.0f)
  private val glooHandColorB = floatArrayOf(0.84f, 0.98f, 1.0f)
  private val brassSlugColor = floatArrayOf(0.96f, 0.76f, 0.28f)
  private val hotTrailColor = floatArrayOf(1.0f, 0.90f, 0.45f)
  private val enemyTrailColor = floatArrayOf(1.0f, 0.24f, 0.20f)
  private val windshieldTintColor = floatArrayOf(0.45f, 0.78f, 0.92f)
  private val glooPlayerTintColor = floatArrayOf(0.24f, 0.90f, 1.0f)
  private val glooBotTintColor = floatArrayOf(0.18f, 0.78f, 0.96f)
  private val glooRibTintColor = floatArrayOf(0.84f, 0.98f, 1.0f)
  private val glooPreviewColorA = floatArrayOf(0.24f, 0.94f, 1.0f)
  private val glooPreviewColorB = floatArrayOf(0.76f, 0.99f, 1.0f)
  private val muzzleFlashCoreColor = floatArrayOf(1.0f, 0.96f, 0.84f)
  private val muzzleFlashOuterColor = floatArrayOf(1.0f, 0.62f, 0.16f)
  private val dynamicTracerColor = floatArrayOf(1.0f, 0.88f, 0.29f)
  private val dynamicFlashColor = floatArrayOf(1.0f, 0.62f, 0.16f)
  private val lootGoldColor = floatArrayOf(1.0f, 0.80f, 0.18f)
  private val lootCyanColor = floatArrayOf(0.18f, 0.90f, 0.98f)
  private val lootMintColor = floatArrayOf(0.22f, 0.94f, 0.62f)
  private val lootWhiteColor = floatArrayOf(0.95f, 0.96f, 0.98f)
  private val lootRedColor = floatArrayOf(0.96f, 0.20f, 0.24f)
  private val lootGunDark = floatArrayOf(0.14f, 0.15f, 0.19f)
  private val lootGunSteel = floatArrayOf(0.38f, 0.42f, 0.48f)
  private val lootKevlarSlate = floatArrayOf(0.18f, 0.22f, 0.30f)
  private val lootTitanObsidian = floatArrayOf(0.12f, 0.13f, 0.18f)
  private val lootAmmoRingColor = floatArrayOf(0.95f, 0.72f, 0.22f)
  private val lootAttachRingColor = floatArrayOf(0.32f, 0.92f, 0.85f)
  private val lootGrenadeRingColor = floatArrayOf(0.96f, 0.36f, 0.24f)
  private val lootAmmoBoxColor = floatArrayOf(0.24f, 0.32f, 0.22f)
  private val lootGrenadeBodyColor = floatArrayOf(0.22f, 0.34f, 0.22f)
  private val fragPinRedColor = floatArrayOf(1.0f, 0.14f, 0.14f)
  private val fragArcRedColor = floatArrayOf(1.0f, 0.10f, 0.10f)
  private val fragArcCoreColor = floatArrayOf(1.0f, 0.38f, 0.26f)
  private val fragHandLocalVec = FloatArray(4)
  private val fragHandWorldVec = FloatArray(4)
  private val houseLightPosScratch = FloatArray(8 * 3)
  private val warmBulbColor = floatArrayOf(1.0f, 0.85f, 0.63f)

  private lateinit var worldShader: ShaderProgram
  private lateinit var shadowShader: ShaderProgram
  private lateinit var skyShader: ShaderProgram
  private lateinit var waterShader: ShaderProgram
  private var sunFlareShader: ShaderProgram? = null
  private var sunFlareQuadMesh: Mesh? = null

  private lateinit var boxMesh: Mesh
  private lateinit var cylinderMesh: Mesh
  private lateinit var hexPadMesh: Mesh
  private lateinit var hexPadRingMesh: Mesh
  private lateinit var sphereMesh: Mesh
  private lateinit var palmFrondMesh: Mesh
  private lateinit var carBodyMesh: Mesh
  private lateinit var boatHullMesh: Mesh
  private lateinit var leftWingMesh: Mesh
  private lateinit var rightWingMesh: Mesh
  private lateinit var skyMesh: Mesh
  private lateinit var waterOceanMesh: Mesh
  private var terrainChunks: List<TerrainChunkRenderEntry> = emptyList()
  private lateinit var gabledRoofMesh: Mesh
  private lateinit var coneMesh: Mesh
  private lateinit var boulderMesh: Mesh
  private lateinit var domeMesh: Mesh
  private lateinit var characterRenderer: CartoonCharacterRenderer
  private lateinit var expandedRenderer: ExpandedWorldRenderer
  private lateinit var carInteriorRenderer: CarInteriorRenderer
  private val heroModels = EnumMap<HeroCharacterModel, GlbGpuModel>(HeroCharacterModel::class.java)
  private val heroGlbModel: GlbGpuModel?
    get() =
      heroModels[sim.selectedHeroModel]
        ?: heroModels[HeroCharacterModel.CLASSIC_GLB]
        ?: heroModels.values.firstOrNull()
  private val npcBaseGlbModel: GlbGpuModel?
    get() = heroModels[HeroCharacterModel.CLASSIC_GLB] ?: heroGlbModel
  private val vehicleGlbModels = ConcurrentHashMap<String, VehicleGlbGpuModel>()
  private val weaponGlbModels = ConcurrentHashMap<String, WeaponGlbGpuModel>()
  private val buildingGlbModels = ConcurrentHashMap<String, BuildingGlbGpuModel>()
  private val grassGlbModels = ConcurrentHashMap<String, GrassGlbGpuModel>()
  private val modularHouseBatches = HashMap<String, ModularHouseGpuBatch>()
  private var modularHouseBatchWorldVersion = -1
  private var treeGlbModel: TreeGlbGpuModel? = null
  private var treeInstancedShader: ShaderProgram? = null
  private var airForceOneModel: BuildingGlbGpuModel? = null
  private var carIndianFlagHoodTexId = 0
  private var carIndianFlagSideTexId = 0
  private var lobbyHangarTexId = 0
  private var lobbyHangarImgAspect = 1344f / 756f
  private var lobbyHangarLoadAttempted = false
  private var lobbyBgShader: ShaderProgram? = null
  private var lobbyBgVerts: FloatBuffer? = null
  private val lobbyBgQuadData = FloatArray(16)
  private var cachedHeightWorldVersion = -1
  private var cachedTreeHeights = FloatArray(0)
  private var cachedStreetLightHeights = FloatArray(0)
  private val grassNormalBuf = FloatArray(3)
  private var grassCacheMapId: GameMapId? = null
  private val grassPatchElevCache =
    object : LinkedHashMap<Long, Float>(512, 0.75f, true) {
      override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, Float>?): Boolean = size > 512
    }
  private val grassChunkElevCache =
    object : LinkedHashMap<Long, Float>(768, 0.75f, true) {
      override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, Float>?): Boolean = size > 768
    }
  private val glbPlayerMat = FloatArray(16)
  private val armoryHeroMat = FloatArray(16)
  private val armoryProjMat = FloatArray(16)
  private val armoryViewMat = FloatArray(16)
  private val armoryViewProjMat = FloatArray(16)
  private var armoryCamDist = 2.82f
  private var armoryCamY = 0.526f
  private var armoryCamFov = 46f
  private var armoryStageInitialized = false
  private val glbGunLocalMat = FloatArray(16)
  private val glbGunWorldMat = FloatArray(16)
  private val botGlbMat = FloatArray(16)
  private val botGunLocalMat = FloatArray(16)
  private val botGunWorldMat = FloatArray(16)
  private val scratchBoatBaseMat = FloatArray(16)
  private val scratchParachuteBaseMat = FloatArray(16)
  private val scratchPlaneBaseMat = FloatArray(16)
  private val scratchPlaneLocalMat = FloatArray(16)
  private val boatDeckColor = floatArrayOf(0.84f, 0.78f, 0.70f)
  private val parachuteCordColor = floatArrayOf(0.86f, 0.88f, 0.92f)
  private val parachuteCordOffsets =
    arrayOf(
      floatArrayOf(-0.85f, 2.75f, 0.42f, 14f, -24f),
      floatArrayOf(0.85f, 2.75f, 0.42f, 14f, 24f),
      floatArrayOf(-0.85f, 2.75f, -0.42f, -14f, -24f),
      floatArrayOf(0.85f, 2.75f, -0.42f, -14f, 24f),
    )
  private val parachutePanelColors =
    arrayOf(
      floatArrayOf(0.98f, 0.22f, 0.56f),
      floatArrayOf(0.98f, 0.74f, 0.20f),
      floatArrayOf(0.16f, 0.88f, 0.96f),
      floatArrayOf(0.98f, 0.74f, 0.20f),
      floatArrayOf(0.98f, 0.22f, 0.56f),
    )
  private val parachutePanelX = floatArrayOf(-1.82f, -0.94f, 0f, 0.94f, 1.82f)
  private val parachutePanelY = floatArrayOf(3.86f, 4.18f, 4.30f, 4.18f, 3.86f)
  private val parachutePanelRoll = floatArrayOf(28f, 14f, 0f, -14f, -28f)
  private val ejectedSnapshotScratch = ArrayList<com.example.game.state.EjectedNpcState>(8)
  private val bulletsSnapshotScratch = ArrayList<com.example.game.state.BulletProjectileState>(32)
  private val sparksSnapshotScratch = ArrayList<com.example.game.state.HitSparkState>(32)
  private val glooSnapshotScratch = ArrayList<com.example.game.state.GlooWallState>(16)
  private val smokeSnapshotScratch = ArrayList<com.example.game.state.SkydiveSmokePuff>(32)
  private val lootSnapshotScratch = ArrayList<com.example.game.state.WorldLootItem>(48)
  private val fragSnapshotScratch = ArrayList<com.example.game.state.FragGrenadeState>(8)
  private var frameCounter = 0
  private var lastFrameDtSec = 0.016f

  private data class BotGlbEntry(
    val model: GlbGpuModel,
    var lastUpdateFrame: Int = -1,
  )

  private val botGlbPool =
    object : LinkedHashMap<String, BotGlbEntry>(24, 0.75f, true) {
      override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, BotGlbEntry>?): Boolean {
        val cap = if (isEmulator) 10 else 18
        if (size > cap) {
          eldest?.value?.model?.release()
          return true
        }
        return false
      }
    }

  @Volatile private var pendingMemoryTrimCritical = false
  @Volatile private var pendingMemoryTrimModerate = false

  fun requestMemoryTrim(critical: Boolean) {
    if (critical) {
      pendingMemoryTrimCritical = true
    } else {
      pendingMemoryTrimModerate = true
    }
  }

  private fun clearBotGlbPool() {
    botGlbPool.values.forEach { it.model.release() }
    botGlbPool.clear()
  }

  private fun pruneStaleBotGlbPool(maxAgeFrames: Int) {
    if (botGlbPool.isEmpty()) return
    val iter = botGlbPool.entries.iterator()
    while (iter.hasNext()) {
      val entry = iter.next().value
      if (entry.lastUpdateFrame >= 0 && (frameCounter - entry.lastUpdateFrame) > maxAgeFrames) {
        entry.model.release()
        iter.remove()
      }
    }
  }

  private fun processPendingMemoryTrim() {
    val critical = pendingMemoryTrimCritical
    val moderate = pendingMemoryTrimModerate
    if (!critical && !moderate) return
    pendingMemoryTrimCritical = false
    pendingMemoryTrimModerate = false
    if (critical) {
      clearBotGlbPool()
      grassPatchElevCache.clear()
      grassChunkElevCache.clear()
      startupArenaRenderer?.release()
      startupArenaRenderer = null
    } else {
      pruneStaleBotGlbPool(maxAgeFrames = 120)
      if (grassPatchElevCache.size > 256) grassPatchElevCache.clear()
      if (grassChunkElevCache.size > 256) grassChunkElevCache.clear()
    }
  }

  private var shadowFbo = 0
  private var shadowDepthTex = 0
  private var shadowColorRb = 0
  private var hasShadowMap = false
  private var surfaceReady = false
  private var skyReady = false
  private var worldInitStage = 0
  private var glVersionCached = ""
  private var supportsFragDepth = false
  private var worldLogDepthActive = false
  private var waterLogDepthActive = false
  private val isEmulator = isEmulatorEnvironment()
  private val shadowSize = 768
  private val toneMappingExposure = 0.82f
  private val nearPlane = 0.45f
  private val farPlane = 2200f
  private val logDepthBufFC = (2.0 / kotlin.math.log2((farPlane + 1f).toDouble())).toFloat()

  private val surfaceGeneration = AtomicInteger(0)
  private val stagedTerrainChunks = mutableListOf<TerrainChunkRenderEntry>()
  @Volatile private var preloadedTerrain: List<MeshBuilder.TerrainChunkCpuData>? = null
  @Volatile private var preloadedTerrainVersion = -1
  private var loadedTerrainWorldVersion = -1
  private var stage11StartNs = 0L
  @Volatile private var terrainReloadRunning = false
  @Volatile private var pendingTerrainReload: Pair<Int, List<MeshBuilder.TerrainChunkCpuData>>? = null
  private val preloadedHeroModels = ConcurrentHashMap<HeroCharacterModel, GlbGpuModel.PreloadedGlbData>()
  private val preloadedVehicleModels = ConcurrentHashMap<String, VehicleGlbGpuModel.PreloadedVehicleGlbData>()
  private val preloadedWeaponModels = ConcurrentHashMap<String, WeaponGlbGpuModel.PreloadedWeaponGlbData>()
  private val preloadedBuildingModels = ConcurrentHashMap<String, BuildingGlbGpuModel.PreloadedBuildingGlbData>()
  private val preloadedGrassModels = ConcurrentHashMap<String, GrassGlbGpuModel.PreloadedGrassGlbData>()
  @Volatile private var preloadedTreeModel: TreeGlbGpuModel.PreloadedTreeGlbData? = null
  @Volatile private var preloadedAirForceOne: BuildingGlbGpuModel.PreloadedBuildingGlbData? = null
  @Volatile private var preloadRunning = false
  @Volatile private var preloadingTargetVersion = -1
  @Volatile private var assetPreloadRunning = false
  @Volatile private var baseAssetsAttempted = false
  private val attemptedHeroModels = ConcurrentHashMap.newKeySet<HeroCharacterModel>()
  private val requestedHeroQueue = ConcurrentLinkedQueue<HeroCharacterModel>()
  private val attemptedCityAssetGroups = ConcurrentHashMap.newKeySet<String>()

  private fun resolveVehicleGlbModel(modelAssetPath: String?): VehicleGlbGpuModel? {
    val path = modelAssetPath ?: return null
    return vehicleGlbModels[VehicleGlbGpuModel.normalizeKey(path)]
  }

  private fun resolveWeaponGlbModel(modelAssetPath: String?): WeaponGlbGpuModel? {
    val path = modelAssetPath ?: return null
    return weaponGlbModels[WeaponGlbGpuModel.normalizeKey(path)]
  }

  private fun resolveBuildingGlbModel(modelAssetPath: String?): BuildingGlbGpuModel? {
    val path = modelAssetPath ?: return null
    return buildingGlbModels[BuildingGlbGpuModel.normalizeKey(path)]
  }

  private var viewWidth = 1280
  private var viewHeight = 720
  private var lastFrameNs = System.nanoTime()
  private var elapsedTimeSec = 0f
  private var nextFrameDeadlineNs = System.nanoTime()
  private var hudAccumSec = 0f

  private val viewMat = FloatArray(16)
  private val projMat = FloatArray(16)
  private val viewProjMat = FloatArray(16)
  private val lightViewMat = FloatArray(16)
  private val lightProjMat = FloatArray(16)
  private val lightViewProjMat = FloatArray(16)
  private val modelMat = FloatArray(16)
  private val tmpMat = FloatArray(16)
  private val mvpMat = FloatArray(16)
  private val skyViewMat = FloatArray(16)
  private val lightWorldFocus = FloatArray(4)
  private val lightViewFocus = FloatArray(4)

  private val sunDir = FloatArray(3)
  private val sunColor = FloatArray(3)
  private val skyZenith = FloatArray(3)
  private val skyHorizon = FloatArray(3)
  private var nightFactor = 0.0f
  private var sunsetFactor = 0.0f
  private var sunFlareVisibility = 0.0f
  private val sunProjVec = FloatArray(4)
  private val sunViewVec = FloatArray(4)

  private val playerAppearance = CartoonPresets.PLAYER_HERO
  private val lobbyRingGold = floatArrayOf(1.0f, 0.78f, 0.24f)
  private val lobbyRingCyan = floatArrayOf(0.18f, 0.90f, 0.96f)

  private fun currentPlayerAppearance() = sim.currentHeroAppearance()

  override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
    surfaceGeneration.incrementAndGet()
    surfaceReady = false
    isSceneReady = false
    skyReady = false
    hasShadowMap = false
    shadowRenderedOnce = false
    worldInitStage = 0
    stage11StartNs = 0L
    stagedTerrainChunks.clear()
    terrainChunks = emptyList()
    loadedTerrainWorldVersion = -1
    preloadedTerrain = null
    pendingTerrainReload = null
    clearBotGlbPool()
    heroModels.values.forEach { it.release() }
    heroModels.clear()
    preloadedHeroModels.values.forEach { it.recycleBitmaps() }
    preloadedHeroModels.clear()
    vehicleGlbModels.values.forEach { it.release() }
    vehicleGlbModels.clear()
    preloadedVehicleModels.values.forEach { it.recycleBitmaps() }
    preloadedVehicleModels.clear()
    weaponGlbModels.values.forEach { it.release() }
    weaponGlbModels.clear()
    preloadedWeaponModels.values.forEach { it.recycleBitmaps() }
    preloadedWeaponModels.clear()
    buildingGlbModels.values.forEach { it.release() }
    buildingGlbModels.clear()
    preloadedBuildingModels.values.forEach { it.recycleBitmaps() }
    preloadedBuildingModels.clear()
    grassGlbModels.values.forEach { it.release() }
    grassGlbModels.clear()
    modularHouseBatches.values.forEach { it.release() }
    modularHouseBatches.clear()
    modularHouseBatchWorldVersion = -1
    preloadedGrassModels.values.forEach { it.recycleBitmaps() }
    preloadedGrassModels.clear()
    treeGlbModel?.release()
    treeGlbModel = null
    treeInstancedShader?.release()
    treeInstancedShader = null
    preloadedTreeModel?.recycleBitmaps()
    preloadedTreeModel = null
    airForceOneModel?.release()
    airForceOneModel = null
    if (carIndianFlagHoodTexId != 0 || carIndianFlagSideTexId != 0) {
      val del = intArrayOf(carIndianFlagHoodTexId, carIndianFlagSideTexId).filter { it != 0 }.toIntArray()
      if (del.isNotEmpty()) GLES20.glDeleteTextures(del.size, del, 0)
      carIndianFlagHoodTexId = 0
      carIndianFlagSideTexId = 0
    }
    if (lobbyHangarTexId != 0) {
      GLES20.glDeleteTextures(1, intArrayOf(lobbyHangarTexId), 0)
      lobbyHangarTexId = 0
    }
    lobbyHangarLoadAttempted = false
    lobbyBgShader?.release()
    lobbyBgShader = null
    lobbyBgVerts = null
    startupArenaRenderer?.release()
    startupArenaRenderer = null
    preloadedAirForceOne?.recycleBitmaps()
    preloadedAirForceOne = null
    baseAssetsAttempted = false
    attemptedHeroModels.clear()
    requestedHeroQueue.clear()
    attemptedCityAssetGroups.clear()
    try {
      glVersionCached = GLES20.glGetString(GLES20.GL_VERSION).orEmpty()
      val extensions = GLES20.glGetString(GLES20.GL_EXTENSIONS).orEmpty()
      supportsFragDepth = extensions.contains("GL_EXT_frag_depth")
      val renderer = GLES20.glGetString(GLES20.GL_RENDERER).orEmpty()
      configureAdaptiveTierForHardware(renderer)
      Log.i(
        "ViceGL",
        "GL_VERSION=$glVersionCached | GL_RENDERER=$renderer | frag_depth=$supportsFragDepth | tier=$currentAdaptiveTier",
      )

      GLES20.glEnable(GLES20.GL_DEPTH_TEST)
      GLES20.glEnable(GLES20.GL_CULL_FACE)
      GLES20.glCullFace(GLES20.GL_BACK)

      // Keep onSurfaceCreated ultra-fast (<2ms) with zero shader compilation so Frame 1 swaps
      // immediately and satisfies Android's wmsSync-VRI[MainActivity] SurfaceSyncGroup cleanly.
      lastFrameNs = System.nanoTime()
      surfaceReady = true
    } catch (t: Throwable) {
      Log.e("ViceGL", "Failed in onSurfaceCreated", t)
      surfaceReady = false
    }
  }

  private fun initSkyResources() {
    val primarySky = ShaderProgram(ViceShaders.SKY_VERTEX, ViceShaders.SKY_FRAGMENT)
    skyShader =
      if (primarySky.programId != 0) {
        primarySky
      } else {
        Log.w("ViceGL", "Using fallback sky shader")
        ShaderProgram(ViceShaders.SKY_VERTEX, ViceShaders.SKY_FRAGMENT_FALLBACK)
      }
    skyMesh = MeshBuilder.createSphere(rings = 16, sectors = 24, inverted = true)
    sunFlareShader?.release()
    sunFlareShader = ShaderProgram(ViceShaders.SUN_FLARE_VERTEX, ViceShaders.SUN_FLARE_FRAGMENT).takeIf { it.programId != 0 }
    sunFlareQuadMesh?.release()
    sunFlareQuadMesh =
      Mesh(
        vertices =
          floatArrayOf(
            -1f, -1f, 0f, 0f, 0f, 1f, 0f, 0f,
             1f, -1f, 0f, 0f, 0f, 1f, 1f, 0f,
             1f,  1f, 0f, 0f, 0f, 1f, 1f, 1f,
            -1f,  1f, 0f, 0f, 0f, 1f, 0f, 1f,
          ),
        indices = shortArrayOf(0, 1, 2, 0, 2, 3),
      )
    skyReady = true
  }

  private fun startTerrainPreloadIfNeeded() {
    val targetVer = sim.worldVersion
    if (preloadRunning || preloadedTerrain != null || loadedTerrainWorldVersion == targetVer) return
    preloadRunning = true
    val targetMap = sim.activeMapId
    preloadingTargetVersion = targetVer
    val terrainWorker =
      Thread(
        {
          runCatching { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND) }
          try {
            val chunks = MeshBuilder.buildPanoramaTerrainChunksCpuData(targetMap)
            preloadedTerrainVersion = targetVer
            preloadedTerrain = chunks
          } catch (err: Throwable) {
            Log.e("ViceGL", "Background terrain preload failed", err)
          } finally {
            preloadRunning = false
          }
        },
        "ViceTerrainPreload",
      )
    terrainWorker.priority = Thread.MIN_PRIORITY
    terrainWorker.isDaemon = true
    terrainWorker.start()
  }

  private fun hasPendingGpuUploads(): Boolean =
    preloadedHeroModels.isNotEmpty() ||
      preloadedVehicleModels.isNotEmpty() ||
      preloadedWeaponModels.isNotEmpty() ||
      preloadedBuildingModels.isNotEmpty() ||
      preloadedGrassModels.isNotEmpty() ||
      preloadedAirForceOne != null

  /**
   * Backpressure gate: pauses the single background loader until the GL thread uploads and
   * releases the previously parsed GLB asset, keeping peak Java heap tightly bounded.
   */
  private fun waitForUploadQueueDrain(expectedGen: Int, maxWaitMs: Long = 4500L): Boolean {
    val deadline = System.nanoTime() + maxWaitMs * 1_000_000L
    while (surfaceGeneration.get() == expectedGen && hasPendingGpuUploads()) {
      if (System.nanoTime() >= deadline) break
      try {
        Thread.sleep(24L)
      } catch (_: InterruptedException) {
        return false
      }
    }
    return surfaceGeneration.get() == expectedGen
  }

  private fun preloadSingleHeroModel(ctx: Context?, model: HeroCharacterModel): GlbGpuModel.PreloadedGlbData? =
    when (model) {
      HeroCharacterModel.CLASSIC_GLB ->
        GlbGpuModel.preloadHeroWithFallback(
          context = ctx,
          targetHeightMeters = GlbGpuModel.TARGET_HERO_HEIGHT_METERS,
        )
      HeroCharacterModel.SHIFU_FF ->
        GlbGpuModel.preloadFromAssets(
          context = ctx,
          assetPath = GlbGpuModel.SHIFU_FF_GLB_ASSET,
          targetHeightMeters = GlbGpuModel.TARGET_HERO_HEIGHT_METERS,
          isPrimaryHeroAsset = false,
        )
      HeroCharacterModel.NEYMAR_GLB ->
        GlbGpuModel.preloadFromAssets(
          context = ctx,
          assetPath = GlbGpuModel.NEYMAR_GLB_ASSET,
          targetHeightMeters = GlbGpuModel.TARGET_HERO_HEIGHT_METERS,
          isPrimaryHeroAsset = false,
        )
    }

  private fun hasPendingCityGroups(): Boolean {
    val activeAssets = sim.world.glbBuildings.map { BuildingGlbGpuModel.normalizeKey(it.assetPath) }.toSet()
    if (activeAssets.any { it.startsWith(BuildingGlbGpuModel.PACK15_HOUSE_PREFIX) } &&
      "pack15_split" !in attemptedCityAssetGroups
    ) {
      return true
    }
    if (activeAssets.any { it.startsWith(BuildingGlbGpuModel.CITYV2_HOUSE_PREFIX) } &&
      "cityv2_split" !in attemptedCityAssetGroups
    ) {
      return true
    }
    return listOf(
      BuildingGlbGpuModel.LOW_POLY_CITY_V2_GLB_ASSET,
      BuildingGlbGpuModel.PACK_15_BUILDING_GLB_ASSET,
    ).any { assetPath ->
      val key = BuildingGlbGpuModel.normalizeKey(assetPath)
      key in activeAssets &&
        key !in attemptedCityAssetGroups &&
        !buildingGlbModels.containsKey(key) &&
        !preloadedBuildingModels.containsKey(key)
    }
  }

  /**
   * Single sequential low-priority GLB/FBX loader with strict backpressure and lazy hero loading.
   * Ensures at most ONE 3D asset is decoded on the Java heap at any instant, eliminating OOM spikes.
   */
  private fun ensureSequentialAssetPreloadRunning() {
    val selectedHero = sim.selectedHeroModel
    if (!heroModels.containsKey(selectedHero) &&
      !preloadedHeroModels.containsKey(selectedHero) &&
      attemptedHeroModels.add(selectedHero)
    ) {
      requestedHeroQueue.offer(selectedHero)
    }
    if (selectedHero != HeroCharacterModel.CLASSIC_GLB &&
      !heroModels.containsKey(HeroCharacterModel.CLASSIC_GLB) &&
      !preloadedHeroModels.containsKey(HeroCharacterModel.CLASSIC_GLB) &&
      attemptedHeroModels.add(HeroCharacterModel.CLASSIC_GLB)
    ) {
      requestedHeroQueue.offer(HeroCharacterModel.CLASSIC_GLB)
    }

    val needsWork = requestedHeroQueue.isNotEmpty() || !baseAssetsAttempted || hasPendingCityGroups()
    if (!needsWork || assetPreloadRunning) return

    assetPreloadRunning = true
    val myGen = surfaceGeneration.get()
    val ctx = appContext
    val worker =
      Thread(
        {
          runCatching { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND) }
          try {
            fun drainHeroRequests(): Boolean {
              while (surfaceGeneration.get() == myGen) {
                val heroType = requestedHeroQueue.poll() ?: break
                if (heroModels.containsKey(heroType) || preloadedHeroModels.containsKey(heroType)) continue
                try {
                  val loaded = preloadSingleHeroModel(ctx, heroType)
                  if (loaded != null) {
                    if (surfaceGeneration.get() == myGen) {
                      preloadedHeroModels[heroType] = loaded
                    } else {
                      loaded.recycleBitmaps()
                      return false
                    }
                  }
                } catch (t: Throwable) {
                  Log.e("ViceGL", "Failed loading hero model $heroType", t)
                }
                if (!waitForUploadQueueDrain(myGen)) return false
              }
              return surfaceGeneration.get() == myGen
            }

            // 1. Selected hero + bot base hero FIRST (other heroes stay unloaded until user selects them)
            if (!drainHeroRequests()) return@Thread

            if (!baseAssetsAttempted && surfaceGeneration.get() == myGen) {
              baseAssetsAttempted = true

              // 2. Preload equipped weapon GLB first, then all 11 new GLB guns sequentially
              val equippedAsset = sim.equippedWeapon.modelAssetPath?.trimStart('/')
              val weaponSpecs =
                if (equippedAsset != null) {
                  val eqKey = WeaponGlbGpuModel.normalizeKey(equippedAsset)
                  val first = WeaponGlbGpuModel.ALL_GUN_SPECS.filter { WeaponGlbGpuModel.normalizeKey(it.assetPath) == eqKey }
                  val rest = WeaponGlbGpuModel.ALL_GUN_SPECS.filter { WeaponGlbGpuModel.normalizeKey(it.assetPath) != eqKey }
                  first + rest
                } else {
                  WeaponGlbGpuModel.ALL_GUN_SPECS
                }
              for (spec in weaponSpecs) {
                if (!drainHeroRequests()) return@Thread
                val key = WeaponGlbGpuModel.normalizeKey(spec.assetPath)
                if (!weaponGlbModels.containsKey(key) && !preloadedWeaponModels.containsKey(key)) {
                  try {
                    val loaded =
                      WeaponGlbGpuModel.preloadFromAssets(
                        context = ctx,
                        assetPath = spec.assetPath,
                        targetLengthMeters = spec.targetLengthMeters,
                      )
                    if (loaded != null) {
                      if (surfaceGeneration.get() == myGen) preloadedWeaponModels[key] = loaded
                      else loaded.recycleBitmaps()
                    }
                  } catch (t: Throwable) {
                    Log.e("ViceGL", "Weapon GLB preload failed for ${spec.assetPath}", t)
                  }
                  if (!waitForUploadQueueDrain(myGen)) return@Thread
                }
              }

              // 3. Air Force One drop plane
              if (!drainHeroRequests()) return@Thread
              if (airForceOneModel == null && preloadedAirForceOne == null) {
                try {
                  val loaded =
                    BuildingGlbGpuModel.preloadFromAssets(
                      context = ctx,
                      assetPath = BuildingGlbGpuModel.AIR_FORCE_ONE_GLB_ASSET,
                      targetMaxHorizontalMeters = BuildingGlbGpuModel.TARGET_AIR_FORCE_ONE_LENGTH_METERS,
                    )
                  if (loaded != null) {
                    if (surfaceGeneration.get() == myGen) preloadedAirForceOne = loaded
                    else loaded.recycleBitmaps()
                  }
                } catch (t: Throwable) {
                  Log.e("ViceGL", "Air Force One GLB preload failed", t)
                }
                if (!waitForUploadQueueDrain(myGen)) return@Thread
              }
            }

            // 4. Active map split houses & city packs (one pack at a time, fully drained before next)
            val activeAssets = sim.world.glbBuildings.map { BuildingGlbGpuModel.normalizeKey(it.assetPath) }.toSet()
            if (activeAssets.any { it.startsWith(BuildingGlbGpuModel.PACK15_HOUSE_PREFIX) } &&
              attemptedCityAssetGroups.add("pack15_split")
            ) {
              if (!drainHeroRequests()) return@Thread
              try {
                val splitMap =
                  BuildingGlbGpuModel.preloadSplitBuildingsFromAssets(
                    context = ctx,
                    sourceAssetPath = BuildingGlbGpuModel.PACK_15_BUILDING_GLB_ASSET,
                    subVolumes = BuildingGlbGpuModel.PACK15_HOUSE_SUBVOLUMES,
                  )
                if (surfaceGeneration.get() == myGen) {
                  for ((k, data) in splitMap) {
                    if (!buildingGlbModels.containsKey(k)) preloadedBuildingModels[k] = data
                  }
                } else {
                  splitMap.values.forEach { it.recycleBitmaps() }
                  return@Thread
                }
              } catch (t: Throwable) {
                Log.e("ViceGL", "Pack15 split buildings preload failed", t)
              }
              if (!waitForUploadQueueDrain(myGen, maxWaitMs = 8000L)) return@Thread
            }

            if (activeAssets.any { it.startsWith(BuildingGlbGpuModel.CITYV2_HOUSE_PREFIX) } &&
              attemptedCityAssetGroups.add("cityv2_split")
            ) {
              if (!drainHeroRequests()) return@Thread
              try {
                val splitMap =
                  BuildingGlbGpuModel.preloadSplitBuildingsFromAssets(
                    context = ctx,
                    sourceAssetPath = BuildingGlbGpuModel.LOW_POLY_CITY_V2_GLB_ASSET,
                    subVolumes = BuildingGlbGpuModel.CITYV2_HOUSE_SUBVOLUMES,
                  )
                if (surfaceGeneration.get() == myGen) {
                  for ((k, data) in splitMap) {
                    if (!buildingGlbModels.containsKey(k)) preloadedBuildingModels[k] = data
                  }
                } else {
                  splitMap.values.forEach { it.recycleBitmaps() }
                  return@Thread
                }
              } catch (t: Throwable) {
                Log.e("ViceGL", "CityV2 split buildings preload failed", t)
              }
              if (!waitForUploadQueueDrain(myGen, maxWaitMs = 8000L)) return@Thread
            }

            val fullCityTargets =
              listOf(
                BuildingGlbGpuModel.LOW_POLY_CITY_V2_GLB_ASSET to BuildingGlbGpuModel.TARGET_LOW_POLY_CITY_V2_SPAN_METERS,
                BuildingGlbGpuModel.PACK_15_BUILDING_GLB_ASSET to BuildingGlbGpuModel.TARGET_PACK_15_BUILDING_SPAN_METERS,
              )
            for ((assetPath, spanMeters) in fullCityTargets) {
              if (!drainHeroRequests()) return@Thread
              val key = BuildingGlbGpuModel.normalizeKey(assetPath)
              if (key in activeAssets &&
                !buildingGlbModels.containsKey(key) &&
                !preloadedBuildingModels.containsKey(key) &&
                attemptedCityAssetGroups.add(key)
              ) {
                try {
                  val loaded =
                    BuildingGlbGpuModel.preloadFromAssets(
                      context = ctx,
                      assetPath = assetPath,
                      targetMaxHorizontalMeters = spanMeters,
                      preserveYUp = true,
                      forceDoubleSided = true,
                    )
                  if (loaded != null) {
                    if (surfaceGeneration.get() == myGen) preloadedBuildingModels[key] = loaded
                    else loaded.recycleBitmaps()
                  }
                } catch (t: Throwable) {
                  Log.e("ViceGL", "Full city pack preload failed for $assetPath", t)
                }
                if (!waitForUploadQueueDrain(myGen)) return@Thread
              }
            }

            // 5. Landmark factories (one at a time)
            val factoryTargets =
              listOf(
                BuildingGlbGpuModel.SEWING_FACTORY_GLB_ASSET to BuildingGlbGpuModel.TARGET_SEWING_FACTORY_SPAN_METERS,
                BuildingGlbGpuModel.ABANDONED_FACTORY_GLB_ASSET to BuildingGlbGpuModel.TARGET_ABANDONED_FACTORY_SPAN_METERS,
              )
            for ((assetPath, maxHorizMeters) in factoryTargets) {
              if (!drainHeroRequests()) return@Thread
              val key = BuildingGlbGpuModel.normalizeKey(assetPath)
              if (!buildingGlbModels.containsKey(key) &&
                !preloadedBuildingModels.containsKey(key) &&
                attemptedCityAssetGroups.add("factory:$key")
              ) {
                try {
                  val loaded =
                    BuildingGlbGpuModel.preloadFromAssets(
                      context = ctx,
                      assetPath = assetPath,
                      targetMaxHorizontalMeters = maxHorizMeters,
                    )
                  if (loaded != null) {
                    if (surfaceGeneration.get() == myGen) preloadedBuildingModels[key] = loaded
                    else loaded.recycleBitmaps()
                  }
                } catch (t: Throwable) {
                  Log.e("ViceGL", "Factory GLB preload failed for $assetPath", t)
                }
                if (!waitForUploadQueueDrain(myGen)) return@Thread
              }
            }

            // 6. Supercars (one at a time)
            val vehicleTargets =
              listOf(
                VehicleGlbGpuModel.BUGATTI_DIVO_GLB_ASSET to VehicleGlbGpuModel.TARGET_BUGATTI_LENGTH_METERS,
                VehicleGlbGpuModel.NISSAN_GTR_GLB_ASSET to VehicleGlbGpuModel.TARGET_NISSAN_GTR_LENGTH_METERS,
              )
            for ((assetPath, lenMeters) in vehicleTargets) {
              if (!drainHeroRequests()) return@Thread
              val key = VehicleGlbGpuModel.normalizeKey(assetPath)
              if (!vehicleGlbModels.containsKey(key) &&
                !preloadedVehicleModels.containsKey(key) &&
                attemptedCityAssetGroups.add("vehicle:$key")
              ) {
                try {
                  val loaded =
                    VehicleGlbGpuModel.preloadFromAssets(
                      context = ctx,
                      assetPath = assetPath,
                      targetLengthMeters = lenMeters,
                    )
                  if (loaded != null) {
                    if (surfaceGeneration.get() == myGen) preloadedVehicleModels[key] = loaded
                    else loaded.recycleBitmaps()
                  }
                } catch (t: Throwable) {
                  Log.e("ViceGL", "Vehicle GLB preload failed for $assetPath", t)
                }
                if (!waitForUploadQueueDrain(myGen)) return@Thread
              }
            }

            // 6B. Realistic Forest Tree GLB (`low_poly_tree.glb`) for instanced scatter
            if (treeGlbModel == null &&
              preloadedTreeModel == null &&
              attemptedCityAssetGroups.add("tree:low_poly_tree")
            ) {
              try {
                val loadedTree = TreeGlbGpuModel.preloadFromAssets(context = ctx)
                if (loadedTree != null) {
                  if (surfaceGeneration.get() == myGen) preloadedTreeModel = loadedTree
                  else loadedTree.recycleBitmaps()
                }
              } catch (t: Throwable) {
                Log.e("ViceGL", "Tree GLB preload failed", t)
              }
              if (!waitForUploadQueueDrain(myGen)) return@Thread
            }

            // 7. Grass foliage packs (one at a time, loaded last after core world is live)
            val grassTargets =
              listOf(
                Triple(GrassGlbGpuModel.SIMPLE_GRASS_CHUNKS_GLB_ASSET, true, 0.78f),
                Triple(GrassGlbGpuModel.GRASS_PATCH_GLB_ASSET, false, 3.1f),
              )
            for ((assetPath, isChunkPack, maxHorizMeters) in grassTargets) {
              if (!drainHeroRequests()) return@Thread
              val key = GrassGlbGpuModel.normalizeKey(assetPath)
              if (!grassGlbModels.containsKey(key) &&
                !preloadedGrassModels.containsKey(key) &&
                attemptedCityAssetGroups.add("grass:$key")
              ) {
                try {
                  val loaded =
                    GrassGlbGpuModel.preloadFromAssets(
                      context = ctx,
                      assetPath = assetPath,
                      isChunkPack = isChunkPack,
                      targetMaxHorizontalMeters = maxHorizMeters,
                    )
                  if (loaded != null) {
                    if (surfaceGeneration.get() == myGen) preloadedGrassModels[key] = loaded
                    else loaded.recycleBitmaps()
                  }
                } catch (t: Throwable) {
                  Log.e("ViceGL", "Grass GLB preload failed for $assetPath", t)
                }
                if (!waitForUploadQueueDrain(myGen)) return@Thread
              }
            }

            // Catch any hero switch requested while the loop above ran
            drainHeroRequests()
          } catch (err: Throwable) {
            Log.e("ViceGL", "Sequential GLB asset preload failed", err)
          } finally {
            assetPreloadRunning = false
          }
        },
        "ViceAssetPreload",
      )
    worker.priority = Thread.MIN_PRIORITY
    worker.isDaemon = true
    worker.start()
  }

  private fun initShadowShader() {
    shadowShader = ShaderProgram(ViceShaders.SHADOW_VERTEX, ViceShaders.SHADOW_FRAGMENT)
  }

  private fun initWaterShader() {
    var chosen: ShaderProgram? = null
    if (supportsFragDepth) {
      val logWater = ShaderProgram(ViceShaders.waterVertex(true), ViceShaders.waterFragment(true))
      if (logWater.programId != 0) {
        chosen = logWater
        waterLogDepthActive = true
      }
    }
    if (chosen == null) {
      val stdWater = ShaderProgram(ViceShaders.WATER_VERTEX, ViceShaders.WATER_FRAGMENT)
      if (stdWater.programId != 0) {
        chosen = stdWater
      }
      waterLogDepthActive = false
    }
    if (chosen == null || chosen.programId == 0) {
      Log.w("ViceGL", "Using fallback water shader")
      chosen = ShaderProgram(ViceShaders.WATER_VERTEX_FALLBACK, ViceShaders.WATER_FRAGMENT_FALLBACK)
      waterLogDepthActive = false
    }
    waterShader = chosen
  }

  private fun initBaseMeshes() {
    boxMesh = MeshBuilder.createUnitBox()
    cylinderMesh = MeshBuilder.createCylinder(segments = 16)
    hexPadMesh = MeshBuilder.createCylinder(segments = 6, radiusTop = 0.47f, radiusBottom = 0.52f)
    hexPadRingMesh = MeshBuilder.createCylinder(segments = 6, radiusTop = 0.50f, radiusBottom = 0.50f)
    sphereMesh = MeshBuilder.createSphere(rings = 12, sectors = 18, inverted = false)
    palmFrondMesh = MeshBuilder.createPalmFrond()
    carBodyMesh = MeshBuilder.createSportsCarBody()
    boatHullMesh = MeshBuilder.createBoatHull()
    leftWingMesh = MeshBuilder.createSweptWing(rightSide = false)
    rightWingMesh = MeshBuilder.createSweptWing(rightSide = true)
    waterOceanMesh = MeshBuilder.createWaterPlane(size = 3600f, grid = if (isEmulator) 64 else 92)
    gabledRoofMesh = MeshBuilder.createGabledRoofMesh()
    coneMesh = MeshBuilder.createConeMesh(segments = 12)
    boulderMesh = MeshBuilder.createRuggedBoulderMesh()
    domeMesh = MeshBuilder.createDomeMesh(rings = 8, sectors = 18)
    val characterMeshes = CharacterMeshBuilder.CharacterMeshes(boxMesh, cylinderMesh, sphereMesh)
    characterRenderer = CartoonCharacterRenderer(characterMeshes)
    expandedRenderer =
      ExpandedWorldRenderer(
        boxMesh = boxMesh,
        cylinderMesh = cylinderMesh,
        sphereMesh = sphereMesh,
        leftWingMesh = leftWingMesh,
        rightWingMesh = rightWingMesh,
        characterRenderer = characterRenderer,
      )
    carInteriorRenderer = CarInteriorRenderer(boxMesh = boxMesh, cylinderMesh = cylinderMesh)
  }

  private fun initShadowFbo(glVersion: String) {
    try {
      if (shadowShader.programId == 0) {
        hasShadowMap = false
        return
      }
      val extensions = GLES20.glGetString(GLES20.GL_EXTENSIONS).orEmpty()
      val supportsDepthTex =
        extensions.contains("OES_depth_texture") ||
          extensions.contains("ANGLE_depth_texture") ||
          glVersion.contains("ES 3.")
      if (!supportsDepthTex) {
        hasShadowMap = false
        return
      }
      while (GLES20.glGetError() != GLES20.GL_NO_ERROR) {}

      val fbos = IntArray(1)
      val texs = IntArray(1)
      val rbs = IntArray(1)
      GLES20.glGenFramebuffers(1, fbos, 0)
      GLES20.glGenTextures(1, texs, 0)
      GLES20.glGenRenderbuffers(1, rbs, 0)
      shadowFbo = fbos[0]
      shadowDepthTex = texs[0]
      shadowColorRb = rbs[0]
      if (shadowFbo == 0 || shadowDepthTex == 0) {
        hasShadowMap = false
        return
      }

      GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, shadowDepthTex)
      GLES20.glTexImage2D(
        GLES20.GL_TEXTURE_2D,
        0,
        GLES20.GL_DEPTH_COMPONENT,
        shadowSize,
        shadowSize,
        0,
        GLES20.GL_DEPTH_COMPONENT,
        GLES20.GL_UNSIGNED_SHORT,
        null,
      )
      GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST)
      GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
      GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
      GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

      GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, shadowFbo)
      GLES20.glFramebufferTexture2D(
        GLES20.GL_FRAMEBUFFER,
        GLES20.GL_DEPTH_ATTACHMENT,
        GLES20.GL_TEXTURE_2D,
        shadowDepthTex,
        0,
      )
      if (shadowColorRb != 0) {
        GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, shadowColorRb)
        GLES20.glRenderbufferStorage(GLES20.GL_RENDERBUFFER, GLES20.GL_RGB565, shadowSize, shadowSize)
        GLES20.glFramebufferRenderbuffer(
          GLES20.GL_FRAMEBUFFER,
          GLES20.GL_COLOR_ATTACHMENT0,
          GLES20.GL_RENDERBUFFER,
          shadowColorRb,
        )
      }

      val status = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)
      val err = GLES20.glGetError()
      hasShadowMap = (status == GLES20.GL_FRAMEBUFFER_COMPLETE && err == GLES20.GL_NO_ERROR)
      GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, 0)
      GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
      GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
    } catch (t: Throwable) {
      Log.w("ViceGL", "Shadow FBO disabled due to driver quirk", t)
      hasShadowMap = false
      runCatching {
        GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, 0)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
      }
    }
  }

  override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
    viewWidth = width.coerceAtLeast(1)
    viewHeight = height.coerceAtLeast(1)
    sim.viewportAspect = (viewWidth.toFloat() / viewHeight.toFloat()).coerceIn(0.45f, 3.2f)
    GLES20.glViewport(0, 0, viewWidth, viewHeight)
  }

  private fun renderBootSkyFrame() {
    try {
      updateAtmosphere()
      GLES20.glViewport(0, 0, viewWidth, viewHeight)
      GLES20.glClearColor(skyHorizon[0], skyHorizon[1], skyHorizon[2], 1f)
      GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
      if (!skyReady) return
      val aspect = (viewWidth.toFloat() / viewHeight.coerceAtLeast(1).toFloat()).coerceIn(0.25f, 4.0f)
      Matrix.perspectiveM(projMat, 0, sim.camFovDeg.coerceIn(15f, 110f), aspect, nearPlane, farPlane)
      Matrix.setLookAtM(
        viewMat,
        0,
        sim.camPos.x,
        sim.camPos.y,
        sim.camPos.z,
        sim.camLookAt.x,
        sim.camLookAt.y,
        sim.camLookAt.z,
        0f,
        1f,
        0f,
      )
      drawSkyDome()
    } catch (t: Throwable) {
      Log.e("ViceGL", "Boot sky frame error", t)
    }
  }

  override fun onDrawFrame(gl: GL10?) {
    if (!surfaceReady) {
      GLES20.glClearColor(0.08f, 0.06f, 0.14f, 1f)
      GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
      return
    }

    if (worldInitStage < 12) {
      if (startupSequenceActive && startupPhase == StartupPhase.SPLASH) {
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
      } else if (startupSequenceActive && startupPhase == StartupPhase.LOADING) {
        drawStartupArenaFrame(dtSec = 0.016f, isBurst = false, allowHeroDraw = false)
      } else {
        renderBootSkyFrame()
      }
      updateRealStartupLoadingProgress()
      try {
        when (worldInitStage) {
          0 -> {
            // Frame 1: pure clear swap (<5ms) so initial wmsSync-VRI[MainActivity]#1 completes instantly
            worldInitStage = 1
          }
          1 -> {
            initSkyResources()
            worldInitStage = 2
          }
          in 2..4 -> {
            // Fast sky swaps let Window/Insets SurfaceSyncGroup transactions finish well under 100ms
            worldInitStage++
          }
          5 -> {
            // Only kick off lightweight terrain calculation after initial frames have committed cleanly
            startTerrainPreloadIfNeeded()
            worldInitStage = 6
          }
          6 -> {
            initShadowShader()
            worldInitStage = 7
          }
          7 -> {
            initWaterShader()
            worldInitStage = 8
          }
          8 -> {
            initBaseMeshes()
            initCarIndianFlagTextures()
            worldInitStage = 9
          }
          9 -> {
            var chosenWorld: ShaderProgram? = null
            if (supportsFragDepth) {
              val logWorld = ShaderProgram(ViceShaders.worldVertex(true), ViceShaders.worldFragment(true))
              if (logWorld.programId != 0) {
                chosenWorld = logWorld
                worldLogDepthActive = true
              }
            }
            if (chosenWorld == null) {
              val stdWorld = ShaderProgram(ViceShaders.WORLD_VERTEX, ViceShaders.WORLD_FRAGMENT)
              if (stdWorld.programId != 0) {
                chosenWorld = stdWorld
              }
              worldLogDepthActive = false
            }
            if (chosenWorld == null || chosenWorld.programId == 0) {
              Log.w("ViceGL", "Primary world shader failed to compile/link; activating ES 2.0 fallback shader")
              chosenWorld = ShaderProgram(ViceShaders.WORLD_VERTEX_FALLBACK, ViceShaders.WORLD_FRAGMENT_FALLBACK)
              worldLogDepthActive = false
            }
            worldShader = chosenWorld
            if (worldShader.programId == 0) {
              surfaceReady = false
              return
            }
            if (glVersionCached.contains("ES 3.")) {
              val candidateTreeShader =
                ShaderProgram(
                  ViceShaders.treeInstancedVertex(worldLogDepthActive),
                  ViceShaders.treeInstancedFragment(worldLogDepthActive),
                )
              if (candidateTreeShader.programId != 0) {
                treeInstancedShader = candidateTreeShader
              } else {
                candidateTreeShader.release()
              }
            }
            worldInitStage = 10
          }
          10 -> {
            initShadowFbo(glVersionCached)
            stage11StartNs = System.nanoTime()
            worldInitStage = 11
          }
          11 -> {
            val terrainData = preloadedTerrain
            if (terrainData != null) {
              repeat(4) {
                val nextIdx = stagedTerrainChunks.size
                if (nextIdx < terrainData.size) {
                  val chunk = terrainData[nextIdx]
                  stagedTerrainChunks +=
                    TerrainChunkRenderEntry(
                      mesh = Mesh(chunk.verts, chunk.indices),
                      centerX = chunk.centerX,
                      centerY = chunk.centerY,
                      centerZ = chunk.centerZ,
                      boundRadius = chunk.boundRadius,
                    )
                }
              }
              if (stagedTerrainChunks.size >= terrainData.size) {
                terrainChunks = stagedTerrainChunks.toList()
                stagedTerrainChunks.clear()
                loadedTerrainWorldVersion = preloadedTerrainVersion
                // Release CPU terrain vertex/index buffers immediately after GPU VBO upload
                preloadedTerrain = null
                Log.i(
                  "ViceGL",
                  "Shaders ready: world=${worldShader.programId}, sky=${skyShader.programId}, water=${waterShader.programId}, shadow=$hasShadowMap (${shadowSize}px, tier=$currentAdaptiveTier)",
                )
                worldInitStage = 12
                isSceneReady = true
              }
            } else {
              if (!preloadRunning) {
                startTerrainPreloadIfNeeded()
              }
              if (stage11StartNs == 0L) stage11StartNs = System.nanoTime()
              if (System.nanoTime() - stage11StartNs > 8_000_000_000L) {
                Log.w("ViceGL", "Terrain preload exceeded 8.0s; booting with quick fallback terrain")
                stagedTerrainChunks.forEach { it.mesh.release() }
                stagedTerrainChunks.clear()
                val quickChunks = MeshBuilder.buildQuickFallbackTerrainChunksCpuData(sim.activeMapId)
                terrainChunks =
                  quickChunks.map {
                    TerrainChunkRenderEntry(
                      mesh = Mesh(it.verts, it.indices),
                      centerX = it.centerX,
                      centerY = it.centerY,
                      centerZ = it.centerZ,
                      boundRadius = it.boundRadius,
                    )
                  }
                loadedTerrainWorldVersion = -1
                worldInitStage = 12
                isSceneReady = true
              }
            }
          }
        }
      } catch (t: Throwable) {
        Log.e("ViceGL", "Failed in staged scene init (stage=$worldInitStage)", t)
        surfaceReady = false
      }
      lastFrameNs = System.nanoTime()
      return
    }

    // Budgeted GPU upload: upload at most ONE preloaded GLB asset per frame so the GL thread never freezes/hangs!
    var uploadedOneGlb = false
    if (!uploadedOneGlb && preloadedHeroModels.isNotEmpty()) {
      for (modelType in HeroCharacterModel.entries) {
        if (!heroModels.containsKey(modelType)) {
          val readyGlb = preloadedHeroModels.remove(modelType) ?: continue
          if (modelType == HeroCharacterModel.CLASSIC_GLB) {
            clearBotGlbPool()
          }
          val uploaded = GlbGpuModel.uploadPreloaded(readyGlb, context = appContext)
          if (uploaded != null) {
            heroModels[modelType] = uploaded
          }
          uploadedOneGlb = true
          break
        }
      }
    }
    if (!uploadedOneGlb && preloadedVehicleModels.isNotEmpty()) {
      val firstKey = preloadedVehicleModels.keys.firstOrNull()
      if (firstKey != null) {
        val readyVehicle = preloadedVehicleModels.remove(firstKey)
        if (readyVehicle != null) {
          VehicleGlbGpuModel.uploadPreloaded(readyVehicle)?.let { uploaded ->
            vehicleGlbModels[firstKey] = uploaded
          }
          uploadedOneGlb = true
        }
      }
    }
    if (!uploadedOneGlb && preloadedWeaponModels.isNotEmpty()) {
      val firstKey = preloadedWeaponModels.keys.firstOrNull()
      if (firstKey != null) {
        val readyWeapon = preloadedWeaponModels.remove(firstKey)
        if (readyWeapon != null) {
          WeaponGlbGpuModel.uploadPreloaded(readyWeapon)?.let { uploaded ->
            weaponGlbModels[firstKey] = uploaded
          }
          uploadedOneGlb = true
        }
      }
    }
    if (!uploadedOneGlb && preloadedBuildingModels.isNotEmpty()) {
      var budget = 2
      while (budget > 0 && preloadedBuildingModels.isNotEmpty()) {
        val firstKey = preloadedBuildingModels.keys.firstOrNull() ?: break
        val readyBuilding = preloadedBuildingModels.remove(firstKey) ?: continue
        BuildingGlbGpuModel.uploadPreloaded(readyBuilding)?.let { uploaded ->
          buildingGlbModels[firstKey] = uploaded
        }
        uploadedOneGlb = true
        val isSplitHouse =
          firstKey.startsWith(BuildingGlbGpuModel.PACK15_HOUSE_PREFIX) ||
            firstKey.startsWith(BuildingGlbGpuModel.CITYV2_HOUSE_PREFIX)
        budget -= if (isSplitHouse) 1 else 2
      }
    }
    if (!uploadedOneGlb && preloadedGrassModels.isNotEmpty()) {
      val firstKey = preloadedGrassModels.keys.firstOrNull()
      if (firstKey != null) {
        val readyGrass = preloadedGrassModels.remove(firstKey)
        if (readyGrass != null) {
          GrassGlbGpuModel.uploadPreloaded(readyGrass)?.let { uploaded ->
            grassGlbModels[firstKey] = uploaded
          }
          uploadedOneGlb = true
        }
      }
    }
    if (!uploadedOneGlb) {
      val readyTree = preloadedTreeModel
      if (readyTree != null) {
        preloadedTreeModel = null
        TreeGlbGpuModel.uploadPreloaded(readyTree)?.let { uploaded ->
          treeGlbModel?.release()
          treeGlbModel = uploaded
        }
        uploadedOneGlb = true
      }
    }
    if (!uploadedOneGlb) {
      val readyAirForceOne = preloadedAirForceOne
      if (readyAirForceOne != null) {
        preloadedAirForceOne = null
        BuildingGlbGpuModel.uploadPreloaded(readyAirForceOne)?.let { uploaded ->
          airForceOneModel?.release()
          airForceOneModel = uploaded
        }
      }
    }

    val readyTerrainReload = pendingTerrainReload
    if (readyTerrainReload != null) {
      pendingTerrainReload = null
      terrainChunks.forEach { it.mesh.release() }
      terrainChunks =
        readyTerrainReload.second.map {
          TerrainChunkRenderEntry(
            mesh = Mesh(it.verts, it.indices),
            centerX = it.centerX,
            centerY = it.centerY,
            centerZ = it.centerZ,
            boundRadius = it.boundRadius,
          )
        }
      loadedTerrainWorldVersion = readyTerrainReload.first
    }

    val now = System.nanoTime()
    val rawFrameMs = ((now - lastFrameNs) / 1_000_000f).coerceIn(4f, 200f)
    // True real-time delta with multi-substep physics so running, shooting, reload, and driving NEVER run in slow motion
    val realDt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.20f)
    val dt = realDt
    lastFrameNs = now
    elapsedTimeSec += realDt
    lastFrameDtSec = realDt
    frameCounter++
    processPendingMemoryTrim()
    botGlbAnimUpdatesThisFrame = 0
    updateAdaptivePerformanceGovernor(rawFrameMs)

    var remainingDt = realDt
    var simSteps = 0
    while (remainingDt > 0.0005f && simSteps < 2) {
      val stepDt = remainingDt.coerceAtMost(0.065f)
      sim.step(stepDt)
      remainingDt -= stepDt
      simSteps++
    }
    startTerrainReloadIfNeeded()
    ensureSequentialAssetPreloadRunning()
    hudAccumSec += realDt
    val hudIntervalSec =
      when {
        sim.isScoped || sim.hitmarkerFlashSec > 0f -> 0.065f
        else -> 0.10f
      }
    if (hudAccumSec >= hudIntervalSec) {
      hudAccumSec = 0f
      onHudTick()
    }

    try {
      updateAtmosphere()

      val aspect = (viewWidth.toFloat() / viewHeight.coerceAtLeast(1).toFloat()).coerceIn(0.25f, 4.0f)
      val fov = sim.camFovDeg.coerceIn(15f, 110f)
      val activeNear =
        when {
          sim.dropPhase == DropPhase.AIRPLANE -> 2.2f
          sim.activeVehicle != null && sim.vehicleCameraMode != VehicleCameraMode.EXTERIOR -> 0.08f
          sim.camPos.y >= 45f -> 1.15f
          else -> nearPlane
        }
      Matrix.perspectiveM(projMat, 0, fov, aspect, activeNear, farPlane)
      Matrix.setLookAtM(
        viewMat,
        0,
        sim.camPos.x,
        sim.camPos.y,
        sim.camPos.z,
        sim.camLookAt.x,
        sim.camLookAt.y,
        sim.camLookAt.z,
        0f,
        1f,
        0f,
      )
      Matrix.multiplyMM(viewProjMat, 0, projMat, 0, viewMat, 0)
      extractFrustumPlanes(viewProjMat)

      val focusX =
        when {
          !sim.isPlaying -> 0f
          sim.dropPhase != DropPhase.GROUND || sim.isSpectatingKiller -> sim.camLookAt.x
          else -> sim.playerX
        }
      val focusZ =
        when {
          !sim.isPlaying -> 0f
          sim.dropPhase != DropPhase.GROUND || sim.isSpectatingKiller -> sim.camLookAt.z
          else -> sim.playerZ
        }
      // Texel-snapped directional shadow frustum to eliminate shadow-edge shimmering on moving camera
      Matrix.setLookAtM(
        lightViewMat,
        0,
        sunDir[0] * 420f,
        sunDir[1] * 420f,
        sunDir[2] * 420f,
        0f,
        0f,
        0f,
        0f,
        1f,
        0f,
      )
      lightWorldFocus[0] = focusX
      lightWorldFocus[1] = 0f
      lightWorldFocus[2] = focusZ
      lightWorldFocus[3] = 1f
      Matrix.multiplyMV(lightViewFocus, 0, lightViewMat, 0, lightWorldFocus, 0)
      val texelStep = 144f / shadowSize.toFloat()
      val snapLx = kotlin.math.floor((lightViewFocus[0] / texelStep).toDouble()).toFloat() * texelStep
      val snapLy = kotlin.math.floor((lightViewFocus[1] / texelStep).toDouble()).toFloat() * texelStep
      val centerDist = -lightViewFocus[2]
      Matrix.orthoM(
        lightProjMat,
        0,
        snapLx - 72f,
        snapLx + 72f,
        snapLy - 72f,
        snapLy + 72f,
        (centerDist - 85f).coerceAtLeast(1f),
        centerDist + 95f,
      )
      Matrix.multiplyMM(lightViewProjMat, 0, lightProjMat, 0, lightViewMat, 0)

      if (!(sim.isGunShopOpen && sim.armoryPreviewMode != ArmoryPreviewMode.GUN_ONLY)) {
        armoryStageInitialized = false
        updateGlbHeroPoseForFrame(dt)
      }

      updateRealStartupLoadingProgress()

      // Release startup GPU resources cleanly as soon as startup sequence completes or is skipped
      if (!startupSequenceActive || startupPhase == StartupPhase.DONE) {
        if (startupArenaRenderer != null) {
          startupArenaRenderer?.release()
          startupArenaRenderer = null
        }
      }

      if (sim.isGunShopOpen && sim.armoryPreviewMode != ArmoryPreviewMode.GUN_ONLY) {
        GLES20.glViewport(0, 0, viewWidth, viewHeight)
        drawArmoryCharacterStageFrame(dt)
      } else if (startupSequenceActive && !sim.isPlaying) {
        GLES20.glViewport(0, 0, viewWidth, viewHeight)
        when (startupPhase) {
          StartupPhase.SPLASH -> {
            GLES20.glClearColor(0f, 0f, 0f, 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
          }
          StartupPhase.LOADING -> {
            drawStartupArenaFrame(dtSec = dt, isBurst = false, allowHeroDraw = true)
          }
          StartupPhase.INTRO_BURST -> {
            drawStartupArenaFrame(dtSec = dt, isBurst = true, allowHeroDraw = true)
          }
          StartupPhase.DONE -> Unit
        }
      } else {
        val useCabinIntro =
          sim.isPlaying &&
            sim.dropPhase == DropPhase.AIRPLANE &&
            sim.dropIntroPhase == DropIntroPhase.CABIN_SQUAD
        val useHangarLobby = !sim.isPlaying && ensureLobbyHangarResources()
        val shadowFrameBudgetMs = if (sim.input.highFpsLevel == 0) 40.0f else 24.0f
        val shadowsEnabled =
          !useHangarLobby &&
            !useCabinIntro &&
            !sim.isPaused &&
            sim.dropPhase != DropPhase.AIRPLANE &&
            sim.camPos.y <= 46f &&
            hasShadowMap &&
            sim.input.graphicsQualityLevel >= 1 &&
            currentAdaptiveTier != AdaptivePerformanceTier.LOW &&
            emaFrameMs < shadowFrameBudgetMs
        val shouldRenderShadowsThisFrame =
          shadowsEnabled &&
            (!shadowRenderedOnce || sim.isScoped || (frameCounter % shadowUpdateIntervalFrames == 0))
        if (shouldRenderShadowsThisFrame) {
          GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, shadowFbo)
          GLES20.glViewport(0, 0, shadowSize, shadowSize)
          GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
          GLES20.glEnable(GLES20.GL_POLYGON_OFFSET_FILL)
          GLES20.glPolygonOffset(2.0f, 4.0f)

          shadowShader.use()
          val uLightMvp = shadowShader.loc("uLightMvp")
          val uTime = shadowShader.loc("uTime")
          val uWind = shadowShader.loc("uWind")
          GLES20.glUniform1f(uTime, sim.worldTimeSec)

          renderShadowCasters(uLightMvp, uWind)

          GLES20.glDisable(GLES20.GL_POLYGON_OFFSET_FILL)
          GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
          shadowRenderedOnce = true
        }

        GLES20.glViewport(0, 0, viewWidth, viewHeight)
        when {
          useHangarLobby -> drawHangarLobbyFrame()
          useCabinIntro -> drawDropshipCabinIntroFrame()
          else -> {
            GLES20.glClearColor(skyHorizon[0], skyHorizon[1], skyHorizon[2], 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

            drawSkyDome()
            drawWorldOpaque()
            drawWater()
            drawGlassWindowsAndWindshields()
          }
        }
      }

      val targetFrameNs =
        when (sim.input.highFpsLevel) {
          0 -> 33_333_333L
          else -> 0L
        }
      if (targetFrameNs > 0L) {
        val afterDrawNs = System.nanoTime()
        if (nextFrameDeadlineNs <= now) {
          nextFrameDeadlineNs = now + targetFrameNs
        } else {
          nextFrameDeadlineNs += targetFrameNs
          if (nextFrameDeadlineNs < afterDrawNs) {
            nextFrameDeadlineNs = afterDrawNs
          }
        }
        val remainingNs = nextFrameDeadlineNs - afterDrawNs
        if (remainingNs > 2_000_000L) {
          val sleepMs = (remainingNs / 1_000_000L).coerceAtMost(32L)
          val extraNs = (remainingNs % 1_000_000L).toInt().coerceIn(0, 999_999)
          runCatching { Thread.sleep(sleepMs, extraNs) }
        }
      } else {
        nextFrameDeadlineNs = System.nanoTime()
      }
    } catch (t: Throwable) {
      Log.e("ViceGL", "Render frame error", t)
      runCatching { GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0) }
    }
  }

  private fun updateAtmosphere() {
    when (sim.timePreset) {
      TimeOfDayPreset.SUNSET -> {
        setVec3(sunDir, -0.72f, 0.34f, -0.60f)
        setVec3(sunColor, 1.00f, 0.68f, 0.44f)
        setVec3(skyZenith, 0.16f, 0.10f, 0.36f)
        setVec3(skyHorizon, 0.96f, 0.43f, 0.38f)
        nightFactor = 0.18f
        sunsetFactor = 0.0f
      }
      TimeOfDayPreset.DAYLIGHT -> {
        setVec3(sunDir, -0.34f, 0.86f, -0.36f)
        setVec3(sunColor, 0.90f, 0.87f, 0.81f)
        setVec3(skyZenith, 0.10f, 0.42f, 0.78f)
        setVec3(skyHorizon, 0.64f, 0.77f, 0.88f)
        nightFactor = 0.0f
        sunsetFactor = 0.0f
      }
      TimeOfDayPreset.NEON_NIGHT -> {
        setVec3(sunDir, 0.42f, 0.52f, -0.74f)
        setVec3(sunColor, 0.34f, 0.44f, 0.72f)
        setVec3(skyZenith, 0.03f, 0.02f, 0.10f)
        setVec3(skyHorizon, 0.25f, 0.09f, 0.30f)
        nightFactor = 0.90f
        sunsetFactor = 0.0f
      }
    }
    val storm = sim.livingWorld.weatherMode.stormFactor
    val flash = sim.livingWorld.lightningFlash
    if (storm > 0.01f || flash > 0.01f) {
      val darken = 1f - storm * 0.42f
      for (i in 0..2) {
        skyZenith[i] = (skyZenith[i] * darken + flash * 0.45f).coerceIn(0f, 1f)
        skyHorizon[i] = (skyHorizon[i] * darken + flash * 0.48f).coerceIn(0f, 1f)
        sunColor[i] = (sunColor[i] * (1f - storm * 0.32f) + flash * 0.35f).coerceIn(0f, 1.4f)
      }
    }
  }

  private fun drawSkyDome() {
    if (skyShader.programId == 0) return
    GLES20.glDepthMask(false)
    GLES20.glDepthFunc(GLES20.GL_LEQUAL)
    skyShader.use()

    System.arraycopy(viewMat, 0, skyViewMat, 0, 16)
    skyViewMat[12] = 0f
    skyViewMat[13] = 0f
    skyViewMat[14] = 0f
    Matrix.multiplyMM(mvpMat, 0, projMat, 0, skyViewMat, 0)

    GLES20.glUniformMatrix4fv(skyShader.loc("uMvp"), 1, false, mvpMat, 0)
    GLES20.glUniform3fv(skyShader.loc("uSunDir"), 1, sunDir, 0)
    GLES20.glUniform3fv(skyShader.loc("uSkyZenith"), 1, skyZenith, 0)
    GLES20.glUniform3fv(skyShader.loc("uSkyHorizon"), 1, skyHorizon, 0)
    GLES20.glUniform3fv(skyShader.loc("uSunColor"), 1, sunColor, 0)
    GLES20.glUniform1f(skyShader.loc("uTime"), sim.worldTimeSec)
    GLES20.glUniform1f(skyShader.loc("uNightFactor"), nightFactor)
    val uSkySunset = skyShader.loc("uSunsetFactor")
    if (uSkySunset >= 0) {
      GLES20.glUniform1f(uSkySunset, sunsetFactor)
    }

    skyMesh.draw()

    GLES20.glDepthFunc(GLES20.GL_LESS)
    GLES20.glDepthMask(true)
  }

  private fun computeSunOcclusion(): Float {
    if (sunDir[1] <= 0.015f) return 0f
    val camX = sim.camPos.x
    val camY = sim.camPos.y
    val camZ = sim.camPos.z
    val dx = sunDir[0]
    val dy = sunDir[1]
    val dz = sunDir[2]

    // Fast horizon & terrain ray-march occlusion (6 samples out to 240m)
    val terrainSteps = floatArrayOf(14f, 34f, 68f, 115f, 175f, 240f)
    for (dist in terrainSteps) {
      val sx = camX + dx * dist
      val sy = camY + dy * dist
      val sz = camZ + dz * dist
      if (TerrainHeightfield.elevationAt(sx, sz) > sy + 1.1f) {
        return 0f
      }
    }

    // Check nearby tall static buildings/cover between camera and sun
    val maxCheckDist = 72f
    for (box in sim.world.staticBoxes) {
      if (box.surface == MaterialSurface.WATER || box.sy < 2.2f) continue
      val toX = box.cx - camX
      val toY = box.cy - camY
      val toZ = box.cz - camZ
      val proj = toX * dx + toY * dy + toZ * dz
      if (proj < 1.5f || proj > maxCheckDist) continue
      val px = camX + dx * proj - box.cx
      val py = camY + dy * proj - box.cy
      val pz = camZ + dz * proj - box.cz
      val halfX = box.sx * 0.52f
      val halfY = box.sy * 0.52f
      val halfZ = box.sz * 0.52f
      if (abs(px) <= halfX && abs(py) <= halfY && abs(pz) <= halfZ) {
        return 0f
      }
    }
    return 1f
  }

  private fun drawSunBloomAndLensFlare(dt: Float) {
    val shader = sunFlareShader ?: return
    val quad = sunFlareQuadMesh ?: return
    if (shader.programId == 0 || viewWidth <= 0 || viewHeight <= 0) return
    val stormAtten = (1f - sim.livingWorld.weatherMode.stormFactor * 0.85f).coerceIn(0f, 1f)
    val baseStrength =
      when {
        sunsetFactor > 0.5f -> 0.88f
        nightFactor > 0.5f -> 0.0f
        else -> 0.42f
      } * stormAtten

    var targetVis = 0f
    var sunUvX = 0.5f
    var sunUvY = 0.5f
    if (baseStrength > 0.01f) {
      System.arraycopy(viewMat, 0, skyViewMat, 0, 16)
      skyViewMat[12] = 0f
      skyViewMat[13] = 0f
      skyViewMat[14] = 0f
      sunViewVec[0] = sunDir[0]
      sunViewVec[1] = sunDir[1]
      sunViewVec[2] = sunDir[2]
      sunViewVec[3] = 1f
      Matrix.multiplyMV(sunProjVec, 0, skyViewMat, 0, sunViewVec, 0)
      val inFront = sunProjVec[2] < -0.05f
      if (inFront) {
        Matrix.multiplyMV(sunProjVec, 0, projMat, 0, sunProjVec, 0)
        val w = sunProjVec[3]
        if (w > 0.001f) {
          val ndcX = sunProjVec[0] / w
          val ndcY = sunProjVec[1] / w
          sunUvX = ndcX * 0.5f + 0.5f
          sunUvY = ndcY * 0.5f + 0.5f
          val edgeDistX = (abs(ndcX) - 1.0f).coerceAtLeast(0f)
          val edgeDistY = (abs(ndcY) - 1.0f).coerceAtLeast(0f)
          val frustumFade = (1f - maxOf(edgeDistX, edgeDistY) * 1.4f).coerceIn(0f, 1f)
          if (frustumFade > 0.01f) {
            targetVis = frustumFade * computeSunOcclusion()
          }
        }
      }
    }

    val smoothRate = (1f - kotlin.math.exp(-dt * 9.0f)).coerceIn(0.05f, 1f)
    sunFlareVisibility += (targetVis - sunFlareVisibility) * smoothRate
    val intensity = sunFlareVisibility * baseStrength
    if (intensity <= 0.003f) return

    GLES20.glDisable(GLES20.GL_DEPTH_TEST)
    GLES20.glDepthMask(false)
    GLES20.glEnable(GLES20.GL_BLEND)
    GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE)

    shader.use()
    GLES20.glUniform2f(shader.loc("uSunScreenPos"), sunUvX, sunUvY)
    GLES20.glUniform1f(shader.loc("uAspect"), viewWidth.toFloat() / viewHeight.toFloat().coerceAtLeast(1f))
    GLES20.glUniform1f(shader.loc("uIntensity"), intensity)
    GLES20.glUniform1f(shader.loc("uSunsetFactor"), sunsetFactor)
    GLES20.glUniform3fv(shader.loc("uSunColor"), 1, sunColor, 0)
    quad.draw()

    GLES20.glDisable(GLES20.GL_BLEND)
    GLES20.glDepthMask(true)
    GLES20.glEnable(GLES20.GL_DEPTH_TEST)
  }

  private fun renderShadowCasters(uLightMvp: Int, uWind: Int) {
    val focusX =
      when {
        !sim.isPlaying -> 0f
        sim.dropPhase != DropPhase.GROUND || sim.isSpectatingKiller -> sim.camLookAt.x
        else -> sim.playerX
      }
    val focusZ =
      when {
        !sim.isPlaying -> 0f
        sim.dropPhase != DropPhase.GROUND || sim.isSpectatingKiller -> sim.camLookAt.z
        else -> sim.playerZ
      }
    GLES20.glUniform1f(uWind, 0f)
    for (box in sim.world.staticBoxes) {
      if (!box.castShadow || box.surface == MaterialSurface.WATER || box.sy < 0.28f) continue
      val dx = box.cx - focusX
      val dz = box.cz - focusZ
      val reach = 54f + maxOf(box.sx, box.sz) * 0.5f
      if (dx * dx + dz * dz > reach * reach) continue
      setBoxModel(box.cx, box.cy, box.cz, box.sx, box.sy, box.sz, box.yawDeg, box.pitchDeg)
      Matrix.multiplyMM(mvpMat, 0, lightViewProjMat, 0, modelMat, 0)
      GLES20.glUniformMatrix4fv(uLightMvp, 1, false, mvpMat, 0)
      boxMesh.draw()
    }
    for (cyl in sim.world.staticCylinders) {
      val dx = cyl.cx - focusX
      val dz = cyl.cz - focusZ
      if (dx * dx + dz * dz > 48f * 48f) continue
      setBoxModel(cyl.cx, cyl.cy, cyl.cz, cyl.radius * 2f, cyl.height, cyl.radius * 2f, 0f)
      Matrix.multiplyMM(mvpMat, 0, lightViewProjMat, 0, modelMat, 0)
      GLES20.glUniformMatrix4fv(uLightMvp, 1, false, mvpMat, 0)
      cylinderMesh.draw()
    }
    for (roof in sim.world.gabledRoofs) {
      val dx = roof.cx - focusX
      val dz = roof.cz - focusZ
      if (dx * dx + dz * dz > 58f * 58f) continue
      setBoxModel(roof.cx, roof.cy, roof.cz, roof.width, roof.height, roof.length, roof.yawDeg)
      Matrix.multiplyMM(mvpMat, 0, lightViewProjMat, 0, modelMat, 0)
      GLES20.glUniformMatrix4fv(uLightMvp, 1, false, mvpMat, 0)
      gabledRoofMesh.draw()
    }
    for (boulder in sim.world.boulders) {
      val bdx = boulder.x - focusX
      val bdz = boulder.z - focusZ
      if (bdx * bdx + bdz * bdz > 48f * 48f) continue
      Matrix.setIdentityM(modelMat, 0)
      Matrix.translateM(modelMat, 0, boulder.x, boulder.y, boulder.z)
      Matrix.rotateM(modelMat, 0, boulder.yawDeg, 0f, 1f, 0f)
      Matrix.rotateM(modelMat, 0, boulder.pitchDeg, 1f, 0f, 0f)
      Matrix.scaleM(modelMat, 0, boulder.rx * 2f, boulder.ry * 2f, boulder.rz * 2f)
      Matrix.multiplyMM(mvpMat, 0, lightViewProjMat, 0, modelMat, 0)
      GLES20.glUniformMatrix4fv(uLightMvp, 1, false, mvpMat, 0)
      boulderMesh.draw()
    }
    val houseShadowDistSq = if (adaptiveLodScale < 0.85f || isEmulator) 44f * 44f else 56f * 56f
    for (b in sim.world.glbBuildings) {
      if (b.id in sim.replacedGlbHouseIds) continue
      // Skip shadow-map re-draw for massive city-scale GLB packs to keep FPS silky smooth
      if (b.targetMaxHorizontalMeters > 65f) continue
      val bdx = b.x - focusX
      val bdz = b.z - focusZ
      val maxShadowSq = if (b.id.startsWith("glb_house_")) houseShadowDistSq else 72f * 72f
      if (bdx * bdx + bdz * bdz > maxShadowSq) continue
      val buildingModel = resolveBuildingGlbModel(b.assetPath) ?: continue
      Matrix.setIdentityM(modelMat, 0)
      Matrix.translateM(modelMat, 0, b.x, b.y, b.z)
      Matrix.rotateM(modelMat, 0, b.yawDeg, 0f, 1f, 0f)
      buildingModel.drawShadow(
        modelMatrix = modelMat,
        lightViewProjMat = lightViewProjMat,
        uLightMvp = uLightMvp,
      )
    }

    // Shadows disabled for trees to keep mobile fillrate & shadow pass fast.
    GLES20.glUniform1f(uWind, 0f)
    for (v in sim.vehicles) {
      val vdx = v.x - focusX
      val vdz = v.z - focusZ
      if (vdx * vdx + vdz * vdz > 42f * 42f) continue
      Matrix.setIdentityM(modelMat, 0)
      Matrix.translateM(modelMat, 0, v.x, v.y + 0.04f, v.z)
      Matrix.rotateM(modelMat, 0, Math.toDegrees(v.yawRad.toDouble()).toFloat(), 0f, 1f, 0f)
      Matrix.rotateM(modelMat, 0, Math.toDegrees(v.pitchRad.toDouble()).toFloat(), 1f, 0f, 0f)
      Matrix.rotateM(modelMat, 0, Math.toDegrees(v.rollRad.toDouble()).toFloat(), 0f, 0f, 1f)
      // Use lightweight carBodyMesh shadow proxy (1 draw call vs 235k-tri GLB) for crisp ground shadow at 60 FPS
      Matrix.multiplyMM(mvpMat, 0, lightViewProjMat, 0, modelMat, 0)
      GLES20.glUniformMatrix4fv(uLightMvp, 1, false, mvpMat, 0)
      carBodyMesh.draw()
    }

    if (sim.activeBoat == null && sim.dropPhase != DropPhase.AIRPLANE && sim.playerY < 34f) {
      val glbHero = heroGlbModel
      if (glbHero != null) {
        glbHero.drawShadow(glbPlayerMat, lightViewProjMat, mvpMat, uLightMvp)
      } else if (sim.activeVehicle == null) {
        setBoxModel(
          sim.playerX,
          sim.playerY + 0.92f,
          sim.playerZ,
          0.78f,
          1.85f,
          0.72f,
          Math.toDegrees(sim.playerYawRad.toDouble()).toFloat(),
        )
        Matrix.multiplyMM(mvpMat, 0, lightViewProjMat, 0, modelMat, 0)
        GLES20.glUniformMatrix4fv(uLightMvp, 1, false, mvpMat, 0)
        sphereMesh.draw()
      }
    }
  }

  private fun drawWorldOpaque() {
    worldShader.use()
    bindCommonWorldUniforms()

    val uModel = worldShader.loc("uModel")
    val uBaseColor = worldShader.loc("uBaseColor")
    val uMaterialType = worldShader.loc("uMaterialType")
    val uEmissive = worldShader.loc("uEmissive")
    val uMetallic = worldShader.loc("uMetallic")
    val uRoughness = worldShader.loc("uRoughness")
    val uAlpha = worldShader.loc("uAlpha")
    val uWind = worldShader.loc("uWind")

    GLES20.glUniform1f(uAlpha, 1.0f)
    GLES20.glUniform1f(uWind, 0f)

    // 0. Continuous 3D Undulating Terrain Heightfield Chunks (6-plane frustum culled)
    // On Nextera, replace the cartoon grass/soil surface with the real ground_close_04 photo texture
    // extracted directly from simple_grass_chunks-1.glb / simple_grass_chunks.glb.
    val nexteraGrassChunks =
      if (sim.activeMapId == GameMapId.NEXTERA) {
        grassGlbModels[GrassGlbGpuModel.normalizeKey(GrassGlbGpuModel.SIMPLE_GRASS_CHUNKS_GLB_ASSET)]
      } else {
        null
      }
    val terrainTexId = nexteraGrassChunks?.groundTextureId ?: 0
    val uUseBaseTexTerrain = worldShader.loc("uUseBaseTex")
    val uBaseTexTerrain = worldShader.loc("uBaseTex")
    if (terrainTexId != 0 && uUseBaseTexTerrain >= 0 && uBaseTexTerrain >= 0) {
      GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
      GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, terrainTexId)
      GLES20.glUniform1i(uBaseTexTerrain, 1)
      GLES20.glUniform1f(uUseBaseTexTerrain, 1f)
    } else if (uUseBaseTexTerrain >= 0) {
      GLES20.glUniform1f(uUseBaseTexTerrain, 0f)
    }
    Matrix.setIdentityM(modelMat, 0)
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
    GLES20.glUniform3fv(uBaseColor, 1, terrainBaseColor, 0)
    GLES20.glUniform1i(uMaterialType, MaterialSurface.TERRAIN.id)
    GLES20.glUniform1f(uEmissive, 0f)
    GLES20.glUniform1f(uMetallic, 0.02f)
    GLES20.glUniform1f(uRoughness, 0.86f)
    // Slight polygon depth offset keeps flat roads/plazas/foundations crisp above terrain triangles
    GLES20.glEnable(GLES20.GL_POLYGON_OFFSET_FILL)
    GLES20.glPolygonOffset(0.75f, 1.0f)
    for (chunk in terrainChunks) {
      if (!isSphereInFrustum(chunk.centerX, chunk.centerY, chunk.centerZ, chunk.boundRadius)) continue
      chunk.mesh.draw()
    }
    GLES20.glDisable(GLES20.GL_POLYGON_OFFSET_FILL)
    if (terrainTexId != 0 && uUseBaseTexTerrain >= 0) {
      GLES20.glUniform1f(uUseBaseTexTerrain, 0f)
      GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    }

    val inAirView = sim.camPos.y >= 60f
    val lodScale = adaptiveLodScale
    val smallPropMaxDistSq =
      if (inAirView) (210f * lodScale) * (210f * lodScale)
      else (140f * lodScale) * (140f * lodScale)
    val farStaticMaxDistSq =
      if (inAirView) (520f * lodScale) * (520f * lodScale)
      else (360f * lodScale) * (360f * lodScale)
    val houseOpaqueMaxDistSq =
      if (inAirView) (260f * lodScale) * (260f * lodScale)
      else (175f * lodScale) * (175f * lodScale)

    // 1. Static Boxes & Static Cylinders (Frustum + Adaptive Distance Culled)
    for (box in sim.world.staticBoxes) {
      if (box.surface == MaterialSurface.WATER) continue
      val boundR = maxOf(box.sx, maxOf(box.sy, box.sz)) * 0.72f + 1.5f
      val dSq = distSqToCam(box.cx, box.cz)
      if (boundR < 4.5f && dSq > smallPropMaxDistSq) continue
      if (boundR < 18f && dSq > farStaticMaxDistSq) continue
      if (!isSphereInFrustum(box.cx, box.cy, box.cz, boundR)) continue
      setBoxModel(box.cx, box.cy, box.cz, box.sx, box.sy, box.sz, box.yawDeg, box.pitchDeg)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      GLES20.glUniform3fv(uBaseColor, 1, box.color, 0)
      GLES20.glUniform1i(uMaterialType, box.surface.id)
      GLES20.glUniform1f(uEmissive, box.emissive)
      GLES20.glUniform1f(uMetallic, box.metallic)
      GLES20.glUniform1f(uRoughness, box.roughness)
      boxMesh.draw()
    }
    for (cyl in sim.world.staticCylinders) {
      val boundR = maxOf(cyl.radius, cyl.height * 0.5f) * 1.25f + 1.2f
      if (!inAirView && distSqToCam(cyl.cx, cyl.cz) > 165f * 165f) continue
      if (boundR < 4.5f && distSqToCam(cyl.cx, cyl.cz) > smallPropMaxDistSq) continue
      if (!isSphereInFrustum(cyl.cx, cyl.cy, cyl.cz, boundR)) continue
      setBoxModel(cyl.cx, cyl.cy, cyl.cz, cyl.radius * 2f, cyl.height, cyl.radius * 2f, 0f)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      GLES20.glUniform3fv(uBaseColor, 1, cyl.color, 0)
      GLES20.glUniform1i(uMaterialType, cyl.surface.id)
      GLES20.glUniform1f(uEmissive, cyl.emissive)
      GLES20.glUniform1f(uMetallic, cyl.metallic)
      GLES20.glUniform1f(uRoughness, cyl.roughness)
      cylinderMesh.draw()
    }

    // 1B. Pitched Gabled Roofs (Frustum + Distance Culled)
    GLES20.glUniform1f(uEmissive, 0f)
    for (roof in sim.world.gabledRoofs) {
      if (!inAirView && distSqToCam(roof.cx, roof.cz) > 165f * 165f) continue
      val boundR = maxOf(roof.width, maxOf(roof.height, roof.length)) * 0.72f + 1.5f
      if (!isSphereInFrustum(roof.cx, roof.cy, roof.cz, boundR)) continue
      val isMetalRoof = (roof.surface == MaterialSurface.SLATE)
      GLES20.glUniform1f(uMetallic, if (isMetalRoof) 0.28f else 0.02f)
      GLES20.glUniform1f(uRoughness, if (isMetalRoof) 0.44f else 0.66f)
      setBoxModel(roof.cx, roof.cy, roof.cz, roof.width, roof.height, roof.length, roof.yawDeg)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      GLES20.glUniform3fv(uBaseColor, 1, roof.color, 0)
      GLES20.glUniform1i(uMaterialType, roof.surface.id)
      gabledRoofMesh.draw()
    }

    // 1B-1b. Streamed Modular Houses (Static Batched VBOs: ~6-8 draw calls/house, hard-culled beyond 72m on ground)
    if (modularHouseBatchWorldVersion != sim.worldVersion) {
      modularHouseBatches.values.forEach { it.release() }
      modularHouseBatches.clear()
      modularHouseBatchWorldVersion = sim.worldVersion
    }
    Matrix.setIdentityM(modelMat, 0)
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
    for (mh in sim.activeModularHouses) {
      val pdx = mh.centerX - sim.playerX
      val pdz = mh.centerZ - sim.playerZ
      val pDistSq = pdx * pdx + pdz * pdz
      if (!inAirView && pDistSq > houseOpaqueMaxDistSq) continue
      val boundR = maxOf(mh.width, maxOf(mh.height, mh.depth)) * 0.78f + 2.5f
      if (!isSphereInFrustum(mh.centerX, mh.baseY + mh.height * 0.5f, mh.centerZ, boundR)) continue

      val batch = modularHouseBatches.getOrPut(mh.instanceId) { ModularHouseGpuBatch.build(mh) }
      Matrix.setIdentityM(modelMat, 0)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      for (g in batch.opaqueGroups) {
        GLES20.glUniform3fv(uBaseColor, 1, g.color, 0)
        GLES20.glUniform1i(uMaterialType, g.surfaceId)
        GLES20.glUniform1f(uEmissive, g.emissive)
        GLES20.glUniform1f(uMetallic, g.metallic)
        GLES20.glUniform1f(uRoughness, g.roughness)
        g.mesh.draw()
      }
      GLES20.glUniform1f(uEmissive, 0f)
      for (roof in mh.gabledRoofs) {
        val isMetalRoof = (roof.surface == MaterialSurface.SLATE)
        GLES20.glUniform1f(uMetallic, if (isMetalRoof) 0.28f else 0.02f)
        GLES20.glUniform1f(uRoughness, if (isMetalRoof) 0.44f else 0.66f)
        setBoxModel(roof.cx, roof.cy, roof.cz, roof.width, roof.height, roof.length, roof.yawDeg)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
        GLES20.glUniform3fv(uBaseColor, 1, roof.color, 0)
        GLES20.glUniform1i(uMaterialType, roof.surface.id)
        gabledRoofMesh.draw()
      }
      // Subtle warm ceiling light fixture markers (no shadows) when player is within 25 m
      if (pDistSq <=
        com.example.game.world.ModularHouseSystem.INTERIOR_LIGHT_ACTIVATION_M *
          com.example.game.world.ModularHouseSystem.INTERIOR_LIGHT_ACTIVATION_M
      ) {
        GLES20.glUniform3fv(uBaseColor, 1, warmBulbColor, 0)
        GLES20.glUniform1i(uMaterialType, MaterialSurface.STUCCO.id)
        GLES20.glUniform1f(uEmissive, 1.15f)
        GLES20.glUniform1f(uMetallic, 0f)
        GLES20.glUniform1f(uRoughness, 0.25f)
        for (lp in mh.interiorLights.take(com.example.game.world.ModularHouseSystem.MAX_LIGHTS_PER_HOUSE)) {
          setBoxModel(lp.x, lp.y, lp.z, 0.22f, 0.08f, 0.22f, 0f)
          GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
          boxMesh.draw()
        }
        GLES20.glUniform1f(uEmissive, 0f)
      }
    }

    // 1B-2. Real 3D .GLB Architectural Complexes (Factories & Low Poly Cities) with 6-plane frustum + distance culling
    val bCamX = sim.camPos.x
    val bCamZ = sim.camPos.z
    val uUseBaseTexCached = worldShader.loc("uUseBaseTex")
    val uBaseTexCached = worldShader.loc("uBaseTex")
    for (b in sim.world.glbBuildings) {
      if (b.id in sim.replacedGlbHouseIds) continue
      val dx = b.x - bCamX
      val dz = b.z - bCamZ
      val dSq = dx * dx + dz * dz
      val maxDrawDist =
        if (b.id.startsWith("glb_house_")) {
          if (inAirView) 295f else (145f * lodScale).coerceAtLeast(105f)
        } else {
          if (inAirView) kotlin.math.max(235f, b.targetMaxHorizontalMeters + 320f) else (195f * lodScale).coerceAtLeast(140f)
        }
      if (dSq > maxDrawDist * maxDrawDist) continue
      val nearBypassRadius = kotlin.math.max(46f, b.targetMaxHorizontalMeters * 0.80f)
      if (dSq > nearBypassRadius * nearBypassRadius) {
        val frustumR = kotlin.math.max(26f, b.targetMaxHorizontalMeters * 0.76f)
        if (!isSphereInFrustum(b.x, b.y + 18f, b.z, frustumR)) continue
      }
      val buildingModel = resolveBuildingGlbModel(b.assetPath) ?: continue
      Matrix.setIdentityM(modelMat, 0)
      Matrix.translateM(modelMat, 0, b.x, b.y, b.z)
      Matrix.rotateM(modelMat, 0, b.yawDeg, 0f, 1f, 0f)
      buildingModel.drawLit(
        modelMatrix = modelMat,
        uModel = uModel,
        uBaseColor = uBaseColor,
        uMaterialType = uMaterialType,
        uEmissive = uEmissive,
        uMetallic = uMetallic,
        uRoughness = uRoughness,
        uAlpha = uAlpha,
        uUseBaseTex = uUseBaseTexCached,
        uBaseTex = uBaseTexCached,
      )
    }
    GLES20.glUniform1f(uEmissive, 0f)

    // Interactive factory doorways use the real GLB architectural openings directly (no extra procedural door boxes drawn).

    // 1C. Rugged Rocky Boulder Outcrops (Frustum + Distance Culled)
    val boulderMaxDistSq = if (inAirView) (255f * lodScale) * (255f * lodScale) else 165f * 165f
    GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
    GLES20.glUniform1f(uMetallic, 0.02f)
    GLES20.glUniform1f(uRoughness, 0.92f)
    for (boulder in sim.world.boulders) {
      val boundR = maxOf(boulder.rx, maxOf(boulder.ry, boulder.rz)) * 1.4f + 1.0f
      if (boundR < 6f && distSqToCam(boulder.x, boulder.z) > boulderMaxDistSq) continue
      if (!isSphereInFrustum(boulder.x, boulder.y, boulder.z, boundR)) continue
      Matrix.setIdentityM(modelMat, 0)
      Matrix.translateM(modelMat, 0, boulder.x, boulder.y, boulder.z)
      Matrix.rotateM(modelMat, 0, boulder.yawDeg, 0f, 1f, 0f)
      Matrix.rotateM(modelMat, 0, boulder.pitchDeg, 1f, 0f, 0f)
      Matrix.scaleM(modelMat, 0, boulder.rx * 2f, boulder.ry * 2f, boulder.rz * 2f)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      GLES20.glUniform3fv(uBaseColor, 1, boulder.color, 0)
      boulderMesh.draw()
    }

    // 1D. Spinning Wind Turbines on Coastal Bluffs (Frustum Culled, Zero-Alloc Scratch Matrix)
    for ((idx, wt) in sim.world.windTurbines.withIndex()) {
      if (!isSphereInFrustum(wt.x, wt.y + wt.towerHeight * 0.65f, wt.z, wt.towerHeight + wt.bladeRadius)) continue
      GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
      GLES20.glUniform1f(uMetallic, 0.55f)
      GLES20.glUniform1f(uRoughness, 0.30f)
      GLES20.glUniform3fv(uBaseColor, 1, whiteTowerColor, 0)
      setBoxModel(wt.x, wt.y + wt.towerHeight * 0.5f, wt.z, 0.85f, wt.towerHeight, 0.85f, wt.yawDeg)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      cylinderMesh.draw()

      Matrix.setIdentityM(nacelleBaseMat, 0)
      Matrix.translateM(nacelleBaseMat, 0, wt.x, wt.y + wt.towerHeight, wt.z)
      Matrix.rotateM(nacelleBaseMat, 0, wt.yawDeg, 0f, 1f, 0f)
      drawChildBox(nacelleBaseMat, 0f, 0f, 0f, 1.05f, 1.05f, 2.5f, uModel)
      GLES20.glUniform3fv(uBaseColor, 1, darkHubColor, 0)
      boxMesh.draw()

      val spinDeg = (sim.worldTimeSec * 48f + idx * 120f) % 360f
      GLES20.glUniform3fv(uBaseColor, 1, whiteTowerColor, 0)
      for (b in 0 until 3) {
        Matrix.setIdentityM(tmpMat, 0)
        Matrix.translateM(tmpMat, 0, 0f, 0f, 1.32f)
        Matrix.rotateM(tmpMat, 0, spinDeg + b * 120f, 0f, 0f, 1f)
        Matrix.translateM(tmpMat, 0, 0f, wt.bladeRadius * 0.5f, 0f)
        Matrix.scaleM(tmpMat, 0, 0.32f, wt.bladeRadius, 0.12f)
        Matrix.multiplyMM(modelMat, 0, nacelleBaseMat, 0, tmpMat, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
        boxMesh.draw()
      }
    }

    // 2. Instanced Realistic Forest Trees (`low_poly_tree.glb`) with 120-unit camera distance culling & no shadows
    val instancedTree = treeGlbModel
    val forestTrees = sim.world.forestTrees
    if (instancedTree != null && forestTrees.isNotEmpty()) {
      val visibleTrees =
        instancedTree.prepareVisibleInstances(
          trees = forestTrees,
          camX = sim.camPos.x,
          camY = sim.camPos.y,
          camZ = sim.camPos.z,
          frustumPlanes = frustumPlanes,
          maxDistance =
            when (currentAdaptiveTier) {
              AdaptivePerformanceTier.LOW ->
                if (inAirView) 92f else 76f
              AdaptivePerformanceTier.MEDIUM ->
                if (inAirView) 115f else 108f
              AdaptivePerformanceTier.HIGH ->
                if (inAirView) TreeGlbGpuModel.DEFAULT_CULL_DISTANCE_UNITS else 145f
            },
        )
      if (visibleTrees > 0) {
        val instShader = treeInstancedShader
        if (instShader != null && instShader.programId != 0) {
          instancedTree.drawHardwareInstanced(
            shader = instShader,
            viewProjMat = viewProjMat,
            camX = sim.camPos.x,
            camY = sim.camPos.y,
            camZ = sim.camPos.z,
            sunDir = sunDir,
            sunColor = sunColor,
            skyZenith = skyZenith,
            skyHorizon = skyHorizon,
            nightFactor = nightFactor,
            exposure = toneMappingExposure,
            logDepthBufFc = if (worldLogDepthActive) logDepthBufFC else 0f,
            playerX = sim.playerX,
            playerY = sim.playerY,
            playerZ = sim.playerZ,
            closeFogActive = if (inAirView) 0f else 1f,
          )
          worldShader.use()
          if (uUseBaseTexCached >= 0) GLES20.glUniform1f(uUseBaseTexCached, 0f)
        } else {
          instancedTree.drawBatchedFallback(
            uModel = uModel,
            uBaseColor = uBaseColor,
            uMaterialType = uMaterialType,
            uEmissive = uEmissive,
            uMetallic = uMetallic,
            uRoughness = uRoughness,
            uAlpha = uAlpha,
            uWind = uWind,
            uUseBaseTex = uUseBaseTexCached,
            uBaseTex = uBaseTexCached,
          )
        }
      }
    } else {
      // Brief startup fallback while `low_poly_tree.glb` is still preloading on worker thread
      ensureStaticGroundHeightCache()
      val treeMaxDist = 255f * lodScale
      val treeMaxDistSq = treeMaxDist * treeMaxDist
      val treeNearDistSq = (68f * lodScale) * (68f * lodScale)
      val treeMidDistSq = (145f * lodScale) * (145f * lodScale)
      for ((treeIdx, tree) in sim.world.trees.withIndex()) {
        val dSq = distSqToCam(tree.x, tree.z)
        if (dSq > treeMaxDistSq) continue
        val baseY = cachedTreeHeights[treeIdx] - 0.15f
        val boundR = tree.height * 0.78f + 3.2f
        if (!isSphereInFrustum(tree.x, baseY + tree.height * 0.52f, tree.z, boundR)) continue
        val lodTier =
          when {
            dSq <= treeNearDistSq -> 0
            dSq <= treeMidDistSq -> 1
            else -> 2
          }
        when (tree.kind) {
          TreeKind.PALM -> {
            GLES20.glUniform1f(uWind, 0f)
            GLES20.glUniform1i(uMaterialType, MaterialSurface.WOOD.id)
            GLES20.glUniform1f(uEmissive, 0f)
            GLES20.glUniform1f(uMetallic, 0f)
            GLES20.glUniform1f(uRoughness, 0.88f)

            val palmHeight = tree.height * 1.16f
            val leanDir = Math.toRadians(tree.yawDeg.toDouble()).toFloat()
            var curX = tree.x
            var curZ = tree.z
            var curY = baseY
            if (lodTier == 0) {
              val segH = palmHeight * 0.21f
              for (s in 0 until 5) {
                val radius = 0.32f - s * 0.036f
                val lean = s * 0.18f
                curX += sin(leanDir) * lean * 0.28f
                curZ += cos(leanDir) * lean * 0.28f
                GLES20.glUniform3fv(uBaseColor, 1, if (s % 2 == 0) palmBarkA else palmBarkB, 0)
                Matrix.setIdentityM(modelMat, 0)
                Matrix.translateM(modelMat, 0, curX, curY + segH * 0.5f, curZ)
                Matrix.rotateM(modelMat, 0, tree.yawDeg, 0f, 1f, 0f)
                Matrix.rotateM(modelMat, 0, s * 2.2f, 1f, 0f, 0f)
                Matrix.scaleM(modelMat, 0, radius, segH * 1.06f, radius)
                GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
                cylinderMesh.draw()
                curY += segH * 0.96f
              }
            } else if (lodTier == 1) {
              val segH = palmHeight * 0.50f
              for (s in 0 until 2) {
                val radius = 0.30f - s * 0.06f
                val lean = s * 0.42f
                curX += sin(leanDir) * lean * 0.32f
                curZ += cos(leanDir) * lean * 0.32f
                GLES20.glUniform3fv(uBaseColor, 1, if (s == 0) palmBarkA else palmBarkB, 0)
                Matrix.setIdentityM(modelMat, 0)
                Matrix.translateM(modelMat, 0, curX, curY + segH * 0.5f, curZ)
                Matrix.rotateM(modelMat, 0, tree.yawDeg, 0f, 1f, 0f)
                Matrix.rotateM(modelMat, 0, s * 4.0f, 1f, 0f, 0f)
                Matrix.scaleM(modelMat, 0, radius, segH * 1.04f, radius)
                GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
                cylinderMesh.draw()
                curY += segH * 0.96f
              }
            } else {
              GLES20.glUniform3fv(uBaseColor, 1, palmBarkA, 0)
              setBoxModel(tree.x, baseY + palmHeight * 0.48f, tree.z, 0.28f, palmHeight * 0.98f, 0.28f, tree.yawDeg)
              GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
              cylinderMesh.draw()
              curY = baseY + palmHeight * 0.96f
            }

            GLES20.glDisable(GLES20.GL_CULL_FACE)
            GLES20.glUniform1i(uMaterialType, MaterialSurface.FOLIAGE.id)
            GLES20.glUniform1f(uRoughness, 0.64f)
            GLES20.glUniform1f(uWind, if (lodTier == 0) 0.85f else 0.40f)

            GLES20.glUniform3fv(uBaseColor, 1, palmGreenOuter, 0)
            val outerCount = if (lodTier == 0) 7 else if (lodTier == 1) 5 else 3
            val stepDeg = 360f / outerCount.toFloat()
            for (i in 0 until outerCount) {
              val frondYaw = tree.yawDeg + i * stepDeg
              val scale = (if (lodTier == 2) 1.08f else 0.92f) + (i % 2) * 0.14f
              Matrix.setIdentityM(modelMat, 0)
              Matrix.translateM(modelMat, 0, curX, curY, curZ)
              Matrix.rotateM(modelMat, 0, frondYaw, 0f, 1f, 0f)
              Matrix.rotateM(modelMat, 0, 8f + (i % 2) * 8f, 1f, 0f, 0f)
              Matrix.scaleM(modelMat, 0, scale, scale, scale)
              GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
              palmFrondMesh.draw()
            }

            if (lodTier == 0) {
              GLES20.glUniform3fv(uBaseColor, 1, palmGreenInner, 0)
              for (i in 0 until 4) {
                val frondYaw = tree.yawDeg + 28f + i * 90f
                val scale = 0.78f + (i % 2) * 0.12f
                Matrix.setIdentityM(modelMat, 0)
                Matrix.translateM(modelMat, 0, curX, curY + 0.08f, curZ)
                Matrix.rotateM(modelMat, 0, frondYaw, 0f, 1f, 0f)
                Matrix.rotateM(modelMat, 0, -20f, 1f, 0f, 0f)
                Matrix.scaleM(modelMat, 0, scale, scale, scale)
                GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
                palmFrondMesh.draw()
              }
            }
            GLES20.glEnable(GLES20.GL_CULL_FACE)
          }
          TreeKind.PINE_CONIFER -> {
            GLES20.glUniform1f(uWind, 0f)
            GLES20.glUniform1i(uMaterialType, MaterialSurface.WOOD.id)
            GLES20.glUniform1f(uEmissive, 0f)
            GLES20.glUniform1f(uMetallic, 0f)
            GLES20.glUniform1f(uRoughness, 0.88f)
            GLES20.glUniform3fv(uBaseColor, 1, pineTrunk, 0)
            setBoxModel(tree.x, baseY + tree.height * 0.24f, tree.z, 0.44f, tree.height * 0.48f, 0.44f, tree.yawDeg)
            GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
            cylinderMesh.draw()

            GLES20.glUniform1i(uMaterialType, MaterialSurface.FOLIAGE.id)
            GLES20.glUniform1f(uRoughness, 0.74f)
            GLES20.glUniform1f(uWind, if (lodTier == 0) 0.25f else 0f)
            if (lodTier == 2) {
              GLES20.glUniform3fv(uBaseColor, 1, pineGreen1, 0)
              setBoxModel(tree.x, baseY + tree.height * 0.62f, tree.z, 3.8f, tree.height * 0.66f, 3.8f, tree.yawDeg)
              GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
              coneMesh.draw()
            } else {
              GLES20.glUniform3fv(uBaseColor, 1, pineGreen1, 0)
              setBoxModel(tree.x, baseY + tree.height * 0.44f, tree.z, 3.8f, tree.height * 0.34f, 3.8f, tree.yawDeg)
              GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
              coneMesh.draw()
              if (lodTier == 0) {
                setBoxModel(tree.x, baseY + tree.height * 0.64f, tree.z, 2.9f, tree.height * 0.32f, 2.9f, tree.yawDeg)
                GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
                coneMesh.draw()
              }
              GLES20.glUniform3fv(uBaseColor, 1, pineGreen2, 0)
              setBoxModel(
                tree.x,
                baseY + tree.height * (if (lodTier == 0) 0.84f else 0.74f),
                tree.z,
                if (lodTier == 0) 1.9f else 2.6f,
                tree.height * (if (lodTier == 0) 0.28f else 0.42f),
                if (lodTier == 0) 1.9f else 2.6f,
                tree.yawDeg,
              )
              GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
              coneMesh.draw()
            }
          }
          TreeKind.CYPRESS_ACACIA -> {
            GLES20.glUniform1f(uWind, 0f)
            GLES20.glUniform1i(uMaterialType, MaterialSurface.WOOD.id)
            GLES20.glUniform1f(uEmissive, 0f)
            GLES20.glUniform1f(uMetallic, 0f)
            GLES20.glUniform1f(uRoughness, 0.86f)
            GLES20.glUniform3fv(uBaseColor, 1, trunkColor, 0)
            setBoxModel(tree.x, baseY + tree.height * 0.28f, tree.z, 0.42f, tree.height * 0.58f, 0.42f, tree.yawDeg)
            GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
            cylinderMesh.draw()

            GLES20.glUniform1i(uMaterialType, MaterialSurface.FOLIAGE.id)
            GLES20.glUniform1f(uRoughness, 0.70f)
            GLES20.glUniform1f(uWind, if (lodTier == 0) 0.35f else 0f)
            GLES20.glUniform3fv(uBaseColor, 1, acaciaGreen, 0)
            setBoxModel(tree.x, baseY + tree.height * 0.64f, tree.z, 5.2f, 1.45f, 4.8f, tree.yawDeg)
            GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
            sphereMesh.draw()
            if (lodTier < 2) {
              setBoxModel(tree.x + 1.2f, baseY + tree.height * 0.72f, tree.z - 0.8f, 3.2f, 1.15f, 3.0f, tree.yawDeg)
              GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
              sphereMesh.draw()
            }
          }
          TreeKind.TROPICAL_SHADE -> {
            GLES20.glUniform1f(uWind, 0f)
            GLES20.glUniform1i(uMaterialType, MaterialSurface.WOOD.id)
            GLES20.glUniform1f(uEmissive, 0f)
            GLES20.glUniform1f(uMetallic, 0f)
            GLES20.glUniform1f(uRoughness, 0.86f)
            GLES20.glUniform3fv(uBaseColor, 1, trunkColor, 0)

            setBoxModel(tree.x, baseY + tree.height * 0.26f, tree.z, 0.52f, tree.height * 0.54f, 0.52f, tree.yawDeg)
            GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
            cylinderMesh.draw()

            GLES20.glUniform1i(uMaterialType, MaterialSurface.FOLIAGE.id)
            GLES20.glUniform1f(uRoughness, 0.72f)
            GLES20.glUniform1f(uWind, if (lodTier == 0) 0.35f else 0f)

            val crownY = baseY + tree.height * 0.64f
            GLES20.glUniform3fv(uBaseColor, 1, shadeGreen1, 0)
            setBoxModel(tree.x, crownY + 0.35f, tree.z, 3.7f, 2.8f, 3.7f, tree.yawDeg)
            GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
            sphereMesh.draw()
            if (lodTier < 2) {
              GLES20.glUniform3fv(uBaseColor, 1, shadeGreen2, 0)
              setBoxModel(tree.x - 1.15f, crownY - 0.15f, tree.z + 0.75f, 2.6f, 2.2f, 2.6f, tree.yawDeg)
              GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
              sphereMesh.draw()
              if (lodTier == 0) {
                setBoxModel(tree.x + 1.15f, crownY - 0.10f, tree.z - 0.65f, 2.7f, 2.2f, 2.7f, tree.yawDeg)
                GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
                sphereMesh.draw()
              }
            }
          }
        }
      }
    }

    // 2B. Map-wide 3D GLB Grass (grass.glb + simple_grass_chunks.glb on both Nextera & India maps)
    drawGroundGrassTufts(
      uModel = uModel,
      uBaseColor = uBaseColor,
      uMaterialType = uMaterialType,
      uEmissive = uEmissive,
      uMetallic = uMetallic,
      uRoughness = uRoughness,
      uAlpha = uAlpha,
      uWind = uWind,
      uUseBaseTex = uUseBaseTexCached,
      uBaseTex = uBaseTexCached,
    )

    // 3. Streetlights seated on local TerrainHeightfield elevation (Frustum + LOD Culled)
    GLES20.glUniform1f(uWind, 0f)
    ensureStaticGroundHeightCache()
    val streetMaxDistSq = (175f * lodScale) * (175f * lodScale)
    val streetDetailDistSq = (85f * lodScale) * (85f * lodScale)
    for ((slIdx, sl) in sim.world.streetLights.withIndex()) {
      val dSq = distSqToCam(sl.x, sl.z)
      if (dSq > streetMaxDistSq) continue
      val baseY = cachedStreetLightHeights[slIdx]
      if (!isSphereInFrustum(sl.x, baseY + 3.0f, sl.z, 4.2f)) continue
      GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
      GLES20.glUniform1f(uEmissive, 0f)
      GLES20.glUniform1f(uMetallic, 0.6f)
      GLES20.glUniform1f(uRoughness, 0.35f)
      GLES20.glUniform3fv(uBaseColor, 1, poleColor, 0)

      setBoxModel(sl.x, baseY + 2.75f, sl.z, 0.22f, 5.5f, 0.22f, sl.yawDeg)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      cylinderMesh.draw()

      val rad = Math.toRadians(sl.yawDeg.toDouble()).toFloat()
      if (dSq <= streetDetailDistSq) {
        val armX = sl.x + sin(rad) * 0.75f
        val armZ = sl.z + cos(rad) * 0.75f
        setBoxModel(armX, baseY + 5.45f, armZ, 0.24f, 0.16f, 1.5f, sl.yawDeg)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
        boxMesh.draw()
      }

      val lampX = sl.x + sin(rad) * 1.35f
      val lampZ = sl.z + cos(rad) * 1.35f
      GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
      GLES20.glUniform1f(uEmissive, 0.45f + nightFactor * 0.65f)
      GLES20.glUniform3fv(uBaseColor, 1, sl.neonColor, 0)
      setBoxModel(lampX, baseY + 5.34f, lampZ, 0.48f, 0.16f, 0.52f, sl.yawDeg)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      boxMesh.draw()
    }

    // 4. Open-Top Sports Cars
    for (car in sim.vehicles) {
      drawOpenTopVehicle(car, uModel, uBaseColor, uMaterialType, uEmissive, uMetallic, uRoughness)
    }

    // 5. Speedboats (Frustum + Distance Culled)
    val boatMaxDistSq = (260f * lodScale) * (260f * lodScale)
    for (boat in sim.boats) {
      if (sim.activeBoat?.id != boat.id) {
        if (distSqToCam(boat.x, boat.z) > boatMaxDistSq) continue
        if (!isSphereInFrustum(boat.x, 0.4f, boat.z, 5.2f)) continue
      }
      drawSpeedboat(boat, uModel, uBaseColor, uMaterialType, uEmissive, uMetallic, uRoughness)
    }

    // 5B. Pulsing Vice Arms Gun Shop Buy Beacon
    val buyX = sim.world.gunShopBuyPos.first
    val buyZ = sim.world.gunShopBuyPos.second
    if (isSphereInFrustum(buyX, 0.8f, buyZ, 2.5f)) {
      val pulse = 0.5f + 0.5f * sin(sim.worldTimeSec * 4.2f)
      GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
      GLES20.glUniform1f(uEmissive, 0.9f + pulse * 0.6f)
      GLES20.glUniform3fv(uBaseColor, 1, beaconGoldColor, 0)
      setBoxModel(buyX, 0.14f, buyZ, 1.55f + pulse * 0.25f, 0.05f, 1.55f + pulse * 0.25f, 0f)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      cylinderMesh.draw()
      setBoxModel(buyX, 1.28f + pulse * 0.16f, buyZ, 0.34f, 0.34f, 0.34f, sim.worldTimeSec * 70f)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      boxMesh.draw()
    }

    // 5C. Collectible 3D House & Drop Loot Items (Guns, Medkits, Coins, Lv.3/4 Vests & Helmets)
    drawWorldLootItems(uModel, uBaseColor, uMaterialType, uEmissive, uMetallic, uRoughness)

    // 6. Townsfolk & Active Companions (Frustum + Adaptive Distance Culled)
    val inAnyVehicle = (sim.activeVehicle != null || sim.activeBoat != null)
    val maxEnemyVisDistSq =
      com.example.game.state.MAX_COMBAT_RANGE_M * com.example.game.state.MAX_COMBAT_RANGE_M
    for (ped in sim.pedestrians) {
      if (
        (ped.isFriend && inAnyVehicle && ped.reactionState != NpcReactionState.KNOCKED_DOWN) ||
          ped.drivingVehicleId != null
      ) {
        continue
      }
      val pxDx = ped.x - sim.playerX
      val pzDz = ped.z - sim.playerZ
      val pedPlayerDistSq = pxDx * pxDx + pzDz * pzDz
      // Enemies/bots are completely invisible beyond 70 m (even when houses, trees & cars remain visible in blur)
      if (!ped.isFriend && pedPlayerDistSq > maxEnemyVisDistSq) continue
      val pedDistSq = distSqToCam(ped.x, ped.z)
      if (pedDistSq > 16f && !isSphereInFrustum(ped.x, ped.y + 1.0f, ped.z, 2.2f)) continue
      val pedFleeing = ped.reactionState == NpcReactionState.FLEEING
      val pedFighting =
        ped.reactionState == NpcReactionState.FIGHTING_BACK ||
          (ped.reactionState == NpcReactionState.COMPANION && ped.attackMove != null)
      val pedSpeedNorm =
        when (ped.reactionState) {
          NpcReactionState.KNOCKED_DOWN -> 0f
          NpcReactionState.HANDS_UP_FLINCH -> 0.05f
          NpcReactionState.FLEEING -> 1.15f
          NpcReactionState.FIGHTING_BACK -> if (ped.attackMove != null) 0.15f else 0.95f
          NpcReactionState.COMPANION ->
            when {
              ped.sitProgress > 0.35f -> 0f
              ped.attackMove != null -> 0.15f
              else -> 0.85f
            }
          NpcReactionState.STROLLING -> 0.55f
        }

      if (ped.isFriend && ped.reactionState == NpcReactionState.KNOCKED_DOWN) {
        val sosPulse = 1.05f + 0.20f * kotlin.math.sin(sim.worldTimeSec * 7f)
        GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
        GLES20.glUniform1f(uEmissive, 1.35f)
        GLES20.glUniform3fv(uBaseColor, 1, sosRedColor, 0)
        setBoxModel(ped.x, ped.y + 0.07f, ped.z, 1.28f * sosPulse, 0.035f, 1.28f * sosPulse, sim.worldTimeSec * 80f)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
        cylinderMesh.draw()
        GLES20.glUniform1f(uEmissive, 0f)
      } else if (ped.isFriend && ped.reactionState != NpcReactionState.KNOCKED_DOWN) {
        GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
        GLES20.glUniform1f(uEmissive, 0.85f)
        GLES20.glUniform3fv(uBaseColor, 1, companionRingColor, 0)
        setBoxModel(ped.x, ped.y + 0.06f, ped.z, 1.05f, 0.03f, 1.05f, sim.worldTimeSec * 45f)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
        cylinderMesh.draw()
        GLES20.glUniform1f(uEmissive, 0f)
      } else if ((ped.isRivalFighter || ped.isHostileTarget) && !ped.isFriend && ped.reactionState != NpcReactionState.KNOCKED_DOWN) {
        GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
        if (sim.input.enemyOutlineEnabled) {
          val pulse = 1.0f + 0.14f * kotlin.math.sin(sim.worldTimeSec * 8f)
          GLES20.glUniform1f(uEmissive, 1.35f)
          GLES20.glUniform3fv(uBaseColor, 1, enemyOutlineColorA, 0)
          setBoxModel(ped.x, ped.y + 0.08f, ped.z, 1.32f * pulse, 0.045f, 1.32f * pulse, sim.worldTimeSec * 65f)
          GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
          cylinderMesh.draw()
          // Elevated target outline halo around enemy torso/head for high-visibility combat silhouette
          GLES20.glUniform1f(uEmissive, 1.15f)
          GLES20.glUniform3fv(uBaseColor, 1, enemyOutlineColorB, 0)
          setBoxModel(ped.x, ped.y + 1.08f, ped.z, 0.92f, 0.03f, 0.92f, -sim.worldTimeSec * 45f)
          GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
          cylinderMesh.draw()
        } else {
          GLES20.glUniform1f(uEmissive, if (pedFighting) 1.05f else 0.55f)
          GLES20.glUniform3fv(uBaseColor, 1, rivalRingColor, 0)
          setBoxModel(ped.x, ped.y + 0.06f, ped.z, 1.10f, 0.03f, 1.10f, sim.worldTimeSec * 55f)
          GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
          cylinderMesh.draw()
        }
        GLES20.glUniform1f(uEmissive, 0f)
      }

      val pedCrouchSit =
        if (ped.reactionState == NpcReactionState.FIGHTING_BACK && ped.crouchPeekTimerSec > 0.05f) {
          maxOf(ped.sitProgress, 0.68f)
        } else {
          ped.sitProgress
        }
      val pedAimNorm =
        if (
          (ped.isRivalFighter || ped.weapon != WeaponType.FISTS) &&
            ped.reactionState == NpcReactionState.FIGHTING_BACK &&
            ped.weapon != WeaponType.FISTS
        ) {
          1f
        } else {
          0f
        }
      val renderedPedGlb =
        drawGlbNpc(
          poolKey = "ped:${ped.id}",
          x = ped.x,
          y = ped.y + 0.04f,
          z = ped.z,
          yawRad = ped.yawRad,
          walkCycle = ped.walkCycle,
          speedNorm = pedSpeedNorm,
          isSprinting = pedFleeing,
          isSwimming = false,
          fallProgress = ped.fallProgress,
          worldTimeSec = sim.worldTimeSec,
          appearance = ped.appearance,
          uModel = uModel,
          uBaseColor = uBaseColor,
          uMaterialType = uMaterialType,
          uEmissive = uEmissive,
          uMetallic = uMetallic,
          uRoughness = uRoughness,
          uAlpha = uAlpha,
          sitProgress = pedCrouchSit,
          attackMove = if (pedFighting) ped.attackMove else null,
          attackProgress = ped.attackProgress,
          equippedWeapon = ped.weapon,
          aimNorm = pedAimNorm,
          muzzleFlash = if (ped.attackCooldownSec > 0.25f && pedAimNorm > 0.5f) 0.5f else 0f,
        )
      if (!renderedPedGlb) {
        characterRenderer.drawWalkingCharacter(
          x = ped.x,
          y = ped.y + 0.04f,
          z = ped.z,
          yawRad = ped.yawRad,
          walkCycle = ped.walkCycle,
          speedNorm = pedSpeedNorm,
          isSprinting = pedFleeing,
          isSwimming = false,
          armReachNorm = 0f,
          fallProgress = ped.fallProgress,
          worldTimeSec = sim.worldTimeSec,
          appearance = ped.appearance,
          uModel = uModel,
          uBaseColor = uBaseColor,
          uMaterialType = uMaterialType,
          uEmissive = uEmissive,
          uMetallic = uMetallic,
          uRoughness = uRoughness,
          sitProgress = pedCrouchSit,
          armsUpNorm = ped.armsUpNorm,
          attackMove = if (pedFighting) ped.attackMove else null,
          attackProgress = ped.attackProgress,
          equippedWeapon = ped.weapon,
          aimNorm = pedAimNorm,
          hitReactZone = ped.hitReactZone,
          hitReactProgress = (ped.hitReactTimerSec / 0.72f).coerceIn(0f, 1f),
          hitReactDirSign = ped.hitReactDirSign,
          vestLevel = ped.vestLevel,
          helmetLevel = ped.helmetLevel,
        )
      }
    }

    // 7. Ejected / Carjacked NPCs
    ejectedSnapshotScratch.clear()
    synchronized(sim) { ejectedSnapshotScratch.addAll(sim.ejectedNpcs) }
    for (npc in ejectedSnapshotScratch) {
      val edx = npc.x - sim.playerX
      val edz = npc.z - sim.playerZ
      if (edx * edx + edz * edz > maxEnemyVisDistSq) continue
      val ejectedSpeed = if (npc.fallProgress > 0.1f) 0.15f else if (npc.isFleeing) 1.15f else 0.55f
      val renderedEjectedGlb =
        drawGlbNpc(
          poolKey = "eject:${npc.id}",
          x = npc.x,
          y = npc.y,
          z = npc.z,
          yawRad = npc.yawRad,
          walkCycle = npc.walkCycle,
          speedNorm = ejectedSpeed,
          isSprinting = npc.isFleeing,
          isSwimming = npc.inWater,
          fallProgress = npc.fallProgress,
          worldTimeSec = sim.worldTimeSec,
          appearance = npc.appearance,
          uModel = uModel,
          uBaseColor = uBaseColor,
          uMaterialType = uMaterialType,
          uEmissive = uEmissive,
          uMetallic = uMetallic,
          uRoughness = uRoughness,
          uAlpha = uAlpha,
        )
      if (!renderedEjectedGlb) {
        characterRenderer.drawWalkingCharacter(
          x = npc.x,
          y = npc.y,
          z = npc.z,
          yawRad = npc.yawRad,
          walkCycle = npc.walkCycle,
          speedNorm = ejectedSpeed,
          isSprinting = npc.isFleeing,
          isSwimming = npc.inWater,
          armReachNorm = 0f,
          fallProgress = npc.fallProgress,
          worldTimeSec = sim.worldTimeSec,
          appearance = npc.appearance,
          uModel = uModel,
          uBaseColor = uBaseColor,
          uMaterialType = uMaterialType,
          uEmissive = uEmissive,
          uMetallic = uMetallic,
          uRoughness = uRoughness,
          armsUpNorm = if (npc.isFleeing && npc.fallProgress < 0.2f) 0.7f else 0f,
          hitReactZone = npc.hitReactZone,
          hitReactProgress = (npc.hitReactTimerSec / 0.70f).coerceIn(0f, 1f),
          hitReactDirSign = npc.hitReactDirSign,
        )
      }
    }

    // 8. Playable Hero Character (3D Lobby Showcase, On Foot, Skydiving, or Parachute Glide)
    val heroAppearance = currentPlayerAppearance()
    if (!sim.isPlaying) {
      // Tactical 3D beveled hexagonal pedestal pad under Hero in 3D Lobby
      val squadSnap = sim.lobbySquadSnapshot()
      val useLeaderTheme = sim.input.displayTeamLeaderLobby && squadSnap.isNotEmpty() && !sim.input.displayOwnLobby
      val ringCol = if (useLeaderTheme) leaderLobbyRingColor else lobbyRingCyan
      val accentCol = if (useLeaderTheme) lobbyRingGold else lobbyRingGold
      val baseGlow = if (sim.input.lobbyStyleDynamic) 1.05f else 0.82f
      val extraAura = if (sim.input.collectionSpecialEffects) 0.42f else 0f
      val hexYaw = 30f
      val padBaseColor = floatArrayOf(0.08f, 0.11f, 0.18f)
      val padDeckColor = floatArrayOf(0.05f, 0.07f, 0.12f)

      // 1. Solid outer dark metallic hex bevel base (top rests cleanly at playerY)
      GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
      GLES20.glUniform1f(uEmissive, 0f)
      GLES20.glUniform1f(uMetallic, 0.72f)
      GLES20.glUniform1f(uRoughness, 0.34f)
      GLES20.glUniform3fv(uBaseColor, 1, padBaseColor, 0)
      setBoxModel(sim.playerX, sim.playerY - 0.058f, sim.playerZ, 1.92f, 0.12f, 1.92f, hexYaw)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      hexPadMesh.draw()

      // 2. Glowing outer hex trim lip
      GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
      GLES20.glUniform1f(uEmissive, baseGlow + extraAura)
      GLES20.glUniform3fv(uBaseColor, 1, ringCol, 0)
      setBoxModel(sim.playerX, sim.playerY - 0.018f, sim.playerZ, 1.98f, 0.022f, 1.98f, hexYaw)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      hexPadRingMesh.draw()

      // 3. Subtle pulsing inner hex energy border right around character's feet
      val pulseScale = 1.54f + 0.03f * sin(sim.worldTimeSec * 2.6f)
      GLES20.glUniform1f(uEmissive, (baseGlow * 0.85f) + extraAura)
      GLES20.glUniform3fv(uBaseColor, 1, if (sim.input.collectionSpecialEffects) accentCol else ringCol, 0)
      setBoxModel(sim.playerX, sim.playerY + 0.001f, sim.playerZ, pulseScale, 0.009f, pulseScale, hexYaw)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      hexPadRingMesh.draw()

      // 4. Recessed dark matte hex center plate directly beneath hero's shoes
      GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
      GLES20.glUniform1f(uEmissive, 0f)
      GLES20.glUniform1f(uMetallic, 0.48f)
      GLES20.glUniform1f(uRoughness, 0.48f)
      GLES20.glUniform3fv(uBaseColor, 1, padDeckColor, 0)
      setBoxModel(sim.playerX, sim.playerY + 0.002f, sim.playerZ, 1.46f, 0.010f, 1.46f, hexYaw)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      hexPadRingMesh.draw()

      // Joined Squadmates standing beside Hero on compact matching hex pads
      val lobbySquad = sim.lobbySquadSnapshot()
      val lobbyOffsets = arrayOf(-1.26f to -0.58f, 1.30f to -0.62f, 2.35f to -1.28f)
      val lobbyYaws = floatArrayOf(0.32f, -0.26f, -0.38f)
      for ((idx, member) in lobbySquad.take(3).withIndex()) {
        val (ox, oz) = lobbyOffsets[idx]
        val mx = sim.playerX + ox
        val mz = sim.playerZ + oz
        val my = sim.computeGroundHeight(mx, mz, 0f)
        val memberApp = GameSimulation.HERO_PRESETS.getOrElse(member.heroIndex) { "MATE" to CartoonPresets.LEAN_BUDDY_BLUE }.second

        GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
        GLES20.glUniform1f(uEmissive, 0f)
        GLES20.glUniform1f(uMetallic, 0.65f)
        GLES20.glUniform1f(uRoughness, 0.38f)
        GLES20.glUniform3fv(uBaseColor, 1, padBaseColor, 0)
        setBoxModel(mx, my - 0.048f, mz, 1.24f, 0.10f, 1.24f, hexYaw)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
        hexPadMesh.draw()

        GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
        GLES20.glUniform1f(uEmissive, 0.72f)
        GLES20.glUniform3fv(uBaseColor, 1, lobbyRingCyan, 0)
        setBoxModel(mx, my - 0.012f, mz, 1.29f, 0.016f, 1.29f, hexYaw)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
        hexPadRingMesh.draw()

        GLES20.glUniform1f(uEmissive, 0f)

        val renderedLobbyGlb =
          drawGlbNpc(
            poolKey = "lobby:$idx",
            x = mx,
            y = my,
            z = mz,
            yawRad = lobbyYaws[idx],
            walkCycle = 0f,
            speedNorm = 0f,
            isSprinting = false,
            isSwimming = false,
            fallProgress = 0f,
            worldTimeSec = sim.worldTimeSec + idx * 1.3f,
            appearance = memberApp,
            uModel = uModel,
            uBaseColor = uBaseColor,
            uMaterialType = uMaterialType,
            uEmissive = uEmissive,
            uMetallic = uMetallic,
            uRoughness = uRoughness,
            uAlpha = uAlpha,
            equippedWeapon = member.weapon,
            inLobby = true,
          )
        if (!renderedLobbyGlb) {
          characterRenderer.drawWalkingCharacter(
            x = mx,
            y = my,
            z = mz,
            yawRad = lobbyYaws[idx],
            walkCycle = 0f,
            speedNorm = 0f,
            isSprinting = false,
            isSwimming = false,
            armReachNorm = 0f,
            fallProgress = 0f,
            worldTimeSec = sim.worldTimeSec + idx * 1.3f,
            appearance = memberApp,
            uModel = uModel,
            uBaseColor = uBaseColor,
            uMaterialType = uMaterialType,
            uEmissive = uEmissive,
            uMetallic = uMetallic,
            uRoughness = uRoughness,
            equippedWeapon = member.weapon,
          )
        }
      }
    }

    // Always render the player's actual 3D character inside the car (no fake cartoon hands)
    if (sim.activeBoat == null && sim.dropPhase != DropPhase.AIRPLANE) {
      val glbHero = heroGlbModel
      if (glbHero != null) {
        val useCustomClothAppearance =
          sim.equippedCloth != ClothStyle.PRESET_DEFAULT ||
            sim.equippedHair != HairCustomization.PRESET_DEFAULT ||
            sim.equippedPants != PantsStyle.PRESET_DEFAULT ||
            sim.heroPresetIndex != 0
        if (useCustomClothAppearance) {
          glbHero.drawLitWithAppearance(
            baseMatrix = glbPlayerMat,
            appearance = currentPlayerAppearance(),
            uModel = uModel,
            uBaseColor = uBaseColor,
            uMaterialType = uMaterialType,
            uEmissive = uEmissive,
            uMetallic = uMetallic,
            uRoughness = uRoughness,
            uAlpha = uAlpha,
            uUseBaseTex = worldShader.loc("uUseBaseTex"),
            uBaseTex = worldShader.loc("uBaseTex"),
          )
        } else {
          glbHero.drawLit(
            baseMatrix = glbPlayerMat,
            uModel = uModel,
            uBaseColor = uBaseColor,
            uMaterialType = uMaterialType,
            uEmissive = uEmissive,
            uMetallic = uMetallic,
            uRoughness = uRoughness,
            uAlpha = uAlpha,
            uUseBaseTex = worldShader.loc("uUseBaseTex"),
            uBaseTex = worldShader.loc("uBaseTex"),
          )
        }
        val holdingGloo3d =
          sim.isHoldingGlooWall &&
            !sim.isSwimming &&
            sim.activeVehicle == null &&
            sim.dropPhase == DropPhase.GROUND &&
            !sim.isPlayerEliminated
        val holdingFrag3d =
          !holdingGloo3d &&
            sim.isHoldingFragGrenade &&
            !sim.isSwimming &&
            sim.activeVehicle == null &&
            sim.dropPhase == DropPhase.GROUND &&
            !sim.isPlayerEliminated &&
            sim.playerReserveFragGrenades > 0
        if (holdingFrag3d || sim.grenadeThrowAnimTimerSec > 0f) {
          fragHandLocalVec[0] = glbHero.rightHandLocalPos[0]
          fragHandLocalVec[1] = glbHero.rightHandLocalPos[1] - 0.02f
          fragHandLocalVec[2] = glbHero.rightHandLocalPos[2] + 0.05f
          fragHandLocalVec[3] = 1f
          Matrix.multiplyMV(fragHandWorldVec, 0, glbPlayerMat, 0, fragHandLocalVec, 0)
          sim.lastFragHandWorldX = fragHandWorldVec[0]
          sim.lastFragHandWorldY = fragHandWorldVec[1]
          sim.lastFragHandWorldZ = fragHandWorldVec[2]
        }
        val armoryCharacterActive = sim.isGunShopOpen && sim.armoryPreviewMode != ArmoryPreviewMode.GUN_ONLY
        val effectiveWeapon =
          if (armoryCharacterActive) {
            sim.armoryPreviewWeapon ?: sim.equippedWeapon
          } else {
            sim.equippedWeapon
          }
        val showWeaponIn3d =
          !holdingGloo3d &&
            !holdingFrag3d &&
            sim.grenadeThrowAnimTimerSec <= 0f &&
            !sim.isSwimming &&
            effectiveWeapon != WeaponType.FISTS &&
            (sim.isPlaying || sim.showGunInLobby || armoryCharacterActive)
        if (holdingGloo3d) {
          Matrix.setIdentityM(glbGunLocalMat, 0)
          Matrix.translateM(
            glbGunLocalMat,
            0,
            glbHero.rightHandLocalPos[0],
            glbHero.rightHandLocalPos[1] - 0.02f,
            glbHero.rightHandLocalPos[2] + 0.05f,
          )
          Matrix.multiplyMM(glbGunWorldMat, 0, glbPlayerMat, 0, glbGunLocalMat, 0)
          GLES20.glUniform1f(worldShader.loc("uUseBaseTex"), 0f)
          GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
          GLES20.glUniform1f(uEmissive, 0.90f)
          GLES20.glUniform1f(uMetallic, 0.35f)
          GLES20.glUniform1f(uRoughness, 0.16f)
          GLES20.glUniform3fv(uBaseColor, 1, glooHandColorA, 0)
          Matrix.scaleM(tmpMat, 0, glbGunWorldMat, 0, 0.095f, 0.135f, 0.095f)
          GLES20.glUniformMatrix4fv(uModel, 1, false, tmpMat, 0)
          cylinderMesh.draw()
          GLES20.glUniform3fv(uBaseColor, 1, glooHandColorB, 0)
          Matrix.scaleM(tmpMat, 0, glbGunWorldMat, 0, 0.110f, 0.030f, 0.110f)
          GLES20.glUniformMatrix4fv(uModel, 1, false, tmpMat, 0)
          boxMesh.draw()
          GLES20.glUniform1f(uEmissive, 0f)
        } else if (holdingFrag3d) {
          // 3D olive-green pineapple frag grenade held in player's right hand with glowing red pin/fuse cap
          Matrix.setIdentityM(glbGunLocalMat, 0)
          Matrix.translateM(
            glbGunLocalMat,
            0,
            glbHero.rightHandLocalPos[0],
            glbHero.rightHandLocalPos[1] - 0.02f,
            glbHero.rightHandLocalPos[2] + 0.05f,
          )
          Matrix.multiplyMM(glbGunWorldMat, 0, glbPlayerMat, 0, glbGunLocalMat, 0)
          GLES20.glUniform1f(worldShader.loc("uUseBaseTex"), 0f)
          GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
          GLES20.glUniform1f(uEmissive, 0.08f)
          GLES20.glUniform1f(uMetallic, 0.45f)
          GLES20.glUniform1f(uRoughness, 0.34f)
          GLES20.glUniform3fv(uBaseColor, 1, lootGrenadeBodyColor, 0)
          Matrix.scaleM(tmpMat, 0, glbGunWorldMat, 0, 0.105f, 0.135f, 0.105f)
          GLES20.glUniformMatrix4fv(uModel, 1, false, tmpMat, 0)
          sphereMesh.draw()
          // Glowing red spoon/pin top ring so grenade reads immediately in hand
          GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
          GLES20.glUniform1f(uEmissive, 1.35f)
          GLES20.glUniform3fv(uBaseColor, 1, fragPinRedColor, 0)
          Matrix.translateM(tmpMat, 0, glbGunWorldMat, 0, 0f, 0.085f, 0f)
          Matrix.scaleM(tmpMat, 0, tmpMat, 0, 0.055f, 0.045f, 0.055f)
          GLES20.glUniformMatrix4fv(uModel, 1, false, tmpMat, 0)
          cylinderMesh.draw()
          GLES20.glUniform1f(uEmissive, 0f)
        } else if (
          sim.activeVehicle == null &&
            showWeaponIn3d &&
            sim.dropPhase == DropPhase.GROUND &&
            !sim.isPlayerEliminated
        ) {
          GlbGpuModel.computeDualHandGunSocket(
            outLocalMatrix = glbGunLocalMat,
            rightHandPos = glbHero.rightHandLocalPos,
            leftHandPos = glbHero.leftHandLocalPos,
            weapon = effectiveWeapon,
            aimNorm = sim.aimNorm,
            recoilNorm = sim.muzzleFlashNorm,
          )
          Matrix.multiplyMM(glbGunWorldMat, 0, glbPlayerMat, 0, glbGunLocalMat, 0)
          drawEquippedWeapon3d(
            gunMat = glbGunWorldMat,
            weapon = effectiveWeapon,
            modelAssetPath = effectiveWeapon.modelAssetPath ?: sim.equippedWeaponModelAssetPath(),
            muzzleFlash = sim.muzzleFlashNorm,
            gunSkin = sim.equippedGunSkin,
            uModel = uModel,
            uBaseColor = uBaseColor,
            uMaterialType = uMaterialType,
            uEmissive = uEmissive,
            uMetallic = uMetallic,
            uRoughness = uRoughness,
          )
        }
      } else if (sim.activeVehicle == null) {
        characterRenderer.drawWalkingCharacter(
          x = sim.playerX,
          y = sim.playerY,
          z = sim.playerZ,
          yawRad = sim.playerYawRad,
          walkCycle = sim.playerWalkCycle,
          speedNorm = sim.playerSpeedNorm,
          isSprinting = (sim.input.sprintHeld || sim.input.autoSprint) && sim.playerSpeedNorm > 0.5f,
          isSwimming = sim.isSwimming,
          armReachNorm = sim.playerArmReachNorm,
          fallProgress = if (sim.isPlayerEliminated || sim.isPlayerKnockedDown) sim.playerFallProgress else 0f,
          worldTimeSec = sim.worldTimeSec,
          appearance = heroAppearance,
          uModel = uModel,
          uBaseColor = uBaseColor,
          uMaterialType = uMaterialType,
          uEmissive = uEmissive,
          uMetallic = uMetallic,
          uRoughness = uRoughness,
          sitProgress = sim.sitProgress,
          attackMove = sim.activeAttackMove,
          attackProgress = sim.attackProgress,
          equippedWeapon =
            if (sim.isGunShopOpen && sim.armoryPreviewMode != ArmoryPreviewMode.GUN_ONLY) {
              sim.armoryPreviewWeapon ?: sim.equippedWeapon
            } else if (sim.isPlaying || sim.showGunInLobby) {
              sim.equippedWeapon
            } else {
              WeaponType.FISTS
            },
          aimNorm = sim.aimNorm,
          muzzleFlash = sim.muzzleFlashNorm,
          isSkydiving = sim.dropPhase == DropPhase.FREEFALL,
          skydiveDiveBlend = sim.skydiveDiveBlend,
          isParachuting = sim.dropPhase == DropPhase.PARACHUTE,
          parkourType = sim.activeParkour?.type,
          parkourProgress = sim.parkourProgress,
          airborneFallNorm = sim.airborneFallNorm,
          jumpNorm = sim.jumpAnimNorm,
          jumpVelYNorm = sim.jumpVelYNorm,
          jumpLegLeadSign = sim.jumpLegLeadSign,
          turnBankNorm = sim.turnBankNorm,
          landingReaction = sim.activeLandingReaction,
          landingProgress = sim.landingReactionProgress,
          vestLevel = sim.playerVestLevel,
          helmetLevel = sim.playerHelmetLevel,
          gunSkin = sim.equippedGunSkin,
          isHoldingGlooWall = sim.isHoldingGlooWall && sim.dropPhase == DropPhase.GROUND && !sim.isPlayerEliminated,
        )
      }
    }

    // 8A. Remote P2P Multiplayer Squadmates synced over PeerJS DataChannel
    if (sim.isPlaying) {
      for (remote in sim.remotePosesSnapshot()) {
        if (remote.dropPhase == DropPhase.AIRPLANE) continue
        val remoteApp = GameSimulation.HERO_PRESETS.getOrElse(remote.heroIndex) { "P2P" to CartoonPresets.LEAN_BUDDY_BLUE }.second
        val remoteSosRing = if (remote.isKnocked) floatArrayOf(1.0f, 0.25f, 0.22f) else lobbyRingCyan
        val ringScale = if (remote.isKnocked) 1.25f + 0.18f * kotlin.math.sin(sim.worldTimeSec * 7f) else 1.05f
        GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
        GLES20.glUniform1f(uEmissive, if (remote.isKnocked) 1.35f else 0.85f)
        GLES20.glUniform3fv(uBaseColor, 1, remoteSosRing, 0)
        setBoxModel(remote.x, remote.y + 0.06f, remote.z, ringScale, 0.03f, ringScale, sim.worldTimeSec * 45f)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
        cylinderMesh.draw()
        GLES20.glUniform1f(uEmissive, 0f)

        val renderedRemoteGlb =
          drawGlbNpc(
            poolKey = "remote:${remote.peerId}",
            x = remote.x,
            y = remote.y,
            z = remote.z,
            yawRad = remote.yawRad,
            walkCycle = if (remote.isKnocked) 0f else remote.walkCycle,
            speedNorm = if (remote.isKnocked) 0f else remote.speedNorm,
            isSprinting = !remote.isKnocked && remote.isSprinting,
            isSwimming = false,
            fallProgress = if (remote.isKnocked) 0.85f else 0f,
            worldTimeSec = sim.worldTimeSec,
            appearance = remoteApp,
            uModel = uModel,
            uBaseColor = uBaseColor,
            uMaterialType = uMaterialType,
            uEmissive = uEmissive,
            uMetallic = uMetallic,
            uRoughness = uRoughness,
            uAlpha = uAlpha,
            sitProgress = if (remote.isSitting) 1f else 0f,
            equippedWeapon = remote.weapon,
            isSkydiving = remote.dropPhase == DropPhase.FREEFALL,
            isParachuting = remote.dropPhase == DropPhase.PARACHUTE,
          )
        if (!renderedRemoteGlb) {
          characterRenderer.drawWalkingCharacter(
            x = remote.x,
            y = remote.y,
            z = remote.z,
            yawRad = remote.yawRad,
            walkCycle = if (remote.isKnocked) 0f else remote.walkCycle,
            speedNorm = if (remote.isKnocked) 0f else remote.speedNorm,
            isSprinting = !remote.isKnocked && remote.isSprinting,
            isSwimming = false,
            armReachNorm = 0f,
            fallProgress = if (remote.isKnocked) 0.85f else 0f,
            worldTimeSec = sim.worldTimeSec,
            appearance = remoteApp,
            uModel = uModel,
            uBaseColor = uBaseColor,
            uMaterialType = uMaterialType,
            uEmissive = uEmissive,
            uMetallic = uMetallic,
            uRoughness = uRoughness,
            sitProgress = if (remote.isSitting) 1f else 0f,
            equippedWeapon = remote.weapon,
            isSkydiving = remote.dropPhase == DropPhase.FREEFALL,
            isParachuting = remote.dropPhase == DropPhase.PARACHUTE,
          )
        }
        if (remote.dropPhase == DropPhase.PARACHUTE) {
          drawParachuteCanopy(
            px = remote.x,
            py = remote.y,
            pz = remote.z,
            yawRad = remote.yawRad,
            uModel = uModel,
            uBaseColor = uBaseColor,
            uMaterialType = uMaterialType,
            uEmissive = uEmissive,
            uMetallic = uMetallic,
            uRoughness = uRoughness,
          )
        }
      }
    }

    // 8B. 3D Curved Parachute Canopy & Riser Cords
    if (sim.dropPhase == DropPhase.PARACHUTE) {
      drawParachuteCanopy(
        px = sim.playerX,
        py = sim.playerY,
        pz = sim.playerZ,
        yawRad = sim.playerYawRad,
        uModel = uModel,
        uBaseColor = uBaseColor,
        uMaterialType = uMaterialType,
        uEmissive = uEmissive,
        uMetallic = uMetallic,
        uRoughness = uRoughness,
      )
    }

    // 8C. Air Force One 3D GLB Drop Jet + Flanking Escort Choppers & Rival Dropships
    if (sim.planeActiveInSky) {
      drawTransportAirplane(
        ax = sim.planeX,
        ay = sim.planeY,
        az = sim.planeZ,
        yawRad = sim.planeYawRad,
        uModel = uModel,
        uBaseColor = uBaseColor,
        uMaterialType = uMaterialType,
        uEmissive = uEmissive,
        uMetallic = uMetallic,
        uRoughness = uRoughness,
        uAlpha = uAlpha,
        uUseBaseTex = worldShader.loc("uUseBaseTex"),
        uBaseTex = worldShader.loc("uBaseTex"),
      )
      drawDropshipEscortFormation(
        ax = sim.planeX,
        ay = sim.planeY,
        az = sim.planeZ,
        yawRad = sim.planeYawRad,
        uModel = uModel,
        uBaseColor = uBaseColor,
        uMaterialType = uMaterialType,
        uEmissive = uEmissive,
        uMetallic = uMetallic,
        uRoughness = uRoughness,
        uAlpha = uAlpha,
        uUseBaseTex = worldShader.loc("uUseBaseTex"),
        uBaseTex = worldShader.loc("uBaseTex"),
      )
      drawPlaneEjectedDivers(uModel, uBaseColor, uMaterialType, uEmissive, uMetallic, uRoughness)
    }

    // 8D. Living World: Clouds, Express Train, Helicopters, Ambient Airplanes, Birds & Market AI Bots
    expandedRenderer.drawOpaqueLivingEntities(
      sim = sim,
      uModel = uModel,
      uBaseColor = uBaseColor,
      uMaterialType = uMaterialType,
      uEmissive = uEmissive,
      uMetallic = uMetallic,
      uRoughness = uRoughness,
      uAlpha = uAlpha,
      nightFactor = nightFactor,
    )

    // 9. Real Flying 3D Brass Bullet Projectiles & Hot Contrails + Hit Sparks
    val vfxEnabled = sim.input.visualEffectsEnabled
    bulletsSnapshotScratch.clear()
    sparksSnapshotScratch.clear()
    synchronized(sim) {
      bulletsSnapshotScratch.addAll(sim.bulletProjectiles)
      if (vfxEnabled) sparksSnapshotScratch.addAll(sim.hitSparks)
    }
    val bulletsSnapshot = bulletsSnapshotScratch
    val sparksSnapshot = sparksSnapshotScratch
    if (bulletsSnapshot.isNotEmpty() || sparksSnapshot.isNotEmpty()) {
      for (b in bulletsSnapshot) {
        if (!isSphereInFrustum(b.x, b.y, b.z, 2.2f)) continue
        val speed = hypot(hypot(b.vx, b.vz), b.vy).coerceAtLeast(1e-3f)
        val yawDeg = Math.toDegrees(atan2(b.vx.toDouble(), b.vz.toDouble())).toFloat()
        val pitchDeg = -Math.toDegrees(asin((b.vy / speed).coerceIn(-1f, 1f).toDouble())).toFloat()

        // Physical metallic bullet slug head
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, b.x, b.y, b.z)
        Matrix.rotateM(modelMat, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMat, 0, pitchDeg, 1f, 0f, 0f)
        Matrix.scaleM(modelMat, 0, 0.055f, 0.055f, 0.22f)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
        GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
        GLES20.glUniform1f(uMetallic, 0.92f)
        GLES20.glUniform1f(uRoughness, 0.16f)
        GLES20.glUniform1f(uEmissive, if (vfxEnabled) 0.55f else 0.1f)
        GLES20.glUniform3fv(uBaseColor, 1, brassSlugColor, 0)
        sphereMesh.draw()

        if (vfxEnabled) {
          // Crisp aerodynamic glowing tracer wake behind the bullet using weapons.json color & width
          val dx = b.x - b.prevX
          val dy = b.y - b.prevY
          val dz = b.z - b.prevZ
          val segLen = hypot(hypot(dx, dz), dy).coerceIn(0.85f, 4.2f)
          val widthM = b.tracerWidthM.coerceIn(0.024f, 0.085f)
          val dirX = b.vx / speed
          val dirY = b.vy / speed
          val dirZ = b.vz / speed
          Matrix.setIdentityM(modelMat, 0)
          Matrix.translateM(
            modelMat,
            0,
            b.x - dirX * (segLen * 0.55f),
            b.y - dirY * (segLen * 0.55f),
            b.z - dirZ * (segLen * 0.55f),
          )
          Matrix.rotateM(modelMat, 0, yawDeg, 0f, 1f, 0f)
          Matrix.rotateM(modelMat, 0, pitchDeg, 1f, 0f, 0f)
          Matrix.scaleM(modelMat, 0, widthM, widthM, segLen)
          val tHex = b.tracerColorHex
          dynamicTracerColor[0] = ((tHex shr 16) and 0xFFL).toFloat() / 255f
          dynamicTracerColor[1] = ((tHex shr 8) and 0xFFL).toFloat() / 255f
          dynamicTracerColor[2] = (tHex and 0xFFL).toFloat() / 255f
          GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
          GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
          GLES20.glUniform1f(uMetallic, 0f)
          GLES20.glUniform1f(uRoughness, 0.18f)
          GLES20.glUniform1f(uEmissive, 2.25f)
          GLES20.glUniform3fv(uBaseColor, 1, dynamicTracerColor, 0)
          boxMesh.draw()
        }
      }

      GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
      GLES20.glUniform1f(uMetallic, 0f)
      GLES20.glUniform1f(uRoughness, 0.2f)
      for (sp in sparksSnapshot) {
        if (!isSphereInFrustum(sp.x, sp.y, sp.z, 1.2f)) continue
        val progress = (sp.ageSec / sp.durationSec).coerceIn(0f, 1f)
        val fade = 1f - progress
        val rad =
          if (sp.isParticle) (sp.baseScale * (0.35f + fade * 0.95f)).coerceAtLeast(0.02f)
          else sp.baseScale + progress * 0.34f
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, sp.x, sp.y, sp.z)
        if (sp.isParticle) {
          val speed = hypot(hypot(sp.vx, sp.vz), sp.vy)
          if (speed > 0.2f) {
            val yawDeg = Math.toDegrees(atan2(sp.vx.toDouble(), sp.vz.toDouble())).toFloat()
            val pitchDeg = -Math.toDegrees(asin((sp.vy / speed).coerceIn(-1f, 1f).toDouble())).toFloat()
            Matrix.rotateM(modelMat, 0, yawDeg, 0f, 1f, 0f)
            Matrix.rotateM(modelMat, 0, pitchDeg, 1f, 0f, 0f)
            Matrix.scaleM(modelMat, 0, rad * 0.72f, rad * 0.72f, rad * 2.2f)
          } else {
            Matrix.scaleM(modelMat, 0, rad, rad, rad)
          }
        } else {
          Matrix.scaleM(modelMat, 0, rad, rad, rad)
        }
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
        GLES20.glUniform1f(uEmissive, (if (sp.isParticle) 2.55f else 1.85f) * fade)
        GLES20.glUniform3fv(uBaseColor, 1, sp.color, 0)
        if (sp.isParticle) boxMesh.draw() else sphereMesh.draw()
      }
      GLES20.glUniform1f(uEmissive, 0f)
    }

    // Active thrown frag grenades in flight / bouncing on ground with blinking red fuse light
    fragSnapshotScratch.clear()
    synchronized(sim) { fragSnapshotScratch.addAll(sim.fragGrenades) }
    if (fragSnapshotScratch.isNotEmpty()) {
      for (g in fragSnapshotScratch) {
        if (!isSphereInFrustum(g.x, g.y, g.z, 1.0f)) continue
        val spinDeg = (sim.worldTimeSec * 420f) % 360f
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, g.x, g.y, g.z)
        Matrix.rotateM(modelMat, 0, spinDeg, 1f, 0.45f, 0.2f)
        Matrix.scaleM(modelMat, 0, 0.13f, 0.17f, 0.13f)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
        GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
        GLES20.glUniform1f(uMetallic, 0.48f)
        GLES20.glUniform1f(uRoughness, 0.34f)
        GLES20.glUniform1f(uEmissive, 0.10f)
        GLES20.glUniform3fv(uBaseColor, 1, lootGrenadeBodyColor, 0)
        sphereMesh.draw()

        // Blinking red fuse warning beacon (blinks faster as fuse nears 0)
        val blinkRate = if (g.fuseSec < 0.6f) 26f else 12f
        val blinkOn = kotlin.math.sin(sim.worldTimeSec * blinkRate) > -0.15f
        if (blinkOn) {
          Matrix.setIdentityM(modelMat, 0)
          Matrix.translateM(modelMat, 0, g.x, g.y + 0.11f, g.z)
          Matrix.scaleM(modelMat, 0, 0.08f, 0.08f, 0.08f)
          GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
          GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
          GLES20.glUniform1f(uEmissive, 2.8f)
          GLES20.glUniform3fv(uBaseColor, 1, fragPinRedColor, 0)
          sphereMesh.draw()
        }
      }
      GLES20.glUniform1f(uEmissive, 0f)
    }
  }

  private fun drawOpenTopVehicle(
    car: VehicleRuntimeState,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
  ) {
    val yawDeg = Math.toDegrees(car.yawRad.toDouble()).toFloat()
    val pitchDeg = Math.toDegrees(car.pitchRad.toDouble()).toFloat()
    val rollDeg = Math.toDegrees(car.rollRad.toDouble()).toFloat()

    val isPlayerInside = (sim.activeVehicle?.id == car.id)
    val cDx = car.x - sim.camPos.x
    val cDz = car.z - sim.camPos.z
    val cDistSq = cDx * cDx + cDz * cDz
    if (!isPlayerInside) {
      val maxCarDist = 185f * adaptiveLodScale
      if (cDistSq > maxCarDist * maxCarDist) return
      if (cDistSq > 16f && !isSphereInFrustum(car.x, car.y + 1.0f, car.z, 3.6f)) return
    }

    val base = carBaseMat
    Matrix.setIdentityM(base, 0)
    Matrix.translateM(base, 0, car.x, car.y + 0.04f, car.z)
    Matrix.rotateM(base, 0, yawDeg, 0f, 1f, 0f)
    Matrix.rotateM(base, 0, pitchDeg, 1f, 0f, 0f)
    Matrix.rotateM(base, 0, rollDeg, 0f, 0f, 1f)

    val botDriver = car.driverBotId?.let { id -> sim.pedestrians.firstOrNull { it.id == id } }
    // Always display authentic GLB file colors & livery on parked map cars; apply custom paint only when player drives
    val carSkin = if (isPlayerInside) sim.equippedCarSkin else com.example.game.state.CarSkin.FACTORY_DEFAULT
    val effectiveBodyColor = carSkin.bodyColor ?: car.bodyColor
    val effectiveTrimColor = carSkin.trimColor ?: car.trimColor
    val spinDeg = Math.toDegrees(car.wheelSpinRad.toDouble()).toFloat()
    val steerDeg = Math.toDegrees(car.steerAngle.toDouble()).toFloat()
    val headGlow =
      if (isPlayerInside || car.isAiTraffic || botDriver != null || nightFactor > 0.15f) 0.95f else 0.30f

    // 1. Render full batched 3D Bugatti Divo / Nissan GT-R GT1 GLB within adaptive LOD radius; distant cars use fast LOD silhouette
    val baseGlbDist =
      (if (isEmulator) {
        38f
      } else {
        when (sim.input.graphicsQualityLevel) {
          0 -> 48f
          1 -> 62f
          else -> 78f
        }
      }) * adaptiveLodScale
    val glbLodDistSq = baseGlbDist * baseGlbDist
    val hideShellForInterior = isPlayerInside && sim.vehicleCameraMode != VehicleCameraMode.EXTERIOR
    val loadedVehicleGlb = if (isPlayerInside || cDistSq <= glbLodDistSq) resolveVehicleGlbModel(car.modelAssetPath) else null
    if (loadedVehicleGlb != null) {
      loadedVehicleGlb.drawLit(
        baseMatrix = base,
        steerDeg = steerDeg,
        spinDeg = spinDeg,
        isBraking = car.isBraking,
        headGlow = headGlow,
        carSkin = carSkin,
        uModel = uModel,
        uBaseColor = uBaseColor,
        uMaterialType = uMaterialType,
        uEmissive = uEmissive,
        uMetallic = uMetallic,
        uRoughness = uRoughness,
        uAlpha = worldShader.loc("uAlpha"),
        uUseBaseTex = worldShader.loc("uUseBaseTex"),
        uBaseTex = worldShader.loc("uBaseTex"),
        hideShellForInterior = hideShellForInterior,
        blendGlass = isPlayerInside || cDistSq <= 400f,
      )
      if (isPlayerInside) {
        carInteriorRenderer.draw(
          car = car,
          baseMatrix = base,
          bodyColor = effectiveBodyColor,
          trimColor = effectiveTrimColor,
          cameraMode = sim.vehicleCameraMode,
          isAccelerating = sim.input.gasHeld,
          uModel = uModel,
          uBaseColor = uBaseColor,
          uMaterialType = uMaterialType,
          uEmissive = uEmissive,
          uMetallic = uMetallic,
          uRoughness = uRoughness,
          uUseBaseTex = worldShader.loc("uUseBaseTex"),
          uBaseTex = worldShader.loc("uBaseTex"),
        )
      }
      if (!hideShellForInterior) {
        drawVehicleIndianFlagPennant(car, base, uModel, uBaseColor, uMaterialType, uEmissive, uMetallic, uRoughness)
        drawVehicleBoostFlamesAndUnderglow(car, base, uModel, uBaseColor, uMaterialType, uEmissive)
      }
      return
    }

    if (hideShellForInterior) {
      carInteriorRenderer.draw(
        car = car,
        baseMatrix = base,
        bodyColor = effectiveBodyColor,
        trimColor = effectiveTrimColor,
        cameraMode = sim.vehicleCameraMode,
        isAccelerating = sim.input.gasHeld,
        uModel = uModel,
        uBaseColor = uBaseColor,
        uMaterialType = uMaterialType,
        uEmissive = uEmissive,
        uMetallic = uMetallic,
        uRoughness = uRoughness,
        uUseBaseTex = worldShader.loc("uUseBaseTex"),
        uBaseTex = worldShader.loc("uBaseTex"),
      )
      return
    }

    // Lower sculpted aerodynamic body shell
    GLES20.glUniformMatrix4fv(uModel, 1, false, base, 0)
    GLES20.glUniform3fv(uBaseColor, 1, effectiveBodyColor, 0)
    GLES20.glUniform1i(uMaterialType, MaterialSurface.CAR_PAINT.id)
    GLES20.glUniform1f(uEmissive, 0f)
    GLES20.glUniform1f(uMetallic, carSkin.metallic)
    GLES20.glUniform1f(uRoughness, carSkin.roughness)
    carBodyMesh.draw()

    // Signature Bugatti Divo aero kit (C-line cyan intake arch, horseshoe grille, dorsal fin, rear blade wing)
    if (car.modelAssetPath?.contains("bugatti", ignoreCase = true) == true || car.id.contains("bugatti", ignoreCase = true)) {
      val bugattiCyan = if (carSkin != com.example.game.state.CarSkin.FACTORY_DEFAULT) effectiveTrimColor else floatArrayOf(0.06f, 0.80f, 0.98f)
      val carbonDark = floatArrayOf(0.08f, 0.09f, 0.12f)
      // Carbon Lower Aero Skirts & Front Horseshoe Intake Frame
      GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
      GLES20.glUniform1f(uEmissive, 0f)
      GLES20.glUniform1f(uMetallic, 0.45f)
      GLES20.glUniform1f(uRoughness, 0.30f)
      GLES20.glUniform3fv(uBaseColor, 1, carbonDark, 0)
      drawChildBox(base, 0f, 0.34f, 2.15f, 0.62f, 0.34f, 0.14f, uModel) // Horseshoe grille
      boxMesh.draw()
      drawChildBox(base, -0.92f, 0.22f, 0.05f, 0.10f, 0.12f, 2.60f, uModel) // Left carbon skirt
      boxMesh.draw()
      drawChildBox(base, 0.92f, 0.22f, 0.05f, 0.10f, 0.12f, 2.60f, uModel) // Right carbon skirt
      boxMesh.draw()
      // Divo C-line cyan accent blades & dorsal fin
      GLES20.glUniform1i(uMaterialType, MaterialSurface.CAR_PAINT.id)
      GLES20.glUniform3fv(uBaseColor, 1, bugattiCyan, 0)
      drawChildBox(base, -0.94f, 0.62f, -0.25f, 0.06f, 0.56f, 1.35f, uModel)
      boxMesh.draw()
      drawChildBox(base, 0.94f, 0.62f, -0.25f, 0.06f, 0.56f, 1.35f, uModel)
      boxMesh.draw()
      drawChildBox(base, 0f, 0.92f, 1.35f, 0.48f, 0.04f, 1.45f, uModel) // Center cyan racing stripe
      boxMesh.draw()
      drawChildBox(base, 0f, 1.24f, -1.35f, 0.08f, 0.34f, 1.05f, uModel) // Dorsal shark fin
      boxMesh.draw()
    }

    // Open-Top Targa Cockpit Interior (recessed seats, dashboard, steering wheel, roll-bar!)
    val interiorDark = floatArrayOf(0.11f, 0.11f, 0.14f)
    val seatLeather = floatArrayOf(0.32f, 0.16f, 0.14f)
    GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
    GLES20.glUniform1f(uMetallic, 0.25f)
    GLES20.glUniform1f(uRoughness, 0.55f)
    // Cockpit deck tub
    GLES20.glUniform3fv(uBaseColor, 1, interiorDark, 0)
    drawChildBox(base, 0f, 0.68f, -0.15f, 1.48f, 0.14f, 1.50f, uModel)
    boxMesh.draw()
    // Dashboard cowl & Steering Wheel (on right/left side - let's put driver at x = 0.34f or -0.34f)
    drawChildBox(base, 0f, 0.96f, 0.56f, 1.50f, 0.26f, 0.34f, uModel)
    boxMesh.draw()

    // Steering Wheel Ring angled toward driver at x = -0.34f
    Matrix.setIdentityM(tmpMat, 0)
    Matrix.translateM(tmpMat, 0, -0.34f, 1.06f, 0.34f)
    Matrix.rotateM(tmpMat, 0, -32f, 1f, 0f, 0f)
    Matrix.rotateM(tmpMat, 0, Math.toDegrees(car.steerAngle.toDouble()).toFloat() * 1.8f, 0f, 1f, 0f)
    Matrix.scaleM(tmpMat, 0, 0.34f, 0.06f, 0.34f)
    Matrix.multiplyMM(modelMat, 0, base, 0, tmpMat, 0)
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
    cylinderMesh.draw()

    // Twin Sport Bucket Seats
    GLES20.glUniform3fv(uBaseColor, 1, seatLeather, 0)
    for (sx in listOf(-0.36f, 0.36f)) {
      drawChildBox(base, sx, 0.80f, -0.18f, 0.46f, 0.16f, 0.52f, uModel)
      boxMesh.draw()
      drawChildBox(base, sx, 1.12f, -0.44f, 0.44f, 0.58f, 0.14f, uModel)
      boxMesh.draw()
    }

    // Sleek Rear Targa Roll Hoop / Pillars (leaves top & sides wide open so driver is 100% visible!)
    GLES20.glUniform3fv(uBaseColor, 1, effectiveBodyColor, 0)
    GLES20.glUniform1i(uMaterialType, MaterialSurface.CAR_PAINT.id)
    GLES20.glUniform1f(uMetallic, carSkin.metallic)
    GLES20.glUniform1f(uRoughness, carSkin.roughness)
    drawChildBox(base, -0.72f, 1.24f, -0.78f, 0.12f, 0.62f, 0.36f, uModel)
    boxMesh.draw()
    drawChildBox(base, 0.72f, 1.24f, -0.78f, 0.12f, 0.62f, 0.36f, uModel)
    boxMesh.draw()
    drawChildBox(base, 0f, 1.52f, -0.82f, 1.56f, 0.10f, 0.28f, uModel)
    boxMesh.draw()

    // Front Windshield A-Pillars
    GLES20.glUniform3fv(uBaseColor, 1, effectiveTrimColor, 0)
    drawChildBox(base, -0.74f, 1.20f, 0.58f, 0.08f, 0.54f, 0.10f, uModel)
    boxMesh.draw()
    drawChildBox(base, 0.74f, 1.20f, 0.58f, 0.08f, 0.54f, 0.10f, uModel)
    boxMesh.draw()
    drawChildBox(base, 0f, 1.46f, 0.48f, 1.56f, 0.07f, 0.10f, uModel)
    boxMesh.draw()

    // Hood & Rear Racing Stripe when a custom CarSkin is active or Police Cruiser Livery + Lightbar
    if (car.isPoliceCar) {
      val whiteDoor = floatArrayOf(0.95f, 0.96f, 0.99f)
      GLES20.glUniform1i(uMaterialType, MaterialSurface.CAR_PAINT.id)
      GLES20.glUniform1f(uEmissive, 0f)
      GLES20.glUniform3fv(uBaseColor, 1, whiteDoor, 0)
      drawChildBox(base, 0f, 0.87f, 1.26f, 0.72f, 0.03f, 1.28f, uModel) // Police hood insignia panel
      boxMesh.draw()
      drawChildBox(base, -0.91f, 0.62f, -0.10f, 0.06f, 0.44f, 1.48f, uModel) // Left white police door
      boxMesh.draw()
      drawChildBox(base, 0.91f, 0.62f, -0.10f, 0.06f, 0.44f, 1.48f, uModel) // Right white police door
      boxMesh.draw()

      // Flashing Red & Blue Siren Lightbar mounted on Roll Hoop
      val sirenPhase = ((sim.worldTimeSec * 8f).toInt() % 2 == 0)
      val activeSiren = car.isPoliceDispatched || sim.activeVehicle?.id == car.id
      val redGlow = if (activeSiren) (if (sirenPhase) 1.75f else 0.25f) else 0.40f
      val blueGlow = if (activeSiren) (if (!sirenPhase) 1.75f else 0.25f) else 0.40f
      GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
      GLES20.glUniform1f(uEmissive, redGlow)
      GLES20.glUniform3fv(uBaseColor, 1, floatArrayOf(1.0f, 0.14f, 0.20f), 0)
      drawChildBox(base, -0.34f, 1.65f, -0.82f, 0.56f, 0.14f, 0.26f, uModel)
      boxMesh.draw()
      GLES20.glUniform1f(uEmissive, blueGlow)
      GLES20.glUniform3fv(uBaseColor, 1, floatArrayOf(0.14f, 0.58f, 1.0f), 0)
      drawChildBox(base, 0.34f, 1.65f, -0.82f, 0.56f, 0.14f, 0.26f, uModel)
      boxMesh.draw()
      GLES20.glUniform1f(uEmissive, 0f)
    } else if (carSkin != com.example.game.state.CarSkin.FACTORY_DEFAULT) {
      GLES20.glUniform1f(uEmissive, carSkin.emissiveTrim)
      drawChildBox(base, 0f, 0.87f, 1.28f, 0.42f, 0.03f, 1.32f, uModel)
      boxMesh.draw()
      drawChildBox(base, 0f, 0.94f, -1.42f, 0.42f, 0.03f, 0.94f, uModel)
      boxMesh.draw()
    }

    // Rear GT Wing Spoiler & Front Carbon Splitter
    GLES20.glUniform1f(uEmissive, carSkin.emissiveTrim * 0.5f)
    GLES20.glUniform1f(uMetallic, 0.35f)
    GLES20.glUniform1f(uRoughness, 0.35f)
    drawChildBox(base, 0f, 1.18f, -1.96f, 1.84f, 0.08f, 0.36f, uModel)
    boxMesh.draw()
    drawChildBox(base, -0.64f, 1.04f, -1.96f, 0.10f, 0.24f, 0.24f, uModel)
    boxMesh.draw()
    drawChildBox(base, 0.64f, 1.04f, -1.96f, 0.10f, 0.24f, 0.24f, uModel)
    boxMesh.draw()
    drawChildBox(base, 0f, 0.20f, 2.12f, 1.88f, 0.08f, 0.24f, uModel)
    boxMesh.draw()
    GLES20.glUniform1f(uEmissive, 0f)

    // Visible Seated Driver inside the Cockpit (+ Companion riding passenger seat!)
    val isPoliceDriving = car.isPoliceCar && car.isPoliceDispatched && !car.officerDisembarked && !isPlayerInside
    val glbHandlesPlayerDriver = isPlayerInside && heroGlbModel != null
    val cdx = car.x - sim.playerX
    val cdz = car.z - sim.playerZ
    val carWithinEnemyVisRange =
      (cdx * cdx + cdz * cdz) <=
        com.example.game.state.MAX_COMBAT_RANGE_M * com.example.game.state.MAX_COMBAT_RANGE_M
    val showBotDriver = botDriver != null && (botDriver.isFriend || carWithinEnemyVisRange)
    if ((!glbHandlesPlayerDriver && isPlayerInside) || car.isAiTraffic || showBotDriver || isPoliceDriving) {
      val driverAppearance =
        when {
          isPlayerInside -> currentPlayerAppearance()
          botDriver != null -> botDriver.appearance
          else -> car.appearance
        }
      characterRenderer.drawSeatedDriver(
        parent = base,
        seatX = -0.34f,
        seatY = 0.78f,
        seatZ = -0.14f,
        worldTimeSec = sim.worldTimeSec,
        appearance = driverAppearance,
        uModel = uModel,
        uBaseColor = uBaseColor,
        uMaterialType = uMaterialType,
        uEmissive = uEmissive,
        uMetallic = uMetallic,
        uRoughness = uRoughness,
      )
    }
    if (isPlayerInside) {
        val companion =
          sim.pedestrians.firstOrNull {
            it.isFriend && it.reactionState != NpcReactionState.KNOCKED_DOWN
          }
        if (companion != null) {
          characterRenderer.drawSeatedDriver(
            parent = base,
            seatX = 0.34f,
            seatY = 0.78f,
            seatZ = -0.14f,
            worldTimeSec = sim.worldTimeSec,
            appearance = companion.appearance,
            uModel = uModel,
            uBaseColor = uBaseColor,
            uMaterialType = uMaterialType,
            uEmissive = uEmissive,
            uMetallic = uMetallic,
            uRoughness = uRoughness,
          )
        }
    }

    // Glowing Twin Headlights (+Z front)
    GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
    GLES20.glUniform1f(uEmissive, headGlow)
    GLES20.glUniform3fv(uBaseColor, 1, floatArrayOf(0.84f, 0.96f, 1.0f), 0)
    drawChildBox(base, -0.66f, 0.48f, 2.09f, 0.36f, 0.13f, 0.08f, uModel)
    boxMesh.draw()
    drawChildBox(base, 0.66f, 0.48f, 2.09f, 0.36f, 0.13f, 0.08f, uModel)
    boxMesh.draw()

    // Rear Tail-Light Bar
    val brakeGlow = if (car.isBraking) 1.45f else 0.60f
    GLES20.glUniform1f(uEmissive, brakeGlow)
    GLES20.glUniform3fv(uBaseColor, 1, floatArrayOf(1.0f, 0.12f, 0.20f), 0)
    drawChildBox(base, 0f, 0.68f, -2.13f, 1.66f, 0.14f, 0.07f, uModel)
    boxMesh.draw()

    drawVehicleIndianFlagHoodDecal(base, uModel, uBaseColor, uMaterialType, uEmissive, uMetallic, uRoughness)
    drawVehicleIndianFlagPennant(car, base, uModel, uBaseColor, uMaterialType, uEmissive, uMetallic, uRoughness)
    drawVehicleBoostFlamesAndUnderglow(car, base, uModel, uBaseColor, uMaterialType, uEmissive)

    // 4 Rotating Wheels
    val wheelPositions =
      arrayOf(
        floatArrayOf(-0.92f, 0.34f, 1.32f, 1f),
        floatArrayOf(0.92f, 0.34f, 1.32f, 1f),
        floatArrayOf(-0.92f, 0.34f, -1.30f, 0f),
        floatArrayOf(0.92f, 0.34f, -1.30f, 0f),
      )
    val tireColor = floatArrayOf(0.08f, 0.08f, 0.10f)
    val rimColor = floatArrayOf(0.80f, 0.84f, 0.90f)

    for (wp in wheelPositions) {
      val steer = if (wp[3] > 0.5f) steerDeg else 0f
      Matrix.setIdentityM(tmpMat, 0)
      Matrix.translateM(tmpMat, 0, car.x, car.y + 0.04f, car.z)
      Matrix.rotateM(tmpMat, 0, yawDeg, 0f, 1f, 0f)
      Matrix.rotateM(tmpMat, 0, pitchDeg, 1f, 0f, 0f)
      Matrix.rotateM(tmpMat, 0, rollDeg, 0f, 0f, 1f)
      Matrix.translateM(tmpMat, 0, wp[0], wp[1], wp[2])
      Matrix.rotateM(tmpMat, 0, steer, 0f, 1f, 0f)
      Matrix.rotateM(tmpMat, 0, spinDeg, 1f, 0f, 0f)
      Matrix.rotateM(tmpMat, 0, 90f, 0f, 0f, 1f)

      System.arraycopy(tmpMat, 0, modelMat, 0, 16)
      Matrix.scaleM(modelMat, 0, 0.72f, 0.28f, 0.72f)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
      GLES20.glUniform1f(uEmissive, 0f)
      GLES20.glUniform1f(uMetallic, 0.05f)
      GLES20.glUniform1f(uRoughness, 0.85f)
      GLES20.glUniform3fv(uBaseColor, 1, tireColor, 0)
      cylinderMesh.draw()

      System.arraycopy(tmpMat, 0, modelMat, 0, 16)
      Matrix.scaleM(modelMat, 0, 0.44f, 0.31f, 0.44f)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      GLES20.glUniform1f(uMetallic, 0.92f)
      GLES20.glUniform1f(uRoughness, 0.18f)
      GLES20.glUniform3fv(uBaseColor, 1, rimColor, 0)
      cylinderMesh.draw()
    }
  }

  private fun drawVehicleBoostFlamesAndUnderglow(
    car: VehicleRuntimeState,
    base: FloatArray,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
  ) {
    if (nightFactor > 0.1f) {
      GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
      GLES20.glUniform1f(uEmissive, 0.75f)
      GLES20.glUniform3fv(uBaseColor, 1, car.bodyColor, 0)
      drawChildBox(base, 0f, 0.12f, 0f, 1.62f, 0.04f, 3.2f, uModel)
      boxMesh.draw()
    }
    if (car.isBoosting) {
      val flicker = 0.65f + 0.35f * sin(sim.worldTimeSec * 42f)
      val flameLen = 0.48f + flicker * 0.42f
      GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
      GLES20.glUniform1f(uEmissive, 1.9f)
      GLES20.glUniform3fv(uBaseColor, 1, floatArrayOf(0.18f, 0.88f, 1.0f), 0)
      for (ex in listOf(-0.28f, -0.10f, 0.10f, 0.28f)) {
        drawChildBox(base, ex, 0.34f, -2.28f - flameLen * 0.4f, 0.11f, 0.10f, flameLen, uModel)
        boxMesh.draw()
      }
      GLES20.glUniform1f(uEmissive, 0f)
    }
  }

  private fun initCarIndianFlagTextures() {
    if (carIndianFlagHoodTexId == 0) {
      val bmp = LiveryTexturePainter.createCarIndianFlagBitmap(512, 256, flipVerticalForBoxSide = false)
      carIndianFlagHoodTexId = uploadUiBitmapTexture(bmp)
      if (!bmp.isRecycled) bmp.recycle()
    }
    if (carIndianFlagSideTexId == 0) {
      val bmp = LiveryTexturePainter.createCarIndianFlagBitmap(512, 256, flipVerticalForBoxSide = true)
      carIndianFlagSideTexId = uploadUiBitmapTexture(bmp)
      if (!bmp.isRecycled) bmp.recycle()
    }
  }

  private fun uploadUiBitmapTexture(bmp: android.graphics.Bitmap): Int {
    val tex = IntArray(1)
    GLES20.glGenTextures(1, tex, 0)
    val texId = tex[0]
    if (texId == 0) return 0
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
    android.opengl.GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
    GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
    return texId
  }

  private fun updateRealStartupLoadingProgress() {
    // 1. Engine & shader staging (0.00 -> 0.28)
    val stageFrac = (worldInitStage.toFloat() / 12f).coerceIn(0f, 1f)
    // 2. Terrain chunk generation & GPU upload (0.28 -> 0.45)
    val terrainFrac =
      when {
        isSceneReady -> 1f
        preloadedTerrain != null -> {
          val total = preloadedTerrain?.size?.coerceAtLeast(1) ?: 1
          (stagedTerrainChunks.size.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        }
        else -> 0f
      }
    // 3. cyber_male_charector.glb + Idle/Rifle/Run/Jump FBX animations (0.45 -> 0.74)
    val classicHero = heroModels[HeroCharacterModel.CLASSIC_GLB]
    val heroFrac =
      when {
        classicHero != null -> {
          val clipBonus =
            (if (classicHero.hasIdleFbxClip) 0.08f else 0f) +
              (if (classicHero.hasRifleIdleFbxClip) 0.04f else 0f) +
              (if (classicHero.hasRunningFbxClip) 0.04f else 0f)
          (0.84f + clipBonus).coerceIn(0f, 1f)
        }
        preloadedHeroModels.containsKey(HeroCharacterModel.CLASSIC_GLB) -> 0.65f
        requestedHeroQueue.contains(HeroCharacterModel.CLASSIC_GLB) -> 0.25f
        else -> 0.05f
      }
    // 4. Weapon GLBs + drop plane preload/upload (0.74 -> 0.88)
    val weaponCount = (weaponGlbModels.size + preloadedWeaponModels.size).coerceAtMost(3)
    val planeReady = if (airForceOneModel != null || preloadedAirForceOne != null) 1f else 0f
    val gearFrac = ((weaponCount.toFloat() / 3f) * 0.75f + planeReady * 0.25f).coerceIn(0f, 1f)
    // 5. Lobby hangar backdrop texture ready (0.88 -> 1.00)
    val hangarReady = if (lobbyHangarTexId != 0 || lobbyHangarLoadAttempted) 1f else 0f
    // 6. Audio samples decoded into memory (weighted smoothly into startup progress)
    val audioFrac = (audioLoadProgressProvider?.invoke() ?: 1f).coerceIn(0f, 1f)

    val rawProgress =
      stageFrac * 0.24f +
        terrainFrac * 0.14f +
        heroFrac * 0.25f +
        gearFrac * 0.12f +
        hangarReady * 0.10f +
        audioFrac * 0.15f

    val status =
      when {
        worldInitStage < 6 -> "Initializing shaders & audio…"
        worldInitStage < 11 -> "Compiling arena lighting…"
        !isSceneReady -> "Building terrain chunks…"
        classicHero == null -> "Loading cyber_male_charector.glb…"
        weaponCount < 3 -> "Loading weapon models & FBX clips…"
        audioFrac < 0.999f -> "Decoding audio samples (${(audioFrac * 100f).toInt()}%)…"
        hangarReady < 1f -> "Loading hangar bay…"
        else -> "Arena ready"
      }

    val clamped = rawProgress.coerceIn(0f, 1f)
    // Keep progress strictly monotonic so the hexagon bar never flickers backward
    if (clamped >= startupLoadingProgress) {
      startupLoadingProgress = clamped
    }
    startupLoadingStatus = status
    // Mark assets genuinely ready once core world + primary hero GLB + hangar backdrop + audio decode finish
    if (isSceneReady && classicHero != null && hangarReady >= 1f && audioFrac >= 0.999f) {
      startupLoadingProgress = 1f
      startupLoadingStatus = "Arena ready"
      startupAssetsReady = true
    } else if (isSceneReady && classicHero != null && weaponCount >= 1) {
      // Kick off hangar backdrop texture load while still on the loading screen so the crossfade is instant
      ensureLobbyHangarResources()
    }
  }

  private fun drawStartupArenaFrame(
    dtSec: Float,
    isBurst: Boolean,
    allowHeroDraw: Boolean,
  ) {
    val arena = startupArenaRenderer ?: StartupArenaRenderer().also { startupArenaRenderer = it }
    if (!arena.ensureInitialized()) {
      GLES20.glClearColor(0.015f, 0.025f, 0.068f, 1f)
      GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
      return
    }

    val burstP = if (isBurst) startupBurstProgress.coerceIn(0f, 1f) else 0f
    val vp =
      arena.computeCamera(
        viewWidth = viewWidth,
        viewHeight = viewHeight,
        phase = if (isBurst) StartupPhase.INTRO_BURST else StartupPhase.LOADING,
        loadingElapsedSec = startupLoadingElapsedSec,
        burstProgress = burstP,
        outCamPos = startupCamPos,
      )

    GLES20.glClearColor(0.014f, 0.024f, 0.068f, 1f)
    GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
    arena.drawArenaBackdropAndFloor(elapsedTimeSec, burstP, isBurst)

    // Energy ring expands right behind the hero's upper body during Intro Burst
    if (isBurst) {
      arena.drawIntroEnergyRing(burstP)
    }

    if (!allowHeroDraw) return

    // Always showcase cyber_male_charector.glb (CLASSIC_GLB) playing Idle.fbx
    val hero = heroModels[HeroCharacterModel.CLASSIC_GLB] ?: heroGlbModel ?: return
    startupHeroAnimTimeSec += dtSec

    // Short confident head turn during Intro Burst (smooth glance left-to-center toward camera)
    val headTurnYawDeg =
      if (!isBurst) {
        0f
      } else {
        when {
          burstP < 0.18f -> 0f
          burstP < 0.52f -> {
            val k = ((burstP - 0.18f) / 0.34f).coerceIn(0f, 1f)
            val s = k * k * (3f - 2f * k)
            -18f * s
          }
          burstP < 0.85f -> {
            val k = ((burstP - 0.52f) / 0.33f).coerceIn(0f, 1f)
            val s = k * k * (3f - 2f * k)
            -18f + 22f * s
          }
          else -> {
            val k = ((burstP - 0.85f) / 0.15f).coerceIn(0f, 1f)
            4f * (1f - k)
          }
        }
      }

    hero.updateAnimation(
      walkCycle = 0f,
      speedNorm = 0f,
      isSprinting = false,
      isSwimming = false,
      fallProgress = 0f,
      worldTimeSec = startupHeroAnimTimeSec,
      dtSec = dtSec,
      equippedWeapon = WeaponType.FISTS,
      inLobby = true,
      extraHeadTurnYawDeg = headTurnYawDeg,
    )

    // Stand on glowing hexagon pad at (0,0,0), angled slightly toward screen center
    val heroYawRad = if (isBurst) -0.18f * (1f - burstP * 0.65f) else -0.24f
    GlbGpuModel.computePlayerTransform(
      outMatrix = startupHeroMat,
      x = 0f,
      y = 0f,
      z = 0f,
      yawRad = heroYawRad,
      fallProgress = 0f,
      sitProgress = 0f,
      proneProgress = 0f,
      landingReaction = null,
      landingProgress = 0f,
      hasSkeletalRig = hero.stats.rig.hasLocomotionRig,
      walkCycle = 0f,
      speedNorm = 0f,
      isSprinting = false,
      isGrounded = true,
      hasFbxDirectRun = hero.hasRunningFbxClip || hero.hasIdleFbxClip || hero.hasRifleIdleFbxClip,
    )

    // Crisp cool key light + dark arena fill so details stay sharp before dual rim pass
    val prevVp = FloatArray(16)
    System.arraycopy(viewProjMat, 0, prevVp, 0, 16)
    System.arraycopy(vp, 0, viewProjMat, 0, 16)

    sunDir[0] = -0.35f; sunDir[1] = 0.68f; sunDir[2] = 0.64f
    sunColor[0] = 0.80f; sunColor[1] = 0.90f; sunColor[2] = 1.00f
    skyZenith[0] = 0.14f; skyZenith[1] = 0.24f; skyZenith[2] = 0.36f
    skyHorizon[0] = 0.28f; skyHorizon[1] = 0.20f; skyHorizon[2] = 0.34f
    nightFactor = 0.26f

    worldShader.use()
    bindCommonWorldUniforms()
    GLES20.glUniform3f(worldShader.loc("uCamPos"), startupCamPos[0], startupCamPos[1], startupCamPos[2])
    val uModel = worldShader.loc("uModel")
    val uBaseColor = worldShader.loc("uBaseColor")
    val uMaterialType = worldShader.loc("uMaterialType")
    val uEmissive = worldShader.loc("uEmissive")
    val uMetallic = worldShader.loc("uMetallic")
    val uRoughness = worldShader.loc("uRoughness")
    val uAlpha = worldShader.loc("uAlpha")
    val uWind = worldShader.loc("uWind")
    val uUseBaseTex = worldShader.loc("uUseBaseTex")
    val uBaseTex = worldShader.loc("uBaseTex")
    val uHasShadowMap = worldShader.loc("uHasShadowMap")
    val uHeadlightOn = worldShader.loc("uHeadlightOn")

    GLES20.glUniform1f(uWind, 0f)
    GLES20.glUniform1f(uHasShadowMap, 0f)
    GLES20.glUniform1f(uHeadlightOn, 0f)
    GLES20.glUniform1f(uUseBaseTex, 0f)
    GLES20.glUniform1f(uEmissive, 0f)
    GLES20.glUniform1f(uAlpha, 1f)

    GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    GLES20.glEnable(GLES20.GL_CULL_FACE)
    GLES20.glCullFace(GLES20.GL_BACK)

    hero.drawLit(
      baseMatrix = startupHeroMat,
      uModel = uModel,
      uBaseColor = uBaseColor,
      uMaterialType = uMaterialType,
      uEmissive = uEmissive,
      uMetallic = uMetallic,
      uRoughness = uRoughness,
      uAlpha = uAlpha,
      uUseBaseTex = uUseBaseTex,
      uBaseTex = uBaseTex,
    )

    // Layer dual electric cyan (left) & hot magenta (right) Fresnel rim lighting
    val rimIntensity = if (isBurst) 1.05f + 0.55f * sin(burstP * kotlin.math.PI.toFloat()) else 0.96f
    arena.drawDualRimOverlay(
      hero = hero,
      heroBaseMat = startupHeroMat,
      camPos = startupCamPos,
      intensity = rimIntensity,
    )

    System.arraycopy(prevVp, 0, viewProjMat, 0, 16)
  }

  private fun ensureLobbyHangarResources(): Boolean {
    if (!lobbyHangarLoadAttempted) {
      lobbyHangarLoadAttempted = true
      val res = appContext?.resources ?: return false
      try {
        val opts = android.graphics.BitmapFactory.Options().apply { inScaled = false }
        val bmp = BitmapFactory.decodeResource(res, R.drawable.bg_lobby_hangar, opts)
        if (bmp != null) {
          if (bmp.width > 0 && bmp.height > 0) {
            lobbyHangarImgAspect = bmp.width.toFloat() / bmp.height.toFloat()
          }
          val tex = IntArray(1)
          GLES20.glGenTextures(1, tex, 0)
          val texId = tex[0]
          if (texId != 0) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            android.opengl.GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
            lobbyHangarTexId = texId
          }
          if (!bmp.isRecycled) bmp.recycle()
        }
      } catch (t: Throwable) {
        Log.e("ViceGL", "Failed to load lobby hangar backdrop", t)
      }
      if (lobbyHangarTexId != 0) {
        val vs =
          """
          attribute vec2 aPos;
          attribute vec2 aUv;
          varying vec2 vUv;
          void main() {
            vUv = aUv;
            gl_Position = vec4(aPos, 0.999, 1.0);
          }
          """.trimIndent()
        val fs =
          """
          precision mediump float;
          varying vec2 vUv;
          uniform sampler2D uTex;
          void main() {
            gl_FragColor = texture2D(uTex, vUv);
          }
          """.trimIndent()
        val prog = ShaderProgram(vs, fs)
        if (prog.programId != 0) {
          lobbyBgShader = prog
          lobbyBgVerts =
            ByteBuffer.allocateDirect(16 * 4)
              .order(ByteOrder.nativeOrder())
              .asFloatBuffer()
        } else {
          Log.e("ViceGL", "Failed to compile lobby hangar shader")
        }
      }
    }
    return lobbyHangarTexId != 0 && lobbyBgShader != null && lobbyBgVerts != null
  }

  private fun drawHangarLobbyFrame() {
    val bgShader = lobbyBgShader ?: return
    val bgVerts = lobbyBgVerts ?: return

    GLES20.glClearColor(0.05f, 0.08f, 0.11f, 1f)
    GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

    // 1. Center-crop hangar backdrop locked to the glowing circular turntable (x=0.49, y=0.79)
    val viewAspect = (viewWidth.toFloat() / viewHeight.coerceAtLeast(1).toFloat()).coerceIn(0.25f, 4.0f)
    val u0: Float
    val u1: Float
    val v0: Float
    val v1: Float
    if (viewAspect > lobbyHangarImgAspect) {
      val vSpan = (lobbyHangarImgAspect / viewAspect).coerceIn(0.2f, 1f)
      u0 = 0f
      u1 = 1f
      v0 = ((1f - vSpan) * 0.79f).coerceIn(0f, 1f - vSpan)
      v1 = v0 + vSpan
    } else {
      val uSpan = (viewAspect / lobbyHangarImgAspect).coerceIn(0.2f, 1f)
      v0 = 0f
      v1 = 1f
      u0 = ((1f - uSpan) * 0.49f).coerceIn(0f, 1f - uSpan)
      u1 = u0 + uSpan
    }
    // GLUtils uploads image row 0 (top) to v=0, so NDC y=+1 maps to v0 and y=-1 maps to v1
    val q = lobbyBgQuadData
    q[0] = -1f; q[1] = -1f; q[2] = u0; q[3] = v1
    q[4] =  1f; q[5] = -1f; q[6] = u1; q[7] = v1
    q[8] = -1f; q[9] =  1f; q[10] = u0; q[11] = v0
    q[12] =  1f; q[13] =  1f; q[14] = u1; q[15] = v0
    bgVerts.position(0)
    bgVerts.put(q)
    bgVerts.position(0)

    GLES20.glDisable(GLES20.GL_DEPTH_TEST)
    GLES20.glDisable(GLES20.GL_CULL_FACE)
    GLES20.glDisable(GLES20.GL_BLEND)
    GLES20.glDepthMask(false)

    bgShader.use()
    GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, lobbyHangarTexId)
    val uTexLoc = bgShader.loc("uTex")
    if (uTexLoc >= 0) GLES20.glUniform1i(uTexLoc, 0)

    bgVerts.position(0)
    GLES20.glEnableVertexAttribArray(0)
    GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 16, bgVerts)
    bgVerts.position(2)
    GLES20.glEnableVertexAttribArray(2)
    GLES20.glVertexAttribPointer(2, 2, GLES20.GL_FLOAT, false, 16, bgVerts)
    GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
    GLES20.glDisableVertexAttribArray(0)
    GLES20.glDisableVertexAttribArray(2)
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)

    // 2. Restore 3D depth/culling state for the live lobby characters
    GLES20.glDepthMask(true)
    GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
    GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    GLES20.glEnable(GLES20.GL_CULL_FACE)
    GLES20.glCullFace(GLES20.GL_BACK)

    // Cool overhead hangar skylight lighting balanced with soft cyan/slate fill
    sunDir[0] = 0.32f; sunDir[1] = 0.72f; sunDir[2] = 0.62f
    sunColor[0] = 0.90f; sunColor[1] = 0.96f; sunColor[2] = 1.00f
    skyZenith[0] = 0.20f; skyZenith[1] = 0.30f; skyZenith[2] = 0.40f
    skyHorizon[0] = 0.36f; skyHorizon[1] = 0.40f; skyHorizon[2] = 0.46f
    nightFactor = 0.14f

    worldShader.use()
    bindCommonWorldUniforms()
    val uModel = worldShader.loc("uModel")
    val uBaseColor = worldShader.loc("uBaseColor")
    val uMaterialType = worldShader.loc("uMaterialType")
    val uEmissive = worldShader.loc("uEmissive")
    val uMetallic = worldShader.loc("uMetallic")
    val uRoughness = worldShader.loc("uRoughness")
    val uAlpha = worldShader.loc("uAlpha")
    val uWind = worldShader.loc("uWind")
    val uUseBaseTex = worldShader.loc("uUseBaseTex")
    val uBaseTex = worldShader.loc("uBaseTex")
    val uHasShadowMap = worldShader.loc("uHasShadowMap")
    val uHeadlightOn = worldShader.loc("uHeadlightOn")

    GLES20.glUniform1f(uWind, 0f)
    GLES20.glUniform1f(uHasShadowMap, 0f)
    GLES20.glUniform1f(uHeadlightOn, 0f)
    GLES20.glUniform1f(uUseBaseTex, 0f)
    GLES20.glUniform1f(uEmissive, 0f)

    // 3. Soft translucent contact shadows grounding the hero & squadmates on the circular turntable
    val armoryCharacterActive = sim.isGunShopOpen && sim.armoryPreviewMode != ArmoryPreviewMode.GUN_ONLY
    val lobbySquad = if (armoryCharacterActive) emptyList() else sim.lobbySquadSnapshot()
    val lobbyOffsets = arrayOf(-1.18f to -0.55f, 1.18f to -0.55f, 1.98f to -0.92f)
    val lobbyYaws = floatArrayOf(0.32f, -0.26f, -0.38f)

    GLES20.glEnable(GLES20.GL_BLEND)
    GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
    GLES20.glDepthMask(false)
    GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
    GLES20.glUniform1f(uMetallic, 0f)
    GLES20.glUniform1f(uRoughness, 1f)
    GLES20.glUniform3f(uBaseColor, 0.01f, 0.02f, 0.03f)

    GLES20.glUniform1f(uAlpha, 0.28f)
    setBoxModel(sim.playerX, sim.playerY + 0.004f, sim.playerZ, 0.96f, 0.004f, 0.86f, 0f)
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
    cylinderMesh.draw()
    GLES20.glUniform1f(uAlpha, 0.24f)
    setBoxModel(sim.playerX, sim.playerY + 0.005f, sim.playerZ, 0.56f, 0.004f, 0.50f, 0f)
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
    cylinderMesh.draw()

    for ((idx, _) in lobbySquad.take(3).withIndex()) {
      val (ox, oz) = lobbyOffsets[idx]
      val mx = sim.playerX + ox
      val mz = sim.playerZ + oz
      val my = sim.computeGroundHeight(mx, mz, 0f)
      GLES20.glUniform1f(uAlpha, 0.26f)
      setBoxModel(mx, my + 0.004f, mz, 0.82f, 0.004f, 0.74f, 0f)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      cylinderMesh.draw()
    }

    GLES20.glDepthMask(true)
    GLES20.glDisable(GLES20.GL_BLEND)
    GLES20.glUniform1f(uAlpha, 1f)

    // 4. Joined Squadmates flanking hero on the circular hangar turntable
    for ((idx, member) in lobbySquad.take(3).withIndex()) {
      val (ox, oz) = lobbyOffsets[idx]
      val mx = sim.playerX + ox
      val mz = sim.playerZ + oz
      val my = sim.computeGroundHeight(mx, mz, 0f)
      val memberApp = GameSimulation.HERO_PRESETS.getOrElse(member.heroIndex) { "MATE" to CartoonPresets.LEAN_BUDDY_BLUE }.second
      val renderedLobbyGlb =
        drawGlbNpc(
          poolKey = "lobby:$idx",
          x = mx,
          y = my,
          z = mz,
          yawRad = lobbyYaws[idx],
          walkCycle = 0f,
          speedNorm = 0f,
          isSprinting = false,
          isSwimming = false,
          fallProgress = 0f,
          worldTimeSec = sim.worldTimeSec + idx * 1.3f,
          appearance = memberApp,
          uModel = uModel,
          uBaseColor = uBaseColor,
          uMaterialType = uMaterialType,
          uEmissive = uEmissive,
          uMetallic = uMetallic,
          uRoughness = uRoughness,
          uAlpha = uAlpha,
          equippedWeapon = member.weapon,
          inLobby = true,
        )
      if (!renderedLobbyGlb) {
        characterRenderer.drawWalkingCharacter(
          x = mx,
          y = my,
          z = mz,
          yawRad = lobbyYaws[idx],
          walkCycle = 0f,
          speedNorm = 0f,
          isSprinting = false,
          isSwimming = false,
          armReachNorm = 0f,
          fallProgress = 0f,
          worldTimeSec = sim.worldTimeSec + idx * 1.3f,
          appearance = memberApp,
          uModel = uModel,
          uBaseColor = uBaseColor,
          uMaterialType = uMaterialType,
          uEmissive = uEmissive,
          uMetallic = uMetallic,
          uRoughness = uRoughness,
          equippedWeapon = member.weapon,
        )
      }
    }

    // 5. Playable Hero standing dead-center on the circular grated turntable
    val heroWeapon =
      if (armoryCharacterActive) {
        sim.armoryPreviewWeapon ?: sim.equippedWeapon
      } else {
        sim.equippedWeapon
      }
    val heroShowsGun = (armoryCharacterActive || sim.showGunInLobby) && heroWeapon != WeaponType.FISTS
    val heroAppearance = currentPlayerAppearance()
    val glbHero = heroGlbModel
    if (glbHero != null) {
      val useCustomClothAppearance =
        sim.equippedCloth != ClothStyle.PRESET_DEFAULT ||
          sim.equippedHair != HairCustomization.PRESET_DEFAULT ||
          sim.equippedPants != PantsStyle.PRESET_DEFAULT ||
          sim.heroPresetIndex != 0
      if (useCustomClothAppearance) {
        glbHero.drawLitWithAppearance(
          baseMatrix = glbPlayerMat,
          appearance = heroAppearance,
          uModel = uModel,
          uBaseColor = uBaseColor,
          uMaterialType = uMaterialType,
          uEmissive = uEmissive,
          uMetallic = uMetallic,
          uRoughness = uRoughness,
          uAlpha = uAlpha,
          uUseBaseTex = uUseBaseTex,
          uBaseTex = uBaseTex,
        )
      } else {
        glbHero.drawLit(
          baseMatrix = glbPlayerMat,
          uModel = uModel,
          uBaseColor = uBaseColor,
          uMaterialType = uMaterialType,
          uEmissive = uEmissive,
          uMetallic = uMetallic,
          uRoughness = uRoughness,
          uAlpha = uAlpha,
          uUseBaseTex = uUseBaseTex,
          uBaseTex = uBaseTex,
        )
      }
      if (heroShowsGun) {
        GlbGpuModel.computeDualHandGunSocket(
          outLocalMatrix = glbGunLocalMat,
          rightHandPos = glbHero.rightHandLocalPos,
          leftHandPos = glbHero.leftHandLocalPos,
          weapon = heroWeapon,
          aimNorm = sim.aimNorm,
          recoilNorm = sim.muzzleFlashNorm,
        )
        Matrix.multiplyMM(glbGunWorldMat, 0, glbPlayerMat, 0, glbGunLocalMat, 0)
        drawEquippedWeapon3d(
          gunMat = glbGunWorldMat,
          weapon = heroWeapon,
          modelAssetPath = heroWeapon.modelAssetPath ?: sim.equippedWeaponModelAssetPath(),
          muzzleFlash = sim.muzzleFlashNorm,
          gunSkin = sim.equippedGunSkin,
          uModel = uModel,
          uBaseColor = uBaseColor,
          uMaterialType = uMaterialType,
          uEmissive = uEmissive,
          uMetallic = uMetallic,
          uRoughness = uRoughness,
        )
      }
    } else {
      characterRenderer.drawWalkingCharacter(
        x = sim.playerX,
        y = sim.playerY,
        z = sim.playerZ,
        yawRad = sim.playerYawRad,
        walkCycle = sim.playerWalkCycle,
        speedNorm = 0f,
        isSprinting = false,
        isSwimming = false,
        armReachNorm = sim.playerArmReachNorm,
        fallProgress = 0f,
        worldTimeSec = sim.worldTimeSec,
        appearance = heroAppearance,
        uModel = uModel,
        uBaseColor = uBaseColor,
        uMaterialType = uMaterialType,
        uEmissive = uEmissive,
        uMetallic = uMetallic,
        uRoughness = uRoughness,
        equippedWeapon = if (heroShowsGun) heroWeapon else WeaponType.FISTS,
        aimNorm = sim.aimNorm,
        muzzleFlash = sim.muzzleFlashNorm,
        vestLevel = sim.playerVestLevel,
        helmetLevel = sim.playerHelmetLevel,
        gunSkin = sim.equippedGunSkin,
      )
    }

    GLES20.glUniform1f(uAlpha, 1f)
    GLES20.glUniform1f(uEmissive, 0f)
    GLES20.glUniform1f(uUseBaseTex, 0f)
  }

  /**
   * Dedicated dark studio showcase rendered directly behind the Armory UI whenever the user taps
   * the Person (full character) or Eye (half-body close-up zoom) icon. Replaces the floating gun
   * image right inside the Armory stage — never showing the lobby hangar background or match map.
   */
  private fun drawArmoryCharacterStageFrame(dtSec: Float) {
    val zoomHalf = sim.armoryPreviewMode == ArmoryPreviewMode.CHARACTER_ZOOM_HALF
    val targetDist = if (zoomHalf) 1.50f else 2.82f
    val targetFov = if (zoomHalf) 40f else 46f
    val targetCamY = if (zoomHalf) 0.915f else 0.526f
    if (!armoryStageInitialized) {
      armoryCamDist = targetDist
      armoryCamFov = targetFov
      armoryCamY = targetCamY
      armoryStageInitialized = true
    } else {
      val blend = (dtSec * 10f).coerceIn(0f, 1f)
      armoryCamDist += (targetDist - armoryCamDist) * blend
      armoryCamFov += (targetFov - armoryCamFov) * blend
      armoryCamY += (targetCamY - armoryCamY) * blend
    }

    val aspect = (viewWidth.toFloat() / viewHeight.coerceAtLeast(1).toFloat()).coerceIn(0.25f, 4.0f)
    val halfH = armoryCamDist * kotlin.math.tan(Math.toRadians((armoryCamFov * 0.5f).toDouble())).toFloat()
    val halfW = halfH * aspect
    // Shift camera left so hero lands at x_screen ≈ 0.59 (exact center of the Armory gun oval)
    val camShiftX = -0.18f * halfW
    val camEyeX = camShiftX
    val camEyeY = armoryCamY
    val camEyeZ = armoryCamDist

    Matrix.perspectiveM(armoryProjMat, 0, armoryCamFov.coerceIn(24f, 70f), aspect, 0.15f, 25f)
    Matrix.setLookAtM(
      armoryViewMat,
      0,
      camEyeX,
      camEyeY,
      camEyeZ,
      camShiftX,
      armoryCamY,
      0f,
      0f,
      1f,
      0f,
    )
    Matrix.multiplyMM(armoryViewProjMat, 0, armoryProjMat, 0, armoryViewMat, 0)

    // Clear strictly to Armory dark navy studio backdrop (#0A0D14)
    GLES20.glClearColor(0.039f, 0.051f, 0.078f, 1f)
    GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
    GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    GLES20.glEnable(GLES20.GL_CULL_FACE)
    GLES20.glCullFace(GLES20.GL_BACK)

    // Studio key & rim lighting matching the cool Armory showcase aesthetic
    sunDir[0] = 0.28f; sunDir[1] = 0.62f; sunDir[2] = 0.73f
    sunColor[0] = 0.94f; sunColor[1] = 0.97f; sunColor[2] = 1.00f
    skyZenith[0] = 0.24f; skyZenith[1] = 0.34f; skyZenith[2] = 0.46f
    skyHorizon[0] = 0.32f; skyHorizon[1] = 0.38f; skyHorizon[2] = 0.48f
    nightFactor = 0.18f

    worldShader.use()
    bindCommonWorldUniforms()
    val uWorldLog = worldShader.loc("uLogDepthBufFC")
    if (uWorldLog >= 0) GLES20.glUniform1f(uWorldLog, 0f)
    GLES20.glUniformMatrix4fv(worldShader.loc("uViewProj"), 1, false, armoryViewProjMat, 0)
    GLES20.glUniform3f(worldShader.loc("uCamPos"), camEyeX, camEyeY, camEyeZ)

    val uModel = worldShader.loc("uModel")
    val uBaseColor = worldShader.loc("uBaseColor")
    val uMaterialType = worldShader.loc("uMaterialType")
    val uEmissive = worldShader.loc("uEmissive")
    val uMetallic = worldShader.loc("uMetallic")
    val uRoughness = worldShader.loc("uRoughness")
    val uAlpha = worldShader.loc("uAlpha")
    val uWind = worldShader.loc("uWind")
    val uUseBaseTex = worldShader.loc("uUseBaseTex")
    val uBaseTex = worldShader.loc("uBaseTex")
    val uHasShadowMap = worldShader.loc("uHasShadowMap")
    val uHeadlightOn = worldShader.loc("uHeadlightOn")

    GLES20.glUniform1f(uWind, 0f)
    GLES20.glUniform1f(uHasShadowMap, 0f)
    GLES20.glUniform1f(uHeadlightOn, 0f)
    GLES20.glUniform1f(uUseBaseTex, 0f)

    // Selected skin aura color (defaults to Armory cyan if unset)
    val auraHex = sim.armoryPreviewAuraHex
    val auraR = ((auraHex shr 16) and 0xFFL).toFloat() / 255f
    val auraG = ((auraHex shr 8) and 0xFFL).toFloat() / 255f
    val auraB = (auraHex and 0xFFL).toFloat() / 255f

    // 1. Soft glowing oval studio backdrop halo behind character + sleek podium ring at feet
    GLES20.glEnable(GLES20.GL_BLEND)
    GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
    GLES20.glDepthMask(false)
    GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
    GLES20.glUniform1f(uMetallic, 0f)
    GLES20.glUniform1f(uRoughness, 1f)

    GLES20.glUniform3f(uBaseColor, auraR * 0.65f, auraG * 0.65f, auraB * 0.65f)
    GLES20.glUniform1f(uEmissive, 0.72f)
    GLES20.glUniform1f(uAlpha, 0.14f)
    setBoxModel(0f, 0.68f, -0.78f, 2.35f, 1.38f, 0.08f, 0f)
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
    sphereMesh.draw()

    GLES20.glUniform3f(uBaseColor, auraR, auraG, auraB)
    GLES20.glUniform1f(uEmissive, 0.90f)
    GLES20.glUniform1f(uAlpha, 0.18f)
    setBoxModel(0f, 0.68f, -0.72f, 1.48f, 0.96f, 0.08f, 0f)
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
    sphereMesh.draw()

    // Sleek studio floor podium disc + glowing accent rim under hero boots
    GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
    GLES20.glUniform1f(uEmissive, 0.15f)
    GLES20.glUniform3f(uBaseColor, 0.07f, 0.09f, 0.14f)
    GLES20.glUniform1f(uAlpha, 0.85f)
    setBoxModel(0f, -0.008f, 0f, 1.25f, 0.012f, 1.25f, 0f)
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
    cylinderMesh.draw()

    GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
    GLES20.glUniform1f(uEmissive, 1.05f)
    GLES20.glUniform3f(uBaseColor, auraR, auraG, auraB)
    GLES20.glUniform1f(uAlpha, 0.34f)
    setBoxModel(0f, -0.002f, 0f, 0.94f, 0.004f, 0.94f, 0f)
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
    cylinderMesh.draw()

    GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
    GLES20.glUniform1f(uEmissive, 0.05f)
    GLES20.glUniform3f(uBaseColor, 0.04f, 0.05f, 0.08f)
    GLES20.glUniform1f(uAlpha, 0.94f)
    setBoxModel(0f, -0.001f, 0f, 0.86f, 0.004f, 0.86f, 0f)
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
    cylinderMesh.draw()

    GLES20.glDepthMask(true)
    GLES20.glDisable(GLES20.GL_BLEND)
    GLES20.glUniform1f(uAlpha, 1f)
    GLES20.glUniform1f(uEmissive, 0f)

    // 2. Hero standing at studio origin (0,0,0) holding the exact selected weapon
    val heroWeapon = sim.armoryPreviewWeapon ?: sim.equippedWeapon
    val showGun = heroWeapon != WeaponType.FISTS
    val heroYaw = sim.armoryPreviewYawOffsetRad
    val heroAppearance = currentPlayerAppearance()
    val glbHero = heroGlbModel
    if (glbHero != null) {
      glbHero.updateAnimation(
        walkCycle = 0f,
        speedNorm = 0f,
        isSprinting = false,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = sim.worldTimeSec,
        dtSec = dtSec,
        sitProgress = 0f,
        proneProgress = 0f,
        equippedWeapon = heroWeapon,
        aimNorm = 0f,
        aimPitchDeg = 0f,
        muzzleFlash = 0f,
        inLobby = true,
      )
      GlbGpuModel.computePlayerTransform(
        outMatrix = armoryHeroMat,
        x = 0f,
        y = 0f,
        z = 0f,
        yawRad = heroYaw,
        fallProgress = 0f,
        sitProgress = 0f,
        proneProgress = 0f,
        hasSkeletalRig = glbHero.stats.rig.hasLocomotionRig,
        walkCycle = 0f,
        speedNorm = 0f,
        isSprinting = false,
        isGrounded = true,
        hasFbxDirectRun = glbHero.hasRunningFbxClip || glbHero.hasIdleFbxClip || glbHero.hasRifleIdleFbxClip,
      )
      val useCustomClothAppearance =
        sim.equippedCloth != ClothStyle.PRESET_DEFAULT ||
          sim.equippedHair != HairCustomization.PRESET_DEFAULT ||
          sim.equippedPants != PantsStyle.PRESET_DEFAULT ||
          sim.heroPresetIndex != 0
      if (useCustomClothAppearance) {
        glbHero.drawLitWithAppearance(
          baseMatrix = armoryHeroMat,
          appearance = heroAppearance,
          uModel = uModel,
          uBaseColor = uBaseColor,
          uMaterialType = uMaterialType,
          uEmissive = uEmissive,
          uMetallic = uMetallic,
          uRoughness = uRoughness,
          uAlpha = uAlpha,
          uUseBaseTex = uUseBaseTex,
          uBaseTex = uBaseTex,
        )
      } else {
        glbHero.drawLit(
          baseMatrix = armoryHeroMat,
          uModel = uModel,
          uBaseColor = uBaseColor,
          uMaterialType = uMaterialType,
          uEmissive = uEmissive,
          uMetallic = uMetallic,
          uRoughness = uRoughness,
          uAlpha = uAlpha,
          uUseBaseTex = uUseBaseTex,
          uBaseTex = uBaseTex,
        )
      }
      if (showGun) {
        GlbGpuModel.computeDualHandGunSocket(
          outLocalMatrix = glbGunLocalMat,
          rightHandPos = glbHero.rightHandLocalPos,
          leftHandPos = glbHero.leftHandLocalPos,
          weapon = heroWeapon,
          aimNorm = 0f,
          recoilNorm = 0f,
        )
        Matrix.multiplyMM(glbGunWorldMat, 0, armoryHeroMat, 0, glbGunLocalMat, 0)
        drawEquippedWeapon3d(
          gunMat = glbGunWorldMat,
          weapon = heroWeapon,
          modelAssetPath = heroWeapon.modelAssetPath ?: sim.equippedWeaponModelAssetPath(),
          muzzleFlash = 0f,
          gunSkin = sim.equippedGunSkin,
          uModel = uModel,
          uBaseColor = uBaseColor,
          uMaterialType = uMaterialType,
          uEmissive = uEmissive,
          uMetallic = uMetallic,
          uRoughness = uRoughness,
        )
      }
    } else {
      characterRenderer.drawWalkingCharacter(
        x = 0f,
        y = 0f,
        z = 0f,
        yawRad = heroYaw,
        walkCycle = 0f,
        speedNorm = 0f,
        isSprinting = false,
        isSwimming = false,
        armReachNorm = 0f,
        fallProgress = 0f,
        worldTimeSec = sim.worldTimeSec,
        appearance = heroAppearance,
        uModel = uModel,
        uBaseColor = uBaseColor,
        uMaterialType = uMaterialType,
        uEmissive = uEmissive,
        uMetallic = uMetallic,
        uRoughness = uRoughness,
        equippedWeapon = if (showGun) heroWeapon else WeaponType.FISTS,
        aimNorm = 0f,
        muzzleFlash = 0f,
        vestLevel = sim.playerVestLevel,
        helmetLevel = sim.playerHelmetLevel,
        gunSkin = sim.equippedGunSkin,
      )
    }

    GLES20.glUniform1f(uAlpha, 1f)
    GLES20.glUniform1f(uEmissive, 0f)
    GLES20.glUniform1f(uUseBaseTex, 0f)
  }

  private fun drawVehicleIndianFlagHoodDecal(
    base: FloatArray,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
  ) {
    if (carIndianFlagHoodTexId == 0) return
    val uUseBaseTex = worldShader.loc("uUseBaseTex")
    val uBaseTex = worldShader.loc("uBaseTex")
    if (uUseBaseTex < 0 || uBaseTex < 0) return

    GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, carIndianFlagHoodTexId)
    GLES20.glUniform1i(uBaseTex, 1)
    GLES20.glUniform1f(uUseBaseTex, 1f)
    GLES20.glUniform3f(uBaseColor, 1f, 1f, 1f)
    GLES20.glUniform1i(uMaterialType, MaterialSurface.CAR_PAINT.id)
    GLES20.glUniform1f(uEmissive, 0.08f)
    GLES20.glUniform1f(uMetallic, 0.12f)
    GLES20.glUniform1f(uRoughness, 0.25f)

    // Hood Indian National Flag wrap
    drawChildBox(base, 0f, 0.892f, 1.32f, 0.82f, 0.022f, 0.54f, uModel)
    boxMesh.draw()

    GLES20.glUniform1f(uEmissive, 0f)
    GLES20.glUniform1f(uUseBaseTex, 0f)
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
    GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
  }

  private fun drawVehicleIndianFlagPennant(
    car: VehicleRuntimeState,
    base: FloatArray,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
  ) {
    if (carIndianFlagSideTexId == 0) return
    val uUseBaseTex = worldShader.loc("uUseBaseTex")
    val uBaseTex = worldShader.loc("uBaseTex")
    if (uUseBaseTex < 0 || uBaseTex < 0) return

    // Sleek rear-deck chrome flagpole + waving Indian Flag (clearly visible behind car while driving)
    val flagBaseY = 1.10f
    val mastX = -0.66f
    val mastZ = -1.78f
    val flutterYaw = sin(sim.worldTimeSec * 9f + abs(car.forwardSpeed) * 0.6f) * (6f + abs(car.forwardSpeed).coerceIn(0f, 18f) * 0.8f)

    GLES20.glUniform1f(uUseBaseTex, 0f)
    GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
    GLES20.glUniform1f(uEmissive, 0f)
    GLES20.glUniform1f(uMetallic, 0.85f)
    GLES20.glUniform1f(uRoughness, 0.18f)
    GLES20.glUniform3f(uBaseColor, 0.86f, 0.88f, 0.92f)
    drawChildBox(base, mastX, flagBaseY + 0.24f, mastZ, 0.025f, 0.48f, 0.025f, uModel)
    boxMesh.draw()

    GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, carIndianFlagSideTexId)
    GLES20.glUniform1i(uBaseTex, 1)
    GLES20.glUniform1f(uUseBaseTex, 1f)
    GLES20.glUniform3f(uBaseColor, 1f, 1f, 1f)
    GLES20.glUniform1i(uMaterialType, MaterialSurface.CLOTH.id)
    GLES20.glUniform1f(uEmissive, 0.10f)
    GLES20.glUniform1f(uMetallic, 0.04f)
    GLES20.glUniform1f(uRoughness, 0.60f)

    Matrix.setIdentityM(tmpMat, 0)
    Matrix.translateM(tmpMat, 0, mastX, flagBaseY + 0.37f, mastZ)
    Matrix.rotateM(tmpMat, 0, flutterYaw, 0f, 1f, 0f)
    Matrix.translateM(tmpMat, 0, 0f, 0f, -0.18f)
    Matrix.scaleM(tmpMat, 0, 0.018f, 0.24f, 0.36f)
    Matrix.multiplyMM(modelMat, 0, base, 0, tmpMat, 0)
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
    boxMesh.draw()

    GLES20.glUniform1f(uEmissive, 0f)
    GLES20.glUniform1f(uUseBaseTex, 0f)
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
    GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
  }

  private fun drawSpeedboat(
    boat: BoatRuntimeState,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
  ) {
    val yawDeg = Math.toDegrees(boat.yawRad.toDouble()).toFloat()
    val pitchDeg = Math.toDegrees(boat.pitchRad.toDouble()).toFloat()
    val rollDeg = Math.toDegrees(boat.rollRad.toDouble()).toFloat()

    val base = scratchBoatBaseMat
    Matrix.setIdentityM(base, 0)
    Matrix.translateM(base, 0, boat.x, TerrainHeightfield.WATER_SURFACE_Y + 0.08f + boat.bobY, boat.z)
    Matrix.rotateM(base, 0, yawDeg, 0f, 1f, 0f)
    Matrix.rotateM(base, 0, pitchDeg, 1f, 0f, 0f)
    Matrix.rotateM(base, 0, rollDeg, 0f, 0f, 1f)

    // V-hull fiberglass shell
    GLES20.glDisable(GLES20.GL_CULL_FACE)
    GLES20.glUniformMatrix4fv(uModel, 1, false, base, 0)
    GLES20.glUniform3fv(uBaseColor, 1, boat.hullColor, 0)
    GLES20.glUniform1i(uMaterialType, MaterialSurface.CAR_PAINT.id)
    GLES20.glUniform1f(uEmissive, 0f)
    GLES20.glUniform1f(uMetallic, 0.65f)
    GLES20.glUniform1f(uRoughness, 0.18f)
    boatHullMesh.draw()
    GLES20.glEnable(GLES20.GL_CULL_FACE)

    // Boat Cockpit Deck & Racing Accent Trim
    GLES20.glUniform3fv(uBaseColor, 1, boatDeckColor, 0)
    GLES20.glUniform1i(uMaterialType, MaterialSurface.WOOD.id)
    drawChildBox(base, 0f, 0.36f, -0.8f, 1.66f, 0.14f, 2.9f, uModel)
    boxMesh.draw()

    GLES20.glUniform3fv(uBaseColor, 1, boat.accentColor, 0)
    GLES20.glUniform1i(uMaterialType, MaterialSurface.CAR_PAINT.id)
    drawChildBox(base, 0f, 0.74f, 0.35f, 1.54f, 0.18f, 0.45f, uModel) // Helm console
    boxMesh.draw()
    drawChildBox(base, 0f, 0.88f, 1.45f, 0.56f, 0.06f, 1.85f, uModel) // Bow stripe
    boxMesh.draw()

    // Captain's Seat & Helm Wheel
    GLES20.glUniform3fv(uBaseColor, 1, floatArrayOf(0.92f, 0.90f, 0.88f), 0)
    drawChildBox(base, 0f, 0.52f, -0.45f, 0.68f, 0.20f, 0.56f, uModel)
    boxMesh.draw()
    drawChildBox(base, 0f, 0.86f, -0.72f, 0.64f, 0.54f, 0.14f, uModel)
    boxMesh.draw()

    GLES20.glUniform3fv(uBaseColor, 1, floatArrayOf(0.14f, 0.14f, 0.18f), 0)
    Matrix.setIdentityM(tmpMat, 0)
    Matrix.translateM(tmpMat, 0, 0f, 0.96f, 0.08f)
    Matrix.rotateM(tmpMat, 0, -35f, 1f, 0f, 0f)
    Matrix.scaleM(tmpMat, 0, 0.36f, 0.06f, 0.36f)
    Matrix.multiplyMM(modelMat, 0, base, 0, tmpMat, 0)
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
    cylinderMesh.draw()

    // Twin Outboard Motors at Stern
    for (mx in listOf(-0.34f, 0.34f)) {
      drawChildBox(base, mx, 0.56f, -2.56f, 0.34f, 0.68f, 0.44f, uModel)
      boxMesh.draw()
    }

    // Glowing Bow & Accent Neon Lights
    GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
    GLES20.glUniform1f(uEmissive, 0.85f)
    GLES20.glUniform3fv(uBaseColor, 1, boat.accentColor, 0)
    drawChildBox(base, 0f, 0.80f, 2.45f, 0.24f, 0.14f, 0.28f, uModel)
    boxMesh.draw()

    // Water Wake Foam Trail behind moving boats!
    if (boat.wakeIntensity > 0.1f) {
      GLES20.glUniform1f(uEmissive, 0.45f)
      GLES20.glUniform3fv(uBaseColor, 1, floatArrayOf(0.86f, 0.96f, 1.0f), 0)
      val wakeLen = 2.5f + boat.wakeIntensity * 6.5f
      drawChildBox(base, -0.65f, 0.02f, -2.6f - wakeLen * 0.5f, 0.48f, 0.04f, wakeLen, uModel)
      boxMesh.draw()
      drawChildBox(base, 0.65f, 0.02f, -2.6f - wakeLen * 0.5f, 0.48f, 0.04f, wakeLen, uModel)
      boxMesh.draw()
    }

    // Visible Seated Captain (Player or AI) + Companion passenger!
    val isPlayerCaptain = (sim.activeBoat?.id == boat.id)
    if (isPlayerCaptain || boat.isAiCruise) {
      val captainAppearance = if (isPlayerCaptain) currentPlayerAppearance() else boat.appearance
      characterRenderer.drawSeatedDriver(
        parent = base,
        seatX = 0f,
        seatY = 0.56f,
        seatZ = -0.44f,
        worldTimeSec = sim.worldTimeSec,
        appearance = captainAppearance,
        uModel = uModel,
        uBaseColor = uBaseColor,
        uMaterialType = uMaterialType,
        uEmissive = uEmissive,
        uMetallic = uMetallic,
        uRoughness = uRoughness,
      )
      if (isPlayerCaptain) {
        val companion =
          sim.pedestrians.firstOrNull {
            it.isFriend && it.reactionState != NpcReactionState.KNOCKED_DOWN
          }
        if (companion != null) {
          characterRenderer.drawSeatedDriver(
            parent = base,
            seatX = 0.44f,
            seatY = 0.56f,
            seatZ = -0.50f,
            worldTimeSec = sim.worldTimeSec,
            appearance = companion.appearance,
            uModel = uModel,
            uBaseColor = uBaseColor,
            uMaterialType = uMaterialType,
            uEmissive = uEmissive,
            uMetallic = uMetallic,
            uRoughness = uRoughness,
          )
        }
      }
    }
  }

  private fun drawWater() {
    if (waterShader.programId == 0) return
    GLES20.glEnable(GLES20.GL_BLEND)
    GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

    waterShader.use()
    val uWaterLog = waterShader.loc("uLogDepthBufFC")
    if (uWaterLog >= 0) {
      GLES20.glUniform1f(uWaterLog, if (waterLogDepthActive) logDepthBufFC else 0f)
    }
    val uWaterMapId = waterShader.loc("uMapId")
    if (uWaterMapId >= 0) {
      GLES20.glUniform1f(uWaterMapId, if (sim.activeMapId == GameMapId.INDIA) 1f else 0f)
    }
    GLES20.glUniformMatrix4fv(waterShader.loc("uViewProj"), 1, false, viewProjMat, 0)
    GLES20.glUniform1f(waterShader.loc("uTime"), sim.worldTimeSec)
    GLES20.glUniform3f(waterShader.loc("uCamPos"), sim.camPos.x, sim.camPos.y, sim.camPos.z)
    val uWaterPlayerPos = waterShader.loc("uPlayerPos")
    if (uWaterPlayerPos >= 0) {
      GLES20.glUniform3f(uWaterPlayerPos, sim.playerX, sim.playerY, sim.playerZ)
    }
    val uWaterCloseFog = waterShader.loc("uCloseFogActive")
    if (uWaterCloseFog >= 0) {
      GLES20.glUniform1f(uWaterCloseFog, if (sim.camPos.y < 60f) 1f else 0f)
    }
    GLES20.glUniform3fv(waterShader.loc("uSunDir"), 1, sunDir, 0)
    GLES20.glUniform3fv(waterShader.loc("uSunColor"), 1, sunColor, 0)
    GLES20.glUniform3fv(waterShader.loc("uSkyZenith"), 1, skyZenith, 0)
    GLES20.glUniform3fv(waterShader.loc("uSkyHorizon"), 1, skyHorizon, 0)
    val uWaterSunset = waterShader.loc("uSunsetFactor")
    if (uWaterSunset >= 0) {
      GLES20.glUniform1f(uWaterSunset, sunsetFactor)
    }
    GLES20.glUniform1f(waterShader.loc("uWeatherStorm"), sim.livingWorld.weatherMode.stormFactor)
    GLES20.glUniform1f(waterShader.loc("uLightning"), sim.livingWorld.lightningFlash)

    val ripples = sim.livingWorld.waterRipples
    for (idx in 0..2) {
      val loc = waterShader.loc("uRipple$idx")
      val r = ripples.getOrNull(ripples.size - 1 - idx)
      if (r != null) {
        val progress = (r.ageSec / r.maxAgeSec).coerceIn(0f, 1f)
        val radius = 0.6f + progress * r.maxRadius
        val fade = (1f - progress) * r.intensity
        GLES20.glUniform4f(loc, r.x, r.z, radius, fade)
      } else {
        GLES20.glUniform4f(loc, 0f, 0f, 0f, 0f)
      }
    }

    Matrix.setIdentityM(modelMat, 0)
    Matrix.translateM(modelMat, 0, 0f, TerrainHeightfield.WATER_SURFACE_Y, 0f)
    GLES20.glUniformMatrix4fv(waterShader.loc("uModel"), 1, false, modelMat, 0)
    GLES20.glUniform3f(waterShader.loc("uWaterTint"), 0.04f, 0.28f, 0.42f)
    GLES20.glUniform1f(waterShader.loc("uWaveAmp"), if (sim.camPos.y >= 40f) 0.14f else 0.75f)
    GLES20.glUniform1f(waterShader.loc("uIsOcean"), 1.0f)
    waterOceanMesh.draw()

    GLES20.glUniform1f(waterShader.loc("uWaveAmp"), 0.0f)
    GLES20.glUniform1f(waterShader.loc("uIsOcean"), 0.0f)
    for (box in sim.world.staticBoxes) {
      if (box.surface != MaterialSurface.WATER) continue
      setBoxModel(box.cx, box.cy + 0.04f, box.cz, box.sx, box.sy, box.sz, box.yawDeg)
      GLES20.glUniformMatrix4fv(waterShader.loc("uModel"), 1, false, modelMat, 0)
      GLES20.glUniform3fv(waterShader.loc("uWaterTint"), 1, box.color, 0)
      boxMesh.draw()
    }

    GLES20.glDisable(GLES20.GL_BLEND)
  }

  private fun drawGlassWindowsAndWindshields() {
    GLES20.glEnable(GLES20.GL_BLEND)
    GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
    GLES20.glDepthMask(false)

    worldShader.use()
    bindCommonWorldUniforms()
    val uModel = worldShader.loc("uModel")
    val uBaseColor = worldShader.loc("uBaseColor")
    val uMaterialType = worldShader.loc("uMaterialType")
    val uEmissive = worldShader.loc("uEmissive")
    val uMetallic = worldShader.loc("uMetallic")
    val uRoughness = worldShader.loc("uRoughness")
    val uAlpha = worldShader.loc("uAlpha")
    val uWind = worldShader.loc("uWind")

    GLES20.glUniform1f(uWind, 0f)
    GLES20.glUniform1i(uMaterialType, MaterialSurface.GLASS.id)
    GLES20.glUniform1f(uEmissive, 0f)
    GLES20.glUniform1f(uMetallic, 0.85f)
    GLES20.glUniform1f(uRoughness, 0.06f)
    GLES20.glUniform1f(uAlpha, 0.34f)

    // House glass windows (Frustum + Adaptive Distance Culled)
    val glassMaxDistSq = (155f * adaptiveLodScale) * (155f * adaptiveLodScale)
    for (g in sim.world.glassBoxes) {
      if (distSqToCam(g.cx, g.cz) > glassMaxDistSq) continue
      val boundR = maxOf(g.sx, maxOf(g.sy, g.sz)) * 0.72f + 1.0f
      if (!isSphereInFrustum(g.cx, g.cy, g.cz, boundR)) continue
      setBoxModel(g.cx, g.cy, g.cz, g.sx, g.sy, g.sz, g.yawDeg)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      GLES20.glUniform3fv(uBaseColor, 1, g.color, 0)
      boxMesh.draw()
    }

    // Streamed Modular House glass windows (batched 1 VBO per house; no colliders; alpha 0.35)
    val mhGlassMaxDistSq = if (sim.camPos.y >= 60f) glassMaxDistSq else 110f * 110f
    GLES20.glUniform1f(uAlpha, 0.35f)
    Matrix.setIdentityM(modelMat, 0)
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
    for (mh in sim.activeModularHouses) {
      val pdx = mh.centerX - sim.playerX
      val pdz = mh.centerZ - sim.playerZ
      if (pdx * pdx + pdz * pdz > mhGlassMaxDistSq) continue
      val boundR = maxOf(mh.width, maxOf(mh.height, mh.depth)) * 0.78f + 2.5f
      if (!isSphereInFrustum(mh.centerX, mh.baseY + mh.height * 0.5f, mh.centerZ, boundR)) continue
      val batch = modularHouseBatches.getOrPut(mh.instanceId) { ModularHouseGpuBatch.build(mh) }
      val gMesh = batch.glassMesh ?: continue
      GLES20.glUniform3fv(uBaseColor, 1, batch.glassColor, 0)
      gMesh.draw()
    }
    GLES20.glUniform1f(uAlpha, 0.34f)

    // Translucent angled car windshields (Frustum + Distance Culled)
    GLES20.glUniform3fv(uBaseColor, 1, windshieldTintColor, 0)
    val carGlassMaxDistSq = (145f * adaptiveLodScale) * (145f * adaptiveLodScale)
    for (car in sim.vehicles) {
      // Never draw the flat legacy blue box windshield inside cockpit/cabin views or on GLB cars that already have real glass
      val isDrivingThis = sim.activeVehicle?.id == car.id
      if (isDrivingThis && sim.vehicleCameraMode != VehicleCameraMode.EXTERIOR) continue
      if (resolveVehicleGlbModel(car.modelAssetPath) != null) continue
      if (!isDrivingThis) {
        if (distSqToCam(car.x, car.z) > carGlassMaxDistSq) continue
        if (!isSphereInFrustum(car.x, car.y + 1.0f, car.z, 3.2f)) continue
      }
      val yawDeg = Math.toDegrees(car.yawRad.toDouble()).toFloat()
      val pitchDeg = Math.toDegrees(car.pitchRad.toDouble()).toFloat()
      val rollDeg = Math.toDegrees(car.rollRad.toDouble()).toFloat()
      Matrix.setIdentityM(tmpMat, 0)
      Matrix.translateM(tmpMat, 0, car.x, car.y + 0.04f, car.z)
      Matrix.rotateM(tmpMat, 0, yawDeg, 0f, 1f, 0f)
      Matrix.rotateM(tmpMat, 0, pitchDeg, 1f, 0f, 0f)
      Matrix.rotateM(tmpMat, 0, rollDeg, 0f, 0f, 1f)
      Matrix.translateM(tmpMat, 0, 0f, 1.18f, 0.54f)
      Matrix.rotateM(tmpMat, 0, -34f, 1f, 0f, 0f)
      Matrix.scaleM(tmpMat, 0, 1.44f, 0.56f, 0.05f)
      GLES20.glUniformMatrix4fv(uModel, 1, false, tmpMat, 0)
      boxMesh.draw()
    }

    // Museum, Grav Labs & Intellect Center geodesic domes (Frustum Culled)
    for (dome in sim.world.domes) {
      val boundR = maxOf(dome.radiusX, maxOf(dome.height, dome.radiusZ)) * 1.2f + 2.0f
      if (!isSphereInFrustum(dome.cx, dome.cy, dome.cz, boundR)) continue
      GLES20.glUniform1i(uMaterialType, dome.surface.id)
      GLES20.glUniform1f(uEmissive, 0.14f)
      GLES20.glUniform1f(uMetallic, dome.metallic)
      GLES20.glUniform1f(uRoughness, dome.roughness)
      GLES20.glUniform1f(uAlpha, dome.alpha)
      GLES20.glUniform3fv(uBaseColor, 1, dome.color, 0)
      setBoxModel(dome.cx, dome.cy, dome.cz, dome.radiusX * 2f, dome.height, dome.radiusZ * 2f, 0f)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      domeMesh.draw()
    }

    // Factory .GLB translucent glass panes (Frustum + Distance Culled)
    val uUseBaseTexGlass = worldShader.loc("uUseBaseTex")
    val uBaseTexGlass = worldShader.loc("uBaseTex")
    for (b in sim.world.glbBuildings) {
      if (b.id in sim.replacedGlbHouseIds) continue
      val buildingModel = resolveBuildingGlbModel(b.assetPath) ?: continue
      if (!buildingModel.hasTranslucentParts) continue
      val dSq = distSqToCam(b.x, b.z)
      val maxDrawDist = kotlin.math.max(210f, b.targetMaxHorizontalMeters + 260f)
      if (dSq > maxDrawDist * maxDrawDist) continue
      val frustumR = kotlin.math.max(26f, b.targetMaxHorizontalMeters * 0.76f)
      if (dSq > frustumR * frustumR && !isSphereInFrustum(b.x, b.y + 18f, b.z, frustumR)) continue
      Matrix.setIdentityM(modelMat, 0)
      Matrix.translateM(modelMat, 0, b.x, b.y, b.z)
      Matrix.rotateM(modelMat, 0, b.yawDeg, 0f, 1f, 0f)
      buildingModel.drawTranslucent(
        modelMatrix = modelMat,
        uModel = uModel,
        uBaseColor = uBaseColor,
        uMaterialType = uMaterialType,
        uEmissive = uEmissive,
        uMetallic = uMetallic,
        uRoughness = uRoughness,
        uAlpha = uAlpha,
        uUseBaseTex = uUseBaseTexGlass,
        uBaseTex = uBaseTexGlass,
      )
    }

    // Translucent boat windshields (Frustum + Distance Culled)
    for (boat in sim.boats) {
      if (sim.activeBoat?.id != boat.id) {
        if (distSqToCam(boat.x, boat.z) > carGlassMaxDistSq) continue
        if (!isSphereInFrustum(boat.x, 0.6f, boat.z, 4.0f)) continue
      }
      val yawDeg = Math.toDegrees(boat.yawRad.toDouble()).toFloat()
      Matrix.setIdentityM(tmpMat, 0)
      Matrix.translateM(tmpMat, 0, boat.x, TerrainHeightfield.WATER_SURFACE_Y + 0.08f + boat.bobY, boat.z)
      Matrix.rotateM(tmpMat, 0, yawDeg, 0f, 1f, 0f)
      Matrix.translateM(tmpMat, 0, 0f, 0.96f, 0.42f)
      Matrix.rotateM(tmpMat, 0, -40f, 1f, 0f, 0f)
      Matrix.scaleM(tmpMat, 0, 1.48f, 0.42f, 0.05f)
      GLES20.glUniformMatrix4fv(uModel, 1, false, tmpMat, 0)
      boxMesh.draw()
    }

    // Translucent Free Fire-style Gloo Wall tactical shields
    glooSnapshotScratch.clear()
    synchronized(sim) { glooSnapshotScratch.addAll(sim.glooWalls) }
    for (gw in glooSnapshotScratch) {
      if (!isSphereInFrustum(gw.x, gw.y + 1.1f, gw.z, 2.8f)) continue
      val hpRatio = (gw.hp / gw.maxHp.coerceAtLeast(1f)).coerceIn(0.15f, 1f)
      val yawDeg = Math.toDegrees(gw.yawRad.toDouble()).toFloat()
      val baseTint = if (gw.isPlayerOwned) glooPlayerTintColor else glooBotTintColor

      // Main translucent ice-shield panel
      GLES20.glUniform1i(uMaterialType, MaterialSurface.GLASS.id)
      GLES20.glUniform1f(uEmissive, 0.25f + 0.35f * hpRatio)
      GLES20.glUniform1f(uMetallic, 0.45f)
      GLES20.glUniform1f(uRoughness, 0.14f)
      GLES20.glUniform1f(uAlpha, 0.45f + 0.30f * hpRatio)
      GLES20.glUniform3fv(uBaseColor, 1, baseTint, 0)
      setBoxModel(gw.x, gw.y + 1.075f, gw.z, 3.30f, 2.15f, 0.24f, yawDeg)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      boxMesh.draw()

      // Glowing structural top rim & armored center brace
      GLES20.glUniform1f(uEmissive, 0.55f + 0.35f * hpRatio)
      GLES20.glUniform1f(uAlpha, 0.78f)
      GLES20.glUniform3fv(uBaseColor, 1, glooRibTintColor, 0)
      setBoxModel(gw.x, gw.y + 2.12f, gw.z, 3.38f, 0.12f, 0.30f, yawDeg)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      boxMesh.draw()

      setBoxModel(gw.x, gw.y + 1.05f, gw.z, 0.22f, 2.05f, 0.30f, yawDeg)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      boxMesh.draw()
    }

    // Translucent ghost Gloo Wall placement preview when holding Gloo Wall in hand
    val glooPreview = synchronized(sim) { sim.computeGlooWallPreviewPose() }
    if (glooPreview != null) {
      val previewYawDeg = Math.toDegrees(glooPreview.yawRad.toDouble()).toFloat()
      val pulse = 0.5f + 0.5f * kotlin.math.sin(sim.worldTimeSec * 4.8f)
      GLES20.glUniform1i(uMaterialType, MaterialSurface.GLASS.id)
      GLES20.glUniform1f(uEmissive, 0.35f + 0.25f * pulse)
      GLES20.glUniform1f(uMetallic, 0.25f)
      GLES20.glUniform1f(uRoughness, 0.18f)
      GLES20.glUniform1f(uAlpha, 0.24f + 0.06f * pulse)
      GLES20.glUniform3fv(uBaseColor, 1, glooPreviewColorA, 0)
      setBoxModel(glooPreview.x, glooPreview.y + 1.075f, glooPreview.z, 3.30f, 2.15f, 0.24f, previewYawDeg)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      boxMesh.draw()

      // Soft glowing top & base placement outline
      GLES20.glUniform1f(uEmissive, 0.72f)
      GLES20.glUniform1f(uAlpha, 0.52f)
      GLES20.glUniform3fv(uBaseColor, 1, glooPreviewColorB, 0)
      setBoxModel(glooPreview.x, glooPreview.y + 2.12f, glooPreview.z, 3.34f, 0.08f, 0.28f, previewYawDeg)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      boxMesh.draw()
      setBoxModel(glooPreview.x, glooPreview.y + 0.05f, glooPreview.z, 3.36f, 0.08f, 0.32f, previewYawDeg)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      boxMesh.draw()
    }

    // PUBG-style glowing red frag grenade trajectory arc (from held hand position up to 30m max) + landing ring
    val fragPreview =
      synchronized(sim) {
        if (!sim.isHoldingFragGrenade || sim.isSwimming || sim.activeVehicle != null || sim.dropPhase != DropPhase.GROUND || sim.isPlayerEliminated) {
          null
        } else {
          sim.computeFragGrenadeTrajectory(
            originX = if (sim.lastFragHandWorldX.isFinite()) sim.lastFragHandWorldX else null,
            originY = if (sim.lastFragHandWorldY.isFinite()) sim.lastFragHandWorldY else null,
            originZ = if (sim.lastFragHandWorldZ.isFinite()) sim.lastFragHandWorldZ else null,
            requireHolding = true,
          )
        }
      }
    if (fragPreview != null && fragPreview.points.size >= 2) {
      val pulse = 0.5f + 0.5f * kotlin.math.sin(sim.worldTimeSec * 6.5f)
      if (uUseBaseTexGlass >= 0) {
        GLES20.glUniform1f(uUseBaseTexGlass, 0f)
      }
      GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
      GLES20.glUniform1f(uMetallic, 0f)
      GLES20.glUniform1f(uRoughness, 0.16f)

      val pts = fragPreview.points
      // Draw continuous bright red curved line segments starting straight from the grenade in hand
      for (i in 0 until pts.size - 1) {
        val p0 = pts[i]
        val p1 = pts[i + 1]
        val dx = p1.x - p0.x
        val dy = p1.y - p0.y
        val dz = p1.z - p0.z
        val segLen = hypot(hypot(dx, dz), dy)
        if (segLen < 0.02f) continue
        val midX = (p0.x + p1.x) * 0.5f
        val midY = (p0.y + p1.y) * 0.5f
        val midZ = (p0.z + p1.z) * 0.5f
        val yawDeg = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
        val pitchDeg = -Math.toDegrees(asin((dy / segLen).coerceIn(-1f, 1f).toDouble())).toFloat()

        // Outer soft red glow ribbon
        GLES20.glUniform1f(uEmissive, 2.25f + 0.45f * pulse)
        GLES20.glUniform1f(uAlpha, 0.62f)
        GLES20.glUniform3fv(uBaseColor, 1, fragArcRedColor, 0)
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, midX, midY, midZ)
        Matrix.rotateM(modelMat, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMat, 0, pitchDeg, 1f, 0f, 0f)
        Matrix.scaleM(modelMat, 0, 0.09f, 0.055f, segLen * 1.06f)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
        boxMesh.draw()

        // Inner bright red-coral core line
        GLES20.glUniform1f(uEmissive, 2.95f)
        GLES20.glUniform1f(uAlpha, 0.94f)
        GLES20.glUniform3fv(uBaseColor, 1, fragArcCoreColor, 0)
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, midX, midY, midZ)
        Matrix.rotateM(modelMat, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMat, 0, pitchDeg, 1f, 0f, 0f)
        Matrix.scaleM(modelMat, 0, 0.036f, 0.028f, segLen * 1.05f)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
        boxMesh.draw()
      }

      // Origin dot right at the grenade in hand so arc clearly locks onto the hand
      GLES20.glUniform1f(uEmissive, 2.6f)
      GLES20.glUniform1f(uAlpha, 0.92f)
      GLES20.glUniform3fv(uBaseColor, 1, fragArcRedColor, 0)
      setBoxModel(fragPreview.startX, fragPreview.startY, fragPreview.startZ, 0.14f, 0.14f, 0.14f, 0f)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      sphereMesh.draw()

      // PUBG-style red landing target circle + center dot on ground at impact point
      val lx = fragPreview.landX
      val ly = fragPreview.landY + 0.04f
      val lz = fragPreview.landZ
      val ringRadius = 0.72f + 0.08f * pulse
      val ringSegs = 20
      val segChord = (2.0 * kotlin.math.PI * ringRadius / ringSegs).toFloat() * 1.12f
      GLES20.glUniform1f(uEmissive, 2.6f + 0.5f * pulse)
      GLES20.glUniform1f(uAlpha, 0.88f)
      GLES20.glUniform3fv(uBaseColor, 1, fragArcRedColor, 0)
      for (s in 0 until ringSegs) {
        val angRad = (s.toFloat() / ringSegs.toFloat()) * (2f * kotlin.math.PI.toFloat())
        val rx = lx + kotlin.math.sin(angRad) * ringRadius
        val rz = lz + kotlin.math.cos(angRad) * ringRadius
        val tangYawDeg = Math.toDegrees((angRad + kotlin.math.PI * 0.5).toDouble()).toFloat()
        setBoxModel(rx, ly, rz, 0.075f, 0.045f, segChord, tangYawDeg)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
        boxMesh.draw()
      }

      // Inner translucent red danger disc at landing point
      GLES20.glUniform1f(uEmissive, 1.5f)
      GLES20.glUniform1f(uAlpha, 0.24f + 0.08f * pulse)
      setBoxModel(lx, ly - 0.015f, lz, ringRadius * 1.9f, 0.02f, ringRadius * 1.9f, 0f)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      cylinderMesh.draw()

      // Solid bright center landing dot
      GLES20.glUniform1f(uEmissive, 3.0f)
      GLES20.glUniform1f(uAlpha, 0.96f)
      GLES20.glUniform3fv(uBaseColor, 1, fragArcCoreColor, 0)
      setBoxModel(lx, ly + 0.02f, lz, 0.24f, 0.06f, 0.24f, 0f)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      cylinderMesh.draw()

      GLES20.glUniform1f(uEmissive, 0f)
      GLES20.glUniform1f(uAlpha, 1f)
    }

    // Call of Duty / Free Fire-style volumetric skydive, jump & parachute smoke trail
    smokeSnapshotScratch.clear()
    synchronized(sim) { smokeSnapshotScratch.addAll(sim.skydiveSmokePuffs) }
    val smokeSnapshot = smokeSnapshotScratch
    if (smokeSnapshot.isNotEmpty()) {
      if (uUseBaseTexGlass >= 0) {
        GLES20.glUniform1f(uUseBaseTexGlass, 0f)
      }
      GLES20.glUniform1f(uMetallic, 0f)
      GLES20.glUniform1f(uRoughness, 0.92f)
      val drawInnerPlume = currentAdaptiveTier != AdaptivePerformanceTier.LOW && sim.input.graphicsQualityLevel >= 1
      for (p in smokeSnapshot) {
        val t = (p.ageSec / p.maxAgeSec.coerceAtLeast(0.05f)).coerceIn(0f, 1f)
        val grow = kotlin.math.sqrt(t.toDouble()).toFloat()
        val radius = p.startRadius + (p.endRadius - p.startRadius) * grow
        if (!isSphereInFrustum(p.x, p.y, p.z, radius * 1.4f)) continue
        val fade = (1f - t) * (1f - t)
        val alpha = (fade * (if (p.isDiveFlare) 0.72f else 0.58f)).coerceIn(0f, 0.76f)
        if (alpha <= 0.015f) continue

        // Vivid tactical orange-amber flare core transitioning into bright billowing white-gray smoke
        val flareMix = (1f - (t / 0.34f).coerceIn(0f, 1f))
        val flareR = if (p.isDiveFlare) 1.00f else 0.98f
        val flareG = if (p.isDiveFlare) 0.42f else 0.56f
        val flareB = if (p.isDiveFlare) 0.12f else 0.22f
        val cloudR = 0.93f
        val cloudG = 0.95f
        val cloudB = 0.98f
        smokeColorBuf[0] = cloudR * (1f - flareMix) + flareR * flareMix
        smokeColorBuf[1] = cloudG * (1f - flareMix) + flareG * flareMix
        smokeColorBuf[2] = cloudB * (1f - flareMix) + flareB * flareMix

        GLES20.glUniform1i(
          uMaterialType,
          if (flareMix > 0.35f) MaterialSurface.EMISSIVE.id else MaterialSurface.CLOTH.id,
        )
        GLES20.glUniform1f(uEmissive, 0.22f + flareMix * (if (p.isDiveFlare) 1.15f else 0.65f))
        GLES20.glUniform1f(uAlpha, alpha * 0.74f)
        GLES20.glUniform3fv(uBaseColor, 1, smokeColorBuf, 0)
        setBoxModel(p.x, p.y, p.z, radius * 2.05f, radius * 2.30f, radius * 2.05f, 0f)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
        sphereMesh.draw()

        if (drawInnerPlume && distSqToCam(p.x, p.z) < 60f * 60f) {
          GLES20.glUniform1f(uAlpha, alpha * 0.52f)
          setBoxModel(p.x, p.y + radius * 0.12f, p.z, radius * 1.18f, radius * 1.32f, radius * 1.18f, 0f)
          GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
          sphereMesh.draw()
        }
      }
      GLES20.glUniform1f(uEmissive, 0f)
      GLES20.glUniform1f(uAlpha, 1f)
    }

    GLES20.glDepthMask(true)
    GLES20.glDisable(GLES20.GL_BLEND)

    expandedRenderer.drawBlendedLivingEffects(
      sim = sim,
      uModel = uModel,
      uBaseColor = uBaseColor,
      uMaterialType = uMaterialType,
      uEmissive = uEmissive,
      uMetallic = uMetallic,
      uRoughness = uRoughness,
      uAlpha = uAlpha,
    )
  }

  private fun bindCommonWorldUniforms() {
    val uWorldLog = worldShader.loc("uLogDepthBufFC")
    if (uWorldLog >= 0) {
      GLES20.glUniform1f(uWorldLog, if (worldLogDepthActive) logDepthBufFC else 0f)
    }
    GLES20.glUniformMatrix4fv(worldShader.loc("uViewProj"), 1, false, viewProjMat, 0)
    GLES20.glUniformMatrix4fv(worldShader.loc("uLightViewProj"), 1, false, lightViewProjMat, 0)
    GLES20.glUniform1f(worldShader.loc("uTime"), sim.worldTimeSec)
    GLES20.glUniform3f(worldShader.loc("uCamPos"), sim.camPos.x, sim.camPos.y, sim.camPos.z)
    val uPlayerPos = worldShader.loc("uPlayerPos")
    if (uPlayerPos >= 0) {
      GLES20.glUniform3f(uPlayerPos, sim.playerX, sim.playerY, sim.playerZ)
    }
    val uCloseFog = worldShader.loc("uCloseFogActive")
    if (uCloseFog >= 0) {
      GLES20.glUniform1f(uCloseFog, if (sim.camPos.y < 60f) 1f else 0f)
    }
    GLES20.glUniform3fv(worldShader.loc("uSunDir"), 1, sunDir, 0)
    GLES20.glUniform3fv(worldShader.loc("uSunColor"), 1, sunColor, 0)
    GLES20.glUniform3fv(worldShader.loc("uSkyZenith"), 1, skyZenith, 0)
    GLES20.glUniform3fv(worldShader.loc("uSkyHorizon"), 1, skyHorizon, 0)
    GLES20.glUniform1f(worldShader.loc("uNightFactor"), nightFactor)
    val uWorldSunset = worldShader.loc("uSunsetFactor")
    if (uWorldSunset >= 0) {
      GLES20.glUniform1f(uWorldSunset, sunsetFactor)
    }

    val car = sim.activeVehicle ?: sim.vehicles.firstOrNull()
    if (car != null && (sim.activeVehicle != null || nightFactor > 0.1f)) {
      val fx = sin(car.yawRad)
      val fz = cos(car.yawRad)
      GLES20.glUniform3f(worldShader.loc("uHeadlightPos"), car.x + fx * 2.0f, car.y + 0.65f, car.z + fz * 2.0f)
      GLES20.glUniform3f(worldShader.loc("uHeadlightDir"), fx, -0.14f, fz)
      GLES20.glUniform1f(worldShader.loc("uHeadlightOn"), 1f)
    } else {
      GLES20.glUniform1f(worldShader.loc("uHeadlightOn"), 0f)
    }

    // Warm interior point lights (<= 2 per modular house, no shadows, active only within 25 m)
    val uHouseLightCount = worldShader.loc("uHouseLightCount")
    val uHouseLightPos = worldShader.loc("uHouseLightPos")
    if (uHouseLightCount >= 0 && uHouseLightPos >= 0) {
      val warmLights =
        com.example.game.world.ModularHouseSystem.collectActiveWarmLights(
          sim.activeModularHouses,
          sim.playerX,
          sim.playerZ,
          maxLightsTotal = 8,
        )
      val count = warmLights.size.coerceAtMost(8)
      for (i in 0 until count) {
        val lp = warmLights[i]
        houseLightPosScratch[i * 3] = lp.x
        houseLightPosScratch[i * 3 + 1] = lp.y
        houseLightPosScratch[i * 3 + 2] = lp.z
      }
      GLES20.glUniform1f(uHouseLightCount, count.toFloat())
      if (count > 0) {
        GLES20.glUniform3fv(uHouseLightPos, count, houseLightPosScratch, 0)
      }
    }

    if (hasShadowMap && sim.input.graphicsQualityLevel >= 1) {
      GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
      GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, shadowDepthTex)
      GLES20.glUniform1i(worldShader.loc("uShadowMap"), 0)
      GLES20.glUniform1f(worldShader.loc("uHasShadowMap"), 1f)
      val uShadowTexelSize = worldShader.loc("uShadowTexelSize")
      if (uShadowTexelSize >= 0) {
        GLES20.glUniform1f(uShadowTexelSize, 1f / shadowSize.toFloat())
      }
    } else {
      GLES20.glUniform1f(worldShader.loc("uHasShadowMap"), 0f)
    }
    val uUseBaseTex = worldShader.loc("uUseBaseTex")
    if (uUseBaseTex >= 0) {
      GLES20.glUniform1f(uUseBaseTex, 0f)
    }
    val uMapId = worldShader.loc("uMapId")
    if (uMapId >= 0) {
      GLES20.glUniform1f(uMapId, if (sim.activeMapId == GameMapId.INDIA) 1f else 0f)
    }
    val uHdTexture = worldShader.loc("uHdTexture")
    if (uHdTexture >= 0) {
      GLES20.glUniform1f(uHdTexture, if (sim.input.hdTextureEnabled) 1f else 0f)
    }
    val uGraphicsQuality = worldShader.loc("uGraphicsQuality")
    if (uGraphicsQuality >= 0) {
      GLES20.glUniform1f(uGraphicsQuality, sim.input.graphicsQualityLevel.toFloat())
    }
    val uToneMappingExposure = worldShader.loc("uToneMappingExposure")
    if (uToneMappingExposure >= 0) {
      GLES20.glUniform1f(uToneMappingExposure, toneMappingExposure)
    }
  }

  private fun ensureStaticGroundHeightCache() {
    val ver = sim.worldVersion
    val trees = sim.world.trees
    val lights = sim.world.streetLights
    if (
      cachedHeightWorldVersion == ver &&
        cachedTreeHeights.size == trees.size &&
        cachedStreetLightHeights.size == lights.size
    ) {
      return
    }
    val mapId = sim.activeMapId
    cachedTreeHeights = FloatArray(trees.size) { i ->
      val t = trees[i]
      TerrainHeightfield.elevationAt(t.x, t.z, mapId)
    }
    cachedStreetLightHeights = FloatArray(lights.size) { i ->
      val sl = lights[i]
      TerrainHeightfield.elevationAt(sl.x, sl.z, mapId)
    }
    cachedHeightWorldVersion = ver
  }

  private fun startTerrainReloadIfNeeded() {
    val targetVer = sim.worldVersion
    if (loadedTerrainWorldVersion == targetVer || terrainReloadRunning) return
    val readyPreload = preloadedTerrain
    if (readyPreload != null && preloadedTerrainVersion == targetVer && pendingTerrainReload == null) {
      preloadedTerrain = null
      pendingTerrainReload = targetVer to readyPreload
      return
    }
    if (preloadRunning && preloadingTargetVersion == targetVer) return
    val targetMap = sim.activeMapId
    terrainReloadRunning = true
    val worker =
      Thread(
        {
          try {
            val chunks = MeshBuilder.buildPanoramaTerrainChunksCpuData(targetMap)
            pendingTerrainReload = targetVer to chunks
          } catch (t: Throwable) {
            Log.e("ViceGL", "Terrain reload failed for map=$targetMap", t)
          } finally {
            terrainReloadRunning = false
          }
        },
        "ViceTerrainReload",
      )
    worker.isDaemon = true
    worker.start()
  }

  private fun setBoxModel(
    cx: Float,
    cy: Float,
    cz: Float,
    sx: Float,
    sy: Float,
    sz: Float,
    yawDeg: Float,
    pitchDeg: Float = 0f,
  ) {
    Matrix.setIdentityM(modelMat, 0)
    Matrix.translateM(modelMat, 0, cx, cy, cz)
    if (abs(yawDeg) > 0.01f) {
      Matrix.rotateM(modelMat, 0, yawDeg, 0f, 1f, 0f)
    }
    if (abs(pitchDeg) > 0.01f) {
      Matrix.rotateM(modelMat, 0, pitchDeg, 1f, 0f, 0f)
    }
    Matrix.scaleM(modelMat, 0, sx, sy, sz)
  }

  private fun drawChildBox(
    parent: FloatArray,
    lx: Float,
    ly: Float,
    lz: Float,
    sx: Float,
    sy: Float,
    sz: Float,
    uModel: Int,
  ) {
    Matrix.setIdentityM(tmpMat, 0)
    Matrix.translateM(tmpMat, 0, lx, ly, lz)
    Matrix.scaleM(tmpMat, 0, sx, sy, sz)
    Matrix.multiplyMM(modelMat, 0, parent, 0, tmpMat, 0)
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
  }

  private fun drawParachuteCanopy(
    px: Float,
    py: Float,
    pz: Float,
    yawRad: Float,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
  ) {
    val yawDeg = Math.toDegrees(yawRad.toDouble()).toFloat()
    val swayRoll = sin(sim.worldTimeSec * 2.4f) * 4.5f
    val base = scratchParachuteBaseMat
    Matrix.setIdentityM(base, 0)
    Matrix.translateM(base, 0, px, py, pz)
    Matrix.rotateM(base, 0, yawDeg, 0f, 1f, 0f)
    Matrix.rotateM(base, 0, swayRoll, 0f, 0f, 1f)

    // 4 Riser cords connecting hands/shoulders up to canopy rim
    GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
    GLES20.glUniform1f(uEmissive, 0f)
    GLES20.glUniform1f(uMetallic, 0.25f)
    GLES20.glUniform1f(uRoughness, 0.65f)
    GLES20.glUniform3fv(uBaseColor, 1, parachuteCordColor, 0)

    for (c in parachuteCordOffsets) {
      Matrix.setIdentityM(tmpMat, 0)
      Matrix.translateM(tmpMat, 0, c[0], c[1], c[2])
      Matrix.rotateM(tmpMat, 0, c[3], 1f, 0f, 0f)
      Matrix.rotateM(tmpMat, 0, c[4], 0f, 0f, 1f)
      Matrix.scaleM(tmpMat, 0, 0.035f, 2.45f, 0.035f)
      Matrix.multiplyMM(modelMat, 0, base, 0, tmpMat, 0)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      cylinderMesh.draw()
    }

    // 5-panel curved Vice Horizon wing canopy overhead
    GLES20.glDisable(GLES20.GL_CULL_FACE)
    GLES20.glUniform1i(uMaterialType, MaterialSurface.CLOTH.id)
    GLES20.glUniform1f(uMetallic, 0.05f)
    GLES20.glUniform1f(uRoughness, 0.55f)
    for (i in 0 until 5) {
      GLES20.glUniform3fv(uBaseColor, 1, parachutePanelColors[i], 0)
      GLES20.glUniform1f(uEmissive, if (i == 2) 0.18f else 0.08f)
      Matrix.setIdentityM(tmpMat, 0)
      Matrix.translateM(tmpMat, 0, parachutePanelX[i], parachutePanelY[i], 0f)
      Matrix.rotateM(tmpMat, 0, parachutePanelRoll[i], 0f, 0f, 1f)
      Matrix.scaleM(tmpMat, 0, 1.02f, 0.14f, 2.15f)
      Matrix.multiplyMM(modelMat, 0, base, 0, tmpMat, 0)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      boxMesh.draw()
    }
    GLES20.glUniform1f(uEmissive, 0f)
    GLES20.glEnable(GLES20.GL_CULL_FACE)
  }

  private fun drawTransportAirplane(
    ax: Float,
    ay: Float,
    az: Float,
    yawRad: Float,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
    uAlpha: Int,
    uUseBaseTex: Int,
    uBaseTex: Int,
  ) {
    val jetModel = airForceOneModel ?: return
    val bounds = jetModel.stats.normalizedBounds

    val yawDeg = Math.toDegrees(yawRad.toDouble()).toFloat()
    val bankDeg = sin(sim.worldTimeSec * 0.95f) * 2.8f
    val pitchDeg = sin(sim.worldTimeSec * 0.65f) * 1.0f
    val base = scratchPlaneBaseMat
    Matrix.setIdentityM(base, 0)
    Matrix.translateM(base, 0, ax, ay, az)
    Matrix.rotateM(base, 0, yawDeg, 0f, 1f, 0f)
    Matrix.rotateM(base, 0, pitchDeg, 1f, 0f, 0f)
    Matrix.rotateM(base, 0, bankDeg, 0f, 0f, 1f)

    // Center the Air Force One fuselage vertically around planeY so the tall tail fin rises above
    // and the player jumps cleanly out from beneath the fuselage cabin exit.
    val modelMatLocal = scratchPlaneLocalMat
    System.arraycopy(base, 0, modelMatLocal, 0, 16)
    val fuselageOffsetY = -(bounds.minY + bounds.height * 0.30f)
    Matrix.translateM(modelMatLocal, 0, 0f, fuselageOffsetY, 0f)

    jetModel.drawLit(
      modelMatrix = modelMatLocal,
      uModel = uModel,
      uBaseColor = uBaseColor,
      uMaterialType = uMaterialType,
      uEmissive = uEmissive,
      uMetallic = uMetallic,
      uRoughness = uRoughness,
      uAlpha = uAlpha,
      uUseBaseTex = uUseBaseTex,
      uBaseTex = uBaseTex,
      isAircraft = true,
    )
    if (jetModel.hasTranslucentParts) {
      jetModel.drawTranslucent(
        modelMatrix = modelMatLocal,
        uModel = uModel,
        uBaseColor = uBaseColor,
        uMaterialType = uMaterialType,
        uEmissive = uEmissive,
        uMetallic = uMetallic,
        uRoughness = uRoughness,
        uAlpha = uAlpha,
        uUseBaseTex = uUseBaseTex,
        uBaseTex = uBaseTex,
      )
    }

    // Subtle aviation wingtip nav lights (port red, starboard green) & pulsing belly jump beacon
    val strobeOn = sin(sim.worldTimeSec * 8.5f) > 0.25f
    GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
    GLES20.glUniform1f(uEmissive, if (strobeOn) 1.5f else 0.25f)
    GLES20.glUniform3fv(uBaseColor, 1, floatArrayOf(1.0f, 0.14f, 0.18f), 0)
    drawChildBox(base, 0f, bounds.height * 0.34f, bounds.maxZ * 0.18f, 0.28f, 0.22f, 0.28f, uModel)
    sphereMesh.draw()

    GLES20.glUniform1f(uEmissive, 1.25f)
    drawChildBox(base, bounds.minX * 0.98f, fuselageOffsetY + bounds.height * 0.28f, bounds.minZ * 0.36f, 0.28f, 0.28f, 0.36f, uModel)
    sphereMesh.draw()
    GLES20.glUniform3fv(uBaseColor, 1, floatArrayOf(0.18f, 0.96f, 0.54f), 0)
    drawChildBox(base, bounds.maxX * 0.98f, fuselageOffsetY + bounds.height * 0.28f, bounds.minZ * 0.36f, 0.28f, 0.28f, 0.36f, uModel)
    sphereMesh.draw()

    if (sim.dropPhase == DropPhase.AIRPLANE) {
      // Animated rear cargo ramp plate & glowing green drop bay beacon
      val rampOpen =
        when (sim.dropIntroPhase) {
          DropIntroPhase.FRONT_APPROACH -> 0f
          DropIntroPhase.CABIN_SQUAD -> sim.dropIntroProgress.coerceIn(0f, 1f)
          DropIntroPhase.REAR_RAMP_EXIT, DropIntroPhase.NONE -> 1f
        }
      GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
      GLES20.glUniform1f(uEmissive, 0f)
      GLES20.glUniform1f(uMetallic, 0.72f)
      GLES20.glUniform1f(uRoughness, 0.36f)
      GLES20.glUniform3fv(uBaseColor, 1, escortHullColor, 0)
      Matrix.setIdentityM(tmpMat, 0)
      Matrix.translateM(tmpMat, 0, 0f, -1.55f - rampOpen * 0.75f, -4.1f - rampOpen * 0.9f)
      Matrix.rotateM(tmpMat, 0, -rampOpen * 38f, 1f, 0f, 0f)
      Matrix.scaleM(tmpMat, 0, 2.25f, 0.16f, 2.65f)
      Matrix.multiplyMM(modelMat, 0, base, 0, tmpMat, 0)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      boxMesh.draw()

      GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
      GLES20.glUniform1f(uEmissive, if (strobeOn) 1.65f else 0.90f)
      GLES20.glUniform3fv(uBaseColor, 1, floatArrayOf(0.24f, 0.98f, 0.56f), 0)
      drawChildBox(base, 0f, -1.35f, -3.35f, 1.35f, 0.24f, 0.45f, uModel)
      boxMesh.draw()
    }
    GLES20.glUniform1f(uEmissive, 0f)
  }

  private val escortHullColor = floatArrayOf(0.24f, 0.27f, 0.30f)
  private val escortAccentColor = floatArrayOf(0.45f, 0.42f, 0.36f)
  private val escortGlassColor = floatArrayOf(0.32f, 0.62f, 0.80f)
  private val escortRotorColor = floatArrayOf(0.10f, 0.12f, 0.14f)
  private val flareOrangeColor = floatArrayOf(1.0f, 0.52f, 0.12f)
  private val flareCoreColor = floatArrayOf(1.0f, 0.92f, 0.60f)
  private val escortHeliMat = FloatArray(16)
  private val escortRivalMat = FloatArray(16)

  private fun drawDropshipEscortFormation(
    ax: Float,
    ay: Float,
    az: Float,
    yawRad: Float,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
    uAlpha: Int,
    uUseBaseTex: Int,
    uBaseTex: Int,
  ) {
    val fx = sin(yawRad)
    val fz = cos(yawRad)
    val rx = cos(yawRad)
    val rz = -sin(yawRad)
    val yawDeg = Math.toDegrees(yawRad.toDouble()).toFloat()
    val rotorDeg = (sim.worldTimeSec * 980f) % 360f

    // 2 tight wing escort helicopters (visible right in the 0:00 front hero shot + full-map flight)
    // + 2 wider outer escort choppers during exterior flight
    val showWideFormation =
      sim.dropIntroPhase == DropIntroPhase.REAR_RAMP_EXIT || sim.dropIntroPhase == DropIntroPhase.NONE
    val heliOffsets =
      if (showWideFormation) {
        arrayOf(
          floatArrayOf(-18.5f, 1.8f, -5.0f, 1.0f),
          floatArrayOf(19.0f, 1.2f, -3.5f, -1.0f),
          floatArrayOf(-38.0f, 7.5f, 22.0f, 0.8f),
          floatArrayOf(40.0f, 6.2f, 18.0f, -0.8f),
        )
      } else {
        arrayOf(
          floatArrayOf(-14.5f, 1.6f, -6.0f, 1.0f),
          floatArrayOf(15.2f, -0.2f, -4.5f, -1.0f),
        )
      }

    for (h in heliOffsets) {
      val bob = sin(sim.worldTimeSec * 1.6f + h[3] * 1.9f) * 0.75f
      val hx = ax + rx * h[0] + fx * h[2]
      val hy = ay + h[1] + bob
      val hz = az + rz * h[0] + fz * h[2]

      Matrix.setIdentityM(escortHeliMat, 0)
      Matrix.translateM(escortHeliMat, 0, hx, hy, hz)
      Matrix.rotateM(escortHeliMat, 0, yawDeg, 0f, 1f, 0f)
      Matrix.rotateM(escortHeliMat, 0, 5.5f, 1f, 0f, 0f)
      Matrix.rotateM(escortHeliMat, 0, h[3] * 3.8f, 0f, 0f, 1f)

      GLES20.glUniform1f(uUseBaseTex, 0f)
      GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
      GLES20.glUniform1f(uEmissive, 0f)
      GLES20.glUniform1f(uMetallic, 0.62f)
      GLES20.glUniform1f(uRoughness, 0.34f)
      GLES20.glUniform3fv(uBaseColor, 1, escortHullColor, 0)
      drawChildBox(escortHeliMat, 0f, 0f, 0.2f, 2.2f, 1.65f, 4.8f, uModel)
      sphereMesh.draw()
      drawChildBox(escortHeliMat, 0f, 0.25f, -4.1f, 0.42f, 0.48f, 5.4f, uModel)
      boxMesh.draw()
      GLES20.glUniform3fv(uBaseColor, 1, escortAccentColor, 0)
      drawChildBox(escortHeliMat, 0f, 0.85f, -6.5f, 0.20f, 1.45f, 0.90f, uModel)
      boxMesh.draw()
      // Stub weapon wings
      drawChildBox(escortHeliMat, 0f, -0.05f, 0.45f, 4.2f, 0.22f, 0.85f, uModel)
      boxMesh.draw()
      // Cockpit canopy
      GLES20.glUniform3fv(uBaseColor, 1, escortGlassColor, 0)
      drawChildBox(escortHeliMat, 0f, 0.16f, 1.9f, 1.55f, 0.95f, 1.6f, uModel)
      sphereMesh.draw()
      // Main spinning rotor blades
      GLES20.glUniform3fv(uBaseColor, 1, escortRotorColor, 0)
      for (bYaw in floatArrayOf(rotorDeg + h[3] * 35f, rotorDeg + h[3] * 35f + 90f)) {
        Matrix.setIdentityM(tmpMat, 0)
        Matrix.translateM(tmpMat, 0, 0f, 1.25f, 0.15f)
        Matrix.rotateM(tmpMat, 0, bYaw, 0f, 1f, 0f)
        Matrix.scaleM(tmpMat, 0, 9.2f, 0.08f, 0.30f)
        Matrix.multiplyMM(modelMat, 0, escortHeliMat, 0, tmpMat, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
        boxMesh.draw()
      }
      // Subtle red tail beacon
      GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
      GLES20.glUniform1f(uEmissive, 1.3f)
      GLES20.glUniform3fv(uBaseColor, 1, floatArrayOf(1f, 0.25f, 0.18f), 0)
      drawChildBox(escortHeliMat, 0f, 1.45f, -6.5f, 0.25f, 0.25f, 0.25f, uModel)
      sphereMesh.draw()
    }

    // Rival dropships flying ahead left & right with glowing orange drop-flare plumes (video 0:16-0:22)
    val jetModel = airForceOneModel
    if (showWideFormation && jetModel != null) {
      val rivalSpecs =
        arrayOf(
          floatArrayOf(-56f, 14f, 64f, 0.66f, 1f),
          floatArrayOf(62f, 11f, 52f, 0.62f, -1f),
        )
      val bounds = jetModel.stats.normalizedBounds
      val fuselageOffsetY = -(bounds.minY + bounds.height * 0.30f)
      val showFlares = sim.dropIntroPhase == DropIntroPhase.NONE && sim.dropPhase == DropPhase.AIRPLANE
      for (rs in rivalSpecs) {
        val bob = sin(sim.worldTimeSec * 0.9f + rs[4] * 1.4f) * 1.1f
        val rpx = ax + rx * rs[0] + fx * rs[2]
        val rpy = ay + rs[1] + bob
        val rpz = az + rz * rs[0] + fz * rs[2]
        Matrix.setIdentityM(escortRivalMat, 0)
        Matrix.translateM(escortRivalMat, 0, rpx, rpy, rpz)
        Matrix.rotateM(escortRivalMat, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(escortRivalMat, 0, rs[4] * 3.2f, 0f, 0f, 1f)
        Matrix.scaleM(escortRivalMat, 0, rs[3], rs[3], rs[3])
        Matrix.translateM(escortRivalMat, 0, 0f, fuselageOffsetY, 0f)
        jetModel.drawLit(
          modelMatrix = escortRivalMat,
          uModel = uModel,
          uBaseColor = uBaseColor,
          uMaterialType = uMaterialType,
          uEmissive = uEmissive,
          uMetallic = uMetallic,
          uRoughness = uRoughness,
          uAlpha = uAlpha,
          uUseBaseTex = uUseBaseTex,
          uBaseTex = uBaseTex,
          isAircraft = true,
        )
        if (showFlares) {
          val pulse = 0.85f + 0.25f * sin(sim.worldTimeSec * 12f + rs[4])
          GLES20.glUniform1f(uUseBaseTex, 0f)
          GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
          GLES20.glUniform1f(uEmissive, 2.4f)
          GLES20.glUniform3fv(uBaseColor, 1, flareOrangeColor, 0)
          for (flIdx in 0..1) {
            val dropOff = ((sim.worldTimeSec * 4.2f + flIdx * 0.5f + if (rs[4] > 0f) 0f else 0.25f) % 1f)
            val fxOff = (if (flIdx == 0) -2.4f else 2.4f)
            val fyOff = -3.8f - dropOff * 16.0f
            val fScale = (1.15f - dropOff * 0.65f) * pulse
            drawChildBox(escortRivalMat, fxOff, fyOff, -2.5f - dropOff * 5f, fScale * 1.4f, fScale * 2.2f, fScale * 1.4f, uModel)
            sphereMesh.draw()
            GLES20.glUniform3fv(uBaseColor, 1, flareCoreColor, 0)
            drawChildBox(escortRivalMat, fxOff, fyOff + 0.4f, -2.5f - dropOff * 5f, fScale * 0.65f, fScale * 0.9f, fScale * 0.65f, uModel)
            sphereMesh.draw()
            GLES20.glUniform3fv(uBaseColor, 1, flareOrangeColor, 0)
          }
        }
      }
    }
    GLES20.glUniform1f(uEmissive, 0f)
  }

  private fun drawDropshipCabinIntroFrame() {
    val p = sim.dropIntroProgress.coerceIn(0f, 1f)
    val smoothP = p * p * (3f - 2f * p)
    val rampLight = (0.14f + smoothP * 0.86f).coerceIn(0.10f, 1.0f)

    // Subtle engine vibration shake inside cargo hold
    val shakeX = sin(sim.worldTimeSec * 29.0f) * 0.018f
    val shakeY = cos(sim.worldTimeSec * 37.0f) * 0.016f
    val camX = sim.camPos.x + shakeX
    val camY = sim.camPos.y + shakeY
    val camZ = sim.camPos.z
    Matrix.setLookAtM(
      viewMat,
      0,
      camX,
      camY,
      camZ,
      sim.camLookAt.x,
      sim.camLookAt.y,
      sim.camLookAt.z,
      0f,
      1f,
      0f,
    )
    Matrix.multiplyMM(viewProjMat, 0, projMat, 0, viewMat, 0)

    // Bright daylight sky flooding in as the rear cargo ramp lowers open
    GLES20.glClearColor(
      0.04f + rampLight * 0.56f,
      0.05f + rampLight * 0.72f,
      0.07f + rampLight * 0.84f,
      1f,
    )
    GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
    GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    GLES20.glEnable(GLES20.GL_CULL_FACE)
    GLES20.glCullFace(GLES20.GL_BACK)

    // Interior lighting ramps smoothly from moody dark hold -> sunlit open ramp bounce
    sunDir[0] = 0.12f; sunDir[1] = 0.42f; sunDir[2] = 0.90f
    sunColor[0] = 0.28f + rampLight * 0.96f
    sunColor[1] = 0.30f + rampLight * 0.94f
    sunColor[2] = 0.36f + rampLight * 0.90f
    skyZenith[0] = 0.08f + rampLight * 0.34f
    skyZenith[1] = 0.10f + rampLight * 0.46f
    skyZenith[2] = 0.14f + rampLight * 0.62f
    skyHorizon[0] = 0.14f + rampLight * 0.52f
    skyHorizon[1] = 0.16f + rampLight * 0.58f
    skyHorizon[2] = 0.20f + rampLight * 0.64f
    nightFactor = (0.72f - rampLight * 0.64f).coerceIn(0.06f, 0.75f)

    worldShader.use()
    bindCommonWorldUniforms()
    val uModel = worldShader.loc("uModel")
    val uBaseColor = worldShader.loc("uBaseColor")
    val uMaterialType = worldShader.loc("uMaterialType")
    val uEmissive = worldShader.loc("uEmissive")
    val uMetallic = worldShader.loc("uMetallic")
    val uRoughness = worldShader.loc("uRoughness")
    val uAlpha = worldShader.loc("uAlpha")
    val uWind = worldShader.loc("uWind")
    val uUseBaseTex = worldShader.loc("uUseBaseTex")
    val uBaseTex = worldShader.loc("uBaseTex")
    val uHasShadowMap = worldShader.loc("uHasShadowMap")
    val uHeadlightOn = worldShader.loc("uHeadlightOn")

    GLES20.glUniform1f(uWind, 0f)
    GLES20.glUniform1f(uHasShadowMap, 0f)
    GLES20.glUniform1f(uHeadlightOn, 0f)
    GLES20.glUniform1f(uUseBaseTex, 0f)
    GLES20.glUniform1f(uEmissive, 0f)
    GLES20.glUniform1f(uAlpha, 1f)

    // 1. Cargo bay shell (floor deck, ceiling, left/right armored walls, front bulkhead)
    GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
    GLES20.glUniform1f(uMetallic, 0.68f)
    GLES20.glUniform1f(uRoughness, 0.42f)
    GLES20.glUniform3f(uBaseColor, 0.16f, 0.18f, 0.21f)
    setBoxModel(0f, -0.06f, -0.8f, 5.8f, 0.12f, 9.6f, 0f)
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
    boxMesh.draw()
    // Ceiling
    GLES20.glUniform3f(uBaseColor, 0.12f, 0.14f, 0.17f)
    setBoxModel(0f, 3.65f, -0.8f, 5.8f, 0.16f, 9.6f, 0f)
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
    boxMesh.draw()
    // Side walls
    GLES20.glUniform3f(uBaseColor, 0.19f, 0.21f, 0.24f)
    setBoxModel(-2.85f, 1.8f, -0.8f, 0.18f, 3.7f, 9.6f, 0f)
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
    boxMesh.draw()
    setBoxModel(2.85f, 1.8f, -0.8f, 0.18f, 3.7f, 9.6f, 0f)
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
    boxMesh.draw()
    // Forward bulkhead behind squad
    GLES20.glUniform3f(uBaseColor, 0.14f, 0.15f, 0.18f)
    setBoxModel(0f, 1.8f, -5.2f, 5.8f, 3.7f, 0.24f, 0f)
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
    boxMesh.draw()
    // Subtle central floor walkway strip
    GLES20.glUniform3f(uBaseColor, 0.30f, 0.32f, 0.34f)
    setBoxModel(0f, 0.006f, -0.4f, 1.55f, 0.012f, 8.2f, 0f)
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
    boxMesh.draw()

    // Structural ribs & side troop bench racks (matching CODM video interior depth)
    GLES20.glUniform3f(uBaseColor, 0.11f, 0.12f, 0.15f)
    for (rz in floatArrayOf(-4.2f, -2.8f, -1.4f, 0.0f, 1.4f, 2.8f)) {
      setBoxModel(-2.62f, 1.8f, rz, 0.32f, 3.55f, 0.28f, 0f)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      boxMesh.draw()
      setBoxModel(2.62f, 1.8f, rz, 0.32f, 3.55f, 0.28f, 0f)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      boxMesh.draw()
      setBoxModel(0f, 3.42f, rz, 5.5f, 0.28f, 0.28f, 0f)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      boxMesh.draw()
    }
    // Folded side benches
    GLES20.glUniform3f(uBaseColor, 0.24f, 0.22f, 0.20f)
    setBoxModel(-2.35f, 0.56f, -1.0f, 0.65f, 0.12f, 7.6f, 0f)
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
    boxMesh.draw()
    setBoxModel(2.35f, 0.56f, -1.0f, 0.65f, 0.12f, 7.6f, 0f)
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
    boxMesh.draw()

    // Hinged rear cargo ramp lowering down in front of the camera (0 deg -> 48 deg)
    GLES20.glUniform3f(uBaseColor, 0.25f, 0.28f, 0.31f)
    Matrix.setIdentityM(tmpMat, 0)
    Matrix.translateM(tmpMat, 0, 0f, 0.0f, 3.9f)
    Matrix.rotateM(tmpMat, 0, smoothP * 48f, 1f, 0f, 0f)
    Matrix.translateM(tmpMat, 0, 0f, 0.02f, 2.1f)
    Matrix.scaleM(tmpMat, 0, 4.9f, 0.14f, 4.2f)
    GLES20.glUniformMatrix4fv(uModel, 1, false, tmpMat, 0)
    boxMesh.draw()

    // Tactical deck lights: red/amber floor rails + overhead green GO ramp indicator
    GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
    GLES20.glUniform1f(uEmissive, 1.45f)
    GLES20.glUniform3f(uBaseColor, 1.0f, 0.26f, 0.16f)
    for (lz in floatArrayOf(-3.4f, -1.8f, -0.2f, 1.4f, 2.9f)) {
      setBoxModel(-2.68f, 0.20f, lz, 0.08f, 0.09f, 0.45f, 0f)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      boxMesh.draw()
      setBoxModel(2.68f, 0.20f, lz, 0.08f, 0.09f, 0.45f, 0f)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      boxMesh.draw()
    }
    // Overhead green GO bar (turns bright green as ramp opens!)
    val goFlash = 0.55f + smoothP * 1.4f + (if (sin(sim.worldTimeSec * 8f) > 0f) 0.25f else 0f)
    GLES20.glUniform1f(uEmissive, goFlash)
    GLES20.glUniform3f(uBaseColor, 0.18f, 1.0f, 0.44f)
    setBoxModel(0f, 3.24f, 2.65f, 1.65f, 0.12f, 0.22f, 0f)
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
    boxMesh.draw()
    GLES20.glUniform3f(uBaseColor, 1.0f, 0.72f, 0.25f)
    GLES20.glUniform1f(uEmissive, 0.95f)
    setBoxModel(0f, 3.26f, -1.2f, 0.95f, 0.08f, 0.18f, 0f)
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
    boxMesh.draw()
    GLES20.glUniform1f(uEmissive, 0f)

    // 2. Squad Formation inside the cabin (3 flanking squadmates + player hero leading front-center!)
    val squadMembers = sim.lobbySquadSnapshot()
    val squadPos =
      arrayOf(
        Triple(-1.05f, 0f, -0.85f),
        Triple(1.05f, 0f, -0.85f),
        Triple(-0.22f, 0f, -2.05f),
      )
    val squadYaws = floatArrayOf(0.14f, -0.14f, 0.04f)
    for (idx in squadPos.indices) {
      val (sx, sy, sz) = squadPos[idx]
      val member = squadMembers.getOrNull(idx)
      val presetIdx = member?.heroIndex ?: ((sim.heroPresetIndex + idx + 1) % GameSimulation.HERO_PRESETS.size)
      val app = GameSimulation.HERO_PRESETS.getOrElse(presetIdx) { "MATE" to CartoonPresets.LEAN_BUDDY_BLUE }.second
      val rendered =
        drawGlbNpc(
          poolKey = "cabin_squad:$idx",
          x = sx,
          y = sy,
          z = sz,
          yawRad = squadYaws[idx],
          walkCycle = 0f,
          speedNorm = 0f,
          isSprinting = false,
          isSwimming = false,
          fallProgress = 0f,
          worldTimeSec = sim.worldTimeSec + idx * 1.1f,
          appearance = app,
          uModel = uModel,
          uBaseColor = uBaseColor,
          uMaterialType = uMaterialType,
          uEmissive = uEmissive,
          uMetallic = uMetallic,
          uRoughness = uRoughness,
          uAlpha = uAlpha,
          equippedWeapon = member?.weapon ?: WeaponType.FISTS,
          inLobby = true,
        )
      if (!rendered) {
        characterRenderer.drawWalkingCharacter(
          x = sx,
          y = sy,
          z = sz,
          yawRad = squadYaws[idx],
          walkCycle = 0f,
          speedNorm = 0f,
          isSprinting = false,
          isSwimming = false,
          armReachNorm = 0f,
          fallProgress = 0f,
          worldTimeSec = sim.worldTimeSec + idx * 1.1f,
          appearance = app,
          uModel = uModel,
          uBaseColor = uBaseColor,
          uMaterialType = uMaterialType,
          uEmissive = uEmissive,
          uMetallic = uMetallic,
          uRoughness = uRoughness,
          equippedWeapon = member?.weapon ?: WeaponType.FISTS,
        )
      }
    }

    // Playable Hero standing dead-center in front of the squad facing the opening ramp
    val heroAppearance = currentPlayerAppearance()
    val glbHero = heroGlbModel
    if (glbHero != null) {
      Matrix.setIdentityM(glbPlayerMat, 0)
      Matrix.translateM(glbPlayerMat, 0, 0f, 0f, 0.35f)
      val useCustomClothAppearance =
        sim.equippedCloth != ClothStyle.PRESET_DEFAULT ||
          sim.equippedHair != HairCustomization.PRESET_DEFAULT ||
          sim.equippedPants != PantsStyle.PRESET_DEFAULT ||
          sim.heroPresetIndex != 0
      if (useCustomClothAppearance) {
        glbHero.drawLitWithAppearance(
          baseMatrix = glbPlayerMat,
          appearance = heroAppearance,
          uModel = uModel,
          uBaseColor = uBaseColor,
          uMaterialType = uMaterialType,
          uEmissive = uEmissive,
          uMetallic = uMetallic,
          uRoughness = uRoughness,
          uAlpha = uAlpha,
          uUseBaseTex = uUseBaseTex,
          uBaseTex = uBaseTex,
        )
      } else {
        glbHero.drawLit(
          baseMatrix = glbPlayerMat,
          uModel = uModel,
          uBaseColor = uBaseColor,
          uMaterialType = uMaterialType,
          uEmissive = uEmissive,
          uMetallic = uMetallic,
          uRoughness = uRoughness,
          uAlpha = uAlpha,
          uUseBaseTex = uUseBaseTex,
          uBaseTex = uBaseTex,
        )
      }
    } else {
      characterRenderer.drawWalkingCharacter(
        x = 0f,
        y = 0f,
        z = 0.35f,
        yawRad = 0f,
        walkCycle = 0f,
        speedNorm = 0f,
        isSprinting = false,
        isSwimming = false,
        armReachNorm = 0f,
        fallProgress = 0f,
        worldTimeSec = sim.worldTimeSec,
        appearance = heroAppearance,
        uModel = uModel,
        uBaseColor = uBaseColor,
        uMaterialType = uMaterialType,
        uEmissive = uEmissive,
        uMetallic = uMetallic,
        uRoughness = uRoughness,
        equippedWeapon = WeaponType.FISTS,
      )
    }
  }

  private val diverScratchMat = FloatArray(16)
  private val diverBodyColor = floatArrayOf(0.11f, 0.14f, 0.18f)
  private val diverChuteColor = floatArrayOf(0.95f, 0.96f, 0.98f)
  private val diverTrailColor = floatArrayOf(0.55f, 0.88f, 1.0f)

  private fun drawPlaneEjectedDivers(
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
  ) {
    val snapshot =
      synchronized(sim) {
        if (sim.planeEjectedDivers.isEmpty()) return
        sim.planeEjectedDivers.toList()
      }
    GLES20.glUniform1i(uMaterialType, MaterialSurface.STUCCO.id)
    GLES20.glUniform1f(uMetallic, 0f)
    GLES20.glUniform1f(uRoughness, 0.72f)
    GLES20.glUniform1f(uEmissive, 0f)

    val mat = diverScratchMat
    for (d in snapshot) {
      val yawDeg = Math.toDegrees(d.yawRad.toDouble()).toFloat()
      // Tiny skydiver silhouette
      Matrix.setIdentityM(mat, 0)
      Matrix.translateM(mat, 0, d.x, d.y, d.z)
      Matrix.rotateM(mat, 0, yawDeg, 0f, 1f, 0f)
      if (!d.chuteOpen) {
        Matrix.rotateM(mat, 0, 52f, 1f, 0f, 0f)
      }
      Matrix.scaleM(mat, 0, 0.52f, 1.35f, 0.42f)
      GLES20.glUniformMatrix4fv(uModel, 1, false, mat, 0)
      GLES20.glUniform3fv(uBaseColor, 1, diverBodyColor, 0)
      boxMesh.draw()

      if (d.chuteOpen) {
        // Canopy dome floating above the diver
        Matrix.setIdentityM(mat, 0)
        Matrix.translateM(mat, 0, d.x, d.y + 2.15f, d.z)
        Matrix.rotateM(mat, 0, yawDeg, 0f, 1f, 0f)
        Matrix.scaleM(mat, 0, 2.4f, 0.65f, 1.35f)
        GLES20.glUniformMatrix4fv(uModel, 1, false, mat, 0)
        GLES20.glUniform3fv(uBaseColor, 1, diverChuteColor, 0)
        sphereMesh.draw()
      } else {
        // Subtle blue-white slipstream streak above falling diver
        GLES20.glUniform1f(uEmissive, 0.55f)
        Matrix.setIdentityM(mat, 0)
        Matrix.translateM(mat, 0, d.x, d.y + 1.8f, d.z)
        Matrix.scaleM(mat, 0, 0.14f, 2.4f, 0.14f)
        GLES20.glUniformMatrix4fv(uModel, 1, false, mat, 0)
        GLES20.glUniform3fv(uBaseColor, 1, diverTrailColor, 0)
        boxMesh.draw()
        GLES20.glUniform1f(uEmissive, 0f)
      }
    }
  }

  private fun drawWorldLootItems(
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
  ) {
    lootSnapshotScratch.clear()
    synchronized(sim) { lootSnapshotScratch.addAll(sim.worldLootItems) }
    val lootSnapshot = lootSnapshotScratch
    if (lootSnapshot.isEmpty()) return

    val goldColor = lootGoldColor
    val cyanColor = lootCyanColor
    val mintColor = lootMintColor
    val whiteColor = lootWhiteColor
    val redColor = lootRedColor
    val gunDark = lootGunDark
    val gunSteel = lootGunSteel
    val kevlarSlate = lootKevlarSlate
    val titanObsidian = lootTitanObsidian
    val itemBase = lootItemBaseMat
    val lootMaxDistSq = (78f * adaptiveLodScale) * (78f * adaptiveLodScale)

    for (item in lootSnapshot) {
      if (distSqToCam(item.x, item.z) > lootMaxDistSq) continue
      if (!isSphereInFrustum(item.x, item.y + 0.45f, item.z, 1.35f)) continue
      val ringColor =
        when (item.kind.category) {
          LootCategory.CURRENCY, LootCategory.EVENT_ITEM -> goldColor
          LootCategory.MEDICAL -> mintColor
          LootCategory.WEAPON -> goldColor
          LootCategory.AMMO -> lootAmmoRingColor
          LootCategory.VEST, LootCategory.HELMET ->
            if (item.kind.armorLevel >= 4) goldColor else cyanColor
          LootCategory.ATTACHMENT -> lootAttachRingColor
          LootCategory.GRENADE -> lootGrenadeRingColor
          LootCategory.GLOO_WALL -> cyanColor
        }

      // Ground halo ring under each loot pickup
      val pulse = 0.5f + 0.5f * sin(sim.worldTimeSec * 4.0f + item.x)
      GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
      GLES20.glUniform1f(uEmissive, 0.65f + pulse * 0.45f)
      GLES20.glUniform1f(uMetallic, 0f)
      GLES20.glUniform1f(uRoughness, 0.3f)
      GLES20.glUniform3fv(uBaseColor, 1, ringColor, 0)
      setBoxModel(item.x, item.y + 0.06f, item.z, 0.92f + pulse * 0.14f, 0.03f, 0.92f + pulse * 0.14f, 0f)
      GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
      cylinderMesh.draw()

      val bobY = item.y + 0.42f + sin(sim.worldTimeSec * 3.1f + item.x * 0.7f) * 0.08f
      val spinDeg = (sim.worldTimeSec * 72f + item.z * 18f) % 360f
      Matrix.setIdentityM(itemBase, 0)
      Matrix.translateM(itemBase, 0, item.x, bobY, item.z)
      Matrix.rotateM(itemBase, 0, spinDeg, 0f, 1f, 0f)

      when (item.kind.category) {
        LootCategory.CURRENCY, LootCategory.EVENT_ITEM -> {
          GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
          GLES20.glUniform1f(uEmissive, if (item.kind.category == LootCategory.EVENT_ITEM) 0.55f else 0.32f)
          GLES20.glUniform1f(uMetallic, 0.92f)
          GLES20.glUniform1f(uRoughness, 0.16f)
          GLES20.glUniform3fv(uBaseColor, 1, goldColor, 0)
          Matrix.setIdentityM(tmpMat, 0)
          Matrix.rotateM(tmpMat, 0, 90f, 1f, 0f, 0f)
          Matrix.scaleM(tmpMat, 0, 0.46f, 0.10f, 0.46f)
          Matrix.multiplyMM(modelMat, 0, itemBase, 0, tmpMat, 0)
          GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
          cylinderMesh.draw()
        }
        LootCategory.AMMO -> {
          GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
          GLES20.glUniform1f(uEmissive, 0.18f)
          GLES20.glUniform1f(uMetallic, 0.55f)
          GLES20.glUniform1f(uRoughness, 0.30f)
          GLES20.glUniform3fv(uBaseColor, 1, lootAmmoBoxColor, 0)
          drawChildBox(itemBase, 0f, 0f, 0f, 0.46f, 0.32f, 0.28f, uModel)
          boxMesh.draw()
          GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
          GLES20.glUniform1f(uEmissive, 0.65f)
          GLES20.glUniform3fv(uBaseColor, 1, goldColor, 0)
          drawChildBox(itemBase, 0f, 0.04f, 0.15f, 0.30f, 0.08f, 0.04f, uModel)
          boxMesh.draw()
        }
        LootCategory.ATTACHMENT -> {
          GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
          GLES20.glUniform1f(uEmissive, 0.20f)
          GLES20.glUniform1f(uMetallic, 0.85f)
          GLES20.glUniform1f(uRoughness, 0.22f)
          GLES20.glUniform3fv(uBaseColor, 1, gunDark, 0)
          drawChildBox(itemBase, 0f, 0.04f, 0f, 0.18f, 0.18f, 0.44f, uModel)
          boxMesh.draw()
          GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
          GLES20.glUniform1f(uEmissive, 0.72f)
          GLES20.glUniform3fv(uBaseColor, 1, cyanColor, 0)
          drawChildBox(itemBase, 0f, 0.04f, 0.22f, 0.14f, 0.14f, 0.05f, uModel)
          boxMesh.draw()
        }
        LootCategory.GRENADE -> {
          GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
          GLES20.glUniform1f(uEmissive, 0.18f)
          GLES20.glUniform1f(uMetallic, 0.60f)
          GLES20.glUniform1f(uRoughness, 0.28f)
          GLES20.glUniform3fv(uBaseColor, 1, lootGrenadeBodyColor, 0)
          drawChildBox(itemBase, 0f, 0f, 0f, 0.28f, 0.32f, 0.28f, uModel)
          sphereMesh.draw()
          GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
          GLES20.glUniform1f(uEmissive, 0.70f)
          GLES20.glUniform3fv(uBaseColor, 1, goldColor, 0)
          drawChildBox(itemBase, 0f, 0.18f, 0f, 0.12f, 0.08f, 0.12f, uModel)
          boxMesh.draw()
        }
        LootCategory.MEDICAL -> {
          GLES20.glUniform1i(uMaterialType, MaterialSurface.CAR_PAINT.id)
          GLES20.glUniform1f(uEmissive, 0.12f)
          GLES20.glUniform1f(uMetallic, 0.15f)
          GLES20.glUniform1f(uRoughness, 0.30f)
          GLES20.glUniform3fv(uBaseColor, 1, whiteColor, 0)
          drawChildBox(itemBase, 0f, 0f, 0f, 0.48f, 0.34f, 0.24f, uModel)
          boxMesh.draw()

          GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
          GLES20.glUniform1f(uEmissive, 0.75f)
          GLES20.glUniform3fv(uBaseColor, 1, redColor, 0)
          drawChildBox(itemBase, 0f, 0f, 0.13f, 0.24f, 0.08f, 0.04f, uModel)
          boxMesh.draw()
          drawChildBox(itemBase, 0f, 0f, 0.13f, 0.08f, 0.24f, 0.04f, uModel)
          boxMesh.draw()
        }
        LootCategory.WEAPON -> {
          val customPickup = resolveWeaponGlbModel(item.kind.modelAssetPath ?: item.kind.weapon?.modelAssetPath)
          if (customPickup != null) {
            Matrix.scaleM(itemBase, 0, 1.18f, 1.18f, 1.18f)
            customPickup.drawLit(
              modelMatrix = itemBase,
              uModel = uModel,
              uBaseColor = uBaseColor,
              uMaterialType = uMaterialType,
              uEmissive = uEmissive,
              uMetallic = uMetallic,
              uRoughness = uRoughness,
              uAlpha = worldShader.loc("uAlpha"),
              uUseBaseTex = worldShader.loc("uUseBaseTex"),
              uBaseTex = worldShader.loc("uBaseTex"),
            )
          }
        }
        LootCategory.VEST -> {
          val isLv4 = item.kind.armorLevel >= 4
          GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
          GLES20.glUniform1f(uEmissive, 0.10f)
          GLES20.glUniform1f(uMetallic, 0.65f)
          GLES20.glUniform1f(uRoughness, 0.28f)
          GLES20.glUniform3fv(uBaseColor, 1, if (isLv4) titanObsidian else kevlarSlate, 0)
          drawChildBox(itemBase, 0f, 0f, 0f, 0.48f, 0.52f, 0.26f, uModel)
          boxMesh.draw()
          GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
          GLES20.glUniform1f(uEmissive, 0.65f)
          GLES20.glUniform3fv(uBaseColor, 1, if (isLv4) goldColor else cyanColor, 0)
          drawChildBox(itemBase, 0f, 0.06f, 0.14f, 0.34f, 0.18f, 0.04f, uModel)
          boxMesh.draw()
        }
        LootCategory.HELMET -> {
          val isLv4 = item.kind.armorLevel >= 4
          GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
          GLES20.glUniform1f(uEmissive, 0.10f)
          GLES20.glUniform1f(uMetallic, 0.70f)
          GLES20.glUniform1f(uRoughness, 0.24f)
          GLES20.glUniform3fv(uBaseColor, 1, if (isLv4) titanObsidian else kevlarSlate, 0)
          drawChildBox(itemBase, 0f, 0.04f, 0f, 0.44f, 0.38f, 0.46f, uModel)
          sphereMesh.draw()
          GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
          GLES20.glUniform1f(uEmissive, 0.72f)
          GLES20.glUniform3fv(uBaseColor, 1, if (isLv4) goldColor else cyanColor, 0)
          drawChildBox(itemBase, 0f, 0.02f, 0.19f, 0.34f, 0.11f, 0.10f, uModel)
          boxMesh.draw()
        }
        LootCategory.GLOO_WALL -> {
          GLES20.glUniform1i(uMaterialType, MaterialSurface.CAR_PAINT.id)
          GLES20.glUniform1f(uEmissive, 0.24f)
          GLES20.glUniform1f(uMetallic, 0.55f)
          GLES20.glUniform1f(uRoughness, 0.20f)
          GLES20.glUniform3fv(uBaseColor, 1, cyanColor, 0)
          drawChildBox(itemBase, 0f, 0f, 0f, 0.44f, 0.52f, 0.22f, uModel)
          boxMesh.draw()

          GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
          GLES20.glUniform1f(uEmissive, 0.82f)
          GLES20.glUniform3fv(uBaseColor, 1, whiteColor, 0)
          drawChildBox(itemBase, 0f, 0.04f, 0.12f, 0.30f, 0.28f, 0.05f, uModel)
          boxMesh.draw()
        }
      }
      GLES20.glUniform1f(uEmissive, 0f)
    }
  }

  private fun updateGlbHeroPoseForFrame(dtSec: Float = 0.016f) {
    val glbHero = heroGlbModel ?: return
    if (sim.activeBoat != null || sim.dropPhase == DropPhase.AIRPLANE) return
    val activeCar = sim.activeVehicle
    if (activeCar != null) {
      val carSpeedNorm = (abs(activeCar.forwardSpeed) / 22f).coerceIn(0f, 1.2f)
      glbHero.updateAnimation(
        walkCycle = sim.playerWalkCycle,
        speedNorm = carSpeedNorm,
        isSprinting = false,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = sim.worldTimeSec,
        dtSec = dtSec,
        isDrivingCar = true,
        carSteerAngleRad = activeCar.steerAngle,
      )
      GlbGpuModel.computeSeatedCarDriverTransform(
        outMatrix = glbPlayerMat,
        carX = activeCar.x,
        carY = activeCar.y,
        carZ = activeCar.z,
        carYawRad = activeCar.yawRad,
        carPitchRad = activeCar.pitchRad,
        carRollRad = activeCar.rollRad,
        hasSkeletalRig = glbHero.stats.rig.hasLocomotionRig,
      )
      return
    }
    val isSprinting = sim.isPlayerSprinting
    val fallProgress = if (sim.isPlayerEliminated || sim.isPlayerKnockedDown) sim.playerFallProgress else 0f
    glbHero.updateAnimation(
      walkCycle = sim.playerWalkCycle,
      speedNorm = sim.playerSpeedNorm,
      isSprinting = isSprinting,
      isSwimming = sim.isSwimming,
      fallProgress = fallProgress,
      worldTimeSec = sim.worldTimeSec,
      dtSec = dtSec,
      sitProgress = sim.sitProgress,
      proneProgress = sim.proneProgress,
      attackMove = sim.activeAttackMove,
      attackProgress = sim.attackProgress,
      equippedWeapon =
        if (sim.isGunShopOpen && sim.armoryPreviewMode != ArmoryPreviewMode.GUN_ONLY) {
          sim.armoryPreviewWeapon ?: sim.equippedWeapon
        } else if (sim.isPlaying || sim.showGunInLobby) {
          sim.equippedWeapon
        } else {
          WeaponType.FISTS
        },
      aimNorm = sim.aimNorm,
      aimPitchDeg = Math.toDegrees(sim.playerAimPitchRad.toDouble()).toFloat(),
      muzzleFlash = sim.muzzleFlashNorm,
      isSkydiving = sim.dropPhase == DropPhase.FREEFALL,
      skydiveDiveBlend = sim.skydiveDiveBlend,
      isParachuting = sim.dropPhase == DropPhase.PARACHUTE,
      parkourType = sim.activeParkour?.type,
      parkourProgress = sim.parkourProgress,
      airborneFallNorm = sim.airborneFallNorm,
      jumpNorm = sim.jumpAnimNorm,
      jumpVelYNorm = sim.jumpVelYNorm,
      jumpLegLeadSign = sim.jumpLegLeadSign,
      turnBankNorm = sim.turnBankNorm,
      landingReaction = sim.activeLandingReaction,
      landingProgress = sim.landingReactionProgress,
      inLobby = !sim.isPlaying,
      activeEmote = sim.activeEmoteType,
      isThrowingGrenade = sim.grenadeThrowAnimTimerSec > 0f,
    )
    GlbGpuModel.computePlayerTransform(
      outMatrix = glbPlayerMat,
      x = sim.playerX,
      y = sim.playerY,
      z = sim.playerZ,
      yawRad = sim.playerYawRad,
      fallProgress = fallProgress,
      sitProgress = sim.sitProgress,
      proneProgress = sim.proneProgress,
      landingReaction = sim.activeLandingReaction,
      landingProgress = sim.landingReactionProgress,
      hasSkeletalRig = glbHero.stats.rig.hasLocomotionRig,
      walkCycle = sim.playerWalkCycle,
      speedNorm = sim.playerSpeedNorm,
      isSprinting = isSprinting,
      isGrounded = sim.isGrounded && !sim.isSwimming && sim.dropPhase == DropPhase.GROUND,
      hasFbxDirectRun = glbHero.hasRunningFbxClip || glbHero.hasIdleFbxClip || glbHero.hasRifleIdleFbxClip,
      hasFbxDirectStance = glbHero.isDirectCrouchOrProneFbxActive,
    )
  }

  private fun drawGlbNpc(
    poolKey: String,
    x: Float,
    y: Float,
    z: Float,
    yawRad: Float,
    walkCycle: Float,
    speedNorm: Float,
    isSprinting: Boolean,
    isSwimming: Boolean,
    fallProgress: Float,
    worldTimeSec: Float,
    appearance: CharacterAppearance,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
    uAlpha: Int,
    sitProgress: Float = 0f,
    attackMove: CombatMoveType? = null,
    attackProgress: Float = 0f,
    equippedWeapon: WeaponType = WeaponType.FISTS,
    aimNorm: Float = 0f,
    muzzleFlash: Float = 0f,
    isSkydiving: Boolean = false,
    isParachuting: Boolean = false,
    inLobby: Boolean = false,
  ): Boolean {
    val baseHero = npcBaseGlbModel ?: return false
    val dx = x - sim.camPos.x
    val dz = z - sim.camPos.z
    val distSq = dx * dx + dz * dz
    if (distSq > 4900f) return false
    if (!inLobby && !isSphereInFrustum(x, y + 0.95f, z, 1.45f)) return true

    if (botGlbPool.size > 16 && (frameCounter and 31) == 0) {
      pruneStaleBotGlbPool(maxAgeFrames = 240)
    }
    val entry =
      botGlbPool.getOrPut(poolKey) {
        BotGlbEntry(model = baseHero.createSharedOutfitClone(), lastUpdateFrame = -1)
      }
    val stepMask =
      when {
        distSq > 2304f -> 7
        distSq > 784f -> 3
        distSq > 196f -> 1
        else -> 0
      }
    val isFrozenCorpse = fallProgress >= 0.99f && entry.lastUpdateFrame >= 0
    val budgetAllows = inLobby || entry.lastUpdateFrame < 0 || botGlbAnimUpdatesThisFrame < 2
    val shouldUpdate =
      !isFrozenCorpse &&
        budgetAllows &&
        (entry.lastUpdateFrame < 0 || stepMask == 0 || ((frameCounter + poolKey.hashCode()) and stepMask) == 0)
    if (shouldUpdate) {
      if (!inLobby) botGlbAnimUpdatesThisFrame++
      entry.lastUpdateFrame = frameCounter
      val effDt = (lastFrameDtSec * (stepMask + 1)).coerceAtMost(0.24f)
      entry.model.updateAnimation(
        walkCycle = walkCycle,
        speedNorm = speedNorm,
        isSprinting = isSprinting,
        isSwimming = isSwimming,
        fallProgress = fallProgress,
        worldTimeSec = worldTimeSec,
        dtSec = effDt,
        sitProgress = sitProgress,
        attackMove = attackMove,
        attackProgress = attackProgress,
        equippedWeapon = equippedWeapon,
        aimNorm = aimNorm,
        muzzleFlash = muzzleFlash,
        isSkydiving = isSkydiving,
        isParachuting = isParachuting,
        inLobby = inLobby,
      )
    }

    GlbGpuModel.computePlayerTransform(
      outMatrix = botGlbMat,
      x = x,
      y = y,
      z = z,
      yawRad = yawRad,
      fallProgress = fallProgress,
      sitProgress = sitProgress,
      hasSkeletalRig = entry.model.stats.rig.hasLocomotionRig,
      walkCycle = walkCycle,
      speedNorm = speedNorm,
      isSprinting = isSprinting,
      isGrounded = !isSwimming && !isSkydiving && !isParachuting,
      hasFbxDirectRun = entry.model.hasRunningFbxClip || entry.model.hasIdleFbxClip || entry.model.hasRifleIdleFbxClip,
      hasFbxDirectStance = entry.model.isDirectCrouchOrProneFbxActive,
    )

    entry.model.drawLitWithAppearance(
      baseMatrix = botGlbMat,
      appearance = appearance,
      uModel = uModel,
      uBaseColor = uBaseColor,
      uMaterialType = uMaterialType,
      uEmissive = uEmissive,
      uMetallic = uMetallic,
      uRoughness = uRoughness,
      uAlpha = uAlpha,
      uUseBaseTex = worldShader.loc("uUseBaseTex"),
      uBaseTex = worldShader.loc("uBaseTex"),
    )

    if (
      equippedWeapon != WeaponType.FISTS &&
        fallProgress < 0.35f &&
        !isSkydiving &&
        !isParachuting
    ) {
      GlbGpuModel.computeDualHandGunSocket(
        outLocalMatrix = botGunLocalMat,
        rightHandPos = entry.model.rightHandLocalPos,
        leftHandPos = entry.model.leftHandLocalPos,
        weapon = equippedWeapon,
        aimNorm = aimNorm,
        recoilNorm = muzzleFlash,
      )
      Matrix.multiplyMM(botGunWorldMat, 0, botGlbMat, 0, botGunLocalMat, 0)
      drawEquippedWeapon3d(
        gunMat = botGunWorldMat,
        weapon = equippedWeapon,
        modelAssetPath = equippedWeapon.modelAssetPath,
        muzzleFlash = muzzleFlash,
        gunSkin = GunSkin.STANDARD_STEEL,
        uModel = uModel,
        uBaseColor = uBaseColor,
        uMaterialType = uMaterialType,
        uEmissive = uEmissive,
        uMetallic = uMetallic,
        uRoughness = uRoughness,
      )
    }
    return true
  }

  private fun drawEquippedWeapon3d(
    gunMat: FloatArray,
    weapon: WeaponType,
    modelAssetPath: String?,
    muzzleFlash: Float,
    gunSkin: com.example.game.state.GunSkin,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
  ) {
    val customModel = resolveWeaponGlbModel(modelAssetPath ?: weapon.modelAssetPath)
    if (customModel != null) {
      customModel.drawLit(
        modelMatrix = gunMat,
        uModel = uModel,
        uBaseColor = uBaseColor,
        uMaterialType = uMaterialType,
        uEmissive = uEmissive,
        uMetallic = uMetallic,
        uRoughness = uRoughness,
        uAlpha = worldShader.loc("uAlpha"),
        uUseBaseTex = worldShader.loc("uUseBaseTex"),
        uBaseTex = worldShader.loc("uBaseTex"),
      )
      if (muzzleFlash > 0.05f) {
        val flashScale = weapon.muzzleFlashScale.coerceIn(0.6f, 1.8f)
        val fHex = weapon.muzzleFlashColorHex
        dynamicFlashColor[0] = ((fHex shr 16) and 0xFFL).toFloat() / 255f
        dynamicFlashColor[1] = ((fHex shr 8) and 0xFFL).toFloat() / 255f
        dynamicFlashColor[2] = (fHex and 0xFFL).toFloat() / 255f
        val muzzleZ = (customModel.stats.normalizedBounds.maxZ + 0.02f).coerceIn(0.24f, 0.85f)
        GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
        // Outer weapon-colored flare + inner hot white core
        GLES20.glUniform1f(uEmissive, 1.95f * muzzleFlash)
        GLES20.glUniform3fv(uBaseColor, 1, dynamicFlashColor, 0)
        drawChildBox(
          gunMat,
          0f,
          0.035f,
          muzzleZ,
          0.11f * muzzleFlash * flashScale,
          0.11f * muzzleFlash * flashScale,
          0.20f * muzzleFlash * flashScale,
          uModel,
        )
        sphereMesh.draw()
        GLES20.glUniform1f(uEmissive, 2.40f * muzzleFlash)
        GLES20.glUniform3fv(uBaseColor, 1, muzzleFlashCoreColor, 0)
        drawChildBox(
          gunMat,
          0f,
          0.035f,
          muzzleZ - 0.02f,
          0.058f * muzzleFlash * flashScale,
          0.058f * muzzleFlash * flashScale,
          0.11f * muzzleFlash * flashScale,
          uModel,
        )
        sphereMesh.draw()
        GLES20.glUniform1f(uEmissive, 0f)
      }
    }
  }

  private fun configureAdaptiveTierForHardware(glRenderer: String) {
    val rendererLower = glRenderer.lowercase()
    val cpuCores = Runtime.getRuntime().availableProcessors()
    var totalMemGb = 4.0f
    runCatching {
      val ctx = appContext
      if (ctx != null) {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        if (am != null) {
          val info = ActivityManager.MemoryInfo()
          am.getMemoryInfo(info)
          if (info.totalMem > 0L) {
            totalMemGb = info.totalMem.toFloat() / (1024f * 1024f * 1024f)
          }
        }
      }
    }
    val highGpu =
      rendererLower.contains("adreno (tm) 7") ||
        rendererLower.contains("adreno (tm) 66") ||
        rendererLower.contains("adreno (tm) 65") ||
        rendererLower.contains("adreno (tm) 64") ||
        rendererLower.contains("immortalis") ||
        rendererLower.contains("mali-g7") ||
        rendererLower.contains("xclipse") ||
        rendererLower.contains("apple") ||
        rendererLower.contains("nvidia")
    val lowGpu =
      isEmulator ||
        rendererLower.contains("swiftshader") ||
        rendererLower.contains("llvmpipe") ||
        rendererLower.contains("powervr ge") ||
        rendererLower.contains("mali-4") ||
        rendererLower.contains("adreno (tm) 5") ||
        rendererLower.contains("adreno (tm) 4")

    val tier =
      when {
        lowGpu || totalMemGb < 3.2f || cpuCores <= 4 -> AdaptivePerformanceTier.LOW
        highGpu && totalMemGb >= 5.5f && cpuCores >= 8 -> AdaptivePerformanceTier.HIGH
        else -> AdaptivePerformanceTier.MEDIUM
      }
    currentAdaptiveTier = tier
    // Match initial shadow cadence & distant LOD to hardware tier to avoid first-minute stutter on budget phones
    when (tier) {
      AdaptivePerformanceTier.LOW -> {
        adaptiveLodScale = 0.88f
        shadowUpdateIntervalFrames = 3
      }
      AdaptivePerformanceTier.MEDIUM -> {
        adaptiveLodScale = 0.96f
        shadowUpdateIntervalFrames = 2
      }
      AdaptivePerformanceTier.HIGH -> {
        adaptiveLodScale = 1.0f
        shadowUpdateIntervalFrames = 2
      }
    }
    // Start conservatively on weak GPUs, then recover resolution when frame times are stable.
    currentDynamicResScale =
      when (tier) {
        AdaptivePerformanceTier.LOW -> 0.84f
        AdaptivePerformanceTier.MEDIUM -> 0.94f
        AdaptivePerformanceTier.HIGH -> 1.0f
      }
    onDynamicResolutionScaleChanged?.invoke(currentDynamicResScale)
  }

  private fun updateDynamicResolutionScale(nextScale: Float) {
    val clamped = nextScale.coerceIn(0.70f, 1.0f)
    if (abs(clamped - currentDynamicResScale) < 0.015f) return
    currentDynamicResScale = clamped
    onDynamicResolutionScaleChanged?.invoke(clamped)
  }

  private fun updateAdaptivePerformanceGovernor(rawFrameMs: Float) {
    emaFrameMs = emaFrameMs * 0.90f + rawFrameMs * 0.10f
    currentFpsEstimate = (1000f / emaFrameMs.coerceAtLeast(4f)).coerceIn(5f, 120f)
    governorFrameAccum++
    if (governorFrameAccum < 30) return
    governorFrameAccum = 0

    // Respect the selected 30 FPS cap. For uncapped/60 FPS mode, protect the 16.7 ms
    // frame budget. The old fixed 26 ms threshold degraded even intentionally capped 30 FPS.
    val targetFrameMs = if (sim.input.highFpsLevel == 0) 33.33f else 16.67f
    val slowThresholdMs = targetFrameMs * 1.15f
    val fastThresholdMs = targetFrameMs * 1.04f

    if (emaFrameMs > slowThresholdMs) {
      stableFastFrames = 0
      shadowUpdateIntervalFrames =
        when {
          emaFrameMs > targetFrameMs * 1.70f -> 6
          emaFrameMs > targetFrameMs * 1.40f -> 5
          else -> 4
        }

      val severeSlowdown = emaFrameMs > targetFrameMs * 1.70f
      val resolutionStep = if (severeSlowdown) 0.07f else 0.04f
      updateDynamicResolutionScale(currentDynamicResScale - resolutionStep)

      val minLod =
        when {
          currentAdaptiveTier == AdaptivePerformanceTier.LOW -> 0.70f
          severeSlowdown -> 0.76f
          else -> 0.82f
        }
      adaptiveLodScale = (adaptiveLodScale - 0.05f).coerceAtLeast(minLod)
    } else if (emaFrameMs < fastThresholdMs) {
      stableFastFrames += 30
      if (stableFastFrames >= 90) {
        stableFastFrames = 0
        updateDynamicResolutionScale(currentDynamicResScale + 0.02f)
        adaptiveLodScale = (adaptiveLodScale + 0.03f).coerceAtMost(1.0f)
        shadowUpdateIntervalFrames =
          if (currentAdaptiveTier == AdaptivePerformanceTier.LOW) 4 else 2
      }
    } else {
      stableFastFrames = 0
      shadowUpdateIntervalFrames =
        if (currentAdaptiveTier == AdaptivePerformanceTier.LOW) 4 else 2
    }
  }

  private fun setFrustumPlane(idx: Int, a: Float, b: Float, c: Float, d: Float) {
    val len = kotlin.math.sqrt((a * a + b * b + c * c).toDouble()).toFloat().coerceAtLeast(1e-6f)
    val inv = 1f / len
    val base = idx * 4
    frustumPlanes[base] = a * inv
    frustumPlanes[base + 1] = b * inv
    frustumPlanes[base + 2] = c * inv
    frustumPlanes[base + 3] = d * inv
  }

  private fun extractFrustumPlanes(m: FloatArray) {
    // Column-major OpenGL VP matrix (Gribb-Hartmann plane extraction)
    // Left:   row3 + row0
    setFrustumPlane(0, m[3] + m[0], m[7] + m[4], m[11] + m[8], m[15] + m[12])
    // Right:  row3 - row0
    setFrustumPlane(1, m[3] - m[0], m[7] - m[4], m[11] - m[8], m[15] - m[12])
    // Bottom: row3 + row1
    setFrustumPlane(2, m[3] + m[1], m[7] + m[5], m[11] + m[9], m[15] + m[13])
    // Top:    row3 - row1
    setFrustumPlane(3, m[3] - m[1], m[7] - m[5], m[11] - m[9], m[15] - m[13])
    // Near:   row3 + row2
    setFrustumPlane(4, m[3] + m[2], m[7] + m[6], m[11] + m[10], m[15] + m[14])
    // Far:    row3 - row2
    setFrustumPlane(5, m[3] - m[2], m[7] - m[6], m[11] - m[10], m[15] - m[14])
  }

  private fun isSphereInFrustum(x: Float, y: Float, z: Float, radius: Float): Boolean {
    var i = 0
    while (i < 24) {
      val dist =
        frustumPlanes[i] * x +
          frustumPlanes[i + 1] * y +
          frustumPlanes[i + 2] * z +
          frustumPlanes[i + 3]
      if (dist < -radius) return false
      i += 4
    }
    return true
  }

  private fun distSqToCam(x: Float, z: Float): Float {
    val dx = x - sim.camPos.x
    val dz = z - sim.camPos.z
    return dx * dx + dz * dz
  }

  private fun drawGroundGrassTufts(
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
    uAlpha: Int,
    uWind: Int,
    uUseBaseTex: Int,
    uBaseTex: Int,
  ) {
    if (sim.dropPhase == DropPhase.AIRPLANE || sim.camPos.y > 46f) return
    if (sim.input.graphicsQualityLevel == 0 || emaFrameMs > 28.0f) return
    val grassPatchModel = grassGlbModels[GrassGlbGpuModel.normalizeKey(GrassGlbGpuModel.GRASS_PATCH_GLB_ASSET)]
    val grassChunksModel = grassGlbModels[GrassGlbGpuModel.normalizeKey(GrassGlbGpuModel.SIMPLE_GRASS_CHUNKS_GLB_ASSET)]
    if (grassPatchModel == null && grassChunksModel == null) return

    val maxDist =
      when (sim.input.graphicsQualityLevel) {
        0 -> 20f
        1 -> 28f
        else -> 36f
      } * adaptiveLodScale
    val maxDistSq = maxDist * maxDist
    val camX = sim.camPos.x
    val camZ = sim.camPos.z
    val lookDx = sim.camLookAt.x - camX
    val lookDz = sim.camLookAt.z - camZ
    val lookLen = hypot(lookDx, lookDz).coerceAtLeast(0.001f)
    val fwdX = lookDx / lookLen
    val fwdZ = lookDz / lookLen
    val isIndia = sim.activeMapId == GameMapId.INDIA
    if (grassCacheMapId != sim.activeMapId) {
      grassCacheMapId = sim.activeMapId
      grassPatchElevCache.clear()
      grassChunkElevCache.clear()
    }

    // Pass 1: Lush grass + reed patches from grass.glb (cached per-cell so zero repeated heightfield scans!)
    if (grassPatchModel != null && grassPatchModel.variantCount > 0) {
      val cellStep = 7.4f
      val patchDist = (maxDist * 0.82f).coerceAtLeast(16f)
      val patchDistSq = patchDist * patchDist
      val cxMin = kotlin.math.floor((camX - patchDist) / cellStep).toInt()
      val cxMax = kotlin.math.ceil((camX + patchDist) / cellStep).toInt()
      val czMin = kotlin.math.floor((camZ - patchDist) / cellStep).toInt()
      val czMax = kotlin.math.ceil((camZ + patchDist) / cellStep).toInt()

      grassPatchModel.beginBatch(
        uMaterialType = uMaterialType,
        uEmissive = uEmissive,
        uMetallic = uMetallic,
        uAlpha = uAlpha,
        uBaseTex = uBaseTex,
      )
      GLES20.glUniform1f(uWind, -0.32f)

      var patchDrawn = 0
      val maxPatches = ((if (sim.input.graphicsQualityLevel == 1) 4 else 6) * adaptiveLodScale).toInt().coerceAtLeast(3)
      patchLoop@ for (ix in cxMin..cxMax) {
        for (iz in czMin..czMax) {
          if (patchDrawn >= maxPatches) break@patchLoop
          val h1 = cellHash(ix, iz, 19)
          if (h1 < 0.34f) continue
          val h2 = cellHash(ix, iz, 41)
          val h3 = cellHash(ix, iz, 83)
          val gx = (ix + 0.14f + h2 * 0.72f) * cellStep
          val gz = (iz + 0.14f + h3 * 0.72f) * cellStep

          val dx = gx - camX
          val dz = gz - camZ
          val dSq = dx * dx + dz * dz
          if (dSq > patchDistSq || dSq < 0.25f) continue
          val activeCar = sim.activeVehicle
          if (activeCar != null) {
            val cdx = gx - activeCar.x
            val cdz = gz - activeCar.z
            if (cdx * cdx + cdz * cdz < 13.5f) continue
          }
          val dist = kotlin.math.sqrt(dSq)
          if (dist > 7.5f && (dx * fwdX + dz * fwdZ) / dist < 0.24f) continue

          val cellKey = (ix.toLong() shl 32) xor (iz.toLong() and 0xFFFFFFFFL)
          val cachedElev = grassPatchElevCache[cellKey]
          val elev =
            if (cachedElev != null) {
              cachedElev
            } else {
              val computed =
                if (gx < -300f || gx > 300f || gz < -300f || gz > 300f) {
                  Float.NaN
                } else if (TerrainHeightfield.signedCoastDistance(gx, gz) > -2.4f) {
                  Float.NaN
                } else {
                  val e = TerrainHeightfield.elevationAt(gx, gz)
                  if (e < 0.30f || (isIndia && gz < -165f && e > 5.8f) || TerrainHeightfield.distanceToFlatInfrastructure(gx, gz) < 1.8f) {
                    Float.NaN
                  } else {
                    TerrainHeightfield.normalAt(gx, gz, grassNormalBuf)
                    if (grassNormalBuf[1] < 0.70f) Float.NaN else e
                  }
                }
              grassPatchElevCache[cellKey] = computed
              computed
            }
          if (elev.isNaN()) continue

          val yaw = h2 * 360f
          val s = 0.85f + h3 * 0.40f
          Matrix.setIdentityM(modelMat, 0)
          Matrix.translateM(modelMat, 0, gx, elev - 0.05f, gz)
          Matrix.rotateM(modelMat, 0, yaw, 0f, 1f, 0f)
          Matrix.scaleM(modelMat, 0, s, s, s)
          grassPatchModel.drawVariantInBatch(
            variantIndex = 0,
            modelMatrix = modelMat,
            uModel = uModel,
            uBaseColor = uBaseColor,
            uRoughness = uRoughness,
            uUseBaseTex = uUseBaseTex,
          )
          patchDrawn++
        }
      }
      grassPatchModel.endBatch(uUseBaseTex)
      GLES20.glUniform1f(uWind, 0f)
    }

    // Pass 2: Cached 3D grass chunk variants from simple_grass_chunks-1.glb (smooth density over real textured ground!)
    val skipChunkGrass = isEmulator && (emaFrameMs > 24f || adaptiveLodScale < 0.72f)
    if (!skipChunkGrass && grassChunksModel != null && grassChunksModel.variantCount > 0) {
      val isNextera = !isIndia
      val cellStep = if (isNextera) 4.4f else 4.6f
      val chunkDist = (maxDist * 0.78f).coerceAtLeast(16f)
      val chunkDistSq = chunkDist * chunkDist
      val cxMin = kotlin.math.floor((camX - chunkDist) / cellStep).toInt()
      val cxMax = kotlin.math.ceil((camX + chunkDist) / cellStep).toInt()
      val czMin = kotlin.math.floor((camZ - chunkDist) / cellStep).toInt()
      val czMax = kotlin.math.ceil((camZ + chunkDist) / cellStep).toInt()
      val variantCount = grassChunksModel.variantCount
      val boundLimit = if (isNextera) 545f else 300f
      val skipThresh = if (isNextera) 0.22f else 0.28f
      val minElev = if (isNextera) 0.02f else 0.30f
      val infraPad = if (isNextera) 1.0f else 1.5f

      grassChunksModel.beginBatch(
        uMaterialType = uMaterialType,
        uEmissive = uEmissive,
        uMetallic = uMetallic,
        uAlpha = uAlpha,
        uBaseTex = uBaseTex,
      )
      GLES20.glUniform1f(uWind, -0.38f)

      var chunksDrawn = 0
      val baseMax = if (isNextera) {
        if (sim.input.graphicsQualityLevel == 1) 8 else 14
      } else {
        if (sim.input.graphicsQualityLevel == 1) 6 else 12
      }
      val maxChunks = (baseMax * adaptiveLodScale).toInt().coerceAtLeast(4)
      chunkLoop@ for (ix in cxMin..cxMax) {
        for (iz in czMin..czMax) {
          if (chunksDrawn >= maxChunks) break@chunkLoop
          val h1 = cellHash(ix, iz, 13)
          if (h1 < skipThresh) continue
          val h2 = cellHash(ix, iz, 37)
          val h3 = cellHash(ix, iz, 73)
          val h4 = cellHash(ix, iz, 107)
          val gx = (ix + 0.12f + h2 * 0.76f) * cellStep
          val gz = (iz + 0.12f + h3 * 0.76f) * cellStep

          val dx = gx - camX
          val dz = gz - camZ
          val dSq = dx * dx + dz * dz
          if (dSq > chunkDistSq || dSq < 0.25f) continue
          val activeCar = sim.activeVehicle
          if (activeCar != null) {
            val cdx = gx - activeCar.x
            val cdz = gz - activeCar.z
            if (cdx * cdx + cdz * cdz < 13.5f) continue
          }
          val dist = kotlin.math.sqrt(dSq)
          if (dist > 7.5f && (dx * fwdX + dz * fwdZ) / dist < 0.22f) continue

          val cellKey = (ix.toLong() shl 32) xor (iz.toLong() and 0xFFFFFFFFL)
          val cachedElev = grassChunkElevCache[cellKey]
          val elev =
            if (cachedElev != null) {
              cachedElev
            } else {
              val computed =
                if (gx < -boundLimit || gx > boundLimit || gz < -boundLimit || gz > boundLimit) {
                  Float.NaN
                } else if (TerrainHeightfield.signedCoastDistance(gx, gz) > -1.8f) {
                  Float.NaN
                } else {
                  val e = TerrainHeightfield.elevationAt(gx, gz)
                  if (e < minElev || (isIndia && gz < -165f && e > 5.8f) || TerrainHeightfield.distanceToFlatInfrastructure(gx, gz) < infraPad) {
                    Float.NaN
                  } else {
                    TerrainHeightfield.normalAt(gx, gz, grassNormalBuf)
                    if (grassNormalBuf[1] < 0.68f) Float.NaN else e
                  }
                }
              grassChunkElevCache[cellKey] = computed
              computed
            }
          if (elev.isNaN()) continue

          val variantIdx = ((h4 * variantCount).toInt()).coerceIn(0, variantCount - 1)
          val yaw = h2 * 360f
          val s = if (isNextera) 1.05f + h3 * 0.72f else 0.90f + h3 * 0.55f
          Matrix.setIdentityM(modelMat, 0)
          Matrix.translateM(modelMat, 0, gx, elev - 0.04f, gz)
          Matrix.rotateM(modelMat, 0, yaw, 0f, 1f, 0f)
          Matrix.scaleM(modelMat, 0, s, s, s)
          grassChunksModel.drawVariantInBatch(
            variantIndex = variantIdx,
            modelMatrix = modelMat,
            uModel = uModel,
            uBaseColor = uBaseColor,
            uRoughness = uRoughness,
            uUseBaseTex = uUseBaseTex,
          )
          chunksDrawn++
        }
      }
      grassChunksModel.endBatch(uUseBaseTex)
      GLES20.glUniform1f(uWind, 0f)
    }
  }

  private fun cellHash(ix: Int, iz: Int, seed: Int): Float {
    var n = ix * 374761393 + iz * 668265263 + seed * 1442695041
    n = (n xor (n ushr 13)) * 1274126177
    n = n xor (n ushr 16)
    return ((n and 0x7FFF).toFloat()) / 32767f
  }

  private fun setVec3(dst: FloatArray, x: Float, y: Float, z: Float) {
    dst[0] = x
    dst[1] = y
    dst[2] = z
  }
}
