package com.example.ui.hud

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.EmojiPeople
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.game.state.CityMiniDropZone
import com.example.game.state.EmoteType
import com.example.game.state.GameMapId
import com.example.game.state.HeroCharacterModel
import com.example.game.state.HudSnapshot
import com.example.game.state.IndiaDropZone
import com.example.game.state.LobbyDropZone
import com.example.game.voice.VoiceChatUiState
import com.example.ui.theme.PalmMint
import com.example.ui.theme.TacticalCondensedFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ViceVoid

private class LobbyScaleSpec(vw: Float, vh: Float, private val userScale: Float = 1f) {
  val compact: Boolean = vh <= 500f || vw <= 950f
  private val factor = (if (compact) 0.88f else 1.0f) * userScale

  private fun clampDp(v: Float, min: Float, max: Float): Dp =
    (v * factor).coerceIn(min * userScale.coerceIn(0.6f, 1.5f), max * userScale.coerceIn(0.6f, 1.5f)).dp

  private fun clampSp(v: Float, min: Float, max: Float): TextUnit =
    (v * factor).coerceIn(min * userScale.coerceIn(0.65f, 1.45f), max * userScale.coerceIn(0.65f, 1.45f)).sp

  val padH: Dp = clampDp(vw * 0.008f, 4f, 8f)
  val padV: Dp = clampDp(vh * 0.008f, 3f, 6f)

  val headerHeight: Dp = clampDp(vh * 0.072f, 24f, 30f)
  val avatarSize: Dp = clampDp(vh * 0.062f, 20f, 26f)

  val leftRailWidth: Dp = clampDp(vw * 0.130f, 88f, 114f)
  val leftItemHeight: Dp = clampDp(vh * 0.068f, 22f, 27f)
  val leftItemGap: Dp = clampDp(vh * 0.012f, 3f, 5f)
  val leftIconSize: Dp = clampDp(vh * 0.034f, 11f, 14f)

  val rightPanelWidth: Dp = clampDp(vw * 0.215f, 146f, 186f)
  val modeCardHeight: Dp = clampDp(vh * 0.078f, 26f, 32f)
  val startBtnHeight: Dp = clampDp(vh * 0.092f, 31f, 38f)

  val bottomBarHeight: Dp = clampDp(vh * 0.078f, 26f, 32f)
  val bottomIconSize: Dp = clampDp(vh * 0.036f, 12f, 15f)

  val labelSp: TextUnit = clampSp(vh * 0.024f, 8.2f, 10.2f)
  val microSp: TextUnit = clampSp(vh * 0.019f, 6.8f, 8.2f)
  val startSp: TextUnit = clampSp(vh * 0.036f, 12.5f, 15.5f)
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
  onSelectCityMiniDropZone: (CityMiniDropZone) -> Unit = {},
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
  val batteryPercent = rememberDeviceBatteryPercent()

  var showInviteRail by remember { mutableStateOf(true) }
  var showMapPicker by remember { mutableStateOf(false) }
  var activeModal by remember { mutableStateOf(LobbyModalKind.NONE) }
  var diamondsCount by remember { mutableIntStateOf(2) }
  var luckRoyaleLastReward by remember { mutableStateOf<String?>(null) }
  var downloadedPacksPercent by remember { mutableIntStateOf(100) }
  var spectateToast by remember { mutableStateOf<String?>(null) }

  val totalSquadCount = 1 + hud.lobbySquadMembers.size
  val displayName = accountDisplayName.ifBlank { "NS☞RAFTAR√②" }

  LaunchedEffect(activeModal) {
    if (activeModal == LobbyModalKind.TEAMCODE || activeModal == LobbyModalKind.CHAT_INVITE) {
      onActivateVoiceBridge()
    }
  }

  LaunchedEffect(voiceState.incomingInvite, outOfMatchVibration) {
    if (voiceState.incomingInvite != null && outOfMatchVibration) {
      haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }
  }

  Box(modifier = modifier.fillMaxSize()) {
    // 1. Center drag-to-spin 3D Hero stage (unchanged 3D camera orbit)
    val isDynamicLobby = lobbyStyle == "Dynamic"
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.horizontalGradient(
              0.0f to (if (isDynamicLobby) Color(0xFF102038) else ViceVoid).copy(alpha = if (isDynamicLobby) 0.48f else 0.42f),
              0.16f to Color.Transparent,
              0.84f to Color.Transparent,
              1.0f to (if (isDynamicLobby) Color(0xFF281726) else ViceVoid).copy(alpha = if (isDynamicLobby) 0.52f else 0.46f),
            )
          )
          .pointerInput(Unit) {
            detectDragGestures { change, dragAmount ->
              change.consume()
              onRotateHero(dragAmount.x)
            }
          }
    )

    // 2. Responsive Free Fire Lobby Frame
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
        // TOP HEADER BAR: Profile + Gold + Diamonds + Rank + Mail/Settings/Wifi/Battery
        // -----------------------------------------------------------
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier =
            Modifier.align(Alignment.TopCenter)
              .fillMaxWidth()
              .height(s.headerHeight)
              .background(
                Brush.verticalGradient(listOf(Color(0xD90E111B), Color(0x99121726), Color.Transparent))
              ),
        ) {
          // Top-Left cluster: Profile -> Gold -> Diamonds -> Rank 1 -> Card -> Download
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (s.compact) 6.dp else 10.dp),
          ) {
            // Profile Bar
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
              modifier =
                Modifier.height(s.headerHeight)
                  .clip(RoundedCornerShape(4.dp))
                  .background(
                    Brush.horizontalGradient(listOf(Color(0xEE181D2B), Color(0x88141824)))
                  )
                  .clickable(onClick = onOpenProfile)
                  .padding(end = 6.dp)
                  .testTag("lobby_profile_plate"),
            ) {
              ProfileHeartAvatar(levelText = "63", size = s.avatarSize)
              Text(
                text = displayName,
                fontWeight = FontWeight.Bold,
                fontSize = s.labelSp,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              HeroicWingEmblem(modifier = Modifier.size(if (s.compact) 15.dp else 18.dp))
            }

            // Gold Coins ("F" + cash)
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(3.dp),
              modifier = Modifier.clickable { activeModal = LobbyModalKind.STORE },
            ) {
              GoldFCoinIcon(modifier = Modifier.size(if (s.compact) 13.dp else 15.dp))
              Text(
                text = "${hud.playerCash}",
                fontFamily = TacticalCondensedFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = s.labelSp,
                color = TextPrimary,
              )
            }

            // Diamonds ("2+")
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(3.dp),
              modifier = Modifier.clickable { activeModal = LobbyModalKind.STORE },
            ) {
              BlueDiamondIcon(modifier = Modifier.size(if (s.compact) 13.dp else 15.dp))
              Text(
                text = "$diamondsCount+",
                fontFamily = TacticalCondensedFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = s.labelSp,
                color = TextPrimary,
              )
            }

            CrownTierOneIcon(modifier = Modifier.size(if (s.compact) 15.dp else 18.dp))
            MembershipCardIcon(modifier = Modifier.size(if (s.compact) 16.dp else 19.dp))

            // Top Download + Gift dot
            Box(
              modifier =
                Modifier.size(if (s.compact) 19.dp else 22.dp)
                  .clickable { activeModal = LobbyModalKind.DOWNLOAD }
                  .testTag("lobby_top_download_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.CloudDownload,
                contentDescription = "Download center",
                tint = Color.White,
                modifier = Modifier.align(Alignment.Center).size(if (s.compact) 15.dp else 17.dp),
              )
              Box(
                modifier =
                  Modifier.align(Alignment.TopEnd)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(FFAmberOrange)
              )
            }
          }

          // Top-Right cluster: FREE FIRE INDIA + Guild + Friends + Mail + Settings + Wifi + Battery
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (s.compact) 6.dp else 8.dp),
          ) {
            FreeFireIndiaLogo(compact = s.compact)

            Icon(
              imageVector = Icons.Filled.Shield,
              contentDescription = "Guild",
              tint = Color(0xFFD5DCE8),
              modifier =
                Modifier.size(if (s.compact) 14.dp else 16.dp)
                  .clickable { showInviteRail = true },
            )
            Icon(
              imageVector = Icons.Filled.Group,
              contentDescription = "Friends Panel",
              tint = Color(0xFFD5DCE8),
              modifier =
                Modifier.size(if (s.compact) 14.dp else 16.dp)
                  .clickable { showInviteRail = !showInviteRail },
            )
            Icon(
              imageVector = Icons.Filled.Mail,
              contentDescription = "Mailbox",
              tint = Color(0xFFD5DCE8),
              modifier =
                Modifier.size(if (s.compact) 14.dp else 16.dp)
                  .clickable { activeModal = LobbyModalKind.MAIL }
                  .testTag("lobby_mail_button"),
            )
            Icon(
              imageVector = Icons.Filled.Settings,
              contentDescription = "Settings",
              tint = Color(0xFFD5DCE8),
              modifier =
                Modifier.size(if (s.compact) 14.dp else 16.dp)
                  .clickable(onClick = onOpenHudSettings)
                  .testTag("lobby_hud_settings_button"),
            )
            if (networkOptimization) {
              Text(
                text = "OPT",
                fontFamily = TacticalCondensedFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 8.sp,
                color = Color(0xFF0E161E),
                modifier =
                  Modifier.clip(RoundedCornerShape(2.dp))
                    .background(PalmMint)
                    .padding(horizontal = 4.dp, vertical = 1.dp)
                    .testTag("lobby_net_opt_badge"),
              )
            }
            LobbyWifiSignalIcon(modifier = Modifier.size(if (s.compact) 13.dp else 15.dp))
            LobbyBatteryLevelIcon(
              percent = batteryPercent,
              modifier = Modifier.width(if (s.compact) 17.dp else 20.dp).height(if (s.compact) 11.dp else 13.dp),
            )
          }
        }

        // -----------------------------------------------------------
        // TOP-CENTER: Gold-Framed Season Ribbon + Incoming Invite / Alerts
        // -----------------------------------------------------------
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(4.dp),
          modifier = Modifier.align(Alignment.TopCenter).padding(top = s.headerHeight + 2.dp),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.widthIn(min = 138.dp, max = 210.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xD91A1610))
                .border(1.dp, FFBorderGold, RoundedCornerShape(3.dp))
                .clickable { activeModal = LobbyModalKind.EVENTS }
                .padding(horizontal = 10.dp, vertical = 3.dp),
          ) {
            val bannerDefaultText =
              when {
                postMatchRecommendationBanner != null &&
                  (recommendFriendsAfterMatches || recommendTeamsAfterMatches) ->
                  postMatchRecommendationBanner
                displayTeamLeaderLobby && hud.lobbySquadMembers.isNotEmpty() && !displayOwnLobby ->
                  "TEAM LEADER LOBBY · ${hud.lobbySquadMembers.first().name.uppercase()}"
                displayOwnLobby ->
                  "MY LOBBY · ${displayName.uppercase()}"
                collectionSpecialEffects ->
                  "COLLECTION SPECIAL EFFECTS · ${hud.equippedGunSkin.displayName.uppercase()}"
                pushDiamondMembership ->
                  "DIAMOND MEMBERSHIP ACTIVE · DAILY REWARDS READY"
                else -> "SCORE TO HIGHEST LEVEL WITH ANY NEW DIAMONDS"
              }
            Text(
              text = spectateToast ?: hud.lastHitBanner ?: bannerDefaultText,
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.Bold,
              fontSize = s.microSp,
              color = if (hud.lastHitBanner != null) FFGoldBright else Color(0xFFFFE59E),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          val incoming = voiceState.incomingInvite
          if (incoming != null && lobbyPopupFriendRequests) {
            SquadInvitePopup(
              invite = incoming,
              onAccept = onAcceptIncomingInvite,
              onDecline = onDeclineIncomingInvite,
            )
          }
        }

        // -----------------------------------------------------------
        // TOP-LEFT EVENT CAROUSEL: FFWS PRIDE + 18d
        // -----------------------------------------------------------
        FFWSPrideBannerCluster(
          compact = s.compact,
          onOpenEvents = { activeModal = LobbyModalKind.EVENTS },
          modifier = Modifier.align(Alignment.TopStart).padding(top = s.headerHeight + 4.dp),
        )

        // -----------------------------------------------------------
        // LEFT VERTICAL MENU: STORE | LUCK ROYALE | BOOYAH PASS + GOODIES! | MISSIONS | EVENTS + DOWNLOAD
        // -----------------------------------------------------------
        Column(
          verticalArrangement = Arrangement.spacedBy(s.leftItemGap),
          modifier =
            Modifier.align(Alignment.CenterStart)
              .padding(top = s.headerHeight + 26.dp, bottom = s.bottomBarHeight + 20.dp),
        ) {
          LobbyLeftRibbonButton(
            label = "STORE",
            width = s.leftRailWidth,
            height = s.leftItemHeight,
            labelSp = s.labelSp,
            onClick = { activeModal = LobbyModalKind.STORE },
            testTagName = "lobby_store_button",
            iconContent = {
              Icon(
                imageVector = Icons.Filled.ShoppingCart,
                contentDescription = "Store",
                tint = FFGoldBright,
                modifier = Modifier.size(s.leftIconSize),
              )
            },
          )
          LobbyLeftRibbonButton(
            label = "LUCK ROYALE",
            width = s.leftRailWidth,
            height = s.leftItemHeight,
            labelSp = s.labelSp,
            onClick = { activeModal = LobbyModalKind.LUCK_ROYALE },
            testTagName = "lobby_luck_royale_button",
            iconContent = {
              LuckRoyaleCardIcon(modifier = Modifier.size(s.leftIconSize))
            },
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
          ) {
            LobbyLeftRibbonButton(
              label = "BOOYAH PASS",
              width = s.leftRailWidth,
              height = s.leftItemHeight,
              labelSp = s.labelSp,
              onClick = { activeModal = LobbyModalKind.BOOYAH_PASS },
              testTagName = "lobby_booyah_pass_button",
              iconContent = {
                BooyahBEmblemIcon(modifier = Modifier.size(s.leftIconSize))
              },
            )
            BooyahGoodiesTag(
              compact = s.compact,
              onClick = { activeModal = LobbyModalKind.BOOYAH_PASS },
            )
          }
          LobbyLeftRibbonButton(
            label = "MISSIONS",
            width = s.leftRailWidth,
            height = s.leftItemHeight,
            labelSp = s.labelSp,
            onClick = { activeModal = LobbyModalKind.MISSIONS },
            testTagName = "lobby_missions_button",
            iconContent = {
              Icon(
                imageVector = Icons.Filled.Checklist,
                contentDescription = "Missions",
                tint = Color(0xFFEAF0F8),
                modifier = Modifier.size(s.leftIconSize),
              )
            },
          )
          LobbyLeftRibbonButton(
            label = "EVENTS",
            width = s.leftRailWidth,
            height = s.leftItemHeight,
            labelSp = s.labelSp,
            onClick = { activeModal = LobbyModalKind.EVENTS },
            testTagName = "lobby_events_button",
            iconContent = {
              Icon(
                imageVector = Icons.Filled.MarkEmailUnread,
                contentDescription = "Events",
                tint = Color(0xFFEAF0F8),
                modifier = Modifier.size(s.leftIconSize),
              )
            },
          )

          // Download icon + DOWNLOAD caption below Events
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier =
              Modifier.padding(start = s.leftRailWidth * 0.62f, top = 2.dp)
                .clickable { activeModal = LobbyModalKind.DOWNLOAD }
                .testTag("lobby_left_download_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.CloudDownload,
              contentDescription = "Download Packs",
              tint = Color(0xFFF3F6FA),
              modifier = Modifier.size(if (s.compact) 14.dp else 16.dp),
            )
            Text(
              text = "DOWNLOAD",
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.Bold,
              fontSize = 7.sp,
              lineHeight = 7.sp,
              color = Color(0xFFEAF0F8),
            )
          }
        }

        // -----------------------------------------------------------
        // BOTTOM-LEFT: Chat Strip ("| d] Bɪʜᴀʀɪ_ZØD: Team Inv") + Dock (NS | VAULT | WEAPON | PRESET | LAB)
        // -----------------------------------------------------------
        Column(
          verticalArrangement = Arrangement.spacedBy(4.dp),
          modifier = Modifier.align(Alignment.BottomStart),
        ) {
          // Chat Preview Strip (gated by Chat Bubble setting)
          if (chatBubbleEnabled) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
              modifier =
                Modifier.clip(RoundedCornerShape(3.dp))
                  .background(Color(0x99121622))
                  .clickable { activeModal = LobbyModalKind.CHAT_INVITE }
                  .padding(horizontal = 6.dp, vertical = 2.5.dp)
                  .testTag("lobby_chat_preview_bar"),
            ) {
              Icon(Icons.Filled.Campaign, contentDescription = null, tint = Color(0xFFD6DCE8), modifier = Modifier.size(11.dp))
              Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, tint = Color(0xFFD6DCE8), modifier = Modifier.size(11.dp))
              val lobbyInvite = voiceState.incomingInvite
              Text(
                text =
                  when {
                    hud.lobbySquadMembers.isNotEmpty() -> "| Squad: ${hud.lobbySquadMembers.joinToString(", ") { it.name }}"
                    lobbyInvite != null -> "| Request: ${lobbyInvite.senderName}"
                    else -> "| d] Bɪʜᴀʀɪ_ZØD: Team Inv"
                  },
                fontSize = s.microSp,
                fontWeight = FontWeight.Medium,
                color = if (hud.lobbySquadMembers.isNotEmpty()) PalmMint else Color(0xFFE4E9F2),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          // Bottom Navigation Bar: NS | VAULT | WEAPON | PRESET | LAB
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.height(s.bottomBarHeight)
                .clip(RoundedCornerShape(4.dp))
                .background(
                  Brush.horizontalGradient(listOf(Color(0xE6141926), Color(0xCC1B2234), Color(0x88141926)))
                )
                .border(0.8.dp, Color(0x33FFFFFF), RoundedCornerShape(4.dp))
                .padding(horizontal = 4.dp),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(s.bottomBarHeight - 2.dp)
                  .clickable(onClick = onOpenProfile)
                  .padding(4.dp)
                  .testTag("lobby_ns_emblem_button"),
            ) {
              NsEmblemIcon(modifier = Modifier.fillMaxSize())
            }
            LobbyDockDivider()
            LobbyDockButton(
              icon = Icons.Filled.Inventory2,
              label = "VAULT",
              iconSize = s.bottomIconSize,
              labelSp = s.labelSp,
              onClick = onOpenStyleShop,
              testTagName = "lobby_vault_button",
            )
            LobbyDockDivider()
            LobbyDockButton(
              label = "WEAPON",
              iconSize = s.bottomIconSize,
              labelSp = s.labelSp,
              onClick = onOpenGunShop,
              testTagName = "lobby_weapon_shop_button",
              customIcon = { WeaponPistolSilhouetteIcon(modifier = Modifier.size(s.bottomIconSize)) },
            )
            LobbyDockDivider()
            LobbyDockButton(
              icon = Icons.Filled.Person,
              label = "CHARACTER",
              iconSize = s.bottomIconSize,
              labelSp = s.labelSp,
              onClick = { activeModal = LobbyModalKind.PRESET },
              testTagName = "lobby_character_button",
            )
            LobbyDockDivider()
            LobbyDockButton(
              label = "LAB",
              iconSize = s.bottomIconSize,
              labelSp = s.labelSp,
              onClick = { activeModal = LobbyModalKind.LAB },
              testTagName = "lobby_lab_button",
              customIcon = { LabTriangleIcon(modifier = Modifier.size(s.bottomIconSize)) },
            )
          }
        }

        // -----------------------------------------------------------
        // RIGHT SIDE: 10d Tile (when collapsed) + Floating Squad Circles + Collapsible Friends Rail
        // -----------------------------------------------------------
        if (!showInviteRail) {
          EventCountdownTile(
            daysLabel = "10d",
            accent = FFCyanDiamond,
            size = if (s.compact) 36.dp else 42.dp,
            onClick = { activeModal = LobbyModalKind.EVENTS },
            testTagName = "lobby_event_10d_tile",
            modifier =
              Modifier.align(Alignment.TopEnd)
                .padding(top = s.headerHeight + 6.dp, end = 22.dp),
          )
        }

        Row(
          verticalAlignment = Alignment.Bottom,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier =
            Modifier.align(Alignment.TopEnd)
              .padding(
                top = s.headerHeight + 4.dp,
                bottom = s.modeCardHeight + s.startBtnHeight + 10.dp,
              ),
        ) {
          // Small center-right quick squad & preset circle buttons
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(bottom = 6.dp),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(if (s.compact) 22.dp else 26.dp)
                  .clip(RoundedCornerShape(4.dp))
                  .background(Color(0xCC171B28))
                  .border(0.8.dp, Color(0x55FFFFFF), RoundedCornerShape(4.dp))
                  .clickable { activeModal = LobbyModalKind.TEAMCODE }
                  .testTag("lobby_quick_invite_circle"),
            ) {
              Icon(Icons.Filled.PersonAdd, contentDescription = "Quick Invite", tint = Color.White, modifier = Modifier.size(13.dp))
            }
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .size(if (s.compact) 30.dp else 36.dp)
                  .clip(CircleShape)
                  .background(Color(0xCC171B28))
                  .border(1.2.dp, FFCyanDiamond.copy(alpha = 0.85f), CircleShape)
                  .clickable { activeModal = LobbyModalKind.EMOTE }
                  .testTag("lobby_emote_button"),
            ) {
              Icon(
                Icons.Filled.EmojiPeople,
                contentDescription = stringResource(R.string.action_emote),
                tint = FFCyanDiamond,
                modifier = Modifier.size(16.dp),
              )
            }
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(if (s.compact) 30.dp else 36.dp)
                  .clip(CircleShape)
                  .background(Color(0xCC171B28))
                  .border(1.2.dp, Color(0x99FFFFFF), CircleShape)
                  .clickable { activeModal = LobbyModalKind.PRESET }
                  .testTag("lobby_quick_preset_circle"),
            ) {
              Icon(Icons.Filled.AutoAwesome, contentDescription = "Quick Preset", tint = FFGoldBright, modifier = Modifier.size(16.dp))
            }
          }

          FreeFireFriendsPanel(
            expanded = showInviteRail,
            panelWidth = s.rightPanelWidth,
            compact = s.compact,
            hud = hud,
            voiceState = voiceState,
            onToggleExpand = { showInviteRail = !showInviteRail },
            onRemotePeerIdChange = onRemotePeerIdChange,
            onInvitePeerById = onInvitePeerById,
            onInviteAiBuddy = onInviteAiBuddy,
            onRemoveSquadMember = onRemoveSquadMember,
            onOpenTeamcode = { activeModal = LobbyModalKind.TEAMCODE },
            onOpenLeaderboard = { activeModal = LobbyModalKind.LEADERBOARD },
            onSpectateFriend = { friendName ->
              spectateToast =
                "SPECTATING $friendName · YOUR SPECTATE: ${if (allowFriendsToSpectate) "ON" else "OFF"}"
            },
            friendRecommendationViaFriendsSystem = friendRecommendationViaFriendsSystem,
            teamUpRecommendation = teamUpRecommendation,
            offlineFriendNotification = pushOfflineFriendNotification,
            outOfMatchVibration = outOfMatchVibration,
          )
        }

        // -----------------------------------------------------------
        // BOTTOM-RIGHT LAUNCH DOCK: Cube 3 + BR-RANKED + Golden START
        // -----------------------------------------------------------
        FreeFireStartDock(
          hud = hud,
          totalSquadCount = totalSquadCount,
          dockWidth = s.rightPanelWidth,
          modeCardHeight = s.modeCardHeight,
          startBtnHeight = s.startBtnHeight,
          startSp = s.startSp,
          onOpenCrateStore = { activeModal = LobbyModalKind.STORE },
          onOpenModePicker = {
            if (outOfMatchVibration) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            showMapPicker = true
          },
          onStartMatch = {
            if (outOfMatchVibration) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onStartMatch()
          },
          modifier = Modifier.align(Alignment.BottomEnd),
        )
      }
    }

    // 3. Interactive Feature Modals (Store, Luck Royale, Booyah Pass, Missions, Events, Preset, Lab, Teamcode, Leaderboard)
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
        onSelectCityMiniDropZone = { zone ->
          if (outOfMatchVibration) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onSelectCityMiniDropZone(zone)
        },
        onDismiss = { showMapPicker = false },
      )
    }
  }
}

@Composable
private fun LobbyLeftRibbonButton(
  label: String,
  width: Dp,
  height: Dp,
  labelSp: TextUnit,
  onClick: () -> Unit,
  testTagName: String,
  iconContent: @Composable () -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    modifier =
      Modifier.width(width)
        .height(height)
        .clip(RoundedCornerShape(3.dp))
        .background(
          Brush.horizontalGradient(listOf(Color(0xD9161B29), Color(0x991C2234), Color(0x22101522)))
        )
        .border(0.7.dp, Color(0x38FFFFFF), RoundedCornerShape(3.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 7.dp)
        .testTag(testTagName),
  ) {
    iconContent()
    Text(
      text = label,
      fontFamily = TacticalCondensedFontFamily,
      fontWeight = FontWeight.ExtraBold,
      fontSize = labelSp,
      lineHeight = labelSp,
      color = Color(0xFFF4F7FC),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun LobbyDockButton(
  label: String,
  iconSize: Dp,
  labelSp: TextUnit,
  onClick: () -> Unit,
  testTagName: String,
  icon: ImageVector? = null,
  customIcon: (@Composable () -> Unit)? = null,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
    modifier =
      Modifier.fillMaxHeight()
        .clip(RoundedCornerShape(3.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 8.dp)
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
    Text(
      text = label,
      fontFamily = TacticalCondensedFontFamily,
      fontWeight = FontWeight.ExtraBold,
      fontSize = labelSp,
      color = Color(0xFFF3F6FB),
      maxLines = 1,
    )
  }
}

@Composable
private fun LobbyDockDivider() {
  Box(
    modifier =
      Modifier.width(1.dp)
        .height(14.dp)
        .background(Color.White.copy(alpha = 0.22f))
  )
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
