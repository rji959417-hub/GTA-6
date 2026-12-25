package com.example.game.state

import com.example.game.audio.AudioFrameState
import com.example.game.audio.CombatSfxEvent
import com.example.game.audio.PositionalFootstepActor
import com.example.game.audio.PositionalVehicleActor
import com.example.game.math.AabbCollider
import com.example.game.math.CircleCollider
import com.example.game.math.CollisionSolver
import com.example.game.math.Vec3
import com.example.game.math.angleBetweenXZ
import com.example.game.math.lerpAngleRad
import com.example.game.math.normalizeAngleRad
import com.example.game.world.HouseSpec
import com.example.game.world.ModularHouseSystem
import com.example.game.world.RampAxis
import com.example.game.world.TerrainHeightfield
import com.example.game.world.WorldBuilder
import com.example.game.world.WorldData
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.random.Random

// Free Fire third-person in-game camera tuning constants (H = character height = 1.34 m).
// Edit these four constants to tune camera distance, height, look-at point, and shoulder offset.
const val HERO_HEIGHT_M: Float = 1.34f
const val CAMERA_DISTANCE_H: Float = 1.85f
const val CAMERA_HEIGHT_H: Float = 1.25f
const val LOOK_AT_HEIGHT_H: Float = 0.85f
const val SHOULDER_OFFSET_H: Float = 0.2f
const val CAM_VERTICAL_FOV_DEG: Float = 60f

const val CAM_DISTANCE_H_MULT: Float = CAMERA_DISTANCE_H
const val CAM_HEIGHT_H_MULT: Float = CAMERA_HEIGHT_H
const val CAM_LOOK_AT_HEIGHT_H_MULT: Float = LOOK_AT_HEIGHT_H
const val CAM_THIRD_PERSON_DISTANCE_M: Float = HERO_HEIGHT_M * CAMERA_DISTANCE_H
const val CAM_THIRD_PERSON_HEIGHT_M: Float = HERO_HEIGHT_M * CAMERA_HEIGHT_H
const val CAM_THIRD_PERSON_LOOK_AT_HEIGHT_M: Float = HERO_HEIGHT_M * LOOK_AT_HEIGHT_H
const val CAM_THIRD_PERSON_SHOULDER_OFFSET_M: Float = HERO_HEIGHT_M * SHOULDER_OFFSET_H
val CAM_THIRD_PERSON_DEFAULT_PITCH_RAD: Float =
  asin(
    ((CAMERA_HEIGHT_H - LOOK_AT_HEIGHT_H) / CAMERA_DISTANCE_H.coerceAtLeast(0.5f))
      .coerceIn(-0.85f, 0.85f),
  )

// Enemy aim lock, head-zone, and drag-headshot constants
const val ENEMY_CHEST_AIM_Y: Float = 0.94f
const val ENEMY_HEAD_ZONE_MIN_Y: Float = 1.24f
const val ENEMY_HEAD_AIM_Y: Float = 1.48f
const val DRAG_HEADSHOT_MIN_STEP_PX: Float = 2.6f
const val DRAG_HEADSHOT_THRESHOLD: Float = 0.55f
const val MIN_PLAYER_HEADSHOT_DAMAGE: Float = 105f
const val FRAG_GRENADE_MAX_RANGE_M: Float = 30.0f
const val MAX_COMBAT_RANGE_M: Float = 70.0f
const val FRAG_GRENADE_GRAVITY: Float = 14.5f
const val FRAG_GRENADE_THROW_ANIM_SEC: Float = 1.78f

class GameSimulation(var world: WorldData) {
  val input = InputState()

  @Volatile
  var activeMapId: GameMapId =
    when {
      world.houses.any { it.id.startsWith("india_") } -> GameMapId.INDIA
      else -> GameMapId.NEXTERA
    }
  @Volatile var worldVersion: Int = 0
  @Volatile
  var modularHouses: List<ModularHouseSystem.PlacedModularHouse> = emptyList()
    private set
  @Volatile
  var replacedGlbHouseIds: Set<String> = emptySet()
    private set
  private val activeModularHouseIds = LinkedHashSet<String>()
  @Volatile
  var activeModularHouses: List<ModularHouseSystem.PlacedModularHouse> = emptyList()
    private set
  @Volatile
  var activeAabbColliders: List<AabbCollider> = world.aabbColliders
    private set
  private val spawnedModularLootIds = HashSet<String>()

  @Volatile var isPlaying: Boolean = false
  @Volatile var isPaused: Boolean = false
  @Volatile var isGunShopOpen: Boolean = false
  @Volatile var isStyleShopOpen: Boolean = false
  @Volatile var isProfileScreenOpen: Boolean = false
  @Volatile var timePreset: TimeOfDayPreset = TimeOfDayPreset.DAYLIGHT
  @Volatile var cameraMode: CameraDistanceMode = CameraDistanceMode.STANDARD
  @Volatile var vehicleCameraMode: VehicleCameraMode = VehicleCameraMode.EXTERIOR
  @Volatile private var snapVehicleCamera: Boolean = false

  var onCombatSfx: ((CombatSfxEvent) -> Unit)? = null
  var onEconomyChanged: (() -> Unit)? = null
  var onGunshotAudio: ((weapon: WeaponType, isPlayer: Boolean, x: Float, y: Float, z: Float) -> Unit)? = null
  var onReloadStartAudio: ((weapon: WeaponType, reloadDurationSec: Float) -> Unit)? = null
  var onReloadStopAudio: (() -> Unit)? = null
  var onWaterSplashAudio: ((fallSpeed: Float, isPlayer: Boolean, x: Float, y: Float, z: Float) -> Unit)? = null
  var onEngineRevAudio: ((isPlayer: Boolean, x: Float, y: Float, z: Float, bypassCooldown: Boolean) -> Unit)? = null
  var onCarHornAudio: ((isPlayer: Boolean, x: Float, y: Float, z: Float) -> Unit)? = null
  var onPlayerFootstepAudio: ((x: Float, y: Float, z: Float, isLeftFoot: Boolean, speedNorm: Float, isSprinting: Boolean, isCrouching: Boolean, isProne: Boolean) -> Unit)? = null
  private var lastFootstepStrikeIndex: Int = Int.MIN_VALUE
  private var prevPlayerInWaterForAudio: Boolean = false
  private var prevVehicleInWaterId: String? = null
  private var prevAccelHeldForRev: Boolean = false

  // Player kinematic & survival state
  var playerX: Float = world.playerSpawnX
  var playerY: Float = 0f
  var playerZ: Float = world.playerSpawnZ
  var playerVelY: Float = 0f
  var playerYawRad: Float = world.playerSpawnYaw
  var playerWalkCycle: Float = 0f
  var playerSpeedNorm: Float = 0f
  val isPlayerSprinting: Boolean
    get() =
      !isPlayerKnockedDown &&
        !isSitting &&
        !isProne &&
        proneProgress < 0.3f &&
        !isScoped &&
        activeAttackMove == null &&
        (input.sprintHeld || input.autoSprint || mapAutoSprintTarget != null) &&
        playerSpeedNorm > 0.62f
  var playerArmReachNorm: Float = 0f
  var isGrounded: Boolean = true
  var isSwimming: Boolean = false

  // Health, economy, sitting, scope, weapons & street combat state
  var playerHealth: Float = PLAYER_MAX_HP
  var playerCash: Int = 1200
  var wantedLevel: Int = 0
  private var wantedDecaySec: Float = 0f
  private var regenCooldownSec: Float = 0f

  var isSitting: Boolean = false
  var sitProgress: Float = 0f
  var isProne: Boolean = false
  var proneProgress: Float = 0f
  var isScoped: Boolean = false
  var activeEmoteType: EmoteType = EmoteType.NONE
  var activeEmoteTimerSec: Float = 0f
  var selectedEmoteType: EmoteType = EmoteType.SALUTE

  var heroPresetIndex: Int = 0
  @Volatile var selectedHeroModel: HeroCharacterModel = HeroCharacterModel.CLASSIC_GLB
  var lobbyDropZone: LobbyDropZone = LobbyDropZone.FULL_WORLD
  var indiaDropZone: IndiaDropZone = IndiaDropZone.INDIA_FULL
  var lobbyHeroYawRad: Float = 0f
  val lobbySquadMembers = mutableListOf<LobbySquadMember>()
  private val remotePlayerPoses = linkedMapOf<String, RemotePlayerPose>()

  var equippedWeapon: WeaponType = WeaponType.FISTS
  val ownedWeapons = linkedSetOf(*WeaponType.entries.toTypedArray())
  private val purchasedWeapons = linkedSetOf(*WeaponType.entries.toTypedArray())
  private val matchStarterWeapons = linkedSetOf<WeaponType>()
  var primarySlotWeapon: WeaponType? = WeaponType.AK47
  var secondarySlotWeapon: WeaponType? = WeaponType.MP5
  private var lastActiveFirearmSlotIndex: Int = 0
  var nearbyGunShop: Boolean = false
  var nearbyFriendCandidate: PedestrianRuntimeState? = null

  // Free Fire Loot, Backpack (Max 8 slots) & Level 3 / Level 4 Armor state
  @Volatile var isBagOpen: Boolean = false
  val worldLootItems = mutableListOf<WorldLootItem>()
  val bagItems = mutableListOf<BagItem>()
  val glooWalls = mutableListOf<GlooWallState>()
  var playerReserveGlooWalls: Int = 2
  var isHoldingGlooWall: Boolean = false
  var playerVestLevel: Int = 0
  var playerVestDurability: Float = 0f
  var playerHelmetLevel: Int = 0
  var playerHelmetDurability: Float = 0f
  var nearbyLootLabel: String? = null
  private var bagFullBannerCooldownSec: Float = 0f
  private var lootUidSeq: Int = 0
  private var glooUidSeq: Int = 0
  private var lootRespawnTimerSec: Float = 0f

  var activeAttackMove: CombatMoveType? = null
  var attackTimerSec: Float = 0f
  private var hasAppliedAttackHit: Boolean = false
  private var punchComboIdx: Int = 0
  private var kickComboIdx: Int = 0
  private var comboWindowSec: Float = 0f

  private var weaponCooldownSec: Float = 0f
  private var weaponAimTimerSec: Float = 0f
  private var muzzleFlashTimerSec: Float = 0f
  var playerAimPitchRad: Float = 0f
  var npcDefeatedCount: Int = 0

  // Magazine ammo, reload progress & sniper hold-to-scope state
  val weaponMagAmmo = mutableMapOf<WeaponType, Int>()
  var isReloading: Boolean = false
  private var reloadElapsedSec: Float = 0f
  private var reloadTotalSec: Float = 0.01f
  var sniperHoldScoping: Boolean = false
  var playerReserveAmmo: Int = 60
  var playerAttachmentTier: Int = 0
  private var autoPickupCooldownSec: Float = 0f

  // Frag grenades & Single/Double throwable state
  var playerReserveFragGrenades: Int = 2
  var isHoldingFragGrenade: Boolean = false
  var grenadeThrowAnimTimerSec: Float = 0f
  @Volatile var lastFragHandWorldX: Float = Float.NaN
  @Volatile var lastFragHandWorldY: Float = Float.NaN
  @Volatile var lastFragHandWorldZ: Float = Float.NaN
  var selectedSingleThrowableIsFrag: Boolean = false
  val fragGrenades = mutableListOf<FragGrenadeState>()

  // Free camera temporary look offset (returns smoothly when released)
  var freeLookOffsetYawRad: Float = 0f
  var freeLookOffsetPitchRad: Float = 0f

  // Elimination, Knock-Down, 5s Squad Revive & Killer Spectate
  var onReviveRemotePeer: ((String) -> Unit)? = null
  @Volatile var isPlayerKnockedDown: Boolean = false
  @Volatile var isPlayerEliminated: Boolean = false
  @Volatile var isMatchWon: Boolean = false
  @Volatile var isSpectatingKiller: Boolean = false
  var playerFallProgress: Float = 0f
  var playerKnockBleedoutSec: Float = 0f
  var allyRevivingPlayerId: String? = null
  var allyRevivingPlayerName: String? = null
  var allyReviveElapsedSec: Float = 0f
  var nearbyKnockedFriendId: String? = null
  var nearbyKnockedFriendName: String? = null
  var revivingFriendId: String? = null
  var reviveElapsedSec: Float = 0f
  val reviveDurationSec: Float = 5.0f
  private var spectatedKillerPedId: String? = null
  private var eliminatedByName: String? = null
  private var eliminatedByWeapon: WeaponType = WeaponType.FISTS
  private var lastAttackerPedId: String? = null
  private var lastAttackerName: String? = null
  private var lastAttackerWeapon: WeaponType = WeaponType.FISTS
  private var lastAttackerTimerSec: Float = 0f
  private var matchElapsedSec: Float = 0f
  private var nextAutoZoneShrinkSec: Float = 45f
  var playtimeCoinAccumulatorSec: Float = 0f
  private var matchStartKoCount: Int = 0
  private var lastMatchCoinsEarned: Int = 0
  private var matchCoinsAwarded: Boolean = false

  // Lobby Customization Store (Clothes, Hair Styles, Pants, Gun Paint, Car Skins)
  var equippedCloth: ClothStyle = ClothStyle.PRESET_DEFAULT
  val ownedCloths = linkedSetOf(ClothStyle.PRESET_DEFAULT)
  var equippedHair: HairCustomization = HairCustomization.PRESET_DEFAULT
  val ownedHairs = linkedSetOf(HairCustomization.PRESET_DEFAULT)
  var equippedPants: PantsStyle = PantsStyle.PRESET_DEFAULT
  val ownedPants = linkedSetOf(PantsStyle.PRESET_DEFAULT)
  var equippedGunSkin: GunSkin = GunSkin.STANDARD_STEEL
  val ownedGunSkins = linkedSetOf(GunSkin.STANDARD_STEEL)
  var equippedCarSkin: CarSkin = CarSkin.FACTORY_DEFAULT
  val ownedCarSkins = linkedSetOf(CarSkin.FACTORY_DEFAULT)
  var armoryState: ArmoryPersistedState = ArmoryPersistedState()
    private set
  var activeArmoryModifiers: ArmoryCombatModifiers = recomputeArmoryModifiersFor(armoryState)
    private set
  val showGunInLobby: Boolean
    get() = armoryState.showGunInLobby
  @Volatile var armoryPreviewMode: ArmoryPreviewMode = ArmoryPreviewMode.GUN_ONLY
  @Volatile var armoryPreviewWeapon: WeaponType? = null
  @Volatile var armoryPreviewYawOffsetRad: Float = 0f
  @Volatile var armoryPreviewAuraHex: Long = 0xFF28D5FFL

  private var lastHitBanner: String? = null
  private var hitBannerTimerSec: Float = 0f
  var hitmarkerFlashSec: Float = 0f
  var lastHitDamage: Int = 0
  var lastHitZone: HitZone = HitZone.NONE
  var lastHitArmorAbsorbed: Boolean = false
  var playerDamageDealt: Int = 0
  var lastKillFeedText: String? = null
  var lastKillFeedTimerSec: Float = 0f
  var lastKillWasHeadshot: Boolean = false
  var killCrestTimerSec: Float = 0f
  val killCrestDurationSec: Float = 1.85f
  var killCrestWasHeadshot: Boolean = false
  var killCrestSeq: Int = 0
  var killCrestTargetName: String? = null
  @Volatile var viewportAspect: Float = 16f / 9f
  private var fireDragUpIntensity: Float = 0f
  private var fireDragActiveTimerSec: Float = 0f
  var crosshairOnTarget: Boolean = false
  var crosshairOnHead: Boolean = false

  private data class DamagePopupRuntime(
    val id: Long,
    val amount: Int,
    val isHeadshot: Boolean,
    val armorAbsorbed: Boolean,
    val isKillBlow: Boolean,
    val worldX: Float,
    val worldY: Float,
    val worldZ: Float,
    val jitterX: Float,
    var ageSec: Float = 0f,
    val durationSec: Float = 0.88f,
  )

  private val activeDamagePopups = mutableListOf<DamagePopupRuntime>()
  private var damagePopupSeq: Long = 0L

  val bulletProjectiles = mutableListOf<BulletProjectileState>()
  val hitSparks = mutableListOf<HitSparkState>()
  val gunshotAlertMarkers = mutableListOf<GunshotAlertMarker>()
  val skydiveSmokePuffs = mutableListOf<SkydiveSmokePuff>()
  @Volatile var isSkydiveDiving: Boolean = false
  @Volatile var skydiveDiveBlend: Float = 0f
  private var skydiveSmokeSpawnAccumSec: Float = 0f
  private var skydiveSmokeFootSign: Float = 1f

  val attackProgress: Float
    get() = activeAttackMove?.let { (attackTimerSec / it.durationSec).coerceIn(0f, 1f) } ?: 0f

  val aimNorm: Float
    get() =
      when {
        equippedWeapon == WeaponType.FISTS || isSitting || isSwimming -> 0f
        isScoped -> 1f
        weaponAimTimerSec > 0f -> (weaponAimTimerSec / 0.22f).coerceIn(0f, 1f)
        else -> 0f
      }

  val muzzleFlashNorm: Float
    get() = (muzzleFlashTimerSec / 0.08f).coerceIn(0f, 1f)

  // PUBG-style Parkour (Ledge Grab / Climb / Vault) & Rooftop Drop Reactions
  var activeParkour: ParkourSequenceState? = null
  var nearbyParkourLabel: String? = null
  private var nearbyParkourCandidate: ParkourSequenceState? = null
  var activeLandingReaction: LandingReactionType? = null
  private var landingReactionTimerSec: Float = 0f
  private var landingReactionDurationSec: Float = 0.01f
  var airborneFallNorm: Float = 0f
  var jumpAnimNorm: Float = 0f
  var jumpVelYNorm: Float = 0f
  var jumpLegLeadSign: Float = 1f
  var turnBankNorm: Float = 0f
  private var airPeakY: Float = 0f
  private var airStartY: Float = 0f
  private var airborneLaunchVx: Float = 0f
  private var airborneLaunchVz: Float = 0f
  private var camLandingDipY: Float = 0f
  private var camImpactShake: Float = 0f

  val parkourProgress: Float
    get() = activeParkour?.let { (it.elapsedSec / it.durationSec).coerceIn(0f, 1f) } ?: 0f

  val landingReactionProgress: Float
    get() =
      if (activeLandingReaction != null && landingReactionDurationSec > 0.001f) {
        (1f - landingReactionTimerSec / landingReactionDurationSec).coerceIn(0f, 1f)
      } else {
        0f
      }

  // PUBG/CODM-style Airplane Drop, Intro Cutscene & Parachute State
  var dropPhase: DropPhase = DropPhase.GROUND
  var dropIntroPhase: DropIntroPhase = DropIntroPhase.NONE
  var dropIntroProgress: Float = 1f
  var dropIntroElapsedSec: Float = 0f
  private var dropIntroSkipped: Boolean = false
  var planeTimerSec: Float = 0f
  var planeX: Float = -52f
  var planeY: Float = 300f
  var planeZ: Float = -20f
  var planeYawRad: Float = 1.42f
  var planeRouteStartX: Float = 0f
  var planeRouteStartZ: Float = 0f
  var planeRouteEndX: Float = 0f
  var planeRouteEndZ: Float = 0f
  var planeActiveInSky: Boolean = false
  private var lastPlaneYawRad: Float? = null
  private var planeCruiseSpeed: Float = 36.0f
  private var horizVelX: Float = 0f
  private var horizVelZ: Float = 0f
  var stillInCabinCount: Int = 0
  private var planeFlightElapsedSec: Float = 0f
  private var cabinEjectAccumSec: Float = 0f
  var activeLaunchEvent: MatchLaunchEvent? = null
  var launchEventTimerSec: Float = 0f
  val planeEjectedDivers: MutableList<PlaneEjectedDiver> = mutableListOf()

  var vehicles: List<VehicleRuntimeState> = createVehiclesFromWorld(world)
    private set

  var boats: List<BoatRuntimeState> = createBoatsFromWorld(world)
    private set

  var pedestrians: List<PedestrianRuntimeState> = createPedestriansFromWorld(world)
    private set

  var interactiveDoors: List<InteractiveDoorRuntimeState> = createDoorsFromWorld(world)
    private set
  var nearbyDoor: InteractiveDoorRuntimeState? = null

  val ejectedNpcs = mutableListOf<EjectedNpcState>()
  var activeCarjack: CarjackSequenceState? = null
  val policeCars = mutableListOf<VehicleRuntimeState>()
  val policeOfficers = mutableListOf<PedestrianRuntimeState>()
  var policeChaseActive: Boolean = false
  var policeNearestDistMeters: Int = 0
  var activePoliceCapture: PoliceCaptureSequenceState? = null
  private var policeUnitSeq: Int = 0
  var policeDispatchDelaySec: Float = 0f
  var isPoliceDispatchPending: Boolean = false
  var policeSearchBlinkSec: Float = 0f
  private var policeAlertStarCooldownSec: Float = 0f
  private var policeBackupSpawnTimerSec: Float = 0f

  // Free Fire Exact Speed, Skills, 8x8 Grid, Safe Zone & Map Auto-Sprint
  var skillKellyEnabled: Boolean = false
  var skillAlokEnabled: Boolean = false
  var skillJosephEnabled: Boolean = false
  var skillKellyCooldownSec: Float = 0f
  var skillAlokActiveSec: Float = 0f
  var skillAlokCooldownSec: Float = 0f
  var skillJosephCooldownSec: Float = 0f
  var distanceRunMeters: Int = 0
    private set
  private var distanceRunAccum: Float = 0f
  var safeZoneCenterX: Float = 0f
    private set
  var safeZoneCenterZ: Float = 0f
    private set
  var safeZoneRadius: Float = 240f
    private set
  var safeZoneStage: Int = 0
    private set
  var mapAutoSprintTarget: Pair<Float, Float>? = null
    private set
  val playerTrailHistory = mutableListOf<Pair<Float, Float>>()

  init {
    TerrainHeightfield.activeMap = activeMapId
    initModularHousesForMap()
    populateHouseLoot()
    resetPoliceSystem()
    playerTrailHistory += Pair(playerX, playerZ)
  }

  fun currentSpeedBonusMultiplier(): Float {
    var bonus = equippedWeapon.moveSpeedMult
    if (skillKellyEnabled) bonus += 0.06f
    if (skillAlokEnabled || skillAlokActiveSec > 0f) bonus += 0.15f
    if (skillJosephEnabled) bonus += 0.15f
    if (equippedWeapon != WeaponType.FISTS) {
      bonus *= activeArmoryModifiers.moveSpeedMult
    }
    return bonus
  }

  fun currentBaseSprintSpeedMps(): Float = 3.5f * currentSpeedBonusMultiplier()

  fun currentWalkSpeedMps(): Float = 2.3f * currentSpeedBonusMultiplier()

  fun currentGridCellLabel(wx: Float = playerX, wz: Float = playerZ): String {
    val colIdx = (((wx + 240f) / 480f) * 8f).toInt().coerceIn(0, 7)
    val rowIdx = (((wz + 240f) / 480f) * 8f).toInt().coerceIn(0, 7)
    val colChar = ('A'.code + colIdx).toChar()
    return "$colChar${rowIdx + 1}"
  }

  @Synchronized
  fun toggleSkillKelly(): Boolean {
    skillKellyEnabled = !skillKellyEnabled
    if (skillKellyEnabled) skillKellyCooldownSec = 4.0f
    showBanner("KELLY +6% SPRINT: ${if (skillKellyEnabled) "ON" else "OFF"} (${String.format(java.util.Locale.US, "%.2f", currentBaseSprintSpeedMps())} m/s)")
    return skillKellyEnabled
  }

  @Synchronized
  fun toggleSkillAlok(): Boolean {
    skillAlokEnabled = !skillAlokEnabled
    if (skillAlokEnabled) {
      skillAlokActiveSec = 5.0f
      skillAlokCooldownSec = 15.0f
    } else {
      skillAlokActiveSec = 0f
    }
    showBanner("DJ ALOK +15% AURA: ${if (skillAlokEnabled) "ON" else "OFF"} (${String.format(java.util.Locale.US, "%.2f", currentBaseSprintSpeedMps())} m/s)")
    return skillAlokEnabled
  }

  @Synchronized
  fun toggleSkillJoseph(): Boolean {
    skillJosephEnabled = !skillJosephEnabled
    if (skillJosephEnabled) skillJosephCooldownSec = 6.0f
    showBanner("JOSEPH +15% BOOST: ${if (skillJosephEnabled) "ON" else "OFF"} (${String.format(java.util.Locale.US, "%.2f", currentBaseSprintSpeedMps())} m/s)")
    return skillJosephEnabled
  }

  @Synchronized
  fun activateSkillAlok(): Boolean {
    if (!isPlaying || isPlayerEliminated) return false
    if (skillAlokCooldownSec > 0f) {
      showBanner("ALOK COOLDOWN · ${kotlin.math.ceil(skillAlokCooldownSec).toInt()}s")
      return false
    }
    skillAlokEnabled = true
    skillAlokActiveSec = 5.0f
    skillAlokCooldownSec = 15.0f
    onCombatSfx?.invoke(CombatSfxEvent.FRIEND)
    showBanner("DROP THE BEAT! +15% SPEED & HEAL")
    return true
  }

  @Synchronized
  fun shrinkSafeZone() {
    val radii = floatArrayOf(185f, 135f, 90f, 52f, 28f)
    val nextIdx = safeZoneStage.coerceIn(0, radii.lastIndex)
    safeZoneRadius = radii[nextIdx]
    if (safeZoneStage < radii.lastIndex) {
      safeZoneStage++
    }
    // Gently shift zone center toward a scenic hub as the match tightens
    val shiftX = if (safeZoneStage >= 2) (-28f + safeZoneStage * 12f) else 0f
    val shiftZ = if (safeZoneStage >= 2) (-16f + safeZoneStage * 9f) else 0f
    safeZoneCenterX = shiftX.coerceIn(-90f, 90f)
    safeZoneCenterZ = shiftZ.coerceIn(-90f, 90f)
    val displayRadiusMeters = (safeZoneRadius * 4f).toInt()
    showBanner("SAFE ZONE SHRUNK · RADIUS ${displayRadiusMeters}m")
  }

  @Synchronized
  fun setMapAutoSprintDestination(wx: Float, wz: Float) {
    val clampedX =
      if (activeMapId == GameMapId.NEXTERA) wx.coerceIn(-430f, 430f)
      else wx.coerceIn(-700f, 500f)
    val clampedZ =
      if (activeMapId == GameMapId.NEXTERA) wz.coerceIn(-430f, 430f)
      else wz.coerceIn(-250f, 250f)
    mapAutoSprintTarget = Pair(clampedX, clampedZ)
    isSitting = false
    isProne = false
    isScoped = false
    input.autoSprint = true
    val distMeters = hypot(clampedX - playerX, clampedZ - playerZ).toInt()
    val grid = currentGridCellLabel(clampedX, clampedZ)
    showBanner("AUTO-SPRINT TO $grid (${distMeters}m)")
  }

  @Synchronized
  fun clearMapAutoSprintTarget() {
    mapAutoSprintTarget = null
    input.autoSprint = false
    showBanner("WAYPOINT CLEARED")
  }

  @Synchronized
  fun resetRunProgress() {
    distanceRunMeters = 0
    distanceRunAccum = 0f
    safeZoneCenterX = 0f
    safeZoneCenterZ = 0f
    safeZoneRadius = 240f
    safeZoneStage = 0
    mapAutoSprintTarget = null
    playerTrailHistory.clear()
    playerTrailHistory += Pair(playerX, playerZ)
    showBanner("RUN STATS & SAFE ZONE RESET")
  }

  private fun createVehiclesFromWorld(w: WorldData): List<VehicleRuntimeState> =
    w.vehicleSpawns.map {
      VehicleRuntimeState(
        id = it.id,
        displayName = it.displayName,
        x = it.x,
        z = it.z,
        y = TerrainHeightfield.elevationAt(it.x, it.z).coerceAtLeast(0f),
        yawRad = it.yawRad,
        bodyColor = it.bodyColor,
        trimColor = it.trimColor,
        maxSpeed = it.maxSpeed,
        accel = it.accel,
        isAiTraffic = it.isAiTraffic,
        waypointIndex = it.loopRouteIndex,
        usesInnerLoop = it.id == "ai_car_3" || it.id == "ai_car_4",
        usesUptownLoop = it.id.contains("uptown"),
        usesTownLoop = it.id.contains("town"),
        driverShirtColor = it.driverShirtColor,
        appearance = it.appearance,
        modelAssetPath = it.modelAssetPath,
      )
    }

  private fun createBoatsFromWorld(w: WorldData): List<BoatRuntimeState> =
    w.boatSpawns.map {
      BoatRuntimeState(
        id = it.id,
        displayName = it.displayName,
        x = it.x,
        z = it.z,
        yawRad = it.yawRad,
        hullColor = it.hullColor,
        accentColor = it.accentColor,
        maxSpeed = it.maxSpeed,
        isAiCruise = it.isAiCruise,
        routeRadiusX = it.routeRadiusX,
        routeRadiusZ = it.routeRadiusZ,
        routeAngle = it.routePhase,
        routeCenterX = it.routeCenterX,
        routeCenterZ = it.routeCenterZ,
        captainShirtColor = it.captainShirtColor,
        appearance = it.appearance,
      )
    }

  private fun createDoorsFromWorld(w: WorldData): List<InteractiveDoorRuntimeState> =
    w.interactiveDoors.map {
      InteractiveDoorRuntimeState(
        id = it.id,
        buildingTag = it.buildingTag,
        label = it.label,
        hingeX = it.hingeX,
        hingeY = it.hingeY,
        hingeZ = it.hingeZ,
        width = it.width,
        height = it.height,
        thickness = it.thickness,
        closedYawDeg = it.closedYawDeg,
        openYawDeg = it.openYawDeg,
        doorColor = it.doorColor,
        frameColor = it.frameColor,
      )
    }

  private fun createPedestriansFromWorld(w: WorldData): List<PedestrianRuntimeState> =
    w.pedestrianSpawns.map {
      val start = it.waypoints.first()
      val vDur =
        when (it.vestLevel) {
          4 -> LootItemKind.VEST_LV4.maxDurability
          3 -> LootItemKind.VEST_LV3.maxDurability
          else -> 0f
        }
      val hDur =
        when (it.helmetLevel) {
          4 -> LootItemKind.HELMET_LV4.maxDurability
          3 -> LootItemKind.HELMET_LV3.maxDurability
          else -> 0f
        }
      PedestrianRuntimeState(
        id = it.id,
        waypoints = it.waypoints,
        shirtColor = it.shirtColor,
        pantsColor = it.pantsColor,
        speed = it.speed,
        x = start.first,
        z = start.second,
        y = TerrainHeightfield.elevationAt(start.first, start.second).coerceAtLeast(0f),
        appearance = it.appearance,
        isBraveDefender = it.isBraveDefender,
        spawnX = start.first,
        spawnZ = start.second,
        isRivalFighter = it.isRivalFighter,
        weapon = it.rivalWeapon,
        vestLevel = it.vestLevel,
        vestDurability = vDur,
        helmetLevel = it.helmetLevel,
        helmetDurability = hDur,
      )
    }

  @Synchronized
  fun switchMap(mapId: GameMapId): WorldData {
    if (activeMapId == mapId) {
      TerrainHeightfield.activeMap = mapId
      showBanner("MAP: ${mapId.title}")
      return world
    }
    activeMapId = mapId
    TerrainHeightfield.activeMap = mapId
    val nextWorld =
      when (mapId) {
        GameMapId.INDIA -> WorldBuilder.buildIndiaMap()
        GameMapId.NEXTERA -> WorldBuilder.buildKeyBayside()
      }
    world = nextWorld
    initModularHousesForMap()
    vehicles = createVehiclesFromWorld(nextWorld)
    boats = createBoatsFromWorld(nextWorld)
    pedestrians = createPedestriansFromWorld(nextWorld)
    interactiveDoors = createDoorsFromWorld(nextWorld)
    nearbyDoor = null
    livingWorld.onWorldChanged(nextWorld, mapId)
    currentInsideHouse = null
    nearbyVehicle = null
    nearbyBoat = null
    nearbyGunShop = false
    nearbyFriendCandidate = null
    nearbyMarketStallLabel = null
    resetToSpawn()
    resetRunProgress()
    worldVersion++
    showBanner("MAP SELECTED: ${mapId.title}")
    return nextWorld
  }

  var activeVehicle: VehicleRuntimeState? = null
  var activeBoat: BoatRuntimeState? = null
  var nearbyVehicle: VehicleRuntimeState? = null
  var nearbyBoat: BoatRuntimeState? = null
  var currentInsideHouse: HouseSpec? = null

  var camYawRad: Float = world.playerSpawnYaw + PI.toFloat()
  var camPitchRad: Float = CAM_THIRD_PERSON_DEFAULT_PITCH_RAD
  var camPos: Vec3 = Vec3(playerX, CAM_THIRD_PERSON_HEIGHT_M, playerZ + CAM_THIRD_PERSON_DISTANCE_M * cos(CAM_THIRD_PERSON_DEFAULT_PITCH_RAD))
  var camLookAt: Vec3 = Vec3(playerX, CAM_THIRD_PERSON_LOOK_AT_HEIGHT_M, playerZ)
  var camFovDeg: Float = CameraDistanceMode.STANDARD.baseFovDeg
  private var smoothedCamGroundY: Float = playerY

  val livingWorld = LivingWorldController(world)
  private val botController = BattleRoyaleBotController(this)
  var nearbyMarketStallLabel: String? = null

  var worldTimeSec: Float = 0f
  private var userLookCooldown: Float = 0f
  private var hijackCounter: Int = 0

  private val dynamicVehicleColliders = ArrayList<CircleCollider>(24)
  private val allObstacleCirclesScratch = ArrayList<CircleCollider>(128)

  @Synchronized
  fun step(rawDt: Float) {
    val dt = rawDt.coerceIn(0.001f, 0.05f)
    if (!(isPlaying && isMatchWon)) {
      worldTimeSec += dt
    }
    updateModularHouseStreaming()

    if (!isPlaying) {
      stepAiRoadTraffic(dt)
      stepAiOceanBoats(dt)
      stepPedestrians(dt)
      livingWorld.step(dt, playerX, playerZ, false, 0f, boats, camLookAt.x, camLookAt.z)

      val lobbyStageX = -2.2f
      val lobbyStageZ = 8.4f
      val lobbyGroundY = computeGroundHeight(lobbyStageX, lobbyStageZ, 0f)
      playerX = lobbyStageX
      playerZ = lobbyStageZ
      playerY = lobbyGroundY
      val armoryCharacterActive = isGunShopOpen && armoryPreviewMode != ArmoryPreviewMode.GUN_ONLY
      playerYawRad =
        if (armoryCharacterActive) {
          normalizeAngleRad(lobbyHeroYawRad + armoryPreviewYawOffsetRad)
        } else {
          lobbyHeroYawRad
        }
      playerSpeedNorm = 0f
      isSwimming = false
      val targetSit = if (isSitting) 1f else 0f
      sitProgress += (targetSit - sitProgress) * min(1f, dt * 8.5f)
      if (activeEmoteTimerSec > 0f) {
        activeEmoteTimerSec = max(0f, activeEmoteTimerSec - dt)
        if (activeEmoteTimerSec <= 0f) {
          activeEmoteType = EmoteType.NONE
        }
      }
      if (hitBannerTimerSec > 0f) {
        hitBannerTimerSec = max(0f, hitBannerTimerSec - dt)
        if (hitBannerTimerSec <= 0f) lastHitBanner = null
      }

      if (!isGunShopOpen && !isStyleShopOpen) {
        val (dYaw, _) = input.consumeOrbitDelta()
        if (abs(dYaw) > 0.0005f) {
          lobbyHeroYawRad = normalizeAngleRad(lobbyHeroYawRad + dYaw * 0.009f)
          playerYawRad = lobbyHeroYawRad
        }
      } else {
        input.consumeOrbitDelta()
      }

      val targetCamDist: Float
      val targetCamShiftX: Float
      val targetCamY: Float
      val targetLookY: Float
      val targetFov: Float
      when {
        armoryCharacterActive && armoryPreviewMode == ArmoryPreviewMode.CHARACTER_ZOOM_HALF -> {
          // Close-up half-body zoom near the screen framing head, upper torso & weapon in hand
          targetCamDist = 1.18f
          targetCamShiftX = -0.24f
          targetCamY = lobbyGroundY + 0.98f
          targetLookY = lobbyGroundY + 0.94f
          targetFov = 44f
        }
        armoryCharacterActive -> {
          // Full character standing head-to-toe in the Armory gun showcase stage holding selected gun
          targetCamDist = 2.28f
          targetCamShiftX = -0.40f
          targetCamY = lobbyGroundY + 0.80f
          targetLookY = lobbyGroundY + 0.57f
          targetFov = 52f
        }
        isProfileScreenOpen -> {
          targetCamDist = 2.15f
          targetCamShiftX = 0.28f
          targetCamY = lobbyGroundY + 0.85f
          targetLookY = lobbyGroundY + 0.51f
          targetFov = 52f
        }
        else -> {
          targetCamDist = 2.20f
          targetCamShiftX = 0f
          targetCamY = lobbyGroundY + 0.85f
          targetLookY = lobbyGroundY + 0.51f
          targetFov = 52f
        }
      }
      val dynamicAllowed = input.lobbyStyleDynamic && !isProfileScreenOpen && !armoryCharacterActive
      val dynSwayX = if (dynamicAllowed) sin(worldTimeSec * 0.72f) * 0.12f else 0f
      val dynSwayY = if (dynamicAllowed) cos(worldTimeSec * 1.05f) * 0.04f else 0f
      val dynZoom = if (dynamicAllowed) sin(worldTimeSec * 0.58f) * 0.09f else 0f
      val desiredPos = Vec3(lobbyStageX + targetCamShiftX + dynSwayX, targetCamY + dynSwayY, lobbyStageZ + targetCamDist + dynZoom)
      val desiredLook = Vec3(lobbyStageX + targetCamShiftX + dynSwayX * 0.25f, targetLookY, lobbyStageZ - 1.2f)
      if (hypot(camPos.x - desiredPos.x, camPos.z - desiredPos.z) < 6f) {
        val camBlend = (dt * 10f).coerceAtMost(1f)
        camPos = Vec3.lerp(camPos, desiredPos, camBlend)
        camLookAt = Vec3.lerp(camLookAt, desiredLook, camBlend)
        camFovDeg += (targetFov - camFovDeg) * camBlend
      } else {
        camPos = desiredPos
        camLookAt = desiredLook
        camFovDeg = targetFov
      }
      return
    }

    if (isPaused || isGunShopOpen || isBagOpen || isStyleShopOpen) return

    if (isMatchWon) {
      // Match ended with WINNER -> completely freeze gameplay & controls until user goes Back or Plays Again
      input.moveX = 0f
      input.moveY = 0f
      input.sprintHeld = false
      input.autoSprint = false
      input.jumpQueued = false
      input.climbQueued = false
      input.punchQueued = false
      input.kickQueued = false
      input.fireHeld = false
      input.fireQueued = false
      input.steerLeft = false
      input.steerRight = false
      input.gasHeld = false
      input.brakeHeld = false
      input.handbrakeHeld = false
      input.consumeOrbitDelta()
      playerSpeedNorm = 0f
      isScoped = false
      nearbyLootLabel = null
      activeVehicle?.let {
        it.forwardSpeed = 0f
        it.lateralSpeed = 0f
      }
      activeBoat?.let {
        it.forwardSpeed = 0f
        it.lateralSpeed = 0f
      }
      updateCamera(dt)
      return
    }

    if (isPlayerEliminated) {
      // Lock ALL movement, running, shooting, and vehicle controls while eliminated or spectating!
      input.moveX = 0f
      input.moveY = 0f
      input.sprintHeld = false
      input.autoSprint = false
      input.jumpQueued = false
      input.climbQueued = false
      input.punchQueued = false
      input.kickQueued = false
      input.fireHeld = false
      input.fireQueued = false
      input.steerLeft = false
      input.steerRight = false
      input.gasHeld = false
      input.brakeHeld = false
      input.handbrakeHeld = false
      playerSpeedNorm = 0f
      isScoped = false
      nearbyLootLabel = null
      playerFallProgress = min(1f, playerFallProgress + dt * 4.5f)

      val (dYaw, dPitch) = input.consumeOrbitDelta()
      if (isSpectatingKiller && (abs(dYaw) > 0.0005f || abs(dPitch) > 0.0005f)) {
        camYawRad = normalizeAngleRad(camYawRad - dYaw * 0.0065f)
        camPitchRad = (camPitchRad + dPitch * 0.0052f).coerceIn(-0.65f, 1.08f)
      }

      if (planeActiveInSky) {
        planeX += sin(planeYawRad) * planeCruiseSpeed * dt
        planeZ += cos(planeYawRad) * planeCruiseSpeed * dt
        if (hypot(planeX, planeZ) > 760f) {
          planeActiveInSky = false
        }
      }

      stepCombatEffects(dt)
      stepGlooWalls(dt)
      stepBullets(dt)
      stepAiRoadTraffic(dt)
      stepAiOceanBoats(dt)
      stepPedestrians(dt)
      stepEjectedNpcs(dt)
      livingWorld.step(dt, playerX, playerZ, false, 0f, boats, camLookAt.x, camLookAt.z)
      ensureLiveSpectatedTarget()
      updateCamera(dt)
      return
    }

    matchElapsedSec += dt
    val playtimeDt = rawDt.coerceIn(0.001f, 1.0f)
    playtimeCoinAccumulatorSec += playtimeDt
    if (playtimeCoinAccumulatorSec >= PLAYTIME_COIN_INTERVAL_SEC) {
      val completedMinutes = (playtimeCoinAccumulatorSec / PLAYTIME_COIN_INTERVAL_SEC).toInt()
      playtimeCoinAccumulatorSec -= completedMinutes * PLAYTIME_COIN_INTERVAL_SEC
      val earned = completedMinutes * PLAYTIME_COINS_PER_MINUTE
      playerCash += earned
      lastMatchCoinsEarned += earned
      onCombatSfx?.invoke(CombatSfxEvent.CASH)
      showBanner("+$earned COINS (${completedMinutes} MIN) · TOTAL $playerCash")
      onEconomyChanged?.invoke()
    }
    if (lastAttackerTimerSec > 0f) {
      lastAttackerTimerSec = max(0f, lastAttackerTimerSec - dt)
      if (lastAttackerTimerSec <= 0f) {
        lastAttackerPedId = null
      }
    }

    val activeSens = input.effectiveSensitivityFor(isScoped, equippedWeapon, playerAttachmentTier)
    val baseSensScale = (activeSens / input.sensitivityMultiplier.coerceIn(0.35f, 2.6f)).coerceIn(0.30f, 2.6f)
    val (dYaw, dPitch) = input.consumeOrbitDelta()
    val (fDragX, fDragY) = input.consumeFireDragDelta()
    // Phone-tilt / gyroscope camera control is disabled; camera rotates strictly via touch drag.
    input.consumeGyroDelta()

    val canUseFireDrag =
      dropPhase == DropPhase.GROUND &&
        activeVehicle == null &&
        activeBoat == null &&
        equippedWeapon != WeaponType.FISTS &&
        !isPlayerKnockedDown
    val effFireDragX = if (canUseFireDrag) fDragX else 0f
    val effFireDragY = if (canUseFireDrag) fDragY else 0f

    val maxPitch =
      when {
        isScoped -> 0.48f
        dropPhase == DropPhase.AIRPLANE -> 1.32f
        else -> 1.08f
      }
    val minPitch =
      when {
        isScoped -> -1.08f
        dropPhase == DropPhase.AIRPLANE -> -1.10f
        else -> -1.20f
      }

    if (
      abs(dYaw) > 0.0005f ||
        abs(dPitch) > 0.0005f ||
        abs(effFireDragX) > 0.05f ||
        abs(effFireDragY) > 0.05f
    ) {
      val swipeMag = hypot(dYaw, dPitch)
      val swipeAccel = if (isScoped) 1.0f else (1.0f + (swipeMag / 55f).coerceAtMost(0.65f))
      val yawSensitivity = (if (isScoped) 0.0038f else 0.0115f) * baseSensScale * swipeAccel
      val pitchSensitivity = (if (isScoped) 0.0030f else 0.0085f) * baseSensScale * swipeAccel
      val fireYawGain = (if (isScoped) 0.0032f else 0.0062f) * activeSens
      val firePitchGain =
        (if (effFireDragY < 0f) {
          if (isScoped) 0.0012f else 0.0018f
        } else {
          if (isScoped) 0.0032f else 0.0068f
        }) * activeSens

      camYawRad = normalizeAngleRad(camYawRad - dYaw * yawSensitivity - effFireDragX * fireYawGain)
      camPitchRad =
        (camPitchRad + dPitch * pitchSensitivity + effFireDragY * firePitchGain)
          .coerceIn(minPitch, maxPitch)

      userLookCooldown = 1.2f
      val standingFreeTurn =
        dropPhase == DropPhase.GROUND &&
          !input.freeLookActive &&
          !isSitting &&
          abs(dYaw) > 0.0005f &&
          hypot(input.moveX, input.moveY) < 0.1f
      if ((isScoped || abs(effFireDragX) > 0.05f || abs(effFireDragY) > 0.05f || standingFreeTurn) && activeVehicle == null && activeBoat == null) {
        playerYawRad = normalizeAngleRad(camYawRad + PI.toFloat())
      }
    } else if (userLookCooldown > 0f) {
      userLookCooldown = max(0f, userLookCooldown - dt)
    }

    // Track deliberate upward Fire-button drag for Drag Headshot (harder threshold so headshots don't trigger easily)
    if (canUseFireDrag && input.dragHeadshotEnabled && effFireDragY < -DRAG_HEADSHOT_MIN_STEP_PX) {
      val dragBoost = (-effFireDragY * 0.0115f * activeSens).coerceIn(0.02f, 0.28f)
      fireDragUpIntensity = (fireDragUpIntensity + dragBoost).coerceIn(0f, 1f)
      fireDragActiveTimerSec = 0.26f
      if (input.aimPrecisionMode != "Full Control" && fireDragUpIntensity >= DRAG_HEADSHOT_THRESHOLD * 0.65f) {
        val lockTarget = resolveCrosshairWorldTarget(maxRange = equippedWeapon.range, enemyRadius = 0.56f).hitEnemy
        if (lockTarget != null) {
          val muzzleY = playerY + (if (isScoped) 1.22f else 1.00f)
          val distXZ = hypot(lockTarget.x - playerX, lockTarget.z - playerZ).coerceAtLeast(0.5f)
          val desiredHeadElev = atan2((lockTarget.y + ENEMY_HEAD_AIM_Y) - muzzleY, distXZ).coerceIn(-0.42f, 1.15f)
          val targetCamPitch = -desiredHeadElev
          val assistAlpha = (0.16f * fireDragUpIntensity).coerceIn(0f, 0.28f)
          camPitchRad = (camPitchRad + (targetCamPitch - camPitchRad) * assistAlpha).coerceIn(minPitch, maxPitch)
        }
      }
    } else {
      val decayRate = if (input.fireHeld) 2.2f else 4.5f
      fireDragActiveTimerSec = max(0f, fireDragActiveTimerSec - dt)
      if (fireDragActiveTimerSec <= 0f || !input.fireHeld) {
        fireDragUpIntensity = max(0f, fireDragUpIntensity - dt * decayRate)
      }
    }

    val (flYaw, flPitch) = input.consumeFreeLookDelta()
    if (input.freeLookActive) {
      freeLookOffsetYawRad = normalizeAngleRad(freeLookOffsetYawRad - flYaw * 0.0105f)
      freeLookOffsetPitchRad = (freeLookOffsetPitchRad + flPitch * 0.0070f).coerceIn(-0.85f, 0.65f)
    } else {
      val springAlpha = (1f - exp(-11f * dt)).coerceIn(0f, 1f)
      freeLookOffsetYawRad = lerpAngleRad(freeLookOffsetYawRad, 0f, springAlpha)
      freeLookOffsetPitchRad += (0f - freeLookOffsetPitchRad) * springAlpha
    }

    if (skillKellyCooldownSec > 0f) skillKellyCooldownSec = max(0f, skillKellyCooldownSec - dt)
    if (skillJosephCooldownSec > 0f) skillJosephCooldownSec = max(0f, skillJosephCooldownSec - dt)
    if (skillAlokCooldownSec > 0f) skillAlokCooldownSec = max(0f, skillAlokCooldownSec - dt)
    if (skillAlokActiveSec > 0f) {
      skillAlokActiveSec = max(0f, skillAlokActiveSec - dt)
      if (playerHealth < PLAYER_MAX_HP) {
        playerHealth = min(PLAYER_MAX_HP, playerHealth + 4.5f * dt)
      }
    }

    if (wantedLevel > 0 && !policeChaseActive) {
      wantedDecaySec -= dt
      if (wantedDecaySec <= 0f) {
        wantedLevel = max(0, wantedLevel - 1)
        wantedDecaySec = if (wantedLevel > 0) 14f else 0f
      }
    }
    if (regenCooldownSec > 0f) {
      regenCooldownSec = max(0f, regenCooldownSec - dt)
    } else if (!isPlayerKnockedDown && playerHealth > 0f && playerHealth < PLAYER_MAX_HP) {
      val rate = if (isSitting) 5.0f else 2.0f
      playerHealth = min(PLAYER_MAX_HP, playerHealth + rate * dt)
    }

    if (planeActiveInSky) {
      planeX += sin(planeYawRad) * planeCruiseSpeed * dt
      planeZ += cos(planeYawRad) * planeCruiseSpeed * dt
      if (dropPhase != DropPhase.AIRPLANE && hypot(planeX, planeZ) > 760f) {
        planeActiveInSky = false
      }
    }
    if (planeEjectedDivers.isNotEmpty()) {
      stepPlaneEjectedDivers(dt)
    }
    if (launchEventTimerSec > 0f) {
      launchEventTimerSec = max(0f, launchEventTimerSec - dt)
    }

    stepCombatEffects(dt)
    if (activeEmoteTimerSec > 0f) {
      activeEmoteTimerSec = max(0f, activeEmoteTimerSec - dt)
      if (activeEmoteTimerSec <= 0f) {
        activeEmoteType = EmoteType.NONE
      }
    }
    if (activeVehicle != null || activeBoat != null || isPlayerKnockedDown || isPlayerEliminated || dropPhase != DropPhase.GROUND) {
      activeEmoteType = EmoteType.NONE
      activeEmoteTimerSec = 0f
    }
    stepGlooWalls(dt)
    stepInteractiveDoors(dt)
    stepFragGrenades(dt)
    stepLootRespawn(dt)
    stepBullets(dt)
    stepAiRoadTraffic(dt)
    stepAiOceanBoats(dt)
    stepPedestrians(dt)
    stepPoliceSystem(dt)
    stepEjectedNpcs(dt)
    livingWorld.step(dt, playerX, playerZ, isSwimming, playerSpeedNorm, boats, camLookAt.x, camLookAt.z)

    val carjack = activeCarjack
    val boat = activeBoat
    val car = activeVehicle
    val parkour = activeParkour
    when {
      dropPhase == DropPhase.AIRPLANE -> stepAirplaneRide(dt)
      dropPhase == DropPhase.FREEFALL -> stepFreefall(dt)
      dropPhase == DropPhase.PARACHUTE -> stepParachuteGlide(dt)
      activePoliceCapture != null -> {
        playerSpeedNorm = 0f
      }
      carjack != null -> stepCarjackSequence(carjack, dt)
      boat != null -> stepDrivingBoat(boat, dt)
      car != null -> stepDrivingCar(car, dt)
      parkour != null -> stepParkourSequence(parkour, dt)
      else -> stepOnFoot(dt)
    }

    if (dropPhase == DropPhase.GROUND && activeVehicle == null && activeBoat == null && activeCarjack == null) {
      stepWorldLootAutoPickup(dt)
    } else {
      nearbyLootLabel = null
    }

    if (isPlaying && !isPlayerEliminated && !isMatchWon && dropPhase == DropPhase.GROUND) {
      if (matchElapsedSec >= nextAutoZoneShrinkSec && safeZoneStage < 5) {
        shrinkSafeZone()
        nextAutoZoneShrinkSec += 40f
      }
      if (!isPlayerKnockedDown && safeZoneRadius < 239f) {
        val distFromZoneCenter = hypot(playerX - safeZoneCenterX, playerZ - safeZoneCenterZ)
        if (distFromZoneCenter > safeZoneRadius) {
          playerHealth = max(0f, playerHealth - 2.0f * dt)
        }
      }
    }

    handleZeroPlayerHealthAndKnockdown(dt)
    stepReviveProgress(dt)

    updateHouseDetection()
    updateGunShopProximity()
    updateMarketProximity()
    updateFriendCandidate()
    updateKnockedFriendProximity()
    if (isPlaying && !isPlayerEliminated && !isMatchWon && pedestrians.isNotEmpty() &&
      pedestrians.none { !it.isFriend && it.reactionState != NpcReactionState.KNOCKED_DOWN }
    ) {
      triggerMatchVictory()
    }
    if (!input.visualEffectsEnabled) {
      hitSparks.clear()
    }
    updateCamera(dt)
  }

  @Synchronized
  fun startAirplaneDrop(zoneOverride: LobbyDropZone? = null) {
    if (zoneOverride != null) lobbyDropZone = zoneOverride
    isPlaying = true
    isPaused = false
    isGunShopOpen = false
    armoryPreviewMode = ArmoryPreviewMode.GUN_ONLY
    armoryPreviewWeapon = null
    armoryPreviewYawOffsetRad = 0f
    isStyleShopOpen = false
    isBagOpen = false
    isPlayerKnockedDown = false
    isPlayerEliminated = false
    isMatchWon = false
    isSpectatingKiller = false
    playerFallProgress = 0f
    playerKnockBleedoutSec = 0f
    allyRevivingPlayerId = null
    allyRevivingPlayerName = null
    allyReviveElapsedSec = 0f
    nearbyKnockedFriendId = null
    nearbyKnockedFriendName = null
    revivingFriendId = null
    reviveElapsedSec = 0f
    spectatedKillerPedId = null
    eliminatedByName = null
    eliminatedByWeapon = WeaponType.FISTS
    lastAttackerPedId = null
    lastAttackerName = null
    lastAttackerWeapon = WeaponType.FISTS
    lastAttackerTimerSec = 0f
    matchElapsedSec = 0f
    nextAutoZoneShrinkSec = 45f
    matchStartKoCount = npcDefeatedCount
    lastMatchCoinsEarned = 0
    matchCoinsAwarded = false
    activeVehicle = null
    activeBoat = null
    activeCarjack = null
    isSitting = false
    isProne = false
    isScoped = false
    isSwimming = false
    sitProgress = 0f
    proneProgress = 0f
    activeAttackMove = null
    attackTimerSec = 0f
    activeParkour = null
    nearbyParkourCandidate = null
    nearbyParkourLabel = null
    activeLandingReaction = null
    landingReactionTimerSec = 0f
    airborneFallNorm = 0f
    jumpAnimNorm = 0f
    jumpVelYNorm = 0f
    turnBankNorm = 0f
    airborneLaunchVx = 0f
    airborneLaunchVz = 0f
    camLandingDipY = 0f
    camImpactShake = 0f
    playerHealth = PLAYER_MAX_HP
    playerVestLevel = 0
    playerVestDurability = 0f
    playerHelmetLevel = 0
    playerHelmetDurability = 0f
    bagItems.clear()
    glooWalls.clear()
    fragGrenades.clear()
    weaponMagAmmo.clear()
    isReloading = false
    reloadElapsedSec = 0f
    onReloadStopAudio?.invoke()
    sniperHoldScoping = false
    playerReserveAmmo = 60
    playerAttachmentTier = 0
    autoPickupCooldownSec = 0f
    freeLookOffsetYawRad = 0f
    freeLookOffsetPitchRad = 0f
    playerReserveGlooWalls = 2
    playerReserveFragGrenades = 2
    isHoldingFragGrenade = false
    grenadeThrowAnimTimerSec = 0f
    selectedSingleThrowableIsFrag = false
    hitmarkerFlashSec = 0f
    lastHitDamage = 0
    lastHitZone = HitZone.NONE
    lastHitArmorAbsorbed = false
    playerDamageDealt = 0
    lastKillFeedText = null
    lastKillFeedTimerSec = 0f
    lastKillWasHeadshot = false
    killCrestTimerSec = 0f
    killCrestWasHeadshot = false
    killCrestTargetName = null
    activeDamagePopups.clear()
    gunshotAlertMarkers.clear()
    vehicles.forEach { it.driverBotId = null }
    interactiveDoors.forEach {
      it.isOpen = false
      it.openProgress = 0f
    }
    nearbyDoor = null
    nearbyLootLabel = null
    matchStarterWeapons.clear()
    recomputeOwnedWeaponsFromPurchasedAndBag()
    val ownedFirearmsCount = ownedWeapons.count { it != WeaponType.FISTS }
    if (ownedFirearmsCount == 0) {
      matchStarterWeapons += WeaponType.AK47
      matchStarterWeapons += WeaponType.MP5
    } else if (ownedFirearmsCount == 1) {
      val backup = if (WeaponType.MP5 in ownedWeapons) WeaponType.AK47 else WeaponType.MP5
      matchStarterWeapons += backup
    }
    if (primarySlotWeapon == null) primarySlotWeapon = WeaponType.AK47
    if (secondarySlotWeapon == null) secondarySlotWeapon = WeaponType.MP5
    recomputeOwnedWeaponsFromPurchasedAndBag()
    populateHouseLoot()
    resetRivalFightersForMatch()
    resetPoliceSystem()
    dropPhase = DropPhase.AIRPLANE
    dropIntroPhase = DropIntroPhase.FRONT_APPROACH
    dropIntroProgress = 0f
    dropIntroElapsedSec = 0f
    dropIntroSkipped = false
    val twoPi = (PI * 2.0).toFloat()
    val prevYaw = lastPlaneYawRad
    val nextYaw =
      if (prevYaw == null) {
        Random.nextFloat() * twoPi
      } else {
        // Rotate by at least ~60 deg (1.05 rad) so consecutive matches always fly a noticeably different path
        val delta = 1.05f + Random.nextFloat() * (twoPi - 2.10f)
        normalizeAngleRad(prevYaw + delta)
      }
    val (anchorX, anchorZ) =
      when (activeMapId) {
        GameMapId.INDIA ->
          if (indiaDropZone == IndiaDropZone.INDIA_FULL) {
            0f to 0f
          } else {
            (indiaDropZone.spawnPlaneX * 0.25f) to (indiaDropZone.spawnPlaneZ * 0.25f)
          }
        GameMapId.NEXTERA ->
          if (lobbyDropZone == LobbyDropZone.FULL_WORLD) {
            0f to 0f
          } else {
            (lobbyDropZone.spawnPlaneX * 0.25f) to (lobbyDropZone.spawnPlaneZ * 0.25f)
          }
      }
    // Start far behind the map edge over open ocean and fly straight past the opposite far edge
    val spawnDist = if (activeMapId == GameMapId.NEXTERA) 680f else 560f
    planeCruiseSpeed = if (activeMapId == GameMapId.NEXTERA) 36.0f else 31.0f
    planeTimerSec = if (activeMapId == GameMapId.NEXTERA) 38.0f else 36.0f
    planeYawRad = nextYaw
    lastPlaneYawRad = nextYaw
    val fx = sin(nextYaw)
    val fz = cos(nextYaw)
    planeRouteStartX = anchorX - fx * spawnDist
    planeRouteStartZ = anchorZ - fz * spawnDist
    planeRouteEndX = anchorX + fx * (spawnDist + 30f)
    planeRouteEndZ = anchorZ + fz * (spawnDist + 30f)
    planeX = planeRouteStartX
    planeY = if (activeMapId == GameMapId.NEXTERA) 300f else 290f
    planeZ = planeRouteStartZ
    planeActiveInSky = true
    planeFlightElapsedSec = 0f
    cabinEjectAccumSec = 0f
    planeEjectedDivers.clear()
    stillInCabinCount = (pedestrians.size + 1).coerceAtLeast(1)
    activeLaunchEvent = MatchLaunchEvent.entries.random()
    launchEventTimerSec = 10.0f
    if (activeLaunchEvent == MatchLaunchEvent.SUPPLY_RUSH) {
      playerReserveAmmo += 40
      if (bagItems.size < MAX_BAG_SLOTS) {
        bagItems +=
          BagItem(
            uid = "launch_medkit_${++lootUidSeq}",
            kind = LootItemKind.MEDKIT,
          )
      }
    }
    activateLobbyAiSquadmatesInWorld()
    playerX = planeX
    playerY = planeY
    playerZ = planeZ
    playerVelY = 0f
    horizVelX = 0f
    horizVelZ = 0f
    playerYawRad = planeYawRad
    isGrounded = false
    airPeakY = playerY
    airStartY = playerY
    camYawRad = normalizeAngleRad(planeYawRad + PI.toFloat())
    camPitchRad = 0.44f
    distanceRunMeters = 0
    distanceRunAccum = 0f
    safeZoneCenterX = 0f
    safeZoneCenterZ = 0f
    safeZoneRadius = 240f
    safeZoneStage = 0
    mapAutoSprintTarget = null
    playerTrailHistory.clear()
    playerTrailHistory += Pair(playerX, playerZ)
    val dropTitle =
      when (activeMapId) {
        GameMapId.INDIA -> indiaDropZone.title
        GameMapId.NEXTERA -> lobbyDropZone.title
      }
    showBanner("$dropTitle · FULL MAP FLIGHT")
  }

  @Synchronized
  fun skipDropIntro() {
    if (dropPhase != DropPhase.AIRPLANE || dropIntroPhase == DropIntroPhase.NONE) return
    dropIntroSkipped = true
    dropIntroPhase = DropIntroPhase.NONE
    dropIntroProgress = 1f
    dropIntroElapsedSec = PLANE_INTRO_TOTAL_SEC
    camYawRad = normalizeAngleRad(planeYawRad + PI.toFloat())
    camPitchRad = 0.44f
  }

  @Synchronized
  fun jumpFromAirplane(): Boolean {
    if (!isPlaying || dropPhase != DropPhase.AIRPLANE) return false
    dropPhase = DropPhase.FREEFALL
    dropIntroPhase = DropIntroPhase.NONE
    dropIntroProgress = 1f
    dropIntroSkipped = true
    isSkydiveDiving = false
    skydiveDiveBlend = 0f
    skydiveSmokePuffs.clear()
    skydiveSmokeSpawnAccumSec = 0f
    // Exit cleanly beneath Air Force One's rear fuselage cabin door without clipping the jet
    playerX = planeX - sin(planeYawRad) * 3.5f
    playerY = planeY - 2.8f
    playerZ = planeZ - cos(planeYawRad) * 3.5f
    playerVelY = -5.5f
    horizVelX = sin(planeYawRad) * 11.5f
    horizVelZ = cos(planeYawRad) * 11.5f
    playerYawRad = planeYawRad
    isGrounded = false
    camPitchRad = 0.28f
    onCombatSfx?.invoke(CombatSfxEvent.KICK)
    showBanner("FREEFALL · STEER WITH JOYSTICK OR TAP DIVE!")
    return true
  }

  @Synchronized
  fun toggleSkydiveDive(): Boolean {
    if (!isPlaying || dropPhase != DropPhase.FREEFALL) return false
    isSkydiveDiving = !isSkydiveDiving
    onCombatSfx?.invoke(CombatSfxEvent.KICK)
    showBanner(
      if (isSkydiveDiving) "HEAD-FIRST DIVE · FAST DROP"
      else "AIR GLIDE · STEER ANYWHERE ON MAP"
    )
    return isSkydiveDiving
  }

  @Synchronized
  fun deployParachute(): Boolean {
    if (!isPlaying || dropPhase != DropPhase.FREEFALL) return false
    dropPhase = DropPhase.PARACHUTE
    isSkydiveDiving = false
    playerVelY = max(-8.0f, playerVelY.coerceAtMost(-5.0f))
    onCombatSfx?.invoke(CombatSfxEvent.FRIEND)
    showBanner("PARACHUTE DEPLOYED · STEER WITH JOYSTICK")
    return true
  }

  private fun stepAirplaneRide(dt: Float) {
    nearbyVehicle = null
    nearbyBoat = null
    nearbyGunShop = false
    nearbyFriendCandidate = null
    isSwimming = false
    isSitting = false
    isProne = false
    isScoped = false
    playerX = planeX
    playerY = planeY
    playerZ = planeZ
    playerYawRad = planeYawRad
    planeFlightElapsedSec += dt
    planeTimerSec -= dt
    if (!dropIntroSkipped) {
      dropIntroElapsedSec = (dropIntroElapsedSec + dt).coerceAtMost(PLANE_INTRO_TOTAL_SEC)
      when {
        dropIntroElapsedSec < PLANE_INTRO_FRONT_END_SEC -> {
          dropIntroPhase = DropIntroPhase.FRONT_APPROACH
          dropIntroProgress = (dropIntroElapsedSec / PLANE_INTRO_FRONT_END_SEC).coerceIn(0f, 1f)
        }
        dropIntroElapsedSec < PLANE_INTRO_CABIN_END_SEC -> {
          dropIntroPhase = DropIntroPhase.CABIN_SQUAD
          dropIntroProgress =
            ((dropIntroElapsedSec - PLANE_INTRO_FRONT_END_SEC) /
              (PLANE_INTRO_CABIN_END_SEC - PLANE_INTRO_FRONT_END_SEC))
              .coerceIn(0f, 1f)
        }
        dropIntroElapsedSec < PLANE_INTRO_TOTAL_SEC -> {
          dropIntroPhase = DropIntroPhase.REAR_RAMP_EXIT
          dropIntroProgress =
            ((dropIntroElapsedSec - PLANE_INTRO_CABIN_END_SEC) /
              (PLANE_INTRO_TOTAL_SEC - PLANE_INTRO_CABIN_END_SEC))
              .coerceIn(0f, 1f)
        }
        else -> {
          dropIntroPhase = DropIntroPhase.NONE
          dropIntroProgress = 1f
        }
      }
    } else {
      dropIntroPhase = DropIntroPhase.NONE
      dropIntroProgress = 1f
    }
    // Start progressive bot ejections once the dropship ramp opens & crosses the entry shore
    if (planeFlightElapsedSec > PLANE_INTRO_TOTAL_SEC + 1.0f && stillInCabinCount > 1) {
      val remainingBots = stillInCabinCount - 1
      val remainingJumpWindow = (planeTimerSec - 2.0f).coerceAtLeast(0.6f)
      val targetInterval = (remainingJumpWindow / remainingBots.coerceAtLeast(1)).coerceIn(0.28f, 1.35f)
      cabinEjectAccumSec += dt
      if (cabinEjectAccumSec >= targetInterval) {
        cabinEjectAccumSec = 0f
        stillInCabinCount = (stillInCabinCount - 1).coerceAtLeast(1)
        spawnPlaneEjectedDiver()
      }
    }
    if (planeTimerSec <= 0f) {
      planeTimerSec = 0f
      stillInCabinCount = 1
      jumpFromAirplane()
    }
  }

  private fun spawnPlaneEjectedDiver() {
    val side = if (Random.nextBoolean()) 1f else -1f
    val rightX = cos(planeYawRad)
    val rightZ = -sin(planeYawRad)
    val spreadSide = (1.6f + Random.nextFloat() * 3.8f) * side
    val spreadBack = 2.5f + Random.nextFloat() * 3.0f
    val diverYaw = normalizeAngleRad(planeYawRad + side * (0.45f + Random.nextFloat() * 0.95f))
    planeEjectedDivers +=
      PlaneEjectedDiver(
        x = planeX - sin(planeYawRad) * spreadBack + rightX * (side * 1.1f),
        y = planeY - 2.3f - Random.nextFloat() * 0.6f,
        z = planeZ - cos(planeYawRad) * spreadBack + rightZ * (side * 1.1f),
        vx = rightX * spreadSide + sin(planeYawRad) * (3.5f + Random.nextFloat() * 4.0f),
        vy = -(9.5f + Random.nextFloat() * 4.5f),
        vz = rightZ * spreadSide + cos(planeYawRad) * (3.5f + Random.nextFloat() * 4.0f),
        yawRad = diverYaw,
        maxAgeSec = 7.0f + Random.nextFloat() * 2.5f,
      )
    if (planeEjectedDivers.size > 24) {
      planeEjectedDivers.removeAt(0)
    }
  }

  private fun stepPlaneEjectedDivers(dt: Float) {
    val it = planeEjectedDivers.iterator()
    while (it.hasNext()) {
      val d = it.next()
      d.ageSec += dt
      if (d.ageSec > 2.8f) d.chuteOpen = true
      val fallTarget = if (d.chuteOpen) -5.8f else -16.5f
      d.vy += (fallTarget - d.vy) * (dt * 2.4f).coerceAtMost(1f)
      d.x += d.vx * dt
      d.y += d.vy * dt
      d.z += d.vz * dt
      if (d.ageSec >= d.maxAgeSec || d.y < 12f) {
        it.remove()
      }
    }
  }

  private fun stepFreefall(dt: Float) {
    val targetDive = if (isSkydiveDiving) 1f else 0f
    skydiveDiveBlend += (targetDive - skydiveDiveBlend) * (dt * 6.5f).coerceAtMost(1f)

    val mx = input.moveX.coerceIn(-1f, 1f)
    val my = input.moveY.coerceIn(-1f, 1f)
    val mag = hypot(mx, my).coerceAtMost(1f)
    // Match Parachute-style camera-relative joystick steering so player can fly freely to any part of the map
    if (mag > 0.08f) {
      val fwdX = -sin(camYawRad)
      val fwdZ = -cos(camYawRad)
      val rightX = cos(camYawRad)
      val rightZ = -sin(camYawRad)
      val wishX = rightX * mx + fwdX * (-my)
      val wishZ = rightZ * mx + fwdZ * (-my)
      val len = hypot(wishX, wishZ).coerceAtLeast(1e-5f)
      val dirX = wishX / len
      val dirZ = wishZ / len
      val targetAirSpeed = (if (isSkydiveDiving) 16.5f else 28.5f) * mag
      val steerBlend = (dt * (if (isSkydiveDiving) 4.4f else 5.4f)).coerceAtMost(1f)
      horizVelX += (dirX * targetAirSpeed - horizVelX) * steerBlend
      horizVelZ += (dirZ * targetAirSpeed - horizVelZ) * steerBlend
      playerYawRad = lerpAngleRad(playerYawRad, angleBetweenXZ(dirX, dirZ), (dt * 9.5f).coerceAtMost(1f))
    } else {
      // Gentle forward air glide cruise along facing direction when joystick is released
      val cruiseSpeed = if (isSkydiveDiving) 3.8f else 7.2f
      val cruiseX = sin(playerYawRad) * cruiseSpeed
      val cruiseZ = cos(playerYawRad) * cruiseSpeed
      val cruiseBlend = (dt * 2.4f).coerceAtMost(1f)
      horizVelX += (cruiseX - horizVelX) * cruiseBlend
      horizVelZ += (cruiseZ - horizVelZ) * cruiseBlend
    }

    // Controlled horizontal glide descent (-16 m/s) for long map reach vs fast head-first dive (-44 m/s) from 255m
    val targetFallVelY = if (isSkydiveDiving) -44.0f else -16.0f
    val fallRate = if (isSkydiveDiving) 4.4f else 3.2f
    playerVelY += (targetFallVelY - playerVelY) * (dt * fallRate).coerceAtMost(1f)
    playerX += horizVelX * dt
    playerZ += horizVelZ * dt
    playerY += playerVelY * dt

    val clamped = CollisionSolver.clampSwimmerToWorld(playerX, playerZ)
    playerX = clamped.first
    playerZ = clamped.second

    val groundH = computeGroundHeight(playerX, playerZ, playerY)
    if (playerY - groundH <= 27f) {
      deployParachute()
    }
  }

  private fun stepParachuteGlide(dt: Float) {
    skydiveDiveBlend = max(0f, skydiveDiveBlend - dt * 5.0f)
    val mx = input.moveX.coerceIn(-1f, 1f)
    val my = input.moveY.coerceIn(-1f, 1f)
    val mag = hypot(mx, my).coerceAtMost(1f)
    if (mag > 0.08f) {
      val fwdX = -sin(camYawRad)
      val fwdZ = -cos(camYawRad)
      val rightX = cos(camYawRad)
      val rightZ = -sin(camYawRad)
      val wishX = rightX * mx + fwdX * (-my)
      val wishZ = rightZ * mx + fwdZ * (-my)
      val len = hypot(wishX, wishZ).coerceAtLeast(1e-5f)
      val dirX = wishX / len
      val dirZ = wishZ / len
      val glideSpeed = 19.5f * mag
      horizVelX += (dirX * glideSpeed - horizVelX) * (dt * 4.5f).coerceAtMost(1f)
      horizVelZ += (dirZ * glideSpeed - horizVelZ) * (dt * 4.5f).coerceAtMost(1f)
      playerYawRad = lerpAngleRad(playerYawRad, angleBetweenXZ(dirX, dirZ), (dt * 7f).coerceAtMost(1f))
    } else {
      // Gentle forward canopy cruise if stick released
      val cruiseX = sin(playerYawRad) * 5.2f
      val cruiseZ = cos(playerYawRad) * 5.2f
      horizVelX += (cruiseX - horizVelX) * (dt * 2.5f).coerceAtMost(1f)
      horizVelZ += (cruiseZ - horizVelZ) * (dt * 2.5f).coerceAtMost(1f)
    }

    playerVelY += (-7.8f - playerVelY) * (dt * 5.0f).coerceAtMost(1f)
    playerX += horizVelX * dt
    playerZ += horizVelZ * dt
    playerY += playerVelY * dt

    val clamped = CollisionSolver.clampSwimmerToWorld(playerX, playerZ)
    playerX = clamped.first
    playerZ = clamped.second

    val groundH = computeGroundHeight(playerX, playerZ, playerY)
    val deepWater = CollisionSolver.isInDeepWater(playerX, playerZ)
    if (!deepWater && playerY <= groundH + 0.10f) {
      val (rx, rz, _) =
        CollisionSolver.resolveAll(
          playerX,
          playerZ,
          0.44f,
          activeAabbColliders,
          world.circleColliders,
          entityMinY = groundH,
          entityMaxY = groundH + 1.8f,
          orientedBoxes = world.orientedBoxColliders,
        )
      playerX = rx
      playerZ = rz
      playerY = computeGroundHeight(playerX, playerZ, groundH)
      playerVelY = 0f
      isGrounded = true
      isSwimming = false
      airPeakY = playerY
      airStartY = playerY
      activeLandingReaction = LandingReactionType.COMBAT_ROLL
      landingReactionDurationSec = 0.56f
      landingReactionTimerSec = 0.56f
      camLandingDipY = -0.18f
      smoothedCamGroundY = playerY
      dropPhase = DropPhase.GROUND
      camPitchRad = CAM_THIRD_PERSON_DEFAULT_PITCH_RAD
      for (friend in pedestrians) {
        if (friend.isFriend && friend.reactionState != NpcReactionState.KNOCKED_DOWN) {
          val offsetA = playerYawRad + (if (friend.friendSlot == 0) -2.2f else if (friend.friendSlot == 1) 2.2f else 3.14f)
          val fx = playerX + sin(offsetA) * 2.2f
          val fz = playerZ + cos(offsetA) * 2.2f
          val clampedF = CollisionSolver.clampCarToIsland(fx, fz, margin = 2.0f)
          friend.x = clampedF.first
          friend.z = clampedF.second
          friend.y = computeGroundHeight(friend.x, friend.z, groundH)
        }
      }
      onCombatSfx?.invoke(CombatSfxEvent.LAND_ROLL)
      showBanner("TOUCHDOWN! WELCOME TO NS ARENA")
    } else if (deepWater && playerY <= TerrainHeightfield.WATER_SURFACE_Y + 0.5f) {
      val impactFallSpeed = abs(playerVelY).coerceAtLeast(3.5f)
      playerY = TerrainHeightfield.WATER_SURFACE_Y - 0.36f
      playerVelY = 0f
      isGrounded = true
      isSwimming = true
      prevPlayerInWaterForAudio = true
      airPeakY = playerY
      airStartY = playerY
      dropPhase = DropPhase.GROUND
      camPitchRad = CAM_THIRD_PERSON_DEFAULT_PITCH_RAD
      onWaterSplashAudio?.invoke(impactFallSpeed, true, playerX, TerrainHeightfield.WATER_SURFACE_Y, playerZ)
      showBanner("SPLASH LANDING! SWIM TO SHORE OR BOATS")
    }
  }

  private fun stepCombatEffects(dt: Float) {
    stepSkydiveSmoke(dt)
    if (!input.visualEffectsEnabled) {
      hitSparks.clear()
    } else {
      val sparkIter = hitSparks.iterator()
      while (sparkIter.hasNext()) {
        val sp = sparkIter.next()
        sp.ageSec += dt
        if (sp.isParticle) {
          sp.x += sp.vx * dt
          sp.y += sp.vy * dt
          sp.z += sp.vz * dt
          sp.vy -= 9.0f * dt
        }
        if (sp.ageSec >= sp.durationSec) sparkIter.remove()
      }
    }

    if (hitBannerTimerSec > 0f) {
      hitBannerTimerSec = max(0f, hitBannerTimerSec - dt)
      if (hitBannerTimerSec <= 0f) lastHitBanner = null
    }

    if (hitmarkerFlashSec > 0f) {
      hitmarkerFlashSec = max(0f, hitmarkerFlashSec - dt)
    }

    if (grenadeThrowAnimTimerSec > 0f) {
      grenadeThrowAnimTimerSec = max(0f, grenadeThrowAnimTimerSec - dt)
    }

    if (lastKillFeedTimerSec > 0f) {
      lastKillFeedTimerSec = max(0f, lastKillFeedTimerSec - dt)
      if (lastKillFeedTimerSec <= 0f) lastKillFeedText = null
    }

    if (killCrestTimerSec > 0f) {
      killCrestTimerSec = max(0f, killCrestTimerSec - dt)
      if (killCrestTimerSec <= 0f) killCrestTargetName = null
    }

    val dmgIter = activeDamagePopups.iterator()
    while (dmgIter.hasNext()) {
      val popup = dmgIter.next()
      popup.ageSec += dt
      if (popup.ageSec >= popup.durationSec) dmgIter.remove()
    }

    val alertIter = gunshotAlertMarkers.iterator()
    while (alertIter.hasNext()) {
      val alert = alertIter.next()
      alert.ageSec += dt
      if (alert.ageSec >= alert.durationSec) alertIter.remove()
    }

    if (landingReactionTimerSec > 0f) {
      landingReactionTimerSec = max(0f, landingReactionTimerSec - dt)
      if (landingReactionTimerSec <= 0f) {
        activeLandingReaction = null
      }
    }
    camLandingDipY += (0f - camLandingDipY) * (dt * 7.5f).coerceAtMost(1f)
    camImpactShake = max(0f, camImpactShake - dt * 1.4f)

    if (weaponCooldownSec > 0f) weaponCooldownSec = max(0f, weaponCooldownSec - dt)
    if (weaponAimTimerSec > 0f) weaponAimTimerSec = max(0f, weaponAimTimerSec - dt)
    if (muzzleFlashTimerSec > 0f) muzzleFlashTimerSec = max(0f, muzzleFlashTimerSec - dt)
    if (comboWindowSec > 0f) comboWindowSec = max(0f, comboWindowSec - dt)
    if (isScoped && equippedWeapon != WeaponType.FISTS) {
      val targetAimPitch = (-camPitchRad).coerceIn(-0.65f, 1.15f)
      playerAimPitchRad += (targetAimPitch - playerAimPitchRad) * (dt * 14f).coerceAtMost(1f)
    } else if (weaponAimTimerSec <= 0f || equippedWeapon == WeaponType.FISTS) {
      playerAimPitchRad += (0f - playerAimPitchRad) * (dt * 10f).coerceAtMost(1f)
      if (abs(playerAimPitchRad) < 0.005f) playerAimPitchRad = 0f
    }

    if (isReloading) {
      if (equippedWeapon == WeaponType.FISTS || isPlayerEliminated) {
        isReloading = false
        reloadElapsedSec = 0f
        onReloadStopAudio?.invoke()
      } else {
        reloadElapsedSec += dt
        if (reloadElapsedSec >= reloadTotalSec) {
          weaponMagAmmo[equippedWeapon] = effectiveMagazineSize(equippedWeapon)
          isReloading = false
          reloadElapsedSec = 0f
          onReloadStopAudio?.invoke()
          onCombatSfx?.invoke(CombatSfxEvent.CASH)
        }
      }
    }
  }

  private fun stepSkydiveSmoke(dt: Float) {
    val smokeIter = skydiveSmokePuffs.iterator()
    while (smokeIter.hasNext()) {
      val p = smokeIter.next()
      p.ageSec += dt
      if (p.ageSec >= p.maxAgeSec) {
        smokeIter.remove()
      } else {
        p.x += p.vx * dt
        p.y += p.vy * dt
        p.z += p.vz * dt
        val drag = (1f - dt * 1.4f).coerceIn(0.6f, 1f)
        p.vx *= drag
        p.vz *= drag
        p.vy += 1.6f * dt
      }
    }

    if (!isPlaying || isPlayerEliminated || (dropPhase != DropPhase.FREEFALL && dropPhase != DropPhase.PARACHUTE)) {
      skydiveSmokeSpawnAccumSec = 0f
      return
    }

    val isDive = dropPhase == DropPhase.FREEFALL && (isSkydiveDiving || skydiveDiveBlend > 0.35f)
    val spawnInterval =
      when {
        isDive -> 0.022f
        dropPhase == DropPhase.FREEFALL -> 0.036f
        else -> 0.068f
      }
    skydiveSmokeSpawnAccumSec += dt
    while (skydiveSmokeSpawnAccumSec >= spawnInterval) {
      skydiveSmokeSpawnAccumSec -= spawnInterval
      skydiveSmokeFootSign = -skydiveSmokeFootSign
      val side = skydiveSmokeFootSign
      val rightX = cos(playerYawRad)
      val rightZ = -sin(playerYawRad)
      val backX = -sin(playerYawRad)
      val backZ = -cos(playerYawRad)
      val swirl = sin(worldTimeSec * 11.5f + side * 1.7f) * 0.16f

      // Emit thick Call of Duty-style tactical smoke from beneath the character & boots
      val spawnX = playerX + rightX * (side * 0.22f + swirl) + backX * (if (isDive) 0.18f else 0.45f)
      val spawnZ = playerZ + rightZ * (side * 0.22f + swirl) + backZ * (if (isDive) 0.18f else 0.45f)
      val spawnY =
        when {
          isDive -> playerY - 0.12f + (if (side > 0f) 0.52f else -0.22f)
          dropPhase == DropPhase.FREEFALL -> playerY - 0.18f
          else -> playerY - 0.12f
        }

      val driftVx = -horizVelX * 0.12f + rightX * (side * 0.55f + swirl * 1.8f)
      val driftVz = -horizVelZ * 0.12f + rightZ * (side * 0.55f + swirl * 1.8f)
      val driftVy = if (isDive) 5.2f else if (dropPhase == DropPhase.FREEFALL) 3.4f else 1.8f

      if (skydiveSmokePuffs.size >= 56) {
        skydiveSmokePuffs.removeAt(0)
      }
      skydiveSmokePuffs +=
        SkydiveSmokePuff(
          x = spawnX,
          y = spawnY,
          z = spawnZ,
          vx = driftVx,
          vy = driftVy,
          vz = driftVz,
          maxAgeSec = if (isDive) 1.35f else if (dropPhase == DropPhase.FREEFALL) 1.15f else 0.90f,
          startRadius = if (isDive) 0.26f else 0.20f,
          endRadius = if (isDive) 1.78f else if (dropPhase == DropPhase.FREEFALL) 1.38f else 0.96f,
          isDiveFlare = isDive,
        )
    }
  }

  // ---------------------------------------------------------
  // REAL FLYING 3D BULLET PROJECTILE PHYSICS & HIT-ZONES
  // ---------------------------------------------------------
  private fun stepBullets(dt: Float) {
    val iter = bulletProjectiles.iterator()
    while (iter.hasNext()) {
      val b = iter.next()
      b.prevX = b.x
      b.prevY = b.y
      b.prevZ = b.z

      // Step flight forward with subtle realistic long-range gravity drop
      b.x += b.vx * dt
      b.y += b.vy * dt - 1.6f * dt * dt
      b.z += b.vz * dt
      b.ageSec += dt

      val stepDist = hypot(hypot(b.x - b.prevX, b.z - b.prevZ), b.y - b.prevY)
      b.remainingDist -= stepDist
      if (hypot(b.prevX - b.startX, b.prevZ - b.startZ) > MAX_COMBAT_RANGE_M) {
        iter.remove()
        continue
      }

      // 1. Defer ground impact check until AFTER enemy & wall segment tests so fast bullets
      // that pass through an enemy early in the frame don't vanish if the far endpoint hits terrain.
      val groundY = computeGroundHeight(b.x, b.z, b.y)
      val hitGroundAtEnd = b.y <= groundY + 0.04f

      // 2. Check wall / building / modular house AABB occlusion along 3D segment (glass has no collider)
      val segDx = b.x - b.prevX
      val segDy = b.y - b.prevY
      val segDz = b.z - b.prevZ
      val segLenXZ = hypot(segDx, segDz).coerceAtLeast(1e-4f)
      val segLen3D = hypot(segLenXZ, segDy).coerceAtLeast(1e-4f)
      val rdx = segDx / segLenXZ
      val rdz = segDz / segLenXZ
      val rdx3 = segDx / segLen3D
      val rdy3 = segDy / segLen3D
      val rdz3 = segDz / segLen3D

      var earliestWallT = segLenXZ + 0.01f
      var hitWall = false
      for (box in activeAabbColliders) {
        if (box.tag.contains("Sofa") || box.tag.contains("Table") || box.tag.contains("Bench")) {
          continue
        }
        val t3d =
          intersectRayAabb3D(
            b.prevX,
            b.prevY,
            b.prevZ,
            rdx3,
            rdy3,
            rdz3,
            box.minX,
            box.minY,
            box.minZ,
            box.maxX,
            box.maxY,
            box.maxZ,
            0f,
            segLen3D,
          )
        if (t3d != null) {
          val tWallXZ = (t3d / segLen3D) * segLenXZ
          if (tWallXZ < earliestWallT) {
            earliestWallT = tWallXZ
            hitWall = true
          }
        }
      }
      for (obox in world.orientedBoxColliders) {
        val tWall = CollisionSolver.intersectRayOrientedBoxXZ(b.prevX, b.prevZ, rdx, rdz, obox)
        if (tWall != null && tWall in 0f..segLenXZ && b.y in obox.minY..obox.maxY) {
          if (tWall < earliestWallT) {
            earliestWallT = tWall
            hitWall = true
          }
        }
      }

      // 2B. Check Gloo Wall Shield interception along bullet segment
      var earliestGlooT = earliestWallT
      var hitGlooWall: GlooWallState? = null
      val glooIter = glooWalls.iterator()
      while (glooIter.hasNext()) {
        val wall = glooIter.next()
        if (wall.hp <= 0f) continue
        if (b.y !in wall.y..(wall.y + 2.35f)) continue
        val tFrac = intersectSegmentGlooWall(b.prevX, b.prevZ, b.x, b.z, wall)
        if (tFrac != null) {
          val distAlong = tFrac * segLenXZ
          if (distAlong < earliestGlooT) {
            earliestGlooT = distAlong
            hitGlooWall = wall
          }
        }
      }
      if (hitGlooWall != null && earliestGlooT <= earliestWallT) {
        val frac = (earliestGlooT / segLenXZ).coerceIn(0f, 1f)
        val hx = b.prevX + segDx * frac
        val hy = b.prevY + (b.y - b.prevY) * frac
        val hz = b.prevZ + segDz * frac
        val traveled = hypot(hypot(hx - b.startX, hz - b.startZ), hy - b.startY)
        val glooDmg =
          if (b.attackerWeapon.isFirearm) {
            WeaponGlobalBalance.computeRealDamage(b.damage, traveled, b.maxRange) *
              (if (b.isFromBot) WeaponGlobalBalance.BOT_DAMAGE_MULT else 1f)
          } else {
            b.damage
          }
        hitGlooWall.hp = max(0f, hitGlooWall.hp - glooDmg)
        hitSparks += HitSparkState(hx, hy, hz, floatArrayOf(0.24f, 0.90f, 1.0f), durationSec = 0.22f)
        if (hitGlooWall.hp <= 0f) {
          glooWalls.remove(hitGlooWall)
          hitSparks += HitSparkState(hitGlooWall.x, hitGlooWall.y + 1.0f, hitGlooWall.z, floatArrayOf(0.55f, 0.96f, 1.0f), durationSec = 0.36f)
        }
        iter.remove()
        continue
      }

      // 3. Branch enemy vs player projectile collisions
      if (b.fromEnemy) {
        var bestHitDist = earliestWallT
        var playerHitY = b.y
        var hitPlayer = false
        var bestBot: PedestrianRuntimeState? = null
        var bestBotHitY = b.y

        if (isPlaying && dropPhase == DropPhase.GROUND && activeVehicle == null && activeBoat == null && !isSwimming &&
          hypot(playerX - b.startX, playerZ - b.startZ) <= MAX_COMBAT_RANGE_M
        ) {
          val tHit = intersectSegmentCircleXZ(b.prevX, b.prevZ, b.x, b.z, playerX, playerZ, 0.52f)
          if (tHit != null) {
            val distAlong = tHit * segLenXZ
            val hitY = b.prevY + (b.y - b.prevY) * tHit
            if (distAlong < bestHitDist && hitY in playerY..(playerY + 1.68f)) {
              bestHitDist = distAlong
              playerHitY = hitY
              hitPlayer = true
            }
          }
        }

        val attackerIsFriend = b.attackerId != null && pedestrians.firstOrNull { it.id == b.attackerId }?.isFriend == true
        for (ped in pedestrians) {
          if (ped.reactionState == NpcReactionState.KNOCKED_DOWN || ped.id == b.attackerId) continue
          if (attackerIsFriend && ped.isFriend) continue
          if (hypot(ped.x - b.startX, ped.z - b.startZ) > MAX_COMBAT_RANGE_M) continue
          val tHit = intersectSegmentCircleXZ(b.prevX, b.prevZ, b.x, b.z, ped.x, ped.z, 0.54f)
          if (tHit != null) {
            val distAlong = tHit * segLenXZ
            val hitY = b.prevY + (b.y - b.prevY) * tHit
            if (distAlong < bestHitDist && hitY in ped.y..(ped.y + 1.75f)) {
              bestHitDist = distAlong
              bestBot = ped
              bestBotHitY = hitY
              hitPlayer = false
            }
          }
        }

        if (hitPlayer && !isPlayerEliminated) {
          val zone = if (playerHitY - playerY >= ENEMY_HEAD_ZONE_MIN_Y) HitZone.HEAD else HitZone.TORSO
          val traveled = hypot(hypot(playerX - b.startX, playerZ - b.startZ), playerHitY - b.startY)
          val hitDamage =
            if (b.attackerWeapon.isFirearm) {
              WeaponGlobalBalance.computeRealDamage(b.damage, traveled, b.maxRange) *
                (if (b.isFromBot) WeaponGlobalBalance.BOT_DAMAGE_MULT else 1f)
            } else {
              b.damage
            }
          applyIncomingDamageToPlayer(
            rawDamage = hitDamage,
            hitZone = zone,
            attackerId = b.attackerId,
            attackerName = b.attackerName,
            attackerWeapon = b.attackerWeapon,
            armorPenetration = b.armorPenetration,
          )
          hitSparks += HitSparkState(playerX, playerHitY, playerZ, floatArrayOf(1.0f, 0.25f, 0.20f))
          onCombatSfx?.invoke(CombatSfxEvent.HIT)
          iter.remove()
          continue
        }
        if (bestBot != null) {
          val localHitY = bestBotHitY - bestBot.y
          val zone =
            when {
              localHitY >= ENEMY_HEAD_ZONE_MIN_Y -> HitZone.HEAD
              localHitY >= 0.50f -> HitZone.TORSO
              else -> HitZone.LEGS
            }
          val traveled = hypot(hypot(bestBot.x - b.startX, bestBot.z - b.startZ), bestBotHitY - b.startY)
          val baseHitDmg =
            if (b.attackerWeapon.isFirearm) {
              WeaponGlobalBalance.computeRealDamage(b.damage, traveled, b.maxRange) *
                (if (b.isFromBot) WeaponGlobalBalance.BOT_DAMAGE_MULT else 1f)
            } else {
              b.damage
            }
          val attackerPed = b.attackerId?.let { id -> pedestrians.firstOrNull { it.id == id } }
          applyDamageToPedestrian(
            ped = bestBot,
            damage = baseHitDmg * (if (zone == HitZone.HEAD) 1.65f else 1.0f),
            knockbackSpeed = b.knockback,
            dirX = rdx,
            dirZ = rdz,
            hitZone = zone,
            fromGunfire = true,
            fromPlayer = false,
            attackerBot = attackerPed,
            armorPenetration = b.armorPenetration,
          )
          onCombatSfx?.invoke(CombatSfxEvent.HIT)
          iter.remove()
          continue
        }
        if (hitWall) {
          val wx = b.prevX + rdx * earliestWallT
          val wz = b.prevZ + rdz * earliestWallT
          hitSparks += HitSparkState(wx, b.y, wz, floatArrayOf(1.0f, 0.78f, 0.28f))
          iter.remove()
          continue
        }
      } else {
        // 3B. Check living Pedestrians & upright Ejected NPCs along segment
        var bestHitDist = earliestWallT
        var bestPed: PedestrianRuntimeState? = null
        var bestEjected: EjectedNpcState? = null
        var bestHitY = b.y

        for (ped in pedestrians) {
          if (ped.reactionState == NpcReactionState.KNOCKED_DOWN || ped.isFriend) continue
          if (hypot(ped.x - b.startX, ped.z - b.startZ) > MAX_COMBAT_RANGE_M) continue
          val tHit = intersectSegmentCircleXZ(b.prevX, b.prevZ, b.x, b.z, ped.x, ped.z, 0.56f)
          if (tHit != null) {
            val distAlong = tHit * segLenXZ
            val hitY = b.prevY + (b.y - b.prevY) * tHit
            if (distAlong < bestHitDist && hitY in ped.y..(ped.y + 1.75f)) {
              bestHitDist = distAlong
              bestPed = ped
              bestEjected = null
              bestHitY = hitY
            }
          }
        }
        for (ped in policeOfficers) {
          if (ped.reactionState == NpcReactionState.KNOCKED_DOWN || ped.isFriend) continue
          if (hypot(ped.x - b.startX, ped.z - b.startZ) > MAX_COMBAT_RANGE_M) continue
          val tHit = intersectSegmentCircleXZ(b.prevX, b.prevZ, b.x, b.z, ped.x, ped.z, 0.56f)
          if (tHit != null) {
            val distAlong = tHit * segLenXZ
            val hitY = b.prevY + (b.y - b.prevY) * tHit
            if (distAlong < bestHitDist && hitY in ped.y..(ped.y + 1.75f)) {
              bestHitDist = distAlong
              bestPed = ped
              bestEjected = null
              bestHitY = hitY
            }
          }
        }

        for (npc in ejectedNpcs) {
          if (npc.isDead || npc.inWater || npc.fallProgress > 0.6f) continue
          if (hypot(npc.x - b.startX, npc.z - b.startZ) > MAX_COMBAT_RANGE_M) continue
          val tHit = intersectSegmentCircleXZ(b.prevX, b.prevZ, b.x, b.z, npc.x, npc.z, 0.56f)
          if (tHit != null) {
            val distAlong = tHit * segLenXZ
            val hitY = b.prevY + (b.y - b.prevY) * tHit
            if (distAlong < bestHitDist && hitY in npc.y..(npc.y + 1.75f)) {
              bestHitDist = distAlong
              bestEjected = npc
              bestPed = null
              bestHitY = hitY
            }
          }
        }

        when {
          bestPed != null -> {
            val localHitY = bestHitY - bestPed.y
            val zone =
              when {
                localHitY >= ENEMY_HEAD_ZONE_MIN_Y -> HitZone.HEAD
                localHitY >= 0.50f -> HitZone.TORSO
                else -> HitZone.LEGS
              }
            val traveled = hypot(hypot(bestPed.x - b.startX, bestPed.z - b.startZ), bestHitY - b.startY)
            val baseHitDmg =
              if (b.attackerWeapon.isFirearm) {
                WeaponGlobalBalance.computeRealDamage(b.damage, traveled, b.maxRange)
              } else {
                b.damage
              }
            val zoneDamage =
              when (zone) {
                HitZone.HEAD -> max(baseHitDmg * 6.5f, 112f)
                HitZone.TORSO -> baseHitDmg
                HitZone.LEGS -> baseHitDmg * 0.72f
                HitZone.NONE -> baseHitDmg
              }
            applyDamageToPedestrian(
              ped = bestPed,
              damage = zoneDamage,
              knockbackSpeed = b.knockback * (if (zone == HitZone.HEAD) 1.35f else 1f),
              dirX = rdx,
              dirZ = rdz,
              hitZone = zone,
              fromGunfire = true,
              fromPlayer = true,
              armorPenetration = b.armorPenetration,
            )
            onCombatSfx?.invoke(if (zone == HitZone.HEAD) CombatSfxEvent.HEADSHOT else CombatSfxEvent.HIT)
            iter.remove()
            continue
          }
          bestEjected != null -> {
            val zone =
              when {
                bestHitY - bestEjected.y >= ENEMY_HEAD_ZONE_MIN_Y -> HitZone.HEAD
                bestHitY - bestEjected.y >= 0.50f -> HitZone.TORSO
                else -> HitZone.LEGS
              }
            val traveled = hypot(hypot(bestEjected.x - b.startX, bestEjected.z - b.startZ), bestHitY - b.startY)
            val baseHitDmg =
              if (b.attackerWeapon.isFirearm) {
                WeaponGlobalBalance.computeRealDamage(b.damage, traveled, b.maxRange)
              } else {
                b.damage
              }
            val zoneDamage = if (zone == HitZone.HEAD) max(baseHitDmg * 6.5f, 112f) else baseHitDmg
            applyDamageToEjectedNpc(bestEjected, zoneDamage, b.knockback, rdx, rdz, zone)
            onCombatSfx?.invoke(if (zone == HitZone.HEAD) CombatSfxEvent.HEADSHOT else CombatSfxEvent.HIT)
            iter.remove()
            continue
          }
          hitWall -> {
            val wx = b.prevX + rdx * earliestWallT
            val wz = b.prevZ + rdz * earliestWallT
            spawnImpactBurst(wx, b.y, wz, floatArrayOf(1.0f, 0.90f, 0.65f), particleCount = 3, isHeadshot = false)
            iter.remove()
            continue
          }
        }
      }

      if (hitGroundAtEnd) {
        hitSparks += HitSparkState(b.x, groundY + 0.08f, b.z, floatArrayOf(1.0f, 0.80f, 0.35f))
        iter.remove()
        continue
      }

      if (b.remainingDist <= 0f || b.ageSec > 2.2f || hypot(b.x - b.startX, b.z - b.startZ) > MAX_COMBAT_RANGE_M) {
        iter.remove()
      }
    }
  }

  // ---------------------------------------------------------
  // PLAYER COMBAT, SITTING, SCOPE & FRIENDSHIP ACTIONS
  // ---------------------------------------------------------

  @Synchronized
  fun toggleSit(): Boolean {
    if (!isPlaying || isPaused || isGunShopOpen || isStyleShopOpen || isPlayerEliminated) return false
    if (activeVehicle != null || activeBoat != null || activeCarjack != null || isSwimming) {
      return false
    }
    isSitting = !isSitting
    if (isSitting) {
      isProne = false
      isHoldingGlooWall = false
      isHoldingFragGrenade = false
      input.autoSprint = false
      isScoped = false
      activeAttackMove = null
      attackTimerSec = 0f
      playerSpeedNorm = 0f
      weaponAimTimerSec = 0f
      onCombatSfx?.invoke(CombatSfxEvent.EMOTE_LOCAL)
    }
    return isSitting
  }

  @Synchronized
  fun toggleProne(): Boolean {
    if (!isPlaying || isPaused || isGunShopOpen || isStyleShopOpen || isPlayerEliminated) return false
    if (activeVehicle != null || activeBoat != null || activeCarjack != null || isSwimming || !isGrounded) {
      return false
    }
    isProne = !isProne
    if (isProne) {
      isSitting = false
      isHoldingGlooWall = false
      isHoldingFragGrenade = false
      input.autoSprint = false
      isScoped = false
      activeAttackMove = null
      attackTimerSec = 0f
      playerSpeedNorm = 0f
      weaponAimTimerSec = 0f
    }
    return isProne
  }

  @Synchronized
  fun toggleAutoSprint(): Boolean {
    if (!isPlaying || isPaused || isGunShopOpen || isBagOpen || isStyleShopOpen || isPlayerEliminated) {
      input.autoSprint = false
      return false
    }
    if (activeVehicle != null || activeBoat != null || activeCarjack != null || activeParkour != null) {
      input.autoSprint = false
      return false
    }
    input.autoSprint = !input.autoSprint
    if (input.autoSprint) {
      isSitting = false
      isProne = false
      isScoped = false
      activeAttackMove = null
      attackTimerSec = 0f
    }
    return input.autoSprint
  }

  @Synchronized
  fun cancelAutoSprint(): Boolean {
    val wasActive = input.autoSprint || mapAutoSprintTarget != null
    input.autoSprint = false
    mapAutoSprintTarget = null
    return wasActive
  }

  @Synchronized
  fun toggleScope(): Boolean {
    if (!canActOnFootCombat() || equippedWeapon == WeaponType.FISTS) {
      isScoped = false
      return false
    }
    isHoldingGlooWall = false
    isHoldingFragGrenade = false
    isSitting = false
    isScoped = !isScoped
    if (isScoped) {
      input.autoSprint = false
      // Preserve the exact camera aim direction (where the player is looking/aiming)
      // and turn the character body to match downrange.
      playerYawRad = normalizeAngleRad(camYawRad + PI.toFloat())
      camPitchRad = camPitchRad.coerceIn(-1.08f, 0.35f)
      if (input.aimPrecisionMode != "Full Control") {
        val lockRange = equippedWeapon.range * activeArmoryModifiers.rangeMult
        snapAimToEnemyBody(maxDist = lockRange, minDot = 0.72f, lerpAlpha = 1f)
      }
    } else if (camPitchRad >= -0.02f) {
      camPitchRad = CAM_THIRD_PERSON_DEFAULT_PITCH_RAD
    }
    return isScoped
  }

  @Synchronized
  fun befriendNearbyNpc(): Boolean {
    if (!canActOnFootCombat()) return false
    val candidate = nearbyFriendCandidate ?: return false
    val currentFriends = pedestrians.count { it.isFriend }
    if (currentFriends >= 3) {
      showBanner("SQUAD FULL (MAX 3 FRIENDS)")
      return false
    }
    candidate.isFriend = true
    candidate.friendSlot = currentFriends
    candidate.reactionState = NpcReactionState.COMPANION
    candidate.hp = candidate.maxHp
    candidate.panicTimerSec = 0f
    candidate.armsUpNorm = 0f
    candidate.hitReactZone = HitZone.NONE
    candidate.hitReactTimerSec = 0f
    candidate.isHostileTarget = false
    candidate.attackMove = null
    hitSparks += HitSparkState(candidate.x, 1.85f, candidate.z, floatArrayOf(0.22f, 0.96f, 0.72f), durationSec = 0.45f)
    onCombatSfx?.invoke(CombatSfxEvent.FRIEND)
    showBanner("FRIEND JOINED YOUR SQUAD!")
    nearbyFriendCandidate = null
    return true
  }

  @Synchronized
  fun dismissFriends() {
    for (ped in pedestrians) {
      if (ped.isFriend) {
        ped.isFriend = false
        ped.sitProgress = 0f
        ped.reactionState = NpcReactionState.STROLLING
      }
    }
    showBanner("FRIENDS DISMISSED")
  }

  @Synchronized
  fun triggerPunch() {
    if (!canActOnFootCombat()) return
    isScoped = false
    input.punchQueued = true
  }

  @Synchronized
  fun triggerKick() {
    if (!canActOnFootCombat()) return
    isScoped = false
    input.kickQueued = true
  }

  @Synchronized
  fun openGunShop() {
    if (isPlayerEliminated) return
    isPaused = false
    isBagOpen = false
    isStyleShopOpen = false
    isGunShopOpen = true
    isSitting = false
    isScoped = false
  }

  @Synchronized
  fun closeGunShop() {
    isGunShopOpen = false
    armoryPreviewMode = ArmoryPreviewMode.GUN_ONLY
    armoryPreviewWeapon = null
    armoryPreviewYawOffsetRad = 0f
  }

  @Synchronized
  fun openBag() {
    if (!isPlaying || isPlayerEliminated) return
    isPaused = false
    isGunShopOpen = false
    isStyleShopOpen = false
    isBagOpen = true
    isScoped = false
  }

  @Synchronized
  fun closeBag() {
    isBagOpen = false
  }

  @Synchronized
  fun toggleBag(): Boolean {
    if (isPlayerEliminated) return false
    if (isBagOpen) closeBag() else openBag()
    return isBagOpen
  }

  @Synchronized
  fun useQuickMedkit(): Boolean {
    if (!isPlaying || isPlayerEliminated) return false
    val med = bagItems.firstOrNull { it.kind == LootItemKind.MEDKIT }
    if (med == null) {
      showBanner("NO MEDKITS IN BAG")
      return false
    }
    if (playerHealth >= PLAYER_MAX_HP - 0.5f) {
      showBanner("HEALTH ALREADY FULL")
      return false
    }
    bagItems.remove(med)
    playerHealth = min(PLAYER_MAX_HP, playerHealth + med.kind.healAmount)
    onCombatSfx?.invoke(CombatSfxEvent.FRIEND)
    showBanner("MEDKIT USED · HP ${playerHealth.toInt()}")
    return true
  }

  fun currentGlooWallCount(): Int =
    playerReserveGlooWalls + bagItems.count { it.kind == LootItemKind.GLOO_WALL }

  @Synchronized
  fun computeGlooWallPreviewPose(): GlooWallPreviewPose? {
    if (!isHoldingGlooWall || !canActOnFootCombat() || isSwimming || currentGlooWallCount() <= 0) {
      return null
    }
    val aimYaw = normalizeAngleRad(camYawRad + PI.toFloat())
    val rawX = playerX + sin(aimYaw) * 2.25f
    val rawZ = playerZ + cos(aimYaw) * 2.25f
    val clamped = CollisionSolver.clampSwimmerToWorld(rawX, rawZ)
    val previewY = computeGroundHeight(clamped.first, clamped.second, playerY + 0.4f)
    return GlooWallPreviewPose(
      x = clamped.first,
      y = previewY,
      z = clamped.second,
      yawRad = aimYaw,
    )
  }

  @Synchronized
  fun toggleArmGlooWall(): Boolean {
    if (!canActOnFootCombat() || isSwimming) {
      isHoldingGlooWall = false
      return false
    }
    if (isHoldingGlooWall) {
      isHoldingGlooWall = false
      showBanner("GLOO WALL STOWED")
      return false
    }
    if (currentGlooWallCount() <= 0) {
      showBanner("NO GLOO WALLS LEFT")
      return false
    }
    isHoldingGlooWall = true
    isHoldingFragGrenade = false
    selectedSingleThrowableIsFrag = false
    isSitting = false
    isProne = false
    isScoped = false
    sniperHoldScoping = false
    isReloading = false
    reloadElapsedSec = 0f
    onReloadStopAudio?.invoke()
    activeEmoteType = EmoteType.NONE
    activeEmoteTimerSec = 0f
    activeAttackMove = null
    attackTimerSec = 0f
    playerYawRad = normalizeAngleRad(camYawRad + PI.toFloat())
    showBanner("GLOO IN HAND · AIM & TAP FIRE TO PLACE")
    return true
  }

  @Synchronized
  fun deployPlayerGlooWallAtAim(): Boolean {
    val aimYaw = normalizeAngleRad(camYawRad + PI.toFloat())
    playerYawRad = aimYaw
    isHoldingGlooWall = false
    return deployPlayerGlooWallInternal(aimYaw)
  }

  @Synchronized
  fun deployPlayerGlooWall(): Boolean {
    isHoldingGlooWall = false
    return deployPlayerGlooWallInternal(playerYawRad)
  }

  private fun deployPlayerGlooWallInternal(aimYawRad: Float): Boolean {
    if (!canActOnFootCombat()) return false
    val bagGlooIdx = bagItems.indexOfFirst { it.kind == LootItemKind.GLOO_WALL }
    when {
      playerReserveGlooWalls > 0 -> playerReserveGlooWalls--
      bagGlooIdx >= 0 -> bagItems.removeAt(bagGlooIdx)
      else -> {
        showBanner("NO GLOO WALLS LEFT")
        return false
      }
    }
    val rawX = playerX + sin(aimYawRad) * 2.25f
    val rawZ = playerZ + cos(aimYawRad) * 2.25f
    val clamped = CollisionSolver.clampSwimmerToWorld(rawX, rawZ)
    val wallX = clamped.first
    val wallZ = clamped.second
    val wallY = computeGroundHeight(wallX, wallZ, playerY)
    glooWalls +=
      GlooWallState(
        id = "gloo_${++glooUidSeq}",
        ownerId = "player",
        x = wallX,
        y = wallY,
        z = wallZ,
        yawRad = aimYawRad,
        isPlayerOwned = true,
      )
    hitSparks += HitSparkState(wallX, wallY + 1.0f, wallZ, floatArrayOf(0.24f, 0.90f, 1.0f), durationSec = 0.35f)
    onCombatSfx?.invoke(CombatSfxEvent.CLIMB)
    showBanner("GLOO WALL DEPLOYED!")
    return true
  }

  @Synchronized
  fun toggleSingleThrowableType(): Boolean {
    selectedSingleThrowableIsFrag = !selectedSingleThrowableIsFrag
    if (selectedSingleThrowableIsFrag) {
      isHoldingGlooWall = false
    } else {
      isHoldingFragGrenade = false
    }
    showBanner(if (selectedSingleThrowableIsFrag) "THROWABLE: FRAG GRENADE" else "THROWABLE: GLOO WALL")
    return selectedSingleThrowableIsFrag
  }

  @Synchronized
  fun deployActiveSingleThrowable(): Boolean =
    if (selectedSingleThrowableIsFrag) toggleArmFragGrenade() else toggleArmGlooWall()

  @Synchronized
  fun toggleArmFragGrenade(): Boolean {
    if (!canActOnFootCombat() || isSwimming) {
      isHoldingFragGrenade = false
      return false
    }
    if (isHoldingFragGrenade) {
      isHoldingFragGrenade = false
      showBanner("FRAG GRENADE STOWED")
      return false
    }
    if (playerReserveFragGrenades <= 0) {
      showBanner("NO FRAG GRENADES LEFT")
      return false
    }
    isHoldingFragGrenade = true
    isHoldingGlooWall = false
    selectedSingleThrowableIsFrag = true
    isSitting = false
    isProne = false
    isScoped = false
    sniperHoldScoping = false
    isReloading = false
    reloadElapsedSec = 0f
    onReloadStopAudio?.invoke()
    activeEmoteType = EmoteType.NONE
    activeEmoteTimerSec = 0f
    activeAttackMove = null
    attackTimerSec = 0f
    playerYawRad = normalizeAngleRad(camYawRad + PI.toFloat())
    showBanner("FRAG IN HAND · AIM (MAX 30m) & TAP FIRE TO THROW")
    return true
  }

  @Synchronized
  fun computeFragGrenadeTrajectory(
    originX: Float? = null,
    originY: Float? = null,
    originZ: Float? = null,
    requireHolding: Boolean = true,
  ): FragGrenadePreviewPose? {
    if (requireHolding && (!isHoldingFragGrenade || !canActOnFootCombat() || isSwimming || playerReserveFragGrenades <= 0)) {
      return null
    }
    val aimYaw = normalizeAngleRad(camYawRad + PI.toFloat())
    val fwdX = sin(aimYaw)
    val fwdZ = cos(aimYaw)
    // Right-hand side of player in right-handed OpenGL (+Y up): cross(fwd, up) = (-cos(yaw), 0, sin(yaw))
    val rightX = -cos(aimYaw)
    val rightZ = sin(aimYaw)

    val startX =
      when {
        originX != null && originX.isFinite() -> originX
        lastFragHandWorldX.isFinite() -> lastFragHandWorldX
        else -> playerX + rightX * 0.28f + fwdX * 0.36f
      }
    val startY =
      when {
        originY != null && originY.isFinite() -> originY
        lastFragHandWorldY.isFinite() -> lastFragHandWorldY
        else -> playerY + 1.32f - sitProgress * 0.30f
      }
    val startZ =
      when {
        originZ != null && originZ.isFinite() -> originZ
        lastFragHandWorldZ.isFinite() -> lastFragHandWorldZ
        else -> playerZ + rightZ * 0.28f + fwdZ * 0.36f
      }

    // Map camera pitch cleanly to throw distance inside [5m..30m] (never exceeds 30m).
    // Pitch ~0.75 (looking down) -> 5m close drop; pitch <= -0.18 (level/slightly up) -> full 30m.
    val pitchNorm = ((0.75f - camPitchRad) / 0.93f).coerceIn(0f, 1f)
    val targetRange = (5.0f + pitchNorm * (FRAG_GRENADE_MAX_RANGE_M - 5.0f)).coerceIn(5.0f, FRAG_GRENADE_MAX_RANGE_M)
    val horizSpeed = (10.5f + pitchNorm * 9.5f).coerceIn(10.5f, 20.0f)
    val estTime = (targetRange / horizSpeed).coerceIn(0.45f, 1.85f)
    val estTargetX = startX + fwdX * targetRange
    val estTargetZ = startZ + fwdZ * targetRange
    val estGroundY = computeGroundHeight(estTargetX, estTargetZ, playerY + 1.0f)
    val launchVy =
      (((estGroundY - startY) + 0.5f * FRAG_GRENADE_GRAVITY * estTime * estTime) / estTime)
        .coerceIn(2.6f, 12.2f)
    val launchVx = fwdX * horizSpeed
    val launchVz = fwdZ * horizSpeed

    val points = ArrayList<FragGrenadeTrajectoryPoint>(40)
    points += FragGrenadeTrajectoryPoint(startX, startY, startZ)

    var curX = startX
    var curY = startY
    var curZ = startZ
    var curVy = launchVy
    var landX = startX
    var landY = startY
    var landZ = startZ
    var elapsed = 0f
    val dtStep = 0.04f

    for (step in 0 until 85) {
      val nextVy = curVy - FRAG_GRENADE_GRAVITY * dtStep
      val nx = curX + launchVx * dtStep
      val ny = curY + nextVy * dtStep
      val nz = curZ + launchVz * dtStep
      val nextElapsed = elapsed + dtStep

      val dxStart = nx - startX
      val dzStart = nz - startZ
      val horizDist = hypot(dxStart, dzStart)
      if (horizDist >= FRAG_GRENADE_MAX_RANGE_M) {
        val ratio = ((FRAG_GRENADE_MAX_RANGE_M - hypot(curX - startX, curZ - startZ)) /
          (horizDist - hypot(curX - startX, curZ - startZ)).coerceAtLeast(1e-4f)).coerceIn(0f, 1f)
        val cx = curX + (nx - curX) * ratio
        val cz = curZ + (nz - curZ) * ratio
        val cy = curY + (ny - curY) * ratio
        val gY = computeGroundHeight(cx, cz, cy + 0.8f)
        val clampedY = max(cy, gY + 0.08f)
        points += FragGrenadeTrajectoryPoint(cx, clampedY, cz)
        landX = cx
        landZ = cz
        landY = gY + 0.08f
        elapsed += dtStep * ratio
        break
      }

      // Check solid wall / building collision along this trajectory segment
      val segDx = nx - curX
      val segDz = nz - curZ
      val segLenXZ = hypot(segDx, segDz).coerceAtLeast(1e-4f)
      val rdx = segDx / segLenXZ
      val rdz = segDz / segLenXZ
      var wallHitT: Float? = null
      for (box in activeAabbColliders) {
        if (box.tag.contains("Sofa") || box.tag.contains("Table") || box.tag.contains("Bench")) continue
        val tWall = intersectRayAabbXZ(curX, curZ, rdx, rdz, box.minX, box.minZ, box.maxX, box.maxZ)
        if (tWall != null && tWall in 0f..segLenXZ && ny in box.minY..box.maxY) {
          if (wallHitT == null || tWall < wallHitT) wallHitT = tWall
        }
      }
      for (obox in world.orientedBoxColliders) {
        val tWall = CollisionSolver.intersectRayOrientedBoxXZ(curX, curZ, rdx, rdz, obox)
        if (tWall != null && tWall in 0f..segLenXZ && ny in obox.minY..obox.maxY) {
          if (wallHitT == null || tWall < wallHitT) wallHitT = tWall
        }
      }
      if (wallHitT != null) {
        val f = (wallHitT / segLenXZ).coerceIn(0f, 1f)
        val hx = curX + segDx * f
        val hz = curZ + segDz * f
        val hy = curY + (ny - curY) * f
        points += FragGrenadeTrajectoryPoint(hx, hy, hz)
        val gY = computeGroundHeight(hx, hz, hy + 0.5f)
        landX = hx
        landZ = hz
        landY = gY + 0.08f
        elapsed += dtStep * f
        break
      }

      val groundY = computeGroundHeight(nx, nz, curY + 0.5f)
      if (ny <= groundY + 0.08f) {
        val prevClear = (curY - (groundY + 0.08f)).coerceAtLeast(0f)
        val drop = (curY - ny).coerceAtLeast(1e-4f)
        val f = (prevClear / drop).coerceIn(0f, 1f)
        val lx = curX + (nx - curX) * f
        val lz = curZ + (nz - curZ) * f
        val ly = groundY + 0.08f
        points += FragGrenadeTrajectoryPoint(lx, ly, lz)
        landX = lx
        landZ = lz
        landY = ly
        elapsed += dtStep * f
        break
      }

      curX = nx
      curY = ny
      curZ = nz
      curVy = nextVy
      elapsed = nextElapsed
      points += FragGrenadeTrajectoryPoint(curX, curY, curZ)
      landX = curX
      landY = groundY + 0.08f
      landZ = curZ
    }

    val finalHorizRange = hypot(landX - startX, landZ - startZ).coerceIn(0f, FRAG_GRENADE_MAX_RANGE_M)
    return FragGrenadePreviewPose(
      startX = startX,
      startY = startY,
      startZ = startZ,
      landX = landX,
      landY = landY,
      landZ = landZ,
      vx = launchVx,
      vy = launchVy,
      vz = launchVz,
      flightTimeSec = elapsed.coerceIn(0.25f, 2.2f),
      horizontalRangeM = finalHorizRange,
      points = points,
    )
  }

  @Synchronized
  fun throwFragGrenade(): Boolean {
    if (!canActOnFootCombat()) return false
    if (playerReserveFragGrenades <= 0) {
      isHoldingFragGrenade = false
      showBanner("NO FRAG GRENADES LEFT")
      return false
    }
    val aimYaw = normalizeAngleRad(camYawRad + PI.toFloat())
    playerYawRad = aimYaw
    val traj = computeFragGrenadeTrajectory(requireHolding = false)
    isHoldingGlooWall = false
    isHoldingFragGrenade = false
    playerReserveFragGrenades--
    isSitting = false
    isProne = false
    isScoped = false
    sniperHoldScoping = false
    grenadeThrowAnimTimerSec = FRAG_GRENADE_THROW_ANIM_SEC
    val startX = traj?.startX ?: (playerX + sin(aimYaw) * 0.65f)
    val startY = traj?.startY ?: (playerY + 1.35f)
    val startZ = traj?.startZ ?: (playerZ + cos(aimYaw) * 0.65f)
    val launchVx = traj?.vx ?: (sin(aimYaw) * 13.5f)
    val launchVy = traj?.vy ?: 5.4f
    val launchVz = traj?.vz ?: (cos(aimYaw) * 13.5f)
    val fuseSec = ((traj?.flightTimeSec ?: 1.0f) + 0.30f).coerceIn(1.25f, 1.85f)
    fragGrenades +=
      FragGrenadeState(
        x = startX,
        y = startY,
        z = startZ,
        vx = launchVx,
        vy = launchVy,
        vz = launchVz,
        fuseSec = fuseSec,
      )
    onCombatSfx?.invoke(CombatSfxEvent.KICK)
    showBanner("FRAG GRENADE THROWN!")
    return true
  }

  private fun stepFragGrenades(dt: Float) {
    val iter = fragGrenades.iterator()
    while (iter.hasNext()) {
      val g = iter.next()
      val prevX = g.x
      val prevZ = g.z
      g.vy -= FRAG_GRENADE_GRAVITY * dt
      var nextX = g.x + g.vx * dt
      val nextY = g.y + g.vy * dt
      var nextZ = g.z + g.vz * dt
      val segDx = nextX - prevX
      val segDz = nextZ - prevZ
      val segLenXZ = hypot(segDx, segDz)
      if (segLenXZ > 1e-4f) {
        val rdx = segDx / segLenXZ
        val rdz = segDz / segLenXZ
        for (box in activeAabbColliders) {
          if (box.tag.contains("Sofa") || box.tag.contains("Table") || box.tag.contains("Bench")) continue
          val tWall = intersectRayAabbXZ(prevX, prevZ, rdx, rdz, box.minX, box.minZ, box.maxX, box.maxZ)
          if (tWall != null && tWall in 0f..segLenXZ && nextY in box.minY..box.maxY) {
            nextX = prevX + rdx * (tWall - 0.06f).coerceAtLeast(0f)
            nextZ = prevZ + rdz * (tWall - 0.06f).coerceAtLeast(0f)
            g.vx *= -0.28f
            g.vz *= -0.28f
            break
          }
        }
      }
      g.x = nextX
      g.y = nextY
      g.z = nextZ
      val groundY = computeGroundHeight(g.x, g.z, g.y + 0.5f)
      if (g.y <= groundY + 0.12f) {
        g.y = groundY + 0.12f
        g.vy = abs(g.vy) * 0.32f
        g.vx *= 0.62f
        g.vz *= 0.62f
      }
      g.fuseSec -= dt
      if (g.fuseSec <= 0f) {
        hitSparks += HitSparkState(g.x, g.y + 0.45f, g.z, floatArrayOf(1.0f, 0.45f, 0.12f), durationSec = 0.50f)
        hitSparks += HitSparkState(g.x + 0.8f, g.y + 0.85f, g.z, floatArrayOf(1.0f, 0.82f, 0.25f), durationSec = 0.42f)
        onCombatSfx?.invoke(CombatSfxEvent.GUN_HEAVY)
        camImpactShake = max(camImpactShake, 0.65f)
        var hitCount = 0
        fun applyBlastToPed(ped: PedestrianRuntimeState) {
          if (ped.reactionState == NpcReactionState.KNOCKED_DOWN || ped.isFriend) return
          val dx = ped.x - g.x
          val dz = ped.z - g.z
          val dist = hypot(dx, dz)
          if (dist <= g.blastRadius) {
            val falloff = (1f - (dist / g.blastRadius)).coerceIn(0.25f, 1f)
            val nx = if (dist > 0.05f) dx / dist else 0f
            val nz = if (dist > 0.05f) dz / dist else 1f
            applyDamageToPedestrian(
              ped = ped,
              damage = g.maxDamage * falloff,
              knockbackSpeed = 7.5f * falloff,
              dirX = nx,
              dirZ = nz,
              hitZone = HitZone.TORSO,
              fromGunfire = true,
              fromPlayer = true,
            )
            hitCount++
          }
        }
        for (ped in pedestrians) applyBlastToPed(ped)
        for (ped in policeOfficers) applyBlastToPed(ped)
        for (npc in ejectedNpcs) {
          if (npc.isDead || npc.inWater) continue
          val dx = npc.x - g.x
          val dz = npc.z - g.z
          val dist = hypot(dx, dz)
          if (dist <= g.blastRadius) {
            val falloff = (1f - (dist / g.blastRadius)).coerceIn(0.25f, 1f)
            val nx = if (dist > 0.05f) dx / dist else 0f
            val nz = if (dist > 0.05f) dz / dist else 1f
            applyDamageToEjectedNpc(npc, g.maxDamage * falloff, 6.5f * falloff, nx, nz, HitZone.TORSO)
            hitCount++
          }
        }
        alertNearbyPeople(g.x, g.z, radius = 36f, isGunfire = true)
        if (hitCount > 0) showBanner("FRAG BLAST · HIT ×$hitCount")
        iter.remove()
      }
    }
  }

  @Synchronized
  fun useOrEquipBagItem(uid: String): Boolean {
    val idx = bagItems.indexOfFirst { it.uid == uid }
    if (idx < 0) return false
    val item = bagItems[idx]
    return when (item.kind.category) {
      LootCategory.MEDICAL -> {
        if (playerHealth >= PLAYER_MAX_HP - 0.5f) {
          showBanner("HEALTH ALREADY FULL")
          false
        } else {
          bagItems.removeAt(idx)
          playerHealth = min(PLAYER_MAX_HP, playerHealth + item.kind.healAmount)
          onCombatSfx?.invoke(CombatSfxEvent.FRIEND)
          showBanner("MEDKIT USED · +${item.kind.healAmount.toInt()} HP")
          true
        }
      }
      LootCategory.GLOO_WALL -> {
        if (!canActOnFootCombat()) {
          showBanner("EXIT VEHICLE TO DEPLOY GLOO")
          false
        } else {
          bagItems.removeAt(idx)
          playerReserveGlooWalls++
          deployPlayerGlooWall()
        }
      }
      LootCategory.WEAPON -> {
        val weapon = item.kind.weapon ?: return false
        ownedWeapons += weapon
        equippedWeapon = weapon
        syncWeaponSlots(weapon)
        applyWorldWeaponModelToArmory(item.kind.modelAssetPath)
        onCombatSfx?.invoke(CombatSfxEvent.CASH)
        showBanner("EQUIPPED ${item.kind.displayName}")
        true
      }
      LootCategory.VEST -> {
        val prevLevel = playerVestLevel
        val prevDur = playerVestDurability
        bagItems.removeAt(idx)
        playerVestLevel = item.kind.armorLevel
        playerVestDurability = item.durability.coerceAtLeast(1f)
        if (prevLevel >= 3 && prevDur > 5f && bagItems.size < MAX_BAG_SLOTS) {
          val prevKind = if (prevLevel == 4) LootItemKind.VEST_LV4 else LootItemKind.VEST_LV3
          bagItems.add(BagItem("bag_${++lootUidSeq}", prevKind, prevDur))
        }
        onCombatSfx?.invoke(CombatSfxEvent.FRIEND)
        showBanner("EQUIPPED ${item.kind.displayName}")
        true
      }
      LootCategory.HELMET -> {
        val prevLevel = playerHelmetLevel
        val prevDur = playerHelmetDurability
        bagItems.removeAt(idx)
        playerHelmetLevel = item.kind.armorLevel
        playerHelmetDurability = item.durability.coerceAtLeast(1f)
        if (prevLevel >= 3 && prevDur > 5f && bagItems.size < MAX_BAG_SLOTS) {
          val prevKind = if (prevLevel == 4) LootItemKind.HELMET_LV4 else LootItemKind.HELMET_LV3
          bagItems.add(BagItem("bag_${++lootUidSeq}", prevKind, prevDur))
        }
        onCombatSfx?.invoke(CombatSfxEvent.FRIEND)
        showBanner("EQUIPPED ${item.kind.displayName}")
        true
      }
      LootCategory.CURRENCY, LootCategory.EVENT_ITEM -> false
      LootCategory.AMMO -> {
        bagItems.removeAt(idx)
        playerReserveAmmo = min(input.autoPickupAmmoLimit, playerReserveAmmo + 30)
        if (equippedWeapon != WeaponType.FISTS) {
          weaponMagAmmo[equippedWeapon] = effectiveMagazineSize(equippedWeapon)
        }
        onCombatSfx?.invoke(CombatSfxEvent.CASH)
        showBanner("USED AMMO BOX · RESERVE $playerReserveAmmo")
        true
      }
      LootCategory.ATTACHMENT -> {
        bagItems.removeAt(idx)
        playerAttachmentTier = min(3, playerAttachmentTier + 1)
        onCombatSfx?.invoke(CombatSfxEvent.FRIEND)
        showBanner("ATTACHED TIER $playerAttachmentTier OPTIC")
        true
      }
      LootCategory.GRENADE -> {
        bagItems.removeAt(idx)
        playerReserveFragGrenades = min(6, playerReserveFragGrenades + 1)
        onCombatSfx?.invoke(CombatSfxEvent.KICK)
        showBanner("FRAG GRENADE READY ($playerReserveFragGrenades)")
        true
      }
    }
  }

  @Synchronized
  fun removeBagItem(uid: String, dropToWorld: Boolean = true): Boolean {
    val idx = bagItems.indexOfFirst { it.uid == uid }
    if (idx < 0) return false
    val removed = bagItems.removeAt(idx)
    recomputeOwnedWeaponsFromPurchasedAndBag()
    if (dropToWorld) {
      val dropX = playerX + sin(playerYawRad) * 1.45f
      val dropZ = playerZ + cos(playerYawRad) * 1.45f
      val dropY = computeGroundHeight(dropX, dropZ, playerY + 0.4f)
      worldLootItems +=
        WorldLootItem(
          uid = "loot_${++lootUidSeq}",
          kind = removed.kind,
          x = dropX,
          y = dropY,
          z = dropZ,
          pickupCooldownSec = 3.2f,
        )
    }
    onCombatSfx?.invoke(CombatSfxEvent.KICK)
    showBanner("REMOVED ${removed.kind.displayName} (${bagItems.size}/$MAX_BAG_SLOTS)")
    return true
  }

  @Synchronized
  fun returnToLobby() {
    if (isPlaying && !matchCoinsAwarded && (matchElapsedSec >= 4f || npcDefeatedCount > matchStartKoCount)) {
      awardMatchCoinsIfNeeded(isEliminated = false)
      showBanner("MATCH COMPLETE · +$lastMatchCoinsEarned COINS SAVED")
    }
    isPlaying = false
    isPaused = false
    isGunShopOpen = false
    armoryPreviewMode = ArmoryPreviewMode.GUN_ONLY
    armoryPreviewWeapon = null
    armoryPreviewYawOffsetRad = 0f
    isStyleShopOpen = false
    isBagOpen = false
    isPlayerKnockedDown = false
    isPlayerEliminated = false
    isMatchWon = false
    isSpectatingKiller = false
    nextAutoZoneShrinkSec = 45f
    playerFallProgress = 0f
    playerKnockBleedoutSec = 0f
    allyRevivingPlayerId = null
    allyRevivingPlayerName = null
    allyReviveElapsedSec = 0f
    nearbyKnockedFriendId = null
    nearbyKnockedFriendName = null
    revivingFriendId = null
    reviveElapsedSec = 0f
    spectatedKillerPedId = null
    playerHealth = PLAYER_MAX_HP
    wantedLevel = 0
    policeDispatchDelaySec = 0f
    isPoliceDispatchPending = false
    policeSearchBlinkSec = 0f
    policeAlertStarCooldownSec = 0f
    policeBackupSpawnTimerSec = 0f
    dropPhase = DropPhase.GROUND
    activeVehicle = null
    activeBoat = null
    activeCarjack = null
    activeParkour = null
    isSitting = false
    isProne = false
    isScoped = false
    isHoldingGlooWall = false
    input.sprintHeld = false
    input.autoSprint = false
    mapAutoSprintTarget = null
    playerTrailHistory.clear()
    safeZoneCenterX = 0f
    safeZoneCenterZ = 0f
    safeZoneRadius = 240f
    safeZoneStage = 0
    sitProgress = 0f
    proneProgress = 0f
    lobbyHeroYawRad = 0f
    hitmarkerFlashSec = 0f
    lastKillFeedTimerSec = 0f
    lastKillFeedText = null
    killCrestTimerSec = 0f
    killCrestTargetName = null
    activeDamagePopups.clear()
    gunshotAlertMarkers.clear()
    resetRivalFightersForMatch()
    resetPoliceSystem()
    matchStarterWeapons.clear()
    recomputeOwnedWeaponsFromPurchasedAndBag()
    onEconomyChanged?.invoke()
  }

  @Synchronized
  fun startSpectatingKiller() {
    if (!isPlaying || !isPlayerEliminated) return
    ensureLiveSpectatedTarget()
    isSpectatingKiller = true
    val target = pedestrians.firstOrNull { it.id == spectatedKillerPedId }
      ?: policeOfficers.firstOrNull { it.id == spectatedKillerPedId }
    val label =
      if (target?.isPoliceOfficer == true) "VICE POLICE OFFICER"
      else target?.let { rivalDisplayName(it) } ?: eliminatedByName ?: "KILLER"
    showBanner("SPECTATING $label · VIEW ONLY")
  }

  @Synchronized
  fun openStyleShop() {
    isStyleShopOpen = true
    isGunShopOpen = false
    isBagOpen = false
  }

  @Synchronized
  fun closeStyleShop() {
    isStyleShopOpen = false
  }

  @Synchronized
  fun selectHeroCharacterModel(model: HeroCharacterModel) {
    selectedHeroModel = model
    onCombatSfx?.invoke(CombatSfxEvent.CASH)
    showBanner("CHARACTER: ${model.displayName}")
    onEconomyChanged?.invoke()
  }

  @Synchronized
  fun applyHeroCharacterModel(model: HeroCharacterModel) {
    selectedHeroModel = model
  }

  @Synchronized
  fun currentHeroAppearance(): com.example.game.world.CharacterAppearance {
    val base =
      HERO_PRESETS.getOrElse(heroPresetIndex) { "HERO" to com.example.game.world.CartoonPresets.PLAYER_HERO }.second
    val tunic = equippedCloth.tunicColor ?: base.tunicColor
    val vest = if (equippedCloth != ClothStyle.PRESET_DEFAULT) equippedCloth.vestColor else base.vestColor
    val hairStyle = equippedHair.hairStyle ?: base.hairStyle
    val hairColor = equippedHair.hairColor ?: base.hairColor
    val headgearColor = equippedHair.hairColor ?: base.headgearColor
    val pants = equippedPants.pantsColor ?: base.pantsColor
    return base.copy(
      hairStyle = hairStyle,
      tunicColor = tunic,
      vestColor = vest,
      pantsColor = pants,
      hairColor = hairColor,
      headgearColor = headgearColor,
    )
  }

  @Synchronized
  fun buyOrEquipCloth(style: ClothStyle): Boolean {
    if (style in ownedCloths) {
      equippedCloth = style
      onCombatSfx?.invoke(CombatSfxEvent.CASH)
      showBanner("EQUIPPED: ${style.displayName}")
      onEconomyChanged?.invoke()
      return true
    }
    if (playerCash >= style.price) {
      playerCash -= style.price
      ownedCloths += style
      equippedCloth = style
      onCombatSfx?.invoke(CombatSfxEvent.CASH)
      showBanner("UNLOCKED: ${style.displayName}!")
      onEconomyChanged?.invoke()
      return true
    }
    showBanner("NEED $${style.price - playerCash} MORE COINS")
    return false
  }

  @Synchronized
  fun buyOrEquipHair(style: HairCustomization): Boolean {
    if (style in ownedHairs) {
      equippedHair = style
      onCombatSfx?.invoke(CombatSfxEvent.CASH)
      showBanner("EQUIPPED: ${style.displayName}")
      onEconomyChanged?.invoke()
      return true
    }
    if (playerCash >= style.price) {
      playerCash -= style.price
      ownedHairs += style
      equippedHair = style
      onCombatSfx?.invoke(CombatSfxEvent.CASH)
      showBanner("UNLOCKED: ${style.displayName}!")
      onEconomyChanged?.invoke()
      return true
    }
    showBanner("NEED $${style.price - playerCash} MORE COINS")
    return false
  }

  @Synchronized
  fun buyOrEquipPants(style: PantsStyle): Boolean {
    if (style in ownedPants) {
      equippedPants = style
      onCombatSfx?.invoke(CombatSfxEvent.CASH)
      showBanner("EQUIPPED: ${style.displayName}")
      onEconomyChanged?.invoke()
      return true
    }
    if (playerCash >= style.price) {
      playerCash -= style.price
      ownedPants += style
      equippedPants = style
      onCombatSfx?.invoke(CombatSfxEvent.CASH)
      showBanner("UNLOCKED: ${style.displayName}!")
      onEconomyChanged?.invoke()
      return true
    }
    showBanner("NEED $${style.price - playerCash} MORE COINS")
    return false
  }

  @Synchronized
  fun buyOrEquipGunSkin(skin: GunSkin): Boolean {
    if (skin in ownedGunSkins) {
      equippedGunSkin = skin
      onCombatSfx?.invoke(CombatSfxEvent.CASH)
      showBanner("GUN PAINT: ${skin.displayName}")
      onEconomyChanged?.invoke()
      return true
    }
    if (playerCash >= skin.price) {
      playerCash -= skin.price
      ownedGunSkins += skin
      equippedGunSkin = skin
      onCombatSfx?.invoke(CombatSfxEvent.CASH)
      showBanner("UNLOCKED PAINT: ${skin.displayName}!")
      onEconomyChanged?.invoke()
      return true
    }
    showBanner("NEED $${skin.price - playerCash} MORE COINS")
    return false
  }

  @Synchronized
  fun buyOrEquipCarSkin(skin: CarSkin): Boolean {
    if (skin in ownedCarSkins) {
      equippedCarSkin = skin
      onCombatSfx?.invoke(CombatSfxEvent.CASH)
      showBanner("CAR SKIN: ${skin.displayName}")
      onEconomyChanged?.invoke()
      return true
    }
    if (playerCash >= skin.price) {
      playerCash -= skin.price
      ownedCarSkins += skin
      equippedCarSkin = skin
      onCombatSfx?.invoke(CombatSfxEvent.CASH)
      showBanner("UNLOCKED CAR: ${skin.displayName}!")
      onEconomyChanged?.invoke()
      return true
    }
    showBanner("NEED $${skin.price - playerCash} MORE COINS")
    return false
  }

  @Synchronized
  fun applyCustomizationState(
    cloth: ClothStyle,
    ownedClothsSet: Set<ClothStyle>,
    hair: HairCustomization,
    ownedHairsSet: Set<HairCustomization>,
    pants: PantsStyle,
    ownedPantsSet: Set<PantsStyle>,
    gunSkin: GunSkin,
    ownedGunSkinsSet: Set<GunSkin>,
    carSkin: CarSkin,
    ownedCarSkinsSet: Set<CarSkin>,
  ) {
    ownedCloths.clear()
    ownedCloths += ClothStyle.PRESET_DEFAULT
    ownedCloths += ownedClothsSet
    equippedCloth = if (cloth in ownedCloths) cloth else ClothStyle.PRESET_DEFAULT

    ownedHairs.clear()
    ownedHairs += HairCustomization.PRESET_DEFAULT
    ownedHairs += ownedHairsSet
    equippedHair = if (hair in ownedHairs) hair else HairCustomization.PRESET_DEFAULT

    ownedPants.clear()
    ownedPants += PantsStyle.PRESET_DEFAULT
    ownedPants += ownedPantsSet
    equippedPants = if (pants in ownedPants) pants else PantsStyle.PRESET_DEFAULT

    ownedGunSkins.clear()
    ownedGunSkins += GunSkin.STANDARD_STEEL
    ownedGunSkins += ownedGunSkinsSet
    equippedGunSkin = if (gunSkin in ownedGunSkins) gunSkin else GunSkin.STANDARD_STEEL

    ownedCarSkins.clear()
    ownedCarSkins += CarSkin.FACTORY_DEFAULT
    ownedCarSkins += ownedCarSkinsSet
    equippedCarSkin = if (carSkin in ownedCarSkins) carSkin else CarSkin.FACTORY_DEFAULT
  }

  private fun recomputeArmoryModifiersFor(state: ArmoryPersistedState): ArmoryCombatModifiers {
    val activeSkinId = state.activeSkinByWeapon[state.activeWeaponId]
      ?: ArmoryCatalog.weaponById(state.activeWeaponId).skins.first().id
    val skin = ArmoryCatalog.skinById(activeSkinId)
    return ArmoryCatalog.computeModifiers(skin, state.activeGunsmithMods)
  }

  @Synchronized
  fun applyArmoryState(state: ArmoryPersistedState) {
    val cleanWeapon = ArmoryCatalog.weaponById(state.activeWeaponId)
    val cleanOwned = state.ownedSkinIds + ArmoryCatalog.defaultOwnedSkinIds()
    val cleanMap = LinkedHashMap<String, String>()
    for ((wId, sId) in state.activeSkinByWeapon) {
      val wDef = ArmoryCatalog.weaponById(wId)
      val sDef = ArmoryCatalog.skinById(sId)
      if (sDef.weaponId == wDef.id) {
        cleanMap[wDef.id] = sDef.id
      }
    }
    if (!cleanMap.containsKey(cleanWeapon.id)) {
      cleanMap[cleanWeapon.id] = cleanWeapon.skins.first().id
    }
    val cleanMods = state.activeGunsmithMods.filter { it in state.ownedGunsmithMods }.toSet()
    armoryState =
      state.copy(
        activeWeaponId = cleanWeapon.id,
        activeSkinByWeapon = cleanMap,
        ownedSkinIds = cleanOwned,
        activeGunsmithMods = cleanMods,
      )
    activeArmoryModifiers = recomputeArmoryModifiersFor(armoryState)
    val equippedArmorySkin = ArmoryCatalog.skinById(cleanMap[cleanWeapon.id] ?: cleanWeapon.skins.first().id)
    ownedGunSkins += equippedArmorySkin.gunSkin3D
    equippedGunSkin = equippedArmorySkin.gunSkin3D
  }

  @Synchronized
  fun selectArmoryWeaponAndSkin(weaponId: String, skinId: String): Boolean {
    val weaponDef = ArmoryCatalog.weaponById(weaponId)
    val skinDef = weaponDef.skins.firstOrNull { it.id == skinId } ?: ArmoryCatalog.skinById(skinId)
    val alreadyOwned = skinDef.id in armoryState.ownedSkinIds || skinDef.defaultOwned || skinDef.priceCoins <= 0
    if (!alreadyOwned) {
      if (playerCash < skinDef.priceCoins) {
        showBanner("NEED $${skinDef.priceCoins - playerCash} MORE COINS")
        return false
      }
      playerCash -= skinDef.priceCoins
    }
    val nextOwnedSkins = armoryState.ownedSkinIds + skinDef.id
    val nextSkinMap = armoryState.activeSkinByWeapon.toMutableMap()
    nextSkinMap[weaponDef.id] = skinDef.id
    armoryState =
      armoryState.copy(
        activeWeaponId = weaponDef.id,
        activeSkinByWeapon = nextSkinMap,
        ownedSkinIds = nextOwnedSkins,
      )
    activeArmoryModifiers = ArmoryCatalog.computeModifiers(skinDef, armoryState.activeGunsmithMods)

    purchasedWeapons += weaponDef.weaponType
    ownedWeapons += weaponDef.weaponType
    equippedWeapon = weaponDef.weaponType
    syncWeaponSlots(weaponDef.weaponType)
    ownedGunSkins += skinDef.gunSkin3D
    equippedGunSkin = skinDef.gunSkin3D
    weaponMagAmmo[weaponDef.weaponType] = effectiveMagazineSize(weaponDef.weaponType)
    isReloading = false
    reloadElapsedSec = 0f
    onReloadStopAudio?.invoke()
    sniperHoldScoping = false
    isScoped = false
    onCombatSfx?.invoke(CombatSfxEvent.CASH)
    showBanner(if (alreadyOwned) "EQUIPPED · ${skinDef.name}" else "UNLOCKED · ${skinDef.name}")
    onEconomyChanged?.invoke()
    return true
  }

  @Synchronized
  fun toggleGunsmithMod(mod: GunsmithMod): Boolean {
    val owned = mod in armoryState.ownedGunsmithMods
    val active = mod in armoryState.activeGunsmithMods
    var nextOwned = armoryState.ownedGunsmithMods
    if (!owned) {
      if (playerCash < mod.priceCoins) {
        showBanner("NEED $${mod.priceCoins - playerCash} MORE COINS FOR ${mod.label}")
        return false
      }
      playerCash -= mod.priceCoins
      nextOwned = nextOwned + mod
    }
    val nextActive =
      if (owned && active) {
        armoryState.activeGunsmithMods - mod
      } else {
        armoryState.activeGunsmithMods + mod
      }
    armoryState =
      armoryState.copy(
        ownedGunsmithMods = nextOwned,
        activeGunsmithMods = nextActive,
      )
    activeArmoryModifiers = recomputeArmoryModifiersFor(armoryState)
    if (equippedWeapon != WeaponType.FISTS) {
      val maxMag = effectiveMagazineSize(equippedWeapon)
      weaponMagAmmo[equippedWeapon] = min(maxMag, currentMagAmmo(equippedWeapon).coerceAtLeast(maxMag))
    }
    onCombatSfx?.invoke(CombatSfxEvent.CASH)
    val stateLabel = if (mod in nextActive) "ACTIVE" else "REMOVED"
    showBanner("GUNSMITH · ${mod.label} $stateLabel")
    onEconomyChanged?.invoke()
    return true
  }

  @Synchronized
  fun toggleFavoriteArmorySkin(skinId: String): Boolean {
    val nextFavs =
      if (skinId in armoryState.favoriteSkinIds) {
        armoryState.favoriteSkinIds - skinId
      } else {
        armoryState.favoriteSkinIds + skinId
      }
    armoryState = armoryState.copy(favoriteSkinIds = nextFavs)
    onCombatSfx?.invoke(CombatSfxEvent.FRIEND)
    onEconomyChanged?.invoke()
    return skinId in nextFavs
  }

  @Synchronized
  fun toggleShowGunInLobby(): Boolean {
    val next = !armoryState.showGunInLobby
    armoryState = armoryState.copy(showGunInLobby = next)
    showBanner(if (next) "LOBBY WEAPON DISPLAY: ON" else "LOBBY WEAPON DISPLAY: OFF")
    onEconomyChanged?.invoke()
    return next
  }

  @Synchronized
  fun setArmoryPreview(
    mode: ArmoryPreviewMode,
    weapon: WeaponType?,
    auraHex: Long = armoryPreviewAuraHex,
  ) {
    if (armoryPreviewMode != mode && mode == ArmoryPreviewMode.GUN_ONLY) {
      armoryPreviewYawOffsetRad = 0f
    }
    armoryPreviewMode = mode
    armoryPreviewWeapon = if (mode == ArmoryPreviewMode.GUN_ONLY) null else weapon
    armoryPreviewAuraHex = auraHex
  }

  @Synchronized
  fun addArmoryPreviewYaw(deltaRad: Float) {
    if (armoryPreviewMode == ArmoryPreviewMode.GUN_ONLY) return
    armoryPreviewYawOffsetRad = normalizeAngleRad(armoryPreviewYawOffsetRad + deltaRad)
  }

  @Synchronized
  fun toggleLobbyGunForWeapon(weaponId: String, skinId: String): Boolean {
    val weaponDef = ArmoryCatalog.weaponById(weaponId)
    val skinDef = weaponDef.skins.firstOrNull { it.id == skinId } ?: ArmoryCatalog.skinById(skinId)
    val currentSkinId = armoryState.activeSkinByWeapon[weaponDef.id] ?: weaponDef.skins.first().id
    val isSameHeldGun =
      armoryState.showGunInLobby &&
        armoryState.activeWeaponId == weaponDef.id &&
        currentSkinId == skinDef.id &&
        equippedWeapon == weaponDef.weaponType

    if (isSameHeldGun) {
      armoryState = armoryState.copy(showGunInLobby = false)
      showBanner("LOBBY GUN: HIDDEN")
      onCombatSfx?.invoke(CombatSfxEvent.FRIEND)
      onEconomyChanged?.invoke()
      return false
    }

    val alreadyOwned = skinDef.id in armoryState.ownedSkinIds || skinDef.defaultOwned || skinDef.priceCoins <= 0
    if (!alreadyOwned) {
      showBanner("UNLOCK ${skinDef.name} FIRST")
      return armoryState.showGunInLobby
    }

    val nextSkinMap = armoryState.activeSkinByWeapon.toMutableMap()
    nextSkinMap[weaponDef.id] = skinDef.id
    armoryState =
      armoryState.copy(
        activeWeaponId = weaponDef.id,
        activeSkinByWeapon = nextSkinMap,
        ownedSkinIds = armoryState.ownedSkinIds + skinDef.id,
        showGunInLobby = true,
      )
    activeArmoryModifiers = ArmoryCatalog.computeModifiers(skinDef, armoryState.activeGunsmithMods)
    purchasedWeapons += weaponDef.weaponType
    ownedWeapons += weaponDef.weaponType
    equippedWeapon = weaponDef.weaponType
    syncWeaponSlots(weaponDef.weaponType)
    ownedGunSkins += skinDef.gunSkin3D
    equippedGunSkin = skinDef.gunSkin3D
    weaponMagAmmo[weaponDef.weaponType] = effectiveMagazineSize(weaponDef.weaponType)
    onCombatSfx?.invoke(CombatSfxEvent.CASH)
    showBanner("LOBBY GUN: ${weaponDef.name.uppercase()}")
    onEconomyChanged?.invoke()
    return true
  }

  @Synchronized
  fun toggleShowGunOnProfile(): Boolean {
    val next = !armoryState.showGunOnProfile
    armoryState = armoryState.copy(showGunOnProfile = next)
    showBanner(if (next) "PROFILE SHOWCASE: ON" else "PROFILE SHOWCASE: OFF")
    onEconomyChanged?.invoke()
    return next
  }

  @Synchronized
  fun cycleHeroPreset(): Int {
    heroPresetIndex = (heroPresetIndex + 1) % HERO_PRESETS.size
    showBanner("HERO: ${HERO_PRESETS[heroPresetIndex].first}")
    return heroPresetIndex
  }

  @Synchronized
  fun toggleLobbySitPose(): Boolean {
    if (isPlaying) return false
    isSitting = !isSitting
    if (isSitting) {
      activeEmoteType = EmoteType.NONE
      activeEmoteTimerSec = 0f
      onCombatSfx?.invoke(CombatSfxEvent.EMOTE_LOCAL)
    }
    return isSitting
  }

  @Synchronized
  fun equippedWeaponModelAssetPath(): String? {
    if (equippedWeapon == WeaponType.FISTS) return null
    return equippedWeapon.modelAssetPath
  }

  private fun applyWorldWeaponModelToArmory(modelPath: String?) {
    val clean = modelPath ?: return
    val (wDef, sDef) = ArmoryCatalog.weaponAndSkinForModelAsset(clean) ?: return
    val nextSkinMap = armoryState.activeSkinByWeapon.toMutableMap()
    nextSkinMap[wDef.id] = sDef.id
    armoryState =
      armoryState.copy(
        activeWeaponId = wDef.id,
        activeSkinByWeapon = nextSkinMap,
        ownedSkinIds = armoryState.ownedSkinIds + sDef.id,
      )
    activeArmoryModifiers = ArmoryCatalog.computeModifiers(sDef, armoryState.activeGunsmithMods)
    equippedGunSkin = sDef.gunSkin3D
  }

  @Synchronized
  fun cycleLobbyDropZone(): LobbyDropZone {
    val entries = LobbyDropZone.entries
    lobbyDropZone = entries[(lobbyDropZone.ordinal + 1) % entries.size]
    showBanner("MODE: ${lobbyDropZone.title} · ${lobbyDropZone.subtitle.uppercase()}")
    return lobbyDropZone
  }

  @Synchronized
  fun selectLobbyDropZone(zone: LobbyDropZone) {
    if (activeMapId != GameMapId.NEXTERA) {
      switchMap(GameMapId.NEXTERA)
    }
    lobbyDropZone = zone
    showBanner("NEXTERA: ${zone.title} · ${zone.subtitle.uppercase()}")
  }

  @Synchronized
  fun selectIndiaDropZone(zone: IndiaDropZone) {
    if (activeMapId != GameMapId.INDIA) {
      switchMap(GameMapId.INDIA)
    }
    indiaDropZone = zone
    showBanner("INDIA 3D: ${zone.title} · ${zone.subtitle.uppercase()}")
  }

  @Synchronized
  fun cycleActiveDropZone() {
    when (activeMapId) {
      GameMapId.INDIA -> {
        val entries = IndiaDropZone.entries
        indiaDropZone = entries[(indiaDropZone.ordinal + 1) % entries.size]
        showBanner("INDIA 3D: ${indiaDropZone.title} · ${indiaDropZone.subtitle.uppercase()}")
      }
      GameMapId.NEXTERA -> cycleLobbyDropZone()
    }
  }

  @Synchronized
  fun inviteAiBuddyToLobby(id: String, name: String, heroIdx: Int): Boolean {
    if (lobbySquadMembers.any { it.id == id }) {
      removeLobbySquadMember(id)
      return false
    }
    if (lobbySquadMembers.size >= 3) {
      showBanner("SQUAD FULL (4/4 PLAYERS)")
      return false
    }
    val member =
      LobbySquadMember(
        id = id,
        name = name,
        badge = "AI",
        heroIndex = heroIdx.coerceIn(0, HERO_PRESETS.lastIndex),
        weapon = WeaponType.AK47,
        isReady = true,
        isRemoteP2P = false,
      )
    lobbySquadMembers.add(member)
    onCombatSfx?.invoke(CombatSfxEvent.FRIEND)
    showBanner("$name JOINED LOBBY SQUAD!")
    return true
  }

  @Synchronized
  fun removeLobbySquadMember(id: String) {
    val removed = lobbySquadMembers.removeAll { it.id == id }
    if (removed) {
      showBanner("LEFT SQUAD")
    }
  }

  @Synchronized
  fun syncRemoteP2PSquad(remotePeers: List<LobbySquadMember>) {
    lobbySquadMembers.removeAll { it.isRemoteP2P }
    for (peer in remotePeers) {
      if (lobbySquadMembers.size < 3 && lobbySquadMembers.none { it.id == peer.id }) {
        lobbySquadMembers.add(peer)
      }
    }
  }

  @Synchronized
  fun updateRemotePlayerPose(pose: RemotePlayerPose) {
    val prev = remotePlayerPoses[pose.peerId]
    val nextCycle =
      if (prev != null && pose.speedNorm > 0.08f) {
        prev.walkCycle + pose.speedNorm * 0.42f
      } else {
        prev?.walkCycle ?: 0f
      }
    remotePlayerPoses[pose.peerId] = pose.copy(walkCycle = nextCycle)
  }

  @Synchronized
  fun remotePosesSnapshot(): List<RemotePlayerPose> = remotePlayerPoses.values.toList()

  @Synchronized
  fun lobbySquadSnapshot(): List<LobbySquadMember> = lobbySquadMembers.toList()

  @Synchronized
  fun applyCloudAccountDefaults(
    heroIndex: Int,
    equipped: WeaponType,
    owned: Set<WeaponType>,
    cash: Int,
    koCount: Int,
  ) {
    heroPresetIndex = heroIndex.coerceIn(0, HERO_PRESETS.lastIndex)
    purchasedWeapons.clear()
    purchasedWeapons += WeaponType.FISTS
    purchasedWeapons += owned
    recomputeOwnedWeaponsFromPurchasedAndBag()
    equippedWeapon = if (equipped in ownedWeapons) equipped else WeaponType.FISTS
    syncWeaponSlots(equippedWeapon.takeIf { it != WeaponType.FISTS })
    playerCash = cash.coerceAtLeast(0)
    npcDefeatedCount = koCount.coerceAtLeast(0)
  }

  private fun activateLobbyAiSquadmatesInWorld() {
    val aiLobbyMembers = lobbySquadMembers.filter { !it.isRemoteP2P }
    if (aiLobbyMembers.isEmpty()) return
    for (ped in pedestrians) {
      ped.isFriend = false
    }
    val candidates = pedestrians.filter { !it.isBraveDefender && !it.isRivalFighter }
    for ((slotIdx, member) in aiLobbyMembers.withIndex()) {
      val ped = candidates.getOrNull(slotIdx) ?: break
      ped.isFriend = true
      ped.friendSlot = slotIdx
      ped.reactionState = NpcReactionState.COMPANION
      ped.hp = ped.maxHp
      ped.fallProgress = 0f
      ped.panicTimerSec = 0f
      ped.weapon = if (member.weapon != WeaponType.FISTS) member.weapon else WeaponType.AK47
      ped.vestLevel = 2
      ped.vestDurability = 90f
      ped.x = world.playerSpawnX + (slotIdx - 1) * 1.8f
      ped.z = world.playerSpawnZ + 2.2f
      ped.y = computeGroundHeight(ped.x, ped.z, 0f)
    }
  }

  fun effectiveMagazineSize(w: WeaponType = equippedWeapon): Int {
    if (w == WeaponType.FISTS || w.magazineSize <= 0) return 0
    return if (w == equippedWeapon) {
      kotlin.math.round(w.magazineSize * activeArmoryModifiers.magazineMult).toInt().coerceAtLeast(1)
    } else {
      w.magazineSize
    }
  }

  fun currentMagAmmo(w: WeaponType = equippedWeapon): Int {
    val cap = effectiveMagazineSize(w)
    if (w == WeaponType.FISTS || cap <= 0) return 0
    val cur = weaponMagAmmo.getOrPut(w) { cap }
    return min(cur, cap)
  }

  @Synchronized
  fun triggerManualReload(): Boolean {
    val w = equippedWeapon
    val cap = effectiveMagazineSize(w)
    if (w == WeaponType.FISTS || cap <= 0) return false
    if (isReloading) return false
    val cur = currentMagAmmo(w)
    if (cur >= cap) return false
    isReloading = true
    reloadElapsedSec = 0f
    val attachSpeedMult = (1f - 0.14f * playerAttachmentTier.coerceIn(0, 3)).coerceIn(0.55f, 1f)
    val eventReloadMult = if (activeLaunchEvent == MatchLaunchEvent.BACK_TO_THE_FRAY) 0.80f else 1.0f
    reloadTotalSec = (w.reloadDurationSec * attachSpeedMult * activeArmoryModifiers.reloadIntervalMult * eventReloadMult).coerceAtLeast(0.28f)
    onReloadStartAudio?.invoke(w, reloadTotalSec)
    onCombatSfx?.invoke(CombatSfxEvent.KICK)
    return true
  }

  @Synchronized
  fun buyOrEquipWeapon(weapon: WeaponType): Boolean {
    if (weapon in ownedWeapons) {
      equippedWeapon = weapon
      syncWeaponSlots(weapon)
      isReloading = false
      reloadElapsedSec = 0f
      onReloadStopAudio?.invoke()
      sniperHoldScoping = false
      if (weapon == WeaponType.FISTS) isScoped = false
      onCombatSfx?.invoke(CombatSfxEvent.CASH)
      onEconomyChanged?.invoke()
      return true
    }
    if (playerCash >= weapon.price) {
      playerCash -= weapon.price
      purchasedWeapons += weapon
      ownedWeapons += weapon
      equippedWeapon = weapon
      syncWeaponSlots(weapon)
      weaponMagAmmo[weapon] = effectiveMagazineSize(weapon)
      isReloading = false
      reloadElapsedSec = 0f
      onReloadStopAudio?.invoke()
      sniperHoldScoping = false
      onCombatSfx?.invoke(CombatSfxEvent.CASH)
      onEconomyChanged?.invoke()
      return true
    }
    return false
  }

  private fun recomputeOwnedWeaponsFromPurchasedAndBag() {
    ownedWeapons.clear()
    ownedWeapons += purchasedWeapons
    ownedWeapons += matchStarterWeapons
    for (item in bagItems) {
      item.kind.weapon?.let { ownedWeapons += it }
    }
    if (equippedWeapon !in ownedWeapons) {
      equippedWeapon = ownedWeapons.lastOrNull() ?: WeaponType.FISTS
      isReloading = false
      reloadElapsedSec = 0f
      onReloadStopAudio?.invoke()
      sniperHoldScoping = false
      if (equippedWeapon == WeaponType.FISTS) {
        isScoped = false
        weaponAimTimerSec = 0f
      }
    }
    syncWeaponSlots(equippedWeapon.takeIf { it != WeaponType.FISTS })
  }

  private fun syncWeaponSlots(preferredNewWeapon: WeaponType? = null) {
    if (primarySlotWeapon !in ownedWeapons || primarySlotWeapon == WeaponType.FISTS) {
      primarySlotWeapon = null
    }
    if (secondarySlotWeapon !in ownedWeapons || secondarySlotWeapon == WeaponType.FISTS) {
      secondarySlotWeapon = null
    }
    if (secondarySlotWeapon == primarySlotWeapon) {
      secondarySlotWeapon = null
    }
    val pref = preferredNewWeapon?.takeIf { it != WeaponType.FISTS && it in ownedWeapons }
    if (pref != null && pref != primarySlotWeapon && pref != secondarySlotWeapon) {
      when {
        primarySlotWeapon == null -> primarySlotWeapon = pref
        secondarySlotWeapon == null -> secondarySlotWeapon = pref
        equippedWeapon == secondarySlotWeapon -> secondarySlotWeapon = pref
        equippedWeapon == primarySlotWeapon -> primarySlotWeapon = pref
        else -> secondarySlotWeapon = pref
      }
    }
    for (w in ownedWeapons) {
      if (w == WeaponType.FISTS) continue
      if (w == primarySlotWeapon || w == secondarySlotWeapon) continue
      if (primarySlotWeapon == null) {
        primarySlotWeapon = w
      } else if (secondarySlotWeapon == null) {
        secondarySlotWeapon = w
      }
    }
    if (equippedWeapon != WeaponType.FISTS) {
      when (equippedWeapon) {
        primarySlotWeapon -> lastActiveFirearmSlotIndex = 0
        secondarySlotWeapon -> lastActiveFirearmSlotIndex = 1
        else -> Unit
      }
    }
  }

  fun activeWeaponSlotIndex(): Int =
    when {
      equippedWeapon == WeaponType.FISTS -> 2
      equippedWeapon == primarySlotWeapon -> 0
      equippedWeapon == secondarySlotWeapon -> 1
      else -> 0
    }

  @Synchronized
  fun equipWeaponSlot(slotIndex: Int): WeaponType {
    syncWeaponSlots()
    return when (slotIndex) {
      0 -> {
        val w = primarySlotWeapon ?: return equippedWeapon
        equipFirearmInternal(w, slotIdx = 0)
      }
      1 -> {
        val w = secondarySlotWeapon ?: return equippedWeapon
        equipFirearmInternal(w, slotIdx = 1)
      }
      else -> equipFistsInternal()
    }
  }

  @Synchronized
  fun swapPrimarySecondaryWeapons(): WeaponType {
    syncWeaponSlots()
    val p = primarySlotWeapon
    val s = secondarySlotWeapon
    return when {
      p != null && s != null -> {
        when (activeWeaponSlotIndex()) {
          0 -> equipFirearmInternal(s, slotIdx = 1, bannerPrefix = "SWITCHED")
          1 -> equipFirearmInternal(p, slotIdx = 0, bannerPrefix = "SWITCHED")
          else -> {
            val targetIdx = if (lastActiveFirearmSlotIndex == 1) 1 else 0
            val target = if (targetIdx == 1) s else p
            equipFirearmInternal(target, slotIdx = targetIdx, bannerPrefix = "EQUIPPED")
          }
        }
      }
      p != null -> {
        if (equippedWeapon == p) equipFistsInternal() else equipFirearmInternal(p, slotIdx = 0, bannerPrefix = "EQUIPPED")
      }
      s != null -> {
        if (equippedWeapon == s) equipFistsInternal() else equipFirearmInternal(s, slotIdx = 1, bannerPrefix = "EQUIPPED")
      }
      else -> equipFistsInternal()
    }
  }

  private fun equipFirearmInternal(
    weapon: WeaponType,
    slotIdx: Int,
    bannerPrefix: String = "EQUIPPED",
  ): WeaponType {
    if (weapon == WeaponType.FISTS || weapon !in ownedWeapons) return equipFistsInternal()
    val changed = equippedWeapon != weapon
    equippedWeapon = weapon
    lastActiveFirearmSlotIndex = slotIdx
    isHoldingGlooWall = false
    isHoldingFragGrenade = false
    isReloading = false
    reloadElapsedSec = 0f
    onReloadStopAudio?.invoke()
    sniperHoldScoping = false
    isScoped = false
    weaponAimTimerSec = 0.9f
    if (changed) {
      onCombatSfx?.invoke(CombatSfxEvent.CASH)
      showBanner("$bannerPrefix · ${weapon.shortTag}")
    }
    return weapon
  }

  private fun equipFistsInternal(): WeaponType {
    val changed = equippedWeapon != WeaponType.FISTS
    equippedWeapon = WeaponType.FISTS
    isHoldingGlooWall = false
    isHoldingFragGrenade = false
    isReloading = false
    reloadElapsedSec = 0f
    onReloadStopAudio?.invoke()
    sniperHoldScoping = false
    isScoped = false
    weaponAimTimerSec = 0f
    if (changed) {
      onCombatSfx?.invoke(CombatSfxEvent.KICK)
      showBanner("EQUIPPED · FISTS")
    }
    return WeaponType.FISTS
  }

  @Synchronized
  fun cycleWeapon(): WeaponType {
    val ownedList = WeaponType.entries.filter { it in ownedWeapons }
    if (ownedList.isEmpty()) return WeaponType.FISTS
    val curIdx = ownedList.indexOf(equippedWeapon).coerceAtLeast(0)
    equippedWeapon = ownedList[(curIdx + 1) % ownedList.size]
    syncWeaponSlots(equippedWeapon.takeIf { it != WeaponType.FISTS })
    isHoldingGlooWall = false
    isHoldingFragGrenade = false
    isReloading = false
    reloadElapsedSec = 0f
    onReloadStopAudio?.invoke()
    sniperHoldScoping = false
    if (equippedWeapon == WeaponType.FISTS) {
      isScoped = false
      weaponAimTimerSec = 0f
    } else {
      weaponAimTimerSec = 0.9f
    }
    return equippedWeapon
  }

  @Synchronized
  fun quickSwapFirearm(): WeaponType = swapPrimarySecondaryWeapons()

  /**
   * Triggered by the UI 'Equip' overlay button: ensures the player equips a firearm
   * (unlocking the tactical Assault Rifle if unarmed) and immediately enters the
   * two-handed cross-chest tactical gun-holding stance.
   */
  @Synchronized
  fun triggerEquipGunOverlay(): WeaponType {
    val targetWeapon =
      if (equippedWeapon != WeaponType.FISTS) {
        equippedWeapon
      } else {
        ownedWeapons.lastOrNull { it != WeaponType.FISTS } ?: WeaponType.AK47
      }
    if (targetWeapon !in ownedWeapons) {
      purchasedWeapons += targetWeapon
      ownedWeapons += targetWeapon
    }
    equippedWeapon = targetWeapon
    syncWeaponSlots(targetWeapon)
    isHoldingGlooWall = false
    isHoldingFragGrenade = false
    isSitting = false
    isProne = false
    isScoped = false
    sitProgress = 0f
    proneProgress = 0f
    activeAttackMove = null
    attackTimerSec = 0f
    weaponAimTimerSec = 0f
    onCombatSfx?.invoke(CombatSfxEvent.CASH)
    onEconomyChanged?.invoke()
    showBanner("EQUIPPED · ${targetWeapon.displayName}")
    return targetWeapon
  }

  @Synchronized
  fun teleportToGunShop() {
    dropPhase = DropPhase.GROUND
    activeVehicle = null
    activeBoat = null
    activeCarjack = null
    isHoldingGlooWall = false
    isHoldingFragGrenade = false
    isSwimming = false
    isSitting = false
    isProne = false
    isScoped = false
    sitProgress = 0f
    proneProgress = 0f
    activeParkour = null
    activeLandingReaction = null
    landingReactionTimerSec = 0f
    airborneFallNorm = 0f
    jumpAnimNorm = 0f
    jumpVelYNorm = 0f
    turnBankNorm = 0f
    playerX = world.gunShopBuyPos.first
    playerZ = world.gunShopBuyPos.second + 1.2f
    playerY = computeGroundHeight(playerX, playerZ, 0f)
    airPeakY = playerY
    airStartY = playerY
    playerYawRad = PI.toFloat()
    camYawRad = normalizeAngleRad(playerYawRad + PI.toFloat())
    camPitchRad = CAM_THIRD_PERSON_DEFAULT_PITCH_RAD
    updateGunShopProximity()
  }

  @Synchronized
  internal fun showBanner(text: String) {
    lastHitBanner = text
    hitBannerTimerSec = 1.6f
  }

  @Synchronized
  fun recordGunshotAlert(x: Float, z: Float) {
    if (gunshotAlertMarkers.size >= 16) {
      gunshotAlertMarkers.removeAt(0)
    }
    gunshotAlertMarkers += GunshotAlertMarker(x = x, z = z, ageSec = 0f, durationSec = 1.8f)
  }

  @Synchronized
  fun sendQuickMessage(text: String) {
    if (text.isBlank()) return
    lastHitBanner = "SQUAD · $text"
    hitBannerTimerSec = 2.2f
    if (input.characterVoicesEnabled) {
      onCombatSfx?.invoke(CombatSfxEvent.CHARACTER_VOICE)
    }
  }

  @Synchronized
  @JvmOverloads
  fun triggerEmote(emote: EmoteType = selectedEmoteType): Boolean {
    val resolved = if (emote == EmoteType.NONE) EmoteType.SALUTE else emote
    onCombatSfx?.invoke(CombatSfxEvent.EMOTE_LOCAL)
    selectedEmoteType = resolved
    if (resolved == EmoteType.TACTICAL_SIT) {
      activeEmoteType = EmoteType.NONE
      activeEmoteTimerSec = 0f
      isSitting = !isSitting
      if (isSitting) isProne = false
      showBanner(if (isSitting) "EMOTE · TACTICAL SIT" else "EMOTE · STAND")
    } else {
      isSitting = false
      isProne = false
      isScoped = false
      activeEmoteType = resolved
      activeEmoteTimerSec = resolved.durationSec.coerceAtLeast(1.8f)
      showBanner("EMOTE · ${resolved.displayName.uppercase()}!")
    }
    return true
  }

  @Synchronized
  fun triggerTacticalPing() {
    onCombatSfx?.invoke(CombatSfxEvent.FRIEND)
    showBanner("MARKED · ${currentGridCellLabel()}")
  }

  @Synchronized
  fun triggerPetScan(): Int {
    val nearestEnemyDist =
      pedestrians
        .asSequence()
        .filter { !it.isFriend && it.reactionState != NpcReactionState.KNOCKED_DOWN }
        .minOfOrNull { CollisionSolver.distXZ(playerX, playerZ, it.x, it.z) }
    onCombatSfx?.invoke(CombatSfxEvent.CASH)
    if (nearestEnemyDist != null && nearestEnemyDist < 120f) {
      val meters = nearestEnemyDist.toInt()
      showBanner("PET SCAN · HOSTILE ${meters}M")
      return meters
    }
    showBanner("PET SCAN · AREA CLEAR")
    return -1
  }

  private fun canActOnFootCombat(): Boolean =
    isPlaying &&
      !isPaused &&
      !isGunShopOpen &&
      !isStyleShopOpen &&
      !isBagOpen &&
      !isPlayerKnockedDown &&
      !isPlayerEliminated &&
      dropPhase == DropPhase.GROUND &&
      activeVehicle == null &&
      activeBoat == null &&
      activeCarjack == null &&
      !isSwimming

  private fun startMeleeMove(isKick: Boolean) {
    isSitting = false
    isProne = false
    val current = activeAttackMove
    if (current != null && attackProgress < 0.65f) return

    val move =
      if (isKick) {
        val next = if (comboWindowSec > 0f) (kickComboIdx + 1) % 2 else 0
        kickComboIdx = next
        if (next == 0) CombatMoveType.KICK_FRONT else CombatMoveType.KICK_ROUNDHOUSE
      } else {
        val next = if (comboWindowSec > 0f) (punchComboIdx + 1) % 3 else 0
        punchComboIdx = next
        when (next) {
          0 -> CombatMoveType.PUNCH_JAB
          1 -> CombatMoveType.PUNCH_HOOK
          else -> CombatMoveType.PUNCH_UPPERCUT
        }
      }

    activeAttackMove = move
    attackTimerSec = 0f
    hasAppliedAttackHit = false
    comboWindowSec = move.durationSec + 0.55f
    onCombatSfx?.invoke(if (isKick) CombatSfxEvent.KICK else CombatSfxEvent.PUNCH)

    val target = findClosestNonFriendNpc(maxDist = 3.6f, requireInFront = false)
    if (target != null) {
      val dx = target.first - playerX
      val dz = target.second - playerZ
      val dist = hypot(dx, dz)
      if (dist > 0.05f) {
        playerYawRad = angleBetweenXZ(dx, dz)
        if (dist > 1.25f) {
          val lunge = min(0.40f, dist - 1.05f)
          val candX = playerX + (dx / dist) * lunge
          val candZ = playerZ + (dz / dist) * lunge
          val (lx, lz, _) =
            CollisionSolver.moveAndSlideXZ(
              playerX,
              playerZ,
              candX,
              candZ,
              0.44f,
              activeAabbColliders,
              world.circleColliders,
              orientedBoxes = world.orientedBoxColliders,
              entityMinY = playerY,
              entityMaxY = playerY + 1.98f,
            )
          val gloo = resolveEntityVsGlooWalls(lx, lz, 0.44f, playerY)
          playerX = gloo.first
          playerZ = gloo.second
        }
      }
    }
  }

  private fun resolveMeleeStrikeHit(move: CombatMoveType) {
    val reach = if (move.isKick) 2.55f else 2.25f
    val fwdX = sin(playerYawRad)
    val fwdZ = cos(playerYawRad)
    var hitCount = 0

    for (ped in pedestrians + policeOfficers) {
      if (ped.reactionState == NpcReactionState.KNOCKED_DOWN || ped.isFriend) continue
      val dx = ped.x - playerX
      val dz = ped.z - playerZ
      val dist = hypot(dx, dz)
      if (dist > reach) continue
      val dot = if (dist > 0.01f) (dx / dist) * fwdX + (dz / dist) * fwdZ else 1f
      if (dist > 1.1f && dot < -0.15f) continue

      val pushX = if (dist > 0.01f) dx / dist else fwdX
      val pushZ = if (dist > 0.01f) dz / dist else fwdZ
      applyDamageToPedestrian(
        ped = ped,
        damage = move.damage,
        knockbackSpeed = move.knockback,
        dirX = pushX,
        dirZ = pushZ,
        hitZone = move.targetHitZone,
        fromGunfire = false,
        fromPlayer = true,
      )
      hitCount++
    }

    for (npc in ejectedNpcs) {
      if (npc.isDead || npc.inWater || npc.fallProgress > 0.4f) continue
      val dx = npc.x - playerX
      val dz = npc.z - playerZ
      val dist = hypot(dx, dz)
      if (dist > reach) continue
      val pushX = if (dist > 0.01f) dx / dist else fwdX
      val pushZ = if (dist > 0.01f) dz / dist else fwdZ
      applyDamageToEjectedNpc(npc, move.damage, move.knockback, pushX, pushZ, move.targetHitZone)
      hitCount++
    }

    if (hitCount > 0) {
      onCombatSfx?.invoke(if (move.targetHitZone == HitZone.HEAD) CombatSfxEvent.HEADSHOT else CombatSfxEvent.HIT)
    }
    alertNearbyPeople(playerX, playerZ, radius = 18f, isGunfire = false)
  }

  private fun fireEquippedGun() {
    val weapon = equippedWeapon
    if (weapon == WeaponType.FISTS || weaponCooldownSec > 0f || isReloading) return

    var magLeft = currentMagAmmo(weapon)
    if (magLeft <= 0) {
      if (input.autoSwitchGun) {
        val nextReady =
          WeaponType.entries.firstOrNull { it != WeaponType.FISTS && it != weapon && it in ownedWeapons && currentMagAmmo(it) > 0 }
        if (nextReady != null) {
          equippedWeapon = nextReady
          syncWeaponSlots(nextReady)
          isScoped = false
          sniperHoldScoping = false
          showBanner("AUTO SWITCH · ${nextReady.shortTag}")
          return
        }
      }
      triggerManualReload()
      return
    }

    isSitting = false
    weaponCooldownSec = (weapon.fireIntervalSec * activeArmoryModifiers.fireIntervalMult).coerceAtLeast(0.05f)
    weaponAimTimerSec = 1.65f
    muzzleFlashTimerSec = 0.08f
    magLeft = max(0, magLeft - 1)
    weaponMagAmmo[weapon] = magLeft
    onGunshotAudio?.invoke(weapon, true, playerX, playerY + 1.25f, playerZ)
    onCombatSfx?.invoke(
      if (weapon.isHeavyMg || weapon.isRifle) {
        CombatSfxEvent.GUN_HEAVY
      } else {
        CombatSfxEvent.GUN_LIGHT
      }
    )

    val effectiveRange = min(weapon.range * activeArmoryModifiers.rangeMult, MAX_COMBAT_RANGE_M)
    val precisionMode = input.aimPrecisionMode
    val aimResult = resolveCrosshairWorldTarget(maxRange = effectiveRange, enemyRadius = 0.52f)
    val lockTarget = aimResult.hitEnemy

    var targetX = aimResult.hitPoint.x
    var targetY = aimResult.hitPoint.y
    var targetZ = aimResult.hitPoint.z

    // Drag Headshot ONLY activates after a deliberate upward Fire-button drag while aimed at an enemy
    val dragHeadshotActive = input.dragHeadshotEnabled && fireDragUpIntensity >= DRAG_HEADSHOT_THRESHOLD
    if (dragHeadshotActive && lockTarget != null) {
      val headTargetY = lockTarget.y + ENEMY_HEAD_AIM_Y
      val assistLift = precisionMode == "Default" || (!isScoped && precisionMode == "Precise on Scope")
      if (assistLift) {
        targetY = headTargetY
        targetX = targetX + (lockTarget.x - targetX) * 0.35f
        targetZ = targetZ + (lockTarget.z - targetZ) * 0.35f
      } else if (targetY in (lockTarget.y + 0.65f)..(lockTarget.y + 1.95f)) {
        targetY = targetY + (headTargetY - targetY) * 0.62f
      }
    }

    // Always turn the character horizontally toward the exact 3D crosshair target in ANY direction (360°!)
    val toAimHorizX = targetX - playerX
    val toAimHorizZ = targetZ - playerZ
    playerYawRad =
      if (hypot(toAimHorizX, toAimHorizZ) > 0.35f) {
        angleBetweenXZ(toAimHorizX, toAimHorizZ)
      } else {
        normalizeAngleRad(camYawRad + PI.toFloat())
      }

    val fwdX = sin(playerYawRad)
    val fwdZ = cos(playerYawRad)
    val rightX = cos(playerYawRad)
    val rightZ = -sin(playerYawRad)
    val muzzleX = playerX + fwdX * 0.65f + rightX * 0.24f
    val muzzleY = playerY + (if (isScoped) 1.36f else 1.14f)
    val muzzleZ = playerZ + fwdZ * 0.65f + rightZ * 0.24f

    // Muzzle flash spark colored to weapon's exact muzzleFlashColor
    hitSparks += HitSparkState(muzzleX, muzzleY, muzzleZ, hexToRgbFloat(weapon.muzzleFlashColorHex), durationSec = 0.09f)

    // Exact 3D vector from gun muzzle straight through the 3D world point under the crosshair
    val rawDx = targetX - muzzleX
    val rawDy = targetY - muzzleY
    val rawDz = targetZ - muzzleZ
    val rawDist = hypot(hypot(rawDx, rawDz), rawDy)
    val dotWithRay = rawDx * aimResult.dir.x + rawDy * aimResult.dir.y + rawDz * aimResult.dir.z
    val baseDirX: Float
    val baseDirY: Float
    val baseDirZ: Float
    if (rawDist > 0.85f && dotWithRay > 0f) {
      baseDirX = rawDx / rawDist
      baseDirY = rawDy / rawDist
      baseDirZ = rawDz / rawDist
    } else {
      baseDirX = aimResult.dir.x
      baseDirY = aimResult.dir.y
      baseDirZ = aimResult.dir.z
    }

    // Visually pitch the player's arms/weapon up or down to match the exact 3D firing elevation
    val baseHoriz = hypot(baseDirX, baseDirZ).coerceAtLeast(1e-4f)
    playerAimPitchRad = atan2(baseDirY, baseHoriz).coerceIn(-0.95f, 1.15f)

    // Orthonormal right & up basis around baseDir for accurate directional spread (shotguns + subtle recoil)
    var perpRightX = baseDirZ
    var perpRightZ = -baseDirX
    val perpRightLen = hypot(perpRightX, perpRightZ)
    if (perpRightLen > 1e-4f) {
      perpRightX /= perpRightLen
      perpRightZ /= perpRightLen
    } else {
      perpRightX = 1f
      perpRightZ = 0f
    }
    val perpUpX = -baseDirY * perpRightZ
    val perpUpY = baseDirX * perpRightZ - baseDirZ * perpRightX
    val perpUpZ = baseDirY * perpRightX

    val attachSpreadMult = (1f - 0.16f * playerAttachmentTier.coerceIn(0, 3)).coerceIn(0.45f, 1f)
    val count = max(1, weapon.pelletCount)
    val spreadMult =
      (if (count == 1) {
        if (isScoped) 0.04f else 0.12f
      } else {
        if (isScoped) 0.35f else 0.85f
      }) * attachSpreadMult * activeArmoryModifiers.spreadMult

    for (i in 0 until count) {
      val offsetFactor = if (count == 1) 0f else (i.toFloat() / (count - 1).toFloat()) - 0.5f
      val jitter = sin(worldTimeSec * 43f + i * 2.1f) * 0.25f
      val spreadYaw = (offsetFactor + jitter * 0.35f) * weapon.spreadRad * spreadMult
      val spreadVert =
        if (count > 1) cos(worldTimeSec * 31f + i * 1.7f) * weapon.spreadRad * spreadMult * 0.32f
        else 0f

      val sx = baseDirX + perpRightX * spreadYaw + perpUpX * spreadVert
      val sy = baseDirY + perpUpY * spreadVert
      val sz = baseDirZ + perpRightZ * spreadYaw + perpUpZ * spreadVert
      val sLen = hypot(hypot(sx, sz), sy).coerceAtLeast(1e-4f)
      val dirX = sx / sLen
      val dirY = sy / sLen
      val dirZ = sz / sLen

      bulletProjectiles +=
        BulletProjectileState(
          x = muzzleX,
          y = muzzleY,
          z = muzzleZ,
          prevX = muzzleX,
          prevY = muzzleY,
          prevZ = muzzleZ,
          vx = dirX * weapon.bulletSpeed,
          vy = dirY * weapon.bulletSpeed,
          vz = dirZ * weapon.bulletSpeed,
          damage = weapon.damage * activeArmoryModifiers.damageMult * (if (activeLaunchEvent == MatchLaunchEvent.WEAPON_SURGE) 1.15f else 1.0f),
          knockback = if (weapon.isHeavyMg || weapon.isMarksman) 5.2f else 2.8f,
          remainingDist = effectiveRange,
          attackerWeapon = weapon,
          armorPenetration = (weapon.armorPen + activeArmoryModifiers.armorPenetrationRatio).coerceIn(0f, 0.75f),
          startX = muzzleX,
          startY = muzzleY,
          startZ = muzzleZ,
          maxRange = effectiveRange,
          tracerColorHex = weapon.tracerColorHex,
          tracerWidthM = weapon.tracerWidthM,
          isFromBot = false,
        )
    }

    // Apply per-shot upward recoil kick from weapons.json
    if (weapon.recoilKickDeg > 0f) {
      val kickRad = Math.toRadians(weapon.recoilKickDeg.toDouble()).toFloat()
      val minP = if (isScoped) -1.08f else -0.65f
      val maxP = if (isScoped) 0.14f else 1.08f
      camPitchRad = (camPitchRad - kickRad).coerceIn(minP, maxP)
    }

    alertNearbyPeople(playerX, playerZ, radius = 38f, isGunfire = true)
    recordGunshotAlert(playerX, playerZ)

    // Auto Switch Gun or trigger automatic reload when clip empties
    if (magLeft <= 0) {
      if (input.autoSwitchGun) {
        val nextReady =
          WeaponType.entries.firstOrNull { it != WeaponType.FISTS && it != weapon && it in ownedWeapons && currentMagAmmo(it) > 0 }
        if (nextReady != null) {
          equippedWeapon = nextReady
          syncWeaponSlots(nextReady)
          isScoped = false
          sniperHoldScoping = false
          showBanner("AUTO SWITCH · ${nextReady.shortTag}")
          return
        }
      }
      triggerManualReload()
    }
  }

  internal fun applyDamageToPedestrian(
    ped: PedestrianRuntimeState,
    damage: Float,
    knockbackSpeed: Float,
    dirX: Float,
    dirZ: Float,
    hitZone: HitZone,
    fromGunfire: Boolean,
    fromPlayer: Boolean,
    attackerBot: PedestrianRuntimeState? = null,
    armorPenetration: Float = 0f,
  ) {
    var effectiveDamage = damage
    var armorAbsorbed = false
    val penMitigation = (1f - armorPenetration.coerceIn(0f, 0.75f))
    if (hitZone == HitZone.HEAD && ped.helmetLevel >= 3 && ped.helmetDurability > 0f) {
      val ratio = (if (ped.helmetLevel >= 4) 0.55f else 0.40f) * penMitigation
      effectiveDamage = damage * (1f - ratio)
      ped.helmetDurability = max(0f, ped.helmetDurability - damage * 0.55f)
      if (ped.helmetDurability <= 0f) ped.helmetLevel = 0
      armorAbsorbed = true
    } else if (hitZone != HitZone.HEAD && ped.vestLevel >= 3 && ped.vestDurability > 0f) {
      val ratio = (if (ped.vestLevel >= 4) 0.58f else 0.42f) * penMitigation
      effectiveDamage = damage * (1f - ratio)
      ped.vestDurability = max(0f, ped.vestDurability - damage * 0.60f)
      if (ped.vestDurability <= 0f) ped.vestLevel = 0
      armorAbsorbed = true
    }
    if (fromPlayer && fromGunfire && hitZone == HitZone.HEAD) {
      effectiveDamage = effectiveDamage.coerceAtLeast(MIN_PLAYER_HEADSHOT_DAMAGE)
    }

    ped.hp = max(0f, ped.hp - effectiveDamage)
    ped.vx = dirX * knockbackSpeed
    ped.vz = dirZ * knockbackSpeed
    ped.hitReactZone = hitZone
    ped.hitReactTimerSec = 0.72f
    ped.hitReactDirSign = if (sin(worldTimeSec * 19f + ped.x) >= 0f) 1f else -1f

    if (fromPlayer && !ped.isFriend) {
      ped.isHostileTarget = true
      ped.targetPlayer = true
    } else if (attackerBot != null && !ped.isFriend && attackerBot.id != ped.id) {
      ped.isHostileTarget = true
      ped.targetEnemyBotId = attackerBot.id
    }

    val sparkY =
      ped.y +
        when (hitZone) {
          HitZone.HEAD -> 1.50f
          HitZone.TORSO -> ENEMY_CHEST_AIM_Y
          HitZone.LEGS -> 0.45f
          HitZone.NONE -> 1.05f
        }
    val sparkColor =
      when {
        hitZone == HitZone.HEAD -> floatArrayOf(1.0f, 0.12f, 0.16f)
        armorAbsorbed -> floatArrayOf(0.28f, 0.88f, 1.0f)
        else -> floatArrayOf(1.0f, 1.0f, 1.0f)
      }
    spawnImpactBurst(
      x = ped.x,
      y = sparkY,
      z = ped.z,
      color = sparkColor,
      particleCount = if (hitZone == HitZone.HEAD) 9 else 6,
      isHeadshot = (hitZone == HitZone.HEAD),
    )

    if (fromPlayer) {
      val dealtInt = effectiveDamage.toInt().coerceAtLeast(1)
      hitmarkerFlashSec = 0.72f
      lastHitDamage = dealtInt
      lastHitZone = hitZone
      lastHitArmorAbsorbed = armorAbsorbed
      playerDamageDealt += dealtInt
      val hitWorldY =
        ped.y +
          when (hitZone) {
            HitZone.HEAD -> 1.78f
            HitZone.TORSO -> 1.24f
            HitZone.LEGS -> 0.58f
            HitZone.NONE -> 1.32f
          }
      spawnFloatingDamagePopup(
        amount = dealtInt,
        isHeadshot = (hitZone == HitZone.HEAD),
        armorAbsorbed = armorAbsorbed,
        isKillBlow = (ped.hp <= 0f),
        worldX = ped.x,
        worldY = hitWorldY,
        worldZ = ped.z,
      )
      showBanner(
        when {
          ped.hp <= 0f && hitZone == HitZone.HEAD -> "HEADSHOT KO! +$45"
          ped.hp <= 0f -> "KNOCKOUT! +$45"
          armorAbsorbed && hitZone == HitZone.HEAD -> "ARMORED HELMET HIT!"
          armorAbsorbed -> "VEST ARMOR HIT!"
          hitZone == HitZone.HEAD && fromGunfire -> "HEADSHOT CRIT!"
          hitZone == HitZone.HEAD -> "HEAD STRIKE!"
          hitZone == HitZone.LEGS -> "LOW LEG HIT!"
          else -> "BODY HIT!"
        }
      )
    }

    if (ped.hp <= 0f) {
      if (ped.drivingVehicleId != null) {
        botController.releaseBotVehicle(ped)
      }
      ped.reactionState = NpcReactionState.KNOCKED_DOWN
      ped.downedTimerSec = 0f
      ped.respawnTimerSec =
        when {
          ped.isFriend -> 35.0f
          ped.isRivalFighter -> 18.0f
          else -> 10.0f
        }
      ped.attackMove = null
      ped.isHostileTarget = false
      ped.targetEnemyBotId = null
      ped.targetPlayer = false
      if (!ped.isFriend && (ped.isRivalFighter || ped.weapon != WeaponType.FISTS || ped.botMedkits > 0)) {
        dropRivalLoot(ped)
      }
      if (fromPlayer) {
        npcDefeatedCount++
        playerCash += if (ped.isPoliceOfficer) 75 else 65
        val targetName = if (ped.isPoliceOfficer) "VICE PD" else rivalDisplayName(ped)
        val hsPrefix = if (hitZone == HitZone.HEAD) "HEADSHOT " else ""
        lastKillFeedText = "${hsPrefix}YOU [${equippedWeapon.shortTag}] x $targetName"
        lastKillFeedTimerSec = 3.2f
        lastKillWasHeadshot = (hitZone == HitZone.HEAD)
        killCrestTimerSec = killCrestDurationSec
        killCrestWasHeadshot = (hitZone == HitZone.HEAD)
        killCrestSeq++
        killCrestTargetName = targetName
        onEconomyChanged?.invoke()
        onCombatSfx?.invoke(CombatSfxEvent.CASH)
        onCombatSfx?.invoke(CombatSfxEvent.ELIMINATION_STREAK)
      } else if (ped.isFriend) {
        val kName = attackerBot?.let { rivalDisplayName(it) } ?: "ENEMY"
        val fName = friendDisplayName(ped)
        lastKillFeedText = "$kName KNOCKED $fName"
        lastKillFeedTimerSec = 3.6f
        lastKillWasHeadshot = (hitZone == HitZone.HEAD)
        showBanner("$fName KNOCKED DOWN! GO HELP UP!")
      } else if (attackerBot != null) {
        val kName = rivalDisplayName(attackerBot)
        val vName = rivalDisplayName(ped)
        lastKillFeedText = "$kName [${attackerBot.weapon.shortTag}] x $vName"
        lastKillFeedTimerSec = 2.8f
        lastKillWasHeadshot = (hitZone == HitZone.HEAD)
        showBanner("$kName KO'D $vName")
      }
    } else if (ped.isFriend) {
      ped.reactionState = NpcReactionState.COMPANION
    } else if (ped.isPoliceOfficer) {
      ped.reactionState = NpcReactionState.FIGHTING_BACK
      ped.panicTimerSec = 30f
    } else if (ped.isRivalFighter || ped.weapon != WeaponType.FISTS || attackerBot != null) {
      ped.reactionState = NpcReactionState.FIGHTING_BACK
      ped.panicTimerSec = 18f
    } else if (fromGunfire || !ped.isBraveDefender || ped.hp < 35f) {
      ped.reactionState = NpcReactionState.HANDS_UP_FLINCH
      ped.panicTimerSec = 9.5f
      ped.attackMove = null
    } else {
      ped.reactionState = NpcReactionState.FIGHTING_BACK
      ped.panicTimerSec = 10f
    }
  }

  private fun applyDamageToEjectedNpc(
    npc: EjectedNpcState,
    damage: Float,
    knockbackSpeed: Float,
    dirX: Float,
    dirZ: Float,
    hitZone: HitZone,
  ) {
    val finalDamage = if (hitZone == HitZone.HEAD) damage.coerceAtLeast(MIN_PLAYER_HEADSHOT_DAMAGE) else damage
    npc.hp = max(0f, npc.hp - finalDamage)
    npc.vx = dirX * knockbackSpeed
    npc.vz = dirZ * knockbackSpeed
    npc.hitReactZone = hitZone
    npc.hitReactTimerSec = 0.70f
    npc.hitReactDirSign = if (sin(worldTimeSec * 19f + npc.x) >= 0f) 1f else -1f
    val sparkY =
      when (hitZone) {
        HitZone.HEAD -> npc.y + 1.50f
        HitZone.TORSO -> npc.y + ENEMY_CHEST_AIM_Y
        HitZone.LEGS -> npc.y + 0.42f
        HitZone.NONE -> npc.y + 1.0f
      }
    val sparkColor =
      if (hitZone == HitZone.HEAD) floatArrayOf(1.0f, 0.12f, 0.16f)
      else floatArrayOf(1.0f, 1.0f, 1.0f)
    spawnImpactBurst(
      x = npc.x,
      y = sparkY,
      z = npc.z,
      color = sparkColor,
      particleCount = if (hitZone == HitZone.HEAD) 9 else 6,
      isHeadshot = (hitZone == HitZone.HEAD),
    )
    val dealtInt = finalDamage.toInt().coerceAtLeast(1)
    hitmarkerFlashSec = 0.72f
    lastHitDamage = dealtInt
    lastHitZone = hitZone
    lastHitArmorAbsorbed = false
    playerDamageDealt += dealtInt
    spawnFloatingDamagePopup(
      amount = dealtInt,
      isHeadshot = (hitZone == HitZone.HEAD),
      armorAbsorbed = false,
      isKillBlow = (npc.hp <= 0f),
      worldX = npc.x,
      worldY = sparkY + 0.22f,
      worldZ = npc.z,
    )
    if (npc.hp <= 0f) {
      npc.isDead = true
      npc.isFleeing = false
      npcDefeatedCount++
      playerCash += 45
      lastKillFeedText = "${if (hitZone == HitZone.HEAD) "HEADSHOT " else ""}YOU [${equippedWeapon.shortTag}] x CITIZEN"
      lastKillFeedTimerSec = 3.2f
      lastKillWasHeadshot = (hitZone == HitZone.HEAD)
      killCrestTimerSec = killCrestDurationSec
      killCrestWasHeadshot = (hitZone == HitZone.HEAD)
      killCrestSeq++
      killCrestTargetName = "CITIZEN"
      onCombatSfx?.invoke(CombatSfxEvent.CASH)
      onCombatSfx?.invoke(CombatSfxEvent.ELIMINATION_STREAK)
      showBanner(if (hitZone == HitZone.HEAD) "HEADSHOT KO! +$45" else "KNOCKOUT! +$45")
      onEconomyChanged?.invoke()
    } else {
      npc.isFleeing = true
      showBanner(if (hitZone == HitZone.HEAD) "HEAD HIT!" else "BODY HIT!")
    }
  }

  private fun spawnImpactBurst(
    x: Float,
    y: Float,
    z: Float,
    color: FloatArray,
    particleCount: Int,
    isHeadshot: Boolean,
  ) {
    if (!input.visualEffectsEnabled) return
    val coreScale = if (isHeadshot) 0.19f else 0.14f
    val coreDur = if (isHeadshot) 0.28f else 0.20f
    hitSparks +=
      HitSparkState(
        x = x,
        y = y,
        z = z,
        color = color.copyOf(),
        durationSec = coreDur,
        baseScale = coreScale,
        isParticle = false,
      )
    val seedBase = worldTimeSec * 31.7f + x * 7.3f + z * 5.1f
    for (i in 0 until particleCount) {
      val angle = (i.toFloat() / particleCount.coerceAtLeast(1)) * (2f * PI.toFloat()) + sin(seedBase + i * 2.3f) * 0.45f
      val spd = (if (isHeadshot) 4.4f else 3.2f) + (i % 3) * 0.95f
      val upVel = (if (isHeadshot) 2.9f else 1.8f) + cos(seedBase + i * 1.7f) * 1.1f
      hitSparks +=
        HitSparkState(
          x = x,
          y = y,
          z = z,
          color = color.copyOf(),
          durationSec = if (isHeadshot) 0.34f + (i % 3) * 0.05f else 0.24f + (i % 2) * 0.06f,
          vx = cos(angle) * spd,
          vy = upVel,
          vz = sin(angle) * spd,
          baseScale = if (isHeadshot) 0.085f else 0.062f,
          isParticle = true,
        )
    }
    while (hitSparks.size > 160) {
      hitSparks.removeAt(0)
    }
  }

  private fun spawnFloatingDamagePopup(
    amount: Int,
    isHeadshot: Boolean,
    armorAbsorbed: Boolean,
    isKillBlow: Boolean,
    worldX: Float,
    worldY: Float,
    worldZ: Float,
  ) {
    damagePopupSeq++
    val spreadPattern = floatArrayOf(0f, -0.022f, 0.022f, -0.036f, 0.036f)
    val jitterX = spreadPattern[(damagePopupSeq % spreadPattern.size).toInt()]
    activeDamagePopups +=
      DamagePopupRuntime(
        id = damagePopupSeq,
        amount = amount,
        isHeadshot = isHeadshot,
        armorAbsorbed = armorAbsorbed,
        isKillBlow = isKillBlow,
        worldX = worldX,
        worldY = worldY,
        worldZ = worldZ,
        jitterX = jitterX,
      )
    if (activeDamagePopups.size > 10) {
      activeDamagePopups.removeAt(0)
    }
  }

  private fun projectWorldToScreenNorm(wx: Float, wy: Float, wz: Float): Pair<Float, Float> {
    var fx = camLookAt.x - camPos.x
    var fy = camLookAt.y - camPos.y
    var fz = camLookAt.z - camPos.z
    val fLen = sqrt(fx * fx + fy * fy + fz * fz)
    if (fLen < 1e-4f) return Pair(0.5f, 0.42f)
    fx /= fLen; fy /= fLen; fz /= fLen

    // Right = normalize(forward x up(0,1,0)) = (-fz, 0, fx)
    var rx = -fz
    var rz = fx
    val rLen = hypot(rx, rz)
    if (rLen < 1e-4f) {
      rx = 1f; rz = 0f
    } else {
      rx /= rLen; rz /= rLen
    }

    // Up = right x forward
    val ux = -rz * fy
    val uy = rz * fx - rx * fz
    val uz = rx * fy

    val dx = wx - camPos.x
    val dy = wy - camPos.y
    val dz = wz - camPos.z
    val zCam = dx * fx + dy * fy + dz * fz
    if (zCam <= 0.20f) return Pair(0.5f, 0.42f)

    val xCam = dx * rx + dz * rz
    val yCam = dx * ux + dy * uy + dz * uz
    val halfFovRad = Math.toRadians(camFovDeg.coerceIn(15f, 110f) * 0.5)
    val tanHalfFov = tan(halfFovRad).toFloat().coerceAtLeast(0.1f)
    val aspect = viewportAspect.coerceIn(0.45f, 3.2f)
    val ndcX = xCam / (zCam * tanHalfFov * aspect)
    val ndcY = yCam / (zCam * tanHalfFov)
    val sx = (0.5f + 0.5f * ndcX).coerceIn(0.10f, 0.90f)
    val sy = (0.5f - 0.5f * ndcY).coerceIn(0.14f, 0.80f)
    return Pair(sx, sy)
  }

  fun alertNearbyPeople(originX: Float, originZ: Float, radius: Float, isGunfire: Boolean) {
    for (ped in pedestrians) {
      if (ped.reactionState == NpcReactionState.KNOCKED_DOWN || ped.isFriend) continue
      val d = CollisionSolver.distXZ(ped.x, ped.z, originX, originZ)
      if (d > radius) continue

      if (ped.isRivalFighter) {
        ped.reactionState = NpcReactionState.FIGHTING_BACK
        ped.panicTimerSec = 18f
        ped.isHostileTarget = true
        continue
      }

      if (isGunfire) {
        if (ped.reactionState == NpcReactionState.STROLLING || ped.reactionState == NpcReactionState.FIGHTING_BACK) {
          ped.reactionState = NpcReactionState.HANDS_UP_FLINCH
        }
        ped.panicTimerSec = 10.5f
        ped.attackMove = null
      } else {
        if (ped.isBraveDefender && d < 10f && ped.hp >= 35f) {
          ped.reactionState = NpcReactionState.FIGHTING_BACK
          ped.panicTimerSec = 10f
        } else if (ped.reactionState == NpcReactionState.STROLLING) {
          ped.reactionState = NpcReactionState.HANDS_UP_FLINCH
          ped.panicTimerSec = 8.0f
        } else if (ped.reactionState == NpcReactionState.FLEEING) {
          ped.panicTimerSec = max(ped.panicTimerSec, 8.0f)
        }
      }
    }

    for (npc in ejectedNpcs) {
      if (npc.isDead || npc.inWater) continue
      val d = CollisionSolver.distXZ(npc.x, npc.z, originX, originZ)
      if (d <= radius) {
        npc.isFleeing = true
      }
    }
  }

  private data class CrosshairTargetHit(
    val x: Float,
    val y: Float,
    val z: Float,
    val dist3D: Float,
    val dot: Float,
  )

  private fun findBestCrosshairTarget(
    maxDist: Float,
    requireInFront: Boolean,
    minDot: Float = 0.72f,
  ): CrosshairTargetHit? {
    val aimYaw = if (isScoped || camPitchRad <= -0.02f) normalizeAngleRad(camYawRad + PI.toFloat()) else playerYawRad
    val elev =
      when {
        isScoped -> (-camPitchRad).coerceIn(-0.42f, 1.08f)
        camPitchRad <= -0.02f -> (-camPitchRad).coerceIn(0f, 1.20f)
        camPitchRad > 0.28f -> -((camPitchRad - 0.28f) * 0.85f).coerceIn(0f, 0.72f)
        else -> 0f
      }
    val cosE = cos(elev)
    val aimX = sin(aimYaw) * cosE
    val aimY = sin(elev)
    val aimZ = cos(aimYaw) * cosE
    val eyeY = playerY + (if (isScoped) 1.34f else 1.22f)

    var bestScore = Float.POSITIVE_INFINITY
    var best: CrosshairTargetHit? = null

    fun consider(tx: Float, ty: Float, tz: Float) {
      val dx = tx - playerX
      val dy = (ty + 1.10f) - eyeY
      val dz = tz - playerZ
      val d3 = hypot(hypot(dx, dz), dy)
      if (d3 > maxDist) return
      val dot =
        if (d3 > 0.2f) (dx / d3) * aimX + (dy / d3) * aimY + (dz / d3) * aimZ
        else 1f
      if (requireInFront && d3 > 0.2f && dot < minDot) return
      // Favor targets closest to the center crosshair while still preferring nearby threats
      val score = d3 * (1.28f - dot.coerceIn(0f, 1f))
      if (score < bestScore) {
        bestScore = score
        best = CrosshairTargetHit(tx, ty, tz, d3, dot)
      }
    }

    for (ped in pedestrians) {
      if (ped.reactionState == NpcReactionState.KNOCKED_DOWN || ped.isFriend) continue
      consider(ped.x, ped.y, ped.z)
    }
    for (ped in policeOfficers) {
      if (ped.reactionState == NpcReactionState.KNOCKED_DOWN || ped.isFriend) continue
      consider(ped.x, ped.y, ped.z)
    }
    for (npc in ejectedNpcs) {
      if (npc.isDead || npc.inWater || npc.fallProgress > 0.5f) continue
      consider(npc.x, npc.y, npc.z)
    }

    return best
  }

  private fun findClosestNonFriendNpc(
    maxDist: Float,
    requireInFront: Boolean,
    minDot: Float = 0.72f,
  ): Pair<Float, Float>? =
    findBestCrosshairTarget(maxDist = maxDist, requireInFront = requireInFront, minDot = minDot)?.let { Pair(it.x, it.z) }

  private fun hasClearLineOfSightToEnemy(
    tx: Float,
    ty: Float,
    tz: Float,
    targetHeightOffset: Float = 1.12f,
  ): Boolean {
    val startX = playerX
    val startY = playerY + if (isScoped) 1.22f else 1.18f
    val startZ = playerZ
    val dx = tx - startX
    val dy = (ty + targetHeightOffset) - startY
    val dz = tz - startZ
    val dist = hypot(hypot(dx, dz), dy)
    if (dist <= 0.35f) return true
    val dirX = dx / dist
    val dirY = dy / dist
    val dirZ = dz / dist
    val tMin = 0.20f
    val tMax = (dist - 0.30f).coerceAtLeast(tMin)
    for (box in activeAabbColliders) {
      if (box.tag.contains("Sofa") || box.tag.contains("Table") || box.tag.contains("Bench")) continue
      if (intersectRayAabb3D(startX, startY, startZ, dirX, dirY, dirZ, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, tMin, tMax) != null) {
        return false
      }
    }
    val horizLen = hypot(dirX, dirZ)
    if (horizLen > 1e-4f) {
      val rdx = dirX / horizLen
      val rdz = dirZ / horizLen
      for (obox in world.orientedBoxColliders) {
        val tXZ = CollisionSolver.intersectRayOrientedBoxXZ(startX, startZ, rdx, rdz, obox)
        if (tXZ != null) {
          val t3D = tXZ / horizLen
          if (t3D in tMin..tMax) {
            val hitY = startY + dirY * t3D
            if (hitY in obox.minY..obox.maxY) return false
          }
        }
      }
      if (glooWalls.isNotEmpty()) {
        val endX = startX + dirX * tMax
        val endZ = startZ + dirZ * tMax
        for (wall in glooWalls) {
          if (wall.hp <= 0f) continue
          val tFrac = intersectSegmentGlooWall(startX, startZ, endX, endZ, wall)
          if (tFrac != null) {
            val t3D = tFrac * tMax
            if (t3D in tMin..tMax) {
              val hitY = startY + dirY * t3D
              if (hitY in wall.y..(wall.y + 2.35f)) return false
            }
          }
        }
      }
    }
    return true
  }

  private fun findBestVisibleAutoAimTarget(
    maxDist: Float,
    minDot: Float,
  ): CrosshairTargetHit? {
    val aimYaw = normalizeAngleRad(camYawRad + PI.toFloat())
    val elev = (-camPitchRad).coerceIn(-0.42f, 1.08f)
    val cosE = cos(elev)
    val aimX = sin(aimYaw) * cosE
    val aimY = sin(elev)
    val aimZ = cos(aimYaw) * cosE
    val eyeY = playerY + if (isScoped) 1.22f else 1.18f

    var bestScore = Float.POSITIVE_INFINITY
    var best: CrosshairTargetHit? = null

    fun consider(tx: Float, ty: Float, tz: Float) {
      val dx = tx - playerX
      val dy = (ty + ENEMY_CHEST_AIM_Y) - eyeY
      val dz = tz - playerZ
      val dXZ = hypot(dx, dz)
      if (dXZ > MAX_COMBAT_RANGE_M) return
      val d3 = hypot(dXZ, dy)
      if (d3 > min(maxDist, MAX_COMBAT_RANGE_M)) return
      val dot =
        if (d3 > 0.2f) (dx / d3) * aimX + (dy / d3) * aimY + (dz / d3) * aimZ
        else 1f
      if (d3 > 0.2f && dot < minDot) return
      if (!hasClearLineOfSightToEnemy(tx, ty, tz, targetHeightOffset = ENEMY_CHEST_AIM_Y)) return
      val score = d3 * (1.28f - dot.coerceIn(0f, 1f))
      if (score < bestScore) {
        bestScore = score
        best = CrosshairTargetHit(tx, ty, tz, d3, dot)
      }
    }

    for (ped in pedestrians) {
      if (ped.reactionState == NpcReactionState.KNOCKED_DOWN || ped.isFriend) continue
      consider(ped.x, ped.y, ped.z)
    }
    for (ped in policeOfficers) {
      if (ped.reactionState == NpcReactionState.KNOCKED_DOWN || ped.isFriend) continue
      consider(ped.x, ped.y, ped.z)
    }
    for (npc in ejectedNpcs) {
      if (npc.isDead || npc.inWater || npc.fallProgress > 0.5f) continue
      consider(npc.x, npc.y, npc.z)
    }
    return best
  }

  private fun snapAimToEnemyBody(
    maxDist: Float,
    minDot: Float,
    lerpAlpha: Float = 1f,
  ): CrosshairTargetHit? {
    val target = findBestVisibleAutoAimTarget(maxDist = maxDist, minDot = minDot) ?: return null
    val dx = target.x - playerX
    val dz = target.z - playerZ
    val distXZ = hypot(dx, dz).coerceAtLeast(0.35f)
    val eyeY = playerY + if (isScoped) 1.22f else 1.18f
    val targetAimYaw = angleBetweenXZ(dx, dz)
    val targetCamYaw = normalizeAngleRad(targetAimYaw + PI.toFloat())
    val desiredElev = atan2((target.y + ENEMY_CHEST_AIM_Y) - eyeY, distXZ).coerceIn(-0.42f, 1.08f)
    val minPitch = if (isScoped) -1.08f else -1.20f
    val maxPitch = if (isScoped) 0.48f else 1.08f
    val targetCamPitch = (-desiredElev).coerceIn(minPitch, maxPitch)

    val a = lerpAlpha.coerceIn(0f, 1f)
    if (a >= 0.999f) {
      camYawRad = targetCamYaw
      camPitchRad = targetCamPitch
    } else {
      camYawRad = lerpAngleRad(camYawRad, targetCamYaw, a)
      camPitchRad = (camPitchRad + (targetCamPitch - camPitchRad) * a).coerceIn(minPitch, maxPitch)
    }
    playerYawRad = normalizeAngleRad(camYawRad + PI.toFloat())
    return target
  }

  private data class CrosshairRayResult(
    val origin: Vec3,
    val dir: Vec3,
    val hitPoint: Vec3,
    val hitDist: Float,
    val hitEnemy: CrosshairTargetHit?,
  )

  private fun computeCrosshairAimRay(): Pair<Vec3, Vec3> {
    if (isScoped && equippedWeapon != WeaponType.FISTS) {
      val aimYaw = normalizeAngleRad(camYawRad + PI.toFloat())
      val fwdX = sin(aimYaw)
      val fwdZ = cos(aimYaw)
      val rightX = -cos(aimYaw)
      val rightZ = sin(aimYaw)
      val shoulderRight = if (equippedWeapon.isMarksman) 0.34f else 0.38f
      val backDist = if (equippedWeapon.isMarksman) 0.92f else 1.34f
      val eyeY = playerY + 1.18f
      val rawGoalPosY = (eyeY + sin(camPitchRad) * 0.28f).coerceAtLeast(playerY + 0.55f)
      val goalPosY =
        if (camPitchRad >= -0.05f) rawGoalPosY.coerceAtMost(playerY + 1.28f)
        else rawGoalPosY
      val origin = Vec3(
        playerX - fwdX * backDist + rightX * shoulderRight,
        goalPosY,
        playerZ - fwdZ * backDist + rightZ * shoulderRight,
      )
      val elev = (-camPitchRad).coerceIn(-0.42f, 1.08f)
      val dir = Vec3(fwdX * cos(elev), sin(elev), fwdZ * cos(elev))
      return Pair(origin, dir)
    }

    val insideEnclosed = currentInsideHouse != null && playerY < 6.4f && activeParkour == null
    val dist = if (insideEnclosed) min(cameraMode.footDist, 1.75f) else cameraMode.footDist
    val viewYaw = camYawRad
    val pitch = if (insideEnclosed) camPitchRad.coerceIn(-0.82f, 0.42f) else camPitchRad.coerceIn(-1.20f, 1.08f)
    val sitLookDrop = sitProgress * 0.29f + proneProgress * 0.74f
    val groundY = if (abs(playerY - smoothedCamGroundY) > 5.0f) playerY else smoothedCamGroundY
    val hasShoulderAimOffset = equippedWeapon != WeaponType.FISTS || isHoldingGlooWall || isHoldingFragGrenade
    val shoulderRight = CAM_THIRD_PERSON_SHOULDER_OFFSET_M
    val shoulderRightX = cos(viewYaw) * shoulderRight
    val shoulderRightZ = -sin(viewYaw) * shoulderRight
    val aimPivotY = groundY + 1.15f - sitLookDrop
    val shoulderPivot = Vec3(
      playerX + shoulderRightX,
      aimPivotY,
      playerZ + shoulderRightZ,
    )
    val upFrac = if (pitch < 0f) (-pitch / 1.20f).coerceIn(0f, 1f) else 0f
    val effectiveDist = dist * (1f - 0.30f * upFrac)
    val camX = shoulderPivot.x + sin(viewYaw) * cos(pitch) * effectiveDist
    val camZ = shoulderPivot.z + cos(viewYaw) * cos(pitch) * effectiveDist
    val terrainClearY = TerrainHeightfield.elevationAt(camX, camZ) + 0.52f
    val minH = max(groundY + 0.42f, terrainClearY)
    val maxH = if (insideEnclosed) groundY + 3.05f else groundY + 26f
    // Around the resting Free Fire camera pitch (~0.30 rad downward over the hero's head),
    // keep the reticle aim ray level along the chest/shoulder line instead of hitting the dirt at ~3.5m.
    // Dragging UP (pitch < 0) climbs cleanly and dragging steeply DOWN (pitch > 0.36) hits the ground.
    val neutralCeiling = CAM_THIRD_PERSON_DEFAULT_PITCH_RAD + 0.05f
    val pitchLiftGain =
      when {
        pitch <= neutralCeiling -> 0.45f
        pitch <= 0.50f -> 0.45f + ((pitch - neutralCeiling) / (0.50f - neutralCeiling)) * 0.55f
        else -> 1.0f
      }
    val rawCamY = shoulderPivot.y + sin(pitch) * effectiveDist * pitchLiftGain
    val neutralShoulderCap = groundY + 1.20f - sitLookDrop
    val camY =
      (if (pitch in -0.04f..neutralCeiling) rawCamY.coerceAtMost(neutralShoulderCap) else rawCamY)
        .coerceIn(minH, max(minH, maxH))
    val origin = Vec3(camX, camY, camZ)
    val targetLook =
      if (pitch < 0f) {
        val elev = -pitch
        val cosElev = cos(elev)
        val fwdX = -sin(viewYaw)
        val fwdZ = -cos(viewYaw)
        Vec3(
          shoulderPivot.x + fwdX * cosElev * 16f,
          shoulderPivot.y + sin(elev) * 16f,
          shoulderPivot.z + fwdZ * cosElev * 16f,
        )
      } else {
        shoulderPivot
      }
    val dx = targetLook.x - origin.x
    val dy = targetLook.y - origin.y
    val dz = targetLook.z - origin.z
    val len = hypot(hypot(dx, dz), dy).coerceAtLeast(1e-5f)
    return Pair(origin, Vec3(dx / len, dy / len, dz / len))
  }

  private fun resolveCrosshairWorldTarget(
    maxRange: Float,
    enemyRadius: Float = 0.52f,
  ): CrosshairRayResult {
    val (origin, dir) = computeCrosshairAimRay()
    val camToPlayerProj =
      (playerX - origin.x) * dir.x +
        (playerY + 1.10f - origin.y) * dir.y +
        (playerZ - origin.z) * dir.z
    val tMin = max(0.75f, camToPlayerProj + 0.40f)
    val maxRayT = tMin + min(maxRange, MAX_COMBAT_RANGE_M)
    var bestT = maxRayT

    val horizLen = hypot(dir.x, dir.z)

    // 1. Solid building AABBs
    for (box in activeAabbColliders) {
      if (box.tag.contains("Sofa") || box.tag.contains("Table") || box.tag.contains("Bench")) continue
      val tHit = intersectRayAabb3D(origin.x, origin.y, origin.z, dir.x, dir.y, dir.z, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, tMin, bestT)
      if (tHit != null && tHit < bestT) {
        bestT = tHit
      }
    }

    // 2. Oriented building boxes
    if (horizLen > 1e-4f) {
      val rdx = dir.x / horizLen
      val rdz = dir.z / horizLen
      for (obox in world.orientedBoxColliders) {
        val tXZ = CollisionSolver.intersectRayOrientedBoxXZ(origin.x, origin.z, rdx, rdz, obox)
        if (tXZ != null) {
          val t3D = tXZ / horizLen
          if (t3D in tMin..bestT) {
            val hitY = origin.y + dir.y * t3D
            if (hitY in obox.minY..obox.maxY) {
              bestT = t3D
            }
          }
        }
      }
    }

    // 3. Active Gloo Walls
    if (glooWalls.isNotEmpty() && horizLen > 1e-4f) {
      val endX = origin.x + dir.x * bestT
      val endZ = origin.z + dir.z * bestT
      for (wall in glooWalls) {
        if (wall.hp <= 0f) continue
        val tFrac = intersectSegmentGlooWall(origin.x, origin.z, endX, endZ, wall)
        if (tFrac != null) {
          val t3D = tFrac * bestT
          if (t3D in tMin..bestT) {
            val hitY = origin.y + dir.y * t3D
            if (hitY in wall.y..(wall.y + 2.35f)) {
              bestT = t3D
            }
          }
        }
      }
    }

    // 4. Terrain heightfield impact when aiming downward
    if (dir.y < -0.01f) {
      var prevT = tMin
      var t = tMin + 1.25f
      val step = 1.25f
      while (t <= bestT) {
        val rx = origin.x + dir.x * t
        val ry = origin.y + dir.y * t
        val rz = origin.z + dir.z * t
        val gy = TerrainHeightfield.elevationAt(rx, rz) + 0.05f
        if (ry <= gy) {
          var lo = prevT
          var hi = t
          repeat(3) {
            val mid = (lo + hi) * 0.5f
            val mx = origin.x + dir.x * mid
            val my = origin.y + dir.y * mid
            val mz = origin.z + dir.z * mid
            if (my <= TerrainHeightfield.elevationAt(mx, mz) + 0.05f) hi = mid else lo = mid
          }
          if (hi < bestT) bestT = hi
          break
        }
        prevT = t
        t += step
      }
    }

    // 5. Living enemy bodies strictly along the crosshair ray (no off-body auto-aim magnet!)
    var hitEnemy: CrosshairTargetHit? = null
    val scopeLongRangeAssist = isScoped && input.aimPrecisionMode == "Default"

    fun testEnemyCylinder(tx: Float, ty: Float, tz: Float) {
      val toX = tx - origin.x
      val toZ = tz - origin.z
      val approxDist = hypot(toX, toZ)
      if (approxDist > maxRayT + 2f) return
      val effectiveRad =
        if (scopeLongRangeAssist && approxDist > 22f) {
          min(0.80f, enemyRadius + (approxDist - 22f) * 0.011f)
        } else {
          enemyRadius
        }
      val tHit = intersectRayCylinderXZ(origin.x, origin.z, dir.x, dir.z, tx, tz, effectiveRad, tMin, bestT) ?: return
      val hitY = origin.y + dir.y * tHit
      if (hitY in ty..(ty + 1.78f)) {
        bestT = tHit
        hitEnemy = CrosshairTargetHit(tx, ty, tz, tHit, 1f)
      }
    }

    for (ped in pedestrians) {
      if (ped.reactionState == NpcReactionState.KNOCKED_DOWN || ped.isFriend) continue
      testEnemyCylinder(ped.x, ped.y, ped.z)
    }
    for (ped in policeOfficers) {
      if (ped.reactionState == NpcReactionState.KNOCKED_DOWN || ped.isFriend) continue
      testEnemyCylinder(ped.x, ped.y, ped.z)
    }
    for (npc in ejectedNpcs) {
      if (npc.isDead || npc.inWater || npc.fallProgress > 0.5f) continue
      testEnemyCylinder(npc.x, npc.y, npc.z)
    }

    var hitX = origin.x + dir.x * bestT
    var hitY = origin.y + dir.y * bestT
    var hitZ = origin.z + dir.z * bestT

    // Scoped body lock OR close-range unscoped auto-aim strictly within 5 meters of the enemy's body.
    if (hitEnemy == null && equippedWeapon != WeaponType.FISTS) {
      val autoTarget =
        when {
          isScoped && input.aimPrecisionMode != "Full Control" ->
            findBestVisibleAutoAimTarget(maxDist = maxRange, minDot = 0.96f)
          !isScoped ->
            findBestVisibleAutoAimTarget(maxDist = min(maxRange, 5.0f), minDot = 0.72f)
          else -> null
        }
      if (autoTarget != null) {
        hitEnemy = autoTarget
        hitX = autoTarget.x
        hitY = autoTarget.y + ENEMY_CHEST_AIM_Y
        hitZ = autoTarget.z
        bestT = autoTarget.dist3D
      }
    }

    // When the crosshair ray genuinely intersects an enemy body, aim cleanly into their body core
    // at the exact aimed height (head/torso/legs) so moving targets don't sidestep an outer-edge shot.
    val enemy = hitEnemy
    if (enemy != null) {
      val offX = hitX - enemy.x
      val offZ = hitZ - enemy.z
      val offDist = hypot(offX, offZ)
      if (offDist > 0.14f) {
        val scale = 0.14f / offDist
        hitX = enemy.x + offX * scale
        hitZ = enemy.z + offZ * scale
      }
    }

    return CrosshairRayResult(
      origin = origin,
      dir = dir,
      hitPoint = Vec3(hitX, hitY, hitZ),
      hitDist = bestT,
      hitEnemy = enemy,
    )
  }

  private fun refreshCrosshairTargetHighlight() {
    if (!isPlaying || isPaused || isPlayerEliminated || dropPhase != DropPhase.GROUND || activeVehicle != null || activeBoat != null || equippedWeapon == WeaponType.FISTS) {
      crosshairOnTarget = false
      crosshairOnHead = false
      return
    }
    val aim = resolveCrosshairWorldTarget(maxRange = equippedWeapon.range, enemyRadius = 0.52f)
    val hit = aim.hitEnemy
    if (hit == null) {
      crosshairOnTarget = false
      crosshairOnHead = false
      return
    }
    crosshairOnTarget = true
    crosshairOnHead = (aim.hitPoint.y - hit.y) in ENEMY_HEAD_ZONE_MIN_Y..1.85f
  }

  private fun stepCarjackSequence(seq: CarjackSequenceState, dt: Float) {
    seq.elapsedSec += dt
    val t = (seq.elapsedSec / seq.durationSec).coerceIn(0f, 1f)
    nearbyVehicle = null
    nearbyBoat = null
    isSitting = false
    isScoped = false
    sitProgress = 0f

    val targetCar = seq.vehicleId?.let { id -> vehicles.firstOrNull { it.id == id } }
    val targetBoat = seq.boatId?.let { id -> boats.firstOrNull { it.id == id } }
    val ejected = ejectedNpcs.firstOrNull { it.id == seq.npcId }

    if (targetCar != null) {
      targetCar.forwardSpeed *= 0.8f
      targetCar.isBraking = true

      val leftX = -cos(targetCar.yawRad)
      val leftZ = sin(targetCar.yawRad)
      val doorX = targetCar.x + leftX * 1.48f
      val doorZ = targetCar.z + leftZ * 1.48f
      val seatX = targetCar.x + leftX * 0.34f
      val seatZ = targetCar.z + leftZ * 0.34f

      when {
        t < 0.32f -> {
          val p = t / 0.32f
          playerX = seq.startX + (doorX - seq.startX) * p
          playerZ = seq.startZ + (doorZ - seq.startZ) * p
          playerY = computeGroundHeight(playerX, playerZ)
          playerYawRad = angleBetweenXZ(seatX - doorX, seatZ - doorZ)
          playerArmReachNorm = p
          playerSpeedNorm = 0.6f
          playerWalkCycle += dt * 10f

          if (ejected != null) {
            ejected.x = seatX
            ejected.z = seatZ
            ejected.y = 0.55f
            ejected.fallProgress = 0f
          }
        }
        t < 0.72f -> {
          val p = (t - 0.32f) / 0.40f
          playerX = doorX
          playerZ = doorZ
          playerY = computeGroundHeight(playerX, playerZ)
          playerYawRad = angleBetweenXZ(leftX, leftZ)
          playerArmReachNorm = 1.0f - p * 0.3f
          playerSpeedNorm = 0.3f

          if (ejected != null) {
            ejected.x = seatX + leftX * (0.4f + p * 2.1f)
            ejected.z = seatZ + leftZ * (0.4f + p * 2.1f)
            val arcLift = sin(p * PI.toFloat()) * 0.45f
            val groundY = computeGroundHeight(ejected.x, ejected.z)
            ejected.y = groundY + (1f - p) * 0.45f + arcLift
            ejected.fallProgress = (p * 1.15f).coerceIn(0f, 1f)
            ejected.yawRad = normalizeAngleRad(targetCar.yawRad + PI.toFloat() * 0.5f)
          }
        }
        else -> {
          val p = (t - 0.72f) / 0.28f
          playerX = doorX + (seatX - doorX) * p
          playerZ = doorZ + (seatZ - doorZ) * p
          playerY = computeGroundHeight(playerX, playerZ) + sin(p * PI.toFloat()) * 0.35f
          playerYawRad = lerpAngleRad(playerYawRad, targetCar.yawRad, (dt * 12f).coerceAtMost(1f))
          playerArmReachNorm = (1f - p).coerceAtLeast(0f)
        }
      }

      if (t >= 1f) {
        playerArmReachNorm = 0f
        activeCarjack = null
        activeVehicle = targetCar
        playerX = targetCar.x
        playerY = 0.25f
        playerZ = targetCar.z
        playerYawRad = targetCar.yawRad
        camYawRad = normalizeAngleRad(targetCar.yawRad + PI.toFloat())
        camPitchRad = 0.24f
        alertNearbyPeople(targetCar.x, targetCar.z, radius = 14f, isGunfire = false)
      }
    } else if (targetBoat != null) {
      targetBoat.forwardSpeed *= 0.8f
      val leftX = -cos(targetBoat.yawRad)
      val leftZ = sin(targetBoat.yawRad)
      val sideX = targetBoat.x + leftX * 1.6f
      val sideZ = targetBoat.z + leftZ * 1.6f

      if (t < 0.65f) {
        val p = t / 0.65f
        playerX = seq.startX + (sideX - seq.startX) * p
        playerZ = seq.startZ + (sideZ - seq.startZ) * p
        playerYawRad = angleBetweenXZ(targetBoat.x - playerX, targetBoat.z - playerZ)
        playerArmReachNorm = 1f
        if (ejected != null) {
          ejected.x = targetBoat.x + leftX * (0.4f + p * 2.6f)
          ejected.z = targetBoat.z + leftZ * (0.4f + p * 2.6f)
          ejected.y = -0.35f + sin(p * PI.toFloat()) * 0.75f - p * 0.45f
          ejected.fallProgress = p
        }
      } else {
        val p = (t - 0.65f) / 0.35f
        playerX = sideX + (targetBoat.x - sideX) * p
        playerZ = sideZ + (targetBoat.z - sideZ) * p
        playerArmReachNorm = (1f - p).coerceAtLeast(0f)
      }

      if (t >= 1f) {
        playerArmReachNorm = 0f
        activeCarjack = null
        activeBoat = targetBoat
        playerX = targetBoat.x
        playerY = targetBoat.bobY
        playerZ = targetBoat.z
        playerYawRad = targetBoat.yawRad
        camYawRad = normalizeAngleRad(targetBoat.yawRad + PI.toFloat())
        camPitchRad = 0.25f
      }
    } else {
      playerArmReachNorm = 0f
      activeCarjack = null
    }
  }

  private fun stepEjectedNpcs(dt: Float) {
    val iter = ejectedNpcs.iterator()
    while (iter.hasNext()) {
      val npc = iter.next()
      npc.ageSec += dt
      if (npc.hitReactTimerSec > 0f) {
        npc.hitReactTimerSec = max(0f, npc.hitReactTimerSec - dt)
        if (npc.hitReactTimerSec <= 0f) npc.hitReactZone = HitZone.NONE
      }

      if (npc.ageSec < 0.72f) continue

      if (npc.inWater) {
        npc.x += npc.vx * dt
        npc.z += npc.vz * dt
        npc.vx *= 0.92f
        npc.vz *= 0.92f
        npc.y = (TerrainHeightfield.WATER_SURFACE_Y - 0.36f) + sin(worldTimeSec * 2.4f + npc.x) * 0.04f
        npc.fallProgress = 0.2f
        npc.walkCycle += dt * 4f
        if (npc.ageSec > 12f) iter.remove()
        continue
      }

      val groundY = computeGroundHeight(npc.x, npc.z)
      if (npc.y > groundY || npc.vy > 0f) {
        npc.vy -= 18f * dt
        npc.x += npc.vx * dt
        npc.z += npc.vz * dt
        npc.y += npc.vy * dt
        if (npc.y <= groundY) {
          npc.y = groundY
          npc.vy = 0f
        }
      } else {
        npc.x += npc.vx * dt
        npc.z += npc.vz * dt
      }
      npc.vx *= 0.85f
      npc.vz *= 0.85f

      if (npc.isDead) {
        npc.fallProgress = min(1f, npc.fallProgress + 4.5f * dt)
        npc.downedAgeSec += dt
        if (npc.downedAgeSec > 4.5f) iter.remove()
        continue
      }

      when {
        npc.ageSec < 3.4f -> npc.fallProgress = 1.0f
        npc.ageSec < 4.3f -> {
          val standT = (npc.ageSec - 3.4f) / 0.9f
          npc.fallProgress = (1.0f - standT).coerceIn(0f, 1f)
        }
        else -> {
          npc.fallProgress = 0f
          if (npc.isFleeing) {
            val awayX = npc.x - playerX
            val awayZ = npc.z - playerZ
            val awayDist = hypot(awayX, awayZ).coerceAtLeast(0.01f)
            val dx = awayX / awayDist
            val dz = awayZ / awayDist
            npc.yawRad = lerpAngleRad(npc.yawRad, angleBetweenXZ(dx, dz), (dt * 12f).coerceAtMost(1f))
            val nx = npc.x + dx * 5.6f * dt
            val nz = npc.z + dz * 5.6f * dt
            val (rx, rz, _) =
              CollisionSolver.resolveAll(
                nx,
                nz,
                0.42f,
                activeAabbColliders,
                world.circleColliders,
                entityMinY = npc.y,
                entityMaxY = npc.y + 1.75f,
                orientedBoxes = world.orientedBoxColliders,
              )
            val clamped = CollisionSolver.clampCarToIsland(rx, rz, margin = 2.0f)
            npc.x = clamped.first
            npc.z = clamped.second
            npc.walkCycle += dt * 13.5f
          } else {
            val fwdX = sin(npc.yawRad)
            val fwdZ = cos(npc.yawRad)
            npc.x += fwdX * 1.9f * dt
            npc.z += fwdZ * 1.9f * dt
            npc.walkCycle += dt * 7.5f
          }
        }
      }

      if (npc.ageSec > 14f) iter.remove()
    }
  }

  private fun stepAiRoadTraffic(dt: Float) {
    for (v in vehicles) {
      if (!v.isAiTraffic || activeVehicle?.id == v.id) continue
      if (activeCarjack?.vehicleId == v.id) continue

      val loop =
        when {
          v.usesTownLoop -> world.roadLoopWaypointsTown
          v.usesUptownLoop -> world.roadLoopWaypointsUptown
          v.usesInnerLoop -> world.roadLoopWaypointsInner
          else -> world.roadLoopWaypointsOuter
        }
      val target = loop[v.waypointIndex % loop.size]
      val dx = target.first - v.x
      val dz = target.second - v.z
      val distToWp = hypot(dx, dz)

      if (distToWp < 3.6f) {
        v.waypointIndex = (v.waypointIndex + 1) % loop.size
      }

      val desiredYaw = angleBetweenXZ(dx, dz)
      val yawDiff = normalizeAngleRad(desiredYaw - v.yawRad)
      v.steerAngle = (yawDiff * 0.9f).coerceIn(-0.55f, 0.55f)
      v.yawRad = lerpAngleRad(v.yawRad, desiredYaw, (dt * 4.2f).coerceAtMost(1f))

      val fwdX = sin(v.yawRad)
      val fwdZ = cos(v.yawRad)
      var blockedAhead = false

      if (isPlaying && dropPhase == DropPhase.GROUND && activeVehicle == null && activeBoat == null) {
        val pdx = playerX - v.x
        val pdz = playerZ - v.z
        val proj = pdx * fwdX + pdz * fwdZ
        val lat = abs(pdx * fwdZ - pdz * fwdX)
        if (proj in 0.5f..8.0f && lat < 2.3f) {
          blockedAhead = true
        }
      }

      if (!blockedAhead) {
        for (other in vehicles) {
          if (other.id == v.id) continue
          val odx = other.x - v.x
          val odz = other.z - v.z
          val proj = odx * fwdX + odz * fwdZ
          val lat = abs(odx * fwdZ - odz * fwdX)
          if (proj in 0.5f..9.5f && lat < 2.6f) {
            blockedAhead = true
            break
          }
        }
      }

      val targetSpeed = if (blockedAhead) 0f else if (abs(yawDiff) > 0.5f) 7.5f else 11.8f
      val accelRate = if (blockedAhead) 14f else 7.5f
      v.forwardSpeed += (targetSpeed - v.forwardSpeed) * (dt * accelRate).coerceAtMost(1f)
      v.isBraking = blockedAhead || v.forwardSpeed > targetSpeed + 1.0f

      v.x += fwdX * v.forwardSpeed * dt
      v.z += fwdZ * v.forwardSpeed * dt
      v.y = computeGroundHeight(v.x, v.z, v.y + 0.45f)
      val (slopePitch, _) = TerrainHeightfield.computeSlopeAngles(v.x, v.z, v.yawRad)
      v.pitchRad += (slopePitch - v.pitchRad) * (dt * 8f).coerceAtMost(1f)
      v.wheelSpinRad += (v.forwardSpeed / 0.36f) * dt
      v.rollRad = (v.steerAngle * (v.forwardSpeed / 22f) * 0.045f).coerceIn(-0.06f, 0.06f)
    }
  }

  private fun stepAiOceanBoats(dt: Float) {
    for (b in boats) {
      if (!b.isAiCruise || activeBoat?.id == b.id) {
        b.bobY = sin(worldTimeSec * 2.2f + b.x * 0.1f) * 0.06f
        continue
      }
      if (activeCarjack?.boatId == b.id) continue

      val angularSpeed = b.maxSpeed / ((b.routeRadiusX + b.routeRadiusZ) * 0.5f)
      b.routeAngle += angularSpeed * dt
      val nextX = b.routeCenterX + cos(b.routeAngle) * b.routeRadiusX
      val nextZ = b.routeCenterZ + sin(b.routeAngle) * b.routeRadiusZ
      val vx = -sin(b.routeAngle) * b.routeRadiusX * angularSpeed
      val vz = cos(b.routeAngle) * b.routeRadiusZ * angularSpeed

      b.x = nextX
      b.z = nextZ
      b.yawRad = angleBetweenXZ(vx, vz)
      b.forwardSpeed = hypot(vx, vz)
      b.pitchRad = -0.05f
      b.rollRad = 0.06f
      b.bobY = sin(worldTimeSec * 2.6f + b.routeAngle * 3f) * 0.10f
      b.wakeIntensity = (b.forwardSpeed / 16f).coerceIn(0.2f, 1f)
    }
  }

  private fun stepPedestrians(dt: Float) {
    botController.stepAllBots(dt)
  }

  internal fun stepCompanion(friend: PedestrianRuntimeState, dt: Float) {
    if (friend.reactionState == NpcReactionState.KNOCKED_DOWN) return
    friend.reactionState = NpcReactionState.COMPANION
    friend.armsUpNorm = 0f
    friend.fallProgress = 0f
    friend.hp = min(friend.maxHp, friend.hp + 4.0f * dt)

    // Priority 0: If local player is knocked down, rush to help them up (5s revive)!
    if (isPlayerKnockedDown && !isPlayerEliminated && activeVehicle == null && activeBoat == null) {
      val dx = playerX - friend.x
      val dz = playerZ - friend.z
      val distToPlayer = hypot(dx, dz)
      if (distToPlayer > 0.1f) {
        friend.yawRad = lerpAngleRad(friend.yawRad, angleBetweenXZ(dx, dz), (dt * 12f).coerceAtMost(1f))
      }
      if (distToPlayer > 2.4f) {
        friend.sitProgress = max(0f, friend.sitProgress - 6f * dt)
        val stepMove = min(distToPlayer, 7.2f * dt)
        val nx = dx / distToPlayer.coerceAtLeast(0.05f)
        val nz = dz / distToPlayer.coerceAtLeast(0.05f)
        val (rx, rz, _) =
          CollisionSolver.resolveAll(
            friend.x + nx * stepMove,
            friend.z + nz * stepMove,
            0.38f,
            activeAabbColliders,
            world.circleColliders,
            entityMinY = friend.y,
            entityMaxY = friend.y + 1.75f,
            orientedBoxes = world.orientedBoxColliders,
          )
        val clamped = CollisionSolver.clampCarToIsland(rx, rz, margin = 1.9f)
        friend.x = clamped.first
        friend.z = clamped.second
        friend.walkCycle += dt * 14f
      } else {
        friend.sitProgress = min(0.65f, friend.sitProgress + 4.5f * dt)
        friend.attackMove = null
        advanceAllyRevivingPlayer(friend, dt)
      }
      return
    }

    // While player drives/sails, companion rides smoothly alongside in passenger seat
    if (activeVehicle != null || activeBoat != null) {
      val rightX = cos(playerYawRad)
      val rightZ = -sin(playerYawRad)
      friend.x = playerX + rightX * (1.8f + friend.friendSlot * 0.4f)
      friend.z = playerZ + rightZ * (1.8f + friend.friendSlot * 0.4f)
      friend.yawRad = playerYawRad
      friend.attackMove = null
      friend.sitProgress = 0f
      return
    }

    // 1. Check for nearby hostile NPCs attacking player or engaged by player!
    var targetEnemy: PedestrianRuntimeState? = null
    var bestEnemyDist = 22f
    for (other in pedestrians) {
      if (other.id == friend.id || other.isFriend || other.reactionState == NpcReactionState.KNOCKED_DOWN) {
        continue
      }
      if (other.reactionState == NpcReactionState.FIGHTING_BACK || other.isHostileTarget) {
        val d = CollisionSolver.distXZ(friend.x, friend.z, other.x, other.z)
        if (d < bestEnemyDist) {
          bestEnemyDist = d
          targetEnemy = other
        }
      }
    }

    if (targetEnemy != null) {
      friend.sitProgress = max(0f, friend.sitProgress - 6f * dt)
      val dx = targetEnemy.x - friend.x
      val dz = targetEnemy.z - friend.z
      val dist = hypot(dx, dz).coerceAtLeast(0.05f)
      val nx = dx / dist
      val nz = dz / dist
      friend.yawRad = lerpAngleRad(friend.yawRad, angleBetweenXZ(nx, nz), (dt * 12f).coerceAtMost(1f))

      if (friend.weapon != WeaponType.FISTS && dist in 4.2f..22f && hasLineOfSight(friend.x, friend.y + 1.35f, friend.z, targetEnemy.x, targetEnemy.y + 1.25f, targetEnemy.z)) {
        friend.attackMove = null
        if (friend.attackCooldownSec <= 0f) {
          val muzzleX = friend.x + sin(friend.yawRad) * 0.65f
          val muzzleY = friend.y + 1.24f
          val muzzleZ = friend.z + cos(friend.yawRad) * 0.65f
          val bdx = targetEnemy.x - muzzleX
          val bdy = (targetEnemy.y + 1.15f) - muzzleY
          val bdz = targetEnemy.z - muzzleZ
          val bDist = hypot(hypot(bdx, bdz), bdy).coerceAtLeast(1e-4f)
          val speed = friend.weapon.bulletSpeed.coerceAtLeast(180f)
          hitSparks += HitSparkState(muzzleX, muzzleY, muzzleZ, hexToRgbFloat(friend.weapon.muzzleFlashColorHex), durationSec = 0.08f)
          bulletProjectiles +=
            BulletProjectileState(
              x = muzzleX,
              y = muzzleY,
              z = muzzleZ,
              prevX = muzzleX,
              prevY = muzzleY,
              prevZ = muzzleZ,
              vx = (bdx / bDist) * speed,
              vy = (bdy / bDist) * speed,
              vz = (bdz / bDist) * speed,
              damage = friend.weapon.damage,
              knockback = 1.5f,
              remainingDist = max(30f, friend.weapon.range * 0.65f),
              fromEnemy = true,
              fromPlayer = false,
              attackerId = friend.id,
              attackerName = friendDisplayName(friend),
              attackerWeapon = friend.weapon,
              armorPenetration = friend.weapon.armorPen,
              startX = muzzleX,
              startY = muzzleY,
              startZ = muzzleZ,
              maxRange = friend.weapon.range,
              tracerColorHex = friend.weapon.tracerColorHex,
              tracerWidthM = friend.weapon.tracerWidthM,
              isFromBot = true,
            )
          friend.attackCooldownSec = max(0.50f, friend.weapon.fireIntervalSec * 2.2f)
          onGunshotAudio?.invoke(friend.weapon, false, muzzleX, muzzleY, muzzleZ)
          onCombatSfx?.invoke(CombatSfxEvent.GUN_LIGHT)
        }
        return
      }

      if (friend.attackMove != null) {
        friend.attackProgress += dt / friend.attackMove!!.durationSec
        if (friend.attackProgress >= 0.42f && friend.attackCooldownSec <= 0f && dist < 2.2f) {
          val move = friend.attackMove!!
          applyDamageToPedestrian(
            ped = targetEnemy,
            damage = 28f,
            knockbackSpeed = 4.6f,
            dirX = nx,
            dirZ = nz,
            hitZone = move.targetHitZone,
            fromGunfire = false,
            fromPlayer = false,
            attackerBot = friend,
          )
          friend.attackCooldownSec = 0.65f
          onCombatSfx?.invoke(CombatSfxEvent.HIT)
        }
        if (friend.attackProgress >= 1f) {
          friend.attackMove = null
          friend.attackProgress = 0f
        }
      } else if (dist > 1.45f) {
        val chaseSpeed = 6.2f
        val nextX = friend.x + nx * chaseSpeed * dt
        val nextZ = friend.z + nz * chaseSpeed * dt
        val (rx, rz, _) =
          CollisionSolver.resolveAll(
            nextX,
            nextZ,
            0.40f,
            activeAabbColliders,
            world.circleColliders,
            entityMinY = friend.y,
            entityMaxY = friend.y + 1.75f,
            orientedBoxes = world.orientedBoxColliders,
          )
        val clamped = CollisionSolver.clampCarToIsland(rx, rz, margin = 2.0f)
        friend.x = clamped.first
        friend.z = clamped.second
        friend.walkCycle += dt * 13.0f
      } else if (friend.attackCooldownSec <= 0f) {
        friend.attackMove =
          if (friend.friendSlot % 2 == 0) CombatMoveType.PUNCH_HOOK else CombatMoveType.KICK_ROUNDHOUSE
        friend.attackProgress = 0f
      }
      return
    }

    friend.attackMove = null

    // 2. Follow player closely in formation & sit together when chilling!
    val angleOffset =
      when (friend.friendSlot) {
        0 -> -2.2f // back-left
        1 -> 2.2f // back-right
        else -> 3.14f // right behind
      }
    val followAngle = playerYawRad + angleOffset
    val goalX = playerX + sin(followAngle) * 2.0f
    val goalZ = playerZ + cos(followAngle) * 2.0f

    val dx = goalX - friend.x
    val dz = goalZ - friend.z
    val distToGoal = hypot(dx, dz)

    if (distToGoal > 0.45f) {
      friend.sitProgress = max(0f, friend.sitProgress - 6f * dt)
      val followSpeed =
        when {
          distToGoal > 14f -> 10.5f // teleport/sprint catchup
          distToGoal > 4.0f -> 7.6f
          else -> 4.8f
        }
      if (distToGoal > 28f) {
        friend.x = goalX
        friend.z = goalZ
      } else {
        val nx = dx / distToGoal
        val nz = dz / distToGoal
        friend.yawRad = lerpAngleRad(friend.yawRad, angleBetweenXZ(nx, nz), (dt * 11f).coerceAtMost(1f))
        val stepMove = min(distToGoal, followSpeed * dt)
        val nextX = friend.x + nx * stepMove
        val nextZ = friend.z + nz * stepMove
        val (rx, rz, _) =
          CollisionSolver.resolveAll(
            nextX,
            nextZ,
            0.38f,
            activeAabbColliders,
            world.circleColliders,
            entityMinY = friend.y,
            entityMaxY = friend.y + 1.75f,
            orientedBoxes = world.orientedBoxColliders,
          )
        val clamped = CollisionSolver.clampSwimmerToWorld(rx, rz)
        friend.x = clamped.first
        friend.z = clamped.second
        friend.walkCycle += dt * (followSpeed * 1.9f)
      }
    } else {
      // Arrived beside player — face same way and mirror sitting pose!
      friend.yawRad = lerpAngleRad(friend.yawRad, playerYawRad, (dt * 6f).coerceAtMost(1f))
      friend.sitProgress =
        if (isSitting) min(1f, friend.sitProgress + 5.0f * dt)
        else max(0f, friend.sitProgress - 6.0f * dt)
    }
  }

  @Synchronized
  fun triggerParkour(): Boolean {
    if (!isPlaying || isPaused || isGunShopOpen || isStyleShopOpen || isPlayerEliminated || dropPhase != DropPhase.GROUND) {
      return false
    }
    if (activeVehicle != null || activeBoat != null || activeCarjack != null || activeParkour != null || isSwimming) {
      return false
    }
    val candidate = nearbyParkourCandidate ?: scanParkourCandidate(preferWideArc = true) ?: return false
    startParkour(candidate)
    return true
  }

  private fun startParkour(seq: ParkourSequenceState) {
    isSitting = false
    sitProgress = 0f
    isScoped = false
    activeAttackMove = null
    attackTimerSec = 0f
    activeLandingReaction = null
    landingReactionTimerSec = 0f
    airborneFallNorm = 0f
    jumpAnimNorm = 0f
    jumpVelYNorm = 0f
    turnBankNorm = 0f
    airborneLaunchVx = 0f
    airborneLaunchVz = 0f
    activeParkour = seq
    nearbyParkourCandidate = null
    nearbyParkourLabel = null
    playerYawRad = seq.targetYawRad
    playerVelY = 0f
    onCombatSfx?.invoke(CombatSfxEvent.CLIMB)
  }

  private fun stepParkourSequence(seq: ParkourSequenceState, dt: Float) {
    input.jumpQueued = false
    input.climbQueued = false
    seq.elapsedSec += dt
    val p = (seq.elapsedSec / seq.durationSec).coerceIn(0f, 1f)
    playerYawRad = lerpAngleRad(playerYawRad, seq.targetYawRad, (dt * 16f).coerceAtMost(1f))
    playerSpeedNorm = 0.4f

    if (seq.type == ParkourActionType.CLIMB_LEDGE) {
      // Phase 1 (0..0.42): Pull vertically to grip/hang with chest near rim; Phase 2 (0.42..1.0): Pull & step up onto top
      if (p <= 0.42f) {
        val t = (p / 0.42f).coerceIn(0f, 1f)
        val ease = t * (2f - t)
        playerX = seq.startX + (seq.midX - seq.startX) * ease
        playerY = seq.startY + (seq.midY - seq.startY) * ease
        playerZ = seq.startZ + (seq.midZ - seq.startZ) * ease
      } else {
        val t = ((p - 0.42f) / 0.58f).coerceIn(0f, 1f)
        val ease = t * t * (3f - 2f * t)
        playerX = seq.midX + (seq.targetX - seq.midX) * ease
        playerY = seq.midY + (seq.targetY - seq.midY) * ease
        playerZ = seq.midZ + (seq.targetZ - seq.midZ) * ease
      }
    } else {
      // VAULT_OVER: clean quadratic Bezier over mid apex onto far side
      val oneMinus = 1f - p
      playerX = oneMinus * oneMinus * seq.startX + 2f * oneMinus * p * seq.midX + p * p * seq.targetX
      playerY = oneMinus * oneMinus * seq.startY + 2f * oneMinus * p * seq.midY + p * p * seq.targetY
      playerZ = oneMinus * oneMinus * seq.startZ + 2f * oneMinus * p * seq.midZ + p * p * seq.targetZ
    }

    if (p >= 1f) {
      playerX = seq.targetX
      playerY = seq.targetY
      playerZ = seq.targetZ
      activeParkour = null
      if (seq.dropOffAfterVault) {
        // Vaulted off a rooftop parapet / 2F balcony railing -> carry forward momentum into freefall!
        isGrounded = false
        playerVelY = -1.6f
        airborneLaunchVx = seq.launchVelX
        airborneLaunchVz = seq.launchVelZ
        airPeakY = max(seq.startY, seq.midY - 0.1f)
        airStartY = seq.startY
      } else {
        isGrounded = true
        playerVelY = 0f
        airPeakY = playerY
        airStartY = playerY
      }
    }
  }

  internal fun isPointBlockedBySolidAabb(
    px: Float,
    pz: Float,
    minCheckY: Float,
    maxCheckY: Float,
    radius: Float = 0.34f,
    ignoreBox: AabbCollider? = null,
  ): Boolean {
    for (box in activeAabbColliders) {
      if (box === ignoreBox) continue
      if (box.maxY <= minCheckY || box.minY >= maxCheckY) continue
      if (CollisionSolver.resolveCircleVsAabb(px, pz, radius, box) != null) return true
    }
    return false
  }

  private fun scanParkourCandidate(preferWideArc: Boolean = false): ParkourSequenceState? {
    val mx = input.moveX.coerceIn(-1f, 1f)
    val my = input.moveY.coerceIn(-1f, 1f)
    val mag = hypot(mx, my)
    val dirX: Float
    val dirZ: Float
    if (mag > 0.14f) {
      val fwdX = -sin(camYawRad)
      val fwdZ = -cos(camYawRad)
      val rightX = cos(camYawRad)
      val rightZ = -sin(camYawRad)
      val wx = rightX * mx + fwdX * (-my)
      val wz = rightZ * mx + fwdZ * (-my)
      val len = hypot(wx, wz).coerceAtLeast(1e-5f)
      dirX = wx / len
      dirZ = wz / len
    } else {
      dirX = sin(playerYawRad)
      dirZ = cos(playerYawRad)
    }
    val targetYaw = angleBetweenXZ(dirX, dirZ)

    var bestCandidate: ParkourSequenceState? = null
    var bestScore = Float.MAX_VALUE

    // 1. Scan Thin Barriers / Railings / Rooftop Parapets / Yard & Enclave Walls for VAULT_OVER
    for (box in activeAabbColliders) {
      if (isFactoryTag(box.tag)) continue
      val topDelta = box.maxY - playerY
      if (topDelta < 0.38f || topDelta > 2.35f) continue
      if (box.minY > playerY + 1.32f) continue

      val cx = playerX.coerceIn(box.minX, box.maxX)
      val cz = playerZ.coerceIn(box.minZ, box.maxZ)
      val dx = cx - playerX
      val dz = cz - playerZ
      val dist = hypot(dx, dz)
      val maxDetectDist = if (preferWideArc) 1.65f else 1.45f
      if (dist > maxDetectDist) continue

      val forwardDot = if (dist > 0.03f) (dx * dirX + dz * dirZ) / dist else 1f
      val minDot = if (dist < 0.65f) 0.12f else 0.42f
      if (forwardDot < minDot) continue

      // Ray-march across box along probe direction to check thickness & exit face
      var exitStep = -1f
      for (stepIdx in 1..10) {
        val s = stepIdx * 0.18f
        val sx = cx + dirX * s
        val sz = cz + dirZ * s
        if (sx !in box.minX..box.maxX || sz !in box.minZ..box.maxZ) {
          exitStep = s
          break
        }
      }
      if (exitStep < 0f || exitStep > 1.45f) continue

      val farX = cx + dirX * (exitStep + 0.78f)
      val farZ = cz + dirZ * (exitStep + 0.78f)
      // Must not vault straight into a wall behind the railing/fence
      if (isPointBlockedBySolidAabb(farX, farZ, box.maxY - 0.15f, box.maxY + 1.45f, 0.32f, ignoreBox = box)) {
        continue
      }

      val farFloorY = computeGroundHeight(farX, farZ, box.maxY + 0.35f)
      val dropOff = farFloorY < playerY - 1.55f
      if (!dropOff && isPointBlockedBySolidAabb(farX, farZ, farFloorY + 0.40f, farFloorY + 1.68f, 0.32f, ignoreBox = box)) {
        continue
      }

      val midX = cx + dirX * (exitStep * 0.5f)
      val midZ = cz + dirZ * (exitStep * 0.5f)
      val midY = box.maxY + 0.22f
      val endY = if (dropOff) max(farFloorY, playerY - 0.35f) else farFloorY
      val tagLower = box.tag.lowercase()
      val label =
        when {
          dropOff -> "VAULT OFF"
          tagLower.contains("wall") || tagLower.contains("gate") -> "VAULT WALL"
          tagLower.contains("net") -> "VAULT NET"
          else -> "VAULT"
        }
      val score = dist + abs(topDelta - 0.9f) * 0.25f
      if (score < bestScore) {
        bestScore = score
        bestCandidate =
          ParkourSequenceState(
            type = ParkourActionType.VAULT_OVER,
            label = label,
            startX = playerX,
            startY = playerY,
            startZ = playerZ,
            midX = midX,
            midY = midY,
            midZ = midZ,
            targetX = farX,
            targetY = endY,
            targetZ = farZ,
            targetYawRad = targetYaw,
            dropOffAfterVault = dropOff,
            launchVelX = if (dropOff) dirX * 4.8f else 0f,
            launchVelZ = if (dropOff) dirZ * 4.8f else 0f,
            durationSec = if (dropOff) 0.44f else 0.48f,
          )
      }
    }

    // 2. Scan Elevated Walkable Surfaces, Wide Solid Props & Parked Cars for CLIMB_LEDGE
    val maxClimbReach = if (!isGrounded) 3.10f else 2.95f
    val probeDists = listOf(0.78f, 1.18f, 1.58f)
    for (pd in probeDists) {
      val px = playerX + dirX * pd
      val pz = playerZ + dirZ * pd

      // 2A. WalkableFloors (2F balconies, porches, crates, gun shop roof, clubhouse, gatehouse, rooftops)
      for (surface in world.walkableFloors) {
        if (isFactoryTag(surface.tag)) continue
        if (px !in surface.minX..surface.maxX || pz !in surface.minZ..surface.maxZ) continue
        val elev = surface.elevationAt(px, pz)
        val h = elev - playerY
        if (h < 0.44f || h > maxClimbReach) continue
        if (surface.tag.contains("Stairs", ignoreCase = true) && h < 0.72f) continue

        // Step slightly past any outer edge parapet/railing if one sits right along rim
        var tx = px
        var tz = pz
        if (isPointBlockedBySolidAabb(tx, tz, elev + 0.40f, elev + 1.65f, 0.34f)) {
          val nudgeX = playerX + dirX * (pd + 0.62f)
          val nudgeZ = playerZ + dirZ * (pd + 0.62f)
          if (nudgeX in surface.minX..surface.maxX &&
            nudgeZ in surface.minZ..surface.maxZ &&
            !isPointBlockedBySolidAabb(nudgeX, nudgeZ, elev + 0.40f, elev + 1.65f, 0.32f)
          ) {
            tx = nudgeX
            tz = nudgeZ
          } else {
            continue
          }
        }
        // Make sure there's no floor slab blocking right above player's start before grabbing rim
        val hangX = tx - dirX * 0.42f
        val hangZ = tz - dirZ * 0.42f
        val label =
          when {
            surface.tag.contains("Crate", true) -> "CLIMB CRATE"
            surface.tag.contains("Counter", true) -> "CLIMB COUNTER"
            surface.tag.contains("Roof", true) -> "CLIMB ROOF"
            surface.tag.contains("Balcony", true) -> "CLIMB BALCONY"
            else -> "CLIMB LEDGE"
          }
        val score = pd * 0.85f + h * 0.25f + (if (bestCandidate?.type == ParkourActionType.VAULT_OVER) 0.45f else 0f)
        if (score < bestScore) {
          bestScore = score
          bestCandidate =
            ParkourSequenceState(
              type = ParkourActionType.CLIMB_LEDGE,
              label = label,
              startX = playerX,
              startY = playerY,
              startZ = playerZ,
              midX = (playerX + hangX) * 0.5f + dirX * 0.18f,
              midY = max(playerY + 0.3f, elev - 0.68f),
              midZ = (playerZ + hangZ) * 0.5f + dirZ * 0.18f,
              targetX = tx,
              targetY = elev,
              targetZ = tz,
              targetYawRad = targetYaw,
              durationSec = (0.44f + h * 0.10f).coerceIn(0.46f, 0.72f),
            )
        }
      }

      // 2B. Wide AabbColliders (Tables, Sofas, Enclave Gate Piers, Water Tanks, etc.)
      for (box in activeAabbColliders) {
        if (isFactoryTag(box.tag)) continue
        val bw = box.maxX - box.minX
        val bd = box.maxZ - box.minZ
        if (bw < 0.65f || bd < 0.65f) continue
        if (px !in box.minX..box.maxX || pz !in box.minZ..box.maxZ) continue
        val h = box.maxY - playerY
        if (h < 0.44f || h > maxClimbReach) continue
        // Avoid full house exterior walls (use balconies/roof floors instead)
        if (box.maxY > 4.8f && world.houses.any { it.name == box.tag }) continue

        val tx = px.coerceIn(box.minX + 0.24f, box.maxX - 0.24f)
        val tz = pz.coerceIn(box.minZ + 0.24f, box.maxZ - 0.24f)
        if (isPointBlockedBySolidAabb(tx, tz, box.maxY + 0.40f, box.maxY + 1.65f, 0.32f, ignoreBox = box)) {
          continue
        }
        val tagLower = box.tag.lowercase()
        val label =
          when {
            tagLower.contains("crate") -> "CLIMB CRATE"
            tagLower.contains("tank") -> "CLIMB TANK"
            tagLower.contains("table") || tagLower.contains("sofa") -> "CLIMB UP"
            else -> "CLIMB LEDGE"
          }
        val score = pd * 0.90f + h * 0.25f + (if (bestCandidate?.type == ParkourActionType.VAULT_OVER) 0.45f else 0f)
        if (score < bestScore) {
          bestScore = score
          bestCandidate =
            ParkourSequenceState(
              type = ParkourActionType.CLIMB_LEDGE,
              label = label,
              startX = playerX,
              startY = playerY,
              startZ = playerZ,
              midX = (playerX + tx) * 0.5f,
              midY = max(playerY + 0.28f, box.maxY - 0.62f),
              midZ = (playerZ + tz) * 0.5f,
              targetX = tx,
              targetY = box.maxY,
              targetZ = tz,
              targetYawRad = targetYaw,
              durationSec = (0.44f + h * 0.10f).coerceIn(0.46f, 0.72f),
            )
        }
      }

      // 2C. Parked / Slow Sports Cars -> Climb onto hood or cabin roof!
      if (playerY < 1.8f) {
        for (car in vehicles) {
          if (abs(car.forwardSpeed) > 1.8f) continue
          val dx = px - car.x
          val dz = pz - car.z
          val c = cos(car.yawRad)
          val s = sin(car.yawRad)
          val lx = dx * c - dz * s
          val lz = dx * s + dz * c
          if (abs(lx) <= 0.95f && abs(lz) <= 2.10f) {
            val carElev = if (abs(lz) <= 0.85f) 1.42f else 0.96f
            val h = carElev - playerY
            if (h in 0.42f..2.15f) {
              val score = pd * 0.95f + h * 0.20f
              if (score < bestScore) {
                bestScore = score
                bestCandidate =
                  ParkourSequenceState(
                    type = ParkourActionType.CLIMB_LEDGE,
                    label = "CLIMB CAR",
                    startX = playerX,
                    startY = playerY,
                    startZ = playerZ,
                    midX = (playerX + px) * 0.5f,
                    midY = max(playerY + 0.25f, carElev - 0.35f),
                    midZ = (playerZ + pz) * 0.5f,
                    targetX = px,
                    targetY = carElev,
                    targetZ = pz,
                    targetYawRad = targetYaw,
                    durationSec = 0.50f,
                  )
              }
            }
          }
        }
      }
    }

    return bestCandidate
  }

  private fun applyLandingImpact(dropDist: Float, touchY: Float) {
    airborneFallNorm = 0f
    jumpAnimNorm = 0f
    jumpVelYNorm = 0f
    airborneLaunchVx = 0f
    airborneLaunchVz = 0f
    airPeakY = touchY
    airStartY = touchY

    when {
      dropDist >= 4.6f -> {
        val dmg = ((dropDist - 4.3f) * 9.0f).coerceIn(14f, 72f)
        applyIncomingDamageToPlayer(
          rawDamage = dmg,
          hitZone = HitZone.LEGS,
          attackerId = null,
          attackerName = "ROOFTOP FALL",
          attackerWeapon = WeaponType.FISTS,
        )
        activeLandingReaction = LandingReactionType.HARD_STAGGER
        landingReactionDurationSec = 0.86f
        landingReactionTimerSec = 0.86f
        camLandingDipY = -0.68f
        camImpactShake = 0.42f
        onCombatSfx?.invoke(CombatSfxEvent.LAND_HEAVY)
        showBanner("HARD ROOFTOP FALL · -${dmg.toInt()} HP!")

        // Nearby pedestrians react with shock to heavy roof crash
        for (ped in pedestrians) {
          if (ped.isFriend || ped.reactionState == NpcReactionState.KNOCKED_DOWN) continue
          if (CollisionSolver.distXZ(playerX, playerZ, ped.x, ped.z) < 9.5f && abs(ped.y - playerY) < 2.5f) {
            ped.reactionState = NpcReactionState.HANDS_UP_FLINCH
            ped.panicTimerSec = max(ped.panicTimerSec, 2.0f)
          }
        }
      }
      dropDist >= 2.4f -> {
        activeLandingReaction = LandingReactionType.COMBAT_ROLL
        landingReactionDurationSec = 0.56f
        landingReactionTimerSec = 0.56f
        camLandingDipY = -0.38f
        camImpactShake = 0.14f
        onCombatSfx?.invoke(CombatSfxEvent.LAND_ROLL)
        showBanner("COMBAT ROLL LANDING!")
      }
      dropDist >= 1.15f -> {
        activeLandingReaction = LandingReactionType.SOFT_LAND
        landingReactionDurationSec = 0.19f
        landingReactionTimerSec = 0.19f
        camLandingDipY = 0f
      }
      dropDist >= 0.28f -> {
        activeLandingReaction = LandingReactionType.SOFT_LAND
        landingReactionDurationSec = 0.15f
        landingReactionTimerSec = 0.15f
        camLandingDipY = 0f
      }
    }
  }

  private fun stepOnFoot(dt: Float) {
    playerArmReachNorm = 0f
    val rawMx = input.moveX.coerceIn(-1f, 1f)
    val rawMy = input.moveY.coerceIn(-1f, 1f)
    val rawMag = hypot(rawMx, rawMy).coerceAtMost(1f)
    if (rawMag >= 0.14f) {
      mapAutoSprintTarget = null
      input.autoSprint = false
    }
    val activeMapTarget = mapAutoSprintTarget
    val autoSprintActive = input.autoSprint && !isSitting && !isScoped && activeAttackMove == null
    var mapSteerDirX = 0f
    var mapSteerDirZ = 0f
    var hasMapSteerDir = false
    val mx: Float
    val my: Float
    val mag: Float
    if (activeMapTarget != null && rawMag < 0.14f && !isSitting && !isScoped && activeAttackMove == null) {
      val tdx = activeMapTarget.first - playerX
      val tdz = activeMapTarget.second - playerZ
      val tDist = hypot(tdx, tdz)
      if (tDist <= 2.4f) {
        mapAutoSprintTarget = null
        input.autoSprint = false
        mx = 0f
        my = 0f
        mag = 0f
        showBanner("ARRIVED AT ${currentGridCellLabel()}!")
      } else {
        mapSteerDirX = tdx / tDist
        mapSteerDirZ = tdz / tDist
        hasMapSteerDir = true
        mx = 0f
        my = -1f
        mag = 1f
      }
    } else if (autoSprintActive && rawMag < 0.14f) {
      // One-tap Auto-Sprint runs straight ahead along camera heading without holding the joystick
      mx = 0f
      my = -1f
      mag = 1f
    } else {
      mx = rawMx
      my = rawMy
      mag = rawMag
    }

    // Deep water only applies near ocean level (not while skydiving/on upper balconies)
    val inWater = playerY < 1.0f && CollisionSolver.isInDeepWater(playerX, playerZ)
    if (inWater && !prevPlayerInWaterForAudio) {
      val fallSpeed = max(abs(playerVelY), playerSpeedNorm * 4.2f)
      onWaterSplashAudio?.invoke(fallSpeed, true, playerX, TerrainHeightfield.WATER_SURFACE_Y, playerZ)
    }
    prevPlayerInWaterForAudio = inWater
    isSwimming = inWater

    if (inWater || input.jumpQueued || input.climbQueued || input.punchQueued || input.kickQueued || input.autoSprint || input.sprintHeld || hasMapSteerDir) {
      isSitting = false
      activeEmoteType = EmoteType.NONE
      activeEmoteTimerSec = 0f
      if (inWater) isScoped = false
    }
    if (inWater || input.jumpQueued || input.climbQueued || input.punchQueued || input.kickQueued || input.autoSprint || input.sprintHeld || hasMapSteerDir) {
      isProne = false
    }
    if (input.fireHeld || input.fireQueued) {
      activeEmoteType = EmoteType.NONE
      activeEmoteTimerSec = 0f
    }

    sitProgress =
      if (isSitting) min(1f, sitProgress + 5.5f * dt)
      else max(0f, sitProgress - 6.5f * dt)
    proneProgress =
      if (isProne) min(1f, proneProgress + 6.5f * dt)
      else max(0f, proneProgress - 7.5f * dt)

    if (input.punchQueued) {
      input.punchQueued = false
      if (!inWater) startMeleeMove(isKick = false)
    }
    if (input.kickQueued) {
      input.kickQueued = false
      if (!inWater) startMeleeMove(isKick = true)
    }

    val currentMove = activeAttackMove
    if (currentMove != null) {
      attackTimerSec += dt
      if (attackProgress >= 0.40f && !hasAppliedAttackHit) {
        hasAppliedAttackHit = true
        resolveMeleeStrikeHit(currentMove)
      }
      if (attackTimerSec >= currentMove.durationSec) {
        activeAttackMove = null
        attackTimerSec = 0f
      }
    }

    if (isHoldingGlooWall && (inWater || !canActOnFootCombat() || currentGlooWallCount() <= 0)) {
      isHoldingGlooWall = false
    }
    if (isHoldingFragGrenade && (inWater || !canActOnFootCombat() || playerReserveFragGrenades <= 0)) {
      isHoldingFragGrenade = false
    }

    // Auto-aim body tracking:
    // - Unscoped: strictly within 5.0 m of enemy body
    // - Scoped: keeps locked onto enemy body within scope cone (unless Full Control)
    if (
      !inWater &&
        !isHoldingGlooWall &&
        !isHoldingFragGrenade &&
        !isPlayerKnockedDown &&
        equippedWeapon != WeaponType.FISTS &&
        fireDragUpIntensity < DRAG_HEADSHOT_THRESHOLD
    ) {
      val wantsFire = input.fireQueued || input.fireHeld
      if (isScoped && input.aimPrecisionMode != "Full Control") {
        if (wantsFire) {
          val lockRange = equippedWeapon.range * activeArmoryModifiers.rangeMult
          snapAimToEnemyBody(maxDist = lockRange, minDot = 0.88f, lerpAlpha = 0.50f)
        }
      } else if (!isScoped) {
        val alpha = if (wantsFire) 0.65f else 0.22f
        snapAimToEnemyBody(maxDist = 5.0f, minDot = 0.72f, lerpAlpha = alpha)
      }
    }

    if (isHoldingFragGrenade && !inWater) {
      sniperHoldScoping = false
      if (input.fireQueued) {
        input.fireQueued = false
        input.fireHeld = false
        throwFragGrenade()
      } else {
        input.fireQueued = false
      }
    } else if (isHoldingGlooWall && !inWater) {
      sniperHoldScoping = false
      if (input.fireQueued) {
        input.fireQueued = false
        input.fireHeld = false
        deployPlayerGlooWallAtAim()
      } else {
        input.fireQueued = false
      }
    } else if (equippedWeapon == WeaponType.FISTS) {
      sniperHoldScoping = false
      if (input.fireQueued || input.fireHeld) {
        input.fireQueued = false
        if (!inWater) {
          isSitting = false
          isProne = false
          startMeleeMove(isKick = false)
        }
      }
    } else if (input.holdFireToScopeSniper && equippedWeapon.isMarksman && !inWater) {
      if (input.fireHeld) {
        if (!sniperHoldScoping) {
          sniperHoldScoping = true
          isScoped = true
          isSitting = false
          isProne = false
          input.autoSprint = false
          playerYawRad = normalizeAngleRad(camYawRad + PI.toFloat())
          camPitchRad = camPitchRad.coerceIn(-1.08f, 0.35f)
          if (input.aimPrecisionMode != "Full Control") {
            val lockRange = equippedWeapon.range * activeArmoryModifiers.rangeMult
            snapAimToEnemyBody(maxDist = lockRange, minDot = 0.72f, lerpAlpha = 1f)
          }
        }
        input.fireQueued = false
      } else if (sniperHoldScoping) {
        sniperHoldScoping = false
        input.fireQueued = false
        fireEquippedGun()
        isScoped = false
        if (camPitchRad >= -0.02f) {
          camPitchRad = CAM_THIRD_PERSON_DEFAULT_PITCH_RAD
        }
      } else if (input.fireQueued) {
        input.fireQueued = false
        fireEquippedGun()
      }
    } else if (input.fireQueued || (input.fireHeld && equippedWeapon != WeaponType.FISTS)) {
      input.fireQueued = false
      sniperHoldScoping = false
      if (!inWater) fireEquippedGun()
    } else {
      sniperHoldScoping = false
    }

    // Update nearby parkour prompt & check climb trigger
    val parkourCand = if (!inWater) scanParkourCandidate(preferWideArc = false) else null
    nearbyParkourCandidate = parkourCand
    nearbyParkourLabel = parkourCand?.label

    if (input.climbQueued) {
      input.climbQueued = false
      if (!inWater && parkourCand != null) {
        startParkour(parkourCand)
        return
      }
    }

    if (isPlayerKnockedDown) {
      isHoldingGlooWall = false
      isHoldingFragGrenade = false
      grenadeThrowAnimTimerSec = 0f
      isSitting = false
      isProne = false
      sitProgress = 0f
      proneProgress = 0f
      isScoped = false
      input.autoSprint = false
      input.sprintHeld = false
      input.jumpQueued = false
      input.climbQueued = false
      input.punchQueued = false
      input.kickQueued = false
      input.fireHeld = false
      input.fireQueued = false
      playerFallProgress = min(0.85f, playerFallProgress + dt * 4.5f)
    }

    val isRolling = activeLandingReaction == LandingReactionType.COMBAT_ROLL && landingReactionTimerSec > 0.08f
    val isStaggered = activeLandingReaction == LandingReactionType.HARD_STAGGER && landingReactionTimerSec > 0.30f
    val isCrawlingProne = isProne || proneProgress > 0.3f
    val sprinting = !isPlayerKnockedDown && (input.sprintHeld || input.autoSprint || hasMapSteerDir) && mag > 0.2f && !isSitting && !isCrawlingProne && !isScoped && activeAttackMove == null && !isStaggered
    val targetSpeed =
      when {
        isPlayerKnockedDown -> 1.45f
        isSitting || sitProgress > 0.4f -> 3.4f
        isCrawlingProne -> 1.65f
        isStaggered -> 1.1f
        inWater -> if (sprinting) 5.2f else 3.4f
        isScoped -> 2.8f
        sprinting -> currentBaseSprintSpeedMps()
        else -> currentWalkSpeedMps()
      }
    val speed = mag * targetSpeed

    dynamicVehicleColliders.clear()
    for (v in vehicles) {
      if (playerY > v.y + 0.85f) continue // Standing on vehicle hood/roof or higher floors shouldn't be pushed out horizontally
      val fx = sin(v.yawRad) * 1.1f
      val fz = cos(v.yawRad) * 1.1f
      dynamicVehicleColliders += CircleCollider(v.x + fx, v.z + fz, 1.15f, v.displayName)
      dynamicVehicleColliders += CircleCollider(v.x - fx, v.z - fz, 1.15f, v.displayName)
    }
    for (v in policeCars) {
      if (playerY > v.y + 0.85f) continue
      val fx = sin(v.yawRad) * 1.1f
      val fz = cos(v.yawRad) * 1.1f
      dynamicVehicleColliders += CircleCollider(v.x + fx, v.z + fz, 1.15f, v.displayName)
      dynamicVehicleColliders += CircleCollider(v.x - fx, v.z - fz, 1.15f, v.displayName)
    }
    for (p in pedestrians) {
      if (p.reactionState != NpcReactionState.KNOCKED_DOWN && abs(p.y - playerY) < 1.5f) {
        dynamicVehicleColliders += CircleCollider(p.x, p.z, 0.35f, "Pedestrian")
      }
    }
    for (p in policeOfficers) {
      if (p.reactionState != NpcReactionState.KNOCKED_DOWN && abs(p.y - playerY) < 1.5f) {
        dynamicVehicleColliders += CircleCollider(p.x, p.z, 0.35f, "Pedestrian")
      }
    }
    allObstacleCirclesScratch.clear()
    allObstacleCirclesScratch.addAll(world.circleColliders)
    allObstacleCirclesScratch.addAll(dynamicVehicleColliders)
    val allObstacleCircles = allObstacleCirclesScratch

    val startPlayerX = playerX
    val startPlayerZ = playerZ
    var candX = playerX
    var candZ = playerZ

    val targetSpeedNorm =
      when {
        mag <= 0.08f -> 0f
        isCrawlingProne -> 0.28f * mag
        isSitting -> 0.48f * mag
        sprinting -> 1f
        else -> 0.58f * mag
      }
    val preBlendSpeedNorm =
      (playerSpeedNorm + (targetSpeedNorm - playerSpeedNorm) * (1f - exp(-(if (targetSpeedNorm >= playerSpeedNorm) 14f else 10f) * dt)))
        .let { if (targetSpeedNorm == 0f && it < 0.015f) 0f else it }

    if (mag > 0.08f) {
      val dirX: Float
      val dirZ: Float
      if (hasMapSteerDir) {
        dirX = mapSteerDirX
        dirZ = mapSteerDirZ
      } else {
        val fwdX = -sin(camYawRad)
        val fwdZ = -cos(camYawRad)
        val rightX = cos(camYawRad)
        val rightZ = -sin(camYawRad)

        val wishX = rightX * mx + fwdX * (-my)
        val wishZ = rightZ * mx + fwdZ * (-my)
        val wishLen = hypot(wishX, wishZ).coerceAtLeast(1e-5f)
        dirX = wishX / wishLen
        dirZ = wishZ / wishLen
      }

      val firingStrafeLock = equippedWeapon != WeaponType.FISTS && input.fireHeld && !sprinting && !isRolling
      if (!isScoped && !firingStrafeLock) {
        val targetYaw = angleBetweenXZ(dirX, dirZ)
        val yawDelta = normalizeAngleRad(targetYaw - playerYawRad)
        val yawRate = if (sprinting) 18.0f else 15.5f
        val yawAlpha = 1f - exp(-yawRate * dt)
        playerYawRad = lerpAngleRad(playerYawRad, targetYaw, yawAlpha)
        val turnSpeedFactor = max(preBlendSpeedNorm, mag * 0.55f).coerceIn(0f, 1f)
        val deadzonedYawDelta =
          when {
            yawDelta > 0.08f -> yawDelta - 0.08f
            yawDelta < -0.08f -> yawDelta + 0.08f
            else -> 0f
          }
        val targetBank =
          if (isGrounded) (deadzonedYawDelta / 0.85f).coerceIn(-1f, 1f) * turnSpeedFactor
          else 0f
        turnBankNorm += (targetBank - turnBankNorm) * (1f - exp(-10f * dt))
        if (abs(turnBankNorm) < 0.015f && deadzonedYawDelta == 0f) turnBankNorm = 0f
        if (hasMapSteerDir && userLookCooldown <= 0f) {
          val camAlpha = 1f - exp(-3.5f * dt)
          camYawRad = lerpAngleRad(camYawRad, normalizeAngleRad(targetYaw + PI.toFloat()), camAlpha)
        }
      } else {
        if (firingStrafeLock) {
          val aimYaw = normalizeAngleRad(camYawRad + PI.toFloat())
          playerYawRad = lerpAngleRad(playerYawRad, aimYaw, (1f - exp(-18f * dt)).coerceIn(0f, 1f))
        }
        turnBankNorm += (0f - turnBankNorm) * (1f - exp(-10f * dt))
      }

      val speedRatio = (preBlendSpeedNorm / targetSpeedNorm.coerceAtLeast(0.05f)).coerceIn(0f, 1f)
      val rampScale =
        if (isCrawlingProne || isStaggered || isScoped) 1f
        else (0.45f + 0.55f * speedRatio)
      candX += dirX * speed * rampScale * dt
      candZ += dirZ * speed * rampScale * dt
    } else {
      if ((isHoldingGlooWall || isHoldingFragGrenade) && !isSitting && !isPlayerKnockedDown) {
        val aimYaw = normalizeAngleRad(camYawRad + PI.toFloat())
        playerYawRad = lerpAngleRad(playerYawRad, aimYaw, (dt * 14f).coerceAtMost(1f))
      }
      turnBankNorm += (0f - turnBankNorm) * (1f - exp(-10f * dt))
      if (abs(turnBankNorm) < 0.01f) turnBankNorm = 0f
    }

    if (isRolling) {
      candX += sin(playerYawRad) * 3.8f * dt
      candZ += cos(playerYawRad) * 3.8f * dt
    }

    val intendedMoveDist = hypot(candX - startPlayerX, candZ - startPlayerZ)

    // Apply swept horizontal wall-sliding BEFORE jump check & ground height sampling
    val (slidX, slidZ, _) =
      CollisionSolver.moveAndSlideXZ(
        startPlayerX,
        startPlayerZ,
        candX,
        candZ,
        0.44f,
        activeAabbColliders,
        allObstacleCircles,
        orientedBoxes = world.orientedBoxColliders,
        entityMinY = playerY,
        entityMaxY = playerY + 1.78f,
      )
    val glooSlid = resolveEntityVsGlooWalls(slidX, slidZ, 0.44f, playerY)
    playerX = glooSlid.first
    playerZ = glooSlid.second

    val stepMoved = hypot(playerX - startPlayerX, playerZ - startPlayerZ)
    val obstructionFactor =
      if (inWater || isRolling || !isGrounded || intendedMoveDist <= 1e-4f) 1f
      else (stepMoved / intendedMoveDist).coerceIn(0f, 1f)
    val effectiveTargetSpeedNorm =
      if (isRolling) max(targetSpeedNorm, 0.55f)
      else targetSpeedNorm * obstructionFactor
    val speedBlendRate =
      when {
        obstructionFactor < 0.15f && mag > 0.08f -> 18f
        effectiveTargetSpeedNorm >= playerSpeedNorm -> 14f
        else -> 11f
      }
    playerSpeedNorm += (effectiveTargetSpeedNorm - playerSpeedNorm) * (1f - exp(-speedBlendRate * dt))
    if (effectiveTargetSpeedNorm <= 0.01f && playerSpeedNorm < 0.015f) {
      playerSpeedNorm = 0f
    }

    if (inWater && mag > 0.08f) {
      playerWalkCycle += dt * (4.2f + playerSpeedNorm * 3.8f)
      lastFootstepStrikeIndex = Int.MIN_VALUE
    } else if (isGrounded && !isRolling && stepMoved > 0.0005f) {
      val sprintBlend =
        if (sprinting) ((playerSpeedNorm - 0.58f) / 0.42f).coerceIn(0f, 1f)
        else 0f
      val strideCycleMeters =
        when {
          isCrawlingProne -> 0.95f
          isSitting -> 1.15f
          isScoped -> 1.44f
          // At 4.2 m/s sprint speed, 2.20m per full L+R cycle = fluid ~1.91 cycles/s athletic Free Fire cadence
          else -> 1.45f + sprintBlend * 0.75f
        }
      playerWalkCycle += (stepMoved / strideCycleMeters) * (2f * PI.toFloat())
      // Match GlbGpuModel leg stance contact phase (heel strike at ~0.82*PI for L, ~1.82*PI for R)
      val strikeIndex = kotlin.math.floor((playerWalkCycle - 0.82f * PI.toFloat()) / PI.toFloat()).toInt()
      if (lastFootstepStrikeIndex == Int.MIN_VALUE) {
        lastFootstepStrikeIndex = strikeIndex
      } else if (strikeIndex > lastFootstepStrikeIndex) {
        lastFootstepStrikeIndex = strikeIndex
        if (isPlaying && activeVehicle == null && activeParkour == null && dropPhase == DropPhase.GROUND) {
          val isLeftFoot = (strikeIndex and 1) == 0
          onPlayerFootstepAudio?.invoke(
            playerX,
            playerY,
            playerZ,
            isLeftFoot,
            playerSpeedNorm,
            sprinting,
            isSitting,
            isCrawlingProne,
          )
        }
      }
    } else if (!isGrounded || isRolling || inWater || playerSpeedNorm < 0.05f) {
      lastFootstepStrikeIndex = Int.MIN_VALUE
    }

    if (stepMoved > 0.001f) {
      distanceRunAccum += stepMoved
      distanceRunMeters = distanceRunAccum.toInt()
      val lastTrail = playerTrailHistory.lastOrNull()
      if (lastTrail == null || hypot(playerX - lastTrail.first, playerZ - lastTrail.second) >= 3.5f) {
        if (playerTrailHistory.size >= 180) {
          playerTrailHistory.removeAt(0)
        }
        playerTrailHistory += Pair(playerX, playerZ)
      }
    }

    if (input.jumpQueued) {
      input.jumpQueued = false
      val jumpParkour =
        if (!inWater && (mag > 0.14f || !isGrounded)) {
          parkourCand?.takeIf {
            it.type == ParkourActionType.VAULT_OVER ||
              it.targetY - playerY in 0.45f..2.98f
          }
        } else null

      if (jumpParkour != null) {
        startParkour(jumpParkour)
        return
      } else if (isGrounded && !inWater && !isStaggered) {
        playerVelY = 3.45f
        isGrounded = false
        airPeakY = playerY
        airStartY = playerY
        activeLandingReaction = null
        landingReactionTimerSec = 0f
        jumpLegLeadSign = if (sin(playerWalkCycle) >= 0f) -1f else 1f
        jumpAnimNorm = 0.36f
        jumpVelYNorm = 1f
        if (mag > 0.14f) {
          airborneLaunchVx = sin(playerYawRad) * 1.20f
          airborneLaunchVz = cos(playerYawRad) * 1.20f
        }
      }
    }

    // Mid-air automatic ledge grab ("hath se pakad ker chadna") when jumping forward toward an elevated edge
    if (!isGrounded && !inWater && mag > 0.22f && playerVelY > -4.5f && parkourCand != null) {
      val climbingHigher = parkourCand.type == ParkourActionType.CLIMB_LEDGE &&
        parkourCand.targetY > airStartY + 0.65f &&
        (parkourCand.targetY - playerY) in 0.35f..2.70f
      val catchingBarrier = parkourCand.type == ParkourActionType.VAULT_OVER && !parkourCand.dropOffAfterVault
      if (climbingHigher || catchingBarrier) {
        startParkour(parkourCand)
        return
      }
    }

    if (inWater) {
      val swimY = (TerrainHeightfield.WATER_SURFACE_Y - 0.36f) + sin(worldTimeSec * 2.4f) * 0.04f
      playerY += (swimY - playerY) * (dt * 8f).coerceAtMost(1f)
      playerVelY = 0f
      isGrounded = true
      airborneFallNorm = 0f
      jumpAnimNorm = 0f
      jumpVelYNorm = 0f
      airPeakY = playerY
      airborneLaunchVx = 0f
      airborneLaunchVz = 0f
    } else {
      val prevGrounded = isGrounded
      if (!prevGrounded && (abs(airborneLaunchVx) > 0.05f || abs(airborneLaunchVz) > 0.05f)) {
        val airCandX = playerX + airborneLaunchVx * dt
        val airCandZ = playerZ + airborneLaunchVz * dt
        val (airX, airZ, airHit) =
          CollisionSolver.moveAndSlideXZ(
            playerX,
            playerZ,
            airCandX,
            airCandZ,
            0.44f,
            activeAabbColliders,
            allObstacleCircles,
            orientedBoxes = world.orientedBoxColliders,
            entityMinY = playerY,
            entityMaxY = playerY + 1.98f,
          )
        val glooAir = resolveEntityVsGlooWalls(airX, airZ, 0.44f, playerY)
        playerX = glooAir.first
        playerZ = glooAir.second
        if (airHit) {
          airborneLaunchVx *= 0.35f
          airborneLaunchVz *= 0.35f
        }
        val damp = max(0f, 1f - dt * 1.4f)
        airborneLaunchVx *= damp
        airborneLaunchVz *= damp
      }

      val floorHeight = computeGroundHeight(playerX, playerZ, playerY)
      val stepDelta = floorHeight - playerY
      if (prevGrounded && playerVelY <= 0f && abs(stepDelta) <= 0.36f) {
        // Keep character planted smoothly onto ascending/descending 0.2 m stairs and slight floor transitions
        if (abs(stepDelta) > 0.004f) {
          val stepAlpha = (1f - exp(-26f * dt)).coerceIn(0f, 1f)
          playerY += stepDelta * stepAlpha
        } else {
          playerY = floorHeight
        }
        playerVelY = 0f
        isGrounded = true
        airPeakY = playerY
        airborneFallNorm = 0f
        jumpAnimNorm = 0f
        jumpVelYNorm = 0f
      } else if (prevGrounded && playerVelY <= 0f && playerY - floorHeight in 0.36f..0.48f) {
        // Keep character planted smoothly onto descending stairs and slight floor transitions
        playerY = floorHeight
        playerVelY = 0f
        isGrounded = true
        airPeakY = playerY
        airborneFallNorm = 0f
        jumpAnimNorm = 0f
        jumpVelYNorm = 0f
      } else {
        if (prevGrounded && playerY - floorHeight > 0.48f) {
          // Stepped off a roof / cliff / balcony! Begin airborne fall tracking
          isGrounded = false
          airPeakY = playerY
          airStartY = playerY
        }
        val prevPlayerY = playerY
        playerVelY -= 16.5f * dt
        playerY += playerVelY * dt
        // Overhead ceiling collision under flat factory upper floors so jumping NEVER clips upstairs (stairs only!)
        if (playerVelY > 0f) {
          for (surface in world.walkableFloors) {
            if (surface.rampAxis != RampAxis.NONE || !isFactoryTag(surface.tag)) continue
            if (playerX in surface.minX..surface.maxX && playerZ in surface.minZ..surface.maxZ) {
              val ceilingY = surface.baseElevationY
              if (ceilingY > prevPlayerY + 1.15f) {
                val maxFeetY = (ceilingY - 1.65f).coerceAtLeast(floorHeight)
                if (playerY > maxFeetY) {
                  playerY = maxFeetY
                  playerVelY = 0f
                }
              }
            }
          }
        }
        airPeakY = max(airPeakY, playerY)

        if (playerY <= floorHeight) {
          val dropDist = airPeakY - floorHeight
          playerY = floorHeight
          playerVelY = 0f
          isGrounded = true
          applyLandingImpact(dropDist, floorHeight)
        } else {
          val heightAboveFloor = playerY - floorHeight
          airborneFallNorm =
            if (playerVelY < -3.0f && heightAboveFloor > 1.25f) {
              ((heightAboveFloor - 1.25f) / 2.6f).coerceIn(0f, 1f)
            } else {
              0f
            }
          val targetJumpNorm = (1f - airborneFallNorm).coerceIn(0f, 1f)
          val jumpRate = if (targetJumpNorm > jumpAnimNorm) 28f else 16f
          jumpAnimNorm += (targetJumpNorm - jumpAnimNorm) * (1f - exp(-jumpRate * dt))
          jumpVelYNorm = (playerVelY / 3.95f).coerceIn(-1f, 1f)
        }
      }
    }

    val (rx, rz, _) =
      CollisionSolver.resolveAll(
        playerX,
        playerZ,
        0.44f,
        activeAabbColliders,
        allObstacleCircles,
        entityMinY = playerY,
        entityMaxY = playerY + 1.98f,
        orientedBoxes = world.orientedBoxColliders,
        iterations = 3,
      )
    val glooResolved = resolveEntityVsGlooWalls(rx, rz, 0.44f, playerY)
    val clamped = CollisionSolver.clampSwimmerToWorld(glooResolved.first, glooResolved.second)
    playerX = clamped.first
    playerZ = clamped.second

    var closestCar: VehicleRuntimeState? = null
    var closestCarDist = 5.4f
    for (v in vehicles + policeCars) {
      val d = CollisionSolver.distXZ(playerX, playerZ, v.x, v.z)
      if (d < closestCarDist) {
        closestCarDist = d
        closestCar = v
      }
    }
    nearbyVehicle = closestCar

    var closestBoat: BoatRuntimeState? = null
    var closestBoatDist = 6.5f
    for (b in boats) {
      val d = CollisionSolver.distXZ(playerX, playerZ, b.x, b.z)
      if (d < closestBoatDist) {
        closestBoatDist = d
        closestBoat = b
      }
    }
    nearbyBoat = closestBoat
  }

  private fun stepDrivingCar(car: VehicleRuntimeState, dt: Float) {
    nearbyVehicle = null
    nearbyBoat = null
    isSwimming = false
    isSitting = false
    isProne = false
    isScoped = false
    sitProgress = 0f
    proneProgress = 0f

    val throttle = if (input.gasHeld) 1f else 0f
    val brakeInput = if (input.brakeHeld) 1f else 0f
    val handbrake = input.handbrakeHeld
    val wantBoost = input.boostHeld && car.nitroFuel > 0.5f && (throttle > 0f || car.forwardSpeed > 2.5f)
    car.isBoosting = wantBoost
    if (wantBoost) {
      car.nitroFuel = max(0f, car.nitroFuel - 26f * dt)
    } else {
      car.nitroFuel = min(100f, car.nitroFuel + 9.5f * dt)
    }
    if (car.hornTimerSec > 0f) {
      car.hornTimerSec = max(0f, car.hornTimerSec - dt)
    }

    val steerTarget =
      when {
        input.steerLeft && !input.steerRight -> 0.58f
        input.steerRight && !input.steerLeft -> -0.58f
        else -> 0f
      }
    val steerRate = if (steerTarget == 0f) 13.5f else 9.5f
    car.steerAngle += (steerTarget - car.steerAngle) * (dt * steerRate).coerceAtMost(1f)

    val boostAccelMult = if (wantBoost) 1.55f else 1f
    val boostTopMult = if (wantBoost) 1.38f else 1f
    val effectiveMaxForward = car.maxSpeed * boostTopMult

    var longAccel = 0f
    if (throttle > 0f) {
      // PUBG launch punch at low speed tapering smoothly toward top speed
      val lowEndTorque = 1f + (1f - (abs(car.forwardSpeed) / effectiveMaxForward).coerceIn(0f, 1f)) * 0.28f
      longAccel += car.accel * throttle * lowEndTorque * boostAccelMult
    } else if (wantBoost && car.forwardSpeed > 1f) {
      longAccel += car.accel * 1.15f
    }
    if (brakeInput > 0f) {
      longAccel -= if (car.forwardSpeed > 1.2f) 29f * brakeInput else 11.5f * brakeInput
    }
    if (handbrake) longAccel -= car.forwardSpeed * 2.1f

    val dragCoeff = if (wantBoost) 0.30f else 0.44f
    val drag = car.forwardSpeed * dragCoeff + car.forwardSpeed * abs(car.forwardSpeed) * 0.013f
    car.forwardSpeed += (longAccel - drag) * dt
    car.forwardSpeed = car.forwardSpeed.coerceIn(-8.5f, effectiveMaxForward)
    if (abs(car.forwardSpeed) < 0.12f && throttle == 0f && brakeInput == 0f && !wantBoost) {
      car.forwardSpeed = 0f
    }

    val speedAbs = abs(car.forwardSpeed)
    val steerEffectiveness = (speedAbs / 5.0f).coerceIn(0f, 1f)
    val highSpeedSteerClamp = (1f - (speedAbs / (effectiveMaxForward * 1.45f)).coerceIn(0f, 0.32f))
    val dirSign = if (car.forwardSpeed >= -0.2f) 1f else -1f
    val yawRate =
      car.steerAngle * 2.65f * steerEffectiveness * highSpeedSteerClamp * dirSign * (if (handbrake) 1.42f else 1f)
    car.yawRad = normalizeAngleRad(car.yawRad + yawRate * dt)

    val targetLat =
      if (handbrake && speedAbs > 6f) -car.steerAngle * car.forwardSpeed * 0.48f
      else -car.steerAngle * car.forwardSpeed * 0.10f
    val grip = if (handbrake) 3.0f else 9.8f
    car.lateralSpeed += (targetLat - car.lateralSpeed) * (dt * grip).coerceAtMost(1f)

    car.isBraking = brakeInput > 0f || handbrake
    car.isDrifting = (handbrake && speedAbs > 6.5f) || abs(car.lateralSpeed) > 2.6f

    val fwdX = sin(car.yawRad)
    val fwdZ = cos(car.yawRad)
    val rightX = cos(car.yawRad)
    val rightZ = -sin(car.yawRad)

    car.x += (fwdX * car.forwardSpeed + rightX * car.lateralSpeed) * dt
    car.z += (fwdZ * car.forwardSpeed + rightZ * car.lateralSpeed) * dt

    val hardAccelNow = (wantBoost || throttle > 0.72f) && abs(car.forwardSpeed) < car.maxSpeed * 0.72f
    if (hardAccelNow && !prevAccelHeldForRev) {
      onEngineRevAudio?.invoke(true, car.x, car.y, car.z, false)
    }
    prevAccelHeldForRev = hardAccelNow

    val targetTerrainY = computeGroundHeight(car.x, car.z, car.y + 0.55f)
    car.y += (targetTerrainY - car.y) * (dt * 14f).coerceAtMost(1f)
    val carInWaterNow = CollisionSolver.isInDeepWater(car.x, car.z) && car.y <= TerrainHeightfield.WATER_SURFACE_Y + 0.65f
    if (carInWaterNow && prevVehicleInWaterId != car.id) {
      prevVehicleInWaterId = car.id
      onWaterSplashAudio?.invoke(max(abs(car.forwardSpeed) * 0.65f, 4f), true, car.x, TerrainHeightfield.WATER_SURFACE_Y, car.z)
    } else if (!carInWaterNow && prevVehicleInWaterId == car.id) {
      prevVehicleInWaterId = null
    }
    val (slopePitch, slopeRoll) = TerrainHeightfield.computeSlopeAngles(car.x, car.z, car.yawRad)
    val boostSquat = if (wantBoost) -0.028f else 0f
    val targetPitch = (slopePitch - longAccel * 0.0032f + boostSquat).coerceIn(-0.46f, 0.46f)
    val targetRoll = (slopeRoll + yawRate * (speedAbs / 22f) * 0.068f).coerceIn(-0.36f, 0.36f)
    car.pitchRad += (targetPitch - car.pitchRad) * (dt * 9.5f).coerceAtMost(1f)
    car.rollRad += (targetRoll - car.rollRad) * (dt * 9.5f).coerceAtMost(1f)
    car.wheelSpinRad += (car.forwardSpeed / 0.36f) * dt

    // PUBG-style vehicle ramming against enemy bots at speed
    if (speedAbs > 7.5f) {
      val impactDmg = (speedAbs * 4.8f).coerceIn(28f, 120f)
      val bumperX = car.x + fwdX * 1.1f
      val bumperZ = car.z + fwdZ * 1.1f
      for (ped in pedestrians) {
        if (ped.isFriend || ped.reactionState == NpcReactionState.KNOCKED_DOWN) continue
        if (ped.hitReactTimerSec > 0.15f) continue
        val dx = ped.x - bumperX
        val dz = ped.z - bumperZ
        val d = hypot(dx, dz)
        if (d < 1.85f) {
          val nLen = d.coerceAtLeast(0.01f)
          val pushX = if (d > 0.05f) dx / nLen else fwdX
          val pushZ = if (d > 0.05f) dz / nLen else fwdZ
          ped.x = bumperX + pushX * 2.1f
          ped.z = bumperZ + pushZ * 2.1f
          applyDamageToPedestrian(
            ped = ped,
            damage = impactDmg,
            knockbackSpeed = (speedAbs * 0.85f).coerceIn(6f, 16f),
            dirX = pushX,
            dirZ = pushZ,
            hitZone = HitZone.TORSO,
            fromGunfire = false,
            fromPlayer = true,
          )
          car.forwardSpeed *= 0.86f
          car.health = max(15f, car.health - 2.5f)
          onCombatSfx?.invoke(CombatSfxEvent.HIT)
          camImpactShake = max(camImpactShake, 0.25f)
        }
      }
    }

    dynamicVehicleColliders.clear()
    for (other in vehicles) {
      if (other.id != car.id) {
        dynamicVehicleColliders += CircleCollider(other.x, other.z, 1.55f, other.displayName)
      }
    }
    for (other in policeCars) {
      if (other.id != car.id) {
        dynamicVehicleColliders += CircleCollider(other.x, other.z, 1.55f, other.displayName)
      }
    }

    allObstacleCirclesScratch.clear()
    allObstacleCirclesScratch.addAll(world.circleColliders)
    allObstacleCirclesScratch.addAll(dynamicVehicleColliders)
    val allCircles = allObstacleCirclesScratch
    val frontOffset = 1.25f
    val rearOffset = -1.25f
    var hitAny = false

    val (fx, fz, hitF) =
      CollisionSolver.resolveAll(
        car.x + fwdX * frontOffset,
        car.z + fwdZ * frontOffset,
        1.05f,
        activeAabbColliders,
        allCircles,
        orientedBoxes = world.orientedBoxColliders,
      )
    if (hitF) {
      car.x = fx - fwdX * frontOffset
      car.z = fz - fwdZ * frontOffset
      hitAny = true
    }

    val (rx, rz, hitR) =
      CollisionSolver.resolveAll(
        car.x + fwdX * rearOffset,
        car.z + fwdZ * rearOffset,
        1.05f,
        activeAabbColliders,
        allCircles,
        orientedBoxes = world.orientedBoxColliders,
      )
    if (hitR) {
      car.x = rx - fwdX * rearOffset
      car.z = rz - fwdZ * rearOffset
      hitAny = true
    }

    if (hitAny) {
      if (speedAbs > 8f) {
        car.health = max(10f, car.health - (speedAbs - 6f) * 0.45f)
        camImpactShake = max(camImpactShake, 0.22f)
      }
      car.forwardSpeed *= 0.55f
      car.lateralSpeed *= 0.4f
    }

    val glooResolved = resolveEntityVsGlooWalls(car.x, car.z, 1.35f, 0.25f)
    car.x = glooResolved.first
    car.z = glooResolved.second
    val clamped = CollisionSolver.clampCarToIsland(car.x, car.z, margin = 2.0f)
    if (clamped.first != car.x || clamped.second != car.z) {
      car.x = clamped.first
      car.z = clamped.second
      car.forwardSpeed *= 0.6f
    }
    car.y = computeGroundHeight(car.x, car.z, car.y + 0.55f)

    playerX = car.x
    playerY = car.y + 0.25f
    playerZ = car.z
    playerYawRad = car.yawRad
  }

  private fun stepDrivingBoat(boat: BoatRuntimeState, dt: Float) {
    nearbyVehicle = null
    nearbyBoat = null
    isSwimming = false
    isSitting = false
    isScoped = false
    sitProgress = 0f

    val throttle = if (input.gasHeld) 1f else 0f
    val revInput = if (input.brakeHeld) 1f else 0f
    val boostTurn = input.handbrakeHeld

    val steerTarget =
      when {
        input.steerLeft && !input.steerRight -> 0.65f
        input.steerRight && !input.steerLeft -> -0.65f
        else -> 0f
      }
    boat.steerAngle += (steerTarget - boat.steerAngle) * (dt * 7f).coerceAtMost(1f)

    var thrust = 0f
    if (throttle > 0f) thrust += 16.5f * throttle
    if (revInput > 0f) thrust -= if (boat.forwardSpeed > 1f) 18f * revInput else 8.5f * revInput

    val waterDrag = boat.forwardSpeed * 0.52f + boat.forwardSpeed * abs(boat.forwardSpeed) * 0.015f
    boat.forwardSpeed += (thrust - waterDrag) * dt
    boat.forwardSpeed = boat.forwardSpeed.coerceIn(-9f, boat.maxSpeed)
    if (abs(boat.forwardSpeed) < 0.1f && throttle == 0f && revInput == 0f) boat.forwardSpeed = 0f

    val speedAbs = abs(boat.forwardSpeed)
    val steerFactor = (0.35f + speedAbs / 8f).coerceIn(0.35f, 1.15f)
    val dirSign = if (boat.forwardSpeed >= -0.2f) 1f else -1f
    val yawRate = boat.steerAngle * 1.95f * steerFactor * dirSign * (if (boostTurn) 1.35f else 1f)
    boat.yawRad = normalizeAngleRad(boat.yawRad + yawRate * dt)

    val targetLat = -boat.steerAngle * boat.forwardSpeed * 0.22f
    boat.lateralSpeed += (targetLat - boat.lateralSpeed) * (dt * 4.5f).coerceAtMost(1f)

    val fwdX = sin(boat.yawRad)
    val fwdZ = cos(boat.yawRad)
    val rightX = cos(boat.yawRad)
    val rightZ = -sin(boat.yawRad)

    boat.x += (fwdX * boat.forwardSpeed + rightX * boat.lateralSpeed) * dt
    boat.z += (fwdZ * boat.forwardSpeed + rightZ * boat.lateralSpeed) * dt

    val speedRatio = (speedAbs / boat.maxSpeed).coerceIn(0f, 1f)
    val targetPitch = (-speedRatio * 0.09f) + (if (revInput > 0f) 0.04f else 0f)
    val targetRoll = (yawRate * (0.04f + speedRatio * 0.12f)).coerceIn(-0.22f, 0.22f)
    boat.pitchRad += (targetPitch - boat.pitchRad) * (dt * 6f).coerceAtMost(1f)
    boat.rollRad += (targetRoll - boat.rollRad) * (dt * 6f).coerceAtMost(1f)
    boat.bobY = sin(worldTimeSec * 2.8f + boat.x * 0.12f) * (0.08f + speedRatio * 0.05f)
    boat.wakeIntensity = speedRatio

    val (bx, bz, hitWaterEdge) = CollisionSolver.resolveBoatWaterBounds(boat.x, boat.z)
    boat.x = bx
    boat.z = bz
    if (hitWaterEdge) boat.forwardSpeed *= 0.45f

    for (other in boats) {
      if (other.id == boat.id) continue
      CollisionSolver.resolveCircleVsCircle(boat.x, boat.z, 2.2f, other.x, other.z, 2.2f)?.let {
        boat.x += it.first
        boat.z += it.second
        boat.forwardSpeed *= 0.6f
      }
    }

    playerX = boat.x
    playerY = boat.bobY
    playerZ = boat.z
    playerYawRad = boat.yawRad
  }

  fun computeGroundHeight(x: Float, z: Float, curY: Float = 0f): Float {
    val roadBaseHeight =
      when {
        x in 22.8f..32.2f && z in -3.5f..6.2f -> 0.12f
        CollisionSolver.isOnPierOrDock(x, z) -> 0.24f
        CollisionSolver.isOnBridge(x, z) -> 0.12f
        // Highland Drive & North Parkway Connectors
        abs(z + 96f) < 5.2f && x in -266f..266f -> 0.08f
        x in 236f..296f && z in -22f..14f -> 0.08f
        (abs(z - 16f) < 5f || abs(z + 24f) < 5f) &&
          (abs(x) < 47f || x in 101f..299f || x in -276f..-101f) -> 0.04f
        (abs(x + 42f) < 5f || abs(x - 42f) < 5f || abs(x - 106f) < 5f || abs(x - 148f) < 5f || abs(x - 190f) < 5f ||
          abs(x - 233f) < 5f || abs(x - 299f) < 5f || abs(x + 104f) < 5f || abs(x + 194f) < 5f ||
          abs(x + 233f) < 5f || abs(x + 273f) < 5f) &&
          z in -29f..21f -> 0.04f
        abs(x + 148f) < 5.3f && z in -62f..50f -> 0.05f
        (abs(x) < 5f || abs(x - 148f) < 5f) && z in -96f..-20f -> 0.05f
        abs(x) < 4.6f && z in -21f..13f -> 0.04f
        else -> 0f
      }
    var bestHeight = max(roadBaseHeight, TerrainHeightfield.elevationAt(x, z).coerceAtLeast(0f))

    // Check multi-story floors, ramps, staircases, rooftops, crates, and 2nd-floor balconies below/at entity reach
    for (surface in world.walkableFloors) {
      if (x in surface.minX..surface.maxX && z in surface.minZ..surface.maxZ) {
        val elev = surface.elevationAt(x, z)
        // Flat upper factory floors require already reaching stair-top height (never snap up from jumping below)
        val stepAllowance =
          if (surface.rampAxis == RampAxis.NONE && elev > 1.2f && isFactoryTag(surface.tag)) 0.32f else 0.72f
        if (elev <= curY + stepAllowance && elev > bestHeight) {
          bestHeight = elev
        }
      }
    }

    // Downward raycast against streamed modular house colliders (includes 0.28 m stair treads, step-up 0.35 m)
    ModularHouseSystem.downwardRaycastGroundY(
      activeModularHouses,
      x,
      z,
      curY,
      ModularHouseSystem.CHARACTER_STEP_UP,
    )?.let { mhElev ->
      if (mhElev > bestHeight) bestHeight = mhElev
    }

    // Check climbable solid obstacle tops (tables, sofas, wide walls, piers, water tanks)
    for (box in activeAabbColliders) {
      if (box.tag.startsWith(ModularHouseSystem.HOUSE_COLLIDER_TAG_PREFIX)) continue
      if ((box.maxX - box.minX) < 0.65f || (box.maxZ - box.minZ) < 0.65f) continue
      if (x in box.minX..box.maxX && z in box.minZ..box.maxZ) {
        if (box.maxY <= curY + 0.45f && box.maxY > bestHeight) {
          bestHeight = box.maxY
        }
      }
    }

    // Check parked/slow vehicle hoods and roofs
    if (curY >= 0.45f) {
      for (car in vehicles) {
        if (abs(car.forwardSpeed) > 1.8f) continue
        val dx = x - car.x
        val dz = z - car.z
        val c = cos(car.yawRad)
        val s = sin(car.yawRad)
        val lx = dx * c - dz * s
        val lz = dx * s + dz * c
        if (abs(lx) <= 0.96f && abs(lz) <= 2.12f) {
          val carElev = car.y + (if (abs(lz) <= 0.85f) 1.42f else 0.96f)
          if (carElev <= curY + 0.48f && carElev > bestHeight) {
            bestHeight = carElev
          }
        }
      }
    }
    return bestHeight
  }

  private fun isFactoryTag(tag: String): Boolean =
    tag.contains("Factory", ignoreCase = true) ||
      tag.contains("Sewing", ignoreCase = true) ||
      tag.contains("Abandoned", ignoreCase = true)

  private fun updateHouseDetection() {
    if (dropPhase != DropPhase.GROUND || activeVehicle != null || activeBoat != null || activeCarjack != null) {
      currentInsideHouse = null
      return
    }
    var inside: HouseSpec? = null
    for (h in world.houses) {
      val hw = h.width * 0.5f - 0.30f
      val hd = h.depth * 0.5f - 0.30f
      val inMainBox =
        playerX in (h.centerX - hw)..(h.centerX + hw) &&
          playerZ in (h.centerZ - hd)..(h.centerZ + hd)
      val inBalcony =
        when {
          h.facingX != 0 && h.floors >= 2 && playerY in 2.6f..6.4f -> {
            val frontX = h.centerX + h.facingX * h.width * 0.5f
            val minBX = if (h.facingX > 0) frontX - 0.4f else frontX - 3.6f
            val maxBX = if (h.facingX > 0) frontX + 3.6f else frontX + 0.4f
            playerX in minBX..maxBX && playerZ in (h.centerZ - hd)..(h.centerZ + hd)
          }
          h.floors >= 2 && playerY in 2.6f..6.4f -> {
            val frontZ = if (h.facingSouth) h.centerZ + h.depth * 0.5f else h.centerZ - h.depth * 0.5f
            val minBZ = if (h.facingSouth) frontZ - 0.4f else frontZ - 3.0f
            val maxBZ = if (h.facingSouth) frontZ + 3.0f else frontZ + 0.4f
            playerX in (h.centerX - hw)..(h.centerX + hw) && playerZ in minBZ..maxBZ
          }
          else -> false
        }

      if (inMainBox || inBalcony) {
        inside = h
        break
      }
    }
    currentInsideHouse = inside
  }

  private fun updateGunShopProximity() {
    if (dropPhase != DropPhase.GROUND || activeVehicle != null || activeBoat != null || activeCarjack != null || isSwimming) {
      nearbyGunShop = false
      return
    }
    val d = CollisionSolver.distXZ(playerX, playerZ, world.gunShopBuyPos.first, world.gunShopBuyPos.second)
    nearbyGunShop = d < 5.6f
  }

  private fun updateMarketProximity() {
    if (dropPhase != DropPhase.GROUND || activeVehicle != null || activeBoat != null || activeCarjack != null || isSwimming) {
      nearbyMarketStallLabel = null
      return
    }
    nearbyMarketStallLabel = livingWorld.nearestMarketStall(playerX, playerZ)?.name
  }

  private fun updateFriendCandidate() {
    if (!canActOnFootCombat() || pedestrians.count { it.isFriend } >= 3) {
      nearbyFriendCandidate = null
      return
    }
    var closest: PedestrianRuntimeState? = null
    var closestDist = 3.8f
    for (ped in pedestrians) {
      if (ped.isFriend || ped.reactionState == NpcReactionState.KNOCKED_DOWN || ped.reactionState == NpcReactionState.FIGHTING_BACK) {
        continue
      }
      if (abs(ped.y - playerY) > 1.5f) continue
      val d = CollisionSolver.distXZ(playerX, playerZ, ped.x, ped.z)
      if (d < closestDist) {
        closestDist = d
        closest = ped
      }
    }
    nearbyFriendCandidate = closest
  }

  private fun friendDisplayName(ped: PedestrianRuntimeState): String {
    val aiMembers = lobbySquadMembers.filter { !it.isRemoteP2P }
    return aiMembers.getOrNull(ped.friendSlot)?.name ?: "FRIEND ${ped.friendSlot + 1}"
  }

  private fun hasAliveSquadmateForRevive(): Boolean =
    activePoliceCapture == null &&
      (pedestrians.any { it.isFriend && it.reactionState != NpcReactionState.KNOCKED_DOWN } ||
        remotePlayerPoses.values.any { !it.isKnocked })

  private fun triggerPlayerKnockDown() {
    if (isPlayerKnockedDown || isPlayerEliminated) return
    isPlayerKnockedDown = true
    playerHealth = 0f
    playerKnockBleedoutSec = 30.0f
    allyRevivingPlayerId = null
    allyRevivingPlayerName = null
    allyReviveElapsedSec = 0f
    revivingFriendId = null
    reviveElapsedSec = 0f
    playerFallProgress = 0.25f
    isScoped = false
    isSitting = false
    isProne = false
    sitProgress = 0f
    proneProgress = 0f
    input.autoSprint = false
    input.sprintHeld = false
    activeAttackMove = null
    activeCarjack = null
    activeParkour = null
    activeVehicle = null
    activeBoat = null
    onCombatSfx?.invoke(CombatSfxEvent.KICK)
    showBanner("YOU WERE KNOCKED! SQUAD CAN REVIVE YOU!")
  }

  private fun advanceAllyRevivingPlayer(friend: PedestrianRuntimeState, dt: Float) {
    if (!isPlayerKnockedDown || isPlayerEliminated) return
    allyRevivingPlayerId = friend.id
    allyRevivingPlayerName = friendDisplayName(friend)
    allyReviveElapsedSec += dt
    if (allyReviveElapsedSec >= reviveDurationSec) {
      reviveLocalPlayerFromTeammate(friendDisplayName(friend))
    }
  }

  @Synchronized
  fun reviveLocalPlayerFromTeammate(reviverName: String = "TEAMMATE"): Boolean {
    if (!isPlaying || isPlayerEliminated) return false
    if (!isPlayerKnockedDown && playerHealth > 0f) return false
    isPlayerKnockedDown = false
    isPlayerEliminated = false
    isSpectatingKiller = false
    playerHealth = 150f
    playerFallProgress = 0f
    playerKnockBleedoutSec = 0f
    allyRevivingPlayerId = null
    allyRevivingPlayerName = null
    allyReviveElapsedSec = 0f
    isSitting = false
    isProne = false
    sitProgress = 0f
    proneProgress = 0f
    regenCooldownSec = 2.0f
    hitSparks += HitSparkState(playerX, playerY + 1.15f, playerZ, floatArrayOf(0.22f, 0.96f, 0.62f), durationSec = 0.55f)
    onCombatSfx?.invoke(CombatSfxEvent.FRIEND)
    showBanner("REVIVED BY $reviverName · STAND UP!")
    return true
  }

  private fun handleZeroPlayerHealthAndKnockdown(dt: Float) {
    if (isPlayerEliminated) return
    if (isPlayerKnockedDown) {
      playerKnockBleedoutSec -= dt
      if (playerKnockBleedoutSec <= 0f || !hasAliveSquadmateForRevive()) {
        triggerPlayerElimination()
      }
      return
    }
    if (playerHealth <= 0f) {
      if (hasAliveSquadmateForRevive()) {
        triggerPlayerKnockDown()
      } else {
        triggerPlayerElimination()
      }
    }
  }

  private fun updateKnockedFriendProximity() {
    if (!canActOnFootCombat()) {
      nearbyKnockedFriendId = null
      nearbyKnockedFriendName = null
      return
    }
    var bestId: String? = null
    var bestName: String? = null
    var bestDist = 3.8f

    for (ped in pedestrians) {
      if (!ped.isFriend || ped.reactionState != NpcReactionState.KNOCKED_DOWN) continue
      if (abs(ped.y - playerY) > 1.8f) continue
      val d = CollisionSolver.distXZ(playerX, playerZ, ped.x, ped.z)
      if (d < bestDist) {
        bestDist = d
        bestId = ped.id
        bestName = friendDisplayName(ped)
      }
    }

    for (remote in remotePlayerPoses.values) {
      if (!remote.isKnocked || remote.dropPhase != DropPhase.GROUND) continue
      if (abs(remote.y - playerY) > 1.8f) continue
      val d = CollisionSolver.distXZ(playerX, playerZ, remote.x, remote.z)
      if (d < bestDist) {
        bestDist = d
        bestId = "peer:${remote.peerId}"
        bestName = remote.name
      }
    }

    nearbyKnockedFriendId = bestId
    nearbyKnockedFriendName = bestName
  }

  @Synchronized
  fun startReviveNearbyFriend(): Boolean {
    if (!canActOnFootCombat()) return false
    updateKnockedFriendProximity()
    val targetId = nearbyKnockedFriendId ?: return false
    if (revivingFriendId == targetId) return true
    revivingFriendId = targetId
    reviveElapsedSec = 0f
    isScoped = false
    input.autoSprint = false
    isProne = false
    onCombatSfx?.invoke(CombatSfxEvent.FRIEND)
    showBanner("HELPING UP ${nearbyKnockedFriendName ?: "FRIEND"}... 5s")
    return true
  }

  @Synchronized
  fun cancelReviveNearbyFriend() {
    if (revivingFriendId != null) {
      revivingFriendId = null
      reviveElapsedSec = 0f
      isSitting = false
      sitProgress = 0f
    }
  }

  private fun stepReviveProgress(dt: Float) {
    val targetId = revivingFriendId ?: return
    if (!canActOnFootCombat()) {
      cancelReviveNearbyFriend()
      return
    }
    if (targetId.startsWith("peer:")) {
      val peerId = targetId.removePrefix("peer:")
      val remote = remotePlayerPoses[peerId]
      if (remote == null || !remote.isKnocked || CollisionSolver.distXZ(playerX, playerZ, remote.x, remote.z) > 4.6f) {
        cancelReviveNearbyFriend()
        return
      }
      val dx = remote.x - playerX
      val dz = remote.z - playerZ
      if (hypot(dx, dz) > 0.1f) {
        playerYawRad = lerpAngleRad(playerYawRad, angleBetweenXZ(dx, dz), (dt * 10f).coerceAtMost(1f))
      }
      sitProgress = min(0.60f, sitProgress + 4.5f * dt)
      reviveElapsedSec += dt
      if (reviveElapsedSec >= reviveDurationSec) {
        revivingFriendId = null
        reviveElapsedSec = 0f
        isSitting = false
        sitProgress = 0f
        playerFallProgress = 0f
        remotePlayerPoses[peerId] = remote.copy(isKnocked = false, hp = 75)
        hitSparks += HitSparkState(remote.x, remote.y + 1.1f, remote.z, floatArrayOf(0.22f, 0.96f, 0.62f), durationSec = 0.55f)
        onCombatSfx?.invoke(CombatSfxEvent.FRIEND)
        onReviveRemotePeer?.invoke(peerId)
        showBanner("${remote.name} REVIVED! STAND UP!")
      }
    } else {
      val friend = pedestrians.firstOrNull { it.id == targetId && it.isFriend && it.reactionState == NpcReactionState.KNOCKED_DOWN }
      if (friend == null || CollisionSolver.distXZ(playerX, playerZ, friend.x, friend.z) > 4.6f) {
        cancelReviveNearbyFriend()
        return
      }
      val dx = friend.x - playerX
      val dz = friend.z - playerZ
      if (hypot(dx, dz) > 0.1f) {
        playerYawRad = lerpAngleRad(playerYawRad, angleBetweenXZ(dx, dz), (dt * 10f).coerceAtMost(1f))
      }
      sitProgress = min(0.60f, sitProgress + 4.5f * dt)
      reviveElapsedSec += dt
      if (reviveElapsedSec >= reviveDurationSec) {
        friend.reactionState = NpcReactionState.COMPANION
        friend.hp = max(75f, friend.maxHp * 0.75f)
        friend.fallProgress = 0f
        friend.sitProgress = 0f
        friend.downedTimerSec = 0f
        friend.respawnTimerSec = 0f
        friend.armsUpNorm = 0f
        revivingFriendId = null
        reviveElapsedSec = 0f
        isSitting = false
        sitProgress = 0f
        playerFallProgress = 0f
        hitSparks += HitSparkState(friend.x, friend.y + 1.15f, friend.z, floatArrayOf(0.22f, 0.96f, 0.62f), durationSec = 0.55f)
        onCombatSfx?.invoke(CombatSfxEvent.FRIEND)
        showBanner("${friendDisplayName(friend)} REVIVED! BACK IN FIGHT!")
      }
    }
  }

  private fun updateCamera(dt: Float) {
    val carjack = activeCarjack
    val boat = activeBoat
    val car = activeVehicle
    val spectateTarget =
      if (isPlayerEliminated && isSpectatingKiller) {
        pedestrians.firstOrNull { it.id == spectatedKillerPedId }
      } else {
        null
      }
    when {
      isPlayerEliminated && isSpectatingKiller && spectateTarget != null -> {
        val dist = 5.6f
        val pitch = camPitchRad.coerceIn(0.06f, 0.82f)
        val targetLook = Vec3(spectateTarget.x, spectateTarget.y + 1.48f, spectateTarget.z)
        val camX = targetLook.x + sin(camYawRad) * cos(pitch) * dist
        val camZ = targetLook.z + cos(camYawRad) * cos(pitch) * dist
        val camY = (targetLook.y + sin(pitch) * dist).coerceAtLeast(spectateTarget.y + 0.9f)
        val smooth = (dt * 10f).coerceAtMost(1f)
        camPos = Vec3.lerp(camPos, Vec3(camX, camY, camZ), smooth)
        camLookAt = Vec3.lerp(camLookAt, targetLook, smooth)
        camFovDeg += (62f - camFovDeg) * (dt * 8f).coerceAtMost(1f)
      }
      isMatchWon -> {
        val dist = 4.6f
        val targetLook = Vec3(playerX, playerY + 1.05f, playerZ)
        val orbitYaw = camYawRad + dt * 0.42f
        camYawRad = normalizeAngleRad(orbitYaw)
        val camX = targetLook.x + sin(camYawRad) * dist
        val camZ = targetLook.z + cos(camYawRad) * dist
        val camY = (targetLook.y + 1.35f).coerceAtLeast(playerY + 1.25f)
        val smooth = (dt * 10f).coerceAtMost(1f)
        camPos = Vec3.lerp(camPos, Vec3(camX, camY, camZ), smooth)
        camLookAt = Vec3.lerp(camLookAt, targetLook, smooth)
        camFovDeg += (58f - camFovDeg) * (dt * 8f).coerceAtMost(1f)
      }
      isPlayerEliminated -> {
        val dist = 6.2f
        val targetLook = Vec3(playerX, playerY + 0.85f, playerZ)
        val orbitYaw = camYawRad + dt * 0.35f
        camYawRad = normalizeAngleRad(orbitYaw)
        val camX = targetLook.x + sin(camYawRad) * dist
        val camZ = targetLook.z + cos(camYawRad) * dist
        val camY = (targetLook.y + 2.6f).coerceAtLeast(playerY + 1.4f)
        val smooth = (dt * 8f).coerceAtMost(1f)
        camPos = Vec3.lerp(camPos, Vec3(camX, camY, camZ), smooth)
        camLookAt = Vec3.lerp(camLookAt, targetLook, smooth)
        camFovDeg += (64f - camFovDeg) * (dt * 8f).coerceAtMost(1f)
      }
      dropPhase == DropPhase.AIRPLANE -> {
        val fx = sin(planeYawRad)
        val fz = cos(planeYawRad)
        when (dropIntroPhase) {
          DropIntroPhase.FRONT_APPROACH -> {
            // Video 0:00 — dramatic head-on low front hero shot with escort choppers flanking wings
            val p = dropIntroProgress.coerceIn(0f, 1f)
            val frontDist = 30.0f - p * 4.5f
            val liftY = -1.6f + p * 0.9f
            camPos = Vec3(planeX + fx * frontDist, planeY + liftY, planeZ + fz * frontDist)
            camLookAt = Vec3(planeX, planeY + 0.6f, planeZ)
            camFovDeg = 55f - p * 6f
          }
          DropIntroPhase.CABIN_SQUAD -> {
            // Video 0:01-0:08 — inside cargo bay looking forward at hero + squadmates as rear ramp opens
            val p = dropIntroProgress.coerceIn(0f, 1f)
            val smoothP = p * p * (3f - 2f * p)
            camPos = Vec3(0f, 1.38f + smoothP * 0.14f, 4.9f + smoothP * 3.2f)
            camLookAt = Vec3(0f, 1.30f, -0.8f)
            camFovDeg = 46f + smoothP * 8f
          }
          DropIntroPhase.REAR_RAMP_EXIT -> {
            // Video 0:09-0:11 — pull out cleanly from the open rear ramp into wide full-map aerial vista
            val p = dropIntroProgress.coerceIn(0f, 1f)
            val ease = p * p * (3f - 2f * p)
            val dist = 21.0f + ease * 23.0f
            val heightOff = -0.8f + ease * 20.5f
            val lookAhead = 2.0f + ease * 62.0f
            camPos = Vec3(planeX - fx * dist, planeY + heightOff, planeZ - fz * dist)
            camLookAt = Vec3(planeX + fx * lookAhead, planeY - ease * 18.0f, planeZ + fz * lookAhead)
            camFovDeg = 60f + ease * 24f
          }
          DropIntroPhase.NONE -> {
            // Wide high trailing flight camera showcasing the entire island ahead from coast to coast
            val dist = 44.0f
            val pitch = camPitchRad.coerceIn(-1.10f, 1.32f)
            val camX = planeX + sin(camYawRad) * cos(pitch) * dist
            val camZ = planeZ + cos(camYawRad) * cos(pitch) * dist
            val camY = planeY + sin(pitch) * dist + 3.2f
            val lookFwdX = -sin(camYawRad)
            val lookFwdZ = -cos(camYawRad)
            val targetLook =
              Vec3(
                planeX + lookFwdX * 14f + fx * 6f,
                planeY - 4.2f,
                planeZ + lookFwdZ * 14f + fz * 6f,
              )
            val smooth = (dt * 10f).coerceAtMost(1f)
            camPos = Vec3.lerp(camPos, Vec3(camX, camY, camZ), smooth)
            camLookAt = Vec3.lerp(camLookAt, targetLook, smooth)
            val planeFov = (cameraMode.baseFovDeg + 24f).coerceIn(80f, 94f)
            camFovDeg += (planeFov - camFovDeg) * (dt * 8f).coerceAtMost(1f)
          }
        }
      }
      dropPhase == DropPhase.FREEFALL || dropPhase == DropPhase.PARACHUTE -> {
        val diveP = if (dropPhase == DropPhase.FREEFALL) skydiveDiveBlend.coerceIn(0f, 1f) else 0f
        val dist =
          if (dropPhase == DropPhase.PARACHUTE) 3.15f
          else 2.90f + 0.52f * diveP
        val liftY =
          if (dropPhase == DropPhase.PARACHUTE) 1.38f
          else 1.00f + 0.24f * diveP
        val shoulderRightX = cos(camYawRad) * 0.16f
        val shoulderRightZ = -sin(camYawRad) * 0.16f
        val targetLook = Vec3(playerX + shoulderRightX, playerY + liftY, playerZ + shoulderRightZ)
        val pitch = camPitchRad.coerceIn(-0.65f, 0.85f)
        val camX = targetLook.x + sin(camYawRad) * cos(pitch) * dist
        val camZ = targetLook.z + cos(camYawRad) * cos(pitch) * dist
        val camY = (targetLook.y + sin(pitch) * dist + 0.35f).coerceAtLeast(1.4f)
        val smooth = (dt * 14f).coerceAtMost(1f)
        camPos = Vec3.lerp(camPos, Vec3(camX, camY, camZ), smooth)
        camLookAt = Vec3.lerp(camLookAt, targetLook, smooth)
        val goalFov =
          ((if (dropPhase == DropPhase.FREEFALL) 5f + 7f * diveP else 3f) + cameraMode.baseFovDeg)
            .coerceIn(54f, 88f)
        camFovDeg += (goalFov - camFovDeg) * (dt * 10f).coerceAtMost(1f)
      }
      activePoliceCapture != null -> {
        val officer = policeOfficers.firstOrNull { it.id == activePoliceCapture?.officerId }
        val midX = if (officer != null) (playerX + officer.x) * 0.5f else playerX
        val midZ = if (officer != null) (playerZ + officer.z) * 0.5f else playerZ
        val targetLook = Vec3(midX, playerY + 1.08f, midZ)
        val dist = 2.65f
        val camX = targetLook.x + sin(camYawRad) * cos(0.22f) * dist
        val camZ = targetLook.z + cos(camYawRad) * cos(0.22f) * dist
        val camY = targetLook.y + sin(0.22f) * dist + 0.25f
        val smooth = (dt * 14f).coerceAtMost(1f)
        camPos = Vec3.lerp(camPos, Vec3(camX, camY, camZ), smooth)
        camLookAt = Vec3.lerp(camLookAt, targetLook, smooth)
        camFovDeg += (52f - camFovDeg) * (dt * 10f).coerceAtMost(1f)
      }
      carjack != null -> {
        val targetCar = carjack.vehicleId?.let { id -> vehicles.firstOrNull { it.id == id } }
        val targetBoat = carjack.boatId?.let { id -> boats.firstOrNull { it.id == id } }
        val cx = targetCar?.x ?: targetBoat?.x ?: playerX
        val cz = targetCar?.z ?: targetBoat?.z ?: playerZ
        val targetLook = Vec3((cx + playerX) * 0.5f, 1.1f, (cz + playerZ) * 0.5f)
        val dist = 5.4f
        val camX = targetLook.x + sin(camYawRad) * cos(0.28f) * dist
        val camZ = targetLook.z + cos(camYawRad) * cos(0.28f) * dist
        val camY = targetLook.y + sin(0.28f) * dist + 0.5f
        val smooth = (dt * 12f).coerceAtMost(1f)
        camPos = Vec3.lerp(camPos, Vec3(camX, camY, camZ), smooth)
        camLookAt = Vec3.lerp(camLookAt, targetLook, smooth)
      }
      boat != null -> {
        if (userLookCooldown <= 0f && abs(boat.forwardSpeed) > 1.2f) {
          val desiredCamYaw =
            if (boat.forwardSpeed >= 0f) normalizeAngleRad(boat.yawRad + PI.toFloat())
            else boat.yawRad
          camYawRad = lerpAngleRad(camYawRad, desiredCamYaw, (dt * 3.0f).coerceAtMost(1f))
        }
        val speedRatio = (abs(boat.forwardSpeed) / boat.maxSpeed).coerceIn(0f, 1f)
        val dist = cameraMode.carDist + 1.8f + speedRatio * 2.0f
        val targetLook = Vec3(boat.x, 1.0f, boat.z)
        val camX = targetLook.x + sin(camYawRad) * cos(camPitchRad) * dist
        val camZ = targetLook.z + cos(camYawRad) * cos(camPitchRad) * dist
        val camY = (targetLook.y + sin(camPitchRad) * dist + 1.1f).coerceAtLeast(1.3f)

        val smooth = (dt * 11f).coerceAtMost(1f)
        camPos = Vec3.lerp(camPos, Vec3(camX, camY, camZ), smooth)
        camLookAt = Vec3.lerp(camLookAt, targetLook, smooth)
        val boatFov = (cameraMode.baseFovDeg + 6f + speedRatio * 10f).coerceIn(58f, 88f)
        camFovDeg += (boatFov - camFovDeg) * (dt * 6f).coerceAtMost(1f)
      }
      car != null -> {
        val speedRatio = (abs(car.forwardSpeed) / (car.maxSpeed * 1.35f)).coerceIn(0f, 1.2f)
        val boostFov = if (car.isBoosting) 6.5f else 0f
        when (vehicleCameraMode) {
          VehicleCameraMode.COCKPIT -> {
            // Eye-level driver camera seated cleanly forward of the hero's face so real 3D arms reach onto the leather wheel
            val roadVib = sin(worldTimeSec * 24f) * 0.0025f * speedRatio.coerceIn(0f, 1f)
            val goalPos = carLocalToWorld(car, -0.35f, 0.905f + roadVib, 0.02f)
            val glanceX = car.steerAngle * 1.15f + sin(freeLookOffsetYawRad) * 6.0f
            val glanceY = -sin(freeLookOffsetPitchRad) * 2.8f
            val goalLook = carLocalToWorld(car, -0.35f + glanceX, 0.72f + glanceY + roadVib, 6.2f)
            val smooth = if (snapVehicleCamera) 1f else (dt * 24f).coerceAtMost(1f)
            snapVehicleCamera = false
            camPos = Vec3.lerp(camPos, goalPos, smooth)
            camLookAt = Vec3.lerp(camLookAt, goalLook, smooth)
            val cockpitFov = (74f + speedRatio * 6f + boostFov).coerceIn(70f, 88f)
            camFovDeg += (cockpitFov - camFovDeg) * (if (smooth >= 0.99f) 1f else (dt * 12f).coerceAtMost(1f))
            camYawRad = normalizeAngleRad(car.yawRad + PI.toFloat())
          }
          VehicleCameraMode.CABIN -> {
            // Dramatic luxury interior diagonal camera framing real seated character, ribbed seats, quilted floor mat, C-line console & cluster
            val goalPos = carLocalToWorld(car, 0.56f, 0.94f, -0.46f)
            val glanceX = sin(freeLookOffsetYawRad) * 1.2f
            val glanceY = -sin(freeLookOffsetPitchRad) * 0.6f
            val goalLook = carLocalToWorld(car, -0.28f + glanceX, 0.60f + glanceY, 0.42f)
            val smooth = if (snapVehicleCamera) 1f else (dt * 20f).coerceAtMost(1f)
            snapVehicleCamera = false
            camPos = Vec3.lerp(camPos, goalPos, smooth)
            camLookAt = Vec3.lerp(camLookAt, goalLook, smooth)
            val cabinFov = (78f + speedRatio * 5f + boostFov).coerceIn(74f, 92f)
            camFovDeg += (cabinFov - camFovDeg) * (if (smooth >= 0.99f) 1f else (dt * 12f).coerceAtMost(1f))
            camYawRad = normalizeAngleRad(car.yawRad + PI.toFloat())
          }
          VehicleCameraMode.EXTERIOR -> {
            if (userLookCooldown <= 0f && !input.freeLookActive) {
              val desiredCamYaw =
                if (car.forwardSpeed >= -0.4f) normalizeAngleRad(car.yawRad + PI.toFloat())
                else car.yawRad
              val followRate = if (abs(car.forwardSpeed) > 1.2f) 4.6f else 1.4f
              camYawRad = lerpAngleRad(camYawRad, desiredCamYaw, (dt * followRate).coerceAtMost(1f))
            }
            val boostPull = if (car.isBoosting) 0.75f else 0f
            val dist = cameraMode.carDist + speedRatio * 1.6f + boostPull
            val viewYaw = camYawRad + freeLookOffsetYawRad
            val viewPitch = (camPitchRad + freeLookOffsetPitchRad).coerceIn(-0.42f, 1.05f)
            val targetLook = Vec3(car.x, car.y + 1.18f, car.z)
            val camX = targetLook.x + sin(viewYaw) * cos(viewPitch) * dist
            val camZ = targetLook.z + cos(viewYaw) * cos(viewPitch) * dist
            val terrainClearY = TerrainHeightfield.elevationAt(camX, camZ) + 0.85f
            val camY = (targetLook.y + sin(viewPitch) * dist + 0.62f).coerceAtLeast(max(car.y + 0.95f, terrainClearY))

            val smooth = if (snapVehicleCamera) 1f else (dt * 13f).coerceAtMost(1f)
            snapVehicleCamera = false
            camPos = Vec3.lerp(camPos, Vec3(camX, camY, camZ), smooth)
            camLookAt = Vec3.lerp(camLookAt, targetLook, smooth)
            val carFov = (cameraMode.baseFovDeg + 5f + speedRatio * 10f + boostFov).coerceIn(58f, 92f)
            camFovDeg += (carFov - camFovDeg) * (if (smooth >= 0.99f) 1f else (dt * 7f).coerceAtMost(1f))
          }
        }
      }
      isScoped && equippedWeapon != WeaponType.FISTS -> {
        // Right-shoulder eye-level ADS / Scope view aligned directly with the current camera aim yaw
        val aimYaw = normalizeAngleRad(camYawRad + PI.toFloat())
        val fwdX = sin(aimYaw)
        val fwdZ = cos(aimYaw)
        val rightX = -cos(aimYaw)
        val rightZ = sin(aimYaw)
        val shoulderRight = if (equippedWeapon.isMarksman) 0.34f else 0.38f
        val backDist = if (equippedWeapon.isMarksman) 0.92f else 1.34f
        val eyeY = playerY + 1.18f

        val rawGoalPosY = (eyeY + sin(camPitchRad) * 0.28f).coerceAtLeast(playerY + 0.55f)
        val goalPosY =
          if (camPitchRad >= -0.05f) rawGoalPosY.coerceAtMost(playerY + 1.28f)
          else rawGoalPosY
        val goalPos = Vec3(playerX - fwdX * backDist + rightX * shoulderRight, goalPosY, playerZ - fwdZ * backDist + rightZ * shoulderRight)
        val elev = (-camPitchRad).coerceIn(-0.42f, 1.08f)
        val goalLook = Vec3(goalPos.x + fwdX * cos(elev) * 28f, goalPos.y + sin(elev) * 28f, goalPos.z + fwdZ * cos(elev) * 28f)

        val smooth = (dt * 18f).coerceAtMost(1f)
        camPos = Vec3.lerp(camPos, goalPos, smooth)
        camLookAt = Vec3.lerp(camLookAt, goalLook, smooth)
        camFovDeg += (equippedWeapon.scopeFovDeg - camFovDeg) * (dt * 14f).coerceAtMost(1f)
      }
      else -> {
        val insideEnclosed = currentInsideHouse != null && playerY < 6.4f && activeParkour == null
        val dist = if (insideEnclosed) min(cameraMode.footDist, 1.75f) else cameraMode.footDist
        val viewYaw = camYawRad + freeLookOffsetYawRad
        val basePitch = camPitchRad + freeLookOffsetPitchRad
        val pitch = if (insideEnclosed) basePitch.coerceIn(-0.82f, 0.42f) else basePitch.coerceIn(-1.20f, 1.08f)
        val sitLookDrop = sitProgress * 0.29f + proneProgress * 0.74f
        val isNormalGroundJump =
          !isGrounded && activeParkour == null && airborneFallNorm < 0.05f &&
            (playerY - airStartY) in -0.25f..1.25f
        val camGroundTargetY =
          if (isNormalGroundJump) {
            val floorBelow = computeGroundHeight(playerX, playerZ, playerY)
            if (abs(floorBelow - airStartY) <= 0.85f) floorBelow else airStartY
          } else {
            playerY
          }
        val dy = abs(camGroundTargetY - smoothedCamGroundY)
        if (dy > 5.0f) {
          smoothedCamGroundY = camGroundTargetY
        } else {
          val yRate = if (activeParkour != null || dy > 0.65f) 14f else 7.5f
          smoothedCamGroundY += (camGroundTargetY - smoothedCamGroundY) * (1f - exp(-yRate * dt))
        }
        val shakeX = if (camImpactShake > 0.08f) sin(worldTimeSec * 40f) * camImpactShake * 0.14f else 0f
        val shakeY = if (camImpactShake > 0.08f) cos(worldTimeSec * 46f) * camImpactShake * 0.10f else 0f
        // Frame player slightly left of center using Free Fire right-shoulder offset (0.2 * H)
        val shoulderRight = CAM_THIRD_PERSON_SHOULDER_OFFSET_M
        val shoulderRightX = cos(viewYaw) * shoulderRight
        val shoulderRightZ = -sin(viewYaw) * shoulderRight
        val shoulderPivot = Vec3(
          playerX + shoulderRightX + shakeX,
          smoothedCamGroundY + CAM_THIRD_PERSON_LOOK_AT_HEIGHT_M - sitLookDrop + camLandingDipY * 0.65f + shakeY,
          playerZ + shoulderRightZ,
        )
        val upFrac = if (pitch < 0f) (-pitch / 1.20f).coerceIn(0f, 1f) else 0f
        val effectiveDist = dist * (1f - 0.30f * upFrac)
        val camX = shoulderPivot.x + sin(viewYaw) * cos(pitch) * effectiveDist
        val camZ = shoulderPivot.z + cos(viewYaw) * cos(pitch) * effectiveDist
        val terrainClearY = TerrainHeightfield.elevationAt(camX, camZ) + 0.52f
        val minH = max(smoothedCamGroundY + 0.42f + camLandingDipY * 0.35f, terrainClearY)
        val maxH = if (insideEnclosed) smoothedCamGroundY + 3.05f else smoothedCamGroundY + 26f
        val rawCamY = shoulderPivot.y + sin(pitch) * effectiveDist
        val targetCamY = rawCamY.coerceIn(minH, max(minH, maxH))

        // Rigid horizontal follow eliminates frame-delta lag jitter & map/horizon shaking during sprint,
        // while smooth vertical damping prevents terrain micro-bumps from jolting the camera.
        val camJumpDistXZ = hypot(camX - camPos.x, camZ - camPos.z)
        val ySmooth = 1f - exp(-10f * dt)
        val hardTerrainFloor = TerrainHeightfield.elevationAt(camX, camZ) + 0.34f
        val nextCamY =
          if (abs(targetCamY - camPos.y) > 4.0f) targetCamY
          else (camPos.y + (targetCamY - camPos.y) * ySmooth).coerceAtLeast(hardTerrainFloor)

        // When pitching upward (pitch < 0), project look target along the true skyward elevation ray
        // so ground clearance clamp never flattens upward visibility!
        val targetLook =
          if (pitch < 0f) {
            val elev = -pitch
            val cosElev = cos(elev)
            val fwdX = -sin(viewYaw)
            val fwdZ = -cos(viewYaw)
            Vec3(
              shoulderPivot.x + fwdX * cosElev * 16f,
              shoulderPivot.y + sin(elev) * 16f,
              shoulderPivot.z + fwdZ * cosElev * 16f,
            )
          } else {
            shoulderPivot
          }

        if (camJumpDistXZ <= 1.25f) {
          // Zero horizontal spring lag: camera & map glide smoothly in lockstep with player motion
          camPos = Vec3(camX, nextCamY, camZ)
          camLookAt = Vec3(targetLook.x, targetLook.y, targetLook.z)
        } else {
          // Smooth unified transition only when switching out of vehicles/scope/teleport
          val unifiedSmooth = 1f - exp(-22f * dt)
          camPos = Vec3.lerp(camPos, Vec3(camX, nextCamY, camZ), unifiedSmooth)
          camLookAt = Vec3.lerp(camLookAt, targetLook, unifiedSmooth)
        }
        val targetFov =
          (cameraMode.baseFovDeg + (if (airborneFallNorm > 0.15f) airborneFallNorm * 6f else 0f)).coerceIn(48f, 84f)
        camFovDeg += (targetFov - camFovDeg) * (1f - exp(-8f * dt))
      }
    }
    refreshCrosshairTargetHighlight()
  }

  @Synchronized
  fun triggerVehicleHorn(): Boolean {
    val car = activeVehicle ?: return false
    car.hornTimerSec = 0.35f
    onCarHornAudio?.invoke(true, car.x, car.y, car.z)
    onCombatSfx?.invoke(CombatSfxEvent.HORN)
    return true
  }

  @Synchronized
  fun toggleEnterExitVehicleOrBoat(): Boolean {
    if (!isPlaying || isPlayerEliminated || activeCarjack != null) return false

    val currentBoat = activeBoat
    if (currentBoat != null) {
      val dockDist = CollisionSolver.distXZ(currentBoat.x, currentBoat.z, 22f, 82.5f)
      if (dockDist < 12f) {
        playerX = 22f
        playerZ = 81.5f
        playerY = 0.24f
        isSwimming = false
      } else {
        val leftX = -cos(currentBoat.yawRad)
        val leftZ = sin(currentBoat.yawRad)
        playerX = currentBoat.x + leftX * 2.5f
        playerZ = currentBoat.z + leftZ * 2.5f
        playerY = TerrainHeightfield.WATER_SURFACE_Y - 0.36f
        isSwimming = CollisionSolver.isInDeepWater(playerX, playerZ)
      }
      currentBoat.forwardSpeed *= 0.25f
      currentBoat.wakeIntensity = 0f
      activeBoat = null
      return false
    }

    val currentCar = activeVehicle
    if (currentCar != null) {
      val leftX = -cos(currentCar.yawRad)
      val leftZ = sin(currentCar.yawRad)
      val exitCandidateX = currentCar.x + leftX * 2.15f
      val exitCandidateZ = currentCar.z + leftZ * 2.15f
      val (rx, rz, _) =
        CollisionSolver.resolveAll(
          exitCandidateX,
          exitCandidateZ,
          0.45f,
          activeAabbColliders,
          world.circleColliders,
          entityMinY = currentCar.y,
          entityMaxY = currentCar.y + 1.98f,
          orientedBoxes = world.orientedBoxColliders,
        )
      val clamped = CollisionSolver.clampCarToIsland(rx, rz, margin = 0.6f)
      playerX = clamped.first
      playerZ = clamped.second
      playerY = computeGroundHeight(playerX, playerZ, currentCar.y + 0.65f)
      playerYawRad = currentCar.yawRad
      currentCar.isBraking = false
      currentCar.isDrifting = false
      currentCar.isBoosting = false
      currentCar.forwardSpeed *= 0.3f
      input.boostHeld = false
      activeVehicle = null
      vehicleCameraMode = VehicleCameraMode.EXTERIOR
      snapVehicleCamera = true
      return false
    }

    isHoldingGlooWall = false
    isSitting = false
    isScoped = false
    input.autoSprint = false
    mapAutoSprintTarget = null
    sitProgress = 0f

    val targetBoat = nearbyBoat
    val targetCar = nearbyVehicle
    if (targetBoat != null && (targetCar == null || isSwimming)) {
      if (targetBoat.isAiCruise) {
        targetBoat.isAiCruise = false
        targetBoat.forwardSpeed = 0f
        triggerPoliceDispatch(targetBoat.x, targetBoat.z, "BOAT HIJACK")
        val leftX = -cos(targetBoat.yawRad)
        val leftZ = sin(targetBoat.yawRad)
        val npcId = "ejected_${++hijackCounter}"
        ejectedNpcs +=
          EjectedNpcState(
            id = npcId,
            x = targetBoat.x,
            y = 0.1f,
            z = targetBoat.z,
            yawRad = normalizeAngleRad(targetBoat.yawRad + (PI / 2.0).toFloat()),
            shirtColor = targetBoat.captainShirtColor,
            pantsColor = targetBoat.appearance.pantsColor,
            appearance = targetBoat.appearance,
            vx = leftX * 2.2f,
            vy = 0f,
            vz = leftZ * 2.2f,
            inWater = true,
          )
        activeCarjack =
          CarjackSequenceState(
            boatId = targetBoat.id,
            targetName = targetBoat.displayName,
            npcId = npcId,
            startX = playerX,
            startZ = playerZ,
          )
        return true
      }
      activeBoat = targetBoat
      camYawRad = normalizeAngleRad(targetBoat.yawRad + PI.toFloat())
      camPitchRad = 0.25f
      return true
    }

    if (targetCar != null) {
      val botDriver = targetCar.driverBotId?.let { id -> pedestrians.firstOrNull { it.id == id } }
      if (botDriver != null) {
        botController.releaseBotVehicle(botDriver)
        botDriver.reactionState = NpcReactionState.FIGHTING_BACK
        botDriver.isHostileTarget = true
        botDriver.targetPlayer = true
        botDriver.panicTimerSec = 18f
        showBanner("EJECTED ${rivalDisplayName(botDriver)}!")
        triggerPoliceDispatch(targetCar.x, targetCar.z, "CARJACK")
      }
      if (targetCar.isPoliceCar) {
        targetCar.isPoliceDispatched = false
        targetCar.forwardSpeed = 0f
        activeVehicle = targetCar
        camYawRad = normalizeAngleRad(targetCar.yawRad + PI.toFloat())
        camPitchRad = 0.24f
        onEngineRevAudio?.invoke(true, targetCar.x, targetCar.y, targetCar.z, true)
        triggerPoliceDispatch(targetCar.x, targetCar.z, "POLICE CAR HIJACK")
        return true
      }
      if (targetCar.isAiTraffic) {
        targetCar.isAiTraffic = false
        targetCar.forwardSpeed = 0f
        targetCar.isBraking = true
        triggerPoliceDispatch(targetCar.x, targetCar.z, "CARJACK")
        val leftX = -cos(targetCar.yawRad)
        val leftZ = sin(targetCar.yawRad)
        val npcId = "ejected_${++hijackCounter}"
        ejectedNpcs +=
          EjectedNpcState(
            id = npcId,
            x = targetCar.x + leftX * 0.34f,
            y = 0.55f,
            z = targetCar.z + leftZ * 0.34f,
            yawRad = normalizeAngleRad(targetCar.yawRad + (PI / 2.0).toFloat()),
            shirtColor = targetCar.driverShirtColor,
            pantsColor = targetCar.appearance.pantsColor,
            appearance = targetCar.appearance,
            vx = leftX * 1.4f,
            vy = 0f,
            vz = leftZ * 1.4f,
            inWater = false,
          )
        activeCarjack =
          CarjackSequenceState(
            vehicleId = targetCar.id,
            targetName = targetCar.displayName,
            npcId = npcId,
            startX = playerX,
            startZ = playerZ,
          )
        return true
      }

      activeVehicle = targetCar
      vehicleCameraMode = VehicleCameraMode.EXTERIOR
      snapVehicleCamera = true
      camYawRad = normalizeAngleRad(targetCar.yawRad + PI.toFloat())
      camPitchRad = 0.24f
      onEngineRevAudio?.invoke(true, targetCar.x, targetCar.y, targetCar.z, true)
      return true
    }

    return false
  }

  private fun carLocalToWorld(car: VehicleRuntimeState, lx: Float, ly: Float, lz: Float): Vec3 {
    val cosR = cos(car.rollRad)
    val sinR = sin(car.rollRad)
    val cosP = cos(car.pitchRad)
    val sinP = sin(car.pitchRad)
    val cosY = cos(car.yawRad)
    val sinY = sin(car.yawRad)
    // Match OpenGL transform order: translate -> rotateY(yaw) -> rotateX(pitch) -> rotateZ(roll)
    val rx = lx * cosR - ly * sinR
    val ry0 = lx * sinR + ly * cosR
    val ry = ry0 * cosP - lz * sinP
    val rz0 = ry0 * sinP + lz * cosP
    val wx = rx * cosY + rz0 * sinY
    val wz = -rx * sinY + rz0 * cosY
    return Vec3(car.x + wx, car.y + 0.04f + ry, car.z + wz)
  }

  @Synchronized
  fun cycleVehicleCameraMode(): VehicleCameraMode {
    if (activeVehicle == null) {
      vehicleCameraMode = VehicleCameraMode.EXTERIOR
      return vehicleCameraMode
    }
    vehicleCameraMode = vehicleCameraMode.next()
    freeLookOffsetYawRad = 0f
    freeLookOffsetPitchRad = 0f
    snapVehicleCamera = true
    return vehicleCameraMode
  }

  @Synchronized
  fun summonNearestCar() {
    if (activeVehicle != null || activeBoat != null || activeCarjack != null) return
    val car = vehicles.first()
    car.isAiTraffic = false
    val fwdX = -sin(camYawRad)
    val fwdZ = -cos(camYawRad)
    val spawnX = playerX + fwdX * 4.5f
    val spawnZ = playerZ + fwdZ * 4.5f
    val (rx, rz, _) =
      CollisionSolver.resolveAll(
        spawnX,
        spawnZ,
        1.5f,
        activeAabbColliders,
        world.circleColliders,
        orientedBoxes = world.orientedBoxColliders,
      )
    val clamped = CollisionSolver.clampCarToIsland(rx, rz, margin = 2.2f)
    car.x = clamped.first
    car.z = clamped.second
    car.y = computeGroundHeight(car.x, car.z, playerY + 0.8f).coerceAtLeast(0f)
    car.forwardSpeed = 0f
    car.lateralSpeed = 0f
    car.yawRad = normalizeAngleRad(playerYawRad + (PI / 2.0).toFloat())
  }

  @Synchronized
  fun spawnBugattiDivoNearPlayer(): VehicleRuntimeState? {
    if (!isPlaying || isPlayerEliminated || activeCarjack != null) return null
    if (dropPhase != DropPhase.GROUND) {
      showBanner("LAND FIRST TO SPAWN BUGATTI DIVO")
      return null
    }
    if (activeVehicle != null || activeBoat != null) {
      showBanner("EXIT VEHICLE TO SPAWN BUGATTI DIVO")
      return null
    }
    val fwdX = -sin(camYawRad)
    val fwdZ = -cos(camYawRad)
    val spawnX = playerX + fwdX * 5.0f
    val spawnZ = playerZ + fwdZ * 5.0f
    val (rx, rz, _) =
      CollisionSolver.resolveAll(
        spawnX,
        spawnZ,
        1.65f,
        activeAabbColliders,
        world.circleColliders,
        orientedBoxes = world.orientedBoxColliders,
      )
    val clamped = CollisionSolver.clampCarToIsland(rx, rz, margin = 2.4f)
    val groundY = computeGroundHeight(clamped.first, clamped.second, playerY + 0.8f).coerceAtLeast(0f)
    val targetYaw = normalizeAngleRad(playerYawRad + (PI / 2.0).toFloat())

    val existingBugatti =
      vehicles.firstOrNull {
        (it.id.contains("bugatti", ignoreCase = true) ||
          it.modelAssetPath?.contains("bugatti", ignoreCase = true) == true) &&
          it.driverBotId == null
      }
    val bugatti =
      if (existingBugatti != null) {
        existingBugatti.isAiTraffic = false
        existingBugatti.x = clamped.first
        existingBugatti.z = clamped.second
        existingBugatti.y = groundY
        existingBugatti.yawRad = targetYaw
        existingBugatti.pitchRad = 0f
        existingBugatti.rollRad = 0f
        existingBugatti.steerAngle = 0f
        existingBugatti.forwardSpeed = 0f
        existingBugatti.lateralSpeed = 0f
        existingBugatti.isBraking = false
        existingBugatti.isDrifting = false
        existingBugatti.isBoosting = false
        existingBugatti.health = 100f
        existingBugatti.nitroFuel = 100f
        existingBugatti
      } else {
        VehicleRuntimeState(
          id = "spawned_bugatti_divo",
          displayName = "Bugatti Divo",
          x = clamped.first,
          z = clamped.second,
          y = groundY,
          yawRad = targetYaw,
          bodyColor = floatArrayOf(0.11f, 0.20f, 0.34f),
          trimColor = floatArrayOf(0.06f, 0.80f, 0.98f),
          maxSpeed = 18.8f,
          accel = 22.5f,
          isAiTraffic = false,
          waypointIndex = 0,
          driverShirtColor = floatArrayOf(0.08f, 0.72f, 0.92f),
          modelAssetPath = "/2019_bugatti_divo.glb",
        ).also { created ->
          vehicles = vehicles + created
        }
      }
    nearbyVehicle = bugatti
    showBanner("BUGATTI DIVO SPAWNED · PRESS E OR DRIVE")
    return bugatti
  }

  @Synchronized
  fun spawnNissanGtrNearPlayer(): VehicleRuntimeState? {
    if (!isPlaying || isPlayerEliminated || activeCarjack != null) return null
    if (dropPhase != DropPhase.GROUND) {
      showBanner("LAND FIRST TO SPAWN NISSAN GT-R")
      return null
    }
    if (activeVehicle != null || activeBoat != null) {
      showBanner("EXIT VEHICLE TO SPAWN NISSAN GT-R")
      return null
    }
    val fwdX = -sin(camYawRad)
    val fwdZ = -cos(camYawRad)
    val spawnX = playerX + fwdX * 5.0f
    val spawnZ = playerZ + fwdZ * 5.0f
    val (rx, rz, _) =
      CollisionSolver.resolveAll(
        spawnX,
        spawnZ,
        1.65f,
        activeAabbColliders,
        world.circleColliders,
        orientedBoxes = world.orientedBoxColliders,
      )
    val clamped = CollisionSolver.clampCarToIsland(rx, rz, margin = 2.4f)
    val groundY = computeGroundHeight(clamped.first, clamped.second, playerY + 0.8f).coerceAtLeast(0f)
    val targetYaw = normalizeAngleRad(playerYawRad + (PI / 2.0).toFloat())

    val existingNissan =
      vehicles.firstOrNull {
        (it.id.contains("nissan", ignoreCase = true) ||
          it.id.contains("gtr", ignoreCase = true) ||
          it.modelAssetPath?.contains("nissan", ignoreCase = true) == true) &&
          it.driverBotId == null
      }
    val gtr =
      if (existingNissan != null) {
        existingNissan.isAiTraffic = false
        existingNissan.x = clamped.first
        existingNissan.z = clamped.second
        existingNissan.y = groundY
        existingNissan.yawRad = targetYaw
        existingNissan.pitchRad = 0f
        existingNissan.rollRad = 0f
        existingNissan.steerAngle = 0f
        existingNissan.forwardSpeed = 0f
        existingNissan.lateralSpeed = 0f
        existingNissan.isBraking = false
        existingNissan.isDrifting = false
        existingNissan.isBoosting = false
        existingNissan.health = 100f
        existingNissan.nitroFuel = 100f
        existingNissan
      } else {
        VehicleRuntimeState(
          id = "spawned_nissan_gtr",
          displayName = "Nissan GT-R GT1",
          x = clamped.first,
          z = clamped.second,
          y = groundY,
          yawRad = targetYaw,
          bodyColor = floatArrayOf(0.86f, 0.88f, 0.92f),
          trimColor = floatArrayOf(0.92f, 0.18f, 0.22f),
          maxSpeed = 18.8f,
          accel = 22.5f,
          isAiTraffic = false,
          waypointIndex = 0,
          driverShirtColor = floatArrayOf(0.92f, 0.20f, 0.24f),
          modelAssetPath = "/2011_nissan_gt-r_gt1_sumo_power_gt_21.glb",
        ).also { created ->
          vehicles = vehicles + created
        }
      }
    nearbyVehicle = gtr
    showBanner("NISSAN GT-R GT1 SPAWNED · PRESS E OR DRIVE")
    return gtr
  }

  @Synchronized
  fun teleportToHouse(houseIndex: Int) {
    val h = world.houses.getOrNull(houseIndex)
    if (h == null) {
      val glbHouses = world.glbBuildings.filter { it.id.startsWith("glb_house_") }
      val target = glbHouses.getOrNull(houseIndex) ?: return
      teleportOnFootTo(target.x, target.z + target.targetMaxHorizontalMeters * 0.45f + 2.5f, 0f)
      showBanner("TELEPORTED TO ${target.name.uppercase()}")
      return
    }
    dropPhase = DropPhase.GROUND
    activeVehicle = null
    activeBoat = null
    activeCarjack = null
    isSwimming = false
    isSitting = false
    isScoped = false
    sitProgress = 0f
    activeParkour = null
    activeLandingReaction = null
    landingReactionTimerSec = 0f
    airborneFallNorm = 0f
    jumpAnimNorm = 0f
    jumpVelYNorm = 0f
    turnBankNorm = 0f
    if (h.facingX != 0) {
      playerX = h.centerX + h.facingX * (h.width * 0.5f + 4.4f)
      playerZ = h.centerZ - 1.4f
      playerY = computeGroundHeight(playerX, playerZ, 0f)
      playerYawRad = if (h.facingX > 0) (-PI / 2.0).toFloat() else (PI / 2.0).toFloat()
    } else {
      val doorSign = if (h.facingSouth) 1f else -1f
      playerX = h.centerX
      playerZ = h.centerZ + doorSign * (h.depth * 0.5f + 2.4f)
      playerY = computeGroundHeight(playerX, playerZ, 0f)
      playerYawRad = if (h.facingSouth) PI.toFloat() else 0f
    }
    airPeakY = playerY
    airStartY = playerY
    camYawRad = normalizeAngleRad(playerYawRad + PI.toFloat())
  }

  @Synchronized
  fun teleportToBoatPier() {
    dropPhase = DropPhase.GROUND
    activeVehicle = null
    activeBoat = null
    activeCarjack = null
    isHoldingGlooWall = false
    isSwimming = false
    isSitting = false
    isScoped = false
    sitProgress = 0f
    if (activeMapId == GameMapId.INDIA) {
      playerX = -140f
      playerZ = 9.8f
      playerY = 0.34f
      playerYawRad = (-PI / 2.0).toFloat()
      camYawRad = (PI / 2.0).toFloat()
      camPitchRad = CAM_THIRD_PERSON_DEFAULT_PITCH_RAD
    } else {
      playerX = -198f
      playerZ = 90.0f
      playerY = 0.24f
      playerYawRad = 0f
      camYawRad = PI.toFloat()
      camPitchRad = CAM_THIRD_PERSON_DEFAULT_PITCH_RAD
    }
  }

  @Synchronized
  fun teleportToMarket() {
    teleportOnFootTo(world.marketCenter.first, world.marketCenter.second - 2.6f, (-PI / 4.0).toFloat())
  }

  @Synchronized
  fun teleportToWaterfall() {
    teleportOnFootTo(world.waterfallCenter.first, world.waterfallCenter.second, PI.toFloat())
  }

  @Synchronized
  fun teleportToAtoll() {
    teleportOnFootTo(world.atollCenter.first, world.atollCenter.second + 8f, 0f)
  }

  @Synchronized
  fun teleportToPoliceStation() {
    teleportOnFootTo(world.policeStationSpawnPos.first, world.policeStationSpawnPos.second, 0f)
    showBanner(if (activeMapId == GameMapId.INDIA) "BHARAT POLICE STATION" else "VICE PD POLICE STATION")
  }

  internal fun teleportOnFootTo(tx: Float, tz: Float, yaw: Float) {
    dropPhase = DropPhase.GROUND
    activeVehicle = null
    activeBoat = null
    activeCarjack = null
    isHoldingGlooWall = false
    isSwimming = false
    isSitting = false
    isScoped = false
    sitProgress = 0f
    activeParkour = null
    activeLandingReaction = null
    landingReactionTimerSec = 0f
    playerX = tx
    playerZ = tz
    playerY = computeGroundHeight(tx, tz, 0f)
    playerYawRad = yaw
    airPeakY = playerY
    airStartY = playerY
    camYawRad = normalizeAngleRad(playerYawRad + PI.toFloat())
    camPitchRad = CAM_THIRD_PERSON_DEFAULT_PITCH_RAD
  }

  @Synchronized
  fun teleportToLowPolyCity() {
    val cityBlock =
      world.glbBuildings.firstOrNull { it.assetPath.startsWith("cityv2_house_") }
    if (activeMapId == GameMapId.NEXTERA && cityBlock != null) {
      teleportOnFootTo(cityBlock.x, cityBlock.z + 18f, 0f)
      showBanner("TELEPORTED TO ${cityBlock.name.uppercase()}")
    } else {
      teleportOnFootTo(-490f, 0f, 0f)
      showBanner("TELEPORTED TO LOW POLY CITY (WEST)")
    }
  }

  @Synchronized
  fun teleportToFifteenBuildingTown() {
    val packHouse =
      world.glbBuildings.firstOrNull { it.assetPath.startsWith("pack15_house_") }
    if (activeMapId == GameMapId.NEXTERA && packHouse != null) {
      teleportOnFootTo(packHouse.x, packHouse.z + 16f, 0f)
      showBanner("TELEPORTED TO ${packHouse.name.uppercase()}")
    } else {
      teleportOnFootTo(390f, 0f, 0f)
      showBanner("TELEPORTED TO 15 BUILDING TOWN (EAST)")
    }
  }

  @Synchronized
  fun cycleWeatherMode() {
    val modes = WeatherMode.entries
    livingWorld.weatherMode = modes[(livingWorld.weatherMode.ordinal + 1) % modes.size]
    showBanner("WEATHER · ${livingWorld.weatherMode.label}")
  }

  @Synchronized
  fun setWeatherMode(mode: WeatherMode) {
    livingWorld.weatherMode = mode
    showBanner("WEATHER · ${mode.label}")
  }

  @Synchronized
  fun toggleAutoWeather() {
    livingWorld.autoWeatherCycle = !livingWorld.autoWeatherCycle
    showBanner(if (livingWorld.autoWeatherCycle) "LIVE AUTO WEATHER ON" else "MANUAL WEATHER")
  }

  @Synchronized
  fun buyMarketSnack(): Boolean {
    val stall = livingWorld.nearestMarketStall(playerX, playerZ) ?: return false
    if (playerCash < 25) {
      showBanner("NEED $25 FOR ${stall.kind.label}")
      return false
    }
    playerCash -= 25
    playerHealth = min(PLAYER_MAX_HP, playerHealth + 35f)
    val item = stall.kind.itemNames.firstOrNull() ?: "Produce"
    onCombatSfx?.invoke(CombatSfxEvent.CASH)
    showBanner("BOUGHT $item · +35 HP")
    onEconomyChanged?.invoke()
    return true
  }

  @Synchronized
  fun computeAmbientAudioSnapshot(): AmbientAudioSnapshot =
    livingWorld.computeAmbientAudioSnapshot(
      playerX = playerX,
      playerZ = playerZ,
      vehicles = vehicles,
      isPlaying = isPlaying && !isPaused && !isPlayerEliminated,
    )

  @Synchronized
  fun computeAudioFrameState(): AudioFrameState {
    val fwdX = camLookAt.x - camPos.x
    val fwdZ = camLookAt.z - camPos.z
    val fwdLen = hypot(fwdX, fwdZ).coerceAtLeast(1e-4f)
    val nFwdX = fwdX / fwdLen
    val nFwdZ = fwdZ / fwdLen
    // Right vector in right-handed Y-up: fwd x up(0,1,0) = (-fwdZ, fwdX)
    val rightX = -nFwdZ
    val rightZ = nFwdX

    val activeCar = activeVehicle
    val activePlay = isPlaying && !isPaused && !isPlayerEliminated && !isGunShopOpen && !isStyleShopOpen
    val runSpeedMps = 4.2f * equippedWeapon.moveSpeedMult
    val playerSpeedMps =
      when {
        isSitting -> playerSpeedNorm * runSpeedMps * 0.62f
        else -> playerSpeedNorm * runSpeedMps
      }

    val nearBots = ArrayList<PositionalFootstepActor>(4)
    for (ped in pedestrians) {
      if (ped.reactionState == NpcReactionState.KNOCKED_DOWN || ped.drivingVehicleId != null) continue
      val dSq = (ped.x - camPos.x) * (ped.x - camPos.x) + (ped.z - camPos.z) * (ped.z - camPos.z)
      if (dSq > 32f * 32f) continue
      val spd = hypot(ped.vx, ped.vz)
      if (spd < 0.25f) continue
      nearBots +=
        PositionalFootstepActor(
          id = ped.id,
          x = ped.x,
          y = ped.y,
          z = ped.z,
          speed = spd,
          runSpeed = 4.0f,
          isCrouching = ped.sitProgress > 0.35f,
        )
    }

    val nearVehs = ArrayList<PositionalVehicleActor>(4)
    for (car in vehicles) {
      if (car === activeCar) continue
      val spd = abs(car.forwardSpeed)
      if (spd < 0.8f) continue
      val dSq = (car.x - camPos.x) * (car.x - camPos.x) + (car.z - camPos.z) * (car.z - camPos.z)
      if (dSq > 82f * 82f) continue
      nearVehs +=
        PositionalVehicleActor(
          id = car.id,
          x = car.x,
          y = car.y,
          z = car.z,
          speed = spd,
          maxSpeed = car.maxSpeed.coerceAtLeast(10f),
        )
    }

    return AudioFrameState(
      isPlaying = activePlay,
      listenerX = camPos.x,
      listenerY = camPos.y,
      listenerZ = camPos.z,
      listenerRightX = rightX,
      listenerRightZ = rightZ,
      playerOnGround = isGrounded && dropPhase == DropPhase.GROUND && activeParkour == null,
      playerInWater = isSwimming,
      playerInVehicle = activeCar != null,
      playerCrouching = isSitting,
      playerSpeed = playerSpeedMps,
      playerRunSpeed = runSpeedMps,
      activeVehicleSpeed = if (activeCar != null) abs(activeCar.forwardSpeed) else 0f,
      activeVehicleMaxSpeed = activeCar?.maxSpeed?.coerceAtLeast(10f) ?: 24f,
      insideHouse = currentInsideHouse != null,
      isDaytime = timePreset == TimeOfDayPreset.DAYLIGHT || timePreset == TimeOfDayPreset.SUNSET,
      nearbyBots = nearBots,
      nearbyVehicles = nearVehs,
    )
  }

  @Synchronized
  fun resetToSpawn() {
    dropPhase = DropPhase.GROUND
    isSkydiveDiving = false
    skydiveDiveBlend = 0f
    skydiveSmokePuffs.clear()
    planeActiveInSky = false
    activeVehicle = null
    activeBoat = null
    activeCarjack = null
    ejectedNpcs.clear()
    bulletProjectiles.clear()
    hitSparks.clear()
    glooWalls.clear()
    resetPoliceSystem()
    playerReserveGlooWalls = 2
    isHoldingGlooWall = false
    isSwimming = false
    isSitting = false
    isScoped = false
    input.sprintHeld = false
    input.autoSprint = false
    mapAutoSprintTarget = null
    playerTrailHistory.clear()
    playerTrailHistory += Pair(world.playerSpawnX, world.playerSpawnZ)
    sitProgress = 0f
    activeAttackMove = null
    attackTimerSec = 0f
    activeParkour = null
    nearbyParkourCandidate = null
    nearbyParkourLabel = null
    activeLandingReaction = null
    landingReactionTimerSec = 0f
    airborneFallNorm = 0f
    jumpAnimNorm = 0f
    jumpVelYNorm = 0f
    turnBankNorm = 0f
    airborneLaunchVx = 0f
    airborneLaunchVz = 0f
    camLandingDipY = 0f
    camImpactShake = 0f
    lastFootstepStrikeIndex = Int.MIN_VALUE
    playerX = world.playerSpawnX
    playerY = computeGroundHeight(world.playerSpawnX, world.playerSpawnZ, 0f)
    playerZ = world.playerSpawnZ
    airPeakY = playerY
    airStartY = playerY
    playerYawRad = world.playerSpawnYaw
    camYawRad = normalizeAngleRad(playerYawRad + PI.toFloat())
    camPitchRad = CAM_THIRD_PERSON_DEFAULT_PITCH_RAD
    vehicles.forEachIndexed { idx, v ->
      val sp = world.vehicleSpawns[idx]
      v.x = sp.x
      v.z = sp.z
      v.y = TerrainHeightfield.elevationAt(sp.x, sp.z).coerceAtLeast(0f)
      v.yawRad = sp.yawRad
      v.isAiTraffic = sp.isAiTraffic
      v.driverBotId = null
      v.waypointIndex = sp.loopRouteIndex
      v.forwardSpeed = 0f
      v.lateralSpeed = 0f
    }
    boats.forEachIndexed { idx, b ->
      val sp = world.boatSpawns[idx]
      b.x = sp.x
      b.z = sp.z
      b.yawRad = sp.yawRad
      b.isAiCruise = sp.isAiCruise
      b.routeAngle = sp.routePhase
      b.forwardSpeed = 0f
      b.lateralSpeed = 0f
      b.wakeIntensity = 0f
    }
    isBagOpen = false
    bagItems.clear()
    playerVestLevel = 0
    playerVestDurability = 0f
    playerHelmetLevel = 0
    playerHelmetDurability = 0f
    playerReserveAmmo = 60
    playerAttachmentTier = 0
    autoPickupCooldownSec = 0f
    interactiveDoors.forEach {
      it.isOpen = false
      it.openProgress = 0f
    }
    nearbyDoor = null
    nearbyLootLabel = null
    matchStarterWeapons.clear()
    recomputeOwnedWeaponsFromPurchasedAndBag()
    populateHouseLoot()
    pedestrians.forEachIndexed { idx, p ->
      val sp = world.pedestrianSpawns[idx]
      p.x = sp.waypoints.first().first
      p.z = sp.waypoints.first().second
      p.y = computeGroundHeight(p.x, p.z, 0f)
      p.hp = p.maxHp
      p.isFriend = false
      p.sitProgress = 0f
      p.isHostileTarget = false
      p.hitReactZone = HitZone.NONE
      p.hitReactTimerSec = 0f
      p.reactionState = NpcReactionState.STROLLING
      p.fallProgress = 0f
      p.armsUpNorm = 0f
      p.attackMove = null
      p.vx = 0f
      p.vz = 0f
      p.drivingVehicleId = null
      p.healTimerSec = 0f
      p.glooWallCooldownSec = 0f
      p.coverTimerSec = 0f
      p.targetEnemyBotId = null
      p.targetPlayer = false
      p.targetLootUid = null
      p.botMedkits = if (sp.isRivalFighter) 2 else 0
      p.botGlooWalls = if (sp.isRivalFighter) 2 else 1
      p.botBagCount = if (sp.isRivalFighter) 3 else 0
      p.botMode = BotTacticalMode.ROAMING
      p.weapon = sp.rivalWeapon
      p.vestLevel = sp.vestLevel
      p.vestDurability =
        when (sp.vestLevel) {
          4 -> LootItemKind.VEST_LV4.maxDurability
          3 -> LootItemKind.VEST_LV3.maxDurability
          else -> 0f
        }
      p.helmetLevel = sp.helmetLevel
      p.helmetDurability =
        when (sp.helmetLevel) {
          4 -> LootItemKind.HELMET_LV4.maxDurability
          3 -> LootItemKind.HELMET_LV3.maxDurability
          else -> 0f
        }
    }
  }

  private fun resetRivalFightersForMatch() {
    pedestrians.forEachIndexed { idx, p ->
      val sp = world.pedestrianSpawns[idx]
      p.x = sp.waypoints.first().first
      p.z = sp.waypoints.first().second
      p.y = computeGroundHeight(p.x, p.z, 0f)
      p.hp = p.maxHp
      p.isFriend = false
      p.reactionState = NpcReactionState.STROLLING
      p.fallProgress = 0f
      p.armsUpNorm = 0f
      p.sitProgress = 0f
      p.attackMove = null
      p.vx = 0f
      p.vz = 0f
      p.isHostileTarget = false
      p.drivingVehicleId = null
      p.healTimerSec = 0f
      p.glooWallCooldownSec = 0f
      p.coverTimerSec = 0f
      p.targetEnemyBotId = null
      p.targetPlayer = false
      p.targetLootUid = null
      p.botMedkits = if (sp.isRivalFighter) 2 else 0
      p.botGlooWalls = if (sp.isRivalFighter) 2 else 1
      p.botBagCount = if (sp.isRivalFighter) 3 else 0
      p.botMode = BotTacticalMode.ROAMING
      p.weapon = sp.rivalWeapon
      p.vestLevel = sp.vestLevel
      p.vestDurability =
        when (sp.vestLevel) {
          4 -> LootItemKind.VEST_LV4.maxDurability
          3 -> LootItemKind.VEST_LV3.maxDurability
          else -> 0f
        }
      p.helmetLevel = sp.helmetLevel
      p.helmetDurability =
        when (sp.helmetLevel) {
          4 -> LootItemKind.HELMET_LV4.maxDurability
          3 -> LootItemKind.HELMET_LV3.maxDurability
          else -> 0f
        }
    }
  }

  private fun populateHouseLoot() {
    worldLootItems.clear()
    spawnedModularLootIds.clear()
    val gunCycle =
      listOf(
        LootItemKind.GUN_AK47,
        LootItemKind.GUN_HK_G3,
        LootItemKind.GUN_RPK_16,
        LootItemKind.GUN_M60,
        LootItemKind.GUN_MP5,
        LootItemKind.GUN_MP40,
        LootItemKind.GUN_PP19_BIZON,
        LootItemKind.GUN_SUBMACHINE_GUN,
        LootItemKind.GUN_TOMMY_GUN,
        LootItemKind.GUN_TACTICAL_TOMMY,
        LootItemKind.GUN_CLASSIC,
      )
    val vestCycle = listOf(LootItemKind.VEST_LV3, LootItemKind.VEST_LV4)
    val helmCycle = listOf(LootItemKind.HELMET_LV3, LootItemKind.HELMET_LV4)

    world.houses.forEachIndexed { idx, h ->
      val cx = h.centerX
      val cz = h.centerZ
      // 1F interior open spots clear of central sofa/table/stairs
      spawnLootSafely(gunCycle[idx % gunCycle.size], cx + 0.1f, cz + 1.8f, 0.4f, h.id)
      spawnLootSafely(LootItemKind.MEDKIT, cx + 0.2f, cz - 2.1f, 0.4f, h.id)
      spawnLootSafely(LootItemKind.COIN, cx - 0.1f, cz + 0.2f, 0.4f, h.id)
      spawnLootSafely(LootItemKind.GLOO_WALL, cx - 2.2f, cz - 1.9f, 0.4f, h.id)
      spawnLootSafely(vestCycle[idx % vestCycle.size], cx + 2.4f, cz - 2.2f, 0.4f, h.id)
      spawnLootSafely(helmCycle[(idx + 1) % helmCycle.size], cx + 2.4f, cz + 2.1f, 0.4f, h.id)
      spawnLootSafely(LootItemKind.AMMO_PACK, cx - 1.6f, cz + 1.5f, 0.4f, h.id)
      when (idx % 3) {
        0 -> spawnLootSafely(LootItemKind.ATTACHMENT_OPTIC, cx + 1.6f, cz - 0.4f, 0.4f, h.id)
        1 -> spawnLootSafely(LootItemKind.FRAG_GRENADE, cx + 1.6f, cz - 0.4f, 0.4f, h.id)
        else -> spawnLootSafely(LootItemKind.EVENT_TOKEN, cx + 1.6f, cz - 0.4f, 0.4f, h.id)
      }

      // 2F & Rooftop premium loot for multi-story houses
      if (h.floors >= 2) {
        val rareGun =
          when (idx % 4) {
            0 -> LootItemKind.GUN_M60
            1 -> LootItemKind.GUN_AK47
            2 -> LootItemKind.GUN_RPK_16
            else -> LootItemKind.GUN_HK_G3
          }
        spawnLootSafely(rareGun, cx - 0.8f, cz - 2.4f, 3.8f, h.id)
        spawnLootSafely(LootItemKind.VEST_LV4, cx - 1.2f, cz + 2.2f, 3.8f, h.id)
        spawnLootSafely(LootItemKind.COIN, cx - 2.8f, cz + 1.8f, 3.8f, h.id)
        spawnLootSafely(LootItemKind.ATTACHMENT_OPTIC, cx + 0.8f, cz - 1.8f, 3.8f, h.id)
        if (h.hasRooftop) {
          spawnLootSafely(LootItemKind.HELMET_LV4, cx + 1.4f, cz + 0.4f, 7.2f, h.id)
          spawnLootSafely(LootItemKind.MEDKIT, cx + 1.4f, cz - 1.4f, 7.2f, h.id)
          spawnLootSafely(LootItemKind.EVENT_TOKEN, cx - 0.8f, cz + 1.4f, 7.2f, h.id)
        }
      }
    }
    // Rich multi-floor loot inside Sewing Factory & Abandoned Factory (1F, 2F Office/Armory & 3F Catwalk)
    for (b in world.glbBuildings) {
      when (b.id) {
        "factory_sewing" -> {
          val sx = b.x
          val sz = b.z
          val by = b.y - 0.14f
          // 1F Sewing Hall loot strictly inside 2x GLB footprint X=[-11.10,+5.66], Z=[-14.46,+9.54]
          spawnLootSafely(LootItemKind.GUN_AK47, sx - 2.4f, sz + 4.8f, by + 0.45f, b.id)
          spawnLootSafely(LootItemKind.GUN_TOMMY_GUN, sx + 2.2f, sz - 1.6f, by + 0.45f, b.id)
          spawnLootSafely(LootItemKind.MEDKIT, sx - 3.6f, sz - 2.8f, by + 0.45f, b.id)
          spawnLootSafely(LootItemKind.MEDKIT, sx + 1.6f, sz + 5.6f, by + 0.45f, b.id)
          spawnLootSafely(LootItemKind.VEST_LV3, sx - 4.8f, sz + 1.2f, by + 0.45f, b.id)
          spawnLootSafely(LootItemKind.HELMET_LV3, sx + 2.4f, sz - 9.6f, by + 0.45f, b.id)
          spawnLootSafely(LootItemKind.AMMO_PACK, sx - 0.8f, sz - 6.4f, by + 0.45f, b.id)
          spawnLootSafely(LootItemKind.GLOO_WALL, sx + 1.8f, sz + 2.8f, by + 0.45f, b.id)
          spawnLootSafely(LootItemKind.FRAG_GRENADE, sx - 6.8f, sz - 10.4f, by + 0.45f, b.id)
          spawnLootSafely(LootItemKind.COIN, sx - 2.0f, sz + 0.4f, by + 0.45f, b.id)

          // 2F Floor high-tier loot (aligned to 2x GLB 2F level y=by+5.54m)
          spawnLootSafely(LootItemKind.GUN_RPK_16, sx - 1.2f, sz - 4.4f, by + 5.75f, b.id)
          spawnLootSafely(LootItemKind.GUN_MP5, sx - 4.0f, sz + 5.2f, by + 5.75f, b.id)
          spawnLootSafely(LootItemKind.VEST_LV4, sx + 1.6f, sz + 5.2f, by + 5.75f, b.id)
          spawnLootSafely(LootItemKind.HELMET_LV4, sx - 3.6f, sz - 10.4f, by + 5.75f, b.id)
          spawnLootSafely(LootItemKind.MEDKIT, sx - 0.8f, sz + 2.4f, by + 5.75f, b.id)
          spawnLootSafely(LootItemKind.AMMO_PACK, sx + 2.4f, sz - 10.0f, by + 5.75f, b.id)
          spawnLootSafely(LootItemKind.ATTACHMENT_OPTIC, sx - 4.4f, sz - 1.2f, by + 5.75f, b.id)
          spawnLootSafely(LootItemKind.GLOO_WALL, sx + 0.4f, sz + 6.0f, by + 5.75f, b.id)

          // 3F Upper Deck elite loot (aligned to 2x GLB 3F level y=by+10.54m)
          spawnLootSafely(LootItemKind.GUN_HK_G3, sx - 2.8f, sz - 10.4f, by + 10.75f, b.id)
          spawnLootSafely(LootItemKind.MEDKIT, sx + 1.6f, sz - 10.4f, by + 10.75f, b.id)
          spawnLootSafely(LootItemKind.AMMO_PACK, sx - 4.4f, sz + 3.6f, by + 10.75f, b.id)
          spawnLootSafely(LootItemKind.COIN, sx - 1.2f, sz + 4.4f, by + 10.75f, b.id)
        }
        "factory_abandoned" -> {
          val ax = b.x
          val az = b.z
          val by = b.y - 0.14f
          // 1F Abandoned Main Hall & West Annex loot (2x GLB footprint X=[-29.6,+29.6], Z=[-11.0,+11.0])
          spawnLootSafely(LootItemKind.GUN_TACTICAL_TOMMY, ax + 7.2f, az - 3.2f, by + 0.45f, b.id)
          spawnLootSafely(LootItemKind.GUN_MP40, ax - 19.6f, az + 0.4f, by + 0.45f, b.id)
          spawnLootSafely(LootItemKind.GUN_PP19_BIZON, ax - 15.6f, az - 5.6f, by + 0.45f, b.id)
          spawnLootSafely(LootItemKind.MEDKIT, ax + 0.4f, az - 5.6f, by + 0.45f, b.id)
          spawnLootSafely(LootItemKind.MEDKIT, ax - 22.8f, az + 6.4f, by + 0.45f, b.id)
          spawnLootSafely(LootItemKind.VEST_LV3, ax + 15.2f, az - 2.4f, by + 0.45f, b.id)
          spawnLootSafely(LootItemKind.HELMET_LV3, ax - 10.4f, az - 2.8f, by + 0.45f, b.id)
          spawnLootSafely(LootItemKind.AMMO_PACK, ax + 3.6f, az + 0.4f, by + 0.45f, b.id)
          spawnLootSafely(LootItemKind.GLOO_WALL, ax - 16.4f, az + 6.8f, by + 0.45f, b.id)
          spawnLootSafely(LootItemKind.FRAG_GRENADE, ax + 23.6f, az - 2.8f, by + 0.45f, b.id)

          // 2F Gallery & 2F Armory Vault elite loot (aligned to 2x GLB 2F level y=by+6.64m)
          spawnLootSafely(LootItemKind.GUN_M60, ax - 4.8f, az - 4.8f, by + 6.85f, b.id)
          spawnLootSafely(LootItemKind.GUN_CLASSIC, ax - 20.4f, az + 6.0f, by + 6.85f, b.id)
          spawnLootSafely(LootItemKind.VEST_LV4, ax - 16.4f, az + 6.0f, by + 6.85f, b.id)
          spawnLootSafely(LootItemKind.HELMET_LV4, ax - 24.4f, az + 5.6f, by + 6.85f, b.id)
          spawnLootSafely(LootItemKind.MEDKIT, ax + 5.6f, az - 4.4f, by + 6.85f, b.id)
          spawnLootSafely(LootItemKind.AMMO_PACK, ax - 13.6f, az - 4.8f, by + 6.85f, b.id)
          spawnLootSafely(LootItemKind.ATTACHMENT_OPTIC, ax - 20.0f, az - 4.8f, by + 6.85f, b.id)
          spawnLootSafely(LootItemKind.COIN, ax + 0.8f, az - 1.6f, by + 6.85f, b.id)
        }
        "glb_low_poly_city_v2" -> {
          val cx = b.x
          val cz = b.z
          // Street & building-interior loot spread across 2x West Low Poly City (X=[-700..-280], Z=[-208..+208])
          spawnLootSafely(LootItemKind.GUN_AK47, cx - 70f, cz - 56f, 0.35f, b.id)
          spawnLootSafely(LootItemKind.GUN_M60, cx + 64f, cz - 60f, 0.35f, b.id)
          spawnLootSafely(LootItemKind.GUN_SUBMACHINE_GUN, cx - 80f, cz + 64f, 0.35f, b.id)
          spawnLootSafely(LootItemKind.GUN_MP5, cx + 72f, cz + 56f, 0.35f, b.id)
          spawnLootSafely(LootItemKind.GUN_HK_G3, cx, cz - 116f, 0.35f, b.id)
          spawnLootSafely(LootItemKind.MEDKIT, cx - 36f, cz + 8f, 0.35f, b.id)
          spawnLootSafely(LootItemKind.MEDKIT, cx + 96f, cz + 12f, 0.35f, b.id)
          spawnLootSafely(LootItemKind.VEST_LV3, cx - 110f, cz - 16f, 0.35f, b.id)
          spawnLootSafely(LootItemKind.HELMET_LV3, cx + 36f, cz + 112f, 0.35f, b.id)
          spawnLootSafely(LootItemKind.AMMO_PACK, cx - 8f, cz - 20f, 0.35f, b.id)
          spawnLootSafely(LootItemKind.GLOO_WALL, cx + 104f, cz - 108f, 0.35f, b.id)
          spawnLootSafely(LootItemKind.FRAG_GRENADE, cx - 128f, cz + 108f, 0.35f, b.id)
        }
        "glb_pack_15_building" -> {
          val cx = b.x
          val cz = b.z
          // Street, courtyard & building-interior loot spread across 2x East 15 Building Town (X=[+291..+489], Z=[-112..+112])
          spawnLootSafely(LootItemKind.GUN_TOMMY_GUN, cx - 44f, cz - 44f, 0.35f, b.id)
          spawnLootSafely(LootItemKind.GUN_TACTICAL_TOMMY, cx + 44f, cz - 40f, 0.35f, b.id)
          spawnLootSafely(LootItemKind.GUN_PP19_BIZON, cx - 48f, cz + 44f, 0.35f, b.id)
          spawnLootSafely(LootItemKind.GUN_MP40, cx + 48f, cz + 44f, 0.35f, b.id)
          spawnLootSafely(LootItemKind.GUN_RPK_16, cx, cz - 72f, 0.35f, b.id)
          spawnLootSafely(LootItemKind.MEDKIT, cx - 20f, cz, 0.35f, b.id)
          spawnLootSafely(LootItemKind.MEDKIT, cx + 32f, cz + 16f, 0.35f, b.id)
          spawnLootSafely(LootItemKind.VEST_LV4, cx - 64f, cz - 8f, 0.35f, b.id)
          spawnLootSafely(LootItemKind.HELMET_LV4, cx + 64f, cz + 8f, 0.35f, b.id)
          spawnLootSafely(LootItemKind.AMMO_PACK, cx, cz + 36f, 0.35f, b.id)
          spawnLootSafely(LootItemKind.GLOO_WALL, cx - 28f, cz + 72f, 0.35f, b.id)
          spawnLootSafely(LootItemKind.COIN, cx + 24f, cz - 60f, 0.35f, b.id)
        }
        else -> {
          if (b.id.startsWith("glb_house_") && b.id !in replacedGlbHouseIds) {
            val hIdx = (b.id.hashCode() and 0x7fffffff)
            val cx = b.x
            val cz = b.z
            spawnLootSafely(gunCycle[hIdx % gunCycle.size], cx + 2.2f, cz + 1.8f, 0.4f, b.id)
            spawnLootSafely(LootItemKind.MEDKIT, cx - 2.4f, cz - 1.6f, 0.4f, b.id)
            spawnLootSafely(LootItemKind.COIN, cx + 1.4f, cz - 3.0f, 0.4f, b.id)
            spawnLootSafely(vestCycle[hIdx % vestCycle.size], cx + 3.2f, cz - 2.4f, 0.4f, b.id)
            spawnLootSafely(helmCycle[(hIdx + 1) % helmCycle.size], cx - 3.0f, cz + 2.6f, 0.4f, b.id)
            spawnLootSafely(LootItemKind.AMMO_PACK, cx, cz + 3.4f, 0.4f, b.id)
            when (hIdx % 3) {
              0 -> spawnLootSafely(LootItemKind.GLOO_WALL, cx - 1.2f, cz - 3.2f, 0.4f, b.id)
              1 -> spawnLootSafely(LootItemKind.FRAG_GRENADE, cx - 1.2f, cz - 3.2f, 0.4f, b.id)
              else -> spawnLootSafely(LootItemKind.ATTACHMENT_OPTIC, cx - 1.2f, cz - 3.2f, 0.4f, b.id)
            }
          }
        }
      }
    }

    // Showcase pickups near central plaza featuring all 11 new 3D GLB guns
    spawnLootSafely(LootItemKind.GUN_AK47, -10f, 12f, 0.5f, null)
    spawnLootSafely(LootItemKind.GUN_HK_G3, -6f, 12f, 0.5f, null)
    spawnLootSafely(LootItemKind.GUN_RPK_16, -2f, 12f, 0.5f, null)
    spawnLootSafely(LootItemKind.GUN_M60, 2f, 12f, 0.5f, null)
    spawnLootSafely(LootItemKind.GUN_MP5, 6f, 12f, 0.5f, null)
    spawnLootSafely(LootItemKind.GUN_MP40, 10f, 12f, 0.5f, null)
    spawnLootSafely(LootItemKind.GUN_PP19_BIZON, -8f, 16f, 0.5f, null)
    spawnLootSafely(LootItemKind.GUN_SUBMACHINE_GUN, -4f, 16f, 0.5f, null)
    spawnLootSafely(LootItemKind.GUN_TOMMY_GUN, 0f, 16f, 0.5f, null)
    spawnLootSafely(LootItemKind.GUN_TACTICAL_TOMMY, 4f, 16f, 0.5f, null)
    spawnLootSafely(LootItemKind.GUN_CLASSIC, 8f, 16f, 0.5f, null)

    spawnModularHouseLoot()
  }

  private fun initModularHousesForMap() {
    val dedicated = ModularHouseSystem.placeHousesForWorld(world, activeMapId)
    val upgraded =
      ModularHouseSystem.upgradeExistingGlbHousesToModular(
        world = world,
        mapId = activeMapId,
        existingModularHouses = dedicated,
        lootSeqStart = 500,
      )
    replacedGlbHouseIds = upgraded.mapTo(HashSet(upgraded.size)) { it.instanceId }
    modularHouses = if (upgraded.isEmpty()) dedicated else dedicated + upgraded
    activeModularHouseIds.clear()
    spawnedModularLootIds.clear()
    rebuildActiveModularState()
    updateModularHouseStreaming()
  }

  private fun updateModularHouseStreaming() {
    if (modularHouses.isEmpty()) return
    if (ModularHouseSystem.updateStreaming(modularHouses, activeModularHouseIds, playerX, playerZ)) {
      rebuildActiveModularState()
    }
  }

  private fun rebuildActiveModularState() {
    val activeList =
      if (activeModularHouseIds.isEmpty()) emptyList()
      else modularHouses.filter { it.instanceId in activeModularHouseIds }
    activeModularHouses = activeList
    if (activeList.isEmpty()) {
      activeAabbColliders = world.aabbColliders
    } else {
      val extraCount = activeList.sumOf { it.colliders.size }
      val merged = ArrayList<AabbCollider>(world.aabbColliders.size + extraCount)
      merged.addAll(world.aabbColliders)
      for (h in activeList) {
        merged.addAll(h.colliders)
      }
      activeAabbColliders = merged
    }
  }

  internal fun modularHouseContaining(
    x: Float,
    z: Float,
    y: Float? = null,
  ): ModularHouseSystem.PlacedModularHouse? {
    for (h in modularHouses) {
      if (x in (h.centerX - h.halfW)..(h.centerX + h.halfW) &&
        z in (h.centerZ - h.halfD)..(h.centerZ + h.halfD)
      ) {
        if (y == null || y in (h.baseY - 0.5f)..(h.baseY + h.height + 1.5f)) {
          return h
        }
      }
    }
    return null
  }

  private fun spawnModularHouseLoot() {
    for (h in modularHouses) {
      for (lp in h.lootPoints) {
        if (!spawnedModularLootIds.add(lp.uid)) continue
        val floorY =
          ModularHouseSystem.downwardRaycastGroundY(listOf(h), lp.x, lp.z, lp.y + 0.35f)
            ?: computeGroundHeight(lp.x, lp.z, lp.y + 0.35f)
        worldLootItems +=
          WorldLootItem(
            uid = "loot_${++lootUidSeq}",
            kind = lp.lootKind,
            x = lp.x,
            y = max(lp.y, floorY),
            z = lp.z,
            houseId = h.instanceId,
          )
      }
    }
  }

  private fun spawnLootSafely(
    kind: LootItemKind,
    desiredX: Float,
    desiredZ: Float,
    targetCurY: Float,
    houseId: String?,
  ) {
    val candidates =
      listOf(
        Pair(desiredX, desiredZ),
        Pair(desiredX + 0.9f, desiredZ),
        Pair(desiredX - 0.9f, desiredZ),
        Pair(desiredX, desiredZ + 0.9f),
        Pair(desiredX, desiredZ - 0.9f),
      )
    var finalX = desiredX
    var finalZ = desiredZ
    for ((px, pz) in candidates) {
      val elev = computeGroundHeight(px, pz, targetCurY)
      if (!isPointBlockedBySolidAabb(px, pz, elev + 0.25f, elev + 1.45f, 0.36f)) {
        finalX = px
        finalZ = pz
        break
      }
    }
    val elev = computeGroundHeight(finalX, finalZ, targetCurY)
    worldLootItems +=
      WorldLootItem(
        uid = "loot_${++lootUidSeq}",
        kind = kind,
        x = finalX,
        y = elev,
        z = finalZ,
        houseId = houseId,
      )
  }

  private fun dropRivalLoot(ped: PedestrianRuntimeState) {
    spawnLootSafely(LootItemKind.COIN, ped.x - 0.6f, ped.z + 0.4f, ped.y + 0.5f, null)
    spawnLootSafely(LootItemKind.MEDKIT, ped.x + 0.6f, ped.z - 0.4f, ped.y + 0.5f, null)
    spawnLootSafely(LootItemKind.AMMO_PACK, ped.x + 0.4f, ped.z + 0.6f, ped.y + 0.5f, null)
    if (ped.botGlooWalls > 0) {
      spawnLootSafely(LootItemKind.GLOO_WALL, ped.x - 0.5f, ped.z - 0.5f, ped.y + 0.5f, null)
    }
    val weaponLoot = LootItemKind.entries.firstOrNull { it.weapon == ped.weapon }
    if (weaponLoot != null) {
      spawnLootSafely(weaponLoot, ped.x, ped.z + 0.8f, ped.y + 0.5f, null)
    }
  }

  private fun priorityKeyForLoot(category: LootCategory): String =
    when (category) {
      LootCategory.WEAPON -> "WEAPONS"
      LootCategory.AMMO -> "AMMO"
      LootCategory.VEST, LootCategory.HELMET -> "ARMOR"
      LootCategory.ATTACHMENT -> "ATTACHMENTS"
      LootCategory.MEDICAL -> "MEDKITS"
      LootCategory.GRENADE -> "GRENADES"
      LootCategory.GLOO_WALL -> "SPECIAL"
      LootCategory.CURRENCY, LootCategory.EVENT_ITEM -> "EVENT"
    }

  private fun isAutoPickupEnabledFor(category: LootCategory): Boolean =
    when (category) {
      LootCategory.WEAPON -> input.autoPickupWeapons
      LootCategory.AMMO -> input.autoPickupAmmo
      LootCategory.VEST, LootCategory.HELMET -> input.autoPickupArmor
      LootCategory.ATTACHMENT -> input.autoPickupAttachments
      LootCategory.MEDICAL -> input.autoPickupMedkits
      LootCategory.GRENADE -> input.autoPickupGrenades
      LootCategory.GLOO_WALL -> input.autoPickupSpecialEquipments
      LootCategory.CURRENCY, LootCategory.EVENT_ITEM -> input.autoPickupEventItems
    }

  private fun stepWorldLootAutoPickup(dt: Float) {
    if (bagFullBannerCooldownSec > 0f) {
      bagFullBannerCooldownSec = max(0f, bagFullBannerCooldownSec - dt)
    }
    if (input.autoPickupFastMode) {
      autoPickupCooldownSec = 0f
    } else if (autoPickupCooldownSec > 0f) {
      autoPickupCooldownSec = max(0f, autoPickupCooldownSec - dt)
    }

    val pickupRadius = if (input.autoPickupFastMode) 1.60f else 1.18f
    val pickupStepDelaySec = if (input.autoPickupFastMode) 0f else 0.36f
    val priorityOrder = input.autoPickupPriorityOrder
    var nearLabel: String? = null

    val candidates = mutableListOf<Pair<WorldLootItem, Int>>()
    for (item in worldLootItems) {
      if (item.pickupCooldownSec > 0f) {
        item.pickupCooldownSec = max(0f, item.pickupCooldownSec - dt)
      }
      val dist = CollisionSolver.distXZ(playerX, playerZ, item.x, item.z)
      if (abs(item.y - playerY) > 1.55f) continue

      if (dist <= pickupRadius && item.pickupCooldownSec <= 0f) {
        val key = priorityKeyForLoot(item.kind.category)
        val pIdx = priorityOrder.indexOf(key).let { if (it >= 0) it else 99 }
        candidates += Pair(item, pIdx)
      } else if (dist <= 2.25f && item.pickupCooldownSec <= 0f) {
        nearLabel =
          when {
            !isAutoPickupEnabledFor(item.kind.category) ->
              "AUTO PICKUP OFF · ${item.kind.displayName}"
            bagItems.size >= MAX_BAG_SLOTS && item.kind.category != LootCategory.CURRENCY && item.kind.category != LootCategory.EVENT_ITEM && item.kind.category != LootCategory.AMMO ->
              "BAG FULL · REMOVE ITEM FOR ${item.kind.shortLabel}"
            else -> "AUTO-PICKUP: ${item.kind.displayName}"
          }
      }
    }

    candidates.sortBy { it.second }
    for ((item, _) in candidates) {
      if (autoPickupCooldownSec > 0f) {
        if (nearLabel == null) nearLabel = "PICKING UP: ${item.kind.displayName}"
        break
      }
      if (!isAutoPickupEnabledFor(item.kind.category)) {
        if (nearLabel == null) nearLabel = "AUTO PICKUP OFF · ${item.kind.displayName}"
        continue
      }

      var picked = false
      when (item.kind.category) {
        LootCategory.CURRENCY, LootCategory.EVENT_ITEM -> {
          playerCash += item.kind.coinValue
          hitSparks += HitSparkState(item.x, item.y + 0.45f, item.z, floatArrayOf(1.0f, 0.85f, 0.22f))
          onCombatSfx?.invoke(CombatSfxEvent.CASH)
          val msg =
            if (item.kind.category == LootCategory.EVENT_ITEM) {
              "EVENT ITEM +$${item.kind.coinValue} PICKED UP"
            } else {
              "+$${item.kind.coinValue} COIN PICKED UP"
            }
          showBanner(msg)
          onEconomyChanged?.invoke()
          picked = true
        }
        LootCategory.AMMO -> {
          val maxAmmo = input.autoPickupAmmoLimit.coerceIn(30, 240)
          if (playerReserveAmmo < maxAmmo) {
            playerReserveAmmo = min(maxAmmo, playerReserveAmmo + 30)
            if (input.autoPickupAutoReloadOnAmmo && equippedWeapon != WeaponType.FISTS) {
              weaponMagAmmo[equippedWeapon] = effectiveMagazineSize(equippedWeapon)
            }
            hitSparks += HitSparkState(item.x, item.y + 0.45f, item.z, floatArrayOf(0.95f, 0.78f, 0.25f))
            onCombatSfx?.invoke(CombatSfxEvent.CASH)
            showBanner("AUTO-LOOT: AMMO ($playerReserveAmmo/$maxAmmo)")
            picked = true
          } else {
            nearLabel = "AMMO FULL ($playerReserveAmmo/$maxAmmo)"
          }
        }
        LootCategory.ATTACHMENT -> {
          if (playerAttachmentTier < 3) {
            playerAttachmentTier++
            hitSparks += HitSparkState(item.x, item.y + 0.50f, item.z, floatArrayOf(0.32f, 0.92f, 0.85f))
            onCombatSfx?.invoke(CombatSfxEvent.FRIEND)
            showBanner("ATTACHMENT TIER $playerAttachmentTier EQUIPPED")
            picked = true
          } else if (bagItems.size < MAX_BAG_SLOTS) {
            bagItems.add(BagItem("bag_${++lootUidSeq}", item.kind))
            onCombatSfx?.invoke(CombatSfxEvent.FRIEND)
            showBanner("AUTO-LOOT: ${item.kind.displayName}")
            picked = true
          }
        }
        LootCategory.GRENADE -> {
          if (playerReserveFragGrenades < 6) {
            playerReserveFragGrenades++
            hitSparks += HitSparkState(item.x, item.y + 0.45f, item.z, floatArrayOf(0.96f, 0.38f, 0.24f))
            onCombatSfx?.invoke(CombatSfxEvent.KICK)
            showBanner("AUTO-LOOT: FRAG GRENADE ($playerReserveFragGrenades/6)")
            picked = true
          } else {
            nearLabel = "GRENADES FULL ($playerReserveFragGrenades/6)"
          }
        }
        LootCategory.VEST -> {
          val lvl = item.kind.armorLevel
          val maxDur = item.kind.maxDurability
          if (lvl > playerVestLevel || (lvl == playerVestLevel && playerVestDurability < maxDur * 0.85f)) {
            playerVestLevel = lvl
            playerVestDurability = maxDur
            hitSparks += HitSparkState(item.x, item.y + 0.55f, item.z, floatArrayOf(0.24f, 0.90f, 1.0f))
            onCombatSfx?.invoke(CombatSfxEvent.FRIEND)
            showBanner("AUTO-EQUIPPED ${item.kind.displayName}")
            picked = true
          } else if (bagItems.size < MAX_BAG_SLOTS) {
            bagItems.add(BagItem("bag_${++lootUidSeq}", item.kind, maxDur))
            onCombatSfx?.invoke(CombatSfxEvent.CASH)
            showBanner("LOOTED ${item.kind.displayName} (${bagItems.size}/$MAX_BAG_SLOTS)")
            picked = true
          }
        }
        LootCategory.HELMET -> {
          val lvl = item.kind.armorLevel
          val maxDur = item.kind.maxDurability
          if (lvl > playerHelmetLevel || (lvl == playerHelmetLevel && playerHelmetDurability < maxDur * 0.85f)) {
            playerHelmetLevel = lvl
            playerHelmetDurability = maxDur
            hitSparks += HitSparkState(item.x, item.y + 0.55f, item.z, floatArrayOf(1.0f, 0.80f, 0.24f))
            onCombatSfx?.invoke(CombatSfxEvent.FRIEND)
            showBanner("AUTO-EQUIPPED ${item.kind.displayName}")
            picked = true
          } else if (bagItems.size < MAX_BAG_SLOTS) {
            bagItems.add(BagItem("bag_${++lootUidSeq}", item.kind, maxDur))
            onCombatSfx?.invoke(CombatSfxEvent.CASH)
            showBanner("LOOTED ${item.kind.displayName} (${bagItems.size}/$MAX_BAG_SLOTS)")
            picked = true
          }
        }
        LootCategory.MEDICAL -> {
          val curMeds = bagItems.count { it.kind == LootItemKind.MEDKIT }
          val medCap = input.autoPickupMaxMedkits.coerceIn(1, MAX_BAG_SLOTS)
          if (curMeds >= medCap) {
            nearLabel = "MED KITS CAP ($curMeds/$medCap)"
          } else if (bagItems.size < MAX_BAG_SLOTS) {
            bagItems.add(BagItem("bag_${++lootUidSeq}", item.kind))
            onCombatSfx?.invoke(CombatSfxEvent.FRIEND)
            showBanner("AUTO-LOOT: MEDKIT (${curMeds + 1}/$medCap)")
            picked = true
          }
        }
        LootCategory.GLOO_WALL -> {
          if (bagItems.size < MAX_BAG_SLOTS) {
            bagItems.add(BagItem("bag_${++lootUidSeq}", item.kind))
            onCombatSfx?.invoke(CombatSfxEvent.CLIMB)
            showBanner("AUTO-LOOT: GLOO WALL (${bagItems.size}/$MAX_BAG_SLOTS)")
            picked = true
          }
        }
        LootCategory.WEAPON -> {
          val weapon = item.kind.weapon
          if (bagItems.size < MAX_BAG_SLOTS && weapon != null) {
            bagItems.add(BagItem("bag_${++lootUidSeq}", item.kind))
            ownedWeapons += weapon
            if (equippedWeapon == WeaponType.FISTS || item.kind.modelAssetPath != null) {
              equippedWeapon = weapon
              applyWorldWeaponModelToArmory(item.kind.modelAssetPath)
            }
            syncWeaponSlots(weapon)
            hitSparks += HitSparkState(item.x, item.y + 0.45f, item.z, floatArrayOf(0.28f, 0.92f, 0.72f))
            onCombatSfx?.invoke(CombatSfxEvent.CASH)
            showBanner("AUTO-LOOT: ${item.kind.displayName} (${bagItems.size}/$MAX_BAG_SLOTS)")
            picked = true
          }
        }
      }

      if (picked) {
        worldLootItems.remove(item)
        if (pickupStepDelaySec > 0f) {
          autoPickupCooldownSec = pickupStepDelaySec
          break
        }
      } else if (bagItems.size >= MAX_BAG_SLOTS && nearLabel == null) {
        nearLabel = "BAG FULL · OPEN BAG TO REMOVE (${item.kind.shortLabel})"
        if (bagFullBannerCooldownSec <= 0f) {
          bagFullBannerCooldownSec = 2.4f
          showBanner("BAG FULL ($MAX_BAG_SLOTS/$MAX_BAG_SLOTS) · REMOVE ITEM")
        }
      }
    }
    nearbyLootLabel = nearLabel
  }

  internal fun rivalDisplayName(ped: PedestrianRuntimeState): String {
    if (!ped.isRivalFighter) {
      return if (ped.isBraveDefender) "BAYSIDE GUARD" else "BOT ${ped.id.takeLast(4).uppercase()}"
    }
    return when {
      ped.id.contains("1") -> "RIVAL VIPER"
      ped.id.contains("2") -> "RIVAL KOBRA"
      ped.id.contains("3") -> "RIVAL STRIKER"
      ped.id.contains("4") -> "RIVAL DRAKE"
      ped.id.contains("5") -> "RIVAL PHANTOM"
      ped.id.contains("market") -> "BAZAAR RAIDER"
      ped.id.contains("bazaar") -> "BAZAAR GHOST"
      ped.id.contains("sierra") -> "SIERRA HAWK"
      ped.id.contains("emerald") -> "EMERALD TITAN"
      ped.id.contains("canyon") -> "CANYON RANGER"
      ped.id.contains("atoll") -> "ATOLL CORSAIR"
      else -> "RIVAL ${ped.id.takeLast(2).uppercase()}"
    }
  }

  private fun ensureLiveSpectatedTarget() {
    val current =
      pedestrians.firstOrNull { it.id == spectatedKillerPedId && it.reactionState != NpcReactionState.KNOCKED_DOWN }
        ?: policeOfficers.firstOrNull { it.id == spectatedKillerPedId && it.reactionState != NpcReactionState.KNOCKED_DOWN }
    if (current != null) return
    val fallback =
      pedestrians
        .filter { it.isRivalFighter && it.reactionState != NpcReactionState.KNOCKED_DOWN && !it.isFriend }
        .minByOrNull { CollisionSolver.distXZ(playerX, playerZ, it.x, it.z) }
        ?: pedestrians
          .filter { it.reactionState != NpcReactionState.KNOCKED_DOWN && !it.isFriend }
          .minByOrNull { CollisionSolver.distXZ(playerX, playerZ, it.x, it.z) }
    spectatedKillerPedId = fallback?.id
  }

  private fun awardMatchCoinsIfNeeded(isEliminated: Boolean, isVictory: Boolean = false) {
    if (matchCoinsAwarded) return
    matchCoinsAwarded = true
    val kos = (npcDefeatedCount - matchStartKoCount).coerceAtLeast(0)
    val survivalBonus = (matchElapsedSec * 3.0f).toInt().coerceIn(if (isEliminated || isVictory) 60 else 40, 260)
    val baseFinish =
      when {
        isVictory -> 250
        isEliminated -> 110
        else -> 75
      }
    val totalReward = baseFinish + survivalBonus + (kos * 85)
    playerCash += totalReward
    lastMatchCoinsEarned = totalReward
    onEconomyChanged?.invoke()
  }

  private fun triggerMatchVictory() {
    if (isMatchWon || isPlayerEliminated) return
    isMatchWon = true
    isPlayerKnockedDown = false
    isPaused = false
    isBagOpen = false
    isGunShopOpen = false
    isStyleShopOpen = false
    isScoped = false
    activeAttackMove = null
    activeCarjack = null
    activeParkour = null
    activePoliceCapture = null
    input.moveX = 0f
    input.moveY = 0f
    input.sprintHeld = false
    input.autoSprint = false
    playerSpeedNorm = 0f
    activeVehicle?.let {
      it.forwardSpeed = 0f
      it.lateralSpeed = 0f
    }
    activeBoat?.let {
      it.forwardSpeed = 0f
      it.lateralSpeed = 0f
    }
    awardMatchCoinsIfNeeded(isEliminated = false, isVictory = true)
    onCombatSfx?.invoke(CombatSfxEvent.FRIEND)
    onCombatSfx?.invoke(CombatSfxEvent.CASH)
    showBanner("WINNER! #1 / ${pedestrians.size + 1} · +$lastMatchCoinsEarned COINS")
  }

  private fun triggerPlayerElimination() {
    if (isPlayerEliminated || isMatchWon) return
    isPlayerKnockedDown = false
    playerHealth = 0f
    isPlayerEliminated = true
    revivingFriendId = null
    reviveElapsedSec = 0f
    allyRevivingPlayerId = null
    allyRevivingPlayerName = null
    allyReviveElapsedSec = 0f
    isSpectatingKiller = false
    isScoped = false
    input.autoSprint = false
    isPaused = false
    isBagOpen = false
    isGunShopOpen = false
    isStyleShopOpen = false
    activeAttackMove = null
    activeCarjack = null
    activeParkour = null
    activePoliceCapture = null
    policeChaseActive = false
    policeNearestDistMeters = 0
    policeDispatchDelaySec = 0f
    isPoliceDispatchPending = false
    policeSearchBlinkSec = 0f
    policeBackupSpawnTimerSec = 0f
    playerFallProgress = 0.08f
    wantedLevel = 0

    val directKiller =
      lastAttackerPedId?.let { id ->
        pedestrians.firstOrNull { it.id == id && it.reactionState != NpcReactionState.KNOCKED_DOWN }
          ?: policeOfficers.firstOrNull { it.id == id && it.reactionState != NpcReactionState.KNOCKED_DOWN }
      }
    val resolvedKiller =
      directKiller
        ?: pedestrians
          .filter { it.isRivalFighter && it.reactionState != NpcReactionState.KNOCKED_DOWN && !it.isFriend }
          .minByOrNull { CollisionSolver.distXZ(playerX, playerZ, it.x, it.z) }
        ?: pedestrians
          .filter { it.reactionState != NpcReactionState.KNOCKED_DOWN && !it.isFriend }
          .minByOrNull { CollisionSolver.distXZ(playerX, playerZ, it.x, it.z) }

    spectatedKillerPedId = resolvedKiller?.id
    eliminatedByName =
      lastAttackerName
        ?: resolvedKiller?.let { if (it.isPoliceOfficer) "VICE POLICE OFFICER" else rivalDisplayName(it) }
        ?: "RIVAL FIGHTER"
    eliminatedByWeapon = if (lastAttackerName != null) lastAttackerWeapon else (resolvedKiller?.weapon ?: WeaponType.FISTS)

    awardMatchCoinsIfNeeded(isEliminated = true)
    onCombatSfx?.invoke(CombatSfxEvent.KICK)
    showBanner("ELIMINATED BY $eliminatedByName · +$lastMatchCoinsEarned COINS")
  }

  internal fun applyIncomingDamageToPlayer(
    rawDamage: Float,
    hitZone: HitZone,
    attackerId: String? = null,
    attackerName: String? = null,
    attackerWeapon: WeaponType = WeaponType.FISTS,
    armorPenetration: Float = 0f,
  ) {
    if (isPlayerEliminated) return
    if (attackerName != null) {
      lastAttackerPedId = attackerId
      lastAttackerName = attackerName
      lastAttackerWeapon = attackerWeapon
      lastAttackerTimerSec = 12f
    }
    var finalDmg = rawDamage
    val penMitigation = (1f - armorPenetration.coerceIn(0f, 0.75f))
    if (hitZone == HitZone.HEAD && playerHelmetLevel >= 3 && playerHelmetDurability > 0f) {
      val absorb = (if (playerHelmetLevel >= 4) 0.55f else 0.40f) * penMitigation
      finalDmg = rawDamage * (1f - absorb)
      playerHelmetDurability = max(0f, playerHelmetDurability - rawDamage * 0.55f)
      if (playerHelmetDurability <= 0f) {
        playerHelmetLevel = 0
        showBanner("HELMET DESTROYED!")
      }
    } else if (playerVestLevel >= 3 && playerVestDurability > 0f) {
      val absorb = (if (playerVestLevel >= 4) 0.58f else 0.42f) * penMitigation
      finalDmg = rawDamage * (1f - absorb)
      playerVestDurability = max(0f, playerVestDurability - rawDamage * 0.60f)
      if (playerVestDurability <= 0f) {
        playerVestLevel = 0
        showBanner("VEST DESTROYED!")
      }
    }
    playerHealth = max(0f, playerHealth - finalDmg)
    regenCooldownSec = 5.0f
  }

  internal fun hasLineOfSight(
    x1: Float,
    y1: Float,
    z1: Float,
    x2: Float,
    y2: Float,
    z2: Float,
  ): Boolean {
    val dx = x2 - x1
    val dy = y2 - y1
    val dz = z2 - z1
    val distXZ = hypot(dx, dz).coerceAtLeast(1e-4f)
    if (distXZ > MAX_COMBAT_RANGE_M) return false
    val dist3D = hypot(distXZ, dy).coerceAtLeast(1e-4f)
    val rdx3 = dx / dist3D
    val rdy3 = dy / dist3D
    val rdz3 = dz / dist3D
    val midY = (y1 + y2) * 0.5f
    val tMin = 0.1f.coerceAtMost(dist3D * 0.5f)
    for (box in activeAabbColliders) {
      if (box.tag.contains("Sofa") || box.tag.contains("Table") || box.tag.contains("Bench")) continue
      val t =
        intersectRayAabb3D(
          x1,
          y1,
          z1,
          rdx3,
          rdy3,
          rdz3,
          box.minX,
          box.minY,
          box.minZ,
          box.maxX,
          box.maxY,
          box.maxZ,
          tMin,
          dist3D,
        )
      if (t != null) {
        return false
      }
    }
    for (wall in glooWalls) {
      if (wall.hp <= 0f) continue
      if (midY !in wall.y..(wall.y + 2.3f)) continue
      if (intersectSegmentGlooWall(x1, z1, x2, z2, wall) != null) {
        return false
      }
    }
    // Check terrain ridges / hills blocking direct line of sight
    if (distXZ > 6f) {
      for (i in 1..4) {
        val t = i / 5f
        val sx = x1 + dx * t
        val sz = z1 + dz * t
        val sy = y1 + (y2 - y1) * t
        if (TerrainHeightfield.elevationAt(sx, sz) > sy + 0.30f) {
          return false
        }
      }
    }
    return true
  }

  @Synchronized
  fun snapshotHud(isMuted: Boolean): HudSnapshot {
    val boat = activeBoat
    val car = activeVehicle
    val carjack = activeCarjack
    val speedMs =
      when {
        dropPhase == DropPhase.AIRPLANE -> 40f
        dropPhase == DropPhase.FREEFALL -> abs(playerVelY)
        dropPhase == DropPhase.PARACHUTE -> hypot(horizVelX, horizVelZ)
        boat != null -> hypot(boat.forwardSpeed, boat.lateralSpeed)
        car != null -> hypot(car.forwardSpeed, car.lateralSpeed)
        playerSpeedNorm > 0.1f ->
          if (isSwimming) {
            if (input.sprintHeld || input.autoSprint) 5.2f else 3.4f
          } else if (playerSpeedNorm >= 0.8f) {
            currentBaseSprintSpeedMps()
          } else {
            currentWalkSpeedMps() * (playerSpeedNorm / 0.55f).coerceIn(0f, 1.2f)
          }
        else -> 0f
      }
    val kmh = (speedMs * 3.6f).toInt()
    val districtName =
      when (activeMapId) {
        GameMapId.INDIA ->
          when {
            playerX in -710f..-270f && playerZ in -218f..218f -> "LOW POLY CITY"
            playerX in 282f..498f && playerZ in -120f..120f -> "15 BUILDING TOWN"
            hypot(playerX - 58f, playerZ - 108f) < 20f -> "SEWING FACTORY"
            hypot(playerX - 106f, playerZ - 108f) < 32f -> "ABANDONED FACTORY"
            playerX in 38f..146f && playerZ in 88f..136f -> "FACTORY INDUSTRIAL ZONE"
            hypot(playerX - 63.8f, playerZ - 62.2f) < 16f -> "CITY HOSPITAL · HELIPAD"
            hypot(playerX - 103.4f, playerZ - 65.4f) < 15f -> "CITY POLICE STATION"
            hypot(playerX - 96.8f, playerZ - 29.8f) < 14f -> "CITY FOUNTAIN PLAZA"
            hypot(playerX - 82f, playerZ - 44f) < 42f -> "METRO CITY AREA"
            hypot(playerX + 52f, playerZ + 196f) < 48f -> "KASHMIR (Observatory)"
            hypot(playerX + 122f, playerZ + 138f) < 42f -> "JAIPUR (Hangar)"
            hypot(playerX + 48f, playerZ + 134f) < 38f -> "TAJ MAHAL · AGRA"
            hypot(playerX - 18f, playerZ + 104f) < 38f -> "DELHI (Peak)"
            hypot(playerX + 138f, playerZ + 48f) < 36f -> "GUJARAT (Shipyard)"
            hypot(playerX + 118f, playerZ - 10f) < 40f -> "MUMBAI (Clock Tower)"
            hypot(playerX - 66f, playerZ + 58f) < 42f -> "KOLKATA (Mill)"
            hypot(playerX - 178f, playerZ + 92f) < 58f -> "ASSAM (Cape Town)"
            hypot(playerX + 46f, playerZ - 108f) < 42f -> "BENGALURU (Factory)"
            hypot(playerX + 54f, playerZ - 206f) < 38f -> "KANYAKUMARI (Mars)"
            hypot(playerX + 172f, playerZ - 124f) < 34f -> "LAKSHADWEEP ISLANDS"
            hypot(playerX - 166f, playerZ - 148f) < 48f -> "ANDAMAN (Sentosa)"
            hypot(playerX - 2f, playerZ + 2f) < 44f -> "LUCKNOW (Bimasakti)"
            else -> "BHARAT 3D LAND"
          }
        GameMapId.NEXTERA ->
          when {
            playerX in -710f..-270f && playerZ in -218f..218f -> "LOW POLY CITY"
            playerX in 282f..498f && playerZ in -120f..120f -> "15 BUILDING TOWN"
            hypot(playerX - 104f, playerZ + 26f) < 20f -> "SEWING FACTORY"
            hypot(playerX - 150f, playerZ + 26f) < 32f -> "ABANDONED FACTORY"
            playerX in 84f..188f && playerZ in -46f..0f -> "FACTORY INDUSTRIAL ZONE"
            hypot(playerX - 49.8f, playerZ - 108.2f) < 16f -> "CITY HOSPITAL · HELIPAD"
            hypot(playerX - 89.4f, playerZ - 111.4f) < 15f -> "CITY POLICE STATION"
            hypot(playerX - 82.8f, playerZ - 75.8f) < 14f -> "CITY FOUNTAIN PLAZA"
            hypot(playerX - 68f, playerZ - 90f) < 42f -> "METRO CITY AREA"
            hypot(playerX + 18f, playerZ + 180f) < 76f -> "INTELLECT CENTER"
            hypot(playerX + 218f, playerZ - 6f) < 44f -> "TURBINE"
            hypot(playerX + 178f, playerZ + 80f) < 52f -> "MUSEUM"
            hypot(playerX + 158f, playerZ - 168f) < 58f -> "GRAV LABS"
            hypot(playerX + 66f, playerZ - 152f) < 42f -> "PLAZARIA"
            hypot(playerX - 24f, playerZ - 172f) < 48f -> "DECA SQUARE"
            hypot(playerX - 154f, playerZ - 148f) < 48f -> "MUD SITE"
            hypot(playerX - 76f, playerZ - 14f) < 44f -> "ZIPWAY"
            hypot(playerX - 188f, playerZ - 22f) < 56f -> "RUST TOWN"
            hypot(playerX - 172f, playerZ + 68f) < 48f -> "MORTAR RUINS"
            hypot(playerX - 116f, playerZ + 148f) < 44f -> "TWIN BRIDGE"
            hypot(playerX + 72f, playerZ - 6f) < 62f -> "FARMTOPIA"
            else -> "NEXTERA ISLAND"
          }
      }

    val zone =
      when {
        dropPhase == DropPhase.AIRPLANE -> "AIR FORCE ONE · ${planeTimerSec.toInt().coerceAtLeast(0)}s"
        dropPhase == DropPhase.FREEFALL && isSkydiveDiving -> "SKYDIVING · HEAD-FIRST DIVE"
        dropPhase == DropPhase.FREEFALL -> "SKYDIVING · AIR GLIDE"
        dropPhase == DropPhase.PARACHUTE -> "PARACHUTE GLIDE"
        carjack != null -> "CARJACKING ${carjack.targetName.uppercase()}"
        isScoped -> "SCOPE ZOOM · ${equippedWeapon.displayName}"
        boat != null -> "$districtName WATERS"
        isSwimming -> "SWIMMING · $districtName"
        isSitting -> "SITTING · CHILL MODE"
        nearbyGunShop -> "VICE ARMS · GUN SHOP"
        nearbyMarketStallLabel != null ->
          if (activeMapId == GameMapId.INDIA) "BHARAT BAZAAR · ${nearbyMarketStallLabel!!.uppercase()}"
          else "FARMTOPIA · ${nearbyMarketStallLabel!!.uppercase()}"
        currentInsideHouse != null -> {
          val floorTag =
            when {
              currentInsideHouse!!.hasRooftop && playerY >= 6.4f -> " · ROOFTOP"
              currentInsideHouse!!.floors >= 2 && playerY >= 2.6f -> " · 2F UPSTAIRS"
              else -> ""
            }
          "INSIDE ${currentInsideHouse!!.name.uppercase()}$floorTag"
        }
        CollisionSolver.isOnBridge(playerX, playerZ) ->
          if (activeMapId == GameMapId.INDIA) "SILIGURI ASSAM BRIDGE"
          else if (playerX < -140f && playerZ in -42f..50f) "TURBINE RED BRIDGE"
          else "INTELLECT MOAT BRIDGE"
        CollisionSolver.isOnPierOrDock(playerX, playerZ) ->
          if (activeMapId == GameMapId.INDIA) "MUMBAI GATEWAY PIER" else "GRAV LABS MARINA PIER"
        activeMapId == GameMapId.INDIA && CollisionSolver.distXZ(playerX, playerZ, -42f, -176f) < 22f ->
          "KASHMIR HIMALAYAN FALLS"
        activeMapId == GameMapId.INDIA && CollisionSolver.distXZ(playerX, playerZ, 192f, -56f) < 22f ->
          "KAZIRANGA ASSAM FALLS"
        activeMapId == GameMapId.NEXTERA && CollisionSolver.distXZ(playerX, playerZ, -48f, -118f) < 22f ->
          "INTELLECT MOAT FALLS"
        activeMapId == GameMapId.NEXTERA && CollisionSolver.distXZ(playerX, playerZ, -196f, -12f) < 20f ->
          "TURBINE COVE FALLS"
        else -> districtName
      }

    val panicCount =
      pedestrians.count {
        it.reactionState == NpcReactionState.FLEEING || it.reactionState == NpcReactionState.HANDS_UP_FLINCH
      }
    val friends = pedestrians.filter { it.isFriend }
    val groundElev = computeGroundHeight(playerX, playerZ, playerY)

    val vestMax =
      when (playerVestLevel) {
        4 -> LootItemKind.VEST_LV4.maxDurability.toInt()
        3 -> LootItemKind.VEST_LV3.maxDurability.toInt()
        else -> 0
      }
    val helmMax =
      when (playerHelmetLevel) {
        4 -> LootItemKind.HELMET_LV4.maxDurability.toInt()
        3 -> LootItemKind.HELMET_LV3.maxDurability.toInt()
        else -> 0
      }

    val spectatedPed =
      if (isPlayerEliminated && isSpectatingKiller) {
        pedestrians.firstOrNull { it.id == spectatedKillerPedId }
          ?: policeOfficers.firstOrNull { it.id == spectatedKillerPedId }
      } else {
        null
      }

    return HudSnapshot(
      isPlaying = isPlaying,
      isPaused = isPaused,
      isGunShopOpen = isGunShopOpen,
      heroPresetIndex = heroPresetIndex,
      heroPresetName = HERO_PRESETS.getOrNull(heroPresetIndex)?.first ?: "VICE HERO",
      selectedHeroModel = selectedHeroModel,
      activeMapId = activeMapId,
      lobbyDropZone = lobbyDropZone,
      indiaDropZone = indiaDropZone,
      mapDropTitle =
        when (activeMapId) {
          GameMapId.INDIA -> indiaDropZone.title
          GameMapId.NEXTERA -> lobbyDropZone.title
        },
      mapDropSubtitle =
        when (activeMapId) {
          GameMapId.INDIA -> indiaDropZone.subtitle
          GameMapId.NEXTERA -> lobbyDropZone.subtitle
        },
      lobbySquadMembers = lobbySquadMembers.toList(),
      isDriving = car != null || boat != null,
      isDrivingBoat = boat != null,
      isSwimming = isSwimming,
      isSitting = isSitting || sitProgress > 0.35f,
      isProne = isProne || proneProgress > 0.35f,
      isScoped = isScoped,
      isCarjacking = carjack != null,
      carjackTargetName = carjack?.targetName,
      dropPhase = dropPhase,
      isSkydiveDiving = isSkydiveDiving && dropPhase == DropPhase.FREEFALL,
      planeCountdownSec = kotlin.math.ceil(planeTimerSec.toDouble()).toInt().coerceAtLeast(0),
      altitudeMeters = max(0f, playerY - groundElev).toInt(),
      planeX = planeX,
      planeZ = planeZ,
      planeYawRad = planeYawRad,
      planeActiveInSky = planeActiveInSky,
      matchElapsedSec = matchElapsedSec.toInt().coerceAtLeast(0),
      safeZoneStage = safeZoneStage,
      playerHealth = playerHealth.toInt(),
      playerMaxHealth = PLAYER_MAX_HP.toInt(),
      playerCash = playerCash,
      wantedLevel = wantedLevel,
      equippedWeapon = equippedWeapon,
      ownedWeapons = ownedWeapons.toSet(),
      primarySlotWeapon = primarySlotWeapon,
      primarySlotAmmo = primarySlotWeapon?.let { currentMagAmmo(it) } ?: 0,
      primarySlotMaxAmmo = primarySlotWeapon?.let { effectiveMagazineSize(it) } ?: 0,
      secondarySlotWeapon = secondarySlotWeapon,
      secondarySlotAmmo = secondarySlotWeapon?.let { currentMagAmmo(it) } ?: 0,
      secondarySlotMaxAmmo = secondarySlotWeapon?.let { effectiveMagazineSize(it) } ?: 0,
      reserveAmmo = playerReserveAmmo,
      activeWeaponSlotIndex = activeWeaponSlotIndex(),
      activeAttackMove = activeAttackMove,
      activeParkourType = activeParkour?.type,
      nearbyParkourLabel = nearbyParkourLabel,
      activeLandingReaction = activeLandingReaction,
      lastHitBanner = lastHitBanner,
      nearbyGunShop = nearbyGunShop,
      nearbyFriendCandidateId = nearbyFriendCandidate?.id,
      friendCount = friends.size,
      panickingNpcCount = panicCount,
      npcDefeatedCount = npcDefeatedCount,
      playerX = playerX,
      playerZ = playerZ,
      playerYawRad = playerYawRad,
      cameraYawRad = camYawRad,
      speedKmh = kmh,
      isSprinting = car == null && boat == null && (input.sprintHeld || input.autoSprint) && playerSpeedNorm > 0.6f,
      isAutoSprinting = car == null && boat == null && input.autoSprint,
      isDrifting = car?.isDrifting == true,
      isVehicleBoosting = car?.isBoosting == true,
      vehicleNitroNorm = ((car?.nitroFuel ?: 100f) / 100f).coerceIn(0f, 1f),
      vehicleHp = (car?.health ?: 100f).toInt().coerceIn(0, 100),
      vehicleGearLabel =
        when {
          car == null -> "N"
          car.forwardSpeed < -0.6f -> "R"
          abs(car.forwardSpeed) < 0.6f -> "N"
          else -> {
            val ratio = (abs(car.forwardSpeed) / car.maxSpeed.coerceAtLeast(1f))
            when {
              ratio < 0.25f -> "1"
              ratio < 0.50f -> "2"
              ratio < 0.75f -> "3"
              ratio < 0.98f -> "4"
              else -> "5"
            }
          }
        },
      vehicleHornActive = (car?.hornTimerSec ?: 0f) > 0f,
      activeVehicleName = boat?.displayName ?: car?.displayName,
      nearbyVehicleName = nearbyVehicle?.displayName,
      nearbyVehicleOccupied = nearbyVehicle?.isAiTraffic == true || nearbyVehicle?.driverBotId != null,
      nearbyBoatName = nearbyBoat?.displayName,
      nearbyBoatOccupied = nearbyBoat?.isAiCruise == true,
      insideHouseName = currentInsideHouse?.name,
      zoneName = zone,
      timePreset = timePreset,
      cameraMode = cameraMode,
      isMuted = isMuted,
      vehiclesMapPos = vehicles.map { Triple(it.id, it.x, it.z) },
      boatsMapPos = boats.map { Triple(it.id, it.x, it.z) },
      pedestriansMapPos =
        pedestrians
          .filter {
            it.reactionState != NpcReactionState.KNOCKED_DOWN &&
              !it.isFriend &&
              !it.isRivalFighter &&
              hypot(it.x - playerX, it.z - playerZ) <= MAX_COMBAT_RANGE_M
          }
          .map {
            Triple(
              it.x,
              it.z,
              it.reactionState == NpcReactionState.FLEEING || it.reactionState == NpcReactionState.HANDS_UP_FLINCH,
            )
          },
      friendsMapPos = friends.map { Pair(it.x, it.z) },
      gunShopMapPos = world.gunShopCenter,
      isBagOpen = isBagOpen,
      bagItems = bagItems.toList(),
      bagCapacity = MAX_BAG_SLOTS,
      isBagFull = bagItems.size >= MAX_BAG_SLOTS,
      medkitCount = bagItems.count { it.kind == LootItemKind.MEDKIT },
      vestLevel = playerVestLevel,
      vestDurability = playerVestDurability.toInt(),
      vestMaxDurability = vestMax,
      helmetLevel = playerHelmetLevel,
      helmetDurability = playerHelmetDurability.toInt(),
      helmetMaxDurability = helmMax,
      nearbyLootLabel = nearbyLootLabel,
      nearbyDoorId = nearbyDoor?.id,
      nearbyDoorLabel = nearbyDoor?.label,
      nearbyDoorIsOpen = nearbyDoor?.isOpen ?: false,
      lootMapPos = worldLootItems.map { Triple(it.x, it.z, it.kind.category) },
      modularHousesMapPos =
        modularHouses.map {
          ModularHouseMapPin(
            id = it.instanceId,
            name = it.name,
            x = it.centerX,
            z = it.centerZ,
            width = it.width,
            depth = it.depth,
            quarters = it.quarters,
            floors = it.floors,
          )
        },
      rivalsMapPos =
        pedestrians
          .filter {
            (it.isRivalFighter || it.weapon != WeaponType.FISTS) &&
              it.reactionState != NpcReactionState.KNOCKED_DOWN &&
              !it.isFriend &&
              hypot(it.x - playerX, it.z - playerZ) <= MAX_COMBAT_RANGE_M
          }
          .map { Pair(it.x, it.z) },
      isPlayerEliminated = isPlayerEliminated,
      isMatchWon = isMatchWon,
      totalMatchPlayers = pedestrians.size + 1,
      isSpectatingKiller = isSpectatingKiller,
      eliminatedByName = eliminatedByName,
      eliminatedByWeapon = eliminatedByWeapon,
      spectatingTargetName =
        if (spectatedPed?.isPoliceOfficer == true) "VICE POLICE OFFICER"
        else spectatedPed?.let { rivalDisplayName(it) } ?: eliminatedByName,
      spectatingTargetHp = spectatedPed?.hp?.toInt() ?: 0,
      spectatingTargetWeapon = spectatedPed?.weapon ?: eliminatedByWeapon,
      lastMatchCoinsEarned = lastMatchCoinsEarned,
      isStyleShopOpen = isStyleShopOpen,
      equippedCloth = equippedCloth,
      ownedCloths = ownedCloths.toSet(),
      equippedHair = equippedHair,
      ownedHairs = ownedHairs.toSet(),
      equippedPants = equippedPants,
      ownedPants = ownedPants.toSet(),
      equippedGunSkin = equippedGunSkin,
      ownedGunSkins = ownedGunSkins.toSet(),
      equippedCarSkin = equippedCarSkin,
      ownedCarSkins = ownedCarSkins.toSet(),
      weatherMode = livingWorld.weatherMode,
      autoWeatherCycle = livingWorld.autoWeatherCycle,
      rainIntensity = livingWorld.rainIntensity,
      lightningFlash = livingWorld.lightningFlash,
      nearbyMarketStallLabel = nearbyMarketStallLabel,
      marketBotSummary = null,
      trainMapPos = if (world.railwayLoopWaypoints.size >= 2) Pair(livingWorld.trainState.x, livingWorld.trainState.z) else null,
      helicoptersMapPos = livingWorld.helicopters.map { Pair(it.x, it.z) },
      marketMapPos = world.marketCenter,
      waterfallMapPos = world.waterfallCenter,
      atollMapPos = world.atollCenter,
      glooWallCount = currentGlooWallCount(),
      isHoldingGlooWall = isHoldingGlooWall && currentGlooWallCount() > 0 && canActOnFootCombat() && !isSwimming,
      glooWallsMapPos = glooWalls.map { Pair(it.x, it.z) },
      aliveBotsCount = pedestrians.count { !it.isFriend && it.reactionState != NpcReactionState.KNOCKED_DOWN },
      policeStationMapPos = world.policeStationCenter,
      policeChaseActive = false,
      policeNearestDistMeters = 0,
      policeCarsMapPos = emptyList(),
      policeOfficersMapPos = emptyList(),
      isBeingArrestedByPolice = false,
      wantedDispatchPending = false,
      wantedDispatchRemainingSec = 0,
      wantedStarsBlinking = false,
      speedMps = speedMs,
      maxSprintSpeedMps = currentBaseSprintSpeedMps(),
      distanceRunMeters = distanceRunMeters,
      gridCoordLabel = "${currentGridCellLabel()} · $districtName",
      stillInCabinCount = stillInCabinCount.coerceAtLeast(if (dropPhase == DropPhase.AIRPLANE) 1 else 0),
      camPosX = camPos.x,
      camPosY = camPos.y,
      camPosZ = camPos.z,
      camLookAtX = camLookAt.x,
      camLookAtY = camLookAt.y,
      camLookAtZ = camLookAt.z,
      camFovDeg = camFovDeg,
      activeLaunchEvent = activeLaunchEvent,
      launchEventTimerSec = launchEventTimerSec,
      dropIntroPhase = dropIntroPhase,
      dropIntroProgress = dropIntroProgress,
      dropIntroElapsedSec = dropIntroElapsedSec,
      planeRouteStartX = planeRouteStartX,
      planeRouteStartZ = planeRouteStartZ,
      planeRouteEndX = planeRouteEndX,
      planeRouteEndZ = planeRouteEndZ,
      vehicleCameraMode = vehicleCameraMode,
      skillKellyEnabled = skillKellyEnabled,
      skillAlokEnabled = skillAlokEnabled,
      skillJosephEnabled = skillJosephEnabled,
      safeZoneCenterX = safeZoneCenterX,
      safeZoneCenterZ = safeZoneCenterZ,
      safeZoneRadius = safeZoneRadius,
      playerInsideSafeZone = hypot(playerX - safeZoneCenterX, playerZ - safeZoneCenterZ) <= safeZoneRadius,
      mapAutoSprintTarget = mapAutoSprintTarget,
      playerTrailMapPos = playerTrailHistory.toList(),
      magazineAmmo = currentMagAmmo(),
      magazineMax = effectiveMagazineSize(equippedWeapon),
      isReloading = isReloading,
      reloadProgress = if (isReloading) (reloadElapsedSec / reloadTotalSec).coerceIn(0f, 1f) else 0f,
      fragGrenadeCount = playerReserveFragGrenades,
      isHoldingFragGrenade = isHoldingFragGrenade && playerReserveFragGrenades > 0 && canActOnFootCombat() && !isSwimming,
      isThrowingGrenade = grenadeThrowAnimTimerSec > 0f,
      selectedSingleThrowableIsFrag = selectedSingleThrowableIsFrag,
      skillKellyCooldownSec = skillKellyCooldownSec,
      skillAlokActiveSec = skillAlokActiveSec,
      skillAlokCooldownSec = skillAlokCooldownSec,
      skillJosephCooldownSec = skillJosephCooldownSec,
      lastHitmarkerTimerSec = hitmarkerFlashSec,
      lastHitDamage = lastHitDamage,
      lastHitZone = lastHitZone,
      lastHitArmorAbsorbed = lastHitArmorAbsorbed,
      playerDamageDealt = playerDamageDealt,
      lastKillFeedText = lastKillFeedText,
      lastKillFeedTimerSec = lastKillFeedTimerSec,
      lastKillWasHeadshot = lastKillWasHeadshot,
      killCrestTimerSec = killCrestTimerSec,
      killCrestDurationSec = killCrestDurationSec,
      killCrestWasHeadshot = killCrestWasHeadshot,
      killCrestSeq = killCrestSeq,
      killCrestTargetName = killCrestTargetName,
      damagePopups =
        activeDamagePopups.map { popup ->
          val progress = (popup.ageSec / popup.durationSec).coerceIn(0f, 1f)
          val riseMeters = progress * 0.65f
          val (sx, sy) = projectWorldToScreenNorm(popup.worldX, popup.worldY + riseMeters, popup.worldZ)
          FloatingDamagePopup(
            id = popup.id,
            amount = popup.amount,
            isHeadshot = popup.isHeadshot,
            armorAbsorbed = popup.armorAbsorbed,
            isKillBlow = popup.isKillBlow,
            screenXNorm = (sx + popup.jitterX).coerceIn(0.08f, 0.92f),
            screenYNorm = (sy - progress * 0.045f).coerceIn(0.10f, 0.84f),
            progress = progress,
          )
        },
      gunshotAlertsMapPos = gunshotAlertMarkers.map { Pair(it.x, it.z) },
      scoreboardRows = buildScoreboardRows(),
      smartQuickMessageHint = computeSmartQuickMessageHint(),
      nearbyKnockedFriendId = nearbyKnockedFriendId,
      nearbyKnockedFriendName = nearbyKnockedFriendName,
      isRevivingFriend = revivingFriendId != null,
      revivingFriendName = nearbyKnockedFriendName ?: lobbySquadMembers.firstOrNull()?.name,
      reviveProgress = if (revivingFriendId != null) (reviveElapsedSec / reviveDurationSec).coerceIn(0f, 1f) else 0f,
      reviveRemainingSec =
        if (revivingFriendId != null) kotlin.math.ceil((reviveDurationSec - reviveElapsedSec).coerceAtLeast(0f).toDouble()).toInt()
        else 0,
      isPlayerKnockedDown = isPlayerKnockedDown,
      playerKnockBleedoutSec = kotlin.math.ceil(playerKnockBleedoutSec.coerceAtLeast(0f).toDouble()).toInt(),
      playerBeingRevivedByName = allyRevivingPlayerName,
      playerBeingRevivedRemainingSec =
        if (allyRevivingPlayerId != null) kotlin.math.ceil((reviveDurationSec - allyReviveElapsedSec).coerceAtLeast(0f).toDouble()).toInt()
        else 0,
      playerBeingRevivedProgress =
        if (allyRevivingPlayerId != null) (allyReviveElapsedSec / reviveDurationSec).coerceIn(0f, 1f)
        else 0f,
      crosshairOnTarget = crosshairOnTarget,
      crosshairOnHead = crosshairOnHead,
      armoryState = armoryState,
      armoryModifiers = activeArmoryModifiers,
      playerDiamonds = armoryState.playerDiamonds,
      showGunInLobby = armoryState.showGunInLobby,
      showGunOnProfile = armoryState.showGunOnProfile,
      activeEmoteType = activeEmoteType,
      selectedEmoteType = selectedEmoteType,
      equippedWeaponModelAsset = equippedWeaponModelAssetPath(),
    )
  }

  private fun buildScoreboardRows(): List<ScoreboardRow> {
    val rows = mutableListOf<ScoreboardRow>()
    val localName = HERO_PRESETS.getOrNull(heroPresetIndex)?.first ?: "YOU"
    rows +=
      ScoreboardRow(
        name = localName,
        isLocalPlayer = true,
        isSquad = true,
        kills = npcDefeatedCount,
        damage = playerDamageDealt,
        isAlive = !isPlayerEliminated && !isPlayerKnockedDown,
      )
    lobbySquadMembers.take(3).forEachIndexed { idx, mate ->
      val mateKnocked =
        if (mate.isRemoteP2P) remotePlayerPoses[mate.id]?.isKnocked == true
        else pedestrians.firstOrNull { it.isFriend && it.friendSlot == idx }?.reactionState == NpcReactionState.KNOCKED_DOWN
      rows +=
        ScoreboardRow(
          name = mate.name,
          isLocalPlayer = false,
          isSquad = true,
          kills = 0,
          damage = 0,
          isAlive = !mateKnocked,
        )
    }
    pedestrians
      .filter { it.isRivalFighter }
      .take(4)
      .forEach { rival ->
        rows +=
          ScoreboardRow(
            name = rivalDisplayName(rival),
            isLocalPlayer = false,
            isSquad = false,
            kills = if (rival.reactionState == NpcReactionState.KNOCKED_DOWN) 0 else 1,
            damage = ((100f - rival.hp).coerceAtLeast(0f)).toInt(),
            isAlive = rival.reactionState != NpcReactionState.KNOCKED_DOWN,
          )
      }
    return rows
  }

  private fun computeSmartQuickMessageHint(): String {
    val insideZone = hypot(playerX - safeZoneCenterX, playerZ - safeZoneCenterZ) <= safeZoneRadius
    val hasMedkit = bagItems.any { it.kind == LootItemKind.MEDKIT }
    val enemyClose =
      pedestrians.any {
        !it.isFriend &&
          it.reactionState != NpcReactionState.KNOCKED_DOWN &&
          (it.isRivalFighter || it.isHostileTarget) &&
          CollisionSolver.distXZ(playerX, playerZ, it.x, it.z) < 32f
      }
    val lootClose =
      worldLootItems.any { CollisionSolver.distXZ(playerX, playerZ, it.x, it.z) < 16f }
    val pool = input.customQuickMessages
    return when {
      playerHealth <= 70f && !hasMedkit -> pool.firstOrNull { it.contains("Medkit", ignoreCase = true) || it.contains("Help", ignoreCase = true) } ?: "Need Medkit!"
      !insideZone -> pool.firstOrNull { it.contains("Zone", ignoreCase = true) } ?: "Move to Safe Zone!"
      enemyClose -> pool.firstOrNull { it.contains("Enemy", ignoreCase = true) || it.contains("Attack", ignoreCase = true) || it.contains("Rush", ignoreCase = true) } ?: "Enemy ahead!"
      lootClose -> pool.firstOrNull { it.contains("Suppl", ignoreCase = true) } ?: "Supplies here!"
      else -> pool.firstOrNull() ?: "Follow me!"
    }
  }

  // ---------------------------------------------------------
  // VICE PD POLICE DISPATCH, PATROL CAR CHASE, DISMOUNT & 50M ESCAPE
  // ---------------------------------------------------------
  internal fun resetPoliceSystem() {
    policeChaseActive = false
    policeNearestDistMeters = 0
    policeDispatchDelaySec = 0f
    isPoliceDispatchPending = false
    policeSearchBlinkSec = 0f
    policeAlertStarCooldownSec = 0f
    policeBackupSpawnTimerSec = 0f
    activePoliceCapture = null
    wantedLevel = 0
    wantedDecaySec = 0f
    policeOfficers.clear()
    policeCars.clear()
  }

  private fun positionCruiserOnFrontInterceptPerimeter(
    unit: VehicleRuntimeState,
    crimeX: Float,
    crimeZ: Float,
    flankOffsetAngleRad: Float = 0f,
  ) {
    // Stage cruiser 34-42m out, preferring the front arc ahead of player so police intercept from the front!
    val baseAng = playerYawRad + flankOffsetAngleRad
    val candidateAngles = floatArrayOf(0f, 0.55f, -0.55f, 1.1f, -1.1f, 1.8f, -1.8f, 3.14f)
    var bestX = unit.x
    var bestZ = unit.z
    var foundSpot = false
    for (offset in candidateAngles) {
      val ang = baseAng + offset
      val distRadius = 38f
      val candX = crimeX + sin(ang) * distRadius
      val candZ = crimeZ + cos(ang) * distRadius
      val clamped = CollisionSolver.clampCarToIsland(candX, candZ, margin = 3.5f)
      if (CollisionSolver.isInDeepWater(clamped.first, clamped.second)) continue
      val (rx, rz, hit) =
        CollisionSolver.resolveAll(
          clamped.first,
          clamped.second,
          1.55f,
          activeAabbColliders,
          world.circleColliders,
          orientedBoxes = world.orientedBoxColliders,
        )
      val dToCrime = CollisionSolver.distXZ(rx, rz, crimeX, crimeZ)
      if (!hit && dToCrime in 24f..45f) {
        bestX = rx
        bestZ = rz
        foundSpot = true
        break
      }
    }
    if (foundSpot) {
      unit.x = bestX
      unit.z = bestZ
      unit.y = computeGroundHeight(bestX, bestZ, 0f)
    }
    unit.yawRad = angleBetweenXZ(playerX - unit.x, playerZ - unit.z)
    unit.forwardSpeed = if (isPoliceDispatchPending) 3.8f else 11.5f
    unit.officerDisembarked = false
    unit.isPoliceDispatched = true
    unit.isBraking = false
  }

  internal fun triggerPoliceDispatch(crimeX: Float, crimeZ: Float, reason: String) {
    // Police system removed: no wanted stars or police dispatch.
    return
    if (!isPlaying || isPlayerEliminated || dropPhase != DropPhase.GROUND) return
    val wasFreshHeat = !policeChaseActive && wantedLevel == 0
    if (wasFreshHeat || policeAlertStarCooldownSec <= 0f) {
      wantedLevel = min(5, max(1, wantedLevel + 1))
      policeAlertStarCooldownSec = 3.5f
    }
    wantedDecaySec = 28f
    policeSearchBlinkSec = 10f
    policeChaseActive = true

    if (wasFreshHeat) {
      // GTA 6 style: wanted stars blink while dispatch prepares before cruisers roll in hard
      policeDispatchDelaySec = 3.2f
      isPoliceDispatchPending = true
    } else if (isPoliceDispatchPending && wantedLevel >= 3) {
      policeDispatchDelaySec = min(policeDispatchDelaySec, 1.8f)
    }

    val alreadyHasLiveUnits =
      policeOfficers.any { it.hp > 0f && it.reactionState != NpcReactionState.KNOCKED_DOWN } ||
        policeCars.any { it.isPoliceDispatched && !it.officerDisembarked && it != activeVehicle }

    val primaryUnit =
      policeCars.firstOrNull {
        it != activeVehicle && (!it.isPoliceDispatched || CollisionSolver.distXZ(it.x, it.z, playerX, playerZ) >= 48f)
      } ?: policeCars.firstOrNull { it != activeVehicle }

    if (primaryUnit != null) {
      val currentDist = CollisionSolver.distXZ(primaryUnit.x, primaryUnit.z, playerX, playerZ)
      if (!primaryUnit.isPoliceDispatched && (currentDist > 42f || primaryUnit.officerDisembarked)) {
        positionCruiserOnFrontInterceptPerimeter(primaryUnit, crimeX, crimeZ, flankOffsetAngleRad = 0.25f)
      } else {
        primaryUnit.isPoliceDispatched = true
        primaryUnit.isBraking = false
      }
    }

    // At 3+ stars, dispatch a second cruiser from the opposite front flank
    if (wantedLevel >= 3) {
      val backupUnit = policeCars.firstOrNull { it != activeVehicle && it != primaryUnit && (!it.isPoliceDispatched || it.officerDisembarked) }
      if (backupUnit != null && !alreadyHasLiveUnits) {
        positionCruiserOnFrontInterceptPerimeter(backupUnit, crimeX, crimeZ, flankOffsetAngleRad = -0.65f)
      }
    }

    val minDist = computeNearestPoliceDistance()
    policeNearestDistMeters = if (minDist < Float.MAX_VALUE) minDist.toInt() else 38
    if (isPoliceDispatchPending) {
      val secs = kotlin.math.ceil(policeDispatchDelaySec.toDouble()).toInt().coerceAtLeast(1)
      showBanner("WANTED ★$wantedLevel · POLICE DISPATCH IN ${secs}s!")
    } else {
      showBanner("POLICE INTERCEPTING ($reason)! RUN >50m TO ESCAPE!")
    }
  }

  private fun clearPoliceChase(escaped: Boolean) {
    policeChaseActive = false
    policeNearestDistMeters = 0
    policeDispatchDelaySec = 0f
    isPoliceDispatchPending = false
    policeSearchBlinkSec = 0f
    policeAlertStarCooldownSec = 0f
    policeBackupSpawnTimerSec = 0f
    activePoliceCapture = null
    wantedLevel = 0
    wantedDecaySec = 0f
    policeOfficers.clear()
    val cx = world.policeStationCenter.first
    val cz = world.policeStationCenter.second
    policeCars.forEachIndexed { idx, car ->
      if (car != activeVehicle) {
        car.isPoliceDispatched = false
        car.officerDisembarked = false
        car.forwardSpeed = 0f
        car.lateralSpeed = 0f
        car.isBraking = false
        val bx = cx + if (idx == 0) 13.7f else 18.5f
        val bz = cz - 7.8f
        car.x = bx
        car.z = bz
        car.y = computeGroundHeight(bx, bz, 0f)
        car.yawRad = PI.toFloat()
      }
    }
    if (escaped) {
      showBanner("ESCAPED POLICE! (>50m CLEAR)")
    }
  }

  private fun computeNearestPoliceDistance(): Float {
    var nearest = Float.MAX_VALUE
    for (car in policeCars) {
      if (car.isPoliceDispatched && car != activeVehicle && !car.officerDisembarked) {
        nearest = min(nearest, CollisionSolver.distXZ(playerX, playerZ, car.x, car.z))
      }
    }
    for (officer in policeOfficers) {
      if (officer.hp > 0f && officer.reactionState != NpcReactionState.KNOCKED_DOWN) {
        nearest = min(nearest, CollisionSolver.distXZ(playerX, playerZ, officer.x, officer.z))
      }
    }
    if (nearest == Float.MAX_VALUE) {
      for (car in policeCars) {
        if (car.isPoliceDispatched && car != activeVehicle) {
          nearest = min(nearest, CollisionSolver.distXZ(playerX, playerZ, car.x, car.z))
        }
      }
    }
    return nearest
  }

  private fun stepPoliceSystem(dt: Float) {
    if (policeChaseActive || wantedLevel != 0 || policeOfficers.isNotEmpty() || policeCars.isNotEmpty()) {
      resetPoliceSystem()
    }
    return
    if (policeAlertStarCooldownSec > 0f) {
      policeAlertStarCooldownSec = max(0f, policeAlertStarCooldownSec - dt)
    }
    if (policeSearchBlinkSec > 0f) {
      policeSearchBlinkSec = max(0f, policeSearchBlinkSec - dt)
    }

    val capture = activePoliceCapture
    if (capture != null) {
      stepPoliceCaptureSequence(capture, dt)
      return
    }

    // Keep idle station cruisers seated cleanly on pavement when not pursuing or stolen
    for (car in policeCars) {
      if (!car.isPoliceDispatched && car != activeVehicle) {
        car.y = computeGroundHeight(car.x, car.z, car.y + 0.4f)
      }
    }

    if (!policeChaseActive || dropPhase != DropPhase.GROUND) return

    // 0. GTA 6 Dispatch Delay Countdown: stars blink while police cruise perimeter before closing in
    if (isPoliceDispatchPending) {
      policeDispatchDelaySec = max(0f, policeDispatchDelaySec - dt)
      if (policeDispatchDelaySec <= 0f) {
        isPoliceDispatchPending = false
        policeSearchBlinkSec = max(policeSearchBlinkSec, 8.0f)
        showBanner("VICE PD UNITS CLOSING IN FROM AHEAD!")
      }
    }

    // 1. Pursue player by police patrol car toward front-intercept point until close enough to dismount
    val pFwdX = sin(playerYawRad)
    val pFwdZ = cos(playerYawRad)
    val carInterceptX = playerX + pFwdX * (if (playerSpeedNorm > 0.25f) 8.5f else 4.0f)
    val carInterceptZ = playerZ + pFwdZ * (if (playerSpeedNorm > 0.25f) 8.5f else 4.0f)

    for (car in policeCars) {
      if (!car.isPoliceDispatched || car == activeVehicle || car.officerDisembarked) continue
      val targetX = if (isPoliceDispatchPending) carInterceptX else carInterceptX
      val targetZ = if (isPoliceDispatchPending) carInterceptZ else carInterceptZ
      val dx = targetX - car.x
      val dz = targetZ - car.z
      val distToPlayer = CollisionSolver.distXZ(playerX, playerZ, car.x, car.z)
      val desiredYaw = angleBetweenXZ(dx, dz)
      car.yawRad = lerpAngleRad(car.yawRad, desiredYaw, (dt * 4.8f).coerceAtMost(1f))
      val targetSpeed =
        when {
          isPoliceDispatchPending -> if (distToPlayer > 24f) 3.4f else 0.6f
          distToPlayer < 13f -> 7.5f
          activeVehicle != null -> 20.5f
          else -> 17.2f
        }
      car.forwardSpeed += (targetSpeed - car.forwardSpeed) * (dt * 5.8f).coerceAtMost(1f)

      val fwdX = sin(car.yawRad)
      val fwdZ = cos(car.yawRad)
      val nextX = car.x + fwdX * car.forwardSpeed * dt
      val nextZ = car.z + fwdZ * car.forwardSpeed * dt
      val (rx, rz, hit) =
        CollisionSolver.resolveAll(
          nextX,
          nextZ,
          1.45f,
          activeAabbColliders,
          world.circleColliders,
          orientedBoxes = world.orientedBoxColliders,
        )
      val gloo = resolveEntityVsGlooWalls(rx, rz, 1.35f, car.y)
      val clamped = CollisionSolver.clampCarToIsland(gloo.first, gloo.second, margin = 2.0f)
      car.x = clamped.first
      car.z = clamped.second
      if (hit) {
        car.yawRad = normalizeAngleRad(car.yawRad + 0.48f)
        car.forwardSpeed *= 0.65f
      }
      val groundY = computeGroundHeight(car.x, car.z, car.y + 0.55f)
      car.y += (groundY - car.y) * (dt * 12f).coerceAtMost(1f)
      val (slopePitch, slopeRoll) = TerrainHeightfield.computeSlopeAngles(car.x, car.z, car.yawRad)
      car.pitchRad += (slopePitch - car.pitchRad) * (dt * 8f).coerceAtMost(1f)
      car.rollRad += (slopeRoll - car.rollRad) * (dt * 8f).coerceAtMost(1f)
      car.wheelSpinRad += (car.forwardSpeed / 0.36f) * dt

      val distAfter = CollisionSolver.distXZ(playerX, playerZ, car.x, car.z)
      val playerInFastCar = activeVehicle != null && abs(activeVehicle!!.forwardSpeed) >= 6.5f
      if (!isPoliceDispatchPending && ((!playerInFastCar && distAfter <= 11.5f) || distAfter <= 7.5f)) {
        car.forwardSpeed = 0f
        car.isBraking = true
        car.officerDisembarked = true
        val leftX = -cos(car.yawRad)
        val leftZ = sin(car.yawRad)
        val officersToSpawn = if (wantedLevel >= 3) 2 else 1
        for (oIdx in 0 until officersToSpawn) {
          val side = if (oIdx == 0) 1.45f else -1.55f
          val ox = car.x + leftX * side
          val oz = car.z + leftZ * side
          policeOfficers +=
            PedestrianRuntimeState(
              id = "police_officer_${++policeUnitSeq}",
              waypoints = listOf(ox to oz, playerX to playerZ),
              shirtColor = com.example.game.world.CartoonPresets.POLICE_OFFICER.tunicColor,
              pantsColor = com.example.game.world.CartoonPresets.POLICE_OFFICER.pantsColor,
              speed = 6.4f,
              x = ox,
              z = oz,
              y = computeGroundHeight(ox, oz, car.y),
              yawRad = angleBetweenXZ(playerX - ox, playerZ - oz),
              appearance = com.example.game.world.CartoonPresets.POLICE_OFFICER,
              hp = 135f + wantedLevel * 10f,
              maxHp = 135f + wantedLevel * 10f,
              reactionState = NpcReactionState.FIGHTING_BACK,
              weapon = if (wantedLevel >= 2) WeaponType.CLASSIC_GUN else WeaponType.FISTS,
              vestLevel = 3,
              vestDurability = 90f,
              helmetLevel = 3,
              helmetDurability = 75f,
              isBrBot = false,
              isPoliceOfficer = true,
              assignedPoliceCarId = car.id,
              armReachNorm = 0.85f,
              flankSideSign = if (oIdx % 2 == 0) 1f else -1f,
            )
        }
        onCombatSfx?.invoke(CombatSfxEvent.FRIEND)
        showBanner("POLICE INTERCEPTING FROM AHEAD!")
      }
    }

    // 2. Step Police Officers: maintain tactical flanking distance while running ahead to catch from the front
    var activeOfficerCount = 0
    val offIter = policeOfficers.iterator()
    while (offIter.hasNext()) {
      val officer = offIter.next()
      if (officer.hp <= 0f) {
        officer.reactionState = NpcReactionState.KNOCKED_DOWN
        officer.fallProgress = min(1f, officer.fallProgress + dt * 4.5f)
        officer.armReachNorm = 0f
        officer.policeHasGunDrawn = false
        officer.downedTimerSec += dt
        if (officer.downedTimerSec >= 9.0f) {
          offIter.remove()
        }
        continue
      }
      activeOfficerCount++
      if (officer.hitReactTimerSec > 0f) {
        officer.hitReactTimerSec = max(0f, officer.hitReactTimerSec - dt)
      }
      if (officer.attackCooldownSec > 0f) {
        officer.attackCooldownSec = max(0f, officer.attackCooldownSec - dt)
      }

      val toPlayerX = playerX - officer.x
      val toPlayerZ = playerZ - officer.z
      val dist = hypot(toPlayerX, toPlayerZ).coerceAtLeast(0.01f)
      val dirToPlayerX = toPlayerX / dist
      val dirToPlayerZ = toPlayerZ / dist

      // Check whether officer is already positioned ahead/beside the player vs trailing behind
      val offFromPlayerX = (officer.x - playerX) / dist
      val offFromPlayerZ = (officer.z - playerZ) / dist
      val aheadDot = offFromPlayerX * pFwdX + offFromPlayerZ * pFwdZ

      // Intercept target: lead ahead of player and flank slightly outward so cops run at spacing & cut off from front
      val interceptGoalX: Float
      val interceptGoalZ: Float
      val holdStandoffShooting = wantedLevel >= 2 && dist in 7.2f..15.5f && aheadDot > 0.1f && !isPlayerKnockedDown
      when {
        dist > 5.4f && aheadDot < 0.25f -> {
          // Officer is behind/flank -> sprint on a wide front-intercept arc ahead of player
          val leadDist = if (playerSpeedNorm > 0.25f) min(9.5f, dist * 0.65f) else 4.2f
          val sideX = -pFwdZ * officer.flankSideSign
          val sideZ = pFwdX * officer.flankSideSign
          interceptGoalX = playerX + pFwdX * leadDist + sideX * 4.6f
          interceptGoalZ = playerZ + pFwdZ * leadDist + sideZ * 4.6f
        }
        dist > 5.0f -> {
          // Officer is ahead -> hold wide tactical spacing before closing in from front
          val sideX = -dirToPlayerZ * officer.flankSideSign
          val sideZ = dirToPlayerX * officer.flankSideSign
          interceptGoalX = playerX + pFwdX * 1.4f + sideX * (if (dist > 8.5f) 2.6f else 0.9f)
          interceptGoalZ = playerZ + pFwdZ * 1.4f + sideZ * (if (dist > 8.5f) 2.6f else 0.9f)
        }
        else -> {
          // Final front-intercept lunge into arrest range
          interceptGoalX = playerX + pFwdX * 0.65f
          interceptGoalZ = playerZ + pFwdZ * 0.65f
        }
      }

      val gx = interceptGoalX - officer.x
      val gz = interceptGoalZ - officer.z
      val gDist = hypot(gx, gz).coerceAtLeast(0.01f)
      val moveDirX = gx / gDist
      val moveDirZ = gz / gDist

      val chaseSpeed =
        when {
          holdStandoffShooting -> 4.3f
          dist > 6.5f -> 6.85f
          dist > 3.2f -> 6.15f
          else -> 5.75f
        }
      officer.vx *= max(0f, 1f - dt * 6f)
      officer.vz *= max(0f, 1f - dt * 6f)
      val candX = officer.x + (moveDirX * chaseSpeed + officer.vx) * dt
      val candZ = officer.z + (moveDirZ * chaseSpeed + officer.vz) * dt
      val (rx, rz, _) =
        CollisionSolver.resolveAll(
          candX,
          candZ,
          0.42f,
          activeAabbColliders,
          world.circleColliders,
          entityMinY = officer.y,
          entityMaxY = officer.y + 1.98f,
          orientedBoxes = world.orientedBoxColliders,
        )
      val gloo = resolveEntityVsGlooWalls(rx, rz, 0.42f, officer.y)
      val prevOffX = officer.x
      val prevOffZ = officer.z
      val clamped = CollisionSolver.clampCarToIsland(gloo.first, gloo.second, margin = 1.2f)
      officer.x = clamped.first
      officer.z = clamped.second
      officer.y = computeGroundHeight(officer.x, officer.z, officer.y + 0.5f)
      val faceYaw =
        if (dist < 10f) angleBetweenXZ(dirToPlayerX, dirToPlayerZ)
        else angleBetweenXZ(moveDirX, moveDirZ)
      officer.yawRad = lerpAngleRad(officer.yawRad, faceYaw, (dt * 10f).coerceAtMost(1f))
      val offMoved = hypot(officer.x - prevOffX, officer.z - prevOffZ)
      officer.walkCycle += offMoved * 2.25f

      // Draw & fire tactical pistol at medium spacing (2+ stars), then switch to open-hand arrest grab up close
      if (wantedLevel >= 2 && dist in 6.5f..21.0f && abs(playerY - officer.y) < 3.5f &&
        hasLineOfSight(officer.x, officer.y + 1.35f, officer.z, playerX, playerY + 1.25f, playerZ)
      ) {
        officer.policeHasGunDrawn = true
        officer.weapon = WeaponType.CLASSIC_GUN
        officer.armReachNorm = 0f
        if (officer.attackCooldownSec <= 0f && !isPlayerEliminated && activeVehicle == null && activeBoat == null) {
          firePoliceShotAtPlayer(officer)
          officer.attackCooldownSec = (1.45f - wantedLevel * 0.14f).coerceIn(0.75f, 1.35f)
        }
      } else {
        officer.policeHasGunDrawn = false
        officer.weapon = WeaponType.FISTS
        officer.armReachNorm = if (dist < 6.5f) 1.0f else 0.35f
      }

      // Re-board patrol car if player speeds away in a vehicle while still < 50m
      if (activeVehicle != null && abs(activeVehicle!!.forwardSpeed) > 7.5f && dist in 15f..48f) {
        val car = officer.assignedPoliceCarId?.let { id -> policeCars.firstOrNull { it.id == id } }
        if (car != null && car != activeVehicle && car.isPoliceDispatched) {
          car.officerDisembarked = false
          car.isBraking = false
          car.forwardSpeed = 12f
          offIter.remove()
          continue
        }
      }

      // Front-intercept arrest catch (prefers catching from ahead/flank when player is not actively swinging or staggering officer)
      val catchDist = CollisionSolver.distXZ(playerX, playerZ, officer.x, officer.z)
      val playerFightingBack = activeAttackMove != null || input.punchQueued || input.kickQueued || officer.hitReactTimerSec > 0.05f
      val canInterceptCatch = aheadDot > -0.25f || playerSpeedNorm < 0.25f || catchDist <= 1.25f
      if (catchDist <= 1.85f && canInterceptCatch && !playerFightingBack && abs(playerY - officer.y) < 1.8f && activeCarjack == null) {
        if (activeVehicle != null && abs(activeVehicle!!.forwardSpeed) < 6.5f) {
          activeVehicle!!.forwardSpeed = 0f
          activeVehicle = null
        }
        if (activeVehicle == null && activeBoat == null) {
          activePoliceCapture = PoliceCaptureSequenceState(officerId = officer.id)
          officer.armReachNorm = 1.0f
          officer.policeHasGunDrawn = false
          officer.weapon = WeaponType.FISTS
          showBanner("POLICE CAUGHT YOU FROM AHEAD!")
          return
        }
      }
    }

    // 2B. If player defeated all active officers on scene and stays < 50m, spawn backup cruiser after blinking pause
    val anyCarApproaching = policeCars.any { it.isPoliceDispatched && it != activeVehicle && !it.officerDisembarked }
    if (activeOfficerCount == 0 && !anyCarApproaching && !isPoliceDispatchPending) {
      policeBackupSpawnTimerSec += dt
      policeSearchBlinkSec = 3.0f
      if (policeBackupSpawnTimerSec >= 4.2f) {
        policeBackupSpawnTimerSec = 0f
        val backupCar = policeCars.firstOrNull { it != activeVehicle }
        if (backupCar != null) {
          positionCruiserOnFrontInterceptPerimeter(backupCar, playerX, playerZ, flankOffsetAngleRad = -0.35f)
          showBanner("BACKUP POLICE UNIT DISPATCHED!")
        }
      }
    } else {
      policeBackupSpawnTimerSec = 0f
    }

    // 3. Check 50-meter Escape Rule
    val nearestDist = computeNearestPoliceDistance()
    if (nearestDist == Float.MAX_VALUE) {
      clearPoliceChase(escaped = false)
    } else {
      policeNearestDistMeters = nearestDist.toInt()
      if (nearestDist >= 50.0f) {
        clearPoliceChase(escaped = true)
      }
    }
  }

  private fun firePoliceShotAtPlayer(officer: PedestrianRuntimeState) {
    val muzzleX = officer.x + sin(officer.yawRad) * 0.65f
    val muzzleY = officer.y + 1.28f
    val muzzleZ = officer.z + cos(officer.yawRad) * 0.65f
    val dx = playerX - muzzleX
    val dy = (playerY + 1.18f) - muzzleY
    val dz = playerZ - muzzleZ
    val dist = hypot(hypot(dx, dz), dy).coerceAtLeast(1e-4f)
    val speed = 46f
    val dmg = (7f + wantedLevel * 1.4f).coerceIn(7f, 15f)
    hitSparks += HitSparkState(muzzleX, muzzleY, muzzleZ, floatArrayOf(1.0f, 0.72f, 0.25f), durationSec = 0.08f)
    bulletProjectiles +=
      BulletProjectileState(
        x = muzzleX,
        y = muzzleY,
        z = muzzleZ,
        prevX = muzzleX,
        prevY = muzzleY,
        prevZ = muzzleZ,
        vx = (dx / dist) * speed,
        vy = (dy / dist) * speed,
        vz = (dz / dist) * speed,
        damage = dmg,
        knockback = 1.4f,
        remainingDist = 28f,
        fromEnemy = true,
        fromPlayer = false,
        attackerId = officer.id,
        attackerName = "VICE POLICE OFFICER",
        attackerWeapon = WeaponType.CLASSIC_GUN,
      )
    onGunshotAudio?.invoke(WeaponType.CLASSIC_GUN, false, muzzleX, muzzleY, muzzleZ)
    onCombatSfx?.invoke(CombatSfxEvent.GUN_LIGHT)
  }

  private fun stepPoliceCaptureSequence(capture: PoliceCaptureSequenceState, dt: Float) {
    input.moveX = 0f
    input.moveY = 0f
    input.sprintHeld = false
    input.autoSprint = false
    input.jumpQueued = false
    input.climbQueued = false
    input.punchQueued = false
    input.kickQueued = false
    input.fireHeld = false
    input.fireQueued = false
    playerSpeedNorm = 0f
    isSitting = false
    isProne = false
    isScoped = false
    activeAttackMove = null

    val officer = policeOfficers.firstOrNull { it.id == capture.officerId }
    if (officer == null || officer.hp <= 0f) {
      activePoliceCapture = null
      return
    }

    val dx = officer.x - playerX
    val dz = officer.z - playerZ
    val dist = hypot(dx, dz).coerceAtLeast(0.01f)
    val nx = dx / dist
    val nz = dz / dist
    val holdDist = if (capture.elapsedSec < 0.65f) 1.05f else 1.48f
    officer.x = playerX + nx * holdDist
    officer.z = playerZ + nz * holdDist
    officer.y = computeGroundHeight(officer.x, officer.z, playerY)
    officer.yawRad = angleBetweenXZ(playerX - officer.x, playerZ - officer.z)
    playerYawRad = lerpAngleRad(playerYawRad, angleBetweenXZ(nx, nz), (dt * 12f).coerceAtMost(1f))

    capture.elapsedSec += dt
    if (capture.elapsedSec < 0.65f) {
      officer.armReachNorm = 1.0f
      officer.policeHasGunDrawn = false
      officer.weapon = WeaponType.FISTS
    } else if (capture.elapsedSec < 1.05f) {
      officer.armReachNorm = 0f
      officer.policeHasGunDrawn = true
      officer.weapon = WeaponType.CLASSIC_GUN
      showBanner("POLICE AIMING GUN!")
    } else if (!capture.shotFired) {
      capture.shotFired = true
      officer.armReachNorm = 0f
      officer.policeHasGunDrawn = true
      officer.weapon = WeaponType.CLASSIC_GUN
      hitSparks += HitSparkState(playerX, playerY + 1.25f, playerZ, floatArrayOf(1.0f, 0.24f, 0.16f), durationSec = 0.35f)
      hitSparks += HitSparkState(officer.x - nx * 0.45f, officer.y + 1.32f, officer.z - nz * 0.45f, floatArrayOf(1.0f, 0.85f, 0.25f), durationSec = 0.22f)
      onGunshotAudio?.invoke(WeaponType.CLASSIC_GUN, false, officer.x - nx * 0.45f, officer.y + 1.32f, officer.z - nz * 0.45f)
      onCombatSfx?.invoke(CombatSfxEvent.GUN_HEAVY)
      lastAttackerPedId = officer.id
      lastAttackerName = "VICE POLICE OFFICER"
      lastAttackerWeapon = WeaponType.CLASSIC_GUN
      playerHealth = 0f
      triggerPlayerElimination()
    }
  }

  internal fun spawnGlooWallForBot(ped: PedestrianRuntimeState, threatX: Float, threatZ: Float): Boolean {
    val dx = threatX - ped.x
    val dz = threatZ - ped.z
    val dist = hypot(dx, dz).coerceAtLeast(0.1f)
    val yaw = angleBetweenXZ(dx, dz)
    val wallX = ped.x + (dx / dist) * 2.05f
    val wallZ = ped.z + (dz / dist) * 2.05f
    val wallY = computeGroundHeight(wallX, wallZ, ped.y)
    glooWalls +=
      GlooWallState(
        id = "gloo_${++glooUidSeq}",
        ownerId = ped.id,
        x = wallX,
        y = wallY,
        z = wallZ,
        yawRad = yaw,
        isPlayerOwned = false,
      )
    hitSparks += HitSparkState(wallX, wallY + 1.0f, wallZ, floatArrayOf(0.24f, 0.90f, 1.0f), durationSec = 0.35f)
    return true
  }

  private fun stepGlooWalls(dt: Float) {
    val iter = glooWalls.iterator()
    while (iter.hasNext()) {
      val wall = iter.next()
      wall.ageSec += dt
      if (wall.ageSec >= wall.durationSec || wall.hp <= 0f) {
        iter.remove()
      }
    }
  }

  private fun stepLootRespawn(dt: Float) {
    lootRespawnTimerSec += dt
    if (lootRespawnTimerSec < 22f) return
    lootRespawnTimerSec = 0f
    if (worldLootItems.size < 22) {
      if (world.houses.isNotEmpty()) {
        val h = world.houses[((worldTimeSec * 3f).toInt()) % world.houses.size]
        spawnLootSafely(LootItemKind.MEDKIT, h.centerX + 0.2f, h.centerZ - 2.1f, 0.4f, h.id)
        spawnLootSafely(LootItemKind.GLOO_WALL, h.centerX - 2.0f, h.centerZ - 1.8f, 0.4f, h.id)
        spawnLootSafely(LootItemKind.GUN_AK47, h.centerX + 0.1f, h.centerZ + 1.8f, 0.4f, h.id)
      } else if (world.glbBuildings.isNotEmpty()) {
        val b = world.glbBuildings[((worldTimeSec * 3f).toInt()) % world.glbBuildings.size]
        spawnLootSafely(LootItemKind.MEDKIT, b.x + 1.2f, b.z - 2.1f, 0.4f, b.id)
        spawnLootSafely(LootItemKind.GLOO_WALL, b.x - 2.0f, b.z - 1.8f, 0.4f, b.id)
        spawnLootSafely(LootItemKind.GUN_MP5, b.x + 0.4f, b.z + 2.2f, 0.4f, b.id)
      }
    }
  }

  internal fun resolveEntityVsGlooWalls(x: Float, z: Float, radius: Float, entityY: Float): Pair<Float, Float> {
    var rx = x
    var rz = z
    for (wall in glooWalls) {
      if (wall.hp <= 0f) continue
      if (entityY > wall.y + 2.15f) continue
      val dx = rx - wall.x
      val dz = rz - wall.z
      val c = cos(wall.yawRad)
      val s = sin(wall.yawRad)
      val lx = dx * c - dz * s
      val lz = dx * s + dz * c
      val halfW = 1.65f
      val halfT = 0.28f
      val closestX = lx.coerceIn(-halfW, halfW)
      val closestZ = lz.coerceIn(-halfT, halfT)
      val px = lx - closestX
      val pz = lz - closestZ
      val dSq = px * px + pz * pz
      if (dSq >= radius * radius) continue

      var pushLx = 0f
      var pushLz = 0f
      if (dSq > 1e-6f) {
        val d = sqrt(dSq)
        val push = radius - d
        pushLx = (px / d) * push
        pushLz = (pz / d) * push
      } else {
        pushLz = if (lz >= 0f) (halfT - lz + radius) else -(halfT + lz + radius)
      }
      rx += pushLx * c + pushLz * s
      rz += -pushLx * s + pushLz * c
    }

    // Collide against closed interactive factory doors (passable once opened past 45%)
    for (door in interactiveDoors) {
      if (door.openProgress >= 0.45f) continue
      if (entityY > door.hingeY + door.height - 0.1f || entityY + 1.55f < door.hingeY) continue
      val yawRad = (door.closedYawDeg * PI.toFloat()) / 180f
      val c = cos(yawRad)
      val s = sin(yawRad)
      val halfW = door.width * 0.5f
      val halfT = max(0.24f, door.thickness * 0.5f + 0.10f)
      val cx = door.hingeX + c * halfW
      val cz = door.hingeZ - s * halfW
      val dx = rx - cx
      val dz = rz - cz
      val lx = dx * c - dz * s
      val lz = dx * s + dz * c
      val closestX = lx.coerceIn(-halfW, halfW)
      val closestZ = lz.coerceIn(-halfT, halfT)
      val px = lx - closestX
      val pz = lz - closestZ
      val dSq = px * px + pz * pz
      if (dSq >= radius * radius) continue

      var pushLx = 0f
      var pushLz = 0f
      if (dSq > 1e-6f) {
        val d = sqrt(dSq)
        val push = radius - d
        pushLx = (px / d) * push
        pushLz = (pz / d) * push
      } else {
        pushLz = if (lz >= 0f) (halfT - lz + radius) else -(halfT + lz + radius)
      }
      rx += pushLx * c + pushLz * s
      rz += -pushLx * s + pushLz * c
    }
    return Pair(rx, rz)
  }

  private fun stepInteractiveDoors(dt: Float) {
    val speed = 3.8f
    var bestDoor: InteractiveDoorRuntimeState? = null
    var bestDist = 3.65f
    val canInteract =
      isPlaying &&
        dropPhase == DropPhase.GROUND &&
        activeVehicle == null &&
        activeBoat == null &&
        activeCarjack == null &&
        !isPlayerEliminated &&
        !isPlayerKnockedDown
    for (door in interactiveDoors) {
      val target = if (door.isOpen) 1f else 0f
      if (door.openProgress < target) {
        door.openProgress = min(1f, door.openProgress + dt * speed)
      } else if (door.openProgress > target) {
        door.openProgress = max(0f, door.openProgress - dt * speed)
      }
      if (canInteract && abs(playerY - door.hingeY) <= 2.25f) {
        val dist = hypot(playerX - door.closedCenterX(), playerZ - door.closedCenterZ())
        if (dist < bestDist) {
          bestDist = dist
          bestDoor = door
        }
      }
    }
    nearbyDoor = bestDoor
  }

  @Synchronized
  fun toggleNearbyDoor(): Boolean {
    val door =
      nearbyDoor
        ?: interactiveDoors
          .filter { abs(playerY - it.hingeY) <= 2.3f }
          .minByOrNull { hypot(playerX - it.closedCenterX(), playerZ - it.closedCenterZ()) }
          ?.takeIf { hypot(playerX - it.closedCenterX(), playerZ - it.closedCenterZ()) <= 3.75f }
        ?: return false
    door.isOpen = !door.isOpen
    nearbyDoor = door
    showBanner(if (door.isOpen) "OPENED: ${door.label}" else "CLOSED: ${door.label}")
    return true
  }

  private fun intersectSegmentGlooWall(
    x1: Float,
    z1: Float,
    x2: Float,
    z2: Float,
    wall: GlooWallState,
  ): Float? {
    val c = cos(wall.yawRad)
    val s = sin(wall.yawRad)
    val dx1 = x1 - wall.x
    val dz1 = z1 - wall.z
    val lx1 = dx1 * c - dz1 * s
    val lz1 = dx1 * s + dz1 * c

    val dx2 = x2 - wall.x
    val dz2 = z2 - wall.z
    val lx2 = dx2 * c - dz2 * s
    val lz2 = dx2 * s + dz2 * c

    val vx = lx2 - lx1
    val vz = lz2 - lz1
    val segLen = hypot(vx, vz).coerceAtLeast(1e-5f)
    val tHit = intersectRayAabbXZ(lx1, lz1, vx / segLen, vz / segLen, -1.68f, -0.32f, 1.68f, 0.32f) ?: return null
    val frac = tHit / segLen
    return if (frac in 0f..1f) frac else null
  }

  private fun intersectSegmentCircleXZ(
    x1: Float,
    z1: Float,
    x2: Float,
    z2: Float,
    cx: Float,
    cz: Float,
    radius: Float,
  ): Float? {
    val dx = x2 - x1
    val dz = z2 - z1
    val a = dx * dx + dz * dz
    if (a < 1e-6f) {
      return if (hypot(x1 - cx, z1 - cz) <= radius) 0f else null
    }
    val fx = x1 - cx
    val fz = z1 - cz
    val b = 2f * (fx * dx + fz * dz)
    val c = fx * fx + fz * fz - radius * radius
    val disc = b * b - 4f * a * c
    if (disc < 0f) return null
    val sqrtD = sqrt(disc)
    val t1 = (-b - sqrtD) / (2f * a)
    val t2 = (-b + sqrtD) / (2f * a)
    return when {
      t1 in 0f..1f -> t1
      t2 in 0f..1f -> t2
      else -> null
    }
  }

  private fun intersectRayAabbXZ(
    ox: Float,
    oz: Float,
    dx: Float,
    dz: Float,
    minX: Float,
    minZ: Float,
    maxX: Float,
    maxZ: Float,
  ): Float? {
    var tmin = 0f
    var tmax = 1000f

    if (abs(dx) < 1e-6f) {
      if (ox < minX || ox > maxX) return null
    } else {
      val invX = 1f / dx
      var t1 = (minX - ox) * invX
      var t2 = (maxX - ox) * invX
      if (t1 > t2) {
        val tmp = t1
        t1 = t2
        t2 = tmp
      }
      tmin = max(tmin, t1)
      tmax = min(tmax, t2)
      if (tmin > tmax) return null
    }

    if (abs(dz) < 1e-6f) {
      if (oz < minZ || oz > maxZ) return null
    } else {
      val invZ = 1f / dz
      var t1 = (minZ - oz) * invZ
      var t2 = (maxZ - oz) * invZ
      if (t1 > t2) {
        val tmp = t1
        t1 = t2
        t2 = tmp
      }
      tmin = max(tmin, t1)
      tmax = min(tmax, t2)
      if (tmin > tmax) return null
    }

    return tmin
  }

  private fun intersectRayAabb3D(
    ox: Float,
    oy: Float,
    oz: Float,
    dx: Float,
    dy: Float,
    dz: Float,
    minX: Float,
    minY: Float,
    minZ: Float,
    maxX: Float,
    maxY: Float,
    maxZ: Float,
    tMinLimit: Float,
    tMaxLimit: Float,
  ): Float? {
    var tmin = tMinLimit
    var tmax = tMaxLimit

    if (abs(dx) < 1e-6f) {
      if (ox < minX || ox > maxX) return null
    } else {
      val inv = 1f / dx
      var t1 = (minX - ox) * inv
      var t2 = (maxX - ox) * inv
      if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
      tmin = max(tmin, t1)
      tmax = min(tmax, t2)
      if (tmin > tmax) return null
    }

    if (abs(dy) < 1e-6f) {
      if (oy < minY || oy > maxY) return null
    } else {
      val inv = 1f / dy
      var t1 = (minY - oy) * inv
      var t2 = (maxY - oy) * inv
      if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
      tmin = max(tmin, t1)
      tmax = min(tmax, t2)
      if (tmin > tmax) return null
    }

    if (abs(dz) < 1e-6f) {
      if (oz < minZ || oz > maxZ) return null
    } else {
      val inv = 1f / dz
      var t1 = (minZ - oz) * inv
      var t2 = (maxZ - oz) * inv
      if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
      tmin = max(tmin, t1)
      tmax = min(tmax, t2)
      if (tmin > tmax) return null
    }

    return tmin
  }

  private fun intersectRayCylinderXZ(
    ox: Float,
    oz: Float,
    dx: Float,
    dz: Float,
    cx: Float,
    cz: Float,
    radius: Float,
    tMinLimit: Float,
    tMaxLimit: Float,
  ): Float? {
    val a = dx * dx + dz * dz
    if (a < 1e-6f) {
      return if (hypot(ox - cx, oz - cz) <= radius) tMinLimit else null
    }
    val fx = ox - cx
    val fz = oz - cz
    val b = 2f * (fx * dx + fz * dz)
    val c = fx * fx + fz * fz - radius * radius
    val disc = b * b - 4f * a * c
    if (disc < 0f) return null
    val sqrtD = sqrt(disc)
    val t1 = (-b - sqrtD) / (2f * a)
    if (t1 in tMinLimit..tMaxLimit) return t1
    val t2 = (-b + sqrtD) / (2f * a)
    return if (t2 in tMinLimit..tMaxLimit) t2 else null
  }

  companion object {
    const val PLAYER_MAX_HP = 200f
    const val MAX_BAG_SLOTS = 8
    const val PLAYTIME_COIN_INTERVAL_SEC = 60f
    const val PLAYTIME_COINS_PER_MINUTE = 50
    const val PLANE_INTRO_FRONT_END_SEC = 1.40f
    const val PLANE_INTRO_CABIN_END_SEC = 3.65f
    const val PLANE_INTRO_TOTAL_SEC = 4.85f

    val HERO_PRESETS: List<Pair<String, com.example.game.world.CharacterAppearance>> =
      listOf(
        "VICE HERO" to com.example.game.world.CartoonPresets.PLAYER_HERO,
        "SAFFRON DON" to com.example.game.world.CartoonPresets.CHUBBY_SAFFRON,
        "CYBER SHADOW" to com.example.game.world.CartoonPresets.CYBER_SHADOW,
        "CRIMSON ASSASSIN" to com.example.game.world.CartoonPresets.CRIMSON_ASSASSIN,
        "GOLD STRIKER" to com.example.game.world.CartoonPresets.GOLD_STRIKER,
        "SKY CAPTAIN" to com.example.game.world.CartoonPresets.COASTAL_CAPTAIN,
        "ARCTIC COMMANDO" to com.example.game.world.CartoonPresets.ARCTIC_COMMANDO,
        "ROYAL PHANTOM" to com.example.game.world.CartoonPresets.ROYAL_PHANTOM,
      )
  }
}
