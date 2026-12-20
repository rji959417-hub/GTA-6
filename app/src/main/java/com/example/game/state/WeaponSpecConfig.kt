package com.example.game.state

/**
 * Global balance constants loaded from `weapons.json` ("global" section).
 */
object WeaponGlobalBalance {
  const val DAMAGE_SCALE = 0.28f
  const val FALLOFF_AT_RANGE = 0.6f
  const val PLAYER_MAX_HP = 200f
  const val BOT_MAX_HP = 200f
  const val BOT_DAMAGE_MULT = 0.7f
  const val BOT_SPREAD_MULT = 1.5f
  const val BOT_REACTION_SEC = 0.35f
  const val HEAL_MULT = 2.0f

  /**
   * Computes real damage per hit after applying [DAMAGE_SCALE] and distance falloff
   * interpolating linearly from `1.0f` at 0m down to [FALLOFF_AT_RANGE] at `maxRangeM`.
   */
  fun computeRealDamage(baseDamage: Float, traveledDistM: Float, maxRangeM: Float): Float {
    val safeRange = maxRangeM.coerceAtLeast(1f)
    val t = (traveledDistM / safeRange).coerceIn(0f, 1f)
    val falloff = 1f + (FALLOFF_AT_RANGE - 1f) * t
    return baseDamage * DAMAGE_SCALE * falloff
  }
}

enum class WeaponHoldStyle(val id: String) {
  MELEE("melee"),
  RIFLE("rifle"),
  SMG("smg"),
  LMG("lmg"),
}

/**
 * Exact GLB orientation, cleanup, scaling, and grip-anchor metadata from `weapons.json`.
 */
data class WeaponModelSpec(
  val file: String,
  val muzzleAxis: String,
  val upAxis: String,
  val lengthM: Float,
  val gripFracFromStock: Float,
  val gripHeightFrac: Float,
  val leftGripFracFromStock: Float,
  val leftGripHeightFrac: Float,
  val extraRotationDegX: Float = 0f,
  val extraRotationDegY: Float = 0f,
  val extraRotationDegZ: Float = 0f,
  val hideNodes: Set<String> = emptySet(),
  val hideNameContains: List<String> = emptyList(),
)

/**
 * Complete typed weapon specification from `weapons.json`.
 * Note: `pendingWeapons` (AWM, M1887, UMP, AN94, XM8, Groza, SCAR, M4A1) have no GLB model yet
 * and are intentionally omitted.
 */
data class WeaponSpecEntry(
  val id: String,
  val weaponType: WeaponType,
  val displayName: String,
  val role: String,
  val weaponClass: String,
  val fireMode: String,
  val damage: Float,
  val rangeM: Float,
  val rpm: Float,
  val attacksPerSec: Float,
  val spreadDeg: Float,
  val recoilKickDeg: Float,
  val magSize: Int,
  val reloadSec: Float,
  val moveSpeedMult: Float,
  val armorPen: Float,
  val holdStyle: WeaponHoldStyle,
  val bulletSpeedMps: Float,
  val tracerColorHex: Long,
  val muzzleFlashColorHex: Long,
  val accentColorHex: Long,
  val muzzleFlashScale: Float,
  val tracerWidthM: Float,
  val model: WeaponModelSpec?,
) {
  val fireIntervalSec: Float
    get() =
      when {
        attacksPerSec > 0f -> 1f / attacksPerSec
        rpm > 0f -> 60f / rpm
        else -> 0.5f
      }

  val spreadRad: Float
    get() = Math.toRadians(spreadDeg.toDouble()).toFloat()

  fun tracerColorRgb(): FloatArray = hexToRgbFloat(tracerColorHex)

  fun muzzleFlashColorRgb(): FloatArray = hexToRgbFloat(muzzleFlashColorHex)
}

fun hexToRgbFloat(argbHex: Long): FloatArray =
  floatArrayOf(
    ((argbHex shr 16) and 0xFFL).toFloat() / 255f,
    ((argbHex shr 8) and 0xFFL).toFloat() / 255f,
    (argbHex and 0xFFL).toFloat() / 255f,
  )

object WeaponSpecConfig {

  val ALL_SPECS: List<WeaponSpecEntry> =
    listOf(
      WeaponSpecEntry(
        id = "Fist",
        weaponType = WeaponType.FISTS,
        displayName = "Fist",
        role = "Close-quarters melee",
        weaponClass = "melee",
        fireMode = "melee",
        damage = 38f,
        rangeM = 1.4f,
        rpm = 0f,
        attacksPerSec = 1.81f,
        spreadDeg = 0f,
        recoilKickDeg = 0f,
        magSize = 0,
        reloadSec = 0f,
        moveSpeedMult = 1.099f,
        armorPen = 0f,
        holdStyle = WeaponHoldStyle.MELEE,
        bulletSpeedMps = 0f,
        tracerColorHex = 0xFFFFFFFF,
        muzzleFlashColorHex = 0xFFFFFFFF,
        accentColorHex = 0xFFFFFFFF,
        muzzleFlashScale = 0f,
        tracerWidthM = 0f,
        model = null,
      ),
      WeaponSpecEntry(
        id = "HK_G3",
        weaponType = WeaponType.HK_G3,
        displayName = "HK G3",
        role = "Long range battle rifle",
        weaponClass = "rifle",
        fireMode = "auto",
        damage = 60f,
        rangeM = 135f,
        rpm = 430f,
        attacksPerSec = 0f,
        spreadDeg = 2.6f,
        recoilKickDeg = 0.62f,
        magSize = 20,
        reloadSec = 2.9f,
        moveSpeedMult = 0.99f,
        armorPen = 0.28f,
        holdStyle = WeaponHoldStyle.RIFLE,
        bulletSpeedMps = 800f,
        tracerColorHex = 0xFFFF6B35,
        muzzleFlashColorHex = 0xFFFF6B35,
        accentColorHex = 0xFFFF6B35,
        muzzleFlashScale = 1.2f,
        tracerWidthM = 0.05f,
        model =
          WeaponModelSpec(
            file = "low-poly_hk_g3.glb",
            muzzleAxis = "+x",
            upAxis = "+y",
            lengthM = 1.02f,
            gripFracFromStock = 0.28f,
            gripHeightFrac = 0.55f,
            leftGripFracFromStock = 0.70f,
            leftGripHeightFrac = 0.72f,
            hideNodes = setOf("Object_4", "Object_5", "Object_7", "Object_9", "Object_10", "Object_11"),
          ),
      ),
      WeaponSpecEntry(
        id = "M60",
        weaponType = WeaponType.M60,
        displayName = "M60 Machine Gun",
        role = "Heavy long range machine gun (slow, 100 rounds)",
        weaponClass = "machinegun",
        fireMode = "auto",
        damage = 55f,
        rangeM = 128f,
        rpm = 560f,
        attacksPerSec = 0f,
        spreadDeg = 4.6f,
        recoilKickDeg = 0.5f,
        magSize = 100,
        reloadSec = 5.5f,
        moveSpeedMult = 0.86f,
        armorPen = 0.35f,
        holdStyle = WeaponHoldStyle.LMG,
        bulletSpeedMps = 850f,
        tracerColorHex = 0xFFFF2E54,
        muzzleFlashColorHex = 0xFFFF2E54,
        accentColorHex = 0xFFFF2E54,
        muzzleFlashScale = 1.5f,
        tracerWidthM = 0.07f,
        model =
          WeaponModelSpec(
            file = "m60_machine_gun.glb",
            muzzleAxis = "-x",
            upAxis = "+y",
            lengthM = 1.1f,
            gripFracFromStock = 0.50f,
            gripHeightFrac = 0.50f,
            leftGripFracFromStock = 0.66f,
            leftGripHeightFrac = 0.45f,
            hideNameContains = listOf("bullet"),
          ),
      ),
      WeaponSpecEntry(
        id = "RPK16",
        weaponType = WeaponType.RPK_16,
        displayName = "RPK-16",
        role = "Long range light machine gun",
        weaponClass = "machinegun",
        fireMode = "auto",
        damage = 53f,
        rangeM = 125f,
        rpm = 650f,
        attacksPerSec = 0f,
        spreadDeg = 3.6f,
        recoilKickDeg = 0.4f,
        magSize = 60,
        reloadSec = 3.6f,
        moveSpeedMult = 0.97f,
        armorPen = 0.15f,
        holdStyle = WeaponHoldStyle.LMG,
        bulletSpeedMps = 720f,
        tracerColorHex = 0xFFFFB020,
        muzzleFlashColorHex = 0xFFFFB020,
        accentColorHex = 0xFFFFB020,
        muzzleFlashScale = 1.2f,
        tracerWidthM = 0.05f,
        model =
          WeaponModelSpec(
            file = "low-poly_rpk-16.glb",
            muzzleAxis = "+x",
            upAxis = "+y",
            lengthM = 0.95f,
            gripFracFromStock = 0.26f,
            gripHeightFrac = 0.55f,
            leftGripFracFromStock = 0.58f,
            leftGripHeightFrac = 0.72f,
            hideNodes =
              setOf("Object_36", "Object_37", "Object_39", "Object_44", "Object_45", "Object_46", "Object_47"),
          ),
      ),
      WeaponSpecEntry(
        id = "AK47",
        weaponType = WeaponType.AK47,
        displayName = "AK 47 Assault Rifle",
        role = "Medium-long range assault rifle",
        weaponClass = "rifle",
        fireMode = "auto",
        damage = 51f,
        rangeM = 112f,
        rpm = 549f,
        attacksPerSec = 0f,
        spreadDeg = 3.96f,
        recoilKickDeg = 0.35f,
        magSize = 30,
        reloadSec = 2.4f,
        moveSpeedMult = 1.038f,
        armorPen = 0.1f,
        holdStyle = WeaponHoldStyle.RIFLE,
        bulletSpeedMps = 715f,
        tracerColorHex = 0xFFFFE14A,
        muzzleFlashColorHex = 0xFFFFE14A,
        accentColorHex = 0xFFFFE14A,
        muzzleFlashScale = 1.1f,
        tracerWidthM = 0.045f,
        model =
          WeaponModelSpec(
            file = "ak_47_assault_rifle.glb",
            muzzleAxis = "+z",
            upAxis = "+y",
            lengthM = 0.95f,
            gripFracFromStock = 0.30f,
            gripHeightFrac = 0.55f,
            leftGripFracFromStock = 0.70f,
            leftGripHeightFrac = 0.75f,
          ),
      ),
      WeaponSpecEntry(
        id = "GUN",
        weaponType = WeaponType.CLASSIC_GUN,
        displayName = "Gun",
        role = "All-round scoped carbine",
        weaponClass = "rifle",
        fireMode = "auto",
        damage = 45f,
        rangeM = 118f,
        rpm = 600f,
        attacksPerSec = 0f,
        spreadDeg = 2.2f,
        recoilKickDeg = 0.3f,
        magSize = 30,
        reloadSec = 2.1f,
        moveSpeedMult = 1.03f,
        armorPen = 0.08f,
        holdStyle = WeaponHoldStyle.RIFLE,
        bulletSpeedMps = 900f,
        tracerColorHex = 0xFF22E6FF,
        muzzleFlashColorHex = 0xFF22E6FF,
        accentColorHex = 0xFF22E6FF,
        muzzleFlashScale = 1.0f,
        tracerWidthM = 0.04f,
        model =
          WeaponModelSpec(
            file = "gun.glb",
            muzzleAxis = "+z",
            upAxis = "+y",
            lengthM = 0.85f,
            gripFracFromStock = 0.30f,
            gripHeightFrac = 0.55f,
            leftGripFracFromStock = 0.62f,
            leftGripHeightFrac = 0.40f,
            extraRotationDegX = -10f,
          ),
      ),
      WeaponSpecEntry(
        id = "TOMMY_GUN",
        weaponType = WeaponType.TOMMY_GUN,
        displayName = "Tommy Gun",
        role = "Short-mid range heavy hitter",
        weaponClass = "smg",
        fireMode = "auto",
        damage = 44f,
        rangeM = 64f,
        rpm = 746f,
        attacksPerSec = 0f,
        spreadDeg = 2.4f,
        recoilKickDeg = 0.22f,
        magSize = 50,
        reloadSec = 2.9f,
        moveSpeedMult = 1.038f,
        armorPen = 0.06f,
        holdStyle = WeaponHoldStyle.SMG,
        bulletSpeedMps = 280f,
        tracerColorHex = 0xFFC77DFF,
        muzzleFlashColorHex = 0xFFC77DFF,
        accentColorHex = 0xFFC77DFF,
        muzzleFlashScale = 1.0f,
        tracerWidthM = 0.04f,
        model =
          WeaponModelSpec(
            file = "tommy_gun.glb",
            muzzleAxis = "+x",
            upAxis = "+y",
            lengthM = 0.85f,
            gripFracFromStock = 0.40f,
            gripHeightFrac = 0.55f,
            leftGripFracFromStock = 0.62f,
            leftGripHeightFrac = 0.45f,
            hideNameContains = listOf("bullet"),
          ),
      ),
      WeaponSpecEntry(
        id = "MP5",
        weaponType = WeaponType.MP5,
        displayName = "MP5 Submachine Gun",
        role = "Short-mid range SMG",
        weaponClass = "smg",
        fireMode = "auto",
        damage = 42f,
        rangeM = 59f,
        rpm = 762f,
        attacksPerSec = 0f,
        spreadDeg = 3.19f,
        recoilKickDeg = 0.24f,
        magSize = 32,
        reloadSec = 1.7f,
        moveSpeedMult = 1.082f,
        armorPen = 0.0f,
        holdStyle = WeaponHoldStyle.SMG,
        bulletSpeedMps = 400f,
        tracerColorHex = 0xFF3DDC84,
        muzzleFlashColorHex = 0xFF3DDC84,
        accentColorHex = 0xFF3DDC84,
        muzzleFlashScale = 0.8f,
        tracerWidthM = 0.03f,
        model =
          WeaponModelSpec(
            file = "mp5_submachine_gun.glb",
            muzzleAxis = "+z",
            upAxis = "+y",
            lengthM = 0.68f,
            gripFracFromStock = 0.43f,
            gripHeightFrac = 0.55f,
            leftGripFracFromStock = 0.80f,
            leftGripHeightFrac = 0.60f,
          ),
      ),
      WeaponSpecEntry(
        id = "MP40",
        weaponType = WeaponType.MP40,
        displayName = "MP 40 Submachine Gun",
        role = "Short range, fast fire",
        weaponClass = "smg",
        fireMode = "auto",
        damage = 41f,
        rangeM = 54f,
        rpm = 799f,
        attacksPerSec = 0f,
        spreadDeg = 4.26f,
        recoilKickDeg = 0.26f,
        magSize = 30,
        reloadSec = 2.1f,
        moveSpeedMult = 1.082f,
        armorPen = 0.1f,
        holdStyle = WeaponHoldStyle.SMG,
        bulletSpeedMps = 380f,
        tracerColorHex = 0xFFF472B6,
        muzzleFlashColorHex = 0xFFF472B6,
        accentColorHex = 0xFFF472B6,
        muzzleFlashScale = 0.8f,
        tracerWidthM = 0.03f,
        model =
          WeaponModelSpec(
            file = "mp_40_submachine_gun.glb",
            muzzleAxis = "+z",
            upAxis = "+y",
            lengthM = 0.63f,
            gripFracFromStock = 0.40f,
            gripHeightFrac = 0.55f,
            leftGripFracFromStock = 0.60f,
            leftGripHeightFrac = 0.55f,
            hideNameContains = listOf("bullet", "mag_mp40"),
          ),
      ),
      WeaponSpecEntry(
        id = "BIZON",
        weaponType = WeaponType.PP19_BIZON,
        displayName = "PP-19 Bizon",
        role = "Short range, 64-round helical magazine",
        weaponClass = "smg",
        fireMode = "auto",
        damage = 40f,
        rangeM = 52f,
        rpm = 690f,
        attacksPerSec = 0f,
        spreadDeg = 3.9f,
        recoilKickDeg = 0.26f,
        magSize = 64,
        reloadSec = 2.6f,
        moveSpeedMult = 1.07f,
        armorPen = 0.05f,
        holdStyle = WeaponHoldStyle.SMG,
        bulletSpeedMps = 330f,
        tracerColorHex = 0xFF60A5FA,
        muzzleFlashColorHex = 0xFF60A5FA,
        accentColorHex = 0xFF60A5FA,
        muzzleFlashScale = 0.8f,
        tracerWidthM = 0.03f,
        model =
          WeaponModelSpec(
            file = "pp-19_bizon.glb",
            muzzleAxis = "+x",
            upAxis = "+y",
            lengthM = 0.70f,
            gripFracFromStock = 0.37f,
            gripHeightFrac = 0.55f,
            leftGripFracFromStock = 0.75f,
            leftGripHeightFrac = 0.55f,
          ),
      ),
      WeaponSpecEntry(
        id = "TACTICAL_TOMMY",
        weaponType = WeaponType.TACTICAL_TOMMY,
        displayName = "Tactical Tommy Gun",
        role = "Short-mid range, big drum",
        weaponClass = "smg",
        fireMode = "auto",
        damage = 39f,
        rangeM = 70f,
        rpm = 720f,
        attacksPerSec = 0f,
        spreadDeg = 2.6f,
        recoilKickDeg = 0.22f,
        magSize = 50,
        reloadSec = 3.0f,
        moveSpeedMult = 1.02f,
        armorPen = 0.12f,
        holdStyle = WeaponHoldStyle.SMG,
        bulletSpeedMps = 450f,
        tracerColorHex = 0xFFFF2E9A,
        muzzleFlashColorHex = 0xFFFF2E9A,
        accentColorHex = 0xFFFF2E9A,
        muzzleFlashScale = 0.9f,
        tracerWidthM = 0.035f,
        model =
          WeaponModelSpec(
            file = "tactical_tommy_gun.glb",
            muzzleAxis = "+z",
            upAxis = "+y",
            lengthM = 0.85f,
            gripFracFromStock = 0.43f,
            gripHeightFrac = 0.55f,
            leftGripFracFromStock = 0.74f,
            leftGripHeightFrac = 0.65f,
          ),
      ),
      WeaponSpecEntry(
        id = "SUBMACHINE_GUN",
        weaponType = WeaponType.SUBMACHINE_GUN,
        displayName = "Submachine Gun",
        role = "Very short range, very fast fire",
        weaponClass = "smg",
        fireMode = "auto",
        damage = 37f,
        rangeM = 38f,
        rpm = 880f,
        attacksPerSec = 0f,
        spreadDeg = 5.2f,
        recoilKickDeg = 0.28f,
        magSize = 32,
        reloadSec = 1.5f,
        moveSpeedMult = 1.1f,
        armorPen = 0.0f,
        holdStyle = WeaponHoldStyle.SMG,
        bulletSpeedMps = 360f,
        tracerColorHex = 0xFFFFFFFF,
        muzzleFlashColorHex = 0xFFFFFFFF,
        accentColorHex = 0xFFFFFFFF,
        muzzleFlashScale = 0.7f,
        tracerWidthM = 0.03f,
        model =
          WeaponModelSpec(
            file = "submachine_gun.glb",
            muzzleAxis = "+x",
            upAxis = "+y",
            lengthM = 0.32f,
            gripFracFromStock = 0.15f,
            gripHeightFrac = 0.70f,
            leftGripFracFromStock = 0.65f,
            leftGripHeightFrac = 0.55f,
          ),
      ),
    )

  private val byTypeMap: Map<WeaponType, WeaponSpecEntry> = ALL_SPECS.associateBy { it.weaponType }
  private val byFileMap: Map<String, WeaponSpecEntry> =
    ALL_SPECS.mapNotNull { entry ->
      entry.model?.file?.lowercase()?.let { it to entry }
    }.toMap()

  fun byWeaponType(type: WeaponType): WeaponSpecEntry = byTypeMap[type] ?: ALL_SPECS.first()

  fun byAssetPath(assetPath: String?): WeaponModelSpec? {
    if (assetPath.isNullOrBlank()) return null
    val key = assetPath.trimStart('/').substringAfterLast('/').lowercase()
    return byFileMap[key]?.model
  }
}
