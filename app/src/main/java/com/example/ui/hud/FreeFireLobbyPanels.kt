package com.example.ui.hud

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.state.GameMapId
import com.example.game.state.HudSnapshot
import com.example.game.voice.VoiceChatUiState
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GoldenHour
import com.example.ui.theme.PalmMint
import com.example.ui.theme.SunsetCoral
import com.example.ui.theme.TacticalCondensedFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ViceVoid

internal data class FreeFireFriendCardData(
  val id: String,
  val name: String,
  val statusText: String,
  val statusAccent: Color,
  val heroIndex: Int,
  val bannerStart: Color,
  val bannerEnd: Color,
  val badgeColor: Color,
  val actionType: FriendCardAction,
)

internal enum class FriendCardAction {
  INVITE,
  SPECTATE,
}

internal val FREE_FIRE_FRIEND_CARDS =
  listOf(
    FreeFireFriendCardData(
      id = "ai_manjeet",
      name = "༒Manjeet༒",
      statusText = "In Team (2/4)",
      statusAccent = Color(0xFFFFD54F),
      heroIndex = 2,
      bannerStart = Color(0xFF42310E),
      bannerEnd = Color(0xFF9C721A),
      badgeColor = FFHeroicRed,
      actionType = FriendCardAction.INVITE,
    ),
    FreeFireFriendCardData(
      id = "ai_muskan",
      name = "༒•Mųşķăñ",
      statusText = "3 mins | RANKED",
      statusAccent = FFCyanDiamond,
      heroIndex = 1,
      bannerStart = Color(0xFF1D2448),
      bannerEnd = Color(0xFF6B5322),
      badgeColor = Color(0xFFFF8F00),
      actionType = FriendCardAction.SPECTATE,
    ),
    FreeFireFriendCardData(
      id = "ai_graf",
      name = "Gʀᴀꜰ,Gᴀᴍɪɴɢ",
      statusText = "Offline",
      statusAccent = Color(0xFF9EA7B8),
      heroIndex = 3,
      bannerStart = Color(0xFF3E1016),
      bannerEnd = Color(0xFF212433),
      badgeColor = Color(0xFF2962FF),
      actionType = FriendCardAction.INVITE,
    ),
    FreeFireFriendCardData(
      id = "ai_skking",
      name = "꧁Sᴋ°ᴋɪɴɢ②",
      statusText = "Offline",
      statusAccent = Color(0xFF9EA7B8),
      heroIndex = 4,
      bannerStart = Color(0xFF4A3712),
      bannerEnd = Color(0xFF7B5917),
      badgeColor = Color(0xFFB0BEC5),
      actionType = FriendCardAction.INVITE,
    ),
    FreeFireFriendCardData(
      id = "ai_starlet",
      name = "★St@rlet★",
      statusText = "Offline",
      statusAccent = Color(0xFF9EA7B8),
      heroIndex = 5,
      bannerStart = Color(0xFF3A1320),
      bannerEnd = Color(0xFF5D1D24),
      badgeColor = FFHeroicRed,
      actionType = FriendCardAction.INVITE,
    ),
    FreeFireFriendCardData(
      id = "ai_nglive",
      name = "NG Live",
      statusText = "Offline",
      statusAccent = Color(0xFF9EA7B8),
      heroIndex = 0,
      bannerStart = Color(0xFF1D1B2A),
      bannerEnd = Color(0xFF2E223A),
      badgeColor = Color(0xFF9C27B0),
      actionType = FriendCardAction.INVITE,
    ),
  )

@Composable
internal fun FFWSPrideBannerCluster(
  compact: Boolean,
  onOpenEvents: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var pageIdx by remember { mutableIntStateOf(1) }
  Row(
    verticalAlignment = Alignment.Top,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
    modifier = modifier,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Box(
        modifier =
          Modifier.width(if (compact) 118.dp else 142.dp)
            .height(if (compact) 40.dp else 48.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(
              Brush.horizontalGradient(
                listOf(Color(0xFF3B0908), Color(0xFFC23A0E), Color(0xFF6B0C08))
              )
            )
            .border(0.9.dp, FFGoldBright.copy(alpha = 0.65f), RoundedCornerShape(3.dp))
            .clickable {
              pageIdx = (pageIdx + 1) % 4
              onOpenEvents()
            }
            .padding(horizontal = 7.dp, vertical = 4.dp)
            .testTag("ffws_pride_banner"),
      ) {
        // Subtle fiery ring emblem
        Canvas(modifier = Modifier.fillMaxSize()) {
          val cx = size.width * 0.44f
          val cy = size.height * 0.52f
          drawCircle(
            color = FFGoldBright.copy(alpha = 0.28f),
            radius = size.height * 0.44f,
            center = Offset(cx, cy),
            style = Stroke(width = 3f),
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxSize(),
        ) {
          Icon(
            imageVector = Icons.Filled.EmojiEvents,
            contentDescription = "FFWS Pride Trophy",
            tint = FFGoldBright,
            modifier = Modifier.size(if (compact) 20.dp else 24.dp),
          )
          Column(horizontalAlignment = Alignment.End) {
            Text(
              text = "FFWS",
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.Black,
              fontStyle = FontStyle.Italic,
              fontSize = if (compact) 13.sp else 16.sp,
              lineHeight = if (compact) 13.sp else 15.sp,
              color = Color.White,
            )
            Text(
              text = "PRIDE",
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.Black,
              fontStyle = FontStyle.Italic,
              fontSize = if (compact) 11.sp else 13.sp,
              lineHeight = if (compact) 11.sp else 13.sp,
              color = FFGoldBright,
            )
          }
        }
      }
      // 4 carousel indicator dashes matching screenshot
      Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        modifier = Modifier.width(if (compact) 118.dp else 142.dp),
      ) {
        repeat(4) { idx ->
          Box(
            modifier =
              Modifier.width(if (idx == pageIdx) 14.dp else 10.dp)
                .height(2.dp)
                .background(if (idx == pageIdx) FFGoldBright else Color.White.copy(alpha = 0.45f))
          )
        }
      }
    }

    // 18d square event badge next to FFWS PRIDE
    EventCountdownTile(
      daysLabel = "18d",
      accent = FFGoldBright,
      size = if (compact) 40.dp else 46.dp,
      onClick = onOpenEvents,
      testTagName = "lobby_event_18d_tile",
    )
  }
}

@Composable
internal fun EventCountdownTile(
  daysLabel: String,
  accent: Color,
  size: Dp,
  onClick: () -> Unit,
  testTagName: String,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .size(size)
        .clip(RoundedCornerShape(4.dp))
        .background(
          Brush.verticalGradient(listOf(accent.copy(alpha = 0.42f), Color(0xFF141824)))
        )
        .border(0.9.dp, accent.copy(alpha = 0.72f), RoundedCornerShape(4.dp))
        .clickable(onClick = onClick)
        .testTag(testTagName),
  ) {
    Icon(
      imageVector = Icons.Filled.AutoAwesome,
      contentDescription = "Event $daysLabel",
      tint = accent,
      modifier = Modifier.align(Alignment.TopCenter).padding(top = 5.dp).size(size * 0.48f),
    )
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
      modifier =
        Modifier.align(Alignment.BottomCenter)
          .fillMaxWidth()
          .background(Color(0xCC0D111A))
          .padding(vertical = 1.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.Schedule,
        contentDescription = null,
        tint = Color.White,
        modifier = Modifier.size(8.dp),
      )
      Spacer(Modifier.width(2.dp))
      Text(
        text = daysLabel,
        fontFamily = TacticalCondensedFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 8.5.sp,
        lineHeight = 9.sp,
        color = Color.White,
      )
    }
  }
}

@Composable
internal fun BooyahGoodiesTag(
  compact: Boolean,
  onClick: () -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(3.dp),
    modifier =
      Modifier.height(if (compact) 23.dp else 26.dp)
        .clip(RoundedCornerShape(4.dp))
        .background(
          Brush.horizontalGradient(listOf(Color(0xFF1A62C6), Color(0xFF5FA7FF), Color(0xFF1D4E9E)))
        )
        .border(0.9.dp, Color(0xFFB5E3FF), RoundedCornerShape(4.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 6.dp)
        .testTag("lobby_goodies_badge"),
  ) {
    Icon(
      imageVector = Icons.Filled.AutoAwesome,
      contentDescription = "Goodies",
      tint = Color.White,
      modifier = Modifier.size(11.dp),
    )
    Text(
      text = "GOODIES!",
      fontFamily = TacticalCondensedFontFamily,
      fontWeight = FontWeight.Black,
      fontStyle = FontStyle.Italic,
      fontSize = if (compact) 9.5.sp else 11.sp,
      color = Color.White,
    )
  }
}

@Composable
internal fun FreeFireFriendsPanel(
  expanded: Boolean,
  panelWidth: Dp,
  compact: Boolean,
  hud: HudSnapshot,
  voiceState: VoiceChatUiState,
  onToggleExpand: () -> Unit,
  onRemotePeerIdChange: (String) -> Unit,
  onInvitePeerById: (String) -> Unit,
  onInviteAiBuddy: (id: String, name: String, heroIdx: Int) -> Unit,
  onRemoveSquadMember: (id: String, isRemoteP2P: Boolean) -> Unit,
  onOpenTeamcode: () -> Unit,
  onOpenLeaderboard: () -> Unit,
  onSpectateFriend: (String) -> Unit,
  friendRecommendationViaFriendsSystem: Boolean = true,
  teamUpRecommendation: Boolean = false,
  offlineFriendNotification: Boolean = false,
  outOfMatchVibration: Boolean = true,
  modifier: Modifier = Modifier,
) {
  val haptics = LocalHapticFeedback.current
  var selectedTab by remember { mutableIntStateOf(0) } // 0 = Friends, 1 = Guild, 2 = History
  var showSearchInput by remember { mutableStateOf(false) }
  var statusFilterIndex by remember { mutableIntStateOf(0) }
  val statusColors = listOf(FFGoldBright, PalmMint, TextSecondary)

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(2.dp),
    modifier = modifier,
  ) {
    // Collapse / Expand `<` / `>` handle
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.width(18.dp)
          .height(34.dp)
          .clip(RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp))
          .background(FFDarkPanelSolid)
          .border(0.8.dp, FFBorderGold, RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp))
          .clickable(onClick = onToggleExpand)
          .testTag("lobby_invite_collapse_button"),
    ) {
      Icon(
        imageVector = if (expanded) Icons.Filled.ChevronRight else Icons.Filled.ChevronLeft,
        contentDescription = if (expanded) "Collapse friends list" else "Expand friends list",
        tint = FFGoldBright,
        modifier = Modifier.size(14.dp),
      )
    }

    if (expanded) {
      Column(
        modifier =
          Modifier.width(panelWidth)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xE8131620))
            .border(0.9.dp, Color(0x66FFFFFF), RoundedCornerShape(4.dp))
            .testTag("lobby_invite_list_panel"),
      ) {
        // 3 Top Tabs: Friends (active light), Guild (shield), History (clock)
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .height(if (compact) 24.dp else 28.dp)
              .background(Color(0xFF141824)),
        ) {
          listOf(Icons.Filled.Person, Icons.Filled.Shield, Icons.Filled.History).forEachIndexed { idx, icon ->
            val active = selectedTab == idx
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.weight(1f)
                  .fillMaxHeight()
                  .background(if (active) Color(0xFFF3F6FA) else Color(0xFF161A26))
                  .clickable { selectedTab = idx }
                  .testTag("friends_tab_$idx"),
            ) {
              Icon(
                imageVector = icon,
                contentDescription =
                  when (idx) {
                    0 -> "Friends"
                    1 -> "Guild"
                    else -> "History"
                  },
                tint = if (active) Color(0xFF151924) else Color(0xFFD0D6E2),
                modifier = Modifier.size(if (compact) 14.dp else 16.dp),
              )
            }
          }
        }

        // Control strip: Status dot dropdown | Refresh | Search | TEAMCODE button
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(3.dp),
          modifier =
            Modifier.fillMaxWidth()
              .background(Color(0xFF1A1E2B))
              .padding(horizontal = 4.dp, vertical = 3.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.height(21.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xFF282E40))
                .clickable { statusFilterIndex = (statusFilterIndex + 1) % statusColors.size }
                .padding(horizontal = 4.dp),
          ) {
            Box(
              modifier =
                Modifier.size(7.dp)
                  .clip(CircleShape)
                  .background(statusColors[statusFilterIndex])
            )
            Icon(Icons.Filled.ArrowDropDown, contentDescription = "Filter status", tint = Color.White, modifier = Modifier.size(13.dp))
          }

          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(21.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xFF282E40))
                .clickable { showSearchInput = false },
          ) {
            Icon(Icons.Filled.Refresh, contentDescription = "Refresh list", tint = Color.White, modifier = Modifier.size(12.dp))
          }

          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(21.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(if (showSearchInput) FFGoldBright else Color(0xFF282E40))
                .clickable { showSearchInput = !showSearchInput }
                .testTag("friends_search_toggle"),
          ) {
            Icon(
              Icons.Filled.Search,
              contentDescription = "Search or enter Peer ID",
              tint = if (showSearchInput) ViceVoid else Color.White,
              modifier = Modifier.size(12.dp),
            )
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier =
              Modifier.weight(1f)
                .height(21.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xFFF3F6FA))
                .clickable(onClick = onOpenTeamcode)
                .padding(horizontal = 4.dp)
                .testTag("lobby_teamcode_button"),
          ) {
            Icon(Icons.Filled.Flag, contentDescription = null, tint = Color(0xFF151924), modifier = Modifier.size(10.dp))
            Spacer(Modifier.width(2.dp))
            Text(
              text = "TEAMCODE",
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.Black,
              fontSize = 8.5.sp,
              color = Color(0xFF151924),
              maxLines = 1,
            )
          }
        }

        if (showSearchInput) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
          ) {
            Box(
              contentAlignment = Alignment.CenterStart,
              modifier =
                Modifier.weight(1f)
                  .height(22.dp)
                  .clip(RoundedCornerShape(3.dp))
                  .background(Color.Black.copy(alpha = 0.55f))
                  .border(0.8.dp, FFCyanDiamond.copy(alpha = 0.5f), RoundedCornerShape(3.dp))
                  .padding(horizontal = 5.dp),
            ) {
              if (voiceState.remotePeerIdInput.isEmpty()) {
                Text("Peer ID", fontSize = 8.sp, color = TextSecondary)
              }
              BasicTextField(
                value = voiceState.remotePeerIdInput,
                onValueChange = onRemotePeerIdChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 8.5.sp),
                cursorBrush = SolidColor(FFCyanDiamond),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onInvitePeerById(voiceState.remotePeerIdInput) }),
                modifier = Modifier.fillMaxWidth().testTag("lobby_peer_id_input"),
              )
            }
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.height(22.dp)
                  .clip(RoundedCornerShape(3.dp))
                  .background(FFGoldBright)
                  .clickable { onInvitePeerById(voiceState.remotePeerIdInput) }
                  .padding(horizontal = 6.dp)
                  .testTag("lobby_peer_invite_button"),
            ) {
              Text("ADD", fontSize = 8.sp, fontWeight = FontWeight.Black, color = ViceVoid)
            }
          }
        }

        // Scrollable Friends / Guild / History cards
        LazyColumn(
          verticalArrangement = Arrangement.spacedBy(2.dp),
          contentPadding = PaddingValues(horizontal = 3.dp, vertical = 2.dp),
          modifier = Modifier.fillMaxWidth().heightIn(max = if (compact) 142.dp else 185.dp),
        ) {
          val p2pMembers = hud.lobbySquadMembers.filter { it.isRemoteP2P }
          items(p2pMembers, key = { "p2p_${it.id}" }) { remote ->
            FreeFireFriendBannerRow(
              name = remote.name,
              statusText = "Joined Squad",
              statusAccent = PalmMint,
              bannerStart = Color(0xFF143C2E),
              bannerEnd = Color(0xFF1D6249),
              badgeColor = PalmMint,
              actionType = FriendCardAction.INVITE,
              isJoined = true,
              compact = compact,
              onActionClick = { onRemoveSquadMember(remote.id, true) },
              testTagName = "invite_row_${remote.id}",
            )
          }

          if (teamUpRecommendation && hud.lobbySquadMembers.size < 3) {
            item(key = "team_up_rec_banner") {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color(0xCC2C2109))
                    .border(0.8.dp, FFGoldBright.copy(alpha = 0.78f), RoundedCornerShape(3.dp))
                    .clickable {
                      if (outOfMatchVibration) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      onInviteAiBuddy("ai_manjeet", "༒Manjeet༒", 2)
                    }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                    .testTag("team_up_recommendation_card"),
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "TEAM-UP REC",
                    fontFamily = TacticalCondensedFontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = 8.5.sp,
                    color = FFGoldBright,
                  )
                  Text(
                    text = "༒Manjeet༒ · Ready Squad (2/4)",
                    fontSize = 7.5.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Text(
                  text = "JOIN",
                  fontFamily = TacticalCondensedFontFamily,
                  fontWeight = FontWeight.Black,
                  fontSize = 8.5.sp,
                  color = ViceVoid,
                  modifier =
                    Modifier.clip(RoundedCornerShape(2.dp))
                      .background(FFGoldBright)
                      .padding(horizontal = 5.dp, vertical = 2.dp),
                )
              }
            }
          }

          val visibleFriends =
            when (selectedTab) {
              1 -> FREE_FIRE_FRIEND_CARDS.filter { it.id == "ai_manjeet" || it.id == "ai_skking" || it.id == "ai_nglive" }
              2 ->
                if (friendRecommendationViaFriendsSystem) {
                  FREE_FIRE_FRIEND_CARDS.filter { it.id == "ai_muskan" || it.id == "ai_starlet" }
                } else {
                  FREE_FIRE_FRIEND_CARDS.filter { it.id == "ai_muskan" }
                }
              else ->
                if (friendRecommendationViaFriendsSystem) FREE_FIRE_FRIEND_CARDS
                else FREE_FIRE_FRIEND_CARDS.filter { it.id != "ai_starlet" && it.id != "ai_nglive" }
            }

          items(visibleFriends, key = { it.id }) { friend ->
            val joined = hud.lobbySquadMembers.any { it.id == friend.id }
            val isRecommended =
              friendRecommendationViaFriendsSystem && (friend.id == "ai_starlet" || friend.id == "ai_nglive")
            val displayStatus =
              when {
                joined -> "In Squad"
                isRecommended -> "Recommended Friend"
                offlineFriendNotification && friend.statusText == "Offline" -> "Offline · Alert On"
                else -> friend.statusText
              }
            val displayAccent =
              when {
                joined -> PalmMint
                isRecommended -> FFCyanDiamond
                offlineFriendNotification && friend.statusText == "Offline" -> FFGoldBright
                else -> friend.statusAccent
              }
            FreeFireFriendBannerRow(
              name = friend.name,
              statusText = displayStatus,
              statusAccent = displayAccent,
              bannerStart = friend.bannerStart,
              bannerEnd = friend.bannerEnd,
              badgeColor = friend.badgeColor,
              actionType = friend.actionType,
              isJoined = joined,
              compact = compact,
              onActionClick = {
                if (outOfMatchVibration) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (friend.actionType == FriendCardAction.SPECTATE && !joined) {
                  onSpectateFriend(friend.name)
                } else {
                  onInviteAiBuddy(friend.id, friend.name, friend.heroIndex)
                }
              },
              testTagName = "invite_row_${friend.id}",
            )
          }
        }

        // Bottom LEADERBOARD footer
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier =
            Modifier.fillMaxWidth()
              .height(if (compact) 23.dp else 26.dp)
              .background(Color(0xFFF3F6FA))
              .clickable(onClick = onOpenLeaderboard)
              .padding(horizontal = 8.dp)
              .testTag("lobby_leaderboard_button"),
        ) {
          Spacer(Modifier.width(10.dp))
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Filled.Leaderboard, contentDescription = null, tint = Color(0xFF1A202C), modifier = Modifier.size(12.dp))
            Text(
              text = "LEADERBOARD",
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.Black,
              fontSize = 10.sp,
              color = Color(0xFF1A202C),
            )
          }
          Icon(Icons.Filled.SwapHoriz, contentDescription = "Switch leaderboard", tint = Color(0xFF4A5568), modifier = Modifier.size(12.dp))
        }
      }
    }
  }
}

@Composable
private fun FreeFireFriendBannerRow(
  name: String,
  statusText: String,
  statusAccent: Color,
  bannerStart: Color,
  bannerEnd: Color,
  badgeColor: Color,
  actionType: FriendCardAction,
  isJoined: Boolean,
  compact: Boolean,
  onActionClick: () -> Unit,
  testTagName: String,
) {
  val rowH = if (compact) 25.dp else 29.dp
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .height(rowH)
        .background(Brush.horizontalGradient(listOf(bannerStart, bannerEnd)))
        .border(
          0.6.dp,
          if (isJoined) PalmMint else Color.White.copy(alpha = 0.14f),
        )
        .padding(start = 2.dp, end = 3.dp),
  ) {
    // Mini avatar square
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.size(rowH - 4.dp)
          .background(badgeColor.copy(alpha = 0.35f))
          .border(0.8.dp, badgeColor),
    ) {
      Text(
        text = name.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "F",
        fontFamily = TacticalCondensedFontFamily,
        fontWeight = FontWeight.Black,
        fontSize = 9.sp,
        color = Color.White,
      )
    }

    Spacer(Modifier.width(4.dp))

    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
      Text(
        text = name,
        fontWeight = FontWeight.Bold,
        fontSize = if (compact) 8.5.sp else 9.5.sp,
        lineHeight = 9.5.sp,
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = statusText,
        fontWeight = FontWeight.SemiBold,
        fontSize = if (compact) 7.sp else 7.8.sp,
        lineHeight = 8.sp,
        color = statusAccent,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    // Mini rank crest
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier.size(14.dp).padding(end = 2.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.Shield,
        contentDescription = null,
        tint = badgeColor,
        modifier = Modifier.size(12.dp),
      )
    }

    // Invite flag+ or Spectate eye action button
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.size(rowH - 5.dp)
          .clip(RoundedCornerShape(3.dp))
          .background(Color(0xAA0C1018))
          .border(0.6.dp, if (isJoined) PalmMint else Color.White.copy(alpha = 0.28f), RoundedCornerShape(3.dp))
          .clickable(onClick = onActionClick)
          .testTag(testTagName),
    ) {
      Icon(
        imageVector =
          when {
            isJoined -> Icons.Filled.Check
            actionType == FriendCardAction.SPECTATE -> Icons.Filled.Visibility
            else -> Icons.Filled.Flag
          },
        contentDescription = if (isJoined) "Remove $name" else "Invite or view $name",
        tint = if (isJoined) PalmMint else Color.White,
        modifier = Modifier.size(11.dp),
      )
    }
  }
}

@Composable
internal fun FreeFireStartDock(
  hud: HudSnapshot,
  totalSquadCount: Int,
  dockWidth: Dp,
  modeCardHeight: Dp,
  startBtnHeight: Dp,
  startSp: TextUnit,
  onOpenCrateStore: () -> Unit,
  onOpenModePicker: () -> Unit,
  onStartMatch: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    horizontalAlignment = Alignment.End,
    verticalArrangement = Arrangement.spacedBy(4.dp),
    modifier = modifier.width(dockWidth),
  ) {
    // Top: BR-RANKED | Cross-Mode Bonus | 554 card
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
      modifier =
        Modifier.fillMaxWidth()
          .height(modeCardHeight)
          .clip(RoundedCornerShape(4.dp))
          .background(
            Brush.horizontalGradient(
              listOf(Color(0xE62E2B5F), Color(0xE63D4999), Color(0xE6242A5E))
            )
          )
          .border(1.dp, Color(0xAA9BB4FF), RoundedCornerShape(4.dp))
          .clickable(onClick = onOpenModePicker)
          .padding(horizontal = 6.dp)
          .testTag("cycle_drop_zone_button"),
    ) {
      BrRankedWingBadge(scoreText = "554")
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
        Text(
          text =
            when (hud.activeMapId) {
              GameMapId.INDIA -> "BR-RANKED · INDIA"
              GameMapId.CITY_MINI -> "BR-RANKED · CITY MINI"
              GameMapId.NEXTERA -> "BR-RANKED"
            },
          fontFamily = TacticalCondensedFontFamily,
          fontWeight = FontWeight.Black,
          fontStyle = FontStyle.Italic,
          fontSize = 11.sp,
          lineHeight = 11.sp,
          color = Color(0xFFD6F1FF),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
          Icon(Icons.Filled.Star, contentDescription = null, tint = FFGoldBright, modifier = Modifier.size(8.dp))
          Text(
            text = "Cross-Mode Bonus",
            fontSize = 7.8.sp,
            lineHeight = 8.sp,
            color = Color(0xFFFCE28B),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = if (totalSquadCount > 1) Icons.Filled.Group else Icons.Filled.Person,
          contentDescription = "Select Map & Mode",
          tint = Color.White,
          modifier = Modifier.size(14.dp),
        )
      }
    }

    // Bottom: Cube "3" + Golden "START" Button
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(startBtnHeight)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xCC161B29))
            .border(1.dp, FFGoldBright.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
            .clickable(onClick = onOpenCrateStore)
            .padding(3.dp)
            .testTag("lobby_crate_3_button"),
      ) {
        Cube3BadgeIcon(modifier = Modifier.fillMaxSize())
      }

      Box(
        modifier =
          Modifier.weight(1f)
            .height(startBtnHeight)
            .clip(RoundedCornerShape(4.dp))
            .background(
              Brush.horizontalGradient(
                listOf(Color(0xFFFFA800), FFGoldBright, Color(0xFFFFD84D), Color(0xFFFF9800))
              )
            )
            .border(1.2.dp, Color(0xFFFFF4C2), RoundedCornerShape(4.dp))
            .clickable(onClick = onStartMatch)
            .testTag("play_button"),
      ) {
        // Subtle flame crest watermark inside START button
        Canvas(modifier = Modifier.fillMaxSize()) {
          val w = size.width
          val h = size.height
          val crest =
            Path().apply {
              moveTo(w * 0.22f, h * 0.10f)
              lineTo(w * 0.34f, h * 0.50f)
              lineTo(w * 0.26f, h * 0.90f)
              lineTo(w * 0.14f, h * 0.50f)
              close()
            }
          drawPath(crest, color = Color(0x40FF6D00))
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
          modifier = Modifier.fillMaxSize(),
        ) {
          Text(
            text = if (totalSquadCount > 1) "START ($totalSquadCount)" else "START",
            fontFamily = TacticalCondensedFontFamily,
            fontWeight = FontWeight.Black,
            fontSize = startSp,
            letterSpacing = 1.sp,
            color = Color(0xFF2B1C00),
          )
        }
      }
    }
  }
}
