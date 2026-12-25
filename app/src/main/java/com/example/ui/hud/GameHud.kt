package com.example.ui.hud

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.io.File
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ViceSurfaceSolid
import com.example.ui.theme.ViceVoid
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.ai.MultilingualAiAssistant
import com.example.game.audio.CombatSfxEvent
import com.example.game.gl.Vice3DViewport
import com.example.game.gl.ViceGlRenderer
import com.example.game.state.CameraDistanceMode
import com.example.game.state.DropPhase
import com.example.game.state.GameSimulation
import com.example.game.state.HitZone
import com.example.game.state.HudElementId
import com.example.game.state.HudLayoutConfig
import com.example.game.state.HudLayoutStore
import com.example.game.state.HudSnapshot
import com.example.game.state.LandingReactionType
import com.example.game.state.ParkourActionType
import com.example.game.state.TimeOfDayPreset
import com.example.game.state.WeaponType
import com.example.game.state.WeatherMode
import com.example.game.voice.VoiceChatManager
import com.example.game.voice.VoiceWebViewHost
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GoldenHour
import com.example.ui.theme.NeonPink
import com.example.ui.theme.PalmMint
import com.example.ui.theme.SunsetCoral
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.ViceSurface

@Composable
fun ViceHorizonScreen(
  sim: GameSimulation,
  renderer: ViceGlRenderer,
  hud: HudSnapshot,
  voiceManager: VoiceChatManager,
  aiAssistant: MultilingualAiAssistant,
  permanentPlayerCode: String = "",
  accountDisplayName: String = "",
  onStartMatchFromLobby: () -> Unit,
  onInvitePeerById: (String) -> Unit,
  onAcceptPeerInvite: () -> Unit,
  onDeclinePeerInvite: () -> Unit = { voiceManager.declineIncomingInvite() },
  onRemoveRemoteSquadMember: (String) -> Unit = { voiceManager.removeRemoteSquadMember(it) },
  onSyncLobbyState: () -> Unit,
  onToggleMute: () -> Unit,
  onUpdateSoundSettings: (Int, Int, Int, Boolean, Boolean, Boolean, Int, Int, Int) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
  onPlaySoundPreview: (CombatSfxEvent) -> Unit = {},
  onHudForceRefresh: () -> Unit,
  showStartupSequence: Boolean = false,
  onStartupSequenceComplete: () -> Unit = {},
) {
  val context = LocalContext.current
  val haptics = LocalHapticFeedback.current
  val hudPrefs = remember(context) {
    context.applicationContext.getSharedPreferences("vice_local_profile", Context.MODE_PRIVATE)
  }
  var settingsData by remember(hudPrefs) { mutableStateOf(FreeFireSettingsStore.load(hudPrefs)) }
  var hudConfig by remember(hudPrefs) {
    mutableStateOf(HudLayoutStore.loadSlot(hudPrefs, settingsData.selectedHudSlot))
  }
  var isSettingsOpen by remember { mutableStateOf(false) }
  var isHudCustomizeOpen by remember { mutableStateOf(false) }
  var isProfileOpen by remember { mutableStateOf(false) }
  var isScoreboardOpen by remember { mutableStateOf(false) }
  var isTacticalMapOpen by remember { mutableStateOf(false) }
  val voiceState by voiceManager.uiState.collectAsStateWithLifecycle()
  val voiceBridgeActivated by voiceManager.bridgeActivated.collectAsStateWithLifecycle()
  val aiState by aiAssistant.state.collectAsStateWithLifecycle()
  var pendingAiRecordOnPermission by remember { mutableStateOf(false) }
  var prevAutoMsgLowHp by remember { mutableStateOf(false) }
  var prevAutoMsgOutsideZone by remember { mutableStateOf(false) }
  var prevAutoMsgKoCount by remember { mutableStateOf(0) }
  var wasPlayingInMatch by remember { mutableStateOf(false) }
  var postMatchRecommendationBanner by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(accountDisplayName) {
    val activeName = accountDisplayName.ifBlank { "NS☞RAFTAR√②" }
    FreeFireSettingsStore.appendLoginHistory(
      hudPrefs,
      "Session · Google ($activeName) · Region INDIA",
    )
  }

  LaunchedEffect(isProfileOpen, hud.isPlaying, hud.isGunShopOpen, hud.isStyleShopOpen) {
    if (hud.isPlaying) {
      isProfileOpen = false
    }
    sim.isProfileScreenOpen = isProfileOpen && !hud.isPlaying && !hud.isGunShopOpen && !hud.isStyleShopOpen
  }

  LaunchedEffect(hud.isPlaying, hud.isPlayerEliminated, hud.isMatchWon, hud.isPaused, hud.isBagOpen, hud.isGunShopOpen) {
    if (!hud.isPlaying || hud.isPlayerEliminated || hud.isMatchWon || hud.isPaused || hud.isBagOpen || hud.isGunShopOpen) {
      isTacticalMapOpen = false
    }
  }

  LaunchedEffect(settingsData) {
    sim.input.sensitivityMultiplier = settingsData.effectiveCameraMultiplier()
    sim.input.redDotSensMultiplier = settingsData.effectiveRedDotMultiplier()
    sim.input.scope2xSensMultiplier = settingsData.effectiveScope2xMultiplier()
    sim.input.scope4xSensMultiplier = settingsData.effectiveScope4xMultiplier()
    sim.input.sniperSensMultiplier = settingsData.effectiveSniperMultiplier()
    sim.input.aimPrecisionMode = settingsData.aimPrecision
    sim.input.holdFireToScopeSniper = settingsData.holdFireToScopeSniper
    sim.input.dragHeadshotEnabled = settingsData.dragHeadshotEnabled
    sim.input.autoSwitchGun = settingsData.autoSwitchGun
    sim.input.enemyOutlineEnabled = settingsData.enemyOutline
    sim.input.graphicsQualityLevel =
      when (settingsData.graphicsQuality) {
        "Smooth" -> 0
        "Standard" -> 1
        "Ultra" -> 2
        else -> 3
      }
    sim.input.collectionSpecialEffects = settingsData.collectionSpecialEffects
    sim.input.highFpsLevel =
      when (settingsData.highFpsMode) {
        "Normal" -> 0
        "Enhanced" -> 1
        else -> 2
      }
    sim.input.hdTextureEnabled = settingsData.hdTextureEnabled
    sim.input.visualEffectsEnabled = settingsData.visualEffectsEnabled
    sim.input.lobbyStyleDynamic = settingsData.lobbyStyle == "Dynamic"
    sim.input.displayOwnLobby = settingsData.displayOwnLobby
    sim.input.displayTeamLeaderLobby = settingsData.displayTeamLeaderLobby
    sim.input.gyroscopeEffectInLobby = false
    sim.input.inMatchGyroMode = "Off"
    sim.input.gyroSensitivityMultiplier = 0f
    sim.input.lobbyGyroYawOffset = 0f
    sim.input.lobbyGyroPitchOffset = 0f
    sim.input.autoPickupWeapons = settingsData.effectiveWeaponsPickup()
    sim.input.autoPickupAmmo = settingsData.effectiveAmmoPickup()
    sim.input.autoPickupArmor = settingsData.effectiveArmorPickup()
    sim.input.autoPickupAttachments = settingsData.effectiveAttachmentsPickup()
    sim.input.autoPickupMedkits = settingsData.effectiveMedkitsPickup()
    sim.input.autoPickupGrenades = settingsData.effectiveGrenadesPickup()
    sim.input.autoPickupSpecialEquipments = settingsData.effectiveSpecialEquipmentsPickup()
    sim.input.autoPickupEventItems = settingsData.effectiveEventItemsPickup()
    sim.input.autoPickupFastMode = settingsData.autoPickupSpeed == "Fast"
    sim.input.autoPickupMaxMedkits = settingsData.autoPickupMaxMedkits
    sim.input.autoPickupAmmoLimit = settingsData.autoPickupAmmoLimit
    sim.input.autoPickupAutoReloadOnAmmo = settingsData.autoPickupAutoReloadOnAmmo
    sim.input.autoPickupPriorityOrder = settingsData.activePickupPriorityOrder()
    sim.input.characterVoicesEnabled = settingsData.characterVoicesEnabled
    sim.input.playMyEmoteSoundsOnly = settingsData.playMyEmoteSoundsOnly
    sim.input.customQuickMessages = settingsData.quickMessages
    onUpdateSoundSettings(
      settingsData.musicVolume,
      settingsData.sfxVolume,
      settingsData.eliminationStreakVolume,
      settingsData.characterVoicesEnabled,
      settingsData.playMyEmoteSoundsOnly,
      settingsData.activeInDeviceBackground,
      settingsData.masterVolume,
      settingsData.effectsVolume,
      settingsData.ambientVolume,
    )
    voiceManager.setVoiceVolume(settingsData.voiceVolume)
    voiceManager.setPushToTalkEnabled(settingsData.pushToTalkEnabled)
    voiceManager.setActiveInDeviceBackground(settingsData.activeInDeviceBackground)
    voiceManager.setBlockLowBehaviorPlayers(settingsData.blockLowBehaviorPlayers)
    voiceManager.updateNotificationSettings(
      strangerInvitesAccept = settingsData.strangerInvitesAccept,
      receiveTeamInvitesAndRequestsAccept = settingsData.receiveTeamInvitesAndRequestsAccept,
      arenaTeamInvitationsAccept = settingsData.arenaTeamInvitationsAccept,
      arenaTeamJoinRequestsAccept = settingsData.arenaTeamJoinRequestsAccept,
    )
    sim.input.allowPlayersToFollowInMatch = settingsData.allowPlayersToFollowInMatch
    sim.input.networkOptimization = settingsData.networkOptimization
    voiceManager.updateAccountVisibilityAndNetworkSettings(
      allowFriendsToSpectate = settingsData.allowFriendsToSpectate,
      allowOthersToViewRole = settingsData.allowOthersToViewRole,
      allowPlayersToFollowInMatch = settingsData.allowPlayersToFollowInMatch,
      networkOptimization = settingsData.networkOptimization,
    )
    if (settingsData.scoreboardAccessType == "Off") {
      isScoreboardOpen = false
    }
    if (settingsData.runMode == "Tap") {
      sim.input.sprintHeld = false
    }
  }

  LaunchedEffect(hud.isPlaying, hud.playerHealth, hud.playerInsideSafeZone, hud.npcDefeatedCount, settingsData.autoQuickMessages, settingsData.recommendFriendsAfterMatchesAccept, settingsData.recommendTeamsAfterMatchesAccept) {
    if (!hud.isPlaying) {
      if (wasPlayingInMatch) {
        wasPlayingInMatch = false
        postMatchRecommendationBanner =
          when {
            settingsData.recommendFriendsAfterMatchesAccept && settingsData.recommendTeamsAfterMatchesAccept ->
              "POST-MATCH · RECOMMENDED FRIENDS & SQUAD READY"
            settingsData.recommendFriendsAfterMatchesAccept ->
              "POST-MATCH · RECOMMENDED FRIEND ༒•Mųşķăñ"
            settingsData.recommendTeamsAfterMatchesAccept ->
              "POST-MATCH · RECOMMENDED TEAM ༒Manjeet༒ (2/4)"
            else -> null
          }
      }
      prevAutoMsgLowHp = false
      prevAutoMsgOutsideZone = false
      prevAutoMsgKoCount = hud.npcDefeatedCount
      isScoreboardOpen = false
      return@LaunchedEffect
    }
    wasPlayingInMatch = true
    postMatchRecommendationBanner = null
    if (!settingsData.autoQuickMessages) return@LaunchedEffect
    val isLowHp = hud.playerHealth in 1..70
    if (isLowHp && !prevAutoMsgLowHp) {
      sim.sendQuickMessage("Need Medkit!")
    }
    prevAutoMsgLowHp = isLowHp

    val isOutside = !hud.playerInsideSafeZone
    if (isOutside && !prevAutoMsgOutsideZone) {
      sim.sendQuickMessage("Move to Safe Zone!")
    }
    prevAutoMsgOutsideZone = isOutside

    if (hud.npcDefeatedCount > prevAutoMsgKoCount) {
      sim.sendQuickMessage("Enemy down!")
      prevAutoMsgKoCount = hud.npcDefeatedCount
    }
  }

  LaunchedEffect(voiceManager, aiAssistant, context) {
    val appCtx = context.applicationContext
    voiceManager.attachContext(appCtx)
    aiAssistant.attachContext(appCtx)
    val granted =
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    voiceManager.onMicPermissionChanged(granted)
    aiAssistant.onMicPermissionChanged(granted)
  }

  val micPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      voiceManager.onMicPermissionChanged(granted)
      aiAssistant.onMicPermissionChanged(granted)
      if (granted && pendingAiRecordOnPermission) {
        pendingAiRecordOnPermission = false
        aiAssistant.startVoiceRecording()
      } else {
        pendingAiRecordOnPermission = false
      }
    }

  val handleMicToggle: () -> Unit = {
    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    val granted =
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    if (!granted) {
      voiceManager.setMicMuted(false)
      micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    } else {
      if (!voiceState.hasMicPermission) {
        voiceManager.onMicPermissionChanged(true)
        aiAssistant.onMicPermissionChanged(true)
      }
      voiceManager.toggleMicMute()
    }
  }

  val handleSpeakerToggle: () -> Unit = {
    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    voiceManager.toggleSpeakerMute()
  }

  val handleConnectVoice = {
    val targetId = voiceState.remotePeerIdInput.trim()
    val granted =
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    if (targetId.isNotEmpty() && !granted) {
      voiceManager.markPendingConnectForPermission()
      micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    } else {
      if (granted && !voiceState.hasMicPermission) {
        voiceManager.onMicPermissionChanged(true)
        aiAssistant.onMicPermissionChanged(true)
      }
      voiceManager.connectVoice()
    }
  }

  val handleAiVoiceToggle = {
    if (aiState.isRecording) {
      aiAssistant.stopRecordingAndSendVoiceQuestion()
    } else {
      val granted =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
          PackageManager.PERMISSION_GRANTED
      if (!granted) {
        pendingAiRecordOnPermission = true
        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
      } else {
        aiAssistant.onMicPermissionChanged(true)
        aiAssistant.startVoiceRecording()
      }
    }
  }

  if (hud.isPlaying || hud.isGunShopOpen || hud.isStyleShopOpen || hud.isBagOpen || aiState.isOpen || isSettingsOpen || isHudCustomizeOpen || isProfileOpen || isTacticalMapOpen) {
    BackHandler {
      if (isTacticalMapOpen) {
        isTacticalMapOpen = false
      } else if (isHudCustomizeOpen) {
        isHudCustomizeOpen = false
      } else if (isSettingsOpen) {
        isSettingsOpen = false
      } else if (isProfileOpen) {
        isProfileOpen = false
      } else if (aiState.isOpen) {
        aiAssistant.closePanel()
      } else if (hud.isStyleShopOpen) {
        sim.closeStyleShop()
        onHudForceRefresh()
      } else if (hud.isBagOpen) {
        sim.closeBag()
        onHudForceRefresh()
      } else if (hud.isGunShopOpen) {
        sim.closeGunShop()
        onHudForceRefresh()
      } else if (hud.isPlayerEliminated || hud.isMatchWon) {
        sim.returnToLobby()
        onHudForceRefresh()
        onSyncLobbyState()
      } else if (hud.isPlaying) {
        sim.isPaused = !sim.isPaused
        onHudForceRefresh()
      }
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    // 0. Headless PeerJS WebRTC Voice WebView Bridge (strictly on-demand so unused Chromium renderer never eats RAM or crashes under 3D GLB load)
    val shouldMountVoiceWebView =
      voiceBridgeActivated ||
        voiceState.remotePeerIdInput.isNotBlank() ||
        voiceState.incomingInvite != null ||
        voiceState.remoteSquadPeers.isNotEmpty() ||
        !voiceState.isMicMuted
    if (shouldMountVoiceWebView) {
      VoiceWebViewHost(
        manager = voiceManager,
        modifier = Modifier.align(Alignment.TopStart),
        onRendererGone = { voiceManager.deactivateVoiceBridge() },
      )
    }

    // 1. Fullscreen OpenGL ES 3.0 3D World Viewport
    Vice3DViewport(renderer = renderer, modifier = Modifier.fillMaxSize())

    // 2. Camera Orbit / Scope Aim Touch Drag Layer (underneath HUD buttons)
    // Also allows passive camera orbit while spectating killer, with zero control over killer!
    val canOrbitCamera =
      hud.isPlaying &&
        !hud.isPaused &&
        !hud.isGunShopOpen &&
        !hud.isStyleShopOpen &&
        !hud.isBagOpen &&
        !aiState.isOpen &&
        !isSettingsOpen &&
        !isHudCustomizeOpen &&
        !isTacticalMapOpen &&
        !hud.isMatchWon &&
        (!hud.isPlayerEliminated || hud.isSpectatingKiller)
    if (canOrbitCamera) {
      val latestIsDriving by rememberUpdatedState(hud.isDriving)
      val latestIsEliminated by rememberUpdatedState(hud.isPlayerEliminated)
      val latestDropPhase by rememberUpdatedState(hud.dropPhase)
      Box(
        modifier =
          Modifier.fillMaxSize().pointerInput(Unit) {
            val slop = viewConfiguration.touchSlop * 0.35f
            val dpiLookScale = (1.8f / density.coerceAtLeast(1.0f)).coerceIn(0.70f, 1.35f)
            awaitEachGesture {
              val down = awaitFirstDown(requireUnconsumed = true)
              if (
                down.position.x < this.size.width * 0.5f &&
                  !latestIsDriving &&
                  !latestIsEliminated &&
                  latestDropPhase == DropPhase.GROUND
              ) {
                if (sim.cancelAutoSprint()) {
                  onHudForceRefresh()
                }
              }
              var lastPos = down.position
              var dragging = false
              while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id }
                if (change == null || !change.pressed || change.isConsumed) break
                val delta = change.position - lastPos
                if (!dragging) {
                  val distFromDown = (change.position - down.position).getDistance()
                  if (distFromDown >= slop) {
                    dragging = true
                    if (delta != Offset.Zero) {
                      change.consume()
                      sim.input.addOrbitDelta(delta.x * dpiLookScale, delta.y * dpiLookScale)
                    }
                    lastPos = change.position
                  }
                } else if (delta != Offset.Zero) {
                  change.consume()
                  sim.input.addOrbitDelta(delta.x * dpiLookScale, delta.y * dpiLookScale)
                  lastPos = change.position
                }
              }
            }
          }
      )
    }

    // 2B. Tactical Scope Reticle, Unscoped Crosshair, Hitmarkers & World-Projected Floating Damage Popups
    if (hud.isPlaying && !hud.isPlayerEliminated && !hud.isPaused && !hud.isGunShopOpen) {
      FloatingDamagePopupsOverlay(
        popups = hud.damagePopups,
        damageIndicator = settingsData.damageIndicator,
      )
      if (hud.isScoped) {
        TacticalScopeOverlay(
          weapon = hud.equippedWeapon,
          showReloadRing = hud.isReloading && settingsData.reloadProgressCrosshair,
          reloadProgress = hud.reloadProgress,
          magazineAmmo = hud.magazineAmmo,
          magazineMax = hud.magazineMax,
          crosshairOnTarget = hud.crosshairOnTarget,
          crosshairOnHead = hud.crosshairOnHead,
        )
        if (hud.lastHitmarkerTimerSec > 0f) {
          CombatHitmarkerAndDamageOverlay(
            hitmarkerStyle = settingsData.hitmarkerStyle,
            damageIndicator = settingsData.damageIndicator,
            hitmarkerTimerSec = hud.lastHitmarkerTimerSec,
            lastHitDamage = hud.lastHitDamage,
            lastHitZone = hud.lastHitZone,
            lastHitArmorAbsorbed = hud.lastHitArmorAbsorbed,
            showCenterFallbackDamage = hud.damagePopups.isEmpty(),
          )
        }
      } else if (hud.equippedWeapon != WeaponType.FISTS && !hud.isDriving && hud.dropPhase == DropPhase.GROUND) {
        CenterCrosshairAndReloadOverlay(
          weapon = hud.equippedWeapon,
          crosshairType = settingsData.crosshairType,
          showReloadRing = hud.isReloading && settingsData.reloadProgressCrosshair,
          reloadProgress = hud.reloadProgress,
          magazineAmmo = hud.magazineAmmo,
          magazineMax = hud.magazineMax,
          hitmarkerStyle = settingsData.hitmarkerStyle,
          damageIndicator = settingsData.damageIndicator,
          hitmarkerTimerSec = hud.lastHitmarkerTimerSec,
          lastHitDamage = hud.lastHitDamage,
          lastHitZone = hud.lastHitZone,
          lastHitArmorAbsorbed = hud.lastHitArmorAbsorbed,
          crosshairOnTarget = hud.crosshairOnTarget,
          crosshairOnHead = hud.crosshairOnHead,
          showCenterFallbackDamage = hud.damagePopups.isEmpty(),
        )
      } else if (hud.lastHitmarkerTimerSec > 0f) {
        CombatHitmarkerAndDamageOverlay(
          hitmarkerStyle = settingsData.hitmarkerStyle,
          damageIndicator = settingsData.damageIndicator,
          hitmarkerTimerSec = hud.lastHitmarkerTimerSec,
          lastHitDamage = hud.lastHitDamage,
          lastHitZone = hud.lastHitZone,
          lastHitArmorAbsorbed = hud.lastHitArmorAbsorbed,
          showCenterFallbackDamage = hud.damagePopups.isEmpty(),
        )
      }
    }

    // 2C. PUBG-style Hard Rooftop Fall Screen-Edge Impact Flash
    if (hud.isPlaying && !hud.isPlayerEliminated && hud.activeLandingReaction == LandingReactionType.HARD_STAGGER) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(
              Brush.radialGradient(
                0.0f to Color.Transparent,
                0.62f to Color.Transparent,
                1.0f to SunsetCoral.copy(alpha = 0.42f),
              )
            )
            .testTag("hard_fall_vignette")
      )
    }

    // 3. Free Fire-Style 3D Squad Lobby Overlay
    AnimatedVisibility(
      visible = !showStartupSequence && !hud.isPlaying && !hud.isGunShopOpen && !hud.isStyleShopOpen && !isProfileOpen,
      enter = fadeIn(),
      exit = fadeOut(),
    ) {
      ViceLobbyOverlay(
        hud = hud,
        voiceState = voiceState,
        permanentPlayerCode = permanentPlayerCode,
        accountDisplayName = accountDisplayName,
        onStartMatch = onStartMatchFromLobby,
        onRotateHero = { deltaX -> sim.input.addOrbitDelta(deltaX, 0f) },
        onOpenGunShop = {
          sim.openGunShop()
          onHudForceRefresh()
        },
        onOpenStyleShop = {
          sim.openStyleShop()
          onHudForceRefresh()
        },
        onSelectHeroModel = { model ->
          sim.selectHeroCharacterModel(model)
          onHudForceRefresh()
          onSyncLobbyState()
        },
        onTriggerEmote = { emote ->
          sim.triggerEmote(emote)
          onHudForceRefresh()
        },
        onCycleHeroPreset = {
          sim.cycleHeroPreset()
          onHudForceRefresh()
          onSyncLobbyState()
        },
        onCycleWeapon = {
          if (hud.ownedWeapons.size > 1) {
            sim.cycleWeapon()
          } else {
            sim.openGunShop()
          }
          onHudForceRefresh()
          onSyncLobbyState()
        },
        onEquipGunOverlay = {
          sim.triggerEquipGunOverlay()
          onHudForceRefresh()
          onSyncLobbyState()
        },
        onToggleSitPose = {
          sim.toggleLobbySitPose()
          onHudForceRefresh()
        },
        onCycleTimePreset = {
          val values = TimeOfDayPreset.entries
          sim.timePreset = values[(hud.timePreset.ordinal + 1) % values.size]
          onHudForceRefresh()
        },
        onCycleDropZone = {
          sim.cycleActiveDropZone()
          onHudForceRefresh()
          onSyncLobbyState()
        },
        onSelectMap = { mapId ->
          sim.switchMap(mapId)
          onHudForceRefresh()
          onSyncLobbyState()
        },
        onSelectNexteraDropZone = { zone ->
          sim.selectLobbyDropZone(zone)
          onHudForceRefresh()
          onSyncLobbyState()
        },
        onSelectIndiaDropZone = { zone ->
          sim.selectIndiaDropZone(zone)
          onHudForceRefresh()
          onSyncLobbyState()
        },
        onToggleAudioMute = onToggleMute,
        onToggleMicMute = handleMicToggle,
        onToggleSpeakerMute = handleSpeakerToggle,
        onRemotePeerIdChange = { voiceManager.updateRemotePeerIdInput(it) },
        onInvitePeerById = onInvitePeerById,
        onConnectVoice = handleConnectVoice,
        onDisconnectVoice = { voiceManager.disconnectVoice() },
        onInviteAiBuddy = { id, name, heroIdx ->
          sim.inviteAiBuddyToLobby(id, name, heroIdx)
          onHudForceRefresh()
        },
        onRemoveSquadMember = { id, isRemoteP2P ->
          if (isRemoteP2P) {
            onRemoveRemoteSquadMember(id)
          } else {
            sim.removeLobbySquadMember(id)
          }
          onHudForceRefresh()
        },
        onAcceptIncomingInvite = onAcceptPeerInvite,
        onDeclineIncomingInvite = onDeclinePeerInvite,
        onOpenHudSettings = { isSettingsOpen = true },
        onOpenProfile = {
          isProfileOpen = true
          sim.isProfileScreenOpen = true
        },
        onActivateVoiceBridge = { voiceManager.activateVoiceBridge() },
        hudScaleMultiplier = hudConfig.effectiveScale(HudElementId.LOBBY_UI),
        notchScreenEnabled = settingsData.notchScreenEnabled,
        lobbyStyle = settingsData.lobbyStyle,
        displayOwnLobby = settingsData.displayOwnLobby,
        displayTeamLeaderLobby = settingsData.displayTeamLeaderLobby,
        collectionSpecialEffects = settingsData.collectionSpecialEffects,
        lobbyPopupFriendRequests = settingsData.lobbyPopupFriendRequests,
        friendRecommendationViaFriendsSystem = settingsData.friendRecommendationViaFriendsSystemAccept,
        chatBubbleEnabled = settingsData.chatBubbleEnabled,
        recommendFriendsAfterMatches = settingsData.recommendFriendsAfterMatchesAccept,
        recommendTeamsAfterMatches = settingsData.recommendTeamsAfterMatchesAccept,
        outOfMatchVibration = settingsData.outOfMatchVibration,
        teamUpRecommendation = settingsData.teamUpRecommendation,
        pushDiamondMembership = settingsData.pushDiamondMembership,
        pushOfflineFriendNotification = settingsData.pushOfflineFriendNotification,
        pushVeteranReturnNotificationToFriends = settingsData.pushVeteranReturnNotificationToFriends,
        allowFriendsToSpectate = settingsData.allowFriendsToSpectate,
        networkOptimization = settingsData.networkOptimization,
        postMatchRecommendationBanner = postMatchRecommendationBanner,
      )
    }

    // 4. Active In-Game HUD vs Winner / Eliminated / Read-Only Killer Spectate HUD
    if (hud.isPlaying && hud.isMatchWon) {
      WinnerOverlay(
        hud = hud,
        onBackToLobby = {
          haptics.performHapticFeedback(HapticFeedbackType.LongPress)
          sim.returnToLobby()
          onHudForceRefresh()
          onSyncLobbyState()
        },
        onPlayAgain = {
          haptics.performHapticFeedback(HapticFeedbackType.LongPress)
          sim.startAirplaneDrop()
          onHudForceRefresh()
          onSyncLobbyState()
        },
      )
    } else if (hud.isPlaying && hud.isPlayerEliminated) {
      if (!hud.isSpectatingKiller) {
        EliminatedOverlay(
          hud = hud,
          onShowKiller = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            sim.startSpectatingKiller()
            onHudForceRefresh()
          },
          onBackToLobby = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            sim.returnToLobby()
            onHudForceRefresh()
            onSyncLobbyState()
          },
        )
      } else {
        SpectatorHudOverlay(
          hud = hud,
          onBackToLobby = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            sim.returnToLobby()
            onHudForceRefresh()
            onSyncLobbyState()
          },
        )
      }
    } else if (hud.isPlaying) {
      BoxWithConstraints(
        modifier =
          Modifier.fillMaxSize()
            .let { m -> if (settingsData.notchScreenEnabled) m.windowInsetsPadding(WindowInsets.safeDrawing) else m }
            .padding(horizontal = 7.dp, vertical = 5.dp)
      ) {
        val compactLandscape = maxHeight <= 500.dp || maxWidth <= 950.dp
        val density = LocalDensity.current
        val containerWidthPx = with(density) { maxWidth.toPx() }
        val containerHeightPx = with(density) { maxHeight.toPx() }
        val baseRadarSize = (if (compactLandscape) 72f else 102f).dp
        val baseJoystickSize = (if (compactLandscape) 86f else 116f).dp
        val radarSize = ((if (compactLandscape) 72f else 102f) * hudConfig.effectiveScale(HudElementId.MINIMAP)).dp
        val joystickSize = ((if (compactLandscape) 86f else 116f) * hudConfig.effectiveScale(HudElementId.JOYSTICK)).dp
        val controlScale = if (compactLandscape) 0.74f else 1f
        val statusScale = hudConfig.effectiveScale(HudElementId.STATUS_BAR)
        val voiceScale = hudConfig.effectiveScale(HudElementId.VOICE_HUD)
        val topUtilScale = hudConfig.effectiveScale(HudElementId.TOP_UTILITIES)
        val actionPillScale = hudConfig.effectiveScale(HudElementId.ACTION_PILLS)
        val killFeedScale = hudConfig.effectiveScale(HudElementId.KILL_FEED)
        val floatingJoystickState = rememberFloatingJoystickState()

        // Full-left-side floating joystick capture layer (placed first so all left buttons win touches above it)
        val showFloatingJoystickZone =
          !hud.isPaused &&
            !hud.isGunShopOpen &&
            !hud.isBagOpen &&
            !hud.isCarjacking &&
            !hud.isDriving &&
            !isSettingsOpen &&
            !isHudCustomizeOpen &&
            !isTacticalMapOpen &&
            (hud.dropPhase == DropPhase.GROUND || hud.dropPhase == DropPhase.FREEFALL || hud.dropPhase == DropPhase.PARACHUTE)
        if (showFloatingJoystickZone) {
          LeftScreenFloatingJoystickZone(
            state = floatingJoystickState,
            joystickSize = joystickSize,
            isDynamicWheel = settingsData.leftWheelSetting == "Dynamic",
            runMode = settingsData.runMode,
            onMove = { mx, my ->
              sim.input.moveX = mx
              sim.input.moveY = my
            },
            onDragSprintChange = { sprinting -> sim.input.sprintHeld = sprinting },
            onTouchDown = { if (sim.cancelAutoSprint()) onHudForceRefresh() },
            modifier = Modifier.align(Alignment.BottomStart),
          )
        }

        // Top-Left Independent Anchors: Minimap, Voice Strip, Emote, Quick Chat, Pet, Camera
        val showLootFinder =
          when (settingsData.itemFinder) {
            "Always Off" -> false
            "Recommended Time" -> hud.vestLevel < 3 || hud.equippedWeapon == WeaponType.FISTS || hud.medkitCount == 0
            else -> true
          }
        MinimapRadar(
          hud = hud,
          houses = sim.world.houses,
          glbBuildings = sim.world.glbBuildings,
          onTapMap = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            isTacticalMapOpen = true
            onHudForceRefresh()
          },
          radarSize = radarSize,
          showGunshotAlerts = settingsData.gunshotAlerts,
          showLootFinder = showLootFinder,
          showTeammateNicknames = (settingsData.teammateNickname == "Display"),
          isRotatingMinimap = (settingsData.minimapMode == "Rotating"),
          modifier =
            Modifier.align(Alignment.TopStart)
              .hudElementOffset(HudElementId.MINIMAP, hudConfig, containerWidthPx, containerHeightPx),
        )

        // Independent Voice Strip (Speaker + Mic + Wifi + Eye)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy((5f * voiceScale).dp),
          modifier =
            Modifier.align(Alignment.TopStart)
              .padding(start = baseRadarSize + (if (compactLandscape) 6.dp else 8.dp))
              .hudElementOffset(HudElementId.VOICE_HUD, hudConfig, containerWidthPx, containerHeightPx),
        ) {
          Column(verticalArrangement = Arrangement.spacedBy((3f * voiceScale).dp)) {
            FreeFireGlyphTapCircle(
              glyph = FreeFireHudGlyph.SPEAKER_ON,
              contentDesc = if (voiceState.isSpeakerMuted) "Unmute Speaker" else "Mute Speaker",
              onClick = handleSpeakerToggle,
              diameter = ((if (compactLandscape) 24f else 28f) * voiceScale).coerceIn(22f, 44f).dp,
              isActive = voiceState.isSpeakerMuted,
              activeAccent = SunsetCoral,
              iconTint = if (voiceState.isSpeakerMuted) SunsetCoral else Color.White,
              testTagName = "hud_speaker_circle_button",
            )
            FreeFireGlyphTapCircle(
              glyph = FreeFireHudGlyph.MIC_ON,
              contentDesc = if (voiceState.isMicMuted) "Unmute Mic" else "Mute Mic",
              onClick = handleMicToggle,
              diameter = ((if (compactLandscape) 24f else 28f) * voiceScale).coerceIn(22f, 44f).dp,
              isActive = !voiceState.isMicMuted,
              activeAccent = PalmMint,
              iconTint = if (voiceState.isMicMuted) Color.White.copy(alpha = 0.72f) else PalmMint,
              testTagName = "hud_mic_circle_button",
            )
          }
          Icon(
            imageVector = Icons.Filled.Wifi,
            contentDescription = "Network Connection",
            tint = if (settingsData.networkOptimization) PalmMint else Color.White,
            modifier = Modifier.size((15f * voiceScale).dp),
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            FreeFireHudGlyphIcon(
              glyph = FreeFireHudGlyph.FREE_LOOK_EYE,
              tint = Color.White,
              modifier = Modifier.size((14f * voiceScale).dp),
            )
            Text(
              text = "${hud.aliveBotsCount + 1}",
              style = MaterialTheme.typography.labelSmall.copy(
                fontSize = ((if (compactLandscape) 9f else 11f) * voiceScale).sp,
                fontWeight = FontWeight.Bold,
              ),
              color = Color.White,
            )
          }
        }

        // Independent Emote, Quick Chat, Pet Scan, Camera Snap (center-anchored so resizing one never moves neighbors)
        val socialTopCy = if (compactLandscape) 72.dp else 82.dp
        val socialStartBase = baseRadarSize + (if (compactLandscape) 6.dp else 8.dp)
        val socialStep = if (compactLandscape) 31.dp else 40.dp

        val emoteScale = controlScale * hudConfig.effectiveScale(HudElementId.EMOTE)
        val emoteD = (36f * emoteScale).coerceIn(26f, 56f).dp
        FreeFireGlyphTapCircle(
          glyph = FreeFireHudGlyph.EMOTE_SMILE,
          contentDesc = "Emote",
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            sim.triggerEmote()
            onHudForceRefresh()
          },
          diameter = emoteD,
          modifier =
            Modifier.align(Alignment.TopStart)
              .offset(x = socialStartBase + 16.dp - emoteD * 0.5f, y = socialTopCy - emoteD * 0.5f)
              .hudElementOffset(HudElementId.EMOTE, hudConfig, containerWidthPx, containerHeightPx),
          testTagName = "hud_emote_button",
        )

        val chatScale = controlScale * hudConfig.effectiveScale(HudElementId.QUICK_CHAT)
        val chatD = (34f * chatScale).coerceIn(24f, 52f).dp
        FreeFireGlyphTapCircle(
          glyph = FreeFireHudGlyph.QUICK_CHAT_BUBBLE,
          contentDesc = "Quick Chat",
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            val msg = settingsData.quickMessages.firstOrNull { it.isNotBlank() } ?: "Enemy spotted!"
            sim.sendQuickMessage(msg)
            onHudForceRefresh()
          },
          diameter = chatD,
          modifier =
            Modifier.align(Alignment.TopStart)
              .offset(x = socialStartBase + 16.dp + socialStep - chatD * 0.5f, y = socialTopCy - chatD * 0.5f)
              .hudElementOffset(HudElementId.QUICK_CHAT, hudConfig, containerWidthPx, containerHeightPx),
          testTagName = "hud_quick_chat_button",
        )

        val petScale = controlScale * hudConfig.effectiveScale(HudElementId.PET_ACTION)
        val petD = (34f * petScale).coerceIn(24f, 52f).dp
        FreeFireGlyphTapCircle(
          glyph = FreeFireHudGlyph.PET_PAW,
          contentDesc = "Pet Radar Scan",
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            sim.triggerPetScan()
            onHudForceRefresh()
          },
          diameter = petD,
          modifier =
            Modifier.align(Alignment.TopStart)
              .offset(x = socialStartBase + 16.dp + socialStep * 2f - petD * 0.5f, y = socialTopCy - petD * 0.5f)
              .hudElementOffset(HudElementId.PET_ACTION, hudConfig, containerWidthPx, containerHeightPx),
          testTagName = "hud_pet_scan_button",
        )

        val camSnapScale = controlScale * hudConfig.effectiveScale(HudElementId.CAMERA_MODE)
        val camSnapD = (34f * camSnapScale).coerceIn(24f, 52f).dp
        FreeFireGlyphTapCircle(
          glyph = FreeFireHudGlyph.CAMERA_SNAP,
          contentDesc = "Camera Angle",
          onClick = {
            val modes = CameraDistanceMode.entries
            sim.cameraMode = modes[(hud.cameraMode.ordinal + 1) % modes.size]
            onHudForceRefresh()
          },
          diameter = camSnapD,
          modifier =
            Modifier.align(Alignment.TopStart)
              .offset(x = socialStartBase + 16.dp + socialStep * 3f - camSnapD * 0.5f, y = socialTopCy - camSnapD * 0.5f)
              .hudElementOffset(HudElementId.CAMERA_MODE, hudConfig, containerWidthPx, containerHeightPx),
          testTagName = "hud_cam_snap_button",
        )

        // Status alerts below base radar position (never pushed by minimap resize)
        Column(
          verticalArrangement = Arrangement.spacedBy(if (compactLandscape) 4.dp else 6.dp),
          modifier =
            Modifier.align(Alignment.TopStart)
              .padding(top = baseRadarSize + (if (compactLandscape) 4.dp else 6.dp)),
        ) {
          if (hud.friendCount > 0) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier =
                Modifier.clip(RoundedCornerShape(6.dp))
                  .background(PalmMint.copy(alpha = 0.22f))
                  .border(0.9.dp, PalmMint.copy(alpha = 0.72f), RoundedCornerShape(6.dp))
                  .clickable {
                    sim.dismissFriends()
                    onHudForceRefresh()
                  }
                  .padding(horizontal = 7.dp, vertical = 3.dp)
                  .testTag("friend_squad_badge"),
            ) {
              Icon(Icons.Filled.Group, contentDescription = "Squad Friends", tint = PalmMint, modifier = Modifier.size(12.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = "BUDDY ×${hud.friendCount}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = TextPrimary,
              )
            }
          }

          if (hud.panickingNpcCount > 0) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier =
                Modifier.clip(RoundedCornerShape(6.dp))
                  .background(SunsetCoral.copy(alpha = 0.22f))
                  .border(0.9.dp, SunsetCoral.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                  .padding(horizontal = 6.dp, vertical = 2.dp)
                  .testTag("panic_badge"),
            ) {
              Icon(Icons.AutoMirrored.Filled.DirectionsRun, contentDescription = "Fleeing Crowd", tint = SunsetCoral, modifier = Modifier.size(11.dp))
              Spacer(modifier = Modifier.width(3.dp))
              Text("${hud.panickingNpcCount} FLEEING", style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp), color = TextPrimary)
            }
          }

          if (hud.dropPhase == DropPhase.GROUND &&
            !hud.isDriving &&
            !hud.isPlayerKnockedDown &&
            !hud.isPaused &&
            !hud.isGunShopOpen &&
            !hud.isBagOpen
          ) {
            Row(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                  Modifier.minimumInteractiveComponentSize()
                    .heightIn(min = 36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                      Brush.horizontalGradient(
                        colors = listOf(Color(0xD8112238), Color(0xD813324D)),
                      ),
                    )
                    .border(1.dp, ElectricCyan.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                    .clickable {
                      haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                      sim.spawnBugattiDivoNearPlayer()
                      onHudForceRefresh()
                    }
                    .padding(horizontal = 9.dp, vertical = 6.dp)
                    .testTag("spawn_bugatti_button"),
              ) {
                Icon(
                  Icons.Filled.DirectionsCar,
                  contentDescription = stringResource(R.string.action_spawn_bugatti),
                  tint = GoldenHour,
                  modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                  text = stringResource(R.string.action_spawn_bugatti),
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (compactLandscape) 8.5.sp else 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                  ),
                  color = ElectricCyan,
                )
              }
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                  Modifier.minimumInteractiveComponentSize()
                    .heightIn(min = 36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                      Brush.horizontalGradient(
                        colors = listOf(Color(0xD8112824), Color(0xD8163D34)),
                      ),
                    )
                    .border(1.dp, PalmMint.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                    .clickable {
                      haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                      sim.spawnNissanGtrNearPlayer()
                      onHudForceRefresh()
                    }
                    .padding(horizontal = 9.dp, vertical = 6.dp)
                    .testTag("spawn_nissan_button"),
              ) {
                Icon(
                  Icons.Filled.DirectionsCar,
                  contentDescription = stringResource(R.string.action_spawn_nissan),
                  tint = GoldenHour,
                  modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                  text = stringResource(R.string.action_spawn_nissan),
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (compactLandscape) 8.5.sp else 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                  ),
                  color = PalmMint,
                )
              }
            }
          }
        }

        // Top-Right Independent Anchors: TOP_UTILITIES, SMART_MSG, ACTION_PILLS
        // Row 1: AUTO, ALIVE, KILL, Settings Gear, Exit Door
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(((if (compactLandscape) 6f else 8f) * topUtilScale).dp),
          modifier =
            Modifier.align(Alignment.TopEnd)
              .hudElementOffset(HudElementId.TOP_UTILITIES, hudConfig, containerWidthPx, containerHeightPx)
              .clip(RoundedCornerShape(4.dp))
              .background(Color(0x9E12161E))
              .padding(horizontal = 7.dp, vertical = 3.dp),
        ) {
          Box(
            modifier =
              Modifier.clip(RoundedCornerShape(3.dp))
                .background(Color(0xAA263238))
                .padding(horizontal = 5.dp, vertical = 1.dp),
          ) {
            Text(
              text = if (settingsData.autoPickupSpeed == "Fast") "AUTO+" else "AUTO",
              fontSize = (8.5f * topUtilScale).coerceIn(6.5f, 13f).sp,
              fontWeight = FontWeight.Bold,
              color = Color.White,
            )
          }
          Text(
            text = "ALIVE ${hud.aliveBotsCount + 1}",
            fontSize = (9.5f * topUtilScale).coerceIn(7f, 14f).sp,
            fontWeight = FontWeight.Bold,
            color = ElectricCyan,
          )
          Text(
            text = "KILL ${hud.npcDefeatedCount}",
            fontSize = (9.5f * topUtilScale).coerceIn(7f, 14f).sp,
            fontWeight = FontWeight.Bold,
            color = SunsetCoral,
          )
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(((if (compactLandscape) 24f else 28f) * topUtilScale).coerceIn(20f, 40f).dp)
                .clip(CircleShape)
                .clickable {
                  haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  isSettingsOpen = true
                }
                .testTag("hud_settings_button"),
          ) {
            Icon(
              painter = painterResource(R.drawable.ic_hud_settings),
              contentDescription = "Settings",
              tint = Color.White,
              modifier = Modifier.size(((if (compactLandscape) 16f else 19f) * topUtilScale).dp),
            )
          }
          FreeFireGlyphTapCircle(
            glyph = FreeFireHudGlyph.EXIT_DOOR,
            contentDesc = "Match Menu",
            onClick = {
              sim.isPaused = true
              onHudForceRefresh()
            },
            diameter = ((if (compactLandscape) 24f else 28f) * topUtilScale).coerceIn(20f, 40f).dp,
            testTagName = "hud_exit_match_button",
          )
        }

        // Smart Message Chip (independent anchor)
        if (settingsData.smartMessageSuggestions && !hud.isPaused && !hud.isGunShopOpen) {
          val smartScale = hudConfig.effectiveScale(HudElementId.SMART_MSG)
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy((4f * smartScale).dp),
            modifier =
              Modifier.align(Alignment.TopEnd)
                .padding(top = if (compactLandscape) 34.dp else 39.dp)
                .hudElementOffset(HudElementId.SMART_MSG, hudConfig, containerWidthPx, containerHeightPx)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xB8181D26))
                .border(0.9.dp, Color(0xFFFFB400).copy(alpha = 0.72f), RoundedCornerShape(14.dp))
                .clickable {
                  haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  sim.sendQuickMessage(hud.smartQuickMessageHint)
                  onHudForceRefresh()
                }
                .padding(horizontal = (8f * smartScale).dp, vertical = (3f * smartScale).dp)
                .testTag("smart_message_suggestion_chip"),
          ) {
            Icon(
              Icons.Filled.ThumbUp,
              contentDescription = "Smart Message",
              tint = Color(0xFFFFB400),
              modifier = Modifier.size((11f * smartScale).dp),
            )
            Text(
              text = hud.smartQuickMessageHint,
              fontSize = ((if (compactLandscape) 8.5f else 9.5f) * smartScale).coerceIn(6.5f, 15f).sp,
              fontWeight = FontWeight.Bold,
              color = Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        // Row 2: Shop Pill + 4 Item Quick-Use Slots (Medkit, Frag, Gloo, Bag)
        val panelScale = (if (compactLandscape) 0.86f else 1f) * actionPillScale
        val panelTopBase =
          if (settingsData.smartMessageSuggestions && !hud.isPaused && !hud.isGunShopOpen) {
            if (compactLandscape) 58.dp else 66.dp
          } else {
            if (compactLandscape) 36.dp else 42.dp
          }
        Column(
          horizontalAlignment = Alignment.End,
          verticalArrangement = Arrangement.spacedBy((2f * panelScale).dp),
          modifier =
            Modifier.align(Alignment.TopEnd)
              .padding(top = panelTopBase),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.width((64f * panelScale).dp)
                .height((20f * panelScale).dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xB4262318))
                .border(0.8.dp, Color(0xFFFFB400).copy(alpha = 0.65f), RoundedCornerShape(3.dp))
                .clickable {
                  sim.openGunShop()
                  onHudForceRefresh()
                }
                .testTag("gun_shop_hud_button"),
          ) {
            Text(
              text = "ARMORY",
              fontSize = (7.5f * panelScale).coerceIn(6f, 11f).sp,
              fontWeight = FontWeight.ExtraBold,
              color = Color(0xFFFFB400),
            )
          }

          // 4 Quick Item Slots (Medkit, Frag, Gloo, Bag)
          Row(horizontalArrangement = Arrangement.spacedBy((2f * panelScale).dp)) {
            FreeFireMiniItemBox(
              label = "MED ${hud.medkitCount}",
              scale = panelScale,
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                if (hud.medkitCount > 0) sim.useQuickMedkit() else sim.toggleBag()
                onHudForceRefresh()
              },
            )
            FreeFireMiniItemBox(
              label = "FRG ${hud.fragGrenadeCount}",
              scale = panelScale,
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                sim.toggleArmFragGrenade()
                onHudForceRefresh()
              },
            )
            FreeFireMiniItemBox(
              label = "GLO ${hud.glooWallCount}",
              scale = panelScale,
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                sim.deployPlayerGlooWall()
                onHudForceRefresh()
              },
            )
            FreeFireMiniItemBox(
              label = "BAG ${hud.bagItems.size}",
              scale = panelScale,
              testTagName = "bag_button",
              onClick = {
                sim.toggleBag()
                onHudForceRefresh()
              },
            )
          }
        }

        // Top-Center: Elimination Crest, Scoreboard & Voice Squad Card
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(5.dp),
          modifier =
            Modifier.align(Alignment.TopCenter)
              .padding(top = if (maxWidth < 900.dp) 82.dp else 4.dp),
        ) {
          if (hud.killCrestTimerSec > 0f && hud.npcDefeatedCount > 0) {
            KillCrestEliminationBanner(
              killCount = hud.npcDefeatedCount,
              isHeadshot = hud.killCrestWasHeadshot,
              targetName = hud.killCrestTargetName,
              remainingSec = hud.killCrestTimerSec,
              durationSec = hud.killCrestDurationSec,
            )
          }

          if (isScoreboardOpen && settingsData.scoreboardAccessType != "Off") {
            MatchScoreboardOverlay(
              rows = hud.scoreboardRows,
              accessType = settingsData.scoreboardAccessType,
              onClose = { isScoreboardOpen = false },
            )
          }

          val incomingInGame = voiceState.incomingInvite
          if (incomingInGame != null && settingsData.inMatchInvitationNotificationsAccept) {
            SquadInvitePopup(
              invite = incomingInGame,
              onAccept = onAcceptPeerInvite,
              onDecline = onDeclinePeerInvite,
            )
          }
        }

        // Skill Cooldown Badges (anchored with baseRadarSize so resizing Minimap never shifts Skill Bar)
        if (settingsData.skillCooldownHud && hud.dropPhase != DropPhase.AIRPLANE && !hud.isPaused && !hud.isGunShopOpen && !hud.isBagOpen) {
          SkillCooldownHudStrip(
            hud = hud,
            onActivateAlok = {
              haptics.performHapticFeedback(HapticFeedbackType.LongPress)
              sim.activateSkillAlok()
              onHudForceRefresh()
            },
            modifier =
              Modifier.align(Alignment.TopStart)
                .padding(top = baseRadarSize + (if (compactLandscape) 78.dp else 96.dp))
                .hudElementOffset(HudElementId.SKILL_BAR, hudConfig, containerWidthPx, containerHeightPx),
          )
        }

        // Bottom-Center Context Prompt (non-critical hints gated by HUD Tips toggle)
        val promptText =
          when {
            hud.dropPhase == DropPhase.AIRPLANE -> null
            hud.dropPhase == DropPhase.FREEFALL ->
              if (hud.isSkydiveDiving) {
                "HEAD-FIRST DIVE · ALT ${hud.altitudeMeters}m · TAP DIVE TO GLIDE"
              } else {
                "AIR GLIDE · ALT ${hud.altitudeMeters}m · STEER WITH JOYSTICK OR TAP DIVE"
              }
            hud.dropPhase == DropPhase.PARACHUTE ->
              "PARACHUTE GLIDE · STEER TO KEY BAYSIDE OR EMERALD UPTOWN"
            hud.isPlayerKnockedDown ->
              if (hud.playerBeingRevivedByName != null) {
                "BEING REVIVED BY ${hud.playerBeingRevivedByName.uppercase()} · ${hud.playerBeingRevivedRemainingSec.coerceIn(1, 5)}s"
              } else {
                "KNOCKED DOWN · CRAWL TO FRIEND (${hud.playerKnockBleedoutSec}s)"
              }
            hud.isRevivingFriend ->
              "REVIVING ${hud.revivingFriendName?.uppercase() ?: "FRIEND"} · ${hud.reviveRemainingSec.coerceIn(1, 5)}s"
            hud.isCarjacking -> "PULLING DRIVER OUT · ${hud.carjackTargetName?.uppercase() ?: ""}"
            hud.activeParkourType == ParkourActionType.CLIMB_LEDGE -> "PULLING UP OVER LEDGE..."
            hud.activeParkourType == ParkourActionType.VAULT_OVER -> "VAULTING BARRIER..."
            !settingsData.hudTips -> null
            hud.activeAttackMove != null -> hud.activeAttackMove.name.replace('_', ' ')
            hud.nearbyParkourLabel != null -> "${hud.nearbyParkourLabel} · TAP CLIMB OR JUMP"
            hud.isProne -> "PRONE · TAP SLEEP OR JUMP TO STAND"
            hud.isSitting -> "SITTING COMFORTABLY · TAP STAND OR MOVE TO GET UP"
            hud.isDriving -> "${hud.activeVehicleName ?: "VEHICLE"} · DRAG TO LOOK"
            hud.nearbyBoatName != null ->
              if (hud.nearbyBoatOccupied) "HIJACK ${hud.nearbyBoatName.uppercase()}"
              else "NEAR ${hud.nearbyBoatName.uppercase()}"
            hud.nearbyVehicleName != null ->
              if (hud.nearbyVehicleOccupied) "CARJACK ${hud.nearbyVehicleName.uppercase()}"
              else "NEAR ${hud.nearbyVehicleName.uppercase()}"
            hud.nearbyGunShop -> "VICE ARMS COUNTER · TAP BUY GUNS"
            hud.nearbyMarketStallLabel != null -> "${hud.nearbyMarketStallLabel.uppercase()} · TAP BUY $25 (+35 HP)"
            hud.nearbyLootLabel != null -> hud.nearbyLootLabel
            hud.insideHouseName != null -> "EXPLORING ${hud.insideHouseName.uppercase()}"
            hud.isSwimming -> "SWIM TOWARD BOATS OR BEACH"
            else -> null
          }
        if (promptText != null) {
          val isClassicTip = settingsData.inMatchTips == "Classic"
          Box(
            modifier =
              Modifier.align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
                .clip(RoundedCornerShape(if (isClassicTip) 50 else 4))
                .background(ViceSurface.copy(alpha = if (isClassicTip) 0.84f else 0.58f))
                .border(
                  width = if (isClassicTip) 1.dp else 0.dp,
                  color = if (isClassicTip) GoldenHour.copy(alpha = 0.45f) else Color.Transparent,
                  shape = RoundedCornerShape(if (isClassicTip) 50 else 4),
                )
                .padding(horizontal = if (isClassicTip) 14.dp else 9.dp, vertical = if (isClassicTip) 6.dp else 2.5.dp)
          ) {
            Text(
              text = promptText,
              style = MaterialTheme.typography.labelSmall.copy(fontSize = if (isClassicTip) 11.sp else 9.sp),
              color = TextPrimary,
            )
          }
        }

        // Bottom-Center near character feet: white compact map alerts & kill feed (customizable via HUD editor)
        val hasFeedText = (hud.lastKillFeedText != null && hud.lastKillFeedTimerSec > 0f) || hud.lastHitBanner != null
        if (hasFeedText) {
          val feedBottomPad = if (promptText != null) 78.dp else 44.dp
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy((2f * killFeedScale).coerceIn(1f, 6f).dp),
            modifier =
              Modifier.align(Alignment.BottomCenter)
                .padding(bottom = feedBottomPad)
                .hudElementOffset(HudElementId.KILL_FEED, hudConfig, containerWidthPx, containerHeightPx),
          ) {
            val killFeed = hud.lastKillFeedText
            if (killFeed != null && hud.lastKillFeedTimerSec > 0f) {
              KillFeedNotificationBanner(
                text = killFeed,
                isHeadshot = hud.lastKillWasHeadshot,
                style = settingsData.eliminationNotifications,
                scale = killFeedScale,
              )
            }
            if (hud.lastHitBanner != null) {
              val bannerFontSp = (8.2f * killFeedScale).coerceIn(5.5f, 16f).sp
              Box(
                modifier =
                  Modifier.clip(RoundedCornerShape(4.dp))
                    .background(Color.Black.copy(alpha = 0.16f))
                    .padding(horizontal = (6f * killFeedScale).dp, vertical = (1.5f * killFeedScale).dp)
                    .testTag("combat_hit_banner")
              ) {
                Text(
                  text = hud.lastHitBanner,
                  style =
                    TextStyle(
                      fontSize = bannerFontSp,
                      fontWeight = FontWeight.Medium,
                      color = Color.White,
                      shadow =
                        Shadow(
                          color = Color.Black.copy(alpha = 0.90f),
                          offset = Offset(0f, 1f),
                          blurRadius = 3f,
                        ),
                    ),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }

        // Bottom Controls: Airborne Plane/Parachute Drop vs On Foot vs Driving Car / Boat
        if (!hud.isPaused && !hud.isGunShopOpen && !hud.isBagOpen && !hud.isCarjacking && !isSettingsOpen && !isHudCustomizeOpen && !isTacticalMapOpen) {
          when {
            hud.dropPhase == DropPhase.AIRPLANE -> {
              DropFlightHudOverlay(
                hud = hud,
                compactLandscape = compactLandscape,
                onEjectTap = {
                  haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                  sim.jumpFromAirplane()
                  onHudForceRefresh()
                },
                onSkipIntro = {
                  sim.skipDropIntro()
                  onHudForceRefresh()
                },
              )
            }
            hud.dropPhase != DropPhase.GROUND -> {
              if (hud.dropPhase == DropPhase.FREEFALL || hud.dropPhase == DropPhase.PARACHUTE) {
                VirtualJoystick(
                  onMove = { mx, my ->
                    sim.input.moveX = mx
                    sim.input.moveY = my
                  },
                  modifier =
                    Modifier.align(Alignment.BottomStart)
                      .padding(bottom = 6.dp)
                      .hudElementOffset(HudElementId.JOYSTICK, hudConfig, containerWidthPx, containerHeightPx),
                  size = joystickSize,
                  isDynamicWheel = settingsData.leftWheelSetting == "Dynamic",
                  runMode = settingsData.runMode,
                  floatingState = floatingJoystickState,
                  onTouchDown = { if (sim.cancelAutoSprint()) onHudForceRefresh() },
                )
              }
              AirborneDropActionPad(
                dropPhase = hud.dropPhase,
                planeCountdownSec = hud.planeCountdownSec,
                altitudeMeters = hud.altitudeMeters,
                isSkydiveDiving = hud.isSkydiveDiving,
                onJumpFromPlaneTap = {
                  haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                  sim.jumpFromAirplane()
                  onHudForceRefresh()
                },
                onToggleDiveTap = {
                  haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                  sim.toggleSkydiveDive()
                  onHudForceRefresh()
                },
                onDeployChuteTap = {
                  haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                  sim.deployParachute()
                  onHudForceRefresh()
                },
                compactScale = controlScale,
                hudConfig = hudConfig,
                containerWidthPx = containerWidthPx,
                containerHeightPx = containerHeightPx,
                modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = 4.dp),
              )
            }
            hud.isDriving -> {
              if (settingsData.vehicleControlMode == "One-handed") {
                OneHandedDrivingWheel(
                  onSteerLeft = { sim.input.steerLeft = it },
                  onSteerRight = { sim.input.steerRight = it },
                  onGasChange = { sim.input.gasHeld = it },
                  onBrakeChange = { sim.input.brakeHeld = it },
                  size = joystickSize * 1.08f,
                  modifier =
                    Modifier.align(Alignment.BottomStart)
                      .padding(bottom = 4.dp)
                      .hudElementOffset(HudElementId.DRIVING_PAD, hudConfig, containerWidthPx, containerHeightPx),
                )
              } else {
                DrivingControlsLeft(
                  onSteerLeft = { sim.input.steerLeft = it },
                  onSteerRight = { sim.input.steerRight = it },
                  compactScale = controlScale,
                  hudConfig = hudConfig,
                  containerWidthPx = containerWidthPx,
                  containerHeightPx = containerHeightPx,
                  modifier = Modifier.align(Alignment.BottomStart).padding(bottom = 4.dp),
                )
              }
              DrivingControlsRight(
                speedKmh = hud.speedKmh,
                isDrifting = hud.isDrifting,
                isBoat = hud.isDrivingBoat,
                onGasChange = { sim.input.gasHeld = it },
                onBrakeChange = { sim.input.brakeHeld = it },
                onDriftChange = { sim.input.handbrakeHeld = it },
                onExitCarTap = {
                  haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                  sim.toggleEnterExitVehicleOrBoat()
                  onHudForceRefresh()
                },
                vehicleName = hud.activeVehicleName,
                gearLabel = hud.vehicleGearLabel,
                nitroNorm = hud.vehicleNitroNorm,
                isBoosting = hud.isVehicleBoosting,
                vehicleHp = hud.vehicleHp,
                onBoostChange = { sim.input.boostHeld = it },
                onHornTap = {
                  haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                  sim.triggerVehicleHorn()
                  onHudForceRefresh()
                },
                vehicleCameraMode = hud.vehicleCameraMode,
                onCycleCameraModeTap = {
                  haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                  sim.cycleVehicleCameraMode()
                  onHudForceRefresh()
                },
                compactScale = controlScale,
                hudConfig = hudConfig,
                containerWidthPx = containerWidthPx,
                containerHeightPx = containerHeightPx,
                modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = 4.dp),
              )
            }
            else -> {
            val statusBottomPad = if (promptText != null) 40.dp else 6.dp
            // Bottom-Center Contextual Revive Heart (independent anchor so resizing EP/HP never shifts it)
            if (hud.isPlayerKnockedDown) {
              val allyName = hud.playerBeingRevivedByName
              val beingRevived = allyName != null
              val revSec = hud.playerBeingRevivedRemainingSec.coerceIn(1, 5)
              val revProg = hud.playerBeingRevivedProgress.coerceIn(0f, 1f)
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier =
                  Modifier.align(Alignment.BottomCenter)
                    .padding(bottom = statusBottomPad + 34.dp)
                    .testTag("player_knocked_revive_status"),
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier =
                    Modifier.size(54.dp)
                      .clip(CircleShape)
                      .background(Color(0xD8151922))
                      .border(1.5.dp, if (beingRevived) PalmMint else SunsetCoral, CircleShape),
                ) {
                  FreeFireHudGlyphIcon(
                    glyph = FreeFireHudGlyph.HELP_UP_HEART,
                    tint = if (beingRevived) Color.White.copy(alpha = 0.45f) else SunsetCoral,
                    modifier = Modifier.size(30.dp),
                  )
                  if (beingRevived) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                      val strokeW = 4.dp.toPx()
                      val inset = strokeW * 0.5f + 2.dp.toPx()
                      drawArc(
                        color = PalmMint,
                        startAngle = -90f,
                        sweepAngle = revProg * 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - inset * 2f, size.height - inset * 2f),
                        style = Stroke(width = strokeW, cap = StrokeCap.Round),
                      )
                    }
                    Text(
                      text = "$revSec",
                      fontSize = 18.sp,
                      fontWeight = FontWeight.ExtraBold,
                      color = GoldenHour,
                    )
                  }
                }
                Box(
                  modifier =
                    Modifier.clip(RoundedCornerShape(8.dp))
                      .background(Color(0xD812161E))
                      .border(1.dp, if (beingRevived) PalmMint else SunsetCoral, RoundedCornerShape(8.dp))
                      .padding(horizontal = 10.dp, vertical = 3.dp),
                ) {
                  Text(
                    text =
                      if (beingRevived) "${allyName.uppercase()} REVIVING · ${revSec}s"
                      else "KNOCKED · ${hud.playerKnockBleedoutSec}s",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (beingRevived) PalmMint else SunsetCoral,
                  )
                }
              }
            } else if (hud.nearbyKnockedFriendId != null || hud.isRevivingFriend) {
              val helpScale = controlScale * hudConfig.effectiveScale(HudElementId.HELP_UP)
              val diameter = (54f * helpScale).coerceIn(46f, 76f).dp
              val reviving = hud.isRevivingFriend
              val countdownSec = hud.reviveRemainingSec.coerceIn(1, 5)
              val progress = hud.reviveProgress.coerceIn(0f, 1f)
              val targetName = (hud.revivingFriendName ?: hud.nearbyKnockedFriendName ?: "FRIEND").uppercase()
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier =
                  Modifier.align(Alignment.BottomCenter)
                    .padding(bottom = statusBottomPad + 34.dp)
                    .hudElementOffset(HudElementId.HELP_UP, hudConfig, containerWidthPx, containerHeightPx),
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier =
                    Modifier
                      .size(diameter)
                      .minimumInteractiveComponentSize()
                      .clip(CircleShape)
                      .background(
                        if (reviving) Color(0xE0141A24)
                        else SunsetCoral.copy(alpha = 0.28f)
                      )
                      .border(
                        width = if (reviving) 1.5.dp else 2.dp,
                        color = if (reviving) Color.White.copy(alpha = 0.35f) else GoldenHour,
                        shape = CircleShape,
                      )
                      .clickable(enabled = !reviving) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        sim.startReviveNearbyFriend()
                        onHudForceRefresh()
                      }
                      .testTag("hud_help_up_button"),
                ) {
                  FreeFireHudGlyphIcon(
                    glyph = FreeFireHudGlyph.HELP_UP_HEART,
                    tint = if (reviving) Color.White.copy(alpha = 0.38f) else GoldenHour,
                    modifier = Modifier.size(diameter * 0.56f),
                  )
                  if (reviving) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                      val strokeW = 4.2.dp.toPx()
                      val inset = strokeW * 0.5f + 1.5.dp.toPx()
                      drawArc(
                        color = PalmMint,
                        startAngle = -90f,
                        sweepAngle = progress * 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - inset * 2f, size.height - inset * 2f),
                        style = Stroke(width = strokeW, cap = StrokeCap.Round),
                      )
                    }
                    Text(
                      text = "$countdownSec",
                      fontSize = (diameter.value * 0.36f).coerceIn(14f, 24f).sp,
                      fontWeight = FontWeight.ExtraBold,
                      color = GoldenHour,
                      modifier = Modifier.testTag("revive_countdown_text"),
                    )
                  }
                }
                Box(
                  modifier =
                    Modifier.clip(RoundedCornerShape(8.dp))
                      .background(Color(0xCC12161E))
                      .border(0.9.dp, if (reviving) PalmMint else GoldenHour, RoundedCornerShape(8.dp))
                      .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                  Text(
                    text = if (reviving) "REVIVING $targetName · ${countdownSec}s" else "HELP UP · $targetName",
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (reviving) PalmMint else GoldenHour,
                  )
                }
              }
            }

            // Free Fire Bottom-Center EP & HP Bars (independent anchor)
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              modifier =
                Modifier.align(Alignment.BottomCenter)
                  .padding(bottom = statusBottomPad)
                  .hudElementOffset(HudElementId.STATUS_BAR, hudConfig, containerWidthPx, containerHeightPx),
            ) {
              if (hud.vestLevel > 0 || hud.helmetLevel > 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                  if (hud.vestLevel > 0) {
                    Icon(
                      Icons.Filled.Shield,
                      contentDescription = "Vest Level ${hud.vestLevel}",
                      tint = if (hud.vestLevel >= 3) Color(0xFFFFB400) else Color.White,
                      modifier = Modifier.size(12.dp).testTag("hud_vest_badge"),
                    )
                  }
                  if (hud.helmetLevel > 0) {
                    Icon(
                      Icons.Filled.Security,
                      contentDescription = "Helmet Level ${hud.helmetLevel}",
                      tint = if (hud.helmetLevel >= 3) Color(0xFFFFB400) else Color.White,
                      modifier = Modifier.size(12.dp).testTag("hud_helmet_badge"),
                    )
                  }
                }
              }
              val epCur = (hud.vestDurability + hud.helmetDurability).coerceIn(0, 250)
              Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                  text = "EP $epCur/250",
                  fontSize = if (compactLandscape) 7.5.sp else 8.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = Color(0xFFFFCA28),
                )
                Text(
                  text = "HP ${hud.playerHealth}/${hud.playerMaxHealth}",
                  fontSize = if (compactLandscape) 8.sp else 9.sp,
                  fontWeight = FontWeight.ExtraBold,
                  color = if (hud.playerHealth < 70) SunsetCoral else Color.White,
                )
              }
              Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Box(
                  modifier =
                    Modifier.width((124f * statusScale).coerceIn(88f, 180f).dp)
                      .height(3.5.dp)
                      .background(Color.Black.copy(alpha = 0.45f)),
                ) {
                  Box(
                    modifier =
                      Modifier.fillMaxWidth((epCur / 250f).coerceIn(0.08f, 1f))
                        .fillMaxHeight()
                        .background(Color(0xFFFFB300)),
                  )
                }
                Box(
                  modifier =
                    Modifier.width((124f * statusScale).coerceIn(88f, 180f).dp)
                      .height(5.dp)
                      .background(Color.Black.copy(alpha = 0.45f)),
                ) {
                  Box(
                    modifier =
                      Modifier.fillMaxWidth((hud.playerHealth / hud.playerMaxHealth.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .background(if (hud.playerHealth < 70) SunsetCoral else Color.White),
                  )
                }
              }
            }

            if (!hud.isPlayerKnockedDown) {
              val sprintScale = controlScale * hudConfig.effectiveScale(HudElementId.SPRINT)
              val sprintD = (54f * sprintScale).dp
              if (settingsData.runMode != "Drag") {
                FreeFireCircleTapButton(
                  kind = FreeFirePostureKind.RUN,
                  onClick = {
                    sim.toggleAutoSprint()
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onHudForceRefresh()
                  },
                  modifier =
                    Modifier.align(Alignment.BottomStart)
                      .offset(
                        x = (baseJoystickSize * 0.50f) - sprintD * 0.5f,
                        y = -(baseJoystickSize + 40.dp - sprintD * 0.5f),
                      )
                      .hudElementOffset(HudElementId.SPRINT, hudConfig, containerWidthPx, containerHeightPx),
                  diameter = sprintD,
                  isActive = hud.isAutoSprinting,
                  activeAccent = PalmMint,
                  testTagName = "sprint_button",
                )
              }
              // Bottom-Left Quick Medkit & Backpack Circular Icons (center-anchored via baseJoystickSize)
              val medkitScale = controlScale * hudConfig.effectiveScale(HudElementId.MEDKIT)
              val medkitD = (44f * medkitScale).coerceIn(30f, 68f).dp
              FreeFireGlyphTapCircle(
                glyph = FreeFireHudGlyph.MEDKIT_PLUS,
                contentDesc = "Quick Medkit",
                onClick = {
                  haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                  if (hud.medkitCount > 0) sim.useQuickMedkit() else sim.toggleBag()
                  onHudForceRefresh()
                },
                diameter = medkitD,
                badgeText = "${hud.medkitCount}",
                isActive = hud.medkitCount > 0 && hud.playerHealth < 140,
                activeAccent = PalmMint,
                modifier =
                  Modifier.align(Alignment.BottomStart)
                    .offset(
                      x = baseJoystickSize + 28.dp - medkitD * 0.5f,
                      y = -(baseJoystickSize * 0.68f + 16.dp - medkitD * 0.5f),
                    )
                    .hudElementOffset(HudElementId.MEDKIT, hudConfig, containerWidthPx, containerHeightPx),
                testTagName = "quick_medkit_circle_button",
              )
              val backpackScale = controlScale * hudConfig.effectiveScale(HudElementId.BACKPACK)
              val backpackD = (46f * backpackScale).coerceIn(30f, 70f).dp
              FreeFireGlyphTapCircle(
                glyph = FreeFireHudGlyph.BACKPACK_PACK,
                contentDesc = "Backpack",
                onClick = {
                  sim.toggleBag()
                  onHudForceRefresh()
                },
                diameter = backpackD,
                badgeText = "${hud.bagItems.size}",
                isActive = hud.isBagOpen,
                activeAccent = ElectricCyan,
                modifier =
                  Modifier.align(Alignment.BottomStart)
                    .offset(
                      x = baseJoystickSize + 28.dp - backpackD * 0.5f,
                      y = -(30.dp - backpackD * 0.5f),
                    )
                    .hudElementOffset(HudElementId.BACKPACK, hudConfig, containerWidthPx, containerHeightPx),
                testTagName = "backpack_circle_button",
              )
              val showLeftFire =
                settingsData.leftFireButton == "Always" ||
                  (hud.equippedWeapon != WeaponType.FISTS &&
                    settingsData.leftFireButton == "Show when scoped" &&
                    hud.isScoped)
              if (showLeftFire) {
                val leftFireScale = controlScale * hudConfig.effectiveScale(HudElementId.LEFT_FIRE)
                val leftFireD = (52f * leftFireScale).coerceIn(34f, 78f).dp
                FreeFireFireHoldCircle(
                  onPressChange = { held ->
                    sim.input.fireHeld = held
                    if (held) sim.input.fireQueued = true
                  },
                  onDragDelta = { dx, dy -> sim.input.addFireDragDelta(dx, dy) },
                  diameter = leftFireD,
                  isFistMode = (hud.equippedWeapon == WeaponType.FISTS),
                  accentColor = Color(hud.equippedWeapon.accentColorHex),
                  testTagName = "left_fire_button",
                  modifier =
                    Modifier.align(Alignment.BottomStart)
                      .offset(
                        x = baseJoystickSize + 80.dp - leftFireD * 0.5f,
                        y = -(baseJoystickSize * 0.62f + 18.dp - leftFireD * 0.5f),
                      )
                      .hudElementOffset(HudElementId.LEFT_FIRE, hudConfig, containerWidthPx, containerHeightPx),
                )
              }
              if (settingsData.freeCameraButton) {
                val eyeScale = controlScale * hudConfig.effectiveScale(HudElementId.FREE_LOOK)
                FreeCameraEyeButton(
                  onDragStart = { sim.input.freeLookActive = true },
                  onDragDelta = { dx, dy ->
                    val freeScale = (settingsData.freeLookSens / 75f).coerceIn(0.2f, 2.5f)
                    sim.input.addFreeLookDelta(dx * freeScale, dy * freeScale)
                  },
                  onDragEnd = { sim.input.freeLookActive = false },
                  diameter = (44f * eyeScale).coerceIn(30f, 68f).dp,
                  modifier =
                    Modifier.align(Alignment.CenterEnd)
                      .padding(end = 10.dp, bottom = 86.dp)
                      .hudElementOffset(HudElementId.FREE_LOOK, hudConfig, containerWidthPx, containerHeightPx),
                )
              }
            }
            VirtualJoystick(
              onMove = { mx, my ->
                sim.input.moveX = mx
                sim.input.moveY = my
              },
              modifier =
                Modifier.align(Alignment.BottomStart)
                  .offset(
                    x = baseJoystickSize * 0.5f - joystickSize * 0.5f,
                    y = -(baseJoystickSize * 0.5f + 4.dp - joystickSize * 0.5f),
                  )
                  .hudElementOffset(HudElementId.JOYSTICK, hudConfig, containerWidthPx, containerHeightPx),
              size = joystickSize,
              isDynamicWheel = settingsData.leftWheelSetting == "Dynamic",
              runMode = settingsData.runMode,
              isSprintingActive = !hud.isPlayerKnockedDown && (hud.isAutoSprinting || hud.isSprinting),
              onDragSprintChange = { sprinting -> sim.input.sprintHeld = sprinting },
              onTouchDown = { if (sim.cancelAutoSprint()) onHudForceRefresh() },
              floatingState = floatingJoystickState,
            )
            if (!hud.isPlayerKnockedDown) {
              OnFootActionPad(
              nearbyVehicleName = hud.nearbyVehicleName,
              nearbyVehicleOccupied = hud.nearbyVehicleOccupied,
              nearbyBoatName = hud.nearbyBoatName,
              nearbyBoatOccupied = hud.nearbyBoatOccupied,
              nearbyGunShop = hud.nearbyGunShop,
              nearbyMarketStallLabel = hud.nearbyMarketStallLabel,
              nearbyDoorLabel = hud.nearbyDoorLabel,
              nearbyDoorIsOpen = hud.nearbyDoorIsOpen,
              nearbyFriendCandidate = hud.nearbyFriendCandidateId != null,
              nearbyParkourLabel = hud.nearbyParkourLabel,
              isSitting = hud.isSitting,
              isProne = hud.isProne,
              isScoped = hud.isScoped,
              equippedWeapon = hud.equippedWeapon,
              glooWallCount = hud.glooWallCount,
              isHoldingGlooWall = hud.isHoldingGlooWall,
              fragGrenadeCount = hud.fragGrenadeCount,
              isHoldingFragGrenade = hud.isHoldingFragGrenade,
              throwableSlotMode = settingsData.throwableSlotMode,
              selectedSingleThrowableIsFrag = hud.selectedSingleThrowableIsFrag,
              quickWeaponSwitchVisible = settingsData.quickWeaponSwitchButton,
              quickReloadVisible = settingsData.quickReloadButton,
              magazineAmmo = hud.magazineAmmo,
              magazineMax = hud.magazineMax,
              isReloading = hud.isReloading,
              onJumpTap = {
                sim.input.jumpQueued = true
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              },
              onClimbTap = {
                sim.input.climbQueued = true
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
              },
              onEnterCraftTap = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                sim.toggleEnterExitVehicleOrBoat()
                onHudForceRefresh()
              },
              onSitToggleTap = {
                sim.toggleSit()
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onHudForceRefresh()
              },
              onProneToggleTap = {
                sim.toggleProne()
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onHudForceRefresh()
              },
              onBefriendTap = {
                sim.befriendNearbyNpc()
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onHudForceRefresh()
              },
              onScopeToggleTap = {
                sim.toggleScope()
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onHudForceRefresh()
              },
              onFireChange = { held ->
                sim.input.fireHeld = held
                if (held) sim.input.fireQueued = true
              },
              onFireDragDelta = { dx, dy -> sim.input.addFireDragDelta(dx, dy) },
              onQuickWeaponSwitchTap = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                sim.quickSwapFirearm()
                onHudForceRefresh()
              },
              onQuickReloadTap = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                sim.triggerManualReload()
                onHudForceRefresh()
              },
              onOpenGunShopTap = {
                sim.openGunShop()
                onHudForceRefresh()
              },
              onBuyMarketSnackTap = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                sim.buyMarketSnack()
                onHudForceRefresh()
              },
              onToggleDoorTap = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                sim.toggleNearbyDoor()
                onHudForceRefresh()
              },
              onDeployGlooWallTap = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                sim.toggleArmGlooWall()
                onHudForceRefresh()
              },
              onThrowFragTap = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                sim.toggleArmFragGrenade()
                onHudForceRefresh()
              },
              onToggleSingleThrowableTap = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                sim.toggleSingleThrowableType()
                onHudForceRefresh()
              },
              compactScale = controlScale,
              hudConfig = hudConfig,
              containerWidthPx = containerWidthPx,
              containerHeightPx = containerHeightPx,
              modifier = Modifier.fillMaxSize().padding(bottom = 4.dp),
            )

              val gunSwitchScale =
                ((if (compactLandscape) 0.80f else if (maxWidth >= 900.dp) 1.08f else 0.94f) * actionPillScale)
                  .coerceIn(0.66f, 1.38f)
              val gunSwitchBottomPad =
                if (compactLandscape) (134f * controlScale).dp
                else if (maxWidth >= 900.dp) (154f * controlScale).dp
                else (142f * controlScale).dp
              NeonWeaponSwitchHud(
                primaryWeapon = hud.primarySlotWeapon,
                primaryAmmo = hud.primarySlotAmmo,
                primaryMaxAmmo = hud.primarySlotMaxAmmo,
                secondaryWeapon = hud.secondarySlotWeapon,
                secondaryAmmo = hud.secondarySlotAmmo,
                secondaryMaxAmmo = hud.secondarySlotMaxAmmo,
                reserveAmmo = hud.reserveAmmo,
                activeSlotIndex = hud.activeWeaponSlotIndex,
                isReloading = hud.isReloading,
                reloadProgress = hud.reloadProgress,
                onSelectPrimary = {
                  haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  if (hud.primarySlotWeapon != null) {
                    sim.equipWeaponSlot(0)
                  } else {
                    sim.openGunShop()
                  }
                  onHudForceRefresh()
                },
                onSelectSecondary = {
                  haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  if (hud.secondarySlotWeapon != null) {
                    sim.equipWeaponSlot(1)
                  } else {
                    sim.openGunShop()
                  }
                  onHudForceRefresh()
                },
                onSelectFist = {
                  haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  sim.equipWeaponSlot(2)
                  onHudForceRefresh()
                },
                onQuickSwap = {
                  haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  sim.swapPrimarySecondaryWeapons()
                  onHudForceRefresh()
                },
                uiScale = gunSwitchScale,
                modifier =
                  Modifier.align(Alignment.BottomEnd)
                    .padding(end = (8f * controlScale).dp, bottom = gunSwitchBottomPad)
                    .hudElementOffset(HudElementId.ACTION_PILLS, hudConfig, containerWidthPx, containerHeightPx),
              )
            }
            }
          }
        }
      }
    }

    // 5. Anytime Free Fire Armory Screen (available in both Lobby, Profile, and Gameplay)
    AnimatedVisibility(
      visible = hud.isGunShopOpen,
      enter = fadeIn(),
      exit = fadeOut(),
    ) {
      FreeFireArmoryScreen(
        hud = hud,
        accountDisplayName = accountDisplayName,
        onSelectWeaponAndSkin = { weaponId, skinId ->
          haptics.performHapticFeedback(HapticFeedbackType.LongPress)
          sim.selectArmoryWeaponAndSkin(weaponId, skinId)
          onHudForceRefresh()
          onSyncLobbyState()
        },
        onToggleGunsmithMod = { mod ->
          haptics.performHapticFeedback(HapticFeedbackType.LongPress)
          sim.toggleGunsmithMod(mod)
          onHudForceRefresh()
          onSyncLobbyState()
        },
        onToggleFavoriteSkin = { skinId ->
          haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          sim.toggleFavoriteArmorySkin(skinId)
          onHudForceRefresh()
        },
        onToggleLobbyWeapon = { weaponId, skinId ->
          haptics.performHapticFeedback(HapticFeedbackType.LongPress)
          sim.toggleLobbyGunForWeapon(weaponId, skinId)
          onHudForceRefresh()
          onSyncLobbyState()
        },
        onArmoryPreviewChanged = { mode, weapon, auraHex ->
          sim.setArmoryPreview(mode, weapon, auraHex)
        },
        onArmoryCharacterDragYaw = { deltaRad ->
          sim.addArmoryPreviewYaw(deltaRad)
        },
        onShareLoadout = { summary ->
          haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          sim.sendQuickMessage("ARMORY: $summary")
          onHudForceRefresh()
        },
        onClose = {
          sim.closeGunShop()
          onHudForceRefresh()
        },
      )
    }

    // 5A. Free Fire Vault Screen (Clean customizable Fashion/Emote/Posture/Collection/Vehicle/Profile/Others shell)
    AnimatedVisibility(
      visible = !hud.isPlaying && hud.isStyleShopOpen && !isProfileOpen,
      enter = fadeIn(),
      exit = fadeOut(),
    ) {
      FreeFireVaultScreen(
        hud = hud,
        accountDisplayName = accountDisplayName,
        notchScreenEnabled = settingsData.notchScreenEnabled,
        onRotateHero = { deltaX -> sim.input.addOrbitDelta(deltaX, 0f) },
        onOpenProfile = {
          sim.closeStyleShop()
          isProfileOpen = true
          sim.isProfileScreenOpen = true
          onHudForceRefresh()
        },
        onSelectCloth = { style ->
          haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          val ok = sim.buyOrEquipCloth(style)
          onHudForceRefresh()
          onSyncLobbyState()
          ok
        },
        onSelectHair = { style ->
          haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          val ok = sim.buyOrEquipHair(style)
          onHudForceRefresh()
          onSyncLobbyState()
          ok
        },
        onSelectPants = { style ->
          haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          val ok = sim.buyOrEquipPants(style)
          onHudForceRefresh()
          onSyncLobbyState()
          ok
        },
        onTriggerEmote = { emote ->
          haptics.performHapticFeedback(HapticFeedbackType.LongPress)
          sim.triggerEmote(emote)
          onHudForceRefresh()
        },
        onClose = {
          sim.closeStyleShop()
          onHudForceRefresh()
        },
      )
    }

    // 5B. Tactical Backpack Modal (Auto-Pickup Loot, Medkits, Guns, Lv.3/4 Vests & Helmets, Remove when full)
    AnimatedVisibility(
      visible = hud.isPlaying && !hud.isPlayerEliminated && hud.isBagOpen,
      enter = fadeIn(),
      exit = fadeOut(),
    ) {
      BackpackModal(
        hud = hud,
        onUseOrEquip = { uid ->
          haptics.performHapticFeedback(HapticFeedbackType.LongPress)
          sim.useOrEquipBagItem(uid)
          onHudForceRefresh()
          onSyncLobbyState()
        },
        onRemove = { uid ->
          haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          sim.removeBagItem(uid, dropToWorld = true)
          onHudForceRefresh()
          onSyncLobbyState()
        },
        onClose = {
          sim.closeBag()
          onHudForceRefresh()
        },
      )
    }

    // 5B. Full-Screen Free Fire-Style Tactical Map Overlay (opened from Minimap tap; no Missions panel)
    AnimatedVisibility(
      visible = hud.isPlaying && !hud.isPlayerEliminated && isTacticalMapOpen && !hud.isPaused && !hud.isGunShopOpen && !hud.isBagOpen,
      enter = fadeIn(),
      exit = fadeOut(),
    ) {
      FreeFireTacticalMapOverlay(
        hud = hud,
        houses = sim.world.houses,
        glbBuildings = sim.world.glbBuildings,
        onClose = {
          isTacticalMapOpen = false
          onHudForceRefresh()
        },
        onTapWorld = { wx, wz ->
          haptics.performHapticFeedback(HapticFeedbackType.LongPress)
          sim.setMapAutoSprintDestination(wx, wz)
          onHudForceRefresh()
        },
        onClearPin = {
          haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          sim.clearMapAutoSprintTarget()
          onHudForceRefresh()
        },
        onRouteAction = {
          haptics.performHapticFeedback(HapticFeedbackType.LongPress)
          if (hud.mapAutoSprintTarget == null) {
            sim.setMapAutoSprintDestination(hud.safeZoneCenterX, hud.safeZoneCenterZ)
          }
          isTacticalMapOpen = false
          onHudForceRefresh()
        },
      )
    }

    // 6. Pause & Fast-Travel Map Overlay
    AnimatedVisibility(
      visible = hud.isPlaying && !hud.isPlayerEliminated && hud.isPaused && !hud.isGunShopOpen && !hud.isBagOpen,
      enter = fadeIn(),
      exit = fadeOut(),
    ) {
      PauseMapModal(
        hud = hud,
        houses = sim.world.houses,
        glbBuildings = sim.world.glbBuildings,
        onResume = {
          sim.isPaused = false
          onHudForceRefresh()
        },
        onTeleportHouse = { idx ->
          sim.teleportToHouse(idx)
          sim.isPaused = false
          onHudForceRefresh()
        },
        onTeleportGunShop = {
          sim.teleportToGunShop()
          sim.isPaused = false
          onHudForceRefresh()
        },
        onTeleportPier = {
          sim.teleportToBoatPier()
          sim.isPaused = false
          onHudForceRefresh()
        },
        onTeleportLowPolyCity = {
          sim.teleportToLowPolyCity()
          sim.isPaused = false
          onHudForceRefresh()
        },
        onTeleportFifteenBuildings = {
          sim.teleportToFifteenBuildingTown()
          sim.isPaused = false
          onHudForceRefresh()
        },
        onSummonCar = {
          sim.summonNearestCar()
          sim.isPaused = false
          onHudForceRefresh()
        },
        onSpawnBugatti = {
          sim.spawnBugattiDivoNearPlayer()
          sim.isPaused = false
          onHudForceRefresh()
        },
        onSpawnNissan = {
          sim.spawnNissanGtrNearPlayer()
          sim.isPaused = false
          onHudForceRefresh()
        },
        onResetWorld = {
          sim.resetToSpawn()
          sim.isPaused = false
          onHudForceRefresh()
        },
        onSelectTime = { preset ->
          sim.timePreset = preset
          onHudForceRefresh()
        },
        onSelectWeather = { mode ->
          sim.setWeatherMode(mode)
          onHudForceRefresh()
        },
        onToggleAutoWeather = {
          sim.toggleAutoWeather()
          onHudForceRefresh()
        },
        onTeleportMarket = {
          sim.teleportToMarket()
          sim.isPaused = false
          onHudForceRefresh()
        },
        onTeleportWaterfall = {
          sim.teleportToWaterfall()
          sim.isPaused = false
          onHudForceRefresh()
        },
        onTeleportAtoll = {
          sim.teleportToAtoll()
          sim.isPaused = false
          onHudForceRefresh()
        },
        onTeleportPoliceStation = {
          sim.teleportToPoliceStation()
          sim.isPaused = false
          onHudForceRefresh()
        },
        onCycleCamera = {
          val modes = CameraDistanceMode.entries
          sim.cameraMode = modes[(hud.cameraMode.ordinal + 1) % modes.size]
          onHudForceRefresh()
        },
        onAirplaneDrop = {
          haptics.performHapticFeedback(HapticFeedbackType.LongPress)
          sim.startAirplaneDrop()
          onHudForceRefresh()
        },
        onReturnToLobby = {
          sim.returnToLobby()
          onHudForceRefresh()
          onSyncLobbyState()
        },
        onToggleSkillKelly = {
          haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          sim.toggleSkillKelly()
          onHudForceRefresh()
        },
        onToggleSkillAlok = {
          haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          sim.toggleSkillAlok()
          onHudForceRefresh()
        },
        onToggleSkillJoseph = {
          haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          sim.toggleSkillJoseph()
          onHudForceRefresh()
        },
        onShrinkSafeZone = {
          haptics.performHapticFeedback(HapticFeedbackType.LongPress)
          sim.shrinkSafeZone()
          onHudForceRefresh()
        },
        onResetRunProgress = {
          haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          sim.resetRunProgress()
          onHudForceRefresh()
        },
        onTapTacticalMapAutoSprint = { wx, wz ->
          haptics.performHapticFeedback(HapticFeedbackType.LongPress)
          sim.setMapAutoSprintDestination(wx, wz)
          onHudForceRefresh()
        },
      )
    }

    // 7. Multilingual AI Voice & Chat Assistant Overlay
    AnimatedVisibility(
      visible = aiState.isOpen,
      enter = fadeIn(),
      exit = fadeOut(),
    ) {
      AiAssistantModal(
        state = aiState,
        onVoiceRecordToggle = handleAiVoiceToggle,
        onCancelRecording = { aiAssistant.cancelVoiceRecording() },
        onDraftChange = { aiAssistant.updateDraftText(it) },
        onSendText = { aiAssistant.sendTextQuestion() },
        onQuickPrompt = { prompt -> aiAssistant.sendTextQuestion(prompt) },
        onToggleTts = { aiAssistant.toggleTtsEnabled() },
        onClearChat = { aiAssistant.clearConversation() },
        onClose = { aiAssistant.closePanel() },
      )
    }

    // 8. Free Fire Settings Screen (opens first when Settings icon is tapped)
    AnimatedVisibility(
      visible = isSettingsOpen,
      enter = fadeIn(),
      exit = fadeOut(),
    ) {
      FreeFireSettingsOverlay(
        settingsData = settingsData,
        hud = hud,
        voiceState = voiceState,
        accountDisplayName = accountDisplayName,
        permanentPlayerCode = permanentPlayerCode,
        onUpdateSettings = { updated ->
          val next =
            if (updated.autoUploadSetting) {
              val ts = FreeFireSettingsStore.uploadSettingsBackup(hudPrefs, updated)
              updated.copy(lastSettingsSyncMs = ts)
            } else {
              updated
            }
          settingsData = next
          FreeFireSettingsStore.save(hudPrefs, next)
        },
        onSelectHudSlot = { slot ->
          val nextData = settingsData.copy(selectedHudSlot = slot)
          settingsData = nextData
          FreeFireSettingsStore.save(hudPrefs, nextData)
          val slotCfg = HudLayoutStore.loadSlot(hudPrefs, slot)
          HudLayoutStore.saveSelectedSlot(hudPrefs, slot)
          HudLayoutStore.save(hudPrefs, slotCfg)
          hudConfig = slotCfg
          onHudForceRefresh()
        },
        onOpenCustomHud = {
          isSettingsOpen = false
          isHudCustomizeOpen = true
        },
        onSelectCameraMode = { mode ->
          sim.cameraMode = mode
          onHudForceRefresh()
        },
        onSelectTimePreset = { preset ->
          sim.timePreset = preset
          onHudForceRefresh()
        },
        onSelectWeatherMode = { mode ->
          sim.livingWorld.weatherMode = mode
          onHudForceRefresh()
        },
        onToggleAudioMute = onToggleMute,
        onToggleMicMute = handleMicToggle,
        onToggleSpeakerMute = handleSpeakerToggle,
        onResetAllSettings = {
          val defaults = FreeFireSettingsData()
          settingsData = defaults
          FreeFireSettingsStore.save(hudPrefs, defaults)
          HudLayoutStore.saveSelectedSlot(hudPrefs, 4)
          hudConfig = HudLayoutConfig.DEFAULT
          HudLayoutStore.save(hudPrefs, HudLayoutConfig.DEFAULT)
          onHudForceRefresh()
        },
        onPlaySoundPreview = onPlaySoundPreview,
        onSendQuickMessage = { msg ->
          sim.sendQuickMessage(msg)
          onHudForceRefresh()
        },
        loginHistoryEntries =
          FreeFireSettingsStore.loadLoginHistory(
            hudPrefs,
            accountDisplayName.ifBlank { "NS☞RAFTAR√②" },
          ),
        onUploadSettingsSync = {
          val ts = FreeFireSettingsStore.uploadSettingsBackup(hudPrefs, settingsData)
          val synced = settingsData.copy(lastSettingsSyncMs = ts)
          settingsData = synced
          FreeFireSettingsStore.save(hudPrefs, synced)
          "Settings Sync: Uploaded successfully"
        },
        onDownloadSettingsSync = {
          val restored = FreeFireSettingsStore.downloadSettingsBackup(hudPrefs, settingsData)
          if (restored != null) {
            restored to "Settings Sync: Downloaded & applied"
          } else {
            null to "No uploaded settings backup found"
          }
        },
        onClearBrowserCache = {
          val freedBytes = clearDirectoryContents(context.cacheDir) + clearDirectoryContents(context.codeCacheDir)
          val freedKb = (freedBytes / 1024L).coerceAtLeast(1L)
          "Browser cache cleared (${freedKb} KB freed)"
        },
        onReportNetworkIssues = {
          val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
          val caps = cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) }
          val transport =
            when {
              caps == null -> "Offline"
              caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
              caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile Data"
              else -> "Active Network"
            }
          val optLabel = if (settingsData.networkOptimization) "OPT ON" else "Standard"
          "Network report sent ($transport · Voice: ${voiceState.status.name} · $optLabel)"
        },
        onDeleteLocalAccount = {
          hudPrefs.edit().clear().apply()
          val defaults = FreeFireSettingsData()
          settingsData = defaults
          FreeFireSettingsStore.save(hudPrefs, defaults)
          HudLayoutStore.saveSelectedSlot(hudPrefs, 4)
          hudConfig = HudLayoutConfig.DEFAULT
          HudLayoutStore.save(hudPrefs, HudLayoutConfig.DEFAULT)
          if (hud.isPlaying) {
            sim.returnToLobby()
          }
          onHudForceRefresh()
          isSettingsOpen = false
        },
        onClose = { isSettingsOpen = false },
      )
    }

    // 9. Free Fire-Style Custom HUD Icon Size & Position Editor
    AnimatedVisibility(
      visible = isHudCustomizeOpen,
      enter = fadeIn(),
      exit = fadeOut(),
    ) {
      HudCustomizeOverlay(
        initialConfig = hudConfig,
        selectedSlot = settingsData.selectedHudSlot,
        throwableSlotMode = settingsData.throwableSlotMode,
        onSelectSlot = { slot -> HudLayoutStore.loadSlot(hudPrefs, slot) },
        onCloudUpload = { slot, cfg ->
          val nextData = settingsData.copy(selectedHudSlot = slot)
          settingsData = nextData
          FreeFireSettingsStore.save(hudPrefs, nextData)
          hudConfig = cfg
          HudLayoutStore.saveSlot(hudPrefs, slot, cfg)
          HudLayoutStore.uploadSlotBackup(hudPrefs, slot, cfg)
          sim.showBanner("HUD $slot SAVED & UPLOADED")
          onHudForceRefresh()
        },
        onSave = { slot, updated ->
          val nextData = settingsData.copy(selectedHudSlot = slot)
          settingsData = nextData
          FreeFireSettingsStore.save(hudPrefs, nextData)
          hudConfig = updated
          HudLayoutStore.saveSlot(hudPrefs, slot, updated)
          isHudCustomizeOpen = false
          sim.showBanner("HUD $slot SAVED PERMANENTLY")
          onHudForceRefresh()
        },
        onCancel = {
          isHudCustomizeOpen = false
          isSettingsOpen = true
        },
      )
    }

    // 10. Free Fire Profile Screen (opens when tapping profile icon in lobby, shows live 3D character)
    AnimatedVisibility(
      visible = isProfileOpen && !hud.isPlaying && !hud.isGunShopOpen && !hud.isStyleShopOpen && !isSettingsOpen && !isHudCustomizeOpen,
      enter = fadeIn(),
      exit = fadeOut(),
    ) {
      FreeFireProfileOverlay(
        hud = hud,
        accountDisplayName = accountDisplayName,
        permanentPlayerCode = permanentPlayerCode,
        onRotateHero = { deltaX -> sim.input.addOrbitDelta(deltaX, 0f) },
        onToggleSitPose = {
          sim.toggleLobbySitPose()
          onHudForceRefresh()
        },
        onOpenGunShop = {
          isProfileOpen = false
          sim.openGunShop()
          onHudForceRefresh()
        },
        onOpenStyleShop = {
          isProfileOpen = false
          sim.openStyleShop()
          onHudForceRefresh()
        },
        onOpenSettings = {
          isProfileOpen = false
          isSettingsOpen = true
        },
        onClose = { isProfileOpen = false },
        outOfMatchVibration = settingsData.outOfMatchVibration,
        allowOthersToViewRole = settingsData.allowOthersToViewRole,
      )
    }

    // Original NS Arena startup sequence (plays once per app launch before the lobby)
    if (showStartupSequence && !hud.isPlaying) {
      StartupSequenceOverlay(
        renderer = renderer,
        isAudioMuted = hud.isMuted,
        onSequenceComplete = onStartupSequenceComplete,
      )
    }
  }
}

private fun clearDirectoryContents(dir: File?): Long {
  if (dir == null || !dir.exists()) return 0L
  var freed = 0L
  dir.listFiles()?.forEach { child ->
    freed +=
      if (child.isDirectory) {
        val sub = clearDirectoryContents(child)
        child.delete()
        sub
      } else {
        val len = child.length()
        if (child.delete()) len else 0L
      }
  }
  return freed
}

@Composable
private fun FreeFireMiniItemBox(
  label: String,
  scale: Float,
  testTagName: String = "",
  onClick: () -> Unit,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.width((35f * scale).dp)
        .height((24f * scale).dp)
        .clip(RoundedCornerShape(2.dp))
        .background(Color(0x99141820))
        .border(0.7.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(2.dp))
        .clickable(onClick = onClick)
        .then(if (testTagName.isNotEmpty()) Modifier.testTag(testTagName) else Modifier),
  ) {
    Text(
      text = label,
      fontSize = (6.8f * scale).coerceIn(5.5f, 10f).sp,
      fontWeight = FontWeight.Bold,
      color = Color.White,
      maxLines = 1,
    )
  }
}

@Composable
private fun TacticalScopeOverlay(
  weapon: WeaponType,
  showReloadRing: Boolean = false,
  reloadProgress: Float = 0f,
  magazineAmmo: Int = 0,
  magazineMax: Int = 0,
  crosshairOnTarget: Boolean = false,
  crosshairOnHead: Boolean = false,
) {
  Box(modifier = Modifier.fillMaxSize().testTag("scope_reticle_overlay")) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val cx = size.width * 0.5f
      val cy = size.height * 0.5f
      val ringRadius = (size.minDimension * 0.36f).coerceAtLeast(80f)
      val isSniper = weapon.isMarksman

      // Subtle optical lens vignette outside central scope ring
      drawRect(
        brush =
          Brush.radialGradient(
            0.0f to Color.Transparent,
            0.52f to Color.Transparent,
            0.68f to Color(0xAA04060C),
            1.0f to Color(0xCC020308),
            center = Offset(cx, cy),
            radius = ringRadius * 1.45f,
          )
      )

      // Outer tactical reticle ring
      drawCircle(
        color = if (crosshairOnHead) Color(0xFFFF3B30).copy(alpha = 0.88f) else ElectricCyan.copy(alpha = 0.72f),
        radius = ringRadius,
        center = Offset(cx, cy),
        style = Stroke(width = 2.2.dp.toPx()),
      )

      // Crisp horizontal & vertical crosshair hairs with central clear gap
      val gap = 14.dp.toPx()
      val hairColor = if (crosshairOnTarget) Color(0xFFFF5A4F).copy(alpha = 0.90f) else Color.White.copy(alpha = 0.82f)
      val hairStroke = if (isSniper) 1.4.dp.toPx() else 1.8.dp.toPx()
      drawLine(hairColor, Offset(cx - ringRadius, cy), Offset(cx - gap, cy), strokeWidth = hairStroke)
      drawLine(hairColor, Offset(cx + gap, cy), Offset(cx + ringRadius, cy), strokeWidth = hairStroke)
      drawLine(hairColor, Offset(cx, cy - ringRadius), Offset(cx, cy - gap), strokeWidth = hairStroke)
      drawLine(hairColor, Offset(cx, cy + gap), Offset(cx, cy + ringRadius), strokeWidth = hairStroke)

      // Stadia range ticks for sniper long-range aiming
      if (isSniper) {
        val step = ringRadius * 0.24f
        for (i in 1..3) {
          val offset = step * i
          val tick = if (i == 1) 7.dp.toPx() else 5.dp.toPx()
          drawLine(hairColor, Offset(cx - tick, cy + offset), Offset(cx + tick, cy + offset), strokeWidth = 1.2.dp.toPx())
          drawLine(hairColor, Offset(cx + offset, cy - tick), Offset(cx + offset, cy + tick), strokeWidth = 1.2.dp.toPx())
          drawLine(hairColor, Offset(cx - offset, cy - tick), Offset(cx - offset, cy + tick), strokeWidth = 1.2.dp.toPx())
        }
      }

      if (showReloadRing) {
        val r = 24.dp.toPx()
        drawCircle(
          color = Color.White.copy(alpha = 0.28f),
          radius = r,
          center = Offset(cx, cy),
          style = Stroke(width = 3.dp.toPx()),
        )
        drawArc(
          color = GoldenHour,
          startAngle = -90f,
          sweepAngle = (reloadProgress.coerceIn(0f, 1f) * 360f),
          useCenter = false,
          topLeft = Offset(cx - r, cy - r),
          size = Size(r * 2f, r * 2f),
          style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round),
        )
      } else {
        // Precision red/gold center aim dot (highlights bright red on enemy head/body)
        val dotRadius = if (crosshairOnHead) 5.2.dp.toPx() else 4.2.dp.toPx()
        drawCircle(color = if (crosshairOnTarget) Color(0xFFFF2E2E) else SunsetCoral, radius = dotRadius, center = Offset(cx, cy))
        drawCircle(color = if (crosshairOnHead) Color.White else GoldenHour, radius = 2.0.dp.toPx(), center = Offset(cx, cy))
      }
    }

    Text(
      text =
        if (showReloadRing) "RELOADING · $magazineAmmo/$magazineMax"
        else if (weapon.isMarksman) "4X MARKSMAN OPTIC · DRAG TO AIM"
        else "ADS SCOPE · DRAG TO AIM",
      style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
      color = if (showReloadRing) GoldenHour else ElectricCyan,
      modifier =
        Modifier.align(Alignment.Center)
          .padding(top = 128.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(ViceSurface.copy(alpha = 0.72f))
          .padding(horizontal = 8.dp, vertical = 3.dp),
    )
  }
}


@Composable
private fun CombatHitmarkerAndDamageOverlay(
  hitmarkerStyle: String,
  damageIndicator: String,
  hitmarkerTimerSec: Float,
  lastHitDamage: Int,
  lastHitZone: HitZone,
  lastHitArmorAbsorbed: Boolean,
  showCenterFallbackDamage: Boolean = true,
) {
  val alpha = (hitmarkerTimerSec / 0.72f).coerceIn(0f, 1f)
  val elapsedFrac = (1f - alpha).coerceIn(0f, 1f)
  val isHead = lastHitZone == HitZone.HEAD
  val hitScale =
    if (elapsedFrac < 0.18f) {
      val t = elapsedFrac / 0.18f
      (if (isHead) 1.42f else 1.26f) - t * (if (isHead) 0.42f else 0.26f)
    } else {
      1f
    }
  val baseHitColor =
    when {
      isHead -> Color(0xFFFF1F1F)
      lastHitArmorAbsorbed -> ElectricCyan
      else -> Color.White
    }
  Box(modifier = Modifier.fillMaxSize()) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val cx = size.width * 0.5f
      val cy = size.height * 0.5f
      val hitCol = baseHitColor.copy(alpha = alpha)
      val outlineCol = Color.Black.copy(alpha = alpha * 0.78f)
      if (hitmarkerStyle == "New") {
        val r = 18.dp.toPx() * hitScale
        val strokeW = (if (isHead) 3.8.dp else 3.0.dp).toPx()
        drawArc(outlineCol, -36f, 72f, false, Offset(cx - r, cy - r), Size(r * 2f, r * 2f), style = Stroke(strokeW + 2.dp.toPx(), cap = StrokeCap.Round))
        drawArc(outlineCol, 144f, 72f, false, Offset(cx - r, cy - r), Size(r * 2f, r * 2f), style = Stroke(strokeW + 2.dp.toPx(), cap = StrokeCap.Round))
        drawArc(hitCol, -36f, 72f, false, Offset(cx - r, cy - r), Size(r * 2f, r * 2f), style = Stroke(strokeW, cap = StrokeCap.Round))
        drawArc(hitCol, 144f, 72f, false, Offset(cx - r, cy - r), Size(r * 2f, r * 2f), style = Stroke(strokeW, cap = StrokeCap.Round))
        if (isHead) {
          val outer = 24.dp.toPx() * hitScale
          val inner = 15.dp.toPx() * hitScale
          drawLine(outlineCol, Offset(cx - outer, cy - outer), Offset(cx - inner, cy - inner), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
          drawLine(outlineCol, Offset(cx + outer, cy - outer), Offset(cx + inner, cy - inner), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
          drawLine(outlineCol, Offset(cx - outer, cy + outer), Offset(cx - inner, cy + inner), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
          drawLine(outlineCol, Offset(cx + outer, cy + outer), Offset(cx + inner, cy + inner), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
          drawLine(hitCol, Offset(cx - outer, cy - outer), Offset(cx - inner, cy - inner), strokeWidth = 2.4.dp.toPx(), cap = StrokeCap.Round)
          drawLine(hitCol, Offset(cx + outer, cy - outer), Offset(cx + inner, cy - inner), strokeWidth = 2.4.dp.toPx(), cap = StrokeCap.Round)
          drawLine(hitCol, Offset(cx - outer, cy + outer), Offset(cx - inner, cy + inner), strokeWidth = 2.4.dp.toPx(), cap = StrokeCap.Round)
          drawLine(hitCol, Offset(cx + outer, cy + outer), Offset(cx + inner, cy + inner), strokeWidth = 2.4.dp.toPx(), cap = StrokeCap.Round)
        }
      } else {
        val outer = (if (isHead) 16.dp else 13.5.dp).toPx() * hitScale
        val inner = 5.5.dp.toPx() * hitScale
        val strokeW = (if (isHead) 3.0.dp else 2.4.dp).toPx()
        drawLine(outlineCol, Offset(cx - outer, cy - outer), Offset(cx - inner, cy - inner), strokeWidth = strokeW + 2.dp.toPx(), cap = StrokeCap.Round)
        drawLine(outlineCol, Offset(cx + outer, cy - outer), Offset(cx + inner, cy - inner), strokeWidth = strokeW + 2.dp.toPx(), cap = StrokeCap.Round)
        drawLine(outlineCol, Offset(cx - outer, cy + outer), Offset(cx - inner, cy + inner), strokeWidth = strokeW + 2.dp.toPx(), cap = StrokeCap.Round)
        drawLine(outlineCol, Offset(cx + outer, cy + outer), Offset(cx + inner, cy + inner), strokeWidth = strokeW + 2.dp.toPx(), cap = StrokeCap.Round)
        drawLine(hitCol, Offset(cx - outer, cy - outer), Offset(cx - inner, cy - inner), strokeWidth = strokeW, cap = StrokeCap.Round)
        drawLine(hitCol, Offset(cx + outer, cy - outer), Offset(cx + inner, cy - inner), strokeWidth = strokeW, cap = StrokeCap.Round)
        drawLine(hitCol, Offset(cx - outer, cy + outer), Offset(cx - inner, cy + inner), strokeWidth = strokeW, cap = StrokeCap.Round)
        drawLine(hitCol, Offset(cx + outer, cy + outer), Offset(cx + inner, cy + inner), strokeWidth = strokeW, cap = StrokeCap.Round)
      }
    }

    if (showCenterFallbackDamage && lastHitDamage > 0) {
      val dmgText =
        when {
          isHead -> "HEAD $lastHitDamage"
          lastHitArmorAbsorbed -> "ARMOR $lastHitDamage"
          else -> "$lastHitDamage"
        }
      val dmgCol = baseHitColor
      if (damageIndicator == "New") {
        Box(
          modifier =
            Modifier.align(Alignment.Center)
              .padding(bottom = 52.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(Color(0xD812151E))
              .border(1.dp, dmgCol.copy(alpha = alpha), RoundedCornerShape(6.dp))
              .padding(horizontal = 8.dp, vertical = 2.dp)
              .testTag("damage_indicator_popup"),
        ) {
          Text(
            text = dmgText,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.ExtraBold),
            color = dmgCol.copy(alpha = alpha),
          )
        }
      } else {
        Text(
          text = "$lastHitDamage",
          style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold),
          color = dmgCol.copy(alpha = alpha),
          modifier =
            Modifier.align(Alignment.Center)
              .padding(bottom = 52.dp)
              .testTag("damage_indicator_popup"),
        )
      }
    }
  }
}

@Composable
private fun CenterCrosshairAndReloadOverlay(
  weapon: WeaponType,
  crosshairType: String,
  showReloadRing: Boolean,
  reloadProgress: Float,
  magazineAmmo: Int,
  magazineMax: Int,
  hitmarkerStyle: String,
  damageIndicator: String,
  hitmarkerTimerSec: Float,
  lastHitDamage: Int,
  lastHitZone: HitZone,
  lastHitArmorAbsorbed: Boolean,
  crosshairOnTarget: Boolean = false,
  crosshairOnHead: Boolean = false,
  showCenterFallbackDamage: Boolean = true,
) {
  Box(modifier = Modifier.fillMaxSize().testTag("center_crosshair_overlay")) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val cx = size.width * 0.5f
      val cy = size.height * 0.5f
      val hair = if (crosshairOnTarget) Color(0xFFFF4D43).copy(alpha = 0.92f) else Color.White.copy(alpha = 0.80f)
      val dotColor =
        when {
          crosshairOnHead -> Color(0xFFFF2424)
          crosshairOnTarget -> Color(0xFFFF5238)
          else -> Color.White.copy(alpha = 0.92f)
        }
      val dotRadius = if (crosshairOnHead) 2.8.dp.toPx() else if (crosshairOnTarget) 2.3.dp.toPx() else 1.8.dp.toPx()

      if (crosshairType == "New") {
        when {
          weapon == WeaponType.CLASSIC_GUN -> {
            val gap = 4.dp.toPx()
            val arm = 9.dp.toPx()
            drawCircle(color = if (crosshairOnTarget) dotColor else GoldenHour, radius = dotRadius, center = Offset(cx, cy))
            drawLine(hair, Offset(cx - arm, cy), Offset(cx - gap, cy), strokeWidth = 1.4.dp.toPx())
            drawLine(hair, Offset(cx + gap, cy), Offset(cx + arm, cy), strokeWidth = 1.4.dp.toPx())
            drawLine(hair, Offset(cx, cy - arm), Offset(cx, cy - gap), strokeWidth = 1.4.dp.toPx())
            drawLine(hair, Offset(cx, cy + gap), Offset(cx, cy + arm), strokeWidth = 1.4.dp.toPx())
          }
          weapon.isHeavyMg -> {
            val r = 16.dp.toPx()
            drawCircle(
              color = if (crosshairOnTarget) Color(0xFFFF3B30).copy(alpha = 0.90f) else Color(0xFFFF8833).copy(alpha = 0.85f),
              radius = r,
              center = Offset(cx, cy),
              style = Stroke(width = 1.8.dp.toPx()),
            )
            drawCircle(color = dotColor, radius = dotRadius.coerceAtLeast(2.0.dp.toPx()), center = Offset(cx, cy))
          }
          weapon.isMarksman -> {
            val r = 19.dp.toPx()
            val cyanCol = if (crosshairOnTarget) Color(0xFFFF3B30).copy(alpha = 0.90f) else ElectricCyan.copy(alpha = 0.85f)
            drawArc(cyanCol, -35f, 70f, false, Offset(cx - r, cy - r), Size(r * 2f, r * 2f), style = Stroke(2.dp.toPx()))
            drawArc(cyanCol, 145f, 70f, false, Offset(cx - r, cy - r), Size(r * 2f, r * 2f), style = Stroke(2.dp.toPx()))
            drawLine(GoldenHour, Offset(cx - 10.dp.toPx(), cy), Offset(cx - 4.dp.toPx(), cy), strokeWidth = 1.6.dp.toPx())
            drawLine(GoldenHour, Offset(cx + 4.dp.toPx(), cy), Offset(cx + 10.dp.toPx(), cy), strokeWidth = 1.6.dp.toPx())
            drawCircle(color = dotColor, radius = dotRadius, center = Offset(cx, cy))
          }
          else -> {
            // SMG & Assault Rifle curved orange-white tactical brackets
            val r = 13.dp.toPx()
            val arcCol = if (crosshairOnTarget) Color(0xFFFF3B30).copy(alpha = 0.92f) else Color(0xFFFFB240).copy(alpha = 0.85f)
            drawArc(arcCol, -42f, 84f, false, Offset(cx - r, cy - r), Size(r * 2f, r * 2f), style = Stroke(1.8.dp.toPx()))
            drawArc(arcCol, 138f, 84f, false, Offset(cx - r, cy - r), Size(r * 2f, r * 2f), style = Stroke(1.8.dp.toPx()))
            drawCircle(color = dotColor, radius = dotRadius, center = Offset(cx, cy))
          }
        }
      } else {
        // Classic uniform 4-arm crosshair
        val gap = 6.dp.toPx()
        val arm = 12.dp.toPx()
        drawLine(hair, Offset(cx - arm, cy), Offset(cx - gap, cy), strokeWidth = 1.6.dp.toPx())
        drawLine(hair, Offset(cx + gap, cy), Offset(cx + arm, cy), strokeWidth = 1.6.dp.toPx())
        drawLine(hair, Offset(cx, cy - arm), Offset(cx, cy - gap), strokeWidth = 1.6.dp.toPx())
        drawLine(hair, Offset(cx, cy + gap), Offset(cx, cy + arm), strokeWidth = 1.6.dp.toPx())
        drawCircle(color = dotColor, radius = dotRadius, center = Offset(cx, cy))
      }

      if (showReloadRing) {
        val r = 20.dp.toPx()
        drawCircle(
          color = Color.Black.copy(alpha = 0.45f),
          radius = r,
          center = Offset(cx, cy),
          style = Stroke(width = 3.dp.toPx()),
        )
        drawArc(
          color = GoldenHour,
          startAngle = -90f,
          sweepAngle = (reloadProgress.coerceIn(0f, 1f) * 360f),
          useCenter = false,
          topLeft = Offset(cx - r, cy - r),
          size = Size(r * 2f, r * 2f),
          style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
        )
      }
    }

    if (hitmarkerTimerSec > 0f) {
      CombatHitmarkerAndDamageOverlay(
        hitmarkerStyle = hitmarkerStyle,
        damageIndicator = damageIndicator,
        hitmarkerTimerSec = hitmarkerTimerSec,
        lastHitDamage = lastHitDamage,
        lastHitZone = lastHitZone,
        lastHitArmorAbsorbed = lastHitArmorAbsorbed,
        showCenterFallbackDamage = showCenterFallbackDamage,
      )
    }

    if (showReloadRing && magazineMax > 0) {
      Text(
        text = "$magazineAmmo/$magazineMax",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
        color = GoldenHour,
        modifier =
          Modifier.align(Alignment.Center)
            .padding(top = 54.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(ViceSurface.copy(alpha = 0.75f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
      )
    }
  }
}

@Composable
private fun SkillCooldownHudStrip(
  hud: HudSnapshot,
  onActivateAlok: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(5.dp),
    verticalAlignment = Alignment.CenterVertically,
    modifier = modifier.testTag("skill_cooldown_strip"),
  ) {
    val alokLabel =
      when {
        hud.skillAlokActiveSec > 0.05f -> "ALOK ${hud.skillAlokActiveSec.toInt() + 1}s"
        hud.skillAlokCooldownSec > 0.05f -> "ALOK ${hud.skillAlokCooldownSec.toInt() + 1}s"
        else -> "ALOK READY"
      }
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(3.dp),
      modifier =
        Modifier.clip(RoundedCornerShape(8.dp))
          .background(ViceSurface.copy(alpha = 0.82f))
          .border(
            1.dp,
            if (hud.skillAlokActiveSec > 0f) PalmMint else if (hud.skillAlokCooldownSec <= 0f) GoldenHour else Color.White.copy(alpha = 0.35f),
            RoundedCornerShape(8.dp),
          )
          .clickable(onClick = onActivateAlok)
          .padding(horizontal = 7.dp, vertical = 3.dp)
          .testTag("skill_alok_hud_badge"),
    ) {
      Icon(
        imageVector = Icons.Filled.Bolt,
        contentDescription = "DJ Alok Skill",
        tint = if (hud.skillAlokActiveSec > 0f) PalmMint else GoldenHour,
        modifier = Modifier.size(11.dp),
      )
      Text(
        text = alokLabel,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
        color = TextPrimary,
      )
    }
    if (hud.skillKellyEnabled || hud.skillJosephEnabled) {
      val statusTxt = buildString {
        if (hud.skillKellyEnabled) append("KELLY ON")
        if (hud.skillKellyEnabled && hud.skillJosephEnabled) append(" · ")
        if (hud.skillJosephEnabled) {
          if (hud.skillJosephCooldownSec > 0.05f) append("JOSEPH ${hud.skillJosephCooldownSec.toInt() + 1}s")
          else append("JOSEPH RDY")
        }
      }
      Box(
        modifier =
          Modifier.clip(RoundedCornerShape(8.dp))
            .background(ViceSurface.copy(alpha = 0.78f))
            .border(0.8.dp, ElectricCyan.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp),
      ) {
        Text(
          text = statusTxt,
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
          color = ElectricCyan,
        )
      }
    }
  }
}

@Composable
private fun EliminatedOverlay(
  hud: HudSnapshot,
  onShowKiller: () -> Unit,
  onBackToLobby: () -> Unit,
) {
  BoxWithConstraints(
    modifier =
      Modifier.fillMaxSize()
        .background(
          Brush.radialGradient(
            0.0f to SunsetCoral.copy(alpha = 0.14f),
            1.0f to ViceVoid.copy(alpha = 0.72f),
          )
        )
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(horizontal = 10.dp, vertical = 8.dp)
        .testTag("eliminated_overlay")
  ) {
    val compactMobile = maxHeight <= 500.dp || maxWidth <= 950.dp
    // Center Elimination Card + Coin Reward + Back to Lobby
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(if (compactMobile) 6.dp else 10.dp),
      modifier =
        Modifier.align(Alignment.Center)
          .clip(RoundedCornerShape(if (compactMobile) 16.dp else 22.dp))
          .background(ViceSurfaceSolid.copy(alpha = 0.94f))
          .border(1.3.dp, SunsetCoral.copy(alpha = 0.75f), RoundedCornerShape(if (compactMobile) 16.dp else 22.dp))
          .padding(horizontal = if (compactMobile) 16.dp else 24.dp, vertical = if (compactMobile) 12.dp else 18.dp),
    ) {
      Text(
        text = "YOU WERE ELIMINATED",
        style =
          (if (compactMobile) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall)
            .copy(fontWeight = FontWeight.ExtraBold),
        color = SunsetCoral,
      )
      Text(
        text = "KILLED BY ${(hud.eliminatedByName ?: "RIVAL").uppercase()} · ${hud.eliminatedByWeapon.displayName}",
        style =
          (if (compactMobile) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge)
            .copy(fontWeight = FontWeight.Bold),
        color = TextPrimary,
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier =
          Modifier.clip(RoundedCornerShape(if (compactMobile) 9.dp else 12.dp))
            .background(GoldenHour.copy(alpha = 0.16f))
            .border(1.dp, GoldenHour.copy(alpha = 0.65f), RoundedCornerShape(if (compactMobile) 9.dp else 12.dp))
            .padding(horizontal = if (compactMobile) 10.dp else 14.dp, vertical = if (compactMobile) 5.dp else 8.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.MonetizationOn,
          contentDescription = "Coins Added to ID",
          tint = GoldenHour,
          modifier = Modifier.size(if (compactMobile) 16.dp else 20.dp),
        )
        Text(
          text = "+${hud.lastMatchCoinsEarned} COINS ADDED TO ID · TOTAL $${hud.playerCash}",
          style = MaterialTheme.typography.labelSmall.copy(fontSize = if (compactMobile) 9.5.sp else 11.sp, fontWeight = FontWeight.ExtraBold),
          color = GoldenHour,
          modifier = Modifier.testTag("eliminated_coins_reward"),
        )
      }

      Button(
        onClick = onBackToLobby,
        colors = ButtonDefaults.buttonColors(containerColor = NeonPink, contentColor = ViceVoid),
        shape = RoundedCornerShape(10.dp),
        contentPadding =
          if (compactMobile) PaddingValues(horizontal = 12.dp, vertical = 4.dp)
          else ButtonDefaults.ContentPadding,
        modifier =
          Modifier.height(if (compactMobile) 34.dp else 48.dp)
            .testTag("eliminated_back_lobby_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = null,
          modifier = Modifier.size(if (compactMobile) 14.dp else 18.dp),
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
          text = "BACK TO LOBBY",
          fontWeight = FontWeight.ExtraBold,
          style = MaterialTheme.typography.labelSmall.copy(fontSize = if (compactMobile) 10.sp else 12.sp),
        )
      }
    }

    // Right-side "SHOW" option button to watch the killer live (read-only spectate)
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(2.dp),
      modifier =
        Modifier.align(Alignment.CenterEnd)
          .clip(RoundedCornerShape(if (compactMobile) 14.dp else 18.dp))
          .background(
            Brush.verticalGradient(
              listOf(ElectricCyan.copy(alpha = 0.92f), PalmMint.copy(alpha = 0.88f))
            )
          )
          .border(1.5.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(if (compactMobile) 14.dp else 18.dp))
          .clickable(onClick = onShowKiller)
          .padding(horizontal = if (compactMobile) 12.dp else 18.dp, vertical = if (compactMobile) 9.dp else 14.dp)
          .testTag("spectate_killer_button"),
    ) {
      Icon(
        imageVector = Icons.Filled.Visibility,
        contentDescription = "Show Killer",
        tint = ViceVoid,
        modifier = Modifier.size(if (compactMobile) 20.dp else 26.dp),
      )
      Text(
        text = "SHOW",
        style =
          (if (compactMobile) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium)
            .copy(fontWeight = FontWeight.ExtraBold),
        color = ViceVoid,
      )
      Text(
        text = "WATCH KILLER",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = if (compactMobile) 8.sp else 9.sp, fontWeight = FontWeight.Bold),
        color = ViceVoid.copy(alpha = 0.86f),
      )
    }
  }
}

@Composable
private fun SpectatorHudOverlay(
  hud: HudSnapshot,
  onBackToLobby: () -> Unit,
) {
  BoxWithConstraints(
    modifier =
      Modifier.fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(horizontal = 10.dp, vertical = 6.dp)
        .testTag("spectator_hud_overlay")
  ) {
    val compactMobile = maxHeight <= 500.dp || maxWidth <= 950.dp
    // Top-Center Read-Only Killer Status Pill
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(if (compactMobile) 2.dp else 4.dp),
      modifier =
        Modifier.align(Alignment.TopCenter)
          .clip(RoundedCornerShape(if (compactMobile) 12.dp else 16.dp))
          .background(ViceSurfaceSolid.copy(alpha = 0.90f))
          .border(1.2.dp, ElectricCyan.copy(alpha = 0.72f), RoundedCornerShape(if (compactMobile) 12.dp else 16.dp))
          .padding(horizontal = if (compactMobile) 11.dp else 16.dp, vertical = if (compactMobile) 5.dp else 8.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compactMobile) 6.dp else 8.dp),
      ) {
        Box(
          modifier =
            Modifier.clip(RoundedCornerShape(5.dp))
              .background(SunsetCoral)
              .padding(horizontal = 6.dp, vertical = 1.5.dp)
        ) {
          Text(
            text = "SPECTATING",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = if (compactMobile) 8.5.sp else 10.sp, fontWeight = FontWeight.ExtraBold),
            color = Color.White,
          )
        }
        Text(
          text = (hud.spectatingTargetName ?: hud.eliminatedByName ?: "KILLER").uppercase(),
          style = MaterialTheme.typography.labelMedium.copy(fontSize = if (compactMobile) 10.sp else 13.sp, fontWeight = FontWeight.ExtraBold),
          color = TextPrimary,
          modifier = Modifier.testTag("spectating_killer_name"),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Filled.Favorite,
            contentDescription = "Killer HP",
            tint = PalmMint,
            modifier = Modifier.size(if (compactMobile) 11.dp else 13.dp),
          )
          Spacer(modifier = Modifier.width(3.dp))
          Text(
            text = "${hud.spectatingTargetHp} HP",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = if (compactMobile) 9.sp else 11.sp, fontWeight = FontWeight.Bold),
            color = PalmMint,
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Filled.GpsFixed,
            contentDescription = "Killer Weapon",
            tint = GoldenHour,
            modifier = Modifier.size(if (compactMobile) 11.dp else 13.dp),
          )
          Spacer(modifier = Modifier.width(3.dp))
          Text(
            text = hud.spectatingTargetWeapon.shortTag,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = if (compactMobile) 9.sp else 11.sp, fontWeight = FontWeight.Bold),
            color = GoldenHour,
          )
        }
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.Lock,
          contentDescription = "Controls Locked",
          tint = ElectricCyan,
          modifier = Modifier.size(10.dp),
        )
        Text(
          text = "VIEW ONLY · CONTROLS LOCKED · DRAG TO ROTATE CAMERA",
          style = MaterialTheme.typography.labelSmall.copy(fontSize = if (compactMobile) 8.sp else 9.sp, fontWeight = FontWeight.SemiBold),
          color = TextSecondary,
        )
      }
    }

    // Side / Top-Right "BACK" Button to return to Lobby and start a new match
    Button(
      onClick = onBackToLobby,
      colors = ButtonDefaults.buttonColors(containerColor = GoldenHour, contentColor = ViceVoid),
      shape = RoundedCornerShape(if (compactMobile) 10.dp else 14.dp),
      contentPadding =
        if (compactMobile) PaddingValues(horizontal = 10.dp, vertical = 4.dp)
        else ButtonDefaults.ContentPadding,
      modifier =
        Modifier.align(Alignment.CenterEnd)
          .height(if (compactMobile) 34.dp else 52.dp)
          .border(1.2.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(if (compactMobile) 10.dp else 14.dp))
          .testTag("spectate_back_to_lobby_button"),
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
        contentDescription = "Back to Lobby",
        modifier = Modifier.size(if (compactMobile) 14.dp else 18.dp),
      )
      Spacer(modifier = Modifier.width(5.dp))
      Text(
        text = "BACK TO LOBBY",
        fontWeight = FontWeight.ExtraBold,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = if (compactMobile) 9.5.sp else 12.sp),
      )
    }
  }
}

@Composable
private fun WinnerOverlay(
  hud: HudSnapshot,
  onBackToLobby: () -> Unit,
  onPlayAgain: () -> Unit,
) {
  BoxWithConstraints(
    modifier =
      Modifier.fillMaxSize()
        .background(
          Brush.radialGradient(
            0.0f to GoldenHour.copy(alpha = 0.24f),
            1.0f to ViceVoid.copy(alpha = 0.78f),
          )
        )
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(horizontal = 12.dp, vertical = 10.dp)
        .testTag("winner_overlay")
  ) {
    val compactMobile = maxHeight <= 500.dp || maxWidth <= 950.dp
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(if (compactMobile) 8.dp else 12.dp),
      modifier =
        Modifier.align(Alignment.Center)
          .clip(RoundedCornerShape(if (compactMobile) 18.dp else 24.dp))
          .background(ViceSurfaceSolid.copy(alpha = 0.96f))
          .border(1.6.dp, GoldenHour.copy(alpha = 0.88f), RoundedCornerShape(if (compactMobile) 18.dp else 24.dp))
          .padding(horizontal = if (compactMobile) 20.dp else 30.dp, vertical = if (compactMobile) 14.dp else 22.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.EmojiEvents,
          contentDescription = "Winner Trophy",
          tint = GoldenHour,
          modifier = Modifier.size(if (compactMobile) 28.dp else 36.dp),
        )
        Text(
          text = "WINNER",
          style =
            (if (compactMobile) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.displaySmall)
              .copy(fontWeight = FontWeight.Black, letterSpacing = 2.sp),
          color = GoldenHour,
          modifier = Modifier.testTag("winner_title_text"),
        )
      }

      Text(
        text = "RANK #1 / ${hud.totalMatchPlayers} · LAST SURVIVOR",
        style =
          (if (compactMobile) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium)
            .copy(fontWeight = FontWeight.ExtraBold),
        color = PalmMint,
      )

      Row(
        horizontalArrangement = Arrangement.spacedBy(if (compactMobile) 10.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier.clip(RoundedCornerShape(12.dp))
            .background(ViceSurface.copy(alpha = 0.85f))
            .border(1.dp, ElectricCyan.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(horizontal = if (compactMobile) 12.dp else 18.dp, vertical = if (compactMobile) 6.dp else 10.dp),
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text(
            text = "KILLS",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
            color = TextSecondary,
          )
          Text(
            text = "${hud.npcDefeatedCount}",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = ElectricCyan,
          )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text(
            text = "DAMAGE",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
            color = TextSecondary,
          )
          Text(
            text = "${hud.playerDamageDealt}",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = TextPrimary,
          )
        }
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier =
          Modifier.clip(RoundedCornerShape(if (compactMobile) 9.dp else 12.dp))
            .background(GoldenHour.copy(alpha = 0.16f))
            .border(1.dp, GoldenHour.copy(alpha = 0.65f), RoundedCornerShape(if (compactMobile) 9.dp else 12.dp))
            .padding(horizontal = if (compactMobile) 10.dp else 14.dp, vertical = if (compactMobile) 5.dp else 8.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.MonetizationOn,
          contentDescription = "Victory Coins Added",
          tint = GoldenHour,
          modifier = Modifier.size(if (compactMobile) 16.dp else 20.dp),
        )
        Text(
          text = "+${hud.lastMatchCoinsEarned} COINS · TOTAL $${hud.playerCash}",
          style =
            MaterialTheme.typography.labelSmall.copy(
              fontSize = if (compactMobile) 10.sp else 12.sp,
              fontWeight = FontWeight.ExtraBold,
            ),
          color = GoldenHour,
          modifier = Modifier.testTag("winner_coins_reward"),
        )
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Button(
          onClick = onBackToLobby,
          colors = ButtonDefaults.buttonColors(containerColor = ViceSurface, contentColor = TextPrimary),
          shape = RoundedCornerShape(12.dp),
          modifier =
            Modifier.heightIn(min = 48.dp)
              .border(1.2.dp, TextSecondary.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
              .testTag("winner_back_lobby_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Back",
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "BACK",
            fontWeight = FontWeight.ExtraBold,
            style = MaterialTheme.typography.labelLarge,
          )
        }

        Button(
          onClick = onPlayAgain,
          colors = ButtonDefaults.buttonColors(containerColor = GoldenHour, contentColor = ViceVoid),
          shape = RoundedCornerShape(12.dp),
          modifier =
            Modifier.heightIn(min = 48.dp)
              .testTag("winner_play_again_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Refresh,
            contentDescription = "Play Again",
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "PLAY AGAIN",
            fontWeight = FontWeight.ExtraBold,
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }
    }
  }
}


