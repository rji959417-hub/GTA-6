package com.example.ui.hud

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.EmojiPeople
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.state.EmoteType
import com.example.game.state.GameMapId
import com.example.game.state.HeroCharacterModel
import com.example.game.state.HudSnapshot
import com.example.game.state.IndiaDropZone
import com.example.game.state.LobbyDropZone
import com.example.game.voice.VoiceChatUiState
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.PalmMint
import com.example.ui.theme.TacticalCondensedFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ViceVoid

private enum class LobbyMatchMode(
  val title: String,
  val subtitleFallback: String,
) {
  RANKED("RANKED", "INDIA"),
  QUICK("QUICK", "FAST DROP"),
  TRAINING("TRAINING", "FREE RANGE"),
}

private class LobbyScaleSpec(vw: Float, vh: Float, userScale: Float = 1f) {
  val compact: Boolean = vh <= 430f || vw <= 860f
  private val factor = (if (compact) 0.90f else 1.0f) * userScale.coerceIn(0.75f, 1.35f)

  private fun clampDp(v: Float, min: Float, max: Float): Dp =
    (v * factor).coerceIn(min, max).dp

  private fun clampSp(v: Float, min: Float, max: Float): TextUnit =
    (v * factor).coerceIn(min, max).sp

  val padH: Dp = clampDp(vw * 0.018f, 10f, 20f)
  val padV: Dp = clampDp(vh * 0.018f, 6f, 14f)

  val headerHeight: Dp = clampDp(vh * 0.105f, 38f, 48f)
  val avatarSize: Dp = clampDp(vh * 0.088f, 30f, 40f)

  val diamondSize: Dp = clampDp(vh * 0.090f, 28f, 38f)
  val diamondGap: Dp = clampDp(vh * 0.042f, 12f, 20f)

  val modeWidth: Dp = clampDp(vw * 0.21f, 140f, 186f)
  val modeHeight: Dp = clampDp(vh * 0.115f, 40f, 52f)
  val deployWidth: Dp = clampDp(vw * 0.22f, 152f, 198f)
  val deployHeight: Dp = clampDp(vh * 0.128f, 46f, 58f)

  val dockHeight: Dp = clampDp(vh * 0.128f, 48f, 58f)
  val dockIconSize: Dp = clampDp(vh * 0.052f, 18f, 23f)

  val nameSp: TextUnit = clampSp(vh * 0.033f, 12f, 15f)
  val chipSp: TextUnit = clampSp(vh * 0.031f, 11f, 14f)
  val modeSp: TextUnit = clampSp(vh * 0.036f, 13f, 16f)
  val microSp: TextUnit = clampSp(vh * 0.024f, 8.5f, 10.5f)
  val deploySp: TextUnit = clampSp(vh * 0.048f, 17f, 22f)
}

@Composable
fun ViceLobbyOverlay(
  hud: HudSnapshot,
  voiceState: VoiceChatUiState,
  permanentPlayerCode: String = "",
  accountDisplayName: String = "",
  onStartMatch: () -> Unit,
  onRotateHero: (Float) -> Unit,
  onOpenGunShop: () -> Unit,
  onOpenStyleShop: () -> Unit = {},
  onSelectHeroModel: (HeroCharacterModel) -> Unit = {},
  onTriggerEmote: (EmoteType) -> Unit = {},
  onCycleHeroPreset: () -> Unit,
  onCycleWeapon: () -> Unit,
  onEquipGunOverlay: () -> Unit = {},
  onToggleSitPose: () -> Unit = {},
  onCycleTimePreset: () -> Unit = {},
  onCycleDropZone: () -> Unit = {},
  onSelectMap: (GameMapId) -> Unit = {},
  onSelectNexteraDropZone: (LobbyDropZone) -> Unit = {},
  onSelectIndiaDropZone: (IndiaDropZone) -> Unit = {},
  onToggleAudioMute: () -> Unit = {},
  onToggleMicMute: () -> Unit = {},
  onToggleSpeakerMute: () -> Unit = {},
  onRemotePeerIdChange: (String) -> Unit,
  onInvitePeerById: (String) -> Unit,
  onConnectVoice: () -> Unit = {},
  onDisconnectVoice: () -> Unit = {},
  onInviteAiBuddy: (id: String, name: String, heroIdx: Int) -> Unit,
  onRemoveSquadMember: (id: String, isRemoteP2P: Boolean) -> Unit,
  onAcceptIncomingInvite: () -> Unit,
  onDeclineIncomingInvite: () -> Unit,
  onOpenHudSettings: () -> Unit = {},
  onOpenProfile: () -> Unit = {},
  onActivateVoiceBridge: () -> Unit = {},
  hudScaleMultiplier: Float = 1f,
  notchScreenEnabled: Boolean = true,
  lobbyStyle: String = "Classic",
  displayOwnLobby: Boolean = false,
  displayTeamLeaderLobby: Boolean = false,
  collectionSpecialEffects: Boolean = false,
  lobbyPopupFriendRequests: Boolean = true,
  friendRecommendationViaFriendsSystem: Boolean = true,
  chatBubbleEnabled: Boolean = true,
  recommendFriendsAfterMatches: Boolean = true,
  recommendTeamsAfterMatches: Boolean = true,
  outOfMatchVibration: Boolean = true,
  teamUpRecommendation: Boolean = false,
  pushDiamondMembership: Boolean = true,
  pushOfflineFriendNotification: Boolean = false,
  pushVeteranReturnNotificationToFriends: Boolean = false,
  allowFriendsToSpectate: Boolean = true,
  networkOptimization: Boolean = false,
  postMatchRecommendationBanner: String? = null,
  modifier: Modifier = Modifier,
) {
  val haptics = LocalHapticFeedback.current

  var selectedMode by remember { mutableStateOf(LobbyMatchMode.RANKED) }
  var showSquadDrawer by remember { mutableStateOf(false) }
  var showMapPicker by remember { mutableStateOf(false) }
  var activeModal by remember { mutableStateOf(LobbyModalKind.NONE) }
  var diamondsCount by remember { mutableIntStateOf(2) }
  var luckRoyaleLastReward by remember { mutableStateOf<String?>(null) }
  var downloadedPacksPercent by remember { mutableIntStateOf(100) }
  var spectateToast by remember { mutableStateOf<String?>(null) }

  val totalSquadCount = 1 + hud.lobbySquadMembers.size
  val displayName = accountDisplayName.ifBlank { "NS☞RAFTAR√②" }
  val activeMapLabel =
    when (hud.activeMapId) {
      GameMapId.INDIA -> "INDIA"
      GameMapId.NEXTERA -> "NEXTERA"
    }

  LaunchedEffect(activeModal, showSquadDrawer) {
    if (activeModal == LobbyModalKind.TEAMCODE || activeModal == LobbyModalKind.CHAT_INVITE || showSquadDrawer) {
      onActivateVoiceBridge()
    }
  }

  LaunchedEffect(voiceState.incomingInvite, outOfMatchVibration) {
    if (voiceState.incomingInvite != null && outOfMatchVibration) {
      haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }
  }

  Box(modifier = modifier.fillMaxSize()) {
    // 1. Open center 3D stage with subtle edge vignette and drag-to-spin orbit
    val isDynamicLobby = lobbyStyle == "Dynamic"
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.horizontalGradient(
              0.0f to (if (isDynamicLobby) Color(0xFF0C1829) else ViceVoid).copy(alpha = 0.56f),
              0.24f to Color.Transparent,
              0.76f to Color.Transparent,
              1.0f to (if (isDynamicLobby) Color(0xFF1F1228) else ViceVoid).copy(alpha = 0.58f),
            )
          )
          .background(
            Brush.verticalGradient(
              0.0f to Color(0x880B0F1A),
              0.16f to Color.Transparent,
              0.82f to Color.Transparent,
              1.0f to Color(0x990A0E17),
            )
          )
          .pointerInput(Unit) {
            detectDragGestures { change, dragAmount ->
              change.consume()
              onRotateHero(dragAmount.x)
            }
          }
    )

    // 2. Clean wireframe-matched Lobby HUD
    BoxWithConstraints(
      modifier =
        Modifier.fillMaxSize()
          .let { m -> if (notchScreenEnabled) m.windowInsetsPadding(WindowInsets.safeDrawing) else m }
    ) {
      val s = remember(maxWidth, maxHeight, hudScaleMultiplier) {
        LobbyScaleSpec(maxWidth.value, maxHeight.value, hudScaleMultiplier)
      }

      Box(modifier = Modifier.fillMaxSize().padding(horizontal = s.padH, vertical = s.padV)) {
        // -----------------------------------------------------------
        // TOP BAR: Profile              Coins  Gems  ⚙
        // -----------------------------------------------------------
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier =
            Modifier.align(Alignment.TopCenter)
              .fillMaxWidth()
              .height(s.headerHeight),
        ) {
          // Top-Left: Profile Pill
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .height(s.headerHeight)
                .clip(RoundedCornerShape(10.dp))
                .background(
                  Brush.horizontalGradient(listOf(Color(0xD8121826), Color(0x9E192236)))
                )
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                .clickable(onClick = onOpenProfile)
                .padding(start = 4.dp, end = 10.dp)
                .testTag("lobby_profile_plate"),
          ) {
            ProfileHeartAvatar(levelText = "63", size = s.avatarSize)
            Column(verticalArrangement = Arrangement.Center) {
              Text(
                text = displayName,
                fontFamily = BodyFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = s.nameSp,
                lineHeight = s.nameSp,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "LVL 63 · ${selectedMode.title}",
                fontFamily = TacticalCondensedFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = s.microSp,
                lineHeight = s.microSp,
                letterSpacing = 0.6.sp,
                color = ElectricCyan.copy(alpha = 0.90f),
              )
            }
            HeroicWingEmblem(modifier = Modifier.size(if (s.compact) 18.dp else 22.dp))
          }

          // Top-Right: Coins | Gems | Settings ⚙
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            if (networkOptimization) {
              Text(
                text = "OPT",
                fontFamily = TacticalCondensedFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 9.sp,
                color = Color(0xFF0E161E),
                modifier =
                  Modifier.clip(RoundedCornerShape(4.dp))
                    .background(PalmMint)
                    .padding(horizontal = 5.dp, vertical = 2.dp)
                    .testTag("lobby_net_opt_badge"),
              )
            }

            // Coins chip
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .height(if (s.compact) 32.dp else 36.dp)
                  .clip(RoundedCornerShape(8.dp))
                  .background(Color(0xC8111724))
                  .border(0.9.dp, FFGoldBright.copy(alpha = 0.36f), RoundedCornerShape(8.dp))
                  .clickable { activeModal = LobbyModalKind.STORE }
                  .padding(horizontal = 9.dp)
                  .testTag("lobby_coins_chip"),
            ) {
              GoldFCoinIcon(modifier = Modifier.size(if (s.compact) 16.dp else 18.dp))
              Text(
                text = "${hud.playerCash}",
                fontFamily = TacticalCondensedFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = s.chipSp,
                color = TextPrimary,
              )
            }

            // Gems chip
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .height(if (s.compact) 32.dp else 36.dp)
                  .clip(RoundedCornerShape(8.dp))
                  .background(Color(0xC8111724))
                  .border(0.9.dp, FFCyanDiamond.copy(alpha = 0.42f), RoundedCornerShape(8.dp))
                  .clickable { activeModal = LobbyModalKind.STORE }
                  .padding(horizontal = 9.dp)
                  .testTag("lobby_gems_chip"),
            ) {
              BlueDiamondIcon(modifier = Modifier.size(if (s.compact) 16.dp else 18.dp))
              Text(
                text = "$diamondsCount+",
                fontFamily = TacticalCondensedFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = s.chipSp,
                color = TextPrimary,
              )
            }

            // Settings Gear (48.dp touch target)
            IconButton(
              onClick = onOpenHudSettings,
              modifier =
                Modifier.clip(RoundedCornerShape(10.dp))
                  .background(Color(0xC8111724))
                  .border(0.9.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
                  .testTag("lobby_hud_settings_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = "Settings",
                tint = Color(0xFFEAF0F8),
                modifier = Modifier.size(21.dp),
              )
            }
          }
        }

        // Top-Center contextual alert / incoming squad invite (hidden when idle to stay clean)
        val incoming = voiceState.incomingInvite
        val transientBanner =
          spectateToast
            ?: hud.lastHitBanner
            ?: if (postMatchRecommendationBanner != null && (recommendFriendsAfterMatches || recommendTeamsAfterMatches)) {
              postMatchRecommendationBanner
            } else {
              null
            }
        if ((incoming != null && lobbyPopupFriendRequests) || transientBanner != null) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = s.headerHeight + 4.dp),
          ) {
            if (transientBanner != null) {
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.widthIn(min = 120.dp, max = 260.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xD9161B29))
                    .border(0.9.dp, FFBorderGold, RoundedCornerShape(6.dp))
                    .clickable { spectateToast = null }
                    .padding(horizontal = 12.dp, vertical = 4.dp),
              ) {
                Text(
                  text = transientBanner,
                  fontFamily = TacticalCondensedFontFamily,
                  fontWeight = FontWeight.Bold,
                  fontSize = s.microSp,
                  color = FFGoldBright,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            if (incoming != null && lobbyPopupFriendRequests) {
              SquadInvitePopup(
                invite = incoming,
                onAccept = onAcceptIncomingInvite,
                onDecline = onDeclineIncomingInvite,
              )
            }
          }
        }

        // -----------------------------------------------------------
        // LEFT RAIL: Squad + 4 vertical ◇ diamond slots
        // -----------------------------------------------------------
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(s.diamondGap),
          modifier =
            Modifier.align(Alignment.CenterStart)
              .padding(start = 6.dp, top = s.headerHeight * 0.45f, bottom = s.dockHeight * 0.45f),
        ) {
          // Squad header pill
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(6.dp))
                .clickable {
                  if (outOfMatchVibration) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  showSquadDrawer = !showSquadDrawer
                }
                .padding(horizontal = 6.dp, vertical = 2.dp)
                .testTag("lobby_squad_header"),
          ) {
            Text(
              text = "SQUAD",
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.Black,
              fontSize = s.chipSp,
              letterSpacing = 1.4.sp,
              color = TextPrimary,
            )
            Text(
              text = "$totalSquadCount/4",
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.Bold,
              fontSize = s.microSp,
              color = if (totalSquadCount > 1) PalmMint else ElectricCyan,
            )
          }

          // 4 vertical diamond slots (◇)
          repeat(4) { slotIdx ->
            val member = if (slotIdx == 0) null else hud.lobbySquadMembers.getOrNull(slotIdx - 1)
            val isSelf = slotIdx == 0
            val labelChar =
              when {
                isSelf -> displayName.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "Y"
                member != null -> member.name.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "M"
                else -> null
              }
            SquadDiamondSlot(
              size = s.diamondSize,
              isSelf = isSelf,
              isFilled = isSelf || member != null,
              initial = labelChar,
              onClick = {
                if (outOfMatchVibration) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (isSelf) onOpenProfile() else showSquadDrawer = true
              },
              testTagName = "lobby_squad_diamond_$slotIdx",
            )
          }
        }

        // -----------------------------------------------------------
        // RIGHT COLUMN: [Ranked] / [Quick] / [Training]
        // -----------------------------------------------------------
        Column(
          horizontalAlignment = Alignment.End,
          verticalArrangement = Arrangement.spacedBy(if (s.compact) 8.dp else 10.dp),
          modifier =
            Modifier.align(Alignment.CenterEnd)
              .padding(bottom = s.deployHeight * 0.45f),
        ) {
          LobbyModeCard(
            title = "RANKED",
            subtitle = activeMapLabel,
            icon = Icons.Filled.EmojiEvents,
            accent = FFGoldBright,
            selected = selectedMode == LobbyMatchMode.RANKED,
            width = s.modeWidth,
            height = s.modeHeight,
            titleSp = s.modeSp,
            subSp = s.microSp,
            showMapChip = true,
            onClick = {
              if (outOfMatchVibration) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              if (selectedMode == LobbyMatchMode.RANKED) {
                showMapPicker = true
              } else {
                selectedMode = LobbyMatchMode.RANKED
              }
            },
            onMapAction = {
              if (outOfMatchVibration) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              showMapPicker = true
            },
            testTagName = "lobby_mode_ranked",
          )

          LobbyModeCard(
            title = "QUICK",
            subtitle = "FAST DROP",
            icon = Icons.Filled.Bolt,
            accent = ElectricCyan,
            selected = selectedMode == LobbyMatchMode.QUICK,
            width = s.modeWidth,
            height = s.modeHeight,
            titleSp = s.modeSp,
            subSp = s.microSp,
            showMapChip = false,
            onClick = {
              if (outOfMatchVibration) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              selectedMode = LobbyMatchMode.QUICK
            },
            testTagName = "lobby_mode_quick",
          )

          LobbyModeCard(
            title = "TRAINING",
            subtitle = "FREE RANGE",
            icon = Icons.Filled.GpsFixed,
            accent = PalmMint,
            selected = selectedMode == LobbyMatchMode.TRAINING,
            width = s.modeWidth,
            height = s.modeHeight,
            titleSp = s.modeSp,
            subSp = s.microSp,
            showMapChip = false,
            onClick = {
              if (outOfMatchVibration) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              selectedMode = LobbyMatchMode.TRAINING
            },
            testTagName = "lobby_mode_training",
          )
        }

        // -----------------------------------------------------------
        // BOTTOM-LEFT: [dock: 5 icons]
        // -----------------------------------------------------------
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(2.dp),
          modifier =
            Modifier.align(Alignment.BottomStart)
              .height(s.dockHeight)
              .clip(RoundedCornerShape(12.dp))
              .background(
                Brush.horizontalGradient(listOf(Color(0xDC101624), Color(0xCC161E30), Color(0xDC101624)))
              )
              .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
              .padding(horizontal = 6.dp),
        ) {
          LobbyIconDockItem(
            label = "VAULT",
            iconSize = s.dockIconSize,
            labelSp = s.microSp,
            onClick = onOpenStyleShop,
            testTagName = "lobby_vault_button",
            icon = Icons.Filled.Inventory2,
          )
          LobbyDockSeparator()
          LobbyIconDockItem(
            label = "GUNS",
            iconSize = s.dockIconSize,
            labelSp = s.microSp,
            onClick = onOpenGunShop,
            testTagName = "lobby_weapon_shop_button",
            customIcon = { WeaponPistolSilhouetteIcon(modifier = Modifier.size(s.dockIconSize)) },
          )
          LobbyDockSeparator()
          LobbyIconDockItem(
            label = "HERO",
            iconSize = s.dockIconSize,
            labelSp = s.microSp,
            onClick = { activeModal = LobbyModalKind.PRESET },
            testTagName = "lobby_character_button",
            icon = Icons.Filled.Person,
          )
          LobbyDockSeparator()
          LobbyIconDockItem(
            label = "EMOTE",
            iconSize = s.dockIconSize,
            labelSp = s.microSp,
            onClick = { activeModal = LobbyModalKind.EMOTE },
            testTagName = "lobby_emote_button",
            icon = Icons.Filled.EmojiPeople,
          )
          LobbyDockSeparator()
          LobbyIconDockItem(
            label = "STORE",
            iconSize = s.dockIconSize,
            labelSp = s.microSp,
            onClick = { activeModal = LobbyModalKind.STORE },
            testTagName = "lobby_store_button",
            icon = Icons.Filled.ShoppingCart,
          )
        }

        // -----------------------------------------------------------
        // BOTTOM-RIGHT: [DEPLOY]
        // -----------------------------------------------------------
        LobbyDeployButton(
          label = if (totalSquadCount > 1) "DEPLOY ($totalSquadCount)" else "DEPLOY",
          width = s.deployWidth,
          height = s.deployHeight,
          textSp = s.deploySp,
          onClick = {
            if (outOfMatchVibration) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onStartMatch()
          },
          modifier = Modifier.align(Alignment.BottomEnd),
        )

        // -----------------------------------------------------------
        // SLIDE-IN SQUAD / FRIENDS DRAWER (opened by tapping Squad or ◇ slot)
        // -----------------------------------------------------------
        AnimatedVisibility(
          visible = showSquadDrawer,
          enter = slideInHorizontally(initialOffsetX = { -it / 2 }) + fadeIn(),
          exit = slideOutHorizontally(targetOffsetX = { -it / 2 }) + fadeOut(),
          modifier = Modifier.align(Alignment.CenterStart).padding(top = s.headerHeight + 6.dp, bottom = s.dockHeight + 6.dp),
        ) {
          Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            FreeFireFriendsPanel(
              expanded = true,
              panelWidth = if (s.compact) 180.dp else 210.dp,
              compact = s.compact,
              hud = hud,
              voiceState = voiceState,
              onToggleExpand = { showSquadDrawer = false },
              onRemotePeerIdChange = onRemotePeerIdChange,
              onInvitePeerById = onInvitePeerById,
              onInviteAiBuddy = onInviteAiBuddy,
              onRemoveSquadMember = onRemoveSquadMember,
              onOpenTeamcode = {
                showSquadDrawer = false
                activeModal = LobbyModalKind.TEAMCODE
              },
              onOpenLeaderboard = {
                showSquadDrawer = false
                activeModal = LobbyModalKind.LEADERBOARD
              },
              onSpectateFriend = { friendName ->
                spectateToast =
                  "SPECTATING $friendName · YOUR SPECTATE: ${if (allowFriendsToSpectate) "ON" else "OFF"}"
              },
              friendRecommendationViaFriendsSystem = friendRecommendationViaFriendsSystem,
              teamUpRecommendation = teamUpRecommendation,
              offlineFriendNotification = pushOfflineFriendNotification,
              outOfMatchVibration = outOfMatchVibration,
            )
            IconButton(
              onClick = { showSquadDrawer = false },
              modifier =
                Modifier.clip(CircleShape)
                  .background(Color(0xD8121826))
                  .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                  .testTag("lobby_squad_drawer_close"),
            ) {
              Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = stringResource(R.string.action_close),
                tint = TextPrimary,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }
    }

    // 3. Existing Feature Modals (Store, Preset, Emote, Teamcode, Leaderboard, etc.)
    FreeFireLobbyModalHost(
      activeModal = activeModal,
      hud = hud,
      voiceState = voiceState,
      permanentPlayerCode = permanentPlayerCode,
      accountDisplayName = accountDisplayName,
      diamondsCount = diamondsCount,
      luckRoyaleLastReward = luckRoyaleLastReward,
      downloadedPacksPercent = downloadedPacksPercent,
      onSpinLuckRoyale = {
        val rewards =
          listOf(
            "Won: Crimson SCAR Token ×5!",
            "Won: 500 Bonus Gold Voucher!",
            "Won: FFWS Golden Backpack Skin!",
            "Won: +1 Diamond Bonus!",
          )
        val picked = rewards.random()
        if (picked.contains("Diamond")) diamondsCount += 1
        luckRoyaleLastReward = picked
      },
      onDownloadPack = { downloadedPacksPercent = 100 },
      onOpenGunShop = onOpenGunShop,
      onOpenStyleShop = onOpenStyleShop,
      onSelectHeroModel = onSelectHeroModel,
      onTriggerEmote = onTriggerEmote,
      onCycleHeroPreset = onCycleHeroPreset,
      onCycleWeapon = onCycleWeapon,
      onRemotePeerIdChange = onRemotePeerIdChange,
      onInvitePeerById = onInvitePeerById,
      outOfMatchVibration = outOfMatchVibration,
      pushDiamondMembership = pushDiamondMembership,
      pushOfflineFriendNotification = pushOfflineFriendNotification,
      pushVeteranReturnNotificationToFriends = pushVeteranReturnNotificationToFriends,
      recommendFriendsAfterMatches = recommendFriendsAfterMatches,
      recommendTeamsAfterMatches = recommendTeamsAfterMatches,
      postMatchRecommendationBanner = postMatchRecommendationBanner,
      onAcceptIncomingInvite = onAcceptIncomingInvite,
      onDeclineIncomingInvite = onDeclineIncomingInvite,
      onInviteAiBuddy = onInviteAiBuddy,
      onDismiss = { activeModal = LobbyModalKind.NONE },
    )

    // 4. Interactive Map & Drop Zone Selector Modal
    AnimatedVisibility(
      visible = showMapPicker,
      enter = fadeIn(),
      exit = fadeOut(),
    ) {
      LobbyMapPickerModal(
        hud = hud,
        onSelectMap = { mapId ->
          if (outOfMatchVibration) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onSelectMap(mapId)
        },
        onSelectNexteraDropZone = { zone ->
          if (outOfMatchVibration) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onSelectNexteraDropZone(zone)
        },
        onSelectIndiaDropZone = { zone ->
          if (outOfMatchVibration) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onSelectIndiaDropZone(zone)
        },
        onDismiss = { showMapPicker = false },
      )
    }
  }
}

@Composable
private fun SquadDiamondSlot(
  size: Dp,
  isSelf: Boolean,
  isFilled: Boolean,
  initial: String?,
  onClick: () -> Unit,
  testTagName: String,
) {
  val borderColor =
    when {
      isSelf -> FFGoldBright.copy(alpha = 0.92f)
      isFilled -> PalmMint.copy(alpha = 0.92f)
      else -> Color.White.copy(alpha = 0.34f)
    }
  val fillBrush =
    when {
      isSelf -> Brush.linearGradient(listOf(Color(0xE630220A), Color(0xE6141A29)))
      isFilled -> Brush.linearGradient(listOf(Color(0xE6103630), Color(0xE6101B29)))
      else -> Brush.linearGradient(listOf(Color(0x88101624), Color(0x55101624)))
    }

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.minimumInteractiveComponentSize()
        .size(size)
        .clickable(onClick = onClick)
        .testTag(testTagName),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.size(size * 0.80f)
          .rotate(45f)
          .clip(RoundedCornerShape(4.dp))
          .background(fillBrush)
          .border(if (isFilled) 1.5.dp else 1.1.dp, borderColor, RoundedCornerShape(4.dp)),
    ) {
      // Counter-rotate inner content so glyph stays upright
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.rotate(-45f),
      ) {
        if (initial != null) {
          Text(
            text = initial,
            fontFamily = TacticalCondensedFontFamily,
            fontWeight = FontWeight.Black,
            fontSize = (size.value * 0.36f).coerceIn(10f, 14f).sp,
            color = if (isSelf) FFGoldBright else PalmMint,
          )
        } else {
          Icon(
            imageVector = Icons.Filled.Add,
            contentDescription = "Invite Squadmate",
            tint = Color.White.copy(alpha = 0.62f),
            modifier = Modifier.size((size.value * 0.42f).coerceIn(12f, 16f).dp),
          )
        }
      }
    }
  }
}

@Composable
private fun LobbyModeCard(
  title: String,
  subtitle: String,
  icon: ImageVector,
  accent: Color,
  selected: Boolean,
  width: Dp,
  height: Dp,
  titleSp: TextUnit,
  subSp: TextUnit,
  showMapChip: Boolean,
  onClick: () -> Unit,
  onMapAction: (() -> Unit)? = null,
  testTagName: String,
) {
  val borderCol by animateColorAsState(
    targetValue = if (selected) accent else Color.White.copy(alpha = 0.14f),
    animationSpec = spring(stiffness = 500f),
    label = "mode_border",
  )
  val bgStart by animateColorAsState(
    targetValue = if (selected) Color(0xEC1B2438) else Color(0xB8101624),
    animationSpec = spring(stiffness = 500f),
    label = "mode_bg",
  )

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.width(width)
        .height(height)
        .clip(RoundedCornerShape(8.dp))
        .background(
          Brush.horizontalGradient(
            listOf(bgStart, if (selected) accent.copy(alpha = 0.18f) else Color(0xA6101624))
          )
        )
        .border(if (selected) 1.4.dp else 0.9.dp, borderCol, RoundedCornerShape(8.dp))
        .clickable(onClick = onClick)
        .testTag(testTagName),
  ) {
    // Active left accent bar
    Box(
      modifier =
        Modifier.width(if (selected) 4.dp else 0.dp)
          .height(height * 0.65f)
          .clip(RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
          .background(accent)
    )
    Spacer(Modifier.width(if (selected) 9.dp else 12.dp))
    Icon(
      imageVector = icon,
      contentDescription = title,
      tint = if (selected) accent else Color(0xFFB8C4D8),
      modifier = Modifier.size(19.dp),
    )
    Spacer(Modifier.width(9.dp))
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
      Text(
        text = title,
        fontFamily = TacticalCondensedFontFamily,
        fontWeight = FontWeight.Black,
        fontStyle = FontStyle.Italic,
        fontSize = titleSp,
        lineHeight = titleSp,
        letterSpacing = 0.8.sp,
        color = if (selected) TextPrimary else Color(0xFFD5DDEA),
        maxLines = 1,
      )
      Text(
        text = subtitle,
        fontFamily = TacticalCondensedFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = subSp,
        lineHeight = subSp,
        letterSpacing = 0.5.sp,
        color = if (selected) accent else TextSecondary.copy(alpha = 0.78f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    if (showMapChip && onMapAction != null) {
      IconButton(
        onClick = onMapAction,
        modifier = Modifier.testTag("cycle_drop_zone_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.Map,
          contentDescription = "Select Map",
          tint = if (selected) accent else Color(0xFFC5D0E4),
          modifier = Modifier.size(18.dp),
        )
      }
    } else {
      Spacer(Modifier.width(10.dp))
    }
  }
}

@Composable
private fun LobbyIconDockItem(
  label: String,
  iconSize: Dp,
  labelSp: TextUnit,
  onClick: () -> Unit,
  testTagName: String,
  icon: ImageVector? = null,
  customIcon: (@Composable () -> Unit)? = null,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
    modifier =
      Modifier.minimumInteractiveComponentSize()
        .widthIn(min = 50.dp)
        .clip(RoundedCornerShape(8.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 6.dp, vertical = 4.dp)
        .testTag(testTagName),
  ) {
    if (customIcon != null) {
      customIcon()
    } else if (icon != null) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = Color(0xFFEAF0F8),
        modifier = Modifier.size(iconSize),
      )
    }
    Spacer(Modifier.height(2.dp))
    Text(
      text = label,
      fontFamily = TacticalCondensedFontFamily,
      fontWeight = FontWeight.Bold,
      fontSize = labelSp,
      lineHeight = labelSp,
      letterSpacing = 0.4.sp,
      color = Color(0xFFD5DDEA),
      maxLines = 1,
    )
  }
}

@Composable
private fun LobbyDockSeparator() {
  Box(
    modifier =
      Modifier.width(1.dp)
        .height(22.dp)
        .background(Color.White.copy(alpha = 0.14f))
  )
}

@Composable
private fun LobbyDeployButton(
  label: String,
  width: Dp,
  height: Dp,
  textSp: TextUnit,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .width(width)
        .height(height)
        .clip(RoundedCornerShape(10.dp))
        .background(
          Brush.horizontalGradient(
            listOf(Color(0xFFFF9800), FFGoldBright, Color(0xFFFFDD57), Color(0xFFFFA000))
          )
        )
        .border(1.5.dp, Color(0xFFFFF6C8), RoundedCornerShape(10.dp))
        .clickable(onClick = onClick)
        .testTag("play_button"),
  ) {
    // Diagonal metallic highlight slash
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      val slash =
        Path().apply {
          moveTo(w * 0.16f, 0f)
          lineTo(w * 0.30f, 0f)
          lineTo(w * 0.18f, h)
          lineTo(w * 0.04f, h)
          close()
        }
      drawPath(slash, color = Color(0x30FFFFFF))
      drawLine(
        color = Color(0x455C3200),
        start = Offset(0f, h - 1.5f),
        end = Offset(w, h - 1.5f),
        strokeWidth = 3f,
      )
    }
    Text(
      text = label,
      fontFamily = TacticalCondensedFontFamily,
      fontWeight = FontWeight.Black,
      fontStyle = FontStyle.Italic,
      fontSize = textSp,
      letterSpacing = 2.sp,
      color = Color(0xFF231500),
    )
  }
}

@Composable
private fun WeaponPistolSilhouetteIcon(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val pistol =
      Path().apply {
        moveTo(w * 0.14f, h * 0.28f)
        lineTo(w * 0.88f, h * 0.28f)
        lineTo(w * 0.88f, h * 0.48f)
        lineTo(w * 0.44f, h * 0.48f)
        lineTo(w * 0.34f, h * 0.82f)
        lineTo(w * 0.14f, h * 0.82f)
        lineTo(w * 0.24f, h * 0.48f)
        lineTo(w * 0.14f, h * 0.48f)
        close()
      }
    drawPath(pistol, color = Color(0xFFEAF0F8))
    drawCircle(Color(0xFF151924), radius = w * 0.05f, center = Offset(w * 0.46f, h * 0.56f))
  }
}
