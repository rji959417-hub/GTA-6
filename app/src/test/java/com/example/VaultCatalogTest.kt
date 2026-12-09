package com.example

import com.example.game.state.VaultCatalog
import com.example.game.state.VaultCategory
import com.example.game.state.VaultItem
import com.example.game.state.VaultRarity
import com.example.game.state.VaultState
import com.example.game.state.VaultSubCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultCatalogTest {

  @Test
  fun defaultVaultCatalogContainsBothHeroCharactersAndFashionOutfits() {
    val state = VaultState()
    assertTrue(VaultCatalog.DEFAULT_ITEMS.any { it.id == "hero_char_classic" })
    assertTrue(VaultCatalog.DEFAULT_ITEMS.any { it.id == "hero_char_fastrun" })
    assertTrue(state.countForSubCategory(VaultSubCategory.HERO_CHARACTERS) >= 2)
    assertTrue(state.countForSubCategory(VaultSubCategory.BUNDLES) >= 6)
    assertEquals(8, VaultSubCategory.forCategory(VaultCategory.FASHION).size)
  }

  @Test
  fun filteringByCategorySubCategoryRarityAndSearchWorks() {
    val itemA =
      VaultItem(
        id = "custom_a",
        name = "Golden Samurai Bundle",
        category = VaultCategory.FASHION,
        subCategory = VaultSubCategory.BUNDLES,
        rarity = VaultRarity.LEGENDARY,
      )
    val itemB =
      VaultItem(
        id = "custom_b",
        name = "Shadow Stealth Mask",
        category = VaultCategory.FASHION,
        subCategory = VaultSubCategory.MASK,
        rarity = VaultRarity.EPIC,
      )
    val state = VaultState().addCustomItem(itemA).addCustomItem(itemB)

    assertEquals(1, state.countForSubCategory(VaultSubCategory.MASK))
    assertEquals(
      listOf(itemA),
      state.filteredItems(VaultCategory.FASHION, VaultSubCategory.BUNDLES, VaultRarity.ALL, "samurai"),
    )
    assertTrue(
      state.filteredItems(VaultCategory.FASHION, VaultSubCategory.BUNDLES, VaultRarity.MYTHIC, "").isEmpty(),
    )
  }

  @Test
  fun equipAndPresetSwitchingPersistPerPresetSlot() {
    val bundle =
      VaultItem(
        id = "b1",
        name = "Custom Top",
        category = VaultCategory.FASHION,
        subCategory = VaultSubCategory.TOP,
        rarity = VaultRarity.MYTHIC,
      )
    var state = VaultState().addCustomItem(bundle)
    state = state.toggleEquip(bundle)
    assertTrue(state.isEquipped(bundle))
    assertEquals(1, state.activePresetIndex)

    // Switch to Preset 2 (should start empty)
    state = state.cyclePreset()
    assertEquals(2, state.activePresetIndex)
    assertFalse(state.isEquipped(bundle))

    // Cycle back through Preset 3 to Preset 1 (bundle remains equipped in Preset 1)
    state = state.cyclePreset()
    assertEquals(3, state.activePresetIndex)
    state = state.cyclePreset()
    assertEquals(1, state.activePresetIndex)
    assertTrue(state.isEquipped(bundle))
  }
}
