package com.example.game.state

import com.example.game.world.CartoonPresets
import com.example.game.world.CharacterAppearance

enum class TimeOfDayPreset(val label: String, val sunProgress: Float) {
  SUNSET("VICE SUNSET", 0.72f),
  DAYLIGHT("TROPICAL DAY", 0.42f),
  NEON_NIGHT("NEON NIGHT", 0.05f),
}

enum class CameraDistanceMode(
  val label: String,
  val footDist: Float,
  val carDist: Float,
  val baseFovDeg: Float,
) {
  STANDARD("WIDE STD", CAM_THIRD_PERSON_DISTANCE_M, 6.6f, CAM_VERTICAL_FOV_DEG),
  CLOSE("CLOSE CAM", 1.65f, 5.0f, 52f),
  WIDE("ULTRA WIDE", 2.85f, 8.4f, 62f),
  PANORAMA("PANORAMA", 3.85f, 10.4f, 70f),
}

enum class HitZone {
  NONE,
  HEAD,
  TORSO,
  LEGS,
}

enum class DropPhase {
  GROUND,
  AIRPLANE,
  FREEFALL,
  PARACHUTE,
}

enum class ParkourActionType {
  VAULT_OVER,
  CLIMB_LEDGE,
}

enum class LandingReactionType {
  SOFT_LAND,
  COMBAT_ROLL,
  HARD_STAGGER,
}

data class ParkourSequenceState(
  val type: ParkourActionType,
  val label: String,
  val startX: Float,
  val startY: Float,
  val startZ: Float,
  val midX: Float,
  val midY: Float,
  val midZ: Float,
  val targetX: Float,
  val targetY: Float,
  val targetZ: Float,
  val targetYawRad: Float,
  val dropOffAfterVault: Boolean = false,
  val launchVelX: Float = 0f,
  val launchVelZ: Float = 0f,
  var elapsedSec: Float = 0f,
  val durationSec: Float = 0.56f,
)

enum class WeaponType(
  val displayName: String,
  val shortTag: String,
  val price: Int,
  val damage: Float,
  val range: Float,
  val bulletSpeed: Float,
  val fireIntervalSec: Float,
  val pelletCount: Int,
  val spreadRad: Float,
  val twoHanded: Boolean,
  val scopeFovDeg: Float,
  val magazineSize: Int = 0,
  val reloadDurationSec: Float = 1.35f,
  val modelAssetPath: String? = null,
  val categoryLabel: String = "GUN",
) {
  FISTS("FISTS", "MELEE", 0, 30f, 2.35f, 0f, 0.34f, 0, 0f, false, 60f, 0, 0f, null, "MELEE"),
  AK47("AK-47", "AK-47", 0, 58f, 66f, 92f, 0.135f, 1, 0.030f, true, 30f, 30, 1.55f, "/ak_47_assault_rifle.glb", "RIFLE"),
  HK_G3("HK G3", "G3", 0, 64f, 74f, 96f, 0.165f, 1, 0.022f, true, 26f, 25, 1.65f, "/low-poly_hk_g3.glb", "RIFLE"),
  RPK_16("RPK-16", "RPK-16", 0, 55f, 70f, 90f, 0.115f, 1, 0.036f, true, 32f, 60, 2.05f, "/low-poly_rpk-16.glb", "LMG"),
  M60("M60", "M60", 0, 60f, 72f, 92f, 0.125f, 1, 0.038f, true, 34f, 80, 2.25f, "/m60_machine_gun.glb", "LMG"),
  MP5("MP5", "MP5", 0, 34f, 42f, 76f, 0.088f, 1, 0.044f, true, 38f, 30, 1.30f, "/mp5_submachine_gun.glb", "SMG"),
  MP40("MP 40", "MP 40", 0, 36f, 38f, 74f, 0.082f, 1, 0.048f, true, 40f, 32, 1.32f, "/mp_40_submachine_gun.glb", "SMG"),
  PP19_BIZON("PP-19 BIZON", "BIZON", 0, 32f, 40f, 76f, 0.090f, 1, 0.046f, true, 38f, 53, 1.48f, "/pp-19_bizon.glb", "SMG"),
  SUBMACHINE_GUN("SUBMACHINE GUN", "SMG", 0, 33f, 39f, 75f, 0.092f, 1, 0.050f, true, 40f, 32, 1.35f, "/submachine_gun.glb", "SMG"),
  TOMMY_GUN("TOMMY GUN", "TOMMY", 0, 40f, 44f, 78f, 0.096f, 1, 0.042f, true, 36f, 50, 1.65f, "/tommy_gun.glb", "SMG"),
  TACTICAL_TOMMY("TACTICAL TOMMY", "TAC TOMMY", 0, 42f, 46f, 80f, 0.092f, 1, 0.038f, true, 34f, 50, 1.60f, "/tactical_tommy_gun.glb", "SMG"),
  CLASSIC_GUN("GUN", "GUN", 0, 48f, 55f, 86f, 0.145f, 1, 0.028f, true, 34f, 24, 1.40f, "/gun.glb", "GUN");

  val isFirearm: Boolean get() = this != FISTS
  val isRifle: Boolean get() = categoryLabel == "RIFLE"
  val isHeavyMg: Boolean get() = categoryLabel == "LMG"
  val isSmg: Boolean get() = categoryLabel == "SMG"
  val isMarksman: Boolean get() = this == HK_G3
}

enum class CombatMoveType(
  val durationSec: Float,
  val damage: Float,
  val knockback: Float,
  val isKick: Boolean,
  val isHeavy: Boolean,
  val targetHitZone: HitZone,
) {
  PUNCH_JAB(0.32f, 28f, 2.8f, isKick = false, isHeavy = false, targetHitZone = HitZone.TORSO),
  PUNCH_HOOK(0.42f, 44f, 5.2f, isKick = false, isHeavy = true, targetHitZone = HitZone.HEAD),
  PUNCH_UPPERCUT(0.44f, 54f, 5.8f, isKick = false, isHeavy = true, targetHitZone = HitZone.HEAD),
  KICK_FRONT(0.40f, 38f, 5.0f, isKick = true, isHeavy = false, targetHitZone = HitZone.TORSO),
  KICK_ROUNDHOUSE(0.48f, 58f, 7.6f, isKick = true, isHeavy = true, targetHitZone = HitZone.HEAD),
}

enum class NpcReactionState {
  STROLLING,
  HANDS_UP_FLINCH,
  FLEEING,
  FIGHTING_BACK,
  COMPANION,
  KNOCKED_DOWN,
}

enum class LootCategory {
  CURRENCY,
  MEDICAL,
  WEAPON,
  AMMO,
  VEST,
  HELMET,
  ATTACHMENT,
  GRENADE,
  GLOO_WALL,
  EVENT_ITEM,
}

enum class LootItemKind(
  val displayName: String,
  val shortLabel: String,
  val category: LootCategory,
  val weapon: WeaponType? = null,
  val armorLevel: Int = 0,
  val maxDurability: Float = 0f,
  val healAmount: Float = 0f,
  val coinValue: Int = 0,
  val modelAssetPath: String? = null,
) {
  COIN("GOLD COIN", "$50", LootCategory.CURRENCY, coinValue = 50),
  MEDKIT("MEDKIT", "+65 HP", LootCategory.MEDICAL, healAmount = 65f),
  GLOO_WALL("GLOO WALL", "GLOO", LootCategory.GLOO_WALL),
  AMMO_PACK("AMMO BOX (+30)", "AMMO", LootCategory.AMMO),
  ATTACHMENT_OPTIC("2X SCOPE & GRIP", "ATTACH", LootCategory.ATTACHMENT),
  FRAG_GRENADE("FRAG GRENADE", "FRAG", LootCategory.GRENADE),
  EVENT_TOKEN("NS ARENA TOKEN", "TOKEN", LootCategory.EVENT_ITEM, coinValue = 75),
  GUN_AK47("AK-47", "AK-47", LootCategory.WEAPON, weapon = WeaponType.AK47, modelAssetPath = "/ak_47_assault_rifle.glb"),
  GUN_HK_G3("HK G3", "G3", LootCategory.WEAPON, weapon = WeaponType.HK_G3, modelAssetPath = "/low-poly_hk_g3.glb"),
  GUN_RPK_16("RPK-16", "RPK-16", LootCategory.WEAPON, weapon = WeaponType.RPK_16, modelAssetPath = "/low-poly_rpk-16.glb"),
  GUN_M60("M60", "M60", LootCategory.WEAPON, weapon = WeaponType.M60, modelAssetPath = "/m60_machine_gun.glb"),
  GUN_MP5("MP5", "MP5", LootCategory.WEAPON, weapon = WeaponType.MP5, modelAssetPath = "/mp5_submachine_gun.glb"),
  GUN_MP40("MP 40", "MP 40", LootCategory.WEAPON, weapon = WeaponType.MP40, modelAssetPath = "/mp_40_submachine_gun.glb"),
  GUN_PP19_BIZON("PP-19 BIZON", "BIZON", LootCategory.WEAPON, weapon = WeaponType.PP19_BIZON, modelAssetPath = "/pp-19_bizon.glb"),
  GUN_SUBMACHINE_GUN("SUBMACHINE GUN", "SMG", LootCategory.WEAPON, weapon = WeaponType.SUBMACHINE_GUN, modelAssetPath = "/submachine_gun.glb"),
  GUN_TOMMY_GUN("TOMMY GUN", "TOMMY", LootCategory.WEAPON, weapon = WeaponType.TOMMY_GUN, modelAssetPath = "/tommy_gun.glb"),
  GUN_TACTICAL_TOMMY("TACTICAL TOMMY", "TAC TOMMY", LootCategory.WEAPON, weapon = WeaponType.TACTICAL_TOMMY, modelAssetPath = "/tactical_tommy_gun.glb"),
  GUN_CLASSIC("GUN", "GUN", LootCategory.WEAPON, weapon = WeaponType.CLASSIC_GUN, modelAssetPath = "/gun.glb"),
  VEST_LV3("LV.3 KEVLAR VEST", "VEST LV3", LootCategory.VEST, armorLevel = 3, maxDurability = 100f),
  VEST_LV4("LV.4 TITAN VEST", "VEST LV4", LootCategory.VEST, armorLevel = 4, maxDurability = 150f),
  HELMET_LV3("LV.3 SPEC HELMET", "HELM LV3", LootCategory.HELMET, armorLevel = 3, maxDurability = 85f),
  HELMET_LV4("LV.4 GOLD HELMET", "HELM LV4", LootCategory.HELMET, armorLevel = 4, maxDurability = 125f),
}

enum class BotTacticalMode {
  LOOTING,
  ROAMING,
  TAKING_COVER,
  HEALING,
  FIGHTING,
  DRIVING_CAR,
}

data class GlooWallState(
  val id: String,
  val ownerId: String,
  var x: Float,
  var y: Float,
  var z: Float,
  val yawRad: Float,
  var hp: Float = 240f,
  val maxHp: Float = 240f,
  var ageSec: Float = 0f,
  val durationSec: Float = 18f,
  val isPlayerOwned: Boolean = false,
)

data class WorldLootItem(
  val uid: String,
  val kind: LootItemKind,
  var x: Float,
  var y: Float,
  var z: Float,
  val houseId: String? = null,
  var pickupCooldownSec: Float = 0f,
)

data class BagItem(
  val uid: String,
  val kind: LootItemKind,
  val durability: Float = kind.maxDurability,
)

data class BulletProjectileState(
  var x: Float,
  var y: Float,
  var z: Float,
  var prevX: Float,
  var prevY: Float,
  var prevZ: Float,
  val vx: Float,
  val vy: Float,
  val vz: Float,
  val damage: Float,
  val knockback: Float,
  var remainingDist: Float,
  var ageSec: Float = 0f,
  val fromEnemy: Boolean = false,
  val fromPlayer: Boolean = !fromEnemy,
  val attackerId: String? = null,
  val attackerName: String? = null,
  val attackerWeapon: WeaponType = WeaponType.FISTS,
  val armorPenetration: Float = 0f,
)

data class HitSparkState(
  val x: Float,
  val y: Float,
  val z: Float,
  val color: FloatArray,
  var ageSec: Float = 0f,
  val durationSec: Float = 0.24f,
)

data class FloatingDamagePopup(
  val id: Long,
  val amount: Int,
  val isHeadshot: Boolean,
  val armorAbsorbed: Boolean,
  val isKillBlow: Boolean,
  val screenXNorm: Float,
  val screenYNorm: Float,
  val progress: Float,
)

data class GlooWallPreviewPose(
  val x: Float,
  val y: Float,
  val z: Float,
  val yawRad: Float,
)

data class FragGrenadeState(
  var x: Float,
  var y: Float,
  var z: Float,
  var vx: Float,
  var vy: Float,
  var vz: Float,
  var fuseSec: Float = 1.35f,
  val blastRadius: Float = 7.5f,
  val maxDamage: Float = 92f,
)

data class VehicleRuntimeState(
  val id: String,
  val displayName: String,
  var x: Float,
  var z: Float,
  var y: Float = 0f,
  var yawRad: Float,
  val bodyColor: FloatArray,
  val trimColor: FloatArray,
  val maxSpeed: Float,
  val accel: Float,
  var isAiTraffic: Boolean = false,
  var waypointIndex: Int = 0,
  val usesInnerLoop: Boolean = false,
  val usesUptownLoop: Boolean = false,
  val usesTownLoop: Boolean = false,
  val driverShirtColor: FloatArray = floatArrayOf(0.95f, 0.45f, 0.35f),
  val appearance: CharacterAppearance = CartoonPresets.CHUBBY_EMERALD,
  var forwardSpeed: Float = 0f,
  var lateralSpeed: Float = 0f,
  var steerAngle: Float = 0f,
  var wheelSpinRad: Float = 0f,
  var pitchRad: Float = 0f,
  var rollRad: Float = 0f,
  var isBraking: Boolean = false,
  var isDrifting: Boolean = false,
  var driverBotId: String? = null,
  var isPoliceCar: Boolean = false,
  var isPoliceDispatched: Boolean = false,
  var officerDisembarked: Boolean = false,
  val modelAssetPath: String? = null,
  var nitroFuel: Float = 100f,
  var isBoosting: Boolean = false,
  var hornTimerSec: Float = 0f,
  var health: Float = 100f,
)

data class BoatRuntimeState(
  val id: String,
  val displayName: String,
  var x: Float,
  var z: Float,
  var yawRad: Float,
  val hullColor: FloatArray,
  val accentColor: FloatArray,
  val maxSpeed: Float,
  var isAiCruise: Boolean = false,
  val routeRadiusX: Float = 96f,
  val routeRadiusZ: Float = 96f,
  var routeAngle: Float = 0f,
  val routeCenterX: Float = 0f,
  val routeCenterZ: Float = 0f,
  val captainShirtColor: FloatArray = floatArrayOf(0.96f, 0.85f, 0.25f),
  val appearance: CharacterAppearance = CartoonPresets.COASTAL_CAPTAIN,
  var forwardSpeed: Float = 0f,
  var lateralSpeed: Float = 0f,
  var steerAngle: Float = 0f,
  var pitchRad: Float = 0f,
  var rollRad: Float = 0f,
  var bobY: Float = 0f,
  var wakeIntensity: Float = 0f,
)

data class PedestrianRuntimeState(
  val id: String,
  val waypoints: List<Pair<Float, Float>>,
  val shirtColor: FloatArray,
  val pantsColor: FloatArray,
  val speed: Float,
  var x: Float,
  var z: Float,
  var y: Float = 0f,
  val appearance: CharacterAppearance = CartoonPresets.LEAN_BUDDY_BLUE,
  val isBraveDefender: Boolean = false,
  val spawnX: Float = x,
  val spawnZ: Float = z,
  var yawRad: Float = 0f,
  var targetIdx: Int = 1,
  var forwardDir: Int = 1,
  var walkCycle: Float = 0f,
  var hp: Float = 100f,
  val maxHp: Float = 100f,
  var reactionState: NpcReactionState = NpcReactionState.STROLLING,
  var panicTimerSec: Float = 0f,
  var downedTimerSec: Float = 0f,
  var respawnTimerSec: Float = 0f,
  var fallProgress: Float = 0f,
  var vx: Float = 0f,
  var vz: Float = 0f,
  var armsUpNorm: Float = 0f,
  var attackMove: CombatMoveType? = null,
  var attackProgress: Float = 0f,
  var attackCooldownSec: Float = 0f,
  var hitReactZone: HitZone = HitZone.NONE,
  var hitReactTimerSec: Float = 0f,
  var hitReactDirSign: Float = 1f,
  var isFriend: Boolean = false,
  var friendSlot: Int = 0,
  var sitProgress: Float = 0f,
  var isHostileTarget: Boolean = false,
  val isRivalFighter: Boolean = false,
  var weapon: WeaponType = WeaponType.FISTS,
  var vestLevel: Int = 0,
  var vestDurability: Float = 0f,
  var helmetLevel: Int = 0,
  var helmetDurability: Float = 0f,
  val isBrBot: Boolean = true,
  var botMode: BotTacticalMode = BotTacticalMode.ROAMING,
  var botMedkits: Int = if (isRivalFighter) 2 else 0,
  var botGlooWalls: Int = if (isRivalFighter) 2 else 1,
  var botBagCount: Int = if (isRivalFighter) 3 else 0,
  var healTimerSec: Float = 0f,
  var glooWallCooldownSec: Float = 0f,
  var coverX: Float = spawnX,
  var coverZ: Float = spawnZ,
  var coverTimerSec: Float = 0f,
  var strafeDirSign: Float = 1f,
  var strafeFlipTimerSec: Float = 0f,
  var targetEnemyBotId: String? = null,
  var targetPlayer: Boolean = false,
  var targetLootUid: String? = null,
  var drivingVehicleId: String? = null,
  var driveTimerSec: Float = 0f,
  var vehicleCooldownSec: Float = 0f,
  var roamTargetX: Float = spawnX,
  var roamTargetZ: Float = spawnZ,
  var roamRefreshSec: Float = 0f,
  var gracePeriodSec: Float = 0f,
  val isPoliceOfficer: Boolean = false,
  var assignedPoliceCarId: String? = null,
  var policeHasGunDrawn: Boolean = false,
  var armReachNorm: Float = 0f,
  var burstShotsRemaining: Int = 0,
  var dodgeCooldownSec: Float = 0f,
  var crouchPeekTimerSec: Float = 0f,
  var flankSideSign: Float = if ((id.hashCode() and 2) == 0) 1f else -1f,
  var lastKnownThreatX: Float = spawnX,
  var lastKnownThreatZ: Float = spawnZ,
  var threatMemorySec: Float = 0f,
)

data class EjectedNpcState(
  val id: String,
  var x: Float,
  var y: Float,
  var z: Float,
  var yawRad: Float,
  val shirtColor: FloatArray,
  val pantsColor: FloatArray,
  val appearance: CharacterAppearance = CartoonPresets.CHUBBY_EMERALD,
  var vx: Float,
  var vy: Float,
  var vz: Float,
  var fallProgress: Float = 0f,
  var ageSec: Float = 0f,
  val inWater: Boolean = false,
  var walkCycle: Float = 0f,
  var hp: Float = 100f,
  var isFleeing: Boolean = false,
  var isDead: Boolean = false,
  var downedAgeSec: Float = 0f,
  var hitReactZone: HitZone = HitZone.NONE,
  var hitReactTimerSec: Float = 0f,
  var hitReactDirSign: Float = 1f,
)

data class CarjackSequenceState(
  val vehicleId: String? = null,
  val boatId: String? = null,
  val targetName: String,
  val npcId: String,
  val startX: Float,
  val startZ: Float,
  var elapsedSec: Float = 0f,
  val durationSec: Float = 0.95f,
)

data class PoliceCaptureSequenceState(
  val officerId: String,
  var elapsedSec: Float = 0f,
  val durationSec: Float = 1.25f,
  var shotFired: Boolean = false,
)

enum class GameMapId(
  val title: String,
  val shortTag: String,
  val subtitle: String,
) {
  NEXTERA("NEXTERA ISLAND", "NEXTERA", "Intellect · Farmtopia · Low Poly City · 15 Buildings"),
  INDIA("INDIA 3D LANDMARK", "INDIA 3D", "Taj Mahal · India Gate · Low Poly City · 15 Buildings"),
}

enum class LobbyDropZone(
  val title: String,
  val subtitle: String,
  val spawnPlaneX: Float,
  val spawnPlaneZ: Float,
) {
  FULL_WORLD("NEXTERA DROP", "Full Island", -210f, -18f),
  KEY_BAYSIDE("FARMTOPIA DROP", "Farmtopia", -148f, 6f),
  GREEN_VALLEY("INTELLECT DROP", "Intellect Ctr", -130f, -150f),
  ROOFTOP_TOWN("RUST TOWN DROP", "Rust & Mortar", 40f, -20f),
}

enum class IndiaDropZone(
  val title: String,
  val subtitle: String,
  val spawnPlaneX: Float,
  val spawnPlaneZ: Float,
) {
  INDIA_FULL("INDIA 3D DROP", "All Bharat", -175f, -35f),
  INDIA_NORTH("TAJ & KASHMIR", "North Heritage", -135f, -125f),
  INDIA_WEST("GATEWAY & UNITY", "West Coast", -185f, -10f),
  INDIA_SOUTH("SOUTH & ISLANDS", "Meenakshi & Cape", -135f, 118f),
}

data class LobbySquadMember(
  val id: String,
  val name: String,
  val badge: String,
  val heroIndex: Int,
  val weapon: WeaponType = WeaponType.AK47,
  val isReady: Boolean = true,
  val isRemoteP2P: Boolean = false,
)

data class RemotePlayerPose(
  val peerId: String,
  val name: String,
  val x: Float,
  val y: Float,
  val z: Float,
  val yawRad: Float,
  val speedNorm: Float = 0f,
  val isSprinting: Boolean = false,
  val isSitting: Boolean = false,
  val dropPhase: DropPhase = DropPhase.GROUND,
  val weapon: WeaponType = WeaponType.FISTS,
  val heroIndex: Int = 2,
  val walkCycle: Float = 0f,
  val isKnocked: Boolean = false,
  val hp: Int = 100,
)

data class GunshotAlertMarker(
  val x: Float,
  val z: Float,
  var ageSec: Float = 0f,
  val durationSec: Float = 1.8f,
)

data class SkydiveSmokePuff(
  var x: Float,
  var y: Float,
  var z: Float,
  var vx: Float,
  var vy: Float,
  var vz: Float,
  var ageSec: Float = 0f,
  val maxAgeSec: Float = 1.25f,
  val startRadius: Float = 0.22f,
  val endRadius: Float = 1.40f,
  val isDiveFlare: Boolean = false,
)

data class ScoreboardRow(
  val name: String,
  val isLocalPlayer: Boolean,
  val isSquad: Boolean,
  val kills: Int,
  val damage: Int,
  val isAlive: Boolean,
)

data class HudSnapshot(
  val isPlaying: Boolean = false,
  val isPaused: Boolean = false,
  val isGunShopOpen: Boolean = false,
  val heroPresetIndex: Int = 0,
  val heroPresetName: String = "VICE HERO",
  val selectedHeroModel: HeroCharacterModel = HeroCharacterModel.CLASSIC_GLB,
  val activeMapId: GameMapId = GameMapId.NEXTERA,
  val lobbyDropZone: LobbyDropZone = LobbyDropZone.FULL_WORLD,
  val indiaDropZone: IndiaDropZone = IndiaDropZone.INDIA_FULL,
  val mapDropTitle: String = "NEXTERA DROP",
  val mapDropSubtitle: String = "Full Island",
  val lobbySquadMembers: List<LobbySquadMember> = emptyList(),
  val isDriving: Boolean = false,
  val isDrivingBoat: Boolean = false,
  val isSwimming: Boolean = false,
  val isSitting: Boolean = false,
  val isProne: Boolean = false,
  val isScoped: Boolean = false,
  val isCarjacking: Boolean = false,
  val carjackTargetName: String? = null,
  val dropPhase: DropPhase = DropPhase.GROUND,
  val isSkydiveDiving: Boolean = false,
  val planeCountdownSec: Int = 0,
  val altitudeMeters: Int = 0,
  val planeX: Float = 0f,
  val planeZ: Float = 0f,
  val planeYawRad: Float = 0f,
  val playerHealth: Int = 200,
  val playerMaxHealth: Int = 200,
  val playerCash: Int = 1200,
  val wantedLevel: Int = 0,
  val equippedWeapon: WeaponType = WeaponType.FISTS,
  val ownedWeapons: Set<WeaponType> = setOf(WeaponType.FISTS),
  val primarySlotWeapon: WeaponType? = null,
  val primarySlotAmmo: Int = 0,
  val primarySlotMaxAmmo: Int = 0,
  val secondarySlotWeapon: WeaponType? = null,
  val secondarySlotAmmo: Int = 0,
  val secondarySlotMaxAmmo: Int = 0,
  val reserveAmmo: Int = 60,
  val activeWeaponSlotIndex: Int = 2,
  val activeAttackMove: CombatMoveType? = null,
  val activeParkourType: ParkourActionType? = null,
  val nearbyParkourLabel: String? = null,
  val activeLandingReaction: LandingReactionType? = null,
  val lastHitBanner: String? = null,
  val nearbyGunShop: Boolean = false,
  val nearbyFriendCandidateId: String? = null,
  val friendCount: Int = 0,
  val panickingNpcCount: Int = 0,
  val npcDefeatedCount: Int = 0,
  val playerX: Float = 0f,
  val playerZ: Float = 0f,
  val playerYawRad: Float = 0f,
  val cameraYawRad: Float = 0f,
  val speedKmh: Int = 0,
  val isSprinting: Boolean = false,
  val isAutoSprinting: Boolean = false,
  val isDrifting: Boolean = false,
  val isVehicleBoosting: Boolean = false,
  val vehicleNitroNorm: Float = 1f,
  val vehicleHp: Int = 100,
  val vehicleGearLabel: String = "N",
  val vehicleHornActive: Boolean = false,
  val activeVehicleName: String? = null,
  val nearbyVehicleName: String? = null,
  val nearbyVehicleOccupied: Boolean = false,
  val nearbyBoatName: String? = null,
  val nearbyBoatOccupied: Boolean = false,
  val insideHouseName: String? = null,
  val zoneName: String = "FARMTOPIA",
  val timePreset: TimeOfDayPreset = TimeOfDayPreset.DAYLIGHT,
  val cameraMode: CameraDistanceMode = CameraDistanceMode.STANDARD,
  val isMuted: Boolean = false,
  val vehiclesMapPos: List<Triple<String, Float, Float>> = emptyList(),
  val boatsMapPos: List<Triple<String, Float, Float>> = emptyList(),
  val pedestriansMapPos: List<Triple<Float, Float, Boolean>> = emptyList(),
  val friendsMapPos: List<Pair<Float, Float>> = emptyList(),
  val gunShopMapPos: Pair<Float, Float> = Pair(-46f, -14f),
  val isBagOpen: Boolean = false,
  val bagItems: List<BagItem> = emptyList(),
  val bagCapacity: Int = 8,
  val isBagFull: Boolean = false,
  val medkitCount: Int = 0,
  val vestLevel: Int = 0,
  val vestDurability: Int = 0,
  val vestMaxDurability: Int = 0,
  val helmetLevel: Int = 0,
  val helmetDurability: Int = 0,
  val helmetMaxDurability: Int = 0,
  val nearbyLootLabel: String? = null,
  val nearbyDoorId: String? = null,
  val nearbyDoorLabel: String? = null,
  val nearbyDoorIsOpen: Boolean = false,
  val lootMapPos: List<Triple<Float, Float, LootCategory>> = emptyList(),
  val rivalsMapPos: List<Pair<Float, Float>> = emptyList(),
  val isPlayerEliminated: Boolean = false,
  val isMatchWon: Boolean = false,
  val totalMatchPlayers: Int = 20,
  val isSpectatingKiller: Boolean = false,
  val eliminatedByName: String? = null,
  val eliminatedByWeapon: WeaponType = WeaponType.FISTS,
  val spectatingTargetName: String? = null,
  val spectatingTargetHp: Int = 0,
  val spectatingTargetWeapon: WeaponType = WeaponType.FISTS,
  val lastMatchCoinsEarned: Int = 0,
  val isStyleShopOpen: Boolean = false,
  val equippedCloth: ClothStyle = ClothStyle.PRESET_DEFAULT,
  val ownedCloths: Set<ClothStyle> = setOf(ClothStyle.PRESET_DEFAULT),
  val equippedHair: HairCustomization = HairCustomization.PRESET_DEFAULT,
  val ownedHairs: Set<HairCustomization> = setOf(HairCustomization.PRESET_DEFAULT),
  val equippedPants: PantsStyle = PantsStyle.PRESET_DEFAULT,
  val ownedPants: Set<PantsStyle> = setOf(PantsStyle.PRESET_DEFAULT),
  val equippedGunSkin: GunSkin = GunSkin.STANDARD_STEEL,
  val ownedGunSkins: Set<GunSkin> = setOf(GunSkin.STANDARD_STEEL),
  val equippedCarSkin: CarSkin = CarSkin.FACTORY_DEFAULT,
  val ownedCarSkins: Set<CarSkin> = setOf(CarSkin.FACTORY_DEFAULT),
  val weatherMode: WeatherMode = WeatherMode.CLEAR_BREEZE,
  val autoWeatherCycle: Boolean = false,
  val rainIntensity: Float = 0f,
  val lightningFlash: Float = 0f,
  val nearbyMarketStallLabel: String? = null,
  val marketBotSummary: String? = null,
  val trainMapPos: Pair<Float, Float>? = null,
  val helicoptersMapPos: List<Pair<Float, Float>> = emptyList(),
  val marketMapPos: Pair<Float, Float> = Pair(-50f, 24f),
  val waterfallMapPos: Pair<Float, Float> = Pair(-48f, -104f),
  val atollMapPos: Pair<Float, Float> = Pair(-218f, 6f),
  val glooWallCount: Int = 0,
  val isHoldingGlooWall: Boolean = false,
  val glooWallsMapPos: List<Pair<Float, Float>> = emptyList(),
  val aliveBotsCount: Int = 0,
  val policeStationMapPos: Pair<Float, Float> = Pair(-12f, 44f),
  val policeChaseActive: Boolean = false,
  val policeNearestDistMeters: Int = 0,
  val policeCarsMapPos: List<Pair<Float, Float>> = emptyList(),
  val policeOfficersMapPos: List<Pair<Float, Float>> = emptyList(),
  val isBeingArrestedByPolice: Boolean = false,
  val wantedDispatchPending: Boolean = false,
  val wantedDispatchRemainingSec: Int = 0,
  val wantedStarsBlinking: Boolean = false,
  val speedMps: Float = 0f,
  val maxSprintSpeedMps: Float = 5.0f,
  val distanceRunMeters: Int = 0,
  val gridCoordLabel: String = "D4",
  val skillKellyEnabled: Boolean = false,
  val skillAlokEnabled: Boolean = false,
  val skillJosephEnabled: Boolean = false,
  val safeZoneCenterX: Float = 0f,
  val safeZoneCenterZ: Float = 0f,
  val safeZoneRadius: Float = 240f,
  val playerInsideSafeZone: Boolean = true,
  val mapAutoSprintTarget: Pair<Float, Float>? = null,
  val playerTrailMapPos: List<Pair<Float, Float>> = emptyList(),
  val magazineAmmo: Int = 0,
  val magazineMax: Int = 0,
  val isReloading: Boolean = false,
  val reloadProgress: Float = 0f,
  val fragGrenadeCount: Int = 2,
  val selectedSingleThrowableIsFrag: Boolean = false,
  val skillKellyCooldownSec: Float = 0f,
  val skillAlokActiveSec: Float = 0f,
  val skillAlokCooldownSec: Float = 0f,
  val skillJosephCooldownSec: Float = 0f,
  val lastHitmarkerTimerSec: Float = 0f,
  val lastHitDamage: Int = 0,
  val lastHitZone: HitZone = HitZone.NONE,
  val lastHitArmorAbsorbed: Boolean = false,
  val playerDamageDealt: Int = 0,
  val lastKillFeedText: String? = null,
  val lastKillFeedTimerSec: Float = 0f,
  val lastKillWasHeadshot: Boolean = false,
  val killCrestTimerSec: Float = 0f,
  val killCrestDurationSec: Float = 1.85f,
  val killCrestWasHeadshot: Boolean = false,
  val killCrestSeq: Int = 0,
  val killCrestTargetName: String? = null,
  val damagePopups: List<FloatingDamagePopup> = emptyList(),
  val gunshotAlertsMapPos: List<Pair<Float, Float>> = emptyList(),
  val scoreboardRows: List<ScoreboardRow> = emptyList(),
  val smartQuickMessageHint: String = "Enemy spotted!",
  val nearbyKnockedFriendId: String? = null,
  val nearbyKnockedFriendName: String? = null,
  val isRevivingFriend: Boolean = false,
  val revivingFriendName: String? = null,
  val reviveProgress: Float = 0f,
  val reviveRemainingSec: Int = 0,
  val isPlayerKnockedDown: Boolean = false,
  val playerKnockBleedoutSec: Int = 0,
  val playerBeingRevivedByName: String? = null,
  val playerBeingRevivedRemainingSec: Int = 0,
  val playerBeingRevivedProgress: Float = 0f,
  val crosshairOnTarget: Boolean = false,
  val crosshairOnHead: Boolean = false,
  val armoryState: ArmoryPersistedState = ArmoryPersistedState(),
  val armoryModifiers: ArmoryCombatModifiers = ArmoryCombatModifiers(),
  val playerDiamonds: Int = 2,
  val showGunInLobby: Boolean = true,
  val showGunOnProfile: Boolean = true,
  val activeEmoteType: EmoteType = EmoteType.NONE,
  val selectedEmoteType: EmoteType = EmoteType.SALUTE,
  val equippedWeaponModelAsset: String? = null,
)

class InputState {
  @Volatile var moveX: Float = 0f
  @Volatile var moveY: Float = 0f
  @Volatile var sprintHeld: Boolean = false
  @Volatile var autoSprint: Boolean = false
  @Volatile var jumpQueued: Boolean = false
  @Volatile var climbQueued: Boolean = false
  @Volatile var punchQueued: Boolean = false
  @Volatile var kickQueued: Boolean = false
  @Volatile var fireHeld: Boolean = false
  @Volatile var fireQueued: Boolean = false

  @Volatile var steerLeft: Boolean = false
  @Volatile var steerRight: Boolean = false
  @Volatile var gasHeld: Boolean = false
  @Volatile var brakeHeld: Boolean = false
  @Volatile var handbrakeHeld: Boolean = false
  @Volatile var boostHeld: Boolean = false

  @Volatile var sensitivityMultiplier: Float = 1.0f
  @Volatile var redDotSensMultiplier: Float = 1.02f
  @Volatile var scope2xSensMultiplier: Float = 0.97f
  @Volatile var scope4xSensMultiplier: Float = 0.92f
  @Volatile var sniperSensMultiplier: Float = 0.84f
  @Volatile var aimPrecisionMode: String = "Default"
  @Volatile var holdFireToScopeSniper: Boolean = true
  @Volatile var dragHeadshotEnabled: Boolean = true
  @Volatile var autoSwitchGun: Boolean = true
  @Volatile var freeLookActive: Boolean = false
  @Volatile var enemyOutlineEnabled: Boolean = false
  @Volatile var graphicsQualityLevel: Int = 2
  @Volatile var collectionSpecialEffects: Boolean = false
  @Volatile var highFpsLevel: Int = 2
  @Volatile var hdTextureEnabled: Boolean = false
  @Volatile var visualEffectsEnabled: Boolean = true
  @Volatile var lobbyStyleDynamic: Boolean = false
  @Volatile var displayOwnLobby: Boolean = false
  @Volatile var displayTeamLeaderLobby: Boolean = false
  @Volatile var gyroscopeEffectInLobby: Boolean = false
  @Volatile var inMatchGyroMode: String = "Off"
  @Volatile var gyroSensitivityMultiplier: Float = 0f
  @Volatile var lobbyGyroYawOffset: Float = 0f
  @Volatile var lobbyGyroPitchOffset: Float = 0f
  @Volatile var autoPickupWeapons: Boolean = true
  @Volatile var autoPickupAmmo: Boolean = true
  @Volatile var autoPickupArmor: Boolean = true
  @Volatile var autoPickupAttachments: Boolean = true
  @Volatile var autoPickupMedkits: Boolean = true
  @Volatile var autoPickupGrenades: Boolean = true
  @Volatile var autoPickupSpecialEquipments: Boolean = true
  @Volatile var autoPickupEventItems: Boolean = true
  @Volatile var autoPickupFastMode: Boolean = true
  @Volatile var autoPickupMaxMedkits: Int = 6
  @Volatile var autoPickupAmmoLimit: Int = 120
  @Volatile var autoPickupAutoReloadOnAmmo: Boolean = true
  @Volatile var autoPickupPriorityOrder: List<String> =
    listOf("WEAPONS", "AMMO", "ARMOR", "ATTACHMENTS", "MEDKITS", "GRENADES", "SPECIAL", "EVENT")
  @Volatile var characterVoicesEnabled: Boolean = true
  @Volatile var playMyEmoteSoundsOnly: Boolean = false
  @Volatile var customQuickMessages: List<String> =
    listOf(
      "Enemy spotted!",
      "Need Medkit!",
      "Move to Safe Zone!",
      "Enemy down!",
      "Help me!",
      "Follow me!",
      "Attack!",
      "Stay together!",
    )
  @Volatile var allowPlayersToFollowInMatch: String = "All Players"
  @Volatile var networkOptimization: Boolean = false

  private var pendingOrbitYaw: Float = 0f
  private var pendingOrbitPitch: Float = 0f
  private var pendingGyroYaw: Float = 0f
  private var pendingGyroPitch: Float = 0f
  private var pendingFreeLookYaw: Float = 0f
  private var pendingFreeLookPitch: Float = 0f
  private var pendingFireDragX: Float = 0f
  private var pendingFireDragY: Float = 0f

  fun effectiveSensitivityFor(isScoped: Boolean, weapon: WeaponType, attachmentTier: Int = 0): Float {
    val raw =
      if (!isScoped) {
        sensitivityMultiplier
      } else {
        when {
          weapon.isMarksman -> sniperSensMultiplier
          weapon.isRifle || weapon.isHeavyMg -> if (attachmentTier >= 2) scope4xSensMultiplier else scope2xSensMultiplier
          else -> redDotSensMultiplier
        }
      }
    return raw.coerceIn(0.30f, 2.2f)
  }

  @Synchronized
  fun addOrbitDelta(dYaw: Float, dPitch: Float) {
    val mult = sensitivityMultiplier.coerceIn(0.35f, 2.2f)
    pendingOrbitYaw += dYaw * mult
    pendingOrbitPitch += dPitch * mult
  }

  @Synchronized
  fun consumeOrbitDelta(): Pair<Float, Float> {
    val out = Pair(pendingOrbitYaw, pendingOrbitPitch)
    pendingOrbitYaw = 0f
    pendingOrbitPitch = 0f
    return out
  }

  @Synchronized
  fun addFireDragDelta(dX: Float, dY: Float) {
    pendingFireDragX += dX
    pendingFireDragY += dY
  }

  @Synchronized
  fun consumeFireDragDelta(): Pair<Float, Float> {
    val out = Pair(pendingFireDragX, pendingFireDragY)
    pendingFireDragX = 0f
    pendingFireDragY = 0f
    return out
  }

  @Synchronized
  fun addGyroDelta(dYawRad: Float, dPitchRad: Float) {
    // Phone-tilt / gyroscope camera control removed: ignore sensor deltas.
    pendingGyroYaw = 0f
    pendingGyroPitch = 0f
  }

  @Synchronized
  fun consumeGyroDelta(): Pair<Float, Float> {
    val out = Pair(pendingGyroYaw, pendingGyroPitch)
    pendingGyroYaw = 0f
    pendingGyroPitch = 0f
    return out
  }

  @Synchronized
  fun addFreeLookDelta(dYaw: Float, dPitch: Float) {
    val mult = sensitivityMultiplier.coerceIn(0.35f, 2.2f)
    pendingFreeLookYaw += dYaw * mult
    pendingFreeLookPitch += dPitch * mult
  }

  @Synchronized
  fun consumeFreeLookDelta(): Pair<Float, Float> {
    val out = Pair(pendingFreeLookYaw, pendingFreeLookPitch)
    pendingFreeLookYaw = 0f
    pendingFreeLookPitch = 0f
    return out
  }
}

class InteractiveDoorRuntimeState(
  val id: String,
  val buildingTag: String,
  val label: String,
  val hingeX: Float,
  val hingeY: Float,
  val hingeZ: Float,
  val width: Float,
  val height: Float,
  val thickness: Float,
  val closedYawDeg: Float,
  val openYawDeg: Float,
  val doorColor: FloatArray,
  val frameColor: FloatArray,
  var isOpen: Boolean = false,
  var openProgress: Float = 0f,
) {
  fun currentYawDeg(): Float = closedYawDeg + (openYawDeg - closedYawDeg) * openProgress

  fun closedCenterX(): Float {
    val rad = kotlin.math.PI.toFloat() * closedYawDeg / 180f
    return hingeX + kotlin.math.cos(rad) * (width * 0.5f)
  }

  fun closedCenterZ(): Float {
    val rad = kotlin.math.PI.toFloat() * closedYawDeg / 180f
    return hingeZ - kotlin.math.sin(rad) * (width * 0.5f)
  }
}
