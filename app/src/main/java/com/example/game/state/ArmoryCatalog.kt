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
  const val DEFAULT_WEAPON_ID = "scar"
  const val DEFAULT_SKIN_ID = "scar_cupid"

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
    defaultOwned: Boolean = false,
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
      // --- RIFLE ---
      ArmoryWeaponDef(
        id = "m4a1",
        name = "M4A1",
        category = ArmoryCategory.RIFLE,
        weaponType = WeaponType.ASSAULT_RIFLE,
        shape = GunSilhouetteShape.M4_CARBINE,
        baseStats = ArmoryBaseStats(53, 56, 77, 54, 62, 30, 48, 0),
        skins =
          listOf(
            skin("m4a1_scorching", "m4a1", "M4A1 - SCORCHING SANDS", "Cobalt & lightning gold carbine", 0, 0xFF1D62C9, 0xFFF3C63F, 0xFF53E4FF, 0xFF288CFF, GunSkin.CYBER_PULSE, ArmoryStatDeltas(rateOfFire = 2, damage = 1, magazine = -1), defaultOwned = true),
            skin("m4a1_griffin", "m4a1", "M4A1 - GRIFFIN'S FURY", "Crimson feather chassis", 0, 0xFFB02235, 0xFFF2BA48, 0xFFFF595E, 0xFFFF4954, GunSkin.CRIMSON_COBRA, ArmoryStatDeltas(damage = 1, range = 1, reloadSpeed = -1), defaultOwned = true),
            skin("m4a1_gen_os", "m4a1", "M4A1 - GENOS EDITION", "Cybernetic titanium barrel", 420, 0xFF2E384D, 0xFFE3E8F2, 0xFF39E8FF, 0xFF19D4FF, GunSkin.CYBER_PULSE, ArmoryStatDeltas(rateOfFire = 2, armorPenetration = 1, movementSpeed = -1)),
            skin("m4a1_factory", "m4a1", "M4A1 - FACTORY STEEL", "Standard tactical issue", 0, 0xFF313640, 0xFF565E6E, 0xFF9EA8BA, 0xFF6B778D, GunSkin.STANDARD_STEEL, ArmoryStatDeltas(), defaultOwned = true),
          ),
      ),
      ArmoryWeaponDef(
        id = "m416",
        name = "M416 ARCANE",
        category = ArmoryCategory.RIFLE,
        weaponType = WeaponType.ASSAULT_RIFLE,
        shape = GunSilhouetteShape.M4_CARBINE,
        baseStats = ArmoryBaseStats(56, 61, 76, 58, 66, 30, 52, 0),
        skins =
          listOf(
            skin(
              id = "m416_arcane",
              weaponId = "m416",
              name = "M416 - ARCANE HEX",
              subtitle = "3D Arcane hextech M416 tactical carbine",
              priceCoins = 0,
              primaryHex = 0xFF2152A8,
              secondaryHex = 0xFFE5AF34,
              accentHex = 0xFF39ECFF,
              auraHex = 0xFF22BFFF,
              gunSkin3D = GunSkin.CYBER_PULSE,
              deltas = ArmoryStatDeltas(damage = 2, rateOfFire = 1, accuracy = 1),
              defaultOwned = true,
              modelAssetPath = "/arcane_x_pubg_m416_gun_skin (4).glb",
            ),
          ),
      ),
      ArmoryWeaponDef(
        id = "ak15",
        name = "AK-15 K",
        category = ArmoryCategory.RIFLE,
        weaponType = WeaponType.ASSAULT_RIFLE,
        shape = GunSilhouetteShape.AK_CLASSIC,
        baseStats = ArmoryBaseStats(64, 54, 74, 48, 63, 30, 44, 0),
        skins =
          listOf(
            skin(
              id = "ak15_lowpoly",
              weaponId = "ak15",
              name = "AK-15 K - SPEC OPS",
              subtitle = "3D polymer & copper tactical AK-15 rifle",
              priceCoins = 0,
              primaryHex = 0xFF2A2D36,
              secondaryHex = 0xFFB85C24,
              accentHex = 0xFFFF9838,
              auraHex = 0xFFE67824,
              gunSkin3D = GunSkin.GOLD_PLATED,
              deltas = ArmoryStatDeltas(damage = 2, armorPenetration = 1),
              defaultOwned = true,
              modelAssetPath = "/low-poly_ak-15_k.glb",
            ),
          ),
      ),
      ArmoryWeaponDef(
        id = "colt_m4a1",
        name = "COLT M4A1",
        category = ArmoryCategory.RIFLE,
        weaponType = WeaponType.ASSAULT_RIFLE,
        shape = GunSilhouetteShape.M4_CARBINE,
        baseStats = ArmoryBaseStats(54, 60, 75, 56, 65, 30, 50, 0),
        skins =
          listOf(
            skin(
              id = "colt_m4a1_lowpoly",
              weaponId = "colt_m4a1",
              name = "COLT M4A1 - STEALTH",
              subtitle = "3D black metal Colt M4A1 assault carbine",
              priceCoins = 0,
              primaryHex = 0xFF252A34,
              secondaryHex = 0xFF5D6678,
              accentHex = 0xFF42E3FF,
              auraHex = 0xFF39B2FF,
              gunSkin3D = GunSkin.STANDARD_STEEL,
              deltas = ArmoryStatDeltas(rateOfFire = 2, accuracy = 1),
              defaultOwned = true,
              modelAssetPath = "/low_poly_colt_m4a1.glb",
            ),
          ),
      ),
      ArmoryWeaponDef(
        id = "ak47",
        name = "AK47",
        category = ArmoryCategory.RIFLE,
        weaponType = WeaponType.ASSAULT_RIFLE,
        shape = GunSilhouetteShape.AK_CLASSIC,
        baseStats = ArmoryBaseStats(61, 52, 72, 42, 62, 30, 41, 0),
        skins =
          listOf(
            skin("ak47_blue_flame", "ak47", "AK47 - BLUE FLAME DRACO", "Evo dragon scale & blue embers", 0, 0xFF19499E, 0xFF121826, 0xFF38D4FF, 0xFF23B5FF, GunSkin.CYBER_PULSE, ArmoryStatDeltas(damage = 1, rateOfFire = 2, movementSpeed = -1), defaultOwned = true),
            skin("ak47_flaming_red", "ak47", "AK47 - FLAMING RED", "Molten crimson & dark obsidian", 0, 0xFFC81E2B, 0xFF1E222B, 0xFFFF6E2E, 0xFFFF4026, GunSkin.CRIMSON_COBRA, ArmoryStatDeltas(damage = 2, range = -1), defaultOwned = true),
            skin("ak47_gold", "ak47", "AK47 - 24K GOLDEN", "Royal gold engraved receiver", 480, 0xFFD99E20, 0xFFFCE274, 0xFFFFD84D, 0xFFFFC125, GunSkin.GOLD_PLATED, ArmoryStatDeltas(damage = 1, accuracy = 1, magazine = -1)),
            skin("ak47_factory", "ak47", "AK47 - FACTORY STEEL", "Classic dark wood & steel", 0, 0xFF34373E, 0xFF6E4325, 0xFF9AA3B3, 0xFF606878, GunSkin.STANDARD_STEEL, ArmoryStatDeltas(), defaultOwned = true),
          ),
      ),
      ArmoryWeaponDef(
        id = "scar",
        name = "SCAR",
        category = ArmoryCategory.RIFLE,
        weaponType = WeaponType.ASSAULT_RIFLE,
        shape = GunSilhouetteShape.SCAR_MODULAR,
        baseStats = ArmoryBaseStats(54, 58, 60, 46, 62, 30, 48, 0),
        skins =
          listOf(
            skin("scar_cupid", "scar", "SCAR - CUPID", "Pink & pearl heart aura assault rifle", 0, 0xFFF273A8, 0xFFFCEEF5, 0xFFFF5CE3, 0xFFFF2EE6, GunSkin.HYPER_VICE, ArmoryStatDeltas(damage = 1, rateOfFire = 2, range = -1), defaultOwned = true, hasHeartDecal = true),
            skin("scar_titan", "scar", "SCAR - TITAN", "Matte obsidian & white tactical plating", 0, 0xFF272B34, 0xFFE5E9F0, 0xFFA4B0C4, 0xFF8393AC, GunSkin.STANDARD_STEEL, ArmoryStatDeltas(damage = 1, rateOfFire = 2, magazine = -1), defaultOwned = true),
            skin("scar_megalodon", "scar", "SCAR - MEGALODON ALPHA", "Shark fin crimson-blue Evo chassis", 520, 0xFF1452A6, 0xFFCC1F36, 0xFF33E2FF, 0xFF1CB8FF, GunSkin.CYBER_PULSE, ArmoryStatDeltas(damage = 1, rateOfFire = 2, reloadSpeed = -1)),
            skin("scar_water", "scar", "SCAR - WATER ELEMENTAL", "Aqua frost crystal barrel finish", 0, 0xFF2372C8, 0xFFE8F4FF, 0xFF42F0FF, 0xFF27CEFF, GunSkin.CYBER_PULSE, ArmoryStatDeltas(rateOfFire = 1, range = 1, magazine = -1), defaultOwned = true),
            skin("scar_phantom", "scar", "SCAR - PHANTOM ASSASSIN", "Deep indigo & shadow violet trim", 380, 0xFF222E6E, 0xFF141826, 0xFF56A8FF, 0xFF4D6DFF, GunSkin.CYBER_PULSE, ArmoryStatDeltas(damage = 2, magazine = -1)),
            skin("scar_golden", "scar", "SCAR - 24K GOLDEN", "Solid gold tactical SCAR frame", 450, 0xFFE5A91C, 0xFFFFEC8C, 0xFFFFD147, 0xFFFFB800, GunSkin.GOLD_PLATED, ArmoryStatDeltas(damage = 1, armorPenetration = 1, accuracy = -1)),
          ),
      ),
      ArmoryWeaponDef(
        id = "groza",
        name = "GROZA",
        category = ArmoryCategory.RIFLE,
        weaponType = WeaponType.ASSAULT_RIFLE,
        shape = GunSilhouetteShape.BULLPUP,
        baseStats = ArmoryBaseStats(63, 60, 77, 56, 60, 30, 48, 0),
        skins =
          listOf(
            skin("groza_booyah", "groza", "GROZA - BOOYAH DAY", "Neon violet & cyber amber bullpup", 0, 0xFF59258F, 0xFF231D30, 0xFFDF52FF, 0xFFCB3BFF, GunSkin.HYPER_VICE, ArmoryStatDeltas(damage = 1, armorPenetration = 1, reloadSpeed = -1), defaultOwned = true),
            skin("groza_opera", "groza", "GROZA - OPERA", "Crimson gold royal trim", 360, 0xFF8B1A26, 0xFFF2C85B, 0xFFFF4D5A, 0xFFFF3846, GunSkin.CRIMSON_COBRA, ArmoryStatDeltas(rateOfFire = 1, accuracy = 1, magazine = -1)),
          ),
      ),
      ArmoryWeaponDef(
        id = "famas",
        name = "FAMAS",
        category = ArmoryCategory.RIFLE,
        weaponType = WeaponType.ASSAULT_RIFLE,
        shape = GunSilhouetteShape.BULLPUP,
        baseStats = ArmoryBaseStats(53, 68, 70, 50, 62, 30, 48, 0),
        skins =
          listOf(
            skin("famas_demonic", "famas", "FAMAS - DEMONIC GRIN", "Black gold tiger tooth bullpup", 0, 0xFF25272F, 0xFFE6BE36, 0xFFFFD84A, 0xFFE3B119, GunSkin.GOLD_PLATED, ArmoryStatDeltas(damage = 1, rateOfFire = 2, magazine = -1), defaultOwned = true),
            skin("famas_moonwalk", "famas", "FAMAS - MOONWALK", "Emerald & chrome cyber trim", 0, 0xFF1F6E58, 0xFFD9EAE5, 0xFF3BF5B8, 0xFF24D89E, GunSkin.NEON_VIPER, ArmoryStatDeltas(accuracy = 2, range = 1, reloadSpeed = -1), defaultOwned = true),
            skin("famas_black_widow", "famas", "FAMAS - BLACK WIDOW", "Venom crimson burst frame", 350, 0xFF1C1C24, 0xFFAD1828, 0xFFFF3448, 0xFFE52236, GunSkin.CRIMSON_COBRA, ArmoryStatDeltas(damage = 2, reloadSpeed = -1)),
          ),
      ),
      ArmoryWeaponDef(
        id = "xm8",
        name = "XM8",
        category = ArmoryCategory.RIFLE,
        weaponType = WeaponType.ASSAULT_RIFLE,
        shape = GunSilhouetteShape.SCAR_MODULAR,
        baseStats = ArmoryBaseStats(57, 60, 65, 62, 72, 25, 48, 0),
        skins =
          listOf(
            skin("xm8_destiny", "xm8", "XM8 - DESTINY GUARDIAN", "Arctic blue lightning Evo XM8", 0, 0xFF1D7BC9, 0xFFEAF7FF, 0xFF3AE8FF, 0xFF29C7FF, GunSkin.CYBER_PULSE, ArmoryStatDeltas(damage = 2, rateOfFire = 1, reloadSpeed = -1), defaultOwned = true),
            skin("xm8_fiery", "xm8", "XM8 - FIERY PUMPKIN", "Blazing orange & charcoal frame", 340, 0xFFE05914, 0xFF1F1D24, 0xFFFF8C26, 0xFFFF6D14, GunSkin.CRIMSON_COBRA, ArmoryStatDeltas(damage = 1, accuracy = 1, magazine = -1)),
          ),
      ),

      // --- MARKSMAN RIFLE ---
      ArmoryWeaponDef(
        id = "woodpecker",
        name = "WOODPECKER",
        category = ArmoryCategory.MARKSMAN_RIFLE,
        weaponType = WeaponType.ASSAULT_RIFLE,
        shape = GunSilhouetteShape.M4_CARBINE,
        baseStats = ArmoryBaseStats(85, 38, 63, 72, 74, 12, 48, 77),
        skins =
          listOf(
            skin("wp_deity", "woodpecker", "WOODPECKER - DEITY WARBLER", "Golden emerald marksman frame", 0, 0xFF1D6E5C, 0xFFF2C849, 0xFF47F5B8, 0xFF30D69A, GunSkin.NEON_VIPER, ArmoryStatDeltas(damage = 1, rateOfFire = 1, magazine = -1), defaultOwned = true),
            skin("wp_ace", "woodpecker", "WOODPECKER - ACE WATER", "High-velocity cobalt barrel", 420, 0xFF1C4E99, 0xFFDAE8FF, 0xFF44DCFF, 0xFF23B8FF, GunSkin.CYBER_PULSE, ArmoryStatDeltas(armorPenetration = 2, range = 1, reloadSpeed = -1)),
          ),
      ),
      ArmoryWeaponDef(
        id = "ac80",
        name = "AC80",
        category = ArmoryCategory.MARKSMAN_RIFLE,
        weaponType = WeaponType.ASSAULT_RIFLE,
        shape = GunSilhouetteShape.SCAR_MODULAR,
        baseStats = ArmoryBaseStats(71, 44, 70, 68, 72, 10, 52, 70),
        skins =
          listOf(
            skin("ac80_pharaoh", "ac80", "AC80 - PHARAOH WINGS", "Sandstone gold & turquoise grip", 0, 0xFFD99E26, 0xFF1B2430, 0xFF35E3C8, 0xFFFFCA45, GunSkin.GOLD_PLATED, ArmoryStatDeltas(damage = 1, accuracy = 1, magazine = -1), defaultOwned = true),
            skin("ac80_crimson", "ac80", "AC80 - ROYAL CRIMSON", "Ruby armored marksman", 360, 0xFF9C1628, 0xFFE8DCE0, 0xFFFF4356, 0xFFFF243B, GunSkin.CRIMSON_COBRA, ArmoryStatDeltas(rateOfFire = 1, armorPenetration = 1, range = -1)),
          ),
      ),
      ArmoryWeaponDef(
        id = "svd",
        name = "SVD",
        category = ArmoryCategory.MARKSMAN_RIFLE,
        weaponType = WeaponType.SNIPER_RIFLE,
        shape = GunSilhouetteShape.AK_CLASSIC,
        baseStats = ArmoryBaseStats(89, 34, 80, 68, 62, 10, 41, 67),
        skins =
          listOf(
            skin("svd_warlord", "svd", "SVD - WARLORD", "Tactical olive & black Dragunov", 0, 0xFF3C4D3B, 0xFF1D2024, 0xFFA2D669, 0xFF83B84F, GunSkin.NEON_VIPER, ArmoryStatDeltas(damage = 1, range = 1, reloadSpeed = -1), defaultOwned = true),
            skin("svd_swordsman", "svd", "SVD - SWORDSMAN LEGENDS", "Blue-silver dragon etching", 440, 0xFF20549E, 0xFFEAEFF8, 0xFF47E6FF, 0xFF29B8FF, GunSkin.CYBER_PULSE, ArmoryStatDeltas(damage = 2, armorPenetration = 1, magazine = -1)),
          ),
      ),

      // --- MACHINE GUN ---
      ArmoryWeaponDef(
        id = "m249",
        name = "M249",
        category = ArmoryCategory.MACHINE_GUN,
        weaponType = WeaponType.ASSAULT_RIFLE,
        shape = GunSilhouetteShape.LMG_HEAVY,
        baseStats = ArmoryBaseStats(57, 61, 73, 56, 54, 100, 32, 0),
        skins =
          listOf(
            skin("m249_crimson", "m249", "M249 - RED FURY", "Heavy box-mag crimson LMG", 0, 0xFFA61A28, 0xFF1E222B, 0xFFFF4D5A, 0xFFFF2D3F, GunSkin.CRIMSON_COBRA, ArmoryStatDeltas(rateOfFire = 1, magazine = 1, movementSpeed = -1), defaultOwned = true),
            skin("m249_gold", "m249", "M249 - GOLD TITAN", "Gilded heavy suppression gun", 490, 0xFFD99E20, 0xFF23252C, 0xFFFFD84D, 0xFFFFC125, GunSkin.GOLD_PLATED, ArmoryStatDeltas(damage = 2, armorPenetration = 1, reloadSpeed = -1)),
          ),
      ),
      ArmoryWeaponDef(
        id = "kord",
        name = "KORD",
        category = ArmoryCategory.MACHINE_GUN,
        weaponType = WeaponType.ASSAULT_RIFLE,
        shape = GunSilhouetteShape.LMG_HEAVY,
        baseStats = ArmoryBaseStats(59, 54, 70, 58, 52, 80, 36, 30),
        skins =
          listOf(
            skin("kord_cyber", "kord", "KORD - CYBER MECH", "Neon teal heavy plasma LMG", 0, 0xFF1A6D8E, 0xFF191D26, 0xFF39F0FF, 0xFF1AE2FF, GunSkin.CYBER_PULSE, ArmoryStatDeltas(damage = 1, accuracy = 1, movementSpeed = -1), defaultOwned = true),
            skin("kord_viper", "kord", "KORD - TOXIC VIPER", "Emerald acid barrel trim", 380, 0xFF1E7B48, 0xFF171A1E, 0xFF3BF5B8, 0xFF25DF9C, GunSkin.NEON_VIPER, ArmoryStatDeltas(rateOfFire = 2, range = -1)),
          ),
      ),

      // --- SUB-MACHINE GUN ---
      ArmoryWeaponDef(
        id = "mp40",
        name = "MP40",
        category = ArmoryCategory.SUB_MACHINE_GUN,
        weaponType = WeaponType.SMG_MICRO,
        shape = GunSilhouetteShape.SMG_COMPACT,
        baseStats = ArmoryBaseStats(48, 83, 22, 42, 75, 20, 48, 0),
        skins =
          listOf(
            skin("mp40_cobra", "mp40", "MP40 - PREDATORY COBRA", "Iconic red-black Cobra Evo SMG", 0, 0xFFD1182C, 0xFF161820, 0xFFFF384D, 0xFFFF1E36, GunSkin.CRIMSON_COBRA, ArmoryStatDeltas(damage = 2, rateOfFire = 1, reloadSpeed = -1), defaultOwned = true),
            skin("mp40_flushing", "mp40", "MP40 - FLUSHING HEART", "Valentine rose gold & pink", 360, 0xFFE65CA0, 0xFFFCEBF4, 0xFFFF6FE4, 0xFFFF3CC8, GunSkin.HYPER_VICE, ArmoryStatDeltas(rateOfFire = 2, accuracy = 1, magazine = -1), hasHeartDecal = true),
            skin("mp40_mechanical", "mp40", "MP40 - MECHANICAL GIRL", "Electric gold & cyan SMG", 0, 0xFF2875BD, 0xFFF2C242, 0xFF42E8FF, 0xFF2BC8FF, GunSkin.CYBER_PULSE, ArmoryStatDeltas(damage = 1, range = 2, reloadSpeed = -1), defaultOwned = true),
          ),
      ),
      ArmoryWeaponDef(
        id = "ump",
        name = "UMP",
        category = ArmoryCategory.SUB_MACHINE_GUN,
        weaponType = WeaponType.SMG_MICRO,
        shape = GunSilhouetteShape.SMG_COMPACT,
        baseStats = ArmoryBaseStats(50, 74, 38, 42, 79, 30, 59, 63),
        skins =
          listOf(
            skin("ump_booyah", "ump", "UMP - BOOYAH DAY", "Black gold armor-piercing UMP", 0, 0xFFD99E1E, 0xFF181A22, 0xFFFFDC52, 0xFFFFBE1F, GunSkin.GOLD_PLATED, ArmoryStatDeltas(damage = 2, rateOfFire = 1, reloadSpeed = -1), defaultOwned = true),
            skin("ump_zebra", "ump", "UMP - ZEBRA PAPERCUT", "Monochrome high-mobility SMG", 320, 0xFFE8EDF5, 0xFF1E222A, 0xFF4CE8FF, 0xFF39C9E8, GunSkin.STANDARD_STEEL, ArmoryStatDeltas(armorPenetration = 2, movementSpeed = 1, range = -1)),
          ),
      ),
      ArmoryWeaponDef(
        id = "vector",
        name = "VECTOR",
        category = ArmoryCategory.SUB_MACHINE_GUN,
        weaponType = WeaponType.SMG_MICRO,
        shape = GunSilhouetteShape.SMG_COMPACT,
        baseStats = ArmoryBaseStats(47, 81, 20, 44, 69, 25, 41, 0),
        skins =
          listOf(
            skin("vector_aquablaze", "vector", "VECTOR - AQUABLAZE", "Neon frost & ember SMG", 0, 0xFF1A6BB8, 0xFFE0F4FF, 0xFF3CEBFF, 0xFF1ECCFF, GunSkin.CYBER_PULSE, ArmoryStatDeltas(damage = 1, range = 1, reloadSpeed = -1), defaultOwned = true),
            skin("vector_taunt", "vector", "VECTOR - VICE TAUNT", "Magenta chrome close-range SMG", 340, 0xFFD9267B, 0xFF1B1626, 0xFFFF52BD, 0xFFFF2496, GunSkin.HYPER_VICE, ArmoryStatDeltas(rateOfFire = 2, magazine = 1, accuracy = -1)),
          ),
      ),

      // --- SHOTGUN ---
      ArmoryWeaponDef(
        id = "m1887",
        name = "M1887",
        category = ArmoryCategory.SHOTGUN,
        weaponType = WeaponType.SHOTGUN,
        shape = GunSilhouetteShape.SHOTGUN_PUMP,
        baseStats = ArmoryBaseStats(100, 40, 21, 10, 79, 2, 55, 28),
        skins =
          listOf(
            skin("m1887_onepunch", "m1887", "M1887 - ONE PUNCH MAN", "Crimson-gold one-tap double barrel", 0, 0xFFCF222E, 0xFFF2C849, 0xFFFF6B35, 0xFFFF3B26, GunSkin.CRIMSON_COBRA, ArmoryStatDeltas(damage = 1, reloadSpeed = 2, accuracy = -1), defaultOwned = true),
            skin("m1887_tropical", "m1887", "M1887 - TROPICAL PARROT", "Emerald cyan island double-barrel", 0, 0xFF1D8C6D, 0xFFF5D453, 0xFF3BF5B8, 0xFF28E0A0, GunSkin.NEON_VIPER, ArmoryStatDeltas(damage = 1, accuracy = 1, range = -1), defaultOwned = true),
            skin("m1887_winter", "m1887", "M1887 - WINTERLANDS", "Frost white & ice blue shotgun", 460, 0xFFDDEEFF, 0xFF1D5299, 0xFF5AEFFF, 0xFF32D2FF, GunSkin.CYBER_PULSE, ArmoryStatDeltas(range = 2, movementSpeed = 1, reloadSpeed = -1)),
          ),
      ),
      ArmoryWeaponDef(
        id = "m1014",
        name = "M1014",
        category = ArmoryCategory.SHOTGUN,
        weaponType = WeaponType.SHOTGUN,
        shape = GunSilhouetteShape.SHOTGUN_PUMP,
        baseStats = ArmoryBaseStats(94, 39, 10, 10, 60, 6, 41, 0),
        skins =
          listOf(
            skin("m1014_green_flame", "m1014", "M1014 - GREEN FLAME DRACO", "Toxic emerald dragon shotgun", 0, 0xFF1E8F50, 0xFF121816, 0xFF42FF96, 0xFF24E87A, GunSkin.NEON_VIPER, ArmoryStatDeltas(damage = 1, rateOfFire = 2, reloadSpeed = -1), defaultOwned = true),
            skin("m1014_underground", "m1014", "M1014 - UNDERGROUND HOWL", "Charred molten beast finish", 390, 0xFFD94A1E, 0xFF1E1A1E, 0xFFFF7A26, 0xFFFF5214, GunSkin.CRIMSON_COBRA, ArmoryStatDeltas(damage = 2, magazine = 1, rateOfFire = -1)),
          ),
      ),
      ArmoryWeaponDef(
        id = "mag7",
        name = "MAG-7",
        category = ArmoryCategory.SHOTGUN,
        weaponType = WeaponType.SHOTGUN,
        shape = GunSilhouetteShape.SMG_COMPACT,
        baseStats = ArmoryBaseStats(89, 53, 15, 17, 79, 8, 55, 0),
        skins =
          listOf(
            skin("mag7_hurricane", "mag7", "MAG-7 - HURRICANE", "Rapid tactical storm shotgun", 0, 0xFF285AA8, 0xFF1E222E, 0xFF4CE3FF, 0xFF2EBFFF, GunSkin.CYBER_PULSE, ArmoryStatDeltas(rateOfFire = 1, accuracy = 1, magazine = -1), defaultOwned = true),
            skin("mag7_executioner", "mag7", "MAG-7 - EXECUTIONER", "Black-gold close assault frame", 350, 0xFF22242C, 0xFFE8B42E, 0xFFFFD147, 0xFFFFAE00, GunSkin.GOLD_PLATED, ArmoryStatDeltas(damage = 2, reloadSpeed = -1)),
          ),
      ),

      // --- SNIPER ---
      ArmoryWeaponDef(
        id = "awm",
        name = "AWM",
        category = ArmoryCategory.SNIPER,
        weaponType = WeaponType.SNIPER_RIFLE,
        shape = GunSilhouetteShape.SNIPER_BOLT,
        baseStats = ArmoryBaseStats(90, 27, 91, 90, 65, 5, 34, 0),
        skins =
          listOf(
            skin("awm_duke", "awm", "AWM - DUKE SWALLOWTAIL", "Amber gold & crimson bolt-action", 0, 0xFFE39E22, 0xFF8C1622, 0xFFFFC842, 0xFFFF961E, GunSkin.GOLD_PLATED, ArmoryStatDeltas(rateOfFire = 2, magazine = 1, reloadSpeed = -1), defaultOwned = true),
            skin("awm_cheetah", "awm", "AWM - CHEETAH", "Golden leopard stealth finish", 0, 0xFFD4A034, 0xFF262018, 0xFFFFD866, 0xFFE8B538, GunSkin.GOLD_PLATED, ArmoryStatDeltas(rateOfFire = 1, reloadSpeed = 2, magazine = -1), defaultOwned = true),
            skin("awm_tengu", "awm", "AWM - TENGU SPIRIT", "Neon crimson cyber sniper", 480, 0xFFB81E2E, 0xFF171A24, 0xFFFF4052, 0xFFFF2438, GunSkin.CRIMSON_COBRA, ArmoryStatDeltas(damage = 1, armorPenetration = 2, movementSpeed = -1)),
          ),
      ),
      ArmoryWeaponDef(
        id = "kar98k",
        name = "KAR98K",
        category = ArmoryCategory.SNIPER,
        weaponType = WeaponType.SNIPER_RIFLE,
        shape = GunSilhouetteShape.SNIPER_BOLT,
        baseStats = ArmoryBaseStats(90, 27, 84, 90, 65, 5, 48, 0),
        skins =
          listOf(
            skin("kar98k_biometric", "kar98k", "KAR98K - BIOMETRIC", "Carbon gold scope rifle", 0, 0xFF282C38, 0xFFE8B838, 0xFF42F0FF, 0xFFFFCA45, GunSkin.CYBER_PULSE, ArmoryStatDeltas(rateOfFire = 2, range = 1, magazine = -1), defaultOwned = true),
            skin("kar98k_shark", "kar98k", "KAR98K - SHARK ATTACK", "Deep ocean steel sniper", 360, 0xFF1E5C9E, 0xFFEBF4FF, 0xFF45E3FF, 0xFF24BEFF, GunSkin.CYBER_PULSE, ArmoryStatDeltas(damage = 1, reloadSpeed = 1, accuracy = -1)),
          ),
      ),
      ArmoryWeaponDef(
        id = "m82b",
        name = "M82B",
        category = ArmoryCategory.SNIPER,
        weaponType = WeaponType.SNIPER_RIFLE,
        shape = GunSilhouetteShape.SNIPER_BOLT,
        baseStats = ArmoryBaseStats(90, 27, 85, 90, 55, 8, 41, 67),
        skins =
          listOf(
            skin("m82b_ballistic", "m82b", "M82B - BALLISTIC TITAN", "Anti-materiel crimson .50 cal", 0, 0xFF9C1826, 0xFF20222A, 0xFFFF4D5A, 0xFFFF2E3B, GunSkin.CRIMSON_COBRA, ArmoryStatDeltas(armorPenetration = 2, damage = 1, movementSpeed = -1), defaultOwned = true),
            skin("m82b_prismatic", "m82b", "M82B - PRISMATIC", "Iridescent cyan & magenta .50", 470, 0xFF2B62CC, 0xFFEB4BB8, 0xFF42F5FF, 0xFFE342FF, GunSkin.HYPER_VICE, ArmoryStatDeltas(rateOfFire = 1, reloadSpeed = 1, magazine = -1)),
          ),
      ),

      // --- PISTOL ---
      ArmoryWeaponDef(
        id = "desert_eagle",
        name = "DESERT EAGLE",
        category = ArmoryCategory.PISTOL,
        weaponType = WeaponType.PISTOL_9MM,
        shape = GunSilhouetteShape.PISTOL_FRAME,
        baseStats = ArmoryBaseStats(90, 33, 74, 45, 76, 7, 69, 0),
        skins =
          listOf(
            skin("deagle_golden", "desert_eagle", "DESERT EAGLE - GOLDEN HAWK", "Solid 24K gold heavy hand cannon", 0, 0xFFE6AC22, 0xFF22242B, 0xFFFFD84D, 0xFFFFB800, GunSkin.GOLD_PLATED, ArmoryStatDeltas(damage = 1, range = 1, reloadSpeed = -1), defaultOwned = true),
            skin("deagle_inferno", "desert_eagle", "DESERT EAGLE - INFERNO", "Molten crimson sidearm", 320, 0xFFC21E2A, 0xFF181A22, 0xFFFF5936, 0xFFFF3824, GunSkin.CRIMSON_COBRA, ArmoryStatDeltas(rateOfFire = 2, magazine = -1)),
          ),
      ),
      ArmoryWeaponDef(
        id = "usp",
        name = "USP",
        category = ArmoryCategory.PISTOL,
        weaponType = WeaponType.PISTOL_9MM,
        shape = GunSilhouetteShape.PISTOL_FRAME,
        baseStats = ArmoryBaseStats(45, 57, 29, 57, 90, 12, 76, 0),
        skins =
          listOf(
            skin("usp_cyber", "usp", "USP - CYBER AGENT", "Tactical neon cyan pistol", 0, 0xFF1C6BB2, 0xFF1B1E28, 0xFF42EFFF, 0xFF1ED6FF, GunSkin.CYBER_PULSE, ArmoryStatDeltas(rateOfFire = 1, accuracy = 1, range = -1), defaultOwned = true),
            skin("usp_cupid", "usp", "USP - ROSE LOVE", "Rose-pink heart sidearm", 280, 0xFFE66AA6, 0xFFFDF0F6, 0xFFFF6FE4, 0xFFFF3AC8, GunSkin.HYPER_VICE, ArmoryStatDeltas(damage = 1, movementSpeed = 1, magazine = -1), hasHeartDecal = true),
          ),
      ),
      ArmoryWeaponDef(
        id = "g18",
        name = "G18",
        category = ArmoryCategory.PISTOL,
        weaponType = WeaponType.PISTOL_9MM,
        shape = GunSilhouetteShape.PISTOL_FRAME,
        baseStats = ArmoryBaseStats(43, 64, 24, 57, 90, 15, 76, 0),
        skins =
          listOf(
            skin("g18_toxic", "g18", "G18 - TOXIC VENOM", "Rapid auto pistol in neon mint", 0, 0xFF1E8E58, 0xFF191C22, 0xFF3BF5B8, 0xFF28E09E, GunSkin.NEON_VIPER, ArmoryStatDeltas(rateOfFire = 2, magazine = 1, accuracy = -1), defaultOwned = true),
            skin("g18_steel", "g18", "G18 - FACTORY STEEL", "Standard dark polymer sidearm", 0, 0xFF343844, 0xFF565E6E, 0xFF9EA8BA, 0xFF707B90, GunSkin.STANDARD_STEEL, ArmoryStatDeltas(), defaultOwned = true),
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
      WeaponType.ASSAULT_RIFLE -> weaponById("scar")
      WeaponType.SMG_MICRO -> weaponById("mp40")
      WeaponType.SHOTGUN -> weaponById("m1887")
      WeaponType.SNIPER_RIFLE -> weaponById("awm")
      WeaponType.PISTOL_9MM -> weaponById("desert_eagle")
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
