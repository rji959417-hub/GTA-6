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
import androidx.compose.material3.minimumInteractiveComponentSize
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
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier =
          Modifier.fillMaxSize()
            .verticalScroll(scrollState)
            .padding(top = 4.dp, bottom = 14.dp),
      ) {
        // 1. Messaging
        CyberSectionHeader("Messaging")

        NotificationToggleRow(
          title = "Stranger Invites",
          enabled = data.strangerInvitesAccept,
          testTagPrefix = "ntf_stranger_invites",
          onToggle = { onUpdate(data.copy(strangerInvitesAccept = it)) },
        )

        NotificationToggleRow(
          title = "In-match Invitation Notifications",
          enabled = data.inMatchInvitationNotificationsAccept,
          testTagPrefix = "ntf_in_match_invites",
          onToggle = { onUpdate(data.copy(inMatchInvitationNotificationsAccept = it)) },
        )

        NotificationToggleRow(
          title = "Receive Team Invitations and Requests",
          enabled = data.receiveTeamInvitesAndRequestsAccept,
          testTagPrefix = "ntf_receive_team_inv",
          onToggle = { onUpdate(data.copy(receiveTeamInvitesAndRequestsAccept = it)) },
        )

        NotificationToggleRow(
          title = "Lobby Pop-Up for Friend Requests",
          enabled = data.lobbyPopupFriendRequests,
          testTagPrefix = "ntf_lobby_popup_fr",
          onToggle = { onUpdate(data.copy(lobbyPopupFriendRequests = it)) },
        )

        NotificationToggleRow(
          title = "Friend suggestions",
          enabled = data.friendRecommendationViaFriendsSystemAccept,
          testTagPrefix = "ntf_friend_rec_sys",
          onToggle = { onUpdate(data.copy(friendRecommendationViaFriendsSystemAccept = it)) },
        )

        NotificationToggleRow(
          title = "Chat bubbles",
          enabled = data.chatBubbleEnabled,
          testTagPrefix = "ntf_chat_bubble",
          onToggle = { onUpdate(data.copy(chatBubbleEnabled = it)) },
        )

        NotificationToggleRow(
          title = "Suggest friends after match",
          enabled = data.recommendFriendsAfterMatchesAccept,
          testTagPrefix = "ntf_rec_friends_after",
          onToggle = { onUpdate(data.copy(recommendFriendsAfterMatchesAccept = it)) },
        )

        NotificationToggleRow(
          title = "Suggest squads after match",
          enabled = data.recommendTeamsAfterMatchesAccept,
          testTagPrefix = "ntf_rec_teams_after",
          onToggle = { onUpdate(data.copy(recommendTeamsAfterMatchesAccept = it)) },
        )

        NotificationToggleRow(
          title = "Lobby vibration",
          enabled = data.outOfMatchVibration,
          testTagPrefix = "ntf_out_of_match_vib",
          onToggle = { onUpdate(data.copy(outOfMatchVibration = it)) },
        )

        NotificationToggleRow(
          title = "Squad suggestions",
          enabled = data.teamUpRecommendation,
          testTagPrefix = "ntf_team_up_rec",
          onToggle = { onUpdate(data.copy(teamUpRecommendation = it)) },
        )

        Spacer(modifier = Modifier.height(2.dp))

        // 2. Arena
        CyberSectionHeader("The Arena")

        NotificationToggleRow(
          title = "Squad Invites",
          enabled = data.arenaTeamInvitationsAccept,
          testTagPrefix = "ntf_arena_team_inv",
          onToggle = { onUpdate(data.copy(arenaTeamInvitationsAccept = it)) },
        )

        NotificationToggleRow(
          title = "Join Requests",
          enabled = data.arenaTeamJoinRequestsAccept,
          testTagPrefix = "ntf_arena_join_req",
          onToggle = { onUpdate(data.copy(arenaTeamJoinRequestsAccept = it)) },
        )

        Spacer(modifier = Modifier.height(2.dp))

        // 3. Push Alerts
        CyberSectionHeader("Push Alerts")

        NotificationToggleRow(
          title = "Elite Pass reminders",
          enabled = data.pushDiamondMembership,
          testTagPrefix = "ntf_push_diamond",
          onToggle = { onUpdate(data.copy(pushDiamondMembership = it)) },
        )

        NotificationToggleRow(
          title = "Friend online alerts",
          enabled = data.pushOfflineFriendNotification,
          testTagPrefix = "ntf_push_offline_fr",
          onToggle = { onUpdate(data.copy(pushOfflineFriendNotification = it)) },
        )

        NotificationToggleRow(
          title = "Comeback alerts",
          enabled = data.pushVeteranReturnNotificationToFriends,
          showHelpIcon = true,
          showHelpBanner = activeHelpId == "vet_return",
          helpText =
            "When On, friends receive an alert when you return to the game after being away so you can squad up faster.",
          onToggleHelp = { activeHelpId = if (activeHelpId == "vet_return") null else "vet_return" },
          testTagPrefix = "ntf_push_vet_return",
          onToggle = { onUpdate(data.copy(pushVeteranReturnNotificationToFriends = it)) },
        )
      }

      if (scrollState.canScrollForward) {
        Icon(
          imageVector = Icons.Filled.KeyboardArrowDown,
          contentDescription = "Scroll down",
          tint = CyberCyan,
          modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 1.dp).size(22.dp),
        )
      }
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .size(32.dp)
            .cyberGlassPanel(cutPx = 8f)
            .clickable(onClick = onResetNotification)
            .testTag("notification_reset_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.Refresh,
          contentDescription = "Reset Alerts Settings",
          tint = CyberCyan,
          modifier = Modifier.size(16.dp),
        )
      }
    }
  }
}

@Composable
private fun NotificationToggleRow(
  title: String,
  enabled: Boolean,
  testTagPrefix: String,
  showHelpIcon: Boolean = false,
  showHelpBanner: Boolean = false,
  helpText: String = "",
  onToggleHelp: () -> Unit = {},
  onToggle: (Boolean) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier.fillMaxWidth()
          .cyberGlassPanel(cutPx = 10f)
          .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
      Text(
        text = title,
        fontFamily = CyberBodyFont,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = CyberText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f).padding(end = 8.dp),
      )

      if (showHelpIcon) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(18.dp)
              .clip(RoundedCornerShape(4.dp))
              .background(CyberCyan.copy(alpha = 0.20f))
              .border(0.8.dp, CyberCyan.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
              .clickable(onClick = onToggleHelp)
              .testTag("${testTagPrefix}_help"),
        ) {
          Text(
            text = "?",
            fontFamily = CyberTitleFont,
            fontWeight = FontWeight.Bold,
            fontSize = 9.5.sp,
            color = CyberCyan,
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
      }

      CyberToggleSwitch(
        checked = enabled,
        onCheckedChange = onToggle,
        testTagName = testTagPrefix,
      )
    }

    AnimatedVisibility(visible = showHelpBanner && helpText.isNotBlank()) {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .cyberGlassPanel(cutPx = 8f, fillColor = Color(0xDC061329))
            .padding(horizontal = 10.dp, vertical = 6.dp),
      ) {
        Text(
          text = helpText,
          fontFamily = CyberBodyFont,
          fontSize = 11.sp,
          lineHeight = 14.sp,
          color = CyberTextMuted,
        )
      }
    }
  }
}
