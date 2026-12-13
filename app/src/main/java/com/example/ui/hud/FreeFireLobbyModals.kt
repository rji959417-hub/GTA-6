package com.example.ui.hud

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.EmojiPeople
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.state.CityMiniDropZone
import com.example.game.state.EmoteType
import com.example.game.state.GameMapId
import com.example.game.state.HeroCharacterModel
import com.example.game.state.HudSnapshot
import com.example.game.state.IndiaDropZone
import com.example.game.state.LobbyDropZone
import com.example.game.voice.VoiceChatUiState
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GoldenHour
import com.example.ui.theme.PalmMint
import com.example.ui.theme.TacticalCondensedFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ViceSurfaceSolid
import com.example.ui.theme.ViceVoid
import kotlinx.coroutines.delay

internal enum class LobbyModalKind {
  NONE,
  STORE,
  LUCK_ROYALE,
  BOOYAH_PASS,
  MISSIONS,
  EVENTS,
  DOWNLOAD,
  PRESET,
  EMOTE,
  LAB,
  TEAMCODE,
  LEADERBOARD,
  PROFILE,
  MAIL,
  CHAT_INVITE,
}

@Composable
internal fun FreeFireLobbyModalHost(
  activeModal: LobbyModalKind,
  hud: HudSnapshot,
  voiceState: VoiceChatUiState,
  permanentPlayerCode: String,
  accountDisplayName: String,
  diamondsCount: Int,
  luckRoyaleLastReward: String?,
  downloadedPacksPercent: Int,
  onSpinLuckRoyale: () -> Unit,
  onDownloadPack: () -> Unit,
  onOpenGunShop: () -> Unit,
  onOpenStyleShop: () -> Unit,
  onSelectHeroModel: (HeroCharacterModel) -> Unit = {},
  onTriggerEmote: (EmoteType) -> Unit = {},
  onCycleHeroPreset: () -> Unit,
  onCycleWeapon: () -> Unit,
  onRemotePeerIdChange: (String) -> Unit,
  onInvitePeerById: (String) -> Unit,
  outOfMatchVibration: Boolean = true,
  pushDiamondMembership: Boolean = true,
  pushOfflineFriendNotification: Boolean = false,
  pushVeteranReturnNotificationToFriends: Boolean = false,
  recommendFriendsAfterMatches: Boolean = true,
  recommendTeamsAfterMatches: Boolean = true,
  postMatchRecommendationBanner: String? = null,
  onAcceptIncomingInvite: () -> Unit = {},
  onDeclineIncomingInvite: () -> Unit = {},
  onInviteAiBuddy: (String, String, Int) -> Unit = { _, _, _ -> },
  onDismiss: () -> Unit,
) {
  if (activeModal == LobbyModalKind.NONE) return

  val haptics = LocalHapticFeedback.current
  val clipboardManager = LocalClipboardManager.current
  var copied by remember(activeModal) { mutableStateOf(false) }

  LaunchedEffect(copied) {
    if (copied) {
      delay(1600)
      copied = false
    }
  }

  val title =
    when (activeModal) {
      LobbyModalKind.STORE -> "FREE FIRE STORE"
      LobbyModalKind.LUCK_ROYALE -> "LUCK ROYALE"
      LobbyModalKind.BOOYAH_PASS -> "BOOYAH PASS · GOODIES!"
      LobbyModalKind.MISSIONS -> "DAILY & RANKED MISSIONS"
      LobbyModalKind.EVENTS -> "FFWS PRIDE · EVENTS"
      LobbyModalKind.DOWNLOAD -> "EXPANSION DOWNLOAD"
      LobbyModalKind.PRESET -> "CHARACTER"
      LobbyModalKind.EMOTE -> "EMOTES & POSES"
      LobbyModalKind.LAB -> "EVO GUN LAB"
      LobbyModalKind.TEAMCODE -> "TEAMCODE & SQUAD JOIN"
      LobbyModalKind.LEADERBOARD -> "BR-RANKED LEADERBOARD"
      LobbyModalKind.PROFILE -> "SURVIVOR PROFILE"
      LobbyModalKind.MAIL -> "MAILBOX & REWARDS"
      LobbyModalKind.CHAT_INVITE -> "WORLD & TEAM INVITES"
      LobbyModalKind.NONE -> ""
    }

  BoxWithConstraints(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.fillMaxSize()
        .background(ViceVoid.copy(alpha = 0.78f))
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .clickable(onClick = onDismiss)
        .padding(10.dp)
        .testTag("freefire_lobby_modal"),
  ) {
    val compact = maxHeight <= 500.dp || maxWidth <= 920.dp
    Column(
      verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp),
      modifier =
        Modifier.widthIn(max = 520.dp)
          .fillMaxWidth()
          .heightIn(max = maxHeight * 0.90f)
          .clip(RoundedCornerShape(10.dp))
          .background(FFDarkPanelSolid)
          .border(1.4.dp, FFBorderGold, RoundedCornerShape(10.dp))
          .clickable(enabled = false) {}
          .verticalScroll(rememberScrollState())
          .padding(if (compact) 12.dp else 16.dp),
    ) {
      // Header bar
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(
            modifier =
              Modifier.width(4.dp)
                .height(18.dp)
                .background(FFGoldBright, RoundedCornerShape(2.dp))
          )
          Text(
            text = title,
            fontFamily = TacticalCondensedFontFamily,
            fontWeight = FontWeight.Black,
            fontSize = if (compact) 16.sp else 19.sp,
            letterSpacing = 0.8.sp,
            color = FFGoldBright,
          )
        }
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(34.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(Color(0xFF1F273B))
              .border(1.dp, FFBorderLight, RoundedCornerShape(6.dp))
              .clickable(onClick = onDismiss)
              .testTag("close_lobby_feature_modal"),
        ) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = "Close modal",
            tint = TextPrimary,
            modifier = Modifier.size(18.dp),
          )
        }
      }

      when (activeModal) {
        LobbyModalKind.STORE -> {
          Text(
            text = "Featured Bundles, Weapons & Vault Gear",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
          )
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            LobbyFeatureTile(
              title = "WEAPON ARMORY",
              subtitle = "${hud.ownedWeapons.size} unlocked · Buy & equip guns",
              badge = "${hud.playerCash} GOLD",
              accent = FFGoldBright,
              onClick = {
                onDismiss()
                onOpenGunShop()
              },
              modifier = Modifier.weight(1f),
            )
            LobbyFeatureTile(
              title = "FASHION VAULT",
              subtitle = "${hud.ownedCloths.size} outfits · Gun & Car skins",
              badge = "$diamondsCount+ DIA",
              accent = FFCyanDiamond,
              onClick = {
                onDismiss()
                onOpenStyleShop()
              },
              modifier = Modifier.weight(1f),
            )
          }
          LobbyFeatureTile(
            title = "FFWS PRIDE SUPPLY CRATE",
            subtitle = "Includes Evo Weapon Tokens + Level 3 Vest Boost",
            badge = "CRATE #3",
            accent = FFAmberOrange,
            onClick = {
              onDismiss()
              onOpenGunShop()
            },
            modifier = Modifier.fillMaxWidth(),
          )
        }

        LobbyModalKind.LUCK_ROYALE -> {
          Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF1A2236))
                .border(1.dp, FFBorderGold, RoundedCornerShape(8.dp))
                .padding(10.dp),
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
              Text(
                text = "FFWS GOLD ROYALE",
                fontFamily = TacticalCondensedFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp,
                color = FFGoldBright,
              )
              Text(
                text = luckRoyaleLastReward ?: "Tap Spin to roll Weapon Skins, Gold & Voucher Rewards",
                style = MaterialTheme.typography.bodySmall,
                color = if (luckRoyaleLastReward != null) PalmMint else TextSecondary,
              )
            }
            Button(
              onClick = {
                if (outOfMatchVibration) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onSpinLuckRoyale()
              },
              colors = ButtonDefaults.buttonColors(containerColor = FFGoldBright, contentColor = ViceVoid),
              shape = RoundedCornerShape(6.dp),
              contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
              modifier = Modifier.testTag("spin_luck_royale_button"),
            ) {
              Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(5.dp))
              Text(
                text = "1 SPIN",
                fontFamily = TacticalCondensedFontFamily,
                fontWeight = FontWeight.Black,
              )
            }
          }
        }

        LobbyModalKind.BOOYAH_PASS -> {
          val passTier = (12 + hud.npcDefeatedCount).coerceAtMost(100)
          LobbyFeatureTile(
            title = "SEASON BOOYAH PASS · LV. $passTier",
            subtitle = "Goodies Track Active · Scorpion Backpack, Gold & FFWS Emote",
            badge = "GOODIES!",
            accent = FFCyanDiamond,
            onClick = {
              onDismiss()
              onOpenStyleShop()
            },
            modifier = Modifier.fillMaxWidth(),
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            LobbyFeatureTile(
              title = "TIER 20 REWARD",
              subtitle = "Scorpio Crimson Banner",
              badge = "CLAIMED",
              accent = PalmMint,
              onClick = onDismiss,
              modifier = Modifier.weight(1f),
            )
            LobbyFeatureTile(
              title = "TIER 50 REWARD",
              subtitle = "SCAR Evo Crate",
              badge = "UNLOCK IN BR",
              accent = FFGoldBright,
              onClick = {
                onDismiss()
                onOpenGunShop()
              },
              modifier = Modifier.weight(1f),
            )
          }
        }

        LobbyModalKind.MISSIONS -> {
          val matchesProgress = if (hud.distanceRunMeters > 0) "1/1" else "0/1"
          val koProgress = "${hud.npcDefeatedCount.coerceAtMost(3)}/3"
          LobbyFeatureTile(
            title = "PLAY 1 BR-RANKED MATCH",
            subtitle = "Drop into Nextera or India 3D Landmark · Progress $matchesProgress",
            badge = "+250 GOLD",
            accent = FFGoldBright,
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
          )
          LobbyFeatureTile(
            title = "ELIMINATE 3 RIVALS",
            subtitle = "Current Takedowns: $koProgress · Equip weapons at Armory",
            badge = koProgress,
            accent = PalmMint,
            onClick = {
              onDismiss()
              onOpenGunShop()
            },
            modifier = Modifier.fillMaxWidth(),
          )
        }

        LobbyModalKind.EVENTS -> {
          LobbyFeatureTile(
            title = "FFWS PRIDE · 18d REMAINING",
            subtitle = "Score to highest level with Cross-Mode Bonus (+554 Rank Shield)",
            badge = "18d LIVE",
            accent = FFHeroicRed,
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
          )
          LobbyFeatureTile(
            title = "SHADOW STRIKE BUNDLE · 10d",
            subtitle = "Limited event cosmetic rotation in Vault & Store",
            badge = "10d",
            accent = FFCyanDiamond,
            onClick = {
              onDismiss()
              onOpenStyleShop()
            },
            modifier = Modifier.fillMaxWidth(),
          )
        }

        LobbyModalKind.DOWNLOAD -> {
          Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF1A2236))
                .border(1.dp, FFCyanDiamond.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                .padding(10.dp),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "HD 3D CHARACTER & INDIA MAP PACK",
                fontFamily = TacticalCondensedFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = TextPrimary,
              )
              Text(
                text = "Status: $downloadedPacksPercent% Ready",
                style = MaterialTheme.typography.bodySmall,
                color = if (downloadedPacksPercent >= 100) PalmMint else FFCyanDiamond,
              )
            }
            Button(
              onClick = onDownloadPack,
              colors = ButtonDefaults.buttonColors(containerColor = FFCyanDiamond, contentColor = ViceVoid),
              shape = RoundedCornerShape(6.dp),
            ) {
              Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text(if (downloadedPacksPercent >= 100) "VERIFIED" else "DOWNLOAD")
            }
          }
        }

        LobbyModalKind.PRESET -> {
          Text(
            text = "Active: ${hud.selectedHeroModel.displayName} · Outfit: ${hud.equippedCloth.displayName} · Weapon: ${hud.equippedWeapon.shortTag}",
            style = MaterialTheme.typography.bodySmall,
            color = TextPrimary,
          )
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          ) {
            HeroCharacterModel.entries.forEach { model ->
              val isSelected = hud.selectedHeroModel == model
              val posterResId =
                when (model) {
                  HeroCharacterModel.CLASSIC_GLB -> R.drawable.img_char_classic_poster
                  HeroCharacterModel.FAST_RUN_FBX -> R.drawable.img_char_fastrun_poster
                  HeroCharacterModel.SHIFU_FF -> R.drawable.img_char_shifu_poster
                  HeroCharacterModel.NEYMAR_GLB -> R.drawable.img_char_neymar_poster
                }
              Box(
                modifier =
                  Modifier.width(124.dp)
                    .aspectRatio(0.74f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .border(
                      width = if (isSelected) 2.dp else 1.dp,
                      color = if (isSelected) FFGoldBright else FFBorderLight,
                      shape = RoundedCornerShape(8.dp),
                    )
                    .clickable {
                      if (outOfMatchVibration) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                      onSelectHeroModel(model)
                    }
                    .testTag("character_poster_${model.id}"),
              ) {
                Image(
                  painter = painterResource(id = posterResId),
                  contentDescription = model.displayName,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize(),
                )
                Box(
                  modifier =
                    Modifier.fillMaxSize()
                      .background(
                        Brush.verticalGradient(
                          0.0f to Color.Transparent,
                          0.52f to Color(0x330A0E17),
                          1.0f to Color(0xF0080B12),
                        )
                      )
                )
                Box(
                  modifier =
                    Modifier.align(Alignment.TopEnd)
                      .padding(6.dp)
                      .clip(RoundedCornerShape(4.dp))
                      .background(if (isSelected) FFGoldBright else Color(0xB3151926))
                      .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                  ) {
                    if (isSelected) {
                      Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Equipped",
                        tint = ViceVoid,
                        modifier = Modifier.size(11.dp),
                      )
                    }
                    Text(
                      text = if (isSelected) "EQUIPPED" else "SELECT",
                      fontFamily = TacticalCondensedFontFamily,
                      fontWeight = FontWeight.Black,
                      fontSize = 9.sp,
                      color = if (isSelected) ViceVoid else Color.White,
                    )
                  }
                }
                Column(
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                  modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(8.dp),
                ) {
                  Text(
                    text = model.displayName,
                    fontFamily = TacticalCondensedFontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp,
                    color = if (isSelected) FFGoldBright else Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = model.subtitle,
                    fontSize = 9.5.sp,
                    lineHeight = 11.5.sp,
                    color = Color(0xFFD7DFEE),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
              onClick = {
                if (outOfMatchVibration) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onDismiss()
                onOpenStyleShop()
              },
              colors = ButtonDefaults.buttonColors(containerColor = FFGoldBright, contentColor = ViceVoid),
              shape = RoundedCornerShape(6.dp),
              modifier = Modifier.weight(1f).testTag("character_open_vault_clothes_button"),
            ) {
              Icon(Icons.Filled.Checkroom, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(5.dp))
              Text("CLOTHES (VAULT)", fontFamily = TacticalCondensedFontFamily, fontWeight = FontWeight.Black)
            }
            Button(
              onClick = {
                if (outOfMatchVibration) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCycleHeroPreset()
              },
              colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF283452), contentColor = TextPrimary),
              shape = RoundedCornerShape(6.dp),
              modifier = Modifier.weight(1f).testTag("preset_cycle_hero_button"),
            ) {
              Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("OUTFIT STYLE", fontFamily = TacticalCondensedFontFamily, fontWeight = FontWeight.Bold)
            }
            Button(
              onClick = {
                if (outOfMatchVibration) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCycleWeapon()
              },
              colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF283452), contentColor = TextPrimary),
              shape = RoundedCornerShape(6.dp),
              modifier = Modifier.weight(0.9f).testTag("preset_cycle_weapon_button"),
            ) {
              Icon(Icons.Filled.GpsFixed, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("GUN", fontFamily = TacticalCondensedFontFamily, fontWeight = FontWeight.Bold)
            }
          }
        }

        LobbyModalKind.EMOTE -> {
          Text(
            text = "Tap an emote to play it live on your 3D character in Lobby & Map",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
          )
          listOf(EmoteType.SALUTE, EmoteType.TACTICAL_SIT).forEach { emote ->
            val isActive = hud.activeEmoteType == emote || hud.selectedEmoteType == emote
            val badge =
              when {
                hud.activeEmoteType == emote -> "PLAYING"
                hud.selectedEmoteType == emote -> "EQUIPPED"
                else -> "PLAY"
              }
            LobbyFeatureTile(
              title = emote.displayName,
              subtitle = emote.subtitle,
              badge = badge,
              accent = if (emote == EmoteType.SALUTE) FFGoldBright else FFCyanDiamond,
              onClick = {
                if (outOfMatchVibration) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onTriggerEmote(emote)
                onDismiss()
              },
              modifier =
                Modifier.fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .testTag(
                    if (emote == EmoteType.SALUTE) "lobby_emote_salute_card"
                    else "lobby_emote_sit_card"
                  ),
            )
          }
        }

        LobbyModalKind.LAB -> {
          LobbyFeatureTile(
            title = "EVO WEAPON LABORATORY",
            subtitle = "Active Weapon: ${hud.equippedWeapon.displayName} · Paint: ${hud.equippedGunSkin.displayName}",
            badge = "LV.4 EVO",
            accent = FFCyanDiamond,
            onClick = {
              onDismiss()
              onOpenStyleShop()
            },
            modifier = Modifier.fillMaxWidth(),
          )
        }

        LobbyModalKind.TEAMCODE,
        LobbyModalKind.CHAT_INVITE -> {
          val myCode = permanentPlayerCode.ifBlank { voiceState.myPeerId }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF1A2236))
                .border(1.dp, FFBorderLight, RoundedCornerShape(6.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "MY TEAMCODE / PLAYER ID",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
              )
              Text(
                text = myCode.ifBlank { "GENERATING..." },
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = FFGoldBright,
              )
            }
            Button(
              onClick = {
                if (myCode.isNotBlank()) {
                  clipboardManager.setText(AnnotatedString(myCode))
                  copied = true
                }
              },
              colors = ButtonDefaults.buttonColors(containerColor = FFGoldBright, contentColor = ViceVoid),
              shape = RoundedCornerShape(5.dp),
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            ) {
              Icon(if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
              Spacer(Modifier.width(4.dp))
              Text(if (copied) "COPIED" else "COPY", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Box(
              contentAlignment = Alignment.CenterStart,
              modifier =
                Modifier.weight(1f)
                  .height(42.dp)
                  .clip(RoundedCornerShape(6.dp))
                  .background(Color.Black.copy(alpha = 0.45f))
                  .border(1.dp, FFCyanDiamond.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                  .padding(horizontal = 10.dp),
            ) {
              if (voiceState.remotePeerIdInput.isEmpty()) {
                Text("Enter friend Teamcode / Peer ID", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
              }
              BasicTextField(
                value = voiceState.remotePeerIdInput,
                onValueChange = onRemotePeerIdChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary, fontFamily = FontFamily.Monospace),
                cursorBrush = SolidColor(FFCyanDiamond),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onInvitePeerById(voiceState.remotePeerIdInput) }),
                modifier = Modifier.fillMaxWidth().testTag("teamcode_modal_input"),
              )
            }
            Button(
              onClick = {
                if (outOfMatchVibration) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onInvitePeerById(voiceState.remotePeerIdInput)
              },
              colors = ButtonDefaults.buttonColors(containerColor = FFCyanDiamond, contentColor = ViceVoid),
              shape = RoundedCornerShape(6.dp),
              modifier = Modifier.height(42.dp).testTag("teamcode_modal_join_button"),
            ) {
              Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.size(15.dp))
              Spacer(Modifier.width(4.dp))
              Text("JOIN", fontWeight = FontWeight.Black)
            }
          }

          val pendingInvite = voiceState.incomingInvite
          if (pendingInvite != null) {
            SquadInvitePopup(
              invite = pendingInvite,
              onAccept = onAcceptIncomingInvite,
              onDecline = onDeclineIncomingInvite,
            )
          }

          if (postMatchRecommendationBanner != null && (recommendFriendsAfterMatches || recommendTeamsAfterMatches)) {
            if (recommendFriendsAfterMatches) {
              LobbyFeatureTile(
                title = "RECOMMENDED FRIEND · ༒•Mųşķăñ",
                subtitle = "Recent match ally · Add or invite to your squad",
                badge = "ADD",
                accent = FFCyanDiamond,
                onClick = {
                  onInviteAiBuddy("ai_muskan", "༒•Mųşķăñ", 1)
                  onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
              )
            }
            if (recommendTeamsAfterMatches) {
              LobbyFeatureTile(
                title = "RECOMMENDED TEAM · ༒Manjeet༒ (2/4)",
                subtitle = "Post-match team ready for BR-RANKED",
                badge = "JOIN",
                accent = FFGoldBright,
                onClick = {
                  onInviteAiBuddy("ai_manjeet", "༒Manjeet༒", 2)
                  onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }
        }

        LobbyModalKind.LEADERBOARD -> {
          val entries =
            listOf(
              Triple("1", accountDisplayName.ifBlank { "NS☞RAFTAR√②" }, "Heroic · 3260"),
              Triple("2", "༒Manjeet༒", "Heroic · 3190"),
              Triple("3", "༒•Mųşķăñ", "Grandmaster · 5840"),
              Triple("4", "★St@rlet★", "Heroic · 2980"),
            )
          entries.forEach { (rank, player, score) ->
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(6.dp))
                  .background(Color(0xFF1A2236))
                  .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("#$rank", fontWeight = FontWeight.Black, color = FFGoldBright, fontSize = 13.sp)
                Text(player, fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 13.sp)
              }
              Text(score, fontWeight = FontWeight.Bold, color = FFAmberOrange, fontSize = 11.sp)
            }
          }
        }

        LobbyModalKind.PROFILE -> {
          val playerName = accountDisplayName.ifBlank { "NS☞RAFTAR√②" }
          val uid = permanentPlayerCode.ifBlank { "1973973896" }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF1A2236))
                .border(1.dp, FFBorderGold, RoundedCornerShape(8.dp))
                .padding(10.dp),
          ) {
            ProfileHeartAvatar(levelText = "63", size = 48.dp)
            Column(modifier = Modifier.weight(1f)) {
              Text(playerName, fontWeight = FontWeight.Black, color = TextPrimary, fontSize = 15.sp)
              Text("UID: $uid · BR Heroic S54 (3260)", style = MaterialTheme.typography.bodySmall, color = FFGoldBright)
              Text("Gold: ${hud.playerCash} · Likes: 4277", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
            HeroicWingEmblem(modifier = Modifier.size(30.dp))
          }
        }

        LobbyModalKind.MAIL -> {
          LobbyFeatureTile(
            title = "FFWS PRIDE LOGIN BONUS",
            subtitle = "System Notice · Welcome to Free Fire India Lobby",
            badge = "READ",
            accent = FFGoldBright,
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
          )
          if (pushDiamondMembership) {
            LobbyFeatureTile(
              title = "DIAMOND MEMBERSHIP PUSH ALERT",
              subtitle = "Active · Daily Diamond voucher reminder notifications enabled",
              badge = "ON",
              accent = FFCyanDiamond,
              onClick = onDismiss,
              modifier = Modifier.fillMaxWidth().testTag("mail_push_diamond"),
            )
          }
          if (pushOfflineFriendNotification) {
            LobbyFeatureTile(
              title = "OFFLINE FRIEND NOTIFICATIONS",
              subtitle = "Active · Instant alert when offline friends come back online",
              badge = "ON",
              accent = PalmMint,
              onClick = onDismiss,
              modifier = Modifier.fillMaxWidth().testTag("mail_push_offline_friend"),
            )
          }
          if (pushVeteranReturnNotificationToFriends) {
            LobbyFeatureTile(
              title = "VETERAN RETURN BROADCAST",
              subtitle = "Active · Your friends are notified when you return to the game",
              badge = "ON",
              accent = FFAmberOrange,
              onClick = onDismiss,
              modifier = Modifier.fillMaxWidth().testTag("mail_push_veteran_return"),
            )
          }
        }

        LobbyModalKind.NONE -> Unit
      }
    }
  }
}

@Composable
private fun LobbyFeatureTile(
  title: String,
  subtitle: String,
  badge: String,
  accent: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier =
      modifier
        .clip(RoundedCornerShape(7.dp))
        .background(Color(0xFF1A2236))
        .border(1.dp, accent.copy(alpha = 0.52f), RoundedCornerShape(7.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 10.dp, vertical = 9.dp),
  ) {
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        fontFamily = TacticalCondensedFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 13.sp,
        color = TextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.labelSmall,
        color = TextSecondary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Spacer(Modifier.width(8.dp))
    Box(
      modifier =
        Modifier.clip(RoundedCornerShape(4.dp))
          .background(accent.copy(alpha = 0.22f))
          .border(0.8.dp, accent, RoundedCornerShape(4.dp))
          .padding(horizontal = 7.dp, vertical = 4.dp),
    ) {
      Text(
        text = badge,
        fontFamily = TacticalCondensedFontFamily,
        fontWeight = FontWeight.Black,
        fontSize = 10.sp,
        color = accent,
      )
    }
  }
}

@Composable
internal fun LobbyMapPickerModal(
  hud: HudSnapshot,
  onSelectMap: (GameMapId) -> Unit,
  onSelectNexteraDropZone: (LobbyDropZone) -> Unit,
  onSelectIndiaDropZone: (IndiaDropZone) -> Unit,
  onSelectCityMiniDropZone: (CityMiniDropZone) -> Unit,
  onDismiss: () -> Unit,
) {
  BoxWithConstraints(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.fillMaxSize()
        .background(ViceVoid.copy(alpha = 0.78f))
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .clickable(onClick = onDismiss)
        .padding(10.dp)
        .testTag("lobby_map_picker_modal"),
  ) {
    val compact = maxHeight <= 500.dp || maxWidth <= 920.dp
    Column(
      verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
      modifier =
        Modifier.widthIn(max = 860.dp)
          .fillMaxWidth()
          .heightIn(max = maxHeight * 0.92f)
          .clip(RoundedCornerShape(14.dp))
          .background(ViceSurfaceSolid)
          .border(1.4.dp, FFBorderGold, RoundedCornerShape(14.dp))
          .clickable(enabled = false) {}
          .verticalScroll(rememberScrollState())
          .padding(if (compact) 12.dp else 16.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = "BR-RANKED · SELECT 3D MAP & DROP ZONE",
            fontFamily = TacticalCondensedFontFamily,
            fontSize = 16.sp,
            fontWeight = FontWeight.Black,
            color = FFGoldBright,
          )
          Text(
            text = "Choose Nextera Island, India 3D Landmark, or City Mini Map",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
          )
        }
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(34.dp)
              .clip(CircleShape)
              .background(ViceVoid.copy(alpha = 0.7f))
              .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
              .clickable(onClick = onDismiss)
              .testTag("close_map_picker_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = "Close map picker",
            tint = TextPrimary,
            modifier = Modifier.size(18.dp),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        MapPreviewCard(
          title = "NEXTERA ISLAND",
          subtitle = "12 Districts · Red Bridge · Express Train · 10 Houses",
          selected = hud.activeMapId == GameMapId.NEXTERA,
          accentColor = ElectricCyan,
          mapId = GameMapId.NEXTERA,
          compact = compact,
          onClick = { onSelectMap(GameMapId.NEXTERA) },
          testTagName = "select_map_nextera",
          modifier = Modifier.weight(1f),
        )
        MapPreviewCard(
          title = "INDIA 3D LANDMARK",
          subtitle = "Kashmir · Taj Mahal · India Gate · Unity · Gateway · Cape",
          selected = hud.activeMapId == GameMapId.INDIA,
          accentColor = GoldenHour,
          mapId = GameMapId.INDIA,
          compact = compact,
          onClick = { onSelectMap(GameMapId.INDIA) },
          testTagName = "select_map_india",
          modifier = Modifier.weight(1f),
        )
        MapPreviewCard(
          title = "CITY MINI MAP",
          subtitle = "Low Poly City (West) · 15 Building Town (East) · 2 Separate Zones",
          selected = hud.activeMapId == GameMapId.CITY_MINI,
          accentColor = PalmMint,
          mapId = GameMapId.CITY_MINI,
          compact = compact,
          onClick = { onSelectMap(GameMapId.CITY_MINI) },
          testTagName = "select_map_city_mini",
          modifier = Modifier.weight(1f),
        )
      }

      Text(
        text =
          when (hud.activeMapId) {
            GameMapId.INDIA -> "INDIA 3D DROP ZONES"
            GameMapId.CITY_MINI -> "CITY MINI DROP ZONES"
            GameMapId.NEXTERA -> "NEXTERA DROP ZONES"
          },
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = TextSecondary,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        when (hud.activeMapId) {
          GameMapId.INDIA -> {
            IndiaDropZone.entries.forEach { zone ->
              DropZoneOptionPill(
                title = zone.title,
                subtitle = zone.subtitle,
                active = hud.indiaDropZone == zone,
                accent = GoldenHour,
                onClick = { onSelectIndiaDropZone(zone) },
                modifier = Modifier.weight(1f),
              )
            }
          }
          GameMapId.CITY_MINI -> {
            CityMiniDropZone.entries.forEach { zone ->
              DropZoneOptionPill(
                title = zone.title,
                subtitle = zone.subtitle,
                active = hud.cityMiniDropZone == zone,
                accent = PalmMint,
                onClick = { onSelectCityMiniDropZone(zone) },
                modifier = Modifier.weight(1f),
              )
            }
          }
          GameMapId.NEXTERA -> {
            LobbyDropZone.entries.forEach { zone ->
              DropZoneOptionPill(
                title = zone.title,
                subtitle = zone.subtitle,
                active = hud.lobbyDropZone == zone,
                accent = ElectricCyan,
                onClick = { onSelectNexteraDropZone(zone) },
                modifier = Modifier.weight(1f),
              )
            }
          }
        }
      }

      Button(
        onClick = onDismiss,
        colors = ButtonDefaults.buttonColors(containerColor = FFGoldBright, contentColor = ViceVoid),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth().height(if (compact) 36.dp else 44.dp).testTag("confirm_map_picker_button"),
      ) {
        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "READY ON ${hud.activeMapId.title}",
          fontFamily = TacticalCondensedFontFamily,
          fontWeight = FontWeight.Black,
        )
      }
    }
  }
}

@Composable
private fun MapPreviewCard(
  title: String,
  subtitle: String,
  selected: Boolean,
  accentColor: Color,
  mapId: GameMapId,
  compact: Boolean,
  onClick: () -> Unit,
  testTagName: String,
  modifier: Modifier = Modifier,
) {
  Column(
    verticalArrangement = Arrangement.spacedBy(6.dp),
    modifier =
      modifier
        .clip(RoundedCornerShape(10.dp))
        .background(if (selected) accentColor.copy(alpha = 0.16f) else ViceVoid.copy(alpha = 0.7f))
        .border(
          width = if (selected) 2.dp else 1.dp,
          color = if (selected) accentColor else Color.White.copy(alpha = 0.18f),
          shape = RoundedCornerShape(10.dp),
        )
        .clickable(onClick = onClick)
        .padding(8.dp)
        .testTag(testTagName),
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(if (compact) 104.dp else 132.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(Color(0xFF061A2E))
          .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(8.dp)),
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        drawPanoramaPreviewArtwork(mapId = mapId)
      }
      Box(
        modifier =
          Modifier.align(Alignment.TopStart)
            .padding(5.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(ViceVoid.copy(alpha = 0.78f))
            .padding(horizontal = 5.dp, vertical = 2.dp),
      ) {
        Text(
          text = if (mapId == GameMapId.CITY_MINI) "MINI MAP · 2 ZONES" else "WIDE PANORAMA · HD",
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp, fontWeight = FontWeight.Bold),
          color = accentColor,
        )
      }
      if (selected) {
        Box(
          modifier =
            Modifier.align(Alignment.TopEnd)
              .padding(5.dp)
              .clip(RoundedCornerShape(50))
              .background(accentColor)
              .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
          Text(
            text = "ACTIVE",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.ExtraBold),
            color = ViceVoid,
          )
        }
      }
    }
    Text(
      text = title,
      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
      color = if (selected) accentColor else TextPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = subtitle,
      style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.5.sp, lineHeight = 12.sp),
      color = TextSecondary,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun DropZoneOptionPill(
  title: String,
  subtitle: String,
  active: Boolean,
  accent: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier =
      modifier
        .clip(RoundedCornerShape(8.dp))
        .background(if (active) accent.copy(alpha = 0.22f) else ViceVoid.copy(alpha = 0.65f))
        .border(1.dp, if (active) accent else Color.White.copy(alpha = 0.16f), RoundedCornerShape(8.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 7.dp, vertical = 6.dp),
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.ExtraBold),
      color = if (active) accent else TextPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = subtitle,
      style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
      color = TextSecondary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
