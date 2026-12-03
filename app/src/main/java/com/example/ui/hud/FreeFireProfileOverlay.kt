package com.example.ui.hud

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Paragliding
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.state.HudSnapshot
import com.example.ui.theme.TacticalCondensedFontFamily
import kotlinx.coroutines.delay

@Composable
fun FreeFireProfileOverlay(
  hud: HudSnapshot,
  accountDisplayName: String,
  permanentPlayerCode: String,
  onRotateHero: (Float) -> Unit,
  onToggleSitPose: () -> Unit,
  onOpenGunShop: () -> Unit,
  onOpenStyleShop: () -> Unit,
  onOpenSettings: () -> Unit,
  onClose: () -> Unit,
  outOfMatchVibration: Boolean = true,
  allowOthersToViewRole: Boolean = true,
  modifier: Modifier = Modifier,
) {
  val clipboardManager = LocalClipboardManager.current
  val haptics = LocalHapticFeedback.current

  var activeTab by remember { mutableStateOf(ProfileSidebarTab.GALLERY) }
  var isBattleRoyaleMode by remember { mutableStateOf(true) }
  var likesCount by remember { mutableIntStateOf(4277) }
  var bioText by remember { mutableStateOf("live Tournament\nMy channel name\nNS RAFTAR 2") }
  var toastMessage by remember { mutableStateOf<String?>(null) }
  var showBioEditor by remember { mutableStateOf(false) }
  var showQrDialog by remember { mutableStateOf(false) }

  LaunchedEffect(toastMessage) {
    if (toastMessage != null) {
      delay(2200L)
      toastMessage = null
    }
  }

  val displayName = accountDisplayName.ifBlank { "NS☞RAFTAR√②" }
  val headerName = displayName.removeSuffix("②")
  val uidText = permanentPlayerCode.ifBlank { "1973973896" }

  val copyUidAction: () -> Unit = {
    if (outOfMatchVibration) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    clipboardManager.setText(AnnotatedString(uidText))
    toastMessage = "ID copied successfully"
  }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        // Side gradient vignettes keep the 3D character crisp and unobstructed in center-left!
        .background(
          Brush.horizontalGradient(
            0.0f to Color(0xCC0C0F18),
            0.22f to Color(0x440D111C),
            0.48f to Color.Transparent,
            0.66f to Color(0x550E121E),
            1.0f to Color(0xE00C0F18),
          )
        )
        .pointerInput(Unit) {
          detectDragGestures { change, dragAmount ->
            change.consume()
            onRotateHero(dragAmount.x)
          }
        }
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .testTag("freefire_profile_overlay"),
  ) {
    BoxWithConstraints(
      modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
      val compact = maxHeight <= 500.dp || maxWidth <= 950.dp
      val headerH = if (compact) 26.dp else 30.dp
      val sidebarW = (maxWidth * 0.145f).coerceIn(106.dp, 144.dp)
      val cardW = (maxWidth * 0.365f).coerceIn(260.dp, 344.dp)

      Column(modifier = Modifier.fillMaxSize()) {
        // -----------------------------------------------------------
        // TOP HEADER BAR: Profile + Gold + Diamonds + Crown + Card ... PROFILE + X
        // -----------------------------------------------------------
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier =
            Modifier.fillMaxWidth()
              .height(headerH)
              .background(
                Brush.verticalGradient(listOf(Color(0xE60B0E17), Color(0x99111623), Color.Transparent))
              ),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 7.dp else 11.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
              modifier =
                Modifier.height(headerH)
                  .clip(RoundedCornerShape(3.dp))
                  .background(
                    Brush.horizontalGradient(listOf(Color(0xEE181D2B), Color(0xAA161B29)))
                  )
                  .padding(end = 6.dp),
            ) {
              ProfileHeartAvatar(levelText = "63", size = headerH - 2.dp)
              Text(
                text = headerName,
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 8.5.sp else 10.sp,
                color = Color(0xFFF3F6FA),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              HeroicWingEmblem(modifier = Modifier.size(if (compact) 15.dp else 18.dp))
            }

            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              GoldFCoinIcon(modifier = Modifier.size(if (compact) 13.dp else 15.dp))
              Text(
                text = "${hud.playerCash}",
                fontFamily = TacticalCondensedFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (compact) 9.sp else 10.5.sp,
                color = Color(0xFFF3F6FA),
              )
            }

            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              BlueDiamondIcon(modifier = Modifier.size(if (compact) 13.dp else 15.dp))
              Text(
                text = "2+",
                fontFamily = TacticalCondensedFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (compact) 9.sp else 10.sp,
                color = Color(0xFFF3F6FA),
              )
            }

            CrownTierOneIcon(modifier = Modifier.size(if (compact) 15.dp else 18.dp))
            MembershipCardIcon(modifier = Modifier.size(if (compact) 16.dp else 19.dp))
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = "PROFILE",
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.Bold,
              fontSize = if (compact) 11.5.sp else 13.sp,
              letterSpacing = 0.8.sp,
              color = Color(0xFFF3F6FA),
            )
            ProfileDiagonalCloseButton(
              onClick = onClose,
              modifier = Modifier.size(headerH),
            )
          }
        }

        // -----------------------------------------------------------
        // BODY: LEFT SIDEBAR | LIVE 3D CHARACTER STAGE | 4 QUICK BTNS | PROFILE CARD
        // -----------------------------------------------------------
        Row(
          modifier = Modifier.fillMaxSize().padding(top = 6.dp, bottom = 4.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          // 1. Left 8-Tab Sidebar
          Column(
            verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 4.dp),
            modifier =
              Modifier.width(sidebarW)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
          ) {
            ProfileSidebarTab.entries.forEach { tab ->
              ProfileSidebarItem(
                label = tab.label,
                selected = tab == activeTab,
                hasChevron = tab.hasChevron,
                compact = compact,
                onClick = { activeTab = tab },
                testTagName = "profile_tab_${tab.name.lowercase()}",
              )
            }
          }

          // 2. Center-Left Transparent 3D Character Viewport Stage + Crown 1 + Toast + Download
          Box(
            modifier = Modifier.weight(1f).fillMaxHeight().padding(horizontal = 6.dp),
          ) {
            // Top-left floating Crown Tier "1" badge next to GALLERY
            CrownTierOneIcon(
              modifier =
                Modifier.align(Alignment.TopStart)
                  .padding(start = 6.dp, top = 4.dp)
                  .size(if (compact) 20.dp else 24.dp),
            )

            // Floating "ID copied successfully" banner
            androidx.compose.animation.AnimatedVisibility(
              visible = toastMessage != null,
              enter = fadeIn(),
              exit = fadeOut(),
              modifier = Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 12.dp),
            ) {
              Box(
                modifier =
                  Modifier.clip(RoundedCornerShape(2.dp))
                    .background(Color(0xEB101218))
                    .border(0.9.dp, Color(0xCC9C792A), RoundedCornerShape(2.dp))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .testTag("profile_toast_banner"),
              ) {
                Text(
                  text = toastMessage.orEmpty(),
                  fontFamily = TacticalCondensedFontFamily,
                  fontWeight = FontWeight.Medium,
                  fontSize = if (compact) 10.sp else 11.5.sp,
                  color = Color(0xFFF3F6FA),
                )
              }
            }

            // Bottom-left DOWNLOAD icon near hero's feet
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier =
                Modifier.align(Alignment.BottomStart)
                  .padding(start = 8.dp, bottom = if (compact) 22.dp else 30.dp)
                  .clickable { toastMessage = "Resource Packs: 100% Downloaded" }
                  .testTag("profile_download_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.CloudDownload,
                contentDescription = "Download Resources",
                tint = Color(0xFFF3F6FA),
                modifier = Modifier.size(if (compact) 15.dp else 17.dp),
              )
              Text(
                text = "DOWNLOAD",
                fontFamily = TacticalCondensedFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 7.5.sp,
                color = Color(0xFFEAF0F8),
              )
            }
          }

          // 3. Right Side: 4 Vertical Action Buttons + Main Profile Card / Sub-Tab Card
          Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
            modifier = Modifier.fillMaxHeight(),
          ) {
            // Vertical stack of 4 square quick-action buttons
            Column(
              verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp),
              modifier = Modifier.padding(bottom = 2.dp),
            ) {
              ProfileQuickSquareButton(
                icon = Icons.Filled.PhotoCamera,
                contentDesc = "Capture Profile Snapshot",
                highlighted = true,
                compact = compact,
                onClick = { toastMessage = "Profile Snapshot Saved" },
                testTagName = "profile_camera_button",
              )
              ProfileQuickSquareButton(
                icon = Icons.Filled.PersonSearch,
                contentDesc = "View Career Overview",
                highlighted = activeTab == ProfileSidebarTab.OVERVIEW,
                compact = compact,
                onClick = {
                  activeTab =
                    if (activeTab == ProfileSidebarTab.OVERVIEW) ProfileSidebarTab.GALLERY
                    else ProfileSidebarTab.OVERVIEW
                },
                testTagName = "profile_overview_quick_button",
              )
              ProfileQuickSquareButton(
                icon = Icons.Filled.QrCode2,
                contentDesc = "Show QR Code",
                highlighted = false,
                compact = compact,
                onClick = { showQrDialog = true },
                testTagName = "profile_qr_button",
              )
              ProfileQuickSquareButton(
                icon = Icons.Filled.Share,
                contentDesc = "Share Profile UID",
                highlighted = false,
                compact = compact,
                onClick = copyUidAction,
                testTagName = "profile_share_button",
              )
            }

            if (activeTab == ProfileSidebarTab.GALLERY) {
              ProfileMainIdentityCard(
                displayName = displayName,
                uidText = uidText,
                likesCount = likesCount,
                bioText = bioText,
                isBattleRoyaleMode = isBattleRoyaleMode,
                allowOthersToViewRole = allowOthersToViewRole,
                compact = compact,
                onOpenSettings = onOpenSettings,
                onCopyUid = copyUidAction,
                onLikeTap = {
                  if (outOfMatchVibration) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  likesCount += 1
                },
                onToggleMode = { isBattleRoyaleMode = !isBattleRoyaleMode },
                onEditBio = { showBioEditor = true },
                onEmoteTap = {
                  if (outOfMatchVibration) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onToggleSitPose()
                },
                onWeaponTap = onOpenGunShop,
                modifier = Modifier.width(cardW).fillMaxHeight(),
              )
            } else {
              ProfileSecondaryTabPanel(
                tab = activeTab,
                hud = hud,
                likesCount = likesCount,
                isBattleRoyaleMode = isBattleRoyaleMode,
                allowOthersToViewRole = allowOthersToViewRole,
                onToggleMode = { isBattleRoyaleMode = !isBattleRoyaleMode },
                onOpenGunShop = onOpenGunShop,
                onOpenStyleShop = onOpenStyleShop,
                onShowToast = { msg -> toastMessage = msg },
                compact = compact,
                modifier = Modifier.width(cardW),
              )
            }
          }
        }
      }
    }
  }

  if (showBioEditor) {
    ProfileBioEditorDialog(
      initialBio = bioText,
      onSave = { updated ->
        bioText = updated
        showBioEditor = false
        toastMessage = "Signature updated"
      },
      onDismiss = { showBioEditor = false },
    )
  }

  if (showQrDialog) {
    ProfileQrCodeDialog(
      playerName = displayName,
      uidText = uidText,
      onCopyUid = copyUidAction,
      onDismiss = { showQrDialog = false },
    )
  }
}

@Composable
private fun ProfileMainIdentityCard(
  displayName: String,
  uidText: String,
  likesCount: Int,
  bioText: String,
  isBattleRoyaleMode: Boolean,
  allowOthersToViewRole: Boolean,
  compact: Boolean,
  onOpenSettings: () -> Unit,
  onCopyUid: () -> Unit,
  onLikeTap: () -> Unit,
  onToggleMode: () -> Unit,
  onEditBio: () -> Unit,
  onEmoteTap: () -> Unit,
  onWeaponTap: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val goldBannerColor = Color(0xFFFFB800)

  Column(
    modifier =
      modifier
        .clip(RoundedCornerShape(3.dp))
        .background(Color(0xEC141824))
        .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(3.dp))
        // Consume taps on the card so dragging inside doesn't unexpectedly trigger behind-card stuff
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = {},
        )
        .testTag("profile_main_card"),
  ) {
    // 1. Card Top Bar: FREE FIRE INDIA logo + Gear Settings Icon
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(if (compact) 24.dp else 28.dp)
          .background(Color(0xFF10131D))
          .padding(horizontal = 8.dp),
    ) {
      FreeFireIndiaLogo(
        compact = true,
        modifier = Modifier.align(Alignment.CenterStart),
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.align(Alignment.CenterEnd),
      ) {
        Icon(
          imageVector = Icons.Filled.Settings,
          contentDescription = "Open Settings",
          tint = Color(0xFFF3F6FA),
          modifier =
            Modifier.size(if (compact) 16.dp else 18.dp)
              .clickable(onClick = onOpenSettings)
              .testTag("profile_card_settings_button"),
        )
      }
      // Subtle top-right gold corner ticks matching screenshot
      Box(
        modifier =
          Modifier.align(Alignment.TopEnd)
            .width(12.dp)
            .height(2.5.dp)
            .background(goldBannerColor)
      )
    }

    // 2. Golden Avatar Block + Icy White Player Identity + UID Strip
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .height(IntrinsicSize.Min)
          .background(Color(0xFF151926)),
    ) {
      // Left Golden Block: Heart Avatar + Lv. 63 + Gift Circle
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
        modifier =
          Modifier.width(if (compact) 74.dp else 88.dp)
            .fillMaxHeight()
            .background(
              Brush.verticalGradient(listOf(Color(0xFFFFD028), Color(0xFFF29F05)))
            )
            .padding(horizontal = 6.dp, vertical = 5.dp),
      ) {
        ProfileHeartAvatar(
          levelText = "",
          size = if (compact) 46.dp else 54.dp,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
        ) {
          Text(
            text = "Lv. 63",
            fontFamily = TacticalCondensedFontFamily,
            fontWeight = FontWeight.Black,
            fontSize = if (compact) 10.sp else 11.5.sp,
            color = Color(0xFF1A1405),
          )
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(if (compact) 15.dp else 17.dp)
                .clip(CircleShape)
                .background(Color(0xFF281C08))
                .border(0.8.dp, Color(0xFFFFDE6B), CircleShape),
          ) {
            Icon(
              imageVector = Icons.Filled.CardGiftcard,
              contentDescription = "Gifts",
              tint = Color(0xFFFFD038),
              modifier = Modifier.size(if (compact) 9.dp else 11.dp),
            )
          }
        }
      }

      // Right Column: White Identity Banner + Dark UID Copy Bar
      Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
        Column(
          verticalArrangement = Arrangement.SpaceBetween,
          modifier =
            Modifier.fillMaxWidth()
              .weight(1f)
              .background(
                Brush.verticalGradient(listOf(Color(0xFFF4F7FC), Color(0xFFD5DCE8)))
              )
              .padding(horizontal = 7.dp, vertical = 4.dp),
        ) {
          Column {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              ProfileMaleBadgeIcon(modifier = Modifier.size(if (compact) 11.dp else 13.dp))
              Text(
                text = displayName,
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 10.5.sp else 12.sp,
                color = Color(0xFF1B2230),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Text(
              text = "العربية",
              fontSize = if (compact) 9.sp else 10.sp,
              color = Color(0xFF3E4759),
              modifier = Modifier.padding(start = 14.dp),
            )
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.CalendarMonth,
                contentDescription = null,
                tint = Color(0xFF2A3242),
                modifier = Modifier.size(if (compact) 11.dp else 13.dp),
              )
              Icon(
                imageVector = Icons.Filled.Schedule,
                contentDescription = null,
                tint = Color(0xFF2A3242),
                modifier = Modifier.size(if (compact) 11.dp else 13.dp),
              )
              Icon(
                imageVector = Icons.Filled.Paragliding,
                contentDescription = null,
                tint = Color(0xFF2A3242),
                modifier = Modifier.size(if (compact) 11.dp else 13.dp),
              )
            }

            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(3.dp),
              modifier =
                Modifier.clip(RoundedCornerShape(3.dp))
                  .clickable(onClick = onLikeTap)
                  .padding(horizontal = 3.dp, vertical = 1.dp)
                  .testTag("profile_likes_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.ThumbUp,
                contentDescription = "Like Profile",
                tint = Color(0xFF1F2634),
                modifier = Modifier.size(if (compact) 11.dp else 13.dp),
              )
              Text(
                text = "$likesCount",
                fontFamily = TacticalCondensedFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = if (compact) 10.5.sp else 12.sp,
                color = Color(0xFF1B2230),
              )
            }
          }
        }

        // Dark UID Strip + Copy Button
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.End,
          modifier =
            Modifier.fillMaxWidth()
              .background(Color(0xFF1B202C))
              .clickable(onClick = onCopyUid)
              .padding(horizontal = 7.dp, vertical = 3.dp)
              .testTag("profile_uid_copy_button"),
        ) {
          Text(
            text = "UID: $uidText",
            fontFamily = TacticalCondensedFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = if (compact) 9.5.sp else 10.5.sp,
            color = Color(0xFFDDE3EF),
          )
          Spacer(modifier = Modifier.width(5.dp))
          Icon(
            imageVector = Icons.Filled.ContentCopy,
            contentDescription = "Copy UID",
            tint = Color(0xFFF3F6FA),
            modifier = Modifier.size(if (compact) 11.dp else 13.dp),
          )
        }
      }
    }

    // 3. Mode Toggle Strip ("⇄ BATTLE ROYALE")
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      modifier =
        Modifier.fillMaxWidth()
          .background(Color(0xFF1F2432))
          .clickable(onClick = onToggleMode)
          .padding(horizontal = 7.dp, vertical = if (compact) 3.dp else 4.dp)
          .testTag("profile_mode_toggle"),
    ) {
      Icon(
        imageVector = Icons.Filled.SwapHoriz,
        contentDescription = "Switch Rank Mode",
        tint = Color(0xFFD5DCE8),
        modifier = Modifier.size(if (compact) 12.dp else 14.dp),
      )
      Text(
        text = if (isBattleRoyaleMode) "BATTLE ROYALE" else "CLASH SQUAD",
        fontFamily = TacticalCondensedFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = if (compact) 9.5.sp else 11.sp,
        color = Color(0xFFF2F5FA),
      )
    }

    // 4. Rank & Role Emblems Row (3260 S54 | HEROIC EMBLEM 8 | Rusher 2)
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .background(Color(0xCC121622))
          .padding(vertical = if (compact) 5.dp else 7.dp, horizontal = 6.dp),
    ) {
      Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceEvenly,
        modifier = Modifier.fillMaxWidth().padding(end = 10.dp),
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
          ProfileHeroicS54Shield(modifier = Modifier.size(if (compact) 25.dp else 30.dp))
          Text(
            text = if (isBattleRoyaleMode) "3260" else "48★",
            fontFamily = TacticalCondensedFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (compact) 8.5.sp else 9.5.sp,
            lineHeight = if (compact) 9.sp else 10.sp,
            color = Color(0xFFB5BECE),
          )
          Text(
            text = if (isBattleRoyaleMode) "S54" else "S28",
            fontFamily = TacticalCondensedFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = if (compact) 8.sp else 9.sp,
            lineHeight = if (compact) 8.5.sp else 9.5.sp,
            color = Color(0xFF98A1B3),
          )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
          ProfileGoldenEmblem8(modifier = Modifier.size(if (compact) 26.dp else 31.dp))
          Text(
            text = "HEROIC\nEMBLEM",
            fontFamily = TacticalCondensedFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (compact) 8.sp else 9.sp,
            lineHeight = if (compact) 9.sp else 10.sp,
            color = Color(0xFFB5BECE),
            textAlign = TextAlign.Center,
          )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
          ProfileRusherBadge2(modifier = Modifier.size(if (compact) 25.dp else 30.dp))
          Text(
            text = if (allowOthersToViewRole) "Rusher" else "Private",
            fontFamily = TacticalCondensedFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (compact) 8.5.sp else 9.5.sp,
            color = if (allowOthersToViewRole) Color(0xFFB5BECE) else Color(0xFFFFB800),
          )
        }
      }
      Icon(
        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = null,
        tint = goldBannerColor,
        modifier = Modifier.align(Alignment.CenterEnd).size(14.dp),
      )
    }

    // 5. Bio / Signature Strip ("live Tournament / My channel name / NS RAFTAR 2")
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .background(Color(0xFF0E111A))
          .border(0.6.dp, Color(0x28FFFFFF))
          .clickable(onClick = onEditBio)
          .padding(horizontal = 8.dp, vertical = if (compact) 4.dp else 6.dp)
          .testTag("profile_bio_box"),
    ) {
      Text(
        text = bioText,
        fontSize = if (compact) 8.5.sp else 9.5.sp,
        lineHeight = if (compact) 10.5.sp else 12.sp,
        color = Color(0xFFE7ECF5),
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
      )
    }

    // 6. Bottom Showcase: SCAR | Lv. 4 (Top), Emote Silhouette (Bottom-Left), Evo Scythe Lv.2 + Edit (Bottom-Right)
    Column(modifier = Modifier.fillMaxWidth().weight(1f)) {
      // Top showcase slot: Pink SCAR | Lv. 4
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .weight(0.92f)
            .background(Color(0xFF131825))
            .border(0.6.dp, Color(0x24FFFFFF))
            .clickable(onClick = onWeaponTap)
            .padding(horizontal = 8.dp, vertical = 3.dp)
            .testTag("profile_scar_showcase"),
      ) {
        ProfilePinkScarRifleArtwork(
          modifier =
            Modifier.align(Alignment.CenterStart)
              .fillMaxWidth(0.56f)
              .fillMaxHeight(0.86f),
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = 2.dp, end = 4.dp),
        ) {
          ProfileGoldenEmblem8(modifier = Modifier.size(if (compact) 16.dp else 19.dp))
          Text(
            text = "SCAR | Lv. 4",
            fontFamily = TacticalCondensedFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (compact) 9.5.sp else 10.5.sp,
            color = Color(0xFFEDF2FA),
          )
        }
      }

      // Bottom showcase row: Left Emote | Right Evo Scythe Lv.2 + Yellow Edit Corner
      Row(modifier = Modifier.fillMaxWidth().weight(1.08f)) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.weight(0.40f)
              .fillMaxHeight()
              .background(Color(0xFF101521))
              .border(0.6.dp, Color(0x24FFFFFF))
              .clickable(onClick = onEmoteTap)
              .padding(4.dp)
              .testTag("profile_emote_showcase"),
        ) {
          ProfileEmoteSilhouetteArtwork(modifier = Modifier.fillMaxSize(0.88f))
        }

        Box(
          modifier =
            Modifier.weight(0.60f)
              .fillMaxHeight()
              .background(Color(0xFF121725))
              .border(0.6.dp, Color(0x24FFFFFF))
              .padding(4.dp),
        ) {
          ProfileEvoScytheArtwork(
            modifier =
              Modifier.align(Alignment.Center)
                .fillMaxWidth(0.84f)
                .fillMaxHeight(0.76f),
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 3.dp, bottom = 1.dp),
          ) {
            CrownTierOneIcon(modifier = Modifier.size(if (compact) 12.dp else 14.dp))
            Text(
              text = "Lv.2",
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.Bold,
              fontSize = if (compact) 9.sp else 10.sp,
              color = Color(0xFFEDF2FA),
            )
          }
          Icon(
            imageVector = Icons.Filled.GridView,
            contentDescription = "Customize Showcase & Signature",
            tint = goldBannerColor,
            modifier =
              Modifier.align(Alignment.BottomEnd)
                .size(if (compact) 16.dp else 19.dp)
                .clickable(onClick = onEditBio)
                .testTag("profile_showcase_edit_button"),
          )
        }
      }
    }
  }
}

@Composable
private fun ProfileSidebarItem(
  label: String,
  selected: Boolean,
  hasChevron: Boolean,
  compact: Boolean,
  onClick: () -> Unit,
  testTagName: String,
) {
  Box(
    contentAlignment = Alignment.CenterStart,
    modifier =
      Modifier.fillMaxWidth()
        .height(if (compact) 28.dp else 32.dp)
        .clickable(onClick = onClick)
        .testTag(testTagName),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      if (selected) {
        val slant = 12f
        val banner =
          Path().apply {
            moveTo(0f, 0f)
            lineTo(w - slant, 0f)
            lineTo(w, h * 0.28f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
          }
        drawPath(banner, color = Color(0xFFFFB800))
        drawRect(Color(0xFFFFE57F), topLeft = Offset.Zero, size = Size(3f, h))
      } else {
        drawRect(Color(0x70151A28))
        drawLine(Color(0x30FFFFFF), Offset(0f, 0f), Offset(w, 0f), strokeWidth = 1f)
        drawLine(Color(0x20FFFFFF), Offset(0f, h), Offset(w, h), strokeWidth = 1f)
      }
    }
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
    ) {
      Text(
        text = label,
        fontFamily = TacticalCondensedFontFamily,
        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold,
        fontSize = if (compact) 10.5.sp else 11.5.sp,
        color = if (selected) Color(0xFF141414) else Color(0xFFEBF0F8),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (hasChevron && !selected) {
        Icon(
          imageVector = Icons.Filled.KeyboardArrowDown,
          contentDescription = null,
          tint = Color(0xFFFFB800),
          modifier = Modifier.size(14.dp),
        )
      }
    }
  }
}

@Composable
private fun ProfileQuickSquareButton(
  icon: ImageVector,
  contentDesc: String,
  highlighted: Boolean,
  compact: Boolean,
  onClick: () -> Unit,
  testTagName: String,
) {
  val boxSize = if (compact) 28.dp else 32.dp
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.size(boxSize)
        .clip(RoundedCornerShape(3.dp))
        .background(if (highlighted) Color(0xDD382B14) else Color(0xCC161B28))
        .border(
          1.dp,
          if (highlighted) Color(0xFFFFB800) else Color(0x55FFFFFF),
          RoundedCornerShape(3.dp),
        )
        .clickable(onClick = onClick)
        .testTag(testTagName),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = contentDesc,
      tint = if (highlighted) Color(0xFFFFD86B) else Color(0xFFEAF0F8),
      modifier = Modifier.size(if (compact) 16.dp else 18.dp),
    )
  }
}

@Composable
private fun ProfileDiagonalCloseButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .clickable(onClick = onClick)
        .testTag("profile_close_button"),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      drawLine(Color(0xFF5A5E6A), Offset(2f, 2f), Offset(w - 2f, h - 2f), strokeWidth = 1.4f)
      drawLine(Color(0xFF5A5E6A), Offset(w - 2f, 2f), Offset(2f, h - 2f), strokeWidth = 1.4f)
      drawLine(Color(0xFFFFB800), Offset(w * 0.52f, 0f), Offset(w, h * 0.48f), strokeWidth = 1.6f)
      drawLine(Color(0xFFFFB800), Offset(0f, h * 0.52f), Offset(w * 0.48f, h), strokeWidth = 1.6f)
    }
    Icon(
      imageVector = Icons.Filled.Close,
      contentDescription = "Close Profile",
      tint = Color(0xFFF3F6FA),
      modifier = Modifier.size(18.dp),
    )
  }
}
