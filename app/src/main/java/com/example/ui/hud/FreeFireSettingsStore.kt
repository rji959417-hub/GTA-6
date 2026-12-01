package com.example.ui.hud

import android.content.SharedPreferences

enum class FreeFireSettingsSection(val label: String) {
  IN_MATCH("IN-MATCH"),
  DISPLAY("DISPLAY"),
  SOUND("SOUND"),
  RECORDING("RECORDING"),
  NOTIFICATION("NOTIFICATION"),
  ACCOUNT_BASIC("ACCOUNT & BASIC"),
}

enum class InMatchSubTab(val label: String) {
  HUD("HUD"),
  CONTROLS("CONTROLS"),
  INFORMATION("INFORMATION"),
  SENSITIVITY("SENSITIVITY"),
  AUTO_PICKUP("AUTO PICKUP"),
  VIBRATION("VIBRATION"),
}

data class FreeFireSettingsData(
  val selectedHudSlot: Int = 4,
  val aimPrecision: String = "Default",
  val leftFireButton: String = "Always",
  val quickWeaponSwitch: Boolean = true,
  val autoSprint: Boolean = false,
  val crosshairType: String = "Classic",
  val hitmarkerStyle: String = "New",
  val damageIndicator: String = "New",
  val freeLook: Boolean = true,
  val minimapRotation: String = "Rotating",
  val generalSens: Int = 95,
  val redDotSens: Int = 88,
  val scope2xSens: Int = 80,
  val scope4xSens: Int = 72,
  val sniperSens: Int = 60,
  val freeLookSens: Int = 75,
  val autoPickupWeapons: Boolean = true,
  val autoPickupArmor: Boolean = true,
  val autoPickupMedkits: Boolean = true,
  val autoPickupAmmo: Boolean = true,
  val autoPickupGloo: Boolean = true,
  val autoPickupSpeed: String = "Fast",
  val vibrationMaster: Boolean = true,
  val vibrationGunshot: Boolean = true,
  val vibrationDamage: Boolean = true,
  val vibrationVehicle: Boolean = false,
  val graphicsQuality: String = "Ultra",
  val highFpsMode: String = "High",
  val replayEnabled: Boolean = true,
  val highlightsEnabled: Boolean = true,
  val recordVoiceEnabled: Boolean = false,
  val notifyTeamInvites: Boolean = true,
  val notifyFriendsOnline: Boolean = true,
  val notifyEvents: Boolean = true,
) {
  fun effectiveCameraMultiplier(): Float =
    (0.45f + (generalSens.coerceIn(10, 200) / 100f) * 0.65f).coerceIn(0.45f, 1.95f)
}

object FreeFireSettingsStore {
  private const val K_HUD_SLOT = "ff_set_hud_slot"
  private const val K_AIM_PRECISION = "ff_set_aim_precision"
  private const val K_LEFT_FIRE = "ff_set_left_fire"
  private const val K_QUICK_SWAP = "ff_set_quick_swap"
  private const val K_AUTO_SPRINT = "ff_set_auto_sprint"
  private const val K_CROSSHAIR = "ff_set_crosshair"
  private const val K_HITMARKER = "ff_set_hitmarker"
  private const val K_DMG_IND = "ff_set_dmg_ind"
  private const val K_FREE_LOOK = "ff_set_free_look"
  private const val K_MINIMAP_ROT = "ff_set_minimap_rot"
  private const val K_SENS_GEN = "ff_set_sens_gen"
  private const val K_SENS_RED = "ff_set_sens_red"
  private const val K_SENS_2X = "ff_set_sens_2x"
  private const val K_SENS_4X = "ff_set_sens_4x"
  private const val K_SENS_SNIPER = "ff_set_sens_sniper"
  private const val K_SENS_FREE = "ff_set_sens_free"
  private const val K_PU_WEAPONS = "ff_set_pu_weapons"
  private const val K_PU_ARMOR = "ff_set_pu_armor"
  private const val K_PU_MED = "ff_set_pu_med"
  private const val K_PU_AMMO = "ff_set_pu_ammo"
  private const val K_PU_GLOO = "ff_set_pu_gloo"
  private const val K_PU_SPEED = "ff_set_pu_speed"
  private const val K_VIB_MASTER = "ff_set_vib_master"
  private const val K_VIB_GUN = "ff_set_vib_gun"
  private const val K_VIB_DMG = "ff_set_vib_dmg"
  private const val K_VIB_VEH = "ff_set_vib_veh"
  private const val K_GFX = "ff_set_gfx"
  private const val K_FPS = "ff_set_fps"
  private const val K_REC_REPLAY = "ff_set_rec_replay"
  private const val K_REC_HIGHLIGHT = "ff_set_rec_highlight"
  private const val K_REC_VOICE = "ff_set_rec_voice"
  private const val K_NTF_INV = "ff_set_ntf_inv"
  private const val K_NTF_FRND = "ff_set_ntf_frnd"
  private const val K_NTF_EVT = "ff_set_ntf_evt"

  fun load(prefs: SharedPreferences?): FreeFireSettingsData {
    if (prefs == null) return FreeFireSettingsData()
    return FreeFireSettingsData(
      selectedHudSlot = prefs.getInt(K_HUD_SLOT, 4).coerceIn(1, 4),
      aimPrecision = prefs.getString(K_AIM_PRECISION, "Default") ?: "Default",
      leftFireButton = prefs.getString(K_LEFT_FIRE, "Always") ?: "Always",
      quickWeaponSwitch = prefs.getBoolean(K_QUICK_SWAP, true),
      autoSprint = prefs.getBoolean(K_AUTO_SPRINT, false),
      crosshairType = prefs.getString(K_CROSSHAIR, "Classic") ?: "Classic",
      hitmarkerStyle = prefs.getString(K_HITMARKER, "New") ?: "New",
      damageIndicator = prefs.getString(K_DMG_IND, "New") ?: "New",
      freeLook = prefs.getBoolean(K_FREE_LOOK, true),
      minimapRotation = prefs.getString(K_MINIMAP_ROT, "Rotating") ?: "Rotating",
      generalSens = prefs.getInt(K_SENS_GEN, 95).coerceIn(0, 200),
      redDotSens = prefs.getInt(K_SENS_RED, 88).coerceIn(0, 200),
      scope2xSens = prefs.getInt(K_SENS_2X, 80).coerceIn(0, 200),
      scope4xSens = prefs.getInt(K_SENS_4X, 72).coerceIn(0, 200),
      sniperSens = prefs.getInt(K_SENS_SNIPER, 60).coerceIn(0, 200),
      freeLookSens = prefs.getInt(K_SENS_FREE, 75).coerceIn(0, 200),
      autoPickupWeapons = prefs.getBoolean(K_PU_WEAPONS, true),
      autoPickupArmor = prefs.getBoolean(K_PU_ARMOR, true),
      autoPickupMedkits = prefs.getBoolean(K_PU_MED, true),
      autoPickupAmmo = prefs.getBoolean(K_PU_AMMO, true),
      autoPickupGloo = prefs.getBoolean(K_PU_GLOO, true),
      autoPickupSpeed = prefs.getString(K_PU_SPEED, "Fast") ?: "Fast",
      vibrationMaster = prefs.getBoolean(K_VIB_MASTER, true),
      vibrationGunshot = prefs.getBoolean(K_VIB_GUN, true),
      vibrationDamage = prefs.getBoolean(K_VIB_DMG, true),
      vibrationVehicle = prefs.getBoolean(K_VIB_VEH, false),
      graphicsQuality = prefs.getString(K_GFX, "Ultra") ?: "Ultra",
      highFpsMode = prefs.getString(K_FPS, "High") ?: "High",
      replayEnabled = prefs.getBoolean(K_REC_REPLAY, true),
      highlightsEnabled = prefs.getBoolean(K_REC_HIGHLIGHT, true),
      recordVoiceEnabled = prefs.getBoolean(K_REC_VOICE, false),
      notifyTeamInvites = prefs.getBoolean(K_NTF_INV, true),
      notifyFriendsOnline = prefs.getBoolean(K_NTF_FRND, true),
      notifyEvents = prefs.getBoolean(K_NTF_EVT, true),
    )
  }

  fun save(prefs: SharedPreferences?, data: FreeFireSettingsData) {
    prefs?.edit()?.apply {
      putInt(K_HUD_SLOT, data.selectedHudSlot.coerceIn(1, 4))
      putString(K_AIM_PRECISION, data.aimPrecision)
      putString(K_LEFT_FIRE, data.leftFireButton)
      putBoolean(K_QUICK_SWAP, data.quickWeaponSwitch)
      putBoolean(K_AUTO_SPRINT, data.autoSprint)
      putString(K_CROSSHAIR, data.crosshairType)
      putString(K_HITMARKER, data.hitmarkerStyle)
      putString(K_DMG_IND, data.damageIndicator)
      putBoolean(K_FREE_LOOK, data.freeLook)
      putString(K_MINIMAP_ROT, data.minimapRotation)
      putInt(K_SENS_GEN, data.generalSens)
      putInt(K_SENS_RED, data.redDotSens)
      putInt(K_SENS_2X, data.scope2xSens)
      putInt(K_SENS_4X, data.scope4xSens)
      putInt(K_SENS_SNIPER, data.sniperSens)
      putInt(K_SENS_FREE, data.freeLookSens)
      putBoolean(K_PU_WEAPONS, data.autoPickupWeapons)
      putBoolean(K_PU_ARMOR, data.autoPickupArmor)
      putBoolean(K_PU_MED, data.autoPickupMedkits)
      putBoolean(K_PU_AMMO, data.autoPickupAmmo)
      putBoolean(K_PU_GLOO, data.autoPickupGloo)
      putString(K_PU_SPEED, data.autoPickupSpeed)
      putBoolean(K_VIB_MASTER, data.vibrationMaster)
      putBoolean(K_VIB_GUN, data.vibrationGunshot)
      putBoolean(K_VIB_DMG, data.vibrationDamage)
      putBoolean(K_VIB_VEH, data.vibrationVehicle)
      putString(K_GFX, data.graphicsQuality)
      putString(K_FPS, data.highFpsMode)
      putBoolean(K_REC_REPLAY, data.replayEnabled)
      putBoolean(K_REC_HIGHLIGHT, data.highlightsEnabled)
      putBoolean(K_REC_VOICE, data.recordVoiceEnabled)
      putBoolean(K_NTF_INV, data.notifyTeamInvites)
      putBoolean(K_NTF_FRND, data.notifyFriendsOnline)
      putBoolean(K_NTF_EVT, data.notifyEvents)
      apply()
    }
  }
}
