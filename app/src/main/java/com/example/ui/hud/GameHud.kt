package com.example.ui.hud

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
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
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsMma
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.font.FontWeight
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
  onUpdateSoundSettings: (Int, Int, Int, Boolean, Boolean, Boolean) -> Unit = { _, _, _, _, _, _ -> },
  onPlaySoundPreview: (CombatSfxEvent) -> Unit = {},
  onHudForceRefresh: () -> Unit,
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

  LaunchedEffect(settingsData) {
    sim.input.sensitivityMultiplier = settingsData.effectiveCameraMultiplier()
    sim.input.aimPrecisionMode = settingsData.aimPrecision
    sim.input.holdFireToScopeSniper = settingsData.holdFireToScopeSniper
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
    sim.input.gyroscopeEffectInLobby = settingsData.gyroscopeEffectInLobby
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

  // Real Android SensorManager listener for "Gyroscope Effect in Lobby"
  DisposableEffect(context, hud.isPlaying, settingsData.gyroscopeEffectInLobby, isSettingsOpen) {
    val active = !hud.isPlaying && settingsData.gyroscopeEffectInLobby && !isSettingsOpen
    if (!active) {
      sim.input.lobbyGyroYawOffset = 0f
      sim.input.lobbyGyroPitchOffset = 0f
      onDispose {}
    } else {
      val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
      val gyro = sm?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
      val accel = if (gyro == null) sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) else null
      val sensor = gyro ?: accel
      if (sm == null || sensor == null) {
        onDispose {}
      } else {
        var yawAcc = 0f
        var pitchAcc = 0f
        var lastTs = 0L
        val listener =
          object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
              if (event.sensor.type == Sensor.TYPE_GYROSCOPE) {
                if (lastTs != 0L) {
                  val dtSec = ((event.timestamp - lastTs) / 1_000_000_000f).coerceIn(0f, 0.1f)
                  yawAcc = (yawAcc * 0.96f + event.values[1] * dtSec * 0.42f).coerceIn(-0.42f, 0.42f)
                  pitchAcc = (pitchAcc * 0.96f + event.values[0] * dtSec * 0.28f).coerceIn(-0.22f, 0.22f)
                  sim.input.lobbyGyroYawOffset = yawAcc
                  sim.input.lobbyGyroPitchOffset = pitchAcc
                }
                lastTs = event.timestamp
              } else {
                val targetYaw = ((event.values[0] / 9.81f) * 0.32f).coerceIn(-0.42f, 0.42f)
                val targetPitch = (((event.values[1] - 4.5f) / 9.81f) * 0.20f).coerceIn(-0.22f, 0.22f)
                yawAcc += (targetYaw - yawAcc) * 0.12f
                pitchAcc += (targetPitch - pitchAcc) * 0.12f
                sim.input.lobbyGyroYawOffset = yawAcc
                sim.input.lobbyGyroPitchOffset = pitchAcc
              }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
          }
        sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        onDispose {
          sm.unregisterListener(listener)
          sim.input.lobbyGyroYawOffset = 0f
          sim.input.lobbyGyroPitchOffset = 0f
        }
      }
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
    val isLowHp = hud.playerHealth in 1..35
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

  if (hud.isPlaying || hud.isGunShopOpen || hud.isStyleShopOpen || hud.isBagOpen || aiState.isOpen || isSettingsOpen || isHudCustomizeOpen || isProfileOpen) {
    BackHandler {
      if (isHudCustomizeOpen) {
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
      } else if (hud.isPlayerEliminated) {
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
    // 0. Headless PeerJS WebRTC Voice WebView Bridge (lazy-mounted so startup never stalls on Chromium cold init)
    val shouldMountVoiceWebView =
      voiceBridgeActivated ||
        hud.isPlaying ||
        voiceState.remotePeerIdInput.isNotBlank() ||
        voiceState.incomingInvite != null ||
        voiceState.remoteSquadPeers.isNotEmpty() ||
        !voiceState.isMicMuted ||
        voiceState.isSpeakerMuted
    if (shouldMountVoiceWebView) {
      VoiceWebViewHost(manager = voiceManager, modifier = Modifier.align(Alignment.TopStart))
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
        (!hud.isPlayerEliminated || hud.isSpectatingKiller)
    if (canOrbitCamera) {
      val latestIsDriving by rememberUpdatedState(hud.isDriving)
      val latestIsEliminated by rememberUpdatedState(hud.isPlayerEliminated)
      val latestDropPhase by rememberUpdatedState(hud.dropPhase)
      Box(
        modifier =
          Modifier.fillMaxSize().pointerInput(Unit) {
            val slop = viewConfiguration.touchSlop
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
                if (change == null || !change.pressed) break
                val delta = change.position - lastPos
                if (!dragging) {
                  val distFromDown = (change.position - down.position).getDistance()
                  if (distFromDown >= slop) {
                    dragging = true
                    lastPos = change.position
                  }
                } else if (delta != Offset.Zero) {
                  change.consume()
                  sim.input.addOrbitDelta(delta.x, delta.y)
                  lastPos = change.position
                }
              }
            }
          }
      )
    }

    // 2B. Tactical Scope Reticle & Unscoped Crosshair / Hitmarker / Damage Indicator / Reload Ring
    if (hud.isPlaying && !hud.isPlayerEliminated && !hud.isPaused && !hud.isGunShopOpen) {
      if (hud.isScoped) {
        TacticalScopeOverlay(
          weapon = hud.equippedWeapon,
          showReloadRing = hud.isReloading && settingsData.reloadProgressCrosshair,
          reloadProgress = hud.reloadProgress,
          magazineAmmo = hud.magazineAmmo,
          magazineMax = hud.magazineMax,
        )
        if (hud.lastHitmarkerTimerSec > 0f) {
          CombatHitmarkerAndDamageOverlay(
            hitmarkerStyle = settingsData.hitmarkerStyle,
            damageIndicator = settingsData.damageIndicator,
            hitmarkerTimerSec = hud.lastHitmarkerTimerSec,
            lastHitDamage = hud.lastHitDamage,
            lastHitZone = hud.lastHitZone,
            lastHitArmorAbsorbed = hud.lastHitArmorAbsorbed,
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
      visible = !hud.isPlaying && !hud.isGunShopOpen && !hud.isStyleShopOpen && !isProfileOpen,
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

    // 4. Active In-Game HUD vs Eliminated / Read-Only Killer Spectate HUD
    if (hud.isPlaying && hud.isPlayerEliminated) {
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
        val radarSize = ((if (compactLandscape) 72f else 102f) * hudConfig.effectiveScale(HudElementId.MINIMAP)).dp
        val joystickSize = ((if (compactLandscape) 86f else 116f) * hudConfig.effectiveScale(HudElementId.JOYSTICK)).dp
        val controlScale = if (compactLandscape) 0.74f else 1f
        val statusScale = hudConfig.effectiveScale(HudElementId.STATUS_BAR)
        val voiceScale = hudConfig.effectiveScale(HudElementId.VOICE_HUD)
        val topUtilScale = hudConfig.effectiveScale(HudElementId.TOP_UTILITIES)
        val actionPillScale = hudConfig.effectiveScale(HudElementId.ACTION_PILLS)

        // Top-Left: Rotating Minimap + Survival Status (HP / Cash / Stars / Panic) + Zone Pill
        Column(
          verticalArrangement = Arrangement.spacedBy(if (compactLandscape) 3.dp else 5.dp),
          modifier = Modifier.align(Alignment.TopStart),
        ) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(if (compactLandscape) 5.dp else 8.dp),
            verticalAlignment = Alignment.Top,
          ) {
            val showLootFinder =
              when (settingsData.itemFinder) {
                "Always Off" -> false
                "Recommended Time" -> hud.vestLevel < 3 || hud.equippedWeapon == WeaponType.FISTS || hud.medkitCount == 0
                else -> true
              }
            MinimapRadar(
              hud = hud,
              houses = sim.world.houses,
              onTapMap = {
                sim.isPaused = true
                onHudForceRefresh()
              },
              radarSize = radarSize,
              showGunshotAlerts = settingsData.gunshotAlerts,
              showLootFinder = showLootFinder,
              showTeammateNicknames = (settingsData.teammateNickname == "Display"),
              isRotatingMinimap = (settingsData.minimapMode == "Rotating"),
              modifier = Modifier.hudElementOffset(HudElementId.MINIMAP, hudConfig, containerWidthPx, containerHeightPx),
            )

            Column(
              verticalArrangement = Arrangement.spacedBy(((if (compactLandscape) 3f else 5f) * statusScale).dp),
              modifier = Modifier.hudElementOffset(HudElementId.STATUS_BAR, hudConfig, containerWidthPx, containerHeightPx),
            ) {
              // Health / Shield (SP) & Cash Pill (respects Display SP number first)
              val spCur = hud.vestDurability + hud.helmetDurability
              val spMax = (hud.vestMaxDurability + hud.helmetMaxDurability).coerceAtLeast(1)
              Column(
                modifier =
                  Modifier.clip(RoundedCornerShape(((if (compactLandscape) 8f else 12f) * statusScale).dp))
                    .background(ViceSurface.copy(alpha = 0.84f))
                    .border(0.9.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(((if (compactLandscape) 8f else 12f) * statusScale).dp))
                    .padding(
                      horizontal = ((if (compactLandscape) 6f else 9f) * statusScale).dp,
                      vertical = ((if (compactLandscape) 4f else 6f) * statusScale).dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(((if (compactLandscape) 2.5f else 4f) * statusScale).dp),
              ) {
                if (settingsData.displaySpNumberFirst) {
                  StatusSpBarRow(spCur = spCur, spMax = spMax, compact = compactLandscape, statusScale = statusScale)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(
                    Icons.Filled.Favorite,
                    contentDescription = "Health",
                    tint = if (hud.playerHealth < 35) SunsetCoral else NeonPink,
                    modifier = Modifier.size(((if (compactLandscape) 10f else 13f) * statusScale).dp),
                  )
                  Spacer(modifier = Modifier.width((4f * statusScale).dp))
                  Box(
                    modifier =
                      Modifier.width(((if (compactLandscape) 44f else 58f) * statusScale).dp)
                        .height(((if (compactLandscape) 5f else 7f) * statusScale).dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.White.copy(alpha = 0.15f))
                  ) {
                    Box(
                      modifier =
                        Modifier.fillMaxWidth((hud.playerHealth / 100f).coerceIn(0f, 1f))
                          .fillMaxHeight()
                          .clip(RoundedCornerShape(4.dp))
                          .background(if (hud.playerHealth < 35) SunsetCoral else PalmMint)
                    )
                  }
                  Spacer(modifier = Modifier.width((4f * statusScale).dp))
                  Text(
                    text = "${hud.playerHealth}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = ((if (compactLandscape) 8.5f else 10f) * statusScale).coerceIn(6f, 16f).sp),
                    color = TextPrimary,
                  )
                }
                if (!settingsData.displaySpNumberFirst && spCur > 0) {
                  StatusSpBarRow(spCur = spCur, spMax = spMax, compact = compactLandscape, statusScale = statusScale)
                }

                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy((6f * statusScale).dp),
                ) {
                  Text(
                    text = "$${hud.playerCash}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = ((if (compactLandscape) 9f else 10f) * statusScale).coerceIn(6.5f, 16f).sp, fontWeight = FontWeight.Bold),
                    color = PalmMint,
                    modifier = Modifier.testTag("hud_cash_text"),
                  )
                  if (hud.npcDefeatedCount > 0) {
                    Text(
                      text = "KO ${hud.npcDefeatedCount}",
                      style = MaterialTheme.typography.labelSmall.copy(fontSize = if (compactLandscape) 8.5.sp else 10.sp),
                      color = GoldenHour,
                    )
                  }
                }

                val liveTelemetry =
                  "${hud.gridCoordLabel.substringBefore(" ·")} · ${String.format(java.util.Locale.US, "%.1f", if (hud.speedMps > 0.1f) hud.speedMps else hud.maxSprintSpeedMps)}m/s · ${hud.distanceRunMeters}m"
                Text(
                  text = if (hud.playerInsideSafeZone) liveTelemetry else "$liveTelemetry · OUTSIDE ZONE",
                  style = MaterialTheme.typography.labelSmall.copy(fontSize = if (compactLandscape) 7.5.sp else 8.5.sp, fontWeight = FontWeight.SemiBold),
                  color = if (hud.playerInsideSafeZone) ElectricCyan else SunsetCoral,
                  modifier = Modifier.testTag("hud_br_telemetry_text"),
                )

                if (hud.vestLevel >= 3 || hud.helmetLevel >= 3) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    if (hud.vestLevel >= 3) {
                      val vColor = if (hud.vestLevel >= 4) GoldenHour else ElectricCyan
                      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("hud_vest_badge")) {
                        Icon(Icons.Filled.Shield, contentDescription = "Vest Level ${hud.vestLevel}", tint = vColor, modifier = Modifier.size(11.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                          text = "V${hud.vestLevel}·${hud.vestDurability}",
                          style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                          color = vColor,
                        )
                      }
                    }
                    if (hud.helmetLevel >= 3) {
                      val hColor = if (hud.helmetLevel >= 4) GoldenHour else ElectricCyan
                      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("hud_helmet_badge")) {
                        Icon(Icons.Filled.Security, contentDescription = "Helmet Level ${hud.helmetLevel}", tint = hColor, modifier = Modifier.size(11.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                          text = "H${hud.helmetLevel}·${hud.helmetDurability}",
                          style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                          color = hColor,
                        )
                      }
                    }
                  }
                }
              }

              if (hud.wantedLevel > 0) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier =
                    Modifier.clip(RoundedCornerShape(10.dp))
                      .background(ViceSurface.copy(alpha = 0.84f))
                      .border(1.dp, GoldenHour.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                      .padding(horizontal = 7.dp, vertical = 3.dp)
                      .testTag("wanted_stars_row"),
                ) {
                  repeat(5) { starIdx ->
                    Icon(
                      Icons.Filled.Star,
                      contentDescription = null,
                      tint =
                        if (starIdx < hud.wantedLevel) GoldenHour else Color.White.copy(alpha = 0.18f),
                      modifier = Modifier.size(13.dp),
                    )
                  }
                }
              }

              if (hud.policeChaseActive || hud.isBeingArrestedByPolice) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier =
                    Modifier.clip(RoundedCornerShape(10.dp))
                      .background(Color(0xD916254A))
                      .border(
                        1.1.dp,
                        if (hud.isBeingArrestedByPolice) SunsetCoral else ElectricCyan,
                        RoundedCornerShape(10.dp),
                      )
                      .padding(horizontal = 8.dp, vertical = 3.dp)
                      .testTag("police_chase_badge"),
                ) {
                  Icon(
                    Icons.Filled.Security,
                    contentDescription = "Police Pursuit",
                    tint = if (hud.isBeingArrestedByPolice) SunsetCoral else ElectricCyan,
                    modifier = Modifier.size(12.dp),
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    text =
                      if (hud.isBeingArrestedByPolice) "POLICE ARRESTING!"
                      else "POLICE · ${hud.policeNearestDistMeters}m / 50m",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.ExtraBold),
                    color = if (hud.isBeingArrestedByPolice) SunsetCoral else TextPrimary,
                  )
                }
              }

              if (hud.friendCount > 0) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier =
                    Modifier.clip(RoundedCornerShape(10.dp))
                      .background(PalmMint.copy(alpha = 0.20f))
                      .border(1.dp, PalmMint.copy(alpha = 0.72f), RoundedCornerShape(10.dp))
                      .clickable {
                        sim.dismissFriends()
                        onHudForceRefresh()
                      }
                      .padding(horizontal = 8.dp, vertical = 4.dp)
                      .testTag("friend_squad_badge"),
                ) {
                  Icon(
                    Icons.Filled.Group,
                    contentDescription = "Squad Friends",
                    tint = PalmMint,
                    modifier = Modifier.size(13.dp),
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    text = "BUDDY ×${hud.friendCount} · TAP LEAVE",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = TextPrimary,
                  )
                }
              }

              if (hud.panickingNpcCount > 0) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier =
                    Modifier.clip(RoundedCornerShape(10.dp))
                      .background(SunsetCoral.copy(alpha = 0.22f))
                      .border(1.dp, SunsetCoral.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                      .padding(horizontal = 7.dp, vertical = 3.dp)
                      .testTag("panic_badge"),
                ) {
                  Icon(
                    Icons.AutoMirrored.Filled.DirectionsRun,
                    contentDescription = "Fleeing Crowd",
                    tint = SunsetCoral,
                    modifier = Modifier.size(12.dp),
                  )
                  Spacer(modifier = Modifier.width(3.dp))
                  Text(
                    text = "${hud.panickingNpcCount} FLEEING",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = TextPrimary,
                  )
                }
              }
            }
          }

          Box(
            modifier =
              Modifier
                .hudElementOffset(HudElementId.STATUS_BAR, hudConfig, containerWidthPx, containerHeightPx)
                .clip(RoundedCornerShape((10f * statusScale).dp))
                .background(ViceSurface.copy(alpha = 0.80f))
                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape((10f * statusScale).dp))
                .padding(horizontal = (10f * statusScale).dp, vertical = (4f * statusScale).dp)
          ) {
            Text(
              text = hud.zoneName,
              style = MaterialTheme.typography.labelSmall.copy(fontSize = (10f * statusScale).coerceIn(7f, 16f).sp),
              color =
                when {
                  hud.isSitting -> PalmMint
                  hud.nearbyGunShop -> GoldenHour
                  hud.isDrivingBoat || hud.isSwimming -> PalmMint
                  hud.insideHouseName != null -> GoldenHour
                  else -> ElectricCyan
                },
            )
          }

          // Top-Left Free Fire-Style Floating Mic, Speaker & Speaking Indicator Ring HUD
          FreeFireInGameVoiceHud(
            localPlayerName = accountDisplayName.ifBlank { hud.heroPresetName },
            uiState = voiceState,
            squadMembers = hud.lobbySquadMembers,
            onToggleMic = handleMicToggle,
            onToggleSpeaker = handleSpeakerToggle,
            modifier = Modifier.hudElementOffset(HudElementId.VOICE_HUD, hudConfig, containerWidthPx, containerHeightPx),
            compact = compactLandscape,
            scaleFactor = voiceScale,
            showTeammateNicknames = (settingsData.teammateNickname == "Display"),
            onPushToTalkHoldChange = { pressed ->
              if (pressed) {
                val granted =
                  ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED
                if (!granted) {
                  micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                } else {
                  if (!voiceState.hasMicPermission) {
                    voiceManager.onMicPermissionChanged(true)
                    aiAssistant.onMicPermissionChanged(true)
                  }
                  voiceManager.setPushToTalkPressed(true)
                }
              } else {
                voiceManager.setPushToTalkPressed(false)
              }
            },
          )

          // Top-Left Free Fire Social & Camera Action Circles (Emote, Chat, Pet Scan, Camera Snap)
          Row(
            horizontalArrangement = Arrangement.spacedBy(if (compactLandscape) 4.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            val emoteScale = controlScale * hudConfig.effectiveScale(HudElementId.EMOTE)
            FreeFireGlyphTapCircle(
              glyph = FreeFireHudGlyph.EMOTE_SMILE,
              contentDesc = "Emote",
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                sim.triggerEmote()
                onHudForceRefresh()
              },
              diameter = (38f * emoteScale).coerceIn(30f, 58f).dp,
              modifier = Modifier.hudElementOffset(HudElementId.EMOTE, hudConfig, containerWidthPx, containerHeightPx),
              testTagName = "hud_emote_button",
            )
            val chatScale = controlScale * hudConfig.effectiveScale(HudElementId.QUICK_CHAT)
            FreeFireGlyphTapCircle(
              glyph = FreeFireHudGlyph.QUICK_CHAT_BUBBLE,
              contentDesc = "Quick Chat",
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                val msg = settingsData.quickMessages.firstOrNull { it.isNotBlank() } ?: "Enemy spotted!"
                sim.sendQuickMessage(msg)
                onHudForceRefresh()
              },
              diameter = (36f * chatScale).coerceIn(28f, 54f).dp,
              modifier = Modifier.hudElementOffset(HudElementId.QUICK_CHAT, hudConfig, containerWidthPx, containerHeightPx),
              testTagName = "hud_quick_chat_button",
            )
            val petScale = controlScale * hudConfig.effectiveScale(HudElementId.PET_ACTION)
            FreeFireGlyphTapCircle(
              glyph = FreeFireHudGlyph.PET_PAW,
              contentDesc = "Pet Radar Scan",
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                sim.triggerPetScan()
                onHudForceRefresh()
              },
              diameter = (36f * petScale).coerceIn(28f, 54f).dp,
              modifier = Modifier.hudElementOffset(HudElementId.PET_ACTION, hudConfig, containerWidthPx, containerHeightPx),
              testTagName = "hud_pet_scan_button",
            )
            val camSnapScale = controlScale * hudConfig.effectiveScale(HudElementId.CAMERA_MODE)
            FreeFireGlyphTapCircle(
              glyph = FreeFireHudGlyph.CAMERA_SNAP,
              contentDesc = "Camera Angle",
              onClick = {
                val modes = CameraDistanceMode.entries
                sim.cameraMode = modes[(hud.cameraMode.ordinal + 1) % modes.size]
                onHudForceRefresh()
              },
              diameter = (36f * camSnapScale).coerceIn(28f, 54f).dp,
              modifier = Modifier.hudElementOffset(HudElementId.CAMERA_MODE, hudConfig, containerWidthPx, containerHeightPx),
              testTagName = "hud_cam_snap_button",
            )
          }

          if (settingsData.smartMessageSuggestions && !hud.isPaused && !hud.isGunShopOpen) {
            SmartQuickMessageSuggestionChip(
              hintText = hud.smartQuickMessageHint,
              compact = compactLandscape,
              onSend = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                sim.sendQuickMessage(hud.smartQuickMessageHint)
                onHudForceRefresh()
              },
              modifier = Modifier.hudElementOffset(HudElementId.SMART_MSG, hudConfig, containerWidthPx, containerHeightPx),
            )
          }
        }

        // Top-Right: Two Compact Rows (Utilities + Anytime Gun Shop / Weapon Switcher)
        Column(
          horizontalAlignment = Alignment.End,
          verticalArrangement = Arrangement.spacedBy(if (compactLandscape) 4.dp else 6.dp),
          modifier = Modifier.align(Alignment.TopEnd),
        ) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(((if (compactLandscape) 4f else 6f) * topUtilScale).dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.hudElementOffset(HudElementId.TOP_UTILITIES, hudConfig, containerWidthPx, containerHeightPx),
          ) {
            HudIconPill(
              icon = Icons.Filled.WbTwilight,
              label =
                when (hud.timePreset) {
                  TimeOfDayPreset.SUNSET -> "SUNSET"
                  TimeOfDayPreset.DAYLIGHT -> "DAY"
                  TimeOfDayPreset.NEON_NIGHT -> "NIGHT"
                },
              accent = GoldenHour,
              compact = compactLandscape,
              scaleFactor = topUtilScale,
              onClick = {
                val values = TimeOfDayPreset.entries
                sim.timePreset = values[(hud.timePreset.ordinal + 1) % values.size]
                onHudForceRefresh()
              },
              testTagName = "cycle_time_button",
            )
            HudIconPill(
              icon =
                when (hud.weatherMode) {
                  WeatherMode.THUNDERSTORM -> Icons.Filled.Thunderstorm
                  WeatherMode.LIGHT_RAIN, WeatherMode.MISTY_PETALS -> Icons.Filled.WaterDrop
                  WeatherMode.CLEAR_BREEZE -> Icons.Filled.WbTwilight
                },
              label = hud.weatherMode.shortTag,
              accent = ElectricCyan,
              compact = compactLandscape,
              scaleFactor = topUtilScale,
              onClick = {
                sim.cycleWeatherMode()
                onHudForceRefresh()
              },
              testTagName = "weather_toggle_button",
            )
            HudIconPill(
              icon = Icons.Filled.Videocam,
              label = null,
              accent = ElectricCyan,
              compact = compactLandscape,
              scaleFactor = topUtilScale,
              onClick = {
                val modes = CameraDistanceMode.entries
                sim.cameraMode = modes[(hud.cameraMode.ordinal + 1) % modes.size]
                onHudForceRefresh()
              },
              testTagName = "cycle_cam_button",
            )
            HudIconPill(
              icon =
                if (hud.isMuted) Icons.AutoMirrored.Filled.VolumeOff
                else Icons.AutoMirrored.Filled.VolumeUp,
              label = null,
              accent = Color.White,
              compact = compactLandscape,
              scaleFactor = topUtilScale,
              onClick = onToggleMute,
              testTagName = "mute_button",
            )
            HudIconPill(
              iconPainter = painterResource(R.drawable.ic_hud_settings),
              label = null,
              accent = GoldenHour,
              compact = compactLandscape,
              scaleFactor = topUtilScale,
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                isSettingsOpen = true
              },
              testTagName = "hud_settings_button",
            )
            if (settingsData.scoreboardAccessType != "Off") {
              val sbInteractionMod =
                if (settingsData.scoreboardAccessType == "Hold") {
                  Modifier.pointerInput("hold_scoreboard") {
                    detectTapGestures(
                      onPress = {
                        isScoreboardOpen = true
                        tryAwaitRelease()
                        isScoreboardOpen = false
                      }
                    )
                  }
                } else {
                  Modifier.clickable { isScoreboardOpen = !isScoreboardOpen }
                }
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier =
                  Modifier.clip(RoundedCornerShape(((if (compactLandscape) 9f else 14f) * topUtilScale).dp))
                    .background(if (isScoreboardOpen) SettingsGoldAmber.copy(alpha = 0.25f) else ViceSurface.copy(alpha = 0.86f))
                    .border(
                      1.1.dp,
                      if (isScoreboardOpen) SettingsGoldAmber else SettingsGoldAmber.copy(alpha = 0.55f),
                      RoundedCornerShape(((if (compactLandscape) 9f else 14f) * topUtilScale).dp),
                    )
                    .then(sbInteractionMod)
                    .padding(
                      horizontal = ((if (compactLandscape) 6f else 8f) * topUtilScale).dp,
                      vertical = ((if (compactLandscape) 4f else 6f) * topUtilScale).dp,
                    )
                    .testTag("hud_scoreboard_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.Leaderboard,
                  contentDescription = "Scoreboard (${settingsData.scoreboardAccessType})",
                  tint = SettingsGoldAmber,
                  modifier = Modifier.size(((if (compactLandscape) 13f else 17f) * topUtilScale).dp),
                )
                Text(
                  text = "SCORE",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = ((if (compactLandscape) 9f else 11f) * topUtilScale).coerceIn(6.5f, 17f).sp,
                    fontWeight = FontWeight.Bold,
                  ),
                  color = TextPrimary,
                )
              }
            }
            HudIconPill(
              icon = Icons.Filled.Menu,
              label = "MAP",
              accent = NeonPink,
              compact = compactLandscape,
              scaleFactor = topUtilScale,
              onClick = {
                sim.isPaused = true
                onHudForceRefresh()
              },
              testTagName = "pause_menu_button",
            )
            FreeFireGlyphTapCircle(
              glyph = FreeFireHudGlyph.EXIT_DOOR,
              contentDesc = "Match Menu",
              onClick = {
                sim.isPaused = true
                onHudForceRefresh()
              },
              diameter = ((if (compactLandscape) 26f else 32f) * topUtilScale).coerceIn(22f, 44f).dp,
              testTagName = "hud_exit_match_button",
            )
          }

          // Second Top-Right Row: Weapon, Bag, Quick Medkit, Gun Shop, Voice Panel Toggle, Free Fire Mic Toggle
          Row(
            horizontalArrangement = Arrangement.spacedBy(((if (compactLandscape) 4f else 6f) * actionPillScale).dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.hudElementOffset(HudElementId.ACTION_PILLS, hudConfig, containerWidthPx, containerHeightPx),
          ) {
            HudIconPill(
              icon =
                if (hud.equippedWeapon == WeaponType.FISTS) Icons.Filled.SportsMma
                else Icons.Filled.GpsFixed,
              label =
                if (hud.equippedWeapon == WeaponType.FISTS || hud.magazineMax <= 0) hud.equippedWeapon.shortTag
                else "${hud.equippedWeapon.shortTag} ${hud.magazineAmmo}/${hud.magazineMax}",
              accent = if (hud.isReloading) GoldenHour else ElectricCyan,
              trailingIcon = if (hud.ownedWeapons.size > 1) Icons.Filled.SwapHoriz else null,
              compact = compactLandscape,
              scaleFactor = actionPillScale,
              onClick = {
                if (hud.ownedWeapons.size > 1) {
                  sim.cycleWeapon()
                } else {
                  sim.openGunShop()
                }
                onHudForceRefresh()
              },
              testTagName = "cycle_weapon_button",
            )
            HudIconPill(
              icon = Icons.Filled.Backpack,
              label = "BAG ${hud.bagItems.size}/${hud.bagCapacity}",
              accent = if (hud.isBagFull) SunsetCoral else ElectricCyan,
              compact = compactLandscape,
              scaleFactor = actionPillScale,
              onClick = {
                sim.toggleBag()
                onHudForceRefresh()
              },
              testTagName = "bag_button",
            )
            if (hud.medkitCount > 0) {
              HudIconPill(
                icon = Icons.Filled.MedicalServices,
                label = "MED×${hud.medkitCount}",
                accent = PalmMint,
                compact = compactLandscape,
                scaleFactor = actionPillScale,
                onClick = {
                  haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                  sim.useQuickMedkit()
                  onHudForceRefresh()
                },
                testTagName = "quick_medkit_button",
              )
            }
            HudIconPill(
              icon = Icons.Filled.Storefront,
              label = "SHOP",
              accent = GoldenHour,
              compact = compactLandscape,
              scaleFactor = actionPillScale,
              onClick = {
                sim.openGunShop()
                onHudForceRefresh()
              },
              testTagName = "gun_shop_hud_button",
            )
            VoiceSquadTogglePill(
              uiState = voiceState,
              compact = compactLandscape,
              scaleFactor = actionPillScale,
              onClick = { voiceManager.togglePanelExpanded() },
            )
            FreeFireMicToggleButton(
              isMicMuted = voiceState.isMicMuted,
              status = voiceState.status,
              hasMicPermission = voiceState.hasMicPermission,
              isSpeaking = voiceState.isLocalSpeaking,
              voiceLevel = voiceState.localVoiceLevel,
              compact = compactLandscape,
              compactHeightDp = 28f * actionPillScale,
              onClick = handleMicToggle,
            )
          }
        }

        // Top-Center: Elimination Notifications, In-Match Tips Banner, Scoreboard & Voice Squad Card
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(5.dp),
          modifier =
            Modifier.align(Alignment.TopCenter)
              .padding(top = if (maxWidth < 900.dp) 82.dp else 4.dp)
              .hudElementOffset(HudElementId.KILL_FEED, hudConfig, containerWidthPx, containerHeightPx),
        ) {
          val killFeed = hud.lastKillFeedText
          if (killFeed != null && hud.lastKillFeedTimerSec > 0f) {
            KillFeedNotificationBanner(
              text = killFeed,
              isHeadshot = hud.lastKillWasHeadshot,
              style = settingsData.eliminationNotifications,
            )
          }

          if (hud.lastHitBanner != null) {
            val isClassicTip = settingsData.inMatchTips == "Classic"
            Box(
              modifier =
                Modifier.clip(RoundedCornerShape(if (isClassicTip) 50 else 4))
                  .background(ViceSurface.copy(alpha = if (isClassicTip) 0.88f else 0.65f))
                  .border(
                    width = if (isClassicTip) 1.2.dp else 0.dp,
                    color = if (isClassicTip) GoldenHour.copy(alpha = 0.78f) else Color.Transparent,
                    shape = RoundedCornerShape(if (isClassicTip) 50 else 4),
                  )
                  .padding(horizontal = if (isClassicTip) 14.dp else 9.dp, vertical = if (isClassicTip) 5.dp else 2.dp)
                  .testTag("combat_hit_banner")
            ) {
              Text(
                text = hud.lastHitBanner,
                style = MaterialTheme.typography.labelSmall.copy(
                  fontSize = if (isClassicTip) 11.sp else 9.sp,
                  fontWeight = FontWeight.Bold,
                ),
                color = GoldenHour,
              )
            }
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

          if (!hud.isPaused && !hud.isGunShopOpen) {
            VoiceChatPanel(
              uiState = voiceState,
              onRemotePeerIdChange = { voiceManager.updateRemotePeerIdInput(it) },
              onConnectVoice = handleConnectVoice,
              onDisconnectVoice = { voiceManager.disconnectVoice() },
              onToggleMicMute = handleMicToggle,
              onCollapse = { voiceManager.setPanelExpanded(false) },
            )
          }
        }

        // Skill Cooldown Badges (shown when Skill Cooldown is turned On in Controls)
        if (settingsData.skillCooldownHud && !hud.isPaused && !hud.isGunShopOpen && !hud.isBagOpen) {
          SkillCooldownHudStrip(
            hud = hud,
            onActivateAlok = {
              haptics.performHapticFeedback(HapticFeedbackType.LongPress)
              sim.activateSkillAlok()
              onHudForceRefresh()
            },
            modifier =
              Modifier.align(Alignment.TopStart)
                .padding(top = radarSize + (if (compactLandscape) 78.dp else 96.dp))
                .hudElementOffset(HudElementId.SKILL_BAR, hudConfig, containerWidthPx, containerHeightPx),
          )
        }

        // Bottom-Center Context Prompt (non-critical hints gated by HUD Tips toggle)
        val promptText =
          when {
            hud.dropPhase == DropPhase.AIRPLANE ->
              "VICE AIRDROP · ${hud.planeCountdownSec}s · TAP JUMP OR DRAG CAMERA"
            hud.dropPhase == DropPhase.FREEFALL ->
              "SKYDIVING · ALT ${hud.altitudeMeters}m · STEER & OPEN PARACHUTE"
            hud.dropPhase == DropPhase.PARACHUTE ->
              "PARACHUTE GLIDE · STEER TO KEY BAYSIDE OR EMERALD UPTOWN"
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

        // Bottom Controls: Airborne Plane/Parachute Drop vs On Foot vs Driving Car / Boat
        if (!hud.isPaused && !hud.isGunShopOpen && !hud.isBagOpen && !hud.isCarjacking && !isSettingsOpen && !isHudCustomizeOpen) {
          when {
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
                  onTouchDown = { if (sim.cancelAutoSprint()) onHudForceRefresh() },
                )
              }
              AirborneDropActionPad(
                dropPhase = hud.dropPhase,
                planeCountdownSec = hud.planeCountdownSec,
                altitudeMeters = hud.altitudeMeters,
                onJumpFromPlaneTap = {
                  haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                  sim.jumpFromAirplane()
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
                compactScale = controlScale,
                hudConfig = hudConfig,
                containerWidthPx = containerWidthPx,
                containerHeightPx = containerHeightPx,
                modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = 4.dp),
              )
            }
            else -> {
            // Bottom-Center Free Fire Tactical Bar: Help-Up, Ping Mark, Equip Gun, Preset 1..4 Switch
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(if (compactLandscape) 6.dp else 8.dp),
              modifier =
                Modifier.align(Alignment.BottomCenter)
                  .padding(bottom = if (promptText != null) 42.dp else 10.dp),
            ) {
              val helpScale = controlScale * hudConfig.effectiveScale(HudElementId.HELP_UP)
              FreeFireGlyphTapCircle(
                glyph = FreeFireHudGlyph.HELP_UP_HEART,
                contentDesc = if (hud.nearbyFriendCandidateId != null) "Help Up Ally" else "Alok Heal",
                onClick = {
                  haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                  if (hud.nearbyFriendCandidateId != null) {
                    sim.befriendNearbyNpc()
                  } else {
                    sim.activateSkillAlok()
                  }
                  onHudForceRefresh()
                },
                diameter = (38f * helpScale).coerceIn(32f, 60f).dp,
                isActive = hud.nearbyFriendCandidateId != null || hud.skillAlokActiveSec > 0f,
                activeAccent = GoldenHour,
                modifier = Modifier.hudElementOffset(HudElementId.HELP_UP, hudConfig, containerWidthPx, containerHeightPx),
                testTagName = "hud_help_up_button",
              )
              EquipGunOverlayButton(
                isGunEquipped = hud.equippedWeapon != WeaponType.FISTS,
                weaponLabel = hud.equippedWeapon.shortTag,
                onClick = {
                  haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                  sim.triggerEquipGunOverlay()
                  onHudForceRefresh()
                  onSyncLobbyState()
                },
              )
              val pingScale = controlScale * hudConfig.effectiveScale(HudElementId.PING_MARK)
              FreeFireGlyphTapCircle(
                glyph = FreeFireHudGlyph.PING_FINGER,
                contentDesc = "Mark Location",
                onClick = {
                  haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  sim.triggerTacticalPing()
                  onHudForceRefresh()
                },
                diameter = (38f * pingScale).coerceIn(32f, 58f).dp,
                modifier = Modifier.hudElementOffset(HudElementId.PING_MARK, hudConfig, containerWidthPx, containerHeightPx),
                testTagName = "hud_ping_mark_button",
              )
              val presetScale = controlScale * hudConfig.effectiveScale(HudElementId.PRESET_SLOT)
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier =
                  Modifier.hudElementOffset(HudElementId.PRESET_SLOT, hudConfig, containerWidthPx, containerHeightPx)
                    .clip(RoundedCornerShape(6.dp))
                    .background(ViceSurfaceSolid.copy(alpha = 0.85f))
                    .border(1.dp, GoldenHour.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                    .clickable {
                      val nextSlot = if (settingsData.selectedHudSlot >= 4) 1 else settingsData.selectedHudSlot + 1
                      val nextData = settingsData.copy(selectedHudSlot = nextSlot)
                      settingsData = nextData
                      FreeFireSettingsStore.save(hudPrefs, nextData)
                      val nextCfg = HudLayoutStore.loadSlot(hudPrefs, nextSlot)
                      HudLayoutStore.saveSelectedSlot(hudPrefs, nextSlot)
                      HudLayoutStore.save(hudPrefs, nextCfg)
                      hudConfig = nextCfg
                      haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      onHudForceRefresh()
                    }
                    .padding(horizontal = (7f * presetScale).dp, vertical = (5f * presetScale).dp)
                    .testTag("hud_preset_slot_button"),
              ) {
                Text(
                  text = "HUD ${settingsData.selectedHudSlot}",
                  style = MaterialTheme.typography.labelSmall.copy(fontSize = (9f * presetScale).coerceIn(7f, 13f).sp, fontWeight = FontWeight.ExtraBold),
                  color = GoldenHour,
                )
              }
            }
            val sprintScale = controlScale * hudConfig.effectiveScale(HudElementId.SPRINT)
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
                    .padding(start = (joystickSize * 0.28f), bottom = joystickSize + 14.dp)
                    .hudElementOffset(HudElementId.SPRINT, hudConfig, containerWidthPx, containerHeightPx),
                diameter = (54f * sprintScale).dp,
                isActive = hud.isAutoSprinting,
                activeAccent = PalmMint,
                testTagName = "sprint_button",
              )
            }
            // Bottom-Left Quick Medkit & Backpack Circular Icons (Free Fire layout)
            val medkitScale = controlScale * hudConfig.effectiveScale(HudElementId.MEDKIT)
            FreeFireGlyphTapCircle(
              glyph = FreeFireHudGlyph.MEDKIT_PLUS,
              contentDesc = "Quick Medkit",
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                if (hud.medkitCount > 0) sim.useQuickMedkit() else sim.toggleBag()
                onHudForceRefresh()
              },
              diameter = (44f * medkitScale).coerceIn(34f, 64f).dp,
              badgeText = "${hud.medkitCount}",
              isActive = hud.medkitCount > 0 && hud.playerHealth < 70,
              activeAccent = PalmMint,
              modifier =
                Modifier.align(Alignment.BottomStart)
                  .padding(start = joystickSize + 6.dp, bottom = joystickSize * 0.62f)
                  .hudElementOffset(HudElementId.MEDKIT, hudConfig, containerWidthPx, containerHeightPx),
              testTagName = "quick_medkit_circle_button",
            )
            val backpackScale = controlScale * hudConfig.effectiveScale(HudElementId.BACKPACK)
            FreeFireGlyphTapCircle(
              glyph = FreeFireHudGlyph.BACKPACK_PACK,
              contentDesc = "Backpack",
              onClick = {
                sim.toggleBag()
                onHudForceRefresh()
              },
              diameter = (46f * backpackScale).coerceIn(36f, 68f).dp,
              badgeText = "${hud.bagItems.size}",
              isActive = hud.isBagOpen,
              activeAccent = ElectricCyan,
              modifier =
                Modifier.align(Alignment.BottomStart)
                  .padding(start = joystickSize + 6.dp, bottom = 8.dp)
                  .hudElementOffset(HudElementId.BACKPACK, hudConfig, containerWidthPx, containerHeightPx),
              testTagName = "backpack_circle_button",
            )
            val showLeftFire =
              hud.equippedWeapon != WeaponType.FISTS &&
                (settingsData.leftFireButton == "Always" ||
                  (settingsData.leftFireButton == "Show when scoped" && hud.isScoped))
            if (showLeftFire) {
              val leftFireScale = controlScale * hudConfig.effectiveScale(HudElementId.LEFT_FIRE)
              FreeFireFireHoldCircle(
                onPressChange = { held ->
                  sim.input.fireHeld = held
                  if (held) sim.input.fireQueued = true
                },
                diameter = (52f * leftFireScale).coerceIn(38f, 76f).dp,
                testTagName = "left_fire_button",
                modifier =
                  Modifier.align(Alignment.BottomStart)
                    .padding(start = joystickSize + 54.dp, bottom = joystickSize * 0.56f)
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
                diameter = (44f * eyeScale).coerceIn(34f, 64f).dp,
                modifier =
                  Modifier.align(Alignment.CenterEnd)
                    .padding(end = 10.dp, bottom = 54.dp)
                    .hudElementOffset(HudElementId.FREE_LOOK, hudConfig, containerWidthPx, containerHeightPx),
              )
            }
            VirtualJoystick(
              onMove = { mx, my ->
                sim.input.moveX = mx
                sim.input.moveY = my
              },
              modifier =
                Modifier.align(Alignment.BottomStart)
                  .padding(bottom = 4.dp)
                  .hudElementOffset(HudElementId.JOYSTICK, hudConfig, containerWidthPx, containerHeightPx),
              size = joystickSize,
              isDynamicWheel = settingsData.leftWheelSetting == "Dynamic",
              runMode = settingsData.runMode,
              isSprintingActive = hud.isAutoSprinting || hud.isSprinting,
              onDragSprintChange = { sprinting -> sim.input.sprintHeld = sprinting },
              onTouchDown = { if (sim.cancelAutoSprint()) onHudForceRefresh() },
            )
            OnFootActionPad(
              nearbyVehicleName = hud.nearbyVehicleName,
              nearbyVehicleOccupied = hud.nearbyVehicleOccupied,
              nearbyBoatName = hud.nearbyBoatName,
              nearbyBoatOccupied = hud.nearbyBoatOccupied,
              nearbyGunShop = hud.nearbyGunShop,
              nearbyMarketStallLabel = hud.nearbyMarketStallLabel,
              nearbyFriendCandidate = hud.nearbyFriendCandidateId != null,
              nearbyParkourLabel = hud.nearbyParkourLabel,
              isSitting = hud.isSitting,
              isProne = hud.isProne,
              isScoped = hud.isScoped,
              equippedWeapon = hud.equippedWeapon,
              glooWallCount = hud.glooWallCount,
              fragGrenadeCount = hud.fragGrenadeCount,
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
              onPunchTap = {
                sim.triggerPunch()
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
              },
              onKickTap = {
                sim.triggerKick()
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
              },
              onFireChange = { held ->
                sim.input.fireHeld = held
                if (held) sim.input.fireQueued = true
              },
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
              onDeployGlooWallTap = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                sim.deployPlayerGlooWall()
                onHudForceRefresh()
              },
              onThrowFragTap = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                sim.throwFragGrenade()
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
              modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = 4.dp),
            )
            }
          }
        }
      }
    }

    // 5. Anytime Vice Arms Gun Shop Modal (available in both Lobby and Gameplay)
    AnimatedVisibility(
      visible = hud.isGunShopOpen,
      enter = fadeIn(),
      exit = fadeOut(),
    ) {
      GunShopModal(
        hud = hud,
        onBuyOrEquip = { weapon ->
          haptics.performHapticFeedback(HapticFeedbackType.LongPress)
          sim.buyOrEquipWeapon(weapon)
          onHudForceRefresh()
          onSyncLobbyState()
        },
        onClose = {
          sim.closeGunShop()
          onHudForceRefresh()
        },
      )
    }

    // 5A. Lobby Side Style & Skins Store (Clothes, Hair Style, Pants, Gun Paint, Car Skins)
    AnimatedVisibility(
      visible = !hud.isPlaying && hud.isStyleShopOpen,
      enter = fadeIn(),
      exit = fadeOut(),
    ) {
      StyleShopModal(
        hud = hud,
        onSelectCloth = { cloth ->
          haptics.performHapticFeedback(HapticFeedbackType.LongPress)
          sim.buyOrEquipCloth(cloth)
          onHudForceRefresh()
          onSyncLobbyState()
        },
        onSelectHair = { hair ->
          haptics.performHapticFeedback(HapticFeedbackType.LongPress)
          sim.buyOrEquipHair(hair)
          onHudForceRefresh()
          onSyncLobbyState()
        },
        onSelectPants = { pants ->
          haptics.performHapticFeedback(HapticFeedbackType.LongPress)
          sim.buyOrEquipPants(pants)
          onHudForceRefresh()
          onSyncLobbyState()
        },
        onSelectGunSkin = { skin ->
          haptics.performHapticFeedback(HapticFeedbackType.LongPress)
          sim.buyOrEquipGunSkin(skin)
          onHudForceRefresh()
          onSyncLobbyState()
        },
        onSelectCarSkin = { skin ->
          haptics.performHapticFeedback(HapticFeedbackType.LongPress)
          sim.buyOrEquipCarSkin(skin)
          onHudForceRefresh()
          onSyncLobbyState()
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

    // 6. Pause & Fast-Travel Map Overlay
    AnimatedVisibility(
      visible = hud.isPlaying && !hud.isPlayerEliminated && hud.isPaused && !hud.isGunShopOpen && !hud.isBagOpen,
      enter = fadeIn(),
      exit = fadeOut(),
    ) {
      PauseMapModal(
        hud = hud,
        houses = sim.world.houses,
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
        onSummonCar = {
          sim.summonNearestCar()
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
        onSelectSlot = { slot -> HudLayoutStore.loadSlot(hudPrefs, slot) },
        onCloudUpload = { slot, cfg ->
          HudLayoutStore.saveSlot(hudPrefs, slot, cfg)
          HudLayoutStore.uploadSlotBackup(hudPrefs, slot, cfg)
        },
        onSave = { slot, updated ->
          val nextData = settingsData.copy(selectedHudSlot = slot)
          settingsData = nextData
          FreeFireSettingsStore.save(hudPrefs, nextData)
          hudConfig = updated
          HudLayoutStore.saveSlot(hudPrefs, slot, updated)
          isHudCustomizeOpen = false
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
private fun HudIconPill(
  icon: ImageVector? = null,
  iconPainter: Painter? = null,
  label: String?,
  accent: Color,
  onClick: () -> Unit,
  testTagName: String,
  trailingIcon: ImageVector? = null,
  compact: Boolean = false,
  scaleFactor: Float = 1f,
) {
  val touchMod = if (compact || scaleFactor < 0.95f) Modifier else Modifier.minimumInteractiveComponentSize()
  val cornerDp = ((if (compact) 9f else 14f) * scaleFactor).dp
  val iconDp = ((if (compact) 13f else 18f) * scaleFactor).dp
  val labelSp = ((if (compact) 9f else 11f) * scaleFactor).coerceIn(6.5f, 17f).sp
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      touchMod
        .clip(RoundedCornerShape(cornerDp))
        .background(ViceSurface.copy(alpha = 0.80f))
        .border(0.9.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(cornerDp))
        .clickable(onClick = onClick)
        .padding(
          horizontal = ((if (compact) 7f else 9f) * scaleFactor).dp,
          vertical = ((if (compact) 4f else 9f) * scaleFactor).dp,
        )
        .testTag(testTagName),
  ) {
    if (iconPainter != null) {
      Icon(iconPainter, contentDescription = label ?: testTagName, tint = accent, modifier = Modifier.size(iconDp))
    } else if (icon != null) {
      Icon(icon, contentDescription = label ?: testTagName, tint = accent, modifier = Modifier.size(iconDp))
    }
    if (label != null) {
      Spacer(modifier = Modifier.width(((if (compact) 3f else 5f) * scaleFactor).dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = labelSp),
        color = TextPrimary,
      )
    }
    if (trailingIcon != null) {
      Spacer(modifier = Modifier.width((2f * scaleFactor).dp))
      Icon(
        trailingIcon,
        contentDescription = null,
        tint = accent.copy(alpha = 0.85f),
        modifier = Modifier.size(((if (compact) 11f else 14f) * scaleFactor).dp),
      )
    }
  }
}

@Composable
private fun TacticalScopeOverlay(
  weapon: WeaponType,
  showReloadRing: Boolean = false,
  reloadProgress: Float = 0f,
  magazineAmmo: Int = 0,
  magazineMax: Int = 0,
) {
  Box(modifier = Modifier.fillMaxSize().testTag("scope_reticle_overlay")) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val cx = size.width * 0.5f
      val cy = size.height * 0.5f
      val ringRadius = (size.minDimension * 0.36f).coerceAtLeast(80f)
      val isSniper = weapon == WeaponType.SNIPER_RIFLE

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
        color = ElectricCyan.copy(alpha = 0.72f),
        radius = ringRadius,
        center = Offset(cx, cy),
        style = Stroke(width = 2.2.dp.toPx()),
      )

      // Crisp horizontal & vertical crosshair hairs with central clear gap
      val gap = 14.dp.toPx()
      val hairColor = Color.White.copy(alpha = 0.82f)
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
        // Precision red/gold center aim dot
        drawCircle(color = SunsetCoral, radius = 4.2.dp.toPx(), center = Offset(cx, cy))
        drawCircle(color = GoldenHour, radius = 2.0.dp.toPx(), center = Offset(cx, cy))
      }
    }

    Text(
      text =
        if (showReloadRing) "RELOADING · $magazineAmmo/$magazineMax"
        else if (weapon == WeaponType.SNIPER_RIFLE) "5X LONGSHOT OPTIC · DRAG TO AIM"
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
private fun StatusSpBarRow(
  spCur: Int,
  spMax: Int,
  compact: Boolean,
  statusScale: Float,
) {
  Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("hud_sp_bar_row")) {
    Icon(
      Icons.Filled.Shield,
      contentDescription = "Armor SP",
      tint = ElectricCyan,
      modifier = Modifier.size(((if (compact) 10f else 13f) * statusScale).dp),
    )
    Spacer(modifier = Modifier.width((4f * statusScale).dp))
    Box(
      modifier =
        Modifier.width(((if (compact) 44f else 58f) * statusScale).dp)
          .height(((if (compact) 5f else 7f) * statusScale).dp)
          .clip(RoundedCornerShape(4.dp))
          .background(Color.White.copy(alpha = 0.15f))
    ) {
      Box(
        modifier =
          Modifier.fillMaxWidth((spCur.toFloat() / spMax.toFloat()).coerceIn(0f, 1f))
            .fillMaxHeight()
            .clip(RoundedCornerShape(4.dp))
            .background(ElectricCyan)
      )
    }
    Spacer(modifier = Modifier.width((4f * statusScale).dp))
    Text(
      text = "SP $spCur",
      style = MaterialTheme.typography.labelSmall.copy(fontSize = ((if (compact) 8f else 9.5f) * statusScale).coerceIn(6f, 16f).sp),
      color = ElectricCyan,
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
) {
  val alpha = (hitmarkerTimerSec / 0.72f).coerceIn(0f, 1f)
  Box(modifier = Modifier.fillMaxSize()) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val cx = size.width * 0.5f
      val cy = size.height * 0.5f
      val r = 18.dp.toPx()
      val hitCol =
        if (lastHitZone == HitZone.HEAD) Color(0xFFFF2E2E).copy(alpha = alpha)
        else Color(0xFFFF7A26).copy(alpha = alpha)
      if (hitmarkerStyle == "New") {
        drawArc(hitCol, -36f, 72f, false, Offset(cx - r, cy - r), Size(r * 2f, r * 2f), style = Stroke(3.2.dp.toPx(), cap = StrokeCap.Round))
        drawArc(hitCol, 144f, 72f, false, Offset(cx - r, cy - r), Size(r * 2f, r * 2f), style = Stroke(3.2.dp.toPx(), cap = StrokeCap.Round))
      } else {
        val outer = 13.dp.toPx()
        val inner = 5.5.dp.toPx()
        drawLine(hitCol, Offset(cx - outer, cy - outer), Offset(cx - inner, cy - inner), strokeWidth = 2.4.dp.toPx())
        drawLine(hitCol, Offset(cx + outer, cy - outer), Offset(cx + inner, cy - inner), strokeWidth = 2.4.dp.toPx())
        drawLine(hitCol, Offset(cx - outer, cy + outer), Offset(cx - inner, cy + inner), strokeWidth = 2.4.dp.toPx())
        drawLine(hitCol, Offset(cx + outer, cy + outer), Offset(cx + inner, cy + inner), strokeWidth = 2.4.dp.toPx())
      }
    }

    if (lastHitDamage > 0) {
      val dmgText =
        when {
          lastHitZone == HitZone.HEAD -> "HEAD $lastHitDamage"
          lastHitArmorAbsorbed -> "ARMOR $lastHitDamage"
          else -> "$lastHitDamage"
        }
      val dmgCol =
        when {
          lastHitZone == HitZone.HEAD -> Color(0xFFFF3B30)
          lastHitArmorAbsorbed -> ElectricCyan
          else -> GoldenHour
        }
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
) {
  Box(modifier = Modifier.fillMaxSize().testTag("center_crosshair_overlay")) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val cx = size.width * 0.5f
      val cy = size.height * 0.5f
      val hair = Color.White.copy(alpha = 0.80f)

      if (crosshairType == "New") {
        when (weapon) {
          WeaponType.PISTOL_9MM -> {
            val gap = 4.dp.toPx()
            val arm = 9.dp.toPx()
            drawCircle(color = GoldenHour, radius = 1.8.dp.toPx(), center = Offset(cx, cy))
            drawLine(hair, Offset(cx - arm, cy), Offset(cx - gap, cy), strokeWidth = 1.4.dp.toPx())
            drawLine(hair, Offset(cx + gap, cy), Offset(cx + arm, cy), strokeWidth = 1.4.dp.toPx())
            drawLine(hair, Offset(cx, cy - arm), Offset(cx, cy - gap), strokeWidth = 1.4.dp.toPx())
            drawLine(hair, Offset(cx, cy + gap), Offset(cx, cy + arm), strokeWidth = 1.4.dp.toPx())
          }
          WeaponType.SHOTGUN -> {
            val r = 18.dp.toPx()
            drawCircle(
              color = Color(0xFFFF8833).copy(alpha = 0.85f),
              radius = r,
              center = Offset(cx, cy),
              style = Stroke(width = 1.8.dp.toPx()),
            )
            drawCircle(color = Color.White, radius = 2.dp.toPx(), center = Offset(cx, cy))
          }
          WeaponType.SNIPER_RIFLE -> {
            val r = 19.dp.toPx()
            val cyanCol = ElectricCyan.copy(alpha = 0.85f)
            drawArc(cyanCol, -35f, 70f, false, Offset(cx - r, cy - r), Size(r * 2f, r * 2f), style = Stroke(2.dp.toPx()))
            drawArc(cyanCol, 145f, 70f, false, Offset(cx - r, cy - r), Size(r * 2f, r * 2f), style = Stroke(2.dp.toPx()))
            drawLine(GoldenHour, Offset(cx - 10.dp.toPx(), cy), Offset(cx - 4.dp.toPx(), cy), strokeWidth = 1.6.dp.toPx())
            drawLine(GoldenHour, Offset(cx + 4.dp.toPx(), cy), Offset(cx + 10.dp.toPx(), cy), strokeWidth = 1.6.dp.toPx())
            drawCircle(color = Color.White, radius = 1.6.dp.toPx(), center = Offset(cx, cy))
          }
          else -> {
            // SMG & Assault Rifle curved orange-white tactical brackets
            val r = 13.dp.toPx()
            val arcCol = Color(0xFFFFB240).copy(alpha = 0.85f)
            drawArc(arcCol, -42f, 84f, false, Offset(cx - r, cy - r), Size(r * 2f, r * 2f), style = Stroke(1.8.dp.toPx()))
            drawArc(arcCol, 138f, 84f, false, Offset(cx - r, cy - r), Size(r * 2f, r * 2f), style = Stroke(1.8.dp.toPx()))
            drawCircle(color = Color.White.copy(alpha = 0.92f), radius = 1.8.dp.toPx(), center = Offset(cx, cy))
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
        drawCircle(color = Color.White.copy(alpha = 0.9f), radius = 1.8.dp.toPx(), center = Offset(cx, cy))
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
      val killedByPolice = (hud.eliminatedByName ?: "").contains("POLICE", ignoreCase = true)
      Text(
        text = if (killedByPolice) "GAME OVER · CAUGHT BY POLICE" else "YOU WERE ELIMINATED",
        style =
          (if (compactMobile) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall)
            .copy(fontWeight = FontWeight.ExtraBold),
        color = SunsetCoral,
      )
      Text(
        text =
          if (killedByPolice) "SHOT BY ${(hud.eliminatedByName ?: "POLICE").uppercase()} · ${hud.eliminatedByWeapon.displayName}"
          else "KILLED BY ${(hud.eliminatedByName ?: "RIVAL").uppercase()} · ${hud.eliminatedByWeapon.displayName}",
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
internal fun EquipGunOverlayButton(
  isGunEquipped: Boolean,
  weaponLabel: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val accent = if (isGunEquipped) PalmMint else GoldenHour
  Button(
    onClick = onClick,
    colors =
      ButtonDefaults.buttonColors(
        containerColor = ViceSurfaceSolid.copy(alpha = 0.88f),
        contentColor = TextPrimary,
      ),
    shape = RoundedCornerShape(50),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .border(1.3.dp, accent.copy(alpha = 0.85f), RoundedCornerShape(50))
        .testTag("equip_gun_overlay_button"),
  ) {
    Icon(
      imageVector = Icons.Filled.GpsFixed,
      contentDescription = "Equip tactical gun hold",
      tint = accent,
      modifier = Modifier.size(16.dp),
    )
    Spacer(modifier = Modifier.width(6.dp))
    Text(
      text = "Equip",
      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = 0.4.sp),
      color = TextPrimary,
    )
    if (isGunEquipped) {
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = weaponLabel,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = PalmMint,
      )
    }
  }
}
