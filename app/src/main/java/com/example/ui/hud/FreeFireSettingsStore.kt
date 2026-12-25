package com.example.ui.hud

import android.content.SharedPreferences

enum class FreeFireSettingsSection(val label: String) {
  IN_MATCH("Gameplay"),
  DISPLAY("Visuals"),
  SOUND("Audio"),
  RECORDING("Capture"),
  NOTIFICATION("Alerts"),
  ACCOUNT_BASIC("Profile & Privacy"),
}

enum class InMatchSubTab(val label: String) {
  HUD("Layout"),
  CONTROLS("Controls"),
  INFORMATION("Combat Info"),
  SENSITIVITY("Aim Speed"),
  AUTO_PICKUP("Auto Loot"),
  VIBRATION("Haptics"),
}

data class FreeFireSettingsData(
  val selectedHudSlot: Int = 4,
  // SHOOTING
  val aimPrecision: String = "Default",
  val leftFireButton: String = "Always",
  val holdFireToScopeSniper: Boolean = true,
  val dragHeadshotEnabled: Boolean = true,
  // ASSISTANCE
  val quickWeaponSwitchButton: Boolean = true,
  val quickReloadButton: Boolean = true,
  val reloadProgressCrosshair: Boolean = true,
  val freeCameraButton: Boolean = true,
  val autoSwitchGun: Boolean = true,
  val hudTips: Boolean = false,
  val skillCooldownHud: Boolean = false,
  // THROWABLES
  val throwableSlotMode: String = "Single Slot",
  // MOVEMENT
  val leftWheelSetting: String = "Dynamic",
  val runMode: String = "Mixed",
  val vehicleControlMode: String = "Two-handed",
  // INFORMATION -> VISUAL
  val crosshairType: String = "New",
  val damageIndicator: String = "New",
  val hitmarkerStyle: String = "New",
  val smartMessageSuggestions: Boolean = true,
  val teammateNickname: String = "Display",
  val enemyOutline: Boolean = false,
  val displaySpNumberFirst: Boolean = false,
  // INFORMATION -> SCOREBOARD
  val scoreboardAccessType: String = "Tap",
  // INFORMATION -> NOTIFICATIONS
  val inMatchTips: String = "Classic",
  val eliminationNotifications: String = "Classic",
  val gunshotAlerts: Boolean = true,
  val itemFinder: String = "Always On",
  val autoQuickMessages: Boolean = true,
  // SENSITIVITY, AUTO PICKUP, VIBRATION & OTHERS
  val generalSens: Int = 130,
  val redDotSens: Int = 88,
  val scope2xSens: Int = 80,
  val scope4xSens: Int = 72,
  val sniperSens: Int = 60,
  val freeLookSens: Int = 105,
  val gyroscopeMode: String = "Off",
  val gyroscopeSens: Int = 0,
  // AUTO PICKUP (Classic Modes & Team Clash Modes)
  val autoPickupModeTab: String = "Classic Modes",
  val autoPickupWeapons: Boolean = true,
  val autoPickupAmmo: Boolean = true,
  val autoPickupArmor: Boolean = true,
  val autoPickupAttachments: Boolean = true,
  val autoPickupMedkits: Boolean = true,
  val autoPickupGrenades: Boolean = true,
  val autoPickupSpecialEquipments: Boolean = true,
  val autoPickupEventItems: Boolean = true,
  val tcAutoPickupArmor: Boolean = true,
  val tcAutoPickupAttachments: Boolean = true,
  val tcAutoPickupMedkits: Boolean = true,
  val tcAutoPickupGrenades: Boolean = true,
  val tcAutoPickupSpecialEquipments: Boolean = true,
  val tcAutoPickupEventItems: Boolean = true,
  val autoPickupMaxMedkits: Int = 6,
  val autoPickupAmmoLimit: Int = 120,
  val autoPickupAutoReloadOnAmmo: Boolean = true,
  val classicPickupOrder: List<String> = DEFAULT_CLASSIC_PICKUP_ORDER,
  val tcPickupOrder: List<String> = DEFAULT_TC_PICKUP_ORDER,
  val autoPickupSpeed: String = "Fast",
  val vibrationMaster: Boolean = true,
  val vibrationGunshot: Boolean = true,
  val vibrationDamage: Boolean = true,
  val vibrationVehicle: Boolean = false,
  // DISPLAY
  val graphicsQuality: String = "Standard",
  val collectionSpecialEffects: Boolean = false,
  val highFpsMode: String = "High",
  val minimapMode: String = "North Up",
  val hdTextureEnabled: Boolean = true,
  val visualEffectsEnabled: Boolean = false,
  val notchScreenEnabled: Boolean = true,
  val lobbyStyle: String = "Classic",
  val displayOwnLobby: Boolean = false,
  val displayTeamLeaderLobby: Boolean = false,
  val gyroscopeEffectInLobby: Boolean = false,
  val replayEnabled: Boolean = true,
  val highlightsEnabled: Boolean = true,
  val recordVoiceEnabled: Boolean = false,
  // NOTIFICATION -> MESSAGING
  val strangerInvitesAccept: Boolean = true,
  val inMatchInvitationNotificationsAccept: Boolean = true,
  val receiveTeamInvitesAndRequestsAccept: Boolean = true,
  val lobbyPopupFriendRequests: Boolean = true,
  val friendRecommendationViaFriendsSystemAccept: Boolean = true,
  val chatBubbleEnabled: Boolean = true,
  val recommendFriendsAfterMatchesAccept: Boolean = true,
  val recommendTeamsAfterMatchesAccept: Boolean = true,
  val outOfMatchVibration: Boolean = true,
  val teamUpRecommendation: Boolean = false,
  // NOTIFICATION -> THE ARENA
  val arenaTeamInvitationsAccept: Boolean = true,
  val arenaTeamJoinRequestsAccept: Boolean = true,
  // NOTIFICATION -> PUSH NOTIFICATION
  val pushDiamondMembership: Boolean = true,
  val pushOfflineFriendNotification: Boolean = false,
  val pushVeteranReturnNotificationToFriends: Boolean = false,
  // ACCOUNT & BASIC
  val recoveryEmail: String = "",
  val ageRange: String = "18 or above",
  val ageRangeLastChangedMs: Long = 0L,
  val appLanguage: String = "English",
  val autoUploadSetting: Boolean = true,
  val lastSettingsSyncMs: Long = 0L,
  val allowFriendsToSpectate: Boolean = true,
  val allowOthersToViewRole: Boolean = true,
  val allowPlayersToFollowInMatch: String = "All Players",
  val networkOptimization: Boolean = false,
  val playGamesConnected: Boolean = false,
  // SOUND -> GAME AUDIO
  val masterVolume: Int = 100,
  val effectsVolume: Int = 100,
  val ambientVolume: Int = 100,
  val musicVolume: Int = 25,
  val sfxVolume: Int = 22,
  val eliminationStreakVolume: Int = 24,
  val characterVoicesEnabled: Boolean = true,
  val playMyEmoteSoundsOnly: Boolean = false,
  // SOUND -> VOICE CHAT & QUICK MESSAGES
  val pushToTalkEnabled: Boolean = false,
  val voiceVolume: Int = 100,
  val activeInDeviceBackground: Boolean = false,
  val blockLowBehaviorPlayers: Boolean = true,
  val quickMessages: List<String> = DEFAULT_QUICK_MESSAGES,
) {
  fun securityLevelBars(): Int =
    if (recoveryEmail.isNotBlank() || playGamesConnected) 3 else 2
  fun effectiveCameraMultiplier(): Float =
    (0.50f + (generalSens.coerceIn(10, 200) / 100f) * 0.85f).coerceIn(0.50f, 2.50f)

  fun effectiveRedDotMultiplier(): Float =
    (0.42f + (redDotSens.coerceIn(10, 200) / 100f) * 0.68f).coerceIn(0.42f, 1.95f)

  fun effectiveScope2xMultiplier(): Float =
    (0.38f + (scope2xSens.coerceIn(10, 200) / 100f) * 0.68f).coerceIn(0.38f, 1.85f)

  fun effectiveScope4xMultiplier(): Float =
    (0.34f + (scope4xSens.coerceIn(10, 200) / 100f) * 0.66f).coerceIn(0.34f, 1.75f)

  fun effectiveSniperMultiplier(): Float =
    (0.30f + (sniperSens.coerceIn(10, 200) / 100f) * 0.65f).coerceIn(0.30f, 1.65f)

  fun effectiveGyroMultiplier(): Float =
    (gyroscopeSens.coerceIn(0, 200) / 100f).coerceIn(0f, 2.2f)

  fun effectiveWeaponsPickup(): Boolean =
    if (autoPickupModeTab == "Team Clash Modes") true else autoPickupWeapons

  fun effectiveAmmoPickup(): Boolean =
    if (autoPickupModeTab == "Team Clash Modes") true else autoPickupAmmo

  fun effectiveArmorPickup(): Boolean =
    if (autoPickupModeTab == "Team Clash Modes") tcAutoPickupArmor else autoPickupArmor

  fun effectiveAttachmentsPickup(): Boolean =
    if (autoPickupModeTab == "Team Clash Modes") tcAutoPickupAttachments else autoPickupAttachments

  fun effectiveMedkitsPickup(): Boolean =
    if (autoPickupModeTab == "Team Clash Modes") tcAutoPickupMedkits else autoPickupMedkits

  fun effectiveGrenadesPickup(): Boolean =
    if (autoPickupModeTab == "Team Clash Modes") tcAutoPickupGrenades else autoPickupGrenades

  fun effectiveSpecialEquipmentsPickup(): Boolean =
    if (autoPickupModeTab == "Team Clash Modes") tcAutoPickupSpecialEquipments else autoPickupSpecialEquipments

  fun effectiveEventItemsPickup(): Boolean =
    if (autoPickupModeTab == "Team Clash Modes") tcAutoPickupEventItems else autoPickupEventItems

  fun activePickupPriorityOrder(): List<String> =
    if (autoPickupModeTab == "Team Clash Modes") tcPickupOrder else classicPickupOrder

  fun resetControlsToDefaults(): FreeFireSettingsData =
    copy(
      aimPrecision = "Default",
      leftFireButton = "Always",
      holdFireToScopeSniper = true,
      dragHeadshotEnabled = true,
      quickWeaponSwitchButton = true,
      quickReloadButton = true,
      reloadProgressCrosshair = true,
      freeCameraButton = true,
      autoSwitchGun = true,
      hudTips = false,
      skillCooldownHud = false,
      throwableSlotMode = "Single Slot",
      leftWheelSetting = "Dynamic",
      runMode = "Mixed",
      vehicleControlMode = "Two-handed",
      gyroscopeMode = "Off",
    )

  fun resetInformationToDefaults(): FreeFireSettingsData =
    copy(
      crosshairType = "New",
      damageIndicator = "New",
      hitmarkerStyle = "New",
      smartMessageSuggestions = true,
      teammateNickname = "Display",
      enemyOutline = false,
      displaySpNumberFirst = false,
      scoreboardAccessType = "Tap",
      inMatchTips = "Classic",
      eliminationNotifications = "Classic",
      gunshotAlerts = true,
      itemFinder = "Always On",
      autoQuickMessages = true,
    )

  fun resetAutoPickupToDefaults(): FreeFireSettingsData =
    copy(
      autoPickupModeTab = "Classic Modes",
      autoPickupWeapons = true,
      autoPickupAmmo = true,
      autoPickupArmor = true,
      autoPickupAttachments = true,
      autoPickupMedkits = true,
      autoPickupGrenades = true,
      autoPickupSpecialEquipments = true,
      autoPickupEventItems = true,
      tcAutoPickupArmor = true,
      tcAutoPickupAttachments = true,
      tcAutoPickupMedkits = true,
      tcAutoPickupGrenades = true,
      tcAutoPickupSpecialEquipments = true,
      tcAutoPickupEventItems = true,
      autoPickupMaxMedkits = 6,
      autoPickupAmmoLimit = 120,
      autoPickupAutoReloadOnAmmo = true,
      classicPickupOrder = DEFAULT_CLASSIC_PICKUP_ORDER,
      tcPickupOrder = DEFAULT_TC_PICKUP_ORDER,
      autoPickupSpeed = "Fast",
    )

  fun resetDisplayToDefaults(): FreeFireSettingsData =
    copy(
      graphicsQuality = "Standard",
      collectionSpecialEffects = false,
      highFpsMode = "High",
      minimapMode = "North Up",
      hdTextureEnabled = true,
      visualEffectsEnabled = false,
      notchScreenEnabled = true,
      lobbyStyle = "Classic",
      displayOwnLobby = false,
      displayTeamLeaderLobby = false,
      gyroscopeEffectInLobby = false,
    )

  fun resetSoundToDefaults(): FreeFireSettingsData =
    copy(
      masterVolume = 100,
      effectsVolume = 100,
      ambientVolume = 100,
      musicVolume = 25,
      sfxVolume = 22,
      eliminationStreakVolume = 24,
      characterVoicesEnabled = true,
      playMyEmoteSoundsOnly = false,
      pushToTalkEnabled = false,
      voiceVolume = 100,
      activeInDeviceBackground = false,
      blockLowBehaviorPlayers = true,
      quickMessages = DEFAULT_QUICK_MESSAGES,
    )

  fun resetNotificationToDefaults(): FreeFireSettingsData =
    copy(
      strangerInvitesAccept = true,
      inMatchInvitationNotificationsAccept = true,
      receiveTeamInvitesAndRequestsAccept = true,
      lobbyPopupFriendRequests = true,
      friendRecommendationViaFriendsSystemAccept = true,
      chatBubbleEnabled = true,
      recommendFriendsAfterMatchesAccept = true,
      recommendTeamsAfterMatchesAccept = true,
      outOfMatchVibration = true,
      teamUpRecommendation = false,
      arenaTeamInvitationsAccept = true,
      arenaTeamJoinRequestsAccept = true,
      pushDiamondMembership = true,
      pushOfflineFriendNotification = false,
      pushVeteranReturnNotificationToFriends = false,
    )

  fun resetAccountBasicToDefaults(): FreeFireSettingsData =
    copy(
      ageRange = "18 or above",
      appLanguage = "English",
      autoUploadSetting = true,
      allowFriendsToSpectate = true,
      allowOthersToViewRole = true,
      allowPlayersToFollowInMatch = "All Players",
      networkOptimization = false,
    )

  companion object {
    const val KEY_WEAPONS = "WEAPONS"
    const val KEY_AMMO = "AMMO"
    const val KEY_ARMOR = "ARMOR"
    const val KEY_ATTACHMENTS = "ATTACHMENTS"
    const val KEY_MEDKITS = "MEDKITS"
    const val KEY_GRENADES = "GRENADES"
    const val KEY_SPECIAL = "SPECIAL"
    const val KEY_EVENT = "EVENT"

    val DEFAULT_QUICK_MESSAGES =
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

    val PRESET_QUICK_MESSAGES =
      listOf(
        "Enemy spotted!",
        "Need Medkit!",
        "Move to Safe Zone!",
        "Enemy down!",
        "Help me!",
        "Follow me!",
        "Attack!",
        "Stay together!",
        "Rush now!",
        "Cover me!",
        "Supplies here!",
        "Get in the vehicle!",
      )

    val DEFAULT_CLASSIC_PICKUP_ORDER =
      listOf(
        KEY_WEAPONS,
        KEY_AMMO,
        KEY_ARMOR,
        KEY_ATTACHMENTS,
        KEY_MEDKITS,
        KEY_GRENADES,
        KEY_SPECIAL,
        KEY_EVENT,
      )

    val DEFAULT_TC_PICKUP_ORDER =
      listOf(
        KEY_ARMOR,
        KEY_ATTACHMENTS,
        KEY_MEDKITS,
        KEY_GRENADES,
        KEY_SPECIAL,
        KEY_EVENT,
      )
  }
}

object FreeFireSettingsStore {
  private const val K_HUD_SLOT = "ff_set_hud_slot"
  private const val K_AIM_PRECISION = "ff_set_aim_precision"
  private const val K_LEFT_FIRE = "ff_set_left_fire"
  private const val K_HOLD_FIRE_SNIPER = "ff_set_hold_fire_sniper"
  private const val K_DRAG_HEADSHOT = "ff_set_drag_headshot"
  private const val K_QUICK_SWAP_BTN = "ff_set_quick_swap_btn"
  private const val K_QUICK_RELOAD_BTN = "ff_set_quick_reload_btn"
  private const val K_RELOAD_CROSSHAIR = "ff_set_reload_crosshair"
  private const val K_FREE_CAM_BTN = "ff_set_free_cam_btn"
  private const val K_AUTO_SWITCH_GUN = "ff_set_auto_switch_gun"
  private const val K_HUD_TIPS = "ff_set_hud_tips"
  private const val K_SKILL_COOLDOWN = "ff_set_skill_cooldown"
  private const val K_THROWABLE_SLOT = "ff_set_throwable_slot"
  private const val K_LEFT_WHEEL = "ff_set_left_wheel"
  private const val K_RUN_MODE = "ff_set_run_mode"
  private const val K_VEHICLE_CTRL = "ff_set_vehicle_ctrl"
  private const val K_CROSSHAIR = "ff_set_crosshair"
  private const val K_HITMARKER = "ff_set_hitmarker"
  private const val K_DMG_IND = "ff_set_dmg_ind"
  private const val K_SMART_MSG = "ff_set_smart_msg"
  private const val K_TEAM_NICK = "ff_set_team_nick"
  private const val K_ENEMY_OUTLINE = "ff_set_enemy_outline"
  private const val K_SP_FIRST = "ff_set_sp_first"
  private const val K_SCOREBOARD_ACC = "ff_set_scoreboard_acc"
  private const val K_IN_MATCH_TIPS = "ff_set_in_match_tips"
  private const val K_ELIM_NOTIF = "ff_set_elim_notif"
  private const val K_GUNSHOT_ALERTS = "ff_set_gunshot_alerts"
  private const val K_ITEM_FINDER = "ff_set_item_finder"
  private const val K_AUTO_QUICK_MSG = "ff_set_auto_quick_msg"
  private const val K_SENS_GEN = "ff_set_sens_gen"
  private const val K_SENS_RED = "ff_set_sens_red"
  private const val K_SENS_2X = "ff_set_sens_2x"
  private const val K_SENS_4X = "ff_set_sens_4x"
  private const val K_SENS_SNIPER = "ff_set_sens_sniper"
  private const val K_SENS_FREE = "ff_set_sens_free"
  private const val K_GYRO_MODE = "ff_set_gyro_mode"
  private const val K_SENS_GYRO = "ff_set_sens_gyro"
  private const val K_PU_MODE_TAB = "ff_set_pu_mode_tab"
  private const val K_PU_WEAPONS = "ff_set_pu_weapons"
  private const val K_PU_AMMO = "ff_set_pu_ammo"
  private const val K_PU_ARMOR = "ff_set_pu_armor"
  private const val K_PU_ATTACH = "ff_set_pu_attach"
  private const val K_PU_MED = "ff_set_pu_med"
  private const val K_PU_GRENADES = "ff_set_pu_grenades"
  private const val K_PU_SPECIAL = "ff_set_pu_special"
  private const val K_PU_EVENT = "ff_set_pu_event"
  private const val K_TC_PU_ARMOR = "ff_set_tc_pu_armor"
  private const val K_TC_PU_ATTACH = "ff_set_tc_pu_attach"
  private const val K_TC_PU_MED = "ff_set_tc_pu_med"
  private const val K_TC_PU_GRENADES = "ff_set_tc_pu_grenades"
  private const val K_TC_PU_SPECIAL = "ff_set_tc_pu_special"
  private const val K_TC_PU_EVENT = "ff_set_tc_pu_event"
  private const val K_PU_MAX_MEDKITS = "ff_set_pu_max_medkits"
  private const val K_PU_AMMO_LIMIT = "ff_set_pu_ammo_limit"
  private const val K_PU_AUTO_RELOAD_AMMO = "ff_set_pu_auto_reload_ammo"
  private const val K_PU_CLASSIC_ORDER = "ff_set_pu_classic_order"
  private const val K_PU_TC_ORDER = "ff_set_pu_tc_order"
  private const val K_PU_SPEED = "ff_set_pu_speed"
  private const val K_VIB_MASTER = "ff_set_vib_master"
  private const val K_VIB_GUN = "ff_set_vib_gun"
  private const val K_VIB_DMG = "ff_set_vib_dmg"
  private const val K_VIB_VEH = "ff_set_vib_veh"
  private const val K_GFX = "ff_set_gfx_v2"
  private const val K_COLLECTION_VFX = "ff_set_col_vfx"
  private const val K_FPS = "ff_set_fps_v2"
  private const val K_MINIMAP_MODE = "ff_set_minimap_mode"
  private const val K_HD_TEXTURE = "ff_set_hd_tex"
  private const val K_VISUAL_FX = "ff_set_visual_fx"
  private const val K_NOTCH_SCREEN = "ff_set_notch_screen"
  private const val K_LOBBY_STYLE = "ff_set_lobby_style"
  private const val K_DISPLAY_OWN_LOBBY = "ff_set_own_lobby"
  private const val K_DISPLAY_LEADER_LOBBY = "ff_set_leader_lobby"
  private const val K_GYRO_LOBBY = "ff_set_gyro_lobby"
  private const val K_REC_REPLAY = "ff_set_rec_replay"
  private const val K_REC_HIGHLIGHT = "ff_set_rec_highlight"
  private const val K_REC_VOICE = "ff_set_rec_voice"
  private const val K_NTF_STRANGER_INV = "ff_set_ntf_stranger_inv"
  private const val K_NTF_IN_MATCH_INV = "ff_set_ntf_in_match_inv"
  private const val K_NTF_TEAM_INV_REQ = "ff_set_ntf_team_inv_req"
  private const val K_NTF_LOBBY_POPUP_FR = "ff_set_ntf_lobby_popup_fr"
  private const val K_NTF_FRIEND_REC_SYS = "ff_set_ntf_friend_rec_sys"
  private const val K_NTF_CHAT_BUBBLE = "ff_set_ntf_chat_bubble"
  private const val K_NTF_REC_FR_AFTER = "ff_set_ntf_rec_fr_after"
  private const val K_NTF_REC_TM_AFTER = "ff_set_ntf_rec_tm_after"
  private const val K_NTF_OUT_VIB = "ff_set_ntf_out_vib"
  private const val K_NTF_TEAM_UP_REC = "ff_set_ntf_team_up_rec"
  private const val K_NTF_ARENA_INV = "ff_set_ntf_arena_inv"
  private const val K_NTF_ARENA_JOIN_REQ = "ff_set_ntf_arena_join_req"
  private const val K_NTF_PUSH_DIA = "ff_set_ntf_push_dia"
  private const val K_NTF_PUSH_OFFLINE_FR = "ff_set_ntf_push_offline_fr"
  private const val K_NTF_PUSH_VET_RET = "ff_set_ntf_push_vet_ret"
  private const val K_ACC_RECOVERY_EMAIL = "ff_set_acc_recovery_email"
  private const val K_ACC_AGE_RANGE = "ff_set_acc_age_range"
  private const val K_ACC_AGE_CHANGED_MS = "ff_set_acc_age_changed_ms"
  private const val K_ACC_LANGUAGE = "ff_set_acc_language"
  private const val K_ACC_AUTO_UPLOAD = "ff_set_acc_auto_upload"
  private const val K_ACC_SYNC_TS = "ff_set_acc_sync_ts"
  private const val K_ACC_SPECTATE = "ff_set_acc_spectate"
  private const val K_ACC_VIEW_ROLE = "ff_set_acc_view_role"
  private const val K_ACC_FOLLOW_IN_MATCH = "ff_set_acc_follow_in_match"
  private const val K_ACC_NET_OPT = "ff_set_acc_net_opt"
  private const val K_ACC_PLAY_GAMES = "ff_set_acc_play_games"
  private const val K_ACC_SYNC_BACKUP = "ff_cloud_sync_snapshot"
  private const val K_ACC_LOGIN_HISTORY = "ff_acc_login_history"
  private const val K_SND_MASTER = "ff_set_snd_master"
  private const val K_SND_EFFECTS = "ff_set_snd_effects"
  private const val K_SND_AMBIENT = "ff_set_snd_ambient"
  private const val K_SND_MUSIC = "ff_set_snd_music"
  private const val K_SND_SFX = "ff_set_snd_sfx"
  private const val K_SND_STREAK = "ff_set_snd_streak"
  private const val K_SND_VOICES = "ff_set_snd_voices"
  private const val K_SND_MY_EMOTE = "ff_set_snd_my_emote"
  private const val K_SND_PTT = "ff_set_snd_ptt"
  private const val K_SND_VOICE_VOL = "ff_set_snd_voice_vol"
  private const val K_SND_BG_ACTIVE = "ff_set_snd_bg_active"
  private const val K_SND_BLOCK_LOW_BEHAVIOR = "ff_set_snd_block_low_beh"
  private const val K_SND_QUICK_MSGS = "ff_set_snd_quick_msgs"

  private fun parseOrder(raw: String?, fallback: List<String>): List<String> {
    if (raw.isNullOrBlank()) return fallback
    val parsed = raw.split(',').map { it.trim() }.filter { it in fallback }.distinct()
    val missing = fallback.filter { it !in parsed }
    val combined = parsed + missing
    return if (combined.size == fallback.size) combined else fallback
  }

  private fun parseQuickMessages(raw: String?): List<String> {
    if (raw.isNullOrBlank()) return FreeFireSettingsData.DEFAULT_QUICK_MESSAGES
    val list =
      raw
        .split("||")
        .map { it.replace('\n', ' ').trim().take(40) }
        .filter { it.isNotEmpty() }
        .take(10)
    return if (list.isEmpty()) FreeFireSettingsData.DEFAULT_QUICK_MESSAGES else list
  }

  fun load(prefs: SharedPreferences?): FreeFireSettingsData {
    if (prefs == null) return FreeFireSettingsData()
    val rawLeftFire = prefs.getString(K_LEFT_FIRE, "Always") ?: "Always"
    val normalizedLeftFire = if (rawLeftFire == "Scope Only") "Show when scoped" else rawLeftFire
    val rawModeTab = prefs.getString(K_PU_MODE_TAB, "Classic Modes") ?: "Classic Modes"
    val normalizedModeTab =
      if (rawModeTab == "Team Clash Modes") "Team Clash Modes" else "Classic Modes"
    val legacyGloo = prefs.getBoolean("ff_set_pu_gloo", true)
    return FreeFireSettingsData(
      selectedHudSlot = prefs.getInt(K_HUD_SLOT, 4).coerceIn(1, 4),
      aimPrecision = prefs.getString(K_AIM_PRECISION, "Default") ?: "Default",
      leftFireButton = normalizedLeftFire,
      holdFireToScopeSniper = prefs.getBoolean(K_HOLD_FIRE_SNIPER, true),
      dragHeadshotEnabled = prefs.getBoolean(K_DRAG_HEADSHOT, true),
      quickWeaponSwitchButton = prefs.getBoolean(K_QUICK_SWAP_BTN, true),
      quickReloadButton = prefs.getBoolean(K_QUICK_RELOAD_BTN, true),
      reloadProgressCrosshair = prefs.getBoolean(K_RELOAD_CROSSHAIR, true),
      freeCameraButton = prefs.getBoolean(K_FREE_CAM_BTN, true),
      autoSwitchGun = prefs.getBoolean(K_AUTO_SWITCH_GUN, true),
      hudTips = prefs.getBoolean(K_HUD_TIPS, false),
      skillCooldownHud = prefs.getBoolean(K_SKILL_COOLDOWN, false),
      throwableSlotMode = prefs.getString(K_THROWABLE_SLOT, "Single Slot") ?: "Single Slot",
      leftWheelSetting = prefs.getString(K_LEFT_WHEEL, "Dynamic") ?: "Dynamic",
      runMode = prefs.getString(K_RUN_MODE, "Mixed") ?: "Mixed",
      vehicleControlMode = prefs.getString(K_VEHICLE_CTRL, "Two-handed") ?: "Two-handed",
      crosshairType = prefs.getString(K_CROSSHAIR, "New") ?: "New",
      damageIndicator = prefs.getString(K_DMG_IND, "New") ?: "New",
      hitmarkerStyle = prefs.getString(K_HITMARKER, "New") ?: "New",
      smartMessageSuggestions = prefs.getBoolean(K_SMART_MSG, true),
      teammateNickname = prefs.getString(K_TEAM_NICK, "Display") ?: "Display",
      enemyOutline = prefs.getBoolean(K_ENEMY_OUTLINE, false),
      displaySpNumberFirst = prefs.getBoolean(K_SP_FIRST, false),
      scoreboardAccessType = prefs.getString(K_SCOREBOARD_ACC, "Tap") ?: "Tap",
      inMatchTips = prefs.getString(K_IN_MATCH_TIPS, "Classic") ?: "Classic",
      eliminationNotifications = prefs.getString(K_ELIM_NOTIF, "Classic") ?: "Classic",
      gunshotAlerts = prefs.getBoolean(K_GUNSHOT_ALERTS, true),
      itemFinder = prefs.getString(K_ITEM_FINDER, "Always On") ?: "Always On",
      autoQuickMessages = prefs.getBoolean(K_AUTO_QUICK_MSG, true),
      generalSens = prefs.getInt(K_SENS_GEN, 130).coerceIn(0, 200),
      redDotSens = prefs.getInt(K_SENS_RED, 88).coerceIn(0, 200),
      scope2xSens = prefs.getInt(K_SENS_2X, 80).coerceIn(0, 200),
      scope4xSens = prefs.getInt(K_SENS_4X, 72).coerceIn(0, 200),
      sniperSens = prefs.getInt(K_SENS_SNIPER, 60).coerceIn(0, 200),
      freeLookSens = prefs.getInt(K_SENS_FREE, 105).coerceIn(0, 200),
      gyroscopeMode = "Off",
      gyroscopeSens = 0,
      autoPickupModeTab = normalizedModeTab,
      autoPickupWeapons = prefs.getBoolean(K_PU_WEAPONS, true),
      autoPickupAmmo = prefs.getBoolean(K_PU_AMMO, true),
      autoPickupArmor = prefs.getBoolean(K_PU_ARMOR, true),
      autoPickupAttachments = prefs.getBoolean(K_PU_ATTACH, true),
      autoPickupMedkits = prefs.getBoolean(K_PU_MED, true),
      autoPickupGrenades = prefs.getBoolean(K_PU_GRENADES, true),
      autoPickupSpecialEquipments = prefs.getBoolean(K_PU_SPECIAL, legacyGloo),
      autoPickupEventItems = prefs.getBoolean(K_PU_EVENT, true),
      tcAutoPickupArmor = prefs.getBoolean(K_TC_PU_ARMOR, true),
      tcAutoPickupAttachments = prefs.getBoolean(K_TC_PU_ATTACH, true),
      tcAutoPickupMedkits = prefs.getBoolean(K_TC_PU_MED, true),
      tcAutoPickupGrenades = prefs.getBoolean(K_TC_PU_GRENADES, true),
      tcAutoPickupSpecialEquipments = prefs.getBoolean(K_TC_PU_SPECIAL, true),
      tcAutoPickupEventItems = prefs.getBoolean(K_TC_PU_EVENT, true),
      autoPickupMaxMedkits = prefs.getInt(K_PU_MAX_MEDKITS, 6).coerceIn(1, 8),
      autoPickupAmmoLimit = prefs.getInt(K_PU_AMMO_LIMIT, 120).coerceIn(30, 240),
      autoPickupAutoReloadOnAmmo = prefs.getBoolean(K_PU_AUTO_RELOAD_AMMO, true),
      classicPickupOrder =
        parseOrder(
          prefs.getString(K_PU_CLASSIC_ORDER, null),
          FreeFireSettingsData.DEFAULT_CLASSIC_PICKUP_ORDER,
        ),
      tcPickupOrder =
        parseOrder(
          prefs.getString(K_PU_TC_ORDER, null),
          FreeFireSettingsData.DEFAULT_TC_PICKUP_ORDER,
        ),
      autoPickupSpeed = prefs.getString(K_PU_SPEED, "Fast") ?: "Fast",
      vibrationMaster = prefs.getBoolean(K_VIB_MASTER, true),
      vibrationGunshot = prefs.getBoolean(K_VIB_GUN, true),
      vibrationDamage = prefs.getBoolean(K_VIB_DMG, true),
      vibrationVehicle = prefs.getBoolean(K_VIB_VEH, false),
      graphicsQuality =
        when (prefs.getString(K_GFX, "Standard")) {
          "Smooth", "Standard", "Ultra", "Max" -> prefs.getString(K_GFX, "Standard") ?: "Standard"
          else -> "Standard"
        },
      collectionSpecialEffects = prefs.getBoolean(K_COLLECTION_VFX, false),
      highFpsMode =
        when (prefs.getString(K_FPS, "High")) {
          "Normal", "Enhanced", "High" -> prefs.getString(K_FPS, "High") ?: "High"
          else -> "High"
        },
      minimapMode =
        if (prefs.getString(K_MINIMAP_MODE, "North Up") == "Rotating") "Rotating" else "North Up",
      hdTextureEnabled = prefs.getBoolean(K_HD_TEXTURE, true),
      visualEffectsEnabled = prefs.getBoolean(K_VISUAL_FX, false),
      notchScreenEnabled = prefs.getBoolean(K_NOTCH_SCREEN, true),
      lobbyStyle =
        if (prefs.getString(K_LOBBY_STYLE, "Classic") == "Dynamic") "Dynamic" else "Classic",
      displayOwnLobby = prefs.getBoolean(K_DISPLAY_OWN_LOBBY, false),
      displayTeamLeaderLobby = prefs.getBoolean(K_DISPLAY_LEADER_LOBBY, false),
      gyroscopeEffectInLobby = false,
      replayEnabled = prefs.getBoolean(K_REC_REPLAY, true),
      highlightsEnabled = prefs.getBoolean(K_REC_HIGHLIGHT, true),
      recordVoiceEnabled = prefs.getBoolean(K_REC_VOICE, false),
      strangerInvitesAccept = prefs.getBoolean(K_NTF_STRANGER_INV, true),
      inMatchInvitationNotificationsAccept = prefs.getBoolean(K_NTF_IN_MATCH_INV, true),
      receiveTeamInvitesAndRequestsAccept = prefs.getBoolean(K_NTF_TEAM_INV_REQ, true),
      lobbyPopupFriendRequests = prefs.getBoolean(K_NTF_LOBBY_POPUP_FR, true),
      friendRecommendationViaFriendsSystemAccept = prefs.getBoolean(K_NTF_FRIEND_REC_SYS, true),
      chatBubbleEnabled = prefs.getBoolean(K_NTF_CHAT_BUBBLE, true),
      recommendFriendsAfterMatchesAccept = prefs.getBoolean(K_NTF_REC_FR_AFTER, true),
      recommendTeamsAfterMatchesAccept = prefs.getBoolean(K_NTF_REC_TM_AFTER, true),
      outOfMatchVibration = prefs.getBoolean(K_NTF_OUT_VIB, true),
      teamUpRecommendation = prefs.getBoolean(K_NTF_TEAM_UP_REC, false),
      arenaTeamInvitationsAccept = prefs.getBoolean(K_NTF_ARENA_INV, true),
      arenaTeamJoinRequestsAccept = prefs.getBoolean(K_NTF_ARENA_JOIN_REQ, true),
      pushDiamondMembership = prefs.getBoolean(K_NTF_PUSH_DIA, true),
      pushOfflineFriendNotification = prefs.getBoolean(K_NTF_PUSH_OFFLINE_FR, false),
      pushVeteranReturnNotificationToFriends = prefs.getBoolean(K_NTF_PUSH_VET_RET, false),
      recoveryEmail = prefs.getString(K_ACC_RECOVERY_EMAIL, "") ?: "",
      ageRange =
        if (prefs.getString(K_ACC_AGE_RANGE, "18 or above") == "Below 18") "Below 18" else "18 or above",
      ageRangeLastChangedMs = prefs.getLong(K_ACC_AGE_CHANGED_MS, 0L),
      appLanguage = prefs.getString(K_ACC_LANGUAGE, "English") ?: "English",
      autoUploadSetting = prefs.getBoolean(K_ACC_AUTO_UPLOAD, true),
      lastSettingsSyncMs = prefs.getLong(K_ACC_SYNC_TS, 0L),
      allowFriendsToSpectate = prefs.getBoolean(K_ACC_SPECTATE, true),
      allowOthersToViewRole = prefs.getBoolean(K_ACC_VIEW_ROLE, true),
      allowPlayersToFollowInMatch =
        when (prefs.getString(K_ACC_FOLLOW_IN_MATCH, "All Players")) {
          "Don't Allow", "Friends Only", "All Players" ->
            prefs.getString(K_ACC_FOLLOW_IN_MATCH, "All Players") ?: "All Players"
          else -> "All Players"
        },
      networkOptimization = prefs.getBoolean(K_ACC_NET_OPT, false),
      playGamesConnected = prefs.getBoolean(K_ACC_PLAY_GAMES, false),
      masterVolume = prefs.getInt(K_SND_MASTER, 100).coerceIn(0, 100),
      effectsVolume = prefs.getInt(K_SND_EFFECTS, 100).coerceIn(0, 100),
      ambientVolume = prefs.getInt(K_SND_AMBIENT, 100).coerceIn(0, 100),
      musicVolume = prefs.getInt(K_SND_MUSIC, 25).coerceIn(0, 100),
      sfxVolume = prefs.getInt(K_SND_SFX, 22).coerceIn(0, 100),
      eliminationStreakVolume = prefs.getInt(K_SND_STREAK, 24).coerceIn(0, 100),
      characterVoicesEnabled = prefs.getBoolean(K_SND_VOICES, true),
      playMyEmoteSoundsOnly = prefs.getBoolean(K_SND_MY_EMOTE, false),
      pushToTalkEnabled = prefs.getBoolean(K_SND_PTT, false),
      voiceVolume = prefs.getInt(K_SND_VOICE_VOL, 100).coerceIn(0, 100),
      activeInDeviceBackground = prefs.getBoolean(K_SND_BG_ACTIVE, false),
      blockLowBehaviorPlayers = prefs.getBoolean(K_SND_BLOCK_LOW_BEHAVIOR, true),
      quickMessages = parseQuickMessages(prefs.getString(K_SND_QUICK_MSGS, null)),
    )
  }

  fun save(prefs: SharedPreferences?, data: FreeFireSettingsData) {
    prefs?.edit()?.apply {
      putInt(K_HUD_SLOT, data.selectedHudSlot.coerceIn(1, 4))
      putString(K_AIM_PRECISION, data.aimPrecision)
      putString(K_LEFT_FIRE, data.leftFireButton)
      putBoolean(K_HOLD_FIRE_SNIPER, data.holdFireToScopeSniper)
      putBoolean(K_DRAG_HEADSHOT, data.dragHeadshotEnabled)
      putBoolean(K_QUICK_SWAP_BTN, data.quickWeaponSwitchButton)
      putBoolean(K_QUICK_RELOAD_BTN, data.quickReloadButton)
      putBoolean(K_RELOAD_CROSSHAIR, data.reloadProgressCrosshair)
      putBoolean(K_FREE_CAM_BTN, data.freeCameraButton)
      putBoolean(K_AUTO_SWITCH_GUN, data.autoSwitchGun)
      putBoolean(K_HUD_TIPS, data.hudTips)
      putBoolean(K_SKILL_COOLDOWN, data.skillCooldownHud)
      putString(K_THROWABLE_SLOT, data.throwableSlotMode)
      putString(K_LEFT_WHEEL, data.leftWheelSetting)
      putString(K_RUN_MODE, data.runMode)
      putString(K_VEHICLE_CTRL, data.vehicleControlMode)
      putString(K_CROSSHAIR, data.crosshairType)
      putString(K_DMG_IND, data.damageIndicator)
      putString(K_HITMARKER, data.hitmarkerStyle)
      putBoolean(K_SMART_MSG, data.smartMessageSuggestions)
      putString(K_TEAM_NICK, data.teammateNickname)
      putBoolean(K_ENEMY_OUTLINE, data.enemyOutline)
      putBoolean(K_SP_FIRST, data.displaySpNumberFirst)
      putString(K_SCOREBOARD_ACC, data.scoreboardAccessType)
      putString(K_IN_MATCH_TIPS, data.inMatchTips)
      putString(K_ELIM_NOTIF, data.eliminationNotifications)
      putBoolean(K_GUNSHOT_ALERTS, data.gunshotAlerts)
      putString(K_ITEM_FINDER, data.itemFinder)
      putBoolean(K_AUTO_QUICK_MSG, data.autoQuickMessages)
      putInt(K_SENS_GEN, data.generalSens)
      putInt(K_SENS_RED, data.redDotSens)
      putInt(K_SENS_2X, data.scope2xSens)
      putInt(K_SENS_4X, data.scope4xSens)
      putInt(K_SENS_SNIPER, data.sniperSens)
      putInt(K_SENS_FREE, data.freeLookSens)
      putString(K_GYRO_MODE, "Off")
      putInt(K_SENS_GYRO, 0)
      putString(K_PU_MODE_TAB, data.autoPickupModeTab)
      putBoolean(K_PU_WEAPONS, data.autoPickupWeapons)
      putBoolean(K_PU_AMMO, data.autoPickupAmmo)
      putBoolean(K_PU_ARMOR, data.autoPickupArmor)
      putBoolean(K_PU_ATTACH, data.autoPickupAttachments)
      putBoolean(K_PU_MED, data.autoPickupMedkits)
      putBoolean(K_PU_GRENADES, data.autoPickupGrenades)
      putBoolean(K_PU_SPECIAL, data.autoPickupSpecialEquipments)
      putBoolean(K_PU_EVENT, data.autoPickupEventItems)
      putBoolean(K_TC_PU_ARMOR, data.tcAutoPickupArmor)
      putBoolean(K_TC_PU_ATTACH, data.tcAutoPickupAttachments)
      putBoolean(K_TC_PU_MED, data.tcAutoPickupMedkits)
      putBoolean(K_TC_PU_GRENADES, data.tcAutoPickupGrenades)
      putBoolean(K_TC_PU_SPECIAL, data.tcAutoPickupSpecialEquipments)
      putBoolean(K_TC_PU_EVENT, data.tcAutoPickupEventItems)
      putInt(K_PU_MAX_MEDKITS, data.autoPickupMaxMedkits)
      putInt(K_PU_AMMO_LIMIT, data.autoPickupAmmoLimit)
      putBoolean(K_PU_AUTO_RELOAD_AMMO, data.autoPickupAutoReloadOnAmmo)
      putString(K_PU_CLASSIC_ORDER, data.classicPickupOrder.joinToString(","))
      putString(K_PU_TC_ORDER, data.tcPickupOrder.joinToString(","))
      putString(K_PU_SPEED, data.autoPickupSpeed)
      putBoolean(K_VIB_MASTER, data.vibrationMaster)
      putBoolean(K_VIB_GUN, data.vibrationGunshot)
      putBoolean(K_VIB_DMG, data.vibrationDamage)
      putBoolean(K_VIB_VEH, data.vibrationVehicle)
      putString(K_GFX, data.graphicsQuality)
      putBoolean(K_COLLECTION_VFX, data.collectionSpecialEffects)
      putString(K_FPS, data.highFpsMode)
      putString(K_MINIMAP_MODE, data.minimapMode)
      putBoolean(K_HD_TEXTURE, data.hdTextureEnabled)
      putBoolean(K_VISUAL_FX, data.visualEffectsEnabled)
      putBoolean(K_NOTCH_SCREEN, data.notchScreenEnabled)
      putString(K_LOBBY_STYLE, data.lobbyStyle)
      putBoolean(K_DISPLAY_OWN_LOBBY, data.displayOwnLobby)
      putBoolean(K_DISPLAY_LEADER_LOBBY, data.displayTeamLeaderLobby)
      putBoolean(K_GYRO_LOBBY, false)
      putBoolean(K_REC_REPLAY, data.replayEnabled)
      putBoolean(K_REC_HIGHLIGHT, data.highlightsEnabled)
      putBoolean(K_REC_VOICE, data.recordVoiceEnabled)
      putBoolean(K_NTF_STRANGER_INV, data.strangerInvitesAccept)
      putBoolean(K_NTF_IN_MATCH_INV, data.inMatchInvitationNotificationsAccept)
      putBoolean(K_NTF_TEAM_INV_REQ, data.receiveTeamInvitesAndRequestsAccept)
      putBoolean(K_NTF_LOBBY_POPUP_FR, data.lobbyPopupFriendRequests)
      putBoolean(K_NTF_FRIEND_REC_SYS, data.friendRecommendationViaFriendsSystemAccept)
      putBoolean(K_NTF_CHAT_BUBBLE, data.chatBubbleEnabled)
      putBoolean(K_NTF_REC_FR_AFTER, data.recommendFriendsAfterMatchesAccept)
      putBoolean(K_NTF_REC_TM_AFTER, data.recommendTeamsAfterMatchesAccept)
      putBoolean(K_NTF_OUT_VIB, data.outOfMatchVibration)
      putBoolean(K_NTF_TEAM_UP_REC, data.teamUpRecommendation)
      putBoolean(K_NTF_ARENA_INV, data.arenaTeamInvitationsAccept)
      putBoolean(K_NTF_ARENA_JOIN_REQ, data.arenaTeamJoinRequestsAccept)
      putBoolean(K_NTF_PUSH_DIA, data.pushDiamondMembership)
      putBoolean(K_NTF_PUSH_OFFLINE_FR, data.pushOfflineFriendNotification)
      putBoolean(K_NTF_PUSH_VET_RET, data.pushVeteranReturnNotificationToFriends)
      putString(K_ACC_RECOVERY_EMAIL, data.recoveryEmail.trim())
      putString(K_ACC_AGE_RANGE, data.ageRange)
      putLong(K_ACC_AGE_CHANGED_MS, data.ageRangeLastChangedMs)
      putString(K_ACC_LANGUAGE, data.appLanguage)
      putBoolean(K_ACC_AUTO_UPLOAD, data.autoUploadSetting)
      putLong(K_ACC_SYNC_TS, data.lastSettingsSyncMs)
      putBoolean(K_ACC_SPECTATE, data.allowFriendsToSpectate)
      putBoolean(K_ACC_VIEW_ROLE, data.allowOthersToViewRole)
      putString(K_ACC_FOLLOW_IN_MATCH, data.allowPlayersToFollowInMatch)
      putBoolean(K_ACC_NET_OPT, data.networkOptimization)
      putBoolean(K_ACC_PLAY_GAMES, data.playGamesConnected)
      putInt(K_SND_MASTER, data.masterVolume.coerceIn(0, 100))
      putInt(K_SND_EFFECTS, data.effectsVolume.coerceIn(0, 100))
      putInt(K_SND_AMBIENT, data.ambientVolume.coerceIn(0, 100))
      putInt(K_SND_MUSIC, data.musicVolume.coerceIn(0, 100))
      putInt(K_SND_SFX, data.sfxVolume.coerceIn(0, 100))
      putInt(K_SND_STREAK, data.eliminationStreakVolume.coerceIn(0, 100))
      putBoolean(K_SND_VOICES, data.characterVoicesEnabled)
      putBoolean(K_SND_MY_EMOTE, data.playMyEmoteSoundsOnly)
      putBoolean(K_SND_PTT, data.pushToTalkEnabled)
      putInt(K_SND_VOICE_VOL, data.voiceVolume.coerceIn(0, 100))
      putBoolean(K_SND_BG_ACTIVE, data.activeInDeviceBackground)
      putBoolean(K_SND_BLOCK_LOW_BEHAVIOR, data.blockLowBehaviorPlayers)
      putString(
        K_SND_QUICK_MSGS,
        data.quickMessages
          .map { it.replace("||", " ").replace('\n', ' ').trim().take(40) }
          .filter { it.isNotEmpty() }
          .joinToString("||"),
      )
      apply()
    }
  }

  fun uploadSettingsBackup(
    prefs: SharedPreferences?,
    data: FreeFireSettingsData,
    nowMs: Long = System.currentTimeMillis(),
  ): Long {
    val payload =
      listOf(
        data.selectedHudSlot.toString(),
        data.generalSens.toString(),
        data.graphicsQuality,
        data.masterVolume.toString(),
        data.effectsVolume.toString(),
        data.ambientVolume.toString(),
        data.musicVolume.toString(),
        data.sfxVolume.toString(),
        data.voiceVolume.toString(),
        data.appLanguage,
        data.allowFriendsToSpectate.toString(),
        data.allowOthersToViewRole.toString(),
        data.allowPlayersToFollowInMatch,
        data.networkOptimization.toString(),
        data.ageRange,
      ).joinToString("|")
    prefs?.edit()?.apply {
      putString(K_ACC_SYNC_BACKUP, payload)
      putLong(K_ACC_SYNC_TS, nowMs)
      apply()
    }
    return nowMs
  }

  fun downloadSettingsBackup(
    prefs: SharedPreferences?,
    current: FreeFireSettingsData,
  ): FreeFireSettingsData? {
    val raw = prefs?.getString(K_ACC_SYNC_BACKUP, null) ?: return null
    val parts = raw.split('|')
    if (parts.size < 12) return null
    val ts = prefs.getLong(K_ACC_SYNC_TS, current.lastSettingsSyncMs)
    return current.copy(
      selectedHudSlot = parts[0].toIntOrNull()?.coerceIn(1, 4) ?: current.selectedHudSlot,
      generalSens = parts[1].toIntOrNull()?.coerceIn(0, 200) ?: current.generalSens,
      graphicsQuality = parts[2].ifBlank { current.graphicsQuality },
      musicVolume = parts[3].toIntOrNull()?.coerceIn(0, 100) ?: current.musicVolume,
      sfxVolume = parts[4].toIntOrNull()?.coerceIn(0, 100) ?: current.sfxVolume,
      voiceVolume = parts[5].toIntOrNull()?.coerceIn(0, 100) ?: current.voiceVolume,
      appLanguage = parts[6].ifBlank { current.appLanguage },
      allowFriendsToSpectate = parts[7].toBooleanStrictOrNull() ?: current.allowFriendsToSpectate,
      allowOthersToViewRole = parts[8].toBooleanStrictOrNull() ?: current.allowOthersToViewRole,
      allowPlayersToFollowInMatch = parts[9].ifBlank { current.allowPlayersToFollowInMatch },
      networkOptimization = parts[10].toBooleanStrictOrNull() ?: current.networkOptimization,
      ageRange = parts[11].ifBlank { current.ageRange },
      lastSettingsSyncMs = ts,
    )
  }

  fun loadLoginHistory(prefs: SharedPreferences?, fallbackDisplayName: String): List<String> {
    val raw = prefs?.getString(K_ACC_LOGIN_HISTORY, null)
    if (!raw.isNullOrBlank()) {
      val list = raw.split("||").filter { it.isNotBlank() }
      if (list.isNotEmpty()) return list
    }
    return listOf(
      "Active Session · Google ($fallbackDisplayName) · Region INDIA",
      "Previous Login · Android Device · Security Verified",
    )
  }

  fun appendLoginHistory(prefs: SharedPreferences?, entry: String) {
    if (prefs == null || entry.isBlank()) return
    val existing =
      prefs.getString(K_ACC_LOGIN_HISTORY, null)
        ?.split("||")
        ?.filter { it.isNotBlank() }
        .orEmpty()
    val updated = (listOf(entry.replace("||", " ").trim()) + existing).distinct().take(6)
    prefs.edit().putString(K_ACC_LOGIN_HISTORY, updated.joinToString("||")).apply()
  }
}
