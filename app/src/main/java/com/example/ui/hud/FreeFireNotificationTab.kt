package com.example.ui.hud

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.TacticalCondensedFontFamily

@Composable
internal fun FreeFireNotificationTab(
  data: FreeFireSettingsData,
  onUpdate: (FreeFireSettingsData) -> Unit,
  onResetNotification: () -> Unit,
) {
  val scrollState = rememberScrollState()
  var activeHelpId by remember { mutableStateOf<String?>(null) }

  Column(modifier = Modifier.fillMaxSize().testTag("notification_tab_root")) {
    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      Column(
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier =
          Modifier.fillMaxSize()
            .verticalScroll(scrollState)
            .padding(top = 4.dp, bottom = 14.dp),
      ) {
        // 1. MESSAGING
        NotificationSectionHeader("MESSAGING")

        NotificationSegmentedRow(
          title = "Stranger Invites",
          negativeLabel = "Reject",
          positiveLabel = "Accept",
          positiveSelected = data.strangerInvitesAccept,
          testTagPrefix = "ntf_stranger_invites",
          onSelect = { accepted ->
            onUpdate(data.copy(strangerInvitesAccept = accepted))
          },
        )

        NotificationSegmentedRow(
          title = "In-match Invitation Notifications",
          negativeLabel = "Reject",
          positiveLabel = "Accept",
          positiveSelected = data.inMatchInvitationNotificationsAccept,
          testTagPrefix = "ntf_in_match_invites",
          onSelect = { accepted ->
            onUpdate(data.copy(inMatchInvitationNotificationsAccept = accepted))
          },
        )

        NotificationSegmentedRow(
          title = "Receive Team Invitations and Requests",
          negativeLabel = "Reject",
          positiveLabel = "Accept",
          positiveSelected = data.receiveTeamInvitesAndRequestsAccept,
          testTagPrefix = "ntf_receive_team_inv",
          onSelect = { accepted ->
            onUpdate(data.copy(receiveTeamInvitesAndRequestsAccept = accepted))
          },
        )

        NotificationSegmentedRow(
          title = "Lobby Pop-Up for Friend Requests",
          negativeLabel = "Off",
          positiveLabel = "On",
          positiveSelected = data.lobbyPopupFriendRequests,
          testTagPrefix = "ntf_lobby_popup_fr",
          onSelect = { enabled ->
            onUpdate(data.copy(lobbyPopupFriendRequests = enabled))
          },
        )

        NotificationSegmentedRow(
          title = "Friend Recommendation via Friends System",
          negativeLabel = "Reject",
          positiveLabel = "Accept",
          positiveSelected = data.friendRecommendationViaFriendsSystemAccept,
          testTagPrefix = "ntf_friend_rec_sys",
          onSelect = { accepted ->
            onUpdate(data.copy(friendRecommendationViaFriendsSystemAccept = accepted))
          },
        )

        NotificationSegmentedRow(
          title = "Chat Bubble",
          negativeLabel = "Off",
          positiveLabel = "On",
          positiveSelected = data.chatBubbleEnabled,
          testTagPrefix = "ntf_chat_bubble",
          onSelect = { enabled ->
            onUpdate(data.copy(chatBubbleEnabled = enabled))
          },
        )

        NotificationSegmentedRow(
          title = "Recommend Friends After Matches",
          negativeLabel = "Reject",
          positiveLabel = "Accept",
          positiveSelected = data.recommendFriendsAfterMatchesAccept,
          testTagPrefix = "ntf_rec_friends_after",
          onSelect = { accepted ->
            onUpdate(data.copy(recommendFriendsAfterMatchesAccept = accepted))
          },
        )

        NotificationSegmentedRow(
          title = "Recommend Teams After Matches",
          negativeLabel = "Reject",
          positiveLabel = "Accept",
          positiveSelected = data.recommendTeamsAfterMatchesAccept,
          testTagPrefix = "ntf_rec_teams_after",
          onSelect = { accepted ->
            onUpdate(data.copy(recommendTeamsAfterMatchesAccept = accepted))
          },
        )

        NotificationSegmentedRow(
          title = "Out-Of-Match Vibration",
          negativeLabel = "Off",
          positiveLabel = "On",
          positiveSelected = data.outOfMatchVibration,
          testTagPrefix = "ntf_out_of_match_vib",
          onSelect = { enabled ->
            onUpdate(data.copy(outOfMatchVibration = enabled))
          },
        )

        NotificationSegmentedRow(
          title = "Team-up Recommendation",
          negativeLabel = "Off",
          positiveLabel = "On",
          positiveSelected = data.teamUpRecommendation,
          testTagPrefix = "ntf_team_up_rec",
          onSelect = { enabled ->
            onUpdate(data.copy(teamUpRecommendation = enabled))
          },
        )

        Spacer(modifier = Modifier.height(3.dp))

        // 2. THE ARENA
        NotificationSectionHeader("THE ARENA")

        NotificationSegmentedRow(
          title = "Team Invitations",
          negativeLabel = "Reject",
          positiveLabel = "Accept",
          positiveSelected = data.arenaTeamInvitationsAccept,
          testTagPrefix = "ntf_arena_team_inv",
          onSelect = { accepted ->
            onUpdate(data.copy(arenaTeamInvitationsAccept = accepted))
          },
        )

        NotificationSegmentedRow(
          title = "Team Join Requests",
          negativeLabel = "Reject",
          positiveLabel = "Accept",
          positiveSelected = data.arenaTeamJoinRequestsAccept,
          testTagPrefix = "ntf_arena_join_req",
          onSelect = { accepted ->
            onUpdate(data.copy(arenaTeamJoinRequestsAccept = accepted))
          },
        )

        Spacer(modifier = Modifier.height(3.dp))

        // 3. PUSH NOTIFICATION
        NotificationSectionHeader("PUSH NOTIFICATION")

        NotificationSegmentedRow(
          title = "Diamond Membership",
          negativeLabel = "Off",
          positiveLabel = "On",
          positiveSelected = data.pushDiamondMembership,
          testTagPrefix = "ntf_push_diamond",
          onSelect = { enabled ->
            onUpdate(data.copy(pushDiamondMembership = enabled))
          },
        )

        NotificationSegmentedRow(
          title = "Offline Friend Notification",
          negativeLabel = "Off",
          positiveLabel = "On",
          positiveSelected = data.pushOfflineFriendNotification,
          testTagPrefix = "ntf_push_offline_fr",
          onSelect = { enabled ->
            onUpdate(data.copy(pushOfflineFriendNotification = enabled))
          },
        )

        NotificationSegmentedRow(
          title = "Veteran Return Notification to Friends",
          negativeLabel = "Off",
          positiveLabel = "On",
          positiveSelected = data.pushVeteranReturnNotificationToFriends,
          showHelpIcon = true,
          showHelpBanner = activeHelpId == "vet_return",
          helpText =
            "When On, friends receive a notification when you return to the game after being away so you can squad up faster.",
          onToggleHelp = {
            activeHelpId = if (activeHelpId == "vet_return") null else "vet_return"
          },
          testTagPrefix = "ntf_push_vet_return",
          onSelect = { enabled ->
            onUpdate(data.copy(pushVeteranReturnNotificationToFriends = enabled))
          },
        )
      }

      if (scrollState.canScrollForward) {
        Icon(
          imageVector = Icons.Filled.KeyboardArrowDown,
          contentDescription = "Scroll down",
          tint = SettingsGoldAmber,
          modifier =
            Modifier.align(Alignment.BottomCenter)
              .padding(bottom = 1.dp)
              .size(22.dp),
        )
      }
    }

    // Bottom-left Reset button matching screenshot style
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(30.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Color(0x99181D28))
            .border(0.8.dp, Color(0x55FFFFFF), RoundedCornerShape(2.dp))
            .clickable(onClick = onResetNotification)
            .testTag("notification_reset_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.Refresh,
          contentDescription = "Reset Notification Settings",
          tint = Color(0xFFE4E9F2),
          modifier = Modifier.size(17.dp),
        )
      }
    }
  }
}

@Composable
private fun NotificationSectionHeader(title: String) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 2.dp),
  ) {
    Box(
      modifier = Modifier.width(3.dp).height(14.dp).background(SettingsGoldAmber),
    )
    Spacer(modifier = Modifier.width(7.dp))
    Text(
      text = title,
      fontFamily = TacticalCondensedFontFamily,
      fontWeight = FontWeight.Bold,
      fontSize = 13.sp,
      letterSpacing = 0.6.sp,
      color = Color(0xFFF3F6FA),
    )
  }
}

@Composable
private fun NotificationSegmentedRow(
  title: String,
  negativeLabel: String,
  positiveLabel: String,
  positiveSelected: Boolean,
  testTagPrefix: String,
  showHelpIcon: Boolean = false,
  showHelpBanner: Boolean = false,
  helpText: String = "",
  onToggleHelp: () -> Unit = {},
  onSelect: (Boolean) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier.fillMaxWidth()
          .background(Color(0xB8181416), RoundedCornerShape(2.dp))
          .border(0.5.dp, Color(0x22FFFFFF), RoundedCornerShape(2.dp))
          .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
      Text(
        text = title,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Medium,
        color = Color(0xFFEDF1F7),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f).padding(end = 8.dp),
      )

      if (showHelpIcon) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(18.dp)
              .clip(RoundedCornerShape(2.dp))
              .background(Color(0xFF8C929C))
              .clickable(onClick = onToggleHelp)
              .testTag("${testTagPrefix}_help"),
        ) {
          Text(
            text = "?",
            fontWeight = FontWeight.ExtraBold,
            fontSize = 11.sp,
            color = Color(0xFF171A21),
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
      }

      Box(
        modifier =
          Modifier.width(142.dp)
            .border(0.8.dp, Color(0x66FFFFFF), RoundedCornerShape(1.5.dp))
            .background(Color(0xCC12141B), RoundedCornerShape(1.5.dp)),
      ) {
        Row(modifier = Modifier.fillMaxWidth().height(26.dp)) {
          val negSelected = !positiveSelected
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.weight(1f)
                .fillMaxHeight()
                .background(if (negSelected) Color(0xFFE7EAEF) else Color(0xFF141720))
                .clickable { onSelect(false) }
                .testTag("${testTagPrefix}_neg"),
          ) {
            Text(
              text = negativeLabel,
              fontSize = 10.5.sp,
              fontWeight = if (negSelected) FontWeight.Bold else FontWeight.Medium,
              color = if (negSelected) Color(0xFF1A1C22) else Color(0xFFDCE2EE),
              maxLines = 1,
            )
          }
          Box(modifier = Modifier.width(0.8.dp).fillMaxHeight().background(Color(0x55FFFFFF)))
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.weight(1f)
                .fillMaxHeight()
                .background(if (positiveSelected) Color(0xFFE7EAEF) else Color(0xFF141720))
                .clickable { onSelect(true) }
                .testTag("${testTagPrefix}_pos"),
          ) {
            Text(
              text = positiveLabel,
              fontSize = 10.5.sp,
              fontWeight = if (positiveSelected) FontWeight.Bold else FontWeight.Medium,
              color = if (positiveSelected) Color(0xFF1A1C22) else Color(0xFFDCE2EE),
              maxLines = 1,
            )
          }
        }
      }
    }

    AnimatedVisibility(visible = showHelpBanner && helpText.isNotBlank()) {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(2.dp))
            .background(Color(0xD91A2030))
            .border(0.8.dp, SettingsGoldAmber.copy(alpha = 0.65f), RoundedCornerShape(2.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
      ) {
        Text(
          text = helpText,
          fontSize = 10.sp,
          lineHeight = 14.sp,
          color = Color(0xFFE3E8F2),
        )
      }
    }
  }
}
