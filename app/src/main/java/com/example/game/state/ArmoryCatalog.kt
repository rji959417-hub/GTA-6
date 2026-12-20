package com.example.game.state

import android.content.SharedPreferences

enum class ArmoryCategory(val label: String) {
  RIFLE("RIFLE"),
  MARKSMAN_RIFLE("MARKSMAN\nRIFLE"),
  MACHINE_GUN("MACHINE\nGUN"),
  SUB_MACHINE_GUN("SUB-MACHINE\nGUN"),
  SHOTGUN("SHOTGUN"),
  SNIPER("SNIPER"),
  PISTOL("PISTOL"),
  GALLERY("GALLERY"),
}

enum class ArmoryPreviewMode {
  GUN_ONLY,
  CHARACTER_FULL,
  CHARACTER_ZOOM_HALF,
}

enum class GunSilhouetteShape {
  SCAR_MODULAR,
  AK_CLASSIC,
  M4_CARBINE,
  BULLPUP,
  LMG_HEAVY,
  SMG_COMPACT,
  SHOTGUN_PUMP,
  SNIPER_BOLT,
  PISTOL_FRAME,
}

data class ArmoryBaseStats(
  val damage: Int,
  val rateOfFire: Int,
  val range: Int,
  val accuracy: Int,
  val movementSpeed: Int,
  val magazine: Int,
  val reloadSpeed: Int,
  val armorPenetration: Int,
)

data class ArmoryStatDeltas(
  val damage: Int = 0,
  val rateOfFire: Int = 0,
  val range: Int = 0,
  val accuracy: Int = 0,
  val movementSpeed: Int = 0,
  val magazine: Int = 0,
  val reloadSpeed: Int = 0,
  val armorPenetration: Int = 0,
) {
  operator fun plus(other: ArmoryStatDeltas): ArmoryStatDeltas =
    ArmoryStatDeltas(
      damage = (damage + other.damage).coerceIn(-2, 3),
      rateOfFire = (rateOfFire + other.rateOfFire).coerceIn(-2, 3),
      range = (range + other.range).coerceIn(-2, 3),
      accuracy = (accuracy + other.accuracy).coerceIn(-2, 3),
      movementSpeed = (movementSpeed + other.movementSpeed).coerceIn(-2, 3),
      magazine = (magazine + other.magazine).coerceIn(-2, 3),
      reloadSpeed = (reloadSpeed + other.reloadSpeed).coerceIn(-2, 3),
      armorPenetration = (armorPenetration + other.armorPenetration).coerceIn(-2, 3),
    )

  fun traitBadges(): List<Triple<String, Int, Boolean>> {
    val items = mutableListOf<Triple<String, Int, Boolean>>()
    if (damage != 0) items += Triple("DMG", damage, damage > 0)
    if (rateOfFire != 0) items += Triple("ROF", rateOfFire, rateOfFire > 0)
    if (armorPenetration != 0) items += Triple("PEN", armorPenetration, armorPenetration > 0)
    if (accuracy != 0) items += Triple("ACC", accuracy, accuracy > 0)
    if (range != 0) items += Triple("RNG", range, range > 0)
    if (magazine != 0) items += Triple("MAG", magazine, magazine > 0)
    if (reloadSpeed != 0) items += Triple("RLD", reloadSpeed, reloadSpeed > 0)
    if (movementSpeed != 0) items += Triple("SPD", movementSpeed, movementSpeed > 0)
    return items.take(4)
  }
}

data class ArmorySkinDef(
  val id: String,
  val weaponId: String,
  val name: String,
  val subtitle: String,
  val priceCoins: Int,
  val primaryHex: Long,
  val secondaryHex: Long,
  val accentHex: Long,
  val auraHex: Long,
  val gunSkin3D: GunSkin,
  val deltas: ArmoryStatDeltas,
  val defaultOwned: Boolean = false,
  val hasHeartDecal: Boolean = false,
  val modelAssetPath: String? = null,
)

data class ArmoryWeaponDef(
  val id: String,
  val name: String,
  val category: ArmoryCategory,
  val weaponType: WeaponType,
  val shape: GunSilhouetteShape,
  val baseStats: ArmoryBaseStats,
  val skins: List<ArmorySkinDef>,
)

enum class GunsmithMod(
  val label: String,
  val statHint: String,
  val priceCoins: Int,
  val deltas: ArmoryStatDeltas,
) {
  MUZZLE_BOOSTER("MUZZLE BOOSTER", "+1 Damage", 220, ArmoryStatDeltas(damage = 1)),
  FOREGRIP_PRO("TACTICAL FOREGRIP", "+1 Accuracy", 180, ArmoryStatDeltas(accuracy = 1)),
  EXTENDED_MAG("EXTENDED MAG", "+1 Magazine", 200, ArmoryStatDeltas(magazine = 1)),
  QUICKDRAW_CLIP("QUICKDRAW CLIP", "+1 Reload Speed", 190, ArmoryStatDeltas(reloadSpeed = 1)),
  FMJ_ROUNDS("ARMOR PIERCING FMJ", "+1 Armor Pen", 260, ArmoryStatDeltas(armorPenetration = 1)),
}

data class ArmoryCombatModifiers(
  val damageMult: Float = 1f,
  val fireIntervalMult: Float = 1f,
  val rangeMult: Float = 1f,
  val spreadMult: Float = 1f,
  val moveSpeedMult: Float = 1f,
  val magazineMult: Float = 1f,
  val reloadIntervalMult: Float = 1f,
  val armorPenetrationRatio: Float = 0f,
)

data class ArmoryPersistedState(
  val activeWeaponId: String = ArmoryCatalog.DEFAULT_WEAPON_ID,
  val activeSkinByWeapon: Map<String, String> = mapOf(ArmoryCatalog.DEFAULT_WEAPON_ID to ArmoryCatalog.DEFAULT_SKIN_ID),
  val ownedSkinIds: Set<String> = ArmoryCatalog.defaultOwnedSkinIds(),
  val favoriteSkinIds: Set<String> = setOf(ArmoryCatalog.DEFAULT_SKIN_ID),
  val ownedGunsmithMods: Set<GunsmithMod> = emptySet(),
  val activeGunsmithMods: Set<GunsmithMod> = emptySet(),
  val showGunInLobby: Boolean = true,
  val showGunOnProfile: Boolean = true,
  val playerDiamonds: Int = 2,
)

object ArmoryCatalog {
  const val DEFAULT_WEAPON_ID = "ak47"
  const val DEFAULT_SKIN_ID = "ak47_glb"

  private fun skin(
    id: String,
    weaponId: String,
    name: String,
    subtitle: String,
    priceCoins: Int,
    primaryHex: Long,
    secondaryHex: Long,
    accentHex: Long,
    auraHex: Long,
    gunSkin3D: GunSkin,
    deltas: ArmoryStatDeltas,
    defaultOwned: Boolean = true,
    hasHeartDecal: Boolean = false,
    modelAssetPath: String? = null,
  ) =
    ArmorySkinDef(
      id = id,
      weaponId = weaponId,
      name = name,
      subtitle = subtitle,
      priceCoins = priceCoins,
      primaryHex = primaryHex,
      secondaryHex = secondaryHex,
      accentHex = accentHex,
      auraHex = auraHex,
      gunSkin3D = gunSkin3D,
      deltas = deltas,
      defaultOwned = defaultOwned,
      hasHeartDecal = hasHeartDecal,
      modelAssetPath = modelAssetPath,
    )

  val weapons: List<ArmoryWeaponDef> =
    listOf(
      ArmoryWeaponDef(
        id = "ak47",
        name = "AK-47",
        category = ArmoryCategory.RIFLE,
        weaponType = WeaponType.AK47,
        shape = GunSilhouetteShape.AK_CLASSIC,
        baseStats = ArmoryBaseStats(51, 55, 76, 52, 68, 30, 62, 10),
        skins =
          listOf(
            skin(
              id = "ak47_glb",
              weaponId = "ak47",
              name = "AK 47 Assault Rifle",
              subtitle = "Medium-long range assault rifle · 30-round mag",
              priceCoins = 0,
              primaryHex = 0xFF2B2F38,
              secondaryHex = 0xFF9C6634,
              accentHex = 0xFFFFE14A,
              auraHex = 0xFFFFE14A,
              gunSkin3D = GunSkin.STANDARD_STEEL,
              deltas = ArmoryStatDeltas(),
              defaultOwned = true,
              modelAssetPath = "/ak_47_assault_rifle.glb",
            ),
          ),
      ),
      ArmoryWeaponDef(
        id = "hk_g3",
        name = "HK G3",
        category = ArmoryCategory.RIFLE,
        weaponType = WeaponType.HK_G3,
        shape = GunSilhouetteShape.SCAR_MODULAR,
        baseStats = ArmoryBaseStats(60, 43, 91, 68, 58, 20, 52, 28),
        skins =
          listOf(
            skin(
              id = "hk_g3_glb",
              weaponId = "hk_g3",
              name = "HK G3",
              subtitle = "Long range battle rifle · 20-round mag",
              priceCoins = 0,
              primaryHex = 0xFF2A323D,
              secondaryHex = 0xFF566070,
              accentHex = 0xFFFF6B35,
              auraHex = 0xFFFF6B35,
              gunSkin3D = GunSkin.STANDARD_STEEL,
              deltas = ArmoryStatDeltas(),
              defaultOwned = true,
              modelAssetPath = "/low-poly_hk_g3.glb",
            ),
          ),
      ),
      ArmoryWeaponDef(
        id = "rpk_16",
        name = "RPK-16",
        category = ArmoryCategory.MACHINE_GUN,
        weaponType = WeaponType.RPK_16,
        shape = GunSilhouetteShape.LMG_HEAVY,
        baseStats = ArmoryBaseStats(53, 65, 84, 56, 54, 60, 40, 15),
        skins =
          listOf(
            skin(
              id = "rpk_16_glb",
              weaponId = "rpk_16",
              name = "RPK-16",
              subtitle = "Long range light machine gun · 60-round drum",
              priceCoins = 0,
              primaryHex = 0xFF262B34,
              secondaryHex = 0xFF495262,
              accentHex = 0xFFFFB020,
              auraHex = 0xFFFFB020,
              gunSkin3D = GunSkin.STANDARD_STEEL,
              deltas = ArmoryStatDeltas(),
              defaultOwned = true,
              modelAssetPath = "/low-poly_rpk-16.glb",
            ),
          ),
      ),
      ArmoryWeaponDef(
        id = "m60",
        name = "M60",
        category = ArmoryCategory.MACHINE_GUN,
        weaponType = WeaponType.M60,
        shape = GunSilhouetteShape.LMG_HEAVY,
        baseStats = ArmoryBaseStats(55, 56, 86, 44, 38, 100, 24, 35),
        skins =
          listOf(
            skin(
              id = "m60_glb",
              weaponId = "m60",
              name = "M60 Machine Gun",
              subtitle = "Heavy long range LMG · 100-round belt",
              priceCoins = 0,
              primaryHex = 0xFF23272F,
              secondaryHex = 0xFF6B7280,
              accentHex = 0xFFFF2E54,
              auraHex = 0xFFFF2E54,
              gunSkin3D = GunSkin.STANDARD_STEEL,
              deltas = ArmoryStatDeltas(),
              defaultOwned = true,
              modelAssetPath = "/m60_machine_gun.glb",
            ),
          ),
      ),
      ArmoryWeaponDef(
        id = "mp5",
        name = "MP5",
        category = ArmoryCategory.SUB_MACHINE_GUN,
        weaponType = WeaponType.MP5,
        shape = GunSilhouetteShape.SMG_COMPACT,
        baseStats = ArmoryBaseStats(42, 76, 40, 62, 76, 32, 74, 0),
        skins =
          listOf(
            skin(
              id = "mp5_glb",
              weaponId = "mp5",
              name = "MP5 Submachine Gun",
              subtitle = "Short-mid range SMG · 32-round mag",
              priceCoins = 0,
              primaryHex = 0xFF1F242D,
              secondaryHex = 0xFF4B5563,
              accentHex = 0xFF3DDC84,
              auraHex = 0xFF3DDC84,
              gunSkin3D = GunSkin.STANDARD_STEEL,
              deltas = ArmoryStatDeltas(),
              defaultOwned = true,
              modelAssetPath = "/mp5_submachine_gun.glb",
            ),
          ),
      ),
      ArmoryWeaponDef(
        id = "mp40",
        name = "MP 40",
        category = ArmoryCategory.SUB_MACHINE_GUN,
        weaponType = WeaponType.MP40,
        shape = GunSilhouetteShape.SMG_COMPACT,
        baseStats = ArmoryBaseStats(41, 80, 36, 48, 76, 30, 68, 10),
        skins =
          listOf(
            skin(
              id = "mp40_glb",
              weaponId = "mp40",
              name = "MP 40 Submachine Gun",
              subtitle = "Short range, fast fire · 30-round mag",
              priceCoins = 0,
              primaryHex = 0xFF23262E,
              secondaryHex = 0xFF6B5340,
              accentHex = 0xFFF472B6,
              auraHex = 0xFFF472B6,
              gunSkin3D = GunSkin.STANDARD_STEEL,
              deltas = ArmoryStatDeltas(),
              defaultOwned = true,
              modelAssetPath = "/mp_40_submachine_gun.glb",
            ),
          ),
      ),
      ArmoryWeaponDef(
        id = "pp19_bizon",
        name = "PP-19 BIZON",
        category = ArmoryCategory.SUB_MACHINE_GUN,
        weaponType = WeaponType.PP19_BIZON,
        shape = GunSilhouetteShape.SMG_COMPACT,
        baseStats = ArmoryBaseStats(40, 69, 35, 52, 74, 64, 58, 5),
        skins =
          listOf(
            skin(
              id = "pp19_bizon_glb",
              weaponId = "pp19_bizon",
              name = "PP-19 Bizon",
              subtitle = "Short range · 64-round helical mag",
              priceCoins = 0,
              primaryHex = 0xFF262A33,
              secondaryHex = 0xFF535D6E,
              accentHex = 0xFF60A5FA,
              auraHex = 0xFF60A5FA,
              gunSkin3D = GunSkin.STANDARD_STEEL,
              deltas = ArmoryStatDeltas(),
              defaultOwned = true,
              modelAssetPath = "/pp-19_bizon.glb",
            ),
          ),
      ),
      ArmoryWeaponDef(
        id = "submachine_gun",
        name = "SUBMACHINE GUN",
        category = ArmoryCategory.SUB_MACHINE_GUN,
        weaponType = WeaponType.SUBMACHINE_GUN,
        shape = GunSilhouetteShape.SMG_COMPACT,
        baseStats = ArmoryBaseStats(37, 88, 26, 38, 82, 32, 78, 0),
        skins =
          listOf(
            skin(
              id = "submachine_gun_glb",
              weaponId = "submachine_gun",
              name = "Submachine Gun",
              subtitle = "Very short range, very fast fire · 32-round mag",
              priceCoins = 0,
              primaryHex = 0xFF2A2E37,
              secondaryHex = 0xFF606878,
              accentHex = 0xFFFFFFFF,
              auraHex = 0xFFFFFFFF,
              gunSkin3D = GunSkin.STANDARD_STEEL,
              deltas = ArmoryStatDeltas(),
              defaultOwned = true,
              modelAssetPath = "/submachine_gun.glb",
            ),
          ),
      ),
      ArmoryWeaponDef(
        id = "tommy_gun",
        name = "TOMMY GUN",
        category = ArmoryCategory.SUB_MACHINE_GUN,
        weaponType = WeaponType.TOMMY_GUN,
        shape = GunSilhouetteShape.SMG_COMPACT,
        baseStats = ArmoryBaseStats(44, 75, 43, 70, 68, 50, 52, 6),
        skins =
          listOf(
            skin(
              id = "tommy_gun_glb",
              weaponId = "tommy_gun",
              name = "Tommy Gun",
              subtitle = "Short-mid range heavy hitter · 50-round drum",
              priceCoins = 0,
              primaryHex = 0xFF282B33,
              secondaryHex = 0xFF7D4E2D,
              accentHex = 0xFFC77DFF,
              auraHex = 0xFFC77DFF,
              gunSkin3D = GunSkin.STANDARD_STEEL,
              deltas = ArmoryStatDeltas(),
              defaultOwned = true,
              modelAssetPath = "/tommy_gun.glb",
            ),
          ),
      ),
      ArmoryWeaponDef(
        id = "tactical_tommy",
        name = "TACTICAL TOMMY",
        category = ArmoryCategory.SUB_MACHINE_GUN,
        weaponType = WeaponType.TACTICAL_TOMMY,
        shape = GunSilhouetteShape.SMG_COMPACT,
        baseStats = ArmoryBaseStats(39, 72, 47, 68, 64, 50, 50, 12),
        skins =
          listOf(
            skin(
              id = "tactical_tommy_glb",
              weaponId = "tactical_tommy",
              name = "Tactical Tommy Gun",
              subtitle = "Short-mid range, big drum · 50-round mag",
              priceCoins = 0,
              primaryHex = 0xFF1F242E,
              secondaryHex = 0xFF475569,
              accentHex = 0xFFFF2E9A,
              auraHex = 0xFFFF2E9A,
              gunSkin3D = GunSkin.STANDARD_STEEL,
              deltas = ArmoryStatDeltas(),
              defaultOwned = true,
              modelAssetPath = "/tactical_tommy_gun.glb",
            ),
          ),
      ),
      ArmoryWeaponDef(
        id = "classic_gun",
        name = "Gun",
        category = ArmoryCategory.RIFLE,
        weaponType = WeaponType.CLASSIC_GUN,
        shape = GunSilhouetteShape.M4_CARBINE,
        baseStats = ArmoryBaseStats(45, 60, 80, 74, 66, 30, 68, 8),
        skins =
          listOf(
            skin(
              id = "classic_gun_glb",
              weaponId = "classic_gun",
              name = "Gun",
              subtitle = "All-round scoped carbine · 30-round mag",
              priceCoins = 0,
              primaryHex = 0xFF282D36,
              secondaryHex = 0xFF64748B,
              accentHex = 0xFF22E6FF,
              auraHex = 0xFF22E6FF,
              gunSkin3D = GunSkin.STANDARD_STEEL,
              deltas = ArmoryStatDeltas(),
              defaultOwned = true,
              modelAssetPath = "/gun.glb",
            ),
          ),
      ),
    )

  private val weaponsById: Map<String, ArmoryWeaponDef> = weapons.associateBy { it.id }
  private val skinsById: Map<String, ArmorySkinDef> = weapons.flatMap { it.skins }.associateBy { it.id }

  fun defaultOwnedSkinIds(): Set<String> =
    weapons.flatMap { it.skins }.filter { it.defaultOwned }.map { it.id }.toSet()

  fun weaponById(id: String): ArmoryWeaponDef = weaponsById[id] ?: weaponsById[DEFAULT_WEAPON_ID] ?: weapons.first()

  fun skinById(id: String): ArmorySkinDef = skinsById[id] ?: skinsById[DEFAULT_SKIN_ID] ?: weapons.first().skins.first()

  fun modelAssetPathFor(weaponId: String, skinId: String): String? =
    skinsById[skinId]?.modelAssetPath ?: weaponsById[weaponId]?.skins?.firstOrNull()?.modelAssetPath

  fun weaponAndSkinForModelAsset(assetPath: String?): Pair<ArmoryWeaponDef, ArmorySkinDef>? {
    if (assetPath.isNullOrBlank()) return null
    val normalized = assetPath.trimStart('/').lowercase()
    for (w in weapons) {
      for (s in w.skins) {
        val m = s.modelAssetPath?.trimStart('/')?.lowercase() ?: continue
        if (m == normalized) return Pair(w, s)
      }
    }
    return null
  }

  fun weaponsForCategory(category: ArmoryCategory): List<ArmoryWeaponDef> =
    if (category == ArmoryCategory.GALLERY) weapons else weapons.filter { it.category == category }

  fun defaultWeaponForType(type: WeaponType): ArmoryWeaponDef =
    when (type) {
      WeaponType.AK47 -> weaponById("ak47")
      WeaponType.HK_G3 -> weaponById("hk_g3")
      WeaponType.RPK_16 -> weaponById("rpk_16")
      WeaponType.M60 -> weaponById("m60")
      WeaponType.MP5 -> weaponById("mp5")
      WeaponType.MP40 -> weaponById("mp40")
      WeaponType.PP19_BIZON -> weaponById("pp19_bizon")
      WeaponType.SUBMACHINE_GUN -> weaponById("submachine_gun")
      WeaponType.TOMMY_GUN -> weaponById("tommy_gun")
      WeaponType.TACTICAL_TOMMY -> weaponById("tactical_tommy")
      WeaponType.CLASSIC_GUN -> weaponById("classic_gun")
      WeaponType.FISTS -> weaponById(DEFAULT_WEAPON_ID)
    }

  fun computeModifiers(skin: ArmorySkinDef, mods: Set<GunsmithMod>): ArmoryCombatModifiers {
    var total = skin.deltas
    for (m in mods) {
      total += m.deltas
    }
    val dmgMult = (1f + total.damage * 0.10f).coerceIn(0.78f, 1.45f)
    val fireIntMult = (1f - total.rateOfFire * 0.11f).coerceIn(0.62f, 1.25f)
    val rngMult = (1f + total.range * 0.14f).coerceIn(0.75f, 1.50f)
    val spreadMult = (1f - total.accuracy * 0.20f).coerceIn(0.42f, 1.35f)
    val speedMult = (1f + total.movementSpeed * 0.055f).coerceIn(0.84f, 1.22f)
    val magMult = (1f + total.magazine * 0.18f).coerceIn(0.72f, 1.65f)
    val reloadMult = (1f - total.reloadSpeed * 0.14f).coerceIn(0.58f, 1.28f)
    val armorPen = (total.armorPenetration.coerceAtLeast(0) * 0.16f).coerceIn(0f, 0.55f)
    return ArmoryCombatModifiers(
      damageMult = dmgMult,
      fireIntervalMult = fireIntMult,
      rangeMult = rngMult,
      spreadMult = spreadMult,
      moveSpeedMult = speedMult,
      magazineMult = magMult,
      reloadIntervalMult = reloadMult,
      armorPenetrationRatio = armorPen,
    )
  }
}

object ArmoryStore {
  private const val K_ACTIVE_WEAPON = "armory_active_weapon_id"
  private const val K_ACTIVE_SKIN_PAIRS = "armory_active_skin_pairs"
  private const val K_OWNED_SKINS = "armory_owned_skin_ids"
  private const val K_FAVORITE_SKINS = "armory_favorite_skin_ids"
  private const val K_OWNED_MODS = "armory_owned_gunsmith_mods"
  private const val K_ACTIVE_MODS = "armory_active_gunsmith_mods"
  private const val K_SHOW_LOBBY = "armory_show_in_lobby"
  private const val K_SHOW_PROFILE = "armory_show_on_profile"
  private const val K_DIAMONDS = "armory_player_diamonds"

  fun load(prefs: SharedPreferences?): ArmoryPersistedState {
    if (prefs == null || !prefs.contains(K_ACTIVE_WEAPON)) {
      return ArmoryPersistedState()
    }
    val weaponId = prefs.getString(K_ACTIVE_WEAPON, ArmoryCatalog.DEFAULT_WEAPON_ID).orEmpty()
      .ifBlank { ArmoryCatalog.DEFAULT_WEAPON_ID }
    val pairSet = prefs.getStringSet(K_ACTIVE_SKIN_PAIRS, emptySet()).orEmpty()
    val skinMap = linkedMapOf<String, String>()
    for (entry in pairSet) {
      val idx = entry.indexOf(':')
      if (idx > 0 && idx < entry.length - 1) {
        skinMap[entry.substring(0, idx)] = entry.substring(idx + 1)
      }
    }
    val owned = (prefs.getStringSet(K_OWNED_SKINS, emptySet()).orEmpty() + ArmoryCatalog.defaultOwnedSkinIds()).toSet()
    val favorites = prefs.getStringSet(K_FAVORITE_SKINS, setOf(ArmoryCatalog.DEFAULT_SKIN_ID)).orEmpty()
    val ownedMods =
      prefs.getStringSet(K_OWNED_MODS, emptySet()).orEmpty()
        .mapNotNull { runCatching { GunsmithMod.valueOf(it) }.getOrNull() }
        .toSet()
    val activeMods =
      prefs.getStringSet(K_ACTIVE_MODS, emptySet()).orEmpty()
        .mapNotNull { runCatching { GunsmithMod.valueOf(it) }.getOrNull() }
        .filter { it in ownedMods }
        .toSet()
    return ArmoryPersistedState(
      activeWeaponId = ArmoryCatalog.weaponById(weaponId).id,
      activeSkinByWeapon = skinMap.ifEmpty { mapOf(ArmoryCatalog.DEFAULT_WEAPON_ID to ArmoryCatalog.DEFAULT_SKIN_ID) },
      ownedSkinIds = owned,
      favoriteSkinIds = favorites,
      ownedGunsmithMods = ownedMods,
      activeGunsmithMods = activeMods,
      showGunInLobby = prefs.getBoolean(K_SHOW_LOBBY, true),
      showGunOnProfile = prefs.getBoolean(K_SHOW_PROFILE, true),
      playerDiamonds = prefs.getInt(K_DIAMONDS, 2).coerceAtLeast(0),
    )
  }

  fun save(prefs: SharedPreferences?, state: ArmoryPersistedState) {
    if (prefs == null) return
    val pairs = state.activeSkinByWeapon.entries.map { "${it.key}:${it.value}" }.toSet()
    prefs.edit()
      .putString(K_ACTIVE_WEAPON, state.activeWeaponId)
      .putStringSet(K_ACTIVE_SKIN_PAIRS, pairs)
      .putStringSet(K_OWNED_SKINS, state.ownedSkinIds)
      .putStringSet(K_FAVORITE_SKINS, state.favoriteSkinIds)
      .putStringSet(K_OWNED_MODS, state.ownedGunsmithMods.map { it.name }.toSet())
      .putStringSet(K_ACTIVE_MODS, state.activeGunsmithMods.map { it.name }.toSet())
      .putBoolean(K_SHOW_LOBBY, state.showGunInLobby)
      .putBoolean(K_SHOW_PROFILE, state.showGunOnProfile)
      .putInt(K_DIAMONDS, state.playerDiamonds)
      .apply()
  }
}
