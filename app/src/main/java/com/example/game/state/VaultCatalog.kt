package com.example.game.state

import android.content.SharedPreferences

enum class VaultCategory(
  val label: String,
  val searchHint: String,
  val defaultNewBadge: Boolean = false,
) {
  FASHION("FASHION", "Search outfit name"),
  EMOTE("EMOTE", "Search emote name", defaultNewBadge = true),
  POSTURE("POSTURE", "Search posture name"),
  SKILL_SKIN("SKILL SKIN", "Search skill skin"),
  COLLECTION("COLLECTION", "Search collection item"),
  VEHICLE("VEHICLE", "Search vehicle skin"),
  PROFILE("PROFILE", "Search profile item"),
  OTHERS("OTHERS", "Search crates & tokens"),
}

enum class VaultSubCategory(
  val label: String,
  val category: VaultCategory,
) {
  // FASHION (exact 8 vertical sub-category slots from reference)
  BUNDLES("Bundles", VaultCategory.FASHION),
  HAIR("Hair", VaultCategory.FASHION),
  MASK("Mask", VaultCategory.FASHION),
  FACEPAINT("Facepaint", VaultCategory.FASHION),
  TOP("Top", VaultCategory.FASHION),
  BOTTOM("Bottom", VaultCategory.FASHION),
  SHOES("Shoes", VaultCategory.FASHION),
  FULL_OUTFIT("Outfit", VaultCategory.FASHION),

  // EMOTE
  ALL_EMOTES("All", VaultCategory.EMOTE),
  SOLO_EMOTE("Solo", VaultCategory.EMOTE),
  GROUP_EMOTE("Duo/Squad", VaultCategory.EMOTE),
  ARRIVAL("Arrival", VaultCategory.EMOTE),

  // POSTURE
  LOBBY_POSTURE("Lobby", VaultCategory.POSTURE),
  MVP_POSTURE("MVP", VaultCategory.POSTURE),
  DUO_POSTURE("Duo", VaultCategory.POSTURE),

  // SKILL SKIN
  ACTIVE_SKILL("Active", VaultCategory.SKILL_SKIN),
  PASSIVE_SKILL("Passive", VaultCategory.SKILL_SKIN),

  // COLLECTION
  BACKPACK("Backpack", VaultCategory.COLLECTION),
  LOOT_BOX("Loot Box", VaultCategory.COLLECTION),
  SKYBOARD("Skyboard", VaultCategory.COLLECTION),
  PARACHUTE("Parachute", VaultCategory.COLLECTION),
  GRENADE_SKIN("Grenade", VaultCategory.COLLECTION),
  GLOO_WALL("Gloo Wall", VaultCategory.COLLECTION),

  // VEHICLE
  SPORTS_CAR("Sports Car", VaultCategory.VEHICLE),
  MONSTER_TRUCK("Monster", VaultCategory.VEHICLE),
  JEEP("Jeep", VaultCategory.VEHICLE),
  MOTORBIKE("Motorbike", VaultCategory.VEHICLE),
  PICKUP("Pickup", VaultCategory.VEHICLE),

  // PROFILE
  AVATAR("Avatar", VaultCategory.PROFILE),
  BANNER("Banner", VaultCategory.PROFILE),
  BATTLE_TAG("Title", VaultCategory.PROFILE),
  PIN("Pin", VaultCategory.PROFILE),

  // OTHERS
  CRATES("Crates", VaultCategory.OTHERS),
  TOKENS("Tokens", VaultCategory.OTHERS),
  FRAGMENTS("Fragments", VaultCategory.OTHERS),
  VOUCHERS("Vouchers", VaultCategory.OTHERS);

  companion object {
    fun forCategory(category: VaultCategory): List<VaultSubCategory> =
      entries.filter { it.category == category }
  }
}

enum class VaultRarity(
  val label: String,
  val barColorHex: Long,
  val cardTintHex: Long,
) {
  ALL("ALL RARITY", 0xFFFFFFFF, 0xFF1A1D28),
  MYTHIC("MYTHIC", 0xFFFF3A44, 0xFF33141B),
  LEGENDARY("LEGENDARY", 0xFFFFB800, 0xFF302412),
  EPIC("EPIC", 0xFFD93BFF, 0xFF2B1533),
  RARE("RARE", 0xFF33B8FF, 0xFF122638),
  COMMON("COMMON", 0xFF8C97A8, 0xFF1D222D),
}

/**
 * Clean Vault item definition designed so custom user items can be added either
 * directly into [VaultCatalog.DEFAULT_ITEMS] in code or via the in-app Vault slot builder.
 */
data class VaultItem(
  val id: String,
  val name: String,
  val category: VaultCategory,
  val subCategory: VaultSubCategory,
  val rarity: VaultRarity,
  val accentHex: Long = rarity.barColorHex,
  val secondaryHex: Long = rarity.cardTintHex,
  val subtitle: String = "",
  val drawableResName: String = "",
)

object VaultCatalog {
  val DEFAULT_ITEMS: List<VaultItem> = buildList {
    ClothStyle.entries.forEach { cloth ->
      val rarity =
        when (cloth) {
          ClothStyle.PRESET_DEFAULT -> VaultRarity.EPIC
          ClothStyle.GOLD_EMPEROR, ClothStyle.VICE_PINK -> VaultRarity.LEGENDARY
          else -> VaultRarity.RARE
        }
      add(
        VaultItem(
          id = "bundle_${cloth.name}",
          name = cloth.displayName,
          category = VaultCategory.FASHION,
          subCategory = VaultSubCategory.BUNDLES,
          rarity = rarity,
          accentHex = cloth.accentHex,
          secondaryHex = rarity.cardTintHex,
          subtitle = cloth.subtitle,
        )
      )
      add(
        VaultItem(
          id = "cloth_${cloth.name}",
          name = cloth.displayName,
          category = VaultCategory.FASHION,
          subCategory = VaultSubCategory.TOP,
          rarity = rarity,
          accentHex = cloth.accentHex,
          secondaryHex = rarity.cardTintHex,
          subtitle = cloth.subtitle,
        )
      )
      add(
        VaultItem(
          id = "outfit_${cloth.name}",
          name = cloth.displayName,
          category = VaultCategory.FASHION,
          subCategory = VaultSubCategory.FULL_OUTFIT,
          rarity = rarity,
          accentHex = cloth.accentHex,
          secondaryHex = rarity.cardTintHex,
          subtitle = cloth.subtitle,
        )
      )
    }

    HairCustomization.entries.forEach { hair ->
      val rarity =
        when (hair) {
          HairCustomization.PRESET_DEFAULT -> VaultRarity.EPIC
          HairCustomization.FURY_MOHAWK, HairCustomization.CYBER_SPIKES -> VaultRarity.LEGENDARY
          else -> VaultRarity.RARE
        }
      add(
        VaultItem(
          id = "hair_${hair.name}",
          name = hair.displayName,
          category = VaultCategory.FASHION,
          subCategory = VaultSubCategory.HAIR,
          rarity = rarity,
          accentHex = hair.accentHex,
          secondaryHex = rarity.cardTintHex,
          subtitle = hair.subtitle,
        )
      )
    }

    PantsStyle.entries.forEach { pants ->
      val rarity =
        when (pants) {
          PantsStyle.PRESET_DEFAULT -> VaultRarity.EPIC
          PantsStyle.GOLD_24K -> VaultRarity.LEGENDARY
          else -> VaultRarity.RARE
        }
      add(
        VaultItem(
          id = "pants_${pants.name}",
          name = pants.displayName,
          category = VaultCategory.FASHION,
          subCategory = VaultSubCategory.BOTTOM,
          rarity = rarity,
          accentHex = pants.accentHex,
          secondaryHex = rarity.cardTintHex,
          subtitle = pants.subtitle,
        )
      )
    }

    add(
      VaultItem(
        id = "emote_salute",
        name = "SALUTE",
        category = VaultCategory.EMOTE,
        subCategory = VaultSubCategory.SOLO_EMOTE,
        rarity = VaultRarity.MYTHIC,
        accentHex = 0xFFFFD84A,
        secondaryHex = 0xFF332610,
        subtitle = "3D Military Salute (Salute.fbx)",
      )
    )
    add(
      VaultItem(
        id = "emote_sit",
        name = "CHILL SIT",
        category = VaultCategory.EMOTE,
        subCategory = VaultSubCategory.SOLO_EMOTE,
        rarity = VaultRarity.EPIC,
        accentHex = 0xFF3AE8FF,
        secondaryHex = 0xFF142436,
        subtitle = "Lobby tactical rest pose",
      )
    )

    add(
      VaultItem(
        id = "vehicle_bugatti_divo",
        name = "BUGATTI DIVO",
        category = VaultCategory.VEHICLE,
        subCategory = VaultSubCategory.SPORTS_CAR,
        rarity = VaultRarity.MYTHIC,
        accentHex = 0xFF18E6FF,
        secondaryHex = 0xFF122338,
        subtitle = "2019 Bugatti Divo 3D Hypercar",
      )
    )
    add(
      VaultItem(
        id = "vehicle_nissan_gtr",
        name = "NISSAN GT-R GT1",
        category = VaultCategory.VEHICLE,
        subCategory = VaultSubCategory.SPORTS_CAR,
        rarity = VaultRarity.LEGENDARY,
        accentHex = 0xFFFF5936,
        secondaryHex = 0xFF2B1818,
        subtitle = "2011 Sumo Power GT-R GT1 Race Car",
      )
    )
  }
}

data class VaultState(
  val customItems: List<VaultItem> = emptyList(),
  val equippedBySubCategory: Map<VaultSubCategory, String> = emptyMap(),
  val activePresetIndex: Int = 1,
  val presets: Map<Int, Map<VaultSubCategory, String>> = emptyMap(),
  val downloadedAllOwned: Boolean = false,
  val emoteNewBadgeSeen: Boolean = false,
) {
  val allItems: List<VaultItem>
    get() = VaultCatalog.DEFAULT_ITEMS + customItems

  fun countForSubCategory(subCategory: VaultSubCategory): Int =
    if (subCategory == VaultSubCategory.ALL_EMOTES) {
      allItems.count { it.category == VaultCategory.EMOTE }
    } else {
      allItems.count { it.subCategory == subCategory }
    }

  fun filteredItems(
    category: VaultCategory,
    subCategory: VaultSubCategory,
    rarityFilter: VaultRarity,
    searchQuery: String,
  ): List<VaultItem> {
    val q = searchQuery.trim().lowercase()
    return allItems.filter { item ->
      val catMatch = item.category == category
      val subMatch =
        if (subCategory == VaultSubCategory.ALL_EMOTES) item.category == VaultCategory.EMOTE
        else item.subCategory == subCategory
      val rarityMatch = rarityFilter == VaultRarity.ALL || item.rarity == rarityFilter
      val queryMatch = q.isEmpty() || item.name.lowercase().contains(q)
      catMatch && subMatch && rarityMatch && queryMatch
    }
  }

  fun isEquipped(item: VaultItem): Boolean =
    equippedBySubCategory[item.subCategory] == item.id

  fun toggleEquip(item: VaultItem): VaultState {
    val nextEquipped = equippedBySubCategory.toMutableMap()
    if (nextEquipped[item.subCategory] == item.id) {
      nextEquipped.remove(item.subCategory)
    } else {
      nextEquipped[item.subCategory] = item.id
    }
    val nextPresets = presets.toMutableMap()
    nextPresets[activePresetIndex] = nextEquipped.toMap()
    return copy(equippedBySubCategory = nextEquipped, presets = nextPresets)
  }

  fun addCustomItem(item: VaultItem): VaultState {
    val cleaned = customItems.filterNot { it.id == item.id } + item
    return copy(customItems = cleaned)
  }

  fun removeCustomItem(itemId: String): VaultState {
    val nextEquipped = equippedBySubCategory.filterValues { it != itemId }
    val nextPresets = presets.mapValues { (_, map) -> map.filterValues { it != itemId } }
    return copy(
      customItems = customItems.filterNot { it.id == itemId },
      equippedBySubCategory = nextEquipped,
      presets = nextPresets,
    )
  }

  fun cyclePreset(): VaultState {
    val nextIndex = (activePresetIndex % 3) + 1
    val savedPresets = presets.toMutableMap()
    savedPresets[activePresetIndex] = equippedBySubCategory.toMap()
    val loaded = savedPresets[nextIndex]?.toMap() ?: emptyMap()
    return copy(
      activePresetIndex = nextIndex,
      presets = savedPresets,
      equippedBySubCategory = loaded,
    )
  }

  fun clearEquipped(): VaultState {
    val nextPresets = presets.toMutableMap()
    nextPresets[activePresetIndex] = emptyMap()
    return copy(equippedBySubCategory = emptyMap(), presets = nextPresets)
  }
}

object VaultStore {
  private const val KEY_ITEMS = "ff_vault_custom_items_v1"
  private const val KEY_EQUIPPED = "ff_vault_equipped_v1"
  private const val KEY_PRESETS = "ff_vault_presets_v1"
  private const val KEY_ACTIVE_PRESET = "ff_vault_active_preset_v1"
  private const val KEY_DOWNLOADED_ALL = "ff_vault_downloaded_all_v1"
  private const val KEY_EMOTE_SEEN = "ff_vault_emote_seen_v1"

  fun load(prefs: SharedPreferences): VaultState {
    val customItems = decodeItems(prefs.getString(KEY_ITEMS, "").orEmpty())
    val equipped = decodeEquipMap(prefs.getString(KEY_EQUIPPED, "").orEmpty())
    val presets = decodePresets(prefs.getString(KEY_PRESETS, "").orEmpty())
    val activePreset = prefs.getInt(KEY_ACTIVE_PRESET, 1).coerceIn(1, 3)
    val downloadedAll = prefs.getBoolean(KEY_DOWNLOADED_ALL, false)
    val emoteSeen = prefs.getBoolean(KEY_EMOTE_SEEN, false)
    return VaultState(
      customItems = customItems,
      equippedBySubCategory = equipped,
      activePresetIndex = activePreset,
      presets = presets,
      downloadedAllOwned = downloadedAll,
      emoteNewBadgeSeen = emoteSeen,
    )
  }

  fun save(prefs: SharedPreferences, state: VaultState) {
    prefs.edit()
      .putString(KEY_ITEMS, encodeItems(state.customItems))
      .putString(KEY_EQUIPPED, encodeEquipMap(state.equippedBySubCategory))
      .putString(KEY_PRESETS, encodePresets(state.presets))
      .putInt(KEY_ACTIVE_PRESET, state.activePresetIndex)
      .putBoolean(KEY_DOWNLOADED_ALL, state.downloadedAllOwned)
      .putBoolean(KEY_EMOTE_SEEN, state.emoteNewBadgeSeen)
      .apply()
  }

  private fun esc(s: String): String =
    s.replace("%", "%25").replace("|", "%7C").replace(";", "%3B").replace("=", "%3D").replace(",", "%2C")

  private fun unesc(s: String): String =
    s.replace("%2C", ",").replace("%3D", "=").replace("%3B", ";").replace("%7C", "|").replace("%25", "%")

  private fun encodeItems(items: List<VaultItem>): String =
    items.joinToString(";") { item ->
      listOf(
        esc(item.id),
        esc(item.name),
        item.category.name,
        item.subCategory.name,
        item.rarity.name,
        item.accentHex.toString(16),
        item.secondaryHex.toString(16),
        esc(item.subtitle),
        esc(item.drawableResName),
      ).joinToString("|")
    }

  private fun decodeItems(raw: String): List<VaultItem> {
    if (raw.isBlank()) return emptyList()
    return raw.split(";").mapNotNull { entry ->
      val parts = entry.split("|")
      if (parts.size < 5) return@mapNotNull null
      val id = unesc(parts[0])
      val name = unesc(parts[1])
      val cat = runCatching { VaultCategory.valueOf(parts[2]) }.getOrNull() ?: return@mapNotNull null
      val sub = runCatching { VaultSubCategory.valueOf(parts[3]) }.getOrNull() ?: return@mapNotNull null
      val rarity = runCatching { VaultRarity.valueOf(parts[4]) }.getOrNull() ?: VaultRarity.COMMON
      val accent = parts.getOrNull(5)?.toLongOrNull(16) ?: rarity.barColorHex
      val secondary = parts.getOrNull(6)?.toLongOrNull(16) ?: rarity.cardTintHex
      val subtitle = parts.getOrNull(7)?.let(::unesc).orEmpty()
      val resName = parts.getOrNull(8)?.let(::unesc).orEmpty()
      if (id.isBlank() || name.isBlank()) return@mapNotNull null
      VaultItem(
        id = id,
        name = name,
        category = cat,
        subCategory = sub,
        rarity = rarity,
        accentHex = accent,
        secondaryHex = secondary,
        subtitle = subtitle,
        drawableResName = resName,
      )
    }
  }

  private fun encodeEquipMap(map: Map<VaultSubCategory, String>): String =
    map.entries.joinToString(",") { (k, v) -> "${k.name}=${esc(v)}" }

  private fun decodeEquipMap(raw: String): Map<VaultSubCategory, String> {
    if (raw.isBlank()) return emptyMap()
    val out = linkedMapOf<VaultSubCategory, String>()
    for (pair in raw.split(",")) {
      val idx = pair.indexOf('=')
      if (idx <= 0) continue
      val sub = runCatching { VaultSubCategory.valueOf(pair.substring(0, idx)) }.getOrNull() ?: continue
      val id = unesc(pair.substring(idx + 1))
      if (id.isNotBlank()) out[sub] = id
    }
    return out
  }

  private fun encodePresets(presets: Map<Int, Map<VaultSubCategory, String>>): String =
    presets.entries.joinToString(";") { (slot, map) -> "$slot|${encodeEquipMap(map)}" }

  private fun decodePresets(raw: String): Map<Int, Map<VaultSubCategory, String>> {
    if (raw.isBlank()) return emptyMap()
    val out = linkedMapOf<Int, Map<VaultSubCategory, String>>()
    for (entry in raw.split(";")) {
      val idx = entry.indexOf('|')
      if (idx <= 0) continue
      val slot = entry.substring(0, idx).toIntOrNull()?.coerceIn(1, 3) ?: continue
      out[slot] = decodeEquipMap(entry.substring(idx + 1))
    }
    return out
  }
}
